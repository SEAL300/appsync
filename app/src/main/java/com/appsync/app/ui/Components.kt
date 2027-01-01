package com.appsync.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.appsync.app.data.IconCache
import com.appsync.app.model.AppThemeMode
import com.appsync.app.model.AppUiStyle
import com.appsync.app.ui.theme.LocalAppThemeMode
import com.appsync.app.ui.theme.LocalAppUiStyle
import com.appsync.app.model.TransferDirection
import com.appsync.app.model.TransferProgress
import com.appsync.app.model.TransferState
import com.appsync.app.util.formatSize

@Composable
fun SyncCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val style = LocalAppUiStyle.current
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val cyberpunk = style == AppUiStyle.CYBERPUNK
    val glass = style == AppUiStyle.LIQUID_GLASS
    val brutal = style == AppUiStyle.NEO_BRUTALISM
    val cardShape = when { cyberpunk -> CutCornerShape(16.dp); brutal -> RoundedCornerShape(8.dp); glass -> RoundedCornerShape(26.dp); else -> RoundedCornerShape(22.dp) }
    val cardColor = when {
        cyberpunk -> if (isDark) Color(0xE20A252B) else Color(0xE6E0F0F2)
        glass -> if (isDark) Color(0xB81D3446) else Color(0xC7FFFFFF)
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val borderColor = when {
        cyberpunk -> if (isDark) Color(0xBB39E7F0) else Color(0xCC18727B)
        glass -> if (isDark) Color(0x88FFFFFF) else Color(0xCCFFFFFF)
        brutal -> if (isDark) MaterialTheme.colorScheme.outline else Color.Black
        else -> MaterialTheme.colorScheme.outlineVariant
    }
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = cardShape,
        color = cardColor,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(if (cyberpunk || brutal) 2.dp else 1.dp, borderColor),
        shadowElevation = if (glass) 12.dp else 2.dp
    ) {
        val decoration = when {
            cyberpunk -> {
                val neon = if (isDark) Color(0xFF38E8F1) else Color(0xFF0E8E96)
                val hot = if (isDark) Color(0xFFFF526E) else Color(0xFFD63253)
                Modifier.drawBehind {
                    val stroke = 2.dp.toPx()
                    val corner = 18.dp.toPx()
                    drawLine(hot, Offset(0f, corner), Offset(corner, 0f), stroke)
                    drawLine(hot, Offset(corner + 8.dp.toPx(), 0f), Offset(corner + 54.dp.toPx(), 0f), stroke)
                    drawLine(neon, Offset(size.width - corner, size.height), Offset(size.width, size.height - corner), stroke)
                    drawLine(neon, Offset(size.width - corner - 54.dp.toPx(), size.height), Offset(size.width - corner - 8.dp.toPx(), size.height), stroke)
                }
            }
            brutal -> Modifier.drawBehind {
                drawLine(borderColor, Offset(0f, size.height - 5.dp.toPx()), Offset(size.width, size.height - 5.dp.toPx()), 3.dp.toPx())
            }
            glass -> {
                val sheen = if (isDark) Color.White.copy(alpha = 0.62f) else Color.White.copy(alpha = 0.9f)
                Modifier.drawBehind {
                    val inset = 20.dp.toPx()
                    drawLine(
                        Brush.horizontalGradient(listOf(Color.Transparent, sheen, Color.Transparent)),
                        Offset(inset, 0f),
                        Offset(size.width - inset, 0f),
                        1.4.dp.toPx()
                    )
                }
            }
            else -> Modifier
        }
        Column(
            modifier = Modifier.fillMaxWidth().then(decoration).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content
        )
    }
}

@Composable
fun AppIcon(packageName: String, label: String, size: Dp = 44.dp) {
    val context = LocalContext.current.applicationContext
    val density = androidx.compose.ui.platform.LocalDensity.current.density
    val bitmap by produceState<ImageBitmap?>(initialValue = IconCache.peek(packageName, size.value, density), packageName, size) {
        if (value == null) value = IconCache.load(context, packageName, size.value)
    }
    val shape = RoundedCornerShape(size / 4)
    val bmp = bitmap
    if (bmp != null) {
        Image(bitmap = bmp, contentDescription = null, modifier = Modifier.size(size).clip(shape))
    } else {
        Box(
            modifier = Modifier
                .size(size)
                .clip(shape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Text(
                label.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?",
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun Pill(text: String, container: Color, content: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(container)
            .padding(horizontal = 8.dp, vertical = 2.dp)
    ) {
        Text(text, style = MaterialTheme.typography.labelSmall, color = content, maxLines = 1)
    }
}

@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically)
    ) {
        Icon(icon, null, modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(4.dp))
            FilledTonalButton(onClick = onAction) { Text(actionLabel) }
        }
    }
}

/** One transfer with its own % bar. */
@Composable
fun TransferRow(
    t: TransferProgress,
    onInstall: (String) -> Unit,
    onPause: (String) -> Unit,
    onResume: (String) -> Unit,
    onCancel: (String) -> Unit,
    onRetry: (String) -> Unit,
    canRetry: (String) -> Boolean
) {
    val colors = MaterialTheme.colorScheme
    val style = LocalAppUiStyle.current
    val isDark = colors.background.luminance() < 0.5f
    val cyberpunk = style == AppUiStyle.CYBERPUNK
    val glass = style == AppUiStyle.LIQUID_GLASS
    val brutal = style == AppUiStyle.NEO_BRUTALISM
    Surface(
        shape = when {
            cyberpunk -> CutCornerShape(12.dp)
            brutal -> RoundedCornerShape(8.dp)
            glass -> RoundedCornerShape(22.dp)
            else -> RoundedCornerShape(18.dp)
        },
        color = when {
            cyberpunk -> if (isDark) Color(0xE20A252B) else Color(0xE6E0F0F2)
            glass -> if (isDark) Color(0xB81D3446) else Color(0xC7FFFFFF)
            else -> colors.surfaceVariant
        },
        contentColor = colors.onSurface,
        border = BorderStroke(
            if (cyberpunk || brutal) 1.5.dp else 1.dp,
            when {
                cyberpunk -> if (isDark) Color(0xBB39E7F0) else Color(0xCC18727B)
                glass -> if (isDark) Color(0x88FFFFFF) else Color(0xCCFFFFFF)
                brutal -> if (isDark) colors.outline else Color.Black
                else -> colors.outlineVariant
            }
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppIcon(t.packageName, t.appName, 38.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        t.appName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val line = when (t.state) {
                        TransferState.QUEUED -> "${t.direction.label} · waiting"
                        TransferState.RUNNING -> buildString {
                            append("${t.direction.label} · ${formatSize(t.bytesDone)} of ${formatSize(t.totalBytes)}")
                            if (t.speedBytesPerSecond > 0L) append(" · ${formatSize(t.speedBytesPerSecond)}/s")
                            t.etaSeconds?.let { append(" · ${formatEta(it)} left") }
                        }
                        TransferState.PAUSED -> "Paused · ${formatSize(t.bytesDone)} of ${formatSize(t.totalBytes)}"
                        TransferState.DONE -> t.direction.doneLabel
                        TransferState.FAILED -> t.error ?: "Failed"
                    }
                    Text(
                        line,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (t.state == TransferState.FAILED) colors.error else colors.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                when (t.state) {
                    TransferState.DONE -> {
                        val path = t.filePath
                        if (path != null && (path.endsWith(".apk") || path.endsWith(".zip")) && t.direction == com.appsync.app.model.TransferDirection.RECEIVING) {
                            FilledTonalButton(
                                onClick = { onInstall(path) },
                                contentPadding = PaddingValues(horizontal = 12.dp)
                            ) { Text("Install") }
                        } else {
                            Icon(Icons.Rounded.CheckCircle, "Done", tint = colors.secondary)
                        }
                    }
                    TransferState.FAILED -> {
                        Icon(Icons.Rounded.ErrorOutline, "Failed", tint = colors.error)
                        if (canRetry(t.id)) {
                            TextButton(onClick = { onRetry(t.id) }, contentPadding = PaddingValues(horizontal = 8.dp)) { Text("Retry") }
                        }
                    }
                    else -> {
                        Text(
                            "${t.percent}%",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (t.state == TransferState.PAUSED) colors.tertiary else colors.primary
                        )
                        if (t.direction != com.appsync.app.model.TransferDirection.INSTALLING &&
                            (t.state == TransferState.RUNNING || t.state == TransferState.PAUSED)
                        ) {
                            if (t.state == TransferState.PAUSED) {
                                IconButton(onClick = { onResume(t.id) }) { Icon(Icons.Rounded.PlayArrow, "Resume") }
                            } else {
                                IconButton(onClick = { onPause(t.id) }) { Icon(Icons.Rounded.Pause, "Pause") }
                            }
                        }
                        IconButton(onClick = { onCancel(t.id) }) { Icon(Icons.Rounded.Close, "Cancel") }
                    }
                }
            }
            if (t.isActive) {
                LinearProgressIndicator(
                    progress = { t.fraction },
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape)
                )
            }
        }
    }
}

/** Small status + % bar shown inside list rows. */
@Composable
fun InlineTransfer(t: TransferProgress, modifier: Modifier = Modifier, onInstall: (String) -> Unit = {}) {
    val colors = MaterialTheme.colorScheme
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        val label = when (t.state) {
            TransferState.QUEUED -> "${t.direction.label} · waiting"
            TransferState.RUNNING -> "${t.direction.label} · ${t.percent}%"
            TransferState.PAUSED -> "Paused · ${t.percent}%"
            TransferState.DONE -> "${t.direction.doneLabel} ✓"
            TransferState.FAILED -> t.error ?: "Failed"
        }
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = when (t.state) {
                TransferState.FAILED -> colors.error
                TransferState.DONE -> colors.secondary
                TransferState.PAUSED -> colors.tertiary
                else -> colors.primary
            }
        )
        if (t.isActive) {
            LinearProgressIndicator(progress = { t.fraction }, modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape))
        }
        if (t.state == TransferState.DONE && t.direction == TransferDirection.RECEIVING && !t.filePath.isNullOrBlank()) {
            TextButton(onClick = { onInstall(t.filePath!!) }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)) {
                Text("Install")
            }
        }
    }
}


private fun formatEta(seconds: Long): String = when {
    seconds < 60 -> "${seconds}s"
    seconds < 3600 -> "${seconds / 60}m ${seconds % 60}s"
    else -> "${seconds / 3600}h ${(seconds % 3600) / 60}m"
}
