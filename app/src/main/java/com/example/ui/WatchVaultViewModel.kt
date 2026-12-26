package com.example.ui

import android.content.Intent
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.AiPickMood
import com.example.data.ai.AiRecommendationService
import com.example.data.backup.CloudBackupWorker
import com.example.data.backup.DriveBackupService
import com.example.data.backup.DriveSnapshotSummary
import com.example.data.firestore.MediaRepository
import com.example.data.preferences.PinLockoutState
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.tmdb.TmdbBrowseGenre
import com.example.data.tmdb.TmdbBrowseMediaFilter
import com.example.data.tmdb.TmdbFranchisePart
import com.example.data.tmdb.TmdbResolvedDetails
import com.example.data.tmdb.TmdbSearchCandidate
import com.example.data.tmdb.TmdbService
import com.example.model.MediaBucket
import com.example.model.MediaCategory
import com.example.model.MediaItem
import com.example.model.SeasonNote
import com.example.model.SyncedPreferences
import com.example.notifications.AirDateReminderScheduler
import com.example.notifications.ReleaseCheckWorker
import com.example.ui.controllers.CloudBackupController
import com.example.ui.controllers.DiscoveryController
import com.example.ui.controllers.LibraryController
import com.example.ui.controllers.ReleaseReminderController
import com.example.ui.theme.VaultThemePreset
import com.example.widget.WidgetSnapshotStore
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Slim ViewModel coordinator exposing WatchVault's unified state streams and delegating
 * domain workflows to focused feature controllers under [com.example.ui.controllers].
 */
class WatchVaultViewModel(
    private val mediaRepository: MediaRepository,
    private val tmdbService: TmdbService,
    private val preferencesRepository: UserPreferencesRepository,
    private val currentUserId: String,
    private val aiRecommendationService: AiRecommendationService = AiRecommendationService(),
    private val driveBackupService: DriveBackupService = DriveBackupService()
) : ViewModel() {

    private val _firestoreSyncStatus = MutableStateFlow(FirestoreSyncStatus())
    private val _events = MutableSharedFlow<VaultEvent>()
    val events = _events.asSharedFlow()

    val vaultState: StateFlow<VaultUiState> = mediaRepository.observeMediaItemsWithMetadata(currentUserId)
        .map<MediaRepository.MediaItemsSnapshot, VaultUiState> { snap ->
            _firestoreSyncStatus.value = FirestoreSyncStatus(
                isLoaded = true,
                isFromCache = snap.isFromCache,
                hasPendingWrites = snap.hasPendingWrites,
                hasError = false
            )
            VaultUiState.Success(snap.items)
        }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            _firestoreSyncStatus.value = _firestoreSyncStatus.value.copy(hasError = true, hasPendingWrites = false)
            Log.w(TAG, "Error observing WatchVault items", rootError)
            emit(VaultUiState.Error(rootError.message ?: "Failed to sync WatchVault"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = VaultUiState.Loading
        )

    private val syncedPreferences: StateFlow<SyncedPreferences> =
        mediaRepository.observeSyncedPreferences(currentUserId)
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                Log.w(TAG, "Error observing synced preferences", firestoreError ?: error)
                emit(SyncedPreferences(userId = currentUserId))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = SyncedPreferences(userId = currentUserId)
            )

    val hasPinConfigured: StateFlow<Boolean> = preferencesRepository.hasPinConfigured
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), false)

    val pinLockEnabled: StateFlow<Boolean?> = preferencesRepository.pinLockEnabled
        .map<Boolean, Boolean?> { it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

    val pinLockoutState: StateFlow<PinLockoutState> = preferencesRepository.pinLockoutState
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), PinLockoutState())

    val biometricEnabled: StateFlow<Boolean> = preferencesRepository.biometricEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), true)

    val onboardingAddHintDismissed: StateFlow<Boolean> = preferencesRepository.onboardingAddHintDismissed
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), false)

    val onboardingLogEpHintDismissed: StateFlow<Boolean> = preferencesRepository.onboardingLogEpHintDismissed
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), false)

    val themePreset: StateFlow<VaultThemePreset> = preferencesRepository.themePreset
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), VaultThemePreset.DARK_SLATE)

    val streamingRegion: StateFlow<String> = preferencesRepository.streamingRegion
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), "")

    val releaseNotificationsEnabled: StateFlow<Boolean> = preferencesRepository.releaseNotificationsEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), false)

    val reminderHour: StateFlow<Int> = preferencesRepository.reminderHour
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UserPreferencesRepository.DEFAULT_REMINDER_HOUR)

    val reminderMinute: StateFlow<Int> = preferencesRepository.reminderMinute
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UserPreferencesRepository.DEFAULT_REMINDER_MINUTE)

    val dayBeforeReminderEnabled: StateFlow<Boolean> = preferencesRepository.dayBeforeReminderEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), false)

    val lastSeenWrappedYear: StateFlow<Int?> = preferencesRepository.lastSeenWrappedYear
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

    val preferredWrappedTheme: StateFlow<String> = preferencesRepository.preferredWrappedTheme
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), "")

    val yearlyWatchGoals: StateFlow<Map<Int, Pair<Int, Int>>> = preferencesRepository.yearlyWatchGoals
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyMap())

    val splitPaneRatio: StateFlow<Float> = preferencesRepository.splitPaneRatio
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            UserPreferencesRepository.DEFAULT_SPLIT_PANE_RATIO
        )

    val sourceTags: StateFlow<List<String>> = syncedPreferences
        .map { it.sourceTags.ifEmpty { SyncedPreferences.DEFAULT_TAGS } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), SyncedPreferences.DEFAULT_TAGS)

    val customPlaylists: StateFlow<List<String>> = syncedPreferences
        .map { it.customPlaylists }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), SyncedPreferences.DEFAULT_PLAYLISTS)

    val includeSpecials: StateFlow<Boolean> = syncedPreferences
        .map { it.includeSpecials }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), false)

    val autoCheckReleases: StateFlow<Boolean> = syncedPreferences
        .map { it.autoCheckReleases }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), true)

    private val discoveryController = DiscoveryController(
        scope = viewModelScope,
        mediaRepository = mediaRepository,
        tmdbService = tmdbService,
        aiRecommendationService = aiRecommendationService,
        currentUserId = currentUserId,
        getCurrentItems = ::currentItems,
        findExistingItem = ::findExistingItem,
        nextWatchedOrder = ::nextWatchedOrder,
        getIncludeSpecials = { includeSpecials.value },
        getStreamingRegion = { streamingRegion.value },
        emitEvent = { _events.emit(it) }
    )

    private val libraryController = LibraryController(
        scope = viewModelScope,
        mediaRepository = mediaRepository,
        preferencesRepository = preferencesRepository,
        currentUserId = currentUserId,
        getCurrentItems = ::currentItems,
        getSyncedPreferences = { syncedPreferences.value },
        nextWatchedOrder = ::nextWatchedOrder,
        emitEvent = { _events.emit(it) }
    )

    private val releaseController = ReleaseReminderController(
        scope = viewModelScope,
        mediaRepository = mediaRepository,
        tmdbService = tmdbService,
        preferencesRepository = preferencesRepository,
        currentUserId = currentUserId,
        getCurrentItems = ::currentItems,
        getSyncedPreferences = { syncedPreferences.value },
        getIncludeSpecials = { includeSpecials.value },
        getReleaseNotificationsEnabled = { releaseNotificationsEnabled.value },
        getReminderHour = { reminderHour.value },
        getReminderMinute = { reminderMinute.value },
        getDayBeforeReminderEnabled = { dayBeforeReminderEnabled.value },
        emitEvent = { _events.emit(it) }
    )

    private val cloudBackupController = CloudBackupController(
        scope = viewModelScope,
        mediaRepository = mediaRepository,
        preferencesRepository = preferencesRepository,
        driveBackupService = driveBackupService,
        currentUserId = currentUserId,
        getCurrentItems = ::currentItems,
        getSyncedPreferences = { syncedPreferences.value },
        getReminderHour = { reminderHour.value },
        getReminderMinute = { reminderMinute.value },
        getDayBeforeReminderEnabled = { dayBeforeReminderEnabled.value },
        emitEvent = { _events.emit(it) }
    )

    val searchState: StateFlow<SearchUiState> = discoveryController.searchState
    val richDetailState: StateFlow<RichDetailUiState> = discoveryController.richDetailState
    val aiPicksState: StateFlow<AiPicksUiState> = discoveryController.aiPicksState
    val selectedItemIds: StateFlow<Set<String>> = libraryController.selectedItemIds
    val isCheckingReleases: StateFlow<Boolean> = releaseController.isCheckingReleases
    val isTestingAirDateReminder: StateFlow<Boolean> = releaseController.isTestingAirDateReminder
    val airDateTestStatus: StateFlow<String?> = releaseController.airDateTestStatus
    val cloudBackupState: StateFlow<CloudBackupUiState> = cloudBackupController.cloudBackupState

    val combinedSyncState: StateFlow<CombinedSyncBadgeState> = combine(
        _firestoreSyncStatus,
        cloudBackupState
    ) { firestore, cloud ->
        resolveCombinedSyncStatus(firestore, cloud)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = resolveCombinedSyncStatus(FirestoreSyncStatus(), CloudBackupUiState())
    )

    private var autoCheckTriggeredThisSession = false
    private var workScheduledThisSession = false

    init {
        viewModelScope.launch(Dispatchers.IO) {
            preferencesRepository.migrateLegacyPinIfNeeded()
        }
        cloudBackupController.startObservingPreferences()
        viewModelScope.launch {
            combine(vaultState, syncedPreferences) { state, prefs -> state to prefs }
                .collect { (state, prefs) ->
                    if (state is VaultUiState.Success) {
                        val itemsSnapshot = state.items
                        val shouldScheduleWork = prefs.autoCheckReleases && !workScheduledThisSession
                        if (shouldScheduleWork) {
                            workScheduledThisSession = true
                        }
                        launch(Dispatchers.IO) {
                            WidgetSnapshotStore.syncFromItemsAndRefresh(
                                context = preferencesRepository.appContext,
                                items = itemsSnapshot
                            )
                            AirDateReminderScheduler.reconcileAll(
                                context = preferencesRepository.appContext,
                                items = itemsSnapshot,
                                reminderHour = reminderHour.value,
                                reminderMinute = reminderMinute.value,
                                dayBeforeEnabled = dayBeforeReminderEnabled.value
                            )
                            if (shouldScheduleWork) {
                                ReleaseCheckWorker.schedulePeriodic(preferencesRepository.appContext)
                            }
                        }
                    }
                    if (!autoCheckTriggeredThisSession && state is VaultUiState.Success) {
                        val checkTargets = state.items.filter { item ->
                            item.bucket == MediaBucket.WAITING.value ||
                                (item.bucket == MediaBucket.WATCHING.value && item.isReturningTvSeries())
                        }
                        val lastCheckMs = prefs.lastReleaseCheckAt?.toDate()?.time ?: 0L
                        val twelveHoursMs = 12L * 60L * 60L * 1000L
                        val isStale = (System.currentTimeMillis() - lastCheckMs) > twelveHoursMs
                        if (prefs.autoCheckReleases &&
                            checkTargets.isNotEmpty() &&
                            tmdbService.isApiKeyConfigured() &&
                            isStale
                        ) {
                            autoCheckTriggeredThisSession = true
                            checkWaitingForNewReleases(checkTargets, isAutomatic = true)
                        }
                    }
                }
        }
    }

    fun isTmdbConfigured(): Boolean = tmdbService.isApiKeyConfigured()

    fun isTmdbUsingProxy(): Boolean = tmdbService.isUsingProxy()

    fun currentItems(): List<MediaItem> =
        (vaultState.value as? VaultUiState.Success)?.items ?: emptyList()

    fun findExistingItem(tmdbId: Long, mediaType: String? = null): MediaItem? {
        val items = currentItems()
        return if (mediaType != null) {
            items.firstOrNull { it.tmdbId == tmdbId && it.mediaType == mediaType }
                ?: items.firstOrNull { it.tmdbId == tmdbId }
        } else {
            items.firstOrNull { it.tmdbId == tmdbId }
        }
    }

    fun nextWatchedOrder(): Int =
        (currentItems().mapNotNull { it.watchedOrder }.maxOrNull() ?: 0) + 1

    fun emitMessage(text: String) {
        viewModelScope.launch { _events.emit(VaultEvent.Message(text)) }
    }

    // --- Discovery, Search, Rich Detail & AI Picks ---
    fun onSearchQueryChanged(query: String) = discoveryController.onSearchQueryChanged(query)
    fun submitSearchNow() = discoveryController.submitSearchNow()
    fun prefillSearchFromDrop(query: String) {
        discoveryController.onSearchQueryChanged(query)
        if (query.isNotBlank()) {
            discoveryController.submitSearchNow()
        }
    }
    fun selectSearchCandidate(candidate: TmdbSearchCandidate) = discoveryController.selectSearchCandidate(candidate)
    fun dismissCandidateConfiguration() = discoveryController.dismissCandidateConfiguration()
    fun clearSearch() = discoveryController.clearSearch()
    fun loadDiscoveryBrowse(
        filter: TmdbBrowseMediaFilter = searchState.value.browseFilter,
        genre: TmdbBrowseGenre? = searchState.value.selectedBrowseGenre
    ) = discoveryController.loadDiscoveryBrowse(filter, genre)
    fun generateAiPicks(mood: AiPickMood, customPrompt: String) = discoveryController.generateAiPicks(mood, customPrompt)
    fun quickAddCandidateToUpNext(candidate: TmdbSearchCandidate, sourceTag: String = "") =
        discoveryController.quickAddCandidateToUpNext(candidate, sourceTag)
    fun saveConfiguredItem(
        candidate: TmdbSearchCandidate,
        details: TmdbResolvedDetails?,
        bucket: MediaBucket,
        category: MediaCategory,
        sourceTag: String,
        memoryNote: String,
        initialSeason: Int,
        initialEpisode: Int
    ) = discoveryController.saveConfiguredItem(
        candidate, details, bucket, category, sourceTag, memoryNote, initialSeason, initialEpisode
    )
    fun loadRichDetail(item: MediaItem) = discoveryController.loadRichDetail(item)
    fun loadSeasonEpisodes(itemId: String, tmdbId: Long, seasonNumber: Int) =
        discoveryController.loadSeasonEpisodes(itemId, tmdbId, seasonNumber)
    fun clearRichDetail() = discoveryController.clearRichDetail()
    fun quickAddSequelToUpNext(part: TmdbFranchisePart, sourceTag: String = "") =
        discoveryController.quickAddSequelToUpNext(part, sourceTag)

    // --- Library Actions, Selection, Playlists & Synced Preferences ---
    fun incrementEpisode(item: MediaItem) = libraryController.incrementEpisode(item)
    fun decrementEpisode(item: MediaItem) = libraryController.decrementEpisode(item)
    fun setSeasonAndEpisode(item: MediaItem, season: Int, episode: Int) =
        libraryController.setSeasonAndEpisode(item, season, episode)
    fun toggleEpisodeWatched(item: MediaItem, season: Int, episode: Int) =
        libraryController.toggleEpisodeWatched(item, season, episode)
    fun setSeasonWatchedState(item: MediaItem, season: Int, episodeCount: Int, markWatched: Boolean) =
        libraryController.setSeasonWatchedState(item, season, episodeCount, markWatched)
    fun updateInlineMemoryNote(item: MediaItem, memoryNote: String) =
        libraryController.updateInlineMemoryNote(item, memoryNote)
    fun togglePinned(item: MediaItem) = libraryController.togglePinned(item)
    fun rewatchItem(item: MediaItem) = libraryController.rewatchItem(item)
    fun updatePersonalFeedback(
        item: MediaItem,
        personalRating: Int,
        personalReview: String,
        seasonNotes: List<SeasonNote>
    ) = libraryController.updatePersonalFeedback(item, personalRating, personalReview, seasonNotes)
    fun updateProgressManually(
        item: MediaItem,
        season: Int,
        episode: Int,
        memoryNote: String,
        category: MediaCategory,
        sourceTag: String,
        playlists: List<String> = item.playlists
    ) = libraryController.updateProgressManually(item, season, episode, memoryNote, category, sourceTag, playlists)
    fun toggleItemPlaylist(item: MediaItem, playlistName: String) =
        libraryController.toggleItemPlaylist(item, playlistName)
    fun moveToBucket(
        item: MediaItem,
        targetBucket: MediaBucket,
        resetToStart: Boolean = false
    ) = libraryController.moveToBucket(item, targetBucket, resetToStart)
    fun deleteItem(item: MediaItem) = libraryController.deleteItem(item)
    fun toggleSelection(itemId: String) = libraryController.toggleSelection(itemId)
    fun selectAllVisible(items: List<MediaItem>) = libraryController.selectAllVisible(items)
    fun clearSelection() = libraryController.clearSelection()
    fun batchMoveSelectedToBucket(targetBucket: MediaBucket) =
        libraryController.batchMoveSelectedToBucket(targetBucket)
    fun batchApplySourceTag(sourceTag: String) = libraryController.batchApplySourceTag(sourceTag)
    fun batchAssignPlaylist(playlistName: String, add: Boolean = true) =
        libraryController.batchAssignPlaylist(playlistName, add)
    fun batchDeleteSelected() = libraryController.batchDeleteSelected()
    fun createPlaylist(name: String) = libraryController.createPlaylist(name)
    fun deletePlaylist(name: String) = libraryController.deletePlaylist(name)
    fun addSourceTag(tag: String) = libraryController.addSourceTag(tag)
    fun removeSourceTag(tag: String) = libraryController.removeSourceTag(tag)
    fun setIncludeSpecials(include: Boolean) = libraryController.setIncludeSpecials(include)
    fun setAutoCheckReleases(enabled: Boolean) = libraryController.setAutoCheckReleases(enabled)

    // --- Releases & Air-Date Reminders ---
    fun toggleAirDateReminder(item: MediaItem) = releaseController.toggleAirDateReminder(item)
    fun setReminderTime(hour: Int, minute: Int) = releaseController.setReminderTime(hour, minute)
    fun setDayBeforeReminderEnabled(enabled: Boolean) = releaseController.setDayBeforeReminderEnabled(enabled)
    fun bulkArmRemindersForDatedItems(candidates: List<MediaItem>) =
        releaseController.bulkArmRemindersForDatedItems(candidates)
    fun checkWaitingForNewReleases(targetItems: List<MediaItem>, isAutomatic: Boolean = false) =
        releaseController.checkWaitingForNewReleases(targetItems, isAutomatic)
    fun setReleaseNotificationsEnabled(enabled: Boolean) =
        releaseController.setReleaseNotificationsEnabled(enabled)
    fun sendTestReleaseNotification() = releaseController.sendTestReleaseNotification()
    fun sendTestAirDateReminder() = releaseController.sendTestAirDateReminder()

    // --- Local Device Preferences & Yearly Wrapped ---
    fun markWrappedYearSeen(year: Int) {
        viewModelScope.launch { preferencesRepository.setLastSeenWrappedYear(year) }
    }

    fun setPreferredWrappedTheme(themeKey: String) {
        viewModelScope.launch { preferencesRepository.setPreferredWrappedTheme(themeKey) }
    }

    fun setYearlyWatchGoals(year: Int, movieGoal: Int, seriesGoal: Int) {
        viewModelScope.launch {
            preferencesRepository.setYearlyWatchGoals(year, movieGoal, seriesGoal)
        }
    }

    fun setSplitPaneRatio(ratio: Float) {
        viewModelScope.launch {
            preferencesRepository.setSplitPaneRatio(ratio)
        }
    }

    fun updatePin(newPin: String, enableLock: Boolean? = null) {
        viewModelScope.launch(Dispatchers.IO) {
            preferencesRepository.setPinCode(newPin, enableLock = enableLock)
            _events.emit(
                VaultEvent.Message(
                    if (enableLock == true) "Vault lock enabled" else "Vault PIN updated"
                )
            )
        }
    }

    suspend fun verifyPin(candidatePin: String): Boolean =
        withContext(Dispatchers.Default) {
            preferencesRepository.verifyPin(candidatePin)
        }

    suspend fun recordFailedPinAttempt(): PinLockoutState =
        preferencesRepository.recordFailedPinAttempt()

    suspend fun resetPinLockout() {
        preferencesRepository.resetPinLockout()
    }

    fun removePinAndDisableLock(message: String = "Vault PIN removed and lock disabled") {
        viewModelScope.launch {
            preferencesRepository.clearPinAndDisableLock()
            _events.emit(VaultEvent.Message(message))
        }
    }

    fun setPinLockEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setPinLockEnabled(enabled) }
    }

    fun setBiometricEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setBiometricEnabled(enabled) }
    }

    fun dismissOnboardingAddHint() {
        viewModelScope.launch { preferencesRepository.setOnboardingAddHintDismissed(true) }
    }

    fun dismissOnboardingLogEpHint() {
        viewModelScope.launch { preferencesRepository.setOnboardingLogEpHintDismissed(true) }
    }

    /**
     * Play-compliant full account deletion pipeline:
     * 1) Optional Google Drive backup snapshot purge
     * 2) Firestore cloud library + synced preferences deletion (owner-only rules stay satisfied)
     * 3) Firebase Auth user deletion (re-authenticating via Google if Firebase requires recent login)
     * 4) Local device cleanup (WorkManager reminders, auto-backup worker, widget cache, DataStore)
     */
    suspend fun deleteAccount(
        deleteDriveBackups: Boolean,
        reauthenticate: suspend () -> Result<Unit>,
        onProgressStep: (AccountDeletionStep) -> Unit,
        onDriveCleanupError: (String) -> Unit,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val user = Firebase.auth.currentUser
        if (user == null || user.uid != currentUserId) {
            onError("No matching signed-in account found.")
            return
        }

        if (deleteDriveBackups) {
            onProgressStep(AccountDeletionStep.DRIVE_BACKUPS)
            val driveRes = cloudBackupController.deleteAllSnapshotsForAccountDeletion()
            if (driveRes.isFailure) {
                val msg = driveRes.exceptionOrNull()?.localizedMessage ?: "Drive cleanup failed"
                onDriveCleanupError(msg)
                return
            }
        }

        onProgressStep(AccountDeletionStep.CLOUD_DATA)
        val firestoreRes = mediaRepository.deleteAllUserData(currentUserId)
        if (firestoreRes.isFailure) {
            onError(firestoreRes.exceptionOrNull()?.localizedMessage ?: "Could not delete cloud library data.")
            return
        }

        onProgressStep(AccountDeletionStep.AUTH_DELETE)
        try {
            user.delete().await()
        } catch (_: FirebaseAuthRecentLoginRequiredException) {
            onProgressStep(AccountDeletionStep.REAUTH_CHECK)
            val reauthRes = reauthenticate()
            if (reauthRes.isFailure) {
                onError(reauthRes.exceptionOrNull()?.localizedMessage ?: "Google verification cancelled.")
                return
            }
            try {
                onProgressStep(AccountDeletionStep.AUTH_DELETE)
                user.delete().await()
            } catch (e: Exception) {
                onError(e.localizedMessage ?: "Could not delete account after verification.")
                return
            }
        } catch (e: Exception) {
            onError(e.localizedMessage ?: "Could not delete account.")
            return
        }

        onProgressStep(AccountDeletionStep.LOCAL_CLEANUP)
        withContext(Dispatchers.IO) {
            val appCtx = preferencesRepository.appContext
            AirDateReminderScheduler.cancelAllReminders(appCtx)
            CloudBackupWorker.cancel(appCtx)
            WidgetSnapshotStore.clearAndRefresh(appCtx)
            preferencesRepository.clearAllForAccountDeletion()
        }
        onSuccess()
    }

    fun setThemePreset(preset: VaultThemePreset) {
        viewModelScope.launch { preferencesRepository.setThemePreset(preset) }
    }

    fun setStreamingRegion(regionCode: String) {
        viewModelScope.launch {
            preferencesRepository.setStreamingRegion(regionCode)
            val label = tmdbService.resolveRegionCode(regionCode)
            _events.emit(VaultEvent.Message("Streaming region set to $label"))
        }
    }

    fun resolvedStreamingRegion(): String = tmdbService.resolveRegionCode(streamingRegion.value)

    // --- Cloud Backup & Google Drive Sync ---
    fun exportBackupJson(): String = cloudBackupController.exportBackupJson()
    fun importBackupJson(jsonText: String) = cloudBackupController.importBackupJson(jsonText)
    fun connectGoogleDrive() = cloudBackupController.connectGoogleDrive()
    fun refreshDriveSnapshots(promptConsentIfNeeded: Boolean = true) =
        cloudBackupController.refreshDriveSnapshots(promptConsentIfNeeded)
    fun disconnectGoogleDrive() = cloudBackupController.disconnectGoogleDrive()
    fun setAutoCloudBackupEnabled(enabled: Boolean) = cloudBackupController.setAutoCloudBackupEnabled(enabled)
    fun setBackupRetentionLimit(limit: Int) = cloudBackupController.setBackupRetentionLimit(limit)
    fun setDefaultEncryptBackups(enabled: Boolean) = cloudBackupController.setDefaultEncryptBackups(enabled)
    fun setAllowUnencryptedAutoBackup(allowed: Boolean) = cloudBackupController.setAllowUnencryptedAutoBackup(allowed)
    fun setBackupPassphraseHint(hint: String) = cloudBackupController.setBackupPassphraseHint(hint)
    fun setBackupHistoryFilter(filter: BackupHistoryFilter) = cloudBackupController.setBackupHistoryFilter(filter)
    fun pruneOldSnapshotsNow() = cloudBackupController.pruneOldSnapshotsNow()
    fun exportBackupWithOptions(
        destination: BackupExportDestination,
        includePlaylistsAndTags: Boolean,
        passphrase: String?,
        passphraseHint: String? = null
    ) = cloudBackupController.exportBackupWithOptions(destination, includePlaylistsAndTags, passphrase, passphraseHint)
    fun triggerManualCloudSync() = cloudBackupController.triggerManualCloudSync()
    fun restoreFromDriveSnapshot(snapshot: DriveSnapshotSummary) =
        cloudBackupController.restoreFromDriveSnapshot(snapshot)
    fun deleteDriveSnapshot(snapshot: DriveSnapshotSummary) =
        cloudBackupController.deleteDriveSnapshot(snapshot)
    fun onDriveConsentIntentResult(resultCode: Int, intent: Intent?) =
        cloudBackupController.onDriveConsentIntentResult(resultCode, intent)
    fun consumePendingConsentPrompt() = cloudBackupController.consumePendingConsentPrompt()
    fun consumePendingSaveArtifact() = cloudBackupController.consumePendingSaveArtifact()
    fun consumePendingShareArtifact() = cloudBackupController.consumePendingShareArtifact()
    fun beginImportFromJson(jsonText: String, sourceLabel: String = "JSON Backup") =
        cloudBackupController.beginImportFromJson(jsonText, sourceLabel)
    fun unlockEncryptedBackup(passphrase: String) = cloudBackupController.unlockEncryptedBackup(passphrase)
    fun dismissEncryptedPrompt() = cloudBackupController.dismissEncryptedPrompt()
    fun commitRestore(mode: MediaRepository.BackupRestoreMode) = cloudBackupController.commitRestore(mode)
    fun dismissRestorePreview() = cloudBackupController.dismissRestorePreview()

    private companion object {
        const val TAG = "WatchVaultVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}

enum class AccountDeletionStep {
    DRIVE_BACKUPS,
    REAUTH_CHECK,
    CLOUD_DATA,
    AUTH_DELETE,
    LOCAL_CLEANUP
}
