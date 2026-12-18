package com.example.data.source

import com.example.data.remote.EsportsNetworkClient
import com.example.data.remote.StatRadarApiService
import com.example.data.remote.StatRadarSeriesDto
import com.example.model.Match
import com.example.model.MatchState
import com.example.model.Team
import kotlinx.coroutines.CancellationException
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/**
 * Counter-Strike 2 and VALORANT from StatRadar's public scores endpoint.
 *
 * This is the one feed in the app that states liveness itself: every series arrives as
 * live, upcoming or finished, with its series score. So a CS2 or VALORANT row can say
 * LIVE because the source said so, and a row with no result is a fixture with a kickoff
 * time and nothing else.
 *
 * What it does not have, and does not pretend to:
 *  - **No team logos.** Teams are plain name strings. Those rows draw letter tiles, which
 *    is the honest mark for a team we have no crest for. No crest source is invented here.
 *  - **No match clock.** A live series shows the live badge and its score, not a timer.
 *  - **No map detail.** The feed reports a current map name and nothing to draw with it.
 *
 * Rate discipline: one fetch a minute at most, cached in memory, and a failed fetch is
 * remembered for the same minute so an outage cannot become a retry loop behind a screen
 * that refreshes every fifteen seconds. The poll floor stays low so this source never
 * slows the Dota live feed down; the cache is what sets the request rate.
 *
 * Silence on failure: a failure returns [SourceOutcome.Failed], the registry keeps the
 * other sources' payloads, and the CS2 and VALORANT groups simply do not appear.
 *
 * The data is Liquipedia's, served by StatRadar, under CC BY-SA 3.0. The credit lives in
 * [NexusSources.statradar] and this source's id is the key that finds it.
 */
class StatRadarSource(
    private val api: StatRadarApiService = EsportsNetworkClient.statRadarApi,
    private val clock: () -> Long = System::currentTimeMillis,
    /** One fetch a minute; the screen may refresh as often as it likes. */
    private val cacheMillis: Long = ONE_MINUTE_MILLIS,
    /** A failed fetch waits this long before the source tries the network again. */
    private val failureBackoffMillis: Long = ONE_MINUTE_MILLIS
) : EsportsSource {

    override val id = SOURCE_ID
    override val displayName = "StatRadar"

    override val gameIds = setOf(CS2_GAME_ID, VALORANT_GAME_ID)

    override val capabilities = setOf(
        SourceCapability.COMPETITIONS,
        SourceCapability.FORWARD_SCHEDULE,
        SourceCapability.RESULTS,
        SourceCapability.LIVE_STATE
    )

    /**
     * A low floor on purpose: the registry polls at the slowest floor among all sources,
     * so a one-minute floor here would have slowed the Dota live feed to one update a
     * minute. The cache below is what holds the request rate at one a minute.
     */
    override val minIntervalMillis = 2_000L

    private data class Cached(val fetchedAtMillis: Long, val matches: List<Match>)

    private var cache: Cached? = null
    private var lastFailureAtMillis: Long = 0L
    private var lastFailureReason: String? = null

    override suspend fun fetch(request: SourceRequest): SourceOutcome {
        val now = clock()
        cache?.takeIf { now - it.fetchedAtMillis < cacheMillis }?.let { hit ->
            return SourceOutcome.Answered(SourcePayload(matches = hit.matches))
        }

        // An outage is remembered for a minute. Without this, a screen refreshing every
        // fifteen seconds would ask a broken endpoint four times a minute.
        if (lastFailureAtMillis > 0L && now - lastFailureAtMillis < failureBackoffMillis) {
            return SourceOutcome.Failed(
                reason = lastFailureReason ?: "StatRadar did not answer",
                retryable = true
            )
        }

        val scores = try {
            api.scores()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            lastFailureAtMillis = now
            lastFailureReason = error.message ?: "StatRadar did not answer"
            return SourceOutcome.Failed(reason = lastFailureReason!!, retryable = true)
        }

        val items = scores.live.orEmpty() + scores.upcoming.orEmpty() + scores.finished.orEmpty()
        val matches = mapSeries(items, now)

        lastFailureAtMillis = 0L
        lastFailureReason = null
        cache = Cached(fetchedAtMillis = now, matches = matches)
        return SourceOutcome.Answered(SourcePayload(matches = matches))
    }

    /** For tests and for an explicit refresh that should not reuse the cached page. */
    fun clearCache() {
        cache = null
        lastFailureAtMillis = 0L
        lastFailureReason = null
    }

    companion object {
        const val SOURCE_ID = "statradar"

        /** The two games this source is registered for, as GameRecord ids. */
        const val CS2_GAME_ID = "counter-strike-2"
        const val VALORANT_GAME_ID = "valorant"

        const val ONE_MINUTE_MILLIS = 60L * 1000L
    }
}

/** The app's game id for one of the feed's game keys, or null for a game it does not show. */
internal fun statRadarGameId(feedGame: String): String? = when (feedGame.trim().lowercase(Locale.US)) {
    "cs2" -> StatRadarSource.CS2_GAME_ID
    "valorant" -> StatRadarSource.VALORANT_GAME_ID
    // dota2 and lol are in this feed and are deliberately not taken from it: OpenDota
    // carries Dota with its crests, and Leaguepedia carries League.
    else -> null
}

/** The team id this source builds, from the feed's plain name. */
internal fun statRadarTeamId(name: String): String =
    "sr-team-" + name.trim().lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), "-").trim('-')

private fun statRadarTeam(name: String, gameId: String): Team =
    SourceMapping.team(
        id = statRadarTeamId(name),
        name = name,
        gameId = gameId,
        // No logo in this feed, and none invented: the row draws a letter tile.
        logoUrl = ""
    )

/**
 * The feed's series as matches.
 *
 * Every series for the two games this source owns, with the feed's own major flag carried
 * on the match so a major sorts above a cup inside its section. Bracket slots ("TBD") are
 * dropped: a placeholder is not a team. Everything the row shows comes from a field the
 * feed set: the state is the feed's own status, the score is its series score, and the
 * winner is read off a finished score rather than guessed from the clock. A live row
 * carries no clock because the feed has none.
 */
internal fun mapSeries(items: List<StatRadarSeriesDto>, nowMillis: Long): List<Match> =
    items.mapNotNull { item ->
        val gameId = statRadarGameId(item.game.orEmpty()) ?: return@mapNotNull null
        val id = item.id?.trim().orEmpty()
        if (id.isEmpty()) return@mapNotNull null
        val teams = item.teams.orEmpty()
        if (teams.size < 2) return@mapNotNull null
        val nameA = teams[0].trim()
        val nameB = teams[1].trim()
        if (nameA.isEmpty() || nameB.isEmpty()) return@mapNotNull null
        // A bracket slot is not a fixture: "TBD" is a placeholder, not a team.
        if (nameA.equals("TBD", ignoreCase = true) || nameB.equals("TBD", ignoreCase = true)) return@mapNotNull null

        val teamA = statRadarTeam(nameA, gameId)
        val teamB = statRadarTeam(nameB, gameId)
        val status = when (item.status?.trim()?.lowercase(Locale.US)) {
            "live" -> MatchState.LIVE
            "finished" -> MatchState.FINISHED
            else -> MatchState.SCHEDULED
        }
        val scoreA = item.series?.getOrNull(0)
        val scoreB = item.series?.getOrNull(1)
        // A finished series score states the winner. A live one does not yet, and an
        // unfinished series never does.
        val winner = if (status == MatchState.FINISHED && scoreA != null && scoreB != null && scoreA != scoreB) {
            if (scoreA > scoreB) teamA.id else teamB.id
        } else {
            null
        }

        SourceMapping.match(
            id = "statradar-$id",
            gameId = gameId,
            teamA = teamA,
            teamB = teamB,
            status = status,
            tournamentName = item.tournament.orEmpty().trim(),
            format = item.bestOf?.takeIf { it > 0 }?.let { "BO$it" } ?: "",
            scheduledAtMillis = parseStatRadarUtc(item.startUtc.orEmpty()),
            scoreA = scoreA,
            scoreB = scoreB,
            reportedWinnerTeamId = winner,
            // The feed stamps no update time per series, so a live row's anchor is the
            // moment this app read it. That is a real time, not an inferred one.
            sourceUpdatedAtMillis = if (status == MatchState.LIVE) nowMillis else null,
            // The tier flag decides order inside a section, never whether a series shows:
            // a real cup with real teams belongs on the board, below the majors.
            isMajor = item.major == true
        )
    }.distinctBy { it.id }

/** The feed's kickoff, which is ISO 8601 with an explicit offset. */
internal fun parseStatRadarUtc(raw: String): Long? {
    val text = raw.trim()
    if (text.isEmpty()) return null
    val format = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.US)
    format.timeZone = TimeZone.getTimeZone("UTC")
    format.isLenient = false
    return try {
        format.parse(text)?.time
    } catch (error: Exception) {
        null
    }
}
