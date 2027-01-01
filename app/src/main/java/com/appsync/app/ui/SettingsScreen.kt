package com.appsync.app.ui

import kotlin.math.sin

import kotlin.math.min

import kotlin.math.cos

import kotlin.math.atan2

import kotlin.math.PI

import java.util.Locale

import androidx.compose.ui.unit.IntSize

import androidx.compose.ui.input.pointer.pointerInput

import androidx.compose.ui.graphics.toArgb

import androidx.compose.ui.graphics.asImageBitmap

import androidx.compose.ui.geometry.Offset

import androidx.compose.ui.draw.clip

import androidx.compose.foundation.gestures.detectTapGestures

import androidx.compose.foundation.gestures.detectDragGestures

import androidx.compose.foundation.Canvas

import android.graphics.Color as AndroidColor

import android.graphics.Bitmap

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.appsync.app.BuildConfig
import com.appsync.app.SyncViewModel
import com.appsync.app.ads.AdBanner
import com.appsync.app.ads.AdsManager
import com.appsync.app.util.findActivity
import com.appsync.app.model.AppThemeMode
import com.appsync.app.model.ConnectionMode
import com.appsync.app.net.NetUtils
import com.appsync.app.shizuku.ShizukuState
import com.appsync.app.util.formatSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val GITHUB_URL = "https://github.com/SEAL300/appsync"
private const val PRIVACY_URL = "https://seal300.github.io/appsync/privacy-policy.html"
private const val WEBSITE_URL = "https://seal300.github.io/appsync/"
private const val PAYPAL_SUPPORT_URL = "https://www.paypal.com/ncp/payment/9X58FB7C9ZPTW"
private const val BITCOIN_SUPPORT_ADDRESS = "bc1qydw7v2k44rdhx9729ledhjtku2ygv0pdsukaq33ha8jvd052fplqm5zmq3"

@Composable
fun SettingsScreen(vm: SyncViewModel, actions: PermissionActions) {
    Column(Modifier.fillMaxSize()) {
        SettingsList(vm, actions, Modifier.weight(1f))
        AdBanner(Modifier.padding(vertical = 6.dp))
    }
}

@Composable
private fun SettingsList(vm: SyncViewModel, actions: PermissionActions, modifier: Modifier) {
    val context = LocalContext.current
    val storageRevision = vm.storageRevision
    val version = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "?"
    }
    val folderUri = vm.folderUri
    val folderName by produceState<String?>(initialValue = null, folderUri) {
        value = folderUri?.let { uri ->
            withContext(Dispatchers.IO) {
                runCatching { DocumentFile.fromTreeUri(context, Uri.parse(uri))?.name }.getOrNull()
            }
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { Text("Settings", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground) }

        item {
            SettingsSection("appearance", Icons.Rounded.Palette, "Appearance") {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AppThemeMode.entries.filter { it == AppThemeMode.OLED || it == AppThemeMode.DARK || it == AppThemeMode.LIGHT || it == AppThemeMode.SYSTEM }.forEach { mode ->
                        FilterChip(selected = vm.themeMode == mode, onClick = { vm.setTheme(mode) }, label = { Text(mode.label) })
                    }
                }
                Text("UI style", style = MaterialTheme.typography.labelLarge)
                Text("Component appearance, depth and motion", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    com.appsync.app.model.AppUiStyle.entries.chunked(2).forEach { styles ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            styles.forEach { style ->
                                FilterChip(
                                    selected = vm.uiStyle == style,
                                    onClick = { vm.updateUiStyle(style) },
                                    label = { Text(style.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (styles.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
                Text("Accent color", style = MaterialTheme.typography.labelLarge)
                val accents = listOf(
                    "cyan" to Color(0xFF55C9EA),
                    "purple" to Color(0xFFB56AE8),
                    "green" to Color(0xFF63C58B),
                    "orange" to Color(0xFFFFA45B),
                    "pink" to Color(0xFFF27DB5)
                )
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    accents.forEach { (key, swatch) ->
                        val selected = vm.accentColor == key
                        Surface(
                            onClick = { vm.changeAccentColor(key) },
                            shape = CircleShape,
                            color = swatch,
                            border = BorderStroke(
                                if (selected) 3.dp else 1.dp,
                                if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                            ),
                            modifier = Modifier.size(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (selected) {
                                    Icon(
                                        Icons.Rounded.Check,
                                        contentDescription = "$key selected",
                                        tint = Color.Black,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
                Text("Custom accent", style = MaterialTheme.typography.labelLarge)
                AccentColorPicker(
                    accentPreference = vm.accentColor,
                    onColorChange = { vm.changeAccentColor(it.toAccentHex()) }
                )
            }
        }

        item {
            SettingsSection("installing", Icons.Rounded.InstallMobile, "Install options") {
                SwitchRow(
                    "Install automatically",
                    "Install apps as soon as they arrive from the other device",
                    vm.autoInstall,
                    vm::changeAutoInstall
                )
                SwitchRow(
                    "Keep a copy in my save folder",
                    "Save every received app to your save folder, then install it",
                    vm.autoSaveReceived,
                    vm::changeAutoSaveReceived
                )
                SwitchRow(
                    "Delete files after install",
                    "Remove the APK/ZIP once the app installed successfully. Turn off to keep a copy.",
                    vm.deleteAfterInstall,
                    vm::changeDeleteAfterInstall
                )
            }
        }

        if (BuildConfig.SHIZUKU_ENABLED) item {
            SettingsSection("shizuku", Icons.Rounded.Bolt, "Shizuku (silent install)") {
                val (statusText, buttonText) = when (vm.shizukuState) {
                    ShizukuState.NOT_INSTALLED -> "Shizuku isn't installed on this phone." to "Get Shizuku"
                    ShizukuState.NOT_RUNNING -> "Shizuku is installed but not running." to "Open Shizuku"
                    ShizukuState.NEEDS_PERMISSION -> "Shizuku is running. AppSync needs your permission." to "Allow Shizuku"
                    ShizukuState.READY -> "Shizuku is ready. Apps install without any dialog." to "Shizuku is ready"
                }
                Text(statusText, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedButton(
                    onClick = vm::enableShizuku,
                    enabled = vm.shizukuState != ShizukuState.READY,
                    modifier = Modifier.fillMaxWidth()
                ) { Text(buttonText) }
                SwitchRow(
                    "Install silently with Shizuku",
                    "Skip the Android install dialog. The first time, Shizuku asks you to allow AppSync.",
                    vm.shizukuInstall,
                    vm::changeShizukuInstall
                )
                SwitchRow(
                    "Show as installed by Google Play",
                    "Sets Google Play as the installer attribution for Shizuku installs. This does not install through Play Store or grant Play licensing, ownership, or Integrity status.",
                    vm.showAsPlayStore,
                    vm::changeShowAsPlayStore
                )
            }
        }

        item {
            SettingsSection("save_folder", Icons.Rounded.Folder, "Save folder") {
                Text(
                    folderName ?: "Not set",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                OutlinedButton(onClick = actions.pickFolder, modifier = Modifier.fillMaxWidth()) {
                    Text(if (folderName == null) "Choose folder" else "Change folder")
                }
                Spacer(Modifier.height(4.dp))
                Text("Storage", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text("Received files: ${formatSize(vm.receivedStorageBytes)}", style = MaterialTheme.typography.bodyMedium)
                Text("Temporary share cache: ${formatSize(vm.sharedStorageBytes)}", style = MaterialTheme.typography.bodyMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = vm::clearAllReceived, modifier = Modifier.weight(1f)) { Text("Clear received") }
                    OutlinedButton(onClick = vm::clearSharedCache, modifier = Modifier.weight(1f)) { Text("Clear cache") }
                }
            }
        }

        item {
            SettingsSection("connection", Icons.Rounded.WifiTethering, "Connection mode") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ConnectionMode.entries.forEach { mode ->
                        FilterChip(selected = vm.connectionMode == mode, onClick = { vm.selectConnectionMode(mode) }, label = { Text(mode.label) })
                    }
                }
                OutlinedButton(
                    onClick = {
                        if (!NetUtils.openConnectionSettings(context, vm.connectionMode)) {
                            vm.toast("Couldn't open the system settings")
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Open ${vm.connectionMode.label} settings") }
                SwitchRow(
                    "Local network only",
                    "Only talk to devices on your own Wi-Fi or hotspot",
                    vm.localNetworkOnly,
                    vm::changeLocalNetworkOnly
                )
            }
        }

        item {
            SettingsSection("inventory", Icons.Rounded.Apps, "App inventory") {
                Text("Export a CSV inventory or back up all installed user apps to your selected folder.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedButton(onClick = vm::exportAppInventory, modifier = Modifier.fillMaxWidth()) { Text("Export CSV inventory") }
                Button(
                    onClick = { vm.saveToFolder(vm.apps.filter { !it.isSystemApp }) },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = vm.apps.isNotEmpty()
                ) { Text("Back up all user apps") }
            }
        }

        item {
            SettingsSection("support", Icons.Rounded.Favorite, "Support") {
                Text(
                    "If AppSync is useful to you, you can support its continued development. Contributions are completely optional.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedButton(
                    onClick = {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(PAYPAL_SUPPORT_URL)))
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Favorite, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Donate with PayPal")
                }
                Text("Bitcoin (BTC) · Bitcoin network", style = MaterialTheme.typography.titleSmall)
                Text(
                    BITCOIN_SUPPORT_ADDRESS,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedButton(
                    onClick = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText("AppSync Bitcoin donation address", BITCOIN_SUPPORT_ADDRESS))
                        android.widget.Toast.makeText(context, "Bitcoin address copied", android.widget.Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.ContentCopy, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Copy Bitcoin address")
                }
                Text(
                    "Please verify the address and network before sending. Bitcoin transactions cannot generally be reversed.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            SettingsSection("permissions", Icons.Rounded.Security, "Permissions") {
                PermissionRows(vm, actions)
            }
        }

        item {
            SettingsSection("about", Icons.Rounded.Info, "About") {
                Text("AppSync $version", style = MaterialTheme.typography.bodyMedium)
                Text(
                    "Compare apps between two phones over your local network and send what's missing or newer.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(onClick = {
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(PRIVACY_URL))) }
                }) {
                    Icon(Icons.Rounded.Security, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Privacy policy")
                }
                if (AdsManager.privacyOptionsRequired) {
                    TextButton(onClick = { context.findActivity()?.let { AdsManager.showPrivacyOptions(it) } }) {
                        Icon(Icons.Rounded.Info, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Ad privacy choices")
                    }
                }
                TextButton(onClick = {
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(GITHUB_URL))) }
                }) {
                    Icon(Icons.Rounded.Code, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Project on GitHub")
                }

                TextButton(onClick = {
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(WEBSITE_URL))) }
                }) {
                    Icon(Icons.Rounded.Language, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("AppSync Website")
                }
            }
        }
    }
}

@Composable
private fun SettingsSection(
    sectionKey: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    val context = LocalContext.current
    val preferences = remember(context) {
        context.getSharedPreferences("appsync_settings_sections", Context.MODE_PRIVATE)
    }
    var expanded by remember(sectionKey) {
        mutableStateOf(preferences.getBoolean("section_$sectionKey", true))
    }

    SyncCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    expanded = !expanded
                    preferences.edit().putBoolean("section_$sectionKey", expanded).apply()
                }
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(12.dp))
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            Icon(
                if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = if (expanded) "Collapse $title" else "Expand $title",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (expanded) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            content()
        }
    }
}

@Composable
private fun SettingsTitle(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(12.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun SwitchRow(title: String, description: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}


@Composable
private fun AccentColorPicker(
    accentPreference: String,
    onColorChange: (Color) -> Unit
) {
    var selectedColor by remember(accentPreference) {
        mutableStateOf(accentPreference.toAccentColor())
    }
    val currentChange by rememberUpdatedState(onColorChange)
    val wheelBitmap by produceState<androidx.compose.ui.graphics.ImageBitmap?>(initialValue = null) {
        value = withContext(Dispatchers.Default) { createAccentWheelBitmap() }
    }
    val hsv = remember(selectedColor) {
        FloatArray(3).also { AndroidColor.colorToHSV(selectedColor.toArgb(), it) }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Canvas(
            modifier = Modifier
                .size(232.dp)
                .clip(CircleShape)
                .pointerInput(Unit) {
                    detectTapGestures { position ->
                        colorAtAccentWheel(position, size.width, size.height)?.let { color ->
                            selectedColor = color
                            currentChange(color)
                        }
                    }
                }
                .pointerInput(Unit) {
                    detectDragGestures { change, _ ->
                        change.consume()
                        colorAtAccentWheel(change.position, size.width, size.height)?.let { color ->
                            selectedColor = color
                            currentChange(color)
                        }
                    }
                }
        ) {
            wheelBitmap?.let { bitmap ->
                drawImage(
                    image = bitmap,
                    dstSize = androidx.compose.ui.unit.IntSize(size.width.toInt(), size.height.toInt())
                )
            }
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = size.minDimension / 2f - 1.dp.toPx()
            val angle = hsv[0] * (PI.toFloat() / 180f)
            val marker = Offset(
                center.x + cos(angle) * hsv[1] * radius,
                center.y + sin(angle) * hsv[1] * radius
            )
            drawCircle(Color.Black.copy(alpha = 0.55f), radius = 14.dp.toPx(), center = marker)
            drawCircle(Color.White, radius = 11.dp.toPx(), center = marker)
            drawCircle(selectedColor, radius = 8.dp.toPx(), center = marker)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Surface(
                color = selectedColor,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.size(34.dp)
            ) {}
            Spacer(Modifier.width(10.dp))
            Text(
                selectedColor.toAccentHex(),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )
        }
        Text(
            "Touch or drag around the wheel to choose a color.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private fun createAccentWheelBitmap(): androidx.compose.ui.graphics.ImageBitmap {
    val diameter = 420
    val center = (diameter - 1) / 2f
    val radius = center
    val pixels = IntArray(diameter * diameter)
    for (y in 0 until diameter) {
        for (x in 0 until diameter) {
            val dx = x - center
            val dy = y - center
            val distance = kotlin.math.sqrt(dx * dx + dy * dy)
            val index = y * diameter + x
            if (distance <= radius) {
                val hue = ((Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())) + 360.0) % 360.0).toFloat()
                val saturation = (distance / radius).coerceIn(0f, 1f)
                pixels[index] = AndroidColor.HSVToColor(255, floatArrayOf(hue, saturation, 1f))
            } else {
                pixels[index] = AndroidColor.TRANSPARENT
            }
        }
    }
    return Bitmap.createBitmap(diameter, diameter, Bitmap.Config.ARGB_8888).apply {
        setPixels(pixels, 0, diameter, 0, 0, diameter, diameter)
    }.asImageBitmap()
}

private fun colorAtAccentWheel(position: Offset, width: Int, height: Int): Color? {
    val radius = min(width, height) / 2f
    val dx = position.x - width / 2f
    val dy = position.y - height / 2f
    val distance = kotlin.math.sqrt(dx * dx + dy * dy)
    if (distance > radius) return null
    val hue = ((Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())) + 360.0) % 360.0).toFloat()
    val saturation = (distance / radius).coerceIn(0f, 1f)
    return Color(AndroidColor.HSVToColor(255, floatArrayOf(hue, saturation, 1f)))
}

private fun String.toAccentColor(): Color {
    if (startsWith("#")) {
        runCatching { return Color(AndroidColor.parseColor(this)) }
    }
    return when (lowercase()) {
        "purple" -> Color(0xFFB56AE8)
        "green" -> Color(0xFF63C58B)
        "orange" -> Color(0xFFFFA45B)
        "pink" -> Color(0xFFF27DB5)
        "red" -> Color(0xFFFF5C67)
        "yellow" -> Color(0xFFFFD45C)
        "indigo" -> Color(0xFF7188FF)
        "mint" -> Color(0xFF55DCC4)
        "coral" -> Color(0xFFFF806B)
        else -> Color(0xFF55C9EA)
    }
}

private fun Color.toAccentHex(): String =
    String.format(Locale.US, "#%06X", toArgb() and 0x00FFFFFF)
