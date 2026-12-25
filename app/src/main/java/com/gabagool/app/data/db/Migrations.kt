package com.gabagool.app.data.db

import androidx.room.migration.Migration

/**
 * Explicit Room database migrations registry.
 * Never use fallbackToDestructiveMigration() in production: every schema bump
 * adds an explicit Migration(N, N + 1) here so user history stays intact across versions.
 */
object DatabaseMigrations {
    const val CURRENT_SCHEMA_VERSION = 1

    val ALL: Array<Migration> = arrayOf(
        // Future example:
        // object : Migration(1, 2) { override fun migrate(db: SupportSQLiteDatabase) { ... } }
    )
}
