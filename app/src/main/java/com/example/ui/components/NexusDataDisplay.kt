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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.i18n.NexusFormat
import com.example.model.FormResult
import com.example.ui.theme.NexusAccent
import com.example.ui.theme.NexusCard
import com.example.ui.theme.NexusRadius
import com.example.ui.theme.NexusSpacing
import com.example.ui.theme.NexusTextPrimary
import com.example.ui.theme.NexusTextSecondary
import com.example.ui.theme.NexusTextTertiary
import com.example.ui.theme.NexusTypeRole
import com.example.ui.theme.nexusTextStyle
import com.example.ui.theme.NexusLive

// ---------------------------------------------------------------------------
// Data display: form, head to head, stats, staleness, search.
//
// Shared rule with the absence language: never show a number the data does not
// support. "0 meetings" and "we have no record of meetings" are different
// statements and get different shapes.
// ---------------------------------------------------------------------------

val NexusFormWinBg = Color(0xFF0E2A33)
val NexusFormLossBg = Color(0xFF2B1220)
val NexusFormDrawBg = Color(0xFF182238)


/**
 * Last N results, oldest left. 20dp squares, 6dp radius, 4dp gaps.
 * UNKNOWN is a hollow dashed square with no letter: it is not a loss.
 */
@Composable
fun NexusFormStrip(
    form: List<FormResult>,
    modifier: Modifier = Modifier,
    maxItems: Int = 5,
) {
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        form.takeLast(maxItems).forEach { r ->
            val bg = when (r) {
                FormResult.WIN -> NexusFormWinBg
                FormResult.LOSS -> NexusFormLossBg
                FormResult.DRAW -> NexusFormDrawBg
                FormResult.UNKNOWN -> Color.Transparent
            }
            val ink = when (r) {
                FormResult.WIN -> NexusAccent
                FormResult.LOSS -> NexusLive
                FormResult.DRAW -> NexusTextSecondary
                FormResult.UNKNOWN -> NexusTextTertiary
            }
            // The badge letter is the same in both languages by design (a form strip is
            // scanned, not read), so it stays a single letter; the words behind it for
            // screen readers are resources.
            val label = when (r) {
                FormResult.WIN -> "W"
                FormResult.LOSS -> "L"
                FormResult.DRAW -> "D"
                FormResult.UNKNOWN -> ""
            }
            val winLabel = stringResource(R.string.a11y_form_win)
            val lossLabel = stringResource(R.string.a11y_form_loss)
            val drawLabel = stringResource(R.string.a11y_form_draw)
            val unknownLabel = stringResource(R.string.a11y_form_unknown)
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .then(
                        if (r == FormResult.UNKNOWN) {
                            Modifier.nexusDashedBorder(color = NexusAbsenceLine, radius = 6.dp, dash = 3f)
                        } else {
                            Modifier.background(bg, RoundedCornerShape(6.dp))
                        }
                    )
                    .semantics {
                        contentDescription = when (r) {
                            FormResult.WIN -> winLabel
                            FormResult.LOSS -> lossLabel
                            FormResult.DRAW -> drawLabel
                            FormResult.UNKNOWN -> unknownLabel
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                if (label.isNotEmpty()) {
                    Text(
                        text = label,
                        style = nexusTextStyle(NexusTypeRole.LABEL).copy(
                            color = ink,
                            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
                        )
                    )
                }
            }
        }
    }
}

data class H2HTeam(
    val name: String,
    val code: String,
    val wins: Int,
    val losses: Int,
)

data class H2HMeeting(
    val dateLabel: String,
    val scoreLabel: String,
    val eventLabel: String,
    val winnerCode: String?,
    /** The match id, so a row can open the match it shows. Null means the row is
     *  not tappable: a row that looks tappable and does nothing is worse than a
     *  row that plainly does not. */
    val id: String? = null,
)

/**
 * Two team blocks and a record. When there is no history the record is not
 * shown as 0-0; the block says "First meeting" instead, because 0-0 implies a
 * played series that ended level.
 */
@Composable
fun NexusHeadToHead(
    left: H2HTeam,
    right: H2HTeam,
    meetings: List<H2HMeeting>,
    modifier: Modifier = Modifier,
    onOpenMeeting: ((H2HMeeting) -> Unit)? = null,
    /** Optional: a team name here is the same team the sheet describes. */
    onOpenTeam: ((String) -> Unit)? = null,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = NexusSpacing.gutter),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TeamBlock(left, Alignment.Start, Modifier.weight(1f), onOpenTeam)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (meetings.isEmpty()) {
                    Text(
                        text = stringResource(R.string.first_meeting),
                        style = nexusTextStyle(NexusTypeRole.LABEL).copy(color = NexusTextTertiary)
                    )
                } else {
                    Text(
                        // A win tally is a score pair: pinned LTR so the left team's
                        // number does not swap sides in an Arabic layout.
                        text = stringResource(
                            R.string.score_pair,
                            NexusFormat.count(left.wins.toLong()),
                            NexusFormat.count(right.wins.toLong())
                        ),
                        style = nexusTextStyle(NexusTypeRole.DISPLAY).copy(
                            textDirection = androidx.compose.ui.text.style.TextDirection.Ltr
                        )
                    )
                    Text(
                        text = pluralStringResource(
                            R.plurals.across_meetings,
                            meetings.size,
                            NexusFormat.count(meetings.size.toLong())
                        ),
                        style = nexusTextStyle(NexusTypeRole.LABEL)
                    )
                }
            }
            TeamBlock(right, Alignment.End, Modifier.weight(1f), onOpenTeam)
        }

        if (meetings.isEmpty()) {
            NexusNoHistory(
                title = stringResource(R.string.h2h_no_history_title),
                body = stringResource(R.string.h2h_no_history_body),
                modifier = Modifier.padding(top = 16.dp, start = NexusSpacing.gutter, end = NexusSpacing.gutter)
            )
        } else {
            Spacer(Modifier.height(8.dp))
            meetings.forEach { m ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (onOpenMeeting != null && m.id != null) {
                                Modifier.clickable { onOpenMeeting(m) }
                            } else {
                                Modifier
                            }
                        )
                        .padding(horizontal = NexusSpacing.gutter, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = m.dateLabel,
                        style = nexusTextStyle(NexusTypeRole.LABEL),
                        modifier = Modifier.width(56.dp)
                    )
                    Text(
                        text = m.scoreLabel,
                        style = nexusTextStyle(NexusTypeRole.CARD_TITLE),
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = m.eventLabel,
                        style = nexusTextStyle(NexusTypeRole.BODY),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun TeamBlock(
    team: H2HTeam,
    align: Alignment.Horizontal,
    modifier: Modifier,
    onOpenTeam: ((String) -> Unit)? = null,
) {
    Column(
        modifier = if (onOpenTeam != null) {
            modifier.clickable { onOpenTeam(team.code) }
        } else {
            modifier
        },
        horizontalAlignment = if (align == Alignment.Start) Alignment.Start else Alignment.End
    ) {
        Text(text = NexusFormat.latin(team.code), style = nexusTextStyle(NexusTypeRole.LABEL))
        Spacer(Modifier.height(2.dp))
        Text(
            text = NexusFormat.latin(team.name),
            style = nexusTextStyle(NexusTypeRole.CARD_TITLE),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** Hollow block: dashed frame, no numbers. Used for every "we have nothing" state. */
@Composable
fun NexusNoHistory(
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .nexusDashedBorder(color = NexusAbsenceLine, radius = NexusRadius.card)
            .padding(16.dp)
    ) {
        Text(text = title, style = nexusTextStyle(NexusTypeRole.CARD_TITLE).copy(color = NexusAbsenceInkUnknown))
        Spacer(Modifier.height(4.dp))
        Text(text = body, style = nexusTextStyle(NexusTypeRole.BODY))
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = onAction) {
                Text(
                    text = actionLabel,
                    color = NexusAccent,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

/**
 * One stat with its label. Pass a state so a missing stat cannot be faked with
 * a zero: KNOWN renders the value, anything else renders the absence shape.
 */
@Composable
fun NexusStatCell(
    label: String,
    value: String?,
    state: ValueState,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Text(text = label.uppercase(), style = nexusTextStyle(NexusTypeRole.LABEL))
        Spacer(Modifier.height(2.dp))
        NexusValue(
            state = state,
            value = value,
            style = nexusTextStyle(NexusTypeRole.NUMERIC)
        )
    }
}

/**
 * Freshness line. Quiet row, no card. Shows age, and a refresh action once the
 * data is older than the freshness window. Not an error state: stale data is
 * still data, so nothing turns red and nothing is hidden.
 */
@Composable
fun NexusStaleLine(
    updatedLabel: String,
    isStale: Boolean,
    modifier: Modifier = Modifier,
    onRefresh: (() -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = NexusSpacing.gutter, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = if (isStale) {
                stringResource(R.string.freshness_saved_from, updatedLabel)
            } else {
                stringResource(R.string.freshness_updated, updatedLabel)
            },
            style = nexusTextStyle(NexusTypeRole.BODY),
            modifier = Modifier.weight(1f)
        )
        if (isStale && onRefresh != null) {
            TextButton(onClick = onRefresh) {
                Text(
                    text = stringResource(R.string.action_refresh),
                    color = NexusAccent,
                    fontSize = 13.sp,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold
                )
            }
        }
    }
}

/**
 * Search field: 44dp, filled #182238, no outline, 12dp radius. It sits under
 * the top bar and does not become a card; the results below it are quiet rows.
 */
@Composable
fun NexusSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "Search teams, players, matches",
    onClear: () -> Unit = {},
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = NexusSpacing.gutter)
            .height(44.dp)
            .background(Color(0xFF182238), RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Filled.Search,
            contentDescription = null,
            tint = NexusTextTertiary,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(10.dp))
        Box(Modifier.weight(1f)) {
            if (query.isEmpty()) {
                Text(text = placeholder, style = nexusTextStyle(NexusTypeRole.BODY))
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = nexusTextStyle(NexusTypeRole.CARD_TITLE).copy(color = NexusTextPrimary),
                cursorBrush = SolidColor(NexusAccent),
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (query.isNotEmpty()) {
            IconButton(onClick = onClear, modifier = Modifier.size(24.dp)) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "Clear search",
                    tint = NexusTextTertiary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

enum class SearchResultKind { TEAM, PLAYER, MATCH, EVENT, TOURNAMENT }

/**
 * One search result: 64dp quiet row with a kind kicker. The kicker is what
 * keeps a mixed result list readable without a section per type.
 */
@Composable
fun NexusSearchResultRow(
    kind: SearchResultKind,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = NexusSpacing.gutter, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = kind.name.replace('_', ' '),
                style = nexusTextStyle(NexusTypeRole.LABEL)
            )
            Text(
                text = title,
                style = nexusTextStyle(NexusTypeRole.CARD_TITLE),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            text = subtitle,
            style = nexusTextStyle(NexusTypeRole.BODY),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
