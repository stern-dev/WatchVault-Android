package com.example.data.tmdb

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class TmdbCreditsResponse(
    val cast: List<TmdbCastMemberDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class TmdbCastMemberDto(
    val id: Long,
    val name: String? = null,
    val character: String? = null,
    @Json(name = "profile_path") val profilePath: String? = null,
    val order: Int = 0
)

@JsonClass(generateAdapter = true)
data class TmdbWatchProvidersResponse(
    val results: Map<String, TmdbCountryWatchProviders> = emptyMap()
)

@JsonClass(generateAdapter = true)
data class TmdbCountryWatchProviders(
    val link: String? = null,
    val flatrate: List<TmdbWatchProviderDto> = emptyList(),
    val free: List<TmdbWatchProviderDto> = emptyList(),
    val ads: List<TmdbWatchProviderDto> = emptyList(),
    val rent: List<TmdbWatchProviderDto> = emptyList(),
    val buy: List<TmdbWatchProviderDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class TmdbWatchProviderDto(
    @Json(name = "provider_id") val providerId: Int,
    @Json(name = "provider_name") val providerName: String? = null,
    @Json(name = "logo_path") val logoPath: String? = null,
    @Json(name = "display_priority") val displayPriority: Int = 999
)

@JsonClass(generateAdapter = true)
data class TmdbSeasonDetailsResponse(
    @Json(name = "season_number") val seasonNumber: Int = 0,
    val name: String? = null,
    val episodes: List<TmdbEpisodeDetailDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class TmdbEpisodeDetailDto(
    val id: Long,
    @Json(name = "episode_number") val episodeNumber: Int = 0,
    @Json(name = "season_number") val seasonNumber: Int = 0,
    val name: String? = null,
    val overview: String? = null,
    @Json(name = "air_date") val airDate: String? = null,
    val runtime: Int? = null,
    @Json(name = "still_path") val stillPath: String? = null
)

data class TmdbCastMember(
    val id: Long,
    val name: String,
    val character: String,
    val profileUrl: String?
)

data class TmdbWatchProviderBadge(
    val providerId: Int,
    val name: String,
    val logoUrl: String?,
    val tier: String
)

data class TmdbWatchProviderInfo(
    val regionCode: String,
    val justWatchLink: String?,
    val streamProviders: List<TmdbWatchProviderBadge>,
    val rentOrBuyProviders: List<TmdbWatchProviderBadge>
)

data class TmdbSeasonEpisode(
    val id: Long,
    val seasonNumber: Int,
    val episodeNumber: Int,
    val title: String,
    val overview: String,
    val airDate: String?,
    val runtimeMinutes: Int?,
    val stillUrl: String?
)

enum class TmdbBrowseMediaFilter(val label: String, val trendingPath: String) {
    ALL("All", "all"),
    MOVIE("Movies", "movie"),
    TV("TV & Anime", "tv")
}

data class TmdbBrowseGenre(
    val name: String,
    val movieGenreId: Int,
    val tvGenreId: Int
)

object TmdbDiscoveryCatalog {
    val genres: List<TmdbBrowseGenre> = listOf(
        TmdbBrowseGenre("Action", movieGenreId = 28, tvGenreId = 10759),
        TmdbBrowseGenre("Sci-Fi & Fantasy", movieGenreId = 878, tvGenreId = 10765),
        TmdbBrowseGenre("Drama", movieGenreId = 18, tvGenreId = 18),
        TmdbBrowseGenre("Animation", movieGenreId = 16, tvGenreId = 16),
        TmdbBrowseGenre("Comedy", movieGenreId = 35, tvGenreId = 35),
        TmdbBrowseGenre("Mystery", movieGenreId = 9648, tvGenreId = 9648),
        TmdbBrowseGenre("Crime", movieGenreId = 80, tvGenreId = 80),
        TmdbBrowseGenre("Thriller", movieGenreId = 53, tvGenreId = 9648)
    )

    val supportedRegions: List<Pair<String, String>> = listOf(
        "" to "Auto (Device Country)",
        "US" to "United States (US)",
        "GB" to "United Kingdom (GB)",
        "CA" to "Canada (CA)",
        "AU" to "Australia (AU)",
        "DE" to "Germany (DE)",
        "FR" to "France (FR)",
        "JP" to "Japan (JP)",
        "IN" to "India (IN)",
        "BR" to "Brazil (BR)",
        "ES" to "Spain (ES)",
        "IT" to "Italy (IT)",
        "KR" to "South Korea (KR)",
        "NL" to "Netherlands (NL)",
        "SE" to "Sweden (SE)",
        "MX" to "Mexico (MX)"
    )
}
