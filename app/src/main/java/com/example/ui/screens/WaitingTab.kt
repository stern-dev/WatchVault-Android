package com.example.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.HourglassEmpty
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.MediaBucket
import com.example.model.MediaCategory
import com.example.model.MediaItem
import com.example.ui.VaultSortOption
import com.example.ui.components.GlassSurface
import com.example.ui.components.MediaCard
import com.example.ui.components.PillBadge
import com.example.ui.components.PosterThumbnail
import com.example.ui.components.ResetFiltersPrompt
import com.example.ui.components.VaultFilterSortBar
import com.example.ui.components.filterAndSortMediaItems
import com.example.ui.components.glassSpecularBorder
import com.example.ui.theme.VaultAmber
import com.example.ui.theme.VaultCrimson
import com.example.ui.theme.VaultEmerald
import com.example.ui.theme.VaultIndigo
import com.example.ui.theme.VaultIndigoSoft
import com.example.ui.theme.VaultTextMuted
import com.example.ui.theme.VaultTextPrimary
import com.example.ui.theme.VaultTextSecondary
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.TimeUnit

private enum class WaitingViewMode {
    LIST,
    CALENDAR
}

private enum class ReleaseHorizonBucket(val label: String) {
    READY_NOW("Ready Now"),
    THIS_WEEK("This Week (0–7 Days)"),
    THIS_MONTH("This Month (8–30 Days)"),
    LATER("Later Releases"),
    TBA("TBA & Ongoing")
}

private data class CalendarReleaseEntry(
    val item: MediaItem,
    val horizon: ReleaseHorizonBucket,
    val diffDays: Long?,
    val parsedTimestamp: Long,
    val badgeLabel: String,
    val dateLabel: String
)

@Composable
fun WaitingTab(
    items: List<MediaItem>,
    selectedCategory: MediaCategory?,
    availableTags: List<String>,
    selectedPlaylist: String? = null,
    availablePlaylists: List<String> = emptyList(),
    isCheckingReleases: Boolean,
    selectedItemIds: Set<String>,
    onToggleSelection: (String) -> Unit,
    onSelectCategory: (MediaCategory?) -> Unit,
    onSelectPlaylist: (String?) -> Unit = {},
    onManagePlaylists: (() -> Unit)? = null,
    onCheckForReleases: (List<MediaItem>) -> Unit,
    onMoveToWatching: (MediaItem) -> Unit,
    onCardClick: (MediaItem) -> Unit,
    onEditDialogClick: (MediaItem) -> Unit,
    onSaveInlineNote: (MediaItem, String) -> Unit,
    onMoveToBucket: (MediaItem, MediaBucket) -> Unit,
    onDeleteItem: (MediaItem) -> Unit
) {
    var selectedSourceTag by remember { mutableStateOf<String?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var sortOption by remember { mutableStateOf(VaultSortOption.DEFAULT) }
    var viewMode by remember { mutableStateOf(WaitingViewMode.LIST) }

    val selectionMode = selectedItemIds.isNotEmpty()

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
                onClick = { onCheckForReleases(items) },
                enabled = !isCheckingReleases && items.isNotEmpty(),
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

        if (filtered.isEmpty()) {
            EmptyBucketState(
                icon = Icons.Filled.HourglassEmpty,
                title = if (hasActiveFilters) "No Matching Titles" else "No Waiting Titles",
                subtitle = if (hasActiveFilters) {
                    "No waiting titles match your active filters."
                } else {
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
            WaitingCalendarView(
                items = filtered,
                selectionMode = selectionMode,
                selectedItemIds = selectedItemIds,
                onToggleSelection = onToggleSelection,
                onCardClick = onCardClick,
                onMoveToWatching = onMoveToWatching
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
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun WaitingCalendarView(
    items: List<MediaItem>,
    selectionMode: Boolean,
    selectedItemIds: Set<String>,
    onToggleSelection: (String) -> Unit,
    onCardClick: (MediaItem) -> Unit,
    onMoveToWatching: (MediaItem) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val grouped = remember(items) {
        val entries = items.map { buildCalendarEntry(it) }
        ReleaseHorizonBucket.entries.mapNotNull { horizon ->
            val groupItems = entries
                .filter { it.horizon == horizon }
                .sortedWith(compareBy<CalendarReleaseEntry> { it.parsedTimestamp }.thenBy { it.item.title.lowercase(Locale.US) })
            if (groupItems.isEmpty()) null else horizon to groupItems
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("waiting_calendar_view"),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 8.dp,
            bottom = if (selectionMode) 96.dp else 16.dp
        ),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        grouped.forEach { (horizon, entries) ->
            item(key = "header_${horizon.name}") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Schedule,
                            contentDescription = null,
                            tint = when (horizon) {
                                ReleaseHorizonBucket.READY_NOW -> VaultEmerald
                                ReleaseHorizonBucket.THIS_WEEK -> VaultCrimson
                                ReleaseHorizonBucket.THIS_MONTH -> VaultAmber
                                ReleaseHorizonBucket.LATER -> VaultIndigoSoft
                                ReleaseHorizonBucket.TBA -> VaultTextMuted
                            },
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = horizon.label,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = VaultTextPrimary
                        )
                    }
                    PillBadge(
                        text = "${entries.size}",
                        containerColor = VaultIndigo.copy(alpha = 0.22f),
                        contentColor = VaultIndigoSoft
                    )
                }
            }

            items(entries, key = { "cal_${it.item.id}" }) { entry ->
                val item = entry.item
                val isSelected = selectedItemIds.contains(item.id)
                val badgeColor = when (entry.horizon) {
                    ReleaseHorizonBucket.READY_NOW -> VaultEmerald
                    ReleaseHorizonBucket.THIS_WEEK -> VaultCrimson
                    ReleaseHorizonBucket.THIS_MONTH -> VaultAmber
                    ReleaseHorizonBucket.LATER -> VaultIndigoSoft
                    ReleaseHorizonBucket.TBA -> VaultTextMuted
                }

                GlassSurface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .combinedClickable(
                            onClick = {
                                if (selectionMode) onToggleSelection(item.id) else onCardClick(item)
                            },
                            onLongClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onToggleSelection(item.id)
                            }
                        )
                        .testTag("calendar_item_${item.tmdbId}"),
                    shape = RoundedCornerShape(14.dp),
                    elevated = entry.horizon == ReleaseHorizonBucket.READY_NOW,
                    tintColor = if (isSelected) VaultCrimson else null,
                    borderOverride = if (isSelected) {
                        glassSpecularBorder(width = 2.dp, accentGlow = VaultCrimson)
                    } else null
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PosterThumbnail(
                            posterUrl = item.posterUrl(),
                            category = item.categoryEnum(),
                            title = item.title,
                            modifier = Modifier
                                .width(52.dp)
                                .height(76.dp)
                        )

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = VaultTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = entry.dateLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = VaultTextSecondary
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                PillBadge(
                                    text = entry.badgeLabel,
                                    containerColor = badgeColor.copy(alpha = 0.2f),
                                    contentColor = badgeColor
                                )
                                PillBadge(
                                    text = item.category,
                                    containerColor = VaultIndigo.copy(alpha = 0.16f),
                                    contentColor = VaultIndigoSoft
                                )
                            }
                        }

                        if (selectionMode) {
                            Icon(
                                imageVector = if (isSelected) Icons.Filled.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                                contentDescription = if (isSelected) "Deselect ${item.title}" else "Select ${item.title}",
                                tint = if (isSelected) VaultCrimson else VaultTextMuted,
                                modifier = Modifier.size(24.dp)
                            )
                        } else {
                            Button(
                                onClick = { onMoveToWatching(item) },
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("calendar_start_${item.tmdbId}"),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (item.hasNewUpdate) VaultIndigo else VaultCrimson,
                                    contentColor = VaultTextPrimary
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PlayArrow,
                                    contentDescription = "Move ${item.title} to Watching",
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Watch")
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun buildCalendarEntry(item: MediaItem): CalendarReleaseEntry {
    val raw = item.nextReleaseDate?.takeIf { it.length >= 10 }?.take(10)
    if (raw == null) {
        val horizon = if (item.hasNewUpdate) ReleaseHorizonBucket.READY_NOW else ReleaseHorizonBucket.TBA
        val badge = if (item.hasNewUpdate) "New Update" else "TBA"
        return CalendarReleaseEntry(
            item = item,
            horizon = horizon,
            diffDays = null,
            parsedTimestamp = Long.MAX_VALUE,
            badgeLabel = badge,
            dateLabel = item.sequelInfo?.takeIf { it.isNotBlank() } ?: "Release date TBA"
        )
    }
    return try {
        val isoFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
        val displayFmt = SimpleDateFormat("EEE, MMM d, yyyy", Locale.getDefault())
        val parsed = isoFmt.parse(raw)
        if (parsed == null) {
            CalendarReleaseEntry(
                item = item,
                horizon = if (item.hasNewUpdate) ReleaseHorizonBucket.READY_NOW else ReleaseHorizonBucket.TBA,
                diffDays = null,
                parsedTimestamp = Long.MAX_VALUE,
                badgeLabel = "TBA",
                dateLabel = raw
            )
        } else {
            val todayCal = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val diffDays = TimeUnit.MILLISECONDS.toDays(parsed.time - todayCal.timeInMillis)
            val horizon = when {
                item.hasNewUpdate || diffDays < 0L -> ReleaseHorizonBucket.READY_NOW
                diffDays <= 7L -> ReleaseHorizonBucket.THIS_WEEK
                diffDays <= 30L -> ReleaseHorizonBucket.THIS_MONTH
                else -> ReleaseHorizonBucket.LATER
            }
            val badge = when {
                diffDays < 0L -> "Out Now"
                diffDays == 0L -> "Today"
                diffDays == 1L -> "Tomorrow"
                else -> "In ${diffDays}d"
            }
            CalendarReleaseEntry(
                item = item,
                horizon = horizon,
                diffDays = diffDays,
                parsedTimestamp = parsed.time,
                badgeLabel = badge,
                dateLabel = displayFmt.format(parsed)
            )
        }
    } catch (_: Exception) {
        CalendarReleaseEntry(
            item = item,
            horizon = if (item.hasNewUpdate) ReleaseHorizonBucket.READY_NOW else ReleaseHorizonBucket.TBA,
            diffDays = null,
            parsedTimestamp = Long.MAX_VALUE,
            badgeLabel = "TBA",
            dateLabel = raw
        )
    }
}
