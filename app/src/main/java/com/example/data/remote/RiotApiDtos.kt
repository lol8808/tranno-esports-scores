package com.example.data.remote

import com.squareup.moshi.Json

/**
 * Riot Open Access (powered by GRID), as confirmed against the live endpoints.
 *
 * Every field here appears in a response that was actually returned on 2026-12-17.
 * Nothing is guessed: a field that is not in those responses is not in these classes,
 * and the queries in [RiotGraphQl] ask for exactly these fields.
 */

data class GraphQlRequest(
    val query: String,
    val variables: Map<String, Any?>? = null
)

data class GraphQlResponse<T>(
    val data: T? = null,
    val errors: List<GraphQlError>? = null
)

data class GraphQlError(
    val message: String? = null,
    val path: List<Any?>? = null
)

// --- Central Data: fixtures, teams, tournaments ---------------------------------

data class CentralDataPayload(
    val allSeries: SeriesConnection? = null
)

data class SeriesConnection(
    val totalCount: Int? = null,
    val edges: List<SeriesEdge>? = null
)

data class SeriesEdge(
    val node: SeriesNode? = null
)

data class SeriesNode(
    val id: String? = null,
    val startTimeScheduled: String? = null,
    /** ESPORTS for a real series, LOOPFEED for the replayable sandbox. */
    val type: String? = null,
    /**
     * When Central Data last updated this series. A schedule row can therefore carry its
     * own freshness instead of only a live row having an anchor.
     */
    val updatedAt: String? = null,
    /** The game. Present on every series; this is what attributes a row to a game. */
    val title: SeriesTitle? = null,
    val teams: List<SeriesTeamRef>? = null,
    val tournament: SeriesTournament? = null
)

/**
 * The game a series belongs to, from Central Data.
 *
 * [id] is the stable discriminator ("3" League of Legends, "6" Valorant).
 * `logoUrl` exists on the type but is PERMISSION_DENIED for this key, so it is not
 * requested and nothing here depends on a title logo.
 */
data class SeriesTitle(
    val id: String? = null,
    val name: String? = null,
    val nameShortened: String? = null
)

data class SeriesTeamRef(
    val baseInfo: TeamBaseInfo? = null
)

data class TeamBaseInfo(
    val id: String? = null,
    val name: String? = null
)

data class SeriesTournament(
    val id: String? = null,
    val name: String? = null
)

// --- Series State: the live and finished snapshot -------------------------------

data class SeriesStatePayload(
    val seriesState: SeriesStateDto? = null
)

data class SeriesStateDto(
    val id: String? = null,
    val format: String? = null,
    val started: Boolean? = null,
    val finished: Boolean? = null,
    val forfeited: Boolean? = null,
    val valid: Boolean? = null,
    val invalidationReason: String? = null,
    /** ISO-8601. When the series began. */
    val startedAt: String? = null,
    /**
     * ISO-8601. When Riot last confirmed this snapshot. This is the row's anchor:
     * it lags real time by about five minutes, and that lag is a fact we print
     * rather than hide.
     */
    val updatedAt: String? = null,
    /** The game, by shortened code only: Series State carries no title id. */
    val title: SeriesStateTitle? = null,
    val teams: List<SeriesStateTeam>? = null,
    val games: List<SeriesStateGame>? = null,
    val duration: Long? = null
)

data class SeriesStateTitle(
    val nameShortened: String? = null
)

data class SeriesStateTeam(
    val name: String? = null,
    val won: Boolean? = null,
    val score: Int? = null
)

data class SeriesStateGame(
    val id: String? = null,
    val started: Boolean? = null,
    val finished: Boolean? = null,
    /** A game carries no wall-clock timestamp of its own, only the match clock. */
    val clock: GameClock? = null
)

data class GameClock(
    val currentSeconds: Int? = null
)
