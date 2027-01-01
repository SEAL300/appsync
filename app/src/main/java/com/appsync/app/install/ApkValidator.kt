package com.appsync.app.install

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.zip.ZipFile

/** Performs structural APK validation and reports advertised-metadata mismatches separately. */
object ApkValidator {
    /**
     * Checks that the upload is a readable, signed APK (or a coherent split-APK archive).
     * Advertised package/version/signature mismatches are intentionally not rejected here:
     * the receiver stores the file and asks the user before attempting installation.
     */
    fun validate(
        context: Context,
        file: File,
        expectedPackage: String,
        expectedSignature: String,
        split: Boolean,
        expectedVersionCode: Long
    ): Boolean {
        return try {
            val entries = if (split) extractSplitEntries(context, file) else listOf(file)
            if (entries.isEmpty()) return false
            var commonPackage: String? = null
            var commonSigner: String? = null
            try {
                for (apk in entries) {
                    val info = archiveInfo(context.packageManager, apk) ?: return false
                    val signer = signerHash(info)
                    if (signer.isBlank()) return false
                    if (commonPackage != null && commonPackage != info.packageName) return false
                    if (commonSigner != null && commonSigner != signer) return false
                    commonPackage = info.packageName
                    commonSigner = signer
                }
                true
            } finally {
                if (split) entries.forEach { it.delete() }
            }
        } catch (_: Exception) {
            false
        }
    }

    /** Returns a user-facing mismatch explanation, or null when metadata matches. */
    fun mismatchReason(
        context: Context,
        file: File,
        expectedPackage: String,
        expectedSignature: String,
        split: Boolean,
        expectedVersionCode: Long
    ): String? {
        return try {
            val entries = if (split) extractSplitEntries(context, file) else listOf(file)
            if (entries.isEmpty()) return "The received archive contains no APK files."
            val reasons = linkedSetOf<String>()
            try {
                for (apk in entries) {
                    val info = archiveInfo(context.packageManager, apk)
                        ?: return "The received file is not a readable APK. It was kept, but cannot be verified."
                    if (info.packageName != expectedPackage) {
                        reasons += "APK package is ${info.packageName}, but the sender advertised $expectedPackage."
                    }
                    val actualVersion = if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else info.versionCode.toLong()
                    if (expectedVersionCode > 0L && actualVersion != expectedVersionCode) {
                        reasons += "APK version does not match the advertised version."
                    }
                    val actualSigner = signerHash(info)
                    if (actualSigner.isBlank()) return "The APK signing certificate could not be read. It was kept, but cannot be verified."
                    if (expectedSignature.isNotBlank() && actualSigner != expectedSignature) {
                        reasons += "The APK signing certificate differs from the sender's advertised certificate."
                    }
                    val installedPackage = info.packageName
                    val installedSigner = installedSignerHash(context.packageManager, installedPackage)
                    if (installedSigner != null && installedSigner != actualSigner) {
                        reasons += "The APK is signed differently from the installed $installedPackage app. Android may refuse an update."
                    }
                }
            } finally {
                if (split) entries.forEach { it.delete() }
            }
            reasons.takeIf { it.isNotEmpty() }?.joinToString("\n")
        } catch (_: Exception) {
            "The received APK could not be inspected. It was kept, but cannot be safely verified."
        }
    }

    private fun extractSplitEntries(context: Context, file: File): List<File> {
        val result = mutableListOf<File>()
        try {
            ZipFile(file).use { archive ->
                val entries = archive.entries().asSequence()
                    .filter { !it.isDirectory && it.name.endsWith(".apk", ignoreCase = true) }
                    .toList()
                if (entries.isEmpty()) return emptyList()
                if (entries.size > MAX_SPLIT_APK_COUNT) {
                    throw IllegalArgumentException("Split APK archive contains too many APK files")
                }
                var totalCopied = 0L
                for ((index, entry) in entries.withIndex()) {
                    if (entry.size > MAX_APK_ENTRY_BYTES) throw IllegalArgumentException("Split APK entry is too large")
                    val temporary = File(context.cacheDir, "appsync_validate_${System.nanoTime()}_$index.apk")
                    // Track the file before writing so failures also remove partial entries.
                    result += temporary
                    archive.getInputStream(entry).use { input ->
                        FileOutputStream(temporary).use { output ->
                            val buffer = ByteArray(64 * 1024)
                            var copied = 0L
                            while (true) {
                                val read = input.read(buffer)
                                if (read < 0) break
                                copied += read
                                totalCopied += read
                                if (copied > MAX_APK_ENTRY_BYTES || totalCopied > MAX_TOTAL_SPLIT_BYTES) {
                                    throw IllegalArgumentException("Split APK archive exceeds the extraction size limit")
                                }
                                output.write(buffer, 0, read)
                            }
                        }
                    }
                }
            }
            return result
        } catch (error: Exception) {
            result.forEach { it.delete() }
            throw error
        }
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
    private const val MAX_TOTAL_SPLIT_BYTES = 2L * 1024L * 1024L * 1024L
    private const val MAX_SPLIT_APK_COUNT = 64
}
