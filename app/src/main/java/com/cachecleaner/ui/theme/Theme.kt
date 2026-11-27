package com.cachecleaner.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.cachecleaner.data.ThemeMode

/** Brand colors, shared with the launcher icon. */
object Brand {
    /** The icon tile; dark-mode cards use it too. */
    val Midnight = Color(0xFF1B1F3B)
    /** The icon's accent; the primary color in dark mode. */
    val Indigo = Color(0xFF8C96F0)
    /** A deeper indigo with enough contrast on white, the primary color in light mode. */
    val DeepIndigo = Color(0xFF4553C2)
}

private val LightColors = lightColorScheme(
    primary = Brand.DeepIndigo,
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFDFE1FF),
    onPrimaryContainer = Color(0xFF0B1660),
    inversePrimary = Brand.Indigo,
    secondary = Color(0xFF585D7A),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE1E3FB),
    onSecondaryContainer = Brand.Midnight,
    tertiary = Color(0xFF8A5A00),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFDDB0),
    onTertiaryContainer = Color(0xFF2C1800),
    background = Color(0xFFF8F8FF),
    onBackground = Color(0xFF181A2C),
    surface = Color(0xFFF8F8FF),
    onSurface = Color(0xFF181A2C),
    surfaceVariant = Color(0xFFE2E3F2),
    onSurfaceVariant = Color(0xFF474A60),
    outline = Color(0xFF777A92),
    outlineVariant = Color(0xFFC6C8DC),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF0F1FD),
    surfaceContainer = Color(0xFFEAEBF9),
    surfaceContainerHigh = Color(0xFFE3E5F5),
    surfaceContainerHighest = Color(0xFFDDDFF1),
)

// Midnight surfaces with the icon's indigo as the accent.
private val DarkColors = darkColorScheme(
    primary = Brand.Indigo,
    onPrimary = Color(0xFF0F1550),
    primaryContainer = Color(0xFF2E3679),
    onPrimaryContainer = Color(0xFFDFE1FF),
    inversePrimary = Brand.DeepIndigo,
    secondary = Color(0xFFC3C6E8),
    onSecondary = Color(0xFF2A2E4C),
    secondaryContainer = Color(0xFF2B3157),
    onSecondaryContainer = Color(0xFFDFE1FF),
    tertiary = Color(0xFFFFB95C),
    onTertiary = Color(0xFF482A00),
    tertiaryContainer = Color(0xFF66400A),
    onTertiaryContainer = Color(0xFFFFDDB0),
    background = Color(0xFF121429),
    onBackground = Color(0xFFE3E3F6),
    surface = Color(0xFF121429),
    onSurface = Color(0xFFE3E3F6),
    surfaceVariant = Color(0xFF30355A),
    onSurfaceVariant = Color(0xFFC4C6DE),
    outline = Color(0xFF8E91AB),
    outlineVariant = Color(0xFF3A3F65),
    surfaceContainerLowest = Color(0xFF0C0E1F),
    surfaceContainerLow = Brand.Midnight,
    surfaceContainer = Color(0xFF1F2342),
    surfaceContainerHigh = Color(0xFF272C4E),
    surfaceContainerHighest = Color(0xFF30355A),
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun isDark(theme: ThemeMode): Boolean = when (theme) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

@Composable
fun CacheCleanerTheme(dark: Boolean, dynamicColor: Boolean, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val colors = when {
        dynamicColor && Build.VERSION.SDK_INT >= 31 ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> DarkColors
        else -> LightColors
    }
    MaterialTheme(colorScheme = colors, shapes = AppShapes, content = content)
}
