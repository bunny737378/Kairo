package com.example.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.UserPreferences
import com.example.data.local.UserPreferencesRepository
import com.example.data.repository.CatalogRepository
import com.example.data.repository.CustomListSummary
import com.example.data.repository.FeedSection
import com.example.data.repository.LibraryRepository
import com.example.domain.model.ApiResult
import com.example.domain.model.GenreItem
import com.example.domain.model.MediaKey
import com.example.domain.model.MediaSummary
import com.example.domain.model.MediaType
import com.example.domain.model.TmdbError
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class SearchFilter(val label: String, val mediaType: MediaType?) {
    ALL("All", null),
    MOVIES("Movies", MediaType.MOVIE),
    SERIES("Series", MediaType.TV),
    PEOPLE("People", MediaType.PERSON)
}

data class SearchUiState(
    val query: String = "",
    val filter: SearchFilter = SearchFilter.ALL,
    val hasToken: Boolean = false,
    val isSearching: Boolean = false,
    val isLoadingMore: Boolean = false,
    val results: List<MediaSummary> = emptyList(),
    val currentPage: Int = 1,
    val totalPages: Int = 1,
    val error: TmdbError? = null,
    val genres: List<GenreItem> = emptyList(),
    val popularNow: List<MediaSummary> = emptyList(),
    val isLoadingExplore: Boolean = false
)

@OptIn(FlowPreview::class)
class SearchViewModel(
    private val catalogRepo: CatalogRepository,
    private val libraryRepo: LibraryRepository,
    prefsRepo: UserPreferencesRepository,
    debounceMs: Long = 350L
) : ViewModel() {

    private val _uiState = MutableStateFlow(SearchUiState())
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

    private val queryFlow = MutableStateFlow("")
    private val filterFlow = MutableStateFlow(SearchFilter.ALL)

    val preferences: StateFlow<UserPreferences> = prefsRepo.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserPreferences())

    val recentSearches: StateFlow<List<String>> = libraryRepo.recentSearchesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val watchlistKeys: StateFlow<Set<MediaKey>> = libraryRepo.watchlistKeysFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    val customLists: StateFlow<List<CustomListSummary>> = libraryRepo.customListSummariesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private var activeSearchJob: Job? = null

    init {
        viewModelScope.launch {
            catalogRepo.hasTokenFlow.collect { hasToken ->
                _uiState.update { it.copy(hasToken = hasToken) }
                if (hasToken) {
                    loadExploreData()
                    val q = queryFlow.value.trim()
                    if (q.isNotEmpty()) {
                        executeSearch(q, filterFlow.value, page = 1)
                    }
                } else {
                    _uiState.update {
                        it.copy(genres = emptyList(), popularNow = emptyList(), results = emptyList(), error = null)
                    }
                }
            }
        }

        viewModelScope.launch {
            combine(
                queryFlow.debounce(debounceMs).distinctUntilChanged(),
                filterFlow
            ) { query, filter -> query.trim() to filter }
                .collect { (trimmed, filter) ->
                    activeSearchJob?.cancel()
                    if (trimmed.isEmpty()) {
                        _uiState.update {
                            it.copy(
                                isSearching = false,
                                isLoadingMore = false,
                                results = emptyList(),
                                currentPage = 1,
                                totalPages = 1,
                                error = null
                            )
                        }
                    } else {
                        executeSearch(trimmed, filter, page = 1)
                    }
                }
        }
    }

    fun onQueryChanged(newQuery: String) {
        _uiState.update { it.copy(query = newQuery) }
        queryFlow.value = newQuery
    }

    fun selectFilter(filter: SearchFilter) {
        _uiState.update { it.copy(filter = filter) }
        filterFlow.value = filter
    }

    fun submitQuery(query: String = _uiState.value.query) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return
        _uiState.update { it.copy(query = trimmed) }
        queryFlow.value = trimmed
        viewModelScope.launch { libraryRepo.recordRecentSearch(trimmed) }
        activeSearchJob?.cancel()
        executeSearch(trimmed, _uiState.value.filter, page = 1)
    }

    fun retrySearch() {
        val trimmed = _uiState.value.query.trim()
        if (trimmed.isEmpty()) {
            loadExploreData()
        } else {
            executeSearch(trimmed, _uiState.value.filter, page = 1)
        }
    }

    fun loadNextPage() {
        val state = _uiState.value
        if (state.isSearching || state.isLoadingMore || state.currentPage >= state.totalPages) return
        val trimmed = state.query.trim()
        if (trimmed.isEmpty()) return
        executeSearch(trimmed, state.filter, page = state.currentPage + 1)
    }

    fun deleteRecentSearch(query: String) {
        viewModelScope.launch { libraryRepo.deleteRecentSearch(query) }
    }

    fun clearRecentSearches() {
        viewModelScope.launch { libraryRepo.clearRecentSearches() }
    }

    fun toggleWatchlist(item: MediaSummary, onResult: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val added = libraryRepo.toggleWatchlist(item)
            onResult(added)
        }
    }

    fun markWatchedNow(item: MediaSummary, onLogged: (Long) -> Unit = {}) {
        viewModelScope.launch {
            val id = libraryRepo.logWatchEvent(
                tmdbId = item.tmdbId,
                mediaType = item.mediaType,
                watchedAt = System.currentTimeMillis(),
                note = null,
                summary = item
            )
            onLogged(id)
        }
    }

    fun undoWatchEvent(eventId: Long) {
        viewModelScope.launch { libraryRepo.deleteWatchEvent(eventId) }
    }

    fun addToCustomList(listId: Long, item: MediaSummary) {
        viewModelScope.launch { libraryRepo.addToCustomList(listId, item) }
    }

    fun createListAndAdd(name: String, item: MediaSummary) {
        viewModelScope.launch {
            if (name.isNotBlank()) {
                val id = libraryRepo.createCustomList(name)
                libraryRepo.addToCustomList(id, item)
            }
        }
    }

    private fun loadExploreData() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingExplore = true) }
            val genresRes = catalogRepo.getGenres()
            val popularRes = catalogRepo.getFeedSection(FeedSection.TRENDING_ALL, page = 1)
            _uiState.update { state ->
                state.copy(
                    isLoadingExplore = false,
                    genres = (genresRes as? ApiResult.Success)?.data ?: state.genres,
                    popularNow = (popularRes as? ApiResult.Success)?.data?.items?.take(10) ?: state.popularNow
                )
            }
        }
    }

    private fun executeSearch(query: String, filter: SearchFilter, page: Int) {
        activeSearchJob = viewModelScope.launch {
            _uiState.update {
                if (page == 1) it.copy(isSearching = true, error = null)
                else it.copy(isLoadingMore = true, error = null)
            }
            when (val res = catalogRepo.search(query, filter.mediaType, page)) {
                is ApiResult.Success -> {
                    val combined = if (page == 1) res.data.items else (_uiState.value.results + res.data.items)
                        .distinctBy { "${it.mediaType.apiValue}_${it.tmdbId}" }
                    _uiState.update {
                        it.copy(
                            isSearching = false,
                            isLoadingMore = false,
                            results = combined,
                            currentPage = res.data.page,
                            totalPages = res.data.totalPages,
                            error = null
                        )
                    }
                    if (page == 1 && res.data.items.isNotEmpty()) {
                        libraryRepo.recordRecentSearch(query)
                    }
                }
                is ApiResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isSearching = false,
                            isLoadingMore = false,
                            error = res.error
                        )
                    }
                }
            }
        }
    }
}
