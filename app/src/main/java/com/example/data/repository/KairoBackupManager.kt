package com.example.data.repository

import com.example.data.local.db.CachedMediaEntity
import com.example.data.local.db.CustomListEntity
import com.example.data.local.db.CustomListItemEntity
import com.example.data.local.db.FollowedSeriesEntity
import com.example.data.local.db.KairoDao
import com.example.data.local.db.UserRatingEntity
import com.example.data.local.db.WatchEventEntity
import com.example.data.local.db.WatchedEpisodeEntity
import com.example.data.local.db.WatchlistEntity
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi

@JsonClass(generateAdapter = true)
data class KairoBackupV1(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val appName: String = "Kairo",
    val exportedAtMillis: Long = System.currentTimeMillis(),
    val mediaMetadata: List<BackupMediaItem> = emptyList(),
    val watchlist: List<BackupWatchlistItem> = emptyList(),
    val watchEvents: List<BackupWatchEvent> = emptyList(),
    val ratings: List<BackupRating> = emptyList(),
    val customLists: List<BackupCustomList> = emptyList(),
    val followedSeries: List<BackupFollowedSeries> = emptyList(),
    val watchedEpisodes: List<BackupWatchedEpisode> = emptyList()
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
    }
}

@JsonClass(generateAdapter = true)
data class BackupMediaItem(
    val tmdbId: Int,
    val mediaType: String,
    val title: String,
    val posterPath: String? = null,
    val backdropPath: String? = null,
    val releaseDate: String? = null,
    val runtimeMinutes: Int? = null,
    val genresCsv: String = ""
)

@JsonClass(generateAdapter = true)
data class BackupWatchlistItem(
    val tmdbId: Int,
    val mediaType: String,
    val addedAt: Long
)

@JsonClass(generateAdapter = true)
data class BackupWatchEvent(
    val tmdbId: Int,
    val mediaType: String,
    val watchedAt: Long? = null,
    val note: String? = null,
    val createdAt: Long
)

@JsonClass(generateAdapter = true)
data class BackupRating(
    val tmdbId: Int,
    val mediaType: String,
    val rating: Float,
    val updatedAt: Long
)

@JsonClass(generateAdapter = true)
data class BackupCustomList(
    val name: String,
    val description: String = "",
    val createdAt: Long,
    val items: List<BackupCustomListItem> = emptyList()
)

@JsonClass(generateAdapter = true)
data class BackupCustomListItem(
    val tmdbId: Int,
    val mediaType: String,
    val position: Int,
    val addedAt: Long
)

@JsonClass(generateAdapter = true)
data class BackupFollowedSeries(
    val tmdbId: Int,
    val followedAt: Long,
    val includeSpecials: Boolean = false
)

@JsonClass(generateAdapter = true)
data class BackupWatchedEpisode(
    val seriesId: Int,
    val seasonNumber: Int,
    val episodeNumber: Int,
    val watchedAt: Long,
    val runtimeMinutes: Int? = null
)

enum class ImportMode { MERGE, REPLACE }

sealed class BackupValidationResult {
    data class Valid(val backup: KairoBackupV1) : BackupValidationResult()
    data class Invalid(val reason: String) : BackupValidationResult()
}

/**
 * Versioned JSON backup serializer/importer.
 * Explicitly excludes TMDB tokens or any sensitive credentials from all exports.
 */
class KairoBackupManager(
    private val dao: KairoDao,
    moshi: Moshi
) {
    private val adapter = moshi.adapter(KairoBackupV1::class.java).indent("  ")

    suspend fun exportToJson(): String {
        val media = dao.getAllCachedMediaOnce().map {
            BackupMediaItem(
                tmdbId = it.tmdbId,
                mediaType = it.mediaType,
                title = it.title,
                posterPath = it.posterPath,
                backdropPath = it.backdropPath,
                releaseDate = it.releaseDate,
                runtimeMinutes = it.runtimeMinutes,
                genresCsv = it.genresCsv
            )
        }
        val watchlist = dao.getWatchlistOnce().map {
            BackupWatchlistItem(it.tmdbId, it.mediaType, it.addedAt)
        }
        val watchEvents = dao.getWatchEventsOnce().map {
            BackupWatchEvent(it.tmdbId, it.mediaType, it.watchedAt, it.note, it.createdAt)
        }
        val ratings = dao.getAllRatingsOnce().map {
            BackupRating(it.tmdbId, it.mediaType, it.rating, it.updatedAt)
        }
        val itemsByList = dao.getAllCustomListItemsOnce().groupBy { it.listId }
        val customLists = dao.getCustomListsOnce().map { list ->
            BackupCustomList(
                name = list.name,
                description = list.description,
                createdAt = list.createdAt,
                items = itemsByList[list.id].orEmpty().map { item ->
                    BackupCustomListItem(item.tmdbId, item.mediaType, item.position, item.addedAt)
                }
            )
        }
        val followed = dao.getFollowedSeriesOnce().map {
            BackupFollowedSeries(it.tmdbId, it.followedAt, it.includeSpecials)
        }
        val watchedEpisodes = dao.getAllWatchedEpisodesOnce().map {
            BackupWatchedEpisode(it.seriesId, it.seasonNumber, it.episodeNumber, it.watchedAt, it.runtimeMinutes)
        }

        val payload = KairoBackupV1(
            schemaVersion = KairoBackupV1.CURRENT_SCHEMA_VERSION,
            appName = "Kairo",
            exportedAtMillis = System.currentTimeMillis(),
            mediaMetadata = media,
            watchlist = watchlist,
            watchEvents = watchEvents,
            ratings = ratings,
            customLists = customLists,
            followedSeries = followed,
            watchedEpisodes = watchedEpisodes
        )
        return adapter.toJson(payload)
    }

    fun validateJson(rawJson: String): BackupValidationResult {
        if (rawJson.isBlank()) return BackupValidationResult.Invalid("Backup file is empty.")
        if (rawJson.length > MAX_BACKUP_CHARS) {
            return BackupValidationResult.Invalid("Backup file is too large to import safely.")
        }
        val parsed = try {
            adapter.fromJson(rawJson)
        } catch (_: Exception) {
            return BackupValidationResult.Invalid("Could not parse JSON backup file.")
        } ?: return BackupValidationResult.Invalid("Backup file contains no valid data.")

        if (parsed.schemaVersion != KairoBackupV1.CURRENT_SCHEMA_VERSION) {
            return BackupValidationResult.Invalid("Unsupported Kairo backup schema version (${parsed.schemaVersion}).")
        }
        if (parsed.appName != "Kairo") {
            return BackupValidationResult.Invalid("This JSON file is not a valid Kairo backup.")
        }
        val validTypes = setOf("movie", "tv")
        if (parsed.watchlist.any { it.tmdbId <= 0 || it.mediaType !in validTypes }) {
            return BackupValidationResult.Invalid("Backup contains invalid watchlist entries.")
        }
        if (parsed.watchEvents.any { it.tmdbId <= 0 || it.mediaType !in validTypes }) {
            return BackupValidationResult.Invalid("Backup contains invalid watch history entries.")
        }
        if (parsed.ratings.any { it.tmdbId <= 0 || it.mediaType !in validTypes || it.rating < 0.5f || it.rating > 5.0f }) {
            return BackupValidationResult.Invalid("Backup contains invalid rating values.")
        }
        if (parsed.customLists.any { it.name.isBlank() }) {
            return BackupValidationResult.Invalid("Backup contains a custom list with an empty name.")
        }
        if (parsed.watchedEpisodes.any { it.seriesId <= 0 || it.seasonNumber < 0 || it.episodeNumber <= 0 }) {
            return BackupValidationResult.Invalid("Backup contains invalid episode tracking entries.")
        }
        return BackupValidationResult.Valid(parsed)
    }

    suspend fun importValidated(backup: KairoBackupV1, mode: ImportMode) {
        val cachedMedia = backup.mediaMetadata
            .filter { it.tmdbId > 0 && it.mediaType in setOf("movie", "tv") }
            .map {
                CachedMediaEntity(
                    tmdbId = it.tmdbId,
                    mediaType = it.mediaType,
                    title = it.title.ifBlank { "Title #${it.tmdbId}" },
                    posterPath = it.posterPath,
                    backdropPath = it.backdropPath,
                    releaseDate = it.releaseDate,
                    runtimeMinutes = it.runtimeMinutes,
                    genresCsv = it.genresCsv
                )
            }
        val watchlist = backup.watchlist.map { WatchlistEntity(it.tmdbId, it.mediaType, it.addedAt) }
        val watchEvents = backup.watchEvents.map {
            WatchEventEntity(
                tmdbId = it.tmdbId,
                mediaType = it.mediaType,
                watchedAt = it.watchedAt,
                note = it.note?.take(1000),
                createdAt = it.createdAt
            )
        }
        val ratings = backup.ratings.map { UserRatingEntity(it.tmdbId, it.mediaType, it.rating, it.updatedAt) }
        val lists = backup.customLists.map { list ->
            val entity = CustomListEntity(
                name = list.name.trim().take(60),
                description = list.description.trim().take(300),
                createdAt = list.createdAt,
                updatedAt = System.currentTimeMillis()
            )
            val items = list.items
                .filter { it.tmdbId > 0 && it.mediaType in setOf("movie", "tv") }
                .map { item ->
                    CustomListItemEntity(
                        listId = 0L,
                        tmdbId = item.tmdbId,
                        mediaType = item.mediaType,
                        position = item.position,
                        addedAt = item.addedAt
                    )
                }
            entity to items
        }
        val followed = backup.followedSeries.map {
            FollowedSeriesEntity(it.tmdbId, it.followedAt, it.includeSpecials)
        }
        val watchedEpisodes = backup.watchedEpisodes.map {
            WatchedEpisodeEntity(it.seriesId, it.seasonNumber, it.episodeNumber, it.watchedAt, it.runtimeMinutes)
        }

        when (mode) {
            ImportMode.MERGE -> dao.mergeLibraryAtomically(
                cachedMedia, watchlist, watchEvents, ratings, lists, followed, watchedEpisodes
            )
            ImportMode.REPLACE -> dao.replaceLibraryAtomically(
                cachedMedia, watchlist, watchEvents, ratings, lists, followed, watchedEpisodes
            )
        }
    }

    companion object {
        private const val MAX_BACKUP_CHARS = 10 * 1024 * 1024 // 10 MB safety limit
    }
}
