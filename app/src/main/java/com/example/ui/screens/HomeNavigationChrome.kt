package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.HourglassEmpty
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.MediaBucket
import com.example.ui.components.FrostedHairlineDivider
import com.example.ui.components.GlassSurface
import com.example.ui.components.frostedBarBrush
import com.example.ui.theme.VaultCrimson
import com.example.ui.theme.VaultGlassSpecularStart
import com.example.ui.theme.VaultIndigo
import com.example.ui.theme.VaultIndigoSoft
import com.example.ui.theme.VaultTextMuted
import com.example.ui.theme.VaultTextPrimary
import com.example.ui.theme.VaultTextSecondary

private fun selectedBucketIcon(bucket: MediaBucket) = when (bucket) {
    MediaBucket.WATCHING -> Icons.Filled.PlayCircle
    MediaBucket.WAITING -> Icons.Filled.HourglassTop
    MediaBucket.UP_NEXT -> Icons.Filled.Bookmark
    MediaBucket.WATCHED -> Icons.Filled.History
}

private fun unselectedBucketIcon(bucket: MediaBucket) = when (bucket) {
    MediaBucket.WATCHING -> Icons.Outlined.PlayCircle
    MediaBucket.WAITING -> Icons.Outlined.HourglassEmpty
    MediaBucket.UP_NEXT -> Icons.Outlined.BookmarkBorder
    MediaBucket.WATCHED -> Icons.Outlined.History
}

@Composable
internal fun HomeNavigationRail(
    selectedBucket: MediaBucket,
    waitingUpdateCount: Int,
    onSelectBucket: (MediaBucket) -> Unit,
    onOpenSearch: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxHeight()
            .background(frostedBarBrush(topAlpha = 0.84f, bottomAlpha = 0.90f))
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("tablet_navigation_rail")
    ) {
        NavigationRail(
            containerColor = Color.Transparent,
            header = {
                FloatingActionButton(
                    onClick = onOpenSearch,
                    containerColor = VaultCrimson,
                    contentColor = VaultTextPrimary,
                    elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 0.dp),
                    modifier = Modifier
                        .padding(top = 8.dp, bottom = 12.dp)
                        .testTag("rail_search_fab")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = stringResource(R.string.toolbar_search_cd)
                    )
                }
            }
        ) {
            MediaBucket.entries.forEach { bucket ->
                val isSelected = selectedBucket == bucket
                val iconVector = if (isSelected) selectedBucketIcon(bucket) else unselectedBucketIcon(bucket)
                NavigationRailItem(
                    selected = isSelected,
                    onClick = { onSelectBucket(bucket) },
                    icon = {
                        BucketNavIcon(
                            bucket = bucket,
                            iconVector = iconVector,
                            waitingUpdateCount = waitingUpdateCount
                        )
                    },
                    label = { Text(bucket.label) },
                    colors = NavigationRailItemDefaults.colors(
                        selectedIconColor = VaultTextPrimary,
                        selectedTextColor = VaultTextPrimary,
                        indicatorColor = VaultCrimson.copy(alpha = 0.28f),
                        unselectedIconColor = VaultTextMuted,
                        unselectedTextColor = VaultTextMuted
                    ),
                    modifier = Modifier.testTag("nav_rail_${bucket.value}")
                )
            }
        }
        VerticalDivider(
            modifier = Modifier.align(Alignment.CenterEnd),
            thickness = 1.dp,
            color = VaultGlassSpecularStart.copy(alpha = 0.22f)
        )
    }
}

@Composable
internal fun HomeBottomNavigationBar(
    selectedBucket: MediaBucket,
    waitingUpdateCount: Int,
    onSelectBucket: (MediaBucket) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(frostedBarBrush(topAlpha = 0.72f, bottomAlpha = 0.88f))
    ) {
        FrostedHairlineDivider()
        NavigationBar(
            containerColor = Color.Transparent,
            windowInsets = WindowInsets.navigationBars,
            tonalElevation = 0.dp
        ) {
            MediaBucket.entries.forEach { bucket ->
                val isSelected = selectedBucket == bucket
                val iconVector = if (isSelected) selectedBucketIcon(bucket) else unselectedBucketIcon(bucket)
                NavigationBarItem(
                    selected = isSelected,
                    onClick = { onSelectBucket(bucket) },
                    icon = {
                        BucketNavIcon(
                            bucket = bucket,
                            iconVector = iconVector,
                            waitingUpdateCount = waitingUpdateCount
                        )
                    },
                    label = {
                        Text(
                            text = bucket.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = VaultTextPrimary,
                        selectedTextColor = VaultTextPrimary,
                        indicatorColor = VaultCrimson.copy(alpha = 0.28f),
                        unselectedIconColor = VaultTextMuted,
                        unselectedTextColor = VaultTextMuted
                    ),
                    modifier = Modifier.testTag("nav_tab_${bucket.value}")
                )
            }
        }
    }
}

@Composable
private fun BucketNavIcon(
    bucket: MediaBucket,
    iconVector: androidx.compose.ui.graphics.vector.ImageVector,
    waitingUpdateCount: Int
) {
    if (bucket == MediaBucket.WAITING && waitingUpdateCount > 0) {
        BadgedBox(
            badge = {
                Badge(containerColor = VaultIndigo) {
                    Text(waitingUpdateCount.toString())
                }
            }
        ) {
            Icon(imageVector = iconVector, contentDescription = bucket.label)
        }
    } else {
        Icon(imageVector = iconVector, contentDescription = bucket.label)
    }
}

@Composable
internal fun EmptySplitDetailPane() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        GlassSurface(
            shape = RoundedCornerShape(22.dp),
            elevated = true,
            modifier = Modifier.widthIn(max = 380.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Movie,
                    contentDescription = null,
                    tint = VaultIndigoSoft,
                    modifier = Modifier.size(44.dp)
                )
                Text(
                    text = stringResource(R.string.split_empty_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = VaultTextPrimary
                )
                Text(
                    text = stringResource(R.string.split_empty_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = VaultTextSecondary,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
