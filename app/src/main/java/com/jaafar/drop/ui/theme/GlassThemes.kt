package com.jaafar.drop.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.jaafar.drop.model.GlassSettings

val LocalGlassSettings = staticCompositionLocalOf { GlassSettings() }

val AccentSwatches: List<Long> = listOf(
    0xFF38BDF8, // Sky Cyan
    0xFFA855F7, // Electric Violet
    0xFF34D399, // Neon Emerald
    0xFFFB7185, // Rose Coral
    0xFFFBBF24, // Solar Amber
    0xFF60A5FA, // Glacier Blue
    0xFFE879F9, // Aurora Magenta
    0xFFF4F4F5  // Platinum
)

@Composable
fun JaafardropTheme(
    settings: GlassSettings,
    content: @Composable () -> Unit
) {
    val preset = settings.preset
    val accent = Color(settings.activeAccent)
    val secondary = Color(preset.secondaryAccent)
    val bg = Color(preset.bgTop)
    val textPrimary = Color(preset.textPrimary)
    val textSecondary = Color(preset.textSecondary)

    val colorScheme = if (preset.isDark) {
        darkColorScheme(
            primary = accent,
            secondary = secondary,
            background = bg,
            surface = Color(preset.bgMid),
            onPrimary = Color(0xFF06101B),
            onBackground = textPrimary,
            onSurface = textPrimary,
            onSurfaceVariant = textSecondary
        )
    } else {
        lightColorScheme(
            primary = accent,
            secondary = secondary,
            background = bg,
            surface = Color(preset.bgMid),
            onPrimary = Color.White,
            onBackground = textPrimary,
            onSurface = textPrimary,
            onSurfaceVariant = textSecondary
        )
    }

    CompositionLocalProvider(LocalGlassSettings provides settings) {
        MaterialTheme(
            colorScheme = colorScheme,
            content = content
        )
    }
}
