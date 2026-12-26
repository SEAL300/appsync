package com.appsync.app.data

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import androidx.core.graphics.drawable.toBitmap
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipFile
import java.util.concurrent.ConcurrentHashMap

data class ReceivedFileMetadata(
    val displayName: String,
    val packageName: String,
    val versionName: String,
    val versionCode: Long,
    val icon: Bitmap?
)

/** Reads real package metadata from a received APK or the base APK inside a split archive. */
object ReceivedFileReader {
    private data class Cached(val modified: Long, val metadata: ReceivedFileMetadata)
    private val cache = ConcurrentHashMap<String, Cached>()

    fun read(context: Context, file: File): ReceivedFileMetadata? {
        cache[file.absolutePath]?.takeIf { it.modified == file.lastModified() }?.let { return it.metadata }
        val result = readUncached(context, file)
        if (result != null) cache[file.absolutePath] = Cached(file.lastModified(), result)
        return result
    }

    fun prune(files: List<File>) {
        val paths = files.mapTo(HashSet()) { it.absolutePath }
        cache.keys.retainAll(paths)
    }

    private fun readUncached(context: Context, file: File): ReceivedFileMetadata? {
        var temporary: File? = null
        return try {
            val apk = if (file.name.endsWith(".zip", ignoreCase = true)) {
                ZipFile(file).use { zip ->
                    val entry = zip.entries().asSequence().firstOrNull {
                        !it.isDirectory && it.name.endsWith(".apk", ignoreCase = true) && it.name.substringAfterLast('/') == "base.apk"
                    } ?: zip.entries().asSequence().firstOrNull { !it.isDirectory && it.name.endsWith(".apk", ignoreCase = true) }
                        ?: return null
                    temporary = File(context.cacheDir, "appsync_received_${System.nanoTime()}.apk")
                    zip.getInputStream(entry).use { input -> FileOutputStream(temporary!!).use { input.copyTo(it) } }
                    temporary!!
                }
            } else file
            val pm = context.packageManager
            val info = archiveInfo(pm, apk) ?: return null
            val appInfo = info.applicationInfo ?: return null
            appInfo.sourceDir = apk.absolutePath
            appInfo.publicSourceDir = apk.absolutePath
            val name = runCatching { pm.getApplicationLabel(appInfo).toString() }.getOrDefault(info.packageName)
            val iconSize = (48 * context.resources.displayMetrics.density).toInt().coerceAtLeast(1)
            val icon = runCatching { pm.getApplicationIcon(appInfo).toBitmap(iconSize, iconSize) }.getOrNull()
            val versionCode = if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else {
                @Suppress("DEPRECATION") info.versionCode.toLong()
            }
            ReceivedFileMetadata(name.ifBlank { info.packageName }, info.packageName, info.versionName ?: "?", versionCode, icon)
        } catch (_: Exception) {
            null
        } finally {
            temporary?.delete()
        }
    }

    @Suppress("DEPRECATION")
    private fun archiveInfo(pm: PackageManager, file: File): PackageInfo? = if (Build.VERSION.SDK_INT >= 33) {
        pm.getPackageArchiveInfo(file.absolutePath, PackageManager.PackageInfoFlags.of(0L))
    } else {
        pm.getPackageArchiveInfo(file.absolutePath, 0)
    }
}
