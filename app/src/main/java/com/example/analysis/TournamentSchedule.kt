package com.example.analysis

import com.example.model.Match
import com.example.model.MatchState

/** A tournament's remaining matches, as far as the snapshot reports them. */
data class TournamentSchedule(
    val tournamentName: String,
    val remaining: List<Match>
) {
    val hasSchedule: Boolean get() = remaining.isNotEmpty()
}

fun remainingSchedule(tournamentName: String, matches: List<Match>): TournamentSchedule {
    val remaining = matches
        .asSequence()
        .filter { it.status == MatchState.SCHEDULED && it.tournamentName.equals(tournamentName, ignoreCase = true) }
        .sortedWith(
            compareBy<Match> { it.scheduledAtMillis == null }
                .thenBy { it.scheduledAtMillis ?: Long.MAX_VALUE }
                .thenBy { it.id }
        )
        .toList()
    return TournamentSchedule(tournamentName, remaining)
}
