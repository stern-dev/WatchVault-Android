package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.MediaItem
import com.example.ui.theme.VaultAmber
import com.example.ui.theme.VaultCrimson
import com.example.ui.theme.VaultEmerald
import com.example.ui.theme.VaultGlassSpecularStart
import com.example.ui.theme.VaultTextMuted
import com.example.ui.theme.VaultTextPrimary
import com.example.ui.theme.VaultTextSecondary

@Composable
fun QuickRateDialog(
    item: MediaItem,
    onSave: (rating: Int, note: String) -> Unit,
    onSkip: () -> Unit
) {
    var selectedRating by remember(item.id) { mutableIntStateOf(item.personalRating.coerceIn(0, 5)) }
    var noteText by remember(item.id) { mutableStateOf(item.personalReview) }

    val ratingCaption = stringResource(
        when (selectedRating) {
            1 -> R.string.quick_rate_caption_1
            2 -> R.string.quick_rate_caption_2
            3 -> R.string.quick_rate_caption_3
            4 -> R.string.quick_rate_caption_4
            5 -> R.string.quick_rate_caption_5
            else -> R.string.quick_rate_caption_0
        }
    )

    AlertDialog(
        onDismissRequest = onSkip,
        containerColor = frostedDialogContainerColor(),
        modifier = Modifier.testTag("quick_rate_dialog"),
        title = {
            Text(
                text = stringResource(R.string.quick_rate_title),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = VaultTextPrimary
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PosterThumbnail(
                        posterUrl = item.posterUrl(),
                        category = item.categoryEnum(),
                        title = item.title,
                        modifier = Modifier
                            .width(44.dp)
                            .height(66.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = VaultTextPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = stringResource(R.string.quick_rate_moved_subtitle),
                            style = MaterialTheme.typography.labelSmall,
                            color = VaultEmerald
                        )
                    }
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        for (star in 1..5) {
                            val isFilled = star <= selectedRating
                            IconButton(
                                onClick = { selectedRating = star },
                                modifier = Modifier.testTag("quick_rate_star_$star")
                            ) {
                                Icon(
                                    imageVector = if (isFilled) Icons.Filled.Star else Icons.Outlined.StarOutline,
                                    contentDescription = pluralStringResource(
                                        R.plurals.quick_rate_star_cd,
                                        star,
                                        star
                                    ),
                                    tint = if (isFilled) VaultAmber else VaultTextMuted,
                                    modifier = Modifier.size(34.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = ratingCaption,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selectedRating > 0) VaultAmber else VaultTextSecondary
                    )
                }

                OutlinedTextField(
                    value = noteText,
                    onValueChange = { if (it.length <= 300) noteText = it },
                    label = { Text(stringResource(R.string.quick_rate_note_label)) },
                    placeholder = { Text(stringResource(R.string.quick_rate_note_placeholder)) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = VaultCrimson,
                        unfocusedBorderColor = VaultGlassSpecularStart.copy(alpha = 0.25f),
                        focusedTextColor = VaultTextPrimary,
                        unfocusedTextColor = VaultTextPrimary,
                        focusedLabelColor = VaultCrimson,
                        unfocusedLabelColor = VaultTextSecondary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("quick_rate_note_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(selectedRating, noteText.trim()) },
                enabled = selectedRating > 0 || noteText.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = VaultCrimson,
                    contentColor = VaultTextPrimary
                ),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("quick_rate_save_button")
            ) {
                Text(stringResource(R.string.quick_rate_save))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onSkip,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("quick_rate_skip_button")
            ) {
                Text(stringResource(R.string.common_skip), color = VaultTextSecondary)
            }
        }
    )
}
