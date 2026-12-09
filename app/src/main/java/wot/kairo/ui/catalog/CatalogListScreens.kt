package wot.kairo.ui.catalog

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.first
import wot.kairo.AppContainer
import wot.kairo.BuildConfig
import wot.kairo.R
import wot.kairo.data.network.CatalogError
import wot.kairo.data.repository.CatalogResult
import wot.kairo.domain.model.CatalogSourceId
import wot.kairo.domain.model.MediaSummary
import wot.kairo.domain.model.MediaType
import wot.kairo.ui.components.CinemaPosterCard
import wot.kairo.ui.components.KairoApertureMark
import wot.kairo.ui.components.KairoGlassIconButton
import wot.kairo.ui.components.KairoGlassSurface
import wot.kairo.ui.components.KairoInlineErrorCard
import wot.kairo.ui.components.KairoSegmentRow
import wot.kairo.ui.components.KairoSegmentedGroup

@Composable
fun CatalogGridScreen(
    feedType: String,
    title: String,
    genreName: String? = null,
    container: AppContainer,
    onBack: () -> Unit,
    onOpenDetail: (Int, MediaType, CatalogSourceId) -> Unit,
    onOpenDnsSettings: () -> Unit
) {
    var items by remember { mutableStateOf<List<MediaSummary>>(emptyList()) }
    var page by remember { mutableIntStateOf(1) }
    var isLoading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<CatalogError?>(null) }
    var canLoadMore by remember { mutableStateOf(feedType == "popular_movies" || feedType == "popular_series") }

    LaunchedEffect(feedType, genreName, page) {
        isLoading = true
        error = null
        val region = container.preferencesRepository.preferencesFlow.first().preferredRegion
        val result = when {
            !genreName.isNullOrBlank() -> container.catalogRepository.getGenreTitles(genreName, region, page)
            feedType == "trending" -> container.catalogRepository.getTrending(region, forceRefresh = false)
            feedType == "popular_movies" -> container.catalogRepository.getPopularMovies(region, page = page, forceRefresh = page > 1)
            feedType == "popular_series" -> container.catalogRepository.getPopularSeries(page = page, forceRefresh = page > 1)
            feedType == "coming_soon" -> container.catalogRepository.getComingSoon(region, forceRefresh = false)
            else -> container.catalogRepository.getTrending(region, forceRefresh = false)
        }
        when (result) {
            is CatalogResult.Success -> {
                items = (items + result.data).distinctBy { it.key }
                if (result.data.isEmpty()) canLoadMore = false
                isLoading = false
            }
            is CatalogResult.Failure -> {
                if (items.isEmpty() && !result.cachedFallback.isNullOrEmpty()) {
                    items = result.cachedFallback
                }
                error = result.error
                isLoading = false
            }
        }
    }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 112.dp),
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 40.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                KairoGlassIconButton(
                    onClick = onBack,
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Navigate back"
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
        }

        if (isLoading && items.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Box(modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }
        } else if (error != null && items.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                KairoInlineErrorCard(
                    error = error!!,
                    onRetry = { page = 1 },
                    onOpenDnsSettings = onOpenDnsSettings
                )
            }
        } else {
            items(items, key = { it.key.storageKey }) { media ->
                CinemaPosterCard(
                    item = media,
                    width = 120.dp,
                    onClick = { onOpenDetail(media.externalId, media.mediaType, media.source) }
                )
            }
            if (canLoadMore && !isLoading) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Button(
                        onClick = { page++ },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Load more") }
                }
            }
        }
    }
}

@Composable
fun AboutKairoScreen(onBack: () -> Unit) {
    val context = LocalContext.current

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                KairoGlassIconButton(
                    onClick = onBack,
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Navigate back"
                )
                Text(
                    text = "About Kairo",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
        }

        item {
            KairoGlassSurface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp)) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    KairoApertureMark(size = 52.dp)
                    Text("Kairo", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        text = "Version ${BuildConfig.VERSION_NAME} · ${BuildConfig.APPLICATION_ID}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "A calm, local-first cinema & series tracker. No account or API token required.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Catalog data sources", style = MaterialTheme.typography.titleMedium)
                KairoSegmentedGroup {
                    KairoSegmentRow(
                        index = 0,
                        totalCount = 2,
                        title = "TVmaze Public API (CC BY-SA 4.0)",
                        subtitle = stringResource(R.string.attribution_tvmaze),
                        showChevron = false,
                        onClick = {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.tvmaze.com/api")))
                            }
                        },
                        trailingContent = {
                            Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = "Open TVmaze", tint = MaterialTheme.colorScheme.primary)
                        }
                    )
                    KairoSegmentRow(
                        index = 1,
                        totalCount = 2,
                        title = "Apple iTunes Search API",
                        subtitle = stringResource(R.string.attribution_itunes),
                        showChevron = false,
                        onClick = {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://developer.apple.com/library/archive/documentation/AudioVideo/Conceptual/iTuneSearchAPI/index.html")))
                            }
                        },
                        trailingContent = {
                            Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = "Open iTunes API documentation", tint = MaterialTheme.colorScheme.primary)
                        }
                    )
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Open-source libraries", style = MaterialTheme.typography.titleMedium)
                val libs = listOf(
                    "Jetpack Compose, Room, DataStore & Navigation" to "Apache License 2.0",
                    "Kotlin Coroutines" to "Apache License 2.0",
                    "OkHttp, OkHttp DNS-over-HTTPS & Retrofit" to "Apache License 2.0",
                    "Moshi JSON" to "Apache License 2.0",
                    "Coil Image Loader" to "Apache License 2.0",
                    "Manrope Typeface" to "SIL Open Font License 1.1"
                )
                KairoSegmentedGroup {
                    libs.forEachIndexed { idx, (name, license) ->
                        KairoSegmentRow(
                            index = idx,
                            totalCount = libs.size,
                            title = name,
                            subtitle = license,
                            showChevron = false
                        )
                    }
                }
            }
        }
    }
}
