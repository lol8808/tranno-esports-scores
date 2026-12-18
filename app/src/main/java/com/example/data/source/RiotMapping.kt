package com.example.data.source

import com.example.data.remote.SeriesNode
import com.example.data.remote.SeriesStateDto
import com.example.model.Match
import com.example.model.MatchState
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/**
 * Turns Riot's two payloads into the app's own records.
 *
 * Everything here is a pure function of a response that was actually returned, so it
 * can be checked against those exact bytes without a network call.
 *
 * The two facts that decide how honest a Riot row can be:
 *  - Central Data has no publication time. `startTimeScheduled` is a schedule, so a
 *    series that has not started is dated by its kickoff, never by an "age".
 *  - Series State's `updatedAt` is the moment Riot confirmed the snapshot, and it lags
 *    real time by about five minutes. That timestamp is the row's anchor, so the row
 *    says how old its score is instead of counting as if it were current.
 */
object RiotMapping {

    private const val SERIES_ID_PREFIX = "riot-series-"

    private fun isoFormat(): SimpleDateFormat =
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }

    private fun isoFormatSeconds(): SimpleDateFormat =
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }

    /** An ISO-8601 instant from either endpoint, or null when it is missing or malformed. */
    fun parseIso(raw: String?): Long? {
        val value = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val formats = listOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
            "yyyy-MM-dd'T'HH:mm:ssXXX"
        )
        formats.forEach { pattern ->
            val parsed = runCatching {
                SimpleDateFormat(pattern, Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }.parse(value)?.time
            }.getOrNull()
            if (parsed != null) return parsed
        }
        return null
    }

    fun isoForQuery(millis: Long): String = isoFormat().format(java.util.Date(millis))

    /** The series id the app uses, so a fixture and its state land on the same record. */
    fun matchId(seriesId: String): String = "$SERIES_ID_PREFIX$seriesId"

    fun seriesIdOf(matchId: String): String? =
        matchId.removePrefix(SERIES_ID_PREFIX).takeIf { it != matchId && it.isNotEmpty() }

    /**
     * A fixture from Central Data.
     *
     * The series carries its game: `title.id` is the stable discriminator, and a title
     * this key does not cover leaves the game empty rather than guessing. A schedule row
     * also gets its own anchor from Central Data's `updatedAt`, so freshness is not a
     * property only live rows have.
     */
    fun fixture(node: SeriesNode): Match? {
        val seriesId = node.id?.takeIf { it.isNotBlank() } ?: return null
        val teamA = node.teams?.getOrNull(0)?.baseInfo?.name?.takeIf { it.isNotBlank() } ?: return null
        val teamB = node.teams?.getOrNull(1)?.baseInfo?.name?.takeIf { it.isNotBlank() } ?: return null
        val idA = node.teams?.getOrNull(0)?.baseInfo?.id?.takeIf { it.isNotBlank() }
        val idB = node.teams?.getOrNull(1)?.baseInfo?.id?.takeIf { it.isNotBlank() }
        val gameId = RiotTitle.gameIdForTitleId(node.title?.id)
            ?: RiotTitle.gameIdForCode(node.title?.nameShortened)
            ?: ""
        return SourceMapping.match(
            id = matchId(seriesId),
            gameId = gameId,
            teamA = SourceMapping.team(
                id = idA?.let { "riot-team-$it" } ?: "riot-team-${teamA.lowercase(Locale.US)}",
                name = teamA,
                gameId = gameId
            ),
            teamB = SourceMapping.team(
                id = idB?.let { "riot-team-$it" } ?: "riot-team-${teamB.lowercase(Locale.US)}",
                name = teamB,
                gameId = gameId
            ),
            status = MatchState.SCHEDULED,
            tournamentName = node.tournament?.name.orEmpty(),
            scheduledAtMillis = parseIso(node.startTimeScheduled),
            sourceUpdatedAtMillis = parseIso(node.updatedAt)
        )
    }

    /**
     * The fixture with its state applied.
     *
     * A live or finished series shows its SERIES score (`teams[].score`, maps won),
     * never a per-game number: a best-of with maps won is the number a series row is
     * about, and mixing that with a game score on one row is the defect this rule
     * exists to prevent.
     */
    fun applyState(fixture: Match, state: SeriesStateDto): Match? {
        if (state.valid == false) return null
        val teamA = state.teams?.getOrNull(0) ?: return null
        val teamB = state.teams?.getOrNull(1) ?: return null

        val started = state.started == true
        val finished = state.finished == true
        val status = when {
            finished -> MatchState.FINISHED
            started -> MatchState.LIVE
            else -> MatchState.SCHEDULED
        }

        // A winner is only named when the state says one team won. `forfeited` does not
        // by itself decide who won.
        val winnerId = when {
            !finished -> null
            teamA.won == true -> fixture.teamA.id
            teamB.won == true -> fixture.teamB.id
            else -> null
        }

        // The live clock: the current game's own clock, anchored to when Riot confirmed
        // it. Games carry no wall-clock timestamp, so the series is the anchor.
        val currentGame = state.games?.lastOrNull { it.started == true && it.finished != true }
        val elapsed = currentGame?.clock?.currentSeconds?.takeIf { it >= 0 }

        // Series State names the game only by its shortened code, which is why the id
        // map lives in RiotTitle rather than being read off this payload.
        val stateGameId = RiotTitle.gameIdForCode(state.title?.nameShortened)
        val gameId = stateGameId ?: fixture.gameId
        val teamAWithGame = if (gameId == fixture.teamA.gameId) fixture.teamA else fixture.teamA.copy(gameId = gameId)
        val teamBWithGame = if (gameId == fixture.teamB.gameId) fixture.teamB else fixture.teamB.copy(gameId = gameId)

        return fixture.copy(
            status = status,
            gameId = gameId,
            teamA = teamAWithGame,
            teamB = teamBWithGame,
            scoreA = teamA.score,
            scoreB = teamB.score,
            format = state.format.orEmpty(),
            reportedWinnerTeamId = winnerId,
            liveElapsedSeconds = elapsed.takeIf { started && !finished },
            sourceUpdatedAtMillis = parseIso(state.updatedAt),
            isFromRemote = true
        )
    }

    /** True when the series is worth asking Series State about: it should have begun. */
    fun couldBeUnderway(fixture: Match, nowMillis: Long, graceMillis: Long = 30 * 60_000L): Boolean {
        val start = fixture.scheduledAtMillis ?: return false
        return start <= nowMillis + graceMillis
    }
}
