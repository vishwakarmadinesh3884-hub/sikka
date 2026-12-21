package com.example.data.system

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest
import java.util.Locale

data class ApkPackageInfo(
    val fileName: String,
    val displayTitle: String,
    val sizeLabel: String,
    val versionName: String,
    val isSigned: Boolean,
    val certShortSha256: String,
    val sourceAvailable: Boolean
)

sealed interface ApkExportResult {
    data class SavedToDownloads(val uri: Uri, val label: String) : ApkExportResult
    data class NeedsDocumentPicker(val fileName: String) : ApkExportResult
    data class Failed(val reason: String) : ApkExportResult
}

object ApkExportManager {

    private const val APK_MIME = "application/vnd.android.package-archive"

    fun readApkInfo(context: Context): ApkPackageInfo {
        val sourcePath = context.applicationInfo.publicSourceDir ?: context.applicationInfo.sourceDir
        val apkFile = sourcePath?.let { File(it) }?.takeIf { it.exists() && it.length() > 0L }

        val pm = context.packageManager
        val pkgInfo = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES)
            }
        } catch (_: Exception) {
            null
        }

        val versionName = pkgInfo?.versionName?.takeIf { it.isNotBlank() } ?: "1.0"
        val sizeBytes = apkFile?.length() ?: 0L
        val sizeLabel = if (sizeBytes > 0L) {
            val mb = sizeBytes.toDouble() / (1024.0 * 1024.0)
            String.format(Locale.US, "%.1f MB", mb)
        } else {
            "N/A"
        }

        val certBytes = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            pkgInfo?.signingInfo?.apkContentsSigners?.firstOrNull()?.toByteArray()
        } else {
            @Suppress("DEPRECATION")
            pkgInfo?.signatures?.firstOrNull()?.toByteArray()
        }
        val sha256Short = if (certBytes != null) {
            val digest = MessageDigest.getInstance("SHA-256").digest(certBytes)
            digest.take(4).joinToString(":") { String.format(Locale.US, "%02X", it) }
        } else {
            ""
        }

        return ApkPackageInfo(
            fileName = "Jarvis_AI_v$versionName.apk",
            displayTitle = "Jarvis_AI.apk (Android App)",
            sizeLabel = sizeLabel,
            versionName = versionName,
            isSigned = certBytes != null,
            certShortSha256 = sha256Short,
            sourceAvailable = apkFile != null
        )
    }

    suspend fun saveApkToDownloads(context: Context): ApkExportResult = withContext(Dispatchers.IO) {
        val info = readApkInfo(context)
        val sourcePath = context.applicationInfo.publicSourceDir ?: context.applicationInfo.sourceDir
        val sourceFile = sourcePath?.let { File(it) }
        if (sourceFile == null || !sourceFile.exists()) {
            return@withContext ApkExportResult.Failed("Original APK source not found on this device.")
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            return@withContext try {
                val resolver = context.contentResolver
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, info.fileName)
                    put(MediaStore.Downloads.MIME_TYPE, APK_MIME)
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val itemUri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: return@withContext ApkExportResult.Failed("Could not create APK entry in Downloads.")

                resolver.openOutputStream(itemUri)?.use { out ->
                    sourceFile.inputStream().use { input ->
                        input.copyTo(out)
                    }
                } ?: return@withContext ApkExportResult.Failed("Could not write APK bytes to Downloads.")

                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(itemUri, values, null, null)

                ApkExportResult.SavedToDownloads(
                    uri = itemUri,
                    label = "Saved to Downloads/${info.fileName} (${info.sizeLabel})"
                )
            } catch (e: Exception) {
                ApkExportResult.Failed(e.localizedMessage ?: "Failed to save APK to Downloads.")
            }
        }

        ApkExportResult.NeedsDocumentPicker(info.fileName)
    }

    suspend fun writeApkToUri(context: Context, destinationUri: Uri): ApkExportResult =
        withContext(Dispatchers.IO) {
            val info = readApkInfo(context)
            val sourcePath = context.applicationInfo.publicSourceDir ?: context.applicationInfo.sourceDir
            val sourceFile = sourcePath?.let { File(it) }
            if (sourceFile == null || !sourceFile.exists()) {
                return@withContext ApkExportResult.Failed("Original APK source not found.")
            }
            try {
                context.contentResolver.openOutputStream(destinationUri)?.use { out ->
                    sourceFile.inputStream().use { input ->
                        input.copyTo(out)
                    }
                } ?: return@withContext ApkExportResult.Failed("Could not open target file.")

                ApkExportResult.SavedToDownloads(
                    uri = destinationUri,
                    label = "Saved ${info.fileName} (${info.sizeLabel})"
                )
            } catch (e: Exception) {
                ApkExportResult.Failed(e.localizedMessage ?: "Failed to export APK.")
            }
        }

    suspend fun prepareShareApkIntent(context: Context): Intent? = withContext(Dispatchers.IO) {
        val info = readApkInfo(context)
        val sourcePath = context.applicationInfo.publicSourceDir ?: context.applicationInfo.sourceDir
        val sourceFile = sourcePath?.let { File(it) } ?: return@withContext null
        if (!sourceFile.exists()) return@withContext null

        return@withContext try {
            val dir = File(context.cacheDir, "shared_apks").apply { mkdirs() }
            val cachedApk = File(dir, info.fileName)
            sourceFile.inputStream().use { input ->
                cachedApk.outputStream().use { out ->
                    input.copyTo(out)
                }
            }
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                cachedApk
            )
            val share = Intent(Intent.ACTION_SEND).apply {
                type = APK_MIME
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Super Jarvis AI Android App (${info.fileName})")
                putExtra(
                    Intent.EXTRA_TEXT,
                    "Jarvis AI Android App install karein (Hindi & English Voice Assistant + Phone Control)."
                )
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            Intent.createChooser(share, "Share ${info.fileName}").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } catch (_: Exception) {
            null
        }
    }
}
