package com.example.analysis

import com.example.data.source.NexusSource
import com.example.data.source.NexusSources
import com.example.model.GameCatalog
import com.example.model.GameRecord

/**
 * What the app can honestly show, per game.
 *
 * Five games' worth of data sit on wildly unequal feeds. The old app closed that gap
 * by inventing content. This closes it by declaring the gap.
 *
 * The unit is a CAPABILITY, not a score. A coverage percentage is an invented number
 * about a real thing: nobody measures it, so it cannot be wrong, so it is not
 * information. Ten booleans about what a feed actually reports can each be checked and
 * each be wrong.
 *
 * Two consequences the rest of the app depends on:
 *  - a live surface exists only where [NexusCapability.LIVE_SCORE] is set, so a game
 *    without a live feed can never produce a live row by accident;
 *  - a missing capability removes a surface instead of emptying it. One line appears
 *    only where a slot would otherwise be blank on a screen that promised it.
 *
 * Coverage is a build-time claim. A failed request is the freshness system's business,
 * never coverage's: downgrading a capability at runtime would let a bad minute read as
 * a permanent limitation.
 */
enum class NexusCapability {
    FIXTURES,
    RESULTS,
    LIVE_SCORE,
    LIVE_CLOCK,
    SERIES_MAPS,
    DRAFTS,
    STANDINGS,
    BRACKETS,
    ROSTERS,
    STATS
}

/** How often the primary feed actually moves, which is what the promise line says. */
enum class NexusCadenceBand { LIVE, PER_MINUTE, PER_HOUR }

/**
 * One game's honest coverage.
 *
 * The game is a [GameRecord], not an enum: a game is data in this app, and adding one
 * is an adapter plus a catalogue entry, never a new branch in a screen.
 */
data class GameCoverage(
    val game: GameRecord,
    val primary: NexusSource,
    val supporting: List<NexusSource> = emptyList(),
    val capabilities: Set<NexusCapability>,
    val cadence: NexusCadenceBand,
    /**
     * True when the feed stamps each series with its own update time, so a row's age
     * comes from the row rather than from the screen. Both Riot and OpenDota do.
     */
    val rowCarriesOwnAge: Boolean = false
) {
    val canShowLive: Boolean get() = NexusCapability.LIVE_SCORE in capabilities
}

/**
 * "Fixtures, results and live scores": the capability list as one phrase.
 *
 * Pure on purpose. The separator and the conjunction are the language's own strings -
 * an English comma, an Arabic comma, a space around each - and the one thing that must
 * never happen is losing the spaces between them, which is what produced
 * "Fixtures,resultsandlivescores" on the games screen. Keeping the join here means a
 * test can assert the spacing without a Compose context.
 */
fun joinCapabilityPhrases(
    phrases: List<String>,
    separator: String,
    conjunction: String
): String = when (phrases.size) {
    0 -> ""
    1 -> phrases.first()
    else -> phrases.dropLast(1).joinToString(separator) + conjunction + phrases.last()
}

object NexusCoverage {

    /**
     * The catalogue's games, each with what its adapter actually returns.
     *
     * Nothing is listed here that an adapter cannot fill: a game with no source is not
     * a game, and a tab for it would be a promise with nothing behind it. CS2 and MLBB
     * join this list the moment their adapters land, as one entry each.
     */
    private val entries: Map<String, GameCoverage> = buildMap {
        GameCatalog.forId("dota2")?.let { game ->
            put(
                game.id,
                GameCoverage(
                    game = game,
                    primary = NexusSources.openDota,
                    capabilities = setOf(
                        NexusCapability.FIXTURES,
                        NexusCapability.RESULTS,
                        NexusCapability.LIVE_SCORE,
                        // OpenDota's live payload reports game time, and this app maps it
                        // to the row's clock. Declaring no clock would remove a number the
                        // source actually sends.
                        NexusCapability.LIVE_CLOCK
                    ),
                    cadence = NexusCadenceBand.LIVE,
                    rowCarriesOwnAge = true
                )
            )
        }
        // VALORANT from StatRadar, which states live, upcoming and finished itself, so
        // this game has a live surface without a key. Riot Open Access stays supporting:
        // with a key it can add its own live rows on top.
        GameCatalog.forId("valorant")?.let { game ->
            put(
                game.id,
                GameCoverage(
                    game = game,
                    primary = NexusSources.statradar,
                    supporting = listOf(NexusSources.riot),
                    capabilities = setOf(
                        NexusCapability.FIXTURES,
                        NexusCapability.RESULTS,
                        NexusCapability.LIVE_SCORE
                    ),
                    // The endpoint is polled once a minute and reports liveness itself.
                    cadence = NexusCadenceBand.PER_MINUTE,
                    // No per-series update time in the feed, so a row cannot say its own
                    // age: this app read it at a known moment and that is all.
                    rowCarriesOwnAge = false
                )
            )
        }
        // League of Legends runs on Leaguepedia, and that is a different promise from
        // Riot's: fixtures and results, and no live state at all. The wiki has no
        // in-progress flag, so a match with no result is a scheduled row with its kickoff
        // time and nothing else - which is why LIVE_SCORE is absent here and the live
        // surface skips this game by itself. Riot Open Access stays listed as supporting:
        // with a key it adds live scores on top, and this entry is the floor, not the
        // ceiling.
        GameCatalog.forId("league-of-legends")?.let { game ->
            put(
                game.id,
                GameCoverage(
                    game = game,
                    primary = NexusSources.leaguepedia,
                    supporting = listOf(NexusSources.riot),
                    capabilities = setOf(
                        NexusCapability.FIXTURES,
                        NexusCapability.RESULTS
                    ),
                    // A wiki edited by hand, polled every ten minutes. It is not a
                    // per-minute feed, and saying so is the difference between a slow
                    // source and a broken one.
                    cadence = NexusCadenceBand.PER_HOUR,
                    // The adapter stamps each row with the moment this app read the page,
                    // which is a real anchor: a row can say how old it is.
                    rowCarriesOwnAge = true
                )
            )
        }
        // Counter-Strike 2 from StatRadar. It used to be the honest thin case - a wiki
        // ticker with fixtures and results and no live feed - and it is not thin any
        // more: the feed says live, upcoming or finished for every series and carries the
        // series score. Major-flagged series only, so the board shows the tier and not
        // the cups.
        GameCatalog.forId("counter-strike-2")?.let { game ->
            put(
                game.id,
                GameCoverage(
                    game = game,
                    primary = NexusSources.statradar,
                    capabilities = setOf(
                        NexusCapability.FIXTURES,
                        NexusCapability.RESULTS,
                        NexusCapability.LIVE_SCORE
                    ),
                    cadence = NexusCadenceBand.PER_MINUTE,
                    // The feed stamps no update time per series: a row's age is when this
                    // app read it, and the flag says the row cannot speak for itself.
                    rowCarriesOwnAge = false
                )
            )
        }
    }

    val all: List<GameCoverage> = GameCatalog.games.mapNotNull { entries[it.id] }

    fun of(gameId: String): GameCoverage? = entries[gameId]

    fun can(gameId: String, capability: NexusCapability): Boolean =
        entries[gameId]?.capabilities?.contains(capability) == true

    /**
     * The games that may put a live row on a screen. A game whose feed has no live score
     * is absent, which is how a thin game is kept off the live surface without anyone
     * remembering to prevent it.
     */
    val liveGameIds: Set<String> =
        all.filter { it.canShowLive }.map { it.game.id }.toSet()
}
