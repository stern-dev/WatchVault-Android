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
import java.util.Calendar
import java.util.Date
import java.util.Locale

object ReleaseNotificationHelper {
    const val CHANNEL_ID = "watchvault_releases"
    const val EXTRA_OPEN_BUCKET = "open_bucket"
    const val EXTRA_OPEN_ITEM_ID = "open_item_id"
    private const val NOTIFICATION_ID_RELEASES = 4201
    private const val NOTIFICATION_ID_EXACT_BASE = 4300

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
            putExtra(EXTRA_OPEN_BUCKET, MediaBucket.WAITING.value)
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID_RELEASES,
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

    fun notifyExactAirDate(
        context: Context,
        item: MediaItem,
        airDateIso: String,
        isTest: Boolean = false,
        isDayBefore: Boolean = false
    ): Boolean {
        if (!hasNotificationPermission(context)) return false
        ensureChannel(context)

        val stageOffset = if (isDayBefore) 0x1000 else 0
        val notificationId = NOTIFICATION_ID_EXACT_BASE + stageOffset + (item.id.hashCode() and 0x0FFF)
        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_BUCKET, MediaBucket.WAITING.value)
            if (item.id.isNotBlank() && item.id != "test_preview") {
                putExtra(EXTRA_OPEN_ITEM_ID, item.id)
            }
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val titlePrefix = if (isTest) "Test Alert • " else ""
        val titleText = when {
            isDayBefore && item.mediaType == "tv" -> "${titlePrefix}Airing Tomorrow: ${item.title}"
            isDayBefore -> "${titlePrefix}Releasing Tomorrow: ${item.title}"
            item.mediaType == "tv" -> "${titlePrefix}Airing Today: ${item.title}"
            else -> "${titlePrefix}Releasing Today: ${item.title}"
        }

        val bodyText = buildString {
            val detail = item.sequelInfo?.takeIf { it.isNotBlank() }
                ?: when {
                    isDayBefore && item.mediaType == "tv" ->
                        "Heads up — a new episode / season airs tomorrow ($airDateIso)."
                    isDayBefore ->
                        "Heads up — upcoming sequel releases tomorrow ($airDateIso)."
                    item.mediaType == "tv" ->
                        "New episode / season drops today ($airDateIso)."
                    else ->
                        "Upcoming sequel drops today ($airDateIso)."
                }
            append(detail)
            if (!isDayBefore && item.isReturningTvSeries()) {
                append(" Next TMDB air date will auto-arm afterward.")
            }
            if (isTest) {
                append(" (Scheduled reminder verification)")
            }
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_vault_notification)
            .setContentTitle(titleText)
            .setContentText(bodyText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bodyText))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)
            .build()

        return try {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }

    fun formatTimeLabel(hour: Int, minute: Int): String {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
            set(Calendar.MINUTE, minute.coerceIn(0, 59))
        }
        return SimpleDateFormat("h:mm a", Locale.getDefault()).format(cal.time)
    }

    private fun todayIsoDate(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
}
