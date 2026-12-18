package com.example.data.source

import com.example.data.remote.EsportsNetworkClient
import com.example.data.remote.OpenDotaApiService
import com.example.data.remote.OpenDotaLiveGameDto
import com.example.data.remote.OpenDotaProMatchDto
import com.example.data.remote.OpenDotaTeamDto
import com.example.model.Match
import com.example.model.Team
import com.example.model.MatchState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

/**
 * Dota 2 from OpenDota.
 *
 * Two capabilities, kept apart on purpose:
 *  - the feed (live games and pro matches), which is what the app shows;
 *  - the team list, which is a catalogue question and is answered by /teams in full.
 *
 * The old app asked for /teams on every refresh and then threw away all but fifteen
 * entries, so the picker could only ever offer fifteen Dota teams. Nothing is
 * truncated here.
 */
class OpenDotaSource(
    private val api: OpenDotaApiService = EsportsNetworkClient.openDotaApi
) : EsportsSource {

    override val id = SOURCE_ID
    override val displayName = "OpenDota"
    override val gameIds = setOf("dota2")
    override val capabilities = setOf(
        SourceCapability.RESULTS,
        SourceCapability.LIVE_STATE,
        SourceCapability.TEAM_LIST
    )
    override val minIntervalMillis = 15_000L

    override suspend fun fetch(request: SourceRequest): SourceOutcome {
        // The match feeds carry team ids and no logos. Before mapping them, make sure the
        // id -> logo join has been filled from /teams at least once this session, so the
        // crest renderer is never handed an empty URL for a team that has a logo.
        ensureTeamLogos()
        val live = runCatchingOutcome { api.getLiveGames() }
        val pro = runCatchingOutcome { api.getProMatches() }

        if (live.isFailure && pro.isFailure) {
            return SourceOutcome.Failed(
                reason = pro.exceptionOrNull()?.message ?: "OpenDota did not answer",
                retryable = true
            )
        }

        val matches = mutableListOf<Match>()
        val notes = mutableListOf<String>()

        // Every team the rows are about to draw, live first and then the results, so a
        // gap is filled before the team is built rather than after it is on screen.
        resolveTeamLogos(
            live.getOrNull().orEmpty().flatMap { game ->
                listOfNotNull(game.teamIdRadiant, game.teamIdDire)
            } + pro.getOrNull().orEmpty().flatMap { match ->
                listOfNotNull(match.radiantTeamId, match.direTeamId)
            }
        )

        val liveGames = live.getOrNull()
        if (liveGames != null) {
            matches += liveGames.mapNotNull { mapLiveGame(it) }
        } else {
            notes += "live games unavailable"
        }
        val proMatches = pro.getOrNull()
        if (proMatches != null) {
            matches += proMatches.mapNotNull { mapProMatch(it) }
        } else {
            notes += "pro results unavailable"
        }

        return SourceOutcome.Answered(
            payload = SourcePayload(matches = matches.distinctBy { it.id }),
            partialNote = notes.takeIf { it.isNotEmpty() }?.joinToString(", ")
        )
    }

    @Volatile
    private var logosFetchedAtMillis: Long = 0L

    @Volatile
    private var logoAttemptAtMillis: Long = 0L

    /**
     * Fills the team id -> logo join from /teams when it is empty or a day old.
     *
     * One request for the whole catalogue, and a failure is not fatal: the feed still
     * answers, the rows simply keep their letter tiles. A retry waits five minutes so a
     * broken /teams cannot turn every refresh into two requests.
     */
    private suspend fun ensureTeamLogos() {
        val now = System.currentTimeMillis()
        if (!com.example.data.catalog.TeamLogos.isEmpty() && now - logosFetchedAtMillis < LOGO_CACHE_MILLIS) return
        if (now - logoAttemptAtMillis < LOGO_RETRY_MILLIS) return
        logoAttemptAtMillis = now
        val teams = runCatching { api.getTeams() }.getOrNull() ?: return
        teams.forEach { dto ->
            com.example.data.catalog.TeamLogos.record(
                teamId = teamKey(dto.teamId),
                logoUrl = dto.logoUrl.orEmpty(),
                tag = dto.tag.orEmpty()
            )
        }
        if (!com.example.data.catalog.TeamLogos.isEmpty()) logosFetchedAtMillis = now
    }

    /**
     * Asks /teams/{id} for the teams the feed names that the catalogue never covered.
     *
     * /teams is the top thousand teams by rating. One live snapshot of the Dota feed held
     * thirty-eight team ids and twenty-nine of them were outside that list, so their
     * logos were never requested and every one of them drew a letter tile while its logo
     * sat on Valve's CDN. This closes that gap, keyed on the provider's own team id -
     * never on a name, because six registrations share the name Kalmychata and one of
     * them stopped playing in August 2025.
     *
     * Bounded on purpose: at most [MAX_TEAM_LOGO_LOOKUPS] new ids per fetch, six at a
     * time, and a team the source has already answered for is never asked again. A failed
     * request records nothing, so it is retried on the next refresh; an answer with no
     * logo is recorded as final.
     */
    private suspend fun resolveTeamLogos(teamIds: List<Long>) {
        val gaps = teamIds
            .filter { it > 0L }
            .distinct()
            .filter { !com.example.data.catalog.TeamLogos.isKnown(teamKey(it)) }
            .take(MAX_TEAM_LOGO_LOOKUPS)
        if (gaps.isEmpty()) return
        gaps.chunked(TEAM_LOGO_LOOKUP_CHUNK).forEach { chunk ->
            coroutineScope {
                chunk.map { numeric ->
                    async {
                        val dto = try {
                            api.getTeam(numeric)
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (error: Exception) {
                            null
                        }
                        val key = teamKey(numeric)
                        when {
                            // A request that did not answer records nothing, so the next
                            // refresh asks again rather than giving up on the team.
                            dto == null -> Unit
                            dto.logoUrl.isNullOrBlank() -> {
                                com.example.data.catalog.TeamLogos.recordMissing(key)
                                com.example.data.catalog.TeamLogos.record(key, "", dto.tag.orEmpty())
                            }
                            else -> com.example.data.catalog.TeamLogos.record(
                                teamId = key,
                                logoUrl = dto.logoUrl,
                                tag = dto.tag.orEmpty()
                            )
                        }
                    }
                }.forEach { it.await() }
            }
        }
    }

    /** The team id the whole app uses, built from OpenDota's numeric one. */
    private fun teamKey(teamId: Long): String = "$TEAM_KEY_PREFIX$teamId"

    private inline fun <T> runCatchingOutcome(block: () -> T): Result<T> = try {
        Result.success(block())
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        Result.failure(error)
    }

    private fun mapLiveGame(dto: OpenDotaLiveGameDto): Match? {
        val id = dto.matchId?.takeIf { it.isNotBlank() } ?: return null
        val nameA = dto.teamNameRadiant?.takeIf { it.isNotBlank() } ?: return null
        val nameB = dto.teamNameDire?.takeIf { it.isNotBlank() } ?: return null
        val idA = "opendota-team-${dto.teamIdRadiant ?: nameA.lowercase()}"
        val idB = "opendota-team-${dto.teamIdDire ?: nameB.lowercase()}"
        val teamA = SourceMapping.team(
            id = idA,
            name = nameA,
            gameId = "dota2",
            tag = com.example.data.catalog.TeamLogos.tagFor(idA),
            logoUrl = com.example.data.catalog.TeamLogos.forId(idA)
        )
        val teamB = SourceMapping.team(
            id = idB,
            name = nameB,
            gameId = "dota2",
            tag = com.example.data.catalog.TeamLogos.tagFor(idB),
            logoUrl = com.example.data.catalog.TeamLogos.forId(idB)
        )
        return SourceMapping.match(
            id = "opendota-live-$id",
            gameId = "dota2",
            teamA = teamA,
            teamB = teamB,
            status = MatchState.LIVE,
            // The live endpoint reports a league id but not its name, so the
            // competition stays unnamed rather than being guessed from the id.
            tournamentName = "",
            scheduledAtMillis = SourceMapping.millisFromSeconds(dto.activateTime),
            scoreA = dto.radiantScore,
            scoreB = dto.direScore,
            // The live clock's anchor: how much match time the source last reported,
            // and when it reported it. Without both, the row has no clock to show.
            liveElapsedSeconds = dto.gameTime?.takeIf { it >= 0 },
            sourceUpdatedAtMillis = SourceMapping.millisFromSeconds(dto.lastUpdateTime)
        )
    }

    private fun mapProMatch(dto: OpenDotaProMatchDto): Match? {
        val nameA = dto.radiantName?.takeIf { it.isNotBlank() } ?: return null
        val nameB = dto.direName?.takeIf { it.isNotBlank() } ?: return null
        val finished = dto.duration != null || dto.radiantWin != null
        val idA = "opendota-team-${dto.radiantTeamId ?: nameA.lowercase()}"
        val idB = "opendota-team-${dto.direTeamId ?: nameB.lowercase()}"
        val teamA = SourceMapping.team(
            id = idA,
            name = nameA,
            gameId = "dota2",
            tag = com.example.data.catalog.TeamLogos.tagFor(idA),
            logoUrl = com.example.data.catalog.TeamLogos.forId(idA)
        )
        val teamB = SourceMapping.team(
            id = idB,
            name = nameB,
            gameId = "dota2",
            tag = com.example.data.catalog.TeamLogos.tagFor(idB),
            logoUrl = com.example.data.catalog.TeamLogos.forId(idB)
        )
        val winner = dto.radiantWin?.let { radiantWon -> if (radiantWon) teamA.id else teamB.id }
        return SourceMapping.match(
            id = "opendota-pro-${dto.matchId}",
            gameId = "dota2",
            teamA = teamA,
            teamB = teamB,
            status = if (finished) MatchState.FINISHED else MatchState.SCHEDULED,
            tournamentName = dto.leagueName.orEmpty(),
            scheduledAtMillis = SourceMapping.millisFromSeconds(dto.startTime),
            scoreA = dto.radiantScore,
            scoreB = dto.direScore,
            reportedWinnerTeamId = winner
        )
    }

    companion object {
        const val SOURCE_ID = "opendota"

        /** The prefix every OpenDota team id carries in this app. */
        const val TEAM_KEY_PREFIX = "opendota-team-"

        /** New single-team lookups one fetch may make. The rest wait for the next one. */
        const val MAX_TEAM_LOGO_LOOKUPS = 24

        /** How many of those run at once. */
        const val TEAM_LOGO_LOOKUP_CHUNK = 6

        /** How long the team id -> logo join is trusted before /teams is asked again. */
        const val LOGO_CACHE_MILLIS = 24L * 60L * 60L * 1000L

        /** A failed /teams waits this long before the feed tries again. */
        const val LOGO_RETRY_MILLIS = 5L * 60L * 1000L
    }
}

/**
 * The Dota 2 team catalogue: OpenDota's /teams, complete.
 *
 * It is a separate object because it is a separate question with a different failure
 * mode and a different cache lifetime: the list changes slowly, while the feed changes
 * every minute.
 */
/**
 * How many recorded professional matches a team needs before it is offered in the
 * catalogue. Ten is a judgement, not a measurement: a pub stack does not accumulate ten
 * recorded wins and losses, while an org's roster passes it in a weekend. It is a named
 * constant so it can be argued with in one place.
 */
internal const val MIN_PROFESSIONAL_MATCHES = 10

class OpenDotaTeamListSource(
    private val api: OpenDotaApiService = EsportsNetworkClient.openDotaApi,
    private val clock: () -> Long = System::currentTimeMillis,
    private val cacheMillis: Long = 6 * 60 * 60 * 1000L
) : TeamListSource {

    override val id = OpenDotaSource.SOURCE_ID
    override val displayName = "OpenDota"
    override val gameIds = setOf("dota2")

    private var cached: List<Team>? = null
    private var cachedAt: Long = 0L

    override suspend fun teamsFor(gameId: String): TeamListOutcome {
        if (gameId != "dota2") {
            return TeamListOutcome.Failed("OpenDota has no team list for $gameId")
        }
        val now = clock()
        // Inside the cache window this list is simply the current one; it is not stale.
        cached?.takeIf { now - cachedAt < cacheMillis }?.let { return TeamListOutcome.Listed(it) }
        return try {
            val teams = mapTeams(api.getTeams())
            // The join the match feed needs: team id -> logo, recorded once here and read
            // wherever a live or pro match builds its teams.
            com.example.data.catalog.TeamLogos.record(teams)
            cached = teams
            cachedAt = now
            TeamListOutcome.Listed(teams)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            // A stale list beats an empty one, but only if it says it is stale: the
            // caller prints the age, so the user is not told yesterday's list is today's.
            val fallback = cached
            if (fallback != null) {
                TeamListOutcome.Listed(
                    fallback,
                    servedFromCache = true,
                    cachedAtMillis = cachedAt,
                    failureReason = error.message ?: "the team list did not come back"
                )
            } else {
                TeamListOutcome.Failed(error.message ?: "the team list did not come back")
            }
        }
    }

    /** Every team OpenDota returns, with its own tag, rating and record where reported. */
    /** The floor this catalogue uses, in matches played (wins + losses). */
    internal fun isProfessional(dto: OpenDotaTeamDto): Boolean {
        if (dto.logoUrl.isNullOrBlank()) return false
        val played = (dto.wins ?: 0) + (dto.losses ?: 0)
        return played >= MIN_PROFESSIONAL_MATCHES
    }

    internal fun mapTeams(dtos: List<OpenDotaTeamDto>): List<Team> = dtos
        .filter { !it.name.isNullOrBlank() }
        // Valve registers every account that ever played, so OpenDota's team list holds
        // 21,000+ entries including pub stacks and joke names ("#section80.", "$5JuNGz$").
        // Offering those as teams to follow is the app telling the user it is broken.
        // The bar for the catalogue is a professional-looking team, stated so it can be
        // argued with:
        //   1. the source publishes a logo for it (Valve only images real orgs), and
        //   2. it has played at least MIN_PROFESSIONAL_MATCHES recorded matches.
        // Nothing is deleted from the model: a team that fails the bar is simply not
        // offered as a search result, and a search that matches nothing says so.
        .filter { isProfessional(it) }
        .sortedByDescending { (it.wins ?: 0) + (it.losses ?: 0) }
        .map { dto ->
            val name = dto.name!!.trim()
            val wins = dto.wins
            val losses = dto.losses
            SourceMapping.team(
                id = "opendota-team-${dto.teamId}",
                name = name,
                gameId = "dota2",
                tag = dto.tag,
                winLoss = if (wins != null && losses != null) "$wins-$losses" else "",
                rank = 0,
                logoUrl = dto.logoUrl.orEmpty()
            )
        }
}
