package com.example.data.tmdb

import com.example.BuildConfig
import com.example.model.MediaCategory
import com.example.model.SeasonInfo
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class TmdbMultiSearchResponse(
    val results: List<TmdbMultiSearchItem> = emptyList()
)

@JsonClass(generateAdapter = true)
data class TmdbMultiSearchItem(
    val id: Long,
    @Json(name = "media_type") val mediaType: String? = null,
    val title: String? = null,
    val name: String? = null,
    @Json(name = "poster_path") val posterPath: String? = null,
    @Json(name = "release_date") val releaseDate: String? = null,
    @Json(name = "first_air_date") val firstAirDate: String? = null,
    @Json(name = "genre_ids") val genreIds: List<Int> = emptyList(),
    val overview: String? = null
)

@JsonClass(generateAdapter = true)
data class TmdbTvDetailsResponse(
    val id: Long,
    val name: String? = null,
    val overview: String? = null,
    @Json(name = "poster_path") val posterPath: String? = null,
    @Json(name = "backdrop_path") val backdropPath: String? = null,
    @Json(name = "first_air_date") val firstAirDate: String? = null,
    @Json(name = "number_of_seasons") val numberOfSeasons: Int = 0,
    @Json(name = "number_of_episodes") val numberOfEpisodes: Int = 0,
    @Json(name = "episode_run_time") val episodeRunTime: List<Int> = emptyList(),
    @Json(name = "vote_average") val voteAverage: Double? = null,
    val status: String? = null,
    @Json(name = "next_episode_to_air") val nextEpisodeToAir: TmdbEpisodeSummary? = null,
    @Json(name = "last_episode_to_air") val lastEpisodeToAir: TmdbEpisodeSummary? = null,
    val seasons: List<TmdbSeasonSummary> = emptyList(),
    val genres: List<TmdbGenre> = emptyList(),
    val videos: TmdbVideosResponse? = null,
    val credits: TmdbCreditsResponse? = null,
    @Json(name = "watch/providers") val watchProviders: TmdbWatchProvidersResponse? = null,
    val recommendations: TmdbMultiSearchResponse? = null
)

@JsonClass(generateAdapter = true)
data class TmdbEpisodeSummary(
    @Json(name = "season_number") val seasonNumber: Int? = null,
    @Json(name = "episode_number") val episodeNumber: Int? = null,
    @Json(name = "air_date") val airDate: String? = null,
    val runtime: Int? = null
)

@JsonClass(generateAdapter = true)
data class TmdbSeasonSummary(
    @Json(name = "season_number") val seasonNumber: Int = 0,
    @Json(name = "episode_count") val episodeCount: Int = 0,
    val name: String? = null
)

@JsonClass(generateAdapter = true)
data class TmdbGenre(
    val id: Int,
    val name: String? = null
)

@JsonClass(generateAdapter = true)
data class TmdbVideosResponse(
    val results: List<TmdbVideoItem> = emptyList()
)

@JsonClass(generateAdapter = true)
data class TmdbVideoItem(
    val key: String? = null,
    val site: String? = null,
    val type: String? = null,
    val official: Boolean = false,
    val name: String? = null
)

@JsonClass(generateAdapter = true)
data class TmdbMovieDetailsResponse(
    val id: Long,
    val title: String? = null,
    val overview: String? = null,
    @Json(name = "poster_path") val posterPath: String? = null,
    @Json(name = "backdrop_path") val backdropPath: String? = null,
    @Json(name = "release_date") val releaseDate: String? = null,
    val runtime: Int? = null,
    @Json(name = "vote_average") val voteAverage: Double? = null,
    val status: String? = null,
    @Json(name = "belongs_to_collection") val belongsToCollection: TmdbCollectionRef? = null,
    val genres: List<TmdbGenre> = emptyList(),
    val videos: TmdbVideosResponse? = null,
    val credits: TmdbCreditsResponse? = null,
    @Json(name = "watch/providers") val watchProviders: TmdbWatchProvidersResponse? = null,
    val recommendations: TmdbMultiSearchResponse? = null
)

@JsonClass(generateAdapter = true)
data class TmdbCollectionRef(
    val id: Long,
    val name: String? = null
)

@JsonClass(generateAdapter = true)
data class TmdbCollectionResponse(
    val id: Long,
    val name: String? = null,
    val parts: List<TmdbCollectionPart> = emptyList()
)

@JsonClass(generateAdapter = true)
data class TmdbCollectionPart(
    val id: Long,
    val title: String? = null,
    @Json(name = "poster_path") val posterPath: String? = null,
    @Json(name = "release_date") val releaseDate: String? = null,
    @Json(name = "genre_ids") val genreIds: List<Int> = emptyList()
)

interface TmdbApi {
    @GET("search/multi")
    suspend fun searchMulti(
        @Query("api_key") apiKey: String,
        @Query("query") query: String,
        @Query("include_adult") includeAdult: Boolean = false
    ): TmdbMultiSearchResponse

    @GET("tv/{tmdb_id}")
    suspend fun getTvDetails(
        @Path("tmdb_id") tmdbId: Long,
        @Query("api_key") apiKey: String,
        @Query("append_to_response") appendToResponse: String? = null
    ): TmdbTvDetailsResponse

    @GET("movie/{tmdb_id}")
    suspend fun getMovieDetails(
        @Path("tmdb_id") tmdbId: Long,
        @Query("api_key") apiKey: String,
        @Query("append_to_response") appendToResponse: String? = null
    ): TmdbMovieDetailsResponse

    @GET("collection/{collection_id}")
    suspend fun getCollectionDetails(
        @Path("collection_id") collectionId: Long,
        @Query("api_key") apiKey: String
    ): TmdbCollectionResponse

    @GET("trending/{media_type}/day")
    suspend fun getTrending(
        @Path("media_type") mediaType: String,
        @Query("api_key") apiKey: String
    ): TmdbMultiSearchResponse

    @GET("discover/movie")
    suspend fun discoverMovies(
        @Query("api_key") apiKey: String,
        @Query("with_genres") withGenres: Int,
        @Query("sort_by") sortBy: String = "popularity.desc",
        @Query("include_adult") includeAdult: Boolean = false
    ): TmdbMultiSearchResponse

    @GET("discover/tv")
    suspend fun discoverTv(
        @Query("api_key") apiKey: String,
        @Query("with_genres") withGenres: Int,
        @Query("sort_by") sortBy: String = "popularity.desc",
        @Query("include_adult") includeAdult: Boolean = false
    ): TmdbMultiSearchResponse

    @GET("tv/{tmdb_id}/season/{season_number}")
    suspend fun getSeasonDetails(
        @Path("tmdb_id") tmdbId: Long,
        @Path("season_number") seasonNumber: Int,
        @Query("api_key") apiKey: String
    ): TmdbSeasonDetailsResponse
}

data class TmdbSearchCandidate(
    val tmdbId: Long,
    val mediaType: String,
    val suggestedCategory: MediaCategory,
    val title: String,
    val posterPath: String?,
    val releaseYear: String,
    val overview: String
)

data class TmdbResolvedDetails(
    val tmdbId: Long,
    val mediaType: String,
    val title: String,
    val posterPath: String?,
    val releaseYear: String,
    val seasonsMap: List<SeasonInfo>,
    val totalSeasons: Int,
    val seriesStatus: String,
    val nextEpisodeAirDate: String?,
    val nextReleaseDate: String?,
    val collectionId: Long?,
    val collectionName: String?,
    val sequelInfo: String?,
    val hasReleasedSequel: Boolean,
    val genres: List<String> = emptyList(),
    val runtimeMinutes: Int = 0
)

data class TmdbFranchisePart(
    val tmdbId: Long,
    val title: String,
    val posterPath: String?,
    val releaseDate: String?,
    val isAnimation: Boolean
)

data class TmdbRichDetailInfo(
    val tmdbId: Long,
    val mediaType: String,
    val title: String,
    val overview: String,
    val backdropUrl: String?,
    val posterUrl: String?,
    val genres: List<String>,
    val runtimeMinutes: Int?,
    val tmdbScore: Double?,
    val trailerYoutubeKey: String?,
    val collectionName: String?,
    val franchiseParts: List<TmdbFranchisePart>,
    val nextSequel: TmdbFranchisePart?,
    val cast: List<TmdbCastMember> = emptyList(),
    val watchProviderInfo: TmdbWatchProviderInfo? = null,
    val similarTitles: List<TmdbSearchCandidate> = emptyList()
)

class TmdbService(
    private val apiKeyProvider: () -> String = { BuildConfig.TMDB_API_KEY },
    private val proxyBaseUrlProvider: () -> String = { BuildConfig.TMDB_PROXY_BASE_URL }
) {
    private val resolvedProxyBaseUrl: String? by lazy {
        normalizeProxyBaseUrl(proxyBaseUrlProvider())
    }

    private val api: TmdbApi by lazy {
        val logging = HttpLoggingInterceptor { message ->
            android.util.Log.d("TmdbHttp", redactApiKeyInLog(message))
        }.apply {
            level = if (BuildConfig.DEBUG) {
                HttpLoggingInterceptor.Level.BASIC
            } else {
                HttpLoggingInterceptor.Level.NONE
            }
        }
        val usingProxy = resolvedProxyBaseUrl != null
        val client = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .apply {
                if (usingProxy) {
                    // Proxy holds the real TMDB API key server-side; never transmit client keys
                    addInterceptor { chain ->
                        val original = chain.request()
                        val cleanedUrl = original.url.newBuilder()
                            .removeAllQueryParameters("api_key")
                            .build()
                        chain.proceed(original.newBuilder().url(cleanedUrl).build())
                    }
                }
            }
            .addInterceptor(logging)
            .build()

        val baseUrl = resolvedProxyBaseUrl ?: DEFAULT_TMDB_BASE_URL
        Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(client)
            .addConverterFactory(MoshiConverterFactory.create())
            .build()
            .create(TmdbApi::class.java)
    }

    fun isUsingProxy(): Boolean = resolvedProxyBaseUrl != null

    fun isApiKeyConfigured(): Boolean {
        if (resolvedProxyBaseUrl != null) return true
        val key = apiKeyProvider().trim()
        return key.isNotEmpty() && key != "YOUR_TMDB_API_KEY"
    }

    private fun requireApiKey(): String {
        if (resolvedProxyBaseUrl != null) return ""
        val key = apiKeyProvider().trim()
        check(key.isNotEmpty() && key != "YOUR_TMDB_API_KEY") {
            "TMDB_API_KEY is not configured. Add TMDB_PROXY_BASE_URL or TMDB_API_KEY in Secrets."
        }
        return key
    }

    companion object {
        const val DEFAULT_TMDB_BASE_URL = "https://api.themoviedb.org/3/"
        private val API_KEY_LOG_REGEX = Regex("""([?&]api_key=)[^&\s]+""", RegexOption.IGNORE_CASE)

        /**
         * Validates and normalizes an optional TMDB proxy base URL.
         * Only strict HTTPS URLs with a valid host and no embedded userinfo are accepted.
         */
        fun normalizeProxyBaseUrl(rawUrl: String): String? {
            val trimmed = rawUrl.trim()
            if (trimmed.isEmpty()) return null
            val uri = try {
                java.net.URI(trimmed)
            } catch (_: Exception) {
                return null
            }
            if (!uri.scheme.equals("https", ignoreCase = true)) return null
            if (uri.host.isNullOrBlank()) return null
            if (!uri.userInfo.isNullOrBlank()) return null
            if (!uri.query.isNullOrBlank() || !uri.fragment.isNullOrBlank()) return null
            return if (trimmed.endsWith("/")) trimmed else "$trimmed/"
        }

        /**
         * Redacts api_key query parameters before HTTP debug log output.
         */
        fun redactApiKeyInLog(message: String): String =
            API_KEY_LOG_REGEX.replace(message, "$1REDACTED")
    }

    suspend fun searchMulti(query: String): Result<List<TmdbSearchCandidate>> = runCatching {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return@runCatching emptyList()
        val key = requireApiKey()
        val response = api.searchMulti(apiKey = key, query = trimmed, includeAdult = false)
        response.results
            .filter { it.mediaType == "movie" || it.mediaType == "tv" }
            .map { mapSearchItem(it, fallbackMediaType = null) }
    }

    suspend fun fetchTrending(filter: TmdbBrowseMediaFilter): Result<List<TmdbSearchCandidate>> = runCatching {
        val key = requireApiKey()
        val response = api.getTrending(mediaType = filter.trendingPath, apiKey = key)
        val fallbackType = when (filter) {
            TmdbBrowseMediaFilter.MOVIE -> "movie"
            TmdbBrowseMediaFilter.TV -> "tv"
            TmdbBrowseMediaFilter.ALL -> null
        }
        response.results
            .mapNotNull { item ->
                val resolvedType = item.mediaType ?: fallbackType
                if (resolvedType == "movie" || resolvedType == "tv") {
                    mapSearchItem(item, fallbackMediaType = resolvedType)
                } else {
                    null
                }
            }
            .take(20)
    }

    suspend fun discoverByGenre(
        filter: TmdbBrowseMediaFilter,
        genre: TmdbBrowseGenre
    ): Result<List<TmdbSearchCandidate>> = runCatching {
        val key = requireApiKey()
        when (filter) {
            TmdbBrowseMediaFilter.MOVIE -> {
                api.discoverMovies(apiKey = key, withGenres = genre.movieGenreId)
                    .results
                    .map { mapSearchItem(it, fallbackMediaType = "movie") }
                    .take(20)
            }
            TmdbBrowseMediaFilter.TV -> {
                api.discoverTv(apiKey = key, withGenres = genre.tvGenreId)
                    .results
                    .map { mapSearchItem(it, fallbackMediaType = "tv") }
                    .take(20)
            }
            TmdbBrowseMediaFilter.ALL -> {
                val movies = api.discoverMovies(apiKey = key, withGenres = genre.movieGenreId)
                    .results
                    .map { mapSearchItem(it, fallbackMediaType = "movie") }
                    .take(10)
                val tv = api.discoverTv(apiKey = key, withGenres = genre.tvGenreId)
                    .results
                    .map { mapSearchItem(it, fallbackMediaType = "tv") }
                    .take(10)
                movies.zip(tv).flatMap { listOf(it.first, it.second) } +
                    if (movies.size > tv.size) movies.drop(tv.size) else tv.drop(movies.size)
            }
        }
    }

    suspend fun fetchSeasonEpisodes(
        tmdbId: Long,
        seasonNumber: Int
    ): Result<List<TmdbSeasonEpisode>> = runCatching {
        val key = requireApiKey()
        val response = api.getSeasonDetails(
            tmdbId = tmdbId,
            seasonNumber = seasonNumber,
            apiKey = key
        )
        response.episodes
            .sortedBy { it.episodeNumber }
            .map { ep ->
                TmdbSeasonEpisode(
                    id = ep.id,
                    seasonNumber = ep.seasonNumber,
                    episodeNumber = ep.episodeNumber,
                    title = ep.name?.trim().orEmpty().ifEmpty { "Episode ${ep.episodeNumber}" },
                    overview = ep.overview?.trim().orEmpty(),
                    airDate = ep.airDate?.takeIf { it.isNotBlank() },
                    runtimeMinutes = ep.runtime?.takeIf { it > 0 },
                    stillUrl = ep.stillPath?.takeIf { it.isNotBlank() }?.let { "https://image.tmdb.org/t/p/w300$it" }
                )
            }
    }

    private fun mapSearchItem(
        item: TmdbMultiSearchItem,
        fallbackMediaType: String?
    ): TmdbSearchCandidate {
        val type = item.mediaType ?: fallbackMediaType ?: "movie"
        val isAnimation = item.genreIds.contains(16)
        val category = when {
            isAnimation -> MediaCategory.ANIMATION
            type == "tv" -> MediaCategory.TV_SHOW
            else -> MediaCategory.MOVIE
        }
        val rawDate = if (type == "tv") item.firstAirDate else item.releaseDate
        val year = rawDate?.take(4)?.takeIf { it.length == 4 } ?: ""
        val title = (item.title ?: item.name ?: "Untitled").trim()
        return TmdbSearchCandidate(
            tmdbId = item.id,
            mediaType = type,
            suggestedCategory = category,
            title = title,
            posterPath = item.posterPath,
            releaseYear = year,
            overview = item.overview?.trim().orEmpty()
        )
    }

    suspend fun fetchFullDetails(
        tmdbId: Long,
        mediaType: String,
        includeSpecials: Boolean = false
    ): Result<TmdbResolvedDetails> = runCatching {
        val key = requireApiKey()
        if (mediaType == "tv") {
            val tv = api.getTvDetails(tmdbId = tmdbId, apiKey = key)
            val seasons = tv.seasons
                .filter { includeSpecials || it.seasonNumber != 0 }
                .sortedBy { it.seasonNumber }
                .map { SeasonInfo(seasonNumber = it.seasonNumber, episodeCount = it.episodeCount) }
            val year = tv.firstAirDate?.take(4)?.takeIf { it.length == 4 } ?: ""
            val airDate = tv.nextEpisodeToAir?.airDate?.takeIf { it.isNotBlank() }
            TmdbResolvedDetails(
                tmdbId = tv.id,
                mediaType = "tv",
                title = tv.name?.trim().orEmpty().ifEmpty { "Untitled Series" },
                posterPath = tv.posterPath,
                releaseYear = year,
                seasonsMap = seasons,
                totalSeasons = tv.numberOfSeasons.coerceAtLeast(seasons.count { it.seasonNumber > 0 }),
                seriesStatus = tv.status?.trim().orEmpty().ifEmpty { "Returning Series" },
                nextEpisodeAirDate = airDate,
                nextReleaseDate = airDate,
                collectionId = null,
                collectionName = null,
                sequelInfo = tv.nextEpisodeToAir?.let { next ->
                    val s = next.seasonNumber ?: 0
                    val e = next.episodeNumber ?: 0
                    val date = next.airDate ?: "TBA"
                    "Next: S${s.toString().padStart(2, '0')}E${e.toString().padStart(2, '0')} ($date)"
                },
                hasReleasedSequel = false,
                genres = tv.genres.mapNotNull { it.name?.trim()?.takeIf { n -> n.isNotBlank() } }.distinct().take(20),
                runtimeMinutes = (tv.episodeRunTime.firstOrNull { it > 0 } ?: tv.lastEpisodeToAir?.runtime ?: 0).coerceIn(0, 1000)
            )
        } else {
            val movie = api.getMovieDetails(tmdbId = tmdbId, apiKey = key)
            val year = movie.releaseDate?.take(4)?.takeIf { it.length == 4 } ?: ""
            val collectionRef = movie.belongsToCollection
            var sequelSummary: String? = null
            var sequelReleaseDate: String? = null
            var sequelReleased = false

            if (collectionRef != null) {
                val collection = api.getCollectionDetails(collectionId = collectionRef.id, apiKey = key)
                val sortedParts = collection.parts.sortedWith(
                    compareBy<TmdbCollectionPart> { it.releaseDate.isNullOrBlank() }
                        .thenBy { it.releaseDate ?: "9999-12-31" }
                )
                val currentIndex = sortedParts.indexOfFirst { it.id == movie.id }
                if (currentIndex >= 0 && sortedParts.isNotEmpty()) {
                    val position = currentIndex + 1
                    val total = sortedParts.size
                    val nextPart = sortedParts.getOrNull(currentIndex + 1)
                    if (nextPart != null) {
                        val nextDate = nextPart.releaseDate?.takeIf { it.isNotBlank() }
                        val nextTitle = nextPart.title?.trim().orEmpty().ifEmpty { "Sequel" }
                        sequelSummary = "Part $position of $total • Next: $nextTitle (${nextDate ?: "TBA"})"
                        sequelReleaseDate = nextDate
                        sequelReleased = isDateReleased(nextPart.releaseDate)
                    } else {
                        sequelSummary = "Part $position of $total (Latest in franchise)"
                    }
                }
            }

            TmdbResolvedDetails(
                tmdbId = movie.id,
                mediaType = "movie",
                title = movie.title?.trim().orEmpty().ifEmpty { "Untitled Movie" },
                posterPath = movie.posterPath,
                releaseYear = year,
                seasonsMap = emptyList(),
                totalSeasons = 1,
                seriesStatus = movie.status?.trim().orEmpty().ifEmpty { "Released" },
                nextEpisodeAirDate = null,
                nextReleaseDate = sequelReleaseDate,
                collectionId = collectionRef?.id,
                collectionName = collectionRef?.name,
                sequelInfo = sequelSummary,
                hasReleasedSequel = sequelReleased,
                genres = movie.genres.mapNotNull { it.name?.trim()?.takeIf { n -> n.isNotBlank() } }.distinct().take(20),
                runtimeMinutes = (movie.runtime ?: 0).coerceIn(0, 1000)
            )
        }
    }

    suspend fun fetchRichDetailInfo(
        tmdbId: Long,
        mediaType: String,
        regionOverride: String = ""
    ): Result<TmdbRichDetailInfo> = runCatching {
        val key = requireApiKey()
        val regionCode = resolveRegionCode(regionOverride)
        val appendFields = "videos,credits,watch/providers,recommendations"
        if (mediaType == "tv") {
            val tv = api.getTvDetails(tmdbId = tmdbId, apiKey = key, appendToResponse = appendFields)
            TmdbRichDetailInfo(
                tmdbId = tv.id,
                mediaType = "tv",
                title = tv.name?.trim().orEmpty().ifEmpty { "Untitled Series" },
                overview = tv.overview?.trim().orEmpty(),
                backdropUrl = tv.backdropPath?.takeIf { it.isNotBlank() }?.let { "https://image.tmdb.org/t/p/w780$it" },
                posterUrl = tv.posterPath?.takeIf { it.isNotBlank() }?.let { "https://image.tmdb.org/t/p/w342$it" },
                genres = tv.genres.mapNotNull { it.name?.takeIf { n -> n.isNotBlank() } },
                runtimeMinutes = (tv.episodeRunTime.firstOrNull { it > 0 } ?: tv.lastEpisodeToAir?.runtime)?.takeIf { it > 0 },
                tmdbScore = tv.voteAverage?.takeIf { it > 0.0 },
                trailerYoutubeKey = pickBestYoutubeTrailerKey(tv.videos),
                collectionName = null,
                franchiseParts = emptyList(),
                nextSequel = null,
                cast = mapCast(tv.credits),
                watchProviderInfo = mapWatchProviders(tv.watchProviders, regionCode),
                similarTitles = mapSimilarTitles(tv.recommendations, fallbackType = "tv")
            )
        } else {
            val movie = api.getMovieDetails(tmdbId = tmdbId, apiKey = key, appendToResponse = appendFields)
            val collectionRef = movie.belongsToCollection
            var franchiseParts = emptyList<TmdbFranchisePart>()
            var nextSequel: TmdbFranchisePart? = null
            if (collectionRef != null) {
                val collection = api.getCollectionDetails(collectionId = collectionRef.id, apiKey = key)
                val sorted = collection.parts.sortedWith(
                    compareBy<TmdbCollectionPart> { it.releaseDate.isNullOrBlank() }
                        .thenBy { it.releaseDate ?: "9999-12-31" }
                )
                franchiseParts = sorted.map { part ->
                    TmdbFranchisePart(
                        tmdbId = part.id,
                        title = part.title?.trim().orEmpty().ifEmpty { "Untitled" },
                        posterPath = part.posterPath,
                        releaseDate = part.releaseDate?.takeIf { it.isNotBlank() },
                        isAnimation = part.genreIds.contains(16)
                    )
                }
                val idx = franchiseParts.indexOfFirst { it.tmdbId == movie.id }
                if (idx >= 0) {
                    nextSequel = franchiseParts.getOrNull(idx + 1)
                }
            }
            TmdbRichDetailInfo(
                tmdbId = movie.id,
                mediaType = "movie",
                title = movie.title?.trim().orEmpty().ifEmpty { "Untitled Movie" },
                overview = movie.overview?.trim().orEmpty(),
                backdropUrl = movie.backdropPath?.takeIf { it.isNotBlank() }?.let { "https://image.tmdb.org/t/p/w780$it" },
                posterUrl = movie.posterPath?.takeIf { it.isNotBlank() }?.let { "https://image.tmdb.org/t/p/w342$it" },
                genres = movie.genres.mapNotNull { it.name?.takeIf { n -> n.isNotBlank() } },
                runtimeMinutes = movie.runtime?.takeIf { it > 0 },
                tmdbScore = movie.voteAverage?.takeIf { it > 0.0 },
                trailerYoutubeKey = pickBestYoutubeTrailerKey(movie.videos),
                collectionName = collectionRef?.name,
                franchiseParts = franchiseParts,
                nextSequel = nextSequel,
                cast = mapCast(movie.credits),
                watchProviderInfo = mapWatchProviders(movie.watchProviders, regionCode),
                similarTitles = mapSimilarTitles(movie.recommendations, fallbackType = "movie")
            )
        }
    }

    fun resolveRegionCode(regionOverride: String): String {
        val cleanOverride = regionOverride.trim().uppercase()
        if (cleanOverride.length == 2 && cleanOverride.all { it.isLetter() }) {
            return cleanOverride
        }
        val deviceCountry = Locale.getDefault().country.uppercase()
        return if (deviceCountry.length == 2 && deviceCountry.all { it.isLetter() }) {
            deviceCountry
        } else {
            "US"
        }
    }

    private fun mapCast(credits: TmdbCreditsResponse?): List<TmdbCastMember> {
        return credits?.cast.orEmpty()
            .sortedBy { it.order }
            .take(12)
            .mapNotNull { actor ->
                val name = actor.name?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
                TmdbCastMember(
                    id = actor.id,
                    name = name,
                    character = actor.character?.trim().orEmpty(),
                    profileUrl = actor.profilePath?.takeIf { it.isNotBlank() }?.let { "https://image.tmdb.org/t/p/w185$it" }
                )
            }
    }

    private fun mapWatchProviders(
        response: TmdbWatchProvidersResponse?,
        regionCode: String
    ): TmdbWatchProviderInfo? {
        val results = response?.results ?: return null
        val countryData = results[regionCode] ?: return TmdbWatchProviderInfo(
            regionCode = regionCode,
            justWatchLink = null,
            streamProviders = emptyList(),
            rentOrBuyProviders = emptyList()
        )
        val stream = (countryData.flatrate.map { it to "Stream" } +
            countryData.free.map { it to "Free" } +
            countryData.ads.map { it to "Ads" })
            .distinctBy { it.first.providerId }
            .sortedBy { it.first.displayPriority }
            .take(8)
            .mapNotNull { (dto, tier) ->
                val name = dto.providerName?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
                TmdbWatchProviderBadge(
                    providerId = dto.providerId,
                    name = name,
                    logoUrl = dto.logoPath?.takeIf { it.isNotBlank() }?.let { "https://image.tmdb.org/t/p/w92$it" },
                    tier = tier
                )
            }
        val rentOrBuy = (countryData.rent.map { it to "Rent" } + countryData.buy.map { it to "Buy" })
            .distinctBy { it.first.providerId }
            .sortedBy { it.first.displayPriority }
            .take(6)
            .mapNotNull { (dto, tier) ->
                val name = dto.providerName?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
                TmdbWatchProviderBadge(
                    providerId = dto.providerId,
                    name = name,
                    logoUrl = dto.logoPath?.takeIf { it.isNotBlank() }?.let { "https://image.tmdb.org/t/p/w92$it" },
                    tier = tier
                )
            }
        return TmdbWatchProviderInfo(
            regionCode = regionCode,
            justWatchLink = countryData.link,
            streamProviders = stream,
            rentOrBuyProviders = rentOrBuy
        )
    }

    private fun mapSimilarTitles(
        recs: TmdbMultiSearchResponse?,
        fallbackType: String
    ): List<TmdbSearchCandidate> {
        return recs?.results.orEmpty()
            .map { mapSearchItem(it, fallbackMediaType = fallbackType) }
            .take(10)
    }

    private fun pickBestYoutubeTrailerKey(videos: TmdbVideosResponse?): String? {
        val ytVideos = videos?.results.orEmpty()
            .filter { it.site.equals("YouTube", ignoreCase = true) && !it.key.isNullOrBlank() }
        return (ytVideos.firstOrNull { it.type.equals("Trailer", ignoreCase = true) && it.official }
            ?: ytVideos.firstOrNull { it.type.equals("Trailer", ignoreCase = true) }
            ?: ytVideos.firstOrNull { it.type.equals("Teaser", ignoreCase = true) }
            ?: ytVideos.firstOrNull())?.key
    }

    private fun isDateReleased(releaseDate: String?): Boolean {
        if (releaseDate.isNullOrBlank() || releaseDate.length < 10) return false
        return try {
            val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
            val parsed = fmt.parse(releaseDate.take(10)) ?: return false
            !parsed.after(Date())
        } catch (_: Exception) {
            false
        }
    }
}
