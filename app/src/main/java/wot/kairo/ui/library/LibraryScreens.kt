package wot.kairo.ui.library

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import wot.kairo.data.repository.LibraryRepository
import wot.kairo.domain.model.CatalogSourceId
import wot.kairo.domain.model.MediaKey
import wot.kairo.domain.model.MediaType
import wot.kairo.domain.model.ViewingInsights
import wot.kairo.ui.components.KairoFilterPill
import wot.kairo.ui.components.KairoGlassIconButton
import wot.kairo.ui.components.KairoGlassSurface
import wot.kairo.ui.components.KairoSegmentRow
import wot.kairo.ui.components.KairoSegmentedGroup
import wot.kairo.ui.theme.LocalKairoLiquid
import java.text.DateFormat
import java.util.Date
import java.util.Locale

@Composable
private fun LibraryTopBar(
    title: String,
    subtitle: String? = null,
    onBack: () -> Unit,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f)
        ) {
            KairoGlassIconButton(
                onClick = onBack,
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Navigate back"
            )
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        trailing?.invoke()
    }
}

@Composable
fun WatchlistScreen(
    libraryRepository: LibraryRepository,
    onBack: () -> Unit,
    onOpenDetail: (Int, MediaType, CatalogSourceId) -> Unit
) {
    val items by libraryRepository.watchlistDisplayFlow.collectAsStateWithLifecycle(emptyList())
    val scope = rememberCoroutineScope()
    val liquid = LocalKairoLiquid.current
    var filter by remember { mutableStateOf<MediaType?>(null) }

    val filtered = remember(items, filter) {
        if (filter == null) items else items.filter { it.mediaType == filter }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            LibraryTopBar(title = "Watchlist", subtitle = "${items.size} saved", onBack = onBack)
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                KairoFilterPill("All", filter == null, { filter = null })
                KairoFilterPill("Movies", filter == MediaType.MOVIE, { filter = MediaType.MOVIE })
                KairoFilterPill("Series", filter == MediaType.TV, { filter = MediaType.TV })
            }
        }
        if (filtered.isEmpty()) {
            item {
                KairoGlassSurface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp)) {
                    Text(
                        text = "No saved titles here yet. Bookmark films or series from Home or Search.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(18.dp)
                    )
                }
            }
        } else {
            items(filtered, key = { it.key.storageKey }) { item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(liquid.segmentFill)
                        .border(0.5.dp, liquid.glassBorder, RoundedCornerShape(18.dp))
                        .clickable { onOpenDetail(item.externalId, item.mediaType, item.source) }
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .width(52.dp)
                            .height(78.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        if (!item.posterUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = item.posterUrl,
                                contentDescription = item.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(item.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            text = listOfNotNull(
                                if (item.mediaType == MediaType.MOVIE) "Movie" else "Series",
                                item.year
                            ).joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { scope.launch { libraryRepository.removeFromWatchlist(item.key) } }) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Remove from watchlist", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
fun HistoryScreen(
    libraryRepository: LibraryRepository,
    onBack: () -> Unit,
    onOpenDetail: (Int, MediaType, CatalogSourceId) -> Unit
) {
    val events by libraryRepository.watchHistoryFlow.collectAsStateWithLifecycle(emptyList())
    val scope = rememberCoroutineScope()
    val liquid = LocalKairoLiquid.current

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            LibraryTopBar(title = "History", subtitle = "${events.size} logged entries", onBack = onBack)
        }
        if (events.isEmpty()) {
            item {
                KairoGlassSurface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp)) {
                    Text(
                        text = "Your watch diary is empty. Log a film or series from any detail screen.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(18.dp)
                    )
                }
            }
        } else {
            items(events, key = { it.id }) { ev ->
                val dateText = ev.watchedAt?.let {
                    DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(it))
                } ?: "Date unknown"
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(liquid.segmentFill)
                        .border(0.5.dp, liquid.glassBorder, RoundedCornerShape(18.dp))
                        .clickable { onOpenDetail(ev.externalId, ev.mediaType, ev.source) }
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(ev.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(dateText, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        if (!ev.note.isNullOrBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(ev.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    IconButton(onClick = { scope.launch { libraryRepository.deleteWatchEvent(ev.id) } }) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Delete log", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
fun CustomListsScreen(
    libraryRepository: LibraryRepository,
    onBack: () -> Unit,
    onOpenList: (Long) -> Unit
) {
    val lists by libraryRepository.customListSummariesFlow.collectAsStateWithLifecycle(emptyList())
    val scope = rememberCoroutineScope()
    var showCreate by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            LibraryTopBar(
                title = "Lists",
                subtitle = "${lists.size} custom collections",
                onBack = onBack,
                trailing = {
                    KairoGlassIconButton(
                        onClick = { showCreate = true },
                        icon = Icons.Rounded.Add,
                        contentDescription = "Create list"
                    )
                }
            )
        }
        if (lists.isEmpty()) {
            item {
                KairoGlassSurface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp)) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Create collections for weekend queues, director marathons, or comfort rewatches.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Button(onClick = { showCreate = true }) { Text("New list") }
                    }
                }
            }
        } else {
            item {
                KairoSegmentedGroup {
                    lists.forEachIndexed { idx, list ->
                        KairoSegmentRow(
                            index = idx,
                            totalCount = lists.size,
                            title = list.name,
                            subtitle = list.description.ifBlank { "${list.itemCount} titles" },
                            trailingText = "${list.itemCount}",
                            onClick = { onOpenList(list.id) }
                        )
                    }
                }
            }
        }
    }

    if (showCreate) {
        var name by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreate = false },
            title = { Text("Create list") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it.take(60) },
                        label = { Text("List name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = desc,
                        onValueChange = { desc = it.take(200) },
                        label = { Text("Description (optional)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (name.isNotBlank()) {
                            scope.launch { libraryRepository.createCustomList(name, desc) }
                            showCreate = false
                        }
                    },
                    enabled = name.isNotBlank()
                ) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showCreate = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun CustomListDetailScreen(
    listId: Long,
    libraryRepository: LibraryRepository,
    onBack: () -> Unit,
    onOpenDetail: (Int, MediaType, CatalogSourceId) -> Unit
) {
    val list by libraryRepository.observeCustomList(listId).collectAsStateWithLifecycle(null)
    val items by libraryRepository.observeListItems(listId).collectAsStateWithLifecycle(emptyList())
    val scope = rememberCoroutineScope()
    val liquid = LocalKairoLiquid.current

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            LibraryTopBar(
                title = list?.name ?: "List",
                subtitle = "${items.size} titles",
                onBack = onBack,
                trailing = {
                    KairoGlassIconButton(
                        onClick = {
                            scope.launch {
                                libraryRepository.deleteCustomList(listId)
                                onBack()
                            }
                        },
                        icon = Icons.Rounded.Delete,
                        contentDescription = "Delete list"
                    )
                }
            )
        }
        if (items.isEmpty()) {
            item {
                KairoGlassSurface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp)) {
                    Text(
                        text = "No titles in this list yet. Use \"Add to list\" on any movie or series.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(18.dp)
                    )
                }
            }
        } else {
            itemsIndexed(items, key = { _, it -> "${it.source.key}_${it.mediaType.apiValue}_${it.externalId}" }) { idx, item ->
                val itemKey = MediaKey(item.externalId, item.mediaType, item.source)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(liquid.segmentFill)
                        .border(0.5.dp, liquid.glassBorder, RoundedCornerShape(18.dp))
                        .clickable { onOpenDetail(item.externalId, item.mediaType, item.source) }
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(item.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            text = if (item.mediaType == MediaType.MOVIE) "Movie" else "Series",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (idx > 0) {
                        IconButton(onClick = {
                            val reordered = items.map { MediaKey(it.externalId, it.mediaType, it.source) }.toMutableList()
                            val moved = reordered.removeAt(idx)
                            reordered.add(idx - 1, moved)
                            scope.launch { libraryRepository.reorderCustomListItems(listId, reordered) }
                        }) {
                            Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move up")
                        }
                    }
                    if (idx < items.lastIndex) {
                        IconButton(onClick = {
                            val reordered = items.map { MediaKey(it.externalId, it.mediaType, it.source) }.toMutableList()
                            val moved = reordered.removeAt(idx)
                            reordered.add(idx + 1, moved)
                            scope.launch { libraryRepository.reorderCustomListItems(listId, reordered) }
                        }) {
                            Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move down")
                        }
                    }
                    IconButton(onClick = { scope.launch { libraryRepository.removeFromCustomList(listId, itemKey) } }) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Remove item")
                    }
                }
            }
        }
    }
}

@Composable
fun CalendarScreen(
    libraryRepository: LibraryRepository,
    onBack: () -> Unit,
    onOpenDetail: (Int, MediaType, CatalogSourceId) -> Unit
) {
    val events by libraryRepository.calendarEventsFlow.collectAsStateWithLifecycle(emptyList())
    val liquid = LocalKairoLiquid.current

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            LibraryTopBar(title = "Calendar", subtitle = "Upcoming saved releases & followed episodes", onBack = onBack)
        }
        if (events.isEmpty()) {
            item {
                KairoGlassSurface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp)) {
                    Text(
                        text = "Follow a series or save upcoming releases to build your personal release schedule.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(18.dp)
                    )
                }
            }
        } else {
            items(events, key = { "${it.source.key}_${it.externalId}_${it.seasonNumber}_${it.episodeNumber}_${it.rawDateString}" }) { ev ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(liquid.segmentFill)
                        .border(0.5.dp, liquid.glassBorder, RoundedCornerShape(18.dp))
                        .clickable { onOpenDetail(ev.externalId, ev.mediaType, ev.source) }
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(ev.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(ev.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = ev.date?.toString() ?: "TBD",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
fun ViewingInsightsScreen(
    libraryRepository: LibraryRepository,
    onBack: () -> Unit
) {
    val insights by libraryRepository.viewingInsightsFlow.collectAsStateWithLifecycle(ViewingInsights())

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            LibraryTopBar(title = "Viewing insights", subtitle = "Computed locally from your watch log", onBack = onBack)
        }
        item {
            KairoGlassSurface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp)) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Estimated watch time", style = MaterialTheme.typography.titleMedium)
                    Text("${insights.estimatedHours} hours (${insights.estimatedMinutes} minutes)", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
                    Text(
                        text = "${insights.totalMoviesWatched} films · ${insights.totalEpisodesWatched} episodes · ${insights.totalWatchEvents} diary logs",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (insights.itemsWithUnknownRuntime > 0) {
                        Text(
                            text = "${insights.itemsWithUnknownRuntime} logged item(s) had unknown runtime and were excluded from the estimate.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    insights.averagePersonalRating?.let { avg ->
                        Text(
                            text = "Average personal rating: ★ ${String.format(Locale.US, "%.2f", avg)} / 5.0",
                            style = MaterialTheme.typography.titleSmall
                        )
                    }
                }
            }
        }

        if (insights.topGenres.isNotEmpty()) {
            item {
                KairoGlassSurface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp)) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Top genres", style = MaterialTheme.typography.titleMedium)
                        val maxCount = insights.topGenres.maxOf { it.second }.coerceAtLeast(1)
                        insights.topGenres.forEach { (genre, count) ->
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(genre, style = MaterialTheme.typography.bodyMedium)
                                    Text("$count", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                }
                                LinearProgressIndicator(
                                    progress = { count.toFloat() / maxCount.toFloat() },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
