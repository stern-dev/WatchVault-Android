package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.backup.WrappedCardSharer
import com.example.model.MediaBucket
import com.example.model.MediaItem
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.VaultAmber
import com.example.ui.theme.VaultCrimson
import com.example.ui.theme.VaultEmerald
import com.example.ui.theme.VaultIndigo
import com.example.ui.theme.VaultIndigoSoft
import com.example.ui.theme.VaultSurface
import com.example.ui.theme.VaultSurfaceElevated
import com.example.ui.theme.VaultTextMuted
import com.example.ui.theme.VaultTextPrimary
import com.example.ui.theme.VaultTextSecondary
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.roundToInt

enum class WatchRateMetric(val label: String) {
    TITLES("Titles"),
    HOURS("Hours")
}

data class MonthlyWatchPoint(
    val monthKey: String,
    val shortLabel: String,
    val fullLabel: String,
    val movieCount: Int,
    val tvCount: Int,
    val totalTitles: Int,
    val watchMinutes: Int,
    val isCurrentMonth: Boolean
) {
    val watchHours: Float
        get() = watchMinutes / 60f
}

data class ViewingHabitsSummary(
    val monthlyPoints: List<MonthlyWatchPoint>,
    val avgTitlesPerMonth: Float,
    val avgHoursPerMonth: Float,
    val peakMonthLabel: String?,
    val peakMonthTitles: Int,
    val peakMonthHours: Float,
    val topGenre: String?,
    val completionRatePercent: Int,
    val activeStreakMonths: Int,
    val monthsWithActivity: Int
)

/**
 * Pure analytics helper computing a rolling 12-month watch rate timeline and viewing habits
 * from existing Firestore timestamps (completedAt -> updatedAt -> createdAt).
 */
fun computeViewingHabits(
    allItems: List<MediaItem>,
    scopedItems: List<MediaItem>,
    nowMillis: Long = System.currentTimeMillis()
): ViewingHabitsSummary {
    val keyFmt = SimpleDateFormat("yyyy-MM", Locale.US)
    val shortFmt = SimpleDateFormat("MMM", Locale.US)
    val fullFmt = SimpleDateFormat("MMM yyyy", Locale.US)

    val monthBuckets = mutableListOf<Triple<String, String, String>>()
    val baseCal = Calendar.getInstance().apply {
        timeInMillis = nowMillis
        set(Calendar.DAY_OF_MONTH, 1)
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
        add(Calendar.MONTH, -11)
    }

    for (i in 0 until 12) {
        val d: Date = baseCal.time
        monthBuckets.add(Triple(keyFmt.format(d), shortFmt.format(d), fullFmt.format(d)))
        baseCal.add(Calendar.MONTH, 1)
    }

    val moviesByMonth = mutableMapOf<String, Int>()
    val tvByMonth = mutableMapOf<String, Int>()
    val minutesByMonth = mutableMapOf<String, Int>()
    val validKeys = monthBuckets.map { it.first }.toSet()

    scopedItems.forEach { item ->
        val ts = item.completedAt?.toDate()
            ?: item.updatedAt?.toDate()
            ?: item.createdAt?.toDate()
            ?: return@forEach
        val key = keyFmt.format(ts)
        if (key !in validKeys) return@forEach
        if (item.mediaType == "movie") {
            moviesByMonth[key] = (moviesByMonth[key] ?: 0) + 1
        } else {
            tvByMonth[key] = (tvByMonth[key] ?: 0) + 1
        }
        val mins = item.estimatedWatchMinutes(includeRewatches = true).coerceAtLeast(0)
        minutesByMonth[key] = (minutesByMonth[key] ?: 0) + mins
    }

    val monthlyPoints = monthBuckets.mapIndexed { idx, (key, shortLbl, fullLbl) ->
        val m = moviesByMonth[key] ?: 0
        val t = tvByMonth[key] ?: 0
        MonthlyWatchPoint(
            monthKey = key,
            shortLabel = shortLbl,
            fullLabel = fullLbl,
            movieCount = m,
            tvCount = t,
            totalTitles = m + t,
            watchMinutes = minutesByMonth[key] ?: 0,
            isCurrentMonth = idx == 11
        )
    }

    val monthsWithActivity = monthlyPoints.count { it.totalTitles > 0 }
    val totalTitles12m = monthlyPoints.sumOf { it.totalTitles }
    val totalMinutes12m = monthlyPoints.sumOf { it.watchMinutes }
    val avgTitles = totalTitles12m / 12f
    val avgHours = (totalMinutes12m / 60f) / 12f

    val peakPoint = monthlyPoints.filter { it.totalTitles > 0 }
        .maxWithOrNull(compareBy<MonthlyWatchPoint> { it.totalTitles }.thenBy { it.watchMinutes })

    // Active consecutive streak ending at current month (or prior month if current is empty so far)
    var streak = 0
    val startIdx = if (monthlyPoints.lastOrNull()?.totalTitles == 0) 10 else 11
    for (i in startIdx downTo 0) {
        if (monthlyPoints[i].totalTitles > 0) streak++ else break
    }

    val topGenre = scopedItems
        .flatMap { item -> item.genres.map { it.trim() }.filter { it.isNotEmpty() }.distinct() }
        .groupingBy { it }
        .eachCount()
        .maxByOrNull { it.value }
        ?.key

    val completionRatePercent = if (allItems.isNotEmpty()) {
        val watched = allItems.count { it.bucket == MediaBucket.WATCHED.value }
        ((watched.toFloat() / allItems.size.toFloat()) * 100f).roundToInt().coerceIn(0, 100)
    } else {
        0
    }

    return ViewingHabitsSummary(
        monthlyPoints = monthlyPoints,
        avgTitlesPerMonth = avgTitles,
        avgHoursPerMonth = avgHours,
        peakMonthLabel = peakPoint?.fullLabel,
        peakMonthTitles = peakPoint?.totalTitles ?: 0,
        peakMonthHours = peakPoint?.watchHours ?: 0f,
        topGenre = topGenre,
        completionRatePercent = completionRatePercent,
        activeStreakMonths = streak,
        monthsWithActivity = monthsWithActivity
    )
}

@Composable
fun ViewingHabitsStrip(
    summary: ViewingHabitsSummary,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("viewing_habits_strip"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Insights,
                contentDescription = null,
                tint = VaultIndigoSoft,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = "Viewing Habits",
                style = MaterialTheme.typography.titleMedium,
                color = VaultTextPrimary
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            HabitTile(
                label = "Avg / Month",
                value = String.format(Locale.US, "%.1f", summary.avgTitlesPerMonth),
                caption = String.format(Locale.US, "%.1fh/mo • 12m", summary.avgHoursPerMonth),
                accent = VaultIndigoSoft,
                icon = Icons.AutoMirrored.Filled.TrendingUp,
                modifier = Modifier.weight(1f)
            )
            HabitTile(
                label = "Peak Month",
                value = summary.peakMonthLabel ?: "—",
                caption = if (summary.peakMonthTitles > 0) {
                    "${summary.peakMonthTitles} titles • ${String.format(Locale.US, "%.1fh", summary.peakMonthHours)}"
                } else {
                    "No activity yet"
                },
                accent = VaultAmber,
                icon = Icons.Filled.CalendarMonth,
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            HabitTile(
                label = "Top Genre",
                value = summary.topGenre ?: "Untagged",
                caption = "${summary.completionRatePercent}% vault completed",
                accent = VaultCrimson,
                icon = Icons.Filled.Schedule,
                modifier = Modifier.weight(1f)
            )
            HabitTile(
                label = "Active Streak",
                value = "${summary.activeStreakMonths} mo",
                caption = "${summary.monthsWithActivity}/12 active months",
                accent = VaultEmerald,
                icon = Icons.Filled.LocalFireDepartment,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun HabitTile(
    label: String,
    value: String,
    caption: String,
    accent: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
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
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = VaultTextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = VaultTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = caption,
                style = MaterialTheme.typography.labelSmall,
                color = VaultTextSecondary,
                fontFamily = JetBrainsMonoFontFamily,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun MonthlyWatchRateCard(
    summary: ViewingHabitsSummary,
    modifier: Modifier = Modifier
) {
    var selectedMetric by remember { mutableStateOf(WatchRateMetric.TITLES) }
    var selectedIndex by remember(selectedMetric, summary) { mutableStateOf<Int?>(null) }
    var animReady by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { animReady = true }

    val animProgress by animateFloatAsState(
        targetValue = if (animReady) 1f else 0f,
        animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing),
        label = "monthlyChartAnim"
    )

    val points = summary.monthlyPoints
    val values = remember(points, selectedMetric) {
        points.map { pt ->
            when (selectedMetric) {
                WatchRateMetric.TITLES -> pt.totalTitles.toFloat()
                WatchRateMetric.HOURS -> pt.watchHours
            }
        }
    }
    val rawMax = values.maxOrNull() ?: 0f
    val chartMax = remember(rawMax, selectedMetric) {
        if (rawMax <= 0f) {
            if (selectedMetric == WatchRateMetric.TITLES) 4f else 4f
        } else {
            val padded = rawMax * 1.18f
            if (selectedMetric == WatchRateMetric.TITLES) {
                ceil(padded).coerceAtLeast(2f)
            } else {
                ceil(padded).coerceAtLeast(2f)
            }
        }
    }

    val barTopColor = if (selectedMetric == WatchRateMetric.TITLES) VaultCrimson else VaultAmber
    val barBottomColor = if (selectedMetric == WatchRateMetric.TITLES) VaultIndigo else VaultEmerald
    val trendLineColor = if (selectedMetric == WatchRateMetric.TITLES) VaultIndigoSoft else VaultAmber
    val labelTextColor = VaultTextMuted
    val gridColor = VaultTextMuted.copy(alpha = 0.2f)
    val selectedBarOutline = VaultTextPrimary
    val surfaceBgColor = VaultSurface

    GlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("monthly_watch_rate_card"),
        shape = RoundedCornerShape(18.dp),
        elevated = true
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header + Metric Toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = "Monthly Watch Rate",
                        style = MaterialTheme.typography.titleMedium,
                        color = VaultTextPrimary
                    )
                    Text(
                        text = "Rolling 12 months • tap any bar",
                        style = MaterialTheme.typography.bodySmall,
                        color = VaultTextSecondary
                    )
                }

                // Metric Segmented Toggle (48dp touch targets)
                GlassSurface(
                    shape = RoundedCornerShape(12.dp),
                    tintColor = VaultSurface.copy(alpha = 0.7f)
                ) {
                    Row(
                        modifier = Modifier.padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        WatchRateMetric.entries.forEach { metric ->
                            val isSelected = selectedMetric == metric
                            GlassSurface(
                                onClick = { selectedMetric = metric },
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("watch_rate_metric_${metric.name.lowercase(Locale.US)}"),
                                shape = RoundedCornerShape(9.dp),
                                tintColor = if (isSelected) {
                                    if (metric == WatchRateMetric.TITLES) VaultCrimson else VaultAmber
                                } else null
                            ) {
                                Box(
                                    modifier = Modifier
                                        .height(48.dp)
                                        .padding(horizontal = 12.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = metric.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSelected) {
                                            if (metric == WatchRateMetric.HOURS) VaultSurface else VaultTextPrimary
                                        } else {
                                            VaultTextSecondary
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (summary.monthsWithActivity == 0) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(VaultSurface.copy(alpha = 0.45f))
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Complete or log movies and shows to populate your 12-month watch rate trend.",
                        style = MaterialTheme.typography.bodySmall,
                        color = VaultTextSecondary
                    )
                }
            } else {
                // Interactive Native Compose Bar + Trend Line Chart
                val tickPaint = remember(labelTextColor) {
                    android.graphics.Paint().apply {
                        isAntiAlias = true
                        color = labelTextColor.toArgb()
                        textSize = 24f
                        textAlign = android.graphics.Paint.Align.CENTER
                    }
                }
                val yTickPaint = remember(labelTextColor) {
                    android.graphics.Paint().apply {
                        isAntiAlias = true
                        color = labelTextColor.toArgb()
                        textSize = 23f
                        textAlign = android.graphics.Paint.Align.RIGHT
                    }
                }

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp)
                        .pointerInput(points) {
                            detectTapGestures { offset ->
                                val leftPad = 34.dp.toPx()
                                val rightPad = 8.dp.toPx()
                                val chartWidth = (size.width - leftPad - rightPad).coerceAtLeast(1f)
                                if (offset.x >= leftPad && offset.x <= size.width - rightPad && points.isNotEmpty()) {
                                    val slotW = chartWidth / points.size
                                    val idx = ((offset.x - leftPad) / slotW).toInt().coerceIn(0, points.lastIndex)
                                    selectedIndex = if (selectedIndex == idx) null else idx
                                }
                            }
                        }
                        .testTag("monthly_watch_rate_canvas")
                ) {
                    val leftPad = 34.dp.toPx()
                    val rightPad = 8.dp.toPx()
                    val topPad = 14.dp.toPx()
                    val bottomPad = 24.dp.toPx()
                    val chartWidth = (size.width - leftPad - rightPad).coerceAtLeast(1f)
                    val chartHeight = (size.height - topPad - bottomPad).coerceAtLeast(1f)
                    val baseY = topPad + chartHeight

                    // Grid lines & Y-axis labels
                    val steps = 4
                    for (s in 0..steps) {
                        val frac = s.toFloat() / steps.toFloat()
                        val y = baseY - frac * chartHeight
                        drawLine(
                            color = gridColor,
                            start = Offset(leftPad, y),
                            end = Offset(size.width - rightPad, y),
                            strokeWidth = if (s == 0) 1.5.dp.toPx() else 0.8.dp.toPx()
                        )
                        val tickVal = chartMax * frac
                        val tickLabel = if (selectedMetric == WatchRateMetric.TITLES) {
                            tickVal.roundToInt().toString()
                        } else {
                            "${tickVal.roundToInt()}h"
                        }
                        drawContext.canvas.nativeCanvas.drawText(
                            tickLabel,
                            leftPad - 8.dp.toPx(),
                            y + 7f,
                            yTickPaint
                        )
                    }

                    val slotW = chartWidth / points.size.coerceAtLeast(1)
                    val barW = (slotW * 0.56f).coerceIn(6.dp.toPx(), 20.dp.toPx())
                    val trendPts = mutableListOf<Offset>()

                    points.forEachIndexed { idx, pt ->
                        val rawVal = values[idx]
                        val ratio = (rawVal / chartMax).coerceIn(0f, 1f) * animProgress
                        val barH = (ratio * chartHeight)
                        val cx = leftPad + slotW * idx + slotW / 2f
                        val barTop = baseY - barH
                        trendPts.add(Offset(cx, barTop))

                        val isSelected = selectedIndex == idx
                        if (isSelected) {
                            drawLine(
                                color = selectedBarOutline.copy(alpha = 0.25f),
                                start = Offset(cx, topPad),
                                end = Offset(cx, baseY),
                                strokeWidth = slotW * 0.82f
                            )
                        }

                        if (barH > 1.dp.toPx()) {
                            drawRoundRect(
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        if (isSelected) barTopColor else barTopColor.copy(alpha = 0.85f),
                                        if (isSelected) barBottomColor else barBottomColor.copy(alpha = 0.5f)
                                    ),
                                    startY = barTop,
                                    endY = baseY
                                ),
                                topLeft = Offset(cx - barW / 2f, barTop),
                                size = Size(barW, barH),
                                cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
                            )
                        }

                        if (isSelected) {
                            drawRoundRect(
                                color = selectedBarOutline,
                                topLeft = Offset(cx - barW / 2f, barTop.coerceAtMost(baseY - 4.dp.toPx())),
                                size = Size(barW, barH.coerceAtLeast(4.dp.toPx())),
                                cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx()),
                                style = Stroke(width = 1.5.dp.toPx())
                            )
                        }

                        // Show every other label on narrow canvases; highlight current/selected
                        if (idx % 2 == 1 || isSelected || pt.isCurrentMonth) {
                            tickPaint.color = if (isSelected || pt.isCurrentMonth) {
                                selectedBarOutline.toArgb()
                            } else {
                                labelTextColor.toArgb()
                            }
                            drawContext.canvas.nativeCanvas.drawText(
                                pt.shortLabel,
                                cx,
                                size.height - 6.dp.toPx(),
                                tickPaint
                            )
                        }
                    }

                    // Smooth cubic Bezier trendline overlay
                    if (trendPts.size >= 2) {
                        val path = Path().apply {
                            moveTo(trendPts.first().x, trendPts.first().y)
                            for (i in 0 until trendPts.lastIndex) {
                                val p0 = trendPts[i]
                                val p1 = trendPts[i + 1]
                                val midX = (p0.x + p1.x) / 2f
                                cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
                            }
                        }
                        drawPath(
                            path = path,
                            color = trendLineColor.copy(alpha = 0.85f),
                            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }

                    trendPts.forEachIndexed { idx, pt ->
                        val isSelected = selectedIndex == idx
                        if (values[idx] > 0f || isSelected) {
                            drawCircle(
                                color = surfaceBgColor,
                                radius = if (isSelected) 5.5.dp.toPx() else 3.5.dp.toPx(),
                                center = pt
                            )
                            drawCircle(
                                color = if (isSelected) selectedBarOutline else trendLineColor,
                                radius = if (isSelected) 3.8.dp.toPx() else 2.2.dp.toPx(),
                                center = pt
                            )
                        }
                    }
                }

                // Selected Month Callout Strip
                val activePoint = selectedIndex?.let { points.getOrNull(it) }
                AnimatedVisibility(
                    visible = activePoint != null,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    activePoint?.let { pt ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(VaultSurfaceElevated.copy(alpha = 0.78f))
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                                .testTag("monthly_chart_callout"),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(barTopColor)
                                )
                                Column {
                                    Text(
                                        text = pt.fullLabel,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = VaultTextPrimary
                                    )
                                    Text(
                                        text = "${pt.movieCount} movies • ${pt.tvCount} TV shows",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = VaultTextSecondary
                                    )
                                }
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "${pt.totalTitles} title${if (pt.totalTitles == 1) "" else "s"}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = VaultTextPrimary
                                )
                                Text(
                                    text = WrappedCardSharer.formatWatchDuration(pt.watchMinutes),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VaultAmber,
                                    fontFamily = JetBrainsMonoFontFamily
                                )
                            }
                        }
                    }
                }

                if (summary.monthsWithActivity == 1 && activePoint == null) {
                    Text(
                        text = "Tip: as you log more titles across months, your trendline fills in automatically.",
                        style = MaterialTheme.typography.labelSmall,
                        color = VaultTextMuted
                    )
                }
            }
        }
    }
}
