package com.example.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.model.MediaBucket
import com.example.model.MediaItem
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ReleaseNotificationHelper {
    const val CHANNEL_ID = "watchvault_releases"
    private const val NOTIFICATION_ID_RELEASES = 4201

    fun hasNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return

        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.notification_channel_releases_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = context.getString(R.string.notification_channel_releases_desc)
            enableLights(true)
        }
        manager.createNotificationChannel(channel)
    }

    fun buildReleaseSignature(waitingItems: List<MediaItem>): String {
        val today = todayIsoDate()
        val alerts = findAlertableItems(waitingItems, today)
        if (alerts.isEmpty()) return ""
        return alerts.joinToString("|") { "${it.id}:${it.hasNewUpdate}:${it.nextReleaseDate.orEmpty()}" }
    }

    fun findAlertableItems(
        waitingItems: List<MediaItem>,
        todayIso: String = todayIsoDate()
    ): List<MediaItem> {
        return waitingItems
            .filter { it.bucket == MediaBucket.WAITING.value }
            .filter { item ->
                val dueTodayOrPast = item.nextReleaseDate
                    ?.takeIf { it.length >= 10 }
                    ?.take(10)
                    ?.let { it <= todayIso } == true
                item.hasNewUpdate || dueTodayOrPast
            }
            .sortedBy { it.title.lowercase(Locale.US) }
    }

    fun notifyForReleases(
        context: Context,
        alertItems: List<MediaItem>
    ): Boolean {
        if (alertItems.isEmpty()) return false
        if (!hasNotificationPermission(context)) return false

        ensureChannel(context)

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val titleText = if (alertItems.size == 1) {
            "New Release: ${alertItems.first().title}"
        } else {
            "${alertItems.size} Waiting Releases Ready"
        }

        val bodyText = if (alertItems.size == 1) {
            val item = alertItems.first()
            item.releaseCountdownLabel()
                ?: item.sequelInfo?.takeIf { it.isNotBlank() }
                ?: "A new season or sequel is now available in Waiting."
        } else {
            val preview = alertItems.take(3).joinToString(", ") { it.title }
            val extra = if (alertItems.size > 3) " +${alertItems.size - 3} more" else ""
            "$preview$extra ready in your Waiting tab."
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_vault_notification)
            .setContentTitle(titleText)
            .setContentText(bodyText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bodyText))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)
            .build()

        return try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_RELEASES, notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }

    private fun todayIsoDate(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
}
