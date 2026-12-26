package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.CombinedSyncBadgeState
import com.example.ui.CombinedSyncStatus
import com.example.ui.components.GlassSurface
import com.example.ui.components.frostedBarBrush
import com.example.ui.components.glassSpecularBorder
import com.example.ui.theme.VaultAmber
import com.example.ui.theme.VaultBackground
import com.example.ui.theme.VaultCrimson
import com.example.ui.theme.VaultEmerald
import com.example.ui.theme.VaultIndigo
import com.example.ui.theme.VaultIndigoSoft
import com.example.ui.theme.VaultTextMuted
import com.example.ui.theme.VaultTextPrimary
import com.example.ui.theme.VaultTextSecondary

@Composable
internal fun HomeTopChrome(
    totalTrackedCount: Int,
    watchedCount: Int,
    waitingUpdateCount: Int,
    showWaitingBanner: Boolean,
    combinedSyncState: CombinedSyncBadgeState,
    onOpenTools: () -> Unit,
    onTapSync: () -> Unit,
    onLongPressSyncSettings: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenWaitingTab: () -> Unit,
    isCompact: Boolean = false
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(frostedBarBrush(topAlpha = 0.78f, bottomAlpha = 0.42f))
            .statusBarsPadding()
            .padding(
                horizontal = if (isCompact) 12.dp else 16.dp,
                vertical = if (isCompact) 6.dp else 10.dp
            )
            .testTag(if (isCompact) "home_top_chrome_compact" else "home_top_chrome_standard"),
        verticalArrangement = Arrangement.spacedBy(if (isCompact) 6.dp else 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (isCompact) 8.dp else 10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(if (isCompact) 30.dp else 34.dp)
                        .clip(RoundedCornerShape(if (isCompact) 9.dp else 10.dp))
                        .background(Brush.linearGradient(listOf(VaultCrimson, VaultIndigo))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = null,
                        tint = VaultTextPrimary,
                        modifier = Modifier.size(if (isCompact) 18.dp else 20.dp)
                    )
                }
                Column {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = if (isCompact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.headlineSmall,
                        color = VaultTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!isCompact) {
                        Text(
                            text = stringResource(R.string.toolbar_subtitle_counts, totalTrackedCount, watchedCount),
                            style = MaterialTheme.typography.labelSmall,
                            color = VaultTextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                if (isCompact) {
                    IconButton(
                        onClick = onOpenSearch,
                        modifier = Modifier.testTag("compact_search_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = stringResource(R.string.toolbar_compact_search_cd),
                            tint = VaultCrimson
                        )
                    }
                }
                IconButton(
                    onClick = onOpenTools,
                    modifier = Modifier.testTag("tools_menu_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.GridView,
                        contentDescription = stringResource(R.string.toolbar_open_tools),
                        tint = VaultIndigoSoft
                    )
                }
                SyncCloudActionButton(
                    badgeState = combinedSyncState,
                    onTapSync = onTapSync,
                    onLongPressOpenSettings = onLongPressSyncSettings,
                    modifier = Modifier.testTag("cloud_backup_top_button")
                )
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.testTag("settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Settings,
                        contentDescription = stringResource(R.string.toolbar_open_settings),
                        tint = VaultTextPrimary
                    )
                }
            }
        }

        if (!isCompact) {
            GlassSurface(
                onClick = onOpenSearch,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("search_bar_trigger"),
                shape = RoundedCornerShape(14.dp),
                elevated = true
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = stringResource(R.string.toolbar_search_cd),
                        tint = VaultCrimson,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = stringResource(R.string.toolbar_search_placeholder),
                        style = MaterialTheme.typography.bodyMedium,
                        color = VaultTextSecondary
                    )
                }
            }
        }

        if (showWaitingBanner) {
            GlassSurface(
                onClick = onOpenWaitingTab,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("new_release_alert_banner"),
                shape = RoundedCornerShape(10.dp),
                tintColor = VaultIndigo,
                borderOverride = glassSpecularBorder(
                    width = 1.dp,
                    accentGlow = VaultIndigoSoft.copy(alpha = 0.72f)
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        tint = VaultIndigoSoft,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = pluralStringResource(
                            R.plurals.banner_new_releases,
                            waitingUpdateCount,
                            waitingUpdateCount
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = VaultIndigoSoft
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun SyncCloudActionButton(
    badgeState: CombinedSyncBadgeState,
    onTapSync: () -> Unit,
    onLongPressOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val targetIconTint = when (badgeState.status) {
        CombinedSyncStatus.SYNCING -> VaultIndigoSoft
        CombinedSyncStatus.ERROR -> VaultAmber
        CombinedSyncStatus.OFFLINE_CACHED -> VaultAmber.copy(alpha = 0.78f)
        CombinedSyncStatus.SYNCED -> VaultEmerald
        CombinedSyncStatus.FIRESTORE_ONLY -> VaultTextSecondary
    }
    val iconTint by animateColorAsState(targetIconTint, label = "syncIconTint")

    val targetDotColor = when (badgeState.status) {
        CombinedSyncStatus.SYNCING -> VaultIndigoSoft
        CombinedSyncStatus.ERROR -> VaultAmber
        CombinedSyncStatus.OFFLINE_CACHED -> VaultAmber.copy(alpha = 0.85f)
        CombinedSyncStatus.SYNCED -> VaultEmerald
        CombinedSyncStatus.FIRESTORE_ONLY -> VaultIndigoSoft
    }
    val dotColor by animateColorAsState(targetDotColor, label = "syncDotColor")

    val iconVector = when (badgeState.status) {
        CombinedSyncStatus.ERROR, CombinedSyncStatus.OFFLINE_CACHED -> Icons.Filled.CloudOff
        CombinedSyncStatus.SYNCING, CombinedSyncStatus.SYNCED, CombinedSyncStatus.FIRESTORE_ONLY -> Icons.Filled.CloudDone
    }

    Box(
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .semantics { contentDescription = badgeState.contentDescription }
            .combinedClickable(
                role = Role.Button,
                onClick = onTapSync,
                onLongClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongPressOpenSettings()
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        if (badgeState.status == CombinedSyncStatus.SYNCING) {
            CircularProgressIndicator(
                modifier = Modifier
                    .size(32.dp)
                    .testTag("toolbar_sync_spinner"),
                color = VaultIndigoSoft,
                trackColor = VaultIndigoSoft.copy(alpha = 0.2f),
                strokeWidth = 2.dp
            )
        }
        Icon(
            imageVector = iconVector,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(if (badgeState.status == CombinedSyncStatus.SYNCING) 18.dp else 22.dp)
        )
        if (badgeState.status != CombinedSyncStatus.SYNCING) {
            Box(
                modifier = Modifier
                    .padding(top = 10.dp, end = 9.dp)
                    .size(9.dp)
                    .align(Alignment.TopEnd)
                    .clip(CircleShape)
                    .background(dotColor)
                    .border(1.5.dp, VaultBackground, CircleShape)
            )
        }
    }
}
