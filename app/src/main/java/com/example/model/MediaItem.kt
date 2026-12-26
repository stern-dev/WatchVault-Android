package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.TimeUnit

enum class MediaBucket(val value: String, val label: String) {
    WATCHING("watching", "Watching"),
    WAITING("waiting", "Waiting"),
    UP_NEXT("up_next", "Up Next"),
    WATCHED("watched", "Watched");

    companion object {
        fun fromValue(raw: String?): MediaBucket =
            entries.firstOrNull { it.value == raw } ?: WATCHING
    }
}

enum class MediaCategory(val value: String) {
    MOVIE("Movie"),
    TV_SHOW("TV Show"),
    ANIMATION("Animation");

    companion object {
        fun fromValue(raw: String?): MediaCategory =
            entries.firstOrNull { it.value == raw } ?: MOVIE
    }
}

@Keep
@IgnoreExtraProperties
data class SeasonInfo(
    val seasonNumber: Int = 1,
    val episodeCount: Int = 0
)

@Keep
@IgnoreExtraProperties
data class SeasonNote(
    val seasonNumber: Int = 1,
    val note: String = ""
)

@Keep
@IgnoreExtraProperties
data class SyncedPreferences(
    @DocumentId val id: String = "",
    val userId: String = "",
    val sourceTags: List<String> = DEFAULT_TAGS,
    val customPlaylists: List<String> = DEFAULT_PLAYLISTS,
    val includeSpecials: Boolean = false,
    val autoCheckReleases: Boolean = true,
    val lastReleaseCheckAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    companion object {
        val DEFAULT_TAGS = listOf("Phone", "Laptop", "Flash Drive", "Web")
        val DEFAULT_PLAYLISTS = listOf("Comfort Shows", "Weekend Picks", "Date Night")
    }
}

@Keep
@IgnoreExtraProperties
data class MediaItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val tmdbId: Long = 0L,
    val mediaType: String = "movie",
    val category: String = MediaCategory.MOVIE.value,
    val title: String = "",
    val posterPath: String? = null,
    val releaseYear: String = "",
    val bucket: String = MediaBucket.WATCHING.value,
    val currentSeason: Int = 1,
    val currentEpisode: Int = 0,
    val seasonsMap: List<SeasonInfo> = emptyList(),
    val totalSeasons: Int = 1,
    val seriesStatus: String = "",
    val collectionId: Long? = null,
    val collectionName: String? = null,
    val sequelInfo: String? = null,
    val nextReleaseDate: String? = null,
    val hasNewUpdate: Boolean = false,
    val airDateReminderEnabled: Boolean = false,
    val pinned: Boolean = false,
    val rewatchCount: Int = 0,
    val memoryNote: String = "",
    val sourceTag: String = "",
    val genres: List<String> = emptyList(),
    val playlists: List<String> = emptyList(),
    val runtimeMinutes: Int = 0,
    val watchedEpisodes: List<String> = emptyList(),
    val personalRating: Int = 0,
    val personalReview: String = "",
    val seasonNotes: List<SeasonNote> = emptyList(),
    val watchedOrder: Int? = null,
    val completedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun posterUrl(): String? =
        posterPath?.takeIf { it.isNotBlank() }?.let { "https://image.tmdb.org/t/p/w342$it" }

    fun bucketEnum(): MediaBucket = MediaBucket.fromValue(bucket)

    fun categoryEnum(): MediaCategory = MediaCategory.fromValue(category)

    fun regularSeasons(): List<SeasonInfo> =
        seasonsMap.filter { it.seasonNumber > 0 }.sortedBy { it.seasonNumber }

    fun isReturningTvSeries(): Boolean {
        if (mediaType != "tv") return false
        return seriesStatus.isBlank() ||
            seriesStatus.equals("Returning Series", ignoreCase = true) ||
            seriesStatus.equals("In Production", ignoreCase = true) ||
            seriesStatus.equals("Planned", ignoreCase = true)
    }

    fun noteForSeason(season: Int): String =
        seasonNotes.firstOrNull { it.seasonNumber == season }?.note.orEmpty()

    fun totalEpisodesCount(): Int {
        val seasons = if (regularSeasons().isNotEmpty()) regularSeasons() else seasonsMap
        return seasons.sumOf { it.episodeCount.coerceAtLeast(0) }
    }

    fun episodeKey(season: Int, episode: Int): String = "$season:$episode"

    fun materializedWatchedEpisodeKeys(): MutableSet<String> {
        if (watchedEpisodes.isNotEmpty()) {
            return watchedEpisodes.toMutableSet()
        }
        val set = mutableSetOf<String>()
        if (mediaType != "tv") return set
        val seasons = (if (regularSeasons().isNotEmpty()) regularSeasons() else seasonsMap)
            .sortedBy { it.seasonNumber }
        if (bucket == MediaBucket.WATCHED.value) {
            seasons.forEach { s ->
                for (ep in 1..s.episodeCount.coerceAtLeast(0)) {
                    set.add(episodeKey(s.seasonNumber, ep))
                }
            }
            return set
        }
        if (bucket != MediaBucket.WATCHING.value) return set
        if (seasons.isEmpty()) {
            for (ep in 1..currentEpisode.coerceAtLeast(0)) {
                set.add(episodeKey(currentSeason, ep))
            }
            return set
        }
        for (season in seasons) {
            when {
                season.seasonNumber < currentSeason -> {
                    for (ep in 1..season.episodeCount.coerceAtLeast(0)) {
                        set.add(episodeKey(season.seasonNumber, ep))
                    }
                }
                season.seasonNumber == currentSeason -> {
                    val limit = currentEpisode.coerceIn(0, season.episodeCount.coerceAtLeast(currentEpisode))
                    for (ep in 1..limit) {
                        set.add(episodeKey(season.seasonNumber, ep))
                    }
                }
            }
        }
        return set
    }

    fun isEpisodeWatched(season: Int, episode: Int): Boolean {
        if (bucket == MediaBucket.WATCHED.value) return true
        if (watchedEpisodes.isNotEmpty()) {
            return watchedEpisodes.contains(episodeKey(season, episode))
        }
        return bucket == MediaBucket.WATCHING.value &&
            (season < currentSeason || (season == currentSeason && episode <= currentEpisode))
    }

    fun watchedEpisodesCount(): Int {
        if (mediaType == "movie") return if (bucket == MediaBucket.WATCHED.value) 1 else 0
        if (bucket != MediaBucket.WATCHED.value && watchedEpisodes.isNotEmpty()) {
            return watchedEpisodes.distinct().size
        }
        val seasons = (if (regularSeasons().isNotEmpty()) regularSeasons() else seasonsMap)
            .sortedBy { it.seasonNumber }
        if (bucket == MediaBucket.WATCHED.value) {
            val total = totalEpisodesCount()
            return if (total > 0) total else currentEpisode.coerceAtLeast(watchedEpisodes.size)
        }
        if (seasons.isEmpty()) return currentEpisode.coerceAtLeast(0)
        var total = 0
        for (season in seasons) {
            when {
                season.seasonNumber < currentSeason -> total += season.episodeCount.coerceAtLeast(0)
                season.seasonNumber == currentSeason -> {
                    total += currentEpisode.coerceIn(0, season.episodeCount.coerceAtLeast(currentEpisode))
                }
            }
        }
        return total
    }

    fun estimatedWatchMinutes(includeRewatches: Boolean = true): Int {
        val rewatches = if (includeRewatches) rewatchCount.coerceAtLeast(0) else 0
        return if (mediaType == "movie") {
            val perWatch = if (runtimeMinutes > 0) runtimeMinutes else 110
            val count = (if (bucket == MediaBucket.WATCHED.value) 1 else 0) + rewatches
            count * perWatch
        } else {
            val perEp = when {
                runtimeMinutes > 0 -> runtimeMinutes
                categoryEnum() == MediaCategory.ANIMATION -> 24
                else -> 42
            }
            val baseEps = watchedEpisodesCount()
            val fullSeriesEps = totalEpisodesCount().coerceAtLeast(baseEps)
            (baseEps + (rewatches * fullSeriesEps)) * perEp
        }
    }

    fun progressFraction(): Float {
        if (mediaType == "movie") return if (bucket == MediaBucket.WATCHED.value) 1f else 0f
        val total = totalEpisodesCount()
        if (total <= 0) return 0f
        return (watchedEpisodesCount().toFloat() / total.toFloat()).coerceIn(0f, 1f)
    }

    fun progressSummary(): String {
        if (mediaType == "movie") {
            return if (bucket == MediaBucket.WATCHED.value) "Completed Movie" else "Movie • Ready to log"
        }
        val seasonStr = "S${currentSeason.toString().padStart(2, '0')}"
        val epStr = "E${currentEpisode.toString().padStart(2, '0')}"
        val totalEps = totalEpisodesCount()
        val watchedEps = watchedEpisodesCount()
        return if (totalEps > 0) {
            "$seasonStr $epStr • $watchedEps/$totalEps eps"
        } else {
            "$seasonStr $epStr"
        }
    }

    fun releaseCountdownLabel(): String? {
        val raw = nextReleaseDate?.takeIf { it.length >= 10 }?.take(10) ?: return null
        return try {
            val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
            val targetDate = fmt.parse(raw) ?: return null
            val todayCal = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val diffDays = TimeUnit.MILLISECONDS.toDays(targetDate.time - todayCal.timeInMillis)
            when {
                diffDays < 0L -> "Out now ($raw)"
                diffDays == 0L -> "Drops today!"
                diffDays == 1L -> "Tomorrow ($raw)"
                diffDays <= 60L -> "In $diffDays days ($raw)"
                else -> "Scheduled: $raw"
            }
        } catch (_: Exception) {
            null
        }
    }

    fun toCreateMap(ownerUid: String): Map<String, Any> {
        val raw = mutableMapOf<String, Any?>(
            "userId" to ownerUid,
            "tmdbId" to tmdbId,
            "mediaType" to mediaType,
            "category" to category.take(30),
            "title" to title.take(300),
            "posterPath" to posterPath?.take(500),
            "releaseYear" to releaseYear.take(20),
            "bucket" to bucket,
            "currentSeason" to currentSeason.coerceIn(0, 1000),
            "currentEpisode" to currentEpisode.coerceIn(0, 10000),
            "seasonsMap" to seasonsMap.take(200).map {
                mapOf(
                    "seasonNumber" to it.seasonNumber,
                    "episodeCount" to it.episodeCount
                )
            },
            "totalSeasons" to totalSeasons.coerceIn(0, 1000),
            "seriesStatus" to seriesStatus.take(100),
            "collectionId" to collectionId,
            "collectionName" to collectionName?.take(250),
            "sequelInfo" to sequelInfo?.take(400),
            "nextReleaseDate" to nextReleaseDate?.take(40),
            "hasNewUpdate" to hasNewUpdate,
            "airDateReminderEnabled" to airDateReminderEnabled,
            "pinned" to pinned,
            "rewatchCount" to rewatchCount.coerceIn(0, 10000),
            "memoryNote" to memoryNote.take(2000),
            "sourceTag" to sourceTag.take(60),
            "genres" to genres.map { it.trim().take(40) }.filter { it.isNotEmpty() }.distinct().take(20),
            "playlists" to playlists.map { it.trim().take(50) }.filter { it.isNotEmpty() }.distinct().take(20),
            "runtimeMinutes" to runtimeMinutes.coerceIn(0, 1000),
            "watchedEpisodes" to watchedEpisodes.map { it.trim().take(16) }.filter { it.isNotEmpty() }.distinct().take(3000),
            "personalRating" to personalRating.coerceIn(0, 5),
            "personalReview" to personalReview.take(2000),
            "seasonNotes" to seasonNotes.take(200).map {
                mapOf(
                    "seasonNumber" to it.seasonNumber.coerceIn(0, 1000),
                    "note" to it.note.take(1000)
                )
            },
            "watchedOrder" to watchedOrder,
            "completedAt" to if (bucket == MediaBucket.WATCHED.value) FieldValue.serverTimestamp() else null,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }

    /**
     * Builds a Firestore write map for Undo restoration, preserving original completion
     * and creation timestamps so watch history order and yearly recap analytics stay intact.
     */
    fun toRestoreMap(ownerUid: String): Map<String, Any> {
        val base = toCreateMap(ownerUid).toMutableMap()
        if (bucket == MediaBucket.WATCHED.value && completedAt != null) {
            base["completedAt"] = completedAt
        } else if (bucket != MediaBucket.WATCHED.value) {
            base.remove("completedAt")
            base.remove("watchedOrder")
        }
        if (createdAt != null) {
            base["createdAt"] = createdAt
        }
        return base
    }
}
