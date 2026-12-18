package com.example.ui.components

import java.util.concurrent.ConcurrentHashMap

/**
 * Logo URLs that have already failed to load in this session.
 *
 * Not every published logo is fetchable: seven teams in one live Dota snapshot carry a
 * logo_url whose file answers 404 on Valve's CDN, and a national side keeps its mark in a
 * place that stopped answering. The image loader has no failure cache of its own, so
 * without this every recomposition asks again - one dead link, one request per frame,
 * forever.
 *
 * A failure is a fact about the URL, not about the team: it never blocks a different URL
 * for the same team, and it clears when the process does.
 */
object CrestFailures {

    private val failed = ConcurrentHashMap<String, Boolean>()

    fun markFailed(url: String) {
        if (url.isNotBlank()) failed[url.trim()] = true
    }

    fun hasFailed(url: String): Boolean = failed.containsKey(url.trim())

    fun size(): Int = failed.size

    /** Only for tests: a fresh session has learned nothing yet. */
    fun clear() = failed.clear()
}
