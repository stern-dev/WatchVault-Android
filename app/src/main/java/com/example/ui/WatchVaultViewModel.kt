package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.example.data.ai.AiPickMood
import com.example.data.ai.AiRecommendationService
import com.example.data.backup.BackupService
import com.example.data.firestore.EpisodeAdvanceResult
import com.example.data.firestore.MediaRepository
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
import com.example.notifications.ReleaseNotificationHelper
import com.example.ui.components.HydratedAiPick
import com.example.ui.theme.VaultThemePreset
import com.example.widget.WidgetSnapshotStore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class WatchVaultViewModel(
    private val mediaRepository: MediaRepository,
    private val tmdbService: TmdbService,
    private val preferencesRepository: UserPreferencesRepository,
    private val currentUserId: String,
    private val aiRecommendationService: AiRecommendationService = AiRecommendationService()
) : ViewModel() {

    val vaultState: StateFlow<VaultUiState> = mediaRepository.observeMediaItems(currentUserId)
        .map<List<MediaItem>, VaultUiState> { VaultUiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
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

    val pinCode: StateFlow<String> = preferencesRepository.pinCode
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UserPreferencesRepository.DEFAULT_PIN
        )

    val pinLockEnabled: StateFlow<Boolean?> = preferencesRepository.pinLockEnabled
        .map<Boolean, Boolean?> { it }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = null
        )

    val biometricEnabled: StateFlow<Boolean> = preferencesRepository.biometricEnabled
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = true
        )

    val themePreset: StateFlow<VaultThemePreset> = preferencesRepository.themePreset
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = VaultThemePreset.DARK_SLATE
        )

    val streamingRegion: StateFlow<String> = preferencesRepository.streamingRegion
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = ""
        )

    val releaseNotificationsEnabled: StateFlow<Boolean> = preferencesRepository.releaseNotificationsEnabled
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = false
        )

    val reminderHour: StateFlow<Int> = preferencesRepository.reminderHour
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UserPreferencesRepository.DEFAULT_REMINDER_HOUR
        )

    val reminderMinute: StateFlow<Int> = preferencesRepository.reminderMinute
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UserPreferencesRepository.DEFAULT_REMINDER_MINUTE
        )

    val sourceTags: StateFlow<List<String>> = syncedPreferences
        .map { it.sourceTags.ifEmpty { SyncedPreferences.DEFAULT_TAGS } }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = SyncedPreferences.DEFAULT_TAGS
        )

    val customPlaylists: StateFlow<List<String>> = syncedPreferences
        .map { it.customPlaylists }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = SyncedPreferences.DEFAULT_PLAYLISTS
        )

    val includeSpecials: StateFlow<Boolean> = syncedPreferences
        .map { it.includeSpecials }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = false
        )

    val autoCheckReleases: StateFlow<Boolean> = syncedPreferences
        .map { it.autoCheckReleases }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = true
        )

    private val _searchState = MutableStateFlow(SearchUiState())
    val searchState: StateFlow<SearchUiState> = _searchState.asStateFlow()

    private val _richDetailState = MutableStateFlow(RichDetailUiState())
    val richDetailState: StateFlow<RichDetailUiState> = _richDetailState.asStateFlow()

    private val _aiPicksState = MutableStateFlow(AiPicksUiState())
    val aiPicksState: StateFlow<AiPicksUiState> = _aiPicksState.asStateFlow()

    private val _selectedItemIds = MutableStateFlow<Set<String>>(emptySet())
    val selectedItemIds: StateFlow<Set<String>> = _selectedItemIds.asStateFlow()

    private val _isCheckingReleases = MutableStateFlow(false)
    val isCheckingReleases: StateFlow<Boolean> = _isCheckingReleases.asStateFlow()

    private val _isTestingAirDateReminder = MutableStateFlow(false)
    val isTestingAirDateReminder: StateFlow<Boolean> = _isTestingAirDateReminder.asStateFlow()

    private val _airDateTestStatus = MutableStateFlow<String?>(null)
    val airDateTestStatus: StateFlow<String?> = _airDateTestStatus.asStateFlow()

    private val _events = MutableSharedFlow<VaultEvent>()
    val events = _events.asSharedFlow()

    private var searchDebounceJob: Job? = null
    private var autoCheckTriggeredThisSession = false
    private var workScheduledThisSession = false

    init {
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
                                reminderMinute = reminderMinute.value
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

    fun nextWatchedOrder(): Int {
        val maxOrder = currentItems().mapNotNull { it.watchedOrder }.maxOrNull() ?: 0
        return maxOrder + 1
    }

    fun onSearchQueryChanged(query: String) {
        _searchState.value = _searchState.value.copy(query = query, error = null)
        searchDebounceJob?.cancel()
        if (query.trim().length < 2) {
            _searchState.value = _searchState.value.copy(
                results = emptyList(),
                isSearching = false
            )
            return
        }
        searchDebounceJob = viewModelScope.launch {
            delay(350)
            executeSearch(query)
        }
    }

    fun submitSearchNow() {
        searchDebounceJob?.cancel()
        val query = _searchState.value.query
        if (query.trim().isEmpty()) return
        viewModelScope.launch { executeSearch(query) }
    }

    private suspend fun executeSearch(query: String) {
        _searchState.value = _searchState.value.copy(isSearching = true, error = null)
        tmdbService.searchMulti(query)
            .onSuccess { list ->
                _searchState.value = _searchState.value.copy(
                    isSearching = false,
                    results = list,
                    error = null
                )
            }
            .onFailure { err ->
                _searchState.value = _searchState.value.copy(
                    isSearching = false,
                    error = err.localizedMessage ?: "Search failed"
                )
            }
    }

    fun selectSearchCandidate(candidate: TmdbSearchCandidate) {
        viewModelScope.launch {
            _searchState.value = _searchState.value.copy(
                selectedCandidate = candidate,
                isFetchingDetails = true,
                resolvedDetails = null
            )
            tmdbService.fetchFullDetails(
                tmdbId = candidate.tmdbId,
                mediaType = candidate.mediaType,
                includeSpecials = includeSpecials.value
            ).onSuccess { details ->
                _searchState.value = _searchState.value.copy(
                    isFetchingDetails = false,
                    resolvedDetails = details
                )
            }.onFailure { err ->
                _searchState.value = _searchState.value.copy(
                    isFetchingDetails = false,
                    error = err.localizedMessage ?: "Failed to load details"
                )
            }
        }
    }

    fun dismissCandidateConfiguration() {
        _searchState.value = _searchState.value.copy(
            selectedCandidate = null,
            resolvedDetails = null,
            isFetchingDetails = false
        )
    }

    fun clearSearch() {
        searchDebounceJob?.cancel()
        val prev = _searchState.value
        _searchState.value = SearchUiState(
            browseFilter = prev.browseFilter,
            selectedBrowseGenre = prev.selectedBrowseGenre,
            browseResults = prev.browseResults
        )
    }

    fun loadDiscoveryBrowse(
        filter: TmdbBrowseMediaFilter = _searchState.value.browseFilter,
        genre: TmdbBrowseGenre? = _searchState.value.selectedBrowseGenre
    ) {
        if (!tmdbService.isApiKeyConfigured()) return
        _searchState.value = _searchState.value.copy(
            browseFilter = filter,
            selectedBrowseGenre = genre,
            isBrowsing = true,
            browseError = null
        )
        viewModelScope.launch {
            val result = if (genre == null) {
                tmdbService.fetchTrending(filter)
            } else {
                tmdbService.discoverByGenre(filter, genre)
            }
            result.onSuccess { list ->
                _searchState.value = _searchState.value.copy(
                    isBrowsing = false,
                    browseResults = list,
                    browseError = null
                )
            }.onFailure { err ->
                _searchState.value = _searchState.value.copy(
                    isBrowsing = false,
                    browseError = err.localizedMessage ?: "Failed to load discovery feed"
                )
            }
        }
    }

    fun generateAiPicks(mood: AiPickMood, customPrompt: String) {
        viewModelScope.launch {
            _aiPicksState.value = _aiPicksState.value.copy(
                selectedMood = mood,
                customPrompt = customPrompt,
                isLoading = true,
                loadingLabel = "Curating picks with Gemini…",
                error = null
            )
            try {
                val batch = aiRecommendationService.generateRecommendations(
                    vaultItems = currentItems(),
                    mood = mood,
                    customRequest = customPrompt,
                    onStreamProgress = { chars ->
                        if (chars > 40) {
                            _aiPicksState.value = _aiPicksState.value.copy(
                                loadingLabel = "Streaming tailored matches…"
                            )
                        }
                    }
                )
                _aiPicksState.value = _aiPicksState.value.copy(
                    loadingLabel = "Fetching artwork & details…"
                )
                val hydrated = if (tmdbService.isApiKeyConfigured()) {
                    coroutineScope {
                        batch.suggestions.map { suggestion ->
                            async {
                                val candidates = tmdbService.searchMulti(suggestion.title).getOrNull().orEmpty()
                                val match = candidates.firstOrNull {
                                    it.mediaType == suggestion.mediaType &&
                                        (suggestion.releaseYear.isBlank() || it.releaseYear == suggestion.releaseYear)
                                } ?: candidates.firstOrNull { it.mediaType == suggestion.mediaType }
                                    ?: candidates.firstOrNull()
                                HydratedAiPick(suggestion = suggestion, tmdbCandidate = match)
                            }
                        }.awaitAll()
                    }
                } else {
                    batch.suggestions.map { HydratedAiPick(suggestion = it, tmdbCandidate = null) }
                }

                _aiPicksState.value = _aiPicksState.value.copy(
                    isLoading = false,
                    tasteSummary = batch.tasteSummary,
                    picks = hydrated,
                    error = null
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI Picks generation timed out", e)
                _aiPicksState.value = _aiPicksState.value.copy(
                    isLoading = false,
                    error = "AI curation timed out. Check your connection and try again."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI Picks generation failed", e)
                _aiPicksState.value = _aiPicksState.value.copy(
                    isLoading = false,
                    error = e.localizedMessage ?: "Failed to generate AI recommendations."
                )
            }
        }
    }

    fun quickAddCandidateToUpNext(candidate: TmdbSearchCandidate, sourceTag: String = "") {
        val existing = findExistingItem(candidate.tmdbId, candidate.mediaType)
        if (existing != null) {
            viewModelScope.launch {
                _events.emit(VaultEvent.Message("\"${existing.title}\" is already in ${existing.bucketEnum().label}"))
            }
            return
        }
        viewModelScope.launch {
            _aiPicksState.value = _aiPicksState.value.copy(addingTmdbId = candidate.tmdbId)
            _richDetailState.value = _richDetailState.value.copy(isAddingSequelId = candidate.tmdbId)
            val resolved = if (tmdbService.isApiKeyConfigured()) {
                tmdbService.fetchFullDetails(
                    tmdbId = candidate.tmdbId,
                    mediaType = candidate.mediaType,
                    includeSpecials = includeSpecials.value
                ).getOrNull()
            } else null

            val item = MediaItem(
                id = mediaRepository.docIdFor(candidate.mediaType, candidate.tmdbId),
                userId = currentUserId,
                tmdbId = candidate.tmdbId,
                mediaType = candidate.mediaType,
                category = candidate.suggestedCategory.value,
                title = resolved?.title ?: candidate.title,
                posterPath = resolved?.posterPath ?: candidate.posterPath,
                releaseYear = resolved?.releaseYear ?: candidate.releaseYear,
                bucket = MediaBucket.UP_NEXT.value,
                currentSeason = 1,
                currentEpisode = 0,
                seasonsMap = resolved?.seasonsMap ?: emptyList(),
                totalSeasons = resolved?.totalSeasons ?: 1,
                seriesStatus = resolved?.seriesStatus ?: "",
                collectionId = resolved?.collectionId,
                collectionName = resolved?.collectionName,
                sequelInfo = resolved?.sequelInfo,
                nextReleaseDate = resolved?.nextReleaseDate,
                hasNewUpdate = false,
                pinned = false,
                rewatchCount = 0,
                memoryNote = "",
                sourceTag = sourceTag.trim(),
                genres = resolved?.genres ?: emptyList(),
                runtimeMinutes = resolved?.runtimeMinutes ?: 0
            )
            mediaRepository.saveNewOrUpdateExistingItem(
                userId = currentUserId,
                item = item,
                nextWatchedOrder = nextWatchedOrder()
            ).onSuccess {
                _events.emit(VaultEvent.Message("Added \"${item.title}\" to Up Next"))
            }.onFailure { err ->
                _events.emit(VaultEvent.Message(err.localizedMessage ?: "Failed to add item"))
            }
            _aiPicksState.value = _aiPicksState.value.copy(addingTmdbId = null)
            _richDetailState.value = _richDetailState.value.copy(isAddingSequelId = null)
        }
    }

    fun saveConfiguredItem(
        candidate: TmdbSearchCandidate,
        details: TmdbResolvedDetails?,
        bucket: MediaBucket,
        category: MediaCategory,
        sourceTag: String,
        memoryNote: String,
        initialSeason: Int,
        initialEpisode: Int
    ) {
        viewModelScope.launch {
            val existing = findExistingItem(candidate.tmdbId, candidate.mediaType)
            val seasonsMap = details?.seasonsMap ?: existing?.seasonsMap ?: emptyList()
            val totalSeasons = details?.totalSeasons ?: existing?.totalSeasons ?: 1
            val item = MediaItem(
                id = existing?.id ?: mediaRepository.docIdFor(candidate.mediaType, candidate.tmdbId),
                userId = currentUserId,
                tmdbId = candidate.tmdbId,
                mediaType = candidate.mediaType,
                category = category.value,
                title = details?.title ?: candidate.title,
                posterPath = details?.posterPath ?: candidate.posterPath,
                releaseYear = details?.releaseYear ?: candidate.releaseYear,
                bucket = bucket.value,
                currentSeason = initialSeason.coerceAtLeast(1),
                currentEpisode = initialEpisode.coerceAtLeast(0),
                seasonsMap = seasonsMap,
                totalSeasons = totalSeasons,
                seriesStatus = details?.seriesStatus ?: existing?.seriesStatus ?: "",
                collectionId = details?.collectionId ?: existing?.collectionId,
                collectionName = details?.collectionName ?: existing?.collectionName,
                sequelInfo = details?.sequelInfo ?: existing?.sequelInfo,
                nextReleaseDate = details?.nextReleaseDate ?: existing?.nextReleaseDate,
                hasNewUpdate = false,
                pinned = existing?.pinned ?: false,
                rewatchCount = existing?.rewatchCount ?: 0,
                memoryNote = memoryNote.trim(),
                sourceTag = sourceTag.trim(),
                genres = details?.genres?.takeIf { it.isNotEmpty() } ?: existing?.genres ?: emptyList(),
                playlists = existing?.playlists ?: emptyList(),
                runtimeMinutes = details?.runtimeMinutes?.takeIf { it > 0 } ?: existing?.runtimeMinutes ?: 0,
                watchedEpisodes = existing?.watchedEpisodes ?: emptyList(),
                watchedOrder = existing?.watchedOrder
            )
            mediaRepository.saveNewOrUpdateExistingItem(
                userId = currentUserId,
                item = item,
                nextWatchedOrder = nextWatchedOrder()
            ).onSuccess {
                dismissCandidateConfiguration()
                _events.emit(VaultEvent.Message("Saved \"${item.title}\" to ${bucket.label}"))
            }.onFailure { err ->
                _events.emit(VaultEvent.Message(err.localizedMessage ?: "Failed to save item"))
            }
        }
    }

    fun incrementEpisode(item: MediaItem) {
        viewModelScope.launch {
            if (item.mediaType == "movie") {
                moveToBucket(item, MediaBucket.WATCHED)
                return@launch
            }
            mediaRepository.incrementEpisode(currentUserId, item)
                .onSuccess { result ->
                    when (result) {
                        is EpisodeAdvanceResult.Advanced -> Unit
                        is EpisodeAdvanceResult.SeasonFinishedPrompt -> {
                            _events.emit(VaultEvent.SeasonCompleted(result.item))
                        }
                    }
                }
                .onFailure { err ->
                    _events.emit(VaultEvent.Message(err.localizedMessage ?: "Could not update episode"))
                }
        }
    }

    fun decrementEpisode(item: MediaItem) {
        if (item.mediaType == "movie") return
        viewModelScope.launch {
            mediaRepository.decrementEpisode(currentUserId, item)
                .onFailure { err ->
                    _events.emit(VaultEvent.Message(err.localizedMessage ?: "Could not undo episode"))
                }
        }
    }

    fun setSeasonAndEpisode(item: MediaItem, season: Int, episode: Int) {
        viewModelScope.launch {
            mediaRepository.setSeasonAndEpisode(
                userId = currentUserId,
                item = item,
                season = season,
                episode = episode
            ).onSuccess {
                val s = season.toString().padStart(2, '0')
                val e = episode.toString().padStart(2, '0')
                _events.emit(VaultEvent.Message("${item.title} set to S$s E$e"))
            }.onFailure { err ->
                _events.emit(VaultEvent.Message(err.localizedMessage ?: "Could not jump to episode"))
            }
        }
    }

    fun toggleEpisodeWatched(item: MediaItem, season: Int, episode: Int) {
        if (item.mediaType != "tv") return
        viewModelScope.launch {
            mediaRepository.toggleEpisodeWatched(
                userId = currentUserId,
                item = item,
                season = season,
                episode = episode
            ).onFailure { err ->
                _events.emit(VaultEvent.Message(err.localizedMessage ?: "Could not update episode checklist"))
            }
        }
    }

    fun setSeasonWatchedState(item: MediaItem, season: Int, episodeCount: Int, markWatched: Boolean) {
        if (item.mediaType != "tv") return
        viewModelScope.launch {
            mediaRepository.setSeasonWatchedState(
                userId = currentUserId,
                item = item,
                season = season,
                episodeCount = episodeCount,
                markWatched = markWatched
            ).onSuccess {
                val label = if (markWatched) "Marked Season $season watched" else "Cleared Season $season progress"
                _events.emit(VaultEvent.Message(label))
            }.onFailure { err ->
                _events.emit(VaultEvent.Message(err.localizedMessage ?: "Could not update season checklist"))
            }
        }
    }

    fun updateInlineMemoryNote(item: MediaItem, memoryNote: String) {
        viewModelScope.launch {
            mediaRepository.updateInlineMemoryNote(
                userId = currentUserId,
                itemId = item.id,
                memoryNote = memoryNote
            ).onSuccess {
                _events.emit(VaultEvent.Message("Note saved"))
            }.onFailure { err ->
                _events.emit(VaultEvent.Message(err.localizedMessage ?: "Failed to save note"))
            }
        }
    }

    fun togglePinned(item: MediaItem) {
        viewModelScope.launch {
            val nextPinned = !item.pinned
            mediaRepository.togglePinned(currentUserId, item.id, nextPinned)
                .onSuccess {
                    val label = if (nextPinned) "Pinned \"${item.title}\" to top" else "Unpinned \"${item.title}\""
                    _events.emit(VaultEvent.Message(label))
                }
                .onFailure { err ->
                    _events.emit(VaultEvent.Message(err.localizedMessage ?: "Failed to update pin"))
                }
        }
    }

    fun rewatchItem(item: MediaItem) {
        viewModelScope.launch {
            mediaRepository.rewatchItem(currentUserId, item)
                .onSuccess {
                    _events.emit(
                        VaultEvent.Message("Started rewatch #${item.rewatchCount + 1} for \"${item.title}\"")
                    )
                }
                .onFailure { err ->
                    _events.emit(VaultEvent.Message(err.localizedMessage ?: "Failed to start rewatch"))
                }
        }
    }

    fun updatePersonalFeedback(
        item: MediaItem,
        personalRating: Int,
        personalReview: String,
        seasonNotes: List<SeasonNote>
    ) {
        viewModelScope.launch {
            mediaRepository.updatePersonalFeedback(
                userId = currentUserId,
                itemId = item.id,
                personalRating = personalRating,
                personalReview = personalReview,
                seasonNotes = seasonNotes
            ).onSuccess {
                _events.emit(VaultEvent.Message("Saved feedback for \"${item.title}\""))
            }.onFailure { err ->
                _events.emit(VaultEvent.Message(err.localizedMessage ?: "Failed to save rating & notes"))
            }
        }
    }

    fun loadRichDetail(item: MediaItem) {
        _richDetailState.value = RichDetailUiState(
            itemId = item.id,
            isLoading = tmdbService.isApiKeyConfigured(),
            details = null,
            error = if (tmdbService.isApiKeyConfigured()) null else "Add TMDB_API_KEY in Secrets to load overviews, trailers, cast & streaming."
        )
        if (!tmdbService.isApiKeyConfigured()) return

        viewModelScope.launch {
            tmdbService.fetchRichDetailInfo(
                tmdbId = item.tmdbId,
                mediaType = item.mediaType,
                regionOverride = streamingRegion.value
            ).onSuccess { info ->
                if (_richDetailState.value.itemId == item.id) {
                    _richDetailState.value = _richDetailState.value.copy(
                        isLoading = false,
                        details = info,
                        error = null
                    )
                }
                if ((item.genres.isEmpty() && info.genres.isNotEmpty()) ||
                    (item.runtimeMinutes <= 0 && (info.runtimeMinutes ?: 0) > 0)
                ) {
                    if (currentUserId.isNotEmpty()) {
                        mediaRepository.updateGenresAndRuntime(
                            userId = currentUserId,
                            itemId = item.id,
                            genres = if (item.genres.isEmpty()) info.genres else emptyList(),
                            runtimeMinutes = if (item.runtimeMinutes <= 0) (info.runtimeMinutes ?: 0) else 0
                        )
                    }
                }
            }.onFailure { err ->
                if (_richDetailState.value.itemId == item.id) {
                    _richDetailState.value = _richDetailState.value.copy(
                        isLoading = false,
                        error = err.localizedMessage ?: "Could not load TMDB details"
                    )
                }
            }
        }
        if (item.mediaType == "tv") {
            loadSeasonEpisodes(item.id, item.tmdbId, item.currentSeason.coerceAtLeast(1))
        }
    }

    fun loadSeasonEpisodes(itemId: String, tmdbId: Long, seasonNumber: Int) {
        if (!tmdbService.isApiKeyConfigured()) return
        val currentState = _richDetailState.value
        if (currentState.itemId == itemId && currentState.seasonEpisodes.containsKey(seasonNumber)) {
            return
        }
        _richDetailState.value = currentState.copy(
            loadingSeasonNumber = seasonNumber,
            seasonError = null
        )
        viewModelScope.launch {
            tmdbService.fetchSeasonEpisodes(tmdbId = tmdbId, seasonNumber = seasonNumber)
                .onSuccess { episodes ->
                    val latest = _richDetailState.value
                    if (latest.itemId == itemId) {
                        _richDetailState.value = latest.copy(
                            seasonEpisodes = latest.seasonEpisodes + (seasonNumber to episodes),
                            loadingSeasonNumber = null,
                            seasonError = null
                        )
                    }
                }
                .onFailure { err ->
                    val latest = _richDetailState.value
                    if (latest.itemId == itemId) {
                        _richDetailState.value = latest.copy(
                            loadingSeasonNumber = null,
                            seasonError = err.localizedMessage ?: "Could not load Season $seasonNumber episodes"
                        )
                    }
                }
        }
    }

    fun clearRichDetail() {
        _richDetailState.value = RichDetailUiState()
    }

    fun quickAddSequelToUpNext(part: TmdbFranchisePart, sourceTag: String = "") {
        if (findExistingItem(part.tmdbId, "movie") != null) {
            viewModelScope.launch {
                _events.emit(VaultEvent.Message("\"${part.title}\" is already in your vault"))
            }
            return
        }
        viewModelScope.launch {
            _richDetailState.value = _richDetailState.value.copy(isAddingSequelId = part.tmdbId)
            val resolved = if (tmdbService.isApiKeyConfigured()) {
                tmdbService.fetchFullDetails(part.tmdbId, "movie", includeSpecials = false).getOrNull()
            } else null

            val category = if (part.isAnimation) MediaCategory.ANIMATION else MediaCategory.MOVIE
            val item = MediaItem(
                id = mediaRepository.docIdFor("movie", part.tmdbId),
                userId = currentUserId,
                tmdbId = part.tmdbId,
                mediaType = "movie",
                category = category.value,
                title = resolved?.title ?: part.title,
                posterPath = resolved?.posterPath ?: part.posterPath,
                releaseYear = resolved?.releaseYear ?: part.releaseDate?.take(4).orEmpty(),
                bucket = MediaBucket.UP_NEXT.value,
                currentSeason = 1,
                currentEpisode = 0,
                seasonsMap = emptyList(),
                totalSeasons = 1,
                seriesStatus = resolved?.seriesStatus ?: "Released",
                collectionId = resolved?.collectionId,
                collectionName = resolved?.collectionName,
                sequelInfo = resolved?.sequelInfo,
                nextReleaseDate = resolved?.nextReleaseDate ?: part.releaseDate,
                hasNewUpdate = false,
                pinned = false,
                rewatchCount = 0,
                memoryNote = "",
                sourceTag = sourceTag.trim(),
                genres = resolved?.genres ?: emptyList(),
                runtimeMinutes = resolved?.runtimeMinutes ?: 0
            )
            mediaRepository.saveNewOrUpdateExistingItem(
                userId = currentUserId,
                item = item,
                nextWatchedOrder = nextWatchedOrder()
            ).onSuccess {
                _events.emit(VaultEvent.Message("Added \"${item.title}\" to Up Next"))
            }.onFailure { err ->
                _events.emit(VaultEvent.Message(err.localizedMessage ?: "Failed to add sequel"))
            }
            _richDetailState.value = _richDetailState.value.copy(isAddingSequelId = null)
        }
    }

    fun updateProgressManually(
        item: MediaItem,
        season: Int,
        episode: Int,
        memoryNote: String,
        category: MediaCategory,
        sourceTag: String,
        playlists: List<String> = item.playlists
    ) {
        viewModelScope.launch {
            val cleanPlaylists = playlists.map { it.trim().take(50) }.filter { it.isNotEmpty() }.distinct().take(20)
            val updated = item.copy(
                currentSeason = season.coerceAtLeast(1),
                currentEpisode = episode.coerceAtLeast(0),
                memoryNote = memoryNote.trim(),
                category = category.value,
                sourceTag = sourceTag.trim(),
                playlists = cleanPlaylists
            )
            mediaRepository.saveNewOrUpdateExistingItem(
                userId = currentUserId,
                item = updated,
                nextWatchedOrder = nextWatchedOrder()
            ).onSuccess {
                _events.emit(VaultEvent.Message("Saved changes for ${item.title}"))
            }.onFailure { err ->
                _events.emit(VaultEvent.Message(err.localizedMessage ?: "Failed to save changes"))
            }
        }
    }

    fun toggleItemPlaylist(item: MediaItem, playlistName: String) {
        val clean = playlistName.trim().take(50)
        if (clean.isEmpty()) return
        viewModelScope.launch {
            val exists = item.playlists.any { it.equals(clean, ignoreCase = true) }
            val updated = if (exists) {
                item.playlists.filterNot { it.equals(clean, ignoreCase = true) }
            } else {
                (item.playlists + clean).distinct().take(20)
            }
            mediaRepository.updateItemPlaylists(currentUserId, item.id, updated)
                .onSuccess {
                    val msg = if (exists) "Removed from \"$clean\"" else "Added to \"$clean\""
                    _events.emit(VaultEvent.Message(msg))
                }
                .onFailure { err ->
                    _events.emit(VaultEvent.Message(err.localizedMessage ?: "Could not update playlist"))
                }
        }
    }

    fun moveToBucket(
        item: MediaItem,
        targetBucket: MediaBucket,
        resetToStart: Boolean = false
    ) {
        viewModelScope.launch {
            mediaRepository.moveToBucket(
                userId = currentUserId,
                item = item,
                targetBucket = targetBucket,
                nextWatchedOrder = nextWatchedOrder(),
                resetToStart = resetToStart
            ).onSuccess {
                if (targetBucket == MediaBucket.WATCHED) {
                    AirDateReminderScheduler.cancelForItem(preferencesRepository.appContext, item.id)
                }
                _events.emit(VaultEvent.Message("Moved \"${item.title}\" to ${targetBucket.label}"))
            }.onFailure { err ->
                _events.emit(VaultEvent.Message(err.localizedMessage ?: "Failed to move item"))
            }
        }
    }

    fun deleteItem(item: MediaItem) {
        viewModelScope.launch {
            mediaRepository.deleteItem(currentUserId, item.id)
                .onSuccess {
                    AirDateReminderScheduler.cancelForItem(preferencesRepository.appContext, item.id)
                    _events.emit(VaultEvent.Message("Removed \"${item.title}\" from vault"))
                }
                .onFailure { err ->
                    _events.emit(VaultEvent.Message(err.localizedMessage ?: "Failed to remove item"))
                }
        }
    }

    fun toggleAirDateReminder(item: MediaItem) {
        val newEnabled = !item.airDateReminderEnabled
        viewModelScope.launch {
            mediaRepository.setAirDateReminder(currentUserId, item.id, newEnabled)
                .onSuccess {
                    val appCtx = preferencesRepository.appContext
                    if (newEnabled) {
                        ReleaseNotificationHelper.ensureChannel(appCtx)
                        val hour = reminderHour.value
                        val minute = reminderMinute.value
                        val scheduled = AirDateReminderScheduler.scheduleForItem(
                            context = appCtx,
                            item = item.copy(airDateReminderEnabled = true),
                            reminderHour = hour,
                            reminderMinute = minute,
                            triggerIfDueOrPast = true
                        )
                        val timeLabel = ReleaseNotificationHelper.formatTimeLabel(hour, minute)
                        val datePart = item.nextReleaseDate?.takeIf { it.length >= 10 }?.take(10)
                        val msg = if (scheduled && datePart != null) {
                            "Reminder set for ${item.title} on $datePart at $timeLabel"
                        } else {
                            "Reminder armed for ${item.title} — will notify when TMDB sets a date"
                        }
                        _events.emit(VaultEvent.Message(msg))
                    } else {
                        AirDateReminderScheduler.cancelForItem(appCtx, item.id)
                        preferencesRepository.clearAirDateFired(item.id)
                        _events.emit(VaultEvent.Message("Release reminder off for \"${item.title}\""))
                    }
                }
                .onFailure { err ->
                    _events.emit(VaultEvent.Message(err.localizedMessage ?: "Failed to update reminder"))
                }
        }
    }

    fun setReminderTime(hour: Int, minute: Int) {
        val cleanHour = hour.coerceIn(0, 23)
        val cleanMinute = minute.coerceIn(0, 59)
        viewModelScope.launch {
            preferencesRepository.setReminderTime(cleanHour, cleanMinute)
            AirDateReminderScheduler.reconcileAll(
                context = preferencesRepository.appContext,
                items = currentItems(),
                reminderHour = cleanHour,
                reminderMinute = cleanMinute
            )
            val label = ReleaseNotificationHelper.formatTimeLabel(cleanHour, cleanMinute)
            _events.emit(VaultEvent.Message("Air-day alerts scheduled for $label"))
        }
    }

    fun emitMessage(text: String) {
        viewModelScope.launch {
            _events.emit(VaultEvent.Message(text))
        }
    }

    fun checkWaitingForNewReleases(
        targetItems: List<MediaItem>,
        isAutomatic: Boolean = false
    ) {
        if (_isCheckingReleases.value) return
        if (!tmdbService.isApiKeyConfigured()) {
            if (!isAutomatic) {
                viewModelScope.launch {
                    _events.emit(VaultEvent.Message("Set TMDB_API_KEY in AI Studio Secrets to check releases"))
                }
            }
            return
        }
        val distinctTargets = targetItems.distinctBy { it.id }
        if (distinctTargets.isEmpty()) {
            if (!isAutomatic) {
                viewModelScope.launch {
                    _events.emit(VaultEvent.Message("No Waiting or Returning titles to check"))
                }
            }
            return
        }
        viewModelScope.launch {
            _isCheckingReleases.value = true
            var newReleaseCount = 0
            try {
                for (item in distinctTargets) {
                    val result = tmdbService.fetchFullDetails(
                        tmdbId = item.tmdbId,
                        mediaType = item.mediaType,
                        includeSpecials = includeSpecials.value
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

                val prefs = syncedPreferences.value
                mediaRepository.saveSyncedPreferences(
                    userId = currentUserId,
                    sourceTags = prefs.sourceTags,
                    customPlaylists = prefs.customPlaylists,
                    includeSpecials = prefs.includeSpecials,
                    autoCheckReleases = prefs.autoCheckReleases,
                    markReleaseCheckNow = true
                )

                if (releaseNotificationsEnabled.value) {
                    val refreshed = mediaRepository.fetchMediaItemsOnce(currentUserId).getOrElse { currentItems() }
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
                        _events.emit(
                            VaultEvent.Message("New release alert: $newReleaseCount show/sequel update(s) in Waiting!")
                        )
                    }
                } else {
                    val msg = if (newReleaseCount > 0) {
                        "Checked ${distinctTargets.size} titles • $newReleaseCount new release(s) found!"
                    } else {
                        "Checked ${distinctTargets.size} titles • All up to date"
                    }
                    _events.emit(VaultEvent.Message(msg))
                }
            } finally {
                _isCheckingReleases.value = false
            }
        }
    }

    fun updatePin(newPin: String) {
        viewModelScope.launch {
            preferencesRepository.setPinCode(newPin)
            _events.emit(VaultEvent.Message("Vault PIN updated"))
        }
    }

    fun setPinLockEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setPinLockEnabled(enabled)
        }
    }

    fun setBiometricEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setBiometricEnabled(enabled)
        }
    }

    fun setThemePreset(preset: VaultThemePreset) {
        viewModelScope.launch {
            preferencesRepository.setThemePreset(preset)
        }
    }

    fun setStreamingRegion(regionCode: String) {
        viewModelScope.launch {
            preferencesRepository.setStreamingRegion(regionCode)
            val label = tmdbService.resolveRegionCode(regionCode)
            _events.emit(VaultEvent.Message("Streaming region set to $label"))
        }
    }

    fun resolvedStreamingRegion(): String = tmdbService.resolveRegionCode(streamingRegion.value)

    fun setReleaseNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setReleaseNotificationsEnabled(enabled)
            val appCtx = preferencesRepository.appContext
            if (enabled) {
                ReleaseNotificationHelper.ensureChannel(appCtx)
                ReleaseCheckWorker.schedulePeriodic(appCtx)
                val alertItems = ReleaseNotificationHelper.findAlertableItems(currentItems())
                if (alertItems.isNotEmpty()) {
                    val sig = ReleaseNotificationHelper.buildReleaseSignature(currentItems())
                    if (ReleaseNotificationHelper.notifyForReleases(appCtx, alertItems) && sig.isNotBlank()) {
                        preferencesRepository.setLastNotifiedReleaseSignature(sig)
                    }
                }
                _events.emit(VaultEvent.Message("Release notifications enabled"))
            } else {
                _events.emit(VaultEvent.Message("Release notifications paused"))
            }
        }
    }

    fun sendTestReleaseNotification() {
        viewModelScope.launch {
            val appCtx = preferencesRepository.appContext
            val waitingAlerts = ReleaseNotificationHelper.findAlertableItems(currentItems())
            val sampleTargets = waitingAlerts.ifEmpty {
                currentItems().filter { it.bucket == MediaBucket.WAITING.value }.take(1)
            }.ifEmpty {
                currentItems().take(1)
            }
            if (sampleTargets.isEmpty()) {
                _events.emit(VaultEvent.Message("Add a title to your vault first to preview alerts"))
                return@launch
            }
            val posted = ReleaseNotificationHelper.notifyForReleases(appCtx, sampleTargets)
            _events.emit(
                VaultEvent.Message(
                    if (posted) "Release alert sent to notification shade" else "Grant notification permission first"
                )
            )
        }
    }

    fun sendTestAirDateReminder() {
        if (_isTestingAirDateReminder.value) return
        viewModelScope.launch {
            val appCtx = preferencesRepository.appContext
            ReleaseNotificationHelper.ensureChannel(appCtx)

            val all = currentItems()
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
                            _events.emit(VaultEvent.Message(resultMsg))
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

    fun toggleSelection(itemId: String) {
        val current = _selectedItemIds.value
        _selectedItemIds.value = if (current.contains(itemId)) current - itemId else current + itemId
    }

    fun selectAllVisible(items: List<MediaItem>) {
        _selectedItemIds.value = items.map { it.id }.toSet()
    }

    fun clearSelection() {
        _selectedItemIds.value = emptySet()
    }

    fun batchMoveSelectedToBucket(targetBucket: MediaBucket) {
        val ids = _selectedItemIds.value
        val targets = currentItems().filter { ids.contains(it.id) }
        if (targets.isEmpty()) return
        viewModelScope.launch {
            mediaRepository.batchMoveToBucket(
                userId = currentUserId,
                items = targets,
                targetBucket = targetBucket,
                startingWatchedOrder = nextWatchedOrder()
            ).onSuccess { count ->
                if (targetBucket == MediaBucket.WATCHED) {
                    targets.forEach { AirDateReminderScheduler.cancelForItem(preferencesRepository.appContext, it.id) }
                }
                _selectedItemIds.value = emptySet()
                _events.emit(VaultEvent.Message("Moved $count title(s) to ${targetBucket.label}"))
            }.onFailure { err ->
                _events.emit(VaultEvent.Message(err.localizedMessage ?: "Batch move failed"))
            }
        }
    }

    fun batchApplySourceTag(sourceTag: String) {
        val ids = _selectedItemIds.value
        val targets = currentItems().filter { ids.contains(it.id) }
        if (targets.isEmpty()) return
        viewModelScope.launch {
            mediaRepository.batchUpdateSourceTag(
                userId = currentUserId,
                items = targets,
                sourceTag = sourceTag
            ).onSuccess { count ->
                _selectedItemIds.value = emptySet()
                val label = if (sourceTag.isBlank()) "Cleared tag" else "Tagged \"$sourceTag\""
                _events.emit(VaultEvent.Message("$label on $count title(s)"))
            }.onFailure { err ->
                _events.emit(VaultEvent.Message(err.localizedMessage ?: "Batch tag update failed"))
            }
        }
    }

    fun batchAssignPlaylist(playlistName: String, add: Boolean = true) {
        val ids = _selectedItemIds.value
        val targets = currentItems().filter { ids.contains(it.id) }
        if (targets.isEmpty()) return
        viewModelScope.launch {
            mediaRepository.batchAssignPlaylist(
                userId = currentUserId,
                items = targets,
                playlistName = playlistName,
                add = add
            ).onSuccess { count ->
                _selectedItemIds.value = emptySet()
                val verb = if (add) "Added" else "Removed"
                _events.emit(VaultEvent.Message("$verb \"$playlistName\" for $count title(s)"))
            }.onFailure { err ->
                _events.emit(VaultEvent.Message(err.localizedMessage ?: "Batch playlist update failed"))
            }
        }
    }

    fun batchDeleteSelected() {
        val ids = _selectedItemIds.value.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            mediaRepository.batchDeleteItems(currentUserId, ids)
                .onSuccess { count ->
                    ids.forEach { AirDateReminderScheduler.cancelForItem(preferencesRepository.appContext, it) }
                    _selectedItemIds.value = emptySet()
                    _events.emit(VaultEvent.Message("Removed $count title(s) from vault"))
                }
                .onFailure { err ->
                    _events.emit(VaultEvent.Message(err.localizedMessage ?: "Batch delete failed"))
                }
        }
    }

    fun createPlaylist(name: String) {
        val clean = name.trim().take(50)
        if (clean.isEmpty()) return
        viewModelScope.launch {
            val prefs = syncedPreferences.value
            val current = prefs.customPlaylists
            if (current.none { it.equals(clean, ignoreCase = true) }) {
                mediaRepository.saveSyncedPreferences(
                    userId = currentUserId,
                    sourceTags = prefs.sourceTags,
                    customPlaylists = (current + clean).take(30),
                    includeSpecials = prefs.includeSpecials,
                    autoCheckReleases = prefs.autoCheckReleases
                ).onSuccess {
                    _events.emit(VaultEvent.Message("Created playlist \"$clean\""))
                }
            } else {
                _events.emit(VaultEvent.Message("Playlist \"$clean\" already exists"))
            }
        }
    }

    fun deletePlaylist(name: String) {
        viewModelScope.launch {
            val prefs = syncedPreferences.value
            val updated = prefs.customPlaylists.filterNot { it.equals(name, ignoreCase = true) }
            mediaRepository.saveSyncedPreferences(
                userId = currentUserId,
                sourceTags = prefs.sourceTags,
                customPlaylists = updated,
                includeSpecials = prefs.includeSpecials,
                autoCheckReleases = prefs.autoCheckReleases
            )
            val taggedItems = currentItems().filter { item ->
                item.playlists.any { it.equals(name, ignoreCase = true) }
            }
            if (taggedItems.isNotEmpty()) {
                mediaRepository.batchAssignPlaylist(
                    userId = currentUserId,
                    items = taggedItems,
                    playlistName = name,
                    add = false
                )
            }
            _events.emit(VaultEvent.Message("Removed playlist \"$name\""))
        }
    }

    fun addSourceTag(tag: String) {
        val clean = tag.trim().take(60)
        if (clean.isEmpty()) return
        viewModelScope.launch {
            val prefs = syncedPreferences.value
            val current = prefs.sourceTags.ifEmpty { SyncedPreferences.DEFAULT_TAGS }
            if (current.none { it.equals(clean, ignoreCase = true) }) {
                mediaRepository.saveSyncedPreferences(
                    userId = currentUserId,
                    sourceTags = current + clean,
                    customPlaylists = prefs.customPlaylists,
                    includeSpecials = prefs.includeSpecials,
                    autoCheckReleases = prefs.autoCheckReleases
                )
            }
        }
    }

    fun removeSourceTag(tag: String) {
        viewModelScope.launch {
            val prefs = syncedPreferences.value
            val current = prefs.sourceTags.ifEmpty { SyncedPreferences.DEFAULT_TAGS }
            val updated = current.filterNot { it.equals(tag, ignoreCase = true) }
            mediaRepository.saveSyncedPreferences(
                userId = currentUserId,
                sourceTags = updated,
                customPlaylists = prefs.customPlaylists,
                includeSpecials = prefs.includeSpecials,
                autoCheckReleases = prefs.autoCheckReleases
            )
        }
    }

    fun setIncludeSpecials(include: Boolean) {
        viewModelScope.launch {
            val prefs = syncedPreferences.value
            mediaRepository.saveSyncedPreferences(
                userId = currentUserId,
                sourceTags = prefs.sourceTags,
                customPlaylists = prefs.customPlaylists,
                includeSpecials = include,
                autoCheckReleases = prefs.autoCheckReleases
            )
        }
    }

    fun setAutoCheckReleases(enabled: Boolean) {
        viewModelScope.launch {
            val prefs = syncedPreferences.value
            mediaRepository.saveSyncedPreferences(
                userId = currentUserId,
                sourceTags = prefs.sourceTags,
                customPlaylists = prefs.customPlaylists,
                includeSpecials = prefs.includeSpecials,
                autoCheckReleases = enabled
            )
        }
    }

    fun exportBackupJson(): String = BackupService.serializeToJson(currentItems())

    fun importBackupJson(jsonText: String) {
        viewModelScope.launch {
            try {
                val parsed = BackupService.deserializeFromJson(jsonText)
                if (parsed.isEmpty()) {
                    _events.emit(VaultEvent.Message("No valid media items found in backup file"))
                    return@launch
                }
                mediaRepository.importBackupItems(
                    userId = currentUserId,
                    importedItems = parsed,
                    existingItems = currentItems()
                ).onSuccess { added ->
                    _events.emit(
                        VaultEvent.Message(
                            "Imported $added new title(s) (${parsed.size - added} duplicate(s) skipped)"
                        )
                    )
                }.onFailure { err ->
                    _events.emit(VaultEvent.Message(err.localizedMessage ?: "Import failed"))
                }
            } catch (e: Exception) {
                _events.emit(VaultEvent.Message("Invalid backup JSON: ${e.localizedMessage ?: "parse error"}"))
            }
        }
    }

    private companion object {
        const val TAG = "WatchVaultVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
