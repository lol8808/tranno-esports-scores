package com.example.model

/**
 * A game, as data.
 *
 * There is no Game enum in this app and there must never be one: a game is a record
 * that a source adapter serves, and adding PUBG Mobile or Honor of Kings has to be a
 * new adapter plus a catalogue entry, with no screen change and no new `when` branch.
 *
 * Nothing here is a brand colour. A game's accent comes from the competition record
 * when a source reports one; otherwise the theme's accent is used. A hardcoded
 * game-to-colour map is the hardcoded team list in colour form.
 */
data class GameRecord(
    /** Stable id the adapters and stored rows use, e.g. "dota2". Never shown to a user. */
    val id: String,
    /** The name a screen prints. The only place a game's name comes from. */
    val name: String,
    val shortName: String = name,
    /** A key the UI resolves to an icon it already ships; never a URL and never a colour. */
    val iconKey: String = "",
    /** Sort weight when several games are listed together. Ties break on name. */
    val sortOrder: Int = 100
)
