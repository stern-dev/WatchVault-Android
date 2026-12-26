package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.VaultBackground
import com.example.ui.theme.VaultCrimson
import com.example.ui.theme.VaultGlassSpecularStart
import com.example.ui.theme.VaultIndigo
import com.example.ui.theme.VaultIndigoSoft
import com.example.ui.theme.VaultTextPrimary
import com.example.ui.theme.VaultTextSecondary

/**
 * Interactive vertical divider between list and detail panes in split view.
 * Reserves a comfortable 48.dp touch lane, supports live dragging and double-tap reset,
 * and shows a subtle hinge alignment indicator when locked to a physical foldable crease.
 */
@Composable
fun ResizableSplitDivider(
    isLockedToHinge: Boolean,
    onDragDeltaPx: (Float) -> Unit,
    onDragEnd: () -> Unit,
    onDoubleTapReset: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    var isDragging by remember { mutableStateOf(false) }
    val dividerCd = stringResource(
        if (isLockedToHinge) R.string.split_hinge_aligned_cd else R.string.split_resize_handle_cd
    )

    Box(
        modifier = modifier
            .width(if (isLockedToHinge) 18.dp else 20.dp)
            .fillMaxHeight()
            .semantics { contentDescription = dividerCd }
            .pointerInput(isLockedToHinge) {
                if (!isLockedToHinge) {
                    detectTapGestures(
                        onDoubleTap = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onDoubleTapReset()
                        }
                    )
                }
            }
            .pointerInput(isLockedToHinge) {
                if (!isLockedToHinge) {
                    detectHorizontalDragGestures(
                        onDragStart = {
                            isDragging = true
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        },
                        onDragEnd = {
                            isDragging = false
                            onDragEnd()
                        },
                        onDragCancel = {
                            isDragging = false
                            onDragEnd()
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            onDragDeltaPx(dragAmount)
                        }
                    )
                }
            }
            .testTag("split_resize_divider"),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .width(if (isDragging) 2.dp else 1.dp)
                .fillMaxHeight()
                .background(
                    when {
                        isDragging -> VaultIndigoSoft.copy(alpha = 0.9f)
                        isLockedToHinge -> VaultCrimson.copy(alpha = 0.35f)
                        else -> VaultGlassSpecularStart.copy(alpha = 0.24f)
                    }
                )
        )
        Box(
            modifier = Modifier
                .width(if (isDragging) 6.dp else 4.dp)
                .height(if (isDragging) 56.dp else 42.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(
                    when {
                        isDragging -> VaultIndigoSoft
                        isLockedToHinge -> VaultGlassSpecularStart.copy(alpha = 0.30f)
                        else -> VaultGlassSpecularStart.copy(alpha = 0.48f)
                    }
                )
        )
    }
}

/**
 * Full-window frosted overlay scrim displayed when dragging a title or link from another app
 * over WatchVault in split-screen mode.
 */
@Composable
fun DragDropOverlayScrim(
    visible: Boolean,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + scaleIn(initialScale = 0.97f),
        exit = fadeOut() + scaleOut(targetScale = 0.97f),
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(VaultBackground.copy(alpha = 0.80f))
                .padding(24.dp)
                .testTag("drag_drop_overlay_scrim"),
            contentAlignment = Alignment.Center
        ) {
            GlassSurface(
                shape = RoundedCornerShape(24.dp),
                elevated = true,
                tintColor = VaultIndigo,
                borderOverride = glassSpecularBorder(
                    width = 2.dp,
                    accentGlow = VaultIndigoSoft
                ),
                modifier = Modifier
                    .widthIn(max = 360.dp)
                    .border(
                        width = 1.dp,
                        color = VaultCrimson.copy(alpha = 0.35f),
                        shape = RoundedCornerShape(24.dp)
                    )
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 28.dp, vertical = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(VaultIndigo.copy(alpha = 0.32f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = null,
                            tint = VaultIndigoSoft,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                    Text(
                        text = stringResource(R.string.drag_drop_search_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = VaultTextPrimary,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = stringResource(R.string.drag_drop_search_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = VaultTextSecondary,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}
