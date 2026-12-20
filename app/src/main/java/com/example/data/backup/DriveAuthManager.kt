package com.example.data.backup

import android.content.Context
import android.content.Intent
import android.content.IntentSender
import com.google.android.gms.auth.GoogleAuthUtil
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

sealed interface DriveAuthOutcome {
    data class Authorized(val accessToken: String) : DriveAuthOutcome
    data class NeedsConsent(val intentSender: IntentSender) : DriveAuthOutcome
}

object DriveAuthManager {
    const val DRIVE_APPDATA_SCOPE = "https://www.googleapis.com/auth/drive.appdata"

    suspend fun requestDriveAuthorization(context: Context): Result<DriveAuthOutcome> {
        return try {
            val request = AuthorizationRequest.builder()
                .setRequestedScopes(listOf(Scope(DRIVE_APPDATA_SCOPE)))
                .build()
            val result = Identity.getAuthorizationClient(context.applicationContext)
                .authorize(request)
                .await()

            val pending = result.pendingIntent
            if (result.hasResolution() && pending != null) {
                Result.success(DriveAuthOutcome.NeedsConsent(pending.intentSender))
            } else {
                val token = result.accessToken
                if (token.isNullOrBlank()) {
                    Result.failure(IllegalStateException("Google Drive authorization returned an empty access token."))
                } else {
                    Result.success(DriveAuthOutcome.Authorized(token))
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun extractTokenFromIntent(context: Context, intent: Intent?): Result<String> {
        return try {
            val result = Identity.getAuthorizationClient(context.applicationContext)
                .getAuthorizationResultFromIntent(intent)
            val token = result.accessToken
            if (token.isNullOrBlank()) {
                Result.failure(IllegalStateException("Google Drive authorization was not granted."))
            } else {
                Result.success(token)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun clearCachedToken(context: Context, token: String?) {
        if (token.isNullOrBlank()) return
        try {
            withContext(Dispatchers.IO) {
                GoogleAuthUtil.clearToken(context.applicationContext, token)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Best-effort token cache clear
        }
    }
}
