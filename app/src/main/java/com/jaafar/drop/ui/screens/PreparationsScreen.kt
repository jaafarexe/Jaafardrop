package com.jaafar.drop.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.jaafar.drop.data.AppStrings
import com.jaafar.drop.model.AppLanguage
import com.jaafar.drop.model.SessionRole
import com.jaafar.drop.network.SystemReadinessHelper
import com.jaafar.drop.network.SystemReadinessState
import com.jaafar.drop.ui.theme.AppleInsetDivider
import com.jaafar.drop.ui.theme.BespokeReceiveIcon
import com.jaafar.drop.ui.theme.BespokeSendIcon
import com.jaafar.drop.ui.theme.DamascusGuillocheFiligree
import com.jaafar.drop.ui.theme.LiquidGlassBadge
import com.jaafar.drop.ui.theme.LiquidGlassButton
import com.jaafar.drop.ui.theme.LiquidGlassCard
import com.jaafar.drop.ui.theme.LocalGlassSettings
import com.jaafar.drop.ui.theme.LuxuryBronzeIconBadge
import com.jaafar.drop.ui.theme.onAccentColor
import kotlinx.coroutines.delay

@Composable
fun VpnWarningDialog(
    strings: AppStrings,
    onSkip: () -> Unit,
    onOpenVpnSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    val settings = LocalGlassSettings.current
    val preset = settings.preset
    val textPrimary = Color(preset.textPrimary)
    val textSecondary = Color(preset.textSecondary)
    val amber = Color(0xFFFFB020)

    Dialog(onDismissRequest = onDismiss) {
        LiquidGlassCard(
            cornerRadius = 30.dp,
            highlightAccent = amber,
            isFloatingGlass = true,
            contentPadding = PaddingValues(24.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .shadow(16.dp, CircleShape, ambientColor = amber.copy(alpha = 0.45f), spotColor = amber.copy(alpha = 0.55f))
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                listOf(amber.copy(alpha = 0.28f), Color(0xFFFF6B00).copy(alpha = 0.18f))
                            )
                        )
                        .border(1.2.dp, amber.copy(alpha = 0.7f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.VpnKey, null, tint = amber, modifier = Modifier.size(30.dp))
                }

                Text(
                    text = strings.vpnWarningTitle,
                    color = textPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.3).sp
                )

                Text(
                    text = strings.vpnWarningMessage,
                    color = textSecondary,
                    fontSize = 14.sp,
                    lineHeight = 21.sp,
                    textAlign = TextAlign.Center
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LiquidGlassButton(
                        text = strings.vpnSkip,
                        isPrimary = false,
                        accentColor = textSecondary,
                        onClick = onSkip,
                        modifier = Modifier.weight(1f)
                    )
                    LiquidGlassButton(
                        text = strings.vpnSettings,
                        accentColor = amber,
                        onClick = onOpenVpnSettings,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
fun PreparationsScreen(
    strings: AppStrings,
    language: AppLanguage,
    role: SessionRole,
    deviceName: String,
    autoBoostBrightness: Boolean,
    onToggleAutoBrightness: (Boolean) -> Unit,
    onRequestPermissions: () -> Unit,
    onBack: () -> Unit,
    onNext: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val settings = LocalGlassSettings.current
    val preset = settings.preset
    val accent = Color(settings.activeAccent)
    val emerald = Color(0xFF56C99E)
    val amber = Color(0xFFE8A838)
    val textPrimary = Color(preset.textPrimary)
    val textSecondary = Color(preset.textSecondary)
    val isArabic = language == AppLanguage.AR

    var readiness by remember { mutableStateOf(SystemReadinessHelper.readState(context)) }

    // Re-check immediately whenever user returns from Android Settings
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                readiness = SystemReadinessHelper.readState(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Live polling while screen is open so checkmarks snap green immediately
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)
            readiness = SystemReadinessHelper.readState(context)
        }
    }

    val coreReady = readiness.isLocationEnabled && readiness.isWifiEnabled && readiness.hasNearbyPermissions && !readiness.isVpnActive
    val heroColor = accent

    Column(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Top back row
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LiquidGlassCard(
                        modifier = Modifier.size(42.dp),
                        cornerRadius = 999.dp,
                        isFloatingGlass = true,
                        contentPadding = PaddingValues(0.dp),
                        onClick = onBack
                    ) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, null, tint = textPrimary, modifier = Modifier.size(20.dp))
                        }
                    }

                    LiquidGlassBadge(
                        text = if (coreReady) {
                            if (isArabic) "جاهز تماماً ✓" else "All Set ✓"
                        } else {
                            if (isArabic) "خطوات سريعة" else "Quick Check"
                        },
                        color = if (coreReady) emerald else heroColor
                    )
                }
            }

            // Premium VisionOS Hero Header with animated-feeling concentric orb emblem
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = if (role == SessionRole.SEND) strings.sendPreparationsTitle else strings.receivePreparationsTitle,
                            color = textPrimary,
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.6).sp,
                            lineHeight = 32.sp
                        )
                        Text(
                            text = strings.prepGreeting(deviceName),
                            color = textSecondary,
                            fontSize = 13.sp,
                            lineHeight = 19.sp
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    PrepHeroOrb(role = role, color = heroColor)
                }
            }

            // Grouped Liquid Glass Readiness Checklist
            item {
                LiquidGlassCard(
                    cornerRadius = 26.dp,
                    contentPadding = PaddingValues(vertical = 6.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        // 0) VPN Warning Row (only shown when VPN is active)
                        if (readiness.isVpnActive) {
                            PrepChecklistRow(
                                icon = Icons.Rounded.VpnKey,
                                iconColor = amber,
                                title = strings.prepVpnRowTitle,
                                description = strings.prepVpnRowDesc,
                                isReady = false,
                                actionText = strings.vpnSettings,
                                onAction = { SystemReadinessHelper.openVpnSettings(context) }
                            )
                            AppleInsetDivider(indentStart = 68.dp)
                        }

                        // 1) Nearby Permissions Row
                        if (!readiness.hasNearbyPermissions) {
                            PrepChecklistRow(
                                icon = Icons.Rounded.Security,
                                iconColor = Color(0xFFFF6B6B),
                                title = strings.prepPermissions,
                                description = strings.prepPermissionsDesc,
                                isReady = false,
                                actionText = strings.grantPermissions,
                                onAction = onRequestPermissions
                            )
                            AppleInsetDivider(indentStart = 68.dp)
                        }

                        // 2) GPS / Location Row
                        PrepChecklistRow(
                            icon = Icons.Rounded.LocationOn,
                            iconColor = Color(0xFF38BDF8),
                            title = strings.prepOpenGps,
                            description = strings.prepOpenGpsDesc,
                            isReady = readiness.isLocationEnabled,
                            actionText = strings.prepOpenBtn,
                            onAction = { SystemReadinessHelper.openLocationSettings(context) }
                        )

                        AppleInsetDivider(indentStart = 68.dp)

                        // 3) Wi-Fi / Hotspot Row (Role-specific!)
                        if (role == SessionRole.SEND) {
                            PrepChecklistRow(
                                icon = Icons.Rounded.Wifi,
                                iconColor = Color(0xFF0A84FF),
                                title = strings.prepOpenWifi,
                                description = strings.prepOpenWifiDesc,
                                isReady = readiness.isWifiEnabled,
                                actionText = strings.prepOpenBtn,
                                onAction = { SystemReadinessHelper.openWifiSettings(context) }
                            )
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    PrepIconBadge(Icons.Rounded.WifiTethering, emerald)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = strings.prepReceiveWifiHotspot,
                                            color = textPrimary,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = strings.prepReceiveWifiHotspotDesc,
                                            color = textSecondary,
                                            fontSize = 12.sp,
                                            lineHeight = 16.sp
                                        )
                                    }
                                    if (readiness.isWifiEnabled) {
                                        Icon(Icons.Rounded.CheckCircle, null, tint = emerald, modifier = Modifier.size(24.dp))
                                    }
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 52.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    LiquidGlassButton(
                                        text = if (readiness.isWifiEnabled) "Wi-Fi ✓" else "Wi-Fi",
                                        icon = Icons.Rounded.Wifi,
                                        isPrimary = !readiness.isWifiEnabled,
                                        accentColor = accent,
                                        onClick = { SystemReadinessHelper.openWifiSettings(context) },
                                        modifier = Modifier.weight(1f)
                                    )
                                    LiquidGlassButton(
                                        text = strings.prepOpenHotspotBtn,
                                        icon = Icons.Rounded.WifiTethering,
                                        isPrimary = false,
                                        accentColor = emerald,
                                        onClick = { SystemReadinessHelper.openHotspotSettings(context) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }

                        AppleInsetDivider(indentStart = 68.dp)

                        // 4) Bluetooth Row (Optional booster)
                        PrepChecklistRow(
                            icon = Icons.Rounded.Bluetooth,
                            iconColor = Color(0xFF5E5CE6),
                            title = strings.prepOpenBt,
                            description = strings.prepOpenBtDesc,
                            isReady = readiness.isBluetoothEnabled,
                            actionText = strings.prepOpenBtn,
                            onAction = { SystemReadinessHelper.openBluetoothSettings(context) }
                        )
                    }
                }
            }

            // Receive-specific Auto-Brightness toggle card
            if (role == SessionRole.RECEIVE) {
                item {
                    LiquidGlassCard(
                        cornerRadius = 22.dp,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            PrepIconBadge(Icons.Rounded.BrightnessHigh, Color(0xFFFFB020))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = strings.autoBrightnessShort,
                                    color = textPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = if (isArabic) "لتسهيل مسح رمز QR من هاتف المرسل" else "Makes scanning your QR effortless",
                                    color = textSecondary,
                                    fontSize = 11.sp
                                )
                            }
                            Switch(
                                checked = autoBoostBrightness,
                                onCheckedChange = onToggleAutoBrightness,
                                colors = SwitchDefaults.colors(
                                    checkedTrackColor = emerald,
                                    checkedThumbColor = onAccentColor(emerald)
                                )
                            )
                        }
                    }
                }
            } else {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.CheckCircle, null, tint = textSecondary.copy(alpha = 0.7f), modifier = Modifier.size(16.dp))
                        Text(
                            text = strings.prepReceiverReadyNote,
                            color = textSecondary,
                            fontSize = 12.sp,
                            lineHeight = 17.sp
                        )
                    }
                }
            }
        }

        // Bottom Sticky Liquid Glass NEXT Button
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 18.dp)
        ) {
            val btnColor by animateColorAsState(
                targetValue = if (coreReady) heroColor else heroColor.copy(alpha = 0.55f),
                animationSpec = tween(300),
                label = "prep_next_color"
            )
            LiquidGlassButton(
                text = if (coreReady) strings.prepNextBtn else "${strings.prepNextBtn} (${strings.prepSkipAnywayBtn})",
                icon = Icons.Rounded.Check,
                isPrimary = true,
                accentColor = btnColor,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onNext()
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun PrepChecklistRow(
    icon: ImageVector,
    iconColor: Color,
    title: String,
    description: String,
    isReady: Boolean,
    actionText: String,
    onAction: () -> Unit
) {
    val settings = LocalGlassSettings.current
    val textPrimary = Color(settings.preset.textPrimary)
    val textSecondary = Color(settings.preset.textSecondary)
    val emerald = Color(0xFF56C99E)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { if (!isReady) onAction() }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        PrepIconBadge(icon, if (isReady) emerald else iconColor)

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = description,
                color = textSecondary,
                fontSize = 12.sp,
                lineHeight = 16.sp
            )
        }

        if (isReady) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(emerald.copy(alpha = 0.16f))
                    .border(1.dp, emerald.copy(alpha = 0.6f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Check, null, tint = emerald, modifier = Modifier.size(18.dp))
            }
        } else {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(iconColor.copy(alpha = 0.14f))
                    .border(0.95.dp, iconColor.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
                    .clickable(onClick = onAction)
                    .padding(horizontal = 14.dp, vertical = 7.dp)
            ) {
                Text(
                    text = actionText,
                    color = iconColor,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun PrepIconBadge(icon: ImageVector, color: Color) {
    LuxuryBronzeIconBadge(accent = color, size = 42.dp, cornerRadius = 14.dp) {
        Icon(icon, null, tint = color, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun PrepHeroOrb(role: SessionRole, color: Color) {
    Box(
        modifier = Modifier.size(90.dp),
        contentAlignment = Alignment.Center
    ) {
        DamascusGuillocheFiligree(
            accent = color,
            modifier = Modifier.fillMaxSize(),
            intensity = 1.1f,
            showStarRosette = false
        )
        Box(
            modifier = Modifier
                .size(56.dp)
                .shadow(16.dp, CircleShape, ambientColor = color.copy(alpha = 0.45f), spotColor = Color.Black.copy(alpha = 0.72f))
                .clip(CircleShape)
                .background(
                    if (role == SessionRole.SEND) {
                        Brush.linearGradient(listOf(color.copy(alpha = 0.98f), color.copy(alpha = 0.68f)))
                    } else {
                        Brush.linearGradient(listOf(Color(0xFF282013), Color(0xFF120E08)))
                    }
                )
                .border(
                    width = 1.3.dp,
                    brush = Brush.linearGradient(
                        listOf(Color.White.copy(alpha = 0.72f), color.copy(alpha = 0.35f), color.copy(alpha = 0.75f))
                    ),
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            if (role == SessionRole.SEND) {
                val ink = onAccentColor(color)
                BespokeSendIcon(
                    tintTop = ink,
                    tintShadow = Color(
                        red = (ink.red * 0.7f + color.red * 0.22f).coerceIn(0f, 1f),
                        green = (ink.green * 0.7f + color.green * 0.22f).coerceIn(0f, 1f),
                        blue = (ink.blue * 0.7f + color.blue * 0.22f).coerceIn(0f, 1f)
                    ),
                    modifier = Modifier.size(27.dp)
                )
            } else {
                BespokeReceiveIcon(accent = color, modifier = Modifier.size(27.dp))
            }
        }
    }
}
