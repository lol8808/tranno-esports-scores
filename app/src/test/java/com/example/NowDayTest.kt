package com.example

import com.example.analysis.buildNowDay
import com.example.data.live.ConfirmedMatch
import com.example.data.live.FeedState
import com.example.data.merge.MatchMerger
import com.example.data.source.SourceMapping
import com.example.data.source.SourcePayload
import com.example.data.source.SourceStatus
import com.example.model.Match
import com.example.model.MatchState
import com.example.ui.components.Age
import com.example.ui.components.MatchWinner
import com.example.ui.components.ageOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * What the Now screen is allowed to claim.
 *
 * The builder is where the screen's facts come from, so these are the invariants the
 * review found broken: a row that appears twice, a failed source printed as an empty
 * day, a live clock with no anchor, and a loser that is never dimmed.
 */
class NowDayTest {

    private val now = 2_000_000L

    private fun match(
        id: String,
        status: MatchState,
        tagA: String = "SPIRIT",
        tagB: String = "FLCN",
        scoreA: Int? = null,
        scoreB: Int? = null,
        scheduledAtMillis: Long? = null,
        reportedWinner: String? = null,
        liveElapsedSeconds: Int? = null
    ): Match = SourceMapping.match(
        id = id,
        gameId = "dota2",
        teamA = SourceMapping.team(id = "$id-a", name = "Team Spirit", gameId = "dota2", tag = tagA),
        teamB = SourceMapping.team(id = "$id-b", name = "Falcons", gameId = "dota2", tag = tagB),
        status = status,
        tournamentName = "Test Cup",
        scheduledAtMillis = scheduledAtMillis,
        scoreA = scoreA,
        scoreB = scoreB,
        reportedWinnerTeamId = reportedWinner,
        liveElapsedSeconds = liveElapsedSeconds,
        sourceUpdatedAtMillis = now
    )

    private fun state(vararg matches: Match, statuses: List<SourceStatus> = emptyList()): FeedState =
        FeedState(
            matches = matches.map { ConfirmedMatch(it, setOf("a"), now) },
            statuses = statuses,
            lastSuccessAtMillis = now
        )

    private fun status(ok: Boolean, throttled: Boolean = false) = SourceStatus(
        sourceId = "a",
        displayName = "OpenDota",
        gameIds = setOf("dota2"),
        ok = ok,
        throttled = throttled
    )

    @Test
    fun `finished results read newest first`() {
        // Oldest-first put a fifteen-hour-old country fixture at the top of the board.
        val old = match(
            id = "old", status = MatchState.FINISHED, scoreA = 0, scoreB = 2,
            scheduledAtMillis = now - 15 * 3_600_000L
        )
        val recent = match(
            id = "recent", status = MatchState.FINISHED, scoreA = 2, scoreB = 1,
            scheduledAtMillis = now - 600_000L
        )
        val day = buildNowDay(
            state = state(old, recent),
            nowMillis = now,
            dateLabel = "Thursday 17 December",
            timezoneCity = "Cairo",
            timezoneAbbreviation = "EEST",
            followedTeamTags = emptySet()
        )
        assertEquals("recent", day.groups.first().matches.first().id)
    }

    @Test
    fun `inside a group the live row comes before a finished one, whatever the clock says`() {
        // Chronological order put yesterday's finished rows above what is happening now.
        val finishedEarly = match(
            id = "early", status = MatchState.FINISHED, scoreA = 2, scoreB = 1,
            scheduledAtMillis = now - 86_400_000L
        )
        val upcoming = match(
            id = "upcoming", status = MatchState.SCHEDULED,
            scheduledAtMillis = now + 3_600_000L
        )
        val day = buildNowDay(
            state = state(finishedEarly, upcoming),
            nowMillis = now,
            dateLabel = "Thursday 17 December",
            timezoneCity = "Cairo",
            timezoneAbbreviation = "EEST",
            followedTeamTags = emptySet()
        )
        val group = day.groups.first()
        assertEquals(MatchState.SCHEDULED, group.matches.first().state)
    }

    @Test
    fun `club fixtures with real crests are grouped above fixtures that have none`() {
        // The board opened on IESF national-team fixtures, and OpenDota's team list holds
        // clubs - so every row fell back to a letter tile and the screen showed no crest
        // at all. The ordering puts the groups that can show a crest first.
        fun fixture(id: String, game: String, logo: String?) = SourceMapping.match(
            id = id,
            gameId = game,
            teamA = SourceMapping.team(
                id = "$id-a", name = "Alpha", gameId = game, tag = "ALP", logoUrl = logo.orEmpty()
            ),
            teamB = SourceMapping.team(
                id = "$id-b", name = "Beta", gameId = game, tag = "BET", logoUrl = logo.orEmpty()
            ),
            status = MatchState.SCHEDULED,
            tournamentName = "Cup $game",
            scheduledAtMillis = now + 3_600_000L,
            sourceUpdatedAtMillis = now
        )

        val club = fixture("club", "dota2", "https://cdn.example/logo.png")
        val country = fixture("country", "cs2", null)

        val day = buildNowDay(
            state = state(club, country),
            nowMillis = now,
            dateLabel = "Thursday 17 December",
            timezoneCity = "Cairo",
            timezoneAbbreviation = "EEST",
            followedTeamTags = emptySet()
        )

        // "cs2" sorts before "dota2" alphabetically; the crest rule has to beat that.
        assertEquals("dota2", day.groups.first().id)
    }

    @Test
    fun `a followed match is listed once, under UP NEXT and not again in a group`() {
        val scheduled = match(
            id = "m1",
            status = MatchState.SCHEDULED,
            scheduledAtMillis = now + 3_600_000L
        )
        val day = buildNowDay(
            state = state(scheduled),
            nowMillis = now,
            dateLabel = "Thursday 17 December",
            timezoneCity = "Cairo",
            timezoneAbbreviation = "EEST",
            followedTeamTags = setOf("SPIRIT")
        )

        assertEquals(1, day.upNext.size)
        assertEquals("the same match must not also be a group row", 0, day.groups.sumOf { it.matches.size })
    }

    @Test
    fun `a match nobody follows stays in its group`() {
        val scheduled = match(id = "m1", status = MatchState.SCHEDULED, scheduledAtMillis = now + 3_600_000L)
        val day = buildNowDay(
            state = state(scheduled),
            nowMillis = now,
            dateLabel = "Thursday 17 December",
            timezoneCity = "Cairo",
            timezoneAbbreviation = "EEST",
            followedTeamTags = emptySet()
        )

        assertEquals(0, day.upNext.size)
        assertEquals(1, day.groups.sumOf { it.matches.size })
    }

    @Test
    fun `a failed source with nothing cached is a failure, not an empty day`() {
        val failed = FeedState(
            matches = emptyList(),
            statuses = listOf(status(ok = false)),
            lastAttemptAtMillis = now,
            consecutiveFailures = 1
        )
        val day = buildNowDay(
            state = failed,
            nowMillis = now,
            dateLabel = "Thursday 17 December",
            timezoneCity = "Cairo",
            timezoneAbbreviation = "EEST",
            followedTeamTags = emptySet()
        )

        assertTrue(day.sourcesFailedWithNothing)
        assertEquals(listOf("OpenDota"), day.failedSourceNames)
    }

    @Test
    fun `a rested source is not a failed source`() {
        val rested = FeedState(
            matches = emptyList(),
            statuses = listOf(status(ok = false, throttled = true)),
            lastAttemptAtMillis = now
        )
        val day = buildNowDay(
            state = rested,
            nowMillis = now,
            dateLabel = "Thursday 17 December",
            timezoneCity = "Cairo",
            timezoneAbbreviation = "EEST",
            followedTeamTags = emptySet()
        )

        assertFalse(day.sourcesFailedWithNothing)
        assertTrue(day.failedSourceNames.isEmpty())
    }

    @Test
    fun `a finished row knows which side won`() {
        val finished = match(
            id = "m1",
            status = MatchState.FINISHED,
            // A finished match needs the day it was played on: Today lists today, and a
            // record with no start has no day to belong to.
            scheduledAtMillis = now - 3_600_000L,
            scoreA = 2,
            scoreB = 1,
            // The winner is the id the source reported. A remote record with scores but
            // no named winner does not get one inferred from the score.
            reportedWinner = "m1-a"
        )
        val day = buildNowDay(
            state = state(finished),
            nowMillis = now,
            dateLabel = "Thursday 17 December",
            timezoneCity = "Cairo",
            timezoneAbbreviation = "EEST",
            followedTeamTags = emptySet()
        )

        val row = day.groups.flatMap { it.matches }.single()
        assertEquals(MatchWinner.A, row.winner)
    }

    @Test
    fun `a live row carries the clock the source reported, anchored to when it said so`() {
        val live = match(id = "m1", status = MatchState.LIVE, scoreA = 0, scoreB = 0, liveElapsedSeconds = 930)
        val day = buildNowDay(
            state = state(live),
            nowMillis = now,
            dateLabel = "Thursday 17 December",
            timezoneCity = "Cairo",
            timezoneAbbreviation = "EEST",
            followedTeamTags = emptySet()
        )

        val row = day.live.single()
        assertEquals(930, row.liveClockAnchorSeconds)
        assertEquals(now, row.liveClockAnchorMillis)
        assertTrue(row.liveClockRunning)
    }

    @Test
    fun `a live row with no reported match time has no clock`() {
        val live = match(id = "m1", status = MatchState.LIVE)
        val day = buildNowDay(
            state = state(live),
            nowMillis = now,
            dateLabel = "Thursday 17 December",
            timezoneCity = "Cairo",
            timezoneAbbreviation = "EEST",
            followedTeamTags = emptySet()
        )

        val row = day.live.single()
        assertNull("a clock must not start at zero", row.liveClockAnchorSeconds)
        assertFalse(row.liveClockRunning)
    }

    @Test
    fun `two sources that swapped the two teams still merge into one correct score`() {
        val fromA = SourceMapping.match(
            id = "a-1",
            gameId = "dota2",
            teamA = SourceMapping.team(id = "a-spirit", name = "Team Spirit", gameId = "dota2", tag = "SPIRIT"),
            teamB = SourceMapping.team(id = "a-flcn", name = "Falcons", gameId = "dota2", tag = "FLCN"),
            status = MatchState.FINISHED,
            scoreA = 2,
            scoreB = 1,
            reportedWinnerTeamId = "a-spirit"
        )
        // The same match, reported with the teams the other way round.
        val fromB = SourceMapping.match(
            id = "b-1",
            gameId = "dota2",
            teamA = SourceMapping.team(id = "b-flcn", name = "Falcons", gameId = "dota2", tag = "FLCN"),
            teamB = SourceMapping.team(id = "b-spirit", name = "Team Spirit", gameId = "dota2", tag = "SPIRIT"),
            status = MatchState.FINISHED,
            scoreA = 1,
            scoreB = 2,
            reportedWinnerTeamId = "b-spirit"
        )

        val report = MatchMerger().merge(
            listOf(
                "a" to SourcePayload(matches = listOf(fromA)),
                "b" to SourcePayload(matches = listOf(fromB))
            )
        )

        val merged = report.matches.single().match
        assertEquals("Spirit's score must stay on Spirit's side", 2, merged.scoreA)
        assertEquals(1, merged.scoreB)
        assertEquals("a swapped winner must land on the right team", "a-spirit", merged.reportedWinnerTeamId)
        assertEquals(0, report.conflictCount)
    }

    @Test
    fun `an age is a unit and a count, so the sentence can be written in any language`() {
        val anchor = 1_000_000L
        assertEquals(Age(Age.Unit.NOW, 0L), ageOf(anchor, anchor + 1_000L))
        assertEquals(Age(Age.Unit.SECONDS, 30L), ageOf(anchor, anchor + 30_000L))
        assertEquals(Age(Age.Unit.MINUTES, 4L), ageOf(anchor, anchor + 4 * 60_000L))
        assertEquals(Age(Age.Unit.HOURS, 3L), ageOf(anchor, anchor + 3 * 3_600_000L))
        assertNull(ageOf(null, anchor))
    }
}
