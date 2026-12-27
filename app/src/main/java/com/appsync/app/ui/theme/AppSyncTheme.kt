package com.appsync.app.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.appsync.app.model.AppThemeMode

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
    surfaceVariant = Color.Black,
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color.Black,
    surfaceContainer = Color.Black,
    surfaceContainerHigh = Color.Black,
    surfaceContainerHighest = Color.Black,
    outline = Color(0xFF46566E),
    outlineVariant = Color(0xFF344258)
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

@Composable
fun AppSyncTheme(themeMode: AppThemeMode, accentColor: String = "cyan", content: @Composable () -> Unit) {
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()
    val dark = when (themeMode) {
        AppThemeMode.OLED, AppThemeMode.DARK -> true
        AppThemeMode.LIGHT -> false
        AppThemeMode.SYSTEM -> systemDark
    }
    val accent = when (accentColor) {
        "purple" -> Color(0xFFB77BFF)
        "green" -> Color(0xFF67D6A3)
        "orange" -> Color(0xFFFFB86B)
        "pink" -> Color(0xFFFF83B8)
        else -> Color(0xFF55C9F2)
    }
    val baseColors = when (themeMode) {
        AppThemeMode.OLED -> AppSyncOledColors
        AppThemeMode.DARK -> AppSyncDarkColors
        AppThemeMode.LIGHT -> LightColors
        AppThemeMode.SYSTEM -> if (dark) AppSyncDarkColors else LightColors
    }
    val colors = baseColors.copy(primary = accent, surfaceTint = accent)
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = view.context.findActivity()?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !dark
            controller.isAppearanceLightNavigationBars = !dark
            window.statusBarColor = android.graphics.Color.TRANSPARENT
            window.navigationBarColor = android.graphics.Color.TRANSPARENT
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
