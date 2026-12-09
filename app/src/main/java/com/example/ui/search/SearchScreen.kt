package com.example.ui.search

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
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.model.GenreItem
import com.example.domain.model.MediaKey
import com.example.domain.model.MediaSummary
import com.example.domain.model.MediaType
import com.example.domain.model.TmdbError
import com.example.domain.model.TmdbImageConfig
import com.example.ui.components.KairoAsyncArtwork
import com.example.ui.components.KairoInfoCard
import com.example.ui.components.PosterRailCard
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    viewModel: SearchViewModel,
    listState: LazyListState,
    autoFocusField: Boolean,
    onAutoFocusConsumed: () -> Unit,
    onOpenDetail: (Int, MediaType) -> Unit,
    onOpenPerson: (Int) -> Unit,
    onOpenGenreDiscover: (GenreItem) -> Unit,
    onOpenTmdbSetup: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val recentSearches by viewModel.recentSearches.collectAsStateWithLifecycle()
    val watchlistKeys by viewModel.watchlistKeys.collectAsStateWithLifecycle()
    val customLists by viewModel.customLists.collectAsStateWithLifecycle()

    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var listPickerTarget by remember { mutableStateOf<MediaSummary?>(null) }

    LaunchedEffect(autoFocusField) {
        if (autoFocusField) {
            runCatching { focusRequester.requestFocus() }
            onAutoFocusConsumed()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .imePadding()
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .testTag("search_list"),
            contentPadding = PaddingValues(top = 16.dp, bottom = 116.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            item(key = "search_header") {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Search",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier
                            .padding(horizontal = 20.dp)
                            .semantics { heading() }
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    OutlinedTextField(
                        value = uiState.query,
                        onValueChange = { viewModel.onQueryChanged(it) },
                        placeholder = {
                            Text(
                                text = "Movies, series, people",
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        trailingIcon = {
                            if (uiState.query.isNotEmpty()) {
                                IconButton(
                                    onClick = { viewModel.onQueryChanged("") },
                                    modifier = Modifier.testTag("search_clear_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Clear search",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(18.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                            focusedTextColor = MaterialTheme.colorScheme.onSurface,
                            unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                        ),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = {
                                keyboard?.hide()
                                viewModel.submitQuery()
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .focusRequester(focusRequester)
                            .testTag("search_input")
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(SearchFilter.entries, key = { it.name }) { filter ->
                            val selected = uiState.filter == filter
                            FilterChip(
                                selected = selected,
                                onClick = { viewModel.selectFilter(filter) },
                                label = { Text(filter.label, style = MaterialTheme.typography.labelLarge) },
                                shape = RoundedCornerShape(50),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                    labelColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                border = null,
                                modifier = Modifier.testTag("search_filter_${filter.name.lowercase()}")
                            )
                        }
                    }
                }
            }

            if (!uiState.hasToken) {
                item(key = "search_missing_token") {
                    Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                        KairoInfoCard(
                            title = "Connect TMDB to search",
                            body = "Live search requires your own TMDB API Read Access Token. Your saved library remains available in Profile.",
                            actionLabel = "Set up TMDB",
                            onAction = onOpenTmdbSetup,
                            modifier = Modifier.testTag("search_missing_token_card")
                        )
                    }
                }
            } else if (uiState.query.isBlank()) {
                // Empty query state: Recent searches + Explore genres + Popular right now
                if (recentSearches.isNotEmpty()) {
                    item(key = "recent_searches") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Recent searches",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                TextButton(
                                    onClick = { viewModel.clearRecentSearches() },
                                    modifier = Modifier.testTag("search_clear_recent_all")
                                ) {
                                    Text("Clear all", style = MaterialTheme.typography.labelLarge)
                                }
                            }
                            recentSearches.forEach { term ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            keyboard?.hide()
                                            viewModel.submitQuery(term)
                                        }
                                        .padding(vertical = 8.dp, horizontal = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.History,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text(
                                        text = term,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onBackground,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    IconButton(
                                        onClick = { viewModel.deleteRecentSearch(term) },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Remove $term from recent searches",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (uiState.genres.isNotEmpty()) {
                    item(key = "explore_genres") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Explore genres",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                uiState.genres.forEach { genre ->
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = MaterialTheme.colorScheme.surfaceContainer,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .clickable { onOpenGenreDiscover(genre) }
                                            .testTag("genre_chip_${genre.id}")
                                    ) {
                                        Text(
                                            text = genre.name,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (uiState.popularNow.isNotEmpty()) {
                    item(key = "popular_right_now") {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                text = "Popular right now",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.padding(horizontal = 20.dp)
                            )
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 20.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(uiState.popularNow, key = { "pop_${it.mediaType}_${it.tmdbId}" }) { item ->
                                    PosterRailCard(
                                        item = item,
                                        imageConfig = prefs.imageConfig,
                                        isInWatchlist = MediaKey(item.tmdbId, item.mediaType) in watchlistKeys,
                                        onClick = { onOpenDetail(item.tmdbId, item.mediaType) },
                                        onToggleWatchlist = { viewModel.toggleWatchlist(item) }
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                // Active query results
                when {
                    uiState.isSearching -> {
                        item(key = "search_loading") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 48.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                    uiState.error != null && uiState.results.isEmpty() -> {
                        item(key = "search_error") {
                            val err = uiState.error!!
                            Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                                KairoInfoCard(
                                    title = when (err) {
                                        is TmdbError.Unauthorized -> "Invalid TMDB token"
                                        is TmdbError.RateLimited -> "Slow down"
                                        is TmdbError.Offline -> "No connection"
                                        else -> "Search failed"
                                    },
                                    body = err.userMessage,
                                    actionLabel = if (err is TmdbError.Unauthorized) "Check token" else "Retry",
                                    onAction = {
                                        if (err is TmdbError.Unauthorized) onOpenTmdbSetup()
                                        else viewModel.retrySearch()
                                    }
                                )
                            }
                        }
                    }
                    uiState.results.isEmpty() -> {
                        item(key = "search_empty") {
                            Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                                KairoInfoCard(
                                    title = "No matches found",
                                    body = if (uiState.query.trim().length == 1) {
                                        "Try typing at least 2 characters for broader TMDB results."
                                    } else {
                                        "TMDB returned no results for \"${uiState.query.trim()}\"."
                                    }
                                )
                            }
                        }
                    }
                    else -> {
                        items(
                            items = uiState.results,
                            key = { "res_${it.mediaType.apiValue}_${it.tmdbId}" }
                        ) { item ->
                            val isSaved = MediaKey(item.tmdbId, item.mediaType) in watchlistKeys
                            SearchResultRow(
                                item = item,
                                imageConfig = prefs.imageConfig,
                                isInWatchlist = isSaved,
                                onClick = {
                                    keyboard?.hide()
                                    if (item.mediaType == MediaType.PERSON) {
                                        onOpenPerson(item.tmdbId)
                                    } else {
                                        onOpenDetail(item.tmdbId, item.mediaType)
                                    }
                                },
                                onToggleWatchlist = {
                                    viewModel.toggleWatchlist(item) { added ->
                                        scope.launch {
                                            val result = snackbarHostState.showSnackbar(
                                                message = if (added) "Saved to watchlist" else "Removed from watchlist",
                                                actionLabel = "Undo",
                                                duration = SnackbarDuration.Short
                                            )
                                            if (result == SnackbarResult.ActionPerformed) {
                                                viewModel.toggleWatchlist(item)
                                            }
                                        }
                                    }
                                },
                                onMarkWatched = {
                                    viewModel.markWatchedNow(item) { eventId ->
                                        scope.launch {
                                            val result = snackbarHostState.showSnackbar(
                                                message = "Marked \"${item.title}\" watched",
                                                actionLabel = "Undo",
                                                duration = SnackbarDuration.Short
                                            )
                                            if (result == SnackbarResult.ActionPerformed) {
                                                viewModel.undoWatchEvent(eventId)
                                            }
                                        }
                                    }
                                },
                                onAddToList = { listPickerTarget = item }
                            )
                        }

                        if (uiState.currentPage < uiState.totalPages) {
                            item(key = "search_load_more") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 20.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (uiState.isLoadingMore) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(28.dp),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    } else {
                                        TextButton(
                                            onClick = { viewModel.loadNextPage() },
                                            modifier = Modifier.testTag("search_load_more_button")
                                        ) {
                                            Text("Load more results", style = MaterialTheme.typography.labelLarge)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 94.dp, start = 16.dp, end = 16.dp)
        )
    }

    listPickerTarget?.let { target ->
        var newListName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { listPickerTarget = null },
            title = { Text("Add to list") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (customLists.isEmpty()) {
                        Text(
                            text = "You haven\u2019t created any lists yet. Create one below.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        customLists.forEach { list ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        viewModel.addToCustomList(list.id, target)
                                        listPickerTarget = null
                                        scope.launch {
                                            snackbarHostState.showSnackbar("Added to ${list.name}")
                                        }
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(list.name, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "${list.itemCount}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    OutlinedTextField(
                        value = newListName,
                        onValueChange = { newListName = it },
                        label = { Text("New list name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = newListName.isNotBlank(),
                    onClick = {
                        viewModel.createListAndAdd(newListName, target)
                        val createdName = newListName.trim()
                        listPickerTarget = null
                        scope.launch {
                            snackbarHostState.showSnackbar("Added to $createdName")
                        }
                    }
                ) {
                    Text("Create & add")
                }
            },
            dismissButton = {
                TextButton(onClick = { listPickerTarget = null }) {
                    Text("Close")
                }
            }
        )
    }
}

@Composable
private fun SearchResultRow(
    item: MediaSummary,
    imageConfig: TmdbImageConfig,
    isInWatchlist: Boolean,
    onClick: () -> Unit,
    onToggleWatchlist: () -> Unit,
    onMarkWatched: () -> Unit,
    onAddToList: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 20.dp, vertical = 4.dp)
            .testTag("search_result_${item.mediaType.apiValue}_${item.tmdbId}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (item.mediaType == MediaType.PERSON) {
            KairoAsyncArtwork(
                url = imageConfig.profileUrl(item.posterPath),
                mediaType = MediaType.PERSON,
                contentDescription = "${item.title} portrait",
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
            )
        } else {
            KairoAsyncArtwork(
                url = imageConfig.posterUrl(item.posterPath, compact = true),
                mediaType = item.mediaType,
                contentDescription = "${item.title} poster",
                modifier = Modifier
                    .width(72.dp)
                    .height(108.dp)
                    .clip(RoundedCornerShape(12.dp))
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(3.dp))
            if (item.mediaType == MediaType.PERSON) {
                val subtitle = listOfNotNull(item.knownForDepartment, item.knownForSummary).joinToString(" · ")
                Text(
                    text = subtitle.ifBlank { "Person" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            } else {
                val meta = buildList {
                    item.year?.let { add(it) }
                    add(if (item.mediaType == MediaType.TV) "Series" else "Movie")
                    item.formattedScore?.let { add("TMDB $it") }
                }.joinToString(" · ")
                Text(
                    text = meta,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                if (item.overview.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = item.overview,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        if (item.mediaType != MediaType.PERSON) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onToggleWatchlist,
                    modifier = Modifier.testTag("search_bookmark_${item.tmdbId}")
                ) {
                    Icon(
                        imageVector = if (isInWatchlist) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                        contentDescription = if (isInWatchlist) "Remove from watchlist" else "Add to watchlist",
                        tint = if (isInWatchlist) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.testTag("search_overflow_${item.tmdbId}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "More actions for ${item.title}",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(if (isInWatchlist) "Remove from watchlist" else "Add to watchlist") },
                            onClick = {
                                menuExpanded = false
                                onToggleWatchlist()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Mark watched") },
                            onClick = {
                                menuExpanded = false
                                onMarkWatched()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Add to list") },
                            onClick = {
                                menuExpanded = false
                                onAddToList()
                            }
                        )
                    }
                }
            }
        }
    }
}
