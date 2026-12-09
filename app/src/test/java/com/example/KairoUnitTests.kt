package com.example

import com.example.data.local.db.KairoDao
import com.example.data.remote.TmdbErrorMapper
import com.example.data.remote.TmdbNetworkFactory
import com.example.data.repository.BackupValidationResult
import com.example.data.repository.KairoBackupManager
import com.example.domain.model.EpisodeItem
import com.example.domain.model.TmdbError
import com.example.domain.model.TmdbImageConfig
import com.example.domain.model.VideoItem
import com.example.domain.util.EpisodeProgressCalculator
import com.example.domain.util.TokenNormalizer
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import okhttp3.Headers
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException
import java.time.LocalDate

class KairoUnitTests {

    @Test
    fun `token normalizer strips Bearer prefix and trims whitespace`() {
        val raw = "   Bearer   eyJhbGciOiJIUzI1NiJ9.testPayload.signature123   \n"
        val res = TokenNormalizer.normalizeAndValidate(raw)
        assertTrue(res is TokenNormalizer.ValidationResult.Valid)
        assertEquals(
            "eyJhbGciOiJIUzI1NiJ9.testPayload.signature123",
            (res as TokenNormalizer.ValidationResult.Valid).normalizedToken
        )
    }

    @Test
    fun `token normalizer rejects blank, short, and internal-space inputs`() {
        assertTrue(TokenNormalizer.normalizeAndValidate("   ") is TokenNormalizer.ValidationResult.Invalid)
        assertTrue(TokenNormalizer.normalizeAndValidate("Bearer   ") is TokenNormalizer.ValidationResult.Invalid)
        assertTrue(TokenNormalizer.normalizeAndValidate("short_tok") is TokenNormalizer.ValidationResult.Invalid)
        assertTrue(TokenNormalizer.normalizeAndValidate("eyJhbGciOiJIUzI1NiJ9 invalid token") is TokenNormalizer.ValidationResult.Invalid)
    }

    @Test
    fun `token mask never reveals full secret`() {
        val secret = "eyJhbGciOiJIUzI1NiJ9.secretMiddlePart.xyz9"
        val masked = TokenNormalizer.mask(secret)
        assertFalse(masked.contains("secretMiddlePart"))
        assertTrue(masked.startsWith("eyJh"))
        assertTrue(masked.endsWith("xyz9"))
    }

    @Test
    fun `error mapper distinguishes 401, 403, 429, 500, and offline`() {
        val body = "{}".toResponseBody("application/json".toMediaType())

        val e401 = HttpException(Response.error<Any>(401, body))
        assertEquals(TmdbError.Unauthorized, TmdbErrorMapper.map(e401))

        val e403 = HttpException(Response.error<Any>(403, body))
        assertEquals(TmdbError.Unauthorized, TmdbErrorMapper.map(e403))

        val raw429 = okhttp3.Response.Builder()
            .code(429)
            .message("Too Many Requests")
            .protocol(okhttp3.Protocol.HTTP_1_1)
            .request(okhttp3.Request.Builder().url("https://api.themoviedb.org/3/trending/all/week").build())
            .headers(Headers.headersOf("Retry-After", "7"))
            .body(body)
            .build()
        val e429 = HttpException(Response.error<Any>(body, raw429))
        val mapped429 = TmdbErrorMapper.map(e429)
        assertTrue(mapped429 is TmdbError.RateLimited)
        assertEquals(7, (mapped429 as TmdbError.RateLimited).retryAfterSeconds)

        val e503 = HttpException(Response.error<Any>(503, body))
        val mapped503 = TmdbErrorMapper.map(e503)
        assertTrue(mapped503 is TmdbError.ServerError)
        assertEquals(503, (mapped503 as TmdbError.ServerError).code)

        assertEquals(TmdbError.Offline, TmdbErrorMapper.map(IOException("No internet")))
    }

    @Test
    fun `episode progress excludes specials by default and ignores future and unknown air dates`() {
        val today = LocalDate.of(2026, 6, 15)
        val episodes = listOf(
            EpisodeItem(100, 0, 1, "Special", "", "2025-01-01", 40, null),
            EpisodeItem(100, 1, 1, "Pilot", "", "2026-06-01", 45, null),
            EpisodeItem(100, 1, 2, "Second", "", "2026-06-08", 45, null),
            EpisodeItem(100, 1, 3, "Future Ep", "", "2026-06-22", 45, null),
            EpisodeItem(100, 1, 4, "Unknown Ep", "", null, 45, null)
        )

        val progress = EpisodeProgressCalculator.calculate(
            episodes = episodes,
            watchedKeys = setOf(1 to 1),
            includeSpecials = false,
            today = today
        )
        assertEquals(2, progress.totalAiredCount)
        assertEquals(1, progress.watchedAiredCount)
        assertEquals(2, progress.nextUnwatchedAired?.episodeNumber)
        assertEquals(1, progress.futureEpisodesCount)
        assertEquals(1, progress.unknownDateEpisodesCount)

        val withSpecials = EpisodeProgressCalculator.calculate(
            episodes = episodes,
            watchedKeys = setOf(1 to 1, 1 to 2),
            includeSpecials = true,
            today = today
        )
        assertEquals(3, withSpecials.totalAiredCount)
        assertEquals(0, withSpecials.nextUnwatchedAired?.seasonNumber)

        val caughtUp = EpisodeProgressCalculator.calculate(
            episodes = episodes,
            watchedKeys = setOf(1 to 1, 1 to 2),
            includeSpecials = false,
            today = today
        )
        assertNull(caughtUp.nextUnwatchedAired)
    }

    @Test
    fun `backup validator accepts valid Kairo v1 JSON and rejects invalid schema or ratings`() {
        val moshi = TmdbNetworkFactory.createMoshi()
        val dummyDao = java.lang.reflect.Proxy.newProxyInstance(
            KairoDao::class.java.classLoader,
            arrayOf(KairoDao::class.java)
        ) { _, _, _ -> throw UnsupportedOperationException() } as KairoDao
        val manager = KairoBackupManager(dummyDao, moshi)

        val validJson = """
            {
              "schemaVersion": 1,
              "appName": "Kairo",
              "exportedAtMillis": 1700000000000,
              "watchlist": [{"tmdbId": 550, "mediaType": "movie", "addedAt": 1700000000000}],
              "ratings": [{"tmdbId": 550, "mediaType": "movie", "rating": 4.5, "updatedAt": 1700000000000}]
            }
        """.trimIndent()
        val validResult = manager.validateJson(validJson)
        assertTrue(validResult is BackupValidationResult.Valid)

        val wrongVersion = validJson.replace("\"schemaVersion\": 1", "\"schemaVersion\": 99")
        assertTrue(manager.validateJson(wrongVersion) is BackupValidationResult.Invalid)

        val wrongApp = validJson.replace("\"Kairo\"", "\"OtherApp\"")
        assertTrue(manager.validateJson(wrongApp) is BackupValidationResult.Invalid)

        val badRating = validJson.replace("4.5", "6.5")
        assertTrue(manager.validateJson(badRating) is BackupValidationResult.Invalid)

        assertTrue(manager.validateJson("{not valid json") is BackupValidationResult.Invalid)
    }

    @Test
    fun `image config avoids original sizes in cards and trailer url validates safe video keys`() {
        val config = TmdbImageConfig()
        assertEquals("https://image.tmdb.org/t/p/w342/abc.jpg", config.posterUrl("/abc.jpg", compact = false))
        assertEquals("https://image.tmdb.org/t/p/w185/abc.jpg", config.posterUrl("/abc.jpg", compact = true))
        assertEquals("https://image.tmdb.org/t/p/w780/bg.jpg", config.backdropUrl("/bg.jpg"))
        assertNull(config.posterUrl("invalid-no-leading-slash.jpg"))

        val validTrailer = VideoItem("1", "Trailer", "dQw4w9WgXcQ", "YouTube", "Trailer", true)
        assertEquals("https://www.youtube.com/watch?v=dQw4w9WgXcQ", validTrailer.verifiedExternalUrl)

        val maliciousTrailer = VideoItem("2", "Bad", "javascript:alert(1)", "YouTube", "Trailer", true)
        assertNull(maliciousTrailer.verifiedExternalUrl)
    }

    @OptIn(FlowPreview::class)
    @Test
    fun `debounce pipeline suppresses intermediate rapid queries`() = runTest {
        val input = MutableStateFlow("")
        val emitted = mutableListOf<String>()
        val job = launch {
            input.debounce(350L).distinctUntilChanged().filter { it.isNotBlank() }.collect {
                emitted.add(it)
            }
        }
        input.value = "S"
        advanceTimeBy(100)
        input.value = "Sev"
        advanceTimeBy(100)
        input.value = "Severance"
        advanceTimeBy(400)
        job.cancel()

        assertEquals(listOf("Severance"), emitted)
    }
}
