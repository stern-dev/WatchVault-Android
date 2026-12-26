package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.backup.BackupIntegrityException
import com.example.data.backup.BackupParseOutcome
import com.example.data.backup.BackupService
import com.example.data.backup.DriveSnapshotSummary
import com.example.data.backup.InvalidPassphraseException
import com.example.data.backup.TitleCardSharer
import com.example.data.backup.WatchVaultBackupBundle
import com.example.data.backup.WrappedAnalytics
import com.example.data.backup.WrappedCardSharer
import com.example.data.backup.WrappedCardTheme
import com.example.data.preferences.PinLockoutState
import com.example.data.preferences.PinSecurityHelper
import com.example.data.tmdb.TmdbService
import com.example.model.MediaBucket
import com.example.model.MediaCategory
import com.example.model.MediaItem
import com.example.model.SeasonInfo
import com.example.model.SeasonNote
import com.example.notifications.AirDateReminderScheduler
import com.example.notifications.ReleaseNotificationHelper
import com.example.ui.BackupHistoryFilter
import com.example.ui.CloudBackupUiState
import com.example.ui.CombinedSyncStatus
import com.example.ui.FirestoreSyncStatus
import com.example.ui.VaultSortOption
import com.example.ui.adaptive.DEFAULT_SPLIT_PANE_RATIO
import com.example.ui.adaptive.FoldFeatureSnapshot
import com.example.ui.adaptive.MAX_SPLIT_PANE_RATIO
import com.example.ui.adaptive.MIN_SPLIT_PANE_RATIO
import com.example.ui.adaptive.clampSplitRatio
import com.example.ui.adaptive.computeAdaptiveLayoutSpec
import com.example.ui.adaptive.extractSearchQueryFromDrop
import com.example.ui.components.GoalPaceStatus
import com.example.ui.components.RatingFilter
import com.example.ui.components.ReminderGroup
import com.example.ui.components.ReminderListFilter
import com.example.ui.components.TonightRuntimeFilter
import com.example.ui.components.buildReminderEntries
import com.example.ui.components.computeOtherBucketMatchCounts
import com.example.ui.components.computeViewingHabits
import com.example.ui.components.computeYearlyGoalsProgress
import com.example.ui.components.extractAvailableGenres
import com.example.ui.components.extractAvailableYears
import com.example.ui.components.filterAndSortMediaItems
import com.example.ui.components.filterTonightCandidates
import com.example.ui.components.formatCountdownBadge
import com.example.ui.components.itemMatchesRatingFilter
import com.example.ui.resolveCombinedSyncStatus
import com.example.widget.WidgetSnapshotStore
import com.google.firebase.Timestamp
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.text.SimpleDateFormat
import java.util.Calendar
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

        val artifact = BackupService.serializeSecureBundle(
            bundle = bundle,
            passphrase = "vault-secret-passphrase",
            passphraseHint = "Favorite sci-fi trilogy"
        )
        assertTrue(artifact.encrypted)
        assertEquals(12, artifact.checksumShort.length)
        assertFalse(artifact.jsonText.contains("The Matrix"))

        val withoutPassphrase = BackupService.parseBackup(artifact.jsonText, passphrase = null)
        assertTrue(withoutPassphrase is BackupParseOutcome.RequiresPassphrase)
        val meta = (withoutPassphrase as BackupParseOutcome.RequiresPassphrase).meta
        assertEquals(1, meta.itemCountHint)
        assertEquals(1, meta.playlistCountHint)
        assertEquals("Favorite sci-fi trilogy", meta.passphraseHint)

        // Blank hint should stay null on unhinted backups
        val noHintArtifact = BackupService.serializeSecureBundle(bundle, passphrase = "pw", passphraseHint = "   ")
        val noHintMeta = (BackupService.parseBackup(noHintArtifact.jsonText) as BackupParseOutcome.RequiresPassphrase).meta
        assertNull(noHintMeta.passphraseHint)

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
    fun `Retention pruning, auto-backup encryption gating, and history filters behave correctly`() {
        val snapshots = (1..7).map { i ->
            DriveSnapshotSummary(
                fileId = "file_$i",
                fileName = "watchvault_$i.json",
                modifiedTimeIso = "2026-12-0${i}T12:00:00Z",
                sizeBytes = 1024L * i,
                itemCount = i * 5,
                playlistCount = 1,
                encrypted = i % 2 == 0,
                checksumShort = "abc$i"
            )
        }

        val pruneKeep5 = BackupService.selectSnapshotsToPrune(snapshots, retentionLimit = 5)
        assertEquals(listOf("file_2", "file_1"), pruneKeep5.map { it.fileId })
        assertTrue(BackupService.selectSnapshotsToPrune(snapshots, retentionLimit = 0).isEmpty())
        assertTrue(BackupService.selectSnapshotsToPrune(snapshots, retentionLimit = 10).isEmpty())

        assertFalse(BackupService.canRunUnattendedAutoBackup(false, false, false))
        assertFalse(BackupService.canRunUnattendedAutoBackup(true, true, false))
        assertTrue(BackupService.canRunUnattendedAutoBackup(true, false, false))
        assertTrue(BackupService.canRunUnattendedAutoBackup(true, true, true))

        val uiState = CloudBackupUiState(
            isDriveConnected = true,
            retentionLimit = 5,
            snapshots = snapshots,
            historyFilter = BackupHistoryFilter.ENCRYPTED,
            lastAutoBackupStatus = "Reconnect Google Drive to resume daily Wi-Fi backups."
        )
        assertEquals(3, uiState.filteredSnapshots.size)
        assertEquals(2, uiState.excessSnapshotCount)
        assertEquals(28_672L, uiState.totalSnapshotSizeBytes)
        assertTrue(uiState.needsAttention)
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

    @Test
    fun `resolveCombinedSyncStatus prioritizes syncing, error, offline cache, synced, and firestore only`() {
        val liveFirestore = FirestoreSyncStatus(isLoaded = true, isFromCache = false, hasPendingWrites = false, hasError = false)
        val pendingFirestore = FirestoreSyncStatus(isLoaded = true, isFromCache = false, hasPendingWrites = true, hasError = false)
        val errorFirestore = FirestoreSyncStatus(isLoaded = true, isFromCache = false, hasPendingWrites = false, hasError = true)
        val cachedFirestore = FirestoreSyncStatus(isLoaded = true, isFromCache = true, hasPendingWrites = false, hasError = false)
        val connectedCloud = CloudBackupUiState(isDriveConnected = true)
        val disconnectedCloud = CloudBackupUiState(isDriveConnected = false)
        val attentionCloud = CloudBackupUiState(
            isDriveConnected = true,
            lastAutoBackupStatus = "Reconnect Google Drive to resume daily Wi-Fi backups."
        )

        // SYNCING takes highest priority over disconnected/error states
        assertEquals(
            CombinedSyncStatus.SYNCING,
            resolveCombinedSyncStatus(pendingFirestore, disconnectedCloud).status
        )
        assertEquals(
            CombinedSyncStatus.SYNCING,
            resolveCombinedSyncStatus(errorFirestore, attentionCloud.copy(isUploadingToDrive = true)).status
        )
        assertEquals(
            CombinedSyncStatus.SYNCING,
            resolveCombinedSyncStatus(liveFirestore, connectedCloud.copy(isSyncingDrive = true)).status
        )
        assertEquals(
            CombinedSyncStatus.SYNCING,
            resolveCombinedSyncStatus(liveFirestore, connectedCloud.copy(isPruningSnapshots = true)).status
        )

        // ERROR overrides offline cache and normal connected states
        assertEquals(
            CombinedSyncStatus.ERROR,
            resolveCombinedSyncStatus(errorFirestore, connectedCloud).status
        )
        assertEquals(
            CombinedSyncStatus.ERROR,
            resolveCombinedSyncStatus(cachedFirestore, attentionCloud).status
        )

        // OFFLINE_CACHED when loaded from cache without errors/syncing
        assertEquals(
            CombinedSyncStatus.OFFLINE_CACHED,
            resolveCombinedSyncStatus(cachedFirestore, connectedCloud).status
        )

        // SYNCED when live and Drive connected
        assertEquals(
            CombinedSyncStatus.SYNCED,
            resolveCombinedSyncStatus(liveFirestore, connectedCloud).status
        )

        // FIRESTORE_ONLY when live and Drive disconnected
        assertEquals(
            CombinedSyncStatus.FIRESTORE_ONLY,
            resolveCombinedSyncStatus(liveFirestore, disconnectedCloud).status
        )
    }

    @Test
    fun `AirDateReminderScheduler dual-alert timing computes eve and air-day windows accurately`() {
        assertEquals("2026-12-24", AirDateReminderScheduler.dayBeforeIso("2026-12-25"))
        assertEquals("2026-12-31", AirDateReminderScheduler.dayBeforeIso("2027-01-01"))
        assertNull(AirDateReminderScheduler.dayBeforeIso("invalid"))

        assertNotEquals(
            AirDateReminderScheduler.uniqueWorkName("tv_1", AirDateReminderScheduler.ReminderStage.AIR_DAY),
            AirDateReminderScheduler.uniqueWorkName("tv_1", AirDateReminderScheduler.ReminderStage.DAY_BEFORE)
        )

        val nowCal = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 22, 10, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val todayIso = "2026-12-22"

        // Future air date (Dec 25) -> both AIR_DAY and DAY_BEFORE return positive delays, eve < air day
        val eveDelay = AirDateReminderScheduler.computeStageTriggerDelayMillis(
            airDateIso = "2026-12-25",
            todayIso = todayIso,
            nowMillis = nowCal.timeInMillis,
            hour = 9,
            minute = 0,
            stage = AirDateReminderScheduler.ReminderStage.DAY_BEFORE,
            triggerIfDueOrPast = false
        )
        val airDelay = AirDateReminderScheduler.computeStageTriggerDelayMillis(
            airDateIso = "2026-12-25",
            todayIso = todayIso,
            nowMillis = nowCal.timeInMillis,
            hour = 9,
            minute = 0,
            stage = AirDateReminderScheduler.ReminderStage.AIR_DAY,
            triggerIfDueOrPast = false
        )
        assertNotNull(eveDelay)
        assertNotNull(airDelay)
        assertTrue(eveDelay!! > 0L)
        assertTrue(airDelay!! > eveDelay)

        // Airing today after reminder hour -> eve is skipped, air day fires immediately (0L)
        val todayEve = AirDateReminderScheduler.computeStageTriggerDelayMillis(
            airDateIso = todayIso,
            todayIso = todayIso,
            nowMillis = nowCal.timeInMillis,
            hour = 9,
            minute = 0,
            stage = AirDateReminderScheduler.ReminderStage.DAY_BEFORE,
            triggerIfDueOrPast = true
        )
        val todayAir = AirDateReminderScheduler.computeStageTriggerDelayMillis(
            airDateIso = todayIso,
            todayIso = todayIso,
            nowMillis = nowCal.timeInMillis,
            hour = 9,
            minute = 0,
            stage = AirDateReminderScheduler.ReminderStage.AIR_DAY,
            triggerIfDueOrPast = true
        )
        assertNull(todayEve)
        assertEquals(0L, todayAir)

        // Past air date during passive reconciliation -> both null
        assertNull(
            AirDateReminderScheduler.computeStageTriggerDelayMillis(
                airDateIso = "2026-12-10",
                todayIso = todayIso,
                nowMillis = nowCal.timeInMillis,
                hour = 9,
                minute = 0,
                stage = AirDateReminderScheduler.ReminderStage.AIR_DAY,
                triggerIfDueOrPast = false
            )
        )
        assertNull(
            AirDateReminderScheduler.computeStageTriggerDelayMillis(
                airDateIso = "2026-12-10",
                todayIso = todayIso,
                nowMillis = nowCal.timeInMillis,
                hour = 9,
                minute = 0,
                stage = AirDateReminderScheduler.ReminderStage.DAY_BEFORE,
                triggerIfDueOrPast = false
            )
        )
    }

    @Test
    fun `buildReminderEntries groups chronologically and filters armed, upcoming, and TBA`() {
        val today = "2026-12-22"
        val waiting = listOf(
            MediaItem(id = "due", title = "Due Today Show", nextReleaseDate = "2026-12-22", airDateReminderEnabled = true),
            MediaItem(id = "week", title = "This Week Show", nextReleaseDate = "2026-12-26", airDateReminderEnabled = false),
            MediaItem(id = "month", title = "This Month Movie", nextReleaseDate = "2027-01-10", airDateReminderEnabled = true),
            MediaItem(id = "later", title = "Later Show", nextReleaseDate = "2027-04-01", airDateReminderEnabled = false),
            MediaItem(id = "tba", title = "Mystery TBA", nextReleaseDate = null, airDateReminderEnabled = true)
        )
        val returning = listOf(
            MediaItem(id = "ret", title = "Returning Watching", nextReleaseDate = "2026-12-23", airDateReminderEnabled = false)
        )

        val all = buildReminderEntries(waiting, returning, todayIso = today, filter = ReminderListFilter.ALL)
        assertEquals(6, all.size)
        assertEquals(ReminderGroup.TODAY_OR_DUE, all.first { it.item.id == "due" }.group)
        assertEquals(ReminderGroup.THIS_WEEK, all.first { it.item.id == "ret" }.group)
        assertTrue(all.first { it.item.id == "ret" }.isReturningWatching)
        assertFalse(all.first { it.item.id == "due" }.isReturningWatching)
        assertEquals(ReminderGroup.THIS_MONTH, all.first { it.item.id == "month" }.group)
        assertEquals(ReminderGroup.LATER, all.first { it.item.id == "later" }.group)
        assertEquals(ReminderGroup.TBA, all.first { it.item.id == "tba" }.group)

        assertEquals(3, buildReminderEntries(waiting, returning, today, ReminderListFilter.ARMED).size)
        assertEquals(5, buildReminderEntries(waiting, returning, today, ReminderListFilter.UPCOMING).size)
        assertEquals(1, buildReminderEntries(waiting, returning, today, ReminderListFilter.TBA).size)

        assertEquals("Today", formatCountdownBadge(0, "2026-12-22"))
        assertEquals("Tomorrow", formatCountdownBadge(1, "2026-12-23"))
        assertEquals("In 4d", formatCountdownBadge(4, "2026-12-26"))
        assertEquals("2d ago", formatCountdownBadge(-2, "2026-12-20"))
        assertEquals("TBA", formatCountdownBadge(null, null))
    }

    @Test
    fun `computeViewingHabits aggregates rolling 12-month counts, hours, peak month, streak, and top genre`() {
        val nowCal = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 22, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val decTs = Timestamp(Calendar.getInstance().apply { set(2026, Calendar.DECEMBER, 10, 12, 0, 0) }.time)
        val novTs = Timestamp(Calendar.getInstance().apply { set(2026, Calendar.NOVEMBER, 15, 12, 0, 0) }.time)
        val oldTs = Timestamp(Calendar.getInstance().apply { set(2024, Calendar.JANUARY, 5, 12, 0, 0) }.time)

        val watchedItems = listOf(
            MediaItem(
                id = "m1",
                title = "Movie One",
                mediaType = "movie",
                bucket = MediaBucket.WATCHED.value,
                genres = listOf("Sci-Fi", "Drama"),
                runtimeMinutes = 120,
                completedAt = decTs
            ),
            MediaItem(
                id = "m2",
                title = "Movie Two",
                mediaType = "movie",
                bucket = MediaBucket.WATCHED.value,
                genres = listOf("Sci-Fi"),
                runtimeMinutes = 90,
                completedAt = novTs
            ),
            MediaItem(
                id = "tv1",
                title = "Series One",
                mediaType = "tv",
                bucket = MediaBucket.WATCHED.value,
                genres = listOf("Drama", "Sci-Fi"),
                runtimeMinutes = 60,
                watchedEpisodes = listOf("1:1", "1:2", "1:3"),
                completedAt = novTs
            ),
            MediaItem(
                id = "m_old",
                title = "Old Movie",
                mediaType = "movie",
                bucket = MediaBucket.WATCHED.value,
                genres = listOf("Comedy"),
                runtimeMinutes = 100,
                completedAt = oldTs
            )
        )
        val allItems = watchedItems + MediaItem(
            id = "u1",
            title = "Up Next Show",
            mediaType = "tv",
            bucket = MediaBucket.UP_NEXT.value
        )

        val habits = computeViewingHabits(allItems = allItems, scopedItems = watchedItems, nowMillis = nowCal.timeInMillis)
        assertEquals(12, habits.monthlyPoints.size)
        assertEquals("2026-12", habits.monthlyPoints.last().monthKey)
        assertTrue(habits.monthlyPoints.last().isCurrentMonth)

        val dec = habits.monthlyPoints.first { it.monthKey == "2026-12" }
        assertEquals(1, dec.movieCount)
        assertEquals(0, dec.tvCount)
        assertEquals(120, dec.watchMinutes)

        val nov = habits.monthlyPoints.first { it.monthKey == "2026-11" }
        assertEquals(1, nov.movieCount)
        assertEquals(1, nov.tvCount)
        assertEquals(2, nov.totalTitles)
        assertEquals(270, nov.watchMinutes) // 90m movie + 3 * 60m episodes

        assertEquals("Nov 2026", habits.peakMonthLabel)
        assertEquals(2, habits.peakMonthTitles)
        assertEquals("Sci-Fi", habits.topGenre)
        assertEquals(80, habits.completionRatePercent) // 4/5 watched
        assertEquals(2, habits.activeStreakMonths) // Nov + Dec
        assertEquals(2, habits.monthsWithActivity)
    }

    @Test
    fun `WrappedAnalytics resolves auto-popup, personas, binge comparisons, streak, and YoY deltas`() {
        val ts2026Jan = Timestamp(Calendar.getInstance().apply { set(2026, Calendar.JANUARY, 12, 12, 0, 0) }.time)
        val ts2026Feb = Timestamp(Calendar.getInstance().apply { set(2026, Calendar.FEBRUARY, 18, 12, 0, 0) }.time)
        val ts2026Mar = Timestamp(Calendar.getInstance().apply { set(2026, Calendar.MARCH, 9, 12, 0, 0) }.time)
        val ts2026Mar2 = Timestamp(Calendar.getInstance().apply { set(2026, Calendar.MARCH, 22, 12, 0, 0) }.time)
        val ts2025Jun = Timestamp(Calendar.getInstance().apply { set(2025, Calendar.JUNE, 15, 12, 0, 0) }.time)

        val items = listOf(
            MediaItem(
                id = "y26_1",
                title = "Dune Odyssey",
                mediaType = "movie",
                bucket = MediaBucket.WATCHED.value,
                genres = listOf("Sci-Fi"),
                runtimeMinutes = 160,
                personalRating = 5,
                rewatchCount = 1,
                completedAt = ts2026Jan
            ),
            MediaItem(
                id = "y26_2",
                title = "Stellar Drift",
                mediaType = "movie",
                bucket = MediaBucket.WATCHED.value,
                genres = listOf("Sci-Fi"),
                runtimeMinutes = 140,
                personalRating = 4,
                completedAt = ts2026Feb
            ),
            MediaItem(
                id = "y26_3",
                title = "Orbit Nine",
                mediaType = "tv",
                bucket = MediaBucket.WATCHED.value,
                genres = listOf("Sci-Fi", "Drama"),
                runtimeMinutes = 50,
                watchedEpisodes = listOf("1:1", "1:2", "1:3", "1:4"),
                personalRating = 5,
                completedAt = ts2026Mar
            ),
            MediaItem(
                id = "y26_4",
                title = "Final Frontier",
                mediaType = "movie",
                bucket = MediaBucket.WATCHED.value,
                genres = listOf("Sci-Fi"),
                runtimeMinutes = 120,
                personalRating = 4,
                completedAt = ts2026Mar2
            ),
            MediaItem(
                id = "y25_1",
                title = "Old Classic",
                mediaType = "movie",
                bucket = MediaBucket.WATCHED.value,
                genres = listOf("Drama"),
                runtimeMinutes = 100,
                completedAt = ts2025Jun
            )
        )

        // Auto-reveal triggers in December (current year) and January (prior year) when unseen & active
        val decCal = Calendar.getInstance().apply { set(2026, Calendar.DECEMBER, 20) }
        val janCal = Calendar.getInstance().apply { set(2027, Calendar.JANUARY, 5) }
        val juneCal = Calendar.getInstance().apply { set(2026, Calendar.JUNE, 15) }

        assertEquals(2026, WrappedAnalytics.resolveAutoWrappedYear(items, decCal, lastSeenWrappedYear = 2025))
        assertNull(WrappedAnalytics.resolveAutoWrappedYear(items, decCal, lastSeenWrappedYear = 2026))
        assertEquals(2026, WrappedAnalytics.resolveAutoWrappedYear(items, janCal, lastSeenWrappedYear = 0))
        assertNull(WrappedAnalytics.resolveAutoWrappedYear(items, juneCal, lastSeenWrappedYear = 0))

        // Rich report & YoY comparison
        val report = WrappedAnalytics.buildRichReportForYear(items, 2026)
        assertEquals(4, report.summary.titlesCount)
        assertEquals(3, report.longestStreakMonths) // Jan -> Feb -> Mar
        assertEquals("March 2026", report.peakMonthLabel)
        assertEquals(2, report.peakMonthTitles)
        assertEquals("Sci-Fi", report.topGenresFive.first().first)
        assertEquals("Prestige Curator", report.persona.title) // avg rating 4.5 across 4 rated picks
        assertTrue(report.bingeComparisons.isNotEmpty())
        assertEquals(2025, report.yoyDelta?.priorYear)
        assertEquals(3, report.yoyDelta?.titlesDelta) // 4 vs 1
        assertTrue((report.yoyDelta?.hoursDeltaPercent ?: 0) > 0)

        // Inaugural year (2025) has null YoY delta
        val report2025 = WrappedAnalytics.buildRichReportForYear(items, 2025)
        assertNull(report2025.yoyDelta)

        // Share text includes persona, peak month, streak, and YoY summary
        val shareText = WrappedCardSharer.buildShareText(report.summary, report)
        assertTrue(shareText.contains("Prestige Curator"))
        assertTrue(shareText.contains("March 2026"))
        assertTrue(shareText.contains("vs 2025"))

        // Theme lookup fallback
        assertEquals(WrappedCardTheme.SOLAR_GOLD, WrappedCardTheme.fromKey("solar_gold"))
        assertEquals(WrappedCardTheme.MIDNIGHT_CINEMA, WrappedCardTheme.fromKey("unknown"))
    }

    @Test
    fun `WidgetSnapshotStore extracts sorted upcoming air dates and excludes past or watched titles`() {
        val today = "2026-12-22"
        val items = listOf(
            MediaItem(
                id = "past",
                title = "Past Release",
                mediaType = "tv",
                bucket = MediaBucket.WAITING.value,
                nextReleaseDate = "2026-12-20",
                airDateReminderEnabled = true
            ),
            MediaItem(
                id = "watched",
                title = "Watched Show",
                mediaType = "tv",
                bucket = MediaBucket.WATCHED.value,
                nextReleaseDate = "2026-12-22",
                airDateReminderEnabled = true
            ),
            MediaItem(
                id = "ended_watching",
                title = "Ended Show",
                mediaType = "tv",
                bucket = MediaBucket.WATCHING.value,
                seriesStatus = "Ended",
                nextReleaseDate = "2026-12-23"
            ),
            MediaItem(
                id = "today_unarmed",
                title = "Beta Today",
                mediaType = "tv",
                bucket = MediaBucket.WAITING.value,
                nextReleaseDate = "2026-12-22",
                airDateReminderEnabled = false
            ),
            MediaItem(
                id = "today_armed",
                title = "Zeta Today",
                mediaType = "tv",
                bucket = MediaBucket.WAITING.value,
                nextReleaseDate = "2026-12-22",
                airDateReminderEnabled = true
            ),
            MediaItem(
                id = "tomorrow_returning",
                title = "Tomorrow Returning",
                mediaType = "tv",
                bucket = MediaBucket.WATCHING.value,
                seriesStatus = "Returning Series",
                nextReleaseDate = "2026-12-23",
                airDateReminderEnabled = true
            ),
            MediaItem(
                id = "later_show",
                title = "Later Show",
                mediaType = "tv",
                bucket = MediaBucket.WAITING.value,
                nextReleaseDate = "2026-12-28",
                airDateReminderEnabled = false
            )
        )

        val upcoming = WidgetSnapshotStore.extractUpcomingReleasesForWidget(
            items = items,
            todayIso = today,
            maxCount = 3
        )

        assertEquals(3, upcoming.size)
        assertEquals("today_armed", upcoming[0].id)
        assertTrue(upcoming[0].isArmed)
        assertEquals("Today", upcoming[0].countdownLabel)

        assertEquals("today_unarmed", upcoming[1].id)
        assertFalse(upcoming[1].isArmed)

        assertEquals("tomorrow_returning", upcoming[2].id)
        assertEquals("Tomorrow", upcoming[2].countdownLabel)

        // Check days-ahead formatting when maxCount allows the 4th item
        val allUpcoming = WidgetSnapshotStore.extractUpcomingReleasesForWidget(
            items = items,
            todayIso = today,
            maxCount = 5
        )
        assertEquals(4, allUpcoming.size)
        assertEquals("In 6d", allUpcoming[3].countdownLabel)
    }

    @Test
    fun `filterTonightCandidates applies runtime fallbacks and category filters accurately`() {
        val items = listOf(
            MediaItem(
                id = "anime_default",
                title = "Anime Ep",
                mediaType = "tv",
                category = MediaCategory.ANIMATION.value,
                runtimeMinutes = 0
            ),
            MediaItem(
                id = "tv_default",
                title = "Drama Ep",
                mediaType = "tv",
                category = MediaCategory.TV_SHOW.value,
                runtimeMinutes = 0
            ),
            MediaItem(
                id = "movie_default",
                title = "Standard Movie",
                mediaType = "movie",
                category = MediaCategory.MOVIE.value,
                runtimeMinutes = 0
            ),
            MediaItem(
                id = "movie_long",
                title = "Epic Movie",
                mediaType = "movie",
                category = MediaCategory.MOVIE.value,
                runtimeMinutes = 165
            ),
            MediaItem(
                id = "tv_long_ep",
                title = "Prestige Hour",
                mediaType = "tv",
                category = MediaCategory.TV_SHOW.value,
                runtimeMinutes = 65
            )
        )

        assertEquals(5, filterTonightCandidates(items, TonightRuntimeFilter.ANY, null).size)

        val quick = filterTonightCandidates(items, TonightRuntimeFilter.QUICK_EP, null).map { it.id }
        assertEquals(listOf("anime_default", "tv_default"), quick)

        val under2h = filterTonightCandidates(items, TonightRuntimeFilter.UNDER_2H, null).map { it.id }
        assertEquals(listOf("anime_default", "tv_default", "movie_default", "tv_long_ep"), under2h)

        val movieNight = filterTonightCandidates(items, TonightRuntimeFilter.MOVIE_NIGHT, null).map { it.id }
        assertEquals(listOf("movie_default", "movie_long"), movieNight)

        val animeOnly = filterTonightCandidates(items, TonightRuntimeFilter.QUICK_EP, MediaCategory.ANIMATION).map { it.id }
        assertEquals(listOf("anime_default"), animeOnly)

        val emptyCombo = filterTonightCandidates(items, TonightRuntimeFilter.MOVIE_NIGHT, MediaCategory.ANIMATION)
        assertTrue(emptyCombo.isEmpty())
    }

    @Test
    fun `TmdbService normalizeProxyBaseUrl enforces HTTPS and rejects unsafe URLs`() {
        assertEquals(
            "https://proxy.example.com/3/",
            TmdbService.normalizeProxyBaseUrl("https://proxy.example.com/3")
        )
        assertEquals(
            "https://proxy.example.com/tmdb/3/",
            TmdbService.normalizeProxyBaseUrl("  https://proxy.example.com/tmdb/3/  ")
        )
        assertNull(TmdbService.normalizeProxyBaseUrl(""))
        assertNull(TmdbService.normalizeProxyBaseUrl("   "))
        assertNull(TmdbService.normalizeProxyBaseUrl("http://proxy.example.com/3/"))
        assertNull(TmdbService.normalizeProxyBaseUrl("https://user:pass@proxy.example.com/3/"))
        assertNull(TmdbService.normalizeProxyBaseUrl("https://proxy.example.com/3/?api_key=leak"))
        assertNull(TmdbService.normalizeProxyBaseUrl("https://proxy.example.com/3/#frag"))
        assertNull(TmdbService.normalizeProxyBaseUrl("not-a-url"))
    }

    @Test
    fun `TmdbService redactApiKeyInLog hides api_key values and keeps other params`() {
        assertEquals(
            "--> GET https://api.themoviedb.org/3/search/multi?query=dune&api_key=REDACTED",
            TmdbService.redactApiKeyInLog(
                "--> GET https://api.themoviedb.org/3/search/multi?query=dune&api_key=secret123"
            )
        )
        assertEquals(
            "--> GET https://api.themoviedb.org/3/tv/1396?api_key=REDACTED&language=en-US",
            TmdbService.redactApiKeyInLog(
                "--> GET https://api.themoviedb.org/3/tv/1396?api_key=abc987&language=en-US"
            )
        )
        assertEquals(
            "--> GET https://proxy.example.com/3/trending/all/week?page=2",
            TmdbService.redactApiKeyInLog(
                "--> GET https://proxy.example.com/3/trending/all/week?page=2"
            )
        )
    }

    @Test
    fun `PinSecurityHelper hashes with unique salts and verifies accurately`() {
        val recordA = PinSecurityHelper.hashPin("7412", iterations = 1_000)
        val recordB = PinSecurityHelper.hashPin("7412", iterations = 1_000)

        assertNotEquals(recordA.saltBase64, recordB.saltBase64)
        assertNotEquals(recordA.hashBase64, recordB.hashBase64)
        assertTrue(PinSecurityHelper.verifyPin("7412", recordA))
        assertTrue(PinSecurityHelper.verifyPin("7412", recordB))
        assertFalse(PinSecurityHelper.verifyPin("7413", recordA))
        assertFalse(PinSecurityHelper.verifyPin("123", recordA))
        assertFalse(PinSecurityHelper.verifyPin("abcd", recordA))
    }

    @Test
    fun `PinSecurityHelper enforces scaling cooldown after 5 wrong attempts up to 15 minutes`() {
        val baseNow = 1_000_000L
        var state = PinLockoutState()

        // Attempts 1..4 increment without triggering lockout
        for (attempt in 1..4) {
            state = PinSecurityHelper.computeFailedAttemptState(state, baseNow)
            assertEquals(attempt, state.failedAttempts)
            assertEquals(0, state.lockoutTier)
            assertFalse(state.isLockedOut(baseNow))
        }

        // 5th attempt triggers tier 1 (30s) lockout and resets counter
        state = PinSecurityHelper.computeFailedAttemptState(state, baseNow)
        assertEquals(0, state.failedAttempts)
        assertEquals(1, state.lockoutTier)
        assertEquals(baseNow + 30_000L, state.lockoutUntilMillis)
        assertTrue(state.isLockedOut(baseNow))
        assertEquals(30, state.remainingCooldownSeconds(baseNow))

        // Verify scaling schedule for subsequent tiers
        assertEquals(30_000L, PinSecurityHelper.lockoutDurationForTier(1))
        assertEquals(60_000L, PinSecurityHelper.lockoutDurationForTier(2))
        assertEquals(120_000L, PinSecurityHelper.lockoutDurationForTier(3))
        assertEquals(300_000L, PinSecurityHelper.lockoutDurationForTier(4))
        assertEquals(900_000L, PinSecurityHelper.lockoutDurationForTier(5))
        assertEquals(900_000L, PinSecurityHelper.lockoutDurationForTier(9))
    }

    @Test
    fun `PinSecurityHelper shouldRelockAfterBackground honors enablement, PIN presence, and 5-minute window`() {
        val leftAt = 50_000L
        val timeout = PinSecurityHelper.BACKGROUND_RELOCK_TIMEOUT_MILLIS
        assertEquals(300_000L, timeout)

        assertFalse(PinSecurityHelper.shouldRelockAfterBackground(false, true, leftAt, leftAt + timeout + 1))
        assertFalse(PinSecurityHelper.shouldRelockAfterBackground(true, false, leftAt, leftAt + timeout + 1))
        assertFalse(PinSecurityHelper.shouldRelockAfterBackground(true, true, null, leftAt + timeout + 1))
        assertFalse(PinSecurityHelper.shouldRelockAfterBackground(true, true, leftAt, leftAt + timeout - 1))
        assertTrue(PinSecurityHelper.shouldRelockAfterBackground(true, true, leftAt, leftAt + timeout))
        assertTrue(PinSecurityHelper.shouldRelockAfterBackground(true, true, leftAt, leftAt + timeout + 60_000L))
    }

    @Test
    fun `computeOtherBucketMatchCounts returns canonical order and respects active filters`() {
        val items = listOf(
            MediaItem(
                id = "1",
                title = "Dune",
                category = MediaCategory.MOVIE.value,
                bucket = MediaBucket.WATCHING.value,
                sourceTag = "Netflix",
                playlists = listOf("Sci-Fi")
            ),
            MediaItem(
                id = "2",
                title = "Dune: Part Two",
                category = MediaCategory.MOVIE.value,
                bucket = MediaBucket.WATCHED.value,
                sourceTag = "Max",
                playlists = listOf("Sci-Fi")
            ),
            MediaItem(
                id = "3",
                title = "Dune: Prophecy",
                category = MediaCategory.TV_SHOW.value,
                bucket = MediaBucket.WAITING.value,
                sourceTag = "Max",
                playlists = listOf("Sci-Fi")
            ),
            MediaItem(
                id = "4",
                title = "Dune Messiah",
                category = MediaCategory.MOVIE.value,
                bucket = MediaBucket.UP_NEXT.value,
                sourceTag = "Max",
                playlists = listOf("Favorites")
            ),
            MediaItem(
                id = "5",
                title = "Dune Retrospective",
                category = MediaCategory.MOVIE.value,
                bucket = MediaBucket.WATCHED.value,
                sourceTag = "Netflix",
                playlists = listOf("Sci-Fi")
            )
        )

        // Blank query produces no quick jump chips
        assertTrue(
            computeOtherBucketMatchCounts(
                allItems = items,
                currentBucket = MediaBucket.WATCHING,
                searchQuery = "   ",
                selectedCategory = null,
                selectedSourceTag = null,
                selectedPlaylist = null
            ).isEmpty()
        )

        // Query matches all other buckets in canonical order excluding currentBucket
        val allOtherMatches = computeOtherBucketMatchCounts(
            allItems = items,
            currentBucket = MediaBucket.WATCHING,
            searchQuery = "dune",
            selectedCategory = null,
            selectedSourceTag = null,
            selectedPlaylist = null
        )
        assertEquals(
            listOf(
                MediaBucket.WAITING to 1,
                MediaBucket.UP_NEXT to 1,
                MediaBucket.WATCHED to 2
            ),
            allOtherMatches
        )

        // Respects category, source tag, and playlist filters
        val filteredMatches = computeOtherBucketMatchCounts(
            allItems = items,
            currentBucket = MediaBucket.WATCHING,
            searchQuery = "dune",
            selectedCategory = MediaCategory.MOVIE,
            selectedSourceTag = "Max",
            selectedPlaylist = "Sci-Fi"
        )
        assertEquals(
            listOf(MediaBucket.WATCHED to 1),
            filteredMatches
        )
    }

    @Test
    fun `MediaItem toRestoreMap preserves timestamps for watched and strips them for active buckets`() {
        val originalCreatedAt = Timestamp(1_700_000_000L, 0)
        val originalCompletedAt = Timestamp(1_710_000_000L, 0)

        val watchedItem = MediaItem(
            id = "w1",
            title = "Severance",
            bucket = MediaBucket.WATCHED.value,
            watchedOrder = 42,
            createdAt = originalCreatedAt,
            completedAt = originalCompletedAt
        )
        val watchedMap = watchedItem.toRestoreMap("uid_123")
        assertEquals(originalCreatedAt, watchedMap["createdAt"])
        assertEquals(originalCompletedAt, watchedMap["completedAt"])
        assertEquals(42, watchedMap["watchedOrder"])

        val watchingItem = MediaItem(
            id = "a1",
            title = "Andor",
            bucket = MediaBucket.WATCHING.value,
            watchedOrder = 99,
            createdAt = originalCreatedAt,
            completedAt = originalCompletedAt
        )
        val watchingMap = watchingItem.toRestoreMap("uid_123")
        assertEquals(originalCreatedAt, watchingMap["createdAt"])
        assertNull(watchingMap["completedAt"])
        assertNull(watchingMap["watchedOrder"])

        val waitingMap = watchingItem.copy(bucket = MediaBucket.WAITING.value).toRestoreMap("uid_123")
        assertEquals(originalCreatedAt, waitingMap["createdAt"])
        assertNull(waitingMap["completedAt"])
        assertNull(waitingMap["watchedOrder"])

        val upNextMap = watchingItem.copy(bucket = MediaBucket.UP_NEXT.value).toRestoreMap("uid_123")
        assertEquals(originalCreatedAt, upNextMap["createdAt"])
        assertNull(upNextMap["completedAt"])
        assertNull(upNextMap["watchedOrder"])
    }

    @Test
    fun `genre rating and year filters narrow vault items and respect watched year vs release year`() {
        val ts2026 = Timestamp(Calendar.getInstance().apply { set(2026, Calendar.MAY, 10, 12, 0, 0) }.time)
        val ts2025 = Timestamp(Calendar.getInstance().apply { set(2025, Calendar.OCTOBER, 4, 12, 0, 0) }.time)

        val watchedOldFilm = MediaItem(
            id = "w_old_film",
            title = "Blade Runner",
            bucket = MediaBucket.WATCHED.value,
            mediaType = "movie",
            genres = listOf("Sci-Fi", "Thriller"),
            personalRating = 5,
            releaseYear = "1982",
            completedAt = ts2026
        )
        val watchedDrama = MediaItem(
            id = "w_drama",
            title = "Past Lives",
            bucket = MediaBucket.WATCHED.value,
            mediaType = "movie",
            genres = listOf("drama", "Romance"),
            personalRating = 4,
            releaseYear = "2023",
            completedAt = ts2025
        )
        val watchingUnrated = MediaItem(
            id = "cur_unrated",
            title = "Andor",
            bucket = MediaBucket.WATCHING.value,
            mediaType = "tv",
            genres = listOf("Sci-Fi", "Drama"),
            personalRating = 0,
            releaseYear = "2022"
        )
        val watchedMid = MediaItem(
            id = "w_mid",
            title = "Arrival",
            bucket = MediaBucket.WATCHED.value,
            mediaType = "movie",
            genres = listOf("Sci-Fi"),
            personalRating = 3,
            releaseYear = "2016",
            completedAt = ts2026
        )

        val allItems = listOf(watchedOldFilm, watchedDrama, watchingUnrated, watchedMid)

        // Genre extraction deduplicates case-insensitively and sorts alphabetically
        val genres = extractAvailableGenres(allItems)
        assertEquals(listOf("drama", "Romance", "Sci-Fi", "Thriller"), genres)

        // Year extraction uses completedAt year for WATCHED, releaseYear for non-WATCHED
        assertEquals(listOf("2026", "2025"), extractAvailableYears(listOf(watchedOldFilm, watchedDrama, watchedMid), MediaBucket.WATCHED))
        assertEquals(listOf("2022"), extractAvailableYears(listOf(watchingUnrated), MediaBucket.WATCHING))

        // Rating filter predicates
        assertTrue(itemMatchesRatingFilter(watchedOldFilm, RatingFilter.FIVE_STARS))
        assertFalse(itemMatchesRatingFilter(watchedDrama, RatingFilter.FIVE_STARS))
        assertTrue(itemMatchesRatingFilter(watchedDrama, RatingFilter.FOUR_PLUS))
        assertTrue(itemMatchesRatingFilter(watchedMid, RatingFilter.THREE_PLUS))
        assertFalse(itemMatchesRatingFilter(watchedMid, RatingFilter.FOUR_PLUS))
        assertTrue(itemMatchesRatingFilter(watchingUnrated, RatingFilter.UNRATED))
        assertFalse(itemMatchesRatingFilter(watchedMid, RatingFilter.UNRATED))

        // Combined genre + rating + watched year filter
        val narrowed = filterAndSortMediaItems(
            items = listOf(watchedOldFilm, watchedDrama, watchedMid),
            bucket = MediaBucket.WATCHED,
            selectedCategory = null,
            selectedSourceTag = null,
            searchQuery = "",
            sortOption = VaultSortOption.DEFAULT,
            selectedGenre = "sci-fi",
            selectedRatingFilter = RatingFilter.FOUR_PLUS,
            selectedYear = "2026"
        )
        assertEquals(listOf("w_old_film"), narrowed.map { it.id })

        // Quick-jump counts honor extra filters
        val quickJumps = computeOtherBucketMatchCounts(
            allItems = allItems,
            currentBucket = MediaBucket.WATCHING,
            searchQuery = "a",
            selectedCategory = null,
            selectedSourceTag = null,
            selectedPlaylist = null,
            selectedGenre = "Sci-Fi",
            selectedRatingFilter = RatingFilter.FIVE_STARS,
            selectedYear = "2026"
        )
        assertEquals(listOf(MediaBucket.WATCHED to 1), quickJumps)
    }

    @Test
    fun `computeYearlyGoalsProgress tracks movies and series separately with accurate pace statuses`() {
        val ts2026 = Timestamp(Calendar.getInstance().apply { set(2026, Calendar.MARCH, 15, 12, 0, 0) }.time)
        val ts2025 = Timestamp(Calendar.getInstance().apply { set(2025, Calendar.DECEMBER, 1, 12, 0, 0) }.time)
        val midYearCal = Calendar.getInstance().apply { set(2026, Calendar.JULY, 2, 12, 0, 0) } // ~50% of 2026

        val items = buildList {
            repeat(5) { idx ->
                add(
                    MediaItem(
                        id = "m_2026_$idx",
                        title = "Movie $idx",
                        mediaType = "movie",
                        bucket = MediaBucket.WATCHED.value,
                        completedAt = ts2026
                    )
                )
            }
            repeat(10) { idx ->
                add(
                    MediaItem(
                        id = "tv_2026_$idx",
                        title = "Show $idx",
                        mediaType = "tv",
                        bucket = MediaBucket.WATCHED.value,
                        completedAt = ts2026
                    )
                )
            }
            // Ignored: wrong year and non-WATCHED
            add(MediaItem(id = "m_2025", title = "Old Movie", mediaType = "movie", bucket = MediaBucket.WATCHED.value, completedAt = ts2025))
            add(MediaItem(id = "m_watching", title = "Active Movie", mediaType = "movie", bucket = MediaBucket.WATCHING.value, completedAt = ts2026))
        }

        // Movies 5/10 at mid-year -> ON_TRACK; Series 10/10 -> COMPLETE
        val onTrack = computeYearlyGoalsProgress(items, year = 2026, movieGoal = 10, seriesGoal = 10, todayCalendar = midYearCal)
        assertTrue(onTrack.hasAnyGoal)
        assertEquals(5, onTrack.movies.completed)
        assertEquals(50, onTrack.movies.percent)
        assertEquals(GoalPaceStatus.ON_TRACK, onTrack.movies.paceStatus)
        assertEquals(10, onTrack.series.completed)
        assertEquals(GoalPaceStatus.COMPLETE, onTrack.series.paceStatus)

        // Movies 5/6 -> 83% at mid-year -> AHEAD; Series target 0 -> null paceStatus
        val ahead = computeYearlyGoalsProgress(items, year = 2026, movieGoal = 6, seriesGoal = 0, todayCalendar = midYearCal)
        assertEquals(GoalPaceStatus.AHEAD, ahead.movies.paceStatus)
        assertNull(ahead.series.paceStatus)
        assertEquals(0, ahead.series.target)

        // Movies 5/20 -> 25% at mid-year -> BEHIND
        val behind = computeYearlyGoalsProgress(items, year = 2026, movieGoal = 20, seriesGoal = 0, todayCalendar = midYearCal)
        assertEquals(GoalPaceStatus.BEHIND, behind.movies.paceStatus)

        // Both targets 0 -> hasAnyGoal = false
        val empty = computeYearlyGoalsProgress(items, year = 2026, movieGoal = 0, seriesGoal = 0, todayCalendar = midYearCal)
        assertFalse(empty.hasAnyGoal)
    }

    @Test
    fun `TitleCardSharer buildShareText formats metadata quote progress and TMDB link`() {
        val watchingShow = MediaItem(
            id = "tv_1",
            tmdbId = 95396L,
            title = "Severance",
            releaseYear = "2022",
            mediaType = "tv",
            category = MediaCategory.TV_SHOW.value,
            bucket = MediaBucket.WATCHING.value,
            personalRating = 5,
            genres = listOf("Drama", "Mystery", "Sci-Fi"),
            currentSeason = 2,
            currentEpisode = 4,
            seasonsMap = listOf(
                SeasonInfo(seasonNumber = 1, episodeCount = 9),
                SeasonInfo(seasonNumber = 2, episodeCount = 10)
            ),
            memoryNote = "Right after the ORTBO cliffhanger"
        )

        val showText = TitleCardSharer.buildShareText(watchingShow, tmdbRating = 8.7)
        assertTrue(showText.contains("Severance (2022)"))
        assertTrue(showText.contains("TV Show • Watching • ★ 5/5 • TMDB 8.7"))
        assertTrue(showText.contains("Progress: ${watchingShow.progressSummary()}"))
        assertTrue(showText.contains("Genres: Drama, Mystery, Sci-Fi"))
        assertTrue(showText.contains("\"Right after the ORTBO cliffhanger\""))
        assertTrue(showText.contains("https://www.themoviedb.org/tv/95396"))
        assertTrue(showText.contains("Tracked with WatchVault"))

        val reviewedMovie = MediaItem(
            id = "mv_1",
            tmdbId = 693134L,
            title = "Dune: Part Two",
            releaseYear = "2024",
            mediaType = "movie",
            category = MediaCategory.MOVIE.value,
            bucket = MediaBucket.WATCHED.value,
            personalRating = 5,
            memoryNote = "Ignored fallback note",
            personalReview = "Monumental sci-fi cinema."
        )
        val movieText = TitleCardSharer.buildShareText(reviewedMovie)
        assertTrue(movieText.contains("\"Monumental sci-fi cinema.\""))
        assertFalse(movieText.contains("Ignored fallback note"))
        assertFalse(movieText.contains("Progress:"))
        assertTrue(movieText.contains("https://www.themoviedb.org/movie/693134"))
    }

    @Test
    fun `computeAdaptiveLayoutSpec resolves narrow split, short height IME, 720dp split, book and tabletop postures`() {
        // Narrow OS split-screen (< 420dp width)
        val narrow = computeAdaptiveLayoutSpec(
            windowWidthDp = 360f,
            windowHeightDp = 720f,
            containerWidthPx = 1080,
            containerHeightPx = 2160
        )
        assertTrue(narrow.isCompactWidth)
        assertTrue(narrow.isCompactChrome)
        assertFalse(narrow.isShortHeight)
        assertFalse(narrow.useNavRail)
        assertFalse(narrow.isSplitPane)
        assertFalse(narrow.hideBottomBarForIme)

        // Short landscape split with keyboard visible -> hides bottom bar
        val shortIme = computeAdaptiveLayoutSpec(
            windowWidthDp = 560f,
            windowHeightDp = 460f,
            containerWidthPx = 1680,
            containerHeightPx = 1380,
            isImeVisible = true
        )
        assertTrue(shortIme.isShortHeight)
        assertTrue(shortIme.isCompactChrome)
        assertTrue(shortIme.hideBottomBarForIme)
        assertFalse(shortIme.useNavRail)

        // 720dp wide triggers both nav rail and side-by-side split pane
        val tablet720 = computeAdaptiveLayoutSpec(
            windowWidthDp = 720f,
            windowHeightDp = 900f,
            containerWidthPx = 2160,
            containerHeightPx = 2700
        )
        assertTrue(tablet720.useNavRail)
        assertTrue(tablet720.isSplitPane)
        assertFalse(tablet720.isCompactChrome)

        // Book posture (vertical half-opened hinge) forces split pane and reports hinge ratio
        val bookFold = FoldFeatureSnapshot(
            isSeparating = true,
            isVertical = true,
            isHalfOpened = true,
            isOccluding = true,
            boundsLeftPx = 980,
            boundsTopPx = 0,
            boundsRightPx = 1020,
            boundsBottomPx = 1800
        )
        val book = computeAdaptiveLayoutSpec(
            windowWidthDp = 680f,
            windowHeightDp = 600f,
            containerWidthPx = 2000,
            containerHeightPx = 1800,
            foldFeature = bookFold
        )
        assertTrue(book.isSplitPane)
        assertTrue(book.isBookPosture)
        assertTrue(book.hasVerticalSeparatingHinge)
        assertEquals(0.5f, book.verticalHingeSplitRatio!!, 0.01f)

        // Tabletop posture (horizontal half-opened hinge) exposes top fraction for hero/trailer
        val tabletopFold = FoldFeatureSnapshot(
            isSeparating = true,
            isVertical = false,
            isHalfOpened = true,
            isOccluding = false,
            boundsLeftPx = 0,
            boundsTopPx = 800,
            boundsRightPx = 1800,
            boundsBottomPx = 820
        )
        val tabletop = computeAdaptiveLayoutSpec(
            windowWidthDp = 820f,
            windowHeightDp = 680f,
            containerWidthPx = 2460,
            containerHeightPx = 2000,
            foldFeature = tabletopFold
        )
        assertTrue(tabletop.isTabletopPosture)
        assertFalse(tabletop.isBookPosture)
        assertEquals(0.4f, tabletop.horizontalHingeTopFraction!!, 0.01f)
    }

    @Test
    fun `clampSplitRatio enforces ratio bounds and 300dp minimum pane widths`() {
        // Large tablet width honors configured 0.34..0.62 bounds
        assertEquals(MIN_SPLIT_PANE_RATIO, clampSplitRatio(0.10f, availableWidthDp = 1200f), 0.001f)
        assertEquals(MAX_SPLIT_PANE_RATIO, clampSplitRatio(0.90f, availableWidthDp = 1200f), 0.001f)
        assertEquals(DEFAULT_SPLIT_PANE_RATIO, clampSplitRatio(DEFAULT_SPLIT_PANE_RATIO, availableWidthDp = 1000f), 0.001f)

        // Tight 720dp width enforces >= 300dp per pane (~0.4167..0.5833)
        val minAt720 = clampSplitRatio(0.30f, availableWidthDp = 720f)
        val maxAt720 = clampSplitRatio(0.70f, availableWidthDp = 720f)
        assertTrue(minAt720 >= 300f / 720f - 0.001f)
        assertTrue(maxAt720 <= 1f - 300f / 720f + 0.001f)
    }

    @Test
    fun `extractSearchQueryFromDrop parses titles, quotes, multiline shares, and TMDB URLs`() {
        assertEquals("", extractSearchQueryFromDrop("   "))
        assertEquals("Severance", extractSearchQueryFromDrop("  “Severance”  "))
        assertEquals(
            "Dune: Part Two",
            extractSearchQueryFromDrop("Dune: Part Two\nhttps://www.themoviedb.org/movie/693134-dune-part-two")
        )
        assertEquals(
            "dune part two",
            extractSearchQueryFromDrop("https://www.themoviedb.org/movie/693134-dune-part-two")
        )
        assertEquals(
            "Andor",
            extractSearchQueryFromDrop("https://example.com/search?q=Andor&ref=share")
        )
        assertEquals(
            "The Last of Us",
            extractSearchQueryFromDrop("The   Last\tof  Us")
        )
    }
}
