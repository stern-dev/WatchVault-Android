package com.example.ui.controllers

import com.example.data.firestore.EpisodeAdvanceResult
import com.example.data.firestore.MediaRepository
import com.example.data.preferences.UserPreferencesRepository
import com.example.model.MediaBucket
import com.example.model.MediaCategory
import com.example.model.MediaItem
import com.example.model.SeasonNote
import com.example.model.SyncedPreferences
import com.example.notifications.AirDateReminderScheduler
import com.example.ui.VaultEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Handles media item mutations (episode progress, bucket moves, notes, ratings, pinning,
 * rewatches, deletes), multi-select batch operations, playlists, and synced preferences.
 */
class LibraryController(
    private val scope: CoroutineScope,
    private val mediaRepository: MediaRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val currentUserId: String,
    private val getCurrentItems: () -> List<MediaItem>,
    private val getSyncedPreferences: () -> SyncedPreferences,
    private val nextWatchedOrder: () -> Int,
    private val emitEvent: suspend (VaultEvent) -> Unit
) {
    private val _selectedItemIds = MutableStateFlow<Set<String>>(emptySet())
    val selectedItemIds: StateFlow<Set<String>> = _selectedItemIds.asStateFlow()

    fun incrementEpisode(item: MediaItem) {
        scope.launch {
            if (item.mediaType == "movie") {
                moveToBucket(item, MediaBucket.WATCHED)
                return@launch
            }
            mediaRepository.incrementEpisode(currentUserId, item)
                .onSuccess { result ->
                    when (result) {
                        is EpisodeAdvanceResult.Advanced -> Unit
                        is EpisodeAdvanceResult.SeasonFinishedPrompt -> {
                            emitEvent(VaultEvent.SeasonCompleted(result.item))
                        }
                    }
                }
                .onFailure { err ->
                    emitEvent(VaultEvent.Message(err.localizedMessage ?: "Could not update episode"))
                }
        }
    }

    fun decrementEpisode(item: MediaItem) {
        if (item.mediaType == "movie") return
        scope.launch {
            mediaRepository.decrementEpisode(currentUserId, item)
                .onFailure { err ->
                    emitEvent(VaultEvent.Message(err.localizedMessage ?: "Could not undo episode"))
                }
        }
    }

    fun setSeasonAndEpisode(item: MediaItem, season: Int, episode: Int) {
        scope.launch {
            mediaRepository.setSeasonAndEpisode(
                userId = currentUserId,
                item = item,
                season = season,
                episode = episode
            ).onSuccess {
                val s = season.toString().padStart(2, '0')
                val e = episode.toString().padStart(2, '0')
                emitEvent(VaultEvent.Message("${item.title} set to S$s E$e"))
            }.onFailure { err ->
                emitEvent(VaultEvent.Message(err.localizedMessage ?: "Could not jump to episode"))
            }
        }
    }

    fun toggleEpisodeWatched(item: MediaItem, season: Int, episode: Int) {
        if (item.mediaType != "tv") return
        scope.launch {
            mediaRepository.toggleEpisodeWatched(
                userId = currentUserId,
                item = item,
                season = season,
                episode = episode
            ).onFailure { err ->
                emitEvent(VaultEvent.Message(err.localizedMessage ?: "Could not update episode checklist"))
            }
        }
    }

    fun setSeasonWatchedState(item: MediaItem, season: Int, episodeCount: Int, markWatched: Boolean) {
        if (item.mediaType != "tv") return
        scope.launch {
            mediaRepository.setSeasonWatchedState(
                userId = currentUserId,
                item = item,
                season = season,
                episodeCount = episodeCount,
                markWatched = markWatched
            ).onSuccess {
                val label = if (markWatched) "Marked Season $season watched" else "Cleared Season $season progress"
                emitEvent(VaultEvent.Message(label))
            }.onFailure { err ->
                emitEvent(VaultEvent.Message(err.localizedMessage ?: "Could not update season checklist"))
            }
        }
    }

    fun updateInlineMemoryNote(item: MediaItem, memoryNote: String) {
        scope.launch {
            mediaRepository.updateInlineMemoryNote(
                userId = currentUserId,
                itemId = item.id,
                memoryNote = memoryNote
            ).onSuccess {
                emitEvent(VaultEvent.Message("Note saved"))
            }.onFailure { err ->
                emitEvent(VaultEvent.Message(err.localizedMessage ?: "Failed to save note"))
            }
        }
    }

    fun togglePinned(item: MediaItem) {
        scope.launch {
            val nextPinned = !item.pinned
            mediaRepository.togglePinned(currentUserId, item.id, nextPinned)
                .onSuccess {
                    val label = if (nextPinned) "Pinned \"${item.title}\" to top" else "Unpinned \"${item.title}\""
                    emitEvent(VaultEvent.Message(label))
                }
                .onFailure { err ->
                    emitEvent(VaultEvent.Message(err.localizedMessage ?: "Failed to update pin"))
                }
        }
    }

    fun rewatchItem(item: MediaItem) {
        val snapshot = item.copy()
        scope.launch {
            mediaRepository.rewatchItem(currentUserId, item)
                .onSuccess {
                    emitEvent(
                        VaultEvent.Message(
                            text = "Started rewatch #${item.rewatchCount + 1} for \"${item.title}\"",
                            actionLabel = "Undo",
                            undoAction = { restoreSnapshotItems(listOf(snapshot), "Restored \"${snapshot.title}\"") }
                        )
                    )
                }
                .onFailure { err ->
                    emitEvent(VaultEvent.Message(err.localizedMessage ?: "Failed to start rewatch"))
                }
        }
    }

    fun updatePersonalFeedback(
        item: MediaItem,
        personalRating: Int,
        personalReview: String,
        seasonNotes: List<SeasonNote>
    ) {
        scope.launch {
            mediaRepository.updatePersonalFeedback(
                userId = currentUserId,
                itemId = item.id,
                personalRating = personalRating,
                personalReview = personalReview,
                seasonNotes = seasonNotes
            ).onSuccess {
                emitEvent(VaultEvent.Message("Saved feedback for \"${item.title}\""))
            }.onFailure { err ->
                emitEvent(VaultEvent.Message(err.localizedMessage ?: "Failed to save rating & notes"))
            }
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
        scope.launch {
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
                emitEvent(VaultEvent.Message("Saved changes for ${item.title}"))
            }.onFailure { err ->
                emitEvent(VaultEvent.Message(err.localizedMessage ?: "Failed to save changes"))
            }
        }
    }

    fun toggleItemPlaylist(item: MediaItem, playlistName: String) {
        val clean = playlistName.trim().take(50)
        if (clean.isEmpty()) return
        scope.launch {
            val exists = item.playlists.any { it.equals(clean, ignoreCase = true) }
            val updated = if (exists) {
                item.playlists.filterNot { it.equals(clean, ignoreCase = true) }
            } else {
                (item.playlists + clean).distinct().take(20)
            }
            mediaRepository.updateItemPlaylists(currentUserId, item.id, updated)
                .onSuccess {
                    val msg = if (exists) "Removed from \"$clean\"" else "Added to \"$clean\""
                    emitEvent(VaultEvent.Message(msg))
                }
                .onFailure { err ->
                    emitEvent(VaultEvent.Message(err.localizedMessage ?: "Could not update playlist"))
                }
        }
    }

    fun moveToBucket(
        item: MediaItem,
        targetBucket: MediaBucket,
        resetToStart: Boolean = false
    ) {
        val snapshot = item.copy()
        val previousBucket = item.bucketEnum()
        scope.launch {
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
                val canUndo = previousBucket != targetBucket || resetToStart
                emitEvent(
                    VaultEvent.Message(
                        text = "Moved \"${item.title}\" to ${targetBucket.label}",
                        actionLabel = if (canUndo) "Undo" else null,
                        undoAction = if (canUndo) {
                            { restoreSnapshotItems(listOf(snapshot), "Returned \"${snapshot.title}\" to ${previousBucket.label}") }
                        } else null
                    )
                )
            }.onFailure { err ->
                emitEvent(VaultEvent.Message(err.localizedMessage ?: "Failed to move item"))
            }
        }
    }

    fun deleteItem(item: MediaItem) {
        val snapshot = item.copy()
        scope.launch {
            mediaRepository.deleteItem(currentUserId, item.id)
                .onSuccess {
                    AirDateReminderScheduler.cancelForItem(preferencesRepository.appContext, item.id)
                    emitEvent(
                        VaultEvent.Message(
                            text = "Removed \"${item.title}\" from vault",
                            actionLabel = "Undo",
                            undoAction = { restoreSnapshotItems(listOf(snapshot), "Restored \"${snapshot.title}\"") }
                        )
                    )
                }
                .onFailure { err ->
                    emitEvent(VaultEvent.Message(err.localizedMessage ?: "Failed to remove item"))
                }
        }
    }

    private fun restoreSnapshotItems(snapshots: List<MediaItem>, successMessage: String) {
        if (snapshots.isEmpty()) return
        scope.launch {
            mediaRepository.restoreItems(currentUserId, snapshots)
                .onSuccess {
                    emitEvent(VaultEvent.Message(successMessage))
                }
                .onFailure { err ->
                    emitEvent(VaultEvent.Message(err.localizedMessage ?: "Could not undo action"))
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
        val targets = getCurrentItems().filter { ids.contains(it.id) }
        if (targets.isEmpty()) return
        val snapshots = targets.map { it.copy() }
        scope.launch {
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
                emitEvent(
                    VaultEvent.Message(
                        text = "Moved $count title(s) to ${targetBucket.label}",
                        actionLabel = "Undo",
                        undoAction = { restoreSnapshotItems(snapshots, "Restored $count title(s) to previous tabs") }
                    )
                )
            }.onFailure { err ->
                emitEvent(VaultEvent.Message(err.localizedMessage ?: "Batch move failed"))
            }
        }
    }

    fun batchApplySourceTag(sourceTag: String) {
        val ids = _selectedItemIds.value
        val targets = getCurrentItems().filter { ids.contains(it.id) }
        if (targets.isEmpty()) return
        scope.launch {
            mediaRepository.batchUpdateSourceTag(
                userId = currentUserId,
                items = targets,
                sourceTag = sourceTag
            ).onSuccess { count ->
                _selectedItemIds.value = emptySet()
                val label = if (sourceTag.isBlank()) "Cleared tag" else "Tagged \"$sourceTag\""
                emitEvent(VaultEvent.Message("$label on $count title(s)"))
            }.onFailure { err ->
                emitEvent(VaultEvent.Message(err.localizedMessage ?: "Batch tag update failed"))
            }
        }
    }

    fun batchAssignPlaylist(playlistName: String, add: Boolean = true) {
        val ids = _selectedItemIds.value
        val targets = getCurrentItems().filter { ids.contains(it.id) }
        if (targets.isEmpty()) return
        scope.launch {
            mediaRepository.batchAssignPlaylist(
                userId = currentUserId,
                items = targets,
                playlistName = playlistName,
                add = add
            ).onSuccess { count ->
                _selectedItemIds.value = emptySet()
                val verb = if (add) "Added" else "Removed"
                emitEvent(VaultEvent.Message("$verb \"$playlistName\" for $count title(s)"))
            }.onFailure { err ->
                emitEvent(VaultEvent.Message(err.localizedMessage ?: "Batch playlist update failed"))
            }
        }
    }

    fun batchDeleteSelected() {
        val ids = _selectedItemIds.value.toList()
        if (ids.isEmpty()) return
        val snapshots = getCurrentItems().filter { ids.contains(it.id) }.map { it.copy() }
        scope.launch {
            mediaRepository.batchDeleteItems(currentUserId, ids)
                .onSuccess { count ->
                    ids.forEach { AirDateReminderScheduler.cancelForItem(preferencesRepository.appContext, it) }
                    _selectedItemIds.value = emptySet()
                    emitEvent(
                        VaultEvent.Message(
                            text = "Removed $count title(s) from vault",
                            actionLabel = if (snapshots.isNotEmpty()) "Undo" else null,
                            undoAction = if (snapshots.isNotEmpty()) {
                                { restoreSnapshotItems(snapshots, "Restored ${snapshots.size} title(s)") }
                            } else null
                        )
                    )
                }
                .onFailure { err ->
                    emitEvent(VaultEvent.Message(err.localizedMessage ?: "Batch delete failed"))
                }
        }
    }

    fun createPlaylist(name: String) {
        val clean = name.trim().take(50)
        if (clean.isEmpty()) return
        scope.launch {
            val prefs = getSyncedPreferences()
            val current = prefs.customPlaylists
            if (current.none { it.equals(clean, ignoreCase = true) }) {
                mediaRepository.saveSyncedPreferences(
                    userId = currentUserId,
                    sourceTags = prefs.sourceTags,
                    customPlaylists = (current + clean).take(30),
                    includeSpecials = prefs.includeSpecials,
                    autoCheckReleases = prefs.autoCheckReleases
                ).onSuccess {
                    emitEvent(VaultEvent.Message("Created playlist \"$clean\""))
                }
            } else {
                emitEvent(VaultEvent.Message("Playlist \"$clean\" already exists"))
            }
        }
    }

    fun deletePlaylist(name: String) {
        scope.launch {
            val prefs = getSyncedPreferences()
            val updated = prefs.customPlaylists.filterNot { it.equals(name, ignoreCase = true) }
            mediaRepository.saveSyncedPreferences(
                userId = currentUserId,
                sourceTags = prefs.sourceTags,
                customPlaylists = updated,
                includeSpecials = prefs.includeSpecials,
                autoCheckReleases = prefs.autoCheckReleases
            )
            val taggedItems = getCurrentItems().filter { item ->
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
            emitEvent(VaultEvent.Message("Removed playlist \"$name\""))
        }
    }

    fun addSourceTag(tag: String) {
        val clean = tag.trim().take(60)
        if (clean.isEmpty()) return
        scope.launch {
            val prefs = getSyncedPreferences()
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
        scope.launch {
            val prefs = getSyncedPreferences()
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
        scope.launch {
            val prefs = getSyncedPreferences()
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
        scope.launch {
            val prefs = getSyncedPreferences()
            mediaRepository.saveSyncedPreferences(
                userId = currentUserId,
                sourceTags = prefs.sourceTags,
                customPlaylists = prefs.customPlaylists,
                includeSpecials = prefs.includeSpecials,
                autoCheckReleases = enabled
            )
        }
    }
}
