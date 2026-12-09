package com.example.data.remote

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class TmdbAuthCheckDto(
    @Json(name = "success") val success: Boolean = false,
    @Json(name = "status_code") val statusCode: Int? = null,
    @Json(name = "status_message") val statusMessage: String? = null
)

@JsonClass(generateAdapter = true)
data class TmdbConfigurationDto(
    @Json(name = "images") val images: TmdbImagesConfigDto? = null
)

@JsonClass(generateAdapter = true)
data class TmdbImagesConfigDto(
    @Json(name = "secure_base_url") val secureBaseUrl: String? = null,
    @Json(name = "poster_sizes") val posterSizes: List<String> = emptyList(),
    @Json(name = "backdrop_sizes") val backdropSizes: List<String> = emptyList(),
    @Json(name = "profile_sizes") val profileSizes: List<String> = emptyList(),
    @Json(name = "still_sizes") val stillSizes: List<String> = emptyList()
)

@JsonClass(generateAdapter = true)
data class TmdbPagedResponseDto<T>(
    @Json(name = "page") val page: Int = 1,
    @Json(name = "results") val results: List<T> = emptyList(),
    @Json(name = "total_pages") val totalPages: Int = 1,
    @Json(name = "total_results") val totalResults: Int = 0
)

@JsonClass(generateAdapter = true)
data class TmdbMediaItemDto(
    @Json(name = "id") val id: Int,
    @Json(name = "media_type") val mediaType: String? = null,
    @Json(name = "title") val title: String? = null,
    @Json(name = "name") val name: String? = null,
    @Json(name = "overview") val overview: String? = null,
    @Json(name = "poster_path") val posterPath: String? = null,
    @Json(name = "backdrop_path") val backdropPath: String? = null,
    @Json(name = "profile_path") val profilePath: String? = null,
    @Json(name = "release_date") val releaseDate: String? = null,
    @Json(name = "first_air_date") val firstAirDate: String? = null,
    @Json(name = "vote_average") val voteAverage: Double? = null,
    @Json(name = "vote_count") val voteCount: Int? = null,
    @Json(name = "genre_ids") val genreIds: List<Int>? = null,
    @Json(name = "known_for_department") val knownForDepartment: String? = null,
    @Json(name = "known_for") val knownFor: List<TmdbKnownForDto>? = null
)

@JsonClass(generateAdapter = true)
data class TmdbKnownForDto(
    @Json(name = "title") val title: String? = null,
    @Json(name = "name") val name: String? = null
)

@JsonClass(generateAdapter = true)
data class TmdbGenreDto(
    @Json(name = "id") val id: Int,
    @Json(name = "name") val name: String
)

@JsonClass(generateAdapter = true)
data class TmdbGenreListResponseDto(
    @Json(name = "genres") val genres: List<TmdbGenreDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class TmdbCastDto(
    @Json(name = "id") val id: Int,
    @Json(name = "name") val name: String = "",
    @Json(name = "character") val character: String? = null,
    @Json(name = "profile_path") val profilePath: String? = null
)

@JsonClass(generateAdapter = true)
data class TmdbCrewDto(
    @Json(name = "id") val id: Int,
    @Json(name = "name") val name: String = "",
    @Json(name = "job") val job: String? = null
)

@JsonClass(generateAdapter = true)
data class TmdbCreditsDto(
    @Json(name = "cast") val cast: List<TmdbCastDto> = emptyList(),
    @Json(name = "crew") val crew: List<TmdbCrewDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class TmdbVideoDto(
    @Json(name = "id") val id: String = "",
    @Json(name = "name") val name: String = "",
    @Json(name = "key") val key: String = "",
    @Json(name = "site") val site: String = "",
    @Json(name = "type") val type: String = "",
    @Json(name = "official") val official: Boolean = false
)

@JsonClass(generateAdapter = true)
data class TmdbVideosResponseDto(
    @Json(name = "results") val results: List<TmdbVideoDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class TmdbMovieDetailDto(
    @Json(name = "id") val id: Int,
    @Json(name = "title") val title: String = "",
    @Json(name = "original_title") val originalTitle: String? = null,
    @Json(name = "overview") val overview: String? = null,
    @Json(name = "poster_path") val posterPath: String? = null,
    @Json(name = "backdrop_path") val backdropPath: String? = null,
    @Json(name = "release_date") val releaseDate: String? = null,
    @Json(name = "status") val status: String? = null,
    @Json(name = "runtime") val runtime: Int? = null,
    @Json(name = "vote_average") val voteAverage: Double? = null,
    @Json(name = "vote_count") val voteCount: Int? = null,
    @Json(name = "genres") val genres: List<TmdbGenreDto> = emptyList(),
    @Json(name = "credits") val credits: TmdbCreditsDto? = null,
    @Json(name = "videos") val videos: TmdbVideosResponseDto? = null,
    @Json(name = "recommendations") val recommendations: TmdbPagedResponseDto<TmdbMediaItemDto>? = null,
    @Json(name = "similar") val similar: TmdbPagedResponseDto<TmdbMediaItemDto>? = null
)

@JsonClass(generateAdapter = true)
data class TmdbCreatorDto(
    @Json(name = "id") val id: Int = 0,
    @Json(name = "name") val name: String = ""
)

@JsonClass(generateAdapter = true)
data class TmdbSeasonSummaryDto(
    @Json(name = "season_number") val seasonNumber: Int = 0,
    @Json(name = "name") val name: String = "",
    @Json(name = "episode_count") val episodeCount: Int = 0,
    @Json(name = "air_date") val airDate: String? = null,
    @Json(name = "poster_path") val posterPath: String? = null
)

@JsonClass(generateAdapter = true)
data class TmdbNextEpisodeDto(
    @Json(name = "air_date") val airDate: String? = null,
    @Json(name = "episode_number") val episodeNumber: Int? = null,
    @Json(name = "season_number") val seasonNumber: Int? = null
)

@JsonClass(generateAdapter = true)
data class TmdbTvDetailDto(
    @Json(name = "id") val id: Int,
    @Json(name = "name") val name: String = "",
    @Json(name = "original_name") val originalName: String? = null,
    @Json(name = "overview") val overview: String? = null,
    @Json(name = "poster_path") val posterPath: String? = null,
    @Json(name = "backdrop_path") val backdropPath: String? = null,
    @Json(name = "first_air_date") val firstAirDate: String? = null,
    @Json(name = "status") val status: String? = null,
    @Json(name = "episode_run_time") val episodeRunTime: List<Int> = emptyList(),
    @Json(name = "vote_average") val voteAverage: Double? = null,
    @Json(name = "vote_count") val voteCount: Int? = null,
    @Json(name = "genres") val genres: List<TmdbGenreDto> = emptyList(),
    @Json(name = "created_by") val createdBy: List<TmdbCreatorDto> = emptyList(),
    @Json(name = "seasons") val seasons: List<TmdbSeasonSummaryDto> = emptyList(),
    @Json(name = "number_of_seasons") val numberOfSeasons: Int? = null,
    @Json(name = "number_of_episodes") val numberOfEpisodes: Int? = null,
    @Json(name = "next_episode_to_air") val nextEpisodeToAir: TmdbNextEpisodeDto? = null,
    @Json(name = "credits") val credits: TmdbCreditsDto? = null,
    @Json(name = "videos") val videos: TmdbVideosResponseDto? = null,
    @Json(name = "recommendations") val recommendations: TmdbPagedResponseDto<TmdbMediaItemDto>? = null,
    @Json(name = "similar") val similar: TmdbPagedResponseDto<TmdbMediaItemDto>? = null
)

@JsonClass(generateAdapter = true)
data class TmdbEpisodeDto(
    @Json(name = "episode_number") val episodeNumber: Int,
    @Json(name = "season_number") val seasonNumber: Int,
    @Json(name = "name") val name: String = "",
    @Json(name = "overview") val overview: String? = null,
    @Json(name = "air_date") val airDate: String? = null,
    @Json(name = "runtime") val runtime: Int? = null,
    @Json(name = "still_path") val stillPath: String? = null
)

@JsonClass(generateAdapter = true)
data class TmdbSeasonDetailDto(
    @Json(name = "season_number") val seasonNumber: Int = 0,
    @Json(name = "name") val name: String = "",
    @Json(name = "episodes") val episodes: List<TmdbEpisodeDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class TmdbPersonCreditItemDto(
    @Json(name = "id") val id: Int,
    @Json(name = "media_type") val mediaType: String? = null,
    @Json(name = "title") val title: String? = null,
    @Json(name = "name") val name: String? = null,
    @Json(name = "character") val character: String? = null,
    @Json(name = "job") val job: String? = null,
    @Json(name = "poster_path") val posterPath: String? = null,
    @Json(name = "release_date") val releaseDate: String? = null,
    @Json(name = "first_air_date") val firstAirDate: String? = null,
    @Json(name = "vote_average") val voteAverage: Double? = null,
    @Json(name = "vote_count") val voteCount: Int? = null
)

@JsonClass(generateAdapter = true)
data class TmdbCombinedCreditsDto(
    @Json(name = "cast") val cast: List<TmdbPersonCreditItemDto> = emptyList(),
    @Json(name = "crew") val crew: List<TmdbPersonCreditItemDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class TmdbPersonDetailDto(
    @Json(name = "id") val id: Int,
    @Json(name = "name") val name: String = "",
    @Json(name = "biography") val biography: String? = null,
    @Json(name = "birthday") val birthday: String? = null,
    @Json(name = "place_of_birth") val placeOfBirth: String? = null,
    @Json(name = "known_for_department") val knownForDepartment: String? = null,
    @Json(name = "profile_path") val profilePath: String? = null,
    @Json(name = "combined_credits") val combinedCredits: TmdbCombinedCreditsDto? = null
)
