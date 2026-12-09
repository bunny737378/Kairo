package wot.kairo.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import wot.kairo.data.local.PosterDensity
import wot.kairo.data.local.UserPreferencesRepository
import wot.kairo.data.repository.CatalogResult
import wot.kairo.data.repository.CatalogSource
import wot.kairo.data.repository.LibraryRepository
import wot.kairo.data.repository.WatchlistDisplayItem
import wot.kairo.domain.model.ContinueWatchingItem
import wot.kairo.domain.model.FeedSectionState
import wot.kairo.domain.model.HomeFilterMode
import wot.kairo.domain.model.MediaKey
import wot.kairo.domain.model.MediaSummary

data class HomeUiState(
    val filterMode: HomeFilterMode = HomeFilterMode.ALL,
    val spotlightIndex: Int = 0,
    val isRefreshing: Boolean = false,
    val posterDensity: PosterDensity = PosterDensity.STANDARD,
    val watchlistKeys: Set<MediaKey> = emptySet(),
    val continueWatching: List<ContinueWatchingItem> = emptyList(),
    val watchlist: List<WatchlistDisplayItem> = emptyList(),
    val trending: FeedSectionState<MediaSummary> = FeedSectionState(isLoading = true),
    val popularMovies: FeedSectionState<MediaSummary> = FeedSectionState(isLoading = true),
    val popularSeries: FeedSectionState<MediaSummary> = FeedSectionState(isLoading = true),
    val comingSoon: FeedSectionState<MediaSummary> = FeedSectionState(isLoading = true)
) {
    val spotlightItems: List<MediaSummary>
        get() {
            val source = when (filterMode) {
                HomeFilterMode.ALL -> trending.items.ifEmpty { popularSeries.items + popularMovies.items }
                HomeFilterMode.MOVIES -> popularMovies.items
                HomeFilterMode.SERIES -> popularSeries.items
            }
            return source.filter { !it.backdropUrl.isNullOrBlank() || !it.posterUrl.isNullOrBlank() }.take(5)
        }
}

private data class HomeFeedsBundle(
    val trending: FeedSectionState<MediaSummary> = FeedSectionState(isLoading = true),
    val popularMovies: FeedSectionState<MediaSummary> = FeedSectionState(isLoading = true),
    val popularSeries: FeedSectionState<MediaSummary> = FeedSectionState(isLoading = true),
    val comingSoon: FeedSectionState<MediaSummary> = FeedSectionState(isLoading = true)
)

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class HomeViewModel(
    private val catalogSource: CatalogSource,
    private val libraryRepository: LibraryRepository,
    private val preferencesRepository: UserPreferencesRepository
) : ViewModel() {

    private val filterModeFlow = MutableStateFlow(HomeFilterMode.ALL)
    private val spotlightIndexFlow = MutableStateFlow(0)
    private val isRefreshingFlow = MutableStateFlow(false)
    private val feedsFlow = MutableStateFlow(HomeFeedsBundle())

    private val continueWatchingFlow = preferencesRepository.preferencesFlow
        .flatMapLatest { prefs ->
            libraryRepository.observeContinueWatching(prefs.includeSpecialsInProgress)
        }

    private val libraryTupleFlow = combine(
        libraryRepository.watchlistKeysFlow,
        continueWatchingFlow,
        libraryRepository.watchlistDisplayFlow,
        preferencesRepository.preferencesFlow
    ) { keys, cw, wl, prefs ->
        LibraryTuple(keys, cw, wl, prefs.posterDensity)
    }

    val uiState: StateFlow<HomeUiState> = combine(
        filterModeFlow,
        spotlightIndexFlow,
        isRefreshingFlow,
        feedsFlow,
        libraryTupleFlow
    ) { filter, spotlightIdx, refreshing, feeds, lib ->
        HomeUiState(
            filterMode = filter,
            spotlightIndex = spotlightIdx,
            isRefreshing = refreshing,
            posterDensity = lib.posterDensity,
            watchlistKeys = lib.watchlistKeys,
            continueWatching = lib.continueWatching,
            watchlist = lib.watchlist,
            trending = feeds.trending,
            popularMovies = feeds.popularMovies,
            popularSeries = feeds.popularSeries,
            comingSoon = feeds.comingSoon
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    init {
        loadAllFeeds(forceRefresh = false)
    }

    fun selectFilter(mode: HomeFilterMode) {
        filterModeFlow.value = mode
        spotlightIndexFlow.value = 0
    }

    fun selectSpotlightIndex(index: Int) {
        spotlightIndexFlow.value = index.coerceAtLeast(0)
    }

    fun refreshAll() {
        loadAllFeeds(forceRefresh = true)
    }

    fun retryTrending() = launchSingleFeed { region ->
        feedsFlow.update { it.copy(trending = it.trending.copy(isLoading = true, error = null)) }
        val result = catalogSource.getTrending(region = region, forceRefresh = true)
        feedsFlow.update { it.copy(trending = result.toSectionState()) }
    }

    fun retryPopularMovies() = launchSingleFeed { region ->
        feedsFlow.update { it.copy(popularMovies = it.popularMovies.copy(isLoading = true, error = null)) }
        val result = catalogSource.getPopularMovies(region = region, page = 1, forceRefresh = true)
        feedsFlow.update { it.copy(popularMovies = result.toSectionState()) }
    }

    fun retryPopularSeries() = launchSingleFeed {
        feedsFlow.update { it.copy(popularSeries = it.popularSeries.copy(isLoading = true, error = null)) }
        val result = catalogSource.getPopularSeries(page = 1, forceRefresh = true)
        feedsFlow.update { it.copy(popularSeries = result.toSectionState()) }
    }

    fun retryComingSoon() = launchSingleFeed { region ->
        feedsFlow.update { it.copy(comingSoon = it.comingSoon.copy(isLoading = true, error = null)) }
        val result = catalogSource.getComingSoon(region = region, forceRefresh = true)
        feedsFlow.update { it.copy(comingSoon = result.toSectionState()) }
    }

    fun toggleWatchlist(item: MediaSummary) {
        viewModelScope.launch {
            libraryRepository.toggleWatchlist(item)
        }
    }

    fun markNextEpisodeWatched(item: ContinueWatchingItem) {
        viewModelScope.launch {
            libraryRepository.setEpisodeWatched(
                seriesId = item.seriesId,
                source = item.source,
                seasonNumber = item.nextSeasonNumber,
                episodeNumber = item.nextEpisodeNumber,
                watched = true,
                runtimeMinutes = item.nextEpisodeRuntime
            )
        }
    }

    private fun launchSingleFeed(block: suspend (region: String) -> Unit) {
        viewModelScope.launch {
            val region = preferencesRepository.preferencesFlow.first().preferredRegion
            block(region)
        }
    }

    private fun loadAllFeeds(forceRefresh: Boolean) {
        viewModelScope.launch {
            if (forceRefresh) {
                isRefreshingFlow.value = true
            } else {
                feedsFlow.update {
                    it.copy(
                        trending = it.trending.copy(isLoading = it.trending.items.isEmpty(), error = null),
                        popularMovies = it.popularMovies.copy(isLoading = it.popularMovies.items.isEmpty(), error = null),
                        popularSeries = it.popularSeries.copy(isLoading = it.popularSeries.items.isEmpty(), error = null),
                        comingSoon = it.comingSoon.copy(isLoading = it.comingSoon.items.isEmpty(), error = null)
                    )
                }
            }

            val region = preferencesRepository.preferencesFlow.first().preferredRegion
            val trendingDeferred = async { catalogSource.getTrending(region = region, forceRefresh = forceRefresh) }
            val moviesDeferred = async { catalogSource.getPopularMovies(region = region, page = 1, forceRefresh = forceRefresh) }
            val seriesDeferred = async { catalogSource.getPopularSeries(page = 1, forceRefresh = forceRefresh) }
            val soonDeferred = async { catalogSource.getComingSoon(region = region, forceRefresh = forceRefresh) }

            feedsFlow.value = HomeFeedsBundle(
                trending = trendingDeferred.await().toSectionState(),
                popularMovies = moviesDeferred.await().toSectionState(),
                popularSeries = seriesDeferred.await().toSectionState(),
                comingSoon = soonDeferred.await().toSectionState()
            )
            isRefreshingFlow.value = false
        }
    }

    private fun CatalogResult<List<MediaSummary>>.toSectionState(): FeedSectionState<MediaSummary> = when (this) {
        is CatalogResult.Success -> FeedSectionState(
            items = data,
            isLoading = false,
            isStaleCache = isFromCache,
            cachedAtMillis = cachedAtMillis,
            error = null
        )
        is CatalogResult.Failure -> FeedSectionState(
            items = cachedFallback.orEmpty(),
            isLoading = false,
            isStaleCache = !cachedFallback.isNullOrEmpty(),
            cachedAtMillis = cachedAtMillis,
            error = error
        )
    }

    private data class LibraryTuple(
        val watchlistKeys: Set<MediaKey>,
        val continueWatching: List<ContinueWatchingItem>,
        val watchlist: List<WatchlistDisplayItem>,
        val posterDensity: PosterDensity
    )

    companion object {
        fun factory(
            catalogSource: CatalogSource,
            libraryRepository: LibraryRepository,
            preferencesRepository: UserPreferencesRepository
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return HomeViewModel(catalogSource, libraryRepository, preferencesRepository) as T
            }
        }
    }
}
