package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayCircleOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.model.MediaBucket
import com.example.model.MediaCategory
import com.example.model.MediaItem
import com.example.ui.VaultSortOption
import com.example.ui.components.MediaCard
import com.example.ui.components.ResetFiltersPrompt
import com.example.ui.components.VaultFilterSortBar
import com.example.ui.components.filterAndSortMediaItems
import com.example.ui.theme.VaultTextMuted
import com.example.ui.theme.VaultTextPrimary
import com.example.ui.theme.VaultTextSecondary

@Composable
fun WatchingTab(
    items: List<MediaItem>,
    selectedCategory: MediaCategory?,
    availableTags: List<String>,
    selectedPlaylist: String? = null,
    availablePlaylists: List<String> = emptyList(),
    selectedItemIds: Set<String>,
    onToggleSelection: (String) -> Unit,
    onSelectCategory: (MediaCategory?) -> Unit,
    onSelectPlaylist: (String?) -> Unit = {},
    onManagePlaylists: (() -> Unit)? = null,
    onPlusOneEp: (MediaItem) -> Unit,
    onMinusOneEp: (MediaItem) -> Unit,
    onOpenEpisodePicker: (MediaItem) -> Unit,
    onCardClick: (MediaItem) -> Unit,
    onEditDialogClick: (MediaItem) -> Unit,
    onSaveInlineNote: (MediaItem, String) -> Unit,
    onMoveToBucket: (MediaItem, MediaBucket) -> Unit,
    onDeleteItem: (MediaItem) -> Unit
) {
    val selectionMode = selectedItemIds.isNotEmpty()
    var selectedSourceTag by remember { mutableStateOf<String?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var sortOption by remember { mutableStateOf(VaultSortOption.DEFAULT) }

    val allTags = remember(availableTags, items) {
        (availableTags + items.mapNotNull { it.sourceTag.takeIf { t -> t.isNotBlank() } }).distinct()
    }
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

    val filtered = remember(items, selectedCategory, selectedSourceTag, selectedPlaylist, searchQuery, sortOption) {
        filterAndSortMediaItems(
            items = items,
            bucket = MediaBucket.WATCHING,
            selectedCategory = selectedCategory,
            selectedSourceTag = selectedSourceTag,
            searchQuery = searchQuery,
            sortOption = sortOption,
            selectedPlaylist = selectedPlaylist
        )
    }

    val hasActiveFilters = selectedCategory != null ||
        selectedSourceTag != null ||
        selectedPlaylist != null ||
        searchQuery.isNotBlank()

    Column(modifier = Modifier.fillMaxSize()) {
        VaultFilterSortBar(
            bucket = MediaBucket.WATCHING,
            selectedCategory = selectedCategory,
            selectedSourceTag = selectedSourceTag,
            availableTags = allTags,
            selectedPlaylist = selectedPlaylist,
            availablePlaylists = allPlaylists,
            searchQuery = searchQuery,
            sortOption = sortOption,
            onSelectCategory = onSelectCategory,
            onSelectSourceTag = { selectedSourceTag = it },
            onSelectPlaylist = onSelectPlaylist,
            onManagePlaylists = onManagePlaylists,
            onSearchQueryChange = { searchQuery = it },
            onSelectSortOption = { sortOption = it }
        )

        if (filtered.isEmpty()) {
            EmptyBucketState(
                icon = Icons.Filled.PlayCircleOutline,
                title = if (hasActiveFilters) "No Matching Titles" else "Nothing in Watching",
                subtitle = if (hasActiveFilters) {
                    "No currently watching titles match your active filters."
                } else {
                    "Tap the search bar above to add a show, anime, or movie you're currently watching."
                },
                action = if (hasActiveFilters) {
                    {
                        ResetFiltersPrompt(
                            onResetFilters = {
                                onSelectCategory(null)
                                onSelectPlaylist(null)
                                selectedSourceTag = null
                                searchQuery = ""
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
                        bucket = MediaBucket.WATCHING,
                        onCardClick = { onCardClick(item) },
                        onEditDialogClick = { onEditDialogClick(item) },
                        onSaveInlineNote = { note -> onSaveInlineNote(item, note) },
                        onMoveToBucket = { target -> onMoveToBucket(item, target) },
                        onDeleteClick = { onDeleteItem(item) },
                        onPlusOneEp = { onPlusOneEp(item) },
                        onMinusOneEp = { onMinusOneEp(item) },
                        onOpenEpisodePicker = { onOpenEpisodePicker(item) },
                        selectionMode = selectionMode,
                        isSelected = selectedItemIds.contains(item.id),
                        onToggleSelect = { onToggleSelection(item.id) },
                        onLongPress = { onToggleSelection(item.id) }
                    )
                }
            }
        }
    }
}

@Composable
fun EmptyBucketState(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    action: (@Composable () -> Unit)? = null
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = VaultTextMuted,
                modifier = Modifier.size(48.dp)
            )
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = VaultTextPrimary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = VaultTextSecondary,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            if (action != null) {
                Spacer(modifier = Modifier.height(10.dp))
                action()
            }
        }
    }
}
