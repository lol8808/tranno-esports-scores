package com.example.data.merge

import com.example.model.Team

/**
 * How two records were decided to be the same team.
 *
 * The method is part of the result, not a detail: a merge by external id is a fact, a
 * merge by roster overlap is an inference, and a screen that shows a team's results has
 * to be able to tell the difference if it ever needs to.
 */
enum class IdentityMatch {
    /** Both sources published the same provider id. The strongest signal there is. */
    EXTERNAL_ID,
    /** Same normalised name or tag, inside the same game. */
    NAME_OR_TAG,
    /** Three or more players in common inside the window. An inference, not a fact. */
    ROSTER_OVERLAP,
    /** The same published logo image. */
    LOGO_HASH
}

/**
 * One team as one source knows it, with the extra facts an identity decision can use.
 *
 * A source that publishes none of these still works: the resolver falls back to the
 * name, and a team it cannot place stays its own row.
 */
data class TeamRecord(
    val team: Team,
    /** Provider-qualified ids, e.g. "opendota:123" or "leaguepedia:Sentinels". */
    val externalIds: Set<String> = emptySet(),
    /** Lowercased player handles seen on this team's roster inside the window. */
    val rosterKeys: Set<String> = emptySet(),
    /** A hash of the published logo, when a source gives one. */
    val logoHash: String? = null,
    val regionCode: String = "ALL"
)

/** A team after resolution: what it is, which sources said so, and how sure that is. */
data class ResolvedTeam(
    val team: Team,
    val sourceIds: Set<String>,
    val method: IdentityMatch?,
    /** True when nothing else matched this row. It is kept and labelled, never dropped. */
    val unmatched: Boolean
)

/** An alias row from a source that publishes them (Leaguepedia does). */
data class TeamAlias(val alias: String, val canonicalName: String, val gameId: String)

/**
 * The identity chain, in order of how much a match can be trusted.
 *
 * This is the rule the whole product rests on, so it is deliberately ordered from fact
 * to inference and it stops at the first signal that applies:
 *
 *   1. a shared external id (a source told us these are the same team);
 *   2. the same normalised name or tag, inside one game, and not across two regions
 *      a source has both stated;
 *   3. three or more players in common, which is how a rebrand or an abbreviation is
 *      caught when the names do not agree;
 *   4. the same logo image.
 *
 * A team nothing matches stays its own row and is marked unmatched. A duplicate row is
 * visible and fixable; a wrong merge silently gives one team another team's results.
 */
class TeamIdentityResolver(
    private val aliases: List<TeamAlias> = emptyList()
) {

    private val aliasIndex: Map<Pair<String, String>, String> = aliases.associate { alias ->
        (alias.gameId to TeamIdentity.normalizeName(alias.alias)) to alias.canonicalName
    }

    /** The name this team should be recognised by, after applying published aliases. */
    fun canonicalName(team: Team): String {
        val normalized = TeamIdentity.normalizeName(team.name)
        return aliasIndex[team.gameId to normalized] ?: normalized
    }

    /** Null when the two records should stay apart. */
    fun match(a: TeamRecord, b: TeamRecord): IdentityMatch? {
        if (a.team.gameId != b.team.gameId) return null

        if (a.externalIds.intersect(b.externalIds).isNotEmpty()) return IdentityMatch.EXTERNAL_ID

        val sameName = canonicalName(a.team) == canonicalName(b.team)
        val sameTag = a.team.tag.isNotBlank() &&
            a.team.tag.equals(b.team.tag, ignoreCase = true)
        val regionsConflict = a.regionCode != "ALL" &&
            b.regionCode != "ALL" &&
            !a.regionCode.equals(b.regionCode, ignoreCase = true)
        if ((sameName || sameTag) && !regionsConflict) return IdentityMatch.NAME_OR_TAG

        if (a.rosterKeys.intersect(b.rosterKeys).size >= ROSTER_OVERLAP_THRESHOLD) {
            return IdentityMatch.ROSTER_OVERLAP
        }

        val hashA = a.logoHash
        val hashB = b.logoHash
        if (hashA != null && hashB != null && hashA == hashB) return IdentityMatch.LOGO_HASH

        return null
    }

    /**
     * Groups records into teams. Records that match nothing are returned on their own,
     * with [ResolvedTeam.unmatched] set, so a caller can label them rather than hide
     * them.
     */
    fun resolve(records: List<TeamRecord>): List<ResolvedTeam> {
        val groups = mutableListOf<MutableList<TeamRecord>>()
        records.forEach { record ->
            val target = groups.firstOrNull { group -> group.any { match(it, record) != null } }
            if (target != null) target += record else groups += mutableListOf(record)
        }
        return groups.map { group ->
            val best = group.maxByOrNull { richness(it.team) } ?: group.first()
            val methods = group.flatMap { record ->
                group.filter { it !== record }.mapNotNull { match(record, it) }
            }
            ResolvedTeam(
                team = best.team,
                sourceIds = group.mapNotNull { it.externalIds.firstOrNull()?.substringBefore(':') }.toSet(),
                method = methods.minByOrNull { it.ordinal },
                unmatched = group.size == 1
            )
        }
    }

    private fun richness(team: Team): Int = listOf(
        team.name.isNotBlank(),
        team.tag.isNotBlank(),
        team.region.isNotBlank(),
        team.winLoss.isNotBlank()
    ).count { it }

    companion object {
        /** Three shared players is the threshold a rebrand is recognisable by. */
        const val ROSTER_OVERLAP_THRESHOLD = 3
    }
}
