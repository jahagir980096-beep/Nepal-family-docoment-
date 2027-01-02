package com.example.security

import android.content.Context
import com.example.notifications.IntruderCleanupWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class IntruderAlertRecord(
    val id: String,
    val capturedAtMillis: Long,
    val expiresAtMillis: Long,
    val attemptedPin: String,
    val attemptNumber: Int,
    val photoPath: String? = null
) {
    fun remainingMillis(nowMillis: Long = System.currentTimeMillis()): Long =
        (expiresAtMillis - nowMillis).coerceAtLeast(0L)
}

/**
 * Offline encrypted Intruder Alert store:
 * - Triggered after consecutive wrong PIN attempts (default threshold: 3).
 * - Stores the typed wrong PIN & optional front-camera selfie JPEG privately in app filesDir.
 * - Encrypts the alert index at rest using Keystore AES-256-GCM ([CryptoVault.encryptTextLocal]).
 * - Automatically deletes every record & photo file strictly after 12 hours (43,200,000 ms).
 */
object IntruderAlertManager {

    const val TRIGGER_ATTEMPT_THRESHOLD = 3
    const val AUTO_DELETE_HOURS = 12L
    const val AUTO_DELETE_MILLIS = AUTO_DELETE_HOURS * 60L * 60L * 1000L
    private const val MAX_RECORDS = 50
    private const val LOG_DIR_NAME = "intruder_logs"
    private const val INDEX_FILE_NAME = "intruder_alerts.enc"

    private val lock = Mutex()

    fun intruderDir(context: Context): File =
        File(context.filesDir, LOG_DIR_NAME).apply { mkdirs() }

    fun newSelfieFile(context: Context): File =
        File(intruderDir(context), "intruder_${UUID.randomUUID()}.jpg")

    suspend fun recordAttempt(
        context: Context,
        attemptedPin: String,
        attemptNumber: Int,
        photoPath: String?,
        nowMillis: Long = System.currentTimeMillis()
    ): IntruderAlertRecord = withContext(Dispatchers.IO) {
        lock.withLock {
            val dir = intruderDir(context)
            val active = purgeExpiredLocked(dir, nowMillis, pendingKeepPath = photoPath).toMutableList()

            val verifiedPhotoPath = photoPath
                ?.takeIf { it.isNotBlank() }
                ?.let { rawPath ->
                    val f = File(rawPath)
                    if (isInsideIntruderDir(dir, f) && f.exists() && f.length() > 0L) f.absolutePath
                    else null
                }

            val newRecord = IntruderAlertRecord(
                id = UUID.randomUUID().toString(),
                capturedAtMillis = nowMillis,
                expiresAtMillis = nowMillis + AUTO_DELETE_MILLIS,
                attemptedPin = attemptedPin.trim(),
                attemptNumber = attemptNumber,
                photoPath = verifiedPhotoPath
            )
            active.add(0, newRecord)

            while (active.size > MAX_RECORDS) {
                val dropped = active.removeAt(active.lastIndex)
                deletePhotoSafe(dir, dropped.photoPath)
            }

            writeRecordsLocked(dir, active)
            val earliestExpiry = active.minOfOrNull { it.expiresAtMillis }
            if (earliestExpiry != null) {
                IntruderCleanupWorker.scheduleNextCleanup(
                    context = context,
                    delayMillis = (earliestExpiry - nowMillis).coerceAtLeast(60_000L)
                )
            }
            newRecord
        }
    }

    suspend fun getActiveAlerts(
        context: Context,
        nowMillis: Long = System.currentTimeMillis()
    ): List<IntruderAlertRecord> = withContext(Dispatchers.IO) {
        lock.withLock {
            val dir = intruderDir(context)
            purgeExpiredLocked(dir, nowMillis)
        }
    }

    suspend fun purgeExpired(
        context: Context,
        nowMillis: Long = System.currentTimeMillis()
    ): Int = withContext(Dispatchers.IO) {
        lock.withLock {
            val dir = intruderDir(context)
            val before = readRecordsLocked(dir).size
            val active = purgeExpiredLocked(dir, nowMillis)
            (before - active.size).coerceAtLeast(0)
        }
    }

    suspend fun deleteAlert(
        context: Context,
        alertId: String,
        nowMillis: Long = System.currentTimeMillis()
    ): List<IntruderAlertRecord> = withContext(Dispatchers.IO) {
        lock.withLock {
            val dir = intruderDir(context)
            val active = purgeExpiredLocked(dir, nowMillis).toMutableList()
            val target = active.firstOrNull { it.id == alertId }
            if (target != null) {
                deletePhotoSafe(dir, target.photoPath)
                active.remove(target)
                writeRecordsLocked(dir, active)
            }
            active
        }
    }

    suspend fun clearAllAlerts(context: Context) = withContext(Dispatchers.IO) {
        lock.withLock {
            val dir = intruderDir(context)
            dir.listFiles()?.forEach { file ->
                if (file.isFile) runCatching { file.delete() }
            }
            IntruderCleanupWorker.cancelCleanup(context)
        }
    }

    fun formatRemainingTime(expiresAtMillis: Long, nowMillis: Long, isNepali: Boolean): String {
        val remaining = (expiresAtMillis - nowMillis).coerceAtLeast(0L)
        val totalMinutes = (remaining / 60_000L).toInt()
        val hours = totalMinutes / 60
        val minutes = totalMinutes % 60
        return if (isNepali) {
            when {
                totalMinutes <= 1 -> "१ मिनेटभित्र स्वतः डिलिट"
                hours > 0 -> "${hours} घण्टा ${minutes} मिनेटमा स्वतः डिलिट"
                else -> "${minutes} मिनेटमा स्वतः डिलिट"
            }
        } else {
            when {
                totalMinutes <= 1 -> "Auto-deletes in <1m"
                hours > 0 -> "Auto-deletes in ${hours}h ${minutes}m"
                else -> "Auto-deletes in ${minutes}m"
            }
        }
    }

    private fun purgeExpiredLocked(
        dir: File,
        nowMillis: Long,
        pendingKeepPath: String? = null
    ): List<IntruderAlertRecord> {
        val existing = readRecordsLocked(dir)
        val active = mutableListOf<IntruderAlertRecord>()
        var changed = false

        for (record in existing) {
            if (nowMillis >= record.expiresAtMillis) {
                deletePhotoSafe(dir, record.photoPath)
                changed = true
            } else {
                active.add(record)
            }
        }

        // Sweep only stale orphaned JPEG files (> 5 minutes old) not referenced by any active record
        val activePaths = active.mapNotNull { it.photoPath }.toSet()
        val pendingCanonical = pendingKeepPath?.let { runCatching { File(it).canonicalPath }.getOrNull() }
        dir.listFiles()?.forEach { file ->
            if (file.isFile && file.name.endsWith(".jpg", ignoreCase = true)) {
                val isReferenced = file.absolutePath in activePaths
                val isPending = pendingCanonical != null &&
                    runCatching { file.canonicalPath == pendingCanonical }.getOrDefault(false)
                val ageMs = nowMillis - file.lastModified()
                if (!isReferenced && !isPending && ageMs > 300_000L) {
                    runCatching { file.delete() }
                }
            }
        }

        val sorted = active.sortedByDescending { it.capturedAtMillis }
        if (changed) {
            writeRecordsLocked(dir, sorted)
        }
        return sorted
    }

    private fun readRecordsLocked(dir: File): List<IntruderAlertRecord> {
        val indexFile = File(dir, INDEX_FILE_NAME)
        if (!indexFile.exists()) return emptyList()
        return try {
            val rawStored = indexFile.readText(Charsets.UTF_8)
            if (rawStored.isBlank()) return emptyList()
            val plain = CryptoVault.decryptTextLocal(rawStored)
            if (plain.startsWith("ENC:") || !plain.trimStart().startsWith("[")) return emptyList()
            val arr = JSONArray(plain)
            val list = ArrayList<IntruderAlertRecord>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id")
                val captured = obj.optLong("capturedAtMillis", 0L)
                val expires = obj.optLong("expiresAtMillis", captured + AUTO_DELETE_MILLIS)
                val pin = obj.optString("attemptedPin", "")
                val attemptNum = obj.optInt("attemptNumber", TRIGGER_ATTEMPT_THRESHOLD)
                val photo = obj.optString("photoPath", "").takeIf { it.isNotBlank() }
                if (id.isNotBlank() && captured > 0L) {
                    list.add(
                        IntruderAlertRecord(
                            id = id,
                            capturedAtMillis = captured,
                            expiresAtMillis = expires,
                            attemptedPin = pin,
                            attemptNumber = attemptNum,
                            photoPath = photo
                        )
                    )
                }
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun writeRecordsLocked(dir: File, records: List<IntruderAlertRecord>) {
        val indexFile = File(dir, INDEX_FILE_NAME)
        if (records.isEmpty()) {
            if (indexFile.exists()) runCatching { indexFile.delete() }
            return
        }
        val arr = JSONArray()
        records.forEach { rec ->
            arr.put(
                JSONObject().apply {
                    put("id", rec.id)
                    put("capturedAtMillis", rec.capturedAtMillis)
                    put("expiresAtMillis", rec.expiresAtMillis)
                    put("attemptedPin", rec.attemptedPin)
                    put("attemptNumber", rec.attemptNumber)
                    if (!rec.photoPath.isNullOrBlank()) {
                        put("photoPath", rec.photoPath)
                    }
                }
            )
        }
        val encrypted = CryptoVault.encryptTextLocal(arr.toString())
        indexFile.writeText(encrypted, Charsets.UTF_8)
    }

    private fun isInsideIntruderDir(dir: File, file: File): Boolean = try {
        val base = dir.canonicalFile.path
        val target = file.canonicalFile.path
        target.startsWith(base + File.separator)
    } catch (_: Exception) {
        false
    }

    private fun deletePhotoSafe(dir: File, photoPath: String?) {
        if (photoPath.isNullOrBlank()) return
        try {
            val file = File(photoPath)
            if (isInsideIntruderDir(dir, file) && file.exists()) {
                file.delete()
            }
        } catch (_: Exception) {
        }
    }
}
