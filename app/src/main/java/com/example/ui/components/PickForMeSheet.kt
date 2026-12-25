package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.MediaCategory
import com.example.model.MediaItem
import com.example.ui.theme.VaultAmber
import com.example.ui.theme.VaultCrimson
import com.example.ui.theme.VaultIndigo
import com.example.ui.theme.VaultIndigoSoft
import com.example.ui.theme.VaultTextMuted
import com.example.ui.theme.VaultTextPrimary
import com.example.ui.theme.VaultTextSecondary
import kotlinx.coroutines.delay

enum class TonightRuntimeFilter(val label: String) {
    ANY("Any"),
    QUICK_EP("Under 45m"),
    UNDER_2H("Under 2h"),
    MOVIE_NIGHT("90m+")
}

/**
 * Pure filter for the "Pick for Me Tonight" roulette.
 * Falls back to category-appropriate runtime estimates when runtimeMinutes is 0.
 */
fun filterTonightCandidates(
    items: List<MediaItem>,
    runtimeFilter: TonightRuntimeFilter,
    categoryFilter: MediaCategory?
): List<MediaItem> {
    return items.filter { item ->
        val matchesCategory = categoryFilter == null || item.category == categoryFilter.value
        if (!matchesCategory) return@filter false

        val effectiveMinutes = when {
            item.runtimeMinutes > 0 -> item.runtimeMinutes
            item.mediaType == "movie" -> 110
            item.categoryEnum() == MediaCategory.ANIMATION -> 24
            else -> 42
        }

        when (runtimeFilter) {
            TonightRuntimeFilter.ANY -> true
            TonightRuntimeFilter.QUICK_EP -> effectiveMinutes <= 45
            TonightRuntimeFilter.UNDER_2H -> effectiveMinutes <= 120
            TonightRuntimeFilter.MOVIE_NIGHT -> effectiveMinutes >= 90
        }
    }
}

private fun formatEffectiveRuntimeLabel(item: MediaItem): String {
    val minutes = when {
        item.runtimeMinutes > 0 -> item.runtimeMinutes
        item.mediaType == "movie" -> 110
        item.categoryEnum() == MediaCategory.ANIMATION -> 24
        else -> 42
    }
    val prefix = if (item.runtimeMinutes > 0) "" else "~"
    return if (item.mediaType == "tv") {
        "${prefix}${minutes}m / ep"
    } else if (minutes >= 60) {
        val h = minutes / 60
        val m = minutes % 60
        if (m == 0) "${prefix}${h}h" else "${prefix}${h}h ${m}m"
    } else {
        "${prefix}${minutes}m"
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PickForMeSheet(
    items: List<MediaItem>,
    initialCategory: MediaCategory? = null,
    onStartWatching: (MediaItem) -> Unit,
    onViewDetails: (MediaItem) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var runtimeFilter by remember { mutableStateOf(TonightRuntimeFilter.ANY) }
    var categoryFilter by remember { mutableStateOf(initialCategory) }
    var spinTrigger by remember { mutableIntStateOf(0) }
    var isSpinning by remember { mutableStateOf(false) }
    var pickedItem by remember { mutableStateOf<MediaItem?>(null) }

    val candidates = remember(items, runtimeFilter, categoryFilter) {
        filterTonightCandidates(items, runtimeFilter, categoryFilter)
    }

    LaunchedEffect(spinTrigger, candidates) {
        if (candidates.isEmpty()) {
            pickedItem = null
            isSpinning = false
            return@LaunchedEffect
        }
        if (candidates.size == 1) {
            pickedItem = candidates.first()
            isSpinning = false
            return@LaunchedEffect
        }

        isSpinning = true
        val previousId = pickedItem?.id
        val totalTicks = 8
        for (i in 0 until totalTicks) {
            val pool = candidates.filter { it.id != pickedItem?.id }.ifEmpty { candidates }
            pickedItem = pool.random()
            delay(55L + (i * 18L))
        }
        val finalPool = candidates.filter { it.id != previousId }.ifEmpty { candidates }
        pickedItem = finalPool.random()
        isSpinning = false
    }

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
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
                .testTag("pick_for_me_sheet"),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Casino,
                    contentDescription = null,
                    tint = VaultAmber,
                    modifier = Modifier.size(26.dp)
                )
                Column {
                    Text(
                        text = stringResource(R.string.roulette_title),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = VaultTextPrimary
                    )
                    Text(
                        text = pluralStringResource(R.plurals.roulette_match_count, candidates.size, candidates.size),
                        style = MaterialTheme.typography.labelSmall,
                        color = VaultTextSecondary
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.roulette_runtime_label),
                    style = MaterialTheme.typography.labelSmall,
                    color = VaultTextMuted,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TonightRuntimeFilter.entries.forEach { filter ->
                        val selected = runtimeFilter == filter
                        FilterChip(
                            selected = selected,
                            onClick = {
                                if (runtimeFilter != filter) {
                                    runtimeFilter = filter
                                    spinTrigger++
                                }
                            },
                            label = { Text(filter.label) },
                            leadingIcon = if (filter != TonightRuntimeFilter.ANY) {
                                {
                                    Icon(
                                        imageVector = Icons.Filled.Schedule,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            } else null,
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = VaultAmber.copy(alpha = 0.22f),
                                selectedLabelColor = VaultAmber,
                                selectedLeadingIconColor = VaultAmber,
                                labelColor = VaultTextSecondary
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("tonight_runtime_filter_${filter.name.lowercase()}")
                        )
                    }
                }

                Text(
                    text = stringResource(R.string.roulette_category_label),
                    style = MaterialTheme.typography.labelSmall,
                    color = VaultTextMuted,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = categoryFilter == null,
                        onClick = {
                            if (categoryFilter != null) {
                                categoryFilter = null
                                spinTrigger++
                            }
                        },
                        label = { Text(stringResource(R.string.common_all)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = VaultIndigo.copy(alpha = 0.28f),
                            selectedLabelColor = VaultIndigoSoft,
                            labelColor = VaultTextSecondary
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("tonight_category_filter_all")
                    )
                    MediaCategory.entries.forEach { cat ->
                        val selected = categoryFilter == cat
                        FilterChip(
                            selected = selected,
                            onClick = {
                                if (categoryFilter != cat) {
                                    categoryFilter = cat
                                    spinTrigger++
                                }
                            },
                            label = { Text(cat.value) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = VaultIndigo.copy(alpha = 0.28f),
                                selectedLabelColor = VaultIndigoSoft,
                                labelColor = VaultTextSecondary
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("tonight_category_filter_${cat.name.lowercase()}")
                        )
                    }
                }
            }

            val current = pickedItem
            if (candidates.isEmpty() || current == null) {
                GlassSurface(
                    modifier = Modifier.fillMaxWidth(),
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
                            imageVector = Icons.Filled.Casino,
                            contentDescription = null,
                            tint = VaultTextMuted,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = stringResource(R.string.roulette_empty_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = VaultTextPrimary
                        )
                        Text(
                            text = stringResource(R.string.roulette_empty_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = VaultTextSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                GlassSurface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pick_for_me_result_card"),
                    shape = RoundedCornerShape(20.dp),
                    elevated = true,
                    tintColor = VaultIndigo,
                    borderOverride = glassSpecularBorder(
                        width = 1.5.dp,
                        accentGlow = if (isSpinning) VaultIndigoSoft else VaultAmber
                    )
                ) {
                    AnimatedContent(
                        targetState = current,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "roulettePick"
                    ) { shown ->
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
                                PillBadge(
                                    text = stringResource(
                                        if (isSpinning) R.string.roulette_shuffling else R.string.roulette_winner
                                    ),
                                    containerColor = if (isSpinning) {
                                        VaultIndigoSoft.copy(alpha = 0.22f)
                                    } else {
                                        VaultAmber.copy(alpha = 0.22f)
                                    },
                                    contentColor = if (isSpinning) VaultIndigoSoft else VaultAmber
                                )
                                PillBadge(
                                    text = formatEffectiveRuntimeLabel(shown),
                                    containerColor = VaultIndigo.copy(alpha = 0.28f),
                                    contentColor = VaultTextPrimary
                                )
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                PosterThumbnail(
                                    posterUrl = shown.posterUrl(),
                                    category = shown.categoryEnum(),
                                    title = shown.title,
                                    modifier = Modifier
                                        .width(72.dp)
                                        .height(106.dp)
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = shown.title,
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = VaultTextPrimary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        if (shown.releaseYear.isNotBlank()) {
                                            PillBadge(
                                                text = shown.releaseYear,
                                                containerColor = VaultTextPrimary.copy(alpha = 0.1f),
                                                contentColor = VaultTextSecondary
                                            )
                                        }
                                        PillBadge(
                                            text = shown.category,
                                            containerColor = VaultIndigo.copy(alpha = 0.24f),
                                            contentColor = VaultIndigoSoft
                                        )
                                        shown.genres.take(2).forEach { genre ->
                                            PillBadge(
                                                text = genre,
                                                containerColor = VaultTextPrimary.copy(alpha = 0.08f),
                                                contentColor = VaultTextSecondary
                                            )
                                        }
                                    }
                                    if (shown.memoryNote.isNotBlank()) {
                                        Text(
                                            text = shown.memoryNote,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = VaultTextMuted,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { spinTrigger++ },
                            enabled = !isSpinning && candidates.size > 1,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("pick_for_me_spin_button"),
                            shape = RoundedCornerShape(12.dp),
                            border = glassSpecularBorder(accentGlow = VaultAmber.copy(alpha = 0.6f))
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = null,
                                tint = VaultTextPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.roulette_spin_again), color = VaultTextPrimary)
                        }

                        Button(
                            onClick = {
                                val target = pickedItem ?: return@Button
                                onDismiss()
                                onStartWatching(target)
                            },
                            enabled = !isSpinning,
                            modifier = Modifier
                                .weight(1.3f)
                                .height(48.dp)
                                .testTag("pick_for_me_start_button"),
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
                            Text(stringResource(R.string.roulette_start_watching))
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            val target = pickedItem ?: return@OutlinedButton
                            onDismiss()
                            onViewDetails(target)
                        },
                        enabled = !isSpinning,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("pick_for_me_detail_button"),
                        shape = RoundedCornerShape(12.dp),
                        border = glassSpecularBorder()
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Info,
                            contentDescription = null,
                            tint = VaultIndigoSoft,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.roulette_view_details), color = VaultTextPrimary)
                    }
                }
            }
        }
    }
}
