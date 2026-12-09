package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarHalf
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import com.example.data.local.AvatarShape
import com.example.domain.model.MediaSummary
import com.example.domain.model.MediaType
import com.example.domain.model.TmdbImageConfig
import com.example.ui.theme.KairoCoralAccent
import com.example.ui.theme.KairoMidnightBg
import com.example.ui.theme.KairoPrimaryText
import com.example.ui.theme.KairoRaisedSurface
import com.example.ui.theme.KairoRaisedSurfaceHigh
import com.example.ui.theme.KairoSecondaryText
import com.example.ui.theme.LocalReducedMotion

enum class TopDestination(
    val label: String,
    val testTag: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME("Home", "nav_tab_home", Icons.Rounded.Home, Icons.Outlined.Home),
    SEARCH("Search", "nav_tab_search", Icons.Rounded.Search, Icons.Outlined.Search),
    PROFILE("Profile", "nav_tab_profile", Icons.Rounded.Person, Icons.Outlined.Person)
}

/**
 * Custom abstract Kairo cinema-frame geometric mark.
 */
@Composable
fun KairoBrandMark(
    modifier: Modifier = Modifier,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    frameColor: Color = MaterialTheme.colorScheme.onBackground
) {
    Canvas(
        modifier = modifier
            .size(22.dp)
            .semantics { contentDescription = "Kairo emblem" }
    ) {
        val strokePx = size.minDimension * 0.11f
        drawRoundRect(
            color = accentColor,
            topLeft = Offset(strokePx / 2f, strokePx / 2f),
            size = Size(size.width - strokePx, size.height - strokePx),
            cornerRadius = CornerRadius(size.minDimension * 0.24f),
            style = Stroke(width = strokePx)
        )
        // Abstract aperture / K lines inside
        val leftX = size.width * 0.34f
        val topY = size.height * 0.28f
        val bottomY = size.height * 0.72f
        val midY = size.height * 0.50f
        val rightX = size.width * 0.68f
        drawLine(
            color = frameColor,
            start = Offset(leftX, topY),
            end = Offset(leftX, bottomY),
            strokeWidth = strokePx,
            cap = StrokeCap.Round
        )
        val kPath = Path().apply {
            moveTo(rightX, topY)
            lineTo(leftX + strokePx * 0.6f, midY)
            lineTo(rightX, bottomY)
        }
        drawPath(
            path = kPath,
            color = frameColor,
            style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

/**
 * Compact rounded floating bottom dock: 68dp high, 16dp side inset, respecting navigationBars inset.
 */
@Composable
fun KairoFloatingBottomDock(
    currentDestination: TopDestination,
    onSelect: (TopDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    val reducedMotion = LocalReducedMotion.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(68.dp)
                .testTag("kairo_bottom_dock"),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            tonalElevation = 6.dp,
            shadowElevation = 10.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                TopDestination.entries.forEach { destination ->
                    val isSelected = destination == currentDestination
                    val pillColor by animateColorAsState(
                        targetValue = if (isSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                        animationSpec = tween(if (reducedMotion) 0 else 180),
                        label = "dock_pill_${destination.name}"
                    )
                    val contentColor by animateColorAsState(
                        targetValue = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        animationSpec = tween(if (reducedMotion) 0 else 180),
                        label = "dock_content_${destination.name}"
                    )

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(pillColor)
                            .semantics {
                                selected = isSelected
                                contentDescription = destination.label
                            }
                            .clickable(role = Role.Tab) { onSelect(destination) }
                            .testTag(destination.testTag),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = if (isSelected) destination.selectedIcon else destination.unselectedIcon,
                            contentDescription = null,
                            tint = contentColor,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = destination.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = contentColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    actionLabel: String? = "See all",
    onActionClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (actionLabel != null && onActionClick != null) {
            TextButton(
                onClick = onActionClick,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("section_action_${title.lowercase().replace(" ", "_")}"),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
fun NeutralMediaPlaceholder(
    mediaType: MediaType,
    contentDescription: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = when (mediaType) {
                MediaType.MOVIE -> Icons.Rounded.Movie
                MediaType.TV -> Icons.Rounded.Tv
                MediaType.PERSON -> Icons.Rounded.Person
            },
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
            modifier = Modifier.size(32.dp)
        )
    }
}

@Composable
fun KairoAsyncArtwork(
    url: String?,
    mediaType: MediaType,
    contentDescription: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop
) {
    if (url.isNullOrBlank()) {
        NeutralMediaPlaceholder(mediaType = mediaType, contentDescription = contentDescription, modifier = modifier)
    } else {
        SubcomposeAsyncImage(
            model = url,
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = modifier,
            loading = {
                Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainerHigh))
            },
            error = {
                NeutralMediaPlaceholder(mediaType = mediaType, contentDescription = contentDescription, modifier = Modifier.fillMaxSize())
            }
        )
    }
}

/**
 * Clean 2:3 film shelf poster card (112-128dp wide) with restrained press scale and discreet bookmark button.
 */
@Composable
fun PosterRailCard(
    item: MediaSummary,
    imageConfig: TmdbImageConfig,
    isInWatchlist: Boolean,
    cardWidth: Dp = 124.dp,
    onClick: () -> Unit,
    onToggleWatchlist: () -> Unit,
    modifier: Modifier = Modifier
) {
    val reducedMotion = LocalReducedMotion.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && !reducedMotion) 0.96f else 1f,
        animationSpec = tween(140),
        label = "poster_press"
    )

    Column(
        modifier = modifier
            .width(cardWidth)
            .scale(scale)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .testTag("poster_card_${item.mediaType.apiValue}_${item.tmdbId}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceContainer)
        ) {
            KairoAsyncArtwork(
                url = imageConfig.posterUrl(item.posterPath, compact = cardWidth < 120.dp),
                mediaType = item.mediaType,
                contentDescription = "${item.title} poster",
                modifier = Modifier.fillMaxSize()
            )
            // Discreet bookmark button in top right corner
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(KairoMidnightBg.copy(alpha = 0.72f))
                    .clickable(
                        role = Role.Button,
                        onClickLabel = if (isInWatchlist) "Remove from watchlist" else "Add to watchlist",
                        onClick = onToggleWatchlist
                    )
                    .testTag("poster_bookmark_${item.tmdbId}"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isInWatchlist) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                    contentDescription = if (isInWatchlist) "Remove ${item.title} from watchlist" else "Save ${item.title} to watchlist",
                    tint = if (isInWatchlist) KairoCoralAccent else KairoPrimaryText,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = item.title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        val meta = listOfNotNull(
            item.year,
            when (item.mediaType) {
                MediaType.MOVIE -> "Movie"
                MediaType.TV -> "Series"
                MediaType.PERSON -> "Person"
            }
        ).joinToString(" · ")
        Text(
            text = meta,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Signature wide asymmetrical "Now Showing" editorial feature card.
 */
@Composable
fun NowShowingFeatureCard(
    items: List<MediaSummary>,
    selectedIndex: Int,
    onSelectIndex: (Int) -> Unit,
    imageConfig: TmdbImageConfig,
    isInWatchlist: Boolean,
    onOpenDetail: (MediaSummary) -> Unit,
    onToggleWatchlist: (MediaSummary) -> Unit,
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) return
    val safeIndex = selectedIndex.coerceIn(0, items.lastIndex)
    val item = items[safeIndex]

    Column(modifier = modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(bottom = 10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
            )
            Text(
                text = "NOW SHOWING",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(228.dp)
                .clip(RoundedCornerShape(24.dp))
                .clickable { onOpenDetail(item) }
                .testTag("now_showing_card"),
            shape = RoundedCornerShape(24.dp),
            color = KairoRaisedSurface
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Backdrop anchored to right & top for asymmetrical framing
                KairoAsyncArtwork(
                    url = imageConfig.backdropUrl(item.backdropPath ?: item.posterPath),
                    mediaType = item.mediaType,
                    contentDescription = "${item.title} backdrop",
                    modifier = Modifier
                        .fillMaxWidth(0.78f)
                        .fillMaxHeight()
                        .align(Alignment.CenterEnd)
                )

                // Restrained left & bottom scrim preserving dark safe zone for text
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                0.0f to KairoMidnightBg,
                                0.36f to KairoMidnightBg.copy(alpha = 0.94f),
                                0.65f to KairoMidnightBg.copy(alpha = 0.45f),
                                1.0f to Color.Transparent
                            )
                        )
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.0f to Color.Transparent,
                                0.55f to KairoMidnightBg.copy(alpha = 0.25f),
                                1.0f to KairoMidnightBg.copy(alpha = 0.88f)
                            )
                        )
                )

                // Left-anchored editorial metadata & actions
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(0.68f)
                        .padding(18.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        val metaLine = buildList {
                            item.year?.let { add(it) }
                            add(if (item.mediaType == MediaType.TV) "Series" else "Movie")
                            item.formattedScore?.let { add("TMDB $it") }
                        }.joinToString(" · ")
                        Text(
                            text = metaLine,
                            style = MaterialTheme.typography.labelMedium,
                            color = KairoCoralAccent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.headlineMedium,
                            color = KairoPrimaryText,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (item.overview.isNotBlank()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = item.overview,
                                style = MaterialTheme.typography.bodySmall,
                                color = KairoSecondaryText,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { onOpenDetail(item) },
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = KairoCoralAccent,
                                contentColor = KairoMidnightBg
                            ),
                            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
                            modifier = Modifier
                                .height(40.dp)
                                .testTag("now_showing_details_button")
                        ) {
                            Text(text = "Details", style = MaterialTheme.typography.labelLarge)
                        }
                        Surface(
                            shape = CircleShape,
                            color = KairoRaisedSurface.copy(alpha = 0.88f),
                            modifier = Modifier.size(40.dp)
                        ) {
                            IconButton(
                                onClick = { onToggleWatchlist(item) },
                                modifier = Modifier.testTag("now_showing_bookmark_button")
                            ) {
                                Icon(
                                    imageVector = if (isInWatchlist) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                                    contentDescription = if (isInWatchlist) "Remove from watchlist" else "Save to watchlist",
                                    tint = if (isInWatchlist) KairoCoralAccent else KairoPrimaryText,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Manual selectable indicators (strictly no auto-rotation)
        if (items.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEachIndexed { index, media ->
                    val active = index == safeIndex
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 4.dp)
                            .height(24.dp)
                            .clickable(role = Role.Tab) { onSelectIndex(index) }
                            .semantics {
                                selected = active
                                contentDescription = "Show featured item ${index + 1}: ${media.title}"
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .height(6.dp)
                                .width(if (active) 22.dp else 6.dp)
                                .clip(CircleShape)
                                .background(
                                    if (active) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                                )
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SkeletonPulseAlpha(): Float {
    val reducedMotion = LocalReducedMotion.current
    if (reducedMotion) return 0.5f
    val transition = rememberInfiniteTransition(label = "skeleton_pulse")
    val alpha by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.72f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "skeleton_alpha"
    )
    return alpha
}

@Composable
fun HeroSkeletonPlaceholder(modifier: Modifier = Modifier) {
    val alpha = SkeletonPulseAlpha()
    Column(modifier = modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
        Box(
            modifier = Modifier
                .width(120.dp)
                .height(14.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = alpha))
        )
        Spacer(modifier = Modifier.height(10.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(228.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(MaterialTheme.colorScheme.surfaceContainer.copy(alpha = alpha))
        )
    }
}

@Composable
fun PosterRailSkeleton(cardWidth: Dp = 124.dp) {
    val alpha = SkeletonPulseAlpha()
    LazyRow(
        contentPadding = PaddingValues(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(4) {
            Column(modifier = Modifier.width(cardWidth)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(2f / 3f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainer.copy(alpha = alpha))
                )
                Spacer(modifier = Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.8f)
                        .height(14.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = alpha))
                )
                Spacer(modifier = Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.5f)
                        .height(12.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = alpha * 0.8f))
                )
            }
        }
    }
}

@Composable
fun LocalProfileAvatar(
    displayName: String,
    shape: AvatarShape,
    colorIndex: Int,
    size: Dp = 56.dp,
    modifier: Modifier = Modifier
) {
    val initial = displayName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "M"
    // Derived strictly from Kairo's 5-color Midnight Screening Room palette
    val tones = listOf(
        KairoCoralAccent to KairoMidnightBg,
        KairoRaisedSurfaceHigh to KairoPrimaryText,
        KairoSecondaryText to KairoMidnightBg,
        KairoCoralAccent.copy(alpha = 0.25f) to KairoCoralAccent,
        KairoPrimaryText to KairoMidnightBg
    )
    val (bg, fg) = tones[colorIndex.coerceIn(0, tones.lastIndex)]
    val clipShape = when (shape) {
        AvatarShape.CIRCLE -> CircleShape
        AvatarShape.ROUNDED_SQUARE -> RoundedCornerShape(16.dp)
        AvatarShape.ARCH -> RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp, bottomStart = 10.dp, bottomEnd = 10.dp)
        AvatarShape.DIAMOND -> RoundedCornerShape(topStart = 22.dp, topEnd = 6.dp, bottomStart = 6.dp, bottomEnd = 22.dp)
    }
    Box(
        modifier = modifier
            .size(size)
            .clip(clipShape)
            .background(bg)
            .semantics { contentDescription = "Profile avatar for $displayName" },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = initial,
            style = MaterialTheme.typography.headlineMedium,
            color = fg
        )
    }
}

@Composable
fun HalfStarRatingBar(
    rating: Float?,
    onRatingSelected: (Float?) -> Unit,
    modifier: Modifier = Modifier
) {
    val current = rating ?: 0f
    Column(modifier = modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            for (star in 1..5) {
                val icon = when {
                    current >= star -> Icons.Rounded.Star
                    current >= star - 0.5f -> Icons.Rounded.StarHalf
                    else -> Icons.Rounded.StarOutline
                }
                IconButton(
                    onClick = {
                        // Tapping a star cycles: full -> half -> full, or sets full if lower
                        val next = when {
                            current == star.toFloat() -> star - 0.5f
                            current == star - 0.5f -> star.toFloat()
                            else -> star.toFloat()
                        }
                        onRatingSelected(next)
                    },
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("rating_star_$star")
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = "Rate $star stars",
                        tint = if (current >= star - 0.5f) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
            if (rating != null && rating > 0f) {
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = String.format(java.util.Locale.US, "%.1f", rating),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                TextButton(
                    onClick = { onRatingSelected(null) },
                    modifier = Modifier.testTag("rating_clear_button")
                ) {
                    Text("Clear", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
fun KairoInfoCard(
    title: String,
    body: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.height(14.dp))
                Button(
                    onClick = onAction,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier.testTag("info_card_action_${actionLabel.lowercase().replace(" ", "_")}")
                ) {
                    Text(actionLabel, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}
