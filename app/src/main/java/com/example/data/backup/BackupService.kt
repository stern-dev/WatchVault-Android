package com.example.data.backup

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.model.MediaBucket
import com.example.model.MediaCategory
import com.example.model.MediaItem
import com.example.model.SeasonInfo
import com.example.model.SeasonNote
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class WatchVaultBackupBundle(
    val items: List<MediaItem>,
    val sourceTags: List<String> = emptyList(),
    val customPlaylists: List<String> = emptyList(),
    val exportedAtMillis: Long = System.currentTimeMillis()
)

data class EncryptedEnvelopeMeta(
    val exportedAtMillis: Long,
    val itemCountHint: Int?,
    val playlistCountHint: Int?,
    val checksumShort: String,
    val passphraseHint: String? = null
)

sealed interface BackupParseOutcome {
    data class RequiresPassphrase(val meta: EncryptedEnvelopeMeta) : BackupParseOutcome
    data class Ready(
        val bundle: WatchVaultBackupBundle,
        val checksumVerified: Boolean,
        val isEncrypted: Boolean,
        val isLegacyFormat: Boolean,
        val checksumShort: String
    ) : BackupParseOutcome
}

data class BackupRestoreDiff(
    val bundle: WatchVaultBackupBundle,
    val toAdd: List<MediaItem>,
    val overlapping: List<MediaItem>,
    val onlyInCurrentVault: List<MediaItem>,
    val newSourceTags: List<String>,
    val newPlaylists: List<String>,
    val checksumVerified: Boolean,
    val isEncrypted: Boolean,
    val isLegacyFormat: Boolean,
    val checksumShort: String
)

data class BackupExportArtifact(
    val jsonText: String,
    val itemCount: Int,
    val playlistCount: Int,
    val sourceTagCount: Int,
    val encrypted: Boolean,
    val checksumShort: String
)

object BackupService {

    private const val ENVELOPE_FORMAT = "watchvault.backup"
    private const val CURRENT_SCHEMA_VERSION = 4

    fun serializeToJson(items: List<MediaItem>): String {
        val bundle = WatchVaultBackupBundle(items = items)
        return serializeSecureBundle(bundle = bundle, passphrase = null).jsonText
    }

    fun serializeSecureBundle(
        bundle: WatchVaultBackupBundle,
        passphrase: String?,
        passphraseHint: String? = null
    ): BackupExportArtifact {
        val cleanPassphrase = passphrase?.takeIf { it.isNotEmpty() }
        val cleanHint = passphraseHint?.trim()?.take(120)?.takeIf { it.isNotEmpty() }
        val innerObject = buildPayloadObject(bundle)
        // Compute deterministic canonical JSON string for SHA-256 verification
        val canonicalPayloadText = innerObject.toString()
        val sha256 = BackupCrypto.sha256Hex(canonicalPayloadText)
        val checksumShort = sha256.take(12)

        val root = JSONObject().apply {
            put("app", "WatchVault")
            put("format", ENVELOPE_FORMAT)
            put("version", CURRENT_SCHEMA_VERSION)
            put("exportedAtMillis", bundle.exportedAtMillis)
            put("sha256", sha256)
        }

        if (cleanPassphrase != null) {
            val encrypted = BackupCrypto.encrypt(canonicalPayloadText, cleanPassphrase)
            root.put("encrypted", true)
            root.put("cipher", "AES-256-GCM")
            root.put("kdf", "PBKDF2WithHmacSHA256")
            root.put("iterations", encrypted.iterations)
            root.put("salt", encrypted.saltBase64)
            root.put("iv", encrypted.ivBase64)
            root.put("ciphertext", encrypted.ciphertextBase64)
            if (cleanHint != null) {
                root.put("passphraseHint", cleanHint)
            }
            root.put(
                "summary",
                JSONObject().apply {
                    put("itemCount", bundle.items.size)
                    put("playlistCount", bundle.customPlaylists.size)
                    put("sourceTagCount", bundle.sourceTags.size)
                }
            )
        } else {
            root.put("encrypted", false)
            root.put("payload", innerObject)
            // Keep top-level media_items mirror? No—keep v4 clean and structured under payload.
        }

        return BackupExportArtifact(
            jsonText = root.toString(2),
            itemCount = bundle.items.size,
            playlistCount = bundle.customPlaylists.size,
            sourceTagCount = bundle.sourceTags.size,
            encrypted = cleanPassphrase != null,
            checksumShort = checksumShort
        )
    }

    fun parseBackup(
        jsonText: String,
        passphrase: String? = null
    ): BackupParseOutcome {
        val trimmed = jsonText.trim()
        if (trimmed.isEmpty()) {
            throw IllegalArgumentException("Backup file is empty.")
        }

        if (trimmed.startsWith("[")) {
            val legacyItems = parseItemsArray(JSONArray(trimmed))
            val bundle = WatchVaultBackupBundle(items = legacyItems)
            val shortHash = BackupCrypto.sha256Hex(buildPayloadObject(bundle).toString()).take(12)
            return BackupParseOutcome.Ready(
                bundle = bundle,
                checksumVerified = false,
                isEncrypted = false,
                isLegacyFormat = true,
                checksumShort = shortHash
            )
        }

        val root = JSONObject(trimmed)
        val isV4Envelope = root.optString("format") == ENVELOPE_FORMAT || root.optInt("version", 0) >= CURRENT_SCHEMA_VERSION

        if (!isV4Envelope) {
            val legacyItems = parseItemsArray(root.optJSONArray("media_items") ?: JSONArray())
            val bundle = WatchVaultBackupBundle(
                items = legacyItems,
                exportedAtMillis = root.optLong("exportedAtMillis", System.currentTimeMillis())
            )
            val shortHash = BackupCrypto.sha256Hex(buildPayloadObject(bundle).toString()).take(12)
            return BackupParseOutcome.Ready(
                bundle = bundle,
                checksumVerified = false,
                isEncrypted = false,
                isLegacyFormat = true,
                checksumShort = shortHash
            )
        }

        val expectedSha256 = root.optString("sha256", "").trim().lowercase()
        val exportedAt = root.optLong("exportedAtMillis", System.currentTimeMillis())
        val isEncrypted = root.optBoolean("encrypted", false)

        if (isEncrypted) {
            if (passphrase.isNullOrEmpty()) {
                val summaryObj = root.optJSONObject("summary")
                val hint = root.optString("passphraseHint", "").trim().take(120).takeIf { it.isNotEmpty() }
                val meta = EncryptedEnvelopeMeta(
                    exportedAtMillis = exportedAt,
                    itemCountHint = summaryObj?.takeIf { it.has("itemCount") }?.optInt("itemCount"),
                    playlistCountHint = summaryObj?.takeIf { it.has("playlistCount") }?.optInt("playlistCount"),
                    checksumShort = expectedSha256.take(12),
                    passphraseHint = hint
                )
                return BackupParseOutcome.RequiresPassphrase(meta)
            }

            val payload = EncryptedPayload(
                saltBase64 = root.optString("salt", ""),
                ivBase64 = root.optString("iv", ""),
                ciphertextBase64 = root.optString("ciphertext", ""),
                iterations = root.optInt("iterations", BackupCrypto.DEFAULT_PBKDF2_ITERATIONS)
            )
            val decryptedText = BackupCrypto.decrypt(payload, passphrase)
            val actualSha256 = BackupCrypto.sha256Hex(decryptedText)
            if (expectedSha256.isNotEmpty() && actualSha256 != expectedSha256) {
                throw BackupIntegrityException()
            }
            val innerObj = JSONObject(decryptedText)
            val bundle = parsePayloadObject(innerObj, exportedAt)
            return BackupParseOutcome.Ready(
                bundle = bundle,
                checksumVerified = expectedSha256.isNotEmpty(),
                isEncrypted = true,
                isLegacyFormat = false,
                checksumShort = actualSha256.take(12)
            )
        }

        val payloadObj = root.optJSONObject("payload")
            ?: throw BackupIntegrityException("Missing payload section inside v4 backup.")
        val bundle = parsePayloadObject(payloadObj, exportedAt)
        val canonicalActual = BackupCrypto.sha256Hex(buildPayloadObject(bundle).toString())
        val rawPayloadHash = BackupCrypto.sha256Hex(payloadObj.toString())
        val verified = expectedSha256.isNotEmpty() &&
            (expectedSha256 == canonicalActual || expectedSha256 == rawPayloadHash)
        if (expectedSha256.isNotEmpty() && !verified) {
            throw BackupIntegrityException()
        }
        return BackupParseOutcome.Ready(
            bundle = bundle,
            checksumVerified = verified,
            isEncrypted = false,
            isLegacyFormat = false,
            checksumShort = (if (expectedSha256.isNotEmpty()) expectedSha256 else canonicalActual).take(12)
        )
    }

    fun deserializeFromJson(jsonText: String): List<MediaItem> {
        return when (val parsed = parseBackup(jsonText, passphrase = null)) {
            is BackupParseOutcome.Ready -> parsed.bundle.items
            is BackupParseOutcome.RequiresPassphrase -> throw InvalidPassphraseException(
                "Backup is encrypted. Provide a passphrase to decrypt."
            )
        }
    }

    fun computeDiff(
        ready: BackupParseOutcome.Ready,
        currentItems: List<MediaItem>,
        currentSourceTags: List<String>,
        currentPlaylists: List<String>
    ): BackupRestoreDiff {
        val currentKeys = currentItems.map { itemKey(it) }.toSet()
        val incomingKeys = ready.bundle.items.map { itemKey(it) }.toSet()

        val toAdd = ready.bundle.items.filterNot { currentKeys.contains(itemKey(it)) }
        val overlapping = ready.bundle.items.filter { currentKeys.contains(itemKey(it)) }
        val onlyInCurrent = currentItems.filterNot { incomingKeys.contains(itemKey(it)) }

        val currentTagsLower = currentSourceTags.map { it.lowercase() }.toSet()
        val currentPlaylistsLower = currentPlaylists.map { it.lowercase() }.toSet()

        val newTags = ready.bundle.sourceTags.filterNot { currentTagsLower.contains(it.lowercase()) }
        val newPlaylists = ready.bundle.customPlaylists.filterNot { currentPlaylistsLower.contains(it.lowercase()) }

        return BackupRestoreDiff(
            bundle = ready.bundle,
            toAdd = toAdd,
            overlapping = overlapping,
            onlyInCurrentVault = onlyInCurrent,
            newSourceTags = newTags,
            newPlaylists = newPlaylists,
            checksumVerified = ready.checksumVerified,
            isEncrypted = ready.isEncrypted,
            isLegacyFormat = ready.isLegacyFormat,
            checksumShort = ready.checksumShort
        )
    }

    private fun itemKey(item: MediaItem): String = "${item.mediaType}_${item.tmdbId}"

    /**
     * Given a list of Drive snapshots ordered newest-first (matching Drive API orderBy=modifiedTime desc),
     * returns the older snapshots that exceed [retentionLimit]. A limit of <= 0 means Unlimited.
     */
    fun selectSnapshotsToPrune(
        snapshots: List<DriveSnapshotSummary>,
        retentionLimit: Int
    ): List<DriveSnapshotSummary> {
        if (retentionLimit <= 0 || snapshots.size <= retentionLimit) return emptyList()
        val sortedNewestFirst = snapshots.sortedByDescending { it.modifiedTimeIso }
        return sortedNewestFirst.drop(retentionLimit)
    }

    /**
     * Pure helper evaluating whether an unattended daily cloud backup is allowed to upload
     * without storing a raw passphrase on disk.
     */
    fun canRunUnattendedAutoBackup(
        autoSyncEnabled: Boolean,
        defaultEncryptEnabled: Boolean,
        allowUnencryptedAuto: Boolean
    ): Boolean {
        if (!autoSyncEnabled) return false
        return !defaultEncryptEnabled || allowUnencryptedAuto
    }

    private fun buildPayloadObject(bundle: WatchVaultBackupBundle): JSONObject {
        val tagsArray = JSONArray()
        bundle.sourceTags
            .map { it.trim().take(60) }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(50)
            .forEach { tagsArray.put(it) }

        val playlistsArray = JSONArray()
        bundle.customPlaylists
            .map { it.trim().take(50) }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(30)
            .forEach { playlistsArray.put(it) }

        val itemsArray = JSONArray()
        for (item in bundle.items) {
            itemsArray.put(serializeMediaItem(item))
        }

        return JSONObject().apply {
            put("source_tags", tagsArray)
            put("custom_playlists", playlistsArray)
            put("media_items", itemsArray)
        }
    }

    private fun parsePayloadObject(
        obj: JSONObject,
        exportedAtMillis: Long
    ): WatchVaultBackupBundle {
        val tagsArr = obj.optJSONArray("source_tags")
        val sourceTags = mutableListOf<String>()
        if (tagsArr != null) {
            for (i in 0 until tagsArr.length()) {
                val tag = tagsArr.optString(i, "").trim().take(60)
                if (tag.isNotEmpty() && sourceTags.none { it.equals(tag, ignoreCase = true) } && sourceTags.size < 50) {
                    sourceTags.add(tag)
                }
            }
        }

        val playlistsArr = obj.optJSONArray("custom_playlists")
        val playlists = mutableListOf<String>()
        if (playlistsArr != null) {
            for (i in 0 until playlistsArr.length()) {
                val name = playlistsArr.optString(i, "").trim().take(50)
                if (name.isNotEmpty() && playlists.none { it.equals(name, ignoreCase = true) } && playlists.size < 30) {
                    playlists.add(name)
                }
            }
        }

        val items = parseItemsArray(obj.optJSONArray("media_items") ?: JSONArray())
        return WatchVaultBackupBundle(
            items = items,
            sourceTags = sourceTags,
            customPlaylists = playlists,
            exportedAtMillis = exportedAtMillis
        )
    }

    private fun serializeMediaItem(item: MediaItem): JSONObject = JSONObject().apply {
        put("tmdbId", item.tmdbId)
        put("mediaType", item.mediaType)
        put("category", item.category)
        put("title", item.title)
        put("posterPath", item.posterPath ?: JSONObject.NULL)
        put("releaseYear", item.releaseYear)
        put("bucket", item.bucket)
        put("currentSeason", item.currentSeason)
        put("currentEpisode", item.currentEpisode)
        put("totalSeasons", item.totalSeasons)
        put("seriesStatus", item.seriesStatus)
        put("collectionId", item.collectionId ?: JSONObject.NULL)
        put("collectionName", item.collectionName ?: JSONObject.NULL)
        put("sequelInfo", item.sequelInfo ?: JSONObject.NULL)
        put("nextReleaseDate", item.nextReleaseDate ?: JSONObject.NULL)
        put("hasNewUpdate", item.hasNewUpdate)
        put("airDateReminderEnabled", item.airDateReminderEnabled)
        put("pinned", item.pinned)
        put("rewatchCount", item.rewatchCount)
        put("memoryNote", item.memoryNote)
        put("sourceTag", item.sourceTag)
        val genresArr = JSONArray()
        for (g in item.genres) {
            if (g.isNotBlank()) genresArr.put(g.trim().take(40))
        }
        put("genres", genresArr)
        val playlistsArr = JSONArray()
        for (p in item.playlists) {
            if (p.isNotBlank()) playlistsArr.put(p.trim().take(50))
        }
        put("playlists", playlistsArr)
        put("runtimeMinutes", item.runtimeMinutes)
        val watchedEpsArr = JSONArray()
        for (epKey in item.watchedEpisodes) {
            if (epKey.isNotBlank()) watchedEpsArr.put(epKey.trim().take(16))
        }
        put("watchedEpisodes", watchedEpsArr)
        put("personalRating", item.personalRating)
        put("personalReview", item.personalReview)
        val seasonNotesArr = JSONArray()
        for (sn in item.seasonNotes) {
            seasonNotesArr.put(
                JSONObject().apply {
                    put("seasonNumber", sn.seasonNumber)
                    put("note", sn.note)
                }
            )
        }
        put("seasonNotes", seasonNotesArr)
        put("watchedOrder", item.watchedOrder ?: JSONObject.NULL)
        val seasonsArr = JSONArray()
        for (s in item.seasonsMap) {
            seasonsArr.put(
                JSONObject().apply {
                    put("seasonNumber", s.seasonNumber)
                    put("episodeCount", s.episodeCount)
                }
            )
        }
        put("seasonsMap", seasonsArr)
    }

    private fun parseItemsArray(array: JSONArray): List<MediaItem> {
        val items = mutableListOf<MediaItem>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val tmdbId = obj.optLong("tmdbId", 0L)
            val title = obj.optString("title", "").trim()
            if (tmdbId <= 0L || title.isEmpty()) continue

            val mediaType = obj.optString("mediaType", "movie").let {
                if (it == "tv") "tv" else "movie"
            }
            val category = MediaCategory.fromValue(obj.optString("category", "Movie")).value
            val bucket = MediaBucket.fromValue(obj.optString("bucket", "up_next")).value

            val seasonsArr = obj.optJSONArray("seasonsMap")
            val seasons = mutableListOf<SeasonInfo>()
            if (seasonsArr != null) {
                for (j in 0 until seasonsArr.length()) {
                    val sObj = seasonsArr.optJSONObject(j) ?: continue
                    seasons.add(
                        SeasonInfo(
                            seasonNumber = sObj.optInt("seasonNumber", 1),
                            episodeCount = sObj.optInt("episodeCount", 0)
                        )
                    )
                }
            }

            val posterPath = if (obj.isNull("posterPath")) null else obj.optString("posterPath").takeIf { it.isNotBlank() }
            val collectionId = if (obj.isNull("collectionId")) null else obj.optLong("collectionId").takeIf { it > 0 }
            val collectionName = if (obj.isNull("collectionName")) null else obj.optString("collectionName").takeIf { it.isNotBlank() }
            val sequelInfo = if (obj.isNull("sequelInfo")) null else obj.optString("sequelInfo").takeIf { it.isNotBlank() }
            val nextReleaseDate = if (obj.isNull("nextReleaseDate")) null else obj.optString("nextReleaseDate").takeIf { it.isNotBlank() }
            val watchedOrder = if (obj.isNull("watchedOrder")) null else obj.optInt("watchedOrder").takeIf { it >= 1 }

            val seasonNotesArr = obj.optJSONArray("seasonNotes")
            val seasonNotes = mutableListOf<SeasonNote>()
            if (seasonNotesArr != null) {
                for (k in 0 until seasonNotesArr.length()) {
                    val snObj = seasonNotesArr.optJSONObject(k) ?: continue
                    val noteText = snObj.optString("note", "").trim()
                    if (noteText.isNotEmpty()) {
                        seasonNotes.add(
                            SeasonNote(
                                seasonNumber = snObj.optInt("seasonNumber", 1).coerceIn(0, 1000),
                                note = noteText.take(1000)
                            )
                        )
                    }
                }
            }

            val genresArr = obj.optJSONArray("genres")
            val genres = mutableListOf<String>()
            if (genresArr != null) {
                for (gIdx in 0 until genresArr.length()) {
                    val gName = genresArr.optString(gIdx, "").trim().take(40)
                    if (gName.isNotEmpty() && !genres.contains(gName) && genres.size < 20) {
                        genres.add(gName)
                    }
                }
            }

            val playlistsArr = obj.optJSONArray("playlists")
            val playlists = mutableListOf<String>()
            if (playlistsArr != null) {
                for (pIdx in 0 until playlistsArr.length()) {
                    val pName = playlistsArr.optString(pIdx, "").trim().take(50)
                    if (pName.isNotEmpty() && !playlists.contains(pName) && playlists.size < 20) {
                        playlists.add(pName)
                    }
                }
            }

            val watchedEpsArr = obj.optJSONArray("watchedEpisodes")
            val watchedEpisodes = mutableListOf<String>()
            if (watchedEpsArr != null) {
                for (eIdx in 0 until watchedEpsArr.length()) {
                    val key = watchedEpsArr.optString(eIdx, "").trim().take(16)
                    if (key.isNotEmpty() && !watchedEpisodes.contains(key) && watchedEpisodes.size < 3000) {
                        watchedEpisodes.add(key)
                    }
                }
            }

            items.add(
                MediaItem(
                    tmdbId = tmdbId,
                    mediaType = mediaType,
                    category = category,
                    title = title,
                    posterPath = posterPath,
                    releaseYear = obj.optString("releaseYear", ""),
                    bucket = bucket,
                    currentSeason = obj.optInt("currentSeason", 1),
                    currentEpisode = obj.optInt("currentEpisode", 0),
                    seasonsMap = seasons,
                    totalSeasons = obj.optInt("totalSeasons", 1),
                    seriesStatus = obj.optString("seriesStatus", ""),
                    collectionId = collectionId,
                    collectionName = collectionName,
                    sequelInfo = sequelInfo,
                    nextReleaseDate = nextReleaseDate,
                    hasNewUpdate = obj.optBoolean("hasNewUpdate", false),
                    airDateReminderEnabled = obj.optBoolean("airDateReminderEnabled", false),
                    pinned = obj.optBoolean("pinned", false),
                    rewatchCount = obj.optInt("rewatchCount", 0).coerceAtLeast(0),
                    memoryNote = obj.optString("memoryNote", ""),
                    sourceTag = obj.optString("sourceTag", ""),
                    genres = genres,
                    playlists = playlists,
                    runtimeMinutes = obj.optInt("runtimeMinutes", 0).coerceIn(0, 1000),
                    watchedEpisodes = watchedEpisodes,
                    personalRating = obj.optInt("personalRating", 0).coerceIn(0, 5),
                    personalReview = obj.optString("personalReview", "").take(2000),
                    seasonNotes = seasonNotes,
                    watchedOrder = watchedOrder
                )
            )
        }
        return items
    }

    fun writeTempBackupAndShareIntent(
        context: Context,
        jsonContent: String,
        encrypted: Boolean = false
    ): Intent {
        val dir = File(context.cacheDir, "backups").apply { mkdirs() }
        val fileName = if (encrypted) "watchvault_encrypted_backup.json" else "watchvault_backup.json"
        val file = File(dir, fileName)
        file.writeText(jsonContent)
        val uri: Uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(
                Intent.EXTRA_SUBJECT,
                if (encrypted) "WatchVault Encrypted Backup" else "WatchVault Backup"
            )
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(shareIntent, "Export WatchVault Backup")
    }
}
