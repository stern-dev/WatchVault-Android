package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.EnhancedEncryption
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.backup.DriveSnapshotSummary
import com.example.data.firestore.MediaRepository.BackupRestoreMode
import com.example.ui.BackupExportDestination
import com.example.ui.CloudBackupUiState
import com.example.ui.PendingEncryptedImport
import com.example.ui.PendingRestorePreview
import com.example.ui.theme.VaultAmber
import com.example.ui.theme.VaultBorder
import com.example.ui.theme.VaultCrimson
import com.example.ui.theme.VaultEmerald
import com.example.ui.theme.VaultIndigo
import com.example.ui.theme.VaultSurface
import com.example.ui.theme.VaultSurfaceElevated
import com.example.ui.theme.VaultTextMuted
import com.example.ui.theme.VaultTextPrimary
import androidx.compose.ui.res.stringResource
import com.example.R
import com.example.ui.theme.VaultTextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CloudBackupVaultCard(
    itemCount: Int,
    cloudState: CloudBackupUiState,
    onConnectDrive: () -> Unit,
    onRefreshSnapshots: () -> Unit,
    onDisconnectDrive: () -> Unit,
    onOpenExportOptions: (BackupExportDestination) -> Unit,
    onRestoreSnapshot: (DriveSnapshotSummary) -> Unit,
    onRequestDeleteSnapshot: (DriveSnapshotSummary) -> Unit,
    onImportLocalFile: () -> Unit,
    modifier: Modifier = Modifier
) {
    GlassSurface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Cloud Backup & Secure JSON ($itemCount items)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = VaultTextPrimary
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Private Google Drive app-folder snapshots & SHA-256 verified files with optional passphrase encryption.",
                        style = MaterialTheme.typography.bodySmall,
                        color = VaultTextSecondary
                    )
                }
                if (cloudState.isDriveConnected) {
                    IconButton(
                        onClick = onRefreshSnapshots,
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
                                tint = VaultIndigo
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Drive connection status strip
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = VaultSurfaceElevated,
                border = BorderStroke(
                    1.dp,
                    if (cloudState.isDriveConnected) VaultEmerald.copy(alpha = 0.45f) else VaultBorder
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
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
                            modifier = Modifier.size(20.dp)
                        )
                        Column {
                            Text(
                                text = if (cloudState.isDriveConnected) {
                                    "Google Drive App Folder Connected"
                                } else {
                                    "Google Drive Backup Not Connected"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                color = VaultTextPrimary
                            )
                            val lastLabel = cloudState.lastCloudBackupMillis?.let { millis ->
                                "Last cloud backup: ${formatTimestampDisplay(millis)}"
                            } ?: "Isolated private storage • invisible in regular Drive"
                            Text(
                                text = lastLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = VaultTextSecondary
                            )
                        }
                    }
                    if (cloudState.isDriveConnected) {
                        TextButton(
                            onClick = onDisconnectDrive,
                            modifier = Modifier.testTag("disconnect_drive_button")
                        ) {
                            Text(stringResource(R.string.backup_disconnect), color = VaultTextSecondary)
                        }
                    }
                }
            }

            if (!cloudState.driveError.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = cloudState.driveError,
                    style = MaterialTheme.typography.bodySmall,
                    color = VaultAmber
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Primary Cloud Backup Button
            Button(
                onClick = {
                    if (cloudState.isDriveConnected) {
                        onOpenExportOptions(BackupExportDestination.DRIVE)
                    } else {
                        onConnectDrive()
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
                    Text(stringResource(R.string.backup_encrypting_uploading))
                } else {
                    Icon(Icons.Filled.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (cloudState.isDriveConnected) "Back Up to Google Drive" else "Connect Google Drive")
                }
            }

            if (cloudState.isDriveConnected) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Cloud Snapshots (${cloudState.snapshots.size})",
                    style = MaterialTheme.typography.labelLarge,
                    color = VaultTextSecondary
                )
                Spacer(modifier = Modifier.height(6.dp))
                if (cloudState.snapshots.isEmpty() && !cloudState.isSyncingDrive) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        color = VaultSurfaceElevated.copy(alpha = 0.7f),
                        border = BorderStroke(1.dp, VaultBorder)
                    ) {
                        Text(
                            text = "No cloud snapshots stored yet. Tap \"Back Up to Google Drive\" above to create your first encrypted or verified restore point.",
                            style = MaterialTheme.typography.bodySmall,
                            color = VaultTextSecondary,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        cloudState.snapshots.take(5).forEach { snap ->
                            DriveSnapshotRow(
                                snapshot = snap,
                                isDownloading = cloudState.downloadingSnapshotId == snap.fileId,
                                isDeleting = cloudState.deletingSnapshotId == snap.fileId,
                                onRestore = { onRestoreSnapshot(snap) },
                                onDelete = { onRequestDeleteSnapshot(snap) }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            FrostedHairlineDivider()
            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "Portable JSON Files",
                style = MaterialTheme.typography.labelLarge,
                color = VaultTextSecondary
            )
            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = { onOpenExportOptions(BackupExportDestination.SHARE) },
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
                    Text(stringResource(R.string.backup_share_json), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }

                OutlinedButton(
                    onClick = { onOpenExportOptions(BackupExportDestination.SAVE_FILE) },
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
                    Text(stringResource(R.string.backup_save_file), color = VaultTextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedButton(
                onClick = onImportLocalFile,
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
                Text(stringResource(R.string.backup_import_json), color = VaultTextPrimary)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DriveSnapshotRow(
    snapshot: DriveSnapshotSummary,
    isDownloading: Boolean,
    isDeleting: Boolean,
    onRestore: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = VaultSurfaceElevated,
        border = BorderStroke(1.dp, VaultBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = formatDriveIsoTime(snapshot.modifiedTimeIso).ifBlank { snapshot.fileName },
                    style = MaterialTheme.typography.titleSmall,
                    color = VaultTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (snapshot.itemCount != null) {
                        SmallMetaPill(
                            text = "${snapshot.itemCount} titles",
                            tint = VaultTextSecondary
                        )
                    }
                    SmallMetaPill(
                        text = if (snapshot.encrypted) "AES-256" else "Verified JSON",
                        tint = if (snapshot.encrypted) VaultIndigo else VaultEmerald
                    )
                    if (snapshot.sizeBytes > 0L) {
                        SmallMetaPill(
                            text = "${((snapshot.sizeBytes + 1023L) / 1024L).coerceAtLeast(1L)} KB",
                            tint = VaultTextMuted
                        )
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(
                    onClick = onRestore,
                    enabled = !isDownloading && !isDeleting,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("restore_snapshot_button_${snapshot.fileId}"),
                    border = BorderStroke(1.dp, VaultIndigo.copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    if (isDownloading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            color = VaultIndigo,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Restore,
                            contentDescription = null,
                            tint = VaultIndigo,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.backup_restore), color = VaultTextPrimary)
                    }
                }
                IconButton(
                    onClick = onDelete,
                    enabled = !isDownloading && !isDeleting,
                    modifier = Modifier.testTag("delete_snapshot_button_${snapshot.fileId}")
                ) {
                    if (isDeleting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            color = VaultCrimson,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.DeleteOutline,
                            contentDescription = "Delete snapshot",
                            tint = VaultTextMuted
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun SmallMetaPill(text: String, tint: androidx.compose.ui.graphics.Color) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = tint.copy(alpha = 0.14f)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = tint,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
fun SecureBackupExportDialog(
    destination: BackupExportDestination,
    defaultEncryptEnabled: Boolean = false,
    defaultPassphraseHint: String = "",
    onDismiss: () -> Unit,
    onConfirmExport: (includePlaylistsAndTags: Boolean, passphrase: String?, passphraseHint: String?) -> Unit
) {
    var includePlaylistsAndTags by remember { mutableStateOf(true) }
    var encryptWithPassphrase by remember(defaultEncryptEnabled) { mutableStateOf(defaultEncryptEnabled) }
    var passphraseHint by remember(defaultPassphraseHint) { mutableStateOf(defaultPassphraseHint) }
    var passphrase by remember { mutableStateOf("") }
    var confirmPassphrase by remember { mutableStateOf("") }
    var showPassphrase by remember { mutableStateOf(false) }

    val destTitle = when (destination) {
        BackupExportDestination.DRIVE -> "Back Up to Google Drive"
        BackupExportDestination.SAVE_FILE -> "Save Secure JSON File"
        BackupExportDestination.SHARE -> "Share Backup JSON"
    }
    val actionLabel = when (destination) {
        BackupExportDestination.DRIVE -> "Upload Snapshot"
        BackupExportDestination.SAVE_FILE -> "Choose Location"
        BackupExportDestination.SHARE -> "Share Backup"
    }

    val passphraseTooShort = encryptWithPassphrase && passphrase.length < 4
    val passphraseMismatch = encryptWithPassphrase && passphrase != confirmPassphrase
    val canConfirm = !encryptWithPassphrase || (passphrase.length >= 4 && passphrase == confirmPassphrase)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = frostedDialogContainerColor(),
        title = { Text(destTitle, color = VaultTextPrimary) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Every export includes a SHA-256 checksum to verify integrity on restore.",
                    style = MaterialTheme.typography.bodySmall,
                    color = VaultTextSecondary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.backup_include_playlists_tags), style = MaterialTheme.typography.titleSmall, color = VaultTextPrimary)
                        Text(
                            "Bundle custom playlists & source tags alongside titles.",
                            style = MaterialTheme.typography.bodySmall,
                            color = VaultTextSecondary
                        )
                    }
                    Switch(
                        checked = includePlaylistsAndTags,
                        onCheckedChange = { includePlaylistsAndTags = it },
                        colors = SwitchDefaults.colors(checkedThumbColor = VaultTextPrimary, checkedTrackColor = VaultCrimson)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.EnhancedEncryption,
                                contentDescription = null,
                                tint = VaultIndigo,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(stringResource(R.string.backup_passphrase_encryption), style = MaterialTheme.typography.titleSmall, color = VaultTextPrimary)
                        }
                        Text(
                            "Encrypt library with AES-256-GCM before saving.",
                            style = MaterialTheme.typography.bodySmall,
                            color = VaultTextSecondary
                        )
                    }
                    Switch(
                        checked = encryptWithPassphrase,
                        onCheckedChange = { encryptWithPassphrase = it },
                        modifier = Modifier.testTag("encrypt_backup_switch"),
                        colors = SwitchDefaults.colors(checkedThumbColor = VaultTextPrimary, checkedTrackColor = VaultIndigo)
                    )
                }

                if (encryptWithPassphrase) {
                    OutlinedTextField(
                        value = passphrase,
                        onValueChange = { passphrase = it },
                        label = { Text(stringResource(R.string.backup_passphrase_min_label)) },
                        singleLine = true,
                        visualTransformation = if (showPassphrase) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        trailingIcon = {
                            IconButton(onClick = { showPassphrase = !showPassphrase }) {
                                Icon(
                                    imageVector = if (showPassphrase) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                    contentDescription = if (showPassphrase) "Hide passphrase" else "Show passphrase"
                                )
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("export_passphrase_input")
                    )

                    OutlinedTextField(
                        value = confirmPassphrase,
                        onValueChange = { confirmPassphrase = it },
                        label = { Text(stringResource(R.string.backup_passphrase_confirm_label)) },
                        singleLine = true,
                        isError = confirmPassphrase.isNotEmpty() && passphraseMismatch,
                        visualTransformation = if (showPassphrase) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("export_passphrase_confirm_input")
                    )

                    if (passphraseTooShort && passphrase.isNotEmpty()) {
                        Text(
                            text = "Use at least 4 characters for passphrase protection.",
                            style = MaterialTheme.typography.bodySmall,
                            color = VaultAmber
                        )
                    } else if (passphraseMismatch && confirmPassphrase.isNotEmpty()) {
                        Text(
                            text = "Passphrases do not match.",
                            style = MaterialTheme.typography.bodySmall,
                            color = VaultCrimson
                        )
                    }

                    OutlinedTextField(
                        value = passphraseHint,
                        onValueChange = { if (it.length <= 120) passphraseHint = it },
                        label = { Text(stringResource(R.string.backup_passphrase_hint_label)) },
                        placeholder = { Text(stringResource(R.string.backup_passphrase_hint_placeholder), color = VaultTextMuted) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("export_passphrase_hint_input")
                    )

                    Text(
                        text = "WatchVault never stores or transmits your passphrase. Keep it safe to decrypt this backup later.",
                        style = MaterialTheme.typography.labelSmall,
                        color = VaultTextMuted
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirmExport(
                        includePlaylistsAndTags,
                        if (encryptWithPassphrase) passphrase else null,
                        if (encryptWithPassphrase) passphraseHint.trim().takeIf { it.isNotEmpty() } else null
                    )
                },
                enabled = canConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = VaultCrimson, contentColor = VaultTextPrimary),
                modifier = Modifier.testTag("confirm_export_backup_button")
            ) {
                Text(actionLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.common_cancel), color = VaultTextSecondary)
            }
        }
    )
}

@Composable
fun PassphraseDecryptDialog(
    pending: PendingEncryptedImport,
    fallbackHint: String = "",
    onDismiss: () -> Unit,
    onDecrypt: (String) -> Unit
) {
    var passphrase by remember { mutableStateOf("") }
    var showPassphrase by remember { mutableStateOf(false) }

    val visibleHint = pending.meta.passphraseHint?.takeIf { it.isNotBlank() }
        ?: fallbackHint.trim().takeIf { it.isNotBlank() }

    AlertDialog(
        onDismissRequest = { if (!pending.isDecrypting) onDismiss() },
        containerColor = frostedDialogContainerColor(),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Filled.LockOpen, contentDescription = null, tint = VaultIndigo)
                Text(stringResource(R.string.backup_unlock_title), color = VaultTextPrimary)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = pending.sourceLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = VaultTextPrimary
                )
                val hintParts = buildList {
                    pending.meta.itemCountHint?.let { add("$it titles") }
                    pending.meta.playlistCountHint?.let { if (it > 0) add("$it playlists") }
                    if (pending.meta.checksumShort.isNotBlank()) add("SHA ${pending.meta.checksumShort}")
                }.joinToString(" • ")
                if (hintParts.isNotBlank()) {
                    Text(
                        text = hintParts,
                        style = MaterialTheme.typography.bodySmall,
                        color = VaultTextSecondary
                    )
                }

                if (!visibleHint.isNullOrBlank()) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        color = VaultIndigo.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, VaultIndigo.copy(alpha = 0.35f))
                    ) {
                        Text(
                            text = "Hint: $visibleHint",
                            style = MaterialTheme.typography.bodySmall,
                            color = VaultTextPrimary,
                            modifier = Modifier
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                                .testTag("decrypt_passphrase_hint_text")
                        )
                    }
                }

                OutlinedTextField(
                    value = passphrase,
                    onValueChange = { passphrase = it },
                    label = { Text(stringResource(R.string.backup_passphrase_label)) },
                    singleLine = true,
                    enabled = !pending.isDecrypting,
                    visualTransformation = if (showPassphrase) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = {
                        IconButton(onClick = { showPassphrase = !showPassphrase }) {
                            Icon(
                                imageVector = if (showPassphrase) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = if (showPassphrase) "Hide passphrase" else "Show passphrase"
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("decrypt_passphrase_input")
                )

                if (!pending.passphraseError.isNullOrBlank()) {
                    Text(
                        text = pending.passphraseError,
                        style = MaterialTheme.typography.bodySmall,
                        color = VaultCrimson
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onDecrypt(passphrase) },
                enabled = passphrase.isNotEmpty() && !pending.isDecrypting,
                colors = ButtonDefaults.buttonColors(containerColor = VaultIndigo, contentColor = VaultTextPrimary),
                modifier = Modifier.testTag("confirm_decrypt_backup_button")
            ) {
                if (pending.isDecrypting) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), color = VaultTextPrimary, strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.backup_decrypting))
                } else {
                    Text(stringResource(R.string.backup_unlock_preview))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !pending.isDecrypting) {
                Text(stringResource(R.string.common_cancel), color = VaultTextSecondary)
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RestoreDiffPreviewDialog(
    preview: PendingRestorePreview,
    onDismiss: () -> Unit,
    onConfirmRestore: (BackupRestoreMode) -> Unit
) {
    val diff = preview.diff
    var selectedMode by remember { mutableStateOf(BackupRestoreMode.MERGE_NEW_ONLY) }
    var confirmDestructiveReplace by remember(preview) { mutableStateOf(false) }

    val canCommit = !preview.isCommitting &&
        (selectedMode == BackupRestoreMode.MERGE_NEW_ONLY || confirmDestructiveReplace)

    AlertDialog(
        onDismissRequest = { if (!preview.isCommitting) onDismiss() },
        containerColor = frostedDialogContainerColor(),
        title = { Text(stringResource(R.string.backup_restore_preview_title), color = VaultTextPrimary) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = preview.sourceLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = VaultTextPrimary
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SmallMetaPill(
                        text = if (diff.checksumVerified) "SHA-256 Verified (${diff.checksumShort})" else "Legacy JSON",
                        tint = if (diff.checksumVerified) VaultEmerald else VaultAmber
                    )
                    if (diff.isEncrypted) {
                        SmallMetaPill(text = "AES-256-GCM Decrypted", tint = VaultIndigo)
                    }
                }

                // Diff stats summary box
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = VaultSurfaceElevated,
                    border = BorderStroke(1.dp, VaultBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        DiffCountRow(label = "New titles in backup", value = "+${diff.toAdd.size}", highlight = VaultEmerald)
                        DiffCountRow(label = "Already in your vault", value = "${diff.overlapping.size}", highlight = VaultTextSecondary)
                        DiffCountRow(label = "Only in current vault", value = "${diff.onlyInCurrentVault.size}", highlight = VaultAmber)
                        if (diff.newPlaylists.isNotEmpty() || diff.newSourceTags.isNotEmpty()) {
                            DiffCountRow(
                                label = "New playlists & tags",
                                value = "+${diff.newPlaylists.size} playlists, +${diff.newSourceTags.size} tags",
                                highlight = VaultIndigo
                            )
                        }
                    }
                }

                // Mode choices
                RestoreModeOptionCard(
                    title = "Merge New Only (Recommended)",
                    subtitle = "Adds ${diff.toAdd.size} new title(s) and merges missing playlists/tags while preserving your existing progress.",
                    selected = selectedMode == BackupRestoreMode.MERGE_NEW_ONLY,
                    onClick = { selectedMode = BackupRestoreMode.MERGE_NEW_ONLY },
                    modifier = Modifier.testTag("restore_mode_merge")
                )

                RestoreModeOptionCard(
                    title = "Replace Entire Library",
                    subtitle = "Replaces your vault with all ${diff.bundle.items.size} title(s) from this backup (${diff.onlyInCurrentVault.size} current-only removed).",
                    selected = selectedMode == BackupRestoreMode.REPLACE_LIBRARY,
                    isDestructive = true,
                    onClick = { selectedMode = BackupRestoreMode.REPLACE_LIBRARY },
                    modifier = Modifier.testTag("restore_mode_replace")
                )

                if (selectedMode == BackupRestoreMode.REPLACE_LIBRARY) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        color = VaultCrimson.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, VaultCrimson.copy(alpha = 0.45f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { confirmDestructiveReplace = !confirmDestructiveReplace }
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Checkbox(
                                checked = confirmDestructiveReplace,
                                onCheckedChange = { confirmDestructiveReplace = it },
                                colors = CheckboxDefaults.colors(checkedColor = VaultCrimson),
                                modifier = Modifier.testTag("confirm_replace_checkbox")
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Icon(Icons.Filled.WarningAmber, contentDescription = null, tint = VaultCrimson, modifier = Modifier.size(16.dp))
                                    Text(
                                        text = "Confirm full replacement",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = VaultTextPrimary
                                    )
                                }
                                Text(
                                    text = "I understand my current library items not in this backup will be removed.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = VaultTextSecondary
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirmRestore(selectedMode) },
                enabled = canCommit,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (selectedMode == BackupRestoreMode.REPLACE_LIBRARY) VaultCrimson else VaultIndigo,
                    contentColor = VaultTextPrimary
                ),
                modifier = Modifier.testTag("commit_restore_button")
            ) {
                if (preview.isCommitting) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), color = VaultTextPrimary, strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.backup_restoring))
                } else {
                    Icon(Icons.Filled.VerifiedUser, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (selectedMode == BackupRestoreMode.REPLACE_LIBRARY) "Replace Library" else "Merge Backup")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !preview.isCommitting) {
                Text(stringResource(R.string.common_cancel), color = VaultTextSecondary)
            }
        }
    )
}

@Composable
private fun DiffCountRow(
    label: String,
    value: String,
    highlight: androidx.compose.ui.graphics.Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, style = MaterialTheme.typography.bodySmall, color = VaultTextSecondary)
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = highlight
        )
    }
}

@Composable
private fun RestoreModeOptionCard(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isDestructive: Boolean = false
) {
    val borderColor = when {
        selected && isDestructive -> VaultCrimson
        selected -> VaultIndigo
        else -> VaultBorder
    }
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) borderColor.copy(alpha = 0.14f) else VaultSurface,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            RadioButton(
                selected = selected,
                onClick = onClick,
                colors = RadioButtonDefaults.colors(
                    selectedColor = if (isDestructive) VaultCrimson else VaultIndigo,
                    unselectedColor = VaultTextMuted
                )
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = VaultTextPrimary
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = VaultTextSecondary
                )
            }
        }
    }
}

@Composable
fun DeleteSnapshotConfirmDialog(
    snapshot: DriveSnapshotSummary,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = frostedDialogContainerColor(),
        title = { Text(stringResource(R.string.backup_delete_snapshot_title), color = VaultTextPrimary) },
        text = {
            Text(
                text = "Remove \"${snapshot.fileName}\" from your Google Drive app folder? Your active WatchVault library will not be affected.",
                style = MaterialTheme.typography.bodyMedium,
                color = VaultTextSecondary
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = VaultCrimson, contentColor = VaultTextPrimary),
                modifier = Modifier.testTag("confirm_delete_snapshot_button")
            ) {
                Text(stringResource(R.string.common_delete))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.common_cancel), color = VaultTextSecondary)
            }
        }
    )
}

internal fun formatTimestampDisplay(millis: Long): String {
    return SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(Date(millis))
}

private fun formatDriveIsoTime(rawIso: String): String {
    if (rawIso.isBlank()) return ""
    return try {
        val clean = rawIso.replace("Z", "").substringBefore(".")
        val parser = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val parsed = parser.parse(clean) ?: return rawIso.take(16)
        SimpleDateFormat("MMM d, yyyy • h:mm a", Locale.getDefault()).format(parsed)
    } catch (_: Exception) {
        rawIso.take(16)
    }
}
