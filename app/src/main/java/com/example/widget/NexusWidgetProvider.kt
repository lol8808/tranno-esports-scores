package com.example.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context

/**
 * The 2x2 widget.
 *
 * The draw itself is a prefs read plus a RemoteViews update, so it is cheap and safe
 * on the main thread. The fetch behind it is not, so it runs through goAsync and
 * finishes the receiver's pending result when it is done.
 */
class NexusSmallWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        NexusWidgetRenderer.render(
            context,
            appWidgetManager,
            appWidgetIds,
            WidgetSnapshotStore(context).load(),
            WidgetSize.SMALL
        )
        val pending = goAsync()
        WidgetRefresh.runForReceiver(context) { runCatching { pending.finish() } }
    }

    override fun onEnabled(context: Context) {
        // Runs the first time a widget is added, whether or not the app was ever opened.
        val pending = goAsync()
        WidgetRefresh.runForReceiver(context) { runCatching { pending.finish() } }
    }
}

/** The 4x2 widget: same data, one more line for the game and the tournament. */
class NexusMediumWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        NexusWidgetRenderer.render(
            context,
            appWidgetManager,
            appWidgetIds,
            WidgetSnapshotStore(context).load(),
            WidgetSize.MEDIUM
        )
        val pending = goAsync()
        WidgetRefresh.runForReceiver(context) { runCatching { pending.finish() } }
    }

    override fun onEnabled(context: Context) {
        val pending = goAsync()
        WidgetRefresh.runForReceiver(context) { runCatching { pending.finish() } }
    }
}
