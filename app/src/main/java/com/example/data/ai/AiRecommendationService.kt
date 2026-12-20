package com.example.data.ai

import android.util.Log
import com.example.model.MediaBucket
import com.example.model.MediaItem
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

enum class AiPickMood(val label: String, val promptHint: String) {
    MATCH_TASTE("Match My Taste", "Prioritize themes, pacing, and genres matching the user's highest-rated watched titles."),
    HIDDEN_GEMS("Hidden Gems", "Recommend critically acclaimed or cult-favorite titles that are less mainstream."),
    QUICK_BINGE("Quick Binge", "Recommend tight movies under 2 hours or limited/short series (1-2 seasons)."),
    DARK_GRIPPING("Dark & Gripping", "Recommend tense thrillers, mystery, sci-fi, or high-stakes drama."),
    FEEL_GOOD("Feel-Good", "Recommend uplifting, witty, heartwarming, or visually comforting titles.")
}

data class AiPickSuggestion(
    val title: String,
    val mediaType: String,
    val releaseYear: String,
    val vibeTag: String,
    val reason: String
)

data class AiPicksBatchResult(
    val tasteSummary: String,
    val suggestions: List<AiPickSuggestion>
)

class AiRecommendationService {

    private val picksSchema = Schema.obj(
        properties = mapOf(
            "tasteSummary" to Schema.string(
                description = "A concise one-sentence read of the user's taste based on their library."
            ),
            "picks" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "title" to Schema.string(
                            description = "Exact official English title of the movie or TV series."
                        ),
                        "mediaType" to Schema.enumeration(
                            values = listOf("movie", "tv"),
                            description = "Must be movie or tv."
                        ),
                        "releaseYear" to Schema.string(
                            description = "4-digit release or first-air year."
                        ),
                        "vibeTag" to Schema.string(
                            description = "Short 2-3 word vibe label."
                        ),
                        "reason" to Schema.string(
                            description = "1-2 concise sentences explaining why it fits the user's history."
                        )
                    ),
                    optionalProperties = listOf("releaseYear")
                ),
                description = "5 personalized recommendations not already in the user's vault."
            )
        )
    )

    private val systemPrompt = content {
        text(
            "You are WatchVault's personal cinema and series curator. " +
                "Recommend real, well-known or acclaimed movies, TV shows, and anime based on the user's watched history, " +
                "personal star ratings, genres, and requested mood. " +
                "Never recommend any title listed under already tracked titles. " +
                "Return exactly 5 distinct recommendations matching the JSON schema."
        )
    }

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = picksSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildConfig(ThinkingLevel.LOW),
            systemInstruction = systemPrompt
        )
    }

    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemPrompt
        )
    }

    suspend fun generateRecommendations(
        vaultItems: List<MediaItem>,
        mood: AiPickMood,
        customRequest: String,
        onStreamProgress: (Int) -> Unit = {}
    ): AiPicksBatchResult {
        val prompt = buildRecommendationPrompt(vaultItems, mood, customRequest)
        val rawJson = runWithFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onStreamProgress(buffer.length)
                }
            }
            buffer.toString()
        }
        if (rawJson.isBlank()) {
            throw IllegalStateException("AI curator returned an empty response. Please try again.")
        }
        return parseResponseJson(rawJson)
    }

    private fun buildRecommendationPrompt(
        vaultItems: List<MediaItem>,
        mood: AiPickMood,
        customRequest: String
    ): String {
        val watched = vaultItems.filter { it.bucket == MediaBucket.WATCHED.value }
        val topRated = (watched + vaultItems.filter { it.personalRating >= 4 })
            .distinctBy { it.id }
            .sortedWith(
                compareByDescending<MediaItem> { it.personalRating }
                    .thenByDescending { it.rewatchCount }
            )
            .take(15)

        val genreCounts = (watched.ifEmpty { vaultItems })
            .flatMap { it.genres }
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .take(8)
            .joinToString(", ") { "${it.key} (${it.value})" }

        val topHistoryLines = if (topRated.isEmpty()) {
            "No watched titles logged yet — use the requested mood and popular acclaimed cinema/series."
        } else {
            topRated.joinToString("\n") { item ->
                val ratingStr = if (item.personalRating > 0) "${item.personalRating}/5 stars" else "unrated"
                val genresStr = if (item.genres.isNotEmpty()) item.genres.take(3).joinToString("/") else item.category
                val noteStr = item.personalReview.trim().ifEmpty { item.memoryNote.trim() }.take(120)
                buildString {
                    append("- ${item.title} (${item.releaseYear.ifBlank { "?" }}, ${item.mediaType}, $genresStr, $ratingStr)")
                    if (noteStr.isNotEmpty()) append(" — \"$noteStr\"")
                }
            }
        }

        val excludedTitles = vaultItems
            .map { "${it.title} (${it.releaseYear})" }
            .distinct()
            .take(120)
            .joinToString("; ")

        return buildString {
            appendLine("Mood Preset: ${mood.label} — ${mood.promptHint}")
            if (customRequest.isNotBlank()) {
                appendLine("Specific User Request: ${customRequest.trim()}")
            }
            if (genreCounts.isNotBlank()) {
                appendLine("Top Genres in Library: $genreCounts")
            }
            appendLine("\nHighlighted Watch History:")
            appendLine(topHistoryLines)
            if (excludedTitles.isNotBlank()) {
                appendLine("\nAlready Tracked Titles (DO NOT RECOMMEND ANY OF THESE):")
                appendLine(excludedTitles)
            }
        }
    }

    private fun parseResponseJson(rawJson: String): AiPicksBatchResult {
        val root = JSONObject(rawJson)
        val summary = root.optString("tasteSummary", "").trim()
            .ifEmpty { "Curated picks tuned to your WatchVault library." }
        val picksArray = root.optJSONArray("picks")
        val suggestions = mutableListOf<AiPickSuggestion>()
        if (picksArray != null) {
            for (i in 0 until picksArray.length()) {
                val obj = picksArray.optJSONObject(i) ?: continue
                val title = obj.optString("title", "").trim()
                if (title.isEmpty()) continue
                val type = obj.optString("mediaType", "movie").lowercase().let {
                    if (it == "tv") "tv" else "movie"
                }
                suggestions += AiPickSuggestion(
                    title = title,
                    mediaType = type,
                    releaseYear = obj.optString("releaseYear", "").trim().take(4),
                    vibeTag = obj.optString("vibeTag", "Curated Pick").trim().take(28),
                    reason = obj.optString("reason", "").trim()
                )
            }
        }
        if (suggestions.isEmpty()) {
            throw IllegalStateException("AI curator could not assemble valid picks. Please try again.")
        }
        return AiPicksBatchResult(tasteSummary = summary, suggestions = suggestions)
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary AI model timed out after ${PRIMARY_TIMEOUT_MS}ms; failing over", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary AI model hit transient error; failing over", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private companion object {
        const val TAG = "AiRecService"
        const val PRIMARY_TIMEOUT_MS = 25_000L
        const val FALLBACK_TIMEOUT_MS = 35_000L
        val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
        val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
        val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
            "unavailable",
            "overloaded",
            "high demand",
            "resource exhausted",
            "resource_exhausted",
            "quota",
            "rate limit",
            "too many requests",
            "deadline exceeded"
        )
    }
}
