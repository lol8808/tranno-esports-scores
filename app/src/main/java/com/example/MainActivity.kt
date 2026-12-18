package com.example

import android.content.Context
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.source.RiotConfig
import com.example.analysis.followedTeamStatuses
import com.example.analysis.gameAvailability
import com.example.ui.components.NexusBottomBar
import com.example.ui.components.NexusTab
import com.example.ui.components.NexusCoverageTable
import com.example.ui.components.NexusCreditsScreen
import com.example.ui.components.NexusPageHeader
import com.example.ui.screens.NexusBrowseScreen
import com.example.ui.screens.NexusFollowScreen
import com.example.ui.screens.NexusHelpScreen
import com.example.ui.screens.NexusNewsScreen
import com.example.ui.screens.NexusNowScreen
import com.example.ui.screens.NexusSettingsScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.viewmodel.FollowViewModel
import com.example.viewmodel.NowViewModel

/**
 * One route value, not twelve booleans.
 *
 * The previous build's navigation was a set of flags in one state class, which is why
 * two controls did nothing and one route could win the render over another. There are
 * six places to be now, and a single value says which. The bottom bar reaches the four
 * top-level ones from anywhere; Coverage and Credits hang off the screens that own them.
 */
private enum class Route { NOW, BROWSE, FOLLOW, NEWS, COVERAGE, CREDITS, SETTINGS, HELP }

class MainActivity : ComponentActivity() {

    /**
     * Arabic is the language the app ships in, so the activity starts in it whatever the
     * device is set to. It is applied here rather than by hand-mirroring anything: with
     * the locale set, Android reports a right-to-left layout direction and Compose lays
     * every Row, start/end padding and alignment out from the right on its own.
     *
     * English strings stay in `values/`, so an English device still gets a complete,
     * readable app - it simply is not the one we ship to him.
     */
    override fun attachBaseContext(newBase: Context) {
        val arabic = java.util.Locale("ar")
        val configuration = Configuration(newBase.resources.configuration)
        configuration.setLocale(arabic)
        configuration.setLayoutDirection(arabic)
        java.util.Locale.setDefault(arabic)
        super.attachBaseContext(newBase.createConfigurationContext(configuration))
    }

    companion object {
        /**
         * The extra the notification and the widget use to open a match. Declared here
         * because the notification helper refers to it; the match page that consumes it
         * is a later slice, so today it is read and held rather than ignored silently.
         */
        const val EXTRA_MATCH_ID = "EXTRA_MATCH_ID"

        /** Debug only: pins the single-live state so the hero can be rendered and judged. */
        const val EXTRA_FORCE_HERO = "EXTRA_FORCE_HERO"
    }

    /** Set when the app was opened from a notification about a specific match. */
    private var pendingMatchId: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        pendingMatchId = intent?.getStringExtra(EXTRA_MATCH_ID)
        DebugFlags.forceSingleLiveHero = intent?.getBooleanExtra(EXTRA_FORCE_HERO, false) == true
        setContent {
            MyApplicationTheme {
                val viewModel: NowViewModel = viewModel(factory = nowViewModelFactory())
                val followViewModel: FollowViewModel = viewModel()
                val followState by followViewModel.state.collectAsStateWithLifecycle()
                val followedTags by followViewModel.followedTags.collectAsStateWithLifecycle()
                val state by viewModel.state.collectAsStateWithLifecycle()
                var routeName by rememberSaveable { mutableStateOf(Route.NOW.name) }
                val route = Route.valueOf(routeName)
                // Bumped whenever the key changes, so the screen that reads it recomposes
                // instead of waiting for the next app launch.
                var keyVersion by rememberSaveable { mutableIntStateOf(0) }
                val hasRiotKey = remember(keyVersion) { RiotConfig.hasKey() }
                val uriHandler = LocalUriHandler.current

                // Three destinations, and the current one is derived from the route rather
                // than stored: a screen that is not a tab (Settings, Coverage, Credits)
                // keeps its parent tab lit instead of inventing a fourth state.
                val currentTab = when (route) {
                    Route.BROWSE -> NexusTab.GAMES
                    Route.FOLLOW -> NexusTab.FOLLOWING
                    Route.NEWS -> NexusTab.NEWS
                    else -> NexusTab.NOW
                }

                // What each followed team's next match is, from the feed the Now screen
                // already holds: no second fetch, and no invention when the feed is empty.
                val followedStatuses = remember(followState.followed, state.feed.matches, state.feed.lastSuccessAtMillis) {
                    followedTeamStatuses(
                        followed = followState.followed,
                        matches = state.feed.matches.map { it.match },
                        lastCheckedMillis = state.feed.lastSuccessAtMillis
                    )
                }

                // The poller and the one-second clock run only while Now is on screen and
                // the activity is started. Browsing games must not keep polling matches.
                LifecycleStartEffect(route) {
                    if (route == Route.NOW) viewModel.start() else viewModel.stop()
                    onStopOrDispose { viewModel.stop() }
                }

                Column(Modifier.fillMaxSize()) {
                androidx.compose.foundation.layout.Box(Modifier.weight(1f)) {
                when (route) {
                    Route.NOW -> NexusNowScreen(
                        // nowMillis comes from the view model's ticking clock, so every
                        // block's freshness is recomputed against the current second.
                        day = viewModel.nowDay(
                            followedTeamTags = followedTags,
                            nowMillis = state.nowMillis
                        ),
                        modifier = Modifier.fillMaxSize(),
                        onRefresh = { viewModel.refresh() },
                        onOpenBrowse = { routeName = Route.BROWSE.name },
                        onOpenCredits = { routeName = Route.CREDITS.name },
                        // No key is a state with a way out, not a dead end: the line on
                        // Now opens the field where the key is pasted.
                        needsAccessKey = !hasRiotKey,
                        onOpenSettings = { routeName = Route.SETTINGS.name },
                        // First run: nothing followed and nothing to show. One sentence and
                        // one action; after the first follow it never appears again.
                        showFirstRun = followedTags.isEmpty() && !state.feed.hasData && !state.feed.isRefreshing,
                        onOpenFollow = { routeName = Route.FOLLOW.name },
                        onOpenHelp = { routeName = Route.HELP.name },
                        // An article opens at the outlet, in the browser: we link out and
                        // never rehost, so there is nothing to render inside the app.
                        onOpenArticle = { url -> uriHandler.openUri(url) },
                        onOpenNews = { routeName = Route.NEWS.name }
                    )

                    Route.BROWSE -> NexusBrowseScreen(
                        modifier = Modifier.fillMaxSize(),
                        onOpenGame = null,
                        onOpenCoverage = { routeName = Route.COVERAGE.name },
                        onOpenSettings = { routeName = Route.SETTINGS.name },
                        onOpenHelp = { routeName = Route.HELP.name }
                    )

                    Route.COVERAGE -> Column(Modifier.fillMaxSize()) {
                        NexusPageHeader(
                            title = stringResource(R.string.coverage_title),
                            onBack = { routeName = Route.BROWSE.name }
                        )
                        NexusCoverageTable(
                            Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                        )
                    }

                    Route.SETTINGS -> NexusSettingsScreen(
                        modifier = Modifier.fillMaxSize(),
                        onBack = { routeName = Route.NOW.name },
                        onOpenHelp = { routeName = Route.HELP.name },
                        onKeyChanged = {
                            keyVersion++
                            // A key that just arrived should be used now, not on the next
                            // poll: the limiter is cleared so the tap is not refused.
                            viewModel.refresh()
                        }
                    )

                    Route.FOLLOW -> NexusFollowScreen(
                        state = followState,
                        statuses = followedStatuses,
                        modifier = Modifier.fillMaxSize(),
                        onSelectGame = { followViewModel.selectGame(it) },
                        onQueryChange = { followViewModel.setQuery(it) },
                        onToggleFollow = { followViewModel.toggleFollow(it) },
                        onConfirmWarning = { followViewModel.confirmPendingFollow() },
                        onDismissWarning = { followViewModel.dismissWarning() },
                        availability = remember(hasRiotKey) { gameAvailability(hasRiotKey) },
                        onOpenSettings = { routeName = Route.SETTINGS.name },
                        onOpenHelp = { routeName = Route.HELP.name }
                    )

                    Route.NEWS -> NexusNewsScreen(
                        modifier = Modifier.fillMaxSize(),
                        articles = state.articles,
                        onOpenArticle = { url -> uriHandler.openUri(url) },
                        failedSources = state.newsFailures
                    )

                    Route.HELP -> NexusHelpScreen(
                        availability = remember(hasRiotKey) { gameAvailability(hasRiotKey) },
                        modifier = Modifier.fillMaxSize(),
                        onBack = { routeName = Route.NOW.name },
                        onOpenCoverage = { routeName = Route.COVERAGE.name }
                    )

                    Route.CREDITS -> Column(Modifier.fillMaxSize()) {
                        NexusPageHeader(
                            title = stringResource(R.string.credits_title),
                            onBack = { routeName = Route.NOW.name }
                        )
                        NexusCreditsScreen(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState()),
                            onOpenSource = { source -> uriHandler.openUri(source.url) }
                        )
                    }
                }
                }
                    NexusBottomBar(
                        selected = currentTab,
                        onSelect = { tab ->
                            routeName = when (tab) {
                                NexusTab.NOW -> Route.NOW.name
                                NexusTab.GAMES -> Route.BROWSE.name
                                NexusTab.NEWS -> Route.NEWS.name
                                NexusTab.FOLLOWING -> Route.FOLLOW.name
                            }
                            // Following re-reads the catalogue when it opens: the feed may
                            // have shown teams since the last visit.
                            if (tab == NexusTab.FOLLOWING) followViewModel.refresh()
                        },
                        liveCount = state.feed.liveMatches.size
                    )
                }
            }
        }
    }

    private fun nowViewModelFactory(): ViewModelProvider.Factory =
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T = NowViewModel() as T
        }
}
