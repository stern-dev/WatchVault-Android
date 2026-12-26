package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.backup.WrappedAnalytics
import com.example.data.backup.WrappedCardSharer
import com.example.data.backup.WrappedCardTheme
import com.example.model.MediaItem
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.VaultTextPrimary
import androidx.compose.ui.res.stringResource
import com.example.R
import com.example.ui.theme.VaultTextSecondary
import kotlinx.coroutines.delay

private const val TOTAL_WRAPPED_SLIDES = 7
private const val SLIDE_AUTO_ADVANCE_MS = 6_000L

@Composable
fun YearlyWrappedStoryDialog(
    items: List<MediaItem>,
    initialYear: Int,
    selectedTheme: WrappedCardTheme,
    onSelectTheme: (WrappedCardTheme) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val availableYears = remember(items) { WrappedCardSharer.availableYears(items) }
    var selectedYear by remember(initialYear) { mutableIntStateOf(initialYear) }
    var currentSlide by remember { mutableIntStateOf(0) }
    var isHoldingPause by remember { mutableStateOf(false) }
    var isUserPaused by remember { mutableStateOf(false) }
    var slideProgress by remember(currentSlide, selectedYear) { mutableFloatStateOf(0f) }

    val report = remember(items, selectedYear) {
        WrappedAnalytics.buildRichReportForYear(items, selectedYear)
    }

    val isLastSlide = currentSlide == TOTAL_WRAPPED_SLIDES - 1
    val effectivelyPaused = isHoldingPause || isUserPaused || isLastSlide

    LaunchedEffect(currentSlide, selectedYear, effectivelyPaused) {
        if (effectivelyPaused) return@LaunchedEffect
        val tickMs = 50L
        while (slideProgress < 1f) {
            delay(tickMs)
            slideProgress = (slideProgress + tickMs.toFloat() / SLIDE_AUTO_ADVANCE_MS.toFloat()).coerceAtMost(1f)
        }
        if (currentSlide < TOTAL_WRAPPED_SLIDES - 1) {
            currentSlide++
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.linearGradient(
                        listOf(
                            Color(selectedTheme.bgTop),
                            Color(selectedTheme.bgMid),
                            Color(selectedTheme.bgBottom)
                        )
                    )
                )
                .drawBehind {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(selectedTheme.glowPrimary), Color.Transparent),
                            center = Offset(size.width * 0.2f, size.height * 0.16f),
                            radius = size.width * 0.85f
                        ),
                        radius = size.width * 0.85f,
                        center = Offset(size.width * 0.2f, size.height * 0.16f)
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(selectedTheme.glowSecondary), Color.Transparent),
                            center = Offset(size.width * 0.85f, size.height * 0.78f),
                            radius = size.width * 0.9f
                        ),
                        radius = size.width * 0.9f,
                        center = Offset(size.width * 0.85f, size.height * 0.78f)
                    )
                }
                .pointerInput(currentSlide) {
                    var dragAccum = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { dragAccum = 0f },
                        onHorizontalDrag = { _, delta -> dragAccum += delta },
                        onDragEnd = {
                            if (dragAccum < -90f && currentSlide < TOTAL_WRAPPED_SLIDES - 1) {
                                currentSlide++
                            } else if (dragAccum > 90f && currentSlide > 0) {
                                currentSlide--
                            }
                        }
                    )
                }
                .testTag("yearly_wrapped_story_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .navigationBarsPadding()
            ) {
                // Segmented Top Progress Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    for (i in 0 until TOTAL_WRAPPED_SLIDES) {
                        val fillFrac = when {
                            i < currentSlide -> 1f
                            i == currentSlide -> if (isLastSlide) 1f else slideProgress
                            else -> 0f
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(3.5.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(Color.White.copy(alpha = 0.22f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(fillFrac)
                                    .height(3.5.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(Color.White)
                            )
                        }
                    }
                }

                // Story Header Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "${selectedYear} Wrapped",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = "${currentSlide + 1}/$TOTAL_WRAPPED_SLIDES",
                            style = MaterialTheme.typography.labelSmall,
                            color = VaultTextSecondary,
                            fontFamily = JetBrainsMonoFontFamily
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (!isLastSlide) {
                            IconButton(
                                onClick = { isUserPaused = !isUserPaused },
                                modifier = Modifier.testTag("wrapped_story_pause_button")
                            ) {
                                Icon(
                                    imageVector = if (isUserPaused) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                                    contentDescription = if (isUserPaused) "Resume story" else "Pause story",
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("wrapped_story_close_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Close Wrapped story",
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }

                // Slide Stage with Tap-to-Advance / Hold-to-Pause overlay on non-interactive slides
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .then(
                            if (!isLastSlide) {
                                Modifier.pointerInput(currentSlide) {
                                    detectTapGestures(
                                        onPress = {
                                            isHoldingPause = true
                                            tryAwaitRelease()
                                            isHoldingPause = false
                                        },
                                        onTap = { offset ->
                                            if (offset.x < size.width * 0.34f) {
                                                if (currentSlide > 0) currentSlide--
                                            } else {
                                                if (currentSlide < TOTAL_WRAPPED_SLIDES - 1) currentSlide++
                                            }
                                        }
                                    )
                                }
                            } else Modifier
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    AnimatedContent(
                        targetState = currentSlide,
                        transitionSpec = {
                            val dir = if (targetState >= initialState) 1 else -1
                            (fadeIn(tween(240)) + slideInHorizontally(tween(240)) { dir * it / 5 }) togetherWith
                                (fadeOut(tween(180)) + slideOutHorizontally(tween(180)) { -dir * it / 5 })
                        },
                        label = "wrappedSlideTransition"
                    ) { slideIdx ->
                        when (slideIdx) {
                            0 -> WrappedSlideReveal(report = report, theme = selectedTheme)
                            1 -> WrappedSlideWatchTime(report = report, theme = selectedTheme)
                            2 -> WrappedSlideGenresAndPersona(report = report, theme = selectedTheme)
                            3 -> WrappedSlideTopRated(report = report, theme = selectedTheme)
                            4 -> WrappedSlideMonthlyPace(report = report, theme = selectedTheme)
                            5 -> WrappedSlideYearOverYear(report = report, theme = selectedTheme)
                            else -> WrappedSlideSummaryAndShare(
                                report = report,
                                availableYears = availableYears,
                                selectedYear = selectedYear,
                                selectedTheme = selectedTheme,
                                onSelectYear = { selectedYear = it },
                                onSelectTheme = onSelectTheme,
                                onSharePng = {
                                    WrappedCardSharer.shareWrappedImage(
                                        context = context,
                                        data = report.summary,
                                        theme = selectedTheme,
                                        report = report
                                    )
                                },
                                onShareText = {
                                    WrappedCardSharer.shareWrappedText(
                                        context = context,
                                        data = report.summary,
                                        report = report
                                    )
                                }
                            )
                        }
                    }
                }

                // Bottom Prev / Next Controls
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = { if (currentSlide > 0) currentSlide-- },
                        enabled = currentSlide > 0,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("wrapped_story_prev_button")
                    ) {
                        Text(
                            text = "Back",
                            color = if (currentSlide > 0) Color.White else Color.White.copy(alpha = 0.25f)
                        )
                    }

                    if (!isLastSlide) {
                        Button(
                            onClick = { currentSlide++ },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("wrapped_story_next_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(selectedTheme.badgeBg),
                                contentColor = Color(selectedTheme.badgeText)
                            )
                        ) {
                            Text(
                                text = if (currentSlide == TOTAL_WRAPPED_SLIDES - 2) "See Share Card" else "Next",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    } else {
                        TextButton(
                            onClick = { currentSlide = 0 },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("wrapped_story_replay_button")
                        ) {
                            Text(stringResource(R.string.wrapped_replay), color = Color(selectedTheme.accentSecondary))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun YearlyWrappedRevealPopup(
    year: Int,
    totalHoursFormatted: String,
    titlesCount: Int,
    personaTitle: String,
    theme: WrappedCardTheme,
    onOpenWrapped: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(theme.bgMid),
        title = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(theme.badgeBg)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        tint = Color(theme.badgeText),
                        modifier = Modifier.size(26.dp)
                    )
                }
                Text(
                    text = "Your $year Wrapped is Ready!",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = VaultTextPrimary,
                    textAlign = TextAlign.Center
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "You logged $totalHoursFormatted across $titlesCount title${if (titlesCount == 1) "" else "s"} — earning the \"$personaTitle\" badge.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = VaultTextSecondary,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Watch your 7-slide recap story and export a themed card to share.",
                    style = MaterialTheme.typography.bodySmall,
                    color = VaultTextSecondary,
                    textAlign = TextAlign.Center
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onOpenWrapped,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("auto_wrapped_open_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(theme.badgeBg),
                    contentColor = Color(theme.badgeText)
                )
            ) {
                Text(stringResource(R.string.wrapped_play))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("auto_wrapped_later_button")
            ) {
                Text(stringResource(R.string.wrapped_maybe_later), color = VaultTextSecondary)
            }
        }
    )
}
