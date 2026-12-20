package com.example.data.firestore

import android.content.Context
import com.example.R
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

    fun observeMediaItems(userId: String): Flow<List<MediaItem>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user changed; refusing cross-user query." }
        val path = "users/$uid/media_items"
        emitAll(
            itemsCollection(uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        MediaItem::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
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
        includeSpecials: Boolean,
        autoCheckReleases: Boolean,
        markReleaseCheckNow: Boolean = false
    ): Result<Unit> {
        val docPath = "users/$userId/preferences/settings"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            val cleanTags = sourceTags.map { it.trim().take(60) }.filter { it.isNotEmpty() }.distinct().take(50)
            val ref = prefsDocument(uid)
            val existing = ref.get().await()
            if (existing.exists()) {
                val updates = mutableMapOf<String, Any>(
                    "sourceTags" to cleanTags,
                    "includeSpecials" to includeSpecials,
                    "autoCheckReleases" to autoCheckReleases,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (markReleaseCheckNow) {
                    updates["lastReleaseCheckAt"] = FieldValue.serverTimestamp()
                }
                ref.update(updates).await()
            } else {
                val payload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "sourceTags" to cleanTags,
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
                val updates = mutableMapOf<String, Any>(
                    "bucket" to item.bucket,
                    "category" to item.category.take(30),
                    "currentSeason" to item.currentSeason.coerceIn(0, 1000),
                    "currentEpisode" to item.currentEpisode.coerceIn(0, 10000),
                    "hasNewUpdate" to item.hasNewUpdate,
                    "pinned" to item.pinned,
                    "rewatchCount" to item.rewatchCount.coerceIn(0, 10000),
                    "memoryNote" to item.memoryNote.take(2000),
                    "sourceTag" to item.sourceTag.take(60),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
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

            itemsCollection(uid).document(item.id).update(
                mapOf(
                    "currentSeason" to targetSeason.coerceIn(0, 1000),
                    "currentEpisode" to targetEpisode.coerceIn(0, 10000),
                    "hasNewUpdate" to false,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            if (promptNeeded) {
                Result.success(
                    EpisodeAdvanceResult.SeasonFinishedPrompt(
                        item.copy(currentSeason = targetSeason, currentEpisode = targetEpisode)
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

            itemsCollection(uid).document(item.id).update(
                mapOf(
                    "currentSeason" to targetSeason.coerceIn(0, 1000),
                    "currentEpisode" to targetEpisode.coerceIn(0, 10000),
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
        itemId: String,
        season: Int,
        episode: Int
    ): Result<Unit> {
        val docPath = "users/$userId/media_items/$itemId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            require(itemId.isNotBlank()) { "Item ID must not be blank" }

            itemsCollection(uid).document(itemId).update(
                mapOf(
                    "currentSeason" to season.coerceIn(0, 1000),
                    "currentEpisode" to episode.coerceIn(0, 10000),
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

    suspend fun updateGenres(
        userId: String,
        itemId: String,
        genres: List<String>
    ): Result<Unit> {
        val docPath = "users/$userId/media_items/$itemId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            require(itemId.isNotBlank()) { "Item ID must not be blank" }

            val cleanGenres = genres.map { it.trim().take(40) }.filter { it.isNotEmpty() }.distinct().take(20)
            if (cleanGenres.isEmpty()) return Result.success(Unit)

            itemsCollection(uid).document(itemId).update(
                mapOf(
                    "genres" to cleanGenres,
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
            }
            if (targetBucket == MediaBucket.WATCHED) {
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
        hasNewUpdate: Boolean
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
}
