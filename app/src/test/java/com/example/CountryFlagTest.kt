package com.example

import com.example.analysis.crest
import com.example.data.catalog.CountryFlags
import com.example.model.Team
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A national side's mark is its flag, and a club never gets one.
 *
 * The dangerous half is the mapping: provider tags are not IOC codes and not ISO codes,
 * so the country is matched by name and every name here is one the live feed actually
 * prints.
 */
class CountryFlagTest {

    private fun team(name: String, tag: String, logoUrl: String = "") = Team(
        id = "opendota-team-1",
        name = name,
        tag = tag,
        region = "",
        primaryColor = androidx.compose.ui.graphics.Color(0xFF00E5FF),
        rank = 0,
        winLoss = "",
        gameId = "dota2",
        logoUrl = logoUrl
    )

    @Test
    fun every_national_side_in_the_feed_resolves_to_its_own_country() {
        // name -> ISO alpha-2, checked one by one against the live feed's team names.
        val expected = mapOf(
            "Belarus" to "by",
            "Chile" to "cl",
            "Egypt" to "eg",
            "Greece" to "gr",
            "Indonesia" to "id",
            "Kazakhstan" to "kz",
            "Mongolia" to "mn",
            "New Zealand" to "nz",
            "North Macedonia" to "mk",
            "South Africa" to "za",
            "Venezuela" to "ve"
        )
        expected.forEach { (name, iso) ->
            assertEquals(name, iso, CountryFlags.isoFor(name))
            assertEquals("https://flagcdn.com/w80/$iso.png", CountryFlags.flagUrlFor(name))
        }
    }

    @Test
    fun indonesia_is_not_india_however_the_provider_tags_it() {
        // The feed tags Indonesia "IND", which is India's IOC code. The name decides.
        assertEquals("id", CountryFlags.isoFor("Indonesia"))
        assertEquals("in", CountryFlags.isoFor("India"))
    }

    @Test
    fun a_club_that_contains_a_country_name_is_not_a_national_side() {
        assertNull(CountryFlags.flagUrlFor("InterActive Philippines"))
        assertNull(CountryFlags.flagUrlFor("Team Liquid"))
        assertNull(CountryFlags.flagUrlFor("HULIGANI"))
        assertNull(CountryFlags.flagUrlFor("V"))
        assertNull(CountryFlags.flagUrlFor(""))
    }

    @Test
    fun the_name_match_ignores_case_and_stray_spaces() {
        assertEquals("za", CountryFlags.isoFor("  south   africa "))
        assertEquals("nz", CountryFlags.isoFor("NEW ZEALAND"))
    }

    @Test
    fun a_national_side_gets_a_flag_and_a_club_keeps_its_crest() {
        val egypt = team("Egypt", "EGY").crest()
        assertTrue(egypt!!.isFlag)
        assertEquals("https://flagcdn.com/w80/eg.png", egypt.logoUrl)
        // The letters stay behind the flag as its loading and failure state.
        assertEquals("EGY", egypt.monogram)

        val club = team("HULIGANI", "HU", logoUrl = "https://cdn.example/huligani.png").crest()
        assertFalse(club!!.isFlag)
        assertEquals("https://cdn.example/huligani.png", club.logoUrl)

        val bare = team("Kalmychata", "Kalm").crest()
        assertFalse(bare!!.isFlag)
        assertNull(bare.logoUrl)
        assertEquals("KALM", bare.monogram)
    }
}
