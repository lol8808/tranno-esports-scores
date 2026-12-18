package com.example.data.source

import com.example.model.Match
import com.example.model.NewsArticle
import com.example.model.Team

/**
 * What one source is being asked for.
 *
 * Sources are asked for everything they have, not for a filtered slice: the merge
 * decides what is relevant once it can see all of it.
 */
data class SourceRequest(
    val nowMillis: Long,
    /** Teams the user follows, so a source can ask its own API for less where it can. */
    val followedTeamKeys: Set<String> = emptySet()
)

/** What a source returned. Empty lists are an answer, not a failure. */
data class SourcePayload(
    val matches: List<Match> = emptyList(),
    val teams: List<Team> = emptyList(),
    val news: List<NewsArticle> = emptyList()
)

/**
 * The three ways a source can come back.
 *
 * Answered carries an optional note for the case where part of the source worked
 * (live scores yes, results no) so the status can say which part is missing instead
 * of reporting the whole source as down.
 */
sealed interface SourceOutcome {
    data class Answered(val payload: SourcePayload, val partialNote: String? = null) : SourceOutcome
    data class Failed(val reason: String, val retryable: Boolean = true) : SourceOutcome
    data object Throttled : SourceOutcome

    /**
     * The credential was refused: a 401 or a 403.
     *
     * This is not a failure the poller can retry its way out of, and it must not read
     * as "the source is down" while old data sits on screen looking current. A key can
     * be deactivated without notice, so the app says the key is gone.
     */
    data class CredentialRejected(val reason: String) : SourceOutcome
}

/**
 * What an adapter can supply for the games it serves.
 *
 * Declared, never inferred: the coverage a game page prints is computed from these,
 * so a game with no forward-schedule adapter says it has no schedule rather than
 * showing an empty list that looks like a broken app.
 */
enum class SourceCapability {
    TEAM_LIST,
    COMPETITIONS,
    FORWARD_SCHEDULE,
    RESULTS,
    LIVE_STATE
}

/**
 * One place the app can get esports data from.
 *
 * Every implementation owns three facts about itself, and the app never guesses
 * them: which games it can answer for, how often it may be called, and how it fails.
 */
interface EsportsSource {
    val id: String
    val displayName: String

    /** The games this source can actually answer for, by GameRecord id. A game not listed here is not asked. */
    val gameIds: Set<String>

    /** What this source can supply. A screen never guesses: it reads these. */
    val capabilities: Set<SourceCapability>

    /** The smallest gap this app will leave between two calls to this source. */
    val minIntervalMillis: Long

    suspend fun fetch(request: SourceRequest): SourceOutcome
}

/**
 * A source that can list the teams that exist in a game, which is a different
 * question from "which teams appeared in the matches you just returned".
 */
interface TeamListSource {
    val id: String
    val displayName: String
    val gameIds: Set<String>

    /** The whole team list for one game, or a failure that names what went wrong. */
    suspend fun teamsFor(gameId: String): TeamListOutcome
}

/**
 * What a team list came back as.
 *
 * A cached list is not a fresh one. When a refresh fails and the source falls back to
 * what it already had, it says so here instead of returning success: the caller has to
 * be able to print "this list is from yesterday" rather than implying it is current.
 */
sealed interface TeamListOutcome {
    /** Real teams. [servedFromCache] is true only when a failed refresh fell back to them. */
    data class Listed(
        val teams: List<Team>,
        val servedFromCache: Boolean = false,
        val cachedAtMillis: Long? = null,
        /** Why the refresh failed, when this list is a fallback. Null for a fresh list. */
        val failureReason: String? = null
    ) : TeamListOutcome

    /** No list, and why. A failure is never reported as an empty team list. */
    data class Failed(val reason: String) : TeamListOutcome
}
