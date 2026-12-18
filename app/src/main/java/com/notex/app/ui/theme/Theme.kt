package com.notex.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.notex.app.model.ThemeMode

object NoteXPalette {
    // Exact Xiaomi / HyperOS Notes Golden Yellow Palette
    val MiYellow = Color(0xFFFFAD08)
    val MiYellowDeep = Color(0xFFE68900)
    val MiYellowBright = Color(0xFFFFD54F)
    val MiCharcoal = Color(0xFF17130B)
    val MiCharcoalSurface = Color(0xFF241E12)
    val NearWhite = Color(0xFFF7F7F7)
    val SoftBorder = Color(0xFFE8E6DF)
    val MutedSlate = Color(0xFF78716C)
    val DarkBg = Color(0xFF0D0D0D)
    val DarkSurface = Color(0xFF181818)
    val DarkSurfaceVariant = Color(0xFF242424)
    val DarkBorder = Color(0xFF2E2C26)
}

private val LightColors = lightColorScheme(
    primary = NoteXPalette.MiYellow,
    onPrimary = Color(0xFF1A1405),
    primaryContainer = Color(0xFFFFF1C7),
    onPrimaryContainer = Color(0xFF2B1E00),
    secondary = NoteXPalette.MiYellowDeep,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFF8E1),
    onSecondaryContainer = Color(0xFF2B1E00),
    tertiary = NoteXPalette.MiCharcoal,
    background = NoteXPalette.NearWhite,
    onBackground = Color(0xFF1A1A1A),
    surface = Color.White,
    onSurface = Color(0xFF1A1A1A),
    surfaceVariant = Color(0xFFEFEDE6),
    onSurfaceVariant = Color(0xFF57534E),
    outline = NoteXPalette.SoftBorder,
    error = Color(0xFFDC2626)
)

private val DarkColors = darkColorScheme(
    primary = NoteXPalette.MiYellow,
    onPrimary = Color(0xFF1A1405),
    primaryContainer = Color(0xFF3A2B05),
    onPrimaryContainer = Color(0xFFFFE69C),
    secondary = NoteXPalette.MiYellowBright,
    onSecondary = Color(0xFF1A1405),
    secondaryContainer = Color(0xFF2E240B),
    onSecondaryContainer = Color(0xFFFFE69C),
    tertiary = NoteXPalette.MiYellowBright,
    background = NoteXPalette.DarkBg,
    onBackground = Color(0xFFF5F5F4),
    surface = NoteXPalette.DarkSurface,
    onSurface = Color(0xFFF5F5F4),
    surfaceVariant = NoteXPalette.DarkSurfaceVariant,
    onSurfaceVariant = Color(0xFFA8A29E),
    outline = NoteXPalette.DarkBorder,
    error = Color(0xFFF87171)
)

private val NoteXTypography = Typography(
    headlineMedium = TextStyle(fontWeight = FontWeight.Bold, fontSize = 24.sp, lineHeight = 30.sp),
    titleLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 19.sp, lineHeight = 25.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp),
    bodyLarge = TextStyle(fontWeight = FontWeight.Normal, fontSize = 15.5.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontWeight = FontWeight.Normal, fontSize = 13.5.sp, lineHeight = 19.sp),
    labelMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp)
)

@Composable
fun NoteXTheme(
    themeMode: ThemeMode,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    MaterialTheme(
        colorScheme = if (isDark) DarkColors else LightColors,
        typography = NoteXTypography,
        content = content
    )
}
