package com.example.ui.screens

import android.Manifest
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Password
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.tmdb.TmdbDiscoveryCatalog
import com.example.notifications.ReleaseNotificationHelper
import com.example.ui.AccountDeletionStep
import com.example.ui.CloudBackupUiState
import com.example.ui.components.AmbientGlassBackdrop
import com.example.ui.components.FrostedHairlineDivider
import com.example.ui.components.GlassSurface
import com.example.ui.components.SmallMetaPill
import com.example.ui.components.formatTimestampDisplay
import com.example.ui.components.frostedBarBrush
import com.example.ui.components.frostedDialogContainerColor
import com.example.ui.components.glassSpecularBorder
import com.example.widget.WatchVaultWidgetReceiver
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
import com.example.ui.theme.VaultThemePreset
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
    hasPinConfigured: Boolean = false,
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
    onCreatePinAndEnableLock: (String) -> Unit = onUpdatePin,
    onRemovePin: () -> Unit = {},
    onLockNow: () -> Unit,
    cloudBackupState: CloudBackupUiState = CloudBackupUiState(),
    onOpenCloudBackupSettings: () -> Unit = {},
    isDeletingAccount: Boolean = false,
    accountDeletionStep: AccountDeletionStep? = null,
    accountDeletionError: String? = null,
    driveBackupCleanupError: String? = null,
    onDeleteAccountConfirmed: (deleteDriveBackups: Boolean) -> Unit = {},
    onDismissAccountDeletionFeedback: () -> Unit = {},
    onSignOut: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var showPinDialog by remember { mutableStateOf(false) }
    var pinDialogCreatesAndEnables by remember { mutableStateOf(false) }
    var showDeleteAccountDialog by remember { mutableStateOf(false) }
    var lastDeleteDriveChoice by remember { mutableStateOf(false) }
    var showRegionDialog by remember { mutableStateOf(false) }
    var showReminderTimeDialog by remember { mutableStateOf(false) }
    var pendingAirDateTest by remember { mutableStateOf(false) }
    var newTagInput by remember { mutableStateOf("") }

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
                snackbarHostState.showSnackbar(context.getString(R.string.settings_notification_denied))
            }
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
                        contentDescription = stringResource(R.string.common_back_to_vault),
                        tint = VaultTextPrimary
                    )
                }
                Text(
                    text = stringResource(R.string.settings_title),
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
            SettingsSectionCard(title = stringResource(R.string.settings_section_appearance)) {
                Text(
                    text = stringResource(R.string.settings_appearance_subtitle),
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
            SettingsSectionCard(title = stringResource(R.string.settings_section_privacy)) {
                Text(
                    text = stringResource(
                        if (hasPinConfigured) R.string.pin_status_configured
                        else R.string.pin_status_not_set
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (hasPinConfigured) VaultEmerald else VaultTextSecondary
                )
                Spacer(modifier = Modifier.height(10.dp))
                SettingsToggleRow(
                    title = stringResource(R.string.settings_lock_on_launch_title),
                    subtitle = stringResource(R.string.settings_lock_on_launch_subtitle),
                    checked = pinLockEnabled && hasPinConfigured,
                    onCheckedChange = { wantEnabled ->
                        if (wantEnabled && !hasPinConfigured) {
                            pinDialogCreatesAndEnables = true
                            showPinDialog = true
                        } else {
                            onTogglePinLock(wantEnabled)
                        }
                    }
                )
                Spacer(modifier = Modifier.height(10.dp))
                SettingsToggleRow(
                    title = stringResource(R.string.settings_biometric_title),
                    subtitle = stringResource(
                        if (hasPinConfigured) R.string.settings_biometric_subtitle
                        else R.string.settings_biometric_requires_pin
                    ),
                    checked = biometricEnabled && hasPinConfigured,
                    enabled = hasPinConfigured,
                    onCheckedChange = onToggleBiometric
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            pinDialogCreatesAndEnables = !hasPinConfigured
                            showPinDialog = true
                        },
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
                        Text(
                            text = stringResource(
                                if (hasPinConfigured) R.string.settings_change_pin
                                else R.string.settings_set_pin
                            ),
                            color = VaultTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Button(
                        onClick = onLockNow,
                        enabled = pinLockEnabled && hasPinConfigured,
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
                        Text(stringResource(R.string.settings_lock_now), maxLines = 1)
                    }
                }
                if (hasPinConfigured) {
                    Spacer(modifier = Modifier.height(6.dp))
                    TextButton(
                        onClick = onRemovePin,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("remove_pin_button")
                    ) {
                        Text(
                            text = stringResource(R.string.settings_remove_pin),
                            color = VaultCrimson
                        )
                    }
                }
            }

            // Manage Source Tags (Synced via Firestore)
            SettingsSectionCard(title = stringResource(R.string.settings_section_tags)) {
                Text(
                    text = stringResource(R.string.settings_tags_subtitle),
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
                                        contentDescription = stringResource(R.string.settings_remove_tag_cd, tag),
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
                        placeholder = {
                            Text(stringResource(R.string.settings_add_tag_placeholder), color = VaultTextMuted)
                        },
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
                        Icon(
                            Icons.Filled.Add,
                            contentDescription = stringResource(R.string.settings_add_tag_cd)
                        )
                    }
                }
            }

            // TMDB Automation, Alerts & Home Widget
            SettingsSectionCard(title = stringResource(R.string.settings_section_automation)) {
                SettingsToggleRow(
                    title = stringResource(R.string.settings_auto_check_title),
                    subtitle = stringResource(R.string.settings_auto_check_subtitle),
                    checked = autoCheckReleases,
                    onCheckedChange = onToggleAutoCheckReleases
                )
                Spacer(modifier = Modifier.height(10.dp))
                SettingsToggleRow(
                    title = stringResource(R.string.settings_push_title),
                    subtitle = stringResource(R.string.settings_push_subtitle),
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
                    title = stringResource(R.string.settings_specials_title),
                    subtitle = stringResource(R.string.settings_specials_subtitle),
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
                        Text(
                            text = stringResource(R.string.settings_preview_alert),
                            color = VaultTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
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
                            Text(
                                text = stringResource(R.string.settings_add_widget),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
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
                                text = stringResource(R.string.settings_alert_time_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = VaultTextPrimary
                            )
                            Text(
                                text = stringResource(R.string.settings_alert_time_subtitle),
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
                                Text(
                                    if (isCustom) activeTimeLabel
                                    else stringResource(R.string.settings_alert_time_custom)
                                )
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
                            Text(
                                text = stringResource(R.string.settings_test_reminder_running),
                                color = VaultTextPrimary
                            )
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
                                    stringResource(R.string.settings_test_reminder_armed, armedReminderCount)
                                } else {
                                    stringResource(R.string.settings_test_reminder)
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
                    stringResource(R.string.settings_region_auto, resolvedStreamingRegion)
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
                                text = stringResource(R.string.settings_region_title),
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
                            text = stringResource(R.string.common_change),
                            style = MaterialTheme.typography.labelLarge,
                            color = VaultCrimson
                        )
                    }
                }
            }

            // Cloud Backup & Encryption Entry Point
            SettingsSectionCard(title = stringResource(R.string.settings_section_backup)) {
                GlassSurface(
                    onClick = onOpenCloudBackupSettings,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("open_cloud_backup_settings_row"),
                    shape = RoundedCornerShape(14.dp),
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
                            imageVector = if (cloudBackupState.isDriveConnected) Icons.Filled.CloudDone else Icons.Filled.CloudOff,
                            contentDescription = null,
                            tint = when {
                                cloudBackupState.needsAttention -> VaultAmber
                                cloudBackupState.isDriveConnected -> VaultEmerald
                                else -> VaultTextMuted
                            },
                            modifier = Modifier.size(24.dp)
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = stringResource(
                                    if (cloudBackupState.isDriveConnected) {
                                        R.string.settings_backup_connected_title
                                    } else {
                                        R.string.settings_backup_setup_title
                                    }
                                ),
                                style = MaterialTheme.typography.titleSmall,
                                color = VaultTextPrimary
                            )
                            Text(
                                text = cloudBackupState.lastCloudBackupMillis?.let {
                                    stringResource(
                                        R.string.settings_backup_last,
                                        formatTimestampDisplay(it),
                                        itemCount
                                    )
                                } ?: stringResource(R.string.settings_backup_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = VaultTextSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                SmallMetaPill(
                                    text = stringResource(
                                        if (cloudBackupState.autoSyncEnabled) {
                                            R.string.settings_backup_daily_wifi
                                        } else {
                                            R.string.settings_backup_manual
                                        }
                                    ),
                                    tint = if (cloudBackupState.autoSyncEnabled) VaultEmerald else VaultTextSecondary
                                )
                                SmallMetaPill(
                                    text = stringResource(
                                        if (cloudBackupState.defaultEncryptEnabled) {
                                            R.string.settings_backup_encrypted
                                        } else {
                                            R.string.settings_backup_json
                                        }
                                    ),
                                    tint = if (cloudBackupState.defaultEncryptEnabled) VaultIndigoSoft else VaultTextSecondary
                                )
                                if (cloudBackupState.isDriveConnected) {
                                    SmallMetaPill(
                                        text = pluralStringResource(
                                            R.plurals.settings_backup_snapshots,
                                            cloudBackupState.snapshots.size,
                                            cloudBackupState.snapshots.size
                                        ),
                                        tint = VaultTextMuted
                                    )
                                }
                            }
                        }
                        Icon(
                            imageVector = Icons.Filled.ChevronRight,
                            contentDescription = stringResource(R.string.settings_open_backup_cd),
                            tint = VaultTextSecondary
                        )
                    }
                }
            }

            // Account
            SettingsSectionCard(title = stringResource(R.string.settings_section_account)) {
                Text(
                    text = userEmail?.takeIf { it.isNotBlank() }
                        ?: stringResource(R.string.settings_signed_in_google),
                    style = MaterialTheme.typography.bodyMedium,
                    color = VaultTextPrimary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.settings_account_subtitle),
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
                    Text(stringResource(R.string.settings_sign_out), color = VaultCrimson)
                }
                Spacer(modifier = Modifier.height(10.dp))
                TextButton(
                    onClick = {
                        onDismissAccountDeletionFeedback()
                        showDeleteAccountDialog = true
                    },
                    enabled = !isDeletingAccount,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("delete_account_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.DeleteForever,
                        contentDescription = null,
                        tint = VaultCrimson.copy(alpha = 0.85f),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.account_delete_button),
                        color = VaultCrimson.copy(alpha = 0.9f)
                    )
                }
            }

            // About & Credits (TMDB Attribution)
            SettingsSectionCard(title = stringResource(R.string.tmdb_section_title)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse("https://www.themoviedb.org/"))
                                )
                            }
                        }
                        .padding(vertical = 6.dp)
                        .testTag("settings_tmdb_attribution_row"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_tmdb_badge),
                        contentDescription = stringResource(R.string.tmdb_badge_cd),
                        modifier = Modifier.height(18.dp)
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.tmdb_open_link_hint),
                            style = MaterialTheme.typography.titleSmall,
                            color = VaultTextPrimary
                        )
                        Text(
                            text = stringResource(R.string.tmdb_attribution_notice),
                            style = MaterialTheme.typography.bodySmall,
                            color = VaultTextSecondary
                        )
                    }
                    Icon(
                        imageVector = Icons.Filled.ChevronRight,
                        contentDescription = null,
                        tint = VaultTextMuted
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
    }

    if (showPinDialog) {
        ChangePinDialog(
            isCreateFlow = pinDialogCreatesAndEnables,
            onDismiss = { showPinDialog = false },
            onConfirm = { newPin ->
                if (pinDialogCreatesAndEnables) {
                    onCreatePinAndEnableLock(newPin)
                } else {
                    onUpdatePin(newPin)
                }
                showPinDialog = false
            }
        )
    }

    if (showDeleteAccountDialog) {
        DeleteAccountDialog(
            itemCount = itemCount,
            hasDriveConnected = cloudBackupState.isDriveConnected,
            isDeleting = isDeletingAccount,
            currentStep = accountDeletionStep,
            errorMessage = accountDeletionError,
            onDismiss = {
                if (!isDeletingAccount) {
                    showDeleteAccountDialog = false
                    onDismissAccountDeletionFeedback()
                }
            },
            onConfirm = { deleteDrive ->
                lastDeleteDriveChoice = deleteDrive
                onDeleteAccountConfirmed(deleteDrive)
            }
        )
    }

    if (driveBackupCleanupError != null) {
        AlertDialog(
            onDismissRequest = onDismissAccountDeletionFeedback,
            containerColor = frostedDialogContainerColor(),
            title = {
                Text(stringResource(R.string.account_delete_drive_failed_title), color = VaultTextPrimary)
            },
            text = {
                Text(
                    stringResource(R.string.account_delete_drive_failed_body, driveBackupCleanupError),
                    color = VaultTextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = { onDeleteAccountConfirmed(false) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VaultCrimson,
                        contentColor = VaultTextPrimary
                    ),
                    modifier = Modifier.testTag("delete_account_continue_without_drive_button")
                ) {
                    Text(stringResource(R.string.account_delete_continue_without_drive))
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = onDismissAccountDeletionFeedback) {
                        Text(stringResource(R.string.common_cancel), color = VaultTextSecondary)
                    }
                    TextButton(
                        onClick = { onDeleteAccountConfirmed(lastDeleteDriveChoice) },
                        modifier = Modifier.testTag("delete_account_retry_drive_button")
                    ) {
                        Text(stringResource(R.string.account_delete_retry), color = VaultIndigoSoft)
                    }
                }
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
            title = { Text(stringResource(R.string.settings_pick_time_title), color = VaultTextPrimary) },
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
                    Text(stringResource(R.string.settings_save_time))
                }
            },
            dismissButton = {
                TextButton(onClick = { showReminderTimeDialog = false }) {
                    Text(stringResource(R.string.common_cancel), color = VaultTextSecondary)
                }
            }
        )
    }
}

