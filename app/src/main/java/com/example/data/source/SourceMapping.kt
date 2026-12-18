package com.example.data.source

import androidx.compose.ui.graphics.Color
import com.example.model.Match
import com.example.model.MatchState
import com.example.model.Team
import kotlin.math.absoluteValue

/**
 * Colours and tags for teams that arrive as little more than a name.
 *
 * Nothing here is data about the team. A colour is derived from the name so the same
 * team is always the same colour, and a tag is derived from the name so a card has
 * something short to print. Neither is ever presented as an official colour or an
 * official tag, and a source that reports its own tag wins over this.
 */
object TeamNames {

    private val palette = listOf(
        Color(0xFF00E5FF),
        Color(0xFFFF4655),
        Color(0xFFEAB308),
        Color(0xFF8B5CF6),
        Color(0xFF22C55E),
        Color(0xFFF97316),
        Color(0xFF38BDF8),
        Color(0xFFEC4899)
    )

    fun colorFor(name: String): Color =
        palette[(name.hashCode().absoluteValue) % palette.size]

    /**
     * A short code from a name: the initials of up to three words, or the first four
     * characters of a single-word name. A name with no letters at all gets "TBD",
     * never an empty tag.
     */
    fun tagFor(name: String): String {
        val cleaned = name.replace(Regex("[^A-Za-z0-9 ]"), " ").trim()
        val words = cleaned.split(Regex("\\s+")).filter { it.isNotBlank() }
        if (words.isEmpty()) return "TBD"
        if (words.size == 1) return words[0].take(4).uppercase()
        return words.take(3).mapNotNull { it.firstOrNull() }.joinToString("").uppercase()
    }
}

/** Shared mapping helpers, so two sources cannot map the same field two ways. */
object SourceMapping {

    fun team(
        id: String,
        name: String,
        gameId: String,
        tag: String? = null,
        region: String = "",
        regionCode: String = "ALL",
        winLoss: String = "",
        rank: Int = 0,
        logoUrl: String = ""
    ): Team = Team(
        id = id,
        name = name.trim(),
        tag = tag?.trim()?.takeIf { it.isNotBlank() } ?: TeamNames.tagFor(name),
        region = region,
        primaryColor = TeamNames.colorFor(name),
        rank = rank,
        winLoss = winLoss,
        gameId = gameId,
        regionCode = regionCode,
        championships = 0,
        isFromRemote = true,
        logoUrl = logoUrl.trim()
    )

    /**
     * An empty match skeleton. Every field a source did not report stays empty or
     * null; there is no placeholder score, no invented map and no default stream.
     */
    fun match(
        id: String,
        gameId: String,
        teamA: Team,
        teamB: Team,
        status: MatchState,
        tournamentName: String = "",
        stage: String = "",
        format: String = "",
        scheduledAtMillis: Long? = null,
        scoreA: Int? = null,
        scoreB: Int? = null,
        reportedWinnerTeamId: String? = null,
        liveElapsedSeconds: Int? = null,
        sourceUpdatedAtMillis: Long? = null,
        isMajor: Boolean = false
    ): Match = Match(
        id = id,
        tournamentName = tournamentName,
        stage = stage,
        gameId = gameId,
        format = format,
        status = status,
        teamA = teamA,
        teamB = teamB,
        scoreA = scoreA,
        scoreB = scoreB,
        mapScores = emptyList(),
        scheduledAtMillis = scheduledAtMillis,
        reportedWinnerTeamId = reportedWinnerTeamId,
        isFromRemote = true,
        liveElapsedSeconds = liveElapsedSeconds,
        sourceUpdatedAtMillis = sourceUpdatedAtMillis,
        isMajor = isMajor
    )

    /** A score string from a source, or null when the source did not report one. */
    fun scoreOrNull(raw: String?): Int? = raw?.trim()?.toIntOrNull()?.takeIf { it >= 0 }

    /** Seconds since the epoch from a source, as milliseconds, or null. */
    fun millisFromSeconds(seconds: Long?): Long? =
        seconds?.takeIf { it > 0 }?.let { it * 1000L }

    fun millisFromSeconds(seconds: String?): Long? = millisFromSeconds(seconds?.trim()?.toLongOrNull())
}
