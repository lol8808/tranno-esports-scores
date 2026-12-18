package com.example.share

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.FileProvider
import com.example.R
import com.example.model.Match
import com.example.model.MatchState
import com.example.ui.theme.NexusAccent
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Renders a match as a shareable image with the Android canvas, so no extra
 * dependency is needed. Only values the snapshot actually reports are drawn:
 * an unknown start time and an unreported score stay unstated on the card too.
 */
object MatchShareCard {
    enum class Shape(val width: Int, val height: Int) {
        PORTRAIT(1080, 1920),
        SQUARE(1080, 1080)
    }

    /**
     * A finished card and whether the artwork actually painted. The caller needs the
     * second half: a card that silently came out plain is a card nobody can trust.
     */
    data class RenderedCard(val file: File, val usedArtwork: Boolean)

    /**
     * Renders off the calling thread and reports failure instead of throwing:
     * a 1080x1920 ARGB bitmap plus a full-size background decode is a real OOM
     * candidate on a small phone, and a share tap must not crash the app.
     */
    suspend fun render(
        context: Context,
        match: Match,
        shape: Shape,
        asOfLabel: String,
        gameName: String? = null
    ): Result<RenderedCard> =
        withContext(Dispatchers.Default) {
            runCatching {
                val bitmap = Bitmap.createBitmap(shape.width, shape.height, Bitmap.Config.ARGB_8888)
                try {
                    val usedArtwork = draw(context, Canvas(bitmap), shape, match, asOfLabel, gameName)
                    val directory = File(context.cacheDir, "share").apply { mkdirs() }
                    val file = File(directory, "match-${match.id.hashCode()}-${shape.name.lowercase()}.png")
                    file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
                    RenderedCard(file, usedArtwork)
                } finally {
                    bitmap.recycle()
                }
            }
        }

    fun shareIntent(
        context: Context,
        match: Match,
        file: File,
        asOfLabel: String,
        gameName: String? = null
    ): Intent {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        return Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, shareText(match, asOfLabel, gameName))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    /**
     * Plain-text fallback for apps that take text only. No invented values.
     *
     * @param gameName the game's name from its GameRecord, when the caller has one. The
     *   match carries a gameId, which is an internal key and is never shown to a user.
     */
    fun shareText(match: Match, asOfLabel: String, gameName: String? = null): String {
        val score = if (match.scoreA != null && match.scoreB != null) " ${match.scoreA}-${match.scoreB}" else ""
        val time = if (match.scheduledAtMillis != null) " • ${match.scheduledTime}" else ""
        val provenance = if (match.isFromRemote) "" else " • DEMO DATA, not a real result"
        return "${match.teamA.tag} vs ${match.teamB.tag}$score • ${match.tournamentName} • ${match.stage}$time$provenance • as of $asOfLabel"
    }

    /**
     * A brand colour can be darker than the card. Anything below the threshold
     * would draw ink that vanishes into the navy, so it falls back to the app
     * accent - the wordmark has to be readable, not faithful.
     */
    internal fun legibleAccent(brand: Int): Int {
        val r = (brand shr 16) and 0xFF
        val g = (brand shr 8) and 0xFF
        val b = brand and 0xFF
        val luminance = (0.2126 * r + 0.7152 * g + 0.0722 * b) / 255.0
        return if (luminance < 0.45) 0xFF00E5FF.toInt() else brand
    }

    private data class Line(
        val text: String,
        val sizeFraction: Float,
        val color: Int,
        val bold: Boolean,
        val gapAfter: Float = 0.45f
    )

    /**
     * Every size is a fraction of the canvas width and every position is derived
     * from the measured stack, so the card holds at both shapes and nothing can
     * run past the edge. Teams and score carry the largest type because the card
     * is usually seen as a thumbnail.
     */
    private fun draw(
        context: Context,
        canvas: Canvas,
        shape: Shape,
        match: Match,
        asOfLabel: String,
        gameName: String?
    ): Boolean {
        val width = shape.width.toFloat()
        val height = shape.height.toFloat()
        // A Compose Color is not an ARGB int: Color.value packs a colour space and
        // floats, so reading it as an int yields noise. toArgb() is the conversion.
        // No game brand colour exists in this app, and there must not be one: a game is
        // a record, and an id-to-colour map is the hardcoded team list in colour form.
        // The card takes the theme accent, which is the same on every card.
        val accentColor = legibleAccent(NexusAccent.toArgb())

        // The artwork was drawn with the middle of the portrait deliberately empty,
        // so the content sits in that band rather than centred on the whole canvas.
        val decoded = decodeBackground(context)
        // A placeholder or a single-colour file decodes fine and still leaves a flat
        // card, so "did it decode" is not the same question as "is there artwork".
        val background = decoded?.takeIf { artworkHasDetail(it) }
        if (decoded != null && background == null) decoded.recycle()
        val usedArtwork = background != null
        if (background != null) {
            val source = if (shape == Shape.PORTRAIT) {
                android.graphics.Rect(0, 0, background.width, background.height)
            } else {
                // The artwork is portrait; the square takes its centre rather than
                // stretching it, so both shapes stay the same picture.
                val side = minOf(background.width, background.height)
                val left = (background.width - side) / 2
                val topInset = (background.height - side) / 2
                android.graphics.Rect(left, topInset, left + side, topInset + side)
            }
            canvas.drawBitmap(background, source, android.graphics.RectF(0f, 0f, width, height), Paint())
            background.recycle()
        } else {
            drawFallbackPanel(canvas, width, height, accentColor)
        }

        canvas.drawRect(0f, 0f, width, width * 0.012f, Paint().apply { color = accentColor })

        val lines = mutableListOf<Line>()
        lines += Line("TRANNO", 0.026f, accentColor, bold = true, gapAfter = 0.7f)
        if (!match.isFromRemote) {
            // A shared image outlives the app that made it, so it carries its own
            // provenance: a demo match can never be exported as a real one.
            lines += Line("DEMO DATA", 0.03f, accentColor, bold = true, gapAfter = 0.7f)
        }
        if (match.tournamentName.isNotBlank()) {
            lines += Line(match.tournamentName, 0.034f, Color.rgb(148, 163, 184), bold = false, gapAfter = 0.7f)
        }
        lines += Line(match.teamA.tag, 0.12f, Color.WHITE, bold = true, gapAfter = 0.2f)
        lines += Line("vs", 0.04f, Color.rgb(100, 116, 139), bold = false, gapAfter = 0.2f)
        lines += Line(match.teamB.tag, 0.12f, Color.WHITE, bold = true, gapAfter = 0.35f)
        if (match.scoreA != null && match.scoreB != null) {
            lines += Line("${match.scoreA} - ${match.scoreB}", 0.09f, Color.WHITE, bold = true, gapAfter = 0.3f)
        }
        match.winnerTeam?.let { winner ->
            lines += Line("Winner: ${winner.tag}", 0.038f, accentColor, bold = true, gapAfter = 0.7f)
        }
        lines += Line(
            match.status.name.lowercase().replaceFirstChar { it.uppercase() },
            0.034f,
            Color.rgb(203, 213, 225),
            bold = false,
            gapAfter = 0.2f
        )
        if (match.stage.isNotBlank()) {
            lines += Line(match.stage, 0.032f, Color.rgb(148, 163, 184), bold = false, gapAfter = 0.18f)
        }
        if (match.scheduledAtMillis != null) {
            if (match.scheduledTime.isNotBlank()) {
                lines += Line(match.scheduledTime, 0.032f, Color.rgb(148, 163, 184), bold = false, gapAfter = 0.18f)
            }
        } else {
            lines += Line("Start time not reported", 0.032f, Color.rgb(148, 163, 184), bold = false)
        }
        // The round fields default to zero. A card must not state a round score
        // nobody reported, so the line is absent unless one was.
        // The model decides whether a counter was reported, and the line is named for
        // what it counts: Dota reports kills, not rounds. No reported number, no line.
        if (match.status == MatchState.LIVE) {
            match.liveRoundLine?.let { liveRound ->
                lines += Line(liveRound, 0.03f, Color.rgb(148, 163, 184), bold = false)
            }
        }

        fun boxHeight(line: Line): Float = line.sizeFraction * width * (1.0f + line.gapAfter)
        val stackHeight = lines.sumOf { boxHeight(it).toDouble() }.toFloat()
        val footerHeight = width * 0.05f
        // The artwork leaves its middle 55% clear; the block lives in that band.
        // Portrait keeps the block inside the artwork's clear band; the square is a
        // centre crop of that artwork, so its clear area is the whole canvas.
        val bandTop = if (shape == Shape.PORTRAIT) height * 0.225f else 0f
        val bandBottom = if (shape == Shape.PORTRAIT) height * 0.775f else height - footerHeight * 2f
        var top = (bandTop + ((bandBottom - bandTop - stackHeight) / 2f))
            .coerceAtLeast(bandTop)
            .coerceAtMost((bandBottom - stackHeight).coerceAtLeast(bandTop))

        val maxTextWidth = width * 0.9f
        lines.forEach { line ->
            val box = boxHeight(line)
            val paint = Paint().apply {
                color = line.color
                textSize = line.sizeFraction * width
                textAlign = Paint.Align.CENTER
                typeface = if (line.bold) Typeface.create(Typeface.DEFAULT, Typeface.BOLD) else Typeface.DEFAULT
                isAntiAlias = true
            }
            // A custom team can carry a user-typed tag of any length, so nothing is
            // drawn past the edge: shrink to fit, then ellipsize.
            var text = line.text
            if (paint.measureText(text) > maxTextWidth) {
                val scale = (maxTextWidth / paint.measureText(text)).coerceAtLeast(0.6f)
                paint.textSize = paint.textSize * scale
                if (paint.measureText(text) > maxTextWidth) {
                    text = TextUtils.ellipsize(text, TextPaint(paint), maxTextWidth, TextUtils.TruncateAt.END).toString()
                }
            }
            canvas.drawText(text, width / 2f, top + box * 0.72f, paint)
            top += box
        }

        val footer = Paint().apply {
            color = Color.rgb(148, 163, 184)
            textSize = width * 0.026f
            textAlign = Paint.Align.CENTER
            isAntiAlias = true
        }
        // A live score is stale the moment the image is shared, so the card
        // states the minute it was captured instead of implying it is current.
        val footerBaseline = (top + footerHeight).coerceAtMost(bandBottom)
        // The game's name is printed only when the caller resolved one from its record.
        // An empty footer is better than "dota2" on a shared image.
        val footerText = listOfNotNull(gameName?.takeIf { it.isNotBlank() }, "as of $asOfLabel")
            .joinToString(" • ")
        canvas.drawText(footerText, width / 2f, footerBaseline, footer)
        return usedArtwork
    }

    /**
     * A half-size decode keeps a 1080x1920 artwork near 2MB of heap. If the sampled
     * decode fails, the exact one and then the raw stream are tried, so a resource
     * the packager stored differently still paints instead of failing silently.
     */
    private fun decodeBackground(context: Context): Bitmap? {
        val id = R.drawable.share_card_background
        val sampled = BitmapFactory.Options().apply { inSampleSize = 2 }
        return runCatching { BitmapFactory.decodeResource(context.resources, id, sampled) }.getOrNull()
            ?: runCatching { BitmapFactory.decodeResource(context.resources, id) }.getOrNull()
            ?: runCatching {
                context.resources.openRawResource(id).use { stream -> BitmapFactory.decodeStream(stream) }
            }.getOrNull()
    }

    /**
     * True when the decoded artwork actually contains a picture. Sampled on a 32x32
     * grid: a file that is one flat colour is treated as no artwork at all.
     */
    private fun artworkHasDetail(bitmap: Bitmap): Boolean {
        val stepX = (bitmap.width / 32).coerceAtLeast(1)
        val stepY = (bitmap.height / 32).coerceAtLeast(1)
        val reference = bitmap.getPixel(0, 0)
        var differing = 0
        var sampled = 0
        var y = 0
        while (y < bitmap.height) {
            var x = 0
            while (x < bitmap.width) {
                sampled++
                if (bitmap.getPixel(x, y) != reference) differing++
                x += stepX
            }
            y += stepY
        }
        return sampled > 0 && differing * 100 >= sampled
    }

    /**
     * The artwork is decoration, so losing it must not lose the card. It must not pass
     * as flat navy either: the panel is drawn deliberately and the caller is told the
     * artwork did not load.
     */
    private fun drawFallbackPanel(canvas: Canvas, width: Float, height: Float, accent: Int) {
        canvas.drawRect(0f, 0f, width, height, Paint().apply { color = Color.rgb(11, 14, 20) })
        val glow = Paint().apply {
            shader = LinearGradient(
                0f, 0f, 0f, height * 0.55f,
                intArrayOf((accent and 0x00FFFFFF) or 0x2A000000, 0x00000000),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width, height * 0.55f, glow)
    }
}
