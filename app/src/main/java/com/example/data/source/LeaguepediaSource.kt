package com.example.data.source

import com.example.data.remote.EsportsNetworkClient
import com.example.data.remote.LeaguepediaApiService
import com.example.model.Match
import com.example.model.MatchState
import com.example.model.Team
import kotlinx.coroutines.CancellationException
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/**
 * League of Legends from Leaguepedia, the community wiki (lol.fandom.com).
 *
 * Why this route and not Riot's: Riot's developer API has no esports endpoints at all,
 * and the lolesports "persisted" API that used to answer without a key now refuses every
 * caller that is not the lolesports site itself. Leaguepedia publishes the same facts as
 * a wiki table, through MediaWiki's Cargo extension, and asks only that a client names
 * itself and asks sparingly.
 *
 * What this source is, said plainly so no screen has to guess:
 *  - **Fixtures and results, not live state.** The wiki has no in-progress flag. A match
 *    with no result is a scheduled row with its kickoff time and nothing else: no LIVE
 *    badge, no clock inferred from the calendar. A row becomes a result when a winner or
 *    a score appears.
 *  - **Polled every ten minutes.** The schedule is cached in memory for ten minutes, so
 *    the network sees one fetch per ten minutes however often the screen refreshes. The
 *    poll floor stays low so this source never slows the live games down; the cache is
 *    what keeps the request rate honest.
 *  - **Silent when it fails.** A wiki being slow, rate limiting or broken is not a
 *    reason to disturb the rest of the board: this returns a failure, the registry keeps
 *    the other sources' payloads, and the League of Legends group simply does not appear.
 *  - **A wiki's data is credited.** The licence and the credit line live in
 *    [NexusSources.leaguepedia], and this source's id is the key that finds them.
 */
class LeaguepediaSource(
    private val api: LeaguepediaApiService = EsportsNetworkClient.leaguepediaApi,
    private val clock: () -> Long = System::currentTimeMillis,
    /** One fetch per ten minutes; the screen may refresh as often as it likes. */
    private val cacheMillis: Long = TEN_MINUTES_MILLIS
) : EsportsSource {

    override val id = SOURCE_ID
    override val displayName = "Leaguepedia"

    override val gameIds = setOf(GAME_ID)

    override val capabilities = setOf(
        SourceCapability.COMPETITIONS,
        SourceCapability.FORWARD_SCHEDULE,
        SourceCapability.RESULTS
    )

    /**
     * A low floor on purpose: the registry's poll cadence is the slowest floor among the
     * sources, and a ten-minute floor here would have slowed the Dota live feed to one
     * update every ten minutes. The ten-minute discipline lives in the cache below.
     */
    override val minIntervalMillis = 2_000L

    private data class Cached(val fetchedAtMillis: Long, val matches: List<Match>)

    private var cache: Cached? = null

    override suspend fun fetch(request: SourceRequest): SourceOutcome {
        val now = clock()
        cache?.takeIf { now - it.fetchedAtMillis < cacheMillis }?.let { hit ->
            return SourceOutcome.Answered(SourcePayload(matches = hit.matches))
        }

        val from = dayString(now - LOOKBACK_MILLIS)
        val to = dayString(now + LOOKAHEAD_MILLIS)
        val response = try {
            api.cargoQuery(
                action = "cargoquery",
                format = "json",
                tables = "MatchSchedule",
                fields = SCHEDULE_FIELDS,
                // The window is in the query, not applied afterwards: a wiki table holds
                // every match ever played, and asking for all of it would be rude.
                where = "DateTime_UTC >= '$from 00:00:00' AND DateTime_UTC <= '$to 00:00:00'",
                orderBy = "DateTime_UTC ASC",
                limit = ROW_LIMIT
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            return SourceOutcome.Failed(
                reason = error.message ?: "Leaguepedia did not answer",
                retryable = true
            )
        }

        // Cargo reports a rate limit or a bad query inside a 200 response.
        response.error?.let { failure ->
            return SourceOutcome.Failed(
                reason = failure.info ?: failure.code ?: "Leaguepedia refused the query",
                retryable = true
            )
        }

        val rows = response.rows.orEmpty().mapNotNull { it.title }.filter { isMajorLeagueRow(it) }
        if (rows.isEmpty()) {
            // An empty schedule is an answer, not a failure: the wiki may genuinely have
            // nothing in the window, and the group then says nothing rather than lying.
            cache = Cached(fetchedAtMillis = now, matches = emptyList())
            return SourceOutcome.Answered(SourcePayload())
        }

        var imagesUnavailable = false
        val teamImages = try {
            loadTeamImages(rows)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            // Logos are the part that can be missing without the feed being wrong: every
            // team then keeps its letter tile.
            imagesUnavailable = true
            TeamImages(images = emptyMap(), tags = emptyMap())
        }

        val matches = mapRows(rows, teamImages.images, teamImages.tags, now)
        cache = Cached(fetchedAtMillis = now, matches = matches)
        return SourceOutcome.Answered(
            payload = SourcePayload(matches = matches),
            partialNote = if (imagesUnavailable) "team images unavailable" else null
        )
    }

    /** For tests and for an explicit refresh that should not reuse the cached page. */
    fun clearCache() {
        cache = null
    }

    private data class TeamImages(
        val images: Map<String, String>,
        val tags: Map<String, String>
    )

    /**
     * Team name -> logo url, in two calls: the Teams table knows the file name for a
     * team, and MediaWiki's imageinfo turns a file name into a CDN url.
     */
    private suspend fun loadTeamImages(rows: List<Map<String, Any?>>): TeamImages {
        val names = rows
            .flatMap { row -> listOf(row.str(FIELD_TEAM_A), row.str(FIELD_TEAM_B)) }
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(MAX_TEAM_LOOKUPS)
        if (names.isEmpty()) return TeamImages(emptyMap(), emptyMap())

        val teamsResponse = api.cargoQuery(
            action = "cargoquery",
            format = "json",
            tables = "Teams",
            fields = "Name,Short,Image",
            where = "Name IN (" + names.joinToString(",") { "'" + it.replace("'", "''") + "'" } + ")",
            orderBy = "Name ASC",
            limit = names.size.coerceAtLeast(1)
        )
        val teamRows = teamsResponse.rows.orEmpty().mapNotNull { it.title }
        val fileByName = mutableMapOf<String, String>()
        val tagByName = mutableMapOf<String, String>()
        teamRows.forEach { row ->
            val name = row.str("Name").trim()
            if (name.isEmpty()) return@forEach
            val file = row.str("Image").trim()
            if (file.isNotEmpty()) fileByName[name] = file
            val tag = row.str("Short").trim()
            if (tag.isNotEmpty()) tagByName[name] = tag
        }
        if (fileByName.isEmpty()) return TeamImages(emptyMap(), tagByName)

        val urlByTitle = mutableMapOf<String, String>()
        fileByName.values.distinct().chunked(IMAGE_BATCH).forEach { chunk ->
            val titles = chunk.joinToString("|") { "File:$it" }
            val info = api.imageInfo(
                action = "query",
                format = "json",
                prop = "imageinfo",
                infoProp = "url",
                titles = titles
            )
            info.query?.pages?.values?.forEach { page ->
                val title = page.title?.removePrefix("File:") ?: return@forEach
                val url = page.imageInfo?.firstOrNull()?.url ?: return@forEach
                if (url.isNotBlank()) urlByTitle[title] = url
            }
        }

        val images = fileByName.mapNotNull { (name, file) ->
            urlByTitle[file]?.let { name to it }
        }.toMap()
        return TeamImages(images = images, tags = tagByName)
    }

    companion object {
        const val SOURCE_ID = "leaguepedia"

        /** The game this source answers for, as a GameRecord id. */
        const val GAME_ID = "league-of-legends"

        /**
         * Leaguepedia asks clients to name themselves. This is the app, not a browser and
         * not a scraper pretending to be one.
         */
        const val USER_AGENT = "TrannoScores/1.0 (Android esports scores app)"

        const val TEN_MINUTES_MILLIS = 10L * 60L * 1000L

        /** Two days back covers a result that landed after midnight; a week forward is the board. */
        const val LOOKBACK_MILLIS = 2L * 24L * 60L * 60L * 1000L
        const val LOOKAHEAD_MILLIS = 7L * 24L * 60L * 60L * 1000L

        const val ROW_LIMIT = 100
        const val MAX_TEAM_LOOKUPS = 100
        const val IMAGE_BATCH = 40

        /** The schedule fields this adapter reads, named once. */
        const val SCHEDULE_FIELDS =
            "MatchId,Team1,Team2,Team1Score,Team2Score,DateTime_UTC,OverviewPage,BestOf,Winner"

        const val FIELD_TEAM_A = "Team1"
        const val FIELD_TEAM_B = "Team2"
    }
}

/** A Cargo cell as text: every value arrives as a string, and a missing field is empty. */
internal fun Map<String, Any?>.str(key: String): String {
    val value = this[key] ?: return ""
    return if (value is String) value else value.toString()
}

/** The team id this source builds, from the wiki's team name. */
internal fun leaguepediaTeamId(name: String): String =
    "lol-team-" + name.trim().lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), "-").trim('-')

private fun leaguepediaTeam(name: String, tag: String?, logoUrl: String?): Team =
    SourceMapping.team(
        id = leaguepediaTeamId(name),
        name = name,
        gameId = LeaguepediaSource.GAME_ID,
        tag = tag,
        logoUrl = logoUrl.orEmpty()
    )

/**
 * The wiki's rows as matches.
 *
 * A row is finished when the wiki reports a winner or a score, and scheduled otherwise.
 * There is no third state: the wiki has no live flag, and inferring one from the clock
 * would put a LIVE badge on a match that may not have started.
 */
internal fun mapRows(
    rows: List<Map<String, Any?>>,
    images: Map<String, String>,
    tags: Map<String, String>,
    nowMillis: Long
): List<Match> = rows.filter { isMajorLeagueRow(it) }.mapNotNull { row ->
    val matchId = row.str("MatchId").trim()
    if (matchId.isEmpty()) return@mapNotNull null
    val nameA = row.str(LeaguepediaSource.FIELD_TEAM_A).trim()
    val nameB = row.str(LeaguepediaSource.FIELD_TEAM_B).trim()

    val teamA = leaguepediaTeam(nameA, tags[nameA], images[nameA])
    val teamB = leaguepediaTeam(nameB, tags[nameB], images[nameB])

    val scoreA = row.str("Team1Score").trim().toIntOrNull()
    val scoreB = row.str("Team2Score").trim().toIntOrNull()
    val winnerRaw = row.str("Winner").trim()
    val finished = winnerRaw.isNotEmpty() || (scoreA != null && scoreB != null)
    val winnerId = when {
        winnerRaw == "1" || winnerRaw.equals(nameA, ignoreCase = true) -> teamA.id
        winnerRaw == "2" || winnerRaw.equals(nameB, ignoreCase = true) -> teamB.id
        else -> null
    }

    // "LEC/2027 Season/Winter Season": the league is the page's first segment, and the
    // rest is the stage. The board groups by game and heads each group with it, so this
    // is the competition line, not the game.
    val overview = row.str("OverviewPage").trim()
    val segments = overview.split("/").map { it.trim() }.filter { it.isNotEmpty() }
    val bestOf = row.str("BestOf").trim()

    SourceMapping.match(
        id = "leaguepedia-$matchId",
        gameId = LeaguepediaSource.GAME_ID,
        teamA = teamA,
        teamB = teamB,
        status = if (finished) MatchState.FINISHED else MatchState.SCHEDULED,
        tournamentName = segments.firstOrNull().orEmpty(),
        stage = segments.drop(1).joinToString(" "),
        format = if (bestOf.isEmpty()) "" else "BO$bestOf",
        // Cargo returns the column as "DateTime UTC"; the underscore form is accepted too
        // so a field-name change cannot silently empty every kickoff time.
        scheduledAtMillis = parseLeaguepediaUtc(row.str("DateTime UTC"))
            ?: parseLeaguepediaUtc(row.str("DateTime_UTC")),
        scoreA = scoreA,
        scoreB = scoreB,
        reportedWinnerTeamId = winnerId,
        // The wiki stamps no update time of its own, so the row's anchor is the moment
        // this app read the page. That is a real time, not an inferred one, and it is
        // what lets a row say how old it is instead of looking freshly confirmed.
        sourceUpdatedAtMillis = nowMillis
    )
}.distinctBy { it.id }

/**
 * The leagues a board is about.
 *
 * The wiki schedules everything, including regional invitationals and amateur cups, and
 * in the off-season those are most of what it has. A row from one of them dropped next to
 * a Dota pro match reads as noise rather than as a score. This is the tier the app shows:
 * the major regional leagues - Korea, China, EMEA, the Americas, Brazil, Vietnam, the
 * Pacific, Japan and Asia-Pacific - and the international events.
 *
 * LTA and First Stand are here because they are the 2025-onward names for the Americas
 * league and the season opener: leaving them out would hide the tier this list is for.
 * A page whose first segment is not on this list is a tournament this app does not show,
 * and an empty board on a quiet day is the honest outcome of that.
 */
internal val MAJOR_LEAGUE_PAGES: Set<String> = setOf(
    "LCK",
    "LPL",
    "LEC",
    "LCS",
    "LTA",
    "LTA North",
    "LTA South",
    "CBLOL",
    "VCS",
    "PCS",
    "LJL",
    "LCP",
    "World Championship",
    "Worlds",
    "Mid-Season Invitational",
    "First Stand"
)

/** The league a wiki overview page belongs to: "LEC/2027 Season/Winter" -> "LEC". */
internal fun isMajorLeaguePage(overviewPage: String): Boolean {
    val league = overviewPage.trim().substringBefore('/').trim()
    if (league.isEmpty()) return false
    return MAJOR_LEAGUE_PAGES.any { it.equals(league, ignoreCase = true) }
}

/**
 * Whether a row belongs on the board at all: a league the app shows, two named teams, and
 * no placeholder. "TBD vs TBD" is a bracket slot, not a fixture.
 */
internal fun isMajorLeagueRow(row: Map<String, Any?>): Boolean {
    if (!isMajorLeaguePage(row.str("OverviewPage"))) return false
    val nameA = row.str(LeaguepediaSource.FIELD_TEAM_A).trim()
    val nameB = row.str(LeaguepediaSource.FIELD_TEAM_B).trim()
    if (nameA.isEmpty() || nameB.isEmpty()) return false
    if (nameA.equals("TBD", ignoreCase = true) || nameB.equals("TBD", ignoreCase = true)) return false
    return true
}

/** A wiki timestamp, which is UTC and has no zone marker in it. */
internal fun parseLeaguepediaUtc(raw: String): Long? {
    val text = raw.trim()
    if (text.isEmpty()) return null
    val format = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
    format.timeZone = TimeZone.getTimeZone("UTC")
    format.isLenient = false
    return try {
        format.parse(text)?.time
    } catch (error: Exception) {
        null
    }
}

/** A UTC calendar day, for the query window. */
internal fun dayString(millis: Long): String {
    val format = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    format.timeZone = TimeZone.getTimeZone("UTC")
    return format.format(java.util.Date(millis))
}
