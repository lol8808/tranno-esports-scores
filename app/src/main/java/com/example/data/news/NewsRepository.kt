package com.example.data.news

import com.example.ui.components.NexusArticle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

/**
 * The Latest list: every licensed feed, read once and merged.
 *
 * One fetch per feed per app open at most, cached, and a failing feed never empties the
 * list another feed filled - the same rule the match feed follows.
 */
class NewsRepository(
    private val sources: List<NewsSource> = listOf(SteamNewsSource(), EsportsInsiderSource())
) {

    suspend fun latest(nowMillis: Long, limit: Int = 20): NewsResult = coroutineScope {
        // Every feed is read off the main thread: the RSS source makes a blocking call,
        // and a blocking call on viewModelScope's main dispatcher throws, which is exactly
        // how the first wired build shipped an empty News screen with two live feeds.
        val results = sources.map { source ->
            async(Dispatchers.IO) { source to source.articles(nowMillis) }
        }.map { it.await() }
        val articles = mutableListOf<NexusArticle>()
        val failures = mutableListOf<String>()
        val contributing = mutableSetOf<String>()
        results.forEach { (source, outcome) ->
            when (outcome) {
                is NewsOutcome.Loaded -> {
                    articles += outcome.articles
                    contributing += source.id
                }
                is NewsOutcome.Failed -> failures += "${source.displayName}: ${outcome.reason}"
            }
        }
        NewsResult(
            articles = articles
                .distinctBy { it.id }
                .sortedByDescending { it.publishedAtMillis ?: 0L }
                .take(limit),
            sourceIds = contributing,
            failedSources = failures
        )
    }
}

/** What Latest came back with, and which feeds it actually came from. */
data class NewsResult(
    val articles: List<NexusArticle> = emptyList(),
    val sourceIds: Set<String> = emptySet(),
    val failedSources: List<String> = emptyList()
)
