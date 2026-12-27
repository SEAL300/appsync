package com.appsync.app.shizuku

import android.os.ParcelFileDescriptor
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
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
        val tmp = File("/data/local/tmp/appsync_${System.currentTimeMillis()}").apply { mkdirs() }
        return try {
            val apks = ArrayList<File>()
            ParcelFileDescriptor.AutoCloseInputStream(file).use { input ->
                if (fileName.endsWith(".zip", ignoreCase = true)) {
                    ZipInputStream(input.buffered()).use { zip ->
                        while (true) {
                            val entry = zip.nextEntry ?: break
                            if (entry.isDirectory || !entry.name.endsWith(".apk", ignoreCase = true)) continue
                            apks += copyTo(zip, File(tmp, "${apks.size}_${File(entry.name).name}"))
                        }
                    }
                } else {
                    apks += copyTo(input, File(tmp, "base.apk"))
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

    private fun copyTo(input: InputStream, target: File): File {
        FileOutputStream(target).use { out -> input.copyTo(out, 64 * 1024) }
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
}
