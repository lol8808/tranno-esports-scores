package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.ui.res.stringResource
import com.example.R
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.NexusAccent
import com.example.ui.theme.NexusBackground
import com.example.ui.theme.NexusLive
import com.example.ui.theme.NexusLiveEdge
import com.example.ui.theme.NexusLiveField
import com.example.ui.theme.NexusLiveFieldTop
import com.example.ui.theme.NexusLiveText
import com.example.ui.theme.NexusRadius
import com.example.ui.theme.NexusShadow
import com.example.ui.theme.NexusSpacing
import com.example.ui.theme.NexusSurfaceRaised
import com.example.ui.theme.NexusTextPrimary
import com.example.ui.theme.NexusTextSecondary
import com.example.ui.theme.NexusTypeRole
import androidx.compose.foundation.lazy.items
import com.example.ui.theme.nexusTextStyle

// ---------------------------------------------------------------------------
// The live hero.
//
// A live match is the reason the app is open, so it gets the one surface in the
// app that is allowed to be bright: a red-tinted field, a live-red edge, a soft
// glow, and the largest number on any screen. Everything else stays calm, which
// is what makes this read as an event rather than as a card that is slightly
// different.
//
// The single gradient here is deliberate and it is a field, not decoration: it
// carries the live colour from the top edge down into the surface. If it ever
// needs to be flattened, replacing it with NexusLiveField changes nothing else.
//
// The score is horizontal here, so the old separator rule applies exactly as
// ruled: both sides reported -> "2 – 1"; one side -> that number alone; neither
// -> nothing. The dash is never drawn without a number on both sides of it.
// ---------------------------------------------------------------------------

@Composable
fun NexusLiveHero(
    match: MatchRowModel,
    modifier: Modifier = Modifier,
    competitionLabel: String? = null,
    mapLabel: String? = null,
    onOpen: (() -> Unit)? = null,
    onWatch: (() -> Unit)? = null,
    logoA: (@Composable (Modifier) -> Unit)? = null,
    logoB: (@Composable (Modifier) -> Unit)? = null,
) {
    val shape = RoundedCornerShape(NexusRadius.hero)

    Column(
        modifier = modifier
            .fillMaxWidth()
            // A shadow never adds apparent width: one colour, black, at 14. A
            // live-tinted shadow spread red past the card's edge and made the hero read
            // wider than the cards under it.
            .shadow(
                elevation = NexusElevationHero,
                shape = shape,
                clip = false,
                ambientColor = NexusShadow,
                spotColor = NexusShadow
            )
            .clip(shape)
            .background(Brush.verticalGradient(listOf(NexusLiveFieldTop, NexusLiveField)))
            .border(1.dp, NexusLiveEdge, shape)
            .then(if (onOpen != null) Modifier.clickable(onClick = onOpen) else Modifier)
            .height(NexusSpacing.heroHeight)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        // Kicker: the fact that it is live, when it started, and what it is.
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .background(NexusLive, RoundedCornerShape(999.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = "LIVE",
                    style = nexusTextStyle(NexusTypeRole.LABEL).copy(color = NexusLiveText)
                )
            }
            Spacer(Modifier.width(8.dp))
            if (match.liveClockAnchorSeconds != null) {
                Text(
                    text = rememberLiveClockText(
                        freshness = match.freshness,
                        anchorSeconds = match.liveClockAnchorSeconds,
                        anchorSetAtMillis = match.liveClockAnchorMillis,
                        running = match.liveClockRunning
                    ),
                    style = nexusTextStyle(NexusTypeRole.HERO_LABEL)
                )
            }
            Spacer(Modifier.weight(1f))
            val kicker = listOfNotNull(competitionLabel, mapLabel).joinToString(" · ")
            if (kicker.isNotEmpty()) {
                Text(
                    text = kicker,
                    style = nexusTextStyle(NexusTypeRole.LABEL).copy(color = NexusLiveText),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // The matchup, in the identity spec's order: marks and scoreline on one row,
        // the two names on the next. The names get the whole width (165dp each), which
        // is what lets an 18sp name show in full, and the scoreline sits between the
        // marks where it has the card to itself.
        //
        // The scoreline is built from three separate texts, never one "29 – 43" string:
        // in a right-to-left row the first child is the rightmost, so team A's number
        // lands above team A's mark without any direction being forced on the pair.
        // The matchup in Muse's order: the two names first, and the scoreline under them,
        // inside the compact 208dp card. The crest sits inline with its name at 28dp
        // because it is the card's one slack, and the name keeps 125dp at 16sp - the
        // largest size at which a twelve-character word still fits.
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            Row(Modifier.weight(1f), verticalAlignment = Alignment.Top) {
                // The crest is the one thing in this card with slack, so it carries the
                // height budget: 28dp inline with its name rather than 48dp above it.
                // Nothing at all is drawn when the source has no logo - a letter tile on
                // the hero would be a badge, not a mark.
                if (logoA != null || match.crestA?.logoUrl != null) {
                    NexusCrestMark(
                        crest = match.crestA,
                        size = NexusSpacing.heroCrestInline,
                        logoContent = logoA
                    )
                    Spacer(Modifier.width(4.dp))
                }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.Start) {
                Text(
                    text = displayTeamName(
                        match.nameA ?: match.codeA,
                        match.codeA,
                        maxChars = 26,
                        maxWordChars = 12
                    ),
                    style = nexusTextStyle(NexusTypeRole.HERO_NAME).copy(color = NexusLiveText),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Start,
                    modifier = Modifier.fillMaxWidth()
                )
                if (match.codeA.isNotBlank() && match.codeA != (match.nameA ?: "")) {
                    Text(
                        text = match.codeA,
                        style = nexusTextStyle(NexusTypeRole.TEAM_CODE)
                            .copy(color = NexusLiveText.copy(alpha = 0.7f)),
                        maxLines = 1
                    )
                }
                }
            }
            Spacer(Modifier.width(NexusSpacing.innerGap))
            Row(Modifier.weight(1f), verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                Text(
                    text = displayTeamName(
                        match.nameB ?: match.codeB,
                        match.codeB,
                        maxChars = 26,
                        maxWordChars = 12
                    ),
                    style = nexusTextStyle(NexusTypeRole.HERO_NAME).copy(color = NexusLiveText),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.End,
                    modifier = Modifier.fillMaxWidth()
                )
                if (match.codeB.isNotBlank() && match.codeB != (match.nameB ?: "")) {
                    Text(
                        text = match.codeB,
                        style = nexusTextStyle(NexusTypeRole.TEAM_CODE)
                            .copy(color = NexusLiveText.copy(alpha = 0.7f)),
                        maxLines = 1
                    )
                }
                }
                if (logoB != null || match.crestB?.logoUrl != null) {
                    Spacer(Modifier.width(4.dp))
                    NexusCrestMark(
                        crest = match.crestB,
                        size = NexusSpacing.heroCrestInline,
                        logoContent = logoB
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            NexusHeroScore(scoreA = match.scoreA, scoreB = match.scoreB)
        }

        // The action, or an honest line where the action would be.
        if (onWatch != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .background(NexusTextPrimary, RoundedCornerShape(NexusRadius.button))
                    .clickable(role = Role.Button, onClick = onWatch),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    // White button, dark label: the spec's treatment for an action that
                    // exists. It is drawn only when `onWatch` is not null, so a match
                    // with no stream never shows a button that opens nothing.
                    text = stringResource(R.string.action_watch),
                    style = nexusTextStyle(NexusTypeRole.ROW_NAME).copy(color = NexusBackground)
                )
            }
        } else {
            Text(
                text = stringResource(R.string.hero_no_stream),
                style = nexusTextStyle(NexusTypeRole.LABEL).copy(color = NexusTextSecondary)
            )
        }
    }
}

private val NexusElevationHero = 14.dp


@Composable
private fun NexusHeroScore(scoreA: Int?, scoreB: Int?) {
    // Its own line, centred, the full width of the card. Nothing shares this row, so
    // there is no box to overflow and no neighbour to draw over: the score states itself.
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (scoreA != null) {
            Text(
                text = scoreA.toString(),
                style = nexusTextStyle(NexusTypeRole.HERO_SCORE).copy(color = NexusLiveText),
                maxLines = 1,
                softWrap = false
            )
        }
        // The separator exists only when both sides do: it is the claim that
        // there are two numbers, and we never make that claim on one.
        if (scoreA != null && scoreB != null) {
            Text(
                text = " – ",
                style = nexusTextStyle(NexusTypeRole.HERO_SCORE).copy(color = NexusLiveEdge)
            )
        }
        if (scoreB != null) {
            Text(
                text = scoreB.toString(),
                style = nexusTextStyle(NexusTypeRole.HERO_SCORE).copy(color = NexusLiveText),
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

/**
 * The live rail: used when more than one match is live. A hero would privilege
 * one match for no reason visible on screen, and plain rows would flatten the
 * fact that several things are happening at once.
 */
@Composable
fun NexusLiveRail(
    matches: List<MatchRowModel>,
    modifier: Modifier = Modifier,
    onOpen: (String) -> Unit,
) {
    androidx.compose.foundation.layout.BoxWithConstraints(modifier.fillMaxWidth()) {
    // Exactly two cards, and no third card's edge on screen.
    //
    // The gap after the second card is part of the scrollable content, not padding, so a
    // width of (width - 2 gutters - gap) / 2 left a 14dp slice of the third card against
    // the edge - which is what the frames showed. The arithmetic that works counts the
    // gap before the third card too: card one starts at the 24dp gutter, card two ends
    // 10dp short of the edge, and the third card begins exactly at the edge, so no pixel
    // of it is on screen. At 411dp that is 183.5dp cards.
    val gap = 10.dp
    val cardWidth = (maxWidth - NexusSpacing.gutter - gap * 2) / 2
    androidx.compose.foundation.lazy.LazyRow(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = NexusSpacing.gutter),
        horizontalArrangement = Arrangement.spacedBy(gap),
    ) {
        items(matches.size) { index ->
            val match = matches[index]
            Column(
                modifier = Modifier
                    // Computed above: two cards plus the gap plus both gutters are the
                    // whole width, so nothing partial is ever drawn at an edge.
                    .width(cardWidth)
                    .nexusSurface(shape = RoundedCornerShape(NexusRadius.card))
                    .clickable { onOpen(match.id) }
                    .padding(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // The same badge as everywhere else: solid fill, light label, a dot.
                    NexusLiveBadge()
                    Spacer(Modifier.weight(1f))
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
                }
                Spacer(Modifier.height(8.dp))
                // No crest badge here while there are no real crests: a grey square with
                // initials costs the name a third of a 168dp card and buys nothing. The
                // badge returns when a real crest does.
                // Two lines reserved for every team, always: both cards in the rail are
                // then the same height and the rows line up. The name is 14sp here so a
                // twelve-character word ("TORONTOTOKYO") fits the 114dp column on one
                // line and "Team" takes the second; the tag is only for a name that still
                // will not fit two lines.
                //
                // The crest sits in the card's own row: the same component as the list, so
                // a club shows its mark and a team with no logo shows the tile.
                Row(verticalAlignment = Alignment.CenterVertically) {
                    NexusCrestMark(
                        crest = match.crestA,
                        size = NexusSpacing.railCrest
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = displayTeamName(
                            match.nameA ?: match.codeA,
                            match.codeA,
                            maxChars = 26,
                            maxWordChars = 12
                        ),
                        style = nexusTextStyle(NexusTypeRole.ROW_NAME)
                            .copy(fontSize = 14.sp, lineHeight = 18.sp),
                        minLines = 2,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Box(Modifier.width(NexusSpacing.railScoreColumn)) {
                        Text(
                            text = match.scoreA?.toString() ?: "",
                            style = nexusTextStyle(NexusTypeRole.NUMERIC_ROW),
                            modifier = Modifier.align(Alignment.CenterEnd)
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                // The crest, in the card's own row: the same component as the list, so a
                // club shows its mark and a team with no logo shows the tile.
                Row(verticalAlignment = Alignment.CenterVertically) {
                    NexusCrestMark(
                        crest = match.crestB,
                        size = NexusSpacing.railCrest
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = displayTeamName(
                            match.nameB ?: match.codeB,
                            match.codeB,
                            maxChars = 26,
                            maxWordChars = 12
                        ),
                        style = nexusTextStyle(NexusTypeRole.ROW_NAME)
                            .copy(fontSize = 14.sp, lineHeight = 18.sp),
                        minLines = 2,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Box(Modifier.width(NexusSpacing.railScoreColumn)) {
                        Text(
                            text = match.scoreB?.toString() ?: "",
                            style = nexusTextStyle(NexusTypeRole.NUMERIC_ROW),
                            modifier = Modifier.align(Alignment.CenterEnd)
                        )
                    }
                }
            }
        }
    }
    }
}
