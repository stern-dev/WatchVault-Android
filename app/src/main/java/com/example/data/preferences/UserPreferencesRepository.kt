package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.VaultThemePreset
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.watchVaultDataStore: DataStore<Preferences> by preferencesDataStore(name = "watchvault_prefs")

class UserPreferencesRepository(private val context: Context) {

    val appContext: Context
        get() = context.applicationContext

    private object Keys {
        val PIN_CODE = stringPreferencesKey("pin_code")
        val PIN_LOCK_ENABLED = booleanPreferencesKey("pin_lock_enabled")
        val BIOMETRIC_ENABLED = booleanPreferencesKey("biometric_enabled")
        val APP_THEME = stringPreferencesKey("app_theme_preset")
        val STREAMING_REGION = stringPreferencesKey("streaming_region")
        val RELEASE_NOTIFICATIONS_ENABLED = booleanPreferencesKey("release_notifications_enabled")
        val LAST_NOTIFIED_SIGNATURE = stringPreferencesKey("last_notified_release_signature")
    }

    val pinCode: Flow<String> = context.watchVaultDataStore.data.map { prefs ->
        prefs[Keys.PIN_CODE]?.takeIf { it.length == 4 } ?: DEFAULT_PIN
    }

    val pinLockEnabled: Flow<Boolean> = context.watchVaultDataStore.data.map { prefs ->
        prefs[Keys.PIN_LOCK_ENABLED] ?: true
    }

    val biometricEnabled: Flow<Boolean> = context.watchVaultDataStore.data.map { prefs ->
        prefs[Keys.BIOMETRIC_ENABLED] ?: true
    }

    val themePreset: Flow<VaultThemePreset> = context.watchVaultDataStore.data.map { prefs ->
        VaultThemePreset.fromKey(prefs[Keys.APP_THEME])
    }

    val streamingRegion: Flow<String> = context.watchVaultDataStore.data.map { prefs ->
        prefs[Keys.STREAMING_REGION].orEmpty().uppercase().take(2)
    }

    val releaseNotificationsEnabled: Flow<Boolean> = context.watchVaultDataStore.data.map { prefs ->
        prefs[Keys.RELEASE_NOTIFICATIONS_ENABLED] ?: false
    }

    val lastNotifiedReleaseSignature: Flow<String> = context.watchVaultDataStore.data.map { prefs ->
        prefs[Keys.LAST_NOTIFIED_SIGNATURE].orEmpty()
    }

    suspend fun setPinCode(newPin: String) {
        require(newPin.length == 4 && newPin.all { it.isDigit() }) { "PIN must be 4 digits" }
        context.watchVaultDataStore.edit { prefs ->
            prefs[Keys.PIN_CODE] = newPin
        }
    }

    suspend fun setPinLockEnabled(enabled: Boolean) {
        context.watchVaultDataStore.edit { prefs ->
            prefs[Keys.PIN_LOCK_ENABLED] = enabled
        }
    }

    suspend fun setBiometricEnabled(enabled: Boolean) {
        context.watchVaultDataStore.edit { prefs ->
            prefs[Keys.BIOMETRIC_ENABLED] = enabled
        }
    }

    suspend fun setThemePreset(preset: VaultThemePreset) {
        context.watchVaultDataStore.edit { prefs ->
            prefs[Keys.APP_THEME] = preset.storageKey
        }
    }

    suspend fun setStreamingRegion(regionCode: String) {
        val clean = regionCode.trim().uppercase().take(2)
        context.watchVaultDataStore.edit { prefs ->
            prefs[Keys.STREAMING_REGION] = clean
        }
    }

    suspend fun setReleaseNotificationsEnabled(enabled: Boolean) {
        context.watchVaultDataStore.edit { prefs ->
            prefs[Keys.RELEASE_NOTIFICATIONS_ENABLED] = enabled
        }
    }

    suspend fun setLastNotifiedReleaseSignature(signature: String) {
        context.watchVaultDataStore.edit { prefs ->
            prefs[Keys.LAST_NOTIFIED_SIGNATURE] = signature.take(300)
        }
    }

    companion object {
        const val DEFAULT_PIN = "1234"
    }
}
