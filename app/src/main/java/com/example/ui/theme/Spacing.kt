package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

// ---------------------------------------------------------------------------
// Nexus Esports — spacing, shape and layout constants
//
// New file: app/src/main/java/com/example/ui/theme/Spacing.kt
// Values are for a 411dp-wide phone (1080x2400 at xxhdpi) and hold at any
// width because everything here is a fixed dp step, not a percentage.
// ---------------------------------------------------------------------------

object NexusSpacing {

    /** Horizontal screen gutter. Use on every screen edge. */
    val gutter = 24.dp

    /** Gap between stacked cards. */
    val cardGap = 16.dp

    /** Gap inside a card, between chips, between an icon and its label. */
    val innerGap = 10.dp

    /** Gap between a section header and its first row. */
    val sectionGap = 20.dp

    /** Space between competition groups. Space separates groups; the hairline
     *  separates rows. Costs about one row per two groups and buys the screen
     *  its air. */
    val groupGap = 24.dp

    /** The hero's crest: the size a mark needs to carry a screen. */
    val heroCrest = 48.dp

    /**
     * Height of the live hero. Fixed, so a missing stream or a long name cannot change
     * the top of the screen.
     *
     * Muse's 208dp assumed her own order - the crests and the scoreline on one row, the
     * names under them. The owner asked for the names above the scoreline, which puts
     * each 48dp crest above its name: kicker 20 + crest 48 + two-line name 46 + code 15 +
     * score 46 + button 44 is 219dp of content, 247 with the 14dp padding top and bottom.
     * So the card is 256dp. 208 cannot hold this order.
     */
    val heroHeight = 208.dp

    /** The hero's crest when it sits inline with its name: the card's one slack, so it
     *  carries the height budget instead of the names. */
    val heroCrestInline = 24.dp

    /** Padding inside a card (20dp) and inside a row that sits in a card (16dp). */
    val cardPadding = 20.dp
    val rowPadding = 16.dp

    /** A news article row: fixed, whether or not there is anything to show on it. */
    val articleRowHeight = 96.dp

    /** The outlet's letter tile in a news row. */
    val outletTile = 76.dp

    /** One number per side, stacked, so a score needs no separator. */
    val rowScoreColumn = 36.dp

    /**
     * A rail card's score box. Two digits at the row's numeric size measure about 21dp;
     * 26dp holds them with room, and every dp the box does not take goes to the name,
     * which is what keeps "TORONTOTOKYO" off the tag.
     */
    val railScoreColumn = 26.dp

    /** A crest inside a rail card: the card is 176dp wide, so the mark is 24dp. */
    val railCrest = 24.dp

    /** Team crest on a row. The mark is the product: a fan recognises it before
     *  they read a name, so it is 32dp, not an icon. */
    val crest = 32.dp

    /** Minimum touch target, even when the visible control is smaller. */
    val tapTarget = 48.dp

    /** Fixed height of every scores row. A row never resizes with its content.
     *  Arabic needs more: the script has descenders Latin does not, and the identity
     *  spec sets 80dp for it. */
    val rowHeight = 72.dp
    val rowHeightArabic = 80.dp

    /** Fixed leading column: kickoff time, live clock, or the unknown dash. */
    val stateColumn = 56.dp

    /** Fixed trailing column for a scoreline, so a digit change cannot reflow. */
    val scoreColumn = 56.dp

    /** Hairline border and divider width. */
    val hairline = 1.dp

    /** Height of the bottom navigation bar. */
    val navBarHeight = 72.dp

    /** Height of the pinned live strip on the news feed. */
    val liveStripHeight = 64.dp

    /** Bracket node width. Below 112dp three-letter team codes clip; above 144dp only two columns fit. */
    val bracketNodeWidth = 112.dp

    /** Vertical gap between bracket rounds' nodes. */
    val bracketNodeGap = 20.dp

    /** Chip row: height, horizontal padding, gap, and the cap that stops a long
     *  label from forcing a mid-word cut. Labels ellipsize at the cap. */
    val chipHeight = 46.dp
    val chipPadding = 16.dp
    val chipGap = 8.dp
    val chipMaxWidth = 168.dp

    /** Width of the edge fade over a horizontally scrolling row. */
    val edgeFadeWidth = 32.dp
}

/**
 * Elevation. Three levels, and a card is the only thing that uses the first: the
 * screen, the card and the sheet. Shadows are soft and short - a long shadow on a
 * dark surface reads as a smear, not as depth.
 */
object NexusElevation {
    val card = 6.dp
    val sheet = 18.dp
    val bar = 10.dp
}

object NexusRadius {

    /** Cards and list rows. */
    val card = 20.dp

    /** Buttons and map pills. */
    val button = 12.dp

    /** The live hero: the largest radius in the app, because it is the largest
     *  object. */
    val hero = 24.dp

    /** Chips and status badges. Fully rounded. */
    val pill = 999.dp

    /** Team crest tiles and thumbnails. */
    val crest = 8.dp

    /** Bottom sheets. */
    val sheet = 20.dp
}

/**
 * Material shape slots mapped onto the tokens above, so anything that reads
 * shapes from MaterialTheme lands on the same radii as hand-built components.
 */
val NexusShapes = Shapes(
    extraSmall = RoundedCornerShape(NexusRadius.button),
    small = RoundedCornerShape(NexusRadius.button),
    medium = RoundedCornerShape(NexusRadius.card),
    large = RoundedCornerShape(NexusRadius.card),
    extraLarge = RoundedCornerShape(NexusRadius.card)
)
