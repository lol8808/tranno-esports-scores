package com.example.data.remote

import com.squareup.moshi.Json

// --- OpenDota Public API DTOs (https://api.opendota.com/api/) ---

data class OpenDotaLiveGameDto(
    @Json(name = "match_id") val matchId: String? = null,
    @Json(name = "activate_time") val activateTime: Long? = null,
    @Json(name = "last_update_time") val lastUpdateTime: Long? = null,
    @Json(name = "league_id") val leagueId: Int? = null,
    @Json(name = "game_time") val gameTime: Int? = null,
    @Json(name = "spectators") val spectators: Int? = null,
    @Json(name = "team_name_radiant") val teamNameRadiant: String? = null,
    @Json(name = "team_name_dire") val teamNameDire: String? = null,
    @Json(name = "team_id_radiant") val teamIdRadiant: Long? = null,
    @Json(name = "team_id_dire") val teamIdDire: Long? = null,
    @Json(name = "radiant_score") val radiantScore: Int? = null,
    @Json(name = "dire_score") val direScore: Int? = null,
    @Json(name = "radiant_lead") val radiantLead: Int? = null,
    @Json(name = "average_mmr") val averageMmr: Int? = null
)

data class OpenDotaProMatchDto(
    @Json(name = "match_id") val matchId: Long = 0L,
    @Json(name = "duration") val duration: Int? = null,
    @Json(name = "start_time") val startTime: Long? = null,
    @Json(name = "radiant_team_id") val radiantTeamId: Long? = null,
    @Json(name = "radiant_name") val radiantName: String? = null,
    @Json(name = "dire_team_id") val direTeamId: Long? = null,
    @Json(name = "dire_name") val direName: String? = null,
    @Json(name = "leagueid") val leagueId: Int? = null,
    @Json(name = "league_name") val leagueName: String? = null,
    @Json(name = "series_type") val seriesType: Int? = null,
    @Json(name = "radiant_score") val radiantScore: Int? = null,
    @Json(name = "dire_score") val direScore: Int? = null,
    @Json(name = "radiant_win") val radiantWin: Boolean? = null
)

data class OpenDotaTeamDto(
    @Json(name = "team_id") val teamId: Long = 0L,
    @Json(name = "rating") val rating: Double? = null,
    @Json(name = "wins") val wins: Int? = null,
    @Json(name = "losses") val losses: Int? = null,
    @Json(name = "last_match_time") val lastMatchTime: Long? = null,
    @Json(name = "name") val name: String? = null,
    @Json(name = "tag") val tag: String? = null,
    /** Valve's Steam CDN image for the team. The one logo a source actually gives us. */
    @Json(name = "logo_url") val logoUrl: String? = null
)

// --- VLR.gg Public Unofficial API DTOs (https://vlrggapi.vercel.app/) ---

data class VlrResponseDto<T>(
    @Json(name = "data") val data: VlrDataDto<T>? = null
)

data class VlrDataDto<T>(
    @Json(name = "status") val status: Int? = null,
    @Json(name = "segments") val segments: List<T>? = null
)

data class VlrLiveMatchDto(
    @Json(name = "team1") val team1: String? = null,
    @Json(name = "team2") val team2: String? = null,
    @Json(name = "flag1") val flag1: String? = null,
    @Json(name = "flag2") val flag2: String? = null,
    @Json(name = "score1") val score1: String? = null,
    @Json(name = "score2") val score2: String? = null,
    @Json(name = "team1_round_ct") val team1RoundCt: String? = null,
    @Json(name = "team1_round_t") val team1RoundT: String? = null,
    @Json(name = "team2_round_ct") val team2RoundCt: String? = null,
    @Json(name = "team2_round_t") val team2RoundT: String? = null,
    @Json(name = "map_number") val mapNumber: String? = null,
    @Json(name = "current_map") val currentMap: String? = null,
    @Json(name = "time_until_match") val timeUntilMatch: String? = null,
    @Json(name = "match_event") val matchEvent: String? = null,
    @Json(name = "match_series") val matchSeries: String? = null,
    @Json(name = "unix_timestamp") val unixTimestamp: String? = null,
    @Json(name = "match_page") val matchPage: String? = null
)

data class VlrUpcomingMatchDto(
    @Json(name = "team1") val team1: String? = null,
    @Json(name = "team2") val team2: String? = null,
    @Json(name = "flag1") val flag1: String? = null,
    @Json(name = "flag2") val flag2: String? = null,
    @Json(name = "time_until_match") val timeUntilMatch: String? = null,
    @Json(name = "match_series") val matchSeries: String? = null,
    @Json(name = "match_event") val matchEvent: String? = null,
    @Json(name = "unix_timestamp") val unixTimestamp: String? = null,
    @Json(name = "match_page") val matchPage: String? = null
)

data class VlrResultMatchDto(
    @Json(name = "team1") val team1: String? = null,
    @Json(name = "team2") val team2: String? = null,
    @Json(name = "score1") val score1: String? = null,
    @Json(name = "score2") val score2: String? = null,
    @Json(name = "flag1") val flag1: String? = null,
    @Json(name = "flag2") val flag2: String? = null,
    @Json(name = "time_completed") val timeCompleted: String? = null,
    @Json(name = "round_info") val roundInfo: String? = null,
    @Json(name = "tournament_name") val tournamentName: String? = null,
    @Json(name = "match_page") val matchPage: String? = null
)

data class VlrNewsDto(
    @Json(name = "title") val title: String? = null,
    @Json(name = "description") val description: String? = null,
    @Json(name = "date") val date: String? = null,
    @Json(name = "author") val author: String? = null,
    @Json(name = "url_path") val urlPath: String? = null
)

// --- Steam Web API News DTOs (https://api.steampowered.com/) ---

data class SteamNewsResponseDto(
    @Json(name = "appnews") val appNews: SteamAppNewsDto? = null
)

data class SteamAppNewsDto(
    @Json(name = "appid") val appId: Int = 0,
    @Json(name = "newsitems") val newsItems: List<SteamNewsItemDto>? = null
)

data class SteamNewsItemDto(
    @Json(name = "gid") val gid: String? = null,
    @Json(name = "title") val title: String? = null,
    @Json(name = "url") val url: String? = null,
    @Json(name = "author") val author: String? = null,
    @Json(name = "contents") val contents: String? = null,
    @Json(name = "feedlabel") val feedLabel: String? = null,
    @Json(name = "date") val date: Long? = null,
    @Json(name = "tags") val tags: List<String>? = null
)
