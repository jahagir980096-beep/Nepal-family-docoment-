package com.example

import android.app.Application
import com.example.data.local.SecurityPreferences
import com.example.data.local.VaultDatabase
import com.example.data.repository.VaultRepository
import com.example.notifications.ReminderWorker
import com.example.security.BackupManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class NepaliVaultApp : Application() {

    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val database: VaultDatabase by lazy { VaultDatabase.getInstance(this) }
    val repository: VaultRepository by lazy { VaultRepository(this, database) }
    val preferences: SecurityPreferences by lazy { SecurityPreferences(this) }
    val backupManager: BackupManager by lazy { BackupManager(this, repository, preferences) }

    override fun onCreate() {
        super.onCreate()
        ReminderWorker.ensureChannels(this)
        try {
            ReminderWorker.schedulePeriodicChecks(this)
        } catch (_: IllegalStateException) {
            // WorkManager may not be auto-initialized in Robolectric unit test environments
        }
        applicationScope.launch {
            repository.ensureCategoriesSeeded()
        }
    }
}
