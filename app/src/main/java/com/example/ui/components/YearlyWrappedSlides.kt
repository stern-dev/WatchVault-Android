package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.backup.WrappedAnalytics
import com.example.data.backup.WrappedCardSharer
import com.example.data.backup.WrappedCardTheme
import com.example.data.backup.WrappedFavoriteItem
import com.example.data.backup.WrappedRichReport
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.VaultTextMuted
import com.example.ui.theme.VaultTextPrimary
import androidx.compose.ui.res.stringResource
import com.example.R
import com.example.ui.theme.VaultTextSecondary
import java.util.Locale

@Composable
fun WrappedThemeSwatchesRow(
    selectedTheme: WrappedCardTheme,
    onSelectTheme: (WrappedCardTheme) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        WrappedCardTheme.entries.forEach { theme ->
            val selected = theme == selectedTheme
            Column(
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (selected) Color(theme.accentPrimary).copy(alpha = 0.16f)
                        else Color.White.copy(alpha = 0.05f)
                    )
                    .border(
                        width = if (selected) 1.5.dp else 1.dp,
                        color = if (selected) Color(theme.accentPrimary) else Color.White.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(12.dp)
                    )
                    .clickable { onSelectTheme(theme) }
                    .padding(vertical = 8.dp, horizontal = 4.dp)
                    .testTag("wrapped_theme_${theme.storageKey}"),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                listOf(Color(theme.accentPrimary), Color(theme.accentSecondary))
                            )
                        )
                )
                Text(
                    text = theme.displayName,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) Color.White else VaultTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun WrappedSlideReveal(
    report: WrappedRichReport,
    theme: WrappedCardTheme
) {
    val summary = report.summary
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(Color(theme.badgeBg))
                .padding(horizontal = 18.dp, vertical = 7.dp)
        ) {
            Text(
                text = "WATCHVAULT • ${summary.year}",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = Color(theme.badgeText),
                fontFamily = JetBrainsMonoFontFamily
            )
        }

        Text(
            text = "Your Year\nin Cinema",
            style = MaterialTheme.typography.displaySmall,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            textAlign = TextAlign.Center
        )

        Text(
            text = "${summary.titlesCount}",
            style = MaterialTheme.typography.displayLarge.copy(fontWeight = FontWeight.ExtraBold),
            color = Color(theme.accentSecondary)
        )

        Text(
            text = if (summary.titlesCount == 1) {
                "title tracked across your ${summary.year} journey"
            } else {
                "titles tracked across your ${summary.year} journey"
            },
            style = MaterialTheme.typography.titleMedium,
            color = VaultTextSecondary,
            textAlign = TextAlign.Center
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            WrappedStatTile(
                value = "${summary.moviesCount}",
                label = "Movies",
                accent = Color(theme.accentPrimary),
                theme = theme,
                modifier = Modifier.weight(1f)
            )
            WrappedStatTile(
                value = "${summary.seriesCount}",
                label = "TV Series",
                accent = Color(theme.accentSecondary),
                theme = theme,
                modifier = Modifier.weight(1f)
            )
        }

        Text(
            text = "Tap right to explore • Hold to pause",
            style = MaterialTheme.typography.labelSmall,
            color = VaultTextMuted
        )
    }
}

@Composable
fun WrappedSlideWatchTime(
    report: WrappedRichReport,
    theme: WrappedCardTheme
) {
    val summary = report.summary
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "MINUTES WELL SPENT",
            style = MaterialTheme.typography.labelMedium,
            color = Color(theme.highlightAmber),
            fontFamily = JetBrainsMonoFontFamily
        )
        Text(
            text = summary.totalHoursFormatted,
            style = MaterialTheme.typography.displayLarge.copy(fontWeight = FontWeight.ExtraBold),
            color = Color.White
        )
        Text(
            text = "That's ${summary.daysEquivalent} of pure screen time — including ${summary.episodesLogged} episodes and ${summary.rewatchesCount}× rewatches.",
            style = MaterialTheme.typography.bodyLarge,
            color = VaultTextSecondary
        )

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            report.bingeComparisons.forEach { cmp ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(theme.cardFill))
                        .border(1.dp, Color(theme.cardBorder), RoundedCornerShape(16.dp))
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = cmp.label,
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White
                        )
                        Text(
                            text = cmp.detail,
                            style = MaterialTheme.typography.bodySmall,
                            color = VaultTextSecondary
                        )
                    }
                    Text(
                        text = cmp.value,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color(theme.highlightAmber),
                        fontFamily = JetBrainsMonoFontFamily
                    )
                }
            }
        }
    }
}

@Composable
fun WrappedSlideGenresAndPersona(
    report: WrappedRichReport,
    theme: WrappedCardTheme
) {
    var ready by remember { mutableStateOf(false) }
    LaunchedEffect(report) { ready = true }
    val barProgress by animateFloatAsState(
        targetValue = if (ready) 1f else 0f,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "wrappedGenreBars"
    )
    val maxCount = (report.topGenresFive.maxOfOrNull { it.second } ?: 1).coerceAtLeast(1)
    val barPalette = listOf(
        Color(theme.accentPrimary),
        Color(theme.accentSecondary),
        Color(theme.highlightAmber),
        Color(theme.accentSecondary).copy(alpha = 0.72f),
        Color(theme.accentPrimary).copy(alpha = 0.65f)
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Persona Badge Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(
                    Brush.linearGradient(
                        listOf(
                            Color(theme.accentPrimary).copy(alpha = 0.25f),
                            Color(theme.accentSecondary).copy(alpha = 0.22f)
                        )
                    )
                )
                .border(1.2.dp, Color(theme.cardBorder), RoundedCornerShape(20.dp))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.AutoAwesome,
                    contentDescription = null,
                    tint = Color(theme.highlightAmber),
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = report.persona.badgeLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(theme.highlightAmber),
                    fontFamily = JetBrainsMonoFontFamily
                )
            }
            Text(
                text = report.persona.title,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Text(
                text = report.persona.tagline,
                style = MaterialTheme.typography.bodyMedium,
                color = VaultTextPrimary
            )
            Text(
                text = report.persona.rationale,
                style = MaterialTheme.typography.bodySmall,
                color = VaultTextSecondary
            )
        }

        Text(
            text = "TOP GENRES",
            style = MaterialTheme.typography.labelMedium,
            color = VaultTextSecondary,
            fontFamily = JetBrainsMonoFontFamily
        )

        if (report.topGenresFive.isEmpty()) {
            Text(
                text = "Log titles with genre tags to reveal your top genre ranking.",
                style = MaterialTheme.typography.bodyMedium,
                color = VaultTextSecondary
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                report.topGenresFive.forEachIndexed { idx, (genre, count) ->
                    val frac = ((count.toFloat() / maxCount.toFloat()) * barProgress).coerceIn(0.08f, 1f)
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${idx + 1}. $genre",
                                style = MaterialTheme.typography.titleSmall,
                                color = Color.White
                            )
                            Text(
                                text = "$count title${if (count == 1) "" else "s"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = VaultTextSecondary,
                                fontFamily = JetBrainsMonoFontFamily
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                                .clip(RoundedCornerShape(5.dp))
                                .background(Color.White.copy(alpha = 0.12f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(frac)
                                    .height(10.dp)
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(barPalette[idx % barPalette.size])
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun WrappedSlideTopRated(
    report: WrappedRichReport,
    theme: WrappedCardTheme
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "STANDOUT FAVORITES",
            style = MaterialTheme.typography.labelMedium,
            color = Color(theme.highlightAmber),
            fontFamily = JetBrainsMonoFontFamily
        )
        Text(
            text = "What Stole the Show",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )

        if (report.topMovies.isEmpty() && report.topSeries.isEmpty()) {
            Text(
                text = "Finish and rate movies or TV series in ${report.summary.year} to spotlight your favorites here.",
                style = MaterialTheme.typography.bodyMedium,
                color = VaultTextSecondary
            )
        } else {
            if (report.topMovies.isNotEmpty()) {
                Text(
                    text = "Top Movies",
                    style = MaterialTheme.typography.titleSmall,
                    color = Color(theme.accentSecondary)
                )
                report.topMovies.take(2).forEach { fav ->
                    FavoritePosterRow(item = fav, theme = theme)
                }
            }
            if (report.topSeries.isNotEmpty()) {
                Text(
                    text = "Top TV Series",
                    style = MaterialTheme.typography.titleSmall,
                    color = Color(theme.accentPrimary)
                )
                report.topSeries.take(2).forEach { fav ->
                    FavoritePosterRow(item = fav, theme = theme)
                }
            }
            report.mostRewatched?.let { rw ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(theme.cardFill))
                        .border(1.dp, Color(theme.highlightAmber).copy(alpha = 0.6f), RoundedCornerShape(14.dp))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Repeat,
                        contentDescription = null,
                        tint = Color(theme.highlightAmber),
                        modifier = Modifier.size(20.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Most Rewatched • ${rw.rewatchCount}×",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(theme.highlightAmber),
                            fontFamily = JetBrainsMonoFontFamily
                        )
                        Text(
                            text = rw.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FavoritePosterRow(
    item: WrappedFavoriteItem,
    theme: WrappedCardTheme
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color(theme.cardFill))
            .border(1.dp, Color(theme.cardBorder), RoundedCornerShape(16.dp))
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (item.posterUrl != null) {
            AsyncImage(
                model = item.posterUrl,
                contentDescription = "${item.title} poster",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(width = 48.dp, height = 70.dp)
                    .clip(RoundedCornerShape(10.dp))
            )
        } else {
            Box(
                modifier = Modifier
                    .size(width = 48.dp, height = 70.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.White.copy(alpha = 0.08f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (item.mediaType == "tv") Icons.Filled.Tv else Icons.Filled.Movie,
                    contentDescription = null,
                    tint = VaultTextMuted,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleSmall,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (item.rating > 0) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Star,
                        contentDescription = null,
                        tint = Color(theme.highlightAmber),
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "${item.rating}/5",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(theme.highlightAmber),
                        fontFamily = JetBrainsMonoFontFamily
                    )
                }
            }
            if (!item.noteSnippet.isNullOrBlank()) {
                Text(
                    text = "\"${item.noteSnippet}\"",
                    style = MaterialTheme.typography.bodySmall,
                    color = VaultTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun WrappedSlideMonthlyPace(
    report: WrappedRichReport,
    theme: WrappedCardTheme
) {
    var ready by remember { mutableStateOf(false) }
    LaunchedEffect(report) { ready = true }
    val animProgress by animateFloatAsState(
        targetValue = if (ready) 1f else 0f,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "wrappedMonthBars"
    )
    val maxTitles = (report.monthlyStats.maxOfOrNull { it.titlesCount } ?: 1).coerceAtLeast(1)
    val barColor = Color(theme.accentSecondary)
    val peakColor = Color(theme.accentPrimary)
    val labelArgb = VaultTextSecondary.toArgb()
    val highlightArgb = Color.White.toArgb()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "${report.summary.year} PACING",
            style = MaterialTheme.typography.labelMedium,
            color = Color(theme.accentSecondary),
            fontFamily = JetBrainsMonoFontFamily
        )
        Text(
            text = report.peakMonthLabel ?: "Steady Viewing",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
        Text(
            text = if (report.peakMonthTitles > 0) {
                "Your biggest month with ${report.peakMonthTitles} title${if (report.peakMonthTitles == 1) "" else "s"} logged."
            } else {
                "Activity across Jan–Dec ${report.summary.year} appears here."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = VaultTextSecondary
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(Color(theme.cardFill))
                .border(1.dp, Color(theme.cardBorder), RoundedCornerShape(18.dp))
                .padding(horizontal = 12.dp, vertical = 16.dp)
        ) {
            val tickPaint = remember {
                android.graphics.Paint().apply {
                    isAntiAlias = true
                    textSize = 23f
                    textAlign = android.graphics.Paint.Align.CENTER
                }
            }
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(175.dp)
            ) {
                val bottomPad = 24.dp.toPx()
                val topPad = 10.dp.toPx()
                val chartH = (size.height - topPad - bottomPad).coerceAtLeast(1f)
                val baseY = topPad + chartH
                val slotW = size.width / 12f
                val barW = (slotW * 0.56f).coerceIn(6.dp.toPx(), 18.dp.toPx())

                report.monthlyStats.forEachIndexed { idx, stat ->
                    val frac = (stat.titlesCount.toFloat() / maxTitles.toFloat()) * animProgress
                    val barH = frac * chartH
                    val cx = slotW * idx + slotW / 2f
                    val isPeak = report.peakMonthLabel == stat.fullLabel && stat.titlesCount > 0

                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.08f),
                        topLeft = Offset(cx - barW / 2f, topPad),
                        size = Size(barW, chartH),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                    )
                    if (barH > 1.dp.toPx()) {
                        drawRoundRect(
                            color = if (isPeak) peakColor else barColor,
                            topLeft = Offset(cx - barW / 2f, baseY - barH),
                            size = Size(barW, barH),
                            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                        )
                    }
                    if (idx % 2 == 0 || isPeak) {
                        tickPaint.color = if (isPeak) highlightArgb else labelArgb
                        drawContext.canvas.nativeCanvas.drawText(
                            stat.shortLabel.take(1),
                            cx,
                            size.height - 6.dp.toPx(),
                            tickPaint
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            WrappedStatTile(
                value = "${report.longestStreakMonths} mo",
                label = "Longest Streak",
                accent = Color(theme.highlightAmber),
                theme = theme,
                modifier = Modifier.weight(1f)
            )
            WrappedStatTile(
                value = String.format(Locale.US, "%.1f", report.avgTitlesPerMonth),
                label = "Avg Titles / Mo",
                accent = Color(theme.accentSecondary),
                theme = theme,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
fun WrappedSlideYearOverYear(
    report: WrappedRichReport,
    theme: WrappedCardTheme
) {
    val yoy = report.yoyDelta
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "YEAR-OVER-YEAR",
            style = MaterialTheme.typography.labelMedium,
            color = Color(theme.highlightAmber),
            fontFamily = JetBrainsMonoFontFamily
        )

        if (yoy == null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(theme.cardFill))
                    .border(1.dp, Color(theme.cardBorder), RoundedCornerShape(20.dp))
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.LocalFireDepartment,
                    contentDescription = null,
                    tint = Color(theme.highlightAmber),
                    modifier = Modifier.size(44.dp)
                )
                Text(
                    text = "Your Inaugural Year!",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "${report.summary.year} sets the benchmark with ${report.summary.totalHoursFormatted} and ${report.summary.titlesCount} titles. Next year, you'll see your full side-by-side growth right here.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = VaultTextSecondary,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            val pctLabel = WrappedAnalytics.formatYearDeltaPercent(yoy.hoursDeltaPercent)
            val isUp = (yoy.hoursDeltaPercent ?: 0) >= 0
            Text(
                text = "vs ${yoy.priorYear}: $pctLabel",
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold,
                color = if (isUp) Color(theme.accentSecondary) else Color(theme.accentPrimary)
            )
            Text(
                text = if (isUp) {
                    "You leveled up your screen time compared to ${yoy.priorYear}."
                } else {
                    "A more selective viewing year than ${yoy.priorYear}."
                },
                style = MaterialTheme.typography.bodyLarge,
                color = VaultTextSecondary
            )

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                YoyRow(
                    label = "Watch Time",
                    current = report.summary.totalHoursFormatted,
                    prior = WrappedCardSharer.formatWatchDuration(yoy.priorTotalMinutes),
                    delta = pctLabel,
                    positive = isUp,
                    theme = theme
                )
                YoyRow(
                    label = "Titles Tracked",
                    current = "${report.summary.titlesCount}",
                    prior = "${yoy.priorTitlesCount}",
                    delta = WrappedAnalytics.formatSignedDelta(yoy.titlesDelta, "titles"),
                    positive = yoy.titlesDelta >= 0,
                    theme = theme
                )
                YoyRow(
                    label = "Episodes Logged",
                    current = "${report.summary.episodesLogged}",
                    prior = "${yoy.priorEpisodesLogged}",
                    delta = WrappedAnalytics.formatSignedDelta(yoy.episodesDelta, "eps"),
                    positive = yoy.episodesDelta >= 0,
                    theme = theme
                )
            }
        }
    }
}

@Composable
private fun YoyRow(
    label: String,
    current: String,
    prior: String,
    delta: String,
    positive: Boolean,
    theme: WrappedCardTheme
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color(theme.cardFill))
            .border(1.dp, Color(theme.cardBorder), RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = VaultTextSecondary)
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(text = current, style = MaterialTheme.typography.titleLarge, color = Color.White, fontWeight = FontWeight.Bold)
                Text(text = "from $prior", style = MaterialTheme.typography.bodySmall, color = VaultTextMuted)
            }
        }
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(
                    (if (positive) Color(theme.accentSecondary) else Color(theme.accentPrimary)).copy(alpha = 0.2f)
                )
                .padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = if (positive) Icons.AutoMirrored.Filled.TrendingUp else Icons.AutoMirrored.Filled.TrendingDown,
                contentDescription = null,
                tint = if (positive) Color(theme.accentSecondary) else Color(theme.accentPrimary),
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = delta,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                fontFamily = JetBrainsMonoFontFamily
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WrappedSlideSummaryAndShare(
    report: WrappedRichReport,
    availableYears: List<Int>,
    selectedYear: Int,
    selectedTheme: WrappedCardTheme,
    onSelectYear: (Int) -> Unit,
    onSelectTheme: (WrappedCardTheme) -> Unit,
    onSharePng: () -> Unit,
    onShareText: () -> Unit
) {
    val summary = report.summary
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Live Themed Poster Preview Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(
                    Brush.linearGradient(
                        listOf(Color(selectedTheme.bgTop), Color(selectedTheme.bgMid), Color(selectedTheme.bgBottom))
                    )
                )
                .border(1.4.dp, Color(selectedTheme.cardBorder), RoundedCornerShape(22.dp))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "WatchVault",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color(selectedTheme.badgeBg))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "${summary.year} WRAPPED",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color(selectedTheme.badgeText),
                        fontFamily = JetBrainsMonoFontFamily
                    )
                }
            }

            Column {
                Text(
                    text = summary.totalHoursFormatted,
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White
                )
                Text(
                    text = "${summary.daysEquivalent} • ${report.persona.title}",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color(selectedTheme.accentSecondary)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                WrappedMiniStat("${summary.titlesCount}", "Titles", Color(selectedTheme.accentSecondary), Modifier.weight(1f))
                WrappedMiniStat("${summary.episodesLogged}", "Episodes", Color(selectedTheme.accentPrimary), Modifier.weight(1f))
                WrappedMiniStat("${report.longestStreakMonths}m", "Streak", Color(selectedTheme.highlightAmber), Modifier.weight(1f))
            }

            if (summary.topGenres.isNotEmpty()) {
                Text(
                    text = "Top: ${summary.topGenres.joinToString(" • ") { it.first }}",
                    style = MaterialTheme.typography.bodySmall,
                    color = VaultTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (!summary.topRatedTitle.isNullOrBlank()) {
                Text(
                    text = "Standout: ${summary.topRatedTitle} (${summary.topRatedStars}/5)",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(selectedTheme.highlightAmber),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Theme Picker
        Text(
            text = "CARD THEME",
            style = MaterialTheme.typography.labelSmall,
            color = VaultTextSecondary,
            fontFamily = JetBrainsMonoFontFamily
        )
        WrappedThemeSwatchesRow(
            selectedTheme = selectedTheme,
            onSelectTheme = onSelectTheme
        )

        if (availableYears.size > 1) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                availableYears.forEach { year ->
                    val isSel = year == selectedYear
                    FilterChip(
                        selected = isSel,
                        onClick = { onSelectYear(year) },
                        label = { Text(year.toString()) },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("wrapped_story_year_$year"),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Color(selectedTheme.accentPrimary),
                            selectedLabelColor = Color(selectedTheme.badgeText),
                            containerColor = Color.White.copy(alpha = 0.08f),
                            labelColor = VaultTextSecondary
                        )
                    )
                }
            }
        }

        // Share Action Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = onSharePng,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("wrapped_story_share_png"),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(selectedTheme.badgeBg),
                    contentColor = Color(selectedTheme.badgeText)
                )
            ) {
                Icon(
                    imageVector = Icons.Filled.Image,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.wrapped_share_png), style = MaterialTheme.typography.labelLarge)
            }
            OutlinedButton(
                onClick = onShareText,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("wrapped_story_share_text"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Share,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.wrapped_share_text_short), style = MaterialTheme.typography.labelLarge, color = Color.White)
            }
        }
    }
}

@Composable
private fun WrappedStatTile(
    value: String,
    label: String,
    accent: Color,
    theme: WrappedCardTheme,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Color(theme.cardFill))
            .border(1.dp, Color(theme.cardBorder), RoundedCornerShape(16.dp))
            .padding(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineMedium,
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

@Composable
private fun WrappedMiniStat(
    value: String,
    label: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color.Black.copy(alpha = 0.28f))
            .padding(vertical = 8.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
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
