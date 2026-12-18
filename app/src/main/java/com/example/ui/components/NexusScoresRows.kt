package com.example.ui.components

import androidx.core.graphics.drawable.toBitmap
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.Image
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.i18n.nexusRowHeight
import com.example.ui.theme.NexusAccent
import com.example.ui.theme.NexusRadius
import com.example.ui.theme.NexusHairline
import com.example.ui.theme.NexusSurfaceRaised
import com.example.ui.theme.NexusTextTertiary
import com.example.ui.theme.NexusLive
import com.example.ui.theme.NexusLiveGlow
import com.example.ui.theme.NexusSpacing
import com.example.ui.theme.NexusTextPrimary
import com.example.ui.theme.NexusTextSecondary
import com.example.ui.theme.NexusTypeRole
import com.example.ui.theme.nexusTextStyle
import com.example.model.MatchState
import com.example.ui.theme.NexusOnAccent
import com.example.R
import androidx.compose.ui.res.stringResource

// ---------------------------------------------------------------------------
// The scores row and its neighbours.
//
// MatchState is the ONLY match-state vocabulary in this build. The shipped
// MatchStatus (LIVE/UPCOMING/FINISHED), the v3 TodayState (LIVE/LATER/FINISHED/
// TIME_UNKNOWN) and every reader of both are deleted in the same commit - see
// the spec's deletion list. UPCOMING, LATER and SCHEDULED were one concept, and
// TIME_UNKNOWN was declared twice verbatim.
//
// Geometry: the row's height scales with the user's font scale (capped at 1.5x),
// because a user who needs large text should not be shown clipped text to keep a
// 56dp rhythm. The state and score columns stay fixed so a changing digit cannot
// reflow anything.
// ---------------------------------------------------------------------------



/**
 * A team's mark. The logo is a URL the caller's image loader renders; the
 * monogram is what we draw when there is none, which is the common case and is
 * not an error.
 *
 * Monograms are always neutral: one surface, one hairline, one letter colour.
 * A colour per team would invent brand identities for orgs we know nothing
 * about, and would turn a list of missing logos into a rainbow.
 */
@Composable
fun NexusMatchRow(
    match: MatchRowModel,
    modifier: Modifier = Modifier,
    onOpen: (() -> Unit)? = null,
    /** True inside a NexusGroupSurface: the row insets to the card, not to the
     *  screen. */
    inSurface: Boolean = false,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(nexusRowHeight())
            .then(if (onOpen != null) Modifier.clickable(onClick = onOpen) else Modifier)
            .padding(horizontal = if (inSurface) NexusSpacing.cardGap else NexusSpacing.gutter),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.width(NexusSpacing.stateColumn)) {
            when (match.state) {
                // Liveness is carried by the thing that changes: the clock. A
                // filled pill on every row of a section already headed LIVE NOW
                // says it five times and spends the loudest colour on repetition.
                MatchState.LIVE -> {
                    if (match.liveClockAnchorSeconds != null) {
                        Text(
                            text = rememberLiveClockText(
                                freshness = match.freshness,
                                anchorSeconds = match.liveClockAnchorSeconds,
                                anchorSetAtMillis = match.liveClockAnchorMillis,
                                running = match.liveClockRunning
                            ),
                            // A clock is text: at 13sp red on this surface it misses
                            // 4.5:1, so it is light and the live state is carried by the
                            // badge on the same row.
                            style = nexusTextStyle(NexusTypeRole.LABEL).copy(color = NexusTextPrimary),
                            maxLines = 1
                        )
                    } else {
                        // Live with no clock reported (Dota): a dot and the word,
                        // never a clock we do not have.
                        NexusLiveBadge()
                    }
                }

                MatchState.TIME_UNKNOWN -> NexusValue(
                    state = ValueState.NOT_REPORTED,
                    value = null,
                    style = nexusTextStyle(NexusTypeRole.LABEL),
                    slotMinWidth = NexusSpacing.stateColumn
                )

                else -> Text(
                    text = match.kickoffLabel ?: "",
                    style = nexusTextStyle(NexusTypeRole.LABEL),
                    maxLines = 1
                )
            }
        }

        // The matchup: crest and full name, one line each, never wrapped. A
        // wrapped name would make the row height depend on the data, and a list
        // that changes height when data lands is the stutter the whole design
        // exists to avoid.
        Column(Modifier.weight(1f)) {
            NexusTeamLine(
                crest = match.crestA,
                name = displayTeamName(match.nameA ?: match.codeA, match.codeA),
                dimmed = match.winner == MatchWinner.B,
            )
            NexusTeamLine(
                crest = match.crestB,
                name = match.nameB ?: match.codeB,
                dimmed = match.winner == MatchWinner.A,
            )
        }

        // One number per side, each on its own line, aligned to its own team.
        // The vertical pairing does the work a separator used to do, so there is
        // no dash to withhold: a side we do not know is blank on its own line
        // and cannot be read as half of a scoreline.
        Column(
            modifier = Modifier.width(NexusSpacing.rowScoreColumn),
            horizontalAlignment = Alignment.End,
        ) {
            NexusSideScore(value = match.scoreA)
            NexusSideScore(value = match.scoreB)
        }
    }
}

/**
 * The one live match on a one-live day. A card because it is a subject, not a
 * list item: it carries the scoreline at display size, the maps reported so far
 * and the watch action. It disappears the moment nothing is live or a second
 * match starts - see the spec, section 2.
 */
@Composable
fun NexusFeaturedLiveCard(
    match: MatchRowModel,
    modifier: Modifier = Modifier,
    mapLabel: String? = null,
    onOpen: (() -> Unit)? = null,
    onWatch: (() -> Unit)? = null,
    logoA: (@Composable (Modifier) -> Unit)? = null,
    logoB: (@Composable (Modifier) -> Unit)? = null,
) {
    NexusPrimaryCard(onClick = onOpen, modifier = modifier) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // One pill, on the one card: a card earns the loud treatment
                // because there is exactly one of it. Rows do not.
                NexusLiveBadge()
                Spacer(Modifier.width(8.dp))
                if (match.liveClockAnchorSeconds != null) {
                    Text(
                        text = rememberLiveClockText(
                            freshness = match.freshness,
                            anchorSeconds = match.liveClockAnchorSeconds,
                            anchorSetAtMillis = match.liveClockAnchorMillis,
                            running = match.liveClockRunning
                        ),
                        style = nexusTextStyle(NexusTypeRole.LABEL)
                    )
                }
                Spacer(Modifier.weight(1f))
                if (mapLabel != null) {
                    Text(text = mapLabel, style = nexusTextStyle(NexusTypeRole.LABEL))
                }
            }

            Spacer(Modifier.height(12.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    NexusTeamLine(
                        crest = match.crestA,
                        name = displayTeamName(match.nameA ?: match.codeA, match.codeA),
                        dimmed = false,
                        logoContent = logoA
                    )
                    Spacer(Modifier.height(6.dp))
                    NexusTeamLine(
                        crest = match.crestB,
                        name = match.nameB ?: match.codeB,
                        dimmed = false,
                        logoContent = logoB
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    // The card is the one place the scoreline is a headline, so
                    // it keeps the display number and the vertical pairing.
                    Text(
                        text = match.scoreA?.toString() ?: "",
                        style = nexusTextStyle(NexusTypeRole.NUMERIC),
                        maxLines = 1
                    )
                    Text(
                        text = match.scoreB?.toString() ?: "",
                        style = nexusTextStyle(NexusTypeRole.NUMERIC),
                        maxLines = 1
                    )
                }
            }

            if (onWatch != null) {
                Spacer(Modifier.height(12.dp))
                // The card's one action. Filled, because a card is a subject and
                // this is the thing a person came to do with it.
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(40.dp)
                        .background(NexusAccent, RoundedCornerShape(NexusRadius.button))
                        .clickable(role = Role.Button, onClick = onWatch),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.action_watch),
                        style = nexusTextStyle(NexusTypeRole.LABEL).copy(
                            color = NexusOnAccent
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun NexusTeamLine(
    crest: NexusCrest?,
    name: String,
    dimmed: Boolean,
    logoContent: (@Composable (Modifier) -> Unit)? = null,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        NexusCrestMark(crest = crest, logoContent = logoContent)
        Spacer(Modifier.width(8.dp))
        Text(
            text = name,
            style = nexusTextStyle(NexusTypeRole.ROW_NAME).copy(
                color = if (dimmed) NexusTextSecondary else NexusTextPrimary
            ),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** One side's number. Fixed height so a missing value leaves a gap rather than
 *  shifting the other side up. */
@Composable
private fun NexusSideScore(value: Int?) {
    Box(
        modifier = Modifier.height(24.dp),
        contentAlignment = Alignment.CenterEnd,
    ) {
        if (value != null) {
            NexusValueFlash(value = value.toString()) {
                Text(
                    text = value.toString(),
                    style = nexusTextStyle(NexusTypeRole.NUMERIC_ROW),
                    // Two lines before it shortens: a name is the subject of the row.
                maxLines = 2,
                )
            }
        }
    }
}

/**
 * A team's mark: the source's logo when the caller supplies a loader, else the
 * monogram, else a dashed square meaning "we do not know this team".
 *
 * The logo is passed as content rather than fetched here on purpose: the row
 * must not own an image loader, and a build with no loader still renders a
 * complete, honest row.
 */
/**
 * The live badge: a solid red pill, light text, a dot inside it.
 *
 * Measured: #E53935 on #161616 is 4.28:1, which clears the 3:1 icon floor and misses
 * 4.5:1 for text. So live never appears as small red text on a dark surface - it
 * appears as a filled pill whose label is light, and the dot gives the state a shape as
 * well as a word, because red and green are the worst pair for red-green colour
 * blindness.
 */
@Composable
fun NexusLiveBadge(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .background(NexusLive, RoundedCornerShape(999.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(5.dp).background(NexusTextPrimary, CircleShape))
        Spacer(Modifier.width(5.dp))
        Text(
            text = "LIVE",
            style = nexusTextStyle(NexusTypeRole.LABEL).copy(
                color = NexusTextPrimary,
                fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold
            ),
            maxLines = 1
        )
    }
}

/**
 * A crest on a plate that suits it.
 *
 * Club marks are authored for light grounds: TSM is black on transparent and vanishes on
 * a dark card, LOUD is white on transparent and vanishes on a light plate. So there is no
 * single plate colour. The plate is chosen per image, by whichever of the two the mark
 * reads against better: dark ink gets a light plate, and light ink needs none at all
 * because the tile it sits on is already dark.
 *
 * The contrast is measured against that plate, never against white. Measuring against
 * white rejected every white-on-transparency mark - Gorgc, gpk, TORONTOTOKYO, stariy_bog
 * and Zero Tenacity are all white ink, and all of them read perfectly on the tile.
 *
 * When neither plate reaches 3:1 - a mid-grey mark, or an image that will not decode - the
 * crest is not drawn at all and the letter tile takes its place. A crest we cannot read is
 * worse than no crest. Exactly one of the two is drawn: a tile is the loading and failure
 * state, a crest is the success state, and they are never composited over each other.
 */
@Composable
private fun NexusCrestImage(
    url: String,
    monogram: String,
    size: Dp,
    modifier: Modifier,
    isFlag: Boolean = false,
) {
    val context = LocalContext.current
    val shape = RoundedCornerShape(size * 0.24f)

    // A URL that already failed in this session is not asked for again. Seven live Dota
    // teams publish a logo_url whose file answers 404 on Valve's CDN, and asking again on
    // every recomposition would turn one dead link into one request per frame.
    if (CrestFailures.hasFailed(url)) {
        Box(modifier.size(size).clip(shape)) { NexusMonogram(monogram, Modifier, size) }
        return
    }

    SubcomposeAsyncImage(
        model = ImageRequest.Builder(context)
            .data(url)
            // Steam serves these PNGs as application/octet-stream, not image/png, so
            // nothing on this path may judge the bytes by their content type. The decoder
            // is the only thing that decides, and hardware bitmaps cannot be read back
            // pixel by pixel, which is what the ink test does.
            .allowHardware(false)
            .build(),
        contentDescription = null,
        modifier = modifier
            .size(size)
            .clip(shape),
        contentScale = ContentScale.Fit,
        loading = { NexusMonogram(monogram, Modifier, size) },
        error = {
            SideEffect { CrestFailures.markFailed(url) }
            NexusMonogram(monogram, Modifier, size)
        },
        success = { state ->
            // The tile and the mark are ALTERNATIVES, never layers. These logos are
            // transparent PNGs, so a tile drawn underneath shows its letters straight
            // through the mark - which is exactly what happened in the rail, where there
            // was no plate between them. One of the two is drawn, in every state.
            if (isFlag) {
                // A flag is opaque artwork, not ink on transparency: no ink test, and it
                // is fitted whole rather than cropped to the tile's square.
                FlagArt(painter = state.painter, shape = shape, size = size)
            } else {
                val analysis = rememberCrestAnalysis(state.result)
                if (analysis != null && crestPasses(analysis)) {
                    CrestArt(analysis = analysis, painter = state.painter, shape = shape, size = size)
                } else {
                    NexusMonogram(monogram, Modifier, size)
                }
            }
        }
    )
}

/**
 * A national flag, whole, on the tile ground.
 *
 * Fitted, never cropped: a flag cut to a square loses its hoist and stops being the flag.
 * It sits on the same #232323 ground as a crest plate so the mark column reads as one
 * thing down the row.
 */
@Composable
private fun FlagArt(painter: Painter, shape: RoundedCornerShape, size: Dp) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(NexusSurfaceRaised, shape),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painter,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .padding(size * 0.05f)
        )
    }
}

/** The crest itself, once it has passed the test: a mark on a plate, or a banner filling
 *  the tile. */
@Composable
private fun CrestArt(
    analysis: CrestAnalysis,
    painter: Painter,
    shape: RoundedCornerShape,
    size: Dp,
) {
    if (analysis.banner) {
        // A banner or a photograph is not a mark. It fills the tile edge to edge and is
        // clipped to the rounded rect: no plate, no fit-and-centre padding, because
        // padding a sponsor banner inside a tile frames it as if it were artwork. It is
        // opaque, so it is its own ground.
        Image(
            painter = painter,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
    } else {
        // Every mark sits on a plate, in every crest site: the row, the hero and the
        // rail card. The rail has no plate of its own, so a mark drawn straight on it had
        // nothing behind it once the tile stopped being drawn underneath.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(crestPlate(analysis.luminance), shape),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painter,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(size * 0.06f)
            )
        }
    }
}

/** Runs once per loaded result, synchronously, so there is no state to arrive late. */
@Composable
private fun rememberCrestAnalysis(result: coil.request.SuccessResult): CrestAnalysis? =
    androidx.compose.runtime.remember(result) { analyseCrest(result.drawable) }

/**
 * The one decision: is this crest legible at tile size?
 *
 * Three gates, each measured on the real set rather than picked by taste:
 *  - ink aspect at most [MAX_INK_ASPECT]. 7Hope's mark is 2.16:1 and reads at 48dp, so
 *    the old 2:1 limit wrongly tiled it; HULIGANI's is 3.83:1, a wordmark that cannot be
 *    read as a mark, and it stays a tile.
 *  - ink height at least [MIN_INK_HEIGHT] of the image as drawn. A mark squeezed into a
 *    tenth of the tile is not a crest either.
 *  - contrast at least 3:1 against the plate it would actually sit on - the light plate
 *    for dark ink, the tile itself for light ink. Measuring against white rejected every
 *    white mark on transparency, which is five of the teams in one live snapshot.
 */
private fun crestPasses(analysis: CrestAnalysis): Boolean =
    analysis.aspect <= MAX_INK_ASPECT &&
        analysis.inkHeight >= MIN_INK_HEIGHT &&
        plateContrast(analysis.luminance) >= MIN_CREST_CONTRAST

/**
 * The plate a mark of this luminance needs: the tile ground for a light mark, the light
 * plate for a dark one. There is always a plate, because a crest is drawn as a mark on a
 * ground and never as a floating shape over whatever happens to be behind it.
 */
private fun crestPlate(luminance: Float): Color =
    if (plateContrastOnDark(luminance) >= plateContrastOnLight(luminance)) NexusSurfaceRaised
    else Color(0xFFF2F2F2)

/** The better of the two plates: what the mark will actually be read against. */
private fun plateContrast(luminance: Float): Double =
    maxOf(plateContrastOnLight(luminance), plateContrastOnDark(luminance))

/** Contrast of a mark of this luminance against the light plate (#F2F2F2). */
private fun plateContrastOnLight(luminance: Float): Double =
    (LIGHT_PLATE_LUMINANCE + 0.05) / (luminance + 0.05)

/** Contrast of a mark of this luminance against the tile it sits on (#232323). */
private fun plateContrastOnDark(luminance: Float): Double =
    (luminance + 0.05) / (TILE_LUMINANCE + 0.05)

/**
 * What the crest renderer needs to know about an image before drawing it, all of it
 * measured from the ink rather than the canvas.
 *
 * HULIGANI's file is a 250x150 PNG whose opaque pixels occupy a 222x58 band: the canvas is
 * 1.67:1 and the mark inside it is 3.83:1. Measuring the canvas declared that file fine
 * and drew the sliver.
 */
private data class CrestAnalysis(
    /** Mean luminance of the ink. */
    val luminance: Float,
    /** The ink's bounding box, width over height. */
    val aspect: Float,
    /** The ink's height as a share of the image as drawn. */
    val inkHeight: Float,
    /** True when the ink covers the canvas: a banner or a photograph, not a mark. */
    val banner: Boolean,
)

/** The ink's luminance, aspect, height and coverage, or null when it will not decode. */
private fun analyseCrest(drawable: android.graphics.drawable.Drawable): CrestAnalysis? =
    runCatching {
        val bitmap = (drawable as? android.graphics.drawable.BitmapDrawable)?.bitmap
            ?: drawable.toBitmap()
        var sum = 0.0
        var count = 0
        var sampled = 0
        var minX = bitmap.width
        var minY = bitmap.height
        var maxX = -1
        var maxY = -1
        val step = (minOf(bitmap.width, bitmap.height) / 128).coerceAtLeast(1)
        var x = 0
        while (x < bitmap.width) {
            var y = 0
            while (y < bitmap.height) {
                val pixel = bitmap.getPixel(x, y)
                sampled++
                val alpha = (pixel ushr 24) and 0xFF
                if (alpha > 32) {
                    val r = ((pixel shr 16) and 0xFF) / 255.0
                    val g = ((pixel shr 8) and 0xFF) / 255.0
                    val b = (pixel and 0xFF) / 255.0
                    sum += 0.2126 * r + 0.7152 * g + 0.0722 * b
                    count++
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
                y += step
            }
            x += step
        }
        if (count == 0 || maxX < minX || maxY < minY || sampled == 0) return@runCatching null
        val inkWidth = (maxX - minX + 1).toFloat()
        val inkHeight = (maxY - minY + 1).toFloat()
        CrestAnalysis(
            luminance = (sum / count).toFloat(),
            aspect = inkWidth / inkHeight,
            inkHeight = inkHeight / bitmap.height,
            banner = count.toFloat() / sampled > BANNER_INK_FILL
        )
    }.getOrNull()

/** Above this share of opaque pixels the image is a banner or a photograph. */
private const val BANNER_INK_FILL = 0.95f

/** A mark wider than this cannot be read as a mark at tile size. */
private const val MAX_INK_ASPECT = 2.6f

/** Below this share of the drawn height the mark is a stripe, not a crest. */
private const val MIN_INK_HEIGHT = 0.40f

/** The contrast floor for a crest, as for any other non-text mark. */
private const val MIN_CREST_CONTRAST = 3.0

/** Relative luminance of the light plate (#F2F2F2). */
private const val LIGHT_PLATE_LUMINANCE = 0.90f

/** Relative luminance of the tile the crest sits on (#232323). */
private const val TILE_LUMINANCE = 0.02f

@Composable
fun NexusCrestMark(
    crest: NexusCrest?,
    modifier: Modifier = Modifier,
    size: Dp = NexusSpacing.crest,
    logoContent: (@Composable (Modifier) -> Unit)? = null,
) {
    val shape = RoundedCornerShape(4.dp)
    when {
        crest == null -> Box(
            modifier
                .size(size)
                .nexusDashedBorder(color = NexusHairline, radius = 4.dp, width = 1.dp, dash = 3f)
        )

        logoContent != null -> logoContent(modifier.size(size))

        // A real crest whenever the source published one, on a plate chosen from the
        // image's own luminance - and only while it stays legible. A crest that cannot
        // be made legible becomes the letter tile: never a smudge.
        crest.logoUrl != null -> NexusCrestImage(
            url = crest.logoUrl,
            monogram = crest.monogram,
            size = size,
            modifier = modifier,
            isFlag = crest.isFlag
        )

        else -> NexusMonogram(crest.monogram, modifier, size)
    }
}

/** The longest label a tile draws; the provider's own tag is the source for it. */
private const val MAX_TILE_LABEL_LENGTH = 8

@Composable
fun NexusMonogram(text: String, modifier: Modifier = Modifier, size: Dp = NexusSpacing.crest) {
    // The fallback is the design, not a gap: a flat #232323 tile, the same box and the
    // same 24% radius as a crest so the column never moves, and no ring, border or icon.
    // It is deliberately quieter than a crest so it reads as "no artwork yet" rather
    // than "artwork failed".
    val shape = RoundedCornerShape(size * 0.24f)
    val label = text.trim().uppercase().take(MAX_TILE_LABEL_LENGTH)
    val base = if (size >= 44.dp) 16f else 11f
    val labelSize = base * when {
        label.length <= 3 -> 1f
        label.length == 4 -> 0.84f
        label.length == 5 -> 0.74f
        label.length == 6 -> 0.66f
        else -> 0.60f
    }
    Box(
        modifier = modifier
            .size(size)
            .background(NexusSurfaceRaised, shape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            // A tile, the label, and nothing else: no ring, no inner circle, no second
            // shape. The label is the provider's own tag when there is one, so it can be
            // a short word; the size above is what keeps it inside the tile.
            text = label,
            // One size per tile size and per word length: 11sp fits three characters in a
            // 32dp tile, 16sp in a 48dp tile, and a longer tag - the provider's own, like
            // "Kalm" or "TORONTO" - steps down until it fits rather than being cut short.
            style = nexusTextStyle(NexusTypeRole.CREST_MONOGRAM).copy(
                color = NexusTextSecondary,
                fontSize = labelSize.sp,
                lineHeight = (labelSize * 1.2f).sp
            ),
            maxLines = 1,
            softWrap = false,
        )
    }
}

/**
 * A competition's heading, and the only place competition identity lives: a
 * crest where the source gives one, the name, the game it belongs to, and the
 * count. The row's old 76dp meta slot is gone, which is why a competition name
 * can no longer truncate to "PREMIER ..." - it has a whole line here.
 *
 * No filled band and no cyan bar: a band every six rows cut the page into blocks
 * and competed with the rows for the same attention.
 */
@Composable
fun NexusGroupHeader(
    title: String,
    count: Int,
    modifier: Modifier = Modifier,
    crest: NexusCrest? = null,
    subtitle: String? = null,
    onOpen: (() -> Unit)? = null,
    logoContent: (@Composable (Modifier) -> Unit)? = null,
    /** True when the header sits inside a NexusGroupSurface, where the surface
     *  supplies the horizontal inset and the space above. */
    inSurface: Boolean = false,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onOpen != null) Modifier.clickable(onClick = onOpen) else Modifier)
            .padding(
                start = if (inSurface) NexusSpacing.cardGap else NexusSpacing.gutter,
                end = if (inSurface) NexusSpacing.cardGap else NexusSpacing.gutter,
                top = if (inSurface) NexusSpacing.cardGap else NexusSpacing.groupGap,
                bottom = if (inSurface) 8.dp else 4.dp
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (crest != null) {
            NexusCrestMark(crest = crest, logoContent = logoContent)
            Spacer(Modifier.width(8.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(
                text = title.uppercase(),
                style = nexusTextStyle(NexusTypeRole.LABEL).copy(color = NexusTextSecondary),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = nexusTextStyle(NexusTypeRole.LABEL).copy(color = NexusTextTertiary),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Text(
            text = count.toString(),
            style = nexusTextStyle(NexusTypeRole.LABEL).copy(color = NexusTextTertiary)
        )
    }
}

@Composable
fun NexusDayPicker(
    label: String,
    modifier: Modifier = Modifier,
    onPrevious: (() -> Unit)? = null,
    onNext: (() -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .padding(horizontal = NexusSpacing.gutter),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (onPrevious != null) {
            Box(
                modifier = Modifier
                    .size(NexusSpacing.tapTarget)
                    .clickable(role = Role.Button, onClick = onPrevious),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.KeyboardArrowLeft,
                    contentDescription = "Previous day",
                    tint = NexusTextSecondary,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
        Text(
            text = label,
            style = nexusTextStyle(NexusTypeRole.SCREEN_TITLE),
            modifier = Modifier.weight(1f)
        )
        if (onNext != null) {
            Box(
                modifier = Modifier
                    .size(NexusSpacing.tapTarget)
                    .clickable(role = Role.Button, onClick = onNext),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.KeyboardArrowRight,
                    contentDescription = "Next day",
                    tint = NexusTextSecondary,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}

/** Score header for the match page: the only full-size DISPLAY in the app. */
@Composable
fun NexusScoreHeader(
    codeA: String,
    codeB: String,
    scoreA: Int?,
    scoreB: Int?,
    stateLabel: String,
    competitionLabel: String,
    modifier: Modifier = Modifier,
    isLive: Boolean = false,
) {
    Column(modifier = modifier.fillMaxWidth().padding(horizontal = NexusSpacing.gutter, vertical = 12.dp)) {
        Text(text = competitionLabel.uppercase(), style = nexusTextStyle(NexusTypeRole.LABEL))
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(text = codeA, style = nexusTextStyle(NexusTypeRole.CARD_TITLE), modifier = Modifier.weight(1f))
            if (scoreA != null && scoreB != null) {
                NexusValueFlash(value = "$scoreA-$scoreB") {
                    Text(text = "$scoreA - $scoreB", style = nexusTextStyle(NexusTypeRole.DISPLAY))
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(text = codeB, style = nexusTextStyle(NexusTypeRole.CARD_TITLE))
        Spacer(Modifier.height(8.dp))
        Text(
            text = stateLabel,
            style = nexusTextStyle(NexusTypeRole.BODY).copy(
                color = if (isLive) NexusLive else NexusTextSecondary
            )
        )
    }
}
