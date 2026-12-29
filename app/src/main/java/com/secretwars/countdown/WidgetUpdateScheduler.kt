package com.secretwars.countdown

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build

/**
 * Battery-efficient update scheduler for the home-screen widget.
 *
 * Android restricts unrestricted background per-second execution for widgets.
 * Instead of running a battery-draining foreground/background service, this
 * schedules a refresh aligned to the next minute boundary (:00 seconds).
 * Users can also tap the widget at any time to refresh immediately to the
 * exact current second.
 */
object WidgetUpdateScheduler {

    private const val REQUEST_CODE_MINUTE_UPDATE = 1001

    fun scheduleNextMinuteUpdate(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return

        val intent = Intent(context, SecretWarsWidgetProvider::class.java).apply {
            action = SecretWarsWidgetProvider.ACTION_TICK_UPDATE
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_MINUTE_UPDATE,
            intent,
            flags
        )

        val now = System.currentTimeMillis()
        // Align trigger to the next exact minute boundary (+150ms buffer so clock has flipped)
        val nextMinute = ((now / 60_000L) + 1L) * 60_000L + 150L

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (alarmManager.canScheduleExactAlarms()) {
                    alarmManager.setExactAndAllowWhileIdle(
                        AlarmManager.RTC,
                        nextMinute,
                        pendingIntent
                    )
                } else {
                    // Graceful fallback without requiring special user permission
                    alarmManager.setAndAllowWhileIdle(
                        AlarmManager.RTC,
                        nextMinute,
                        pendingIntent
                    )
                }
            } else {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC,
                    nextMinute,
                    pendingIntent
                )
            }
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC,
                nextMinute,
                pendingIntent
            )
        }
    }

    fun cancelUpdates(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, SecretWarsWidgetProvider::class.java).apply {
            action = SecretWarsWidgetProvider.ACTION_TICK_UPDATE
        }
        val flags = PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_MINUTE_UPDATE,
            intent,
            flags
        )
        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
        }
    }
}
