package wot.kairo.ui

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import wot.kairo.AppContainer
import wot.kairo.domain.model.CatalogSourceId
import wot.kairo.domain.model.MediaType
import wot.kairo.ui.catalog.AboutKairoScreen
import wot.kairo.ui.catalog.CatalogGridScreen
import wot.kairo.ui.components.KairoFloatingGlassDock
import wot.kairo.ui.components.KairoTopTab
import wot.kairo.ui.detail.MediaDetailScreen
import wot.kairo.ui.detail.PersonDetailScreen
import wot.kairo.ui.home.HomeScreen
import wot.kairo.ui.home.HomeViewModel
import wot.kairo.ui.library.CalendarScreen
import wot.kairo.ui.library.CustomListDetailScreen
import wot.kairo.ui.library.CustomListsScreen
import wot.kairo.ui.library.HistoryScreen
import wot.kairo.ui.library.ViewingInsightsScreen
import wot.kairo.ui.library.WatchlistScreen
import wot.kairo.ui.profile.ProfileScreen
import wot.kairo.ui.profile.ProfileViewModel
import wot.kairo.ui.search.SearchScreen
import wot.kairo.ui.search.SearchViewModel
import wot.kairo.ui.settings.NetworkDnsScreen

object KairoRoutes {
    const val HOME = "home"
    const val SEARCH = "search"
    const val PROFILE = "profile"
    const val NETWORK_DNS = "network_dns"
    const val ABOUT = "about"
    const val WATCHLIST = "watchlist"
    const val HISTORY = "history"
    const val LISTS = "lists"
    const val CALENDAR = "calendar"
    const val INSIGHTS = "insights"
    const val LIST_DETAIL = "list_detail/{listId}"
    const val DETAIL = "detail/{source}/{mediaType}/{externalId}"
    const val PERSON = "person/{source}/{personId}"
    const val CATALOG_GRID = "catalog_grid/{feedType}/{title}"
    const val GENRE_GRID = "genre_grid/{genreName}"

    fun detail(externalId: Int, mediaType: MediaType, source: CatalogSourceId): String =
        "detail/${source.key}/${mediaType.apiValue}/$externalId"

    fun person(personId: Int, source: CatalogSourceId): String =
        "person/${source.key}/$personId"

    fun listDetail(listId: Long): String = "list_detail/$listId"

    fun catalogGrid(feedType: String, title: String): String =
        "catalog_grid/${Uri.encode(feedType)}/${Uri.encode(title)}"

    fun genreGrid(genreName: String): String = "genre_grid/${Uri.encode(genreName)}"
}

@Composable
fun KairoApp(container: AppContainer) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    var requestSearchAutoFocus by remember { mutableStateOf(false) }

    val homeViewModel: HomeViewModel = viewModel(
        factory = HomeViewModel.factory(
            catalogSource = container.catalogRepository,
            libraryRepository = container.libraryRepository,
            preferencesRepository = container.preferencesRepository
        )
    )
    val searchViewModel: SearchViewModel = viewModel(
        factory = SearchViewModel.factory(
            catalogSource = container.catalogRepository,
            libraryRepository = container.libraryRepository,
            preferencesRepository = container.preferencesRepository
        )
    )
    val profileViewModel: ProfileViewModel = viewModel(
        factory = ProfileViewModel.factory(
            preferencesRepository = container.preferencesRepository,
            libraryRepository = container.libraryRepository,
            catalogSource = container.catalogRepository,
            backupManager = container.backupManager,
            connectionTester = container.connectionTester,
            applyDnsNow = container::applyDnsProvider
        )
    )

    val topLevelRoutes = setOf(KairoRoutes.HOME, KairoRoutes.SEARCH, KairoRoutes.PROFILE)
    val showDock = currentRoute in topLevelRoutes
    val selectedTab = when (currentRoute) {
        KairoRoutes.SEARCH -> KairoTopTab.SEARCH
        KairoRoutes.PROFILE -> KairoTopTab.PROFILE
        else -> KairoTopTab.HOME
    }

    fun navigateTopTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        NavHost(
            navController = navController,
            startDestination = KairoRoutes.HOME,
            modifier = Modifier.fillMaxSize()
        ) {
            composable(KairoRoutes.HOME) {
                HomeScreen(
                    viewModel = homeViewModel,
                    onOpenSearch = {
                        requestSearchAutoFocus = true
                        navigateTopTab(KairoRoutes.SEARCH)
                    },
                    onOpenProfile = { navigateTopTab(KairoRoutes.PROFILE) },
                    onOpenWatchlist = { navController.navigate(KairoRoutes.WATCHLIST) },
                    onOpenDetail = { id, type, src ->
                        navController.navigate(KairoRoutes.detail(id, type, src))
                    },
                    onOpenSeeAll = { feedType, title ->
                        navController.navigate(KairoRoutes.catalogGrid(feedType, title))
                    },
                    onOpenDnsSettings = { navController.navigate(KairoRoutes.NETWORK_DNS) }
                )
            }

            composable(KairoRoutes.SEARCH) {
                SearchScreen(
                    viewModel = searchViewModel,
                    requestAutoFocus = requestSearchAutoFocus,
                    onAutoFocusConsumed = { requestSearchAutoFocus = false },
                    onOpenDetail = { id, type, src ->
                        navController.navigate(KairoRoutes.detail(id, type, src))
                    },
                    onOpenPerson = { id, src ->
                        navController.navigate(KairoRoutes.person(id, src))
                    },
                    onOpenGenre = { _, genreName ->
                        navController.navigate(KairoRoutes.genreGrid(genreName))
                    },
                    onOpenDnsSettings = { navController.navigate(KairoRoutes.NETWORK_DNS) }
                )
            }

            composable(KairoRoutes.PROFILE) {
                ProfileScreen(
                    viewModel = profileViewModel,
                    onOpenWatchlist = { navController.navigate(KairoRoutes.WATCHLIST) },
                    onOpenHistory = { navController.navigate(KairoRoutes.HISTORY) },
                    onOpenLists = { navController.navigate(KairoRoutes.LISTS) },
                    onOpenCalendar = { navController.navigate(KairoRoutes.CALENDAR) },
                    onOpenInsights = { navController.navigate(KairoRoutes.INSIGHTS) },
                    onOpenNetworkDns = { navController.navigate(KairoRoutes.NETWORK_DNS) },
                    onOpenAbout = { navController.navigate(KairoRoutes.ABOUT) }
                )
            }

            composable(KairoRoutes.NETWORK_DNS) {
                NetworkDnsScreen(
                    viewModel = profileViewModel,
                    onBack = { navController.popBackStack() }
                )
            }

            composable(KairoRoutes.ABOUT) {
                AboutKairoScreen(onBack = { navController.popBackStack() })
            }

            composable(KairoRoutes.WATCHLIST) {
                WatchlistScreen(
                    libraryRepository = container.libraryRepository,
                    onBack = { navController.popBackStack() },
                    onOpenDetail = { id, type, src ->
                        navController.navigate(KairoRoutes.detail(id, type, src))
                    }
                )
            }

            composable(KairoRoutes.HISTORY) {
                HistoryScreen(
                    libraryRepository = container.libraryRepository,
                    onBack = { navController.popBackStack() },
                    onOpenDetail = { id, type, src ->
                        navController.navigate(KairoRoutes.detail(id, type, src))
                    }
                )
            }

            composable(KairoRoutes.LISTS) {
                CustomListsScreen(
                    libraryRepository = container.libraryRepository,
                    onBack = { navController.popBackStack() },
                    onOpenList = { listId -> navController.navigate(KairoRoutes.listDetail(listId)) }
                )
            }

            composable(
                route = KairoRoutes.LIST_DETAIL,
                arguments = listOf(navArgument("listId") { type = NavType.LongType })
            ) { entry ->
                val listId = entry.arguments?.getLong("listId") ?: 0L
                CustomListDetailScreen(
                    listId = listId,
                    libraryRepository = container.libraryRepository,
                    onBack = { navController.popBackStack() },
                    onOpenDetail = { id, type, src ->
                        navController.navigate(KairoRoutes.detail(id, type, src))
                    }
                )
            }

            composable(KairoRoutes.CALENDAR) {
                CalendarScreen(
                    libraryRepository = container.libraryRepository,
                    onBack = { navController.popBackStack() },
                    onOpenDetail = { id, type, src ->
                        navController.navigate(KairoRoutes.detail(id, type, src))
                    }
                )
            }

            composable(KairoRoutes.INSIGHTS) {
                ViewingInsightsScreen(
                    libraryRepository = container.libraryRepository,
                    onBack = { navController.popBackStack() }
                )
            }

            composable(
                route = KairoRoutes.DETAIL,
                arguments = listOf(
                    navArgument("source") { type = NavType.StringType },
                    navArgument("mediaType") { type = NavType.StringType },
                    navArgument("externalId") { type = NavType.IntType }
                )
            ) { entry ->
                val src = CatalogSourceId.fromKey(entry.arguments?.getString("source"))
                val type = MediaType.fromApi(entry.arguments?.getString("mediaType"))
                val id = entry.arguments?.getInt("externalId") ?: 0
                MediaDetailScreen(
                    externalId = id,
                    mediaType = type,
                    source = src,
                    container = container,
                    onBack = { navController.popBackStack() },
                    onOpenDetail = { nextId, nextType, nextSrc ->
                        navController.navigate(KairoRoutes.detail(nextId, nextType, nextSrc))
                    },
                    onOpenPerson = { pId, pSrc ->
                        navController.navigate(KairoRoutes.person(pId, pSrc))
                    },
                    onOpenDnsSettings = { navController.navigate(KairoRoutes.NETWORK_DNS) }
                )
            }

            composable(
                route = KairoRoutes.PERSON,
                arguments = listOf(
                    navArgument("source") { type = NavType.StringType },
                    navArgument("personId") { type = NavType.IntType }
                )
            ) { entry ->
                val src = CatalogSourceId.fromKey(entry.arguments?.getString("source"))
                val pId = entry.arguments?.getInt("personId") ?: 0
                PersonDetailScreen(
                    personId = pId,
                    source = src,
                    container = container,
                    onBack = { navController.popBackStack() },
                    onOpenMedia = { mId, mType, mSrc ->
                        navController.navigate(KairoRoutes.detail(mId, mType, mSrc))
                    },
                    onOpenDnsSettings = { navController.navigate(KairoRoutes.NETWORK_DNS) }
                )
            }

            composable(
                route = KairoRoutes.CATALOG_GRID,
                arguments = listOf(
                    navArgument("feedType") { type = NavType.StringType },
                    navArgument("title") { type = NavType.StringType }
                )
            ) { entry ->
                val feedType = entry.arguments?.getString("feedType").orEmpty()
                val title = Uri.decode(entry.arguments?.getString("title").orEmpty())
                CatalogGridScreen(
                    feedType = feedType,
                    title = title,
                    container = container,
                    onBack = { navController.popBackStack() },
                    onOpenDetail = { id, type, src ->
                        navController.navigate(KairoRoutes.detail(id, type, src))
                    },
                    onOpenDnsSettings = { navController.navigate(KairoRoutes.NETWORK_DNS) }
                )
            }

            composable(
                route = KairoRoutes.GENRE_GRID,
                arguments = listOf(navArgument("genreName") { type = NavType.StringType })
            ) { entry ->
                val genreName = Uri.decode(entry.arguments?.getString("genreName").orEmpty())
                CatalogGridScreen(
                    feedType = "genre",
                    title = genreName,
                    genreName = genreName,
                    container = container,
                    onBack = { navController.popBackStack() },
                    onOpenDetail = { id, type, src ->
                        navController.navigate(KairoRoutes.detail(id, type, src))
                    },
                    onOpenDnsSettings = { navController.navigate(KairoRoutes.NETWORK_DNS) }
                )
            }
        }

        KairoFloatingGlassDock(
            selectedTab = selectedTab,
            visible = showDock,
            onSelectTab = { tab ->
                when (tab) {
                    KairoTopTab.HOME -> navigateTopTab(KairoRoutes.HOME)
                    KairoTopTab.SEARCH -> {
                        requestSearchAutoFocus = false
                        navigateTopTab(KairoRoutes.SEARCH)
                    }
                    KairoTopTab.PROFILE -> navigateTopTab(KairoRoutes.PROFILE)
                }
            },
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
}
