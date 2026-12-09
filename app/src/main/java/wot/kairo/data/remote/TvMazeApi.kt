package wot.kairo.data.remote

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * Documented public TVmaze REST API (https://www.tvmaze.com/api, CC BY-SA 4.0).
 * No user API key or account token is required.
 */
interface TvMazeApiService {

    @GET("shows")
    suspend fun getShowsPage(
        @Query("page") page: Int = 0
    ): List<TvMazeShowDto>

    @GET("search/shows")
    suspend fun searchShows(
        @Query("q") query: String
    ): List<TvMazeSearchShowResultDto>

    @GET("shows/{id}")
    suspend fun getShowDetail(
        @Path("id") showId: Int,
        @Query("embed[]") embed: List<String> = listOf("cast", "seasons", "episodes")
    ): TvMazeShowDto

    @GET("schedule/web")
    suspend fun getWebSchedule(
        @Query("date") isoDate: String
    ): List<TvMazeWebScheduleItemDto>

    @GET("schedule")
    suspend fun getCountrySchedule(
        @Query("country") country: String = "US",
        @Query("date") isoDate: String
    ): List<TvMazeScheduleItemDto>

    @GET("search/people")
    suspend fun searchPeople(
        @Query("q") query: String
    ): List<TvMazeSearchPersonResultDto>

    @GET("people/{id}")
    suspend fun getPersonDetail(
        @Path("id") personId: Int
    ): TvMazePersonDto

    @GET("people/{id}/castcredits")
    suspend fun getPersonCastCredits(
        @Path("id") personId: Int,
        @Query("embed") embed: String = "show"
    ): List<TvMazeCastCreditDto>
}

@JsonClass(generateAdapter = true)
data class TvMazeSearchShowResultDto(
    val score: Double? = null,
    val show: TvMazeShowDto
)

@JsonClass(generateAdapter = true)
data class TvMazeShowDto(
    val id: Int,
    val url: String? = null,
    val name: String,
    val type: String? = null,
    val language: String? = null,
    val genres: List<String> = emptyList(),
    val status: String? = null,
    val runtime: Int? = null,
    val averageRuntime: Int? = null,
    val premiered: String? = null,
    val ended: String? = null,
    val weight: Int = 0,
    val rating: TvMazeRatingDto? = null,
    val network: TvMazeNetworkDto? = null,
    val webChannel: TvMazeNetworkDto? = null,
    val image: TvMazeImageDto? = null,
    val summary: String? = null,
    @Json(name = "_embedded") val embedded: TvMazeShowEmbeddedDto? = null
)

@JsonClass(generateAdapter = true)
data class TvMazeRatingDto(
    val average: Double? = null
)

@JsonClass(generateAdapter = true)
data class TvMazeNetworkDto(
    val id: Int? = null,
    val name: String? = null,
    val country: TvMazeCountryDto? = null
)

@JsonClass(generateAdapter = true)
data class TvMazeCountryDto(
    val name: String? = null,
    val code: String? = null
)

@JsonClass(generateAdapter = true)
data class TvMazeImageDto(
    val medium: String? = null,
    val original: String? = null
) {
    fun bestHttpsUrl(): String? = normalizeHttps(original ?: medium)
    fun mediumHttpsUrl(): String? = normalizeHttps(medium ?: original)

    private fun normalizeHttps(raw: String?): String? {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        return if (trimmed.startsWith("http://")) "https://${trimmed.removePrefix("http://")}" else trimmed
    }
}

@JsonClass(generateAdapter = true)
data class TvMazeShowEmbeddedDto(
    val cast: List<TvMazeCastEntryDto>? = null,
    val seasons: List<TvMazeSeasonDto>? = null,
    val episodes: List<TvMazeEpisodeDto>? = null
)

@JsonClass(generateAdapter = true)
data class TvMazeCastEntryDto(
    val person: TvMazePersonDto? = null,
    val character: TvMazeCharacterDto? = null
)

@JsonClass(generateAdapter = true)
data class TvMazeCharacterDto(
    val id: Int? = null,
    val name: String? = null
)

@JsonClass(generateAdapter = true)
data class TvMazeSeasonDto(
    val id: Int,
    val number: Int,
    val name: String? = null,
    val episodeOrder: Int? = null,
    val premiereDate: String? = null,
    val image: TvMazeImageDto? = null,
    val summary: String? = null
)

@JsonClass(generateAdapter = true)
data class TvMazeEpisodeDto(
    val id: Int,
    val name: String? = null,
    val season: Int? = null,
    val number: Int? = null,
    val airdate: String? = null,
    val runtime: Int? = null,
    val image: TvMazeImageDto? = null,
    val summary: String? = null
)

@JsonClass(generateAdapter = true)
data class TvMazeScheduleItemDto(
    val id: Int,
    val name: String? = null,
    val airdate: String? = null,
    val show: TvMazeShowDto? = null
)

@JsonClass(generateAdapter = true)
data class TvMazeWebScheduleItemDto(
    val id: Int,
    val name: String? = null,
    val airdate: String? = null,
    @Json(name = "_embedded") val embedded: TvMazeWebScheduleEmbeddedDto? = null
)

@JsonClass(generateAdapter = true)
data class TvMazeWebScheduleEmbeddedDto(
    val show: TvMazeShowDto? = null
)

@JsonClass(generateAdapter = true)
data class TvMazeSearchPersonResultDto(
    val score: Double? = null,
    val person: TvMazePersonDto
)

@JsonClass(generateAdapter = true)
data class TvMazePersonDto(
    val id: Int,
    val url: String? = null,
    val name: String,
    val country: TvMazeCountryDto? = null,
    val birthday: String? = null,
    val deathday: String? = null,
    val gender: String? = null,
    val image: TvMazeImageDto? = null
)

@JsonClass(generateAdapter = true)
data class TvMazeCastCreditDto(
    @Json(name = "_embedded") val embedded: TvMazeCreditEmbeddedDto? = null
)

@JsonClass(generateAdapter = true)
data class TvMazeCreditEmbeddedDto(
    val show: TvMazeShowDto? = null
)
