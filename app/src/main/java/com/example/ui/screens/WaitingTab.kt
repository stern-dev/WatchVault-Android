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
import androidx.compose.material.icons.filled.NotificationsActive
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.MediaBucket
import com.example.model.MediaCategory
import com.example.model.MediaItem
import com.example.notifications.ReleaseNotificationHelper
import com.example.ui.VaultSortOption
import com.example.ui.components.CalendarReleaseEntry
import com.example.ui.components.GlassSurface
import com.example.ui.components.MediaCard
import com.example.ui.components.RatingFilter
import com.example.ui.components.ReleaseQuickActionSheet
import com.example.ui.components.ResetFiltersPrompt
import com.example.ui.components.VaultFilterSortBar
import com.example.ui.components.WaitingReleaseCalendarView
import com.example.ui.components.WaitingRemindersView
import com.example.ui.components.extractAvailableGenres
import com.example.ui.components.extractAvailableYears
import com.example.ui.components.filterAndSortMediaItems
import com.example.ui.components.glassSpecularBorder
import com.example.ui.theme.VaultCrimson
import com.example.ui.theme.VaultIndigo
import com.example.ui.theme.VaultTextMuted
import com.example.ui.theme.VaultTextPrimary

private enum class WaitingViewMode {
    LIST,
    CALENDAR,
    REMINDERS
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
    dayBeforeReminderEnabled: Boolean = false,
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
    onCheckForReleases: (List<MediaItem>) -> Unit,
    onMoveToWatching: (MediaItem) -> Unit,
    onPlusOneEp: (MediaItem) -> Unit = {},
    onToggleAirDateReminder: (MediaItem) -> Unit = {},
    onSetReminderTime: (Int, Int) -> Unit = { _, _ -> },
    onToggleDayBeforeReminder: (Boolean) -> Unit = {},
    onBulkArmReminders: (List<MediaItem>) -> Unit = {},
    onStatusMessage: (String) -> Unit = {},
    onCardClick: (MediaItem) -> Unit,
    onEditDialogClick: (MediaItem) -> Unit,
    onSaveInlineNote: (MediaItem, String) -> Unit,
    onMoveToBucket: (MediaItem, MediaBucket) -> Unit,
    onDeleteItem: (MediaItem) -> Unit
) {
    val context = LocalContext.current
    var selectedSourceTag by remember { mutableStateOf<String?>(null) }
    var selectedGenre by remember { mutableStateOf<String?>(null) }
    var selectedRatingFilter by remember { mutableStateOf(RatingFilter.ALL) }
    var selectedYear by remember { mutableStateOf<String?>(null) }
    var localSearchQuery by remember { mutableStateOf("") }
    val searchQuery = sharedSearchQuery ?: localSearchQuery
    val updateSearchQuery: (String) -> Unit = onSharedSearchQueryChange ?: { localSearchQuery = it }
    var sortOption by remember { mutableStateOf(VaultSortOption.DEFAULT) }
    var viewMode by remember { mutableStateOf(WaitingViewMode.LIST) }
    var quickActionEntry by remember { mutableStateOf<CalendarReleaseEntry?>(null) }
    var pendingReminderItem by remember { mutableStateOf<MediaItem?>(null) }
    var pendingBulkArmItems by remember { mutableStateOf<List<MediaItem>?>(null) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val target = pendingReminderItem
        val bulkTargets = pendingBulkArmItems
        pendingReminderItem = null
        pendingBulkArmItems = null
        if (granted) {
            if (target != null) {
                onToggleAirDateReminder(target)
            }
            if (!bulkTargets.isNullOrEmpty()) {
                onBulkArmReminders(bulkTargets)
            }
        } else if (target != null || !bulkTargets.isNullOrEmpty()) {
            onStatusMessage(context.getString(R.string.tab_waiting_permission_required))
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

    val handleBulkArm: (List<MediaItem>) -> Unit = { candidates ->
        if (!ReleaseNotificationHelper.hasNotificationPermission(context) &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
        ) {
            pendingBulkArmItems = candidates
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            onBulkArmReminders(candidates)
        }
    }

    val selectionMode = selectedItemIds.isNotEmpty()

    val allTags = remember(availableTags, items, returningWatchingItems) {
        (availableTags + (items + returningWatchingItems).mapNotNull {
            it.sourceTag.takeIf { t -> t.isNotBlank() }
        }).distinct()
    }
    val allGenres = remember(items, returningWatchingItems) {
        extractAvailableGenres(items + returningWatchingItems)
    }
    val allYears = remember(items, returningWatchingItems) {
        extractAvailableYears(items + returningWatchingItems, MediaBucket.WAITING)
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
            bucket = MediaBucket.WAITING,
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

    val filteredReturningWatching = remember(
        returningWatchingItems,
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
            items = returningWatchingItems,
            bucket = MediaBucket.WAITING,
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

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (viewMode != WaitingViewMode.REMINDERS) {
                Button(
                    onClick = { onCheckForReleases(syncTargets) },
                    enabled = !isCheckingReleases && syncTargets.isNotEmpty(),
                    modifier = Modifier
                        .fillMaxWidth()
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
                        Text(
                            text = stringResource(R.string.tab_waiting_checking_dates),
                            style = MaterialTheme.typography.labelLarge
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.tab_waiting_check_releases),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }

            // Frosted 3-way List | Calendar | Reminders Toggle
            GlassSurface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                elevated = true
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val isList = viewMode == WaitingViewMode.LIST
                    val isCal = viewMode == WaitingViewMode.CALENDAR
                    val isRem = viewMode == WaitingViewMode.REMINDERS
                    GlassSurface(
                        onClick = { viewMode = WaitingViewMode.LIST },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("waiting_view_list"),
                        shape = RoundedCornerShape(8.dp),
                        tintColor = if (isList) VaultCrimson else null,
                        borderOverride = if (isList) glassSpecularBorder(accentGlow = VaultCrimson) else null
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ViewList,
                                contentDescription = stringResource(R.string.tab_waiting_view_list_cd),
                                tint = if (isList) VaultTextPrimary else VaultTextMuted,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = stringResource(R.string.tab_waiting_view_list),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isList) VaultTextPrimary else VaultTextMuted,
                                maxLines = 1
                            )
                        }
                    }
                    GlassSurface(
                        onClick = { viewMode = WaitingViewMode.CALENDAR },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("waiting_view_calendar"),
                        shape = RoundedCornerShape(8.dp),
                        tintColor = if (isCal) VaultCrimson else null,
                        borderOverride = if (isCal) glassSpecularBorder(accentGlow = VaultCrimson) else null
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CalendarMonth,
                                contentDescription = stringResource(R.string.tab_waiting_view_calendar_cd),
                                tint = if (isCal) VaultTextPrimary else VaultTextMuted,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = stringResource(R.string.tab_waiting_view_calendar),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isCal) VaultTextPrimary else VaultTextMuted,
                                maxLines = 1
                            )
                        }
                    }
                    GlassSurface(
                        onClick = { viewMode = WaitingViewMode.REMINDERS },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("waiting_view_reminders"),
                        shape = RoundedCornerShape(8.dp),
                        tintColor = if (isRem) VaultCrimson else null,
                        borderOverride = if (isRem) glassSpecularBorder(accentGlow = VaultCrimson) else null
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.NotificationsActive,
                                contentDescription = stringResource(R.string.tab_waiting_view_reminders_cd),
                                tint = if (isRem) VaultTextPrimary else VaultTextMuted,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = stringResource(R.string.tab_waiting_view_reminders),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isRem) VaultTextPrimary else VaultTextMuted,
                                maxLines = 1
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

        if (viewMode == WaitingViewMode.REMINDERS) {
            WaitingRemindersView(
                waitingItems = filtered,
                returningWatchingItems = filteredReturningWatching,
                reminderHour = reminderHour,
                reminderMinute = reminderMinute,
                dayBeforeEnabled = dayBeforeReminderEnabled,
                isCheckingReleases = isCheckingReleases,
                onSetReminderTime = onSetReminderTime,
                onToggleDayBefore = onToggleDayBeforeReminder,
                onToggleItemReminder = handleReminderToggle,
                onBulkArmDated = handleBulkArm,
                onSyncDates = onCheckForReleases,
                onItemClick = onCardClick
            )
        } else if (showCalendarEmpty || showListEmpty) {
            EmptyBucketState(
                icon = Icons.Filled.HourglassEmpty,
                title = stringResource(
                    if (hasActiveFilters) R.string.tab_waiting_empty_filtered_title
                    else R.string.tab_waiting_empty_title
                ),
                subtitle = when {
                    hasActiveFilters -> stringResource(R.string.tab_waiting_empty_filtered_subtitle)
                    viewMode == WaitingViewMode.CALENDAR ->
                        stringResource(R.string.tab_waiting_empty_calendar_subtitle)
                    else ->
                        stringResource(R.string.tab_waiting_empty_list_subtitle)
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
                                updateSearchQuery("")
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
                        isActiveDetail = activeDetailItemId == item.id,
                        compactDensity = compactDensity,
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
