package com.example

import android.app.Application
import android.content.Context
import androidx.room.Room
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.example.data.local.AndroidKeystoreTokenVault
import com.example.data.local.TokenVault
import com.example.data.local.UserPreferencesRepository
import com.example.data.local.db.KairoDatabase
import com.example.data.remote.TmdbApiService
import com.example.data.remote.TmdbNetworkFactory
import com.example.data.repository.CatalogRepository
import com.example.data.repository.KairoBackupManager
import com.example.data.repository.LibraryRepository
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

class AppContainer(
    context: Context,
    val tokenVault: TokenVault = AndroidKeystoreTokenVault(context),
    databaseOverride: KairoDatabase? = null,
    apiServiceOverride: TmdbApiService? = null
) {
    val moshi = TmdbNetworkFactory.createMoshi()

    val database: KairoDatabase = databaseOverride ?: Room.databaseBuilder(
        context.applicationContext,
        KairoDatabase::class.java,
        "kairo_library.db"
    ).build()

    val preferencesRepository = UserPreferencesRepository(context.applicationContext)

    val apiService: TmdbApiService = apiServiceOverride
        ?: TmdbNetworkFactory.createApiService(tokenVault, moshi)

    val catalogRepository = CatalogRepository(
        api = apiService,
        tokenVault = tokenVault,
        dao = database.kairoDao(),
        prefsRepo = preferencesRepository,
        moshi = moshi
    )

    val libraryRepository = LibraryRepository(database.kairoDao())

    val backupManager = KairoBackupManager(database.kairoDao(), moshi)
}

class KairoApplication : Application(), ImageLoaderFactory {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }

    /**
     * Memory- and disk-bounded Coil ImageLoader using a dedicated clean OkHttpClient
     * with NO TMDB Authorization header interceptor, ensuring bearer tokens are never
     * sent to image hosts.
     */
    override fun newImageLoader(): ImageLoader {
        val imageHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()

        return ImageLoader.Builder(this)
            .okHttpClient(imageHttpClient)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.20)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("kairo_image_cache"))
                    .maxSizeBytes(80L * 1024L * 1024L) // 80 MB bounded cache
                    .build()
            }
            .respectCacheHeaders(false)
            .crossfade(200)
            .build()
    }
}
