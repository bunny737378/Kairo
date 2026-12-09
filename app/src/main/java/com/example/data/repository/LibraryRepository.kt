package com.example.data.repository

import com.example.data.local.db.CachedMediaEntity
import com.example.data.local.db.CustomListEntity
import com.example.data.local.db.CustomListItemEntity
import com.example.data.local.db.FollowedSeriesEntity
import com.example.data.local.db.KairoDao
import com.example.data.local.db.RecentSearchEntity
import com.example.data.local.db.UserRatingEntity
import com.example.data.local.db.WatchEventEntity
import com.example.data.local.db.WatchedEpisodeEntity
import com.example.data.local.db.WatchlistEntity
import com.example.domain.model.CalendarEvent
import com.example.domain.model.ContinueWatchingItem
import com.example.domain.model.EpisodeItem
import com.example.domain.model.MediaDetail
import com.example.domain.model.MediaKey
import com.example.domain.model.MediaSummary
import com.example.domain.model.MediaType
import com.example.domain.model.ViewingInsights
import com.example.domain.util.EpisodeProgressCalculator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.time.format.DateTimeParseException

data class WatchlistDisplayItem(
    val tmdbId: Int,
    val mediaType: MediaType,
    val title: String,
    val posterPath: String?,
    val backdropPath: String?,
    val releaseDate: String?,
    val genres: List<String>,
    val voteAverage: Double?,
    val voteCount: Int,
    val addedAt: Long
) {
    val year: String? get() = releaseDate?.takeIf { it.length >= 4 }?.substring(0, 4)
}

data class WatchEventDisplayItem(
    val id: Long,
    val tmdbId: Int,
    val mediaType: MediaType,
    val title: String,
    val posterPath: String?,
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
    val tmdbId: Int,
    val mediaType: MediaType,
    val title: String,
    val posterPath: String?,
    val releaseDate: String?,
    val position: Int,
    val addedAt: Long
)

data class ProfileStats(
    val watchedCount: Int,
    val watchlistCount: Int,
    val estimatedHours: Int,
    val hasUnknownRuntimes: Boolean
)

class LibraryRepository(private val dao: KairoDao) {

    private val cachedMediaMapFlow: Flow<Map<MediaKey, CachedMediaEntity>> =
        dao.observeAllCachedMedia().map { list ->
            list.associateBy { MediaKey(it.tmdbId, MediaType.fromApi(it.mediaType)) }
        }

    val watchlistKeysFlow: Flow<Set<MediaKey>> =
        dao.observeWatchlist().map { list ->
            list.map { MediaKey(it.tmdbId, MediaType.fromApi(it.mediaType)) }.toSet()
        }

    val watchlistDisplayFlow: Flow<List<WatchlistDisplayItem>> = combine(
        dao.observeWatchlist(),
        cachedMediaMapFlow
    ) { entries, mediaMap ->
        entries.map { entry ->
            val type = MediaType.fromApi(entry.mediaType)
            val cached = mediaMap[MediaKey(entry.tmdbId, type)]
            WatchlistDisplayItem(
                tmdbId = entry.tmdbId,
                mediaType = type,
                title = cached?.title ?: "Title #${entry.tmdbId}",
                posterPath = cached?.posterPath,
                backdropPath = cached?.backdropPath,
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
            val cached = mediaMap[MediaKey(event.tmdbId, type)]
            WatchEventDisplayItem(
                id = event.id,
                tmdbId = event.tmdbId,
                mediaType = type,
                title = cached?.title ?: "Title #${event.tmdbId}",
                posterPath = cached?.posterPath,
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
                mediaMap[MediaKey(item.tmdbId, MediaType.fromApi(item.mediaType))]?.posterPath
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
            val cached = mediaMap[MediaKey(item.tmdbId, type)]
            CustomListItemDisplay(
                listId = item.listId,
                tmdbId = item.tmdbId,
                mediaType = type,
                title = cached?.title ?: "Title #${item.tmdbId}",
                posterPath = cached?.posterPath,
                releaseDate = cached?.releaseDate,
                position = item.position,
                addedAt = item.addedAt
            )
        }
    }

    fun observeCustomList(listId: Long): Flow<CustomListEntity?> = dao.observeCustomList(listId)

    fun observeIsInWatchlist(tmdbId: Int, mediaType: MediaType): Flow<Boolean> =
        dao.observeIsInWatchlist(tmdbId, mediaType.apiValue)

    fun observeRating(tmdbId: Int, mediaType: MediaType): Flow<Float?> =
        dao.observeRating(tmdbId, mediaType.apiValue).map { it?.rating }

    fun observeWatchEventsForMedia(tmdbId: Int, mediaType: MediaType): Flow<List<WatchEventEntity>> =
        dao.observeWatchEventsForMedia(tmdbId, mediaType.apiValue)

    fun observeIsFollowingSeries(seriesId: Int): Flow<Boolean> =
        dao.observeIsFollowingSeries(seriesId)

    fun observeWatchedEpisodesForSeries(seriesId: Int): Flow<Set<Pair<Int, Int>>> =
        dao.observeWatchedEpisodesForSeries(seriesId).map { list ->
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
        val episodesBySeries = cachedEpisodes.groupBy { it.seriesId }
        val watchedBySeries = watchedEpisodes.groupBy { it.seriesId }
            .mapValues { (_, list) -> list.map { it.seasonNumber to it.episodeNumber }.toSet() }

        followed.mapNotNull { series ->
            val episodes = episodesBySeries[series.tmdbId].orEmpty().map { it.toDomain() }
            if (episodes.isEmpty()) return@mapNotNull null
            val watchedKeys = watchedBySeries[series.tmdbId].orEmpty()
            val progress = EpisodeProgressCalculator.calculate(
                episodes = episodes,
                watchedKeys = watchedKeys,
                includeSpecials = series.includeSpecials || includeSpecialsDefault,
                today = today
            )
            val next = progress.nextUnwatchedAired ?: return@mapNotNull null
            val media = mediaMap[MediaKey(series.tmdbId, MediaType.TV)]
            ContinueWatchingItem(
                seriesId = series.tmdbId,
                title = media?.title ?: "Series #${series.tmdbId}",
                posterPath = media?.posterPath,
                backdropPath = media?.backdropPath,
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

        // Saved watchlist movies & series release dates
        watchlist.forEach { item ->
            val type = MediaType.fromApi(item.mediaType)
            val media = mediaMap[MediaKey(item.tmdbId, type)] ?: return@forEach
            val rawDate = if (type == MediaType.TV) media.nextAirDate ?: media.releaseDate else media.releaseDate
            val parsed = parseIsoDate(rawDate)
            if (parsed == null || !parsed.isBefore(cutoffPast)) {
                events.add(
                    CalendarEvent(
                        tmdbId = item.tmdbId,
                        mediaType = type,
                        title = media.title,
                        subtitle = if (type == MediaType.MOVIE) "Saved movie release" else "Saved series",
                        posterPath = media.posterPath,
                        date = parsed,
                        rawDateString = rawDate
                    )
                )
            }
        }

        // Followed series known episode air dates
        val followedIds = followed.map { it.tmdbId }.toSet()
        val episodesBySeries = cachedEpisodes.filter { it.seriesId in followedIds }.groupBy { it.seriesId }

        followed.forEach { series ->
            val media = mediaMap[MediaKey(series.tmdbId, MediaType.TV)]
            val seriesEpisodes = episodesBySeries[series.tmdbId].orEmpty()
            var addedEpisodeEvent = false
            seriesEpisodes.forEach { ep ->
                val parsed = parseIsoDate(ep.airDate)
                if (parsed != null && !parsed.isBefore(cutoffPast)) {
                    addedEpisodeEvent = true
                    events.add(
                        CalendarEvent(
                            tmdbId = series.tmdbId,
                            mediaType = MediaType.TV,
                            title = media?.title ?: "Series #${series.tmdbId}",
                            subtitle = String.format(
                                java.util.Locale.US,
                                "S%02d · E%02d — %s",
                                ep.seasonNumber,
                                ep.episodeNumber,
                                ep.name
                            ),
                            posterPath = media?.posterPath,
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
                if (parsedNext != null && !parsedNext.isBefore(cutoffPast)) {
                    events.add(
                        CalendarEvent(
                            tmdbId = series.tmdbId,
                            mediaType = MediaType.TV,
                            title = media.title,
                            subtitle = "Next episode air date",
                            posterPath = media.posterPath,
                            date = parsedNext,
                            rawDateString = media.nextAirDate,
                            isEpisode = true
                        )
                    )
                } else if (media.nextAirDate == null) {
                    events.add(
                        CalendarEvent(
                            tmdbId = series.tmdbId,
                            mediaType = MediaType.TV,
                            title = media.title,
                            subtitle = "Followed series (date unknown)",
                            posterPath = media.posterPath,
                            date = null,
                            rawDateString = null,
                            isEpisode = true
                        )
                    )
                }
            }
        }

        events.distinctBy { "${it.mediaType}_${it.tmdbId}_${it.seasonNumber}_${it.episodeNumber}_${it.rawDateString}" }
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
            .map { it.tmdbId }
            .toSet()

        events.forEach { event ->
            val media = mediaMap[MediaKey(event.tmdbId, MediaType.fromApi(event.mediaType))]
            val runtime = media?.runtimeMinutes
            if (event.mediaType == MediaType.MOVIE.apiValue) {
                if (runtime != null && runtime > 0) {
                    totalMinutes += runtime.toLong()
                } else {
                    unknownRuntimeCount++
                }
            }
            media?.genresCsv?.split(",")?.map { it.trim() }?.filter { it.isNotBlank() }?.forEach { genre ->
                genreCounts[genre] = (genreCounts[genre] ?: 0) + 1
            }
        }

        watchedEpisodes.forEach { ep ->
            val media = mediaMap[MediaKey(ep.seriesId, MediaType.TV)]
            val runtime = ep.runtimeMinutes ?: media?.runtimeMinutes
            if (runtime != null && runtime > 0) {
                totalMinutes += runtime.toLong()
            } else {
                unknownRuntimeCount++
            }
        }

        // Also include genres from watched series (counted per unique series watched via episodes)
        watchedEpisodes.map { it.seriesId }.toSet().forEach { seriesId ->
            val media = mediaMap[MediaKey(seriesId, MediaType.TV)]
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
            watchlistCount = insights.watchlistCount,
            estimatedHours = insights.estimatedHours,
            hasUnknownRuntimes = insights.itemsWithUnknownRuntime > 0
        )
    }

    // --- Mutations ---

    suspend fun cacheSummary(summary: MediaSummary) {
        val existing = dao.getCachedMedia(summary.tmdbId, summary.mediaType.apiValue)
        if (existing == null) {
            dao.upsertCachedMedia(summary.toCachedEntity())
        } else {
            dao.upsertCachedMedia(
                existing.copy(
                    title = summary.title.ifBlank { existing.title },
                    posterPath = summary.posterPath ?: existing.posterPath,
                    backdropPath = summary.backdropPath ?: existing.backdropPath,
                    releaseDate = summary.releaseDate ?: existing.releaseDate,
                    overview = summary.overview.ifBlank { existing.overview },
                    voteAverage = summary.voteAverage ?: existing.voteAverage,
                    voteCount = if (summary.voteCount > 0) summary.voteCount else existing.voteCount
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
            it.tmdbId == summary.tmdbId && it.mediaType == summary.mediaType.apiValue
        }
        return if (existing) {
            dao.deleteFromWatchlist(summary.tmdbId, summary.mediaType.apiValue)
            false
        } else {
            dao.insertWatchlist(WatchlistEntity(summary.tmdbId, summary.mediaType.apiValue))
            true
        }
    }

    suspend fun addToWatchlist(tmdbId: Int, mediaType: MediaType, summary: MediaSummary? = null) {
        summary?.let { cacheSummary(it) }
        dao.insertWatchlist(WatchlistEntity(tmdbId, mediaType.apiValue))
    }

    suspend fun removeFromWatchlist(tmdbId: Int, mediaType: MediaType) {
        dao.deleteFromWatchlist(tmdbId, mediaType.apiValue)
    }

    suspend fun logWatchEvent(
        tmdbId: Int,
        mediaType: MediaType,
        watchedAt: Long?,
        note: String?,
        summary: MediaSummary? = null
    ): Long {
        summary?.let { cacheSummary(it) }
        return dao.insertWatchEvent(
            WatchEventEntity(
                tmdbId = tmdbId,
                mediaType = mediaType.apiValue,
                watchedAt = watchedAt,
                note = note?.trim()?.takeIf { it.isNotEmpty() }
            )
        )
    }

    suspend fun updateWatchEvent(event: WatchEventEntity) {
        dao.updateWatchEvent(event)
    }

    suspend fun deleteWatchEvent(eventId: Long) {
        dao.deleteWatchEvent(eventId)
    }

    suspend fun setRating(tmdbId: Int, mediaType: MediaType, rating: Float?, summary: MediaSummary? = null) {
        summary?.let { cacheSummary(it) }
        if (rating == null || rating <= 0f) {
            dao.deleteRating(tmdbId, mediaType.apiValue)
        } else {
            val snapped = (Math.round(rating * 2f) / 2f).coerceIn(0.5f, 5.0f)
            dao.upsertRating(UserRatingEntity(tmdbId, mediaType.apiValue, snapped))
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

    suspend fun deleteCustomList(listId: Long) {
        dao.deleteCustomList(listId)
    }

    suspend fun addToCustomList(listId: Long, summary: MediaSummary) {
        cacheSummary(summary)
        val pos = dao.nextListItemPosition(listId)
        dao.insertListItem(
            CustomListItemEntity(
                listId = listId,
                tmdbId = summary.tmdbId,
                mediaType = summary.mediaType.apiValue,
                position = pos
            )
        )
    }

    suspend fun removeFromCustomList(listId: Long, tmdbId: Int, mediaType: MediaType) {
        dao.deleteListItem(listId, tmdbId, mediaType.apiValue)
    }

    suspend fun reorderCustomListItems(listId: Long, ordered: List<Pair<Int, MediaType>>) {
        dao.updateListItemPositions(listId, ordered.map { it.first to it.second.apiValue })
    }

    suspend fun toggleFollowSeries(seriesId: Int, summary: MediaSummary? = null): Boolean {
        summary?.let { cacheSummary(it) }
        val currentlyFollowing = dao.getFollowedSeriesOnce().any { it.tmdbId == seriesId }
        return if (currentlyFollowing) {
            dao.deleteFollowedSeries(seriesId)
            false
        } else {
            dao.upsertFollowedSeries(FollowedSeriesEntity(tmdbId = seriesId))
            true
        }
    }

    suspend fun setEpisodeWatched(
        seriesId: Int,
        seasonNumber: Int,
        episodeNumber: Int,
        watched: Boolean,
        runtimeMinutes: Int? = null
    ) {
        if (watched) {
            dao.insertWatchedEpisode(
                WatchedEpisodeEntity(
                    seriesId = seriesId,
                    seasonNumber = seasonNumber,
                    episodeNumber = episodeNumber,
                    runtimeMinutes = runtimeMinutes
                )
            )
        } else {
            dao.deleteWatchedEpisode(seriesId, seasonNumber, episodeNumber)
        }
    }

    suspend fun markSeasonWatched(seriesId: Int, episodes: List<EpisodeItem>, watched: Boolean) {
        if (episodes.isEmpty()) return
        val seasonNumber = episodes.first().seasonNumber
        if (watched) {
            val now = System.currentTimeMillis()
            dao.insertWatchedEpisodes(
                episodes.map {
                    WatchedEpisodeEntity(
                        seriesId = seriesId,
                        seasonNumber = it.seasonNumber,
                        episodeNumber = it.episodeNumber,
                        watchedAt = now,
                        runtimeMinutes = it.runtimeMinutes
                    )
                }
            )
        } else {
            dao.deleteWatchedSeason(seriesId, seasonNumber)
        }
    }

    suspend fun markAllAiredEpisodesWatched(seriesId: Int, episodes: List<EpisodeItem>) {
        val aired = episodes.filter { EpisodeProgressCalculator.isEpisodeAired(it) }
        val now = System.currentTimeMillis()
        dao.insertWatchedEpisodes(
            aired.map {
                WatchedEpisodeEntity(
                    seriesId = seriesId,
                    seasonNumber = it.seasonNumber,
                    episodeNumber = it.episodeNumber,
                    watchedAt = now,
                    runtimeMinutes = it.runtimeMinutes
                )
            }
        )
    }

    suspend fun clearAllWatchedEpisodesForSeries(seriesId: Int) {
        dao.deleteAllWatchedForSeries(seriesId)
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
