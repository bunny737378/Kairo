package com.example.data.remote

import com.example.data.local.TokenVault
import com.example.domain.model.TmdbError
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Response
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Path
import retrofit2.http.Query
import java.io.IOException
import java.net.SocketTimeoutException
import java.util.concurrent.TimeUnit

interface TmdbApiService {

    @GET("authentication")
    suspend fun verifyToken(@Header("Authorization") bearerHeader: String): TmdbAuthCheckDto

    @GET("configuration")
    suspend fun getConfiguration(): TmdbConfigurationDto

    @GET("trending/{mediaType}/week")
    suspend fun getTrending(
        @Path("mediaType") mediaType: String,
        @Query("language") language: String,
        @Query("page") page: Int = 1
    ): TmdbPagedResponseDto<TmdbMediaItemDto>

    @GET("movie/popular")
    suspend fun getPopularMovies(
        @Query("language") language: String,
        @Query("region") region: String,
        @Query("page") page: Int = 1
    ): TmdbPagedResponseDto<TmdbMediaItemDto>

    @GET("tv/popular")
    suspend fun getPopularSeries(
        @Query("language") language: String,
        @Query("page") page: Int = 1
    ): TmdbPagedResponseDto<TmdbMediaItemDto>

    @GET("movie/top_rated")
    suspend fun getTopRatedMovies(
        @Query("language") language: String,
        @Query("region") region: String,
        @Query("page") page: Int = 1
    ): TmdbPagedResponseDto<TmdbMediaItemDto>

    @GET("tv/top_rated")
    suspend fun getTopRatedSeries(
        @Query("language") language: String,
        @Query("page") page: Int = 1
    ): TmdbPagedResponseDto<TmdbMediaItemDto>

    @GET("movie/upcoming")
    suspend fun getUpcomingMovies(
        @Query("language") language: String,
        @Query("region") region: String,
        @Query("page") page: Int = 1
    ): TmdbPagedResponseDto<TmdbMediaItemDto>

    @GET("search/multi")
    suspend fun searchMulti(
        @Query("query") query: String,
        @Query("language") language: String,
        @Query("include_adult") includeAdult: Boolean = false,
        @Query("page") page: Int = 1
    ): TmdbPagedResponseDto<TmdbMediaItemDto>

    @GET("search/movie")
    suspend fun searchMovies(
        @Query("query") query: String,
        @Query("language") language: String,
        @Query("region") region: String,
        @Query("include_adult") includeAdult: Boolean = false,
        @Query("page") page: Int = 1
    ): TmdbPagedResponseDto<TmdbMediaItemDto>

    @GET("search/tv")
    suspend fun searchSeries(
        @Query("query") query: String,
        @Query("language") language: String,
        @Query("include_adult") includeAdult: Boolean = false,
        @Query("page") page: Int = 1
    ): TmdbPagedResponseDto<TmdbMediaItemDto>

    @GET("search/person")
    suspend fun searchPeople(
        @Query("query") query: String,
        @Query("language") language: String,
        @Query("include_adult") includeAdult: Boolean = false,
        @Query("page") page: Int = 1
    ): TmdbPagedResponseDto<TmdbMediaItemDto>

    @GET("genre/movie/list")
    suspend fun getMovieGenres(@Query("language") language: String): TmdbGenreListResponseDto

    @GET("genre/tv/list")
    suspend fun getTvGenres(@Query("language") language: String): TmdbGenreListResponseDto

    @GET("discover/movie")
    suspend fun discoverMoviesByGenre(
        @Query("with_genres") genreId: Int,
        @Query("language") language: String,
        @Query("region") region: String,
        @Query("sort_by") sortBy: String = "popularity.desc",
        @Query("page") page: Int = 1
    ): TmdbPagedResponseDto<TmdbMediaItemDto>

    @GET("discover/tv")
    suspend fun discoverTvByGenre(
        @Query("with_genres") genreId: Int,
        @Query("language") language: String,
        @Query("sort_by") sortBy: String = "popularity.desc",
        @Query("page") page: Int = 1
    ): TmdbPagedResponseDto<TmdbMediaItemDto>

    @GET("movie/{movieId}")
    suspend fun getMovieDetail(
        @Path("movieId") movieId: Int,
        @Query("language") language: String,
        @Query("append_to_response") appendToResponse: String = "credits,videos,recommendations,similar"
    ): TmdbMovieDetailDto

    @GET("tv/{tvId}")
    suspend fun getTvDetail(
        @Path("tvId") tvId: Int,
        @Query("language") language: String,
        @Query("append_to_response") appendToResponse: String = "credits,videos,recommendations,similar"
    ): TmdbTvDetailDto

    @GET("tv/{tvId}/season/{seasonNumber}")
    suspend fun getTvSeason(
        @Path("tvId") tvId: Int,
        @Path("seasonNumber") seasonNumber: Int,
        @Query("language") language: String
    ): TmdbSeasonDetailDto

    @GET("person/{personId}")
    suspend fun getPersonDetail(
        @Path("personId") personId: Int,
        @Query("language") language: String,
        @Query("append_to_response") appendToResponse: String = "combined_credits"
    ): TmdbPersonDetailDto
}

/**
 * Attaches the user's TMDB Bearer token strictly over HTTPS to api.themoviedb.org only.
 * Never transmits Authorization headers to image hosts, external links, or HTTP origins.
 */
class TmdbAuthInterceptor(private val tokenVault: TokenVault) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val url = original.url
        val isTrustedTmdbApi = url.scheme.equals("https", ignoreCase = true) &&
            url.host.equals(TMDB_API_HOST, ignoreCase = true)

        val builder = original.newBuilder()
            .header("Accept", "application/json")

        if (isTrustedTmdbApi && original.header("Authorization") == null) {
            val token = runBlocking { tokenVault.readToken() }
            if (!token.isNullOrBlank()) {
                builder.header("Authorization", "Bearer $token")
            }
        }
        return chain.proceed(builder.build())
    }

    companion object {
        const val TMDB_API_HOST = "api.themoviedb.org"
    }
}

object TmdbErrorMapper {
    fun map(throwable: Throwable): TmdbError = when (throwable) {
        is HttpException -> {
            when (val code = throwable.code()) {
                401, 403 -> TmdbError.Unauthorized
                429 -> {
                    val retryAfter = throwable.response()?.headers()?.get("Retry-After")?.toIntOrNull()
                    TmdbError.RateLimited(retryAfter)
                }
                in 500..599 -> TmdbError.ServerError(code)
                else -> TmdbError.Unknown("TMDB request failed (HTTP $code).")
            }
        }
        is SocketTimeoutException, is IOException -> TmdbError.Offline
        else -> TmdbError.Unknown(throwable.message ?: "Unexpected error while contacting TMDB.")
    }

    suspend fun <T> withBoundedRetry(
        maxAttempts: Int = 2,
        initialDelayMs: Long = 600L,
        block: suspend () -> T
    ): T {
        var attempt = 0
        var lastError: Throwable? = null
        while (attempt < maxAttempts) {
            try {
                return block()
            } catch (e: Throwable) {
                lastError = e
                val retryable = when (e) {
                    is SocketTimeoutException -> true
                    is HttpException -> e.code() == 429 || e.code() in 500..599
                    else -> false
                }
                attempt++
                if (!retryable || attempt >= maxAttempts) throw e
                val delayMs = if (e is HttpException && e.code() == 429) {
                    val headerSec = e.response()?.headers()?.get("Retry-After")?.toLongOrNull()
                    ((headerSec ?: 1L).coerceIn(1L, 3L)) * 1000L
                } else {
                    initialDelayMs * attempt
                }
                delay(delayMs)
            }
        }
        throw lastError ?: IllegalStateException("Retry exhausted")
    }
}

object TmdbNetworkFactory {
    const val BASE_URL = "https://api.themoviedb.org/3/"

    fun createMoshi(): Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    fun createApiService(tokenVault: TokenVault, moshi: Moshi = createMoshi()): TmdbApiService {
        val okHttp = OkHttpClient.Builder()
            .addInterceptor(TmdbAuthInterceptor(tokenVault))
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()

        return Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(okHttp)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(TmdbApiService::class.java)
    }
}
