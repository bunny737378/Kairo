package com.example.ui.catalog

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.R
import com.example.data.local.UserPreferences
import com.example.data.local.UserPreferencesRepository
import com.example.data.repository.CatalogRepository
import com.example.data.repository.FeedSection
import com.example.data.repository.LibraryRepository
import com.example.domain.model.ApiResult
import com.example.domain.model.MediaKey
import com.example.domain.model.MediaSummary
import com.example.domain.model.MediaType
import com.example.domain.model.TmdbError
import com.example.ui.components.KairoBrandMark
import com.example.ui.components.KairoInfoCard
import com.example.ui.components.PosterRailCard
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaginatedCatalogGridScreen(
    title: String,
    catalogRepo: CatalogRepository,
    libraryRepo: LibraryRepository,
    prefsRepo: UserPreferencesRepository,
    feedSection: FeedSection? = null,
    genreId: Int? = null,
    genreMediaType: MediaType = MediaType.MOVIE,
    onBack: () -> Unit,
    onOpenDetail: (Int, MediaType) -> Unit
) {
    val prefs by prefsRepo.preferencesFlow.collectAsStateWithLifecycle(initialValue = UserPreferences())
    val watchlistKeys by libraryRepo.watchlistKeysFlow.collectAsStateWithLifecycle(initialValue = emptySet())
    val scope = rememberCoroutineScope()

    var items by remember { mutableStateOf<List<MediaSummary>>(emptyList()) }
    var page by remember { mutableIntStateOf(1) }
    var totalPages by remember { mutableIntStateOf(1) }
    var isLoading by remember { mutableStateOf(true) }
    var isLoadingMore by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<TmdbError?>(null) }

    fun fetchPage(targetPage: Int) {
        scope.launch {
            if (targetPage == 1) isLoading = true else isLoadingMore = true
            error = null
            val res = when {
                feedSection != null -> catalogRepo.getFeedSection(feedSection, page = targetPage, forceRefresh = targetPage == 1)
                genreId != null -> catalogRepo.discoverByGenre(genreId, genreMediaType, page = targetPage)
                else -> ApiResult.Error(TmdbError.Unknown("Invalid catalog query"))
            }
            when (res) {
                is ApiResult.Success -> {
                    items = if (targetPage == 1) res.data.items else (items + res.data.items).distinctBy { "${it.mediaType}_${it.tmdbId}" }
                    page = res.data.page
                    totalPages = res.data.totalPages
                }
                is ApiResult.Error -> error = res.error
            }
            isLoading = false
            isLoadingMore = false
        }
    }

    LaunchedEffect(feedSection, genreId, genreMediaType) { fetchPage(1) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(title) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Navigate back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        }
    ) { innerPadding ->
        when {
            isLoading -> {
                Box(modifier = Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }
            error != null && items.isEmpty() -> {
                Box(modifier = Modifier.padding(innerPadding).padding(20.dp)) {
                    KairoInfoCard(
                        title = "Couldn\u2019t load titles",
                        body = error!!.userMessage,
                        actionLabel = "Retry",
                        onAction = { fetchPage(1) }
                    )
                }
            }
            else -> {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 112.dp),
                    modifier = Modifier.fillMaxSize().padding(innerPadding),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    items(items, key = { "grid_${it.mediaType}_${it.tmdbId}" }) { item ->
                        PosterRailCard(
                            item = item,
                            imageConfig = prefs.imageConfig,
                            isInWatchlist = MediaKey(item.tmdbId, item.mediaType) in watchlistKeys,
                            onClick = { onOpenDetail(item.tmdbId, item.mediaType) },
                            onToggleWatchlist = { scope.launch { libraryRepo.toggleWatchlist(item) } }
                        )
                    }
                    if (page < totalPages) {
                        item(span = { GridItemSpan(maxLineSpan) }, key = "grid_more") {
                            Box(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                                if (isLoadingMore) {
                                    CircularProgressIndicator(modifier = Modifier.size(26.dp))
                                } else {
                                    TextButton(onClick = { fetchPage(page + 1) }) {
                                        Text("Load more")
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutKairoScreen(onBack: () -> Unit) {
    val context = LocalContext.current

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("About Kairo") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("about_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Navigate back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                KairoBrandMark(modifier = Modifier.size(32.dp))
                Column {
                    Text("Kairo", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        text = "Version ${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Privacy & local data", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Kairo has no account system, cloud backend, analytics, or third-party tracking. " +
                            "Your watchlist, history, notes, personal ratings, custom lists, and episode progress stay strictly on this device. " +
                            "Catalog metadata requests are sent directly from your device to TMDB using your own API Read Access Token.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Required TMDB Attribution block
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth().testTag("about_tmdb_attribution")
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_tmdb_logo),
                        contentDescription = "The Movie Database (TMDB) logo",
                        modifier = Modifier.height(30.dp)
                    )
                    Text(
                        text = "This product uses the TMDB API but is not endorsed or certified by TMDB.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    OutlinedButton(
                        onClick = {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.themoviedb.org/"))
                            runCatching { context.startActivity(intent) }
                        },
                        shape = RoundedCornerShape(50)
                    ) {
                        Text("Visit themoviedb.org")
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                }
            }

            // Open-source licenses summary
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Open-source licenses", style = MaterialTheme.typography.titleMedium)
                    val libs = listOf(
                        "Jetpack Compose, Room, DataStore, Navigation (Apache 2.0)",
                        "Kotlin & Kotlinx Coroutines (Apache 2.0)",
                        "Retrofit, OkHttp, Moshi (Apache 2.0)",
                        "Coil Image Loader (Apache 2.0)",
                        "Manrope Typeface (SIL Open Font License 1.1)"
                    )
                    libs.forEach { lib ->
                        Text(
                            text = "• $lib",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
