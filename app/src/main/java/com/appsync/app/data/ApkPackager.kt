package com.appsync.app.data

import android.content.Context
import com.appsync.app.model.AppItem
import com.appsync.app.model.AppFileNames
import com.appsync.app.util.sanitizeFileName
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.FilterOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object ApkPackager {
    const val BUFFER_SIZE = 256 * 1024

    fun extension(item: AppItem) = if (item.isSplitApk) "zip" else "apk"

    fun mimeType(item: AppItem) =
        if (item.isSplitApk) "application/zip" else "application/vnd.android.package-archive"

    /** "com.example.app_v42.apk" */
    fun fileName(item: AppItem) = AppFileNames.forPackage(item.packageName, item.versionCode, item.isSplitApk)

    /**
     * Streams the app into [out]: the plain .apk, or a .zip holding base + split APKs.
     * Nothing is written to temporary storage. [onBytes] receives the number of source bytes read.
     */
    fun writeApp(item: AppItem, out: OutputStream, job: Job?, onBytes: (Long) -> Unit) {
        val base = item.sourceDir ?: throw IOException("APK file is not accessible")
        if (!item.isSplitApk) {
            FileInputStream(base).use { copy(it, out, job, onBytes) }
            out.flush()
            return
        }
        // APKs are already compressed, so the zip uses level 0 (fast, no CPU burn).
        ZipOutputStream(NonClosingOutputStream(out)).use { zip ->
            zip.setLevel(Deflater.NO_COMPRESSION)
            for (path in listOf(base) + item.splitSourceDirs) {
                val file = File(path)
                zip.putNextEntry(ZipEntry(file.name))
                FileInputStream(file).use { copy(it, zip, job, onBytes) }
                zip.closeEntry()
            }
        }
        out.flush()
    }

    fun copy(input: InputStream, output: OutputStream, job: Job?, onBytes: (Long) -> Unit): Long {
        val buffer = ByteArray(BUFFER_SIZE)
        var total = 0L
        while (true) {
            job?.ensureActive()
            val read = input.read(buffer)
            if (read < 0) break
            output.write(buffer, 0, read)
            total += read
            onBytes(read.toLong())
        }
        return total
    }

    /** Copies/zips the app into cache so it can be handed to the Android share sheet. */
    fun prepareForShare(context: Context, item: AppItem, job: Job?, onBytes: (Long) -> Unit): File {
        val dir = File(context.cacheDir, "shared_apks").apply { mkdirs() }
        val target = File(dir, fileName(item))
        try {
            BufferedOutputStream(FileOutputStream(target), BUFFER_SIZE).use { out ->
                writeApp(item, out, job, onBytes)
            }
        } catch (e: Throwable) {
            target.delete()
            throw e
        }
        return target
    }

    fun cleanShareCache(context: Context) {
        val dir = File(context.cacheDir, "shared_apks")
        val cutoff = System.currentTimeMillis() - 6L * 60 * 60 * 1000
        dir.listFiles()?.forEach { if (it.lastModified() < cutoff) it.delete() }
    }
}

/** Lets a ZipOutputStream be closed (freeing its Deflater) without closing the real stream. */
private class NonClosingOutputStream(out: OutputStream) : FilterOutputStream(out) {
    override fun write(b: ByteArray, off: Int, len: Int) {
        out.write(b, off, len)
    }

    override fun close() {
        flush()
    }
}
