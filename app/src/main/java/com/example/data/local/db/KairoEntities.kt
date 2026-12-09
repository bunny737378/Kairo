package com.example.data.local.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "cached_media",
    primaryKeys = ["tmdbId", "mediaType"]
)
data class CachedMediaEntity(
    val tmdbId: Int,
    val mediaType: String, // "movie" or "tv"
    val title: String,
    val originalTitle: String? = null,
    val overview: String = "",
    val posterPath: String? = null,
    val backdropPath: String? = null,
    val releaseDate: String? = null,
    val voteAverage: Double? = null,
    val voteCount: Int = 0,
    val runtimeMinutes: Int? = null,
    val genresCsv: String = "", // "Action,Sci-Fi"
    val status: String? = null,
    val nextAirDate: String? = null,
    val numberOfSeasons: Int? = null,
    val numberOfEpisodes: Int? = null,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "watchlist",
    primaryKeys = ["tmdbId", "mediaType"]
)
data class WatchlistEntity(
    val tmdbId: Int,
    val mediaType: String,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "watch_events",
    indices = [Index(value = ["tmdbId", "mediaType"])]
)
data class WatchEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val tmdbId: Int,
    val mediaType: String,
    val watchedAt: Long? = System.currentTimeMillis(), // null means unknown watch date
    val note: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "user_ratings",
    primaryKeys = ["tmdbId", "mediaType"]
)
data class UserRatingEntity(
    val tmdbId: Int,
    val mediaType: String,
    val rating: Float, // 0.5f..5.0f in 0.5 increments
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
    primaryKeys = ["listId", "tmdbId", "mediaType"],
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
    val tmdbId: Int,
    val mediaType: String,
    val position: Int = 0,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "followed_series")
data class FollowedSeriesEntity(
    @PrimaryKey val tmdbId: Int,
    val followedAt: Long = System.currentTimeMillis(),
    val includeSpecials: Boolean = false,
    val lastCheckedAt: Long = 0L
)

@Entity(
    tableName = "watched_episodes",
    primaryKeys = ["seriesId", "seasonNumber", "episodeNumber"],
    indices = [Index("seriesId")]
)
data class WatchedEpisodeEntity(
    val seriesId: Int,
    val seasonNumber: Int,
    val episodeNumber: Int,
    val watchedAt: Long = System.currentTimeMillis(),
    val runtimeMinutes: Int? = null
)

@Entity(
    tableName = "cached_episodes",
    primaryKeys = ["seriesId", "seasonNumber", "episodeNumber"],
    indices = [Index("seriesId")]
)
data class CachedEpisodeEntity(
    val seriesId: Int,
    val seasonNumber: Int,
    val episodeNumber: Int,
    val name: String,
    val overview: String = "",
    val airDate: String? = null,
    val runtimeMinutes: Int? = null,
    val stillPath: String? = null,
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
