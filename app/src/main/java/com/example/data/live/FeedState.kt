package com.example.data.live

import com.example.data.merge.MergedMatch
import com.example.data.source.SourceStatus
import com.example.ui.components.Freshness
import com.example.model.Match
import com.example.model.MatchState

/**
 * One match, with the moment its numbers were last confirmed by a source.
 *
 * A score without an anchor is a claim that it is current, and this app cannot make
 * that claim: the sources update on their own schedule and some of them do not update
 * at all. So every match carries the time its payload arrived, and the screen states
 * the age from it.
 */
data class ConfirmedMatch(
    val match: Match,
    val sourceIds: Set<String>,
    val confirmedAtMillis: Long,
    val conflicts: List<String> = emptyList()
) {
    val isLive: Boolean get() = match.status == MatchState.LIVE

    /** The age of this match's numbers, which can be older than the feed as a whole. */
    fun freshness(nowMillis: Long, reconnecting: Boolean = false): Freshness =
        blockFreshness(confirmedAtMillis, nowMillis, reconnecting)
}

/**
 * The app's whole view of the feed at one moment.
 *
 * It is a value, not a mutable holder: a refresh produces a new state and the previous
 * one is what the screen keeps showing until it does. That is what makes "never a blank
 * loading state" true rather than aspirational.
 */
data class FeedState(
    val matches: List<ConfirmedMatch> = emptyList(),
    val statuses: List<SourceStatus> = emptyList(),
    val lastAttemptAtMillis: Long? = null,
    val lastSuccessAtMillis: Long? = null,
    val isRefreshing: Boolean = false,
    /** When the next retry is due after a failure. Null when nothing is scheduled. */
    val nextAttemptAtMillis: Long? = null,
    val consecutiveFailures: Int = 0,
    val lastError: String? = null,
    /** Increments on every completed attempt, so a caller can tell two attempts apart. */
    val attempt: Int = 0
) {
    val hasData: Boolean get() = matches.isNotEmpty()
    val anySourceHealthy: Boolean get() = statuses.any { it.isHealthy }
    /**
     * Sources that actually failed to answer.
     *
     * A rested source was skipped on purpose, not down. A source with no credential was
     * never asked, so it is not a failure either: it has its own list below, and the line
     * says it needs a key rather than that it did not answer.
     */
    val failedSourceNames: List<String>
        get() = statuses
            .filter { !it.isHealthy && !it.throttled && !it.credentialProblem }
            .map { it.displayName }

    /** Sources whose credential was refused. Retrying will not fix these. */
    val credentialProblemNames: List<String>
        get() = statuses.filter { it.credentialProblem }.map { it.displayName }
    val liveMatches: List<ConfirmedMatch> get() = matches.filter { it.isLive }

    /** True when a refresh is failing and another attempt is scheduled. */
    val isReconnecting: Boolean
        get() = consecutiveFailures > 0 && nextAttemptAtMillis != null

    /** The state of the newest data on screen. The age itself comes from ageText(). */
    fun freshness(nowMillis: Long): Freshness =
        blockFreshness(lastSuccessAtMillis, nowMillis, isReconnecting)

    /**
     * Every block the UI renders gets its own state; nothing is a bare boolean.
     *
     * The anchor is the source's own timestamp when it gave one. A payload that took
     * a minute to arrive, describing a game the source last updated ten minutes ago,
     * is ten minutes old: using our arrival time would print LIVE and let the live
     * clock tick forward on a score nobody has confirmed.
     */
    fun stateFor(entry: ConfirmedMatch, nowMillis: Long): Freshness =
        blockFreshness(
            entry.match.sourceUpdatedAtMillis ?: entry.confirmedAtMillis,
            nowMillis,
            isReconnecting
        )

    /** True when anything on screen is old enough that the age must be stated. */
    fun needsAgeWarning(nowMillis: Long): Boolean {
        val state = freshness(nowMillis)
        return state == Freshness.STALE || state == Freshness.RECONNECTING
    }
}

/**
 * How long to wait between polls while the feed is healthy.
 *
 * Live matches poll at the base interval; a quiet feed polls at half the rate, because
 * nothing is changing and the sources are not free. Failures do not use this: they go
 * down the reconnect ladder in [com.example.ui.components.NexusCadence] instead.
 */
fun nextPollDelayMillis(
    baseIntervalMillis: Long,
    hasLiveMatches: Boolean,
    maxIntervalMillis: Long = 5 * 60 * 1000L
): Long = (if (hasLiveMatches) baseIntervalMillis else baseIntervalMillis * 2)
    .coerceAtMost(maxIntervalMillis)

/** The merged match, as the feed holds it. */
fun MergedMatch.toConfirmed(confirmedAtMillis: Long): ConfirmedMatch = ConfirmedMatch(
    match = match,
    sourceIds = sourceIds,
    confirmedAtMillis = confirmedAtMillis,
    conflicts = conflicts
)

/** Only these ever need a fast poll: a finished match does not change again. */
fun List<ConfirmedMatch>.needingFastRefresh(): List<ConfirmedMatch> =
    filter { it.match.status == MatchState.LIVE || it.match.status == MatchState.SCHEDULED }

/**
 * The state of one block, from its anchor and whether a retry is scheduled.
 *
 * LIVE means the block is inside its live cadence and a poll is running; RECENT means
 * confirmed within the last five minutes; STALE means older than that. A dropped
 * connection is RECONNECTING whatever the age, because "we cannot reach the source"
 * is more useful than the age alone, and the age is still printed beside it.
 */
fun blockFreshness(anchorMillis: Long?, nowMillis: Long, reconnecting: Boolean = false): Freshness = when {
    reconnecting -> Freshness.RECONNECTING
    anchorMillis == null -> Freshness.UNKNOWN
    nowMillis - anchorMillis < 20_000L -> Freshness.LIVE
    nowMillis - anchorMillis < 5 * 60_000L -> Freshness.RECENT
    else -> Freshness.STALE
}
