package com.gabagool.app.data.backup

import androidx.room.withTransaction
import com.gabagool.app.BuildConfig
import com.gabagool.app.data.db.AppSettingsEntity
import com.gabagool.app.data.db.DatabaseMigrations
import com.gabagool.app.data.db.DayStateEntity
import com.gabagool.app.data.db.FoodItemEntity
import com.gabagool.app.data.db.FoodLogEntity
import com.gabagool.app.data.db.GabagoolDatabase
import com.gabagool.app.data.db.MealPresetEntity
import com.gabagool.app.data.db.MealPresetItemEntity
import com.gabagool.app.data.db.RecipeIngredientEntity
import com.gabagool.app.data.db.ReminderEntity
import com.gabagool.app.data.db.WeightEntryEntity
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

@Serializable
data class GabagoolBackup(
    val schemaVersion: Int = DatabaseMigrations.CURRENT_SCHEMA_VERSION,
    val appVersion: String = BuildConfig.VERSION_NAME,
    val exportedAtEpochMs: Long = System.currentTimeMillis(),
    val settings: AppSettingsEntity = AppSettingsEntity(),
    val foods: List<FoodItemEntity> = emptyList(),
    val recipeIngredients: List<RecipeIngredientEntity> = emptyList(),
    val mealPresets: List<MealPresetEntity> = emptyList(),
    val mealPresetItems: List<MealPresetItemEntity> = emptyList(),
    val foodLogs: List<FoodLogEntity> = emptyList(),
    val dayStates: List<DayStateEntity> = emptyList(),
    val weightEntries: List<WeightEntryEntity> = emptyList(),
    val reminders: List<ReminderEntity> = emptyList()
)

data class BackupRestoreSummary(
    val foodsRestored: Int,
    val logsRestored: Int,
    val weightsRestored: Int,
    val remindersRestored: Int,
    val sourceSchemaVersion: Int
)

/**
 * Forward- and backwards-compatible versioned JSON backup/restore engine.
 * Supports migrating older backup payloads cleanly into the current schema.
 */
class BackupManager(private val db: GabagoolDatabase) {

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    suspend fun exportToJson(): String {
        val backup = GabagoolBackup(
            schemaVersion = DatabaseMigrations.CURRENT_SCHEMA_VERSION,
            appVersion = BuildConfig.VERSION_NAME,
            exportedAtEpochMs = System.currentTimeMillis(),
            settings = db.settingsDao().getSettingsOnce() ?: AppSettingsEntity(),
            foods = db.foodDao().getAllFoodsOnce(),
            recipeIngredients = db.foodDao().getAllRecipeIngredientsOnce(),
            mealPresets = db.foodDao().getAllMealPresetsOnce(),
            mealPresetItems = db.foodDao().getAllPresetItemsOnce(),
            foodLogs = db.foodLogDao().getAllLogsOnce(),
            dayStates = db.foodLogDao().getAllDayStatesOnce(),
            weightEntries = db.weightDao().getAllWeightsOnce(),
            reminders = db.reminderDao().getAllRemindersOnce()
        )
        return json.encodeToString(backup)
    }

    fun parseAndMigrate(rawJson: String): GabagoolBackup {
        val rootObj = json.parseToJsonElement(rawJson).jsonObject
        val sourceVersion = rootObj["schemaVersion"]?.jsonPrimitive?.intOrNull ?: 1
        val migratedObj = migrateJsonObject(rootObj, sourceVersion)
        return json.decodeFromJsonElement(GabagoolBackup.serializer(), migratedObj)
    }

    suspend fun importFromJson(rawJson: String): BackupRestoreSummary {
        val backup = parseAndMigrate(rawJson)
        db.withTransaction {
            db.foodLogDao().clearAll()
            db.foodLogDao().clearAllDayStates()
            db.weightDao().clearAll()
            db.reminderDao().clearAll()
            db.foodDao().clearAllPresets()
            db.foodDao().clearAll()

            db.settingsDao().upsert(backup.settings.copy(id = 1))
            if (backup.foods.isNotEmpty()) db.foodDao().insertAll(backup.foods)
            if (backup.recipeIngredients.isNotEmpty()) db.foodDao().insertRecipeIngredients(backup.recipeIngredients)
            backup.mealPresets.forEach { db.foodDao().insertPreset(it) }
            if (backup.mealPresetItems.isNotEmpty()) db.foodDao().insertPresetItems(backup.mealPresetItems)
            if (backup.foodLogs.isNotEmpty()) db.foodLogDao().insertAll(backup.foodLogs)
            if (backup.dayStates.isNotEmpty()) db.foodLogDao().insertAllDayStates(backup.dayStates)
            if (backup.weightEntries.isNotEmpty()) db.weightDao().insertAll(backup.weightEntries)
            if (backup.reminders.isNotEmpty()) db.reminderDao().insertAll(backup.reminders)
        }
        return BackupRestoreSummary(
            foodsRestored = backup.foods.size,
            logsRestored = backup.foodLogs.size,
            weightsRestored = backup.weightEntries.size,
            remindersRestored = backup.reminders.size,
            sourceSchemaVersion = backup.schemaVersion
        )
    }

    /**
     * Stepwise JSON migration hook for future schema versions (v1 -> v2 -> ...).
     */
    private fun migrateJsonObject(source: JsonObject, fromVersion: Int): JsonObject {
        var current = source
        var version = fromVersion
        while (version < DatabaseMigrations.CURRENT_SCHEMA_VERSION) {
            current = when (version) {
                // Future v1 -> v2 transforms live here
                else -> current
            }
            version++
        }
        return current
    }
}
