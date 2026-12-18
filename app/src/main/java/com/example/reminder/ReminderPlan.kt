package com.example.reminder

import com.example.model.Match
import com.example.model.MatchState

/** How far before the reported start a reminder is due. */
const val REMINDER_LEAD_MILLIS: Long = 10 * 60 * 1000L

/** A reminder set inside the lead window still gets a short, honest delay. */
private const val IMMEDIATE_DELAY_MILLIS: Long = 30_000L

enum class ReminderUnavailableReason {
    NO_START_TIME,
    NOT_UPCOMING,
    ALREADY_STARTED,
    NOTIFICATIONS_BLOCKED;

    val userMessage: String
        get() = when (this) {
            NO_START_TIME -> "No start time reported, so no reminder can be set"
            NOT_UPCOMING -> "Reminders are only for upcoming matches"
            ALREADY_STARTED -> "This match has already started"
            NOTIFICATIONS_BLOCKED -> "Notifications are off, so a reminder cannot be delivered"
        }
}

sealed interface ReminderAvailability {
    data class Available(val fireAtMillis: Long, val immediate: Boolean) : ReminderAvailability
    data class Unavailable(val reason: ReminderUnavailableReason) : ReminderAvailability
}

/**
 * Decides whether a reminder can be offered for [match] and when it should fire.
 *
 * The alarm is inexact, so it is scheduled a lead interval before the reported
 * start: a delayed alarm then still lands before the match. A match with no
 * reported start time is never given an invented one.
 */
fun planMatchReminder(
    match: Match,
    nowMillis: Long,
    notificationsAllowed: Boolean,
    leadMillis: Long = REMINDER_LEAD_MILLIS
): ReminderAvailability {
    if (!notificationsAllowed) return ReminderAvailability.Unavailable(ReminderUnavailableReason.NOTIFICATIONS_BLOCKED)
    val startAt = match.scheduledAtMillis
        ?: return ReminderAvailability.Unavailable(ReminderUnavailableReason.NO_START_TIME)
    if (match.status != MatchState.SCHEDULED) return ReminderAvailability.Unavailable(ReminderUnavailableReason.NOT_UPCOMING)
    if (startAt <= nowMillis) return ReminderAvailability.Unavailable(ReminderUnavailableReason.ALREADY_STARTED)
    val dueAt = startAt - leadMillis
    return if (dueAt <= nowMillis) {
        ReminderAvailability.Available(fireAtMillis = nowMillis + IMMEDIATE_DELAY_MILLIS, immediate = true)
    } else {
        ReminderAvailability.Available(fireAtMillis = dueAt, immediate = false)
    }
}
