package wot.kairo.data.repository

import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import wot.kairo.data.local.db.CachedEpisodeEntity
import wot.kairo.data.local.db.CachedMediaEntity
import wot.kairo.data.local.db.FeedCacheEntity
import wot.kairo.data.local.db.KairoDao
import wot.kairo.data.network.CatalogError
import wot.kairo.data.network.CatalogErrorMapper
import wot.kairo.data.network.ConnectivityChecker
import wot.kairo.data.remote.ItunesApiService
import wot.kairo.data.remote.ItunesMovieDto
import wot.kairo.data.remote.TvMazeApiService
import wot.kairo.data.remote.TvMazeEpisodeDto
import wot.kairo.data.remote.TvMazePersonDto
import wot.kairo.data.remote.TvMazeShowDto
import wot.kairo.domain.model.CastMember
import wot.kairo.domain.model.CatalogSourceId
import wot.kairo.domain.model.EpisodeItem
import wot.kairo.domain.model.GenreItem
import wot.kairo.domain.model.MediaCapabilities
import wot.kairo.domain.model.MediaDetail
import wot.kairo.domain.model.MediaSummary
import wot.kairo.domain.model.MediaType
import wot.kairo.domain.model.PersonCredit
import wot.kairo.domain.model.PersonDetail
import wot.kairo.domain.model.PersonSummary
import wot.kairo.domain.model.SearchScope
import wot.kairo.domain.model.SeasonSummary
import wot.kairo.domain.model.VideoTrailer
import wot.kairo.domain.util.HtmlTextSanitizer
import java.time.LocalDate

sealed class CatalogResult<out T> {
    data class Success<T>(
        val data: T,
        val isFromCache: Boolean = false,
        val cachedAtMillis: Long? = null
    ) : CatalogResult<T>()

    data class Failure<T>(
        val error: CatalogError,
        val cachedFallback: T? = null,
        val cachedAtMillis: Long? = null
    ) : CatalogResult<T>()
}

data class SearchResultsBundle(
    val media: List<MediaSummary> = emptyList(),
    val people: List<PersonSummary> = emptyList(),
    val partialError: CatalogError? = null
)

interface CatalogSource {
    suspend fun getTrending(region: String = "US", forceRefresh: Boolean = false): CatalogResult<List<MediaSummary>>
    suspend fun getPopularMovies(region: String = "US", page: Int = 1, forceRefresh: Boolean = false): CatalogResult<List<MediaSummary>>
    suspend fun getPopularSeries(page: Int = 1, forceRefresh: Boolean = false): CatalogResult<List<MediaSummary>>
    suspend fun getComingSoon(region: String = "US", forceRefresh: Boolean = false): CatalogResult<List<MediaSummary>>
    suspend fun getGenres(): List<GenreItem>
    suspend fun getGenreTitles(genreName: String, region: String = "US", page: Int = 1): CatalogResult<List<MediaSummary>>
    suspend fun search(query: String, scope: SearchScope, region: String = "US"): CatalogResult<SearchResultsBundle>
    suspend fun getMediaDetail(externalId: Int, mediaType: MediaType, source: CatalogSourceId, region: String = "US"): CatalogResult<MediaDetail>
    suspend fun getPersonDetail(personId: Int, source: CatalogSourceId): CatalogResult<PersonDetail>
    suspend fun clearNetworkCache()
}

@JsonClass(generateAdapter = true)
data class CachedFeedPayload(
    val items: List<CachedFeedMediaDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class CachedFeedMediaDto(
    val externalId: Int,
    val mediaType: String,
    val source: String,
    val title: String,
    val overview: String = "",
    val posterUrl: String? = null,
    val backdropUrl: String? = null,
    val releaseDate: String? = null,
    val voteAverage: Double? = null,
    val voteCount: Int = 0,
    val genres: List<String> = emptyList(),
    val runtimeMinutes: Int? = null
)

object CatalogMappers {

    fun TvMazeShowDto.toMediaSummary(): MediaSummary = MediaSummary(
        externalId = id,
        mediaType = MediaType.TV,
        source = CatalogSourceId.TVMAZE,
        title = name,
        overview = HtmlTextSanitizer.toPlainText(summary),
        posterUrl = image?.mediumHttpsUrl(),
        backdropUrl = image?.bestHttpsUrl(),
        releaseDate = premiered,
        voteAverage = rating?.average,
        voteCount = if (rating?.average != null) 1 else 0,
        genres = genres,
        runtimeMinutes = averageRuntime ?: runtime
    )

    fun TvMazeShowDto.toMediaDetail(): MediaDetail {
        val episodesList = embedded?.episodes.orEmpty().map { it.toDomain() }
        val today = LocalDate.now()
        val nextAir = episodesList
            .mapNotNull { it.parsedAirDate }
            .filter { !it.isBefore(today) }
            .minOrNull()
            ?.toString()

        val seasonsList = embedded?.seasons.orEmpty().map { s ->
            val count = s.episodeOrder ?: episodesList.count { it.seasonNumber == s.number }
            SeasonSummary(
                seasonNumber = s.number,
                name = s.name?.takeIf { it.isNotBlank() } ?: "Season ${s.number}",
                episodeCount = count,
                airDate = s.premiereDate,
                posterUrl = s.image?.mediumHttpsUrl() ?: image?.mediumHttpsUrl(),
                overview = HtmlTextSanitizer.toPlainText(s.summary)
            )
        }

        val castList = embedded?.cast.orEmpty()
            .mapNotNull { entry ->
                val person = entry.person ?: return@mapNotNull null
                CastMember(
                    personId = person.id,
                    source = CatalogSourceId.TVMAZE,
                    name = person.name,
                    character = entry.character?.name.orEmpty(),
                    profileUrl = person.image?.mediumHttpsUrl()
                )
            }
            .distinctBy { it.personId }
            .take(18)

        return MediaDetail(
            externalId = id,
            mediaType = MediaType.TV,
            source = CatalogSourceId.TVMAZE,
            title = name,
            overview = HtmlTextSanitizer.toPlainText(summary),
            posterUrl = image?.mediumHttpsUrl(),
            backdropUrl = image?.bestHttpsUrl(),
            releaseDate = premiered,
            voteAverage = rating?.average,
            voteCount = if (rating?.average != null) 1 else 0,
            runtimeMinutes = averageRuntime ?: runtime,
            genres = genres,
            status = status,
            language = language,
            directorOrNetwork = network?.name ?: webChannel?.name,
            nextAirDate = nextAir,
            numberOfSeasons = seasonsList.size.takeIf { it > 0 },
            numberOfEpisodes = episodesList.size.takeIf { it > 0 },
            seasons = seasonsList,
            episodes = episodesList,
            cast = castList,
            trailers = emptyList(),
            similar = emptyList(),
            externalWebUrl = url,
            capabilities = MediaCapabilities(
                hasCommunityRating = rating?.average != null,
                hasCast = castList.isNotEmpty(),
                hasSeasonsAndEpisodes = true,
                hasTrailers = false,
                isOfflineImportedOnly = false
            )
        )
    }

    fun TvMazeEpisodeDto.toDomain(): EpisodeItem = EpisodeItem(
        seasonNumber = season ?: 1,
        episodeNumber = number ?: 0,
        name = name?.takeIf { it.isNotBlank() } ?: "Episode ${number ?: 0}",
        overview = HtmlTextSanitizer.toPlainText(summary),
        airDate = airdate,
        runtimeMinutes = runtime,
        stillUrl = image?.bestHttpsUrl()
    )

    fun TvMazePersonDto.toPersonSummary(): PersonSummary = PersonSummary(
        externalId = id,
        source = CatalogSourceId.TVMAZE,
        name = name,
        profileUrl = image?.mediumHttpsUrl(),
        country = country?.name,
        birthday = birthday
    )

    fun ItunesMovieDto.toMediaSummary(): MediaSummary? {
        val id = trackId ?: return null
        val title = trackName?.takeIf { it.isNotBlank() } ?: return null
        val artwork = highResPosterUrl()
        return MediaSummary(
            externalId = id,
            mediaType = MediaType.MOVIE,
            source = CatalogSourceId.ITUNES,
            title = title,
            overview = (longDescription ?: shortDescription).orEmpty().trim(),
            posterUrl = artwork,
            backdropUrl = artwork,
            releaseDate = isoReleaseDate(),
            voteAverage = null, // iTunes Search API does not publish numeric community ratings.
            voteCount = 0,
            genres = listOfNotNull(primaryGenreName?.takeIf { it.isNotBlank() }),
            runtimeMinutes = runtimeMinutes()
        )
    }

    fun ItunesMovieDto.toMediaDetail(): MediaDetail? {
        val id = trackId ?: return null
        val title = trackName?.takeIf { it.isNotBlank() } ?: return null
        val artwork = highResPosterUrl()
        val trailers = listOfNotNull(
            previewUrl?.takeIf { it.startsWith("https://") }?.let { url ->
                VideoTrailer(id = "itunes_$id", name = "Official Preview", url = url, type = "Preview")
            }
        )
        return MediaDetail(
            externalId = id,
            mediaType = MediaType.MOVIE,
            source = CatalogSourceId.ITUNES,
            title = title,
            overview = (longDescription ?: shortDescription).orEmpty().trim(),
            posterUrl = artwork,
            backdropUrl = artwork,
            releaseDate = isoReleaseDate(),
            voteAverage = null,
            voteCount = 0,
            runtimeMinutes = runtimeMinutes(),
            genres = listOfNotNull(primaryGenreName?.takeIf { it.isNotBlank() }),
            status = contentAdvisoryRating,
            language = null,
            directorOrNetwork = artistName?.takeIf { it.isNotBlank() },
            trailers = trailers,
            externalWebUrl = trackViewUrl,
            capabilities = MediaCapabilities(
                hasCommunityRating = false,
                hasCast = false,
                hasSeasonsAndEpisodes = false,
                hasTrailers = trailers.isNotEmpty(),
                isOfflineImportedOnly = false
            )
        )
    }
}

class CombinedCatalogRepository(
    private val tvMazeApi: TvMazeApiService,
    private val itunesApi: ItunesApiService,
    private val dao: KairoDao,
    private val connectivityChecker: ConnectivityChecker,
    moshi: Moshi
) : CatalogSource {

    private val feedAdapter = moshi.adapter(CachedFeedPayload::class.java)

    private val supportedGenres = listOf(
        GenreItem("Drama", "Drama"),
        GenreItem("Science-Fiction", "Sci-Fi"),
        GenreItem("Action", "Action"),
        GenreItem("Comedy", "Comedy"),
        GenreItem("Thriller", "Thriller"),
        GenreItem("Crime", "Crime"),
        GenreItem("Mystery", "Mystery"),
        GenreItem("Fantasy", "Fantasy"),
        GenreItem("Horror", "Horror"),
        GenreItem("Animation", "Animation"),
        GenreItem("Documentary", "Documentary"),
        GenreItem("Romance", "Romance")
    )

    override suspend fun getGenres(): List<GenreItem> = supportedGenres

    override suspend fun getTrending(region: String, forceRefresh: Boolean): CatalogResult<List<MediaSummary>> {
        val key = "trending_combined_${region.uppercase()}"
        return fetchCachedFeed(key, TTL_FEED_MS, forceRefresh) {
            coroutineScope {
                val seriesDeferred = async {
                    runCatching {
                        tvMazeApi.getShowsPage(0)
                            .sortedByDescending { (it.weight * 10) + ((it.rating?.average ?: 0.0) * 15).toInt() }
                            .take(14)
                            .map { with(CatalogMappers) { it.toMediaSummary() } }
                    }
                }
                val moviesDeferred = async {
                    runCatching {
                        fetchItunesPopularMovies(region, page = 1).take(12)
                    }
                }
                val seriesRes = seriesDeferred.await()
                val moviesRes = moviesDeferred.await()

                val series = seriesRes.getOrNull().orEmpty()
                val movies = moviesRes.getOrNull().orEmpty()
                if (series.isEmpty() && movies.isEmpty()) {
                    throw (seriesRes.exceptionOrNull() ?: moviesRes.exceptionOrNull()
                        ?: IllegalStateException("No catalog results returned"))
                }
                interleave(series, movies)
            }
        }
    }

    override suspend fun getPopularMovies(
        region: String,
        page: Int,
        forceRefresh: Boolean
    ): CatalogResult<List<MediaSummary>> {
        val key = "popular_movies_${region.uppercase()}_p$page"
        return fetchCachedFeed(key, TTL_FEED_MS, forceRefresh) {
            fetchItunesPopularMovies(region, page)
        }
    }

    override suspend fun getPopularSeries(page: Int, forceRefresh: Boolean): CatalogResult<List<MediaSummary>> {
        val apiPage = (page - 1).coerceAtLeast(0)
        val key = "popular_series_p$apiPage"
        return fetchCachedFeed(key, TTL_FEED_MS, forceRefresh) {
            tvMazeApi.getShowsPage(apiPage)
                .filter { it.image != null }
                .sortedByDescending { (it.weight * 10) + ((it.rating?.average ?: 0.0) * 10).toInt() }
                .take(30)
                .map { with(CatalogMappers) { it.toMediaSummary() } }
        }
    }

    override suspend fun getComingSoon(region: String, forceRefresh: Boolean): CatalogResult<List<MediaSummary>> {
        val todayIso = LocalDate.now().toString()
        val key = "coming_soon_${region.uppercase()}_$todayIso"
        return fetchCachedFeed(key, TTL_SCHEDULE_MS, forceRefresh) {
            val upcomingDates = listOf(
                LocalDate.now().toString(),
                LocalDate.now().plusDays(1).toString()
            )
            val collected = mutableListOf<TvMazeShowDto>()
            for (date in upcomingDates) {
                runCatching { tvMazeApi.getWebSchedule(date) }.getOrNull()?.forEach { item ->
                    item.embedded?.show?.let { collected.add(it) }
                }
                runCatching { tvMazeApi.getCountrySchedule(region.uppercase(), date) }.getOrNull()?.forEach { item ->
                    item.show?.let { collected.add(it) }
                }
            }
            if (collected.isEmpty()) {
                // Retry direct single call so real network error surfaces accurately.
                val direct = tvMazeApi.getWebSchedule(todayIso)
                direct.mapNotNull { it.embedded?.show }.forEach { collected.add(it) }
            }
            collected
                .distinctBy { it.id }
                .filter { it.image != null }
                .sortedByDescending { it.weight }
                .take(24)
                .map { with(CatalogMappers) { it.toMediaSummary() } }
        }
    }

    override suspend fun getGenreTitles(
        genreName: String,
        region: String,
        page: Int
    ): CatalogResult<List<MediaSummary>> {
        val key = "genre_${genreName.lowercase()}_${region.uppercase()}_p$page"
        return fetchCachedFeed(key, TTL_FEED_MS, forceRefresh = false) {
            coroutineScope {
                val tvDeferred = async {
                    runCatching {
                        tvMazeApi.getShowsPage((page - 1).coerceAtLeast(0))
                            .filter { show ->
                                show.genres.any { g ->
                                    g.equals(genreName, ignoreCase = true) ||
                                        (genreName.equals("Science-Fiction", ignoreCase = true) && g.contains("Sci", ignoreCase = true))
                                }
                            }
                            .sortedByDescending { it.weight }
                            .take(18)
                            .map { with(CatalogMappers) { it.toMediaSummary() } }
                    }
                }
                val movieQuery = if (genreName.equals("Science-Fiction", ignoreCase = true)) "Sci-Fi" else genreName
                val movieDeferred = async {
                    runCatching {
                        itunesApi.searchMovies(
                            term = movieQuery,
                            country = region.uppercase(),
                            limit = 20
                        ).results.mapNotNull { with(CatalogMappers) { it.toMediaSummary() } }
                    }
                }
                val tvList = tvDeferred.await().getOrNull().orEmpty()
                val movieList = movieDeferred.await().getOrNull().orEmpty()
                if (tvList.isEmpty() && movieList.isEmpty()) {
                    throw (tvDeferred.await().exceptionOrNull()
                        ?: movieDeferred.await().exceptionOrNull()
                        ?: IllegalStateException("No titles found"))
                }
                interleave(movieList, tvList)
            }
        }
    }

    override suspend fun search(
        query: String,
        scope: SearchScope,
        region: String
    ): CatalogResult<SearchResultsBundle> {
        val clean = query.trim()
        if (clean.isEmpty()) return CatalogResult.Success(SearchResultsBundle())
        if (!connectivityChecker.isOnline()) {
            return CatalogResult.Failure(CatalogError.Offline)
        }

        return try {
            coroutineScope {
                val moviesDeferred = if (scope == SearchScope.ALL || scope == SearchScope.MOVIES) {
                    async {
                        runCatching {
                            itunesApi.searchMovies(
                                term = clean,
                                country = region.uppercase(),
                                limit = if (scope == SearchScope.MOVIES) 35 else 18
                            ).results.mapNotNull { with(CatalogMappers) { it.toMediaSummary() } }
                        }
                    }
                } else null

                val seriesDeferred = if (scope == SearchScope.ALL || scope == SearchScope.SERIES) {
                    async {
                        runCatching {
                            tvMazeApi.searchShows(clean)
                                .map { with(CatalogMappers) { it.show.toMediaSummary() } }
                        }
                    }
                } else null

                val peopleDeferred = if (scope == SearchScope.ALL || scope == SearchScope.PEOPLE) {
                    async {
                        runCatching {
                            tvMazeApi.searchPeople(clean)
                                .map { with(CatalogMappers) { it.person.toPersonSummary() } }
                        }
                    }
                } else null

                val moviesRes = moviesDeferred?.await()
                val seriesRes = seriesDeferred?.await()
                val peopleRes = peopleDeferred?.await()

                val movies = moviesRes?.getOrNull().orEmpty()
                val series = seriesRes?.getOrNull().orEmpty()
                val people = peopleRes?.getOrNull().orEmpty()

                val errors = listOfNotNull(
                    moviesRes?.exceptionOrNull(),
                    seriesRes?.exceptionOrNull(),
                    peopleRes?.exceptionOrNull()
                )
                val requestedCount = listOfNotNull(moviesDeferred, seriesDeferred, peopleDeferred).size

                if (errors.size == requestedCount && errors.isNotEmpty()) {
                    return@coroutineScope CatalogResult.Failure(
                        CatalogErrorMapper.map(errors.first(), connectivityChecker.isOnline())
                    )
                }

                val combinedMedia = when (scope) {
                    SearchScope.MOVIES -> movies
                    SearchScope.SERIES -> series
                    SearchScope.PEOPLE -> emptyList()
                    SearchScope.ALL -> interleave(series, movies)
                }

                CatalogResult.Success(
                    SearchResultsBundle(
                        media = combinedMedia,
                        people = people,
                        partialError = errors.firstOrNull()?.let {
                            CatalogErrorMapper.map(it, connectivityChecker.isOnline())
                        }
                    )
                )
            }
        } catch (t: Throwable) {
            CatalogResult.Failure(CatalogErrorMapper.map(t, connectivityChecker.isOnline()))
        }
    }

    override suspend fun getMediaDetail(
        externalId: Int,
        mediaType: MediaType,
        source: CatalogSourceId,
        region: String
    ): CatalogResult<MediaDetail> {
        val cached = dao.getCachedMedia(externalId, mediaType.apiValue, source.key)
        val cachedEpisodes = if (mediaType == MediaType.TV) {
            dao.getCachedEpisodesForSeriesOnce(externalId, source.key).map { it.toDomain() }
        } else emptyList()

        // Legacy TMDB items imported from older backups remain viewable offline without calling TMDB.
        if (source == CatalogSourceId.TMDB_LEGACY) {
            val detail = cached?.toOfflineDetail(cachedEpisodes) ?: MediaDetail(
                externalId = externalId,
                mediaType = mediaType,
                source = CatalogSourceId.TMDB_LEGACY,
                title = "Imported Title #$externalId",
                overview = "Imported from a previous Kairo backup. Your watchlist, watch history, ratings, and notes are preserved locally.",
                capabilities = MediaCapabilities(
                    hasCommunityRating = false,
                    hasCast = false,
                    hasSeasonsAndEpisodes = mediaType == MediaType.TV,
                    hasTrailers = false,
                    isOfflineImportedOnly = true
                )
            )
            return CatalogResult.Success(detail, isFromCache = true, cachedAtMillis = cached?.updatedAt)
        }

        if (!connectivityChecker.isOnline()) {
            return if (cached != null) {
                CatalogResult.Failure(
                    error = CatalogError.Offline,
                    cachedFallback = cached.toOfflineDetail(cachedEpisodes),
                    cachedAtMillis = cached.updatedAt
                )
            } else {
                CatalogResult.Failure(CatalogError.Offline)
            }
        }

        return try {
            val detail: MediaDetail = when (source) {
                CatalogSourceId.TVMAZE -> {
                    val dto = executeWithBoundedRetry { tvMazeApi.getShowDetail(externalId) }
                    with(CatalogMappers) { dto.toMediaDetail() }
                }
                CatalogSourceId.ITUNES -> {
                    val response = executeWithBoundedRetry {
                        itunesApi.lookupMovie(trackId = externalId, country = region.uppercase())
                    }
                    val movieDto = response.results.firstOrNull { it.trackId == externalId }
                        ?: response.results.firstOrNull()
                        ?: throw IllegalStateException("Movie not found in Apple iTunes catalog")
                    val mapped = with(CatalogMappers) { movieDto.toMediaDetail() }
                        ?: throw IllegalStateException("Invalid movie payload")
                    // Fetch related movies in the same primary genre cleanly (best-effort)
                    val related = mapped.genres.firstOrNull()?.let { genre ->
                        runCatching {
                            itunesApi.searchMovies(term = genre, country = region.uppercase(), limit = 12)
                                .results
                                .mapNotNull { with(CatalogMappers) { it.toMediaSummary() } }
                                .filter { it.externalId != externalId }
                                .take(10)
                        }.getOrDefault(emptyList())
                    }.orEmpty()
                    mapped.copy(similar = related)
                }
                CatalogSourceId.TMDB_LEGACY -> error("Handled above")
            }

            // Persist local metadata & episodes for offline viewing and episode progress.
            dao.upsertCachedMedia(detail.toCachedEntity())
            if (detail.mediaType == MediaType.TV && detail.episodes.isNotEmpty()) {
                dao.upsertCachedEpisodes(
                    detail.episodes.map { ep ->
                        CachedEpisodeEntity(
                            seriesId = detail.externalId,
                            source = detail.source.key,
                            seasonNumber = ep.seasonNumber,
                            episodeNumber = ep.episodeNumber,
                            name = ep.name,
                            overview = ep.overview,
                            airDate = ep.airDate,
                            runtimeMinutes = ep.runtimeMinutes,
                            stillUrl = ep.stillUrl
                        )
                    }
                )
            }
            CatalogResult.Success(detail)
        } catch (t: Throwable) {
            val error = CatalogErrorMapper.map(t, connectivityChecker.isOnline())
            CatalogResult.Failure(
                error = error,
                cachedFallback = cached?.toOfflineDetail(cachedEpisodes),
                cachedAtMillis = cached?.updatedAt
            )
        }
    }

    override suspend fun getPersonDetail(personId: Int, source: CatalogSourceId): CatalogResult<PersonDetail> {
        if (!connectivityChecker.isOnline()) {
            return CatalogResult.Failure(CatalogError.Offline)
        }
        if (source != CatalogSourceId.TVMAZE) {
            return CatalogResult.Failure(CatalogError.Unknown("Person profiles are available for TVmaze cast entries."))
        }
        return try {
            coroutineScope {
                val personDeferred = async { executeWithBoundedRetry { tvMazeApi.getPersonDetail(personId) } }
                val creditsDeferred = async {
                    runCatching { tvMazeApi.getPersonCastCredits(personId) }.getOrDefault(emptyList())
                }
                val person = personDeferred.await()
                val credits = creditsDeferred.await()
                    .mapNotNull { it.embedded?.show }
                    .distinctBy { it.id }
                    .sortedByDescending { it.weight }
                    .map { show ->
                        PersonCredit(
                            externalId = show.id,
                            mediaType = MediaType.TV,
                            source = CatalogSourceId.TVMAZE,
                            title = show.name,
                            posterUrl = show.image?.mediumHttpsUrl(),
                            releaseDate = show.premiered,
                            roleLabel = show.genres.take(2).joinToString(" · "),
                            voteAverage = show.rating?.average
                        )
                    }

                CatalogResult.Success(
                    PersonDetail(
                        externalId = person.id,
                        source = CatalogSourceId.TVMAZE,
                        name = person.name,
                        profileUrl = person.image?.bestHttpsUrl(),
                        birthday = person.birthday,
                        deathday = person.deathday,
                        country = person.country?.name,
                        gender = person.gender,
                        externalWebUrl = person.url,
                        credits = credits
                    )
                )
            }
        } catch (t: Throwable) {
            CatalogResult.Failure(CatalogErrorMapper.map(t, connectivityChecker.isOnline()))
        }
    }

    override suspend fun clearNetworkCache() {
        dao.clearFeedCache()
    }

    private suspend fun fetchItunesPopularMovies(region: String, page: Int): List<MediaSummary> {
        val term = POPULAR_MOVIE_QUERIES[(page - 1).coerceAtLeast(0) % POPULAR_MOVIE_QUERIES.size]
        val response = executeWithBoundedRetry {
            itunesApi.searchMovies(
                term = term,
                country = region.uppercase(),
                limit = 28
            )
        }
        return response.results
            .mapNotNull { with(CatalogMappers) { it.toMediaSummary() } }
            .distinctBy { it.externalId }
            .filter { !it.posterUrl.isNullOrBlank() }
    }

    private suspend fun fetchCachedFeed(
        feedKey: String,
        ttlMillis: Long,
        forceRefresh: Boolean,
        networkFetch: suspend () -> List<MediaSummary>
    ): CatalogResult<List<MediaSummary>> {
        val cachedEntry = dao.getFeedCache(feedKey)
        val cachedList = cachedEntry?.let { parseFeedCache(it.payloadJson) }
        val now = System.currentTimeMillis()

        if (!forceRefresh && cachedEntry != null && cachedList != null && (now - cachedEntry.updatedAt) < ttlMillis) {
            return CatalogResult.Success(
                data = cachedList,
                isFromCache = true,
                cachedAtMillis = cachedEntry.updatedAt
            )
        }

        if (!connectivityChecker.isOnline()) {
            return CatalogResult.Failure(
                error = CatalogError.Offline,
                cachedFallback = cachedList,
                cachedAtMillis = cachedEntry?.updatedAt
            )
        }

        return try {
            val fresh = executeWithBoundedRetry { networkFetch() }
            if (fresh.isNotEmpty()) {
                val payload = CachedFeedPayload(fresh.map { it.toCachedFeedDto() })
                dao.upsertFeedCache(
                    FeedCacheEntity(
                        feedKey = feedKey,
                        payloadJson = feedAdapter.toJson(payload),
                        updatedAt = System.currentTimeMillis()
                    )
                )
            }
            CatalogResult.Success(fresh, isFromCache = false, cachedAtMillis = System.currentTimeMillis())
        } catch (t: Throwable) {
            CatalogResult.Failure(
                error = CatalogErrorMapper.map(t, connectivityChecker.isOnline()),
                cachedFallback = cachedList,
                cachedAtMillis = cachedEntry?.updatedAt
            )
        }
    }

    private suspend fun <T> executeWithBoundedRetry(block: suspend () -> T): T {
        var lastError: Throwable? = null
        repeat(2) { attempt ->
            try {
                return block()
            } catch (t: Throwable) {
                lastError = t
                val mapped = CatalogErrorMapper.map(t, connectivityChecker.isOnline())
                val shouldRetry = attempt == 0 && (mapped is CatalogError.HttpServerError || mapped is CatalogError.TimeoutOrRefused)
                if (!shouldRetry) throw t
                delay(450L)
            }
        }
        throw lastError ?: IllegalStateException("Request failed")
    }

    private fun parseFeedCache(json: String): List<MediaSummary>? {
        return runCatching {
            feedAdapter.fromJson(json)?.items?.map {
                MediaSummary(
                    externalId = it.externalId,
                    mediaType = MediaType.fromApi(it.mediaType),
                    source = CatalogSourceId.fromKey(it.source),
                    title = it.title,
                    overview = it.overview,
                    posterUrl = it.posterUrl,
                    backdropUrl = it.backdropUrl,
                    releaseDate = it.releaseDate,
                    voteAverage = it.voteAverage,
                    voteCount = it.voteCount,
                    genres = it.genres,
                    runtimeMinutes = it.runtimeMinutes
                )
            }
        }.getOrNull()
    }

    private fun interleave(first: List<MediaSummary>, second: List<MediaSummary>): List<MediaSummary> {
        val result = mutableListOf<MediaSummary>()
        val max = maxOf(first.size, second.size)
        for (i in 0 until max) {
            if (i < first.size) result.add(first[i])
            if (i < second.size) result.add(second[i])
        }
        return result.distinctBy { it.key }
    }

    companion object {
        private const val TTL_FEED_MS = 20 * 60 * 1000L
        private const val TTL_SCHEDULE_MS = 15 * 60 * 1000L
        private val POPULAR_MOVIE_QUERIES = listOf(
            "2025",
            "2024",
            "Action",
            "Sci-Fi",
            "Drama",
            "Thriller"
        )
    }
}

fun MediaSummary.toCachedFeedDto(): CachedFeedMediaDto = CachedFeedMediaDto(
    externalId = externalId,
    mediaType = mediaType.apiValue,
    source = source.key,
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

fun MediaSummary.toCachedEntity(): CachedMediaEntity = CachedMediaEntity(
    externalId = externalId,
    mediaType = mediaType.apiValue,
    source = source.key,
    title = title,
    overview = overview,
    posterUrl = posterUrl,
    backdropUrl = backdropUrl,
    releaseDate = releaseDate,
    voteAverage = voteAverage,
    voteCount = voteCount,
    runtimeMinutes = runtimeMinutes,
    genresCsv = genres.joinToString(",")
)

fun MediaDetail.toCachedEntity(): CachedMediaEntity = CachedMediaEntity(
    externalId = externalId,
    mediaType = mediaType.apiValue,
    source = source.key,
    title = title,
    originalTitle = originalTitle,
    overview = overview,
    posterUrl = posterUrl,
    backdropUrl = backdropUrl,
    releaseDate = releaseDate,
    voteAverage = voteAverage,
    voteCount = voteCount,
    runtimeMinutes = runtimeMinutes,
    genresCsv = genres.joinToString(","),
    status = status,
    nextAirDate = nextAirDate,
    numberOfSeasons = numberOfSeasons,
    numberOfEpisodes = numberOfEpisodes
)

fun CachedEpisodeEntity.toDomain(): EpisodeItem = EpisodeItem(
    seasonNumber = seasonNumber,
    episodeNumber = episodeNumber,
    name = name,
    overview = overview,
    airDate = airDate,
    runtimeMinutes = runtimeMinutes,
    stillUrl = stillUrl
)

fun CachedMediaEntity.toOfflineDetail(episodes: List<EpisodeItem> = emptyList()): MediaDetail {
    val type = MediaType.fromApi(mediaType)
    val src = CatalogSourceId.fromKey(source)
    val seasons = episodes.groupBy { it.seasonNumber }.entries
        .sortedBy { it.key }
        .map { (num, eps) ->
            SeasonSummary(
                seasonNumber = num,
                name = if (num == 0) "Specials" else "Season $num",
                episodeCount = eps.size,
                airDate = eps.firstOrNull()?.airDate
            )
        }
    return MediaDetail(
        externalId = externalId,
        mediaType = type,
        source = src,
        title = title,
        originalTitle = originalTitle,
        overview = overview,
        posterUrl = posterUrl,
        backdropUrl = backdropUrl,
        releaseDate = releaseDate,
        voteAverage = voteAverage,
        voteCount = voteCount,
        runtimeMinutes = runtimeMinutes,
        genres = genresCsv.split(",").map { it.trim() }.filter { it.isNotBlank() },
        status = status,
        nextAirDate = nextAirDate,
        numberOfSeasons = numberOfSeasons ?: seasons.size.takeIf { it > 0 },
        numberOfEpisodes = numberOfEpisodes ?: episodes.size.takeIf { it > 0 },
        seasons = seasons,
        episodes = episodes,
        capabilities = MediaCapabilities(
            hasCommunityRating = voteAverage != null,
            hasCast = false,
            hasSeasonsAndEpisodes = type == MediaType.TV && episodes.isNotEmpty(),
            hasTrailers = false,
            isOfflineImportedOnly = src == CatalogSourceId.TMDB_LEGACY
        )
    )
}
