package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.MediaBucket
import com.example.model.MediaCategory
import com.example.model.MediaItem
import com.example.ui.VaultSortOption
import com.example.ui.components.MediaCard
import com.example.ui.components.RatingFilter
import com.example.ui.components.ResetFiltersPrompt
import com.example.ui.components.VaultFilterSortBar
import com.example.ui.components.extractAvailableGenres
import com.example.ui.components.extractAvailableYears
import com.example.ui.components.filterAndSortMediaItems

@Composable
fun WatchedTab(
    items: List<MediaItem>,
    selectedCategory: MediaCategory?,
    availableTags: List<String>,
    selectedPlaylist: String? = null,
    availablePlaylists: List<String> = emptyList(),
    selectedItemIds: Set<String>,
    activeDetailItemId: String? = null,
    compactDensity: Boolean = false,
    allVaultItems: List<MediaItem> = emptyList(),
    sharedSearchQuery: String? = null,
    onSharedSearchQueryChange: ((String) -> Unit)? = null,
    onJumpToBucket: ((MediaBucket) -> Unit)? = null,
    onToggleSelection: (String) -> Unit,
    onSelectCategory: (MediaCategory?) -> Unit,
    onSelectPlaylist: (String?) -> Unit = {},
    onManagePlaylists: (() -> Unit)? = null,
    onRewatchClick: (MediaItem) -> Unit,
    onCardClick: (MediaItem) -> Unit,
    onEditDialogClick: (MediaItem) -> Unit,
    onSaveInlineNote: (MediaItem, String) -> Unit,
    onMoveToBucket: (MediaItem, MediaBucket) -> Unit,
    onDeleteItem: (MediaItem) -> Unit
) {
    val selectionMode = selectedItemIds.isNotEmpty()
    var selectedSourceTag by remember { mutableStateOf<String?>(null) }
    var selectedGenre by remember { mutableStateOf<String?>(null) }
    var selectedRatingFilter by remember { mutableStateOf(RatingFilter.ALL) }
    var selectedYear by remember { mutableStateOf<String?>(null) }
    var localSearchFilter by remember { mutableStateOf("") }
    val localFilter = sharedSearchQuery ?: localSearchFilter
    val updateSearchFilter: (String) -> Unit = onSharedSearchQueryChange ?: { localSearchFilter = it }
    var sortOption by remember { mutableStateOf(VaultSortOption.DEFAULT) }

    val allTags = remember(availableTags, items) {
        (availableTags + items.mapNotNull { it.sourceTag.takeIf { t -> t.isNotBlank() } }).distinct()
    }
    val allGenres = remember(items) { extractAvailableGenres(items) }
    val allYears = remember(items) { extractAvailableYears(items, MediaBucket.WATCHED) }
    val allPlaylists = remember(availablePlaylists, items) {
        val merged = mutableListOf<String>()
        (availablePlaylists + items.flatMap { it.playlists }).forEach { name ->
            val clean = name.trim()
            if (clean.isNotEmpty() && merged.none { it.equals(clean, ignoreCase = true) }) {
                merged.add(clean)
            }
        }
        merged
    }

    val filtered = remember(
        items,
        selectedCategory,
        selectedSourceTag,
        selectedPlaylist,
        selectedGenre,
        selectedRatingFilter,
        selectedYear,
        localFilter,
        sortOption
    ) {
        filterAndSortMediaItems(
            items = items,
            bucket = MediaBucket.WATCHED,
            selectedCategory = selectedCategory,
            selectedSourceTag = selectedSourceTag,
            searchQuery = localFilter,
            sortOption = sortOption,
            selectedPlaylist = selectedPlaylist,
            selectedGenre = selectedGenre,
            selectedRatingFilter = selectedRatingFilter,
            selectedYear = selectedYear
        )
    }

    val hasActiveFilters = selectedCategory != null ||
        selectedSourceTag != null ||
        selectedPlaylist != null ||
        selectedGenre != null ||
        selectedRatingFilter != RatingFilter.ALL ||
        selectedYear != null ||
        localFilter.isNotBlank()

    Column(modifier = Modifier.fillMaxSize()) {
        VaultFilterSortBar(
            bucket = MediaBucket.WATCHED,
            selectedCategory = selectedCategory,
            selectedSourceTag = selectedSourceTag,
            availableTags = allTags,
            selectedPlaylist = selectedPlaylist,
            availablePlaylists = allPlaylists,
            selectedGenre = selectedGenre,
            availableGenres = allGenres,
            selectedRatingFilter = selectedRatingFilter,
            selectedYear = selectedYear,
            availableYears = allYears,
            searchQuery = localFilter,
            sortOption = sortOption,
            defaultSearchExpanded = true,
            allVaultItems = allVaultItems,
            onJumpToBucket = onJumpToBucket,
            onSelectCategory = onSelectCategory,
            onSelectSourceTag = { selectedSourceTag = it },
            onSelectPlaylist = onSelectPlaylist,
            onSelectGenre = { selectedGenre = it },
            onSelectRatingFilter = { selectedRatingFilter = it },
            onSelectYear = { selectedYear = it },
            onManagePlaylists = onManagePlaylists,
            onSearchQueryChange = updateSearchFilter,
            onSelectSortOption = { sortOption = it }
        )

        if (filtered.isEmpty()) {
            EmptyBucketState(
                icon = Icons.Filled.History,
                title = stringResource(
                    if (hasActiveFilters) R.string.tab_watched_empty_filtered_title
                    else R.string.tab_watched_empty_title
                ),
                subtitle = when {
                    localFilter.isNotBlank() -> stringResource(R.string.tab_watched_empty_search_subtitle, localFilter)
                    hasActiveFilters -> stringResource(R.string.tab_watched_empty_filtered_subtitle)
                    else -> stringResource(R.string.tab_watched_empty_subtitle)
                },
                action = if (hasActiveFilters) {
                    {
                        ResetFiltersPrompt(
                            onResetFilters = {
                                onSelectCategory(null)
                                onSelectPlaylist(null)
                                selectedSourceTag = null
                                selectedGenre = null
                                selectedRatingFilter = RatingFilter.ALL
                                selectedYear = null
                                updateSearchFilter("")
                            }
                        )
                    }
                } else null
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 8.dp,
                    bottom = if (selectionMode) 96.dp else 12.dp
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(filtered, key = { it.id }) { item ->
                    MediaCard(
                        item = item,
                        bucket = MediaBucket.WATCHED,
                        onCardClick = { onCardClick(item) },
                        onEditDialogClick = { onEditDialogClick(item) },
                        onSaveInlineNote = { note -> onSaveInlineNote(item, note) },
                        onMoveToBucket = { target -> onMoveToBucket(item, target) },
                        onDeleteClick = { onDeleteItem(item) },
                        onRewatchClick = { onRewatchClick(item) },
                        selectionMode = selectionMode,
                        isSelected = selectedItemIds.contains(item.id),
                        isActiveDetail = activeDetailItemId == item.id,
                        compactDensity = compactDensity,
                        onToggleSelect = { onToggleSelection(item.id) },
                        onLongPress = { onToggleSelection(item.id) }
                    )
                }
            }
        }
    }
}
