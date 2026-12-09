package com.example.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.UserPreferences
import com.example.data.local.UserPreferencesRepository
import com.example.data.repository.CatalogRepository
import com.example.data.repository.FeedSection
import com.example.data.repository.LibraryRepository
import com.example.data.repository.WatchlistDisplayItem
import com.example.domain.model.ApiResult
import com.example.domain.model.CalendarEvent
import com.example.domain.model.ContinueWatchingItem
import com.example.domain.model.MediaKey
import com.example.domain.model.MediaSummary
import com.example.domain.model.TmdbError
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

enum class HomeFilter(val label: String) {
    FOR_YOU("For you"),
    MOVIES("Movies"),
    SERIES("Series")
}

sealed class SectionState {
    data object Idle : SectionState()
    data object Loading : SectionState()
    data class Loaded(val items: List<MediaSummary>, val isStale: Boolean = false) : SectionState()
    data class Error(val error: TmdbError) : SectionState()
}

data class HomeUiState(
    val hasToken: Boolean = false,
    val selectedFilter: HomeFilter = HomeFilter.FOR_YOU,
    val selectedFeatureIndex: Int = 0,
    val isRefreshing: Boolean = false,
    val trending: SectionState = SectionState.Idle,
    val popularMovies: SectionState = SectionState.Idle,
    val popularSeries: SectionState = SectionState.Idle,
    val topRated: SectionState = SectionState.Idle,
    val comingSoon: SectionState = SectionState.Idle
) {
    val featuredItems: List<MediaSummary>
        get() = (trending as? SectionState.Loaded)
            ?.items
            ?.filter { !it.backdropPath.isNullOrBlank() }
            ?.take(5)
            .orEmpty()
}

class HomeViewModel(
    private val catalogRepo: CatalogRepository,
    private val libraryRepo: LibraryRepository,
    prefsRepo: UserPreferencesRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    val preferences: StateFlow<UserPreferences> = prefsRepo.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserPreferences())

    val watchlistKeys: StateFlow<Set<MediaKey>> = libraryRepo.watchlistKeysFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    val watchlistItems: StateFlow<List<WatchlistDisplayItem>> = libraryRepo.watchlistDisplayFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val continueWatching: StateFlow<List<ContinueWatchingItem>> = prefsRepo.preferencesFlow
        .map { it.includeSpecialsInProgress }
        .distinctUntilChanged()
        .flatMapLatest { includeSpecials -> libraryRepo.observeContinueWatching(includeSpecials) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val comingUpEvents: StateFlow<List<CalendarEvent>> = libraryRepo.calendarEventsFlow
        .map { events ->
            val today = LocalDate.now()
            events.filter { it.date != null && !it.date.isBefore(today) }.take(5)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            combine(
                catalogRepo.hasTokenFlow,
                prefsRepo.preferencesFlow.map { it.preferredLanguage to it.preferredRegion }.distinctUntilChanged()
            ) { hasToken, _ -> hasToken }
                .collect { hasToken ->
                    _uiState.update { it.copy(hasToken = hasToken) }
                    if (hasToken) {
                        loadAllSections(forceRefresh = false)
                    } else {
                        _uiState.update {
                            it.copy(
                                trending = SectionState.Idle,
                                popularMovies = SectionState.Idle,
                                popularSeries = SectionState.Idle,
                                topRated = SectionState.Idle,
                                comingSoon = SectionState.Idle,
                                isRefreshing = false
                            )
                        }
                    }
                }
        }
    }

    fun selectFilter(filter: HomeFilter) {
        if (_uiState.value.selectedFilter == filter) return
        _uiState.update { it.copy(selectedFilter = filter, selectedFeatureIndex = 0) }
        if (_uiState.value.hasToken) {
            loadAllSections(forceRefresh = false)
        }
    }

    fun selectFeaturedIndex(index: Int) {
        _uiState.update { it.copy(selectedFeatureIndex = index) }
    }

    fun refresh() {
        if (!_uiState.value.hasToken) return
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshing = true) }
            loadAllSectionsSync(forceRefresh = true)
            _uiState.update { it.copy(isRefreshing = false) }
        }
    }

    fun retrySection(section: FeedSection) {
        viewModelScope.launch {
            loadSingleSection(section, forceRefresh = true)
        }
    }

    fun toggleWatchlist(item: MediaSummary) {
        viewModelScope.launch {
            libraryRepo.toggleWatchlist(item)
        }
    }

    fun markNextEpisodeWatched(item: ContinueWatchingItem) {
        viewModelScope.launch {
            libraryRepo.setEpisodeWatched(
                seriesId = item.seriesId,
                seasonNumber = item.nextSeasonNumber,
                episodeNumber = item.nextEpisodeNumber,
                watched = true,
                runtimeMinutes = item.nextEpisodeRuntime
            )
        }
    }

    private fun loadAllSections(forceRefresh: Boolean) {
        viewModelScope.launch {
            loadAllSectionsSync(forceRefresh)
        }
    }

    private suspend fun loadAllSectionsSync(forceRefresh: Boolean) {
        val filter = _uiState.value.selectedFilter
        val trendingSection = when (filter) {
            HomeFilter.FOR_YOU -> FeedSection.TRENDING_ALL
            HomeFilter.MOVIES -> FeedSection.TRENDING_MOVIES
            HomeFilter.SERIES -> FeedSection.TRENDING_SERIES
        }
        val topRatedSection = when (filter) {
            HomeFilter.SERIES -> FeedSection.TOP_RATED_SERIES
            else -> FeedSection.TOP_RATED_MOVIES
        }

        _uiState.update {
            it.copy(
                trending = if (it.trending !is SectionState.Loaded || forceRefresh) SectionState.Loading else it.trending,
                popularMovies = if (filter != HomeFilter.SERIES && (it.popularMovies !is SectionState.Loaded || forceRefresh)) SectionState.Loading else it.popularMovies,
                popularSeries = if (filter != HomeFilter.MOVIES && (it.popularSeries !is SectionState.Loaded || forceRefresh)) SectionState.Loading else it.popularSeries,
                topRated = if (it.topRated !is SectionState.Loaded || forceRefresh) SectionState.Loading else it.topRated,
                comingSoon = if (filter != HomeFilter.SERIES && (it.comingSoon !is SectionState.Loaded || forceRefresh)) SectionState.Loading else it.comingSoon
            )
        }

        coroutineScope {
            val d1 = async { loadSingleSection(trendingSection, forceRefresh) }
            val d2 = async { if (filter != HomeFilter.SERIES) loadSingleSection(FeedSection.POPULAR_MOVIES, forceRefresh) }
            val d3 = async { if (filter != HomeFilter.MOVIES) loadSingleSection(FeedSection.POPULAR_SERIES, forceRefresh) }
            val d4 = async { loadSingleSection(topRatedSection, forceRefresh) }
            val d5 = async { if (filter != HomeFilter.SERIES) loadSingleSection(FeedSection.UPCOMING_MOVIES, forceRefresh) }
            d1.await(); d2.await(); d3.await(); d4.await(); d5.await()
        }
    }

    private suspend fun loadSingleSection(section: FeedSection, forceRefresh: Boolean) {
        val result = catalogRepo.getFeedSection(section, page = 1, forceRefresh = forceRefresh)
        val newState = when (result) {
            is ApiResult.Success -> SectionState.Loaded(result.data.items, isStale = result.isStale)
            is ApiResult.Error -> SectionState.Error(result.error)
        }
        _uiState.update { state ->
            when (section) {
                FeedSection.TRENDING_ALL,
                FeedSection.TRENDING_MOVIES,
                FeedSection.TRENDING_SERIES -> state.copy(trending = newState)
                FeedSection.POPULAR_MOVIES -> state.copy(popularMovies = newState)
                FeedSection.POPULAR_SERIES -> state.copy(popularSeries = newState)
                FeedSection.TOP_RATED_MOVIES,
                FeedSection.TOP_RATED_SERIES -> state.copy(topRated = newState)
                FeedSection.UPCOMING_MOVIES -> state.copy(comingSoon = newState)
            }
        }
    }
}
