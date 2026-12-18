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
    // Official NoteX — A · Ribbon / Gold coordinated palette tokens
    val MiYellow = Color(0xFFFFC107)
    val MiYellowDeep = Color(0xFFEA9400)
    val MiYellowBright = Color(0xFFFFCA28)
    val MiCharcoal = Color(0xFF1C1C1E)
    val MiCharcoalSurface = Color(0xFF262628)
    val NearWhite = Color(0xFFF7F7F7)
    val SoftBorder = Color(0xFFDFDFE3)
    val MutedSlate = Color(0xFF68686D)
    val DarkBg = Color(0xFF1C1C1E)
    val DarkSurface = Color(0xFF262628)
    val DarkSurfaceVariant = Color(0xFF303033)
    val DarkBorder = Color(0xFF414144)
}

private val LightColors = lightColorScheme(
    primary = NoteXPalette.MiYellow,
    onPrimary = NoteXPalette.MiCharcoal,
    primaryContainer = Color(0xFFFFF3CD),
    onPrimaryContainer = Color(0xFF684300),
    secondary = NoteXPalette.MiYellowDeep,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFF3CD),
    onSecondaryContainer = Color(0xFF684300),
    tertiary = NoteXPalette.MiCharcoal,
    background = NoteXPalette.NearWhite,
    onBackground = NoteXPalette.MiCharcoal,
    surface = Color.White,
    onSurface = NoteXPalette.MiCharcoal,
    surfaceVariant = Color(0xFFEEEEF0),
    onSurfaceVariant = NoteXPalette.MutedSlate,
    outline = NoteXPalette.SoftBorder,
    error = Color(0xFFDC2626)
)

private val DarkColors = darkColorScheme(
    primary = NoteXPalette.MiYellowBright,
    onPrimary = NoteXPalette.MiCharcoal,
    primaryContainer = Color(0xFF57400B),
    onPrimaryContainer = Color(0xFFFFF3CD),
    secondary = NoteXPalette.MiYellow,
    onSecondary = NoteXPalette.MiCharcoal,
    secondaryContainer = Color(0xFF57400B),
    onSecondaryContainer = Color(0xFFFFF3CD),
    tertiary = NoteXPalette.MiYellowBright,
    background = NoteXPalette.DarkBg,
    onBackground = NoteXPalette.NearWhite,
    surface = NoteXPalette.DarkSurface,
    onSurface = NoteXPalette.NearWhite,
    surfaceVariant = NoteXPalette.DarkSurfaceVariant,
    onSurfaceVariant = Color(0xFFC2C2C6),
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
