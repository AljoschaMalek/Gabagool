package com.gabagool.app.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.gabagool.app.data.db.GabagoolDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Alarms are lost on reboot and app update, and point at the wrong moment after a clock or time zone change. */
class BootRescheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in HANDLED_ACTIONS) return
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

    private companion object {
        val HANDLED_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_TIME_CHANGED
        )
    }
}
