package com.example

import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.ai.configureAppCheck
import com.example.data.firestore.FirestoreInstanceProvider
import com.example.data.firestore.MediaRepository
import com.example.data.preferences.PinSecurityHelper
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.tmdb.TmdbService
import com.example.notifications.ReleaseNotificationHelper
import com.example.ui.WatchVaultViewModel
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOut
import com.example.ui.screens.HomeShell
import com.example.ui.screens.PinLockScreen
import com.example.ui.theme.VaultBackground
import com.example.ui.theme.VaultCrimson
import com.example.ui.theme.VaultThemePreset
import com.example.ui.theme.WatchVaultTheme
import com.example.widget.WidgetSnapshotStore
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MainActivity : FragmentActivity() {
    private var deepLinkBucket by mutableStateOf<String?>(null)
    private var deepLinkItemId by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        extractNotificationDeepLink(intent)
        configureAppCheck(this, intent)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            val context = LocalContext.current
            val appContext = remember(context) { context.applicationContext }
            val prefsRepo = remember(appContext) { UserPreferencesRepository(appContext) }
            val themePreset by prefsRepo.themePreset.collectAsStateWithLifecycle(
                initialValue = VaultThemePreset.DARK_SLATE
            )

            LaunchedEffect(appContext) {
                withContext(Dispatchers.IO) {
                    ReleaseNotificationHelper.ensureChannel(appContext)
                }
            }

            WatchVaultTheme(themePreset = themePreset) {
                AppContent(
                    preferencesRepository = prefsRepo,
                    deepLinkBucket = deepLinkBucket,
                    deepLinkItemId = deepLinkItemId,
                    onConsumeDeepLink = {
                        deepLinkBucket = null
                        deepLinkItemId = null
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractNotificationDeepLink(intent)
    }

    private fun extractNotificationDeepLink(intent: Intent?) {
        val bucket = intent?.getStringExtra(ReleaseNotificationHelper.EXTRA_OPEN_BUCKET)
        val itemId = intent?.getStringExtra(ReleaseNotificationHelper.EXTRA_OPEN_ITEM_ID)
        if (!bucket.isNullOrBlank()) deepLinkBucket = bucket
        if (!itemId.isNullOrBlank()) deepLinkItemId = itemId
    }
}

@Composable
fun AppContent(
    preferencesRepository: UserPreferencesRepository,
    deepLinkBucket: String? = null,
    deepLinkItemId: String? = null,
    onConsumeDeepLink: () -> Unit = {}
) {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    val appContext = LocalContext.current.applicationContext
    if (user == null) {
        LaunchedEffect(Unit) {
            WidgetSnapshotStore.clearAndRefresh(appContext)
        }
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        val uid = user.uid
        key(uid) {
            AuthenticatedVaultRoot(
                currentUserId = uid,
                userEmail = user.email,
                preferencesRepository = preferencesRepository,
                deepLinkBucket = deepLinkBucket,
                deepLinkItemId = deepLinkItemId,
                onConsumeDeepLink = onConsumeDeepLink
            )
        }
    }
}

@Composable
private fun AuthenticatedVaultRoot(
    currentUserId: String,
    userEmail: String?,
    preferencesRepository: UserPreferencesRepository,
    deepLinkBucket: String? = null,
    deepLinkItemId: String? = null,
    onConsumeDeepLink: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    val viewModel: WatchVaultViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val db = FirestoreInstanceProvider.get(app)
                WatchVaultViewModel(
                    mediaRepository = MediaRepository(db),
                    tmdbService = TmdbService(),
                    preferencesRepository = preferencesRepository,
                    currentUserId = currentUserId
                )
            }
        }
    )

    val hasPinConfigured by viewModel.hasPinConfigured.collectAsStateWithLifecycle()
    val pinLockEnabled by viewModel.pinLockEnabled.collectAsStateWithLifecycle()
    val pinLockoutState by viewModel.pinLockoutState.collectAsStateWithLifecycle()
    val biometricEnabled by viewModel.biometricEnabled.collectAsStateWithLifecycle()

    var hasUnlockedThisSession by remember(currentUserId) { mutableStateOf(false) }
    var initializedLockGate by remember(currentUserId) { mutableStateOf(false) }
    var backgroundedAtElapsedMillis by remember(currentUserId) { mutableStateOf<Long?>(null) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, pinLockEnabled, hasPinConfigured) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    backgroundedAtElapsedMillis = SystemClock.elapsedRealtime()
                }
                Lifecycle.Event.ON_START -> {
                    if (PinSecurityHelper.shouldRelockAfterBackground(
                            pinLockEnabled = pinLockEnabled == true,
                            hasPinConfigured = hasPinConfigured,
                            backgroundedAtElapsedMillis = backgroundedAtElapsedMillis,
                            returnedAtElapsedMillis = SystemClock.elapsedRealtime()
                        )
                    ) {
                        hasUnlockedThisSession = false
                    }
                    backgroundedAtElapsedMillis = null
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(pinLockEnabled) {
        val enabled = pinLockEnabled ?: return@LaunchedEffect
        if (!initializedLockGate) {
            initializedLockGate = true
            hasUnlockedThisSession = !enabled
        } else if (!enabled) {
            hasUnlockedThisSession = true
        }
    }

    if (pinLockEnabled == null && !initializedLockGate) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(VaultBackground),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(color = VaultCrimson)
        }
    } else if (!hasUnlockedThisSession && pinLockEnabled == true && hasPinConfigured) {
        PinLockScreen(
            biometricEnabled = biometricEnabled,
            lockoutState = pinLockoutState,
            onVerifyPin = viewModel::verifyPin,
            onRecordFailedAttempt = viewModel::recordFailedPinAttempt,
            onResetLockout = viewModel::resetPinLockout,
            onResetPinViaGoogle = {
                viewModel.removePinAndDisableLock(
                    message = context.getString(R.string.pin_reset_google_success)
                )
                hasUnlockedThisSession = true
            },
            onUnlocked = { hasUnlockedThisSession = true }
        )
    } else {
        HomeShell(
            viewModel = viewModel,
            userEmail = userEmail,
            deepLinkBucket = deepLinkBucket,
            deepLinkItemId = deepLinkItemId,
            onConsumeDeepLink = onConsumeDeepLink,
            onLockNow = {
                if (pinLockEnabled == true && hasPinConfigured) {
                    hasUnlockedThisSession = false
                }
            },
            onSignOut = {
                signOut(credentialManager = credentialManager, scope = scope)
            }
        )
    }
}
