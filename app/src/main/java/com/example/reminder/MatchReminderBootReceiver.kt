package com.example.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.local.EsportsLocalRepository
import com.example.util.SystemTimeProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Alarms do not survive a reboot, so future reminders are scheduled again. */
class MatchReminderBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val repository = EsportsLocalRepository.getInstance(appContext)
                val now = SystemTimeProvider.nowMillis()
                repository.allReminders().forEach { reminder ->
                    if (reminder.fireAtMillis > now) {
                        MatchReminderScheduler.schedule(appContext, reminder.matchId, reminder.fireAtMillis)
                    } else {
                        repository.deleteReminder(reminder.matchId)
                    }
                }
            } catch (_: Exception) {
                // Nothing to restore if the local database is unavailable.
            } finally {
                pendingResult.finish()
            }
        }
    }
}
