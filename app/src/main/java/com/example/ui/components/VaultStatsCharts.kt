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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.VaultCrimson
import com.example.ui.theme.VaultEmerald
import com.example.ui.theme.VaultSurface
import com.example.ui.theme.VaultSurfaceElevated
import com.example.ui.theme.VaultTextMuted
import com.example.ui.theme.VaultTextPrimary
import com.example.ui.theme.VaultTextSecondary
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.roundToInt

internal data class GenreStat(
    val genre: String,
    val movieCount: Int,
    val tvCount: Int,
    val totalCount: Int,
    val color: Color
)

internal val GenreChartPalette = listOf(
    Color(0xFFE50914), // Crimson
    Color(0xFF6366F1), // Indigo
    Color(0xFF10B981), // Emerald
    Color(0xFFF59E0B), // Amber
    Color(0xFF06B6D4), // Cyan
    Color(0xFFA855F7), // Violet
    Color(0xFFF43F5E)  // Rose ("Other" or 7th)
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun GenreDonutCard(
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
internal fun GenreMovieVsTvCard(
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
internal fun StatMetricCard(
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
