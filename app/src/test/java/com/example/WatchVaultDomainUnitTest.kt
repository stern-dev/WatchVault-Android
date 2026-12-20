package com.example

import com.example.model.MediaBucket
import com.example.model.MediaItem
import com.example.model.SeasonInfo
import com.example.notifications.AirDateReminderScheduler
import com.example.ui.components.CalendarDayKey
import com.example.ui.components.CalendarMonthKey
import com.example.ui.components.buildWaitingCalendarSchedule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class WatchVaultDomainUnitTest {

    @Test
    fun `CalendarDayKey parseIso validates calendar dates and leap years`() {
        val leapValid = CalendarDayKey.parseIso("2024-02-29")
        assertNotNull(leapValid)
        assertEquals("2024-02-29", leapValid?.isoKey)

        assertNull(CalendarDayKey.parseIso("2025-02-29"))
        assertNull(CalendarDayKey.parseIso("2026-04-31"))
        assertNull(CalendarDayKey.parseIso("not-a-date"))
        assertNull(CalendarDayKey.parseIso(null))

        val trimmed = CalendarDayKey.parseIso(" 2027-07-14T18:00:00Z ")
        assertEquals(CalendarDayKey(2027, Calendar.JULY, 14), trimmed)
    }

    @Test
    fun `CalendarMonthKey handles year rollovers and month lengths`() {
        val dec = CalendarMonthKey(2026, Calendar.DECEMBER)
        val janNext = dec.plusMonths(1)
        assertEquals(CalendarMonthKey(2027, Calendar.JANUARY), janNext)

        val decPrev = janNext.plusMonths(-1)
        assertEquals(dec, decPrev)

        assertEquals(29, CalendarMonthKey(2024, Calendar.FEBRUARY).daysInMonth())
        assertEquals(28, CalendarMonthKey(2025, Calendar.FEBRUARY).daysInMonth())
    }

    @Test
    fun `buildWaitingCalendarSchedule groups dated drops and separates TBA`() {
        val futureCal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, 10) }
        val futureIso = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(futureCal.time)

        val laterCal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, 20) }
        val laterIso = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(laterCal.time)

        val waitingSeries = MediaItem(
            id = "tv_100",
            tmdbId = 100L,
            mediaType = "tv",
            title = "Severance",
            bucket = MediaBucket.WAITING.value,
            nextReleaseDate = futureIso,
            airDateReminderEnabled = true
        )
        val returningWatching = MediaItem(
            id = "tv_200",
            tmdbId = 200L,
            mediaType = "tv",
            title = "Andor",
            bucket = MediaBucket.WATCHING.value,
            seriesStatus = "Returning Series",
            nextReleaseDate = futureIso
        )
        val waitingTba = MediaItem(
            id = "movie_300",
            tmdbId = 300L,
            mediaType = "movie",
            title = "Dune: Messiah",
            bucket = MediaBucket.WAITING.value,
            nextReleaseDate = null
        )
        val laterMovie = MediaItem(
            id = "movie_400",
            tmdbId = 400L,
            mediaType = "movie",
            title = "Blade",
            bucket = MediaBucket.WAITING.value,
            nextReleaseDate = laterIso
        )

        val schedule = buildWaitingCalendarSchedule(
            waitingItems = listOf(waitingSeries, waitingTba, laterMovie),
            returningWatchingItems = listOf(returningWatching, waitingSeries)
        )

        assertEquals(2, schedule.entriesByDate.size)
        assertEquals(3, schedule.totalScheduledCount)
        assertEquals(1, schedule.tbaEntries.size)
        assertEquals("Dune: Messiah", schedule.tbaEntries.first().item.title)

        val futureDayKey = CalendarDayKey.parseIso(futureIso)!!
        assertEquals(futureDayKey, schedule.nextUpcomingDay)
        val sameDay = schedule.entriesByDate[futureDayKey].orEmpty()
        assertEquals(2, sameDay.size)
        // Waiting items sort before Returning Watching items on the same day
        assertEquals("Severance", sameDay[0].item.title)
        assertFalse(sameDay[0].isFromWatching)
        assertEquals("Andor", sameDay[1].item.title)
        assertTrue(sameDay[1].isFromWatching)
    }

    @Test
    fun `AirDateReminderScheduler builds sanitized work names and exact local timestamps`() {
        assertEquals("watchvault_airdate_tv_1234", AirDateReminderScheduler.uniqueWorkName("tv_1234"))
        assertEquals("watchvault_airdate_a_b_c", AirDateReminderScheduler.uniqueWorkName("a/b:c"))

        val millis = AirDateReminderScheduler.parseTargetFireMillis("2027-05-18", hour = 19, minute = 45)
        assertNotNull(millis)
        val cal = Calendar.getInstance().apply { time = Date(millis!!) }
        assertEquals(2027, cal.get(Calendar.YEAR))
        assertEquals(Calendar.MAY, cal.get(Calendar.MONTH))
        assertEquals(18, cal.get(Calendar.DAY_OF_MONTH))
        assertEquals(19, cal.get(Calendar.HOUR_OF_DAY))
        assertEquals(45, cal.get(Calendar.MINUTE))
        assertEquals(0, cal.get(Calendar.SECOND))

        assertNull(AirDateReminderScheduler.parseTargetFireMillis("invalid", 9, 0))
        assertNull(AirDateReminderScheduler.parseTargetFireMillis(null, 9, 0))
    }

    @Test
    fun `MediaItem helper logic checks returning status and episode progress`() {
        val returningTv = MediaItem(
            mediaType = "tv",
            bucket = MediaBucket.WATCHING.value,
            seriesStatus = "Returning Series",
            currentSeason = 1,
            currentEpisode = 4,
            seasonsMap = listOf(SeasonInfo(1, 10), SeasonInfo(2, 8)),
            airDateReminderEnabled = true
        )
        assertTrue(returningTv.isReturningTvSeries())
        assertEquals(4, returningTv.watchedEpisodesCount())
        assertEquals(18, returningTv.totalEpisodesCount())

        val endedTv = returningTv.copy(seriesStatus = "Ended")
        assertFalse(endedTv.isReturningTvSeries())

        val movie = returningTv.copy(mediaType = "movie", seriesStatus = "Returning Series")
        assertFalse(movie.isReturningTvSeries())
    }
}
