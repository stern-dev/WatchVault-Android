package com.example.notifications

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.data.firestore.FirestoreInstanceProvider
import com.example.data.firestore.MediaRepository
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.tmdb.TmdbService
import com.example.model.MediaBucket
import com.example.model.MediaItem
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.flow.first

class AirDateReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val itemId = inputData.getString(KEY_ITEM_ID)?.takeIf { it.isNotBlank() }
            ?: return Result.success()
        val scheduledDate = inputData.getString(KEY_SCHEDULED_DATE)?.takeIf { it.length >= 10 }?.take(10)
            ?: return Result.success()
        val stage = AirDateReminderScheduler.ReminderStage.fromKey(inputData.getString(KEY_STAGE))
        val isDayBefore = stage == AirDateReminderScheduler.ReminderStage.DAY_BEFORE
        val isTestVerification = inputData.getBoolean(KEY_IS_TEST_VERIFICATION, false)

        val user = Firebase.auth.currentUser
        if (isTestVerification) {
            val matchedItem = if (user != null) {
                val db = FirestoreInstanceProvider.get(applicationContext)
                val mediaRepo = MediaRepository(db)
                mediaRepo.fetchMediaItemsOnce(user.uid).getOrNull()?.firstOrNull { it.id == itemId }
            } else {
                null
            } ?: MediaItem(
                id = "test_preview",
                title = inputData.getString(KEY_TEST_TITLE)?.takeIf { it.isNotBlank() }
                    ?: "Sample Season Premiere",
                mediaType = inputData.getString(KEY_TEST_MEDIA_TYPE)?.takeIf { it.isNotBlank() }
                    ?: "tv",
                sequelInfo = "Scheduled push notification pipeline verified for $scheduledDate."
            )
            val posted = ReleaseNotificationHelper.notifyExactAirDate(
                context = applicationContext,
                item = matchedItem,
                airDateIso = scheduledDate,
                isTest = true
            )
            return if (posted) Result.success() else Result.failure()
        }

        val uid = user?.uid ?: return Result.success()

        val db = FirestoreInstanceProvider.get(applicationContext)
        val mediaRepo = MediaRepository(db)
        val prefsRepo = UserPreferencesRepository(applicationContext)
        val tmdbService = TmdbService()

        val items = mediaRepo.fetchMediaItemsOnce(uid).getOrElse { err ->
            Log.w(TAG, "Failed fetching items for reminder $itemId", err)
            return Result.retry()
        }

        val item = items.firstOrNull { it.id == itemId } ?: return Result.success()
        if (!item.airDateReminderEnabled || item.bucket == MediaBucket.WATCHED.value) {
            return Result.success()
        }

        if (isDayBefore && !prefsRepo.dayBeforeReminderEnabled.first()) {
            return Result.success()
        }

        val alreadyFiredDate = prefsRepo.getLastFiredAirDate(item.id, stage.key)
        if (alreadyFiredDate != scheduledDate) {
            val posted = ReleaseNotificationHelper.notifyExactAirDate(
                context = applicationContext,
                item = item,
                airDateIso = scheduledDate,
                isDayBefore = isDayBefore
            )
            if (posted) {
                prefsRepo.markAirDateFired(item.id, scheduledDate, stage.key)
            }
        }

        // Returning TV auto-follow runs on air day: look up TMDB's next episode air date and arm it automatically
        if (!isDayBefore && item.isReturningTvSeries() && tmdbService.isApiKeyConfigured()) {
            val syncedPrefs = mediaRepo.fetchSyncedPreferencesOnce(uid)
            val details = tmdbService.fetchFullDetails(
                tmdbId = item.tmdbId,
                mediaType = item.mediaType,
                includeSpecials = syncedPrefs.includeSpecials
            ).getOrNull()

            if (details != null) {
                val isWaitingBucket = item.bucket == MediaBucket.WAITING.value
                val highestKnownSeason = item.regularSeasons().maxOfOrNull { it.seasonNumber } ?: item.totalSeasons
                val highestRemoteSeason = details.seasonsMap
                    .filter { it.seasonNumber > 0 && it.episodeCount > 0 }
                    .maxOfOrNull { it.seasonNumber } ?: details.totalSeasons
                val hasNew = isWaitingBucket &&
                    (details.totalSeasons > item.totalSeasons || highestRemoteSeason > highestKnownSeason)

                mediaRepo.updateFromTmdbCheck(
                    userId = uid,
                    itemId = item.id,
                    title = details.title,
                    posterPath = details.posterPath,
                    releaseYear = details.releaseYear,
                    seasonsMap = details.seasonsMap,
                    totalSeasons = details.totalSeasons,
                    seriesStatus = details.seriesStatus,
                    collectionId = details.collectionId,
                    collectionName = details.collectionName,
                    sequelInfo = details.sequelInfo,
                    nextReleaseDate = details.nextReleaseDate,
                    hasNewUpdate = if (isWaitingBucket) (item.hasNewUpdate || hasNew) else item.hasNewUpdate,
                    runtimeMinutes = details.runtimeMinutes
                )

                val nextDate = details.nextReleaseDate?.takeIf { it.length >= 10 }?.take(10)
                if (nextDate != null && nextDate > scheduledDate) {
                    val hour = prefsRepo.reminderHour.first()
                    val minute = prefsRepo.reminderMinute.first()
                    val dayBeforeEnabled = prefsRepo.dayBeforeReminderEnabled.first()
                    val updatedItem = item.copy(
                        title = details.title,
                        seriesStatus = details.seriesStatus,
                        sequelInfo = details.sequelInfo,
                        nextReleaseDate = nextDate
                    )
                    AirDateReminderScheduler.scheduleForItem(
                        context = applicationContext,
                        item = updatedItem,
                        reminderHour = hour,
                        reminderMinute = minute,
                        dayBeforeEnabled = dayBeforeEnabled,
                        triggerIfDueOrPast = false
                    )
                }
            }
        }

        return Result.success()
    }

    companion object {
        private const val TAG = "AirDateReminderWorker"
        const val KEY_ITEM_ID = "item_id"
        const val KEY_SCHEDULED_DATE = "scheduled_date"
        const val KEY_STAGE = "reminder_stage"
        const val KEY_REMINDER_HOUR = "reminder_hour"
        const val KEY_REMINDER_MINUTE = "reminder_minute"
        const val KEY_IS_TEST_VERIFICATION = "is_test_verification"
        const val KEY_TEST_TITLE = "test_title"
        const val KEY_TEST_MEDIA_TYPE = "test_media_type"
    }
}
