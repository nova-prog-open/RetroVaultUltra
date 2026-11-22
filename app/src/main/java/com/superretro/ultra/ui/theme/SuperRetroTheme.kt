package com.superretro.ultra.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.superretro.ultra.domain.model.RetroThemePreset

data class SuperRetroPalette(
    val preset: RetroThemePreset,
    val background: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val primary: Color,
    val secondary: Color,
    val tertiary: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val borderGlow: Color
)

val LocalSuperRetroPalette = staticCompositionLocalOf {
    paletteFromPreset(RetroThemePreset.SNES_USA)
}

fun paletteFromPreset(preset: RetroThemePreset): SuperRetroPalette {
    val primary = Color(preset.primaryHex)
    return SuperRetroPalette(
        preset = preset,
        background = Color(preset.backgroundHex),
        surface = Color(preset.surfaceHex),
        surfaceElevated = Color(preset.surfaceElevatedHex),
        primary = primary,
        secondary = Color(preset.secondaryHex),
        tertiary = Color(preset.tertiaryHex),
        textPrimary = Color(preset.textPrimaryHex),
        textSecondary = Color(preset.textSecondaryHex),
        borderGlow = primary.copy(alpha = 0.48f)
    )
}

private val RetroTypography = Typography(
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 24.sp,
        letterSpacing = 0.4.sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 19.sp,
        letterSpacing = 0.25.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 14.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Bold,
        fontSize = 11.sp,
        letterSpacing = 0.5.sp
    )
)

@Composable
fun SuperRetroTheme(
    preset: RetroThemePreset,
    content: @Composable () -> Unit
) {
    val palette = paletteFromPreset(preset)
    val colorScheme = darkColorScheme(
        primary = palette.primary,
        secondary = palette.secondary,
        tertiary = palette.tertiary,
        background = palette.background,
        surface = palette.surface,
        surfaceVariant = palette.surfaceElevated,
        onPrimary = Color.White,
        onSecondary = Color.White,
        onBackground = palette.textPrimary,
        onSurface = palette.textPrimary,
        onSurfaceVariant = palette.textSecondary
    )

    CompositionLocalProvider(LocalSuperRetroPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = RetroTypography,
            content = content
        )
    }
}
