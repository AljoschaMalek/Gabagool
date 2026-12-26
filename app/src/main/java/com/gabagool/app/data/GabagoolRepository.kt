package com.gabagool.app.data

import androidx.room.withTransaction
import com.gabagool.app.data.db.AppSettingsEntity
import com.gabagool.app.data.db.DayStateEntity
import com.gabagool.app.data.db.FoodItemEntity
import com.gabagool.app.data.db.FoodLogEntity
import com.gabagool.app.data.db.GabagoolDatabase
import com.gabagool.app.data.db.MealPresetEntity
import com.gabagool.app.data.db.MealPresetItemEntity
import com.gabagool.app.data.db.RecipeIngredientEntity
import com.gabagool.app.data.db.ReminderEntity
import com.gabagool.app.data.db.SeedFoods
import com.gabagool.app.data.db.WeightEntryEntity
import com.gabagool.app.data.network.BarcodeLookupResult
import com.gabagool.app.data.network.OpenFoodFactsClient
import com.gabagool.app.domain.NutritionCalculator
import com.gabagool.app.domain.RetroactiveUnitPolicy
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class GabagoolRepository(
    private val db: GabagoolDatabase,
    private val offClient: OpenFoodFactsClient = OpenFoodFactsClient()
) {
    private val foodDao = db.foodDao()
    private val logDao = db.foodLogDao()
    private val weightDao = db.weightDao()
    private val reminderDao = db.reminderDao()
    private val settingsDao = db.settingsDao()

    suspend fun ensureSeeded() {
        if (settingsDao.getSettingsOnce() == null) {
            settingsDao.upsert(AppSettingsEntity())
        }
        if (foodDao.count() == 0) {
            foodDao.insertAll(SeedFoods.initialFoods())
        }
    }

    // Settings
    fun observeSettings(): Flow<AppSettingsEntity> =
        settingsDao.observeSettings().map { it ?: AppSettingsEntity() }

    suspend fun getSettingsOnce(): AppSettingsEntity =
        settingsDao.getSettingsOnce() ?: AppSettingsEntity()

    suspend fun saveSettings(settings: AppSettingsEntity) {
        settingsDao.upsert(settings.copy(id = 1))
    }

    /** Read-modify-write in one transaction, so two quick taps can't overwrite each other. */
    suspend fun updateSettings(transform: (AppSettingsEntity) -> AppSettingsEntity) {
        db.withTransaction { saveSettings(transform(getSettingsOnce())) }
    }

    // Foods
    fun observeAllFoods(): Flow<List<FoodItemEntity>> = foodDao.observeAllFoods()
    fun observeSolverStaples(): Flow<List<FoodItemEntity>> = foodDao.observeSolverStaples()

    fun rankFoodsForQuery(foods: List<FoodItemEntity>, rawQuery: String): List<FoodItemEntity> {
        val q = rawQuery.trim().lowercase()
        if (q.isEmpty()) return foods
        val words = q.split(Regex("\\s+"))

        return foods.mapNotNull { food ->
            val aliases = food.aliasList()
            val nameEn = food.nameEn.lowercase()
            val nameDe = food.nameDe?.lowercase().orEmpty()
            val brand = food.brand?.lowercase().orEmpty()

            val matchScore = when {
                aliases.any { it == q } -> 1000
                aliases.any { it.startsWith(q) } -> 700
                nameEn.startsWith(q) || nameDe.startsWith(q) -> 500
                nameEn.contains(q) || nameDe.contains(q) -> 300
                brand.contains(q) || aliases.any { it.contains(q) } -> 150
                words.size > 1 && words.all { w ->
                    nameEn.contains(w) || nameDe.contains(w) || brand.contains(w) || aliases.any { it.contains(w) }
                } -> 100
                else -> 0
            }
            if (matchScore == 0) null else food to (matchScore + food.useCount.coerceAtMost(200))
        }
            .sortedByDescending { it.second }
            .map { it.first }
    }

    /** Updates in place when the food exists: a REPLACE insert would delete the row and its recipe ingredients. */
    suspend fun saveFood(food: FoodItemEntity): Long {
        val stamped = food.copy(updatedAtEpochMs = System.currentTimeMillis())
        if (food.id == 0L) return foodDao.insert(stamped)
        foodDao.update(stamped)
        return food.id
    }

    /**
     * Backwards-compatible food & unit update.
     * When a user edits a food's default portion weight or per-100g nutrition,
     * historical FoodLogs referencing this food can be retroactively adjusted cleanly.
     */
    suspend fun updateFoodWithRetroactivePolicy(
        updatedFood: FoodItemEntity,
        oldDefaultPortionLabel: String?,
        policy: RetroactiveUnitPolicy
    ) {
        db.withTransaction {
            val previous = foodDao.getById(updatedFood.id)
            foodDao.update(updatedFood.copy(updatedAtEpochMs = System.currentTimeMillis()))

            if (policy == RetroactiveUnitPolicy.KEEP_SNAPSHOT_UNCHANGED) return@withTransaction
            // Editing only a name or alias must not touch history the user chose to keep earlier.
            if (previous != null && previous.hasSameNutritionAndPortionAs(updatedFood)) return@withTransaction

            val pastLogs = logDao.getLogsForFoodOnce(updatedFood.id)
            if (pastLogs.isEmpty()) return@withTransaction

            val newPortionGrams = updatedFood.defaultPortionGrams?.takeIf { it > 0.0 }
            val newPortionLabel = updatedFood.defaultPortionLabel?.takeIf { it.isNotBlank() }

            val adjustedLogs = pastLogs.map { log ->
                val usedDefaultPortion = !oldDefaultPortionLabel.isNullOrBlank() &&
                    log.unitLabel.equals(oldDefaultPortionLabel, ignoreCase = true)

                val newCanonicalGrams: Double
                val newInputQuantity: Double
                val newUnitLabel: String
                val newGramsPerUnit: Double

                if (usedDefaultPortion && newPortionGrams != null && newPortionLabel != null) {
                    when (policy) {
                        RetroactiveUnitPolicy.KEEP_CANONICAL_GRAMS -> {
                            newCanonicalGrams = log.canonicalGrams
                            newInputQuantity = log.canonicalGrams / newPortionGrams
                            newUnitLabel = newPortionLabel
                            newGramsPerUnit = newPortionGrams
                        }
                        RetroactiveUnitPolicy.RECALCULATE_CANONICAL_GRAMS -> {
                            newCanonicalGrams = log.inputQuantity * newPortionGrams
                            newInputQuantity = log.inputQuantity
                            newUnitLabel = newPortionLabel
                            newGramsPerUnit = newPortionGrams
                        }
                        RetroactiveUnitPolicy.KEEP_SNAPSHOT_UNCHANGED -> {
                            newCanonicalGrams = log.canonicalGrams
                            newInputQuantity = log.inputQuantity
                            newUnitLabel = log.unitLabel
                            newGramsPerUnit = log.gramsPerUnitAtLogTime
                        }
                    }
                } else {
                    newCanonicalGrams = log.canonicalGrams
                    newInputQuantity = log.inputQuantity
                    newUnitLabel = log.unitLabel
                    newGramsPerUnit = log.gramsPerUnitAtLogTime
                }

                val macros = NutritionCalculator.macrosForGrams(
                    grams = newCanonicalGrams,
                    kcalPer100g = updatedFood.kcalPer100g,
                    proteinPer100g = updatedFood.proteinPer100g,
                    carbsPer100g = updatedFood.carbsPer100g,
                    fatPer100g = updatedFood.fatPer100g,
                    fiberPer100g = updatedFood.fiberPer100g
                )

                log.copy(
                    labelSnapshot = updatedFood.displayName(),
                    canonicalGrams = newCanonicalGrams,
                    inputQuantity = newInputQuantity,
                    unitLabel = newUnitLabel,
                    gramsPerUnitAtLogTime = newGramsPerUnit,
                    kcal = macros.kcal,
                    proteinG = macros.proteinG,
                    carbsG = macros.carbsG,
                    fatG = macros.fatG,
                    fiberG = macros.fiberG
                )
            }

            logDao.updateAll(adjustedLogs)
        }
    }

    suspend fun deleteFood(food: FoodItemEntity) {
        foodDao.delete(food)
    }

    /**
     * Batch-cook / pot-weight recipe creation.
     * Sums raw ingredient nutrition and divides by cookedYieldGrams so any scooped gram weight
     * from the finished pot logs with exact per-100g macros.
     */
    suspend fun createBatchCookRecipe(
        name: String,
        cookedYieldGrams: Double?,
        ingredients: List<Pair<FoodItemEntity, Double>>
    ): Long {
        require(ingredients.isNotEmpty()) { "Recipe needs at least one ingredient" }
        var totalKcal = 0.0
        var totalProtein = 0.0
        var totalCarbs = 0.0
        var totalFat = 0.0
        var totalFiber = 0.0
        var totalRawGrams = 0.0

        for ((food, grams) in ingredients) {
            val m = NutritionCalculator.macrosForGrams(
                grams = grams,
                kcalPer100g = food.kcalPer100g,
                proteinPer100g = food.proteinPer100g,
                carbsPer100g = food.carbsPer100g,
                fatPer100g = food.fatPer100g,
                fiberPer100g = food.fiberPer100g
            )
            totalKcal += m.kcal
            totalProtein += m.proteinG
            totalCarbs += m.carbsG
            totalFat += m.fatG
            totalFiber += m.fiberG
            totalRawGrams += grams
        }

        val finalYield = (cookedYieldGrams?.takeIf { it > 0.0 } ?: totalRawGrams).coerceAtLeast(1.0)
        val scaleTo100 = 100.0 / finalYield

        val recipeFood = FoodItemEntity(
            nameEn = name.trim(),
            nameDe = name.trim(),
            kcalPer100g = totalKcal * scaleTo100,
            proteinPer100g = totalProtein * scaleTo100,
            carbsPer100g = totalCarbs * scaleTo100,
            fatPer100g = totalFat * scaleTo100,
            fiberPer100g = totalFiber * scaleTo100,
            defaultPortionLabel = "portion",
            defaultPortionGrams = (finalYield / 4.0).coerceAtLeast(50.0),
            isRecipe = true,
            cookedYieldGrams = finalYield,
            source = "RECIPE"
        )

        return db.withTransaction {
            val recipeId = foodDao.insert(recipeFood)
            val rows = ingredients.map { (food, grams) ->
                RecipeIngredientEntity(
                    recipeFoodId = recipeId,
                    ingredientFoodId = food.id,
                    ingredientNameSnapshot = food.displayName(),
                    rawGrams = grams
                )
            }
            foodDao.insertRecipeIngredients(rows)
            recipeId
        }
    }

    // Meal presets
    fun observeMealPresets(): Flow<List<MealPresetEntity>> = foodDao.observeMealPresets()
    fun observeAllPresetItems(): Flow<List<MealPresetItemEntity>> = foodDao.observeAllPresetItems()

    suspend fun getPresetItems(presetId: Long): List<MealPresetItemEntity> =
        foodDao.getPresetItems(presetId)

    suspend fun savePresetFromLogs(name: String, logs: List<FoodLogEntity>): Long {
        val validLogs = logs.filter { it.foodId != null }
        require(validLogs.isNotEmpty()) { "No loggable items to save as preset" }
        return db.withTransaction {
            val presetId = foodDao.insertPreset(MealPresetEntity(name = name.trim()))
            val items = validLogs.map { log ->
                MealPresetItemEntity(
                    presetId = presetId,
                    foodId = log.foodId!!,
                    foodNameSnapshot = log.labelSnapshot,
                    canonicalGrams = log.canonicalGrams,
                    unitLabel = log.unitLabel,
                    inputQuantity = log.inputQuantity
                )
            }
            foodDao.insertPresetItems(items)
            presetId
        }
    }

    /** Returns the new log ids. Shorter than the preset if some of its foods were deleted since. */
    suspend fun logMealPreset(presetId: Long, logicalDate: String, multiplier: Double = 1.0): List<Long> {
        val items = foodDao.getPresetItems(presetId)
        val ids = mutableListOf<Long>()
        for (item in items) {
            val food = foodDao.getById(item.foodId) ?: continue
            val grams = item.canonicalGrams * multiplier
            val qty = item.inputQuantity * multiplier
            ids += logFood(
                food = food,
                logicalDate = logicalDate,
                canonicalGrams = grams,
                inputQuantity = qty,
                unitLabel = item.unitLabel,
                gramsPerUnit = if (qty > 0) grams / qty else 1.0
            )
        }
        return ids
    }

    suspend fun restoreMealPreset(preset: MealPresetEntity, items: List<MealPresetItemEntity>) {
        db.withTransaction {
            val presetId = foodDao.insertPreset(preset.copy(id = 0))
            foodDao.insertPresetItems(items.map { it.copy(id = 0, presetId = presetId) })
        }
    }

    suspend fun deleteMealPreset(preset: MealPresetEntity) = foodDao.deletePreset(preset)

    // Barcode lookup (Local DB first -> Open Food Facts fallback)
    suspend fun lookupBarcode(barcode: String): BarcodeLookupResult {
        val cleaned = barcode.trim()
        val local = foodDao.getByBarcode(cleaned)
        if (local != null) {
            return BarcodeLookupResult.Found(local, fromLocalDb = true)
        }
        return offClient.fetchProduct(cleaned)
    }

    // Food Logging
    fun observeLogsForDate(logicalDate: String): Flow<List<FoodLogEntity>> =
        logDao.observeLogsForDate(logicalDate)

    fun observeDailyKcalRange(startIso: String, endIso: String) =
        logDao.observeDailyKcalRange(startIso, endIso)

    fun observeAllDailyKcal() = logDao.observeAllDailyKcal()

    suspend fun logFood(
        food: FoodItemEntity,
        logicalDate: String,
        canonicalGrams: Double,
        inputQuantity: Double = canonicalGrams,
        unitLabel: String = "g",
        gramsPerUnit: Double = 1.0
    ): Long {
        val now = System.currentTimeMillis()
        val macros = NutritionCalculator.macrosForGrams(
            grams = canonicalGrams,
            kcalPer100g = food.kcalPer100g,
            proteinPer100g = food.proteinPer100g,
            carbsPer100g = food.carbsPer100g,
            fatPer100g = food.fatPer100g,
            fiberPer100g = food.fiberPer100g
        )
        val entry = FoodLogEntity(
            logicalDate = logicalDate,
            loggedAtEpochMs = now,
            foodId = food.id,
            labelSnapshot = food.displayName(),
            canonicalGrams = canonicalGrams,
            inputQuantity = inputQuantity,
            unitLabel = unitLabel,
            gramsPerUnitAtLogTime = gramsPerUnit,
            kcal = macros.kcal,
            proteinG = macros.proteinG,
            carbsG = macros.carbsG,
            fatG = macros.fatG,
            fiberG = macros.fiberG,
            isQuickEstimate = false
        )
        return db.withTransaction {
            val id = logDao.insert(entry)
            foodDao.recordUsage(food.id, now)
            id
        }
    }

    suspend fun logQuickEstimate(
        logicalDate: String,
        label: String,
        kcal: Double,
        proteinG: Double = 0.0,
        carbsG: Double = 0.0,
        fatG: Double = 0.0,
        fiberG: Double = 0.0
    ): Long {
        val entry = FoodLogEntity(
            logicalDate = logicalDate,
            loggedAtEpochMs = System.currentTimeMillis(),
            foodId = null,
            labelSnapshot = label.ifBlank { "Quick Estimate" },
            canonicalGrams = 0.0,
            inputQuantity = 1.0,
            unitLabel = "est",
            gramsPerUnitAtLogTime = 0.0,
            kcal = kcal,
            proteinG = proteinG,
            carbsG = carbsG,
            fatG = fatG,
            fiberG = fiberG,
            isQuickEstimate = true
        )
        return logDao.insert(entry)
    }

    suspend fun copyLogsFromDate(sourceLogicalDate: String, targetLogicalDate: String): List<Long> {
        val sourceLogs = logDao.getLogsForDateOnce(sourceLogicalDate)
        if (sourceLogs.isEmpty()) return emptyList()
        val now = System.currentTimeMillis()
        val copies = sourceLogs.mapIndexed { idx, log ->
            log.copy(
                id = 0,
                logicalDate = targetLogicalDate,
                loggedAtEpochMs = now + idx
            )
        }
        return logDao.insertAll(copies)
    }

    suspend fun updateLog(log: FoodLogEntity) = logDao.update(log)
    suspend fun deleteLog(log: FoodLogEntity) = logDao.delete(log)
    suspend fun deleteLogs(ids: List<Long>) = logDao.deleteByIds(ids)

    /** Puts a deleted log back under a fresh id, so list rows never inherit the old swiped-away state. */
    suspend fun restoreLog(log: FoodLogEntity) = logDao.insert(log.copy(id = 0))

    // Day State (Maintenance Day toggle)
    fun observeDayState(logicalDate: String): Flow<DayStateEntity?> =
        logDao.observeDayState(logicalDate)

    fun observeDayStatesRange(startIso: String, endIso: String): Flow<List<DayStateEntity>> =
        logDao.observeDayStatesRange(startIso, endIso)

    suspend fun toggleMaintenanceDay(logicalDate: String, enable: Boolean) {
        logDao.upsertDayState(DayStateEntity(logicalDate = logicalDate, isMaintenanceDay = enable))
    }

    // Weight
    fun observeAllWeights(): Flow<List<WeightEntryEntity>> = weightDao.observeAllWeights()

    suspend fun logWeight(dateIso: String, weightKg: Double, note: String? = null): Long {
        return weightDao.insert(
            WeightEntryEntity(
                dateIso = dateIso,
                recordedAtEpochMs = System.currentTimeMillis(),
                weightKg = weightKg,
                note = note?.takeIf { it.isNotBlank() }
            )
        )
    }

    suspend fun deleteWeight(entry: WeightEntryEntity) = weightDao.delete(entry)
    suspend fun restoreWeight(entry: WeightEntryEntity) = weightDao.insert(entry.copy(id = 0))

    // Reminders
    fun observeAllReminders(): Flow<List<ReminderEntity>> = reminderDao.observeAllReminders()
    suspend fun getAllRemindersOnce(): List<ReminderEntity> = reminderDao.getAllRemindersOnce()
    suspend fun saveReminder(reminder: ReminderEntity): Long = reminderDao.insert(reminder)
    suspend fun updateReminder(reminder: ReminderEntity) = reminderDao.update(reminder)
    suspend fun deleteReminder(reminder: ReminderEntity) = reminderDao.delete(reminder)
}
