package com.appsync.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import kotlinx.coroutines.launch
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.ui.platform.LocalContext
import java.text.DateFormat
import java.util.Date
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

private enum class AppSortMode(val label: String) { NAME("Name"), SIZE("Size"), RECENT("Recently updated") }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppsScreen(vm: SyncViewModel) {
    val apps = vm.apps
    var sortMode by remember { mutableStateOf(AppSortMode.NAME) }
    var sortMenu by remember { mutableStateOf(false) }
    var splitOnly by remember { mutableStateOf(false) }
    var outdatedOnly by remember { mutableStateOf(false) }
    var missingOnly by remember { mutableStateOf(false) }
    var infoApp by remember { mutableStateOf<AppItem?>(null) }
    val category = vm.category
    val visibleApps = remember(apps, vm.blacklistedAppPackages) {
        apps.filterNot { it.packageName in vm.blacklistedAppPackages }
    }
    val userCount = remember(visibleApps) { visibleApps.count { !it.isSystemApp } }
    val systemCount = visibleApps.size - userCount

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text("Apps", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
                Text(
                    "${visibleApps.size} installed on this device",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (vm.isScanning) {
                CircularProgressIndicator(Modifier.size(24.dp).padding(2.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(12.dp))
            } else {
                IconButton(onClick = vm::scanApps) { Icon(Icons.Rounded.Refresh, "Rescan apps", tint = MaterialTheme.colorScheme.onSurface) }
            }
        }

        AnimatedVisibility(visible = vm.blacklistedAppPackages.isNotEmpty()) {
            TextButton(
                onClick = vm::restoreBlacklistedApps,
                modifier = Modifier.align(Alignment.End).padding(end = 12.dp)
            ) {
                Icon(Icons.Rounded.Visibility, null, Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Restore hidden apps (${vm.blacklistedAppPackages.size})")
            }
        }

        OutlinedTextField(
            value = vm.query,
            onValueChange = { vm.query = it },
            placeholder = { Text("Search apps") },
            leadingIcon = { Icon(Icons.Rounded.Search, null) },
            trailingIcon = {
                if (vm.query.isNotEmpty()) {
                    IconButton(onClick = { vm.query = "" }) { Icon(Icons.Rounded.Close, "Clear search") }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
        )

        TabRow(
            selectedTabIndex = category.ordinal,
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.primary
        ) {
            AppCategory.entries.forEach { tab ->
                val count = if (tab == AppCategory.USER) userCount else systemCount
                Tab(
                    selected = category == tab,
                    onClick = { vm.category = tab },
                    text = { Text("${tab.label} ($count)", maxLines = 1) }
                )
            }
        }

        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            FilterChip(selected = splitOnly, onClick = { splitOnly = !splitOnly }, label = { Text("Split only") })
            Spacer(Modifier.width(6.dp))
            FilterChip(selected = outdatedOnly, onClick = { outdatedOnly = !outdatedOnly; if (outdatedOnly) missingOnly = false }, label = { Text("Outdated") })
            Spacer(Modifier.width(6.dp))
            FilterChip(selected = missingOnly, onClick = { missingOnly = !missingOnly; if (missingOnly) outdatedOnly = false }, label = { Text("Missing") })
            Spacer(Modifier.width(6.dp))
            Box {
                TextButton(onClick = { sortMenu = true }) { Text(sortMode.label) }
                DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                    AppSortMode.entries.forEach { option ->
                        DropdownMenuItem(text = { Text(option.label) }, onClick = { sortMode = option; sortMenu = false })
                    }
                }
            }
        }

        PullToRefreshBox(
            isRefreshing = vm.isScanning,
            onRefresh = vm::scanApps,
            modifier = Modifier.weight(1f)
        ) {
            AppList(vm, visibleApps, category, sortMode, splitOnly, outdatedOnly, missingOnly, onInfo = { infoApp = it })
        }

        AnimatedVisibility(visible = vm.selected.isNotEmpty()) {
            SelectionBar(vm, category)
        }
    }
    infoApp?.let { app -> AppInfoDialog(app, vm, onDismiss = { infoApp = null }) }
}

private fun groupKey(name: String): String {
    val c = name.trim().firstOrNull() ?: return "#"
    return if (c.isLetter()) c.uppercaseChar().toString() else "#"
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AppList(
    vm: SyncViewModel,
    apps: List<AppItem>,
    category: AppCategory,
    sortMode: AppSortMode,
    splitOnly: Boolean,
    outdatedOnly: Boolean,
    missingOnly: Boolean,
    onInfo: (AppItem) -> Unit
) {
    val query = vm.query
    val selected = vm.selected
    val comparison = vm.comparison
    val visible = remember(apps, query, category, sortMode, splitOnly, outdatedOnly, missingOnly, comparison) {
        SyncViewModel.filterApps(apps, category, query)
            .filter { app -> !splitOnly || app.isSplitApk }
            .filter { app -> !outdatedOnly || comparison?.status?.get(app.packageName) == DiffStatus.OLDER_HERE }
            .filter { app -> !missingOnly || comparison?.status?.get(app.packageName) == DiffStatus.MISSING_THERE }
            .let { list -> when (sortMode) {
                AppSortMode.NAME -> list.sortedBy { it.appName.lowercase(java.util.Locale.ROOT) }
                AppSortMode.SIZE -> list.sortedByDescending { it.sizeBytes }
                AppSortMode.RECENT -> list.sortedByDescending { it.lastUpdateTime }
            } }
    }
    val groups = remember(visible) {
        visible.groupBy { groupKey(it.appName) }
            .toSortedMap(compareBy<String> { if (it == "#") "\uFFFF" else it })
    }

    when {
        vm.isScanning && apps.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        visible.isEmpty() -> EmptyState(
            Icons.Rounded.Search,
            "No apps found",
            if (query.isBlank()) "Nothing to show in this tab." else "Nothing matches \"$query\"."
        )
        else -> {
            val listState = rememberLazyListState()
            val scope = rememberCoroutineScope()
            val letters = groups.keys.toList()
            val letterPositions = remember(groups) {
                buildMap {
                    var position = 0
                    groups.forEach { (letter, group) ->
                        put(letter, position)
                        position += group.size + 1
                    }
                }
            }
            Box(Modifier.fillMaxSize()) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize().padding(end = 20.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    for ((letter, group) in groups) {
                        stickyHeader(key = "h_$letter") {
                            Box(
                                Modifier.fillMaxWidth()
                                    .background(MaterialTheme.colorScheme.background)
                                    .padding(horizontal = 4.dp, vertical = 6.dp)
                            ) {
                                Text(letter, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                            }
                        }
                        items(group, key = { it.packageName }) { app ->
                            Box(Modifier.animateItem()) {
                            AppRow(
                                app = app,
                                selected = app.packageName in selected,
                                status = if (app.isSystemApp) null else comparison?.status?.get(app.packageName),
                                transfer = vm.transferFor(app.packageName),
                                onToggle = { vm.toggleSelected(app.packageName) },
                                onInfo = { onInfo(app) },
                                onInstall = vm::install
                            )
                            }
                        }
                    }
                    item { Spacer(Modifier.height(8.dp)) }
                }
                Column(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .width(28.dp)
                        .fillMaxHeight()
                        .pointerInput(letters) {
                            fun scrollToLetter(y: Float) {
                                if (letters.isEmpty() || size.height <= 0) return
                                val index = ((y / size.height) * letters.size)
                                    .toInt()
                                    .coerceIn(0, letters.lastIndex)
                                val letter = letters[index]
                                scope.launch {
                                    listState.scrollToItem(letterPositions[letter] ?: 0)
                                }
                            }
                            detectDragGestures(
                                onDragStart = { offset -> scrollToLetter(offset.y) },
                                onDrag = { change, _ ->
                                    change.consume()
                                    scrollToLetter(change.position.y)
                                }
                            )
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    letters.forEach { letter ->
                        Text(
                            letter,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clickable {
                                    scope.launch { listState.animateScrollToItem(letterPositions[letter] ?: 0) }
                                }
                                .padding(vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AppRow(
    app: AppItem,
    selected: Boolean,
    status: DiffStatus?,
    transfer: TransferProgress?,
    onToggle: () -> Unit,
    onInfo: () -> Unit,
    onInstall: (String) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (selected) colors.primaryContainer else colors.surfaceVariant,
        contentColor = if (selected) colors.onPrimaryContainer else colors.onSurface,
        border = BorderStroke(1.dp, if (selected) colors.primary else colors.outlineVariant),
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).combinedClickable(onClick = onToggle, onLongClick = onInfo)
    ) {
        Column(Modifier.padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppIcon(app.packageName, app.appName, 44.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(app.appName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        "v${app.versionName} · ${formatSize(app.sizeBytes)}",
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        app.packageName,
                        style = MaterialTheme.typography.labelSmall,
                        color = LocalContentColor.current.copy(alpha = 0.82f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (app.isSplitApk || status != null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 2.dp)) {
                            if (app.isSplitApk) Pill("Split", colors.outlineVariant, colors.onSurface)
                            when (status) {
                                DiffStatus.NEWER_HERE -> Pill("Newer here", colors.secondaryContainer, colors.onSecondaryContainer)
                                DiffStatus.MISSING_THERE -> Pill("Not on other device", colors.primaryContainer, colors.onPrimaryContainer)
                                DiffStatus.OLDER_HERE -> Pill("Older here", colors.tertiaryContainer, colors.onTertiaryContainer)
                                DiffStatus.SAME -> Pill("Same version", colors.outlineVariant, colors.onSurfaceVariant)
                                null -> Unit
                            }
                        }
                    }
                }
                Checkbox(checked = selected, onCheckedChange = { onToggle() })
            }
            if (transfer != null) {
                Spacer(Modifier.height(6.dp))
                InlineTransfer(transfer, Modifier.padding(end = 8.dp), onInstall = onInstall)
            }
        }
    }
}

@Composable
private fun SelectionBar(vm: SyncViewModel, category: AppCategory) {
    Surface(color = MaterialTheme.colorScheme.surfaceVariant, tonalElevation = 3.dp, shadowElevation = 6.dp) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${vm.selected.size} selected", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                TextButton(onClick = { vm.selectAll(category) }) { Text("Select all") }
                IconButton(onClick = vm::clearSelection) { Icon(Icons.Rounded.Close, "Clear selection") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(onClick = vm::sendSelected, modifier = Modifier.weight(1.2f), contentPadding = PaddingValues(horizontal = 8.dp)) {
                    Icon(Icons.Rounded.Upload, null, Modifier.size(18.dp)); Spacer(Modifier.width(4.dp)); Text("Send")
                }
                OutlinedButton(onClick = vm::saveSelected, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 8.dp)) {
                    Icon(Icons.Rounded.Save, null, Modifier.size(18.dp)); Spacer(Modifier.width(4.dp)); Text("Save")
                }
                OutlinedButton(onClick = vm::shareSelected, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 6.dp)) {
                    Icon(Icons.Rounded.Share, null, Modifier.size(18.dp)); Spacer(Modifier.width(3.dp)); Text("Share")
                }
                OutlinedButton(onClick = vm::blacklistSelected, modifier = Modifier.weight(1.1f), contentPadding = PaddingValues(horizontal = 4.dp)) {
                    Icon(Icons.Rounded.VisibilityOff, null, Modifier.size(18.dp)); Spacer(Modifier.width(3.dp)); Text("Blacklist")
                }
            }
        }
    }
}



@Composable
private fun AppInfoDialog(app: AppItem, vm: SyncViewModel, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val updated = if (app.lastUpdateTime > 0L) DateFormat.getDateTimeInstance().format(Date(app.lastUpdateTime)) else "Unknown"
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(app.appName, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(app.packageName, style = MaterialTheme.typography.bodySmall)
                Text("Version: ${app.versionName} (${app.versionCode})")
                Text("Updated: $updated")
                Text("APK parts: ${if (app.isSplitApk) app.splitSourceDirs.size + 1 else 1}")
                Text("Size: ${formatSize(app.sizeBytes)}")
                Text("SHA-256 signer: ${app.signature.ifBlank { "Not available" }}", style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Column(horizontalAlignment = Alignment.End) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(onClick = { vm.saveToFolder(listOf(app)); onDismiss() }) { Text("Save") }
                    TextButton(onClick = { vm.share(listOf(app)); onDismiss() }) { Text("Share") }
                    TextButton(onClick = { vm.toggleAppBlacklist(app.packageName); onDismiss() }) { Text("Blacklist") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(onClick = {
                        runCatching { context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${app.packageName}"))) }
                        onDismiss()
                    }) { Text("App info") }
                    TextButton(onClick = onDismiss) { Text("Close") }
                }
            }
        }
    )
}
