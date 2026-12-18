package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.NexusAccent
import com.example.ui.theme.NexusCard
import com.example.ui.theme.NexusElevation
import com.example.ui.theme.NexusRadius
import com.example.ui.theme.NexusShadow
import com.example.ui.theme.NexusSpacing

// ---------------------------------------------------------------------------
// Surfaces and depth.
//
// The modern pass in one idea: depth comes from tone steps plus a soft shadow,
// and hairlines are for row separators only. A hairline around every element is
// what made the board read as flat near-black - it draws the boundary without
// giving the element any height.
//
// Three levels, no more: the screen, a card, a sheet. A card is the only thing
// most screens use, and it is one visible step above the background, so a group
// of rows reads as an object sitting on the screen rather than as a region of it.
// ---------------------------------------------------------------------------

/**
 * A raised surface: soft shadow, clipped, filled. The 1dp top highlight is what
 * makes the edge read on a dark theme - a shadow alone is invisible against a
 * near-black background.
 */
fun Modifier.nexusSurface(
    shape: Shape = RoundedCornerShape(NexusRadius.card),
    color: Color = NexusCard,
    elevation: Dp = NexusElevation.card,
    accentEdge: Boolean = false,
): Modifier = this
    .shadow(
        elevation = elevation,
        shape = shape,
        clip = false,
        ambientColor = NexusShadow,
        spotColor = NexusShadow
    )
    .clip(shape)
    .background(color)
    .then(
        // The accent edge is a border, not a wash: a tint over a whole card
        // changes its tone, and tone is what tells a card from a sheet.
        if (accentEdge) Modifier.border(1.dp, NexusAccent.copy(alpha = 0.35f), shape) else Modifier
    )

/**
 * A competition group as one object: its header, then its rows, inside a single
 * rounded surface. This is the change that gives the board layers - a group is a
 * card on the screen, not a band in a list of bands.
 *
 * Rows are not separately elevated and carry no outer hairline; the only lines
 * inside are the separators between rows.
 */
@Composable
fun NexusGroupSurface(
    modifier: Modifier = Modifier,
    accentEdge: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = NexusSpacing.gutter)
            .nexusSurface(accentEdge = accentEdge)
    ) {
        content()
    }
}

/**
 * The featured live match. The one element allowed an accent edge: it is the
 * subject of the screen, so the accent has somewhere to land instead of being
 * spread across every section marker.
 */
@Composable
fun NexusFeatureSurface(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .nexusSurface(
                shape = RoundedCornerShape(NexusRadius.card),
                color = NexusCard,
                elevation = NexusElevation.card,
                accentEdge = true
            )
    ) {
        content()
    }
}
