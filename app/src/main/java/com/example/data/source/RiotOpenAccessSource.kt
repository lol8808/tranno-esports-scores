package com.example.data.source

import com.example.data.remote.EsportsNetworkClient
import com.example.data.remote.GraphQlError
import com.example.data.remote.GraphQlRequest
import com.example.data.remote.GraphQlResponse
import com.example.data.remote.RiotGraphQl
import com.example.data.remote.RiotGraphQlApi
import com.example.data.remote.SeriesStateDto
import com.example.model.Match
import kotlinx.coroutines.CancellationException
import retrofit2.Response

/**
 * Riot Open Access (powered by GRID): the official League and VALORANT source.
 *
 * Two endpoints, both confirmed against live responses:
 *  - Central Data for fixtures: teams, tournament, scheduled start;
 *  - Series State for the live or finished snapshot: series score, format, whether a
 *    team won, the current game's clock, and `updatedAt`.
 *
 * The honesty rules this adapter is built around:
 *  - `updatedAt` is the row's anchor. Riot's feed lags real time by about five minutes
 *    (measured twice at 300.3s), so a row says how old its score is instead of counting
 *    as if it were current. The lag is also stated on the credits page.
 *  - Central Data has no publication time at all, so a series that has not started is
 *    dated by its kickoff, never given an age.
 *  - A rate limit is not a failure. A 429, a back-off message or an exhausted quota
 *    returns [SourceOutcome.Throttled], which the registry reports as "rested".
 *  - A rejected key is not a failure either. 401 and 403 return
 *    [SourceOutcome.CredentialRejected], so the app can say the key is gone instead of
 *    showing stale data quietly.
 */
class RiotOpenAccessSource(
    private val api: RiotGraphQlApi = EsportsNetworkClient.riotGraphQl,
    /**
     * An explicit key wins (tests and one-off callers). Otherwise the key is read from
     * the encrypted store at fetch time, not at construction, so a key the user saves in
     * Settings is picked up by the source that already exists.
     */
    private val apiKey: String? = null,
    private val clock: () -> Long = System::currentTimeMillis,
    /** Fixtures already under way are asked about; older ones are left to the result feeds. */
    private val lookbackMillis: Long = 8 * 3_600_000L,
    private val lookaheadMillis: Long = 12 * 3_600_000L,
    /** Series State allows 6 requests a minute per series, so states are fetched sparingly. */
    private val maxStatesPerFetch: Int = 5,
    private val perSeriesMinIntervalMillis: Long = 10_000L
) : EsportsSource {

    override val id = SOURCE_ID
    override val displayName = "Riot Open Access"

    override val gameIds = setOf("league-of-legends", "valorant")

    override val capabilities = setOf(
        SourceCapability.COMPETITIONS,
        SourceCapability.FORWARD_SCHEDULE,
        SourceCapability.RESULTS,
        SourceCapability.LIVE_STATE
    )

    /**
     * Central Data allows 20 requests a minute, which is the tightest of the three
     * limits, so the floor is 3 seconds. Series State's 180/min and 6/min per series are
     * respected inside a fetch instead.
     */
    override val minIntervalMillis = 3_000L

    private val lastSeriesStateAt = mutableMapOf<String, Long>()
    private var quotaExhaustedUntilMillis = 0L

    override suspend fun fetch(request: SourceRequest): SourceOutcome {
        val key = (apiKey ?: RiotConfig.apiKey())?.takeIf { it.isNotBlank() }
            // No key stored is a credential state, not a source that failed to answer:
            // it was never asked. Reporting it as a failure put "Riot Open Access did not
            // answer" on the same line as "Live", next to a card saying the key is not
            // set, which is the one contradiction this app must never print.
            ?: return SourceOutcome.CredentialRejected("Riot Open Access needs an access key")

        val now = request.nowMillis.takeIf { it > 0 } ?: clock()
        if (now < quotaExhaustedUntilMillis) return SourceOutcome.Throttled

        val fixtures = when (val call = callCentralData(key, now)) {
            is RiotCall.Ok -> call.value
            RiotCall.Throttled -> return SourceOutcome.Throttled
            is RiotCall.KeyRejected -> return SourceOutcome.CredentialRejected(call.reason)
            is RiotCall.Failed -> return SourceOutcome.Failed(call.reason)
        }
        if (fixtures.isEmpty()) {
            // A real answer: the window has no series in it. Not a failure.
            return SourceOutcome.Answered(SourcePayload())
        }

        val notes = mutableListOf<String>()
        val byId = LinkedHashMap<String, Match>()
        fixtures.forEach { fixture -> byId[fixture.id] = fixture }

        val candidates = fixtures
            .filter { RiotMapping.couldBeUnderway(it, now) }
            .sortedByDescending { it.scheduledAtMillis ?: Long.MIN_VALUE }
            .filter { seriesId ->
                val seriesIdValue = RiotMapping.seriesIdOf(seriesId.id) ?: return@filter false
                val lastAsked = lastSeriesStateAt[seriesIdValue] ?: 0L
                now - lastAsked >= perSeriesMinIntervalMillis
            }
            .take(maxStatesPerFetch)

        var throttledAny = false
        var rejectedKey = false
        candidates.forEach { fixture ->
            val seriesId = RiotMapping.seriesIdOf(fixture.id) ?: return@forEach
            when (val call = callSeriesState(key, seriesId)) {
                is RiotCall.Ok -> {
                    lastSeriesStateAt[seriesId] = now
                    val state = call.value
                    val withState = RiotMapping.applyState(fixture, state)
                    if (withState == null) {
                        // The series reported itself invalid: keep the fixture, say why.
                        notes += "series $seriesId is not a valid state"
                    } else {
                        byId[fixture.id] = withState
                    }
                }
                RiotCall.Throttled -> {
                    throttledAny = true
                    quotaExhaustedUntilMillis = now + 60_000L
                }
                is RiotCall.KeyRejected -> rejectedKey = true
                is RiotCall.Failed -> notes += call.reason
            }
        }

        if (rejectedKey && byId.isEmpty()) {
            return SourceOutcome.CredentialRejected("Riot Open Access rejected the access key")
        }
        if (throttledAny && byId.isEmpty()) return SourceOutcome.Throttled

        if (notes.isNotEmpty()) {
            return SourceOutcome.Answered(
                payload = SourcePayload(matches = byId.values.toList()),
                partialNote = notes.distinct().joinToString(", ")
            )
        }
        return SourceOutcome.Answered(payload = SourcePayload(matches = byId.values.toList()))
    }

    // --- The two calls ---------------------------------------------------------

    private suspend fun callCentralData(key: String, nowMillis: Long): RiotCall<List<Match>> {
        val query = RiotGraphQl.seriesWindowQuery(
            fromIso = RiotMapping.isoForQuery(nowMillis - lookbackMillis),
            toIso = RiotMapping.isoForQuery(nowMillis + lookaheadMillis),
            first = 20
        )
        val response = try {
            api.centralData(
                url = RiotGraphQl.CENTRAL_DATA_URL,
                apiKey = key,
                body = GraphQlRequest(query = query)
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            return RiotCall.Failed(error.message ?: "Riot Central Data did not answer")
        }
        return readResponse(response, nowMillis) { payload ->
            payload.data?.allSeries?.edges
                ?.mapNotNull { edge -> edge.node?.let(RiotMapping::fixture) }
                .orEmpty()
        }
    }

    private suspend fun callSeriesState(key: String, seriesId: String): RiotCall<SeriesStateDto> {
        val response = try {
            api.seriesState(
                url = RiotGraphQl.SERIES_STATE_URL,
                apiKey = key,
                body = GraphQlRequest(query = RiotGraphQl.seriesStateQuery(seriesId))
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            return RiotCall.Failed(error.message ?: "Riot Series State did not answer")
        }
        return readResponse(response, clock()) { payload ->
            payload.data?.seriesState
        }
    }

    /**
     * One place that decides what an HTTP response means. A rate limit and a rejected
     * key are both "not a failure", and neither may ever render as a source that is
     * down while the data on screen looks current.
     */
    private fun <T, R> readResponse(
        response: Response<GraphQlResponse<T>>,
        nowMillis: Long,
        extract: (GraphQlResponse<T>) -> R?
    ): RiotCall<R> {
        val remaining = response.headers()["x-ratelimit-remaining"]?.toIntOrNull()
        if (remaining != null && remaining <= 0) {
            val reset = response.headers()["x-ratelimit-reset"]?.toLongOrNull()
            quotaExhaustedUntilMillis = reset
                ?.takeIf { it > nowMillis / 1000L }
                ?.times(1000L)
                ?: (nowMillis + 60_000L)
        }
        return when {
            response.code() == 401 || response.code() == 403 -> RiotCall.KeyRejected(
                "Riot Open Access rejected the access key (HTTP ${response.code()})"
            )
            response.code() == 429 -> RiotCall.Throttled
            !response.isSuccessful -> RiotCall.Failed("Riot answered HTTP ${response.code()}")
            else -> {
                val body = response.body() ?: return RiotCall.Failed("Riot returned an empty body")
                val backOff = backOffMessage(body.errors)
                if (backOff != null) {
                    quotaExhaustedUntilMillis = nowMillis + 60_000L
                    return RiotCall.Throttled
                }
                val extracted = extract(body)
                    ?: return RiotCall.Failed("Riot answered without the data this app asked for")
                RiotCall.Ok(extracted)
            }
        }
    }

    /** A GraphQL body can carry a back-off message instead of an HTTP error status. */
    private fun backOffMessage(errors: List<GraphQlError>?): String? = errors
        ?.mapNotNull { it.message }
        ?.firstOrNull { message ->
            val lower = message.lowercase()
            lower.contains("back-off") || lower.contains("backoff") || lower.contains("rate limit") ||
                lower.contains("too many")
        }

    private sealed interface RiotCall<out T> {
        data class Ok<T>(val value: T) : RiotCall<T>
        data class Failed(val reason: String) : RiotCall<Nothing>
        data class KeyRejected(val reason: String) : RiotCall<Nothing>
        data object Throttled : RiotCall<Nothing>
    }

    companion object {
        const val SOURCE_ID = "riot-open-access"
    }
}
