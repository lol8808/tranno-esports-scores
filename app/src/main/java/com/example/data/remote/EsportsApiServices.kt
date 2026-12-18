package com.example.data.remote

import com.example.BuildConfig
import com.example.data.source.LiquipediaSource
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

interface OpenDotaApiService {
    @GET("live")
    suspend fun getLiveGames(): List<OpenDotaLiveGameDto>

    @GET("proMatches")
    suspend fun getProMatches(): List<OpenDotaProMatchDto>

    @GET("teams")
    suspend fun getTeams(): List<OpenDotaTeamDto>

    /**
     * One team, by id.
     *
     * /teams is the top thousand by rating; the feed is not. Every team below that cut
     * answered "no logo" from the catalogue simply because it was never in it. This is
     * the endpoint that knows the other teams, and it answers for any id.
     */
    @GET("teams/{teamId}")
    suspend fun getTeam(@Path("teamId") teamId: Long): OpenDotaTeamDto
}

/**
 * Leaguepedia, through MediaWiki's Cargo extension.
 *
 * The wiki publishes its match schedule as a table, so the query is the interface: the
 * field list travels with the request and every value comes back as a string. Two calls
 * are enough for a feed - the schedule, and the file urls for the teams' logos.
 */
interface LeaguepediaApiService {

    @GET("api.php")
    suspend fun cargoQuery(
        @Query("action") action: String,
        @Query("format") format: String,
        @Query("tables") tables: String,
        @Query("fields") fields: String,
        @Query("where") where: String,
        @Query("order_by") orderBy: String,
        @Query("limit") limit: Int
    ): CargoResponseDto

    @GET("api.php")
    suspend fun imageInfo(
        @Query("action") action: String,
        @Query("format") format: String,
        @Query("prop") prop: String,
        @Query("iiprop") infoProp: String,
        @Query("titles") titles: String
    ): ImageInfoResponseDto
}

/**
 * StatRadar's public scores endpoint. One document, no key, live and upcoming and
 * finished in the same response.
 */
interface StatRadarApiService {
    @GET("api/public/scores")
    suspend fun scores(): StatRadarScoresDto
}

interface VlrApiService {
    @GET("match")
    suspend fun getLiveMatches(
        @Query("q") query: String = "live_score"
    ): VlrResponseDto<VlrLiveMatchDto>

    @GET("match")
    suspend fun getUpcomingMatches(
        @Query("q") query: String = "upcoming"
    ): VlrResponseDto<VlrUpcomingMatchDto>

    @GET("match")
    suspend fun getResultMatches(
        @Query("q") query: String = "results"
    ): VlrResponseDto<VlrResultMatchDto>

    @GET("news")
    suspend fun getNews(): VlrResponseDto<VlrNewsDto>
}

interface SteamNewsApiService {
    @GET("ISteamNews/GetNewsForApp/v0002/")
    suspend fun getNewsForApp(
        @Query("appid") appId: Int,
        @Query("count") count: Int = 6,
        @Query("maxlength") maxLength: Int = 1200,
        @Query("format") format: String = "json"
    ): SteamNewsResponseDto
}

/**
 * Retrofit/OkHttp factory for keyless public esports endpoints.
 * No API keys or secrets are embedded; debug logging is gated on BuildConfig.DEBUG.
 */
object EsportsNetworkClient {

    const val OPENDOTA_BASE_URL = "https://api.opendota.com/api/"
    const val VLR_BASE_URL = "https://vlrggapi.vercel.app/"
    const val STEAM_NEWS_BASE_URL = "https://api.steampowered.com/"
    const val LIQUIPEDIA_BASE_URL = "https://liquipedia.net/"
    const val LEAGUEPEDIA_BASE_URL = "https://lol.fandom.com/"
    const val STATRADAR_BASE_URL = "https://statradar.gg/"

    private const val USER_AGENT = "NexusEsportsAndroid/1.0"

    private val moshi: Moshi by lazy {
        Moshi.Builder()
            .add(KotlinJsonAdapterFactory())
            .build()
    }

    private val okHttpClient: OkHttpClient by lazy {
        val builder = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .writeTimeout(10, TimeUnit.SECONDS)
            .callTimeout(20, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val request = chain.request().newBuilder()
                    .header("User-Agent", USER_AGENT)
                    .header("Accept", "application/json")
                    .build()
                chain.proceed(request)
            }

        if (BuildConfig.DEBUG) {
            val logging = HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BASIC
            }
            builder.addInterceptor(logging)
        }
        builder.build()
    }

    /**
     * Liquipedia blocks anonymous clients, so this one client names the app. It is a
     * separate client rather than a per-call header so the name cannot be forgotten on
     * one of its calls.
     */
    private val liquipediaClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .callTimeout(30, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val request = chain.request().newBuilder()
                    .header("User-Agent", LiquipediaSource.userAgent())
                    .header("Accept-Encoding", "gzip")
                    .header("Accept", "application/json")
                    .build()
                chain.proceed(request)
            }
            .build()
    }

    private fun createRetrofit(baseUrl: String, client: OkHttpClient = okHttpClient): Retrofit {
        return Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(client)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
    }

    val openDotaApi: OpenDotaApiService by lazy {
        createRetrofit(OPENDOTA_BASE_URL).create(OpenDotaApiService::class.java)
    }

    val vlrApi: VlrApiService by lazy {
        createRetrofit(VLR_BASE_URL).create(VlrApiService::class.java)
    }

    /**
     * Riot Open Access. The key is sent per call as a header and never stored in the
     * client, so a logged request in a debug build cannot carry it.
     */
    val riotGraphQl: RiotGraphQlApi by lazy {
        createRetrofit("https://api-op.grid.gg/").create(RiotGraphQlApi::class.java)
    }

    val liquipediaApi: LiquipediaApiService by lazy {
        createRetrofit(LIQUIPEDIA_BASE_URL, liquipediaClient)
            .create(LiquipediaApiService::class.java)
    }

    /**
     * Leaguepedia. A wiki's API rules ask the client to name itself, so this is its own
     * client with its own agent rather than the shared one.
     */
    private val leaguepediaClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .callTimeout(30, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val request = chain.request().newBuilder()
                    .header("User-Agent", com.example.data.source.LeaguepediaSource.USER_AGENT)
                    .header("Accept", "application/json")
                    .build()
                chain.proceed(request)
            }
            .build()
    }

    val leaguepediaApi: LeaguepediaApiService by lazy {
        createRetrofit(LEAGUEPEDIA_BASE_URL, leaguepediaClient)
            .create(LeaguepediaApiService::class.java)
    }

    val statRadarApi: StatRadarApiService by lazy {
        createRetrofit(STATRADAR_BASE_URL).create(StatRadarApiService::class.java)
    }

    val steamNewsApi: SteamNewsApiService by lazy {
        createRetrofit(STEAM_NEWS_BASE_URL).create(SteamNewsApiService::class.java)
    }
}
