package com.appsync.app.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Color as AndroidColor
import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.core.view.WindowCompat
import com.appsync.app.model.AppThemeMode
import com.appsync.app.model.AppUiStyle
import androidx.compose.ui.unit.dp

val LocalAppThemeMode = staticCompositionLocalOf { AppThemeMode.SYSTEM }
val LocalAppUiStyle = staticCompositionLocalOf { AppUiStyle.MATERIAL }

private val AppSyncDarkColors = darkColorScheme(
    primary = Color(0xFF55C9F2),
    onPrimary = Color(0xFF002B3B),
    primaryContainer = Color(0xFF123B56),
    onPrimaryContainer = Color(0xFFD2F4FF),
    secondary = Color(0xFFB77BFF),
    onSecondary = Color(0xFF32105D),
    secondaryContainer = Color(0xFF392052),
    onSecondaryContainer = Color(0xFFEEDBFF),
    tertiary = Color(0xFF8295FF),
    tertiaryContainer = Color(0xFF202D62),
    onTertiaryContainer = Color(0xFFDDE2FF),
    background = Color(0xFF070B14),
    onBackground = Color(0xFFF1F4FA),
    surface = Color(0xFF0B1120),
    onSurface = Color(0xFFF1F4FA),
    surfaceVariant = Color(0xFF101A2B),
    onSurfaceVariant = Color(0xFFC1CCDD),
    surfaceTint = Color(0xFF55C9F2),
    surfaceContainerLowest = Color(0xFF060A12),
    surfaceContainerLow = Color(0xFF0A1120),
    surfaceContainer = Color(0xFF0D1626),
    surfaceContainerHigh = Color(0xFF121E31),
    surfaceContainerHighest = Color(0xFF19263A),
    outline = Color(0xFF34445D),
    outlineVariant = Color(0xFF354762)
)

private val AppSyncOledColors = AppSyncDarkColors.copy(
    background = Color.Black,
    onBackground = Color(0xFFF1F4FA),
    surface = Color.Black,
    onSurface = Color(0xFFF1F4FA),
    surfaceVariant = Color(0xFF080B12),
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF020308),
    surfaceContainer = Color(0xFF05070D),
    surfaceContainerHigh = Color(0xFF090D16),
    surfaceContainerHighest = Color(0xFF101725),
    outline = Color(0xFF29374A),
    outlineVariant = Color(0xFF1B2636)
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF087FA8),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD0F1FF),
    onPrimaryContainer = Color(0xFF001F2B),
    secondary = Color(0xFF7541B5),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF0DBFF),
    onSecondaryContainer = Color(0xFF2A0054),
    tertiary = Color(0xFF455AC4),
    tertiaryContainer = Color(0xFFDEE2FF),
    onTertiaryContainer = Color(0xFF00105C),
    background = Color(0xFFF5F7FC),
    onBackground = Color(0xFF101725),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF101725),
    surfaceVariant = Color(0xFFEBF0F8),
    onSurfaceVariant = Color(0xFF48566B),
    outline = Color(0xFFC3CDDC),
    outlineVariant = Color(0xFFDCE3ED)
)

private val CyberpunkColors = darkColorScheme(
    primary = Color(0xFF39E7F0),
    onPrimary = Color(0xFF00191D),
    primaryContainer = Color(0xFF0A3B42),
    onPrimaryContainer = Color(0xFFC8FBFF),
    secondary = Color(0xFFFF4B91),
    onSecondary = Color(0xFF2B0012),
    secondaryContainer = Color(0xFF4A1731),
    onSecondaryContainer = Color(0xFFFFD8E8),
    tertiary = Color(0xFFFF625E),
    tertiaryContainer = Color(0xFF4B171E),
    onTertiaryContainer = Color(0xFFFFDAD8),
    background = Color(0xFF02090C),
    onBackground = Color(0xFF8EF8FC),
    surface = Color(0xFF06171C),
    onSurface = Color(0xFFE9FEFF),
    surfaceVariant = Color(0xE20A252B),
    onSurfaceVariant = Color(0xFFB0D5D9),
    surfaceTint = Color(0xFF39E7F0),
    surfaceContainerLowest = Color(0xFF02090C),
    surfaceContainerLow = Color(0xFF061318),
    surfaceContainer = Color(0xFF081C22),
    surfaceContainerHigh = Color(0xFF0B252C),
    surfaceContainerHighest = Color(0xFF103039),
    outline = Color(0xFF278B94),
    outlineVariant = Color(0xFF164B53)
)

private val LiquidGlassColors = darkColorScheme(
    primary = Color(0xFFB8EAFF),
    onPrimary = Color(0xFF082C40),
    primaryContainer = Color(0xFF47758C),
    onPrimaryContainer = Color(0xFFE5F8FF),
    secondary = Color(0xFFD3E2FF),
    onSecondary = Color(0xFF1A304B),
    secondaryContainer = Color(0xFF536B86),
    onSecondaryContainer = Color(0xFFEAF1FF),
    tertiary = Color(0xFFF1D2ED),
    tertiaryContainer = Color(0xFF70566F),
    onTertiaryContainer = Color(0xFFFFE7FA),
    background = Color(0xFF7893A2),
    onBackground = Color(0xFFF7FBFF),
    surface = Color(0xA8325065),
    onSurface = Color(0xFFF7FBFF),
    surfaceVariant = Color(0x9B496A80),
    onSurfaceVariant = Color(0xFFE0EDF5),
    surfaceTint = Color(0xFFB8EAFF),
    surfaceContainerLowest = Color(0x55334D60),
    surfaceContainerLow = Color(0x773B5A70),
    surfaceContainer = Color(0x8846657A),
    surfaceContainerHigh = Color(0x99516F83),
    surfaceContainerHighest = Color(0xAA5C7B8E),
    outline = Color(0xBFFFFFFF),
    outlineVariant = Color(0x77FFFFFF)
)

@Composable
fun AppSyncTheme(themeMode: AppThemeMode, accentColor: String = "cyan", uiStyle: AppUiStyle = AppUiStyle.MATERIAL, content: @Composable () -> Unit) {
    val systemDark = androidx.compose.foundation.isSystemInDarkTheme()
    val dark = when (themeMode) {
        AppThemeMode.OLED, AppThemeMode.DARK, AppThemeMode.CYBERPUNK, AppThemeMode.LIQUID_GLASS -> true
        AppThemeMode.LIGHT -> false
        AppThemeMode.SYSTEM -> systemDark
    }
    val legacyAccent = when (accentColor) {
        "purple" -> if (dark) Color(0xFFB77BFF) else Color(0xFF7541B5)
        "green" -> if (dark) Color(0xFF67D6A3) else Color(0xFF087A50)
        "orange" -> if (dark) Color(0xFFFFB86B) else Color(0xFF9A4D00)
        "pink" -> if (dark) Color(0xFFFF83B8) else Color(0xFFB51F65)
        "red" -> if (dark) Color(0xFFFF6878) else Color(0xFFB3263D)
        "yellow" -> if (dark) Color(0xFFFFD76A) else Color(0xFF8A6500)
        "indigo" -> if (dark) Color(0xFF899BFF) else Color(0xFF4354B8)
        "mint" -> if (dark) Color(0xFF63E2CC) else Color(0xFF087D70)
        "coral" -> if (dark) Color(0xFFFF8C78) else Color(0xFFB74432)
        else -> if (dark) Color(0xFF55C9F2) else Color(0xFF087FA8)
    }
    val accent = if (accentColor.startsWith("#")) {
        runCatching { Color(AndroidColor.parseColor(accentColor)) }.getOrDefault(legacyAccent)
    } else legacyAccent

    val baseColors = when (themeMode) {
        AppThemeMode.OLED -> AppSyncOledColors
        AppThemeMode.DARK -> AppSyncDarkColors
        AppThemeMode.LIGHT -> LightColors
        AppThemeMode.SYSTEM -> if (dark) AppSyncDarkColors else LightColors
        AppThemeMode.CYBERPUNK -> CyberpunkColors
        AppThemeMode.LIQUID_GLASS -> LiquidGlassColors
    }
    val oled = themeMode == AppThemeMode.OLED
    val styledColors = when (uiStyle) {
        AppUiStyle.CYBERPUNK -> CyberpunkColors.copy(
            background = when { oled -> Color(0xFF000000); dark -> Color(0xFF02090C); else -> Color(0xFFF2F8FA) },
            onBackground = if (dark) Color(0xFF8EF8FC) else Color(0xFF09272D),
            surface = when { oled -> Color(0xFF05090D); dark -> Color(0xFF06171C); else -> Color(0xFFE1F0F2) },
            onSurface = if (dark) Color(0xFFE9FEFF) else Color(0xFF10282D),
            surfaceVariant = if (dark) Color(0xE20A252B) else Color(0xFFD3E7E9),
            onSurfaceVariant = if (dark) Color(0xFFB0D5D9) else Color(0xFF34565B),
            outline = if (dark) Color(0xFF278B94) else Color(0xFF18727B),
            outlineVariant = if (dark) Color(0xFF164B53) else Color(0xFF8BB9BC)
        )
        AppUiStyle.NEO_BRUTALISM -> baseColors.copy(
            background = when { oled -> Color.Black; dark -> Color(0xFF171717); else -> Color(0xFFFFF8E8) },
            onBackground = if (dark) Color(0xFFF7F4EA) else Color(0xFF171717),
            surface = when { oled -> Color(0xFF080808); dark -> Color(0xFF242424); else -> Color(0xFFFFFDF6) },
            onSurface = if (dark) Color(0xFFF7F4EA) else Color(0xFF171717),
            surfaceVariant = when { oled -> Color(0xFF111111); dark -> Color(0xFF303030); else -> Color(0xFFFFE9A8) },
            onSurfaceVariant = if (dark) Color(0xFFD5D0C4) else Color(0xFF403A2E),
            outline = if (dark) Color(0xFFE8E2D5) else Color(0xFF171717),
            outlineVariant = if (dark) Color(0xFF777166) else Color(0xFF171717)
        )
        AppUiStyle.LIQUID_GLASS -> LiquidGlassColors.copy(
            background = when { oled -> Color(0xFF03090F); dark -> Color(0xFF142331); else -> Color(0xFFDCE8EF) },
            onBackground = if (dark) Color(0xFFF3F8FF) else Color(0xFF172638),
            surface = if (dark) Color(0xA81D3446) else Color(0xC7FFFFFF),
            onSurface = if (dark) Color(0xFFF3F8FF) else Color(0xFF172638),
            surfaceVariant = if (dark) Color(0x99496A80) else Color(0xBFEAF2F6),
            onSurfaceVariant = if (dark) Color(0xFFC0D0DF) else Color(0xFF52677B)
        )
        else -> baseColors
    }
    val colors = styledColors.copy(
        primary = accent,
        surfaceTint = accent,
        onPrimary = if (accent.luminance() > 0.58f) Color(0xFF08212B) else Color.White
    )
    val view = androidx.compose.ui.platform.LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = view.context.findActivity()?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !dark
            controller.isAppearanceLightNavigationBars = !dark
            window.statusBarColor = AndroidColor.TRANSPARENT
            window.navigationBarColor = AndroidColor.TRANSPARENT
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                window.isStatusBarContrastEnforced = false
                window.isNavigationBarContrastEnforced = false
            }
        }
    }
    MaterialTheme(colorScheme = colors) {
        CompositionLocalProvider(LocalAppThemeMode provides themeMode, LocalAppUiStyle provides uiStyle) {
            Box(Modifier.fillMaxSize()) {
                AppSyncBackdrop(themeMode, systemDark)
                content()
            }
        }
    }
}

@Composable
private fun AppSyncBackdrop(themeMode: AppThemeMode, systemDark: Boolean) {
    val style = LocalAppUiStyle.current
    val dark = when (themeMode) {
        AppThemeMode.OLED, AppThemeMode.DARK, AppThemeMode.CYBERPUNK, AppThemeMode.LIQUID_GLASS -> true
        AppThemeMode.LIGHT -> false
        AppThemeMode.SYSTEM -> systemDark
    }
    val oled = themeMode == AppThemeMode.OLED

    when (style) {
        AppUiStyle.CYBERPUNK -> {
            Canvas(Modifier.fillMaxSize()) {
                drawRect(if (oled) Color.Black else if (dark) Color(0xFF02090C) else Color(0xFFEAF3F4))
                val cyan = if (dark) Color(0x3334E8F1) else Color(0x3312AAB5)
                val pink = if (dark) Color(0x22FF3F83) else Color(0x22D52B75)
                drawCircle(Brush.radialGradient(listOf(cyan, Color.Transparent), Offset.Zero, size.maxDimension * 0.9f), size.maxDimension * 0.9f, Offset.Zero)
                drawCircle(Brush.radialGradient(listOf(pink, Color.Transparent), Offset(size.width, size.height), size.maxDimension * 0.7f), size.maxDimension * 0.7f, Offset(size.width, size.height))
                val gridColor = if (dark) Color(0x1038DDE7) else Color(0x18208088)
                val grid = 38.dp.toPx()
                var x = 0f
                while (x < size.width) {
                    drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), 1.dp.toPx())
                    x += grid
                }
                var y = 0f
                while (y < size.height) {
                    drawLine(gridColor, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
                    y += grid
                }
            }
        }
        AppUiStyle.NEO_BRUTALISM -> {
            Canvas(Modifier.fillMaxSize()) {
                drawRect(when { oled -> Color.Black; dark -> Color(0xFF171717); else -> Color(0xFFFFF8E8) })
                val blockA = if (dark) Color(0xFF3A3020) else Color(0xFFFFD84D)
                val blockB = if (dark) Color(0xFF193A3B) else Color(0xFF83D8D0)
                drawCircle(blockA.copy(alpha = if (dark) 0.28f else 0.42f), size.minDimension * 0.42f, Offset(size.width * 0.92f, size.height * 0.12f))
                drawRect(blockB.copy(alpha = if (dark) 0.22f else 0.35f), topLeft = Offset(-size.width * 0.2f, size.height * 0.72f), size = androidx.compose.ui.geometry.Size(size.width * 0.72f, size.height * 0.2f))
                val line = if (dark) Color(0x22FFFFFF) else Color(0x33171717)
                val step = 34.dp.toPx()
                var x = 0f
                while (x < size.width) {
                    drawLine(line, Offset(x, 0f), Offset(x, size.height), 1.dp.toPx())
                    x += step
                }
            }
        }
        AppUiStyle.LIQUID_GLASS -> {
            Canvas(Modifier.fillMaxSize()) {
                drawRect(Brush.linearGradient(
                    when { oled -> listOf(Color(0xFF000000), Color(0xFF071522), Color(0xFF020509)); dark -> listOf(Color(0xFF142331), Color(0xFF263F50), Color(0xFF172B3B)); else -> listOf(Color(0xFFE8F1F5), Color(0xFFB7CBD6), Color(0xFFDCE8EF)) },
                    start = Offset.Zero, end = Offset(size.width, size.height)
                ))
                drawCircle(Brush.radialGradient(listOf(Color(0xAAFFFFFF), Color.Transparent), Offset(size.width * 0.12f, size.height * 0.17f), size.maxDimension * 0.66f), size.maxDimension * 0.66f, Offset(size.width * 0.12f, size.height * 0.17f))
                drawCircle(Brush.radialGradient(listOf(Color(0x5579B6D2), Color.Transparent), Offset(size.width * 0.9f, size.height * 0.58f), size.maxDimension * 0.72f), size.maxDimension * 0.72f, Offset(size.width * 0.9f, size.height * 0.58f))
                drawCircle(Brush.radialGradient(listOf(Color(0x88DCE9ED), Color.Transparent), Offset(size.width * 0.25f, size.height * 0.92f), size.maxDimension * 0.55f), size.maxDimension * 0.55f, Offset(size.width * 0.25f, size.height * 0.92f))
            }
        }
        else -> when (themeMode) {
            AppThemeMode.OLED -> Box(Modifier.fillMaxSize().background(Color.Black))
            AppThemeMode.DARK -> Canvas(Modifier.fillMaxSize()) {
                drawRect(Brush.radialGradient(listOf(Color(0xFF142A42), Color(0xFF0A1728), Color(0xFF070B14)), center = Offset(size.width * 0.48f, size.height * 0.16f), radius = size.maxDimension * 0.95f))
            }
            AppThemeMode.LIGHT -> Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFFF9FBFF), Color(0xFFE7EEF7)))))
            AppThemeMode.SYSTEM -> if (systemDark) {
                Canvas(Modifier.fillMaxSize()) {
                    drawRect(Brush.radialGradient(listOf(Color(0xFF142A42), Color(0xFF0A1728), Color(0xFF070B14)), center = Offset(size.width * 0.48f, size.height * 0.16f), radius = size.maxDimension * 0.95f))
                }
            } else Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFFF9FBFF), Color(0xFFE7EEF7)))))
            AppThemeMode.CYBERPUNK, AppThemeMode.LIQUID_GLASS -> Box(Modifier.fillMaxSize().background(if (dark) Color(0xFF070B14) else Color(0xFFF5F7FC)))
        }
    }
}

private fun Context.findActivity(): Activity? {
    var c: Context? = this
    while (c is ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    return null
}
