package com.example.data.news

import com.example.ui.components.NexusArticle

/** What one news feed came back with. Empty is an answer; a failure is not. */
sealed interface NewsOutcome {
    data class Loaded(val articles: List<NexusArticle>, val fromCache: Boolean = false) : NewsOutcome
    data class Failed(val reason: String) : NewsOutcome
}

/**
 * One news feed the app is licensed to read.
 *
 * A feed is only here because its terms allow what we do with it: Valve's Steam News for
 * the two Valve games, and Esports Insider for headline, outlet, timestamp and a link out.
 * Anything that forbids reproduction is not a source we can add later - it is a source
 * that would have to be pulled.
 */
interface NewsSource {
    val id: String
    val displayName: String

    /** How long one fetch is reused. A feed is read once per app open at most. */
    val cacheMillis: Long

    suspend fun articles(nowMillis: Long): NewsOutcome
}
