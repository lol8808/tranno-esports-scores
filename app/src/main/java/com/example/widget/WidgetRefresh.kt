package com.example.widget

import android.content.Context
import com.example.data.local.EsportsLocalRepository
import com.example.data.merge.MatchMerger
import com.example.data.source.SourceRegistry
import com.example.model.DataProvenance
import com.example.model.Match
import com.example.widget.WidgetKind
import com.example.widget.WidgetSnapshot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The two ways the widget's data changes.
 *
 * 1. The system asks for an update (the framework minimum of thirty minutes, inexact
 *    under Doze), or the app is open and refreshes. Either way the widget is redrawn
 *    from a stored snapshot, never from a live request while the launcher is drawing.
 * 2. The app's own state changes, and the snapshot is rebuilt from what it already has.
 *
 * The freshness line ages from the timestamp stored with the snapshot rather than from
 * the last draw, so a widget that has not been refreshed cannot claim to be current.
 */
object WidgetRefresh {

    /** Fetches every source, merges, and stores the result. False means nothing answered. */
    suspend fun fetchAndStore(
        context: Context,
        registry: SourceRegistry = defaultRegistry()
    ): Boolean =
        withContext(Dispatchers.IO) {
            val store = WidgetSnapshotStore(context)
            try {
                val followedTags = runCatching {
                    EsportsLocalRepository.getInstance(context).followedTeamTags.first()
                }.getOrDefault(emptySet())
                val now = System.currentTimeMillis()
                val batch = registry.fetchAll(
                    com.example.data.source.SourceRequest(
                        nowMillis = now,
                        followedTeamKeys = followedTags.map { it.lowercase() }.toSet()
                    )
                )
                if (!batch.anyHealthy) {
                    // Nothing answered. With a previous snapshot, keep it and only record
                    // which sources are down, so it ages visibly. With no snapshot at all
                    // there is nothing to age, and "Loading the next match" would sit
                    // there forever: store the failure instead.
                    val previous = store.load()
                    if (previous != null) {
                        store.save(previous.copy(failedSourceNames = batch.failedNames), now)
                    } else {
                        store.save(
                            WidgetSnapshot(
                                kind = WidgetKind.SOURCE_FAILED,
                                lastUpdatedMillis = null,
                                provenance = DataProvenance.BUNDLED_UNSYNCED,
                                failedSourceNames = batch.failedNames
                            ),
                            now
                        )
                    }
                    NexusWidgetRenderer.renderAll(context)
                    return@withContext false
                }
                val report = MatchMerger().merge(batch.payloads)
                store.save(
                    buildWidgetSnapshot(
                        matches = report.matches.map { it.match },
                        followedTeamTags = followedTags,
                        nowMillis = now,
                        lastUpdatedMillis = now,
                        provenance = if (batch.failedNames.isEmpty()) {
                            DataProvenance.LIVE
                        } else {
                            DataProvenance.PARTIAL
                        },
                        failedSourceNames = batch.failedNames
                    ),
                    now
                )
                NexusWidgetRenderer.renderAll(context)
                true
            } catch (error: Exception) {
                NexusWidgetRenderer.renderAll(context)
                false
            }
        }

    /** Runs the fetch for a broadcast receiver and always finishes its pending result. */
    fun runForReceiver(
        context: Context,
        registry: SourceRegistry = defaultRegistry(),
        onFinished: () -> Unit
    ) {
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                fetchAndStore(appContext, registry)
            } finally {
                onFinished()
            }
        }
    }

    /**
     * The sources a widget draw can use. A receiver runs without the app's own state,
     * so it builds its own registry; the list is the same one the app uses.
     */
    fun defaultRegistry(): SourceRegistry = SourceRegistry(
        sources = listOf(
            com.example.data.source.OpenDotaSource(),
            com.example.data.source.RiotOpenAccessSource(),
            com.example.data.source.StatRadarSource(),
            com.example.data.source.LeaguepediaSource()
        ),
        clock = System::currentTimeMillis
    )

    /** Redraws from what the app already holds. No network, so no second fetch. */
    fun syncFromState(
        context: Context,
        matches: List<Match>,
        followedTeamTags: Set<String>,
        provenance: DataProvenance,
        lastUpdatedMillis: Long?,
        failedSourceNames: List<String>
    ) {
        if (lastUpdatedMillis == null) return
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            runCatching {
                WidgetSnapshotStore(appContext).save(
                    buildWidgetSnapshot(
                        matches = matches,
                        followedTeamTags = followedTeamTags,
                        nowMillis = System.currentTimeMillis(),
                        lastUpdatedMillis = lastUpdatedMillis,
                        provenance = provenance,
                        failedSourceNames = failedSourceNames
                    ),
                    System.currentTimeMillis()
                )
                NexusWidgetRenderer.renderAll(appContext)
            }
        }
    }
}
