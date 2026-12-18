package com.example.viewmodel

import com.example.model.Match
import com.example.model.MatchState

/**
 * A team the user switched off in Settings does not alert, even on a match that was
 * individually subscribed. Reminders are not gated by this: those are set per match.
 */
internal fun isTeamAlertMuted(match: Match, mutedTeamTags: Set<String>): Boolean =
    match.teamA.tag in mutedTeamTags || match.teamB.tag in mutedTeamTags

/** Compare two observed snapshots. Never announce the initial state or a newly enabled subscription. */
internal fun foregroundMatchAlert(previous: Match, current: Match): String? {
    if (previous.id != current.id || previous.isFromRemote != current.isFromRemote ||
        !previous.isNotificationSubscribed || !current.isNotificationSubscribed
    ) return null
    val prefs = current.alertPreferences
    if (prefs.notifyMapDeciders) {
        if (previous.status != MatchState.FINISHED && current.status == MatchState.FINISHED) {
            val prefix = "Final: ${current.teamA.tag} vs ${current.teamB.tag}"
            val winner = current.winnerTeam?.let { "${it.tag} won" } ?: "Winner unknown"
            return "$prefix • $winner • ${current.seriesScoreLabel}"
        }
        val previouslyCompleted = previous.mapScores.filter { it.winnerTag != null && !it.isCurrent }.map { it.mapName }.toSet()
        val completed = current.mapScores.firstOrNull { it.winnerTag != null && !it.isCurrent && it.mapName !in previouslyCompleted }
        if (completed != null) return "${completed.mapName} finished: ${completed.scoreLabel}"
    }
    return current.liveEvents.firstOrNull { event ->
        event !in previous.liveEvents &&
            ((prefs.notifyMatchPoints && event.title.contains("match point", ignoreCase = true)) ||
                (prefs.notifyClutches && (event.title.contains("clutch", ignoreCase = true) ||
                    Regex("\\bace\\b", RegexOption.IGNORE_CASE).containsMatchIn(event.title))))
    }?.description
}
