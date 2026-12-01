package com.superretro.ultra.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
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
    val borderGlow: Color,
    val onPrimary: Color,
    val outline: Color
)

val LocalSuperRetroPalette = staticCompositionLocalOf {
    paletteFromPreset(RetroThemePreset.CLASSICBOY_GOLD)
}

fun paletteFromPreset(preset: RetroThemePreset): SuperRetroPalette {
    val primary = Color(preset.primaryHex)
    val textSecondary = Color(preset.textSecondaryHex)
    return SuperRetroPalette(
        preset = preset,
        background = Color(preset.backgroundHex),
        surface = Color(preset.surfaceHex),
        surfaceElevated = Color(preset.surfaceElevatedHex),
        primary = primary,
        secondary = Color(preset.secondaryHex),
        tertiary = Color(preset.tertiaryHex),
        textPrimary = Color(preset.textPrimaryHex),
        textSecondary = textSecondary,
        borderGlow = primary.copy(alpha = 0.48f),
        onPrimary = if (primary.luminance() > 0.45f) Color(0xFF0D1117) else Color.White,
        outline = textSecondary.copy(alpha = 0.24f)
    )
}

private val RetroTypography = Typography(
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 22.sp,
        letterSpacing = 0.3.sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        letterSpacing = 0.2.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.5.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 13.5.sp
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 12.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 11.sp,
        letterSpacing = 0.4.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 10.5.sp,
        letterSpacing = 0.3.sp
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
        onPrimary = palette.onPrimary,
        secondary = palette.secondary,
        onSecondary = Color(0xFF0D1117),
        tertiary = palette.tertiary,
        onTertiary = Color(0xFF0D1117),
        background = palette.background,
        onBackground = palette.textPrimary,
        surface = palette.surface,
        onSurface = palette.textPrimary,
        surfaceVariant = palette.surfaceElevated,
        onSurfaceVariant = palette.textSecondary,
        surfaceContainer = palette.surface,
        surfaceContainerHigh = palette.surfaceElevated,
        surfaceContainerLow = palette.background,
        secondaryContainer = palette.primary.copy(alpha = 0.22f),
        onSecondaryContainer = palette.textPrimary,
        outline = palette.outline,
        outlineVariant = palette.outline.copy(alpha = 0.5f)
    )

    CompositionLocalProvider(LocalSuperRetroPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = RetroTypography,
            content = content
        )
    }
}
