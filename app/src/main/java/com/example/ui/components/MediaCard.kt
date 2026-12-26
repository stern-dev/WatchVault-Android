package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.model.MediaBucket
import com.example.model.MediaCategory
import com.example.model.MediaItem
import com.example.ui.theme.VaultAmber
import com.example.ui.theme.VaultBorder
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
import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun MediaCard(
    item: MediaItem,
    bucket: MediaBucket,
    onCardClick: () -> Unit,
    onEditDialogClick: () -> Unit,
    onSaveInlineNote: (String) -> Unit,
    onMoveToBucket: (MediaBucket) -> Unit,
    onDeleteClick: () -> Unit,
    onPlusOneEp: (() -> Unit)? = null,
    onMinusOneEp: (() -> Unit)? = null,
    onOpenEpisodePicker: (() -> Unit)? = null,
    onMoveToWatchingFromWaiting: (() -> Unit)? = null,
    onStartWatching: (() -> Unit)? = null,
    onTogglePin: (() -> Unit)? = null,
    onRewatchClick: (() -> Unit)? = null,
    selectionMode: Boolean = false,
    isSelected: Boolean = false,
    isActiveDetail: Boolean = false,
    compactDensity: Boolean = false,
    onToggleSelect: (() -> Unit)? = null,
    onLongPress: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var menuExpanded by remember { mutableStateOf(false) }
    var isEditingNoteInline by remember(item.id) { mutableStateOf(false) }
    var draftNote by remember(item.id, item.memoryNote) { mutableStateOf(item.memoryNote) }
    val haptic = LocalHapticFeedback.current

    val swipeRightMeta: Triple<String, ImageVector, Color> = when (bucket) {
        MediaBucket.WATCHING -> if (item.mediaType == "tv" && onPlusOneEp != null) {
            Triple("+1 Ep", Icons.Filled.Add, VaultCrimson)
        } else {
            Triple("Watched", Icons.Filled.Check, VaultEmerald)
        }
        MediaBucket.WAITING -> Triple("Watching", Icons.Filled.PlayArrow, VaultCrimson)
        MediaBucket.UP_NEXT -> Triple("Start Watching", Icons.Filled.PlayArrow, VaultCrimson)
        MediaBucket.WATCHED -> Triple("Rewatch", Icons.Filled.Replay, VaultIndigo)
    }

    val swipeLeftMeta: Triple<String, ImageVector, Color> = when (bucket) {
        MediaBucket.WATCHING -> Triple("Up Next", Icons.Filled.BookmarkAdd, VaultAmber)
        MediaBucket.WAITING -> Triple("Watched", Icons.Filled.Check, VaultEmerald)
        MediaBucket.UP_NEXT -> Triple("Watched", Icons.Filled.Check, VaultEmerald)
        MediaBucket.WATCHED -> Triple("Up Next", Icons.Filled.BookmarkAdd, VaultAmber)
    }

    val latestOnSwipeRight by rememberUpdatedState {
        when (bucket) {
            MediaBucket.WATCHING -> {
                if (item.mediaType == "tv" && onPlusOneEp != null) {
                    onPlusOneEp()
                } else {
                    onMoveToBucket(MediaBucket.WATCHED)
                }
            }
            MediaBucket.WAITING -> onMoveToWatchingFromWaiting?.invoke() ?: onMoveToBucket(MediaBucket.WATCHING)
            MediaBucket.UP_NEXT -> onStartWatching?.invoke() ?: onMoveToBucket(MediaBucket.WATCHING)
            MediaBucket.WATCHED -> onRewatchClick?.invoke() ?: onMoveToBucket(MediaBucket.WATCHING)
        }
    }
    val latestOnSwipeLeft by rememberUpdatedState {
        when (bucket) {
            MediaBucket.WATCHING -> onMoveToBucket(MediaBucket.UP_NEXT)
            MediaBucket.WAITING -> onMoveToBucket(MediaBucket.WATCHED)
            MediaBucket.UP_NEXT -> onMoveToBucket(MediaBucket.WATCHED)
            MediaBucket.WATCHED -> onMoveToBucket(MediaBucket.UP_NEXT)
        }
    }

    val dismissState = rememberSwipeToDismissBoxState(
        positionalThreshold = { totalDistance -> totalDistance * 0.35f }
    )

    LaunchedEffect(dismissState.currentValue) {
        when (dismissState.currentValue) {
            SwipeToDismissBoxValue.StartToEnd -> {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                latestOnSwipeRight()
                dismissState.reset()
            }
            SwipeToDismissBoxValue.EndToStart -> {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                latestOnSwipeLeft()
                dismissState.reset()
            }
            SwipeToDismissBoxValue.Settled -> Unit
        }
    }

    val borderOverride: BorderStroke? = when {
        isSelected ->
            glassSpecularBorder(width = 2.dp, accentGlow = VaultCrimson)
        isActiveDetail ->
            glassSpecularBorder(width = 2.dp, accentGlow = VaultCrimson.copy(alpha = 0.92f))
        bucket == MediaBucket.WAITING && item.hasNewUpdate ->
            BorderStroke(1.5.dp, Brush.linearGradient(listOf(VaultIndigoSoft, VaultCrimson)))
        bucket == MediaBucket.UP_NEXT && item.pinned ->
            glassSpecularBorder(width = 1.5.dp, accentGlow = VaultAmber.copy(alpha = 0.85f))
        else -> null
    }

    SwipeToDismissBox(
        state = dismissState,
        gesturesEnabled = !selectionMode && !isEditingNoteInline,
        modifier = modifier.fillMaxWidth(),
        backgroundContent = {
            val direction = dismissState.dismissDirection
            val isRight = direction == SwipeToDismissBoxValue.StartToEnd
            val (label, icon, tint) = if (isRight) swipeRightMeta else swipeLeftMeta
            val bgColor = if (direction == SwipeToDismissBoxValue.Settled) {
                Color.Transparent
            } else {
                tint.copy(alpha = 0.24f)
            }
            Surface(
                modifier = Modifier.fillMaxSize(),
                shape = MaterialTheme.shapes.large,
                color = bgColor,
                border = if (direction == SwipeToDismissBoxValue.Settled) null else BorderStroke(1.dp, tint.copy(alpha = 0.65f))
            ) {
                if (direction != SwipeToDismissBoxValue.Settled) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = if (isRight) Arrangement.Start else Arrangement.End
                    ) {
                        if (isRight) {
                            Icon(imageVector = icon, contentDescription = null, tint = tint)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                color = tint,
                                fontWeight = FontWeight.Bold
                            )
                        } else {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                color = tint,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(imageVector = icon, contentDescription = null, tint = tint)
                        }
                    }
                }
            }
        }
    ) {
        GlassSurface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.large)
                .combinedClickable(
                    onClick = {
                        if (selectionMode) {
                            onToggleSelect?.invoke()
                        } else {
                            onCardClick()
                        }
                    },
                    onLongClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onLongPress?.invoke() ?: onToggleSelect?.invoke()
                    }
                )
                .testTag("media_card_${item.tmdbId}"),
            shape = MaterialTheme.shapes.large,
            tintColor = when {
                isSelected -> VaultCrimson
                isActiveDetail -> VaultCrimson.copy(alpha = 0.65f)
                else -> null
            },
            borderOverride = borderOverride
        ) {
            Column(modifier = Modifier.padding(if (compactDensity) 10.dp else 14.dp)) {
            if (bucket == MediaBucket.WAITING && item.hasNewUpdate) {
                GlassSurface(
                    shape = RoundedCornerShape(8.dp),
                    tintColor = VaultIndigo,
                    borderOverride = glassSpecularBorder(
                        width = 1.dp,
                        accentGlow = VaultIndigoSoft.copy(alpha = 0.72f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = "New release",
                            tint = VaultIndigoSoft,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "New Season / Sequel Out!",
                            style = MaterialTheme.typography.labelLarge,
                            color = VaultIndigoSoft
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(if (compactDensity) 10.dp else 12.dp),
                verticalAlignment = Alignment.Top
            ) {
                PosterThumbnail(
                    posterUrl = item.posterUrl(),
                    category = item.categoryEnum(),
                    title = item.title,
                    modifier = Modifier
                        .width(if (compactDensity) 62.dp else 78.dp)
                        .height(if (compactDensity) 92.dp else 114.dp)
                )

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleLarge,
                                color = VaultTextPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (item.releaseYear.isNotBlank() || item.seriesStatus.isNotBlank()) {
                                val meta = listOfNotNull(
                                    item.releaseYear.takeIf { it.isNotBlank() },
                                    item.seriesStatus.takeIf { it.isNotBlank() }
                                ).joinToString(" • ")
                                Text(
                                    text = meta,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VaultTextMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (selectionMode) {
                                IconButton(
                                    onClick = { onToggleSelect?.invoke() },
                                    modifier = Modifier.testTag("select_card_${item.tmdbId}")
                                ) {
                                    Icon(
                                        imageVector = if (isSelected) Icons.Filled.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                                        contentDescription = if (isSelected) "Deselect ${item.title}" else "Select ${item.title}",
                                        tint = if (isSelected) VaultCrimson else VaultTextMuted,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            } else if (bucket == MediaBucket.UP_NEXT && onTogglePin != null) {
                                IconButton(
                                    onClick = onTogglePin,
                                    modifier = Modifier.testTag("pin_button_${item.tmdbId}")
                                ) {
                                    Icon(
                                        imageVector = if (item.pinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                                        contentDescription = if (item.pinned) "Unpin ${item.title}" else "Pin ${item.title} to top",
                                        tint = if (item.pinned) VaultAmber else VaultTextMuted,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }

                            if (!selectionMode) {
                            Box {
                                IconButton(
                                    onClick = { menuExpanded = true },
                                    modifier = Modifier.testTag("card_menu_${item.tmdbId}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.MoreVert,
                                        contentDescription = "More options for ${item.title}",
                                        tint = VaultTextSecondary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                DropdownMenu(
                                    expanded = menuExpanded,
                                    onDismissRequest = { menuExpanded = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.card_menu_details)) },
                                        leadingIcon = {
                                            Icon(Icons.Filled.Info, contentDescription = null)
                                        },
                                        onClick = {
                                            menuExpanded = false
                                            onCardClick()
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.card_menu_edit)) },
                                        leadingIcon = {
                                            Icon(Icons.Filled.EditNote, contentDescription = null)
                                        },
                                        onClick = {
                                            menuExpanded = false
                                            onEditDialogClick()
                                        }
                                    )
                                    MediaBucket.entries
                                        .filter { it != bucket }
                                        .forEach { target ->
                                            DropdownMenuItem(
                                                text = { Text(stringResource(R.string.card_menu_move_to, target.label)) },
                                                onClick = {
                                                    menuExpanded = false
                                                    onMoveToBucket(target)
                                                }
                                            )
                                        }
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.card_menu_remove), color = VaultCrimson) },
                                        leadingIcon = {
                                            Icon(
                                                Icons.Filled.DeleteOutline,
                                                contentDescription = null,
                                                tint = VaultCrimson
                                            )
                                        },
                                        onClick = {
                                            menuExpanded = false
                                            onDeleteClick()
                                        }
                                    )
                                }
                            }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PillBadge(
                            text = item.category,
                            containerColor = when (item.categoryEnum()) {
                                MediaCategory.ANIMATION -> VaultIndigo.copy(alpha = 0.2f)
                                MediaCategory.TV_SHOW -> VaultCrimson.copy(alpha = 0.16f)
                                MediaCategory.MOVIE -> VaultSurfaceElevated
                            },
                            contentColor = when (item.categoryEnum()) {
                                MediaCategory.ANIMATION -> VaultIndigoSoft
                                MediaCategory.TV_SHOW -> VaultTextPrimary
                                MediaCategory.MOVIE -> VaultTextSecondary
                            }
                        )
                        if (item.sourceTag.isNotBlank()) {
                            PillBadge(
                                text = item.sourceTag,
                                containerColor = VaultSurfaceElevated,
                                contentColor = VaultTextSecondary
                            )
                        }
                        if (bucket == MediaBucket.UP_NEXT && item.pinned) {
                            PillBadge(
                                text = "Pinned",
                                containerColor = VaultAmber.copy(alpha = 0.2f),
                                contentColor = VaultAmber
                            )
                        }
                        if (bucket == MediaBucket.WATCHED && item.watchedOrder != null) {
                            PillBadge(
                                text = "#${item.watchedOrder}",
                                containerColor = VaultEmerald.copy(alpha = 0.2f),
                                contentColor = VaultEmerald
                            )
                        }
                        if (item.rewatchCount > 0) {
                            PillBadge(
                                text = "Rewatch ×${item.rewatchCount}",
                                containerColor = VaultIndigo.copy(alpha = 0.2f),
                                contentColor = VaultIndigoSoft
                            )
                        }
                        if (item.personalRating > 0) {
                            PillBadge(
                                text = "★ ${item.personalRating}",
                                containerColor = VaultAmber.copy(alpha = 0.2f),
                                contentColor = VaultAmber
                            )
                        }
                        item.playlists.take(2).forEach { playlist ->
                            PillBadge(
                                text = playlist,
                                containerColor = VaultEmerald.copy(alpha = 0.18f),
                                contentColor = VaultEmerald
                            )
                        }
                        if (item.playlists.size > 2) {
                            PillBadge(
                                text = "+${item.playlists.size - 2} lists",
                                containerColor = VaultEmerald.copy(alpha = 0.14f),
                                contentColor = VaultEmerald
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    when (bucket) {
                        MediaBucket.WATCHING -> {
                            val canOpenPicker = item.mediaType == "tv" && onOpenEpisodePicker != null
                            if (canOpenPicker) {
                                GlassSurface(
                                    onClick = { onOpenEpisodePicker() },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("episode_picker_trigger_${item.tmdbId}"),
                                    shape = RoundedCornerShape(8.dp),
                                    elevated = true
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = item.progressSummary(),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = VaultTextPrimary
                                        )
                                        Icon(
                                            imageVector = Icons.Filled.Tune,
                                            contentDescription = "Open season and episode picker",
                                            tint = VaultIndigoSoft,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            } else {
                                Text(
                                    text = item.progressSummary(),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = VaultTextPrimary
                                )
                            }
                            if (item.mediaType == "tv" && item.totalEpisodesCount() > 0) {
                                Spacer(modifier = Modifier.height(6.dp))
                                LinearProgressIndicator(
                                    progress = { item.progressFraction() },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(5.dp)
                                        .clip(RoundedCornerShape(4.dp)),
                                    color = VaultCrimson,
                                    trackColor = VaultSurfaceElevated
                                )
                            }
                        }
                        MediaBucket.WAITING -> {
                            val waitingInfo = item.sequelInfo?.takeIf { it.isNotBlank() }
                                ?: "Seasons tracked: ${item.totalSeasons} • Status: ${item.seriesStatus.ifBlank { "Ongoing" }}"
                            Text(
                                text = waitingInfo,
                                style = MaterialTheme.typography.bodySmall,
                                color = VaultIndigoSoft,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            val countdown = item.releaseCountdownLabel()
                            if (countdown != null) {
                                Spacer(modifier = Modifier.height(5.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Schedule,
                                        contentDescription = null,
                                        tint = VaultAmber,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = countdown,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = VaultAmber
                                    )
                                }
                            }
                        }
                        MediaBucket.UP_NEXT -> {
                            val queuedMeta = if (item.mediaType == "tv") {
                                "${item.totalSeasons} season(s) • ${item.totalEpisodesCount()} eps"
                            } else {
                                item.sequelInfo?.takeIf { it.isNotBlank() } ?: "Ready to start"
                            }
                            Text(
                                text = queuedMeta,
                                style = MaterialTheme.typography.bodySmall,
                                color = VaultTextSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        MediaBucket.WATCHED -> {
                            val dateToShow = item.completedAt ?: item.updatedAt ?: Timestamp.now()
                            val formattedDate = remember(dateToShow) {
                                SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(dateToShow.toDate())
                            }
                            val watchedSubtitle = if (item.mediaType == "tv") {
                                "Completed $formattedDate • ${item.totalSeasons} season(s)"
                            } else {
                                "Watched $formattedDate"
                            }
                            Text(
                                text = watchedSubtitle,
                                style = MaterialTheme.typography.labelMedium,
                                color = VaultEmerald
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Inline Memory Note Box
            if (isEditingNoteInline) {
                GlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    elevated = true,
                    borderOverride = BorderStroke(1.dp, VaultIndigoSoft.copy(alpha = 0.85f))
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        OutlinedTextField(
                            value = draftNote,
                            onValueChange = { if (it.length <= 2000) draftNote = it },
                            placeholder = {
                                Text(
                                    text = "Stopped at 24:10 right after vault escape…",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = VaultTextMuted
                                )
                            },
                            minLines = 2,
                            maxLines = 4,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = VaultIndigo,
                                unfocusedBorderColor = VaultBorder,
                                focusedTextColor = VaultTextPrimary,
                                unfocusedTextColor = VaultTextPrimary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("inline_note_input_${item.tmdbId}")
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            IconButton(
                                onClick = {
                                    draftNote = item.memoryNote
                                    isEditingNoteInline = false
                                },
                                modifier = Modifier.testTag("inline_note_cancel_${item.tmdbId}")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Cancel note edit",
                                    tint = VaultTextSecondary
                                )
                            }
                            IconButton(
                                onClick = {
                                    onSaveInlineNote(draftNote)
                                    isEditingNoteInline = false
                                },
                                modifier = Modifier.testTag("inline_note_save_${item.tmdbId}")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = "Save note",
                                    tint = VaultEmerald
                                )
                            }
                        }
                    }
                }
            } else {
                GlassSurface(
                    onClick = {
                        draftNote = item.memoryNote
                        isEditingNoteInline = true
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("memory_note_box_${item.tmdbId}"),
                    shape = RoundedCornerShape(10.dp),
                    elevated = true
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.EditNote,
                            contentDescription = "Edit memory note",
                            tint = if (item.memoryNote.isBlank()) VaultTextMuted else VaultIndigoSoft,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = item.memoryNote.ifBlank { "Tap to add memory note (timestamp, plot cue…)" },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (item.memoryNote.isBlank()) VaultTextMuted else VaultTextPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Primary one-tap CTAs per bucket
            when (bucket) {
                MediaBucket.WATCHING -> {
                    if (onPlusOneEp != null) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (item.mediaType == "tv" && onMinusOneEp != null) {
                                OutlinedButton(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onMinusOneEp()
                                    },
                                    enabled = item.currentEpisode > 0 || item.currentSeason > 1,
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("minus_one_ep_button_${item.tmdbId}"),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, VaultBorder)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Remove,
                                        contentDescription = "Undo 1 episode",
                                        tint = VaultTextPrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("1", color = VaultTextPrimary)
                                }
                            }
                            Button(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onPlusOneEp()
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("plus_one_ep_button_${item.tmdbId}"),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = VaultCrimson,
                                    contentColor = VaultTextPrimary
                                )
                            ) {
                                Icon(
                                    imageVector = if (item.mediaType == "movie") Icons.Filled.Check else Icons.Filled.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (item.mediaType == "movie") "Mark Watched" else "+1 Ep",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
                MediaBucket.WAITING -> {
                    if (onMoveToWatchingFromWaiting != null) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onMoveToWatchingFromWaiting()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("move_to_watching_button_${item.tmdbId}"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (item.hasNewUpdate) VaultIndigo else VaultSurfaceElevated,
                                contentColor = VaultTextPrimary
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Move to Watching",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
                MediaBucket.UP_NEXT -> {
                    if (onStartWatching != null) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onStartWatching()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("start_watching_button_${item.tmdbId}"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VaultCrimson,
                                contentColor = VaultTextPrimary
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Start Watching",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
                MediaBucket.WATCHED -> {
                    if (onRewatchClick != null) {
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onRewatchClick()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("rewatch_button_${item.tmdbId}"),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, VaultBorder)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Replay,
                                contentDescription = null,
                                tint = VaultIndigoSoft,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (item.rewatchCount > 0) "Rewatch Again" else "Rewatch",
                                style = MaterialTheme.typography.labelLarge,
                                color = VaultTextPrimary
                            )
                        }
                    }
                }
            }
        }
    }
    }
}

@Composable
fun PosterThumbnail(
    posterUrl: String?,
    category: MediaCategory,
    title: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = VaultSurfaceElevated.copy(alpha = 0.72f),
        border = glassSpecularBorder()
    ) {
        if (posterUrl != null) {
            AsyncImage(
                model = posterUrl,
                contentDescription = "$title poster",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(VaultSurfaceElevated, VaultSurface)
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = when (category) {
                        MediaCategory.MOVIE -> Icons.Filled.Movie
                        MediaCategory.TV_SHOW -> Icons.Filled.Tv
                        MediaCategory.ANIMATION -> Icons.Filled.AutoAwesome
                    },
                    contentDescription = "$title placeholder poster",
                    tint = VaultTextMuted,
                    modifier = Modifier.size(28.dp)
                )
            }
        }
    }
}

@Composable
fun PillBadge(
    text: String,
    containerColor: androidx.compose.ui.graphics.Color,
    contentColor: androidx.compose.ui.graphics.Color
) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = containerColor,
        border = BorderStroke(0.75.dp, VaultGlassSpecularStart.copy(alpha = 0.25f))
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}
