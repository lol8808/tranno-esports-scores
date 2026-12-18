package com.example.data.catalog

import com.example.model.Match
import com.example.model.Team

/**
 * The teams the match feeds have actually shown, per game.
 *
 * This exists because only one source in this build can list a game's teams (OpenDota
 * for Dota 2). Riot publishes no team list, and Liquipedia's ticker names teams without
 * listing them. Without this, the follow surface would tell a League or VALORANT player
 * that there is nothing to follow, which is false: the teams are on screen every day.
 *
 * What it is not: a substitute for a real team list. A result built from this is marked
 * as coming from matches, and the screen says so, because "teams we have seen play" is a
 * narrower fact than "teams that exist".
 */
object ObservedTeams {

    private const val MAX_PER_GAME = 400

    private val byGame = mutableMapOf<String, LinkedHashMap<String, Team>>()

    @Synchronized
    fun record(matches: List<Match>) {
        matches.forEach { match ->
            listOf(match.teamA, match.teamB).forEach { team ->
                if (team.name.isBlank() || team.gameId.isBlank()) return@forEach
                val forGame = byGame.getOrPut(team.gameId) { LinkedHashMap() }
                // The newest sighting wins, so a team that changed its logo or tag does
                // not keep an old record for ever.
                forGame[team.id] = team
                if (forGame.size > MAX_PER_GAME) {
                    val oldest = forGame.keys.firstOrNull()
                    if (oldest != null) forGame.remove(oldest)
                }
            }
        }
    }

    @Synchronized
    fun forGame(gameId: String): List<Team> = byGame[gameId]?.values?.toList().orEmpty()

    @Synchronized
    fun all(): Map<String, List<Team>> = byGame.mapValues { it.value.values.toList() }

    @Synchronized
    fun clear() = byGame.clear()
}
