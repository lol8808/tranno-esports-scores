package com.example.ui.components

import androidx.compose.ui.draw.clip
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
import androidx.compose.material3.Text
import com.example.R
import androidx.compose.ui.res.stringResource
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.NexusAccent
import com.example.ui.theme.NexusCard
import com.example.ui.theme.NexusHairline
import com.example.ui.theme.NexusRadius
import com.example.ui.theme.NexusSpacing
import com.example.ui.theme.NexusSurfaceRaised
import com.example.ui.theme.NexusTextPrimary
import com.example.ui.theme.NexusTextSecondary
import com.example.ui.theme.NexusTextTertiary
import com.example.ui.theme.NexusTypeRole
import com.example.ui.theme.nexusTextStyle

// ---------------------------------------------------------------------------
// News.
//
// The rule that shapes this whole surface: an article is somebody else's work.
// We do not host it, we do not rewrite the headline, and we do not borrow the
// picture if the outlet's terms say not to. What we provide is the headline, the
// outlet, the time, and a way through to the article itself.
//
// Three consequences:
//   * the outlet is named on every item, in the row, not buried in credits;
//   * a feed that forbids hotlinking gets no image, and the item still looks
//     finished - the media slot holds the outlet's monogram, the same rule as a
//     team crest: a mark when we have one, a monogram when we do not, never a hole;
//   * a feed that gives no publish time says "Time not reported". We do not
//     print "just now" for something we did not timestamp.
//
// News is not a tab of its own in the data model: it is a list of articles, each
// tagged with a game when the feed says which game it is about.
// ---------------------------------------------------------------------------

/**
 * An outlet we take headlines from. `imageAllowed` is the feed's terms, not our
 * preference: false means we never render its images, even when the feed carries
 * one.
 */

object NexusOutlets {
    // Placeholder set: the research is still running, so these are shaped, not
    // sourced. Replacing them is one entry each, and nothing else changes.
    val exampleRss = NexusOutlet(
        id = "example-rss",
        name = "Example Esports",
        monogram = "EE",
        termsNote = "RSS, headline and link only",
        imageAllowed = true
    )
    val all: List<NexusOutlet> = listOf(exampleRss)
}


/**
 * One article in a list. Fixed height whether or not there is a picture, so the
 * list does not change rhythm as images load or as a feed drops them.
 */
@Composable
fun NexusArticleRow(
    article: NexusArticle,
    onOpen: (String) -> Unit,
    modifier: Modifier = Modifier,
    ageLabel: String? = null,
) {
    // The date lives on the article. When the source truly sends none the row says so,
    // so the separator always points at a fact.
    val context = androidx.compose.ui.platform.LocalContext.current
    val stamp = ageLabel
        ?: article.publishedAtMillis?.let {
            ageText(context.resources, it, System.currentTimeMillis())
        }
        ?: stringResource(R.string.news_time_not_reported)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(NexusSpacing.articleRowHeight)
            .clickable(role = Role.Button) { onOpen(article.url) }
            .padding(horizontal = NexusSpacing.rowPadding, vertical = NexusSpacing.innerGap),
        // The tile is first in the row, so in Arabic it sits at the leading edge - the
        // right - without anything being mirrored by hand.
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // One slot, two honest things in it. A licensed photo when the feed supplies one;
        // otherwise the outlet's own mark, which identifies the source and gives the row
        // its structure. A letter tile must never stand in for a photo - that is a fake -
        // but an outlet mark is not pretending to be one.
        if (article.imageUrl != null && article.outlet.imageAllowed) {
            coil.compose.AsyncImage(
                model = article.imageUrl,
                contentDescription = null,
                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                modifier = Modifier
                    .size(NexusSpacing.outletTile)
                    .clip(RoundedCornerShape(NexusSpacing.outletTile * 0.26f))
            )
        } else {
            OutletTile(name = article.outlet.name)
        }
        Spacer(Modifier.width(NexusSpacing.innerGap))
        Column(Modifier.weight(1f)) {
            Text(
                text = article.headline,
                style = nexusTextStyle(NexusTypeRole.ROW_NAME),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stamp,
                    style = nexusTextStyle(NexusTypeRole.LABEL).copy(color = NexusTextTertiary),
                    maxLines = 1
                )
                // A drawn 3dp dot, never a middot character: the Arabic font does not
                // carry a middot, and a missing glyph in the middle of a line is worse
                // than no separator at all.
                Box(
                    Modifier
                        .padding(horizontal = 6.dp)
                        .size(3.dp)
                        .background(NexusTextTertiary, CircleShape)
                )
                Text(
                    text = article.outlet.name,
                    style = nexusTextStyle(NexusTypeRole.LABEL).copy(color = NexusTextSecondary),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (article.outlet.attribution != null) {
                Text(
                    text = article.outlet.attribution,
                    style = nexusTextStyle(NexusTypeRole.LABEL).copy(color = NexusTextTertiary),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * The outlet's mark: a 76dp tile carrying the outlet's own letters, derived from its
 * name (outletMark: "Valve" -> V, "Esports Insider" -> EI). It is the same mark as a
 * team crest tile, at news size, and it is a legitimate mark rather than a missing
 * image: an article with no photo is a text row with a source mark on it.
 */
@Composable
private fun OutletTile(name: String) {
    NexusMonogram(
        text = outletMark(name),
        size = NexusSpacing.outletTile
    )
}


/**
 * A news block: a heading, three items, and a way into the full feed. Used on
 * Now, under the day's fixtures, and on a game's page for that game's news.
 */
@Composable
fun NexusNewsSection(
    articles: List<NexusArticle>,
    onOpenArticle: (String) -> Unit,
    onSeeAll: () -> Unit,
    modifier: Modifier = Modifier,
    title: String = "Latest",
    maxItems: Int = 3,
) {
    if (articles.isEmpty()) return
    Column(modifier.fillMaxWidth().padding(top = NexusSpacing.groupGap)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = NexusSpacing.gutter, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = nexusTextStyle(NexusTypeRole.SECTION).copy(color = NexusTextTertiary),
                modifier = Modifier.weight(1f)
            )
            Text(
                text = stringResource(R.string.news_see_all),
                style = nexusTextStyle(NexusTypeRole.LABEL).copy(color = NexusAccent),
                modifier = Modifier.clickable(role = Role.Button, onClick = onSeeAll)
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = NexusSpacing.gutter)
                .nexusSurface(shape = RoundedCornerShape(NexusRadius.card), color = NexusCard)
        ) {
            articles.take(maxItems).forEachIndexed { index, article ->
                NexusArticleRow(article = article, onOpen = onOpenArticle)
                if (index < minOf(articles.size, maxItems) - 1) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = NexusSpacing.cardGap)
                            .height(NexusSpacing.hairline)
                            .background(NexusHairline)
                    )
                }
            }
        }
    }
}

/**
 * The full feed: one list, newest first, mixed across games unless a game filter
 * is set. A game's own news is the same list with the filter applied, so there is
 * one renderer and no second definition of what an article looks like.
 */
@Composable
fun NexusNewsFeed(
    articles: List<NexusArticle>,
    onOpenArticle: (String) -> Unit,
    modifier: Modifier = Modifier,
    gameFilter: com.example.model.GameRecord? = null,
) {
    val shown = if (gameFilter == null) articles else articles.filter { it.game == gameFilter }
    Column(modifier.fillMaxWidth().padding(horizontal = NexusSpacing.gutter)) {
        if (shown.isEmpty()) {
            Text(
                text = stringResource(R.string.news_none_for_game),
                style = nexusTextStyle(NexusTypeRole.BODY),
                modifier = Modifier.padding(vertical = 24.dp)
            )
            return@Column
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .nexusSurface(shape = RoundedCornerShape(NexusRadius.card), color = NexusCard)
        ) {
            shown.forEachIndexed { index, article ->
                NexusArticleRow(article = article, onOpen = onOpenArticle)
                if (index < shown.lastIndex) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = NexusSpacing.cardGap)
                            .height(NexusSpacing.hairline)
                            .background(NexusHairline)
                    )
                }
            }
        }
    }
}

/**
 * The news block for the credits page. An outlet we take headlines from is a
 * source, and it is credited with its terms in the same place as the data
 * sources - one page, not two.
 */
@Composable
fun NexusNewsSourcesBlock(modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth()) {
        NexusSectionHeading(title = stringResource(R.string.credits_news_sources))
        NexusOutlets.all.forEach { outlet ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(text = outlet.name, style = nexusTextStyle(NexusTypeRole.CARD_TITLE))
                    Text(
                        text = outlet.termsNote,
                        style = nexusTextStyle(NexusTypeRole.LABEL),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(if (outlet.imageAllowed) R.string.credits_images else R.string.credits_text_only),
                    style = nexusTextStyle(NexusTypeRole.LABEL).copy(color = NexusAccent),
                    modifier = Modifier
                        .background(NexusSurfaceRaised, RoundedCornerShape(6.dp))
                        .padding(horizontal = 6.dp, vertical = 3.dp)
                )
            }
        }
        Text(
            text = stringResource(R.string.credits_news_note),
            style = nexusTextStyle(NexusTypeRole.LABEL).copy(color = NexusTextTertiary),
            modifier = Modifier.padding(top = 8.dp, bottom = NexusSpacing.navBarHeight)
        )
    }
}
