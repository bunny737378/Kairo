package wot.kairo.data.local.db

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface KairoDao {

    // --- Cached media ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCachedMedia(item: CachedMediaEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCachedMediaList(items: List<CachedMediaEntity>)

    @Query("SELECT * FROM cached_media WHERE externalId = :externalId AND mediaType = :mediaType AND source = :source LIMIT 1")
    suspend fun getCachedMedia(externalId: Int, mediaType: String, source: String): CachedMediaEntity?

    @Query("SELECT * FROM cached_media WHERE externalId = :externalId AND mediaType = :mediaType AND source = :source LIMIT 1")
    fun observeCachedMedia(externalId: Int, mediaType: String, source: String): Flow<CachedMediaEntity?>

    @Query("SELECT * FROM cached_media")
    fun observeAllCachedMedia(): Flow<List<CachedMediaEntity>>

    @Query("SELECT * FROM cached_media")
    suspend fun getAllCachedMediaOnce(): List<CachedMediaEntity>

    // --- Watchlist ---
    @Query("SELECT * FROM watchlist ORDER BY addedAt DESC")
    fun observeWatchlist(): Flow<List<WatchlistEntity>>

    @Query("SELECT * FROM watchlist ORDER BY addedAt DESC")
    suspend fun getWatchlistOnce(): List<WatchlistEntity>

    @Query("SELECT EXISTS(SELECT 1 FROM watchlist WHERE externalId = :externalId AND mediaType = :mediaType AND source = :source)")
    fun observeIsInWatchlist(externalId: Int, mediaType: String, source: String): Flow<Boolean>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWatchlist(item: WatchlistEntity)

    @Query("DELETE FROM watchlist WHERE externalId = :externalId AND mediaType = :mediaType AND source = :source")
    suspend fun deleteFromWatchlist(externalId: Int, mediaType: String, source: String)

    // --- Watch Events (History) ---
    @Query("SELECT * FROM watch_events ORDER BY COALESCE(watchedAt, createdAt) DESC")
    fun observeWatchEvents(): Flow<List<WatchEventEntity>>

    @Query("SELECT * FROM watch_events ORDER BY COALESCE(watchedAt, createdAt) DESC")
    suspend fun getWatchEventsOnce(): List<WatchEventEntity>

    @Query("SELECT * FROM watch_events WHERE externalId = :externalId AND mediaType = :mediaType AND source = :source ORDER BY COALESCE(watchedAt, createdAt) DESC")
    fun observeWatchEventsForMedia(externalId: Int, mediaType: String, source: String): Flow<List<WatchEventEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWatchEvent(event: WatchEventEntity): Long

    @Update
    suspend fun updateWatchEvent(event: WatchEventEntity)

    @Query("DELETE FROM watch_events WHERE id = :id")
    suspend fun deleteWatchEvent(id: Long)

    // --- User Ratings ---
    @Query("SELECT * FROM user_ratings")
    fun observeAllRatings(): Flow<List<UserRatingEntity>>

    @Query("SELECT * FROM user_ratings")
    suspend fun getAllRatingsOnce(): List<UserRatingEntity>

    @Query("SELECT * FROM user_ratings WHERE externalId = :externalId AND mediaType = :mediaType AND source = :source LIMIT 1")
    fun observeRating(externalId: Int, mediaType: String, source: String): Flow<UserRatingEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRating(rating: UserRatingEntity)

    @Query("DELETE FROM user_ratings WHERE externalId = :externalId AND mediaType = :mediaType AND source = :source")
    suspend fun deleteRating(externalId: Int, mediaType: String, source: String)

    // --- Custom Lists ---
    @Query("SELECT * FROM custom_lists ORDER BY updatedAt DESC")
    fun observeCustomLists(): Flow<List<CustomListEntity>>

    @Query("SELECT * FROM custom_lists ORDER BY updatedAt DESC")
    suspend fun getCustomListsOnce(): List<CustomListEntity>

    @Query("SELECT * FROM custom_lists WHERE id = :listId LIMIT 1")
    fun observeCustomList(listId: Long): Flow<CustomListEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCustomList(list: CustomListEntity): Long

    @Query("UPDATE custom_lists SET name = :name, description = :description, updatedAt = :updatedAt WHERE id = :listId")
    suspend fun updateCustomList(listId: Long, name: String, description: String, updatedAt: Long)

    @Query("DELETE FROM custom_lists WHERE id = :listId")
    suspend fun deleteCustomList(listId: Long)

    @Query("SELECT * FROM custom_list_items ORDER BY position ASC, addedAt DESC")
    fun observeAllCustomListItems(): Flow<List<CustomListItemEntity>>

    @Query("SELECT * FROM custom_list_items ORDER BY position ASC, addedAt DESC")
    suspend fun getAllCustomListItemsOnce(): List<CustomListItemEntity>

    @Query("SELECT * FROM custom_list_items WHERE listId = :listId ORDER BY position ASC, addedAt DESC")
    fun observeListItems(listId: Long): Flow<List<CustomListItemEntity>>

    @Query("SELECT COALESCE(MAX(position), -1) + 1 FROM custom_list_items WHERE listId = :listId")
    suspend fun nextListItemPosition(listId: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertListItem(item: CustomListItemEntity)

    @Query("DELETE FROM custom_list_items WHERE listId = :listId AND externalId = :externalId AND mediaType = :mediaType AND source = :source")
    suspend fun deleteListItem(listId: Long, externalId: Int, mediaType: String, source: String)

    @Transaction
    suspend fun updateListItemPositions(listId: Long, orderedKeys: List<Triple<Int, String, String>>) {
        orderedKeys.forEachIndexed { index, (externalId, mediaType, source) ->
            updateSingleListItemPosition(listId, externalId, mediaType, source, index)
        }
    }

    @Query("UPDATE custom_list_items SET position = :position WHERE listId = :listId AND externalId = :externalId AND mediaType = :mediaType AND source = :source")
    suspend fun updateSingleListItemPosition(listId: Long, externalId: Int, mediaType: String, source: String, position: Int)

    // --- Followed Series & Episodes ---
    @Query("SELECT * FROM followed_series ORDER BY followedAt DESC")
    fun observeFollowedSeries(): Flow<List<FollowedSeriesEntity>>

    @Query("SELECT * FROM followed_series ORDER BY followedAt DESC")
    suspend fun getFollowedSeriesOnce(): List<FollowedSeriesEntity>

    @Query("SELECT EXISTS(SELECT 1 FROM followed_series WHERE externalId = :seriesId AND source = :source)")
    fun observeIsFollowingSeries(seriesId: Int, source: String): Flow<Boolean>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFollowedSeries(entity: FollowedSeriesEntity)

    @Query("DELETE FROM followed_series WHERE externalId = :seriesId AND source = :source")
    suspend fun deleteFollowedSeries(seriesId: Int, source: String)

    @Query("SELECT * FROM watched_episodes")
    fun observeAllWatchedEpisodes(): Flow<List<WatchedEpisodeEntity>>

    @Query("SELECT * FROM watched_episodes")
    suspend fun getAllWatchedEpisodesOnce(): List<WatchedEpisodeEntity>

    @Query("SELECT * FROM watched_episodes WHERE seriesId = :seriesId AND source = :source")
    fun observeWatchedEpisodesForSeries(seriesId: Int, source: String): Flow<List<WatchedEpisodeEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWatchedEpisode(ep: WatchedEpisodeEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWatchedEpisodes(episodes: List<WatchedEpisodeEntity>)

    @Query("DELETE FROM watched_episodes WHERE seriesId = :seriesId AND source = :source AND seasonNumber = :seasonNumber AND episodeNumber = :episodeNumber")
    suspend fun deleteWatchedEpisode(seriesId: Int, source: String, seasonNumber: Int, episodeNumber: Int)

    @Query("DELETE FROM watched_episodes WHERE seriesId = :seriesId AND source = :source AND seasonNumber = :seasonNumber")
    suspend fun deleteWatchedSeason(seriesId: Int, source: String, seasonNumber: Int)

    @Query("DELETE FROM watched_episodes WHERE seriesId = :seriesId AND source = :source")
    suspend fun deleteAllWatchedForSeries(seriesId: Int, source: String)

    @Query("SELECT * FROM cached_episodes")
    fun observeAllCachedEpisodes(): Flow<List<CachedEpisodeEntity>>

    @Query("SELECT * FROM cached_episodes WHERE seriesId = :seriesId AND source = :source ORDER BY seasonNumber ASC, episodeNumber ASC")
    fun observeCachedEpisodesForSeries(seriesId: Int, source: String): Flow<List<CachedEpisodeEntity>>

    @Query("SELECT * FROM cached_episodes WHERE seriesId = :seriesId AND source = :source ORDER BY seasonNumber ASC, episodeNumber ASC")
    suspend fun getCachedEpisodesForSeriesOnce(seriesId: Int, source: String): List<CachedEpisodeEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCachedEpisodes(episodes: List<CachedEpisodeEntity>)

    // --- Recent Searches ---
    @Query("SELECT * FROM recent_searches ORDER BY searchedAt DESC LIMIT 15")
    fun observeRecentSearches(): Flow<List<RecentSearchEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecentSearch(entity: RecentSearchEntity)

    @Query("DELETE FROM recent_searches WHERE query = :query")
    suspend fun deleteRecentSearch(query: String)

    @Query("DELETE FROM recent_searches")
    suspend fun clearRecentSearches()

    // --- Feed Cache ---
    @Query("SELECT * FROM feed_cache WHERE feedKey = :feedKey LIMIT 1")
    suspend fun getFeedCache(feedKey: String): FeedCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFeedCache(entity: FeedCacheEntity)

    @Query("DELETE FROM feed_cache")
    suspend fun clearFeedCache()

    // --- Atomic Clear Personal Library ---
    @Transaction
    suspend fun clearPersonalLibrary() {
        clearWatchlist()
        clearWatchEvents()
        clearRatings()
        clearCustomLists()
        clearFollowedSeries()
        clearWatchedEpisodes()
        clearRecentSearches()
    }

    @Query("DELETE FROM watchlist")
    suspend fun clearWatchlist()

    @Query("DELETE FROM watch_events")
    suspend fun clearWatchEvents()

    @Query("DELETE FROM user_ratings")
    suspend fun clearRatings()

    @Query("DELETE FROM custom_lists")
    suspend fun clearCustomLists()

    @Query("DELETE FROM followed_series")
    suspend fun clearFollowedSeries()

    @Query("DELETE FROM watched_episodes")
    suspend fun clearWatchedEpisodes()

    @Transaction
    suspend fun replaceLibraryAtomically(
        cachedMedia: List<CachedMediaEntity>,
        watchlist: List<WatchlistEntity>,
        watchEvents: List<WatchEventEntity>,
        ratings: List<UserRatingEntity>,
        lists: List<Pair<CustomListEntity, List<CustomListItemEntity>>>,
        followed: List<FollowedSeriesEntity>,
        watchedEpisodes: List<WatchedEpisodeEntity>
    ) {
        clearPersonalLibrary()
        mergeLibraryAtomically(cachedMedia, watchlist, watchEvents, ratings, lists, followed, watchedEpisodes)
    }

    @Transaction
    suspend fun mergeLibraryAtomically(
        cachedMedia: List<CachedMediaEntity>,
        watchlist: List<WatchlistEntity>,
        watchEvents: List<WatchEventEntity>,
        ratings: List<UserRatingEntity>,
        lists: List<Pair<CustomListEntity, List<CustomListItemEntity>>>,
        followed: List<FollowedSeriesEntity>,
        watchedEpisodes: List<WatchedEpisodeEntity>
    ) {
        if (cachedMedia.isNotEmpty()) upsertCachedMediaList(cachedMedia)
        watchlist.forEach { insertWatchlist(it) }
        watchEvents.forEach { insertWatchEvent(it.copy(id = 0L)) }
        ratings.forEach { upsertRating(it) }
        lists.forEach { (listEntity, items) ->
            val insertedId = insertCustomList(listEntity.copy(id = 0L))
            items.forEachIndexed { idx, item ->
                insertListItem(item.copy(listId = insertedId, position = idx))
            }
        }
        followed.forEach { upsertFollowedSeries(it) }
        if (watchedEpisodes.isNotEmpty()) insertWatchedEpisodes(watchedEpisodes)
    }
}

@Database(
    entities = [
        CachedMediaEntity::class,
        WatchlistEntity::class,
        WatchEventEntity::class,
        UserRatingEntity::class,
        CustomListEntity::class,
        CustomListItemEntity::class,
        FollowedSeriesEntity::class,
        WatchedEpisodeEntity::class,
        CachedEpisodeEntity::class,
        RecentSearchEntity::class,
        FeedCacheEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class KairoDatabase : RoomDatabase() {
    abstract fun kairoDao(): KairoDao
}
