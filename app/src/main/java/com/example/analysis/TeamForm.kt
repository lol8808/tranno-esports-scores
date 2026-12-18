package com.example.analysis

import com.example.model.FormResult
import com.example.model.Match
import com.example.model.Team
import com.example.model.MatchState

data class TeamForm(
    val teamTag: String,
    val results: List<FormResult>
) {
    val hasResults: Boolean get() = results.isNotEmpty()

    /** The strip is a slice of the loaded window, so it says so. */
    val windowLabel: String
        get() = if (results.isEmpty()) "No finished matches in our data"
        else "Last ${results.size} ${if (results.size == 1) "result" else "results"} in our data"
}

/**
 * Every match in the snapshot that involves this team, newest first.
 *
 * The snapshot holds every game at once and tags repeat across them, so a match only
 * counts when the game and the team identity both match. This is the one place that
 * decides that, so the form strip, the team sheet's results and its head to head can
 * never disagree about which matches belong to the team.
 */
fun teamMatchesFor(teamTag: String, matches: List<Match>): List<Match> {
    val reference = matches.firstOrNull { match ->
        match.teamA.tag.equals(teamTag, ignoreCase = true) || match.teamB.tag.equals(teamTag, ignoreCase = true)
    }?.let { match ->
        if (match.teamA.tag.equals(teamTag, ignoreCase = true)) match.teamA else match.teamB
    } ?: return emptyList()

    fun same(candidate: Team): Boolean =
        candidate.gameId == reference.gameId &&
            if (candidate.id.isNotBlank() && reference.id.isNotBlank()) {
                candidate.id.equals(reference.id, ignoreCase = true)
            } else {
                candidate.tag.equals(reference.tag, ignoreCase = true)
            }

    return matches
        .filter { same(it.teamA) || same(it.teamB) }
        .sortedWith(
            compareByDescending<Match> { it.scheduledAtMillis ?: Long.MIN_VALUE }
                .thenByDescending { it.id }
        )
}

/** The team's finished matches, newest first, capped at [size]. */
fun teamRecentMatches(teamTag: String, matches: List<Match>, size: Int = 5): List<Match> =
    teamMatchesFor(teamTag, matches)
        .filter { it.status == MatchState.FINISHED }
        .take(size)

/**
 * The team's most recent finished results, newest first. A match without a
 * reported winner becomes UNKNOWN rather than a loss.
 */
fun teamForm(teamTag: String, matches: List<Match>, size: Int = 5): TeamForm {
    val results = teamRecentMatches(teamTag, matches, size)
        .map { match ->
            val winner = match.winnerTeam?.tag
            when {
                winner != null && winner.equals(teamTag, ignoreCase = true) -> FormResult.WIN
                winner != null -> FormResult.LOSS
                // A reported level score is a draw; silence is still unknown.
                match.scoreA != null && match.scoreB != null && match.scoreA == match.scoreB -> FormResult.DRAW
                else -> FormResult.UNKNOWN
            }
        }
        .toList()

    return TeamForm(teamTag, results)
}
