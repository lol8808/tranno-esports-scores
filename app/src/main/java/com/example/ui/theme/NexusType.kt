package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// ---------------------------------------------------------------------------
// Nexus Esports — type scale, v3
//
// Seven roles. A screen uses the roles, never a raw size, so hierarchy stays
// consistent across every surface.
//
// Role          Size/LH   Weight      Tracking   Colour
// DISPLAY       34 / 38   Black       -0.5       #F1F5F9   scores, feature headline
// SCREEN_TITLE  26 / 32   ExtraBold   -0.3       #F1F5F9   one per screen, sentence case
// SECTION       12 / 16   Black       +1.0 caps  #F1F5F9   + 2x14dp cyan bar
// CARD_TITLE    17 / 22   SemiBold     0.0       #F1F5F9
// BODY          14 / 20   Normal      +0.1       #94A3B8
// LABEL         12 / 16   Medium      +0.8 caps  #94A3B8
// NUMERIC       20 / 24   Bold         0.0       #F1F5F9   tabular figures
//
// Font scale: sp already follows the user's setting. Large roles are clamped so
// a 1.6x setting cannot push the screen title off the screen or turn a card
// title into body text. Small roles scale fully, because that is what the
// setting is for.
//
// Role          cap    at 1.6x (effective size / line height)
// DISPLAY       1.2    40.8 / 45.6
// SCREEN_TITLE  1.3    33.8 / 41.6
// SECTION       1.4    16.8 / 22.4
// CARD_TITLE    1.5    25.5 / 33.0
// BODY          1.4    19.6 / 28.0
// LABEL         1.35   16.2 / 21.6
// NUMERIC       1.3    26.0 / 31.2
// ---------------------------------------------------------------------------

enum class NexusTypeRole {
    DISPLAY,
    SCREEN_TITLE,
    SECTION,
    CARD_TITLE,
    BODY,
    LABEL,
    NUMERIC,
    NUMERIC_ROW,
    ROW_NAME,
    CREST_MONOGRAM,
    HERO_SCORE,
    HERO_NAME,
    HERO_LABEL,
    /** The bottom bar's label. 12sp is the floor for Arabic; 10.5sp is a Latin-only size. */
    NAV_LABEL,
    /** A team's short code. A Latin run inside Arabic text, so it keeps its tracking. */
    TEAM_CODE
}

object NexusType {

    /**
     * The one family. Every role reads it, so no composable can drift to a
     * monospaced face - which is what made the shipped screen read as a terminal
     * rather than a product.
     *
     * To move to Inter: add the .ttf files under res/font and change this line to
     * FontFamily(Font(R.font.inter_regular), Font(R.font.inter_medium), ...).
     * Nothing else changes, because nothing else names a family.
     *
     * Tabular figures are a feature setting on the numeric roles, not a font. A
     * score aligns because of `tnum`; a team name has no reason to be monospaced.
     */
    val family: FontFamily = FontFamily.Default

    /** Scores and the feature headline. Nothing else. */
    val display = TextStyle(
        fontFamily = family,
        fontWeight = FontWeight.Black,
        fontSize = 34.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.5).sp,
        fontFeatureSettings = "tnum",
        color = NexusTextPrimary
    )

    /** The screen's own title. One per screen, sentence case. */
    val screenTitle = TextStyle(
        fontFamily = family,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.6).sp,
        color = NexusTextPrimary
    )

    /** Section heading: caps, tight, always paired with the cyan bar. */
    val section = TextStyle(
        fontFamily = family,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 1.4.sp,
        color = NexusTextPrimary
    )

    /** A card's headline. */
    val cardTitle = TextStyle(
        fontFamily = family,
        fontWeight = FontWeight.SemiBold,
        fontSize = 17.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.sp,
        color = NexusTextPrimary
    )

    /** Supporting copy. */
    val body = TextStyle(
        fontFamily = family,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 21.sp,
        letterSpacing = 0.1.sp,
        color = NexusTextSecondary
    )

    /** Metadata: kickers, timestamps, team codes. */
    val label = TextStyle(
        fontFamily = family,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 15.sp,
        letterSpacing = 0.4.sp,
        color = NexusTextSecondary
    )

    /** Inline numbers: scores in rows, KDA, counts. */
    val numeric = TextStyle(
        fontFamily = family,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 28.sp,
        letterSpacing = 0.sp,
        fontFeatureSettings = "tnum",
        color = NexusTextPrimary
    )

    /** A number inside a row. Same optical weight as the row's subject, so the
     *  line reads "SEN FNC 2 - 1" instead of "2 - 1" with two codes attached.
     *  Bold at 20sp made the score the heaviest mark in the row and the eye
     *  landed on a number before it knew whose it was. */
    val numericRow = TextStyle(
        fontFamily = family,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.sp,
        fontFeatureSettings = "tnum",
        color = NexusTextPrimary
    )

    /** A team name inside a row: full name, one line, at the same optical weight
     *  as the score beside it so the row reads as one phrase. */
    val rowName = TextStyle(
        fontFamily = family,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.sp,
        color = NexusTextPrimary
    )

    /** The hero's scoreline: the largest number in the app, and the reason the
     *  screen exists. Tabular, so a digit arriving does not move its neighbour. */
    val heroScore = TextStyle(
        fontFamily = family,
        fontWeight = FontWeight.Bold,
        fontSize = 44.sp,
        lineHeight = 46.sp,
        letterSpacing = (-1.0).sp,
        fontFeatureSettings = "tnum",
        color = NexusTextPrimary
    )

    /** A team name on the hero: one size up from a row, bold, still one line. */
    val heroName = TextStyle(
        fontFamily = family,
        fontWeight = FontWeight.Bold,
        // 17sp: 2sp above a rail row is not a hero, so the crest gave way instead - 24dp
        // inline leaves 131dp of the column, and a twelve-character word measures 130.5dp
        // at 17sp.
        fontSize = 17.sp,
        lineHeight = 21.sp,
        letterSpacing = (-0.2).sp,
        color = NexusTextPrimary
    )

    /** The hero's kicker: LIVE, the clock, the map. Small, spaced, and the only
     *  place a label sits on the live field. */
    val heroLabel = TextStyle(
        fontFamily = family,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.9.sp,
        color = NexusLiveText
    )

    /** The 2-3 letters inside a crest when a source gives no logo. Only ever
     *  drawn on a neutral tile: never a colour per team. */
    val crestMonogram = TextStyle(
        fontFamily = family,
        fontWeight = FontWeight.Bold,
        fontSize = 11.sp,
        lineHeight = 13.sp,
        letterSpacing = 0.3.sp,
        color = NexusTextTertiary
    )

    /** The bar's label: small on purpose, but 12sp so Arabic is legible, and the
     *  cap keeps "المتابعة" inside a quarter of the bar at a large font scale. */
    val navLabel = TextStyle(
        fontFamily = family,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.4.sp,
        color = NexusTextTertiary
    )

    /** A team's short code: a Latin run in an otherwise Arabic screen. Its own role
     *  so the Arabic rules never strip its tracking. */
    val teamCode = TextStyle(
        fontFamily = family,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 15.sp,
        letterSpacing = 0.5.sp,
        color = NexusTextTertiary
    )

    const val CAP_DISPLAY = 1.2f
    const val CAP_SCREEN_TITLE = 1.3f
    const val CAP_SECTION = 1.4f
    const val CAP_CARD_TITLE = 1.5f
    const val CAP_BODY = 1.4f
    const val CAP_LABEL = 1.35f
    const val CAP_NUMERIC = 1.3f
    const val CAP_NUMERIC_ROW = 1.4f
    const val CAP_ROW_NAME = 1.4f
    const val CAP_CREST_MONOGRAM = 1.6f
    const val CAP_HERO_SCORE = 1.2f
    const val CAP_HERO_NAME = 1.3f
    const val CAP_HERO_LABEL = 1.4f
    const val CAP_NAV_LABEL = 1.25f
    const val CAP_TEAM_CODE = 1.6f

    fun baseFor(role: NexusTypeRole): TextStyle = when (role) {
        NexusTypeRole.DISPLAY -> display
        NexusTypeRole.SCREEN_TITLE -> screenTitle
        NexusTypeRole.SECTION -> section
        NexusTypeRole.CARD_TITLE -> cardTitle
        NexusTypeRole.BODY -> body
        NexusTypeRole.LABEL -> label
        NexusTypeRole.NUMERIC -> numeric
        NexusTypeRole.NUMERIC_ROW -> numericRow
        NexusTypeRole.ROW_NAME -> rowName
        NexusTypeRole.CREST_MONOGRAM -> crestMonogram
        NexusTypeRole.HERO_SCORE -> heroScore
        NexusTypeRole.HERO_NAME -> heroName
        NexusTypeRole.HERO_LABEL -> heroLabel
        NexusTypeRole.NAV_LABEL -> navLabel
        NexusTypeRole.TEAM_CODE -> teamCode
    }

    fun capFor(role: NexusTypeRole): Float = when (role) {
        NexusTypeRole.DISPLAY -> CAP_DISPLAY
        NexusTypeRole.SCREEN_TITLE -> CAP_SCREEN_TITLE
        NexusTypeRole.SECTION -> CAP_SECTION
        NexusTypeRole.CARD_TITLE -> CAP_CARD_TITLE
        NexusTypeRole.BODY -> CAP_BODY
        NexusTypeRole.LABEL -> CAP_LABEL
        NexusTypeRole.NUMERIC -> CAP_NUMERIC
        NexusTypeRole.NUMERIC_ROW -> CAP_NUMERIC_ROW
        NexusTypeRole.ROW_NAME -> CAP_ROW_NAME
        NexusTypeRole.CREST_MONOGRAM -> CAP_CREST_MONOGRAM
        NexusTypeRole.HERO_SCORE -> CAP_HERO_SCORE
        NexusTypeRole.HERO_NAME -> CAP_HERO_NAME
        NexusTypeRole.HERO_LABEL -> CAP_HERO_LABEL
        NexusTypeRole.NAV_LABEL -> CAP_NAV_LABEL
        NexusTypeRole.TEAM_CODE -> CAP_TEAM_CODE
    }

    /**
     * Arabic is a connected script: any tracking at all breaks the joins between
     * letters, so every Arabic role sets it to zero. The line heights are taller than
     * the Latin ones because Arabic carries descenders Latin does not, and at the Latin
     * heights they collide with the next line.
     *
     * The Latin-only roles - scores, numbers, a team's short code, the crest monogram -
     * are runs of Latin letters and digits inside the Arabic screen, so they keep their
     * own tracking and their own line heights.
     */
    private val LATIN_ONLY_ROLES = setOf(
        NexusTypeRole.NUMERIC,
        NexusTypeRole.NUMERIC_ROW,
        NexusTypeRole.HERO_SCORE,
        NexusTypeRole.CREST_MONOGRAM,
        NexusTypeRole.TEAM_CODE
    )

    private val ARABIC_LINE_HEIGHT = mapOf(
        NexusTypeRole.BODY to 22.sp,
        NexusTypeRole.ROW_NAME to 26.sp,
        NexusTypeRole.LABEL to 20.sp,
        NexusTypeRole.HERO_LABEL to 18.sp,
        NexusTypeRole.NAV_LABEL to 18.sp,
        NexusTypeRole.CARD_TITLE to 24.sp,
        NexusTypeRole.SCREEN_TITLE to 38.sp
    )

    /** The Arabic form of a role: no tracking, a taller line, and 13sp for LABEL. */
    fun arabic(style: TextStyle, role: NexusTypeRole): TextStyle {
        if (role in LATIN_ONLY_ROLES) return style
        val size = if (role == NexusTypeRole.LABEL) 13.sp else style.fontSize
        val line = ARABIC_LINE_HEIGHT[role] ?: (size * 1.18f)
        return style.copy(fontSize = size, lineHeight = line, letterSpacing = 0.sp)
    }
}

/**
 * Clamp a style's size and line height against the user's font scale.
 * Below the cap the style is returned untouched and sp does the scaling;
 * above it, size and line height are pinned to the cap.
 */
@Composable
fun TextStyle.nexusScaled(cap: Float): TextStyle {
    val density = LocalDensity.current
    val fontScale = density.fontScale
    if (fontScale <= cap) return this
    val factor = cap / fontScale
    val scaledSize = with(density) { (fontSize.toPx() * factor).toSp() }
    val scaledLine = with(density) { (lineHeight.toPx() * factor).toSp() }
    return copy(fontSize = scaledSize, lineHeight = scaledLine)
}

/** True when the app is drawing Arabic, so type and layout can follow the script. */
@Composable
fun isArabicScript(): Boolean {
    val locales = androidx.compose.ui.platform.LocalConfiguration.current.locales
    // Compose's LocaleList exposes isEmpty() and size, not isNotEmpty().
    return !locales.isEmpty && locales[0].language == "ar"
}

/**
 * The one entry point screens should use: apply a role, never a raw size.
 *
 * In Arabic it also applies the script's own rules - zero tracking, taller lines - so
 * a composable cannot get them wrong by forgetting them.
 */
@Composable
fun nexusTextStyle(role: NexusTypeRole): TextStyle {
    val base = NexusType.baseFor(role).nexusScaled(NexusType.capFor(role))
    if (!isArabicScript()) return base
    return NexusType.arabic(base, role)
}

/**
 * Material slots mapped onto the same roles, so any Material component that
 * reads from MaterialTheme.typography lands on the scale instead of the
 * framework defaults. These are static; use [nexusTextStyle] where clamping
 * matters.
 */
val NexusTypography = Typography(
    displayLarge = NexusType.display,
    displayMedium = NexusType.display,
    displaySmall = NexusType.display,
    headlineLarge = NexusType.screenTitle,
    headlineMedium = NexusType.screenTitle,
    headlineSmall = NexusType.cardTitle,
    titleLarge = NexusType.cardTitle,
    titleMedium = NexusType.cardTitle,
    titleSmall = NexusType.body,
    bodyLarge = NexusType.body,
    bodyMedium = NexusType.body,
    bodySmall = NexusType.label,
    labelLarge = NexusType.label,
    labelMedium = NexusType.label,
    labelSmall = NexusType.label
)
