package com.example.ui.screens

import android.content.Context
import android.content.ContextWrapper
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.fragment.app.FragmentActivity
import com.example.R
import com.example.data.preferences.PinLockoutState
import com.example.data.preferences.PinSecurityHelper
import com.example.ui.auth.reauthenticateWithGoogle
import com.example.ui.components.AmbientGlassBackdrop
import com.example.ui.components.GlassSurface
import com.example.ui.components.glassSpecularBorder
import com.example.ui.theme.VaultAmber
import com.example.ui.theme.VaultBorder
import com.example.ui.theme.VaultCrimson
import com.example.ui.theme.VaultIndigoSoft
import com.example.ui.theme.VaultSurfaceElevated
import com.example.ui.theme.VaultTextMuted
import com.example.ui.theme.VaultTextPrimary
import com.example.ui.theme.VaultTextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.roundToInt

private tailrec fun Context?.findFragmentActivity(): FragmentActivity? = when (this) {
    is FragmentActivity -> this
    is ContextWrapper -> baseContext.findFragmentActivity()
    else -> null
}

private fun canAuthenticateBiometric(context: Context): Boolean {
    val manager = BiometricManager.from(context)
    val result = manager.canAuthenticate(
        BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.BIOMETRIC_WEAK
    )
    return result == BiometricManager.BIOMETRIC_SUCCESS
}

private fun launchBiometricPrompt(
    activity: FragmentActivity,
    onSuccess: () -> Unit,
    onFailureText: (String) -> Unit
) {
    val executor = ContextCompat.getMainExecutor(activity)
    val prompt = BiometricPrompt(
        activity,
        executor,
        object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                super.onAuthenticationSucceeded(result)
                onSuccess()
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                super.onAuthenticationError(errorCode, errString)
                if (errorCode != BiometricPrompt.ERROR_USER_CANCELED &&
                    errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON &&
                    errorCode != BiometricPrompt.ERROR_CANCELED
                ) {
                    onFailureText(errString.toString())
                }
            }
        }
    )
    val info = BiometricPrompt.PromptInfo.Builder()
        .setTitle("Unlock WatchVault")
        .setSubtitle("Verify your identity to access your vault")
        .setNegativeButtonText("Use PIN")
        .build()
    prompt.authenticate(info)
}

private fun formatCooldown(seconds: Int): String {
    val m = seconds / 60
    val s = seconds % 60
    return String.format(Locale.US, "%02d:%02d", m, s)
}

@Composable
fun PinLockScreen(
    biometricEnabled: Boolean,
    lockoutState: PinLockoutState,
    onVerifyPin: suspend (String) -> Boolean,
    onRecordFailedAttempt: suspend () -> PinLockoutState,
    onResetLockout: suspend () -> Unit,
    onResetPinViaGoogle: () -> Unit,
    onUnlocked: () -> Unit
) {
    val context = LocalContext.current
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var biometricAvailable by remember(context) { mutableStateOf(false) }
    val showBiometric = biometricEnabled && biometricAvailable

    var enteredPin by remember { mutableStateOf("") }
    var isVerifying by remember { mutableStateOf(false) }
    var isError by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var biometricMessage by remember { mutableStateOf<String?>(null) }
    var isResettingWithGoogle by remember { mutableStateOf(false) }
    var remainingSeconds by remember { mutableIntStateOf(0) }
    val shakeOffset = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(lockoutState.lockoutUntilMillis) {
        while (true) {
            val left = lockoutState.remainingCooldownSeconds(System.currentTimeMillis())
            remainingSeconds = left
            if (left <= 0) break
            delay(500)
        }
    }

    val isLockedOut = remainingSeconds > 0

    fun triggerBiometric() {
        val activity = context.findFragmentActivity() ?: return
        biometricMessage = null
        launchBiometricPrompt(
            activity = activity,
            onSuccess = {
                scope.launch {
                    onResetLockout()
                    onUnlocked()
                }
            },
            onFailureText = { msg -> biometricMessage = msg }
        )
    }

    LaunchedEffect(context, biometricEnabled, isLockedOut) {
        val available = withContext(Dispatchers.Default) { canAuthenticateBiometric(context) }
        biometricAvailable = available
        if (biometricEnabled && available && !isLockedOut) {
            withFrameNanos { }
            delay(120)
            triggerBiometric()
        }
    }

    fun appendDigit(digit: String) {
        if (isLockedOut || isVerifying || enteredPin.length >= PinSecurityHelper.PIN_LENGTH) return
        isError = false
        errorMessage = null
        biometricMessage = null
        val updated = enteredPin + digit
        enteredPin = updated
        if (updated.length == PinSecurityHelper.PIN_LENGTH) {
            isVerifying = true
            scope.launch {
                val matches = onVerifyPin(updated)
                if (matches) {
                    onResetLockout()
                    isVerifying = false
                    onUnlocked()
                } else {
                    val nextLockout = onRecordFailedAttempt()
                    val triesLeft = (PinSecurityHelper.MAX_FAILED_ATTEMPTS_BEFORE_LOCKOUT - nextLockout.failedAttempts)
                        .coerceAtLeast(0)
                    isVerifying = false
                    isError = true
                    errorMessage = when {
                        nextLockout.isLockedOut(System.currentTimeMillis()) -> null
                        triesLeft == 1 -> context.getString(R.string.pin_incorrect_retry_one)
                        else -> context.getString(R.string.pin_incorrect_retry, triesLeft)
                    }
                    shakeOffset.snapTo(0f)
                    val deltas = listOf(-18f, 18f, -14f, 14f, -8f, 0f)
                    for (d in deltas) {
                        shakeOffset.animateTo(d, animationSpec = spring(stiffness = 2200f))
                    }
                    delay(180)
                    enteredPin = ""
                }
            }
        }
    }

    AmbientGlassBackdrop {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 360.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                GlassSurface(
                    modifier = Modifier.size(60.dp),
                    shape = CircleShape,
                    tintColor = if (isLockedOut) VaultAmber else VaultCrimson,
                    borderOverride = glassSpecularBorder(
                        accentGlow = (if (isLockedOut) VaultAmber else VaultCrimson).copy(alpha = 0.78f)
                    )
                ) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isLockedOut) Icons.Filled.Timer else Icons.Filled.Lock,
                            contentDescription = stringResource(R.string.pin_unlock_title),
                            tint = if (isLockedOut) VaultAmber else VaultCrimson,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = stringResource(R.string.pin_unlock_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = VaultTextPrimary
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = when {
                        isLockedOut -> stringResource(
                            R.string.pin_lockout_banner,
                            formatCooldown(remainingSeconds)
                        )
                        isError && !errorMessage.isNullOrBlank() -> errorMessage.orEmpty()
                        biometricMessage != null -> biometricMessage.orEmpty()
                        else -> stringResource(R.string.pin_enter_prompt)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = when {
                        isLockedOut -> VaultAmber
                        isError -> VaultCrimson
                        else -> VaultTextSecondary
                    },
                    textAlign = TextAlign.Center,
                    modifier = Modifier.testTag("pin_status_message")
                )

                Spacer(modifier = Modifier.height(24.dp))

                Row(
                    modifier = Modifier.offset { IntOffset(shakeOffset.value.roundToInt(), 0) },
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(PinSecurityHelper.PIN_LENGTH) { index ->
                        val filled = index < enteredPin.length
                        val dotColor by animateColorAsState(
                            targetValue = when {
                                isLockedOut -> VaultAmber.copy(alpha = 0.4f)
                                isError -> VaultCrimson
                                filled -> VaultCrimson
                                else -> VaultSurfaceElevated
                            },
                            label = "pinDot"
                        )
                        Surface(
                            modifier = Modifier.size(18.dp),
                            shape = CircleShape,
                            color = dotColor,
                            border = BorderStroke(
                                width = 1.5.dp,
                                color = if (filled || isError) dotColor else VaultBorder
                            )
                        ) {}
                    }
                }

                if (showBiometric && !isLockedOut) {
                    Spacer(modifier = Modifier.height(18.dp))
                    OutlinedButton(
                        onClick = { triggerBiometric() },
                        border = glassSpecularBorder(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("biometric_unlock_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Fingerprint,
                            contentDescription = null,
                            tint = VaultIndigoSoft,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Use Biometrics", color = VaultTextPrimary)
                    }
                }

                Spacer(modifier = Modifier.height(28.dp))

                val rows = listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9"),
                    listOf("CLR", "0", "DEL")
                )

                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    rows.forEach { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            row.forEach { key ->
                                when (key) {
                                    "CLR" -> {
                                        GlassSurface(
                                            onClick = {
                                                if (!isLockedOut) {
                                                    enteredPin = ""
                                                    isError = false
                                                    errorMessage = null
                                                }
                                            },
                                            modifier = Modifier
                                                .size(72.dp)
                                                .testTag("pin_key_clear"),
                                            shape = CircleShape,
                                            elevated = false
                                        ) {
                                            Box(
                                                modifier = Modifier.fillMaxSize(),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = "Clear",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = if (isLockedOut) VaultTextMuted.copy(alpha = 0.4f) else VaultTextMuted
                                                )
                                            }
                                        }
                                    }
                                    "DEL" -> {
                                        GlassSurface(
                                            onClick = {
                                                if (!isLockedOut && enteredPin.isNotEmpty()) {
                                                    enteredPin = enteredPin.dropLast(1)
                                                    isError = false
                                                    errorMessage = null
                                                }
                                            },
                                            modifier = Modifier
                                                .size(72.dp)
                                                .testTag("pin_key_backspace"),
                                            shape = CircleShape,
                                            elevated = false
                                        ) {
                                            Box(
                                                modifier = Modifier.fillMaxSize(),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Filled.Backspace,
                                                    contentDescription = "Backspace",
                                                    tint = if (isLockedOut) VaultTextSecondary.copy(alpha = 0.35f) else VaultTextSecondary,
                                                    modifier = Modifier.size(22.dp)
                                                )
                                            }
                                        }
                                    }
                                    else -> {
                                        GlassSurface(
                                            onClick = { appendDigit(key) },
                                            modifier = Modifier
                                                .size(72.dp)
                                                .testTag("pin_key_$key"),
                                            shape = CircleShape,
                                            elevated = !isLockedOut
                                        ) {
                                            Box(
                                                modifier = Modifier.fillMaxSize(),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = key,
                                                    style = MaterialTheme.typography.headlineMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = if (isLockedOut) VaultTextPrimary.copy(alpha = 0.35f) else VaultTextPrimary
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                TextButton(
                    onClick = {
                        if (isResettingWithGoogle) return@TextButton
                        isResettingWithGoogle = true
                        biometricMessage = null
                        errorMessage = null
                        isError = false
                        scope.launch {
                            val result = reauthenticateWithGoogle(context, credentialManager)
                            isResettingWithGoogle = false
                            result.onSuccess {
                                onResetPinViaGoogle()
                            }.onFailure { err ->
                                biometricMessage = err.localizedMessage
                                    ?: context.getString(R.string.pin_reset_google_mismatch)
                            }
                        }
                    },
                    enabled = !isResettingWithGoogle,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("reset_pin_with_google_button")
                ) {
                    if (isResettingWithGoogle) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            color = VaultIndigoSoft,
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.pin_reset_google_verifying),
                            color = VaultIndigoSoft
                        )
                    } else {
                        Text(
                            text = stringResource(R.string.pin_reset_google),
                            color = VaultIndigoSoft
                        )
                    }
                }
            }
        }
    }
}
