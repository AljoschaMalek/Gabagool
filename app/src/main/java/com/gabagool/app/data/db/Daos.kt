package com.gabagool.app.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface FoodDao {
    @Query("SELECT * FROM food_items ORDER BY useCount DESC, nameEn ASC")
    fun observeAllFoods(): Flow<List<FoodItemEntity>>

    @Query("SELECT * FROM food_items ORDER BY useCount DESC, nameEn ASC")
    suspend fun getAllFoodsOnce(): List<FoodItemEntity>

    @Query("SELECT * FROM food_items WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): FoodItemEntity?

    @Query("SELECT * FROM food_items WHERE barcode = :barcode LIMIT 1")
    suspend fun getByBarcode(barcode: String): FoodItemEntity?

    @Query("SELECT * FROM food_items WHERE isSolverStaple = 1 ORDER BY useCount DESC, nameEn ASC")
    fun observeSolverStaples(): Flow<List<FoodItemEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(food: FoodItemEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(foods: List<FoodItemEntity>)

    @Update
    suspend fun update(food: FoodItemEntity)

    @Delete
    suspend fun delete(food: FoodItemEntity)

    @Query("UPDATE food_items SET useCount = useCount + 1, lastUsedAtEpochMs = :now WHERE id = :id")
    suspend fun recordUsage(id: Long, now: Long)

    @Query("SELECT COUNT(*) FROM food_items")
    suspend fun count(): Int

    @Query("DELETE FROM food_items")
    suspend fun clearAll()

    // Recipes
    @Query("SELECT * FROM recipe_ingredients WHERE recipeFoodId = :recipeFoodId")
    suspend fun getRecipeIngredients(recipeFoodId: Long): List<RecipeIngredientEntity>

    @Query("SELECT * FROM recipe_ingredients")
    suspend fun getAllRecipeIngredientsOnce(): List<RecipeIngredientEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecipeIngredients(items: List<RecipeIngredientEntity>)

    @Query("DELETE FROM recipe_ingredients WHERE recipeFoodId = :recipeFoodId")
    suspend fun deleteRecipeIngredients(recipeFoodId: Long)

    // Meal presets
    @Query("SELECT * FROM meal_presets ORDER BY updatedAtEpochMs DESC")
    fun observeMealPresets(): Flow<List<MealPresetEntity>>

    @Query("SELECT * FROM meal_presets")
    suspend fun getAllMealPresetsOnce(): List<MealPresetEntity>

    @Query("SELECT * FROM meal_preset_items WHERE presetId = :presetId")
    suspend fun getPresetItems(presetId: Long): List<MealPresetItemEntity>

    @Query("SELECT * FROM meal_preset_items")
    fun observeAllPresetItems(): Flow<List<MealPresetItemEntity>>

    @Query("SELECT * FROM meal_preset_items")
    suspend fun getAllPresetItemsOnce(): List<MealPresetItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPreset(preset: MealPresetEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPresetItems(items: List<MealPresetItemEntity>)

    @Delete
    suspend fun deletePreset(preset: MealPresetEntity)

    @Query("DELETE FROM meal_presets")
    suspend fun clearAllPresets()
}

data class DailyKcalRow(
    val logicalDate: String,
    val totalKcal: Double
)

@Dao
interface FoodLogDao {
    @Query("SELECT * FROM food_logs WHERE logicalDate = :logicalDate ORDER BY loggedAtEpochMs DESC")
    fun observeLogsForDate(logicalDate: String): Flow<List<FoodLogEntity>>

    @Query("SELECT * FROM food_logs WHERE logicalDate = :logicalDate ORDER BY loggedAtEpochMs ASC")
    suspend fun getLogsForDateOnce(logicalDate: String): List<FoodLogEntity>

    @Query("SELECT * FROM food_logs WHERE foodId = :foodId")
    suspend fun getLogsForFoodOnce(foodId: Long): List<FoodLogEntity>

    @Query(
        "SELECT logicalDate, SUM(kcal) as totalKcal FROM food_logs " +
            "WHERE logicalDate >= :startDateIso AND logicalDate <= :endDateIso " +
            "GROUP BY logicalDate"
    )
    fun observeDailyKcalRange(startDateIso: String, endDateIso: String): Flow<List<DailyKcalRow>>

    @Query("SELECT logicalDate, SUM(kcal) as totalKcal FROM food_logs GROUP BY logicalDate")
    fun observeAllDailyKcal(): Flow<List<DailyKcalRow>>

    @Query("SELECT * FROM food_logs")
    suspend fun getAllLogsOnce(): List<FoodLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(log: FoodLogEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(logs: List<FoodLogEntity>): List<Long>

    @Update
    suspend fun update(log: FoodLogEntity)

    @Query("DELETE FROM food_logs WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

    @Update
    suspend fun updateAll(logs: List<FoodLogEntity>)

    @Delete
    suspend fun delete(log: FoodLogEntity)

    @Query("DELETE FROM food_logs")
    suspend fun clearAll()

    // Day states
    @Query("SELECT * FROM day_states WHERE logicalDate = :logicalDate LIMIT 1")
    fun observeDayState(logicalDate: String): Flow<DayStateEntity?>

    @Query("SELECT * FROM day_states WHERE logicalDate >= :startDateIso AND logicalDate <= :endDateIso")
    fun observeDayStatesRange(startDateIso: String, endDateIso: String): Flow<List<DayStateEntity>>

    @Query("SELECT * FROM day_states")
    suspend fun getAllDayStatesOnce(): List<DayStateEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDayState(state: DayStateEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllDayStates(states: List<DayStateEntity>)

    @Query("DELETE FROM day_states")
    suspend fun clearAllDayStates()
}

@Dao
interface WeightDao {
    @Query("SELECT * FROM weight_entries ORDER BY dateIso ASC, recordedAtEpochMs ASC")
    fun observeAllWeights(): Flow<List<WeightEntryEntity>>

    @Query("SELECT * FROM weight_entries ORDER BY dateIso ASC")
    suspend fun getAllWeightsOnce(): List<WeightEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: WeightEntryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entries: List<WeightEntryEntity>)

    @Delete
    suspend fun delete(entry: WeightEntryEntity)

    @Query("DELETE FROM weight_entries")
    suspend fun clearAll()
}

@Dao
interface ReminderDao {
    @Query("SELECT * FROM reminders ORDER BY hour ASC, minute ASC")
    fun observeAllReminders(): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders")
    suspend fun getAllRemindersOnce(): List<ReminderEntity>

    @Query("SELECT * FROM reminders WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): ReminderEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(reminder: ReminderEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(reminders: List<ReminderEntity>)

    @Update
    suspend fun update(reminder: ReminderEntity)

    @Delete
    suspend fun delete(reminder: ReminderEntity)

    @Query("DELETE FROM reminders")
    suspend fun clearAll()
}

@Dao
interface SettingsDao {
    @Query("SELECT * FROM app_settings WHERE id = 1 LIMIT 1")
    fun observeSettings(): Flow<AppSettingsEntity?>

    @Query("SELECT * FROM app_settings WHERE id = 1 LIMIT 1")
    suspend fun getSettingsOnce(): AppSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(settings: AppSettingsEntity)
}
