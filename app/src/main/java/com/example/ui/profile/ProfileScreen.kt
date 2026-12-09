package com.example.ui.profile

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.Coil
import com.example.data.local.AvatarShape
import com.example.data.local.PosterDensity
import com.example.data.local.ThemeMode
import com.example.data.repository.ImportMode
import com.example.ui.components.LocalProfileAvatar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    viewModel: ProfileViewModel,
    listState: LazyListState,
    onOpenWatchlist: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenLists: () -> Unit,
    onOpenCalendar: () -> Unit,
    onOpenInsights: () -> Unit,
    onOpenTmdbConnection: () -> Unit,
    onOpenAbout: () -> Unit
) {
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val isTmdbConnected by viewModel.isTmdbConnected.collectAsStateWithLifecycle()
    val stats by viewModel.stats.collectAsStateWithLifecycle()
    val counts by viewModel.libraryCounts.collectAsStateWithLifecycle()
    val pendingImport by viewModel.pendingImportBackup.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var showEditProfileSheet by remember { mutableStateOf(false) }
    var showAppearanceSheet by remember { mutableStateOf(false) }
    var showContentPrefsSheet by remember { mutableStateOf(false) }
    var showClearLibraryConfirm by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val result = runCatching {
                    val json = viewModel.generateExportJson()
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(json.toByteArray(Charsets.UTF_8))
                        } ?: error("Could not open file for writing")
                    }
                }
                snackbarHostState.showSnackbar(
                    if (result.isSuccess) "Library exported (TMDB token excluded)."
                    else "Export failed: ${result.exceptionOrNull()?.message ?: "unknown error"}"
                )
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val raw = runCatching {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                    }
                }.getOrNull()
                if (raw != null) {
                    viewModel.validateImportJson(raw)
                } else {
                    snackbarHostState.showSnackbar("Could not read selected file.")
                }
            }
        }
    }

    LaunchedEffect(statusMessage) {
        statusMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearStatusMessage()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .testTag("profile_list"),
            contentPadding = PaddingValues(top = 16.dp, bottom = 116.dp, start = 20.dp, end = 20.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            // Header: Your space + local avatar + stats strip
            item(key = "profile_header") {
                Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                    Column {
                        Text(
                            text = "Your space",
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.semantics { heading() }
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "A little corner for everything you watch.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        LocalProfileAvatar(
                            displayName = prefs.displayName,
                            shape = prefs.avatarShape,
                            colorIndex = prefs.avatarColorIndex,
                            size = 60.dp
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = prefs.displayName,
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Local profile on this device",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedButton(
                            onClick = { showEditProfileSheet = true },
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.testTag("profile_edit_button")
                        ) {
                            Text("Edit", style = MaterialTheme.typography.labelLarge)
                        }
                    }

                    // Single raised rounded stats strip
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(vertical = 16.dp, horizontal = 12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                StatColumn(value = "${stats.watchedCount}", label = "Watched", tag = "stat_watched")
                                StatColumn(value = "${stats.watchlistCount}", label = "Watchlist", tag = "stat_watchlist")
                                StatColumn(value = "${stats.estimatedHours}", label = "Est. hours", tag = "stat_hours")
                            }
                            if (stats.hasUnknownRuntimes) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "Hours estimated from known runtimes only.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.align(Alignment.CenterHorizontally)
                                )
                            }
                        }
                    }
                }
            }

            // Your library: 2-column action tiles + Viewing insights row
            item(key = "profile_library") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Your library",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        LibraryTile(
                            title = "Watchlist",
                            countText = "${counts.watchlistCount} saved",
                            icon = Icons.Rounded.Bookmark,
                            onClick = onOpenWatchlist,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("tile_watchlist")
                        )
                        LibraryTile(
                            title = "History",
                            countText = "${counts.historyCount} logged",
                            icon = Icons.Rounded.History,
                            onClick = onOpenHistory,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("tile_history")
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        LibraryTile(
                            title = "Your lists",
                            countText = "${counts.listsCount} lists",
                            icon = Icons.Rounded.FormatListBulleted,
                            onClick = onOpenLists,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("tile_lists")
                        )
                        LibraryTile(
                            title = "Calendar",
                            countText = "${counts.calendarCount} dates",
                            icon = Icons.Rounded.CalendarMonth,
                            onClick = onOpenCalendar,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("tile_calendar")
                        )
                    }

                    // Smaller Viewing insights row below
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { onOpenInsights() }
                            .testTag("tile_insights")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Insights,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Viewing insights", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Hours, top genres, and personal ratings",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Settings grouped into coherent rounded sections
            item(key = "profile_settings_catalog") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Settings",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )

                    // 1. TMDB Connection
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        SettingsActionRow(
                            icon = Icons.Rounded.Key,
                            title = "TMDB connection",
                            subtitle = if (isTmdbConnected) "Connected · Catalog active" else "Not connected · Tap to add token",
                            badgeText = if (isTmdbConnected) "Connected" else "Setup",
                            badgeActive = isTmdbConnected,
                            onClick = onOpenTmdbConnection,
                            modifier = Modifier.testTag("settings_tmdb_connection")
                        )
                    }

                    // 2. Appearance & 3. Content preferences
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            SettingsActionRow(
                                icon = Icons.Rounded.Palette,
                                title = "Appearance",
                                subtitle = "${prefs.themeMode.name.lowercase().replaceFirstChar { it.uppercase() }} · ${prefs.posterDensity.name.lowercase().replaceFirstChar { it.uppercase() }} posters",
                                onClick = { showAppearanceSheet = true },
                                modifier = Modifier.testTag("settings_appearance")
                            )
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                            SettingsActionRow(
                                icon = Icons.Rounded.Tune,
                                title = "Content preferences",
                                subtitle = "${prefs.preferredLanguage} · ${prefs.preferredRegion} · Spoilers ${if (prefs.hideEpisodeSpoilers) "hidden" else "shown"}",
                                onClick = { showContentPrefsSheet = true },
                                modifier = Modifier.testTag("settings_content_preferences")
                            )
                        }
                    }

                    // 4. Data & storage
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            SettingsActionRow(
                                icon = Icons.Rounded.FileUpload,
                                title = "Export library backup",
                                subtitle = "Versioned JSON · Excludes TMDB token",
                                onClick = { exportLauncher.launch("kairo_backup_v1.json") },
                                modifier = Modifier.testTag("settings_export_library")
                            )
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                            SettingsActionRow(
                                icon = Icons.Rounded.FileDownload,
                                title = "Import library backup",
                                subtitle = "Validate JSON and merge or replace",
                                onClick = { importLauncher.launch(arrayOf("application/json", "text/plain")) },
                                modifier = Modifier.testTag("settings_import_library")
                            )
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                            SettingsActionRow(
                                icon = Icons.Rounded.Storage,
                                title = "Clear image cache",
                                subtitle = "Frees cached artwork without touching your library",
                                onClick = {
                                    scope.launch {
                                        withContext(Dispatchers.IO) {
                                            val loader = Coil.imageLoader(context)
                                            loader.memoryCache?.clear()
                                            loader.diskCache?.clear()
                                        }
                                        snackbarHostState.showSnackbar("Image cache cleared.")
                                    }
                                },
                                modifier = Modifier.testTag("settings_clear_image_cache")
                            )
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                            SettingsActionRow(
                                icon = Icons.Rounded.DeleteForever,
                                title = "Clear personal library",
                                subtitle = "Deletes local watchlist, history, lists, and progress",
                                onClick = { showClearLibraryConfirm = true },
                                modifier = Modifier.testTag("settings_clear_library")
                            )
                        }
                    }

                    // 5. About Kairo
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        SettingsActionRow(
                            icon = Icons.Rounded.Info,
                            title = "About Kairo",
                            subtitle = "Privacy, TMDB attribution, and open-source licenses",
                            onClick = onOpenAbout,
                            modifier = Modifier.testTag("settings_about_kairo")
                        )
                    }
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 94.dp, start = 16.dp, end = 16.dp)
        )
    }

    // Edit Profile Bottom Sheet
    if (showEditProfileSheet) {
        var draftName by remember(prefs.displayName) { mutableStateOf(prefs.displayName) }
        var draftShape by remember(prefs.avatarShape) { mutableStateOf(prefs.avatarShape) }
        var draftColor by remember(prefs.avatarColorIndex) { mutableIntStateOf(prefs.avatarColorIndex) }

        ModalBottomSheet(onDismissRequest = { showEditProfileSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text("Edit local profile", style = MaterialTheme.typography.headlineSmall)
                Box(modifier = Modifier.align(Alignment.CenterHorizontally)) {
                    LocalProfileAvatar(
                        displayName = draftName,
                        shape = draftShape,
                        colorIndex = draftColor,
                        size = 76.dp
                    )
                }
                OutlinedTextField(
                    value = draftName,
                    onValueChange = { draftName = it.take(40) },
                    label = { Text("Display name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Avatar shape", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AvatarShape.entries.forEach { shape ->
                        val selected = shape == draftShape
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable { draftShape = shape }
                        ) {
                            Text(
                                text = shape.name.lowercase().replace("_", " ").replaceFirstChar { it.uppercase() },
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
                Text("Avatar tone", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    (0..4).forEach { idx ->
                        val selected = idx == draftColor
                        Box(
                            modifier = Modifier
                                .size(if (selected) 44.dp else 40.dp)
                                .clip(CircleShape)
                                .clickable { draftColor = idx },
                            contentAlignment = Alignment.Center
                        ) {
                            LocalProfileAvatar(
                                displayName = draftName,
                                shape = draftShape,
                                colorIndex = idx,
                                size = if (selected) 42.dp else 36.dp
                            )
                        }
                    }
                }
                Button(
                    onClick = {
                        viewModel.updateProfile(draftName, draftShape, draftColor)
                        showEditProfileSheet = false
                    },
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 24.dp)
                ) {
                    Text("Save profile")
                }
            }
        }
    }

    // Appearance Bottom Sheet
    if (showAppearanceSheet) {
        ModalBottomSheet(onDismissRequest = { showAppearanceSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text("Appearance", style = MaterialTheme.typography.headlineSmall)
                Text("Theme", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        val selected = prefs.themeMode == mode
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable { viewModel.updateThemeMode(mode) }
                        ) {
                            Text(
                                text = mode.name.lowercase().replaceFirstChar { it.uppercase() },
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                            )
                        }
                    }
                }
                Text("Poster density", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PosterDensity.entries.forEach { density ->
                        val selected = prefs.posterDensity == density
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable { viewModel.updatePosterDensity(density) }
                        ) {
                            Text(
                                text = density.name.lowercase().replaceFirstChar { it.uppercase() },
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Reduce motion", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Minimizes card scale and transition animations",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = prefs.reducedMotion,
                        onCheckedChange = { viewModel.updateReducedMotion(it) }
                    )
                }
            }
        }
    }

    // Content Preferences Bottom Sheet
    if (showContentPrefsSheet) {
        val languages = listOf("en-US", "en-GB", "es-ES", "fr-FR", "de-DE", "ja-JP", "ko-KR", "pt-BR")
        val regions = listOf("US", "GB", "CA", "DE", "FR", "JP", "KR", "IN", "AU")
        ModalBottomSheet(onDismissRequest = { showContentPrefsSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text("Content preferences", style = MaterialTheme.typography.headlineSmall)
                Text(
                    text = "Language and region are sent to TMDB queries when supported. Some titles may still fall back to TMDB\u2019s default metadata.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text("Metadata language", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    languages.take(4).forEach { lang ->
                        val selected = prefs.preferredLanguage == lang
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable { viewModel.updateLanguage(lang) }
                        ) {
                            Text(
                                text = lang,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    languages.drop(4).forEach { lang ->
                        val selected = prefs.preferredLanguage == lang
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable { viewModel.updateLanguage(lang) }
                        ) {
                            Text(
                                text = lang,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }

                Text("Region", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    regions.take(5).forEach { reg ->
                        val selected = prefs.preferredRegion == reg
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable { viewModel.updateRegion(reg) }
                        ) {
                            Text(
                                text = reg,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Hide episode spoilers", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Masks unwatched episode titles, overviews, and stills until revealed.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = prefs.hideEpisodeSpoilers,
                        onCheckedChange = { viewModel.updateHideEpisodeSpoilers(it) }
                    )
                }
            }
        }
    }

    // Import Merge vs Replace Confirmation Dialog
    pendingImport?.let { backup ->
        AlertDialog(
            onDismissRequest = { viewModel.cancelPendingImport() },
            title = { Text("Import Kairo backup") },
            text = {
                Text(
                    "Found ${backup.watchlist.size} watchlist titles, ${backup.watchEvents.size} watch events, " +
                        "${backup.customLists.size} lists, and ${backup.watchedEpisodes.size} watched episodes.\n\n" +
                        "Choose Merge to keep existing items, or Replace to overwrite your current local library."
                )
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { viewModel.confirmImport(ImportMode.REPLACE) }) {
                        Text("Replace all")
                    }
                    Button(onClick = { viewModel.confirmImport(ImportMode.MERGE) }) {
                        Text("Merge")
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.cancelPendingImport() }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Strong Confirmation for Clear Personal Library
    if (showClearLibraryConfirm) {
        AlertDialog(
            onDismissRequest = { showClearLibraryConfirm = false },
            title = { Text("Clear entire personal library?") },
            text = {
                Text(
                    "This permanently removes your local watchlist, watch history, personal ratings, custom lists, " +
                        "and episode progress from this device. Your TMDB token will stay saved. Export a JSON backup first if you want a copy."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showClearLibraryConfirm = false
                        viewModel.clearPersonalLibrary()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Text("Clear library")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearLibraryConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun StatColumn(value: String, label: String, tag: String) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.testTag(tag)
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun LibraryTile(
    title: String,
    countText: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier
            .height(104.dp)
            .clip(RoundedCornerShape(20.dp))
            .clickable { onClick() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp)
            )
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = countText,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    badgeText: String? = null,
    badgeActive: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (badgeText != null) {
            Surface(
                shape = RoundedCornerShape(50),
                color = if (badgeActive) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh
            ) {
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (badgeActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        } else {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
