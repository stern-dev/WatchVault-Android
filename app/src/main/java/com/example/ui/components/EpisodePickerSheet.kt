package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.MediaItem
import com.example.model.SeasonInfo
import com.example.ui.theme.VaultCrimson
import com.example.ui.theme.VaultEmerald
import com.example.ui.theme.VaultGlassSpecularStart
import com.example.ui.theme.VaultIndigo
import com.example.ui.theme.VaultSurfaceElevated
import com.example.ui.theme.VaultTextPrimary
import androidx.compose.ui.res.stringResource
import com.example.R
import com.example.ui.theme.VaultTextSecondary

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EpisodePickerSheet(
    item: MediaItem,
    onSelectEpisode: (season: Int, episode: Int) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val seasons = remember(item.seasonsMap, item.totalSeasons) {
        val list = if (item.regularSeasons().isNotEmpty()) item.regularSeasons() else item.seasonsMap
        if (list.isNotEmpty()) {
            list.sortedBy { it.seasonNumber }
        } else {
            (1..item.totalSeasons.coerceAtLeast(1)).map { SeasonInfo(it, 24) }
        }
    }

    var selectedSeason by remember(item.id) {
        mutableIntStateOf(
            seasons.firstOrNull { it.seasonNumber == item.currentSeason }?.seasonNumber
                ?: seasons.firstOrNull()?.seasonNumber
                ?: 1
        )
    }

    val currentSeasonInfo = seasons.firstOrNull { it.seasonNumber == selectedSeason }
    val epCount = (currentSeasonInfo?.episodeCount ?: 24).coerceIn(1, 200)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = frostedSheetContainerColor(),
        scrimColor = frostedScrimColor(),
        contentColor = VaultTextPrimary,
        dragHandle = { FrostedSheetDragHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = VaultTextPrimary
                )
                Text(
                    text = "Tap any episode to jump right to it (${item.progressSummary()})",
                    style = MaterialTheme.typography.bodySmall,
                    color = VaultTextSecondary
                )
            }

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 2.dp)
            ) {
                items(seasons, key = { it.seasonNumber }) { season ->
                    val isSelected = season.seasonNumber == selectedSeason
                    FilterChip(
                        selected = isSelected,
                        onClick = { selectedSeason = season.seasonNumber },
                        label = {
                            val label = if (season.seasonNumber == 0) {
                                "Specials (${season.episodeCount})"
                            } else {
                                "S${season.seasonNumber.toString().padStart(2, '0')} (${season.episodeCount})"
                            }
                            Text(label)
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = VaultIndigo,
                            selectedLabelColor = VaultTextPrimary,
                            containerColor = VaultSurfaceElevated.copy(alpha = 0.65f),
                            labelColor = VaultTextSecondary
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = isSelected,
                            borderColor = VaultGlassSpecularStart.copy(alpha = 0.35f),
                            selectedBorderColor = VaultIndigo
                        ),
                        modifier = Modifier.testTag("picker_season_${season.seasonNumber}")
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Season $selectedSeason Episodes",
                    style = MaterialTheme.typography.labelLarge,
                    color = VaultTextSecondary
                )
                Button(
                    onClick = {
                        onSelectEpisode(selectedSeason, 0)
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VaultSurfaceElevated,
                        contentColor = VaultTextSecondary
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    modifier = Modifier.height(36.dp)
                ) {
                    Text(stringResource(R.string.episode_picker_not_started), style = MaterialTheme.typography.labelSmall)
                }
            }

            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 58.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 300.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(epCount) { index ->
                    val epNum = index + 1
                    val isCurrent = selectedSeason == item.currentSeason && epNum == item.currentEpisode
                    val isWatched = selectedSeason < item.currentSeason ||
                        (selectedSeason == item.currentSeason && epNum < item.currentEpisode)

                    val bgColor = when {
                        isCurrent -> VaultCrimson.copy(alpha = 0.88f)
                        isWatched -> VaultEmerald.copy(alpha = 0.22f)
                        else -> VaultSurfaceElevated.copy(alpha = 0.62f)
                    }
                    val tileBorder = when {
                        isCurrent -> glassSpecularBorder(accentGlow = VaultCrimson)
                        isWatched -> glassSpecularBorder(accentGlow = VaultEmerald.copy(alpha = 0.72f))
                        else -> glassSpecularBorder()
                    }
                    val textColor = when {
                        isCurrent -> VaultTextPrimary
                        isWatched -> VaultEmerald
                        else -> VaultTextPrimary
                    }

                    Surface(
                        modifier = Modifier
                            .height(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                onSelectEpisode(selectedSeason, epNum)
                                onDismiss()
                            }
                            .testTag("picker_ep_${selectedSeason}_$epNum"),
                        shape = RoundedCornerShape(10.dp),
                        color = bgColor,
                        border = tileBorder
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "E${epNum.toString().padStart(2, '0')}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                color = textColor
                            )
                        }
                    }
                }
            }
        }
    }
}
