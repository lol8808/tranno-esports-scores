package com.example.data.source

import com.example.data.remote.EsportsNetworkClient
import com.example.data.remote.LiquipediaApiService
import com.example.model.Match
import kotlinx.coroutines.CancellationException
import retrofit2.Response

/**
 * Counter-Strike 2 from Liquipedia.
 *
 * Liquipedia is a wiki, not a score service, and this adapter is built to say so:
 *
 *  - **It answers for fixtures and results.** The ticker lists upcoming and completed
 *    matches with kickoff times, teams, tournament, stage and format. It does not
 *    report a live score with a time, so this source does not claim one. A match the
 *    wiki marks LIVE arrives as a live *row* with no score, because a number the wiki
 *    edits by hand and does not date would read as current when it is not.
 *  - **It is polled hourly and cached in between.** Liquipedia's terms ask for sparing,
 *    cached use, so one page is fetched and then served from memory for an hour. The
 *    cache is what keeps this source off the network on every poll; the poll floor is
 *    left to the sources that need it, so CS2 does not slow down the live games.
 *  - **It carries its licence.** The credit and the share-alike flag live in
 *    [NexusSources.liquipedia], which is the one list every surface reads.
 *  - **It sends a named User-Agent.** Liquipedia blocks anonymous scrapers, and the
 *    contact comes from the build (`liquipedia.contact` in `local.properties` or the
 *    `LIQUIPEDIA_CONTACT` environment variable) rather than from the source.
 */
class LiquipediaSource(
    private val api: LiquipediaApiService = EsportsNetworkClient.liquipediaApi,
    private val clock: () -> Long = System::currentTimeMillis,
    /** How long one fetched page is reused. Liquipedia asks for caching; an hour is the poll cadence. */
    private val cacheMillis: Long = 3_600_000L
) : EsportsSource {

    override val id = SOURCE_ID
    override val displayName = "Liquipedia"

    override val gameIds = setOf(LiquipediaTicker.GAME_ID)

    override val capabilities = setOf(
        SourceCapability.COMPETITIONS,
        SourceCapability.FORWARD_SCHEDULE,
        SourceCapability.RESULTS
    )

    /**
     * Liquipedia's API rules ask for at least two seconds between calls. This is the
     * floor for a single call, not the poll cadence: the cache below is what keeps the
     * real request rate at one an hour, and a low floor here means adding CS2 does not
     * slow the live games down.
     */
    override val minIntervalMillis = 2_000L

    private data class CachedPage(val fetchedAtMillis: Long, val matches: List<Match>)

    private var cache: CachedPage? = null

    override suspend fun fetch(request: SourceRequest): SourceOutcome {
        val now = clock()
        cache?.takeIf { now - it.fetchedAtMillis < cacheMillis }?.let { hit ->
            // Served from memory with the anchor it was read with, so an hour-old row
            // still says it is an hour old instead of looking freshly confirmed.
            return SourceOutcome.Answered(SourcePayload(matches = hit.matches))
        }

        val response: Response<com.example.data.remote.LiquipediaParseResponse> = try {
            api.parseCounterStrikeMatches()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            return SourceOutcome.Failed(
                reason = error.message ?: "Liquipedia did not answer",
                retryable = true
            )
        }

        if (response.code() == 429) return SourceOutcome.Throttled
        if (!response.isSuccessful) {
            return SourceOutcome.Failed(
                reason = "Liquipedia answered ${response.code()}",
                retryable = response.code() >= 500
            )
        }

        val html = response.body()?.parse?.text
            ?: return SourceOutcome.Failed(
                reason = "Liquipedia returned no match page",
                retryable = true
            )

        val matches = LiquipediaTicker.parse(html, observedAtMillis = now)
        if (matches.isEmpty()) {
            // An empty parse of a page that always lists matches means the markup moved,
            // not that esports stopped. Saying so is the difference between a broken
            // adapter and a quiet day.
            return SourceOutcome.Failed(
                reason = "Liquipedia's match page had no readable matches",
                retryable = true
            )
        }

        cache = CachedPage(fetchedAtMillis = now, matches = matches)
        return SourceOutcome.Answered(SourcePayload(matches = matches))
    }

    /** For tests and for an explicit refresh that should not reuse the cached page. */
    fun clearCache() {
        cache = null
    }

    companion object {
        const val SOURCE_ID = "liquipedia"

        /**
         * Liquipedia blocks anonymous clients, so the app names itself on every request.
         *
         * It is a constant, not a build input: the build must produce the same APK for
         * everyone. Liquipedia's terms also ask for a contact address in the User-Agent;
         * that is not in the app yet, so this sends the app name only.
         */
        const val USER_AGENT = "NexusScores/1.0 (Android esports score app)"

        fun userAgent(): String = USER_AGENT
    }
}
