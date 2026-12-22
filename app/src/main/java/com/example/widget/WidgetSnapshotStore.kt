package com.example.widget

import android.content.Context
import android.util.Log
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.updateAppWidgetState
import com.example.model.MediaBucket
import com.example.model.MediaItem
import com.example.notifications.AirDateReminderScheduler
import com.example.ui.components.formatCountdownBadge
import com.google.firebase.Timestamp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.TimeUnit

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

data class WidgetUpcomingReleaseEntry(
    val id: String,
    val title: String,
    val mediaType: String,
    val airDateIso: String,
    val countdownLabel: String,
    val isArmed: Boolean
)

data class WidgetSnapshot(
    val isSignedIn: Boolean,
    val watchingItems: List<WidgetWatchEntry>,
    val waitingUpdateCount: Int,
    val upcomingReleases: List<WidgetUpcomingReleaseEntry> = emptyList()
)

object WidgetSnapshotStore {
    private const val PREFS_NAME = "watchvault_widget_snapshot"
    private const val KEY_PAYLOAD = "snapshot_json"
    private const val TAG = "WidgetSnapshotStore"
    val KEY_WIDGET_REVISION = intPreferencesKey("widget_revision")

    /**
     * Pure helper extracting the soonest upcoming TMDB-dated TV episodes and movie sequels
     * for display on the WatchVault home screen widget.
     */
    fun extractUpcomingReleasesForWidget(
        items: List<MediaItem>,
        todayIso: String = AirDateReminderScheduler.todayIso(),
        maxCount: Int = 3
    ): List<WidgetUpcomingReleaseEntry> {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
        val fromDate = try {
            fmt.parse(todayIso.take(10))
        } catch (_: Exception) {
            null
        } ?: return emptyList()

        val fromCal = Calendar.getInstance().apply {
            time = fromDate
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        return items
            .filter { item ->
                item.bucket == MediaBucket.WAITING.value ||
                    (item.bucket == MediaBucket.WATCHING.value && item.isReturningTvSeries())
            }
            .mapNotNull { item ->
                val cleanDate = item.nextReleaseDate?.takeIf { it.length >= 10 }?.take(10)
                    ?: return@mapNotNull null
                if (cleanDate < todayIso) return@mapNotNull null
                val toDate = try {
                    fmt.parse(cleanDate)
                } catch (_: Exception) {
                    null
                } ?: return@mapNotNull null
                val toCal = Calendar.getInstance().apply {
                    time = toDate
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                val days = TimeUnit.MILLISECONDS.toDays(toCal.timeInMillis - fromCal.timeInMillis).toInt()
                Triple(days, cleanDate, item)
            }
            .sortedWith(
                compareBy<Triple<Int, String, MediaItem>> { it.first }
                    .thenByDescending { it.third.airDateReminderEnabled }
                    .thenBy { it.third.title.lowercase(Locale.US) }
            )
            .take(maxCount)
            .map { (days, cleanDate, item) ->
                WidgetUpcomingReleaseEntry(
                    id = item.id,
                    title = item.title,
                    mediaType = item.mediaType,
                    airDateIso = cleanDate,
                    countdownLabel = formatCountdownBadge(days, cleanDate),
                    isArmed = item.airDateReminderEnabled
                )
            }
    }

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
            val upcomingArray = root.optJSONArray("upcoming") ?: JSONArray()
            val upcoming = buildList {
                for (i in 0 until upcomingArray.length()) {
                    val obj = upcomingArray.optJSONObject(i) ?: continue
                    val id = obj.optString("id")
                    val title = obj.optString("title")
                    val airDate = obj.optString("airDateIso")
                    if (id.isNotBlank() && title.isNotBlank() && airDate.isNotBlank()) {
                        add(
                            WidgetUpcomingReleaseEntry(
                                id = id,
                                title = title,
                                mediaType = obj.optString("mediaType", "tv"),
                                airDateIso = airDate,
                                countdownLabel = obj.optString("countdownLabel", airDate),
                                isArmed = obj.optBoolean("isArmed", false)
                            )
                        )
                    }
                }
            }
            WidgetSnapshot(
                isSignedIn = isSignedIn,
                watchingItems = list,
                waitingUpdateCount = waitingCount,
                upcomingReleases = upcoming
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
        val upcoming = extractUpcomingReleasesForWidget(items, maxCount = 3)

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
            val upArr = JSONArray()
            upcoming.forEach { entry ->
                upArr.put(
                    JSONObject().apply {
                        put("id", entry.id)
                        put("title", entry.title)
                        put("mediaType", entry.mediaType)
                        put("airDateIso", entry.airDateIso)
                        put("countdownLabel", entry.countdownLabel)
                        put("isArmed", entry.isArmed)
                    }
                )
            }
            put("upcoming", upArr)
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
