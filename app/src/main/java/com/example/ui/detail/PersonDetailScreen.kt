package com.example.ui.detail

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.UserPreferences
import com.example.data.local.UserPreferencesRepository
import com.example.data.repository.CatalogRepository
import com.example.domain.model.ApiResult
import com.example.domain.model.MediaType
import com.example.domain.model.PersonDetail
import com.example.domain.model.TmdbError
import com.example.ui.components.KairoAsyncArtwork
import com.example.ui.components.KairoInfoCard
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PersonDetailScreen(
    personId: Int,
    catalogRepo: CatalogRepository,
    prefsRepo: UserPreferencesRepository,
    onBack: () -> Unit,
    onOpenDetail: (Int, MediaType) -> Unit
) {
    val prefs by prefsRepo.preferencesFlow.collectAsStateWithLifecycle(initialValue = UserPreferences())
    val scope = rememberCoroutineScope()

    var person by remember(personId) { mutableStateOf<PersonDetail?>(null) }
    var isLoading by remember(personId) { mutableStateOf(true) }
    var error by remember(personId) { mutableStateOf<TmdbError?>(null) }
    var bioExpanded by remember(personId) { mutableStateOf(false) }
    var selectedTab by remember(personId) { mutableStateOf(MediaType.MOVIE) }

    fun load() {
        scope.launch {
            isLoading = true
            error = null
            when (val res = catalogRepo.getPersonDetail(personId)) {
                is ApiResult.Success -> {
                    person = res.data
                    if (res.data.movieCredits.isEmpty() && res.data.tvCredits.isNotEmpty()) {
                        selectedTab = MediaType.TV
                    }
                    isLoading = false
                }
                is ApiResult.Error -> {
                    error = res.error
                    isLoading = false
                }
            }
        }
    }

    LaunchedEffect(personId) { load() }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(person?.name ?: "Person") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("person_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Navigate back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground
                )
            )
        }
    ) { innerPadding ->
        when {
            isLoading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }
            person == null -> {
                Box(modifier = Modifier.padding(innerPadding).padding(20.dp)) {
                    KairoInfoCard(
                        title = "Couldn\u2019t load person",
                        body = error?.userMessage ?: "Unknown error",
                        actionLabel = "Retry",
                        onAction = { load() }
                    )
                }
            }
            else -> {
                val p = person!!
                val credits = if (selectedTab == MediaType.MOVIE) p.movieCredits else p.tvCredits
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    item(key = "person_header") {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            KairoAsyncArtwork(
                                url = prefs.imageConfig.profileUrl(p.profilePath),
                                mediaType = MediaType.PERSON,
                                contentDescription = "${p.name} portrait",
                                modifier = Modifier
                                    .size(96.dp)
                                    .clip(CircleShape)
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(p.name, style = MaterialTheme.typography.headlineSmall)
                                p.knownForDepartment?.let {
                                    Text(it, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                }
                                listOfNotNull(p.birthday, p.placeOfBirth).takeIf { it.isNotEmpty() }?.let { meta ->
                                    Text(
                                        text = meta.joinToString(" · "),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    p.biography?.let { bio ->
                        item(key = "person_bio") {
                            Column {
                                Text("Biography", style = MaterialTheme.typography.titleLarge)
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = bio,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = if (bioExpanded) Int.MAX_VALUE else 5,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (bio.length > 220) {
                                    TextButton(
                                        onClick = { bioExpanded = !bioExpanded },
                                        contentPadding = PaddingValues(0.dp)
                                    ) {
                                        Text(if (bioExpanded) "Show less" else "Read more")
                                    }
                                }
                            }
                        }
                    }

                    item(key = "person_tabs") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Filmography", style = MaterialTheme.typography.titleLarge)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = selectedTab == MediaType.MOVIE,
                                    onClick = { selectedTab = MediaType.MOVIE },
                                    label = { Text("Movies (${p.movieCredits.size})") },
                                    shape = RoundedCornerShape(50),
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                        containerColor = MaterialTheme.colorScheme.surfaceContainer
                                    ),
                                    border = null
                                )
                                FilterChip(
                                    selected = selectedTab == MediaType.TV,
                                    onClick = { selectedTab = MediaType.TV },
                                    label = { Text("Series (${p.tvCredits.size})") },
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
                    }

                    items(credits, key = { "credit_${it.mediaType}_${it.tmdbId}" }) { credit ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onOpenDetail(credit.tmdbId, credit.mediaType) }
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            KairoAsyncArtwork(
                                url = prefs.imageConfig.posterUrl(credit.posterPath, compact = true),
                                mediaType = credit.mediaType,
                                contentDescription = "${credit.title} poster",
                                modifier = Modifier
                                    .width(56.dp)
                                    .height(84.dp)
                                    .clip(RoundedCornerShape(10.dp))
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = credit.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val sub = listOfNotNull(credit.year, credit.role).joinToString(" · ")
                                if (sub.isNotBlank()) {
                                    Text(
                                        text = sub,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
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
