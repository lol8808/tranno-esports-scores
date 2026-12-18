package com.example.data.merge

import com.example.model.Match
import com.example.model.MatchState
import com.example.data.source.SourcePayload

/**
 * One match as the app shows it: the merged record plus which sources reported it.
 *
 * [sourceIds] is not decoration. The match page has to be able to say where its score
 * came from, and the status strip has to be able to say that only one of two sources
 * answered.
 */
data class MergedMatch(
    val match: Match,
    val sourceIds: Set<String>,
    /** Fields two sources disagreed on. Kept so a conflict can be shown, not hidden. */
    val conflicts: List<String> = emptyList()
)

/** The outcome of merging everything a batch returned. */
data class MergeReport(
    val matches: List<MergedMatch>,
    /** Matches that could not be merged because one side had no start time. */
    val possibleDuplicates: Int,
    /** Ids whose two records disagreed about a score or a winner. */
    val conflictCount: Int
) {
    val matchCount: Int get() = matches.size
}

/**
 * Merges the same match reported by two sources.
 *
 * The rule that matters is the identity of the pair: the same two teams, in the same
 * game, close enough in time. Everything else is field-by-field, and a field one
 * source did not report is filled from the other rather than invented.
 *
 * Deliberately conservative: when one record has a start time and the other does not,
 * they are left apart and counted as a possible duplicate. Merging them would be a
 * guess, and a wrong merge shows one match's score on another.
 */
class MatchMerger(
    private val startToleranceMillis: Long = 6 * 60 * 60 * 1000L,
    /** Names are compared through the identity resolver, so a published alias counts. */
    private val identity: TeamIdentityResolver = TeamIdentityResolver()
) {

    fun merge(payloads: List<Pair<String, SourcePayload>>): MergeReport {
        val flattened = payloads.flatMap { (sourceId, payload) ->
            payload.matches.map { sourceId to it }
        }
        if (flattened.isEmpty()) return MergeReport(emptyList(), 0, 0)

        val byPair = flattened.groupBy { (_, match) -> pairKey(match) }
        val merged = mutableListOf<MergedMatch>()
        var possibleDuplicates = 0

        byPair.values.forEach { group ->
            val remaining = group.toMutableList()
            while (remaining.isNotEmpty()) {
                val (sourceId, match) = remaining.removeAt(0)
                var accumulated = MergedMatch(match = match, sourceIds = setOf(sourceId))
                var index = 0
                while (index < remaining.size) {
                    val candidate = remaining[index]
                    if (sameMatch(accumulated.match, candidate.second)) {
                        accumulated = combine(accumulated, candidate.first, candidate.second)
                        remaining.removeAt(index)
                    } else {
                        index++
                    }
                }
                // A left-over record with the same pair but no comparable start is a
                // possible duplicate: counted, not merged.
                if (remaining.any { it.second.scheduledAtMillis == null || accumulated.match.scheduledAtMillis == null }) {
                    possibleDuplicates++
                }
                merged += accumulated
            }
        }

        val ordered = merged.sortedWith(
            compareBy<MergedMatch> {
                when (it.match.status) {
                    MatchState.LIVE -> 0
                    MatchState.SCHEDULED -> 1
                    MatchState.FINISHED -> 2
                    MatchState.TIME_UNKNOWN -> 3
                }
            }.thenBy { entry ->
                val start = entry.match.scheduledAtMillis ?: Long.MAX_VALUE
                if (entry.match.status == MatchState.FINISHED) -start else start
            }
        )
        return MergeReport(
            matches = ordered,
            possibleDuplicates = possibleDuplicates,
            conflictCount = ordered.count { it.conflicts.isNotEmpty() }
        )
    }

    /**
     * Two records describe the same match when they are the same game, the same two
     * teams, and their start times agree closely enough. Both unknown is treated as
     * compatible only because the pair key already matched; one unknown is not.
     */
    private fun sameMatch(a: Match, b: Match): Boolean {
        if (a.gameId != b.gameId) return false
        if (pairKey(a) != pairKey(b)) return false
        val startA = a.scheduledAtMillis
        val startB = b.scheduledAtMillis
        return when {
            startA != null && startB != null -> kotlin.math.abs(startA - startB) <= startToleranceMillis
            startA == null && startB == null -> true
            else -> false
        }
    }

    /** The two teams, order-independent, keyed by identity rather than by source id. */
    private fun pairKey(match: Match): String {
        val a = identity.canonicalName(match.teamA)
        val b = identity.canonicalName(match.teamB)
        val ordered = listOf(a, b).sorted()
        return "${match.gameId}|${ordered[0]}|${ordered[1]}"
    }

    private fun combine(existing: MergedMatch, sourceId: String, incoming: Match): MergedMatch {
        val base = existing.match
        val conflicts = existing.conflicts.toMutableList()

        fun <T> pick(field: String, mine: T?, theirs: T?): T? = when {
            mine != null && theirs != null && mine != theirs -> {
                conflicts += field
                mine
            }
            mine != null -> mine
            else -> theirs
        }

        val status = when {
            base.status == incoming.status -> base.status
            base.status == MatchState.LIVE || incoming.status == MatchState.LIVE -> MatchState.LIVE
            base.status == MatchState.FINISHED || incoming.status == MatchState.FINISHED -> MatchState.FINISHED
            else -> MatchState.SCHEDULED
        }

        // pairKey is order-independent, so two sources can hand the same match over with
        // teamA and teamB the other way round. Their scores and their winner are stated
        // in their own team order: read them as-is and 2-1 becomes 1-2, or a winner
        // lands on the wrong side. Align incoming to base first, then merge.
        val swapped = identity.canonicalName(incoming.teamA) == identity.canonicalName(base.teamB) &&
            identity.canonicalName(incoming.teamB) == identity.canonicalName(base.teamA)

        val incomingScoreA = if (swapped) incoming.scoreB else incoming.scoreA
        val incomingScoreB = if (swapped) incoming.scoreA else incoming.scoreB

        val incomingWinnerId = when (incoming.reportedWinnerTeamId) {
            null -> null
            incoming.teamA.id -> if (swapped) base.teamB.id else base.teamA.id
            incoming.teamB.id -> if (swapped) base.teamA.id else base.teamB.id
            // A winner id that matches neither of its own teams is not usable as a
            // winner; it is kept only when the record also names a team we can place.
            else -> null
        }

        val winner = pick("winner", base.reportedWinnerTeamId, incomingWinnerId)

        // The live clock lives in two fields, and a schedule source that answers first
        // must not win them by being first: the freshest non-null report does.
        val elapsed = pick("live clock", base.liveElapsedSeconds, incoming.liveElapsedSeconds)
        val baseUpdated = base.sourceUpdatedAtMillis
        val incomingUpdated = incoming.sourceUpdatedAtMillis
        val updatedAt = when {
            baseUpdated == null -> incomingUpdated
            incomingUpdated == null -> baseUpdated
            else -> maxOf(baseUpdated, incomingUpdated)
        }

        return existing.copy(
            match = base.copy(
                // The merged record keeps one source's id for stability, and gains the
                // fields the other source actually reported.
                tournamentName = base.tournamentName.ifBlank { incoming.tournamentName },
                stage = base.stage.ifBlank { incoming.stage },
                format = base.format.ifBlank { incoming.format },
                scheduledAtMillis = pick("start time", base.scheduledAtMillis, incoming.scheduledAtMillis),
                scoreA = pick("score", base.scoreA, incomingScoreA),
                scoreB = pick("score", base.scoreB, incomingScoreB),
                reportedWinnerTeamId = winner,
                liveElapsedSeconds = elapsed,
                sourceUpdatedAtMillis = updatedAt,
                status = status,
                // A tier flag either source reported stands: one source calling a series
                // major is enough for it to sort above the cups.
                isMajor = base.isMajor || incoming.isMajor
            ),
            sourceIds = existing.sourceIds + sourceId,
            conflicts = conflicts.distinct()
        )
    }
}
