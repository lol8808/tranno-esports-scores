package com.example.model

/**
 * The games this build can actually answer for.
 *
 * A GameRecord is data, so the list of them is data too. An entry belongs here only
 * when an adapter in this build can serve that game: a name with no source behind it
 * would let a screen offer a game it cannot fill. Adding a game is still an adapter
 * plus an entry, with no screen change.
 *
 * This is also the only place a game id turns into a name. A gameId ("dota2") is an
 * internal key and never appears on screen; when a game has no entry, the caller
 * shows a localized fallback instead of the key.
 */
object GameCatalog {

    val games: List<GameRecord> = listOf(
        GameRecord(
            id = "dota2",
            name = "Dota 2",
            shortName = "Dota",
            iconKey = "dota",
            sortOrder = 10
        ),
        // The two Riot titles this key covers. They are here because an adapter can
        // actually answer for them now, not because Riot is a big name: a game with no
        // source behind it would let a screen offer a page it cannot fill.
        GameRecord(
            id = "league-of-legends",
            name = "League of Legends",
            shortName = "LoL",
            iconKey = "lol",
            sortOrder = 20
        ),
        GameRecord(
            id = "valorant",
            name = "VALORANT",
            shortName = "VAL",
            iconKey = "val",
            sortOrder = 30
        ),
        // Counter-Strike 2 is here because the Liquipedia adapter can answer for it.
        // What it answers with is narrower than Riot's feed and the coverage table says
        // so: fixtures and results, no live score.
        GameRecord(
            id = "counter-strike-2",
            name = "Counter-Strike 2",
            shortName = "CS2",
            iconKey = "cs2",
            sortOrder = 40
        )
    )

    private val byId: Map<String, GameRecord> = games.associateBy { it.id }

    fun forId(gameId: String): GameRecord? = byId[gameId]

    /** The name a screen prints, or null when this build has no record for the game. */
    fun nameFor(gameId: String): String? = byId[gameId]?.name

    fun namesById(): Map<String, String> = games.associate { it.id to it.name }
}
