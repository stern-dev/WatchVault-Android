package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.tmdb.TmdbDiscoveryCatalog
import com.example.ui.AccountDeletionStep
import com.example.ui.components.GlassSurface
import com.example.ui.components.frostedDialogContainerColor
import com.example.ui.components.glassSpecularBorder
import com.example.ui.theme.VaultCrimson
import com.example.ui.theme.VaultTextMuted
import com.example.ui.theme.VaultTextPrimary
import com.example.ui.theme.VaultTextSecondary

@Composable
internal fun ChangePinDialog(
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
internal fun DeleteAccountDialog(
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
internal fun StreamingRegionPickerDialog(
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
