package com.example.analysis

import com.example.model.GameCatalog

/**
 * What a game can actually do today, for the empty following screen.
 *
 * The point is the sentence a person needs before they pick a team: which games will show
 * them something, and which need a key first. It is derived from the same coverage table
 * the game page prints, so the promise made here and the promise there cannot drift.
 */
data class GameAvailability(
    val gameId: String,
    val name: String,
    val hasLiveScores: Boolean,
    /** True when this game's source needs a key the app does not have yet. */
    val needsKey: Boolean
)

fun gameAvailability(hasRiotKey: Boolean): List<GameAvailability> =
    GameCatalog.games.mapNotNull { game ->
        val coverage = NexusCoverage.of(game.id) ?: return@mapNotNull null
        GameAvailability(
            gameId = game.id,
            name = game.name,
            hasLiveScores = coverage.canShowLive,
            // Only a game whose source needs a credential can be waiting on one.
            needsKey = !hasRiotKey && coverage.primary.isRiot
        )
    }
