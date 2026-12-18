package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.NexusBackground
import com.example.ui.theme.NexusSpacing
import com.example.ui.theme.NexusTextSecondary
import com.example.ui.theme.NexusTypeRole
import com.example.ui.theme.nexusTextStyle

/**
 * News, as a destination.
 *
 * The screen exists before the feed does, and says so. Nothing is written here until a
 * source is connected: an empty news page that admits it is empty is the honest state,
 * and a placeholder headline would be exactly the invented data this rebuild exists to
 * remove.
 */
@Composable
fun NexusNewsScreen(
    modifier: Modifier = Modifier,
    articles: List<com.example.ui.components.NexusArticle> = emptyList(),
    onOpenArticle: (String) -> Unit = {},
    /** Feeds that did not answer, so an empty screen never hides a failure. */
    failedSources: List<String> = emptyList()
) {
    Column(modifier.fillMaxSize().background(NexusBackground)) {
        Text(
            text = stringResource(R.string.news_title),
            style = nexusTextStyle(NexusTypeRole.SCREEN_TITLE),
            modifier = Modifier.padding(
                start = NexusSpacing.gutter,
                end = NexusSpacing.gutter,
                top = NexusSpacing.sectionGap,
                bottom = 2.dp
            )
        )
        // The subtitle says what the feed is: one list, every game. The filter chips
        // the mockup shows are deliberately absent until an article's game is something
        // we can trust for most items - a chip that opens an empty list is worse than
        // no chip.
        Text(
            text = stringResource(R.string.news_subtitle),
            style = nexusTextStyle(NexusTypeRole.LABEL).copy(color = NexusTextSecondary),
            modifier = Modifier.padding(
                start = NexusSpacing.gutter,
                end = NexusSpacing.gutter,
                bottom = NexusSpacing.cardGap
            )
        )
        if (articles.isEmpty() && failedSources.isNotEmpty()) {
            Text(
                text = stringResource(
                    R.string.news_failed,
                    com.example.ui.i18n.NexusFormat.latin(failedSources.joinToString(", "))
                ),
                style = nexusTextStyle(NexusTypeRole.BODY).copy(color = NexusTextSecondary),
                modifier = Modifier.padding(horizontal = NexusSpacing.gutter)
            )
        } else if (articles.isEmpty()) {
            Text(
                text = stringResource(R.string.news_empty),
                style = nexusTextStyle(NexusTypeRole.BODY).copy(color = NexusTextSecondary),
                modifier = Modifier.padding(horizontal = NexusSpacing.gutter)
            )
        } else {
            // One card, rows inside it at 96dp, a hairline between. The section heading
            // belongs to Now, not to the destination that is the whole feed.
            com.example.ui.components.NexusNewsFeed(
                articles = articles,
                onOpenArticle = onOpenArticle,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}
