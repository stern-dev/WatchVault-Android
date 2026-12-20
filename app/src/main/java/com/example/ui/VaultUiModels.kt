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
    data class Message(val text: String) : VaultEvent
    data class SeasonCompleted(val item: MediaItem) : VaultEvent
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
    val isSyncingDrive: Boolean = false,
    val isUploadingToDrive: Boolean = false,
    val isExportingFile: Boolean = false,
    val downloadingSnapshotId: String? = null,
    val deletingSnapshotId: String? = null,
    val snapshots: List<DriveSnapshotSummary> = emptyList(),
    val driveError: String? = null,
    val pendingConsentIntentSender: IntentSender? = null,
    val pendingSaveArtifact: BackupExportArtifact? = null,
    val pendingShareArtifact: BackupExportArtifact? = null,
    val pendingEncryptedImport: PendingEncryptedImport? = null,
    val pendingRestorePreview: PendingRestorePreview? = null
)
