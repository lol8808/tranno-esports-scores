package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.analysis.GameAvailability
import com.example.analysis.NexusCoverage
import com.example.ui.components.NexusPageHeader
import com.example.ui.i18n.NexusFormat
import com.example.ui.theme.NexusBackground
import com.example.ui.theme.NexusSpacing
import com.example.ui.theme.NexusTextSecondary
import com.example.ui.theme.NexusTypeRole
import com.example.ui.theme.nexusTextStyle

/**
 * Help, permanently in the app.
 *
 * This is not a tour and not a first-run overlay: it is a screen that exists whether or
 * not anything is followed and whether or not a key is saved, and it is the place a
 * person goes when a screen looks empty and they want to know whether that is the app or
 * the sport.
 *
 * Everything it says about the games is read from the app's own coverage objects -
 * [GameAvailability] and [NexusCoverage] - rather than written as prose, so the
 * explanation cannot drift from what the app actually does. When CS2 gains a live feed,
 * this page changes by itself.
 */
@Composable
fun NexusHelpScreen(
    availability: List<GameAvailability>,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    onOpenCoverage: (() -> Unit)? = null
) {
    Column(modifier.fillMaxSize().background(NexusBackground)) {
        NexusPageHeader(title = stringResource(R.string.help_title), onBack = onBack)

        // The brand's home in the app: the mark and one wordmark, at header size. The
        // mark is 24dp - its floor - and the wordmark is the Arabic one in an Arabic
        // screen, never both on one line.
        com.example.ui.components.TrannoLockup(
            modifier = Modifier.padding(
                start = NexusSpacing.gutter,
                end = NexusSpacing.gutter,
                top = NexusSpacing.sectionGap
            )
        )

        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = NexusSpacing.gutter, vertical = NexusSpacing.innerGap),
            verticalArrangement = Arrangement.spacedBy(NexusSpacing.innerGap)
        ) {
            Text(
                text = stringResource(R.string.help_intro),
                style = nexusTextStyle(NexusTypeRole.BODY).copy(color = NexusTextSecondary)
            )

            // What works today, per game, from the coverage table.
            HelpSection(title = stringResource(R.string.help_games_title)) {
                availability.forEach { entry ->
                    Text(
                        text = when {
                            entry.needsKey -> stringResource(
                                R.string.availability_needs_key,
                                NexusFormat.latin(entry.name)
                            )
                            entry.hasLiveScores -> stringResource(
                                R.string.availability_live,
                                NexusFormat.latin(entry.name)
                            )
                            else -> stringResource(
                                R.string.availability_no_live,
                                NexusFormat.latin(entry.name)
                            )
                        },
                        style = nexusTextStyle(NexusTypeRole.BODY)
                    )
                }
            }

            // Why a game can have no live scores: the same sentence the game page prints,
            // naming the source and the reason.
            HelpSection(title = stringResource(R.string.help_no_live_title)) {
                Text(
                    text = stringResource(R.string.help_no_live_body),
                    style = nexusTextStyle(NexusTypeRole.BODY).copy(color = NexusTextSecondary)
                )
                availability.filter { !it.hasLiveScores && !it.needsKey }.forEach { entry ->
                    val coverage = NexusCoverage.of(entry.gameId)
                    if (coverage != null) {
                        Text(
                            text = stringResource(
                                R.string.coverage_no_live_for_game,
                                NexusFormat.latin(entry.name),
                                NexusFormat.latin(coverage.primary.name)
                            ),
                            style = nexusTextStyle(NexusTypeRole.LABEL)
                        )
                    }
                }
                if (onOpenCoverage != null) {
                    Text(
                        text = stringResource(R.string.help_coverage_link),
                        style = nexusTextStyle(NexusTypeRole.LABEL),
                        modifier = Modifier
                            .clickable(role = Role.Button, onClick = onOpenCoverage)
                            .padding(vertical = 6.dp)
                    )
                }
            }

            HelpSection(title = stringResource(R.string.help_follow_title)) {
                Text(
                    text = stringResource(R.string.help_follow_body),
                    style = nexusTextStyle(NexusTypeRole.BODY).copy(color = NexusTextSecondary)
                )
            }

            HelpSection(title = stringResource(R.string.help_freshness_title)) {
                Text(
                    text = stringResource(R.string.help_freshness_body),
                    style = nexusTextStyle(NexusTypeRole.BODY).copy(color = NexusTextSecondary)
                )
            }

            HelpSection(title = stringResource(R.string.help_monogram_title)) {
                Text(
                    text = stringResource(R.string.help_monogram_body),
                    style = nexusTextStyle(NexusTypeRole.BODY).copy(color = NexusTextSecondary)
                )
            }
        }
    }
}

@Composable
private fun HelpSection(title: String, body: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = title,
                style = nexusTextStyle(NexusTypeRole.SECTION)
            )
        }
        body()
    }
}
