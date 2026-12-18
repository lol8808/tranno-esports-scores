package com.example.data.news

import com.example.ui.components.NexusArticle
import com.example.ui.components.NexusOutlet
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * Esports Insider's RSS feed, for the games whose publishers forbid reproduction.
 *
 * What this row is allowed to show is the whole design: headline, the outlet's name, the
 * item's timestamp, and a link out. No summary, no image, no scraped paragraph - the feed
 * carries no images anyway, so there is no image slot to leave empty.
 *
 * The game is never guessed from a headline. An item that does not name its game stays in
 * the mixed Latest list, which is the only place it can honestly be.
 */
class EsportsInsiderSource(
    private val client: OkHttpClient = OkHttpClient(),
    private val clock: () -> Long = System::currentTimeMillis,
    override val cacheMillis: Long = 3_600_000L
) : NewsSource {

    override val id = SOURCE_ID
    override val displayName = "Esports Insider"

    private data class Cached(val fetchedAtMillis: Long, val articles: List<NexusArticle>)
    private var cache: Cached? = null

    override suspend fun articles(nowMillis: Long): NewsOutcome = withContext(Dispatchers.IO) {
        val now = clock()
        cache?.takeIf { now - it.fetchedAtMillis < cacheMillis }?.let {
            return@withContext NewsOutcome.Loaded(it.articles, fromCache = true)
        }
        val xml = try {
            val request = Request.Builder()
                .url(FEED_URL)
                .header("User-Agent", USER_AGENT)
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext NewsOutcome.Failed("Esports Insider answered ${response.code}")
                }
                response.body?.string().orEmpty()
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            return@withContext NewsOutcome.Failed(error.message ?: "Esports Insider did not answer")
        }

        val articles = parseFeed(xml)
        if (articles.isEmpty()) {
            // A feed that parses to nothing is a feed whose shape changed, not a quiet
            // news day, and saying so is the difference between a broken adapter and calm.
            return@withContext NewsOutcome.Failed("Esports Insider's feed had no readable items")
        }
        cache = Cached(now, articles)
        NewsOutcome.Loaded(articles)
    }

    companion object {
        const val SOURCE_ID = "esports-insider"
        const val FEED_URL = "https://esportsinsider.com/feed"
        private const val USER_AGENT = "NexusScores/1.0 (Android esports score app)"

        val OUTLET = NexusOutlet(
            id = "esports-insider",
            name = "Esports Insider",
            monogram = "EI",
            termsNote = "Headline and link only; text is not reproduced",
            imageAllowed = false
        )

        private val ITEM = Regex("<item>(.*?)</item>", RegexOption.DOT_MATCHES_ALL)
        private val TITLE = Regex("<title>(?:<!\\[CDATA\\[)?(.*?)(?:\\]\\]>)?</title>", RegexOption.DOT_MATCHES_ALL)
        private val LINK = Regex("<link>(.*?)</link>", RegexOption.DOT_MATCHES_ALL)
        private val DATE = Regex("<pubDate>(.*?)</pubDate>", RegexOption.DOT_MATCHES_ALL)

        /** RSS 2.0 as this feed writes it: item, title, link, pubDate. */
        fun parseFeed(xml: String, limit: Int = 20): List<NexusArticle> =
            ITEM.findAll(xml).mapNotNull { match ->
                val item = match.groupValues[1]
                val title = unescape(TITLE.find(item)?.groupValues?.get(1).orEmpty()).trim()
                val link = LINK.find(item)?.groupValues?.get(1)?.trim().orEmpty()
                if (title.isEmpty() || link.isEmpty()) return@mapNotNull null
                val published = DATE.find(item)?.groupValues?.get(1)?.let { parseDate(it.trim()) }
                NexusArticle(
                    id = link,
                    headline = title,
                    outlet = OUTLET,
                    // No timestamp in the feed means no timestamp on the row: never a guess.
                    publishedAtMillis = published,
                    imageUrl = null,
                    url = link,
                    game = null
                )
            }.take(limit).toList()

        private fun parseDate(raw: String): Long? = runCatching {
            SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss Z", Locale.US).parse(raw)?.time
        }.getOrNull()

        private fun unescape(value: String): String = value
            .replace("&amp;", "&")
            .replace("&#039;", "'")
            .replace("&quot;", "\"")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
    }
}
