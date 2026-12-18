package com.example.analysis

import com.example.model.Match
import com.example.model.MatchState
import com.example.model.Team

/**
 * One followed team, and what the app can honestly say about it right now.
 *
 * The state that matters is the quiet one. A followed team with no upcoming match is
 * not an error and not an empty row: the app knows which team it is looking for and
 * when it last looked, and it says both. A screen that renders nothing in that case
 * reads as a broken app to the person who just followed a team.
 */
data class FollowedTeamStatus(
    val team: Team,
    /** The earliest match this team is in that has not finished, or null. */
    val nextMatch: Match?,
    /** When the feed was last confirmed, so the quiet line can date itself. */
    val lastCheckedMillis: Long?
) {
    val hasUpcoming: Boolean get() = nextMatch != null
}

/**
 * Builds the followed list.
 *
 * Matching is by team id first, then by tag, because a followed team comes from the
 * catalogue and a match row comes from a feed: the id is the same only when both came
 * from the same source, while the tag is what every feed carries. Both sides are
 * compared case-insensitively; a tag is a display code, not an identifier.
 */
fun followedTeamStatuses(
    followed: List<Team>,
    matches: List<Match>,
    lastCheckedMillis: Long?
): List<FollowedTeamStatus> {
    if (followed.isEmpty()) return emptyList()

    val upcoming = matches.filter { it.status != MatchState.FINISHED }

    return followed.map { team ->
        val next = upcoming
            .filter { it.involves(team) }
            .minByOrNull { it.scheduledAtMillis ?: Long.MAX_VALUE }
        FollowedTeamStatus(team = team, nextMatch = next, lastCheckedMillis = lastCheckedMillis)
    }.sortedWith(
        // Teams with a match come first, soonest first; the quiet ones follow, by name.
        compareBy(
            { if (it.nextMatch == null) 1 else 0 },
            { it.nextMatch?.scheduledAtMillis ?: Long.MAX_VALUE },
            { it.team.name.lowercase() }
        )
    )
}

/** True when this match has the team on either side. */
fun Match.involves(team: Team): Boolean {
    val tag = team.tag.trim()
    val id = team.id.trim()
    fun matches(side: Team): Boolean =
        (id.isNotEmpty() && side.id == id) ||
            (tag.isNotEmpty() && side.tag.equals(tag, ignoreCase = true))
    return matches(teamA) || matches(teamB)
}
