package com.example.ui.controllers

import android.app.Activity
import android.content.Intent
import com.example.data.backup.BackupIntegrityException
import com.example.data.backup.BackupParseOutcome
import com.example.data.backup.BackupService
import com.example.data.backup.CloudBackupWorker
import com.example.data.backup.DriveAuthManager
import com.example.data.backup.DriveAuthOutcome
import com.example.data.backup.DriveBackupService
import com.example.data.backup.DriveSnapshotSummary
import com.example.data.backup.DriveUnauthorizedException
import com.example.data.backup.InvalidPassphraseException
import com.example.data.backup.WatchVaultBackupBundle
import com.example.data.firestore.MediaRepository
import com.example.data.preferences.UserPreferencesRepository
import com.example.model.MediaItem
import com.example.model.SyncedPreferences
import com.example.notifications.AirDateReminderScheduler
import com.example.ui.BackupExportDestination
import com.example.ui.BackupHistoryFilter
import com.example.ui.CloudBackupUiState
import com.example.ui.PendingEncryptedImport
import com.example.ui.PendingRestorePreview
import com.example.ui.VaultEvent
import com.example.widget.WidgetSnapshotStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Owns Google Drive cloud backup authorization, snapshot upload/download/prune/delete,
 * encrypted backup export/import, and restore diff previews.
 */
class CloudBackupController(
    private val scope: CoroutineScope,
    private val mediaRepository: MediaRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val driveBackupService: DriveBackupService,
    private val currentUserId: String,
    private val getCurrentItems: () -> List<MediaItem>,
    private val getSyncedPreferences: () -> SyncedPreferences,
    private val getReminderHour: () -> Int,
    private val getReminderMinute: () -> Int,
    private val getDayBeforeReminderEnabled: () -> Boolean,
    private val emitEvent: suspend (VaultEvent) -> Unit
) {
    private val _cloudBackupState = MutableStateFlow(CloudBackupUiState())
    val cloudBackupState: StateFlow<CloudBackupUiState> = _cloudBackupState.asStateFlow()

    private var cachedDriveToken: String? = null
    private var pendingDriveAction: PendingDriveAction? = null

    private data class QuadBackupConnection(
        val connected: Boolean,
        val lastMillis: Long?,
        val autoEnabled: Boolean,
        val lastStatus: String
    )

    private data class QuadBackupPolicy(
        val retentionLimit: Int,
        val defaultEncrypt: Boolean,
        val allowUnencryptedAuto: Boolean,
        val passphraseHint: String
    )

    private sealed interface PendingDriveAction {
        data object ConnectAndList : PendingDriveAction
        data object UploadAndRefresh : PendingDriveAction
        data class UploadBackup(
            val includePlaylistsAndTags: Boolean,
            val passphrase: String?,
            val passphraseHint: String?
        ) : PendingDriveAction
        data class DownloadAndRestore(val snapshot: DriveSnapshotSummary) : PendingDriveAction
        data class DeleteSnapshot(val snapshot: DriveSnapshotSummary) : PendingDriveAction
        data object PruneOldSnapshots : PendingDriveAction
    }

    fun startObservingPreferences() {
        scope.launch {
            val connectionFlow = combine(
                preferencesRepository.driveBackupConnected,
                preferencesRepository.lastCloudBackupMillis,
                preferencesRepository.autoCloudBackupEnabled,
                preferencesRepository.lastAutoBackupStatus
            ) { connected, lastMillis, autoEnabled, lastStatus ->
                QuadBackupConnection(connected, lastMillis, autoEnabled, lastStatus)
            }
            val policyFlow = combine(
                preferencesRepository.backupRetentionLimit,
                preferencesRepository.defaultEncryptBackups,
                preferencesRepository.allowUnencryptedAutoBackup,
                preferencesRepository.backupPassphraseHint
            ) { limit, defaultEnc, allowUnencAuto, hint ->
                QuadBackupPolicy(limit, defaultEnc, allowUnencAuto, hint)
            }
            combine(connectionFlow, policyFlow) { conn, policy -> conn to policy }
                .collect { (conn, policy) ->
                    _cloudBackupState.value = _cloudBackupState.value.copy(
                        isDriveConnected = conn.connected,
                        lastCloudBackupMillis = conn.lastMillis,
                        autoSyncEnabled = conn.autoEnabled,
                        lastAutoBackupStatus = conn.lastStatus,
                        retentionLimit = policy.retentionLimit,
                        defaultEncryptEnabled = policy.defaultEncrypt,
                        allowUnencryptedAutoBackup = policy.allowUnencryptedAuto,
                        passphraseHint = policy.passphraseHint
                    )
                    if (conn.connected && _cloudBackupState.value.snapshots.isEmpty() && !_cloudBackupState.value.isSyncingDrive) {
                        refreshDriveSnapshots(promptConsentIfNeeded = false)
                    }
                }
        }
    }

    fun exportBackupJson(): String = BackupService.serializeToJson(getCurrentItems())

    fun importBackupJson(jsonText: String) {
        beginImportFromJson(jsonText = jsonText, sourceLabel = "Imported JSON Backup")
    }

    fun connectGoogleDrive() {
        refreshDriveSnapshots(promptConsentIfNeeded = true)
    }

    fun refreshDriveSnapshots(promptConsentIfNeeded: Boolean = true) {
        scope.launch {
            _cloudBackupState.value = _cloudBackupState.value.copy(
                isSyncingDrive = true,
                driveError = null
            )
            val token = obtainDriveToken(
                promptConsentIfNeeded = promptConsentIfNeeded,
                actionOnConsent = PendingDriveAction.ConnectAndList
            )
            if (token == null) {
                _cloudBackupState.value = _cloudBackupState.value.copy(isSyncingDrive = false)
                return@launch
            }
            fetchDriveSnapshotsWithRetry(token, promptConsentIfNeeded)
        }
    }

    private suspend fun fetchDriveSnapshotsWithRetry(
        initialToken: String,
        promptConsentIfNeeded: Boolean
    ) {
        val result = driveBackupService.listSnapshots(initialToken)
        result.onSuccess { list ->
            preferencesRepository.setDriveBackupConnected(true)
            _cloudBackupState.value = _cloudBackupState.value.copy(
                isDriveConnected = true,
                isSyncingDrive = false,
                snapshots = list,
                driveError = null
            )
        }.onFailure { err ->
            if (err is DriveUnauthorizedException) {
                DriveAuthManager.clearCachedToken(preferencesRepository.appContext, initialToken)
                cachedDriveToken = null
                if (promptConsentIfNeeded) {
                    val refreshed = obtainDriveToken(
                        promptConsentIfNeeded = true,
                        actionOnConsent = PendingDriveAction.ConnectAndList
                    )
                    if (refreshed != null) {
                        driveBackupService.listSnapshots(refreshed)
                            .onSuccess { list ->
                                preferencesRepository.setDriveBackupConnected(true)
                                _cloudBackupState.value = _cloudBackupState.value.copy(
                                    isDriveConnected = true,
                                    isSyncingDrive = false,
                                    snapshots = list,
                                    driveError = null
                                )
                                return
                            }
                    }
                } else {
                    preferencesRepository.setDriveBackupConnected(false)
                }
            }
            _cloudBackupState.value = _cloudBackupState.value.copy(
                isSyncingDrive = false,
                driveError = err.localizedMessage ?: "Could not load Google Drive backups"
            )
        }
    }

    fun disconnectGoogleDrive() {
        scope.launch {
            val token = cachedDriveToken
            cachedDriveToken = null
            pendingDriveAction = null
            CloudBackupWorker.cancel(preferencesRepository.appContext)
            DriveAuthManager.clearCachedToken(preferencesRepository.appContext, token)
            preferencesRepository.setDriveBackupConnected(false)
            preferencesRepository.setAutoCloudBackupEnabled(false)
            preferencesRepository.setLastAutoBackupStatus("")
            _cloudBackupState.value = _cloudBackupState.value.copy(
                isDriveConnected = false,
                autoSyncEnabled = false,
                lastAutoBackupStatus = "",
                snapshots = emptyList(),
                driveError = null
            )
            emitEvent(VaultEvent.Message("Disconnected Google Drive cloud backup"))
        }
    }

    fun setAutoCloudBackupEnabled(enabled: Boolean) {
        scope.launch {
            preferencesRepository.setAutoCloudBackupEnabled(enabled)
            val appCtx = preferencesRepository.appContext
            if (enabled) {
                if (!_cloudBackupState.value.isDriveConnected) {
                    emitEvent(VaultEvent.Message("Connect Google Drive to start daily Wi-Fi backups"))
                    return@launch
                }
                CloudBackupWorker.scheduleDailyWifi(appCtx)
                val state = _cloudBackupState.value
                if (!BackupService.canRunUnattendedAutoBackup(true, state.defaultEncryptEnabled, state.allowUnencryptedAutoBackup)) {
                    preferencesRepository.setLastAutoBackupStatus(CloudBackupWorker.STATUS_PAUSED_ENCRYPTION)
                    emitEvent(VaultEvent.Message("Daily backup paused while default encryption requires a passphrase"))
                } else {
                    preferencesRepository.setLastAutoBackupStatus("Daily Wi-Fi backup scheduled (every 24h)")
                    emitEvent(VaultEvent.Message("Daily Wi-Fi cloud backup enabled"))
                }
            } else {
                CloudBackupWorker.cancel(appCtx)
                preferencesRepository.setLastAutoBackupStatus("Daily auto-backup turned off")
                emitEvent(VaultEvent.Message("Daily cloud backup paused"))
            }
        }
    }

    fun setBackupRetentionLimit(limit: Int) {
        scope.launch {
            preferencesRepository.setBackupRetentionLimit(limit)
            val label = if (limit <= 0) "Unlimited" else "Latest $limit snapshots"
            emitEvent(VaultEvent.Message("Backup retention set to $label"))
        }
    }

    fun setDefaultEncryptBackups(enabled: Boolean) {
        scope.launch {
            preferencesRepository.setDefaultEncryptBackups(enabled)
            if (enabled && _cloudBackupState.value.autoSyncEnabled && !_cloudBackupState.value.allowUnencryptedAutoBackup) {
                preferencesRepository.setLastAutoBackupStatus(CloudBackupWorker.STATUS_PAUSED_ENCRYPTION)
            } else if (!enabled && _cloudBackupState.value.autoSyncEnabled && _cloudBackupState.value.lastAutoBackupStatus == CloudBackupWorker.STATUS_PAUSED_ENCRYPTION) {
                preferencesRepository.setLastAutoBackupStatus("Daily Wi-Fi backup scheduled (every 24h)")
            }
        }
    }

    fun setAllowUnencryptedAutoBackup(allowed: Boolean) {
        scope.launch {
            preferencesRepository.setAllowUnencryptedAutoBackup(allowed)
            if (_cloudBackupState.value.autoSyncEnabled) {
                if (allowed) {
                    CloudBackupWorker.scheduleDailyWifi(preferencesRepository.appContext)
                    preferencesRepository.setLastAutoBackupStatus("Daily Wi-Fi backup scheduled (verified JSON)")
                } else if (_cloudBackupState.value.defaultEncryptEnabled) {
                    preferencesRepository.setLastAutoBackupStatus(CloudBackupWorker.STATUS_PAUSED_ENCRYPTION)
                }
            }
        }
    }

    fun setBackupPassphraseHint(hint: String) {
        scope.launch {
            val clean = hint.trim().take(UserPreferencesRepository.MAX_PASSPHRASE_HINT_LENGTH)
            preferencesRepository.setBackupPassphraseHint(clean)
            emitEvent(
                VaultEvent.Message(
                    if (clean.isEmpty()) "Passphrase hint cleared" else "Passphrase hint saved"
                )
            )
        }
    }

    fun setBackupHistoryFilter(filter: BackupHistoryFilter) {
        _cloudBackupState.value = _cloudBackupState.value.copy(historyFilter = filter)
    }

    fun pruneOldSnapshotsNow() {
        val currentState = _cloudBackupState.value
        val toPrune = BackupService.selectSnapshotsToPrune(currentState.snapshots, currentState.retentionLimit)
        if (toPrune.isEmpty() || currentState.isPruningSnapshots) return
        scope.launch {
            _cloudBackupState.value = _cloudBackupState.value.copy(isPruningSnapshots = true, driveError = null)
            val token = obtainDriveToken(
                promptConsentIfNeeded = true,
                actionOnConsent = PendingDriveAction.PruneOldSnapshots
            )
            if (token == null) {
                _cloudBackupState.value = _cloudBackupState.value.copy(isPruningSnapshots = false)
                return@launch
            }
            val prunedIds = mutableSetOf<String>()
            var hitAuthError = false
            for (snap in toPrune) {
                val res = driveBackupService.deleteSnapshot(token, snap.fileId)
                res.onSuccess {
                    prunedIds.add(snap.fileId)
                }.onFailure { err ->
                    if (err is DriveUnauthorizedException) {
                        hitAuthError = true
                    }
                }
                if (hitAuthError) break
            }
            if (hitAuthError) {
                DriveAuthManager.clearCachedToken(preferencesRepository.appContext, token)
                cachedDriveToken = null
                _cloudBackupState.value = _cloudBackupState.value.copy(
                    isPruningSnapshots = false,
                    driveError = "Google Drive access expired. Reconnect to clean up old snapshots."
                )
                return@launch
            }
            _cloudBackupState.value = _cloudBackupState.value.copy(
                isPruningSnapshots = false,
                snapshots = _cloudBackupState.value.snapshots.filterNot { prunedIds.contains(it.fileId) }
            )
            emitEvent(VaultEvent.Message("Cleaned up ${prunedIds.size} older snapshot(s)"))
        }
    }

    fun exportBackupWithOptions(
        destination: BackupExportDestination,
        includePlaylistsAndTags: Boolean,
        passphrase: String?,
        passphraseHint: String? = null
    ) {
        scope.launch {
            val items = getCurrentItems()
            val prefs = getSyncedPreferences()
            val effectiveHint = (passphraseHint ?: _cloudBackupState.value.passphraseHint)
                .trim()
                .take(UserPreferencesRepository.MAX_PASSPHRASE_HINT_LENGTH)
                .takeIf { it.isNotEmpty() && !passphrase.isNullOrEmpty() }
            val bundle = WatchVaultBackupBundle(
                items = items,
                sourceTags = if (includePlaylistsAndTags) {
                    prefs.sourceTags.ifEmpty { SyncedPreferences.DEFAULT_TAGS }
                } else emptyList(),
                customPlaylists = if (includePlaylistsAndTags) {
                    prefs.customPlaylists
                } else emptyList(),
                exportedAtMillis = System.currentTimeMillis()
            )

            when (destination) {
                BackupExportDestination.DRIVE -> {
                    _cloudBackupState.value = _cloudBackupState.value.copy(
                        isUploadingToDrive = true,
                        driveError = null
                    )
                    val token = obtainDriveToken(
                        promptConsentIfNeeded = true,
                        actionOnConsent = PendingDriveAction.UploadBackup(includePlaylistsAndTags, passphrase, effectiveHint)
                    )
                    if (token == null) {
                        _cloudBackupState.value = _cloudBackupState.value.copy(isUploadingToDrive = false)
                        return@launch
                    }
                    performDriveUpload(token, bundle, includePlaylistsAndTags, passphrase, effectiveHint)
                }
                BackupExportDestination.SAVE_FILE, BackupExportDestination.SHARE -> {
                    _cloudBackupState.value = _cloudBackupState.value.copy(isExportingFile = true)
                    val artifact = withContext(Dispatchers.Default) {
                        BackupService.serializeSecureBundle(bundle, passphrase, effectiveHint)
                    }
                    _cloudBackupState.value = _cloudBackupState.value.copy(
                        isExportingFile = false,
                        pendingSaveArtifact = if (destination == BackupExportDestination.SAVE_FILE) artifact else null,
                        pendingShareArtifact = if (destination == BackupExportDestination.SHARE) artifact else null
                    )
                }
            }
        }
    }

    fun triggerManualCloudSync() {
        val state = _cloudBackupState.value
        if (state.isUploadingToDrive || state.isSyncingDrive || state.isPruningSnapshots) return

        scope.launch {
            if (!state.isDriveConnected) {
                val token = obtainDriveToken(
                    promptConsentIfNeeded = true,
                    actionOnConsent = PendingDriveAction.UploadAndRefresh
                )
                if (token == null) return@launch
                preferencesRepository.setDriveBackupConnected(true)
                _cloudBackupState.value = _cloudBackupState.value.copy(isDriveConnected = true, driveError = null)
            }

            if (_cloudBackupState.value.defaultEncryptEnabled) {
                emitEvent(VaultEvent.RequestQuickDriveExport)
                return@launch
            }

            _cloudBackupState.value = _cloudBackupState.value.copy(
                isUploadingToDrive = true,
                isSyncingDrive = true,
                driveError = null
            )
            val token = obtainDriveToken(
                promptConsentIfNeeded = true,
                actionOnConsent = PendingDriveAction.UploadAndRefresh
            )
            if (token == null) {
                _cloudBackupState.value = _cloudBackupState.value.copy(
                    isUploadingToDrive = false,
                    isSyncingDrive = false
                )
                return@launch
            }

            val prefs = getSyncedPreferences()
            val bundle = WatchVaultBackupBundle(
                items = getCurrentItems(),
                sourceTags = prefs.sourceTags.ifEmpty { SyncedPreferences.DEFAULT_TAGS },
                customPlaylists = prefs.customPlaylists,
                exportedAtMillis = System.currentTimeMillis()
            )
            performDriveUpload(
                token = token,
                bundle = bundle,
                includePlaylistsAndTags = true,
                passphrase = null,
                passphraseHint = null,
                refreshHistoryAfterUpload = true
            )
        }
    }

    private suspend fun performDriveUpload(
        token: String,
        bundle: WatchVaultBackupBundle,
        includePlaylistsAndTags: Boolean,
        passphrase: String?,
        passphraseHint: String?,
        refreshHistoryAfterUpload: Boolean = false
    ) {
        val artifact = withContext(Dispatchers.Default) {
            BackupService.serializeSecureBundle(bundle, passphrase, passphraseHint)
        }
        driveBackupService.uploadSnapshot(token, artifact)
            .onSuccess { summary ->
                val now = System.currentTimeMillis()
                preferencesRepository.setDriveBackupConnected(true)
                preferencesRepository.setLastCloudBackupMillis(now)

                val remoteList = if (refreshHistoryAfterUpload) {
                    driveBackupService.listSnapshots(token).getOrNull() ?: _cloudBackupState.value.snapshots
                } else {
                    _cloudBackupState.value.snapshots
                }
                val combinedList = (listOf(summary) + remoteList)
                    .distinctBy { it.fileId }

                val limit = _cloudBackupState.value.retentionLimit
                val prunedIds = mutableSetOf<String>()
                if (limit > 0) {
                    val toDelete = BackupService.selectSnapshotsToPrune(combinedList, limit)
                    for (old in toDelete) {
                        if (driveBackupService.deleteSnapshot(token, old.fileId).isSuccess) {
                            prunedIds.add(old.fileId)
                        }
                    }
                }
                val updatedList = combinedList.filterNot { prunedIds.contains(it.fileId) }
                if (_cloudBackupState.value.autoSyncEnabled) {
                    CloudBackupWorker.scheduleDailyWifi(preferencesRepository.appContext)
                }
                _cloudBackupState.value = _cloudBackupState.value.copy(
                    isDriveConnected = true,
                    lastCloudBackupMillis = now,
                    isUploadingToDrive = false,
                    isSyncingDrive = false,
                    snapshots = updatedList,
                    driveError = null
                )
                val encLabel = if (artifact.encrypted) "encrypted " else ""
                val pruneNote = if (prunedIds.isNotEmpty()) " • pruned ${prunedIds.size} old" else ""
                val refreshNote = if (refreshHistoryAfterUpload) " & history refreshed" else ""
                emitEvent(
                    VaultEvent.Message(
                        text = "Backed up ${artifact.itemCount} title(s) (${encLabel}SHA-256 verified)$refreshNote$pruneNote",
                        actionLabel = if (refreshHistoryAfterUpload) "History" else null,
                        openCloudBackupOnAction = refreshHistoryAfterUpload
                    )
                )
            }
            .onFailure { err ->
                if (err is DriveUnauthorizedException) {
                    DriveAuthManager.clearCachedToken(preferencesRepository.appContext, token)
                    cachedDriveToken = null
                    val retryAction = if (refreshHistoryAfterUpload) {
                        PendingDriveAction.UploadAndRefresh
                    } else {
                        PendingDriveAction.UploadBackup(includePlaylistsAndTags, passphrase, passphraseHint)
                    }
                    val retryToken = obtainDriveToken(
                        promptConsentIfNeeded = true,
                        actionOnConsent = retryAction
                    )
                    if (retryToken != null) {
                        performDriveUpload(
                            retryToken,
                            bundle,
                            includePlaylistsAndTags,
                            passphrase,
                            passphraseHint,
                            refreshHistoryAfterUpload
                        )
                        return
                    }
                }
                _cloudBackupState.value = _cloudBackupState.value.copy(
                    isUploadingToDrive = false,
                    isSyncingDrive = false,
                    driveError = err.localizedMessage ?: "Failed to upload backup to Google Drive"
                )
                emitEvent(
                    VaultEvent.Message(
                        text = err.localizedMessage ?: "Google Drive upload failed",
                        actionLabel = "Manage",
                        openCloudBackupOnAction = true
                    )
                )
            }
    }

    fun restoreFromDriveSnapshot(snapshot: DriveSnapshotSummary) {
        scope.launch {
            _cloudBackupState.value = _cloudBackupState.value.copy(
                downloadingSnapshotId = snapshot.fileId,
                driveError = null
            )
            val token = obtainDriveToken(
                promptConsentIfNeeded = true,
                actionOnConsent = PendingDriveAction.DownloadAndRestore(snapshot)
            )
            if (token == null) {
                _cloudBackupState.value = _cloudBackupState.value.copy(downloadingSnapshotId = null)
                return@launch
            }
            driveBackupService.downloadSnapshotJson(token, snapshot.fileId)
                .onSuccess { rawJson ->
                    _cloudBackupState.value = _cloudBackupState.value.copy(downloadingSnapshotId = null)
                    beginImportFromJson(
                        jsonText = rawJson,
                        sourceLabel = "Google Drive • ${snapshot.fileName}"
                    )
                }
                .onFailure { err ->
                    if (err is DriveUnauthorizedException) {
                        DriveAuthManager.clearCachedToken(preferencesRepository.appContext, token)
                        cachedDriveToken = null
                        val retryToken = obtainDriveToken(
                            promptConsentIfNeeded = true,
                            actionOnConsent = PendingDriveAction.DownloadAndRestore(snapshot)
                        )
                        if (retryToken != null) {
                            _cloudBackupState.value = _cloudBackupState.value.copy(downloadingSnapshotId = null)
                            restoreFromDriveSnapshot(snapshot)
                            return@launch
                        }
                    }
                    _cloudBackupState.value = _cloudBackupState.value.copy(
                        downloadingSnapshotId = null,
                        driveError = err.localizedMessage ?: "Failed to download Google Drive snapshot"
                    )
                    emitEvent(VaultEvent.Message(err.localizedMessage ?: "Could not download backup"))
                }
        }
    }

    fun deleteDriveSnapshot(snapshot: DriveSnapshotSummary) {
        scope.launch {
            _cloudBackupState.value = _cloudBackupState.value.copy(
                deletingSnapshotId = snapshot.fileId,
                driveError = null
            )
            val token = obtainDriveToken(
                promptConsentIfNeeded = true,
                actionOnConsent = PendingDriveAction.DeleteSnapshot(snapshot)
            )
            if (token == null) {
                _cloudBackupState.value = _cloudBackupState.value.copy(deletingSnapshotId = null)
                return@launch
            }
            driveBackupService.deleteSnapshot(token, snapshot.fileId)
                .onSuccess {
                    _cloudBackupState.value = _cloudBackupState.value.copy(
                        deletingSnapshotId = null,
                        snapshots = _cloudBackupState.value.snapshots.filterNot { it.fileId == snapshot.fileId }
                    )
                    emitEvent(VaultEvent.Message("Deleted Google Drive snapshot"))
                }
                .onFailure { err ->
                    _cloudBackupState.value = _cloudBackupState.value.copy(
                        deletingSnapshotId = null,
                        driveError = err.localizedMessage ?: "Failed to delete snapshot"
                    )
                    emitEvent(VaultEvent.Message(err.localizedMessage ?: "Could not delete snapshot"))
                }
        }
    }

    fun onDriveConsentIntentResult(resultCode: Int, intent: Intent?) {
        if (resultCode != Activity.RESULT_OK || intent == null) {
            pendingDriveAction = null
            _cloudBackupState.value = _cloudBackupState.value.copy(
                isSyncingDrive = false,
                isUploadingToDrive = false,
                downloadingSnapshotId = null,
                deletingSnapshotId = null,
                driveError = "Google Drive permission was cancelled."
            )
            scope.launch { emitEvent(VaultEvent.Message("Google Drive authorization cancelled")) }
            return
        }
        val tokenResult = DriveAuthManager.extractTokenFromIntent(preferencesRepository.appContext, intent)
        tokenResult.onSuccess { token ->
            cachedDriveToken = token
            val action = pendingDriveAction
            pendingDriveAction = null
            scope.launch {
                preferencesRepository.setDriveBackupConnected(true)
                _cloudBackupState.value = _cloudBackupState.value.copy(
                    isDriveConnected = true,
                    driveError = null
                )
                when (action) {
                    is PendingDriveAction.ConnectAndList, null -> {
                        refreshDriveSnapshots(promptConsentIfNeeded = false)
                        if (_cloudBackupState.value.autoSyncEnabled) {
                            CloudBackupWorker.scheduleDailyWifi(preferencesRepository.appContext)
                        }
                    }
                    is PendingDriveAction.UploadAndRefresh -> triggerManualCloudSync()
                    is PendingDriveAction.UploadBackup -> exportBackupWithOptions(
                        destination = BackupExportDestination.DRIVE,
                        includePlaylistsAndTags = action.includePlaylistsAndTags,
                        passphrase = action.passphrase,
                        passphraseHint = action.passphraseHint
                    )
                    is PendingDriveAction.DownloadAndRestore -> restoreFromDriveSnapshot(action.snapshot)
                    is PendingDriveAction.DeleteSnapshot -> deleteDriveSnapshot(action.snapshot)
                    is PendingDriveAction.PruneOldSnapshots -> pruneOldSnapshotsNow()
                }
            }
        }.onFailure { err ->
            pendingDriveAction = null
            _cloudBackupState.value = _cloudBackupState.value.copy(
                driveError = err.localizedMessage ?: "Google Drive authorization failed"
            )
            scope.launch { emitEvent(VaultEvent.Message(err.localizedMessage ?: "Google Drive authorization failed")) }
        }
    }

    fun consumePendingConsentPrompt() {
        _cloudBackupState.value = _cloudBackupState.value.copy(pendingConsentIntentSender = null)
    }

    fun consumePendingSaveArtifact() {
        _cloudBackupState.value = _cloudBackupState.value.copy(pendingSaveArtifact = null)
    }

    fun consumePendingShareArtifact() {
        _cloudBackupState.value = _cloudBackupState.value.copy(pendingShareArtifact = null)
    }

    fun beginImportFromJson(
        jsonText: String,
        sourceLabel: String = "JSON Backup"
    ) {
        scope.launch {
            try {
                val outcome = withContext(Dispatchers.Default) {
                    BackupService.parseBackup(jsonText = jsonText, passphrase = null)
                }
                when (outcome) {
                    is BackupParseOutcome.RequiresPassphrase -> {
                        _cloudBackupState.value = _cloudBackupState.value.copy(
                            pendingEncryptedImport = PendingEncryptedImport(
                                rawJson = jsonText,
                                sourceLabel = sourceLabel,
                                meta = outcome.meta
                            )
                        )
                    }
                    is BackupParseOutcome.Ready -> {
                        presentRestoreDiffPreview(outcome, sourceLabel)
                    }
                }
            } catch (e: BackupIntegrityException) {
                emitEvent(VaultEvent.Message(e.message ?: "Backup checksum verification failed"))
            } catch (e: Exception) {
                emitEvent(VaultEvent.Message("Invalid backup JSON: ${e.localizedMessage ?: "parse error"}"))
            }
        }
    }

    fun unlockEncryptedBackup(passphrase: String) {
        val pending = _cloudBackupState.value.pendingEncryptedImport ?: return
        scope.launch {
            _cloudBackupState.value = _cloudBackupState.value.copy(
                pendingEncryptedImport = pending.copy(isDecrypting = true, passphraseError = null)
            )
            try {
                val outcome = withContext(Dispatchers.Default) {
                    BackupService.parseBackup(jsonText = pending.rawJson, passphrase = passphrase)
                }
                when (outcome) {
                    is BackupParseOutcome.Ready -> {
                        _cloudBackupState.value = _cloudBackupState.value.copy(pendingEncryptedImport = null)
                        presentRestoreDiffPreview(outcome, pending.sourceLabel)
                    }
                    is BackupParseOutcome.RequiresPassphrase -> {
                        _cloudBackupState.value = _cloudBackupState.value.copy(
                            pendingEncryptedImport = pending.copy(
                                isDecrypting = false,
                                passphraseError = "Enter your backup passphrase."
                            )
                        )
                    }
                }
            } catch (e: InvalidPassphraseException) {
                _cloudBackupState.value = _cloudBackupState.value.copy(
                    pendingEncryptedImport = pending.copy(
                        isDecrypting = false,
                        passphraseError = e.message ?: "Incorrect passphrase"
                    )
                )
            } catch (e: BackupIntegrityException) {
                _cloudBackupState.value = _cloudBackupState.value.copy(
                    pendingEncryptedImport = pending.copy(
                        isDecrypting = false,
                        passphraseError = e.message ?: "Integrity verification failed"
                    )
                )
            } catch (e: Exception) {
                _cloudBackupState.value = _cloudBackupState.value.copy(
                    pendingEncryptedImport = pending.copy(
                        isDecrypting = false,
                        passphraseError = e.localizedMessage ?: "Could not decrypt backup"
                    )
                )
            }
        }
    }

    fun dismissEncryptedPrompt() {
        _cloudBackupState.value = _cloudBackupState.value.copy(pendingEncryptedImport = null)
    }

    private suspend fun presentRestoreDiffPreview(
        ready: BackupParseOutcome.Ready,
        sourceLabel: String
    ) {
        if (ready.bundle.items.isEmpty()) {
            emitEvent(VaultEvent.Message("Backup verified, but contains 0 media titles"))
            return
        }
        val prefs = getSyncedPreferences()
        val diff = withContext(Dispatchers.Default) {
            BackupService.computeDiff(
                ready = ready,
                currentItems = getCurrentItems(),
                currentSourceTags = prefs.sourceTags.ifEmpty { SyncedPreferences.DEFAULT_TAGS },
                currentPlaylists = prefs.customPlaylists
            )
        }
        _cloudBackupState.value = _cloudBackupState.value.copy(
            pendingRestorePreview = PendingRestorePreview(
                sourceLabel = sourceLabel,
                diff = diff
            )
        )
    }

    fun commitRestore(mode: MediaRepository.BackupRestoreMode) {
        val preview = _cloudBackupState.value.pendingRestorePreview ?: return
        scope.launch {
            _cloudBackupState.value = _cloudBackupState.value.copy(
                pendingRestorePreview = preview.copy(isCommitting = true)
            )
            mediaRepository.restoreBackupBundle(
                userId = currentUserId,
                bundle = preview.diff.bundle,
                mode = mode,
                existingItems = getCurrentItems(),
                existingPrefs = getSyncedPreferences()
            ).onSuccess { summary ->
                val appCtx = preferencesRepository.appContext
                val refreshed = mediaRepository.fetchMediaItemsOnce(currentUserId).getOrElse { getCurrentItems() }
                AirDateReminderScheduler.reconcileAll(
                    context = appCtx,
                    items = refreshed,
                    reminderHour = getReminderHour(),
                    reminderMinute = getReminderMinute(),
                    dayBeforeEnabled = getDayBeforeReminderEnabled()
                )
                WidgetSnapshotStore.syncFromItemsAndRefresh(appCtx, refreshed)
                _cloudBackupState.value = _cloudBackupState.value.copy(pendingRestorePreview = null)
                val message = if (mode == MediaRepository.BackupRestoreMode.REPLACE_LIBRARY) {
                    "Replaced vault with ${summary.writtenItems} title(s) & ${summary.restoredPlaylistsCount} playlist(s)"
                } else {
                    val extras = if (summary.restoredPlaylistsCount > 0 || summary.restoredTagsCount > 0) {
                        ", +${summary.restoredPlaylistsCount} playlists"
                    } else ""
                    "Merged ${summary.writtenItems} new title(s)$extras (${summary.skippedExisting} existing kept)"
                }
                emitEvent(VaultEvent.Message(message))
            }.onFailure { err ->
                _cloudBackupState.value = _cloudBackupState.value.copy(
                    pendingRestorePreview = preview.copy(isCommitting = false)
                )
                emitEvent(VaultEvent.Message(err.localizedMessage ?: "Restore failed"))
            }
        }
    }

    fun dismissRestorePreview() {
        _cloudBackupState.value = _cloudBackupState.value.copy(pendingRestorePreview = null)
    }

    /**
     * Deletes every WatchVault backup snapshot in the user's private Google Drive appDataFolder.
     * Used during Play-compliant account deletion when the user opts into Drive backup removal.
     */
    suspend fun deleteAllSnapshotsForAccountDeletion(): Result<Int> {
        val token = obtainDriveToken(
            promptConsentIfNeeded = false,
            actionOnConsent = PendingDriveAction.PruneOldSnapshots
        ) ?: return Result.failure(
            IllegalStateException(
                _cloudBackupState.value.driveError
                    ?: "Google Drive permission is needed to delete your Drive backups."
            )
        )
        val snapshots = driveBackupService.listSnapshots(token).getOrElse { err ->
            if (err is DriveUnauthorizedException) {
                DriveAuthManager.clearCachedToken(preferencesRepository.appContext, token)
                cachedDriveToken = null
            }
            return Result.failure(err)
        }
        var deletedCount = 0
        for (snap in snapshots) {
            val res = driveBackupService.deleteSnapshot(token, snap.fileId)
            if (res.isFailure) {
                return Result.failure(
                    res.exceptionOrNull() ?: IllegalStateException("Failed to delete ${snap.fileName}")
                )
            }
            deletedCount++
        }
        _cloudBackupState.value = _cloudBackupState.value.copy(
            snapshots = emptyList(),
            isDriveConnected = false,
            autoSyncEnabled = false
        )
        return Result.success(deletedCount)
    }

    private suspend fun obtainDriveToken(
        promptConsentIfNeeded: Boolean,
        actionOnConsent: PendingDriveAction
    ): String? {
        cachedDriveToken?.let { return it }
        val authOutcome = DriveAuthManager.requestDriveAuthorization(preferencesRepository.appContext)
        return authOutcome.fold(
            onSuccess = { outcome ->
                when (outcome) {
                    is DriveAuthOutcome.Authorized -> {
                        cachedDriveToken = outcome.accessToken
                        outcome.accessToken
                    }
                    is DriveAuthOutcome.NeedsConsent -> {
                        if (promptConsentIfNeeded) {
                            pendingDriveAction = actionOnConsent
                            _cloudBackupState.value = _cloudBackupState.value.copy(
                                pendingConsentIntentSender = outcome.intentSender
                            )
                        } else {
                            _cloudBackupState.value = _cloudBackupState.value.copy(
                                driveError = "Tap Connect Google Drive to grant backup permission."
                            )
                        }
                        null
                    }
                }
            },
            onFailure = { err ->
                _cloudBackupState.value = _cloudBackupState.value.copy(
                    driveError = err.localizedMessage ?: "Google Drive authorization unavailable"
                )
                if (promptConsentIfNeeded) {
                    emitEvent(VaultEvent.Message(err.localizedMessage ?: "Google Drive authorization failed"))
                }
                null
            }
        )
    }
}
