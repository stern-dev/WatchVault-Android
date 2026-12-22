package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Celebration
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.VaultAmber
import com.example.ui.theme.VaultCrimson
import com.example.ui.theme.VaultEmerald
import com.example.ui.theme.VaultIndigo
import com.example.ui.theme.VaultIndigoSoft
import com.example.ui.theme.VaultTextMuted
import com.example.ui.theme.VaultTextPrimary
import com.example.ui.theme.VaultTextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VaultToolsSheet(
    totalItemsCount: Int,
    playlistCount: Int,
    currentYear: Int,
    syncStatusSummary: String,
    onOpenAiPicks: () -> Unit,
    onOpenPlaylists: () -> Unit,
    onOpenStats: () -> Unit,
    onOpenWrapped: () -> Unit,
    onOpenCloudBackup: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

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
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
                .testTag("vault_tools_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Vault Tools",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = VaultTextPrimary
                )
                Text(
                    text = "Quick access to smart picks, playlists, habits, and backups.",
                    style = MaterialTheme.typography.bodySmall,
                    color = VaultTextSecondary
                )
            }

            Spacer(modifier = Modifier.height(2.dp))

            VaultToolRow(
                icon = Icons.Filled.AutoAwesome,
                accentColor = VaultCrimson,
                title = "AI Watch Picks",
                subtitle = "Personalized recommendations from your taste profile",
                testTag = "tool_ai_picks",
                onClick = {
                    onDismiss()
                    onOpenAiPicks()
                }
            )

            VaultToolRow(
                icon = Icons.AutoMirrored.Filled.PlaylistPlay,
                accentColor = VaultEmerald,
                title = "Custom Playlists",
                subtitle = if (playlistCount > 0) {
                    "$playlistCount playlist${if (playlistCount == 1) "" else "s"} across your library"
                } else {
                    "Organize titles into mood or weekend lists"
                },
                testTag = "tool_playlists",
                onClick = {
                    onDismiss()
                    onOpenPlaylists()
                }
            )

            VaultToolRow(
                icon = Icons.Filled.BarChart,
                accentColor = VaultIndigoSoft,
                title = "Watch Statistics & Habits",
                subtitle = "$totalItemsCount tracked titles • pace, genres & watch hours",
                testTag = "tool_stats",
                onClick = {
                    onDismiss()
                    onOpenStats()
                }
            )

            VaultToolRow(
                icon = Icons.Filled.Celebration,
                accentColor = VaultAmber,
                title = "$currentYear Yearly Wrapped",
                subtitle = "Replay your animated year-in-review story & share cards",
                testTag = "tool_wrapped",
                onClick = {
                    onDismiss()
                    onOpenWrapped()
                }
            )

            VaultToolRow(
                icon = Icons.Filled.CloudDone,
                accentColor = VaultIndigo,
                title = "Cloud Backup & Sync",
                subtitle = syncStatusSummary,
                testTag = "tool_cloud_backup",
                onClick = {
                    onDismiss()
                    onOpenCloudBackup()
                }
            )
        }
    }
}

@Composable
private fun VaultToolRow(
    icon: ImageVector,
    accentColor: Color,
    title: String,
    subtitle: String,
    testTag: String,
    onClick: () -> Unit
) {
    GlassSurface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag),
        shape = RoundedCornerShape(16.dp),
        borderOverride = glassSpecularBorder(width = 1.dp, accentGlow = accentColor.copy(alpha = 0.28f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accentColor.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accentColor,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = VaultTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = VaultTextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = VaultTextMuted,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}
