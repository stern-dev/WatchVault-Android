package com.example.data.backup

import com.example.model.MediaBucket
import com.example.model.MediaItem
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Shared visual theme palettes used identically by both the Compose Yearly Wrapped
 * story slides / preview card and the pure Android Canvas PNG bitmap exporter.
 */
enum class WrappedCardTheme(
    val storageKey: String,
    val displayName: String,
    val bgTop: Long,
    val bgMid: Long,
    val bgBottom: Long,
    val glowPrimary: Long,
    val glowSecondary: Long,
    val accentPrimary: Long,
    val accentSecondary: Long,
    val badgeBg: Long,
    val badgeText: Long,
    val cardFill: Long,
    val cardBorder: Long,
    val highlightAmber: Long
) {
    MIDNIGHT_CINEMA(
        storageKey = "midnight_cinema",
        displayName = "Midnight",
        bgTop = 0xFF0B0D14,
        bgMid = 0xFF13192D,
        bgBottom = 0xFF080A11,
        glowPrimary = 0x66E50914,
        glowSecondary = 0x6B6366F1,
        accentPrimary = 0xFFE50914,
        accentSecondary = 0xFF818CF8,
        badgeBg = 0xFFE50914,
        badgeText = 0xFFFFFFFF,
        cardFill = 0xBD151A2B,
        cardBorder = 0x47FFFFFF,
        highlightAmber = 0xFFF59E0B
    ),
    SOLAR_GOLD(
        storageKey = "solar_gold",
        displayName = "Solar Gold",
        bgTop = 0xFF110E08,
        bgMid = 0xFF21180B,
        bgBottom = 0xFF0B0905,
        glowPrimary = 0x6BF59E0B,
        glowSecondary = 0x55D97706,
        accentPrimary = 0xFFF59E0B,
        accentSecondary = 0xFFFCD34D,
        badgeBg = 0xFFF59E0B,
        badgeText = 0xFF140F06,
        cardFill = 0xC41D160B,
        cardBorder = 0x52FCD34D,
        highlightAmber = 0xFFFDE68A
    ),
    EMERALD_NOIR(
        storageKey = "emerald_noir",
        displayName = "Emerald",
        bgTop = 0xFF071210,
        bgMid = 0xFF0D241E,
        bgBottom = 0xFF060E0C,
        glowPrimary = 0x6410B981,
        glowSecondary = 0x5C06B6D4,
        accentPrimary = 0xFF10B981,
        accentSecondary = 0xFF22D3EE,
        badgeBg = 0xFF10B981,
        badgeText = 0xFF05130E,
        cardFill = 0xBF0E1F1A,
        cardBorder = 0x4D6EE7B7,
        highlightAmber = 0xFF34D399
    ),
    CRIMSON_VELVET(
        storageKey = "crimson_velvet",
        displayName = "Velvet",
        bgTop = 0xFF14080E,
        bgMid = 0xFF290F1E,
        bgBottom = 0xFF0D0509,
        glowPrimary = 0x6CE11D48,
        glowSecondary = 0x62A855F7,
        accentPrimary = 0xFFF43F5E,
        accentSecondary = 0xFFC084FC,
        badgeBg = 0xFFF43F5E,
        badgeText = 0xFFFFFFFF,
        cardFill = 0xBF210E19,
        cardBorder = 0x4DFDA4AF,
        highlightAmber = 0xFFF9A8D4
    );

    companion object {
        fun fromKey(raw: String?): WrappedCardTheme =
            entries.firstOrNull { it.storageKey == raw } ?: MIDNIGHT_CINEMA
    }
}

data class WrappedPersona(
    val title: String,
    val badgeLabel: String,
    val tagline: String,
    val rationale: String
)

data class BingeComparison(
    val label: String,
    val value: String,
    val detail: String
)

data class WrappedFavoriteItem(
    val id: String,
    val title: String,
    val mediaType: String,
    val posterUrl: String?,
    val rating: Int,
    val rewatchCount: Int,
    val noteSnippet: String?
)

data class WrappedMonthStat(
    val monthIndex: Int, // 0..11 (Jan..Dec)
    val shortLabel: String,
    val fullLabel: String,
    val titlesCount: Int,
    val watchMinutes: Int
)

data class YearOverYearDelta(
    val priorYear: Int,
    val priorTotalMinutes: Int,
    val priorTitlesCount: Int,
    val priorEpisodesLogged: Int,
    val hoursDeltaPercent: Int?,
    val titlesDelta: Int,
    val episodesDelta: Int
)

data class WrappedRichReport(
    val summary: WrappedSummaryData,
    val topGenresFive: List<Pair<String, Int>>,
    val persona: WrappedPersona,
    val bingeComparisons: List<BingeComparison>,
    val topMovies: List<WrappedFavoriteItem>,
    val topSeries: List<WrappedFavoriteItem>,
    val mostRewatched: WrappedFavoriteItem?,
    val monthlyStats: List<WrappedMonthStat>,
    val peakMonthLabel: String?,
    val peakMonthTitles: Int,
    val longestStreakMonths: Int,
    val avgTitlesPerMonth: Float,
    val yoyDelta: YearOverYearDelta?
)

object WrappedAnalytics {

    private val MONTH_SHORT = listOf(
        "Jan", "Feb", "Mar", "Apr", "May", "Jun",
        "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"
    )
    private val MONTH_FULL = listOf(
        "January", "February", "March", "April", "May", "June",
        "July", "August", "September", "October", "November", "December"
    )

    /**
     * Determines whether the automatic annual Wrapped reveal popup should trigger.
     *
     * Eligible strictly during wrap season:
     * - December (month == 11): reveals the current year once if it has >= 1 active title.
     * - January (month == 0): reveals the freshly completed prior year once if it has >= 1 active title.
     */
    fun resolveAutoWrappedYear(
        items: List<MediaItem>,
        todayCal: Calendar = Calendar.getInstance(),
        lastSeenWrappedYear: Int
    ): Int? {
        val month = todayCal.get(Calendar.MONTH)
        val currentYear = todayCal.get(Calendar.YEAR)
        val targetYear = when (month) {
            Calendar.DECEMBER -> currentYear
            Calendar.JANUARY -> currentYear - 1
            else -> return null
        }
        if (lastSeenWrappedYear >= targetYear) return null
        val summary = WrappedCardSharer.buildSummaryForYear(items, targetYear)
        return if (summary.titlesCount > 0) targetYear else null
    }

    fun buildRichReportForYear(items: List<MediaItem>, year: Int): WrappedRichReport {
        val summary = WrappedCardSharer.buildSummaryForYear(items, year)
        val yearItems = items.filter { item ->
            val hasActivity = item.bucket == MediaBucket.WATCHED.value ||
                item.watchedEpisodesCount() > 0 ||
                item.rewatchCount > 0
            hasActivity && WrappedCardSharer.extractItemYear(item) == year
        }

        val topGenresFive = yearItems
            .flatMap { it.genres.map { g -> g.trim() }.filter { g -> g.isNotEmpty() }.distinct() }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .take(5)
            .map { it.key to it.value }

        val ratedItems = yearItems.filter { it.personalRating > 0 }
        val avgRating = if (ratedItems.isNotEmpty()) {
            ratedItems.sumOf { it.personalRating }.toDouble() / ratedItems.size
        } else 0.0

        val persona = computeWrappedPersona(
            summary = summary,
            topGenre = topGenresFive.firstOrNull()?.first,
            avgRating = avgRating,
            ratedCount = ratedItems.size
        )

        val bingeComparisons = buildBingeComparisons(
            totalMinutes = summary.totalMinutes,
            episodesLogged = summary.episodesLogged,
            moviesCount = summary.moviesCount
        )

        val topMovies = yearItems
            .filter { it.mediaType == "movie" }
            .sortedWith(
                compareByDescending<MediaItem> { it.personalRating }
                    .thenByDescending { it.rewatchCount }
                    .thenBy { it.title.lowercase(Locale.US) }
            )
            .take(3)
            .map { it.toFavoriteItem() }

        val topSeries = yearItems
            .filter { it.mediaType == "tv" }
            .sortedWith(
                compareByDescending<MediaItem> { it.personalRating }
                    .thenByDescending { it.watchedEpisodesCount() }
                    .thenByDescending { it.rewatchCount }
                    .thenBy { it.title.lowercase(Locale.US) }
            )
            .take(3)
            .map { it.toFavoriteItem() }

        val mostRewatched = yearItems
            .filter { it.rewatchCount > 0 }
            .maxWithOrNull(compareBy<MediaItem> { it.rewatchCount }.thenByDescending { it.personalRating })
            ?.toFavoriteItem()

        val monthTitles = IntArray(12)
        val monthMinutes = IntArray(12)
        val cal = Calendar.getInstance()
        yearItems.forEach { item ->
            val ts = item.completedAt ?: item.updatedAt ?: item.createdAt ?: return@forEach
            cal.time = ts.toDate()
            val m = cal.get(Calendar.MONTH).coerceIn(0, 11)
            monthTitles[m]++
            monthMinutes[m] += item.estimatedWatchMinutes(includeRewatches = true).coerceAtLeast(0)
        }

        val monthlyStats = (0..11).map { m ->
            WrappedMonthStat(
                monthIndex = m,
                shortLabel = MONTH_SHORT[m],
                fullLabel = "${MONTH_FULL[m]} $year",
                titlesCount = monthTitles[m],
                watchMinutes = monthMinutes[m]
            )
        }

        val peakMonth = monthlyStats
            .filter { it.titlesCount > 0 }
            .maxWithOrNull(compareBy<WrappedMonthStat> { it.titlesCount }.thenBy { it.watchMinutes })

        var bestStreak = 0
        var running = 0
        monthlyStats.forEach { stat ->
            if (stat.titlesCount > 0) {
                running++
                if (running > bestStreak) bestStreak = running
            } else {
                running = 0
            }
        }

        val priorYear = year - 1
        val priorSummary = WrappedCardSharer.buildSummaryForYear(items, priorYear)
        val yoyDelta = if (priorSummary.titlesCount > 0 || priorSummary.totalMinutes > 0) {
            val hoursDeltaPercent = if (priorSummary.totalMinutes > 0) {
                (((summary.totalMinutes - priorSummary.totalMinutes).toDouble() / priorSummary.totalMinutes.toDouble()) * 100.0).roundToInt()
            } else null
            YearOverYearDelta(
                priorYear = priorYear,
                priorTotalMinutes = priorSummary.totalMinutes,
                priorTitlesCount = priorSummary.titlesCount,
                priorEpisodesLogged = priorSummary.episodesLogged,
                hoursDeltaPercent = hoursDeltaPercent,
                titlesDelta = summary.titlesCount - priorSummary.titlesCount,
                episodesDelta = summary.episodesLogged - priorSummary.episodesLogged
            )
        } else null

        return WrappedRichReport(
            summary = summary,
            topGenresFive = topGenresFive,
            persona = persona,
            bingeComparisons = bingeComparisons,
            topMovies = topMovies,
            topSeries = topSeries,
            mostRewatched = mostRewatched,
            monthlyStats = monthlyStats,
            peakMonthLabel = peakMonth?.fullLabel,
            peakMonthTitles = peakMonth?.titlesCount ?: 0,
            longestStreakMonths = bestStreak,
            avgTitlesPerMonth = summary.titlesCount / 12f,
            yoyDelta = yoyDelta
        )
    }

    fun computeWrappedPersona(
        summary: WrappedSummaryData,
        topGenre: String?,
        avgRating: Double,
        ratedCount: Int
    ): WrappedPersona {
        val genreLower = topGenre?.lowercase(Locale.US).orEmpty()
        return when {
            summary.titlesCount == 0 -> WrappedPersona(
                title = "Fresh Screen",
                badgeLabel = "NEW CHAPTER",
                tagline = "Your cinema story is ready to roll.",
                rationale = "Log movies or TV episodes to unlock your personalized archetype."
            )
            summary.rewatchesCount >= 3 -> WrappedPersona(
                title = "Comfort Rewatcher",
                badgeLabel = "NOSTALGIA PRO",
                tagline = "Why gamble when you know the classics hit every time?",
                rationale = "You logged ${summary.rewatchesCount}x rewatches across your favorites this year."
            )
            summary.episodesLogged >= 60 -> WrappedPersona(
                title = "Binge Architect",
                badgeLabel = "SERIES MASTER",
                tagline = "One more episode is never just one more episode.",
                rationale = "${summary.episodesLogged} episodes conquered across ${summary.seriesCount} series."
            )
            ratedCount >= 4 && avgRating >= 4.2 -> WrappedPersona(
                title = "Prestige Curator",
                badgeLabel = "HIGH TASTE",
                tagline = "Only standout cinema and top-tier storytelling make your cut.",
                rationale = String.format(Locale.US, "Average rating of %.1f/5 across %d rated picks.", avgRating, ratedCount)
            )
            "sci-fi" in genreLower || "science fiction" in genreLower -> WrappedPersona(
                title = "Sci-Fi Voyager",
                badgeLabel = "STARGAZER",
                tagline = "Always reaching for futures, multiverses, and big ideas.",
                rationale = "$topGenre led your ${summary.year} watchlist."
            )
            "animation" in genreLower || "anime" in genreLower || summary.topCategory.equals("Animation", ignoreCase = true) -> WrappedPersona(
                title = "Frame Artisan",
                badgeLabel = "ANIMATION BUFF",
                tagline = "Drawn worlds and bold imagination ruled your screen.",
                rationale = "Animation stood out as your top vibe in ${summary.year}."
            )
            summary.moviesCount > summary.seriesCount * 2 && summary.moviesCount >= 4 -> WrappedPersona(
                title = "Silver Screen Cinephile",
                badgeLabel = "FEATURE FIRST",
                tagline = "Feature-length storytelling over cliffhangers — every time.",
                rationale = "${summary.moviesCount} movies finished compared to ${summary.seriesCount} series."
            )
            !topGenre.isNullOrBlank() -> WrappedPersona(
                title = "$topGenre Devotee",
                badgeLabel = "GENRE FAN",
                tagline = "You found your signature flavor and leaned right into it.",
                rationale = "$topGenre topped your charts in ${summary.year}."
            )
            else -> WrappedPersona(
                title = "Midnight Explorer",
                badgeLabel = "CURIOUS VIEWER",
                tagline = "Always sampling something new across movies and TV.",
                rationale = "${summary.titlesCount} titles tracked throughout ${summary.year}."
            )
        }
    }

    fun buildBingeComparisons(
        totalMinutes: Int,
        episodesLogged: Int,
        moviesCount: Int
    ): List<BingeComparison> {
        if (totalMinutes <= 0) {
            return listOf(
                BingeComparison(
                    label = "Screen Journey",
                    value = "0h",
                    detail = "Track a movie or show to unlock real-world comparisons."
                )
            )
        }
        val hours = totalMinutes / 60.0
        val flights = hours / 7.5 // NYC -> London approx 7.5h
        val lotrExtendedRuns = totalMinutes / 683.0 // Extended trilogy ~11h 23m = 683m
        val fullWeekPct = (hours / 168.0) * 100.0

        val comparisons = mutableListOf(
            BingeComparison(
                label = "Transatlantic Flights",
                value = String.format(Locale.US, "%.1fx", flights.coerceAtLeast(0.1)),
                detail = "NYC to London flights worth of screen time"
            ),
            BingeComparison(
                label = "LOTR Extended Runs",
                value = String.format(Locale.US, "%.1fx", lotrExtendedRuns.coerceAtLeast(0.1)),
                detail = "Back-to-back extended trilogy marathons"
            )
        )
        if (episodesLogged >= 10) {
            comparisons.add(
                BingeComparison(
                    label = "Episode Sprint",
                    value = "$episodesLogged eps",
                    detail = String.format(Locale.US, "Equal to %.1f%% of a full 7-day week", fullWeekPct)
                )
            )
        } else {
            comparisons.add(
                BingeComparison(
                    label = "Feature Run",
                    value = "$moviesCount films",
                    detail = String.format(Locale.US, "Equal to %.1f%% of a full 7-day week", fullWeekPct)
                )
            )
        }
        return comparisons
    }

    private fun MediaItem.toFavoriteItem(): WrappedFavoriteItem = WrappedFavoriteItem(
        id = id,
        title = title,
        mediaType = mediaType,
        posterUrl = posterUrl(),
        rating = personalRating,
        rewatchCount = rewatchCount,
        noteSnippet = memoryNote.trim().takeIf { it.isNotEmpty() }?.take(90)
    )

    fun formatYearDeltaPercent(percent: Int?): String = when {
        percent == null -> "New!"
        percent > 0 -> "+$percent%"
        percent < 0 -> "$percent%"
        else -> "0%"
    }

    fun formatSignedDelta(delta: Int, suffix: String): String = when {
        delta > 0 -> "+$delta $suffix"
        delta < 0 -> "$delta $suffix"
        else -> "Even"
    }

    fun currentWrapMonthDebugLabel(cal: Calendar = Calendar.getInstance()): String =
        SimpleDateFormat("MMM yyyy", Locale.US).format(cal.time)
}
