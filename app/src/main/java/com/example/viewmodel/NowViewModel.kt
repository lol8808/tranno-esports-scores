package com.example.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.analysis.buildNowDay
import com.example.analysis.zoneAbbreviation
import com.example.analysis.zoneCity
import com.example.data.live.FeedState
import com.example.data.live.LiveFeedRepository
import com.example.data.merge.MatchMerger
import com.example.data.source.OpenDotaSource
import com.example.data.source.RiotOpenAccessSource
import com.example.data.source.SourceRegistry
import com.example.ui.components.Freshness
import com.example.ui.components.NexusCadence
import com.example.ui.i18n.NexusText
import com.example.ui.components.NowDay
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Owns the live path for the Now screen.
 *
 * The screen never talks to a source: it renders [NowState] and calls [refresh] when the
 * user pulls. The poller starts when the screen is visible and stops when it is not, so
 * nothing polls behind a screen nobody is looking at.
 */
class NowViewModel : ViewModel() {

    private val registry = SourceRegistry(
        sources = listOf(
            OpenDotaSource(),
            RiotOpenAccessSource(),
            // CS2 and VALORANT, the one feed here that states liveness itself. It
            // replaces the Liquipedia CS2 ticker, which was the same underlying wiki data
            // without live status.
            com.example.data.source.StatRadarSource(),
            // League of Legends on a route that needs no key. It polls the wiki every
            // ten minutes and stays silent when the wiki does not answer.
            com.example.data.source.LeaguepediaSource()
        ),
        clock = System::currentTimeMillis
    )

    private val feed = LiveFeedRepository(
        registry = registry,
        merger = MatchMerger(),
        scope = viewModelScope,
        clock = System::currentTimeMillis,
        // The poll cadence is the slowest minimum among the sources, not a number this
        // screen picked: polling faster than a source allows makes that source be rested
        // on every other tick, which reads as a failure and flips the whole screen to
        // reconnecting while the data is perfectly fine.
        baseIntervalMillis = registry.pollFloorMillis()
    )

    /**
     * The licensed news feeds. Read once per app open at most - the sources cache, and
     * this only asks again on an explicit refresh.
     */
    private val newsRepository = com.example.data.news.NewsRepository()
    private var newsArticles: List<com.example.ui.components.NexusArticle> = emptyList()
    private var newsAttempted = false
    private var newsFailures: List<String> = emptyList()

    private val _state = MutableStateFlow(NowState())
    val state: StateFlow<NowState> = _state.asStateFlow()

    /** The screen's clock. Ticks only while the screen is visible. */
    private var ticker: Job? = null

    init {
        viewModelScope.launch {
            feed.state.collect { feedState ->
                _state.update { it.copy(feed = feedState, nowMillis = System.currentTimeMillis()) }
            }
        }
    }

    /**
     * Called when the screen becomes visible.
     *
     * The clock ticks here, once a second, because freshness is derived from an anchor
     * against the current time. A clock that only moved when the feed emitted would
     * freeze every block at LIVE while its age ran past the live window, and a live
     * clock would never stop counting after its source went quiet.
     */
    fun start() {
        feed.start()
        if (!newsAttempted) {
            newsAttempted = true
            viewModelScope.launch {
                val result = newsRepository.latest(System.currentTimeMillis())
                newsArticles = result.articles
                newsFailures = result.failedSources
                _state.update {
                    it.copy(
                        newsRevision = it.newsRevision + 1,
                        articles = result.articles,
                        newsFailures = result.failedSources
                    )
                }
            }
        }
        if (ticker == null) {
            ticker = viewModelScope.launch {
                while (true) {
                    _state.update { it.copy(nowMillis = System.currentTimeMillis()) }
                    delay(1_000L)
                }
            }
        }
    }

    /** Called when the screen goes away: nothing polls or ticks in the background. */
    fun stop() {
        feed.stop()
        ticker?.cancel()
        ticker = null
    }

    fun refresh() {
        viewModelScope.launch { feed.refreshNow() }
    }

    /**
     * The screen's value. The date and the timezone note are computed from the device
     * zone at the moment of reading, never stored, because a stored abbreviation is
     * wrong for months of the year.
     */
    fun nowDay(followedTeamTags: Set<String>, nowMillis: Long = System.currentTimeMillis()): NowDay {
        val feedState = _state.value.feed
        // The date is the user's language, but its digits stay Western like every other
        // number in the app, so Arabic-Indic digits are converted back here.
        val dateLabel = NexusText.westernDigits(
            SimpleDateFormat("EEE d MMM", Locale.getDefault()).format(Date(nowMillis))
        )
        return buildNowDay(
            articles = newsArticles,
            state = feedState,
            nowMillis = nowMillis,
            dateLabel = dateLabel,
            // The screen composes the sentence: resources own the words, this owns the
            // facts, and the abbreviation is isolated at the edge so it cannot reorder.
            timezoneCity = zoneCity(),
            timezoneAbbreviation = zoneAbbreviation(),
            followedTeamTags = followedTeamTags,
            isColdStart = !feedState.hasData && feedState.lastAttemptAtMillis == null
        )
    }
}

/** The screen's state: the feed plus the moment it was read. */
data class NowState(
    val feed: FeedState = FeedState(),
    val nowMillis: Long = System.currentTimeMillis(),
    /** Bumped when the news feeds answer, so the day recomposes with the articles. */
    val newsRevision: Int = 0,
    /** Latest news, and the feeds that did not answer. */
    val articles: List<com.example.ui.components.NexusArticle> = emptyList(),
    val newsFailures: List<String> = emptyList()
) {
    val freshness: Freshness get() = feed.freshness(nowMillis)
}
