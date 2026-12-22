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
        val DAY_BEFORE_REMINDER_ENABLED = booleanPreferencesKey("air_date_day_before_enabled")
        val LAST_FIRED_AIR_DATES = stringPreferencesKey("last_fired_air_dates_json")
        val DRIVE_BACKUP_CONNECTED = booleanPreferencesKey("drive_backup_connected")
        val LAST_CLOUD_BACKUP_MILLIS = longPreferencesKey("last_cloud_backup_millis")
        val AUTO_CLOUD_BACKUP_ENABLED = booleanPreferencesKey("auto_cloud_backup_enabled")
        val LAST_AUTO_BACKUP_STATUS = stringPreferencesKey("last_auto_backup_status")
        val BACKUP_RETENTION_LIMIT = intPreferencesKey("backup_retention_limit")
        val DEFAULT_ENCRYPT_BACKUPS = booleanPreferencesKey("default_encrypt_backups")
        val ALLOW_UNENCRYPTED_AUTO_BACKUP = booleanPreferencesKey("allow_unencrypted_auto_backup")
        val BACKUP_PASSPHRASE_HINT = stringPreferencesKey("backup_passphrase_hint")
        val LAST_SEEN_WRAPPED_YEAR = intPreferencesKey("last_seen_wrapped_year")
        val PREFERRED_WRAPPED_THEME = stringPreferencesKey("preferred_wrapped_theme")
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

    val dayBeforeReminderEnabled: Flow<Boolean> = context.watchVaultDataStore.data.map { prefs ->
        prefs[Keys.DAY_BEFORE_REMINDER_ENABLED] ?: false
    }

    val driveBackupConnected: Flow<Boolean> = context.watchVaultDataStore.data.map { prefs ->
        prefs[Keys.DRIVE_BACKUP_CONNECTED] ?: false
    }

    val lastCloudBackupMillis: Flow<Long?> = context.watchVaultDataStore.data.map { prefs ->
        prefs[Keys.LAST_CLOUD_BACKUP_MILLIS]?.takeIf { it > 0L }
    }

    val autoCloudBackupEnabled: Flow<Boolean> = context.watchVaultDataStore.data.map { prefs ->
        prefs[Keys.AUTO_CLOUD_BACKUP_ENABLED] ?: false
    }

    val lastAutoBackupStatus: Flow<String> = context.watchVaultDataStore.data.map { prefs ->
        prefs[Keys.LAST_AUTO_BACKUP_STATUS].orEmpty()
    }

    val backupRetentionLimit: Flow<Int> = context.watchVaultDataStore.data.map { prefs ->
        val raw = prefs[Keys.BACKUP_RETENTION_LIMIT] ?: DEFAULT_RETENTION_LIMIT
        if (raw in VALID_RETENTION_LIMITS) raw else DEFAULT_RETENTION_LIMIT
    }

    val defaultEncryptBackups: Flow<Boolean> = context.watchVaultDataStore.data.map { prefs ->
        prefs[Keys.DEFAULT_ENCRYPT_BACKUPS] ?: false
    }

    val allowUnencryptedAutoBackup: Flow<Boolean> = context.watchVaultDataStore.data.map { prefs ->
        prefs[Keys.ALLOW_UNENCRYPTED_AUTO_BACKUP] ?: false
    }

    val backupPassphraseHint: Flow<String> = context.watchVaultDataStore.data.map { prefs ->
        prefs[Keys.BACKUP_PASSPHRASE_HINT].orEmpty().take(MAX_PASSPHRASE_HINT_LENGTH)
    }

    val lastSeenWrappedYear: Flow<Int> = context.watchVaultDataStore.data.map { prefs ->
        prefs[Keys.LAST_SEEN_WRAPPED_YEAR] ?: 0
    }

    val preferredWrappedTheme: Flow<String> = context.watchVaultDataStore.data.map { prefs ->
        prefs[Keys.PREFERRED_WRAPPED_THEME].orEmpty()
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

    suspend fun setDayBeforeReminderEnabled(enabled: Boolean) {
        context.watchVaultDataStore.edit { prefs ->
            prefs[Keys.DAY_BEFORE_REMINDER_ENABLED] = enabled
        }
    }

    suspend fun getLastFiredAirDate(itemId: String, stageKey: String = STAGE_AIR_DAY): String? {
        val raw = context.watchVaultDataStore.data.first()[Keys.LAST_FIRED_AIR_DATES].orEmpty()
        if (raw.isBlank()) return null
        return try {
            val obj = JSONObject(raw)
            val scopedKey = "$itemId::$stageKey"
            val value = obj.optString(scopedKey).takeIf { it.isNotBlank() }
                ?: if (stageKey == STAGE_AIR_DAY) obj.optString(itemId).takeIf { it.isNotBlank() } else null
            value
        } catch (_: Exception) {
            null
        }
    }

    suspend fun markAirDateFired(itemId: String, dateIso: String, stageKey: String = STAGE_AIR_DAY) {
        context.watchVaultDataStore.edit { prefs ->
            val obj = try {
                val raw = prefs[Keys.LAST_FIRED_AIR_DATES].orEmpty()
                if (raw.isBlank()) JSONObject() else JSONObject(raw)
            } catch (_: Exception) {
                JSONObject()
            }
            obj.put("$itemId::$stageKey", dateIso.take(10))
            // Bound stored keys cleanly
            while (obj.length() > 300) {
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
            var changed = false
            listOf(itemId, "$itemId::$STAGE_AIR_DAY", "$itemId::$STAGE_DAY_BEFORE").forEach { key ->
                if (obj.has(key)) {
                    obj.remove(key)
                    changed = true
                }
            }
            if (changed) {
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

    suspend fun setAutoCloudBackupEnabled(enabled: Boolean) {
        context.watchVaultDataStore.edit { prefs ->
            prefs[Keys.AUTO_CLOUD_BACKUP_ENABLED] = enabled
        }
    }

    suspend fun setLastAutoBackupStatus(status: String) {
        context.watchVaultDataStore.edit { prefs ->
            prefs[Keys.LAST_AUTO_BACKUP_STATUS] = status.trim().take(200)
        }
    }

    suspend fun setBackupRetentionLimit(limit: Int) {
        val safe = if (limit in VALID_RETENTION_LIMITS) limit else DEFAULT_RETENTION_LIMIT
        context.watchVaultDataStore.edit { prefs ->
            prefs[Keys.BACKUP_RETENTION_LIMIT] = safe
        }
    }

    suspend fun setDefaultEncryptBackups(enabled: Boolean) {
        context.watchVaultDataStore.edit { prefs ->
            prefs[Keys.DEFAULT_ENCRYPT_BACKUPS] = enabled
        }
    }

    suspend fun setAllowUnencryptedAutoBackup(allowed: Boolean) {
        context.watchVaultDataStore.edit { prefs ->
            prefs[Keys.ALLOW_UNENCRYPTED_AUTO_BACKUP] = allowed
        }
    }

    suspend fun setBackupPassphraseHint(hint: String) {
        context.watchVaultDataStore.edit { prefs ->
            prefs[Keys.BACKUP_PASSPHRASE_HINT] = hint.trim().take(MAX_PASSPHRASE_HINT_LENGTH)
        }
    }

    suspend fun setLastSeenWrappedYear(year: Int) {
        context.watchVaultDataStore.edit { prefs ->
            prefs[Keys.LAST_SEEN_WRAPPED_YEAR] = year
        }
    }

    suspend fun setPreferredWrappedTheme(themeKey: String) {
        context.watchVaultDataStore.edit { prefs ->
            prefs[Keys.PREFERRED_WRAPPED_THEME] = themeKey.trim().take(40)
        }
    }

    companion object {
        const val DEFAULT_PIN = "1234"
        const val DEFAULT_REMINDER_HOUR = 9
        const val DEFAULT_REMINDER_MINUTE = 0
        const val DEFAULT_RETENTION_LIMIT = 10
        const val MAX_PASSPHRASE_HINT_LENGTH = 120
        const val STAGE_AIR_DAY = "air_day"
        const val STAGE_DAY_BEFORE = "day_before"
        val VALID_RETENTION_LIMITS = listOf(5, 10, 25, 0) // 0 means Unlimited
    }
}
