package com.appsync.app.net

import com.appsync.app.data.ApkPackager
import com.appsync.app.data.ProgressTracker
import com.appsync.app.model.AppItem
import com.appsync.app.model.TransferDirection
import com.appsync.app.model.TransferProgress
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.security.MessageDigest
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ExecutorService
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Tiny HTTP server. Endpoints:
 *  GET /ping            public, used for discovery
 *  GET /apps            list of apps on this device
 *  GET /download/<pkg>  stream an app (.apk, or .zip for split apps)
 *  PUT /upload/<pkg>    receive an app from the other device
 * Everything except / and /ping needs the pair code in X-AppSync-Token.
 */
class SyncServer(
    private val port: Int,
    private val deviceName: String,
    private val tokenProvider: () -> String,
    private val appsProvider: () -> List<AppItem>,
    private val receiveDirProvider: () -> File,
    private val onProgress: (TransferProgress) -> Unit,
    private val onFileReceived: (File) -> Unit,
    private val isPaused: (String) -> Boolean = { false },
    private val isCancelled: (String) -> Boolean = { false },
    private val bindAddressProvider: () -> String? = { null },
    private val validateUpload: (File, String, String, Boolean, Long) -> Boolean = { _, _, _, _, _ -> true },
    private val onTransferClosed: (String) -> Unit = {},
    private val autoSyncProvider: () -> Boolean = { false },
    private val onPeerPairing: (String, String) -> Unit = { _, _ -> }
) {
    private val running = AtomicBoolean(false)
    private val clients: MutableSet<Socket> = Collections.newSetFromMap(ConcurrentHashMap<Socket, Boolean>())
    private val activeTransferSockets = ConcurrentHashMap<String, MutableSet<Socket>>()

    private fun registerTransferSocket(id: String, socket: Socket) {
        activeTransferSockets.computeIfAbsent(id) { ConcurrentHashMap.newKeySet() }.add(socket)
    }

    private fun unregisterTransferSocket(id: String, socket: Socket) {
        activeTransferSockets.computeIfPresent(id) { _, sockets ->
            sockets.remove(socket)
            if (sockets.isEmpty()) null else sockets
        }
    }
    @Volatile private var serverSocket: ServerSocket? = null
    @Volatile private var pool: ExecutorService? = null
    private data class AuthState(var windowStart: Long, var failures: Int, var blockedUntil: Long)
    private val authFailures = ConcurrentHashMap<String, AuthState>()
    private val authPruneLock = Any()
    @Volatile private var lastAuthPruneAt = 0L
    private val uploadLocks = ConcurrentHashMap<String, Any>()

    fun isRunning(): Boolean = running.get()

    @Synchronized
    fun start(): Result<Unit> {
        if (running.get()) return Result.success(Unit)
        return runCatching {
            val socket = ServerSocket()
            socket.reuseAddress = true
            val bindAddress = bindAddressProvider()
            if (bindAddress.isNullOrBlank()) socket.bind(InetSocketAddress(port))
            else socket.bind(InetSocketAddress(bindAddress, port))
            val executor = ThreadPoolExecutor(
                2, 4, 30L, TimeUnit.SECONDS,
                ArrayBlockingQueue(32),
                { r -> Thread(r, "appsync-http").apply { isDaemon = true } },
                ThreadPoolExecutor.AbortPolicy()
            )
            serverSocket = socket
            pool = executor
            running.set(true)
            Thread({ acceptLoop(socket, executor) }, "appsync-accept").apply {
                isDaemon = true
                start()
            }
            Unit
        }.onFailure { stop() }
    }

    @Synchronized
    fun stop() {
        running.set(false)
        runCatching { serverSocket?.close() }
        serverSocket = null
        clients.toList().forEach { runCatching { it.close() } }
        clients.clear()
        activeTransferSockets.clear()
        pool?.shutdownNow()
        pool = null
    }

    private fun acceptLoop(socket: ServerSocket, executor: ExecutorService) {
        while (running.get()) {
            val client = try {
                socket.accept()
            } catch (_: IOException) {
                break
            }
            try {
                executor.execute { handle(client) }
            } catch (_: RejectedExecutionException) {
                runCatching { client.close() }
                continue
            }
        }
    }

    private class Request(
        val method: String,
        val path: String,
        val query: Map<String, String>,
        val headers: Map<String, String>
    )

    private fun handle(socket: Socket) {
        clients.add(socket)
        try {
            socket.soTimeout = 30_000
            val input = BufferedInputStream(socket.getInputStream(), ApkPackager.BUFFER_SIZE)
            val out = BufferedOutputStream(socket.getOutputStream(), ApkPackager.BUFFER_SIZE)
            val request = readRequest(input) ?: return
            // Transfers can be paused by the user for a while without the connection timing out
            if (request.path.startsWith("/upload/") || request.path.startsWith("/download/")) {
                socket.soTimeout = PAUSED_TRANSFER_TIMEOUT_MS
            }
            route(request, input, out, socket.inetAddress?.hostAddress ?: "unknown", socket)
            out.flush()
        } catch (_: Exception) {
            // client went away; nothing to do
        } finally {
            clients.remove(socket)
            runCatching { socket.close() }
        }
    }

    private fun route(req: Request, input: InputStream, out: OutputStream, clientIp: String, socket: Socket) {
        val path = req.path
        when {
            path == "/" -> serveBrowserHome(out)
            path == "/ping" -> respond(
                out, 200, "application/json",
                JSONObject().put("app", "appsync").put("legacyProtocol", "syncdrop").put("device", deviceName).toString()
            )
            !isAuthorized(req, clientIp) -> respond(out, 401, "text/plain; charset=utf-8", "Wrong pair code")
            req.method == "GET" && path == "/apps" -> serveAppList(out)
            req.method == "POST" && path == "/pair" -> receivePeerPairing(req, out)
            req.method == "GET" && path.startsWith("/download/") -> serveDownload(path.removePrefix("/download/"), out, socket)
            req.method == "PUT" && path.startsWith("/upload/") -> receiveUpload(path.removePrefix("/upload/"), req, input, out, socket)
            else -> respond(out, 404, "text/plain; charset=utf-8", "Not found")
        }
    }

    private fun isAuthorized(req: Request, clientIp: String): Boolean {
        val now = System.currentTimeMillis()
        pruneAuthFailures(now)
        val state = authFailures[clientIp]
        if (state != null && state.blockedUntil > now) return false
        val supplied = req.headers["x-appsync-token"] ?: req.headers["x-syncdrop-token"]
        val expected = tokenProvider()
        val valid = supplied != null && MessageDigest.isEqual(
            supplied.toByteArray(Charsets.UTF_8), expected.toByteArray(Charsets.UTF_8)
        )
        if (valid) {
            authFailures.remove(clientIp)
            return true
        }
        authFailures.compute(clientIp) { _, old ->
            val current = if (old == null || now - old.windowStart > AUTH_WINDOW_MS) {
                AuthState(now, 0, 0L)
            } else old
            current.failures++
            if (current.failures >= AUTH_MAX_FAILURES) current.blockedUntil = now + AUTH_LOCKOUT_MS
            current
        }
        return false
    }

    /** Periodically discard expired per-IP throttling state so it cannot grow forever. */
    private fun pruneAuthFailures(now: Long) {
        if (now - lastAuthPruneAt < AUTH_PRUNE_INTERVAL_MS) return
        synchronized(authPruneLock) {
            if (now - lastAuthPruneAt < AUTH_PRUNE_INTERVAL_MS) return
            authFailures.forEach { (ip, state) ->
                if (state.blockedUntil <= now && now - state.windowStart > AUTH_WINDOW_MS * 2) {
                    authFailures.remove(ip, state)
                }
            }
            lastAuthPruneAt = now
        }
    }

    /** Closes all in-flight HTTP sockets, immediately stopping active server-side transfers. */
    fun cancelTransfer(id: String) {
        activeTransferSockets[id]?.toList()?.forEach { runCatching { it.close() } }
    }

    fun cancelActiveTransfers() {
        clients.toList().forEach { runCatching { it.close() } }
        activeTransferSockets.clear()
    }

    private fun serveBrowserHome(out: OutputStream) {
        val html = """<!doctype html>
<html lang="en"><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>AppSync · Local downloads</title>
<style>
:root{color-scheme:light dark;font:16px system-ui}body{max-width:760px;margin:32px auto;padding:0 18px}
input,button{font:inherit;padding:12px;border-radius:10px;border:1px solid #888}input{width:min(100%,360px)}
button{cursor:pointer}li{padding:12px 0;border-bottom:1px solid #8885;display:flex;gap:12px;align-items:center;justify-content:space-between}
small{opacity:.7}.status{min-height:1.5em}
</style><body><h1>AppSync</h1><p>Download apps shared by this device over your local network.</p>
<form id="connect"><label>Pair code<br><input id="code" type="password" inputmode="numeric" autocomplete="one-time-code" maxlength="8" required></label> <button>Load apps</button></form>
<p id="status" class="status" role="status"></p><ul id="apps"></ul>
<script>
const form=document.getElementById('connect'),status=document.getElementById('status'),list=document.getElementById('apps');let token='';
form.addEventListener('submit',async e=>{e.preventDefault();token=document.getElementById('code').value.trim();list.replaceChildren();status.textContent='Connecting…';
try{const r=await fetch('/apps',{headers:{'X-AppSync-Token':token}});if(!r.ok)throw new Error(r.status===401?'Incorrect pair code':'Server error '+r.status);const data=await r.json();
for(const app of data.apps){const li=document.createElement('li'),label=document.createElement('span'),button=document.createElement('button');label.textContent=app.appName+' · '+app.versionName+' · '+(app.isSplitApk?'Split APK':'APK');button.textContent='Download';button.addEventListener('click',()=>download(app));li.append(label,button);list.append(li)}status.textContent=data.apps.length+' apps available on '+data.device+'.';
}catch(err){status.textContent=err.message;token='';}});
async function download(app){status.textContent='Preparing '+app.appName+'…';try{const r=await fetch('/download/'+encodeURIComponent(app.packageName),{headers:{'X-AppSync-Token':token}});if(!r.ok)throw new Error('Download failed: '+r.status);const blob=await r.blob(),url=URL.createObjectURL(blob),a=document.createElement('a');a.href=url;a.download=app.packageName+(app.isSplitApk?'.zip':'.apk');a.click();setTimeout(()=>URL.revokeObjectURL(url),60000);status.textContent='Download started: '+app.appName;}catch(err){status.textContent=err.message}}
</script></body></html>"""
        respond(out, 200, "text/html; charset=utf-8", html)
    }

    private fun receivePeerPairing(req: Request, out: OutputStream) {
        val address = req.headers["x-appsync-peer-address"].orEmpty().trim()
        val code = req.headers["x-appsync-peer-code"].orEmpty().trim()
        val validAddress = address.matches(Regex("(https?://)?[A-Za-z0-9.:-]{3,80}"))
        if (!validAddress || !code.matches(Regex("[0-9]{8}"))) {
            respond(out, 400, "text/plain; charset=utf-8", "Invalid peer pairing details")
            return
        }
        onPeerPairing(address, code)
        respond(out, 200, "text/plain; charset=utf-8", "Pairing details accepted")
    }

    private fun serveAppList(out: OutputStream) {
        val arr = JSONArray()
        appsProvider().forEach { app ->
            arr.put(
                JSONObject()
                    .put("packageName", app.packageName)
                    .put("appName", app.appName)
                    .put("versionName", app.versionName)
                    .put("versionCode", app.versionCode)
                    .put("isSplitApk", app.isSplitApk)
                    .put("isSystemApp", app.isSystemApp)
                    .put("sizeBytes", app.sizeBytes)
                    .put("signature", app.signature)
            )
        }
        val body = JSONObject()
            .put("device", deviceName)
            .put("apps", arr)
            .put("autoSync", autoSyncProvider())
            .toString()
        respond(out, 200, "application/json; charset=utf-8", body)
    }

    private fun serveDownload(pkg: String, out: OutputStream, socket: Socket) {
        val item = appsProvider().firstOrNull { it.packageName == pkg }
        val source = item?.sourceDir?.let { File(it) }
        if (item == null || source == null || !source.exists()) {
            respond(out, 404, "text/plain; charset=utf-8", "App not available")
            return
        }
        val trackerId = "srv-send:${item.packageName}:${socket.remoteSocketAddress}"
        registerTransferSocket(trackerId, socket)
        val tracker = ProgressTracker(
            base = TransferProgress(
                id = trackerId,
                packageName = item.packageName,
                appName = item.appName,
                direction = TransferDirection.SENDING,
                totalBytes = item.sizeBytes
            ),
            isPaused = { isPaused(trackerId) },
            checkCancelled = { if (isCancelled(trackerId)) throw IOException("Cancelled") },
            sink = onProgress
        )
        tracker.start()
        try {
            val head = StringBuilder("HTTP/1.1 200 OK\r\n")
                .append("Content-Type: ${ApkPackager.mimeType(item)}\r\n")
                .append("Content-Disposition: attachment; filename=\"${item.packageName}.${ApkPackager.extension(item)}\"\r\n")
                .append("X-Total-Size: ${item.sizeBytes}\r\n")
                .append("Connection: close\r\n")
            if (item.isSplitApk) {
                // size of the zip is unknown up front; chunked encoding lets the client detect a cut-off stream
                head.append("Transfer-Encoding: chunked\r\n\r\n")
            } else {
                head.append("Content-Length: ${source.length()}\r\n\r\n")
            }
            out.write(head.toString().toByteArray(Charsets.US_ASCII))

            if (item.isSplitApk) {
                val chunked = ChunkedOutputStream(out)
                val buffered = BufferedOutputStream(chunked, ApkPackager.BUFFER_SIZE)
                ApkPackager.writeApp(item, buffered, null) { tracker.add(it) }
                buffered.flush()
                chunked.finish()
            } else {
                ApkPackager.writeApp(item, out, null) { tracker.add(it) }
            }
            out.flush()
            tracker.finish()
        } catch (e: Exception) {
            tracker.fail(if (isCancelled(trackerId)) "Cancelled" else (e.message ?: "Connection lost"))
        } finally {
            unregisterTransferSocket(trackerId, socket)
            onTransferClosed(trackerId)
        }
    }

    private fun receiveUpload(pkg: String, req: Request, input: InputStream, out: OutputStream, socket: Socket) {
        if (!pkg.matches(Regex("[A-Za-z0-9._]+"))) {
            respond(out, 400, "text/plain; charset=utf-8", "Bad package name")
            return
        }
        val appName = runCatching { URLDecoder.decode(req.headers["x-app-name"] ?: pkg, "UTF-8") }.getOrDefault(pkg)
        val versionCode = req.headers["x-version-code"]?.toLongOrNull() ?: 0L
        if (versionCode <= 0L) {
            respond(out, 400, "text/plain; charset=utf-8", "Invalid version code")
            return
        }
        val isSplit = req.headers["x-split"] == "1"
        val expectedSignature = req.headers["x-app-signature"].orEmpty()
        val total = req.headers["x-total-size"]?.toLongOrNull() ?: 1L
        val chunked = req.headers["transfer-encoding"]?.contains("chunked", ignoreCase = true) == true
        val length = req.headers["content-length"]?.toLongOrNull()
        if (length != null && length < 0L) {
            respond(out, 400, "text/plain; charset=utf-8", "Invalid content length")
            return
        }
        val expectedStorage = length ?: total
        if (expectedStorage <= 0L || expectedStorage > MAX_UPLOAD_BYTES) {
            respond(out, 413, "text/plain; charset=utf-8", "Upload is too large or has no valid size")
            return
        }

        val dir = receiveDirProvider().apply { mkdirs() }
        if (dir.usableSpace < expectedStorage + MIN_DISK_RESERVE_BYTES) {
            respond(out, 507, "text/plain; charset=utf-8", "Not enough free storage")
            return
        }
        val extension = if (isSplit) "zip" else "apk"
        val baseFileName = "${pkg}_v$versionCode.$extension"
        var finalFile = File(dir, baseFileName)
        val part = File(dir, baseFileName + ".${System.nanoTime()}.part")

        val trackerId = "srv-recv:$pkg:${socket.remoteSocketAddress}"
        registerTransferSocket(trackerId, socket)
        val tracker = ProgressTracker(
            base = TransferProgress(
                id = trackerId,
                packageName = pkg,
                appName = appName,
                direction = TransferDirection.RECEIVING,
                totalBytes = total
            ),
            isPaused = { isPaused(trackerId) },
            checkCancelled = { if (isCancelled(trackerId)) throw IOException("Cancelled") },
            sink = onProgress
        )
        tracker.start()
        try {
            val body: InputStream = when {
                chunked -> ChunkedInputStream(input)
                length != null -> LimitedInputStream(input, length)
                else -> throw IOException("Missing body length")
            }
            val receivedBytes = BufferedOutputStream(FileOutputStream(part), ApkPackager.BUFFER_SIZE).use { file ->
                ApkPackager.copy(MaxBytesInputStream(body, MAX_UPLOAD_BYTES), file, null) { tracker.add(it) }
            }
            if (length != null && receivedBytes != length) {
                throw IOException("Upload was truncated ($receivedBytes of $length bytes received)")
            }
            if (!isSplit && receivedBytes != total) {
                throw IOException("Upload size does not match the advertised APK size")
            }
            if (receivedBytes <= 0L) throw IOException("Empty upload")
            // Split archives bypass AppSync's custom APK/package/signature checks.
            // Android PackageInstaller performs the authoritative validation after extraction.
            if (!isSplit && !validateUpload(part, pkg, expectedSignature, false, versionCode)) {
                throw IOException("Received APK is malformed, unreadable, or unsigned")
            }
            synchronized(uploadLocks.computeIfAbsent(pkg) { Any() }) {
                // Never overwrite an earlier received APK: it may be retained after a failed install.
                var duplicate = 2
                while (finalFile.exists()) {
                    finalFile = File(dir, "${pkg}_v${versionCode}_$duplicate.$extension")
                    duplicate++
                }
                if (!part.renameTo(finalFile)) throw IOException("Could not store file")
            }
            tracker.finish(finalFile.absolutePath)
            onFileReceived(finalFile)
            respond(out, 200, "text/plain; charset=utf-8", "OK")
        } catch (e: Exception) {
            part.delete()
            tracker.fail(if (isCancelled(trackerId)) "Cancelled" else (e.message ?: "Upload failed"))
            runCatching { respond(out, 500, "text/plain; charset=utf-8", "Upload failed") }
        } finally {
            unregisterTransferSocket(trackerId, socket)
            onTransferClosed(trackerId)
        }
    }

    private fun respond(out: OutputStream, code: Int, contentType: String, body: String) {
        val bytes = body.toByteArray(Charsets.UTF_8)
        val reason = when (code) {
            200 -> "OK"
            400 -> "Bad Request"
            401 -> "Unauthorized"
            404 -> "Not Found"
            413 -> "Payload Too Large"
            507 -> "Insufficient Storage"
            else -> "Error"
        }
        val head = "HTTP/1.1 $code $reason\r\nContent-Type: $contentType\r\n" +
            "Content-Length: ${bytes.size}\r\nConnection: close\r\n\r\n"
        out.write(head.toByteArray(Charsets.US_ASCII))
        out.write(bytes)
        out.flush()
    }

    private fun readRequest(input: InputStream): Request? {
        val line = readAsciiLine(input) ?: return null
        val parts = line.split(" ")
        if (parts.size < 2) return null
        val target = parts[1]
        val q = target.indexOf('?')
        val rawPath = if (q >= 0) target.substring(0, q) else target
        val query = HashMap<String, String>()
        if (q >= 0) {
            target.substring(q + 1).split("&").forEach { pair ->
                val i = pair.indexOf('=')
                if (i > 0) {
                    runCatching {
                        query[URLDecoder.decode(pair.substring(0, i), "UTF-8")] =
                            URLDecoder.decode(pair.substring(i + 1), "UTF-8")
                    }
                }
            }
        }
        val headers = HashMap<String, String>()
        var count = 0
        while (true) {
            val h = readAsciiLine(input) ?: return null
            if (h.isEmpty()) break
            if (++count > 64) return null
            val i = h.indexOf(':')
            if (i > 0) headers[h.substring(0, i).trim().lowercase()] = h.substring(i + 1).trim()
        }
        val path = runCatching { URLDecoder.decode(rawPath, "UTF-8") }.getOrDefault(rawPath)
        return Request(parts[0], path, query, headers)
    }
}

private const val MAX_LINE = 8192

/** Reads one CRLF/LF terminated line byte by byte (so the body can still be read from the same stream). */
private fun readAsciiLine(input: InputStream): String? {
    val sb = StringBuilder()
    while (true) {
        val b = input.read()
        if (b < 0) return if (sb.isEmpty()) null else sb.toString()
        if (b == '\n'.code) return sb.toString()
        if (b != '\r'.code) sb.append(b.toChar())
        if (sb.length > MAX_LINE) throw IOException("Header line too long")
    }
}

private class LimitedInputStream(private val src: InputStream, private var left: Long) : InputStream() {
    override fun read(): Int {
        if (left <= 0) return -1
        val r = src.read()
        if (r >= 0) left--
        return r
    }

    override fun read(b: ByteArray, off: Int, len: Int): Int {
        if (left <= 0) return -1
        val n = src.read(b, off, minOf(len.toLong(), left).toInt())
        if (n > 0) left -= n
        return n
    }
}

private class ChunkedInputStream(private val src: InputStream) : InputStream() {
    private var remaining = 0L
    private var finished = false

    override fun read(): Int {
        val one = ByteArray(1)
        return if (read(one, 0, 1) <= 0) -1 else one[0].toInt() and 0xFF
    }

    override fun read(b: ByteArray, off: Int, len: Int): Int {
        if (finished) return -1
        if (remaining == 0L) {
            val header = readAsciiLine(src) ?: throw IOException("Unexpected end of upload")
            val rawSize = header.substringBefore(';').trim()
            if (rawSize.isEmpty() || !rawSize.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) {
                throw IOException("Bad chunk header")
            }
            val size = rawSize.toLongOrNull(16)
                ?.takeIf { it in 0L..MAX_UPLOAD_BYTES }
                ?: throw IOException("Bad chunk header")
            if (size == 0L) {
                finished = true
                while (true) {
                    val trailer = readAsciiLine(src) ?: break
                    if (trailer.isEmpty()) break
                }
                return -1
            }
            remaining = size
        }
        val n = src.read(b, off, minOf(len.toLong(), remaining).toInt())
        if (n < 0) throw IOException("Upload was cut off")
        remaining -= n
        if (remaining == 0L) readAsciiLine(src) // CRLF after each chunk
        return n
    }
}

private class ChunkedOutputStream(private val out: OutputStream) : OutputStream() {
    override fun write(b: Int) {
        write(byteArrayOf(b.toByte()), 0, 1)
    }

    override fun write(b: ByteArray, off: Int, len: Int) {
        if (len == 0) return
        out.write((Integer.toHexString(len) + "\r\n").toByteArray(Charsets.US_ASCII))
        out.write(b, off, len)
        out.write(CRLF)
    }

    override fun flush() = out.flush()

    /** Writes the terminating zero-length chunk. */
    fun finish() {
        out.write("0\r\n\r\n".toByteArray(Charsets.US_ASCII))
        out.flush()
    }

    private companion object {
        val CRLF = "\r\n".toByteArray(Charsets.US_ASCII)
    }
}


private const val AUTH_MAX_FAILURES = 5
private const val AUTH_WINDOW_MS = 60_000L
private const val AUTH_PRUNE_INTERVAL_MS = 60_000L
private const val AUTH_LOCKOUT_MS = 60_000L
private const val PAUSED_TRANSFER_TIMEOUT_MS = 15 * 60 * 1000
private const val MAX_UPLOAD_BYTES = 2L * 1024L * 1024L * 1024L
private const val MIN_DISK_RESERVE_BYTES = 16L * 1024L * 1024L

private class MaxBytesInputStream(private val source: InputStream, private val maxBytes: Long) : InputStream() {
    private var count = 0L
    override fun read(): Int {
        val value = source.read()
        if (value >= 0 && ++count > maxBytes) throw IOException("Upload exceeds the maximum allowed size")
        return value
    }
    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        val value = source.read(buffer, offset, minOf(length.toLong(), (maxBytes - count + 1).coerceAtLeast(1L)).toInt())
        if (value > 0) {
            count += value
            if (count > maxBytes) throw IOException("Upload exceeds the maximum allowed size")
        }
        return value
    }
}
