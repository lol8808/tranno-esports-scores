package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.model.Team
import com.example.ui.theme.NexusSurfaceRaised
import com.example.ui.theme.NexusTextSecondary
import com.example.ui.theme.NexusTypeRole
import com.example.ui.theme.nexusTextStyle

/**
 * A team's mark, in a fixed square that never changes size.
 *
 * Two rules, both from the row v2 design:
 *
 *  - **Never a blank space.** The source's logo when there is one, the monogram when
 *    there is not. Most feeds give no logo for most teams, so the monogram is the normal
 *    case and has to look finished: one surface, one hairline, one letter colour. It is
 *    never tinted per team, because a colour per team invents a brand identity for an
 *    organisation we know nothing about and turns a list of missing logos into a rainbow.
 *  - **A logo never costs smoothness.** The image loads asynchronously through Coil's
 *    memory and disk cache, the monogram is drawn underneath from the first frame, and
 *    the badge is a fixed size, so a row cannot resize when an image arrives. A slow or
 *    failed image leaves the monogram in place and never delays the text beside it.
 */
@Composable
fun NexusTeamBadge(
    team: Team,
    modifier: Modifier = Modifier,
    size: Dp = 20.dp
) {
    val shape = RoundedCornerShape(4.dp)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(NexusSurfaceRaised)
            .border(0.5.dp, NexusTextSecondary.copy(alpha = 0.25f), shape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = monogramFor(team),
            style = nexusTextStyle(NexusTypeRole.CREST_MONOGRAM).copy(color = NexusTextSecondary),
            textAlign = TextAlign.Center
        )
        if (team.logoUrl.isNotBlank()) {
            AsyncImage(
                model = team.logoUrl,
                contentDescription = team.name,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}
