package com.example.data.source

import com.example.R

/**
 * The credits list: every source the app shows data from.
 *
 * It lives in the data layer, next to the sources themselves, because the credits page,
 * the per-game source line and the licence records all read it. A screen cannot show a
 * source's data without having its credit to hand.
 *
 * VLR is deliberately absent: the rebuild dropped it when Riot Open Access arrived, and
 * crediting a source the app no longer reads would be its own dishonesty.
 */
data class NexusSource(
    val id: String,
    /** Latin proper noun: a source's name is not translated. */
    val name: String,
    /** What this source powers, as a resource so it can be said in either language. */
    val powersRes: Int,
    /** The licence's short label, Latin by convention (CC BY-SA 3.0, RIOT). */
    val licence: String,
    /** The exact line the licence asks for. Printed as-is, never paraphrased. */
    val creditLine: String,
    val licenceUrl: String,
    val requiresShareAlike: Boolean,
    val badge: String,
    val url: String,
    val isRiot: Boolean = false
)

object NexusSources {

    val riot = NexusSource(
        id = RiotOpenAccessSource.SOURCE_ID,
        name = "Riot Esports Data (via GRID)",
        powersRes = R.string.credits_powers_riot,
        licence = "Riot terms, clause 9.5",
        creditLine = "League of Legends and VALORANT data from Riot Open Access, powered by GRID",
        licenceUrl = "https://openaccess.riotgames.com",
        requiresShareAlike = false,
        badge = "RIOT",
        url = "https://grid.gg",
        isRiot = true
    )

    val liquipedia = NexusSource(
        id = "liquipedia",
        name = "Liquipedia",
        powersRes = R.string.credits_powers_liquipedia,
        licence = "CC BY-SA 3.0",
        creditLine = "Data from Liquipedia (liquipedia.net), CC BY-SA 3.0",
        licenceUrl = "https://liquipedia.net/esports/Liquipedia:Copyrights",
        requiresShareAlike = true,
        badge = "CC BY-SA",
        url = "https://liquipedia.net"
    )

    val leaguepedia = NexusSource(
        id = "leaguepedia",
        name = "Leaguepedia",
        powersRes = R.string.credits_powers_leaguepedia,
        licence = "CC BY-SA 3.0",
        creditLine = "League of Legends data from Leaguepedia (lol.fandom.com), CC BY-SA 3.0",
        licenceUrl = "https://lol.fandom.com/wiki/Leaguepedia:Leaguepedia:Copyrights",
        requiresShareAlike = true,
        badge = "CC BY-SA",
        url = "https://lol.fandom.com"
    )

    /**
     * CS2 and VALORANT. The rows are Liquipedia's data, served by StatRadar's public
     * scores endpoint, so both names belong in the credit: the licence is Liquipedia's
     * CC BY-SA, and StatRadar is where this app reads it from.
     */
    val statradar = NexusSource(
        id = StatRadarSource.SOURCE_ID,
        name = "StatRadar",
        powersRes = R.string.credits_powers_statradar,
        licence = "CC BY-SA 3.0",
        creditLine = "CS2 and VALORANT data from Liquipedia (liquipedia.net), served by StatRadar (statradar.gg), CC BY-SA 3.0",
        licenceUrl = "https://liquipedia.net/esports/Liquipedia:Copyrights",
        requiresShareAlike = true,
        badge = "CC BY-SA",
        url = "https://statradar.gg"
    )

    val openDota = NexusSource(
        id = OpenDotaSource.SOURCE_ID,
        name = "OpenDota",
        powersRes = R.string.credits_powers_opendota,
        licence = "OpenDota terms (open data)",
        creditLine = "Dota 2 data from OpenDota",
        licenceUrl = "https://www.opendota.com",
        requiresShareAlike = false,
        badge = "OPEN",
        url = "https://www.opendota.com"
    )

    val rone = NexusSource(
        id = "rone",
        name = "Rone Arena",
        powersRes = R.string.credits_powers_rone,
        licence = "Rone Arena terms",
        creditLine = "Mobile Legends data from Rone Arena. Mobile Legends: Bang Bang is a trademark of Moonton.",
        licenceUrl = "https://rone.dev",
        requiresShareAlike = false,
        badge = "RONE",
        url = "https://rone.dev"
    )

    val all: List<NexusSource> = listOf(riot, liquipedia, leaguepedia, statradar, openDota, rone)

    fun forSourceId(sourceId: String): NexusSource? = all.firstOrNull { it.id == sourceId }

    /** The credits for the sources that actually contributed to what is on screen. */
    fun contributingTo(sourceIds: Collection<String>): List<NexusSource> =
        all.filter { it.id in sourceIds }
}
