package com.example.widget

import android.content.Context
import com.example.model.DataProvenance

/**
 * The last snapshot the widget was given, in SharedPreferences rather than memory:
 * a widget is drawn by the launcher, often when the app is not running at all.
 */
class WidgetSnapshotStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun save(snapshot: WidgetSnapshot, savedAtMillis: Long) {
        prefs.edit()
            .putString(KEY_KIND, snapshot.kind.name)
            .putString(KEY_TEAM_A, snapshot.teamA)
            .putString(KEY_TEAM_B, snapshot.teamB)
            .putString(KEY_GAME, snapshot.game)
            .putString(KEY_TOURNAMENT, snapshot.tournament)
            .putLong(KEY_START, snapshot.scheduledAtMillis ?: NO_VALUE)
            .putString(KEY_SCORE, snapshot.scoreLine)
            .putString(KEY_WINNER, snapshot.winnerTag ?: "")
            .putLong(KEY_UPDATED, snapshot.lastUpdatedMillis ?: NO_VALUE)
            .putString(KEY_PROVENANCE, snapshot.provenance.name)
            .putString(KEY_FAILED, snapshot.failedSourceNames.joinToString("\n"))
            .putLong(KEY_SAVED_AT, savedAtMillis)
            .apply()
    }

    fun load(): WidgetSnapshot? {
        if (!prefs.contains(KEY_KIND)) return null
        val kind = runCatching { WidgetKind.valueOf(prefs.getString(KEY_KIND, "") ?: "") }.getOrNull()
            ?: return null
        val start = prefs.getLong(KEY_START, NO_VALUE)
        val updated = prefs.getLong(KEY_UPDATED, NO_VALUE)
        val failed = prefs.getString(KEY_FAILED, "").orEmpty()
        return WidgetSnapshot(
            kind = kind,
            teamA = prefs.getString(KEY_TEAM_A, "").orEmpty(),
            teamB = prefs.getString(KEY_TEAM_B, "").orEmpty(),
            game = prefs.getString(KEY_GAME, "").orEmpty(),
            tournament = prefs.getString(KEY_TOURNAMENT, "").orEmpty(),
            scheduledAtMillis = start.takeIf { it != NO_VALUE },
            scoreLine = prefs.getString(KEY_SCORE, "").orEmpty(),
            winnerTag = prefs.getString(KEY_WINNER, "").orEmpty().takeIf { it.isNotBlank() },
            lastUpdatedMillis = updated.takeIf { it != NO_VALUE },
            provenance = runCatching {
                DataProvenance.valueOf(prefs.getString(KEY_PROVENANCE, "") ?: "")
            }.getOrDefault(DataProvenance.BUNDLED_UNSYNCED),
            failedSourceNames = failed.split("\n").filter { it.isNotBlank() }
        )
    }

    fun savedAtMillis(): Long = prefs.getLong(KEY_SAVED_AT, 0L)

    /**
     * Forgets the snapshot entirely, so the next widget update has nothing stale to draw.
     * The launcher keeps whatever it drew last until that update arrives.
     */
    fun clear() {
        prefs.edit().clear().apply()
    }

    private companion object {
        const val FILE = "nexus_widget_snapshot"
        const val NO_VALUE = -1L
        const val KEY_KIND = "kind"
        const val KEY_TEAM_A = "team_a"
        const val KEY_TEAM_B = "team_b"
        const val KEY_GAME = "game"
        const val KEY_TOURNAMENT = "tournament"
        const val KEY_START = "start"
        const val KEY_SCORE = "score"
        const val KEY_WINNER = "winner"
        const val KEY_UPDATED = "updated"
        const val KEY_PROVENANCE = "provenance"
        const val KEY_FAILED = "failed"
        const val KEY_SAVED_AT = "savedAt"
    }
}
