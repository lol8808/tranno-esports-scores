package com.example.ui.components

import com.example.data.source.RiotOpenAccessSource
import com.example.ui.components.NexusArticle
import com.example.model.MatchState

/**
 * A row's content, independent of where it came from.
 *
 * This is the one place the screen's row shape is defined; the analysis layer builds
 * it from the feed and the composable only lays it out.
 */
enum class MatchWinner { A, B, NONE }

/**
 * A team's mark as the row draws it: the source's logo when there is one, the monogram
 * when there is not. Both fields are optional because a row can know a team's name and
 * nothing else, and a crest is never a loader.
 */
data class NexusCrest(
    val monogram: String,
    val logoUrl: String? = null,
    /**
     * True when [logoUrl] is a national flag rather than a club crest.
     *
     * A flag is opaque artwork that has to be shown whole: the crest renderer's banner
     * rule would crop a 2:1 flag to the tile's square and cut the hoist off it. The tile
     * still comes first and still takes over if the image fails; only the drawing differs.
     */
    val isFlag: Boolean = false
)

data class MatchRowModel(
    val id: String,
    val codeA: String,
    val codeB: String,
    /**
     * Full names where the source gives them. The row prints these; the codes stay for
     * the surfaces with no room (compact lists, chips, the team sheet).
     */
    val nameA: String? = null,
    val nameB: String? = null,
    val crestA: NexusCrest? = null,
    val crestB: NexusCrest? = null,
    val state: MatchState,
    /** A top-tier series, ordered above the cups inside its own section. */
    val isMajor: Boolean = false,
    val kickoffLabel: String? = null,
    val scoreA: Int? = null,
    val scoreB: Int? = null,
    /** A short code, when the source reports one. OpenDota does not, so this is usually null. */
    val competitionCode: String? = null,
    /** The competition's full name, which the group header and the match page print. */
    val competitionName: String? = null,
    val formatLabel: String? = null,
    val freshness: Freshness = Freshness.UNKNOWN,
    val liveClockAnchorSeconds: Int? = null,
    val liveClockAnchorMillis: Long = 0L,
    val liveClockRunning: Boolean = true,
    val startedLabel: String? = null,
    val winner: MatchWinner = MatchWinner.NONE,
    /** Which sources reported this row, so a screen can say where its data came from. */
    /**
     * Which sources reported this row.
     *
     * Kept from the previous model on purpose: the attribution strip and the failure
     * card name the sources a row came from, and the row v2 attachment dropped the field
     * because its own row body does not print it. The builder is plumbing; the field is
     * still used, so it stays.
     */
    val sourceIds: Set<String> = emptySet()
) {
    /** Both sides reported, which is the only case where a scoreline may be drawn. */
    val hasScore: Boolean get() = scoreA != null && scoreB != null

    /** True when either side was reported, so the row shows a number rather than nothing. */
    val hasAnyScore: Boolean get() = scoreA != null || scoreB != null

    /**
     * The meta column shows the shortest unambiguous identifier: the competition's code
     * when a source reports one, else the first WHOLE word of its name, else nothing.
     *
     * Never a mid-word cut. "1win Strea..." identifies nothing, while "1win" identifies
     * the competition well enough for a row that has the full name in the group header
     * above it and on the match page behind it.
     */
    val metaLabel: String?
        get() = competitionCode?.takeIf { it.isNotBlank() }
            ?: competitionName?.trim()?.substringBefore(' ')?.takeIf { it.isNotBlank() }
}

fun matchRowModel(
    id: String,
    codeA: String,
    codeB: String,
    state: MatchState,
    kickoffLabel: String? = null,
    scoreA: Int? = null,
    scoreB: Int? = null,
    competitionCode: String? = null,
    competitionName: String? = null,
    formatLabel: String? = null,
    freshness: Freshness = Freshness.UNKNOWN,
    startedLabel: String? = null,
    liveClockAnchorSeconds: Int? = null,
    liveClockAnchorMillis: Long = 0L,
    liveClockRunning: Boolean = true,
    winner: MatchWinner = MatchWinner.NONE,
    sourceIds: Set<String> = emptySet(),
    nameA: String? = null,
    nameB: String? = null,
    crestA: NexusCrest? = null,
    crestB: NexusCrest? = null,
    isMajor: Boolean = false
): MatchRowModel = MatchRowModel(
    id = id,
    codeA = codeA,
    codeB = codeB,
    nameA = nameA,
    nameB = nameB,
    crestA = crestA,
    crestB = crestB,
    state = state,
    kickoffLabel = kickoffLabel,
    scoreA = scoreA,
    scoreB = scoreB,
    competitionCode = competitionCode,
    competitionName = competitionName,
    formatLabel = formatLabel,
    freshness = freshness,
    startedLabel = startedLabel,
    liveClockAnchorSeconds = liveClockAnchorSeconds,
    liveClockAnchorMillis = liveClockAnchorMillis,
    liveClockRunning = liveClockRunning,
    winner = winner,
    sourceIds = sourceIds,
    isMajor = isMajor
)

data class MatchGroup(
    val id: String,
    val gameLabel: String,
    val competitionLabel: String? = null,
    /** The competition's mark for the group header, where a source gives one. */
    val competitionCrest: NexusCrest? = null,
    val matches: List<MatchRowModel>,
)

data class NowDay(
    val dateLabel: String,
    /** The zone's city and abbreviation, so the screen can say it in its own language. */
    val timezoneCity: String = "",
    val timezoneAbbreviation: String = "",
    val freshness: Freshness,
    val confirmedAtMillis: Long? = null,
    val freshnessNote: String? = null,
    val reconnectAttempt: Int = 0,
    val live: List<MatchRowModel> = emptyList(),
    /**
     * The one live match that owns the top of the screen. Null when nothing is live, or
     * when more than one is: a hero privileges one match, and with two live there is no
     * reason visible on screen to pick either.
     */
    val liveHero: MatchRowModel? = null,
    /** Two or more live matches: a rail instead of a hero. */
    val liveRail: List<MatchRowModel> = emptyList(),
    val liveHeroCompetition: String? = null,
    /** Latest news. Empty until a news source is connected; nothing is invented. */
    val articles: List<NexusArticle> = emptyList(),
    val featuredMapLabel: String? = null,
    val upNext: List<MatchRowModel> = emptyList(),
    val groups: List<MatchGroup> = emptyList(),
    /** When the next match starts. A timestamp, not a string, so it can tick. */
    val nextStartAtMillis: Long? = null,
    val isColdStart: Boolean = false,
    /** Sources that did not answer on the last attempt, by display name. */
    val failedSourceNames: List<String> = emptyList(),
    /** When the data layer will try again after a failure. Null when nothing is scheduled. */
    val nextAttemptAtMillis: Long? = null,
    /** Consecutive failed attempts, so a registry-level failure still counts as one. */
    val consecutiveFailures: Int = 0,
    /** Sources whose credential was refused, which the failure card names differently. */
    val credentialProblemNames: List<String> = emptyList(),
) {
    /**
     * True when the screen has nothing to show BECAUSE the sources failed. That is a
     * different claim from an empty day, and the screen must not print the empty-day
     * copy for it.
     *
     * Two ways to fail: sources that answered and named themselves as down, or a fetch
     * that never got far enough to have statuses at all (the registry threw). Both leave
     * the screen with nothing, and both must not read as "no matches today". UP NEXT
     * counts as something on screen: if a followed match is listed there, the day is
     * not empty and the failure card would sit under real content.
     */
    /**
     * True when anything on this screen came from Riot, which is what makes the
     * attribution strip an obligation rather than decoration.
     */
    val showsRiotData: Boolean
        get() = live.any { RiotOpenAccessSource.SOURCE_ID in it.sourceIds } ||
            upNext.any { RiotOpenAccessSource.SOURCE_ID in it.sourceIds } ||
            groups.any { group -> group.matches.any { RiotOpenAccessSource.SOURCE_ID in it.sourceIds } }

    val sourcesFailedWithNothing: Boolean
        get() = live.isEmpty() &&
            upNext.isEmpty() &&
            !hasAnythingToday &&
            (failedSourceNames.isNotEmpty() || consecutiveFailures > 0)

    /**
     * The card is shown only when exactly one match is live. With two or more,
     * "earliest started" privileges one match for no reason visible on screen,
     * and the other gets a plain row - the defect already fixed once.
     */
    val featuredOrNull: MatchRowModel? get() = if (live.size == 1) live.first() else null

    /** Rows to render: the featured match is not repeated underneath itself. */
    val liveRows: List<MatchRowModel>
        get() = featuredOrNull?.let { featured -> live.filterNot { it.id == featured.id } } ?: live

    val liveCount: Int get() = live.size
    val hasAnythingToday: Boolean get() = groups.any { it.matches.isNotEmpty() }
}
