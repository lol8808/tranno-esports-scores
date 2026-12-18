package com.example.ui.components

import com.example.R
import com.example.ui.i18n.NexusText

// ---------------------------------------------------------------------------
// Freshness: the only freshness vocabulary in the app, and its cadence numbers.
//
// Split from NexusFreshness.kt so the data layer can depend on the enum and the
// ladder without depending on Compose. Both files are the same owner; there is no
// second Freshness anywhere.
// ---------------------------------------------------------------------------

enum class Freshness {
    /** Stream open, block updated within its cadence. */
    LIVE,

    /** Updated within the last minute; the value is current. */
    RECENT,

    /** Older than its cadence. Shown, with its age. */
    STALE,

    /** Stream dropped. Values are kept and the line says so. */
    RECONNECTING,

    /** The source failed. There may be old data, or none at all. */
    UNKNOWN
}

/** A value plus the instant it was confirmed by a source. Null = never confirmed. */
data class Stamped<T>(val value: T, val confirmedAtMillis: Long? = null)

object NexusCadence {
    const val liveScore = 10_000L
    const val liveDetail = 30_000L
    const val todayFixtures = 300_000L
    const val competitionFixtures = 900_000L

    /** A finished result never changes; fetched once and kept. */
    const val finished = Long.MAX_VALUE

    /**
     * Reconnect backoff: 10s, 30s, 2m, then 2m forever. Retrying a dead stream
     * at the live cadence is 360 requests an hour for nothing.
     */
    private val backoffLadder = longArrayOf(10_000L, 30_000L, 120_000L)

    fun reconnectDelayMillis(attempt: Int): Long =
        backoffLadder[attempt.coerceIn(0, backoffLadder.lastIndex)]
}

/**
 * An age, as a unit and a count. Formatting it needs a language, and the data layer
 * has none, so the age stays a number here and becomes a sentence at the edge.
 */
data class Age(val unit: Unit, val count: Long) {
    enum class Unit { NOW, SECONDS, MINUTES, HOURS }
}

fun ageOf(confirmedAtMillis: Long?, nowMillis: Long): Age? {
    if (confirmedAtMillis == null) return null
    val seconds = ((nowMillis - confirmedAtMillis) / 1000L).coerceAtLeast(0L)
    return when {
        seconds < 5L -> Age(Age.Unit.NOW, 0L)
        seconds < 60L -> Age(Age.Unit.SECONDS, seconds)
        seconds < 3600L -> Age(Age.Unit.MINUTES, seconds / 60L)
        else -> Age(Age.Unit.HOURS, seconds / 3600L)
    }
}

/**
 * The age in the user's language, from <plurals>. The digits are supplied by
 * NexusText.count, so an Arabic sentence still shows Western numerals.
 *
 * @param resources the caller's resources; RemoteViews and Compose both come here
 */
fun ageText(resources: android.content.res.Resources, confirmedAtMillis: Long?, nowMillis: Long): String {
    // "never" is its own word here, not the standalone sentence: this string is
    // interpolated into "Updated ...", where a capital would read wrong.
    val age = ageOf(confirmedAtMillis, nowMillis) ?: return resources.getString(R.string.age_never)
    val digits = NexusText.count(age.count)
    return when (age.unit) {
        Age.Unit.NOW -> resources.getString(R.string.age_now)
        Age.Unit.SECONDS -> resources.getQuantityString(R.plurals.age_seconds, age.count.toInt(), digits)
        Age.Unit.MINUTES -> resources.getQuantityString(R.plurals.age_minutes, age.count.toInt(), digits)
        Age.Unit.HOURS -> resources.getQuantityString(R.plurals.age_hours, age.count.toInt(), digits)
    }
}
