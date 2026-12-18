package com.example.data.source


/**
 * What the app owes each source it uses.
 *
 * Two of the planned sources are CC-BY-SA 3.0, which means attribution and share-alike
 * are conditions of shipping at all, and one requires a named credit line. They are
 * declared here, next to the sources, so a screen cannot be built that shows Liquipedia
 * data without having the credit to hand. Attribution is not a footer added at the end;
 * it is a field of the source.
 */
data class SourceAttribution(
    val sourceId: String,
    val displayName: String,
    val licence: String,
    /** The exact line the licence asks for. Printed as-is, never paraphrased. */
    val creditLine: String,
    val licenceUrl: String,
    val requiresShareAlike: Boolean,
    val homeUrl: String
)

object Attributions {

    /**
     * The licence records, derived from [NexusSources] so there is exactly one list of
     * sources in the app: the credits page, the per-game source line and the licence
     * checks all read the same entries.
     */
    val all: List<SourceAttribution> = NexusSources.all.map { source ->
        SourceAttribution(
            sourceId = source.id,
            displayName = source.name,
            licence = source.licence,
            creditLine = source.creditLine,
            licenceUrl = source.licenceUrl,
            requiresShareAlike = source.requiresShareAlike,
            homeUrl = source.url
        )
    }

    val openDota: SourceAttribution get() = all.first { it.sourceId == OpenDotaSource.SOURCE_ID }
    val riotOpenAccess: SourceAttribution get() = all.first { it.sourceId == RiotOpenAccessSource.SOURCE_ID }
    val liquipedia: SourceAttribution get() = all.first { it.sourceId == "liquipedia" }
    val leaguepedia: SourceAttribution get() = all.first { it.sourceId == "leaguepedia" }
    val rone: SourceAttribution get() = all.first { it.sourceId == "rone" }

    fun forSource(sourceId: String): SourceAttribution? = all.firstOrNull { it.sourceId == sourceId }

    /** The credits for the sources that actually contributed to what is on screen. */
    fun forSources(sourceIds: Collection<String>): List<SourceAttribution> =
        all.filter { it.sourceId in sourceIds }

    fun forContribution(sourceIds: Collection<String>): List<SourceAttribution> =
        forSources(sourceIds)

    /**
     * True when anything shown came from a source whose licence requires share-alike,
     * which decides whether derived text has to carry the same licence.
     */
    fun requiresShareAlike(sourceIds: Collection<String>): Boolean =
        all.any { it.sourceId in sourceIds && it.requiresShareAlike }
}
