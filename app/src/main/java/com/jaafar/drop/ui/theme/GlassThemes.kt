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

/**
 * Curated metallic luxury swatches aligned directly with JaafarMusic.
 */
val AccentSwatches: List<Long> = listOf(
    0xFFE3BE72, // Damascus Champagne Gold (Signature)
    0xFFD4A24C, // Antique Royal Gold
    0xFFF2D99B, // Celestial Nur Pearl Gold
    0xFFDFA065, // Oud Amber
    0xFFE5A3B3, // Damask Rose
    0xFF6EE0BA, // Eden Emerald
    0xFF8FD8E8, // Obsidian Titanium Ice
    0xFF7AB2F7  // Atlantic Sapphire
)

/**
 * Returns crisp obsidian ink for bright metallic accents (gold/pearl/emerald)
 * and clean ivory-white for deeper saturated accents (WCAG AA+).
 */
fun onAccentColor(accent: Color): Color {
    val lum = 0.2126f * accent.red + 0.7152f * accent.green + 0.0722f * accent.blue
    return if (lum > 0.44f) Color(0xFF171104) else Color(0xFFFAF5EA)
}

@Composable
fun JaafardropTheme(
    settings: GlassSettings,
    content: @Composable () -> Unit
) {
    val preset = settings.preset
    val accent = Color(settings.activeAccent)
    val onAccent = onAccentColor(accent)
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
            onPrimary = onAccent,
            onBackground = textPrimary,
            onSurface = textPrimary,
            onSurfaceVariant = textSecondary,
            outline = Color(preset.borderHighlight).copy(alpha = 0.28f)
        )
    } else {
        lightColorScheme(
            primary = accent,
            secondary = secondary,
            background = bg,
            surface = Color(preset.bgMid),
            onPrimary = onAccent,
            onBackground = textPrimary,
            onSurface = textPrimary,
            onSurfaceVariant = textSecondary,
            outline = Color(preset.borderHighlight).copy(alpha = 0.45f)
        )
    }

    CompositionLocalProvider(LocalGlassSettings provides settings) {
        MaterialTheme(
            colorScheme = colorScheme,
            content = content
        )
    }
}
