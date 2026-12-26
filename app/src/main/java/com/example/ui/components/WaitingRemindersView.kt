package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.AlarmOff
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.model.MediaItem
import com.example.notifications.AirDateReminderScheduler
import com.example.notifications.ReleaseNotificationHelper
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.VaultAmber
import com.example.ui.theme.VaultCrimson
import com.example.ui.theme.VaultEmerald
import com.example.ui.theme.VaultGlassSpecularStart
import com.example.ui.theme.VaultIndigo
import com.example.ui.theme.VaultIndigoSoft
import com.example.ui.theme.VaultSurface
import com.example.ui.theme.VaultSurfaceElevated
import com.example.ui.theme.VaultTextMuted
import com.example.ui.theme.VaultTextPrimary
import androidx.compose.ui.res.stringResource
import com.example.R
import com.example.ui.theme.VaultTextSecondary
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.TimeUnit

enum class ReminderGroup(val title: String) {
    TODAY_OR_DUE("Airing Today & Overdue"),
    THIS_WEEK("This Week"),
    THIS_MONTH("Later This Month"),
    LATER("Upcoming Later"),
    TBA("Awaiting TMDB Date")
}

enum class ReminderListFilter(val label: String) {
    ALL("All"),
    ARMED("Armed"),
    UPCOMING("Upcoming"),
    TBA("TBA")
}

data class UpcomingReminderEntry(
    val item: MediaItem,
    val airDateIso: String?,
    val daysUntil: Int?,
    val group: ReminderGroup,
    val isReturningWatching: Boolean
)

/**
 * Pure helper computing chronologically grouped upcoming TV episode & movie sequel reminders.
 */
fun buildReminderEntries(
    waitingItems: List<MediaItem>,
    returningWatchingItems: List<MediaItem>,
    todayIso: String = AirDateReminderScheduler.todayIso(),
    filter: ReminderListFilter = ReminderListFilter.ALL
): List<UpcomingReminderEntry> {
    val waitingIds = waitingItems.map { it.id }.toSet()
    val combined = (waitingItems + returningWatchingItems).distinctBy { it.id }

    val entries = combined.map { item ->
        val cleanDate = item.nextReleaseDate?.takeIf { it.length >= 10 }?.take(10)
        val days = cleanDate?.let { computeDaysBetweenIso(todayIso, it) }
        val group = when {
            days == null -> ReminderGroup.TBA
            days <= 0 -> ReminderGroup.TODAY_OR_DUE
            days <= 7 -> ReminderGroup.THIS_WEEK
            days <= 30 -> ReminderGroup.THIS_MONTH
            else -> ReminderGroup.LATER
        }
        UpcomingReminderEntry(
            item = item,
            airDateIso = cleanDate,
            daysUntil = days,
            group = group,
            isReturningWatching = item.id !in waitingIds
        )
    }

    val filtered = when (filter) {
        ReminderListFilter.ALL -> entries
        ReminderListFilter.ARMED -> entries.filter { it.item.airDateReminderEnabled }
        ReminderListFilter.UPCOMING -> entries.filter { it.daysUntil != null && it.daysUntil >= 0 }
        ReminderListFilter.TBA -> entries.filter { it.group == ReminderGroup.TBA }
    }

    return filtered.sortedWith(
        compareBy<UpcomingReminderEntry> { it.group.ordinal }
            .thenBy { it.daysUntil ?: Int.MAX_VALUE }
            .thenByDescending { it.item.airDateReminderEnabled }
            .thenBy { it.item.title.lowercase(Locale.US) }
    )
}

fun formatCountdownBadge(daysUntil: Int?, airDateIso: String?): String = when {
    daysUntil == null || airDateIso == null -> "TBA"
    daysUntil < 0 -> "${-daysUntil}d ago"
    daysUntil == 0 -> "Today"
    daysUntil == 1 -> "Tomorrow"
    daysUntil <= 13 -> "In ${daysUntil}d"
    else -> {
        val parsed = try {
            SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }.parse(airDateIso)
        } catch (_: Exception) {
            null
        }
        if (parsed != null) {
            SimpleDateFormat("MMM d", Locale.US).format(parsed)
        } else {
            airDateIso
        }
    }
}

private fun computeDaysBetweenIso(fromIso: String, toIso: String): Int? = try {
    val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
    val from = fmt.parse(fromIso.take(10)) ?: return null
    val to = fmt.parse(toIso.take(10)) ?: return null
    val fromCal = Calendar.getInstance().apply {
        time = from
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    val toCal = Calendar.getInstance().apply {
        time = to
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    val diffMs = toCal.timeInMillis - fromCal.timeInMillis
    TimeUnit.MILLISECONDS.toDays(diffMs).toInt()
} catch (_: Exception) {
    null
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun WaitingRemindersView(
    waitingItems: List<MediaItem>,
    returningWatchingItems: List<MediaItem>,
    reminderHour: Int,
    reminderMinute: Int,
    dayBeforeEnabled: Boolean,
    isCheckingReleases: Boolean,
    onSetReminderTime: (Int, Int) -> Unit,
    onToggleDayBefore: (Boolean) -> Unit,
    onToggleItemReminder: (MediaItem) -> Unit,
    onBulkArmDated: (List<MediaItem>) -> Unit,
    onSyncDates: (List<MediaItem>) -> Unit,
    onItemClick: (MediaItem) -> Unit
) {
    var activeFilter by remember { mutableStateOf(ReminderListFilter.ALL) }
    var showTimePicker by remember { mutableStateOf(false) }

    val todayIso = remember { AirDateReminderScheduler.todayIso() }
    val allEntries = remember(waitingItems, returningWatchingItems, todayIso) {
        buildReminderEntries(waitingItems, returningWatchingItems, todayIso, ReminderListFilter.ALL)
    }
    val filteredEntries = remember(waitingItems, returningWatchingItems, todayIso, activeFilter) {
        buildReminderEntries(waitingItems, returningWatchingItems, todayIso, activeFilter)
    }
    val grouped = remember(filteredEntries) {
        filteredEntries.groupBy { it.group }
    }

    val armedCount = remember(allEntries) { allEntries.count { it.item.airDateReminderEnabled } }
    val upcomingDatedCount = remember(allEntries) {
        allEntries.count { it.daysUntil != null && it.daysUntil >= 0 }
    }
    val unarmedDatedCount = remember(allEntries) {
        allEntries.count { it.daysUntil != null && it.daysUntil >= 0 && !it.item.airDateReminderEnabled }
    }
    val tbaCount = remember(allEntries) { allEntries.count { it.group == ReminderGroup.TBA } }
    val syncTargets = remember(allEntries) { allEntries.map { it.item } }
    val timeLabel = remember(reminderHour, reminderMinute) {
        ReleaseNotificationHelper.formatTimeLabel(reminderHour, reminderMinute)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("waiting_reminders_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Frosted Notification Scheduler Summary Card
        item(key = "scheduler_summary_card") {
            GlassSurface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("reminder_scheduler_card"),
                shape = RoundedCornerShape(18.dp),
                elevated = true,
                tintColor = VaultIndigo.copy(alpha = 0.24f),
                borderOverride = glassSpecularBorder(accentGlow = VaultIndigoSoft)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(VaultEmerald.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.NotificationsActive,
                                    contentDescription = null,
                                    tint = VaultEmerald,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "Release Scheduler",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = VaultTextPrimary
                                )
                                Text(
                                    text = "$armedCount armed • $upcomingDatedCount upcoming • $tbaCount TBA",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VaultTextSecondary
                                )
                            }
                        }

                        // Tappable Time Pill (48dp touch target)
                        GlassSurface(
                            onClick = { showTimePicker = true },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("reminder_time_picker_button"),
                            shape = RoundedCornerShape(12.dp),
                            tintColor = VaultSurfaceElevated.copy(alpha = 0.85f)
                        ) {
                            Row(
                                modifier = Modifier
                                    .height(48.dp)
                                    .padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Schedule,
                                    contentDescription = "Change reminder time",
                                    tint = VaultAmber,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = timeLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = VaultTextPrimary,
                                    fontFamily = JetBrainsMonoFontFamily
                                )
                            }
                        }
                    }

                    // 1-Day-Before Advance Alert Toggle
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(VaultSurface.copy(alpha = 0.55f))
                            .clickable { onToggleDayBefore(!dayBeforeEnabled) }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .testTag("day_before_reminder_row"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                text = "1-day-before advance alert",
                                style = MaterialTheme.typography.titleSmall,
                                color = VaultTextPrimary
                            )
                            Text(
                                text = if (dayBeforeEnabled) {
                                    "Alerts fire the day before AND on air day at $timeLabel"
                                } else {
                                    "Only notify on the episode or sequel air day at $timeLabel"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = VaultTextSecondary
                            )
                        }
                        Switch(
                            checked = dayBeforeEnabled,
                            onCheckedChange = onToggleDayBefore,
                            modifier = Modifier.testTag("day_before_reminder_switch"),
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = VaultTextPrimary,
                                checkedTrackColor = VaultAmber,
                                uncheckedThumbColor = VaultTextMuted,
                                uncheckedTrackColor = VaultSurfaceElevated
                            )
                        )
                    }

                    // Scheduler Action Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { onBulkArmDated(syncTargets) },
                            enabled = unarmedDatedCount > 0,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("bulk_arm_reminders_button"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VaultEmerald,
                                contentColor = VaultSurface
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Alarm,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (unarmedDatedCount > 0) "Arm All ($unarmedDatedCount)" else "All Armed",
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        OutlinedButton(
                            onClick = { onSyncDates(syncTargets) },
                            enabled = !isCheckingReleases && syncTargets.isNotEmpty(),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("reminders_sync_dates_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = null,
                                tint = VaultIndigoSoft,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Sync Dates",
                                style = MaterialTheme.typography.labelLarge,
                                color = VaultTextPrimary
                            )
                        }
                    }
                }
            }
        }

        // Filter Chips Row
        item(key = "reminder_filter_chips") {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ReminderListFilter.entries.forEach { filter ->
                    val count = when (filter) {
                        ReminderListFilter.ALL -> allEntries.size
                        ReminderListFilter.ARMED -> armedCount
                        ReminderListFilter.UPCOMING -> upcomingDatedCount
                        ReminderListFilter.TBA -> tbaCount
                    }
                    val selected = activeFilter == filter
                    FilterChip(
                        selected = selected,
                        onClick = { activeFilter = filter },
                        label = {
                            Text(
                                text = "${filter.label} ($count)",
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                            )
                        },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("reminder_filter_${filter.name.lowercase(Locale.US)}"),
                        shape = RoundedCornerShape(12.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = VaultCrimson,
                            selectedLabelColor = VaultTextPrimary,
                            containerColor = VaultSurfaceElevated.copy(alpha = 0.65f),
                            labelColor = VaultTextSecondary
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = VaultGlassSpecularStart.copy(alpha = 0.3f),
                            selectedBorderColor = VaultCrimson
                        )
                    )
                }
            }
        }

        if (filteredEntries.isEmpty()) {
            item(key = "reminders_empty_state") {
                GlassSurface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    shape = RoundedCornerShape(18.dp),
                    elevated = true
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AlarmOff,
                            contentDescription = null,
                            tint = VaultTextMuted,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = when (activeFilter) {
                                ReminderListFilter.ARMED -> "No Armed Reminders"
                                ReminderListFilter.UPCOMING -> "No Dated Releases Yet"
                                ReminderListFilter.TBA -> "Every Title Has a Date"
                                ReminderListFilter.ALL -> "No Upcoming Releases"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = VaultTextPrimary
                        )
                        Text(
                            text = when (activeFilter) {
                                ReminderListFilter.ARMED -> "Tap the bell icon next to any show or use Arm All above."
                                ReminderListFilter.UPCOMING -> "Tap Sync Dates to fetch the latest TMDB episode air dates."
                                ReminderListFilter.TBA -> "All tracked shows and sequels already have scheduled dates."
                                ReminderListFilter.ALL -> "Returning TV shows and waiting titles appear here for scheduling."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = VaultTextSecondary
                        )
                    }
                }
            }
        } else {
            ReminderGroup.entries.forEach { group ->
                val groupItems = grouped[group].orEmpty()
                if (groupItems.isNotEmpty()) {
                    item(key = "group_header_${group.name}") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp, bottom = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = group.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = when (group) {
                                    ReminderGroup.TODAY_OR_DUE -> VaultAmber
                                    ReminderGroup.THIS_WEEK -> VaultEmerald
                                    ReminderGroup.TBA -> VaultTextMuted
                                    else -> VaultTextSecondary
                                }
                            )
                            Text(
                                text = "${groupItems.size}",
                                style = MaterialTheme.typography.labelSmall,
                                color = VaultTextMuted
                            )
                        }
                    }

                    items(groupItems, key = { "rem_${it.item.id}" }) { entry ->
                        ReminderRowCard(
                            entry = entry,
                            dayBeforeEnabled = dayBeforeEnabled,
                            timeLabel = timeLabel,
                            onClick = { onItemClick(entry.item) },
                            onToggleReminder = { onToggleItemReminder(entry.item) }
                        )
                    }
                }
            }
        }
    }

    if (showTimePicker) {
        val timePickerState = rememberTimePickerState(
            initialHour = reminderHour.coerceIn(0, 23),
            initialMinute = reminderMinute.coerceIn(0, 59),
            is24Hour = false
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            containerColor = frostedDialogContainerColor(),
            title = {
                Text(
                    text = "Preferred Alert Time",
                    style = MaterialTheme.typography.titleLarge,
                    color = VaultTextPrimary
                )
            },
            text = {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    TimePicker(
                        state = timePickerState,
                        colors = TimePickerDefaults.colors(
                            clockDialColor = VaultSurfaceElevated,
                            selectorColor = VaultCrimson,
                            containerColor = VaultSurface,
                            periodSelectorSelectedContainerColor = VaultIndigo,
                            timeSelectorSelectedContainerColor = VaultIndigo,
                            timeSelectorUnselectedContainerColor = VaultSurfaceElevated,
                            timeSelectorSelectedContentColor = VaultTextPrimary,
                            timeSelectorUnselectedContentColor = VaultTextSecondary
                        )
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSetReminderTime(timePickerState.hour, timePickerState.minute)
                        showTimePicker = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VaultCrimson,
                        contentColor = VaultTextPrimary
                    )
                ) {
                    Text(stringResource(R.string.reminders_save_time))
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) {
                    Text(stringResource(R.string.common_cancel), color = VaultTextSecondary)
                }
            }
        )
    }
}

@Composable
private fun ReminderRowCard(
    entry: UpcomingReminderEntry,
    dayBeforeEnabled: Boolean,
    timeLabel: String,
    onClick: () -> Unit,
    onToggleReminder: () -> Unit
) {
    val item = entry.item
    val isArmed = item.airDateReminderEnabled
    val countdown = formatCountdownBadge(entry.daysUntil, entry.airDateIso)
    val badgeColor = when {
        entry.group == ReminderGroup.TODAY_OR_DUE -> VaultAmber
        entry.group == ReminderGroup.THIS_WEEK -> VaultEmerald
        entry.group == ReminderGroup.TBA -> VaultTextMuted
        else -> VaultIndigoSoft
    }

    val stageLabel = when {
        !isArmed -> "Alerts off"
        entry.airDateIso == null -> "Armed • waiting for TMDB date"
        dayBeforeEnabled && (entry.daysUntil ?: 0) > 0 -> "Eve + Air Day • $timeLabel"
        else -> "Air Day • $timeLabel"
    }

    val posterUrl = remember(item.posterPath) {
        item.posterUrl()
    }

    GlassSurface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("reminder_row_${item.id}"),
        shape = RoundedCornerShape(16.dp),
        elevated = true,
        borderOverride = if (isArmed) glassSpecularBorder(accentGlow = VaultEmerald.copy(alpha = 0.6f)) else null
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (posterUrl != null) {
                AsyncImage(
                    model = posterUrl,
                    contentDescription = "${item.title} poster",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(width = 44.dp, height = 64.dp)
                        .clip(RoundedCornerShape(10.dp))
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(width = 44.dp, height = 64.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(VaultSurfaceElevated),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (item.mediaType == "tv") Icons.Filled.Tv else Icons.Filled.Movie,
                        contentDescription = null,
                        tint = VaultTextMuted,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = VaultTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (entry.isReturningWatching) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(VaultIndigo.copy(alpha = 0.25f))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "Watching",
                                style = MaterialTheme.typography.labelSmall,
                                color = VaultIndigoSoft
                            )
                        }
                    }
                }

                val subDetail = item.sequelInfo?.takeIf { it.isNotBlank() }
                    ?: if (item.mediaType == "tv") {
                        "Season ${item.totalSeasons.coerceAtLeast(1)} • ${item.seriesStatus.ifBlank { "Returning Series" }}"
                    } else {
                        "Upcoming Movie Sequel"
                    }
                Text(
                    text = subDetail,
                    style = MaterialTheme.typography.bodySmall,
                    color = VaultTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(badgeColor.copy(alpha = 0.16f))
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = countdown,
                            style = MaterialTheme.typography.labelSmall,
                            color = badgeColor,
                            fontFamily = JetBrainsMonoFontFamily
                        )
                    }
                    Text(
                        text = stageLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isArmed) VaultEmerald else VaultTextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            IconButton(
                onClick = onToggleReminder,
                modifier = Modifier.testTag("reminder_toggle_${item.id}")
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(
                            if (isArmed) VaultEmerald.copy(alpha = 0.18f)
                            else VaultSurfaceElevated.copy(alpha = 0.75f)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isArmed) {
                            Icons.Filled.NotificationsActive
                        } else {
                            Icons.Filled.NotificationsNone
                        },
                        contentDescription = if (isArmed) {
                            "Disable reminder for ${item.title}"
                        } else {
                            "Enable reminder for ${item.title}"
                        },
                        tint = if (isArmed) VaultEmerald else VaultTextMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
