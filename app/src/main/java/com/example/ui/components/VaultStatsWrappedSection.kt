package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.backup.WrappedCardTheme
import com.example.data.backup.WrappedSummaryData
import com.example.ui.theme.VaultAmber
import com.example.ui.theme.VaultBackground
import com.example.ui.theme.VaultCrimson
import com.example.ui.theme.VaultEmerald
import com.example.ui.theme.VaultIndigo
import com.example.ui.theme.VaultIndigoSoft
import com.example.ui.theme.VaultSurfaceElevated
import com.example.ui.theme.VaultTextPrimary
import androidx.compose.ui.res.stringResource
import com.example.R
import com.example.ui.theme.VaultTextSecondary

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun YearlyRecapSection(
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
                        Text(stringResource(R.string.wrapped_preview), color = VaultTextPrimary)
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
                        Text(stringResource(R.string.wrapped_share_card))
                    }
                }

                TextButton(
                    onClick = onShareText,
                    modifier = Modifier
                        .align(Alignment.End)
                        .height(48.dp)
                        .testTag("share_wrapped_text_button")
                ) {
                    Text(stringResource(R.string.wrapped_share_plain_text), color = VaultIndigoSoft)
                }
            }
        }
    }
}

@Composable
internal fun WrappedPreviewDialog(
    summary: WrappedSummaryData,
    onShareImage: () -> Unit,
    onShareText: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = frostedDialogContainerColor(),
        title = {
            Text(stringResource(R.string.wrapped_dialog_title, summary.year), color = VaultTextPrimary)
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
                Text(stringResource(R.string.wrapped_share_image))
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(
                    onClick = onShareText,
                    modifier = Modifier.testTag("wrapped_dialog_share_text")
                ) {
                    Text(stringResource(R.string.wrapped_share_text), color = VaultIndigoSoft)
                }
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.common_close), color = VaultTextSecondary)
                }
            }
        }
    )
}
