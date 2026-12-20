package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.MediaBucket
import com.example.model.MediaCategory
import com.example.model.MediaItem
import com.example.ui.VaultSortOption
import com.example.ui.theme.VaultCrimson
import com.example.ui.theme.VaultEmerald
import com.example.ui.theme.VaultGlassSpecularStart
import com.example.ui.theme.VaultIndigo
import com.example.ui.theme.VaultIndigoSoft
import com.example.ui.theme.VaultSurface
import com.example.ui.theme.VaultTextMuted
import com.example.ui.theme.VaultTextPrimary
import com.example.ui.theme.VaultTextSecondary
import com.google.firebase.Timestamp

@Composable
fun VaultFilterSortBar(
    bucket: MediaBucket,
    selectedCategory: MediaCategory?,
    selectedSourceTag: String?,
    availableTags: List<String>,
    selectedPlaylist: String? = null,
    availablePlaylists: List<String> = emptyList(),
    searchQuery: String,
    sortOption: VaultSortOption,
    defaultSearchExpanded: Boolean = false,
    onSelectCategory: (MediaCategory?) -> Unit,
    onSelectSourceTag: (String?) -> Unit,
    onSelectPlaylist: (String?) -> Unit = {},
    onManagePlaylists: (() -> Unit)? = null,
    onSearchQueryChange: (String) -> Unit,
    onSelectSortOption: (VaultSortOption) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchExpanded by remember(bucket) { mutableStateOf(defaultSearchExpanded || searchQuery.isNotEmpty()) }
    var sortMenuExpanded by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxWidth()) {
        // Row 1: Category chips + Sort & Search controls
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(end = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LazyRow(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterChip(
                        selected = selectedCategory == null,
                        onClick = { onSelectCategory(null) },
                        label = { Text("All") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = VaultCrimson.copy(alpha = 0.85f),
                            selectedLabelColor = VaultTextPrimary,
                            containerColor = VaultSurface.copy(alpha = 0.58f),
                            labelColor = VaultTextSecondary
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selectedCategory == null,
                            borderColor = VaultGlassSpecularStart.copy(alpha = 0.35f),
                            selectedBorderColor = VaultCrimson
                        )
                    )
                }
                items(MediaCategory.entries) { category ->
                    FilterChip(
                        selected = selectedCategory == category,
                        onClick = { onSelectCategory(if (selectedCategory == category) null else category) },
                        label = { Text(category.value) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = VaultCrimson.copy(alpha = 0.85f),
                            selectedLabelColor = VaultTextPrimary,
                            containerColor = VaultSurface.copy(alpha = 0.58f),
                            labelColor = VaultTextSecondary
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selectedCategory == category,
                            borderColor = VaultGlassSpecularStart.copy(alpha = 0.35f),
                            selectedBorderColor = VaultCrimson
                        )
                    )
                }
            }

            Box {
                GlassSurface(
                    onClick = { sortMenuExpanded = true },
                    shape = RoundedCornerShape(10.dp),
                    elevated = sortOption == VaultSortOption.DEFAULT,
                    tintColor = if (sortOption != VaultSortOption.DEFAULT) VaultIndigo else null,
                    borderOverride = if (sortOption != VaultSortOption.DEFAULT) {
                        glassSpecularBorder(width = 1.dp, accentGlow = VaultIndigoSoft.copy(alpha = 0.8f))
                    } else null,
                    modifier = Modifier
                        .testTag("sort_menu_button_${bucket.value}")
                        .height(48.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .height(48.dp)
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Sort,
                            contentDescription = "Sort titles",
                            tint = if (sortOption != VaultSortOption.DEFAULT) VaultIndigoSoft else VaultTextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (sortOption == VaultSortOption.DEFAULT) "Sort" else sortOption.label.substringBefore(" "),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (sortOption != VaultSortOption.DEFAULT) VaultIndigoSoft else VaultTextSecondary,
                            maxLines = 1
                        )
                    }
                }

                DropdownMenu(
                    expanded = sortMenuExpanded,
                    onDismissRequest = { sortMenuExpanded = false }
                ) {
                    VaultSortOption.entries.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option.label) },
                            leadingIcon = if (sortOption == option) {
                                {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = null,
                                        tint = VaultIndigoSoft
                                    )
                                }
                            } else null,
                            onClick = {
                                sortMenuExpanded = false
                                onSelectSortOption(option)
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(4.dp))

            IconButton(
                onClick = {
                    if (searchExpanded && searchQuery.isNotEmpty()) {
                        onSearchQueryChange("")
                    }
                    searchExpanded = !searchExpanded
                },
                modifier = Modifier.testTag("toggle_local_search_${bucket.value}")
            ) {
                Icon(
                    imageVector = if (searchExpanded) Icons.Filled.Close else Icons.Filled.Search,
                    contentDescription = if (searchExpanded) "Close vault filter" else "Filter titles in tab",
                    tint = if (searchQuery.isNotBlank() || searchExpanded) VaultCrimson else VaultTextSecondary
                )
            }
        }

        // Row 2: Source Tag Filter Chips across all tabs
        if (availableTags.isNotEmpty()) {
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterChip(
                        selected = selectedSourceTag == null,
                        onClick = { onSelectSourceTag(null) },
                        label = { Text("All Sources") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = VaultIndigo.copy(alpha = 0.85f),
                            selectedLabelColor = VaultTextPrimary,
                            containerColor = VaultSurface.copy(alpha = 0.58f),
                            labelColor = VaultTextSecondary
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selectedSourceTag == null,
                            borderColor = VaultGlassSpecularStart.copy(alpha = 0.35f),
                            selectedBorderColor = VaultIndigoSoft
                        )
                    )
                }
                items(availableTags) { tag ->
                    val isTagSelected = selectedSourceTag.equals(tag, ignoreCase = true)
                    FilterChip(
                        selected = isTagSelected,
                        onClick = {
                            onSelectSourceTag(if (isTagSelected) null else tag)
                        },
                        label = { Text(tag) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = VaultIndigo.copy(alpha = 0.85f),
                            selectedLabelColor = VaultTextPrimary,
                            containerColor = VaultSurface.copy(alpha = 0.58f),
                            labelColor = VaultTextSecondary
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = isTagSelected,
                            borderColor = VaultGlassSpecularStart.copy(alpha = 0.35f),
                            selectedBorderColor = VaultIndigoSoft
                        )
                    )
                }
            }
        }

        // Row 2b: Custom Playlist Filter Chips
        if (availablePlaylists.isNotEmpty() || selectedPlaylist != null) {
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterChip(
                        selected = selectedPlaylist == null,
                        onClick = { onSelectPlaylist(null) },
                        label = { Text("All Lists") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.PlaylistPlay,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = VaultEmerald.copy(alpha = 0.82f),
                            selectedLabelColor = VaultTextPrimary,
                            selectedLeadingIconColor = VaultTextPrimary,
                            containerColor = VaultSurface.copy(alpha = 0.58f),
                            labelColor = VaultTextSecondary,
                            iconColor = VaultEmerald
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selectedPlaylist == null,
                            borderColor = VaultGlassSpecularStart.copy(alpha = 0.35f),
                            selectedBorderColor = VaultEmerald
                        )
                    )
                }
                items(availablePlaylists) { playlist ->
                    val isPlaylistSelected = selectedPlaylist.equals(playlist, ignoreCase = true)
                    FilterChip(
                        selected = isPlaylistSelected,
                        onClick = {
                            onSelectPlaylist(if (isPlaylistSelected) null else playlist)
                        },
                        label = { Text(playlist) },
                        modifier = Modifier.testTag("playlist_chip_${bucket.value}_$playlist"),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = VaultEmerald.copy(alpha = 0.82f),
                            selectedLabelColor = VaultTextPrimary,
                            containerColor = VaultSurface.copy(alpha = 0.58f),
                            labelColor = VaultTextSecondary
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = isPlaylistSelected,
                            borderColor = VaultGlassSpecularStart.copy(alpha = 0.35f),
                            selectedBorderColor = VaultEmerald
                        )
                    )
                }
                if (onManagePlaylists != null) {
                    item {
                        FilterChip(
                            selected = false,
                            onClick = onManagePlaylists,
                            label = { Text("+ Lists") },
                            modifier = Modifier.testTag("manage_playlists_chip_${bucket.value}"),
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = VaultSurface.copy(alpha = 0.58f),
                                labelColor = VaultIndigoSoft
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = false,
                                borderColor = VaultIndigoSoft.copy(alpha = 0.4f)
                            )
                        )
                    }
                }
            }
        }

        // Row 3: Expandable In-Vault Search Input
        AnimatedVisibility(visible = searchExpanded) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = {
                    Text(
                        text = "Filter ${bucket.label.lowercase()} by title, note, or franchise…",
                        color = VaultTextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                singleLine = true,
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = null,
                        tint = VaultTextSecondary
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Clear filter text",
                                tint = VaultTextSecondary
                            )
                        }
                    }
                },
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = VaultSurface.copy(alpha = 0.72f),
                    unfocusedContainerColor = VaultSurface.copy(alpha = 0.58f),
                    focusedBorderColor = VaultCrimson,
                    unfocusedBorderColor = VaultGlassSpecularStart.copy(alpha = 0.35f),
                    focusedTextColor = VaultTextPrimary,
                    unfocusedTextColor = VaultTextPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .testTag("local_filter_input_${bucket.value}")
            )
        }
    }
}

@Composable
fun ResetFiltersPrompt(
    onResetFilters: () -> Unit,
    modifier: Modifier = Modifier
) {
    TextButton(
        onClick = onResetFilters,
        modifier = modifier.testTag("reset_vault_filters_button")
    ) {
        Icon(
            imageVector = Icons.Filled.RestartAlt,
            contentDescription = null,
            tint = VaultIndigoSoft,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text("Reset Filters", color = VaultIndigoSoft)
    }
}

fun filterAndSortMediaItems(
    items: List<MediaItem>,
    bucket: MediaBucket,
    selectedCategory: MediaCategory?,
    selectedSourceTag: String?,
    searchQuery: String,
    sortOption: VaultSortOption,
    selectedPlaylist: String? = null
): List<MediaItem> {
    val q = searchQuery.trim()
    val filtered = items.filter { item ->
        val catOk = selectedCategory == null || item.categoryEnum() == selectedCategory
        val tagOk = selectedSourceTag == null || item.sourceTag.equals(selectedSourceTag, ignoreCase = true)
        val playlistOk = selectedPlaylist == null || item.playlists.any {
            it.equals(selectedPlaylist, ignoreCase = true)
        }
        val queryOk = q.isEmpty() ||
            item.title.contains(q, ignoreCase = true) ||
            item.memoryNote.contains(q, ignoreCase = true) ||
            item.collectionName.orEmpty().contains(q, ignoreCase = true) ||
            item.sequelInfo.orEmpty().contains(q, ignoreCase = true) ||
            item.personalReview.contains(q, ignoreCase = true) ||
            item.playlists.any { it.contains(q, ignoreCase = true) }
        catOk && tagOk && playlistOk && queryOk
    }

    return when (sortOption) {
        VaultSortOption.DEFAULT -> when (bucket) {
            MediaBucket.WATCHING -> filtered.sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
            MediaBucket.WAITING -> filtered.sortedWith(
                compareByDescending<MediaItem> { it.hasNewUpdate }
                    .thenBy { it.nextReleaseDate.isNullOrBlank() }
                    .thenBy { it.nextReleaseDate ?: "9999-12-31" }
            )
            MediaBucket.UP_NEXT -> filtered.sortedWith(
                compareByDescending<MediaItem> { it.pinned }
                    .thenByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
            )
            MediaBucket.WATCHED -> filtered.sortedByDescending { it.watchedOrder ?: 0 }
        }
        VaultSortOption.RECENT -> filtered.sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
        VaultSortOption.TITLE_AZ -> filtered.sortedBy { it.title.lowercase() }
        VaultSortOption.PROGRESS_OR_DATE -> when (bucket) {
            MediaBucket.WATCHING -> filtered.sortedByDescending { it.progressFraction() }
            MediaBucket.WAITING -> filtered.sortedWith(
                compareBy<MediaItem> { it.nextReleaseDate.isNullOrBlank() }
                    .thenBy { it.nextReleaseDate ?: "9999-12-31" }
            )
            MediaBucket.UP_NEXT, MediaBucket.WATCHED -> filtered.sortedByDescending { it.releaseYear }
        }
        VaultSortOption.RATING -> filtered.sortedWith(
            compareByDescending<MediaItem> { it.personalRating }
                .thenByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
        )
    }
}
