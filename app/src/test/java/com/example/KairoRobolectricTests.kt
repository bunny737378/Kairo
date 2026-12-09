package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.InMemoryTokenVault
import com.example.data.local.db.KairoDatabase
import com.example.data.remote.TmdbApiService
import com.example.data.remote.TmdbAuthCheckDto
import com.example.data.remote.TmdbConfigurationDto
import com.example.data.remote.TmdbGenreDto
import com.example.data.remote.TmdbGenreListResponseDto
import com.example.data.remote.TmdbMediaItemDto
import com.example.data.remote.TmdbMovieDetailDto
import com.example.data.remote.TmdbPagedResponseDto
import com.example.data.remote.TmdbPersonDetailDto
import com.example.data.remote.TmdbSeasonDetailDto
import com.example.data.remote.TmdbTvDetailDto
import com.example.domain.model.ApiResult
import com.example.domain.model.MediaSummary
import com.example.domain.model.MediaType
import com.example.domain.model.TmdbError
import com.example.ui.KairoApp
import com.example.ui.search.SearchViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import retrofit2.HttpException
import retrofit2.Response

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class KairoRobolectricTests {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: KairoDatabase
    private lateinit var fakeApi: FakeTmdbApiService
    private lateinit var tokenVault: InMemoryTokenVault
    private lateinit var container: AppContainer

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, KairoDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        fakeApi = FakeTmdbApiService()
        tokenVault = InMemoryTokenVault(null)
        container = AppContainer(
            context = context,
            tokenVault = tokenVault,
            databaseOverride = db,
            apiServiceOverride = fakeApi
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `token validation flow preserves previous token on failure and keeps personal library on removal`() = runBlocking {
        container.libraryRepository.toggleWatchlist(
            MediaSummary(tmdbId = 550, mediaType = MediaType.MOVIE, title = "Fight Club", releaseDate = "1999-10-15")
        )
        assertEquals(1, container.libraryRepository.watchlistDisplayFlow.first().size)

        fakeApi.acceptedToken = "valid_tmdb_read_access_token_123456"
        val okRes = container.catalogRepository.testAndSaveToken("Bearer valid_tmdb_read_access_token_123456")
        assertTrue(okRes is ApiResult.Success)
        assertEquals("valid_tmdb_read_access_token_123456", tokenVault.readToken())

        val failRes = container.catalogRepository.testAndSaveToken("invalid_token_value_9999999")
        assertTrue(failRes is ApiResult.Error && failRes.error == TmdbError.Unauthorized)
        assertEquals("valid_tmdb_read_access_token_123456", tokenVault.readToken())

        container.catalogRepository.removeToken()
        assertFalse(container.catalogRepository.hasToken())
        assertEquals(1, container.libraryRepository.watchlistDisplayFlow.first().size)

        val exported = container.backupManager.exportToJson()
        assertFalse(exported.contains("valid_tmdb_read_access_token_123456"))
        assertTrue(exported.contains("Fight Club"))
    }

    @Test
    fun `watchlist, watch events, ratings, and viewing insights update consistently`() = runBlocking {
        val summary = MediaSummary(tmdbId = 603, mediaType = MediaType.MOVIE, title = "The Matrix", releaseDate = "1999-03-30")
        container.libraryRepository.addToWatchlist(603, MediaType.MOVIE, summary)
        container.libraryRepository.logWatchEvent(603, MediaType.MOVIE, System.currentTimeMillis(), "First watch", summary)
        container.libraryRepository.logWatchEvent(603, MediaType.MOVIE, null, "Rewatch unknown date", summary)
        container.libraryRepository.setRating(603, MediaType.MOVIE, 4.5f, summary)

        val stats = container.libraryRepository.profileStatsFlow.first()
        assertEquals(1, stats.watchlistCount)
        assertEquals(1, stats.watchedCount)

        val events = container.libraryRepository.watchHistoryFlow.first()
        assertEquals(2, events.size)

        val insights = container.libraryRepository.viewingInsightsFlow.first()
        assertEquals(4.5f, insights.averagePersonalRating)
        assertEquals(1, insights.ratingDistribution[4.5f])
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `search debounce ignores intermediate keystrokes and fires once`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            tokenVault.saveToken("valid_tmdb_read_access_token_123456")
            val vm = SearchViewModel(
                catalogRepo = container.catalogRepository,
                libraryRepo = container.libraryRepository,
                prefsRepo = container.preferencesRepository,
                debounceMs = 350L
            )
            advanceUntilIdle()
            fakeApi.searchQueries.clear()

            vm.onQueryChanged("D")
            advanceTimeBy(100)
            vm.onQueryChanged("Du")
            advanceTimeBy(100)
            vm.onQueryChanged("Dune")
            advanceTimeBy(450)
            advanceUntilIdle()

            assertEquals(listOf("Dune"), fakeApi.searchQueries)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `first launch shows Home setup card, navigates tabs, and handles invalid token in TMDB screen`() {
        composeRule.setContent {
            KairoApp(container = container)
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Bring Kairo to life").assertIsDisplayed()
        composeRule.onNodeWithTag("home_watchlist_empty").assertIsDisplayed()

        composeRule.onNodeWithTag("nav_tab_search").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("search_missing_token_card").assertIsDisplayed()

        composeRule.onNodeWithTag("nav_tab_profile").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Your space").assertIsDisplayed()

        composeRule.onNodeWithTag("profile_list")
            .performScrollToNode(hasTestTag("settings_tmdb_connection"))
        composeRule.onNodeWithTag("settings_tmdb_connection").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("tmdb_token_field").performTextInput("invalid_token_1234567890")
        composeRule.onNodeWithTag("tmdb_test_and_save_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("tmdb_feedback_banner").assertIsDisplayed()
        composeRule.onNodeWithText("Your TMDB token was rejected (401/403). Check your API Read Access Token.").assertIsDisplayed()
    }
}

private class FakeTmdbApiService : TmdbApiService {
    var acceptedToken: String = "valid_tmdb_read_access_token_123456"
    val searchQueries = mutableListOf<String>()

    override suspend fun verifyToken(bearerHeader: String): TmdbAuthCheckDto {
        if (bearerHeader == "Bearer $acceptedToken") {
            return TmdbAuthCheckDto(success = true)
        }
        val body = "{}".toResponseBody("application/json".toMediaType())
        throw HttpException(Response.error<Any>(401, body))
    }

    override suspend fun getConfiguration(): TmdbConfigurationDto = TmdbConfigurationDto()

    override suspend fun getTrending(mediaType: String, language: String, page: Int): TmdbPagedResponseDto<TmdbMediaItemDto> =
        TmdbPagedResponseDto(
            page = 1,
            results = listOf(
                TmdbMediaItemDto(id = 693134, mediaType = "movie", title = "Dune: Part Two", backdropPath = "/backdrop.jpg", posterPath = "/poster.jpg", releaseDate = "2024-02-27", voteAverage = 8.2, voteCount = 4500)
            ),
            totalPages = 1,
            totalResults = 1
        )

    override suspend fun getPopularMovies(language: String, region: String, page: Int) = getTrending("movie", language, page)
    override suspend fun getPopularSeries(language: String, page: Int) = TmdbPagedResponseDto<TmdbMediaItemDto>()
    override suspend fun getTopRatedMovies(language: String, region: String, page: Int) = TmdbPagedResponseDto<TmdbMediaItemDto>()
    override suspend fun getTopRatedSeries(language: String, page: Int) = TmdbPagedResponseDto<TmdbMediaItemDto>()
    override suspend fun getUpcomingMovies(language: String, region: String, page: Int) = TmdbPagedResponseDto<TmdbMediaItemDto>()

    override suspend fun searchMulti(query: String, language: String, includeAdult: Boolean, page: Int): TmdbPagedResponseDto<TmdbMediaItemDto> {
        searchQueries.add(query)
        return getTrending("all", language, page)
    }

    override suspend fun searchMovies(query: String, language: String, region: String, includeAdult: Boolean, page: Int) = searchMulti(query, language, includeAdult, page)
    override suspend fun searchSeries(query: String, language: String, includeAdult: Boolean, page: Int) = searchMulti(query, language, includeAdult, page)
    override suspend fun searchPeople(query: String, language: String, includeAdult: Boolean, page: Int) = searchMulti(query, language, includeAdult, page)
    override suspend fun getMovieGenres(language: String) = TmdbGenreListResponseDto(listOf(TmdbGenreDto(878, "Science Fiction")))
    override suspend fun getTvGenres(language: String) = TmdbGenreListResponseDto(listOf(TmdbGenreDto(18, "Drama")))
    override suspend fun discoverMoviesByGenre(genreId: Int, language: String, region: String, sortBy: String, page: Int) = TmdbPagedResponseDto<TmdbMediaItemDto>()
    override suspend fun discoverTvByGenre(genreId: Int, language: String, sortBy: String, page: Int) = TmdbPagedResponseDto<TmdbMediaItemDto>()
    override suspend fun getMovieDetail(movieId: Int, language: String, appendToResponse: String) = TmdbMovieDetailDto(id = movieId, title = "Dune: Part Two")
    override suspend fun getTvDetail(tvId: Int, language: String, appendToResponse: String) = TmdbTvDetailDto(id = tvId, name = "Severance")
    override suspend fun getTvSeason(tvId: Int, seasonNumber: Int, language: String) = TmdbSeasonDetailDto(seasonNumber = seasonNumber)
    override suspend fun getPersonDetail(personId: Int, language: String, appendToResponse: String) = TmdbPersonDetailDto(id = personId, name = "Denis Villeneuve")
}
