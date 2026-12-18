package com.example.data.remote

import com.example.data.source.RiotTitle
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Url

/**
 * The two Riot Open Access endpoints, both GraphQL over POST.
 *
 * The URL is passed per call because the two endpoints are different hosts under
 * api-op.grid.gg, and the api.grid.gg hosts without `-op` are the commercial ones.
 */
interface RiotGraphQlApi {
    @POST
    suspend fun centralData(
        @Url url: String,
        @Header("x-api-key") apiKey: String,
        @Header("Content-Type") contentType: String = "application/json",
        @Body body: GraphQlRequest
    ): Response<GraphQlResponse<CentralDataPayload>>

    @POST
    suspend fun seriesState(
        @Url url: String,
        @Header("x-api-key") apiKey: String,
        @Header("Content-Type") contentType: String = "application/json",
        @Body body: GraphQlRequest
    ): Response<GraphQlResponse<SeriesStatePayload>>
}

/**
 * The queries, kept as text so they match what was run against the live endpoint.
 *
 * `allSeries` asks for exactly the fields the confirmed response carried: id,
 * startTimeScheduled, the two teams' ids and names, and the tournament. Series State
 * asks for the state fields that exist, including `updatedAt`, which is the anchor a
 * Riot row is dated by.
 */
object RiotGraphQl {

    const val CENTRAL_DATA_URL = "https://api-op.grid.gg/central-data/graphql"
    const val SERIES_STATE_URL = "https://api-op.grid.gg/live-data-feed/series-state/graphql"

    private const val SERIES_FIELDS =
        "id startTimeScheduled type updatedAt title { id name nameShortened } " +
            "teams { baseInfo { id name } } tournament { id name }"

    /**
     * One request for both titles rather than two: Central Data allows 20 requests a
     * minute, and the filter takes a list. Grouping happens client-side.
     *
     * @param titleIds the game title ids to ask for; this key is scoped to the two below
     */
    fun seriesWindowQuery(
        fromIso: String,
        toIso: String,
        first: Int,
        titleIds: List<String> = RiotTitle.allIds
    ): String {
        val ids = titleIds.joinToString(", ") { "\"$it\"" }
        return """
        query SeriesWindow {
          allSeries(
            filter: {
              startTimeScheduled: { gte: "$fromIso", lte: "$toIso" }
              titleIds: { in: [$ids] }
            }
            first: $first
            orderBy: StartTimeScheduled
          ) {
            totalCount
            edges { node { $SERIES_FIELDS } }
          }
        }
        """.trimIndent()
    }

    fun seriesStateQuery(seriesId: String): String = """
        query SeriesState {
          seriesState(id: "$seriesId") {
            id title { nameShortened }
            format started finished forfeited valid invalidationReason
            startedAt updatedAt duration
            teams { name won score }
            games { id started finished clock { currentSeconds } }
          }
        }
    """.trimIndent()
}
