package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Today
import androidx.compose.material.icons.filled.Upcoming
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import com.example.notifications.ReleaseNotificationHelper
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.MediaBucket
import com.example.model.MediaItem
import com.example.ui.theme.VaultAmber
import com.example.ui.theme.VaultCrimson
import com.example.ui.theme.VaultEmerald
import com.example.ui.theme.VaultGlassSpecularStart
import com.example.ui.theme.VaultIndigo
import com.example.ui.theme.VaultIndigoSoft
import com.example.ui.theme.VaultSurface
import com.example.ui.theme.VaultTextMuted
import com.example.ui.theme.VaultTextPrimary
import androidx.compose.ui.res.stringResource
import com.example.R
import com.example.ui.theme.VaultTextSecondary
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToLong

data class CalendarDayKey(
    val year: Int,
    val monthZeroBased: Int,
    val dayOfMonth: Int
) : Comparable<CalendarDayKey> {
    val isoKey: String
        get() = String.format(
            Locale.US,
            "%04d-%02d-%02d",
            year,
            monthZeroBased + 1,
            dayOfMonth
        )

    fun toMonthKey(): CalendarMonthKey = CalendarMonthKey(year, monthZeroBased)

    fun toLocalMidnightMillis(): Long = Calendar.getInstance().apply {
        clear()
        set(year, monthZeroBased, dayOfMonth, 0, 0, 0)
    }.timeInMillis

    fun formatDisplay(pattern: String = "EEE, MMM d, yyyy"): String {
        val cal = Calendar.getInstance().apply {
            clear()
            set(year, monthZeroBased, dayOfMonth, 12, 0, 0)
        }
        return SimpleDateFormat(pattern, Locale.getDefault()).format(cal.time)
    }

    override fun compareTo(other: CalendarDayKey): Int =
        compareValuesBy(this, other, { it.year }, { it.monthZeroBased }, { it.dayOfMonth })

    companion object {
        fun today(): CalendarDayKey {
            val cal = Calendar.getInstance()
            return CalendarDayKey(
                year = cal.get(Calendar.YEAR),
                monthZeroBased = cal.get(Calendar.MONTH),
                dayOfMonth = cal.get(Calendar.DAY_OF_MONTH)
            )
        }

        fun parseIso(raw: String?): CalendarDayKey? {
            val clean = raw?.trim()?.takeIf { it.length >= 10 }?.take(10) ?: return null
            val parts = clean.split("-")
            if (parts.size != 3) return null
            val y = parts[0].toIntOrNull() ?: return null
            val mOneBased = parts[1].toIntOrNull() ?: return null
            val d = parts[2].toIntOrNull() ?: return null
            if (y !in 1900..2150 || mOneBased !in 1..12 || d !in 1..31) return null
            val cal = Calendar.getInstance().apply {
                isLenient = false
                clear()
                set(y, mOneBased - 1, d, 12, 0, 0)
            }
            return try {
                cal.time
                CalendarDayKey(y, mOneBased - 1, d)
            } catch (_: Exception) {
                null
            }
        }
    }
}

data class CalendarMonthKey(
    val year: Int,
    val monthZeroBased: Int
) : Comparable<CalendarMonthKey> {
    fun plusMonths(delta: Int): CalendarMonthKey {
        val cal = Calendar.getInstance().apply {
            clear()
            set(year, monthZeroBased, 1, 12, 0, 0)
            add(Calendar.MONTH, delta)
        }
        return CalendarMonthKey(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH))
    }

    fun daysInMonth(): Int = Calendar.getInstance().apply {
        clear()
        set(year, monthZeroBased, 1, 12, 0, 0)
    }.getActualMaximum(Calendar.DAY_OF_MONTH)

    fun firstDayOfWeekOffset(): Int {
        val cal = Calendar.getInstance().apply {
            clear()
            set(year, monthZeroBased, 1, 12, 0, 0)
        }
        return (cal.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY).coerceIn(0, 6)
    }

    fun formatTitle(): String {
        val cal = Calendar.getInstance().apply {
            clear()
            set(year, monthZeroBased, 1, 12, 0, 0)
        }
        return SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(cal.time)
    }

    override fun compareTo(other: CalendarMonthKey): Int =
        compareValuesBy(this, other, { it.year }, { it.monthZeroBased })
}

data class CalendarReleaseEntry(
    val item: MediaItem,
    val dayKey: CalendarDayKey?,
    val diffDays: Long?,
    val isFromWatching: Boolean,
    val isOutNow: Boolean,
    val badgeLabel: String,
    val dateLabel: String,
    val detailSubtitle: String
)

data class WaitingCalendarSchedule(
    val today: CalendarDayKey,
    val entriesByDate: Map<CalendarDayKey, List<CalendarReleaseEntry>>,
    val upcomingChronological: List<CalendarReleaseEntry>,
    val tbaEntries: List<CalendarReleaseEntry>,
    val nextUpcomingDay: CalendarDayKey?,
    val totalScheduledCount: Int
)

fun buildWaitingCalendarSchedule(
    waitingItems: List<MediaItem>,
    returningWatchingItems: List<MediaItem>
): WaitingCalendarSchedule {
    val today = CalendarDayKey.today()
    val todayMidnight = today.toLocalMidnightMillis()
    val combined = (waitingItems + returningWatchingItems).distinctBy { it.id }

    val entries = combined.map { item ->
        val dayKey = CalendarDayKey.parseIso(item.nextReleaseDate)
        val isFromWatching = item.bucket == MediaBucket.WATCHING.value
        val subtitle = item.sequelInfo?.takeIf { it.isNotBlank() }
            ?: if (item.mediaType == "tv") {
                "${item.totalSeasons} season(s) • ${item.seriesStatus.ifBlank { "Returning Series" }}"
            } else {
                item.collectionName?.takeIf { it.isNotBlank() } ?: "Upcoming Sequel"
            }

        if (dayKey == null) {
            val readyNow = item.hasNewUpdate && !isFromWatching
            CalendarReleaseEntry(
                item = item,
                dayKey = null,
                diffDays = null,
                isFromWatching = isFromWatching,
                isOutNow = readyNow,
                badgeLabel = if (readyNow) "New Update" else "TBA",
                dateLabel = "Release date TBA",
                detailSubtitle = subtitle
            )
        } else {
            val diffDays = ((dayKey.toLocalMidnightMillis() - todayMidnight) / 86_400_000.0).roundToLong()
            val outNow = (!isFromWatching && item.hasNewUpdate) || diffDays < 0L
            val badge = when {
                diffDays < 0L -> "Out Now"
                diffDays == 0L -> "Today"
                diffDays == 1L -> "Tomorrow"
                else -> "In ${diffDays}d"
            }
            CalendarReleaseEntry(
                item = item,
                dayKey = dayKey,
                diffDays = diffDays,
                isFromWatching = isFromWatching,
                isOutNow = outNow,
                badgeLabel = badge,
                dateLabel = dayKey.formatDisplay(),
                detailSubtitle = subtitle
            )
        }
    }

    val byDate = entries
        .filter { it.dayKey != null }
        .groupBy { it.dayKey!! }
        .mapValues { (_, list) ->
            list.sortedWith(
                compareBy<CalendarReleaseEntry> { it.isFromWatching }
                    .thenBy { it.item.title.lowercase(Locale.US) }
            )
        }

    val upcomingChronological = entries
        .filter { it.dayKey != null }
        .sortedWith(
            compareBy<CalendarReleaseEntry> { it.dayKey!! }
                .thenBy { it.isFromWatching }
                .thenBy { it.item.title.lowercase(Locale.US) }
        )

    val tbaEntries = entries
        .filter { it.dayKey == null }
        .sortedWith(
            compareByDescending<CalendarReleaseEntry> { it.isOutNow }
                .thenBy { it.isFromWatching }
                .thenBy { it.item.title.lowercase(Locale.US) }
        )

    val nextUpcoming = byDate.keys
        .filter { it >= today }
        .minOrNull()
        ?: byDate.keys.maxOrNull()

    return WaitingCalendarSchedule(
        today = today,
        entriesByDate = byDate,
        upcomingChronological = upcomingChronological,
        tbaEntries = tbaEntries,
        nextUpcomingDay = nextUpcoming,
        totalScheduledCount = upcomingChronological.size
    )
}

@Composable
fun WaitingReleaseCalendarView(
    waitingItems: List<MediaItem>,
    returningWatchingItems: List<MediaItem>,
    selectionMode: Boolean,
    selectedItemIds: Set<String>,
    reminderHour: Int = 9,
    reminderMinute: Int = 0,
    onToggleSelection: (String) -> Unit,
    onOpenQuickActions: (CalendarReleaseEntry) -> Unit,
    onToggleReminder: (MediaItem) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val schedule = remember(waitingItems, returningWatchingItems) {
        buildWaitingCalendarSchedule(waitingItems, returningWatchingItems)
    }

    var displayedMonth by remember {
        mutableStateOf(
            schedule.nextUpcomingDay?.toMonthKey() ?: schedule.today.toMonthKey()
        )
    }
    var selectedDay by remember {
        mutableStateOf(schedule.nextUpcomingDay ?: schedule.today)
    }
    var showUpcomingSection by remember { mutableStateOf(true) }

    val selectedDayEntries = schedule.entriesByDate[selectedDay].orEmpty()

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("waiting_calendar_view"),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 6.dp,
            bottom = if (selectionMode) 96.dp else 20.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Schedule summary + quick jump pills (Today / Next Drop)
        item(key = "calendar_jump_bar") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PillBadge(
                        text = "${schedule.totalScheduledCount} scheduled",
                        containerColor = VaultIndigo.copy(alpha = 0.22f),
                        contentColor = VaultIndigoSoft
                    )
                    if (schedule.tbaEntries.isNotEmpty()) {
                        PillBadge(
                            text = "${schedule.tbaEntries.size} TBA",
                            containerColor = VaultSurface.copy(alpha = 0.85f),
                            contentColor = VaultTextMuted
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    GlassSurface(
                        onClick = {
                            selectedDay = schedule.today
                            displayedMonth = schedule.today.toMonthKey()
                        },
                        shape = RoundedCornerShape(10.dp),
                        tintColor = if (selectedDay == schedule.today) VaultIndigo else null,
                        borderOverride = if (selectedDay == schedule.today) {
                            glassSpecularBorder(accentGlow = VaultIndigoSoft)
                        } else null,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("calendar_jump_today")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Today,
                                contentDescription = "Jump to today",
                                tint = VaultIndigoSoft,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "Today",
                                style = MaterialTheme.typography.labelMedium,
                                color = VaultTextPrimary
                            )
                        }
                    }

                    val nextDrop = schedule.nextUpcomingDay
                    if (nextDrop != null) {
                        GlassSurface(
                            onClick = {
                                selectedDay = nextDrop
                                displayedMonth = nextDrop.toMonthKey()
                            },
                            shape = RoundedCornerShape(10.dp),
                            tintColor = if (selectedDay == nextDrop) VaultCrimson else null,
                            borderOverride = if (selectedDay == nextDrop) {
                                glassSpecularBorder(accentGlow = VaultCrimson)
                            } else null,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("calendar_jump_next_drop")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Upcoming,
                                    contentDescription = "Jump to next release",
                                    tint = VaultCrimson,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "Next Drop",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = VaultTextPrimary
                                )
                            }
                        }
                    }
                }
            }
        }

        // Interactive 7-column Month Calendar Grid
        item(key = "calendar_month_grid") {
            MonthGridCard(
                displayedMonth = displayedMonth,
                today = schedule.today,
                selectedDay = selectedDay,
                entriesByDate = schedule.entriesByDate,
                onPreviousMonth = { displayedMonth = displayedMonth.plusMonths(-1) },
                onNextMonth = { displayedMonth = displayedMonth.plusMonths(1) },
                onSelectDay = { day -> selectedDay = day }
            )
        }

        // Selected Day Panel Header
        item(key = "selected_day_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Event,
                        contentDescription = null,
                        tint = VaultCrimson,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (selectedDay == schedule.today) {
                            "Today • ${selectedDay.formatDisplay("MMM d, yyyy")}"
                        } else {
                            selectedDay.formatDisplay("EEE, MMM d, yyyy")
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = VaultTextPrimary
                    )
                }

                PillBadge(
                    text = if (selectedDayEntries.size == 1) "1 release" else "${selectedDayEntries.size} releases",
                    containerColor = if (selectedDayEntries.isNotEmpty()) {
                        VaultCrimson.copy(alpha = 0.22f)
                    } else {
                        VaultSurface.copy(alpha = 0.72f)
                    },
                    contentColor = if (selectedDayEntries.isNotEmpty()) VaultCrimson else VaultTextMuted
                )
            }
        }

        if (selectedDayEntries.isEmpty()) {
            item(key = "selected_day_empty") {
                GlassSurface(
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CalendarMonth,
                            contentDescription = null,
                            tint = VaultTextMuted,
                            modifier = Modifier.size(28.dp)
                        )
                        Text(
                            text = "No releases scheduled for ${selectedDay.formatDisplay("MMM d")}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = VaultTextSecondary,
                            textAlign = TextAlign.Center
                        )
                        val nextDrop = schedule.nextUpcomingDay
                        if (nextDrop != null && nextDrop != selectedDay) {
                            OutlinedButton(
                                onClick = {
                                    selectedDay = nextDrop
                                    displayedMonth = nextDrop.toMonthKey()
                                },
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, VaultIndigoSoft.copy(alpha = 0.45f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = VaultIndigoSoft),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text(stringResource(R.string.calendar_jump_next_drop, nextDrop.formatDisplay("MMM d")))
                            }
                        }
                    }
                }
            }
        } else {
            items(selectedDayEntries, key = { "day_${it.item.id}" }) { entry ->
                CalendarReleaseCard(
                    entry = entry,
                    selectionMode = selectionMode,
                    isSelected = selectedItemIds.contains(entry.item.id),
                    reminderHour = reminderHour,
                    reminderMinute = reminderMinute,
                    onClick = {
                        if (selectionMode && !entry.isFromWatching) {
                            onToggleSelection(entry.item.id)
                        } else {
                            onOpenQuickActions(entry)
                        }
                    },
                    onLongClick = {
                        if (!entry.isFromWatching) {
                            onToggleSelection(entry.item.id)
                        } else {
                            onOpenQuickActions(entry)
                        }
                    },
                    onToggleReminder = { onToggleReminder(entry.item) }
                )
            }
        }

        // Upcoming Chronological + TBA Overview below selected-day panel
        val futureOrTbaCount = schedule.upcomingChronological.size + schedule.tbaEntries.size
        if (futureOrTbaCount > 0) {
            item(key = "all_upcoming_toggle") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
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
                            tint = VaultIndigoSoft,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "All Upcoming & TBA ($futureOrTbaCount)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = VaultTextPrimary
                        )
                    }
                    TextButton(
                        onClick = { showUpcomingSection = !showUpcomingSection },
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text(
                            text = if (showUpcomingSection) "Hide" else "Show",
                            color = VaultIndigoSoft
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = if (showUpcomingSection) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                            contentDescription = if (showUpcomingSection) "Collapse upcoming list" else "Expand upcoming list",
                            tint = VaultIndigoSoft,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            if (showUpcomingSection) {
                items(schedule.upcomingChronological, key = { "sched_${it.item.id}" }) { entry ->
                    CalendarReleaseCard(
                        entry = entry,
                        selectionMode = selectionMode,
                        isSelected = selectedItemIds.contains(entry.item.id),
                        reminderHour = reminderHour,
                        reminderMinute = reminderMinute,
                        onClick = {
                            if (selectionMode && !entry.isFromWatching) {
                                onToggleSelection(entry.item.id)
                            } else {
                                entry.dayKey?.let { key ->
                                    selectedDay = key
                                    displayedMonth = key.toMonthKey()
                                }
                                onOpenQuickActions(entry)
                            }
                        },
                        onLongClick = {
                            if (!entry.isFromWatching) {
                                onToggleSelection(entry.item.id)
                            } else {
                                onOpenQuickActions(entry)
                            }
                        },
                        onToggleReminder = { onToggleReminder(entry.item) }
                    )
                }

                if (schedule.tbaEntries.isNotEmpty()) {
                    item(key = "tba_subheader") {
                        Text(
                            text = "TBA & Returning Status (${schedule.tbaEntries.size})",
                            style = MaterialTheme.typography.labelLarge,
                            color = VaultTextMuted,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                    items(schedule.tbaEntries, key = { "tba_${it.item.id}" }) { entry ->
                        CalendarReleaseCard(
                            entry = entry,
                            selectionMode = selectionMode,
                            isSelected = selectedItemIds.contains(entry.item.id),
                            reminderHour = reminderHour,
                            reminderMinute = reminderMinute,
                            onClick = {
                                if (selectionMode && !entry.isFromWatching) {
                                    onToggleSelection(entry.item.id)
                                } else {
                                    onOpenQuickActions(entry)
                                }
                            },
                            onLongClick = {
                                if (!entry.isFromWatching) {
                                    onToggleSelection(entry.item.id)
                                } else {
                                    onOpenQuickActions(entry)
                                }
                            },
                            onToggleReminder = { onToggleReminder(entry.item) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthGridCard(
    displayedMonth: CalendarMonthKey,
    today: CalendarDayKey,
    selectedDay: CalendarDayKey,
    entriesByDate: Map<CalendarDayKey, List<CalendarReleaseEntry>>,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSelectDay: (CalendarDayKey) -> Unit
) {
    val daysCount = displayedMonth.daysInMonth()
    val leadingOffset = displayedMonth.firstDayOfWeekOffset()
    val totalCells = ((leadingOffset + daysCount + 6) / 7) * 7
    val weekCount = totalCells / 7
    val weekdays = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")

    GlassSurface(
        shape = RoundedCornerShape(18.dp),
        elevated = true,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("calendar_month_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Month Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = onPreviousMonth,
                    modifier = Modifier.testTag("calendar_prev_month")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = "Previous month",
                        tint = VaultTextPrimary
                    )
                }

                Text(
                    text = displayedMonth.formatTitle(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = VaultTextPrimary
                )

                IconButton(
                    onClick = onNextMonth,
                    modifier = Modifier.testTag("calendar_next_month")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Next month",
                        tint = VaultTextPrimary
                    )
                }
            }

            // Weekday Headers
            Row(modifier = Modifier.fillMaxWidth()) {
                weekdays.forEach { dayName ->
                    Text(
                        text = dayName,
                        style = MaterialTheme.typography.labelSmall,
                        color = VaultTextMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Week Rows
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                for (week in 0 until weekCount) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        for (dow in 0 until 7) {
                            val cellIndex = week * 7 + dow
                            val dayNum = cellIndex - leadingOffset + 1
                            if (dayNum in 1..daysCount) {
                                val dayKey = CalendarDayKey(
                                    year = displayedMonth.year,
                                    monthZeroBased = displayedMonth.monthZeroBased,
                                    dayOfMonth = dayNum
                                )
                                val dayEntries = entriesByDate[dayKey].orEmpty()
                                val isSelected = dayKey == selectedDay
                                val isToday = dayKey == today

                                CalendarDayCell(
                                    dayKey = dayKey,
                                    isSelected = isSelected,
                                    isToday = isToday,
                                    entries = dayEntries,
                                    onClick = { onSelectDay(dayKey) },
                                    modifier = Modifier.weight(1f)
                                )
                            } else {
                                Spacer(
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(0.95f)
                                )
                            }
                        }
                    }
                }
            }

            // Compact Legend
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CalendarLegendDot(color = VaultCrimson, label = "TV")
                CalendarLegendDot(color = VaultAmber, label = "Sequel")
                CalendarLegendDot(color = VaultIndigoSoft, label = "Watching")
                CalendarLegendDot(color = VaultEmerald, label = "Out Now")
            }
        }
    }
}

@Composable
private fun CalendarDayCell(
    dayKey: CalendarDayKey,
    isSelected: Boolean,
    isToday: Boolean,
    entries: List<CalendarReleaseEntry>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor = when {
        isSelected -> VaultCrimson.copy(alpha = 0.28f)
        entries.isNotEmpty() -> VaultIndigo.copy(alpha = 0.14f)
        else -> Color.Transparent
    }
    val borderStroke = when {
        isSelected -> BorderStroke(1.5.dp, VaultCrimson)
        isToday -> BorderStroke(1.dp, VaultIndigoSoft.copy(alpha = 0.85f))
        else -> null
    }
    val accessibilityLabel = buildString {
        append(dayKey.formatDisplay("MMMM d"))
        if (isToday) append(", today")
        if (entries.isNotEmpty()) {
            append(", ${entries.size} scheduled release")
            if (entries.size > 1) append("s")
        }
    }

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .aspectRatio(0.95f)
            .clip(RoundedCornerShape(10.dp))
            .background(bgColor)
            .then(
                if (borderStroke != null) {
                    Modifier.border(borderStroke, RoundedCornerShape(10.dp))
                } else Modifier
            )
            .clickable(onClick = onClick)
            .semantics { contentDescription = accessibilityLabel }
            .testTag("calendar_day_${dayKey.isoKey}"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = dayKey.dayOfMonth.toString(),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (isSelected || isToday || entries.isNotEmpty()) FontWeight.Bold else FontWeight.Normal,
                color = when {
                    isSelected -> VaultTextPrimary
                    isToday -> VaultIndigoSoft
                    entries.isNotEmpty() -> VaultTextPrimary
                    else -> VaultTextSecondary
                }
            )

            if (entries.isNotEmpty()) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    entries.take(3).forEach { entry ->
                        val dotColor = when {
                            entry.isOutNow -> VaultEmerald
                            entry.isFromWatching -> VaultIndigoSoft
                            entry.item.mediaType == "movie" -> VaultAmber
                            else -> VaultCrimson
                        }
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(dotColor)
                        )
                    }
                    if (entries.size > 3) {
                        Text(
                            text = "+",
                            style = MaterialTheme.typography.labelSmall,
                            color = VaultTextPrimary
                        )
                    }
                }
            } else {
                Spacer(modifier = Modifier.height(5.dp))
            }
        }
    }
}

@Composable
private fun CalendarLegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = VaultTextMuted
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CalendarReleaseCard(
    entry: CalendarReleaseEntry,
    selectionMode: Boolean,
    isSelected: Boolean,
    reminderHour: Int,
    reminderMinute: Int,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onToggleReminder: () -> Unit
) {
    val item = entry.item
    val haptic = LocalHapticFeedback.current
    val badgeColor = when {
        entry.isOutNow -> VaultEmerald
        entry.diffDays != null && entry.diffDays <= 7L -> VaultCrimson
        entry.diffDays != null && entry.diffDays <= 30L -> VaultAmber
        entry.dayKey != null -> VaultIndigoSoft
        else -> VaultTextMuted
    }

    GlassSurface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongClick()
                }
            )
            .testTag("calendar_item_${item.tmdbId}"),
        shape = RoundedCornerShape(14.dp),
        elevated = entry.isOutNow || entry.diffDays == 0L,
        tintColor = if (isSelected) VaultCrimson else null,
        borderOverride = when {
            isSelected -> glassSpecularBorder(width = 2.dp, accentGlow = VaultCrimson)
            item.airDateReminderEnabled -> glassSpecularBorder(width = 1.dp, accentGlow = VaultAmber.copy(alpha = 0.65f))
            entry.isFromWatching -> glassSpecularBorder(width = 1.dp, accentGlow = VaultIndigoSoft.copy(alpha = 0.55f))
            else -> null
        }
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
                    text = "${entry.dateLabel} • ${entry.detailSubtitle}",
                    style = MaterialTheme.typography.bodySmall,
                    color = VaultTextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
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
                    if (item.airDateReminderEnabled) {
                        val alertText = if (entry.dayKey != null) {
                            "Alert ${ReleaseNotificationHelper.formatTimeLabel(reminderHour, reminderMinute)}"
                        } else {
                            "Armed (TBA)"
                        }
                        PillBadge(
                            text = alertText,
                            containerColor = VaultAmber.copy(alpha = 0.22f),
                            contentColor = VaultAmber
                        )
                    } else {
                        PillBadge(
                            text = if (entry.isFromWatching) "Watching" else "Waiting",
                            containerColor = if (entry.isFromWatching) {
                                VaultIndigo.copy(alpha = 0.22f)
                            } else {
                                VaultSurface.copy(alpha = 0.8f)
                            },
                            contentColor = if (entry.isFromWatching) VaultIndigoSoft else VaultTextSecondary
                        )
                    }
                }
            }

            if (selectionMode && !entry.isFromWatching) {
                Icon(
                    imageVector = if (isSelected) Icons.Filled.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                    contentDescription = if (isSelected) "Deselect ${item.title}" else "Select ${item.title}",
                    tint = if (isSelected) VaultCrimson else VaultTextMuted,
                    modifier = Modifier.size(24.dp)
                )
            } else {
                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggleReminder()
                    },
                    modifier = Modifier.testTag("calendar_reminder_toggle_${item.tmdbId}")
                ) {
                    Icon(
                        imageVector = if (item.airDateReminderEnabled) {
                            Icons.Filled.NotificationsActive
                        } else {
                            Icons.Outlined.NotificationsNone
                        },
                        contentDescription = if (item.airDateReminderEnabled) {
                            "Turn off release reminder for ${item.title}"
                        } else {
                            "Notify on air date for ${item.title}"
                        },
                        tint = if (item.airDateReminderEnabled) VaultAmber else VaultTextMuted,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}
