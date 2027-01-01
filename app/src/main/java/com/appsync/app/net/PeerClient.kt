package com.appsync.app.net

import android.net.Uri
import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import com.appsync.app.data.ApkPackager
import com.appsync.app.model.AppItem
import com.appsync.app.model.RemoteAppInfo
import com.appsync.app.model.SyncConfig
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import org.json.JSONObject
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume

object PeerClient {
    private const val PAUSED_TRANSFER_TIMEOUT_MS = 15 * 60 * 1000

    data class Pairing(val baseUrl: String, val host: String, val code: String?)

    /** Accepts "192.168.1.5", "192.168.1.5:8988" or a full pairing link from the QR code. */
    fun parsePeer(input: String): Pairing? {
        var text = input.trim()
        if (text.isEmpty() || text.any { it.isWhitespace() }) return null
        if (!text.contains("://")) text = "http://$text"
        val uri = runCatching { Uri.parse(text) }.getOrNull() ?: return null
        val host = uri.host?.takeIf { it.isNotBlank() } ?: return null
        val port = if (uri.port > 0) uri.port else SyncConfig.PORT
        val code = uri.getQueryParameter("code")
            ?: uri.fragment?.substringAfter("code=", "")?.takeIf { it.isNotBlank() }
        return Pairing("http://$host:$port", host, code)
    }

    private fun open(
        url: String,
        code: String,
        method: String = "GET",
        connectTimeout: Int = 5000,
        readTimeout: Int = 20000
    ): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            this.connectTimeout = connectTimeout
            this.readTimeout = readTimeout
            useCaches = false
            setRequestProperty("X-AppSync-Token", code)
        }

    private fun checkStatus(conn: HttpURLConnection) {
        when (val rc = conn.responseCode) {
            200 -> Unit
            401 -> throw IOException("Wrong pair code")
            else -> throw IOException("The other device replied with error $rc")
        }
    }

    /** Returns the other device's name, app list, and automatic-sync opt-in. */
    fun fetchApps(baseUrl: String, code: String): Result<Triple<String, List<RemoteAppInfo>, Boolean>> = runCatching {
        val conn = open("$baseUrl/apps", code)
        try {
            checkStatus(conn)
            val json = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
            val arr = json.getJSONArray("apps")
            val list = ArrayList<RemoteAppInfo>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                list += RemoteAppInfo(
                    packageName = o.getString("packageName"),
                    appName = o.optString("appName", o.getString("packageName")),
                    versionCode = o.optLong("versionCode"),
                    versionName = o.optString("versionName", "?"),
                    isSplitApk = o.optBoolean("isSplitApk"),
                    isSystemApp = o.optBoolean("isSystemApp"),
                    sizeBytes = o.optLong("sizeBytes"),
                    signature = o.optString("signature", "")
                )
            }
            Triple(
                json.optString("device", "Other device"),
                list,
                json.optBoolean("autoSync", false)
            )
        } finally {
            conn.disconnect()
        }
    }

    /** Sends this device's pairing details over the peer's authenticated connection. */
    fun advertisePeer(baseUrl: String, peerCode: String, localAddress: String, localPairCode: String): Result<Unit> = runCatching {
        val conn = open("$baseUrl/pair", peerCode, method = "POST")
        try {
            conn.setRequestProperty("X-AppSync-Peer-Address", localAddress)
            conn.setRequestProperty("X-AppSync-Peer-Code", localPairCode)
            checkStatus(conn)
        } finally {
            conn.disconnect()
        }
    }

    fun download(baseUrl: String, code: String, remote: RemoteAppInfo, dest: File, job: Job?, onBytes: (Long) -> Unit) {
        val part = File(dest.parentFile, dest.name + ".part")
        val conn = open("$baseUrl/download/${Uri.encode(remote.packageName)}", code, readTimeout = PAUSED_TRANSFER_TIMEOUT_MS)
        try {
            checkStatus(conn)
            conn.inputStream.use { input ->
                BufferedOutputStream(FileOutputStream(part), ApkPackager.BUFFER_SIZE).use { out ->
                    ApkPackager.copy(input, out, job, onBytes)
                }
            }
            if (dest.exists()) dest.delete()
            if (!part.renameTo(dest)) throw IOException("Could not store file")
        } catch (e: Throwable) {
            part.delete()
            throw e
        } finally {
            conn.disconnect()
        }
    }

    fun upload(baseUrl: String, code: String, item: AppItem, job: Job?, onBytes: (Long) -> Unit) {
        val uploadSize = if (item.isSplitApk) {
            item.sizeBytes
        } else {
            val baseFile = item.sourceDir?.let(::File)
                ?: throw IOException("APK file is not accessible")
            if (!baseFile.exists() || !baseFile.isFile) throw IOException("APK file is no longer available")
            baseFile.length()
        }
        val conn = open("$baseUrl/upload/${Uri.encode(item.packageName)}", code, method = "PUT", readTimeout = 120_000)
        try {
            conn.doOutput = true
            if (item.isSplitApk) conn.setChunkedStreamingMode(ApkPackager.BUFFER_SIZE)
            else conn.setFixedLengthStreamingMode(uploadSize)
            conn.setRequestProperty("Content-Type", "application/octet-stream")
            conn.setRequestProperty("X-App-Name", URLEncoder.encode(item.appName, "UTF-8"))
            conn.setRequestProperty("X-Version-Code", item.versionCode.toString())
            conn.setRequestProperty("X-Split", if (item.isSplitApk) "1" else "0")
            conn.setRequestProperty("X-App-Signature", item.signature)
            conn.setRequestProperty("X-Total-Size", uploadSize.toString())
            BufferedOutputStream(conn.outputStream, ApkPackager.BUFFER_SIZE).use { out ->
                ApkPackager.writeApp(item, out, job, onBytes)
            }
            checkStatus(conn)
        } finally {
            conn.disconnect()
        }
    }

    /** Uses mDNS first for quick discovery, then falls back to the IPv4 /24 sweep. */
    suspend fun discover(context: Context, selfIp: String): String? {
        discoverMdns(context, selfIp)?.let { return it }
        val parts = selfIp.split(".")
        if (parts.size != 4) return null
        val prefix = "${parts[0]}.${parts[1]}.${parts[2]}"
        return coroutineScope {
            val gate = Semaphore(32)
            val result = CompletableDeferred<String?>()
            val jobs = (1..254).map { host ->
                launch(Dispatchers.IO) {
                    gate.acquire()
                    try {
                        val ip = "$prefix.$host"
                        if (!result.isCompleted && ip != selfIp && probe(ip)) {
                            result.complete("http://$ip:${SyncConfig.PORT}")
                        }
                    } finally {
                        gate.release()
                    }
                }
            }
            launch {
                jobs.joinAll()
                result.complete(null)
            }
            val found = result.await()
            coroutineContext.cancelChildren()
            found
        }
    }

    private suspend fun discoverMdns(context: Context, selfIp: String): String? {
        val manager = context.getSystemService(Context.NSD_SERVICE) as? NsdManager ?: return null
        val wifi = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        val multicast = runCatching { wifi?.createMulticastLock("AppSync:mdns")?.apply { setReferenceCounted(false); acquire() } }.getOrNull()
        return try {
            withTimeoutOrNull(2500L) {
                suspendCancellableCoroutine { continuation ->
                    val resolving = AtomicBoolean(false)
                    lateinit var listener: NsdManager.DiscoveryListener
                    fun finish(value: String?) {
                        if (continuation.isActive) continuation.resume(value)
                        runCatching { manager.stopServiceDiscovery(listener) }
                    }
                    listener = object : NsdManager.DiscoveryListener {
                        override fun onDiscoveryStarted(serviceType: String) = Unit
                        override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                            if (!serviceInfo.serviceType.trimEnd('.').equals("_syncdrop._tcp", ignoreCase = true)) return
                            if (!resolving.compareAndSet(false, true)) return
                            runCatching { manager.resolveService(serviceInfo, object : NsdManager.ResolveListener {
                                override fun onResolveFailed(info: NsdServiceInfo, errorCode: Int) {
                                    resolving.set(false)
                                }
                                override fun onServiceResolved(info: NsdServiceInfo) {
                                    val host = info.host?.hostAddress
                                    if (host != null && host != selfIp && '.' in host && ':' !in host) {
                                        finish("http://$host:${SyncConfig.PORT}")
                                    } else {
                                        resolving.set(false)
                                    }
                                }
                            }) }.onFailure { resolving.set(false) }
                        }
                        override fun onServiceLost(serviceInfo: NsdServiceInfo) = Unit
                        override fun onDiscoveryStopped(serviceType: String) = Unit
                        override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) = finish(null)
                        override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) = Unit
                    }
                    continuation.invokeOnCancellation { runCatching { manager.stopServiceDiscovery(listener) } }
                    runCatching { manager.discoverServices("_syncdrop._tcp.", NsdManager.PROTOCOL_DNS_SD, listener) }
                        .onFailure { finish(null) }
                }
            }
        } finally {
            runCatching { if (multicast?.isHeld == true) multicast.release() }
        }
    }

    private suspend fun probe(ip: String): Boolean = suspendCancellableCoroutine { continuation ->
        val conn = (URL("http://$ip:${SyncConfig.PORT}/ping").openConnection() as HttpURLConnection).apply {
            connectTimeout = 350
            readTimeout = 700
        }
        continuation.invokeOnCancellation { conn.disconnect() }
        Dispatchers.IO.dispatch(continuation.context, Runnable {
            val found = try {
                conn.responseCode == 200 && conn.inputStream.bufferedReader().use { it.readText() }.contains("appsync")
            } catch (_: Exception) {
                false
            } finally {
                conn.disconnect()
            }
            if (continuation.isActive) continuation.resume(found)
        })
    }

}
