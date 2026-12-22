package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.DonutLarge
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.backup.WrappedAnalytics
import com.example.data.backup.WrappedCardSharer
import com.example.data.backup.WrappedCardTheme
import com.example.data.backup.WrappedSummaryData
import com.example.model.MediaBucket
import com.example.model.MediaCategory
import com.example.model.MediaItem
import com.example.ui.theme.VaultAmber
import com.example.ui.theme.VaultBackground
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
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.roundToInt

private enum class StatsScope(val label: String) {
    WATCHED("Watched"),
    ALL_VAULT("All Vault")
}

private data class GenreStat(
    val genre: String,
    val movieCount: Int,
    val tvCount: Int,
    val totalCount: Int,
    val color: Color
)

private data class VaultSummaryStats(
    val total: Int,
    val watchedMovies: Int,
    val watchedSeries: Int,
    val episodesLogged: Int,
    val totalRewatches: Int,
    val totalWatchMinutes: Int,
    val ratedCount: Int,
    val averageRating: Double?,
    val categoryCounts: Map<MediaCategory, Int>,
    val bucketCounts: Map<MediaBucket, Int>,
    val topSources: List<Map.Entry<String, Int>>,
    val titlesWithGenres: Int,
    val donutSlices: List<GenreStat>,
    val comparisonBars: List<GenreStat>
)

private val GenreChartPalette = listOf(
    Color(0xFFE50914), // Crimson
    Color(0xFF6366F1), // Indigo
    Color(0xFF10B981), // Emerald
    Color(0xFFF59E0B), // Amber
    Color(0xFF06B6D4), // Cyan
    Color(0xFFA855F7), // Violet
    Color(0xFFF43F5E)  // Rose ("Other" or 7th)
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun VaultStatsSheet(
    items: List<MediaItem>,
    selectedWrappedTheme: WrappedCardTheme = WrappedCardTheme.MIDNIGHT_CINEMA,
    onSelectWrappedTheme: (WrappedCardTheme) -> Unit = {},
    onPlayWrappedStory: ((Int) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedScope by remember { mutableStateOf(StatsScope.WATCHED) }
    var selectedGenre by remember(selectedScope) { mutableStateOf<String?>(null) }

    val availableYears = remember(items) { WrappedCardSharer.availableYears(items) }
    var selectedRecapYear by remember(availableYears) {
        mutableIntStateOf(availableYears.firstOrNull() ?: 2026)
    }
    var showWrappedPreview by remember { mutableStateOf(false) }

    val wrappedReport = remember(items, selectedRecapYear) {
        WrappedAnalytics.buildRichReportForYear(items, selectedRecapYear)
    }
    val wrappedSummary = wrappedReport.summary

    val watchedCount = remember(items) {
        items.count { it.bucket == MediaBucket.WATCHED.value }
    }
    val scopedItems = remember(items, selectedScope) {
        when (selectedScope) {
            StatsScope.WATCHED -> items.filter { it.bucket == MediaBucket.WATCHED.value }
            StatsScope.ALL_VAULT -> items
        }
    }
    val viewingHabits = remember(items, scopedItems) {
        computeViewingHabits(allItems = items, scopedItems = scopedItems)
    }

    val stats = remember(items, scopedItems) {
        val total = scopedItems.size
        val watchedMovies = scopedItems.count {
            it.mediaType == "movie" && (selectedScope == StatsScope.WATCHED || it.bucket == MediaBucket.WATCHED.value)
        }
        val watchedSeries = scopedItems.count {
            it.mediaType == "tv" && (selectedScope == StatsScope.WATCHED || it.bucket == MediaBucket.WATCHED.value)
        }
        val episodesLogged = scopedItems.sumOf { item ->
            if (item.mediaType == "tv") {
                val base = item.watchedEpisodesCount()
                val totalShowEps = item.totalEpisodesCount()
                base + (item.rewatchCount * totalShowEps)
            } else {
                0
            }
        }
        val totalRewatches = scopedItems.sumOf { it.rewatchCount }
        val totalWatchMinutes = scopedItems.sumOf { it.estimatedWatchMinutes(includeRewatches = true) }
        val ratedItems = scopedItems.filter { it.personalRating > 0 }
        val avgRating = if (ratedItems.isNotEmpty()) {
            ratedItems.sumOf { it.personalRating }.toDouble() / ratedItems.size
        } else null

        val categoryCounts = MediaCategory.entries.associateWith { cat ->
            scopedItems.count { it.categoryEnum() == cat }
        }
        val bucketCounts = MediaBucket.entries.associateWith { bucket ->
            items.count { it.bucketEnum() == bucket }
        }
        val topSources = scopedItems
            .mapNotNull { it.sourceTag.trim().takeIf { tag -> tag.isNotEmpty() } }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .take(6)

        // Genre aggregation (Movies vs TV & Animation series)
        val movieByGenre = mutableMapOf<String, Int>()
        val tvByGenre = mutableMapOf<String, Int>()
        var titlesWithGenres = 0

        scopedItems.forEach { item ->
            val cleanGenres = item.genres
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
            if (cleanGenres.isNotEmpty()) {
                titlesWithGenres++
                cleanGenres.forEach { genre ->
                    if (item.mediaType == "movie") {
                        movieByGenre[genre] = (movieByGenre[genre] ?: 0) + 1
                    } else {
                        tvByGenre[genre] = (tvByGenre[genre] ?: 0) + 1
                    }
                }
            }
        }

        val allGenreNames = (movieByGenre.keys + tvByGenre.keys).distinct()
        val sortedGenres = allGenreNames
            .map { genre ->
                val m = movieByGenre[genre] ?: 0
                val t = tvByGenre[genre] ?: 0
                GenreStat(
                    genre = genre,
                    movieCount = m,
                    tvCount = t,
                    totalCount = m + t,
                    color = GenreChartPalette[0]
                )
            }
            .sortedWith(compareByDescending<GenreStat> { it.totalCount }.thenBy { it.genre })

        val donutSlices = if (sortedGenres.size <= 6) {
            sortedGenres.mapIndexed { idx, stat ->
                stat.copy(color = GenreChartPalette[idx % GenreChartPalette.size])
            }
        } else {
            val topSix = sortedGenres.take(6).mapIndexed { idx, stat ->
                stat.copy(color = GenreChartPalette[idx % GenreChartPalette.size])
            }
            val remainder = sortedGenres.drop(6)
            val otherMovies = remainder.sumOf { it.movieCount }
            val otherTv = remainder.sumOf { it.tvCount }
            topSix + GenreStat(
                genre = "Other",
                movieCount = otherMovies,
                tvCount = otherTv,
                totalCount = otherMovies + otherTv,
                color = GenreChartPalette[6]
            )
        }

        val comparisonBars = sortedGenres.take(8).mapIndexed { idx, stat ->
            stat.copy(color = GenreChartPalette[idx % GenreChartPalette.size])
        }

        VaultSummaryStats(
            total = total,
            watchedMovies = watchedMovies,
            watchedSeries = watchedSeries,
            episodesLogged = episodesLogged,
            totalRewatches = totalRewatches,
            totalWatchMinutes = totalWatchMinutes,
            ratedCount = ratedItems.size,
            averageRating = avgRating,
            categoryCounts = categoryCounts,
            bucketCounts = bucketCounts,
            topSources = topSources,
            titlesWithGenres = titlesWithGenres,
            donutSlices = donutSlices,
            comparisonBars = comparisonBars
        )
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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
                .testTag("vault_stats_sheet"),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.BarChart,
                    contentDescription = null,
                    tint = VaultIndigoSoft,
                    modifier = Modifier.size(24.dp)
                )
                Column {
                    Text(
                        text = "Watch Statistics",
                        style = MaterialTheme.typography.headlineSmall,
                        color = VaultTextPrimary
                    )
                    Text(
                        text = if (selectedScope == StatsScope.WATCHED) {
                            "Genre insights & milestones for completed titles"
                        } else {
                            "Summary across your entire synced vault"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = VaultTextSecondary
                    )
                }
            }

            // Scope Filter Chips (Watched vs All Vault)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatsScope.entries.forEach { scope ->
                    val selected = selectedScope == scope
                    val countLabel = if (scope == StatsScope.WATCHED) watchedCount else items.size
                    FilterChip(
                        selected = selected,
                        onClick = { selectedScope = scope },
                        label = {
                            Text(
                                text = "${scope.label} ($countLabel)",
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                            )
                        },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag(if (scope == StatsScope.WATCHED) "stats_scope_watched" else "stats_scope_all"),
                        shape = RoundedCornerShape(12.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = VaultCrimson,
                            selectedLabelColor = VaultTextPrimary,
                            containerColor = VaultSurfaceElevated.copy(alpha = 0.65f),
                            labelColor = VaultTextSecondary
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = VaultGlassSpecularStart.copy(alpha = 0.35f),
                            selectedBorderColor = VaultCrimson
                        )
                    )
                }
            }

            // 2x2 Summary KPI Grid
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatMetricCard(
                    label = if (selectedScope == StatsScope.WATCHED) "Watched Titles" else "Total Titles",
                    value = stats.total.toString(),
                    accent = VaultTextPrimary,
                    modifier = Modifier.weight(1f)
                )
                StatMetricCard(
                    label = "Episodes Watched",
                    value = stats.episodesLogged.toString(),
                    accent = VaultCrimson,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatMetricCard(
                    label = "Movies Watched",
                    value = stats.watchedMovies.toString(),
                    accent = VaultEmerald,
                    modifier = Modifier.weight(1f)
                )
                StatMetricCard(
                    label = "Series + Rewatches",
                    value = "${stats.watchedSeries} • ${stats.totalRewatches}×",
                    accent = VaultIndigoSoft,
                    modifier = Modifier.weight(1f)
                )
            }

            // Total Watch Hours Banner
            GlassSurface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("total_watch_time_card"),
                shape = RoundedCornerShape(16.dp),
                elevated = true,
                tintColor = VaultIndigo
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Schedule,
                            contentDescription = null,
                            tint = VaultIndigoSoft,
                            modifier = Modifier.size(26.dp)
                        )
                        Column {
                            Text(
                                text = "Estimated Watch Time",
                                style = MaterialTheme.typography.titleSmall,
                                color = VaultTextPrimary
                            )
                            val days = stats.totalWatchMinutes / (60.0 * 24.0)
                            val daysSubtitle = if (stats.totalWatchMinutes <= 0) {
                                "Start logging movies or episodes to tally hours"
                            } else {
                                String.format(Locale.US, "%.1f full days (incl. rewatches)", days)
                            }
                            Text(
                                text = daysSubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = VaultTextSecondary
                            )
                        }
                    }
                    Text(
                        text = WrappedCardSharer.formatWatchDuration(stats.totalWatchMinutes),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = VaultAmber
                    )
                }
            }

            // Viewing Habits Strip & Interactive 12-Month Watch Rate Chart
            FrostedHairlineDivider()
            ViewingHabitsStrip(summary = viewingHabits)
            MonthlyWatchRateCard(summary = viewingHabits)

            // Yearly Recap & Shareable Wrapped Card Section
            FrostedHairlineDivider()
            YearlyRecapSection(
                availableYears = availableYears,
                selectedYear = selectedRecapYear,
                summary = wrappedSummary,
                selectedTheme = selectedWrappedTheme,
                onSelectTheme = onSelectWrappedTheme,
                onSelectYear = { selectedRecapYear = it },
                onPlayWrappedStory = onPlayWrappedStory?.let { launcher ->
                    { launcher(selectedRecapYear) }
                },
                onPreviewCard = { showWrappedPreview = true },
                onShareImage = {
                    WrappedCardSharer.shareWrappedImage(
                        context = context,
                        data = wrappedSummary,
                        theme = selectedWrappedTheme,
                        report = wrappedReport
                    )
                },
                onShareText = {
                    WrappedCardSharer.shareWrappedText(
                        context = context,
                        data = wrappedSummary,
                        report = wrappedReport
                    )
                }
            )

            // Genre Breakdown Section (Native Compose Donut + Movie vs TV Bars)
            FrostedHairlineDivider()
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DonutLarge,
                            contentDescription = null,
                            tint = VaultCrimson,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Genre Breakdown",
                            style = MaterialTheme.typography.titleMedium,
                            color = VaultTextPrimary
                        )
                    }
                    if (stats.titlesWithGenres > 0) {
                        Text(
                            text = "${stats.titlesWithGenres}/${stats.total} tagged",
                            style = MaterialTheme.typography.labelMedium,
                            color = VaultTextMuted
                        )
                    }
                }

                if (stats.donutSlices.isEmpty()) {
                    GlassSurface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("genre_empty_state"),
                        shape = RoundedCornerShape(16.dp),
                        elevated = true
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = if (stats.total == 0) {
                                    "No watched titles yet"
                                } else {
                                    "Genres not populated yet"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                color = VaultTextPrimary
                            )
                            Text(
                                text = if (stats.total == 0) {
                                    "Mark a movie or TV series as Watched to unlock your genre donut chart and Movie vs. TV breakdown."
                                } else {
                                    "${stats.total} ${if (selectedScope == StatsScope.WATCHED) "watched " else ""}title${if (stats.total == 1) "" else "s"} in this view don't have genres stored yet. Open any title's details or add new titles to populate genres automatically."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = VaultTextSecondary
                            )
                        }
                    }
                } else {
                    GenreDonutCard(
                        slices = stats.donutSlices,
                        titlesWithGenres = stats.titlesWithGenres,
                        selectedGenre = selectedGenre,
                        onSelectGenre = { genre ->
                            selectedGenre = if (selectedGenre == genre) null else genre
                        }
                    )

                    GenreMovieVsTvCard(
                        bars = stats.comparisonBars,
                        selectedGenre = selectedGenre,
                        onSelectGenre = { genre ->
                            selectedGenre = if (selectedGenre == genre) null else genre
                        }
                    )
                }
            }

            // Category Breakdown
            FrostedHairlineDivider()
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "By Category",
                    style = MaterialTheme.typography.titleMedium,
                    color = VaultTextPrimary
                )
                MediaCategory.entries.forEach { category ->
                    val count = stats.categoryCounts[category] ?: 0
                    val fraction = if (stats.total > 0) count.toFloat() / stats.total.toFloat() else 0f
                    val color = when (category) {
                        MediaCategory.MOVIE -> VaultEmerald
                        MediaCategory.TV_SHOW -> VaultCrimson
                        MediaCategory.ANIMATION -> VaultIndigoSoft
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = category.value,
                                style = MaterialTheme.typography.labelLarge,
                                color = VaultTextPrimary
                            )
                            Text(
                                text = "$count",
                                style = MaterialTheme.typography.labelLarge,
                                color = color
                            )
                        }
                        LinearProgressIndicator(
                            progress = { fraction },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = color,
                            trackColor = VaultSurfaceElevated
                        )
                    }
                }
            }

            // Bucket Counts (Full Vault overview)
            FrostedHairlineDivider()
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "By Vault Bucket",
                    style = MaterialTheme.typography.titleMedium,
                    color = VaultTextPrimary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MediaBucket.entries.forEach { bucket ->
                        val count = stats.bucketCounts[bucket] ?: 0
                        PillBadge(
                            text = "${bucket.label}: $count",
                            containerColor = VaultSurfaceElevated,
                            contentColor = VaultTextPrimary
                        )
                    }
                }
            }

            // Ratings & Top Sources
            FrostedHairlineDivider()
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Personal Rating Average",
                    style = MaterialTheme.typography.titleMedium,
                    color = VaultTextPrimary
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Star,
                        contentDescription = null,
                        tint = VaultAmber,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stats.averageRating?.let {
                            String.format(Locale.US, "%.1f / 5 (%d rated)", it, stats.ratedCount)
                        } ?: "No ratings yet",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (stats.averageRating != null) VaultAmber else VaultTextMuted
                    )
                }
            }

            if (stats.topSources.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Top Sources",
                        style = MaterialTheme.typography.titleMedium,
                        color = VaultTextPrimary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        stats.topSources.forEach { (tag, count) ->
                            PillBadge(
                                text = "$tag • $count",
                                containerColor = VaultIndigo.copy(alpha = 0.2f),
                                contentColor = VaultIndigoSoft
                            )
                        }
                    }
                }
            }
        }
    }

    if (showWrappedPreview) {
        WrappedPreviewDialog(
            summary = wrappedSummary,
            onShareImage = {
                showWrappedPreview = false
                WrappedCardSharer.shareWrappedImage(
                    context = context,
                    data = wrappedSummary,
                    theme = selectedWrappedTheme,
                    report = wrappedReport
                )
            },
            onShareText = {
                showWrappedPreview = false
                WrappedCardSharer.shareWrappedText(
                    context = context,
                    data = wrappedSummary,
                    report = wrappedReport
                )
            },
            onDismiss = { showWrappedPreview = false }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun YearlyRecapSection(
    availableYears: List<Int>,
    selectedYear: Int,
    summary: WrappedSummaryData,
    selectedTheme: WrappedCardTheme,
    onSelectTheme: (WrappedCardTheme) -> Unit,
    onSelectYear: (Int) -> Unit,
    onPlayWrappedStory: (() -> Unit)?,
    onPreviewCard: () -> Unit,
    onShareImage: () -> Unit,
    onShareText: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("yearly_recap_section"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.AutoAwesome,
                    contentDescription = null,
                    tint = VaultAmber,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "Yearly Recap & Wrapped",
                    style = MaterialTheme.typography.titleMedium,
                    color = VaultTextPrimary
                )
            }
            PillBadge(
                text = "${summary.year}",
                containerColor = VaultCrimson.copy(alpha = 0.22f),
                contentColor = VaultCrimson
            )
        }

        if (availableYears.size > 1) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                availableYears.forEach { year ->
                    val isSelected = year == selectedYear
                    FilterChip(
                        selected = isSelected,
                        onClick = { onSelectYear(year) },
                        label = { Text(year.toString()) },
                        modifier = Modifier.testTag("recap_year_chip_$year"),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = VaultCrimson,
                            selectedLabelColor = VaultTextPrimary,
                            containerColor = VaultSurfaceElevated.copy(alpha = 0.65f),
                            labelColor = VaultTextSecondary
                        )
                    )
                }
            }
        }

        GlassSurface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            elevated = true,
            borderOverride = glassSpecularBorder(width = 1.dp, accentGlow = VaultCrimson.copy(alpha = 0.65f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                VaultCrimson.copy(alpha = 0.14f),
                                VaultIndigo.copy(alpha = 0.18f),
                                Color.Transparent
                            )
                        )
                    )
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Column {
                        Text(
                            text = "${summary.year} Watch Time",
                            style = MaterialTheme.typography.labelMedium,
                            color = VaultTextSecondary
                        )
                        Text(
                            text = summary.totalHoursFormatted,
                            style = MaterialTheme.typography.headlineLarge,
                            fontWeight = FontWeight.Bold,
                            color = VaultTextPrimary
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = summary.daysEquivalent,
                            style = MaterialTheme.typography.labelLarge,
                            color = VaultIndigoSoft,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "${summary.titlesCount} titles • ${summary.episodesLogged} eps",
                            style = MaterialTheme.typography.labelSmall,
                            color = VaultTextSecondary
                        )
                    }
                }

                if (summary.topGenres.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        summary.topGenres.forEachIndexed { idx, (genre, count) ->
                            PillBadge(
                                text = "#${idx + 1} $genre ($count)",
                                containerColor = VaultSurfaceElevated,
                                contentColor = if (idx == 0) VaultAmber else VaultTextPrimary
                            )
                        }
                    }
                }

                if (!summary.topRatedTitle.isNullOrBlank() && summary.topRatedStars > 0) {
                    Text(
                        text = "Standout Pick: ${summary.topRatedTitle} (★ ${summary.topRatedStars}/5)",
                        style = MaterialTheme.typography.bodySmall,
                        color = VaultAmber,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                WrappedThemeSwatchesRow(
                    selectedTheme = selectedTheme,
                    onSelectTheme = onSelectTheme
                )

                if (onPlayWrappedStory != null) {
                    Button(
                        onClick = onPlayWrappedStory,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("play_wrapped_story_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(selectedTheme.badgeBg),
                            contentColor = Color(selectedTheme.badgeText)
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Play ${summary.year} Wrapped Story",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onPreviewCard,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("preview_wrapped_button"),
                        shape = RoundedCornerShape(12.dp),
                        border = glassSpecularBorder()
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Image,
                            contentDescription = null,
                            tint = VaultIndigoSoft,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Preview", color = VaultTextPrimary)
                    }
                    Button(
                        onClick = onShareImage,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("share_wrapped_image_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VaultCrimson,
                            contentColor = VaultTextPrimary
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Share,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Share Card")
                    }
                }

                TextButton(
                    onClick = onShareText,
                    modifier = Modifier
                        .align(Alignment.End)
                        .height(48.dp)
                        .testTag("share_wrapped_text_button")
                ) {
                    Text("Share as Plain Text Instead", color = VaultIndigoSoft)
                }
            }
        }
    }
}

@Composable
private fun WrappedPreviewDialog(
    summary: WrappedSummaryData,
    onShareImage: () -> Unit,
    onShareText: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = frostedDialogContainerColor(),
        title = {
            Text("WatchVault ${summary.year} Wrapped", color = VaultTextPrimary)
        },
        text = {
            GlassSurface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("wrapped_card_preview_dialog"),
                shape = RoundedCornerShape(18.dp),
                elevated = true,
                borderOverride = glassSpecularBorder(width = 1.5.dp, accentGlow = VaultCrimson)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    VaultBackground,
                                    VaultIndigo.copy(alpha = 0.25f),
                                    VaultBackground
                                )
                            )
                        )
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "WATCHVAULT",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = VaultTextPrimary
                        )
                        PillBadge(
                            text = "${summary.year} WRAPPED",
                            containerColor = VaultCrimson,
                            contentColor = VaultTextPrimary
                        )
                    }

                    Text(
                        text = summary.totalHoursFormatted,
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Bold,
                        color = VaultTextPrimary
                    )
                    Text(
                        text = "${summary.daysEquivalent} • Top Vibe: ${summary.topCategory}",
                        style = MaterialTheme.typography.bodySmall,
                        color = VaultIndigoSoft
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        GlassSurface(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp),
                            elevated = true
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = "${summary.titlesCount}",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = VaultEmerald
                                )
                                Text(
                                    text = "Titles",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VaultTextSecondary
                                )
                            }
                        }
                        GlassSurface(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp),
                            elevated = true
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = "${summary.episodesLogged}",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = VaultCrimson
                                )
                                Text(
                                    text = "Episodes",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VaultTextSecondary
                                )
                            }
                        }
                    }

                    if (summary.topGenres.isNotEmpty()) {
                        Text(
                            text = "Top Genres: " + summary.topGenres.joinToString(", ") { it.first },
                            style = MaterialTheme.typography.bodySmall,
                            color = VaultTextPrimary
                        )
                    }
                    if (!summary.topRatedTitle.isNullOrBlank() && summary.topRatedStars > 0) {
                        Text(
                            text = "Standout: ${summary.topRatedTitle} (★ ${summary.topRatedStars}/5)",
                            style = MaterialTheme.typography.labelMedium,
                            color = VaultAmber
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onShareImage,
                colors = ButtonDefaults.buttonColors(
                    containerColor = VaultCrimson,
                    contentColor = VaultTextPrimary
                ),
                modifier = Modifier.testTag("wrapped_dialog_share_image")
            ) {
                Text("Share Image")
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(
                    onClick = onShareText,
                    modifier = Modifier.testTag("wrapped_dialog_share_text")
                ) {
                    Text("Share Text", color = VaultIndigoSoft)
                }
                TextButton(onClick = onDismiss) {
                    Text("Close", color = VaultTextSecondary)
                }
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GenreDonutCard(
    slices: List<GenreStat>,
    titlesWithGenres: Int,
    selectedGenre: String?,
    onSelectGenre: (String) -> Unit
) {
    val totalOccurrences = remember(slices) { slices.sumOf { it.totalCount }.coerceAtLeast(1) }
    var playAnim by remember(slices) { mutableStateOf(false) }
    LaunchedEffect(slices) { playAnim = true }
    val sweepProgress by animateFloatAsState(
        targetValue = if (playAnim) 1f else 0f,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "donut_sweep"
    )

    val selectedStat = remember(slices, selectedGenre) {
        slices.firstOrNull { it.genre == selectedGenre }
    }
    val ringTrackColor = VaultSurfaceElevated.copy(alpha = 0.6f)
    val centerFillColor = VaultSurface.copy(alpha = 0.72f)

    GlassSurface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("genre_donut_card"),
        shape = RoundedCornerShape(16.dp),
        elevated = true
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(196.dp)
                    .pointerInput(slices) {
                        detectTapGestures { offset ->
                            val center = Offset(size.width / 2f, size.height / 2f)
                            val dx = offset.x - center.x
                            val dy = offset.y - center.y
                            val dist = hypot(dx, dy)
                            val outerRadius = size.width / 2f
                            val innerRadius = outerRadius * 0.42f
                            if (dist in innerRadius..outerRadius) {
                                var angle = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()
                                angle = (angle + 90f + 360f) % 360f
                                var cursor = 0f
                                slices.forEach { slice ->
                                    val sweep = (slice.totalCount.toFloat() / totalOccurrences.toFloat()) * 360f
                                    if (angle >= cursor && angle <= cursor + sweep) {
                                        onSelectGenre(slice.genre)
                                        return@detectTapGestures
                                    }
                                    cursor += sweep
                                }
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val baseStrokePx = 28.dp.toPx()
                    val selectedStrokePx = 33.dp.toPx()
                    val inset = selectedStrokePx / 2f + 2.dp.toPx()
                    val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
                    val topLeft = Offset(inset, inset)

                    drawArc(
                        color = ringTrackColor,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = baseStrokePx, cap = StrokeCap.Butt)
                    )

                    val gapDegrees = if (slices.size > 1) 2.5f else 0f
                    var startAngle = -90f
                    slices.forEach { slice ->
                        val fullSweep = (slice.totalCount.toFloat() / totalOccurrences.toFloat()) * 360f
                        val drawSweep = ((fullSweep - gapDegrees).coerceAtLeast(1.5f)) * sweepProgress
                        val isSelected = selectedGenre == slice.genre
                        val sliceAlpha = when {
                            selectedGenre == null -> 1f
                            isSelected -> 1f
                            else -> 0.34f
                        }
                        drawArc(
                            color = slice.color.copy(alpha = sliceAlpha),
                            startAngle = startAngle + (gapDegrees / 2f),
                            sweepAngle = drawSweep,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(
                                width = if (isSelected) selectedStrokePx else baseStrokePx,
                                cap = StrokeCap.Butt
                            )
                        )
                        startAngle += fullSweep
                    }
                }

                // Frosted center readout
                Box(
                    modifier = Modifier
                        .size(116.dp)
                        .clip(CircleShape)
                        .background(centerFillColor)
                        .padding(10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        if (selectedStat != null) {
                            Text(
                                text = selectedStat.genre,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = VaultTextPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "${selectedStat.totalCount} title${if (selectedStat.totalCount == 1) "" else "s"}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = selectedStat.color
                            )
                            Text(
                                text = "${selectedStat.movieCount}M • ${selectedStat.tvCount}TV",
                                style = MaterialTheme.typography.labelSmall,
                                color = VaultTextSecondary
                            )
                        } else {
                            Text(
                                text = "$titlesWithGenres",
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                color = VaultTextPrimary
                            )
                            Text(
                                text = "${slices.size} genre${if (slices.size == 1) "" else "s"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = VaultTextSecondary
                            )
                            Text(
                                text = "Tap slice",
                                style = MaterialTheme.typography.labelSmall,
                                color = VaultTextMuted
                            )
                        }
                    }
                }
            }

            // Interactive Genre Legend Chips
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                slices.forEach { slice ->
                    val isSelected = selectedGenre == slice.genre
                    val pct = ((slice.totalCount.toFloat() / totalOccurrences.toFloat()) * 100f).roundToInt()
                    GlassSurface(
                        onClick = { onSelectGenre(slice.genre) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .heightIn(min = 48.dp)
                            .testTag("genre_legend_${slice.genre}"),
                        shape = RoundedCornerShape(12.dp),
                        elevated = !isSelected,
                        tintColor = if (isSelected) slice.color else null,
                        borderOverride = if (isSelected) {
                            glassSpecularBorder(width = 1.2.dp, accentGlow = slice.color)
                        } else null
                    ) {
                        Row(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(slice.color)
                            )
                            Text(
                                text = "${slice.genre} ($pct%)",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isSelected) VaultTextPrimary else VaultTextSecondary,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GenreMovieVsTvCard(
    bars: List<GenreStat>,
    selectedGenre: String?,
    onSelectGenre: (String) -> Unit
) {
    val maxTotal = remember(bars) { (bars.maxOfOrNull { it.totalCount } ?: 1).coerceAtLeast(1) }

    GlassSurface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("genre_comparison_bars_card"),
        shape = RoundedCornerShape(16.dp),
        elevated = true
    ) {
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
                Text(
                    text = "Movies vs. TV & Series",
                    style = MaterialTheme.typography.titleSmall,
                    color = VaultTextPrimary
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(VaultEmerald)
                        )
                        Text(
                            text = "Movies",
                            style = MaterialTheme.typography.labelSmall,
                            color = VaultTextSecondary
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(VaultCrimson)
                        )
                        Text(
                            text = "TV & Series",
                            style = MaterialTheme.typography.labelSmall,
                            color = VaultTextSecondary
                        )
                    }
                }
            }

            bars.forEach { bar ->
                val isSelected = selectedGenre == bar.genre
                val totalFraction by animateFloatAsState(
                    targetValue = bar.totalCount.toFloat() / maxTotal.toFloat(),
                    animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing),
                    label = "bar_total_${bar.genre}"
                )
                val movieRatio = if (bar.totalCount > 0) bar.movieCount.toFloat() / bar.totalCount.toFloat() else 0f
                val tvRatio = if (bar.totalCount > 0) bar.tvCount.toFloat() / bar.totalCount.toFloat() else 0f

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (isSelected) bar.color.copy(alpha = 0.14f) else Color.Transparent
                        )
                        .clickable { onSelectGenre(bar.genre) }
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                        .testTag("genre_bar_row_${bar.genre}"),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = bar.genre,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isSelected) VaultTextPrimary else VaultTextSecondary,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "${bar.movieCount}M • ${bar.tvCount}TV",
                            style = MaterialTheme.typography.labelMedium,
                            color = VaultTextPrimary
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(VaultSurfaceElevated.copy(alpha = 0.72f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth(totalFraction.coerceIn(0.03f, 1f))
                                .fillMaxHeight()
                        ) {
                            if (movieRatio > 0f) {
                                Box(
                                    modifier = Modifier
                                        .weight(movieRatio)
                                        .fillMaxHeight()
                                        .background(VaultEmerald)
                                )
                            }
                            if (movieRatio > 0f && tvRatio > 0f) {
                                Spacer(
                                    modifier = Modifier
                                        .width(2.dp)
                                        .fillMaxHeight()
                                )
                            }
                            if (tvRatio > 0f) {
                                Box(
                                    modifier = Modifier
                                        .weight(tvRatio)
                                        .fillMaxHeight()
                                        .background(VaultCrimson)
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
private fun StatMetricCard(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    GlassSurface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        elevated = true
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = accent
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = VaultTextSecondary
            )
        }
    }
}
