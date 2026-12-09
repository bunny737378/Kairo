package com.example.ui.detail

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.UserPreferences
import com.example.data.local.UserPreferencesRepository
import com.example.data.repository.CatalogRepository
import com.example.data.repository.LibraryRepository
import com.example.domain.model.ApiResult
import com.example.domain.model.EpisodeItem
import com.example.domain.model.MediaDetail
import com.example.domain.model.MediaKey
import com.example.domain.model.MediaType
import com.example.domain.model.TmdbError
import com.example.domain.util.EpisodeProgressCalculator
import com.example.ui.components.HalfStarRatingBar
import com.example.ui.components.KairoAsyncArtwork
import com.example.ui.components.KairoInfoCard
import com.example.ui.components.PosterRailCard
import com.example.ui.theme.KairoCoralAccent
import com.example.ui.theme.KairoMidnightBg
import com.example.ui.theme.KairoPrimaryText
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MediaDetailScreen(
    tmdbId: Int,
    mediaType: MediaType,
    catalogRepo: CatalogRepository,
    libraryRepo: LibraryRepository,
    prefsRepo: UserPreferencesRepository,
    onBack: () -> Unit,
    onOpenDetail: (Int, MediaType) -> Unit,
    onOpenPerson: (Int) -> Unit,
    onOpenTmdbSetup: () -> Unit
) {
    val prefs by prefsRepo.preferencesFlow.collectAsStateWithLifecycle(initialValue = UserPreferences())
    val isInWatchlist by libraryRepo.observeIsInWatchlist(tmdbId, mediaType).collectAsStateWithLifecycle(initialValue = false)
    val userRating by libraryRepo.observeRating(tmdbId, mediaType).collectAsStateWithLifecycle(initialValue = null)
    val watchEvents by libraryRepo.observeWatchEventsForMedia(tmdbId, mediaType).collectAsStateWithLifecycle(initialValue = emptyList())
    val isFollowing by libraryRepo.observeIsFollowingSeries(tmdbId).collectAsStateWithLifecycle(initialValue = false)
    val watchedEpisodes by libraryRepo.observeWatchedEpisodesForSeries(tmdbId).collectAsStateWithLifecycle(initialValue = emptySet())
    val watchlistKeys by libraryRepo.watchlistKeysFlow.collectAsStateWithLifecycle(initialValue = emptySet())
    val customLists by libraryRepo.customListSummariesFlow.collectAsStateWithLifecycle(initialValue = emptyList())

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var detail by remember(tmdbId, mediaType) { mutableStateOf<MediaDetail?>(null) }
    var isLoading by remember(tmdbId, mediaType) { mutableStateOf(true) }
    var loadError by remember(tmdbId, mediaType) { mutableStateOf<TmdbError?>(null) }
    var overviewExpanded by remember(tmdbId, mediaType) { mutableStateOf(false) }

    // TV Season state
    var selectedSeasonNumber by remember(tmdbId) { mutableIntStateOf(1) }
    var seasonEpisodes by remember(tmdbId) { mutableStateOf<List<EpisodeItem>>(emptyList()) }
    var isSeasonLoading by remember(tmdbId) { mutableStateOf(false) }
    var revealedEpisodeKeys by remember(tmdbId) { mutableStateOf<Set<Pair<Int, Int>>>(emptySet()) }

    // Dialog states
    var showLogWatchDialog by remember { mutableStateOf(false) }
    var showListPickerDialog by remember { mutableStateOf(false) }
    var futureEpisodeConfirmTarget by remember { mutableStateOf<EpisodeItem?>(null) }
    var showBulkSeasonConfirm by remember { mutableStateOf<Boolean?>(null) } // true=mark watched, false=unmark

    fun loadDetail() {
        scope.launch {
            isLoading = true
            loadError = null
            when (val res = catalogRepo.getMediaDetail(tmdbId, mediaType)) {
                is ApiResult.Success -> {
                    detail = res.data
                    isLoading = false
                    if (mediaType == MediaType.TV && res.data.seasons.isNotEmpty()) {
                        val defaultSeason = res.data.seasons.firstOrNull { it.seasonNumber > 0 }?.seasonNumber
                            ?: res.data.seasons.first().seasonNumber
                        selectedSeasonNumber = defaultSeason
                    }
                }
                is ApiResult.Error -> {
                    loadError = res.error
                    isLoading = false
                }
            }
        }
    }

    LaunchedEffect(tmdbId, mediaType) {
        loadDetail()
    }

    LaunchedEffect(tmdbId, mediaType, selectedSeasonNumber, detail != null) {
        if (mediaType == MediaType.TV && detail != null) {
            isSeasonLoading = true
            when (val res = catalogRepo.getSeasonEpisodes(tmdbId, selectedSeasonNumber)) {
                is ApiResult.Success -> seasonEpisodes = res.data
                is ApiResult.Error -> seasonEpisodes = emptyList()
            }
            isSeasonLoading = false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        when {
            isLoading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }
            detail == null -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Navigate back")
                    }
                    KairoInfoCard(
                        title = "Couldn\u2019t load details",
                        body = loadError?.userMessage ?: "Unable to fetch title information.",
                        actionLabel = if (loadError is TmdbError.MissingToken || loadError is TmdbError.Unauthorized) "TMDB setup" else "Retry",
                        onAction = {
                            if (loadError is TmdbError.MissingToken || loadError is TmdbError.Unauthorized) onOpenTmdbSetup()
                            else loadDetail()
                        }
                    )
                }
            }
            else -> {
                val item = detail!!
                val summary = item.toSummary()

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("detail_list"),
                    contentPadding = PaddingValues(bottom = 48.dp)
                ) {
                    // Immersive top backdrop + overlapping poster
                    item(key = "detail_hero") {
                        Box(modifier = Modifier.fillMaxWidth()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(276.dp)
                            ) {
                                KairoAsyncArtwork(
                                    url = prefs.imageConfig.backdropUrl(item.backdropPath ?: item.posterPath),
                                    mediaType = item.mediaType,
                                    contentDescription = "${item.title} backdrop",
                                    modifier = Modifier.fillMaxSize()
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.verticalGradient(
                                                0.0f to KairoMidnightBg.copy(alpha = 0.55f),
                                                0.45f to Color.Transparent,
                                                1.0f to MaterialTheme.colorScheme.background
                                            )
                                        )
                                )
                                // Top bar actions
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .statusBarsPadding()
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = KairoMidnightBg.copy(alpha = 0.72f)
                                    ) {
                                        IconButton(
                                            onClick = onBack,
                                            modifier = Modifier.testTag("detail_back_button")
                                        ) {
                                            Icon(
                                                Icons.AutoMirrored.Rounded.ArrowBack,
                                                contentDescription = "Navigate back",
                                                tint = KairoPrimaryText
                                            )
                                        }
                                    }
                                    Surface(
                                        shape = CircleShape,
                                        color = KairoMidnightBg.copy(alpha = 0.72f)
                                    ) {
                                        IconButton(
                                            onClick = {
                                                scope.launch {
                                                    val added = libraryRepo.toggleWatchlist(summary)
                                                    snackbarHostState.showSnackbar(
                                                        if (added) "Added to watchlist" else "Removed from watchlist"
                                                    )
                                                }
                                            },
                                            modifier = Modifier.testTag("detail_top_bookmark_button")
                                        ) {
                                            Icon(
                                                imageVector = if (isInWatchlist) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                                                contentDescription = if (isInWatchlist) "Remove from watchlist" else "Add to watchlist",
                                                tint = if (isInWatchlist) KairoCoralAccent else KairoPrimaryText
                                            )
                                        }
                                    }
                                }
                            }

                            // Overlapping poster + title metadata
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 186.dp, start = 20.dp, end = 20.dp),
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                                verticalAlignment = Alignment.Bottom
                            ) {
                                KairoAsyncArtwork(
                                    url = prefs.imageConfig.detailPosterUrl(item.posterPath),
                                    mediaType = item.mediaType,
                                    contentDescription = "${item.title} poster",
                                    modifier = Modifier
                                        .width(108.dp)
                                        .height(162.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                )
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(bottom = 4.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    if (item.isFromCache) {
                                        Surface(
                                            shape = RoundedCornerShape(50),
                                            color = MaterialTheme.colorScheme.surfaceContainerHigh
                                        ) {
                                            Text(
                                                text = "Cached · Offline",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.headlineMedium,
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                    item.originalTitle?.let { orig ->
                                        Text(
                                            text = orig,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    val metaParts = buildList {
                                        item.year?.let { add(it) }
                                        item.runtimeMinutes?.let { add("${it}m") }
                                        item.status?.let { add(it) }
                                    }
                                    Text(
                                        text = metaParts.joinToString(" · ").ifBlank { "\u2014" },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    item.formattedScore?.let { score ->
                                        Text(
                                            text = "TMDB $score (${item.voteCount} votes)",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Genres
                    if (item.genres.isNotEmpty()) {
                        item(key = "detail_genres") {
                            FlowRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 14.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                item.genres.forEach { genre ->
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = MaterialTheme.colorScheme.surfaceContainer
                                    ) {
                                        Text(
                                            text = genre.name,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Primary tracking action buttons
                    item(key = "detail_actions") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = {
                                        scope.launch {
                                            val added = libraryRepo.toggleWatchlist(summary)
                                            snackbarHostState.showSnackbar(
                                                if (added) "Saved to watchlist" else "Removed from watchlist"
                                            )
                                        }
                                    },
                                    shape = RoundedCornerShape(50),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isInWatchlist) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.primary,
                                        contentColor = if (isInWatchlist) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onPrimary
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("detail_watchlist_button")
                                ) {
                                    Icon(
                                        if (isInWatchlist) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(if (isInWatchlist) "In watchlist" else "Watchlist")
                                }

                                OutlinedButton(
                                    onClick = { showLogWatchDialog = true },
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("detail_mark_watched_button")
                                ) {
                                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(if (watchEvents.isEmpty()) "Mark watched" else "Log rewatch")
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (item.mediaType == MediaType.TV) {
                                    OutlinedButton(
                                        onClick = {
                                            scope.launch {
                                                val following = libraryRepo.toggleFollowSeries(tmdbId, summary)
                                                snackbarHostState.showSnackbar(
                                                    if (following) "Following ${item.title}" else "Unfollowed ${item.title}"
                                                )
                                            }
                                        },
                                        shape = RoundedCornerShape(50),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(46.dp)
                                            .testTag("detail_follow_button")
                                    ) {
                                        Icon(
                                            if (isFollowing) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsNone,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(if (isFollowing) "Following" else "Follow series")
                                    }
                                }

                                OutlinedButton(
                                    onClick = { showListPickerDialog = true },
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(46.dp)
                                        .testTag("detail_add_to_list_button")
                                ) {
                                    Icon(Icons.Rounded.PlaylistAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Add to list")
                                }
                            }

                            // Verified external trailer button (only when TMDB supplies an official/valid video URL)
                            item.trailer?.verifiedExternalUrl?.let { trailerUrl ->
                                OutlinedButton(
                                    onClick = {
                                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(trailerUrl))
                                        runCatching { context.startActivity(intent) }
                                    },
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(46.dp)
                                        .testTag("detail_trailer_button")
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Watch trailer (${item.trailer.site})")
                                }
                            }
                        }
                    }

                    // Personal Rating + Watch History count card
                    item(key = "detail_personal_rating") {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 12.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Your rating",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Stored only on this device, separate from TMDB scores. Tap a star again for half-stars.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                HalfStarRatingBar(
                                    rating = userRating,
                                    onRatingSelected = { newRating ->
                                        scope.launch {
                                            libraryRepo.setRating(tmdbId, mediaType, newRating, summary)
                                        }
                                    }
                                )
                                if (watchEvents.isNotEmpty()) {
                                    Text(
                                        text = "Logged watched ${watchEvents.size} ${if (watchEvents.size == 1) "time" else "times"}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }

                    // Overview & Creators/Directors
                    if (item.overview.isNotBlank() || item.creatorsOrDirectors.isNotEmpty()) {
                        item(key = "detail_overview") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (item.overview.isNotBlank()) {
                                    Text("Overview", style = MaterialTheme.typography.titleLarge)
                                    Text(
                                        text = item.overview,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = if (overviewExpanded) Int.MAX_VALUE else 4,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.clickable { overviewExpanded = !overviewExpanded }
                                    )
                                    if (item.overview.length > 180) {
                                        TextButton(
                                            onClick = { overviewExpanded = !overviewExpanded },
                                            contentPadding = PaddingValues(0.dp)
                                        ) {
                                            Text(if (overviewExpanded) "Show less" else "Read more")
                                        }
                                    }
                                }
                                if (item.creatorsOrDirectors.isNotEmpty()) {
                                    val label = if (item.mediaType == MediaType.TV) "Created by" else "Directed by"
                                    Text(
                                        text = "$label: ${item.creatorsOrDirectors.joinToString(", ")}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                item.releaseDate?.let { rel ->
                                    Text(
                                        text = "Release date (TMDB): $rel",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    // Seasons & Episodes (for TV Series)
                    if (item.mediaType == MediaType.TV && item.seasons.isNotEmpty()) {
                        item(key = "detail_seasons_header") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 20.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Seasons & episodes", style = MaterialTheme.typography.titleLarge)
                                    if (seasonEpisodes.isNotEmpty()) {
                                        val allInSeasonWatched = seasonEpisodes.all {
                                            (it.seasonNumber to it.episodeNumber) in watchedEpisodes
                                        }
                                        TextButton(
                                            onClick = { showBulkSeasonConfirm = !allInSeasonWatched },
                                            modifier = Modifier.testTag("detail_bulk_season_button")
                                        ) {
                                            Icon(Icons.Rounded.DoneAll, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(if (allInSeasonWatched) "Unmark season" else "Mark season")
                                        }
                                    }
                                }

                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 20.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    items(item.seasons, key = { "season_${it.seasonNumber}" }) { season ->
                                        val selected = season.seasonNumber == selectedSeasonNumber
                                        FilterChip(
                                            selected = selected,
                                            onClick = { selectedSeasonNumber = season.seasonNumber },
                                            label = {
                                                Text(
                                                    if (season.seasonNumber == 0) "Specials" else "Season ${season.seasonNumber}",
                                                    style = MaterialTheme.typography.labelLarge
                                                )
                                            },
                                            shape = RoundedCornerShape(50),
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                                labelColor = MaterialTheme.colorScheme.onSurfaceVariant
                                            ),
                                            border = null
                                        )
                                    }
                                }
                            }
                        }

                        if (isSeasonLoading) {
                            item(key = "season_loading") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(24.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(28.dp))
                                }
                            }
                        } else {
                            items(
                                items = seasonEpisodes,
                                key = { "ep_${it.seasonNumber}_${it.episodeNumber}" }
                            ) { ep ->
                                val epKey = ep.seasonNumber to ep.episodeNumber
                                val isWatched = epKey in watchedEpisodes
                                val isFuture = EpisodeProgressCalculator.isEpisodeFuture(ep, LocalDate.now())
                                val hideSpoiler = prefs.hideEpisodeSpoilers && !isWatched && epKey !in revealedEpisodeKeys

                                EpisodeRow(
                                    episode = ep,
                                    isWatched = isWatched,
                                    isFuture = isFuture,
                                    hideSpoiler = hideSpoiler,
                                    onRevealSpoiler = { revealedEpisodeKeys = revealedEpisodeKeys + epKey },
                                    onToggleWatched = {
                                        if (!isWatched && isFuture) {
                                            futureEpisodeConfirmTarget = ep
                                        } else {
                                            scope.launch {
                                                libraryRepo.setEpisodeWatched(
                                                    seriesId = tmdbId,
                                                    seasonNumber = ep.seasonNumber,
                                                    episodeNumber = ep.episodeNumber,
                                                    watched = !isWatched,
                                                    runtimeMinutes = ep.runtimeMinutes ?: item.runtimeMinutes
                                                )
                                            }
                                        }
                                    }
                                )
                            }
                        }
                    }

                    // Cast horizontal rail
                    if (item.cast.isNotEmpty()) {
                        item(key = "detail_cast") {
                            Column(
                                modifier = Modifier.padding(top = 20.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = "Cast",
                                    style = MaterialTheme.typography.titleLarge,
                                    modifier = Modifier.padding(horizontal = 20.dp)
                                )
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 20.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    items(item.cast, key = { "cast_${it.id}_${it.character}" }) { person ->
                                        Column(
                                            modifier = Modifier
                                                .width(88.dp)
                                                .clickable { onOpenPerson(person.id) },
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            KairoAsyncArtwork(
                                                url = prefs.imageConfig.profileUrl(person.profilePath),
                                                mediaType = MediaType.PERSON,
                                                contentDescription = "${person.name} portrait",
                                                modifier = Modifier
                                                    .size(72.dp)
                                                    .clip(CircleShape)
                                            )
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = person.name,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onBackground,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            person.character?.takeIf { it.isNotBlank() }?.let { role ->
                                                Text(
                                                    text = role,
                                                    style = MaterialTheme.typography.labelSmall,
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

                    // Similar / Recommended titles
                    if (item.recommendations.isNotEmpty()) {
                        item(key = "detail_recs") {
                            Column(
                                modifier = Modifier.padding(top = 24.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = "More like this",
                                    style = MaterialTheme.typography.titleLarge,
                                    modifier = Modifier.padding(horizontal = 20.dp)
                                )
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 20.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    items(item.recommendations, key = { "rec_${it.mediaType}_${it.tmdbId}" }) { rec ->
                                        PosterRailCard(
                                            item = rec,
                                            imageConfig = prefs.imageConfig,
                                            isInWatchlist = MediaKey(rec.tmdbId, rec.mediaType) in watchlistKeys,
                                            onClick = { onOpenDetail(rec.tmdbId, rec.mediaType) },
                                            onToggleWatchlist = {
                                                scope.launch { libraryRepo.toggleWatchlist(rec) }
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Log Watch Event Dialog (supports optional date / unknown date + private note)
                if (showLogWatchDialog) {
                    var note by remember { mutableStateOf("") }
                    var useUnknownDate by remember { mutableStateOf(false) }
                    val todayFormatted = remember { SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date()) }

                    AlertDialog(
                        onDismissRequest = { showLogWatchDialog = false },
                        title = { Text("Log watched") },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Unknown watch date", style = MaterialTheme.typography.bodyMedium)
                                        Text(
                                            if (useUnknownDate) "Grouped under unknown dates" else "Logged for $todayFormatted",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Switch(
                                        checked = useUnknownDate,
                                        onCheckedChange = { useUnknownDate = it }
                                    )
                                }
                                OutlinedTextField(
                                    value = note,
                                    onValueChange = { note = it.take(500) },
                                    label = { Text("Private note (optional)") },
                                    minLines = 2,
                                    maxLines = 4,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        },
                        confirmButton = {
                            Button(
                                onClick = {
                                    showLogWatchDialog = false
                                    scope.launch {
                                        libraryRepo.logWatchEvent(
                                            tmdbId = tmdbId,
                                            mediaType = mediaType,
                                            watchedAt = if (useUnknownDate) null else System.currentTimeMillis(),
                                            note = note,
                                            summary = summary
                                        )
                                        snackbarHostState.showSnackbar("Saved to watch history")
                                    }
                                },
                                modifier = Modifier.testTag("confirm_log_watch_button")
                            ) {
                                Text("Save")
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { showLogWatchDialog = false }) {
                                Text("Cancel")
                            }
                        }
                    )
                }

                // Add to list picker dialog
                if (showListPickerDialog) {
                    var newListName by remember { mutableStateOf("") }
                    AlertDialog(
                        onDismissRequest = { showListPickerDialog = false },
                        title = { Text("Add to list") },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                customLists.forEach { list ->
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable {
                                                showListPickerDialog = false
                                                scope.launch {
                                                    libraryRepo.addToCustomList(list.id, summary)
                                                    snackbarHostState.showSnackbar("Added to ${list.name}")
                                                }
                                            }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(14.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(list.name, style = MaterialTheme.typography.titleSmall)
                                            Text("${list.itemCount}", style = MaterialTheme.typography.labelMedium)
                                        }
                                    }
                                }
                                OutlinedTextField(
                                    value = newListName,
                                    onValueChange = { newListName = it },
                                    label = { Text("Or create a new list") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        },
                        confirmButton = {
                            TextButton(
                                enabled = newListName.isNotBlank(),
                                onClick = {
                                    val name = newListName.trim()
                                    showListPickerDialog = false
                                    scope.launch {
                                        val listId = libraryRepo.createCustomList(name)
                                        libraryRepo.addToCustomList(listId, summary)
                                        snackbarHostState.showSnackbar("Created \"$name\" and added title")
                                    }
                                }
                            ) {
                                Text("Create & add")
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { showListPickerDialog = false }) {
                                Text("Close")
                            }
                        }
                    )
                }

                // Confirm marking a future/unreleased episode as watched
                futureEpisodeConfirmTarget?.let { futureEp ->
                    AlertDialog(
                        onDismissRequest = { futureEpisodeConfirmTarget = null },
                        title = { Text("Episode hasn\u2019t aired yet") },
                        text = {
                            Text(
                                "S%02d · E%02d has a TMDB air date of ${futureEp.airDate}. Mark it watched anyway?"
                                    .format(Locale.US, futureEp.seasonNumber, futureEp.episodeNumber)
                            )
                        },
                        confirmButton = {
                            Button(
                                onClick = {
                                    futureEpisodeConfirmTarget = null
                                    scope.launch {
                                        libraryRepo.setEpisodeWatched(
                                            seriesId = tmdbId,
                                            seasonNumber = futureEp.seasonNumber,
                                            episodeNumber = futureEp.episodeNumber,
                                            watched = true,
                                            runtimeMinutes = futureEp.runtimeMinutes ?: item.runtimeMinutes
                                        )
                                    }
                                }
                            ) {
                                Text("Mark watched")
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { futureEpisodeConfirmTarget = null }) {
                                Text("Cancel")
                            }
                        }
                    )
                }

                // Confirm bulk season mark/unmark
                showBulkSeasonConfirm?.let { markWatched ->
                    val airedOnly = seasonEpisodes.filter { EpisodeProgressCalculator.isEpisodeAired(it) }
                    val targetList = if (markWatched) airedOnly.ifEmpty { seasonEpisodes } else seasonEpisodes
                    AlertDialog(
                        onDismissRequest = { showBulkSeasonConfirm = null },
                        title = { Text(if (markWatched) "Mark Season $selectedSeasonNumber watched?" else "Unmark Season $selectedSeasonNumber?") },
                        text = {
                            Text(
                                if (markWatched) "This marks ${targetList.size} aired episodes in this season as watched."
                                else "This clears watched status for all episodes in Season $selectedSeasonNumber."
                            )
                        },
                        confirmButton = {
                            Button(
                                onClick = {
                                    showBulkSeasonConfirm = null
                                    scope.launch {
                                        libraryRepo.markSeasonWatched(tmdbId, targetList, markWatched)
                                    }
                                }
                            ) {
                                Text("Confirm")
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { showBulkSeasonConfirm = null }) {
                                Text("Cancel")
                            }
                        }
                    )
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(16.dp)
        )
    }
}

@Composable
private fun EpisodeRow(
    episode: EpisodeItem,
    isWatched: Boolean,
    isFuture: Boolean,
    hideSpoiler: Boolean,
    onRevealSpoiler: () -> Unit,
    onToggleWatched: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 5.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = String.format(Locale.US, "E%02d", episode.episodeNumber),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = when {
                            episode.airDate.isNullOrBlank() -> "Air date unknown"
                            isFuture -> "Airs ${episode.airDate}"
                            else -> episode.airDate
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = if (hideSpoiler) "Episode ${episode.episodeNumber} (spoiler hidden)" else episode.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (!hideSpoiler && episode.overview.isNotBlank()) {
                    Text(
                        text = episode.overview,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (hideSpoiler) {
                    TextButton(
                        onClick = onRevealSpoiler,
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Reveal details", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            IconButton(
                onClick = onToggleWatched,
                modifier = Modifier.testTag("ep_toggle_${episode.seasonNumber}_${episode.episodeNumber}")
            ) {
                Icon(
                    imageVector = if (isWatched) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                    contentDescription = if (isWatched) "Mark episode ${episode.episodeNumber} unwatched" else "Mark episode ${episode.episodeNumber} watched",
                    tint = if (isWatched) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
