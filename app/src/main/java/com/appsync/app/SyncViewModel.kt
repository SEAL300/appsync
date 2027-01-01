package com.appsync.app

import android.Manifest
import android.app.Application
import android.content.Context
import android.content.BroadcastReceiver
import android.content.IntentFilter
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.net.ConnectivityManager
import android.net.Network
import android.net.LinkProperties
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Build
import android.os.PowerManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.appsync.app.data.ApkPackager
import com.appsync.app.data.AppScanner
import com.appsync.app.data.ProgressTracker
import com.appsync.app.data.ReceivedFileMetadata
import com.appsync.app.data.ReceivedFileReader
import com.appsync.app.install.ApkInstaller
import com.appsync.app.install.ApkValidator
import com.appsync.app.install.InstallResult
import com.appsync.app.install.InstallResults
import com.appsync.app.model.*
import com.appsync.app.net.NetUtils
import com.appsync.app.net.PeerClient
import com.appsync.app.net.SyncServer
import com.appsync.app.service.SyncNotifier
import com.appsync.app.service.SyncService
import com.appsync.app.shizuku.ShizukuHelper
import com.appsync.app.shizuku.ShizukuState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.OutputStream
import java.io.FileNotFoundException
import java.io.IOException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.security.SecureRandom
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList

/** One-off things the UI must react to (snackbars, system dialogs, intents). */
sealed interface UiEvent {
    data class Message(val text: String) : UiEvent
    data class Share(val uris: List<Uri>) : UiEvent
    data object NeedInstallPermission : UiEvent
    data object CloseApp : UiEvent
    data class OpenUrl(val url: String) : UiEvent
    data object OpenShizukuApp : UiEvent
    data object PickFolder : UiEvent
    data class ConfirmInstallAnyway(val filePaths: List<String>, val reason: String) : UiEvent
}

class SyncViewModel(application: Application) : AndroidViewModel(application) {

    private val app: Application = application
    private val prefs = app.getSharedPreferences("appsync_prefs", Context.MODE_PRIVATE)

    private val deviceName: String =
        "${Build.MANUFACTURER.replaceFirstChar { it.titlecase(Locale.ROOT) }} ${Build.MODEL}".trim()

    // ---------------------------------------------------------------- settings
    var themeMode by mutableStateOf(readEnum("theme_mode", AppThemeMode.SYSTEM)); private set
    var uiStyle by mutableStateOf(readEnum("ui_style", com.appsync.app.model.AppUiStyle.MATERIAL)); private set
    var accentColor by mutableStateOf(prefs.getString("accent_color", "cyan") ?: "cyan"); private set
    var connectionMode by mutableStateOf(readEnum("connection_mode", ConnectionMode.HOTSPOT)); private set
    var localNetworkOnly by mutableStateOf(prefs.getBoolean("same_wifi_only", true)); private set
    var folderUri by mutableStateOf(prefs.getString("update_folder_uri", null)); private set
    var autoInstall by mutableStateOf(prefs.getBoolean("auto_install", false)); private set
    var deleteAfterInstall by mutableStateOf(prefs.getBoolean("delete_after_install", true)); private set
    var onboardingDone by mutableStateOf(prefs.getBoolean("onboarding_done", false)); private set
    var autoSaveReceived by mutableStateOf(prefs.getBoolean("auto_save_received", false)); private set
    var autoSyncOnConnect by mutableStateOf(prefs.getBoolean("auto_sync_on_connect", false)); private set

    /** When true the app closes itself (server, service, process) as soon as every transfer is finished. */
    var closeWhenDone by mutableStateOf(false); private set

    // ---------------------------------------------------------------- shizuku
    var shizukuInstall by mutableStateOf(prefs.getBoolean("shizuku_install", false)); private set
    var showAsPlayStore by mutableStateOf(prefs.getBoolean("show_as_play_store", false)); private set
    var shizukuState by mutableStateOf(ShizukuState.NOT_RUNNING); private set
    private var pendingShizukuEnable = false

    // ---------------------------------------------------------------- permissions
    var canInstallPackages by mutableStateOf(true); private set
    var notificationsGranted by mutableStateOf(true); private set
    var batteryUnrestricted by mutableStateOf(true); private set

    /** Set by the UI. Result notifications are only posted while the app is not on screen. */
    @Volatile var appVisible: Boolean = true

    // ---------------------------------------------------------------- updates page
    var updatesTab by mutableStateOf(UpdatesTab.SEND)
    var updatesQuery by mutableStateOf("")
    var hideDifferentSignature by mutableStateOf(prefs.getBoolean("hide_diff_signature", true)); private set
    var hideSystemInUpdates by mutableStateOf(prefs.getBoolean("hide_system_updates", true)); private set
    var hiddenUpdatePackages by mutableStateOf(
        prefs.getStringSet("hidden_update_packages", emptySet())?.toSet() ?: emptySet()
    ); private set
    var updatesSelected by mutableStateOf<Set<String>>(emptySet()); private set
    var sentAwaitingInstall by mutableStateOf<Set<String>>(emptySet()); private set

    // ---------------------------------------------------------------- apps
    var apps by mutableStateOf<List<AppItem>>(emptyList()); private set
    @Volatile private var appsSnapshot: List<AppItem> = emptyList()
    var isScanning by mutableStateOf(false); private set
    var query by mutableStateOf("")
    var category by mutableStateOf(AppCategory.USER)
    var selected by mutableStateOf<Set<String>>(emptySet()); private set
    var blacklistedAppPackages by mutableStateOf(
        prefs.getStringSet("blacklisted_app_packages", emptySet())?.toSet() ?: emptySet()
    ); private set

    fun isAppBlacklisted(packageName: String): Boolean = packageName in blacklistedAppPackages

    fun toggleAppBlacklist(packageName: String) {
        val updated = blacklistedAppPackages.toMutableSet().apply {
            if (!add(packageName)) remove(packageName)
        }.toSet()
        blacklistedAppPackages = updated
        prefs.edit().putStringSet("blacklisted_app_packages", updated).apply()
        selected = selected - packageName
        toast(if (packageName in updated) "App hidden from the Apps list" else "App restored to the Apps list")
    }

    fun blacklistSelected() {
        val packages = selected.toSet()
        if (packages.isEmpty()) return
        val updated = (blacklistedAppPackages + packages).toSet()
        blacklistedAppPackages = updated
        prefs.edit().putStringSet("blacklisted_app_packages", updated).apply()
        selected = emptySet()
        toast("Hidden ${packages.size} apps from the Apps list")
    }

    fun restoreBlacklistedApps() {
        blacklistedAppPackages = emptySet()
        prefs.edit().remove("blacklisted_app_packages").apply()
        toast("All blacklisted apps restored")
    }

    // ---------------------------------------------------------------- network
    var localNet by mutableStateOf<NetUtils.LocalNet?>(null); private set
    var serverRunning by mutableStateOf(false); private set
    var pairCode by mutableStateOf(""); private set
    var peerInput by mutableStateOf(prefs.getString("peer_address", "") ?: "")
    var peerCodeInput by mutableStateOf("")
    var peerState by mutableStateOf<PeerState>(PeerState.Idle); private set
    var isDiscovering by mutableStateOf(false); private set
    var comparison by mutableStateOf<Comparison?>(null); private set
    var statusText by mutableStateOf("Ready"); private set

    private var connectedBase: String? = null
    private var connectedCode: String = ""
    private var remoteApps: List<RemoteAppInfo> = emptyList()

    val pairLink: String?
        get() = localNet?.let { "http://${it.ip}:${SyncConfig.PORT}/#code=$pairCode" }

    // ---------------------------------------------------------------- transfers
    private val _transferMap = MutableStateFlow<Map<String, TransferProgress>>(emptyMap())
    val transferProgress: StateFlow<Map<String, TransferProgress>> = _transferMap.asStateFlow()
    private val _sortedTransfers = MutableStateFlow<List<TransferProgress>>(emptyList())
    val transferList: StateFlow<List<TransferProgress>> = _sortedTransfers.asStateFlow()
    private val transferMap: Map<String, TransferProgress> get() = _transferMap.value
    private fun refreshSortedTransfers() {
        _sortedTransfers.value = transferMap.values.sortedWith(
            compareBy<TransferProgress>({ !it.isActive }, { if (it.isActive) it.seq else -it.seq })
        )
    }
    private val latestTransferByPackage = ConcurrentHashMap<String, TransferProgress>()
    private val transferStateLock = Any()
    private fun putTransfer(progress: TransferProgress) = synchronized(transferStateLock) {
        _transferMap.update { current -> current + (progress.id to progress) }
        latestTransferByPackage.compute(progress.packageName) { _, current ->
            if (current == null || progress.seq >= current.seq) progress else current
        }
        refreshSortedTransfers()
    }
    private fun removeTransfer(id: String) = synchronized(transferStateLock) {
        val removed = transferMap[id] ?: return@synchronized
        _transferMap.update { current -> current - id }
        latestTransferByPackage.computeIfPresent(removed.packageName) { _, current ->
            if (current.id != id) current
            else _transferMap.value.values.filter { it.packageName == removed.packageName }.maxByOrNull { it.seq }
        }
        refreshSortedTransfers()
    }
    var receivedFiles by mutableStateOf<List<File>>(emptyList()); private set
    var receivedMetadata by mutableStateOf<Map<String, ReceivedFileMetadata>>(emptyMap()); private set
    var storageRevision by mutableStateOf(0); private set

    /** Active transfers first (in queue order), then finished ones, newest first. */
    val transfers: List<TransferProgress> get() = _sortedTransfers.value

    fun transferFor(packageName: String): TransferProgress? = latestTransferByPackage[packageName]

    private val activeJobs = CopyOnWriteArrayList<Job>()
    private var pendingSave: List<AppItem>? = null

    private val _events = MutableSharedFlow<UiEvent>(extraBufferCapacity = 16)
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    // per-transfer controls (shared with the server threads)
    private val pausedIds: MutableSet<String> = ConcurrentHashMap.newKeySet()
    private val cancelledIds: MutableSet<String> = ConcurrentHashMap.newKeySet()
    private val taskJobs = ConcurrentHashMap<String, Job>()
    private val retryTasks = ConcurrentHashMap<String, Pair<TransferDirection, Task>>()
    private val transferSemaphore = Semaphore(2)
    private val installSemaphore = Semaphore(1)
    private var pendingSaveFiles: List<File>? = null

    private val server = SyncServer(
        port = SyncConfig.PORT,
        deviceName = deviceName,
        tokenProvider = { pairCode },
        appsProvider = { appsSnapshot },
        autoSyncProvider = { autoSyncOnConnect },
        onPeerPairing = { address, code ->
            viewModelScope.launch(Dispatchers.Main.immediate) {
                fetchPeer(address, code, announce = false, advertiseBack = false, allowAutoSyncStart = false)
            }
        },
        receiveDirProvider = { receiveDir() },
        onProgress = ::putTransfer,
        onFileReceived = { file ->
            viewModelScope.launch {
                loadReceived()
                if (autoSaveReceived) saveReceived(listOf(file))
                if (autoInstall) installFiles(listOf(file))
            }
        },
        isPaused = { it in pausedIds },
        isCancelled = { it in cancelledIds },
        bindAddressProvider = { if (localNetworkOnly) localNet?.ip else null },
        validateUpload = { file, packageName, signature, split, versionCode ->
            // Split APK archives are passed through untouched; PackageInstaller validates
            // the extracted APK set. Keep the existing pre-check for single APK files.
            split || ApkValidator.validate(app, file, packageName, signature, false, versionCode)
        },
        onTransferClosed = { id ->
            cancelledIds -= id
            pausedIds -= id
        }
    )

    private val pendingInstalls = ConcurrentHashMap<Int, CompletableDeferred<InstallResult>>()

    private val connectivityManager = app.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    private val nsdManager = app.getSystemService(Context.NSD_SERVICE) as? NsdManager
    @Volatile private var nsdRegistration: NsdManager.RegistrationListener? = null
    private val packageChangesReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            scanApps()
            loadReceived()
        }
    }
    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) = refreshLocalNetAsync()
        override fun onLost(network: Network) = refreshLocalNetAsync()
        override fun onLinkPropertiesChanged(network: Network, linkProperties: LinkProperties) = refreshLocalNetAsync()
    }

    init {
        runCatching { connectivityManager.registerDefaultNetworkCallback(networkCallback) }
        val packageFilter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addDataScheme("package")
        }
        runCatching {
            if (Build.VERSION.SDK_INT >= 33) {
                ContextCompat.registerReceiver(app, packageChangesReceiver, packageFilter, ContextCompat.RECEIVER_EXPORTED)
            } else {
                @Suppress("DEPRECATION")
                app.registerReceiver(packageChangesReceiver, packageFilter)
            }
        }
        viewModelScope.launch {
            InstallResults.results.collect { result -> pendingInstalls.remove(result.sessionId)?.complete(result) }
        }
        // The Play flavor must not initialize, observe, or query Shizuku at runtime.
        if (BuildConfig.SHIZUKU_ENABLED) {
            ShizukuHelper.addListeners(
                onStateChanged = { refreshShizuku() },
                onPermissionResult = { granted ->
                    refreshShizuku()
                    if (granted) {
                        if (pendingShizukuEnable) setShizukuInstallPref(true)
                        toast("Shizuku permission granted")
                    } else {
                        toast("Shizuku permission denied")
                    }
                    pendingShizukuEnable = false
                }
            )
        }
        startServiceWatcher()
        if (BuildConfig.SHIZUKU_ENABLED) refreshShizuku()
        refreshPermissions()
        refreshLocalNetAsync()
        scanApps()
        loadReceived()
        viewModelScope.launch(Dispatchers.IO) { ApkPackager.cleanShareCache(app) }
    }

    // ---------------------------------------------------------------- background service
    private data class ServiceSummary(val text: String, val percent: Int, val closeArmed: Boolean)

    private fun serviceSummary(
        map: Map<String, TransferProgress>,
        isServerRunning: Boolean,
        armed: Boolean
    ): ServiceSummary? {
        val all = map.values.toList()
        val active = all.filter { it.isActive }
        if (!isServerRunning && active.isEmpty()) return null
        if (active.isEmpty()) return ServiceSummary("Sharing this device. Waiting for the other phone.", -1, armed)
        val counted = all.filter { it.state != TransferState.FAILED }
        val total = counted.sumOf { it.totalBytes }.coerceAtLeast(1L)
        val done = counted.sumOf { if (it.state == TransferState.DONE) it.totalBytes else it.bytesDone.coerceAtMost(it.totalBytes) }
        val percent = ((done * 100L) / total).toInt().coerceIn(0, 99)
        val finished = counted.count { it.state == TransferState.DONE }
        val verb = if (active.all { it.state == TransferState.PAUSED }) "Paused" else active.first().direction.label
        val suffix = if (armed) " · closes when done" else ""
        return ServiceSummary("$verb · $finished of ${counted.size} apps · $percent%$suffix", percent, armed)
    }

    /** Runs the foreground service whenever sharing is on or a transfer is active. */
    private fun startServiceWatcher() {
        SyncService.stopHandler = {
            stopServer()
            cancelTransfers()
        }
        SyncService.closeWhenDoneHandler = { toggleCloseWhenDone() }
        viewModelScope.launch {
            snapshotFlow { serverRunning to closeWhenDone }.combine(_transferMap) { serviceState, map ->
                serviceSummary(map, serviceState.first, serviceState.second)
            }.distinctUntilChanged().collect { summary ->
                if (summary == null) SyncService.stop(app)
                else SyncService.update(app, summary.text, summary.percent, summary.closeArmed)
            }
        }
        // "Close when done": wait a moment (a follow-up step such as auto-install may still be queued), then quit.
        viewModelScope.launch {
            snapshotFlow { closeWhenDone }.combine(_transferMap) { armed, map -> armed && map.values.none { it.isActive } }
                .distinctUntilChanged()
                .collectLatest { finished ->
                    if (finished) {
                        delay(2500)
                        if (closeWhenDone && transferMap.values.none { it.isActive }) shutdownApp()
                    }
                }
        }
    }

    fun toggleCloseWhenDone() {
        closeWhenDone = !closeWhenDone
        toast(if (closeWhenDone) "AppSync will close when all transfers finish" else "AppSync will stay open")
    }

    private fun shutdownApp() {
        closeWhenDone = false
        if (serverRunning) stopServer()
        SyncService.stop(app)
        announce("All transfers finished. AppSync closed.")
        viewModelScope.launch {
            delay(800)
            _events.tryEmit(UiEvent.CloseApp)
        }
    }

    /** Toast while the app is open, a notification when it is in the background. */
    private fun announce(text: String) {
        toast(text)
        if (!appVisible) SyncNotifier.postResult(app, text)
    }

    override fun onCleared() {
        SyncService.stopHandler = null
        SyncService.closeWhenDoneHandler = null
        if (BuildConfig.SHIZUKU_ENABLED) ShizukuHelper.removeListeners()
        server.stop()
        stopNsdAdvertisement()
        runCatching { connectivityManager.unregisterNetworkCallback(networkCallback) }
        runCatching { app.unregisterReceiver(packageChangesReceiver) }
        super.onCleared()
    }

    // ---------------------------------------------------------------- helpers
    private inline fun <reified E : Enum<E>> readEnum(key: String, default: E): E =
        runCatching { enumValueOf<E>(prefs.getString(key, default.name) ?: default.name) }.getOrDefault(default)

    private fun receiveDir(): File = File(app.getExternalFilesDir(null) ?: app.filesDir, "received_apks")

    private companion object {
        const val STALE_UPLOAD_PART_AGE_MS = 24L * 60L * 60L * 1000L
    }

    fun toast(text: String) {
        _events.tryEmit(UiEvent.Message(text))
    }

    private fun friendly(e: Throwable): String = when (e) {
        is SocketTimeoutException -> "Timed out. Check that both phones are on the same network."
        is ConnectException, is NoRouteToHostException ->
            "Can't reach the other device. Is its sharing switch on?"
        is UnknownHostException -> "Address not found."
        is FileNotFoundException -> "File not accessible."
        is IOException -> friendlyInstallMessage(e.message)
        else -> e.message ?: e.javaClass.simpleName
    }

    private fun friendlyInstallMessage(message: String?): String = when {
        message == null -> "Failed"
        message.contains("UPDATE_INCOMPATIBLE") || message.contains("signatures do not match") ->
            "Different signature: this copy can't update the installed app. Uninstall the app first, or skip it."
        message.contains("VERSION_DOWNGRADE") -> "The installed version is newer."
        message.contains("INSUFFICIENT_STORAGE") -> "Not enough storage space."
        else -> message
    }

    // ---------------------------------------------------------------- settings actions
    fun setTheme(mode: AppThemeMode) {
        themeMode = mode
        prefs.edit().putString("theme_mode", mode.name).apply()
    }

    fun updateUiStyle(style: com.appsync.app.model.AppUiStyle) {
        uiStyle = style
        prefs.edit().putString("ui_style", style.name).apply()
    }

    fun changeAccentColor(color: String) {
        val normalized = color.uppercase()
        val legacyPresets = setOf("CYAN", "PURPLE", "GREEN", "ORANGE", "PINK", "RED", "YELLOW", "INDIGO", "MINT", "CORAL")
        val validCustom = normalized.matches(Regex("^#[0-9A-F]{6}$"))
        if (normalized !in legacyPresets && !validCustom) return
        accentColor = if (validCustom) normalized else normalized.lowercase()
        prefs.edit().putString("accent_color", accentColor).apply()
    }

    fun selectConnectionMode(mode: ConnectionMode) {
        connectionMode = mode
        prefs.edit().putString("connection_mode", mode.name).apply()
    }

    fun changeLocalNetworkOnly(enabled: Boolean) {
        localNetworkOnly = enabled
        prefs.edit().putBoolean("same_wifi_only", enabled).apply()
        if (serverRunning) restartServerBinding()
    }

    fun setFolder(uri: Uri) {
        runCatching {
            app.contentResolver.takePersistableUriPermission(
                uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
        }
        folderUri = uri.toString()
        prefs.edit().putString("update_folder_uri", uri.toString()).apply()
        toast("Save folder selected")
        pendingSave?.let {
            pendingSave = null
            saveToFolder(it)
        }
        pendingSaveFiles?.let {
            pendingSaveFiles = null
            saveReceived(it)
        }
    }

    fun cancelPendingSave() {
        pendingSave = null
        pendingSaveFiles = null
    }

    private var signatureJob: Job? = null
    private var scanGeneration = 0L

    // ---------------------------------------------------------------- apps
    fun scanApps() {
        if (isScanning) return
        val generation = ++scanGeneration
        signatureJob?.cancel()
        viewModelScope.launch {
            isScanning = true
            val result = withContext(Dispatchers.IO) { runCatching { AppScanner.scan(app) } }
            result.onSuccess { list ->
                if (generation != scanGeneration) return@onSuccess
                apps = list
                appsSnapshot = list
                val known = list.map { it.packageName }.toSet()
                selected = selected.filter { it in known }.toSet()
                recomputeComparison()
                addSignatures(list, generation)
            }.onFailure { toast("Couldn't read installed apps: ${it.message}") }
            isScanning = false
        }
    }

    /** Second scan phase: signing certificates. Runs in the background so the list appears immediately. */
    private fun addSignatures(list: List<AppItem>, generation: Long) {
        signatureJob?.cancel()
        signatureJob = viewModelScope.launch {
            val signed = withContext(Dispatchers.IO) { runCatching { AppScanner.withSignatures(app, list) }.getOrNull() }
            if (signed != null && generation == scanGeneration) {
                apps = signed
                appsSnapshot = signed
                recomputeComparison()
            }
        }
    }

    fun toggleSelected(pkg: String) {
        if (pkg in blacklistedAppPackages) return
        selected = if (pkg in selected) selected - pkg else selected + pkg
    }

    fun clearSelection() {
        selected = emptySet()
    }

    fun selectAll(category: AppCategory) {
        selected = selected + filterApps(apps, category, query).map { it.packageName }.filterNot { it in blacklistedAppPackages }
    }

    private fun selectedItems(): List<AppItem> = apps.filter { it.packageName in selected && it.packageName !in blacklistedAppPackages }

    // ---------------------------------------------------------------- server / connection
    fun refreshLocalNet() {
        val previousIp = localNet?.ip
        localNet = NetUtils.findLocalNet()
        if (serverRunning && localNetworkOnly && previousIp != localNet?.ip) restartServerBinding()
    }

    private fun refreshLocalNetAsync() {
        viewModelScope.launch(Dispatchers.IO) {
            val detected = NetUtils.findLocalNet()
            withContext(Dispatchers.Main.immediate) {
                val previousIp = localNet?.ip
                localNet = detected
                if (serverRunning && localNetworkOnly && previousIp != detected?.ip) restartServerBinding()
            }
        }
    }

    private fun restartServerBinding() {
        server.stop()
        stopNsdAdvertisement()
        if (localNetworkOnly && (localNet == null || !localNet!!.isLocalLink)) {
            serverRunning = false
            statusText = "Sharing stopped: no local network address"
            toast(statusText)
            return
        }
        server.start().onSuccess {
            serverRunning = true
            startNsdAdvertisement()
            statusText = "Sharing this device"
        }.onFailure {
            serverRunning = false
            toast("Couldn't restart sharing: ${friendly(it)}")
        }
    }

    fun toggleServer() {
        if (serverRunning) stopServer() else startServer()
    }

    private fun startServer() {
        refreshLocalNet()
        if (localNetworkOnly && (localNet == null || !localNet!!.isLocalLink)) {
            toast("No local Wi-Fi or hotspot address is available")
            return
        }
        pairCode = String.format(Locale.US, "%08d", SecureRandom().nextInt(100_000_000))
        server.start()
            .onSuccess {
                serverRunning = true
                startNsdAdvertisement()
                statusText = "Sharing this device"
            }
            .onFailure {
                serverRunning = false
                toast("Couldn't start sharing: ${friendly(it)}")
            }
    }

    private fun startNsdAdvertisement() {
        val manager = nsdManager ?: return
        stopNsdAdvertisement()
        val info = NsdServiceInfo().apply {
            serviceName = "AppSync-" + deviceName.replace(Regex("[^A-Za-z0-9-]"), "-").take(40)
            serviceType = "_syncdrop._tcp."
            port = SyncConfig.PORT
        }
        val listener = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(serviceInfo: NsdServiceInfo) { }
            override fun onRegistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) { nsdRegistration = null }
            override fun onServiceUnregistered(serviceInfo: NsdServiceInfo) { }
            override fun onUnregistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) { }
        }
        nsdRegistration = listener
        runCatching { manager.registerService(info, NsdManager.PROTOCOL_DNS_SD, listener) }
            .onFailure { nsdRegistration = null }
    }

    private fun stopNsdAdvertisement() {
        val listener = nsdRegistration ?: return
        nsdRegistration = null
        runCatching { nsdManager?.unregisterService(listener) }
    }

    private fun stopServer() {
        server.stop()
        stopNsdAdvertisement()
        serverRunning = false
        statusText = "Sharing stopped"
    }

    fun onQrScanned(raw: String) {
        val pairing = PeerClient.parsePeer(raw)
        if (pairing == null) {
            toast("That QR code isn't an AppSync link")
            return
        }
        peerInput = pairing.baseUrl
        pairing.code?.let { peerCodeInput = it }
        // The scanned peer is already sharing (its QR came from its active server).
        // Start sharing locally before connecting so both phones are ready for sync.
        if (!serverRunning) startServer()
        connect()
    }

    fun discover() {
        refreshLocalNet()
        val net = localNet
        if (net == null || (localNetworkOnly && !net.isLocalLink)) {
            toast("Connect to Wi-Fi or turn on the hotspot first")
            return
        }
        if (isDiscovering) return
        viewModelScope.launch {
            isDiscovering = true
            statusText = "Looking for AppSync on your network…"
            val found = PeerClient.discover(app, net.ip)
            isDiscovering = false
            if (found != null) {
                peerInput = found
                statusText = "Found a device. Enter its pair code and connect."
                toast("Found a device at $found")
            } else {
                statusText = "No AppSync device found"
                toast("No device found. Make sure Share this device is on over there.")
            }
        }
    }

    fun connect() {
        val pairing = PeerClient.parsePeer(peerInput)
        if (pairing == null) {
            toast("Enter the other device's address")
            return
        }
        val code = peerCodeInput.ifBlank { pairing.code.orEmpty() }.trim()
        if (code.isEmpty()) {
            toast("Enter the pair code shown on the other device")
            return
        }
        refreshLocalNet()
        if (localNetworkOnly) {
            val net = localNet
            if (net == null || !net.isLocalLink) {
                toast("Connect to Wi-Fi or turn on the hotspot first (Local network only is on)")
                return
            }
            if (!NetUtils.isSameSubnet(net.ip, pairing.host, net.prefixLength)) {
                toast("The other device isn't on your network (${net.ip})")
                return
            }
        }
        peerInput = pairing.baseUrl
        peerCodeInput = code
        prefs.edit().putString("peer_address", pairing.baseUrl).apply()
        fetchPeer(pairing.baseUrl, code, announce = true)
    }

    var isConnectAndSyncRunning by mutableStateOf(false); private set

    /**
     * Bidirectional update sync for apps installed on both devices.
     * Each side sends only when its installed versionCode is strictly newer.
     * Missing apps are deliberately not migrated by this mode.
     */
    fun toggleAutoSyncOnConnect() {
        val enabled = !autoSyncOnConnect
        autoSyncOnConnect = enabled
        prefs.edit().putBoolean("auto_sync_on_connect", enabled).apply()
        if (enabled) {
            if (!serverRunning) startServer()
            if (connectedBase != null) {
                startConnectAndSync()
            } else {
                toast("Sharing enabled. Scan this QR code from the other phone to pair and sync user-app updates.")
            }
        } else {
            toast("Automatic app sync disabled")
        }
    }

    fun startConnectAndSync() {
        val base = connectedBase
        if (base == null) {
            toast("Connect to the other device first")
            return
        }
        if (!serverRunning) {
            toast("Turn on Share this device on both phones before syncing")
            return
        }
        if (isConnectAndSyncRunning) return
        viewModelScope.launch {
            isConnectAndSyncRunning = true
            try {
                statusText = "Comparing both devices for updates…"
                val result = withContext(Dispatchers.IO) { PeerClient.fetchApps(base, connectedCode) }
                result.exceptionOrNull()?.let {
                    toast("Sync comparison failed: ${friendly(it)}")
                    return@launch
                }
                val (name, latestRemote, _) = result.getOrThrow()
                remoteApps = latestRemote
                peerState = PeerState.Connected(name, latestRemote.size)
                recomputeComparison()
                val current = comparison ?: run {
                    toast("Couldn't compare the connected devices")
                    return@launch
                }
                val remoteMap = latestRemote.associateBy { it.packageName }
                val localMap = apps.associateBy { it.packageName }
                val signatureBlocked = current.signatureMismatch
                val toSend = current.newerHere.filter { item ->
                    val remote = remoteMap[item.packageName]
                    !item.isSystemApp && remote != null && !remote.isSystemApp &&
                        item.versionCode > remote.versionCode &&
                        item.packageName !in signatureBlocked
                }
                val toReceive = current.newerThere.filter { remote ->
                    val local = localMap[remote.packageName]
                    !remote.isSystemApp && local != null && !local.isSystemApp &&
                        remote.versionCode > local.versionCode &&
                        remote.packageName !in signatureBlocked
                }
                if (toSend.isEmpty() && toReceive.isEmpty()) {
                    statusText = "Both devices are up to date"
                    toast("Both devices are up to date")
                    return@launch
                }
                statusText = "Syncing ${toSend.size} outgoing and ${toReceive.size} incoming app updates…"
                if (signatureBlocked.isNotEmpty()) {
                    toast("Skipped ${signatureBlocked.size} app(s) with different signing certificates")
                }
                // These enqueue independent send/receive queues. Incoming packages use the
                // existing validation and install flow; auto-install remains controlled by Settings.
                if (toSend.isNotEmpty()) sendToPeer(toSend)
                if (toReceive.isNotEmpty()) receiveFromPeer(toReceive, installAfter = false)
            } finally {
                isConnectAndSyncRunning = false
            }
        }
    }

    fun refreshComparison() {
        val base = connectedBase ?: return
        fetchPeer(base, connectedCode, announce = true)
    }

    fun disconnect() {
        connectedBase = null
        remoteApps = emptyList()
        comparison = null
        peerState = PeerState.Idle
        statusText = "Disconnected"
    }

    private fun fetchPeer(
        base: String,
        code: String,
        announce: Boolean,
        advertiseBack: Boolean = true,
        allowAutoSyncStart: Boolean = true
    ) {
        viewModelScope.launch {
            if (announce) {
                peerState = PeerState.Connecting
                statusText = "Connecting…"
            }
            val result = withContext(Dispatchers.IO) { PeerClient.fetchApps(base, code) }
            result.onSuccess { (name, list, remoteAutoSync) ->
                connectedBase = base
                connectedCode = code
                remoteApps = list
                peerState = PeerState.Connected(name, list.size)
                statusText = "Connected to $name"
                recomputeComparison()

                // Make the connection bidirectional and exchange pairing details over
                // the already authenticated connection.
                if (!serverRunning) startServer()
                if (advertiseBack && serverRunning) {
                    val address = localNet?.let { "http://${it.ip}:${SyncConfig.PORT}" }
                    if (address != null) {
                        viewModelScope.launch(Dispatchers.IO) {
                            PeerClient.advertisePeer(base, code, address, pairCode)
                        }
                    }
                }

                if (allowAutoSyncStart && (autoSyncOnConnect || remoteAutoSync)) {
                    if (!isConnectAndSyncRunning) startConnectAndSync()
                }
            }.onFailure { e ->
                if (announce) {
                    connectedBase = null
                    comparison = null
                    peerState = PeerState.Failed(friendly(e))
                    statusText = "Connection failed"
                }
            }
        }
    }

    private fun recomputeComparison() {
        if (connectedBase == null) {
            comparison = null
            return
        }
        val peerName = (peerState as? PeerState.Connected)?.deviceName ?: "Other device"
        val localMap = apps.associateBy { it.packageName }
        val remoteMap = remoteApps.associateBy { it.packageName }

        val status = HashMap<String, DiffStatus>()
        val mismatch = HashSet<String>()
        val newerHere = ArrayList<AppItem>()
        val missingThere = ArrayList<AppItem>()
        for (a in apps) {
            val r = remoteMap[a.packageName]
            val st = when {
                r == null -> DiffStatus.MISSING_THERE
                a.versionCode > r.versionCode -> DiffStatus.NEWER_HERE
                a.versionCode < r.versionCode -> DiffStatus.OLDER_HERE
                else -> DiffStatus.SAME
            }
            status[a.packageName] = st
            if (r != null && a.signature.isNotEmpty() && r.signature.isNotEmpty() && a.signature != r.signature) {
                mismatch += a.packageName
            }
            if (st == DiffStatus.NEWER_HERE) newerHere += a
            if (st == DiffStatus.MISSING_THERE) missingThere += a
        }
        val newerThere = ArrayList<RemoteAppInfo>()
        val missingHere = ArrayList<RemoteAppInfo>()
        for (r in remoteApps) {
            val l = localMap[r.packageName]
            if (l == null) missingHere += r else if (r.versionCode > l.versionCode) newerThere += r
        }
        // user apps first, then system apps; A-Z inside each group
        val localOrder = compareBy<AppItem>({ it.isSystemApp }, { it.appName.lowercase(Locale.ROOT) })
        val remoteOrder = compareBy<RemoteAppInfo>({ it.isSystemApp }, { it.appName.lowercase(Locale.ROOT) })
        sentAwaitingInstall = sentAwaitingInstall.filterTo(LinkedHashSet()) { pkg ->
            val localVersion = localMap[pkg]?.versionCode ?: return@filterTo false
            (remoteMap[pkg]?.versionCode ?: -1L) < localVersion
        }
        comparison = Comparison(
            peerName = peerName,
            status = status,
            remoteByPackage = remoteMap,
            newerHere = newerHere.sortedWith(localOrder),
            missingThere = missingThere.sortedWith(localOrder),
            newerThere = newerThere.sortedWith(remoteOrder),
            missingHere = missingHere.sortedWith(remoteOrder),
            signatureMismatch = mismatch
        )
    }

    /** The comparison after applying the "hide" filters; what the Updates page and badges show. */
    val visibleComparison: Comparison?
        get() {
            val c = comparison ?: return null
            val hideSig = hideDifferentSignature
            val hideSys = hideSystemInUpdates
            val hidden = hiddenUpdatePackages
            fun keepLocal(a: AppItem) = a.packageName !in hidden && !(hideSys && a.isSystemApp) && !(hideSig && a.packageName in c.signatureMismatch)
            fun keepRemote(r: RemoteAppInfo) = r.packageName !in hidden && !(hideSys && r.isSystemApp) && !(hideSig && r.packageName in c.signatureMismatch)
            return c.copy(
                newerHere = c.newerHere.filter(::keepLocal),
                missingThere = c.missingThere.filter(::keepLocal),
                newerThere = c.newerThere.filter(::keepRemote),
                missingHere = c.missingHere.filter(::keepRemote)
            )
        }

    fun changeHideDifferentSignature(on: Boolean) {
        hideDifferentSignature = on
        prefs.edit().putBoolean("hide_diff_signature", on).apply()
        updatesSelected = emptySet()
    }

    fun changeHideSystemInUpdates(on: Boolean) {
        hideSystemInUpdates = on
        prefs.edit().putBoolean("hide_system_updates", on).apply()
        updatesSelected = emptySet()
    }

    fun hideUpdatePackage(packageName: String) {
        hiddenUpdatePackages = hiddenUpdatePackages + packageName
        prefs.edit().putStringSet("hidden_update_packages", hiddenUpdatePackages).apply()
        updatesSelected = updatesSelected - packageName
    }

    fun unhideUpdatePackage(packageName: String) {
        hiddenUpdatePackages = hiddenUpdatePackages - packageName
        prefs.edit().putStringSet("hidden_update_packages", hiddenUpdatePackages).apply()
    }

    fun toggleUpdateSelected(pkg: String) {
        updatesSelected = if (pkg in updatesSelected) updatesSelected - pkg else updatesSelected + pkg
    }

    fun selectUpdates(packages: Collection<String>) {
        updatesSelected = updatesSelected + packages
    }

    fun clearUpdatesSelection() {
        updatesSelected = emptySet()
    }

    // ---------------------------------------------------------------- transfers
    private class Task(
        val packageName: String,
        val appName: String,
        val totalBytes: Long,
        val run: suspend (ProgressTracker, Job?) -> String?
    )

    private fun enqueue(
        direction: TransferDirection,
        tasks: List<Task>,
        onFinished: (ok: Int, failed: Int) -> Unit = { _, _ -> }
    ) {
        val fresh = tasks.filter { transferMap["${direction.name}:${it.packageName}"]?.isActive != true }
        if (fresh.isEmpty()) {
            toast("Already in progress")
            return
        }
        val ids = fresh.map { "${direction.name}:${it.packageName}" }
        fresh.forEachIndexed { index, task -> retryTasks[ids[index]] = direction to task }
        // One row per app: a new step (e.g. Installing) replaces the finished earlier one (e.g. Received).
        fresh.forEach { t ->
            transferMap.entries
                .filter { it.value.packageName == t.packageName && !it.value.isActive }
                .map { it.key }
                .forEach { removeTransfer(it) }
        }
        fresh.forEachIndexed { i, t ->
            putTransfer(TransferProgress(
                id = ids[i],
                packageName = t.packageName,
                appName = t.appName,
                direction = direction,
                totalBytes = t.totalBytes.coerceAtLeast(1L)
            ))
        }
        fresh.indices.forEach { i ->
            pausedIds -= ids[i]
            cancelledIds -= ids[i]
        }
        val job = viewModelScope.launch {
            val successCount = java.util.concurrent.atomic.AtomicInteger(0)
            val failureCount = java.util.concurrent.atomic.AtomicInteger(0)
            val gate = if (direction == TransferDirection.INSTALLING) installSemaphore else transferSemaphore
            coroutineScope {
                fresh.forEachIndexed { index, task ->
                    launch {
                        gate.withPermit {
                            val id = ids[index]
                            if (id in cancelledIds) {
                                cancelledIds -= id
                                return@withPermit
                            }
                            val base = transferMap[id] ?: return@withPermit
                            var success = false
                            var userCancelled = false
                            val taskJob = launch {
                                val self = coroutineContext[Job]
                                val tracker = ProgressTracker(
                                    base = base,
                                    isPaused = { id in pausedIds },
                                    checkCancelled = {
                                        if (id in cancelledIds) throw CancellationException("Cancelled")
                                        self?.ensureActive()
                                    },
                                    sink = ::putTransfer
                                )
                                tracker.start()
                                try {
                                    val path = withContext(Dispatchers.IO) { task.run(tracker, self) }
                                    tracker.finish(path)
                                    success = true
                                } catch (e: CancellationException) {
                                    userCancelled = true
                                    tracker.fail("Cancelled")
                                    throw e
                                } catch (e: Exception) {
                                    tracker.fail(friendly(e))
                                }
                            }
                            taskJobs[id] = taskJob
                            try {
                                taskJob.join()
                            } finally {
                                taskJobs.remove(id)
                                pausedIds -= id
                                cancelledIds -= id
                            }
                            when {
                                success -> {
                                    retryTasks.remove(id)
                                    successCount.incrementAndGet()
                                }
                                else -> {
                                    retryTasks[id] = direction to task
                                    if (!userCancelled) failureCount.incrementAndGet()
                                }
                            }
                        }
                    }
                }
            }
            onFinished(successCount.get(), failureCount.get())
        }
        activeJobs += job
        job.invokeOnCompletion { activeJobs.remove(job) }
    }

    // ---------------------------------------------------------------- pause / cancel
    fun pauseTransfer(id: String) {
        val t = transferMap[id] ?: return
        if (t.state != TransferState.RUNNING || t.direction == TransferDirection.INSTALLING) return
        pausedIds += id
        putTransfer(t.copy(state = TransferState.PAUSED))
    }

    fun resumeTransfer(id: String) {
        pausedIds -= id
        val t = transferMap[id] ?: return
        if (t.state == TransferState.PAUSED) putTransfer(t.copy(state = TransferState.RUNNING))
    }

    fun pauseAll() {
        transferMap.values.filter { it.state == TransferState.RUNNING }.forEach { pauseTransfer(it.id) }
    }

    fun resumeAll() {
        transferMap.values.filter { it.state == TransferState.PAUSED }.forEach { resumeTransfer(it.id) }
    }

    /** Cancels ONE app's transfer (running, paused or still waiting in the queue). */
    fun cancelTransfer(id: String) {
        val t = transferMap[id] ?: return
        if (!t.isActive) return
        cancelledIds += id
        pausedIds -= id
        taskJobs[id]?.cancel()
        server.cancelTransfer(id)
        if (t.state == TransferState.QUEUED) {
            putTransfer(t.copy(state = TransferState.FAILED, error = "Cancelled"))
        }
        // A running one notices at its next data chunk and marks itself as cancelled.
    }

    fun cancelTransfers() {
        transferMap.values.filter { it.isActive }.forEach { cancelledIds += it.id }
        pausedIds.clear()
        activeJobs.toList().forEach { it.cancel() }
        server.cancelActiveTransfers()
        for ((key, value) in transferMap.entries.toList()) {
            if (value.isActive) putTransfer(value.copy(state = TransferState.FAILED, error = "Cancelled"))
        }
    }

    fun canRetry(id: String): Boolean = retryTasks.containsKey(id)

    fun retryTransfer(id: String) {
        val retry = retryTasks[id]
        if (retry == null) {
            toast("Retry is no longer available for this transfer")
            return
        }
        enqueue(retry.first, listOf(retry.second))
    }

    fun clearFinished() {
        transferMap.filterValues { !it.isActive }.keys.forEach { id ->
            removeTransfer(id)
            retryTasks.remove(id)
        }
    }

    fun sendSelected() = sendToPeer(selectedItems()).also { clearSelection() }
    fun saveSelected() = saveToFolder(selectedItems()).also { clearSelection() }
    fun shareSelected() = share(selectedItems()).also { clearSelection() }

    /** Uploads apps straight to the connected device over the local network. */
    fun sendToPeer(items: List<AppItem>) {
        val base = connectedBase
        if (base == null) {
            toast("Connect to the other device first (Home tab)")
            return
        }
        if (items.isEmpty()) return
        val mismatched = items.filter { it.packageName in (comparison?.signatureMismatch ?: emptySet()) }
        if (mismatched.isNotEmpty()) toast("Skipped ${mismatched.size} app(s) with a different signing certificate")
        val sendable = items - mismatched.toSet()
        if (sendable.isEmpty()) return
        val code = connectedCode
        enqueue(
            TransferDirection.SENDING,
            sendable.map { item ->
                Task(item.packageName, item.appName, item.sizeBytes) { tracker, job ->
                    PeerClient.upload(base, code, item, job, tracker::add)
                    withContext(Dispatchers.Main.immediate) { sentAwaitingInstall = sentAwaitingInstall + item.packageName }
                    null
                }
            }
        ) { ok, failed ->
            if (ok > 0) fetchPeer(base, code, announce = false, advertiseBack = false, allowAutoSyncStart = false) // refresh the comparison
            announce(summary("Sent", ok, failed))
        }
    }

    /** Downloads apps from the connected device. */
    fun receiveFromPeer(items: List<RemoteAppInfo>, installAfter: Boolean = false) {
        val base = connectedBase
        if (base == null) {
            toast("Connect to the other device first (Home tab)")
            return
        }
        if (items.isEmpty()) return
        val code = connectedCode
        val received = CopyOnWriteArrayList<File>()
        enqueue(
            TransferDirection.RECEIVING,
            items.map { remote ->
                Task(remote.packageName, remote.appName, remote.sizeBytes) { tracker, job ->
                    val dir = receiveDir().apply { mkdirs() }
                    val ext = if (remote.isSplitApk) "zip" else "apk"
                    val file = File(dir, "${remote.packageName}_v${remote.versionCode}.$ext")
                    PeerClient.download(base, code, remote, file, job, tracker::add)
                    received += file
                    file.absolutePath
                }
            }
        ) { ok, failed ->
            loadReceived()
            announce(summary("Received", ok, failed))
            if (autoSaveReceived && received.isNotEmpty()) saveReceived(received.toList())
            if ((installAfter || autoInstall) && received.isNotEmpty()) installFiles(received.toList())
        }
    }

    /** Copies apps into the folder the user picked in Settings. */
    fun saveToFolder(items: List<AppItem>) {
        if (items.isEmpty()) return
        val uriString = folderUri
        if (uriString == null) {
            pendingSave = items
            _events.tryEmit(UiEvent.PickFolder)
            return
        }
        enqueue(
            TransferDirection.SAVING,
            items.map { item ->
                Task(item.packageName, item.appName, item.sizeBytes) { tracker, job ->
                    createInFolder(uriString, ApkPackager.fileName(item), ApkPackager.mimeType(item)) { out ->
                        ApkPackager.writeApp(item, out, job, tracker::add)
                    }
                    null
                }
            }
        ) { ok, failed -> announce(summary("Saved", ok, failed)) }
    }

    /** Copies received .apk / .zip files to the save folder (the originals stay until you delete or install them). */
    fun saveReceived(files: List<File>) {
        val valid = files.filter { it.exists() }
        if (valid.isEmpty()) {
            toast("Nothing to save")
            return
        }
        val uriString = folderUri
        if (uriString == null) {
            pendingSaveFiles = valid
            _events.tryEmit(UiEvent.PickFolder)
            return
        }
        val tasks = valid.map { file ->
            val pkg = receivedNameRegex.matchEntire(file.name)?.groupValues?.get(1) ?: file.nameWithoutExtension
            val label = apps.firstOrNull { it.packageName == pkg }?.appName
                ?: remoteApps.firstOrNull { it.packageName == pkg }?.appName
                ?: pkg
            val mime = if (file.name.endsWith(".zip", ignoreCase = true)) "application/zip" else "application/vnd.android.package-archive"
            Task(pkg, label, file.length()) { tracker, job ->
                createInFolder(uriString, file.name, mime) { out ->
                    FileInputStream(file).use { input -> ApkPackager.copy(input, out, job, tracker::add) }
                }
                null
            }
        }
        enqueue(TransferDirection.SAVING, tasks) { ok, failed -> announce(summary("Saved", ok, failed)) }
    }

    fun saveAllReceived() = saveReceived(receivedFiles)

    private fun createInFolder(uriString: String, name: String, mime: String, write: (OutputStream) -> Unit) {
        val root = DocumentFile.fromTreeUri(app, Uri.parse(uriString))?.takeIf { it.canWrite() }
            ?: throw IOException("Can't write to the save folder. Choose it again in Settings.")
        root.findFile(name)?.delete()
        val doc = root.createFile(mime, name) ?: throw IOException("Couldn't create a file in the folder")
        try {
            val stream = app.contentResolver.openOutputStream(doc.uri)
                ?: throw IOException("Couldn't open the output file")
            BufferedOutputStream(stream, ApkPackager.BUFFER_SIZE).use { write(it) }
        } catch (e: Throwable) {
            doc.delete()
            throw e
        }
    }

    /** Prepares files and opens the Android share sheet (Bluetooth, Nearby Share, ...). */
    
/**
 * Shares the currently installed AppSync application.
 * Supports APK and split APK installations.
 */
fun shareThisApp() {
    viewModelScope.launch {
        try {
            val self = withContext(Dispatchers.IO) {
                apps.firstOrNull { it.packageName == app.packageName }
                    ?: AppScanner.scan(app)
                        .firstOrNull { it.packageName == app.packageName }
            }

            if (self == null) {
                toast("Unable to locate the AppSync APK")
                return@launch
            }

            share(listOf(self))

        } catch (e: Exception) {
            toast(
                "Unable to prepare AppSync for sharing: ${
                    e.message ?: "Unknown error"
                }"
            )
        }
    }
}

    fun share(items: List<AppItem>) {
        if (items.isEmpty()) return
        val uris = CopyOnWriteArrayList<Uri>()
        enqueue(
            TransferDirection.PREPARING,
            items.map { item ->
                Task(item.packageName, item.appName, item.sizeBytes) { tracker, job ->
                    val file = ApkPackager.prepareForShare(app, item, job, tracker::add)
                    uris += FileProvider.getUriForFile(app, "${app.packageName}.fileprovider", file)
                    file.absolutePath
                }
            }
        ) { ok, failed ->
            if (uris.isNotEmpty()) _events.tryEmit(UiEvent.Share(uris.toList()))
            refreshStorageStats()
            if (failed > 0) announce(summary("Prepared", ok, failed))
        }
    }

    private fun summary(verb: String, ok: Int, failed: Int): String = when {
        failed == 0 -> "$verb $ok app${if (ok == 1) "" else "s"}"
        ok == 0 -> "$verb failed for $failed app${if (failed == 1) "" else "s"}"
        else -> "$verb $ok, $failed failed"
    }

    fun exportAppInventory() {
        val snapshot = apps.toList()
        if (snapshot.isEmpty()) {
            toast("No apps to export")
            return
        }
        viewModelScope.launch {
            val file = withContext(Dispatchers.IO) {
                val exportDir = File(app.cacheDir, "shared_apks").apply { mkdirs() }
                val target = File(exportDir, "appsync-app-inventory.csv")
                target.bufferedWriter(Charsets.UTF_8).use { writer ->
                    writer.appendLine("app_name,package_name,version_name,version_code,size_bytes,is_split,is_system,last_update_time,signature_sha256")
                    snapshot.forEach { item ->
                        val fields = listOf(
                            item.appName, item.packageName, item.versionName, item.versionCode.toString(),
                            item.sizeBytes.toString(), item.isSplitApk.toString(), item.isSystemApp.toString(),
                            item.lastUpdateTime.toString(), item.signature
                        )
                        writer.appendLine(fields.joinToString(",") { value -> "\"${value.replace("\"", "\"\"")}\"" })
                    }
                }
                target
            }
            runCatching {
                val uri = FileProvider.getUriForFile(app, "${app.packageName}.fileprovider", file)
                _events.tryEmit(UiEvent.Share(listOf(uri)))
                refreshStorageStats()
            }.onFailure { toast("Couldn't export inventory: ${it.message}") }
        }
    }

    // ---------------------------------------------------------------- received files
    fun loadReceived() {
        viewModelScope.launch {
            val files = withContext(Dispatchers.IO) {
                val directory = receiveDir()
                val now = System.currentTimeMillis()
                // Keep recent partial uploads intact; remove only abandoned upload fragments.
                directory.listFiles()?.forEach { file ->
                    if (file.isFile && file.name.endsWith(".part", ignoreCase = true) &&
                        now - file.lastModified() > STALE_UPLOAD_PART_AGE_MS
                    ) {
                        runCatching { file.delete() }
                    }
                }
                directory.listFiles { file ->
                    file.isFile && (file.name.endsWith(".apk", ignoreCase = true) ||
                        file.name.endsWith(".zip", ignoreCase = true))
                }?.sortedByDescending { it.lastModified() }.orEmpty()
            }
            receivedFiles = files
            val (metadata, receivedBytes, sharedBytes) = withContext(Dispatchers.IO) {
                val parsed = files.mapNotNull { file -> ReceivedFileReader.read(app, file)?.let { file.absolutePath to it } }.toMap()
                Triple(parsed, directorySize(receiveDir()), directorySize(File(app.cacheDir, "shared_apks")))
            }
            receivedMetadata = metadata
            receivedStorageBytes = receivedBytes
            sharedStorageBytes = sharedBytes
            ReceivedFileReader.prune(files)
            storageRevision++
        }
    }

    fun shareReceived(file: File) {
        if (!file.exists()) {
            toast("File is no longer available")
            return
        }
        runCatching {
            val uri = FileProvider.getUriForFile(app, "${app.packageName}.fileprovider", file)
            _events.tryEmit(UiEvent.Share(listOf(uri)))
        }.onFailure { toast("Couldn't share file: ${it.message}") }
    }

    var receivedStorageBytes by mutableStateOf(0L); private set
    var sharedStorageBytes by mutableStateOf(0L); private set

    private fun refreshStorageStats() {
        viewModelScope.launch(Dispatchers.IO) {
            val received = directorySize(receiveDir())
            val shared = directorySize(File(app.cacheDir, "shared_apks"))
            withContext(Dispatchers.Main.immediate) {
                receivedStorageBytes = received
                sharedStorageBytes = shared
                storageRevision++
            }
        }
    }

    fun clearAllReceived() {
        viewModelScope.launch(Dispatchers.IO) {
            // Do not delete in-flight .part uploads; only clear completed received packages.
            receiveDir().listFiles()?.filter { file ->
                file.isFile && (file.name.endsWith(".apk", ignoreCase = true) ||
                    file.name.endsWith(".zip", ignoreCase = true))
            }?.forEach { runCatching { it.delete() } }
            withContext(Dispatchers.Main.immediate) {
                loadReceived()
                storageRevision++
                toast("Received files cleared")
            }
        }
    }

    fun clearSharedCache() {
        viewModelScope.launch(Dispatchers.IO) {
            File(app.cacheDir, "shared_apks").deleteRecursively()
            withContext(Dispatchers.Main.immediate) {
                sharedStorageBytes = 0L
                storageRevision++
                toast("Temporary shared files cleared")
            }
        }
    }

    private fun directorySize(file: File): Long = when {
        !file.exists() -> 0L
        file.isFile -> file.length()
        else -> file.listFiles()?.sumOf(::directorySize) ?: 0L
    }

    fun deleteReceived(file: File) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { file.delete() }
            loadReceived()
        }
    }

    // ---------------------------------------------------------------- installing
    private val receivedNameRegex = Regex("^(.+)_v(\\d+)(?:_\\d+)?\\.(apk|zip)$")

    fun refreshPermissions() {
        canInstallPackages = if (Build.VERSION.SDK_INT >= 26) app.packageManager.canRequestPackageInstalls() else true
        notificationsGranted = if (Build.VERSION.SDK_INT >= 33) {
            ContextCompat.checkSelfPermission(app, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        } else true
        batteryUnrestricted = runCatching {
            (app.getSystemService(Context.POWER_SERVICE) as PowerManager).isIgnoringBatteryOptimizations(app.packageName)
        }.getOrDefault(true)
    }

    private fun requireInstallPermission(): Boolean {
        refreshPermissions()
        if (canInstallPackages) return true
        _events.tryEmit(UiEvent.NeedInstallPermission)
        return false
    }

    fun install(path: String) = installFiles(listOf(File(path)))

    /** Installs every received .apk / .zip (split) file, one after another. */
    fun installAll() = installFiles(receivedFiles)

    private var pendingMismatchInstallFiles: List<File>? = null

    fun installFiles(files: List<File>) {
        val valid = files.filter { it.exists() && it.isFile }
        if (valid.isEmpty()) {
            toast("Nothing to install")
            loadReceived()
            return
        }
        if (!useShizuku() && !requireInstallPermission()) return

        viewModelScope.launch {
            // ZIP split-APK archives deliberately skip AppSync's metadata/signature
            // verification. They are unpacked into one PackageInstaller session, where
            // Android checks whether the APK set can actually be installed.
            val singleApks = valid.filterNot { it.extension.equals("zip", ignoreCase = true) }
            val inspection = withContext(Dispatchers.IO) {
                singleApks.mapNotNull { file ->
                    val advertised = receivedNameRegex.matchEntire(file.name)
                    val expectedPackage = advertised?.groupValues?.get(1) ?: file.nameWithoutExtension
                    val expectedVersion = advertised?.groupValues?.get(2)?.toLongOrNull() ?: 0L
                    val advertisedSignature = remoteApps.firstOrNull {
                        it.packageName == expectedPackage
                    }?.signature.orEmpty()

                    if (!ApkValidator.validate(
                            app, file, expectedPackage, advertisedSignature, false, expectedVersion
                        )
                    ) {
                        file to "The received APK is not valid or readable."
                    } else {
                        ApkValidator.mismatchReason(
                            app, file, expectedPackage, advertisedSignature, false, expectedVersion
                        )?.let { reason -> file to reason }
                    }
                }
            }

            val invalid = inspection.filter {
                it.second == "The received APK is not valid or readable."
            }
            if (invalid.isNotEmpty()) {
                toast("Some received APK files are invalid. They have been kept and were not installed.")
                loadReceived()
                return@launch
            }

            val mismatches = inspection.filter { it.second.isNotBlank() }
            if (mismatches.isNotEmpty()) {
                pendingMismatchInstallFiles = valid
                _events.emit(
                    UiEvent.ConfirmInstallAnyway(
                        filePaths = valid.map { it.absolutePath },
                        reason = mismatches.joinToString("\n\n") { (file, reason) ->
                            "${file.name}:\n$reason"
                        }
                    )
                )
            } else {
                enqueueInstallFiles(valid)
            }
        }
    }

    /** Called only after the user explicitly accepts a single-APK metadata mismatch warning. */
    fun confirmInstallAnyway(confirmed: Boolean) {
        val files = pendingMismatchInstallFiles
        pendingMismatchInstallFiles = null
        if (confirmed && !files.isNullOrEmpty()) {
            enqueueInstallFiles(files.filter { it.exists() && it.isFile })
        }
    }

    private fun enqueueInstallFiles(valid: List<File>) {
        if (valid.isEmpty()) return
        val tasks = valid.map { file ->
            val pkg = receivedNameRegex.matchEntire(file.name)?.groupValues?.get(1) ?: file.nameWithoutExtension
            val label = apps.firstOrNull { it.packageName == pkg }?.appName
                ?: remoteApps.firstOrNull { it.packageName == pkg }?.appName
                ?: pkg
            Task(pkg, label, file.length()) { tracker, job -> installOne(file, tracker, job) }
        }
        enqueue(TransferDirection.INSTALLING, tasks) { ok, failed ->
            loadReceived()
            scanApps()
            announce(summary("Installed", ok, failed))
        }
    }

    private fun useShizuku(): Boolean = BuildConfig.SHIZUKU_ENABLED && shizukuInstall && ShizukuHelper.hasPermission()

    private suspend fun installOne(file: File, tracker: ProgressTracker, job: Job?): String? {
        if (useShizuku()) {
            val error = ShizukuHelper.install(app, file, showAsPlayStore)
            if (error != null) throw IOException(error)
            tracker.add(file.length())
            if (deleteAfterInstall) file.delete()
            return null
        }
        val deferred = CompletableDeferred<InstallResult>()
        var sessionId = -1
        var finished = false
        try {
            sessionId = ApkInstaller.startInstall(app, file, job, tracker::add) { id -> pendingInstalls[id] = deferred }
            val result = withTimeoutOrNull(INSTALL_TIMEOUT_MS) { deferred.await() }
                ?: throw IOException("Install timed out. Confirm the system dialog when it appears.")
            if (!result.success) throw IOException(result.message ?: "Install failed")
            finished = true
            if (deleteAfterInstall) file.delete()
            return null
        } finally {
            if (sessionId >= 0) {
                pendingInstalls.remove(sessionId)
                if (!finished) ApkInstaller.abandon(app, sessionId)
            }
        }
    }

    // ---------------------------------------------------------------- shizuku actions
    fun refreshShizuku() {
        if (!BuildConfig.SHIZUKU_ENABLED) return
        shizukuState = ShizukuHelper.state(app)
    }

    fun changeShowAsPlayStore(on: Boolean) {
        if (!BuildConfig.SHIZUKU_ENABLED) return
        showAsPlayStore = on
        prefs.edit().putBoolean("show_as_play_store", on).apply()
    }

    private fun setShizukuInstallPref(on: Boolean) {
        shizukuInstall = on
        prefs.edit().putBoolean("shizuku_install", on).apply()
    }

    /** The "Enable Shizuku" button: walks the user through whatever is still missing. */
    fun enableShizuku() {
        if (!BuildConfig.SHIZUKU_ENABLED) return
        refreshShizuku()
        when (shizukuState) {
            ShizukuState.NOT_INSTALLED -> {
                toast("Install Shizuku first")
                _events.tryEmit(UiEvent.OpenUrl(ShizukuHelper.DOWNLOAD_URL))
            }
            ShizukuState.NOT_RUNNING -> {
                toast("Start Shizuku (wireless debugging or root), then come back")
                _events.tryEmit(UiEvent.OpenShizukuApp)
            }
            ShizukuState.NEEDS_PERMISSION -> requestShizukuPermission()
            ShizukuState.READY -> toast("Shizuku is ready")
        }
    }

    private fun requestShizukuPermission() {
        if (!BuildConfig.SHIZUKU_ENABLED) return
        if (ShizukuHelper.permissionPermanentlyDenied()) {
            pendingShizukuEnable = false
            toast("Allow AppSync inside the Shizuku app")
            _events.tryEmit(UiEvent.OpenShizukuApp)
            return
        }
        runCatching { ShizukuHelper.requestPermission() }
            .onFailure { toast("Couldn't ask Shizuku for permission") }
    }

    /** The silent-install switch. The first press asks Shizuku for permission. */
    fun changeShizukuInstall(on: Boolean) {
        if (!BuildConfig.SHIZUKU_ENABLED) return
        if (!on) {
            pendingShizukuEnable = false
            setShizukuInstallPref(false)
            return
        }
        refreshShizuku()
        when (shizukuState) {
            ShizukuState.READY -> setShizukuInstallPref(true)
            ShizukuState.NEEDS_PERMISSION -> {
                pendingShizukuEnable = true
                requestShizukuPermission()
            }
            else -> enableShizuku()
        }
    }

    fun changeAutoSaveReceived(on: Boolean) {
        autoSaveReceived = on
        prefs.edit().putBoolean("auto_save_received", on).apply()
        if (on && folderUri == null) _events.tryEmit(UiEvent.PickFolder)
    }

    fun changeAutoInstall(on: Boolean) {
        autoInstall = on
        prefs.edit().putBoolean("auto_install", on).apply()
        if (on) requireInstallPermission()
    }

    fun changeDeleteAfterInstall(on: Boolean) {
        deleteAfterInstall = on
        prefs.edit().putBoolean("delete_after_install", on).apply()
    }

    fun finishOnboarding() {
        onboardingDone = true
        prefs.edit().putBoolean("onboarding_done", true).apply()
    }

    companion object {
        private const val INSTALL_TIMEOUT_MS = 5 * 60 * 1000L

        fun filterApps(apps: List<AppItem>, category: AppCategory, query: String): List<AppItem> =
            apps.filter { a ->
                val inCategory = when (category) {
                    AppCategory.USER -> !a.isSystemApp
                    AppCategory.SYSTEM -> a.isSystemApp
                }
                inCategory && (query.isBlank() ||
                    a.appName.contains(query, ignoreCase = true) ||
                    a.packageName.contains(query, ignoreCase = true))
            }
    }
}
