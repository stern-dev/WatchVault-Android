package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.MediaBucket
import com.example.ui.theme.VaultCrimson
import com.example.ui.theme.VaultEmerald
import com.example.ui.theme.VaultIndigo
import com.example.ui.theme.VaultIndigoSoft
import com.example.ui.theme.VaultTextPrimary
import androidx.compose.ui.res.stringResource
import com.example.R
import com.example.ui.theme.VaultTextSecondary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BatchSelectionBar(
    selectedCount: Int,
    availableSourceTags: List<String>,
    availablePlaylists: List<String> = emptyList(),
    onSelectAll: () -> Unit,
    onMoveToBucket: (MediaBucket) -> Unit,
    onApplySourceTag: (String) -> Unit,
    onAssignPlaylist: (String, Boolean) -> Unit = { _, _ -> },
    onDeleteSelected: () -> Unit,
    onClearSelection: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showMoveDialog by remember { mutableStateOf(false) }
    var showTagDialog by remember { mutableStateOf(false) }
    var showPlaylistDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    GlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("batch_selection_bar"),
        shape = RoundedCornerShape(18.dp),
        elevated = true,
        tintColor = VaultIndigo,
        borderOverride = glassSpecularBorder(width = 1.5.dp, accentGlow = VaultIndigoSoft)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                IconButton(
                    onClick = onClearSelection,
                    modifier = Modifier.testTag("batch_clear_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Exit multi-select mode",
                        tint = VaultTextPrimary
                    )
                }
                Text(
                    text = "$selectedCount selected",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = VaultTextPrimary
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                IconButton(
                    onClick = onSelectAll,
                    modifier = Modifier.testTag("batch_select_all_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.SelectAll,
                        contentDescription = "Select all items in tab",
                        tint = VaultTextPrimary
                    )
                }
                IconButton(
                    onClick = { showMoveDialog = true },
                    modifier = Modifier.testTag("batch_move_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.DriveFileMove,
                        contentDescription = "Move selected titles to another bucket",
                        tint = VaultIndigoSoft
                    )
                }
                IconButton(
                    onClick = { showTagDialog = true },
                    modifier = Modifier.testTag("batch_tag_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Label,
                        contentDescription = "Apply source tag to selected titles",
                        tint = VaultTextPrimary
                    )
                }
                if (availablePlaylists.isNotEmpty()) {
                    IconButton(
                        onClick = { showPlaylistDialog = true },
                        modifier = Modifier.testTag("batch_playlist_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.PlaylistAdd,
                            contentDescription = "Assign selected titles to custom playlist",
                            tint = VaultEmerald
                        )
                    }
                }
                IconButton(
                    onClick = { showDeleteConfirm = true },
                    modifier = Modifier.testTag("batch_delete_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = "Delete selected titles",
                        tint = VaultCrimson
                    )
                }
            }
        }
    }

    if (showMoveDialog) {
        AlertDialog(
            onDismissRequest = { showMoveDialog = false },
            containerColor = frostedDialogContainerColor(),
            title = {
                Text(stringResource(R.string.batch_move_title, selectedCount), color = VaultTextPrimary)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    MediaBucket.entries.forEach { bucket ->
                        GlassSurface(
                            onClick = {
                                showMoveDialog = false
                                onMoveToBucket(bucket)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("batch_move_target_${bucket.value}"),
                            shape = RoundedCornerShape(12.dp),
                            elevated = true
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.DriveFileMove,
                                    contentDescription = null,
                                    tint = VaultIndigoSoft,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "Move to ${bucket.label}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = VaultTextPrimary
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showMoveDialog = false }) {
                    Text(stringResource(R.string.common_cancel), color = VaultTextSecondary)
                }
            }
        )
    }

    if (showTagDialog) {
        AlertDialog(
            onDismissRequest = { showTagDialog = false },
            containerColor = frostedDialogContainerColor(),
            title = {
                Text(stringResource(R.string.batch_tag_title, selectedCount), color = VaultTextPrimary)
            },
            text = {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GlassSurface(
                        onClick = {
                            showTagDialog = false
                            onApplySourceTag("")
                        },
                        modifier = Modifier.testTag("batch_tag_clear"),
                        shape = RoundedCornerShape(10.dp),
                        elevated = true
                    ) {
                        Text(
                            text = "None (Clear)",
                            style = MaterialTheme.typography.labelLarge,
                            color = VaultTextSecondary,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp)
                        )
                    }
                    availableSourceTags.forEach { tag ->
                        GlassSurface(
                            onClick = {
                                showTagDialog = false
                                onApplySourceTag(tag)
                            },
                            modifier = Modifier.testTag("batch_tag_option_$tag"),
                            shape = RoundedCornerShape(10.dp),
                            elevated = true,
                            tintColor = VaultIndigo
                        ) {
                            Text(
                                text = tag,
                                style = MaterialTheme.typography.labelLarge,
                                color = VaultTextPrimary,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showTagDialog = false }) {
                    Text(stringResource(R.string.common_cancel), color = VaultTextSecondary)
                }
            }
        )
    }

    if (showPlaylistDialog) {
        AlertDialog(
            onDismissRequest = { showPlaylistDialog = false },
            containerColor = frostedDialogContainerColor(),
            title = {
                Text(stringResource(R.string.batch_playlists_title, selectedCount), color = VaultTextPrimary)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    availablePlaylists.forEach { playlist ->
                        GlassSurface(
                            shape = RoundedCornerShape(12.dp),
                            elevated = true,
                            tintColor = VaultEmerald
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = playlist,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = VaultTextPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    TextButton(
                                        onClick = {
                                            showPlaylistDialog = false
                                            onAssignPlaylist(playlist, false)
                                        },
                                        modifier = Modifier.testTag("batch_playlist_remove_$playlist")
                                    ) {
                                        Text(stringResource(R.string.common_remove), color = VaultCrimson)
                                    }
                                    Button(
                                        onClick = {
                                            showPlaylistDialog = false
                                            onAssignPlaylist(playlist, true)
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = VaultEmerald,
                                            contentColor = VaultTextPrimary
                                        ),
                                        modifier = Modifier.testTag("batch_playlist_add_$playlist")
                                    ) {
                                        Text(stringResource(R.string.common_add))
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPlaylistDialog = false }) {
                    Text(stringResource(R.string.common_cancel), color = VaultTextSecondary)
                }
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = frostedDialogContainerColor(),
            title = {
                Text(stringResource(R.string.batch_remove_title, selectedCount), color = VaultTextPrimary)
            },
            text = {
                Text(
                    text = "These titles will be permanently removed from your synced WatchVault library.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = VaultTextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteSelected()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VaultCrimson,
                        contentColor = VaultTextPrimary
                    ),
                    modifier = Modifier.testTag("batch_confirm_delete_button")
                ) {
                    Text(stringResource(R.string.common_remove))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text(stringResource(R.string.common_cancel), color = VaultTextSecondary)
                }
            }
        )
    }
}
