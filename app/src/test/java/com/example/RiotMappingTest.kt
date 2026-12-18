package com.example

import com.example.data.remote.CentralDataPayload
import com.example.data.remote.GraphQlResponse
import com.example.data.remote.SeriesStatePayload
import com.example.data.source.RiotMapping
import com.example.model.MatchState
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The Riot mapping, checked against the exact responses the endpoints returned.
 *
 * These bytes are the point: a parser written against a guessed shape is how a source
 * ends up returning empty lists that look like a quiet day. Each payload below is a
 * response that came back from api-op.grid.gg on 2026-12-17.
 */
class RiotMappingTest {

    private val moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()

    /** Central Data, one series, trimmed to the fields the query asks for. */
    private val centralDataJson = """
        {"data":{"allSeries":{"totalCount":15,"edges":[{"node":{"id":"3027943",
        "startTimeScheduled":"2026-12-16T20:00:00Z","type":"ESPORTS",
        "updatedAt":"2026-12-16T18:00:00Z",
        "title":{"id":"6","name":"Valorant","nameShortened":"val"},
        "teams":[{"baseInfo":{"id":"446","name":"9z Globant"}},{"baseInfo":{"id":"59771","name":"Leones"}}],
        "tournament":{"id":"834365","name":"Latin America - LATAM Qualifier Finals (Regional Finals: Regional Finals)"}}}]}}}
    """.trimIndent()

    /** A League series, which is the other title this key covers. */
    private val leagueSeriesJson = """
        {"data":{"allSeries":{"totalCount":1,"edges":[{"node":{"id":"562389",
        "startTimeScheduled":"2022-05-09T17:00:00Z","type":"ESPORTS",
        "updatedAt":"2025-05-26T11:05:25Z",
        "title":{"id":"3","name":"League of Legends","nameShortened":"lol"},
        "tournament":{"id":"106016","name":"Challengers DACH - Split 2"},
        "teams":[{"baseInfo":{"name":"ALTERNATE aTTaX"}},{"baseInfo":{"name":"Other Team"}}]}}]}}}
    """.trimIndent()

    /** Series State, a finished series. */
    private val finishedStateJson = """
        {"data":{"seriesState":{"id":"3027943","format":"best-of-5","started":true,"finished":true,
        "startedAt":"2026-12-16T19:47:25.261Z","updatedAt":"2026-12-16T22:47:51.987Z",
        "teams":[{"name":"9z Globant","won":true,"score":3},{"name":"Leones","won":false,"score":0}]}}}
    """.trimIndent()

    /** Series State, a live series. */
    private val liveStateJson = """
        {"data":{"seriesState":{"id":"6","title":{"nameShortened":"val"},"started":true,"finished":false,
        "startedAt":"2026-12-17T12:24:21.598Z","updatedAt":"2026-12-17T15:26:27.003Z",
        "teams":[{"name":"VAL-1","score":1},{"name":"VAL-2","score":1}]}}}
    """.trimIndent()

    private fun central(): GraphQlResponse<CentralDataPayload> =
        moshi.adapter<GraphQlResponse<CentralDataPayload>>(
            com.squareup.moshi.Types.newParameterizedType(
                GraphQlResponse::class.java,
                CentralDataPayload::class.java
            )
        ).fromJson(centralDataJson)!!

    private fun state(json: String): GraphQlResponse<SeriesStatePayload> =
        moshi.adapter<GraphQlResponse<SeriesStatePayload>>(
            com.squareup.moshi.Types.newParameterizedType(
                GraphQlResponse::class.java,
                SeriesStatePayload::class.java
            )
        ).fromJson(json)!!

    @Test
    fun `a fixture keeps its teams, tournament and scheduled start`() {
        val node = central().data!!.allSeries!!.edges!!.single().node!!
        val fixture = RiotMapping.fixture(node)!!

        assertEquals("riot-series-3027943", fixture.id)
        assertEquals("9z Globant", fixture.teamA.name)
        assertEquals("Leones", fixture.teamB.name)
        assertTrue(fixture.tournamentName.startsWith("Latin America"))
        assertEquals(MatchState.SCHEDULED, fixture.status)
        // 2026-12-16T20:00:00Z
        assertEquals(1_797_451_200_000L, fixture.scheduledAtMillis)
        // title.id 6 is Valorant, and a schedule row carries its own anchor.
        assertEquals("valorant", fixture.gameId)
        assertEquals("valorant", fixture.teamA.gameId)
        assertEquals(1_797_444_000_000L, fixture.sourceUpdatedAtMillis)
    }

    @Test
    fun `a League series is attributed to League, not left unattributed`() {
        val node = moshi.adapter<GraphQlResponse<CentralDataPayload>>(
            com.squareup.moshi.Types.newParameterizedType(
                GraphQlResponse::class.java,
                CentralDataPayload::class.java
            )
        ).fromJson(leagueSeriesJson)!!.data!!.allSeries!!.edges!!.single().node!!
        val fixture = RiotMapping.fixture(node)!!

        assertEquals("league-of-legends", fixture.gameId)
        assertEquals("Challengers DACH - Split 2", fixture.tournamentName)
        // updatedAt from 2025-05-26T11:05:25Z, the schedule row's own anchor.
        assertEquals(1_748_257_525_000L, fixture.sourceUpdatedAtMillis)
    }

    @Test
    fun `a title the key does not cover stays unattributed`() {
        val uncovered = com.example.data.remote.SeriesNode(
            id = "1",
            startTimeScheduled = "2026-12-16T20:00:00Z",
            title = com.example.data.remote.SeriesTitle(id = "1", name = "CSGO", nameShortened = "csgo"),
            teams = listOf(
                com.example.data.remote.SeriesTeamRef(com.example.data.remote.TeamBaseInfo(id = "a", name = "Alpha")),
                com.example.data.remote.SeriesTeamRef(com.example.data.remote.TeamBaseInfo(id = "b", name = "Beta"))
            )
        )
        assertEquals("", RiotMapping.fixture(uncovered)!!.gameId)
    }

    @Test
    fun `the title ids this key covers map to the app's games`() {
        assertEquals("league-of-legends", com.example.data.source.RiotTitle.gameIdForTitleId("3"))
        assertEquals("valorant", com.example.data.source.RiotTitle.gameIdForTitleId("6"))
        assertNull(com.example.data.source.RiotTitle.gameIdForTitleId("1"))
        // Series State names the game only by its shortened code.
        assertEquals("league-of-legends", com.example.data.source.RiotTitle.gameIdForCode("lol"))
        assertEquals("valorant", com.example.data.source.RiotTitle.gameIdForCode("VAL"))
    }

    @Test
    fun `a finished series carries its series score, its winner and its anchor`() {
        val node = central().data!!.allSeries!!.edges!!.single().node!!
        val fixture = RiotMapping.fixture(node)!!
        val finished = RiotMapping.applyState(fixture, state(finishedStateJson).data!!.seriesState!!)!!

        assertEquals(MatchState.FINISHED, finished.status)
        assertEquals(3, finished.scoreA)
        assertEquals(0, finished.scoreB)
        assertEquals(fixture.teamA.id, finished.reportedWinnerTeamId)
        assertEquals("best-of-5", finished.format)
        // updatedAt is the row's anchor: 2026-12-16T22:47:51.987Z
        assertEquals(1_797_461_271_987L, finished.sourceUpdatedAtMillis)
        // A finished series has no running clock.
        assertNull(finished.liveElapsedSeconds)
    }

    @Test
    fun `a live series is live, level, and dated by its own update time`() {
        val live = RiotMapping.applyState(
            fixture(id = "6"),
            state(liveStateJson).data!!.seriesState!!
        )!!

        assertEquals(MatchState.LIVE, live.status)
        // The state's own title code fills the game in even when the fixture had none.
        assertEquals("valorant", live.gameId)
        assertEquals(1, live.scoreA)
        assertEquals(1, live.scoreB)
        assertNull("nobody has won yet", live.reportedWinnerTeamId)
        assertEquals(1_797_521_187_003L, live.sourceUpdatedAtMillis)
    }

    @Test
    fun `an invalid series is not rendered at all`() {
        val invalid = state(finishedStateJson).data!!.seriesState!!.copy(valid = false)
        assertNull(RiotMapping.applyState(fixture(id = "3027943"), invalid))
    }

    @Test
    fun `a series that has not begun is not worth asking about`() {
        val fixture = RiotMapping.fixture(central().data!!.allSeries!!.edges!!.single().node!!)!!
        val justBefore = fixture.scheduledAtMillis!! - 3_600_000L
        assertFalse(RiotMapping.couldBeUnderway(fixture, justBefore))
        assertTrue(RiotMapping.couldBeUnderway(fixture, fixture.scheduledAtMillis!! + 60_000L))
    }

    @Test
    fun `both ISO forms the two endpoints use are parsed`() {
        assertEquals(1_797_451_200_000L, RiotMapping.parseIso("2026-12-16T20:00:00Z"))
        assertEquals(1_797_461_271_987L, RiotMapping.parseIso("2026-12-16T22:47:51.987Z"))
        assertNull(RiotMapping.parseIso(null))
        assertNull(RiotMapping.parseIso("not a time"))
    }

    private fun fixture(id: String) = com.example.data.source.SourceMapping.match(
        id = RiotMapping.matchId(id),
        gameId = "",
        teamA = com.example.data.source.SourceMapping.team(id = "a", name = "Alpha", gameId = ""),
        teamB = com.example.data.source.SourceMapping.team(id = "b", name = "Beta", gameId = ""),
        status = MatchState.SCHEDULED,
        scheduledAtMillis = 1_797_451_200_000L
    )
}
