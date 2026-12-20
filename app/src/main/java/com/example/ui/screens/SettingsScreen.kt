package com.example.ui.screens

import android.Manifest
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Password
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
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
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.backup.BackupService
import com.example.data.backup.DriveSnapshotSummary
import com.example.data.firestore.MediaRepository.BackupRestoreMode
import com.example.data.tmdb.TmdbDiscoveryCatalog
import com.example.notifications.ReleaseNotificationHelper
import com.example.ui.BackupExportDestination
import com.example.ui.CloudBackupUiState
import com.example.ui.components.AmbientGlassBackdrop
import com.example.ui.components.CloudBackupVaultCard
import com.example.ui.components.DeleteSnapshotConfirmDialog
import com.example.ui.components.FrostedHairlineDivider
import com.example.ui.components.GlassSurface
import com.example.ui.components.PassphraseDecryptDialog
import com.example.ui.components.RestoreDiffPreviewDialog
import com.example.ui.components.SecureBackupExportDialog
import com.example.ui.components.frostedBarBrush
import com.example.ui.components.frostedDialogContainerColor
import com.example.ui.components.glassSpecularBorder
import com.example.widget.WatchVaultWidgetReceiver
import com.example.ui.theme.VaultBorder
import com.example.ui.theme.VaultCrimson
import com.example.ui.theme.VaultIndigo
import com.example.ui.theme.VaultSurfaceElevated
import com.example.ui.theme.VaultTextMuted
import com.example.ui.theme.VaultTextPrimary
import com.example.ui.theme.VaultTextSecondary
import com.example.ui.theme.VaultThemePreset
import com.example.ui.theme.paletteForPreset
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    userEmail: String?,
    sourceTags: List<String>,
    includeSpecials: Boolean,
    autoCheckReleases: Boolean,
    releaseNotificationsEnabled: Boolean,
    reminderHour: Int = 9,
    reminderMinute: Int = 0,
    armedReminderCount: Int = 0,
    isTestingAirDateReminder: Boolean = false,
    airDateTestStatus: String? = null,
    pinLockEnabled: Boolean,
    biometricEnabled: Boolean,
    selectedTheme: VaultThemePreset,
    streamingRegion: String,
    resolvedStreamingRegion: String,
    itemCount: Int,
    onSelectTheme: (VaultThemePreset) -> Unit,
    onSelectStreamingRegion: (String) -> Unit,
    onAddSourceTag: (String) -> Unit,
    onRemoveSourceTag: (String) -> Unit,
    onToggleSpecials: (Boolean) -> Unit,
    onToggleAutoCheckReleases: (Boolean) -> Unit,
    onToggleReleaseNotifications: (Boolean) -> Unit,
    onUpdateReminderTime: (Int, Int) -> Unit = { _, _ -> },
    onTestAirDateReminder: () -> Unit = {},
    onSendTestNotification: () -> Unit,
    onTogglePinLock: (Boolean) -> Unit,
    onToggleBiometric: (Boolean) -> Unit,
    onUpdatePin: (String) -> Unit,
    onLockNow: () -> Unit,
    onExportWithOptions: (BackupExportDestination, Boolean, String?) -> Unit = { _, _, _ -> },
    cloudBackupState: CloudBackupUiState = CloudBackupUiState(),
    onConnectGoogleDrive: () -> Unit = {},
    onRefreshDriveSnapshots: () -> Unit = {},
    onDisconnectGoogleDrive: () -> Unit = {},
    onDriveConsentResult: (Int, Intent?) -> Unit = { _, _ -> },
    onConsumeDriveConsentPrompt: () -> Unit = {},
    onConsumePendingSaveArtifact: () -> Unit = {},
    onConsumePendingShareArtifact: () -> Unit = {},
    onRestoreDriveSnapshot: (DriveSnapshotSummary) -> Unit = {},
    onDeleteDriveSnapshot: (DriveSnapshotSummary) -> Unit = {},
    onUnlockEncryptedBackup: (String) -> Unit = {},
    onDismissEncryptedPrompt: () -> Unit = {},
    onCommitRestore: (BackupRestoreMode) -> Unit = {},
    onDismissRestorePreview: () -> Unit = {},
    onImportJson: (String) -> Unit,
    onSignOut: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var showPinDialog by remember { mutableStateOf(false) }
    var showRegionDialog by remember { mutableStateOf(false) }
    var showReminderTimeDialog by remember { mutableStateOf(false) }
    var pendingAirDateTest by remember { mutableStateOf(false) }
    var newTagInput by remember { mutableStateOf("") }
    var activeExportDestination by remember { mutableStateOf<BackupExportDestination?>(null) }
    var stagedJsonToSave by remember { mutableStateOf<String?>(null) }
    var snapshotToDelete by remember { mutableStateOf<DriveSnapshotSummary?>(null) }

    val driveConsentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        onDriveConsentResult(result.resultCode, result.data)
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val runAirDateTest = pendingAirDateTest
        pendingAirDateTest = false
        if (granted) {
            if (runAirDateTest) {
                onTestAirDateReminder()
            } else {
                onToggleReleaseNotifications(true)
            }
        } else {
            if (!runAirDateTest) {
                onToggleReleaseNotifications(false)
            }
            scope.launch {
                snackbarHostState.showSnackbar("Notification permission denied. Enable it in Android Settings to receive release alerts.")
            }
        }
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

    LaunchedEffect(cloudBackupState.pendingConsentIntentSender) {
        val sender = cloudBackupState.pendingConsentIntentSender
        if (sender != null) {
            onConsumeDriveConsentPrompt()
            driveConsentLauncher.launch(IntentSenderRequest.Builder(sender).build())
        }
    }

    LaunchedEffect(cloudBackupState.pendingSaveArtifact) {
        val artifact = cloudBackupState.pendingSaveArtifact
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

    LaunchedEffect(cloudBackupState.pendingShareArtifact) {
        val artifact = cloudBackupState.pendingShareArtifact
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
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("settings_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back to vault",
                        tint = VaultTextPrimary
                    )
                }
                Text(
                    text = "Vault Settings",
                    style = MaterialTheme.typography.headlineSmall,
                    color = VaultTextPrimary
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Appearance & Theme
            SettingsSectionCard(title = "Appearance & Theme") {
                Text(
                    text = "Saved locally on this device with instant live preview.",
                    style = MaterialTheme.typography.bodySmall,
                    color = VaultTextSecondary
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    VaultThemePreset.entries.forEach { preset ->
                        ThemeSwatchCard(
                            preset = preset,
                            isSelected = selectedTheme == preset,
                            onClick = { onSelectTheme(preset) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Privacy & Lock
            SettingsSectionCard(title = "Privacy & Vault Lock") {
                SettingsToggleRow(
                    title = "Require Lock on Launch",
                    subtitle = "Show PIN or biometric screen when WatchVault opens.",
                    checked = pinLockEnabled,
                    onCheckedChange = onTogglePinLock
                )
                Spacer(modifier = Modifier.height(10.dp))
                SettingsToggleRow(
                    title = "Biometric Unlock",
                    subtitle = "Use fingerprint or face unlock when available.",
                    checked = biometricEnabled,
                    onCheckedChange = onToggleBiometric
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { showPinDialog = true },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("change_pin_button"),
                        border = BorderStroke(1.dp, VaultBorder),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Password,
                            contentDescription = null,
                            tint = VaultTextPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Change PIN", color = VaultTextPrimary)
                    }

                    Button(
                        onClick = onLockNow,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("lock_now_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VaultCrimson,
                            contentColor = VaultTextPrimary
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Lock Now")
                    }
                }
            }

            // Manage Source Tags (Synced via Firestore)
            SettingsSectionCard(title = "Synced Source Tags") {
                Text(
                    text = "Tags sync across all your signed-in devices (e.g. Laptop, Phone, Flash Drive).",
                    style = MaterialTheme.typography.bodySmall,
                    color = VaultTextSecondary
                )
                Spacer(modifier = Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    sourceTags.forEach { tag ->
                        InputChip(
                            selected = false,
                            onClick = { },
                            label = { Text(tag, color = VaultTextPrimary) },
                            trailingIcon = {
                                IconButton(
                                    onClick = { onRemoveSourceTag(tag) }
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "Remove $tag tag",
                                        tint = VaultTextSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            },
                            colors = InputChipDefaults.inputChipColors(
                                containerColor = VaultSurfaceElevated
                            )
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = newTagInput,
                        onValueChange = { if (it.length <= 40) newTagInput = it },
                        placeholder = { Text("Add custom tag…", color = VaultTextMuted) },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("new_source_tag_input")
                    )
                    Button(
                        onClick = {
                            if (newTagInput.isNotBlank()) {
                                onAddSourceTag(newTagInput)
                                newTagInput = ""
                            }
                        },
                        modifier = Modifier
                            .height(52.dp)
                            .testTag("add_source_tag_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VaultIndigo,
                            contentColor = VaultTextPrimary
                        )
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = "Add source tag")
                    }
                }
            }

            // TMDB Automation, Alerts & Home Widget
            SettingsSectionCard(title = "Release Alerts, Widget & TMDB") {
                SettingsToggleRow(
                    title = "Auto-Check Waiting Releases",
                    subtitle = "Check TMDB every 12h in the background for new seasons & sequels.",
                    checked = autoCheckReleases,
                    onCheckedChange = onToggleAutoCheckReleases
                )
                Spacer(modifier = Modifier.height(10.dp))
                SettingsToggleRow(
                    title = "Release Push Notifications",
                    subtitle = "Send a local notification when a Waiting show or sequel drops.",
                    checked = releaseNotificationsEnabled,
                    onCheckedChange = { wantEnabled ->
                        if (!wantEnabled) {
                            onToggleReleaseNotifications(false)
                        } else if (ReleaseNotificationHelper.hasNotificationPermission(context)) {
                            onToggleReleaseNotifications(true)
                        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            onToggleReleaseNotifications(true)
                        }
                    }
                )
                Spacer(modifier = Modifier.height(10.dp))
                SettingsToggleRow(
                    title = "Include Specials (Season 0)",
                    subtitle = "Include OVAs and special episodes when loading TV details.",
                    checked = includeSpecials,
                    onCheckedChange = onToggleSpecials
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            if (ReleaseNotificationHelper.hasNotificationPermission(context)) {
                                onSendTestNotification()
                            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("test_notification_button"),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, VaultBorder)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.NotificationsActive,
                            contentDescription = null,
                            tint = VaultIndigo,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Preview Alert", color = VaultTextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }

                    val widgetManager = remember(context) { AppWidgetManager.getInstance(context) }
                    val canPinWidget = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                        widgetManager.isRequestPinAppWidgetSupported
                    if (canPinWidget) {
                        Button(
                            onClick = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                                    widgetManager.isRequestPinAppWidgetSupported
                                ) {
                                    widgetManager.requestPinAppWidget(
                                        ComponentName(context, WatchVaultWidgetReceiver::class.java),
                                        null,
                                        null
                                    )
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("pin_home_widget_button"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VaultCrimson,
                                contentColor = VaultTextPrimary
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Widgets,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Add Widget", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
                val activeTimeLabel = ReleaseNotificationHelper.formatTimeLabel(reminderHour, reminderMinute)
                val presetHours = remember { listOf(8, 9, 12, 18, 20) }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Air-Day Calendar Alert Time",
                                style = MaterialTheme.typography.titleSmall,
                                color = VaultTextPrimary
                            )
                            Text(
                                text = "Armed calendar reminders fire on the air date at this local time.",
                                style = MaterialTheme.typography.bodySmall,
                                color = VaultTextSecondary
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = VaultIndigo.copy(alpha = 0.2f),
                            border = BorderStroke(1.dp, VaultIndigo.copy(alpha = 0.45f))
                        ) {
                            Text(
                                text = activeTimeLabel,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = VaultTextPrimary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        presetHours.forEach { presetHour ->
                            val selected = reminderHour == presetHour && reminderMinute == 0
                            FilterChip(
                                selected = selected,
                                onClick = { onUpdateReminderTime(presetHour, 0) },
                                label = {
                                    Text(ReleaseNotificationHelper.formatTimeLabel(presetHour, 0))
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = VaultCrimson,
                                    selectedLabelColor = VaultTextPrimary,
                                    containerColor = VaultSurfaceElevated,
                                    labelColor = VaultTextSecondary
                                ),
                                modifier = Modifier.testTag("reminder_hour_preset_$presetHour")
                            )
                        }
                        val isCustom = reminderMinute != 0 || reminderHour !in presetHours
                        FilterChip(
                            selected = isCustom,
                            onClick = { showReminderTimeDialog = true },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.Schedule,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = {
                                Text(if (isCustom) activeTimeLabel else "Custom…")
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = VaultIndigo,
                                selectedLabelColor = VaultTextPrimary,
                                containerColor = VaultSurfaceElevated,
                                labelColor = VaultTextSecondary
                            ),
                            modifier = Modifier.testTag("reminder_hour_custom")
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            if (ReleaseNotificationHelper.hasNotificationPermission(context)) {
                                onTestAirDateReminder()
                            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                pendingAirDateTest = true
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                onTestAirDateReminder()
                            }
                        },
                        enabled = !isTestingAirDateReminder,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("test_air_date_reminder_button"),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, VaultIndigo.copy(alpha = 0.55f))
                    ) {
                        if (isTestingAirDateReminder) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = VaultIndigo,
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Running Scheduled Check…", color = VaultTextPrimary)
                        } else {
                            Icon(
                                imageVector = Icons.Filled.NotificationsActive,
                                contentDescription = null,
                                tint = VaultIndigo,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (armedReminderCount > 0) {
                                    "Test Air-Day Reminder ($armedReminderCount armed)"
                                } else {
                                    "Test Air-Day Reminder"
                                },
                                color = VaultTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (!airDateTestStatus.isNullOrBlank()) {
                        Text(
                            text = airDateTestStatus,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (airDateTestStatus.startsWith("Verified")) VaultIndigo else VaultTextSecondary,
                            modifier = Modifier.testTag("air_date_test_status_text")
                        )
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
                val activeRegionLabel = if (streamingRegion.isBlank()) {
                    "Auto (Detected: $resolvedStreamingRegion)"
                } else {
                    TmdbDiscoveryCatalog.supportedRegions
                        .firstOrNull { it.first == streamingRegion }
                        ?.second ?: streamingRegion
                }
                GlassSurface(
                    onClick = { showRegionDialog = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("streaming_region_button"),
                    shape = RoundedCornerShape(12.dp),
                    elevated = true
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Language,
                            contentDescription = null,
                            tint = VaultCrimson,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Streaming Availability Region",
                                style = MaterialTheme.typography.titleSmall,
                                color = VaultTextPrimary
                            )
                            Text(
                                text = activeRegionLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = VaultTextSecondary
                            )
                        }
                        Text(
                            text = "Change",
                            style = MaterialTheme.typography.labelLarge,
                            color = VaultCrimson
                        )
                    }
                }
            }

            // Cloud Backup & Secure JSON
            CloudBackupVaultCard(
                itemCount = itemCount,
                cloudState = cloudBackupState,
                onConnectDrive = onConnectGoogleDrive,
                onRefreshSnapshots = onRefreshDriveSnapshots,
                onDisconnectDrive = onDisconnectGoogleDrive,
                onOpenExportOptions = { destination -> activeExportDestination = destination },
                onRestoreSnapshot = onRestoreDriveSnapshot,
                onRequestDeleteSnapshot = { snap -> snapshotToDelete = snap },
                onImportLocalFile = {
                    importFileLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                }
            )

            // Account
            SettingsSectionCard(title = "Cloud Sync Account") {
                Text(
                    text = userEmail?.takeIf { it.isNotBlank() } ?: "Signed in with Google",
                    style = MaterialTheme.typography.bodyMedium,
                    color = VaultTextPrimary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Real-time sync active with offline cache enabled.",
                    style = MaterialTheme.typography.bodySmall,
                    color = VaultTextSecondary
                )
                Spacer(modifier = Modifier.height(12.dp))
                FrostedHairlineDivider()
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedButton(
                    onClick = onSignOut,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("sign_out_button"),
                    border = BorderStroke(1.dp, VaultCrimson.copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.Logout,
                        contentDescription = null,
                        tint = VaultCrimson,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Sign Out", color = VaultCrimson)
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
    }

    if (showPinDialog) {
        ChangePinDialog(
            onDismiss = { showPinDialog = false },
            onConfirm = { newPin ->
                onUpdatePin(newPin)
                showPinDialog = false
            }
        )
    }

    if (showRegionDialog) {
        StreamingRegionPickerDialog(
            currentRegion = streamingRegion,
            resolvedRegion = resolvedStreamingRegion,
            onSelectRegion = { code ->
                onSelectStreamingRegion(code)
                showRegionDialog = false
            },
            onDismiss = { showRegionDialog = false }
        )
    }

    if (showReminderTimeDialog) {
        val pickerState = rememberTimePickerState(
            initialHour = reminderHour.coerceIn(0, 23),
            initialMinute = reminderMinute.coerceIn(0, 59),
            is24Hour = false
        )
        AlertDialog(
            onDismissRequest = { showReminderTimeDialog = false },
            containerColor = frostedDialogContainerColor(),
            title = { Text("Pick Air-Day Alert Time", color = VaultTextPrimary) },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    TimePicker(
                        state = pickerState,
                        colors = TimePickerDefaults.colors(
                            clockDialColor = VaultSurfaceElevated,
                            selectorColor = VaultCrimson,
                            containerColor = VaultSurfaceElevated,
                            timeSelectorSelectedContainerColor = VaultCrimson.copy(alpha = 0.25f),
                            timeSelectorSelectedContentColor = VaultTextPrimary,
                            timeSelectorUnselectedContainerColor = VaultSurfaceElevated,
                            timeSelectorUnselectedContentColor = VaultTextSecondary
                        )
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateReminderTime(pickerState.hour, pickerState.minute)
                        showReminderTimeDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VaultCrimson,
                        contentColor = VaultTextPrimary
                    ),
                    modifier = Modifier.testTag("confirm_custom_reminder_time")
                ) {
                    Text("Save Time")
                }
            },
            dismissButton = {
                TextButton(onClick = { showReminderTimeDialog = false }) {
                    Text("Cancel", color = VaultTextSecondary)
                }
            }
        )
    }

    val pendingExportDest = activeExportDestination
    if (pendingExportDest != null) {
        SecureBackupExportDialog(
            destination = pendingExportDest,
            onDismiss = { activeExportDestination = null },
            onConfirmExport = { includePlaylistsAndTags, passphrase ->
                activeExportDestination = null
                onExportWithOptions(pendingExportDest, includePlaylistsAndTags, passphrase)
            }
        )
    }

    val pendingEncrypted = cloudBackupState.pendingEncryptedImport
    if (pendingEncrypted != null) {
        PassphraseDecryptDialog(
            pending = pendingEncrypted,
            onDismiss = onDismissEncryptedPrompt,
            onDecrypt = onUnlockEncryptedBackup
        )
    }

    val pendingPreview = cloudBackupState.pendingRestorePreview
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
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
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
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedTrackColor = VaultIndigo)
        )
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    GlassSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = VaultTextPrimary
            )
            Spacer(modifier = Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun ChangePinDialog(
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var pin1 by remember { mutableStateOf("") }
    var pin2 by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = frostedDialogContainerColor(),
        title = {
            Text("Change 4-Digit PIN", color = VaultTextPrimary)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = pin1,
                    onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) pin1 = it },
                    label = { Text("New 4-digit PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = pin2,
                    onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) pin2 = it },
                    label = { Text("Confirm PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (error != null) {
                    Text(
                        text = error.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = VaultCrimson
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    when {
                        pin1.length != 4 -> error = "PIN must be 4 digits"
                        pin1 != pin2 -> error = "PINs do not match"
                        else -> onConfirm(pin1)
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = VaultCrimson,
                    contentColor = VaultTextPrimary
                )
            ) {
                Text("Update PIN")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = VaultTextSecondary)
            }
        }
    )
}

@Composable
private fun ThemeSwatchCard(
    preset: VaultThemePreset,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = remember(preset) { paletteForPreset(preset) }

    GlassSurface(
        onClick = onClick,
        modifier = modifier.testTag("theme_swatch_${preset.storageKey}"),
        shape = RoundedCornerShape(14.dp),
        elevated = true,
        borderOverride = if (isSelected) {
            glassSpecularBorder(width = 2.dp, accentGlow = VaultCrimson)
        } else null
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Mini UI Swatch Preview (with glass + ambient glow preview)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(10.dp),
                color = palette.background,
                border = BorderStroke(
                    1.dp,
                    Brush.linearGradient(listOf(palette.glassSpecularStart, palette.glassSpecularEnd))
                )
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.radialGradient(
                                colors = listOf(palette.ambientOrbPrimary, palette.ambientOrbSecondary, Color.Transparent)
                            )
                        )
                        .padding(6.dp)
                ) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(24.dp)
                            .align(Alignment.TopCenter),
                        shape = RoundedCornerShape(6.dp),
                        color = palette.glassFillTop,
                        border = BorderStroke(
                            0.75.dp,
                            Brush.linearGradient(listOf(palette.glassSpecularStart, palette.glassSpecularEnd))
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(16.dp)
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(palette.primary)
                            )
                            Box(
                                modifier = Modifier
                                    .width(10.dp)
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(palette.secondary)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(horizontal = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(palette.primary)
                        )
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(palette.secondarySoft)
                        )
                    }

                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = "${preset.displayName} active",
                            tint = palette.primary,
                            modifier = Modifier
                                .size(16.dp)
                                .align(Alignment.BottomEnd)
                        )
                    }
                }
            }

            Column {
                Text(
                    text = preset.displayName,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                    color = VaultTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = preset.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = VaultTextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun StreamingRegionPickerDialog(
    currentRegion: String,
    resolvedRegion: String,
    onSelectRegion: (String) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = frostedDialogContainerColor(),
        title = {
            Column {
                Text("Streaming Region", color = VaultTextPrimary)
                Text(
                    text = "Used for TMDB Where to Stream providers (Auto: $resolvedRegion)",
                    style = MaterialTheme.typography.bodySmall,
                    color = VaultTextSecondary
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(340.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                TmdbDiscoveryCatalog.supportedRegions.forEach { (code, label) ->
                    val isSelected = currentRegion.equals(code, ignoreCase = true)
                    GlassSurface(
                        onClick = { onSelectRegion(code) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("region_option_${code.ifBlank { "auto" }}"),
                        shape = RoundedCornerShape(10.dp),
                        elevated = isSelected,
                        tintColor = if (isSelected) VaultCrimson else null,
                        borderOverride = if (isSelected) {
                            glassSpecularBorder(width = 1.dp, accentGlow = VaultCrimson)
                        } else null
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = if (isSelected) Icons.Filled.RadioButtonChecked else Icons.Filled.RadioButtonUnchecked,
                                contentDescription = if (isSelected) "$label selected" else "Select $label",
                                tint = if (isSelected) VaultCrimson else VaultTextMuted,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                color = VaultTextPrimary
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = VaultTextSecondary)
            }
        }
    )
}

