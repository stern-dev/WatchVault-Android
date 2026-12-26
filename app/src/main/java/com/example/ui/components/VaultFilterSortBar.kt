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
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.example.R
import com.example.model.MediaBucket
import com.example.model.MediaCategory
import com.example.model.MediaItem
import com.example.ui.VaultSortOption
import com.example.ui.theme.VaultAmber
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
import java.util.Calendar

enum class RatingFilter(val labelResId: Int) {
    ALL(R.string.filter_rating_all),
    FIVE_STARS(R.string.filter_rating_5),
    FOUR_PLUS(R.string.filter_rating_4_plus),
    THREE_PLUS(R.string.filter_rating_3_plus),
    UNRATED(R.string.filter_rating_unrated)
}

@Composable
fun VaultFilterSortBar(
    bucket: MediaBucket,
    selectedCategory: MediaCategory?,
    selectedSourceTag: String?,
    availableTags: List<String>,
    selectedPlaylist: String? = null,
    availablePlaylists: List<String> = emptyList(),
    selectedGenre: String? = null,
    availableGenres: List<String> = emptyList(),
    selectedRatingFilter: RatingFilter = RatingFilter.ALL,
    selectedYear: String? = null,
    availableYears: List<String> = emptyList(),
    searchQuery: String,
    sortOption: VaultSortOption,
    defaultSearchExpanded: Boolean = false,
    allVaultItems: List<MediaItem> = emptyList(),
    onJumpToBucket: ((MediaBucket) -> Unit)? = null,
    onSelectCategory: (MediaCategory?) -> Unit,
    onSelectSourceTag: (String?) -> Unit,
    onSelectPlaylist: (String?) -> Unit = {},
    onSelectGenre: (String?) -> Unit = {},
    onSelectRatingFilter: (RatingFilter) -> Unit = {},
    onSelectYear: (String?) -> Unit = {},
    onManagePlaylists: (() -> Unit)? = null,
    onSearchQueryChange: (String) -> Unit,
    onSelectSortOption: (VaultSortOption) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchExpanded by remember(bucket) { mutableStateOf(defaultSearchExpanded || searchQuery.isNotEmpty()) }
    val extraFilterCount = (if (selectedGenre != null) 1 else 0) +
        (if (selectedRatingFilter != RatingFilter.ALL) 1 else 0) +
        (if (selectedYear != null) 1 else 0)
    var moreFiltersExpanded by remember(bucket) { mutableStateOf(extraFilterCount > 0) }
    var sortMenuExpanded by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current
    val otherBucketMatches = remember(
        allVaultItems,
        bucket,
        searchQuery,
        selectedCategory,
        selectedSourceTag,
        selectedPlaylist,
        selectedGenre,
        selectedRatingFilter,
        selectedYear
    ) {
        if (onJumpToBucket == null || allVaultItems.isEmpty() || searchQuery.isBlank()) {
            emptyList()
        } else {
            computeOtherBucketMatchCounts(
                allItems = allVaultItems,
                currentBucket = bucket,
                searchQuery = searchQuery,
                selectedCategory = selectedCategory,
                selectedSourceTag = selectedSourceTag,
                selectedPlaylist = selectedPlaylist,
                selectedGenre = selectedGenre,
                selectedRatingFilter = selectedRatingFilter,
                selectedYear = selectedYear
            )
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        // Row 1: Category chips + Filters toggle + Sort & Search controls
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
                        label = { Text(stringResource(R.string.filter_all)) },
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
                item {
                    val moreCd = stringResource(R.string.filter_more_cd)
                    FilterChip(
                        selected = moreFiltersExpanded || extraFilterCount > 0,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            moreFiltersExpanded = !moreFiltersExpanded
                        },
                        label = {
                            Text(
                                if (extraFilterCount > 0) {
                                    stringResource(R.string.filter_more_count, extraFilterCount)
                                } else {
                                    stringResource(R.string.filter_more)
                                }
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Tune,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = VaultAmber.copy(alpha = 0.24f),
                            selectedLabelColor = VaultAmber,
                            selectedLeadingIconColor = VaultAmber,
                            containerColor = VaultSurface.copy(alpha = 0.58f),
                            labelColor = VaultTextSecondary,
                            iconColor = VaultTextSecondary
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = moreFiltersExpanded || extraFilterCount > 0,
                            borderColor = VaultGlassSpecularStart.copy(alpha = 0.35f),
                            selectedBorderColor = VaultAmber.copy(alpha = 0.7f)
                        ),
                        modifier = Modifier
                            .semantics { contentDescription = moreCd }
                            .testTag("toggle_more_filters_${bucket.value}")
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
                            contentDescription = stringResource(R.string.filter_sort_cd),
                            tint = if (sortOption != VaultSortOption.DEFAULT) VaultIndigoSoft else VaultTextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (sortOption == VaultSortOption.DEFAULT) {
                                stringResource(R.string.filter_sort)
                            } else {
                                sortOption.label.substringBefore(" ")
                            },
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
                    contentDescription = stringResource(
                        if (searchExpanded) R.string.filter_close_cd else R.string.filter_open_cd
                    ),
                    tint = if (searchQuery.isNotBlank() || searchExpanded) VaultCrimson else VaultTextSecondary
                )
            }
        }

        // Collapsible Extra Filters: Genre, Rating, and Year
        AnimatedVisibility(visible = moreFiltersExpanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("extra_filters_panel_${bucket.value}")
            ) {
                // Rating Row
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    item {
                        Text(
                            text = stringResource(R.string.filter_rating_label),
                            style = MaterialTheme.typography.labelSmall,
                            color = VaultTextMuted
                        )
                    }
                    items(RatingFilter.entries) { ratingOption ->
                        val isSelected = selectedRatingFilter == ratingOption
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelectRatingFilter(if (isSelected && ratingOption != RatingFilter.ALL) RatingFilter.ALL else ratingOption)
                            },
                            label = { Text(stringResource(ratingOption.labelResId)) },
                            modifier = Modifier.testTag("rating_filter_chip_${bucket.value}_${ratingOption.name}"),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = VaultAmber.copy(alpha = 0.28f),
                                selectedLabelColor = VaultAmber,
                                containerColor = VaultSurface.copy(alpha = 0.58f),
                                labelColor = VaultTextSecondary
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = isSelected,
                                borderColor = VaultGlassSpecularStart.copy(alpha = 0.3f),
                                selectedBorderColor = VaultAmber
                            )
                        )
                    }
                    if (extraFilterCount > 0) {
                        item {
                            FilterChip(
                                selected = false,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelectGenre(null)
                                    onSelectRatingFilter(RatingFilter.ALL)
                                    onSelectYear(null)
                                },
                                label = { Text(stringResource(R.string.filter_clear_extra)) },
                                modifier = Modifier.testTag("clear_extra_filters_${bucket.value}"),
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = VaultSurface.copy(alpha = 0.58f),
                                    labelColor = VaultCrimson
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = false,
                                    borderColor = VaultCrimson.copy(alpha = 0.4f)
                                )
                            )
                        }
                    }
                }

                // Genre Row
                if (availableGenres.isNotEmpty() || selectedGenre != null) {
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        item {
                            Text(
                                text = stringResource(R.string.filter_genre_label),
                                style = MaterialTheme.typography.labelSmall,
                                color = VaultTextMuted
                            )
                        }
                        item {
                            FilterChip(
                                selected = selectedGenre == null,
                                onClick = { onSelectGenre(null) },
                                label = { Text(stringResource(R.string.filter_all_genres)) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = VaultIndigo.copy(alpha = 0.78f),
                                    selectedLabelColor = VaultTextPrimary,
                                    containerColor = VaultSurface.copy(alpha = 0.58f),
                                    labelColor = VaultTextSecondary
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = selectedGenre == null,
                                    borderColor = VaultGlassSpecularStart.copy(alpha = 0.3f),
                                    selectedBorderColor = VaultIndigoSoft
                                )
                            )
                        }
                        items(availableGenres, key = { it }) { genre ->
                            val isSelected = selectedGenre.equals(genre, ignoreCase = true)
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelectGenre(if (isSelected) null else genre)
                                },
                                label = { Text(genre) },
                                modifier = Modifier.testTag("genre_filter_chip_${bucket.value}_$genre"),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = VaultIndigo.copy(alpha = 0.78f),
                                    selectedLabelColor = VaultTextPrimary,
                                    containerColor = VaultSurface.copy(alpha = 0.58f),
                                    labelColor = VaultTextSecondary
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = isSelected,
                                    borderColor = VaultGlassSpecularStart.copy(alpha = 0.3f),
                                    selectedBorderColor = VaultIndigoSoft
                                )
                            )
                        }
                    }
                }

                // Year Row
                if (availableYears.isNotEmpty() || selectedYear != null) {
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        item {
                            Text(
                                text = stringResource(
                                    if (bucket == MediaBucket.WATCHED) R.string.filter_year_watched_label
                                    else R.string.filter_year_label
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = VaultTextMuted
                            )
                        }
                        item {
                            FilterChip(
                                selected = selectedYear == null,
                                onClick = { onSelectYear(null) },
                                label = { Text(stringResource(R.string.filter_all_years)) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = VaultEmerald.copy(alpha = 0.75f),
                                    selectedLabelColor = VaultTextPrimary,
                                    containerColor = VaultSurface.copy(alpha = 0.58f),
                                    labelColor = VaultTextSecondary
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = selectedYear == null,
                                    borderColor = VaultGlassSpecularStart.copy(alpha = 0.3f),
                                    selectedBorderColor = VaultEmerald
                                )
                            )
                        }
                        items(availableYears, key = { it }) { year ->
                            val isSelected = selectedYear == year
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelectYear(if (isSelected) null else year)
                                },
                                label = { Text(year) },
                                modifier = Modifier.testTag("year_filter_chip_${bucket.value}_$year"),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = VaultEmerald.copy(alpha = 0.75f),
                                    selectedLabelColor = VaultTextPrimary,
                                    containerColor = VaultSurface.copy(alpha = 0.58f),
                                    labelColor = VaultTextSecondary
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = isSelected,
                                    borderColor = VaultGlassSpecularStart.copy(alpha = 0.3f),
                                    selectedBorderColor = VaultEmerald
                                )
                            )
                        }
                    }
                }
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
                        label = { Text(stringResource(R.string.filter_all_sources)) },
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
                        label = { Text(stringResource(R.string.filter_all_lists)) },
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
                            label = { Text(stringResource(R.string.filter_manage_lists)) },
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
                        text = stringResource(R.string.filter_placeholder, bucket.label.lowercase()),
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
                                contentDescription = stringResource(R.string.filter_clear_cd),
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

        // Row 4: Cross-tab Quick Jump matches when filtering
        AnimatedVisibility(visible = otherBucketMatches.isNotEmpty() && onJumpToBucket != null) {
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("quick_jump_row_${bucket.value}"),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                item {
                    Text(
                        text = stringResource(R.string.quick_jump_also_in),
                        style = MaterialTheme.typography.labelMedium,
                        color = VaultTextSecondary
                    )
                }
                items(otherBucketMatches, key = { it.first.value }) { (targetBucket, matchCount) ->
                    val jumpCd = stringResource(R.string.quick_jump_bucket_cd, targetBucket.label, matchCount)
                    FilterChip(
                        selected = false,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onJumpToBucket?.invoke(targetBucket)
                        },
                        label = {
                            Text(stringResource(R.string.quick_jump_bucket_count, targetBucket.label, matchCount))
                        },
                        trailingIcon = {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp)
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = VaultIndigo.copy(alpha = 0.2f),
                            labelColor = VaultIndigoSoft,
                            iconColor = VaultIndigoSoft
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = false,
                            borderColor = VaultIndigoSoft.copy(alpha = 0.5f)
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .semantics { contentDescription = jumpCd }
                            .testTag("quick_jump_bucket_${targetBucket.value}")
                    )
                }
            }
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
        Text(stringResource(R.string.filter_reset), color = VaultIndigoSoft)
    }
}

fun extractAvailableGenres(items: List<MediaItem>): List<String> =
    items.flatMap { it.genres }
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinctBy { it.lowercase() }
        .sortedBy { it.lowercase() }

fun extractFilterYear(item: MediaItem, bucket: MediaBucket): String? {
    if (bucket == MediaBucket.WATCHED) {
        val ts = item.completedAt ?: item.updatedAt
        if (ts != null) {
            val cal = Calendar.getInstance()
            cal.time = ts.toDate()
            val y = cal.get(Calendar.YEAR)
            if (y in 1900..2100) return y.toString()
        }
    }
    return item.releaseYear.trim().take(4).takeIf { it.length == 4 && it.all(Char::isDigit) }
}

fun extractAvailableYears(items: List<MediaItem>, bucket: MediaBucket): List<String> =
    items.mapNotNull { extractFilterYear(it, bucket) }
        .distinct()
        .sortedDescending()

fun itemMatchesRatingFilter(item: MediaItem, filter: RatingFilter): Boolean = when (filter) {
    RatingFilter.ALL -> true
    RatingFilter.FIVE_STARS -> item.personalRating >= 5
    RatingFilter.FOUR_PLUS -> item.personalRating >= 4
    RatingFilter.THREE_PLUS -> item.personalRating >= 3
    RatingFilter.UNRATED -> item.personalRating <= 0
}

fun filterAndSortMediaItems(
    items: List<MediaItem>,
    bucket: MediaBucket,
    selectedCategory: MediaCategory?,
    selectedSourceTag: String?,
    searchQuery: String,
    sortOption: VaultSortOption,
    selectedPlaylist: String? = null,
    selectedGenre: String? = null,
    selectedRatingFilter: RatingFilter = RatingFilter.ALL,
    selectedYear: String? = null
): List<MediaItem> {
    val q = searchQuery.trim()
    val filtered = items.filter { item ->
        val catOk = selectedCategory == null || item.categoryEnum() == selectedCategory
        val tagOk = selectedSourceTag == null || item.sourceTag.equals(selectedSourceTag, ignoreCase = true)
        val playlistOk = selectedPlaylist == null || item.playlists.any {
            it.equals(selectedPlaylist, ignoreCase = true)
        }
        val genreOk = selectedGenre == null || item.genres.any {
            it.trim().equals(selectedGenre, ignoreCase = true)
        }
        val ratingOk = itemMatchesRatingFilter(item, selectedRatingFilter)
        val yearOk = selectedYear == null || extractFilterYear(item, bucket) == selectedYear
        val queryOk = q.isEmpty() ||
            item.title.contains(q, ignoreCase = true) ||
            item.memoryNote.contains(q, ignoreCase = true) ||
            item.collectionName.orEmpty().contains(q, ignoreCase = true) ||
            item.sequelInfo.orEmpty().contains(q, ignoreCase = true) ||
            item.personalReview.contains(q, ignoreCase = true) ||
            item.genres.any { it.contains(q, ignoreCase = true) } ||
            item.playlists.any { it.contains(q, ignoreCase = true) }
        catOk && tagOk && playlistOk && genreOk && ratingOk && yearOk && queryOk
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

/**
 * Counts how many titles match the current search query (and active category/tag/playlist/genre/rating/year filters)
 * in every bucket other than [currentBucket], preserving canonical tab order for quick jump chips.
 */
fun computeOtherBucketMatchCounts(
    allItems: List<MediaItem>,
    currentBucket: MediaBucket,
    searchQuery: String,
    selectedCategory: MediaCategory?,
    selectedSourceTag: String?,
    selectedPlaylist: String?,
    selectedGenre: String? = null,
    selectedRatingFilter: RatingFilter = RatingFilter.ALL,
    selectedYear: String? = null
): List<Pair<MediaBucket, Int>> {
    if (searchQuery.trim().isEmpty()) return emptyList()
    val otherBuckets = listOf(
        MediaBucket.WATCHING,
        MediaBucket.WAITING,
        MediaBucket.UP_NEXT,
        MediaBucket.WATCHED
    ).filter { it != currentBucket }

    return otherBuckets.mapNotNull { targetBucket ->
        val bucketItems = allItems.filter { it.bucket == targetBucket.value }
        val matches = filterAndSortMediaItems(
            items = bucketItems,
            bucket = targetBucket,
            selectedCategory = selectedCategory,
            selectedSourceTag = selectedSourceTag,
            searchQuery = searchQuery,
            sortOption = VaultSortOption.DEFAULT,
            selectedPlaylist = selectedPlaylist,
            selectedGenre = selectedGenre,
            selectedRatingFilter = selectedRatingFilter,
            selectedYear = selectedYear
        )
        if (matches.isNotEmpty()) targetBucket to matches.size else null
    }
}
