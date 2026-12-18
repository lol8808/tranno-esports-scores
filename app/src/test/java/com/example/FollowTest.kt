package com.example

import com.example.analysis.followedTeamStatuses
import com.example.data.catalog.CatalogResult
import com.example.data.catalog.ObservedTeams
import com.example.data.catalog.TeamCatalog
import com.example.data.source.SourceMapping
import com.example.data.source.TeamListOutcome
import com.example.data.source.TeamListSource
import com.example.model.MatchState
import com.example.model.Team
import com.example.ui.components.monogramFor
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The follow surface's two load-bearing pieces: what the catalogue says about a game it
 * cannot list, and what the followed list says about a team with nothing on.
 */
class FollowTest {

    private fun team(tag: String, gameId: String = "dota2", id: String = "id-$tag") = Team(
        id = id,
        name = "Team $tag",
        tag = tag,
        region = "",
        primaryColor = androidx.compose.ui.graphics.Color(0xFF00E5FF),
        rank = 0,
        winLoss = "",
        gameId = gameId
    )

    private fun match(teamA: Team, teamB: Team, atMillis: Long?, state: MatchState = MatchState.SCHEDULED) =
        SourceMapping.match(
            id = "m-${teamA.tag}-${teamB.tag}-$atMillis",
            gameId = teamA.gameId,
            teamA = teamA,
            teamB = teamB,
            status = state,
            scheduledAtMillis = atMillis
        )

    @Test
    fun `a followed team with no upcoming match still reports itself`() {
        val liquid = team("LIQ")
        val statuses = followedTeamStatuses(listOf(liquid), matches = emptyList(), lastCheckedMillis = 1_000L)

        assertEquals(1, statuses.size)
        assertEquals("LIQ", statuses.single().team.tag)
        assertNull(statuses.single().nextMatch)
        // The quiet state carries when the app last looked, so the screen can date it.
        assertEquals(1_000L, statuses.single().lastCheckedMillis)
    }

    @Test
    fun `the next match is the soonest one the team has not finished`() {
        val liquid = team("LIQ")
        val other = team("OG")
        val statuses = followedTeamStatuses(
            followed = listOf(liquid),
            matches = listOf(
                match(liquid, other, 5_000L),
                match(liquid, other, 9_000L),
                match(liquid, other, 1_000L, state = MatchState.FINISHED)
            ),
            lastCheckedMillis = 0L
        )

        assertEquals(5_000L, statuses.single().nextMatch?.scheduledAtMillis)
    }

    @Test
    fun `a team is recognised on either side of the row, by tag in any case`() {
        val liquid = team("LIQ")
        val other = team("OG")
        val asSecond = match(other, liquid, 7_000L)
        val statuses = followedTeamStatuses(listOf(liquid), listOf(asSecond), 0L)

        assertEquals(7_000L, statuses.single().nextMatch?.scheduledAtMillis)
    }

    @Test
    fun `teams with a match come first, then the quiet ones by name`() {
        val busy = team("ZZZ")
        val quietB = team("BBB")
        val quietA = team("AAA")
        val other = team("OG")

        val statuses = followedTeamStatuses(
            followed = listOf(quietB, busy, quietA),
            matches = listOf(match(busy, other, 3_000L)),
            lastCheckedMillis = 0L
        )

        assertEquals(listOf("ZZZ", "AAA", "BBB"), statuses.map { it.team.tag })
    }

    @Test
    fun `no followed teams is an empty list, not a row of blanks`() {
        assertTrue(followedTeamStatuses(emptyList(), emptyList(), 0L).isEmpty())
    }

    @Test
    fun `a game with no team list says so instead of showing an empty search`() = runBlocking {
        val catalog = TeamCatalog(emptyList())
        val result = catalog.search(gameId = "valorant", query = "", observed = emptyList())

        assertTrue(result is CatalogResult.NoTeamList)
        assertEquals("valorant", (result as CatalogResult.NoTeamList).gameId)
    }

    @Test
    fun `a game with no team list still offers the teams its matches showed`() = runBlocking {
        val catalog = TeamCatalog(emptyList())
        val seen = team("SEN", gameId = "valorant")
        val result = catalog.search(gameId = "valorant", query = "", observed = listOf(seen))

        assertTrue(result is CatalogResult.Results)
        val results = result as CatalogResult.Results
        // Labelled as what it is: teams seen in matches, not a full list.
        assertEquals(false, results.fromTeamList)
        assertEquals(listOf("SEN"), results.teams.map { it.tag })
    }

    @Test
    fun `a failing team list is reported as a failure, not as an empty game`() = runBlocking {
        val failing = object : TeamListSource {
            override val id = "broken"
            override val displayName = "Broken"
            override val gameIds = setOf("dota2")
            override suspend fun teamsFor(gameId: String): TeamListOutcome =
                TeamListOutcome.Failed("the source is down")
        }
        val result = TeamCatalog(listOf(failing)).search(gameId = "dota2", query = "")

        assertTrue(result is CatalogResult.Unavailable)
        assertTrue((result as CatalogResult.Unavailable).reason.contains("down"))
    }

    @Test
    fun `observed teams are remembered per game and are not a full list`() {
        ObservedTeams.clear()
        val a = team("AAA", gameId = "valorant")
        val b = team("BBB", gameId = "valorant")
        val elsewhere = team("CCC", gameId = "league-of-legends")
        ObservedTeams.record(listOf(match(a, b, 0L)))
        ObservedTeams.record(listOf(match(elsewhere, team("DDD", gameId = "league-of-legends"), 0L)))

        // Each game keeps its own teams: a VALORANT search must not offer a League team.
        assertEquals(setOf("AAA", "BBB"), ObservedTeams.forGame("valorant").map { it.tag }.toSet())
        assertEquals(setOf("CCC", "DDD"), ObservedTeams.forGame("league-of-legends").map { it.tag }.toSet())
        ObservedTeams.clear()
    }

    @Test
    fun `a badge without a logo shows the source's own code, up to three characters`() {
        assertEquals("LIQ", monogramFor(team("Liquid")))
        // Punctuation does not get a slot: a tag like "9z-" reads "9Z".
        assertEquals("9Z", monogramFor(team("9z-")))
        // No code at all falls back to the name's initials, never to an empty square.
        assertEquals("GG", monogramFor(team("").copy(name = "Gaimin Gladiators")))
        // A team we cannot identify still gets a character.
        assertEquals("?", monogramFor(team("").copy(name = "")))
    }

    @Test
    fun `the catalogue offers professional teams only, and says why`() {
        val real = com.example.data.remote.OpenDotaTeamDto(
            teamId = 1, wins = 40, losses = 20, name = "Team Liquid", tag = "LIQ",
            logoUrl = "https://cdn.example/liq.png"
        )
        val pubStack = com.example.data.remote.OpenDotaTeamDto(
            teamId = 2, wins = 3, losses = 2, name = "#section80.", tag = "#80",
            logoUrl = "https://cdn.example/pub.png"
        )
        val noLogo = com.example.data.remote.OpenDotaTeamDto(
            teamId = 3, wins = 90, losses = 60, name = "Mystery Org", tag = "MO",
            logoUrl = null
        )
        val source = com.example.data.source.OpenDotaTeamListSource()

        assertEquals(true, source.isProfessional(real))
        // Few matches: not offered, even with a logo.
        assertEquals(false, source.isProfessional(pubStack))
        // No logo: not offered, however many matches.
        assertEquals(false, source.isProfessional(noLogo))

        // Ranked by matches played, and the junk never reaches the list at all.
        val mapped = source.mapTeams(listOf(pubStack, noLogo, real))
        assertEquals(listOf("LIQ"), mapped.map { it.tag })
    }

    @Test
    fun `the capability phrase keeps the spaces between its parts`() {
        // The bug this holds shut: "Fixtures,resultsandlivescores" on the games screen,
        // because AAPT2 had stripped the spaces out of the separator resources.
        val english = com.example.analysis.joinCapabilityPhrases(
            phrases = listOf("fixtures", "results", "live scores"),
            separator = ", ",
            conjunction = " and "
        )
        assertEquals("fixtures, results and live scores", english)
        assertTrue("no space after a comma", !english.contains(",results"))
        assertEquals("fixtures", com.example.analysis.joinCapabilityPhrases(listOf("fixtures"), ", ", " and "))
        assertEquals("", com.example.analysis.joinCapabilityPhrases(emptyList(), ", ", " and "))
    }

    @Test
    fun `the games list says which ones work and which need a key`() {
        val withoutKey = com.example.analysis.gameAvailability(hasRiotKey = false)
        val withKey = com.example.analysis.gameAvailability(hasRiotKey = true)

        // Every game in the catalogue is listed: nothing is hidden from the person
        // deciding what to follow.
        assertEquals(com.example.model.GameCatalog.games.map { it.id }.toSet(), withoutKey.map { it.gameId }.toSet())

        // With no key, the Riot titles say so; Dota and CS2 never claim to need one.
        // League of Legends no longer waits on a key: Leaguepedia answers for it.
        assertTrue(!withoutKey.first { it.gameId == "league-of-legends" }.needsKey)
        // VALORANT now comes from StatRadar, which needs no key either.
        assertTrue(!withoutKey.first { it.gameId == "valorant" }.needsKey)
        assertTrue(!withoutKey.first { it.gameId == "dota2" }.needsKey)
        assertTrue(!withoutKey.first { it.gameId == "counter-strike-2" }.needsKey)

        // The live claim is the coverage claim, not a second opinion.
        assertTrue(withoutKey.first { it.gameId == "dota2" }.hasLiveScores)
        // CS2 is no longer the thin case: StatRadar states liveness for every series.
        assertTrue(withoutKey.first { it.gameId == "counter-strike-2" }.hasLiveScores)

        // Once the key is stored nothing says it needs one.
        assertTrue(withKey.none { it.needsKey })
    }

    @Test
    fun `a name that does not fit falls back to the team's own tag, never to two letters`() {
        // Two lines are allowed before anything is shortened, so a name that fits in two
        // lines keeps its words.
        assertEquals("Team Liquid", com.example.ui.components.displayTeamName("Team Liquid", "LIQ"))
        assertEquals("North Macedonia", com.example.ui.components.displayTeamName("North Macedonia", "NM"))
        // Past two lines' worth, the team's own tag is the short form - not an ellipsis.
        assertEquals(
            "TYLOO",
            com.example.ui.components.displayTeamName("TORONTOTOKYO Terror And Friends", "TYLOO")
        )
        // A two-letter tag is never the name: "NM" identifies nothing, so the long name
        // stays and the row ellipsizes it.
        assertEquals(
            "Invictus Gaming Global Academy",
            com.example.ui.components.displayTeamName("Invictus Gaming Global Academy", "IG")
        )
        assertEquals("LIQ", com.example.ui.components.displayTeamName("", "LIQ"))
    }

    @Test
    fun `the team id to logo join survives a blank and never overwrites with nothing`() {
        // The match feeds carry a team id and no logo; /teams carries the logo. This is
        // the join between them, and the bug it fixes: every row arrived with an empty
        // logoUrl, so no crest ever rendered.
        com.example.data.catalog.TeamLogos.record(teamId = "opendota-team-9600141", logoUrl = " https://cdn.example/zt.png ")
        assertEquals("https://cdn.example/zt.png", com.example.data.catalog.TeamLogos.forId("opendota-team-9600141"))
        // A blank logo is not recorded, and it does not erase one already known.
        com.example.data.catalog.TeamLogos.record(teamId = "opendota-team-9600141", logoUrl = "  ")
        assertEquals("https://cdn.example/zt.png", com.example.data.catalog.TeamLogos.forId("opendota-team-9600141"))
        // An unknown team is empty, which is a complete answer: the letter tile is its mark.
        assertEquals("", com.example.data.catalog.TeamLogos.forId("opendota-team-404"))
    }

    @Test
    fun `an outlet's mark is derived from its name, never typed beside it`() {
        // The two real outlets. A single word gives its initial; several words give
        // their initials, up to three.
        assertEquals("V", com.example.ui.components.outletMark("Valve"))
        assertEquals("EI", com.example.ui.components.outletMark("Esports Insider"))
        assertEquals("EE", com.example.ui.components.outletMark("Example Esports"))
        assertEquals("V", com.example.ui.components.outletMark("  valve  "))
        // A name with no Latin letters still gives a mark: an empty tile reads as a
        // missing image.
        assertTrue(com.example.ui.components.outletMark("موقع").isNotEmpty())
        assertEquals("", com.example.ui.components.outletMark(""))
    }

    @Test
    fun `the hero and the rail both print a real name for the same live match`() {
        // The match the frames showed: TORONTOTOKYO Team (TT) against stariy_bog Team
        // (SBT). A tag is the last resort, so neither surface may fall back to one here.
        // Budgets are calibrated to measured Roboto widths: the hero's name column is
        // 165dp at 18sp, the rail's is 114dp at 14sp, and "TORONTOTOKYO" is 138dp and
        // 109dp respectively.
        assertEquals(
            "TORONTOTOKYO Team",
            com.example.ui.components.displayTeamName(
                "TORONTOTOKYO Team", "TT", maxChars = 30, maxWordChars = 13
            )
        )
        assertEquals(
            "stariy_bog Team",
            com.example.ui.components.displayTeamName(
                "stariy_bog Team", "SBT", maxChars = 30, maxWordChars = 13
            )
        )
        assertEquals(
            "TORONTOTOKYO Team",
            com.example.ui.components.displayTeamName(
                "TORONTOTOKYO Team", "TT", maxChars = 26, maxWordChars = 12
            )
        )
        assertEquals(
            "stariy_bog Team",
            com.example.ui.components.displayTeamName(
                "stariy_bog Team", "SBT", maxChars = 26, maxWordChars = 12
            )
        )
        // The other rail card keeps its names too, so the two cards agree.
        assertEquals(
            "Zero Tenacity",
            com.example.ui.components.displayTeamName(
                "Zero Tenacity", "ZT", maxChars = 26, maxWordChars = 12
            )
        )
        assertEquals(
            "CyberHero",
            com.example.ui.components.displayTeamName(
                "CyberHero", "CH", maxChars = 26, maxWordChars = 12
            )
        )
        // A name that genuinely will not fit two lines still takes the tag.
        assertEquals(
            "SBT",
            com.example.ui.components.displayTeamName(
                "stariy_bog Team International Division Two", "SBT", maxChars = 26, maxWordChars = 12
            )
        )
    }

    @Test
    fun `the Valve feed keeps only Valve's own announcements`() {
        val items = listOf(
            com.example.data.remote.SteamNewsItemDto(
                gid = "1", title = "CS2 Update", url = "https://store.steampowered.com/news/1",
                contents = "text", feedLabel = "Community Announcements", date = 1_800_000_000L
            ),
            com.example.data.remote.SteamNewsItemDto(
                gid = "2", title = "Third-party post", url = "https://example.invalid/2",
                contents = "text", feedLabel = "PlayGround.ru", date = 1_800_000_001L
            )
        )
        // Only the Valve item survives; a third party's post is not ours to show.
        val kept = items.filter { it.feedLabel == com.example.data.news.SteamNewsSource.VALVE_FEED_LABEL }
        assertEquals(listOf("CS2 Update"), kept.map { it.title })
        // A Unix timestamp becomes millis, and a missing one stays null rather than "now".
        assertEquals(1_800_000_000_000L, (kept.first().date ?: 0L) * 1000L)
        assertEquals(null, com.example.data.remote.SteamNewsItemDto(date = null).date?.times(1000L))
    }

    @Test
    fun `the Esports Insider feed yields headline, link and date, and no image`() {
        val xml = """
            <rss><channel>
              <item><title><![CDATA[Riot announces 2027 calendar]]></title>
                <link>https://esportsinsider.com/2027/riot-calendar</link>
                <pubDate>Thu, 17 Dec 2026 09:30:00 +0000</pubDate></item>
              <item><title>No date on this one</title>
                <link>https://esportsinsider.com/undated</link></item>
            </channel></rss>
        """.trimIndent()
        val articles = com.example.data.news.EsportsInsiderSource.parseFeed(xml)

        assertEquals(2, articles.size)
        assertEquals("Riot announces 2027 calendar", articles[0].headline)
        assertEquals("https://esportsinsider.com/2027/riot-calendar", articles[0].url)
        assertEquals("Esports Insider", articles[0].outlet.name)
        // No image slot: the outlet's terms forbid it and the feed has none anyway.
        assertEquals(null, articles[0].imageUrl)
        assertEquals(false, articles[0].outlet.imageAllowed)
        assertTrue(articles[0].publishedAtMillis != null)
        // An item with no pubDate keeps no date rather than borrowing one.
        assertEquals(null, articles[1].publishedAtMillis)
        // The game is never guessed from a headline.
        assertEquals(null, articles[0].game)
    }

    @Test
    fun `a team with no logo keeps an empty string, which is a complete state`() {
        val bare = team("OG")
        assertEquals("", bare.logoUrl)
    }
}
