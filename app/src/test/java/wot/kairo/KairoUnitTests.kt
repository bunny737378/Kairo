package wot.kairo

import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import okhttp3.ConnectionPool
import okhttp3.Dns
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import wot.kairo.data.network.CatalogError
import wot.kairo.data.network.CatalogErrorMapper
import wot.kairo.data.network.DnsProvider
import wot.kairo.data.network.KairoDnsResolver
import wot.kairo.data.remote.ItunesMovieDto
import wot.kairo.data.remote.TvMazeEpisodeDto
import wot.kairo.data.remote.TvMazeImageDto
import wot.kairo.data.remote.TvMazeRatingDto
import wot.kairo.data.remote.TvMazeShowDto
import wot.kairo.data.remote.TvMazeShowEmbeddedDto
import wot.kairo.data.repository.BackupValidationResult
import wot.kairo.data.repository.CatalogMappers
import wot.kairo.data.repository.KairoBackupManager
import wot.kairo.data.repository.KairoBackupPayload
import wot.kairo.domain.model.CatalogSourceId
import wot.kairo.domain.model.EpisodeItem
import wot.kairo.domain.model.MediaKey
import wot.kairo.domain.model.MediaType
import wot.kairo.domain.util.EpisodeProgressCalculator
import wot.kairo.domain.util.HtmlTextSanitizer
import java.net.ConnectException
import java.net.InetAddress
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.time.LocalDate
import javax.net.ssl.SSLHandshakeException

@OptIn(ExperimentalCoroutinesApi::class)
class KairoUnitTests {

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    // --- 1. Package & Composite Key Identity ---

    @Test
    fun compositeMediaKeys_doNotCollideAcrossCatalogSources() {
        val tvMazeItem = MediaKey(externalId = 100, mediaType = MediaType.TV, source = CatalogSourceId.TVMAZE)
        val legacyTmdbItem = MediaKey(externalId = 100, mediaType = MediaType.TV, source = CatalogSourceId.TMDB_LEGACY)
        val itunesMovie = MediaKey(externalId = 100, mediaType = MediaType.MOVIE, source = CatalogSourceId.ITUNES)

        assertNotEquals(tvMazeItem, legacyTmdbItem)
        assertNotEquals(tvMazeItem, itunesMovie)
        assertEquals("tvmaze:tv:100", tvMazeItem.storageKey)
        assertEquals("tmdb:tv:100", legacyTmdbItem.storageKey)
        assertEquals("itunes:movie:100", itunesMovie.storageKey)
    }

    // --- 2. Source Mapping & Honest Partial Coverage ---

    @Test
    fun tvMazeMapper_sanitizesHtmlAndNormalizesHttpsImages() {
        val dto = TvMazeShowDto(
            id = 42,
            name = "Signal in the Dark",
            genres = listOf("Drama", "Sci-Fi"),
            status = "Running",
            averageRuntime = 52,
            premiered = "2024-09-12",
            rating = TvMazeRatingDto(average = 8.4),
            image = TvMazeImageDto(
                medium = "http://static.tvmaze.com/uploads/images/medium_portrait/1/42.jpg",
                original = "http://static.tvmaze.com/uploads/images/original_untouched/1/42.jpg"
            ),
            summary = "<p>A <b>calm</b> mystery &amp; thriller.</p>",
            embedded = TvMazeShowEmbeddedDto(
                episodes = listOf(
                    TvMazeEpisodeDto(id = 1, name = "Pilot", season = 1, number = 1, airdate = "2024-09-12", runtime = 55)
                )
            )
        )

        val detail = with(CatalogMappers) { dto.toMediaDetail() }
        assertEquals(CatalogSourceId.TVMAZE, detail.source)
        assertEquals(MediaType.TV, detail.mediaType)
        assertEquals("A calm mystery & thriller.", detail.overview)
        assertEquals("https://static.tvmaze.com/uploads/images/medium_portrait/1/42.jpg", detail.posterUrl)
        assertEquals("https://static.tvmaze.com/uploads/images/original_untouched/1/42.jpg", detail.backdropUrl)
        assertEquals(8.4, detail.voteAverage)
        assertTrue(detail.capabilities.hasCommunityRating)
        assertTrue(detail.capabilities.hasSeasonsAndEpisodes)
        assertEquals(1, detail.episodes.size)
    }

    @Test
    fun itunesMapper_upgradesArtworkAndDoesNotFabricateMissingRatingsOrCast() {
        val dto = ItunesMovieDto(
            trackId = 998877,
            artistName = "Denis Villeneuve",
            trackName = "Arrival",
            previewUrl = "https://video-ssl.itunes.apple.com/preview.m4v",
            artworkUrl100 = "http://is1-ssl.mzstatic.com/image/thumb/Video/100x100bb.jpg",
            releaseDate = "2016-11-11T08:00:00Z",
            trackTimeMillis = 6_960_000L,
            primaryGenreName = "Sci-Fi & Fantasy",
            longDescription = "A linguist works with the military to communicate with alien lifeforms."
        )

        val detail = with(CatalogMappers) { dto.toMediaDetail() }!!
        assertEquals(CatalogSourceId.ITUNES, detail.source)
        assertEquals(MediaType.MOVIE, detail.mediaType)
        assertEquals("https://is1-ssl.mzstatic.com/image/thumb/Video/600x600bb.jpg", detail.posterUrl)
        assertEquals("2016-11-11", detail.releaseDate)
        assertEquals(116, detail.runtimeMinutes)
        assertEquals("Denis Villeneuve", detail.directorOrNetwork)
        assertNull(detail.voteAverage)
        assertFalse(detail.capabilities.hasCommunityRating)
        assertFalse(detail.capabilities.hasCast)
        assertTrue(detail.capabilities.hasTrailers)
        assertEquals(1, detail.trailers.size)
    }

    @Test
    fun htmlTextSanitizer_handlesEntitiesAndBreaksCleanly() {
        val clean = HtmlTextSanitizer.toPlainText("<p>First &mdash; line.</p><p>Second&#39;s &quot;quote&quot; &amp; more.</p>")
        assertEquals("First — line.\n\nSecond's \"quote\" & more.", clean)
    }

    // --- 3. DNS-over-HTTPS Provider Config & Strict No-Silent-Fallback ---

    @Test
    fun dnsProviders_haveExpectedEndpointsBootstrapIpsAndAdGuardFilteringNotice() {
        assertEquals(5, DnsProvider.entries.size)
        assertNull(DnsProvider.SYSTEM.dohUrl)
        assertTrue(DnsProvider.SYSTEM.bootstrapIps.isEmpty())

        val thirdParty = DnsProvider.entries.filter { it != DnsProvider.SYSTEM }
        assertEquals(4, thirdParty.size)
        thirdParty.forEach { provider ->
            assertTrue("${provider.name} must use HTTPS DoH URL", provider.dohUrl!!.startsWith("https://"))
            assertTrue("${provider.name} must define bootstrap IPs", provider.bootstrapIps.size >= 2)
            assertTrue("${provider.name} must include privacy policy URL", provider.privacyPolicyUrl!!.startsWith("https://"))
        }
        assertTrue(DnsProvider.ADGUARD.mayFilterDomains)
        assertFalse(DnsProvider.CLOUDFLARE.mayFilterDomains)
        assertFalse(DnsProvider.GOOGLE.mayFilterDomains)
        assertFalse(DnsProvider.QUAD9.mayFilterDomains)
    }

    @Test
    fun kairoDnsResolver_neverSilentlyFallsBackToSystemDnsWhenDohFails() {
        var systemDnsCalled = false
        val fakeSystemDns = object : Dns {
            override fun lookup(hostname: String): List<InetAddress> {
                systemDnsCalled = true
                return listOf(InetAddress.getByName("127.0.0.1"))
            }
        }
        val failingDoh = object : Dns {
            override fun lookup(hostname: String): List<InetAddress> {
                throw UnknownHostException("Simulated DoH failure")
            }
        }

        val resolver = KairoDnsResolver(
            initialProvider = DnsProvider.CLOUDFLARE,
            systemDns = fakeSystemDns,
            dohFactory = { failingDoh }
        )

        try {
            resolver.lookup("api.tvmaze.com")
            fail("Expected UnknownHostException when selected DoH provider fails")
        } catch (_: UnknownHostException) {
            // Expected
        }
        assertFalse("Must NEVER silently fall back to system DNS when third-party DoH fails", systemDnsCalled)
    }

    @Test
    fun kairoDnsResolver_switchesProviderAndResolvesViaSelectedDoh() {
        val fakeSystemIp = InetAddress.getByName("10.0.0.1")
        val fakeQuad9Ip = InetAddress.getByName("9.9.9.9")

        val resolver = KairoDnsResolver(
            initialProvider = DnsProvider.SYSTEM,
            systemDns = object : Dns {
                override fun lookup(hostname: String) = listOf(fakeSystemIp)
            },
            dohFactory = { provider ->
                object : Dns {
                    override fun lookup(hostname: String) =
                        if (provider == DnsProvider.QUAD9) listOf(fakeQuad9Ip)
                        else listOf(InetAddress.getByName("1.1.1.1"))
                }
            }
        )

        assertEquals(listOf(fakeSystemIp), resolver.lookup("api.tvmaze.com"))

        val pool = ConnectionPool()
        resolver.setProvider(DnsProvider.QUAD9, listOf(pool))
        assertEquals(DnsProvider.QUAD9, resolver.activeProvider)
        assertEquals(listOf(fakeQuad9Ip), resolver.lookup("api.tvmaze.com"))
    }

    // --- 4. Connectivity & Error Classification Copy ---

    @Test
    fun errorMapper_classifiesAllNetworkAndHttpStatesAccurately() {
        val offline = CatalogErrorMapper.map(UnknownHostException("no network"), isOnline = false)
        assertTrue(offline is CatalogError.Offline)
        assertEquals("You're offline. Showing saved items where available.", offline.userMessage)

        val dns = CatalogErrorMapper.map(UnknownHostException("unable to resolve host"), isOnline = true)
        assertTrue(dns is CatalogError.DnsFailure)
        assertTrue(dns.isDnsRelated)
        assertEquals(
            "Could not resolve the catalog server. Check your connection or try another DNS provider in Profile → Network & DNS.",
            dns.userMessage
        )
        assertFalse("DNS failure must not falsely claim regional restriction", dns.userMessage.contains("region", ignoreCase = true))

        val timeout = CatalogErrorMapper.map(SocketTimeoutException("timeout"), isOnline = true)
        assertTrue(timeout is CatalogError.TimeoutOrRefused)
        assertEquals("The catalog server didn't respond in time. Try again.", timeout.userMessage)

        val refused = CatalogErrorMapper.map(ConnectException("refused"), isOnline = true)
        assertTrue(refused is CatalogError.TimeoutOrRefused)

        val tls = CatalogErrorMapper.map(SSLHandshakeException("cert expired"), isOnline = true)
        assertTrue(tls is CatalogError.TlsError)
        assertEquals("Secure connection failed. Check device date/time or network interception.", tls.userMessage)

        val http401 = CatalogErrorMapper.map(httpException(401), isOnline = true)
        assertTrue(http401 is CatalogError.HttpUnauthorized)

        val http403 = CatalogErrorMapper.map(httpException(403), isOnline = true)
        assertTrue(http403 is CatalogError.HttpForbidden)

        val http429 = CatalogErrorMapper.mapHttpCode(429, retryAfterHeader = "30")
        assertTrue(http429 is CatalogError.HttpRateLimited)
        assertEquals(30, http429.retryAfterSeconds)

        val http503 = CatalogErrorMapper.map(httpException(503), isOnline = true)
        assertTrue(http503 is CatalogError.HttpServerError)
        assertEquals("The catalog service is temporarily unavailable.", http503.userMessage)

        val regional = CatalogErrorMapper.mapHttpCode(451)
        assertTrue(regional is CatalogError.RegionalRestriction)
    }

    // --- 5. Episode Progress Calculator ---

    @Test
    fun episodeProgress_excludesFutureAndSpecialsByDefault() {
        val today = LocalDate.of(2026, 6, 1)
        val episodes = listOf(
            EpisodeItem(0, 1, "Special", airDate = "2025-12-25"),
            EpisodeItem(1, 1, "Ep 1", airDate = "2026-05-01"),
            EpisodeItem(1, 2, "Ep 2", airDate = "2026-05-08"),
            EpisodeItem(1, 3, "Ep 3 Future", airDate = "2026-06-15"),
            EpisodeItem(1, 4, "Ep 4 TBD", airDate = null)
        )

        val progress = EpisodeProgressCalculator.calculate(
            episodes = episodes,
            watchedKeys = setOf(1 to 1),
            includeSpecials = false,
            today = today
        )
        assertEquals(1, progress.watchedAiredCount)
        assertEquals(2, progress.totalAiredCount)
        assertEquals(2, progress.nextUnwatchedAired?.episodeNumber)
        assertEquals(1, progress.futureEpisodesCount)
        assertEquals(1, progress.unknownDateEpisodesCount)
    }

    // --- 6. Backup Compatibility (Legacy v1 from app.kairo.tracker + Current v2) ---

    @Test
    fun backupValidator_acceptsLegacySchemaV1AndTagsSourceAsTmdbLegacy() {
        val legacyV1Json = """
            {
              "schemaVersion": 1,
              "appName": "Kairo",
              "exportedAtMillis": 1730000000000,
              "mediaMetadata": [
                { "tmdbId": 550, "mediaType": "movie", "title": "Fight Club", "runtimeMinutes": 139 }
              ],
              "watchlist": [
                { "tmdbId": 550, "mediaType": "movie", "addedAt": 1730000000000 }
              ],
              "ratings": [
                { "tmdbId": 550, "mediaType": "movie", "rating": 4.5, "updatedAt": 1730000000000 }
              ]
            }
        """.trimIndent()

        val manager = KairoBackupManager(dao = FakeNoOpDao(), moshi = moshi)
        val result = manager.validateJson(legacyV1Json)
        assertTrue(result is BackupValidationResult.Valid)
        val valid = (result as BackupValidationResult.Valid).backup
        assertEquals(KairoBackupPayload.LEGACY_SCHEMA_VERSION, valid.schemaVersion)
        assertEquals(550, valid.watchlist.first().resolvedId())
        assertEquals(CatalogSourceId.TMDB_LEGACY.key, valid.watchlist.first().resolvedSource())
    }

    @Test
    fun backupValidator_rejectsCorruptAndInvalidSchemaPayloads() = runTest {
        val manager = KairoBackupManager(dao = FakeNoOpDao(), moshi = moshi)
        assertTrue(manager.validateJson("") is BackupValidationResult.Invalid)
        assertTrue(manager.validateJson("{not json") is BackupValidationResult.Invalid)
        assertTrue(manager.validateJson("""{"schemaVersion":99,"appName":"Kairo"}""") is BackupValidationResult.Invalid)
        assertTrue(manager.validateJson("""{"schemaVersion":2,"appName":"OtherApp"}""") is BackupValidationResult.Invalid)
    }

    private fun httpException(code: Int): HttpException {
        val body = "{}".toResponseBody("application/json".toMediaType())
        return HttpException(Response.error<Any>(code, body))
    }
}

private class FakeNoOpDao : wot.kairo.data.local.db.KairoDao {
    override suspend fun upsertCachedMedia(item: wot.kairo.data.local.db.CachedMediaEntity) = Unit
    override suspend fun upsertCachedMediaList(items: List<wot.kairo.data.local.db.CachedMediaEntity>) = Unit
    override suspend fun getCachedMedia(externalId: Int, mediaType: String, source: String) = null
    override fun observeCachedMedia(externalId: Int, mediaType: String, source: String) = kotlinx.coroutines.flow.flowOf(null)
    override fun observeAllCachedMedia() = kotlinx.coroutines.flow.flowOf(emptyList<wot.kairo.data.local.db.CachedMediaEntity>())
    override suspend fun getAllCachedMediaOnce() = emptyList<wot.kairo.data.local.db.CachedMediaEntity>()
    override fun observeWatchlist() = kotlinx.coroutines.flow.flowOf(emptyList<wot.kairo.data.local.db.WatchlistEntity>())
    override suspend fun getWatchlistOnce() = emptyList<wot.kairo.data.local.db.WatchlistEntity>()
    override fun observeIsInWatchlist(externalId: Int, mediaType: String, source: String) = kotlinx.coroutines.flow.flowOf(false)
    override suspend fun insertWatchlist(item: wot.kairo.data.local.db.WatchlistEntity) = Unit
    override suspend fun deleteFromWatchlist(externalId: Int, mediaType: String, source: String) = Unit
    override fun observeWatchEvents() = kotlinx.coroutines.flow.flowOf(emptyList<wot.kairo.data.local.db.WatchEventEntity>())
    override suspend fun getWatchEventsOnce() = emptyList<wot.kairo.data.local.db.WatchEventEntity>()
    override fun observeWatchEventsForMedia(externalId: Int, mediaType: String, source: String) = kotlinx.coroutines.flow.flowOf(emptyList<wot.kairo.data.local.db.WatchEventEntity>())
    override suspend fun insertWatchEvent(event: wot.kairo.data.local.db.WatchEventEntity) = 1L
    override suspend fun updateWatchEvent(event: wot.kairo.data.local.db.WatchEventEntity) = Unit
    override suspend fun deleteWatchEvent(id: Long) = Unit
    override fun observeAllRatings() = kotlinx.coroutines.flow.flowOf(emptyList<wot.kairo.data.local.db.UserRatingEntity>())
    override suspend fun getAllRatingsOnce() = emptyList<wot.kairo.data.local.db.UserRatingEntity>()
    override fun observeRating(externalId: Int, mediaType: String, source: String) = kotlinx.coroutines.flow.flowOf(null)
    override suspend fun upsertRating(rating: wot.kairo.data.local.db.UserRatingEntity) = Unit
    override suspend fun deleteRating(externalId: Int, mediaType: String, source: String) = Unit
    override fun observeCustomLists() = kotlinx.coroutines.flow.flowOf(emptyList<wot.kairo.data.local.db.CustomListEntity>())
    override suspend fun getCustomListsOnce() = emptyList<wot.kairo.data.local.db.CustomListEntity>()
    override fun observeCustomList(listId: Long) = kotlinx.coroutines.flow.flowOf(null)
    override suspend fun insertCustomList(list: wot.kairo.data.local.db.CustomListEntity) = 1L
    override suspend fun updateCustomList(listId: Long, name: String, description: String, updatedAt: Long) = Unit
    override suspend fun deleteCustomList(listId: Long) = Unit
    override fun observeAllCustomListItems() = kotlinx.coroutines.flow.flowOf(emptyList<wot.kairo.data.local.db.CustomListItemEntity>())
    override suspend fun getAllCustomListItemsOnce() = emptyList<wot.kairo.data.local.db.CustomListItemEntity>()
    override fun observeListItems(listId: Long) = kotlinx.coroutines.flow.flowOf(emptyList<wot.kairo.data.local.db.CustomListItemEntity>())
    override suspend fun nextListItemPosition(listId: Long) = 0
    override suspend fun insertListItem(item: wot.kairo.data.local.db.CustomListItemEntity) = Unit
    override suspend fun deleteListItem(listId: Long, externalId: Int, mediaType: String, source: String) = Unit
    override suspend fun updateSingleListItemPosition(listId: Long, externalId: Int, mediaType: String, source: String, position: Int) = Unit
    override fun observeFollowedSeries() = kotlinx.coroutines.flow.flowOf(emptyList<wot.kairo.data.local.db.FollowedSeriesEntity>())
    override suspend fun getFollowedSeriesOnce() = emptyList<wot.kairo.data.local.db.FollowedSeriesEntity>()
    override fun observeIsFollowingSeries(seriesId: Int, source: String) = kotlinx.coroutines.flow.flowOf(false)
    override suspend fun upsertFollowedSeries(entity: wot.kairo.data.local.db.FollowedSeriesEntity) = Unit
    override suspend fun deleteFollowedSeries(seriesId: Int, source: String) = Unit
    override fun observeAllWatchedEpisodes() = kotlinx.coroutines.flow.flowOf(emptyList<wot.kairo.data.local.db.WatchedEpisodeEntity>())
    override suspend fun getAllWatchedEpisodesOnce() = emptyList<wot.kairo.data.local.db.WatchedEpisodeEntity>()
    override fun observeWatchedEpisodesForSeries(seriesId: Int, source: String) = kotlinx.coroutines.flow.flowOf(emptyList<wot.kairo.data.local.db.WatchedEpisodeEntity>())
    override suspend fun insertWatchedEpisode(ep: wot.kairo.data.local.db.WatchedEpisodeEntity) = Unit
    override suspend fun insertWatchedEpisodes(episodes: List<wot.kairo.data.local.db.WatchedEpisodeEntity>) = Unit
    override suspend fun deleteWatchedEpisode(seriesId: Int, source: String, seasonNumber: Int, episodeNumber: Int) = Unit
    override suspend fun deleteWatchedSeason(seriesId: Int, source: String, seasonNumber: Int) = Unit
    override suspend fun deleteAllWatchedForSeries(seriesId: Int, source: String) = Unit
    override fun observeAllCachedEpisodes() = kotlinx.coroutines.flow.flowOf(emptyList<wot.kairo.data.local.db.CachedEpisodeEntity>())
    override fun observeCachedEpisodesForSeries(seriesId: Int, source: String) = kotlinx.coroutines.flow.flowOf(emptyList<wot.kairo.data.local.db.CachedEpisodeEntity>())
    override suspend fun getCachedEpisodesForSeriesOnce(seriesId: Int, source: String) = emptyList<wot.kairo.data.local.db.CachedEpisodeEntity>()
    override suspend fun upsertCachedEpisodes(episodes: List<wot.kairo.data.local.db.CachedEpisodeEntity>) = Unit
    override fun observeRecentSearches() = kotlinx.coroutines.flow.flowOf(emptyList<wot.kairo.data.local.db.RecentSearchEntity>())
    override suspend fun upsertRecentSearch(entity: wot.kairo.data.local.db.RecentSearchEntity) = Unit
    override suspend fun deleteRecentSearch(query: String) = Unit
    override suspend fun clearRecentSearches() = Unit
    override suspend fun getFeedCache(feedKey: String) = null
    override suspend fun upsertFeedCache(entity: wot.kairo.data.local.db.FeedCacheEntity) = Unit
    override suspend fun clearFeedCache() = Unit
    override suspend fun clearWatchlist() = Unit
    override suspend fun clearWatchEvents() = Unit
    override suspend fun clearRatings() = Unit
    override suspend fun clearCustomLists() = Unit
    override suspend fun clearFollowedSeries() = Unit
    override suspend fun clearWatchedEpisodes() = Unit
}
