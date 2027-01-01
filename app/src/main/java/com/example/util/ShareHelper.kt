package com.example.util

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.core.content.FileProvider
import java.io.File

/**
 * Safe native sharing via FileProvider + Android Share Sheet
 * (WhatsApp, WhatsApp Business, Bluetooth, Email, and any installed share target).
 * Always grants explicit read URI permissions and sets proper ClipData MIME info
 * so WhatsApp reliably appears and accepts images, PDFs, and text on all Android versions.
 */
object ShareHelper {

    private const val PKG_WHATSAPP = "com.whatsapp"
    private const val PKG_WHATSAPP_BUSINESS = "com.whatsapp.w4b"
    private const val PKG_GMAIL = "com.google.android.gm"

    fun copyToClipboard(context: Context, label: String, text: String) {
        val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cb.setPrimaryClip(ClipData.newPlainText(label, text))
    }

    fun getInstalledWhatsAppPackage(context: Context): String? {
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
        return null
    }

    fun shareText(context: Context, title: String, text: String, targetPackage: String? = null) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            addCategory(Intent.CATEGORY_DEFAULT)
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, text)
            if (targetPackage != null) setPackage(targetPackage)
            if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        launchShareIntent(context, intent, title, targetPackage)
    }

    fun shareFile(
        context: Context,
        file: File,
        mimeType: String,
        chooserTitle: String,
        caption: String = "",
        targetPackage: String? = null
    ) {
        if (!file.exists()) {
            Toast.makeText(context, "File not found", Toast.LENGTH_SHORT).show()
            return
        }
        val uri = runCatching {
            val authority = "${context.packageName}.fileprovider"
            FileProvider.getUriForFile(context, authority, file)
        }.getOrNull() ?: run {
            Toast.makeText(context, "Unable to prepare file for sharing", Toast.LENGTH_SHORT).show()
            return
        }

        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            addCategory(Intent.CATEGORY_DEFAULT)
            putExtra(Intent.EXTRA_STREAM, uri)
            if (caption.isNotBlank()) putExtra(Intent.EXTRA_TEXT, caption)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            clipData = ClipData.newUri(context.contentResolver, chooserTitle, uri)
            if (targetPackage != null) setPackage(targetPackage)
            if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        // Explicitly grant URI read permissions to all matching share targets (helps WhatsApp on OEM ROMs)
        grantUriToMatchingApps(context, intent, uri)
        launchShareIntent(context, intent, chooserTitle, targetPackage)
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
        if (!file.exists()) {
            Toast.makeText(context, "Backup file not found", Toast.LENGTH_SHORT).show()
            return
        }
        val uri = runCatching {
            val authority = "${context.packageName}.fileprovider"
            FileProvider.getUriForFile(context, authority, file)
        }.getOrNull() ?: run {
            Toast.makeText(context, "Unable to prepare backup for Gmail", Toast.LENGTH_SHORT).show()
            return
        }

        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/octet-stream"
            addCategory(Intent.CATEGORY_DEFAULT)
            if (recipientEmail.isNotBlank()) {
                putExtra(Intent.EXTRA_EMAIL, arrayOf(recipientEmail.trim()))
            }
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, body)
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            clipData = ClipData.newUri(context.contentResolver, subject, uri)
            setPackage(PKG_GMAIL)
            if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        runCatching {
            context.grantUriPermission(PKG_GMAIL, uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        grantUriToMatchingApps(context, intent, uri)
        launchShareIntent(context, intent, chooserTitle, PKG_GMAIL)
    }

    fun shareMultipleFiles(
        context: Context,
        files: List<File>,
        mimeType: String,
        chooserTitle: String,
        caption: String = "",
        targetPackage: String? = null
    ) {
        val valid = files.filter { it.exists() }
        if (valid.isEmpty()) return
        if (valid.size == 1) {
            shareFile(context, valid.first(), mimeType, chooserTitle, caption, targetPackage)
            return
        }

        val authority = "${context.packageName}.fileprovider"
        val uris = ArrayList<Uri>()
        var clip: ClipData? = null
        valid.forEach { f ->
            val u = runCatching { FileProvider.getUriForFile(context, authority, f) }.getOrNull() ?: return@forEach
            uris.add(u)
            if (clip == null) {
                clip = ClipData.newUri(context.contentResolver, chooserTitle, u)
            } else {
                clip?.addItem(ClipData.Item(u))
            }
        }
        if (uris.isEmpty()) return

        val intent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = mimeType
            addCategory(Intent.CATEGORY_DEFAULT)
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
            if (caption.isNotBlank()) putExtra(Intent.EXTRA_TEXT, caption)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            clipData = clip
            if (targetPackage != null) setPackage(targetPackage)
            if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        uris.forEach { grantUriToMatchingApps(context, intent, it) }
        launchShareIntent(context, intent, chooserTitle, targetPackage)
    }

    private fun grantUriToMatchingApps(context: Context, intent: Intent, uri: Uri) {
        runCatching {
            val pm = context.packageManager
            val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
            }
            resolved.forEach { info ->
                context.grantUriPermission(
                    info.activityInfo.packageName,
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            // Also explicitly grant WhatsApp & WhatsApp Business if installed
            listOf(PKG_WHATSAPP, PKG_WHATSAPP_BUSINESS).forEach { pkg ->
                runCatching {
                    context.grantUriPermission(pkg, uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            }
        }
    }

    private fun launchShareIntent(
        context: Context,
        intent: Intent,
        chooserTitle: String,
        targetPackage: String?
    ) {
        val launchedDirect = if (targetPackage != null) {
            runCatching { context.startActivity(intent) }.isSuccess
        } else false

        if (!launchedDirect) {
            val fallbackIntent = Intent(intent).apply { setPackage(null) }
            val chooser = Intent.createChooser(fallbackIntent, chooserTitle).apply {
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching {
                context.startActivity(chooser)
            }.onFailure {
                Toast.makeText(context, "No compatible share app found", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun openPdfExternal(context: Context, file: File) {
        if (!file.exists()) return
        val authority = "${context.packageName}.fileprovider"
        val uri = runCatching { FileProvider.getUriForFile(context, authority, file) }.getOrNull() ?: return
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/pdf")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        grantUriToMatchingApps(context, intent, uri)
        try {
            context.startActivity(Intent.createChooser(intent, "Open PDF"))
        } catch (_: Exception) {
            shareFile(context, file, "application/pdf", "Share PDF")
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
