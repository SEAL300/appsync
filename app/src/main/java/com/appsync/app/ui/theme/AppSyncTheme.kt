package com.appsync.app.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.appsync.app.model.AppThemeMode

// Palette taken from the app icon: blue + green.
private val OledColors = darkColorScheme(
    primary = Color(0xFF6FAEFF),
    onPrimary = Color(0xFF002A5C),
    primaryContainer = Color(0xFF0B2F63),
    onPrimaryContainer = Color(0xFFD6E5FF),
    secondary = Color(0xFF4FD08F),
    onSecondary = Color(0xFF00391F),
    secondaryContainer = Color(0xFF0C3B26),
    onSecondaryContainer = Color(0xFFC3F5DC),
    tertiary = Color(0xFFFFB95C),
    tertiaryContainer = Color(0xFF4A2D00),
    onTertiaryContainer = Color(0xFFFFDDB0),
    background = Color.Black,
    onBackground = Color(0xFFF1F3F6),
    surface = Color.Black,
    onSurface = Color(0xFFF1F3F6),
    surfaceVariant = Color.Black,          // cards are pure black, separated by a thin outline
    onSurfaceVariant = Color(0xFFA3ACB8),
    surfaceTint = Color.Black,
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color.Black,
    surfaceContainer = Color.Black,
    surfaceContainerHigh = Color.Black,
    surfaceContainerHighest = Color.Black,
    outline = Color(0xFF3A424D),
    outlineVariant = Color(0xFF2A313B)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF7AB4FF),
    onPrimary = Color(0xFF002A5C),
    primaryContainer = Color(0xFF123C75),
    onPrimaryContainer = Color(0xFFD6E5FF),
    secondary = Color(0xFF52D493),
    onSecondary = Color(0xFF00391F),
    secondaryContainer = Color(0xFF12452C),
    onSecondaryContainer = Color(0xFFC3F5DC),
    tertiary = Color(0xFFFFB95C),
    tertiaryContainer = Color(0xFF553400),
    onTertiaryContainer = Color(0xFFFFDDB0),
    background = Color(0xFF0E1218),
    onBackground = Color(0xFFE8ECF2),
    surface = Color(0xFF151B24),
    onSurface = Color(0xFFE8ECF2),
    surfaceVariant = Color(0xFF1E2631),
    onSurfaceVariant = Color(0xFFB5BECB),
    outline = Color(0xFF3A4452),
    outlineVariant = Color(0xFF28303B)
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF1565D8),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD9E6FF),
    onPrimaryContainer = Color(0xFF001B3F),
    secondary = Color(0xFF138A55),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFC8F2DC),
    onSecondaryContainer = Color(0xFF002111),
    tertiary = Color(0xFF9A5B00),
    tertiaryContainer = Color(0xFFFFE2B8),
    onTertiaryContainer = Color(0xFF301800),
    background = Color(0xFFF5F7FB),
    onBackground = Color(0xFF111827),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF111827),
    surfaceVariant = Color(0xFFE9EEF6),
    onSurfaceVariant = Color(0xFF475467),
    outline = Color(0xFFC5CEDB),
    outlineVariant = Color(0xFFDDE4EE)
)

@Composable
fun AppSyncTheme(themeMode: AppThemeMode, dynamicColors: Boolean = false, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()
    val dark = when (themeMode) {
        AppThemeMode.OLED, AppThemeMode.DARK -> true
        AppThemeMode.LIGHT -> false
        AppThemeMode.SYSTEM -> systemDark
    }
    val colors = when {
        dynamicColors && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && themeMode != AppThemeMode.OLED ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        themeMode == AppThemeMode.OLED -> OledColors
        dark -> DarkColors
        else -> LightColors
    }
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = view.context.findActivity()?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            val light = !dark
            controller.isAppearanceLightStatusBars = light
            controller.isAppearanceLightNavigationBars = light
        }
    }
    MaterialTheme(colorScheme = colors, content = content)
}

private fun Context.findActivity(): Activity? {
    var c: Context? = this
    while (c is ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    return null
}
