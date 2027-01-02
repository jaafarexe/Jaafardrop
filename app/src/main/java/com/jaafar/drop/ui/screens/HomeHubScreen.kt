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
    val emerald = Color(0xFF34D399)
    val cyan = Color(0xFF38BDF8)
    val amber = Color(0xFFFFB020)
    val textPrimary = Color(preset.textPrimary)
    val textSecondary = Color(preset.textSecondary)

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

    // Subtle slow breathing halo for the hero orbs (calm visionOS aura)
    val pulse = rememberInfiniteTransition(label = "orb_aura")
    val auraPhase by pulse.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(3600, easing = LinearEasing), RepeatMode.Reverse),
        label = "aura"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 104.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Minimalist Apple Top Header (Brand + subtle 5GHz badge | History + Scan QR)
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
                    color = textPrimary,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.7).sp
                )
                LiquidGlassBadge(
                    text = if (is5GhzLive) "5 GHz" else "Turbo",
                    color = if (is5GhzLive) emerald else accent
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LiquidGlassCard(
                    modifier = Modifier.size(40.dp),
                    cornerRadius = 999.dp,
                    isFloatingGlass = true,
                    contentPadding = PaddingValues(0.dp),
                    onClick = onOpenQrScanner
                ) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.QrCodeScanner, null, tint = textPrimary, modifier = Modifier.size(19.dp))
                    }
                }
                LiquidGlassCard(
                    modifier = Modifier.size(40.dp),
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

        // Dynamic spacing to give the hero orbs luxury breathing room (matching Screenshot 1!)
        Spacer(modifier = Modifier.weight(0.9f))

        // HERO CENTERPIECE: Two Volumetric Liquid Glass Orbs (Send | Receive)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.Top
        ) {
            LuxuryGlassOrb(
                label = strings.sendFiles,
                badge = if (selectedCount > 0) "$selectedCount" else null,
                icon = Icons.AutoMirrored.Rounded.Send,
                topColor = accent,
                bottomColor = Color(0xFF4F46E5),
                auraPhase = auraPhase,
                textPrimary = textPrimary,
                onClick = onStartSendFlow,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(12.dp))
            LuxuryGlassOrb(
                label = strings.receiveFiles,
                badge = null,
                icon = Icons.Rounded.Download,
                topColor = emerald,
                bottomColor = Color(0xFF0EA5E9),
                auraPhase = 1f - auraPhase,
                textPrimary = textPrimary,
                onClick = onStartReceiveFlow,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(38.dp))

        // Unified 3-Column Translucent Glass Dock Card (Connect to PC | Connect to iOS | Invite)
        LiquidGlassCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 28.dp,
            isFloatingGlass = true,
            contentPadding = PaddingValues(vertical = 22.dp, horizontal = 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.Top
            ) {
                DockActionTile(
                    label = strings.connectPc,
                    icon = Icons.Rounded.Computer,
                    tint = Color(0xFF38BDF8),
                    textPrimary = textPrimary,
                    onClick = onConnectPc,
                    modifier = Modifier.weight(1f)
                )
                DockActionTile(
                    label = strings.connectIos,
                    icon = Icons.Rounded.PhoneIphone,
                    tint = if (preset.isDark) Color(0xFFE2E8F0) else Color(0xFF334155),
                    textPrimary = textPrimary,
                    onClick = onConnectIos,
                    modifier = Modifier.weight(1f)
                )
                DockActionTile(
                    label = strings.inviteFriends,
                    icon = Icons.Rounded.PersonAddAlt1,
                    tint = emerald,
                    textPrimary = textPrimary,
                    onClick = onInviteFriends,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Subtle Whisper-Quiet Status Capsule (VPN warning / Permissions / Live 5GHz Link)
        when {
            isVpnActive -> {
                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 20.dp,
                    highlightAccent = amber,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    onClick = onOpenVpnSettings
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Rounded.VpnKey, null, tint = amber, modifier = Modifier.size(18.dp))
                        Text(
                            text = if (isArabic) "VPN مفعل حالياً — اضغط لإيقافه قبل النقل" else "VPN is active — tap to turn off",
                            color = textPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f)
                        )
                        LiquidGlassBadge(text = strings.vpnSettings, color = amber)
                    }
                }
            }

            hasMissingPermissions -> {
                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 20.dp,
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
                            color = textPrimary,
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
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 9.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = null,
                            tint = if (is5GhzLive) emerald else cyan,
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
private fun LuxuryGlassOrb(
    label: String,
    badge: String?,
    icon: ImageVector,
    topColor: Color,
    bottomColor: Color,
    auraPhase: Float,
    textPrimary: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
        label = "orb_scale"
    )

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
            modifier = Modifier.size(118.dp),
            contentAlignment = Alignment.Center
        ) {
            // Outer optical glow ring
            Canvas(modifier = Modifier.fillMaxSize()) {
                val glowRadius = size.minDimension * (0.44f + 0.05f * auraPhase)
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(
                            topColor.copy(alpha = 0.28f + 0.12f * auraPhase),
                            Color.Transparent
                        ),
                        center = center,
                        radius = size.minDimension * 0.52f
                    ),
                    radius = size.minDimension * 0.52f
                )
                drawCircle(
                    color = topColor.copy(alpha = 0.18f),
                    radius = glowRadius,
                    style = Stroke(width = 1.2.dp.toPx())
                )
            }

            // Volumetric Liquid Glass Sphere
            Box(
                modifier = Modifier
                    .size(88.dp)
                    .shadow(
                        elevation = 22.dp,
                        shape = CircleShape,
                        ambientColor = topColor.copy(alpha = 0.55f),
                        spotColor = bottomColor.copy(alpha = 0.65f)
                    )
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(topColor, bottomColor),
                            start = Offset(0f, 0f),
                            end = Offset(220f, 220f)
                        )
                    )
                    .drawBehind {
                        // Top crescent specular lens reflection
                        drawCircle(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.45f),
                                    Color.White.copy(alpha = 0.08f),
                                    Color.Transparent
                                ),
                                startY = 0f,
                                endY = size.height * 0.52f
                            )
                        )
                    }
                    .border(
                        width = 1.3.dp,
                        brush = Brush.verticalGradient(
                            listOf(
                                Color.White.copy(alpha = 0.80f),
                                Color.White.copy(alpha = 0.18f)
                            )
                        ),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = Color.White,
                    modifier = Modifier.size(36.dp)
                )
            }

            if (badge != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 12.dp, end = 12.dp)
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFFF375F))
                        .border(1.5.dp, Color.White, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = badge,
                        color = Color.White,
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
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = (-0.2).sp,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun DockActionTile(
    label: String,
    icon: ImageVector,
    tint: Color,
    textPrimary: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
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
                .background(tint.copy(alpha = 0.14f))
                .border(0.9.dp, tint.copy(alpha = 0.30f), RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(24.dp)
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
