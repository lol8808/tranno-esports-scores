package com.example.ui.i18n

import java.util.Locale

/**
 * The number and direction formatting the app needs, with no Compose dependency.
 *
 * Split from NexusFormat because the data, analysis and widget layers format ages,
 * scores and clocks too, and a RemoteViews helper has no composition to read a layout
 * direction from. NexusFormat keeps the composition-aware half and delegates here, so
 * there is still exactly one implementation of each rule.
 */
object NexusText {

    /**
     * Every count, score and clock digit in the app goes through here.
     *
     * Locale.US on purpose: the default Arabic locale formats with Arabic-Indic digits,
     * which would break both the stated rule and the fixed-width tabular score column.
     */
    fun count(value: Long): String = String.format(Locale.US, "%d", value)

    /** A clock time, 24-hour in both languages so the row geometry does not move. */
    fun clock(millis: Long): String =
        java.text.SimpleDateFormat("HH:mm", Locale.US).format(java.util.Date(millis))

    /**
     * Wraps a Latin proper noun (a team, player, competition or source name) in
     * FSI/PDI so it reads correctly inside an Arabic sentence.
     */
    fun latin(text: String): String = "\u2068$text\u2069"

    /**
     * Arabic-Indic and Eastern Arabic-Indic digits, back to ASCII.
     *
     * A date formatted by SimpleDateFormat in an Arabic locale comes out in Arabic-Indic
     * digits whatever the format locale, and the rule is Western numerals everywhere.
     */
    fun westernDigits(text: String): String = buildString(text.length) {
        text.forEach { character ->
            append(
                when (character) {
                    in '\u0660'..'\u0669' -> '0' + (character - '\u0660')
                    in '\u06F0'..'\u06F9' -> '0' + (character - '\u06F0')
                    else -> character
                }
            )
        }
    }
}
