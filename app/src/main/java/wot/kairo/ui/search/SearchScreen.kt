package wot.kairo.ui.search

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LocalMovies
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import wot.kairo.R
import wot.kairo.domain.model.CatalogSourceId
import wot.kairo.domain.model.MediaSummary
import wot.kairo.domain.model.MediaType
import wot.kairo.domain.model.PersonSummary
import wot.kairo.domain.model.SearchScope
import wot.kairo.ui.components.CinemaPosterCard
import wot.kairo.ui.components.KairoFilterPill
import wot.kairo.ui.components.KairoGlassSurface
import wot.kairo.ui.components.KairoInlineErrorCard
import wot.kairo.ui.components.KairoSectionHeader
import wot.kairo.ui.components.RatingBadgePill
import wot.kairo.ui.theme.LocalKairoLiquid

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    viewModel: SearchViewModel,
    requestAutoFocus: Boolean,
    onAutoFocusConsumed: () -> Unit,
    onOpenDetail: (Int, MediaType, CatalogSourceId) -> Unit,
    onOpenPerson: (Int, CatalogSourceId) -> Unit,
    onOpenGenre: (genreId: String, genreName: String) -> Unit,
    onOpenDnsSettings: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    var listPickerTarget by remember { mutableStateOf<MediaSummary?>(null) }

    LaunchedEffect(requestAutoFocus) {
        if (requestAutoFocus) {
            runCatching { focusRequester.requestFocus() }
            onAutoFocusConsumed()
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .testTag("search_screen"),
        contentPadding = PaddingValues(bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Header + 54dp Rounded Glass Search Field
        item(key = "search_header") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Text(
                    text = stringResource(R.string.search_title),
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(Modifier.height(14.dp))
                KairoGlassSurface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp),
                    shape = RoundedCornerShape(24.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(21.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Box(modifier = Modifier.weight(1f)) {
                            if (state.query.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.search_hint),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            BasicTextField(
                                value = state.query,
                                onValueChange = viewModel::onQueryChanged,
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyLarge.copy(
                                    color = MaterialTheme.colorScheme.onSurface
                                ),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(
                                    onSearch = {
                                        viewModel.submitSearch()
                                        keyboard?.hide()
                                    }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .focusRequester(focusRequester)
                                    .testTag("search_input_field")
                            )
                        }
                        if (state.query.isNotEmpty()) {
                            IconButton(
                                onClick = viewModel::clearQuery,
                                modifier = Modifier.testTag("search_clear_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.search_clear),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // Scope filter pills: All / Movies / Series / People
        item(key = "search_scopes") {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val scopes = listOf(
                    SearchScope.ALL to R.string.filter_all,
                    SearchScope.MOVIES to R.string.filter_movies,
                    SearchScope.SERIES to R.string.filter_series,
                    SearchScope.PEOPLE to R.string.filter_people
                )
                items(scopes) { (scope, resId) ->
                    KairoFilterPill(
                        label = stringResource(resId),
                        selected = state.scope == scope,
                        onClick = { viewModel.onScopeSelected(scope) },
                        modifier = Modifier.testTag("search_scope_${scope.name.lowercase()}")
                    )
                }
            }
        }

        if (state.query.isBlank()) {
            // Empty Query Discovery State: Recent Searches + Genres + Popular Now
            if (state.recentSearches.isNotEmpty()) {
                item(key = "search_recent") {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.search_recent),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            TextButton(onClick = viewModel::clearRecentSearches) {
                                Text(stringResource(R.string.search_clear_all))
                            }
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            state.recentSearches.forEach { term ->
                                val liquid = LocalKairoLiquid.current
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(liquid.segmentFill)
                                        .border(0.5.dp, liquid.glassBorder, RoundedCornerShape(18.dp))
                                        .clickable {
                                            viewModel.onQueryChanged(term)
                                            viewModel.submitSearch()
                                        }
                                        .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.History,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = term,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    IconButton(
                                        onClick = { viewModel.deleteRecentSearch(term) },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Remove $term",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (state.genres.isNotEmpty()) {
                item(key = "search_genres") {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.search_explore_genres),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            state.genres.forEach { genre ->
                                val liquid = LocalKairoLiquid.current
                                Surface(
                                    onClick = { onOpenGenre(genre.id, genre.name) },
                                    shape = RoundedCornerShape(18.dp),
                                    color = liquid.segmentFill,
                                    border = androidx.compose.foundation.BorderStroke(0.5.dp, liquid.glassBorder)
                                ) {
                                    Text(
                                        text = genre.name,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item(key = "search_popular_now") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    KairoSectionHeader(title = stringResource(R.string.search_popular_now))
                    if (state.popularNow.isNotEmpty()) {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(state.popularNow, key = { it.key.storageKey }) { item ->
                                CinemaPosterCard(
                                    item = item,
                                    width = 118.dp,
                                    onClick = { onOpenDetail(item.externalId, item.mediaType, item.source) }
                                )
                            }
                        }
                    } else if (state.popularError != null) {
                        KairoInlineErrorCard(
                            error = state.popularError!!,
                            onRetry = viewModel::loadDiscoveryDefaults,
                            onOpenDnsSettings = onOpenDnsSettings
                        )
                    }
                }
            }
        } else {
            // Active Query Results
            if (state.isLoading) {
                item(key = "search_loading") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 36.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                }
            } else if (state.error != null) {
                item(key = "search_error") {
                    KairoInlineErrorCard(
                        error = state.error!!,
                        onRetry = viewModel::retrySearch,
                        onOpenDnsSettings = onOpenDnsSettings
                    )
                }
            } else if (state.mediaResults.isEmpty() && state.peopleResults.isEmpty()) {
                item(key = "search_empty") {
                    KairoGlassSurface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        shape = RoundedCornerShape(22.dp)
                    ) {
                        Column(modifier = Modifier.padding(20.dp)) {
                            Text(
                                text = "No matches for \"${state.query.trim()}\"",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Try a shorter title, another spelling, or switch the filter above.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                if (state.partialError != null) {
                    item(key = "search_partial_warning") {
                        Text(
                            text = "Partial results shown: ${state.partialError!!.userMessage}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }

                // People results (when People or All)
                if (state.peopleResults.isNotEmpty() && (state.scope == SearchScope.PEOPLE || state.scope == SearchScope.ALL)) {
                    if (state.scope == SearchScope.ALL) {
                        item(key = "people_section_title") {
                            Text(
                                text = "People",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }
                    }
                    items(
                        items = if (state.scope == SearchScope.ALL) state.peopleResults.take(4) else state.peopleResults,
                        key = { "person_${it.source.key}_${it.externalId}" }
                    ) { person ->
                        SearchPersonRow(
                            person = person,
                            onClick = { onOpenPerson(person.externalId, person.source) }
                        )
                    }
                }

                // Media results
                if (state.mediaResults.isNotEmpty() && state.scope != SearchScope.PEOPLE) {
                    if (state.scope == SearchScope.ALL && state.peopleResults.isNotEmpty()) {
                        item(key = "titles_section_title") {
                            Text(
                                text = "Titles",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }
                    }
                    items(
                        items = state.mediaResults,
                        key = { it.key.storageKey }
                    ) { item ->
                        SearchMediaRow(
                            item = item,
                            isSaved = item.key in state.watchlistKeys,
                            onOpen = { onOpenDetail(item.externalId, item.mediaType, item.source) },
                            onToggleWatchlist = { viewModel.toggleWatchlist(item) },
                            onLogWatch = { viewModel.logWatchNow(item) },
                            onAddToList = { listPickerTarget = item }
                        )
                    }
                }
            }
        }
    }

    listPickerTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { listPickerTarget = null },
            title = { Text("Add to list") },
            text = {
                if (state.customLists.isEmpty()) {
                    Text("Create a custom list in Profile → Lists first.")
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        state.customLists.forEach { list ->
                            Surface(
                                onClick = {
                                    viewModel.addToCustomList(list.id, target)
                                    listPickerTarget = null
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
                TextButton(onClick = { listPickerTarget = null }) {
                    Text("Close")
                }
            }
        )
    }
}

@Composable
private fun SearchMediaRow(
    item: MediaSummary,
    isSaved: Boolean,
    onOpen: () -> Unit,
    onToggleWatchlist: () -> Unit,
    onLogWatch: () -> Unit,
    onAddToList: () -> Unit
) {
    val liquid = LocalKairoLiquid.current
    var menuExpanded by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(20.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(shape)
            .background(liquid.segmentFill)
            .border(0.5.dp, liquid.glassBorder, shape)
            .clickable(onClick = onOpen)
            .padding(12.dp),
        verticalAlignment = Alignment.Top
    ) {
        // 72x108dp Poster
        Box(
            modifier = Modifier
                .width(72.dp)
                .height(108.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            if (!item.posterUrl.isNullOrBlank()) {
                AsyncImage(
                    model = item.posterUrl,
                    contentDescription = "${item.title} poster",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = if (item.mediaType == MediaType.MOVIE) Icons.Rounded.LocalMovies else Icons.Rounded.Tv,
                    contentDescription = stringResource(R.string.cd_poster_placeholder),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                )
            }
        }

        Spacer(Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = if (item.mediaType == MediaType.MOVIE) "Movie" else "Series",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                item.year?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                item.voteAverage?.takeIf { it > 0.0 }?.let { score ->
                    RatingBadgePill(score = score)
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (item.overview.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = item.overview,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Discreet quick-save + overflow column (cleanly separated from card tap)
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            IconButton(onClick = onToggleWatchlist) {
                Icon(
                    imageVector = if (isSaved) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                    contentDescription = if (isSaved) "Remove from watchlist" else "Save to watchlist",
                    tint = if (isSaved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "More actions",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Log as watched") },
                        leadingIcon = { Icon(Icons.Rounded.Visibility, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onLogWatch()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Add to list") },
                        leadingIcon = { Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, contentDescription = null) },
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

@Composable
private fun SearchPersonRow(
    person: PersonSummary,
    onClick: () -> Unit
) {
    val liquid = LocalKairoLiquid.current
    val shape = RoundedCornerShape(20.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(shape)
            .background(liquid.segmentFill)
            .border(0.5.dp, liquid.glassBorder, shape)
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            if (!person.profileUrl.isNullOrBlank()) {
                AsyncImage(
                    model = person.profileUrl,
                    contentDescription = "${person.name} portrait",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.Person,
                    contentDescription = stringResource(R.string.cd_portrait_placeholder),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = person.name,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val meta = listOfNotNull(person.country, person.birthday?.take(4)?.let { "Born $it" })
                .joinToString(" · ")
                .ifBlank { "Cast & crew" }
            Text(
                text = meta,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
