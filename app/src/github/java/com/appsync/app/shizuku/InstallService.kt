package com.appsync.app.shizuku

import android.os.ParcelFileDescriptor
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.util.UUID
import java.util.zip.ZipInputStream
import kotlin.system.exitProcess

/**
 * Runs inside the Shizuku server process with shell privileges (not inside the app).
 * It copies the app files to a temp folder and installs them with `pm install-*`, which is silent.
 */
class InstallService : IInstallService.Stub() {

    override fun destroy() {
        exitProcess(0)
    }

    override fun install(file: ParcelFileDescriptor, fileName: String, showAsPlayStore: Boolean): String {
        val tmp = File("/data/local/tmp/appsync_${UUID.randomUUID()}").apply { mkdirs() }
        return try {
            val apks = ArrayList<File>()
            var totalExtracted = 0L
            ParcelFileDescriptor.AutoCloseInputStream(file).use { input ->
                if (fileName.endsWith(".zip", ignoreCase = true)) {
                    ZipInputStream(input.buffered()).use { zip ->
                        while (true) {
                            val entry = zip.nextEntry ?: break
                            if (entry.isDirectory || !entry.name.endsWith(".apk", ignoreCase = true)) continue
                            if (apks.size >= MAX_SPLIT_APKS) {
                                return "Too many APK files inside the ZIP (max $MAX_SPLIT_APKS)"
                            }
                            val remaining = MAX_TOTAL_EXTRACTED_BYTES - totalExtracted
                            if (remaining <= 0L) {
                                return "ZIP archive exceeds the maximum allowed size"
                            }
                            val safeName = File(entry.name).name.ifBlank { "split.apk" }
                            val extracted = copyTo(zip, File(tmp, "${apks.size}_$safeName"), remaining)
                            totalExtracted += extracted.length()
                            apks += extracted
                        }
                    }
                } else {
                    apks += copyTo(input, File(tmp, "base.apk"), MAX_TOTAL_EXTRACTED_BYTES)
                }
            }
            if (apks.isEmpty()) return "No APK files found inside the ZIP"
            commit(apks, showAsPlayStore)
            ""
        } catch (e: Throwable) {
            e.message ?: e.javaClass.simpleName
        } finally {
            tmp.deleteRecursively()
        }
    }

    private fun copyTo(input: InputStream, target: File, maxBytes: Long): File {
        val buffer = ByteArray(64 * 1024)
        var copied = 0L
        FileOutputStream(target).use { out ->
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                copied += read
                if (copied > maxBytes) {
                    throw IOException("APK exceeds the maximum allowed size")
                }
                out.write(buffer, 0, read)
            }
        }
        target.setReadable(true, false)
        return target
    }

    private fun commit(apks: List<File>, showAsPlayStore: Boolean) {
        val total = apks.sumOf { it.length() }
        val installerArgs = if (showAsPlayStore) arrayOf("-i", "com.android.vending") else emptyArray()
        val (createCode, createOut) = run(*(arrayOf("pm", "install-create", "-r") + installerArgs + arrayOf("-S", total.toString())))
        val sessionId = Regex("\\[(\\d+)]").find(createOut)?.groupValues?.get(1)
        if (createCode != 0 || sessionId == null) error("Could not start install: ${createOut.trim()}")
        try {
            apks.forEachIndexed { i, apk ->
                val (code, out) = run("pm", "install-write", "-S", apk.length().toString(), sessionId, "split_$i.apk", apk.absolutePath)
                if (code != 0 || !out.contains("Success")) error("Could not write ${apk.name}: ${out.trim()}")
            }
            val (code, out) = run("pm", "install-commit", sessionId)
            if (code != 0 || !out.contains("Success")) error(out.trim().ifEmpty { "Install failed" })
        } catch (e: Throwable) {
            run("pm", "install-abandon", sessionId)
            throw e
        }
    }

    private fun run(vararg cmd: String): Pair<Int, String> {
        val process = ProcessBuilder(*cmd).redirectErrorStream(true).start()
        val output = process.inputStream.bufferedReader().readText()
        return process.waitFor() to output
    }

    private companion object {
        const val MAX_SPLIT_APKS = 100
        const val MAX_TOTAL_EXTRACTED_BYTES = 2L * 1024L * 1024L * 1024L
    }
}
