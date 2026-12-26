package com.example.ui.components

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MovieFilter
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.backup.TitleCardSharer
import com.example.data.tmdb.TmdbFranchisePart
import com.example.data.tmdb.TmdbSearchCandidate
import com.example.model.MediaItem
import com.example.model.SeasonNote
import com.example.ui.RichDetailUiState
import com.example.ui.theme.VaultAmber
import com.example.ui.theme.VaultBackground
import com.example.ui.theme.VaultCrimson
import com.example.ui.theme.VaultEmerald
import com.example.ui.theme.VaultGlassSpecularStart
import com.example.ui.theme.VaultIndigo
import com.example.ui.theme.VaultIndigoSoft
import com.example.ui.theme.VaultSurfaceElevated
import com.example.ui.theme.VaultTextMuted
import com.example.ui.theme.VaultTextPrimary
import com.example.ui.theme.VaultTextSecondary
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TitleDetailSheet(
    item: MediaItem,
    detailState: RichDetailUiState,
    availablePlaylists: List<String> = emptyList(),
    findExistingItem: (Long, String?) -> MediaItem?,
    onQuickAddSequel: (TmdbFranchisePart) -> Unit,
    onQuickAddSimilar: (TmdbSearchCandidate) -> Unit,
    onOpenExistingItem: (MediaItem) -> Unit,
    onLoadSeasonEpisodes: (Int) -> Unit,
    onJumpToEpisode: (season: Int, episode: Int) -> Unit,
    onToggleEpisodeWatched: (season: Int, episode: Int) -> Unit = { _, _ -> },
    onSetSeasonWatched: (season: Int, episodeCount: Int, markWatched: Boolean) -> Unit = { _, _, _ -> },
    onTogglePlaylist: (String) -> Unit = {},
    onSavePersonalFeedback: (rating: Int, review: String, seasonNotes: List<SeasonNote>) -> Unit,
    onOpenQuickEdit: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = frostedSheetContainerColor(),
        scrimColor = frostedScrimColor(),
        contentColor = VaultTextPrimary,
        dragHandle = { FrostedSheetDragHandle() }
    ) {
        TitleDetailContent(
            item = item,
            detailState = detailState,
            availablePlaylists = availablePlaylists,
            findExistingItem = findExistingItem,
            onQuickAddSequel = onQuickAddSequel,
            onQuickAddSimilar = onQuickAddSimilar,
            onOpenExistingItem = onOpenExistingItem,
            onLoadSeasonEpisodes = onLoadSeasonEpisodes,
            onJumpToEpisode = onJumpToEpisode,
            onToggleEpisodeWatched = onToggleEpisodeWatched,
            onSetSeasonWatched = onSetSeasonWatched,
            onTogglePlaylist = onTogglePlaylist,
            onSavePersonalFeedback = onSavePersonalFeedback,
            onOpenQuickEdit = onOpenQuickEdit,
            showEmbeddedClose = false,
            onClose = onDismiss,
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TitleDetailContent(
    item: MediaItem,
    detailState: RichDetailUiState,
    availablePlaylists: List<String> = emptyList(),
    findExistingItem: (Long, String?) -> MediaItem?,
    onQuickAddSequel: (TmdbFranchisePart) -> Unit,
    onQuickAddSimilar: (TmdbSearchCandidate) -> Unit,
    onOpenExistingItem: (MediaItem) -> Unit,
    onLoadSeasonEpisodes: (Int) -> Unit,
    onJumpToEpisode: (season: Int, episode: Int) -> Unit,
    onToggleEpisodeWatched: (season: Int, episode: Int) -> Unit = { _, _ -> },
    onSetSeasonWatched: (season: Int, episodeCount: Int, markWatched: Boolean) -> Unit = { _, _, _ -> },
    onTogglePlaylist: (String) -> Unit = {},
    onSavePersonalFeedback: (rating: Int, review: String, seasonNotes: List<SeasonNote>) -> Unit,
    onOpenQuickEdit: () -> Unit,
    showEmbeddedClose: Boolean = false,
    tabletopSplitFraction: Float? = null,
    onClose: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    var draftRating by remember(item.id, item.personalRating) { mutableIntStateOf(item.personalRating) }
    var draftReview by remember(item.id, item.personalReview) { mutableStateOf(item.personalReview) }

    val seasonNumbers = remember(item.seasonsMap, item.totalSeasons, item.seasonNotes) {
        if (item.mediaType == "tv") {
            val fromMap = item.seasonsMap.map { it.seasonNumber }
            val fromRange = (1..item.totalSeasons.coerceAtLeast(1)).toList()
            val fromNotes = item.seasonNotes.map { it.seasonNumber }
            (fromMap + fromRange + fromNotes).distinct().sorted()
        } else {
            emptyList()
        }
    }
    var selectedSeason by remember(item.id, seasonNumbers) {
        mutableIntStateOf(
            if (seasonNumbers.contains(item.currentSeason)) item.currentSeason
            else seasonNumbers.firstOrNull() ?: 1
        )
    }
    val draftSeasonNotes = remember(item.id, item.seasonNotes) {
        mutableStateMapOf<Int, String>().apply {
            item.seasonNotes.forEach { put(it.seasonNumber, it.note) }
        }
    }

    val details = detailState.details?.takeIf { detailState.itemId == item.id }
    val trailerKey = details?.trailerYoutubeKey
    var isTrailerPlaying by remember(item.id) { mutableStateOf(false) }
    var trailerError by remember(item.id) { mutableStateOf(false) }
    var showShareDialog by remember(item.id) { mutableStateOf(false) }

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

    val openExternalYouTube = {
        if (!trailerKey.isNullOrBlank()) {
            val ytIntent = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://www.youtube.com/watch?v=$trailerKey")
            )
            try {
                context.startActivity(ytIntent)
            } catch (_: ActivityNotFoundException) {
            }
        }
    }

    val isTabletop = tabletopSplitFraction != null && showEmbeddedClose

    val heroBlock: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (showEmbeddedClose) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${item.bucketEnum().label} • Title Details",
                        style = MaterialTheme.typography.labelLarge,
                        color = VaultIndigoSoft
                    )
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("close_split_detail_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close details pane",
                            tint = VaultTextSecondary
                        )
                    }
                }
            }
            // Backdrop Hero OR Embedded YouTube Trailer Player
            Crossfade(
                targetState = isTrailerPlaying && !trailerKey.isNullOrBlank(),
                label = "hero_trailer_crossfade"
            ) { showPlayer ->
                if (showPlayer && !trailerKey.isNullOrBlank()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 9f)
                                .clip(RoundedCornerShape(16.dp))
                                .background(VaultBackground)
                                .border(glassSpecularBorder(), RoundedCornerShape(16.dp))
                                .testTag("embedded_trailer_container"),
                            contentAlignment = Alignment.Center
                        ) {
                            if (!trailerError) {
                                EmbeddedYouTubeTrailerPlayer(
                                    videoKey = trailerKey,
                                    onPlayerError = { trailerError = true },
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(16.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically)
                                ) {
                                    Text(
                                        text = "Embedded playback unavailable for this trailer",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = VaultTextPrimary
                                    )
                                    Text(
                                        text = "Some official trailers restrict in-app embedding.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = VaultTextSecondary
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Button(
                                            onClick = openExternalYouTube,
                                            modifier = Modifier
                                                .height(48.dp)
                                                .testTag("trailer_error_open_youtube_button"),
                                            shape = RoundedCornerShape(12.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = VaultCrimson,
                                                contentColor = VaultTextPrimary
                                            )
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(stringResource(R.string.detail_open_youtube))
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                isTrailerPlaying = false
                                                trailerError = false
                                            },
                                            modifier = Modifier.height(48.dp),
                                            shape = RoundedCornerShape(12.dp),
                                            border = glassSpecularBorder()
                                        ) {
                                            Text(stringResource(R.string.detail_back_to_cover), color = VaultTextPrimary)
                                        }
                                    }
                                }
                            }
                        }

                        GlassSurface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            elevated = true
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        isTrailerPlaying = false
                                        trailerError = false
                                    },
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("back_to_cover_button"),
                                    shape = RoundedCornerShape(10.dp),
                                    border = glassSpecularBorder(),
                                    contentPadding = PaddingValues(horizontal = 12.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = null,
                                        tint = VaultTextPrimary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(stringResource(R.string.detail_back_to_cover), color = VaultTextPrimary)
                                }

                                OutlinedButton(
                                    onClick = openExternalYouTube,
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("open_youtube_fallback_button"),
                                    shape = RoundedCornerShape(10.dp),
                                    border = glassSpecularBorder(),
                                    contentPadding = PaddingValues(horizontal = 12.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                        contentDescription = null,
                                        tint = VaultIndigoSoft,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(stringResource(R.string.detail_open_youtube), color = VaultTextPrimary)
                                }
                            }
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(176.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(VaultBackground)
                            .border(glassSpecularBorder(), RoundedCornerShape(16.dp))
                    ) {
                        if (details?.backdropUrl != null) {
                            AsyncImage(
                                model = details.backdropUrl,
                                contentDescription = "${item.title} backdrop",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            VaultBackground.copy(alpha = 0.25f),
                                            VaultBackground.copy(alpha = 0.92f)
                                        )
                                    )
                                )
                        )

                        if (!trailerKey.isNullOrBlank()) {
                            GlassSurface(
                                onClick = {
                                    trailerError = false
                                    isTrailerPlaying = true
                                },
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(10.dp)
                                    .height(48.dp)
                                    .testTag("hero_play_trailer_button"),
                                shape = CircleShape,
                                elevated = true,
                                tintColor = VaultCrimson
                            ) {
                                Row(
                                    modifier = Modifier
                                        .height(48.dp)
                                        .padding(horizontal = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.PlayArrow,
                                        contentDescription = "Play trailer in sheet",
                                        tint = VaultTextPrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Trailer",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = VaultTextPrimary
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.Bottom
                        ) {
                            PosterThumbnail(
                                posterUrl = item.posterUrl(),
                                category = item.categoryEnum(),
                                title = item.title,
                                modifier = Modifier
                                    .width(74.dp)
                                    .height(108.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = VaultTextPrimary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                val subtitleParts = buildList {
                                    item.releaseYear.takeIf { it.isNotBlank() }?.let { add(it) }
                                    add(item.category)
                                    details?.runtimeMinutes?.let { mins ->
                                        add(if (item.mediaType == "tv") "${mins}m/ep" else "${mins}m")
                                    }
                                    details?.tmdbScore?.let { score ->
                                        add(String.format(Locale.US, "TMDB %.1f", score))
                                    }
                                }
                                Text(
                                    text = subtitleParts.joinToString(" • "),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = VaultTextSecondary
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    val bodyBlock: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            // Action Buttons Row (Watch Trailer + Quick Edit)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (!trailerKey.isNullOrBlank()) {
                    Button(
                        onClick = {
                            if (isTrailerPlaying) {
                                isTrailerPlaying = false
                                trailerError = false
                            } else {
                                trailerError = false
                                isTrailerPlaying = true
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("watch_trailer_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isTrailerPlaying) VaultSurfaceElevated else VaultCrimson,
                            contentColor = VaultTextPrimary
                        )
                    ) {
                        Icon(
                            imageVector = if (isTrailerPlaying) Icons.Filled.Close else Icons.Filled.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isTrailerPlaying) "Close Trailer" else "Watch Trailer")
                    }
                }

                OutlinedButton(
                    onClick = onOpenQuickEdit,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("detail_edit_button"),
                    shape = RoundedCornerShape(12.dp),
                    border = glassSpecularBorder()
                ) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = null,
                        tint = VaultTextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.detail_progress_tag), color = VaultTextPrimary)
                }

                IconButton(
                    onClick = { showShareDialog = true },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(VaultSurfaceElevated.copy(alpha = 0.65f))
                        .border(glassSpecularBorder(), RoundedCornerShape(12.dp))
                        .testTag("detail_share_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Share,
                        contentDescription = stringResource(R.string.title_share_cd, item.title),
                        tint = VaultIndigoSoft,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            if (showShareDialog) {
                AlertDialog(
                    onDismissRequest = { showShareDialog = false },
                    containerColor = frostedDialogContainerColor(),
                    title = {
                        Text(
                            text = stringResource(R.string.title_share_dialog_title, item.title),
                            color = VaultTextPrimary
                        )
                    },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = stringResource(R.string.title_share_dialog_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = VaultTextSecondary
                            )
                            GlassSurface(
                                onClick = {
                                    showShareDialog = false
                                    TitleCardSharer.shareTitleCardImage(
                                        context = context,
                                        item = item,
                                        tmdbRating = details?.tmdbScore
                                    ).onFailure {
                                        Toast.makeText(
                                            context,
                                            context.getString(R.string.title_share_error),
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("share_title_card_option"),
                                shape = RoundedCornerShape(12.dp),
                                elevated = true,
                                tintColor = VaultCrimson
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Image,
                                        contentDescription = null,
                                        tint = VaultTextPrimary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = stringResource(R.string.title_share_styled_card),
                                            style = MaterialTheme.typography.titleSmall,
                                            color = VaultTextPrimary
                                        )
                                        Text(
                                            text = stringResource(R.string.title_share_styled_card_desc),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = VaultTextSecondary
                                        )
                                    }
                                }
                            }
                            GlassSurface(
                                onClick = {
                                    showShareDialog = false
                                    TitleCardSharer.shareTitleText(
                                        context = context,
                                        item = item,
                                        tmdbRating = details?.tmdbScore
                                    ).onFailure {
                                        Toast.makeText(
                                            context,
                                            context.getString(R.string.title_share_error),
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("share_title_text_option"),
                                shape = RoundedCornerShape(12.dp),
                                elevated = true
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Description,
                                        contentDescription = null,
                                        tint = VaultIndigoSoft,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = stringResource(R.string.title_share_plain_text),
                                            style = MaterialTheme.typography.titleSmall,
                                            color = VaultTextPrimary
                                        )
                                        Text(
                                            text = stringResource(R.string.title_share_plain_text_desc),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = VaultTextSecondary
                                        )
                                    }
                                }
                            }
                        }
                    },
                    confirmButton = {},
                    dismissButton = {
                        TextButton(onClick = { showShareDialog = false }) {
                            Text(stringResource(R.string.common_cancel), color = VaultTextSecondary)
                        }
                    }
                )
            }

            if (allPlaylists.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.PlaylistPlay,
                            contentDescription = null,
                            tint = VaultEmerald,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Custom Playlists",
                            style = MaterialTheme.typography.labelLarge,
                            color = VaultTextSecondary
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        allPlaylists.forEach { playlist ->
                            val isInList = item.playlists.any { it.equals(playlist, ignoreCase = true) }
                            FilterChip(
                                selected = isInList,
                                onClick = { onTogglePlaylist(playlist) },
                                label = { Text(playlist) },
                                leadingIcon = if (isInList) {
                                    {
                                        Icon(
                                            imageVector = Icons.Filled.Check,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                } else null,
                                modifier = Modifier.testTag("detail_playlist_chip_$playlist"),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = VaultEmerald.copy(alpha = 0.85f),
                                    selectedLabelColor = VaultTextPrimary,
                                    selectedLeadingIconColor = VaultTextPrimary,
                                    containerColor = VaultSurfaceElevated.copy(alpha = 0.6f),
                                    labelColor = VaultTextSecondary
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = isInList,
                                    borderColor = VaultGlassSpecularStart.copy(alpha = 0.35f),
                                    selectedBorderColor = VaultEmerald
                                )
                            )
                        }
                    }
                }
            }

            // TMDB Genres + Overview
            val displayGenres = details?.genres?.takeIf { it.isNotEmpty() } ?: item.genres
            if (displayGenres.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    displayGenres.forEach { genre ->
                        PillBadge(
                            text = genre,
                            containerColor = VaultSurfaceElevated,
                            contentColor = VaultTextSecondary
                        )
                    }
                }
            }

            if (detailState.isLoading && detailState.itemId == item.id) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = VaultIndigoSoft
                    )
                    Text(
                        text = "Loading TMDB overview, streaming, cast & trailer…",
                        style = MaterialTheme.typography.bodySmall,
                        color = VaultTextSecondary
                    )
                }
            } else {
                val overviewText = details?.overview?.takeIf { it.isNotBlank() }
                    ?: detailState.error
                if (!overviewText.isNullOrBlank()) {
                    Text(
                        text = overviewText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = VaultTextSecondary
                    )
                }
            }

            // Where to Stream (TMDB Watch Providers)
            val watchInfo = details?.watchProviderInfo
            if (watchInfo != null) {
                FrostedHairlineDivider()
                WatchProvidersSection(info = watchInfo)
            }

            // Top Cast
            if (details != null && details.cast.isNotEmpty()) {
                FrostedHairlineDivider()
                TopCastSection(cast = details.cast)
            }

            // Season Episode Guide (TV / Animation)
            if (item.mediaType == "tv" && seasonNumbers.isNotEmpty()) {
                val guideStateMatches = detailState.itemId == item.id
                val episodesForSeason = if (guideStateMatches) {
                    detailState.seasonEpisodes[selectedSeason].orEmpty()
                } else {
                    emptyList()
                }
                val isLoadingSeason = guideStateMatches && detailState.loadingSeasonNumber == selectedSeason
                val seasonErr = if (guideStateMatches) detailState.seasonError else null

                FrostedHairlineDivider()
                SeasonEpisodeGuideSection(
                    item = item,
                    seasonNumbers = seasonNumbers,
                    selectedSeason = selectedSeason,
                    episodes = episodesForSeason,
                    isLoadingSeason = isLoadingSeason,
                    seasonError = seasonErr,
                    onSelectSeason = { sNum ->
                        selectedSeason = sNum
                        onLoadSeasonEpisodes(sNum)
                    },
                    onJumpToEpisode = onJumpToEpisode,
                    onToggleEpisodeWatched = onToggleEpisodeWatched,
                    onSetSeasonWatched = onSetSeasonWatched
                )
            }

            // Franchise & One-Tap Sequel Add
            if (details != null && details.franchiseParts.isNotEmpty()) {
                FrostedHairlineDivider()
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MovieFilter,
                            contentDescription = null,
                            tint = VaultIndigoSoft,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = details.collectionName ?: "Franchise Timeline",
                            style = MaterialTheme.typography.titleMedium,
                            color = VaultTextPrimary
                        )
                    }

                    val nextSequel = details.nextSequel
                    if (nextSequel != null && findExistingItem(nextSequel.tmdbId, "movie") == null) {
                        val isAddingThis = detailState.isAddingSequelId == nextSequel.tmdbId
                        Button(
                            onClick = { onQuickAddSequel(nextSequel) },
                            enabled = !isAddingThis,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("quick_add_next_sequel_button"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VaultIndigo,
                                contentColor = VaultTextPrimary
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isAddingThis) "Adding…" else "Add Next Sequel: ${nextSequel.title}",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    details.franchiseParts.forEachIndexed { idx, part ->
                        val existingPart = findExistingItem(part.tmdbId, "movie")
                        val isCurrent = part.tmdbId == item.tmdbId
                        val isAdding = detailState.isAddingSequelId == part.tmdbId

                        GlassSurface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            elevated = !isCurrent,
                            tintColor = if (isCurrent) VaultIndigo else null,
                            borderOverride = if (isCurrent) {
                                glassSpecularBorder(width = 1.dp, accentGlow = VaultIndigoSoft.copy(alpha = 0.85f))
                            } else null
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                    Text(
                                        text = "${idx + 1}. ${part.title}",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = VaultTextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = part.releaseDate ?: "Release TBA",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = VaultTextMuted
                                    )
                                }
                                when {
                                    isCurrent -> {
                                        PillBadge(
                                            text = "Viewing",
                                            containerColor = VaultIndigo.copy(alpha = 0.25f),
                                            contentColor = VaultIndigoSoft
                                        )
                                    }
                                    existingPart != null -> {
                                        PillBadge(
                                            text = existingPart.bucketEnum().label,
                                            containerColor = VaultEmerald.copy(alpha = 0.2f),
                                            contentColor = VaultEmerald
                                        )
                                    }
                                    else -> {
                                        OutlinedButton(
                                            onClick = { onQuickAddSequel(part) },
                                            enabled = !isAdding,
                                            modifier = Modifier
                                                .height(48.dp)
                                                .testTag("add_franchise_part_${part.tmdbId}"),
                                            shape = RoundedCornerShape(10.dp),
                                            border = BorderStroke(1.dp, VaultIndigo)
                                        ) {
                                            Icon(
                                                imageVector = if (isAdding) Icons.Filled.Check else Icons.Filled.Add,
                                                contentDescription = "Add ${part.title} to Up Next",
                                                tint = VaultIndigoSoft,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(stringResource(R.string.detail_up_next), color = VaultIndigoSoft)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Similar Titles (TMDB Recommendations)
            if (details != null && details.similarTitles.isNotEmpty()) {
                FrostedHairlineDivider()
                SimilarTitlesSection(
                    similar = details.similarTitles,
                    findExistingItem = findExistingItem,
                    addingTmdbId = detailState.isAddingSequelId,
                    onQuickAdd = onQuickAddSimilar,
                    onOpenExisting = onOpenExistingItem
                )
            }

            // Per-Season Notes (TV / Animation)
            if (seasonNumbers.isNotEmpty()) {
                FrostedHairlineDivider()
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Season Episode Logs",
                        style = MaterialTheme.typography.titleMedium,
                        color = VaultTextPrimary
                    )
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(vertical = 2.dp)
                    ) {
                        items(seasonNumbers) { sNum ->
                            val hasNote = !draftSeasonNotes[sNum].isNullOrBlank()
                            val label = if (sNum == 0) "Specials" else "S${sNum.toString().padStart(2, '0')}"
                            FilterChip(
                                selected = selectedSeason == sNum,
                                onClick = { selectedSeason = sNum },
                                label = {
                                    Text(if (hasNote) "$label •" else label)
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = VaultCrimson,
                                    selectedLabelColor = VaultTextPrimary,
                                    containerColor = VaultSurfaceElevated.copy(alpha = 0.65f),
                                    labelColor = VaultTextSecondary
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = selectedSeason == sNum,
                                    borderColor = VaultGlassSpecularStart.copy(alpha = 0.35f),
                                    selectedBorderColor = VaultCrimson
                                )
                            )
                        }
                    }
                    OutlinedTextField(
                        value = draftSeasonNotes[selectedSeason].orEmpty(),
                        onValueChange = { text ->
                            if (text.length <= 1000) {
                                draftSeasonNotes[selectedSeason] = text
                            }
                        },
                        label = {
                            val sLabel = if (selectedSeason == 0) "Specials" else "Season $selectedSeason"
                            Text(stringResource(R.string.detail_season_log_label, sLabel))
                        },
                        placeholder = { Text(stringResource(R.string.detail_season_log_placeholder)) },
                        minLines = 2,
                        maxLines = 4,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = VaultSurfaceElevated.copy(alpha = 0.55f),
                            unfocusedContainerColor = VaultSurfaceElevated.copy(alpha = 0.38f),
                            focusedBorderColor = VaultCrimson,
                            unfocusedBorderColor = VaultGlassSpecularStart.copy(alpha = 0.35f),
                            focusedTextColor = VaultTextPrimary,
                            unfocusedTextColor = VaultTextPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("season_note_input")
                    )
                }
            }

            // Personal 1-to-5 Star Rating & Review
            FrostedHairlineDivider()
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Personal Rating & Review",
                        style = MaterialTheme.typography.titleMedium,
                        color = VaultTextPrimary
                    )
                    Text(
                        text = if (draftRating > 0) "$draftRating / 5 stars" else "Optional",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (draftRating > 0) VaultAmber else VaultTextMuted
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    for (star in 1..5) {
                        val filled = star <= draftRating
                        IconButton(
                            onClick = {
                                draftRating = if (draftRating == star) 0 else star
                            },
                            modifier = Modifier.testTag("rating_star_$star")
                        ) {
                            Icon(
                                imageVector = if (filled) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                contentDescription = "Rate $star star${if (star == 1) "" else "s"}",
                                tint = if (filled) VaultAmber else VaultTextMuted,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = draftReview,
                    onValueChange = { if (it.length <= 2000) draftReview = it },
                    label = { Text(stringResource(R.string.detail_personal_review_label)) },
                    placeholder = { Text(stringResource(R.string.detail_personal_review_placeholder)) },
                    minLines = 2,
                    maxLines = 4,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = VaultSurfaceElevated.copy(alpha = 0.55f),
                        unfocusedContainerColor = VaultSurfaceElevated.copy(alpha = 0.38f),
                        focusedBorderColor = VaultAmber,
                        unfocusedBorderColor = VaultGlassSpecularStart.copy(alpha = 0.35f),
                        focusedTextColor = VaultTextPrimary,
                        unfocusedTextColor = VaultTextPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("personal_review_input")
                )

                Button(
                    onClick = {
                        val updatedSeasonNotes = draftSeasonNotes.entries
                            .mapNotNull { (s, text) ->
                                val clean = text.trim()
                                if (clean.isEmpty()) null else SeasonNote(s, clean)
                            }
                            .sortedBy { it.seasonNumber }
                        onSavePersonalFeedback(draftRating, draftReview, updatedSeasonNotes)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("save_personal_feedback_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VaultCrimson,
                        contentColor = VaultTextPrimary
                    )
                ) {
                    Icon(
                        imageVector = Icons.Filled.Save,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.detail_save_notes_rating), fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    if (isTabletop && tabletopSplitFraction != null) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .imePadding()
                .testTag("title_detail_sheet_tabletop")
        ) {
            Box(
                modifier = Modifier
                    .weight(tabletopSplitFraction.coerceIn(0.28f, 0.65f))
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                heroBlock()
            }
            HorizontalDivider(
                thickness = 1.dp,
                color = VaultIndigoSoft.copy(alpha = 0.28f)
            )
            Column(
                modifier = Modifier
                    .weight((1f - tabletopSplitFraction).coerceIn(0.35f, 0.72f))
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 14.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = stringResource(R.string.split_tabletop_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = VaultTextMuted
                )
                bodyBlock()
            }
        }
    } else {
        Column(
            modifier = modifier
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = if (showEmbeddedClose) 16.dp else 0.dp)
                .padding(bottom = 28.dp)
                .testTag("title_detail_sheet"),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            heroBlock()
            bodyBlock()
        }
    }
}

