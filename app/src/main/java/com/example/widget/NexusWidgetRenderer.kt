package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R

/** Which of the two widget layouts is being drawn. */
enum class WidgetSize { SMALL, MEDIUM }

/**
 * Draws a widget from the stored snapshot. It never touches the network: the only
 * thing that refreshes data is the worker, so a draw is cheap and cannot hang the
 * launcher.
 */
object NexusWidgetRenderer {

    fun renderAll(context: Context) {
        val manager = AppWidgetManager.getInstance(context)
        val snapshot = WidgetSnapshotStore(context).load()
        render(
            context,
            manager,
            manager.getAppWidgetIds(ComponentName(context, NexusSmallWidgetProvider::class.java)),
            snapshot,
            WidgetSize.SMALL
        )
        render(
            context,
            manager,
            manager.getAppWidgetIds(ComponentName(context, NexusMediumWidgetProvider::class.java)),
            snapshot,
            WidgetSize.MEDIUM
        )
    }

    fun render(
        context: Context,
        manager: AppWidgetManager,
        appWidgetIds: IntArray,
        snapshot: WidgetSnapshot?,
        size: WidgetSize
    ) {
        if (appWidgetIds.isEmpty()) return
        val now = System.currentTimeMillis()
        // With no snapshot the widget still says something true: it has not loaded yet.
        val res = context.resources
        val content = snapshot?.toContent(now, res) ?: WidgetContent(
            heading = res.getString(R.string.widget_heading_app),
            title = "",
            game = "",
            timeLine = "",
            detail = "",
            note = res.getString(R.string.widget_note_loading),
            updatedLine = res.getString(R.string.freshness_never),
            isStale = true
        )
        appWidgetIds.forEach { id ->
            manager.updateAppWidget(id, buildViews(context, content, size))
        }
    }

    private fun buildViews(context: Context, content: WidgetContent, size: WidgetSize): RemoteViews {
        val layout = when (size) {
            WidgetSize.SMALL -> R.layout.widget_nexus_small
            WidgetSize.MEDIUM -> R.layout.widget_nexus_medium
        }
        val views = RemoteViews(context.packageName, layout)
        views.setTextViewText(R.id.widget_heading, content.heading)
        views.setTextViewText(R.id.widget_updated, content.updatedLine)

        val hasMatch = content.hasMatch
        views.setViewVisibility(R.id.widget_title, if (hasMatch) View.VISIBLE else View.GONE)
        views.setViewVisibility(R.id.widget_time, if (hasMatch) View.VISIBLE else View.GONE)
        views.setViewVisibility(R.id.widget_note, if (hasMatch) View.GONE else View.VISIBLE)
        if (hasMatch) {
            views.setTextViewText(R.id.widget_title, content.title)
            views.setTextViewText(R.id.widget_time, content.timeLine)
        } else {
            views.setTextViewText(R.id.widget_note, content.note)
        }

        if (size == WidgetSize.MEDIUM) {
            val hasDetail = hasMatch && (content.game.isNotBlank() || content.detail.isNotBlank())
            views.setViewVisibility(R.id.widget_detail, if (hasDetail) View.VISIBLE else View.GONE)
            if (hasDetail) {
                views.setTextViewText(
                    R.id.widget_detail,
                    listOf(content.game, content.detail).filter { it.isNotBlank() }
                        .joinToString(context.getString(R.string.meta_separator))
                )
            }
        }

        // A stale widget says so in a colour you cannot miss at a glance.
        views.setTextColor(R.id.widget_updated, if (content.isStale) STALE_COLOR else CALM_COLOR)
        views.setOnClickPendingIntent(R.id.widget_root, openApp(context))
        return views
    }

    private fun openApp(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java)
        return PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private val STALE_COLOR = 0xFFFFB300.toInt()
    private val CALM_COLOR = 0xFF94A3B8.toInt()
}
