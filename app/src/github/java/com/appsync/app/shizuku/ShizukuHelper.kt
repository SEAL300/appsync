package com.appsync.app.shizuku

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import android.os.ParcelFileDescriptor
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import rikka.shizuku.Shizuku
import java.io.File

object ShizukuHelper {
    const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
    const val REQUEST_CODE = 4242
    const val DOWNLOAD_URL = "https://shizuku.rikka.app/download/"

    private val bindMutex = Mutex()
    @Volatile private var service: IInstallService? = null
    @Volatile private var waiting: CompletableDeferred<IInstallService?>? = null

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName, binder: IBinder) {
            val s = IInstallService.Stub.asInterface(binder)
            service = s
            waiting?.complete(s)
        }

        override fun onServiceDisconnected(name: ComponentName) {
            service = null
            waiting?.complete(null)
        }
    }

    private var permissionListener: Shizuku.OnRequestPermissionResultListener? = null
    private var binderListener: Shizuku.OnBinderReceivedListener? = null
    private var deadListener: Shizuku.OnBinderDeadListener? = null

    /** Calls [onStateChanged] when Shizuku starts/stops and [onPermissionResult] after the permission dialog. */
    fun addListeners(onStateChanged: () -> Unit, onPermissionResult: (granted: Boolean) -> Unit) {
        removeListeners()
        val permission = Shizuku.OnRequestPermissionResultListener { _, result ->
            onPermissionResult(result == PackageManager.PERMISSION_GRANTED)
        }
        val received = Shizuku.OnBinderReceivedListener { onStateChanged() }
        val dead = Shizuku.OnBinderDeadListener { onStateChanged() }
        permissionListener = permission
        binderListener = received
        deadListener = dead
        runCatching {
            Shizuku.addRequestPermissionResultListener(permission)
            Shizuku.addBinderReceivedListenerSticky(received)
            Shizuku.addBinderDeadListener(dead)
        }
    }

    fun removeListeners() {
        runCatching {
            permissionListener?.let { Shizuku.removeRequestPermissionResultListener(it) }
            binderListener?.let { Shizuku.removeBinderReceivedListener(it) }
            deadListener?.let { Shizuku.removeBinderDeadListener(it) }
        }
        permissionListener = null
        binderListener = null
        deadListener = null
    }

    private fun isRunning(): Boolean = runCatching { Shizuku.pingBinder() }.getOrDefault(false)

    fun isAppInstalled(context: Context): Boolean =
        runCatching { context.packageManager.getPackageInfo(SHIZUKU_PACKAGE, 0); true }.getOrDefault(false)

    fun hasPermission(): Boolean = runCatching {
        isRunning() && !Shizuku.isPreV11() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
    }.getOrDefault(false)

    fun state(context: Context): ShizukuState = when {
        !isRunning() && !isAppInstalled(context) -> ShizukuState.NOT_INSTALLED
        !isRunning() -> ShizukuState.NOT_RUNNING
        runCatching { Shizuku.isPreV11() }.getOrDefault(true) -> ShizukuState.NOT_RUNNING
        !hasPermission() -> ShizukuState.NEEDS_PERMISSION
        else -> ShizukuState.READY
    }

    /** True when the user chose "Deny and don't ask again" in Shizuku. */
    fun permissionPermanentlyDenied(): Boolean =
        runCatching { Shizuku.shouldShowRequestPermissionRationale() }.getOrDefault(false)

    fun requestPermission() {
        Shizuku.requestPermission(REQUEST_CODE)
    }

    private suspend fun getService(context: Context): IInstallService? = bindMutex.withLock {
        service?.takeIf { it.asBinder().pingBinder() }?.let { return@withLock it }
        val deferred = CompletableDeferred<IInstallService?>()
        waiting = deferred
        try {
            val args = Shizuku.UserServiceArgs(ComponentName(context.packageName, InstallService::class.java.name))
                .processNameSuffix("installer")
                .tag("appsync-installer")
                .daemon(false)
                .version(2)
            Shizuku.bindUserService(args, connection)
            withTimeoutOrNull(8_000L) { deferred.await() }
        } finally {
            if (waiting === deferred) waiting = null
        }
    }

    /** Installs the .apk or split .zip silently. Returns null on success, otherwise an error message. */
    suspend fun install(context: Context, file: File, showAsPlayStore: Boolean = false): String? = withContext(Dispatchers.IO) {
        val svc = getService(context) ?: return@withContext "Couldn't start the Shizuku installer service"
        val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
        try {
            svc.install(pfd, file.name, showAsPlayStore).ifEmpty { null }
        } catch (e: Exception) {
            e.message ?: "Shizuku install failed"
        } finally {
            runCatching { pfd.close() }
        }
    }
}
