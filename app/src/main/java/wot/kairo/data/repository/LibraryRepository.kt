package wot.kairo.data.repository

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import wot.kairo.data.local.db.CachedMediaEntity
import wot.kairo.data.local.db.CustomListEntity
import wot.kairo.data.local.db.CustomListItemEntity
import wot.kairo.data.local.db.FollowedSeriesEntity
import wot.kairo.data.local.db.KairoDao
import wot.kairo.data.local.db.RecentSearchEntity
import wot.kairo.data.local.db.UserRatingEntity
import wot.kairo.data.local.db.WatchEventEntity
import wot.kairo.data.local.db.WatchedEpisodeEntity
import wot.kairo.data.local.db.WatchlistEntity
import wot.kairo.domain.model.CalendarEvent
import wot.kairo.domain.model.CatalogSourceId
import wot.kairo.domain.model.ContinueWatchingItem
import wot.kairo.domain.model.EpisodeItem
import wot.kairo.domain.model.MediaDetail
import wot.kairo.domain.model.MediaKey
import wot.kairo.domain.model.MediaSummary
import wot.kairo.domain.model.MediaType
import wot.kairo.domain.model.ViewingInsights
import wot.kairo.domain.util.EpisodeProgressCalculator
import java.time.LocalDate
import java.time.format.DateTimeParseException

data class WatchlistDisplayItem(
    val externalId: Int,
    val mediaType: MediaType,
    val source: CatalogSourceId,
    val title: String,
    val posterUrl: String?,
    val backdropUrl: String?,
    val releaseDate: String?,
    val genres: List<String>,
    val voteAverage: Double?,
    val voteCount: Int,
    val addedAt: Long
) {
    val key: MediaKey get() = MediaKey(externalId, mediaType, source)
    val year: String? get() = releaseDate?.takeIf { it.length >= 4 }?.substring(0, 4)
}

data class WatchEventDisplayItem(
    val id: Long,
    val externalId: Int,
    val mediaType: MediaType,
    val source: CatalogSourceId,
    val title: String,
    val posterUrl: String?,
    val watchedAt: Long?,
    val note: String?,
    val createdAt: Long
)

data class CustomListSummary(
    val id: Long,
    val name: String,
    val description: String,
    val itemCount: Int,
    val coverPosters: List<String>,
    val updatedAt: Long
)

data class CustomListItemDisplay(
    val listId: Long,
    val externalId: Int,
    val mediaType: MediaType,
    val source: CatalogSourceId,
    val title: String,
    val posterUrl: String?,
    val releaseDate: String?,
    val position: Int,
    val addedAt: Long
)

data class ProfileStats(
    val watchedCount: Int,
    val savedCount: Int,
    val estimatedHours: Int,
    val hasUnknownRuntimes: Boolean
)

class LibraryRepository(private val dao: KairoDao) {

    private val cachedMediaMapFlow: Flow<Map<MediaKey, CachedMediaEntity>> =
        dao.observeAllCachedMedia().map { list ->
            list.associateBy {
                MediaKey(it.externalId, MediaType.fromApi(it.mediaType), CatalogSourceId.fromKey(it.source))
            }
        }

    val watchlistKeysFlow: Flow<Set<MediaKey>> =
        dao.observeWatchlist().map { list ->
            list.map {
                MediaKey(it.externalId, MediaType.fromApi(it.mediaType), CatalogSourceId.fromKey(it.source))
            }.toSet()
        }

    val watchlistDisplayFlow: Flow<List<WatchlistDisplayItem>> = combine(
        dao.observeWatchlist(),
        cachedMediaMapFlow
    ) { entries, mediaMap ->
        entries.map { entry ->
            val type = MediaType.fromApi(entry.mediaType)
            val src = CatalogSourceId.fromKey(entry.source)
            val cached = mediaMap[MediaKey(entry.externalId, type, src)]
            WatchlistDisplayItem(
                externalId = entry.externalId,
                mediaType = type,
                source = src,
                title = cached?.title ?: "Title #${entry.externalId}",
                posterUrl = cached?.posterUrl,
                backdropUrl = cached?.backdropUrl,
                releaseDate = cached?.releaseDate,
                genres = cached?.genresCsv?.split(",")?.filter { it.isNotBlank() }.orEmpty(),
                voteAverage = cached?.voteAverage,
                voteCount = cached?.voteCount ?: 0,
                addedAt = entry.addedAt
            )
        }
    }

    val watchHistoryFlow: Flow<List<WatchEventDisplayItem>> = combine(
        dao.observeWatchEvents(),
        cachedMediaMapFlow
    ) { events, mediaMap ->
        events.map { event ->
            val type = MediaType.fromApi(event.mediaType)
            val src = CatalogSourceId.fromKey(event.source)
            val cached = mediaMap[MediaKey(event.externalId, type, src)]
            WatchEventDisplayItem(
                id = event.id,
                externalId = event.externalId,
                mediaType = type,
                source = src,
                title = cached?.title ?: "Title #${event.externalId}",
                posterUrl = cached?.posterUrl,
                watchedAt = event.watchedAt,
                note = event.note,
                createdAt = event.createdAt
            )
        }
    }

    val customListSummariesFlow: Flow<List<CustomListSummary>> = combine(
        dao.observeCustomLists(),
        dao.observeAllCustomListItems(),
        cachedMediaMapFlow
    ) { lists, items, mediaMap ->
        val itemsByList = items.groupBy { it.listId }
        lists.map { list ->
            val listItems = itemsByList[list.id].orEmpty()
            val posters = listItems.mapNotNull { item ->
                mediaMap[MediaKey(
                    item.externalId,
                    MediaType.fromApi(item.mediaType),
                    CatalogSourceId.fromKey(item.source)
                )]?.posterUrl
            }.take(4)
            CustomListSummary(
                id = list.id,
                name = list.name,
                description = list.description,
                itemCount = listItems.size,
                coverPosters = posters,
                updatedAt = list.updatedAt
            )
        }
    }

    fun observeListItems(listId: Long): Flow<List<CustomListItemDisplay>> = combine(
        dao.observeListItems(listId),
        cachedMediaMapFlow
    ) { items, mediaMap ->
        items.map { item ->
            val type = MediaType.fromApi(item.mediaType)
            val src = CatalogSourceId.fromKey(item.source)
            val cached = mediaMap[MediaKey(item.externalId, type, src)]
            CustomListItemDisplay(
                listId = item.listId,
                externalId = item.externalId,
                mediaType = type,
                source = src,
                title = cached?.title ?: "Title #${item.externalId}",
                posterUrl = cached?.posterUrl,
                releaseDate = cached?.releaseDate,
                position = item.position,
                addedAt = item.addedAt
            )
        }
    }

    fun observeCustomList(listId: Long): Flow<CustomListEntity?> = dao.observeCustomList(listId)

    fun observeIsInWatchlist(key: MediaKey): Flow<Boolean> =
        dao.observeIsInWatchlist(key.externalId, key.mediaType.apiValue, key.source.key)

    fun observeRating(key: MediaKey): Flow<Float?> =
        dao.observeRating(key.externalId, key.mediaType.apiValue, key.source.key).map { it?.rating }

    fun observeWatchEventsForMedia(key: MediaKey): Flow<List<WatchEventEntity>> =
        dao.observeWatchEventsForMedia(key.externalId, key.mediaType.apiValue, key.source.key)

    fun observeIsFollowingSeries(seriesId: Int, source: CatalogSourceId): Flow<Boolean> =
        dao.observeIsFollowingSeries(seriesId, source.key)

    fun observeWatchedEpisodesForSeries(seriesId: Int, source: CatalogSourceId): Flow<Set<Pair<Int, Int>>> =
        dao.observeWatchedEpisodesForSeries(seriesId, source.key).map { list ->
            list.map { it.seasonNumber to it.episodeNumber }.toSet()
        }

    val recentSearchesFlow: Flow<List<String>> =
        dao.observeRecentSearches().map { list -> list.map { it.query } }

    fun observeContinueWatching(includeSpecialsDefault: Boolean): Flow<List<ContinueWatchingItem>> = combine(
        dao.observeFollowedSeries(),
        dao.observeAllCachedEpisodes(),
        dao.observeAllWatchedEpisodes(),
        cachedMediaMapFlow
    ) { followed, cachedEpisodes, watchedEpisodes, mediaMap ->
        val today = LocalDate.now()
        val episodesBySeries = cachedEpisodes.groupBy { it.seriesId to it.source }
        val watchedBySeries = watchedEpisodes.groupBy { it.seriesId to it.source }
            .mapValues { (_, list) -> list.map { it.seasonNumber to it.episodeNumber }.toSet() }

        followed.mapNotNull { series ->
            val composite = series.externalId to series.source
            val episodes = episodesBySeries[composite].orEmpty().map { it.toDomain() }
            if (episodes.isEmpty()) return@mapNotNull null
            val watchedKeys = watchedBySeries[composite].orEmpty()
            val progress = EpisodeProgressCalculator.calculate(
                episodes = episodes,
                watchedKeys = watchedKeys,
                includeSpecials = series.includeSpecials || includeSpecialsDefault,
                today = today
            )
            val next = progress.nextUnwatchedAired ?: return@mapNotNull null
            val src = CatalogSourceId.fromKey(series.source)
            val media = mediaMap[MediaKey(series.externalId, MediaType.TV, src)]
            ContinueWatchingItem(
                seriesId = series.externalId,
                source = src,
                title = media?.title ?: "Series #${series.externalId}",
                posterUrl = media?.posterUrl,
                backdropUrl = media?.backdropUrl,
                nextSeasonNumber = next.seasonNumber,
                nextEpisodeNumber = next.episodeNumber,
                nextEpisodeName = next.name,
                nextEpisodeRuntime = next.runtimeMinutes ?: media?.runtimeMinutes,
                watchedAiredCount = progress.watchedAiredCount,
                totalAiredCount = progress.totalAiredCount
            )
        }
    }

    val calendarEventsFlow: Flow<List<CalendarEvent>> = combine(
        dao.observeWatchlist(),
        dao.observeFollowedSeries(),
        dao.observeAllCachedEpisodes(),
        cachedMediaMapFlow
    ) { watchlist, followed, cachedEpisodes, mediaMap ->
        val events = mutableListOf<CalendarEvent>()
        val today = LocalDate.now()
        val cutoffPast = today.minusDays(30)

        watchlist.forEach { item ->
            val type = MediaType.fromApi(item.mediaType)
            val src = CatalogSourceId.fromKey(item.source)
            val media = mediaMap[MediaKey(item.externalId, type, src)] ?: return@forEach
            val rawDate = if (type == MediaType.TV) media.nextAirDate ?: media.releaseDate else media.releaseDate
            val parsed = parseIsoDate(rawDate)
            if (parsed == null || !parsed.isBefore(cutoffPast)) {
                events.add(
                    CalendarEvent(
                        externalId = item.externalId,
                        mediaType = type,
                        source = src,
                        title = media.title,
                        subtitle = if (type == MediaType.MOVIE) "Saved film" else "Saved series",
                        posterUrl = media.posterUrl,
                        date = parsed,
                        rawDateString = rawDate
                    )
                )
            }
        }

        val followedKeys = followed.map { it.externalId to it.source }.toSet()
        val episodesBySeries = cachedEpisodes.filter { (it.seriesId to it.source) in followedKeys }
            .groupBy { it.seriesId to it.source }

        followed.forEach { series ->
            val src = CatalogSourceId.fromKey(series.source)
            val media = mediaMap[MediaKey(series.externalId, MediaType.TV, src)]
            val seriesEpisodes = episodesBySeries[series.externalId to series.source].orEmpty()
            var addedEpisodeEvent = false
            seriesEpisodes.forEach { ep ->
                val parsed = parseIsoDate(ep.airDate)
                if (parsed != null && !parsed.isBefore(cutoffPast)) {
                    addedEpisodeEvent = true
                    events.add(
                        CalendarEvent(
                            externalId = series.externalId,
                            mediaType = MediaType.TV,
                            source = src,
                            title = media?.title ?: "Series #${series.externalId}",
                            subtitle = String.format(
                                java.util.Locale.US,
                                "S%02d · E%02d — %s",
                                ep.seasonNumber,
                                ep.episodeNumber,
                                ep.name
                            ),
                            posterUrl = media?.posterUrl,
                            date = parsed,
                            rawDateString = ep.airDate,
                            isEpisode = true,
                            seasonNumber = ep.seasonNumber,
                            episodeNumber = ep.episodeNumber
                        )
                    )
                }
            }
            if (!addedEpisodeEvent && media != null) {
                val parsedNext = parseIsoDate(media.nextAirDate)
                events.add(
                    CalendarEvent(
                        externalId = series.externalId,
                        mediaType = MediaType.TV,
                        source = src,
                        title = media.title,
                        subtitle = if (parsedNext != null) "Next episode air date" else "Followed series (date TBD)",
                        posterUrl = media.posterUrl,
                        date = parsedNext,
                        rawDateString = media.nextAirDate,
                        isEpisode = true
                    )
                )
            }
        }

        events.distinctBy { "${it.source}_${it.mediaType}_${it.externalId}_${it.seasonNumber}_${it.episodeNumber}_${it.rawDateString}" }
            .sortedWith(compareBy<CalendarEvent> { it.date == null }.thenBy { it.date })
    }

    val viewingInsightsFlow: Flow<ViewingInsights> = combine(
        dao.observeWatchEvents(),
        dao.observeAllWatchedEpisodes(),
        dao.observeWatchlist(),
        dao.observeAllRatings(),
        cachedMediaMapFlow
    ) { events, watchedEpisodes, watchlist, ratings, mediaMap ->
        var totalMinutes = 0L
        var unknownRuntimeCount = 0
        val genreCounts = mutableMapOf<String, Int>()

        val distinctMovies = events
            .filter { it.mediaType == MediaType.MOVIE.apiValue }
            .map { it.source to it.externalId }
            .toSet()

        events.forEach { event ->
            val key = MediaKey(event.externalId, MediaType.fromApi(event.mediaType), CatalogSourceId.fromKey(event.source))
            val media = mediaMap[key]
            val runtime = media?.runtimeMinutes
            if (event.mediaType == MediaType.MOVIE.apiValue) {
                if (runtime != null && runtime > 0) totalMinutes += runtime.toLong() else unknownRuntimeCount++
            }
            media?.genresCsv?.split(",")?.map { it.trim() }?.filter { it.isNotBlank() }?.forEach { genre ->
                genreCounts[genre] = (genreCounts[genre] ?: 0) + 1
            }
        }

        watchedEpisodes.forEach { ep ->
            val media = mediaMap[MediaKey(ep.seriesId, MediaType.TV, CatalogSourceId.fromKey(ep.source))]
            val runtime = ep.runtimeMinutes ?: media?.runtimeMinutes
            if (runtime != null && runtime > 0) totalMinutes += runtime.toLong() else unknownRuntimeCount++
        }

        watchedEpisodes.map { it.seriesId to it.source }.toSet().forEach { (seriesId, src) ->
            val media = mediaMap[MediaKey(seriesId, MediaType.TV, CatalogSourceId.fromKey(src))]
            media?.genresCsv?.split(",")?.map { it.trim() }?.filter { it.isNotBlank() }?.forEach { genre ->
                genreCounts[genre] = (genreCounts[genre] ?: 0) + 1
            }
        }

        val ratingDist = ratings.groupingBy { it.rating }.eachCount().toSortedMap()
        val avgRating = if (ratings.isNotEmpty()) ratings.map { it.rating }.average().toFloat() else null

        ViewingInsights(
            totalMoviesWatched = distinctMovies.size,
            totalWatchEvents = events.size,
            totalEpisodesWatched = watchedEpisodes.size,
            watchlistCount = watchlist.size,
            estimatedMinutes = totalMinutes,
            itemsWithUnknownRuntime = unknownRuntimeCount,
            topGenres = genreCounts.entries.sortedByDescending { it.value }.take(6).map { it.key to it.value },
            ratingDistribution = ratingDist,
            averagePersonalRating = avgRating
        )
    }

    val profileStatsFlow: Flow<ProfileStats> = viewingInsightsFlow.map { insights ->
        ProfileStats(
            watchedCount = insights.totalMoviesWatched + insights.totalEpisodesWatched,
            savedCount = insights.watchlistCount,
            estimatedHours = insights.estimatedHours,
            hasUnknownRuntimes = insights.itemsWithUnknownRuntime > 0
        )
    }

    // --- Mutations ---

    suspend fun cacheSummary(summary: MediaSummary) {
        val existing = dao.getCachedMedia(summary.externalId, summary.mediaType.apiValue, summary.source.key)
        if (existing == null) {
            dao.upsertCachedMedia(summary.toCachedEntity())
        } else {
            dao.upsertCachedMedia(
                existing.copy(
                    title = summary.title.ifBlank { existing.title },
                    posterUrl = summary.posterUrl ?: existing.posterUrl,
                    backdropUrl = summary.backdropUrl ?: existing.backdropUrl,
                    releaseDate = summary.releaseDate ?: existing.releaseDate,
                    overview = summary.overview.ifBlank { existing.overview },
                    voteAverage = summary.voteAverage ?: existing.voteAverage,
                    voteCount = if (summary.voteCount > 0) summary.voteCount else existing.voteCount,
                    runtimeMinutes = summary.runtimeMinutes ?: existing.runtimeMinutes
                )
            )
        }
    }

    suspend fun cacheDetail(detail: MediaDetail) {
        dao.upsertCachedMedia(detail.toCachedEntity())
    }

    suspend fun toggleWatchlist(summary: MediaSummary): Boolean {
        cacheSummary(summary)
        val existing = dao.getWatchlistOnce().any {
            it.externalId == summary.externalId &&
                it.mediaType == summary.mediaType.apiValue &&
                it.source == summary.source.key
        }
        return if (existing) {
            dao.deleteFromWatchlist(summary.externalId, summary.mediaType.apiValue, summary.source.key)
            false
        } else {
            dao.insertWatchlist(WatchlistEntity(summary.externalId, summary.mediaType.apiValue, summary.source.key))
            true
        }
    }

    suspend fun addToWatchlist(key: MediaKey, summary: MediaSummary? = null) {
        summary?.let { cacheSummary(it) }
        dao.insertWatchlist(WatchlistEntity(key.externalId, key.mediaType.apiValue, key.source.key))
    }

    suspend fun removeFromWatchlist(key: MediaKey) {
        dao.deleteFromWatchlist(key.externalId, key.mediaType.apiValue, key.source.key)
    }

    suspend fun logWatchEvent(
        key: MediaKey,
        watchedAt: Long?,
        note: String?,
        summary: MediaSummary? = null
    ): Long {
        summary?.let { cacheSummary(it) }
        return dao.insertWatchEvent(
            WatchEventEntity(
                externalId = key.externalId,
                mediaType = key.mediaType.apiValue,
                source = key.source.key,
                watchedAt = watchedAt,
                note = note?.trim()?.takeIf { it.isNotEmpty() }
            )
        )
    }

    suspend fun updateWatchEvent(event: WatchEventEntity) = dao.updateWatchEvent(event)

    suspend fun deleteWatchEvent(eventId: Long) = dao.deleteWatchEvent(eventId)

    suspend fun setRating(key: MediaKey, rating: Float?, summary: MediaSummary? = null) {
        summary?.let { cacheSummary(it) }
        if (rating == null || rating <= 0f) {
            dao.deleteRating(key.externalId, key.mediaType.apiValue, key.source.key)
        } else {
            val snapped = (Math.round(rating * 2f) / 2f).coerceIn(0.5f, 5.0f)
            dao.upsertRating(UserRatingEntity(key.externalId, key.mediaType.apiValue, key.source.key, snapped))
        }
    }

    suspend fun createCustomList(name: String, description: String = ""): Long {
        val clean = name.trim().take(60)
        require(clean.isNotEmpty()) { "List name cannot be empty" }
        val now = System.currentTimeMillis()
        return dao.insertCustomList(CustomListEntity(name = clean, description = description.trim(), createdAt = now, updatedAt = now))
    }

    suspend fun renameCustomList(listId: Long, name: String, description: String = "") {
        val clean = name.trim().take(60)
        if (clean.isNotEmpty()) {
            dao.updateCustomList(listId, clean, description.trim(), System.currentTimeMillis())
        }
    }

    suspend fun deleteCustomList(listId: Long) = dao.deleteCustomList(listId)

    suspend fun addToCustomList(listId: Long, summary: MediaSummary) {
        cacheSummary(summary)
        val pos = dao.nextListItemPosition(listId)
        dao.insertListItem(
            CustomListItemEntity(
                listId = listId,
                externalId = summary.externalId,
                mediaType = summary.mediaType.apiValue,
                source = summary.source.key,
                position = pos
            )
        )
    }

    suspend fun removeFromCustomList(listId: Long, key: MediaKey) {
        dao.deleteListItem(listId, key.externalId, key.mediaType.apiValue, key.source.key)
    }

    suspend fun reorderCustomListItems(listId: Long, ordered: List<MediaKey>) {
        dao.updateListItemPositions(listId, ordered.map { Triple(it.externalId, it.mediaType.apiValue, it.source.key) })
    }

    suspend fun toggleFollowSeries(seriesId: Int, source: CatalogSourceId, summary: MediaSummary? = null): Boolean {
        summary?.let { cacheSummary(it) }
        val currentlyFollowing = dao.getFollowedSeriesOnce().any {
            it.externalId == seriesId && it.source == source.key
        }
        return if (currentlyFollowing) {
            dao.deleteFollowedSeries(seriesId, source.key)
            false
        } else {
            dao.upsertFollowedSeries(FollowedSeriesEntity(externalId = seriesId, source = source.key))
            true
        }
    }

    suspend fun setEpisodeWatched(
        seriesId: Int,
        source: CatalogSourceId,
        seasonNumber: Int,
        episodeNumber: Int,
        watched: Boolean,
        runtimeMinutes: Int? = null
    ) {
        if (watched) {
            dao.insertWatchedEpisode(
                WatchedEpisodeEntity(
                    seriesId = seriesId,
                    source = source.key,
                    seasonNumber = seasonNumber,
                    episodeNumber = episodeNumber,
                    runtimeMinutes = runtimeMinutes
                )
            )
        } else {
            dao.deleteWatchedEpisode(seriesId, source.key, seasonNumber, episodeNumber)
        }
    }

    suspend fun markSeasonWatched(seriesId: Int, source: CatalogSourceId, episodes: List<EpisodeItem>, watched: Boolean) {
        if (episodes.isEmpty()) return
        val seasonNumber = episodes.first().seasonNumber
        if (watched) {
            val now = System.currentTimeMillis()
            dao.insertWatchedEpisodes(
                episodes.map {
                    WatchedEpisodeEntity(
                        seriesId = seriesId,
                        source = source.key,
                        seasonNumber = it.seasonNumber,
                        episodeNumber = it.episodeNumber,
                        watchedAt = now,
                        runtimeMinutes = it.runtimeMinutes
                    )
                }
            )
        } else {
            dao.deleteWatchedSeason(seriesId, source.key, seasonNumber)
        }
    }

    suspend fun markAllAiredEpisodesWatched(seriesId: Int, source: CatalogSourceId, episodes: List<EpisodeItem>) {
        val aired = episodes.filter { EpisodeProgressCalculator.isEpisodeAired(it) }
        val now = System.currentTimeMillis()
        dao.insertWatchedEpisodes(
            aired.map {
                WatchedEpisodeEntity(
                    seriesId = seriesId,
                    source = source.key,
                    seasonNumber = it.seasonNumber,
                    episodeNumber = it.episodeNumber,
                    watchedAt = now,
                    runtimeMinutes = it.runtimeMinutes
                )
            }
        )
    }

    suspend fun clearAllWatchedEpisodesForSeries(seriesId: Int, source: CatalogSourceId) {
        dao.deleteAllWatchedForSeries(seriesId, source.key)
    }

    suspend fun recordRecentSearch(query: String) {
        val clean = query.trim()
        if (clean.isNotEmpty()) {
            dao.upsertRecentSearch(RecentSearchEntity(clean, System.currentTimeMillis()))
        }
    }

    suspend fun deleteRecentSearch(query: String) = dao.deleteRecentSearch(query)

    suspend fun clearRecentSearches() = dao.clearRecentSearches()

    suspend fun clearPersonalLibrary() = dao.clearPersonalLibrary()

    private fun parseIsoDate(raw: String?): LocalDate? =
        raw?.takeIf { it.isNotBlank() }?.let {
            try {
                LocalDate.parse(it)
            } catch (_: DateTimeParseException) {
                null
            }
        }
}
