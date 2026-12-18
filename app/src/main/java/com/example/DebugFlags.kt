package com.example

/**
 * Switches that exist so a state can be looked at, never so a build can behave differently
 * for a user.
 *
 * The hero only renders when exactly one match is live, which is a state a test device
 * cannot be relied on to be in. [forceSingleLiveHero] pins it so the 208dp hero can be
 * rendered and judged; it is set from an intent extra, not from a build variant, so the
 * shipped app never changes behaviour because of it.
 */
object DebugFlags {
    /** True when the app was opened with EXTRA_FORCE_HERO: the first live match gets the hero. */
    @Volatile
    var forceSingleLiveHero: Boolean = false
}
