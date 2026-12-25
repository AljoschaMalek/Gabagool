package com.gabagool.app.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        FoodItemEntity::class,
        RecipeIngredientEntity::class,
        MealPresetEntity::class,
        MealPresetItemEntity::class,
        FoodLogEntity::class,
        DayStateEntity::class,
        WeightEntryEntity::class,
        ReminderEntity::class,
        AppSettingsEntity::class
    ],
    version = DatabaseMigrations.CURRENT_SCHEMA_VERSION,
    exportSchema = true
)
abstract class GabagoolDatabase : RoomDatabase() {
    abstract fun foodDao(): FoodDao
    abstract fun foodLogDao(): FoodLogDao
    abstract fun weightDao(): WeightDao
    abstract fun reminderDao(): ReminderDao
    abstract fun settingsDao(): SettingsDao

    companion object {
        @Volatile
        private var INSTANCE: GabagoolDatabase? = null

        fun getInstance(context: Context): GabagoolDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    GabagoolDatabase::class.java,
                    "gabagool.db"
                )
                    .addMigrations(*DatabaseMigrations.ALL)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
