package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.i18n.NexusFormat
import com.example.ui.theme.NexusAccent
import com.example.ui.theme.NexusCard
import com.example.ui.theme.NexusRadius
import com.example.ui.theme.NexusSpacing
import com.example.ui.theme.NexusTextPrimary
import com.example.ui.theme.NexusTextSecondary
import com.example.ui.theme.NexusTextTertiary
import com.example.ui.theme.NexusTypeRole
import com.example.ui.theme.nexusTextStyle

// ---------------------------------------------------------------------------
// Absence language.
//
// The app never invents a value. These five states are the whole vocabulary,
// and each one is a different SHAPE, not a different tint, because tone alone
// fails at a glance and for low-vision users:
//
//   KNOWN           digits          #F1F5F9, tabular. A reported 0 is data.
//   NOT_REPORTED    em dash "—"     #94A3B8. The slot exists, no value yet.
//   NOT_APPLICABLE  the same em dash, captioned "not applicable". One mark,
//                   one meaning: dash versus "n/a" encoded a data-model
//                   distinction no reader has.
//   SOURCE_FAILED   cloud-off glyph #64748B. We do not know, because a source failed.
//   DEMO            digits on a tinted band, with DEMO inside the slot. A
//                   dashed hairline was too weak to carry the trust story.
//
// Rule that matters most: "we do not know" is a hollow slot with no frame;
// "this is a demo" is a filled slot inside a dashed frame. They must never
// look alike.
//
// Colour is not used for absence at all. Red is LIVE, gold is following,
// magenta is clutch, cyan is interaction. Absence is neutral, always.
// ---------------------------------------------------------------------------

val NexusAbsenceInkUnknown = Color(0xFF94A3B8)
val NexusAbsenceInkNotApplicable = Color(0xFF64748B)
val NexusAbsenceSurface = Color(0xFF101725)
val NexusAbsenceLine = Color(0xFF3E4A5F)

enum class ValueState {
    KNOWN,
    NOT_REPORTED,
    NOT_APPLICABLE,
    SOURCE_FAILED,
    DEMO
}

/** Dashed 1dp outline used for failed sources and demo frames. */
fun Modifier.nexusDashedBorder(
    color: Color = NexusAbsenceLine,
    radius: Dp = 12.dp,
    width: Dp = 1.dp,
    dash: Float = 6f
): Modifier = drawBehind {
    drawRoundRect(
        color = color,
        topLeft = Offset.Zero,
        size = Size(size.width, size.height),
        cornerRadius = CornerRadius(radius.toPx()),
        style = Stroke(
            width = width.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash), 0f)
        )
    )
}

/**
 * One value slot. Pass the value and its state; the composable decides the
 * treatment, so no screen can invent its own dash.
 *
 * @param value the text to show for [ValueState.KNOWN] and [ValueState.DEMO]
 * @param style the surrounding role's style, so a dash keeps the metrics of a score
 * @param slotMinWidth reserved width, so a row does not reflow when data lands
 */
@Composable
fun NexusValue(
    state: ValueState,
    value: String?,
    modifier: Modifier = Modifier,
    style: TextStyle = nexusTextStyle(NexusTypeRole.NUMERIC),
    slotMinWidth: Dp = 48.dp,
    unknownCaption: String? = null,
) {
    // The slot keeps the surrounding role's metrics. Measured through LocalDensity so
    // it follows the user's font scale instead of clipping the dash at 1.5x, with a
    // fallback for a style whose line height is unspecified.
    val density = LocalDensity.current
    val slotHeight = if (style.lineHeight.isSpecified) {
        with(density) { style.lineHeight.toDp() } + 6.dp
    } else {
        20.dp
    }
    val simulatedDescription = stringResource(R.string.a11y_simulated_value, value.orEmpty())
    val notReportedDescription = stringResource(R.string.a11y_not_reported)
    val notApplicableDescription = stringResource(R.string.a11y_not_applicable)
    val sourceUnavailableDescription = stringResource(R.string.a11y_source_unavailable)
    Box(
        modifier = modifier.height(slotHeight),
        contentAlignment = Alignment.CenterStart
    ) {
        when (state) {
            ValueState.KNOWN -> Text(
                text = value.orEmpty(),
                style = style.copy(color = NexusTextPrimary),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            // DEMO marks the value itself, not just the frame around it.
            ValueState.DEMO -> Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .background(Color(0xFF1B2130), RoundedCornerShape(6.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
                    .semantics { contentDescription = simulatedDescription }
            ) {
                Text(
                    text = stringResource(R.string.badge_demo),
                    style = nexusTextStyle(NexusTypeRole.LABEL).copy(
                        color = NexusAbsenceInkUnknown,
                        fontWeight = FontWeight.Bold
                    )
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = value.orEmpty(),
                    style = style.copy(color = NexusTextPrimary),
                    maxLines = 1
                )
            }

            ValueState.NOT_REPORTED -> Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .width(slotMinWidth)
                    .semantics { contentDescription = notReportedDescription }
            ) {
                Text(
                    text = stringResource(R.string.dash_placeholder),
                    style = style.copy(color = NexusAbsenceInkUnknown),
                    maxLines = 1
                )
            }

            // Folded into the unknown mark: same dash, different caption.
            ValueState.NOT_APPLICABLE -> Text(
                text = stringResource(R.string.dash_placeholder),
                style = style.copy(color = NexusAbsenceInkUnknown),
                modifier = Modifier.semantics { contentDescription = notApplicableDescription }
            )

            ValueState.SOURCE_FAILED -> Icon(
                imageVector = NexusIcons.cloudOff,
                contentDescription = sourceUnavailableDescription,
                tint = NexusAbsenceInkNotApplicable,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

/**
 * A whole row whose value is absent. The row keeps its identity (crest, name);
 * only the value column changes, and the row stops being tappable when there
 * is nothing to open.
 */
@Composable
fun NexusAbsenceRow(
    title: String,
    state: ValueState,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    value: String? = null,
    onClick: (() -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(64.dp)
            .padding(horizontal = NexusSpacing.gutter),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(text = title, style = nexusTextStyle(NexusTypeRole.CARD_TITLE), maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) {
                Text(text = subtitle, style = nexusTextStyle(NexusTypeRole.BODY), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        NexusValue(state = state, value = value)
    }
}

/**
 * A card whose source failed. The header stays, the body is replaced by a
 * dashed block naming the source and offering one action.
 */
@Composable
fun NexusSourceFailureCard(
    sourceName: String,
    modifier: Modifier = Modifier,
    lastGoodAt: String? = null,
    sentence: String? = null,
    onRetry: () -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(NexusCard, RoundedCornerShape(NexusRadius.card))
            .nexusDashedBorder(radius = NexusRadius.card)
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = NexusIcons.cloudOff,
                contentDescription = null,
                tint = NexusAbsenceInkNotApplicable,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.source_failed, NexusFormat.latin(sourceName)),
                    style = nexusTextStyle(NexusTypeRole.CARD_TITLE).copy(color = NexusAbsenceInkUnknown)
                )
                if (lastGoodAt != null) {
                    Text(
                        text = stringResource(R.string.freshness_last_good, lastGoodAt),
                        style = nexusTextStyle(NexusTypeRole.LABEL)
                    )
                }
                if (sentence != null) {
                    Text(
                        text = sentence,
                        style = nexusTextStyle(NexusTypeRole.BODY)
                    )
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        TextButton(onClick = onRetry) {
            Text(
                text = stringResource(R.string.action_retry),
                color = NexusAccent,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

/**
 * Screen-level banner for when every source failed and the app is showing
 * bundled data. Sits under the top bar, states the time of the data, and
 * carries one action. Not dismissible: it disappears when the data is fresh.
 */
@Composable
fun NexusBundledDataBanner(
    staleSince: String,
    failedCount: Int,
    onDetails: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(NexusAbsenceSurface)
            .nexusDashedBorder(radius = 0.dp, dash = 4f)
            .padding(horizontal = NexusSpacing.gutter, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = Icons.Filled.Info,
            contentDescription = null,
            tint = NexusAbsenceInkNotApplicable,
            modifier = Modifier.size(16.dp)
        )
        val separator = stringResource(R.string.meta_separator)
        Text(
            text = stringResource(R.string.freshness_saved_from, staleSince) + separator +
                pluralStringResource(
                    R.plurals.sources_unavailable,
                    failedCount,
                    NexusFormat.count(failedCount.toLong())
                ),
            style = nexusTextStyle(NexusTypeRole.BODY),
            modifier = Modifier.weight(1f)
        )
        TextButton(onClick = onDetails) {
            Text(
                text = stringResource(R.string.action_details),
                color = NexusAccent,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

/**
 * Marks simulated content. One per cluster, never per number. Demo numbers
 * stay full brightness; only the frame and this tag say they are not real.
 */
@Composable
fun NexusDemoTag(
    label: String = "DEMO",
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .nexusDashedBorder(radius = 999.dp, dash = 3f)
            .padding(horizontal = 8.dp, vertical = 2.dp)
    ) {
        Text(
            text = label,
            style = nexusTextStyle(NexusTypeRole.LABEL).copy(
                color = NexusAbsenceInkUnknown,
                fontWeight = FontWeight.Bold
            )
        )
    }
}
