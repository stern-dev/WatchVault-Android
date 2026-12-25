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

    enum class ReminderStage(val key: String) {
        AIR_DAY("air_day"),
        DAY_BEFORE("day_before");

        companion object {
            fun fromKey(raw: String?): ReminderStage =
                if (raw == DAY_BEFORE.key) DAY_BEFORE else AIR_DAY
        }
    }

    fun uniqueWorkName(itemId: String, stage: ReminderStage = ReminderStage.AIR_DAY): String {
        val safe = itemId.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        return when (stage) {
            ReminderStage.AIR_DAY -> "watchvault_airdate_$safe"
            ReminderStage.DAY_BEFORE -> "watchvault_airdate_eve_$safe"
        }
    }

    fun todayIso(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    fun dayBeforeIso(airDateIso: String?): String? {
        val raw = airDateIso?.takeIf { it.length >= 10 }?.take(10) ?: return null
        return try {
            val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
            val parsed = fmt.parse(raw) ?: return null
            val cal = Calendar.getInstance().apply {
                time = parsed
                add(Calendar.DAY_OF_YEAR, -1)
            }
            fmt.format(cal.time)
        } catch (_: Exception) {
            null
        }
    }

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
     * Pure delay calculator for either the [ReminderStage.AIR_DAY] alert or the
     * [ReminderStage.DAY_BEFORE] advance alert.
     *
     * Returns null when the stage should be skipped/cancelled (invalid date or missed window).
     */
    fun computeStageTriggerDelayMillis(
        airDateIso: String?,
        todayIso: String,
        nowMillis: Long,
        hour: Int,
        minute: Int,
        stage: ReminderStage,
        triggerIfDueOrPast: Boolean
    ): Long? {
        val cleanAirDate = airDateIso?.takeIf { it.length >= 10 }?.take(10) ?: return null
        val fireDateIso = when (stage) {
            ReminderStage.AIR_DAY -> cleanAirDate
            ReminderStage.DAY_BEFORE -> dayBeforeIso(cleanAirDate) ?: return null
        }
        val targetMillis = parseTargetFireMillis(fireDateIso, hour, minute) ?: return null

        return when {
            fireDateIso > todayIso -> (targetMillis - nowMillis).coerceAtLeast(1_000L)
            fireDateIso == todayIso -> {
                if (targetMillis > nowMillis) {
                    targetMillis - nowMillis
                } else if (stage == ReminderStage.AIR_DAY) {
                    0L
                } else {
                    // Only fire a same-day eve alert if the air date is still in the future
                    if (cleanAirDate > todayIso) 0L else null
                }
            }
            stage == ReminderStage.AIR_DAY && triggerIfDueOrPast -> 0L
            else -> null
        }
    }

    /**
     * Schedules local WorkManager notifications for [item]'s exact [MediaItem.nextReleaseDate]
     * at [reminderHour]:[reminderMinute] local time, plus an optional 1-day-before alert.
     *
     * Returns true if at least one job (air day or day-before) was scheduled.
     */
    fun scheduleForItem(
        context: Context,
        item: MediaItem,
        reminderHour: Int,
        reminderMinute: Int,
        dayBeforeEnabled: Boolean = false,
        triggerIfDueOrPast: Boolean = false
    ): Boolean {
        if (!item.airDateReminderEnabled || item.bucket == MediaBucket.WATCHED.value) {
            cancelForItem(context, item.id)
            return false
        }

        val cleanDate = item.nextReleaseDate?.takeIf { it.length >= 10 }?.take(10)
        if (cleanDate == null || parseTargetFireMillis(cleanDate, reminderHour, reminderMinute) == null) {
            cancelForItem(context, item.id)
            return false
        }

        val today = todayIso()
        val now = System.currentTimeMillis()
        val workManager = WorkManager.getInstance(context.applicationContext)

        val airDayDelay = computeStageTriggerDelayMillis(
            airDateIso = cleanDate,
            todayIso = today,
            nowMillis = now,
            hour = reminderHour,
            minute = reminderMinute,
            stage = ReminderStage.AIR_DAY,
            triggerIfDueOrPast = triggerIfDueOrPast
        )
        val airDayScheduled = if (airDayDelay != null) {
            enqueueStageWork(
                workManager = workManager,
                itemId = item.id,
                airDateIso = cleanDate,
                reminderHour = reminderHour,
                reminderMinute = reminderMinute,
                stage = ReminderStage.AIR_DAY,
                delayMillis = airDayDelay
            )
            true
        } else {
            workManager.cancelUniqueWork(uniqueWorkName(item.id, ReminderStage.AIR_DAY))
            false
        }

        val dayBeforeDelay = if (dayBeforeEnabled) {
            computeStageTriggerDelayMillis(
                airDateIso = cleanDate,
                todayIso = today,
                nowMillis = now,
                hour = reminderHour,
                minute = reminderMinute,
                stage = ReminderStage.DAY_BEFORE,
                triggerIfDueOrPast = false
            )
        } else null

        val dayBeforeScheduled = if (dayBeforeDelay != null) {
            enqueueStageWork(
                workManager = workManager,
                itemId = item.id,
                airDateIso = cleanDate,
                reminderHour = reminderHour,
                reminderMinute = reminderMinute,
                stage = ReminderStage.DAY_BEFORE,
                delayMillis = dayBeforeDelay
            )
            true
        } else {
            workManager.cancelUniqueWork(uniqueWorkName(item.id, ReminderStage.DAY_BEFORE))
            false
        }

        return airDayScheduled || dayBeforeScheduled
    }

    private fun enqueueStageWork(
        workManager: WorkManager,
        itemId: String,
        airDateIso: String,
        reminderHour: Int,
        reminderMinute: Int,
        stage: ReminderStage,
        delayMillis: Long
    ) {
        val input = Data.Builder()
            .putString(AirDateReminderWorker.KEY_ITEM_ID, itemId)
            .putString(AirDateReminderWorker.KEY_SCHEDULED_DATE, airDateIso)
            .putString(AirDateReminderWorker.KEY_STAGE, stage.key)
            .putInt(AirDateReminderWorker.KEY_REMINDER_HOUR, reminderHour)
            .putInt(AirDateReminderWorker.KEY_REMINDER_MINUTE, reminderMinute)
            .build()

        val request = OneTimeWorkRequestBuilder<AirDateReminderWorker>()
            .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
            .setInputData(input)
            .addTag(TAG_AIR_DATE_WORK)
            .build()

        workManager.enqueueUniqueWork(
            uniqueWorkName(itemId, stage),
            ExistingWorkPolicy.REPLACE,
            request
        )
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
            .putString(AirDateReminderWorker.KEY_STAGE, ReminderStage.AIR_DAY.key)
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
        val wm = WorkManager.getInstance(context.applicationContext)
        wm.cancelUniqueWork(uniqueWorkName(itemId, ReminderStage.AIR_DAY))
        wm.cancelUniqueWork(uniqueWorkName(itemId, ReminderStage.DAY_BEFORE))
    }

    fun cancelAllReminders(context: Context) {
        val wm = WorkManager.getInstance(context.applicationContext)
        wm.cancelAllWorkByTag(TAG_AIR_DATE_WORK)
        wm.cancelAllWorkByTag(TAG_AIR_DATE_TEST_WORK)
    }

    fun reconcileAll(
        context: Context,
        items: List<MediaItem>,
        reminderHour: Int,
        reminderMinute: Int,
        dayBeforeEnabled: Boolean = false
    ) {
        for (item in items) {
            if (item.airDateReminderEnabled && item.bucket != MediaBucket.WATCHED.value) {
                scheduleForItem(
                    context = context,
                    item = item,
                    reminderHour = reminderHour,
                    reminderMinute = reminderMinute,
                    dayBeforeEnabled = dayBeforeEnabled,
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
