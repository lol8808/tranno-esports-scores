package com.example.ui.i18n

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.ui.theme.NexusSpacing

// ---------------------------------------------------------------------------
// Direction and the geometry that depends on language.
//
// The rule: the structure mirrors, the meaning does not. In RTL the row's
// leading edge is the right, so the state column moves right and the score
// column moves left - the score keeps its ROLE (the trailing, fixed-width number
// column), not its absolute side.
//
// What does not mirror: scores, clocks, team codes, source names (Latin, LTR
// runs), the search and play icons, and the bracket, which encodes time order and
// stays LTR in both languages.
//
// Row height is language-dependent on purpose: two CARD_TITLE lines plus a LABEL
// line do not fit 56dp in Arabic at font scale 1.0. 64dp base in Arabic, 56dp in
// English, both still multiplied by the user's font scale.
// ---------------------------------------------------------------------------

val LocalIsRtl = compositionLocalOf { false }

@Composable
@ReadOnlyComposable
fun nexusLayoutDirection(): LayoutDirection =
    if (NexusFormat.rememberIsRtl()) LayoutDirection.Rtl else LayoutDirection.Ltr

/** 56dp in English, 64dp in Arabic, scaled by the user's font scale (capped 1.5x). */
@Composable
fun nexusRowHeight(): Dp {
    val isRtl = NexusFormat.rememberIsRtl()
    val scale = LocalDensity.current.fontScale.coerceAtMost(1.5f)
    val base = if (isRtl) 68.dp else NexusSpacing.rowHeight
    return base * scale
}

/** Arabic leading: +18% line height for BODY and LABEL. Sizes do not change. */
@Composable
@ReadOnlyComposable
fun nexusLineHeightScale(): Float =
    if (NexusFormat.rememberIsRtl()) 1.18f else 1f

/**
 * A Latin run that must not be reordered by the paragraph direction: team codes,
 * scores, clocks, source names. Pair with TextDirection.Ltr on the Text.
 */
fun latinRun(text: String): String = NexusText.latin(text)
