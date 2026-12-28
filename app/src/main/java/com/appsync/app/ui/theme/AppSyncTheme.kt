package com.appsync.app.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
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
        AppThemeMode.OLED, AppThemeMode.DARK, AppThemeMode.CYBERPUNK -> true
        AppThemeMode.LIGHT -> false
        AppThemeMode.SYSTEM -> systemDark
    }
    val accent = when (accentColor) {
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
    val cyberpunkColors = darkColorScheme(
        primary = Color(0xFFFF3EC8), onPrimary = Color(0xFF24001C),
        primaryContainer = Color(0xFF57104C), onPrimaryContainer = Color(0xFFFFD7F5),
        secondary = Color(0xFF35E7FF), onSecondary = Color(0xFF00252B),
        secondaryContainer = Color(0xFF064653), onSecondaryContainer = Color(0xFFC7F8FF),
        tertiary = Color(0xFFB78CFF), tertiaryContainer = Color(0xFF39245F),
        onTertiaryContainer = Color(0xFFE9DFFF),
        background = Color(0xFF090512), onBackground = Color(0xFFFFF1FC),
        surface = Color(0xFF11091D), onSurface = Color(0xFFFFF1FC),
        surfaceVariant = Color(0xFF1C102B), onSurfaceVariant = Color(0xFFE2CDEB),
        outline = Color(0xFF69416F), outlineVariant = Color(0xFF3B2648),
        surfaceTint = Color(0xFFFF3EC8)
    )
    val baseColors = when (themeMode) {
        AppThemeMode.OLED -> AppSyncOledColors
        AppThemeMode.DARK -> AppSyncDarkColors
        AppThemeMode.LIGHT -> LightColors
        AppThemeMode.SYSTEM -> if (dark) AppSyncDarkColors else LightColors
        AppThemeMode.CYBERPUNK -> cyberpunkColors
    }
    val colors = baseColors.copy(primary = accent, surfaceTint = accent, onPrimary = if (dark) Color(0xFF001F2B) else Color.White)
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = view.context.findActivity()?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !dark
            controller.isAppearanceLightNavigationBars = !dark
            window.statusBarColor = android.graphics.Color.TRANSPARENT
            window.navigationBarColor = android.graphics.Color.TRANSPARENT
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                window.isStatusBarContrastEnforced = false
                window.isNavigationBarContrastEnforced = false
            }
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
