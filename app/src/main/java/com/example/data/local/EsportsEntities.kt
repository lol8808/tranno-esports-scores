package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Room Entity for storing esports teams, including custom teams created by users
 * and their following/favourite status.
 */
@Entity(tableName = "teams")
data class TeamEntity(
    @PrimaryKey val tag: String,
    val id: String,
    val name: String,
    val region: String,
    val regionCode: String,
    val game: String,
    val primaryColorArgb: Long,
    val rank: Int,
    val winLoss: String,
    val championships: Int,
    val isCustom: Boolean = false,
    val isFollowed: Boolean = false,
    val isPrimaryFavorite: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    /** The source's image for the team, empty when it has none. Survives a restart. */
    val logoUrl: String = ""
)

/**
 * Room Entity for storing esports players, their roles, team affiliations,
 * performance stats, and whether they are followed by the user.
 */
@Entity(tableName = "players")
data class PlayerEntity(
    @PrimaryKey val id: String,
    val gamertag: String,
    val realName: String,
    val teamTag: String,
    val teamName: String,
    val game: String,
    val role: String,
    val country: String,
    val countryCode: String,
    val accentColorArgb: Long,
    val rating: Double,
    val kdRatio: Double,
    val headshotPct: Int,
    val winRatePct: Int,
    val firstBloodPct: Int,
    val clutchRatePct: Int,
    val mapsPlayed: Int,
    val signaturePick: String,
    val isFollowed: Boolean = false,
    val followedAt: Long = 0L
)

/**
 * Room Entity for regional groupings (SEA, AMER, EMEA, PAC, CN, ALL).
 */
@Entity(tableName = "regional_groupings")
data class RegionGroupEntity(
    @PrimaryKey val code: String,
    val name: String,
    val icon: String,
    val description: String,
    val sortOrder: Int
)

/**
 * Key-value preference store for persistent user selections
 * such as selected regional filter and primary favourite team.
 */
@Entity(tableName = "user_preferences")
data class UserPreferenceEntity(
    @PrimaryKey val key: String,
    val value: String,
    val updatedAt: Long = System.currentTimeMillis()
)


@Entity(tableName = "match_reminders")
data class MatchReminderEntity(
    @PrimaryKey val matchId: String,
    val fireAtMillis: Long,
    val startAtMillis: Long,
    val title: String,
    val message: String,
    val subText: String
)

@Entity(tableName = "match_alert_preferences")
data class MatchAlertPreferenceEntity(
    @PrimaryKey val matchId: String,
    val notifyMatchPoints: Boolean,
    val notifyClutches: Boolean,
    val notifyMapDeciders: Boolean
)
