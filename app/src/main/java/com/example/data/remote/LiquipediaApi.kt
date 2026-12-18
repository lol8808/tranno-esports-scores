package com.example.data.remote

import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Query

/**
 * Liquipedia's MediaWiki API, asked for one rendered page.
 *
 * The match data is not in wikitext: `Liquipedia:Matches` is a single `#invoke` call,
 * so the only way to read it without a Lua runtime is the rendered HTML from
 * `action=parse&prop=text`. The ticker markup that comes back is parsed by
 * `LiquipediaTicker`.
 *
 * One request per page, no crawling: the ticker page already carries every match the
 * wiki lists for the game, and Liquipedia's terms ask for cached, sparing use.
 */
interface LiquipediaApiService {

    @GET("counterstrike/api.php")
    suspend fun parseCounterStrikeMatches(
        @Query("action") action: String = "parse",
        @Query("format") format: String = "json",
        @Query("formatversion") formatVersion: Int = 2,
        @Query("page") page: String = "Liquipedia:Matches",
        @Query("prop") prop: String = "text"
    ): Response<LiquipediaParseResponse>
}

/** The envelope `action=parse&formatversion=2` returns. */
data class LiquipediaParseResponse(
    val parse: LiquipediaParseBody? = null
)

data class LiquipediaParseBody(
    val title: String? = null,
    /** The rendered page HTML. Absent when the wiki reports an error instead. */
    val text: String? = null
)
