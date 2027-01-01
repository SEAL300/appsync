package com.appsync.app.data

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import com.appsync.app.model.AppItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

object AppScanner {
    private const val SCAN_THREADS = 4
    private data class CachedApp(val lastUpdateTime: Long, val item: AppItem)
    private data class CachedSignature(val lastUpdateTime: Long, val value: String)
    private val scanCache = ConcurrentHashMap<String, CachedApp>()
    private val signatureCache = ConcurrentHashMap<String, CachedSignature>()

    /** Reads user apps first, parallelizes package metadata work, and caches unchanged packages. */
    fun scan(context: Context): List<AppItem> {
        val pm = context.packageManager
        val packages = loadPackages(pm)
        val executor = Executors.newFixedThreadPool(SCAN_THREADS)
        val scanned = try {
            executor.invokeAll(packages.map { pkg -> Callable {
                runCatching {
                    val cached = scanCache[pkg.packageName]
                    val item = if (cached?.lastUpdateTime == pkg.lastUpdateTime) cached.item
                    else toItem(pm, pkg)?.also { scanCache[pkg.packageName] = CachedApp(pkg.lastUpdateTime, it) }
                    item
                }.getOrNull()
            } }).mapNotNull { runCatching { it.get() }.getOrNull() }
        } finally {
            executor.shutdown()
        }
        val present = packages.mapTo(HashSet()) { it.packageName }
        scanCache.keys.retainAll(present)
        return scanned.sortedWith(compareBy<AppItem>({ it.isSystemApp }, { it.appName.lowercase(java.util.Locale.ROOT) }))
    }

    /** Adds signing-certificate hashes in parallel and reuses hashes until an app is updated. */
    fun withSignatures(context: Context, items: List<AppItem>): List<AppItem> {
        val pm = context.packageManager
        val present = items.mapTo(HashSet()) { it.packageName }
        signatureCache.keys.retainAll(present)

        val executor = Executors.newFixedThreadPool(SCAN_THREADS)
        return try {
            val futures = executor.invokeAll(items.map { item -> Callable {
                val cached = signatureCache[item.packageName]
                    ?.takeIf { it.lastUpdateTime == item.lastUpdateTime }
                val signature = cached?.value ?: signatureOf(pm, item.packageName).also {
                    signatureCache[item.packageName] = CachedSignature(item.lastUpdateTime, it)
                }
                item.copy(signature = signature)
            } })
            futures.mapIndexed { index, future ->
                runCatching { future.get() }.getOrElse { items[index].copy(signature = "") }
            }
        } finally {
            executor.shutdown()
        }
    }

    private fun signatureOf(pm: PackageManager, packageName: String): String = runCatching {
        val info = if (Build.VERSION.SDK_INT >= 33) {
            pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong()))
        } else if (Build.VERSION.SDK_INT >= 28) {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(packageName, PackageManager.GET_SIGNING_CERTIFICATES)
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(packageName, PackageManager.GET_SIGNATURES)
        }
        val signers = if (Build.VERSION.SDK_INT >= 28) {
            info.signingInfo?.apkContentsSigners
        } else {
            @Suppress("DEPRECATION")
            info.signatures
        }
        if (signers == null || signers.isEmpty()) {
            ""
        } else {
            sha256(signers.map { sha256(it.toByteArray()) }.sorted().joinToString(",").toByteArray())
        }
    }.getOrDefault("")

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    private fun loadPackages(pm: PackageManager): List<PackageInfo> {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getInstalledPackages(PackageManager.PackageInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.getInstalledPackages(0)
            }
        } catch (_: Exception) {
            // Huge package lists can overflow the binder buffer (TransactionTooLargeException).
            // Fall back to querying one package at a time.
            val infos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getInstalledApplications(PackageManager.ApplicationInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.getInstalledApplications(0)
            }
            infos.mapNotNull { ai ->
                runCatching {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        pm.getPackageInfo(ai.packageName, PackageManager.PackageInfoFlags.of(0L))
                    } else {
                        @Suppress("DEPRECATION")
                        pm.getPackageInfo(ai.packageName, 0)
                    }
                }.getOrNull()
            }
        }
    }

    private fun toItem(pm: PackageManager, pkg: PackageInfo): AppItem? {
        val info = pkg.applicationInfo ?: return null
        val sourceDir = info.sourceDir ?: return null
        val flags = info.flags
        val isSystem = (flags and ApplicationInfo.FLAG_SYSTEM) != 0
        val isUpdatedSystem = (flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
        val splits = info.splitSourceDirs?.toList().orEmpty()
        val size = File(sourceDir).length() + splits.sumOf { File(it).length() }

        val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            pkg.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            pkg.versionCode.toLong()
        }

        return AppItem(
            appName = info.loadLabel(pm).toString().ifBlank { pkg.packageName },
            packageName = pkg.packageName,
            versionName = pkg.versionName ?: "?",
            versionCode = versionCode,
            sizeBytes = size,
            isSplitApk = splits.isNotEmpty(),
            isSystemApp = isSystem && !isUpdatedSystem,
            sourceDir = sourceDir,
            splitSourceDirs = splits,
            lastUpdateTime = pkg.lastUpdateTime
        )
    }
}

/** Loads launcher icons off the main thread and keeps recent ones in memory. */
object IconCache {
    private val cache = LruCache<String, ImageBitmap>(300)
    private val locks = ConcurrentHashMap<String, Mutex>()

    private fun cacheKey(packageName: String, sizePx: Int) = "$packageName@$sizePx"

    fun peek(packageName: String, sizeDp: Float = 44f, density: Float = 1f): ImageBitmap? =
        cache.get(cacheKey(packageName, (sizeDp * density).toInt().coerceAtLeast(1)))

    suspend fun load(context: Context, packageName: String, sizeDp: Float = 44f): ImageBitmap? {
        val sizePx = (sizeDp * context.resources.displayMetrics.density).toInt().coerceAtLeast(1)
        val key = cacheKey(packageName, sizePx)
        cache.get(key)?.let { return it }
        return withContext(Dispatchers.IO) {
            val lock = locks.getOrPut(key) { Mutex() }
            lock.withLock {
                cache.get(key) ?: runCatching {
                    context.packageManager.getApplicationIcon(packageName)
                        .toBitmap(sizePx, sizePx).asImageBitmap()
                }.getOrNull()?.also { cache.put(key, it) }
            }
        }
    }
}
