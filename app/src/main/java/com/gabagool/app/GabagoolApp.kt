package com.gabagool.app

import android.app.Application
import com.gabagool.app.data.GabagoolRepository
import com.gabagool.app.data.backup.BackupManager
import com.gabagool.app.data.db.GabagoolDatabase
import com.gabagool.app.reminders.ReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class GabagoolApp : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    lateinit var database: GabagoolDatabase
        private set
    lateinit var repository: GabagoolRepository
        private set
    lateinit var backupManager: BackupManager
        private set

    override fun onCreate() {
        super.onCreate()
        database = GabagoolDatabase.getInstance(this)
        repository = GabagoolRepository(database)
        backupManager = BackupManager(database)
        ReminderScheduler.ensureChannel(this)

        appScope.launch {
            repository.ensureSeeded()
            val reminders = repository.getAllRemindersOnce()
            ReminderScheduler.rescheduleAll(this@GabagoolApp, reminders)
        }
    }
}
