package com.example.data.local

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.room.withTransaction
import com.example.model.MatchAlertPreferences
import com.example.model.Player
import com.example.model.Region
import com.example.model.Team
import com.example.model.ThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/**
 * Local Repository using Room to persist:
 * - Followed teams, custom teams, and primary favourite team
 * - Followed players
 * - Regional groupings and active region selection
 */
class EsportsLocalRepository(
    private val database: EsportsDatabase
) {
    private val teamDao = database.teamDao()
    private val playerDao = database.playerDao()
    private val regionDao = database.regionDao()
    private val preferencesDao = database.userPreferencesDao()

    private val alertsDao = database.matchAlertPreferencesDao()
    private val reminderDao = database.matchReminderDao()
    private val seedMutex = Mutex()
    private var seeded = false

    private fun <T> afterSeed(source: Flow<T>): Flow<T> = flow {
        seedInitialDataIfNeeded()
        emitAll(source)
    }

    // --- Teams Flows ---
    val allTeams: Flow<List<Team>> = afterSeed(teamDao.getAllTeams()).map { list ->
        list.map { it.toDomainTeam() }
    }

    val followedTeamTags: Flow<Set<String>> = afterSeed(teamDao.getFollowedTeamTags()).map { it.toSet() }

    /** The followed teams themselves, so a screen can name them instead of only counting. */
    val followedTeams: Flow<List<Team>> = afterSeed(teamDao.getFollowedTeams()).map { list ->
        list.map { it.toDomainTeam() }
    }

    val primaryFavoriteTeamTag: Flow<String?> = afterSeed(preferencesDao.getPreferenceFlow(PREF_PRIMARY_FAVORITE_TEAM))

    // --- Players Flows ---
    val followedPlayerIds: Flow<Set<String>> = afterSeed(playerDao.getFollowedPlayerIds()).map { it.toSet() }

    // --- Region Flows ---
    val allRegions: Flow<List<RegionGroupEntity>> = afterSeed(regionDao.getAllRegions())

    val selectedRegion: Flow<Region> = afterSeed(preferencesDao.getPreferenceFlow(PREF_SELECTED_REGION)).map { code ->
        if (code != null) {
            Region.entries.find { it.code.equals(code, ignoreCase = true) } ?: Region.ALL
        } else {
            Region.ALL
        }
    }

    // --- Team Operations ---
    suspend fun toggleFollowTeam(tag: String, isFollowed: Boolean, team: Team? = null) {
        seedInitialDataIfNeeded()
        database.withTransaction {
            if (team != null && team.tag == tag) teamDao.insertTeamIfMissing(team.toEntity())
            check(teamDao.updateFollowStatus(tag, isFollowed) > 0) { "Team is not in the local database" }
        }
    }

    /**
     * Follows or unfollows a team that may never have been stored before.
     *
     * The old path asserted the team was already in the table, which is exactly wrong for
     * a catalogue search: the team the user just found is not in the database yet. This
     * inserts it first (ignoring a duplicate) and then sets the flag, so a follow from
     * search and a follow from a match row behave the same.
     */
    suspend fun setFollowed(team: Team, followed: Boolean) = withContext(Dispatchers.IO) {
        seedInitialDataIfNeeded()
        database.withTransaction {
            teamDao.insertTeamIfMissing(team.toEntity(isFollowed = followed))
            teamDao.updateFollowStatus(team.tag, followed)
        }
    }

    suspend fun setPrimaryFavoriteTeam(teamTag: String) = withContext(Dispatchers.IO) {
        seedInitialDataIfNeeded()
        teamDao.setPrimaryFavorite(teamTag)
        teamDao.updateFollowStatus(teamTag, true)
        preferencesDao.setPreference(
            UserPreferenceEntity(
                key = PREF_PRIMARY_FAVORITE_TEAM,
                value = teamTag
            )
        )
    }

    suspend fun addCustomTeam(team: Team, asFavorite: Boolean = true) = withContext(Dispatchers.IO) {
        seedInitialDataIfNeeded()
        val entity = team.toEntity(
            isFollowed = true,
            isPrimaryFavorite = asFavorite
        )
        teamDao.insertTeam(entity)
        if (asFavorite) {
            setPrimaryFavoriteTeam(team.tag)
        }
    }

    suspend fun deleteCustomTeam(tag: String) = withContext(Dispatchers.IO) {
        seedInitialDataIfNeeded()
        teamDao.deleteCustomTeam(tag)
    }

    // --- Player Operations ---
    suspend fun toggleFollowPlayer(playerId: String, isFollowed: Boolean) = withContext(Dispatchers.IO) {
        seedInitialDataIfNeeded()
        check(playerDao.updateFollowStatus(playerId, isFollowed) > 0) { "Player is not in the local database" }
    }

    // --- Region Operations ---
    suspend fun setSelectedRegion(region: Region) = withContext(Dispatchers.IO) {
        seedInitialDataIfNeeded()
        preferencesDao.setPreference(
            UserPreferenceEntity(
                key = PREF_SELECTED_REGION,
                value = region.code
            )
        )
    }

    private fun List<MatchAlertPreferenceEntity>.toPreferenceMap(): Map<String, MatchAlertPreferences> =
        associate { it.matchId to MatchAlertPreferences(it.notifyMatchPoints, it.notifyClutches, it.notifyMapDeciders) }

    val matchAlertPreferences: Flow<Map<String, MatchAlertPreferences>> =
        afterSeed(alertsDao.observePreferences()).map { it.toPreferenceMap() }

    suspend fun saveMatchAlertPreferences(matchId: String, preferences: MatchAlertPreferences): Map<String, MatchAlertPreferences> {
        seedInitialDataIfNeeded()
        return database.withTransaction {
            alertsDao.upsert(MatchAlertPreferenceEntity(
                matchId, preferences.notifyMatchPoints, preferences.notifyClutches, preferences.notifyMapDeciders
            ))
            alertsDao.getAllPreferences().toPreferenceMap()
        }
    }

    // --- Last successful sync ---
    suspend fun recordSuccessfulSync(atMillis: Long) {
        preferencesDao.setPreference(UserPreferenceEntity(PREF_LAST_SUCCESSFUL_SYNC, atMillis.toString()))
    }

    /** Null until a sync has ever succeeded on this device. */
    suspend fun lastSuccessfulSync(): Long? {
        seedInitialDataIfNeeded()
        return preferencesDao.getPreference(PREF_LAST_SUCCESSFUL_SYNC)?.toLongOrNull()
    }

    // --- First run, appearance, per-team alerts ---
    /**
     * False until the first-run flow has been finished or skipped once. An absent
     * preference reads as false, which is what opens the flow on the next launch.
     */
    val onboardingComplete: Flow<Boolean> =
        afterSeed(preferencesDao.getPreferenceFlow(PREF_ONBOARDING_COMPLETE)).map { it == "true" }

    suspend fun markOnboardingComplete() = withContext(Dispatchers.IO) {
        preferencesDao.setPreference(UserPreferenceEntity(PREF_ONBOARDING_COMPLETE, "true"))
    }

    val themeMode: Flow<ThemeMode> =
        afterSeed(preferencesDao.getPreferenceFlow(PREF_THEME_MODE)).map { ThemeMode.fromStored(it) }

    suspend fun setThemeMode(mode: ThemeMode) = withContext(Dispatchers.IO) {
        preferencesDao.setPreference(UserPreferenceEntity(PREF_THEME_MODE, mode.storedValue))
    }

    /**
     * Teams whose match alerts the user switched off. Empty means every followed
     * team alerts, which is the state a fresh install is in.
     */
    val mutedTeamTags: Flow<Set<String>> =
        afterSeed(preferencesDao.getPreferenceFlow(PREF_MUTED_TEAMS)).map { stored ->
            stored?.split(MUTED_TEAM_SEPARATOR)?.filter { it.isNotBlank() }?.toSet().orEmpty()
        }

    // Serialises the read-modify-write on the muted set: two switches tapped in quick
    // succession would otherwise both read the same list and one toggle would vanish.
    private val alertWriteMutex = Mutex()

    suspend fun setTeamAlertsEnabled(tag: String, enabled: Boolean) = withContext(Dispatchers.IO) {
        alertWriteMutex.withLock {
            val current = mutedTeamTags.first()
            val next = if (enabled) current - tag else current + tag
            preferencesDao.setPreference(
                UserPreferenceEntity(PREF_MUTED_TEAMS, next.sorted().joinToString(MUTED_TEAM_SEPARATOR))
            )
        }
    }

    /**
     * Articles the user bookmarked. In memory these lived only until the process died,
     * so the Saved tab's "Bookmarked News" section was empty again after every restart.
     */
    val bookmarkedArticleIds: Flow<Set<String>> =
        afterSeed(preferencesDao.getPreferenceFlow(PREF_BOOKMARKS)).map { decodeBookmarkIds(it) }

    suspend fun setBookmarkedArticleIds(ids: Set<String>) = withContext(Dispatchers.IO) {
        preferencesDao.setPreference(UserPreferenceEntity(PREF_BOOKMARKS, encodeBookmarkIds(ids)))
    }

    /**
     * Commits a whole follow selection in one transaction, for the first-run flow.
     *
     * [currentlyFollowed] is passed in rather than read back here: reading a Room
     * Flow from inside a transaction blocks on the connection the transaction holds.
     */
    suspend fun applyFollowSelection(
        selected: Set<String>,
        currentlyFollowed: Set<String>,
        catalog: List<Team>
    ) = withContext(Dispatchers.IO) {
        seedInitialDataIfNeeded()
        database.withTransaction {
            catalog.filter { it.tag in selected }.forEach { teamDao.insertTeamIfMissing(it.toEntity()) }
            (currentlyFollowed - selected).forEach { tag -> teamDao.updateFollowStatus(tag, false) }
            selected.forEach { tag -> teamDao.updateFollowStatus(tag, true) }
        }
    }

    /**
     * Drops the records the app can rebuild on its own: the last-sync stamp and
     * every stored per-match alert preference. Follows, players, custom teams,
     * reminders and the user's other preferences are deliberately left alone.
     */
    suspend fun clearRebuildableRecords() = withContext(Dispatchers.IO) {
        database.withTransaction {
            preferencesDao.deletePreference(PREF_LAST_SUCCESSFUL_SYNC)
            alertsDao.deleteAll()
        }
    }

    // --- Match Reminders ---
    val reminderMatchIds: Flow<Set<String>> = afterSeed(reminderDao.observeReminderIds()).map { it.toSet() }

    suspend fun saveReminder(reminder: MatchReminderEntity) {
        seedInitialDataIfNeeded()
        reminderDao.upsert(reminder)
    }

    suspend fun deleteReminder(matchId: String) {
        seedInitialDataIfNeeded()
        reminderDao.delete(matchId)
    }

    suspend fun allReminders(): List<MatchReminderEntity> {
        seedInitialDataIfNeeded()
        return reminderDao.getAll()
    }

    /** Reads and removes a reminder in one transaction, so a cancelled one posts nothing. */
    suspend fun takeReminder(matchId: String): MatchReminderEntity? {
        seedInitialDataIfNeeded()
        return database.withTransaction {
            val reminder = reminderDao.get(matchId)
            if (reminder != null) reminderDao.delete(matchId)
            reminder
        }
    }

    /** Drops reminders for matches the snapshot no longer contains, returning them so alarms can be cancelled. */
    suspend fun pruneReminders(activeMatchIds: Set<String>): List<MatchReminderEntity> {
        seedInitialDataIfNeeded()
        return database.withTransaction {
            val stale = reminderDao.getAll().filter { it.matchId !in activeMatchIds }
            stale.forEach { reminderDao.delete(it.matchId) }
            stale
        }
    }

    // --- Seed Initial Data ---
    suspend fun seedInitialDataIfNeeded() = seedMutex.withLock {
        if (seeded) return@withLock
        database.withTransaction {
            // No seeded teams and no seeded players.
            //
            // The teams table holds only teams the user followed or the catalogue
            // returned, so nothing on a screen can be a team the app invented. A fresh
            // install has an empty follow list and says so, which is the correct state
            // on day one.
            // Seed Regional Groupings if empty
            if (regionDao.getCount() == 0) {
                val regionEntities = Region.entries.mapIndexed { index, region ->
                    RegionGroupEntity(
                        code = region.code,
                        name = region.displayName,
                        icon = region.flagEmoji,
                        description = region.subtitle,
                        sortOrder = index
                    )
                }
                regionDao.insertRegions(regionEntities)
            }

            // Seed initial preferences
            if (preferencesDao.getPreference(PREF_SELECTED_REGION) == null) {
                preferencesDao.setPreference(
                    UserPreferenceEntity(key = PREF_SELECTED_REGION, value = Region.ALL.code)
                )
            }
        }
        seeded = true
    }

    companion object {
        const val PREF_SELECTED_REGION = "pref_selected_region"
        const val PREF_PRIMARY_FAVORITE_TEAM = "pref_primary_favorite_team"
        const val PREF_LAST_SUCCESSFUL_SYNC = "pref_last_successful_sync"
        const val PREF_ONBOARDING_COMPLETE = "pref_onboarding_complete"
        const val PREF_THEME_MODE = "pref_theme_mode"
        const val PREF_MUTED_TEAMS = "pref_muted_teams"
        const val PREF_BOOKMARKS = "pref_bookmarked_articles"
        private const val MUTED_TEAM_SEPARATOR = ","

        @Volatile
        private var INSTANCE: EsportsLocalRepository? = null

        fun getInstance(context: Context): EsportsLocalRepository {
            return INSTANCE ?: synchronized(this) {
                INSTANCE?.let { return@synchronized it }
                val db = EsportsDatabase.getDatabase(context)
                val instance = EsportsLocalRepository(db)
                INSTANCE = instance
                instance
            }
        }
    }
}

// Extension Mappers
fun TeamEntity.toDomainTeam(): Team {
    return Team(
        id = id,
        name = name,
        tag = tag,
        region = region,
        primaryColor = Color(primaryColorArgb.toULong()),
        rank = rank,
        winLoss = winLoss,
        gameId = game,
        isCustom = isCustom,
        regionCode = regionCode,
        championships = championships,
        logoUrl = logoUrl
    )
}

fun Team.toEntity(isFollowed: Boolean = false, isPrimaryFavorite: Boolean = false): TeamEntity {
    return TeamEntity(
        tag = tag,
        id = id,
        name = name,
        region = region,
        regionCode = regionCode,
        game = gameId,
        primaryColorArgb = primaryColor.value.toLong(),
        rank = rank,
        winLoss = winLoss,
        championships = championships,
        isCustom = isCustom,
        isFollowed = isFollowed,
        isPrimaryFavorite = isPrimaryFavorite,
        logoUrl = logoUrl
    )
}

fun Player.toEntity(isFollowed: Boolean = false): PlayerEntity {
    return PlayerEntity(
        id = id,
        gamertag = gamertag,
        realName = realName,
        teamTag = teamTag,
        teamName = teamName,
        game = gameId,
        role = role,
        country = country,
        countryCode = countryCode,
        accentColorArgb = accentColor.value.toLong(),
        rating = rating,
        kdRatio = kdRatio,
        headshotPct = headshotPct,
        winRatePct = winRatePct,
        firstBloodPct = firstBloodPct,
        clutchRatePct = clutchRatePct,
        mapsPlayed = mapsPlayed,
        signaturePick = signaturePick,
        isFollowed = isFollowed
    )
}

/**
 * Bookmark ids are stored as one comma-separated preference value. Ids are generated
 * locally and never contain a comma, and the codec is written to survive a hand-edited
 * or truncated value rather than throw on it.
 */
internal fun encodeBookmarkIds(ids: Set<String>): String =
    ids.filter { it.isNotBlank() }.sorted().joinToString(",")

internal fun decodeBookmarkIds(stored: String?): Set<String> =
    stored?.split(",")?.filter { it.isNotBlank() }?.toSet().orEmpty()
