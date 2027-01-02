package com.jaafar.drop.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jaafar.drop.data.AppStrings
import com.jaafar.drop.model.AppLanguage
import com.jaafar.drop.model.GlassSettings
import com.jaafar.drop.model.GlassThemePreset
import com.jaafar.drop.ui.theme.AccentSwatches
import com.jaafar.drop.ui.theme.DamascusGuillocheFiligree
import com.jaafar.drop.ui.theme.LiquidGlassBadge
import com.jaafar.drop.ui.theme.LiquidGlassButton
import com.jaafar.drop.ui.theme.LiquidGlassCard
import com.jaafar.drop.ui.theme.LocalGlassSettings
import com.jaafar.drop.ui.theme.onAccentColor
import androidx.compose.material3.SwitchDefaults
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.TextStyle
import kotlin.math.roundToInt

@Composable
fun ThemeStudioScreen(
    strings: AppStrings,
    language: AppLanguage,
    deviceName: String,
    glassSettings: GlassSettings,
    onSelectPreset: (GlassThemePreset) -> Unit,
    onUpdateSettings: ((GlassSettings) -> GlassSettings) -> Unit,
    onToggleLanguage: () -> Unit,
    onSaveDeviceName: (String) -> Unit
) {
    val isArabic = language == AppLanguage.AR
    val settings = LocalGlassSettings.current
    val preset = settings.preset
    val accent = Color(settings.activeAccent)
    val textPrimary = Color(preset.textPrimary)
    val textSecondary = Color(preset.textSecondary)

    var nameInput by remember(deviceName) { mutableStateOf(deviceName) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 115.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            LiquidGlassCard(cornerRadius = 26.dp, isFloatingGlass = true, contentPadding = PaddingValues(18.dp)) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    DamascusGuillocheFiligree(
                        accent = accent,
                        modifier = Modifier
                            .size(136.dp)
                            .align(Alignment.CenterStart),
                        intensity = 0.85f,
                        showStarRosette = true
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(62.dp)
                                .clip(CircleShape)
                                .border(0.9.dp, accent.copy(alpha = 0.34f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            androidx.compose.foundation.Image(
                                painter = androidx.compose.ui.res.painterResource(id = com.jaafar.drop.R.drawable.brand_emblem),
                                contentDescription = "Jaafardrop",
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(CircleShape)
                                    .border(1.4.dp, accent.copy(alpha = 0.85f), CircleShape)
                            )
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "ROYAL EDITION • V2.2",
                                color = accent.copy(alpha = 0.90f),
                                fontSize = 9.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 1.4.sp,
                                style = TextStyle(fontFeatureSettings = "tnum")
                            )
                            Text(
                                text = deviceName,
                                color = textPrimary,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = strings.themeStudioTitle,
                                color = textSecondary,
                                fontSize = 12.sp
                            )
                        }
                        LiquidGlassBadge(text = "5 GHz", color = accent)
                    }
                }
            }
        }

        // 8 Luxury Liquid Glass Theme Presets
        item {
            LiquidGlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(strings.themePresets, color = textPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    val presets = GlassThemePreset.entries
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (rowIndex in 0 until presets.size step 2) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                for (col in 0..1) {
                                    val idx = rowIndex + col
                                    if (idx < presets.size) {
                                        val itemPreset = presets[idx]
                                        val selected = itemPreset == preset
                                        ThemePresetTile(
                                            preset = itemPreset,
                                            isArabic = isArabic,
                                            selected = selected,
                                            onClick = { onSelectPreset(itemPreset) },
                                            modifier = Modifier.weight(1f)
                                        )
                                    } else {
                                        Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Custom Accent Color Swatches
        item {
            LiquidGlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(strings.accentColor, color = textPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AccentSwatches.forEach { argb ->
                            val col = Color(argb)
                            val selected = settings.activeAccent == argb
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(col)
                                    .border(
                                        width = if (selected) 2.5.dp else 1.dp,
                                        color = if (selected) Color.White else Color.White.copy(alpha = 0.35f),
                                        shape = CircleShape
                                    )
                                    .clickable {
                                        onUpdateSettings { it.copy(customAccentArgb = argb) }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                if (selected) {
                                    Icon(
                                        Icons.Rounded.Check,
                                        null,
                                        tint = com.jaafar.drop.ui.theme.onAccentColor(col),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Liquid Glass Sliders
        item {
            LiquidGlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Tune, null, tint = accent, modifier = Modifier.size(18.dp))
                        Text(
                            text = if (isArabic) "خصائص الزجاج السائل (Liquid Glass)" else "Liquid Glass Physics",
                            color = textPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }

                    GlassSliderRow(
                        label = strings.glassOpacity,
                        valueText = "${(glassSettings.glassOpacity * 100).roundToInt()}%",
                        value = glassSettings.glassOpacity,
                        range = 0.40f..0.95f,
                        accent = accent,
                        textPrimary = textPrimary,
                        textSecondary = textSecondary,
                        onValueChange = { v -> onUpdateSettings { it.copy(glassOpacity = v) } }
                    )

                    GlassSliderRow(
                        label = strings.glassBlur,
                        valueText = "${glassSettings.blurIntensity.roundToInt()} dp",
                        value = glassSettings.blurIntensity,
                        range = 4f..40f,
                        accent = accent,
                        textPrimary = textPrimary,
                        textSecondary = textSecondary,
                        onValueChange = { v -> onUpdateSettings { it.copy(blurIntensity = v) } }
                    )

                    GlassSliderRow(
                        label = strings.specularGlow,
                        valueText = "${(glassSettings.specularStrength * 100).roundToInt()}%",
                        value = glassSettings.specularStrength,
                        range = 0.1f..1.0f,
                        accent = accent,
                        textPrimary = textPrimary,
                        textSecondary = textSecondary,
                        onValueChange = { v -> onUpdateSettings { it.copy(specularStrength = v) } }
                    )

                    GlassSliderRow(
                        label = strings.cornerRadius,
                        valueText = "${glassSettings.cornerRadiusDp.roundToInt()} dp",
                        value = glassSettings.cornerRadiusDp,
                        range = 14f..36f,
                        accent = accent,
                        textPrimary = textPrimary,
                        textSecondary = textSecondary,
                        onValueChange = { v -> onUpdateSettings { it.copy(cornerRadiusDp = v) } }
                    )

                    val switchColors = SwitchDefaults.colors(
                        checkedThumbColor = onAccentColor(accent),
                        checkedTrackColor = accent,
                        checkedBorderColor = accent,
                        uncheckedThumbColor = textSecondary,
                        uncheckedTrackColor = if (preset.isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.08f),
                        uncheckedBorderColor = accent.copy(alpha = 0.28f)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(strings.animateBackground, color = textPrimary, fontSize = 13.sp)
                        Switch(
                            checked = glassSettings.animateBackdrop,
                            onCheckedChange = { checked ->
                                onUpdateSettings { it.copy(animateBackdrop = checked) }
                            },
                            colors = switchColors
                        )
                    }
                }
            }
        }

        // Turbo 5GHz & Parallel Streams Tuning + Language + Device Name
        item {
            val switchColors = SwitchDefaults.colors(
                checkedThumbColor = onAccentColor(accent),
                checkedTrackColor = accent,
                checkedBorderColor = accent,
                uncheckedThumbColor = textSecondary,
                uncheckedTrackColor = if (preset.isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.08f),
                uncheckedBorderColor = accent.copy(alpha = 0.28f)
            )
            LiquidGlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = if (isArabic) "إعدادات السرعة والهوية" else "Turbo Engine & Identity",
                        color = textPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )

                    GlassSliderRow(
                        label = strings.parallelStreamsLabel,
                        valueText = "${glassSettings.parallelStreams}x TCP",
                        value = glassSettings.parallelStreams.toFloat(),
                        range = 1f..8f,
                        steps = 6,
                        accent = Color(0xFF56C99E),
                        textPrimary = textPrimary,
                        textSecondary = textSecondary,
                        onValueChange = { v ->
                            onUpdateSettings { it.copy(parallelStreams = v.roundToInt().coerceIn(1, 8)) }
                        }
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(strings.prefer5GhzLabel, color = textPrimary, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        Switch(
                            checked = glassSettings.prefer5GhzBand,
                            onCheckedChange = { checked ->
                                onUpdateSettings { it.copy(prefer5GhzBand = checked) }
                            },
                            colors = switchColors
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(strings.autoBrightnessLabel, color = textPrimary, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        Switch(
                            checked = glassSettings.autoBoostBrightnessOnReceive,
                            onCheckedChange = { checked ->
                                onUpdateSettings { it.copy(autoBoostBrightnessOnReceive = checked) }
                            },
                            colors = switchColors
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(strings.languageLabel, color = textPrimary, fontSize = 13.sp)
                        LiquidGlassButton(
                            text = if (isArabic) "العربية ⇄ English" else "English ⇄ العربية",
                            icon = Icons.Rounded.Language,
                            isPrimary = false,
                            onClick = onToggleLanguage
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = nameInput,
                            onValueChange = { nameInput = it },
                            label = { Text(strings.deviceNameLabel, fontSize = 12.sp) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        LiquidGlassButton(
                            text = if (isArabic) "حفظ" else "Save",
                            onClick = { onSaveDeviceName(nameInput) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ThemePresetTile(
    preset: GlassThemePreset,
    isArabic: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(18.dp)
    val accent = Color(preset.defaultAccent)
    val borderBrush = if (selected) {
        Brush.linearGradient(
            colors = listOf(accent, accent.copy(alpha = 0.25f), accent.copy(alpha = 0.78f)),
            start = Offset.Zero,
            end = Offset(240f, 160f)
        )
    } else {
        Brush.linearGradient(
            colors = listOf(Color.White.copy(alpha = 0.28f), Color.White.copy(alpha = 0.08f))
        )
    }
    Box(
        modifier = modifier
            .clip(shape)
            .background(Brush.linearGradient(listOf(Color(preset.bgTop), Color(preset.bgMid))))
            .border(
                width = if (selected) 1.6.dp else 0.9.dp,
                brush = borderBrush,
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(12.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(Modifier.size(14.dp).clip(CircleShape).background(Color(preset.blob1)))
                    Box(Modifier.size(14.dp).clip(CircleShape).background(Color(preset.blob2)))
                    Box(Modifier.size(14.dp).clip(CircleShape).background(accent))
                }
                if (selected) {
                    LiquidGlassBadge(text = "✓", color = accent)
                }
            }
            Text(
                text = if (isArabic) preset.nameAr else preset.nameEn,
                color = Color(preset.textPrimary),
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun GlassSliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    accent: Color,
    textPrimary: Color,
    textSecondary: Color,
    steps: Int = 0,
    onValueChange: (Float) -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, color = textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            Text(
                text = valueText,
                color = accent,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                style = TextStyle(fontFeatureSettings = "tnum")
            )
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            steps = steps,
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = textSecondary.copy(alpha = 0.25f)
            )
        )
    }
}
