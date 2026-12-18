package com.example.util

import com.example.model.DataProvenance
import com.example.model.MatchState
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs

/**
 * Injectable clock abstraction for deterministic formatting and unit testing.
 */
fun interface TimeProvider {
    fun nowMillis(): Long
}

object SystemTimeProvider : TimeProvider {
    override fun nowMillis(): Long = System.currentTimeMillis()
}

/**
 * minSdk 24-safe date and time formatting/parsing utilities for live esports data.
 * Computes header dates, LIVE NOW labels, relative timestamps ("12 mins ago"),
 * upcoming schedules, and tournament date ranges dynamically from current time.
 */
object EsportsTimeFormatter {

    const val MINUTE_MS: Long = 60_000L
    const val HOUR_MS: Long = 3_600_000L
    const val DAY_MS: Long = 86_400_000L

    private val utcTimeZone: TimeZone = TimeZone.getTimeZone("UTC")

    fun formatHeaderDateBanner(
        nowMillis: Long,
        isOffline: Boolean = false,
        timeZone: TimeZone = TimeZone.getDefault()
    ): String {
        val dateText = formatShortDate(nowMillis, timeZone).uppercase(Locale.US)
        val prefix = if (isOffline) "OFFLINE" else "LIVE"
        return "$prefix • TODAY, $dateText"
    }

    fun formatHeaderDateBanner(
        nowMillis: Long,
        provenance: DataProvenance,
        timeZone: TimeZone = TimeZone.getDefault()
    ): String {
        val dateText = formatShortDate(nowMillis, timeZone).uppercase(Locale.US)
        val prefix = when (provenance) {
            DataProvenance.BUNDLED_UNSYNCED -> "DEMO"
            DataProvenance.LIVE -> "LIVE"
            DataProvenance.PARTIAL -> "PARTIAL"
            DataProvenance.OFFLINE_BUNDLED -> "OFFLINE"
        }
        return "$prefix • TODAY, $dateText"
    }

    fun formatLiveNowLabel(
        startedAtMillis: Long?,
        nowMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault(),
        isFromRemote: Boolean = true
    ): String {
        if (!isFromRemote) {
            return "Demo • ${formatShortDate(nowMillis, timeZone)}"
        }
        if (startedAtMillis == null) return "LIVE NOW • start time unknown"
        if (startedAtMillis <= nowMillis) {
            val elapsedMinutes = ((nowMillis - startedAtMillis) / MINUTE_MS).toInt()
            if (elapsedMinutes in 1..240) {
                return "LIVE NOW • ${elapsedMinutes}m in"
            }
        }
        return "LIVE NOW • ${formatShortDate(nowMillis, timeZone)}"
    }

    fun formatMatchSchedule(
        status: MatchState,
        scheduledAtMillis: Long?,
        nowMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault(),
        isFromRemote: Boolean = true
    ): String {
        return when (status) {
            MatchState.TIME_UNKNOWN -> "Time not reported"
            MatchState.LIVE -> formatLiveNowLabel(scheduledAtMillis, nowMillis, timeZone, isFromRemote)
            MatchState.SCHEDULED -> {
                if (scheduledAtMillis == null) {
                    "Upcoming • time unknown"
                } else {
                    formatUpcomingMatchTime(scheduledAtMillis, nowMillis, timeZone)
                }
            }
            MatchState.FINISHED -> {
                if (scheduledAtMillis == null) {
                    "Completed • time unknown"
                } else {
                    formatCompletedMatchTime(scheduledAtMillis, nowMillis, timeZone)
                }
            }
        }
    }

    fun formatUpcomingMatchTime(
        scheduledAtMillis: Long,
        nowMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): String {
        val diffMs = scheduledAtMillis - nowMillis
        if (diffMs < -MINUTE_MS) {
            return "Scheduled • ${formatShortDate(scheduledAtMillis, timeZone)} ${formatClock(scheduledAtMillis, timeZone)}"
        }
        if (diffMs <= MINUTE_MS) {
            return "Starting soon"
        }
        if (diffMs < 6 * HOUR_MS) {
            val totalMins = (diffMs / MINUTE_MS).toInt()
            val hours = totalMins / 60
            val mins = totalMins % 60
            val countdown = when {
                hours > 0 && mins > 0 -> "In ${hours}h ${mins}m"
                hours > 0 -> "In ${hours}h"
                else -> "In ${mins}m"
            }
            return "$countdown • ${formatClock(scheduledAtMillis, timeZone)}"
        }

        val dayDelta = calendarDayDelta(nowMillis, scheduledAtMillis, timeZone)
        val clock = formatClock(scheduledAtMillis, timeZone)
        return when (dayDelta) {
            0 -> "Today at $clock"
            1 -> "Tomorrow at $clock"
            else -> "${formatMonthDay(scheduledAtMillis, timeZone)} at $clock"
        }
    }

    fun formatCompletedMatchTime(
        completedAtMillis: Long,
        nowMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): String {
        val diffMs = nowMillis - completedAtMillis
        return if (diffMs in 0 until DAY_MS) {
            "Completed • ${formatRelativeTime(completedAtMillis, nowMillis, timeZone)}"
        } else {
            "Completed • ${formatShortDate(completedAtMillis, timeZone)}"
        }
    }

    fun formatRelativeTime(
        timestampMillis: Long,
        nowMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): String {
        val diffMs = nowMillis - timestampMillis
        if (diffMs < 0L) {
            val aheadMs = abs(diffMs)
            val aheadMins = (aheadMs / MINUTE_MS).toInt()
            return when {
                aheadMins < 1 -> "Starting now"
                aheadMins == 1 -> "In 1 min"
                aheadMins < 60 -> "In $aheadMins mins"
                aheadMins < 24 * 60 -> {
                    val h = aheadMins / 60
                    if (h == 1) "In 1 hour" else "In $h hours"
                }
                else -> formatShortDate(timestampMillis, timeZone)
            }
        }

        val minutes = (diffMs / MINUTE_MS).toInt()
        val hours = (diffMs / HOUR_MS).toInt()
        val days = (diffMs / DAY_MS).toInt()

        return when {
            minutes < 1 -> "Just now"
            minutes == 1 -> "1 min ago"
            minutes < 60 -> "$minutes mins ago"
            hours == 1 -> "1 hour ago"
            hours < 24 -> "$hours hours ago"
            days == 1 -> "Yesterday"
            days < 7 -> "$days days ago"
            else -> formatShortDate(timestampMillis, timeZone)
        }
    }

    fun formatPublishedLabel(
        publishedAtMillis: Long,
        nowMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): String {
        val relative = formatRelativeTime(publishedAtMillis, nowMillis, timeZone)
        val dateText = formatShortDate(publishedAtMillis, timeZone)
        return if (relative == dateText) {
            dateText
        } else {
            "$relative • $dateText"
        }
    }

    fun formatTournamentDateRange(
        startMillis: Long,
        endMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): String {
        val startCal = Calendar.getInstance(timeZone).apply { timeInMillis = startMillis }
        val endCal = Calendar.getInstance(timeZone).apply { timeInMillis = endMillis }
        val sameYear = startCal.get(Calendar.YEAR) == endCal.get(Calendar.YEAR)
        return if (sameYear) {
            "${formatMonthDay(startMillis, timeZone)} - ${formatShortDate(endMillis, timeZone)}"
        } else {
            "${formatShortDate(startMillis, timeZone)} - ${formatShortDate(endMillis, timeZone)}"
        }
    }

    fun formatTournamentStatus(
        stage: String,
        nowMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): String {
        return "$stage • Today, ${formatMonthDay(nowMillis, timeZone)}"
    }

    fun formatPlayerMatchDate(
        matchAtMillis: Long,
        nowMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): String {
        return when (calendarDayDelta(nowMillis, matchAtMillis, timeZone)) {
            0 -> "Today"
            -1 -> "Yesterday"
            else -> formatMonthDay(matchAtMillis, timeZone)
        }
    }

    fun formatDurationClock(seconds: Int): String {
        val clamped = seconds.coerceAtLeast(0)
        val mins = clamped / 60
        val secs = clamped % 60
        return String.format(Locale.US, "%d:%02d", mins, secs)
    }

    fun formatShortDate(
        timestampMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): String {
        val sdf = SimpleDateFormat("MMM d, yyyy", Locale.US)
        sdf.timeZone = timeZone
        return sdf.format(Date(timestampMillis))
    }

    fun formatMonthDay(
        timestampMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): String {
        val sdf = SimpleDateFormat("MMM d", Locale.US)
        sdf.timeZone = timeZone
        return sdf.format(Date(timestampMillis))
    }

    private fun formatClock(timestampMillis: Long, timeZone: TimeZone): String {
        val sdf = SimpleDateFormat("HH:mm z", Locale.US)
        sdf.timeZone = timeZone
        return sdf.format(Date(timestampMillis))
    }

    fun formatVlrNewsDay(timestampMillis: Long): String = formatShortDate(timestampMillis, utcTimeZone)

    /**
     * Parses VLR API UTC timestamps of the form "2026-12-17 08:00:00".
     */
    fun parseVlrUtcTimestamp(raw: String?): Long? {
        val cleaned = raw?.trim().orEmpty()
        if (cleaned.isEmpty()) return null
        return runCatching {
            val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
            sdf.timeZone = utcTimeZone
            parseWholeDate(sdf, cleaned)
        }.getOrNull()
    }

    /**
     * Parses VLR news dates of the form "December 14, 2026".
     */
    fun parseVlrNewsDate(raw: String?): Long? {
        val cleaned = raw?.trim().orEmpty()
        if (cleaned.isEmpty()) return null
        val patterns = listOf("MMMM d, yyyy", "MMM d, yyyy", "yyyy-MM-dd")
        for (pattern in patterns) {
            val parsed = runCatching {
                val sdf = SimpleDateFormat(pattern, Locale.US)
                sdf.timeZone = utcTimeZone
                parseWholeDate(sdf, cleaned)
            }.getOrNull()
            if (parsed != null) return parsed
        }
        return null
    }

    private fun parseWholeDate(format: SimpleDateFormat, text: String): Long? {
        format.isLenient = false
        val position = java.text.ParsePosition(0)
        val date = format.parse(text, position) ?: return null
        return date.time.takeIf { position.index == text.length }
    }

    /**
     * Parses relative durations such as "9h 33m ago", "2h 29m from now", "45m ago", "2d 4h ago".
     */
    fun parseRelativeAgeToMillis(raw: String?, nowMillis: Long): Long? {
        val text = raw?.trim()?.lowercase(Locale.US).orEmpty()
        if (text.isEmpty()) return null

        val isFuture = text.contains("from now") || text.startsWith("in ")
        val isPast = text.contains("ago")
        if (!isFuture && !isPast) return null

        var offsetMs = 0L
        var matchedAny = false

        val regex = Regex("(\\d+)\\s*([dhm])")
        regex.findAll(text).forEach { match ->
            val value = match.groupValues[1].toLongOrNull() ?: return@forEach
            when (match.groupValues[2]) {
                "d" -> offsetMs += value * DAY_MS
                "h" -> offsetMs += value * HOUR_MS
                "m" -> offsetMs += value * MINUTE_MS
            }
            matchedAny = true
        }

        if (!matchedAny) return null
        return if (isFuture) nowMillis + offsetMs else nowMillis - offsetMs
    }

    private fun calendarDayDelta(
        baseMillis: Long,
        targetMillis: Long,
        timeZone: TimeZone
    ): Int {
        val baseCal = Calendar.getInstance(timeZone).apply {
            timeInMillis = baseMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val targetCal = Calendar.getInstance(timeZone).apply {
            timeInMillis = targetMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return ((targetCal.timeInMillis - baseCal.timeInMillis) / DAY_MS).toInt()
    }

    /**
     * A 24-hour clock time in the device zone, Western numerals in both languages so
     * the fixed-width score and state columns do not move between locales.
     */
    fun clock(millis: Long, timeZone: TimeZone = TimeZone.getDefault()): String =
        SimpleDateFormat("HH:mm", Locale.US).apply { this.timeZone = timeZone }.format(Date(millis))
}
