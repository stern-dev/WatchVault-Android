package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.MediaItem
import com.example.ui.theme.VaultAmber
import com.example.ui.theme.VaultCrimson
import com.example.ui.theme.VaultEmerald
import com.example.ui.theme.VaultGlassSpecularStart
import com.example.ui.theme.VaultIndigo
import com.example.ui.theme.VaultIndigoSoft
import com.example.ui.theme.VaultSurfaceElevated
import com.example.ui.theme.VaultTextMuted
import com.example.ui.theme.VaultTextPrimary
import androidx.compose.ui.res.stringResource
import com.example.R
import com.example.ui.theme.VaultTextSecondary

private val SuggestedPlaylistNames = listOf(
    "Comfort Shows",
    "Weekend Picks",
    "Date Night",
    "Rainy Day",
    "Sci-Fi Marathons",
    "Rewatch Classics"
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PlaylistsSheet(
    playlists: List<String>,
    allItems: List<MediaItem>,
    activePlaylistFilter: String?,
    onCreatePlaylist: (String) -> Unit,
    onDeletePlaylist: (String) -> Unit,
    onToggleItemInPlaylist: (MediaItem, String) -> Unit,
    onApplyPlaylistFilter: (String?) -> Unit,
    onOpenItemDetail: (MediaItem) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var newPlaylistName by remember { mutableStateOf("") }
    var editingPlaylistName by remember { mutableStateOf<String?>(null) }
    var playlistToDelete by remember { mutableStateOf<String?>(null) }

    val mergedPlaylists = remember(playlists, allItems) {
        val fromItems = allItems.flatMap { it.playlists }
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        val result = mutableListOf<String>()
        (playlists + fromItems).forEach { name ->
            if (result.none { it.equals(name, ignoreCase = true) }) {
                result.add(name)
            }
        }
        result
    }

    val remainingSuggestions = remember(mergedPlaylists) {
        SuggestedPlaylistNames.filter { suggestion ->
            mergedPlaylists.none { it.equals(suggestion, ignoreCase = true) }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = frostedSheetContainerColor(),
        scrimColor = frostedScrimColor(),
        contentColor = VaultTextPrimary,
        dragHandle = { FrostedSheetDragHandle() }
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .testTag("playlists_sheet"),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.PlaylistPlay,
                            contentDescription = null,
                            tint = VaultEmerald,
                            modifier = Modifier.size(26.dp)
                        )
                        Column {
                            Text(
                                text = "Custom Playlists",
                                style = MaterialTheme.typography.headlineSmall,
                                color = VaultTextPrimary
                            )
                            Text(
                                text = "Organize comfort watches, date nights & marathons across buckets",
                                style = MaterialTheme.typography.bodySmall,
                                color = VaultTextSecondary
                            )
                        }
                    }
                    if (activePlaylistFilter != null) {
                        TextButton(
                            onClick = { onApplyPlaylistFilter(null) },
                            modifier = Modifier.testTag("playlists_clear_filter_button")
                        ) {
                            Text(stringResource(R.string.playlists_clear_filter), color = VaultCrimson)
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = newPlaylistName,
                        onValueChange = { if (it.length <= 50) newPlaylistName = it },
                        placeholder = { Text(stringResource(R.string.playlists_new_placeholder)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                if (newPlaylistName.isNotBlank()) {
                                    onCreatePlaylist(newPlaylistName)
                                    newPlaylistName = ""
                                }
                            }
                        ),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = VaultSurfaceElevated.copy(alpha = 0.58f),
                            unfocusedContainerColor = VaultSurfaceElevated.copy(alpha = 0.4f),
                            focusedBorderColor = VaultEmerald,
                            unfocusedBorderColor = VaultGlassSpecularStart.copy(alpha = 0.35f),
                            focusedTextColor = VaultTextPrimary,
                            unfocusedTextColor = VaultTextPrimary
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("new_playlist_input")
                    )
                    Button(
                        onClick = {
                            if (newPlaylistName.isNotBlank()) {
                                onCreatePlaylist(newPlaylistName)
                                newPlaylistName = ""
                            }
                        },
                        enabled = newPlaylistName.isNotBlank(),
                        modifier = Modifier
                            .height(54.dp)
                            .testTag("create_playlist_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VaultEmerald,
                            contentColor = VaultTextPrimary
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = "Create playlist",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.common_create))
                    }
                }
            }

            if (remainingSuggestions.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Quick Ideas",
                            style = MaterialTheme.typography.labelMedium,
                            color = VaultTextSecondary
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            remainingSuggestions.forEach { suggestion ->
                                FilterChip(
                                    selected = false,
                                    onClick = { onCreatePlaylist(suggestion) },
                                    label = { Text(stringResource(R.string.playlists_suggestion_chip, suggestion)) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = VaultSurfaceElevated.copy(alpha = 0.65f),
                                        labelColor = VaultIndigoSoft
                                    ),
                                    border = FilterChipDefaults.filterChipBorder(
                                        enabled = true,
                                        selected = false,
                                        borderColor = VaultIndigoSoft.copy(alpha = 0.45f)
                                    )
                                )
                            }
                        }
                    }
                }
            }

            if (mergedPlaylists.isEmpty()) {
                item {
                    GlassSurface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        elevated = true
                    ) {
                        Text(
                            text = "No custom playlists yet. Create one above or tap a quick idea.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = VaultTextSecondary,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(mergedPlaylists, key = { it.lowercase() }) { playlist ->
                    val playlistItems = allItems.filter { item ->
                        item.playlists.any { it.equals(playlist, ignoreCase = true) }
                    }
                    val isFilteredHere = activePlaylistFilter.equals(playlist, ignoreCase = true)
                    val isExpanded = editingPlaylistName.equals(playlist, ignoreCase = true)

                    GlassSurface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("playlist_card_$playlist"),
                        shape = RoundedCornerShape(16.dp),
                        elevated = isFilteredHere || isExpanded,
                        tintColor = if (isFilteredHere) VaultEmerald else null,
                        borderOverride = if (isFilteredHere) {
                            glassSpecularBorder(width = 1.5.dp, accentGlow = VaultEmerald)
                        } else null
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = playlist,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = VaultTextPrimary
                                    )
                                    Text(
                                        text = "${playlistItems.size} title${if (playlistItems.size == 1) "" else "s"}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (playlistItems.isNotEmpty()) VaultEmerald else VaultTextMuted
                                    )
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { playlistToDelete = playlist },
                                        modifier = Modifier.testTag("delete_playlist_$playlist")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.DeleteOutline,
                                            contentDescription = "Delete $playlist",
                                            tint = VaultTextMuted
                                        )
                                    }
                                }
                            }

                            if (playlistItems.isNotEmpty()) {
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    items(playlistItems, key = { "${playlist}_${it.id}" }) { item ->
                                        GlassSurface(
                                            onClick = { onOpenItemDetail(item) },
                                            shape = RoundedCornerShape(10.dp),
                                            elevated = true,
                                            modifier = Modifier.width(82.dp)
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(6.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                PosterThumbnail(
                                                    posterUrl = item.posterUrl(),
                                                    category = item.categoryEnum(),
                                                    title = item.title,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(94.dp)
                                                )
                                                Text(
                                                    text = item.title,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = VaultTextPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        editingPlaylistName = if (isExpanded) null else playlist
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("manage_playlist_items_$playlist"),
                                    shape = RoundedCornerShape(10.dp),
                                    border = glassSpecularBorder()
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.PlaylistAdd,
                                        contentDescription = null,
                                        tint = VaultIndigoSoft,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (isExpanded) "Done Adding" else "Add Titles",
                                        color = VaultTextPrimary
                                    )
                                }

                                Button(
                                    onClick = {
                                        onApplyPlaylistFilter(if (isFilteredHere) null else playlist)
                                        onDismiss()
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("filter_by_playlist_$playlist"),
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isFilteredHere) VaultSurfaceElevated else VaultEmerald,
                                        contentColor = VaultTextPrimary
                                    )
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.FilterList,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(if (isFilteredHere) "Unfilter" else "View in Tabs")
                                }
                            }

                            if (isExpanded) {
                                FrostedHairlineDivider()
                                if (allItems.isEmpty()) {
                                    Text(
                                        text = "Add titles to your vault first to assign them here.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = VaultTextMuted
                                    )
                                } else {
                                    Text(
                                        text = "Tap any title to toggle membership in \"$playlist\":",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = VaultTextSecondary
                                    )
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        allItems.sortedBy { it.title.lowercase() }.forEach { vaultItem ->
                                            val inList = vaultItem.playlists.any {
                                                it.equals(playlist, ignoreCase = true)
                                            }
                                            GlassSurface(
                                                onClick = { onToggleItemInPlaylist(vaultItem, playlist) },
                                                shape = RoundedCornerShape(10.dp),
                                                elevated = inList,
                                                tintColor = if (inList) VaultEmerald else null,
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Checkbox(
                                                        checked = inList,
                                                        onCheckedChange = {
                                                            onToggleItemInPlaylist(vaultItem, playlist)
                                                        },
                                                        colors = CheckboxDefaults.colors(
                                                            checkedColor = VaultEmerald,
                                                            uncheckedColor = VaultTextMuted
                                                        )
                                                    )
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = vaultItem.title,
                                                            style = MaterialTheme.typography.bodyMedium,
                                                            color = VaultTextPrimary,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        Text(
                                                            text = "${vaultItem.bucketEnum().label} • ${vaultItem.category}",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = VaultTextMuted
                                                        )
                                                    }
                                                    Icon(
                                                        imageVector = if (inList) {
                                                            Icons.Filled.CheckCircle
                                                        } else {
                                                            Icons.Outlined.RadioButtonUnchecked
                                                        },
                                                        contentDescription = null,
                                                        tint = if (inList) VaultEmerald else VaultTextMuted,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val confirmDeleteName = playlistToDelete
    if (confirmDeleteName != null) {
        AlertDialog(
            onDismissRequest = { playlistToDelete = null },
            containerColor = frostedDialogContainerColor(),
            title = {
                Text(stringResource(R.string.playlists_delete_confirm_title, confirmDeleteName), color = VaultTextPrimary)
            },
            text = {
                Text(
                    text = "This removes the playlist and untags any titles assigned to it without deleting titles from your vault.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = VaultTextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeletePlaylist(confirmDeleteName)
                        if (activePlaylistFilter.equals(confirmDeleteName, ignoreCase = true)) {
                            onApplyPlaylistFilter(null)
                        }
                        playlistToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VaultCrimson,
                        contentColor = VaultTextPrimary
                    )
                ) {
                    Text(stringResource(R.string.common_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { playlistToDelete = null }) {
                    Text(stringResource(R.string.common_cancel), color = VaultTextSecondary)
                }
            }
        )
    }
}
