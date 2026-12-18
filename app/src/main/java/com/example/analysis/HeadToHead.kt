package com.example.analysis

import com.example.model.Match
import com.example.model.Team
import com.example.model.MatchState

/**
 * Head-to-head between two teams, using only finished matches the sources
 * actually returned. A match with no reported winner is counted as undecided,
 * never as a win for either side.
 */
data class HeadToHead(
    val teamA: Team,
    val teamB: Team,
    val meetings: List<Match>,
    val winsA: Int,
    val winsB: Int,
    val undecided: Int
) {
    val hasHistory: Boolean get() = meetings.isNotEmpty()

    /** The record is only ever "within what we have", never a complete history. */
    val windowLabel: String
        get() = when {
            meetings.isEmpty() -> "No previous matches in our data"
            // A decided record must not swallow the undecided ones, and an all-undecided
            // record must not read as 0-0, which would say they never played.
            !hasDecidedResult -> "${meetings.size} previous ${if (meetings.size == 1) "meeting" else "meetings"}, no result reported"
            undecided == 0 -> "$winsA-$winsB in the ${meetings.size} ${if (meetings.size == 1) "meeting" else "meetings"} we have"
            else -> "$winsA-$winsB, $undecided undecided, in the ${meetings.size} ${if (meetings.size == 1) "meeting" else "meetings"} we have"
        }
    val hasDecidedResult: Boolean get() = winsA > 0 || winsB > 0
}

fun headToHead(teamA: Team, teamB: Team, matches: List<Match>): HeadToHead {
    // Tags repeat across games: T1, TL, G2, FNC and NAVI each exist in more than
    // one title, so a meeting only counts inside the same game and, where an id
    // exists, against the same id.
    fun sameTeam(candidate: Team, reference: Team): Boolean =
        candidate.gameId == reference.gameId &&
            if (candidate.id.isNotBlank() && reference.id.isNotBlank()) {
                candidate.id.equals(reference.id, ignoreCase = true)
            } else {
                candidate.tag.equals(reference.tag, ignoreCase = true)
            }

    fun isBetween(match: Match): Boolean =
        (sameTeam(match.teamA, teamA) || sameTeam(match.teamB, teamA)) &&
            (sameTeam(match.teamA, teamB) || sameTeam(match.teamB, teamB))

    val meetings = matches
        .asSequence()
        .filter { it.status == MatchState.FINISHED && isBetween(it) }
        .sortedWith(
            compareByDescending<Match> { it.scheduledAtMillis ?: Long.MIN_VALUE }
                .thenByDescending { it.id }
        )
        .toList()

    var winsA = 0
    var winsB = 0
    var undecided = 0
    meetings.forEach { match ->
        when (match.winnerTeam?.tag?.lowercase()) {
            teamA.tag.lowercase() -> winsA++
            teamB.tag.lowercase() -> winsB++
            else -> undecided++
        }
    }

    return HeadToHead(
        teamA = teamA,
        teamB = teamB,
        meetings = meetings,
        winsA = winsA,
        winsB = winsB,
        undecided = undecided
    )
}
