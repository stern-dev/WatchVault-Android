package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.VaultThemePreset
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONObject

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
        val REMINDER_HOUR = intPreferencesKey("air_date_reminder_hour")
        val REMINDER_MINUTE = intPreferencesKey("air_date_reminder_minute")
        val LAST_FIRED_AIR_DATES = stringPreferencesKey("last_fired_air_dates_json")
        val DRIVE_BACKUP_CONNECTED = booleanPreferencesKey("drive_backup_connected")
        val LAST_CLOUD_BACKUP_MILLIS = longPreferencesKey("last_cloud_backup_millis")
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

    val reminderHour: Flow<Int> = context.watchVaultDataStore.data.map { prefs ->
        (prefs[Keys.REMINDER_HOUR] ?: DEFAULT_REMINDER_HOUR).coerceIn(0, 23)
    }

    val reminderMinute: Flow<Int> = context.watchVaultDataStore.data.map { prefs ->
        (prefs[Keys.REMINDER_MINUTE] ?: DEFAULT_REMINDER_MINUTE).coerceIn(0, 59)
    }

    val driveBackupConnected: Flow<Boolean> = context.watchVaultDataStore.data.map { prefs ->
        prefs[Keys.DRIVE_BACKUP_CONNECTED] ?: false
    }

    val lastCloudBackupMillis: Flow<Long?> = context.watchVaultDataStore.data.map { prefs ->
        prefs[Keys.LAST_CLOUD_BACKUP_MILLIS]?.takeIf { it > 0L }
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

    suspend fun setReminderTime(hour: Int, minute: Int) {
        context.watchVaultDataStore.edit { prefs ->
            prefs[Keys.REMINDER_HOUR] = hour.coerceIn(0, 23)
            prefs[Keys.REMINDER_MINUTE] = minute.coerceIn(0, 59)
        }
    }

    suspend fun getLastFiredAirDate(itemId: String): String? {
        val raw = context.watchVaultDataStore.data.first()[Keys.LAST_FIRED_AIR_DATES].orEmpty()
        if (raw.isBlank()) return null
        return try {
            val obj = JSONObject(raw)
            obj.optString(itemId).takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
    }

    suspend fun markAirDateFired(itemId: String, dateIso: String) {
        context.watchVaultDataStore.edit { prefs ->
            val obj = try {
                val raw = prefs[Keys.LAST_FIRED_AIR_DATES].orEmpty()
                if (raw.isBlank()) JSONObject() else JSONObject(raw)
            } catch (_: Exception) {
                JSONObject()
            }
            obj.put(itemId, dateIso.take(10))
            // Bound stored keys cleanly
            while (obj.length() > 150) {
                val firstKey = obj.keys().next()
                obj.remove(firstKey)
            }
            prefs[Keys.LAST_FIRED_AIR_DATES] = obj.toString()
        }
    }

    suspend fun clearAirDateFired(itemId: String) {
        context.watchVaultDataStore.edit { prefs ->
            val raw = prefs[Keys.LAST_FIRED_AIR_DATES].orEmpty()
            if (raw.isBlank()) return@edit
            val obj = try {
                JSONObject(raw)
            } catch (_: Exception) {
                return@edit
            }
            if (obj.has(itemId)) {
                obj.remove(itemId)
                prefs[Keys.LAST_FIRED_AIR_DATES] = obj.toString()
            }
        }
    }

    suspend fun setDriveBackupConnected(connected: Boolean) {
        context.watchVaultDataStore.edit { prefs ->
            prefs[Keys.DRIVE_BACKUP_CONNECTED] = connected
        }
    }

    suspend fun setLastCloudBackupMillis(timestampMillis: Long) {
        context.watchVaultDataStore.edit { prefs ->
            prefs[Keys.LAST_CLOUD_BACKUP_MILLIS] = timestampMillis
        }
    }

    companion object {
        const val DEFAULT_PIN = "1234"
        const val DEFAULT_REMINDER_HOUR = 9
        const val DEFAULT_REMINDER_MINUTE = 0
    }
}
