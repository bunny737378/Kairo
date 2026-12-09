package wot.kairo.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocalMovies
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import wot.kairo.data.local.AvatarEmblem
import wot.kairo.data.local.AvatarShape
import wot.kairo.data.network.CatalogError
import wot.kairo.domain.model.MediaSummary
import wot.kairo.domain.model.MediaType
import wot.kairo.ui.theme.AvatarPalettes
import wot.kairo.ui.theme.LocalKairoLiquid
import wot.kairo.ui.theme.LocalReducedMotion
import wot.kairo.ui.theme.SoftFrost
import wot.kairo.ui.theme.WarmCoral
import java.util.Locale

/**
 * Custom asymmetrical Kairo Aperture Mark: two sculpted film-frame blades around an open central aperture.
 * Matches the adaptive launcher icon geometry cleanly.
 */
@Composable
fun KairoApertureMark(
    modifier: Modifier = Modifier,
    size: Dp = 28.dp,
    primaryBladeColor: Color = MaterialTheme.colorScheme.onBackground,
    accentBladeColor: Color = MaterialTheme.colorScheme.primary
) {
    Canvas(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = "Kairo aperture emblem" }
    ) {
        val w = this.size.width
        val h = this.size.height
        val sx = w / 48f
        val sy = h / 48f

        // Left film-frame vertical blade with central aperture notch
        val leftBlade = Path().apply {
            moveTo(6f * sx, 4f * sy)
            lineTo(18.5f * sx, 4f * sy)
            lineTo(18.5f * sx, 21.5f * sy)
            lineTo(12.8f * sx, 26.5f * sy)
            lineTo(18.5f * sx, 31.5f * sy)
            lineTo(18.5f * sx, 44f * sy)
            lineTo(6f * sx, 44f * sy)
            close()
        }
        drawPath(path = leftBlade, color = primaryBladeColor)

        // Upper-right warm coral aperture blade
        val upperBlade = Path().apply {
            moveTo(23.5f * sx, 22.2f * sy)
            lineTo(36.2f * sx, 4.2f * sy)
            lineTo(43.5f * sx, 7.6f * sy)
            lineTo(31.2f * sx, 25.2f * sy)
            close()
        }
        drawPath(path = upperBlade, color = accentBladeColor)

        // Lower-right secondary film blade
        val lowerBlade = Path().apply {
            moveTo(25.8f * sx, 28.6f * sy)
            lineTo(33.0f * sx, 25.6f * sy)
            lineTo(43.5f * sx, 41.2f * sy)
            lineTo(35.4f * sx, 44.2f * sy)
            close()
        }
        drawPath(path = lowerBlade, color = primaryBladeColor.copy(alpha = 0.86f))
    }
}

/**
 * Translucent Liquid Cinema surface with cool charcoal fill, subtle specular sheen,
 * and crisp 0.5dp highlight border. Uses clean non-blur semi-opaque composition for crisp readability
 * across Android 8-16 and reduced-motion modes.
 */
@Composable
fun KairoGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    containerColor: Color = LocalKairoLiquid.current.glassFill,
    borderColor: Color = LocalKairoLiquid.current.glassBorder,
    content: @Composable () -> Unit
) {
    val liquid = LocalKairoLiquid.current
    Box(
        modifier = modifier
            .clip(shape)
            .background(containerColor)
            .background(
                Brush.verticalGradient(
                    colors = listOf(liquid.glassSheen, Color.Transparent)
                )
            )
            .border(width = 0.5.dp, color = borderColor, shape = shape)
    ) {
        content()
    }
}

@Composable
fun KairoGlassIconButton(
    onClick: () -> Unit,
    icon: ImageVector,
    contentDescription: String,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onSurface
) {
    val reducedMotion = LocalReducedMotion.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && !reducedMotion) 0.94f else 1f,
        animationSpec = spring(stiffness = 700f, dampingRatio = 0.72f),
        label = "glassIconScale"
    )

    KairoGlassSurface(
        modifier = modifier
            .size(48.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClickLabel = contentDescription,
                onClick = onClick
            ),
        shape = CircleShape
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(21.dp)
            )
        }
    }
}

/**
 * YDS-inspired segmented card container: individual lightly translucent rows separated
 * by 2.dp gaps instead of heavy dividers, with 22.dp outer corners and 6.dp inner junction corners.
 */
@Composable
fun KairoSegmentedGroup(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(2.dp),
        content = content
    )
}

fun segmentedItemShape(index: Int, count: Int): RoundedCornerShape {
    val outer = 22.dp
    val inner = 6.dp
    return when {
        count <= 1 -> RoundedCornerShape(outer)
        index == 0 -> RoundedCornerShape(topStart = outer, topEnd = outer, bottomStart = inner, bottomEnd = inner)
        index == count - 1 -> RoundedCornerShape(topStart = inner, topEnd = inner, bottomStart = outer, bottomEnd = outer)
        else -> RoundedCornerShape(inner)
    }
}

@Composable
fun KairoSegmentRow(
    index: Int,
    totalCount: Int,
    title: String,
    subtitle: String? = null,
    leadingIcon: ImageVector? = null,
    trailingText: String? = null,
    selected: Boolean = false,
    showChevron: Boolean = true,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    trailingContent: (@Composable () -> Unit)? = null
) {
    val liquid = LocalKairoLiquid.current
    val reducedMotion = LocalReducedMotion.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && onClick != null && !reducedMotion) 0.975f else 1f,
        animationSpec = spring(stiffness = 650f, dampingRatio = 0.78f),
        label = "segmentScale"
    )
    val shape = segmentedItemShape(index, totalCount)
    val fillColor = if (selected) liquid.segmentSelectedFill else liquid.segmentFill
    val borderColor = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f) else liquid.glassBorder

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 68.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(shape)
            .background(fillColor)
            .border(width = 0.5.dp, color = borderColor, shape = shape)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        role = Role.Button,
                        onClick = onClick
                    )
                } else Modifier
            )
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (leadingIcon != null) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.width(14.dp))
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (trailingContent != null) {
            Spacer(Modifier.width(10.dp))
            trailingContent()
        } else {
            if (!trailingText.isNullOrBlank()) {
                Spacer(Modifier.width(8.dp))
                Text(
                    text = trailingText,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (selected) {
                Spacer(Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "Selected",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            } else if (showChevron && onClick != null) {
                Spacer(Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

enum class KairoTopTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
) {
    HOME("Home", Icons.Rounded.Home, Icons.Outlined.Home, "dock_tab_home"),
    SEARCH("Search", Icons.Rounded.Search, Icons.Outlined.Search, "dock_tab_search"),
    PROFILE("Profile", Icons.Rounded.Person, Icons.Outlined.Person, "dock_tab_profile")
}

/**
 * Centered floating liquid-glass bottom dock with exactly 3 destinations (Home, Search, Profile).
 * Automatically hides when on nested screens or when the soft keyboard (IME) is open.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun KairoFloatingGlassDock(
    selectedTab: KairoTopTab,
    visible: Boolean,
    onSelectTab: (KairoTopTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val imeOpen = WindowInsets.isImeVisible
    val shouldShow = visible && !imeOpen
    val reducedMotion = LocalReducedMotion.current
    val liquid = LocalKairoLiquid.current

    AnimatedVisibility(
        visible = shouldShow,
        enter = if (reducedMotion) fadeIn(tween(1)) else fadeIn(tween(180)) + slideInVertically { it / 2 },
        exit = if (reducedMotion) fadeOut(tween(1)) else fadeOut(tween(140)) + slideOutVertically { it / 2 },
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            KairoGlassSurface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(66.dp)
                    .testTag("kairo_floating_dock"),
                shape = RoundedCornerShape(28.dp),
                containerColor = liquid.glassDockFill
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    KairoTopTab.entries.forEach { tab ->
                        val isSelected = tab == selectedTab
                        val interactionSource = remember { MutableInteractionSource() }
                        val pressed by interactionSource.collectIsPressedAsState()
                        val scale by animateFloatAsState(
                            targetValue = if (pressed && !reducedMotion) 0.96f else 1f,
                            animationSpec = spring(stiffness = 650f, dampingRatio = 0.78f),
                            label = "dockTabScale"
                        )

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                                .graphicsLayer { scaleX = scale; scaleY = scale }
                                .clip(RoundedCornerShape(22.dp))
                                .background(
                                    if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                                    else Color.Transparent
                                )
                                .then(
                                    if (isSelected) {
                                        Modifier.border(
                                            0.5.dp,
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.4f),
                                            RoundedCornerShape(22.dp)
                                        )
                                    } else Modifier
                                )
                                .clickable(
                                    interactionSource = interactionSource,
                                    indication = null,
                                    role = Role.Tab,
                                    onClick = { onSelectTab(tab) }
                                )
                                .testTag(tab.tag),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = if (isSelected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = tab.label,
                                    tint = if (isSelected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(21.dp)
                                )
                                Text(
                                    text = tab.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                    color = if (isSelected) MaterialTheme.colorScheme.onSurface
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun KairoFilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val liquid = LocalKairoLiquid.current
    Surface(
        onClick = onClick,
        modifier = modifier.heightIn(min = 40.dp),
        shape = RoundedCornerShape(20.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else liquid.glassFill,
        contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(
            width = 0.5.dp,
            color = if (selected) Color.Transparent else liquid.glassBorder
        )
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1
            )
        }
    }
}

@Composable
fun KairoSectionHeader(
    title: String,
    subtitle: String? = null,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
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
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (!actionLabel.isNullOrBlank() && onActionClick != null) {
            Surface(
                onClick = onActionClick,
                shape = RoundedCornerShape(16.dp),
                color = Color.Transparent,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = actionLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.width(3.dp))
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
}

/**
 * Hero editorial Spotlight card (244dp) with full-bleed backdrop, lower-left ink scrim,
 * concise factual metadata line, warm coral Details button, watchlist toggle, and manual page dots.
 */
@Composable
fun SpotlightFeatureCard(
    items: List<MediaSummary>,
    selectedIndex: Int,
    onSelectIndex: (Int) -> Unit,
    isSaved: Boolean,
    onOpenDetail: (MediaSummary) -> Unit,
    onToggleWatchlist: (MediaSummary) -> Unit,
    modifier: Modifier = Modifier
) {
    val item = items.getOrNull(selectedIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0))) ?: return
    val liquid = LocalKairoLiquid.current
    val shape = RoundedCornerShape(26.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .height(244.dp)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(0.5.dp, liquid.glassBorder, shape)
            .clickable { onOpenDetail(item) }
            .testTag("home_spotlight_card")
    ) {
        val artworkUrl = item.backdropUrl ?: item.posterUrl
        if (!artworkUrl.isNullOrBlank()) {
            AsyncImage(
                model = artworkUrl,
                contentDescription = "${item.title} spotlight artwork",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(
                            listOf(Color(0xFF1F2A3A), Color(0xFF10151E))
                        )
                    )
            )
        }

        // Rich lower-left ink scrim ensuring effortless foreground readability
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to liquid.spotlightScrimBase.copy(alpha = 0.14f),
                        0.42f to liquid.spotlightScrimBase.copy(alpha = 0.45f),
                        0.76f to liquid.spotlightScrimBase.copy(alpha = 0.86f),
                        1.0f to liquid.spotlightScrimBase.copy(alpha = 0.96f)
                    )
                )
        )

        // Manual page selector pills in top-right when multiple spotlight items exist
        if (items.size > 1) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(14.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0x8810151E))
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEachIndexed { idx, _ ->
                    val active = idx == selectedIndex
                    Box(
                        modifier = Modifier
                            .height(6.dp)
                            .width(if (active) 20.dp else 6.dp)
                            .clip(CircleShape)
                            .background(if (active) WarmCoral else SoftFrost.copy(alpha = 0.42f))
                            .clickable { onSelectIndex(idx) }
                    )
                }
            }
        }

        // Lower-left editorial stack
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(18.dp)
        ) {
            val typeLabel = if (item.mediaType == MediaType.MOVIE) "Movie" else "Series"
            val metaParts = buildList {
                add(typeLabel)
                item.year?.let { add(it) }
                item.voteAverage?.takeIf { it > 0.0 }?.let {
                    add("★ ${String.format(Locale.US, "%.1f", it)}")
                }
            }
            Text(
                text = metaParts.joinToString(" · "),
                style = MaterialTheme.typography.labelMedium,
                color = WarmCoral,
                maxLines = 1
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = item.title,
                style = MaterialTheme.typography.headlineMedium,
                color = SoftFrost,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(12.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = { onOpenDetail(item) },
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = WarmCoral,
                        contentColor = Color(0xFF26120C)
                    ),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("spotlight_details_button")
                ) {
                    Text(
                        text = "Details",
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                KairoGlassIconButton(
                    onClick = { onToggleWatchlist(item) },
                    icon = if (isSaved) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                    contentDescription = if (isSaved) "Remove from watchlist" else "Save to watchlist",
                    tint = if (isSaved) WarmCoral else SoftFrost,
                    modifier = Modifier.testTag("spotlight_watchlist_button")
                )
            }
        }
    }
}

/**
 * Clean 2:3 cinema poster card with zero overlaid button clutter on the artwork.
 */
@Composable
fun CinemaPosterCard(
    item: MediaSummary,
    width: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val liquid = LocalKairoLiquid.current
    Column(
        modifier = modifier
            .width(width)
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .border(0.5.dp, liquid.glassBorder, RoundedCornerShape(16.dp)),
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
                    contentDescription = "Poster placeholder",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.size(30.dp)
                )
            }
        }

        Spacer(Modifier.height(8.dp))
        Text(
            text = item.title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        val sub = buildList {
            item.year?.let { add(it) }
            item.voteAverage?.takeIf { it > 0.0 }?.let {
                add("★ ${String.format(Locale.US, "%.1f", it)}")
            } ?: add(if (item.mediaType == MediaType.MOVIE) "Film" else "Series")
        }.joinToString(" · ")
        if (sub.isNotBlank()) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = sub,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Refined geometric customizable local avatar (never a generic plain letter circle).
 */
@Composable
fun CustomizableLocalAvatar(
    shape: AvatarShape,
    emblem: AvatarEmblem,
    colorIndex: Int,
    size: Dp = 56.dp,
    modifier: Modifier = Modifier
) {
    val (bg, accent) = AvatarPalettes[colorIndex.coerceIn(0, AvatarPalettes.lastIndex)]
    val clipShape = when (shape) {
        AvatarShape.SQUIRCLE -> RoundedCornerShape(size * 0.32f)
        AvatarShape.CIRCLE -> CircleShape
        AvatarShape.ARCH -> RoundedCornerShape(topStart = size * 0.5f, topEnd = size * 0.5f, bottomStart = size * 0.18f, bottomEnd = size * 0.18f)
        AvatarShape.SHIELD -> RoundedCornerShape(topStart = size * 0.24f, topEnd = size * 0.24f, bottomStart = size * 0.5f, bottomEnd = size * 0.5f)
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(clipShape)
            .background(Brush.linearGradient(listOf(bg, bg.copy(alpha = 0.78f))))
            .border(1.dp, accent.copy(alpha = 0.45f), clipShape),
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .size(size * 0.56f)
                .semantics { contentDescription = "Local profile avatar" }
        ) {
            val w = this.size.width
            val h = this.size.height
            val cx = w / 2f
            val cy = h / 2f
            when (emblem) {
                AvatarEmblem.APERTURE -> {
                    val left = Path().apply {
                        moveTo(w * 0.14f, h * 0.10f)
                        lineTo(w * 0.40f, h * 0.10f)
                        lineTo(w * 0.40f, h * 0.45f)
                        lineTo(w * 0.28f, h * 0.55f)
                        lineTo(w * 0.40f, h * 0.65f)
                        lineTo(w * 0.40f, h * 0.90f)
                        lineTo(w * 0.14f, h * 0.90f)
                        close()
                    }
                    drawPath(left, SoftFrost)
                    val upper = Path().apply {
                        moveTo(w * 0.48f, h * 0.48f)
                        lineTo(w * 0.76f, h * 0.10f)
                        lineTo(w * 0.90f, h * 0.18f)
                        lineTo(w * 0.64f, h * 0.52f)
                        close()
                    }
                    drawPath(upper, accent)
                    val lower = Path().apply {
                        moveTo(w * 0.54f, h * 0.60f)
                        lineTo(w * 0.68f, h * 0.54f)
                        lineTo(w * 0.90f, h * 0.85f)
                        lineTo(w * 0.74f, h * 0.91f)
                        close()
                    }
                    drawPath(lower, SoftFrost.copy(alpha = 0.85f))
                }
                AvatarEmblem.REEL -> {
                    drawCircle(accent, radius = w * 0.42f, style = Stroke(width = w * 0.09f))
                    drawCircle(SoftFrost, radius = w * 0.11f)
                    val offsets = listOf(
                        Offset(cx, cy - h * 0.25f),
                        Offset(cx + w * 0.25f, cy),
                        Offset(cx, cy + h * 0.25f),
                        Offset(cx - w * 0.25f, cy)
                    )
                    offsets.forEach { drawCircle(SoftFrost.copy(alpha = 0.9f), radius = w * 0.07f, center = it) }
                }
                AvatarEmblem.PRISM -> {
                    val tri = Path().apply {
                        moveTo(cx, h * 0.10f)
                        lineTo(w * 0.88f, h * 0.86f)
                        lineTo(w * 0.12f, h * 0.86f)
                        close()
                    }
                    drawPath(tri, SoftFrost.copy(alpha = 0.92f), style = Stroke(width = w * 0.09f, cap = StrokeCap.Round))
                    drawLine(accent, Offset(cx, h * 0.34f), Offset(w * 0.70f, h * 0.76f), strokeWidth = w * 0.10f, cap = StrokeCap.Round)
                }
                AvatarEmblem.TICKET -> {
                    drawRoundRect(
                        color = accent,
                        topLeft = Offset(w * 0.10f, h * 0.24f),
                        size = androidx.compose.ui.geometry.Size(w * 0.80f, h * 0.52f),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.14f, w * 0.14f)
                    )
                    drawCircle(bg, radius = w * 0.11f, center = Offset(w * 0.10f, cy))
                    drawCircle(bg, radius = w * 0.11f, center = Offset(w * 0.90f, cy))
                    drawLine(SoftFrost, Offset(w * 0.32f, cy), Offset(w * 0.68f, cy), strokeWidth = w * 0.08f, cap = StrokeCap.Round)
                }
                AvatarEmblem.STARLIGHT -> {
                    val star = Path().apply {
                        moveTo(cx, h * 0.06f)
                        quadraticTo(cx, cy, w * 0.94f, cy)
                        quadraticTo(cx, cy, cx, h * 0.94f)
                        quadraticTo(cx, cy, w * 0.06f, cy)
                        quadraticTo(cx, cy, cx, h * 0.06f)
                        close()
                    }
                    drawPath(star, accent)
                    drawCircle(SoftFrost, radius = w * 0.10f, center = Offset(cx, cy))
                }
            }
        }
    }
}

@Composable
fun KairoInlineErrorCard(
    error: CatalogError,
    onRetry: () -> Unit,
    onOpenDnsSettings: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    KairoGlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(22.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (error.isDnsRelated) Icons.Rounded.Dns else Icons.Rounded.WifiOff,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = error.userMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (error.isRetryable) {
                    Button(
                        onClick = onRetry,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.heightIn(min = 44.dp)
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Retry")
                    }
                }
                if (error.isDnsRelated && onOpenDnsSettings != null) {
                    OutlinedButton(
                        onClick = onOpenDnsSettings,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.heightIn(min = 44.dp)
                    ) {
                        Text("Network & DNS")
                    }
                }
            }
        }
    }
}

@Composable
fun CinemaPosterPlaceholderRow(
    posterWidth: Dp,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        repeat(3) {
            Column(modifier = Modifier.width(posterWidth)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(2f / 3f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
                )
                Spacer(Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.75f)
                        .height(12.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                )
            }
        }
    }
}

@Composable
fun RatingBadgePill(
    score: Double,
    modifier: Modifier = Modifier
) {
    val liquid = LocalKairoLiquid.current
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.8f))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.Star,
            contentDescription = null,
            tint = liquid.goldAccent,
            modifier = Modifier.size(14.dp)
        )
        Text(
            text = String.format(Locale.US, "%.1f", score),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
