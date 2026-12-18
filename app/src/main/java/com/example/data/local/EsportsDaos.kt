package com.example.data.local

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface TeamDao {
    @Query("SELECT * FROM teams ORDER BY rank ASC, name ASC")
    fun getAllTeams(): Flow<List<TeamEntity>>

    @Query("SELECT * FROM teams WHERE isFollowed = 1")
    fun getFollowedTeams(): Flow<List<TeamEntity>>

    @Query("SELECT tag FROM teams WHERE isFollowed = 1")
    fun getFollowedTeamTags(): Flow<List<String>>

    @Query("SELECT * FROM teams WHERE isPrimaryFavorite = 1 LIMIT 1")
    fun getPrimaryFavoriteTeam(): Flow<TeamEntity?>

    @Query("SELECT tag FROM teams WHERE isPrimaryFavorite = 1 LIMIT 1")
    suspend fun getPrimaryFavoriteTeamTag(): String?

    @Query("SELECT * FROM teams WHERE regionCode = :regionCode")
    fun getTeamsByRegion(regionCode: String): Flow<List<TeamEntity>>

    @Query("SELECT * FROM teams WHERE isCustom = 1")
    fun getCustomTeams(): Flow<List<TeamEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTeams(teams: List<TeamEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTeam(team: TeamEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTeamIfMissing(team: TeamEntity)

    @Query("UPDATE teams SET isFollowed = :isFollowed WHERE tag = :tag")
    suspend fun updateFollowStatus(tag: String, isFollowed: Boolean): Int

    @Query("UPDATE teams SET isPrimaryFavorite = (CASE WHEN tag = :tag THEN 1 ELSE 0 END)")
    suspend fun setPrimaryFavorite(tag: String)

    @Query("DELETE FROM teams WHERE tag = :tag AND isCustom = 1")
    suspend fun deleteCustomTeam(tag: String)

    @Query("SELECT COUNT(*) FROM teams")
    suspend fun getCount(): Int
}

@Dao
interface PlayerDao {
    @Query("SELECT * FROM players ORDER BY gamertag ASC")
    fun getAllPlayers(): Flow<List<PlayerEntity>>

    @Query("SELECT * FROM players WHERE isFollowed = 1")
    fun getFollowedPlayers(): Flow<List<PlayerEntity>>

    @Query("SELECT id FROM players WHERE isFollowed = 1")
    fun getFollowedPlayerIds(): Flow<List<String>>

    @Query("SELECT * FROM players WHERE teamTag = :teamTag")
    fun getPlayersByTeam(teamTag: String): Flow<List<PlayerEntity>>

    @Query("SELECT * FROM players WHERE game = :game")
    fun getPlayersByGame(game: String): Flow<List<PlayerEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlayers(players: List<PlayerEntity>)

    @Query("UPDATE players SET isFollowed = :isFollowed, followedAt = :timestamp WHERE id = :id")
    suspend fun updateFollowStatus(id: String, isFollowed: Boolean, timestamp: Long = System.currentTimeMillis()): Int

    @Query("SELECT COUNT(*) FROM players")
    suspend fun getCount(): Int
}

@Dao
interface RegionDao {
    @Query("SELECT * FROM regional_groupings ORDER BY sortOrder ASC")
    fun getAllRegions(): Flow<List<RegionGroupEntity>>

    @Query("SELECT * FROM regional_groupings WHERE code = :code LIMIT 1")
    suspend fun getRegionByCode(code: String): RegionGroupEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRegions(regions: List<RegionGroupEntity>)

    @Query("SELECT COUNT(*) FROM regional_groupings")
    suspend fun getCount(): Int
}

@Dao
interface UserPreferencesDao {
    @Query("SELECT value FROM user_preferences WHERE key = :key LIMIT 1")
    fun getPreferenceFlow(key: String): Flow<String?>

    @Query("SELECT value FROM user_preferences WHERE key = :key LIMIT 1")
    suspend fun getPreference(key: String): String?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun setPreference(pref: UserPreferenceEntity)

    @Query("DELETE FROM user_preferences WHERE key = :key")
    suspend fun deletePreference(key: String)
}


@Dao
interface MatchReminderDao {
    @Query("SELECT matchId FROM match_reminders")
    fun observeReminderIds(): Flow<List<String>>

    @Query("SELECT * FROM match_reminders")
    suspend fun getAll(): List<MatchReminderEntity>

    @Query("SELECT * FROM match_reminders WHERE matchId = :matchId LIMIT 1")
    suspend fun get(matchId: String): MatchReminderEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(reminder: MatchReminderEntity)

    @Query("DELETE FROM match_reminders WHERE matchId = :matchId")
    suspend fun delete(matchId: String)
}

@Dao
interface MatchAlertPreferencesDao {
    @Query("SELECT * FROM match_alert_preferences")
    fun observePreferences(): Flow<List<MatchAlertPreferenceEntity>>

    @Query("SELECT * FROM match_alert_preferences")
    suspend fun getAllPreferences(): List<MatchAlertPreferenceEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(preferences: MatchAlertPreferenceEntity)

    @Query("DELETE FROM match_alert_preferences")
    suspend fun deleteAll()
}
