package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.EnhancedEncryption
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.backup.BackupService
import com.example.data.backup.DriveSnapshotSummary
import com.example.data.firestore.MediaRepository.BackupRestoreMode
import com.example.data.preferences.UserPreferencesRepository
import com.example.ui.BackupExportDestination
import com.example.ui.BackupHistoryFilter
import com.example.ui.CloudBackupUiState
import com.example.ui.components.AmbientGlassBackdrop
import com.example.ui.components.DeleteSnapshotConfirmDialog
import com.example.ui.components.DriveSnapshotRow
import com.example.ui.components.FrostedHairlineDivider
import com.example.ui.components.GlassSurface
import com.example.ui.components.PassphraseDecryptDialog
import com.example.ui.components.RestoreDiffPreviewDialog
import com.example.ui.components.SecureBackupExportDialog
import com.example.ui.components.SmallMetaPill
import com.example.ui.components.formatTimestampDisplay
import com.example.ui.components.frostedBarBrush
import com.example.ui.components.frostedDialogContainerColor
import com.example.ui.theme.VaultAmber
import com.example.ui.theme.VaultBorder
import com.example.ui.theme.VaultCrimson
import com.example.ui.theme.VaultEmerald
import com.example.ui.theme.VaultIndigo
import com.example.ui.theme.VaultIndigoSoft
import com.example.ui.theme.VaultSurfaceElevated
import com.example.ui.theme.VaultTextMuted
import com.example.ui.theme.VaultTextPrimary
import com.example.ui.theme.VaultTextSecondary
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CloudBackupSettingsScreen(
    itemCount: Int,
    cloudState: CloudBackupUiState,
    onConnectGoogleDrive: () -> Unit,
    onRefreshDriveSnapshots: () -> Unit,
    onDisconnectGoogleDrive: () -> Unit,
    onToggleAutoSync: (Boolean) -> Unit,
    onSelectRetentionLimit: (Int) -> Unit,
    onPruneOldSnapshots: () -> Unit,
    onToggleDefaultEncrypt: (Boolean) -> Unit,
    onToggleAllowUnencryptedAuto: (Boolean) -> Unit,
    onSavePassphraseHint: (String) -> Unit,
    onSelectHistoryFilter: (BackupHistoryFilter) -> Unit,
    onExportWithOptions: (BackupExportDestination, Boolean, String?, String?) -> Unit,
    onDriveConsentResult: (Int, Intent?) -> Unit,
    onConsumeDriveConsentPrompt: () -> Unit,
    onConsumePendingSaveArtifact: () -> Unit,
    onConsumePendingShareArtifact: () -> Unit,
    onRestoreDriveSnapshot: (DriveSnapshotSummary) -> Unit,
    onDeleteDriveSnapshot: (DriveSnapshotSummary) -> Unit,
    onUnlockEncryptedBackup: (String) -> Unit,
    onDismissEncryptedPrompt: () -> Unit,
    onCommitRestore: (BackupRestoreMode) -> Unit,
    onDismissRestorePreview: () -> Unit,
    onImportJson: (String) -> Unit,
    statusMessages: Flow<String> = emptyFlow(),
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(statusMessages) {
        statusMessages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    var activeExportDestination by remember { mutableStateOf<BackupExportDestination?>(null) }
    var stagedJsonToSave by remember { mutableStateOf<String?>(null) }
    var snapshotToDelete by remember { mutableStateOf<DriveSnapshotSummary?>(null) }
    var showPruneConfirmDialog by remember { mutableStateOf(false) }
    var hintDraft by remember(cloudState.passphraseHint) { mutableStateOf(cloudState.passphraseHint) }

    val driveConsentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        onDriveConsentResult(result.resultCode, result.data)
    }

    val saveFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val payload = stagedJsonToSave
        stagedJsonToSave = null
        if (uri != null && payload != null) {
            try {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(payload.toByteArray(Charsets.UTF_8))
                }
                scope.launch { snackbarHostState.showSnackbar("Secure backup file saved") }
            } catch (e: Exception) {
                scope.launch {
                    snackbarHostState.showSnackbar(e.localizedMessage ?: "Failed to save backup")
                }
            }
        }
    }

    val importFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                val text = context.contentResolver.openInputStream(uri)?.use { input ->
                    input.bufferedReader().readText()
                }.orEmpty()
                if (text.isNotBlank()) {
                    onImportJson(text)
                }
            } catch (e: Exception) {
                scope.launch {
                    snackbarHostState.showSnackbar(e.localizedMessage ?: "Failed to read backup file")
                }
            }
        }
    }

    LaunchedEffect(cloudState.pendingConsentIntentSender) {
        val sender = cloudState.pendingConsentIntentSender
        if (sender != null) {
            onConsumeDriveConsentPrompt()
            driveConsentLauncher.launch(IntentSenderRequest.Builder(sender).build())
        }
    }

    LaunchedEffect(cloudState.pendingSaveArtifact) {
        val artifact = cloudState.pendingSaveArtifact
        if (artifact != null) {
            stagedJsonToSave = artifact.jsonText
            onConsumePendingSaveArtifact()
            val fileName = if (artifact.encrypted) {
                "watchvault_encrypted_backup.json"
            } else {
                "watchvault_backup.json"
            }
            saveFileLauncher.launch(fileName)
        }
    }

    LaunchedEffect(cloudState.pendingShareArtifact) {
        val artifact = cloudState.pendingShareArtifact
        if (artifact != null) {
            onConsumePendingShareArtifact()
            val intent = BackupService.writeTempBackupAndShareIntent(
                context = context,
                jsonContent = artifact.jsonText,
                encrypted = artifact.encrypted
            )
            context.startActivity(intent)
        }
    }

    AmbientGlassBackdrop {
        Scaffold(
            containerColor = Color.Transparent,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(frostedBarBrush(topAlpha = 0.78f, bottomAlpha = 0.35f))
                        .statusBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("cloud_backup_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = VaultTextPrimary
                            )
                        }
                        Column {
                            Text(
                                text = "Cloud Backup",
                                style = MaterialTheme.typography.headlineSmall,
                                color = VaultTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "$itemCount tracked titles • SHA-256 verified",
                                style = MaterialTheme.typography.labelSmall,
                                color = VaultTextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (cloudState.isDriveConnected) {
                        IconButton(
                            onClick = onRefreshDriveSnapshots,
                            enabled = !cloudState.isSyncingDrive,
                            modifier = Modifier.testTag("refresh_drive_snapshots_button")
                        ) {
                            if (cloudState.isSyncingDrive) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = VaultIndigo,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = "Refresh Google Drive snapshots",
                                    tint = VaultIndigoSoft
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
                    .padding(innerPadding),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 720.dp)
                        .navigationBarsPadding()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // 1. Google Drive Sync Card
                    GlassSurface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        elevated = true
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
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
                                    Icon(
                                        imageVector = if (cloudState.isDriveConnected) Icons.Filled.CloudDone else Icons.Filled.CloudOff,
                                        contentDescription = null,
                                        tint = if (cloudState.isDriveConnected) VaultEmerald else VaultTextMuted,
                                        modifier = Modifier.size(26.dp)
                                    )
                                    Column {
                                        Text(
                                            text = if (cloudState.isDriveConnected) {
                                                "Google Drive App Folder"
                                            } else {
                                                "Connect Google Drive"
                                            },
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = VaultTextPrimary
                                        )
                                        Text(
                                            text = cloudState.lastCloudBackupMillis?.let {
                                                "Last backup: ${formatTimestampDisplay(it)}"
                                            } ?: "Isolated private backup storage",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = VaultTextSecondary
                                        )
                                    }
                                }
                                if (cloudState.isDriveConnected) {
                                    TextButton(
                                        onClick = onDisconnectGoogleDrive,
                                        modifier = Modifier.testTag("disconnect_drive_button")
                                    ) {
                                        Text("Disconnect", color = VaultTextSecondary)
                                    }
                                }
                            }

                            if (!cloudState.driveError.isNullOrBlank()) {
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(10.dp),
                                    color = VaultAmber.copy(alpha = 0.14f),
                                    border = BorderStroke(1.dp, VaultAmber.copy(alpha = 0.4f))
                                ) {
                                    Text(
                                        text = cloudState.driveError,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = VaultAmber,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                    )
                                }
                            }

                            Button(
                                onClick = {
                                    if (cloudState.isDriveConnected) {
                                        activeExportDestination = BackupExportDestination.DRIVE
                                    } else {
                                        onConnectGoogleDrive()
                                    }
                                },
                                enabled = !cloudState.isUploadingToDrive && !cloudState.isSyncingDrive,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("cloud_backup_drive_button"),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = VaultCrimson,
                                    contentColor = VaultTextPrimary
                                )
                            ) {
                                if (cloudState.isUploadingToDrive) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        color = VaultTextPrimary,
                                        strokeWidth = 2.dp
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Encrypting & Uploading…")
                                } else {
                                    Icon(Icons.Filled.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(if (cloudState.isDriveConnected) "Back Up Now" else "Connect Google Drive")
                                }
                            }

                            if (cloudState.isDriveConnected && cloudState.needsAttention) {
                                OutlinedButton(
                                    onClick = onConnectGoogleDrive,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("reconnect_drive_button"),
                                    border = BorderStroke(1.dp, VaultAmber.copy(alpha = 0.5f)),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text("Reconnect Google Drive", color = VaultAmber)
                                }
                            }

                            FrostedHairlineDivider()

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 12.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Wifi,
                                            contentDescription = null,
                                            tint = VaultIndigoSoft,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "Daily Wi-Fi Auto-Backup",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = VaultTextPrimary
                                        )
                                    }
                                    Text(
                                        text = "Saves once every 24h on unmetered Wi-Fi only.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = VaultTextSecondary
                                    )
                                }
                                Switch(
                                    checked = cloudState.autoSyncEnabled,
                                    onCheckedChange = onToggleAutoSync,
                                    enabled = cloudState.isDriveConnected,
                                    modifier = Modifier.testTag("auto_wifi_backup_switch"),
                                    colors = SwitchDefaults.colors(checkedTrackColor = VaultIndigo)
                                )
                            }

                            AnimatedVisibility(visible = cloudState.lastAutoBackupStatus.isNotBlank()) {
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(10.dp),
                                    color = VaultSurfaceElevated,
                                    border = BorderStroke(1.dp, VaultBorder)
                                ) {
                                    Text(
                                        text = cloudState.lastAutoBackupStatus,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (cloudState.lastAutoBackupStatus.startsWith("Auto-backed up")) {
                                            VaultEmerald
                                        } else {
                                            VaultTextSecondary
                                        },
                                        modifier = Modifier
                                            .padding(horizontal = 12.dp, vertical = 8.dp)
                                            .testTag("auto_backup_status_text")
                                    )
                                }
                            }
                        }
                    }

                    // 2. Passphrase Encryption Configuration
                    GlassSurface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.EnhancedEncryption,
                                    contentDescription = null,
                                    tint = VaultIndigoSoft,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "Passphrase Encryption",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = VaultTextPrimary
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                    Text(
                                        text = "Encrypt Backups by Default",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = VaultTextPrimary
                                    )
                                    Text(
                                        text = "Pre-enables AES-256-GCM encryption for Drive uploads and exported JSON files.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = VaultTextSecondary
                                    )
                                }
                                Switch(
                                    checked = cloudState.defaultEncryptEnabled,
                                    onCheckedChange = onToggleDefaultEncrypt,
                                    modifier = Modifier.testTag("default_encrypt_switch"),
                                    colors = SwitchDefaults.colors(checkedTrackColor = VaultIndigo)
                                )
                            }

                            AnimatedVisibility(visible = cloudState.defaultEncryptEnabled) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                        Text(
                                            text = "Allow Unencrypted Auto-Backups",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = VaultTextPrimary
                                        )
                                        Text(
                                            text = "When off, daily Wi-Fi sync pauses so no unencrypted copy uploads automatically.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = VaultTextSecondary
                                        )
                                    }
                                    Switch(
                                        checked = cloudState.allowUnencryptedAutoBackup,
                                        onCheckedChange = onToggleAllowUnencryptedAuto,
                                        modifier = Modifier.testTag("allow_unencrypted_auto_switch"),
                                        colors = SwitchDefaults.colors(checkedTrackColor = VaultAmber)
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = hintDraft,
                                onValueChange = { if (it.length <= UserPreferencesRepository.MAX_PASSPHRASE_HINT_LENGTH) hintDraft = it },
                                label = { Text("Optional Passphrase Hint") },
                                placeholder = { Text("Shown when unlocking encrypted archives", color = VaultTextMuted) },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("settings_passphrase_hint_input")
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Raw passphrases are never stored.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VaultTextMuted,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedButton(
                                    onClick = { onSavePassphraseHint(hintDraft) },
                                    enabled = hintDraft.trim() != cloudState.passphraseHint.trim(),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("save_passphrase_hint_button"),
                                    border = BorderStroke(1.dp, VaultIndigo.copy(alpha = 0.5f)),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text("Save Hint", color = VaultTextPrimary)
                                }
                            }
                        }
                    }

                    // 3. Full Backup History & Retention Limit
                    GlassSurface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.History,
                                        contentDescription = null,
                                        tint = VaultIndigoSoft,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = "Backup History (${cloudState.snapshots.size})",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = VaultTextPrimary
                                    )
                                }
                                if (cloudState.totalSnapshotSizeBytes > 0L) {
                                    SmallMetaPill(
                                        text = "${((cloudState.totalSnapshotSizeBytes + 1023L) / 1024L).coerceAtLeast(1L)} KB total",
                                        tint = VaultTextSecondary
                                    )
                                }
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "Retention Limit",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = VaultTextSecondary
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    UserPreferencesRepository.VALID_RETENTION_LIMITS.forEach { limit ->
                                        val label = if (limit <= 0) "Unlimited" else "Keep $limit"
                                        FilterChip(
                                            selected = cloudState.retentionLimit == limit,
                                            onClick = { onSelectRetentionLimit(limit) },
                                            label = { Text(label) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = VaultIndigo,
                                                selectedLabelColor = VaultTextPrimary,
                                                containerColor = VaultSurfaceElevated,
                                                labelColor = VaultTextSecondary
                                            ),
                                            modifier = Modifier.testTag("retention_limit_$limit")
                                        )
                                    }
                                }
                            }

                            AnimatedVisibility(visible = cloudState.isDriveConnected && cloudState.excessSnapshotCount > 0) {
                                OutlinedButton(
                                    onClick = { showPruneConfirmDialog = true },
                                    enabled = !cloudState.isPruningSnapshots,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("prune_old_snapshots_button"),
                                    border = BorderStroke(1.dp, VaultAmber.copy(alpha = 0.55f)),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    if (cloudState.isPruningSnapshots) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            color = VaultAmber,
                                            strokeWidth = 2.dp
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Cleaning Up…", color = VaultAmber)
                                    } else {
                                        Icon(
                                            imageVector = Icons.Filled.CleaningServices,
                                            contentDescription = null,
                                            tint = VaultAmber,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            "Clean Up ${cloudState.excessSnapshotCount} Older Snapshot(s)",
                                            color = VaultAmber
                                        )
                                    }
                                }
                            }

                            if (cloudState.isDriveConnected) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    BackupHistoryFilter.entries.forEach { filter ->
                                        val count = when (filter) {
                                            BackupHistoryFilter.ALL -> cloudState.snapshots.size
                                            BackupHistoryFilter.ENCRYPTED -> cloudState.snapshots.count { it.encrypted }
                                            BackupHistoryFilter.VERIFIED_JSON -> cloudState.snapshots.count { !it.encrypted }
                                        }
                                        FilterChip(
                                            selected = cloudState.historyFilter == filter,
                                            onClick = { onSelectHistoryFilter(filter) },
                                            label = { Text("${filter.label} ($count)") },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = VaultCrimson,
                                                selectedLabelColor = VaultTextPrimary,
                                                containerColor = VaultSurfaceElevated,
                                                labelColor = VaultTextSecondary
                                            ),
                                            modifier = Modifier.testTag("history_filter_${filter.name.lowercase()}")
                                        )
                                    }
                                }

                                val displayed = cloudState.filteredSnapshots
                                if (displayed.isEmpty() && !cloudState.isSyncingDrive) {
                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(10.dp),
                                        color = VaultSurfaceElevated.copy(alpha = 0.7f),
                                        border = BorderStroke(1.dp, VaultBorder)
                                    ) {
                                        Text(
                                            text = if (cloudState.snapshots.isEmpty()) {
                                                "No snapshots in Google Drive yet. Tap \"Back Up Now\" above to create your first restore point."
                                            } else {
                                                "No snapshots match the selected filter."
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = VaultTextSecondary,
                                            modifier = Modifier.padding(12.dp)
                                        )
                                    }
                                } else {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        displayed.forEach { snap ->
                                            DriveSnapshotRow(
                                                snapshot = snap,
                                                isDownloading = cloudState.downloadingSnapshotId == snap.fileId,
                                                isDeleting = cloudState.deletingSnapshotId == snap.fileId,
                                                onRestore = { onRestoreDriveSnapshot(snap) },
                                                onDelete = { snapshotToDelete = snap }
                                            )
                                        }
                                    }
                                }
                            } else {
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(10.dp),
                                    color = VaultSurfaceElevated.copy(alpha = 0.7f),
                                    border = BorderStroke(1.dp, VaultBorder)
                                ) {
                                    Text(
                                        text = "Connect Google Drive above to browse, filter, restore, and auto-prune your cloud backup history.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = VaultTextSecondary,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            }
                        }
                    }

                    // 4. Portable JSON Files
                    GlassSurface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Portable JSON Files",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = VaultTextPrimary
                            )
                            Text(
                                text = "Save offline backups, share encrypted snapshots, or import any WatchVault JSON archive with diff preview.",
                                style = MaterialTheme.typography.bodySmall,
                                color = VaultTextSecondary
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = { activeExportDestination = BackupExportDestination.SHARE },
                                    enabled = !cloudState.isExportingFile,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("share_backup_button"),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = VaultIndigo,
                                        contentColor = VaultTextPrimary
                                    )
                                ) {
                                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Share JSON", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }

                                OutlinedButton(
                                    onClick = { activeExportDestination = BackupExportDestination.SAVE_FILE },
                                    enabled = !cloudState.isExportingFile,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("save_backup_button"),
                                    border = BorderStroke(1.dp, VaultBorder),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.Download,
                                        contentDescription = null,
                                        tint = VaultTextPrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Save File", color = VaultTextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }

                            OutlinedButton(
                                onClick = {
                                    importFileLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("import_backup_button"),
                                border = BorderStroke(1.dp, VaultBorder),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(
                                    Icons.Filled.UploadFile,
                                    contentDescription = null,
                                    tint = VaultTextPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Import Backup (.json)", color = VaultTextPrimary)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }

    val pendingExportDest = activeExportDestination
    if (pendingExportDest != null) {
        SecureBackupExportDialog(
            destination = pendingExportDest,
            defaultEncryptEnabled = cloudState.defaultEncryptEnabled,
            defaultPassphraseHint = cloudState.passphraseHint,
            onDismiss = { activeExportDestination = null },
            onConfirmExport = { includePlaylistsAndTags, passphrase, hint ->
                activeExportDestination = null
                onExportWithOptions(pendingExportDest, includePlaylistsAndTags, passphrase, hint)
            }
        )
    }

    val pendingEncrypted = cloudState.pendingEncryptedImport
    if (pendingEncrypted != null) {
        PassphraseDecryptDialog(
            pending = pendingEncrypted,
            fallbackHint = cloudState.passphraseHint,
            onDismiss = onDismissEncryptedPrompt,
            onDecrypt = onUnlockEncryptedBackup
        )
    }

    val pendingPreview = cloudState.pendingRestorePreview
    if (pendingPreview != null) {
        RestoreDiffPreviewDialog(
            preview = pendingPreview,
            onDismiss = onDismissRestorePreview,
            onConfirmRestore = onCommitRestore
        )
    }

    val deleteTarget = snapshotToDelete
    if (deleteTarget != null) {
        DeleteSnapshotConfirmDialog(
            snapshot = deleteTarget,
            onDismiss = { snapshotToDelete = null },
            onConfirm = {
                snapshotToDelete = null
                onDeleteDriveSnapshot(deleteTarget)
            }
        )
    }

    if (showPruneConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showPruneConfirmDialog = false },
            containerColor = frostedDialogContainerColor(),
            title = { Text("Clean Up Older Snapshots?", color = VaultTextPrimary) },
            text = {
                Text(
                    text = "Delete the oldest ${cloudState.excessSnapshotCount} snapshot(s) from Google Drive to keep your latest ${cloudState.retentionLimit}? Your WatchVault library will not be affected.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = VaultTextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showPruneConfirmDialog = false
                        onPruneOldSnapshots()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VaultCrimson,
                        contentColor = VaultTextPrimary
                    ),
                    modifier = Modifier.testTag("confirm_prune_snapshots_button")
                ) {
                    Text("Clean Up")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPruneConfirmDialog = false }) {
                    Text("Cancel", color = VaultTextSecondary)
                }
            }
        )
    }
}
