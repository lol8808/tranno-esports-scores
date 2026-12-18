package com.example.data.news

import com.example.data.remote.EsportsNetworkClient
import com.example.data.remote.SteamNewsApiService
import com.example.data.remote.SteamNewsItemDto
import com.example.ui.components.NexusArticle
import com.example.ui.components.NexusOutlet
import kotlinx.coroutines.CancellationException

/**
 * Valve's own news, from the Steam News API.
 *
 * It is the one feed in this market whose licence lets an app show the text itself: no
 * key, JSON, Unix timestamps. Two apps, two games.
 *
 * The filter matters: the feed mixes Valve's announcements with third-party community
 * posts from sites like PlayGround.ru, which are not Valve's and not ours to show. Only
 * `feedlabel == "Community Announcements"` items are kept, so an item that came from a
 * third party never reaches the screen.
 */
class SteamNewsSource(
    private val api: SteamNewsApiService = EsportsNetworkClient.steamNewsApi,
    private val clock: () -> Long = System::currentTimeMillis,
    override val cacheMillis: Long = 3_600_000L
) : NewsSource {

    override val id = SOURCE_ID
    override val displayName = "Steam News"

    private data class Cached(val fetchedAtMillis: Long, val articles: List<NexusArticle>)
    private var cache: Cached? = null

    override suspend fun articles(nowMillis: Long): NewsOutcome {
        val now = clock()
        cache?.takeIf { now - it.fetchedAtMillis < cacheMillis }?.let {
            return NewsOutcome.Loaded(it.articles, fromCache = true)
        }

        val collected = mutableListOf<NexusArticle>()
        val failures = mutableListOf<String>()
        APP_IDS.forEach { (appId, gameId) ->
            try {
                val response = api.getNewsForApp(appId = appId, count = ITEMS_PER_GAME)
                val items = response.appNews?.newsItems.orEmpty()
                collected += mapItems(items, gameId)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                failures += "$appId: ${error.message ?: "no answer"}"
            }
        }

        if (collected.isEmpty() && failures.isNotEmpty()) {
            return NewsOutcome.Failed(failures.joinToString("; "))
        }
        val sorted = collected.sortedByDescending { it.publishedAtMillis ?: 0L }
        cache = Cached(now, sorted)
        return NewsOutcome.Loaded(sorted)
    }

    private fun mapItems(items: List<SteamNewsItemDto>, gameId: String): List<NexusArticle> =
        items.asSequence()
            .filter { it.feedLabel?.trim() == VALVE_FEED_LABEL }
            .mapNotNull { item ->
                val title = item.title?.trim().orEmpty()
                val url = item.url?.trim().orEmpty()
                if (title.isEmpty() || url.isEmpty()) return@mapNotNull null
                NexusArticle(
                    id = item.gid?.takeIf { it.isNotBlank() } ?: url,
                    headline = title,
                    outlet = VALVE,
                    // Valve sends a Unix timestamp; a missing one stays null rather than
                    // being filled with "now", which would be an invented date.
                    publishedAtMillis = item.date?.takeIf { it > 0L }?.times(1000L),
                    imageUrl = null,
                    url = url,
                    game = com.example.model.GameCatalog.forId(gameId)
                )
            }
            .toList()

    companion object {
        const val SOURCE_ID = "steam-news"

        /** Valve's label for its own posts. Everything else in the feed is third party. */
        const val VALVE_FEED_LABEL = "Community Announcements"

        private const val ITEMS_PER_GAME = 12

        /** CS2 and Dota 2, the two games Valve publishes news for. */
        val APP_IDS: Map<Int, String> = mapOf(730 to "counter-strike-2", 570 to "dota2")

        val VALVE = NexusOutlet(
            id = "valve",
            name = "Valve",
            monogram = "V",
            termsNote = "Valve's own announcements via the Steam News API",
            // The item's own images belong to the item's page; the row shows no picture.
            imageAllowed = false
        )
    }
}
