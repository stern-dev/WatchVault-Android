package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.WarningAmber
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.example.R
import com.example.data.tmdb.TmdbBrowseGenre
import com.example.data.tmdb.TmdbBrowseMediaFilter
import com.example.data.tmdb.TmdbDiscoveryCatalog
import com.example.data.tmdb.TmdbResolvedDetails
import com.example.data.tmdb.TmdbSearchCandidate
import com.example.model.MediaBucket
import com.example.model.MediaCategory
import com.example.model.MediaItem
import com.example.ui.SearchUiState
import com.example.ui.theme.VaultAmber
import com.example.ui.theme.VaultCrimson
import com.example.ui.theme.VaultEmerald
import com.example.ui.theme.VaultGlassSpecularStart
import com.example.ui.theme.VaultIndigo
import com.example.ui.theme.VaultIndigoSoft
import com.example.ui.theme.VaultSurface
import com.example.ui.theme.VaultSurfaceElevated
import com.example.ui.theme.VaultTextMuted
import com.example.ui.theme.VaultTextPrimary
import com.example.ui.theme.VaultTextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TmdbSearchOverlay(
    searchState: SearchUiState,
    isTmdbConfigured: Boolean,
    availableSourceTags: List<String>,
    findExistingItem: (tmdbId: Long, mediaType: String) -> MediaItem?,
    onQueryChange: (String) -> Unit,
    onSubmitSearch: () -> Unit,
    onLoadDiscovery: (TmdbBrowseMediaFilter, TmdbBrowseGenre?) -> Unit,
    onSelectCandidate: (TmdbSearchCandidate) -> Unit,
    onDismissCandidate: () -> Unit,
    onSaveConfiguredItem: (
        candidate: TmdbSearchCandidate,
        details: TmdbResolvedDetails?,
        bucket: MediaBucket,
        category: MediaCategory,
        sourceTag: String,
        memoryNote: String,
        initialSeason: Int,
        initialEpisode: Int
    ) -> Unit,
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)

    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        if (isTmdbConfigured && searchState.browseResults.isEmpty() && !searchState.isBrowsing) {
            onLoadDiscovery(searchState.browseFilter, searchState.selectedBrowseGenre)
        }
    }

    AmbientGlassBackdrop {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = Color.Transparent
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("search_close_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Close search",
                        tint = VaultTextPrimary
                    )
                }

                OutlinedTextField(
                    value = searchState.query,
                    onValueChange = onQueryChange,
                    placeholder = {
                        Text(
                            text = "Search TMDB movies, TV, anime…",
                            color = VaultTextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    singleLine = true,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = null,
                            tint = VaultTextSecondary
                        )
                    },
                    trailingIcon = {
                        if (searchState.query.isNotEmpty()) {
                            IconButton(onClick = { onQueryChange("") }) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Clear search",
                                    tint = VaultTextSecondary
                                )
                            }
                        }
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onSubmitSearch() }),
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = VaultSurface.copy(alpha = 0.78f),
                        unfocusedContainerColor = VaultSurface.copy(alpha = 0.62f),
                        focusedBorderColor = VaultCrimson,
                        unfocusedBorderColor = VaultGlassSpecularStart.copy(alpha = 0.35f),
                        focusedTextColor = VaultTextPrimary,
                        unfocusedTextColor = VaultTextPrimary
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(focusRequester)
                        .testTag("tmdb_search_input")
                )
            }

            if (!isTmdbConfigured) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    shape = MaterialTheme.shapes.medium,
                    color = VaultIndigo.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, VaultIndigo.copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Key,
                            contentDescription = null,
                            tint = VaultIndigoSoft
                        )
                        Column {
                            Text(
                                text = "TMDB API Key Required",
                                style = MaterialTheme.typography.titleSmall,
                                color = VaultTextPrimary
                            )
                            Text(
                                text = "Add TMDB_API_KEY in the Secrets panel in AI Studio to enable live movie, TV, and sequel lookups.",
                                style = MaterialTheme.typography.bodySmall,
                                color = VaultTextSecondary
                            )
                        }
                    }
                }
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (searchState.isSearching) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = VaultCrimson)
                }
            } else if (searchState.error != null) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    shape = MaterialTheme.shapes.medium,
                    color = VaultCrimson.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, VaultCrimson.copy(alpha = 0.4f))
                ) {
                    Text(
                        text = searchState.error,
                        style = MaterialTheme.typography.bodyMedium,
                        color = VaultTextPrimary,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            } else if (searchState.query.trim().length < 2) {
                DiscoveryBrowseSection(
                    browseFilter = searchState.browseFilter,
                    selectedGenre = searchState.selectedBrowseGenre,
                    isBrowsing = searchState.isBrowsing,
                    browseResults = searchState.browseResults,
                    browseError = searchState.browseError,
                    isTmdbConfigured = isTmdbConfigured,
                    findExistingItem = findExistingItem,
                    onSelectFilter = { filter ->
                        onLoadDiscovery(filter, searchState.selectedBrowseGenre)
                    },
                    onSelectGenre = { genre ->
                        onLoadDiscovery(searchState.browseFilter, genre)
                    },
                    onSelectCandidate = onSelectCandidate
                )
            } else if (searchState.results.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = null,
                            tint = VaultTextMuted,
                            modifier = Modifier.size(44.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "No matching movies or shows found",
                            style = MaterialTheme.typography.titleMedium,
                            color = VaultTextSecondary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Try a different title or clear search to browse Trending.",
                            style = MaterialTheme.typography.bodySmall,
                            color = VaultTextMuted
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(
                        items = searchState.results,
                        key = { "${it.mediaType}_${it.tmdbId}" }
                    ) { candidate ->
                        val existing = findExistingItem(candidate.tmdbId, candidate.mediaType)
                        SearchCandidateRow(
                            candidate = candidate,
                            existingItem = existing,
                            onClick = { onSelectCandidate(candidate) }
                        )
                    }
                }
            }
            }
            val footerContext = LocalContext.current
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        runCatching {
                            footerContext.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse("https://www.themoviedb.org/"))
                            )
                        }
                    }
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .testTag("search_tmdb_attribution"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_tmdb_badge),
                    contentDescription = stringResource(R.string.tmdb_badge_cd),
                    modifier = Modifier.height(12.dp)
                )
                Text(
                    text = stringResource(R.string.tmdb_attribution_notice),
                    style = MaterialTheme.typography.labelSmall,
                    color = VaultTextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
    }

    val selected = searchState.selectedCandidate
    if (selected != null) {
        val existing = findExistingItem(selected.tmdbId, selected.mediaType)
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = onDismissCandidate,
            sheetState = sheetState,
            containerColor = frostedSheetContainerColor(),
            scrimColor = frostedScrimColor(),
            contentColor = VaultTextPrimary,
            dragHandle = { FrostedSheetDragHandle() }
        ) {
            ConfigureCandidateSheetContent(
                candidate = selected,
                details = searchState.resolvedDetails,
                isLoadingDetails = searchState.isFetchingDetails,
                existingItem = existing,
                availableSourceTags = availableSourceTags,
                onSave = { bucket, category, sourceTag, memoryNote, season, episode ->
                    onSaveConfiguredItem(
                        selected,
                        searchState.resolvedDetails,
                        bucket,
                        category,
                        sourceTag,
                        memoryNote,
                        season,
                        episode
                    )
                },
                onCancel = onDismissCandidate
            )
        }
    }
}

@Composable
private fun SearchCandidateRow(
    candidate: TmdbSearchCandidate,
    existingItem: MediaItem?,
    onClick: () -> Unit
) {
    val posterUrl = candidate.posterPath?.takeIf { it.isNotBlank() }?.let {
        "https://image.tmdb.org/t/p/w342$it"
    }

    GlassSurface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("search_result_${candidate.tmdbId}"),
        shape = MaterialTheme.shapes.medium,
        borderOverride = if (existingItem != null) {
            glassSpecularBorder(width = 1.dp, accentGlow = VaultAmber.copy(alpha = 0.72f))
        } else null
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PosterThumbnail(
                posterUrl = posterUrl,
                category = candidate.suggestedCategory,
                title = candidate.title,
                modifier = Modifier
                    .width(56.dp)
                    .height(82.dp)
            )

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = candidate.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = VaultTextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (candidate.releaseYear.isNotBlank()) {
                        Text(
                            text = candidate.releaseYear,
                            style = MaterialTheme.typography.labelSmall,
                            color = VaultTextMuted
                        )
                    }
                    PillBadge(
                        text = candidate.suggestedCategory.value,
                        containerColor = VaultSurfaceElevated,
                        contentColor = VaultTextSecondary
                    )
                }

                if (existingItem != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    DuplicateWarningBanner(existingItem = existingItem)
                }
            }
        }
    }
}

@Composable
private fun DuplicateWarningBanner(existingItem: MediaItem) {
    val message = when (existingItem.bucketEnum()) {
        MediaBucket.WATCHED -> {
            val orderLabel = existingItem.watchedOrder?.let { " (#$it)" } ?: ""
            "Already Watched$orderLabel"
        }
        MediaBucket.WATCHING -> {
            if (existingItem.mediaType == "tv") {
                val s = existingItem.currentSeason.toString().padStart(2, '0')
                val e = existingItem.currentEpisode.toString().padStart(2, '0')
                "Currently in Watching (S$s E$e)"
            } else {
                "Currently in Watching"
            }
        }
        MediaBucket.WAITING -> "In Waiting for New Release"
        MediaBucket.UP_NEXT -> "Already in Up Next"
    }

    val badgeColor = if (existingItem.bucketEnum() == MediaBucket.WATCHED) VaultEmerald else VaultAmber

    Surface(
        shape = RoundedCornerShape(6.dp),
        color = badgeColor.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.5f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.WarningAmber,
                contentDescription = "Duplicate history warning",
                tint = badgeColor,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = message,
                style = MaterialTheme.typography.labelSmall,
                color = badgeColor
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ConfigureCandidateSheetContent(
    candidate: TmdbSearchCandidate,
    details: TmdbResolvedDetails?,
    isLoadingDetails: Boolean,
    existingItem: MediaItem?,
    availableSourceTags: List<String>,
    onSave: (
        bucket: MediaBucket,
        category: MediaCategory,
        sourceTag: String,
        memoryNote: String,
        season: Int,
        episode: Int
    ) -> Unit,
    onCancel: () -> Unit
) {
    var selectedBucket by remember(candidate.tmdbId) {
        mutableStateOf(existingItem?.bucketEnum() ?: MediaBucket.WATCHING)
    }
    var selectedCategory by remember(candidate.tmdbId) {
        mutableStateOf(existingItem?.categoryEnum() ?: candidate.suggestedCategory)
    }
    var selectedTag by remember(candidate.tmdbId) {
        mutableStateOf(existingItem?.sourceTag ?: availableSourceTags.firstOrNull().orEmpty())
    }
    var memoryNote by remember(candidate.tmdbId) {
        mutableStateOf(existingItem?.memoryNote ?: "")
    }
    var season by remember(candidate.tmdbId) {
        mutableIntStateOf(existingItem?.currentSeason ?: 1)
    }
    var episode by remember(candidate.tmdbId) {
        mutableIntStateOf(existingItem?.currentEpisode ?: 0)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val poster = (details?.posterPath ?: candidate.posterPath)?.let {
                "https://image.tmdb.org/t/p/w342$it"
            }
            PosterThumbnail(
                posterUrl = poster,
                category = selectedCategory,
                title = candidate.title,
                modifier = Modifier
                    .width(64.dp)
                    .height(94.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = details?.title ?: candidate.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = VaultTextPrimary
                )
                val subtitle = buildList {
                    (details?.releaseYear ?: candidate.releaseYear).takeIf { it.isNotBlank() }?.let(::add)
                    if (details != null) {
                        if (details.mediaType == "tv") {
                            add("${details.totalSeasons} season(s)")
                            add(details.seriesStatus)
                        } else {
                            add(details.seriesStatus)
                        }
                    }
                }.joinToString(" • ")
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = VaultTextSecondary
                    )
                }
                if (isLoadingDetails) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 2.dp,
                            color = VaultIndigo
                        )
                        Text(
                            text = "Loading seasons & franchise info…",
                            style = MaterialTheme.typography.bodySmall,
                            color = VaultIndigoSoft
                        )
                    }
                } else if (!details?.sequelInfo.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = details.sequelInfo.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = VaultIndigoSoft
                    )
                }
            }
        }

        if (existingItem != null) {
            DuplicateWarningBanner(existingItem = existingItem)
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(R.string.search_add_to_bucket), style = MaterialTheme.typography.labelLarge, color = VaultTextSecondary)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(MediaBucket.WATCHING, MediaBucket.UP_NEXT, MediaBucket.WATCHED, MediaBucket.WAITING).forEach { bucket ->
                    FilterChip(
                        selected = selectedBucket == bucket,
                        onClick = { selectedBucket = bucket },
                        label = { Text(bucket.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = VaultCrimson,
                            selectedLabelColor = VaultTextPrimary
                        )
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(R.string.search_category), style = MaterialTheme.typography.labelLarge, color = VaultTextSecondary)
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

        if (candidate.mediaType == "tv" && selectedBucket == MediaBucket.WATCHING) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StepperField(
                    label = "Start Season",
                    value = season,
                    onDecrement = { if (season > 1) season-- },
                    onIncrement = { season++ },
                    modifier = Modifier.weight(1f)
                )
                StepperField(
                    label = "Start Episode",
                    value = episode,
                    onDecrement = { if (episode > 0) episode-- },
                    onIncrement = { episode++ },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(R.string.search_source_tag), style = MaterialTheme.typography.labelLarge, color = VaultTextSecondary)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = selectedTag.isBlank(),
                    onClick = { selectedTag = "" },
                    label = { Text(stringResource(R.string.common_none)) }
                )
                availableSourceTags.forEach { tag ->
                    FilterChip(
                        selected = selectedTag == tag,
                        onClick = { selectedTag = tag },
                        label = { Text(tag) }
                    )
                }
            }
        }

        OutlinedTextField(
            value = memoryNote,
            onValueChange = { if (it.length <= 2000) memoryNote = it },
            label = { Text(stringResource(R.string.search_memory_note_label)) },
            placeholder = { Text(stringResource(R.string.search_memory_note_placeholder)) },
            minLines = 2,
            maxLines = 3,
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = onCancel,
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = VaultSurfaceElevated,
                    contentColor = VaultTextSecondary
                )
            ) {
                Text(stringResource(R.string.common_cancel))
            }
            Button(
                onClick = {
                    onSave(
                        selectedBucket,
                        selectedCategory,
                        selectedTag,
                        memoryNote,
                        season,
                        episode
                    )
                },
                enabled = !isLoadingDetails,
                modifier = Modifier
                    .weight(2f)
                    .height(50.dp)
                    .testTag("save_to_vault_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = VaultCrimson,
                    contentColor = VaultTextPrimary
                )
            ) {
                Text(
                    text = if (existingItem != null) "Update in Vault" else "Save to Vault",
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun DiscoveryBrowseSection(
    browseFilter: TmdbBrowseMediaFilter,
    selectedGenre: TmdbBrowseGenre?,
    isBrowsing: Boolean,
    browseResults: List<TmdbSearchCandidate>,
    browseError: String?,
    isTmdbConfigured: Boolean,
    findExistingItem: (tmdbId: Long, mediaType: String) -> MediaItem?,
    onSelectFilter: (TmdbBrowseMediaFilter) -> Unit,
    onSelectGenre: (TmdbBrowseGenre?) -> Unit,
    onSelectCandidate: (TmdbSearchCandidate) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("discovery_browse_section")
    ) {
        // Media Type Filter Row (All / Movies / TV & Anime)
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(TmdbBrowseMediaFilter.entries) { filter ->
                val isSelected = browseFilter == filter
                FilterChip(
                    selected = isSelected,
                    onClick = { onSelectFilter(filter) },
                    label = {
                        Text(
                            text = filter.label,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                        )
                    },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("browse_filter_${filter.name}"),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = VaultCrimson,
                        selectedLabelColor = VaultTextPrimary,
                        containerColor = VaultSurfaceElevated.copy(alpha = 0.6f),
                        labelColor = VaultTextSecondary
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = isSelected,
                        borderColor = VaultGlassSpecularStart.copy(alpha = 0.3f),
                        selectedBorderColor = VaultCrimson
                    )
                )
            }
        }

        // Trending Today + Genre Browse Chips
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item(key = "trending_chip") {
                val isSelected = selectedGenre == null
                FilterChip(
                    selected = isSelected,
                    onClick = { onSelectGenre(null) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.LocalFireDepartment,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = { Text(stringResource(R.string.search_trending_today)) },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("browse_genre_trending"),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = VaultIndigo,
                        selectedLabelColor = VaultTextPrimary,
                        selectedLeadingIconColor = VaultTextPrimary,
                        containerColor = VaultSurfaceElevated.copy(alpha = 0.6f),
                        labelColor = VaultTextSecondary,
                        iconColor = VaultAmber
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = isSelected,
                        borderColor = VaultGlassSpecularStart.copy(alpha = 0.3f),
                        selectedBorderColor = VaultIndigoSoft
                    )
                )
            }

            items(TmdbDiscoveryCatalog.genres, key = { it.name }) { genre ->
                val isSelected = selectedGenre == genre
                FilterChip(
                    selected = isSelected,
                    onClick = { onSelectGenre(genre) },
                    label = { Text(genre.name) },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("browse_genre_${genre.name}"),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = VaultIndigo,
                        selectedLabelColor = VaultTextPrimary,
                        containerColor = VaultSurfaceElevated.copy(alpha = 0.6f),
                        labelColor = VaultTextSecondary
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = isSelected,
                        borderColor = VaultGlassSpecularStart.copy(alpha = 0.3f),
                        selectedBorderColor = VaultIndigoSoft
                    )
                )
            }
        }

        // Section heading
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = if (selectedGenre == null) Icons.Filled.LocalFireDepartment else Icons.Filled.Explore,
                contentDescription = null,
                tint = if (selectedGenre == null) VaultCrimson else VaultIndigoSoft,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = if (selectedGenre == null) {
                    "Trending Today • ${browseFilter.label}"
                } else {
                    "${selectedGenre.name} • ${browseFilter.label}"
                },
                style = MaterialTheme.typography.titleSmall,
                color = VaultTextPrimary
            )
        }

        when {
            !isTmdbConfigured -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Filled.Explore,
                            contentDescription = null,
                            tint = VaultTextMuted,
                            modifier = Modifier.size(44.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Trending & Genre Browse needs TMDB",
                            style = MaterialTheme.typography.titleMedium,
                            color = VaultTextSecondary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Type at least 2 characters once TMDB_API_KEY is configured.",
                            style = MaterialTheme.typography.bodySmall,
                            color = VaultTextMuted
                        )
                    }
                }
            }
            isBrowsing -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = VaultIndigoSoft)
                }
            }
            browseError != null -> {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    shape = MaterialTheme.shapes.medium,
                    color = VaultCrimson.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, VaultCrimson.copy(alpha = 0.4f))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = browseError,
                            style = MaterialTheme.typography.bodyMedium,
                            color = VaultTextPrimary
                        )
                        Button(
                            onClick = { onSelectFilter(browseFilter) },
                            modifier = Modifier.height(48.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VaultCrimson,
                                contentColor = VaultTextPrimary
                            )
                        ) {
                            Text(stringResource(R.string.common_retry))
                        }
                    }
                }
            }
            browseResults.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No titles found for this filter.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = VaultTextSecondary
                    )
                }
            }
            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(
                        items = browseResults,
                        key = { "browse_${it.mediaType}_${it.tmdbId}" }
                    ) { candidate ->
                        val existing = findExistingItem(candidate.tmdbId, candidate.mediaType)
                        SearchCandidateRow(
                            candidate = candidate,
                            existingItem = existing,
                            onClick = { onSelectCandidate(candidate) }
                        )
                    }
                }
            }
        }
    }
}

