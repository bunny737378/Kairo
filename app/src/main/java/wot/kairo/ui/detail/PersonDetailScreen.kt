package wot.kairo.ui.detail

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Person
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import wot.kairo.AppContainer
import wot.kairo.data.network.CatalogError
import wot.kairo.data.repository.CatalogResult
import wot.kairo.domain.model.CatalogSourceId
import wot.kairo.domain.model.MediaType
import wot.kairo.domain.model.PersonDetail
import wot.kairo.ui.components.KairoGlassIconButton
import wot.kairo.ui.components.KairoGlassSurface
import wot.kairo.ui.components.KairoInlineErrorCard
import wot.kairo.ui.components.RatingBadgePill
import wot.kairo.ui.theme.LocalKairoLiquid

@Composable
fun PersonDetailScreen(
    personId: Int,
    source: CatalogSourceId,
    container: AppContainer,
    onBack: () -> Unit,
    onOpenMedia: (Int, MediaType, CatalogSourceId) -> Unit,
    onOpenDnsSettings: () -> Unit
) {
    var loading by remember { mutableStateOf(true) }
    var person by remember { mutableStateOf<PersonDetail?>(null) }
    var error by remember { mutableStateOf<CatalogError?>(null) }
    var retryNonce by remember { mutableIntStateOf(0) }
    val liquid = LocalKairoLiquid.current

    LaunchedEffect(personId, source, retryNonce) {
        loading = true
        error = null
        when (val res = container.catalogRepository.getPersonDetail(personId, source)) {
            is CatalogResult.Success -> {
                person = res.data
                loading = false
            }
            is CatalogResult.Failure -> {
                error = res.error
                loading = false
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item(key = "person_back") {
            KairoGlassIconButton(
                onClick = onBack,
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Navigate back"
            )
        }

        if (loading) {
            item(key = "person_loading") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }
        } else if (error != null) {
            item(key = "person_error") {
                KairoInlineErrorCard(
                    error = error!!,
                    onRetry = { retryNonce++ },
                    onOpenDnsSettings = onOpenDnsSettings
                )
            }
        } else {
            val detail = person ?: return@LazyColumn
            item(key = "person_card") {
                KairoGlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(76.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                            contentAlignment = Alignment.Center
                        ) {
                            if (!detail.profileUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = detail.profileUrl,
                                    contentDescription = detail.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Icon(Icons.Rounded.Person, contentDescription = null, modifier = Modifier.size(34.dp))
                            }
                        }
                        Spacer(Modifier.width(16.dp))
                        Column {
                            Text(
                                text = detail.name,
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            val facts = listOfNotNull(
                                detail.country,
                                detail.birthday?.let { "Born $it" },
                                detail.deathday?.let { "Died $it" }
                            ).joinToString(" · ")
                            if (facts.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = facts,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            if (detail.credits.isNotEmpty()) {
                item(key = "person_credits_title") {
                    Text(
                        text = "Known series (${detail.credits.size})",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
                items(detail.credits, key = { "${it.source.key}_${it.externalId}" }) { credit ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(liquid.segmentFill)
                            .border(0.5.dp, liquid.glassBorder, RoundedCornerShape(18.dp))
                            .clickable { onOpenMedia(credit.externalId, credit.mediaType, credit.source) }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .width(50.dp)
                                .height(74.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            if (!credit.posterUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = credit.posterUrl,
                                    contentDescription = credit.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = credit.title,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val sub = listOfNotNull(credit.year, credit.roleLabel.takeIf { it.isNotBlank() }).joinToString(" · ")
                            if (sub.isNotBlank()) {
                                Text(
                                    text = sub,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        credit.voteAverage?.takeIf { it > 0.0 }?.let { score ->
                            RatingBadgePill(score = score)
                        }
                    }
                }
            }
        }
    }
}
