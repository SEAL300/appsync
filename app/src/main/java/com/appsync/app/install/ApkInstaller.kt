
package com.appsync.app.install

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import com.appsync.app.data.ApkPackager
import com.appsync.app.service.SyncNotifier
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.io.InputStream
import java.util.Locale
import java.util.zip.ZipFile

data class InstallResult(
    val sessionId: Int,
    val success: Boolean,
    val message: String?,
    val packageName: String?
)

object InstallResults {
    private val _results =
        MutableSharedFlow<InstallResult>(extraBufferCapacity = 64)

    val results: SharedFlow<InstallResult> = _results.asSharedFlow()

    @Volatile var appVisible: Boolean = true

    fun post(result: InstallResult) {
        _results.tryEmit(result)
    }
}

class InstallResultReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val sessionId = intent.getIntExtra(
            PackageInstaller.EXTRA_SESSION_ID, -1
        )

        val status = intent.getIntExtra(
            PackageInstaller.EXTRA_STATUS,
            PackageInstaller.STATUS_FAILURE
        )

        val message = intent.getStringExtra(
            PackageInstaller.EXTRA_STATUS_MESSAGE
        )

        val packageName = intent.getStringExtra(
            PackageInstaller.EXTRA_PACKAGE_NAME
        )

        when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirmationIntent: Intent? =
                    if (Build.VERSION.SDK_INT >= 33) {
                        intent.getParcelableExtra(
                            Intent.EXTRA_INTENT,
                            Intent::class.java
                        )
                    } else {
                        @Suppress("DEPRECATION")
                        intent.getParcelableExtra(Intent.EXTRA_INTENT)
                    }

                confirmationIntent?.let {
                    it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    val launched = InstallResults.appVisible && runCatching {
                        context.startActivity(it)
                    }.isSuccess
                    if (!launched) {
                        SyncNotifier.postInstallConfirmation(context, it, sessionId, packageName)
                    }
                }
            }

            PackageInstaller.STATUS_SUCCESS -> {
                InstallResults.post(
                    InstallResult(
                        sessionId,
                        true,
                        null,
                        packageName
                    )
                )
            }

            else -> {
                InstallResults.post(
                    InstallResult(
                        sessionId,
                        false,
                        describeFailure(status, message),
                        packageName
                    )
                )
            }
        }
    }

    private fun describeFailure(
        status: Int,
        message: String?
    ): String {
        return when (status) {
            PackageInstaller.STATUS_FAILURE_ABORTED ->
                "Installation cancelled"

            PackageInstaller.STATUS_FAILURE_BLOCKED ->
                "Installation blocked by Android"

            PackageInstaller.STATUS_FAILURE_CONFLICT ->
                "Installation conflict. The installed app may have a different signing certificate."

            PackageInstaller.STATUS_FAILURE_INCOMPATIBLE ->
                "APK is incompatible with this device"

            PackageInstaller.STATUS_FAILURE_INVALID ->
                "Android rejected the APK files"

            PackageInstaller.STATUS_FAILURE_STORAGE ->
                "Not enough storage space"

            else ->
                message?.takeIf { it.isNotBlank() }
                    ?: "Installation failed"
        }
    }
}

object ApkInstaller {

    private const val MAX_SPLIT_APKS = 100

    /**
     * Installs a single APK or a ZIP containing
     * a base APK and its split APKs.
     *
     * All APKs are installed in ONE PackageInstaller session.
     */
    fun startInstall(
        context: Context,
        file: File,
        job: Job?,
        onBytes: (Long) -> Unit,
        onSession: (Int) -> Unit
    ): Int {

        if (!file.exists() || !file.isFile || !file.canRead()) {
            throw IOException("APK file is missing or unreadable")
        }

        val installer =
            context.packageManager.packageInstaller

        val params = PackageInstaller.SessionParams(
            PackageInstaller.SessionParams.MODE_FULL_INSTALL
        )

        if (Build.VERSION.SDK_INT >= 31) {
            params.setRequireUserAction(
                PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED
            )
        }

        val sessionId = installer.createSession(params)

        try {
            // Register the session before committing it.
            onSession(sessionId)

            installer.openSession(sessionId).use { session ->

                if (file.extension.equals("zip", true)) {
                    writeSplitArchive(
                        session,
                        file,
                        job,
                        onBytes
                    )
                } else {
                    FileInputStream(file).use { input ->
                        writeEntry(
                            session,
                            "base.apk",
                            input,
                            file.length(),
                            job,
                            onBytes
                        )
                    }
                }

                val callbackIntent = Intent(
                    context,
                    InstallResultReceiver::class.java
                ).setAction(
                    "${context.packageName}.INSTALL_RESULT.$sessionId"
                )

                val flags =
                    PendingIntent.FLAG_UPDATE_CURRENT or
                        if (Build.VERSION.SDK_INT >= 31) {
                            PendingIntent.FLAG_MUTABLE
                        } else {
                            0
                        }

                val pendingIntent =
                    PendingIntent.getBroadcast(
                        context,
                        sessionId,
                        callbackIntent,
                        flags
                    )

                session.commit(pendingIntent.intentSender)
            }

            return sessionId

        } catch (error: Throwable) {
            runCatching {
                installer.abandonSession(sessionId)
            }
            throw error
        }
    }

    /**
     * Writes the base APK and every split APK
     * from the received ZIP into one session.
     */
    private fun writeSplitArchive(
        session: PackageInstaller.Session,
        file: File,
        job: Job?,
        onBytes: (Long) -> Unit
    ) {

        ZipFile(file).use { archive ->

            val entries = archive.entries()
                .asSequence()
                .filter {
                    !it.isDirectory &&
                        it.name.endsWith(".apk", ignoreCase = true)
                }
                .toList()

            if (entries.isEmpty()) {
                throw IOException("No APK files found in ZIP")
            }

            if (entries.size > MAX_SPLIT_APKS) {
                throw IOException("Too many APK files in ZIP")
            }

            val namedEntries = entries.map { entry ->
                val name = File(entry.name).name

                if (
                    name.isBlank() ||
                    name == "." ||
                    name == ".."
                ) {
                    throw IOException("Invalid APK filename in ZIP")
                }

                entry to name
            }

            val duplicates = namedEntries
                .groupBy { it.second.lowercase(Locale.ROOT) }
                .filterValues { it.size > 1 }

            if (duplicates.isNotEmpty()) {
                throw IOException("Duplicate APK filenames in ZIP")
            }

            // Always write the base APK first.
            val base = namedEntries.firstOrNull {
                it.second.equals("base.apk", ignoreCase = true)
            } ?: namedEntries.first()

            val ordered = listOf(base) +
                namedEntries.filter { it != base }

            for ((entry, originalName) in ordered) {

                job?.ensureActive()

                val sessionName =
                    if (entry == base.first) {
                        "base.apk"
                    } else {
                        originalName
                    }

                archive.getInputStream(entry).use { input ->

                    writeEntry(
                        session,
                        sessionName,
                        input,
                        entry.size,
                        job,
                        onBytes
                    )
                }
            }
        }
    }

    /**
     * Writes one APK into the installation session.
     */
    private fun writeEntry(
        session: PackageInstaller.Session,
        name: String,
        input: InputStream,
        size: Long,
        job: Job?,
        onBytes: (Long) -> Unit
    ) {

        session.openWrite(name, 0L, size).use { output ->

            val buffer = ByteArray(ApkPackager.BUFFER_SIZE)

            while (true) {

                job?.ensureActive()

                val count = input.read(buffer)

                if (count < 0) break

                output.write(buffer, 0, count)

                onBytes(count.toLong())
            }

            output.flush()
            session.fsync(output)
        }
    }

    fun abandon(
        context: Context,
        sessionId: Int
    ) {
        runCatching {
            context.packageManager.packageInstaller
                .abandonSession(sessionId)
        }
    }
}
