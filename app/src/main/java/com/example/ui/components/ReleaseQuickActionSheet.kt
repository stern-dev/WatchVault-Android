package com.example.ui.components

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.CalendarContract
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.MediaItem
import com.example.notifications.ReleaseNotificationHelper
import com.example.ui.theme.VaultAmber
import com.example.ui.theme.VaultCrimson
import com.example.ui.theme.VaultEmerald
import com.example.ui.theme.VaultIndigo
import com.example.ui.theme.VaultIndigoSoft
import com.example.ui.theme.VaultTextMuted
import com.example.ui.theme.VaultTextPrimary
import com.example.ui.theme.VaultTextSecondary
import java.util.Calendar
import java.util.TimeZone
import java.util.concurrent.TimeUnit

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReleaseQuickActionSheet(
    entry: CalendarReleaseEntry,
    reminderHour: Int = 9,
    reminderMinute: Int = 0,
    onToggleAirDateReminder: (MediaItem) -> Unit = {},
    onViewDetails: (MediaItem) -> Unit,
    onMoveToWatching: (MediaItem) -> Unit,
    onPlusOneEp: (MediaItem) -> Unit,
    onStatusMessage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val item = entry.item
    val hasExactDate = entry.dayKey != null

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = frostedSheetContainerColor(),
        scrimColor = frostedScrimColor(),
        dragHandle = { FrostedSheetDragHandle() },
        modifier = Modifier.testTag("release_quick_action_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header Summary Card
            GlassSurface(
                shape = RoundedCornerShape(16.dp),
                elevated = true,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PosterThumbnail(
                        posterUrl = item.posterUrl(),
                        category = item.categoryEnum(),
                        title = item.title,
                        modifier = Modifier
                            .width(64.dp)
                            .height(94.dp)
                    )

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.titleLarge,
                            color = VaultTextPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = entry.dateLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (entry.isOutNow) VaultEmerald else VaultIndigoSoft
                        )
                        Text(
                            text = entry.detailSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = VaultTextSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            PillBadge(
                                text = entry.badgeLabel,
                                containerColor = if (entry.isOutNow) {
                                    VaultEmerald.copy(alpha = 0.2f)
                                } else {
                                    VaultCrimson.copy(alpha = 0.2f)
                                },
                                contentColor = if (entry.isOutNow) VaultEmerald else VaultCrimson
                            )
                            PillBadge(
                                text = if (entry.isFromWatching) "From Watching" else "Waiting",
                                containerColor = VaultIndigo.copy(alpha = 0.22f),
                                contentColor = VaultIndigoSoft
                            )
                        }
                    }
                }
            }

            // Action 0: Synced Exact-Day Push Notification Switch
            val timeLabel = ReleaseNotificationHelper.formatTimeLabel(reminderHour, reminderMinute)
            val reminderSubtitle = when {
                item.airDateReminderEnabled && entry.dayKey != null -> {
                    val base = "Fires ${entry.dayKey.formatDisplay("MMM d")} at $timeLabel"
                    if (item.isReturningTvSeries()) "$base • Auto-follows next episode" else base
                }
                item.airDateReminderEnabled -> {
                    "Armed — fires at $timeLabel once TMDB announces air date"
                }
                else -> {
                    "Status bar notification on exact release day ($timeLabel)"
                }
            }
            GlassSurface(
                shape = RoundedCornerShape(14.dp),
                elevated = item.airDateReminderEnabled,
                borderOverride = if (item.airDateReminderEnabled) {
                    glassSpecularBorder(width = 1.dp, accentGlow = VaultAmber.copy(alpha = 0.65f))
                } else null,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.NotificationsActive,
                        contentDescription = null,
                        tint = if (item.airDateReminderEnabled) VaultAmber else VaultTextMuted,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Air-Day Push Alert",
                            style = MaterialTheme.typography.titleSmall,
                            color = VaultTextPrimary
                        )
                        Text(
                            text = reminderSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = VaultTextSecondary
                        )
                    }
                    Switch(
                        checked = item.airDateReminderEnabled,
                        onCheckedChange = { onToggleAirDateReminder(item) },
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = VaultAmber,
                            checkedThumbColor = VaultTextPrimary
                        ),
                        modifier = Modifier.testTag("release_sheet_reminder_switch")
                    )
                }
            }

            // Action 1: View Details
            OutlinedButton(
                onClick = {
                    onDismiss()
                    onViewDetails(item)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("release_action_details"),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, VaultIndigoSoft.copy(alpha = 0.5f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = VaultTextPrimary)
            ) {
                Icon(
                    imageVector = Icons.Filled.Info,
                    contentDescription = null,
                    tint = VaultIndigoSoft,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "View Title Details & Episodes",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
            }

            // Action 2: Move to Watching / Log +1 Ep
            Button(
                onClick = {
                    onDismiss()
                    if (entry.isFromWatching) {
                        onPlusOneEp(item)
                    } else {
                        onMoveToWatching(item)
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("release_action_watching"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = VaultCrimson,
                    contentColor = VaultTextPrimary
                )
            ) {
                Icon(
                    imageVector = if (entry.isFromWatching) Icons.Filled.Add else Icons.Filled.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = when {
                        entry.isFromWatching && item.mediaType == "tv" -> "Log +1 Episode"
                        entry.isFromWatching -> "Mark Watched"
                        else -> "Move to Watching"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }

            // Action 3: Add to Device Calendar (zero-permission ACTION_INSERT)
            Button(
                onClick = {
                    val dayKey = entry.dayKey ?: return@Button
                    val launched = launchDeviceCalendarInsert(context, entry, dayKey)
                    if (launched) {
                        onDismiss()
                    } else {
                        onStatusMessage("No calendar app found on this device")
                    }
                },
                enabled = hasExactDate,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("release_action_device_calendar"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = VaultIndigo,
                    contentColor = VaultTextPrimary,
                    disabledContainerColor = VaultIndigo.copy(alpha = 0.28f),
                    disabledContentColor = VaultTextMuted
                )
            ) {
                Icon(
                    imageVector = Icons.Filled.EventAvailable,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (hasExactDate) {
                        "Add to Device Calendar"
                    } else {
                        "Exact Release Date TBA"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (!hasExactDate) {
                Text(
                    text = "Tap Check Releases once TMDB announces an air date to unlock calendar reminders.",
                    style = MaterialTheme.typography.bodySmall,
                    color = VaultAmber,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
        }
    }
}

private fun launchDeviceCalendarInsert(
    context: Context,
    entry: CalendarReleaseEntry,
    dayKey: CalendarDayKey
): Boolean {
    val beginUtcMillis = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        clear()
        set(dayKey.year, dayKey.monthZeroBased, dayKey.dayOfMonth, 0, 0, 0)
    }.timeInMillis
    val endUtcMillis = beginUtcMillis + TimeUnit.DAYS.toMillis(1)

    val eventTitle = if (entry.item.mediaType == "tv") {
        "${entry.item.title} — New Episode / Season"
    } else {
        "${entry.item.title} — Sequel Release"
    }
    val eventDescription = buildString {
        append("WatchVault Release Reminder\n")
        append(entry.detailSubtitle)
        if (entry.item.sourceTag.isNotBlank()) {
            append("\nSource: ${entry.item.sourceTag}")
        }
    }

    val intent = Intent(Intent.ACTION_INSERT).apply {
        data = CalendarContract.Events.CONTENT_URI
        putExtra(CalendarContract.Events.TITLE, eventTitle)
        putExtra(CalendarContract.Events.DESCRIPTION, eventDescription)
        putExtra(CalendarContract.EXTRA_EVENT_ALL_DAY, true)
        putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, beginUtcMillis)
        putExtra(CalendarContract.EXTRA_EVENT_END_TIME, endUtcMillis)
    }

    return try {
        context.startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: Exception) {
        false
    }
}
