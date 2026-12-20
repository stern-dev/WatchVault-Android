package com.example.notifications

import android.content.Context
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.example.model.MediaBucket
import com.example.model.MediaItem
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit

object AirDateReminderScheduler {

    fun uniqueWorkName(itemId: String): String {
        val safe = itemId.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        return "watchvault_airdate_$safe"
    }

    fun todayIso(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    fun parseTargetFireMillis(
        airDateIso: String?,
        hour: Int,
        minute: Int
    ): Long? {
        val raw = airDateIso?.takeIf { it.length >= 10 }?.take(10) ?: return null
        return try {
            val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
            val parsed = fmt.parse(raw) ?: return null
            val dayCal = Calendar.getInstance().apply {
                time = parsed
                set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
                set(Calendar.MINUTE, minute.coerceIn(0, 59))
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            dayCal.timeInMillis
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Schedules a local WorkManager notification for [item]'s exact [MediaItem.nextReleaseDate]
     * at [reminderHour]:[reminderMinute] local time.
     *
     * Returns true if a job was scheduled, false if cancelled/skipped (e.g. TBA or watched).
     */
    fun scheduleForItem(
        context: Context,
        item: MediaItem,
        reminderHour: Int,
        reminderMinute: Int,
        triggerIfDueOrPast: Boolean = false
    ): Boolean {
        if (!item.airDateReminderEnabled || item.bucket == MediaBucket.WATCHED.value) {
            cancelForItem(context, item.id)
            return false
        }

        val cleanDate = item.nextReleaseDate?.takeIf { it.length >= 10 }?.take(10)
        val targetMillis = parseTargetFireMillis(cleanDate, reminderHour, reminderMinute)
        if (cleanDate == null || targetMillis == null) {
            // Armed, but waiting for TMDB to publish a concrete release date
            cancelForItem(context, item.id)
            return false
        }

        val today = todayIso()
        val now = System.currentTimeMillis()
        val delayMillis = when {
            cleanDate > today -> (targetMillis - now).coerceAtLeast(1_000L)
            cleanDate == today -> {
                if (targetMillis > now) targetMillis - now else 0L
            }
            triggerIfDueOrPast -> 0L
            else -> {
                // Past release date during passive reconciliation; don't re-spam old dates
                cancelForItem(context, item.id)
                return false
            }
        }

        val input = Data.Builder()
            .putString(AirDateReminderWorker.KEY_ITEM_ID, item.id)
            .putString(AirDateReminderWorker.KEY_SCHEDULED_DATE, cleanDate)
            .putInt(AirDateReminderWorker.KEY_REMINDER_HOUR, reminderHour)
            .putInt(AirDateReminderWorker.KEY_REMINDER_MINUTE, reminderMinute)
            .build()

        val request = OneTimeWorkRequestBuilder<AirDateReminderWorker>()
            .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
            .setInputData(input)
            .addTag(TAG_AIR_DATE_WORK)
            .build()

        WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
            uniqueWorkName(item.id),
            ExistingWorkPolicy.REPLACE,
            request
        )
        return true
    }

    /**
     * Enqueues a 1-second delayed WorkManager job through [AirDateReminderWorker] to verify
     * that scheduled air-day push notifications fire cleanly without mutating Firestore state.
     */
    fun enqueueTestAirDateReminder(
        context: Context,
        sampleItem: MediaItem?
    ): UUID {
        val scheduledDate = sampleItem?.nextReleaseDate?.takeIf { it.length >= 10 }?.take(10)
            ?: todayIso()
        val input = Data.Builder()
            .putString(AirDateReminderWorker.KEY_ITEM_ID, sampleItem?.id ?: "test_preview")
            .putString(AirDateReminderWorker.KEY_SCHEDULED_DATE, scheduledDate)
            .putBoolean(AirDateReminderWorker.KEY_IS_TEST_VERIFICATION, true)
            .putString(AirDateReminderWorker.KEY_TEST_TITLE, sampleItem?.title ?: "Sample Season Premiere")
            .putString(AirDateReminderWorker.KEY_TEST_MEDIA_TYPE, sampleItem?.mediaType ?: "tv")
            .build()

        val request = OneTimeWorkRequestBuilder<AirDateReminderWorker>()
            .setInitialDelay(1, TimeUnit.SECONDS)
            .setInputData(input)
            .addTag(TAG_AIR_DATE_TEST_WORK)
            .build()

        WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
            UNIQUE_TEST_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request
        )
        return request.id
    }

    fun cancelForItem(context: Context, itemId: String) {
        if (itemId.isBlank()) return
        WorkManager.getInstance(context.applicationContext).cancelUniqueWork(uniqueWorkName(itemId))
    }

    fun reconcileAll(
        context: Context,
        items: List<MediaItem>,
        reminderHour: Int,
        reminderMinute: Int
    ) {
        for (item in items) {
            if (item.airDateReminderEnabled && item.bucket != MediaBucket.WATCHED.value) {
                scheduleForItem(
                    context = context,
                    item = item,
                    reminderHour = reminderHour,
                    reminderMinute = reminderMinute,
                    triggerIfDueOrPast = false
                )
            } else {
                cancelForItem(context, item.id)
            }
        }
    }

    private const val TAG_AIR_DATE_WORK = "watchvault_airdate_reminders"
    private const val TAG_AIR_DATE_TEST_WORK = "watchvault_airdate_test"
    private const val UNIQUE_TEST_WORK_NAME = "watchvault_airdate_test_verification"
}
