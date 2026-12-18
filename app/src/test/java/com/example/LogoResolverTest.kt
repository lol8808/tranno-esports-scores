package com.example

import com.example.data.catalog.TeamLogos
import com.example.model.Team
import com.example.ui.components.crestLabel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The team id -> logo join, and the label a tile shows when there is no logo to draw.
 *
 * Both are load-bearing: an id the join has never been asked about is a crest that never
 * appears, and an id it has answered for with nothing must not be asked again on every
 * refresh.
 */
class LogoResolverTest {

    private fun team(tag: String, name: String) = Team(
        id = "opendota-team-1",
        name = name,
        tag = tag,
        region = "",
        primaryColor = androidx.compose.ui.graphics.Color(0xFF00E5FF),
        rank = 0,
        winLoss = "",
        gameId = "dota2"
    )

    @Test
    fun an_answer_with_no_logo_is_an_answer_and_stops_the_resolver_asking() {
        // A distinct id per test: the join is a process-wide cache, and these tests
        // share it.
        assertFalse(TeamLogos.isKnown("opendota-team-770001"))
        TeamLogos.recordMissing("opendota-team-770001")
        assertTrue(TeamLogos.isKnown("opendota-team-770001"))
        assertEquals("", TeamLogos.forId("opendota-team-770001"))
    }

    @Test
    fun a_logo_arriving_after_a_miss_replaces_it() {
        TeamLogos.recordMissing("opendota-team-770002")
        TeamLogos.record("opendota-team-770002", "https://cdn.example/kalm.png", "Kalm")
        assertEquals("https://cdn.example/kalm.png", TeamLogos.forId("opendota-team-770002"))
        assertEquals("Kalm", TeamLogos.tagFor("opendota-team-770002"))
    }

    @Test
    fun a_blank_url_is_not_recorded_as_a_logo() {
        TeamLogos.record("opendota-team-770003", "   ", "ZZ")
        assertEquals("", TeamLogos.forId("opendota-team-770003"))
        assertEquals("ZZ", TeamLogos.tagFor("opendota-team-770003"))
    }

    @Test
    fun the_tile_reads_the_providers_own_tag() {
        // HULIGANI's tag is "HU", TORONTOTOKYO's is "TORONTO", Kalmychata's is "Kalm".
        assertEquals("HU", crestLabel(team(tag = "HU", name = "HULIGANI")))
        assertEquals("TORONTO", crestLabel(team(tag = "TORONTO", name = "TORONTOTOKYO Team")))
        assertEquals("KALM", crestLabel(team(tag = "Kalm", name = "Kalmychata")))
    }

    @Test
    fun with_no_tag_the_tile_falls_back_to_the_name() {
        assertEquals("GG", crestLabel(team(tag = "", name = "Gaimin Gladiators")))
        assertEquals("?", crestLabel(team(tag = "  ", name = "")))
    }
}
