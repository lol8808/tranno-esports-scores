package com.example.data.source

import com.example.model.Match
import com.example.model.MatchState

/**
 * The Liquipedia match ticker, read from the page the wiki renders.
 *
 * Why HTML and not wikitext: `Liquipedia:Matches` is a single `#invoke` call, so the
 * match list exists only after the wiki's Lua has run. `action=parse&prop=text` returns
 * exactly that rendered list, and the ticker's markup is stable enough to read: every
 * card is a `div.match-ticker-card` with the kickoff in an attribute, one opponent block
 * per team, a tournament block and a header carrying the stage and format.
 *
 * What this deliberately does not do:
 *  - it never guesses a team, a score or a tournament. A card missing either side is
 *    dropped, not filled with "TBD";
 *  - it does not report a score for a match that has not finished. Liquipedia's ticker
 *    shows the series score of a match it marks LIVE, but the wiki edits that number by
 *    hand and reports no time for it, so the app cannot say how old it is. A finished
 *    score is final and can be dated; an in-progress one cannot, so it is left out
 *    rather than shown as if it were current;
 *  - it does not treat the wiki's LIVE marker as a live feed. The marker comes from the
 *    match's scheduled window, not from a score that is being updated, and the app's
 *    live surface is gated on a game having a live feed. The row is still marked LIVE
 *    so it lands in the day's list at the right place instead of reading as upcoming.
 */
object LiquipediaTicker {

    /** The game this ticker answers for. Data, not an enum: the catalogue owns the name. */
    const val GAME_ID = "counter-strike-2"

    // Patterns that end on a quote are written as escaped strings on purpose: in a raw
    // string a trailing `"` is swallowed by the closing delimiter, and a pattern that
    // quietly loses its last character still compiles and still matches. That bug cost
    // a whole debug round here, so the quote-ending ones are spelled out.
    private val CARD_START = Regex("<div class=\"match-ticker-card\"")
    private val OPPONENT = Regex("class=\"match-ticker-card__opponent(?:\\s+winner)?\"")
    private val TIMESTAMP = Regex("data-match-timestamp=\"(\\d+)\"")
    private val LINK_TITLE = Regex("<a href=\"[^\"]*\" title=\"([^\"]+)\"")
    private val FULL_NAME = Regex("""<div class="team-name">([^<]*)</div>""")
    private val SHORT_NAME = Regex("""<div class="team-shortname">([^<]*)</div>""")
    private val SCORE = Regex("""match-ticker-card__opponent-score[^>]*>(.*?)</div>""", RegexOption.DOT_MATCHES_ALL)
    private val HEADER = Regex("""match-ticker-card__header.*?</span>\s*<div>(.*?)</div>""", RegexOption.DOT_MATCHES_ALL)
    private val TOURNAMENT = Regex(
        """match-ticker-card-tournament-wrapper[^>]*>(.*?)</div>""",
        RegexOption.DOT_MATCHES_ALL
    )
    /** A header that is only a format ("Bo3") has no stage to report. */
    private val FORMAT_ONLY = Regex("""Bo\d+(?:\.\d+)?""")
    private val TAG = Regex("<[^>]+>")
    private val SPACES = Regex("""\s+""")

    /**
     * Reads every match card on the page.
     *
     * [observedAtMillis] is when this app saw the page. Liquipedia reports no update
     * time per match, so that observation is the row's only honest anchor: it says when
     * the app read the number, which is a fact, instead of implying the wiki just
     * changed it, which is not.
     */
    fun parse(html: String, observedAtMillis: Long): List<Match> {
        val starts = CARD_START.findAll(html).map { it.range.first }.toList()
        if (starts.isEmpty()) return emptyList()

        return starts.mapIndexedNotNull { index, start ->
            val end = starts.getOrNull(index + 1) ?: html.length
            parseCard(html.substring(start, end), observedAtMillis)
        }.distinctBy { it.id }
    }

    private fun parseCard(card: String, observedAtMillis: Long): Match? {
        val startedAt = TIMESTAMP.find(card)?.groupValues?.get(1)?.toLongOrNull() ?: return null
        val teams = opponents(card)
        if (teams.size < 2) return null
        val (first, second) = teams[0] to teams[1]
        if (first.name.isBlank() || second.name.isBlank()) return null

        val finished = card.contains("""data-finished="finished"""")
        // The wiki's own statement that the match is under way. It is a window, not a
        // score, so it never becomes a live row on the live surface.
        val markedLive = card.contains("timer-object-countdown-live")

        val status = when {
            finished -> MatchState.FINISHED
            markedLive -> MatchState.LIVE
            else -> MatchState.SCHEDULED
        }

        // A score is reported only once the match is over: a final score is a fact, an
        // in-progress one has no timestamp and would read as current when it is not.
        val scoreA = if (finished) first.score else null
        val scoreB = if (finished) second.score else null

        val winner = when {
            !finished -> null
            first.won && !second.won -> first
            second.won && !first.won -> second
            // No winner class, or both marked: the score still says who won when it can.
            scoreA != null && scoreB != null && scoreA > scoreB -> first
            scoreA != null && scoreB != null && scoreB > scoreA -> second
            else -> null
        }

        val (stage, format) = stageAndFormat(card)

        return SourceMapping.match(
            id = matchId(startedAt, first.name, second.name),
            gameId = GAME_ID,
            teamA = team(first.name),
            teamB = team(second.name),
            status = status,
            tournamentName = text(TOURNAMENT.find(card)?.groupValues?.get(1).orEmpty()),
            stage = stage,
            format = format,
            scheduledAtMillis = startedAt * 1000L,
            scoreA = scoreA,
            scoreB = scoreB,
            reportedWinnerTeamId = winner?.let { teamId(it.name) },
            // No per-match update time on the wiki, so the anchor is when this app read
            // the page. It is used as-is on a cache hit too, so a re-served row keeps
            // the age it actually has.
            sourceUpdatedAtMillis = observedAtMillis
        )
    }

    private data class Opponent(
        val name: String,
        val score: Int?,
        val won: Boolean
    )

    private fun opponents(card: String): List<Opponent> {
        val marks = OPPONENT.findAll(card).toList()
        return marks.mapIndexedNotNull { index, mark ->
            val end = marks.getOrNull(index + 1)?.range?.first ?: card.length
            val chunk = card.substring(mark.range.first, end)
            val name = text(
                FULL_NAME.find(chunk)?.groupValues?.get(1)
                    ?: SHORT_NAME.find(chunk)?.groupValues?.get(1)
                    ?: LINK_TITLE.find(chunk)?.groupValues?.get(1)
                    ?: ""
            )
            if (name.isBlank()) return@mapIndexedNotNull null
            Opponent(
                name = name,
                score = SCORE.find(chunk)?.groupValues?.get(1)
                    ?.let { text(it) }
                    ?.toIntOrNull(),
                won = mark.value.contains("winner")
            )
        }
    }

    /** "Playoffs - Bo3" is the wiki's own header text: the stage, then the format. */
    private fun stageAndFormat(card: String): Pair<String, String> {
        val header = text(HEADER.find(card)?.groupValues?.get(1).orEmpty())
        if (header.isBlank()) return "" to ""
        val cut = header.indexOf(" - ")
        if (cut <= 0) {
            // Some cards print only the format ("Bo3"): that is the format, not a stage.
            return if (FORMAT_ONLY.matches(header)) "" to header else header to ""
        }
        return header.substring(0, cut).trim() to header.substring(cut + 3).trim()
    }

    private fun team(name: String) = SourceMapping.team(
        id = teamId(name),
        name = name,
        gameId = GAME_ID
    )

    private fun teamId(name: String): String =
        "liquipedia-team-" + name.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-')

    /**
     * The same match must keep the same id across polls, or every refresh would look
     * like a new match. Kickoff plus the two names is stable for one fixture and does
     * not change when the score does.
     */
    private fun matchId(startedAt: Long, teamA: String, teamB: String): String {
        fun slug(value: String) = value.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-')
        return "liquipedia-$GAME_ID-$startedAt-${slug(teamA)}-vs-${slug(teamB)}"
    }

    /** Strip markup and decode the few entities a team or tournament name can carry. */
    private fun text(raw: String): String {
        val withoutTags = TAG.replace(raw, " ")
        val decoded = withoutTags
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&nbsp;", " ")
        return SPACES.replace(decoded, " ").trim()
    }
}
