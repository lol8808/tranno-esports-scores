package com.example.analysis

import com.example.data.live.ConfirmedMatch
import com.example.data.live.FeedState
import com.example.model.GameCatalog
import com.example.model.Match
import com.example.model.MatchState
import com.example.ui.components.Freshness
import com.example.ui.components.NexusCadence
import com.example.ui.components.matchRowModel
import com.example.ui.components.MatchRowModel
import com.example.ui.components.NexusCrest
import com.example.ui.components.MatchWinner
import com.example.ui.components.MatchGroup
import com.example.ui.components.NowDay

/**
 * Turns the feed state into the screen's own value.
 *
 * Everything the screen shows is derived here from facts the data layer holds, so the
 * composable has no logic beyond layout and no way to invent a value. The freshness of
 * each row comes from that row's own anchor, and the screen's line comes from the
 * feed's last success, so a screen cannot disagree with itself.
 */
fun buildNowDay(
    state: FeedState,
    nowMillis: Long,
    dateLabel: String,
    timezoneCity: String,
    timezoneAbbreviation: String,
    followedTeamTags: Set<String>,
    isColdStart: Boolean = false,
    /** Latest news, already fetched. Empty when no feed answered. */
    articles: List<com.example.ui.components.NexusArticle> = emptyList()
): NowDay {
    val rows = state.matches.map { entry -> entry to entry.rowModel(state, nowMillis) }

    // The live surface exists only for games whose feed reports a live score. A game
    // without one cannot produce a live row by accident: it is not a list of game names
    // anyone has to remember to keep up to date, it is the capability set.
    fun canShowLive(match: Match): Boolean =
        NexusCoverage.can(match.gameId, NexusCapability.LIVE_SCORE)

    val live = rows.filter { it.first.match.status == MatchState.LIVE && canShowLive(it.first.match) }
    val scheduled = rows.filter { it.first.match.status == MatchState.SCHEDULED }

    // "Today" is the user's own calendar day. A source returns whatever window it
    // likes, so a fixture from yesterday or next week must not appear under today's
    // date label. A match with no reported start has no day to belong to, and stays
    // in the TIME NOT REPORTED bucket rather than being guessed into today.
    val zone = java.util.TimeZone.getDefault()
    val dayStart = java.util.Calendar.getInstance(zone).apply {
        timeInMillis = nowMillis
        set(java.util.Calendar.HOUR_OF_DAY, 0)
        set(java.util.Calendar.MINUTE, 0)
        set(java.util.Calendar.SECOND, 0)
        set(java.util.Calendar.MILLISECOND, 0)
    }.timeInMillis
    val dayEnd = java.util.Calendar.getInstance(zone).apply {
        timeInMillis = dayStart
        add(java.util.Calendar.DAY_OF_YEAR, 1)
    }.timeInMillis

    fun isToday(match: Match): Boolean {
        val start = match.scheduledAtMillis ?: return match.status == MatchState.TIME_UNKNOWN
        return start >= dayStart && start < dayEnd
    }

    val todayRows = rows.filter {
        (it.first.match.status == MatchState.SCHEDULED ||
            it.first.match.status == MatchState.FINISHED ||
            it.first.match.status == MatchState.TIME_UNKNOWN ||
            // A live match in a game with no live surface is still a real match: it
            // belongs in the day's list rather than disappearing from the screen.
            (it.first.match.status == MatchState.LIVE && !canShowLive(it.first.match))) &&
            isToday(it.first.match)
    }

    // UP NEXT is only the teams he follows, and it is absent rather than empty when
    // nothing is followed: an empty box would read as a failure.
    val followed = followedTeamTags.map { it.trim().uppercase() }.toSet()
    // Source tags arrive in whatever case the source uses ("Liquid", "liQuid"), so both
    // sides of the comparison are normalised. Comparing raw codes against uppercase
    // tags silently never matches half the sources.
    fun follows(row: MatchRowModel): Boolean =
        row.codeA.trim().uppercase() in followed || row.codeB.trim().uppercase() in followed

    val upNext = if (followed.isEmpty()) {
        emptyList()
    } else {
        scheduled.filter { (_, row) -> follows(row) }.map { it.second }
    }

    // A match appears once. UP NEXT is its own section above the groups, so the same
    // row must not be in both: two LazyColumn items with one key is a crash, and two
    // rows with one match is a lie about how much is on.
    val upNextIds = upNext.map { it.id }.toSet()
    val groups = todayRows
        .filterNot { (_, row) -> row.id in upNextIds }
        .groupBy { it.first.match.gameId }
        .toSortedMap()
        .map { (gameId, entries) ->
            MatchGroup(
                id = gameId,
                // The id is an internal key. A game with no record in this build gets an
                // empty label and the screen prints a localized fallback.
                gameLabel = GameCatalog.nameFor(gameId).orEmpty(),
                // The full name, because the header is where it belongs; the row below
                // it only carries the first word.
                competitionLabel = entries
                    .mapNotNull { (confirmed, _) -> confirmed.match.tournamentName.takeIf { it.isNotBlank() } }
                    .distinct()
                    .singleOrNull(),
                matches = entries
                    // Inside a group: live first, then what is coming, then what is
                    // done. A scores app's list is not a diary - the reader wants what is
                    // happening now, and chronological order buried the live rows under
                    // yesterday's fixtures.
                    .sortedWith(
                        compareBy<Pair<com.example.data.live.ConfirmedMatch, MatchRowModel>> {
                            stateRank(it.second.state)
                        }
                            // Inside a section a major comes first, so a VCT-level event
                            // never sits below a regional cup. The flag is the source's,
                            // not a ranking this app invented.
                            .thenByDescending { it.second.isMajor }
                            .thenComparator { a, b ->
                            val ta = a.first.match.scheduledAtMillis ?: Long.MAX_VALUE
                            val tb = b.first.match.scheduledAtMillis ?: Long.MAX_VALUE
                            // Live and upcoming read forwards (the next thing first);
                            // finished reads backwards (the most recent result first).
                            // Oldest-first at the top of the board meant the first thing
                            // he saw was a country fixture from fifteen hours ago.
                            if (stateRank(a.second.state) == 2) tb.compareTo(ta) else ta.compareTo(tb)
                        }
                    )
                    .map { it.second }
            )
        }
        // A club fixture can show a crest; a national-team fixture cannot, because
        // OpenDota's team list holds clubs. So the groups are ordered by how many of
        // their matches have a real crest, and a board opens on club matches rather
        // than on a country scoreboard. Ties keep the game order, so nothing else moves.
        .sortedWith(
            compareByDescending<MatchGroup> { group ->
                group.matches.count { it.crestA?.logoUrl != null || it.crestB?.logoUrl != null }
            }.thenBy { it.id }
        )

    val nextStart = scheduled
        .mapNotNull { it.first.match.scheduledAtMillis }
        .filter { it >= nowMillis }
        .minOrNull()

    // The live surface, in the shape the screen wants: one live match gets the hero, two
    // or more get a rail, and either way those matches do not appear again below. A match
    // is only ever on screen once.
    val liveRows = live.map { it.second }
    val hero = liveRows.singleOrNull()
        // A device cannot be relied on to have exactly one live match, so the hero state
        // can be pinned for a render. Nothing else in the app reads this flag.
        ?: liveRows.firstOrNull()?.takeIf { com.example.DebugFlags.forceSingleLiveHero }
    val rail = if (liveRows.size > 1 && hero == null) liveRows else emptyList()
    val heroCompetition = live.singleOrNull()?.first?.match?.tournamentName?.takeIf { it.isNotBlank() }

    val freshness = state.freshness(nowMillis)
    return NowDay(
        dateLabel = dateLabel,
        timezoneCity = timezoneCity,
        timezoneAbbreviation = timezoneAbbreviation,
        freshness = freshness,
        confirmedAtMillis = state.lastSuccessAtMillis,
        freshnessNote = state.lastError,
        reconnectAttempt = state.consecutiveFailures,
        live = liveRows,
        liveHero = hero,
        liveRail = rail,
        liveHeroCompetition = heroCompetition,
        articles = articles,
        upNext = upNext,
        groups = groups,
        nextStartAtMillis = nextStart,
        isColdStart = isColdStart && !state.hasData,
        failedSourceNames = state.failedSourceNames,
        nextAttemptAtMillis = state.nextAttemptAtMillis,
        consecutiveFailures = state.consecutiveFailures,
        credentialProblemNames = state.credentialProblemNames
    )
}

/**
 * One row's facts, with that row's own freshness. A row whose source stopped updating
 * is stale while the rest of the screen is fresh, and the row says so.
 */
fun ConfirmedMatch.rowModel(state: FeedState, nowMillis: Long): MatchRowModel = matchRowModel(
    id = match.id,
    codeA = match.teamA.tag,
    codeB = match.teamB.tag,
    state = match.status,
    kickoffLabel = match.scheduledAtMillis?.let { com.example.util.EsportsTimeFormatter.clock(it) },
    scoreA = match.scoreA,
    scoreB = match.scoreB,
    // The source reports a name, not a code: the row shortens it by rule and the
    // group header prints it whole.
    competitionCode = null,
    competitionName = match.tournamentName.takeIf { it.isNotBlank() },
    freshness = state.stateFor(this, nowMillis),
    startedLabel = null,
    // The live clock counts from what the source last said, anchored to when it said
    // it. No reported match time means no clock, not a clock from zero.
    liveClockAnchorSeconds = match.liveElapsedSeconds,
    liveClockAnchorMillis = match.sourceUpdatedAtMillis ?: confirmedAtMillis,
    liveClockRunning = match.status == MatchState.LIVE && match.liveElapsedSeconds != null,
    winner = winnerOf(match),
    sourceIds = sourceIds,
    isMajor = match.isMajor,
    // Identity first: the row prints the team's full name and its mark, and the code is
    // only the fallback for a source that gives no name.
    // Full name when it fits, the team's own tag when it does not, ellipsis only as a
    // last resort. A row that prints "TORONTOTOKYO T..." identifies nothing.
    // The full name travels; the row shortens it to the tag only if it cannot fit, and
    // the hero has room for the whole thing.
    nameA = match.teamA.name.takeIf { it.isNotBlank() },
    nameB = match.teamB.name.takeIf { it.isNotBlank() },
    crestA = match.teamA.crest(),
    crestB = match.teamB.crest()
)

/**
 * A team's mark for the row: the source's logo when it publishes one, the monogram when
 * it does not. Both are complete states; there is no third "loading" state, because a
 * crest must never be a spinner.
 */
/** Live first, then upcoming (including a row with no known time), then finished. */
private fun stateRank(state: MatchState): Int = when (state) {
    MatchState.LIVE -> 0
    MatchState.SCHEDULED -> 1
    MatchState.TIME_UNKNOWN -> 1
    MatchState.FINISHED -> 2
}

internal fun com.example.model.Team.crest(): NexusCrest? {
    // The tile reads the provider's own tag when there is one: "HU" for HULIGANI, not
    // the three initials we would have derived from the name.
    val monogram = com.example.ui.components.crestLabel(this)
    if (monogram.isEmpty()) return null
    // A national side's mark is its flag. The gate is the name: a team called exactly a
    // country's name is that country's team, and no club in the feed is named that way.
    // The provider's three-letter tag is NOT the gate - this feed tags Indonesia "IND",
    // which is India's IOC code, and a tag-keyed map would have flown the wrong flag.
    val flag = com.example.data.catalog.CountryFlags.flagUrlFor(name)
    if (flag != null) return NexusCrest(monogram = monogram, logoUrl = flag, isFlag = true)
    return NexusCrest(
        monogram = monogram,
        logoUrl = logoUrl.takeIf { it.isNotBlank() }
    )
}

/**
 * Which side won, for dimming the other one. Null from the model means "no winner
 * reported", and then neither side is dimmed: a row must not guess.
 */
private fun winnerOf(match: Match): MatchWinner {
    val winner = match.winnerTeam ?: return MatchWinner.NONE
    return when (winner.id) {
        match.teamA.id -> MatchWinner.A
        match.teamB.id -> MatchWinner.B
        else -> MatchWinner.NONE
    }
}
