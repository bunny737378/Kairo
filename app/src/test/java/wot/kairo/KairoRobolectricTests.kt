package wot.kairo

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import wot.kairo.data.local.db.KairoDatabase
import wot.kairo.data.repository.BackupValidationResult
import wot.kairo.data.repository.ImportMode
import wot.kairo.data.repository.KairoBackupManager
import wot.kairo.data.repository.LibraryRepository
import wot.kairo.domain.model.CatalogSourceId
import wot.kairo.domain.model.MediaSummary
import wot.kairo.domain.model.MediaType
import wot.kairo.ui.KairoApp
import wot.kairo.ui.theme.KairoTheme

@RunWith(AndroidJUnit4::class)
class KairoRobolectricTests {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: KairoDatabase
    private lateinit var library: LibraryRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, KairoDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        library = LibraryRepository(db.kairoDao())
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun appContainer_sharesSingleDnsResolverBetweenCatalogAndImageClients() {
        val container = AppContainer(context)
        assertSame(container.dnsResolver, container.catalogOkHttpClient.dns)
        assertSame(container.dnsResolver, container.artworkOkHttpClient.dns)
    }

    @Test
    fun roomPersistence_keepsSourceScopedItemsSeparateAndRoundTripsBackup() = runBlocking {
        val tvMazeShow = MediaSummary(10, MediaType.TV, CatalogSourceId.TVMAZE, "TVmaze Show")
        val legacyShow = MediaSummary(10, MediaType.TV, CatalogSourceId.TMDB_LEGACY, "Legacy Imported Show")

        library.toggleWatchlist(tvMazeShow)
        library.toggleWatchlist(legacyShow)

        val saved = library.watchlistDisplayFlow.first()
        assertEquals(2, saved.size)

        val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
        val backupMgr = KairoBackupManager(db.kairoDao(), moshi)
        val exported = backupMgr.exportToJson()
        val validated = backupMgr.validateJson(exported)
        assertTrue(validated is BackupValidationResult.Valid)

        library.clearPersonalLibrary()
        assertTrue(library.watchlistDisplayFlow.first().isEmpty())

        backupMgr.importValidated((validated as BackupValidationResult.Valid).backup, ImportMode.REPLACE)
        assertEquals(2, library.watchlistDisplayFlow.first().size)
    }

    @Test
    fun kairoApp_hasNoTmdbTokenUiAndNavigatesToNetworkDns() {
        val container = AppContainer(context)
        composeRule.setContent {
            KairoTheme {
                KairoApp(container = container)
            }
        }

        // Home loads directly with no token gate
        composeRule.onNodeWithTag("home_screen").assertIsDisplayed()
        composeRule.onNodeWithText("Set up TMDB").assertDoesNotExist()

        // Profile shows Network & DNS and NO TMDB connection row
        composeRule.onNodeWithTag("dock_tab_profile").performClick()
        composeRule.onNodeWithTag("profile_screen").assertIsDisplayed()
        composeRule.onNodeWithText("TMDB connection").assertDoesNotExist()
        composeRule.onNodeWithTag("settings_row_network_dns").performClick()

        // Network & DNS screen displays providers and test button
        composeRule.onNodeWithTag("network_dns_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("dns_provider_cloudflare").assertIsDisplayed()
        composeRule.onNodeWithTag("dns_test_connection_button").assertIsDisplayed()
    }
}
