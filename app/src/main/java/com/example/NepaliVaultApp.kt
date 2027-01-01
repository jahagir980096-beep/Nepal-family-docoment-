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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class NepaliVaultApp : Application(), ImageLoaderFactory {

    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val database: VaultDatabase by lazy { VaultDatabase.getInstance(this) }
    val repository: VaultRepository by lazy { VaultRepository(this, database) }
    val preferences: SecurityPreferences by lazy { SecurityPreferences(this) }
    val backupManager: BackupManager by lazy { BackupManager(this, repository, preferences) }

    override fun onCreate() {
        super.onCreate()
        // Run startup initialization off the main thread for fast, jank-free launch
        applicationScope.launch(Dispatchers.IO) {
            ReminderWorker.ensureChannels(this@NepaliVaultApp)
            try {
                ReminderWorker.schedulePeriodicChecks(this@NepaliVaultApp)
            } catch (_: IllegalStateException) {
                // WorkManager may not be auto-initialized in Robolectric unit test environments
            }
            repository.ensureCategoriesSeeded()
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
            .bitmapConfig(Bitmap.Config.RGB_565)
            .allowHardware(true)
            .crossfade(false)
            .respectCacheHeaders(false)
            .build()
    }
}
