package com.gabagool.app.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.gabagool.app.domain.EnergyUnit
import com.gabagool.app.domain.FoodMassUnit
import com.gabagool.app.domain.WeightUnit
import kotlinx.serialization.Serializable

@Serializable
@Entity(
    tableName = "food_items",
    indices = [
        Index(value = ["barcode"]),
        Index(value = ["nameEn"]),
        Index(value = ["nameDe"])
    ]
)
data class FoodItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nameEn: String,
    val nameDe: String? = null,
    val brand: String? = null,
    val barcode: String? = null,
    val aliasesCsv: String = "",
    val kcalPer100g: Double,
    val proteinPer100g: Double,
    val carbsPer100g: Double,
    val fatPer100g: Double,
    val fiberPer100g: Double = 0.0,
    val defaultPortionLabel: String? = null,
    val defaultPortionGrams: Double? = null,
    val isSolverStaple: Boolean = false,
    val isRecipe: Boolean = false,
    val cookedYieldGrams: Double? = null,
    val source: String = "USER",
    val useCount: Int = 0,
    val lastUsedAtEpochMs: Long = 0L,
    val updatedAtEpochMs: Long = System.currentTimeMillis()
) {
    fun aliasList(): List<String> = aliasesCsv
        .split(",")
        .map { it.trim().lowercase() }
        .filter { it.isNotEmpty() }

    /** True when nothing that past logs were calculated from has changed. */
    fun hasSameNutritionAndPortionAs(other: FoodItemEntity): Boolean =
        kcalPer100g == other.kcalPer100g &&
            proteinPer100g == other.proteinPer100g &&
            carbsPer100g == other.carbsPer100g &&
            fatPer100g == other.fatPer100g &&
            fiberPer100g == other.fiberPer100g &&
            defaultPortionLabel == other.defaultPortionLabel &&
            defaultPortionGrams == other.defaultPortionGrams

    fun displayName(preferGerman: Boolean = false): String {
        val base = if (preferGerman && !nameDe.isNullOrBlank()) nameDe else nameEn
        return if (!brand.isNullOrBlank()) "$base ($brand)" else base
    }
}

@Serializable
@Entity(
    tableName = "recipe_ingredients",
    foreignKeys = [
        ForeignKey(
            entity = FoodItemEntity::class,
            parentColumns = ["id"],
            childColumns = ["recipeFoodId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["recipeFoodId"])]
)
data class RecipeIngredientEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val recipeFoodId: Long,
    val ingredientFoodId: Long,
    val ingredientNameSnapshot: String,
    val rawGrams: Double
)

@Serializable
@Entity(tableName = "meal_presets")
data class MealPresetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val updatedAtEpochMs: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "meal_preset_items",
    foreignKeys = [
        ForeignKey(
            entity = MealPresetEntity::class,
            parentColumns = ["id"],
            childColumns = ["presetId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["presetId"])]
)
data class MealPresetItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val presetId: Long,
    val foodId: Long,
    val foodNameSnapshot: String,
    val canonicalGrams: Double,
    val unitLabel: String,
    val inputQuantity: Double
)

@Serializable
@Entity(
    tableName = "food_logs",
    indices = [
        Index(value = ["logicalDate"]),
        Index(value = ["foodId"])
    ]
)
data class FoodLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val logicalDate: String,
    val loggedAtEpochMs: Long,
    val foodId: Long? = null,
    val labelSnapshot: String,
    val canonicalGrams: Double,
    val inputQuantity: Double,
    val unitLabel: String,
    val gramsPerUnitAtLogTime: Double,
    val kcal: Double,
    val proteinG: Double,
    val carbsG: Double,
    val fatG: Double,
    val fiberG: Double,
    val isQuickEstimate: Boolean = false
) {
    /** Same food, different amount: scales quantity and every nutrient together. */
    fun scaledBy(factor: Double): FoodLogEntity = copy(
        canonicalGrams = canonicalGrams * factor,
        // An estimate is always "1 est"; only its numbers change.
        inputQuantity = if (isQuickEstimate) inputQuantity else inputQuantity * factor,
        kcal = kcal * factor,
        proteinG = proteinG * factor,
        carbsG = carbsG * factor,
        fatG = fatG * factor,
        fiberG = fiberG * factor
    )
}

@Serializable
@Entity(tableName = "day_states")
data class DayStateEntity(
    @PrimaryKey val logicalDate: String,
    val isMaintenanceDay: Boolean = false,
    val note: String? = null
)

@Serializable
@Entity(
    tableName = "weight_entries",
    indices = [Index(value = ["dateIso"])]
)
data class WeightEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dateIso: String,
    val recordedAtEpochMs: Long,
    val weightKg: Double,
    val note: String? = null
)

@Serializable
@Entity(tableName = "reminders")
data class ReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val message: String,
    val hour: Int,
    val minute: Int,
    /** Bitmask: Mon=1, Tue=2, Wed=4, Thu=8, Fri=16, Sat=32, Sun=64. 127 = Daily. */
    val daysOfWeekMask: Int = 127,
    val enabled: Boolean = true
)

@Serializable
@Entity(tableName = "app_settings")
data class AppSettingsEntity(
    @PrimaryKey val id: Int = 1,
    val dailyTargetKcal: Int = 1900,
    val maintenanceKcal: Int = 2400,
    val proteinTargetG: Int = 150,
    val fiberTargetG: Int = 35,
    val rolloverHour: Int = 4,
    val rpgHudMode: Boolean = true,
    val weightUnit: String = WeightUnit.KG.name,
    val foodMassUnit: String = FoodMassUnit.G.name,
    val energyUnit: String = EnergyUnit.KCAL.name,
    val languageCode: String = "en"
) {
    fun weightUnitEnum(): WeightUnit =
        runCatching { WeightUnit.valueOf(weightUnit) }.getOrDefault(WeightUnit.KG)

    fun foodMassUnitEnum(): FoodMassUnit =
        runCatching { FoodMassUnit.valueOf(foodMassUnit) }.getOrDefault(FoodMassUnit.G)

    fun energyUnitEnum(): EnergyUnit =
        runCatching { EnergyUnit.valueOf(energyUnit) }.getOrDefault(EnergyUnit.KCAL)
}
