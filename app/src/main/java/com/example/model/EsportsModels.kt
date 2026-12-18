package com.example.model

import com.example.model.MatchState
import androidx.compose.ui.graphics.Color

enum class Region(
    val code: String,
    val displayName: String,
    val flagEmoji: String,
    val subtitle: String
) {
    ALL("ALL", "All Regions", "🌐", "Global Competitions & Teams"),
    SEA("SEA", "Southeast Asia (SEA)", "🌏", "MPL ID, MPL PH, M6 & Asian Circuits"),
    MENA("MENA", "Middle East & North Africa (MENA)", "🌙", "MPL MENA, Esports World Cup Riyadh & VCT MENA"),
    AMERICAS("AMER", "Americas", "🌎", "VCT Americas, LCS & North/South America"),
    EMEA("EMEA", "EMEA / Europe", "🌍", "VCT EMEA, LEC, BLAST & European Leagues"),
    PACIFIC("PAC", "Pacific & Korea", "⚡", "LCK, VCT Pacific & Oceanic Leagues"),
    CHINA("CN", "China", "🐉", "LPL, VCT China & National Series")
}

/**
 * The one match vocabulary.
 *
 * It replaces MatchState (LIVE, UPCOMING, FINISHED) and the old Today surface's
 * TodayState (LIVE, LATER, FINISHED, TIME_UNKNOWN) which disagreed about the same
 * facts: a match was UPCOMING in one file and LATER in another, and "no start time
 * reported" was a bucket rather than a state. LATER is SCHEDULED here, and an
 * unreported start is TIME_UNKNOWN, which is a fact about the match rather than a
 * place to file it.
 */
enum class MatchState {
    LIVE,
    SCHEDULED,
    FINISHED,
    TIME_UNKNOWN
}

data class StreamChannel(
    val id: String,
    val name: String,
    val platform: String, // "Twitch", "YouTube", "Official Web", "TikTok"
    val url: String,
    val language: String = "English",
    val quality: String = "1080p60",
    val isPrimary: Boolean = false
)

data class Team(
    val id: String,
    val name: String,
    val tag: String,
    val region: String,
    val primaryColor: Color,
    val rank: Int,
    val winLoss: String,
    val gameId: String = "",
    val isCustom: Boolean = false,
    val regionCode: String = "ALL",
    val championships: Int = 1,
    val isFromRemote: Boolean = false,
    /**
     * The source's own image for the team, or empty when it does not publish one.
     *
     * Empty is a complete state, not a hole: the badge falls back to a monogram made
     * from the tag, so a team without a logo never renders as a blank box. Riot's feed
     * gives no team logo at all, so every League and VALORANT team takes that path.
     */
    val logoUrl: String = ""
)

data class PlayerMatchLog(
    val opponentTag: String,
    val result: String, // "W 2-1" or "L 1-2"
    val kda: String,
    val ratingOrAcs: String,
    val date: String,
    val playedAtMillis: Long? = null
)

data class Player(
    val id: String,
    val gamertag: String,
    val realName: String,
    val teamTag: String,
    val teamName: String,
    val gameId: String,
    val role: String,
    val country: String,
    val countryCode: String,
    val accentColor: Color,
    val rating: Double,
    val kdRatio: Double,
    val headshotPct: Int,
    val winRatePct: Int,
    val firstBloodPct: Int,
    val clutchRatePct: Int,
    val mapsPlayed: Int,
    val signaturePick: String,
    val recentForm: List<Float>,
    val recentMatches: List<PlayerMatchLog>,
    val isFromRemote: Boolean = false
)

data class MapScore(
    val mapName: String,
    val scoreA: Int?,
    val scoreB: Int?,
    val winnerTag: String? = null,
    val isCurrent: Boolean = false
) {
    val scoreLabel: String get() = scorePairLabel(scoreA, scoreB, " : ")
}

private fun scorePairLabel(a: Int?, b: Int?, separator: String): String =
    if (a == null && b == null) "Score unknown" else "${a ?: "?"}$separator${b ?: "?"}"

data class MatchEvent(
    val time: String,
    val title: String,
    val description: String,
    val isHighlight: Boolean = false,
    val teamTag: String? = null,
    val isClutchOrMatchPoint: Boolean = false
)

data class PlayerBoxScore(
    val gamertag: String,
    val teamTag: String,
    val roleOrAgent: String,
    val kills: Int,
    val deaths: Int,
    val assists: Int,
    val acsOrRating: Int,
    val hsPercentage: Int
)

data class MatchAlertPreferences(
    val notifyMatchPoints: Boolean = true,
    val notifyClutches: Boolean = true,
    val notifyMapDeciders: Boolean = true
)

data class Match(
    val id: String,
    val tournamentName: String,
    val stage: String,
    val gameId: String,
    val format: String,
    val status: MatchState,
    val teamA: Team,
    val teamB: Team,
    val scoreA: Int?,
    val scoreB: Int?,
    /**
     * True when the source flags this series as a top-tier event.
     *
     * Only ordering reads it: a major never sits below a regional cup inside the same
     * section. It is not a quality claim the app makes up - the source sets the flag.
     */
    val isMajor: Boolean = false,
    val currentMapName: String = "",
    val currentRoundA: Int? = null,
    val currentRoundB: Int? = null,
    /**
     * Whether a source reported the round or kill counters above. It defaults to
     * false so a number can never be printed because a constructor happened to put a
     * zero there: a zero is a real value only when a source said so, and the flag is
     * set where the number is read, not inferred from the number.
     */
    val roundReported: Boolean = false,
    /** Null until a source reported a timer. No placeholder that reads like a live clock. */
    val roundTimer: String? = null,
    /** Null until a source reported it. "Full Buy" was invented for every match. */
    val economyStatusA: String? = null,
    val economyStatusB: String? = null,
    val mapScores: List<MapScore>,
    /** Preformatted by whoever built the object; empty when no source reported a start. */
    val scheduledTime: String = "",
    val isNotificationSubscribed: Boolean = false,
    val alertPreferences: MatchAlertPreferences = MatchAlertPreferences(),
    /** Null when no source reported a viewer count. */
    val streamViewers: String? = null,
    val votesTeamA: Int = 0,
    val votesTeamB: Int = 0,
    val liveEvents: List<MatchEvent> = emptyList(),
    val boxScores: List<PlayerBoxScore> = emptyList(),
    /** Empty when no source named a stream. It used to default to a Valorant Twitch channel. */
    val primaryStreamUrl: String = "",
    val streamPlatform: String = "",
    val streams: List<StreamChannel> = emptyList(),
    val regionCode: String = "ALL",
    val scheduledAtMillis: Long? = null,
    val isFromRemote: Boolean = false,
    val reportedWinnerTeamId: String? = null,
    /**
     * Seconds of match time a source reported for a live game, or null when it
     * reported none. Dota's live feed reports this; nothing else does yet, and a
     * clock that starts at zero would be an invented value.
     */
    val liveElapsedSeconds: Int? = null,
    /** When the source last updated this game, if it said. The live clock's anchor. */
    val sourceUpdatedAtMillis: Long? = null
) {
    val winnerTeam: Team?
        get() {
            if (status != MatchState.FINISHED) return null
            if (isFromRemote) return when (reportedWinnerTeamId) {
                teamA.id -> teamA
                teamB.id -> teamB
                else -> null
            }
            val a = scoreA ?: return null
            val b = scoreB ?: return null
            return when {
                a > b -> teamA
                b > a -> teamB
                else -> null
            }
        }
    val seriesScoreLabel: String get() = scorePairLabel(scoreA, scoreB, " - ")
    /** The raw pair, only when a source reported it: an unreported counter is not 0. */
    val roundScoreLabel: String
        get() = if (!roundReported) "Score unknown" else scorePairLabel(currentRoundA, currentRoundB, " - ")

    /**
     * What the round fields actually count. Dota has no rounds: the live number the
     * feed reports is kills, so calling it a round would state something no source said.
     */
    val roundMetricLabel: String get() = if (gameId == "dota2") "Kills" else "Round"

    /** The live round line, named for what it counts, or null when nothing was reported. */
    val liveRoundLine: String?
        get() {
            if (!roundReported) return null
            val a = currentRoundA ?: return null
            val b = currentRoundB ?: return null
            return "$roundMetricLabel $a - $b"
        }
}

data class TournamentStanding(
    val rank: Int,
    val teamTag: String,
    val teamName: String,
    val played: Int,
    val wins: Int,
    val losses: Int,
    val roundDiff: String,
    val points: Int
)

data class BracketMatch(
    val id: String,
    val stage: String, // "Quarterfinals", "Semifinals", "Grand Finals"
    val matchNumber: Int,
    val teamA: Team,
    val teamB: Team,
    val selectedWinnerTag: String? = null,
    val actualWinnerTag: String? = null,
    val pickedScore: String? = null, // e.g. "2-1", "3-0"
    val communityPickAPct: Int = 50,
    val isCompleted: Boolean = false,
    val nextMatchId: String? = null
)

data class Tournament(
    val id: String,
    val name: String,
    val gameId: String,
    val tier: String,
    val prizePool: String,
    val location: String,
    val dateRange: String,
    val statusText: String,
    val standings: List<TournamentStanding>,
    val primaryStreamUrl: String = "https://www.twitch.tv/valorant",
    val streamPlatform: String = "Twitch",
    val streams: List<StreamChannel> = emptyList(),
    val bracketMatches: List<BracketMatch> = emptyList(),
    val pickemPoints: Int = 240,
    val maxPickemPoints: Int = 400,
    val region: String = "Global",
    val regionCode: String = "ALL",
    val startMillis: Long? = null,
    val endMillis: Long? = null,
    val isFromRemote: Boolean = false
)

data class NewsArticle(
    val id: String,
    val title: String,
    val subtitle: String,
    val summary: String,
    val content: String,
    val category: String,
    val gameId: String,
    val author: String,
    val publishedTime: String,
    val readMinutes: Int,
    val isFeatured: Boolean = false,
    val isBookmarked: Boolean = false,
    val tags: List<String> = emptyList(),
    val relatedTeamTags: List<String> = emptyList(),
    val relatedPlayerNames: List<String> = emptyList(),
    val publishedAtMillis: Long? = null,
    val articleUrl: String? = null,
    val isFromRemote: Boolean = false,
    val publishedDateOnly: Boolean = false
)

enum class ScreenTab {
    NEWS,
    MATCHES,
    TOURNAMENTS,
    PLAYERS,
    SAVED
}

enum class DataProvenance {
    BUNDLED_UNSYNCED,
    LIVE,
    PARTIAL,
    OFFLINE_BUNDLED;

    val allowsSimulation: Boolean
        get() = this == BUNDLED_UNSYNCED || this == OFFLINE_BUNDLED

    val isRealFeed: Boolean
        get() = this == LIVE || this == PARTIAL
}

data class FeedEndpointStatus(val name: String, val ok: Boolean, val error: String? = null)

data class FeedSourceStatus(
    val sourceName: String,
    val ok: Boolean,
    val error: String? = null,
    val endpoints: List<FeedEndpointStatus> = emptyList()
) {
    val unavailableLabel: String
        get() {
            val failures = endpoints.filterNot { it.ok }
            return if (failures.isNotEmpty() && failures.size < endpoints.size) {
                "$sourceName (${failures.joinToString(", ") { it.name }})"
            } else sourceName
        }
}
