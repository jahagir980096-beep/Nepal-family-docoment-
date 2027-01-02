package com.example.util

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.core.content.FileProvider
import java.io.File

/**
 * Crash-proof native sharing via FileProvider + Android Share Sheet
 * (WhatsApp, WhatsApp Business, Bluetooth, Email, and any installed share target).
 * - Unwraps ContextWrapper (e.g. from Compose AlertDialog) to launch from the real Activity
 * - Guards FileProvider, ClipData, Binder size limits, and per-app URI permission grants
 * - Never throws uncaught exceptions on any Android version or OEM ROM.
 */
object ShareHelper {

    private const val PKG_WHATSAPP = "com.whatsapp"
    private const val PKG_WHATSAPP_BUSINESS = "com.whatsapp.w4b"
    private const val PKG_GMAIL = "com.google.android.gm"
    private const val MAX_INTENT_TEXT_CHARS = 50_000

    private fun findActivity(context: Context): Activity? {
        var cur: Context? = context
        var depth = 0
        while (cur is ContextWrapper && depth < 16) {
            if (cur is Activity) return cur
            cur = cur.baseContext
            depth++
        }
        return cur as? Activity
    }

    private fun safeToast(context: Context, message: String) {
        runCatching {
            Toast.makeText(context.applicationContext ?: context, message, Toast.LENGTH_SHORT).show()
        }
    }

    private fun safeTextPayload(text: String): String =
        if (text.length > MAX_INTENT_TEXT_CHARS) text.take(MAX_INTENT_TEXT_CHARS) else text

    fun copyToClipboard(context: Context, label: String, text: String) {
        try {
            val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
            cb.setPrimaryClip(ClipData.newPlainText(label.take(120), safeTextPayload(text)))
        } catch (_: Throwable) {
            // Ignore clipboard / Binder exceptions on restricted OEMs
        }
    }

    fun getInstalledWhatsAppPackage(context: Context): String? {
        return try {
            val pm = context.packageManager
            for (pkg in listOf(PKG_WHATSAPP, PKG_WHATSAPP_BUSINESS)) {
                val found = runCatching {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0))
                    } else {
                        @Suppress("DEPRECATION")
                        pm.getPackageInfo(pkg, 0)
                    }
                }.isSuccess
                if (found) return pkg
            }
            null
        } catch (_: Throwable) {
            null
        }
    }

    fun shareText(context: Context, title: String, text: String, targetPackage: String? = null) {
        try {
            val safeTitle = title.ifBlank { "Share" }.take(140)
            val safeBody = safeTextPayload(text)
            if (safeBody.isBlank()) {
                safeToast(context, "Nothing to share")
                return
            }
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, safeTitle)
                putExtra(Intent.EXTRA_TEXT, safeBody)
                if (!targetPackage.isNullOrBlank()) setPackage(targetPackage)
            }
            launchShareIntent(context, intent, safeTitle, targetPackage)
        } catch (_: Throwable) {
            safeToast(context, "Unable to open share menu")
        }
    }

    fun shareFile(
        context: Context,
        file: File,
        mimeType: String,
        chooserTitle: String,
        caption: String = "",
        targetPackage: String? = null
    ) {
        try {
            if (!file.exists() || !file.isFile || file.length() <= 0L) {
                safeToast(context, "File not found")
                return
            }
            val uri = getShareableUri(context, file) ?: run {
                safeToast(context, "Unable to prepare file for sharing")
                return
            }
            val safeTitle = chooserTitle.ifBlank { "Share" }.take(140)
            val safeCaption = safeTextPayload(caption)

            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                if (safeCaption.isNotBlank()) putExtra(Intent.EXTRA_TEXT, safeCaption)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                runCatching { clipData = ClipData.newUri(context.contentResolver, safeTitle, uri) }
                if (!targetPackage.isNullOrBlank()) setPackage(targetPackage)
            }

            grantUriToMatchingApps(context, intent, uri)
            launchShareIntent(context, intent, safeTitle, targetPackage)
        } catch (_: Throwable) {
            safeToast(context, "Unable to share file")
        }
    }

    /**
     * Opens Gmail (or falls back to the system email/share chooser) with an encrypted
     * backup file attached and recipient, subject, and summary pre-filled.
     */
    fun shareFileToGmail(
        context: Context,
        file: File,
        recipientEmail: String,
        subject: String,
        body: String,
        chooserTitle: String
    ) {
        try {
            if (!file.exists() || !file.isFile || file.length() <= 0L) {
                safeToast(context, "Backup file not found")
                return
            }
            val uri = getShareableUri(context, file) ?: run {
                safeToast(context, "Unable to prepare backup for Gmail")
                return
            }
            val safeSubject = subject.take(180)
            val safeBody = safeTextPayload(body)
            val safeTitle = chooserTitle.ifBlank { "Share Backup" }.take(140)

            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/octet-stream"
                if (recipientEmail.isNotBlank()) {
                    putExtra(Intent.EXTRA_EMAIL, arrayOf(recipientEmail.trim()))
                }
                putExtra(Intent.EXTRA_SUBJECT, safeSubject)
                putExtra(Intent.EXTRA_TEXT, safeBody)
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                runCatching { clipData = ClipData.newUri(context.contentResolver, safeSubject, uri) }
                setPackage(PKG_GMAIL)
            }

            runCatching {
                context.grantUriPermission(PKG_GMAIL, uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            grantUriToMatchingApps(context, intent, uri)
            launchShareIntent(context, intent, safeTitle, PKG_GMAIL)
        } catch (_: Throwable) {
            safeToast(context, "Unable to share backup")
        }
    }

    fun shareMultipleFiles(
        context: Context,
        files: List<File>,
        mimeType: String,
        chooserTitle: String,
        caption: String = "",
        targetPackage: String? = null
    ) {
        try {
            val valid = files.filter { runCatching { it.exists() && it.isFile && it.length() > 0L }.getOrDefault(false) }
            if (valid.isEmpty()) {
                safeToast(context, "File not found")
                return
            }
            if (valid.size == 1) {
                shareFile(context, valid.first(), mimeType, chooserTitle, caption, targetPackage)
                return
            }

            val safeTitle = chooserTitle.ifBlank { "Share" }.take(140)
            val safeCaption = safeTextPayload(caption)
            val uris = ArrayList<Uri>()
            var clip: ClipData? = null
            valid.forEach { f ->
                val u = getShareableUri(context, f) ?: return@forEach
                uris.add(u)
                runCatching {
                    val existing = clip
                    if (existing == null) {
                        clip = ClipData.newUri(context.contentResolver, safeTitle, u)
                    } else {
                        existing.addItem(ClipData.Item(u))
                    }
                }
            }
            if (uris.isEmpty()) {
                safeToast(context, "Unable to prepare files for sharing")
                return
            }

            val intent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = mimeType
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                if (safeCaption.isNotBlank()) putExtra(Intent.EXTRA_TEXT, safeCaption)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                if (clip != null) clipData = clip
                if (!targetPackage.isNullOrBlank()) setPackage(targetPackage)
            }

            uris.forEach { grantUriToMatchingApps(context, intent, it) }
            launchShareIntent(context, intent, safeTitle, targetPackage)
        } catch (_: Throwable) {
            safeToast(context, "Unable to share files")
        }
    }

    /**
     * Resolves a FileProvider content URI for any file. If the file lives outside the configured
     * provider roots, safely copies it into cacheDir/share_cache/ first so FileProvider never throws.
     */
    private fun getShareableUri(context: Context, file: File): Uri? {
        val authority = "${context.packageName}.fileprovider"
        runCatching { FileProvider.getUriForFile(context, authority, file) }.getOrNull()?.let { return it }

        // Fallback: copy into cacheDir/share_cache/ which is guaranteed to be inside FileProvider
        return runCatching {
            val cacheDir = File(context.cacheDir, "share_cache").apply { mkdirs() }
            val ext = file.extension.takeIf { it.isNotBlank() }?.let { ".$it" }.orEmpty()
            val copy = File(cacheDir, "${sanitizeFileName(file.nameWithoutExtension, "share")}_${System.currentTimeMillis()}$ext")
            file.copyTo(copy, overwrite = true)
            FileProvider.getUriForFile(context, authority, copy)
        }.getOrNull()
    }

    private fun grantUriToMatchingApps(context: Context, intent: Intent, uri: Uri) {
        try {
            val pm = context.packageManager
            val queryIntent = Intent(intent).apply { setPackage(null) }
            val resolved = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.queryIntentActivities(queryIntent, PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()))
                } else {
                    @Suppress("DEPRECATION")
                    pm.queryIntentActivities(queryIntent, PackageManager.MATCH_DEFAULT_ONLY)
                }
            }.getOrDefault(emptyList())

            resolved.forEach { info ->
                runCatching {
                    val pkg = info.activityInfo?.packageName
                    if (!pkg.isNullOrBlank()) {
                        context.grantUriPermission(pkg, uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                }
            }
            // Also explicitly grant WhatsApp & WhatsApp Business if installed
            listOf(PKG_WHATSAPP, PKG_WHATSAPP_BUSINESS).forEach { pkg ->
                runCatching {
                    context.grantUriPermission(pkg, uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            }
        } catch (_: Throwable) {
            // Non-fatal: ClipData + FLAG_GRANT_READ_URI_PERMISSION still carry permission
        }
    }

    private fun launchShareIntent(
        context: Context,
        intent: Intent,
        chooserTitle: String,
        targetPackage: String?
    ) {
        val activity = findActivity(context)?.takeUnless { it.isFinishing || it.isDestroyed }
        val starter: Context = activity ?: context.applicationContext ?: context

        val launchedDirect = if (!targetPackage.isNullOrBlank()) {
            try {
                val directIntent = Intent(intent).apply {
                    if (activity == null) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                starter.startActivity(directIntent)
                true
            } catch (_: Throwable) {
                false
            }
        } else false

        if (!launchedDirect) {
            try {
                val fallbackIntent = Intent(intent).apply {
                    setPackage(null)
                    flags = flags and Intent.FLAG_ACTIVITY_NEW_TASK.inv()
                }
                val chooser = Intent.createChooser(fallbackIntent, chooserTitle).apply {
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    fallbackIntent.clipData?.let { clipData = it }
                    if (activity == null) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                starter.startActivity(chooser)
            } catch (_: Throwable) {
                safeToast(context, "No compatible share app found")
            }
        }
    }

    fun openPdfExternal(context: Context, file: File) {
        try {
            if (!file.exists() || !file.isFile || file.length() <= 0L) {
                safeToast(context, "PDF file not found")
                return
            }
            val uri = getShareableUri(context, file) ?: run {
                safeToast(context, "Unable to open PDF")
                return
            }
            val activity = findActivity(context)?.takeUnless { it.isFinishing || it.isDestroyed }
            val starter: Context = activity ?: context.applicationContext ?: context
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/pdf")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                runCatching { clipData = ClipData.newUri(context.contentResolver, "PDF", uri) }
            }
            grantUriToMatchingApps(context, intent, uri)
            try {
                val chooser = Intent.createChooser(intent, "Open PDF").apply {
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    intent.clipData?.let { clipData = it }
                    if (activity == null) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                starter.startActivity(chooser)
            } catch (_: Throwable) {
                shareFile(context, file, "application/pdf", "Share PDF")
            }
        } catch (_: Throwable) {
            safeToast(context, "Unable to open PDF")
        }
    }

    fun sanitizeFileName(raw: String, fallback: String = "document"): String {
        val cleaned = raw.trim()
            .replace(Regex("[/\\\\:*?\"<>|\\r\\n]+"), "_")
            .replace(Regex("\\s+"), "_")
            .replace(Regex("_+"), "_")
            .trim('_', '.')
            .take(32)
        return cleaned.ifBlank { fallback }
    }
}
