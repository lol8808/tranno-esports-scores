package com.example

import com.example.data.remote.StatRadarApiService
import com.example.data.remote.StatRadarScoresDto
import com.example.data.remote.StatRadarSeriesDto
import com.example.data.source.SourceOutcome
import com.example.data.source.SourceRequest
import com.example.data.source.StatRadarSource
import com.example.data.source.mapSeries
import com.example.data.source.parseStatRadarUtc
import com.example.model.MatchState
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

/**
 * StatRadar's series as matches.
 *
 * The rules that matter: only the major tier, only the two games this source owns, and a
 * state that comes from the feed rather than from the clock.
 */
class StatRadarMappingTest {

    private fun series(
        id: String = "cs2:2026-12-18:navi~vitality",
        game: String = "cs2",
        teams: List<String> = listOf("NAVI", "Vitality"),
        status: String = "upcoming",
        startUtc: String = "2026-12-18T18:00:00+00:00",
        bestOf: Int? = 3,
        tournament: String = "BLAST Premier",
        score: List<Int>? = null,
        major: Boolean = true
    ) = StatRadarSeriesDto(
        id = id,
        game = game,
        teams = teams,
        startUtc = startUtc,
        status = status,
        bestOf = bestOf,
        tournament = tournament,
        series = score,
        major = major
    )

    @Test
    fun a_live_series_is_live_with_its_score_and_no_clock() {
        val match = mapSeries(listOf(series(status = "live", score = listOf(1, 0))), 1_000L).single()
        assertEquals(MatchState.LIVE, match.status)
        assertEquals(1, match.scoreA)
        assertEquals(0, match.scoreB)
        // The feed has no match clock, so the row must not invent one.
        assertNull(match.liveElapsedSeconds)
        assertNull(match.reportedWinnerTeamId)
    }

    @Test
    fun a_finished_series_reads_its_winner_off_the_score() {
        val match = mapSeries(listOf(series(status = "finished", score = listOf(2, 1))), 0L).single()
        assertEquals(MatchState.FINISHED, match.status)
        assertEquals(match.teamA.id, match.reportedWinnerTeamId)
        assertEquals("BO3", match.format)
        assertEquals("BLAST Premier", match.tournamentName)
    }

    @Test
    fun a_series_with_no_score_is_a_fixture_and_nothing_more() {
        val match = mapSeries(listOf(series(status = "upcoming", score = null)), 0L).single()
        assertEquals(MatchState.SCHEDULED, match.status)
        assertNull(match.scoreA)
        assertNull(match.scoreB)
        assertNull(match.reportedWinnerTeamId)
        assertTrue(match.scheduledAtMillis != null)
    }

    @Test
    fun a_cup_is_kept_and_carries_no_major_flag() {
        // Real cups with real teams belong on the board; the flag only decides order.
        val minor = series(id = "cs2:minor", tournament = "ESEA", major = false)
        val major = series(id = "cs2:major", tournament = "BLAST Premier", major = true)
        val matches = mapSeries(listOf(minor, major), 0L)
        assertEquals(2, matches.size)
        assertFalse(matches.first { it.id == "statradar-cs2:minor" }.isMajor)
        assertTrue(matches.first { it.id == "statradar-cs2:major" }.isMajor)
    }

    @Test
    fun a_bracket_slot_is_not_a_fixture() {
        val tbd = series(id = "cs2:tbd", teams = listOf("TBD", "NAVI"))
        val empty = series(id = "cs2:empty", teams = listOf(" ", "NAVI"))
        assertEquals(0, mapSeries(listOf(tbd, empty), 0L).size)
    }

    @Test
    fun dota_and_league_are_in_the_feed_and_are_not_taken_from_it() {
        // OpenDota carries Dota with its crests and Leaguepedia carries League. Taking
        // them here would duplicate both.
        val dota = series(id = "dota2:x", game = "dota2", teams = listOf("Egypt", "Indonesia"))
        val lol = series(id = "lol:x", game = "lol", teams = listOf("G2", "T1"))
        assertEquals(0, mapSeries(listOf(dota, lol), 0L).size)
    }

    @Test
    fun the_two_games_map_to_the_apps_own_ids() {
        val cs2 = mapSeries(listOf(series(id = "a", game = "cs2")), 0L).single()
        val val_ = mapSeries(listOf(series(id = "b", game = "valorant")), 0L).single()
        assertEquals("counter-strike-2", cs2.gameId)
        assertEquals("valorant", val_.gameId)
        // No logos in this feed, and none invented: the row draws a letter tile.
        assertEquals("", cs2.teamA.logoUrl)
        assertEquals("", val_.teamA.logoUrl)
    }

    @Test
    fun the_kickoff_is_read_with_its_offset() {
        val expected = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(2026, Calendar.DECEMBER, 18, 18, 0, 0)
        }.timeInMillis
        assertEquals(expected, parseStatRadarUtc("2026-12-18T18:00:00+00:00"))
        // An offset that is not UTC moves the instant, and the parser must honour it.
        assertEquals(expected - 2 * 3_600_000L, parseStatRadarUtc("2026-12-18T18:00:00+02:00"))
        assertNull(parseStatRadarUtc(""))
        assertNull(parseStatRadarUtc("yesterday"))
    }

    @Test
    fun a_series_with_no_teams_or_no_id_is_not_a_match() {
        assertEquals(0, mapSeries(listOf(series(id = "", teams = listOf("A", "B"))), 0L).size)
        assertEquals(0, mapSeries(listOf(series(teams = listOf("A"))), 0L).size)
        assertEquals(0, mapSeries(listOf(series(teams = listOf("A", " "))), 0L).size)
    }

    @Test
    fun one_fetch_a_minute_and_an_outage_does_not_become_a_retry_loop() {
        val api = FakeApi()
        var now = 1_000_000L
        val source = StatRadarSource(api = api, clock = { now })

        runBlocking { source.fetch(SourceRequest(nowMillis = now)) }
        assertEquals(1, api.calls)
        // A screen refreshing every fifteen seconds inside the minute reuses the cache.
        now += 15_000L
        runBlocking { source.fetch(SourceRequest(nowMillis = now)) }
        assertEquals(1, api.calls)
        // A minute later it asks again.
        now += 60_000L
        runBlocking { source.fetch(SourceRequest(nowMillis = now)) }
        assertEquals(2, api.calls)

        // Now the endpoint breaks: the first failure is remembered, so the next four
        // refreshes inside the minute make no request at all.
        api.fail = true
        now += 61_000L
        val first = runBlocking { source.fetch(SourceRequest(nowMillis = now)) }
        assertTrue(first is SourceOutcome.Failed)
        val callsAfterFirstFailure = api.calls
        // Three refreshes inside the minute: no network at all.
        repeat(3) {
            now += 15_000L
            val again = runBlocking { source.fetch(SourceRequest(nowMillis = now)) }
            assertTrue(again is SourceOutcome.Failed)
        }
        assertEquals(callsAfterFirstFailure, api.calls)
        // At the minute boundary it tries once more, and only once.
        now += 15_000L
        runBlocking { source.fetch(SourceRequest(nowMillis = now)) }
        assertEquals(callsAfterFirstFailure + 1, api.calls)
    }

    private class FakeApi : StatRadarApiService {
        var calls = 0
        var fail = false
        override suspend fun scores(): StatRadarScoresDto {
            calls++
            if (fail) throw RuntimeException("StatRadar is down")
            return StatRadarScoresDto(
                live = listOf(
                    StatRadarSeriesDto(
                        id = "valorant:live",
                        game = "valorant",
                        teams = listOf("Leones", "Elevate"),
                        startUtc = "2026-12-18T00:30:00+00:00",
                        status = "live",
                        bestOf = 3,
                        tournament = "VCT",
                        series = listOf(1, 0),
                        major = true
                    )
                )
            )
        }
    }
}
