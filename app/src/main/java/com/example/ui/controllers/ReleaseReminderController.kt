package com.example.ui.controllers

import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.example.data.firestore.MediaRepository
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.tmdb.TmdbService
import com.example.model.MediaBucket
import com.example.model.MediaItem
import com.example.model.SyncedPreferences
import com.example.notifications.AirDateReminderScheduler
import com.example.notifications.ReleaseCheckWorker
import com.example.notifications.ReleaseNotificationHelper
import com.example.ui.VaultEvent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Manages TMDB release update checks, air-date WorkManager reminders, reminder timing
 * preferences, and push notification test flows.
 */
class ReleaseReminderController(
    private val scope: CoroutineScope,
    private val mediaRepository: MediaRepository,
    private val tmdbService: TmdbService,
    private val preferencesRepository: UserPreferencesRepository,
    private val currentUserId: String,
    private val getCurrentItems: () -> List<MediaItem>,
    private val getSyncedPreferences: () -> SyncedPreferences,
    private val getIncludeSpecials: () -> Boolean,
    private val getReleaseNotificationsEnabled: () -> Boolean,
    private val getReminderHour: () -> Int,
    private val getReminderMinute: () -> Int,
    private val getDayBeforeReminderEnabled: () -> Boolean,
    private val emitEvent: suspend (VaultEvent) -> Unit
) {
    private val _isCheckingReleases = MutableStateFlow(false)
    val isCheckingReleases: StateFlow<Boolean> = _isCheckingReleases.asStateFlow()

    private val _isTestingAirDateReminder = MutableStateFlow(false)
    val isTestingAirDateReminder: StateFlow<Boolean> = _isTestingAirDateReminder.asStateFlow()

    private val _airDateTestStatus = MutableStateFlow<String?>(null)
    val airDateTestStatus: StateFlow<String?> = _airDateTestStatus.asStateFlow()

    fun toggleAirDateReminder(item: MediaItem) {
        val newEnabled = !item.airDateReminderEnabled
        scope.launch {
            mediaRepository.setAirDateReminder(currentUserId, item.id, newEnabled)
                .onSuccess {
                    val appCtx = preferencesRepository.appContext
                    if (newEnabled) {
                        ReleaseNotificationHelper.ensureChannel(appCtx)
                        val hour = getReminderHour()
                        val minute = getReminderMinute()
                        val dayBefore = getDayBeforeReminderEnabled()
                        val scheduled = AirDateReminderScheduler.scheduleForItem(
                            context = appCtx,
                            item = item.copy(airDateReminderEnabled = true),
                            reminderHour = hour,
                            reminderMinute = minute,
                            dayBeforeEnabled = dayBefore,
                            triggerIfDueOrPast = true
                        )
                        val timeLabel = ReleaseNotificationHelper.formatTimeLabel(hour, minute)
                        val datePart = item.nextReleaseDate?.takeIf { it.length >= 10 }?.take(10)
                        val stageSuffix = if (dayBefore) " (plus 1-day-before alert)" else ""
                        val msg = if (scheduled && datePart != null) {
                            "Reminder set for ${item.title} on $datePart at $timeLabel$stageSuffix"
                        } else {
                            "Reminder armed for ${item.title} — will notify when TMDB sets a date"
                        }
                        emitEvent(VaultEvent.Message(msg))
                    } else {
                        AirDateReminderScheduler.cancelForItem(appCtx, item.id)
                        preferencesRepository.clearAirDateFired(item.id)
                        emitEvent(VaultEvent.Message("Release reminder off for \"${item.title}\""))
                    }
                }
                .onFailure { err ->
                    emitEvent(VaultEvent.Message(err.localizedMessage ?: "Failed to update reminder"))
                }
        }
    }

    fun setReminderTime(hour: Int, minute: Int) {
        val cleanHour = hour.coerceIn(0, 23)
        val cleanMinute = minute.coerceIn(0, 59)
        scope.launch {
            preferencesRepository.setReminderTime(cleanHour, cleanMinute)
            AirDateReminderScheduler.reconcileAll(
                context = preferencesRepository.appContext,
                items = getCurrentItems(),
                reminderHour = cleanHour,
                reminderMinute = cleanMinute,
                dayBeforeEnabled = getDayBeforeReminderEnabled()
            )
            val label = ReleaseNotificationHelper.formatTimeLabel(cleanHour, cleanMinute)
            emitEvent(VaultEvent.Message("Air-day alerts scheduled for $label"))
        }
    }

    fun setDayBeforeReminderEnabled(enabled: Boolean) {
        scope.launch {
            preferencesRepository.setDayBeforeReminderEnabled(enabled)
            AirDateReminderScheduler.reconcileAll(
                context = preferencesRepository.appContext,
                items = getCurrentItems(),
                reminderHour = getReminderHour(),
                reminderMinute = getReminderMinute(),
                dayBeforeEnabled = enabled
            )
            val msg = if (enabled) {
                "1-day-before alerts enabled for all armed shows"
            } else {
                "1-day-before alerts turned off (air-day alerts kept)"
            }
            emitEvent(VaultEvent.Message(msg))
        }
    }

    fun bulkArmRemindersForDatedItems(candidates: List<MediaItem>) {
        val today = AirDateReminderScheduler.todayIso()
        val toArm = candidates.filter { item ->
            !item.airDateReminderEnabled &&
                item.bucket != MediaBucket.WATCHED.value &&
                item.nextReleaseDate?.takeIf { it.length >= 10 }?.take(10)?.let { it >= today } == true
        }
        if (toArm.isEmpty()) {
            scope.launch {
                emitEvent(VaultEvent.Message("All upcoming dated titles are already armed."))
            }
            return
        }
        scope.launch {
            val appCtx = preferencesRepository.appContext
            ReleaseNotificationHelper.ensureChannel(appCtx)
            val hour = getReminderHour()
            val minute = getReminderMinute()
            val dayBefore = getDayBeforeReminderEnabled()
            var armedCount = 0
            toArm.forEach { item ->
                mediaRepository.setAirDateReminder(currentUserId, item.id, true)
                    .onSuccess {
                        armedCount++
                        AirDateReminderScheduler.scheduleForItem(
                            context = appCtx,
                            item = item.copy(airDateReminderEnabled = true),
                            reminderHour = hour,
                            reminderMinute = minute,
                            dayBeforeEnabled = dayBefore,
                            triggerIfDueOrPast = true
                        )
                    }
            }
            val msg = if (armedCount > 0) {
                val suffix = if (dayBefore) " with 1-day-before alerts" else ""
                "Armed reminders for $armedCount upcoming title(s)$suffix"
            } else {
                "Could not arm reminders right now"
            }
            emitEvent(VaultEvent.Message(msg))
        }
    }

    fun checkWaitingForNewReleases(
        targetItems: List<MediaItem>,
        isAutomatic: Boolean = false
    ) {
        if (_isCheckingReleases.value) return
        if (!tmdbService.isApiKeyConfigured()) {
            if (!isAutomatic) {
                scope.launch {
                    emitEvent(VaultEvent.Message("Set TMDB_PROXY_BASE_URL or TMDB_API_KEY in Secrets to check releases"))
                }
            }
            return
        }
        val distinctTargets = targetItems.distinctBy { it.id }
        if (distinctTargets.isEmpty()) {
            if (!isAutomatic) {
                scope.launch {
                    emitEvent(VaultEvent.Message("No Waiting or Returning titles to check"))
                }
            }
            return
        }
        scope.launch {
            _isCheckingReleases.value = true
            var newReleaseCount = 0
            try {
                for (item in distinctTargets) {
                    val result = tmdbService.fetchFullDetails(
                        tmdbId = item.tmdbId,
                        mediaType = item.mediaType,
                        includeSpecials = getIncludeSpecials()
                    )
                    val details = result.getOrNull() ?: continue
                    val isWaitingBucket = item.bucket == MediaBucket.WAITING.value
                    val hasNew = if (!isWaitingBucket) {
                        false
                    } else if (item.mediaType == "tv") {
                        val highestKnownSeason = item.regularSeasons().maxOfOrNull { it.seasonNumber } ?: item.totalSeasons
                        val highestRemoteSeason = details.seasonsMap
                            .filter { it.seasonNumber > 0 && it.episodeCount > 0 }
                            .maxOfOrNull { it.seasonNumber } ?: details.totalSeasons
                        details.totalSeasons > item.totalSeasons || highestRemoteSeason > highestKnownSeason
                    } else {
                        details.hasReleasedSequel ||
                            (!details.sequelInfo.isNullOrBlank() && details.sequelInfo != item.sequelInfo)
                    }
                    val finalFlag = if (isWaitingBucket) (item.hasNewUpdate || hasNew) else item.hasNewUpdate
                    if (hasNew) newReleaseCount++
                    mediaRepository.updateFromTmdbCheck(
                        userId = currentUserId,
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
                        hasNewUpdate = finalFlag,
                        runtimeMinutes = details.runtimeMinutes
                    )
                }

                val prefs = getSyncedPreferences()
                mediaRepository.saveSyncedPreferences(
                    userId = currentUserId,
                    sourceTags = prefs.sourceTags,
                    customPlaylists = prefs.customPlaylists,
                    includeSpecials = prefs.includeSpecials,
                    autoCheckReleases = prefs.autoCheckReleases,
                    markReleaseCheckNow = true
                )

                if (getReleaseNotificationsEnabled()) {
                    val refreshed = mediaRepository.fetchMediaItemsOnce(currentUserId).getOrElse { getCurrentItems() }
                    val alerts = ReleaseNotificationHelper.findAlertableItems(refreshed)
                    if (alerts.isNotEmpty()) {
                        val sig = ReleaseNotificationHelper.buildReleaseSignature(refreshed)
                        if (ReleaseNotificationHelper.notifyForReleases(preferencesRepository.appContext, alerts) && sig.isNotBlank()) {
                            preferencesRepository.setLastNotifiedReleaseSignature(sig)
                        }
                    }
                }

                if (isAutomatic) {
                    if (newReleaseCount > 0) {
                        emitEvent(
                            VaultEvent.Message("New release alert: $newReleaseCount show/sequel update(s) in Waiting!")
                        )
                    }
                } else {
                    val msg = if (newReleaseCount > 0) {
                        "Checked ${distinctTargets.size} titles • $newReleaseCount new release(s) found!"
                    } else {
                        "Checked ${distinctTargets.size} titles • All up to date"
                    }
                    emitEvent(VaultEvent.Message(msg))
                }
            } finally {
                _isCheckingReleases.value = false
            }
        }
    }

    fun setReleaseNotificationsEnabled(enabled: Boolean) {
        scope.launch {
            preferencesRepository.setReleaseNotificationsEnabled(enabled)
            val appCtx = preferencesRepository.appContext
            if (enabled) {
                ReleaseNotificationHelper.ensureChannel(appCtx)
                ReleaseCheckWorker.schedulePeriodic(appCtx)
                val alertItems = ReleaseNotificationHelper.findAlertableItems(getCurrentItems())
                if (alertItems.isNotEmpty()) {
                    val sig = ReleaseNotificationHelper.buildReleaseSignature(getCurrentItems())
                    if (ReleaseNotificationHelper.notifyForReleases(appCtx, alertItems) && sig.isNotBlank()) {
                        preferencesRepository.setLastNotifiedReleaseSignature(sig)
                    }
                }
                emitEvent(VaultEvent.Message("Release notifications enabled"))
            } else {
                emitEvent(VaultEvent.Message("Release notifications paused"))
            }
        }
    }

    fun sendTestReleaseNotification() {
        scope.launch {
            val appCtx = preferencesRepository.appContext
            val waitingAlerts = ReleaseNotificationHelper.findAlertableItems(getCurrentItems())
            val sampleTargets = waitingAlerts.ifEmpty {
                getCurrentItems().filter { it.bucket == MediaBucket.WAITING.value }.take(1)
            }.ifEmpty {
                getCurrentItems().take(1)
            }
            if (sampleTargets.isEmpty()) {
                emitEvent(VaultEvent.Message("Add a title to your vault first to preview alerts"))
                return@launch
            }
            val posted = ReleaseNotificationHelper.notifyForReleases(appCtx, sampleTargets)
            emitEvent(
                VaultEvent.Message(
                    if (posted) "Release alert sent to notification shade" else "Grant notification permission first"
                )
            )
        }
    }

    fun sendTestAirDateReminder() {
        if (_isTestingAirDateReminder.value) return
        scope.launch {
            val appCtx = preferencesRepository.appContext
            ReleaseNotificationHelper.ensureChannel(appCtx)

            val all = getCurrentItems()
            val sampleItem = all
                .filter { it.airDateReminderEnabled && it.bucket != MediaBucket.WATCHED.value }
                .sortedBy { it.nextReleaseDate ?: "9999-12-31" }
                .firstOrNull()
                ?: all.firstOrNull {
                    it.bucket == MediaBucket.WAITING.value ||
                        (it.bucket == MediaBucket.WATCHING.value && it.isReturningTvSeries())
                }
                ?: all.firstOrNull()

            val targetTitle = sampleItem?.title ?: "Sample Season Premiere"
            _isTestingAirDateReminder.value = true
            _airDateTestStatus.value = "Scheduling WorkManager check for \"$targetTitle\"…"

            try {
                val workId = AirDateReminderScheduler.enqueueTestAirDateReminder(appCtx, sampleItem)
                val finalInfo = WorkManager.getInstance(appCtx)
                    .getWorkInfoByIdFlow(workId)
                    .collect { info ->
                        if (info != null && info.state.isFinished) {
                            val resultMsg = if (info.state == WorkInfo.State.SUCCEEDED) {
                                "Verified: Air-day push reminder delivered for \"$targetTitle\""
                            } else {
                                "Test failed: enable notifications for WatchVault in Android Settings"
                            }
                            _airDateTestStatus.value = resultMsg
                            _isTestingAirDateReminder.value = false
                            emitEvent(VaultEvent.Message(resultMsg))
                            throw CancellationException("Work finished")
                        }
                    }
                @Suppress("UNUSED_VARIABLE")
                val done = finalInfo
            } catch (_: CancellationException) {
                // Normal completion exit from WorkInfo flow collection
            } catch (e: Exception) {
                _airDateTestStatus.value = e.localizedMessage ?: "Failed to schedule test reminder"
                _isTestingAirDateReminder.value = false
            }
        }
    }
}
