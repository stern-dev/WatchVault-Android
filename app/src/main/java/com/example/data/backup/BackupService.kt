package com.example.data.backup

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.model.MediaBucket
import com.example.model.MediaCategory
import com.example.model.MediaItem
import com.example.model.SeasonInfo
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

object BackupService {

    fun serializeToJson(items: List<MediaItem>): String {
        val root = JSONObject()
        root.put("app", "WatchVault")
        root.put("version", 3)
        root.put("exportedAtMillis", System.currentTimeMillis())

        val array = JSONArray()
        for (item in items) {
            val obj = JSONObject().apply {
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
            array.put(obj)
        }
        root.put("media_items", array)
        return root.toString(2)
    }

    fun deserializeFromJson(jsonText: String): List<MediaItem> {
        val trimmed = jsonText.trim()
        val array = if (trimmed.startsWith("[")) {
            JSONArray(trimmed)
        } else {
            val root = JSONObject(trimmed)
            root.optJSONArray("media_items") ?: JSONArray()
        }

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
            val seasonNotes = mutableListOf<com.example.model.SeasonNote>()
            if (seasonNotesArr != null) {
                for (k in 0 until seasonNotesArr.length()) {
                    val snObj = seasonNotesArr.optJSONObject(k) ?: continue
                    val noteText = snObj.optString("note", "").trim()
                    if (noteText.isNotEmpty()) {
                        seasonNotes.add(
                            com.example.model.SeasonNote(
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

    fun writeTempBackupAndShareIntent(context: Context, jsonContent: String): Intent {
        val dir = File(context.cacheDir, "backups").apply { mkdirs() }
        val file = File(dir, "watchvault_backup.json")
        file.writeText(jsonContent)
        val uri: Uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "WatchVault Backup")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(shareIntent, "Export WatchVault Backup")
    }
}
