package com.jaafar.drop.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import java.io.File

enum class OpenFileOutcome {
    OPENED,
    INSTALLING_APK,
    NEEDS_UNKNOWN_SOURCES_PERMISSION
}

object DeviceFileOpener {

    fun isApkFile(fileName: String, mimeType: String? = null): Boolean {
        return fileName.lowercase().endsWith(".apk") ||
            mimeType.equals("application/vnd.android.package-archive", ignoreCase = true)
    }

    fun openOrInstall(context: Context, path: String, mimeType: String? = null): Result<OpenFileOutcome> {
        val file = File(path)
        if (!file.exists()) {
            return Result.failure(IllegalStateException("File not found: ${file.name}"))
        }
        return runCatching {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            if (isApkFile(file.name, mimeType)) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                    !context.packageManager.canRequestPackageInstalls()
                ) {
                    val permIntent = Intent(
                        Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:${context.packageName}")
                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(permIntent)
                    return@runCatching OpenFileOutcome.NEEDS_UNKNOWN_SOURCES_PERMISSION
                }
                val installIntent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, "application/vnd.android.package-archive")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(installIntent)
                return@runCatching OpenFileOutcome.INSTALLING_APK
            }

            val resolvedMime = mimeType
                ?.takeIf { it.isNotBlank() && it != "application/octet-stream" }
                ?: FileCatalogRepository.guessMime(file.name)
            val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, resolvedMime)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try {
                val chooser = Intent.createChooser(viewIntent, file.name)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(chooser)
            } catch (_: Exception) {
                val genericIntent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, "*/*")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                val chooser = Intent.createChooser(genericIntent, file.name)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(chooser)
            }
            OpenFileOutcome.OPENED
        }
    }
}
