package com.example.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.local.EsportsLocalRepository
import com.example.notification.EsportsNotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Posts a reminder that is still stored when its alarm fires.
 *
 * The stored row is the source of truth: a reminder cancelled after the alarm
 * was set finds no row and posts nothing.
 */
class MatchReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val matchId = MatchReminderScheduler.matchIdFrom(intent) ?: return
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val repository = EsportsLocalRepository.getInstance(appContext)
                val reminder = repository.takeReminder(matchId) ?: return@launch
                EsportsNotificationHelper.sendMatchAlert(
                    context = appContext,
                    title = reminder.title,
                    message = reminder.message,
                    matchId = reminder.matchId,
                    subText = reminder.subText,
                    accentColor = EsportsNotificationHelper.NEXUS_LIVE_COLOR_INT
                )
            } catch (_: Exception) {
                // A reminder that cannot be read or posted is dropped rather than retried.
            } finally {
                pendingResult.finish()
            }
        }
    }
}
