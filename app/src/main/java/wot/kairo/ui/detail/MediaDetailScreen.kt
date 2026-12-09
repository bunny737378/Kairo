package wot.kairo.ui.detail

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.StarHalf
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import wot.kairo.AppContainer
import wot.kairo.data.network.CatalogError
import wot.kairo.data.repository.CatalogResult
import wot.kairo.domain.model.CatalogSourceId
import wot.kairo.domain.model.MediaDetail
import wot.kairo.domain.model.MediaKey
import wot.kairo.domain.model.MediaType
import wot.kairo.domain.util.EpisodeProgressCalculator
import wot.kairo.ui.components.CinemaPosterCard
import wot.kairo.ui.components.KairoGlassIconButton
import wot.kairo.ui.components.KairoGlassSurface
import wot.kairo.ui.components.KairoInlineErrorCard
import wot.kairo.ui.components.RatingBadgePill
import wot.kairo.ui.theme.LocalKairoLiquid
import wot.kairo.ui.theme.SoftFrost
import java.text.DateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MediaDetailScreen(
    externalId: Int,
    mediaType: MediaType,
    source: CatalogSourceId,
    container: AppContainer,
    onBack: () -> Unit,
    onOpenDetail: (Int, MediaType, CatalogSourceId) -> Unit,
    onOpenPerson: (Int, CatalogSourceId) -> Unit,
    onOpenDnsSettings: () -> Unit
) {
    val key = remember(externalId, mediaType, source) { MediaKey(externalId, mediaType, source) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val liquid = LocalKairoLiquid.current

    var isLoading by remember { mutableStateOf(true) }
    var detail by remember { mutableStateOf<MediaDetail?>(null) }
    var error by remember { mutableStateOf<CatalogError?>(null) }
    var reloadNonce by remember { mutableIntStateOf(0) }

    val prefs by container.preferencesRepository.preferencesFlow.collectAsStateWithLifecycle(initialValue = null)
    val isSaved by container.libraryRepository.observeIsInWatchlist(key).collectAsStateWithLifecycle(false)
    val personalRating by container.libraryRepository.observeRating(key).collectAsStateWithLifecycle(null)
    val watchEvents by container.libraryRepository.observeWatchEventsForMedia(key).collectAsStateWithLifecycle(emptyList())
    val customLists by container.libraryRepository.customListSummariesFlow.collectAsStateWithLifecycle(emptyList())
    val isFollowing by container.libraryRepository.observeIsFollowingSeries(externalId, source).collectAsStateWithLifecycle(false)
    val watchedEpisodes by container.libraryRepository.observeWatchedEpisodesForSeries(externalId, source).collectAsStateWithLifecycle(emptySet())

    var selectedSeasonNumber by remember { mutableIntStateOf(1) }
    var showLogWatchDialog by remember { mutableStateOf(false) }
    var showListPicker by remember { mutableStateOf(false) }

    LaunchedEffect(externalId, mediaType, source, reloadNonce) {
        isLoading = detail == null
        error = null
        val region = container.preferencesRepository.preferencesFlow.first().preferredRegion
        when (val res = container.catalogRepository.getMediaDetail(externalId, mediaType, source, region)) {
            is CatalogResult.Success -> {
                detail = res.data
                isLoading = false
                error = null
                res.data.seasons.firstOrNull { it.seasonNumber > 0 }?.let { selectedSeasonNumber = it.seasonNumber }
            }
            is CatalogResult.Failure -> {
                detail = res.cachedFallback ?: detail
                error = res.error
                isLoading = false
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("media_detail_screen")
    ) {
        if (isLoading && detail == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
        } else if (detail == null && error != null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .padding(top = 12.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                    KairoGlassIconButton(
                        onClick = onBack,
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Navigate back"
                    )
                }
                KairoInlineErrorCard(
                    error = error!!,
                    onRetry = { reloadNonce++ },
                    onOpenDnsSettings = onOpenDnsSettings
                )
            }
        } else {
            val media = detail ?: return@Box
            val hideSpoilers = prefs?.hideEpisodeSpoilers ?: true
            val includeSpecials = prefs?.includeSpecialsInProgress ?: false

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 48.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                // Hero Backdrop + Glass Back Button
                item(key = "detail_hero") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(310.dp)
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        val backdrop = media.backdropUrl ?: media.posterUrl
                        if (!backdrop.isNullOrBlank()) {
                            AsyncImage(
                                model = backdrop,
                                contentDescription = "${media.title} backdrop",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        0.0f to liquid.spotlightScrimBase.copy(alpha = 0.25f),
                                        0.55f to liquid.spotlightScrimBase.copy(alpha = 0.6f),
                                        1.0f to MaterialTheme.colorScheme.background
                                    )
                                )
                        )

                        KairoGlassIconButton(
                            onClick = onBack,
                            icon = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Navigate back",
                            modifier = Modifier
                                .statusBarsPadding()
                                .padding(16.dp)
                                .align(Alignment.TopStart)
                                .testTag("detail_back_button")
                        )

                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp)
                        ) {
                            val metaLine = buildList {
                                add(if (media.mediaType == MediaType.MOVIE) "Movie" else "Series")
                                media.year?.let { add(it) }
                                media.runtimeMinutes?.takeIf { it > 0 }?.let { add("${it}m") }
                                media.status?.takeIf { it.isNotBlank() }?.let { add(it) }
                            }.joinToString(" · ")

                            Text(
                                text = metaLine,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = media.title,
                                style = MaterialTheme.typography.headlineLarge,
                                color = SoftFrost,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                media.voteAverage?.takeIf { it > 0.0 }?.let { score ->
                                    RatingBadgePill(score = score)
                                }
                                media.directorOrNetwork?.let { credit ->
                                    Text(
                                        text = credit,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SoftFrost.copy(alpha = 0.85f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                // Offline / Imported Notice if applicable
                if (error != null) {
                    item(key = "detail_offline_banner") {
                        KairoInlineErrorCard(
                            error = error!!,
                            onRetry = { reloadNonce++ },
                            onOpenDnsSettings = onOpenDnsSettings
                        )
                    }
                } else if (media.capabilities.isOfflineImportedOnly) {
                    item(key = "detail_legacy_notice") {
                        KairoGlassSurface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            shape = RoundedCornerShape(20.dp)
                        ) {
                            Text(
                                text = "Imported from a previous Kairo backup. Your saved library entries, watch history, ratings, and notes remain preserved locally.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                }

                // Primary Action Bar: Save / Log Watch / List / Follow or Preview
                item(key = "detail_actions") {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = {
                                    scope.launch { container.libraryRepository.toggleWatchlist(media.toSummary()) }
                                },
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("detail_watchlist_button")
                            ) {
                                Icon(
                                    imageVector = if (isSaved) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(if (isSaved) "Saved" else "Watchlist")
                            }

                            OutlinedButton(
                                onClick = { showLogWatchDialog = true },
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("detail_log_watch_button")
                            ) {
                                Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(if (watchEvents.isEmpty()) "Log watch" else "Watched (${watchEvents.size})")
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = { showListPicker = true },
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Add to list")
                            }

                            if (media.mediaType == MediaType.TV) {
                                OutlinedButton(
                                    onClick = {
                                        scope.launch {
                                            container.libraryRepository.toggleFollowSeries(
                                                seriesId = media.externalId,
                                                source = media.source,
                                                summary = media.toSummary()
                                            )
                                        }
                                    },
                                    shape = RoundedCornerShape(18.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("detail_follow_series_button")
                                ) {
                                    Icon(
                                        imageVector = if (isFollowing) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsNone,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (isFollowing) "Following" else "Follow")
                                }
                            } else if (media.trailers.isNotEmpty()) {
                                val trailer = media.trailers.first()
                                OutlinedButton(
                                    onClick = {
                                        runCatching {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(trailer.url)))
                                        }
                                    },
                                    shape = RoundedCornerShape(18.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Preview")
                                }
                            }
                        }
                    }
                }

                // Personal Rating Control (0.5..5.0 stars)
                item(key = "detail_rating") {
                    KairoGlassSurface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        shape = RoundedCornerShape(22.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Your rating",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (personalRating != null) {
                                    TextButton(onClick = {
                                        scope.launch { container.libraryRepository.setRating(key, null, media.toSummary()) }
                                    }) {
                                        Text("${String.format(Locale.US, "%.1f", personalRating)} / 5 · Clear")
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                for (star in 1..5) {
                                    val ratingVal = personalRating ?: 0f
                                    val icon = when {
                                        ratingVal >= star -> Icons.Rounded.Star
                                        ratingVal >= star - 0.5f -> Icons.AutoMirrored.Rounded.StarHalf
                                        else -> Icons.Outlined.StarOutline
                                    }
                                    IconButton(
                                        onClick = {
                                            val next = if (ratingVal == star.toFloat()) star - 0.5f else star.toFloat()
                                            scope.launch {
                                                container.libraryRepository.setRating(key, next, media.toSummary())
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = icon,
                                            contentDescription = "Rate $star stars",
                                            tint = if (ratingVal >= star - 0.5f) liquid.goldAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(28.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Overview & Genres
                if (media.overview.isNotBlank() || media.genres.isNotEmpty()) {
                    item(key = "detail_overview") {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (media.genres.isNotEmpty()) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    media.genres.forEach { genre ->
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(liquid.segmentFill)
                                                .border(0.5.dp, liquid.glassBorder, RoundedCornerShape(14.dp))
                                                .padding(horizontal = 12.dp, vertical = 6.dp)
                                        ) {
                                            Text(
                                                text = genre,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }
                            }
                            if (media.overview.isNotBlank()) {
                                Text(
                                    text = "Synopsis",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Text(
                                    text = media.overview,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Series Episode Tracking (TVmaze / cached episodes)
                if (media.mediaType == MediaType.TV && media.episodes.isNotEmpty()) {
                    val progress = EpisodeProgressCalculator.calculate(
                        episodes = media.episodes,
                        watchedKeys = watchedEpisodes,
                        includeSpecials = includeSpecials
                    )
                    val availableSeasons = media.episodes.map { it.seasonNumber }.distinct().sorted()
                    val activeSeason = if (selectedSeasonNumber in availableSeasons) selectedSeasonNumber else availableSeasons.first()
                    val seasonEpisodes = media.episodes.filter { it.seasonNumber == activeSeason }

                    item(key = "detail_episodes_header") {
                        KairoGlassSurface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            shape = RoundedCornerShape(22.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Episode progress",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${progress.watchedAiredCount} / ${progress.totalAiredCount} aired",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { progress.fraction },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(3.dp)),
                                    color = MaterialTheme.colorScheme.primary,
                                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = {
                                            scope.launch {
                                                container.libraryRepository.markAllAiredEpisodesWatched(
                                                    media.externalId,
                                                    media.source,
                                                    media.episodes
                                                )
                                            }
                                        }
                                    ) { Text("Mark aired watched") }

                                    if (watchedEpisodes.isNotEmpty()) {
                                        TextButton(
                                            onClick = {
                                                scope.launch {
                                                    container.libraryRepository.clearAllWatchedEpisodesForSeries(
                                                        media.externalId,
                                                        media.source
                                                    )
                                                }
                                            }
                                        ) { Text("Reset") }
                                    }
                                }
                            }
                        }
                    }

                    item(key = "detail_season_selector") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            LazyRow(
                                modifier = Modifier.weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(availableSeasons) { sNum ->
                                    FilterChip(
                                        selected = sNum == activeSeason,
                                        onClick = { selectedSeasonNumber = sNum },
                                        label = { Text(if (sNum == 0) "Specials" else "Season $sNum") }
                                    )
                                }
                            }
                            val allSeasonWatched = seasonEpisodes.isNotEmpty() && seasonEpisodes.all {
                                (it.seasonNumber to it.episodeNumber) in watchedEpisodes
                            }
                            TextButton(onClick = {
                                scope.launch {
                                    container.libraryRepository.markSeasonWatched(
                                        seriesId = media.externalId,
                                        source = media.source,
                                        episodes = seasonEpisodes,
                                        watched = !allSeasonWatched
                                    )
                                }
                            }) {
                                Text(if (allSeasonWatched) "Unmark season" else "Watch season")
                            }
                        }
                    }

                    items(
                        items = seasonEpisodes,
                        key = { "ep_${it.seasonNumber}_${it.episodeNumber}" }
                    ) { ep ->
                        val watched = (ep.seasonNumber to ep.episodeNumber) in watchedEpisodes
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(liquid.segmentFill)
                                .border(0.5.dp, liquid.glassBorder, RoundedCornerShape(18.dp))
                                .clickable {
                                    scope.launch {
                                        container.libraryRepository.setEpisodeWatched(
                                            seriesId = media.externalId,
                                            source = media.source,
                                            seasonNumber = ep.seasonNumber,
                                            episodeNumber = ep.episodeNumber,
                                            watched = !watched,
                                            runtimeMinutes = ep.runtimeMinutes
                                        )
                                    }
                                }
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = String.format(Locale.US, "E%02d · %s", ep.episodeNumber, ep.name),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                val epMeta = listOfNotNull(ep.airDate, ep.runtimeMinutes?.let { "${it}m" }).joinToString(" · ")
                                if (epMeta.isNotBlank()) {
                                    Text(
                                        text = epMeta,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (ep.overview.isNotBlank() && (!hideSpoilers || watched)) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = ep.overview,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                } else if (ep.overview.isNotBlank() && hideSpoilers && !watched) {
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = "Synopsis hidden to avoid spoilers",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                                    )
                                }
                            }
                            Spacer(Modifier.width(10.dp))
                            Icon(
                                imageVector = if (watched) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                contentDescription = if (watched) "Watched" else "Mark watched",
                                tint = if (watched) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Cast Row (when provided by catalog source)
                if (media.cast.isNotEmpty()) {
                    item(key = "detail_cast") {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                text = "Cast",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(media.cast, key = { it.personId }) { member ->
                                    Column(
                                        modifier = Modifier
                                            .width(86.dp)
                                            .clickable { onOpenPerson(member.personId, member.source) },
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(68.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.surfaceVariant),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (!member.profileUrl.isNullOrBlank()) {
                                                AsyncImage(
                                                    model = member.profileUrl,
                                                    contentDescription = member.name,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            } else {
                                                Icon(Icons.Rounded.Person, contentDescription = null)
                                            }
                                        }
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = member.name,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (member.character.isNotBlank()) {
                                            Text(
                                                text = member.character,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Watch History Logs for this title
                if (watchEvents.isNotEmpty()) {
                    item(key = "detail_watch_logs") {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Your watch log",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            watchEvents.forEach { ev ->
                                val dateStr = ev.watchedAt?.let {
                                    DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(it))
                                } ?: "Date unknown"
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(liquid.segmentFill)
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(dateStr, style = MaterialTheme.typography.titleSmall)
                                        if (!ev.note.isNullOrBlank()) {
                                            Text(
                                                text = ev.note,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    IconButton(onClick = {
                                        scope.launch { container.libraryRepository.deleteWatchEvent(ev.id) }
                                    }) {
                                        Icon(
                                            imageVector = Icons.Rounded.Delete,
                                            contentDescription = "Delete watch log",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Related titles
                if (media.similar.isNotEmpty()) {
                    item(key = "detail_similar") {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                text = "More in this genre",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(media.similar, key = { it.key.storageKey }) { item ->
                                    CinemaPosterCard(
                                        item = item,
                                        width = 116.dp,
                                        onClick = { onOpenDetail(item.externalId, item.mediaType, item.source) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (showLogWatchDialog) {
                var noteInput by remember { mutableStateOf("") }
                AlertDialog(
                    onDismissRequest = { showLogWatchDialog = false },
                    title = { Text("Log watch") },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Log \"${media.title}\" to your personal history with an optional note.")
                            OutlinedTextField(
                                value = noteInput,
                                onValueChange = { noteInput = it.take(400) },
                                label = { Text("Personal note (optional)") },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    },
                    confirmButton = {
                        Button(onClick = {
                            scope.launch {
                                container.libraryRepository.logWatchEvent(
                                    key = key,
                                    watchedAt = System.currentTimeMillis(),
                                    note = noteInput,
                                    summary = media.toSummary()
                                )
                            }
                            showLogWatchDialog = false
                        }) { Text("Save") }
                    },
                    dismissButton = {
                        TextButton(onClick = { showLogWatchDialog = false }) { Text("Cancel") }
                    }
                )
            }

            if (showListPicker) {
                AlertDialog(
                    onDismissRequest = { showListPicker = false },
                    title = { Text("Add to list") },
                    text = {
                        if (customLists.isEmpty()) {
                            Text("Create a list in Profile → Lists first.")
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                customLists.forEach { list ->
                                    Surface(
                                        onClick = {
                                            scope.launch {
                                                container.libraryRepository.addToCustomList(list.id, media.toSummary())
                                            }
                                            showListPicker = false
                                        },
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "${list.name} (${list.itemCount})",
                                            style = MaterialTheme.typography.titleSmall,
                                            modifier = Modifier.padding(14.dp)
                                        )
                                    }
                                }
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = { showListPicker = false }) { Text("Close") }
                    }
                )
            }
        }
    }
}
