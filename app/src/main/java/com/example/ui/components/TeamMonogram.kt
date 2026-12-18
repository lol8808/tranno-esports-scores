package com.example.ui.components

import com.example.model.Team

/**
 * The letters a team without a logo shows.
 *
 * The source's own code, up to three characters, because that is the abbreviation the
 * organisation chose; the initials of the name when there is no code. A team we cannot
 * identify at all still gets a character rather than an empty square.
 */
/**
 * The letters a crest tile shows.
 *
 * The provider's own tag when it published one, because that is the abbreviation the
 * organisation chose for itself: HULIGANI is "HU", TORONTOTOKYO is "TORONTO", Kalmychata
 * is "Kalm". Our derived code stays the fallback for a source that gives no tag, and the
 * tile is the only surface that reads it, so it can be longer than three characters -
 * [NexusMonogram] sizes the text to the tile rather than cutting the word.
 */
fun crestLabel(team: Team): String {
    val tag = team.tag.trim().uppercase()
    if (tag.isNotEmpty()) return tag.take(MAX_TILE_LABEL)
    return monogramFor(team)
}

/** A tile holds a word, not a paragraph. Seven characters is the widest tag in the feed. */
private const val MAX_TILE_LABEL = 7

fun monogramFor(team: Team): String {
    val code = team.tag.trim()
    if (code.isNotEmpty()) {
        val cleaned = code.filter { it.isLetterOrDigit() }
        if (cleaned.isNotEmpty()) return cleaned.take(3).uppercase()
    }
    val name = team.name.trim()
    if (name.isEmpty()) return "?"
    val words = name.split(Regex("\\s+")).filter { it.isNotBlank() }
    if (words.isEmpty()) return "?"
    val initials = words.take(3).mapNotNull { it.firstOrNull() }.joinToString("").uppercase()
    return initials.ifEmpty { "?" }
}
