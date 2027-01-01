package com.appsync.app.ui

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.appsync.app.AppSyncApplication
import com.appsync.app.SyncViewModel
import com.appsync.app.UiEvent
import com.appsync.app.net.NetUtils
import com.appsync.app.shizuku.ShizukuHelper
import com.appsync.app.util.findActivity
import com.appsync.app.ui.theme.AppSyncTheme
import kotlinx.coroutines.launch

/** The ViewModel lives in the Application so it survives the Activity being closed. */
@Composable
private fun rememberAppViewModel(): SyncViewModel {
    val application = LocalContext.current.applicationContext as AppSyncApplication
    return viewModel<SyncViewModel>(
        viewModelStoreOwner = application,
        factory = ViewModelProvider.AndroidViewModelFactory.getInstance(application)
    )
}

private const val PAGE_HOME = 0
private const val PAGE_UPDATES = 1
private const val PAGE_APPS = 2
private const val PAGE_SETTINGS = 3

@Composable
fun AppSyncApp(vm: SyncViewModel = rememberAppViewModel()) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pagerState = rememberPagerState(pageCount = { 4 })
    val snackbar = remember { SnackbarHostState() }
    var showQr by remember { mutableStateOf(false) }
    var installMismatch by remember { mutableStateOf<UiEvent.ConfirmInstallAnyway?>(null) }

    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) vm.setFolder(uri) else vm.cancelPendingSave()
    }

    val notificationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        vm.refreshPermissions()
    }
    val permissionActions = remember {
        PermissionActions(
            openInstallSettings = { openInstallSettings(context) },
            requestNotifications = {
                if (Build.VERSION.SDK_INT >= 33) notificationLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            },
            pickFolder = { folderPicker.launch(null) },
            openBatterySettings = {
                runCatching { context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
            }
        )
    }

    fun openQrDialog() {
        if (vm.pairLink != null) showQr = true
        else vm.toast("Turn on Wi-Fi or the hotspot, then tap QR")
    }

    fun scanQr() {
        // Google Code Scanner must be launched with the foreground Activity, not an
        // application/wrapped context. Resolve and validate it before creating the client.
        val activity = context.findActivity()
        if (activity == null || activity.isFinishing || activity.isDestroyed) {
            vm.toast("Scanner unavailable. Type the address and pair code instead.")
            return
        }

        try {
            val options = GmsBarcodeScannerOptions.Builder()
                .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
                .build()
            GmsBarcodeScanning.getClient(activity, options).startScan()
                .addOnSuccessListener(activity) { barcode ->
                    barcode.rawValue?.let(vm::onQrScanned)
                }
                .addOnFailureListener(activity) {
                    vm.toast("Scanner unavailable. Type the address and pair code instead.")
                }
        } catch (_: Exception) {
            // Client creation or scanner launch can fail synchronously on devices
            // without a usable Google Play services scanner module.
            vm.toast("Scanner unavailable. Type the address and pair code instead.")
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_START) { vm.appVisible = true }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { vm.appVisible = false }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        vm.refreshLocalNet()
        vm.refreshPermissions()
        vm.refreshShizuku()
    }

    LaunchedEffect(Unit) {
        vm.events.collect { event ->
            when (event) {
                is UiEvent.Message -> {
                    snackbar.currentSnackbarData?.dismiss()
                    launch { snackbar.showSnackbar(event.text) }
                }
                is UiEvent.Share -> launchShare(context, event.uris)
                UiEvent.NeedInstallPermission -> {
                    vm.toast("Allow AppSync to install apps, then try again")
                    openInstallSettings(context)
                }
                is UiEvent.OpenUrl -> runCatching {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(event.url)))
                }
                UiEvent.OpenShizukuApp -> runCatching {
                    context.packageManager.getLaunchIntentForPackage(ShizukuHelper.SHIZUKU_PACKAGE)
                        ?.let { context.startActivity(it) }
                }
                UiEvent.CloseApp -> context.findActivity()?.finishAndRemoveTask()
                UiEvent.PickFolder -> folderPicker.launch(null)
                UiEvent.ShowQr -> openQrDialog()
                is UiEvent.ConfirmInstallAnyway -> installMismatch = event
            }
        }
    }

    BackHandler(enabled = pagerState.currentPage != PAGE_HOME) {
        scope.launch { pagerState.animateScrollToPage(PAGE_HOME) }
    }

    AppSyncTheme(vm.themeMode, vm.dynamicColors) {
        val imeOpen = WindowInsets.ime.getBottom(LocalDensity.current) > 0
        Scaffold(
            modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
            containerColor = Color.Transparent,
            snackbarHost = { SnackbarHost(snackbar) },
            bottomBar = {
                // Hide the app navigation while typing so the Updates search + tabs sit right above the keyboard.
                if (!imeOpen) NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    val updates = vm.visibleComparison?.actionableCount ?: 0
                    NavItem(pagerState.currentPage == PAGE_HOME, "Home", Icons.Rounded.Home) {
                        scope.launch { pagerState.animateScrollToPage(PAGE_HOME) }
                    }
                    NavigationBarItem(
                        selected = pagerState.currentPage == PAGE_UPDATES,
                        onClick = { scope.launch { pagerState.animateScrollToPage(PAGE_UPDATES) } },
                        icon = {
                            BadgedBox(badge = { if (updates > 0) Badge { Text("$updates") } }) {
                                Icon(Icons.Rounded.SyncAlt, null)
                            }
                        },
                        label = { Text("Updates") }
                    )
                    NavItem(pagerState.currentPage == PAGE_APPS, "Apps", Icons.Rounded.Apps) {
                        scope.launch { pagerState.animateScrollToPage(PAGE_APPS) }
                    }
                    NavItem(pagerState.currentPage == PAGE_SETTINGS, "Settings", Icons.Rounded.Settings) {
                        scope.launch { pagerState.animateScrollToPage(PAGE_SETTINGS) }
                    }
                }
            }
        ) { inner ->
            HorizontalPager(
                state = pagerState,
                beyondViewportPageCount = 1,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(inner)
                    .consumeWindowInsets(inner)
                    .imePadding()
            ) { page ->
                when (page) {
                    PAGE_HOME -> HomeScreen(
                        vm = vm,
                        onScanQr = ::scanQr,
                        onShowQr = ::openQrDialog,
                        onOpenUpdates = { scope.launch { pagerState.animateScrollToPage(PAGE_UPDATES) } }
                    )
                    PAGE_UPDATES -> UpdatesScreen(vm, onGoHome = { scope.launch { pagerState.animateScrollToPage(PAGE_HOME) } })
                    PAGE_APPS -> AppsScreen(vm)
                    else -> SettingsScreen(vm, permissionActions)
                }
            }
        }

        if (!vm.onboardingDone) OnboardingDialog(vm, permissionActions)

        if (showQr) {
            val link = vm.pairLink
            if (link == null) showQr = false else QrDialog(link, vm.pairCode) { showQr = false }
        }

        installMismatch?.let { request ->
            AlertDialog(
                onDismissRequest = {
                    installMismatch = null
                    vm.confirmInstallAnyway(false)
                },
                title = { Text("App details do not match") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("The received APK differs from the sender's advertised app details:")
                        Text(request.reason, style = MaterialTheme.typography.bodySmall)
                        Text("Installing anyway can install a different app or fail to update an existing app. Only continue if you trust the sending device and file.")
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        installMismatch = null
                        vm.confirmInstallAnyway(true)
                    }) { Text("Install anyway") }
                },
                dismissButton = {
                    TextButton(onClick = {
                        installMismatch = null
                        vm.confirmInstallAnyway(false)
                    }) { Text("Cancel") }
                }
            )
        }
    }
}

@Composable
private fun RowScope.NavItem(
    selected: Boolean,
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    NavigationBarItem(selected = selected, onClick = onClick, icon = { Icon(icon, null) }, label = { Text(label) })
}

@Composable
private fun QrDialog(link: String, code: String, onDismiss: () -> Unit) {
    val view = LocalView.current
    DisposableEffect(view) {
        val window = view.context.findActivity()?.window
        val previous = (window?.attributes?.flags
            ?: 0) and android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON != 0
        window?.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            if (!previous) window?.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }
    val qr by produceState<android.graphics.Bitmap?>(initialValue = null, link) {
        value = kotlinx.coroutines.withContext(Dispatchers.Default) { NetUtils.generateQr(link, 600) }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("Scan to connect") },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(color = androidx.compose.ui.graphics.Color.White, shape = RoundedCornerShape(12.dp)) {
                    Box(Modifier.padding(12.dp).size(230.dp), contentAlignment = Alignment.Center) {
                        if (qr != null) Image(qr!!.asImageBitmap(), "Pairing QR code", Modifier.fillMaxSize())
                        else CircularProgressIndicator()
                    }
                }
                Text(
                    code.chunked(3).joinToString(" "),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "On the other phone open AppSync and tap Scan QR. It fills in the address and pair code for you.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = { Button(onClick = onDismiss) { Text("Done") } },
        properties = DialogProperties(usePlatformDefaultWidth = true)
    )
}

private fun launchShare(context: Context, uris: List<Uri>) {
    runCatching {
        val intent = if (uris.size == 1) {
            Intent(Intent.ACTION_SEND).apply { putExtra(Intent.EXTRA_STREAM, uris.first()) }
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
            }
        }
        intent.type = "application/*"
        intent.clipData = ClipData.newRawUri("apps", uris.first()).also { clip ->
            uris.drop(1).forEach { clip.addItem(ClipData.Item(it)) }
        }
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(Intent.createChooser(intent, "Send apps").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
    }
}

private fun openInstallSettings(context: Context) {
    runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startActivity(
                Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
            )
        }
    }
}
