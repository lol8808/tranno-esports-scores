package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.analysis.FollowedTeamStatus
import com.example.data.catalog.CatalogResult
import com.example.model.GameRecord
import com.example.model.Team
import com.example.ui.components.NexusTeamBadge
import com.example.ui.i18n.NexusFormat
import com.example.ui.i18n.NexusText
import com.example.ui.theme.NexusBackground
import com.example.ui.theme.NexusCard
import com.example.ui.theme.NexusSpacing
import com.example.ui.theme.NexusTextSecondary
import com.example.ui.theme.NexusTypeRole
import com.example.ui.theme.nexusTextStyle
import com.example.viewmodel.FollowState
import com.example.viewmodel.FollowWarning

/**
 * The follow surface: pick a game, search its teams, follow them.
 *
 * The screen renders a [FollowState] and reports taps. Everything it prints about the
 * catalogue comes from the [CatalogResult] it was handed, because the difference between
 * "no team list for this game", "the source did not answer" and "these are the teams the
 * app has seen play" is the difference between an honest app and one that shrugs.
 */
@Composable
fun NexusFollowScreen(
    state: FollowState,
    /** Followed teams with their next match, or null while the feed has not loaded. */
    statuses: List<FollowedTeamStatus>,
    modifier: Modifier = Modifier,
    onSelectGame: (String) -> Unit = {},
    onQueryChange: (String) -> Unit = {},
    onToggleFollow: (Team) -> Unit = {},
    onConfirmWarning: () -> Unit = {},
    onDismissWarning: () -> Unit = {},
    /** What each game can do today, so nobody picks a team and waits for nothing. */
    availability: List<com.example.analysis.GameAvailability> = emptyList(),
    onOpenSettings: (() -> Unit)? = null,
    onOpenHelp: (() -> Unit)? = null
) {
    Column(modifier.fillMaxSize().background(NexusBackground)) {
        // No back arrow: Following is a top-level place reached from the bar, so a back
        // control here would be a second way to do what the bar already does.
        Row(
            Modifier
                .fillMaxWidth()
                .padding(
                    start = NexusSpacing.gutter,
                    end = NexusSpacing.gutter,
                    top = NexusSpacing.innerGap,
                    bottom = 4.dp
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.follow_title),
                style = nexusTextStyle(NexusTypeRole.SCREEN_TITLE),
                modifier = Modifier.weight(1f)
            )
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
        }

        LazyColumn(Modifier.fillMaxSize()) {
            item(key = "games") {
                Column(Modifier.padding(top = NexusSpacing.innerGap)) {
                    Text(
                        text = stringResource(R.string.follow_games_label),
                        style = nexusTextStyle(NexusTypeRole.LABEL).copy(color = NexusTextSecondary),
                        modifier = Modifier.padding(horizontal = NexusSpacing.gutter)
                    )
                    // Scrolls if a future game list outgrows the width, but with short
                    // names it does not have to.
                    LazyRow(
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = NexusSpacing.innerGap),
                        horizontalArrangement = Arrangement.spacedBy(NexusSpacing.innerGap),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(
                            horizontal = NexusSpacing.gutter
                        )
                    ) {
                        items(state.games, key = { it.id }) { game ->
                            GameChip(
                                game = game,
                                selected = game.id == state.gameId,
                                onClick = { onSelectGame(game.id) }
                            )
                        }
                    }
                }
            }

            item(key = "search") {
                OutlinedTextField(
                    value = state.query,
                    onValueChange = onQueryChange,
                    placeholder = { Text(stringResource(R.string.follow_search_hint)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = NexusSpacing.gutter)
                )
            }

            if (state.followed.isEmpty()) {
                if (availability.isNotEmpty()) {
                    item(key = "availability-header") {
                        SectionLabel(stringResource(R.string.follow_games_today))
                    }
                    items(availability, key = { "avail-${it.gameId}" }) { entry ->
                        val line = when {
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
                        }
                        Note(line)
                    }
                }
                item(key = "followed-empty") {
                    Text(
                        text = stringResource(R.string.follow_no_teams_yet),
                        style = nexusTextStyle(NexusTypeRole.BODY).copy(color = NexusTextSecondary),
                        modifier = Modifier.padding(
                            horizontal = NexusSpacing.gutter,
                            vertical = NexusSpacing.innerGap
                        )
                    )
                }
            } else {
                item(key = "followed-header") {
                    SectionLabel(stringResource(R.string.follow_your_teams))
                }
                items(statuses, key = { "followed-${it.team.gameId}-${it.team.tag}" }) { status ->
                    FollowedRow(
                        status = status,
                        onToggleFollow = { onToggleFollow(status.team) }
                    )
                }
            }

            item(key = "results-header") {
                SectionLabel(state.game?.name.orEmpty())
            }

            if (state.searching) {
                item(key = "searching") {
                    Note(stringResource(R.string.follow_searching))
                }
            }

            when (val result = state.result) {
                null -> Unit

                is CatalogResult.NoTeamList -> item(key = "no-team-list") {
                    Note(
                        stringResource(
                            R.string.follow_no_team_list,
                            NexusFormat.latin(state.game?.name.orEmpty())
                        )
                    )
                }

                is CatalogResult.Unavailable -> item(key = "unavailable") {
                    Note(
                        stringResource(
                            R.string.follow_unavailable,
                            NexusFormat.latin(result.sourceNames.joinToString(", ")),
                            NexusFormat.latin(result.reason)
                        )
                    )
                }

                is CatalogResult.Results -> {
                    if (!result.fromTeamList) {
                        item(key = "observed-note") {
                            Note(stringResource(R.string.follow_observed_note))
                        }
                    }
                    if (result.stale) {
                        item(key = "stale-note") {
                            Note(
                                stringResource(
                                    R.string.follow_stale_note,
                                    NexusFormat.latin(
                                        result.staleSinceMillis?.let { NexusText.clock(it) }.orEmpty()
                                    )
                                )
                            )
                        }
                    }
                    if (result.failedSourceNames.isNotEmpty()) {
                        item(key = "failed-note") {
                            Note(
                                stringResource(
                                    R.string.follow_failed_sources,
                                    NexusFormat.latin(result.failedSourceNames.joinToString(", "))
                                )
                            )
                        }
                    }
                    if (result.teams.isEmpty()) {
                        item(key = "no-results") {
                            Note(
                                stringResource(
                                    R.string.follow_no_results,
                                    NexusFormat.latin(state.game?.name.orEmpty())
                                )
                            )
                        }
                    }
                    items(result.teams, key = { "team-${it.gameId}-${it.tag}" }) { team ->
                        TeamRow(
                            team = team,
                            followed = state.isFollowed(team),
                            onToggleFollow = { onToggleFollow(team) }
                        )
                    }
                }
            }
        }
    }

    state.pendingWarning?.let { warning ->
        FollowWarningDialog(
            warning = warning,
            onConfirm = onConfirmWarning,
            onDismiss = onDismissWarning
        )
    }
}

/**
 * The one warning in the app that has to come before the action rather than after it.
 *
 * Following a team in a game with no live scores is allowed; being surprised by it later
 * is not. The words are the coverage note the app already uses, so the promise made here
 * and the promise on the game page are the same sentence.
 */
@Composable
private fun FollowWarningDialog(
    warning: FollowWarning,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.follow_warning_title, NexusFormat.latin(warning.gameName))) },
        text = {
            Text(
                stringResource(
                    R.string.coverage_follow_note,
                    NexusFormat.latin(warning.gameName)
                )
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(stringResource(R.string.follow_warning_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.follow_warning_cancel))
            }
        }
    )
}

@Composable
private fun GameChip(game: GameRecord, selected: Boolean, onClick: () -> Unit) {
    Text(
        // The short name, so four chips fit a narrow screen without a mid-word cut. The
        // full name is not lost: the results section below prints it.
        text = NexusFormat.latin(game.shortName),
        style = nexusTextStyle(if (selected) NexusTypeRole.CARD_TITLE else NexusTypeRole.LABEL),
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) NexusCard else NexusBackground)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    )
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = NexusFormat.latin(text),
        style = nexusTextStyle(NexusTypeRole.SECTION),
        modifier = Modifier.padding(
            start = NexusSpacing.gutter,
            end = NexusSpacing.gutter,
            top = NexusSpacing.cardGap,
            bottom = NexusSpacing.innerGap
        )
    )
}

@Composable
private fun Note(text: String) {
    Text(
        text = text,
        style = nexusTextStyle(NexusTypeRole.LABEL).copy(color = NexusTextSecondary),
        modifier = Modifier.padding(
            horizontal = NexusSpacing.gutter,
            vertical = NexusSpacing.innerGap
        )
    )
}

@Composable
private fun TeamRow(
    team: Team,
    followed: Boolean,
    onToggleFollow: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = NexusSpacing.gutter, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(NexusSpacing.innerGap)
    ) {
        NexusTeamBadge(team = team)
        Column(Modifier.weight(1f)) {
            Text(
                text = NexusFormat.latin(team.name),
                style = nexusTextStyle(NexusTypeRole.CARD_TITLE)
            )
            Text(
                text = NexusFormat.latin(team.tag),
                style = nexusTextStyle(NexusTypeRole.LABEL).copy(color = NexusTextSecondary)
            )
        }
        TextButton(onClick = onToggleFollow) {
            Text(
                stringResource(
                    if (followed) R.string.follow_action_following else R.string.follow_action_follow
                )
            )
        }
    }
}

/**
 * A followed team, and the quiet state that matters.
 *
 * With a next match it prints when. Without one it says what it is looking for and when
 * it last looked, because "nothing yet" and "nothing ever" are different sentences and
 * only one of them is true.
 */
@Composable
private fun FollowedRow(
    status: FollowedTeamStatus,
    onToggleFollow: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = NexusSpacing.gutter, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(NexusSpacing.innerGap)
    ) {
        NexusTeamBadge(team = status.team)
        Column(Modifier.weight(1f)) {
            Text(
                text = NexusFormat.latin(status.team.name),
                style = nexusTextStyle(NexusTypeRole.CARD_TITLE)
            )
            val next = status.nextMatch
            val kickoff = next?.scheduledAtMillis
            Text(
                text = if (kickoff != null) {
                    stringResource(
                        R.string.follow_next_match,
                        NexusText.clock(kickoff)
                    )
                } else {
                    stringResource(
                        R.string.follow_quiet_none,
                        NexusFormat.latin(
                            status.lastCheckedMillis?.let { NexusText.clock(it) }.orEmpty()
                        )
                    )
                },
                style = nexusTextStyle(NexusTypeRole.LABEL).copy(color = NexusTextSecondary)
            )
        }
        TextButton(onClick = onToggleFollow) {
            Text(stringResource(R.string.follow_unfollow))
        }
    }
}
