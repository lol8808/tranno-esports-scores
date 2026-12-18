package com.example.widget

import android.content.res.Resources
import com.example.R
import com.example.analysis.stalenessLine
import com.example.model.DataProvenance
import com.example.model.GameCatalog
import com.example.model.Match
import com.example.model.MatchState
import com.example.ui.i18n.NexusText
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Which of the things a widget can be showing.
 *
 * LIVE is its own kind because a followed team playing right now is the one fact a
 * glance at the home screen is for. SOURCE_FAILED is its own kind because a failed
 * refresh must never be printed as "nothing scheduled": those are different claims.
 */
enum class WidgetKind { LIVE, NEXT, RESULT, NOTHING, SOURCE_FAILED, NO_TEAMS }

/**
 * The facts a widget holds between refreshes. It stores what a source reported, not
 * sentences, so the two things that age on their own - the start time and the
 * freshness line - are recomputed every time the widget draws.
 */
data class WidgetSnapshot(
    val kind: WidgetKind,
    /** The two team tags, kept apart so the title can be built in the user's language. */
    val teamA: String = "",
    val teamB: String = "",
    /** The game's display name from its GameRecord. Empty when this build has no record. */
    val game: String = "",
    val tournament: String = "",
    val scheduledAtMillis: Long? = null,
    val scoreLine: String = "",
    val winnerTag: String? = null,
    val lastUpdatedMillis: Long? = null,
    val provenance: DataProvenance = DataProvenance.BUNDLED_UNSYNCED,
    val failedSourceNames: List<String> = emptyList()
)

/** The strings a RemoteViews can print. A widget cannot compute, so this is precomputed. */
data class WidgetContent(
    val heading: String,
    val title: String,
    val game: String,
    val timeLine: String,
    val detail: String,
    val note: String,
    val updatedLine: String,
    val isStale: Boolean
) {
    val hasMatch: Boolean get() = title.isNotBlank()
}

/**
 * Picks the one match a widget shows: a match for a followed team that is live right
 * now, otherwise its next scheduled match, otherwise its most recent result,
 * otherwise an honest empty or failed state.
 *
 * Nothing here invents a value. A match with no reported start time says so, a
 * finished match with no reported score says so, and a match with no reported
 * winner says so.
 */
fun buildWidgetSnapshot(
    matches: List<Match>,
    followedTeamTags: Set<String>,
    nowMillis: Long,
    lastUpdatedMillis: Long?,
    provenance: DataProvenance,
    failedSourceNames: List<String> = emptyList(),
    gameNames: Map<String, String> = GameCatalog.namesById()
): WidgetSnapshot {
    val base = WidgetSnapshot(
        kind = WidgetKind.NO_TEAMS,
        lastUpdatedMillis = lastUpdatedMillis,
        provenance = provenance,
        failedSourceNames = failedSourceNames
    )
    val tags = followedTeamTags.map { it.trim().lowercase(Locale.US) }.filter { it.isNotEmpty() }.toSet()
    if (tags.isEmpty()) return base

    fun involves(match: Match): Boolean =
        match.teamA.tag.lowercase(Locale.US) in tags || match.teamB.tag.lowercase(Locale.US) in tags

    val involving = matches.filter(::involves)

    // Live first: a team playing right now outranks a fixture that has not started.
    val live = involving.filter { it.status == MatchState.LIVE }
        .sortedByDescending { it.scheduledAtMillis ?: Long.MIN_VALUE }
        .firstOrNull()

    if (live != null) {
        return base.copy(
            kind = WidgetKind.LIVE,
            teamA = live.teamA.tag,
            teamB = live.teamB.tag,
            game = gameNames[live.gameId].orEmpty(),
            tournament = live.tournamentName,
            scoreLine = scoreLineOf(live)
        )
    }

    val upcoming = involving.filter { it.status == MatchState.SCHEDULED }
    // A known start time wins over an unknown one, exactly as My Teams orders them.
    val next = upcoming.filter { it.scheduledAtMillis != null }
        .minByOrNull { it.scheduledAtMillis ?: Long.MAX_VALUE }
        ?: upcoming.firstOrNull()

    if (next != null) {
        return base.copy(
            kind = WidgetKind.NEXT,
            teamA = next.teamA.tag,
            teamB = next.teamB.tag,
            game = gameNames[next.gameId].orEmpty(),
            tournament = next.tournamentName,
            scheduledAtMillis = next.scheduledAtMillis
        )
    }

    val latest = involving.filter { it.status == MatchState.FINISHED }
        .sortedWith(compareByDescending<Match> { it.scheduledAtMillis ?: Long.MIN_VALUE }.thenByDescending { it.id })
        .firstOrNull()

    if (latest != null) {
        return base.copy(
            kind = WidgetKind.RESULT,
            teamA = latest.teamA.tag,
            teamB = latest.teamB.tag,
            game = gameNames[latest.gameId].orEmpty(),
            tournament = latest.tournamentName,
            scoreLine = scoreLineOf(latest),
            winnerTag = latest.winnerTeam?.tag
        )
    }

    // Nothing to show. If a source failed, that is why, and the widget says so rather
    // than claiming the schedule is empty.
    return base.copy(kind = if (failedSourceNames.isEmpty()) WidgetKind.NOTHING else WidgetKind.SOURCE_FAILED)
}

/**
 * A score pair, or an empty string when no source reported one. 0-0 is a claim.
 *
 * The pair is isolated with LRI/PDI: a RemoteViews text has no textDirection, so in an
 * Arabic layout "2 - 1" would otherwise be reordered into "1 - 2".
 */
private fun scoreLineOf(match: Match): String {
    val a = match.scoreA
    val b = match.scoreB
    return if (a != null && b != null) {
        NexusText.latin("${NexusText.count(a.toLong())} - ${NexusText.count(b.toLong())}")
    } else {
        ""
    }
}

/** Turns stored facts into the lines the widget prints, as of [nowMillis]. */
fun WidgetSnapshot.toContent(nowMillis: Long, resources: Resources): WidgetContent {
    val updated = stalenessLine(provenance, lastUpdatedMillis, nowMillis, failedSourceNames, resources)
    val stale = updated.isStale
    val separator = resources.getString(R.string.meta_separator)
    val title = if (teamA.isBlank() || teamB.isBlank()) {
        ""
    } else {
        resources.getString(
            R.string.versus_pair,
            NexusText.latin(teamA),
            NexusText.latin(teamB)
        )
    }
    return when (kind) {
        WidgetKind.NO_TEAMS -> WidgetContent(
            heading = resources.getString(R.string.widget_heading_no_teams),
            title = "",
            game = "",
            timeLine = "",
            detail = "",
            note = resources.getString(R.string.widget_note_no_teams),
            updatedLine = updated.text,
            isStale = stale
        )
        WidgetKind.LIVE -> WidgetContent(
            heading = resources.getString(R.string.section_live_now),
            title = title,
            game = game,
            timeLine = scoreLine.ifBlank { resources.getString(R.string.widget_score_not_reported) },
            detail = tournament,
            note = "",
            updatedLine = updated.text,
            isStale = stale
        )
        WidgetKind.NEXT -> WidgetContent(
            heading = resources.getString(R.string.widget_heading_next),
            title = title,
            game = game,
            timeLine = scheduledAtMillis?.let { localTimeLine(it, nowMillis, resources) }
                ?: resources.getString(R.string.widget_start_not_reported),
            detail = tournament,
            note = "",
            updatedLine = updated.text,
            isStale = stale
        )
        WidgetKind.RESULT -> WidgetContent(
            heading = resources.getString(R.string.widget_heading_result),
            title = title,
            game = game,
            timeLine = scoreLine.ifBlank { resources.getString(R.string.widget_score_not_reported) },
            detail = listOfNotNull(
                tournament.takeIf { it.isNotBlank() },
                winnerTag?.let { resources.getString(R.string.widget_won, NexusText.latin(it)) }
                    ?: resources.getString(R.string.widget_winner_not_reported)
            ).joinToString(separator),
            note = "",
            updatedLine = updated.text,
            isStale = stale
        )
        WidgetKind.SOURCE_FAILED -> WidgetContent(
            heading = resources.getString(R.string.widget_heading_source_failed),
            title = "",
            game = "",
            timeLine = "",
            detail = "",
            note = resources.getString(R.string.widget_note_source_failed),
            updatedLine = updated.text,
            isStale = stale
        )
        WidgetKind.NOTHING -> WidgetContent(
            heading = resources.getString(R.string.widget_heading_nothing),
            title = "",
            game = "",
            timeLine = "",
            detail = "",
            note = resources.getString(R.string.widget_note_nothing),
            updatedLine = updated.text,
            isStale = stale
        )
    }
}

/**
 * The start time in the phone's own clock. Calendar and SimpleDateFormat rather than
 * java.time: minSdk is 24 and the project does not enable core library desugaring.
 *
 * The time itself is formatted with Locale.US so the digits stay Western in Arabic,
 * while the "today" and "tomorrow" words come from resources.
 */
internal fun localTimeLine(millis: Long, nowMillis: Long, resources: Resources): String {
    val start = Calendar.getInstance().apply { timeInMillis = millis }
    val now = Calendar.getInstance().apply { timeInMillis = nowMillis }
    val tomorrow = Calendar.getInstance().apply {
        timeInMillis = nowMillis
        add(Calendar.DAY_OF_YEAR, 1)
    }
    val time = SimpleDateFormat("HH:mm", Locale.US).format(Date(millis))
    val sameDay = start.get(Calendar.YEAR) == now.get(Calendar.YEAR) &&
        start.get(Calendar.DAY_OF_YEAR) == now.get(Calendar.DAY_OF_YEAR)
    val nextDay = start.get(Calendar.YEAR) == tomorrow.get(Calendar.YEAR) &&
        start.get(Calendar.DAY_OF_YEAR) == tomorrow.get(Calendar.DAY_OF_YEAR)
    return when {
        sameDay -> resources.getString(R.string.widget_today_time, time)
        nextDay -> resources.getString(R.string.widget_tomorrow_time, time)
        // The device language for the weekday and month, Western digits always.
        else -> NexusText.westernDigits(
            SimpleDateFormat("EEE d MMM, HH:mm", Locale.getDefault()).format(Date(millis))
        )
    }
}
