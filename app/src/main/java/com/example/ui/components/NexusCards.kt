package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.NexusAccent
import com.example.ui.theme.NexusCard
import com.example.ui.theme.NexusHairline
import com.example.ui.theme.NexusRadius
import com.example.ui.theme.NexusTextTertiary
import com.example.ui.theme.NexusSpacing
import com.example.ui.theme.NexusType
import com.example.ui.theme.NexusTypeRole
import com.example.ui.theme.nexusTextStyle

// ---------------------------------------------------------------------------
// Card hierarchy, v3. Three treatments, one rule:
// a surface gets a card only if it is tappable or it is the screen's subject.
//
//   NexusPrimaryCard    the subject of the screen. One per screen.
//   NexusSecondaryCard  a normal tappable list item.
//   NexusQuietRow       everything else: notices, meta, status lines. No card.
// ---------------------------------------------------------------------------

/**
 * The screen's subject. Media bleeds to the card edge, the title is a step
 * above every other title on the screen, and there is exactly one.
 *
 * background #141C2E · radius 20dp · border none · media 16:9 · content padding 20dp · elevation 0
 */
@Composable
fun NexusPrimaryCard(
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    media: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(NexusRadius.card)
    Column(
        modifier = modifier
            .fillMaxWidth()
            // A card is an object on the screen: shadow, one tone step, no hairline.
            .nexusSurface(shape = shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
    ) {
        if (media != null) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(mediaHeight())
                    .background(
                        Brush.verticalGradient(listOf(Color(0xFF1B2233), NexusCard))
                    )
            ) { media() }
        }
        Column(
            modifier = Modifier.padding(20.dp),
            content = content
        )
    }
}

/** 16:9 of the card width, resolved by the caller's constraints. */
private fun mediaHeight(): Dp = 180.dp

/**
 * A normal tappable list item.
 *
 * background #141C2E · radius 16dp · border 1dp #23314E · padding 16dp · elevation 0
 */
@Composable
fun NexusSecondaryCard(
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        onClick = onClick ?: {},
        enabled = onClick != null,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = NexusCard,
        border = BorderStroke(NexusSpacing.hairline, NexusHairline),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            content = content
        )
    }
}

/**
 * Everything that is neither tappable nor the subject: notices, meta lines,
 * form strips, staleness. No background, no border, no radius, hairline above.
 *
 * background transparent · border none · padding vertical 12dp · elevation 0
 */
@Composable
fun NexusQuietRow(
    modifier: Modifier = Modifier,
    divider: Boolean = true,
    content: @Composable () -> Unit
) {
    Column(modifier.fillMaxWidth()) {
        if (divider) {
            HorizontalDivider(
                color = NexusHairline,
                thickness = NexusSpacing.hairline
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp)
        ) { content() }
    }
}

/**
 * Section heading: a small spaced caps label and an optional count. No bar, no
 * band: structure is carried by space, which is what makes the screen calm.
 */
@Composable
fun NexusSectionHeading(
    title: String,
    modifier: Modifier = Modifier,
    count: String? = null
) {
    androidx.compose.foundation.layout.Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = NexusSpacing.sectionGap, bottom = 8.dp),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
    ) {
        // No cyan bar. The accent is interaction only, so a section label is
        // type: small, spaced, tertiary. A bar on every heading was the loudest
        // repeated mark on the screen and it meant nothing.
        Text(
            text = title.uppercase(),
            style = nexusTextStyle(NexusTypeRole.SECTION).copy(color = NexusTextTertiary),
            modifier = Modifier.weight(1f)
        )
        if (count != null) {
            Text(text = count, style = nexusTextStyle(NexusTypeRole.LABEL))
        }
    }
}

/**
 * An upcoming match. The matchup is the content and the time is the qualifier,
 * so the matchup carries CARD_TITLE and the time sits beside it at LABEL size.
 * The first version had it inverted - a 20sp kickoff above an 11sp matchup -
 * which is the hierarchy of a calendar entry, not of a match.
 */
@Composable
fun NexusUpcomingMatchCard(
    teamA: String,
    teamB: String,
    kickoffLabel: String,
    modifier: Modifier = Modifier,
    eventLabel: String? = null,
    onClick: (() -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(NexusCard, RoundedCornerShape(NexusRadius.card))
            .border(1.dp, NexusHairline, RoundedCornerShape(NexusRadius.card))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = "$teamA  vs  $teamB",
                style = nexusTextStyle(NexusTypeRole.CARD_TITLE),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (eventLabel != null) {
                Text(
                    text = eventLabel,
                    style = nexusTextStyle(NexusTypeRole.LABEL),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Text(
            text = kickoffLabel,
            style = nexusTextStyle(NexusTypeRole.LABEL),
            maxLines = 1
        )
    }
}

/**
 * The end of a section that has more than it shows. A hairline row plus a count
 * reads as truncation; an explicit action reads as a choice.
 */
@Composable
fun NexusSeeAllRow(
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = NexusSpacing.gutter, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = nexusTextStyle(NexusTypeRole.BODY).copy(
                color = NexusAccent,
                fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold
            ),
            modifier = Modifier.weight(1f)
        )
        Icon(
            imageVector = androidx.compose.material.icons.Icons.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = NexusAccent,
            modifier = Modifier.size(18.dp)
        )
    }
}
