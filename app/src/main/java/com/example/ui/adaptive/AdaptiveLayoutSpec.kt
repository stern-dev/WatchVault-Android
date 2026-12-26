package com.example.ui.adaptive

import android.app.Activity
import android.content.ClipData
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Rect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowInfoTracker
import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

const val DEFAULT_SPLIT_PANE_RATIO = 0.46f
const val MIN_SPLIT_PANE_RATIO = 0.34f
const val MAX_SPLIT_PANE_RATIO = 0.62f
const val MIN_SPLIT_PANE_WIDTH_DP = 300f
const val SPLIT_PANE_WIDTH_BREAKPOINT_DP = 720f
const val NAV_RAIL_WIDTH_BREAKPOINT_DP = 600f
const val COMPACT_WIDTH_BREAKPOINT_DP = 420f
const val SHORT_HEIGHT_BREAKPOINT_DP = 520f

data class FoldFeatureSnapshot(
    val isSeparating: Boolean,
    val isVertical: Boolean,
    val isHalfOpened: Boolean,
    val isOccluding: Boolean,
    val boundsLeftPx: Int,
    val boundsTopPx: Int,
    val boundsRightPx: Int,
    val boundsBottomPx: Int
)

data class WindowLayoutSpec(
    val windowWidthDp: Float,
    val windowHeightDp: Float,
    val isCompactWidth: Boolean,
    val isShortHeight: Boolean,
    val useNavRail: Boolean,
    val isSplitPane: Boolean,
    val isBookPosture: Boolean,
    val isTabletopPosture: Boolean,
    val hasVerticalSeparatingHinge: Boolean,
    val verticalHingeSplitRatio: Float?,
    val horizontalHingeTopFraction: Float?,
    val hideBottomBarForIme: Boolean
) {
    val isCompactChrome: Boolean
        get() = isCompactWidth || isShortHeight
}

/**
 * Pure adaptive layout resolver combining live container dimensions, IME state,
 * and optional foldable hinge geometry.
 */
fun computeAdaptiveLayoutSpec(
    windowWidthDp: Float,
    windowHeightDp: Float,
    containerWidthPx: Int,
    containerHeightPx: Int,
    isImeVisible: Boolean = false,
    foldFeature: FoldFeatureSnapshot? = null
): WindowLayoutSpec {
    val isCompactWidth = windowWidthDp < COMPACT_WIDTH_BREAKPOINT_DP
    val isShortHeight = windowHeightDp < SHORT_HEIGHT_BREAKPOINT_DP
    val useNavRail = windowWidthDp >= NAV_RAIL_WIDTH_BREAKPOINT_DP

    val hasVerticalSeparatingHinge = foldFeature != null &&
        foldFeature.isVertical &&
        (foldFeature.isSeparating || foldFeature.isOccluding || foldFeature.isHalfOpened)
    val isBookPosture = hasVerticalSeparatingHinge && foldFeature?.isHalfOpened == true

    val hasHorizontalSeparatingHinge = foldFeature != null &&
        !foldFeature.isVertical &&
        (foldFeature.isSeparating || foldFeature.isHalfOpened)
    val isTabletopPosture = hasHorizontalSeparatingHinge && foldFeature?.isHalfOpened == true

    val verticalHingeRatio = if (hasVerticalSeparatingHinge && containerWidthPx > 0 && foldFeature != null) {
        val hingeCenterPx = (foldFeature.boundsLeftPx + foldFeature.boundsRightPx) / 2f
        (hingeCenterPx / containerWidthPx.toFloat()).coerceIn(0.25f, 0.75f)
    } else {
        null
    }

    val horizontalHingeTopFraction = if (isTabletopPosture && containerHeightPx > 0 && foldFeature != null) {
        val hingeTopPx = foldFeature.boundsTopPx.toFloat()
        (hingeTopPx / containerHeightPx.toFloat()).coerceIn(0.25f, 0.72f)
    } else {
        null
    }

    val canFitSplitPanes = windowWidthDp >= SPLIT_PANE_WIDTH_BREAKPOINT_DP || hasVerticalSeparatingHinge

    return WindowLayoutSpec(
        windowWidthDp = windowWidthDp,
        windowHeightDp = windowHeightDp,
        isCompactWidth = isCompactWidth,
        isShortHeight = isShortHeight,
        useNavRail = useNavRail,
        isSplitPane = canFitSplitPanes,
        isBookPosture = isBookPosture,
        isTabletopPosture = isTabletopPosture,
        hasVerticalSeparatingHinge = hasVerticalSeparatingHinge,
        verticalHingeSplitRatio = verticalHingeRatio,
        horizontalHingeTopFraction = horizontalHingeTopFraction,
        hideBottomBarForIme = !useNavRail && isShortHeight && isImeVisible
    )
}

/**
 * Clamps a split-pane ratio safely within [MIN_SPLIT_PANE_RATIO]..[MAX_SPLIT_PANE_RATIO]
 * while also honoring a minimum width of [MIN_SPLIT_PANE_WIDTH_DP] per pane when possible.
 */
fun clampSplitRatio(
    requestedRatio: Float,
    availableWidthDp: Float,
    minRatio: Float = MIN_SPLIT_PANE_RATIO,
    maxRatio: Float = MAX_SPLIT_PANE_RATIO,
    minPaneWidthDp: Float = MIN_SPLIT_PANE_WIDTH_DP
): Float {
    if (availableWidthDp <= 0f) {
        return requestedRatio.coerceIn(minRatio, maxRatio)
    }
    val minFromWidth = (minPaneWidthDp / availableWidthDp).coerceAtMost(0.5f)
    val maxFromWidth = (1f - minFromWidth).coerceAtLeast(0.5f)
    val effectiveMin = maxOf(minRatio, minFromWidth).coerceAtMost(0.5f)
    val effectiveMax = minOf(maxRatio, maxFromWidth).coerceAtLeast(0.5f)
    return if (effectiveMin >= effectiveMax) {
        0.5f
    } else {
        requestedRatio.coerceIn(effectiveMin, effectiveMax)
    }
}

/**
 * Extracts a clean movie/show search query from dragged text or URLs (e.g., TMDB, IMDb,
 * YouTube, or browser share snippets) dropped from another split-screen app.
 */
fun extractSearchQueryFromDrop(rawInput: String?): String {
    if (rawInput.isNullOrBlank()) return ""
    val lines = rawInput
        .lineSequence()
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .toList()
    if (lines.isEmpty()) return ""

    // Prefer a non-URL line if both a title and link were shared together
    val candidateLine = lines.firstOrNull { !it.startsWith("http://", ignoreCase = true) && !it.startsWith("https://", ignoreCase = true) }
        ?: lines.first()

    val extracted = if (
        candidateLine.startsWith("http://", ignoreCase = true) ||
        candidateLine.startsWith("https://", ignoreCase = true)
    ) {
        extractTitleFromUrl(candidateLine)
    } else {
        candidateLine
    }

    return extracted
        .trim()
        .trim('"', '\'', '“', '”', '‘', '’')
        .replace(Regex("\\s+"), " ")
        .take(100)
        .trim()
}

fun extractQueryFromClipData(clipData: ClipData?): String {
    if (clipData == null || clipData.itemCount <= 0) return ""
    val parts = buildList {
        for (i in 0 until clipData.itemCount) {
            val item = clipData.getItemAt(i) ?: continue
            val text = item.text?.toString()?.trim()
            if (!text.isNullOrEmpty()) add(text)
            val uri = item.uri?.toString()?.trim()
            if (!uri.isNullOrEmpty()) add(uri)
        }
    }
    return extractSearchQueryFromDrop(parts.joinToString("\n"))
}

private fun extractTitleFromUrl(url: String): String {
    return try {
        val uri = URI(url)
        val path = uri.path.orEmpty().trim('/')
        // TMDB movie/tv slug pattern: /movie/693134-dune-part-two or /tv/95396-severance
        val tmdbSlugMatch = Regex("^(?:movie|tv)/\\d+-([a-zA-Z0-9-]+)").find(path)
        if (tmdbSlugMatch != null) {
            return tmdbSlugMatch.groupValues[1].replace('-', ' ')
        }
        // Query param ?q= or ?query= (e.g., search links)
        val query = uri.rawQuery.orEmpty()
        if (query.isNotBlank()) {
            query.split('&').forEach { param ->
                val pair = param.split('=', limit = 2)
                if (pair.size == 2 && (pair[0] == "q" || pair[0] == "query" || pair[0] == "search_query")) {
                    val decoded = URLDecoder.decode(pair[1], StandardCharsets.UTF_8.name())
                    if (decoded.isNotBlank()) return decoded
                }
            }
        }
        // IMDb ID links carry no readable title, fall back cleanly to the ID or last readable segment
        val segments = path.split('/').filter { it.isNotBlank() }
        val readable = segments.lastOrNull { seg ->
            seg.any(Char::isLetter) && !seg.matches(Regex("^tt\\d+$")) && !seg.matches(Regex("^\\d+$"))
        }
        readable?.replace('-', ' ')?.replace('_', ' ')
            ?: segments.lastOrNull().orEmpty()
    } catch (_: Exception) {
        url
    }
}

tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
fun rememberFoldFeatureSnapshot(): State<FoldFeatureSnapshot?> {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    return produceState<FoldFeatureSnapshot?>(initialValue = null, key1 = activity) {
        if (activity == null) {
            value = null
            return@produceState
        }
        try {
            WindowInfoTracker.getOrCreate(activity)
                .windowLayoutInfo(activity)
                .collect { layoutInfo ->
                    val fold = layoutInfo.displayFeatures
                        .filterIsInstance<FoldingFeature>()
                        .firstOrNull()
                    value = fold?.toSnapshot()
                }
        } catch (_: Exception) {
            value = null
        }
    }
}

private fun FoldingFeature.toSnapshot(): FoldFeatureSnapshot {
    val rect: Rect = bounds
    return FoldFeatureSnapshot(
        isSeparating = isSeparating,
        isVertical = orientation == FoldingFeature.Orientation.VERTICAL,
        isHalfOpened = state == FoldingFeature.State.HALF_OPENED,
        isOccluding = occlusionType == FoldingFeature.OcclusionType.FULL,
        boundsLeftPx = rect.left,
        boundsTopPx = rect.top,
        boundsRightPx = rect.right,
        boundsBottomPx = rect.bottom
    )
}
