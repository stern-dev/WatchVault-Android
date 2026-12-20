package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.HourglassEmpty
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.MediaBucket
import com.example.model.MediaCategory
import com.example.model.MediaItem
import com.example.notifications.ReleaseNotificationHelper
import com.example.ui.VaultSortOption
import com.example.ui.components.CalendarReleaseEntry
import com.example.ui.components.GlassSurface
import com.example.ui.components.MediaCard
import com.example.ui.components.ReleaseQuickActionSheet
import com.example.ui.components.ResetFiltersPrompt
import com.example.ui.components.VaultFilterSortBar
import com.example.ui.components.WaitingReleaseCalendarView
import com.example.ui.components.filterAndSortMediaItems
import com.example.ui.components.glassSpecularBorder
import com.example.ui.theme.VaultCrimson
import com.example.ui.theme.VaultIndigo
import com.example.ui.theme.VaultTextMuted
import com.example.ui.theme.VaultTextPrimary

private enum class WaitingViewMode {
    LIST,
    CALENDAR
}

@Composable
fun WaitingTab(
    items: List<MediaItem>,
    returningWatchingItems: List<MediaItem> = emptyList(),
    selectedCategory: MediaCategory?,
    availableTags: List<String>,
    selectedPlaylist: String? = null,
    availablePlaylists: List<String> = emptyList(),
    isCheckingReleases: Boolean,
    reminderHour: Int = 9,
    reminderMinute: Int = 0,
    selectedItemIds: Set<String>,
    onToggleSelection: (String) -> Unit,
    onSelectCategory: (MediaCategory?) -> Unit,
    onSelectPlaylist: (String?) -> Unit = {},
    onManagePlaylists: (() -> Unit)? = null,
    onCheckForReleases: (List<MediaItem>) -> Unit,
    onMoveToWatching: (MediaItem) -> Unit,
    onPlusOneEp: (MediaItem) -> Unit = {},
    onToggleAirDateReminder: (MediaItem) -> Unit = {},
    onStatusMessage: (String) -> Unit = {},
    onCardClick: (MediaItem) -> Unit,
    onEditDialogClick: (MediaItem) -> Unit,
    onSaveInlineNote: (MediaItem, String) -> Unit,
    onMoveToBucket: (MediaItem, MediaBucket) -> Unit,
    onDeleteItem: (MediaItem) -> Unit
) {
    val context = LocalContext.current
    var selectedSourceTag by remember { mutableStateOf<String?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var sortOption by remember { mutableStateOf(VaultSortOption.DEFAULT) }
    var viewMode by remember { mutableStateOf(WaitingViewMode.LIST) }
    var quickActionEntry by remember { mutableStateOf<CalendarReleaseEntry?>(null) }
    var pendingReminderItem by remember { mutableStateOf<MediaItem?>(null) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val target = pendingReminderItem
        pendingReminderItem = null
        if (granted && target != null) {
            onToggleAirDateReminder(target)
        } else if (!granted && target != null) {
            onStatusMessage("Notification permission is required for air-day status bar alerts.")
        }
    }

    val handleReminderToggle: (MediaItem) -> Unit = { targetItem ->
        val wantingToEnable = !targetItem.airDateReminderEnabled
        if (wantingToEnable &&
            !ReleaseNotificationHelper.hasNotificationPermission(context) &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
        ) {
            pendingReminderItem = targetItem
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            onToggleAirDateReminder(targetItem)
        }
    }

    val selectionMode = selectedItemIds.isNotEmpty()

    val allTags = remember(availableTags, items, returningWatchingItems) {
        (availableTags + (items + returningWatchingItems).mapNotNull {
            it.sourceTag.takeIf { t -> t.isNotBlank() }
        }).distinct()
    }
    val allPlaylists = remember(availablePlaylists, items, returningWatchingItems) {
        val merged = mutableListOf<String>()
        (availablePlaylists + (items + returningWatchingItems).flatMap { it.playlists }).forEach { name ->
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
            bucket = MediaBucket.WAITING,
            selectedCategory = selectedCategory,
            selectedSourceTag = selectedSourceTag,
            searchQuery = searchQuery,
            sortOption = sortOption,
            selectedPlaylist = selectedPlaylist
        )
    }

    val filteredReturningWatching = remember(
        returningWatchingItems,
        selectedCategory,
        selectedSourceTag,
        selectedPlaylist,
        searchQuery,
        sortOption
    ) {
        filterAndSortMediaItems(
            items = returningWatchingItems,
            bucket = MediaBucket.WAITING,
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

    val syncTargets = remember(items, returningWatchingItems) {
        (items + returningWatchingItems).distinctBy { it.id }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        VaultFilterSortBar(
            bucket = MediaBucket.WAITING,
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

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = { onCheckForReleases(syncTargets) },
                enabled = !isCheckingReleases && syncTargets.isNotEmpty(),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("check_releases_button"),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = VaultIndigo,
                    contentColor = VaultTextPrimary
                )
            ) {
                if (isCheckingReleases) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = VaultTextPrimary,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Checking…", style = MaterialTheme.typography.labelLarge)
                } else {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Check Releases", style = MaterialTheme.typography.labelLarge)
                }
            }

            // Frosted List | Calendar Toggle
            GlassSurface(
                shape = RoundedCornerShape(12.dp),
                elevated = true
            ) {
                Row(
                    modifier = Modifier.padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val isList = viewMode == WaitingViewMode.LIST
                    val isCal = viewMode == WaitingViewMode.CALENDAR
                    GlassSurface(
                        onClick = { viewMode = WaitingViewMode.LIST },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("waiting_view_list"),
                        shape = RoundedCornerShape(8.dp),
                        tintColor = if (isList) VaultCrimson else null,
                        borderOverride = if (isList) glassSpecularBorder(accentGlow = VaultCrimson) else null
                    ) {
                        Row(
                            modifier = Modifier
                                .height(48.dp)
                                .padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ViewList,
                                contentDescription = "List view",
                                tint = if (isList) VaultTextPrimary else VaultTextMuted,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "List",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isList) VaultTextPrimary else VaultTextMuted
                            )
                        }
                    }
                    GlassSurface(
                        onClick = { viewMode = WaitingViewMode.CALENDAR },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("waiting_view_calendar"),
                        shape = RoundedCornerShape(8.dp),
                        tintColor = if (isCal) VaultCrimson else null,
                        borderOverride = if (isCal) glassSpecularBorder(accentGlow = VaultCrimson) else null
                    ) {
                        Row(
                            modifier = Modifier
                                .height(48.dp)
                                .padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CalendarMonth,
                                contentDescription = "Calendar view",
                                tint = if (isCal) VaultTextPrimary else VaultTextMuted,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Calendar",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isCal) VaultTextPrimary else VaultTextMuted
                            )
                        }
                    }
                }
            }
        }

        val showCalendarEmpty = viewMode == WaitingViewMode.CALENDAR &&
            filtered.isEmpty() &&
            filteredReturningWatching.isEmpty()
        val showListEmpty = viewMode == WaitingViewMode.LIST && filtered.isEmpty()

        if (showCalendarEmpty || showListEmpty) {
            EmptyBucketState(
                icon = Icons.Filled.HourglassEmpty,
                title = if (hasActiveFilters) "No Matching Titles" else "No Waiting Titles",
                subtitle = when {
                    hasActiveFilters -> "No waiting or returning titles match your active filters."
                    viewMode == WaitingViewMode.CALENDAR ->
                        "Shows between seasons, movie sequels, and returning shows in Watching appear on your calendar."
                    else ->
                        "Shows caught up between seasons and movies with upcoming sequels live here."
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
        } else if (viewMode == WaitingViewMode.CALENDAR) {
            WaitingReleaseCalendarView(
                waitingItems = filtered,
                returningWatchingItems = filteredReturningWatching,
                selectionMode = selectionMode,
                selectedItemIds = selectedItemIds,
                reminderHour = reminderHour,
                reminderMinute = reminderMinute,
                onToggleSelection = onToggleSelection,
                onOpenQuickActions = { entry -> quickActionEntry = entry },
                onToggleReminder = handleReminderToggle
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
                        bucket = MediaBucket.WAITING,
                        onCardClick = { onCardClick(item) },
                        onEditDialogClick = { onEditDialogClick(item) },
                        onSaveInlineNote = { note -> onSaveInlineNote(item, note) },
                        onMoveToBucket = { target -> onMoveToBucket(item, target) },
                        onDeleteClick = { onDeleteItem(item) },
                        onMoveToWatchingFromWaiting = { onMoveToWatching(item) },
                        selectionMode = selectionMode,
                        isSelected = selectedItemIds.contains(item.id),
                        onToggleSelect = { onToggleSelection(item.id) },
                        onLongPress = { onToggleSelection(item.id) }
                    )
                }
            }
        }
    }

    quickActionEntry?.let { entry ->
        val liveItem = (items + returningWatchingItems).firstOrNull { it.id == entry.item.id } ?: entry.item
        ReleaseQuickActionSheet(
            entry = entry.copy(item = liveItem),
            reminderHour = reminderHour,
            reminderMinute = reminderMinute,
            onToggleAirDateReminder = handleReminderToggle,
            onViewDetails = onCardClick,
            onMoveToWatching = onMoveToWatching,
            onPlusOneEp = onPlusOneEp,
            onStatusMessage = onStatusMessage,
            onDismiss = { quickActionEntry = null }
        )
    }
}
