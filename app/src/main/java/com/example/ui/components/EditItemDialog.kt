package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.MediaCategory
import com.example.model.MediaItem
import com.example.ui.theme.VaultCrimson
import com.example.ui.theme.VaultEmerald
import com.example.ui.theme.VaultGlassSpecularStart
import com.example.ui.theme.VaultIndigo
import com.example.ui.theme.VaultSurfaceElevated
import com.example.ui.theme.VaultTextPrimary
import com.example.ui.theme.VaultTextSecondary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditItemDialog(
    item: MediaItem,
    availableTags: List<String>,
    availablePlaylists: List<String> = emptyList(),
    onDismiss: () -> Unit,
    onSave: (
        season: Int,
        episode: Int,
        memoryNote: String,
        category: MediaCategory,
        sourceTag: String,
        playlists: List<String>
    ) -> Unit
) {
    var note by remember(item.id) { mutableStateOf(item.memoryNote) }
    var selectedCategory by remember(item.id) { mutableStateOf(item.categoryEnum()) }
    var selectedTag by remember(item.id) { mutableStateOf(item.sourceTag) }
    var selectedPlaylists by remember(item.id) { mutableStateOf(item.playlists) }
    var season by remember(item.id) { mutableIntStateOf(item.currentSeason.coerceAtLeast(1)) }
    var episode by remember(item.id) { mutableIntStateOf(item.currentEpisode.coerceAtLeast(0)) }

    val allTags = remember(availableTags, item.sourceTag) {
        (availableTags + listOfNotNull(item.sourceTag.takeIf { it.isNotBlank() })).distinct()
    }
    val allPlaylists = remember(availablePlaylists, item.playlists) {
        val merged = mutableListOf<String>()
        (availablePlaylists + item.playlists).forEach { name ->
            val clean = name.trim()
            if (clean.isNotEmpty() && merged.none { it.equals(clean, ignoreCase = true) }) {
                merged.add(clean)
            }
        }
        merged
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = frostedDialogContainerColor(),
        title = {
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleLarge,
                color = VaultTextPrimary
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                OutlinedTextField(
                    value = note,
                    onValueChange = { if (it.length <= 2000) note = it },
                    label = { Text(stringResource(R.string.edit_memory_note_label)) },
                    placeholder = { Text(stringResource(R.string.edit_memory_note_placeholder)) },
                    minLines = 2,
                    maxLines = 4,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = VaultSurfaceElevated.copy(alpha = 0.55f),
                        unfocusedContainerColor = VaultSurfaceElevated.copy(alpha = 0.35f),
                        focusedBorderColor = VaultIndigo,
                        unfocusedBorderColor = VaultGlassSpecularStart.copy(alpha = 0.35f),
                        focusedTextColor = VaultTextPrimary,
                        unfocusedTextColor = VaultTextPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_memory_note_input")
                )

                if (item.mediaType == "tv") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        StepperField(
                            label = stringResource(R.string.edit_season_label),
                            value = season,
                            onDecrement = { if (season > 1) season-- },
                            onIncrement = { season++ },
                            modifier = Modifier.weight(1f)
                        )
                        StepperField(
                            label = stringResource(R.string.edit_episode_label),
                            value = episode,
                            onDecrement = { if (episode > 0) episode-- },
                            onIncrement = { episode++ },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.edit_category_label),
                        style = MaterialTheme.typography.labelLarge,
                        color = VaultTextSecondary
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MediaCategory.entries.forEach { cat ->
                            FilterChip(
                                selected = selectedCategory == cat,
                                onClick = { selectedCategory = cat },
                                label = { Text(cat.value) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = VaultIndigo,
                                    selectedLabelColor = VaultTextPrimary
                                )
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.edit_source_tag_label),
                        style = MaterialTheme.typography.labelLarge,
                        color = VaultTextSecondary
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = selectedTag.isBlank(),
                            onClick = { selectedTag = "" },
                            label = { Text(stringResource(R.string.common_none)) }
                        )
                        allTags.forEach { tag ->
                            FilterChip(
                                selected = selectedTag == tag,
                                onClick = { selectedTag = tag },
                                label = { Text(tag) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = VaultCrimson,
                                    selectedLabelColor = VaultTextPrimary
                                )
                            )
                        }
                    }
                }

                if (allPlaylists.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = stringResource(R.string.edit_playlists_label),
                            style = MaterialTheme.typography.labelLarge,
                            color = VaultTextSecondary
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            allPlaylists.forEach { playlist ->
                                val isIn = selectedPlaylists.any { it.equals(playlist, ignoreCase = true) }
                                FilterChip(
                                    selected = isIn,
                                    onClick = {
                                        selectedPlaylists = if (isIn) {
                                            selectedPlaylists.filterNot { it.equals(playlist, ignoreCase = true) }
                                        } else {
                                            (selectedPlaylists + playlist).distinct().take(20)
                                        }
                                    },
                                    label = { Text(playlist) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = VaultEmerald,
                                        selectedLabelColor = VaultTextPrimary
                                    )
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(season, episode, note, selectedCategory, selectedTag, selectedPlaylists)
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = VaultCrimson,
                    contentColor = VaultTextPrimary
                ),
                modifier = Modifier.testTag("save_edit_item_button")
            ) {
                Text(stringResource(R.string.common_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.common_cancel), color = VaultTextSecondary)
            }
        }
    )
}

@Composable
fun StepperField(
    label: String,
    value: Int,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = VaultTextSecondary
        )
        Spacer(modifier = Modifier.height(4.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            IconButton(onClick = onDecrement) {
                Icon(
                    imageVector = Icons.Filled.Remove,
                    contentDescription = stringResource(R.string.edit_decrease_cd, label),
                    tint = VaultTextPrimary
                )
            }
            Text(
                text = value.toString(),
                style = MaterialTheme.typography.titleMedium,
                color = VaultTextPrimary,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
            IconButton(onClick = onIncrement) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = stringResource(R.string.edit_increase_cd, label),
                    tint = VaultTextPrimary
                )
            }
        }
    }
}
