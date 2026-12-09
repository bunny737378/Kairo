package com.example.data.repository

import com.example.data.local.TokenVault
import com.example.data.local.UserPreferencesRepository
import com.example.data.local.db.CachedEpisodeEntity
import com.example.data.local.db.CachedMediaEntity
import com.example.data.local.db.FeedCacheEntity
import com.example.data.local.db.KairoDao
import com.example.data.remote.TmdbApiService
import com.example.data.remote.TmdbErrorMapper
import com.example.data.remote.TmdbMediaItemDto
import com.example.data.remote.TmdbMovieDetailDto
import com.example.data.remote.TmdbPersonDetailDto
import com.example.data.remote.TmdbTvDetailDto
import com.example.domain.model.ApiResult
import com.example.domain.model.CastMember
import com.example.domain.model.EpisodeItem
import com.example.domain.model.GenreItem
import com.example.domain.model.MediaDetail
import com.example.domain.model.MediaSummary
import com.example.domain.model.MediaType
import com.example.domain.model.PersonCredit
import com.example.domain.model.PersonDetail
import com.example.domain.model.SeasonSummary
import com.example.domain.model.TmdbError
import com.example.domain.model.TmdbImageConfig
import com.example.domain.model.VideoItem
import com.example.domain.util.TokenNormalizer
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

enum class FeedSection(val cacheKey: String) {
    TRENDING_ALL("trending_all"),
    TRENDING_MOVIES("trending_movies"),
    TRENDING_SERIES("trending_series"),
    POPULAR_MOVIES("popular_movies"),
    POPULAR_SERIES("popular_series"),
    TOP_RATED_MOVIES("top_rated_movies"),
    TOP_RATED_SERIES("top_rated_series"),
    UPCOMING_MOVIES("upcoming_movies")
}

data class PagedMediaResult(
    val items: List<MediaSummary>,
    val page: Int,
    val totalPages: Int,
    val totalResults: Int
)

class CatalogRepository(
    private val api: TmdbApiService,
    private val tokenVault: TokenVault,
    private val dao: KairoDao,
    private val prefsRepo: UserPreferencesRepository,
    private val moshi: Moshi
) {

    val hasTokenFlow: Flow<Boolean> = tokenVault.hasTokenFlow

    private val summaryListAdapter = moshi.adapter<List<TmdbMediaItemDto>>(
        Types.newParameterizedType(List::class.java, TmdbMediaItemDto::class.java)
    )

    suspend fun hasToken(): Boolean = !tokenVault.readToken().isNullOrBlank()

    /**
     * Validates a candidate TMDB v4 API Read Access Token against TMDB /3/authentication.
     * Only replaces the stored token after a successful authenticated response.
     */
    suspend fun testAndSaveToken(rawInput: String): ApiResult<Unit> {
        val normalized = when (val res = TokenNormalizer.normalizeAndValidate(rawInput)) {
            is TokenNormalizer.ValidationResult.Invalid -> return ApiResult.Error(TmdbError.InvalidInput(res.reason))
            is TokenNormalizer.ValidationResult.Valid -> res.normalizedToken
        }
        return try {
            val check = api.verifyToken("Bearer $normalized")
            if (check.success) {
                tokenVault.saveToken(normalized)
                refreshImageConfigurationIfNeeded(force = true)
                ApiResult.Success(Unit)
            } else {
                ApiResult.Error(TmdbError.Unauthorized)
            }
        } catch (t: Throwable) {
            ApiResult.Error(TmdbErrorMapper.map(t))
        }
    }

    /**
     * Clears the saved TMDB token and network feed cache while preserving all user personal library tables.
     */
    suspend fun removeToken() {
        tokenVault.clearToken()
        dao.clearFeedCache()
    }

    suspend fun refreshImageConfigurationIfNeeded(force: Boolean = false) {
        if (!hasToken()) return
        val prefs = prefsRepo.preferencesFlow.first()
        val age = System.currentTimeMillis() - prefs.imageConfigUpdatedAt
        if (!force && prefs.imageConfigUpdatedAt > 0L && age < CONFIG_TTL_MS) return

        runCatching {
            val dto = TmdbErrorMapper.withBoundedRetry { api.getConfiguration() }
            val images = dto.images ?: return
            val baseUrl = images.secureBaseUrl?.takeIf { it.startsWith("https://") }
                ?: TmdbImageConfig.DEFAULT_IMAGE_BASE_URL
            val config = TmdbImageConfig(
                secureBaseUrl = baseUrl,
                posterSizes = images.posterSizes.ifEmpty { TmdbImageConfig().posterSizes },
                backdropSizes = images.backdropSizes.ifEmpty { TmdbImageConfig().backdropSizes },
                profileSizes = images.profileSizes.ifEmpty { TmdbImageConfig().profileSizes },
                stillSizes = images.stillSizes.ifEmpty { TmdbImageConfig().stillSizes }
            )
            prefsRepo.saveImageConfig(config, System.currentTimeMillis())
        }
    }

    suspend fun getFeedSection(
        section: FeedSection,
        page: Int = 1,
        forceRefresh: Boolean = false
    ): ApiResult<PagedMediaResult> {
        val cacheKey = "${section.cacheKey}_p$page"
        val cached = dao.getFeedCache(cacheKey)
        val now = System.currentTimeMillis()

        if (!hasToken()) {
            return ApiResult.Error(TmdbError.MissingToken)
        }

        if (!forceRefresh && cached != null && (now - cached.updatedAt) < FEED_FRESH_TTL_MS) {
            parseCachedFeed(cached, section)?.let { items ->
                return ApiResult.Success(
                    PagedMediaResult(items = items, page = page, totalPages = page + 1, totalResults = items.size),
                    isStale = false,
                    cachedAtMillis = cached.updatedAt
                )
            }
        }

        val prefs = prefsRepo.preferencesFlow.first()
        val lang = prefs.preferredLanguage
        val region = prefs.preferredRegion

        return try {
            refreshImageConfigurationIfNeeded()
            val response = TmdbErrorMapper.withBoundedRetry {
                when (section) {
                    FeedSection.TRENDING_ALL -> api.getTrending("all", lang, page)
                    FeedSection.TRENDING_MOVIES -> api.getTrending("movie", lang, page)
                    FeedSection.TRENDING_SERIES -> api.getTrending("tv", lang, page)
                    FeedSection.POPULAR_MOVIES -> api.getPopularMovies(lang, region, page)
                    FeedSection.POPULAR_SERIES -> api.getPopularSeries(lang, page)
                    FeedSection.TOP_RATED_MOVIES -> api.getTopRatedMovies(lang, region, page)
                    FeedSection.TOP_RATED_SERIES -> api.getTopRatedSeries(lang, page)
                    FeedSection.UPCOMING_MOVIES -> api.getUpcomingMovies(lang, region, page)
                }
            }
            val inferredType = section.inferredMediaType()
            val filteredDtos = response.results.filter { dto ->
                val resolvedType = inferredType ?: MediaType.fromApi(dto.mediaType)
                resolvedType == MediaType.MOVIE || resolvedType == MediaType.TV
            }
            val summaries = filteredDtos.map { it.toDomainSummary(inferredType) }

            if (page == 1) {
                runCatching {
                    val json = summaryListAdapter.toJson(filteredDtos)
                    dao.upsertFeedCache(FeedCacheEntity(cacheKey, json, now))
                }
            }

            ApiResult.Success(
                PagedMediaResult(
                    items = summaries,
                    page = response.page,
                    totalPages = response.totalPages,
                    totalResults = response.totalResults
                ),
                isStale = false,
                cachedAtMillis = now
            )
        } catch (t: Throwable) {
            val mapped = TmdbErrorMapper.map(t)
            if (cached != null && mapped != TmdbError.Unauthorized) {
                parseCachedFeed(cached, section)?.let { items ->
                    return ApiResult.Success(
                        PagedMediaResult(items = items, page = page, totalPages = page, totalResults = items.size),
                        isStale = true,
                        cachedAtMillis = cached.updatedAt
                    )
                }
            }
            ApiResult.Error(mapped)
        }
    }

    suspend fun search(
        query: String,
        filterType: MediaType?,
        page: Int = 1
    ): ApiResult<PagedMediaResult> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            return ApiResult.Success(PagedMediaResult(emptyList(), 1, 1, 0))
        }
        if (!hasToken()) return ApiResult.Error(TmdbError.MissingToken)

        val prefs = prefsRepo.preferencesFlow.first()
        return try {
            val response = TmdbErrorMapper.withBoundedRetry {
                when (filterType) {
                    null -> api.searchMulti(trimmed, prefs.preferredLanguage, page = page)
                    MediaType.MOVIE -> api.searchMovies(trimmed, prefs.preferredLanguage, prefs.preferredRegion, page = page)
                    MediaType.TV -> api.searchSeries(trimmed, prefs.preferredLanguage, page = page)
                    MediaType.PERSON -> api.searchPeople(trimmed, prefs.preferredLanguage, page = page)
                }
            }
            val items = response.results.map { it.toDomainSummary(filterType) }
            ApiResult.Success(
                PagedMediaResult(
                    items = items,
                    page = response.page,
                    totalPages = response.totalPages,
                    totalResults = response.totalResults
                )
            )
        } catch (t: Throwable) {
            ApiResult.Error(TmdbErrorMapper.map(t))
        }
    }

    suspend fun getGenres(): ApiResult<List<GenreItem>> {
        if (!hasToken()) return ApiResult.Error(TmdbError.MissingToken)
        val prefs = prefsRepo.preferencesFlow.first()
        return try {
            val movieGenres = TmdbErrorMapper.withBoundedRetry { api.getMovieGenres(prefs.preferredLanguage) }
                .genres.map { GenreItem(it.id, it.name, MediaType.MOVIE) }
            val tvGenres = TmdbErrorMapper.withBoundedRetry { api.getTvGenres(prefs.preferredLanguage) }
                .genres.map { GenreItem(it.id, it.name, MediaType.TV) }
            val combined = (movieGenres + tvGenres)
                .distinctBy { it.name.lowercase() }
                .sortedBy { it.name }
            ApiResult.Success(combined)
        } catch (t: Throwable) {
            ApiResult.Error(TmdbErrorMapper.map(t))
        }
    }

    suspend fun discoverByGenre(
        genreId: Int,
        mediaType: MediaType,
        page: Int = 1
    ): ApiResult<PagedMediaResult> {
        if (!hasToken()) return ApiResult.Error(TmdbError.MissingToken)
        val prefs = prefsRepo.preferencesFlow.first()
        return try {
            val response = TmdbErrorMapper.withBoundedRetry {
                if (mediaType == MediaType.TV) {
                    api.discoverTvByGenre(genreId, prefs.preferredLanguage, page = page)
                } else {
                    api.discoverMoviesByGenre(genreId, prefs.preferredLanguage, prefs.preferredRegion, page = page)
                }
            }
            val items = response.results.map { it.toDomainSummary(mediaType) }
            ApiResult.Success(
                PagedMediaResult(items, response.page, response.totalPages, response.totalResults)
            )
        } catch (t: Throwable) {
            ApiResult.Error(TmdbErrorMapper.map(t))
        }
    }

    suspend fun getMediaDetail(tmdbId: Int, mediaType: MediaType): ApiResult<MediaDetail> {
        val localCached = dao.getCachedMedia(tmdbId, mediaType.apiValue)
        if (!hasToken()) {
            return if (localCached != null) {
                ApiResult.Success(localCached.toCachedDetail(), isStale = true, cachedAtMillis = localCached.updatedAt)
            } else {
                ApiResult.Error(TmdbError.MissingToken)
            }
        }
        val prefs = prefsRepo.preferencesFlow.first()
        return try {
            val detail = TmdbErrorMapper.withBoundedRetry {
                if (mediaType == MediaType.MOVIE) {
                    api.getMovieDetail(tmdbId, prefs.preferredLanguage).toDomainDetail()
                } else {
                    api.getTvDetail(tmdbId, prefs.preferredLanguage).toDomainDetail()
                }
            }
            dao.upsertCachedMedia(detail.toCachedEntity())
            ApiResult.Success(detail, isStale = false, cachedAtMillis = System.currentTimeMillis())
        } catch (t: Throwable) {
            val mapped = TmdbErrorMapper.map(t)
            if (localCached != null) {
                ApiResult.Success(localCached.toCachedDetail(), isStale = true, cachedAtMillis = localCached.updatedAt)
            } else {
                ApiResult.Error(mapped)
            }
        }
    }

    suspend fun getSeasonEpisodes(seriesId: Int, seasonNumber: Int): ApiResult<List<EpisodeItem>> {
        val localCached = dao.getCachedEpisodesForSeriesOnce(seriesId)
            .filter { it.seasonNumber == seasonNumber }
            .map { it.toDomain() }

        if (!hasToken()) {
            return if (localCached.isNotEmpty()) {
                ApiResult.Success(localCached, isStale = true)
            } else {
                ApiResult.Error(TmdbError.MissingToken)
            }
        }
        val prefs = prefsRepo.preferencesFlow.first()
        return try {
            val dto = TmdbErrorMapper.withBoundedRetry {
                api.getTvSeason(seriesId, seasonNumber, prefs.preferredLanguage)
            }
            val now = System.currentTimeMillis()
            val episodes = dto.episodes.map { ep ->
                EpisodeItem(
                    seriesId = seriesId,
                    seasonNumber = ep.seasonNumber,
                    episodeNumber = ep.episodeNumber,
                    name = ep.name.ifBlank { "Episode ${ep.episodeNumber}" },
                    overview = ep.overview.orEmpty(),
                    airDate = ep.airDate?.takeIf { it.isNotBlank() },
                    runtimeMinutes = ep.runtime?.takeIf { it > 0 },
                    stillPath = ep.stillPath
                )
            }
            dao.upsertCachedEpisodes(
                episodes.map {
                    CachedEpisodeEntity(
                        seriesId = seriesId,
                        seasonNumber = it.seasonNumber,
                        episodeNumber = it.episodeNumber,
                        name = it.name,
                        overview = it.overview,
                        airDate = it.airDate,
                        runtimeMinutes = it.runtimeMinutes,
                        stillPath = it.stillPath,
                        updatedAt = now
                    )
                }
            )
            ApiResult.Success(episodes, isStale = false, cachedAtMillis = now)
        } catch (t: Throwable) {
            val mapped = TmdbErrorMapper.map(t)
            if (localCached.isNotEmpty()) {
                ApiResult.Success(localCached, isStale = true)
            } else {
                ApiResult.Error(mapped)
            }
        }
    }

    suspend fun getPersonDetail(personId: Int): ApiResult<PersonDetail> {
        if (!hasToken()) return ApiResult.Error(TmdbError.MissingToken)
        val prefs = prefsRepo.preferencesFlow.first()
        return try {
            val dto = TmdbErrorMapper.withBoundedRetry {
                api.getPersonDetail(personId, prefs.preferredLanguage)
            }
            ApiResult.Success(dto.toDomain())
        } catch (t: Throwable) {
            ApiResult.Error(TmdbErrorMapper.map(t))
        }
    }

    private fun parseCachedFeed(entity: FeedCacheEntity, section: FeedSection): List<MediaSummary>? =
        runCatching {
            val dtos = summaryListAdapter.fromJson(entity.payloadJson).orEmpty()
            val inferred = section.inferredMediaType()
            dtos.map { it.toDomainSummary(inferred) }
        }.getOrNull()?.takeIf { it.isNotEmpty() }

    private fun FeedSection.inferredMediaType(): MediaType? = when (this) {
        FeedSection.TRENDING_ALL -> null
        FeedSection.TRENDING_MOVIES,
        FeedSection.POPULAR_MOVIES,
        FeedSection.TOP_RATED_MOVIES,
        FeedSection.UPCOMING_MOVIES -> MediaType.MOVIE
        FeedSection.TRENDING_SERIES,
        FeedSection.POPULAR_SERIES,
        FeedSection.TOP_RATED_SERIES -> MediaType.TV
    }

    companion object {
        private const val FEED_FRESH_TTL_MS = 15 * 60 * 1000L // 15 minutes
        private const val CONFIG_TTL_MS = 3 * 24 * 60 * 60 * 1000L // 3 days
    }
}

private fun TmdbMediaItemDto.toDomainSummary(inferredType: MediaType?): MediaSummary {
    val resolved = inferredType ?: MediaType.fromApi(mediaType)
    val resolvedTitle = when (resolved) {
        MediaType.MOVIE -> title ?: name ?: "Untitled"
        MediaType.TV -> name ?: title ?: "Untitled"
        MediaType.PERSON -> name ?: title ?: "Unknown"
    }
    val knownForText = knownFor?.mapNotNull { it.title ?: it.name }?.take(3)?.joinToString(", ")
    return MediaSummary(
        tmdbId = id,
        mediaType = resolved,
        title = resolvedTitle,
        overview = overview.orEmpty(),
        posterPath = if (resolved == MediaType.PERSON) profilePath else posterPath,
        backdropPath = backdropPath,
        releaseDate = releaseDate ?: firstAirDate,
        voteAverage = voteAverage,
        voteCount = voteCount ?: 0,
        genreIds = genreIds.orEmpty(),
        knownForDepartment = knownForDepartment,
        knownForSummary = knownForText?.takeIf { it.isNotBlank() }
    )
}

private fun TmdbMovieDetailDto.toDomainDetail(): MediaDetail {
    val directors = credits?.crew
        ?.filter { it.job.equals("Director", ignoreCase = true) }
        ?.map { it.name }
        ?.distinct()
        .orEmpty()

    val trailer = pickOfficialTrailer(videos?.results.orEmpty())
    val recs = (recommendations?.results.orEmpty() + similar?.results.orEmpty())
        .distinctBy { it.id }
        .take(12)
        .map { it.toDomainSummary(MediaType.MOVIE) }

    return MediaDetail(
        tmdbId = id,
        mediaType = MediaType.MOVIE,
        title = title.ifBlank { originalTitle ?: "Untitled" },
        originalTitle = originalTitle?.takeIf { !it.equals(title, ignoreCase = true) },
        overview = overview.orEmpty(),
        posterPath = posterPath,
        backdropPath = backdropPath,
        releaseDate = releaseDate?.takeIf { it.isNotBlank() },
        status = status?.takeIf { it.isNotBlank() },
        runtimeMinutes = runtime?.takeIf { it > 0 },
        voteAverage = voteAverage,
        voteCount = voteCount ?: 0,
        genres = genres.map { GenreItem(it.id, it.name, MediaType.MOVIE) },
        cast = credits?.cast?.take(16)?.map { CastMember(it.id, it.name, it.character, it.profilePath) }.orEmpty(),
        creatorsOrDirectors = directors,
        trailer = trailer,
        recommendations = recs
    )
}

private fun TmdbTvDetailDto.toDomainDetail(): MediaDetail {
    val creators = createdBy.map { it.name }.filter { it.isNotBlank() }.distinct()
    val trailer = pickOfficialTrailer(videos?.results.orEmpty())
    val recs = (recommendations?.results.orEmpty() + similar?.results.orEmpty())
        .distinctBy { it.id }
        .take(12)
        .map { it.toDomainSummary(MediaType.TV) }

    return MediaDetail(
        tmdbId = id,
        mediaType = MediaType.TV,
        title = name.ifBlank { originalName ?: "Untitled" },
        originalTitle = originalName?.takeIf { !it.equals(name, ignoreCase = true) },
        overview = overview.orEmpty(),
        posterPath = posterPath,
        backdropPath = backdropPath,
        releaseDate = firstAirDate?.takeIf { it.isNotBlank() },
        status = status?.takeIf { it.isNotBlank() },
        runtimeMinutes = episodeRunTime.firstOrNull { it > 0 },
        voteAverage = voteAverage,
        voteCount = voteCount ?: 0,
        genres = genres.map { GenreItem(it.id, it.name, MediaType.TV) },
        cast = credits?.cast?.take(16)?.map { CastMember(it.id, it.name, it.character, it.profilePath) }.orEmpty(),
        creatorsOrDirectors = creators,
        trailer = trailer,
        recommendations = recs,
        seasons = seasons.map {
            SeasonSummary(
                seasonNumber = it.seasonNumber,
                name = it.name.ifBlank { if (it.seasonNumber == 0) "Specials" else "Season ${it.seasonNumber}" },
                episodeCount = it.episodeCount,
                airDate = it.airDate?.takeIf { d -> d.isNotBlank() },
                posterPath = it.posterPath
            )
        }.sortedBy { if (it.seasonNumber == 0) Int.MAX_VALUE else it.seasonNumber },
        nextEpisodeAirDate = nextEpisodeToAir?.airDate?.takeIf { it.isNotBlank() },
        numberOfSeasons = numberOfSeasons,
        numberOfEpisodes = numberOfEpisodes
    )
}

private fun pickOfficialTrailer(videos: List<com.example.data.remote.TmdbVideoDto>): VideoItem? {
    val mapped = videos.map {
        VideoItem(it.id, it.name, it.key, it.site, it.type, it.official)
    }.filter { it.verifiedExternalUrl != null }

    return mapped.firstOrNull { it.official && it.type.equals("Trailer", ignoreCase = true) }
        ?: mapped.firstOrNull { it.type.equals("Trailer", ignoreCase = true) }
        ?: mapped.firstOrNull { it.official && it.type.equals("Teaser", ignoreCase = true) }
}

private fun TmdbPersonDetailDto.toDomain(): PersonDetail {
    val allCredits = (combinedCredits?.cast.orEmpty() + combinedCredits?.crew.orEmpty())
        .filter { it.mediaType == "movie" || it.mediaType == "tv" }
        .distinctBy { "${it.mediaType}_${it.id}" }
        .map { item ->
            val type = MediaType.fromApi(item.mediaType)
            PersonCredit(
                tmdbId = item.id,
                mediaType = type,
                title = (if (type == MediaType.MOVIE) item.title else item.name) ?: item.title ?: item.name ?: "Untitled",
                role = item.character?.takeIf { it.isNotBlank() } ?: item.job?.takeIf { it.isNotBlank() },
                posterPath = item.posterPath,
                releaseDate = item.releaseDate ?: item.firstAirDate,
                voteAverage = item.voteAverage,
                voteCount = item.voteCount ?: 0
            )
        }
        .sortedByDescending { it.releaseDate ?: "" }

    return PersonDetail(
        id = id,
        name = name.ifBlank { "Unknown" },
        biography = biography?.takeIf { it.isNotBlank() },
        birthday = birthday?.takeIf { it.isNotBlank() },
        placeOfBirth = placeOfBirth?.takeIf { it.isNotBlank() },
        knownForDepartment = knownForDepartment?.takeIf { it.isNotBlank() },
        profilePath = profilePath,
        movieCredits = allCredits.filter { it.mediaType == MediaType.MOVIE },
        tvCredits = allCredits.filter { it.mediaType == MediaType.TV }
    )
}

fun MediaDetail.toCachedEntity(): CachedMediaEntity = CachedMediaEntity(
    tmdbId = tmdbId,
    mediaType = mediaType.apiValue,
    title = title,
    originalTitle = originalTitle,
    overview = overview,
    posterPath = posterPath,
    backdropPath = backdropPath,
    releaseDate = releaseDate,
    voteAverage = voteAverage,
    voteCount = voteCount,
    runtimeMinutes = runtimeMinutes,
    genresCsv = genres.joinToString(",") { it.name },
    status = status,
    nextAirDate = nextEpisodeAirDate,
    numberOfSeasons = numberOfSeasons,
    numberOfEpisodes = numberOfEpisodes,
    updatedAt = System.currentTimeMillis()
)

fun MediaSummary.toCachedEntity(): CachedMediaEntity = CachedMediaEntity(
    tmdbId = tmdbId,
    mediaType = mediaType.apiValue,
    title = title,
    overview = overview,
    posterPath = posterPath,
    backdropPath = backdropPath,
    releaseDate = releaseDate,
    voteAverage = voteAverage,
    voteCount = voteCount,
    updatedAt = System.currentTimeMillis()
)

fun CachedMediaEntity.toCachedDetail(): MediaDetail = MediaDetail(
    tmdbId = tmdbId,
    mediaType = MediaType.fromApi(mediaType),
    title = title,
    originalTitle = originalTitle,
    overview = overview,
    posterPath = posterPath,
    backdropPath = backdropPath,
    releaseDate = releaseDate,
    status = status,
    runtimeMinutes = runtimeMinutes,
    voteAverage = voteAverage,
    voteCount = voteCount,
    genres = genresCsv.split(",").filter { it.isNotBlank() }.mapIndexed { idx, name ->
        GenreItem(idx, name, MediaType.fromApi(mediaType))
    },
    nextEpisodeAirDate = nextAirDate,
    numberOfSeasons = numberOfSeasons,
    numberOfEpisodes = numberOfEpisodes,
    isFromCache = true,
    cachedAtMillis = updatedAt
)

fun CachedEpisodeEntity.toDomain(): EpisodeItem = EpisodeItem(
    seriesId = seriesId,
    seasonNumber = seasonNumber,
    episodeNumber = episodeNumber,
    name = name,
    overview = overview,
    airDate = airDate,
    runtimeMinutes = runtimeMinutes,
    stillPath = stillPath
)
