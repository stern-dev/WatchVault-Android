package com.example.data.backup

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.FileProvider
import com.example.model.MediaBucket
import com.example.model.MediaCategory
import com.example.model.MediaItem
import java.io.File
import java.io.FileOutputStream
import java.util.Calendar
import java.util.Locale

data class WrappedSummaryData(
    val year: Int,
    val totalMinutes: Int,
    val totalHoursFormatted: String,
    val daysEquivalent: String,
    val titlesCount: Int,
    val moviesCount: Int,
    val seriesCount: Int,
    val episodesLogged: Int,
    val rewatchesCount: Int,
    val topGenres: List<Pair<String, Int>>,
    val topRatedTitle: String?,
    val topRatedStars: Int,
    val topCategory: String
)

object WrappedCardSharer {

    fun extractItemYear(item: MediaItem): Int? {
        val ts = item.completedAt ?: item.updatedAt ?: item.createdAt ?: return null
        val cal = Calendar.getInstance()
        cal.time = ts.toDate()
        return cal.get(Calendar.YEAR)
    }

    fun availableYears(items: List<MediaItem>): List<Int> {
        val currentYear = Calendar.getInstance().get(Calendar.YEAR)
        val years = items.mapNotNull { extractItemYear(it) }
            .filter { it in 2000..2100 }
            .toMutableSet()
        years.add(currentYear)
        return years.sortedDescending()
    }

    fun buildSummaryForYear(items: List<MediaItem>, year: Int): WrappedSummaryData {
        val yearItems = items.filter { item ->
            val hasActivity = item.bucket == MediaBucket.WATCHED.value ||
                item.watchedEpisodesCount() > 0 ||
                item.rewatchCount > 0
            hasActivity && extractItemYear(item) == year
        }

        val totalMinutes = yearItems.sumOf { it.estimatedWatchMinutes(includeRewatches = true) }
        val totalHoursFormatted = formatWatchDuration(totalMinutes)
        val days = totalMinutes / (60.0 * 24.0)
        val daysFormatted = if (days >= 1.0) {
            String.format(Locale.US, "%.1f days", days)
        } else {
            val hrs = totalMinutes / 60.0
            String.format(Locale.US, "%.1f hrs", hrs)
        }

        val moviesCount = yearItems.count { it.mediaType == "movie" && it.bucket == MediaBucket.WATCHED.value }
        val seriesCount = yearItems.count { it.mediaType == "tv" }
        val episodesLogged = yearItems.sumOf { item ->
            if (item.mediaType == "tv") {
                val base = item.watchedEpisodesCount()
                val totalShowEps = item.totalEpisodesCount()
                base + (item.rewatchCount * totalShowEps)
            } else {
                0
            }
        }
        val rewatchesCount = yearItems.sumOf { it.rewatchCount.coerceAtLeast(0) }

        val topGenres = yearItems
            .flatMap { it.genres }
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .take(3)
            .map { it.key to it.value }

        val topRated = yearItems
            .filter { it.personalRating > 0 }
            .sortedWith(
                compareByDescending<MediaItem> { it.personalRating }
                    .thenByDescending { it.rewatchCount }
            )
            .firstOrNull()

        val topCategory = MediaCategory.entries
            .maxByOrNull { cat -> yearItems.count { it.categoryEnum() == cat } }
            ?.takeIf { cat -> yearItems.any { it.categoryEnum() == cat } }
            ?.value ?: "Cinema"

        return WrappedSummaryData(
            year = year,
            totalMinutes = totalMinutes,
            totalHoursFormatted = totalHoursFormatted,
            daysEquivalent = daysFormatted,
            titlesCount = yearItems.size,
            moviesCount = moviesCount,
            seriesCount = seriesCount,
            episodesLogged = episodesLogged,
            rewatchesCount = rewatchesCount,
            topGenres = topGenres,
            topRatedTitle = topRated?.title,
            topRatedStars = topRated?.personalRating ?: 0,
            topCategory = topCategory
        )
    }

    fun formatWatchDuration(totalMinutes: Int): String {
        if (totalMinutes <= 0) return "0h"
        val hours = totalMinutes / 60.0
        return if (hours >= 100.0) {
            "${hours.toInt()}h"
        } else if (hours >= 1.0) {
            String.format(Locale.US, "%.1fh", hours)
        } else {
            "${totalMinutes}m"
        }
    }

    fun buildShareText(data: WrappedSummaryData): String {
        val sb = StringBuilder()
        sb.appendLine("WatchVault ${data.year} Wrapped")
        sb.appendLine("Total Watch Time: ${data.totalHoursFormatted} (${data.daysEquivalent})")
        sb.appendLine("Titles Tracked: ${data.titlesCount} (${data.moviesCount} movies, ${data.seriesCount} series)")
        if (data.episodesLogged > 0) {
            sb.appendLine("Episodes Logged: ${data.episodesLogged}")
        }
        if (data.rewatchesCount > 0) {
            sb.appendLine("Rewatches: ${data.rewatchesCount}x")
        }
        if (data.topGenres.isNotEmpty()) {
            val genresLine = data.topGenres.joinToString(", ") { "${it.first} (${it.second})" }
            sb.appendLine("Top Genres: $genresLine")
        }
        if (!data.topRatedTitle.isNullOrBlank() && data.topRatedStars > 0) {
            sb.appendLine("Standout Favorite: ${data.topRatedTitle} (${data.topRatedStars}/5 stars)")
        }
        return sb.toString().trim()
    }

    fun shareWrappedText(context: Context, data: WrappedSummaryData): Result<Unit> = runCatching {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "WatchVault ${data.year} Wrapped")
            putExtra(Intent.EXTRA_TEXT, buildShareText(data))
        }
        context.startActivity(Intent.createChooser(shareIntent, "Share ${data.year} Wrapped"))
    }

    fun shareWrappedImage(context: Context, data: WrappedSummaryData): Result<Unit> = runCatching {
        val bitmap = renderWrappedCardBitmap(data)
        val dir = File(context.cacheDir, "backups").apply { mkdirs() }
        val file = File(dir, "watchvault_wrapped_${data.year}.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        bitmap.recycle()

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, buildShareText(data))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, "Share WatchVault ${data.year} Wrapped Card"))
    }

    fun renderWrappedCardBitmap(data: WrappedSummaryData): Bitmap {
        val width = 1080
        val height = 1350
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Base cinema gradient background
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, width.toFloat(), height.toFloat(),
                intArrayOf(
                    Color.parseColor("#0B0D14"),
                    Color.parseColor("#111728"),
                    Color.parseColor("#090B12")
                ),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        // Ambient glow spots
        val crimsonGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                180f, 220f, 520f,
                intArrayOf(Color.argb(95, 229, 9, 20), Color.TRANSPARENT),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(180f, 220f, 520f, crimsonGlow)

        val indigoGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                900f, 960f, 560f,
                intArrayOf(Color.argb(105, 99, 102, 241), Color.TRANSPARENT),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(900f, 960f, 560f, indigoGlow)

        // Outer glass card frame
        val cardRect = RectF(64f, 64f, width - 64f, height - 64f)
        val cardFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(190, 20, 24, 38)
        }
        val cardBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
            color = Color.argb(70, 255, 255, 255)
        }
        canvas.drawRoundRect(cardRect, 48f, 48f, cardFill)
        canvas.drawRoundRect(cardRect, 48f, 48f, cardBorder)

        val leftX = 120f
        val rightX = width - 120f

        // Header brand + year pill
        val brandPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 44f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("WatchVault", leftX, 168f, brandPaint)

        val yearLabel = "${data.year} WRAPPED"
        val yearTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 28f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            letterSpacing = 0.08f
        }
        val yearWidth = yearTextPaint.measureText(yearLabel)
        val pillRect = RectF(rightX - yearWidth - 52f, 122f, rightX, 182f)
        val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E50914")
        }
        canvas.drawRoundRect(pillRect, 30f, 30f, pillPaint)
        canvas.drawText(yearLabel, pillRect.left + 26f, 162f, yearTextPaint)

        // Hero watch time banner
        val subtitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#9BA3B8")
            textSize = 30f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
        canvas.drawText("TOTAL WATCH TIME LOGGED", leftX, 268f, subtitlePaint)

        val heroPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 132f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(data.totalHoursFormatted, leftX, 404f, heroPaint)

        val daysPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#A5B4FC")
            textSize = 34f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(
            "${data.daysEquivalent} of screen time • Top vibe: ${data.topCategory}",
            leftX,
            458f,
            daysPaint
        )

        // 2x2 Stat Tiles
        val tileGap = 24f
        val tileW = (rightX - leftX - tileGap) / 2f
        val tileH = 164f
        val row1Y = 518f
        val row2Y = row1Y + tileH + tileGap

        drawStatTile(
            canvas = canvas,
            rect = RectF(leftX, row1Y, leftX + tileW, row1Y + tileH),
            value = data.titlesCount.toString(),
            label = "Titles Watched",
            accentColor = Color.parseColor("#10B981")
        )
        drawStatTile(
            canvas = canvas,
            rect = RectF(leftX + tileW + tileGap, row1Y, rightX, row1Y + tileH),
            value = data.episodesLogged.toString(),
            label = "Episodes Logged",
            accentColor = Color.parseColor("#E50914")
        )
        drawStatTile(
            canvas = canvas,
            rect = RectF(leftX, row2Y, leftX + tileW, row2Y + tileH),
            value = "${data.moviesCount} / ${data.seriesCount}",
            label = "Movies / Series",
            accentColor = Color.parseColor("#818CF8")
        )
        drawStatTile(
            canvas = canvas,
            rect = RectF(leftX + tileW + tileGap, row2Y, rightX, row2Y + tileH),
            value = "${data.rewatchesCount}x",
            label = "Total Rewatches",
            accentColor = Color.parseColor("#F59E0B")
        )

        // Top Genres Bars
        var cursorY = row2Y + tileH + 74f
        val sectionPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5E1")
            textSize = 30f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            letterSpacing = 0.05f
        }
        canvas.drawText("TOP GENRES", leftX, cursorY, sectionPaint)
        cursorY += 32f

        val genreColors = intArrayOf(
            Color.parseColor("#E50914"),
            Color.parseColor("#6366F1"),
            Color.parseColor("#10B981")
        )
        val maxGenreCount = (data.topGenres.maxOfOrNull { it.second } ?: 1).coerceAtLeast(1)

        if (data.topGenres.isEmpty()) {
            val emptyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#9BA3B8")
                textSize = 28f
            }
            canvas.drawText("Log more titles to reveal your top genres", leftX, cursorY + 34f, emptyPaint)
            cursorY += 96f
        } else {
            data.topGenres.forEachIndexed { idx, (genre, count) ->
                val genreNamePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    textSize = 30f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
                val countPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#CBD5E1")
                    textSize = 28f
                    textAlign = Paint.Align.RIGHT
                }
                canvas.drawText("${idx + 1}. $genre", leftX, cursorY + 30f, genreNamePaint)
                canvas.drawText("$count title${if (count == 1) "" else "s"}", rightX, cursorY + 30f, countPaint)

                val trackRect = RectF(leftX, cursorY + 46f, rightX, cursorY + 64f)
                val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(120, 46, 54, 78)
                }
                canvas.drawRoundRect(trackRect, 9f, 9f, trackPaint)

                val fraction = (count.toFloat() / maxGenreCount.toFloat()).coerceIn(0.12f, 1f)
                val fillRect = RectF(
                    leftX,
                    cursorY + 46f,
                    leftX + (rightX - leftX) * fraction,
                    cursorY + 64f
                )
                val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = genreColors[idx % genreColors.size]
                }
                canvas.drawRoundRect(fillRect, 9f, 9f, fillPaint)
                cursorY += 96f
            }
        }

        // Favorite Pick Card
        if (!data.topRatedTitle.isNullOrBlank() && data.topRatedStars > 0) {
            val favTop = (cursorY + 18f).coerceAtMost(height - 260f)
            val favRect = RectF(leftX, favTop, rightX, favTop + 124f)
            val favFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(170, 34, 41, 64)
            }
            val favBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 2f
                color = Color.argb(120, 245, 158, 11)
            }
            canvas.drawRoundRect(favRect, 26f, 26f, favFill)
            canvas.drawRoundRect(favRect, 26f, 26f, favBorder)

            val favLabelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#F59E0B")
                textSize = 24f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            canvas.drawText(
                "STANDOUT PICK • ${data.topRatedStars}/5 STARS",
                favRect.left + 28f,
                favRect.top + 44f,
                favLabelPaint
            )

            val favTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 36f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val ellipsized = TextUtils.ellipsize(
                data.topRatedTitle,
                favTitlePaint,
                favRect.width() - 56f,
                TextUtils.TruncateAt.END
            ).toString()
            canvas.drawText(ellipsized, favRect.left + 28f, favRect.top + 92f, favTitlePaint)
        }

        // Footer
        val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#7E879E")
            textSize = 24f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("Tracked in WatchVault", width / 2f, height - 102f, footerPaint)

        return bitmap
    }

    private fun drawStatTile(
        canvas: Canvas,
        rect: RectF,
        value: String,
        label: String,
        accentColor: Int
    ) {
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(175, 29, 35, 56)
        }
        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = Color.argb(55, 255, 255, 255)
        }
        canvas.drawRoundRect(rect, 28f, 28f, fill)
        canvas.drawRoundRect(rect, 28f, 28f, border)

        val valuePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            textSize = 54f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val labelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5E1")
            textSize = 26f
        }
        canvas.drawText(value, rect.left + 28f, rect.top + 82f, valuePaint)
        canvas.drawText(label, rect.left + 28f, rect.top + 128f, labelPaint)
    }
}
