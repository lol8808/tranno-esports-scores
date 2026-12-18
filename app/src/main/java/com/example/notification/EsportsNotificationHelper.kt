package com.example.notification

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.MainActivity
import com.example.model.Match
import java.util.concurrent.atomic.AtomicInteger
import com.example.R

object EsportsNotificationHelper {
    private val nextNotificationId = AtomicInteger(System.currentTimeMillis().toInt())

    const val CHANNEL_ID = "esports_live_matches"
    // The channel name and description are what the user sees in system settings, so
    // they are resources like every other sentence in the app.
    private fun channelName(context: Context): String = context.getString(R.string.notification_channel_name)
    private fun channelDescription(context: Context): String =
        context.getString(R.string.notification_channel_description)

    fun createNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val importance = NotificationManager.IMPORTANCE_HIGH
            val channel = NotificationChannel(CHANNEL_ID, channelName(context), importance).apply {
                description = channelDescription(context)
                enableLights(true)
                enableVibration(true)
            }
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            notificationManager?.createNotificationChannel(channel)
        }
    }

    const val NEXUS_LIVE_COLOR_INT: Int = 0xFFFF2A55.toInt()
    const val NEXUS_CLUTCH_COLOR_INT: Int = 0xFFD946EF.toInt()
    const val NEXUS_FOLLOW_COLOR_INT: Int = 0xFFFFB800.toInt()

    /** True when a notification posted now would actually reach the user. */
    fun canPostNotifications(context: Context): Boolean {
        val notificationManager = NotificationManagerCompat.from(context)
        if (!notificationManager.areNotificationsEnabled()) return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            createNotificationChannel(context)
            val channel = context.getSystemService(NotificationManager::class.java)?.getNotificationChannel(CHANNEL_ID)
            if (channel != null && channel.importance == NotificationManager.IMPORTANCE_NONE) return false
        }
        return true
    }

    fun sendMatchAlert(
        context: Context,
        title: String,
        message: String,
        matchId: String? = null,
        subText: String? = "Tranno",
        accentColor: Int? = null
    ): Boolean {
        if (!canPostNotifications(context)) return false
        val notificationManager = NotificationManagerCompat.from(context)
        val notificationId = nextNotificationId.getAndIncrement()
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(MainActivity.EXTRA_MATCH_ID, matchId)
        }

        val pendingIntentFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            intent,
            pendingIntentFlags
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setSubText(subText)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_EVENT)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)

        if (accentColor != null) {
            builder.setColor(accentColor)
        }

        val dismissIntent = PendingIntent.getBroadcast(
            context,
            notificationId,
            Intent(context, NotificationDismissReceiver::class.java).apply {
                action = NotificationDismissReceiver.ACTION_DISMISS
                data = Uri.parse("nexus-dismiss://notification/$notificationId")
                putExtra(NotificationDismissReceiver.EXTRA_NOTIFICATION_ID, notificationId)
            },
            pendingIntentFlags
        )
        builder.addAction(0, "Dismiss", dismissIntent)

        val notification = builder.build()

        return try {
            notificationManager.notify(notificationId, notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }

    fun sendFollowedEntityAlert(
        context: Context,
        entityName: String,
        title: String,
        message: String,
        matchId: String? = null
    ): Boolean {
        val formattedTitle = "⭐ FAVORITE ALERT: $title"
        val subText = "Followed: $entityName"
        return sendMatchAlert(
            context = context,
            title = formattedTitle,
            message = message,
            matchId = matchId,
            subText = subText,
            accentColor = NEXUS_FOLLOW_COLOR_INT
        )
    }

}
