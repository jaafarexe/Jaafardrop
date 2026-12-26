package com.jaafar.drop.ui.screens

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
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhonelinkSetup
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jaafar.drop.data.AppStrings
import com.jaafar.drop.model.AppLanguage
import com.jaafar.drop.model.NetworkTelemetry
import com.jaafar.drop.model.TransferMode
import com.jaafar.drop.model.WifiBand
import com.jaafar.drop.network.HotspotSessionInfo
import com.jaafar.drop.ui.theme.AppleHeroCircleAction
import com.jaafar.drop.ui.theme.AppleInsetDivider
import com.jaafar.drop.ui.theme.AppleOutlinePillButton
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
    onRequestPermissions: () -> Unit,
    onToggleLanguage: () -> Unit,
    onOpenThemes: () -> Unit,
    onOpenSendFiles: () -> Unit,
    onOpenAppsExtractor: () -> Unit,
    onStartReceive5Ghz: () -> Unit,
    onSelectMode: (TransferMode) -> Unit,
    onOpenQrScanner: () -> Unit,
    onShareAppWebQr: () -> Unit,
    onShareAppSystem: () -> Unit
) {
    val isArabic = language == AppLanguage.AR
    val settings = LocalGlassSettings.current
    val preset = settings.preset
    val accent = Color(settings.activeAccent)
    val textPrimary = Color(preset.textPrimary)
    val textSecondary = Color(preset.textSecondary)

    val is5GhzLive = (hotspot.active && hotspot.frequencyMhz >= 4900) ||
        telemetry.band == WifiBand.BAND_5GHZ || telemetry.band == WifiBand.BAND_6GHZ

    val liveBandSubtitle = when {
        hotspot.active && hotspot.frequencyMhz > 0 ->
            "${hotspot.bandLabel} • ${hotspot.frequencyMhz} MHz"
        telemetry.frequencyMhz > 0 -> {
            val bandName = when (telemetry.band) {
                WifiBand.BAND_6GHZ -> "6 GHz"
                WifiBand.BAND_5GHZ -> "5 GHz"
                WifiBand.BAND_2_4GHZ -> "2.4 GHz"
                WifiBand.UNKNOWN -> "Wi-Fi"
            }
            val spd = if (telemetry.linkSpeedMbps > 0) " • ${telemetry.linkSpeedMbps} Mbps" else ""
            "$bandName • ${telemetry.frequencyMhz} MHz$spd"
        }
        else -> strings.ultraFast5GhzReady
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Minimalist Apple Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = strings.appTitle,
                        color = textPrimary,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.5).sp
                    )
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(accent),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.RocketLaunch,
                            contentDescription = "5GHz",
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    if (is5GhzLive) {
                        LiquidGlassBadge(text = "5GHz", color = Color(0xFF34C759))
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LiquidGlassCard(
                        modifier = Modifier.size(40.dp),
                        cornerRadius = 999.dp,
                        isFloatingGlass = true,
                        contentPadding = PaddingValues(0.dp),
                        onClick = onOpenThemes
                    ) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Palette, null, tint = accent, modifier = Modifier.size(18.dp))
                        }
                    }
                    LiquidGlassCard(
                        modifier = Modifier.height(40.dp),
                        cornerRadius = 999.dp,
                        isFloatingGlass = true,
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        onClick = onToggleLanguage
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Rounded.Language, null, tint = accent, modifier = Modifier.size(16.dp))
                            Text(
                                text = if (isArabic) "EN" else "عربي",
                                color = textPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }

        // Permissions pill only if needed
        if (hasMissingPermissions) {
            item {
                LiquidGlassCard(highlightAccent = Color(0xFFFF9F0A), contentPadding = PaddingValues(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Rounded.Security, null, tint = Color(0xFFFF9F0A), modifier = Modifier.size(20.dp))
                            Text(
                                text = strings.permissionsNeededTitle,
                                color = textPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        AppleOutlinePillButton(
                            text = strings.grantPermissions,
                            accentColor = Color(0xFFFF9F0A),
                            onClick = onRequestPermissions
                        )
                    }
                }
            }
        }

        // 3 Circular Hero Spheres (Send | Receive | Share App) — clean symmetry without Games
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.Top
            ) {
                AppleHeroCircleAction(
                    label = if (selectedCount > 0) "${strings.sendFiles} ($selectedCount)" else strings.sendFiles,
                    icon = Icons.AutoMirrored.Rounded.Send,
                    tintColor = accent,
                    isProminent = true,
                    onClick = onOpenSendFiles,
                    modifier = Modifier.weight(1f)
                )
                AppleHeroCircleAction(
                    label = strings.receiveFiles,
                    icon = Icons.Rounded.Download,
                    tintColor = accent,
                    isProminent = true,
                    onClick = onStartReceive5Ghz,
                    modifier = Modifier.weight(1f)
                )
                AppleHeroCircleAction(
                    label = strings.shareAppButton,
                    icon = Icons.Rounded.PhonelinkSetup,
                    tintColor = accent,
                    isProminent = false,
                    onClick = onShareAppWebQr,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Section Label: "Transfer with other app:"
        item {
            Text(
                text = strings.chooseTransferMode,
                color = textSecondary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
            )
        }

        // Apple Grouped Inset List Card (ShareMe | SHAREit | Jaafardrop 5GHz)
        item {
            LiquidGlassCard(
                cornerRadius = 24.dp,
                contentPadding = PaddingValues(vertical = 4.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    AppleGroupedConnectRow(
                        overline = if (isArabic) "الاتصال بـ" else "Connect to",
                        title = "ShareMe",
                        subtitle = if (isArabic) "جسر FTP المستقر + :8181" else "Stable FTP + :8181 Bridge",
                        icon = Icons.Rounded.SwapHoriz,
                        iconBg = Color(0xFF0EA5E9),
                        textPrimary = textPrimary,
                        textSecondary = textSecondary,
                        onClick = { onSelectMode(TransferMode.SHAREME) }
                    )
                    AppleInsetDivider(indentStart = 64.dp)
                    AppleGroupedConnectRow(
                        overline = if (isArabic) "الاتصال بـ" else "Connect to",
                        title = "SHAREit",
                        subtitle = if (isArabic) "عبر WebShare :2999 و QR" else "Via WebShare :2999 & QR",
                        icon = Icons.Rounded.WifiTethering,
                        iconBg = Color(0xFF2563EB),
                        textPrimary = textPrimary,
                        textSecondary = textSecondary,
                        onClick = { onSelectMode(TransferMode.SHAREIT) }
                    )
                    AppleInsetDivider(indentStart = 64.dp)
                    AppleGroupedConnectRow(
                        overline = if (isArabic) "نقل عبر تطبيقي" else "Direct 5GHz",
                        title = "Jaafardrop 5GHz",
                        subtitle = if (isArabic) "رادار 5GHz + مسارات متوازية" else "5GHz Radar + Parallel TCP",
                        icon = Icons.Rounded.Bolt,
                        iconBg = accent,
                        textPrimary = textPrimary,
                        textSecondary = textSecondary,
                        onClick = { onSelectMode(TransferMode.JAAFARDROP) }
                    )
                }
            }
        }

        // Utility Card 1: Connect PC / iPhone (WebShare)
        item {
            AppleUtilityActionCard(
                title = strings.modeWebShareTitle,
                subtitle = strings.modeWebShareDesc,
                buttonLabel = if (isArabic) "ويب" else "PC",
                icon = Icons.Rounded.Computer,
                iconTint = Color(0xFF007AFF),
                textPrimary = textPrimary,
                textSecondary = textSecondary,
                onClick = { onSelectMode(TransferMode.WEBSHARE) }
            )
        }

        // Utility Card 2: Scan QR Code
        item {
            AppleUtilityActionCard(
                title = strings.scanQrConnect,
                subtitle = if (isArabic) "مسح QR للاتصال أو نقل Wi-Fi" else "Scan for connecting, browsing & Wi-Fi",
                buttonLabel = if (isArabic) "مسح" else "Scan",
                icon = Icons.Rounded.QrCodeScanner,
                iconTint = Color(0xFF38BDF8),
                textPrimary = textPrimary,
                textSecondary = textSecondary,
                onClick = onOpenQrScanner
            )
        }

        // Utility Card 3: 5GHz Ultra-Fast Speed & Band Check (replaces junk cleaner with genuine value)
        item {
            AppleUtilityActionCard(
                title = strings.networkMonitor,
                subtitle = "$deviceName • $liveBandSubtitle",
                buttonLabel = if (is5GhzLive) "5GHz ✓" else "5GHz",
                icon = Icons.Rounded.Speed,
                iconTint = Color(0xFF34C759),
                textPrimary = textPrimary,
                textSecondary = textSecondary,
                onClick = onStartReceive5Ghz
            )
        }

        // Utility Card 4: Share Installed Apps (APK) & Send Jaafardrop
        item {
            AppleUtilityActionCard(
                title = if (isArabic) "مشاركة التطبيقات (APK)" else "Share Apps & APK",
                subtitle = if (isArabic) "إرسال تطبيقاتك أو مشاركة Jaafardrop فوراً" else "Extract installed APKs or beam Jaafardrop",
                buttonLabel = if (isArabic) "APK" else "Apps",
                icon = Icons.Rounded.Android,
                iconTint = Color(0xFF5E5CE6),
                textPrimary = textPrimary,
                textSecondary = textSecondary,
                onClick = onOpenAppsExtractor,
                onLongOrSecondaryAction = onShareAppSystem
            )
        }
    }
}

@Composable
private fun AppleGroupedConnectRow(
    overline: String,
    title: String,
    subtitle: String,
    icon: ImageVector,
    iconBg: Color,
    textPrimary: Color,
    textSecondary: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(iconBg.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, null, tint = iconBg, modifier = Modifier.size(20.dp))
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = overline,
                color = textSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = title,
                color = textPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = subtitle,
                color = textSecondary,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = textSecondary.copy(alpha = 0.65f),
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun AppleUtilityActionCard(
    title: String,
    subtitle: String,
    buttonLabel: String,
    icon: ImageVector,
    iconTint: Color,
    textPrimary: Color,
    textSecondary: Color,
    onClick: () -> Unit,
    onLongOrSecondaryAction: (() -> Unit)? = null
) {
    LiquidGlassCard(
        cornerRadius = 22.dp,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(iconTint.copy(alpha = 0.15f))
                    .border(0.8.dp, iconTint.copy(alpha = 0.25f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, null, tint = iconTint, modifier = Modifier.size(22.dp))
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = textSecondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(Modifier.width(4.dp))
            AppleOutlinePillButton(
                text = buttonLabel,
                accentColor = iconTint,
                onClick = onLongOrSecondaryAction ?: onClick
            )
        }
    }
}
