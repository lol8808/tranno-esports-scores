package com.example.data.catalog

import com.example.data.merge.TeamIdentity
import com.example.data.source.TeamListOutcome
import com.example.data.source.TeamListSource
import com.example.model.Team

/**
 * What a team search came back with.
 *
 * The difference between these three cases is the whole point of the catalogue. A
 * game with no team list is not a game with no teams, and an empty result is not a
 * failure: the screen has to be able to tell the user which of the three it is.
 */
sealed interface CatalogResult {
    val gameId: String

    /**
     * Real teams, with where they came from and how current that is.
     *
     * [failedSourceNames] and [stale] exist because a list can be real and out of date
     * at the same time: when one source of two fails, or when the list came from the
     * source's own cache after a failed refresh, the screen has to be able to say so
     * instead of presenting it as today's answer.
     */
    data class Results(
        override val gameId: String,
        val teams: List<Team>,
        /** True when a source answered with its full team list, not only observed teams. */
        val fromTeamList: Boolean,
        /** Teams seen in match feeds for this game, which is where the list comes from otherwise. */
        val observedCount: Int,
        val sourceNames: Set<String>,
        val failedSourceNames: Set<String> = emptySet(),
        /** True when the list was served from a source's cache after a failed refresh. */
        val stale: Boolean = false,
        /** When that cached list was last refreshed. Null when the list is current. */
        val staleSinceMillis: Long? = null
    ) : CatalogResult

    /** A source exists for this game but did not answer. */
    data class Unavailable(
        override val gameId: String,
        val reason: String,
        val observedCount: Int,
        val sourceNames: Set<String>
    ) : CatalogResult

    /** No source this app talks to can list the teams in this game at all. */
    data class NoTeamList(
        override val gameId: String,
        val observedCount: Int
    ) : CatalogResult
}

/**
 * The team catalogue: a real query, not an array.
 *
 * For a game where a source can list its teams (Dota 2 through OpenDota today), the
 * list is that source's whole list, cached by the source itself. For every other game
 * the catalogue falls back to the teams the match feeds have actually shown, and says
 * that is what it is. Where neither exists, it says so in words.
 *
 * A team found here can be followed even if the app has never seen it play: the caller
 * stores the record it gets back, so My Teams, alerts and the widget have something
 * real to work with before any match exists.
 */
class TeamCatalog(
    private val listSources: List<TeamListSource>
) {

    /** The games this app can answer "which teams exist" for, from a real source list. */
    fun gamesWithTeamList(): Set<String> = listSources.flatMap { it.gameIds }.toSet()

    fun sourcesFor(gameId: String): List<TeamListSource> = listSources.filter { gameId in it.gameIds }

    /**
     * Searches one game's teams.
     *
     * [observed] is what the match feeds have returned for this game. It is a second,
     * weaker source of teams and is labelled as such in the result.
     */
    suspend fun search(
        gameId: String,
        query: String,
        observed: List<Team> = emptyList(),
        limit: Int = 40
    ): CatalogResult {
        val observedForGame = observed.filter { it.gameId == gameId }
        val sources = sourcesFor(gameId)

        if (sources.isEmpty()) {
            return if (observedForGame.isEmpty()) {
                CatalogResult.NoTeamList(gameId = gameId, observedCount = 0)
            } else {
                CatalogResult.Results(
                    gameId = gameId,
                    teams = rankTeams(observedForGame, query, limit),
                    fromTeamList = false,
                    observedCount = observedForGame.size,
                    // No source name: these teams came from match feeds, and
                    // fromTeamList = false is what says so. The screen prints the
                    // localized sentence rather than this layer inventing English.
                    sourceNames = emptySet()
                )
            }
        }

        val failures = mutableListOf<String>()
        val failedNames = mutableSetOf<String>()
        val listed = mutableListOf<Team>()
        val answeredBy = mutableSetOf<String>()
        var stale = false
        var staleSince: Long? = null
        sources.forEach { source ->
            when (val outcome = source.teamsFor(gameId)) {
                is TeamListOutcome.Listed -> {
                    listed += outcome.teams
                    answeredBy += source.displayName
                    if (outcome.servedFromCache) {
                        stale = true
                        // The oldest cached timestamp wins: the list is as old as its
                        // stalest part, never as fresh as its best.
                        staleSince = listOfNotNull(staleSince, outcome.cachedAtMillis).minOrNull()
                        outcome.failureReason?.let { reason ->
                            failures += "${source.displayName}: $reason"
                            failedNames += source.displayName
                        }
                    }
                }
                is TeamListOutcome.Failed -> {
                    failures += "${source.displayName}: ${outcome.reason}"
                    failedNames += source.displayName
                }
            }
        }

        if (listed.isEmpty() && answeredBy.isNotEmpty()) {
            // A source answered, with nothing in it. That is a fact about the game,
            // not a failure, and it must not be reported as unavailable.
            return CatalogResult.Results(
                gameId = gameId,
                teams = rankTeams(observedForGame, query, limit),
                fromTeamList = true,
                observedCount = observedForGame.size,
                sourceNames = answeredBy,
                failedSourceNames = failedNames
            )
        }

        if (listed.isEmpty()) {
            return if (observedForGame.isEmpty()) {
                CatalogResult.Unavailable(
                    gameId = gameId,
                    reason = failures.joinToString("; ").ifBlank { "no team list came back" },
                    observedCount = 0,
                    sourceNames = sources.map { it.displayName }.toSet()
                )
            } else {
                CatalogResult.Results(
                    gameId = gameId,
                    teams = rankTeams(observedForGame, query, limit),
                    fromTeamList = false,
                    observedCount = observedForGame.size,
                    sourceNames = emptySet(),
                    failedSourceNames = failedNames
                )
            }
        }

        // The source list plus the teams the feeds showed, collapsed by identity so the
        // same team does not appear twice under two spellings.
        val combined = TeamIdentity.collapse(listed + observedForGame)
        return CatalogResult.Results(
            gameId = gameId,
            teams = rankTeams(combined, query, limit),
            fromTeamList = true,
            observedCount = observedForGame.size,
            sourceNames = answeredBy,
            failedSourceNames = failedNames,
            stale = stale,
            staleSinceMillis = staleSince
        )
    }
}

/**
 * Text ranking, and nothing else.
 *
 * There is no "suggested for you" order here and no popularity score: a query matches
 * a tag or a name, and the order is exact tag, then tag prefix, then name prefix, then
 * name contains, then alphabetical. A blank query is alphabetical, which is the only
 * order that is true without knowing anything about the user.
 */
fun rankTeams(teams: List<Team>, query: String, limit: Int = 40): List<Team> {
    val trimmed = query.trim()
    if (trimmed.isEmpty()) {
        // No query keeps the order the source sent, which for OpenDota is matches played
        // descending: the catalogue's default list is "the teams that actually compete",
        // not the alphabet. A search still ranks by how well it matches.
        return teams.take(limit)
    }
    val needle = trimmed.lowercase()
    return teams
        .mapNotNull { team ->
            val name = team.name.lowercase()
            val tag = team.tag.lowercase()
            val score = when {
                tag == needle -> 0
                tag.startsWith(needle) -> 1
                name.startsWith(needle) -> 2
                name.contains(needle) -> 3
                else -> null
            }
            score?.let { it to team }
        }
        .sortedWith(compareBy({ it.first }, { it.second.name.lowercase() }, { it.second.tag }))
        .map { it.second }
        .take(limit)
}
