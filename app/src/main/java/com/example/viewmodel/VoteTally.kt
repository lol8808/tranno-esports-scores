package com.example.viewmodel

/**
 * The local poll's arithmetic.
 *
 * The poll says "This device only", so the count is this device's own tally and it
 * has to add up: one vote per match, a second tap on the same side changes nothing,
 * and switching sides moves the vote instead of adding a second one. Before this,
 * every tap incremented and the percentage drifted towards whichever side was tapped
 * most.
 */
internal data class VoteTally(
    val teamA: Int,
    val teamB: Int,
    val myVoteTeamA: Boolean? = null
) {
    fun castVote(forTeamA: Boolean): VoteTally = when (myVoteTeamA) {
        // Same side again: nothing changes.
        forTeamA -> this
        // First vote on this match.
        null -> if (forTeamA) {
            copy(teamA = teamA + 1, myVoteTeamA = true)
        } else {
            copy(teamB = teamB + 1, myVoteTeamA = false)
        }
        // Switching sides: move the vote, never keep both.
        else -> if (forTeamA) {
            copy(teamA = teamA + 1, teamB = (teamB - 1).coerceAtLeast(0), myVoteTeamA = true)
        } else {
            copy(teamB = teamB + 1, teamA = (teamA - 1).coerceAtLeast(0), myVoteTeamA = false)
        }
    }
}
