package com.appsync.app.install

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.zip.ZipFile

/** Validates the actual package and (when supplied) signer before accepting an incoming APK. */
object ApkValidator {
    fun validate(
        context: Context,
        file: File,
        expectedPackage: String,
        expectedSignature: String,
        split: Boolean,
        expectedVersionCode: Long
    ): Boolean {
        return try {
            if (!split) return isValidApk(context.packageManager, file, expectedPackage, expectedSignature, expectedVersionCode)
            ZipFile(file).use { archive ->
                val entries = archive.entries().asSequence()
                    .filter { !it.isDirectory && it.name.endsWith(".apk", ignoreCase = true) }
                    .toList()
                if (entries.isEmpty()) return false
                for ((index, entry) in entries.withIndex()) {
                    if (entry.size > MAX_APK_ENTRY_BYTES) return false
                    val temporary = File(context.cacheDir, "appsync_validate_${System.nanoTime()}_$index.apk")
                    try {
                        archive.getInputStream(entry).use { input ->
                            FileOutputStream(temporary).use { output ->
                                val buffer = ByteArray(64 * 1024)
                                var copied = 0L
                                while (true) {
                                    val read = input.read(buffer)
                                    if (read < 0) break
                                    copied += read
                                    if (copied > MAX_APK_ENTRY_BYTES) throw IllegalArgumentException("Split APK entry is too large")
                                    output.write(buffer, 0, read)
                                }
                            }
                        }
                        if (!isValidApk(context.packageManager, temporary, expectedPackage, expectedSignature, expectedVersionCode)) return false
                    } finally {
                        temporary.delete()
                    }
                }
                true
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun isValidApk(
        pm: PackageManager,
        file: File,
        expectedPackage: String,
        expectedSignature: String,
        expectedVersionCode: Long
    ): Boolean {
        val info = archiveInfo(pm, file) ?: return false
        if (info.packageName != expectedPackage) return false
        val actualVersion = if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else info.versionCode.toLong()
        if (expectedVersionCode > 0L && actualVersion != expectedVersionCode) return false
        val actualSigner = signerHash(info)
        if (actualSigner.isBlank()) return false
        if (expectedSignature.isNotBlank() && actualSigner != expectedSignature) return false
        val installedSigner = installedSignerHash(pm, expectedPackage)
        return installedSigner == null || installedSigner == actualSigner
    }

    @Suppress("DEPRECATION")
    private fun installedSignerHash(pm: PackageManager, packageName: String): String? {
        val info = try {
            if (Build.VERSION.SDK_INT >= 33) {
                pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(
                    (if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES).toLong()
                ))
            } else {
                val flags = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES
                pm.getPackageInfo(packageName, flags)
            }
        } catch (_: PackageManager.NameNotFoundException) {
            return null
        }
        return signerHash(info).takeIf { it.isNotBlank() }
    }

    @Suppress("DEPRECATION")
    private fun archiveInfo(pm: PackageManager, file: File): PackageInfo? {
        val flags = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES
        return if (Build.VERSION.SDK_INT >= 33) {
            pm.getPackageArchiveInfo(file.absolutePath, PackageManager.PackageInfoFlags.of(flags.toLong()))
        } else {
            pm.getPackageArchiveInfo(file.absolutePath, flags)
        }
    }

    @Suppress("DEPRECATION")
    private fun signerHash(info: PackageInfo): String {
        val signatures = (if (Build.VERSION.SDK_INT >= 28) {
            info.signingInfo?.apkContentsSigners
        } else {
            info.signatures
        }) ?: return ""
        if (signatures.isEmpty()) return ""
        val individual = signatures.map { sha256(it.toByteArray()) }.sorted().joinToString(",")
        return sha256(individual.toByteArray(Charsets.UTF_8))
    }

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    private const val MAX_APK_ENTRY_BYTES = 2L * 1024L * 1024L * 1024L
}
