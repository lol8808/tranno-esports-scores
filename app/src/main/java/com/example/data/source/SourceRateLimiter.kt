package com.example.data.source

/**
 * Keeps this app inside one source's own limits.
 *
 * It is deliberately simple and deterministic: a minimum gap between two calls, plus
 * a ceiling on how many calls may start inside a rolling window. The clock is injected
 * so the rule can be tested without waiting, and it is the same rule the status screen
 * reports when a source is being rested.
 */
class SourceRateLimiter(
    private val minIntervalMillis: Long,
    private val maxCallsPerWindow: Int = Int.MAX_VALUE,
    private val windowMillis: Long = 60_000L,
    private val clock: () -> Long
) {
    private val callTimes = ArrayDeque<Long>()
    private var lastCallAt: Long? = null

    /** True when a call may start now. Records the call when it does. */
    @Synchronized
    fun tryAcquire(): Boolean {
        val now = clock()
        val last = lastCallAt
        if (last != null && now - last < minIntervalMillis) return false
        while (callTimes.isNotEmpty() && now - callTimes.first() >= windowMillis) {
            callTimes.removeFirst()
        }
        if (callTimes.size >= maxCallsPerWindow) return false
        callTimes.addLast(now)
        lastCallAt = now
        return true
    }

    /** When the next call would be allowed, or null when it would be allowed now. */
    @Synchronized
    fun nextAllowedAt(): Long? {
        val now = clock()
        val last = lastCallAt ?: return null
        val byInterval = last + minIntervalMillis
        val byWindow = if (callTimes.size >= maxCallsPerWindow) {
            callTimes.first() + windowMillis
        } else {
            Long.MIN_VALUE
        }
        val at = maxOf(byInterval, byWindow)
        return if (at > now) at else null
    }

    @Synchronized
    fun reset() {
        callTimes.clear()
        lastCallAt = null
    }
}
