package com.example

import android.app.Application
import android.graphics.Bitmap
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.example.data.local.SecurityPreferences
import com.example.data.local.VaultDatabase
import com.example.data.repository.VaultRepository
import com.example.notifications.ReminderWorker
import com.example.security.BackupManager
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class NepaliVaultApp : Application(), ImageLoaderFactory {

    private val backgroundExceptionHandler = CoroutineExceptionHandler { _, _ -> }
    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default + backgroundExceptionHandler)

    val database: VaultDatabase by lazy { VaultDatabase.getInstance(this) }
    val repository: VaultRepository by lazy { VaultRepository(this, database) }
    val preferences: SecurityPreferences by lazy { SecurityPreferences(this) }
    val backupManager: BackupManager by lazy { BackupManager(this, repository, preferences) }

    override fun onCreate() {
        super.onCreate()
        // Run startup initialization off the main thread for fast, jank-free launch
        applicationScope.launch(Dispatchers.IO) {
            runCatching { ReminderWorker.ensureChannels(this@NepaliVaultApp) }
            runCatching { ReminderWorker.schedulePeriodicChecks(this@NepaliVaultApp) }
            runCatching { repository.ensureCategoriesSeeded() }
            runCatching { com.example.security.IntruderAlertManager.purgeExpired(this@NepaliVaultApp) }
        }
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.25)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("coil_image_cache"))
                    .maxSizeBytes(50L * 1024 * 1024)
                    .build()
            }
            .bitmapConfig(Bitmap.Config.ARGB_8888)
            .allowHardware(false)
            .crossfade(false)
            .respectCacheHeaders(false)
            .build()
    }
}
