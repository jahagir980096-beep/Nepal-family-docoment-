package com.example.notifications

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.security.IntruderAlertManager
import java.util.concurrent.TimeUnit

/**
 * Background WorkManager task that permanently deletes expired intruder alert records
 * and front-camera selfie JPEG files strictly after 12 hours.
 */
class IntruderCleanupWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return try {
            val now = System.currentTimeMillis()
            IntruderAlertManager.purgeExpired(applicationContext, now)
            val remaining = IntruderAlertManager.getActiveAlerts(applicationContext, now)
            val nextExpiry = remaining.minOfOrNull { it.expiresAtMillis }
            if (nextExpiry != null) {
                scheduleNextCleanup(
                    context = applicationContext,
                    delayMillis = (nextExpiry - now).coerceAtLeast(60_000L)
                )
            }
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }

    companion object {
        private const val UNIQUE_CLEANUP_WORK = "intruder_alerts_12h_cleanup"

        fun scheduleNextCleanup(context: Context, delayMillis: Long = IntruderAlertManager.AUTO_DELETE_MILLIS) {
            runCatching {
                val safeDelay = delayMillis.coerceAtLeast(60_000L)
                val request = OneTimeWorkRequestBuilder<IntruderCleanupWorker>()
                    .setInitialDelay(safeDelay, TimeUnit.MILLISECONDS)
                    .build()
                WorkManager.getInstance(context).enqueueUniqueWork(
                    UNIQUE_CLEANUP_WORK,
                    ExistingWorkPolicy.REPLACE,
                    request
                )
            }
        }

        fun cancelCleanup(context: Context) {
            runCatching {
                WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_CLEANUP_WORK)
            }
        }
    }
}
