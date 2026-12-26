package com.appsync.app.install

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import com.appsync.app.data.ApkPackager
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.io.InputStream
import java.util.zip.ZipInputStream

data class InstallResult(
    val sessionId: Int,
    val success: Boolean,
    val message: String?,
    val packageName: String?
)

/** The receiver below publishes here; the ViewModel listens. */
object InstallResults {
    private val _results = MutableSharedFlow<InstallResult>(extraBufferCapacity = 64)
    val results: SharedFlow<InstallResult> = _results.asSharedFlow()
    fun post(result: InstallResult) {
        _results.tryEmit(result)
    }
}

/** Receives the final status of every install session we commit. */
class InstallResultReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val sessionId = intent.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, -1)
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        val message = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
        val pkg = intent.getStringExtra(PackageInstaller.EXTRA_PACKAGE_NAME)
        when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                // Android wants the user to confirm: show the system install dialog.
                val confirm: Intent? = if (Build.VERSION.SDK_INT >= 33) {
                    intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_INTENT)
                }
                confirm?.let {
                    it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    runCatching { context.startActivity(it) }
                }
            }
            PackageInstaller.STATUS_SUCCESS ->
                InstallResults.post(InstallResult(sessionId, true, null, pkg))
            else ->
                InstallResults.post(InstallResult(sessionId, false, describe(status, message), pkg))
        }
    }

    private fun describe(status: Int, message: String?): String = when (status) {
        PackageInstaller.STATUS_FAILURE_ABORTED -> "Install was cancelled"
        PackageInstaller.STATUS_FAILURE_BLOCKED -> "Install was blocked by the system"
        PackageInstaller.STATUS_FAILURE_CONFLICT -> "Conflicts with the installed app (different signature?)"
        PackageInstaller.STATUS_FAILURE_INCOMPATIBLE -> "App is not compatible with this device"
        PackageInstaller.STATUS_FAILURE_INVALID -> "The file is not a valid app"
        PackageInstaller.STATUS_FAILURE_STORAGE -> "Not enough storage space"
        else -> message ?: "Install failed"
    }
}

object ApkInstaller {

    /**
     * Streams a single .apk, or every .apk inside a .zip (split apps), into one install session and commits it.
     * [onSession] is called with the session id BEFORE commit so the caller can start listening for the result.
     */
    fun startInstall(
        context: Context,
        file: File,
        job: Job?,
        onBytes: (Long) -> Unit,
        onSession: (Int) -> Unit
    ): Int {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
        if (Build.VERSION.SDK_INT >= 31) {
            params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        }
        val sessionId = installer.createSession(params)
        onSession(sessionId)
        try {
            installer.openSession(sessionId).use { session ->
                if (file.name.endsWith(".zip", ignoreCase = true)) {
                    writeZip(session, file, job, onBytes)
                } else {
                    FileInputStream(file).use { writeEntry(session, "base.apk", it, file.length(), job, onBytes) }
                }
                val intent = Intent(context, InstallResultReceiver::class.java)
                val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                    (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
                val pending = PendingIntent.getBroadcast(context, sessionId, intent, flags)
                session.commit(pending.intentSender)
            }
        } catch (e: Throwable) {
            runCatching { installer.abandonSession(sessionId) }
            throw e
        }
        return sessionId
    }

    fun abandon(context: Context, sessionId: Int) {
        runCatching { context.packageManager.packageInstaller.abandonSession(sessionId) }
    }

    private fun writeZip(session: PackageInstaller.Session, file: File, job: Job?, onBytes: (Long) -> Unit) {
        var count = 0
        ZipInputStream(FileInputStream(file).buffered(ApkPackager.BUFFER_SIZE)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                if (entry.isDirectory || !entry.name.endsWith(".apk", ignoreCase = true)) continue
                count++
                writeEntry(session, "${count}_${File(entry.name).name}", zip, -1L, job, onBytes)
            }
        }
        if (count == 0) throw IOException("No APK files found inside the ZIP")
    }

    private fun writeEntry(
        session: PackageInstaller.Session,
        name: String,
        input: InputStream,
        size: Long,
        job: Job?,
        onBytes: (Long) -> Unit
    ) {
        session.openWrite(name, 0, size).use { out ->
            val buffer = ByteArray(ApkPackager.BUFFER_SIZE)
            while (true) {
                job?.ensureActive()
                val read = input.read(buffer)
                if (read < 0) break
                out.write(buffer, 0, read)
                onBytes(read.toLong())
            }
            out.flush()
            session.fsync(out)
        }
    }
}
