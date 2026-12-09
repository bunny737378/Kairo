package wot.kairo.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import wot.kairo.R
import wot.kairo.data.local.PosterDensity
import wot.kairo.domain.model.CatalogSourceId
import wot.kairo.domain.model.ContinueWatchingItem
import wot.kairo.domain.model.FeedSectionState
import wot.kairo.domain.model.HomeFilterMode
import wot.kairo.domain.model.MediaSummary
import wot.kairo.domain.model.MediaType
import wot.kairo.ui.components.CinemaPosterCard
import wot.kairo.ui.components.CinemaPosterPlaceholderRow
import wot.kairo.ui.components.KairoApertureMark
import wot.kairo.ui.components.KairoFilterPill
import wot.kairo.ui.components.KairoGlassIconButton
import wot.kairo.ui.components.KairoGlassSurface
import wot.kairo.ui.components.KairoInlineErrorCard
import wot.kairo.ui.components.KairoSectionHeader
import wot.kairo.ui.components.SpotlightFeatureCard
import wot.kairo.ui.theme.LocalKairoLiquid
import java.text.DateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onOpenSearch: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenWatchlist: () -> Unit,
    onOpenDetail: (externalId: Int, mediaType: MediaType, source: CatalogSourceId) -> Unit,
    onOpenSeeAll: (feedType: String, title: String) -> Unit,
    onOpenDnsSettings: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val posterWidth = if (state.posterDensity == PosterDensity.COMPACT) 108.dp else 124.dp

    PullToRefreshBox(
        isRefreshing = state.isRefreshing,
        onRefresh = viewModel::refreshAll,
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("home_screen")
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp)
        ) {
            // Compact Top Bar + Calm Greeting
            item(key = "home_header") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            KairoApertureMark(size = 28.dp)
                            Text(
                                text = stringResource(R.string.kairo_wordmark),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            KairoGlassIconButton(
                                onClick = onOpenSearch,
                                icon = Icons.Rounded.Search,
                                contentDescription = stringResource(R.string.cd_open_search),
                                modifier = Modifier.testTag("home_search_shortcut")
                            )
                            KairoGlassIconButton(
                                onClick = onOpenProfile,
                                icon = Icons.Rounded.Person,
                                contentDescription = stringResource(R.string.cd_open_profile),
                                modifier = Modifier.testTag("home_profile_shortcut")
                            )
                        }
                    }

                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = stringResource(R.string.home_greeting_primary),
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.home_greeting_secondary),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Hero Editorial Spotlight
            item(key = "home_spotlight") {
                val spotlightItems = state.spotlightItems
                if (spotlightItems.isNotEmpty()) {
                    val safeIndex = state.spotlightIndex.coerceIn(0, spotlightItems.lastIndex)
                    val current = spotlightItems[safeIndex]
                    SpotlightFeatureCard(
                        items = spotlightItems,
                        selectedIndex = safeIndex,
                        onSelectIndex = viewModel::selectSpotlightIndex,
                        isSaved = current.key in state.watchlistKeys,
                        onOpenDetail = { onOpenDetail(it.externalId, it.mediaType, it.source) },
                        onToggleWatchlist = viewModel::toggleWatchlist
                    )
                } else if (state.trending.isLoading && state.popularSeries.isLoading) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .height(244.dp)
                            .clip(RoundedCornerShape(26.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                    )
                }
            }

            // Horizontal Filter Pills directly below Spotlight
            item(key = "home_filters") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        KairoFilterPill(
                            label = stringResource(R.string.filter_all),
                            selected = state.filterMode == HomeFilterMode.ALL,
                            onClick = { viewModel.selectFilter(HomeFilterMode.ALL) },
                            modifier = Modifier.testTag("home_filter_all")
                        )
                    }
                    item {
                        KairoFilterPill(
                            label = stringResource(R.string.filter_movies),
                            selected = state.filterMode == HomeFilterMode.MOVIES,
                            onClick = { viewModel.selectFilter(HomeFilterMode.MOVIES) },
                            modifier = Modifier.testTag("home_filter_movies")
                        )
                    }
                    item {
                        KairoFilterPill(
                            label = stringResource(R.string.filter_series),
                            selected = state.filterMode == HomeFilterMode.SERIES,
                            onClick = { viewModel.selectFilter(HomeFilterMode.SERIES) },
                            modifier = Modifier.testTag("home_filter_series")
                        )
                    }
                }
            }

            // User Library First: Continue Watching
            if (state.continueWatching.isNotEmpty() && state.filterMode != HomeFilterMode.MOVIES) {
                item(key = "home_continue_watching") {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        KairoSectionHeader(title = stringResource(R.string.section_continue_watching))
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(
                                items = state.continueWatching,
                                key = { "${it.source.key}_${it.seriesId}" }
                            ) { item ->
                                ContinueWatchingCard(
                                    item = item,
                                    onOpen = { onOpenDetail(item.seriesId, MediaType.TV, item.source) },
                                    onQuickWatch = { viewModel.markNextEpisodeWatched(item) }
                                )
                            }
                        }
                    }
                }
            }

            // User Library: Watchlist or single compact empty state
            item(key = "home_library_watchlist") {
                val filteredWatchlist = when (state.filterMode) {
                    HomeFilterMode.ALL -> state.watchlist
                    HomeFilterMode.MOVIES -> state.watchlist.filter { it.mediaType == MediaType.MOVIE }
                    HomeFilterMode.SERIES -> state.watchlist.filter { it.mediaType == MediaType.TV }
                }

                if (filteredWatchlist.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        KairoSectionHeader(
                            title = stringResource(R.string.section_your_watchlist),
                            actionLabel = stringResource(R.string.action_see_all),
                            onActionClick = onOpenWatchlist
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(
                                items = filteredWatchlist.take(12),
                                key = { it.key.storageKey }
                            ) { item ->
                                CinemaPosterCard(
                                    item = MediaSummary(
                                        externalId = item.externalId,
                                        mediaType = item.mediaType,
                                        source = item.source,
                                        title = item.title,
                                        posterUrl = item.posterUrl,
                                        backdropUrl = item.backdropUrl,
                                        releaseDate = item.releaseDate,
                                        voteAverage = item.voteAverage,
                                        voteCount = item.voteCount,
                                        genres = item.genres
                                    ),
                                    width = posterWidth,
                                    onClick = { onOpenDetail(item.externalId, item.mediaType, item.source) }
                                )
                            }
                        }
                    }
                } else if (state.continueWatching.isEmpty() && state.watchlist.isEmpty()) {
                    KairoGlassSurface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        shape = RoundedCornerShape(22.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.home_library_empty_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = stringResource(R.string.home_library_empty_subtitle),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Button(
                                onClick = onOpenSearch,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("home_explore_button")
                            ) {
                                Icon(Icons.Rounded.Explore, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.action_explore))
                            }
                        }
                    }
                }
            }

            // Discovery Row 1: Trending (when All)
            if (state.filterMode == HomeFilterMode.ALL) {
                item(key = "home_trending") {
                    DiscoveryFeedRail(
                        title = stringResource(R.string.section_trending),
                        section = state.trending,
                        posterWidth = posterWidth,
                        onSeeAll = { onOpenSeeAll("trending", "Trending") },
                        onRetry = viewModel::retryTrending,
                        onOpenDnsSettings = onOpenDnsSettings,
                        onOpenDetail = onOpenDetail
                    )
                }
            }

            // Discovery Row 2: Popular Movies
            if (state.filterMode == HomeFilterMode.ALL || state.filterMode == HomeFilterMode.MOVIES) {
                item(key = "home_popular_movies") {
                    DiscoveryFeedRail(
                        title = stringResource(R.string.section_popular_movies),
                        section = state.popularMovies,
                        posterWidth = posterWidth,
                        onSeeAll = { onOpenSeeAll("popular_movies", "Popular movies") },
                        onRetry = viewModel::retryPopularMovies,
                        onOpenDnsSettings = onOpenDnsSettings,
                        onOpenDetail = onOpenDetail
                    )
                }
            }

            // Discovery Row 3: Popular Series
            if (state.filterMode == HomeFilterMode.ALL || state.filterMode == HomeFilterMode.SERIES) {
                item(key = "home_popular_series") {
                    DiscoveryFeedRail(
                        title = stringResource(R.string.section_popular_series),
                        section = state.popularSeries,
                        posterWidth = posterWidth,
                        onSeeAll = { onOpenSeeAll("popular_series", "Popular series") },
                        onRetry = viewModel::retryPopularSeries,
                        onOpenDnsSettings = onOpenDnsSettings,
                        onOpenDetail = onOpenDetail
                    )
                }
            }

            // Discovery Row 4: Coming Soon (Upcoming TV Schedule)
            if (state.filterMode == HomeFilterMode.ALL || state.filterMode == HomeFilterMode.SERIES) {
                item(key = "home_coming_soon") {
                    DiscoveryFeedRail(
                        title = stringResource(R.string.section_coming_soon),
                        section = state.comingSoon,
                        posterWidth = posterWidth,
                        onSeeAll = { onOpenSeeAll("coming_soon", "Coming soon") },
                        onRetry = viewModel::retryComingSoon,
                        onOpenDnsSettings = onOpenDnsSettings,
                        onOpenDetail = onOpenDetail
                    )
                }
            }
        }
    }
}

@Composable
private fun DiscoveryFeedRail(
    title: String,
    section: FeedSectionState<MediaSummary>,
    posterWidth: Dp,
    onSeeAll: () -> Unit,
    onRetry: () -> Unit,
    onOpenDnsSettings: () -> Unit,
    onOpenDetail: (Int, MediaType, CatalogSourceId) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val freshnessNote = if (section.error != null && section.items.isNotEmpty() && section.cachedAtMillis != null) {
            "Cached · ${DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(section.cachedAtMillis))}"
        } else null

        KairoSectionHeader(
            title = title,
            subtitle = freshnessNote,
            actionLabel = if (section.items.isNotEmpty()) stringResource(R.string.action_see_all) else null,
            onActionClick = if (section.items.isNotEmpty()) onSeeAll else null
        )

        when {
            section.isLoading && section.items.isEmpty() -> {
                CinemaPosterPlaceholderRow(posterWidth = posterWidth)
            }
            section.error != null && section.items.isEmpty() -> {
                KairoInlineErrorCard(
                    error = section.error,
                    onRetry = onRetry,
                    onOpenDnsSettings = onOpenDnsSettings
                )
            }
            section.items.isNotEmpty() -> {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(
                        items = section.items,
                        key = { it.key.storageKey }
                    ) { item ->
                        CinemaPosterCard(
                            item = item,
                            width = posterWidth,
                            onClick = { onOpenDetail(item.externalId, item.mediaType, item.source) }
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
    onOpen: () -> Unit,
    onQuickWatch: () -> Unit
) {
    val liquid = LocalKairoLiquid.current
    val shape = RoundedCornerShape(20.dp)
    Row(
        modifier = Modifier
            .width(276.dp)
            .clip(shape)
            .background(liquid.segmentFill)
            .border(0.5.dp, liquid.glassBorder, shape)
            .clickable(onClick = onOpen)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(56.dp)
                .height(82.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            if (!item.posterUrl.isNullOrBlank()) {
                AsyncImage(
                    model = item.posterUrl,
                    contentDescription = "${item.title} poster",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = String.format(
                    Locale.US,
                    "Up next · S%02dE%02d",
                    item.nextSeasonNumber,
                    item.nextEpisodeNumber
                ),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = item.nextEpisodeName,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { item.progressFraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp)),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )
        }
        Spacer(Modifier.width(4.dp))
        IconButton(onClick = onQuickWatch) {
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = "Mark next episode watched",
                tint = MaterialTheme.colorScheme.primary
            )
        }
    }
}
