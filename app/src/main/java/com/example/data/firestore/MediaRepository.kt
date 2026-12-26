package com.example.data.firestore

import android.content.Context
import com.example.R
import com.example.data.backup.WatchVaultBackupBundle
import com.example.model.MediaBucket
import com.example.model.MediaItem
import com.example.model.SeasonInfo
import com.example.model.SeasonNote
import com.example.model.SyncedPreferences
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.firestoreSettings
import com.google.firebase.firestore.persistentCacheSettings
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

object FirestoreInstanceProvider {
    @Volatile
    private var configured = false

    fun get(context: Context): FirebaseFirestore {
        val db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
        if (!configured) {
            synchronized(this) {
                if (!configured) {
                    try {
                        db.firestoreSettings = firestoreSettings {
                            setLocalCacheSettings(persistentCacheSettings { })
                        }
                    } catch (_: IllegalStateException) {
                        // Already initialized in this process
                    }
                    configured = true
                }
            }
        }
        return db
    }
}

sealed interface EpisodeAdvanceResult {
    data class Advanced(val season: Int, val episode: Int) : EpisodeAdvanceResult
    data class SeasonFinishedPrompt(val item: MediaItem) : EpisodeAdvanceResult
}

class MediaRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing WatchVault.")
    }

    private fun itemsCollection(userId: String) =
        db.collection("users").document(userId).collection("media_items")

    private fun prefsDocument(userId: String) =
        db.collection("users").document(userId).collection("preferences").document("settings")

    fun docIdFor(mediaType: String, tmdbId: Long): String = "${mediaType}_$tmdbId"

    data class MediaItemsSnapshot(
        val items: List<MediaItem>,
        val isFromCache: Boolean,
        val hasPendingWrites: Boolean
    )

    fun observeMediaItemsWithMetadata(userId: String): Flow<MediaItemsSnapshot> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user changed; refusing cross-user query." }
        val path = "users/$uid/media_items"
        emitAll(
            itemsCollection(uid)
                .snapshots(MetadataChanges.INCLUDE)
                .map { snapshot ->
                    MediaItemsSnapshot(
                        items = snapshot.toObjects(
                            MediaItem::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ),
                        isFromCache = snapshot.metadata.isFromCache,
                        hasPendingWrites = snapshot.metadata.hasPendingWrites()
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeMediaItems(userId: String): Flow<List<MediaItem>> =
        observeMediaItemsWithMetadata(userId).map { it.items }

    fun observeSyncedPreferences(userId: String): Flow<SyncedPreferences> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user changed; refusing cross-user query." }
        val path = "users/$uid/preferences/settings"
        emitAll(
            prefsDocument(uid)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            SyncedPreferences::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ) ?: SyncedPreferences(userId = uid)
                    } else {
                        SyncedPreferences(userId = uid)
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun fetchMediaItemsOnce(userId: String): Result<List<MediaItem>> {
        val path = "users/$userId/media_items"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user query." }
            val snapshot = itemsCollection(uid).get().await()
            val list = snapshot.toObjects(
                MediaItem::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )
            Result.success(list)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun fetchSyncedPreferencesOnce(userId: String): SyncedPreferences {
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user query." }
            val snap = prefsDocument(uid).get().await()
            if (snap.exists()) {
                snap.toObject(
                    SyncedPreferences::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: SyncedPreferences(userId = uid)
            } else {
                SyncedPreferences(userId = uid)
            }
        } catch (_: Exception) {
            SyncedPreferences(userId = userId)
        }
    }

    suspend fun saveSyncedPreferences(
        userId: String,
        sourceTags: List<String>,
        customPlaylists: List<String>? = null,
        includeSpecials: Boolean,
        autoCheckReleases: Boolean,
        markReleaseCheckNow: Boolean = false
    ): Result<Unit> {
        val docPath = "users/$userId/preferences/settings"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            val cleanTags = sourceTags.map { it.trim().take(60) }.filter { it.isNotEmpty() }.distinct().take(50)
            val cleanPlaylists = customPlaylists?.map { it.trim().take(50) }?.filter { it.isNotEmpty() }?.distinct()?.take(30)
            val ref = prefsDocument(uid)
            val existing = ref.get().await()
            if (existing.exists()) {
                val updates = mutableMapOf<String, Any>(
                    "sourceTags" to cleanTags,
                    "includeSpecials" to includeSpecials,
                    "autoCheckReleases" to autoCheckReleases,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanPlaylists != null) {
                    updates["customPlaylists"] = cleanPlaylists
                }
                if (markReleaseCheckNow) {
                    updates["lastReleaseCheckAt"] = FieldValue.serverTimestamp()
                }
                ref.update(updates).await()
            } else {
                val payload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "sourceTags" to cleanTags,
                    "customPlaylists" to (cleanPlaylists ?: SyncedPreferences.DEFAULT_PLAYLISTS),
                    "includeSpecials" to includeSpecials,
                    "autoCheckReleases" to autoCheckReleases,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (markReleaseCheckNow) {
                    payload["lastReleaseCheckAt"] = FieldValue.serverTimestamp()
                }
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveNewOrUpdateExistingItem(
        userId: String,
        item: MediaItem,
        nextWatchedOrder: Int?
    ): Result<Unit> {
        val docId = item.id.ifBlank { docIdFor(item.mediaType, item.tmdbId) }
        val docPath = "users/$userId/media_items/$docId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            require(item.tmdbId > 0) { "Invalid TMDB ID" }
            require(item.title.isNotBlank()) { "Title must not be blank" }

            val docRef = itemsCollection(uid).document(docId)
            val existingSnap = docRef.get().await()

            val targetWatchedOrder = if (item.bucket == MediaBucket.WATCHED.value) {
                item.watchedOrder ?: existingSnap.getLong("watchedOrder")?.toInt() ?: nextWatchedOrder ?: 1
            } else {
                null
            }

            if (existingSnap.exists()) {
                val cleanPlaylists = item.playlists.map { it.trim().take(50) }.filter { it.isNotEmpty() }.distinct().take(20)
                val cleanWatched = item.watchedEpisodes.map { it.trim().take(16) }.filter { it.isNotEmpty() }.distinct().take(3000)
                val updates = mutableMapOf<String, Any>(
                    "bucket" to item.bucket,
                    "category" to item.category.take(30),
                    "currentSeason" to item.currentSeason.coerceIn(0, 1000),
                    "currentEpisode" to item.currentEpisode.coerceIn(0, 10000),
                    "playlists" to cleanPlaylists,
                    "watchedEpisodes" to cleanWatched,
                    "hasNewUpdate" to item.hasNewUpdate,
                    "airDateReminderEnabled" to item.airDateReminderEnabled,
                    "pinned" to item.pinned,
                    "rewatchCount" to item.rewatchCount.coerceIn(0, 10000),
                    "memoryNote" to item.memoryNote.take(2000),
                    "sourceTag" to item.sourceTag.take(60),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (item.runtimeMinutes > 0) {
                    updates["runtimeMinutes"] = item.runtimeMinutes.coerceIn(0, 1000)
                }
                val cleanGenres = item.genres.map { it.trim().take(40) }.filter { it.isNotEmpty() }.distinct().take(20)
                if (cleanGenres.isNotEmpty()) {
                    updates["genres"] = cleanGenres
                }
                if (item.bucket == MediaBucket.WATCHED.value) {
                    updates["watchedOrder"] = targetWatchedOrder ?: 1
                    updates["completedAt"] = FieldValue.serverTimestamp()
                } else {
                    updates["watchedOrder"] = FieldValue.delete()
                    updates["completedAt"] = FieldValue.delete()
                }
                docRef.update(updates).await()
            } else {
                val toCreate = item.copy(
                    userId = uid,
                    watchedOrder = targetWatchedOrder
                )
                docRef.set(toCreate.toCreateMap(uid)).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun incrementEpisode(
        userId: String,
        item: MediaItem
    ): Result<EpisodeAdvanceResult> {
        val docPath = "users/$userId/media_items/${item.id}"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            require(item.id.isNotBlank()) { "Item ID must not be blank" }

            if (item.mediaType == "movie") {
                return Result.success(EpisodeAdvanceResult.SeasonFinishedPrompt(item))
            }

            val seasons = (if (item.regularSeasons().isNotEmpty()) item.regularSeasons() else item.seasonsMap)
                .sortedBy { it.seasonNumber }

            val currentSeasonInfo = seasons.firstOrNull { it.seasonNumber == item.currentSeason }
            val nextSeasonInfo = seasons.firstOrNull { it.seasonNumber > item.currentSeason }
            val nextEp = item.currentEpisode + 1

            var targetSeason = item.currentSeason
            var targetEpisode = nextEp
            var promptNeeded = false

            if (currentSeasonInfo != null && currentSeasonInfo.episodeCount > 0) {
                if (item.currentEpisode >= currentSeasonInfo.episodeCount && nextSeasonInfo == null) {
                    return Result.success(EpisodeAdvanceResult.SeasonFinishedPrompt(item))
                } else if (nextEp > currentSeasonInfo.episodeCount) {
                    if (nextSeasonInfo != null) {
                        targetSeason = nextSeasonInfo.seasonNumber
                        targetEpisode = 1
                    } else {
                        targetEpisode = currentSeasonInfo.episodeCount
                        promptNeeded = true
                    }
                } else if (nextEp == currentSeasonInfo.episodeCount && nextSeasonInfo == null) {
                    promptNeeded = true
                }
            }

            val watchedSet = item.materializedWatchedEpisodeKeys()
            if (targetEpisode > 0) {
                watchedSet.add(item.episodeKey(targetSeason, targetEpisode))
            }

            itemsCollection(uid).document(item.id).update(
                mapOf(
                    "currentSeason" to targetSeason.coerceIn(0, 1000),
                    "currentEpisode" to targetEpisode.coerceIn(0, 10000),
                    "watchedEpisodes" to watchedSet.take(3000),
                    "hasNewUpdate" to false,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            if (promptNeeded) {
                Result.success(
                    EpisodeAdvanceResult.SeasonFinishedPrompt(
                        item.copy(
                            currentSeason = targetSeason,
                            currentEpisode = targetEpisode,
                            watchedEpisodes = watchedSet.toList()
                        )
                    )
                )
            } else {
                Result.success(EpisodeAdvanceResult.Advanced(targetSeason, targetEpisode))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun decrementEpisode(
        userId: String,
        item: MediaItem
    ): Result<Pair<Int, Int>> {
        val docPath = "users/$userId/media_items/${item.id}"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            require(item.id.isNotBlank()) { "Item ID must not be blank" }

            val seasons = (if (item.regularSeasons().isNotEmpty()) item.regularSeasons() else item.seasonsMap)
                .sortedBy { it.seasonNumber }

            var targetSeason = item.currentSeason
            var targetEpisode = (item.currentEpisode - 1).coerceAtLeast(0)

            if (item.currentEpisode <= 1) {
                val prevSeason = seasons.lastOrNull { it.seasonNumber < item.currentSeason }
                if (prevSeason != null && item.currentEpisode == 1) {
                    targetSeason = prevSeason.seasonNumber
                    targetEpisode = prevSeason.episodeCount.coerceAtLeast(1)
                } else {
                    targetEpisode = 0
                }
            }

            val watchedSet = item.materializedWatchedEpisodeKeys()
            watchedSet.remove(item.episodeKey(item.currentSeason, item.currentEpisode))

            itemsCollection(uid).document(item.id).update(
                mapOf(
                    "currentSeason" to targetSeason.coerceIn(0, 1000),
                    "currentEpisode" to targetEpisode.coerceIn(0, 10000),
                    "watchedEpisodes" to watchedSet.take(3000),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(targetSeason to targetEpisode)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun setSeasonAndEpisode(
        userId: String,
        item: MediaItem,
        season: Int,
        episode: Int
    ): Result<Unit> {
        val docPath = "users/$userId/media_items/${item.id}"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            require(item.id.isNotBlank()) { "Item ID must not be blank" }

            val seasons = (if (item.regularSeasons().isNotEmpty()) item.regularSeasons() else item.seasonsMap)
                .sortedBy { it.seasonNumber }
            val watchedSet = item.materializedWatchedEpisodeKeys()
            if (seasons.isNotEmpty()) {
                for (s in seasons) {
                    if (s.seasonNumber < season) {
                        for (e in 1..s.episodeCount.coerceAtLeast(0)) {
                            watchedSet.add(item.episodeKey(s.seasonNumber, e))
                        }
                    } else if (s.seasonNumber == season) {
                        for (e in 1..episode.coerceAtLeast(0)) {
                            watchedSet.add(item.episodeKey(season, e))
                        }
                    }
                }
            } else {
                for (e in 1..episode.coerceAtLeast(0)) {
                    watchedSet.add(item.episodeKey(season, e))
                }
            }

            itemsCollection(uid).document(item.id).update(
                mapOf(
                    "currentSeason" to season.coerceIn(0, 1000),
                    "currentEpisode" to episode.coerceIn(0, 10000),
                    "watchedEpisodes" to watchedSet.take(3000),
                    "hasNewUpdate" to false,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleEpisodeWatched(
        userId: String,
        item: MediaItem,
        season: Int,
        episode: Int
    ): Result<Boolean> {
        val docPath = "users/$userId/media_items/${item.id}"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            require(item.id.isNotBlank()) { "Item ID must not be blank" }

            val key = item.episodeKey(season, episode)
            val watchedSet = item.materializedWatchedEpisodeKeys()
            val nowWatched = if (watchedSet.contains(key)) {
                watchedSet.remove(key)
                false
            } else {
                watchedSet.add(key)
                true
            }

            val latestPair = highestWatchedPair(watchedSet)
            val nextSeason = if (nowWatched && (season > item.currentSeason || (season == item.currentSeason && episode > item.currentEpisode))) {
                season
            } else {
                latestPair?.first ?: item.currentSeason.coerceAtLeast(1)
            }
            val nextEpisode = if (nowWatched && (season > item.currentSeason || (season == item.currentSeason && episode > item.currentEpisode))) {
                episode
            } else {
                latestPair?.second ?: 0
            }

            itemsCollection(uid).document(item.id).update(
                mapOf(
                    "currentSeason" to nextSeason.coerceIn(0, 1000),
                    "currentEpisode" to nextEpisode.coerceIn(0, 10000),
                    "watchedEpisodes" to watchedSet.take(3000),
                    "hasNewUpdate" to false,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(nowWatched)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun setSeasonWatchedState(
        userId: String,
        item: MediaItem,
        season: Int,
        episodeCount: Int,
        markWatched: Boolean
    ): Result<Unit> {
        val docPath = "users/$userId/media_items/${item.id}"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            require(item.id.isNotBlank()) { "Item ID must not be blank" }

            val watchedSet = item.materializedWatchedEpisodeKeys()
            for (ep in 1..episodeCount.coerceAtLeast(0)) {
                val key = item.episodeKey(season, ep)
                if (markWatched) watchedSet.add(key) else watchedSet.remove(key)
            }

            val latestPair = highestWatchedPair(watchedSet)
            val nextSeason = latestPair?.first ?: season.coerceAtLeast(1)
            val nextEpisode = latestPair?.second ?: 0

            itemsCollection(uid).document(item.id).update(
                mapOf(
                    "currentSeason" to nextSeason.coerceIn(0, 1000),
                    "currentEpisode" to nextEpisode.coerceIn(0, 10000),
                    "watchedEpisodes" to watchedSet.take(3000),
                    "hasNewUpdate" to false,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    private fun highestWatchedPair(keys: Set<String>): Pair<Int, Int>? {
        return keys.mapNotNull { raw ->
            val parts = raw.split(":")
            if (parts.size == 2) {
                val s = parts[0].toIntOrNull()
                val e = parts[1].toIntOrNull()
                if (s != null && e != null) s to e else null
            } else null
        }.maxWithOrNull(compareBy<Pair<Int, Int>> { it.first }.thenBy { it.second })
    }

    suspend fun updateInlineMemoryNote(
        userId: String,
        itemId: String,
        memoryNote: String
    ): Result<Unit> {
        val docPath = "users/$userId/media_items/$itemId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            require(itemId.isNotBlank()) { "Item ID must not be blank" }

            itemsCollection(uid).document(itemId).update(
                mapOf(
                    "memoryNote" to memoryNote.trim().take(2000),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updatePersonalFeedback(
        userId: String,
        itemId: String,
        personalRating: Int,
        personalReview: String,
        seasonNotes: List<SeasonNote>
    ): Result<Unit> {
        val docPath = "users/$userId/media_items/$itemId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            require(itemId.isNotBlank()) { "Item ID must not be blank" }

            val cleanNotes = seasonNotes
                .map { SeasonNote(it.seasonNumber.coerceIn(0, 1000), it.note.trim().take(1000)) }
                .filter { it.note.isNotEmpty() }
                .sortedBy { it.seasonNumber }
                .take(200)
                .map { mapOf("seasonNumber" to it.seasonNumber, "note" to it.note) }

            itemsCollection(uid).document(itemId).update(
                mapOf(
                    "personalRating" to personalRating.coerceIn(0, 5),
                    "personalReview" to personalReview.trim().take(2000),
                    "seasonNotes" to cleanNotes,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateGenresAndRuntime(
        userId: String,
        itemId: String,
        genres: List<String>,
        runtimeMinutes: Int = 0
    ): Result<Unit> {
        val docPath = "users/$userId/media_items/$itemId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            require(itemId.isNotBlank()) { "Item ID must not be blank" }

            val cleanGenres = genres.map { it.trim().take(40) }.filter { it.isNotEmpty() }.distinct().take(20)
            val cleanRuntime = runtimeMinutes.coerceIn(0, 1000)
            if (cleanGenres.isEmpty() && cleanRuntime <= 0) return Result.success(Unit)

            val updates = mutableMapOf<String, Any>(
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (cleanGenres.isNotEmpty()) {
                updates["genres"] = cleanGenres
            }
            if (cleanRuntime > 0) {
                updates["runtimeMinutes"] = cleanRuntime
            }

            itemsCollection(uid).document(itemId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateItemPlaylists(
        userId: String,
        itemId: String,
        playlists: List<String>
    ): Result<Unit> {
        val docPath = "users/$userId/media_items/$itemId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            require(itemId.isNotBlank()) { "Item ID must not be blank" }

            val clean = playlists.map { it.trim().take(50) }.filter { it.isNotEmpty() }.distinct().take(20)
            itemsCollection(uid).document(itemId).update(
                mapOf(
                    "playlists" to clean,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun togglePinned(
        userId: String,
        itemId: String,
        pinned: Boolean
    ): Result<Unit> {
        val docPath = "users/$userId/media_items/$itemId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            require(itemId.isNotBlank()) { "Item ID must not be blank" }

            itemsCollection(uid).document(itemId).update(
                mapOf(
                    "pinned" to pinned,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun setAirDateReminder(
        userId: String,
        itemId: String,
        enabled: Boolean
    ): Result<Unit> {
        val docPath = "users/$userId/media_items/$itemId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            require(itemId.isNotBlank()) { "Item ID must not be blank" }

            itemsCollection(uid).document(itemId).update(
                mapOf(
                    "airDateReminderEnabled" to enabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun rewatchItem(
        userId: String,
        item: MediaItem
    ): Result<Unit> {
        val docPath = "users/$userId/media_items/${item.id}"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            require(item.id.isNotBlank()) { "Item ID must not be blank" }

            val firstSeason = item.regularSeasons().firstOrNull()?.seasonNumber ?: 1
            val updates = mutableMapOf<String, Any>(
                "bucket" to MediaBucket.WATCHING.value,
                "currentSeason" to if (item.mediaType == "tv") firstSeason else 1,
                "currentEpisode" to 0,
                "watchedEpisodes" to emptyList<String>(),
                "hasNewUpdate" to false,
                "pinned" to false,
                "rewatchCount" to (item.rewatchCount + 1).coerceIn(1, 10000),
                "watchedOrder" to FieldValue.delete(),
                "completedAt" to FieldValue.delete(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            itemsCollection(uid).document(item.id).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun moveToBucket(
        userId: String,
        item: MediaItem,
        targetBucket: MediaBucket,
        nextWatchedOrder: Int,
        resetToStart: Boolean = false
    ): Result<Unit> {
        val docPath = "users/$userId/media_items/${item.id}"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            require(item.id.isNotBlank()) { "Item ID must not be blank" }

            val updates = mutableMapOf<String, Any>(
                "bucket" to targetBucket.value,
                "hasNewUpdate" to false,
                "pinned" to false,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (resetToStart) {
                val firstSeason = item.regularSeasons().firstOrNull()?.seasonNumber ?: 1
                updates["currentSeason"] = firstSeason
                updates["currentEpisode"] = 0
                updates["watchedEpisodes"] = emptyList<String>()
            }
            if (targetBucket == MediaBucket.WATCHED) {
                updates["airDateReminderEnabled"] = false
                updates["watchedOrder"] = (item.watchedOrder ?: nextWatchedOrder).coerceAtLeast(1)
                updates["completedAt"] = FieldValue.serverTimestamp()
            } else {
                updates["watchedOrder"] = FieldValue.delete()
                updates["completedAt"] = FieldValue.delete()
            }

            itemsCollection(uid).document(item.id).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateFromTmdbCheck(
        userId: String,
        itemId: String,
        title: String,
        posterPath: String?,
        releaseYear: String,
        seasonsMap: List<SeasonInfo>,
        totalSeasons: Int,
        seriesStatus: String,
        collectionId: Long?,
        collectionName: String?,
        sequelInfo: String?,
        nextReleaseDate: String?,
        hasNewUpdate: Boolean,
        runtimeMinutes: Int = 0
    ): Result<Unit> {
        val docPath = "users/$userId/media_items/$itemId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            require(itemId.isNotBlank()) { "Item ID must not be blank" }

            val updates = mutableMapOf<String, Any>(
                "title" to title.take(300),
                "releaseYear" to releaseYear.take(20),
                "seasonsMap" to seasonsMap.take(200).map {
                    mapOf("seasonNumber" to it.seasonNumber, "episodeCount" to it.episodeCount)
                },
                "totalSeasons" to totalSeasons.coerceIn(0, 1000),
                "seriesStatus" to seriesStatus.take(100),
                "hasNewUpdate" to hasNewUpdate,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (runtimeMinutes > 0) {
                updates["runtimeMinutes"] = runtimeMinutes.coerceIn(0, 1000)
            }
            updates["posterPath"] = posterPath?.take(500) ?: FieldValue.delete()
            updates["collectionId"] = collectionId ?: FieldValue.delete()
            updates["collectionName"] = collectionName?.take(250) ?: FieldValue.delete()
            updates["sequelInfo"] = sequelInfo?.take(400) ?: FieldValue.delete()
            updates["nextReleaseDate"] = nextReleaseDate?.take(40) ?: FieldValue.delete()

            itemsCollection(uid).document(itemId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteItem(userId: String, itemId: String): Result<Unit> {
        val docPath = "users/$userId/media_items/$itemId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            require(itemId.isNotBlank()) { "Item ID must not be blank" }
            itemsCollection(uid).document(itemId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun batchMoveToBucket(
        userId: String,
        items: List<MediaItem>,
        targetBucket: MediaBucket,
        startingWatchedOrder: Int
    ): Result<Int> {
        if (items.isEmpty()) return Result.success(0)
        val colPath = "users/$userId/media_items"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            var orderCursor = startingWatchedOrder
            items.chunked(450).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { item ->
                    val ref = itemsCollection(uid).document(item.id)
                    val updates = mutableMapOf<String, Any>(
                        "bucket" to targetBucket.value,
                        "hasNewUpdate" to false,
                        "pinned" to false,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    if (targetBucket == MediaBucket.WATCHED) {
                        updates["airDateReminderEnabled"] = false
                        updates["watchedOrder"] = (item.watchedOrder ?: orderCursor++).coerceAtLeast(1)
                        updates["completedAt"] = FieldValue.serverTimestamp()
                    } else {
                        updates["watchedOrder"] = FieldValue.delete()
                        updates["completedAt"] = FieldValue.delete()
                    }
                    batch.update(ref, updates)
                }
                batch.commit().await()
            }
            Result.success(items.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, colPath)
            Result.failure(e)
        }
    }

    suspend fun batchUpdateSourceTag(
        userId: String,
        items: List<MediaItem>,
        sourceTag: String
    ): Result<Int> {
        if (items.isEmpty()) return Result.success(0)
        val colPath = "users/$userId/media_items"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            val cleanTag = sourceTag.trim().take(60)
            items.chunked(450).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { item ->
                    batch.update(
                        itemsCollection(uid).document(item.id),
                        mapOf(
                            "sourceTag" to cleanTag,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.commit().await()
            }
            Result.success(items.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, colPath)
            Result.failure(e)
        }
    }

    suspend fun batchAssignPlaylist(
        userId: String,
        items: List<MediaItem>,
        playlistName: String,
        add: Boolean = true
    ): Result<Int> {
        val cleanName = playlistName.trim().take(50)
        if (items.isEmpty() || cleanName.isEmpty()) return Result.success(0)
        val colPath = "users/$userId/media_items"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            items.chunked(450).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { item ->
                    val updated = if (add) {
                        (item.playlists + cleanName).map { it.trim().take(50) }.filter { it.isNotEmpty() }.distinct().take(20)
                    } else {
                        item.playlists.filterNot { it.equals(cleanName, ignoreCase = true) }
                    }
                    batch.update(
                        itemsCollection(uid).document(item.id),
                        mapOf(
                            "playlists" to updated,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.commit().await()
            }
            Result.success(items.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, colPath)
            Result.failure(e)
        }
    }

    suspend fun batchDeleteItems(
        userId: String,
        itemIds: List<String>
    ): Result<Int> {
        if (itemIds.isEmpty()) return Result.success(0)
        val colPath = "users/$userId/media_items"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            itemIds.chunked(450).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { id ->
                    batch.delete(itemsCollection(uid).document(id))
                }
                batch.commit().await()
            }
            Result.success(itemIds.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, colPath)
            Result.failure(e)
        }
    }

    suspend fun restoreItems(
        userId: String,
        items: List<MediaItem>
    ): Result<Int> {
        if (items.isEmpty()) return Result.success(0)
        val colPath = "users/$userId/media_items"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            val col = itemsCollection(uid)
            items.chunked(350).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { snapshot ->
                    val docId = snapshot.id.ifBlank { docIdFor(snapshot.mediaType, snapshot.tmdbId) }
                    val clean = snapshot.copy(id = docId, userId = uid)
                    batch.set(col.document(docId), clean.toRestoreMap(uid))
                }
                batch.commit().await()
            }
            Result.success(items.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, colPath)
            Result.failure(e)
        }
    }

    suspend fun importBackupItems(
        userId: String,
        importedItems: List<MediaItem>,
        existingItems: List<MediaItem>
    ): Result<Int> {
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            val existingTmdbIds = existingItems.map { it.tmdbId }.toMutableSet()
            var maxOrder = existingItems.mapNotNull { it.watchedOrder }.maxOrNull() ?: 0
            var importedCount = 0

            for (raw in importedItems) {
                if (raw.tmdbId <= 0 || raw.title.isBlank()) continue
                if (existingTmdbIds.contains(raw.tmdbId)) continue

                val docId = docIdFor(raw.mediaType, raw.tmdbId)
                val order = if (raw.bucket == MediaBucket.WATCHED.value) {
                    raw.watchedOrder ?: (++maxOrder)
                } else {
                    null
                }
                val clean = raw.copy(
                    id = docId,
                    userId = uid,
                    watchedOrder = order
                )
                itemsCollection(uid).document(docId).set(clean.toCreateMap(uid)).await()
                existingTmdbIds.add(raw.tmdbId)
                importedCount++
            }
            Result.success(importedCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "users/$userId/media_items")
            Result.failure(e)
        }
    }

    enum class BackupRestoreMode {
        MERGE_NEW_ONLY,
        REPLACE_LIBRARY
    }

    data class RestoreCommitSummary(
        val writtenItems: Int,
        val removedItems: Int,
        val skippedExisting: Int,
        val restoredPlaylistsCount: Int,
        val restoredTagsCount: Int
    )

    suspend fun restoreBackupBundle(
        userId: String,
        bundle: WatchVaultBackupBundle,
        mode: BackupRestoreMode,
        existingItems: List<MediaItem>,
        existingPrefs: SyncedPreferences
    ): Result<RestoreCommitSummary> {
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }

            val distinctIncoming = bundle.items
                .filter { it.tmdbId > 0L && it.title.isNotBlank() }
                .distinctBy { docIdFor(it.mediaType, it.tmdbId) }

            val col = itemsCollection(uid)

            if (mode == BackupRestoreMode.REPLACE_LIBRARY) {
                val existingDocIds = existingItems.map { item ->
                    item.id.ifBlank { docIdFor(item.mediaType, item.tmdbId) }
                }.distinct()

                var removedCount = 0
                existingDocIds.chunked(350).forEach { chunk ->
                    val batch = db.batch()
                    chunk.forEach { docId ->
                        batch.delete(col.document(docId))
                    }
                    batch.commit().await()
                    removedCount += chunk.size
                }

                var maxOrder = 0
                val docsToWrite = distinctIncoming.map { raw ->
                    val docId = docIdFor(raw.mediaType, raw.tmdbId)
                    val order = if (raw.bucket == MediaBucket.WATCHED.value) {
                        val candidate = raw.watchedOrder ?: (++maxOrder)
                        if (candidate > maxOrder) maxOrder = candidate
                        candidate
                    } else {
                        null
                    }
                    val clean = raw.copy(id = docId, userId = uid, watchedOrder = order)
                    docId to clean.toCreateMap(uid)
                }

                docsToWrite.chunked(350).forEach { chunk ->
                    val batch = db.batch()
                    chunk.forEach { (docId, map) ->
                        batch.set(col.document(docId), map)
                    }
                    batch.commit().await()
                }

                val targetTags = bundle.sourceTags.ifEmpty { existingPrefs.sourceTags }.take(50)
                val targetPlaylists = bundle.customPlaylists.ifEmpty { existingPrefs.customPlaylists }.take(30)
                saveSyncedPreferences(
                    userId = uid,
                    sourceTags = targetTags,
                    customPlaylists = targetPlaylists,
                    includeSpecials = existingPrefs.includeSpecials,
                    autoCheckReleases = existingPrefs.autoCheckReleases
                ).getOrThrow()

                return Result.success(
                    RestoreCommitSummary(
                        writtenItems = docsToWrite.size,
                        removedItems = removedCount,
                        skippedExisting = 0,
                        restoredPlaylistsCount = targetPlaylists.size,
                        restoredTagsCount = targetTags.size
                    )
                )
            } else {
                val existingDocKeys = existingItems.map { docIdFor(it.mediaType, it.tmdbId) }.toMutableSet()
                var maxOrder = existingItems.mapNotNull { it.watchedOrder }.maxOrNull() ?: 0
                var skipped = 0

                val docsToAdd = mutableListOf<Pair<String, Map<String, Any>>>()
                for (raw in distinctIncoming) {
                    val docId = docIdFor(raw.mediaType, raw.tmdbId)
                    if (existingDocKeys.contains(docId)) {
                        skipped++
                        continue
                    }
                    val order = if (raw.bucket == MediaBucket.WATCHED.value) {
                        raw.watchedOrder ?: (++maxOrder)
                    } else {
                        null
                    }
                    val clean = raw.copy(id = docId, userId = uid, watchedOrder = order)
                    docsToAdd.add(docId to clean.toCreateMap(uid))
                    existingDocKeys.add(docId)
                }

                docsToAdd.chunked(350).forEach { chunk ->
                    val batch = db.batch()
                    chunk.forEach { (docId, map) ->
                        batch.set(col.document(docId), map)
                    }
                    batch.commit().await()
                }

                val mergedTags = (existingPrefs.sourceTags + bundle.sourceTags)
                    .map { it.trim().take(60) }
                    .filter { it.isNotEmpty() }
                    .distinctBy { it.lowercase() }
                    .take(50)
                val mergedPlaylists = (existingPrefs.customPlaylists + bundle.customPlaylists)
                    .map { it.trim().take(50) }
                    .filter { it.isNotEmpty() }
                    .distinctBy { it.lowercase() }
                    .take(30)

                val addedTagsCount = (mergedTags.size - existingPrefs.sourceTags.size).coerceAtLeast(0)
                val addedPlaylistsCount = (mergedPlaylists.size - existingPrefs.customPlaylists.size).coerceAtLeast(0)

                if (addedTagsCount > 0 || addedPlaylistsCount > 0) {
                    saveSyncedPreferences(
                        userId = uid,
                        sourceTags = mergedTags,
                        customPlaylists = mergedPlaylists,
                        includeSpecials = existingPrefs.includeSpecials,
                        autoCheckReleases = existingPrefs.autoCheckReleases
                    ).getOrThrow()
                }

                return Result.success(
                    RestoreCommitSummary(
                        writtenItems = docsToAdd.size,
                        removedItems = 0,
                        skippedExisting = skipped,
                        restoredPlaylistsCount = addedPlaylistsCount,
                        restoredTagsCount = addedTagsCount
                    )
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$userId/media_items")
            Result.failure(e)
        }
    }

    /**
     * Permanently deletes all cloud library items and synced preferences owned by [userId].
     * Called before deleting the Firebase Auth user so owner-only Firestore rules stay satisfied.
     */
    suspend fun deleteAllUserData(userId: String): Result<Int> {
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user deletion." }

            val col = itemsCollection(uid)
            val snapshot = col.get().await()
            val docRefs = snapshot.documents.map { it.reference }

            docRefs.chunked(350).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { ref -> batch.delete(ref) }
                batch.commit().await()
            }

            prefsDocument(uid).delete().await()
            Result.success(docRefs.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/$userId/media_items")
            Result.failure(e)
        }
    }
}
