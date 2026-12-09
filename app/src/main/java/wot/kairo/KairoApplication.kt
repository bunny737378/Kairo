package wot.kairo

import android.app.Application
import android.content.Context
import androidx.room.Room
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import okhttp3.Cache
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import wot.kairo.data.local.UserPreferencesRepository
import wot.kairo.data.local.db.KairoDatabase
import wot.kairo.data.network.AndroidConnectivityChecker
import wot.kairo.data.network.ConnectivityChecker
import wot.kairo.data.network.DnsProvider
import wot.kairo.data.network.KairoDnsResolver
import wot.kairo.data.network.NetworkConnectionTester
import wot.kairo.data.remote.ItunesApiService
import wot.kairo.data.remote.TvMazeApiService
import wot.kairo.data.repository.CatalogSource
import wot.kairo.data.repository.CombinedCatalogRepository
import wot.kairo.data.repository.KairoBackupManager
import wot.kairo.data.repository.LibraryRepository
import java.io.File
import java.util.concurrent.TimeUnit

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val preferencesRepository = UserPreferencesRepository(appContext)
    val connectivityChecker: ConnectivityChecker = AndroidConnectivityChecker(appContext)

    val dnsResolver: KairoDnsResolver = KairoDnsResolver(
        initialProvider = runCatching {
            runBlocking(Dispatchers.IO) { preferencesRepository.preferencesFlow.first().dnsProvider }
        }.getOrDefault(DnsProvider.SYSTEM)
    )

    val database: KairoDatabase = Room.databaseBuilder(
        appContext,
        KairoDatabase::class.java,
        "kairo.db"
    ).build()

    val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val catalogConnectionPool = ConnectionPool(5, 3, TimeUnit.MINUTES)
    private val artworkConnectionPool = ConnectionPool(6, 3, TimeUnit.MINUTES)

    val catalogOkHttpClient: OkHttpClient = OkHttpClient.Builder()
        .dns(dnsResolver)
        .connectionPool(catalogConnectionPool)
        .cache(Cache(File(appContext.cacheDir, "kairo_http_cache"), 16L * 1024L * 1024L))
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .addInterceptor { chain ->
            val request = chain.request().newBuilder()
                .header("Accept", "application/json")
                .header("User-Agent", "Kairo/${BuildConfig.VERSION_NAME} (Android)")
                .build()
            chain.proceed(request)
        }
        .build()

    /**
     * Separate OkHttpClient for Coil artwork requests, sharing the exact same KairoDnsResolver
     * so selected DNS-over-HTTPS applies to BOTH metadata and poster/backdrop images.
     */
    val artworkOkHttpClient: OkHttpClient = OkHttpClient.Builder()
        .dns(dnsResolver)
        .connectionPool(artworkConnectionPool)
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(18, TimeUnit.SECONDS)
        .addInterceptor { chain ->
            val request = chain.request().newBuilder()
                .header("User-Agent", "Kairo/${BuildConfig.VERSION_NAME} (Android)")
                .build()
            chain.proceed(request)
        }
        .build()

    private val tvMazeApi: TvMazeApiService = Retrofit.Builder()
        .baseUrl("https://api.tvmaze.com/")
        .client(catalogOkHttpClient)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()
        .create(TvMazeApiService::class.java)

    private val itunesApi: ItunesApiService = Retrofit.Builder()
        .baseUrl("https://itunes.apple.com/")
        .client(catalogOkHttpClient)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()
        .create(ItunesApiService::class.java)

    val catalogRepository: CatalogSource = CombinedCatalogRepository(
        tvMazeApi = tvMazeApi,
        itunesApi = itunesApi,
        dao = database.kairoDao(),
        connectivityChecker = connectivityChecker,
        moshi = moshi
    )

    val libraryRepository = LibraryRepository(database.kairoDao())
    val backupManager = KairoBackupManager(database.kairoDao(), moshi)
    val connectionTester = NetworkConnectionTester(dnsResolver, connectivityChecker)

    init {
        scope.launch {
            preferencesRepository.preferencesFlow
                .map { it.dnsProvider }
                .distinctUntilChanged()
                .collect { provider ->
                    applyDnsProvider(provider)
                }
        }
    }

    fun applyDnsProvider(provider: DnsProvider) {
        dnsResolver.setProvider(
            provider = provider,
            connectionPoolsToEvict = listOf(catalogConnectionPool, artworkConnectionPool)
        )
    }

    fun buildImageLoader(): ImageLoader {
        return ImageLoader.Builder(appContext)
            .okHttpClient(artworkOkHttpClient)
            .memoryCache {
                MemoryCache.Builder(appContext)
                    .maxSizePercent(0.22)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(File(appContext.cacheDir, "kairo_image_cache"))
                    .maxSizeBytes(96L * 1024L * 1024L)
                    .build()
            }
            .respectCacheHeaders(true)
            .crossfade(true)
            .build()
    }
}

class KairoApplication : Application(), ImageLoaderFactory {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }

    override fun newImageLoader(): ImageLoader = container.buildImageLoader()
}
