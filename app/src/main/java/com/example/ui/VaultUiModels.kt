package com.example.ui

import android.content.IntentSender
import com.example.data.ai.AiPickMood
import com.example.data.backup.BackupExportArtifact
import com.example.data.backup.BackupRestoreDiff
import com.example.data.backup.DriveSnapshotSummary
import com.example.data.backup.EncryptedEnvelopeMeta
import com.example.data.tmdb.TmdbBrowseGenre
import com.example.data.tmdb.TmdbBrowseMediaFilter
import com.example.data.tmdb.TmdbResolvedDetails
import com.example.data.tmdb.TmdbRichDetailInfo
import com.example.data.tmdb.TmdbSearchCandidate
import com.example.data.tmdb.TmdbSeasonEpisode
import com.example.model.MediaItem
import com.example.ui.components.HydratedAiPick

sealed interface VaultUiState {
    data object Loading : VaultUiState
    data class Success(val items: List<MediaItem>) : VaultUiState
    data class Error(val message: String) : VaultUiState
}

sealed interface VaultEvent {
    data class Message(
        val text: String,
        val actionLabel: String? = null,
        val openCloudBackupOnAction: Boolean = false,
        val undoAction: (() -> Unit)? = null
    ) : VaultEvent
    data class SeasonCompleted(val item: MediaItem) : VaultEvent
    data object RequestQuickDriveExport : VaultEvent
}

data class SearchUiState(
    val query: String = "",
    val isSearching: Boolean = false,
    val results: List<TmdbSearchCandidate> = emptyList(),
    val error: String? = null,
    val isFetchingDetails: Boolean = false,
    val selectedCandidate: TmdbSearchCandidate? = null,
    val resolvedDetails: TmdbResolvedDetails? = null,
    val browseFilter: TmdbBrowseMediaFilter = TmdbBrowseMediaFilter.ALL,
    val selectedBrowseGenre: TmdbBrowseGenre? = null,
    val isBrowsing: Boolean = false,
    val browseResults: List<TmdbSearchCandidate> = emptyList(),
    val browseError: String? = null
)

enum class VaultSortOption(val label: String) {
    DEFAULT("Default"),
    RECENT("Recently Updated"),
    TITLE_AZ("Title A–Z"),
    PROGRESS_OR_DATE("Progress / Date"),
    RATING("Highest Rated")
}

data class RichDetailUiState(
    val itemId: String? = null,
    val isLoading: Boolean = false,
    val details: TmdbRichDetailInfo? = null,
    val error: String? = null,
    val isAddingSequelId: Long? = null,
    val seasonEpisodes: Map<Int, List<TmdbSeasonEpisode>> = emptyMap(),
    val loadingSeasonNumber: Int? = null,
    val seasonError: String? = null
)

data class AiPicksUiState(
    val selectedMood: AiPickMood = AiPickMood.MATCH_TASTE,
    val customPrompt: String = "",
    val isLoading: Boolean = false,
    val loadingLabel: String = "Analyzing your watch history…",
    val tasteSummary: String? = null,
    val picks: List<HydratedAiPick> = emptyList(),
    val error: String? = null,
    val addingTmdbId: Long? = null
)

enum class BackupExportDestination {
    DRIVE,
    SAVE_FILE,
    SHARE
}

enum class BackupHistoryFilter(val label: String) {
    ALL("All"),
    ENCRYPTED("Encrypted"),
    VERIFIED_JSON("Verified JSON")
}

data class PendingEncryptedImport(
    val rawJson: String,
    val sourceLabel: String,
    val meta: EncryptedEnvelopeMeta,
    val passphraseError: String? = null,
    val isDecrypting: Boolean = false
)

data class PendingRestorePreview(
    val sourceLabel: String,
    val diff: BackupRestoreDiff,
    val isCommitting: Boolean = false
)

data class CloudBackupUiState(
    val isDriveConnected: Boolean = false,
    val lastCloudBackupMillis: Long? = null,
    val autoSyncEnabled: Boolean = false,
    val lastAutoBackupStatus: String = "",
    val retentionLimit: Int = 10,
    val defaultEncryptEnabled: Boolean = false,
    val allowUnencryptedAutoBackup: Boolean = false,
    val passphraseHint: String = "",
    val historyFilter: BackupHistoryFilter = BackupHistoryFilter.ALL,
    val isSyncingDrive: Boolean = false,
    val isUploadingToDrive: Boolean = false,
    val isExportingFile: Boolean = false,
    val isPruningSnapshots: Boolean = false,
    val downloadingSnapshotId: String? = null,
    val deletingSnapshotId: String? = null,
    val snapshots: List<DriveSnapshotSummary> = emptyList(),
    val driveError: String? = null,
    val pendingConsentIntentSender: IntentSender? = null,
    val pendingSaveArtifact: BackupExportArtifact? = null,
    val pendingShareArtifact: BackupExportArtifact? = null,
    val pendingEncryptedImport: PendingEncryptedImport? = null,
    val pendingRestorePreview: PendingRestorePreview? = null
) {
    val filteredSnapshots: List<DriveSnapshotSummary>
        get() = when (historyFilter) {
            BackupHistoryFilter.ALL -> snapshots
            BackupHistoryFilter.ENCRYPTED -> snapshots.filter { it.encrypted }
            BackupHistoryFilter.VERIFIED_JSON -> snapshots.filter { !it.encrypted }
        }

    val excessSnapshotCount: Int
        get() = if (retentionLimit <= 0) 0 else (snapshots.size - retentionLimit).coerceAtLeast(0)

    val totalSnapshotSizeBytes: Long
        get() = snapshots.sumOf { it.sizeBytes.coerceAtLeast(0L) }

    val needsAttention: Boolean
        get() = driveError != null ||
            lastAutoBackupStatus.startsWith("Reconnect", ignoreCase = true) ||
            lastAutoBackupStatus.startsWith("Last daily backup failed", ignoreCase = true)
}

data class FirestoreSyncStatus(
    val isLoaded: Boolean = false,
    val isFromCache: Boolean = false,
    val hasPendingWrites: Boolean = false,
    val hasError: Boolean = false
)

enum class CombinedSyncStatus {
    SYNCING,
    ERROR,
    OFFLINE_CACHED,
    SYNCED,
    FIRESTORE_ONLY
}

data class CombinedSyncBadgeState(
    val status: CombinedSyncStatus,
    val contentDescription: String
)

fun resolveCombinedSyncStatus(
    firestore: FirestoreSyncStatus,
    cloud: CloudBackupUiState
): CombinedSyncBadgeState {
    val driveBusy = cloud.isSyncingDrive || cloud.isUploadingToDrive || cloud.isPruningSnapshots
    val status = when {
        firestore.hasPendingWrites || driveBusy -> CombinedSyncStatus.SYNCING
        firestore.hasError || cloud.needsAttention -> CombinedSyncStatus.ERROR
        firestore.isLoaded && firestore.isFromCache -> CombinedSyncStatus.OFFLINE_CACHED
        cloud.isDriveConnected -> CombinedSyncStatus.SYNCED
        else -> CombinedSyncStatus.FIRESTORE_ONLY
    }
    val description = when (status) {
        CombinedSyncStatus.SYNCING ->
            "Syncing library and Google Drive backup. Hold for Cloud Backup Settings."
        CombinedSyncStatus.ERROR ->
            if (firestore.hasError) {
                "Library sync issue detected. Tap to back up and refresh, hold for Cloud Backup Settings."
            } else {
                "Google Drive backup needs attention. Tap to retry, hold for Cloud Backup Settings."
            }
        CombinedSyncStatus.OFFLINE_CACHED ->
            "Offline cached library. Tap to back up when online, hold for Cloud Backup Settings."
        CombinedSyncStatus.SYNCED ->
            "Synced with Firestore and Google Drive. Tap to back up and refresh, hold for Cloud Backup Settings."
        CombinedSyncStatus.FIRESTORE_ONLY ->
            "Firestore live sync active. Tap to connect Google Drive backup, hold for settings."
    }
    return CombinedSyncBadgeState(status = status, contentDescription = description)
}
