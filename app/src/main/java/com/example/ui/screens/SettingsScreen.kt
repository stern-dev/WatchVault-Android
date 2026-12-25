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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.DeleteForever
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
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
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

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean = true,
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
                color = if (enabled) VaultTextPrimary else VaultTextMuted
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = if (enabled) VaultTextSecondary else VaultTextMuted
            )
        }
        Switch(
            checked = checked,
            enabled = enabled,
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
    isCreateFlow: Boolean = false,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    val context = LocalContext.current
    var pin1 by remember { mutableStateOf("") }
    var pin2 by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = frostedDialogContainerColor(),
        title = {
            Text(
                stringResource(
                    if (isCreateFlow) R.string.pin_create_dialog_title
                    else R.string.settings_pin_dialog_title
                ),
                color = VaultTextPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (isCreateFlow) {
                    Text(
                        text = stringResource(R.string.pin_create_dialog_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = VaultTextSecondary
                    )
                }
                OutlinedTextField(
                    value = pin1,
                    onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) pin1 = it },
                    label = { Text(stringResource(R.string.settings_pin_new_label)) },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("pin_dialog_first_input")
                )
                OutlinedTextField(
                    value = pin2,
                    onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) pin2 = it },
                    label = { Text(stringResource(R.string.settings_pin_confirm_label)) },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("pin_dialog_confirm_input")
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
                        pin1.length != 4 -> error = context.getString(R.string.settings_pin_error_length)
                        pin1 != pin2 -> error = context.getString(R.string.settings_pin_error_mismatch)
                        else -> onConfirm(pin1)
                    }
                },
                modifier = Modifier.testTag("pin_dialog_confirm_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = VaultCrimson,
                    contentColor = VaultTextPrimary
                )
            ) {
                Text(
                    stringResource(
                        if (isCreateFlow) R.string.pin_create_confirm_button
                        else R.string.settings_pin_update
                    )
                )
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
private fun DeleteAccountDialog(
    itemCount: Int,
    hasDriveConnected: Boolean,
    isDeleting: Boolean,
    currentStep: AccountDeletionStep?,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onConfirm: (deleteDriveBackups: Boolean) -> Unit
) {
    var confirmText by remember { mutableStateOf("") }
    var deleteDriveBackups by remember(hasDriveConnected) { mutableStateOf(false) }
    val canConfirm = !isDeleting && confirmText.trim().equals("DELETE", ignoreCase = false)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = frostedDialogContainerColor(),
        title = {
            Text(
                text = stringResource(R.string.account_delete_dialog_title),
                color = VaultTextPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = stringResource(R.string.account_delete_dialog_body, itemCount),
                    style = MaterialTheme.typography.bodySmall,
                    color = VaultTextSecondary
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(enabled = !isDeleting) { deleteDriveBackups = !deleteDriveBackups }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Checkbox(
                        checked = deleteDriveBackups,
                        onCheckedChange = if (isDeleting) null else { checked -> deleteDriveBackups = checked },
                        colors = CheckboxDefaults.colors(checkedColor = VaultCrimson),
                        modifier = Modifier.testTag("delete_account_drive_checkbox")
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.account_delete_drive_checkbox),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = VaultTextPrimary
                        )
                        Text(
                            text = stringResource(R.string.account_delete_drive_count_hint),
                            style = MaterialTheme.typography.labelSmall,
                            color = VaultTextMuted
                        )
                    }
                }

                OutlinedTextField(
                    value = confirmText,
                    onValueChange = { if (!isDeleting) confirmText = it.uppercase().take(12) },
                    enabled = !isDeleting,
                    label = { Text(stringResource(R.string.account_delete_confirm_hint)) },
                    placeholder = { Text(stringResource(R.string.account_delete_confirm_placeholder)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("delete_account_confirm_input")
                )

                if (isDeleting && currentStep != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = VaultCrimson
                        )
                        Text(
                            text = stringResource(
                                when (currentStep) {
                                    AccountDeletionStep.DRIVE_BACKUPS -> R.string.account_delete_step_drive
                                    AccountDeletionStep.REAUTH_CHECK -> R.string.account_delete_step_reauth
                                    AccountDeletionStep.CLOUD_DATA -> R.string.account_delete_step_cloud
                                    AccountDeletionStep.AUTH_DELETE -> R.string.account_delete_step_auth
                                    AccountDeletionStep.LOCAL_CLEANUP -> R.string.account_delete_step_local
                                }
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = VaultTextPrimary
                        )
                    }
                }

                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = VaultCrimson,
                        modifier = Modifier.testTag("delete_account_error_text")
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(deleteDriveBackups) },
                enabled = canConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = VaultCrimson,
                    contentColor = VaultTextPrimary
                ),
                modifier = Modifier.testTag("delete_account_confirm_button")
            ) {
                Text(stringResource(R.string.account_delete_confirm_button))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isDeleting
            ) {
                Text(stringResource(R.string.common_cancel), color = VaultTextSecondary)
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
                            contentDescription = stringResource(R.string.settings_theme_active_cd, preset.displayName),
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
                Text(stringResource(R.string.settings_region_dialog_title), color = VaultTextPrimary)
                Text(
                    text = stringResource(R.string.settings_region_dialog_subtitle, resolvedRegion),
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
                                contentDescription = stringResource(
                                    if (isSelected) R.string.settings_region_selected_cd
                                    else R.string.settings_region_select_cd,
                                    label
                                ),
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
                Text(stringResource(R.string.common_close), color = VaultTextSecondary)
            }
        }
    )
}

