package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.analysis.GameCoverage
import com.example.analysis.joinCapabilityPhrases
import com.example.analysis.NexusCadenceBand
import com.example.analysis.NexusCapability
import com.example.analysis.NexusCoverage
import com.example.ui.i18n.NexusFormat
import com.example.ui.theme.NexusAccent
import com.example.ui.theme.NexusHairline
import com.example.ui.theme.NexusSpacing
import com.example.ui.theme.NexusSurfaceRaised
import com.example.ui.theme.NexusTextPrimary
import com.example.ui.theme.NexusTextSecondary
import com.example.ui.theme.NexusTypeRole
import com.example.ui.theme.nexusTextStyle

// ---------------------------------------------------------------------------
// Coverage on screen.
//
// Every phrase comes from a resource and every sentence is built here, so the promise
// table, the browse rows and the follow warning cannot drift apart or be typed twice.
//
// Capabilities are never rendered as an ordered strip of ten: in Arabic the order would
// reverse and a reversed set reads as a different set. They are a sentence, which
// mirrors cleanly.
// ---------------------------------------------------------------------------

/**
 * The header for a page reached from somewhere else: a back control and a title.
 *
 * 48dp target, and the arrow is mirrored in Arabic by AutoMirrored rather than by hand.
 */
@Composable
fun NexusPageHeader(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = NexusSpacing.gutter, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .size(NexusSpacing.tapTarget)
                .clickable(role = Role.Button, onClick = onBack),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.Center
        ) {
            androidx.compose.material3.Icon(
                imageVector = androidx.compose.material.icons.Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                contentDescription = stringResource(R.string.action_back),
                tint = NexusTextSecondary,
                modifier = Modifier.size(20.dp)
            )
        }
        Text(
            text = title,
            style = nexusTextStyle(NexusTypeRole.LABEL).copy(color = NexusTextSecondary),
            modifier = Modifier.weight(1f)
        )
    }
}

private fun phraseRes(capability: NexusCapability): Int = when (capability) {
    NexusCapability.FIXTURES -> R.string.cap_fixtures
    NexusCapability.RESULTS -> R.string.cap_results
    NexusCapability.LIVE_SCORE -> R.string.cap_live_score
    NexusCapability.LIVE_CLOCK -> R.string.cap_live_clock
    NexusCapability.SERIES_MAPS -> R.string.cap_series_maps
    NexusCapability.DRAFTS -> R.string.cap_drafts
    NexusCapability.STANDINGS -> R.string.cap_standings
    NexusCapability.BRACKETS -> R.string.cap_brackets
    NexusCapability.ROSTERS -> R.string.cap_rosters
    NexusCapability.STATS -> R.string.cap_stats
}

/**
 * The capabilities worth naming in one line, in reading order.
 *
 * The rest are detail: a promise is a sentence about the game, not a spec sheet. It is
 * deliberately not "all ten, comma separated".
 */
private val promiseOrder = listOf(
    NexusCapability.FIXTURES,
    NexusCapability.RESULTS,
    NexusCapability.LIVE_SCORE,
    NexusCapability.DRAFTS
)

/** "Fixtures, results and live scores", or the Arabic equivalent joined with its comma. */
@Composable
fun coveragePromise(coverage: GameCoverage): String {
    val phrases = promiseOrder
        .filter { coverage.capabilities.contains(it) }
        .map { stringResource(phraseRes(it)) }
    if (phrases.isEmpty()) return stringResource(R.string.coverage_none)

    val joined = joinCapabilityPhrases(
        phrases = phrases,
        separator = stringResource(R.string.coverage_list_separator),
        conjunction = stringResource(R.string.coverage_conjunction)
    )
    // A sentence starts with a capital in English; Arabic has no case.
    return if (NexusFormat.rememberIsRtl()) joined else joined.replaceFirstChar { it.uppercase() }
}

@Composable
private fun cadenceLabel(coverage: GameCoverage): String? =
    if (coverage.cadence == NexusCadenceBand.PER_HOUR) {
        stringResource(R.string.coverage_hourly)
    } else {
        null
    }

/**
 * The line the user reads where they choose a game: what they get, how fresh it is, and
 * from which source. Never a rating, never a percentage.
 */
@Composable
fun NexusCoverageLine(coverage: GameCoverage, modifier: Modifier = Modifier) {
    val separator = stringResource(R.string.meta_separator)
    val parts = buildList {
        add(coveragePromise(coverage))
        cadenceLabel(coverage)?.let { add(it) }
        add(NexusFormat.latin(coverage.primary.name))
    }
    Text(
        text = parts.joinToString(separator),
        style = nexusTextStyle(NexusTypeRole.LABEL),
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )
}

/**
 * A game in Browse. The promise sits under the name, so the list is honest before the
 * user taps: a game that cannot show live scores says so here rather than showing an
 * empty live column later.
 */
@Composable
fun NexusGameCoverageRow(
    coverage: GameCoverage,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick)
                else Modifier
            )
            .padding(vertical = 12.dp)
    ) {
        Text(
            text = NexusFormat.latin(coverage.game.name),
            style = nexusTextStyle(NexusTypeRole.CARD_TITLE).copy(
                color = if (coverage.canShowLive) NexusTextPrimary else NexusTextSecondary
            )
        )
        Spacer(Modifier.height(2.dp))
        NexusCoverageLine(coverage)
        // The one line that separates an app that looks broken from one telling the
        // truth: a game with no live feed says why instead of leaving a column empty.
        if (!coverage.canShowLive) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(
                    R.string.coverage_no_live_for_game,
                    NexusFormat.latin(coverage.game.name),
                    NexusFormat.latin(coverage.primary.name)
                ),
                style = nexusTextStyle(NexusTypeRole.LABEL)
            )
        }
    }
    HorizontalDivider(color = NexusHairline, thickness = NexusSpacing.hairline)
}

/**
 * Shown once in a follow sheet, before the confirm, and only when the game cannot show
 * live scores. A user who follows a team in such a game and never sees a live score will
 * otherwise conclude the app is broken, and they would be right to.
 */
@Composable
fun NexusFollowCoverageNote(coverage: GameCoverage, modifier: Modifier = Modifier) {
    if (coverage.canShowLive) return
    Text(
        text = stringResource(
            R.string.coverage_follow_note,
            NexusFormat.latin(coverage.game.name)
        ),
        style = nexusTextStyle(NexusTypeRole.LABEL),
        modifier = modifier
            .fillMaxWidth()
            .background(NexusSurfaceRaised, RoundedCornerShape(8.dp))
            .padding(12.dp)
    )
}

/**
 * One line where a slot would otherwise be blank on a screen that promised it. Used once
 * per surface, at the size of the thing that is missing, never as a box on every empty
 * section.
 */
@Composable
fun NexusCapabilityGap(
    capability: NexusCapability,
    gameName: String,
    modifier: Modifier = Modifier
) {
    val text = when (capability) {
        NexusCapability.LIVE_CLOCK -> stringResource(
            R.string.coverage_gap_clock,
            NexusFormat.latin(gameName)
        )
        NexusCapability.DRAFTS -> stringResource(
            R.string.coverage_gap_drafts,
            NexusFormat.latin(gameName)
        )
        else -> stringResource(R.string.coverage_gap_generic, NexusFormat.latin(gameName))
    }
    Text(text = text, style = nexusTextStyle(NexusTypeRole.LABEL), modifier = modifier)
}

/**
 * The promise table: game, what we show, which source.
 *
 * The one place the app makes a claim about itself in bulk, and it reads the same
 * objects the browse rows and the credits page do.
 */
@Composable
fun NexusCoverageTable(modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(horizontal = NexusSpacing.gutter)) {
        Text(
            text = stringResource(R.string.coverage_title),
            style = nexusTextStyle(NexusTypeRole.SCREEN_TITLE),
            modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
        )
        Text(
            text = stringResource(R.string.coverage_body),
            style = nexusTextStyle(NexusTypeRole.BODY),
            modifier = Modifier.padding(bottom = 12.dp)
        )
        NexusCoverage.all.forEach { coverage ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = NexusFormat.latin(coverage.game.name),
                        style = nexusTextStyle(NexusTypeRole.CARD_TITLE)
                    )
                    Text(
                        text = coveragePromise(coverage),
                        style = nexusTextStyle(NexusTypeRole.LABEL),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = NexusFormat.latin(coverage.primary.name),
                    style = nexusTextStyle(NexusTypeRole.LABEL).copy(color = NexusAccent),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            HorizontalDivider(color = NexusHairline, thickness = NexusSpacing.hairline)
        }
        Spacer(Modifier.height(NexusSpacing.navBarHeight))
    }
}
