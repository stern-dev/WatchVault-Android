package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.backup.WrappedCardSharer
import com.example.model.MediaBucket
import com.example.model.MediaItem
import com.example.ui.theme.VaultAmber
import com.example.ui.theme.VaultCrimson
import com.example.ui.theme.VaultEmerald
import com.example.ui.theme.VaultIndigoSoft
import com.example.ui.theme.VaultSurfaceElevated
import com.example.ui.theme.VaultTextMuted
import com.example.ui.theme.VaultTextPrimary
import com.example.ui.theme.VaultTextSecondary
import java.util.Calendar
import kotlin.math.roundToInt

enum class GoalPaceStatus(val labelResId: Int) {
    COMPLETE(R.string.goals_status_complete),
    AHEAD(R.string.goals_status_ahead),
    ON_TRACK(R.string.goals_status_on_track),
    BEHIND(R.string.goals_status_behind)
}

data class YearlyGoalMetric(
    val completed: Int,
    val target: Int,
    val fraction: Float,
    val percent: Int,
    val paceStatus: GoalPaceStatus?
)

data class YearlyGoalsProgress(
    val year: Int,
    val movies: YearlyGoalMetric,
    val series: YearlyGoalMetric
) {
    val hasAnyGoal: Boolean
        get() = movies.target > 0 || series.target > 0
}

/**
 * Pure helper computing movie & series completion against annual targets, plus pace status
 * relative to elapsed days in [year] (or end-of-year comparison for past years).
 */
fun computeYearlyGoalsProgress(
    items: List<MediaItem>,
    year: Int,
    movieGoal: Int,
    seriesGoal: Int,
    todayCalendar: Calendar = Calendar.getInstance()
): YearlyGoalsProgress {
    val watchedInYear = items.filter { item ->
        item.bucket == MediaBucket.WATCHED.value &&
            WrappedCardSharer.extractItemYear(item) == year
    }
    val moviesCompleted = watchedInYear.count { it.mediaType == "movie" }
    val seriesCompleted = watchedInYear.count { it.mediaType == "tv" }

    val currentYear = todayCalendar.get(Calendar.YEAR)
    val expectedYearFraction = when {
        year < currentYear -> 1f
        year > currentYear -> 0f
        else -> {
            val day = todayCalendar.get(Calendar.DAY_OF_YEAR).coerceAtLeast(1)
            val maxDays = todayCalendar.getActualMaximum(Calendar.DAY_OF_YEAR).coerceAtLeast(365)
            (day.toFloat() / maxDays.toFloat()).coerceIn(0f, 1f)
        }
    }

    fun buildMetric(completed: Int, target: Int): YearlyGoalMetric {
        if (target <= 0) {
            return YearlyGoalMetric(
                completed = completed,
                target = 0,
                fraction = 0f,
                percent = 0,
                paceStatus = null
            )
        }
        val rawFraction = completed.toFloat() / target.toFloat()
        val clamped = rawFraction.coerceIn(0f, 1f)
        val pct = (rawFraction * 100f).roundToInt().coerceAtMost(999)
        val pace = when {
            completed >= target -> GoalPaceStatus.COMPLETE
            expectedYearFraction <= 0f -> GoalPaceStatus.ON_TRACK
            rawFraction >= expectedYearFraction + 0.08f -> GoalPaceStatus.AHEAD
            rawFraction >= expectedYearFraction - 0.12f -> GoalPaceStatus.ON_TRACK
            else -> GoalPaceStatus.BEHIND
        }
        return YearlyGoalMetric(
            completed = completed,
            target = target,
            fraction = clamped,
            percent = pct,
            paceStatus = pace
        )
    }

    return YearlyGoalsProgress(
        year = year,
        movies = buildMetric(moviesCompleted, movieGoal.coerceAtLeast(0)),
        series = buildMetric(seriesCompleted, seriesGoal.coerceAtLeast(0))
    )
}

@Composable
fun YearlyWatchGoalsCard(
    progress: YearlyGoalsProgress,
    onEditGoals: () -> Unit,
    modifier: Modifier = Modifier
) {
    GlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("yearly_watch_goals_card"),
        shape = RoundedCornerShape(16.dp),
        elevated = true,
        borderOverride = if (progress.hasAnyGoal) {
            glassSpecularBorder(width = 1.dp, accentGlow = VaultEmerald.copy(alpha = 0.45f))
        } else null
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Flag,
                        contentDescription = null,
                        tint = VaultEmerald,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = stringResource(R.string.goals_section_title, progress.year),
                            style = MaterialTheme.typography.titleMedium,
                            color = VaultTextPrimary
                        )
                        Text(
                            text = stringResource(R.string.goals_section_subtitle),
                            style = MaterialTheme.typography.labelSmall,
                            color = VaultTextSecondary
                        )
                    }
                }
                OutlinedButton(
                    onClick = onEditGoals,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("edit_watch_goals_button"),
                    shape = RoundedCornerShape(12.dp),
                    border = glassSpecularBorder()
                ) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = null,
                        tint = VaultIndigoSoft,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(
                            if (progress.hasAnyGoal) R.string.goals_edit_button else R.string.goals_set_button
                        ),
                        color = VaultTextPrimary
                    )
                }
            }

            if (!progress.hasAnyGoal) {
                Text(
                    text = stringResource(R.string.goals_empty_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = VaultTextMuted
                )
            } else {
                if (progress.movies.target > 0) {
                    GoalProgressRow(
                        icon = Icons.Filled.Movie,
                        label = stringResource(R.string.goals_movies_label),
                        metric = progress.movies,
                        accent = VaultEmerald,
                        testTagPrefix = "goal_movies"
                    )
                }
                if (progress.series.target > 0) {
                    GoalProgressRow(
                        icon = Icons.Filled.Tv,
                        label = stringResource(R.string.goals_series_label),
                        metric = progress.series,
                        accent = VaultCrimson,
                        testTagPrefix = "goal_series"
                    )
                }
            }
        }
    }
}

@Composable
private fun GoalProgressRow(
    icon: ImageVector,
    label: String,
    metric: YearlyGoalMetric,
    accent: Color,
    testTagPrefix: String
) {
    val animatedFraction by animateFloatAsState(
        targetValue = metric.fraction,
        animationSpec = tween(durationMillis = 600, easing = FastOutSlowInEasing),
        label = "${testTagPrefix}_progress"
    )
    val paceColor = when (metric.paceStatus) {
        GoalPaceStatus.COMPLETE, GoalPaceStatus.AHEAD -> VaultEmerald
        GoalPaceStatus.ON_TRACK -> VaultIndigoSoft
        GoalPaceStatus.BEHIND -> VaultAmber
        null -> VaultTextMuted
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("${testTagPrefix}_row"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleSmall,
                    color = VaultTextPrimary
                )
            }
            Text(
                text = "${stringResource(R.string.goals_progress_fraction, metric.completed, metric.target)} • ${stringResource(R.string.goals_progress_percent, metric.percent)}",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = accent
            )
        }

        LinearProgressIndicator(
            progress = { animatedFraction },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(6.dp)),
            color = accent,
            trackColor = VaultSurfaceElevated
        )

        if (metric.paceStatus != null) {
            Text(
                text = stringResource(metric.paceStatus.labelResId),
                style = MaterialTheme.typography.labelSmall,
                color = paceColor,
                modifier = Modifier.testTag("${testTagPrefix}_pace_label")
            )
        }
    }
}

@Composable
fun EditWatchGoalsDialog(
    year: Int,
    initialMovieGoal: Int,
    initialSeriesGoal: Int,
    onDismiss: () -> Unit,
    onSave: (movieGoal: Int, seriesGoal: Int) -> Unit
) {
    var movieText by remember(year, initialMovieGoal) {
        mutableStateOf(if (initialMovieGoal > 0) initialMovieGoal.toString() else "")
    }
    var seriesText by remember(year, initialSeriesGoal) {
        mutableStateOf(if (initialSeriesGoal > 0) initialSeriesGoal.toString() else "")
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = frostedDialogContainerColor(),
        title = {
            Column {
                Text(
                    text = stringResource(R.string.goals_dialog_title, year),
                    color = VaultTextPrimary
                )
                Text(
                    text = stringResource(R.string.goals_dialog_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = VaultTextSecondary
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = movieText,
                    onValueChange = { input ->
                        movieText = input.filter(Char::isDigit).take(4)
                    },
                    label = { Text(stringResource(R.string.goals_dialog_movies_label, year)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("goals_movie_input")
                )
                OutlinedTextField(
                    value = seriesText,
                    onValueChange = { input ->
                        seriesText = input.filter(Char::isDigit).take(4)
                    },
                    label = { Text(stringResource(R.string.goals_dialog_series_label, year)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("goals_series_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val m = movieText.toIntOrNull()?.coerceIn(0, 5000) ?: 0
                    val s = seriesText.toIntOrNull()?.coerceIn(0, 5000) ?: 0
                    onSave(m, s)
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = VaultEmerald,
                    contentColor = VaultTextPrimary
                ),
                modifier = Modifier.testTag("goals_save_button")
            ) {
                Text(stringResource(R.string.goals_dialog_save))
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (initialMovieGoal > 0 || initialSeriesGoal > 0) {
                    TextButton(
                        onClick = { onSave(0, 0) },
                        modifier = Modifier.testTag("goals_clear_button")
                    ) {
                        Text(stringResource(R.string.goals_dialog_clear), color = VaultCrimson)
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.common_cancel), color = VaultTextSecondary)
                }
            }
        }
    )
}
