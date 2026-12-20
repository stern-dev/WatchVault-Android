package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.backup.BackupIntegrityException
import com.example.data.backup.BackupParseOutcome
import com.example.data.backup.BackupService
import com.example.data.backup.InvalidPassphraseException
import com.example.data.backup.WatchVaultBackupBundle
import com.example.model.MediaBucket
import com.example.model.MediaCategory
import com.example.model.MediaItem
import com.example.model.SeasonInfo
import com.example.model.SeasonNote
import com.example.notifications.ReleaseNotificationHelper
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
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
    fun `Encrypted v4 backup requires passphrase, rejects wrong passphrase, and verifies checksum`() {
        val bundle = WatchVaultBackupBundle(
            items = listOf(
                MediaItem(
                    tmdbId = 603L,
                    mediaType = "movie",
                    category = MediaCategory.MOVIE.value,
                    title = "The Matrix",
                    bucket = MediaBucket.WATCHED.value,
                    playlists = listOf("Sci-Fi Night")
                )
            ),
            sourceTags = listOf("Home NAS", "Phone"),
            customPlaylists = listOf("Sci-Fi Night"),
            exportedAtMillis = 1_750_000_000_000L
        )

        val artifact = BackupService.serializeSecureBundle(bundle, passphrase = "vault-secret-passphrase")
        assertTrue(artifact.encrypted)
        assertEquals(12, artifact.checksumShort.length)
        assertFalse(artifact.jsonText.contains("The Matrix"))

        val withoutPassphrase = BackupService.parseBackup(artifact.jsonText, passphrase = null)
        assertTrue(withoutPassphrase is BackupParseOutcome.RequiresPassphrase)
        val meta = (withoutPassphrase as BackupParseOutcome.RequiresPassphrase).meta
        assertEquals(1, meta.itemCountHint)
        assertEquals(1, meta.playlistCountHint)

        try {
            BackupService.parseBackup(artifact.jsonText, passphrase = "wrong-password")
            fail("Expected InvalidPassphraseException")
        } catch (_: InvalidPassphraseException) {
            // Expected
        }

        val ready = BackupService.parseBackup(artifact.jsonText, passphrase = "vault-secret-passphrase")
        assertTrue(ready is BackupParseOutcome.Ready)
        val resolved = ready as BackupParseOutcome.Ready
        assertTrue(resolved.checksumVerified)
        assertTrue(resolved.isEncrypted)
        assertFalse(resolved.isLegacyFormat)
        assertEquals(listOf("Home NAS", "Phone"), resolved.bundle.sourceTags)
        assertEquals(listOf("Sci-Fi Night"), resolved.bundle.customPlaylists)
        assertEquals("The Matrix", resolved.bundle.items.first().title)

        // Tampering SHA-256 should trigger BackupIntegrityException even with right passphrase
        val tamperedJson = JSONObject(artifact.jsonText).apply {
            put("sha256", "0".repeat(64))
        }.toString()
        try {
            BackupService.parseBackup(tamperedJson, passphrase = "vault-secret-passphrase")
            fail("Expected BackupIntegrityException for tampered SHA-256")
        } catch (_: BackupIntegrityException) {
            // Expected
        }
    }

    @Test
    fun `BackupService computeDiff splits new, overlapping, current-only, and metadata additions`() {
        val incomingBundle = WatchVaultBackupBundle(
            items = listOf(
                MediaItem(tmdbId = 100L, mediaType = "movie", title = "Existing Movie"),
                MediaItem(tmdbId = 200L, mediaType = "tv", title = "New Show")
            ),
            sourceTags = listOf("Phone", "Living Room TV"),
            customPlaylists = listOf("Favorites", "Weekend Watch")
        )
        val artifact = BackupService.serializeSecureBundle(incomingBundle, passphrase = null)
        val ready = BackupService.parseBackup(artifact.jsonText) as BackupParseOutcome.Ready
        assertTrue(ready.checksumVerified)
        assertFalse(ready.isEncrypted)

        val currentVault = listOf(
            MediaItem(tmdbId = 100L, mediaType = "movie", title = "Existing Movie"),
            MediaItem(tmdbId = 300L, mediaType = "movie", title = "Only Local Movie")
        )
        val diff = BackupService.computeDiff(
            ready = ready,
            currentItems = currentVault,
            currentSourceTags = listOf("Phone"),
            currentPlaylists = listOf("Favorites")
        )
        assertEquals(listOf("New Show"), diff.toAdd.map { it.title })
        assertEquals(listOf("Existing Movie"), diff.overlapping.map { it.title })
        assertEquals(listOf("Only Local Movie"), diff.onlyInCurrentVault.map { it.title })
        assertEquals(listOf("Living Room TV"), diff.newSourceTags)
        assertEquals(listOf("Weekend Watch"), diff.newPlaylists)

        // Verify legacy v3 format continues parsing cleanly
        val legacyV3 = """{"version": 3, "media_items": [{"tmdbId": 550, "mediaType": "movie", "title": "Fight Club"}]}"""
        val legacyOutcome = BackupService.parseBackup(legacyV3) as BackupParseOutcome.Ready
        assertTrue(legacyOutcome.isLegacyFormat)
        assertFalse(legacyOutcome.checksumVerified)
        assertEquals("Fight Club", legacyOutcome.bundle.items.first().title)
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
