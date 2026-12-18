package com.example.data.source

/**
 * Which game a Riot series belongs to.
 *
 * Central Data reports a title id, Series State reports only a shortened code, so both
 * are mapped here, in one place. The map is deliberately short: this key is scoped to
 * these two titles, and a title id outside it stays unattributed rather than being
 * guessed at. CS2 is not in it because Riot does not serve CS2 (titleId 1 returns
 * totalCount 0), and adding it through this source would be inventing coverage.
 */
object RiotTitle {

    const val LEAGUE = "3"
    const val VALORANT = "6"

    const val GAME_LEAGUE = "league-of-legends"
    const val GAME_VALORANT = "valorant"

    /** The ids this key is scoped to, for the Central Data filter. */
    val allIds: List<String> = listOf(LEAGUE, VALORANT)

    private val byId = mapOf(
        LEAGUE to GAME_LEAGUE,
        VALORANT to GAME_VALORANT
    )

    /** Shortened codes as Series State reports them. */
    private val byCode = mapOf(
        "lol" to GAME_LEAGUE,
        "val" to GAME_VALORANT
    )

    /** The app's game id for a Central Data title id, or null when the key does not cover it. */
    fun gameIdForTitleId(titleId: String?): String? =
        titleId?.trim()?.let { byId[it] }

    /** The app's game id for a shortened title code, or null. */
    fun gameIdForCode(code: String?): String? =
        code?.trim()?.lowercase()?.let { byCode[it] }

    fun isCovered(gameId: String?): Boolean = gameId == GAME_LEAGUE || gameId == GAME_VALORANT
}
