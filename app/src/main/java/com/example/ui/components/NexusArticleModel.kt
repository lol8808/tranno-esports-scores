package com.example.ui.components

/**
 * A news outlet, and one of its articles.
 *
 * Kept out of the Compose file on purpose: the data layer builds these, the screen draws
 * them, and a model that lives inside a UI file cannot be compiled or tested without a
 * Compose toolchain. The fields say what we are allowed to show, not what a feed offers:
 * [imageAllowed] is the licence, not the feed's own choice.
 */
data class NexusOutlet(
    val id: String,
    val name: String,
    val monogram: String,
    val termsNote: String,
    val imageAllowed: Boolean = true,
    /** A required attribution string, rendered under the headline when present. */
    val attribution: String? = null,
)

data class NexusArticle(
    val id: String,
    val headline: String,
    val outlet: NexusOutlet,
    /** Null when the feed does not timestamp its items. */
    val publishedAtMillis: Long? = null,
    /** Null when the feed carries no image, or when its terms forbid ours. */
    val imageUrl: String? = null,
    val url: String,
    /** The game the article is about, when the feed says so. */
    val game: com.example.model.GameRecord? = null,
)

/**
 * The letters inside an outlet's tile: derived from the outlet's own name, never typed
 * beside it. One word gives its initial ("Valve" -> V); several give their initials
 * ("Esports Insider" -> EI), up to three, which is what a 76dp tile holds at 17sp.
 *
 * A name with no Latin letters at all gives its first character rather than nothing:
 * the tile is part of the row's shape, and an empty tile reads as a missing image.
 */
fun outletMark(name: String): String {
    val words = name.trim().split(' ', '\u00A0', '-', '.').filter { it.isNotBlank() }
    if (words.isEmpty()) return ""
    if (words.size == 1) {
        val first = words[0].first()
        return first.uppercaseChar().toString()
    }
    return words.take(3).mapNotNull { word ->
        word.firstOrNull()?.takeIf { it.isLetter() }?.uppercaseChar()
    }.joinToString("").ifEmpty { words[0].take(1).uppercase() }
}
