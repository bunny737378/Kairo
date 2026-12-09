package com.example.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.UserPreferences
import com.example.data.local.UserPreferencesRepository
import com.example.data.local.db.WatchEventEntity
import com.example.data.repository.CustomListSummary
import com.example.data.repository.LibraryRepository
import com.example.data.repository.WatchEventDisplayItem
import com.example.domain.model.MediaType
import com.example.domain.model.ViewingInsights
import com.example.ui.components.KairoAsyncArtwork
import com.example.ui.components.KairoInfoCard
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale

private enum class WatchlistSort(val label: String) {
    RECENT("Recently added"),
    TITLE("Title"),
    RELEASE_DATE("Release date")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WatchlistScreen(
    libraryRepo: LibraryRepository,
    prefsRepo: UserPreferencesRepository,
    onBack: () -> Unit,
    onOpenDetail: (Int, MediaType) -> Unit,
    onOpenSearch: () -> Unit
) {
    val items by libraryRepo.watchlistDisplayFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val prefs by prefsRepo.preferencesFlow.collectAsStateWithLifecycle(initialValue = UserPreferences())
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var typeFilter by remember { mutableStateOf<MediaType?>(null) }
    var sort by remember { mutableStateOf(WatchlistSort.RECENT) }
    var selectedGenre by remember { mutableStateOf<String?>(null) }

    val availableGenres = remember(items) {
        items.flatMap { it.genres }.distinct().sorted()
    }

    val filtered = remember(items, typeFilter, sort, selectedGenre) {
        items
            .filter { typeFilter == null || it.mediaType == typeFilter }
            .filter { selectedGenre == null || selectedGenre in it.genres }
            .let { list ->
                when (sort) {
                    WatchlistSort.RECENT -> list.sortedByDescending { it.addedAt }
                    WatchlistSort.TITLE -> list.sortedBy { it.title.lowercase() }
                    WatchlistSort.RELEASE_DATE -> list.sortedByDescending { it.releaseDate ?: "" }
                }
            }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("Watchlist") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("watchlist_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Navigate back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("watchlist_list"),
            contentPadding = PaddingValues(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "watchlist_controls") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val tabs = listOf(null to "All", MediaType.MOVIE to "Movies", MediaType.TV to "Series")
                        items(tabs, key = { it.second }) { (type, label) ->
                            FilterChip(
                                selected = typeFilter == type,
                                onClick = { typeFilter = type },
                                label = { Text(label) },
                                shape = RoundedCornerShape(50),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                                ),
                                border = null
                            )
                        }
                    }
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(WatchlistSort.entries, key = { it.name }) { opt ->
                            FilterChip(
                                selected = sort == opt,
                                onClick = { sort = opt },
                                label = { Text(opt.label) },
                                shape = RoundedCornerShape(50),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.primary,
                                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                                ),
                                border = null
                            )
                        }
                        if (availableGenres.isNotEmpty()) {
                            items(availableGenres, key = { "g_$it" }) { genre ->
                                FilterChip(
                                    selected = selectedGenre == genre,
                                    onClick = { selectedGenre = if (selectedGenre == genre) null else genre },
                                    label = { Text(genre) },
                                    shape = RoundedCornerShape(50),
                                    border = null
                                )
                            }
                        }
                    }
                }
            }

            if (filtered.isEmpty()) {
                item(key = "watchlist_empty") {
                    Box(modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                        KairoInfoCard(
                            title = if (items.isEmpty()) "Your watchlist is waiting." else "No matching titles",
                            body = if (items.isEmpty()) "Search for movies or series and tap the bookmark icon to keep them here."
                            else "Try clearing your active filters.",
                            actionLabel = if (items.isEmpty()) "Explore titles" else "Reset filters",
                            onAction = {
                                if (items.isEmpty()) onOpenSearch()
                                else {
                                    typeFilter = null
                                    selectedGenre = null
                                }
                            }
                        )
                    }
                }
            } else {
                items(filtered, key = { "${it.mediaType}_${it.tmdbId}" }) { item ->
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { onOpenDetail(item.tmdbId, item.mediaType) }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            KairoAsyncArtwork(
                                url = prefs.imageConfig.posterUrl(item.posterPath, compact = true),
                                mediaType = item.mediaType,
                                contentDescription = "${item.title} poster",
                                modifier = Modifier
                                    .width(58.dp)
                                    .height(86.dp)
                                    .clip(RoundedCornerShape(10.dp))
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                val meta = listOfNotNull(
                                    item.year,
                                    if (item.mediaType == MediaType.TV) "Series" else "Movie"
                                ).joinToString(" · ")
                                Text(meta, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                if (item.genres.isNotEmpty()) {
                                    Text(
                                        item.genres.take(3).joinToString(" · "),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            IconButton(
                                onClick = {
                                    scope.launch {
                                        libraryRepo.removeFromWatchlist(item.tmdbId, item.mediaType)
                                        val res = snackbarHostState.showSnackbar(
                                            message = "Removed ${item.title}",
                                            actionLabel = "Undo",
                                            duration = SnackbarDuration.Short
                                        )
                                        if (res == SnackbarResult.ActionPerformed) {
                                            libraryRepo.addToWatchlist(item.tmdbId, item.mediaType)
                                        }
                                    }
                                }
                            ) {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = "Remove ${item.title} from watchlist",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
    libraryRepo: LibraryRepository,
    prefsRepo: UserPreferencesRepository,
    onBack: () -> Unit,
    onOpenDetail: (Int, MediaType) -> Unit
) {
    val events by libraryRepo.watchHistoryFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val prefs by prefsRepo.preferencesFlow.collectAsStateWithLifecycle(initialValue = UserPreferences())
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val dateFmt = remember { SimpleDateFormat("MMM d, yyyy", Locale.getDefault()) }

    var editingEvent by remember { mutableStateOf<WatchEventDisplayItem?>(null) }

    val datedEvents = remember(events) { events.filter { it.watchedAt != null } }
    val unknownDateEvents = remember(events) { events.filter { it.watchedAt == null } }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("Watch history") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Navigate back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("history_list"),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (events.isEmpty()) {
                item(key = "history_empty") {
                    KairoInfoCard(
                        title = "No watch history yet",
                        body = "When you mark movies or shows watched, every viewing (including rewatches and notes) appears chronologically here."
                    )
                }
            } else {
                if (datedEvents.isNotEmpty()) {
                    item(key = "dated_header") {
                        Text("Logged by date", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    items(datedEvents, key = { "ev_${it.id}" }) { ev ->
                        HistoryEventCard(
                            event = ev,
                            dateLabel = dateFmt.format(Date(ev.watchedAt!!)),
                            posterUrl = prefs.imageConfig.posterUrl(ev.posterPath, compact = true),
                            onClick = { onOpenDetail(ev.tmdbId, ev.mediaType) },
                            onEdit = { editingEvent = ev },
                            onDelete = {
                                scope.launch {
                                    libraryRepo.deleteWatchEvent(ev.id)
                                    val res = snackbarHostState.showSnackbar("Removed entry", "Undo", duration = SnackbarDuration.Short)
                                    if (res == SnackbarResult.ActionPerformed) {
                                        libraryRepo.logWatchEvent(ev.tmdbId, ev.mediaType, ev.watchedAt, ev.note)
                                    }
                                }
                            }
                        )
                    }
                }
                if (unknownDateEvents.isNotEmpty()) {
                    item(key = "unknown_header") {
                        Text("Unknown watch date", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    items(unknownDateEvents, key = { "unk_${it.id}" }) { ev ->
                        HistoryEventCard(
                            event = ev,
                            dateLabel = "Date unknown",
                            posterUrl = prefs.imageConfig.posterUrl(ev.posterPath, compact = true),
                            onClick = { onOpenDetail(ev.tmdbId, ev.mediaType) },
                            onEdit = { editingEvent = ev },
                            onDelete = {
                                scope.launch {
                                    libraryRepo.deleteWatchEvent(ev.id)
                                    snackbarHostState.showSnackbar("Removed entry")
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    editingEvent?.let { target ->
        var noteDraft by remember(target.id) { mutableStateOf(target.note.orEmpty()) }
        AlertDialog(
            onDismissRequest = { editingEvent = null },
            title = { Text("Edit watch note") },
            text = {
                OutlinedTextField(
                    value = noteDraft,
                    onValueChange = { noteDraft = it.take(500) },
                    label = { Text("Private note") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    editingEvent = null
                    scope.launch {
                        libraryRepo.updateWatchEvent(
                            WatchEventEntity(
                                id = target.id,
                                tmdbId = target.tmdbId,
                                mediaType = target.mediaType.apiValue,
                                watchedAt = target.watchedAt,
                                note = noteDraft.trim().takeIf { it.isNotEmpty() },
                                createdAt = target.createdAt
                            )
                        )
                    }
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { editingEvent = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun HistoryEventCard(
    event: WatchEventDisplayItem,
    dateLabel: String,
    posterUrl: String?,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            KairoAsyncArtwork(
                url = posterUrl,
                mediaType = event.mediaType,
                contentDescription = "${event.title} poster",
                modifier = Modifier
                    .width(52.dp)
                    .height(78.dp)
                    .clip(RoundedCornerShape(10.dp))
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(event.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(dateLabel, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                event.note?.takeIf { it.isNotBlank() }?.let { note ->
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
            IconButton(onClick = onEdit) {
                Icon(Icons.Rounded.Edit, contentDescription = "Edit watch note", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove watch entry", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomListsScreen(
    libraryRepo: LibraryRepository,
    onBack: () -> Unit,
    onOpenListDetail: (Long) -> Unit
) {
    val lists by libraryRepo.customListSummariesFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val scope = rememberCoroutineScope()

    var showCreateDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<CustomListSummary?>(null) }
    var deleteTarget by remember { mutableStateOf<CustomListSummary?>(null) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Your lists") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Navigate back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreateDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("create_list_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Create new list")
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (lists.isEmpty()) {
                item(key = "lists_empty") {
                    KairoInfoCard(
                        title = "Start a personal collection",
                        body = "Organize favorite directors, rainy-night comfort films, or weekend mini-series.",
                        actionLabel = "Create list",
                        onAction = { showCreateDialog = true }
                    )
                }
            } else {
                items(lists, key = { "list_${it.id}" }) { list ->
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { onOpenListDetail(list.id) }
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(list.name, style = MaterialTheme.typography.titleMedium)
                                if (list.description.isNotBlank()) {
                                    Text(list.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Text("${list.itemCount} ${if (list.itemCount == 1) "title" else "titles"}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            }
                            IconButton(onClick = { renameTarget = list }) {
                                Icon(Icons.Rounded.Edit, contentDescription = "Rename ${list.name}")
                            }
                            IconButton(onClick = { deleteTarget = list }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete ${list.name}")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        var name by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("Create list") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it.take(60) }, label = { Text("List name") }, singleLine = true)
                    OutlinedTextField(value = desc, onValueChange = { desc = it.take(200) }, label = { Text("Description (optional)") }, maxLines = 3)
                }
            },
            confirmButton = {
                Button(
                    enabled = name.isNotBlank(),
                    onClick = {
                        showCreateDialog = false
                        scope.launch { libraryRepo.createCustomList(name, desc) }
                    }
                ) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showCreateDialog = false }) { Text("Cancel") } }
        )
    }

    renameTarget?.let { list ->
        var name by remember(list.id) { mutableStateOf(list.name) }
        var desc by remember(list.id) { mutableStateOf(list.description) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rename list") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it.take(60) }, label = { Text("List name") }, singleLine = true)
                    OutlinedTextField(value = desc, onValueChange = { desc = it.take(200) }, label = { Text("Description") }, maxLines = 3)
                }
            },
            confirmButton = {
                Button(enabled = name.isNotBlank(), onClick = {
                    renameTarget = null
                    scope.launch { libraryRepo.renameCustomList(list.id, name, desc) }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { renameTarget = null }) { Text("Cancel") } }
        )
    }

    deleteTarget?.let { list ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete \"${list.name}\"?") },
            text = { Text("This deletes the list only. Your watch history and watchlist will not be affected.") },
            confirmButton = {
                Button(onClick = {
                    deleteTarget = null
                    scope.launch { libraryRepo.deleteCustomList(list.id) }
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Cancel") } }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomListDetailScreen(
    listId: Long,
    libraryRepo: LibraryRepository,
    prefsRepo: UserPreferencesRepository,
    onBack: () -> Unit,
    onOpenDetail: (Int, MediaType) -> Unit
) {
    val listEntity by libraryRepo.observeCustomList(listId).collectAsStateWithLifecycle(initialValue = null)
    val rawItems by libraryRepo.observeListItems(listId).collectAsStateWithLifecycle(initialValue = emptyList())
    val prefs by prefsRepo.preferencesFlow.collectAsStateWithLifecycle(initialValue = UserPreferences())
    val scope = rememberCoroutineScope()

    var sortMode by remember { mutableStateOf("manual") } // manual, title, date
    val items = remember(rawItems, sortMode) {
        when (sortMode) {
            "title" -> rawItems.sortedBy { it.title.lowercase() }
            "date" -> rawItems.sortedByDescending { it.addedAt }
            else -> rawItems.sortedBy { it.position }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(listEntity?.name ?: "List") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Navigate back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "sort_chips") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("manual" to "Manual order", "date" to "Date added", "title" to "Title").forEach { (key, label) ->
                        FilterChip(
                            selected = sortMode == key,
                            onClick = { sortMode = key },
                            label = { Text(label) },
                            shape = RoundedCornerShape(50),
                            border = null
                        )
                    }
                }
            }

            if (items.isEmpty()) {
                item(key = "empty_list_items") {
                    KairoInfoCard(
                        title = "This list is empty",
                        body = "Open any movie or series and choose \"Add to list\" to include it here."
                    )
                }
            } else {
                itemsIndexed(items, key = { _, item -> "${item.mediaType}_${item.tmdbId}" }) { index, item ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onOpenDetail(item.tmdbId, item.mediaType) }
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            KairoAsyncArtwork(
                                url = prefs.imageConfig.posterUrl(item.posterPath, compact = true),
                                mediaType = item.mediaType,
                                contentDescription = "${item.title} poster",
                                modifier = Modifier
                                    .width(48.dp)
                                    .height(72.dp)
                                    .clip(RoundedCornerShape(8.dp))
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text(
                                    if (item.mediaType == MediaType.TV) "Series" else "Movie",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (sortMode == "manual") {
                                IconButton(
                                    enabled = index > 0,
                                    onClick = {
                                        val mutable = items.map { it.tmdbId to it.mediaType }.toMutableList()
                                        val tmp = mutable[index - 1]
                                        mutable[index - 1] = mutable[index]
                                        mutable[index] = tmp
                                        scope.launch { libraryRepo.reorderCustomListItems(listId, mutable) }
                                    }
                                ) {
                                    Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move up")
                                }
                                IconButton(
                                    enabled = index < items.lastIndex,
                                    onClick = {
                                        val mutable = items.map { it.tmdbId to it.mediaType }.toMutableList()
                                        val tmp = mutable[index + 1]
                                        mutable[index + 1] = mutable[index]
                                        mutable[index] = tmp
                                        scope.launch { libraryRepo.reorderCustomListItems(listId, mutable) }
                                    }
                                ) {
                                    Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move down")
                                }
                            }
                            IconButton(onClick = {
                                scope.launch { libraryRepo.removeFromCustomList(listId, item.tmdbId, item.mediaType) }
                            }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove from list")
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarScreen(
    libraryRepo: LibraryRepository,
    onBack: () -> Unit,
    onOpenDetail: (Int, MediaType) -> Unit
) {
    val events by libraryRepo.calendarEventsFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    var displayedMonth by remember { mutableStateOf(YearMonth.now()) }
    var selectedDate by remember { mutableStateOf<LocalDate?>(null) }

    val monthFormatter = remember { DateTimeFormatter.ofPattern("MMMM yyyy") }
    val dayFormatter = remember { DateTimeFormatter.ofPattern("EEE, MMM d") }

    val eventsInMonth = remember(events, displayedMonth) {
        events.filter { it.date != null && YearMonth.from(it.date) == displayedMonth }
    }
    val eventDays = remember(eventsInMonth) { eventsInMonth.mapNotNull { it.date?.dayOfMonth }.toSet() }
    val unknownDateEvents = remember(events) { events.filter { it.date == null } }

    val shownDatedEvents = remember(eventsInMonth, selectedDate) {
        if (selectedDate != null) eventsInMonth.filter { it.date == selectedDate } else eventsInMonth
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Calendar") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Navigate back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("calendar_list"),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item(key = "calendar_note") {
                Text(
                    text = "Release and air dates are supplied by TMDB from your followed series and saved watchlist. Cached dates may be stale when offline and are not guaranteed to match local regional schedules.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            item(key = "calendar_month_grid") {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = {
                                displayedMonth = displayedMonth.minusMonths(1)
                                selectedDate = null
                            }) {
                                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Previous month")
                            }
                            Text(
                                text = displayedMonth.format(monthFormatter),
                                style = MaterialTheme.typography.titleMedium
                            )
                            IconButton(onClick = {
                                displayedMonth = displayedMonth.plusMonths(1)
                                selectedDate = null
                            }) {
                                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next month")
                            }
                        }

                        // Day-of-week header
                        Row(modifier = Modifier.fillMaxWidth()) {
                            listOf("M", "T", "W", "T", "F", "S", "S").forEach { dow ->
                                Text(
                                    text = dow,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        val firstDayOfWeek = displayedMonth.atDay(1).dayOfWeek.value // 1=Mon..7=Sun
                        val totalDays = displayedMonth.lengthOfMonth()
                        val leadingEmpty = firstDayOfWeek - 1
                        val totalCells = leadingEmpty + totalDays
                        val rows = (totalCells + 6) / 7

                        for (r in 0 until rows) {
                            Row(modifier = Modifier.fillMaxWidth()) {
                                for (c in 0 until 7) {
                                    val cellIndex = r * 7 + c
                                    val dayNum = cellIndex - leadingEmpty + 1
                                    if (dayNum !in 1..totalDays) {
                                        Spacer(modifier = Modifier.weight(1f).aspectRatio(1f))
                                    } else {
                                        val date = displayedMonth.atDay(dayNum)
                                        val hasEvent = dayNum in eventDays
                                        val isSelected = selectedDate == date
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .aspectRatio(1f)
                                                .clip(CircleShape)
                                                .background(
                                                    when {
                                                        isSelected -> MaterialTheme.colorScheme.primary
                                                        hasEvent -> MaterialTheme.colorScheme.primaryContainer
                                                        else -> MaterialTheme.colorScheme.surfaceContainer
                                                    }
                                                )
                                                .clickable {
                                                    selectedDate = if (selectedDate == date) null else date
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                Text(
                                                    text = "$dayNum",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = when {
                                                        isSelected -> MaterialTheme.colorScheme.onPrimary
                                                        hasEvent -> MaterialTheme.colorScheme.primary
                                                        else -> MaterialTheme.colorScheme.onSurface
                                                    }
                                                )
                                                if (hasEvent && !isSelected) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(4.dp)
                                                            .clip(CircleShape)
                                                            .background(MaterialTheme.colorScheme.primary)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (shownDatedEvents.isEmpty()) {
                item(key = "calendar_month_empty") {
                    KairoInfoCard(
                        title = "No dated releases in ${displayedMonth.format(monthFormatter)}",
                        body = "Follow series or save upcoming movies to see their TMDB dates here."
                    )
                }
            } else {
                items(shownDatedEvents, key = { "cal_${it.mediaType}_${it.tmdbId}_${it.rawDateString}_${it.episodeNumber}" }) { ev ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onOpenDetail(ev.tmdbId, ev.mediaType) }
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = ev.date?.format(dayFormatter) ?: "Unknown date",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(ev.title, style = MaterialTheme.typography.titleMedium)
                                Text(ev.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }

            if (unknownDateEvents.isNotEmpty()) {
                item(key = "calendar_unknown_header") {
                    Text(
                        text = "Dates unknown on TMDB",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                items(unknownDateEvents, key = { "cal_unk_${it.mediaType}_${it.tmdbId}" }) { ev ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onOpenDetail(ev.tmdbId, ev.mediaType) }
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(ev.title, style = MaterialTheme.typography.titleSmall)
                            Text(ev.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ViewingInsightsScreen(
    libraryRepo: LibraryRepository,
    onBack: () -> Unit
) {
    val insights by libraryRepo.viewingInsightsFlow.collectAsStateWithLifecycle(
        initialValue = ViewingInsights(0, 0, 0, 0, 0L, 0, emptyList(), emptyMap(), null)
    )

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Viewing insights") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Navigate back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("insights_list"),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            item(key = "insights_summary") {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Your local totals", style = MaterialTheme.typography.titleLarge)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            InsightMetric("${insights.totalMoviesWatched}", "Movies")
                            InsightMetric("${insights.totalEpisodesWatched}", "Episodes")
                            InsightMetric("${insights.estimatedHours}h", "Est. time")
                        }
                        Text(
                            text = if (insights.itemsWithUnknownRuntime > 0) {
                                "Estimated from ${insights.estimatedMinutes} known minutes. ${insights.itemsWithUnknownRuntime} tracked items had no runtime on TMDB and were omitted from the time estimate."
                            } else {
                                "Estimated from ${insights.estimatedMinutes} known runtime minutes in your local watch logs."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item(key = "insights_genres") {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Top genres", style = MaterialTheme.typography.titleLarge)
                        if (insights.topGenres.isEmpty()) {
                            Text(
                                "Log watched movies or episodes to see your favorite genres.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            val maxCount = insights.topGenres.maxOf { it.second }.coerceAtLeast(1)
                            insights.topGenres.forEach { (genre, count) ->
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(genre, style = MaterialTheme.typography.titleSmall)
                                        Text("$count", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                    }
                                    LinearProgressIndicator(
                                        progress = { count.toFloat() / maxCount.toFloat() },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(6.dp)
                                            .clip(CircleShape),
                                        color = MaterialTheme.colorScheme.primary,
                                        trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item(key = "insights_ratings") {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Your personal ratings", style = MaterialTheme.typography.titleLarge)
                        if (insights.ratingDistribution.isEmpty()) {
                            Text(
                                "Rate titles on their detail pages to build your personal rating distribution. TMDB community scores are never mixed in.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            insights.averagePersonalRating?.let { avg ->
                                Text(
                                    text = "Average personal rating: ${String.format(Locale.US, "%.2f", avg)} / 5.0",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            val maxCount = insights.ratingDistribution.values.maxOrNull()?.coerceAtLeast(1) ?: 1
                            insights.ratingDistribution.entries.sortedByDescending { it.key }.forEach { (score, count) ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = String.format(Locale.US, "%.1f ★", score),
                                        style = MaterialTheme.typography.labelMedium,
                                        modifier = Modifier.width(46.dp)
                                    )
                                    LinearProgressIndicator(
                                        progress = { count.toFloat() / maxCount.toFloat() },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(8.dp)
                                            .clip(CircleShape),
                                        color = MaterialTheme.colorScheme.primary,
                                        trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                                    )
                                    Text(
                                        text = "$count",
                                        style = MaterialTheme.typography.labelMedium,
                                        modifier = Modifier.width(28.dp),
                                        textAlign = TextAlign.End
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InsightMetric(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold))
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
