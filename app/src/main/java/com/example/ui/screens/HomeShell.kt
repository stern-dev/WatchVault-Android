package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.HourglassEmpty
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.MediaBucket
import com.example.model.MediaCategory
import com.example.model.MediaItem
import com.example.ui.BackupExportDestination
import com.example.ui.CombinedSyncBadgeState
import com.example.ui.CombinedSyncStatus
import com.example.ui.VaultEvent
import com.example.ui.VaultUiState
import com.example.ui.WatchVaultViewModel
import com.example.ui.components.AiPicksSheet
import com.example.ui.components.AmbientGlassBackdrop
import com.example.ui.components.BatchSelectionBar
import com.example.ui.components.EditItemDialog
import com.example.ui.components.EpisodePickerSheet
import com.example.ui.components.FrostedHairlineDivider
import com.example.ui.components.GlassSurface
import com.example.ui.components.PlaylistsSheet
import com.example.ui.components.QuickRateDialog
import com.example.ui.components.SecureBackupExportDialog
import com.example.ui.components.TitleDetailContent
import com.example.ui.components.TitleDetailSheet
import com.example.ui.components.TmdbSearchOverlay
import com.example.data.backup.WrappedAnalytics
import com.example.data.backup.WrappedCardTheme
import com.example.ui.components.VaultStatsSheet
import com.example.ui.components.VaultToolsSheet
import com.example.ui.components.YearlyWrappedRevealPopup
import com.example.ui.components.YearlyWrappedStoryDialog
import com.example.ui.components.frostedBarBrush
import com.example.ui.components.frostedDialogContainerColor
import com.example.ui.components.glassSpecularBorder
import com.example.ui.theme.VaultAmber
import com.example.ui.theme.VaultBackground
import com.example.ui.theme.VaultCrimson
import com.example.ui.theme.VaultEmerald
import com.example.ui.theme.VaultGlassSpecularStart
import com.example.ui.theme.VaultIndigo
import com.example.ui.theme.VaultIndigoSoft
import com.example.ui.theme.VaultTextMuted
import com.example.ui.theme.VaultTextPrimary
import com.example.ui.theme.VaultTextSecondary
import com.google.firebase.Timestamp
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.map
import java.util.Calendar

@Composable
fun HomeShell(
    viewModel: WatchVaultViewModel,
    userEmail: String?,
    deepLinkBucket: String? = null,
    deepLinkItemId: String? = null,
    onConsumeDeepLink: () -> Unit = {},
    onLockNow: () -> Unit,
    onSignOut: () -> Unit
) {
    val vaultState by viewModel.vaultState.collectAsStateWithLifecycle()
    val searchState by viewModel.searchState.collectAsStateWithLifecycle()
    val sourceTags by viewModel.sourceTags.collectAsStateWithLifecycle()
    val customPlaylists by viewModel.customPlaylists.collectAsStateWithLifecycle()
    val includeSpecials by viewModel.includeSpecials.collectAsStateWithLifecycle()
    val autoCheckReleases by viewModel.autoCheckReleases.collectAsStateWithLifecycle()
    val pinLockEnabled by viewModel.pinLockEnabled.collectAsStateWithLifecycle()
    val biometricEnabled by viewModel.biometricEnabled.collectAsStateWithLifecycle()
    val themePreset by viewModel.themePreset.collectAsStateWithLifecycle()
    val streamingRegion by viewModel.streamingRegion.collectAsStateWithLifecycle()
    val releaseNotificationsEnabled by viewModel.releaseNotificationsEnabled.collectAsStateWithLifecycle()
    val reminderHour by viewModel.reminderHour.collectAsStateWithLifecycle()
    val reminderMinute by viewModel.reminderMinute.collectAsStateWithLifecycle()
    val dayBeforeReminderEnabled by viewModel.dayBeforeReminderEnabled.collectAsStateWithLifecycle()
    val lastSeenWrappedYear by viewModel.lastSeenWrappedYear.collectAsStateWithLifecycle()
    val preferredWrappedThemeKey by viewModel.preferredWrappedTheme.collectAsStateWithLifecycle()
    val selectedWrappedTheme = remember(preferredWrappedThemeKey) {
        WrappedCardTheme.fromKey(preferredWrappedThemeKey)
    }
    val isCheckingReleases by viewModel.isCheckingReleases.collectAsStateWithLifecycle()
    val isTestingAirDateReminder by viewModel.isTestingAirDateReminder.collectAsStateWithLifecycle()
    val airDateTestStatus by viewModel.airDateTestStatus.collectAsStateWithLifecycle()
    val cloudBackupState by viewModel.cloudBackupState.collectAsStateWithLifecycle()
    val combinedSyncState by viewModel.combinedSyncState.collectAsStateWithLifecycle()
    val richDetailState by viewModel.richDetailState.collectAsStateWithLifecycle()
    val aiPicksState by viewModel.aiPicksState.collectAsStateWithLifecycle()
    val selectedItemIds by viewModel.selectedItemIds.collectAsStateWithLifecycle()

    var selectedBucket by remember { mutableStateOf(MediaBucket.WATCHING) }
    var selectedCategory by remember { mutableStateOf<MediaCategory?>(null) }
    var selectedPlaylist by remember { mutableStateOf<String?>(null) }
    var isSearchOpen by remember { mutableStateOf(false) }
    var isSettingsOpen by remember { mutableStateOf(false) }
    var isCloudBackupOpen by remember { mutableStateOf(false) }
    var showQuickDriveExportDialog by remember { mutableStateOf(false) }
    var isStatsOpen by remember { mutableStateOf(false) }
    var wrappedStoryYear by remember { mutableStateOf<Int?>(null) }
    var autoWrappedPopupDismissedThisSession by remember { mutableStateOf(false) }
    var isAiPicksOpen by remember { mutableStateOf(false) }
    var isPlaylistsOpen by remember { mutableStateOf(false) }
    var isToolsOpen by remember { mutableStateOf(false) }
    var quickRateTarget by remember { mutableStateOf<MediaItem?>(null) }
    var detailItemId by remember { mutableStateOf<String?>(null) }
    var editingItem by remember { mutableStateOf<MediaItem?>(null) }
    var episodePickerItem by remember { mutableStateOf<MediaItem?>(null) }
    var seasonPromptItem by remember { mutableStateOf<MediaItem?>(null) }

    val handleMoveToBucket: (MediaItem, MediaBucket) -> Unit = { item, target ->
        val shouldPromptRate = target == MediaBucket.WATCHED &&
            item.bucket != MediaBucket.WATCHED.value &&
            item.personalRating <= 0
        viewModel.moveToBucket(item, target)
        if (shouldPromptRate) {
            quickRateTarget = item
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }

    val dashboardDriveConsentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        viewModel.onDriveConsentIntentResult(result.resultCode, result.data)
    }

    LaunchedEffect(cloudBackupState.pendingConsentIntentSender, isCloudBackupOpen) {
        val sender = cloudBackupState.pendingConsentIntentSender
        if (sender != null && !isCloudBackupOpen) {
            viewModel.consumePendingConsentPrompt()
            dashboardDriveConsentLauncher.launch(IntentSenderRequest.Builder(sender).build())
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is VaultEvent.Message -> {
                    val result = snackbarHostState.showSnackbar(
                        message = event.text,
                        actionLabel = event.actionLabel,
                        duration = if (event.actionLabel != null) SnackbarDuration.Long else SnackbarDuration.Short
                    )
                    if (result == SnackbarResult.ActionPerformed && event.openCloudBackupOnAction) {
                        isCloudBackupOpen = true
                    }
                }
                is VaultEvent.SeasonCompleted -> {
                    seasonPromptItem = event.item
                }
                is VaultEvent.RequestQuickDriveExport -> {
                    showQuickDriveExportDialog = true
                }
            }
        }
    }

    val allItems = (vaultState as? VaultUiState.Success)?.items.orEmpty()

    LaunchedEffect(deepLinkBucket, deepLinkItemId, allItems) {
        if (!deepLinkBucket.isNullOrBlank()) {
            selectedBucket = MediaBucket.fromValue(deepLinkBucket)
            if (deepLinkItemId.isNullOrBlank()) {
                onConsumeDeepLink()
            } else {
                val matched = allItems.firstOrNull { it.id == deepLinkItemId }
                if (matched != null) {
                    detailItemId = matched.id
                    viewModel.loadRichDetail(matched)
                    onConsumeDeepLink()
                }
            }
        }
    }
    val mergedPlaylists = remember(customPlaylists, allItems) {
        val list = mutableListOf<String>()
        (customPlaylists + allItems.flatMap { it.playlists }).forEach { name ->
            val clean = name.trim()
            if (clean.isNotEmpty() && list.none { it.equals(clean, ignoreCase = true) }) {
                list.add(clean)
            }
        }
        list
    }
    val watchingItems = remember(allItems) {
        allItems
            .filter { it.bucket == MediaBucket.WATCHING.value }
            .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
    }
    val waitingItems = remember(allItems) {
        allItems.filter { it.bucket == MediaBucket.WAITING.value }
    }
    val returningWatchingItems = remember(watchingItems) {
        watchingItems.filter { it.isReturningTvSeries() }
    }
    val upNextItems = remember(allItems) {
        allItems.filter { it.bucket == MediaBucket.UP_NEXT.value }
    }
    val watchedItems = remember(allItems) {
        allItems.filter { it.bucket == MediaBucket.WATCHED.value }
    }
    val waitingUpdateCount = remember(waitingItems) {
        waitingItems.count { it.hasNewUpdate }
    }
    val armedReminderCount = remember(allItems) {
        allItems.count { it.airDateReminderEnabled && it.bucket != MediaBucket.WATCHED.value }
    }
    val activeDetailItem = detailItemId?.let { targetId ->
        allItems.firstOrNull { it.id == targetId }
    }

    val density = LocalDensity.current
    val containerWidthPx = LocalWindowInfo.current.containerSize.width
    val windowWidthDp = with(density) { containerWidthPx.toDp() }
    val useNavRail = windowWidthDp >= 600.dp
    val isSplitPane = windowWidthDp >= 840.dp

    AmbientGlassBackdrop {
    Box(modifier = Modifier.fillMaxSize()) {
        BackHandler(
            enabled = selectedItemIds.isNotEmpty() || (isSplitPane && activeDetailItem != null)
        ) {
            if (selectedItemIds.isNotEmpty()) {
                viewModel.clearSelection()
            } else {
                detailItemId = null
                viewModel.clearRichDetail()
            }
        }

        Row(modifier = Modifier.fillMaxSize()) {
            if (useNavRail) {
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
                                onClick = { isSearchOpen = true },
                                containerColor = VaultCrimson,
                                contentColor = VaultTextPrimary,
                                elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 0.dp),
                                modifier = Modifier
                                    .padding(top = 8.dp, bottom = 12.dp)
                                    .testTag("rail_search_fab")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Search,
                                    contentDescription = "Search TMDB"
                                )
                            }
                        }
                    ) {
                        MediaBucket.entries.forEach { bucket ->
                            val isSelected = selectedBucket == bucket
                            val selectedIcon = when (bucket) {
                                MediaBucket.WATCHING -> Icons.Filled.PlayCircle
                                MediaBucket.WAITING -> Icons.Filled.HourglassTop
                                MediaBucket.UP_NEXT -> Icons.Filled.Bookmark
                                MediaBucket.WATCHED -> Icons.Filled.History
                            }
                            val unselectedIcon = when (bucket) {
                                MediaBucket.WATCHING -> Icons.Outlined.PlayCircle
                                MediaBucket.WAITING -> Icons.Outlined.HourglassEmpty
                                MediaBucket.UP_NEXT -> Icons.Outlined.BookmarkBorder
                                MediaBucket.WATCHED -> Icons.Outlined.History
                            }
                            NavigationRailItem(
                                selected = isSelected,
                                onClick = {
                                    if (selectedBucket != bucket) {
                                        viewModel.clearSelection()
                                        selectedBucket = bucket
                                    }
                                },
                                icon = {
                                    if (bucket == MediaBucket.WAITING && waitingUpdateCount > 0) {
                                        BadgedBox(
                                            badge = {
                                                Badge(containerColor = VaultIndigo) {
                                                    Text(waitingUpdateCount.toString())
                                                }
                                            }
                                        ) {
                                            Icon(
                                                imageVector = if (isSelected) selectedIcon else unselectedIcon,
                                                contentDescription = bucket.label
                                            )
                                        }
                                    } else {
                                        Icon(
                                            imageVector = if (isSelected) selectedIcon else unselectedIcon,
                                            contentDescription = bucket.label
                                        )
                                    }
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
    Scaffold(
        modifier = Modifier.weight(1f).fillMaxHeight(),
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(frostedBarBrush(topAlpha = 0.78f, bottomAlpha = 0.42f))
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    Brush.linearGradient(listOf(VaultCrimson, VaultIndigo))
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PlayArrow,
                                contentDescription = null,
                                tint = VaultTextPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "WatchVault",
                                style = MaterialTheme.typography.headlineSmall,
                                color = VaultTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${allItems.size} tracked • ${watchedItems.size} watched",
                                style = MaterialTheme.typography.labelSmall,
                                color = VaultTextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { isToolsOpen = true },
                            modifier = Modifier.testTag("tools_menu_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.GridView,
                                contentDescription = "Open Vault Tools",
                                tint = VaultIndigoSoft
                            )
                        }
                        SyncCloudActionButton(
                            badgeState = combinedSyncState,
                            onTapSync = { viewModel.triggerManualCloudSync() },
                            onLongPressOpenSettings = { isCloudBackupOpen = true },
                            modifier = Modifier.testTag("cloud_backup_top_button")
                        )
                        IconButton(
                            onClick = { isSettingsOpen = true },
                            modifier = Modifier.testTag("settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Settings,
                                contentDescription = "Open Settings",
                                tint = VaultTextPrimary
                            )
                        }
                    }
                }

                // Persistent Top Search Bar (Frosted Glass)
                GlassSurface(
                    onClick = { isSearchOpen = true },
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
                            contentDescription = "Search TMDB",
                            tint = VaultCrimson,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Search TMDB movies, shows, anime…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = VaultTextSecondary
                        )
                    }
                }

                if (waitingUpdateCount > 0 && selectedBucket != MediaBucket.WAITING) {
                    GlassSurface(
                        onClick = { selectedBucket = MediaBucket.WAITING },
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
                                text = "$waitingUpdateCount new season/sequel release(s) ready in Waiting!",
                                style = MaterialTheme.typography.labelMedium,
                                color = VaultIndigoSoft
                            )
                        }
                    }
                }
            }
        },
        bottomBar = {
            if (!useNavRail) {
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
                            val selectedIcon = when (bucket) {
                                MediaBucket.WATCHING -> Icons.Filled.PlayCircle
                                MediaBucket.WAITING -> Icons.Filled.HourglassTop
                                MediaBucket.UP_NEXT -> Icons.Filled.Bookmark
                                MediaBucket.WATCHED -> Icons.Filled.History
                            }
                            val unselectedIcon = when (bucket) {
                                MediaBucket.WATCHING -> Icons.Outlined.PlayCircle
                                MediaBucket.WAITING -> Icons.Outlined.HourglassEmpty
                                MediaBucket.UP_NEXT -> Icons.Outlined.BookmarkBorder
                                MediaBucket.WATCHED -> Icons.Outlined.History
                            }

                            NavigationBarItem(
                                selected = isSelected,
                                onClick = {
                                    if (selectedBucket != bucket) {
                                        viewModel.clearSelection()
                                        selectedBucket = bucket
                                    }
                                },
                                icon = {
                                    if (bucket == MediaBucket.WAITING && waitingUpdateCount > 0) {
                                        BadgedBox(
                                            badge = {
                                                Badge(containerColor = VaultIndigo) {
                                                    Text(waitingUpdateCount.toString())
                                                }
                                            }
                                        ) {
                                            Icon(
                                                imageVector = if (isSelected) selectedIcon else unselectedIcon,
                                                contentDescription = bucket.label
                                            )
                                        }
                                    } else {
                                        Icon(
                                            imageVector = if (isSelected) selectedIcon else unselectedIcon,
                                            contentDescription = bucket.label
                                        )
                                    }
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
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (val state = vaultState) {
                is VaultUiState.Loading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = VaultCrimson)
                    }
                }
                is VaultUiState.Error -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Filled.ErrorOutline,
                                contentDescription = null,
                                tint = VaultCrimson,
                                modifier = Modifier.size(44.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Sync Error",
                                style = MaterialTheme.typography.titleLarge,
                                color = VaultTextPrimary
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = state.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = VaultTextSecondary
                            )
                        }
                    }
                }
                is VaultUiState.Success -> {
                    val openDetailFor: (MediaItem) -> Unit = { item ->
                        detailItemId = item.id
                        viewModel.loadRichDetail(item)
                    }
                    val activeTabItems = when (selectedBucket) {
                        MediaBucket.WATCHING -> watchingItems
                        MediaBucket.WAITING -> waitingItems
                        MediaBucket.UP_NEXT -> upNextItems
                        MediaBucket.WATCHED -> watchedItems
                    }.let { list ->
                        val cat = selectedCategory
                        val pl = selectedPlaylist
                        list.filter { item ->
                            (cat == null || item.category == cat.value) &&
                                (pl == null || item.playlists.any { it.equals(pl, ignoreCase = true) })
                        }
                    }

                    Row(modifier = Modifier.fillMaxSize()) {
                        Box(
                            modifier = if (isSplitPane) {
                                Modifier
                                    .weight(0.46f)
                                    .widthIn(min = 340.dp)
                                    .fillMaxHeight()
                            } else {
                                Modifier.fillMaxSize()
                            }
                        ) {
                            when (selectedBucket) {
                                MediaBucket.WATCHING -> {
                                    WatchingTab(
                                        items = watchingItems,
                                        selectedCategory = selectedCategory,
                                        availableTags = sourceTags,
                                        selectedPlaylist = selectedPlaylist,
                                        availablePlaylists = mergedPlaylists,
                                        selectedItemIds = selectedItemIds,
                                        onToggleSelection = viewModel::toggleSelection,
                                        onSelectCategory = { selectedCategory = it },
                                        onSelectPlaylist = { selectedPlaylist = it },
                                        onManagePlaylists = { isPlaylistsOpen = true },
                                        onPlusOneEp = { viewModel.incrementEpisode(it) },
                                        onMinusOneEp = { viewModel.decrementEpisode(it) },
                                        onOpenEpisodePicker = { episodePickerItem = it },
                                        onCardClick = openDetailFor,
                                        onEditDialogClick = { editingItem = it },
                                        onSaveInlineNote = { item, note ->
                                            viewModel.updateInlineMemoryNote(item, note)
                                        },
                                        onMoveToBucket = handleMoveToBucket,
                                        onDeleteItem = { viewModel.deleteItem(it) }
                                    )
                                }
                                MediaBucket.WAITING -> {
                                    WaitingTab(
                                        items = waitingItems,
                                        returningWatchingItems = returningWatchingItems,
                                        selectedCategory = selectedCategory,
                                        availableTags = sourceTags,
                                        selectedPlaylist = selectedPlaylist,
                                        availablePlaylists = mergedPlaylists,
                                        isCheckingReleases = isCheckingReleases,
                                        reminderHour = reminderHour,
                                        reminderMinute = reminderMinute,
                                        dayBeforeReminderEnabled = dayBeforeReminderEnabled,
                                        selectedItemIds = selectedItemIds,
                                        onToggleSelection = viewModel::toggleSelection,
                                        onSelectCategory = { selectedCategory = it },
                                        onSelectPlaylist = { selectedPlaylist = it },
                                        onManagePlaylists = { isPlaylistsOpen = true },
                                        onCheckForReleases = { viewModel.checkWaitingForNewReleases(it) },
                                        onMoveToWatching = { item ->
                                            viewModel.moveToBucket(item, MediaBucket.WATCHING)
                                        },
                                        onPlusOneEp = { viewModel.incrementEpisode(it) },
                                        onToggleAirDateReminder = { viewModel.toggleAirDateReminder(it) },
                                        onSetReminderTime = viewModel::setReminderTime,
                                        onToggleDayBeforeReminder = viewModel::setDayBeforeReminderEnabled,
                                        onBulkArmReminders = viewModel::bulkArmRemindersForDatedItems,
                                        onStatusMessage = viewModel::emitMessage,
                                        onCardClick = openDetailFor,
                                        onEditDialogClick = { editingItem = it },
                                        onSaveInlineNote = { item, note ->
                                            viewModel.updateInlineMemoryNote(item, note)
                                        },
                                        onMoveToBucket = handleMoveToBucket,
                                        onDeleteItem = { viewModel.deleteItem(it) }
                                    )
                                }
                                MediaBucket.UP_NEXT -> {
                                    UpNextTab(
                                        items = upNextItems,
                                        selectedCategory = selectedCategory,
                                        availableTags = sourceTags,
                                        selectedPlaylist = selectedPlaylist,
                                        availablePlaylists = mergedPlaylists,
                                        selectedItemIds = selectedItemIds,
                                        onToggleSelection = viewModel::toggleSelection,
                                        onSelectCategory = { selectedCategory = it },
                                        onSelectPlaylist = { selectedPlaylist = it },
                                        onManagePlaylists = { isPlaylistsOpen = true },
                                        onStartWatching = { item ->
                                            viewModel.moveToBucket(
                                                item = item,
                                                targetBucket = MediaBucket.WATCHING,
                                                resetToStart = item.mediaType == "tv"
                                            )
                                        },
                                        onTogglePin = { item -> viewModel.togglePinned(item) },
                                        onCardClick = openDetailFor,
                                        onEditDialogClick = { editingItem = it },
                                        onSaveInlineNote = { item, note ->
                                            viewModel.updateInlineMemoryNote(item, note)
                                        },
                                        onMoveToBucket = handleMoveToBucket,
                                        onDeleteItem = { viewModel.deleteItem(it) }
                                    )
                                }
                                MediaBucket.WATCHED -> {
                                    WatchedTab(
                                        items = watchedItems,
                                        selectedCategory = selectedCategory,
                                        availableTags = sourceTags,
                                        selectedPlaylist = selectedPlaylist,
                                        availablePlaylists = mergedPlaylists,
                                        selectedItemIds = selectedItemIds,
                                        onToggleSelection = viewModel::toggleSelection,
                                        onSelectCategory = { selectedCategory = it },
                                        onSelectPlaylist = { selectedPlaylist = it },
                                        onManagePlaylists = { isPlaylistsOpen = true },
                                        onRewatchClick = { item -> viewModel.rewatchItem(item) },
                                        onCardClick = openDetailFor,
                                        onEditDialogClick = { editingItem = it },
                                        onSaveInlineNote = { item, note ->
                                            viewModel.updateInlineMemoryNote(item, note)
                                        },
                                        onMoveToBucket = handleMoveToBucket,
                                        onDeleteItem = { viewModel.deleteItem(it) }
                                    )
                                }
                            }

                            if (selectedItemIds.isNotEmpty()) {
                                BatchSelectionBar(
                                    selectedCount = selectedItemIds.size,
                                    availableSourceTags = sourceTags,
                                    availablePlaylists = mergedPlaylists,
                                    onSelectAll = { viewModel.selectAllVisible(activeTabItems) },
                                    onMoveToBucket = viewModel::batchMoveSelectedToBucket,
                                    onApplySourceTag = viewModel::batchApplySourceTag,
                                    onAssignPlaylist = { playlist, add ->
                                        viewModel.batchAssignPlaylist(playlist, add)
                                    },
                                    onDeleteSelected = viewModel::batchDeleteSelected,
                                    onClearSelection = viewModel::clearSelection,
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .padding(horizontal = 16.dp, vertical = 12.dp)
                                )
                            }
                        }

                        if (isSplitPane) {
                            VerticalDivider(
                                thickness = 1.dp,
                                color = VaultGlassSpecularStart.copy(alpha = 0.22f)
                            )
                            Box(
                                modifier = Modifier
                                    .weight(0.54f)
                                    .fillMaxHeight()
                                    .navigationBarsPadding()
                                    .testTag("split_detail_pane")
                            ) {
                                if (activeDetailItem != null) {
                                    TitleDetailContent(
                                        item = activeDetailItem,
                                        detailState = richDetailState,
                                        availablePlaylists = mergedPlaylists,
                                        findExistingItem = { tmdbId, mediaType ->
                                            viewModel.findExistingItem(tmdbId, mediaType)
                                        },
                                        onQuickAddSequel = { part ->
                                            viewModel.quickAddSequelToUpNext(part, activeDetailItem.sourceTag)
                                        },
                                        onQuickAddSimilar = { candidate ->
                                            viewModel.quickAddCandidateToUpNext(candidate, activeDetailItem.sourceTag)
                                        },
                                        onOpenExistingItem = { existing ->
                                            detailItemId = existing.id
                                            viewModel.loadRichDetail(existing)
                                        },
                                        onLoadSeasonEpisodes = { seasonNumber ->
                                            viewModel.loadSeasonEpisodes(
                                                itemId = activeDetailItem.id,
                                                tmdbId = activeDetailItem.tmdbId,
                                                seasonNumber = seasonNumber
                                            )
                                        },
                                        onJumpToEpisode = { season, episode ->
                                            viewModel.setSeasonAndEpisode(activeDetailItem, season, episode)
                                        },
                                        onToggleEpisodeWatched = { season, episode ->
                                            viewModel.toggleEpisodeWatched(activeDetailItem, season, episode)
                                        },
                                        onSetSeasonWatched = { season, episodeCount, markWatched ->
                                            viewModel.setSeasonWatchedState(
                                                item = activeDetailItem,
                                                season = season,
                                                episodeCount = episodeCount,
                                                markWatched = markWatched
                                            )
                                        },
                                        onTogglePlaylist = { playlist ->
                                            viewModel.toggleItemPlaylist(activeDetailItem, playlist)
                                        },
                                        onSavePersonalFeedback = { rating, review, seasonNotes ->
                                            viewModel.updatePersonalFeedback(
                                                item = activeDetailItem,
                                                personalRating = rating,
                                                personalReview = review,
                                                seasonNotes = seasonNotes
                                            )
                                        },
                                        onOpenQuickEdit = {
                                            editingItem = activeDetailItem
                                        },
                                        showEmbeddedClose = true,
                                        onClose = {
                                            detailItemId = null
                                            viewModel.clearRichDetail()
                                        },
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    EmptySplitDetailPane()
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    }

    if (!isSplitPane && activeDetailItem != null) {
        TitleDetailSheet(
            item = activeDetailItem,
            detailState = richDetailState,
            availablePlaylists = mergedPlaylists,
            findExistingItem = { tmdbId, mediaType ->
                viewModel.findExistingItem(tmdbId, mediaType)
            },
            onQuickAddSequel = { part ->
                viewModel.quickAddSequelToUpNext(part, activeDetailItem.sourceTag)
            },
            onQuickAddSimilar = { candidate ->
                viewModel.quickAddCandidateToUpNext(candidate, activeDetailItem.sourceTag)
            },
            onOpenExistingItem = { existing ->
                detailItemId = existing.id
                viewModel.loadRichDetail(existing)
            },
            onLoadSeasonEpisodes = { seasonNumber ->
                viewModel.loadSeasonEpisodes(
                    itemId = activeDetailItem.id,
                    tmdbId = activeDetailItem.tmdbId,
                    seasonNumber = seasonNumber
                )
            },
            onJumpToEpisode = { season, episode ->
                viewModel.setSeasonAndEpisode(activeDetailItem, season, episode)
            },
            onToggleEpisodeWatched = { season, episode ->
                viewModel.toggleEpisodeWatched(activeDetailItem, season, episode)
            },
            onSetSeasonWatched = { season, episodeCount, markWatched ->
                viewModel.setSeasonWatchedState(
                    item = activeDetailItem,
                    season = season,
                    episodeCount = episodeCount,
                    markWatched = markWatched
                )
            },
            onTogglePlaylist = { playlist ->
                viewModel.toggleItemPlaylist(activeDetailItem, playlist)
            },
            onSavePersonalFeedback = { rating, review, seasonNotes ->
                viewModel.updatePersonalFeedback(
                    item = activeDetailItem,
                    personalRating = rating,
                    personalReview = review,
                    seasonNotes = seasonNotes
                )
            },
            onOpenQuickEdit = {
                editingItem = activeDetailItem
                detailItemId = null
                viewModel.clearRichDetail()
            },
            onDismiss = {
                detailItemId = null
                viewModel.clearRichDetail()
            }
        )
    }
    }
    }

    if (isSearchOpen) {
        TmdbSearchOverlay(
            searchState = searchState,
            isTmdbConfigured = viewModel.isTmdbConfigured(),
            availableSourceTags = sourceTags,
            findExistingItem = { tmdbId, mediaType ->
                viewModel.findExistingItem(tmdbId, mediaType)
            },
            onQueryChange = viewModel::onSearchQueryChanged,
            onSubmitSearch = viewModel::submitSearchNow,
            onLoadDiscovery = viewModel::loadDiscoveryBrowse,
            onSelectCandidate = viewModel::selectSearchCandidate,
            onDismissCandidate = viewModel::dismissCandidateConfiguration,
            onSaveConfiguredItem = { candidate, details, bucket, category, tag, note, season, episode ->
                viewModel.saveConfiguredItem(
                    candidate,
                    details,
                    bucket,
                    category,
                    tag,
                    note,
                    season,
                    episode
                )
                isSearchOpen = false
                viewModel.clearSearch()
            },
            onClose = {
                isSearchOpen = false
                viewModel.clearSearch()
            }
        )
    }

    if (isSettingsOpen) {
        SettingsScreen(
            userEmail = userEmail,
            sourceTags = sourceTags,
            includeSpecials = includeSpecials,
            autoCheckReleases = autoCheckReleases,
            releaseNotificationsEnabled = releaseNotificationsEnabled,
            reminderHour = reminderHour,
            reminderMinute = reminderMinute,
            armedReminderCount = armedReminderCount,
            isTestingAirDateReminder = isTestingAirDateReminder,
            airDateTestStatus = airDateTestStatus,
            pinLockEnabled = pinLockEnabled ?: true,
            biometricEnabled = biometricEnabled,
            selectedTheme = themePreset,
            streamingRegion = streamingRegion,
            resolvedStreamingRegion = viewModel.resolvedStreamingRegion(),
            itemCount = allItems.size,
            onSelectTheme = viewModel::setThemePreset,
            onSelectStreamingRegion = viewModel::setStreamingRegion,
            onAddSourceTag = viewModel::addSourceTag,
            onRemoveSourceTag = viewModel::removeSourceTag,
            onToggleSpecials = viewModel::setIncludeSpecials,
            onToggleAutoCheckReleases = viewModel::setAutoCheckReleases,
            onToggleReleaseNotifications = viewModel::setReleaseNotificationsEnabled,
            onUpdateReminderTime = viewModel::setReminderTime,
            onTestAirDateReminder = viewModel::sendTestAirDateReminder,
            onSendTestNotification = viewModel::sendTestReleaseNotification,
            onTogglePinLock = viewModel::setPinLockEnabled,
            onToggleBiometric = viewModel::setBiometricEnabled,
            onUpdatePin = viewModel::updatePin,
            onLockNow = {
                isSettingsOpen = false
                onLockNow()
            },
            cloudBackupState = cloudBackupState,
            onOpenCloudBackupSettings = { isCloudBackupOpen = true },
            onSignOut = {
                isSettingsOpen = false
                onSignOut()
            },
            onBack = { isSettingsOpen = false }
        )
    }

    if (isCloudBackupOpen) {
        CloudBackupSettingsScreen(
            itemCount = allItems.size,
            cloudState = cloudBackupState,
            onConnectGoogleDrive = viewModel::connectGoogleDrive,
            onRefreshDriveSnapshots = { viewModel.refreshDriveSnapshots(promptConsentIfNeeded = true) },
            onDisconnectGoogleDrive = viewModel::disconnectGoogleDrive,
            onToggleAutoSync = viewModel::setAutoCloudBackupEnabled,
            onSelectRetentionLimit = viewModel::setBackupRetentionLimit,
            onPruneOldSnapshots = viewModel::pruneOldSnapshotsNow,
            onToggleDefaultEncrypt = viewModel::setDefaultEncryptBackups,
            onToggleAllowUnencryptedAuto = viewModel::setAllowUnencryptedAutoBackup,
            onSavePassphraseHint = viewModel::setBackupPassphraseHint,
            onSelectHistoryFilter = viewModel::setBackupHistoryFilter,
            onExportWithOptions = viewModel::exportBackupWithOptions,
            onDriveConsentResult = viewModel::onDriveConsentIntentResult,
            onConsumeDriveConsentPrompt = viewModel::consumePendingConsentPrompt,
            onConsumePendingSaveArtifact = viewModel::consumePendingSaveArtifact,
            onConsumePendingShareArtifact = viewModel::consumePendingShareArtifact,
            onRestoreDriveSnapshot = viewModel::restoreFromDriveSnapshot,
            onDeleteDriveSnapshot = viewModel::deleteDriveSnapshot,
            onUnlockEncryptedBackup = viewModel::unlockEncryptedBackup,
            onDismissEncryptedPrompt = viewModel::dismissEncryptedPrompt,
            onCommitRestore = viewModel::commitRestore,
            onDismissRestorePreview = viewModel::dismissRestorePreview,
            onImportJson = { raw -> viewModel.beginImportFromJson(raw, sourceLabel = "Imported JSON File") },
            statusMessages = remember(viewModel) {
                viewModel.events.filterIsInstance<VaultEvent.Message>().map { it.text }
            },
            onBack = { isCloudBackupOpen = false }
        )
    }

    if (showQuickDriveExportDialog) {
        SecureBackupExportDialog(
            destination = BackupExportDestination.DRIVE,
            defaultEncryptEnabled = cloudBackupState.defaultEncryptEnabled,
            defaultPassphraseHint = cloudBackupState.passphraseHint,
            onDismiss = { showQuickDriveExportDialog = false },
            onConfirmExport = { includePlaylistsAndTags, passphrase, hint ->
                showQuickDriveExportDialog = false
                viewModel.exportBackupWithOptions(
                    destination = BackupExportDestination.DRIVE,
                    includePlaylistsAndTags = includePlaylistsAndTags,
                    passphrase = passphrase,
                    passphraseHint = hint
                )
            }
        )
    }

    val itemToEdit = editingItem
    if (itemToEdit != null) {
        EditItemDialog(
            item = itemToEdit,
            availableTags = sourceTags,
            availablePlaylists = mergedPlaylists,
            onDismiss = { editingItem = null },
            onSave = { season, episode, note, category, tag, playlists ->
                viewModel.updateProgressManually(
                    item = itemToEdit,
                    season = season,
                    episode = episode,
                    memoryNote = note,
                    category = category,
                    sourceTag = tag,
                    playlists = playlists
                )
                editingItem = null
            }
        )
    }

    val pickerItem = episodePickerItem
    if (pickerItem != null) {
        EpisodePickerSheet(
            item = pickerItem,
            onSelectEpisode = { season, episode ->
                viewModel.setSeasonAndEpisode(pickerItem, season, episode)
            },
            onDismiss = { episodePickerItem = null }
        )
    }

    if (isAiPicksOpen) {
        AiPicksSheet(
            uiState = aiPicksState,
            findExistingItem = { tmdbId, mediaType ->
                viewModel.findExistingItem(tmdbId, mediaType)
            },
            onGeneratePicks = viewModel::generateAiPicks,
            onQuickAddPick = { candidate ->
                viewModel.quickAddCandidateToUpNext(candidate)
            },
            onOpenExistingItem = { existing ->
                isAiPicksOpen = false
                detailItemId = existing.id
                viewModel.loadRichDetail(existing)
            },
            onDismiss = { isAiPicksOpen = false }
        )
    }

    if (isPlaylistsOpen) {
        PlaylistsSheet(
            playlists = mergedPlaylists,
            allItems = allItems,
            activePlaylistFilter = selectedPlaylist,
            onCreatePlaylist = viewModel::createPlaylist,
            onDeletePlaylist = viewModel::deletePlaylist,
            onToggleItemInPlaylist = viewModel::toggleItemPlaylist,
            onApplyPlaylistFilter = { playlist -> selectedPlaylist = playlist },
            onOpenItemDetail = { item ->
                isPlaylistsOpen = false
                detailItemId = item.id
                viewModel.loadRichDetail(item)
            },
            onDismiss = { isPlaylistsOpen = false }
        )
    }

    if (isStatsOpen) {
        VaultStatsSheet(
            items = allItems,
            selectedWrappedTheme = selectedWrappedTheme,
            onSelectWrappedTheme = { viewModel.setPreferredWrappedTheme(it.storageKey) },
            onPlayWrappedStory = { year ->
                isStatsOpen = false
                wrappedStoryYear = year
            },
            onDismiss = { isStatsOpen = false }
        )
    }

    val autoWrapYear = remember(allItems, lastSeenWrappedYear, autoWrappedPopupDismissedThisSession, vaultState) {
        val seen = lastSeenWrappedYear
        if (seen == null || autoWrappedPopupDismissedThisSession || vaultState !is VaultUiState.Success) {
            null
        } else {
            WrappedAnalytics.resolveAutoWrappedYear(
                items = allItems,
                lastSeenWrappedYear = seen
            )
        }
    }

    if (autoWrapYear != null && wrappedStoryYear == null && !isSettingsOpen && !isCloudBackupOpen && !isStatsOpen && !isToolsOpen && quickRateTarget == null) {
        val wrapPreviewReport = remember(allItems, autoWrapYear) {
            WrappedAnalytics.buildRichReportForYear(allItems, autoWrapYear)
        }
        YearlyWrappedRevealPopup(
            year = autoWrapYear,
            totalHoursFormatted = wrapPreviewReport.summary.totalHoursFormatted,
            titlesCount = wrapPreviewReport.summary.titlesCount,
            personaTitle = wrapPreviewReport.persona.title,
            theme = selectedWrappedTheme,
            onOpenWrapped = {
                autoWrappedPopupDismissedThisSession = true
                viewModel.markWrappedYearSeen(autoWrapYear)
                wrappedStoryYear = autoWrapYear
            },
            onDismiss = {
                autoWrappedPopupDismissedThisSession = true
                viewModel.markWrappedYearSeen(autoWrapYear)
            }
        )
    }

    val activeStoryYear = wrappedStoryYear
    if (activeStoryYear != null) {
        YearlyWrappedStoryDialog(
            items = allItems,
            initialYear = activeStoryYear,
            selectedTheme = selectedWrappedTheme,
            onSelectTheme = { viewModel.setPreferredWrappedTheme(it.storageKey) },
            onDismiss = { wrappedStoryYear = null }
        )
    }

    val promptItem = seasonPromptItem
    if (promptItem != null) {
        val isReturning = promptItem.seriesStatus.equals("Returning Series", ignoreCase = true) ||
            promptItem.seriesStatus.equals("In Production", ignoreCase = true)
        val recommendedBucket = if (isReturning) MediaBucket.WAITING else MediaBucket.WATCHED
        val promptTitle = if (isReturning) "Caught Up!" else "Series Complete!"
        val promptBody = if (isReturning) {
            "You finished the latest available season of \"${promptItem.title}\". Move to Waiting for Next Season?"
        } else {
            "You finished all episodes of \"${promptItem.title}\". Move to Watched History?"
        }
        AlertDialog(
            onDismissRequest = { seasonPromptItem = null },
            containerColor = frostedDialogContainerColor(),
            title = { Text(promptTitle, color = VaultTextPrimary) },
            text = { Text(promptBody, color = VaultTextSecondary) },
            confirmButton = {
                Button(
                    onClick = {
                        handleMoveToBucket(promptItem, recommendedBucket)
                        seasonPromptItem = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isReturning) VaultIndigo else VaultEmerald,
                        contentColor = VaultTextPrimary
                    )
                ) {
                    Text(if (isReturning) "Move to Waiting" else "Move to Watched")
                }
            },
            dismissButton = {
                TextButton(onClick = { seasonPromptItem = null }) {
                    Text("Keep in Watching", color = VaultTextSecondary)
                }
            }
        )
    }

    if (isToolsOpen) {
        val currentYear = remember { Calendar.getInstance().get(Calendar.YEAR) }
        VaultToolsSheet(
            totalItemsCount = allItems.size,
            playlistCount = mergedPlaylists.size,
            currentYear = currentYear,
            syncStatusSummary = combinedSyncState.contentDescription,
            onOpenAiPicks = { isAiPicksOpen = true },
            onOpenPlaylists = { isPlaylistsOpen = true },
            onOpenStats = { isStatsOpen = true },
            onOpenWrapped = { wrappedStoryYear = currentYear },
            onOpenCloudBackup = { isCloudBackupOpen = true },
            onDismiss = { isToolsOpen = false }
        )
    }

    val rateTarget = quickRateTarget
    if (rateTarget != null) {
        QuickRateDialog(
            item = rateTarget,
            onSave = { rating, note ->
                viewModel.updatePersonalFeedback(
                    item = rateTarget,
                    personalRating = rating,
                    personalReview = note.ifBlank { rateTarget.personalReview },
                    seasonNotes = rateTarget.seasonNotes
                )
                quickRateTarget = null
            },
            onSkip = { quickRateTarget = null }
        )
    }
}

@Composable
private fun EmptySplitDetailPane() {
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
                    text = "Select a Title",
                    style = MaterialTheme.typography.titleLarge,
                    color = VaultTextPrimary
                )
                Text(
                    text = "Tap any movie or show on the left to inspect its trailer, streaming availability, cast, episode checkboxes, playlists, and notes.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = VaultTextSecondary,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SyncCloudActionButton(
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
