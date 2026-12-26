package com.example.ui.screens

import android.content.ClipDescription
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.draganddrop.DragAndDropTarget
import androidx.compose.ui.draganddrop.mimeTypes
import androidx.compose.ui.draganddrop.toAndroidDragEvent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.backup.WrappedCardTheme
import com.example.model.MediaBucket
import com.example.model.MediaCategory
import com.example.model.MediaItem
import com.example.ui.VaultEvent
import com.example.ui.VaultUiState
import com.example.ui.WatchVaultViewModel
import com.example.ui.adaptive.DEFAULT_SPLIT_PANE_RATIO
import com.example.ui.adaptive.clampSplitRatio
import com.example.ui.adaptive.computeAdaptiveLayoutSpec
import com.example.ui.adaptive.extractQueryFromClipData
import com.example.ui.adaptive.findActivity
import com.example.ui.adaptive.rememberFoldFeatureSnapshot
import com.example.ui.components.AmbientGlassBackdrop
import com.example.ui.components.BatchSelectionBar
import com.example.ui.components.DragDropOverlayScrim
import com.example.ui.components.ResizableSplitDivider
import com.example.ui.components.TitleDetailContent
import com.example.ui.components.TitleDetailSheet
import com.example.ui.theme.VaultCrimson
import com.example.ui.theme.VaultTextPrimary
import com.example.ui.theme.VaultTextSecondary
import com.google.firebase.Timestamp

@OptIn(ExperimentalLayoutApi::class)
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
    val hasPinConfigured by viewModel.hasPinConfigured.collectAsStateWithLifecycle()
    val onboardingLogEpHintDismissed by viewModel.onboardingLogEpHintDismissed.collectAsStateWithLifecycle()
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
    val yearlyWatchGoals by viewModel.yearlyWatchGoals.collectAsStateWithLifecycle()
    val savedSplitPaneRatio by viewModel.splitPaneRatio.collectAsStateWithLifecycle()
    val isCheckingReleases by viewModel.isCheckingReleases.collectAsStateWithLifecycle()
    val isTestingAirDateReminder by viewModel.isTestingAirDateReminder.collectAsStateWithLifecycle()
    val airDateTestStatus by viewModel.airDateTestStatus.collectAsStateWithLifecycle()
    val cloudBackupState by viewModel.cloudBackupState.collectAsStateWithLifecycle()
    val combinedSyncState by viewModel.combinedSyncState.collectAsStateWithLifecycle()
    val richDetailState by viewModel.richDetailState.collectAsStateWithLifecycle()
    val aiPicksState by viewModel.aiPicksState.collectAsStateWithLifecycle()
    val selectedItemIds by viewModel.selectedItemIds.collectAsStateWithLifecycle()

    var selectedBucketValue by rememberSaveable { mutableStateOf(MediaBucket.WATCHING.value) }
    val selectedBucket = remember(selectedBucketValue) { MediaBucket.fromValue(selectedBucketValue) }
    val setSelectedBucket: (MediaBucket) -> Unit = { selectedBucketValue = it.value }

    var selectedCategoryValue by rememberSaveable { mutableStateOf<String?>(null) }
    val selectedCategory = remember(selectedCategoryValue) {
        selectedCategoryValue?.let { raw -> MediaCategory.entries.firstOrNull { it.value == raw } }
    }
    val setSelectedCategory: (MediaCategory?) -> Unit = { selectedCategoryValue = it?.value }

    var selectedPlaylist by rememberSaveable { mutableStateOf<String?>(null) }
    var vaultSearchQuery by rememberSaveable { mutableStateOf("") }
    var isSearchOpen by rememberSaveable { mutableStateOf(false) }
    var isSettingsOpen by rememberSaveable { mutableStateOf(false) }
    var isCloudBackupOpen by remember { mutableStateOf(false) }
    var showQuickDriveExportDialog by remember { mutableStateOf(false) }
    var isStatsOpen by remember { mutableStateOf(false) }
    var wrappedStoryYear by remember { mutableStateOf<Int?>(null) }
    var autoWrappedPopupDismissedThisSession by remember { mutableStateOf(false) }
    var isAiPicksOpen by remember { mutableStateOf(false) }
    var isPlaylistsOpen by remember { mutableStateOf(false) }
    var isToolsOpen by remember { mutableStateOf(false) }
    var quickRateTarget by remember { mutableStateOf<MediaItem?>(null) }
    var detailItemId by rememberSaveable { mutableStateOf<String?>(null) }
    var editingItem by remember { mutableStateOf<MediaItem?>(null) }
    var episodePickerItem by remember { mutableStateOf<MediaItem?>(null) }
    var seasonPromptItem by remember { mutableStateOf<MediaItem?>(null) }
    var isExternalDragHovering by remember { mutableStateOf(false) }
    var liveSplitRatio by remember(savedSplitPaneRatio) { mutableFloatStateOf(savedSplitPaneRatio) }
    var isDraggingDivider by remember { mutableStateOf(false) }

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
                    if (result == SnackbarResult.ActionPerformed) {
                        when {
                            event.undoAction != null -> event.undoAction.invoke()
                            event.openCloudBackupOnAction -> isCloudBackupOpen = true
                        }
                    }
                }
                is VaultEvent.SeasonCompleted -> seasonPromptItem = event.item
                is VaultEvent.RequestQuickDriveExport -> showQuickDriveExportDialog = true
            }
        }
    }

    val allItems = (vaultState as? VaultUiState.Success)?.items.orEmpty()

    LaunchedEffect(deepLinkBucket, deepLinkItemId, allItems) {
        if (!deepLinkBucket.isNullOrBlank()) {
            setSelectedBucket(MediaBucket.fromValue(deepLinkBucket))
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
    val waitingItems = remember(allItems) { allItems.filter { it.bucket == MediaBucket.WAITING.value } }
    val returningWatchingItems = remember(watchingItems) { watchingItems.filter { it.isReturningTvSeries() } }
    val upNextItems = remember(allItems) { allItems.filter { it.bucket == MediaBucket.UP_NEXT.value } }
    val watchedItems = remember(allItems) { allItems.filter { it.bucket == MediaBucket.WATCHED.value } }
    val waitingUpdateCount = remember(waitingItems) { waitingItems.count { it.hasNewUpdate } }
    val armedReminderCount = remember(allItems) {
        allItems.count { it.airDateReminderEnabled && it.bucket != MediaBucket.WATCHED.value }
    }
    val activeDetailItem = detailItemId?.let { targetId -> allItems.firstOrNull { it.id == targetId } }
    val openDetailFor: (MediaItem) -> Unit = { item ->
        detailItemId = item.id
        viewModel.loadRichDetail(item)
    }
    val selectBucket: (MediaBucket) -> Unit = { bucket ->
        if (selectedBucket != bucket) {
            viewModel.clearSelection()
            setSelectedBucket(bucket)
        }
    }

    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val windowContainerSize = LocalWindowInfo.current.containerSize
    val windowWidthDp = with(density) { windowContainerSize.width.toDp().value }
    val windowHeightDp = with(density) { windowContainerSize.height.toDp().value }
    val isImeVisible = WindowInsets.isImeVisible
    val foldFeature by rememberFoldFeatureSnapshot()

    val layoutSpec = remember(
        windowWidthDp,
        windowHeightDp,
        windowContainerSize.width,
        windowContainerSize.height,
        isImeVisible,
        foldFeature
    ) {
        computeAdaptiveLayoutSpec(
            windowWidthDp = windowWidthDp,
            windowHeightDp = windowHeightDp,
            containerWidthPx = windowContainerSize.width,
            containerHeightPx = windowContainerSize.height,
            isImeVisible = isImeVisible,
            foldFeature = foldFeature
        )
    }
    val useNavRail = layoutSpec.useNavRail
    val isSplitPane = layoutSpec.isSplitPane

    LaunchedEffect(activeDetailItem?.id) {
        if (activeDetailItem != null && richDetailState.itemId != activeDetailItem.id) {
            viewModel.loadRichDetail(activeDetailItem)
        }
    }

    val dropTarget = remember(activity, viewModel) {
        object : DragAndDropTarget {
            override fun onStarted(event: DragAndDropEvent) {
                isExternalDragHovering = false
            }

            override fun onEntered(event: DragAndDropEvent) {
                isExternalDragHovering = true
            }

            override fun onExited(event: DragAndDropEvent) {
                isExternalDragHovering = false
            }

            override fun onEnded(event: DragAndDropEvent) {
                isExternalDragHovering = false
            }

            override fun onDrop(event: DragAndDropEvent): Boolean {
                isExternalDragHovering = false
                val androidEvent = event.toAndroidDragEvent()
                val permission = try {
                    activity?.requestDragAndDropPermissions(androidEvent)
                } catch (_: Exception) {
                    null
                }
                val extractedQuery = try {
                    extractQueryFromClipData(androidEvent.clipData)
                } finally {
                    permission?.release()
                }
                if (extractedQuery.isNotBlank()) {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    isSearchOpen = true
                    viewModel.prefillSearchFromDrop(extractedQuery)
                    return true
                }
                return false
            }
        }
    }

    AmbientGlassBackdrop {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .dragAndDropTarget(
                    shouldStartDragAndDrop = { event ->
                        val types = event.mimeTypes()
                        types.contains(ClipDescription.MIMETYPE_TEXT_PLAIN) ||
                            types.contains(ClipDescription.MIMETYPE_TEXT_URILIST)
                    },
                    target = dropTarget
                )
        ) {
            BackHandler(enabled = selectedItemIds.isNotEmpty() || (isSplitPane && activeDetailItem != null)) {
                if (selectedItemIds.isNotEmpty()) {
                    viewModel.clearSelection()
                } else {
                    detailItemId = null
                    viewModel.clearRichDetail()
                }
            }

            Row(modifier = Modifier.fillMaxSize()) {
                if (useNavRail) {
                    HomeNavigationRail(
                        selectedBucket = selectedBucket,
                        waitingUpdateCount = waitingUpdateCount,
                        onSelectBucket = selectBucket,
                        onOpenSearch = { isSearchOpen = true }
                    )
                }

                Scaffold(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    containerColor = Color.Transparent,
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                    topBar = {
                        HomeTopChrome(
                            totalTrackedCount = allItems.size,
                            watchedCount = watchedItems.size,
                            waitingUpdateCount = waitingUpdateCount,
                            showWaitingBanner = waitingUpdateCount > 0 && selectedBucket != MediaBucket.WAITING,
                            combinedSyncState = combinedSyncState,
                            onOpenTools = { isToolsOpen = true },
                            onTapSync = { viewModel.triggerManualCloudSync() },
                            onLongPressSyncSettings = { isCloudBackupOpen = true },
                            onOpenSettings = { isSettingsOpen = true },
                            onOpenSearch = { isSearchOpen = true },
                            onOpenWaitingTab = { setSelectedBucket(MediaBucket.WAITING) },
                            isCompact = layoutSpec.isCompactChrome
                        )
                    },
                    bottomBar = {
                        if (!useNavRail && !layoutSpec.hideBottomBarForIme) {
                            HomeBottomNavigationBar(
                                selectedBucket = selectedBucket,
                                waitingUpdateCount = waitingUpdateCount,
                                onSelectBucket = selectBucket
                            )
                        }
                    }
                ) { innerPadding ->
                    Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                        when (val state = vaultState) {
                            is VaultUiState.Loading -> {
                                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator(color = VaultCrimson)
                                }
                            }
                            is VaultUiState.Error -> {
                                Box(
                                    modifier = Modifier.fillMaxSize().padding(24.dp),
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
                                            text = stringResource(R.string.sync_error_title),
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
                                val activeTabItems = when (selectedBucket) {
                                    MediaBucket.WATCHING -> watchingItems
                                    MediaBucket.WAITING -> waitingItems
                                    MediaBucket.UP_NEXT -> upNextItems
                                    MediaBucket.WATCHED -> watchedItems
                                }.filter { item ->
                                    (selectedCategory == null || item.category == selectedCategory?.value) &&
                                        (selectedPlaylist == null || item.playlists.any {
                                            it.equals(selectedPlaylist, ignoreCase = true)
                                        })
                                }

                                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                                    val availableWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
                                    val availableWidthDp = maxWidth.value
                                    val effectiveTargetRatio = if (layoutSpec.hasVerticalSeparatingHinge && layoutSpec.verticalHingeSplitRatio != null) {
                                        layoutSpec.verticalHingeSplitRatio
                                    } else {
                                        clampSplitRatio(liveSplitRatio, availableWidthDp)
                                    }
                                    val animatedRatio by animateFloatAsState(
                                        targetValue = effectiveTargetRatio,
                                        animationSpec = spring(stiffness = 480f, dampingRatio = 0.85f),
                                        label = "split_pane_ratio"
                                    )
                                    val appliedListRatio = if (isDraggingDivider) effectiveTargetRatio else animatedRatio
                                    val activeHighlightId = if (isSplitPane) activeDetailItem?.id else null
                                    val useCompactCards = layoutSpec.isCompactWidth ||
                                        (isSplitPane && (availableWidthDp * appliedListRatio) < 400f)

                                    Row(modifier = Modifier.fillMaxSize()) {
                                        Box(
                                            modifier = if (isSplitPane) {
                                                Modifier.weight(appliedListRatio.coerceIn(0.25f, 0.75f)).fillMaxHeight()
                                            } else {
                                                Modifier.fillMaxSize()
                                            }
                                        ) {
                                            when (selectedBucket) {
                                                MediaBucket.WATCHING -> WatchingTab(
                                                    items = watchingItems,
                                                    selectedCategory = selectedCategory,
                                                    availableTags = sourceTags,
                                                    selectedPlaylist = selectedPlaylist,
                                                    availablePlaylists = mergedPlaylists,
                                                    selectedItemIds = selectedItemIds,
                                                    activeDetailItemId = activeHighlightId,
                                                    compactDensity = useCompactCards,
                                                    allVaultItems = allItems,
                                                    sharedSearchQuery = vaultSearchQuery,
                                                    onSharedSearchQueryChange = { vaultSearchQuery = it },
                                                    onJumpToBucket = selectBucket,
                                                    showLogEpHint = !onboardingLogEpHintDismissed,
                                                    onOpenAddTitle = { isSearchOpen = true },
                                                    onDismissLogEpHint = viewModel::dismissOnboardingLogEpHint,
                                                    onToggleSelection = viewModel::toggleSelection,
                                                    onSelectCategory = setSelectedCategory,
                                                onSelectPlaylist = { selectedPlaylist = it },
                                                onManagePlaylists = { isPlaylistsOpen = true },
                                                onPlusOneEp = {
                                                    if (!onboardingLogEpHintDismissed) {
                                                        viewModel.dismissOnboardingLogEpHint()
                                                    }
                                                    viewModel.incrementEpisode(it)
                                                },
                                                onMinusOneEp = { viewModel.decrementEpisode(it) },
                                                onOpenEpisodePicker = { episodePickerItem = it },
                                                onCardClick = openDetailFor,
                                                onEditDialogClick = { editingItem = it },
                                                onSaveInlineNote = { item, note -> viewModel.updateInlineMemoryNote(item, note) },
                                                onMoveToBucket = handleMoveToBucket,
                                                onDeleteItem = { viewModel.deleteItem(it) }
                                            )
                                            MediaBucket.WAITING -> WaitingTab(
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
                                                activeDetailItemId = activeHighlightId,
                                                compactDensity = useCompactCards,
                                                allVaultItems = allItems,
                                                sharedSearchQuery = vaultSearchQuery,
                                                onSharedSearchQueryChange = { vaultSearchQuery = it },
                                                onJumpToBucket = selectBucket,
                                                onToggleSelection = viewModel::toggleSelection,
                                                onSelectCategory = setSelectedCategory,
                                                onSelectPlaylist = { selectedPlaylist = it },
                                                onManagePlaylists = { isPlaylistsOpen = true },
                                                onCheckForReleases = { viewModel.checkWaitingForNewReleases(it) },
                                                onMoveToWatching = { viewModel.moveToBucket(it, MediaBucket.WATCHING) },
                                                onPlusOneEp = { viewModel.incrementEpisode(it) },
                                                onToggleAirDateReminder = { viewModel.toggleAirDateReminder(it) },
                                                onSetReminderTime = viewModel::setReminderTime,
                                                onToggleDayBeforeReminder = viewModel::setDayBeforeReminderEnabled,
                                                onBulkArmReminders = viewModel::bulkArmRemindersForDatedItems,
                                                onStatusMessage = viewModel::emitMessage,
                                                onCardClick = openDetailFor,
                                                onEditDialogClick = { editingItem = it },
                                                onSaveInlineNote = { item, note -> viewModel.updateInlineMemoryNote(item, note) },
                                                onMoveToBucket = handleMoveToBucket,
                                                onDeleteItem = { viewModel.deleteItem(it) }
                                            )
                                            MediaBucket.UP_NEXT -> UpNextTab(
                                                items = upNextItems,
                                                selectedCategory = selectedCategory,
                                                availableTags = sourceTags,
                                                selectedPlaylist = selectedPlaylist,
                                                availablePlaylists = mergedPlaylists,
                                                selectedItemIds = selectedItemIds,
                                                activeDetailItemId = activeHighlightId,
                                                compactDensity = useCompactCards,
                                                allVaultItems = allItems,
                                                sharedSearchQuery = vaultSearchQuery,
                                                onSharedSearchQueryChange = { vaultSearchQuery = it },
                                                onJumpToBucket = selectBucket,
                                                onToggleSelection = viewModel::toggleSelection,
                                                onSelectCategory = setSelectedCategory,
                                                onSelectPlaylist = { selectedPlaylist = it },
                                                onManagePlaylists = { isPlaylistsOpen = true },
                                                onStartWatching = { item ->
                                                    viewModel.moveToBucket(
                                                        item = item,
                                                        targetBucket = MediaBucket.WATCHING,
                                                        resetToStart = item.mediaType == "tv"
                                                    )
                                                },
                                                onTogglePin = { viewModel.togglePinned(it) },
                                                onCardClick = openDetailFor,
                                                onEditDialogClick = { editingItem = it },
                                                onSaveInlineNote = { item, note -> viewModel.updateInlineMemoryNote(item, note) },
                                                onMoveToBucket = handleMoveToBucket,
                                                onDeleteItem = { viewModel.deleteItem(it) }
                                            )
                                            MediaBucket.WATCHED -> WatchedTab(
                                                items = watchedItems,
                                                selectedCategory = selectedCategory,
                                                availableTags = sourceTags,
                                                selectedPlaylist = selectedPlaylist,
                                                availablePlaylists = mergedPlaylists,
                                                selectedItemIds = selectedItemIds,
                                                activeDetailItemId = activeHighlightId,
                                                compactDensity = useCompactCards,
                                                allVaultItems = allItems,
                                                sharedSearchQuery = vaultSearchQuery,
                                                onSharedSearchQueryChange = { vaultSearchQuery = it },
                                                onJumpToBucket = selectBucket,
                                                onToggleSelection = viewModel::toggleSelection,
                                                onSelectCategory = setSelectedCategory,
                                                onSelectPlaylist = { selectedPlaylist = it },
                                                onManagePlaylists = { isPlaylistsOpen = true },
                                                onRewatchClick = { viewModel.rewatchItem(it) },
                                                onCardClick = openDetailFor,
                                                onEditDialogClick = { editingItem = it },
                                                onSaveInlineNote = { item, note -> viewModel.updateInlineMemoryNote(item, note) },
                                                onMoveToBucket = handleMoveToBucket,
                                                onDeleteItem = { viewModel.deleteItem(it) }
                                            )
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
                                        ResizableSplitDivider(
                                            isLockedToHinge = layoutSpec.hasVerticalSeparatingHinge,
                                            onDragDeltaPx = { deltaPx ->
                                                isDraggingDivider = true
                                                val updated = clampSplitRatio(
                                                    requestedRatio = liveSplitRatio + (deltaPx / availableWidthPx),
                                                    availableWidthDp = availableWidthDp
                                                )
                                                if (kotlin.math.abs(updated - DEFAULT_SPLIT_PANE_RATIO) < 0.012f &&
                                                    kotlin.math.abs(liveSplitRatio - DEFAULT_SPLIT_PANE_RATIO) >= 0.012f
                                                ) {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                }
                                                liveSplitRatio = updated
                                            },
                                            onDragEnd = {
                                                isDraggingDivider = false
                                                val clamped = clampSplitRatio(liveSplitRatio, availableWidthDp)
                                                liveSplitRatio = clamped
                                                viewModel.setSplitPaneRatio(clamped)
                                            },
                                            onDoubleTapReset = {
                                                val resetRatio = clampSplitRatio(DEFAULT_SPLIT_PANE_RATIO, availableWidthDp)
                                                liveSplitRatio = resetRatio
                                                viewModel.setSplitPaneRatio(resetRatio)
                                            }
                                        )
                                        Box(
                                            modifier = Modifier
                                                .weight((1f - appliedListRatio).coerceIn(0.25f, 0.75f))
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
                                                    onOpenExistingItem = openDetailFor,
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
                                                            activeDetailItem, season, episodeCount, markWatched
                                                        )
                                                    },
                                                    onTogglePlaylist = { playlist ->
                                                        viewModel.toggleItemPlaylist(activeDetailItem, playlist)
                                                    },
                                                    onSavePersonalFeedback = { rating, review, seasonNotes ->
                                                        viewModel.updatePersonalFeedback(
                                                            activeDetailItem, rating, review, seasonNotes
                                                        )
                                                    },
                                                    onOpenQuickEdit = { editingItem = activeDetailItem },
                                                    showEmbeddedClose = true,
                                                    tabletopSplitFraction = layoutSpec.horizontalHingeTopFraction,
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
            }

            if (!isSplitPane && activeDetailItem != null) {
                TitleDetailSheet(
                    item = activeDetailItem,
                    detailState = richDetailState,
                    availablePlaylists = mergedPlaylists,
                    findExistingItem = { tmdbId, mediaType -> viewModel.findExistingItem(tmdbId, mediaType) },
                    onQuickAddSequel = { part -> viewModel.quickAddSequelToUpNext(part, activeDetailItem.sourceTag) },
                    onQuickAddSimilar = { candidate -> viewModel.quickAddCandidateToUpNext(candidate, activeDetailItem.sourceTag) },
                    onOpenExistingItem = openDetailFor,
                    onLoadSeasonEpisodes = { seasonNumber ->
                        viewModel.loadSeasonEpisodes(activeDetailItem.id, activeDetailItem.tmdbId, seasonNumber)
                    },
                    onJumpToEpisode = { season, episode ->
                        viewModel.setSeasonAndEpisode(activeDetailItem, season, episode)
                    },
                    onToggleEpisodeWatched = { season, episode ->
                        viewModel.toggleEpisodeWatched(activeDetailItem, season, episode)
                    },
                    onSetSeasonWatched = { season, episodeCount, markWatched ->
                        viewModel.setSeasonWatchedState(activeDetailItem, season, episodeCount, markWatched)
                    },
                    onTogglePlaylist = { playlist -> viewModel.toggleItemPlaylist(activeDetailItem, playlist) },
                    onSavePersonalFeedback = { rating, review, seasonNotes ->
                        viewModel.updatePersonalFeedback(activeDetailItem, rating, review, seasonNotes)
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

            DragDropOverlayScrim(visible = isExternalDragHovering)
        }
    }

    HomeModalHost(
        viewModel = viewModel,
        vaultState = vaultState,
        userEmail = userEmail,
        allItems = allItems,
        sourceTags = sourceTags,
        mergedPlaylists = mergedPlaylists,
        selectedPlaylist = selectedPlaylist,
        searchState = searchState,
        aiPicksState = aiPicksState,
        includeSpecials = includeSpecials,
        autoCheckReleases = autoCheckReleases,
        releaseNotificationsEnabled = releaseNotificationsEnabled,
        reminderHour = reminderHour,
        reminderMinute = reminderMinute,
        armedReminderCount = armedReminderCount,
        isTestingAirDateReminder = isTestingAirDateReminder,
        airDateTestStatus = airDateTestStatus,
        pinLockEnabled = pinLockEnabled ?: false,
        hasPinConfigured = hasPinConfigured,
        biometricEnabled = biometricEnabled,
        themePreset = themePreset,
        streamingRegion = streamingRegion,
        cloudBackupState = cloudBackupState,
        combinedSyncState = combinedSyncState,
        lastSeenWrappedYear = lastSeenWrappedYear,
        selectedWrappedTheme = selectedWrappedTheme,
        yearlyWatchGoals = yearlyWatchGoals,
        isSearchOpen = isSearchOpen,
        isSettingsOpen = isSettingsOpen,
        isCloudBackupOpen = isCloudBackupOpen,
        showQuickDriveExportDialog = showQuickDriveExportDialog,
        isStatsOpen = isStatsOpen,
        isAiPicksOpen = isAiPicksOpen,
        isPlaylistsOpen = isPlaylistsOpen,
        isToolsOpen = isToolsOpen,
        editingItem = editingItem,
        episodePickerItem = episodePickerItem,
        seasonPromptItem = seasonPromptItem,
        quickRateTarget = quickRateTarget,
        wrappedStoryYear = wrappedStoryYear,
        autoWrappedPopupDismissedThisSession = autoWrappedPopupDismissedThisSession,
        onSelectPlaylist = { selectedPlaylist = it },
        onOpenDetailFor = openDetailFor,
        onMoveToBucket = handleMoveToBucket,
        onCloseSearch = { isSearchOpen = false },
        onCloseSettings = { isSettingsOpen = false },
        onOpenCloudBackup = { isCloudBackupOpen = true },
        onCloseCloudBackup = { isCloudBackupOpen = false },
        onDismissQuickDriveExport = { showQuickDriveExportDialog = false },
        onCloseStats = { isStatsOpen = false },
        onOpenStats = { isStatsOpen = true },
        onOpenAiPicks = { isAiPicksOpen = true },
        onCloseAiPicks = { isAiPicksOpen = false },
        onOpenPlaylists = { isPlaylistsOpen = true },
        onClosePlaylists = { isPlaylistsOpen = false },
        onCloseTools = { isToolsOpen = false },
        onDismissEdit = { editingItem = null },
        onDismissEpisodePicker = { episodePickerItem = null },
        onDismissSeasonPrompt = { seasonPromptItem = null },
        onDismissQuickRate = { quickRateTarget = null },
        onSetWrappedStoryYear = { wrappedStoryYear = it },
        onDismissAutoWrappedPopup = { autoWrappedPopupDismissedThisSession = true },
        onLockNow = onLockNow,
        onSignOut = onSignOut
    )
}
