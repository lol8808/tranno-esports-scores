package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.source.NexusSource
import com.example.data.source.NexusSources
import com.example.ui.i18n.NexusFormat
import com.example.ui.theme.NexusAccent
import com.example.ui.theme.NexusHairline
import com.example.ui.theme.NexusSpacing
import com.example.ui.theme.NexusSurface
import com.example.ui.theme.NexusSurfaceRaised
import com.example.ui.theme.NexusTextPrimary
import com.example.ui.theme.NexusTextSecondary
import com.example.ui.theme.NexusTypeRole
import com.example.ui.theme.nexusTextStyle

// ---------------------------------------------------------------------------
// Attribution and credits.
//
// One surface for every source, because the obligation is the same shape for all of
// them: the app shows data it does not own and has to say so where the data appears.
//
// Two layers:
//   1. a pinned strip on any screen that renders Riot data - the phrase, the GRID
//      mark and the non-endorsement notice, always visible, never dismissible;
//   2. one credits page for every source, reached from the strip and from the top bar,
//      carrying licences and the canonical English legal text.
//
// The strip exists instead of a per-competition source line because a Now screen with
// six competitions would otherwise carry six notices and read as a legal document.
// ---------------------------------------------------------------------------

/**
 * The pinned strip: 40dp in English, 48dp in Arabic because the notice wraps to two
 * lines. Not dismissible and with no close button, because the obligation follows the
 * data rather than the tab. The whole strip is one tap target.
 */
@Composable
fun NexusRiotAttributionStrip(
    modifier: Modifier = Modifier,
    /** Null until the credits route exists: the strip is an obligation, the tap is not. */
    onOpenCredits: (() -> Unit)? = null,
) {
    val isRtl = NexusFormat.rememberIsRtl()
    val height: Dp = if (isRtl) 48.dp else 40.dp

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(NexusSurface)
            .then(
                if (onOpenCredits != null) {
                    Modifier.clickable(role = Role.Button, onClick = onOpenCredits)
                } else {
                    Modifier
                }
            )
    ) {
        HorizontalDivider(color = NexusHairline, thickness = NexusSpacing.hairline)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
                .padding(horizontal = NexusSpacing.gutter),
            verticalAlignment = Alignment.CenterVertically
        ) {
            GridMark(height = 12.dp)
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    // A trademark phrase: an isolated LTR run so it cannot reorder
                    // inside an Arabic paragraph, and never translated.
                    text = NexusFormat.latin(stringResource(R.string.attribution_riot_phrase)),
                    style = nexusTextStyle(NexusTypeRole.LABEL).copy(
                        color = NexusTextSecondary,
                        fontSize = 12.sp
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = stringResource(R.string.attribution_riot_notice),
                    style = nexusTextStyle(NexusTypeRole.LABEL).copy(
                        color = NexusTextSecondary,
                        fontSize = 10.sp
                    ),
                    maxLines = if (isRtl) 2 else 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = stringResource(R.string.attribution_see_credits),
                tint = NexusTextSecondary,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

/**
 * The GRID wordmark.
 *
 * The supplied asset carries a solid black bar under the wordmark, so it is cropped to
 * the glyph bounds before it ships rather than tinted or masked. Never recoloured,
 * never mirrored, never rendered below 10dp where the counters in G and R close up.
 */
@Composable
fun GridMark(height: Dp, modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(id = R.drawable.grid_wordmark),
        contentDescription = "GRID",
        contentScale = ContentScale.Fit,
        modifier = modifier.height(height)
    )
}

/** Top-bar entry to the credits page: 48dp target, real action. */
@Composable
fun NexusSourceIconButton(onOpenCredits: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .size(NexusSpacing.tapTarget)
            .clickable(role = Role.Button, onClick = onOpenCredits),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Filled.Info,
            contentDescription = stringResource(R.string.attribution_see_credits),
            tint = NexusTextSecondary,
            modifier = Modifier.size(20.dp)
        )
    }
}

/** One credits page for every source. */
@Composable
fun NexusCreditsScreen(
    modifier: Modifier = Modifier,
    onOpenSource: (NexusSource) -> Unit = {},
) {
    Column(modifier.fillMaxWidth().padding(horizontal = NexusSpacing.gutter)) {
        Text(
            text = stringResource(R.string.credits_title),
            style = nexusTextStyle(NexusTypeRole.SCREEN_TITLE),
            modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
        )
        Text(
            text = stringResource(R.string.credits_body),
            style = nexusTextStyle(NexusTypeRole.BODY)
        )

        NexusSources.all.forEach { source ->
            NexusSourceRow(source = source, onOpen = { onOpenSource(source) })
        }

        NexusSectionHeading(title = stringResource(R.string.credits_licence_title))
        Text(
            text = stringResource(R.string.credits_licence_body),
            style = nexusTextStyle(NexusTypeRole.BODY),
            modifier = Modifier.padding(bottom = 12.dp)
        )

        // The Riot notice in full: canonical English first, the translation under it,
        // so the binding version is present whatever the interface language is.
        NexusSectionHeading(title = stringResource(R.string.credits_notice_heading))
        Text(
            text = stringResource(R.string.attribution_riot_notice),
            style = nexusTextStyle(NexusTypeRole.BODY).copy(color = NexusTextPrimary)
        )
        Spacer(Modifier.height(6.dp))
        Text(
            // The Arabic wording is shown whatever the interface language, because the
            // English above it is the binding one and both belong together.
            text = ARABIC_NOTICE,
            style = nexusTextStyle(NexusTypeRole.BODY)
        )
        Spacer(Modifier.height(NexusSpacing.navBarHeight))
    }
}

/**
 * The Arabic notice as a constant rather than a resource: it has to appear on the
 * credits page in every language, next to the English, not only when the phone is in
 * Arabic.
 */
private const val ARABIC_NOTICE =
    "ترانو والتطبيقات المرتبطة به غير معتمدة أو مدعومة من Riot Games أو GRID."

@Composable
private fun NexusSourceRow(source: NexusSource, onOpen: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onOpen)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(text = NexusFormat.latin(source.name), style = nexusTextStyle(NexusTypeRole.CARD_TITLE))
            Text(
                text = stringResource(source.powersRes),
                style = nexusTextStyle(NexusTypeRole.LABEL),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = source.badge,
            style = nexusTextStyle(NexusTypeRole.LABEL).copy(color = NexusAccent),
            modifier = Modifier
                .background(NexusSurfaceRaised, RoundedCornerShape(6.dp))
                .padding(horizontal = 6.dp, vertical = 3.dp)
        )
    }
    HorizontalDivider(color = NexusHairline, thickness = NexusSpacing.hairline)
}

/**
 * A per-game source line for browse pages, where the strip would be premature: it
 * names the sources behind that game without claiming the screen.
 */
@Composable
fun NexusSourceLine(sources: List<NexusSource>, modifier: Modifier = Modifier) {
    if (sources.isEmpty()) return
    val separator = stringResource(R.string.meta_separator)
    Text(
        text = stringResource(
            R.string.credits_data_label,
            sources.joinToString(separator) { NexusFormat.latin(it.name) }
        ),
        style = nexusTextStyle(NexusTypeRole.LABEL),
        modifier = modifier.padding(horizontal = NexusSpacing.gutter, vertical = 4.dp)
    )
}
