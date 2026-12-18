package com.example.ui.i18n

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection

/**
 * The two things resources cannot do.
 *
 * Text lives in values/strings.xml and values-ar/strings.xml, and anything counted
 * uses <plurals> so Android applies Arabic's six categories itself. What is left here
 * is formatting: forcing Western numerals, and isolating a Latin run inside an Arabic
 * sentence so it cannot reorder around a number.
 */
object NexusFormat {

    /** Delegates to NexusText, which the non-Compose layers use directly. */
    fun count(value: Long): String = NexusText.count(value)

    fun clock(millis: Long): String = NexusText.clock(millis)

    fun latin(text: String): String = NexusText.latin(text)

    fun westernDigits(text: String): String = NexusText.westernDigits(text)

    /**
     * Whether the interface is right-to-left right now.
     *
     * Read from the resolved layout direction rather than from a stored flag: the
     * language follows the system, so the direction has to follow it too.
     */
    @Composable
    @ReadOnlyComposable
    fun rememberIsRtl(): Boolean =
        LocalLayoutDirection.current == LayoutDirection.Rtl ||
            LocalConfiguration.current.locales[0]?.language == "ar"
}
