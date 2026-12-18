package com.example

import com.example.data.live.LiveFeedRepository
import com.example.data.live.blockFreshness
import com.example.data.merge.MatchMerger
import com.example.data.source.EsportsSource
import com.example.data.source.SourceBatch
import com.example.data.source.SourceCapability
import com.example.data.source.SourceOutcome
import com.example.data.source.SourcePayload
import com.example.data.source.SourceRegistry
import com.example.data.source.SourceRequest
import com.example.data.source.SourceMapping
import com.example.model.Match
import com.example.model.MatchState
import com.example.ui.components.Freshness
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The live path, against a fake source.
 *
 * These are the claims the screen makes about itself: a failed refresh never empties
 * the feed, never claims to be current, and never turns the user's own Refresh into a
 * source failure.
 */
class NowFeedTest {

    /**
     * A source that answers however the test says.
     *
     * [answer] is last on purpose: a trailing lambda binds to the final parameter, so a
     * lambda placed before a Long parameter makes every call site wrong.
     */
    private class FakeSource(
        override val id: String,
        override val minIntervalMillis: Long = 0L,
        private val answer: () -> SourceOutcome
    ) : EsportsSource {
        override val displayName = id
        override val gameIds = setOf("dota2")
        override val capabilities = setOf(SourceCapability.LIVE_STATE, SourceCapability.RESULTS)
        var calls = 0
        override suspend fun fetch(request: SourceRequest): SourceOutcome {
            calls++
            return answer()
        }
    }

    private fun match(id: String, scoreA: Int? = null, scoreB: Int? = null): Match =
        SourceMapping.match(
            id = id,
            gameId = "dota2",
            teamA = SourceMapping.team(id = "t-a", name = "Team Spirit", gameId = "dota2"),
            teamB = SourceMapping.team(id = "t-b", name = "Falcons", gameId = "dota2"),
            status = MatchState.LIVE,
            tournamentName = "Test Cup",
            scoreA = scoreA,
            scoreB = scoreB,
            liveElapsedSeconds = 600,
            sourceUpdatedAtMillis = 1_000_000L
        )

    private fun answered(vararg matches: Match): SourceOutcome =
        SourceOutcome.Answered(SourcePayload(matches = matches.toList()))

    @Test
    fun `a healthy refresh publishes the match and its anchor`() = runTest {
        var now = 1_000_000L
        val source = FakeSource("a") { answered(match("m1", 1, 0)) }
        val registry = SourceRegistry(listOf(source)) { now }
        val feed = LiveFeedRepository(
            registry = registry,
            merger = MatchMerger(),
            scope = this,
            clock = { now }
        )

        feed.refreshNow()

        assertEquals(1, feed.state.value.matches.size)
        assertEquals(1_000_000L, feed.state.value.lastSuccessAtMillis)
        assertNull(feed.state.value.lastError)
        assertEquals(0, feed.state.value.consecutiveFailures)
    }

    @Test
    fun `a failed refresh keeps the data, names the source, and does not advance the anchor`() = runTest {
        var now = 1_000_000L
        var failing = false
        val source = FakeSource("a") {
            if (failing) SourceOutcome.Failed("connection reset") else answered(match("m1", 1, 0))
        }
        val registry = SourceRegistry(listOf(source)) { now }
        val feed = LiveFeedRepository(
            registry = registry,
            merger = MatchMerger(),
            scope = this,
            clock = { now }
        )

        feed.refreshNow()
        val anchorAfterSuccess = feed.state.value.lastSuccessAtMillis

        failing = true
        now += 90_000L
        feed.refreshNow()

        val state = feed.state.value
        assertEquals("the match must survive a failed refresh", 1, state.matches.size)
        assertEquals("freshness must not advance on retained data", anchorAfterSuccess, state.lastSuccessAtMillis)
        assertNotNull("a failure has to be named", state.lastError)
        assertTrue(state.lastError!!.contains("a"))
        assertEquals(1, state.consecutiveFailures)
        assertNotNull(state.nextAttemptAtMillis)
        assertEquals(Freshness.RECONNECTING, state.freshness(now))
    }

    @Test
    fun `a cold start with every source down records the failure instead of looking empty`() = runTest {
        var now = 1_000_000L
        val source = FakeSource("a") { SourceOutcome.Failed("no route to host") }
        val registry = SourceRegistry(listOf(source)) { now }
        val feed = LiveFeedRepository(
            registry = registry,
            merger = MatchMerger(),
            scope = this,
            clock = { now }
        )

        feed.refreshNow()

        val state = feed.state.value
        assertTrue(state.matches.isEmpty())
        assertNotNull("an empty cold start after a failure is not an empty day", state.lastError)
        assertEquals(1, state.consecutiveFailures)
        assertEquals(listOf("a"), state.failedSourceNames)
    }

    @Test
    fun `a healthy empty answer clears the rows and stamps the check`() = runTest {
        var now = 1_000_000L
        var empty = false
        val source = FakeSource("a") { if (empty) answered() else answered(match("m1", 1, 0)) }
        val registry = SourceRegistry(listOf(source)) { now }
        val feed = LiveFeedRepository(
            registry = registry,
            merger = MatchMerger(),
            scope = this,
            clock = { now }
        )

        feed.refreshNow()
        empty = true
        now += 120_000L
        feed.refreshNow()

        val state = feed.state.value
        // Nothing is on. Keeping yesterday's row would leave it looking current.
        assertTrue("a healthy empty answer clears the rows", state.matches.isEmpty())
        // It is still an answer: the screen must say "checked just now", not "no saved data".
        assertEquals(now, state.lastSuccessAtMillis)
        assertNull(state.lastError)
        assertEquals(0, state.consecutiveFailures)
    }

    @Test
    fun `an empty answer beside a failing source keeps the rows and does not claim them fresh`() = runTest {
        var now = 1_000_000L
        var secondPhase = false
        val healthy = FakeSource("a") { if (secondPhase) answered() else answered(match("m1", 1, 0)) }
        val flaky = FakeSource("b") {
            if (secondPhase) SourceOutcome.Failed("connection reset") else answered()
        }
        val registry = SourceRegistry(listOf(healthy, flaky)) { now }
        val feed = LiveFeedRepository(
            registry = registry,
            merger = MatchMerger(),
            scope = this,
            clock = { now }
        )

        feed.refreshNow()
        val anchorAfterSuccess = feed.state.value.lastSuccessAtMillis

        secondPhase = true
        now += 120_000L
        feed.refreshNow()

        val state = feed.state.value
        assertEquals("one source failing must not erase what the other filled", 1, state.matches.size)
        assertEquals("retained rows are as old as they were", anchorAfterSuccess, state.lastSuccessAtMillis)
        assertTrue(state.lastError!!.contains("b"))
    }

    @Test
    fun `a source rested by the limiter is not reported as a failure`() = runTest {
        var now = 1_000_000L
        val source = FakeSource("a", minIntervalMillis = 60_000L) { answered(match("m1", 1, 0)) }
        val registry = SourceRegistry(listOf(source)) { now }

        registry.fetchAll(SourceRequest(nowMillis = now))
        val second: SourceBatch = registry.fetchAll(SourceRequest(nowMillis = now))

        assertEquals("a rested source did not fail", emptyList<String>(), second.failedNames)
        assertEquals(listOf("a"), second.throttledNames)
        assertEquals(1, source.calls)
    }

    @Test
    fun `an explicit refresh clears the limiter so the tap is not refused`() = runTest {
        var now = 1_000_000L
        val source = FakeSource("a", minIntervalMillis = 60_000L) { answered(match("m1", 1, 0)) }
        val registry = SourceRegistry(listOf(source)) { now }
        val feed = LiveFeedRepository(
            registry = registry,
            merger = MatchMerger(),
            scope = this,
            clock = { now }
        )

        feed.refreshNow()
        feed.refreshNow()

        assertEquals("the user's second tap must reach the source", 2, source.calls)
        assertEquals(0, feed.state.value.consecutiveFailures)
    }

    @Test
    fun `freshness follows the anchor, and a quiet block goes stale on its own`() {
        val anchor = 1_000_000L
        assertEquals(Freshness.LIVE, blockFreshness(anchor, anchor + 5_000L))
        assertEquals(Freshness.RECENT, blockFreshness(anchor, anchor + 60_000L))
        assertEquals(Freshness.STALE, blockFreshness(anchor, anchor + 10 * 60_000L))
        assertEquals(Freshness.UNKNOWN, blockFreshness(null, anchor))
        assertEquals(Freshness.RECONNECTING, blockFreshness(anchor, anchor + 5_000L, reconnecting = true))
    }

    @Test
    fun `a source with no credential is not a source that did not answer`() {
        // The first screen printed "Live · Riot Open Access did not answer" beside a card
        // saying the key was not set. A source that was never asked has not failed.
        val statuses = listOf(
            com.example.data.source.SourceStatus(
                sourceId = "opendota", displayName = "OpenDota", gameIds = setOf("dota2"), ok = true
            ),
            com.example.data.source.SourceStatus(
                sourceId = "liquipedia", displayName = "Liquipedia", gameIds = setOf("counter-strike-2"),
                ok = false, error = "timed out"
            ),
            com.example.data.source.SourceStatus(
                sourceId = "riot", displayName = "Riot Open Access",
                gameIds = setOf("league-of-legends"), ok = false, credentialProblem = true,
                error = "Riot Open Access needs an access key"
            )
        )
        val state = com.example.data.live.FeedState(statuses = statuses)

        assertEquals(listOf("Liquipedia"), state.failedSourceNames)
        assertEquals(listOf("Riot Open Access"), state.credentialProblemNames)
    }
}
