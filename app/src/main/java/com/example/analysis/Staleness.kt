package com.example.analysis

import android.content.res.Resources
import com.example.R
import com.example.model.DataProvenance
import com.example.ui.components.Freshness
import com.example.ui.components.ageText
import com.example.data.live.blockFreshness
import com.example.ui.components.NexusCadence
import com.example.ui.i18n.NexusText

/**
 * The one-line freshness statement, as a finished sentence.
 *
 * RemoteViews cannot compute anything and a widget has no way to phrase an age, so
 * this returns text, not a state to be formatted later. The sentence is built from
 * string resources, which is what lets the widget and the screen say the same thing
 * in Arabic and in English, and it always names the anchor and any failed source:
 * a blank freshness line is the widget claiming to be current.
 */
data class StalenessLine(
    val text: String,
    val level: Freshness,
    /** When the value was last confirmed. Null means never. */
    val anchorMillis: Long?
) {
    /**
     * Whether the line should be drawn as a warning.
     *
     * UNKNOWN belongs here: a widget or a banner showing nothing but a dash is not
     * calm, it is the state where the app has no answer at all.
     */
    val isStale: Boolean
        get() = level == Freshness.STALE ||
            level == Freshness.RECONNECTING ||
            level == Freshness.UNKNOWN
}

/**
 * @param provenance whether the data came from a real feed or from the bundled snapshot;
 *   a bundled snapshot is never described as live
 * @param failedSourceNames sources that did not answer on the last attempt
 * @param nextAttemptAtMillis when the next retry is due, for the reconnect countdown
 */
fun stalenessLine(
    provenance: DataProvenance,
    lastUpdatedMillis: Long?,
    nowMillis: Long,
    failedSourceNames: List<String>,
    resources: Resources,
    reconnecting: Boolean = false,
    nextAttemptAtMillis: Long? = null
): StalenessLine {
    val measured = blockFreshness(lastUpdatedMillis, nowMillis, reconnecting)
    // A bundled snapshot is not a live feed whatever its age, so it can never be
    // described as LIVE. The cap is the whole reason provenance is passed in.
    val level = if (!provenance.isRealFeed && measured == Freshness.LIVE) Freshness.RECENT else measured
    val separator = resources.getString(R.string.meta_separator)
    val age = ageText(resources, lastUpdatedMillis, nowMillis)

    val stateText = when (level) {
        Freshness.LIVE -> resources.getString(R.string.freshness_live, age)
        Freshness.RECENT -> resources.getString(R.string.freshness_updated, age)
        Freshness.STALE -> resources.getString(R.string.freshness_stale, age)
        Freshness.RECONNECTING -> {
            val delay = nextAttemptAtMillis?.let { (it - nowMillis).coerceAtLeast(0L) }
                ?: NexusCadence.reconnectDelayMillis(0)
            val seconds = resources.getString(
                R.string.duration_seconds,
                NexusText.count((delay / 1000L).coerceAtLeast(0L))
            )
            // Never "Updated <never>": with no anchor there is nothing to be old.
            resources.getString(R.string.freshness_reconnecting, seconds) +
                separator + if (lastUpdatedMillis == null) {
                    resources.getString(R.string.freshness_no_saved_data)
                } else {
                    resources.getString(R.string.freshness_updated, age)
                }
        }
        Freshness.UNKNOWN -> if (lastUpdatedMillis == null) {
            resources.getString(R.string.freshness_no_saved_data)
        } else {
            resources.getString(R.string.freshness_saved_from, age)
        }
    }

    // A bundled snapshot is not a live feed, and the line says which one it is.
    val provenanceText = if (provenance.isRealFeed || level == Freshness.UNKNOWN) {
        null
    } else {
        resources.getString(R.string.freshness_bundled)
    }

    val failedText = if (failedSourceNames.isEmpty()) {
        null
    } else {
        resources.getQuantityString(
            R.plurals.sources_unavailable,
            failedSourceNames.size,
            NexusText.count(failedSourceNames.size.toLong())
        )
    }

    return StalenessLine(
        text = listOfNotNull(stateText, failedText, provenanceText).joinToString(separator),
        level = level,
        anchorMillis = lastUpdatedMillis
    )
}
