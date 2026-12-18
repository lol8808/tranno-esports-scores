package com.example

import com.example.analysis.NexusCadenceBand
import com.example.analysis.NexusCapability
import com.example.analysis.NexusCoverage
import com.example.data.source.NexusSources
import com.example.model.GameCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Coverage is the app's claim about itself, so it is checked like data: every game in
 * the catalogue has an entry, no entry claims a capability its adapter does not fill,
 * and the live surface is derived rather than listed.
 */
class CoverageTest {

    @Test
    fun `coverage covers exactly the games the catalogue can serve`() {
        assertEquals(
            GameCatalog.games.map { it.id }.toSet(),
            NexusCoverage.all.map { it.game.id }.toSet()
        )
    }

    @Test
    fun `a game with no adapter has no coverage and no tab`() {
        assertNull(NexusCoverage.of("mobile-legends"))
        assertFalse(NexusCoverage.liveGameIds.contains("mobile-legends"))
    }

    @Test
    fun `a game on a feed that states liveness claims the live surface`() {
        val cs2 = NexusCoverage.of("counter-strike-2")
        assertNotNull(cs2)
        assertTrue(cs2!!.capabilities.contains(NexusCapability.FIXTURES))
        assertTrue(cs2.capabilities.contains(NexusCapability.RESULTS))
        // StatRadar says live, upcoming or finished for every series, so this game does
        // reach the live strip.
        assertTrue(cs2.capabilities.contains(NexusCapability.LIVE_SCORE))
        assertTrue(NexusCoverage.liveGameIds.contains("counter-strike-2"))
        assertEquals(NexusCadenceBand.PER_MINUTE, cs2.cadence)
        // The credit travels with the game: a surface cannot show its rows without it.
        assertEquals(NexusSources.statradar, cs2.primary)
        assertTrue(cs2.primary.requiresShareAlike)
        // The data is Liquipedia's under CC BY-SA, and the credit says so.
        assertTrue(cs2.primary.creditLine.contains("Liquipedia"))
    }

    @Test
    fun `a wiki-backed game claims fixtures and results and no live surface`() {
        val lol = NexusCoverage.of("league-of-legends")
        assertNotNull(lol)
        assertTrue(lol!!.capabilities.contains(NexusCapability.FIXTURES))
        assertTrue(lol.capabilities.contains(NexusCapability.RESULTS))
        // Leaguepedia has no in-progress flag, so this game never reaches the live strip.
        assertFalse(lol.capabilities.contains(NexusCapability.LIVE_SCORE))
        assertFalse(NexusCoverage.liveGameIds.contains("league-of-legends"))
        assertEquals(NexusCadenceBand.PER_HOUR, lol.cadence)
        assertEquals(NexusSources.leaguepedia, lol.primary)
        assertTrue(lol.primary.requiresShareAlike)
    }

    @Test
    fun `capabilities are what the adapters actually return`() {
        // OpenDota's live payload reports game time, and the adapter maps it.
        assertTrue(NexusCoverage.can("dota2", NexusCapability.LIVE_SCORE))
        assertTrue(NexusCoverage.can("dota2", NexusCapability.LIVE_CLOCK))
        // Nothing in this build parses drafts or standings for either source.
        assertFalse(NexusCoverage.can("dota2", NexusCapability.DRAFTS))
        assertFalse(NexusCoverage.can("valorant", NexusCapability.STANDINGS))
    }

    @Test
    fun `the live surface is derived from the capability set`() {
        assertEquals(
            NexusCoverage.all.filter { NexusCapability.LIVE_SCORE in it.capabilities }
                .map { it.game.id }
                .toSet(),
            NexusCoverage.liveGameIds
        )
    }

    @Test
    fun `every game's primary source is one the app credits`() {
        val credited = NexusSources.all.map { it.id }.toSet()
        assertTrue(NexusCoverage.all.all { it.primary.id in credited })
    }

    @Test
    fun `the credits list has no source the app does not use`() {
        // VLR was dropped with the rebuild, and crediting a source the app no longer
        // reads is its own dishonesty.
        assertTrue(NexusSources.all.none { it.id == "vlr" })
        assertTrue(NexusSources.all.any { it.isRiot })
    }
}
