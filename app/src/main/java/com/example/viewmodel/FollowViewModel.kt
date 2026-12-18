package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.analysis.NexusCapability
import com.example.analysis.NexusCoverage
import com.example.data.catalog.CatalogResult
import com.example.data.catalog.ObservedTeams
import com.example.data.catalog.TeamCatalog
import com.example.data.local.EsportsDatabase
import com.example.data.local.EsportsLocalRepository
import com.example.data.source.OpenDotaTeamListSource
import com.example.model.GameCatalog
import com.example.model.GameRecord
import com.example.model.Team
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The team a follow is waiting on, with the game whose limits the warning is about. */
data class FollowWarning(
    val team: Team,
    val gameName: String
)

data class FollowState(
    val games: List<GameRecord> = GameCatalog.games,
    val gameId: String = GameCatalog.games.firstOrNull()?.id.orEmpty(),
    val query: String = "",
    val searching: Boolean = false,
    val result: CatalogResult? = null,
    val followed: List<Team> = emptyList(),
    /** Set while the "this game has no live scores" warning is on screen. */
    val pendingWarning: FollowWarning? = null,
    /** When a follow was last written, so the list can say when it last changed. */
    val lastChangedMillis: Long? = null
) {
    val game: GameRecord? get() = games.firstOrNull { it.id == gameId }
    fun isFollowed(team: Team): Boolean = followed.any {
        it.gameId == team.gameId && it.tag.equals(team.tag, ignoreCase = true)
    }
}

/**
 * The follow surface.
 *
 * Three jobs, and the third is the one that keeps it honest:
 *  1. search a game's teams through [TeamCatalog], which knows the difference between
 *     "no team list for this game", "the source failed" and "these teams came from
 *     matches we have seen";
 *  2. write follows to Room, so they survive a restart and UP NEXT has something to
 *     match on;
 *  3. warn once, before the first follow in a game with no live scores. A person who
 *     follows a CS2 team and never sees a live score will decide the app is broken, and
 *     they would be right: better to say it before the follow than after.
 */
class FollowViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = EsportsLocalRepository(EsportsDatabase.getDatabase(application))

    /** Only the source that can actually list teams. Observed teams come from the feed. */
    private val catalog = TeamCatalog(listOf(OpenDotaTeamListSource()))

    private val _state = MutableStateFlow(FollowState())
    val state: StateFlow<FollowState> = _state.asStateFlow()

    /** What Now needs for UP NEXT. Kept as tags, which is what a row carries. */
    val followedTags: StateFlow<Set<String>> = repository.followedTeamTags
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    private var searchJob: Job? = null

    init {
        viewModelScope.launch {
            repository.followedTeams.collect { teams ->
                _state.update { it.copy(followed = teams) }
            }
        }
        search()
    }

    fun selectGame(gameId: String) {
        _state.update { it.copy(gameId = gameId, result = null) }
        search()
    }

    fun setQuery(query: String) {
        _state.update { it.copy(query = query) }
        search()
    }

    fun refresh() = search()

    private fun search() {
        val snapshot = _state.value
        if (snapshot.gameId.isBlank()) return
        // A new keystroke replaces the previous search rather than racing it: the last
        // query typed is the one the list must show.
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            _state.update { it.copy(searching = true) }
            val result = catalog.search(
                gameId = snapshot.gameId,
                query = snapshot.query,
                observed = ObservedTeams.forGame(snapshot.gameId)
            )
            _state.update { current ->
                // Only apply a result that still belongs to the game and query on screen.
                if (current.gameId != snapshot.gameId || current.query != snapshot.query) current
                else current.copy(result = result, searching = false)
            }
        }
    }

    fun toggleFollow(team: Team) {
        val following = _state.value.isFollowed(team)
        if (following) {
            applyFollow(team, follow = false)
            return
        }
        if (needsLiveWarning(team)) {
            val gameName = GameCatalog.nameFor(team.gameId).orEmpty()
            _state.update { it.copy(pendingWarning = FollowWarning(team = team, gameName = gameName)) }
            return
        }
        applyFollow(team, follow = true)
    }

    /** The warning was read and accepted. */
    fun confirmPendingFollow() {
        val pending = _state.value.pendingWarning ?: return
        _state.update { it.copy(pendingWarning = null) }
        applyFollow(pending.team, follow = true)
    }

    fun dismissWarning() {
        _state.update { it.copy(pendingWarning = null) }
    }

    /**
     * True only for the first follow in a game that cannot show live scores.
     *
     * Once a team in that game is followed the warning has been read, so following a
     * second one does not repeat it. It is "once", not "never".
     */
    private fun needsLiveWarning(team: Team): Boolean {
        if (NexusCoverage.can(team.gameId, NexusCapability.LIVE_SCORE)) return false
        return _state.value.followed.none { it.gameId == team.gameId }
    }

    private fun applyFollow(team: Team, follow: Boolean) {
        viewModelScope.launch {
            repository.setFollowed(team, follow)
            _state.update { it.copy(lastChangedMillis = System.currentTimeMillis()) }
        }
    }
}
