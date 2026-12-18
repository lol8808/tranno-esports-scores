package com.example

import com.example.data.source.LeaguepediaSource
import com.example.data.source.dayString
import com.example.data.source.isMajorLeaguePage
import com.example.data.source.isMajorLeagueRow
import com.example.data.source.mapRows
import com.example.data.source.parseLeaguepediaUtc
import com.example.model.MatchState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

/**
 * Leaguepedia's rows as matches.
 *
 * Two things are load-bearing here and both are honesty rules: a row without a result is
 * scheduled and never live, and a kickoff time is UTC because the wiki's column has no
 * zone in it.
 */
class LeaguepediaMappingTest {

    private fun row(vararg pairs: Pair<String, Any?>) = pairs.toMap()

    private fun finished() = row(
        "MatchId" to "LEC/2027 Season/Winter Season_Week 5_4",
        "Team1" to "Karmine Corp",
        "Team2" to "G2 Esports",
        "Team1Score" to "2",
        "Team2Score" to "1",
        "DateTime UTC" to "2027-02-21 18:15:00",
        "OverviewPage" to "LEC/2027 Season/Winter Season",
        "BestOf" to "3",
        "Winner" to "1"
    )

    private fun scheduled() = row(
        "MatchId" to "LEC/2027 Season/Winter Season_Week 5_3",
        "Team1" to "Natus Vincere",
        "Team2" to "Team Vitality",
        "Team1Score" to "",
        "Team2Score" to "",
        "DateTime UTC" to "2027-02-21 16:00:00",
        "OverviewPage" to "LEC/2027 Season/Winter Season",
        "BestOf" to "3",
        "Winner" to ""
    )

    @Test
    fun a_result_is_finished_and_carries_its_score_and_winner() {
        val matches = mapRows(listOf(finished()), emptyMap(), emptyMap(), 0L)
        assertEquals(1, matches.size)
        val match = matches[0]
        assertEquals(MatchState.FINISHED, match.status)
        assertEquals(2, match.scoreA)
        assertEquals(1, match.scoreB)
        assertEquals(match.teamA.id, match.reportedWinnerTeamId)
        assertEquals("LEC", match.tournamentName)
        assertEquals("2027 Season Winter Season", match.stage)
        assertEquals("BO3", match.format)
        assertEquals("league-of-legends", match.gameId)
        assertEquals("leaguepedia-LEC/2027 Season/Winter Season_Week 5_4", match.id)
    }

    @Test
    fun a_row_with_no_result_is_scheduled_and_never_live() {
        val match = mapRows(listOf(scheduled()), emptyMap(), emptyMap(), 0L).single()
        assertEquals(MatchState.SCHEDULED, match.status)
        assertNull(match.scoreA)
        assertNull(match.scoreB)
        assertNull(match.reportedWinnerTeamId)
        assertNull(match.liveElapsedSeconds)
        assertTrue(match.scheduledAtMillis != null)
    }

    @Test
    fun the_kickoff_is_utc() {
        val expected = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(2027, Calendar.FEBRUARY, 21, 18, 15, 0)
        }.timeInMillis
        assertEquals(expected, parseLeaguepediaUtc("2027-02-21 18:15:00"))
        assertEquals("2027-02-21", dayString(expected))
    }

    @Test
    fun a_time_that_is_not_a_time_is_no_time() {
        assertNull(parseLeaguepediaUtc(""))
        assertNull(parseLeaguepediaUtc("not a date"))
        assertNull(parseLeaguepediaUtc("2027-13-45 99:99:99"))
    }

    @Test
    fun the_team_image_and_the_wikis_own_short_name_travel_with_the_row() {
        val match = mapRows(
            listOf(finished()),
            mapOf("Karmine Corp" to "https://cdn.example/kc.png"),
            mapOf("Karmine Corp" to "KC"),
            0L
        ).single()
        assertEquals("https://cdn.example/kc.png", match.teamA.logoUrl)
        assertEquals("KC", match.teamA.tag)
        assertEquals("", match.teamB.logoUrl)
    }

    @Test
    fun a_row_with_no_teams_or_no_id_is_not_a_match() {
        assertEquals(
            0,
            mapRows(
                listOf(
                    row("MatchId" to "", "Team1" to "A", "Team2" to "B", "OverviewPage" to "LEC/2027 Season"),
                    row("MatchId" to "x", "Team1" to "", "Team2" to "B", "OverviewPage" to "LEC/2027 Season")
                ),
                emptyMap(),
                emptyMap(),
                0L
            ).size
        )
    }

    @Test
    fun a_minor_tournament_is_not_on_the_board() {
        // Real rows from the December window: an off-season invitational and a regional
        // cup. Dropped next to a Dota pro match they read as noise.
        val minor = row(
            "MatchId" to "ElmiilloR Invitational Cup 2026_1",
            "Team1" to "Team A",
            "Team2" to "Team B",
            "DateTime UTC" to "2026-12-18 12:00:00",
            "OverviewPage" to "ElmiilloR Invitational Cup 2026"
        )
        assertEquals(0, mapRows(listOf(minor), emptyMap(), emptyMap(), 0L).size)
        assertTrue(isMajorLeaguePage("LEC/2027 Season/Winter Season"))
        assertTrue(isMajorLeaguePage("LCK/2027 Season"))
        assertTrue(isMajorLeaguePage("World Championship/2026"))
        assertTrue(isMajorLeaguePage("Mid-Season Invitational/2026"))
        assertTrue(isMajorLeaguePage("LTA North/2026 Season"))
        assertFalse(isMajorLeaguePage("SOOP LoL League Winter 2026"))
        assertFalse(isMajorLeaguePage("Shark Gaming-Ligaen"))
        assertFalse(isMajorLeaguePage("LCK Challengers League/2026"))
    }

    @Test
    fun a_bracket_slot_is_not_a_fixture() {
        val tbd = row(
            "MatchId" to "World Championship/2026_Knockout_1",
            "Team1" to "TBD",
            "Team2" to "TBD",
            "DateTime UTC" to "2026-12-19 16:00:00",
            "OverviewPage" to "World Championship/2026"
        )
        assertEquals(0, mapRows(listOf(tbd), emptyMap(), emptyMap(), 0L).size)
        assertFalse(isMajorLeagueRow(tbd))
    }

    @Test
    fun the_source_polls_the_wiki_four_times_an_hour_at_most() {
        assertEquals(600_000L, LeaguepediaSource.TEN_MINUTES_MILLIS)
        // A low floor, because the registry polls at the slowest floor among all
        // sources: a ten-minute floor here would have slowed the live Dota feed to it.
        assertEquals(2_000L, LeaguepediaSource().minIntervalMillis)
        assertEquals(setOf("league-of-legends"), LeaguepediaSource().gameIds)
    }
}
