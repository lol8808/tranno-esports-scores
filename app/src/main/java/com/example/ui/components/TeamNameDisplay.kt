package com.example.ui.components

/**
 * The name a row prints, in the order the design asks for.
 *
 * A truncated name identifies nothing: "TORONTOTOKYO T…" is worse than "TYLOO", and the
 * tag is the team's own short form rather than an invention. So the order is the full
 * name when it fits, the tag when it does not, and only then the name with an ellipsis -
 * which is what a team with no tag at all gets.
 *
 * The name may take two lines before it is shortened, so the bar is roughly two lines'
 * worth of characters. A two-letter tag is never the answer: "NM" identifies nothing, so
 * a team whose tag is shorter than three characters keeps its name and lets the row
 * ellipsize it.
 *
 * "Fits" is decided by character count against the row's name column, because the row
 * must not measure text at layout time: a measurement-driven name would make the row's
 * content depend on the font, and the row has to look the same for every team.
 */
fun displayTeamName(
    name: String,
    tag: String,
    maxChars: Int = 24,
    maxWordChars: Int = 0
): String {
    val full = name.trim()
    val short = tag.trim()
    if (full.isEmpty()) return short
    // A name that fits the character budget can still break a word in half: "TORONTOTOKYO
    // Team" is seventeen characters, and on two lines it renders as "TORONTOTOK / YO
    // Team". A caller that allows more than one line sets maxWordChars, and a name whose
    // longest word exceeds it takes the tag instead. A broken word is never the answer,
    // so here a short tag is still better than half a word.
    val longestWord = full.split(' ', '\u00A0').maxOfOrNull { it.length } ?: 0
    val fitsChars = full.length <= maxChars
    val fitsWords = maxWordChars <= 0 || longestWord <= maxWordChars
    if (fitsChars && fitsWords) return full
    // A word that would be cut in half is worse than a short tag, so that case takes the
    // tag however short it is. A name that is merely long keeps the old bar: a two-letter
    // tag identifies nothing, so such a team keeps its name and lets a single-line row
    // ellipsize it.
    val wouldBreakAWord = !fitsWords
    if (short.isNotEmpty() && !short.equals(full, ignoreCase = true) &&
        (wouldBreakAWord || short.length >= 3)
    ) {
        return short
    }
    return full
}
