package wot.kairo.data.remote

import com.squareup.moshi.JsonClass
import retrofit2.http.GET
import retrofit2.http.Query

/**
 * Documented public Apple iTunes Search API (https://itunes.apple.com/).
 * Requires no user API key or account token.
 * Provides movie search, lookup, synopses, directors, genres, runtimes, artwork, and official previews.
 */
interface ItunesApiService {

    @GET("search")
    suspend fun searchMovies(
        @Query("term") term: String,
        @Query("media") media: String = "movie",
        @Query("entity") entity: String = "movie",
        @Query("country") country: String = "US",
        @Query("limit") limit: Int = 25
    ): ItunesSearchResponseDto

    @GET("lookup")
    suspend fun lookupMovie(
        @Query("id") trackId: Int,
        @Query("entity") entity: String = "movie",
        @Query("country") country: String = "US"
    ): ItunesSearchResponseDto
}

@JsonClass(generateAdapter = true)
data class ItunesSearchResponseDto(
    val resultCount: Int = 0,
    val results: List<ItunesMovieDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class ItunesMovieDto(
    val wrapperType: String? = null,
    val kind: String? = null,
    val trackId: Int? = null,
    val artistName: String? = null,
    val trackName: String? = null,
    val trackViewUrl: String? = null,
    val previewUrl: String? = null,
    val artworkUrl100: String? = null,
    val artworkUrl60: String? = null,
    val releaseDate: String? = null,
    val trackTimeMillis: Long? = null,
    val country: String? = null,
    val primaryGenreName: String? = null,
    val contentAdvisoryRating: String? = null,
    val shortDescription: String? = null,
    val longDescription: String? = null
) {
    /**
     * Upgrades standard iTunes 100x100 artwork URLs to crisp 600x600 HTTPS artwork.
     */
    fun highResPosterUrl(): String? {
        val raw = (artworkUrl100 ?: artworkUrl60)?.trim().orEmpty()
        if (raw.isEmpty()) return null
        val https = if (raw.startsWith("http://")) "https://${raw.removePrefix("http://")}" else raw
        return https.replace("100x100bb", "600x600bb").replace("60x60bb", "600x600bb")
    }

    fun isoReleaseDate(): String? {
        val raw = releaseDate?.trim().orEmpty()
        return if (raw.length >= 10) raw.substring(0, 10) else raw.takeIf { it.isNotEmpty() }
    }

    fun runtimeMinutes(): Int? {
        val ms = trackTimeMillis ?: return null
        val mins = (ms / 60_000L).toInt()
        return mins.takeIf { it > 0 }
    }
}
