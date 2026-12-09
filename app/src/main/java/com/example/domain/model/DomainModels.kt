package com.example.domain.model

import java.time.LocalDate
import java.time.format.DateTimeParseException

enum class MediaType(val apiValue: String) {
    MOVIE("movie"),
    TV("tv"),
    PERSON("person");

    companion object {
        fun fromApi(value: String?): MediaType = when (value?.lowercase()) {
            "movie" -> MOVIE
            "tv" -> TV
            "person" -> PERSON
            else -> MOVIE
        }
    }
}

data class MediaKey(
    val tmdbId: Int,
    val mediaType: MediaType
)

data class GenreItem(
    val id: Int,
    val name: String,
    val mediaType: MediaType = MediaType.MOVIE
)

data class MediaSummary(
    val tmdbId: Int,
    val mediaType: MediaType,
    val title: String,
    val overview: String = "",
    val posterPath: String? = null,
    val backdropPath: String? = null,
    val releaseDate: String? = null,
    val voteAverage: Double? = null,
    val voteCount: Int = 0,
    val genreIds: List<Int> = emptyList(),
    val knownForDepartment: String? = null,
    val knownForSummary: String? = null
) {
    val year: String?
        get() = releaseDate?.takeIf { it.length >= 4 }?.substring(0, 4)

    val formattedScore: String?
        get() = voteAverage?.takeIf { it > 0.0 && voteCount > 0 }?.let { String.format(java.util.Locale.US, "%.1f", it) }
}

data class CastMember(
    val id: Int,
    val name: String,
    val character: String?,
    val profilePath: String?
)

data class CrewMember(
    val id: Int,
    val name: String,
    val job: String?
)

data class VideoItem(
    val id: String,
    val name: String,
    val key: String,
    val site: String,
    val type: String,
    val official: Boolean
) {
    val verifiedExternalUrl: String?
        get() {
            val cleanKey = key.trim()
            if (cleanKey.isEmpty() || !cleanKey.all { it.isLetterOrDigit() || it == '-' || it == '_' }) {
                return null
            }
            return when (site.lowercase()) {
                "youtube" -> "https://www.youtube.com/watch?v=$cleanKey"
                "vimeo" -> "https://vimeo.com/$cleanKey"
                else -> null
            }
        }
}

data class SeasonSummary(
    val seasonNumber: Int,
    val name: String,
    val episodeCount: Int,
    val airDate: String?,
    val posterPath: String?
)

data class EpisodeItem(
    val seriesId: Int,
    val seasonNumber: Int,
    val episodeNumber: Int,
    val name: String,
    val overview: String,
    val airDate: String?,
    val runtimeMinutes: Int?,
    val stillPath: String?
) {
    val parsedAirDate: LocalDate?
        get() = airDate?.takeIf { it.isNotBlank() }?.let {
            try {
                LocalDate.parse(it)
            } catch (_: DateTimeParseException) {
                null
            }
        }
}

data class MediaDetail(
    val tmdbId: Int,
    val mediaType: MediaType,
    val title: String,
    val originalTitle: String?,
    val overview: String,
    val posterPath: String?,
    val backdropPath: String?,
    val releaseDate: String?,
    val status: String?,
    val runtimeMinutes: Int?,
    val voteAverage: Double?,
    val voteCount: Int,
    val genres: List<GenreItem>,
    val cast: List<CastMember> = emptyList(),
    val creatorsOrDirectors: List<String> = emptyList(),
    val trailer: VideoItem? = null,
    val recommendations: List<MediaSummary> = emptyList(),
    val seasons: List<SeasonSummary> = emptyList(),
    val nextEpisodeAirDate: String? = null,
    val numberOfSeasons: Int? = null,
    val numberOfEpisodes: Int? = null,
    val isFromCache: Boolean = false,
    val cachedAtMillis: Long? = null
) {
    val year: String?
        get() = releaseDate?.takeIf { it.length >= 4 }?.substring(0, 4)

    val formattedScore: String?
        get() = voteAverage?.takeIf { it > 0.0 && voteCount > 0 }?.let { String.format(java.util.Locale.US, "%.1f", it) }

    fun toSummary(): MediaSummary = MediaSummary(
        tmdbId = tmdbId,
        mediaType = mediaType,
        title = title,
        overview = overview,
        posterPath = posterPath,
        backdropPath = backdropPath,
        releaseDate = releaseDate,
        voteAverage = voteAverage,
        voteCount = voteCount,
        genreIds = genres.map { it.id }
    )
}

data class PersonCredit(
    val tmdbId: Int,
    val mediaType: MediaType,
    val title: String,
    val role: String?,
    val posterPath: String?,
    val releaseDate: String?,
    val voteAverage: Double?,
    val voteCount: Int
) {
    val year: String?
        get() = releaseDate?.takeIf { it.length >= 4 }?.substring(0, 4)
}

data class PersonDetail(
    val id: Int,
    val name: String,
    val biography: String?,
    val birthday: String?,
    val placeOfBirth: String?,
    val knownForDepartment: String?,
    val profilePath: String?,
    val movieCredits: List<PersonCredit>,
    val tvCredits: List<PersonCredit>
)

data class TmdbImageConfig(
    val secureBaseUrl: String = DEFAULT_IMAGE_BASE_URL,
    val posterSizes: List<String> = listOf("w185", "w342", "w500", "w780"),
    val backdropSizes: List<String> = listOf("w300", "w780", "w1280"),
    val profileSizes: List<String> = listOf("w185", "h632"),
    val stillSizes: List<String> = listOf("w185", "w300")
) {
    fun posterUrl(path: String?, compact: Boolean = false): String? =
        buildUrl(path, posterSizes, if (compact) "w185" else "w342", "w500")

    fun detailPosterUrl(path: String?): String? =
        buildUrl(path, posterSizes, "w500", "w342")

    fun backdropUrl(path: String?): String? =
        buildUrl(path, backdropSizes, "w780", "w1280")

    fun profileUrl(path: String?): String? =
        buildUrl(path, profileSizes, "w185", "h632")

    fun stillUrl(path: String?): String? =
        buildUrl(path, stillSizes, "w300", "w185")

    private fun buildUrl(path: String?, available: List<String>, preferred: String, fallback: String): String? {
        val cleanPath = path?.trim()?.takeIf { it.startsWith("/") } ?: return null
        val size = when {
            available.contains(preferred) -> preferred
            available.contains(fallback) -> fallback
            else -> available.firstOrNull { it != "original" } ?: preferred
        }
        val base = if (secureBaseUrl.endsWith("/")) secureBaseUrl else "$secureBaseUrl/"
        return "$base$size$cleanPath"
    }

    companion object {
        const val DEFAULT_IMAGE_BASE_URL = "https://image.tmdb.org/t/p/"
    }
}

sealed class TmdbError(val userMessage: String) {
    data object MissingToken : TmdbError("Add your TMDB API Read Access Token in Profile to load live titles.")
    data object Unauthorized : TmdbError("Your TMDB token was rejected (401/403). Check your API Read Access Token.")
    data class RateLimited(val retryAfterSeconds: Int? = null) : TmdbError(
        if (retryAfterSeconds != null) "TMDB rate limit reached. Try again in ${retryAfterSeconds}s."
        else "TMDB rate limit reached. Please wait a moment and try again."
    )
    data object Offline : TmdbError("You appear to be offline or the connection timed out.")
    data class ServerError(val code: Int) : TmdbError("TMDB is temporarily unavailable (HTTP $code).")
    data class InvalidInput(val detail: String) : TmdbError(detail)
    data class Unknown(val detail: String) : TmdbError(detail)
}

sealed class ApiResult<out T> {
    data class Success<T>(val data: T, val isStale: Boolean = false, val cachedAtMillis: Long? = null) : ApiResult<T>()
    data class Error(val error: TmdbError) : ApiResult<Nothing>()
}

data class ContinueWatchingItem(
    val seriesId: Int,
    val title: String,
    val posterPath: String?,
    val backdropPath: String?,
    val nextSeasonNumber: Int,
    val nextEpisodeNumber: Int,
    val nextEpisodeName: String?,
    val nextEpisodeRuntime: Int?,
    val watchedAiredCount: Int,
    val totalAiredCount: Int
) {
    val progress: Float
        get() = if (totalAiredCount <= 0) 0f else (watchedAiredCount.toFloat() / totalAiredCount.toFloat()).coerceIn(0f, 1f)

    val episodeCode: String
        get() = String.format(java.util.Locale.US, "S%02d · E%02d", nextSeasonNumber, nextEpisodeNumber)
}

data class CalendarEvent(
    val tmdbId: Int,
    val mediaType: MediaType,
    val title: String,
    val subtitle: String,
    val posterPath: String?,
    val date: LocalDate?,
    val rawDateString: String?,
    val isEpisode: Boolean = false,
    val seasonNumber: Int? = null,
    val episodeNumber: Int? = null
)

data class ViewingInsights(
    val totalMoviesWatched: Int,
    val totalWatchEvents: Int,
    val totalEpisodesWatched: Int,
    val watchlistCount: Int,
    val estimatedMinutes: Long,
    val itemsWithUnknownRuntime: Int,
    val topGenres: List<Pair<String, Int>>,
    val ratingDistribution: Map<Float, Int>,
    val averagePersonalRating: Float?
) {
    val estimatedHours: Int
        get() = (estimatedMinutes / 60L).toInt()
}
