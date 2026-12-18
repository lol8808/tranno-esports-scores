package com.example.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.MatchGroup
import com.example.ui.components.MatchRowModel
import com.example.ui.components.NexusDayPicker
import com.example.ui.components.NexusFeaturedLiveCard
import com.example.ui.components.NexusFreshnessLine
import com.example.ui.components.NexusGroupHeader
import com.example.ui.components.NexusLiveCount
import com.example.ui.components.NexusLiveHero
import com.example.ui.components.NexusLiveRail
import com.example.ui.components.NexusNewsSection
import com.example.ui.components.NexusMatchRow
import com.example.ui.components.NexusSectionHeading
import com.example.ui.components.NexusSkeletonRow
import com.example.ui.components.NexusRiotAttributionStrip
import com.example.ui.components.NexusSourceFailureCard
import com.example.ui.components.NowDay
import com.example.ui.components.rememberCountdownText
import com.example.ui.components.rememberLiveClockText
import com.example.ui.theme.NexusBackground
import com.example.ui.theme.NexusCard
import com.example.ui.theme.NexusSpacing
import com.example.ui.theme.NexusTextSecondary
import com.example.ui.i18n.NexusFormat
import com.example.ui.i18n.zoneCityRes
import com.example.ui.theme.NexusTypeRole
import com.example.ui.theme.nexusTextStyle

// ---------------------------------------------------------------------------
// Now.
//
// Live first, always: if anything is live, at least one live row is visible
// without scrolling. The freshness line under the top bar is the screen's
// primary status.
//
// Three invariants that live on NowDay rather than in the layout, so a builder
// cannot violate them:
//   * the featured card exists only when EXACTLY ONE match is live, and that
//     match is never also rendered as a row (`featuredOrNull`, `liveRows`);
//   * the countdown is a timestamp, formatted locally, so it ticks;
//   * the freshness line is suppressed during a cold start, because a skeleton
//     screen must not also claim "showing saved data from never".
//
// Scroll: LazyColumn keeps the index of the first visible item, so an insert
// above the viewport pushes content under the thumb. `rememberScrollAnchor`
// captures the first visible key and its offset and restores them after the item
// count changes. It is an approximation, and it is the one place a list is
// allowed to correct itself.
// ---------------------------------------------------------------------------

/**
 * Restores the row that was under the user's thumb when the list grew above it.
 *
 * The anchor is the item's KEY, not its index: an insert above the viewport moves
 * every index down by one, so restoring an index scrolls to the row above the one
 * the user was reading. The key survives the insert.
 */
@Composable
fun rememberScrollAnchor(state: LazyListState, itemCount: Int): LazyListState {
    var anchorKey by remember { mutableStateOf<Any?>(null) }
    var anchorOffset by remember { mutableIntStateOf(0) }
    var previousCount by remember { mutableIntStateOf(itemCount) }

    LaunchedEffect(state) {
        snapshotFlow { state.layoutInfo.visibleItemsInfo.firstOrNull()?.let { it.key to it.offset } }
            .collect { anchor ->
                if (anchor != null) {
                    anchorKey = anchor.first
                    anchorOffset = anchor.second
                }
            }
    }
    LaunchedEffect(itemCount) {
        val key = anchorKey
        if (itemCount > previousCount && key != null) {
            // The visible item's own index, not its position among the visible items.
            val index = state.layoutInfo.visibleItemsInfo.firstOrNull { it.key == key }?.index
            if (index != null) state.scrollToItem(index, anchorOffset)
        }
        previousCount = itemCount
    }
    return state
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NexusNowScreen(
    day: NowDay,
    modifier: Modifier = Modifier,
    onOpenMatch: (String) -> Unit = {},
    onRefresh: () -> Unit = {},
    /** Null hides the control: a button that opens nothing is worse than no button. */
    onOpenSearch: (() -> Unit)? = null,
    onOpenBrowse: (() -> Unit)? = null,
    onPreviousDay: (() -> Unit)? = null,
    onNextDay: (() -> Unit)? = null,
    /** Opens the credits page. The strip shows regardless; only the tap needs a route. */
    onOpenCredits: (() -> Unit)? = null,
    /**
     * True when Riot's key is not set, so League and VALORANT have nothing behind them.
     * It is a state with a way out, not an empty list: the card below says why and opens
     * the field where the key is pasted.
     */
    needsAccessKey: Boolean = false,
    onOpenSettings: (() -> Unit)? = null,
    /**
     * First run: nothing followed and nothing to show. One sentence and one action, then
     * it never comes back - it is a first-run state, not a permanent banner.
     */
    showFirstRun: Boolean = false,
    onOpenFollow: (() -> Unit)? = null,
    /** Help is permanent: reachable from here in one tap, whatever the state. */
    onOpenHelp: (() -> Unit)? = null,
    /** News: opening an article leaves the app for the outlet's own page. */
    onOpenArticle: ((String) -> Unit)? = null,
    onOpenNews: (() -> Unit)? = null,
) {
    val listState = rememberLazyListState()
    // Headers, the featured card and the failure block are list items too: a count that
    // ignores them never notices an insert above the viewport.
    rememberScrollAnchor(
        listState,
        itemCount = day.liveRows.size + (if (day.liveHero != null) 1 else 0) + day.liveRail.size +
            day.upNext.size +
            day.groups.sumOf { it.matches.size + 1 } +
            if (day.featuredOrNull != null) 1 else 0
    )

    Column(modifier.fillMaxWidth().background(NexusBackground)) {
        // The header is the date, at screen-title size, with the search affordance at the
        // opposite edge. One line, one subject: the identity spec picks the screen title
        // over a wordmark here, because at 411dp a mark, a wordmark, a date and an Arabic
        // title cannot share the line - and the bar alone does not tell you which screen
        // you are on when two destinations are both lists.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = NexusSpacing.gutter,
                    end = NexusSpacing.gutter,
                    top = NexusSpacing.sectionGap
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // The one screen he opens every time now says whose app it is: the mark at
            // 24dp and the Arabic wordmark, with the date under them.
            com.example.ui.components.TrannoLockup(modifier = Modifier.weight(1f))
            if (onOpenSearch != null) {
                Box(
                    modifier = Modifier
                        .size(NexusSpacing.tapTarget)
                        .clickable(role = Role.Button, onClick = onOpenSearch),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = stringResource(R.string.search_content_description),
                        tint = NexusTextSecondary,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            NexusDayPicker(
                label = day.dateLabel,
                onPrevious = onPreviousDay,
                onNext = onNextDay,
                modifier = Modifier.weight(1f)
            )
        }
        // The timezone line is gone: "times in Cairo" told him where he lives. The date
        // above it is the fact that matters, and the brand now has that space.

        if (!day.isColdStart) {
            NexusFreshnessLine(
                freshness = day.freshness,
                confirmedAtMillis = day.confirmedAtMillis,
                reconnectAttempt = day.reconnectAttempt,
                // The line's own note carries what the old parameters said: the row v2
                // freshness line states the state once instead of listing ages and
                // source names. The failure card below still names the sources.
                // No note here at all: the failure card and the key card below name the
                // source and carry the action. Two statements about one missing key, one
                // above the other, is the same fact printed twice.
                note = null,
                onRefresh = onRefresh
            )
        }

        LazyColumn(state = listState, modifier = Modifier.fillMaxWidth()) {
            if (day.isColdStart) {
                items(6) { NexusSkeletonRow() }
                return@LazyColumn
            }

            if (showFirstRun && onOpenFollow != null) {
                item(key = "first-run") {
                    FirstRunCard(
                        onOpenFollow = onOpenFollow,
                        modifier = Modifier.padding(
                            horizontal = NexusSpacing.gutter,
                            vertical = NexusSpacing.innerGap
                        )
                    )
                }
            }

            // The key is the one gap the app cannot fill by itself, so it is said here,
            // above the groups, with the route to the field that fixes it.
            if (needsAccessKey && onOpenSettings != null) {
                item(key = "needs-access-key") {
                    NexusKeyNeededCard(
                        onOpen = onOpenSettings,
                        modifier = Modifier.padding(
                            horizontal = NexusSpacing.gutter,
                            vertical = NexusSpacing.innerGap
                        )
                    )
                }
            }

            // The live surface: one live match owns the top of the screen, two or more
            // share a rail. Either way those matches are not repeated in the list below,
            // and a match with no stream gets no Watch button at all.
            val hero = day.liveHero
            if (hero != null) {
                item(key = "live-hero-${hero.id}") {
                    NexusLiveHero(
                        match = hero,
                        competitionLabel = day.liveHeroCompetition,
                        mapLabel = day.featuredMapLabel,
                        modifier = Modifier.padding(
                            horizontal = NexusSpacing.gutter,
                            vertical = NexusSpacing.innerGap
                        ),
                        onOpen = { onOpenMatch(hero.id) },
                        onWatch = null
                    )
                }
            }
            if (day.liveRail.isNotEmpty()) {
                item(key = "live-rail") {
                    NexusLiveRail(
                        matches = day.liveRail,
                        onOpen = { id -> onOpenMatch(id) }
                    )
                }
            }

            // With a hero or a rail the live matches are already on screen: the section
            // and its rows exist only for the case where neither was drawn.
            if (day.live.isNotEmpty() && day.liveHero == null && day.liveRail.isEmpty()) {
                stickyHeader(key = "live-header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(NexusCard)
                            .padding(horizontal = NexusSpacing.gutter, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.section_live_now),
                            style = nexusTextStyle(NexusTypeRole.SECTION),
                            modifier = Modifier.weight(1f)
                        )
                        NexusLiveCount(day.liveCount)
                    }
                }
                items(day.liveRows, key = { "live-${it.id}" }) { match ->
                    NexusMatchRow(match = match, onOpen = { onOpenMatch(match.id) })
                }
            } else if (day.live.isEmpty() && !day.sourcesFailedWithNothing) {
                item(key = "nothing-live") {
                    NothingLiveNow(nextStartAtMillis = day.nextStartAtMillis)
                }
            }

            if (day.upNext.isNotEmpty()) {
                item(key = "upnext-header") {
                    NexusSectionHeading(title = stringResource(R.string.section_up_next), count = NexusFormat.count(day.upNext.size.toLong()))
                }
                items(day.upNext, key = { "upnext-${it.id}" }) { match ->
                    NexusMatchRow(match = match, onOpen = { onOpenMatch(match.id) })
                }
            }

            if (day.sourcesFailedWithNothing) {
                // Nothing on screen because nothing answered. Printing "no matches today"
                // here would be the app claiming a fact it does not have.
                item(key = "source-failed") {
                    NexusSourceFailureCard(
                        sourceName = day.failedSourceNames.joinToString(", "),
                        // A refused key is a different sentence: retrying will not help,
                        // and saying "did not answer" would suggest it might.
                        sentence = if (day.credentialProblemNames.isEmpty()) {
                            stringResource(R.string.source_failed_sentence)
                        } else {
                            stringResource(R.string.source_key_rejected_sentence)
                        },
                        modifier = Modifier.padding(horizontal = NexusSpacing.gutter, vertical = 8.dp),
                        onRetry = onRefresh
                    )
                }
            } else if (day.groups.isEmpty()) {
                item(key = "nothing-today") { NothingToday() }
            } else {
                day.groups.forEach { group ->
                    item(key = "group-${group.id}") {
                        // The competition owns the header now: its crest, its name, the
                        // game under it and the count. That is why the row no longer
                        // carries a competition column at all.
                        NexusGroupHeader(
                            title = group.competitionLabel
                                ?: group.gameLabel.takeIf { it.isNotBlank() }
                                ?: stringResource(R.string.section_other_matches),
                            count = group.matches.size,
                            crest = group.competitionCrest,
                            // The subtitle is the competition, never the same word as the
                            // title: "DOTA 2" over "Dota 2" is a header repeating itself.
                            subtitle = group.gameLabel.takeIf {
                                it.isNotBlank() && group.competitionLabel != null &&
                                    !it.equals(group.competitionLabel, ignoreCase = true)
                            }
                        )
                    }
                    items(group.matches, key = { "group-${group.id}-${it.id}" }) { match ->
                        NexusMatchRow(match = match, onOpen = { onOpenMatch(match.id) })
                    }
                }
            }

            if (day.articles.isNotEmpty() && onOpenArticle != null) {
                item(key = "latest") {
                    NexusNewsSection(
                        articles = day.articles,
                        onOpenArticle = { url -> onOpenArticle(url) },
                        onSeeAll = { onOpenNews?.invoke() },
                        title = stringResource(R.string.news_latest)
                    )
                }
            }

            item(key = "bottom-space") { Spacer(Modifier.height(NexusSpacing.navBarHeight)) }
        }

        // The attribution follows the data, not the tab: it is pinned above the nav on
        // any screen that shows Riot data, and it never scrolls away.
        if (day.showsRiotData) {
            NexusRiotAttributionStrip(onOpenCredits = onOpenCredits)
        }
    }
}

/**
 * The common case, and it must not feel like a failure: nothing is broken, there
 * is simply nothing on right now. The countdown ticks locally from a timestamp,
 * which is what keeps the screen alive on a dead afternoon.
 */
@Composable
private fun NothingLiveNow(nextStartAtMillis: Long?) {
    val countdown = rememberCountdownText(nextStartAtMillis)
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = NexusSpacing.gutter, vertical = 16.dp)
    ) {
        Text(
            text = stringResource(R.string.empty_nothing_live),
            style = nexusTextStyle(NexusTypeRole.CARD_TITLE)
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = if (countdown != null) stringResource(R.string.empty_next_match_in, countdown) else stringResource(R.string.empty_no_further_today),
            style = nexusTextStyle(NexusTypeRole.BODY)
        )
    }
}

@Composable
private fun NothingToday() {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = NexusSpacing.gutter, vertical = 24.dp)
    ) {
        Text(
            text = stringResource(R.string.empty_nothing_today),
            style = nexusTextStyle(NexusTypeRole.CARD_TITLE)
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.empty_nothing_today_body),
            style = nexusTextStyle(NexusTypeRole.BODY)
        )
    }
}

/**
 * The "no key yet" card.
 *
 * It exists only while the key is missing, and it does the one thing that helps: it
 * opens the field. No button that explains and does nothing.
 */
@Composable
private fun NexusKeyNeededCard(
    onOpen: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(NexusCard)
            .clickable(role = Role.Button, onClick = onOpen)
            .padding(NexusSpacing.gutter)
    ) {
        Text(
            text = stringResource(R.string.now_needs_key),
            style = nexusTextStyle(NexusTypeRole.BODY)
        )
        Text(
            text = stringResource(R.string.now_needs_key_action),
            style = nexusTextStyle(NexusTypeRole.LABEL),
            modifier = Modifier.padding(top = NexusSpacing.innerGap)
        )
    }
}

/**
 * The first thing a new install says.
 *
 * The app opened onto an empty board with a status line and no direction, so the first
 * question a person asked was "what do I do now". One sentence, one button, and it is
 * gone for good after the first follow.
 */
@Composable
private fun FirstRunCard(onOpenFollow: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(NexusCard)
            .padding(NexusSpacing.sectionGap)
    ) {
        Text(
            text = stringResource(R.string.first_run_line),
            style = nexusTextStyle(NexusTypeRole.BODY)
        )
        Button(
            onClick = onOpenFollow,
            modifier = Modifier.padding(top = NexusSpacing.innerGap)
        ) {
            Text(stringResource(R.string.first_run_action))
        }
    }
}
