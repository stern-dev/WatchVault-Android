package com.example.ui.components

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.core.net.toUri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Recommend
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.tmdb.TmdbCastMember
import com.example.data.tmdb.TmdbSearchCandidate
import com.example.data.tmdb.TmdbSeasonEpisode
import com.example.data.tmdb.TmdbWatchProviderBadge
import com.example.data.tmdb.TmdbWatchProviderInfo
import com.example.model.MediaBucket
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WatchProvidersSection(
    info: TmdbWatchProviderInfo
) {
    val context = LocalContext.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("watch_providers_section"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.LiveTv,
                    contentDescription = null,
                    tint = VaultIndigoSoft,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Where to Stream",
                    style = MaterialTheme.typography.titleMedium,
                    color = VaultTextPrimary
                )
            }
            PillBadge(
                text = info.regionCode,
                containerColor = VaultIndigo.copy(alpha = 0.24f),
                contentColor = VaultIndigoSoft
            )
        }

        if (info.streamProviders.isEmpty() && info.rentOrBuyProviders.isEmpty()) {
            GlassSurface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                elevated = true
            ) {
                Text(
                    text = "No streaming, rent, or buy providers listed on TMDB for ${info.regionCode}.",
                    style = MaterialTheme.typography.bodySmall,
                    color = VaultTextSecondary,
                    modifier = Modifier.padding(12.dp)
                )
            }
        } else {
            if (info.streamProviders.isNotEmpty()) {
                Text(
                    text = "Included / Free / Ads",
                    style = MaterialTheme.typography.labelMedium,
                    color = VaultTextSecondary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    info.streamProviders.forEach { provider ->
                        ProviderBadgeChip(provider = provider)
                    }
                }
            }

            if (info.rentOrBuyProviders.isNotEmpty()) {
                Text(
                    text = "Rent or Buy",
                    style = MaterialTheme.typography.labelMedium,
                    color = VaultTextSecondary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    info.rentOrBuyProviders.forEach { provider ->
                        ProviderBadgeChip(provider = provider)
                    }
                }
            }

            val link = info.justWatchLink
            if (!link.isNullOrBlank()) {
                OutlinedButton(
                    onClick = {
                        try {
                            context.startActivity(Intent(Intent.ACTION_VIEW, link.toUri()))
                        } catch (_: ActivityNotFoundException) {
                        }
                    },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("justwatch_link_button"),
                    shape = RoundedCornerShape(10.dp),
                    border = glassSpecularBorder()
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = null,
                        tint = VaultIndigoSoft,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.detail_view_tmdb_listings), color = VaultTextPrimary)
                }
            }
        }
    }
}

@Composable
private fun ProviderBadgeChip(provider: TmdbWatchProviderBadge) {
    GlassSurface(
        shape = RoundedCornerShape(10.dp),
        elevated = true
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (!provider.logoUrl.isNullOrBlank()) {
                AsyncImage(
                    model = provider.logoUrl,
                    contentDescription = "${provider.name} logo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(22.dp)
                        .clip(RoundedCornerShape(6.dp))
                )
            }
            Column {
                Text(
                    text = provider.name,
                    style = MaterialTheme.typography.labelMedium,
                    color = VaultTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (provider.tier != "Stream" && provider.tier != "Rent/Buy") {
                    Text(
                        text = provider.tier,
                        style = MaterialTheme.typography.labelSmall,
                        color = VaultIndigoSoft
                    )
                }
            }
        }
    }
}

@Composable
fun TopCastSection(cast: List<TmdbCastMember>) {
    if (cast.isEmpty()) return
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("top_cast_section"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.People,
                contentDescription = null,
                tint = VaultIndigoSoft,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = "Top Cast",
                style = MaterialTheme.typography.titleMedium,
                color = VaultTextPrimary
            )
        }

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(vertical = 2.dp)
        ) {
            items(cast, key = { it.id }) { member ->
                GlassSurface(
                    modifier = Modifier.width(114.dp),
                    shape = RoundedCornerShape(14.dp),
                    elevated = true
                ) {
                    Column(
                        modifier = Modifier.padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(112.dp),
                            shape = RoundedCornerShape(10.dp),
                            color = VaultSurfaceElevated
                        ) {
                            if (!member.profileUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = member.profileUrl,
                                    contentDescription = member.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Person,
                                        contentDescription = member.name,
                                        tint = VaultTextMuted,
                                        modifier = Modifier.size(32.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = member.name,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = VaultTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (member.character.isNotBlank()) {
                            Text(
                                text = member.character,
                                style = MaterialTheme.typography.labelSmall,
                                color = VaultTextSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SeasonEpisodeGuideSection(
    item: MediaItem,
    seasonNumbers: List<Int>,
    selectedSeason: Int,
    episodes: List<TmdbSeasonEpisode>,
    isLoadingSeason: Boolean,
    seasonError: String?,
    onSelectSeason: (Int) -> Unit,
    onJumpToEpisode: (season: Int, episode: Int) -> Unit,
    onToggleEpisodeWatched: (season: Int, episode: Int) -> Unit = { _, _ -> },
    onSetSeasonWatched: (season: Int, episodeCount: Int, markWatched: Boolean) -> Unit = { _, _, _ -> }
) {
    if (seasonNumbers.isEmpty()) return
    var showAllEpisodes by remember(item.id, selectedSeason) { mutableStateOf(false) }

    val seasonWatchedCount = remember(item, selectedSeason, episodes) {
        episodes.count { ep -> item.isEpisodeWatched(ep.seasonNumber, ep.episodeNumber) }
    }
    val allInSeasonWatched = episodes.isNotEmpty() && seasonWatchedCount == episodes.size

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("season_episode_guide_section"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.PlaylistPlay,
                    contentDescription = null,
                    tint = VaultCrimson,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "Season Episode Guide",
                    style = MaterialTheme.typography.titleMedium,
                    color = VaultTextPrimary
                )
            }
            if (episodes.isNotEmpty()) {
                PillBadge(
                    text = "$seasonWatchedCount/${episodes.size} watched",
                    containerColor = if (allInSeasonWatched) {
                        VaultEmerald.copy(alpha = 0.2f)
                    } else {
                        VaultSurfaceElevated
                    },
                    contentColor = if (allInSeasonWatched) VaultEmerald else VaultTextSecondary
                )
            }
        }

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 2.dp)
        ) {
            items(seasonNumbers) { sNum ->
                val isSelected = selectedSeason == sNum
                val label = if (sNum == 0) "Specials" else "S${sNum.toString().padStart(2, '0')}"
                FilterChip(
                    selected = isSelected,
                    onClick = { onSelectSeason(sNum) },
                    label = { Text(label) },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("episode_guide_season_$sNum"),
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

        if (episodes.isNotEmpty() && selectedSeason > 0 && item.bucketEnum() != MediaBucket.WATCHED) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                OutlinedButton(
                    onClick = {
                        onSetSeasonWatched(selectedSeason, episodes.size, !allInSeasonWatched)
                    },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("toggle_season_watched_button_$selectedSeason"),
                    shape = RoundedCornerShape(10.dp),
                    border = glassSpecularBorder(
                        accentGlow = if (allInSeasonWatched) VaultCrimson else VaultEmerald
                    )
                ) {
                    Icon(
                        imageVector = Icons.Filled.DoneAll,
                        contentDescription = null,
                        tint = if (allInSeasonWatched) VaultCrimson else VaultEmerald,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (allInSeasonWatched) {
                            "Clear Season $selectedSeason"
                        } else {
                            "Mark Season $selectedSeason Watched"
                        },
                        color = VaultTextPrimary
                    )
                }
            }
        }

        when {
            isLoadingSeason -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = VaultIndigoSoft
                    )
                    Text(
                        text = "Loading Season $selectedSeason episodes…",
                        style = MaterialTheme.typography.bodySmall,
                        color = VaultTextSecondary
                    )
                }
            }
            seasonError != null -> {
                GlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    tintColor = VaultCrimson
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = seasonError,
                            style = MaterialTheme.typography.bodySmall,
                            color = VaultTextPrimary,
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        )
                        OutlinedButton(
                            onClick = { onSelectSeason(selectedSeason) },
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text(stringResource(R.string.common_retry), color = VaultTextPrimary)
                        }
                    }
                }
            }
            episodes.isEmpty() -> {
                Text(
                    text = "Episode guide details unavailable for this season.",
                    style = MaterialTheme.typography.bodySmall,
                    color = VaultTextMuted
                )
            }
            else -> {
                val visibleEpisodes = if (showAllEpisodes || episodes.size <= 10) {
                    episodes
                } else {
                    episodes.take(10)
                }
                visibleEpisodes.forEach { ep ->
                    EpisodeGuideRow(
                        item = item,
                        episode = ep,
                        onToggleWatched = {
                            onToggleEpisodeWatched(ep.seasonNumber, ep.episodeNumber)
                        },
                        onJumpHere = { onJumpToEpisode(ep.seasonNumber, ep.episodeNumber) }
                    )
                }
                if (episodes.size > 10 && !showAllEpisodes) {
                    OutlinedButton(
                        onClick = { showAllEpisodes = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("show_all_episodes_button"),
                        shape = RoundedCornerShape(12.dp),
                        border = glassSpecularBorder()
                    ) {
                        Text(stringResource(R.string.detail_show_all_episodes, episodes.size), color = VaultTextPrimary)
                    }
                }
            }
        }
    }
}

@Composable
private fun EpisodeGuideRow(
    item: MediaItem,
    episode: TmdbSeasonEpisode,
    onToggleWatched: () -> Unit,
    onJumpHere: () -> Unit
) {
    var expanded by remember(episode.id) { mutableStateOf(false) }
    val bucket = item.bucketEnum()
    val isWatched = item.isEpisodeWatched(episode.seasonNumber, episode.episodeNumber)
    val isCurrent = bucket == MediaBucket.WATCHING &&
        episode.seasonNumber == item.currentSeason &&
        episode.episodeNumber == item.currentEpisode

    GlassSurface(
        onClick = { expanded = !expanded },
        modifier = Modifier
            .fillMaxWidth()
            .testTag("episode_row_${episode.seasonNumber}_${episode.episodeNumber}"),
        shape = RoundedCornerShape(12.dp),
        elevated = isCurrent || isWatched,
        tintColor = when {
            isCurrent -> VaultCrimson
            isWatched -> VaultEmerald
            else -> null
        },
        borderOverride = when {
            isCurrent -> glassSpecularBorder(width = 1.5.dp, accentGlow = VaultCrimson)
            isWatched -> glassSpecularBorder(width = 1.dp, accentGlow = VaultEmerald.copy(alpha = 0.55f))
            else -> null
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = isWatched,
                    onCheckedChange = { onToggleWatched() },
                    enabled = bucket != MediaBucket.WATCHED,
                    colors = CheckboxDefaults.colors(
                        checkedColor = VaultEmerald,
                        uncheckedColor = VaultTextMuted,
                        checkmarkColor = VaultTextPrimary,
                        disabledCheckedColor = VaultEmerald.copy(alpha = 0.7f)
                    ),
                    modifier = Modifier.testTag(
                        "episode_checkbox_${episode.seasonNumber}_${episode.episodeNumber}"
                    )
                )

                if (!episode.stillUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = episode.stillUrl,
                        contentDescription = "${episode.title} preview",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .width(76.dp)
                            .height(46.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(VaultSurfaceElevated)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    val sStr = episode.seasonNumber.toString().padStart(2, '0')
                    val eStr = episode.episodeNumber.toString().padStart(2, '0')
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "S$sStr E$eStr",
                            style = MaterialTheme.typography.labelMedium,
                            color = when {
                                isCurrent -> VaultAmber
                                isWatched -> VaultEmerald
                                else -> VaultIndigoSoft
                            },
                            fontWeight = FontWeight.Bold
                        )
                        if (isWatched) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = "Watched",
                                tint = VaultEmerald,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                    Text(
                        text = episode.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = VaultTextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    val meta = listOfNotNull(
                        episode.airDate?.takeIf { it.isNotBlank() },
                        episode.runtimeMinutes?.let { "${it}m" }
                    ).joinToString(" • ")
                    if (meta.isNotBlank()) {
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.labelSmall,
                            color = VaultTextMuted
                        )
                    }
                }

                TextButton(
                    onClick = onJumpHere,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("jump_episode_${episode.seasonNumber}_${episode.episodeNumber}")
                ) {
                    Text(
                        text = if (isCurrent) "Current" else "Jump",
                        color = if (isCurrent) VaultAmber else VaultCrimson,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (episode.overview.isNotBlank()) {
                Text(
                    text = episode.overview,
                    style = MaterialTheme.typography.bodySmall,
                    color = VaultTextSecondary,
                    maxLines = if (expanded) 12 else 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 6.dp)
                )
            }
        }
    }
}

@Composable
fun SimilarTitlesSection(
    similar: List<TmdbSearchCandidate>,
    findExistingItem: (Long, String?) -> MediaItem?,
    addingTmdbId: Long?,
    onQuickAdd: (TmdbSearchCandidate) -> Unit,
    onOpenExisting: (MediaItem) -> Unit
) {
    if (similar.isEmpty()) return
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("similar_titles_section"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Recommend,
                contentDescription = null,
                tint = VaultIndigoSoft,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = "Similar Titles",
                style = MaterialTheme.typography.titleMedium,
                color = VaultTextPrimary
            )
        }

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(vertical = 2.dp)
        ) {
            items(similar, key = { "${it.mediaType}_${it.tmdbId}" }) { candidate ->
                val existing = findExistingItem(candidate.tmdbId, candidate.mediaType)
                val isAdding = addingTmdbId == candidate.tmdbId

                GlassSurface(
                    modifier = Modifier.width(150.dp),
                    shape = RoundedCornerShape(14.dp),
                    elevated = true
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PosterThumbnail(
                            posterUrl = candidate.posterPath?.takeIf { it.isNotBlank() }?.let {
                                "https://image.tmdb.org/t/p/w342$it"
                            },
                            category = candidate.suggestedCategory,
                            title = candidate.title,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(168.dp)
                        )
                        Text(
                            text = candidate.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = VaultTextPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        val meta = listOfNotNull(
                            candidate.releaseYear.takeIf { it.isNotBlank() },
                            candidate.suggestedCategory.value
                        ).joinToString(" • ")
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.labelSmall,
                            color = VaultTextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        if (existing != null) {
                            OutlinedButton(
                                onClick = { onOpenExisting(existing) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("similar_open_${existing.id}"),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, VaultEmerald.copy(alpha = 0.7f)),
                                contentPadding = PaddingValues(horizontal = 8.dp)
                            ) {
                                Text(
                                    text = existing.bucketEnum().label,
                                    color = VaultEmerald,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        } else {
                            Button(
                                onClick = { onQuickAdd(candidate) },
                                enabled = !isAdding,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("similar_add_${candidate.tmdbId}"),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = VaultIndigo,
                                    contentColor = VaultTextPrimary
                                ),
                                contentPadding = PaddingValues(horizontal = 8.dp)
                            ) {
                                Icon(
                                    imageVector = if (isAdding) Icons.Filled.Check else Icons.Filled.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (isAdding) "Adding…" else "Up Next",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
