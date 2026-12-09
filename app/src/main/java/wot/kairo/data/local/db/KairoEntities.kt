package wot.kairo.data.local.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "cached_media",
    primaryKeys = ["externalId", "mediaType", "source"]
)
data class CachedMediaEntity(
    val externalId: Int,
    val mediaType: String, // "movie" or "tv"
    val source: String,    // "tvmaze", "itunes", "tmdb"
    val title: String,
    val originalTitle: String? = null,
    val overview: String = "",
    val posterUrl: String? = null,
    val backdropUrl: String? = null,
    val releaseDate: String? = null,
    val voteAverage: Double? = null,
    val voteCount: Int = 0,
    val runtimeMinutes: Int? = null,
    val genresCsv: String = "",
    val status: String? = null,
    val nextAirDate: String? = null,
    val numberOfSeasons: Int? = null,
    val numberOfEpisodes: Int? = null,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "watchlist",
    primaryKeys = ["externalId", "mediaType", "source"]
)
data class WatchlistEntity(
    val externalId: Int,
    val mediaType: String,
    val source: String,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "watch_events",
    indices = [Index(value = ["externalId", "mediaType", "source"])]
)
data class WatchEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val externalId: Int,
    val mediaType: String,
    val source: String,
    val watchedAt: Long? = System.currentTimeMillis(),
    val note: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "user_ratings",
    primaryKeys = ["externalId", "mediaType", "source"]
)
data class UserRatingEntity(
    val externalId: Int,
    val mediaType: String,
    val source: String,
    val rating: Float,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "custom_lists")
data class CustomListEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val description: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "custom_list_items",
    primaryKeys = ["listId", "externalId", "mediaType", "source"],
    foreignKeys = [
        ForeignKey(
            entity = CustomListEntity::class,
            parentColumns = ["id"],
            childColumns = ["listId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("listId")]
)
data class CustomListItemEntity(
    val listId: Long,
    val externalId: Int,
    val mediaType: String,
    val source: String,
    val position: Int = 0,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "followed_series",
    primaryKeys = ["externalId", "source"]
)
data class FollowedSeriesEntity(
    val externalId: Int,
    val source: String,
    val followedAt: Long = System.currentTimeMillis(),
    val includeSpecials: Boolean = false,
    val lastCheckedAt: Long = 0L
)

@Entity(
    tableName = "watched_episodes",
    primaryKeys = ["seriesId", "source", "seasonNumber", "episodeNumber"],
    indices = [Index(value = ["seriesId", "source"])]
)
data class WatchedEpisodeEntity(
    val seriesId: Int,
    val source: String,
    val seasonNumber: Int,
    val episodeNumber: Int,
    val watchedAt: Long = System.currentTimeMillis(),
    val runtimeMinutes: Int? = null
)

@Entity(
    tableName = "cached_episodes",
    primaryKeys = ["seriesId", "source", "seasonNumber", "episodeNumber"],
    indices = [Index(value = ["seriesId", "source"])]
)
data class CachedEpisodeEntity(
    val seriesId: Int,
    val source: String,
    val seasonNumber: Int,
    val episodeNumber: Int,
    val name: String,
    val overview: String = "",
    val airDate: String? = null,
    val runtimeMinutes: Int? = null,
    val stillUrl: String? = null,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "recent_searches")
data class RecentSearchEntity(
    @PrimaryKey val query: String,
    val searchedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "feed_cache")
data class FeedCacheEntity(
    @PrimaryKey val feedKey: String,
    val payloadJson: String,
    val updatedAt: Long = System.currentTimeMillis()
)
