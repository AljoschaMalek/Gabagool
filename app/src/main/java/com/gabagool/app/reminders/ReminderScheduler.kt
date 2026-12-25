package com.gabagool.app.reminders

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.gabagool.app.R
import com.gabagool.app.data.db.ReminderEntity
import java.time.DayOfWeek
import java.time.ZoneId
import java.time.ZonedDateTime

object ReminderScheduler {
    const val CHANNEL_ID = "gabagool_reminders"
    const val EXTRA_REMINDER_ID = "extra_reminder_id"
    const val EXTRA_REMINDER_TITLE = "extra_reminder_title"
    const val EXTRA_REMINDER_MESSAGE = "extra_reminder_message"

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.reminder_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = context.getString(R.string.reminder_channel_desc)
        }
        manager.createNotificationChannel(channel)
    }

    fun schedule(context: Context, reminder: ReminderEntity) {
        cancel(context, reminder.id)
        if (!reminder.enabled || reminder.daysOfWeekMask == 0) return

        val triggerAtMillis = nextTriggerEpochMillis(
            hour = reminder.hour,
            minute = reminder.minute,
            daysOfWeekMask = reminder.daysOfWeekMask
        ) ?: return

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pendingIntent = buildPendingIntent(context, reminder)
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
    }

    fun cancel(context: Context, reminderId: Long) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, ReminderAlarmReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            reminderId.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(pendingIntent)
    }

    fun rescheduleAll(context: Context, reminders: List<ReminderEntity>) {
        ensureChannel(context)
        reminders.forEach { reminder ->
            if (reminder.enabled) schedule(context, reminder) else cancel(context, reminder.id)
        }
    }

    /**
     * Computes the next firing epoch millis matching [hour]:[minute] and [daysOfWeekMask].
     * Bitmask: Mon=1, Tue=2, Wed=4, Thu=8, Fri=16, Sat=32, Sun=64.
     */
    fun nextTriggerEpochMillis(
        hour: Int,
        minute: Int,
        daysOfWeekMask: Int,
        now: ZonedDateTime = ZonedDateTime.now(ZoneId.systemDefault())
    ): Long? {
        if (daysOfWeekMask == 0) return null
        val safeHour = hour.coerceIn(0, 23)
        val safeMinute = minute.coerceIn(0, 59)

        for (dayOffset in 0L..7L) {
            val candidate = now
                .plusDays(dayOffset)
                .withHour(safeHour)
                .withMinute(safeMinute)
                .withSecond(0)
                .withNano(0)

            if (!candidate.isAfter(now)) continue
            val bit = dayOfWeekBit(candidate.dayOfWeek)
            if ((daysOfWeekMask and bit) != 0) {
                return candidate.toInstant().toEpochMilli()
            }
        }
        return null
    }

    fun dayOfWeekBit(dayOfWeek: DayOfWeek): Int = when (dayOfWeek) {
        DayOfWeek.MONDAY -> 1
        DayOfWeek.TUESDAY -> 2
        DayOfWeek.WEDNESDAY -> 4
        DayOfWeek.THURSDAY -> 8
        DayOfWeek.FRIDAY -> 16
        DayOfWeek.SATURDAY -> 32
        DayOfWeek.SUNDAY -> 64
    }

    private fun buildPendingIntent(context: Context, reminder: ReminderEntity): PendingIntent {
        val intent = Intent(context, ReminderAlarmReceiver::class.java).apply {
            putExtra(EXTRA_REMINDER_ID, reminder.id)
            putExtra(EXTRA_REMINDER_TITLE, reminder.title)
            putExtra(EXTRA_REMINDER_MESSAGE, reminder.message)
        }
        return PendingIntent.getBroadcast(
            context,
            reminder.id.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
