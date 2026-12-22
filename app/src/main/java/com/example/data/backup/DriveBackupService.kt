package com.example.data.backup

import com.squareup.moshi.JsonClass
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.ResponseBody
import org.json.JSONArray
import org.json.JSONObject
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class DriveFileListResponse(
    val files: List<DriveFileMetadataDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class DriveFileMetadataDto(
    val id: String = "",
    val name: String = "",
    val modifiedTime: String? = null,
    val size: String? = null,
    val appProperties: Map<String, String>? = null
)

data class DriveSnapshotSummary(
    val fileId: String,
    val fileName: String,
    val modifiedTimeIso: String,
    val sizeBytes: Long,
    val itemCount: Int?,
    val playlistCount: Int?,
    val encrypted: Boolean,
    val checksumShort: String
)

class DriveUnauthorizedException(
    message: String = "Google Drive session expired. Please authorize Drive backup again."
) : Exception(message)

interface DriveApi {
    @GET("drive/v3/files")
    suspend fun listAppDataFiles(
        @Header("Authorization") authHeader: String,
        @Query("spaces") spaces: String = "appDataFolder",
        @Query("q") query: String = "trashed = false",
        @Query("orderBy") orderBy: String = "modifiedTime desc",
        @Query("pageSize") pageSize: Int = 100,
        @Query("fields") fields: String = "files(id,name,modifiedTime,size,appProperties)"
    ): Response<DriveFileListResponse>

    @POST("upload/drive/v3/files")
    suspend fun uploadMultipartFile(
        @Header("Authorization") authHeader: String,
        @Query("uploadType") uploadType: String = "multipart",
        @Query("fields") fields: String = "id,name,modifiedTime,size,appProperties",
        @Body body: RequestBody
    ): Response<DriveFileMetadataDto>

    @GET("drive/v3/files/{fileId}")
    suspend fun downloadFileContent(
        @Header("Authorization") authHeader: String,
        @Path("fileId") fileId: String,
        @Query("alt") alt: String = "media"
    ): Response<ResponseBody>

    @DELETE("drive/v3/files/{fileId}")
    suspend fun deleteFile(
        @Header("Authorization") authHeader: String,
        @Path("fileId") fileId: String
    ): Response<Unit>
}

class DriveBackupService {

    private val api: DriveApi by lazy {
        // Deliberately omit HTTP header/body logging so Bearer OAuth tokens never appear in Logcat.
        val client = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()

        Retrofit.Builder()
            .baseUrl("https://www.googleapis.com/")
            .client(client)
            .addConverterFactory(MoshiConverterFactory.create())
            .build()
            .create(DriveApi::class.java)
    }

    suspend fun listSnapshots(accessToken: String): Result<List<DriveSnapshotSummary>> =
        withContext(Dispatchers.IO) {
            try {
                val response = api.listAppDataFiles(authHeader = "Bearer $accessToken")
                checkAuthOrThrow(response.code(), response.message())
                val body = response.body() ?: DriveFileListResponse()
                val snapshots = body.files
                    .filter { it.id.isNotBlank() && it.name.endsWith(".json", ignoreCase = true) }
                    .map { it.toSummary() }
                Result.success(snapshots)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun uploadSnapshot(
        accessToken: String,
        artifact: BackupExportArtifact
    ): Result<DriveSnapshotSummary> = withContext(Dispatchers.IO) {
        try {
            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }.format(Date())
            val suffix = if (artifact.encrypted) "_enc" else ""
            val fileName = "watchvault_backup_${stamp}${suffix}.json"

            val metadataJson = JSONObject().apply {
                put("name", fileName)
                put("parents", JSONArray().put("appDataFolder"))
                put("mimeType", "application/json")
                put(
                    "appProperties",
                    JSONObject().apply {
                        put("itemCount", artifact.itemCount.toString())
                        put("playlistCount", artifact.playlistCount.toString())
                        put("encrypted", artifact.encrypted.toString())
                        put("checksum", artifact.checksumShort)
                        put("schemaVersion", "4")
                    }
                )
            }.toString()

            val jsonMediaType = "application/json; charset=UTF-8".toMediaType()
            val multipartBody = MultipartBody.Builder()
                .setType("multipart/related".toMediaType())
                .addPart(metadataJson.toRequestBody(jsonMediaType))
                .addPart(artifact.jsonText.toRequestBody(jsonMediaType))
                .build()

            val response = api.uploadMultipartFile(
                authHeader = "Bearer $accessToken",
                body = multipartBody
            )
            checkAuthOrThrow(response.code(), response.message())
            val dto = response.body()
                ?: throw IllegalStateException("Google Drive did not return file metadata after upload.")
            Result.success(dto.toSummary())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun downloadSnapshotJson(
        accessToken: String,
        fileId: String
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val response = api.downloadFileContent(
                authHeader = "Bearer $accessToken",
                fileId = fileId
            )
            checkAuthOrThrow(response.code(), response.message())
            val raw = response.body()?.string()
                ?: throw IllegalStateException("Google Drive backup file is empty.")
            Result.success(raw)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteSnapshot(
        accessToken: String,
        fileId: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val response = api.deleteFile(
                authHeader = "Bearer $accessToken",
                fileId = fileId
            )
            checkAuthOrThrow(response.code(), response.message())
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun checkAuthOrThrow(code: Int, message: String) {
        if (code == 401 || code == 403) {
            throw DriveUnauthorizedException("Google Drive access expired or denied (HTTP $code).")
        }
        if (code !in 200..299) {
            throw IllegalStateException("Google Drive request failed (HTTP $code: $message)")
        }
    }

    private fun DriveFileMetadataDto.toSummary(): DriveSnapshotSummary {
        val props = appProperties.orEmpty()
        return DriveSnapshotSummary(
            fileId = id,
            fileName = name.ifBlank { "watchvault_backup.json" },
            modifiedTimeIso = modifiedTime.orEmpty(),
            sizeBytes = size?.toLongOrNull() ?: 0L,
            itemCount = props["itemCount"]?.toIntOrNull(),
            playlistCount = props["playlistCount"]?.toIntOrNull(),
            encrypted = props["encrypted"]?.equals("true", ignoreCase = true)
                ?: name.contains("_enc", ignoreCase = true),
            checksumShort = props["checksum"].orEmpty()
        )
    }
}
