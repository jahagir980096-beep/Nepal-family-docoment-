package com.example.util

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.database.Cursor
import android.net.Uri
import android.os.Build
import android.os.Environment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn

sealed interface ApkDownloadState {
    data object Idle : ApkDownloadState
    data class Downloading(val downloadId: Long, val progressPercent: Int) : ApkDownloadState
    data class Completed(val downloadId: Long, val fileName: String) : ApkDownloadState
    data class Failed(val message: String) : ApkDownloadState
}

enum class OpenUpdateResult {
    OPENED_INSTALLER,
    OPENED_DOWNLOADS,
    OPENED_BROWSER,
    FAILED
}

/**
 * Downloads the official HTTPS release APK directly inside the app via Android's
 * system DownloadManager (no browser redirect required, no storage permissions
 * needed on Android 10+). Shows progress in-app and in the system download tray.
 *
 * Play-Policy compliant: does not declare REQUEST_INSTALL_PACKAGES. Instead of
 * firing a silent-fail ACTION_VIEW package-archive intent on Android 8+, opens
 * Android's system Downloads / Files viewer (which owns install privileges) or
 * the HTTPS release link in the browser as a fallback.
 */
object AppUpdateDownloader {

    fun isAllowedDownloadUrl(url: String): Boolean =
        url.startsWith("https://github.com/") || url.startsWith("https://objects.githubusercontent.com/")

    fun enqueueAndTrack(
        context: Context,
        downloadUrl: String,
        versionTag: String
    ): Flow<ApkDownloadState> = flow {
        if (!isAllowedDownloadUrl(downloadUrl)) {
            emit(ApkDownloadState.Failed("Invalid download source"))
            return@flow
        }

        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
        if (dm == null) {
            emit(ApkDownloadState.Failed("Download manager unavailable"))
            return@flow
        }

        val safeTag = versionTag.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val defaultFileName = "NepaliFamilyDocuments-$safeTag.apk"

        val downloadId = try {
            val request = DownloadManager.Request(Uri.parse(downloadUrl)).apply {
                setTitle("Nepali Family Documents $versionTag")
                setDescription("Downloading app update...")
                setMimeType("application/vnd.android.package-archive")
                setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                setAllowedOverMetered(true)
                setAllowedOverRoaming(true)
                setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, defaultFileName)
            }
            dm.enqueue(request)
        } catch (e: Exception) {
            emit(ApkDownloadState.Failed(e.message ?: "Unable to start download"))
            return@flow
        }

        emit(ApkDownloadState.Downloading(downloadId, 0))

        var finished = false
        while (!finished) {
            val query = DownloadManager.Query().setFilterById(downloadId)
            var cursor: Cursor? = null
            try {
                cursor = dm.query(query)
                if (cursor != null && cursor.moveToFirst()) {
                    val statusIdx = cursor.getColumnIndex(DownloadManager.COLUMN_STATUS)
                    val soFarIdx = cursor.getColumnIndex(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)
                    val totalIdx = cursor.getColumnIndex(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)
                    val localUriIdx = cursor.getColumnIndex(DownloadManager.COLUMN_LOCAL_URI)

                    val status = if (statusIdx >= 0) cursor.getInt(statusIdx) else DownloadManager.STATUS_RUNNING
                    val bytesSoFar = if (soFarIdx >= 0) cursor.getLong(soFarIdx) else 0L
                    val totalBytes = if (totalIdx >= 0) cursor.getLong(totalIdx) else -1L

                    val percent = if (totalBytes > 0) {
                        ((bytesSoFar * 100L) / totalBytes).toInt().coerceIn(0, 100)
                    } else 0

                    when (status) {
                        DownloadManager.STATUS_SUCCESSFUL -> {
                            val actualName = if (localUriIdx >= 0) {
                                cursor.getString(localUriIdx)
                                    ?.let { runCatching { Uri.parse(it).lastPathSegment }.getOrNull() }
                                    ?.takeIf { it.isNotBlank() }
                                    ?: defaultFileName
                            } else defaultFileName
                            emit(ApkDownloadState.Completed(downloadId, actualName))
                            finished = true
                        }
                        DownloadManager.STATUS_FAILED -> {
                            emit(ApkDownloadState.Failed("Download failed. Check internet and retry."))
                            finished = true
                        }
                        else -> {
                            emit(ApkDownloadState.Downloading(downloadId, percent))
                        }
                    }
                } else {
                    emit(ApkDownloadState.Failed("Download cancelled"))
                    finished = true
                }
            } catch (e: Exception) {
                emit(ApkDownloadState.Failed(e.message ?: "Download error"))
                finished = true
            } finally {
                cursor?.close()
            }

            if (!finished) delay(500L)
        }
    }.flowOn(Dispatchers.IO)

    fun openDownloadedApk(
        context: Context,
        downloadId: Long,
        fileName: String,
        fallbackReleaseUrl: String = ""
    ): OpenUpdateResult {
        val canDirectInstall = Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
            runCatching { context.packageManager.canRequestPackageInstalls() }.getOrDefault(false)

        if (canDirectInstall) {
            val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
            val contentUri = runCatching { dm?.getUriForDownloadedFile(downloadId) }.getOrNull()
            if (contentUri != null) {
                val directIntent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(contentUri, "application/vnd.android.package-archive")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                if (tryLaunchIntent(context, directIntent)) {
                    return OpenUpdateResult.OPENED_INSTALLER
                }
            }
        }

        // Android 8+ without REQUEST_INSTALL_PACKAGES silently drops package-archive intents.
        // Open the device's system Downloads / Files app directly so the user taps the APK there.
        val downloadsIntents = listOf(
            Intent(DownloadManager.ACTION_VIEW_DOWNLOADS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
            Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(
                    Uri.parse("content://com.android.externalstorage.documents/document/primary%3ADownload"),
                    "vnd.android.document/directory"
                )
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
            Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(
                    Uri.parse("content://com.android.externalstorage.documents/root/downloads"),
                    "vnd.android.document/root"
                )
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        )

        for (intent in downloadsIntents) {
            if (tryLaunchIntent(context, intent)) {
                return OpenUpdateResult.OPENED_DOWNLOADS
            }
        }

        if (openReleaseInBrowser(context, fallbackReleaseUrl)) {
            return OpenUpdateResult.OPENED_BROWSER
        }

        return OpenUpdateResult.FAILED
    }

    fun openReleaseInBrowser(context: Context, releaseUrl: String): Boolean {
        if (releaseUrl.isBlank() || !isAllowedDownloadUrl(releaseUrl)) return false
        val browserIntent = Intent(Intent.ACTION_VIEW, Uri.parse(releaseUrl)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return tryLaunchIntent(context, browserIntent)
    }

    private fun tryLaunchIntent(context: Context, intent: Intent): Boolean {
        return runCatching {
            val resolved = intent.resolveActivity(context.packageManager)
            if (resolved != null) {
                context.startActivity(intent)
                true
            } else {
                false
            }
        }.getOrDefault(false)
    }
}
