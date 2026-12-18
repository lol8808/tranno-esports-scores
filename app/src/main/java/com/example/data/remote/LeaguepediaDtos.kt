package com.example.data.remote

import com.squareup.moshi.Json

/**
 * Leaguepedia answers through MediaWiki's Cargo extension, which returns every value as
 * a string under the field name it was asked for. A row is therefore a map, not a class:
 * the field names travel in the query, and a missing field is a missing key rather than a
 * default we invented.
 */
data class CargoRowDto(
    @Json(name = "title") val title: Map<String, Any?>? = null
)

data class CargoResponseDto(
    @Json(name = "cargoquery") val rows: List<CargoRowDto>? = null,
    /**
     * Cargo reports a bad query or a rate limit inside a 200 response. A body with an
     * error is a failure, not an empty schedule.
     */
    @Json(name = "error") val error: CargoErrorDto? = null
)

data class CargoErrorDto(
    @Json(name = "code") val code: String? = null,
    @Json(name = "info") val info: String? = null
)

/** MediaWiki's imageinfo: the file title in, the CDN url out. */
data class ImageInfoResponseDto(
    @Json(name = "query") val query: ImageInfoQueryDto? = null
)

data class ImageInfoQueryDto(
    @Json(name = "pages") val pages: Map<String, ImageInfoPageDto>? = null
)

data class ImageInfoPageDto(
    @Json(name = "title") val title: String? = null,
    @Json(name = "imageinfo") val imageInfo: List<ImageInfoEntryDto>? = null
)

data class ImageInfoEntryDto(
    @Json(name = "url") val url: String? = null
)
