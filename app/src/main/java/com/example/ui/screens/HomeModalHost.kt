package com.example.ui.screens

import android.widget.Toast
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.credentials.CredentialManager
import com.example.R
import com.example.data.backup.WrappedAnalytics
import com.example.data.backup.WrappedCardTheme
import com.example.model.MediaBucket
import com.example.model.MediaItem
import com.example.ui.AccountDeletionStep
import com.example.ui.AiPicksUiState
import com.example.ui.BackupExportDestination
import com.example.ui.CloudBackupUiState
import com.example.ui.CombinedSyncBadgeState
import com.example.ui.SearchUiState
import com.example.ui.VaultEvent
import com.example.ui.VaultUiState
import com.example.ui.WatchVaultViewModel
import com.example.ui.auth.reauthenticateWithGoogle
import com.example.ui.components.AiPicksSheet
import com.example.ui.components.EditItemDialog
import com.example.ui.components.EpisodePickerSheet
import com.example.ui.components.PlaylistsSheet
import com.example.ui.components.QuickRateDialog
import com.example.ui.components.SecureBackupExportDialog
import com.example.ui.components.TmdbSearchOverlay
import com.example.ui.components.VaultStatsSheet
import com.example.ui.components.VaultToolsSheet
import com.example.ui.components.YearlyWrappedRevealPopup
import com.example.ui.components.YearlyWrappedStoryDialog
import com.example.ui.components.frostedDialogContainerColor
import com.example.ui.theme.VaultEmerald
import com.example.ui.theme.VaultIndigo
import com.example.ui.theme.VaultTextPrimary
import com.example.ui.theme.VaultTextSecondary
import com.example.ui.theme.VaultThemePreset
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.util.Calendar

@Composable
internal fun HomeModalHost(
    viewModel: WatchVaultViewModel,
    vaultState: VaultUiState,
    userEmail: String?,
    allItems: List<MediaItem>,
    sourceTags: List<String>,
    mergedPlaylists: List<String>,
    selectedPlaylist: String?,
    searchState: SearchUiState,
    aiPicksState: AiPicksUiState,
    includeSpecials: Boolean,
    autoCheckReleases: Boolean,
    releaseNotificationsEnabled: Boolean,
    reminderHour: Int,
    reminderMinute: Int,
    armedReminderCount: Int,
    isTestingAirDateReminder: Boolean,
    airDateTestStatus: String?,
    pinLockEnabled: Boolean,
    hasPinConfigured: Boolean,
    biometricEnabled: Boolean,
    themePreset: VaultThemePreset,
    streamingRegion: String,
    cloudBackupState: CloudBackupUiState,
    combinedSyncState: CombinedSyncBadgeState,
    lastSeenWrappedYear: Int?,
    selectedWrappedTheme: WrappedCardTheme,
    yearlyWatchGoals: Map<Int, Pair<Int, Int>> = emptyMap(),
    isSearchOpen: Boolean,
    isSettingsOpen: Boolean,
    isCloudBackupOpen: Boolean,
    showQuickDriveExportDialog: Boolean,
    isStatsOpen: Boolean,
    isAiPicksOpen: Boolean,
    isPlaylistsOpen: Boolean,
    isToolsOpen: Boolean,
    editingItem: MediaItem?,
    episodePickerItem: MediaItem?,
    seasonPromptItem: MediaItem?,
    quickRateTarget: MediaItem?,
    wrappedStoryYear: Int?,
    autoWrappedPopupDismissedThisSession: Boolean,
    onSelectPlaylist: (String?) -> Unit,
    onOpenDetailFor: (MediaItem) -> Unit,
    onMoveToBucket: (MediaItem, MediaBucket) -> Unit,
    onCloseSearch: () -> Unit,
    onCloseSettings: () -> Unit,
    onOpenCloudBackup: () -> Unit,
    onCloseCloudBackup: () -> Unit,
    onDismissQuickDriveExport: () -> Unit,
    onCloseStats: () -> Unit,
    onOpenStats: () -> Unit,
    onOpenAiPicks: () -> Unit,
    onCloseAiPicks: () -> Unit,
    onOpenPlaylists: () -> Unit,
    onClosePlaylists: () -> Unit,
    onCloseTools: () -> Unit,
    onDismissEdit: () -> Unit,
    onDismissEpisodePicker: () -> Unit,
    onDismissSeasonPrompt: () -> Unit,
    onDismissQuickRate: () -> Unit,
    onSetWrappedStoryYear: (Int?) -> Unit,
    onDismissAutoWrappedPopup: () -> Unit,
    onLockNow: () -> Unit,
    onSignOut: () -> Unit
) {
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
                    candidate, details, bucket, category, tag, note, season, episode
                )
                onCloseSearch()
                viewModel.clearSearch()
            },
            onClose = {
                onCloseSearch()
                viewModel.clearSearch()
            }
        )
    }

    if (isSettingsOpen) {
        val settingsContext = LocalContext.current
        val deletionScope = rememberCoroutineScope()
        val credentialManager = remember(settingsContext) { CredentialManager.create(settingsContext) }
        var isDeletingAccount by remember { mutableStateOf(false) }
        var accountDeletionStep by remember { mutableStateOf<AccountDeletionStep?>(null) }
        var accountDeletionError by remember { mutableStateOf<String?>(null) }
        var driveBackupCleanupError by remember { mutableStateOf<String?>(null) }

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
            pinLockEnabled = pinLockEnabled,
            hasPinConfigured = hasPinConfigured,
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
            onUpdatePin = { newPin -> viewModel.updatePin(newPin, enableLock = null) },
            onCreatePinAndEnableLock = { newPin -> viewModel.updatePin(newPin, enableLock = true) },
            onRemovePin = { viewModel.removePinAndDisableLock() },
            onLockNow = {
                onCloseSettings()
                onLockNow()
            },
            cloudBackupState = cloudBackupState,
            onOpenCloudBackupSettings = onOpenCloudBackup,
            isDeletingAccount = isDeletingAccount,
            accountDeletionStep = accountDeletionStep,
            accountDeletionError = accountDeletionError,
            driveBackupCleanupError = driveBackupCleanupError,
            onDeleteAccountConfirmed = { deleteDriveBackups ->
                if (!isDeletingAccount) {
                    isDeletingAccount = true
                    accountDeletionError = null
                    driveBackupCleanupError = null
                    accountDeletionStep = null
                    deletionScope.launch {
                        viewModel.deleteAccount(
                            deleteDriveBackups = deleteDriveBackups,
                            reauthenticate = {
                                reauthenticateWithGoogle(settingsContext, credentialManager)
                            },
                            onProgressStep = { step -> accountDeletionStep = step },
                            onDriveCleanupError = { msg ->
                                isDeletingAccount = false
                                accountDeletionStep = null
                                driveBackupCleanupError = msg
                            },
                            onSuccess = {
                                isDeletingAccount = false
                                accountDeletionStep = null
                                Toast.makeText(
                                    settingsContext,
                                    settingsContext.getString(R.string.account_delete_done),
                                    Toast.LENGTH_LONG
                                ).show()
                                onCloseSettings()
                            },
                            onError = { msg ->
                                isDeletingAccount = false
                                accountDeletionStep = null
                                accountDeletionError = msg
                            }
                        )
                    }
                }
            },
            onDismissAccountDeletionFeedback = {
                accountDeletionError = null
                driveBackupCleanupError = null
            },
            onSignOut = {
                onCloseSettings()
                onSignOut()
            },
            onBack = onCloseSettings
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
            onBack = onCloseCloudBackup
        )
    }

    if (showQuickDriveExportDialog) {
        SecureBackupExportDialog(
            destination = BackupExportDestination.DRIVE,
            defaultEncryptEnabled = cloudBackupState.defaultEncryptEnabled,
            defaultPassphraseHint = cloudBackupState.passphraseHint,
            onDismiss = onDismissQuickDriveExport,
            onConfirmExport = { includePlaylistsAndTags, passphrase, hint ->
                onDismissQuickDriveExport()
                viewModel.exportBackupWithOptions(
                    destination = BackupExportDestination.DRIVE,
                    includePlaylistsAndTags = includePlaylistsAndTags,
                    passphrase = passphrase,
                    passphraseHint = hint
                )
            }
        )
    }

    if (editingItem != null) {
        EditItemDialog(
            item = editingItem,
            availableTags = sourceTags,
            availablePlaylists = mergedPlaylists,
            onDismiss = onDismissEdit,
            onSave = { season, episode, note, category, tag, playlists ->
                viewModel.updateProgressManually(
                    item = editingItem,
                    season = season,
                    episode = episode,
                    memoryNote = note,
                    category = category,
                    sourceTag = tag,
                    playlists = playlists
                )
                onDismissEdit()
            }
        )
    }

    if (episodePickerItem != null) {
        EpisodePickerSheet(
            item = episodePickerItem,
            onSelectEpisode = { season, episode ->
                viewModel.setSeasonAndEpisode(episodePickerItem, season, episode)
            },
            onDismiss = onDismissEpisodePicker
        )
    }

    if (isAiPicksOpen) {
        AiPicksSheet(
            uiState = aiPicksState,
            findExistingItem = { tmdbId, mediaType ->
                viewModel.findExistingItem(tmdbId, mediaType)
            },
            onGeneratePicks = viewModel::generateAiPicks,
            onQuickAddPick = { candidate -> viewModel.quickAddCandidateToUpNext(candidate) },
            onOpenExistingItem = { existing ->
                onCloseAiPicks()
                onOpenDetailFor(existing)
            },
            onDismiss = onCloseAiPicks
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
            onApplyPlaylistFilter = onSelectPlaylist,
            onOpenItemDetail = { item ->
                onClosePlaylists()
                onOpenDetailFor(item)
            },
            onDismiss = onClosePlaylists
        )
    }

    if (isStatsOpen) {
        VaultStatsSheet(
            items = allItems,
            selectedWrappedTheme = selectedWrappedTheme,
            yearlyWatchGoals = yearlyWatchGoals,
            onSaveWatchGoals = viewModel::setYearlyWatchGoals,
            onSelectWrappedTheme = { viewModel.setPreferredWrappedTheme(it.storageKey) },
            onPlayWrappedStory = { year ->
                onCloseStats()
                onSetWrappedStoryYear(year)
            },
            onDismiss = onCloseStats
        )
    }

    val autoWrapYear = remember(allItems, lastSeenWrappedYear, autoWrappedPopupDismissedThisSession, vaultState) {
        val seen = lastSeenWrappedYear
        if (seen == null || autoWrappedPopupDismissedThisSession || vaultState !is VaultUiState.Success) {
            null
        } else {
            WrappedAnalytics.resolveAutoWrappedYear(items = allItems, lastSeenWrappedYear = seen)
        }
    }

    if (autoWrapYear != null &&
        wrappedStoryYear == null &&
        !isSettingsOpen &&
        !isCloudBackupOpen &&
        !isStatsOpen &&
        !isToolsOpen &&
        quickRateTarget == null
    ) {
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
                onDismissAutoWrappedPopup()
                viewModel.markWrappedYearSeen(autoWrapYear)
                onSetWrappedStoryYear(autoWrapYear)
            },
            onDismiss = {
                onDismissAutoWrappedPopup()
                viewModel.markWrappedYearSeen(autoWrapYear)
            }
        )
    }

    if (wrappedStoryYear != null) {
        YearlyWrappedStoryDialog(
            items = allItems,
            initialYear = wrappedStoryYear,
            selectedTheme = selectedWrappedTheme,
            onSelectTheme = { viewModel.setPreferredWrappedTheme(it.storageKey) },
            onDismiss = { onSetWrappedStoryYear(null) }
        )
    }

    if (seasonPromptItem != null) {
        val isReturning = seasonPromptItem.seriesStatus.equals("Returning Series", ignoreCase = true) ||
            seasonPromptItem.seriesStatus.equals("In Production", ignoreCase = true)
        val recommendedBucket = if (isReturning) MediaBucket.WAITING else MediaBucket.WATCHED
        val promptTitle = if (isReturning) {
            stringResource(R.string.season_prompt_caught_up_title)
        } else {
            stringResource(R.string.season_prompt_complete_title)
        }
        val promptBody = if (isReturning) {
            stringResource(R.string.season_prompt_caught_up_body, seasonPromptItem.title)
        } else {
            stringResource(R.string.season_prompt_complete_body, seasonPromptItem.title)
        }
        AlertDialog(
            onDismissRequest = onDismissSeasonPrompt,
            containerColor = frostedDialogContainerColor(),
            title = { Text(promptTitle, color = VaultTextPrimary) },
            text = { Text(promptBody, color = VaultTextSecondary) },
            confirmButton = {
                Button(
                    onClick = {
                        onMoveToBucket(seasonPromptItem, recommendedBucket)
                        onDismissSeasonPrompt()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isReturning) VaultIndigo else VaultEmerald,
                        contentColor = VaultTextPrimary
                    )
                ) {
                    Text(
                        stringResource(
                            if (isReturning) R.string.season_prompt_move_waiting
                            else R.string.season_prompt_move_watched
                        )
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissSeasonPrompt) {
                    Text(stringResource(R.string.season_prompt_keep_watching), color = VaultTextSecondary)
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
            onOpenAiPicks = onOpenAiPicks,
            onOpenPlaylists = onOpenPlaylists,
            onOpenStats = onOpenStats,
            onOpenWrapped = { onSetWrappedStoryYear(currentYear) },
            onOpenCloudBackup = onOpenCloudBackup,
            onDismiss = onCloseTools
        )
    }

    if (quickRateTarget != null) {
        QuickRateDialog(
            item = quickRateTarget,
            onSave = { rating, note ->
                viewModel.updatePersonalFeedback(
                    item = quickRateTarget,
                    personalRating = rating,
                    personalReview = note.ifBlank { quickRateTarget.personalReview },
                    seasonNotes = quickRateTarget.seasonNotes
                )
                onDismissQuickRate()
            },
            onSkip = onDismissQuickRate
        )
    }
}
