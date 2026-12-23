package cl.gakuto.kizuna

import android.app.Application
import android.content.Context
import android.os.Build
import androidx.appcompat.app.AppCompatDelegate
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.disk.directory
import coil3.gif.AnimatedImageDecoder
import coil3.gif.GifDecoder
import coil3.memory.MemoryCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.crossfade
import java.io.File
import cl.gakuto.kizuna.data.AppPreferences
import cl.gakuto.kizuna.data.AppThemeMode
import cl.gakuto.kizuna.data.LegacyDataMigrator
import cl.gakuto.kizuna.data.OzDatabase
import cl.gakuto.kizuna.data.SeedLoader
import cl.gakuto.kizuna.hub.GameVaultHubClient
import cl.gakuto.kizuna.launch.SessionCleanupWorker
import cl.gakuto.kizuna.sagas.SagasRepository
import cl.gakuto.kizuna.util.ArtworkResolver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

class OzApplication : Application(), SingletonImageLoader.Factory {
    val database by lazy { OzDatabase.get(this) }
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun newImageLoader(context: Context): ImageLoader = ImageLoader.Builder(context)
        .components {
            add(OkHttpNetworkFetcherFactory(callFactory = { GameVaultHubClient.coilImageHttpClient }))
            if (Build.VERSION.SDK_INT >= 28) {
                add(AnimatedImageDecoder.Factory())
            } else {
                add(GifDecoder.Factory())
            }
        }
        .memoryCache {
            MemoryCache.Builder()
                .maxSizePercent(context, 0.25)
                .build()
        }
        .diskCache {
            DiskCache.Builder()
                // v2: the first one may hold libretro link texts saved as if they were images.
                .directory(File(context.cacheDir, "oz_cover_cache_v2"))
                .maxSizeBytes(80L * 1024L * 1024L)
                .build()
        }
        .crossfade(160)
        .build()

    override fun onCreate() {
        super.onCreate()
        val prefs = AppPreferences(this)
        GameVaultHubClient.pairingToken = prefs.pcHubPairingToken
        GameVaultHubClient.configuredHubBaseUrl = prefs.pcHubUrl
        val themeMode = prefs.appThemeMode
        AppCompatDelegate.setDefaultNightMode(
            when (themeMode) {
                AppThemeMode.SYSTEM -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
                AppThemeMode.LIGHT -> AppCompatDelegate.MODE_NIGHT_NO
                AppThemeMode.DARK -> AppCompatDelegate.MODE_NIGHT_YES
            },
        )
        appScope.launch {
            SagasRepository.preload()
            prefs.localArtworkTreeUri?.let { ArtworkResolver.warmLocalIndexAsync(this@OzApplication, it) }
            SeedLoader(this@OzApplication, database).seedIfNeeded()
            LegacyDataMigrator(this@OzApplication, database).migrateIfNeeded()
            runCatching { cl.gakuto.kizuna.util.SteamGridIconCleanup.runOnce(this@OzApplication, prefs) }
            val upgrades = getSharedPreferences(UPGRADE_PREFS, MODE_PRIVATE)
            if (upgrades.getInt(KEY_GBA_SEMANTIC_REPAIR, 0) < GBA_SEMANTIC_REPAIR_VERSION) {
                database.gameDao().clearLegacyGbaLaunchValidation()
                upgrades.edit().putInt(KEY_GBA_SEMANTIC_REPAIR, GBA_SEMANTIC_REPAIR_VERSION).apply()
            }
        }
        val cleanup = PeriodicWorkRequestBuilder<SessionCleanupWorker>(12, TimeUnit.HOURS).build()
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "oz-session-cleanup", ExistingPeriodicWorkPolicy.KEEP, cleanup
        )
    }

    companion object {
        private const val UPGRADE_PREFS = "oz-data-upgrades"
        private const val KEY_GBA_SEMANTIC_REPAIR = "gba-launch-validation-repair"
        private const val GBA_SEMANTIC_REPAIR_VERSION = 1
    }
}
