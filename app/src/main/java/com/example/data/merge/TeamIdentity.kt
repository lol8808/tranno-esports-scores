package com.example.data.merge

import com.example.model.Team
import java.text.Normalizer

/**
 * Which team is which, across sources.
 *
 * This is the part of the product that has to be right, because everything else is
 * built on it: a team followed from one source has to light up in a match that only
 * another source reported.
 *
 * Two keys are used, both scoped to the game, because the same three letters are a
 * different organisation in a different game:
 *   name:<normalised name>   "Team Liquid" and "team liquid" and "Team Liquid."
 *   tag:<TAG>                "Liquid" and "TL" meet here when a source reports a tag
 *
 * What this does not do, on purpose, and what the app should therefore never claim:
 *  - it does not merge a sponsor prefix or suffix, so "Aurora.1xBet" and "Aurora" stay
 *    apart. A wrong merge invents a team's results, and that is worse than a duplicate.
 *  - it does not merge a rebrand ("Sentinels" against "SEN") unless the tag matches.
 *  - it does not merge two orgs that share a tag inside one game. A tag collision is
 *    reported by [tagCollisions] instead of being resolved by guessing.
 *  - it does not merge an academy or regional side into its parent ("Team Liquid" and
 *    "Team Liquid Brazil" are different rosters and stay apart).
 */
object TeamIdentity {

    /**
     * Words that describe an organisation rather than name it. Removing them is what
     * makes "Team Liquid" and "Liquid" the same team, which is the single most common
     * cross-source difference in practice.
     */
    private val noiseTokens = setOf(
        "team", "teams", "esports", "esport", "gaming", "gg", "clan", "club",
        "organization", "organisation", "the", "official"
    )

    fun normalizeName(raw: String): String {
        val withoutAccents = Normalizer.normalize(raw, Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
        val cleaned = withoutAccents.lowercase().replace(Regex("[^a-z0-9]+"), " ")
        val tokens = cleaned.split(" ").filter { it.isNotBlank() }
        val meaningful = tokens.filterNot { it in noiseTokens }
        // A name made only of noise words ("Team") keeps its raw form rather than
        // becoming an empty key that would match every other such team.
        val result = (if (meaningful.isEmpty()) tokens else meaningful).joinToString(" ")
        return result.ifBlank { raw.trim().lowercase() }
    }

    fun nameKey(team: Team): String = "${team.gameId}|name:${normalizeName(team.name)}"

    fun tagKey(team: Team): String? =
        team.tag.trim().takeIf { it.isNotBlank() }?.let { "${team.gameId}|tag:${it.uppercase()}" }

    /** Every key this team can be recognised by. Two teams sharing a key are the same team. */
    fun keysOf(team: Team): Set<String> = buildSet {
        add(nameKey(team))
        tagKey(team)?.let { add(it) }
    }

    /** True when two records from different sources describe the same team. */
    fun likelySame(a: Team, b: Team): Boolean =
        a.gameId == b.gameId && keysOf(a).intersect(keysOf(b)).isNotEmpty()

    /**
     * Collapses a pile of teams from several sources into one record per team.
     *
     * The representative is the record with the most reported facts, so a source that
     * knows the region, tag and record wins over one that only knows a name.
     */
    fun collapse(teams: List<Team>): List<Team> {
        val byKey = LinkedHashMap<String, Team>()
        teams.forEach { team ->
            val key = nameKey(team)
            val existing = byKey[key]
            byKey[key] = when {
                existing == null -> team
                richness(team) > richness(existing) -> team.copy(
                    // Keep the identity we already had if the richer record has none.
                    id = team.id.ifBlank { existing.id }
                )
                else -> existing
            }
        }
        return byKey.values.toList()
    }

    private fun richness(team: Team): Int = listOf(
        team.name.isNotBlank(),
        team.tag.isNotBlank(),
        team.region.isNotBlank(),
        team.regionCode.isNotBlank() && team.regionCode != "ALL",
        team.winLoss.isNotBlank(),
        team.isFromRemote
    ).count { it }

    /**
     * Tags used by more than one team inside the same game. Reported, never resolved:
     * the app can show "two teams use GEN" and let the user pick, but it must not
     * silently pick one and attribute the other's results to it.
     */
    fun tagCollisions(teams: List<Team>): Map<String, List<Team>> = teams
        .groupBy { team -> team.gameId to team.tag.trim().uppercase() }
        .filter { (key, group) ->
            key.second.isNotBlank() && group.map { normalizeName(it.name) }.distinct().size > 1
        }
        .mapKeys { (key, _) -> "${key.first}:${key.second}" }
}
