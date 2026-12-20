package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.backup.BackupService
import com.example.model.MediaBucket
import com.example.model.MediaCategory
import com.example.model.MediaItem
import com.example.model.SeasonInfo
import com.example.model.SeasonNote
import com.example.notifications.ReleaseNotificationHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WatchVaultRobolectricTest {

    @Test
    fun `BackupService round-trips playlists, seasonNotes, and airDateReminderEnabled`() {
        val original = listOf(
            MediaItem(
                tmdbId = 1396L,
                mediaType = "tv",
                category = MediaCategory.TV_SHOW.value,
                title = "Breaking Bad",
                releaseYear = "2008",
                bucket = MediaBucket.WAITING.value,
                currentSeason = 5,
                currentEpisode = 8,
                seasonsMap = listOf(SeasonInfo(1, 7), SeasonInfo(5, 16)),
                totalSeasons = 5,
                seriesStatus = "Returning Series",
                nextReleaseDate = "2027-08-15",
                hasNewUpdate = true,
                airDateReminderEnabled = true,
                pinned = true,
                rewatchCount = 2,
                memoryNote = "Rewatch before spinoff",
                sourceTag = "Phone",
                genres = listOf("Drama", "Crime"),
                playlists = listOf("Weekend Picks", "Top 10"),
                runtimeMinutes = 47,
                watchedEpisodes = listOf("1:1", "1:2"),
                personalRating = 5,
                personalReview = "Masterpiece",
                seasonNotes = listOf(SeasonNote(5, "Ozymandias peak"))
            )
        )

        val json = BackupService.serializeToJson(original)
        val restored = BackupService.deserializeFromJson(json)

        assertEquals(1, restored.size)
        val item = restored.first()
        assertEquals(1396L, item.tmdbId)
        assertEquals("Breaking Bad", item.title)
        assertTrue(item.airDateReminderEnabled)
        assertTrue(item.hasNewUpdate)
        assertTrue(item.pinned)
        assertEquals("2027-08-15", item.nextReleaseDate)
        assertEquals(listOf("Weekend Picks", "Top 10"), item.playlists)
        assertEquals(listOf("1:1", "1:2"), item.watchedEpisodes)
        assertEquals(1, item.seasonNotes.size)
        assertEquals("Ozymandias peak", item.seasonNotes.first().note)
    }

    @Test
    fun `ReleaseNotificationHelper detects today and updated waiting items`() {
        val todayIso = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val dueToday = MediaItem(
            id = "tv_1",
            title = "Show A",
            bucket = MediaBucket.WAITING.value,
            nextReleaseDate = todayIso
        )
        val futureNoUpdate = MediaItem(
            id = "tv_2",
            title = "Show B",
            bucket = MediaBucket.WAITING.value,
            nextReleaseDate = "2099-12-31",
            hasNewUpdate = false
        )
        val updatedWatching = MediaItem(
            id = "tv_3",
            title = "Show C",
            bucket = MediaBucket.WATCHING.value,
            hasNewUpdate = true
        )

        val alerts = ReleaseNotificationHelper.findAlertableItems(
            waitingItems = listOf(dueToday, futureNoUpdate, updatedWatching),
            todayIso = todayIso
        )
        assertEquals(1, alerts.size)
        assertEquals("tv_1", alerts.first().id)

        val sig = ReleaseNotificationHelper.buildReleaseSignature(listOf(dueToday))
        assertTrue(sig.contains("tv_1"))

        val context = ApplicationProvider.getApplicationContext<Context>()
        ReleaseNotificationHelper.ensureChannel(context)
        assertFalse(ReleaseNotificationHelper.formatTimeLabel(9, 0).isBlank())
    }
}
