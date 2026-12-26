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
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.FileProvider
import com.example.R
import com.example.model.MediaBucket
import com.example.model.MediaItem
import java.io.File
import java.io.FileOutputStream

/**
 * Generates plain-text summaries and styled vertical recommendation cards (1080x1350 PNG)
 * for sharing any individual WatchVault title.
 */
object TitleCardSharer {

    fun buildShareText(item: MediaItem, tmdbRating: Double? = null): String {
        val sb = StringBuilder()
        val yearSuffix = item.releaseYear.takeIf { it.isNotBlank() }?.let { " ($it)" } ?: ""
        sb.appendLine("${item.title}$yearSuffix")

        val metaParts = buildList {
            add(item.category)
            add(item.bucketEnum().label)
            if (item.personalRating > 0) {
                add("★ ${item.personalRating}/5")
            }
            if (tmdbRating != null && tmdbRating > 0.0) {
                add(String.format(java.util.Locale.US, "TMDB %.1f", tmdbRating))
            }
        }
        sb.appendLine(metaParts.joinToString(" • "))

        if (item.mediaType == "tv" && item.bucketEnum() == MediaBucket.WATCHING) {
            sb.appendLine("Progress: ${item.progressSummary()}")
        }
        val cleanGenres = item.genres.map { it.trim() }.filter { it.isNotEmpty() }.take(4)
        if (cleanGenres.isNotEmpty()) {
            sb.appendLine("Genres: ${cleanGenres.joinToString(", ")}")
        }

        val quote = item.personalReview.trim().ifBlank { item.memoryNote.trim() }
        if (quote.isNotBlank()) {
            sb.appendLine()
            sb.appendLine("\"$quote\"")
        }

        if (item.tmdbId > 0L) {
            val pathSegment = if (item.mediaType == "tv") "tv" else "movie"
            sb.appendLine()
            sb.appendLine("https://www.themoviedb.org/$pathSegment/${item.tmdbId}")
        }
        sb.append("Tracked with WatchVault")
        return sb.toString()
    }

    fun shareTitleText(
        context: Context,
        item: MediaItem,
        tmdbRating: Double? = null
    ): Result<Unit> = runCatching {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, item.title)
            putExtra(Intent.EXTRA_TEXT, buildShareText(item, tmdbRating))
        }
        context.startActivity(
            Intent.createChooser(
                intent,
                context.getString(R.string.title_share_chooser_title, item.title)
            )
        )
    }

    fun shareTitleCardImage(
        context: Context,
        item: MediaItem,
        tmdbRating: Double? = null,
        theme: WrappedCardTheme = WrappedCardTheme.MIDNIGHT_CINEMA
    ): Result<Unit> = runCatching {
        val bitmap = renderTitleCardBitmap(item = item, tmdbRating = tmdbRating, theme = theme)
        val dir = File(context.cacheDir, "backups").apply { mkdirs() }
        val safeId = item.id.ifBlank { item.tmdbId.toString() }.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val file = File(dir, "watchvault_title_$safeId.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        bitmap.recycle()

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, buildShareText(item, tmdbRating))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(
            Intent.createChooser(
                intent,
                context.getString(R.string.title_share_chooser_title, item.title)
            )
        )
    }

    fun renderTitleCardBitmap(
        item: MediaItem,
        tmdbRating: Double? = null,
        theme: WrappedCardTheme = WrappedCardTheme.MIDNIGHT_CINEMA
    ): Bitmap {
        val width = 1080
        val height = 1350
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Cinema gradient backdrop
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, width.toFloat(), height.toFloat(),
                intArrayOf(theme.bgTop.toInt(), theme.bgMid.toInt(), theme.bgBottom.toInt()),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        val primaryGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                200f, 240f, 520f,
                intArrayOf(theme.glowPrimary.toInt(), Color.TRANSPARENT),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(200f, 240f, 520f, primaryGlow)

        val secondaryGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                880f, 1020f, 540f,
                intArrayOf(theme.glowSecondary.toInt(), Color.TRANSPARENT),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(880f, 1020f, 540f, secondaryGlow)

        // Outer glass frame
        val frameRect = RectF(64f, 64f, width - 64f, height - 64f)
        val frameFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(65, 255, 255, 255) }
        val frameStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
            color = theme.cardBorder.toInt()
        }
        canvas.drawRoundRect(frameRect, 44f, 44f, frameFill)
        canvas.drawRoundRect(frameRect, 44f, 44f, frameStroke)

        // Header: Brand & Bucket badge
        val brandPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 32f
            letterSpacing = 0.14f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("WATCHVAULT", 118f, 146f, brandPaint)

        val badgeLabel = item.bucketEnum().label.uppercase()
        val badgeTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.badgeText.toInt()
            textSize = 24f
            letterSpacing = 0.08f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val badgeWidth = badgeTextPaint.measureText(badgeLabel) + 48f
        val badgeRect = RectF(width - 118f - badgeWidth, 108f, width - 118f, 162f)
        val badgeFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = theme.badgeBg.toInt() }
        canvas.drawRoundRect(badgeRect, 27f, 27f, badgeFill)
        canvas.drawText(badgeLabel, badgeRect.left + 24f, badgeRect.top + 36f, badgeTextPaint)

        // Title block
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 72f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val titleMaxWidth = (width - 236)
        val titleLayout = StaticLayout.Builder
            .obtain(item.title, 0, item.title.length, titlePaint, titleMaxWidth)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setMaxLines(3)
            .setEllipsize(TextUtils.TruncateAt.END)
            .setLineSpacing(6f, 1.05f)
            .build()
        canvas.save()
        canvas.translate(118f, 260f)
        titleLayout.draw(canvas)
        canvas.restore()

        var cursorY = 260f + titleLayout.height + 36f

        // Metadata line (Year • Category • TMDB Score)
        val metaParts = buildList {
            item.releaseYear.takeIf { it.isNotBlank() }?.let { add(it) }
            add(item.category)
            if (tmdbRating != null && tmdbRating > 0.0) {
                add(String.format(java.util.Locale.US, "TMDB %.1f", tmdbRating))
            }
        }
        val metaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.accentSecondary.toInt()
            textSize = 34f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(metaParts.joinToString("  •  "), 118f, cursorY, metaPaint)
        cursorY += 56f

        // Star rating showcase
        if (item.personalRating > 0) {
            val ratingCard = RectF(118f, cursorY, width - 118f, cursorY + 128f)
            val cardFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(115, 0, 0, 0) }
            val cardBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 2f
                color = theme.highlightAmber.toInt()
            }
            canvas.drawRoundRect(ratingCard, 28f, 28f, cardFill)
            canvas.drawRoundRect(ratingCard, 28f, 28f, cardBorder)

            val starPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = theme.highlightAmber.toInt()
                textSize = 54f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val stars = "★".repeat(item.personalRating.coerceIn(0, 5)) +
                "☆".repeat((5 - item.personalRating).coerceIn(0, 5))
            canvas.drawText(stars, ratingCard.left + 32f, ratingCard.top + 80f, starPaint)

            val ratingLabelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 38f
                textAlign = Paint.Align.RIGHT
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            canvas.drawText("${item.personalRating} / 5", ratingCard.right - 32f, ratingCard.top + 78f, ratingLabelPaint)
            cursorY += 166f
        } else {
            cursorY += 20f
        }

        // Genre pills
        val cleanGenres = item.genres.map { it.trim() }.filter { it.isNotEmpty() }.take(4)
        if (cleanGenres.isNotEmpty()) {
            val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(80, 255, 255, 255) }
            val pillTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#E2E8F0")
                textSize = 26f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            var chipX = 118f
            cleanGenres.forEach { genre ->
                val chipW = pillTextPaint.measureText(genre) + 44f
                if (chipX + chipW <= width - 118f) {
                    val chipRect = RectF(chipX, cursorY, chipX + chipW, cursorY + 56f)
                    canvas.drawRoundRect(chipRect, 28f, 28f, pillPaint)
                    canvas.drawText(genre, chipX + 22f, cursorY + 37f, pillTextPaint)
                    chipX += chipW + 16f
                }
            }
            cursorY += 96f
        }

        // Review / Memory note quote box
        val quote = item.personalReview.trim().ifBlank { item.memoryNote.trim() }
        if (quote.isNotBlank() && cursorY < height - 220f) {
            val availableHeight = (height - 190f - cursorY).toInt().coerceAtLeast(120)
            val quoteRect = RectF(118f, cursorY, width - 118f, cursorY + availableHeight.coerceAtMost(290))
            val quoteFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(95, 0, 0, 0) }
            val quoteBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 2f
                color = theme.cardBorder.toInt()
            }
            canvas.drawRoundRect(quoteRect, 28f, 28f, quoteFill)
            canvas.drawRoundRect(quoteRect, 28f, 28f, quoteBorder)

            val quoteTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#F1F5F9")
                textSize = 32f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.ITALIC)
            }
            val quoted = "\"$quote\""
            val quoteLayout = StaticLayout.Builder
                .obtain(quoted, 0, quoted.length, quoteTextPaint, (quoteRect.width() - 64f).toInt())
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setMaxLines(5)
                .setEllipsize(TextUtils.TruncateAt.END)
                .setLineSpacing(6f, 1.1f)
                .build()
            canvas.save()
            canvas.translate(quoteRect.left + 32f, quoteRect.top + 32f)
            quoteLayout.draw(canvas)
            canvas.restore()
        }

        // Footer
        val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#9BA3B8")
            textSize = 24f
            textAlign = Paint.Align.CENTER
        }
        val footer = if (item.tmdbId > 0L) {
            "Data by TMDB • Tracked in WatchVault"
        } else {
            "Tracked in WatchVault"
        }
        canvas.drawText(footer, width / 2f, height - 102f, footerPaint)

        return bitmap
    }
}
