package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.NexusAccent
import com.example.ui.theme.NexusElevation
import com.example.ui.theme.NexusLive
import com.example.ui.theme.NexusShadow
import com.example.ui.theme.NexusSpacing
import com.example.ui.theme.NexusSurface
import com.example.ui.theme.NexusTextTertiary
import com.example.ui.theme.NexusTypeRole
import com.example.ui.theme.nexusTextStyle

// ---------------------------------------------------------------------------
// The bottom bar: four destinations, no more.
//
// Now is where the app opens, so it is the first and the default. Games holds the
// catalogue and its competitions, News holds the feed, Following holds what the
// user chose. A fifth does not fit a phone at a readable label size, so nothing
// else may be added here.
//
// The bar is an object: one step of tone above the screen, a soft shadow up, 72dp
// tall, the selected destination marked by an accent icon and label rather than
// by a pill or a bar. The live dot on Now is information, not decoration, and it
// is hidden while Now is the destination - on Now you can see what is live.
//
// The icons are ours (NexusIcons): four stroke vectors on a 24 grid, so the bar
// carries no icon library and the set cannot look like the default set.
// ---------------------------------------------------------------------------

enum class NexusTab(val labelRes: Int) {
    NOW(R.string.nav_now),
    GAMES(R.string.nav_games),
    NEWS(R.string.nav_news),
    FOLLOWING(R.string.nav_following),
}

@Composable
fun NexusBottomBar(
    selected: NexusTab,
    onSelect: (NexusTab) -> Unit,
    modifier: Modifier = Modifier,
    liveCount: Int = 0,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = NexusElevation.bar,
                shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                clip = false,
                ambientColor = NexusShadow,
                spotColor = NexusShadow
            )
            .background(
                NexusSurface,
                RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
            )
            .height(NexusSpacing.navBarHeight)
            .padding(horizontal = NexusSpacing.innerGap),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        NexusTabItem(
            tab = NexusTab.NOW,
            selected = selected == NexusTab.NOW,
            liveCount = liveCount,
            onClick = { onSelect(NexusTab.NOW) },
            modifier = Modifier.weight(1f)
        )
        NexusTabItem(
            tab = NexusTab.GAMES,
            selected = selected == NexusTab.GAMES,
            onClick = { onSelect(NexusTab.GAMES) },
            modifier = Modifier.weight(1f)
        )
        NexusTabItem(
            tab = NexusTab.NEWS,
            selected = selected == NexusTab.NEWS,
            onClick = { onSelect(NexusTab.NEWS) },
            modifier = Modifier.weight(1f)
        )
        NexusTabItem(
            tab = NexusTab.FOLLOWING,
            selected = selected == NexusTab.FOLLOWING,
            onClick = { onSelect(NexusTab.FOLLOWING) },
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun NexusTabItem(
    tab: NexusTab,
    selected: Boolean,
    modifier: Modifier = Modifier,
    liveCount: Int = 0,
    onClick: () -> Unit,
) {
    val tint = if (selected) NexusAccent else NexusTextTertiary
    val label = stringResource(tab.labelRes)
    Column(
        modifier = modifier
            .height(NexusSpacing.tapTarget)
            .clickable(role = Role.Tab, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box {
            Icon(
                imageVector = when (tab) {
                    NexusTab.NOW -> if (selected) NexusIcons.nowSelected else NexusIcons.now
                    NexusTab.GAMES -> if (selected) NexusIcons.gamesSelected else NexusIcons.games
                    NexusTab.NEWS -> if (selected) NexusIcons.newsSelected else NexusIcons.news
                    NexusTab.FOLLOWING -> if (selected) NexusIcons.followingSelected else NexusIcons.following
                },
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(24.dp)
            )
            // A 6dp dot inside a 10dp ring of the bar's own colour, so it separates
            // from the glyph instead of sitting on it. Only when Now is NOT the
            // destination: on Now the live state is on the screen already.
            if (tab == NexusTab.NOW && liveCount > 0 && !selected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(10.dp)
                        .background(NexusSurface, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Box(Modifier.size(6.dp).background(NexusLive, CircleShape))
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            // The nav label has its own role: 12sp, because 10.5sp is a Latin-only
            // size and Arabic at that size loses its dots and its joins. The cap
            // keeps "المتابعة" inside its quarter of the bar.
            text = label,
            style = nexusTextStyle(NexusTypeRole.NAV_LABEL).copy(
                color = tint,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
            ),
            maxLines = 1
        )
    }
}
