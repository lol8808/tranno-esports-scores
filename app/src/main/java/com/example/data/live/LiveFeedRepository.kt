package com.example.data.live

import com.example.data.catalog.ObservedTeams
import com.example.data.merge.MatchMerger
import com.example.ui.components.NexusCadence
import com.example.data.source.SourceBatch
import com.example.data.source.SourceRegistry
import com.example.data.source.SourceRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * The live path.
 *
 * One place polls the sources, merges what comes back, stamps it, and publishes a
 * [FeedState]. The UI never calls a source itself: it renders the state and asks for a
 * refresh when the user pulls. That split is what makes the screen instant on return
 * (the last state is still there) and honest on failure (a failed refresh changes the
 * status, never the data).
 *
 * Polling is the only live mechanism the free sources offer today. There is no
 * websocket or push feed behind OpenDota or the VLR proxy, so the cadence below is the
 * product's real limit and is reported as such rather than dressed up as real time.
 */
class LiveFeedRepository(
    private val registry: SourceRegistry,
    private val merger: MatchMerger,
    private val scope: CoroutineScope,
    private val clock: () -> Long,
    private val baseIntervalMillis: Long = 60_000L,
    private val maxIntervalMillis: Long = 5 * 60 * 1000L
) {

    private val _state = MutableStateFlow(FeedState())
    val state: StateFlow<FeedState> = _state.asStateFlow()

    private val refreshMutex = Mutex()
    private var pollJob: Job? = null
    private var consecutiveFailures = 0

    /**
     * Sources that answered on the last poll that had any answer.
     *
     * When a poll comes back with nothing, the difference between "the sources are
     * down" and "we asked them again too soon" is whether the sources we were getting
     * data from were merely rested. Only the first is a failure.
     */
    private var lastHealthySourceIds: Set<String> = emptySet()

    /** Starts the loop. Safe to call twice; the second call is a no-op. */
    fun start(gameIds: Set<String> = emptySet()) {
        if (pollJob?.isActive == true) return
        pollJob = scope.launch {
            while (true) {
                refreshOnce(gameIds)
                // Healthy polls use the base cadence; a failure walks down the
                // reconnect ladder instead of hammering a source that is already down.
                val delayMillis = if (consecutiveFailures > 0) {
                    NexusCadence.reconnectDelayMillis(consecutiveFailures - 1)
                } else {
                    nextPollDelayMillis(
                        baseIntervalMillis = baseIntervalMillis,
                        hasLiveMatches = _state.value.liveMatches.isNotEmpty(),
                        maxIntervalMillis = maxIntervalMillis
                    )
                }
                delay(delayMillis)
            }
        }
    }

    fun stop() {
        pollJob?.cancel()
        pollJob = null
    }

    /**
     * A user-initiated refresh. Runs even while the loop is between polls.
     *
     * The rate limiters are cleared first: they exist to stop the poller from
     * hammering a source, and turning the user's own tap into "rate limited by this
     * app" would be the app refusing to do what it was just asked.
     */
    suspend fun refreshNow(gameIds: Set<String> = emptySet()) {
        registry.resetLimits()
        refreshOnce(gameIds)
    }

    private suspend fun refreshOnce(gameIds: Set<String>) {
        refreshMutex.withLock {
            val startedAt = clock()
            _state.update { it.copy(isRefreshing = true, lastAttemptAtMillis = startedAt) }
            val request = SourceRequest(nowMillis = startedAt, followedTeamKeys = emptySet())

            val batch: SourceBatch = try {
                registry.fetchAll(request)
            } catch (cancelled: CancellationException) {
                _state.update { it.copy(isRefreshing = false) }
                throw cancelled
            } catch (error: Exception) {
                // The registry itself failed, which is not a source failure. Keep the
                // data, count the failure and schedule the ladder.
                val failedAt = clock()
                val failures = consecutiveFailures + 1
                _state.update {
                    it.copy(
                        isRefreshing = false,
                        lastError = error.message ?: "refresh failed",
                        consecutiveFailures = failures,
                        nextAttemptAtMillis = failedAt + NexusCadence.reconnectDelayMillis(failures - 1),
                        attempt = it.attempt + 1
                    )
                }
                consecutiveFailures = failures
                return@withLock
            }

            val finishedAt = clock()
            val report = merger.merge(batch.payloads)
            // The follow surface offers teams the feeds have shown, for the games whose
            // source cannot list its teams. Recorded here, where every merge passes.
            ObservedTeams.record(report.matches.map { it.match })
            val confirmed = report.matches.map { it.toConfirmed(finishedAt) }
            val anyHealthy = batch.anyHealthy
            val failedNames = batch.failedNames
            val throttledNames = batch.throttledNames
            val restedIds = batch.statuses.filter { it.throttled }.map { it.sourceId }.toSet()
            // Every source rested because it was asked too recently is not a failure:
            // nothing is broken and the next poll is on its normal cadence. The same is
            // true when every source that answered last time is the one being rested -
            // that is the poller running faster than a source allows, not a dead feed.
            val rateLimitOnly = !anyHealthy && throttledNames.isNotEmpty() &&
                (failedNames.isEmpty() || restedIds.containsAll(lastHealthySourceIds))
            val failuresAfter = if (anyHealthy || rateLimitOnly) 0 else consecutiveFailures + 1

            _state.update { previous ->
                // Nothing answered: the previous matches stay exactly as they were, with
                // their old anchors, so the screen ages visibly and can say it is
                // reconnecting instead of emptying or claiming to be current.
                val keptPrevious = !anyHealthy && previous.hasData
                // An empty answer beside a failed source must not erase a feed the
                // healthy source did not confirm empty.
                val retainedUnconfirmed = confirmed.isEmpty() && previous.hasData && failedNames.isNotEmpty()
                val matches = when {
                    keptPrevious || retainedUnconfirmed -> previous.matches
                    // A healthy empty slate is an answer: there is nothing on, and the
                    // old rows must go rather than sit there looking current.
                    else -> confirmed
                }
                // A healthy empty answer IS a confirmation: it is the fact "nothing is
                // on", and the screen should say it was checked just now rather than
                // claim it has no saved data.
                val confirmedNow = anyHealthy && (confirmed.isNotEmpty() || failedNames.isEmpty())

                previous.copy(
                    matches = matches,
                    statuses = batch.statuses,
                    isRefreshing = false,
                    lastAttemptAtMillis = startedAt,
                    lastSuccessAtMillis = if (confirmedNow) finishedAt else previous.lastSuccessAtMillis,
                    lastError = when {
                        failedNames.isNotEmpty() ->
                            failedNames.joinToString(", ") + " did not answer"
                        rateLimitOnly -> "asked too recently, trying again shortly"
                        else -> null
                    },
                    consecutiveFailures = failuresAfter,
                    nextAttemptAtMillis = if (anyHealthy || rateLimitOnly) {
                        null
                    } else {
                        finishedAt + NexusCadence.reconnectDelayMillis(failuresAfter - 1)
                    },
                    attempt = previous.attempt + 1
                )
            }
            if (anyHealthy) {
                lastHealthySourceIds = batch.statuses.filter { it.isHealthy }.map { it.sourceId }.toSet()
            }
            consecutiveFailures = failuresAfter
        }
    }
}
