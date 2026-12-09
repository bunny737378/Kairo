package wot.kairo.domain.model

import wot.kairo.data.network.CatalogError
import java.time.LocalDate
import java.time.format.DateTimeParseException

enum class CatalogSourceId(val key: String, val displayName: String) {
    TVMAZE("tvmaze", "TVmaze"),
    ITUNES("itunes", "Apple iTunes"),
    TMDB_LEGACY("tmdb", "Imported (Legacy)");

    companion object {
        fun fromKey(raw: String?): CatalogSourceId = when (raw?.lowercase()) {
            "tvmaze" -> TVMAZE
            "itunes" -> ITUNES
            "tmdb" -> TMDB_LEGACY
            else -> TVMAZE
        }
    }
}

enum class MediaType(val apiValue: String) {
    MOVIE("movie"),
    TV("tv");

    companion object {
        fun fromApi(raw: String?): MediaType = when (raw?.lowercase()) {
            "tv", "series" -> TV
            else -> MOVIE
        }
    }
}

enum class HomeFilterMode { ALL, MOVIES, SERIES }
enum class SearchScope { ALL, MOVIES, SERIES, PEOPLE }

/**
 * Source-scoped composite key so items from TVmaze, Apple iTunes, and legacy imported
 * TMDB backups never collide on numeric IDs.
 */
data class MediaKey(
    val externalId: Int,
    val mediaType: MediaType,
    val source: CatalogSourceId
) {
    val storageKey: String get() = "${source.key}:${mediaType.apiValue}:$externalId"
}

data class MediaCapabilities(
    val hasCommunityRating: Boolean,
    val hasCast: Boolean,
    val hasSeasonsAndEpisodes: Boolean,
    val hasTrailers: Boolean,
    val isOfflineImportedOnly: Boolean = false
)

data class MediaSummary(
    val externalId: Int,
    val mediaType: MediaType,
    val source: CatalogSourceId,
    val title: String,
    val overview: String = "",
    val posterUrl: String? = null,
    val backdropUrl: String? = null,
    val releaseDate: String? = null,
    val voteAverage: Double? = null,
    val voteCount: Int = 0,
    val genres: List<String> = emptyList(),
    val runtimeMinutes: Int? = null
) {
    val key: MediaKey get() = MediaKey(externalId, mediaType, source)
    val year: String? get() = releaseDate?.takeIf { it.length >= 4 }?.substring(0, 4)
}

data class MediaDetail(
    val externalId: Int,
    val mediaType: MediaType,
    val source: CatalogSourceId,
    val title: String,
    val originalTitle: String? = null,
    val tagline: String? = null,
    val overview: String = "",
    val posterUrl: String? = null,
    val backdropUrl: String? = null,
    val releaseDate: String? = null,
    val voteAverage: Double? = null,
    val voteCount: Int = 0,
    val runtimeMinutes: Int? = null,
    val genres: List<String> = emptyList(),
    val status: String? = null,
    val language: String? = null,
    val directorOrNetwork: String? = null,
    val nextAirDate: String? = null,
    val numberOfSeasons: Int? = null,
    val numberOfEpisodes: Int? = null,
    val seasons: List<SeasonSummary> = emptyList(),
    val episodes: List<EpisodeItem> = emptyList(),
    val cast: List<CastMember> = emptyList(),
    val trailers: List<VideoTrailer> = emptyList(),
    val similar: List<MediaSummary> = emptyList(),
    val externalWebUrl: String? = null,
    val capabilities: MediaCapabilities = MediaCapabilities(
        hasCommunityRating = voteAverage != null,
        hasCast = cast.isNotEmpty(),
        hasSeasonsAndEpisodes = mediaType == MediaType.TV,
        hasTrailers = trailers.isNotEmpty(),
        isOfflineImportedOnly = source == CatalogSourceId.TMDB_LEGACY
    )
) {
    val key: MediaKey get() = MediaKey(externalId, mediaType, source)
    val year: String? get() = releaseDate?.takeIf { it.length >= 4 }?.substring(0, 4)

    fun toSummary(): MediaSummary = MediaSummary(
        externalId = externalId,
        mediaType = mediaType,
        source = source,
        title = title,
        overview = overview,
        posterUrl = posterUrl,
        backdropUrl = backdropUrl,
        releaseDate = releaseDate,
        voteAverage = voteAverage,
        voteCount = voteCount,
        genres = genres,
        runtimeMinutes = runtimeMinutes
    )
}

data class SeasonSummary(
    val seasonNumber: Int,
    val name: String,
    val episodeCount: Int,
    val airDate: String? = null,
    val posterUrl: String? = null,
    val overview: String = ""
)

data class EpisodeItem(
    val seasonNumber: Int,
    val episodeNumber: Int,
    val name: String,
    val overview: String = "",
    val airDate: String? = null,
    val runtimeMinutes: Int? = null,
    val stillUrl: String? = null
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

data class CastMember(
    val personId: Int,
    val source: CatalogSourceId,
    val name: String,
    val character: String = "",
    val profileUrl: String? = null
)

data class VideoTrailer(
    val id: String,
    val name: String,
    val url: String,
    val type: String = "Preview"
)

data class PersonSummary(
    val externalId: Int,
    val source: CatalogSourceId,
    val name: String,
    val profileUrl: String? = null,
    val country: String? = null,
    val birthday: String? = null
)

data class PersonDetail(
    val externalId: Int,
    val source: CatalogSourceId,
    val name: String,
    val profileUrl: String? = null,
    val birthday: String? = null,
    val deathday: String? = null,
    val country: String? = null,
    val gender: String? = null,
    val externalWebUrl: String? = null,
    val credits: List<PersonCredit> = emptyList()
)

data class PersonCredit(
    val externalId: Int,
    val mediaType: MediaType,
    val source: CatalogSourceId,
    val title: String,
    val posterUrl: String? = null,
    val releaseDate: String? = null,
    val roleLabel: String = "",
    val voteAverage: Double? = null
) {
    val year: String? get() = releaseDate?.takeIf { it.length >= 4 }?.substring(0, 4)
}

data class GenreItem(
    val id: String,
    val name: String
)

data class FeedSectionState<T>(
    val items: List<T> = emptyList(),
    val isLoading: Boolean = false,
    val isStaleCache: Boolean = false,
    val cachedAtMillis: Long? = null,
    val error: CatalogError? = null
)

data class ContinueWatchingItem(
    val seriesId: Int,
    val source: CatalogSourceId,
    val title: String,
    val posterUrl: String?,
    val backdropUrl: String?,
    val nextSeasonNumber: Int,
    val nextEpisodeNumber: Int,
    val nextEpisodeName: String,
    val nextEpisodeRuntime: Int?,
    val watchedAiredCount: Int,
    val totalAiredCount: Int
) {
    val progressFraction: Float
        get() = if (totalAiredCount <= 0) 0f else (watchedAiredCount.toFloat() / totalAiredCount.toFloat()).coerceIn(0f, 1f)
}

data class CalendarEvent(
    val externalId: Int,
    val mediaType: MediaType,
    val source: CatalogSourceId,
    val title: String,
    val subtitle: String,
    val posterUrl: String?,
    val date: LocalDate?,
    val rawDateString: String?,
    val isEpisode: Boolean = false,
    val seasonNumber: Int? = null,
    val episodeNumber: Int? = null
)

data class ViewingInsights(
    val totalMoviesWatched: Int = 0,
    val totalWatchEvents: Int = 0,
    val totalEpisodesWatched: Int = 0,
    val watchlistCount: Int = 0,
    val estimatedMinutes: Long = 0L,
    val itemsWithUnknownRuntime: Int = 0,
    val topGenres: List<Pair<String, Int>> = emptyList(),
    val ratingDistribution: Map<Float, Int> = emptyMap(),
    val averagePersonalRating: Float? = null
) {
    val estimatedHours: Int get() = (estimatedMinutes / 60L).toInt()
}
