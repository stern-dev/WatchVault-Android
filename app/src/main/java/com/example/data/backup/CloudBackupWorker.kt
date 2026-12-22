package com.example.data.backup

import android.content.Context
import android.util.Log
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.BuildConfig
import com.example.data.firestore.FirestoreInstanceProvider
import com.example.data.firestore.MediaRepository
import com.example.data.preferences.UserPreferencesRepository
import com.example.model.SyncedPreferences
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

class CloudBackupWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val prefsRepo = UserPreferencesRepository(applicationContext)
        val user = Firebase.auth.currentUser ?: return Result.success()

        val autoEnabled = prefsRepo.autoCloudBackupEnabled.first()
        val connected = prefsRepo.driveBackupConnected.first()
        if (!autoEnabled || !connected) return Result.success()

        val defaultEncrypt = prefsRepo.defaultEncryptBackups.first()
        val allowUnencryptedAuto = prefsRepo.allowUnencryptedAutoBackup.first()
        if (!BackupService.canRunUnattendedAutoBackup(autoEnabled, defaultEncrypt, allowUnencryptedAuto)) {
            prefsRepo.setLastAutoBackupStatus(STATUS_PAUSED_ENCRYPTION)
            return Result.success()
        }

        val authOutcome = DriveAuthManager.requestDriveAuthorization(applicationContext).getOrElse { err ->
            if (err is CancellationException) throw err
            prefsRepo.setLastAutoBackupStatus("Daily backup deferred: ${err.localizedMessage ?: "auth unavailable"}")
            return Result.success()
        }

        val accessToken = when (authOutcome) {
            is DriveAuthOutcome.Authorized -> authOutcome.accessToken
            is DriveAuthOutcome.NeedsConsent -> {
                prefsRepo.setLastAutoBackupStatus(STATUS_RECONNECT_REQUIRED)
                return Result.success()
            }
        }

        val db = FirestoreInstanceProvider.get(applicationContext)
        val mediaRepo = MediaRepository(db)
        val items = mediaRepo.fetchMediaItemsOnce(user.uid).getOrElse { err ->
            if (BuildConfig.DEBUG) Log.w(TAG, "Failed fetching items for auto backup", err)
            return Result.retry()
        }
        val syncedPrefs = mediaRepo.fetchSyncedPreferencesOnce(user.uid)

        val bundle = WatchVaultBackupBundle(
            items = items,
            sourceTags = syncedPrefs.sourceTags.ifEmpty { SyncedPreferences.DEFAULT_TAGS },
            customPlaylists = syncedPrefs.customPlaylists,
            exportedAtMillis = System.currentTimeMillis()
        )
        val artifact = BackupService.serializeSecureBundle(bundle = bundle, passphrase = null)
        val driveService = DriveBackupService()

        val uploadResult = driveService.uploadSnapshot(accessToken, artifact)
        uploadResult.onFailure { err ->
            if (err is DriveUnauthorizedException) {
                DriveAuthManager.clearCachedToken(applicationContext, accessToken)
                prefsRepo.setLastAutoBackupStatus(STATUS_RECONNECT_REQUIRED)
                return Result.success()
            }
            if (BuildConfig.DEBUG) Log.w(TAG, "Auto backup upload failed", err)
            prefsRepo.setLastAutoBackupStatus("Last daily backup failed — will retry on Wi-Fi")
            return Result.retry()
        }

        val uploaded = uploadResult.getOrThrow()
        val now = System.currentTimeMillis()
        prefsRepo.setLastCloudBackupMillis(now)

        // Apply retention policy after successful auto-upload
        val retentionLimit = prefsRepo.backupRetentionLimit.first()
        var prunedCount = 0
        if (retentionLimit > 0) {
            driveService.listSnapshots(accessToken).onSuccess { snapshots ->
                val combined = (listOf(uploaded) + snapshots).distinctBy { it.fileId }
                val toDelete = BackupService.selectSnapshotsToPrune(combined, retentionLimit)
                for (old in toDelete) {
                    if (driveService.deleteSnapshot(accessToken, old.fileId).isSuccess) {
                        prunedCount++
                    }
                }
            }
        }

        val timeStamp = SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(Date(now))
        val pruneNote = if (prunedCount > 0) " • pruned $prunedCount old" else ""
        prefsRepo.setLastAutoBackupStatus("Auto-backed up ${artifact.itemCount} titles on $timeStamp$pruneNote")
        return Result.success()
    }

    companion object {
        private const val TAG = "CloudBackupWorker"
        private const val UNIQUE_WORK_NAME = "watchvault_daily_cloud_backup"

        const val STATUS_PAUSED_ENCRYPTION =
            "Paused: default encryption is on. Run a manual encrypted backup or allow unencrypted auto-backups."
        const val STATUS_RECONNECT_REQUIRED =
            "Reconnect Google Drive to resume daily Wi-Fi backups."

        fun scheduleDailyWifi(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.UNMETERED)
                .setRequiresBatteryNotLow(true)
                .build()

            val request = PeriodicWorkRequestBuilder<CloudBackupWorker>(
                24, TimeUnit.HOURS
            )
                .setConstraints(constraints)
                .build()

            WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }

        fun cancel(context: Context) {
            WorkManager.getInstance(context.applicationContext).cancelUniqueWork(UNIQUE_WORK_NAME)
        }
    }
}
