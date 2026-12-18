package com.example.data.catalog

import java.util.concurrent.ConcurrentHashMap

/**
 * Team id -> the logo URL and the tag its source published.
 *
 * The match feeds carry a team id and no logo: OpenDota's /live and /proMatches know who
 * is playing and nothing about how they look, while /teams knows the logo and nothing
 * about the fixture. The two were never joined, so every row arrived with an empty
 * logoUrl and the crest renderer had nothing to draw.
 *
 * This is the join. It is a cache, not a source of truth: whoever fetches a team records
 * what it found, and anything building a team from a match asks here.
 *
 * Three states, and they are different things:
 *  - a URL: the source published one, draw it;
 *  - known with no URL: the source was asked and publishes nothing for this team, which
 *    is an answer - the letter tile is the mark for it, and there is no reason to ask
 *    again on the next refresh;
 *  - not known: nobody has asked yet, so a resolver should.
 */
object TeamLogos {

    private val urlById = ConcurrentHashMap<String, String>()
    private val tagById = ConcurrentHashMap<String, String>()
    private val askedById = ConcurrentHashMap<String, Boolean>()

    /** Records what a team list returned. Blank logos are ignored rather than cached. */
    fun record(teams: List<com.example.model.Team>) {
        teams.forEach { team ->
            if (team.logoUrl.isNotBlank()) record(team.id, team.logoUrl, team.tag)
        }
    }

    /** Records one team's logo and tag, for a caller that already has the id. */
    fun record(teamId: String, logoUrl: String, tag: String = "") {
        val id = teamId.trim()
        if (id.isEmpty()) return
        val cleanTag = tag.trim()
        if (cleanTag.isNotEmpty()) tagById[id] = cleanTag
        val url = logoUrl.trim()
        if (url.isEmpty()) return
        urlById[id] = url
        askedById[id] = true
    }

    /**
     * The source answered for this team and published no logo.
     *
     * Recording it stops the resolver asking again every refresh: Kalmychata's active
     * registration has no logo_url at all, and six national sides have none either.
     */
    fun recordMissing(teamId: String) {
        val id = teamId.trim()
        if (id.isNotEmpty()) askedById[id] = true
    }

    /** True once the source has answered for this team, logo or no logo. */
    fun isKnown(teamId: String): Boolean = askedById.containsKey(teamId.trim())

    /** The logo for a team id, or empty when the source never published one. */
    fun forId(teamId: String): String = urlById[teamId.trim()].orEmpty()

    /**
     * The tag the source published, which is the abbreviation the organisation chose.
     * Empty when we have not been told; callers then derive one from the name.
     */
    fun tagFor(teamId: String): String = tagById[teamId.trim()].orEmpty()

    fun isEmpty(): Boolean = urlById.isEmpty()

    fun size(): Int = urlById.size
}
