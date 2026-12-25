package com.gabagool.app.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.gabagool.app.data.db.GabagoolDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootRescheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val reminders = GabagoolDatabase.getInstance(context)
                    .reminderDao()
                    .getAllRemindersOnce()
                ReminderScheduler.rescheduleAll(context, reminders)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
