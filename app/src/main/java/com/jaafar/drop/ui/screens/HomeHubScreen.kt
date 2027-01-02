package com.jaafar.drop.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PersonAddAlt1
import androidx.compose.material.icons.rounded.PhoneIphone
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jaafar.drop.data.AppStrings
import com.jaafar.drop.model.AppLanguage
import com.jaafar.drop.model.NetworkTelemetry
import com.jaafar.drop.model.WifiBand
import com.jaafar.drop.network.HotspotSessionInfo
import com.jaafar.drop.ui.theme.LiquidGlassBadge
import com.jaafar.drop.ui.theme.LiquidGlassCard
import com.jaafar.drop.ui.theme.LocalGlassSettings
import com.jaafar.drop.ui.theme.onAccentColor

@Composable
fun HomeHubScreen(
    strings: AppStrings,
    language: AppLanguage,
    deviceName: String,
    telemetry: NetworkTelemetry,
    hotspot: HotspotSessionInfo,
    selectedCount: Int,
    hasMissingPermissions: Boolean,
    isVpnActive: Boolean,
    onRequestPermissions: () -> Unit,
    onOpenVpnSettings: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenQrScanner: () -> Unit,
    onStartSendFlow: () -> Unit,
    onStartReceiveFlow: () -> Unit,
    onConnectPc: () -> Unit,
    onConnectIos: () -> Unit,
    onInviteFriends: () -> Unit
) {
    val isArabic = language == AppLanguage.AR
    val settings = LocalGlassSettings.current
    val preset = settings.preset
    val accent = Color(settings.activeAccent)
    val secondary = Color(preset.secondaryAccent)
    val bronzeDeep = Color(0xFF8A6222)
    val silkIvory = Color(preset.textPrimary)
    val textSecondary = Color(preset.textSecondary)
    val amberWarn = Color(0xFFE8A838)
    val emerald = Color(0xFF56C99E)

    val is5GhzLive = (hotspot.active && hotspot.frequencyMhz >= 4900) ||
        telemetry.band == WifiBand.BAND_5GHZ || telemetry.band == WifiBand.BAND_6GHZ

    val liveBandLabel = when {
        hotspot.active && hotspot.frequencyMhz >= 4900 -> "5 GHz Live"
        telemetry.band == WifiBand.BAND_6GHZ -> "6 GHz"
        telemetry.band == WifiBand.BAND_5GHZ -> "5 GHz"
        telemetry.band == WifiBand.BAND_2_4GHZ -> "2.4 GHz"
        else -> "5 GHz Ready"
    }

    val liveDetail = when {
        hotspot.active && hotspot.frequencyMhz > 0 ->
            "${hotspot.bandLabel} • ${hotspot.frequencyMhz} MHz"
        telemetry.linkSpeedMbps > 0 ->
            "$liveBandLabel • ${telemetry.linkSpeedMbps} Mbps"
        else -> deviceName
    }

    val pulse = rememberInfiniteTransition(label = "royal_orb_aura")
    val auraPhase by pulse.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(4200, easing = LinearEasing), RepeatMode.Reverse),
        label = "aura"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(start = 22.dp, end = 22.dp, top = 16.dp, bottom = 108.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Minimalist Luxury Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = strings.appTitle,
                    color = silkIvory,
                    fontSize = 27.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.6).sp
                )
                LiquidGlassBadge(
                    text = if (is5GhzLive) "5 GHz" else "Royal",
                    color = accent
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                LiquidGlassCard(
                    modifier = Modifier.size(42.dp),
                    cornerRadius = 999.dp,
                    isFloatingGlass = true,
                    contentPadding = PaddingValues(0.dp),
                    onClick = onOpenQrScanner
                ) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.QrCodeScanner, null, tint = silkIvory, modifier = Modifier.size(19.dp))
                    }
                }
                LiquidGlassCard(
                    modifier = Modifier.size(42.dp),
                    cornerRadius = 999.dp,
                    isFloatingGlass = true,
                    contentPadding = PaddingValues(0.dp),
                    onClick = onOpenHistory
                ) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.History, null, tint = accent, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }

        Spacer(modifier = Modifier.weight(0.95f))

        // HERO CENTERPIECE: Sculpted Damascus Gold (Send) + Royal Obsidian Gold-Rimmed (Receive)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.Top
        ) {
            DamascusHeroOrb(
                label = strings.sendFiles,
                subtitle = if (isArabic) "امسح QR للإرسال" else "Scan QR",
                badge = if (selectedCount > 0) "$selectedCount" else null,
                icon = Icons.AutoMirrored.Rounded.Send,
                isSolidGold = true,
                accent = accent,
                secondary = bronzeDeep,
                auraPhase = auraPhase,
                textPrimary = silkIvory,
                textSecondary = textSecondary,
                onClick = onStartSendFlow,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(12.dp))
            DamascusHeroOrb(
                label = strings.receiveFiles,
                subtitle = if (isArabic) "اعرض رمز QR" else "Show QR",
                badge = null,
                icon = Icons.Rounded.Download,
                isSolidGold = false,
                accent = accent,
                secondary = secondary,
                auraPhase = 1f - auraPhase,
                textPrimary = silkIvory,
                textSecondary = textSecondary,
                onClick = onStartReceiveFlow,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(42.dp))

        // Unified 3-Column Obsidian-Gold Smoked Glass Dock (PC | iOS | Invite)
        LiquidGlassCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 30.dp,
            isFloatingGlass = true,
            contentPadding = PaddingValues(vertical = 22.dp, horizontal = 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                LuxuryDockTile(
                    label = strings.connectPc,
                    icon = Icons.Rounded.Computer,
                    tint = accent,
                    textPrimary = silkIvory,
                    onClick = onConnectPc,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .width(0.8.dp)
                        .height(48.dp)
                        .background(accent.copy(alpha = 0.16f))
                )
                LuxuryDockTile(
                    label = strings.connectIos,
                    icon = Icons.Rounded.PhoneIphone,
                    tint = if (preset.isDark) Color(0xFFEEE2C8) else Color(0xFF5A4319),
                    textPrimary = silkIvory,
                    onClick = onConnectIos,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .width(0.8.dp)
                        .height(48.dp)
                        .background(accent.copy(alpha = 0.16f))
                )
                LuxuryDockTile(
                    label = strings.inviteFriends,
                    icon = Icons.Rounded.PersonAddAlt1,
                    tint = secondary,
                    textPrimary = silkIvory,
                    onClick = onInviteFriends,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        // Whisper-Quiet Status Capsule (VPN warning / Permissions / Live 5GHz Link)
        when {
            isVpnActive -> {
                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 22.dp,
                    highlightAccent = amberWarn,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    onClick = onOpenVpnSettings
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Rounded.VpnKey, null, tint = amberWarn, modifier = Modifier.size(18.dp))
                        Text(
                            text = if (isArabic) "VPN مفعل — اضغط لإيقافه قبل النقل" else "VPN is active — tap to disable",
                            color = silkIvory,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f)
                        )
                        LiquidGlassBadge(text = strings.vpnSettings, color = amberWarn)
                    }
                }
            }

            hasMissingPermissions -> {
                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 22.dp,
                    highlightAccent = accent,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    onClick = onRequestPermissions
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Rounded.Security, null, tint = accent, modifier = Modifier.size(18.dp))
                        Text(
                            text = strings.permissionsNeededTitle,
                            color = silkIvory,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f)
                        )
                        LiquidGlassBadge(text = strings.grantPermissions, color = accent)
                    }
                }
            }

            else -> {
                LiquidGlassCard(
                    cornerRadius = 999.dp,
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 9.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = null,
                            tint = if (is5GhzLive) emerald else accent,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = liveDetail,
                            color = textSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.weight(1.35f))
    }
}

@Composable
private fun DamascusHeroOrb(
    label: String,
    subtitle: String,
    badge: String?,
    icon: ImageVector,
    isSolidGold: Boolean,
    accent: Color,
    secondary: Color,
    auraPhase: Float,
    textPrimary: Color,
    textSecondary: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val preset = LocalGlassSettings.current.preset
    val haptic = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
        label = "luxury_orb_scale"
    )

    val champagneTop = Color(
        red = (accent.red * 0.72f + 0.28f).coerceIn(0f, 1f),
        green = (accent.green * 0.74f + 0.24f).coerceIn(0f, 1f),
        blue = (accent.blue * 0.75f + 0.20f).coerceIn(0f, 1f)
    )
    val orbBrush = if (isSolidGold) {
        Brush.linearGradient(
            colors = listOf(champagneTop, accent, secondary),
            start = Offset(0f, 0f),
            end = Offset(230f, 230f)
        )
    } else {
        Brush.linearGradient(
            colors = if (preset.isDark) {
                listOf(Color(0xFF282013), Color(0xFF14100A), Color(0xFF0A0805))
            } else {
                listOf(Color(0xFFFFFCF5), Color(0xFFF3E8D0))
            },
            start = Offset(0f, 0f),
            end = Offset(220f, 220f)
        )
    }
    val iconTint = if (isSolidGold) onAccentColor(accent) else accent
    val rimBrush = if (isSolidGold) {
        Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.78f), secondary.copy(alpha = 0.45f)))
    } else {
        Brush.linearGradient(listOf(accent.copy(alpha = 0.92f), accent.copy(alpha = 0.30f), accent.copy(alpha = 0.72f)))
    }

    Column(
        modifier = modifier
            .scale(scale)
            .clickable(interactionSource = interaction, indication = null) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier.size(126.dp),
            contentAlignment = Alignment.Center
        ) {
            // Double subtle Damascus halo ring
            Canvas(modifier = Modifier.fillMaxSize()) {
                val outerR = size.minDimension * (0.45f + 0.045f * auraPhase)
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(
                            accent.copy(alpha = (if (isSolidGold) 0.28f else 0.18f) + 0.08f * auraPhase),
                            Color.Transparent
                        ),
                        center = center,
                        radius = size.minDimension * 0.52f
                    ),
                    radius = size.minDimension * 0.52f
                )
                drawCircle(
                    color = accent.copy(alpha = 0.20f),
                    radius = outerR,
                    style = Stroke(width = 1.dp.toPx())
                )
                drawCircle(
                    color = accent.copy(alpha = 0.10f),
                    radius = outerR + 6.dp.toPx(),
                    style = Stroke(width = 0.7.dp.toPx())
                )
            }

            // Sculpted 3D Glass / Forged Gold Sphere
            Box(
                modifier = Modifier
                    .size(94.dp)
                    .shadow(
                        elevation = 24.dp,
                        shape = CircleShape,
                        ambientColor = accent.copy(alpha = if (isSolidGold) 0.48f else 0.26f),
                        spotColor = Color.Black.copy(alpha = 0.75f)
                    )
                    .clip(CircleShape)
                    .background(orbBrush)
                    .drawBehind {
                        drawCircle(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = if (isSolidGold) 0.36f else 0.14f),
                                    Color.Transparent
                                ),
                                startY = 0f,
                                endY = size.height * 0.48f
                            )
                        )
                    }
                    .border(width = if (isSolidGold) 1.3.dp else 1.7.dp, brush = rimBrush, shape = CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = iconTint,
                    modifier = Modifier.size(38.dp)
                )
            }

            if (badge != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 12.dp, end = 12.dp)
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF171104))
                        .border(1.4.dp, accent, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = badge,
                        color = accent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Spacer(Modifier.height(6.dp))
        Text(
            text = label,
            color = textPrimary,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.2).sp,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = subtitle,
            color = textSecondary,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun LuxuryDockTile(
    label: String,
    icon: ImageVector,
    tint: Color,
    textPrimary: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val preset = LocalGlassSettings.current.preset
    val haptic = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
        label = "dock_scale"
    )

    Column(
        modifier = modifier
            .scale(scale)
            .clip(RoundedCornerShape(18.dp))
            .clickable(interactionSource = interaction, indication = null) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(50.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(
                    if (preset.isDark) Brush.linearGradient(listOf(tint.copy(alpha = 0.20f), Color(0xFF141009)))
                    else Brush.linearGradient(listOf(tint.copy(alpha = 0.16f), tint.copy(alpha = 0.08f)))
                )
                .border(0.9.dp, tint.copy(alpha = 0.42f), RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(23.dp)
            )
        }
        Text(
            text = label,
            color = textPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}
