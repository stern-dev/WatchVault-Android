package com.example.notifications

import android.content.Context
import android.util.Log
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.firestore.FirestoreInstanceProvider
import com.example.data.firestore.MediaRepository
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.tmdb.TmdbService
import com.example.model.MediaBucket
import com.example.widget.WidgetSnapshotStore
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

class ReleaseCheckWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val user = Firebase.auth.currentUser ?: return Result.success()
        val uid = user.uid

        val tmdbService = TmdbService()
        val db = FirestoreInstanceProvider.get(applicationContext)
        val mediaRepo = MediaRepository(db)
        val prefsRepo = UserPreferencesRepository(applicationContext)

        val items = mediaRepo.fetchMediaItemsOnce(uid).getOrElse { err ->
            Log.w(TAG, "Worker failed to fetch items", err)
            return Result.retry()
        }

        // Sync home widget snapshot even if TMDB check is skipped
        WidgetSnapshotStore.syncFromItemsAndRefresh(applicationContext, items)

        if (!tmdbService.isApiKeyConfigured()) return Result.success()

        val syncedPrefs = mediaRepo.fetchSyncedPreferencesOnce(uid)
        val releaseCheckTargets = items.filter { item ->
            item.bucket == MediaBucket.WAITING.value ||
                (item.bucket == MediaBucket.WATCHING.value && item.isReturningTvSeries())
        }

        if (syncedPrefs.autoCheckReleases && releaseCheckTargets.isNotEmpty()) {
            for (item in releaseCheckTargets) {
                val details = tmdbService.fetchFullDetails(
                    tmdbId = item.tmdbId,
                    mediaType = item.mediaType,
                    includeSpecials = syncedPrefs.includeSpecials
                ).getOrNull() ?: continue

                val isWaitingBucket = item.bucket == MediaBucket.WAITING.value
                val hasNew = if (!isWaitingBucket) {
                    false
                } else if (item.mediaType == "tv") {
                    val highestKnownSeason = item.regularSeasons().maxOfOrNull { it.seasonNumber }
                        ?: item.totalSeasons
                    val highestRemoteSeason = details.seasonsMap
                        .filter { it.seasonNumber > 0 && it.episodeCount > 0 }
                        .maxOfOrNull { it.seasonNumber } ?: details.totalSeasons
                    details.totalSeasons > item.totalSeasons || highestRemoteSeason > highestKnownSeason
                } else {
                    details.hasReleasedSequel ||
                        (!details.sequelInfo.isNullOrBlank() && details.sequelInfo != item.sequelInfo)
                }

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
            }
            mediaRepo.saveSyncedPreferences(
                userId = uid,
                sourceTags = syncedPrefs.sourceTags,
                customPlaylists = syncedPrefs.customPlaylists,
                includeSpecials = syncedPrefs.includeSpecials,
                autoCheckReleases = syncedPrefs.autoCheckReleases,
                markReleaseCheckNow = true
            )
        }

        // Background genre & runtime backfill for up to 5 older titles missing metadata
        val missingMeta = items.filter { it.genres.isEmpty() || it.runtimeMinutes <= 0 }.take(5)
        for (legacy in missingMeta) {
            val details = tmdbService.fetchFullDetails(
                tmdbId = legacy.tmdbId,
                mediaType = legacy.mediaType,
                includeSpecials = syncedPrefs.includeSpecials
            ).getOrNull() ?: continue
            if (details.genres.isNotEmpty() || details.runtimeMinutes > 0) {
                mediaRepo.updateGenresAndRuntime(
                    userId = uid,
                    itemId = legacy.id,
                    genres = if (legacy.genres.isEmpty()) details.genres else emptyList(),
                    runtimeMinutes = if (legacy.runtimeMinutes <= 0) details.runtimeMinutes else 0
                )
            }
        }

        val refreshedItems = mediaRepo.fetchMediaItemsOnce(uid).getOrElse { items }
        WidgetSnapshotStore.syncFromItemsAndRefresh(applicationContext, refreshedItems)

        val reminderHour = prefsRepo.reminderHour.first()
        val reminderMinute = prefsRepo.reminderMinute.first()
        val dayBeforeEnabled = prefsRepo.dayBeforeReminderEnabled.first()
        AirDateReminderScheduler.reconcileAll(
            context = applicationContext,
            items = refreshedItems,
            reminderHour = reminderHour,
            reminderMinute = reminderMinute,
            dayBeforeEnabled = dayBeforeEnabled
        )

        val notificationsEnabled = prefsRepo.releaseNotificationsEnabled.first()
        if (notificationsEnabled) {
            val alertItems = ReleaseNotificationHelper.findAlertableItems(refreshedItems)
            val signature = ReleaseNotificationHelper.buildReleaseSignature(refreshedItems)
            val lastSig = prefsRepo.lastNotifiedReleaseSignature.first()
            if (alertItems.isNotEmpty() && signature.isNotBlank() && signature != lastSig) {
                if (ReleaseNotificationHelper.notifyForReleases(applicationContext, alertItems)) {
                    prefsRepo.setLastNotifiedReleaseSignature(signature)
                }
            }
        }

        return Result.success()
    }

    companion object {
        private const val TAG = "ReleaseCheckWorker"
        private const val UNIQUE_WORK_NAME = "watchvault_periodic_release_check"

        fun schedulePeriodic(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val request = PeriodicWorkRequestBuilder<ReleaseCheckWorker>(
                12, TimeUnit.HOURS
            )
                .setConstraints(constraints)
                .build()

            WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }

        fun cancelPeriodic(context: Context) {
            WorkManager.getInstance(context.applicationContext).cancelUniqueWork(UNIQUE_WORK_NAME)
        }
    }
}
