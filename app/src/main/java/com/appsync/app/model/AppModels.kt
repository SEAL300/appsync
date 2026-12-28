package com.appsync.app.model

import java.util.concurrent.atomic.AtomicLong

object SyncConfig {
    const val PORT = 8988
}

enum class AppThemeMode(val label: String) {
    OLED("OLED"),
    DARK("Dark"),
    LIGHT("Light"),
    SYSTEM("System"),
    CYBERPUNK("Cyberpunk"),
    LIQUID_GLASS("Liquid Glass")
}

enum class AppUiStyle(val label: String) {
    MATERIAL("Material"), NEUMORPHISM("Neumorphism"), CYBERPUNK("Cyberpunk"),
    NEO_BRUTALISM("Neo-Brutalism"), LIQUID_GLASS("Liquid Glass")
}

enum class ConnectionMode(val label: String) {
    HOTSPOT("Hotspot"),
    WIFI_DIRECT("Wi-Fi Direct")
}

/** Tabs on the Apps page (updates have their own page). */
enum class AppCategory(val label: String) {
    USER("User"),
    SYSTEM("System")
}

/** Tabs on the Updates page. */
enum class UpdatesTab(val label: String) {
    SEND("Send"),
    RECEIVE("Receive"),
    MISSING("Missing")
}

enum class TransferDirection(val label: String, val doneLabel: String) {
    PREPARING("Preparing", "Ready to share"),
    INSTALLING("Installing", "Installed"),
    SAVING("Saving", "Saved"),
    SENDING("Sending", "Sent"),
    RECEIVING("Receiving", "Received")
}

enum class TransferState { QUEUED, RUNNING, PAUSED, DONE, FAILED }

data class TransferProgress(
    val id: String,
    val packageName: String,
    val appName: String,
    val direction: TransferDirection,
    val bytesDone: Long = 0L,
    val totalBytes: Long = 1L,
    val state: TransferState = TransferState.QUEUED,
    val error: String? = null,
    val filePath: String? = null,
    val speedBytesPerSecond: Long = 0L,
    val etaSeconds: Long? = null,
    val seq: Long = nextSeq()
) {
    val isActive: Boolean
        get() = state == TransferState.QUEUED || state == TransferState.RUNNING || state == TransferState.PAUSED

    /** 0..100. Only reaches 100 once the transfer is really finished. */
    val percent: Int
        get() = when {
            state == TransferState.DONE -> 100
            totalBytes <= 0L -> 0
            else -> ((bytesDone * 100L) / totalBytes).toInt().coerceIn(0, 99)
        }

    val fraction: Float
        get() = percent / 100f

    private companion object {
        private val counter = AtomicLong()
        fun nextSeq(): Long = counter.incrementAndGet()
    }
}

/**
 * An app installed on THIS device.
 * [isSystemApp] is true only for pure system apps; system apps that received
 * an update from the store (Chrome, YouTube...) count as normal user apps.
 */
data class AppItem(
    val appName: String,
    val packageName: String,
    val versionName: String,
    val versionCode: Long,
    val sizeBytes: Long,
    val isSplitApk: Boolean,
    val isSystemApp: Boolean,
    val sourceDir: String?,
    val splitSourceDirs: List<String>,
    /** SHA-256 of the signing certificate(s). Apps with different signatures can't update each other. */
    val signature: String = "",
    val lastUpdateTime: Long = 0L
)

/** An app reported by the other device. */
data class RemoteAppInfo(
    val packageName: String,
    val appName: String,
    val versionCode: Long,
    val versionName: String,
    val isSplitApk: Boolean,
    val isSystemApp: Boolean,
    val sizeBytes: Long,
    val signature: String = ""
)

enum class DiffStatus { NEWER_HERE, MISSING_THERE, OLDER_HERE, SAME }

/** Result of comparing this device with the connected one (user apps only in the lists). */
data class Comparison(
    val peerName: String,
    val status: Map<String, DiffStatus>,
    val remoteByPackage: Map<String, RemoteAppInfo>,
    val newerHere: List<AppItem>,
    val missingThere: List<AppItem>,
    val newerThere: List<RemoteAppInfo>,
    val missingHere: List<RemoteAppInfo>,
    /** Packages installed on both devices but signed with different keys. */
    val signatureMismatch: Set<String> = emptySet()
) {
    val sendCount: Int get() = newerHere.size + missingThere.size
    val receiveCount: Int get() = newerThere.size + missingHere.size
    /** Only apps with a newer installed version count as updates; missing apps stay separate. */
    val updatesCount: Int get() = newerHere.size + newerThere.size
    val actionableCount: Int get() = sendCount + receiveCount
}

sealed interface PeerState {
    data object Idle : PeerState
    data object Connecting : PeerState
    data class Connected(val deviceName: String, val appCount: Int) : PeerState
    data class Failed(val message: String) : PeerState
}
