package com.example.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

// ---------------------------------------------------------------------------
// The four bar icons, drawn here rather than imported.
//
// Why not Material's set: it reads as the default set because it is the default
// set, and that is exactly what makes a screen look unfinished. It is also the
// expensive one - material-icons-extended is a large dependency, and every icon
// we import from it is bytes in an APK that should be getting smaller.
//
// Four vectors on a 24 grid, drawn as strokes, are a few hundred bytes total and
// they are ours. That is the whole point: the shape is the product's, not
// Google's.
//
// The grid is 24x24 with a 2dp optical inset, so the glyph reads at 20dp without
// touching the edge of its box. Every path is stroke-only; the selected state
// thickens the stroke instead of filling the glyph, for the reason in
// nexus-bar-icons.md: at 20dp a filled glyph loses its interior and becomes a
// blob, and filling only two of four glyphs would make the set inconsistent.
// ---------------------------------------------------------------------------

object NexusIcons {

    const val STROKE_IDLE = 1.6f
    const val STROKE_SELECTED = 2.2f

    /** Now: a pulse line. Live is a thing that moves; a bolt is a thing that
     *  shocks, and it is the first glyph everyone reaches for. */
    private const val NOW = "M3 12h5l2.5-5.5L14 17.5l2-5.5h5"

    /** Games: four tiles. A library of games, not a controller - a gamepad glyph
     *  is the console cliché and it says "play", which this tab does not do. */
    private const val GAMES =
        "M4 6.5A2.5 2.5 0 0 1 6.5 4h2A2.5 2.5 0 0 1 11 6.5v2A2.5 2.5 0 0 1 8.5 11h-2A2.5 2.5 0 0 1 4 8.5z" +
            "M13 6.5A2.5 2.5 0 0 1 15.5 4h2A2.5 2.5 0 0 1 20 6.5v2A2.5 2.5 0 0 1 17.5 11h-2A2.5 2.5 0 0 1 13 8.5z" +
            "M4 15.5A2.5 2.5 0 0 1 6.5 13h2A2.5 2.5 0 0 1 11 15.5v2A2.5 2.5 0 0 1 8.5 20h-2A2.5 2.5 0 0 1 4 17.5z" +
            "M13 15.5a2.5 2.5 0 0 1 2.5-2.5h2a2.5 2.5 0 0 1 2.5 2.5v2a2.5 2.5 0 0 1-2.5 2.5h-2a2.5 2.5 0 0 1-2.5-2.5z"

    /** News: headline rules, staggered. A page glyph says "document"; rules say
     *  "things to read", which is what a feed is. */
    private const val NEWS = "M4 6h16 M4 10.5h16 M4 15h10 M4 19.5h7"

    /** Following: a star, drawn rather than borrowed - flatter points and rounded
     *  joins, so it sits with the other three instead of beside them. */
    private const val FOLLOWING =
        "M12 3.6l2.55 5.25 5.75.85-4.15 4.1 1 5.75L12 16.8l-5.15 2.75 1-5.75L3.7 9.7l5.75-.85z"

    /** A source that did not answer: a cloud with a slash through it. Drawn here
     *  because the extended Material set was the only user of this glyph, and the
     *  dependency was removed. */
    private const val CLOUD_OFF =
        "M7 17h10a3.5 3.5 0 0 0 .3-7 5 5 0 0 0-9.6-1.2A3.9 3.9 0 0 0 7 17z M4 4l16 16"

    val cloudOff: ImageVector = build("nexus_cloud_off", CLOUD_OFF, STROKE_IDLE)

    val now: ImageVector = build("nexus_now", NOW, STROKE_IDLE)
    val games: ImageVector = build("nexus_games", GAMES, STROKE_IDLE)
    val news: ImageVector = build("nexus_news", NEWS, STROKE_IDLE)
    val following: ImageVector = build("nexus_following", FOLLOWING, STROKE_IDLE)

    val nowSelected: ImageVector = build("nexus_now_selected", NOW, STROKE_SELECTED)
    val gamesSelected: ImageVector = build("nexus_games_selected", GAMES, STROKE_SELECTED)
    val newsSelected: ImageVector = build("nexus_news_selected", NEWS, STROKE_SELECTED)
    val followingSelected: ImageVector = build("nexus_following_selected", FOLLOWING, STROKE_SELECTED)

    private fun build(name: String, data: String, stroke: Float): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(
            pathData = PathParser().parsePathString(data).toNodes(),
            // Icon(tint = ...) tints this through a colour filter, so the stroke
            // colour here is only a placeholder.
            stroke = SolidColor(Color.Black),
            strokeLineWidth = stroke,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            fill = null
        ).build()
}
