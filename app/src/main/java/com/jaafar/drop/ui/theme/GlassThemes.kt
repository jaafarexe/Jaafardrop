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
    0xFF007AFF, // Apple System Blue
    0xFF5E5CE6, // Apple Indigo
    0xFF34C759, // Apple Emerald
    0xFF0D9488, // Deep Teal
    0xFFAF52DE, // Apple Purple
    0xFFFF375F, // Apple Rose
    0xFFFF9F0A, // Apple Amber
    0xFF38BDF8  // Sky Cyan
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
            onPrimary = Color.White,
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
