package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.MediaBucket
import com.example.model.MediaCategory
import com.example.model.MediaItem
import com.example.ui.VaultSortOption
import com.example.ui.components.MediaCard
import com.example.ui.components.PickForMeSheet
import com.example.ui.components.RatingFilter
import com.example.ui.components.ResetFiltersPrompt
import com.example.ui.components.VaultFilterSortBar
import com.example.ui.components.extractAvailableGenres
import com.example.ui.components.extractAvailableYears
import com.example.ui.components.filterAndSortMediaItems
import com.example.ui.components.glassSpecularBorder
import com.example.ui.theme.VaultAmber
import com.example.ui.theme.VaultTextPrimary

@Composable
fun UpNextTab(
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
    onStartWatching: (MediaItem) -> Unit,
    onTogglePin: (MediaItem) -> Unit,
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
    var localSearchQuery by remember { mutableStateOf("") }
    val searchQuery = sharedSearchQuery ?: localSearchQuery
    val updateSearchQuery: (String) -> Unit = onSharedSearchQueryChange ?: { localSearchQuery = it }
    var sortOption by remember { mutableStateOf(VaultSortOption.DEFAULT) }
    var isRouletteOpen by remember { mutableStateOf(false) }

    val allTags = remember(availableTags, items) {
        (availableTags + items.mapNotNull { it.sourceTag.takeIf { t -> t.isNotBlank() } }).distinct()
    }
    val allGenres = remember(items) { extractAvailableGenres(items) }
    val allYears = remember(items) { extractAvailableYears(items, MediaBucket.UP_NEXT) }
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
        searchQuery,
        sortOption
    ) {
        filterAndSortMediaItems(
            items = items,
            bucket = MediaBucket.UP_NEXT,
            selectedCategory = selectedCategory,
            selectedSourceTag = selectedSourceTag,
            searchQuery = searchQuery,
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
        searchQuery.isNotBlank()

    Column(modifier = Modifier.fillMaxSize()) {
        VaultFilterSortBar(
            bucket = MediaBucket.UP_NEXT,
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
            searchQuery = searchQuery,
            sortOption = sortOption,
            allVaultItems = allVaultItems,
            onJumpToBucket = onJumpToBucket,
            onSelectCategory = onSelectCategory,
            onSelectSourceTag = { selectedSourceTag = it },
            onSelectPlaylist = onSelectPlaylist,
            onSelectGenre = { selectedGenre = it },
            onSelectRatingFilter = { selectedRatingFilter = it },
            onSelectYear = { selectedYear = it },
            onManagePlaylists = onManagePlaylists,
            onSearchQueryChange = updateSearchQuery,
            onSelectSortOption = { sortOption = it }
        )

        if (items.isNotEmpty() && !selectionMode) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.End
            ) {
                OutlinedButton(
                    onClick = { isRouletteOpen = true },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("pick_for_me_tonight_button"),
                    shape = RoundedCornerShape(12.dp),
                    border = glassSpecularBorder(accentGlow = VaultAmber.copy(alpha = 0.7f))
                ) {
                    Icon(
                        imageVector = Icons.Filled.Casino,
                        contentDescription = null,
                        tint = VaultAmber,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.tab_up_next_pick_tonight), color = VaultTextPrimary)
                }
            }
        }

        if (isRouletteOpen) {
            PickForMeSheet(
                items = items,
                initialCategory = selectedCategory,
                onStartWatching = { picked ->
                    isRouletteOpen = false
                    onStartWatching(picked)
                },
                onViewDetails = { picked ->
                    isRouletteOpen = false
                    onCardClick(picked)
                },
                onDismiss = { isRouletteOpen = false }
            )
        }

        if (filtered.isEmpty()) {
            EmptyBucketState(
                icon = Icons.Filled.BookmarkBorder,
                title = stringResource(
                    if (hasActiveFilters) R.string.tab_up_next_empty_filtered_title
                    else R.string.tab_up_next_empty_title
                ),
                subtitle = stringResource(
                    if (hasActiveFilters) R.string.tab_up_next_empty_filtered_subtitle
                    else R.string.tab_up_next_empty_subtitle
                ),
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
                                updateSearchQuery("")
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
                        bucket = MediaBucket.UP_NEXT,
                        onCardClick = { onCardClick(item) },
                        onEditDialogClick = { onEditDialogClick(item) },
                        onSaveInlineNote = { note -> onSaveInlineNote(item, note) },
                        onMoveToBucket = { target -> onMoveToBucket(item, target) },
                        onDeleteClick = { onDeleteItem(item) },
                        onStartWatching = { onStartWatching(item) },
                        onTogglePin = { onTogglePin(item) },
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
