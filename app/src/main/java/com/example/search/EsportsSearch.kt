package com.example.search

import com.example.model.Match
import com.example.model.Player
import com.example.model.Team
import com.example.model.Tournament

/** Search hits grouped by kind, so the UI can show three honest sections. */
data class SearchResults(
    val query: String,
    val matches: List<Match>,
    val teams: List<Team>,
    val players: List<Player>,
    val tournaments: List<Tournament>
) {
    val isEmpty: Boolean get() = matches.isEmpty() && teams.isEmpty() && players.isEmpty() && tournaments.isEmpty()

    /**
     * What the empty state must say. The search covers the loaded snapshot,
     * not the world, and saying otherwise would be a false negative.
     */
    val emptyMessage: String
        get() = "Nothing in the current list matches \"${query.trim()}\". This search covers what the app has loaded, not every team, player, tournament or match that exists."
    val isBlankQuery: Boolean get() = query.isBlank()
}

/**
 * Case-insensitive search over teams, players and tournaments.
 *
 * Results are ordered prefix matches first, then contains matches, then by name,
 * so the same query always produces the same order.
 */
fun searchEsports(
    query: String,
    teams: List<Team>,
    players: List<Player>,
    tournaments: List<Tournament>,
    matches: List<Match> = emptyList(),
    limitPerKind: Int = 6
): SearchResults {
    val term = query.trim().lowercase()
    if (term.isEmpty()) return SearchResults(query, emptyList(), emptyList(), emptyList(), emptyList())

    fun rank(candidates: List<String>): Int = when {
        candidates.any { it.lowercase() == term } -> 0
        candidates.any { it.lowercase().startsWith(term) } -> 1
        candidates.any { it.lowercase().contains(term) } -> 2
        else -> 3
    }

    val teamHits = teams
        .map { it to rank(listOf(it.tag, it.name)) }
        .filter { it.second < 3 }
        .sortedWith(compareBy({ it.second }, { it.first.name.lowercase() }))
        .take(limitPerKind)
        .map { it.first }

    val playerHits = players
        .map { it to rank(listOf(it.gamertag, it.realName, it.teamName)) }
        .filter { it.second < 3 }
        .sortedWith(compareBy({ it.second }, { it.first.gamertag.lowercase() }))
        .take(limitPerKind)
        .map { it.first }

    val tournamentHits = tournaments
        .map { it to rank(listOf(it.name)) }
        .filter { it.second < 3 }
        .sortedWith(compareBy({ it.second }, { it.first.name.lowercase() }))
        .take(limitPerKind)
        .map { it.first }

    // A match is the likeliest thing someone types a team name to find, so it is
    // searched by both teams, the event and the stage. Newest first within a rank.
    val matchHits = matches
        .map {
            it to rank(
                listOf(
                    it.teamA.tag, it.teamA.name, it.teamB.tag, it.teamB.name,
                    it.tournamentName, it.stage
                )
            )
        }
        .filter { it.second < 3 }
        .sortedWith(
            compareBy({ it.second }, { -(it.first.scheduledAtMillis ?: Long.MIN_VALUE) })
        )
        .take(limitPerKind)
        .map { it.first }

    return SearchResults(query, matchHits, teamHits, playerHits, tournamentHits)
}
