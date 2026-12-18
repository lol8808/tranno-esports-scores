package com.example.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build

/**
 * Schedules one inexact alarm per match reminder.
 *
 * Inexact on purpose: no SCHEDULE_EXACT_ALARM permission and no Play policy
 * exposure. The alarm is set a lead interval before the reported start, so a
 * delayed delivery still arrives before the match.
 */
object MatchReminderScheduler {
    private const val REMINDER_SCHEME = "nexus-reminder"
    private const val REMINDER_HOST = "match"

    fun schedule(context: Context, matchId: String, fireAtMillis: Long) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        alarmManager.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            fireAtMillis,
            pendingIntent(context, matchId)
        )
    }

    fun cancel(context: Context, matchId: String) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        alarmManager.cancel(pendingIntent(context, matchId))
    }

    fun matchIdFrom(intent: Intent?): String? {
        val data = intent?.data ?: return null
        if (!data.scheme.equals(REMINDER_SCHEME, ignoreCase = true)) return null
        return data.lastPathSegment?.takeIf { it.isNotBlank() }
    }

    private fun pendingIntent(context: Context, matchId: String): PendingIntent {
        val intent = Intent(context, MatchReminderReceiver::class.java).apply {
            action = "com.example.reminder.ACTION_FIRE_REMINDER"
            data = Uri.parse("$REMINDER_SCHEME://$REMINDER_HOST/${Uri.encode(matchId)}")
        }
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        return PendingIntent.getBroadcast(context, matchId.hashCode(), intent, flags)
    }
}
