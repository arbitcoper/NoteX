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
    val MidnightNavy = Color(0xFF04143B)
    val DeepNavy = Color(0xFF081D4F)
    val ElectricBlue = Color(0xFF0560F7)
    val BrightCyan = Color(0xFF00D7EF)
    val NearWhite = Color(0xFFF7F9FD)
    val SoftBorder = Color(0xFFE2E8F5)
    val MutedSlate = Color(0xFF64748B)
    val DarkBg = Color(0xFF070D1B)
    val DarkSurface = Color(0xFF0F172A)
    val DarkSurfaceVariant = Color(0xFF17223B)
    val DarkBorder = Color(0xFF243252)
}

private val LightColors = lightColorScheme(
    primary = NoteXPalette.ElectricBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCEBFF),
    onPrimaryContainer = NoteXPalette.MidnightNavy,
    secondary = Color(0xFF0099B8),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD4F6FD),
    onSecondaryContainer = NoteXPalette.MidnightNavy,
    tertiary = NoteXPalette.MidnightNavy,
    background = NoteXPalette.NearWhite,
    onBackground = Color(0xFF0F172A),
    surface = Color.White,
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFEDF2FA),
    onSurfaceVariant = Color(0xFF475569),
    outline = NoteXPalette.SoftBorder,
    error = Color(0xFFDC2626)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF3B82F6),
    onPrimary = Color.White,
    primaryContainer = Color(0xFF102A63),
    onPrimaryContainer = Color(0xFFDCEBFF),
    secondary = NoteXPalette.BrightCyan,
    onSecondary = NoteXPalette.MidnightNavy,
    secondaryContainer = Color(0xFF0C364A),
    onSecondaryContainer = Color(0xFFCFF7FE),
    tertiary = NoteXPalette.BrightCyan,
    background = NoteXPalette.DarkBg,
    onBackground = Color(0xFFF1F5F9),
    surface = NoteXPalette.DarkSurface,
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = NoteXPalette.DarkSurfaceVariant,
    onSurfaceVariant = Color(0xFF94A3B8),
    outline = NoteXPalette.DarkBorder,
    error = Color(0xFFF87171)
)

private val NoteXTypography = Typography(
    headlineMedium = TextStyle(fontWeight = FontWeight.Bold, fontSize = 24.sp, lineHeight = 30.sp),
    titleLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 19.sp, lineHeight = 25.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp),
    bodyLarge = TextStyle(fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 22.sp),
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
