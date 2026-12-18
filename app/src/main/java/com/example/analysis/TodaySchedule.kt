package com.example.analysis

import android.content.res.Resources
import com.example.model.DataProvenance
import com.example.ui.components.Freshness
import com.example.model.Match
import com.example.model.MatchState
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/*
 * There is no separate state vocabulary for this screen any more.
 *
 * The old tree carried TodayState (LIVE, LATER, FINISHED, TIME_UNKNOWN) beside
 * MatchState (LIVE, UPCOMING, FINISHED), which meant a match could be "LATER" in one
 * file and "UPCOMING" in another. A match is one of MatchState; whether a source
 * reported its start time is a fact about the row, carried as [TodayMatch.startReported],
 * not a fourth state.
 */

data class TodayMatch(
    val id: String,
    val teamA: String,
    val teamB: String,
    val codeA: String,
    val codeB: String,
    val gameLabel: String,
    val status: MatchState,
    /** False when no source reported a start time, which is what the unknown bucket is. */
    val startReported: Boolean = true,
    val startLabel: String? = null,
    val scoreLabel: String? = null,
    val eventLabel: String? = null,
    /** For a live match, how long it has been running. A fixture stuck at LIVE is visible. */
    val startedAgoLabel: String? = null
)

data class TodaySection(val title: String, val matches: List<TodayMatch>)

data class TodayDay(
    val dateLabel: String,
    val timezoneNote: String,
    val sections: List<TodaySection> = emptyList(),
    val nextMatchLine: String? = null,
    val coverageLine: String = "",
    val updatedLabel: String = "",
    val isStale: Boolean = false,
    val failedSources: List<String> = emptyList()
) {
    val hasMatches: Boolean get() = sections.any { it.matches.isNotEmpty() }
    /** Nothing shown because the sources failed, which is not the same as an empty day. */
    val isUnknown: Boolean get() = failedSources.isNotEmpty() && !hasMatches
}

/**
 * "Times in Cairo · EEST", built from the device zone at the moment the day is
 * assembled. It is never stored: Egypt reinstated DST, so a stored abbreviation is
 * wrong for about five months of the year.
 */
/** The device zone's city, for a note the screen formats in its own language. */
fun zoneCity(zone: TimeZone = TimeZone.getDefault()): String =
    zone.id.substringAfterLast('/').replace('_', ' ')

/** The device zone's short name as of now; DST is why this is never stored. */
fun zoneAbbreviation(
    now: Date = Date(),
    zone: TimeZone = TimeZone.getDefault(),
    locale: Locale = Locale.getDefault()
): String = zone.getDisplayName(zone.inDaylightTime(now), TimeZone.SHORT, locale)

fun todayTimezoneNote(
    locale: Locale = Locale.US,
    now: Date = Date(),
    zone: TimeZone = TimeZone.getDefault()
): String {
    val city = zone.id.substringAfterLast('/').replace('_', ' ')
    val abbreviation = zone.getDisplayName(zone.inDaylightTime(now), TimeZone.SHORT, locale)
    return "Times in $city · $abbreviation"
}

/**
 * One local day across every game, bucketed LIVE NOW, LATER TODAY, FINISHED and
 * TIME NOT REPORTED.
 *
 * Bucketing is by the match's start in the user's own zone. A match still running
 * that started before midnight stays in LIVE NOW with its real start time instead of
 * sliding off today's page. A match with no reported start time is never guessed
 * into LATER TODAY.
 */
fun buildTodayDay(
    matches: List<Match>,
    nowMillis: Long,
    provenance: DataProvenance,
    lastUpdatedMillis: Long?,
    resources: Resources,
    failedSourceNames: List<String> = emptyList(),
    zone: TimeZone = TimeZone.getDefault(),
    locale: Locale = Locale.US
): TodayDay {
    val now = Calendar.getInstance(zone).apply { timeInMillis = nowMillis }
    val dayStart = Calendar.getInstance(zone).apply {
        timeInMillis = nowMillis
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    val dayEnd = Calendar.getInstance(zone).apply {
        timeInMillis = dayStart.timeInMillis
        add(Calendar.DAY_OF_YEAR, 1)
    }
    val timeFormat = SimpleDateFormat("HH:mm", locale).apply { timeZone = zone }
    val fullFormat = SimpleDateFormat("EEE d MMM, HH:mm", locale).apply { timeZone = zone }

    fun inToday(millis: Long): Boolean = millis >= dayStart.timeInMillis && millis < dayEnd.timeInMillis

    fun startedAgo(startMillis: Long): String {
        val elapsed = (nowMillis - startMillis).coerceAtLeast(0L)
        val hours = elapsed / 3_600_000L
        val minutes = (elapsed % 3_600_000L) / 60_000L
        return when {
            hours > 0 -> "${hours}h ${minutes}m ago"
            minutes > 0 -> "${minutes}m ago"
            else -> "just now"
        }
    }

    val live = mutableListOf<TodayMatch>()
    val later = mutableListOf<TodayMatch>()
    val finished = mutableListOf<TodayMatch>()
    val unknown = mutableListOf<TodayMatch>()

    matches.forEach { match ->
        val start = match.scheduledAtMillis
        val base = TodayMatch(
            id = match.id,
            teamA = match.teamA.name,
            teamB = match.teamB.name,
            codeA = match.teamA.tag,
            codeB = match.teamB.tag,
            gameLabel = match.gameId,
            status = match.status,
            startReported = start != null,
            eventLabel = match.tournamentName
        )
        when {
            // A match being played is live whatever its start time says, so this is
            // checked before the missing-start branch: a live row must never be filed
            // under TIME NOT REPORTED while the game is running.
            match.status == MatchState.LIVE -> {
                if (start == null || start < dayEnd.timeInMillis) {
                    live += base.copy(
                        status = MatchState.LIVE,
                        startReported = start != null,
                        startLabel = start?.let { timeFormat.format(Date(it)) },
                        startedAgoLabel = start?.let { startedAgo(it) }
                    )
                }
            }
            start == null -> {
                // No reported start: it cannot be placed in a day, so it is named as
                // unknown rather than dropped or guessed into LATER TODAY.
                if (match.status != MatchState.FINISHED) {
                    unknown += base.copy(status = match.status, startReported = false)
                }
            }
            inToday(start) && match.status == MatchState.SCHEDULED -> {
                later += base.copy(status = MatchState.SCHEDULED, startReported = true, startLabel = timeFormat.format(Date(start)))
            }
            inToday(start) && match.status == MatchState.FINISHED -> {
                finished += base.copy(
                    status = MatchState.FINISHED,
                    startReported = true,
                    startLabel = timeFormat.format(Date(start)),
                    scoreLabel = if (match.scoreA != null && match.scoreB != null) {
                        "${match.scoreA} - ${match.scoreB}"
                    } else {
                        "Score not reported"
                    }
                )
            }
        }
    }

    val sections = listOf(
        TodaySection("LIVE NOW", live.sortedBy { it.startLabel ?: "" }),
        TodaySection("LATER TODAY", later.sortedBy { it.startLabel ?: "" }),
        TodaySection("FINISHED", finished.sortedByDescending { it.startLabel ?: "" }),
        TodaySection("TIME NOT REPORTED", unknown)
    ).filter { it.matches.isNotEmpty() }

    // What happens next, so an empty day still answers the question it leaves.
    val nextAfterToday = matches
        .filter { it.status == MatchState.SCHEDULED && it.scheduledAtMillis != null }
        .filter { (it.scheduledAtMillis ?: 0L) >= dayEnd.timeInMillis }
        .minByOrNull { it.scheduledAtMillis ?: Long.MAX_VALUE }
    val nextLine = nextAfterToday?.let {
        val whenText = fullFormat.format(Date(it.scheduledAtMillis ?: 0L))
        "Next: ${it.teamA.tag} vs ${it.teamB.tag} · $whenText"
    }

    val updated = stalenessLine(
        provenance = provenance,
        lastUpdatedMillis = lastUpdatedMillis,
        nowMillis = nowMillis,
        failedSourceNames = failedSourceNames,
        resources = resources
    )
    return TodayDay(
        dateLabel = SimpleDateFormat("EEEE d MMMM", locale).apply { timeZone = zone }.format(Date(nowMillis)),
        timezoneNote = todayTimezoneNote(locale, Date(nowMillis), zone),
        sections = sections,
        nextMatchLine = nextLine,
        coverageLine = "Covering the matches our sources returned for today, not every match being played.",
        updatedLabel = updated.text,
        isStale = updated.isStale,
        failedSources = failedSourceNames
    )
}
