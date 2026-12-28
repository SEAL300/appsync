package com.appsync.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.appsync.app.SyncViewModel
import com.appsync.app.model.*
import com.appsync.app.util.formatSize

@Composable
fun UpdatesScreen(vm: SyncViewModel, onGoHome: () -> Unit) {
    val cmp = vm.visibleComparison
    val tab = vm.updatesTab
    val selected = vm.updatesSelected
    val q = vm.updatesQuery

    Column(Modifier.fillMaxSize()) {
        UpdatesHeader(vm, cmp)

        if (cmp == null) {
            val connecting = vm.peerState is PeerState.Connecting
            EmptyState(
                icon = Icons.Rounded.SyncAlt,
                title = if (connecting) "Connecting…" else "No device connected",
                body = "Connect to another phone from Home to see which apps are newer, missing or outdated.",
                actionLabel = if (connecting) null else "Go to Home",
                onAction = if (connecting) null else onGoHome,
                modifier = Modifier.weight(1f)
            )
            return@Column
        }

        fun <T> List<T>.matching(name: (T) -> String, packageName: (T) -> String): List<T> =
            if (q.isBlank()) this else filter {
                name(it).contains(q, ignoreCase = true) || packageName(it).contains(q, ignoreCase = true)
            }

        val newerHere = remember(cmp.newerHere, q) {
            cmp.newerHere.matching({ it.appName }, { it.packageName })
        }
        val newerThere = remember(cmp.newerThere, q) {
            cmp.newerThere.matching({ it.appName }, { it.packageName })
        }
        val missingThere = remember(cmp.missingThere, q) {
            cmp.missingThere.matching({ it.appName }, { it.packageName })
        }
        val missingHere = remember(cmp.missingHere, q) {
            cmp.missingHere.matching({ it.appName }, { it.packageName })
        }
        val localMap = remember(vm.apps) { vm.apps.associateBy { it.packageName } }

        // everything that is listed in the current tab (used by "Select all")
        val visiblePackages: List<String> = remember(tab, newerHere, newerThere, missingThere, missingHere) {
            when (tab) {
                UpdatesTab.SEND -> newerHere.map { it.packageName }
                UpdatesTab.RECEIVE -> newerThere.map { it.packageName }
                UpdatesTab.MISSING -> missingThere.map { it.packageName } + missingHere.map { it.packageName }
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (visiblePackages.isEmpty()) {
                item(key = "empty") {
                    EmptyState(
                        Icons.Rounded.DoneAll,
                        if (q.isBlank()) "Nothing here" else "No matches",
                        when (tab) {
                            UpdatesTab.SEND -> "No app on this device is newer than on the other device."
                            UpdatesTab.RECEIVE -> "The other device has no newer versions of your apps."
                            UpdatesTab.MISSING -> "Both devices have the same apps."
                        }
                    )
                }
            }
            when (tab) {
                UpdatesTab.SEND ->
                    localSection("nh", "Newer to send", newerHere, vm, selected, cmp) { cmp.remoteByPackage[it.packageName]?.versionName }
                UpdatesTab.RECEIVE ->
                    remoteSection("nt", "Newer to receive", newerThere, vm, selected, cmp) { localMap[it.packageName]?.versionName }
                UpdatesTab.MISSING -> {
                    localSection("mt", "Not on the other device", missingThere, vm, selected, cmp) { null }
                    remoteSection("mh", "Not in this device", missingHere, vm, selected, cmp) { null }
                }
            }
        }

        AnimatedVisibility(visible = selected.isNotEmpty()) {
            UpdatesSelectionBar(vm, cmp, visiblePackages)
        }
        UpdatesBottomPanel(vm, cmp)
    }
}

// ------------------------------------------------------------------ header + filters

@Composable
private fun UpdatesHeader(vm: SyncViewModel, cmp: Comparison?) {
    var menuOpen by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text("Updates", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
            Text(
                if (cmp != null) "Compared with ${cmp.peerName}" else "Not connected",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (cmp != null) {
            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Text("👁️", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(2.dp))
                }
                DropdownMenu(
                    expanded = menuOpen,
                    onDismissRequest = { menuOpen = false },
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 3.dp
                ) {
                    DropdownMenuItem(
                        text = { Text("Hide apps with a different signature", color = MaterialTheme.colorScheme.onSurface) },
                        leadingIcon = {
                            Checkbox(
                                checked = vm.hideDifferentSignature,
                                onCheckedChange = null,
                                colors = CheckboxDefaults.colors(
                                    checkedColor = MaterialTheme.colorScheme.primary,
                                    uncheckedColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    checkmarkColor = MaterialTheme.colorScheme.onPrimary
                                )
                            )
                        },
                        onClick = { vm.changeHideDifferentSignature(!vm.hideDifferentSignature) }
                    )
                    DropdownMenuItem(
                        text = { Text("Hide system apps", color = MaterialTheme.colorScheme.onSurface) },
                        leadingIcon = {
                            Checkbox(
                                checked = vm.hideSystemInUpdates,
                                onCheckedChange = null,
                                colors = CheckboxDefaults.colors(
                                    checkedColor = MaterialTheme.colorScheme.primary,
                                    uncheckedColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    checkmarkColor = MaterialTheme.colorScheme.onPrimary
                                )
                            )
                        },
                        onClick = { vm.changeHideSystemInUpdates(!vm.hideSystemInUpdates) }
                    )
                    if (vm.hiddenUpdatePackages.isNotEmpty()) {
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text("Hidden apps (${vm.hiddenUpdatePackages.size})") },
                            onClick = { menuOpen = false },
                            enabled = false
                        )
                        vm.hiddenUpdatePackages.sorted().forEach { pkg ->
                            val appName = vm.apps.firstOrNull { it.packageName == pkg }?.appName
                                ?: cmp.remoteByPackage[pkg]?.appName ?: pkg
                            DropdownMenuItem(
                                text = { Text("Show $appName", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                leadingIcon = { Icon(Icons.Rounded.Visibility, null) },
                                onClick = { vm.unhideUpdatePackage(pkg) }
                            )
                        }
                    }
                }
            }
            IconButton(onClick = vm::refreshComparison) { Icon(Icons.Rounded.Refresh, "Refresh comparison") }
        }
    }
}

// ------------------------------------------------------------------ bottom: search + tabs

@Composable
private fun UpdatesBottomPanel(vm: SyncViewModel, cmp: Comparison) {
    Surface(color = MaterialTheme.colorScheme.background) {
        Column {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            OutlinedTextField(
                value = vm.updatesQuery,
                onValueChange = { vm.updatesQuery = it },
                placeholder = { Text("Search updates") },
                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                trailingIcon = {
                    if (vm.updatesQuery.isNotEmpty()) {
                        IconButton(onClick = { vm.updatesQuery = "" }) { Icon(Icons.Rounded.Close, "Clear search") }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
            )
            TabRow(
                selectedTabIndex = vm.updatesTab.ordinal,
                containerColor = Color.Transparent,
                contentColor = MaterialTheme.colorScheme.primary
            ) {
                UpdatesTab.entries.forEach { t ->
                    val count = when (t) {
                        UpdatesTab.SEND -> cmp.newerHere.size
                        UpdatesTab.RECEIVE -> cmp.newerThere.size
                        UpdatesTab.MISSING -> cmp.missingHere.size + cmp.missingThere.size
                    }
                    Tab(
                        selected = vm.updatesTab == t,
                        onClick = { vm.updatesTab = t },
                        text = { Text("${t.label} ($count)", maxLines = 1) }
                    )
                }
            }
        }
    }
}

// ------------------------------------------------------------------ selection bar

@Composable
private fun UpdatesSelectionBar(vm: SyncViewModel, cmp: Comparison, visiblePackages: List<String>) {
    val selected = vm.updatesSelected
    val toSend = (cmp.newerHere + cmp.missingThere).filter { it.packageName in selected }
    val toReceive = (cmp.newerThere + cmp.missingHere).filter { it.packageName in selected }

    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        tonalElevation = 3.dp,
        shadowElevation = 6.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${selected.size} selected", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                TextButton(onClick = { vm.selectUpdates(visiblePackages) }) { Text("Select all") }
                IconButton(onClick = vm::clearUpdatesSelection) { Icon(Icons.Rounded.Close, "Clear selection") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                if (toSend.isNotEmpty()) {
                    Button(
                        onClick = { vm.sendToPeer(toSend); vm.clearUpdatesSelection() },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) { Icon(Icons.Rounded.Upload, null, Modifier.size(18.dp)); Spacer(Modifier.width(4.dp)); Text("Send (${toSend.size})") }
                    OutlinedButton(
                        onClick = { vm.saveToFolder(toSend); vm.clearUpdatesSelection() },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) { Icon(Icons.Rounded.Save, null, Modifier.size(18.dp)); Spacer(Modifier.width(4.dp)); Text("Save") }
                }
                if (toReceive.isNotEmpty()) {
                    Button(
                        onClick = { vm.receiveFromPeer(toReceive); vm.clearUpdatesSelection() },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) { Icon(Icons.Rounded.Download, null, Modifier.size(18.dp)); Spacer(Modifier.width(4.dp)); Text("Receive (${toReceive.size})") }
                    OutlinedButton(
                        onClick = { vm.receiveFromPeer(toReceive, installAfter = true); vm.clearUpdatesSelection() },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) { Text("& install") }
                }
            }
        }
    }
}

// ------------------------------------------------------------------ list sections

/** Apps from THIS device (to send/save). User apps first, then a "System apps" group. */
private fun LazyListScope.localSection(
    key: String,
    title: String,
    list: List<AppItem>,
    vm: SyncViewModel,
    selected: Set<String>,
    cmp: Comparison,
    theirVersion: (AppItem) -> String?
) {
    if (list.isEmpty()) return
    val user = list.filter { !it.isSystemApp }
    val system = list.filter { it.isSystemApp }
    item(key = "hdr_$key") {
        SectionHeader(title, list.size) {
            if (user.isNotEmpty()) {
                TextButton(onClick = { vm.saveToFolder(user) }) { Text("Save (${user.size})") }
                Button(onClick = { vm.sendToPeer(user) }) { Text("Send all (${user.size})") }
            }
        }
    }
    items(user, key = { "${key}_u_${it.packageName}" }) { app ->
        LocalRow(vm, app, app.packageName in selected, theirVersion(app), app.packageName in cmp.signatureMismatch)
    }
    if (system.isNotEmpty()) {
        item(key = "sys_$key") { GroupLabel("System apps (${system.size})") }
        items(system, key = { "${key}_s_${it.packageName}" }) { app ->
            LocalRow(vm, app, app.packageName in selected, theirVersion(app), app.packageName in cmp.signatureMismatch)
        }
    }
}

/** Apps on the OTHER device (to receive). */
private fun LazyListScope.remoteSection(
    key: String,
    title: String,
    list: List<RemoteAppInfo>,
    vm: SyncViewModel,
    selected: Set<String>,
    cmp: Comparison,
    myVersion: (RemoteAppInfo) -> String?
) {
    if (list.isEmpty()) return
    val user = list.filter { !it.isSystemApp }
    val system = list.filter { it.isSystemApp }
    item(key = "hdr_$key") {
        SectionHeader(title, list.size) {
            if (user.isNotEmpty()) {
                TextButton(onClick = { vm.receiveFromPeer(user) }) { Text("Receive (${user.size})") }
                Button(onClick = { vm.receiveFromPeer(user, installAfter = true) }) { Text("Receive & install") }
            }
        }
    }
    items(user, key = { "${key}_u_${it.packageName}" }) { r ->
        RemoteRow(vm, r, r.packageName in selected, myVersion(r), r.packageName in cmp.signatureMismatch)
    }
    if (system.isNotEmpty()) {
        item(key = "sys_$key") { GroupLabel("System apps (${system.size})") }
        items(system, key = { "${key}_s_${it.packageName}" }) { r ->
            RemoteRow(vm, r, r.packageName in selected, myVersion(r), r.packageName in cmp.signatureMismatch)
        }
    }
}

private const val SIGNATURE_WARNING = "Different signature: it can't be installed over the existing app"

@Composable
private fun LocalRow(vm: SyncViewModel, app: AppItem, selected: Boolean, theirVersion: String?, badSignature: Boolean) {
    val sub = if (theirVersion != null) "v$theirVersion → v${app.versionName}" else "v${app.versionName}"
    val awaitingInstall = app.packageName in vm.sentAwaitingInstall
    UpdateRow(
        app.packageName, app.appName,
        "$sub · ${formatSize(app.sizeBytes)}" + if (awaitingInstall) " · Sent — awaiting install" else "",
        vm.transferFor(app.packageName),
        selected, if (badSignature) SIGNATURE_WARNING else null,
        onToggle = { vm.toggleUpdateSelected(app.packageName) },
        onHide = { vm.hideUpdatePackage(app.packageName) },
        onInstall = vm::install
    )
}

@Composable
private fun RemoteRow(vm: SyncViewModel, r: RemoteAppInfo, selected: Boolean, myVersion: String?, badSignature: Boolean) {
    val sub = if (myVersion != null) "v$myVersion → v${r.versionName}" else "v${r.versionName}"
    UpdateRow(
        r.packageName, r.appName, "$sub · ${formatSize(r.sizeBytes)}", vm.transferFor(r.packageName),
        selected, if (badSignature) SIGNATURE_WARNING else null,
        onToggle = { vm.toggleUpdateSelected(r.packageName) },
        onHide = { vm.hideUpdatePackage(r.packageName) },
        onInstall = vm::install
    )
}

@Composable
private fun GroupLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 12.dp, bottom = 2.dp)
    )
}

@Composable
private fun SectionHeader(title: String, count: Int, actions: @Composable RowScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 2.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Pill("$count", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, content = actions)
    }
}

@Composable
private fun UpdateRow(
    packageName: String,
    name: String,
    subtitle: String,
    transfer: TransferProgress?,
    selected: Boolean,
    warning: String?,
    onToggle: () -> Unit,
    onHide: () -> Unit,
    onInstall: (String) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    var menuExpanded by remember(packageName) { mutableStateOf(false) }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (selected) colors.primaryContainer else colors.surfaceVariant,
        contentColor = if (selected) colors.onPrimaryContainer else colors.onSurface,
        border = BorderStroke(1.dp, if (selected) colors.primary else colors.outlineVariant),
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(onClick = onToggle)
    ) {
        Column(Modifier.padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppIcon(packageName, name, 40.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = LocalContentColor.current.copy(alpha = 0.7f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (warning != null) {
                        Text(warning, style = MaterialTheme.typography.labelSmall, color = colors.error, maxLines = 2)
                    }
                }
                Checkbox(checked = selected, onCheckedChange = { onToggle() })
                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(Icons.Rounded.MoreVert, contentDescription = "App update options")
                    }
                    DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                        DropdownMenuItem(
                            text = { Text("Hide this app's updates") },
                            leadingIcon = { Icon(Icons.Rounded.VisibilityOff, null) },
                            onClick = {
                                menuExpanded = false
                                onHide()
                            }
                        )
                    }
                }
            }
            if (transfer != null) {
                Spacer(Modifier.height(4.dp))
                InlineTransfer(transfer, Modifier.padding(end = 8.dp), onInstall = onInstall)
            }
        }
    }
}
