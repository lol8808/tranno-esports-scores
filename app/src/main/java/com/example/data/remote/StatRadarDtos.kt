package com.example.data.remote

import com.squareup.moshi.Json

/**
 * StatRadar's public scores endpoint: one document holding live, upcoming and finished
 * series across several games.
 *
 * The series id is the stable key: it is already a game/date/slug triple, so two fetches
 * of the same series produce the same id and the board does not shuffle between polls.
 */
data class StatRadarScoresDto(
    @Json(name = "live") val live: List<StatRadarSeriesDto>? = null,
    @Json(name = "upcoming") val upcoming: List<StatRadarSeriesDto>? = null,
    @Json(name = "finished") val finished: List<StatRadarSeriesDto>? = null
)

data class StatRadarSeriesDto(
    @Json(name = "id") val id: String? = null,
    /** "cs2", "valorant", "dota2", "lol" - the feed carries more games than this app shows. */
    @Json(name = "game") val game: String? = null,
    @Json(name = "teams") val teams: List<String>? = null,
    @Json(name = "start_utc") val startUtc: String? = null,
    @Json(name = "status") val status: String? = null,
    @Json(name = "best_of") val bestOf: Int? = null,
    @Json(name = "tournament") val tournament: String? = null,
    /** The series score, or null before the first map. */
    @Json(name = "series") val series: List<Int>? = null,
    @Json(name = "map") val map: String? = null,
    /** True for the tier this app shows. Everything else is a cup. */
    @Json(name = "major") val major: Boolean? = null
)
