package com.example

import com.example.data.source.LiquipediaSource
import com.example.data.source.LiquipediaTicker
import com.example.data.source.SourceOutcome
import com.example.data.source.SourceRequest
import com.example.data.remote.LiquipediaApiService
import com.example.data.remote.LiquipediaParseBody
import com.example.data.remote.LiquipediaParseResponse
import com.example.model.MatchState
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response

/**
 * The Liquipedia ticker is read from markup, so its parser is checked against markup:
 * real cards, captured from `Liquipedia:Matches`, trimmed only of images.
 */
class LiquipediaTickerTest {

    private val finishedCard = """
        <div class="match-ticker-card" data-match-timestamp="1797510600" data-match-timezone-offset="7200">
          <div class="match-ticker-card__header">
            <span class="match-info-countdown"><span class="timer-object timer-object-datetime-only" data-timestamp="1797510600" data-finished="finished" data-format="minimal"><span class="timer-object-date">14:30</span></span></span>
            <div>Playoffs - Bo3</div>
          </div>
          <div class="match-ticker-card__opponents">
            <div class="match-ticker-card__opponent winner">
              <div class="block-team"><span class="name team-name-dynamic"><a href="/counterstrike/ENVY" title="ENVY"><div class="team-shortname">ENVY</div><div class="team-name">ENVY</div></a></span></div>
              <div class="match-ticker-card__opponent-score">2</div>
            </div>
            <div class="match-ticker-card__opponent">
              <div class="block-team"><span class="name team-name-dynamic"><a href="/counterstrike/Eternal_Fire" title="Eternal Fire"><div class="team-shortname">EF</div><div class="team-name">Eternal Fire</div></a></span></div>
              <div class="match-ticker-card__opponent-score">0</div>
            </div>
          </div>
          <div class="match-ticker-card-tournament"><div class="match-ticker-card-tournament-wrapper"><a href="/counterstrike/DraculaN/Season_8">DraculaN Season 8</a></div></div>
          <div class="match-info-links"><a href="/counterstrike/Special:Stream/twitch/DraculaN_B">Watch now</a></div>
        </div>
    """.trimIndent()

    private val upcomingCard = """
        <div class="match-ticker-card" data-match-timestamp="1797521400" data-match-timezone-offset="7200">
          <div class="match-ticker-card__header">
            <span class="match-info-countdown"><span class="timer-object" data-timestamp="1797521400" data-format="minimal"><span class="timer-object-date">17:30</span></span></span>
            <div>Group Stage - Bo1</div>
          </div>
          <div class="match-ticker-card__opponents">
            <div class="match-ticker-card__opponent">
              <div class="block-team"><span class="name team-name-dynamic"><a href="/counterstrike/PURE" title="PURE"><div class="team-name">PURE</div></a></span></div>
              <div class="match-ticker-card__opponent-score"></div>
            </div>
            <div class="match-ticker-card__opponent">
              <div class="block-team"><span class="name team-name-dynamic"><a href="/counterstrike/Team_Nemesis" title="Team Nemesis"><div class="team-name">Team Nemesis</div></a></span></div>
              <div class="match-ticker-card__opponent-score"></div>
            </div>
          </div>
          <div class="match-ticker-card-tournament"><div class="match-ticker-card-tournament-wrapper">DraculaN Season 8</div></div>
        </div>
    """.trimIndent()

    /** A card the wiki marks LIVE, with a series score beside it. */
    private val liveCard = """
        <div class="match-ticker-card" data-match-timestamp="1797510600" data-match-timezone-offset="7200">
          <div class="match-ticker-card__header">
            <span class="match-info-countdown"><span class="timer-object" data-timestamp="1797510600" data-format="minimal"><span class="timer-object-date timer--hidden">14:30</span><span class="timer-object-countdown timer-object-countdown-live"><span class="timer-object-countdown-time">LIVE</span></span></span></span>
            <div>Playoffs - Bo3</div>
          </div>
          <div class="match-ticker-card__opponents">
            <div class="match-ticker-card__opponent">
              <div class="block-team"><span class="name"><a href="/counterstrike/Monte" title="Monte"><div class="team-name">Monte</div></a></span></div>
              <div class="match-ticker-card__opponent-score">1</div>
            </div>
            <div class="match-ticker-card__opponent">
              <div class="block-team"><span class="name"><a href="/counterstrike/B8" title="B8"><div class="team-name">B8</div></a></span></div>
              <div class="match-ticker-card__opponent-score">1</div>
            </div>
          </div>
          <div class="match-ticker-card-tournament"><div class="match-ticker-card-tournament-wrapper">DraculaN Season 8</div></div>
          <div class="match-info-links"><a href="/counterstrike/Special:Stream/kick/DraculaN_B">Watch now</a></div>
        </div>
    """.trimIndent()

    @Test
    fun `a finished card gives a final score, a winner and its competition`() {
        val match = LiquipediaTicker.parse(finishedCard, observedAtMillis = 1_800_000_000_000L).single()

        assertEquals(MatchState.FINISHED, match.status)
        assertEquals("ENVY", match.teamA.name)
        assertEquals("Eternal Fire", match.teamB.name)
        assertEquals(2, match.scoreA ?: -1)
        assertEquals(0, match.scoreB ?: -1)
        assertEquals(match.teamA.id, match.reportedWinnerTeamId)
        assertEquals("DraculaN Season 8", match.tournamentName)
        assertEquals("Playoffs", match.stage)
        assertEquals("Bo3", match.format)
        assertEquals(1_797_510_600_000L, match.scheduledAtMillis ?: -1L)
        assertEquals("counter-strike-2", match.gameId)
    }

    @Test
    fun `an upcoming card is scheduled and carries no score`() {
        val match = LiquipediaTicker.parse(upcomingCard, observedAtMillis = 1_800_000_000_000L).single()

        assertEquals(MatchState.SCHEDULED, match.status)
        assertNull(match.scoreA)
        assertNull(match.scoreB)
        assertNull(match.reportedWinnerTeamId)
        assertEquals("Group Stage", match.stage)
        assertEquals("Bo1", match.format)
    }

    @Test
    fun `a live card is a live row with no score, because the wiki cannot date its number`() {
        val match = LiquipediaTicker.parse(liveCard, observedAtMillis = 1_800_000_000_000L).single()

        assertEquals(MatchState.LIVE, match.status)
        assertNull("an undated in-progress score must not be shown", match.scoreA)
        assertNull(match.scoreB)
    }

    @Test
    fun `a header that is only a format reports the format and no stage`() {
        val formatOnly = finishedCard.replace("<div>Playoffs - Bo3</div>", "<div>Bo3</div>")
        val match = LiquipediaTicker.parse(formatOnly, 0L).single()

        assertEquals("", match.stage)
        assertEquals("Bo3", match.format)
    }

    @Test
    fun `a card missing a team is dropped rather than filled in`() {
        val oneSided = finishedCard.substringBefore("""<div class="match-ticker-card__opponent">""") + "</div></div>"
        assertTrue(LiquipediaTicker.parse(oneSided, 0L).isEmpty())
    }

    @Test
    fun `a page with no ticker yields nothing instead of an error`() {
        assertTrue(LiquipediaTicker.parse("<html><body>no matches</body></html>", 0L).isEmpty())
    }

    @Test
    fun `the same fixture keeps its id across polls even when its state moves`() {
        val scheduled = LiquipediaTicker.parse(upcomingCard, observedAtMillis = 1L).single()
        val nowLive = LiquipediaTicker.parse(
            upcomingCard.replace(
                "class=\"timer-object\"",
                "class=\"timer-object timer-object-countdown-live\""
            ),
            observedAtMillis = 2L
        ).single()

        assertEquals("a refresh must not look like a new match", scheduled.id, nowLive.id)
        assertEquals(MatchState.SCHEDULED, scheduled.status)
        assertEquals(MatchState.LIVE, nowLive.status)

        // Different teams are a different match: ids come from the fixture, not its slot.
        val other = LiquipediaTicker.parse(finishedCard, observedAtMillis = 3L).single()
        assertTrue(other.id != scheduled.id)
    }

    @Test
    fun `the row anchor is when the page was read, not a time the wiki did not send`() {
        val observedAt = 1_800_000_000_000L
        val match = LiquipediaTicker.parse(finishedCard, observedAtMillis = observedAt).single()
        assertEquals(observedAt, match.sourceUpdatedAtMillis ?: -1L)
    }

    @Test
    fun `entities in a team name are decoded`() {
        val escaped = finishedCard.replace("<div class=\"team-name\">Eternal Fire</div>", "<div class=\"team-name\">Eternal Fire &amp; Co</div>")
        val match = LiquipediaTicker.parse(escaped, 0L).single()
        assertEquals("Eternal Fire & Co", match.teamB.name)
    }

    @Test
    fun `one fetched page is reused for an hour instead of being polled`() = runBlocking {
        var calls = 0
        val dto = LiquipediaParseResponse(
            parse = LiquipediaParseBody(title = "Liquipedia:Matches", text = finishedCard)
        )
        val api = object : LiquipediaApiService {
            override suspend fun parseCounterStrikeMatches(
                action: String,
                format: String,
                formatVersion: Int,
                page: String,
                prop: String
            ): Response<LiquipediaParseResponse> {
                calls++
                return Response.success(dto)
            }
        }
        var now = 1_000_000L
        val source = LiquipediaSource(api = api, clock = { now })

        val first = source.fetch(SourceRequest(nowMillis = now))
        assertTrue(first is SourceOutcome.Answered)
        assertEquals(1, calls)

        // Ten minutes later the same page is served from memory: no second request.
        now += 600_000L
        val second = source.fetch(SourceRequest(nowMillis = now))
        assertTrue(second is SourceOutcome.Answered)
        assertEquals(1, calls)

        // After the hour the wiki is asked again.
        now += 3_600_000L
        source.fetch(SourceRequest(nowMillis = now))
        assertEquals(2, calls)

        // The row served from cache keeps the age it was read at.
        val cached = (second as SourceOutcome.Answered).payload.matches.single()
        assertEquals(1_000_000L, cached.sourceUpdatedAtMillis ?: -1L)
    }

    @Test
    fun `a page that no longer parses is a failure, not a quiet day`() = runBlocking {
        val api = object : LiquipediaApiService {
            override suspend fun parseCounterStrikeMatches(
                action: String,
                format: String,
                formatVersion: Int,
                page: String,
                prop: String
            ): Response<LiquipediaParseResponse> =
                Response.success(LiquipediaParseResponse(LiquipediaParseBody(text = "<div>redesigned</div>")))
        }
        val outcome = LiquipediaSource(api = api, clock = { 0L }).fetch(SourceRequest(nowMillis = 0L))
        assertTrue(outcome is SourceOutcome.Failed)
        assertNotNull((outcome as SourceOutcome.Failed).reason)
    }
}
