package wot.kairo.data.repository

import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import wot.kairo.data.local.db.CachedMediaEntity
import wot.kairo.data.local.db.CustomListEntity
import wot.kairo.data.local.db.CustomListItemEntity
import wot.kairo.data.local.db.FollowedSeriesEntity
import wot.kairo.data.local.db.KairoDao
import wot.kairo.data.local.db.UserRatingEntity
import wot.kairo.data.local.db.WatchEventEntity
import wot.kairo.data.local.db.WatchedEpisodeEntity
import wot.kairo.data.local.db.WatchlistEntity
import wot.kairo.domain.model.CatalogSourceId

/**
 * Versioned JSON backup payload.
 * - Schema v2 (current): includes explicit `source` ("tvmaze", "itunes", "tmdb") and `externalId`
 *   (with `tmdbId` kept for backward compatibility when importing schema v1 backups from `app.kairo.tracker`).
 * - Schema v1 (legacy): entries without an explicit `source` default safely to `"tmdb"` so old
 *   TMDB IDs are preserved cleanly without colliding with TVmaze/iTunes numeric IDs.
 */
@JsonClass(generateAdapter = true)
data class KairoBackupPayload(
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
        const val LEGACY_SCHEMA_VERSION = 1
        const val CURRENT_SCHEMA_VERSION = 2
    }
}

@JsonClass(generateAdapter = true)
data class BackupMediaItem(
    val externalId: Int? = null,
    val tmdbId: Int? = null,
    val mediaType: String,
    val source: String? = null,
    val title: String,
    val posterUrl: String? = null,
    val posterPath: String? = null,
    val backdropUrl: String? = null,
    val backdropPath: String? = null,
    val releaseDate: String? = null,
    val runtimeMinutes: Int? = null,
    val genresCsv: String = ""
) {
    fun resolvedId(): Int = externalId ?: tmdbId ?: 0
    fun resolvedSource(): String = source?.takeIf { it.isNotBlank() } ?: CatalogSourceId.TMDB_LEGACY.key
    fun resolvedPosterUrl(): String? = posterUrl ?: posterPath?.takeIf { it.startsWith("https://") }
    fun resolvedBackdropUrl(): String? = backdropUrl ?: backdropPath?.takeIf { it.startsWith("https://") }
}

@JsonClass(generateAdapter = true)
data class BackupWatchlistItem(
    val externalId: Int? = null,
    val tmdbId: Int? = null,
    val mediaType: String,
    val source: String? = null,
    val addedAt: Long
) {
    fun resolvedId(): Int = externalId ?: tmdbId ?: 0
    fun resolvedSource(): String = source?.takeIf { it.isNotBlank() } ?: CatalogSourceId.TMDB_LEGACY.key
}

@JsonClass(generateAdapter = true)
data class BackupWatchEvent(
    val externalId: Int? = null,
    val tmdbId: Int? = null,
    val mediaType: String,
    val source: String? = null,
    val watchedAt: Long? = null,
    val note: String? = null,
    val createdAt: Long
) {
    fun resolvedId(): Int = externalId ?: tmdbId ?: 0
    fun resolvedSource(): String = source?.takeIf { it.isNotBlank() } ?: CatalogSourceId.TMDB_LEGACY.key
}

@JsonClass(generateAdapter = true)
data class BackupRating(
    val externalId: Int? = null,
    val tmdbId: Int? = null,
    val mediaType: String,
    val source: String? = null,
    val rating: Float,
    val updatedAt: Long
) {
    fun resolvedId(): Int = externalId ?: tmdbId ?: 0
    fun resolvedSource(): String = source?.takeIf { it.isNotBlank() } ?: CatalogSourceId.TMDB_LEGACY.key
}

@JsonClass(generateAdapter = true)
data class BackupCustomList(
    val name: String,
    val description: String = "",
    val createdAt: Long,
    val items: List<BackupCustomListItem> = emptyList()
)

@JsonClass(generateAdapter = true)
data class BackupCustomListItem(
    val externalId: Int? = null,
    val tmdbId: Int? = null,
    val mediaType: String,
    val source: String? = null,
    val position: Int,
    val addedAt: Long
) {
    fun resolvedId(): Int = externalId ?: tmdbId ?: 0
    fun resolvedSource(): String = source?.takeIf { it.isNotBlank() } ?: CatalogSourceId.TMDB_LEGACY.key
}

@JsonClass(generateAdapter = true)
data class BackupFollowedSeries(
    val externalId: Int? = null,
    val tmdbId: Int? = null,
    val source: String? = null,
    val followedAt: Long,
    val includeSpecials: Boolean = false
) {
    fun resolvedId(): Int = externalId ?: tmdbId ?: 0
    fun resolvedSource(): String = source?.takeIf { it.isNotBlank() } ?: CatalogSourceId.TMDB_LEGACY.key
}

@JsonClass(generateAdapter = true)
data class BackupWatchedEpisode(
    val seriesId: Int,
    val source: String? = null,
    val seasonNumber: Int,
    val episodeNumber: Int,
    val watchedAt: Long,
    val runtimeMinutes: Int? = null
) {
    fun resolvedSource(): String = source?.takeIf { it.isNotBlank() } ?: CatalogSourceId.TMDB_LEGACY.key
}

enum class ImportMode { MERGE, REPLACE }

sealed class BackupValidationResult {
    data class Valid(val backup: KairoBackupPayload) : BackupValidationResult()
    data class Invalid(val reason: String) : BackupValidationResult()
}

class KairoBackupManager(
    private val dao: KairoDao,
    moshi: Moshi
) {
    private val adapter = moshi.adapter(KairoBackupPayload::class.java).indent("  ")

    suspend fun exportToJson(): String {
        val media = dao.getAllCachedMediaOnce().map {
            BackupMediaItem(
                externalId = it.externalId,
                mediaType = it.mediaType,
                source = it.source,
                title = it.title,
                posterUrl = it.posterUrl,
                backdropUrl = it.backdropUrl,
                releaseDate = it.releaseDate,
                runtimeMinutes = it.runtimeMinutes,
                genresCsv = it.genresCsv
            )
        }
        val watchlist = dao.getWatchlistOnce().map {
            BackupWatchlistItem(
                externalId = it.externalId,
                mediaType = it.mediaType,
                source = it.source,
                addedAt = it.addedAt
            )
        }
        val watchEvents = dao.getWatchEventsOnce().map {
            BackupWatchEvent(
                externalId = it.externalId,
                mediaType = it.mediaType,
                source = it.source,
                watchedAt = it.watchedAt,
                note = it.note,
                createdAt = it.createdAt
            )
        }
        val ratings = dao.getAllRatingsOnce().map {
            BackupRating(
                externalId = it.externalId,
                mediaType = it.mediaType,
                source = it.source,
                rating = it.rating,
                updatedAt = it.updatedAt
            )
        }
        val itemsByList = dao.getAllCustomListItemsOnce().groupBy { it.listId }
        val customLists = dao.getCustomListsOnce().map { list ->
            BackupCustomList(
                name = list.name,
                description = list.description,
                createdAt = list.createdAt,
                items = itemsByList[list.id].orEmpty().map { item ->
                    BackupCustomListItem(
                        externalId = item.externalId,
                        mediaType = item.mediaType,
                        source = item.source,
                        position = item.position,
                        addedAt = item.addedAt
                    )
                }
            )
        }
        val followed = dao.getFollowedSeriesOnce().map {
            BackupFollowedSeries(
                externalId = it.externalId,
                source = it.source,
                followedAt = it.followedAt,
                includeSpecials = it.includeSpecials
            )
        }
        val watchedEpisodes = dao.getAllWatchedEpisodesOnce().map {
            BackupWatchedEpisode(
                seriesId = it.seriesId,
                source = it.source,
                seasonNumber = it.seasonNumber,
                episodeNumber = it.episodeNumber,
                watchedAt = it.watchedAt,
                runtimeMinutes = it.runtimeMinutes
            )
        }

        val payload = KairoBackupPayload(
            schemaVersion = KairoBackupPayload.CURRENT_SCHEMA_VERSION,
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

        val supportedVersions = setOf(
            KairoBackupPayload.LEGACY_SCHEMA_VERSION,
            KairoBackupPayload.CURRENT_SCHEMA_VERSION
        )
        if (parsed.schemaVersion !in supportedVersions) {
            return BackupValidationResult.Invalid("Unsupported Kairo backup schema version (${parsed.schemaVersion}).")
        }
        if (parsed.appName != "Kairo") {
            return BackupValidationResult.Invalid("This JSON file is not a valid Kairo backup.")
        }
        val validTypes = setOf("movie", "tv")
        if (parsed.watchlist.any { it.resolvedId() <= 0 || it.mediaType !in validTypes }) {
            return BackupValidationResult.Invalid("Backup contains invalid watchlist entries.")
        }
        if (parsed.watchEvents.any { it.resolvedId() <= 0 || it.mediaType !in validTypes }) {
            return BackupValidationResult.Invalid("Backup contains invalid watch history entries.")
        }
        if (parsed.ratings.any { it.resolvedId() <= 0 || it.mediaType !in validTypes || it.rating < 0.5f || it.rating > 5.0f }) {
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

    suspend fun importValidated(backup: KairoBackupPayload, mode: ImportMode) {
        val validTypes = setOf("movie", "tv")
        val cachedMedia = backup.mediaMetadata
            .filter { it.resolvedId() > 0 && it.mediaType in validTypes }
            .map {
                val id = it.resolvedId()
                CachedMediaEntity(
                    externalId = id,
                    mediaType = it.mediaType,
                    source = it.resolvedSource(),
                    title = it.title.ifBlank { "Title #$id" },
                    posterUrl = it.resolvedPosterUrl(),
                    backdropUrl = it.resolvedBackdropUrl(),
                    releaseDate = it.releaseDate,
                    runtimeMinutes = it.runtimeMinutes,
                    genresCsv = it.genresCsv
                )
            }
        val watchlist = backup.watchlist.map {
            WatchlistEntity(it.resolvedId(), it.mediaType, it.resolvedSource(), it.addedAt)
        }
        val watchEvents = backup.watchEvents.map {
            WatchEventEntity(
                externalId = it.resolvedId(),
                mediaType = it.mediaType,
                source = it.resolvedSource(),
                watchedAt = it.watchedAt,
                note = it.note?.take(1000),
                createdAt = it.createdAt
            )
        }
        val ratings = backup.ratings.map {
            UserRatingEntity(it.resolvedId(), it.mediaType, it.resolvedSource(), it.rating, it.updatedAt)
        }
        val lists = backup.customLists.map { list ->
            val entity = CustomListEntity(
                name = list.name.trim().take(60),
                description = list.description.trim().take(300),
                createdAt = list.createdAt,
                updatedAt = System.currentTimeMillis()
            )
            val items = list.items
                .filter { it.resolvedId() > 0 && it.mediaType in validTypes }
                .map { item ->
                    CustomListItemEntity(
                        listId = 0L,
                        externalId = item.resolvedId(),
                        mediaType = item.mediaType,
                        source = item.resolvedSource(),
                        position = item.position,
                        addedAt = item.addedAt
                    )
                }
            entity to items
        }
        val followed = backup.followedSeries
            .filter { it.resolvedId() > 0 }
            .map {
                FollowedSeriesEntity(it.resolvedId(), it.resolvedSource(), it.followedAt, it.includeSpecials)
            }
        val watchedEpisodes = backup.watchedEpisodes.map {
            WatchedEpisodeEntity(
                seriesId = it.seriesId,
                source = it.resolvedSource(),
                seasonNumber = it.seasonNumber,
                episodeNumber = it.episodeNumber,
                watchedAt = it.watchedAt,
                runtimeMinutes = it.runtimeMinutes
            )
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
        private const val MAX_BACKUP_CHARS = 10 * 1024 * 1024
    }
}
