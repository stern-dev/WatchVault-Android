package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.DonutLarge
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.backup.WrappedAnalytics
import com.example.data.backup.WrappedCardSharer
import com.example.data.backup.WrappedCardTheme
import com.example.model.MediaBucket
import com.example.model.MediaCategory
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
import com.example.ui.theme.VaultTextSecondary
import java.util.Locale

private enum class StatsScope(val label: String) {
    WATCHED("Watched"),
    ALL_VAULT("All Vault")
}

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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun VaultStatsSheet(
    items: List<MediaItem>,
    selectedWrappedTheme: WrappedCardTheme = WrappedCardTheme.MIDNIGHT_CINEMA,
    yearlyWatchGoals: Map<Int, Pair<Int, Int>> = emptyMap(),
    onSaveWatchGoals: (year: Int, movieGoal: Int, seriesGoal: Int) -> Unit = { _, _, _ -> },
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
    var showEditGoalsDialog by remember { mutableStateOf(false) }

    val activeGoals = yearlyWatchGoals[selectedRecapYear] ?: (0 to 0)
    val goalsProgress = remember(items, selectedRecapYear, activeGoals) {
        computeYearlyGoalsProgress(
            items = items,
            year = selectedRecapYear,
            movieGoal = activeGoals.first,
            seriesGoal = activeGoals.second
        )
    }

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

            // Annual Movie & Series Watch Goals
            YearlyWatchGoalsCard(
                progress = goalsProgress,
                onEditGoals = { showEditGoalsDialog = true }
            )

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

    if (showEditGoalsDialog) {
        EditWatchGoalsDialog(
            year = selectedRecapYear,
            initialMovieGoal = activeGoals.first,
            initialSeriesGoal = activeGoals.second,
            onDismiss = { showEditGoalsDialog = false },
            onSave = { movieGoal, seriesGoal ->
                onSaveWatchGoals(selectedRecapYear, movieGoal, seriesGoal)
                showEditGoalsDialog = false
            }
        )
    }
}
