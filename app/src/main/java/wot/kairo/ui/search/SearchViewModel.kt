package wot.kairo.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import wot.kairo.data.local.UserPreferencesRepository
import wot.kairo.data.network.CatalogError
import wot.kairo.data.repository.CatalogResult
import wot.kairo.data.repository.CatalogSource
import wot.kairo.data.repository.CustomListSummary
import wot.kairo.data.repository.LibraryRepository
import wot.kairo.domain.model.GenreItem
import wot.kairo.domain.model.MediaKey
import wot.kairo.domain.model.MediaSummary
import wot.kairo.domain.model.PersonSummary
import wot.kairo.domain.model.SearchScope

data class SearchUiState(
    val query: String = "",
    val scope: SearchScope = SearchScope.ALL,
    val isLoading: Boolean = false,
    val mediaResults: List<MediaSummary> = emptyList(),
    val peopleResults: List<PersonSummary> = emptyList(),
    val error: CatalogError? = null,
    val partialError: CatalogError? = null,
    val recentSearches: List<String> = emptyList(),
    val genres: List<GenreItem> = emptyList(),
    val popularNow: List<MediaSummary> = emptyList(),
    val popularError: CatalogError? = null,
    val watchlistKeys: Set<MediaKey> = emptySet(),
    val customLists: List<CustomListSummary> = emptyList()
)

private data class ActiveSearchState(
    val query: String = "",
    val scope: SearchScope = SearchScope.ALL,
    val isLoading: Boolean = false,
    val mediaResults: List<MediaSummary> = emptyList(),
    val peopleResults: List<PersonSummary> = emptyList(),
    val error: CatalogError? = null,
    val partialError: CatalogError? = null
)

class SearchViewModel(
    private val catalogSource: CatalogSource,
    private val libraryRepository: LibraryRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val debounceMs: Long = 320L
) : ViewModel() {

    private val activeSearchFlow = MutableStateFlow(ActiveSearchState())
    private val genresFlow = MutableStateFlow<List<GenreItem>>(emptyList())
    private val popularNowFlow = MutableStateFlow<Pair<List<MediaSummary>, CatalogError?>>(emptyList<MediaSummary>() to null)
    private var searchJob: Job? = null

    val uiState: StateFlow<SearchUiState> = combine(
        activeSearchFlow,
        libraryRepository.recentSearchesFlow,
        genresFlow,
        popularNowFlow,
        combine(libraryRepository.watchlistKeysFlow, libraryRepository.customListSummariesFlow) { w, l -> w to l }
    ) { search, recent, genres, popular, lib ->
        SearchUiState(
            query = search.query,
            scope = search.scope,
            isLoading = search.isLoading,
            mediaResults = search.mediaResults,
            peopleResults = search.peopleResults,
            error = search.error,
            partialError = search.partialError,
            recentSearches = recent,
            genres = genres,
            popularNow = popular.first,
            popularError = popular.second,
            watchlistKeys = lib.first,
            customLists = lib.second
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SearchUiState())

    init {
        loadDiscoveryDefaults()
    }

    fun loadDiscoveryDefaults() {
        viewModelScope.launch {
            genresFlow.value = catalogSource.getGenres()
            val region = preferencesRepository.preferencesFlow.first().preferredRegion
            when (val res = catalogSource.getTrending(region = region, forceRefresh = false)) {
                is CatalogResult.Success -> popularNowFlow.value = res.data.take(12) to null
                is CatalogResult.Failure -> popularNowFlow.value = res.cachedFallback.orEmpty().take(12) to res.error
            }
        }
    }

    fun onQueryChanged(newQuery: String) {
        activeSearchFlow.update { it.copy(query = newQuery, error = null, partialError = null) }
        scheduleSearch(newQuery, activeSearchFlow.value.scope, immediate = false)
    }

    fun onScopeSelected(scope: SearchScope) {
        activeSearchFlow.update { it.copy(scope = scope) }
        val q = activeSearchFlow.value.query
        if (q.isNotBlank()) {
            scheduleSearch(q, scope, immediate = true)
        }
    }

    fun submitSearch() {
        val q = activeSearchFlow.value.query.trim()
        if (q.isNotEmpty()) {
            viewModelScope.launch { libraryRepository.recordRecentSearch(q) }
            scheduleSearch(q, activeSearchFlow.value.scope, immediate = true)
        }
    }

    fun clearQuery() {
        searchJob?.cancel()
        activeSearchFlow.update {
            it.copy(query = "", isLoading = false, mediaResults = emptyList(), peopleResults = emptyList(), error = null, partialError = null)
        }
    }

    fun retrySearch() {
        val current = activeSearchFlow.value
        if (current.query.isNotBlank()) {
            scheduleSearch(current.query, current.scope, immediate = true)
        } else {
            loadDiscoveryDefaults()
        }
    }

    fun deleteRecentSearch(query: String) {
        viewModelScope.launch { libraryRepository.deleteRecentSearch(query) }
    }

    fun clearRecentSearches() {
        viewModelScope.launch { libraryRepository.clearRecentSearches() }
    }

    fun toggleWatchlist(summary: MediaSummary) {
        viewModelScope.launch { libraryRepository.toggleWatchlist(summary) }
    }

    fun addToCustomList(listId: Long, summary: MediaSummary) {
        viewModelScope.launch { libraryRepository.addToCustomList(listId, summary) }
    }

    fun logWatchNow(summary: MediaSummary) {
        viewModelScope.launch {
            libraryRepository.logWatchEvent(
                key = summary.key,
                watchedAt = System.currentTimeMillis(),
                note = null,
                summary = summary
            )
        }
    }

    private fun scheduleSearch(query: String, scope: SearchScope, immediate: Boolean) {
        searchJob?.cancel()
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            activeSearchFlow.update {
                it.copy(isLoading = false, mediaResults = emptyList(), peopleResults = emptyList(), error = null, partialError = null)
            }
            return
        }
        searchJob = viewModelScope.launch {
            if (!immediate) delay(debounceMs)
            activeSearchFlow.update { it.copy(isLoading = true, error = null, partialError = null) }
            val region = preferencesRepository.preferencesFlow.first().preferredRegion
            when (val res = catalogSource.search(trimmed, scope, region)) {
                is CatalogResult.Success -> {
                    activeSearchFlow.update {
                        it.copy(
                            isLoading = false,
                            mediaResults = res.data.media,
                            peopleResults = res.data.people,
                            error = null,
                            partialError = res.data.partialError
                        )
                    }
                }
                is CatalogResult.Failure -> {
                    activeSearchFlow.update {
                        it.copy(
                            isLoading = false,
                            mediaResults = emptyList(),
                            peopleResults = emptyList(),
                            error = res.error,
                            partialError = null
                        )
                    }
                }
            }
        }
    }

    companion object {
        fun factory(
            catalogSource: CatalogSource,
            libraryRepository: LibraryRepository,
            preferencesRepository: UserPreferencesRepository
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return SearchViewModel(catalogSource, libraryRepository, preferencesRepository) as T
            }
        }
    }
}
