package com.example.ui.home

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.PosterDensity
import com.example.data.repository.FeedSection
import com.example.domain.model.CalendarEvent
import com.example.domain.model.ContinueWatchingItem
import com.example.domain.model.MediaKey
import com.example.domain.model.MediaSummary
import com.example.domain.model.MediaType
import com.example.domain.model.TmdbImageConfig
import com.example.ui.components.HeroSkeletonPlaceholder
import com.example.ui.components.KairoAsyncArtwork
import com.example.ui.components.KairoBrandMark
import com.example.ui.components.KairoInfoCard
import com.example.ui.components.NowShowingFeatureCard
import com.example.ui.components.PosterRailCard
import com.example.ui.components.PosterRailSkeleton
import com.example.ui.components.SectionHeader
import com.example.ui.theme.LocalReducedMotion
import java.time.LocalTime
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    listState: LazyListState,
    onOpenSearch: () -> Unit,
    onOpenTmdbSetup: () -> Unit,
    onOpenDetail: (Int, MediaType) -> Unit,
    onOpenWatchlist: () -> Unit,
    onOpenCalendar: () -> Unit,
    onOpenFeedSection: (FeedSection, String) -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val watchlistKeys by viewModel.watchlistKeys.collectAsStateWithLifecycle()
    val watchlistItems by viewModel.watchlistItems.collectAsStateWithLifecycle()
    val continueWatching by viewModel.continueWatching.collectAsStateWithLifecycle()
    val comingUpEvents by viewModel.comingUpEvents.collectAsStateWithLifecycle()

    val posterWidth = if (prefs.posterDensity == PosterDensity.COMPACT) 112.dp else 124.dp
    val greeting = remember {
        val hour = LocalTime.now().hour
        when {
            hour < 12 -> "Good morning"
            hour < 18 -> "Good afternoon"
            else -> "Good evening"
        }
    }

    PullToRefreshBox(
        isRefreshing = uiState.isRefreshing,
        onRefresh = { viewModel.refresh() },
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .testTag("home_list"),
            contentPadding = PaddingValues(top = 16.dp, bottom = 116.dp),
            verticalArrangement = Arrangement.spacedBy(28.dp)
        ) {
            // Top area: Kairo wordmark + greeting + circular search shortcut + filter pills
            item(key = "home_header") {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                KairoBrandMark()
                                Text(
                                    text = "KAIRO",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = greeting,
                                style = MaterialTheme.typography.headlineLarge,
                                color = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.semantics { heading() }
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Your next story starts here.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.size(48.dp)
                        ) {
                            IconButton(
                                onClick = onOpenSearch,
                                modifier = Modifier.testTag("home_search_shortcut")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = "Open search",
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(HomeFilter.entries, key = { it.name }) { filter ->
                            val selected = uiState.selectedFilter == filter
                            FilterChip(
                                selected = selected,
                                onClick = { viewModel.selectFilter(filter) },
                                label = {
                                    Text(
                                        text = filter.label,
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
                                border = null,
                                modifier = Modifier.testTag("home_filter_${filter.name.lowercase()}")
                            )
                        }
                    }
                }
            }

            // First-launch TMDB setup card when no token is configured
            if (!uiState.hasToken) {
                item(key = "home_tmdb_setup_card") {
                    Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                        KairoInfoCard(
                            title = "Bring Kairo to life",
                            body = "Add your TMDB API Read Access Token to discover movies and series. No Kairo account needed.",
                            actionLabel = "Set up TMDB",
                            onAction = onOpenTmdbSetup,
                            modifier = Modifier.testTag("home_setup_card")
                        )
                    }
                }
            } else {
                // Featured Story ("Now Showing")
                item(key = "home_now_showing") {
                    when (val trendingState = uiState.trending) {
                        is SectionState.Loading, SectionState.Idle -> HeroSkeletonPlaceholder()
                        is SectionState.Loaded -> {
                            val featured = uiState.featuredItems
                            if (featured.isNotEmpty()) {
                                val currentItem = featured[uiState.selectedFeatureIndex.coerceIn(0, featured.lastIndex)]
                                val inWatchlist = MediaKey(currentItem.tmdbId, currentItem.mediaType) in watchlistKeys
                                NowShowingFeatureCard(
                                    items = featured,
                                    selectedIndex = uiState.selectedFeatureIndex,
                                    onSelectIndex = { viewModel.selectFeaturedIndex(it) },
                                    imageConfig = prefs.imageConfig,
                                    isInWatchlist = inWatchlist,
                                    onOpenDetail = { onOpenDetail(it.tmdbId, it.mediaType) },
                                    onToggleWatchlist = { viewModel.toggleWatchlist(it) }
                                )
                            }
                        }
                        is SectionState.Error -> {
                            Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                                KairoInfoCard(
                                    title = "Couldn\u2019t load Now Showing",
                                    body = trendingState.error.userMessage,
                                    actionLabel = "Retry",
                                    onAction = { viewModel.retrySection(FeedSection.TRENDING_ALL) }
                                )
                            }
                        }
                    }
                }
            }

            // Personal Section 1: Continue Watching (only shown when local followed shows have unwatched aired episodes)
            if (continueWatching.isNotEmpty()) {
                item(key = "home_continue_watching") {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        SectionHeader(
                            title = "Continue watching",
                            subtitle = "Pick up your followed series",
                            actionLabel = null
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(continueWatching, key = { "cw_${it.seriesId}" }) { item ->
                                ContinueWatchingCard(
                                    item = item,
                                    imageConfig = prefs.imageConfig,
                                    hideSpoilers = prefs.hideEpisodeSpoilers,
                                    onOpenSeries = { onOpenDetail(item.seriesId, MediaType.TV) },
                                    onMarkNextWatched = { viewModel.markNextEpisodeWatched(item) }
                                )
                            }
                        }
                    }
                }
            }

            // Personal Section 2: Your watchlist
            item(key = "home_watchlist") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (watchlistItems.isEmpty()) {
                        SectionHeader(
                            title = "Your watchlist",
                            actionLabel = null
                        )
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp)
                                .testTag("home_watchlist_empty"),
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer
                        ) {
                            Row(
                                modifier = Modifier.padding(18.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Your watchlist is waiting.",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "Save stories you want to remember.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                TextButton(
                                    onClick = onOpenSearch,
                                    modifier = Modifier.testTag("home_explore_titles_button")
                                ) {
                                    Text(
                                        text = "Explore titles",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    } else {
                        SectionHeader(
                            title = "Your watchlist",
                            subtitle = "${watchlistItems.size} saved on this device",
                            actionLabel = "See all",
                            onActionClick = onOpenWatchlist
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(watchlistItems.take(12), key = { "wl_${it.mediaType}_${it.tmdbId}" }) { item ->
                                val summary = MediaSummary(
                                    tmdbId = item.tmdbId,
                                    mediaType = item.mediaType,
                                    title = item.title,
                                    posterPath = item.posterPath,
                                    backdropPath = item.backdropPath,
                                    releaseDate = item.releaseDate,
                                    voteAverage = item.voteAverage,
                                    voteCount = item.voteCount
                                )
                                PosterRailCard(
                                    item = summary,
                                    imageConfig = prefs.imageConfig,
                                    isInWatchlist = true,
                                    cardWidth = posterWidth,
                                    onClick = { onOpenDetail(item.tmdbId, item.mediaType) },
                                    onToggleWatchlist = { viewModel.toggleWatchlist(summary) }
                                )
                            }
                        }
                    }
                }
            }

            // Personal Section 3: Coming up (only shown when real dated releases exist from tracked titles)
            if (comingUpEvents.isNotEmpty()) {
                item(key = "home_coming_up") {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        SectionHeader(
                            title = "Coming up",
                            subtitle = "Dates provided by TMDB for your library",
                            actionLabel = "Calendar",
                            onActionClick = onOpenCalendar
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(comingUpEvents, key = { "cu_${it.mediaType}_${it.tmdbId}_${it.rawDateString}_${it.episodeNumber}" }) { event ->
                                ComingUpCard(event = event, onClick = onOpenCalendar)
                            }
                        }
                    }
                }
            }

            // Discovery Rails (only when token is configured)
            if (uiState.hasToken) {
                val trendingSection = when (uiState.selectedFilter) {
                    HomeFilter.FOR_YOU -> FeedSection.TRENDING_ALL
                    HomeFilter.MOVIES -> FeedSection.TRENDING_MOVIES
                    HomeFilter.SERIES -> FeedSection.TRENDING_SERIES
                }
                item(key = "rail_trending") {
                    DiscoverySectionBlock(
                        title = "Trending this week",
                        subtitle = "What audiences are watching right now",
                        state = uiState.trending,
                        imageConfig = prefs.imageConfig,
                        watchlistKeys = watchlistKeys,
                        posterWidth = posterWidth,
                        onSeeAll = { onOpenFeedSection(trendingSection, "Trending this week") },
                        onRetry = { viewModel.retrySection(trendingSection) },
                        onOpenDetail = onOpenDetail,
                        onToggleWatchlist = { viewModel.toggleWatchlist(it) }
                    )
                }

                if (uiState.selectedFilter != HomeFilter.SERIES) {
                    item(key = "rail_popular_movies") {
                        DiscoverySectionBlock(
                            title = "Popular movies",
                            subtitle = "Widely discussed feature films",
                            state = uiState.popularMovies,
                            imageConfig = prefs.imageConfig,
                            watchlistKeys = watchlistKeys,
                            posterWidth = posterWidth,
                            onSeeAll = { onOpenFeedSection(FeedSection.POPULAR_MOVIES, "Popular movies") },
                            onRetry = { viewModel.retrySection(FeedSection.POPULAR_MOVIES) },
                            onOpenDetail = onOpenDetail,
                            onToggleWatchlist = { viewModel.toggleWatchlist(it) }
                        )
                    }
                }

                if (uiState.selectedFilter != HomeFilter.MOVIES) {
                    item(key = "rail_popular_series") {
                        DiscoverySectionBlock(
                            title = "Popular series",
                            subtitle = "Current television standouts",
                            state = uiState.popularSeries,
                            imageConfig = prefs.imageConfig,
                            watchlistKeys = watchlistKeys,
                            posterWidth = posterWidth,
                            onSeeAll = { onOpenFeedSection(FeedSection.POPULAR_SERIES, "Popular series") },
                            onRetry = { viewModel.retrySection(FeedSection.POPULAR_SERIES) },
                            onOpenDetail = onOpenDetail,
                            onToggleWatchlist = { viewModel.toggleWatchlist(it) }
                        )
                    }
                }

                val topRatedSection = if (uiState.selectedFilter == HomeFilter.SERIES) {
                    FeedSection.TOP_RATED_SERIES
                } else {
                    FeedSection.TOP_RATED_MOVIES
                }
                item(key = "rail_top_rated") {
                    DiscoverySectionBlock(
                        title = "Top rated",
                        subtitle = "Critically acclaimed favorites on TMDB",
                        state = uiState.topRated,
                        imageConfig = prefs.imageConfig,
                        watchlistKeys = watchlistKeys,
                        posterWidth = posterWidth,
                        onSeeAll = { onOpenFeedSection(topRatedSection, "Top rated") },
                        onRetry = { viewModel.retrySection(topRatedSection) },
                        onOpenDetail = onOpenDetail,
                        onToggleWatchlist = { viewModel.toggleWatchlist(it) }
                    )
                }

                if (uiState.selectedFilter != HomeFilter.SERIES) {
                    item(key = "rail_coming_soon") {
                        DiscoverySectionBlock(
                            title = "Coming soon",
                            subtitle = "Upcoming theatrical releases",
                            state = uiState.comingSoon,
                            imageConfig = prefs.imageConfig,
                            watchlistKeys = watchlistKeys,
                            posterWidth = posterWidth,
                            onSeeAll = { onOpenFeedSection(FeedSection.UPCOMING_MOVIES, "Coming soon") },
                            onRetry = { viewModel.retrySection(FeedSection.UPCOMING_MOVIES) },
                            onOpenDetail = onOpenDetail,
                            onToggleWatchlist = { viewModel.toggleWatchlist(it) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ContinueWatchingCard(
    item: ContinueWatchingItem,
    imageConfig: TmdbImageConfig,
    hideSpoilers: Boolean,
    onOpenSeries: () -> Unit,
    onMarkNextWatched: () -> Unit
) {
    val reducedMotion = LocalReducedMotion.current
    val animatedProgress by animateFloatAsState(
        targetValue = item.progress,
        animationSpec = tween(if (reducedMotion) 0 else 240),
        label = "cw_progress"
    )
    Surface(
        modifier = Modifier
            .width(292.dp)
            .height(126.dp)
            .clip(RoundedCornerShape(20.dp))
            .clickable { onOpenSeries() }
            .testTag("continue_watching_${item.seriesId}"),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            KairoAsyncArtwork(
                url = imageConfig.posterUrl(item.posterPath, compact = true),
                mediaType = MediaType.TV,
                contentDescription = "${item.title} poster",
                modifier = Modifier
                    .width(68.dp)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(12.dp))
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    val epSubtitle = if (hideSpoilers || item.nextEpisodeName.isNullOrBlank()) {
                        item.episodeCode
                    } else {
                        "${item.episodeCode} · ${item.nextEpisodeName}"
                    }
                    Text(
                        text = epSubtitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LinearProgressIndicator(
                        progress = { animatedProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(CircleShape),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${item.watchedAiredCount}/${item.totalAiredCount} aired",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = onMarkNextWatched,
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            modifier = Modifier
                                .height(32.dp)
                                .testTag("continue_watching_next_${item.seriesId}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Next episode", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ComingUpCard(
    event: CalendarEvent,
    onClick: () -> Unit
) {
    val formatter = remember { DateTimeFormatter.ofPattern("MMM d") }
    Surface(
        modifier = Modifier
            .width(216.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable { onClick() },
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.CalendarMonth,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = event.date?.format(formatter) ?: "TBA",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = event.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = event.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun DiscoverySectionBlock(
    title: String,
    subtitle: String,
    state: SectionState,
    imageConfig: TmdbImageConfig,
    watchlistKeys: Set<MediaKey>,
    posterWidth: Dp,
    onSeeAll: () -> Unit,
    onRetry: () -> Unit,
    onOpenDetail: (Int, MediaType) -> Unit,
    onToggleWatchlist: (MediaSummary) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val descriptor = if (state is SectionState.Loaded && state.isStale) {
            "$subtitle · Cached (offline)"
        } else {
            subtitle
        }
        SectionHeader(
            title = title,
            subtitle = descriptor,
            actionLabel = "See all",
            onActionClick = onSeeAll
        )
        when (state) {
            is SectionState.Loading, SectionState.Idle -> PosterRailSkeleton(cardWidth = posterWidth)
            is SectionState.Loaded -> {
                if (state.items.isEmpty()) {
                    Text(
                        text = "No titles returned by TMDB for this section.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                } else {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(
                            items = state.items,
                            key = { "${title}_${it.mediaType.apiValue}_${it.tmdbId}" }
                        ) { item ->
                            PosterRailCard(
                                item = item,
                                imageConfig = imageConfig,
                                isInWatchlist = MediaKey(item.tmdbId, item.mediaType) in watchlistKeys,
                                cardWidth = posterWidth,
                                onClick = { onOpenDetail(item.tmdbId, item.mediaType) },
                                onToggleWatchlist = { onToggleWatchlist(item) }
                            )
                        }
                    }
                }
            }
            is SectionState.Error -> {
                Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                    KairoInfoCard(
                        title = "Section unavailable",
                        body = state.error.userMessage,
                        actionLabel = "Retry",
                        onAction = onRetry
                    )
                }
            }
        }
    }
}
