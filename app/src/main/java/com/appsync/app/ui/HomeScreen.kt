package com.appsync.app.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.graphics.Bitmap
import android.content.Context

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.appsync.app.R
import com.appsync.app.SyncViewModel
import com.appsync.app.ads.AdBanner
import com.appsync.app.model.PeerState
import com.appsync.app.net.NetUtils
import com.appsync.app.model.SyncConfig
import com.appsync.app.model.TransferProgress
import com.appsync.app.model.TransferState
import com.appsync.app.util.formatSize
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun HomeScreen(
    vm: SyncViewModel,
    onScanQr: () -> Unit,
    onOpenUpdates: () -> Unit
) {
    Column(Modifier.fillMaxSize()) {
        HomeList(vm, onScanQr, onOpenUpdates, Modifier.weight(1f))
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(onClick = vm::closeApp) {
                Icon(Icons.Rounded.PowerSettingsNew, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Close app")
            }
            FilledTonalIconButton(
                onClick = vm::shareThisApp,
                modifier = Modifier.size(48.dp),
                shape = CircleShape
            ) {
                Icon(Icons.Rounded.Share, contentDescription = "Share AppSync")
            }
        }
        AdBanner(Modifier.padding(vertical = 6.dp))
    }
}

@Composable
private fun HomeList(
    vm: SyncViewModel,
    onScanQr: () -> Unit,
    onOpenUpdates: () -> Unit,
    modifier: Modifier
) {
    val transfers by vm.transferList.collectAsState()
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "header") { HomeHeader(vm) }
        item(key = "summary") {
            TransferSummary(
                transfers = transfers,
                closeWhenDone = vm.closeWhenDone,
                onCancel = vm::cancelTransfers,
                onClear = vm::clearFinished,
                onPauseAll = vm::pauseAll,
                onResumeAll = vm::resumeAll,
                onToggleClose = vm::toggleCloseWhenDone
            )
        }
        items(transfers, key = { it.id }) { t ->
            TransferRow(
                t,
                onInstall = vm::install,
                onPause = vm::pauseTransfer,
                onResume = vm::resumeTransfer,
                onCancel = vm::cancelTransfer,
                onRetry = vm::retryTransfer,
                canRetry = vm::canRetry
            )
        }
        item(key = "share") { ShareCard(vm, onScanQr, onOpenUpdates) }
        if (vm.receivedFiles.isNotEmpty()) {
            item(key = "received") { ReceivedCard(vm) }
        }
    }
}

@Composable
private fun HomeHeader(vm: SyncViewModel) {
    val net = vm.localNet
    Row(verticalAlignment = Alignment.CenterVertically) {
        Image(painterResource(R.drawable.ic_appsync_mark), contentDescription = null, modifier = Modifier.size(40.dp))
        Spacer(Modifier.width(12.dp))
        Column {
            Text("AppSync", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
            val networkLabel = when {
                net == null -> null
                net.interfaceName.startsWith("wlan") -> "Wi-Fi"
                net.interfaceName.startsWith("ap") || net.interfaceName.startsWith("softap") || net.interfaceName.startsWith("swlan") -> "Hotspot"
                net.interfaceName.startsWith("p2p") -> "Wi-Fi Direct"
                net.interfaceName.startsWith("eth") -> "Ethernet"
                else -> "Local network"
            }
            Text(
                if (net != null) "${networkLabel ?: "Local network"} · ${net.ip}" else "No network. Turn on Wi-Fi or hotspot.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ShareThisAppCard(onShare: () -> Unit) {
    SyncCard {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                Icons.Rounded.Share,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp)
            )
            Column(Modifier.weight(1f)) {
                Text(
                    "Share AppSync",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    "Send this app using Quick Share, Bluetooth, or another sharing app.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Button(onClick = onShare) {
                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Share")
            }
        }
    }
}

@Composable
private fun TransferSummary(
    transfers: List<TransferProgress>,
    closeWhenDone: Boolean,
    onCancel: () -> Unit,
    onClear: () -> Unit,
    onPauseAll: () -> Unit,
    onResumeAll: () -> Unit,
    onToggleClose: () -> Unit
) {
    val counted = transfers.filter { it.state != TransferState.FAILED }
    val total = counted.sumOf { it.totalBytes }
    val done = counted.sumOf { if (it.state == TransferState.DONE) it.totalBytes else it.bytesDone.coerceAtMost(it.totalBytes) }
    val allDone = counted.isNotEmpty() && counted.all { it.state == TransferState.DONE }
    val overall = when {
        allDone -> 100
        total <= 0L -> 0
        else -> ((done * 100L) / total).toInt().coerceIn(0, 99)
    }
    val animated by animateFloatAsState(overall / 100f, label = "overall")
    val hasActive = transfers.any { it.isActive }

    SyncCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Transfers", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            when {
                hasActive -> {
                    if (transfers.any { it.state == TransferState.RUNNING }) {
                        TextButton(onClick = onPauseAll) { Text("Pause all") }
                    } else if (transfers.any { it.state == TransferState.PAUSED }) {
                        TextButton(onClick = onResumeAll) { Text("Resume all") }
                    }
                    TextButton(onClick = onCancel) { Text("Cancel all") }
                }
                transfers.isNotEmpty() -> TextButton(onClick = onClear) { Text("Clear") }
                else -> Unit
            }
        }
        if (transfers.isEmpty()) {
            Text(
                "Progress shows up here 😉",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        } else {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    "$overall%",
                    fontSize = 40.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (allDone) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.weight(1f))
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        "${counted.count { it.state == TransferState.DONE }} of ${counted.size} apps",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Text(
                        "${formatSize(done)} / ${formatSize(total)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            LinearProgressIndicator(
                progress = { animated },
                modifier = Modifier.fillMaxWidth().height(10.dp).clip(CircleShape)
            )
            FilterChip(
                selected = closeWhenDone,
                onClick = onToggleClose,
                label = { Text(if (closeWhenDone) "Close after complete: On" else "Close after complete: Off") },
                leadingIcon = { Icon(Icons.Rounded.PowerSettingsNew, null, Modifier.size(18.dp)) }
            )
            val failed = transfers.count { it.state == TransferState.FAILED }
            if (failed > 0) {
                Text("$failed failed", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun ShareCard(vm: SyncViewModel, onScanQr: () -> Unit, onOpenUpdates: () -> Unit) {
    val context = LocalContext.current
    val pairLink = vm.pairLink
    val qrBitmap by produceState<Bitmap?>(initialValue = null, pairLink, vm.serverRunning) {
        value = if (vm.serverRunning && pairLink != null) {
            withContext(Dispatchers.Default) { NetUtils.generateQr(pairLink, 360) }
        } else null
    }
    SyncCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.WifiTethering, null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Share this device", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    "Lets the other phone compare and pull your apps",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(checked = vm.serverRunning, onCheckedChange = { vm.toggleServer() })
        }
        OutlinedButton(
            onClick = vm::toggleAutoSyncOnConnect,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(
                if (vm.autoSyncOnConnect) Icons.Rounded.Sync else Icons.Rounded.SyncAlt,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(if (vm.autoSyncOnConnect) "Auto sync enabled" else "Sync updated apps")
        }
        if (vm.autoSyncOnConnect) {
            Text(
                "Sharing is enabled. Updated apps will sync automatically when you connect to another device.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (vm.serverRunning) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Pair code",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { copyText(context, vm.pairCode) },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(Icons.Rounded.ContentCopy, "Copy pair code", Modifier.size(19.dp))
                        }
                    }
                    Text(
                        vm.pairCode.chunked(3).joinToString(" "),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.5.sp,
                        maxLines = 1
                    )
                    val address = vm.localNet?.let { "${it.ip}:${SyncConfig.PORT}" }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            address ?: "Waiting for network…",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (address != null) {
                            IconButton(
                                onClick = { copyText(context, address) },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(Icons.Rounded.ContentCopy, "Copy IP address", Modifier.size(17.dp))
                            }
                        }
                    }
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.White,
                    contentColor = Color.Black,
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Box(
                        modifier = Modifier.size(116.dp).padding(6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (qrBitmap != null) {
                            Image(
                                bitmap = qrBitmap!!.asImageBitmap(),
                                contentDescription = "Pairing QR code",
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                strokeWidth = 2.dp
                            )
                        }
                    }
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Text("Connect to another device", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        ConnectCard(vm, onScanQr, onOpenUpdates)
    }
}

@Composable
private fun ConnectCard(vm: SyncViewModel, onScanQr: () -> Unit, onOpenUpdates: () -> Unit) {
    val state = vm.peerState
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (state !is PeerState.Connected) {
            OutlinedTextField(
                value = vm.peerInput,
                onValueChange = { vm.peerInput = it },
                label = { Text("Other device address") },
                placeholder = { Text("192.168.43.1") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = vm.peerCodeInput,
                onValueChange = { vm.peerCodeInput = it.filter(Char::isLetterOrDigit).take(8) },
                label = { Text("Pair code") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                FilledTonalButton(onClick = onScanQr, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.QrCodeScanner, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Scan QR")
                }
                OutlinedButton(onClick = vm::discover, enabled = !vm.isDiscovering, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.Search, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (vm.isDiscovering) "Searching…" else "Find nearby")
                }
            }
            Button(
                onClick = vm::connect,
                enabled = state !is PeerState.Connecting,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (state is PeerState.Connecting) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                    Spacer(Modifier.width(8.dp))
                    Text("Connecting…")
                } else {
                    Text("Connect")
                }
            }

        }

        when (state) {
            is PeerState.Failed -> Text(state.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            is PeerState.Connected -> {
                val cmp = vm.visibleComparison
                Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.secondaryContainer, contentColor = MaterialTheme.colorScheme.onSecondaryContainer) {
                    Column(Modifier.padding(12.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.CheckCircle, null, Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "Connected to ${state.deviceName}",
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            "${state.appCount} apps there" +
                                (cmp?.let { " · ${it.sendCount} to send · ${it.receiveCount} to receive" } ?: ""),
                            style = MaterialTheme.typography.bodySmall
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Button(onClick = onOpenUpdates) { Text("View updates") }
                            TextButton(onClick = vm::refreshComparison) { Text("Refresh") }
                            TextButton(onClick = vm::disconnect) { Text("Disconnect") }
                        }
                        Button(
                            onClick = vm::startConnectAndSync,
                            enabled = vm.serverRunning && !vm.isConnectAndSyncRunning,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (vm.isConnectAndSyncRunning) {
                                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                                Spacer(Modifier.width(8.dp))
                                Text("Preparing sync…")
                            } else {
                                Icon(Icons.Rounded.Sync, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Connect and Sync")
                            }
                        }
                        if (!vm.serverRunning) {
                            Text(
                                "Turn on Share this device on both phones to enable two-way sync.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            else -> Text(vm.statusText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ReceivedCard(vm: SyncViewModel) {
    var showAll by remember { mutableStateOf(false) }
    val visibleFiles = if (showAll) vm.receivedFiles else vm.receivedFiles.take(30)
    SyncCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Received files (${vm.receivedFiles.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = vm::clearAllReceived, contentPadding = PaddingValues(horizontal = 8.dp)) { Text("Clear") }
            OutlinedButton(onClick = vm::saveAllReceived, contentPadding = PaddingValues(horizontal = 12.dp)) { Text("Save all") }
            Button(onClick = vm::installAll, contentPadding = PaddingValues(horizontal = 12.dp)) { Text("Install all") }
        }
        visibleFiles.forEach { file -> ReceivedRow(file, vm) }
        if (vm.receivedFiles.size > 30) {
            TextButton(onClick = { showAll = !showAll }, modifier = Modifier.align(Alignment.End)) {
                Text(if (showAll) "Show fewer" else "Show all ${vm.receivedFiles.size} files")
            }
        }
    }
}

@Composable
private fun ReceivedRow(file: File, vm: SyncViewModel) {
    val metadata = vm.receivedMetadata[file.absolutePath]
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (metadata?.icon != null) {
            Image(metadata.icon.asImageBitmap(), contentDescription = metadata.displayName, modifier = Modifier.size(40.dp))
        } else {
            Icon(Icons.Rounded.Android, contentDescription = null, modifier = Modifier.size(40.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(metadata?.displayName ?: file.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val detail = metadata?.let { "${it.packageName} · v${it.versionName} · ${formatSize(file.length())}" }
                ?: if (file.name.endsWith(".zip")) "${formatSize(file.length())} · split app (ZIP)" else formatSize(file.length())
            Text(detail, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        IconButton(onClick = { vm.install(file.absolutePath) }) { Icon(Icons.Rounded.InstallMobile, "Install") }
        IconButton(onClick = { vm.shareReceived(file) }) { Icon(Icons.Rounded.Share, "Share") }
        IconButton(onClick = { vm.saveReceived(listOf(file)) }) { Icon(Icons.Rounded.Save, "Save to folder") }
        IconButton(onClick = { vm.deleteReceived(file) }) { Icon(Icons.Rounded.Delete, "Delete") }
    }
}

private fun copyText(context: Context, value: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText("AppSync", value))
}
