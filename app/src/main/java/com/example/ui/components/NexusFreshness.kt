package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.example.R
import com.example.ui.i18n.NexusText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.NexusAccent
import com.example.ui.theme.NexusLive
import com.example.ui.theme.NexusSpacing
import com.example.ui.theme.NexusTextPrimary
import com.example.ui.theme.NexusTextSecondary
import com.example.ui.theme.NexusTextTertiary
import com.example.ui.theme.NexusTypeRole
import com.example.ui.theme.nexusTextStyle
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// ---------------------------------------------------------------------------
// Freshness.
//
// This enum is the only freshness vocabulary in the app. The previous build's
// Freshness (STALE/OFFLINE) is deleted along with its readers - see the spec's
// deletion list - rather than imported alongside this one.
//
// Rules:
//   * a value is never dimmed for being old; the age is stated instead;
//   * stale-but-labelled beats blank-and-loading;
//   * a dropped stream is a state, not an error, and it retries on a backoff
//     ladder rather than at the live cadence;
//   * the clock ticks on the device only while the block is actually live. A
//     stale row must not keep counting up while the line above says the data is
//     twenty minutes old - one screen may not disagree with itself.
// ---------------------------------------------------------------------------

private fun clockLabel(millis: Long): String =
    SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(millis))

/** "just now", "12 s ago", "4 min ago", "2 h ago". Never a date unless it is one. */
fun ageLabel(confirmedAtMillis: Long?, nowMillis: Long = System.currentTimeMillis()): String {
    if (confirmedAtMillis == null) return "never"
    val seconds = ((nowMillis - confirmedAtMillis) / 1000L).coerceAtLeast(0L)
    return when {
        seconds < 5L -> "just now"
        seconds < 60L -> "$seconds s ago"
        seconds < 3600L -> "${seconds / 60} min ago"
        else -> "${seconds / 3600} h ago"
    }
}

/**
 * The age has to move on its own. Composing it once freezes "updated 4 s ago" on
 * screen for as long as the state lasts, which is the same lie as a spinner.
 */
/** The age in seconds, for callers that must decide whether to say it at all. */
@Composable
fun rememberAgeSeconds(confirmedAtMillis: Long?, freshness: Freshness): Long? {
    if (confirmedAtMillis == null) return null
    var now by remember(confirmedAtMillis) { mutableLongStateOf(System.currentTimeMillis()) }
    val ticking = freshness == Freshness.LIVE ||
        freshness == Freshness.RECENT ||
        freshness == Freshness.STALE ||
        freshness == Freshness.RECONNECTING
    LaunchedEffect(confirmedAtMillis, freshness) {
        if (!ticking) return@LaunchedEffect
        while (true) {
            delay(1000L)
            now = System.currentTimeMillis()
        }
    }
    return ((now - confirmedAtMillis) / 1000L).coerceAtLeast(0L)
}

@Composable
fun rememberAgeLabel(confirmedAtMillis: Long?, freshness: Freshness): String {
    var now by remember(confirmedAtMillis) { mutableLongStateOf(System.currentTimeMillis()) }
    val ticking = freshness == Freshness.LIVE ||
        freshness == Freshness.RECENT ||
        freshness == Freshness.STALE ||
        freshness == Freshness.RECONNECTING
    LaunchedEffect(confirmedAtMillis, freshness) {
        if (!ticking) return@LaunchedEffect
        while (true) {
            delay(1000L)
            now = System.currentTimeMillis()
        }
    }
    return ageLabel(confirmedAtMillis, now)
}

/**
 * The screen's primary status line, directly under the top bar: the first thing
 * that changes when something changes.
 *
 * @param reconnectAttempt how many reconnect attempts have failed; drives the
 *   "next try in 30 s" text and the backoff ladder in the data layer
 */
@Composable
fun NexusFreshnessLine(
    freshness: Freshness,
    confirmedAtMillis: Long?,
    modifier: Modifier = Modifier,
    note: String? = null,
    reconnectAttempt: Int = 0,
    onRefresh: (() -> Unit)? = null,
) {
    // The age is a resource sentence, not an English one: this line is the first
    // thing a reader sees, and it was the last place in the app printing English
    // in the middle of an Arabic screen.
    val context = androidx.compose.ui.platform.LocalContext.current
    val age = if (confirmedAtMillis == null) {
        stringResource(R.string.freshness_never)
    } else {
        ageText(context.resources, confirmedAtMillis, System.currentTimeMillis())
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = NexusSpacing.gutter, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (freshness == Freshness.LIVE) {
            Box(Modifier.size(6.dp).background(NexusLive, CircleShape))
            Spacer(Modifier.width(6.dp))
        }
        // "updated just now" is the age at the moment it carries no information.
        // Below ten seconds the line says only what it knows: that it is live.
        val seconds = rememberAgeSeconds(confirmedAtMillis, freshness)
        val youngEnoughToSkip = seconds != null && seconds < 10L
        val text = when {
            // A live dot and a key warning are two different facts: they share the line
            // only as separate segments, never as "Live · needs an access key".
            note != null && freshness == Freshness.LIVE ->
                stringResource(R.string.freshness_live)
            note != null -> note
            freshness == Freshness.RECONNECTING -> {
                val seconds = NexusCadence.reconnectDelayMillis(reconnectAttempt) / 1000L
                stringResource(R.string.freshness_reconnecting_in, NexusText.count(seconds))
            }
            freshness == Freshness.UNKNOWN && confirmedAtMillis == null ->
                stringResource(R.string.freshness_no_saved_data)
            freshness == Freshness.UNKNOWN ->
                stringResource(R.string.freshness_showing_saved, age)
            freshness == Freshness.LIVE && youngEnoughToSkip ->
                stringResource(R.string.freshness_live)
            freshness == Freshness.LIVE ->
                stringResource(R.string.freshness_live_updated, age)
            else -> stringResource(R.string.freshness_updated, age)
        }
        Text(
            text = text,
            style = nexusTextStyle(NexusTypeRole.BODY),
            modifier = Modifier.weight(1f)
        )
        if (note != null && freshness == Freshness.LIVE) {
            // The note is its own fact, set apart from the liveness word.
            Text(
                text = note,
                style = nexusTextStyle(NexusTypeRole.LABEL).copy(color = NexusTextSecondary),
                modifier = Modifier.padding(start = NexusSpacing.innerGap)
            )
        }
        if (onRefresh != null && freshness != Freshness.LIVE) {
            TextButton(onClick = onRefresh) {
                Text(
                    text = stringResource(R.string.action_refresh),
                    color = NexusAccent,
                    fontSize = 13.sp
                )
            }
        }
    }
}

/**
 * A live clock that ticks on the device only while the block is live. When the
 * block goes stale it freezes and shows the time the value was confirmed, so the
 * row agrees with the freshness line instead of counting into a void.
 *
 * @param freshness the block's freshness; anything below RECENT freezes the clock
 * @param anchorSeconds elapsed match seconds as last confirmed by the source
 * @param anchorSetAtMillis when that value was received
 * @param running false for a paused clock (half time, technical pause)
 */
@Composable
fun rememberLiveClockText(
    freshness: Freshness,
    anchorSeconds: Int?,
    anchorSetAtMillis: Long,
    running: Boolean = true,
): String {
    val ticking = running && (freshness == Freshness.LIVE || freshness == Freshness.RECENT)
    var now by remember(anchorSetAtMillis) { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(ticking, anchorSetAtMillis) {
        if (!ticking) return@LaunchedEffect
        while (true) {
            delay(1000L)
            now = System.currentTimeMillis()
        }
    }
    if (anchorSeconds == null) return "—"
    if (!ticking) return clockLabel(anchorSetAtMillis)
    val elapsed = anchorSeconds + ((now - anchorSetAtMillis) / 1000L).toInt().coerceAtLeast(0)
    val minutes = elapsed / 60
    val seconds = elapsed % 60
    return if (minutes >= 60) {
        val hours = minutes / 60
        "%d:%02d:%02d".format(hours, minutes % 60, seconds)
    } else {
        "%d:%02d".format(minutes, seconds)
    }
}

/**
 * A countdown that ticks locally. The target is a timestamp, not a preformatted
 * string: a string built on a five-minute refresh is wrong for up to five
 * minutes on the one screen whose job is being current.
 */
@Composable
fun rememberCountdownText(targetMillis: Long?): String? {
    if (targetMillis == null) return null
    var now by remember(targetMillis) { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(targetMillis) {
        while (true) {
            delay(1000L)
            now = System.currentTimeMillis()
        }
    }
    val remaining = ((targetMillis - now) / 1000L).coerceAtLeast(0L)
    if (remaining <= 0L) return "starting now"
    val hours = remaining / 3600
    val minutes = (remaining % 3600) / 60
    return when {
        hours > 0 -> "${hours}h ${minutes}m"
        minutes > 0 -> "${minutes}m ${remaining % 60}s"
        else -> "${remaining}s"
    }
}

/** A single 400ms wash of accent behind a value that just changed. */
@Composable
fun NexusValueFlash(
    value: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val alpha = remember { Animatable(0f) }
    var previous by remember { mutableStateOf(value) }
    LaunchedEffect(value) {
        if (value != previous) {
            previous = value
            alpha.snapTo(0.12f)
            alpha.animateTo(0f, tween(durationMillis = 400))
        }
    }
    Box(
        modifier = modifier
            .background(NexusAccent.copy(alpha = alpha.value), RoundedCornerShape(4.dp))
            .padding(horizontal = 3.dp)
    ) {
        content()
    }
}

/** Grey blocks at the final geometry. Cold start only, and only for 3 seconds. */
@Composable
fun NexusSkeletonBar(width: Dp, height: Dp, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(width = width, height = height)
            .background(NexusTextTertiary.copy(alpha = 0.08f), RoundedCornerShape(4.dp))
    )
}

@Composable
fun NexusSkeletonRow(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = NexusSpacing.gutter, vertical = 18.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        NexusSkeletonBar(36.dp, 10.dp)
        Spacer(Modifier.width(16.dp))
        NexusSkeletonBar(120.dp, 10.dp)
        Spacer(Modifier.weight(1f))
        NexusSkeletonBar(24.dp, 10.dp)
    }
}

/** The live block's count and dot, kept in one place so the header cannot drift. */
@Composable
fun NexusLiveCount(count: Int, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(6.dp).background(NexusLive, CircleShape))
        Spacer(Modifier.width(6.dp))
        Text(
            // A count and its word are one string with a plural, not a number glued to
            // an English noun: "live 3" was the third leak of that shape.
            text = pluralStringResource(R.plurals.live_count, count, count),
            style = nexusTextStyle(NexusTypeRole.LABEL).copy(color = NexusTextPrimary)
        )
    }
}
