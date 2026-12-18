package com.example.data.source

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

/** What one source did on this fetch, in terms the UI can print without guessing. */
data class SourceStatus(
    val sourceId: String,
    val displayName: String,
    val gameIds: Set<String>,
    val ok: Boolean,
    val partialNote: String? = null,
    val error: String? = null,
    val throttled: Boolean = false,
    /** True when the source refused the credential, which retrying cannot fix. */
    val credentialProblem: Boolean = false,
    val matchCount: Int = 0,
    val teamCount: Int = 0,
    val tookMillis: Long = 0L
) {
    /** A source that answered only part of the question still counts as answering. */
    val isHealthy: Boolean get() = ok
}

/** One fetch across every source, with each source's own result kept separate. */
data class SourceBatch(
    val payloads: List<Pair<String, SourcePayload>>,
    val statuses: List<SourceStatus>
) {
    val anyHealthy: Boolean get() = statuses.any { it.isHealthy }

    /**
     * Sources that did not answer. A source this app chose to rest because it was
     * asked too recently is NOT a failure: it did not break, and counting it as one
     * would put the screen into "reconnecting" every time the user taps Refresh.
     */
    val failedNames: List<String> = statuses.filter { !it.isHealthy && !it.throttled }.map { it.displayName }

    /** Sources that were rested because they were asked too recently. */
    val throttledNames: List<String> = statuses.filter { it.throttled }.map { it.displayName }
}

/**
 * Runs every source that can answer for the requested games, each with its own rate
 * limit, and keeps their results apart.
 *
 * One source failing never fails the batch and never cancels the others: the whole
 * point of holding several is that the screen can say "OpenDota answered, VLR did
 * not" instead of showing a spinner or an empty page.
 */
class SourceRegistry(
    private val sources: List<EsportsSource>,
    private val clock: () -> Long
) {
    private val limiters: Map<String, SourceRateLimiter> = sources.associate { source ->
        source.id to SourceRateLimiter(
            minIntervalMillis = source.minIntervalMillis,
            clock = clock
        )
    }

    fun sourcesFor(gameIds: Set<String>): List<EsportsSource> =
        sources.filter { it.gameIds.any { id -> id in gameIds } }

    fun statusOf(sourceId: String): SourceStatus? = null

    suspend fun fetchAll(request: SourceRequest): SourceBatch = coroutineScope {
        val due = sources.filter { source ->
            val limiter = limiters.getValue(source.id)
            limiter.tryAcquire()
        }
        val rested = sources - due.toSet()

        val results = due.map { source ->
            async {
                val startedAt = clock()
                val outcome = try {
                    source.fetch(request)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    SourceOutcome.Failed(error.message ?: error::class.simpleName ?: "unknown error")
                }
                val took = clock() - startedAt
                source to (outcome to took)
            }
        }.awaitAll()

        val payloads = mutableListOf<Pair<String, SourcePayload>>()
        val statuses = mutableListOf<SourceStatus>()

        results.forEach { (source, pair) ->
            val (outcome, took) = pair
            when (outcome) {
                is SourceOutcome.Answered -> {
                    payloads += source.id to outcome.payload
                    statuses += SourceStatus(
                        sourceId = source.id,
                        displayName = source.displayName,
                        gameIds = source.gameIds,
                        ok = true,
                        partialNote = outcome.partialNote,
                        matchCount = outcome.payload.matches.size,
                        teamCount = outcome.payload.teams.size,
                        tookMillis = took
                    )
                }
                is SourceOutcome.Failed -> {
                    statuses += SourceStatus(
                        sourceId = source.id,
                        displayName = source.displayName,
                        gameIds = source.gameIds,
                        ok = false,
                        error = outcome.reason,
                        tookMillis = took
                    )
                }
                is SourceOutcome.CredentialRejected -> {
                    statuses += SourceStatus(
                        sourceId = source.id,
                        displayName = source.displayName,
                        gameIds = source.gameIds,
                        ok = false,
                        credentialProblem = true,
                        error = outcome.reason,
                        tookMillis = took
                    )
                }
                SourceOutcome.Throttled -> {
                    statuses += SourceStatus(
                        sourceId = source.id,
                        displayName = source.displayName,
                        gameIds = source.gameIds,
                        ok = false,
                        throttled = true,
                        error = "rate limited by this app",
                        tookMillis = took
                    )
                }
            }
        }

        // A source that was rested is reported, not hidden: the user should know a
        // source was skipped rather than think it returned nothing.
        rested.forEach { source ->
            statuses += SourceStatus(
                sourceId = source.id,
                displayName = source.displayName,
                gameIds = source.gameIds,
                ok = false,
                throttled = true,
                error = "asked too recently, next try in a moment"
            )
        }

        SourceBatch(payloads = payloads, statuses = statuses)
    }

    /**
     * The fastest cadence that rests none of the sources.
     *
     * A poller that runs faster than a source's own minimum makes that source be
     * rested on every other tick, which reads as a failure and flips the screen to
     * reconnecting while the data is fine. The poll interval is the slowest minimum
     * among the sources, so a healthy poll is a poll every source can answer.
     */
    fun pollFloorMillis(): Long =
        sources.maxOfOrNull { it.minIntervalMillis }?.coerceAtLeast(5_000L) ?: 5_000L

    /** Clears every limiter. For tests and for an explicit user refresh. */
    fun resetLimits() {
        limiters.values.forEach { it.reset() }
    }
}
