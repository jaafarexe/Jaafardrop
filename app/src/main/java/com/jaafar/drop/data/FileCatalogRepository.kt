package com.jaafar.drop.data

import android.content.ContentUris
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import com.jaafar.drop.model.FileCategory
import com.jaafar.drop.model.ShareableFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import java.util.Locale

data class StorageEntry(
    val file: File,
    val isDirectory: Boolean,
    val itemCount: Int = 0
)

class FileCatalogRepository(private val context: Context) {

    fun getOwnApkFile(): ShareableFile {
        val info = context.applicationInfo
        val apkFile = File(info.sourceDir)
        return ShareableFile(
            id = "self_apk",
            name = "Jaafardrop_v1.3.apk",
            sizeBytes = apkFile.length(),
            mimeType = "application/vnd.android.package-archive",
            category = FileCategory.APPS,
            absolutePath = apkFile.absolutePath,
            packageName = context.packageName,
            subtitle = "Jaafardrop App Installer"
        )
    }

    suspend fun exportOwnApkToCache(): File = withContext(Dispatchers.IO) {
        val src = File(context.applicationInfo.sourceDir)
        val out = File(context.cacheDir, "Jaafardrop.apk")
        src.inputStream().use { input ->
            out.outputStream().use { output ->
                input.copyTo(output, bufferSize = 256 * 1024)
            }
        }
        out
    }

    suspend fun loadInstalledApps(includeSystem: Boolean = false): List<ShareableFile> =
        withContext(Dispatchers.IO) {
            val pm = context.packageManager
            val apps = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getInstalledApplications(PackageManager.ApplicationInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.getInstalledApplications(0)
            }

            val items = apps.mapNotNull { app ->
                val isSystem = (app.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                if (isSystem && !includeSystem && app.packageName != context.packageName) return@mapNotNull null
                val source = app.sourceDir ?: return@mapNotNull null
                val apkFile = File(source)
                if (!apkFile.exists()) return@mapNotNull null
                val label = pm.getApplicationLabel(app).toString().ifBlank { app.packageName }
                val pkgInfo = runCatching {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        pm.getPackageInfo(app.packageName, PackageManager.PackageInfoFlags.of(0L))
                    } else {
                        @Suppress("DEPRECATION")
                        pm.getPackageInfo(app.packageName, 0)
                    }
                }.getOrNull()
                val version = pkgInfo?.versionName ?: ""
                val safeName = label.replace(Regex("[^a-zA-Z0-9\\u0600-\\u06FF._-]"), "_")
                ShareableFile(
                    id = "app_${app.packageName}",
                    name = if (version.isNotBlank()) "${safeName}_v${version}.apk" else "${safeName}.apk",
                    sizeBytes = apkFile.length(),
                    mimeType = "application/vnd.android.package-archive",
                    category = FileCategory.APPS,
                    absolutePath = apkFile.absolutePath,
                    packageName = app.packageName,
                    subtitle = "$label • $version",
                    lastModified = apkFile.lastModified()
                )
            }.sortedWith(
                compareByDescending<ShareableFile> { it.packageName == context.packageName }
                    .thenBy { it.subtitle.lowercase(Locale.ROOT) }
            )
            items
        }

    fun loadAppIconBitmap(packageName: String): Bitmap? {
        return try {
            val drawable = context.packageManager.getApplicationIcon(packageName)
            drawableToBitmap(drawable)
        } catch (_: Exception) {
            null
        }
    }

    private fun drawableToBitmap(drawable: Drawable): Bitmap {
        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            return drawable.bitmap
        }
        val width = drawable.intrinsicWidth.coerceAtLeast(96)
        val height = drawable.intrinsicHeight.coerceAtLeast(96)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return bitmap
    }

    suspend fun loadMedia(category: FileCategory, limit: Int = 300): List<ShareableFile> =
        withContext(Dispatchers.IO) {
            when (category) {
                FileCategory.APPS -> loadInstalledApps(false)
                FileCategory.PHOTOS -> queryMediaStore(
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    FileCategory.PHOTOS,
                    "image/*",
                    limit
                )
                FileCategory.VIDEOS -> queryMediaStore(
                    MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                    FileCategory.VIDEOS,
                    "video/*",
                    limit
                )
                FileCategory.AUDIO -> queryMediaStore(
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                    FileCategory.AUDIO,
                    "audio/*",
                    limit
                )
                FileCategory.DOCUMENTS -> queryDocumentsAndArchives(limit)
                FileCategory.STORAGE -> emptyList()
            }
        }

    private fun queryMediaStore(
        contentUri: Uri,
        category: FileCategory,
        fallbackMime: String,
        limit: Int
    ): List<ShareableFile> {
        val list = mutableListOf<ShareableFile>()
        val projection = arrayOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.MIME_TYPE,
            MediaStore.MediaColumns.DATE_MODIFIED,
            MediaStore.MediaColumns.DATA
        )
        val sortOrder = "${MediaStore.MediaColumns.DATE_MODIFIED} DESC"
        try {
            context.contentResolver.query(contentUri, projection, null, null, sortOrder)?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.MIME_TYPE)
                val dateCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_MODIFIED)
                val dataCol = cursor.getColumnIndex(MediaStore.MediaColumns.DATA)

                while (cursor.moveToNext() && list.size < limit) {
                    val id = cursor.getLong(idCol)
                    val name = cursor.getString(nameCol) ?: "file_$id"
                    val size = cursor.getLong(sizeCol)
                    if (size <= 0L) continue
                    val mime = cursor.getString(mimeCol) ?: fallbackMime
                    val date = cursor.getLong(dateCol) * 1000L
                    val path = if (dataCol >= 0) cursor.getString(dataCol) else null
                    val uri = ContentUris.withAppendedId(contentUri, id)
                    list.add(
                        ShareableFile(
                            id = "${category.name}_$id",
                            name = name,
                            sizeBytes = size,
                            mimeType = mime,
                            category = category,
                            uriString = uri.toString(),
                            absolutePath = path,
                            subtitle = formatSize(size),
                            lastModified = date
                        )
                    )
                }
            }
        } catch (_: SecurityException) {
        } catch (_: Exception) {
        }
        return list
    }

    private fun queryDocumentsAndArchives(limit: Int): List<ShareableFile> {
        val list = mutableListOf<ShareableFile>()
        val uri = MediaStore.Files.getContentUri("external")
        val projection = arrayOf(
            MediaStore.Files.FileColumns._ID,
            MediaStore.Files.FileColumns.DISPLAY_NAME,
            MediaStore.Files.FileColumns.SIZE,
            MediaStore.Files.FileColumns.MIME_TYPE,
            MediaStore.Files.FileColumns.DATE_MODIFIED,
            MediaStore.Files.FileColumns.DATA
        )
        val extensions = setOf(
            "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "csv",
            "zip", "rar", "7z", "tar", "gz", "apk", "xapk", "json", "xml", "epub"
        )
        try {
            context.contentResolver.query(
                uri,
                projection,
                "${MediaStore.Files.FileColumns.SIZE} > 0",
                null,
                "${MediaStore.Files.FileColumns.DATE_MODIFIED} DESC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DISPLAY_NAME)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.SIZE)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.MIME_TYPE)
                val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DATE_MODIFIED)
                val dataCol = cursor.getColumnIndex(MediaStore.Files.FileColumns.DATA)

                while (cursor.moveToNext() && list.size < limit) {
                    val name = cursor.getString(nameCol) ?: continue
                    val ext = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
                    if (ext !in extensions) continue
                    val id = cursor.getLong(idCol)
                    val size = cursor.getLong(sizeCol)
                    val mime = cursor.getString(mimeCol) ?: guessMime(name)
                    val date = cursor.getLong(dateCol) * 1000L
                    val path = if (dataCol >= 0) cursor.getString(dataCol) else null
                    val itemUri = ContentUris.withAppendedId(uri, id)
                    list.add(
                        ShareableFile(
                            id = "doc_$id",
                            name = name,
                            sizeBytes = size,
                            mimeType = mime,
                            category = FileCategory.DOCUMENTS,
                            uriString = itemUri.toString(),
                            absolutePath = path,
                            subtitle = "${ext.uppercase(Locale.ROOT)} • ${formatSize(size)}",
                            lastModified = date
                        )
                    )
                }
            }
        } catch (_: Exception) {
        }

        // Also scan Download/Jaafardrop and Download/ directly if accessible
        if (list.isEmpty()) {
            val dl = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            if (dl != null && dl.exists()) {
                dl.listFiles()?.filter { it.isFile && it.length() > 0 }?.take(limit)?.forEach { f ->
                    list.add(fileToShareable(f, FileCategory.DOCUMENTS))
                }
            }
        }
        return list
    }

    suspend fun listDirectory(dir: File): List<StorageEntry> = withContext(Dispatchers.IO) {
        val children = dir.listFiles() ?: return@withContext emptyList()
        children
            .filter { !it.name.startsWith(".") }
            .sortedWith(compareByDescending<File> { it.isDirectory }.thenBy { it.name.lowercase(Locale.ROOT) })
            .map { f ->
                StorageEntry(
                    file = f,
                    isDirectory = f.isDirectory,
                    itemCount = if (f.isDirectory) (f.list()?.size ?: 0) else 0
                )
            }
    }

    fun fileToShareable(file: File, category: FileCategory = FileCategory.STORAGE): ShareableFile {
        return ShareableFile(
            id = "file_${file.absolutePath.hashCode()}",
            name = file.name,
            sizeBytes = file.length(),
            mimeType = guessMime(file.name),
            category = category,
            absolutePath = file.absolutePath,
            subtitle = formatSize(file.length()),
            lastModified = file.lastModified()
        )
    }

    fun uriToShareable(uri: Uri): ShareableFile? {
        var name = uri.lastPathSegment?.substringAfterLast('/') ?: "shared_file"
        var size = -1L
        try {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) name = cursor.getString(nameIdx) ?: name
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) size = cursor.getLong(sizeIdx)
                }
            }
        } catch (_: Exception) {
        }
        if (size <= 0L) {
            size = runCatching {
                context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: -1L
            }.getOrDefault(-1L)
        }
        val mime = context.contentResolver.getType(uri) ?: guessMime(name)
        return ShareableFile(
            id = "uri_${uri.toString().hashCode()}",
            name = name,
            sizeBytes = size.coerceAtLeast(0L),
            mimeType = mime,
            category = FileCategory.STORAGE,
            uriString = uri.toString(),
            subtitle = if (size > 0) formatSize(size) else mime,
            lastModified = System.currentTimeMillis()
        )
    }

    fun openInputStream(item: ShareableFile): InputStream? {
        item.absolutePath?.let { p ->
            val f = File(p)
            if (f.exists() && f.canRead()) {
                return FileInputStream(f)
            }
        }
        item.toUri()?.let { uri ->
            return context.contentResolver.openInputStream(uri)
        }
        return null
    }

    fun getOutputDirectory(subFolder: String? = null): File {
        val downloads = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        val base = File(downloads, "Jaafardrop")
        val target = if (subFolder.isNullOrBlank()) base else File(base, subFolder)
        if (!target.exists()) target.mkdirs()
        return target
    }

    fun createUniqueTargetFile(directory: File, originalName: String): File {
        if (!directory.exists()) directory.mkdirs()
        val cleanName = originalName.replace(Regex("[\\\\/:*?\"<>|]"), "_").ifBlank { "received_file" }
        var candidate = File(directory, cleanName)
        if (!candidate.exists()) return candidate
        val dot = cleanName.lastIndexOf('.')
        val stem = if (dot > 0) cleanName.substring(0, dot) else cleanName
        val ext = if (dot > 0) cleanName.substring(dot) else ""
        var idx = 1
        while (candidate.exists()) {
            candidate = File(directory, "$stem ($idx)$ext")
            idx++
        }
        return candidate
    }

    companion object {
        fun guessMime(fileName: String): String {
            val ext = fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
            if (ext == "apk") return "application/vnd.android.package-archive"
            return MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "application/octet-stream"
        }

        fun formatSize(bytes: Long): String {
            if (bytes < 1024) return "$bytes B"
            val kb = bytes / 1024.0
            if (kb < 1024) return String.format(Locale.US, "%.1f KB", kb)
            val mb = kb / 1024.0
            if (mb < 1024) return String.format(Locale.US, "%.1f MB", mb)
            val gb = mb / 1024.0
            return String.format(Locale.US, "%.2f GB", gb)
        }
    }
}
