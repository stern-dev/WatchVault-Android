package com.example.ui.controllers

import android.util.Log
import com.example.data.ai.AiPickMood
import com.example.data.ai.AiRecommendationService
import com.example.data.firestore.MediaRepository
import com.example.data.tmdb.TmdbBrowseGenre
import com.example.data.tmdb.TmdbBrowseMediaFilter
import com.example.data.tmdb.TmdbFranchisePart
import com.example.data.tmdb.TmdbResolvedDetails
import com.example.data.tmdb.TmdbSearchCandidate
import com.example.data.tmdb.TmdbService
import com.example.model.MediaBucket
import com.example.model.MediaCategory
import com.example.model.MediaItem
import com.example.ui.AiPicksUiState
import com.example.ui.RichDetailUiState
import com.example.ui.SearchUiState
import com.example.ui.VaultEvent
import com.example.ui.components.HydratedAiPick
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Coordinates TMDB search, trending/genre discovery, rich title detail hydration,
 * season episode loading, quick-add actions, and Gemini AI Watch Picks.
 */
class DiscoveryController(
    private val scope: CoroutineScope,
    private val mediaRepository: MediaRepository,
    private val tmdbService: TmdbService,
    private val aiRecommendationService: AiRecommendationService,
    private val currentUserId: String,
    private val getCurrentItems: () -> List<MediaItem>,
    private val findExistingItem: (Long, String?) -> MediaItem?,
    private val nextWatchedOrder: () -> Int,
    private val getIncludeSpecials: () -> Boolean,
    private val getStreamingRegion: () -> String,
    private val emitEvent: suspend (VaultEvent) -> Unit
) {
    private val _searchState = MutableStateFlow(SearchUiState())
    val searchState: StateFlow<SearchUiState> = _searchState.asStateFlow()

    private val _richDetailState = MutableStateFlow(RichDetailUiState())
    val richDetailState: StateFlow<RichDetailUiState> = _richDetailState.asStateFlow()

    private val _aiPicksState = MutableStateFlow(AiPicksUiState())
    val aiPicksState: StateFlow<AiPicksUiState> = _aiPicksState.asStateFlow()

    private var searchDebounceJob: Job? = null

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
        searchDebounceJob = scope.launch {
            delay(350)
            executeSearch(query)
        }
    }

    fun submitSearchNow() {
        searchDebounceJob?.cancel()
        val query = _searchState.value.query
        if (query.trim().isEmpty()) return
        scope.launch { executeSearch(query) }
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
        scope.launch {
            _searchState.value = _searchState.value.copy(
                selectedCandidate = candidate,
                isFetchingDetails = true,
                resolvedDetails = null
            )
            tmdbService.fetchFullDetails(
                tmdbId = candidate.tmdbId,
                mediaType = candidate.mediaType,
                includeSpecials = getIncludeSpecials()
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
        scope.launch {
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
        scope.launch {
            _aiPicksState.value = _aiPicksState.value.copy(
                selectedMood = mood,
                customPrompt = customPrompt,
                isLoading = true,
                loadingLabel = "Curating picks with Gemini…",
                error = null
            )
            try {
                val batch = aiRecommendationService.generateRecommendations(
                    vaultItems = getCurrentItems(),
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
            scope.launch {
                emitEvent(VaultEvent.Message("\"${existing.title}\" is already in ${existing.bucketEnum().label}"))
            }
            return
        }
        scope.launch {
            _aiPicksState.value = _aiPicksState.value.copy(addingTmdbId = candidate.tmdbId)
            _richDetailState.value = _richDetailState.value.copy(isAddingSequelId = candidate.tmdbId)
            val resolved = if (tmdbService.isApiKeyConfigured()) {
                tmdbService.fetchFullDetails(
                    tmdbId = candidate.tmdbId,
                    mediaType = candidate.mediaType,
                    includeSpecials = getIncludeSpecials()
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
                emitEvent(VaultEvent.Message("Added \"${item.title}\" to Up Next"))
            }.onFailure { err ->
                emitEvent(VaultEvent.Message(err.localizedMessage ?: "Failed to add item"))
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
        scope.launch {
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
                emitEvent(VaultEvent.Message("Saved \"${item.title}\" to ${bucket.label}"))
            }.onFailure { err ->
                emitEvent(VaultEvent.Message(err.localizedMessage ?: "Failed to save item"))
            }
        }
    }

    fun loadRichDetail(item: MediaItem) {
        _richDetailState.value = RichDetailUiState(
            itemId = item.id,
            isLoading = tmdbService.isApiKeyConfigured(),
            details = null,
            error = if (tmdbService.isApiKeyConfigured()) null else {
                "Add TMDB_PROXY_BASE_URL or TMDB_API_KEY in Secrets to load overviews, trailers, cast & streaming."
            }
        )
        if (!tmdbService.isApiKeyConfigured()) return

        scope.launch {
            tmdbService.fetchRichDetailInfo(
                tmdbId = item.tmdbId,
                mediaType = item.mediaType,
                regionOverride = getStreamingRegion()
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
        scope.launch {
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
            scope.launch {
                emitEvent(VaultEvent.Message("\"${part.title}\" is already in your vault"))
            }
            return
        }
        scope.launch {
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
                emitEvent(VaultEvent.Message("Added \"${item.title}\" to Up Next"))
            }.onFailure { err ->
                emitEvent(VaultEvent.Message(err.localizedMessage ?: "Failed to add sequel"))
            }
            _richDetailState.value = _richDetailState.value.copy(isAddingSequelId = null)
        }
    }

    private companion object {
        const val TAG = "DiscoveryController"
    }
}
