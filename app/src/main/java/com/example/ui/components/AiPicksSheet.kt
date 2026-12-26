package com.example.ui.components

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ai.AiPickMood
import com.example.data.ai.AiPickSuggestion
import com.example.data.tmdb.TmdbSearchCandidate
import com.example.model.MediaCategory
import com.example.model.MediaItem
import com.example.ui.AiPicksUiState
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

data class HydratedAiPick(
    val suggestion: AiPickSuggestion,
    val tmdbCandidate: TmdbSearchCandidate?
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AiPicksSheet(
    uiState: AiPicksUiState,
    findExistingItem: (Long, String) -> MediaItem?,
    onGeneratePicks: (AiPickMood, String) -> Unit,
    onQuickAddPick: (TmdbSearchCandidate) -> Unit,
    onOpenExistingItem: (MediaItem) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedMood by remember { mutableStateOf(uiState.selectedMood) }
    var customPrompt by remember { mutableStateOf(uiState.customPrompt) }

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
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
                .testTag("ai_picks_sheet"),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        tint = VaultIndigoSoft,
                        modifier = Modifier.size(24.dp)
                    )
                    Column {
                        Text(
                            text = "AI Watch Picks",
                            style = MaterialTheme.typography.headlineSmall,
                            color = VaultTextPrimary
                        )
                        Text(
                            text = "Tailored from your watched ratings & genres",
                            style = MaterialTheme.typography.bodySmall,
                            color = VaultTextSecondary
                        )
                    }
                }
            }

            // Mood Presets
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 2.dp)
            ) {
                items(AiPickMood.entries) { mood ->
                    val isSelected = selectedMood == mood
                    FilterChip(
                        selected = isSelected,
                        onClick = { selectedMood = mood },
                        label = { Text(mood.label) },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("ai_mood_${mood.name}"),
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
                            selectedBorderColor = VaultIndigoSoft
                        )
                    )
                }
            }

            OutlinedTextField(
                value = customPrompt,
                onValueChange = { if (it.length <= 200) customPrompt = it },
                label = { Text(stringResource(R.string.ai_picks_vibe_label)) },
                placeholder = { Text(stringResource(R.string.ai_picks_vibe_placeholder)) },
                singleLine = true,
                trailingIcon = {
                    if (customPrompt.isNotEmpty()) {
                        IconButton(onClick = { customPrompt = "" }) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Clear prompt",
                                tint = VaultTextSecondary
                            )
                        }
                    }
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = VaultSurfaceElevated.copy(alpha = 0.55f),
                    unfocusedContainerColor = VaultSurfaceElevated.copy(alpha = 0.38f),
                    focusedBorderColor = VaultIndigoSoft,
                    unfocusedBorderColor = VaultGlassSpecularStart.copy(alpha = 0.35f),
                    focusedTextColor = VaultTextPrimary,
                    unfocusedTextColor = VaultTextPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ai_custom_prompt_input")
            )

            Button(
                onClick = { onGeneratePicks(selectedMood, customPrompt) },
                enabled = !uiState.isLoading,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("generate_ai_picks_button"),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = VaultCrimson,
                    contentColor = VaultTextPrimary
                )
            ) {
                if (uiState.isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = VaultTextPrimary,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(uiState.loadingLabel)
                } else {
                    Icon(
                        imageVector = if (uiState.picks.isEmpty()) Icons.Filled.AutoAwesome else Icons.Filled.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (uiState.picks.isEmpty()) "Curate My Picks" else "Refresh Picks",
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (uiState.error != null) {
                GlassSurface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_picks_error_card"),
                    shape = RoundedCornerShape(14.dp),
                    elevated = true,
                    tintColor = VaultCrimson
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ErrorOutline,
                            contentDescription = null,
                            tint = VaultCrimson,
                            modifier = Modifier.size(22.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Could not generate AI picks",
                                style = MaterialTheme.typography.titleSmall,
                                color = VaultTextPrimary
                            )
                            Text(
                                text = uiState.error,
                                style = MaterialTheme.typography.bodySmall,
                                color = VaultTextSecondary
                            )
                        }
                    }
                }
            }

            if (uiState.tasteSummary != null) {
                GlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    elevated = true,
                    tintColor = VaultIndigo
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Taste Read",
                            style = MaterialTheme.typography.labelSmall,
                            color = VaultIndigoSoft,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = uiState.tasteSummary,
                            style = MaterialTheme.typography.bodyMedium,
                            color = VaultTextPrimary
                        )
                    }
                }
            }

            if (uiState.picks.isEmpty() && !uiState.isLoading && uiState.error == null) {
                GlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    elevated = true
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Ready to curate",
                            style = MaterialTheme.typography.titleSmall,
                            color = VaultTextPrimary
                        )
                        Text(
                            text = "Pick a mood above and tap Curate My Picks. WatchVault sends your top watched titles, star ratings, and genres to Gemini and matches every pick with live TMDB artwork.",
                            style = MaterialTheme.typography.bodySmall,
                            color = VaultTextSecondary
                        )
                    }
                }
            }

            uiState.picks.forEach { pick ->
                val candidate = pick.tmdbCandidate
                val existing = candidate?.let { findExistingItem(it.tmdbId, it.mediaType) }
                val isAdding = candidate != null && uiState.addingTmdbId == candidate.tmdbId

                GlassSurface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_pick_card_${pick.suggestion.title}"),
                    shape = RoundedCornerShape(16.dp),
                    elevated = true
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            PosterThumbnail(
                                posterUrl = candidate?.posterPath?.let { "https://image.tmdb.org/t/p/w185$it" },
                                category = candidate?.suggestedCategory
                                    ?: if (pick.suggestion.mediaType == "tv") MediaCategory.TV_SHOW else MediaCategory.MOVIE,
                                title = candidate?.title ?: pick.suggestion.title,
                                modifier = Modifier
                                    .width(64.dp)
                                    .height(94.dp)
                            )

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = candidate?.title ?: pick.suggestion.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = VaultTextPrimary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    val year = candidate?.releaseYear?.ifBlank { pick.suggestion.releaseYear }
                                        ?: pick.suggestion.releaseYear
                                    val typeLabel = if ((candidate?.mediaType ?: pick.suggestion.mediaType) == "tv") "Series" else "Movie"
                                    PillBadge(
                                        text = if (year.isNotBlank()) "$typeLabel • $year" else typeLabel,
                                        containerColor = VaultSurfaceElevated,
                                        contentColor = VaultTextSecondary
                                    )
                                    PillBadge(
                                        text = pick.suggestion.vibeTag,
                                        containerColor = VaultIndigo.copy(alpha = 0.25f),
                                        contentColor = VaultIndigoSoft
                                    )
                                }
                                Text(
                                    text = pick.suggestion.reason,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = VaultTextPrimary
                                )
                            }
                        }

                        if (candidate != null) {
                            when {
                                existing != null -> {
                                    OutlinedButton(
                                        onClick = { onOpenExistingItem(existing) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("ai_pick_open_existing_${existing.id}"),
                                        shape = RoundedCornerShape(12.dp),
                                        border = glassSpecularBorder(accentGlow = VaultEmerald.copy(alpha = 0.7f))
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Info,
                                            contentDescription = null,
                                            tint = VaultEmerald,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(stringResource(R.string.ai_picks_in_bucket_view, existing.bucketEnum().label), color = VaultEmerald)
                                    }
                                }
                                else -> {
                                    Button(
                                        onClick = { onQuickAddPick(candidate) },
                                        enabled = !isAdding,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("ai_pick_add_${candidate.tmdbId}"),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = VaultIndigo,
                                            contentColor = VaultTextPrimary
                                        )
                                    ) {
                                        Icon(
                                            imageVector = if (isAdding) Icons.Filled.Check else Icons.Filled.Add,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(if (isAdding) "Adding to Up Next…" else "Add to Up Next")
                                    }
                                }
                            }
                        } else {
                            Box(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = "Configure TMDB_API_KEY in Secrets to enable artwork & 1-tap add",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VaultTextMuted
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
