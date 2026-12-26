package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.PlayCircleOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.MediaBucket
import com.example.model.MediaCategory
import com.example.model.MediaItem
import com.example.ui.VaultSortOption
import com.example.ui.components.GlassSurface
import com.example.ui.components.MediaCard
import com.example.ui.components.RatingFilter
import com.example.ui.components.ResetFiltersPrompt
import com.example.ui.components.VaultFilterSortBar
import com.example.ui.components.extractAvailableGenres
import com.example.ui.components.extractAvailableYears
import com.example.ui.components.filterAndSortMediaItems
import com.example.ui.components.glassSpecularBorder
import com.example.ui.theme.VaultCrimson
import com.example.ui.theme.VaultIndigo
import com.example.ui.theme.VaultIndigoSoft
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
    activeDetailItemId: String? = null,
    compactDensity: Boolean = false,
    allVaultItems: List<MediaItem> = emptyList(),
    sharedSearchQuery: String? = null,
    onSharedSearchQueryChange: ((String) -> Unit)? = null,
    onJumpToBucket: ((MediaBucket) -> Unit)? = null,
    showLogEpHint: Boolean = false,
    onOpenAddTitle: (() -> Unit)? = null,
    onDismissLogEpHint: () -> Unit = {},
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
    var selectedGenre by remember { mutableStateOf<String?>(null) }
    var selectedRatingFilter by remember { mutableStateOf(RatingFilter.ALL) }
    var selectedYear by remember { mutableStateOf<String?>(null) }
    var localSearchQuery by remember { mutableStateOf("") }
    val searchQuery = sharedSearchQuery ?: localSearchQuery
    val updateSearchQuery: (String) -> Unit = onSharedSearchQueryChange ?: { localSearchQuery = it }
    var sortOption by remember { mutableStateOf(VaultSortOption.DEFAULT) }

    val allTags = remember(availableTags, items) {
        (availableTags + items.mapNotNull { it.sourceTag.takeIf { t -> t.isNotBlank() } }).distinct()
    }
    val allGenres = remember(items) { extractAvailableGenres(items) }
    val allYears = remember(items) { extractAvailableYears(items, MediaBucket.WATCHING) }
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
            bucket = MediaBucket.WATCHING,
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
            bucket = MediaBucket.WATCHING,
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

        if (filtered.isEmpty()) {
            EmptyBucketState(
                icon = Icons.Filled.PlayCircleOutline,
                title = stringResource(
                    if (hasActiveFilters) R.string.tab_watching_empty_filtered_title
                    else R.string.tab_watching_empty_title
                ),
                subtitle = stringResource(
                    if (hasActiveFilters) R.string.tab_watching_empty_filtered_subtitle
                    else R.string.tab_watching_empty_subtitle
                ),
                action = when {
                    hasActiveFilters -> {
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
                    }
                    onOpenAddTitle != null -> {
                        {
                            Spacer(modifier = Modifier.height(6.dp))
                            Button(
                                onClick = onOpenAddTitle,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("onboarding_add_first_title_button"),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = VaultCrimson,
                                    contentColor = VaultTextPrimary
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.onboarding_add_first_title_cta),
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                    else -> null
                }
            )
        } else {
            AnimatedVisibility(
                visible = showLogEpHint && !selectionMode,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                GlassSurface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .testTag("onboarding_log_ep_hint_card"),
                    shape = RoundedCornerShape(14.dp),
                    elevated = true,
                    tintColor = VaultIndigo.copy(alpha = 0.22f),
                    borderOverride = glassSpecularBorder(width = 1.dp, accentGlow = VaultIndigo.copy(alpha = 0.55f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lightbulb,
                            contentDescription = null,
                            tint = VaultIndigoSoft,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.onboarding_log_ep_title),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = VaultTextPrimary
                            )
                            Text(
                                text = stringResource(R.string.onboarding_log_ep_body),
                                style = MaterialTheme.typography.bodySmall,
                                color = VaultTextSecondary
                            )
                        }
                        TextButton(
                            onClick = onDismissLogEpHint,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("onboarding_log_ep_got_it")
                        ) {
                            Text(
                                text = stringResource(R.string.onboarding_got_it),
                                color = VaultIndigoSoft,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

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
