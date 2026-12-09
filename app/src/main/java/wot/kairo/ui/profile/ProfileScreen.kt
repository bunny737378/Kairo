package wot.kairo.ui.profile

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.Coil
import coil.annotation.ExperimentalCoilApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import wot.kairo.R
import wot.kairo.data.local.AvatarEmblem
import wot.kairo.data.local.AvatarShape
import wot.kairo.data.local.PosterDensity
import wot.kairo.data.local.ThemeMode
import wot.kairo.data.repository.BackupValidationResult
import wot.kairo.data.repository.ImportMode
import wot.kairo.ui.components.CustomizableLocalAvatar
import wot.kairo.ui.components.KairoGlassIconButton
import wot.kairo.ui.components.KairoGlassSurface
import wot.kairo.ui.components.KairoSegmentRow
import wot.kairo.ui.components.KairoSegmentedGroup
import wot.kairo.ui.theme.AvatarPalettes
import wot.kairo.ui.theme.LocalKairoLiquid

@OptIn(ExperimentalCoilApi::class)
@Composable
fun ProfileScreen(
    viewModel: ProfileViewModel,
    onOpenWatchlist: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenLists: () -> Unit,
    onOpenCalendar: () -> Unit,
    onOpenInsights: () -> Unit,
    onOpenNetworkDns: () -> Unit,
    onOpenAbout: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var showProfileEditor by remember { mutableStateOf(false) }
    var showAppearanceDialog by remember { mutableStateOf(false) }
    var showContentDialog by remember { mutableStateOf(false) }
    var showDataDialog by remember { mutableStateOf(false) }
    var showClearLibraryConfirm by remember { mutableStateOf(false) }
    var pendingImportJson by remember { mutableStateOf<String?>(null) }
    var importErrorMessage by remember { mutableStateOf<String?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val json = viewModel.generateBackupJson()
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(json.toByteArray(Charsets.UTF_8))
                        }
                    }
                }
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val raw = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    }.getOrNull()
                }.orEmpty()
                when (val check = viewModel.validateBackupJson(raw)) {
                    is BackupValidationResult.Valid -> pendingImportJson = raw
                    is BackupValidationResult.Invalid -> importErrorMessage = check.reason
                }
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .testTag("profile_screen"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // Compact Top Bar + Refined Local Profile Identity
        item(key = "profile_header") {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(
                    text = stringResource(R.string.profile_title),
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )

                KairoGlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CustomizableLocalAvatar(
                            shape = state.preferences.avatarShape,
                            emblem = state.preferences.avatarEmblem,
                            colorIndex = state.preferences.avatarColorIndex,
                            size = 60.dp
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = state.preferences.displayName,
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = stringResource(R.string.profile_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        KairoGlassIconButton(
                            onClick = { showProfileEditor = true },
                            icon = Icons.Rounded.Edit,
                            contentDescription = "Edit local profile",
                            modifier = Modifier.testTag("profile_edit_button")
                        )
                    }
                }
            }
        }

        // Optional transient status banner
        if (!state.statusBanner.isNullOrBlank()) {
            item(key = "profile_banner") {
                KairoGlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = state.statusBanner!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = viewModel::clearBanner) {
                            Text("Dismiss")
                        }
                    }
                }
            }
        }

        // Contained 3-Column Stats Strip (Watched / Saved / Estimated hours)
        item(key = "profile_stats") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                KairoGlassSurface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_stats_strip"),
                    shape = RoundedCornerShape(22.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 16.dp, horizontal = 10.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        StatColumn(
                            value = state.stats.watchedCount.toString(),
                            label = stringResource(R.string.profile_stat_watched),
                            modifier = Modifier.weight(1f)
                        )
                        StatColumn(
                            value = state.stats.savedCount.toString(),
                            label = stringResource(R.string.profile_stat_saved),
                            modifier = Modifier.weight(1f)
                        )
                        StatColumn(
                            value = "${state.stats.estimatedHours}h",
                            label = stringResource(R.string.profile_stat_hours),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                if (state.stats.hasUnknownRuntimes) {
                    Text(
                        text = stringResource(R.string.profile_hours_estimate_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
            }
        }

        // Your Library: 2-Column Shortcut Grid + Full-Width Viewing Insights
        item(key = "profile_library") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.library_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LibraryShortcutTile(
                        title = stringResource(R.string.library_watchlist),
                        subtitle = "${state.stats.savedCount} saved",
                        icon = Icons.Rounded.Bookmark,
                        onClick = onOpenWatchlist,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("library_tile_watchlist")
                    )
                    LibraryShortcutTile(
                        title = stringResource(R.string.library_history),
                        subtitle = "Watch log",
                        icon = Icons.Rounded.History,
                        onClick = onOpenHistory,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("library_tile_history")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LibraryShortcutTile(
                        title = stringResource(R.string.library_lists),
                        subtitle = "Custom collections",
                        icon = Icons.AutoMirrored.Rounded.FormatListBulleted,
                        onClick = onOpenLists,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("library_tile_lists")
                    )
                    LibraryShortcutTile(
                        title = stringResource(R.string.library_calendar),
                        subtitle = "Upcoming dates",
                        icon = Icons.Rounded.CalendarMonth,
                        onClick = onOpenCalendar,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("library_tile_calendar")
                    )
                }

                KairoSegmentedGroup {
                    KairoSegmentRow(
                        index = 0,
                        totalCount = 1,
                        title = stringResource(R.string.library_insights),
                        subtitle = "Top genres, ratings, and watch time",
                        leadingIcon = Icons.Rounded.Insights,
                        onClick = onOpenInsights,
                        modifier = Modifier.testTag("library_row_insights")
                    )
                }
            }
        }

        // Settings in YDS-Style Segmented Glass Rows (NO TMDB Token Row!)
        item(key = "profile_settings") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.settings_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )

                KairoSegmentedGroup {
                    KairoSegmentRow(
                        index = 0,
                        totalCount = 5,
                        title = stringResource(R.string.settings_appearance),
                        subtitle = "Theme, poster density, reduced motion",
                        leadingIcon = Icons.Rounded.Palette,
                        trailingText = state.preferences.themeMode.name.lowercase().replaceFirstChar { it.uppercase() },
                        onClick = { showAppearanceDialog = true },
                        modifier = Modifier.testTag("settings_row_appearance")
                    )
                    KairoSegmentRow(
                        index = 1,
                        totalCount = 5,
                        title = stringResource(R.string.settings_content),
                        subtitle = "Region, spoiler protection, episode specials",
                        leadingIcon = Icons.Rounded.Tune,
                        trailingText = state.preferences.preferredRegion,
                        onClick = { showContentDialog = true },
                        modifier = Modifier.testTag("settings_row_content")
                    )
                    KairoSegmentRow(
                        index = 2,
                        totalCount = 5,
                        title = stringResource(R.string.settings_network_dns),
                        subtitle = "In-app DNS-over-HTTPS and connectivity test",
                        leadingIcon = Icons.Rounded.Dns,
                        trailingText = state.preferences.dnsProvider.displayName,
                        onClick = onOpenNetworkDns,
                        modifier = Modifier.testTag("settings_row_network_dns")
                    )
                    KairoSegmentRow(
                        index = 3,
                        totalCount = 5,
                        title = stringResource(R.string.settings_data),
                        subtitle = "Export/import JSON backup, clear caches",
                        leadingIcon = Icons.Rounded.Storage,
                        onClick = { showDataDialog = true },
                        modifier = Modifier.testTag("settings_row_data")
                    )
                    KairoSegmentRow(
                        index = 4,
                        totalCount = 5,
                        title = stringResource(R.string.settings_about),
                        subtitle = "Catalog attributions, app ID, open-source licenses",
                        leadingIcon = Icons.Rounded.Info,
                        onClick = onOpenAbout,
                        modifier = Modifier.testTag("settings_row_about")
                    )
                }
            }
        }
    }

    // --- Local Profile Editor Dialog ---
    if (showProfileEditor) {
        var nameInput by remember(state.preferences.displayName) { mutableStateOf(state.preferences.displayName) }
        var shapeInput by remember(state.preferences.avatarShape) { mutableStateOf(state.preferences.avatarShape) }
        var emblemInput by remember(state.preferences.avatarEmblem) { mutableStateOf(state.preferences.avatarEmblem) }
        var colorInput by remember(state.preferences.avatarColorIndex) { mutableIntStateOf(state.preferences.avatarColorIndex) }

        AlertDialog(
            onDismissRequest = { showProfileEditor = false },
            title = { Text("Edit your space") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        CustomizableLocalAvatar(
                            shape = shapeInput,
                            emblem = emblemInput,
                            colorIndex = colorInput,
                            size = 76.dp
                        )
                    }
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it.take(40) },
                        label = { Text("Display name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Emblem", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AvatarEmblem.entries.forEach { emblem ->
                            FilterChip(
                                selected = emblemInput == emblem,
                                onClick = { emblemInput = emblem },
                                label = { Text(emblem.name.lowercase().replaceFirstChar { it.uppercase() }.take(5)) }
                            )
                        }
                    }
                    Text("Frame shape", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AvatarShape.entries.forEach { shape ->
                            FilterChip(
                                selected = shapeInput == shape,
                                onClick = { shapeInput = shape },
                                label = { Text(shape.name.lowercase().replaceFirstChar { it.uppercase() }.take(6)) }
                            )
                        }
                    }
                    Text("Tone", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        AvatarPalettes.forEachIndexed { idx, (_, accent) ->
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(accent)
                                    .then(
                                        if (colorInput == idx) Modifier.border(2.5.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                        else Modifier
                                    )
                                    .clickable { colorInput = idx }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.updateProfile(nameInput, shapeInput, emblemInput, colorInput)
                    showProfileEditor = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showProfileEditor = false }) { Text("Cancel") }
            }
        )
    }

    // --- Appearance Dialog ---
    if (showAppearanceDialog) {
        AlertDialog(
            onDismissRequest = { showAppearanceDialog = false },
            title = { Text("Appearance") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text("Theme", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = state.preferences.themeMode == mode,
                                onClick = { viewModel.updateThemeMode(mode) },
                                label = { Text(mode.name.lowercase().replaceFirstChar { it.uppercase() }) }
                            )
                        }
                    }
                    Text("Poster density", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PosterDensity.entries.forEach { density ->
                            FilterChip(
                                selected = state.preferences.posterDensity == density,
                                onClick = { viewModel.updatePosterDensity(density) },
                                label = { Text(density.name.lowercase().replaceFirstChar { it.uppercase() }) }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Reduced motion", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Disables spring scale and slide transitions",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = state.preferences.reducedMotion,
                            onCheckedChange = viewModel::updateReducedMotion
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAppearanceDialog = false }) { Text("Done") }
            }
        )
    }

    // --- Content Preferences Dialog ---
    if (showContentDialog) {
        val regions = listOf("US", "GB", "CA", "AU", "DE", "FR", "IN", "JP")
        AlertDialog(
            onDismissRequest = { showContentDialog = false },
            title = { Text("Content preferences") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text("Catalog region", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        regions.take(4).forEach { code ->
                            FilterChip(
                                selected = state.preferences.preferredRegion == code,
                                onClick = { viewModel.updateRegion(code) },
                                label = { Text(code) }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        regions.drop(4).forEach { code ->
                            FilterChip(
                                selected = state.preferences.preferredRegion == code,
                                onClick = { viewModel.updateRegion(code) },
                                label = { Text(code) }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Hide episode spoilers", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Conceals synopses of unwatched episodes",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = state.preferences.hideEpisodeSpoilers,
                            onCheckedChange = viewModel::updateHideEpisodeSpoilers
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Include specials in progress", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Counts Season 0 specials in series completion",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = state.preferences.includeSpecialsInProgress,
                            onCheckedChange = viewModel::updateIncludeSpecials
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showContentDialog = false }) { Text("Done") }
            }
        )
    }

    // --- Data & Storage Dialog ---
    if (showDataDialog) {
        AlertDialog(
            onDismissRequest = { showDataDialog = false },
            title = { Text("Data & storage") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Export your personal library to versioned JSON (compatible with older Kairo backups) or manage caches safely.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = {
                            showDataDialog = false
                            exportLauncher.launch("kairo-library-backup.json")
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Export library backup (JSON)") }

                    OutlinedButton(
                        onClick = {
                            showDataDialog = false
                            importLauncher.launch(arrayOf("application/json", "*/*"))
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Import library backup") }

                    OutlinedButton(
                        onClick = {
                            viewModel.clearNetworkCache {
                                val loader = Coil.imageLoader(context)
                                loader.memoryCache?.clear()
                                loader.diskCache?.clear()
                            }
                            showDataDialog = false
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Clear network & image cache") }

                    TextButton(
                        onClick = {
                            showDataDialog = false
                            showClearLibraryConfirm = true
                        },
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Clear personal library") }
                }
            },
            confirmButton = {
                TextButton(onClick = { showDataDialog = false }) { Text("Close") }
            }
        )
    }

    pendingImportJson?.let { raw ->
        AlertDialog(
            onDismissRequest = { pendingImportJson = null },
            title = { Text("Import Kairo backup") },
            text = { Text("Merge imported entries into your current library, or replace your library completely?") },
            confirmButton = {
                Button(onClick = {
                    viewModel.importBackupJson(raw, ImportMode.MERGE)
                    pendingImportJson = null
                }) { Text("Merge") }
            },
            dismissButton = {
                TextButton(onClick = {
                    viewModel.importBackupJson(raw, ImportMode.REPLACE)
                    pendingImportJson = null
                }) { Text("Replace") }
            }
        )
    }

    importErrorMessage?.let { msg ->
        AlertDialog(
            onDismissRequest = { importErrorMessage = null },
            title = { Text("Backup could not be imported") },
            text = { Text(msg) },
            confirmButton = {
                TextButton(onClick = { importErrorMessage = null }) { Text("OK") }
            }
        )
    }

    if (showClearLibraryConfirm) {
        AlertDialog(
            onDismissRequest = { showClearLibraryConfirm = false },
            title = { Text("Clear entire personal library?") },
            text = { Text("This removes your watchlist, watch history, notes, ratings, lists, and episode progress on this device. Export a JSON backup first if you want to keep a copy.") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.clearPersonalLibrary()
                        showClearLibraryConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Clear library") }
            },
            dismissButton = {
                TextButton(onClick = { showClearLibraryConfirm = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun StatColumn(
    value: String,
    label: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun LibraryShortcutTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val liquid = LocalKairoLiquid.current
    val shape = RoundedCornerShape(22.dp)
    Column(
        modifier = modifier
            .heightIn(min = 104.dp)
            .clip(shape)
            .background(liquid.segmentFill)
            .border(0.5.dp, liquid.glassBorder, shape)
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(Modifier.height(12.dp))
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
