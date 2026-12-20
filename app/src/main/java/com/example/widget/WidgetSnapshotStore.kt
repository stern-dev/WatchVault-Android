package com.example.widget

import android.content.Context
import android.util.Log
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.updateAppWidgetState
import com.example.model.MediaBucket
import com.example.model.MediaItem
import com.google.firebase.Timestamp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class WidgetWatchEntry(
    val id: String,
    val tmdbId: Long,
    val title: String,
    val mediaType: String,
    val category: String,
    val progressLabel: String,
    val watchedEpisodes: Int,
    val totalEpisodes: Int
)

data class WidgetSnapshot(
    val isSignedIn: Boolean,
    val watchingItems: List<WidgetWatchEntry>,
    val waitingUpdateCount: Int
)

object WidgetSnapshotStore {
    private const val PREFS_NAME = "watchvault_widget_snapshot"
    private const val KEY_PAYLOAD = "snapshot_json"
    private const val TAG = "WidgetSnapshotStore"
    val KEY_WIDGET_REVISION = intPreferencesKey("widget_revision")

    fun load(context: Context): WidgetSnapshot {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_PAYLOAD, null)
            ?: return WidgetSnapshot(isSignedIn = false, watchingItems = emptyList(), waitingUpdateCount = 0)
        return try {
            val root = JSONObject(raw)
            val isSignedIn = root.optBoolean("isSignedIn", false)
            val waitingCount = root.optInt("waitingUpdateCount", 0)
            val array = root.optJSONArray("watching") ?: JSONArray()
            val list = buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val id = obj.optString("id")
                    val title = obj.optString("title")
                    if (id.isNotBlank() && title.isNotBlank()) {
                        add(
                            WidgetWatchEntry(
                                id = id,
                                tmdbId = obj.optLong("tmdbId", 0L),
                                title = title,
                                mediaType = obj.optString("mediaType", "tv"),
                                category = obj.optString("category", "TV Show"),
                                progressLabel = obj.optString("progressLabel", ""),
                                watchedEpisodes = obj.optInt("watchedEpisodes", 0),
                                totalEpisodes = obj.optInt("totalEpisodes", 0)
                            )
                        )
                    }
                }
            }
            WidgetSnapshot(
                isSignedIn = isSignedIn,
                watchingItems = list,
                waitingUpdateCount = waitingCount
            )
        } catch (e: Exception) {
            Log.w(TAG, "Failed to parse widget snapshot", e)
            WidgetSnapshot(isSignedIn = false, watchingItems = emptyList(), waitingUpdateCount = 0)
        }
    }

    suspend fun syncFromItemsAndRefresh(context: Context, items: List<MediaItem>) = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        val watching = items
            .filter { it.bucket == MediaBucket.WATCHING.value }
            .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
            .take(4)

        val waitingCount = items.count { it.bucket == MediaBucket.WAITING.value && it.hasNewUpdate }

        val root = JSONObject().apply {
            put("isSignedIn", true)
            put("waitingUpdateCount", waitingCount)
            val arr = JSONArray()
            watching.forEach { item ->
                arr.put(
                    JSONObject().apply {
                        put("id", item.id)
                        put("tmdbId", item.tmdbId)
                        put("title", item.title)
                        put("mediaType", item.mediaType)
                        put("category", item.category)
                        put("progressLabel", item.progressSummary())
                        put("watchedEpisodes", item.watchedEpisodesCount())
                        put("totalEpisodes", item.totalEpisodesCount())
                    }
                )
            }
            put("watching", arr)
        }

        val serialized = root.toString()
        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val previous = prefs.getString(KEY_PAYLOAD, null)
        if (previous == serialized) return@withContext

        prefs.edit().putString(KEY_PAYLOAD, serialized).apply()
        refreshAllWidgets(appContext)
    }

    suspend fun clearAndRefresh(context: Context) = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        val root = JSONObject().apply {
            put("isSignedIn", false)
            put("waitingUpdateCount", 0)
            put("watching", JSONArray())
        }.toString()
        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (prefs.getString(KEY_PAYLOAD, null) == root) return@withContext
        prefs.edit().putString(KEY_PAYLOAD, root).apply()
        refreshAllWidgets(appContext)
    }

    suspend fun refreshAllWidgets(context: Context) = withContext(Dispatchers.IO) {
        try {
            val manager = GlanceAppWidgetManager(context)
            val glanceIds = manager.getGlanceIds(WatchVaultWidget::class.java)
            if (glanceIds.isEmpty()) return@withContext
            val widget = WatchVaultWidget()
            for (glanceId in glanceIds) {
                updateAppWidgetState(context, glanceId) { prefs ->
                    prefs[KEY_WIDGET_REVISION] = (prefs[KEY_WIDGET_REVISION] ?: 0) + 1
                }
                widget.update(context, glanceId)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Widget refresh skipped", e)
        }
    }
}
