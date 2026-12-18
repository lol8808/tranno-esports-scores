package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.analysis.NexusCoverage
import com.example.ui.components.NexusGameCoverageRow
import com.example.ui.theme.NexusBackground
import com.example.ui.theme.NexusSpacing
import com.example.ui.theme.NexusTextSecondary
import com.example.ui.theme.NexusTypeRole
import com.example.ui.theme.nexusTextStyle

/**
 * Browse: the games this build can actually answer for.
 *
 * A game with no source is not a game, so the list is the coverage catalogue rather than
 * a fixed set of tabs. Each row carries what the source provides before the user taps,
 * which is where a coverage claim belongs: at the point of choice, not as a banner over
 * results.
 */
@Composable
fun NexusBrowseScreen(
    modifier: Modifier = Modifier,
    onOpenGame: ((String) -> Unit)? = null,
    onOpenCoverage: (() -> Unit)? = null,
    /** Settings is not a bar destination any more, so every screen keeps a way in. */
    onOpenSettings: (() -> Unit)? = null,
    onOpenHelp: (() -> Unit)? = null,
) {
    Column(modifier.fillMaxWidth().background(NexusBackground)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = NexusSpacing.gutter, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (onOpenHelp != null) {
                Text(
                    text = stringResource(R.string.help_action),
                    style = nexusTextStyle(NexusTypeRole.LABEL),
                    modifier = Modifier
                        .clickable(role = Role.Button, onClick = onOpenHelp)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
            if (onOpenSettings != null) {
                Text(
                    text = stringResource(R.string.settings_title),
                    style = nexusTextStyle(NexusTypeRole.LABEL),
                    modifier = Modifier
                        .clickable(role = Role.Button, onClick = onOpenSettings)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
            Text(
                text = stringResource(R.string.browse_title),
                style = nexusTextStyle(NexusTypeRole.LABEL).copy(color = NexusTextSecondary),
                modifier = Modifier.weight(1f)
            )
            if (onOpenCoverage != null) {
                Row(
                    modifier = Modifier
                        .clickable(role = Role.Button, onClick = onOpenCoverage)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.coverage_title),
                        style = nexusTextStyle(NexusTypeRole.LABEL)
                    )
                    Spacer(Modifier.size(4.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = NexusTextSecondary,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }

        LazyColumn(modifier = Modifier.fillMaxWidth()) {
            items(NexusCoverage.all, key = { it.game.id }) { coverage ->
                NexusGameCoverageRow(
                    coverage = coverage,
                    modifier = Modifier.padding(horizontal = NexusSpacing.gutter),
                    onClick = onOpenGame?.let { open -> { open(coverage.game.id) } }
                )
            }
            item(key = "browse-bottom") { Spacer(Modifier.height(NexusSpacing.navBarHeight)) }
        }
    }
}
