package com.example.ui

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.AppContainer
import com.example.data.local.UserPreferences
import com.example.data.repository.FeedSection
import com.example.domain.model.MediaType
import com.example.ui.catalog.AboutKairoScreen
import com.example.ui.catalog.PaginatedCatalogGridScreen
import com.example.ui.components.KairoFloatingBottomDock
import com.example.ui.components.TopDestination
import com.example.ui.detail.MediaDetailScreen
import com.example.ui.detail.PersonDetailScreen
import com.example.ui.home.HomeScreen
import com.example.ui.home.HomeViewModel
import com.example.ui.library.CalendarScreen
import com.example.ui.library.CustomListDetailScreen
import com.example.ui.library.CustomListsScreen
import com.example.ui.library.HistoryScreen
import com.example.ui.library.ViewingInsightsScreen
import com.example.ui.library.WatchlistScreen
import com.example.ui.profile.ProfileScreen
import com.example.ui.profile.ProfileViewModel
import com.example.ui.search.SearchScreen
import com.example.ui.search.SearchViewModel
import com.example.ui.settings.TmdbConnectionScreen
import com.example.ui.theme.KairoTheme
import java.net.URLDecoder
import java.net.URLEncoder

object KairoRoutes {
    const val HOME = "home"
    const val SEARCH = "search"
    const val PROFILE = "profile"
    const val DETAIL = "detail/{mediaType}/{tmdbId}"
    const val PERSON = "person/{personId}"
    const val FEED_LIST = "feed/{section}/{title}"
    const val GENRE_DISCOVER = "genre/{mediaType}/{genreId}/{name}"
    const val WATCHLIST = "library/watchlist"
    const val HISTORY = "library/history"
    const val LISTS = "library/lists"
    const val LIST_DETAIL = "library/list/{listId}"
    const val CALENDAR = "library/calendar"
    const val INSIGHTS = "library/insights"
    const val TMDB_CONNECTION = "settings/tmdb"
    const val ABOUT = "settings/about"

    fun detail(tmdbId: Int, mediaType: MediaType) = "detail/${mediaType.apiValue}/$tmdbId"
    fun person(personId: Int) = "person/$personId"
    fun feedList(section: FeedSection, title: String) =
        "feed/${section.name}/${URLEncoder.encode(title, "UTF-8")}"
    fun genreDiscover(genreId: Int, mediaType: MediaType, name: String) =
        "genre/${mediaType.apiValue}/$genreId/${URLEncoder.encode(name, "UTF-8")}"
    fun listDetail(listId: Long) = "library/list/$listId"
}

@Composable
fun KairoApp(container: AppContainer) {
    val prefs by container.preferencesRepository.preferencesFlow
        .collectAsStateWithLifecycle(initialValue = UserPreferences())

    KairoTheme(
        themeMode = prefs.themeMode,
        reducedMotion = prefs.reducedMotion
    ) {
        val navController = rememberNavController()
        val backStackEntry by navController.currentBackStackEntryAsState()
        val currentRoute = backStackEntry?.destination?.route

        val homeViewModel: HomeViewModel = viewModel(
            factory = simpleFactory {
                HomeViewModel(container.catalogRepository, container.libraryRepository, container.preferencesRepository)
            }
        )
        val searchViewModel: SearchViewModel = viewModel(
            factory = simpleFactory {
                SearchViewModel(container.catalogRepository, container.libraryRepository, container.preferencesRepository)
            }
        )
        val profileViewModel: ProfileViewModel = viewModel(
            factory = simpleFactory {
                ProfileViewModel(
                    container.catalogRepository,
                    container.libraryRepository,
                    container.preferencesRepository,
                    container.backupManager
                )
            }
        )

        // Preserve scroll states across the 3 top-level tabs
        val homeListState = rememberLazyListState()
        val searchListState = rememberLazyListState()
        val profileListState = rememberLazyListState()

        var autoFocusSearch by remember { mutableStateOf(false) }

        val topDestination = when (currentRoute) {
            KairoRoutes.HOME -> TopDestination.HOME
            KairoRoutes.SEARCH -> TopDestination.SEARCH
            KairoRoutes.PROFILE -> TopDestination.PROFILE
            else -> null
        }

        val transitionMs = if (prefs.reducedMotion) 0 else 210

        fun navigateTopTab(destination: TopDestination, focusSearch: Boolean = false) {
            val targetRoute = when (destination) {
                TopDestination.HOME -> KairoRoutes.HOME
                TopDestination.SEARCH -> KairoRoutes.SEARCH
                TopDestination.PROFILE -> KairoRoutes.PROFILE
            }
            if (destination == TopDestination.SEARCH && focusSearch) {
                autoFocusSearch = true
            }
            if (currentRoute == targetRoute) return
            navController.navigate(targetRoute) {
                popUpTo(KairoRoutes.HOME) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }

        Box(modifier = Modifier.fillMaxSize()) {
            NavHost(
                navController = navController,
                startDestination = KairoRoutes.HOME,
                enterTransition = { fadeIn(animationSpec = tween(transitionMs)) },
                exitTransition = { fadeOut(animationSpec = tween(transitionMs)) },
                popEnterTransition = { fadeIn(animationSpec = tween(transitionMs)) },
                popExitTransition = { fadeOut(animationSpec = tween(transitionMs)) }
            ) {
                composable(KairoRoutes.HOME) {
                    HomeScreen(
                        viewModel = homeViewModel,
                        listState = homeListState,
                        onOpenSearch = { navigateTopTab(TopDestination.SEARCH, focusSearch = true) },
                        onOpenTmdbSetup = { navController.navigate(KairoRoutes.TMDB_CONNECTION) },
                        onOpenDetail = { id, type -> navController.navigate(KairoRoutes.detail(id, type)) },
                        onOpenWatchlist = { navController.navigate(KairoRoutes.WATCHLIST) },
                        onOpenCalendar = { navController.navigate(KairoRoutes.CALENDAR) },
                        onOpenFeedSection = { section, title ->
                            navController.navigate(KairoRoutes.feedList(section, title))
                        }
                    )
                }

                composable(KairoRoutes.SEARCH) {
                    SearchScreen(
                        viewModel = searchViewModel,
                        listState = searchListState,
                        autoFocusField = autoFocusSearch,
                        onAutoFocusConsumed = { autoFocusSearch = false },
                        onOpenDetail = { id, type -> navController.navigate(KairoRoutes.detail(id, type)) },
                        onOpenPerson = { id -> navController.navigate(KairoRoutes.person(id)) },
                        onOpenGenreDiscover = { genre ->
                            navController.navigate(KairoRoutes.genreDiscover(genre.id, genre.mediaType, genre.name))
                        },
                        onOpenTmdbSetup = { navController.navigate(KairoRoutes.TMDB_CONNECTION) }
                    )
                }

                composable(KairoRoutes.PROFILE) {
                    ProfileScreen(
                        viewModel = profileViewModel,
                        listState = profileListState,
                        onOpenWatchlist = { navController.navigate(KairoRoutes.WATCHLIST) },
                        onOpenHistory = { navController.navigate(KairoRoutes.HISTORY) },
                        onOpenLists = { navController.navigate(KairoRoutes.LISTS) },
                        onOpenCalendar = { navController.navigate(KairoRoutes.CALENDAR) },
                        onOpenInsights = { navController.navigate(KairoRoutes.INSIGHTS) },
                        onOpenTmdbConnection = { navController.navigate(KairoRoutes.TMDB_CONNECTION) },
                        onOpenAbout = { navController.navigate(KairoRoutes.ABOUT) }
                    )
                }

                composable(
                    route = KairoRoutes.DETAIL,
                    arguments = listOf(
                        navArgument("mediaType") { type = NavType.StringType },
                        navArgument("tmdbId") { type = NavType.IntType }
                    ),
                    enterTransition = {
                        slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.Start, tween(transitionMs)) + fadeIn(tween(transitionMs))
                    },
                    popExitTransition = {
                        slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.End, tween(transitionMs)) + fadeOut(tween(transitionMs))
                    }
                ) { entry ->
                    val mediaType = MediaType.fromApi(entry.arguments?.getString("mediaType"))
                    val tmdbId = entry.arguments?.getInt("tmdbId") ?: 0
                    MediaDetailScreen(
                        tmdbId = tmdbId,
                        mediaType = mediaType,
                        catalogRepo = container.catalogRepository,
                        libraryRepo = container.libraryRepository,
                        prefsRepo = container.preferencesRepository,
                        onBack = { navController.popBackStack() },
                        onOpenDetail = { id, type -> navController.navigate(KairoRoutes.detail(id, type)) },
                        onOpenPerson = { id -> navController.navigate(KairoRoutes.person(id)) },
                        onOpenTmdbSetup = { navController.navigate(KairoRoutes.TMDB_CONNECTION) }
                    )
                }

                composable(
                    route = KairoRoutes.PERSON,
                    arguments = listOf(navArgument("personId") { type = NavType.IntType })
                ) { entry ->
                    val personId = entry.arguments?.getInt("personId") ?: 0
                    PersonDetailScreen(
                        personId = personId,
                        catalogRepo = container.catalogRepository,
                        prefsRepo = container.preferencesRepository,
                        onBack = { navController.popBackStack() },
                        onOpenDetail = { id, type -> navController.navigate(KairoRoutes.detail(id, type)) }
                    )
                }

                composable(
                    route = KairoRoutes.FEED_LIST,
                    arguments = listOf(
                        navArgument("section") { type = NavType.StringType },
                        navArgument("title") { type = NavType.StringType }
                    )
                ) { entry ->
                    val section = runCatching {
                        FeedSection.valueOf(entry.arguments?.getString("section").orEmpty())
                    }.getOrDefault(FeedSection.TRENDING_ALL)
                    val title = URLDecoder.decode(entry.arguments?.getString("title").orEmpty(), "UTF-8")
                    PaginatedCatalogGridScreen(
                        title = title,
                        catalogRepo = container.catalogRepository,
                        libraryRepo = container.libraryRepository,
                        prefsRepo = container.preferencesRepository,
                        feedSection = section,
                        onBack = { navController.popBackStack() },
                        onOpenDetail = { id, type -> navController.navigate(KairoRoutes.detail(id, type)) }
                    )
                }

                composable(
                    route = KairoRoutes.GENRE_DISCOVER,
                    arguments = listOf(
                        navArgument("mediaType") { type = NavType.StringType },
                        navArgument("genreId") { type = NavType.IntType },
                        navArgument("name") { type = NavType.StringType }
                    )
                ) { entry ->
                    val mediaType = MediaType.fromApi(entry.arguments?.getString("mediaType"))
                    val genreId = entry.arguments?.getInt("genreId") ?: 0
                    val name = URLDecoder.decode(entry.arguments?.getString("name").orEmpty(), "UTF-8")
                    PaginatedCatalogGridScreen(
                        title = name,
                        catalogRepo = container.catalogRepository,
                        libraryRepo = container.libraryRepository,
                        prefsRepo = container.preferencesRepository,
                        genreId = genreId,
                        genreMediaType = mediaType,
                        onBack = { navController.popBackStack() },
                        onOpenDetail = { id, type -> navController.navigate(KairoRoutes.detail(id, type)) }
                    )
                }

                composable(KairoRoutes.WATCHLIST) {
                    WatchlistScreen(
                        libraryRepo = container.libraryRepository,
                        prefsRepo = container.preferencesRepository,
                        onBack = { navController.popBackStack() },
                        onOpenDetail = { id, type -> navController.navigate(KairoRoutes.detail(id, type)) },
                        onOpenSearch = { navigateTopTab(TopDestination.SEARCH, focusSearch = true) }
                    )
                }

                composable(KairoRoutes.HISTORY) {
                    HistoryScreen(
                        libraryRepo = container.libraryRepository,
                        prefsRepo = container.preferencesRepository,
                        onBack = { navController.popBackStack() },
                        onOpenDetail = { id, type -> navController.navigate(KairoRoutes.detail(id, type)) }
                    )
                }

                composable(KairoRoutes.LISTS) {
                    CustomListsScreen(
                        libraryRepo = container.libraryRepository,
                        onBack = { navController.popBackStack() },
                        onOpenListDetail = { id -> navController.navigate(KairoRoutes.listDetail(id)) }
                    )
                }

                composable(
                    route = KairoRoutes.LIST_DETAIL,
                    arguments = listOf(navArgument("listId") { type = NavType.LongType })
                ) { entry ->
                    val listId = entry.arguments?.getLong("listId") ?: 0L
                    CustomListDetailScreen(
                        listId = listId,
                        libraryRepo = container.libraryRepository,
                        prefsRepo = container.preferencesRepository,
                        onBack = { navController.popBackStack() },
                        onOpenDetail = { id, type -> navController.navigate(KairoRoutes.detail(id, type)) }
                    )
                }

                composable(KairoRoutes.CALENDAR) {
                    CalendarScreen(
                        libraryRepo = container.libraryRepository,
                        onBack = { navController.popBackStack() },
                        onOpenDetail = { id, type -> navController.navigate(KairoRoutes.detail(id, type)) }
                    )
                }

                composable(KairoRoutes.INSIGHTS) {
                    ViewingInsightsScreen(
                        libraryRepo = container.libraryRepository,
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(KairoRoutes.TMDB_CONNECTION) {
                    TmdbConnectionScreen(
                        catalogRepo = container.catalogRepository,
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(KairoRoutes.ABOUT) {
                    AboutKairoScreen(onBack = { navController.popBackStack() })
                }
            }

            // Floating bottom dock shown ONLY on the 3 top-level destinations
            if (topDestination != null) {
                KairoFloatingBottomDock(
                    currentDestination = topDestination,
                    onSelect = { dest ->
                        navigateTopTab(dest, focusSearch = dest == TopDestination.SEARCH)
                    },
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }
        }
    }
}

private inline fun <reified T : ViewModel> simpleFactory(crossinline creator: () -> T): ViewModelProvider.Factory =
    object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <VM : ViewModel> create(modelClass: Class<VM>): VM = creator() as VM
    }
