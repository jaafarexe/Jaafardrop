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
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CellTower
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.PhonelinkSetup
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jaafar.drop.data.AppStrings
import com.jaafar.drop.model.AppLanguage
import com.jaafar.drop.model.NetworkTelemetry
import com.jaafar.drop.model.TransferMode
import com.jaafar.drop.model.WifiBand
import com.jaafar.drop.network.HotspotSessionInfo
import com.jaafar.drop.ui.theme.LiquidGlassBadge
import com.jaafar.drop.ui.theme.LiquidGlassButton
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
    onOpenSendFiles: () -> Unit,
    onStartReceive5Ghz: () -> Unit,
    onSelectMode: (TransferMode) -> Unit,
    onShareAppSystem: () -> Unit,
    onShareAppWebQr: () -> Unit
) {
    val settings = LocalGlassSettings.current
    val preset = settings.preset
    val accent = Color(settings.activeAccent)
    val secondary = Color(preset.secondaryAccent)
    val textPrimary = Color(preset.textPrimary)
    val textSecondary = Color(preset.textSecondary)

    val is5GhzLive = (hotspot.active && hotspot.frequencyMhz >= 4900) ||
        telemetry.band == WifiBand.BAND_5GHZ || telemetry.band == WifiBand.BAND_6GHZ

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header Bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = strings.appTitle,
                            color = textPrimary,
                            fontSize = 26.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        LiquidGlassBadge(
                            text = if (is5GhzLive) "5GHz LIVE" else "5GHz TURBO",
                            color = if (is5GhzLive) Color(0xFF34D399) else accent
                        )
                    }
                    Text(
                        text = "$deviceName • ${strings.subtitle5Ghz}",
                        color = textSecondary,
                        fontSize = 12.sp
                    )
                }

                LiquidGlassCard(
                    cornerRadius = 16.dp,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    onClick = onToggleLanguage
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(Icons.Rounded.Language, null, tint = accent, modifier = Modifier.size(16.dp))
                        Text(
                            text = if (language == AppLanguage.AR) "EN" else "عربي",
                            color = textPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Permissions Banner if missing
        if (hasMissingPermissions) {
            item {
                LiquidGlassCard(highlightAccent = Color(0xFFFBBF24)) {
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
                            Icon(Icons.Rounded.Security, null, tint = Color(0xFFFBBF24))
                            Text(
                                text = strings.permissionsNeededTitle,
                                color = textPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        LiquidGlassButton(
                            text = strings.grantPermissions,
                            onClick = onRequestPermissions,
                            accentColor = Color(0xFFFBBF24)
                        )
                    }
                }
            }
        }

        // Hero Ultra-Fast Card
        item {
            LiquidGlassCard(cornerRadius = 30.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (is5GhzLive) strings.ultraFast5GhzActive else strings.ultraFast5GhzReady,
                                color = textPrimary,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(4.dp))
                            val freqText = when {
                                hotspot.active && hotspot.frequencyMhz > 0 -> "${hotspot.frequencyMhz} MHz • ${hotspot.bandLabel}"
                                telemetry.frequencyMhz > 0 -> "${telemetry.frequencyMhz} MHz • ${telemetry.wifiStandardLabel}"
                                else -> if (telemetry.is5GhzSupported) "Wi-Fi Direct 5 GHz + ${settings.parallelStreams}x TCP" else "2.4 GHz"
                            }
                            Text(text = freqText, color = textSecondary, fontSize = 12.sp)
                        }
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .clip(CircleShape)
                                .background(accent.copy(alpha = 0.2f))
                                .border(1.2.dp, accent.copy(alpha = 0.7f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Bolt, null, tint = accent, modifier = Modifier.size(28.dp))
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        LiquidGlassButton(
                            text = if (selectedCount > 0) "${strings.sendFiles} ($selectedCount)" else strings.sendFiles,
                            icon = Icons.Rounded.Upload,
                            isPrimary = true,
                            onClick = onOpenSendFiles,
                            modifier = Modifier.weight(1f)
                        )
                        LiquidGlassButton(
                            text = strings.receiveFiles,
                            icon = Icons.Rounded.Download,
                            isPrimary = false,
                            onClick = onStartReceive5Ghz,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Send Jaafardrop App to Friends Card
        item {
            LiquidGlassCard(highlightAccent = secondary) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(secondary.copy(alpha = 0.22f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.PhonelinkSetup, null, tint = secondary)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.shareAppButton,
                                color = textPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                            Text(
                                text = strings.shareAppDesc,
                                color = textSecondary,
                                fontSize = 12.sp
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        LiquidGlassButton(
                            text = strings.shareAppViaWebQr,
                            icon = Icons.Rounded.QrCode2,
                            isPrimary = false,
                            accentColor = secondary,
                            onClick = onShareAppWebQr,
                            modifier = Modifier.weight(1f)
                        )
                        LiquidGlassButton(
                            text = strings.shareAppViaSystem,
                            icon = Icons.Rounded.Share,
                            isPrimary = false,
                            accentColor = accent,
                            onClick = onShareAppSystem,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Transfer Modes Section Header
        item {
            Text(
                text = strings.chooseTransferMode,
                color = textPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
            )
        }

        // Mode 1: Jaafardrop 5GHz
        item {
            ModeActionCard(
                title = strings.modeJaafardropTitle,
                description = strings.modeJaafardropDesc,
                badge = "5GHz • ${settings.parallelStreams}x",
                icon = Icons.Rounded.Bolt,
                accent = accent,
                textPrimary = textPrimary,
                textSecondary = textSecondary,
                onClick = { onSelectMode(TransferMode.JAAFARDROP) }
            )
        }

        // Mode 2: ShareMe
        item {
            ModeActionCard(
                title = strings.modeShareMeTitle,
                description = strings.modeShareMeDesc,
                badge = "FTP + :8181",
                icon = Icons.Rounded.SwapHoriz,
                accent = Color(0xFF34D399),
                textPrimary = textPrimary,
                textSecondary = textSecondary,
                onClick = { onSelectMode(TransferMode.SHAREME) }
            )
        }

        // Mode 3: SHAREit
        item {
            ModeActionCard(
                title = strings.modeShareItTitle,
                description = strings.modeShareItDesc,
                badge = "WebShare :2999",
                icon = Icons.Rounded.CellTower,
                accent = Color(0xFFFB7185),
                textPrimary = textPrimary,
                textSecondary = textSecondary,
                onClick = { onSelectMode(TransferMode.SHAREIT) }
            )
        }

        // Mode 4: Universal WebShare Portal
        item {
            ModeActionCard(
                title = strings.modeWebShareTitle,
                description = strings.modeWebShareDesc,
                badge = "HTTP :8088",
                icon = Icons.AutoMirrored.Rounded.Send,
                accent = Color(0xFFFBBF24),
                textPrimary = textPrimary,
                textSecondary = textSecondary,
                onClick = { onSelectMode(TransferMode.WEBSHARE) }
            )
        }

        // Live Network Telemetry Monitor
        item {
            LiquidGlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.Speed, null, tint = accent)
                            Text(
                                text = strings.networkMonitor,
                                color = textPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                        }
                        Icon(Icons.Rounded.Wifi, null, tint = if (is5GhzLive) Color(0xFF34D399) else textSecondary)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        TelemetryStatTile(
                            label = strings.activeBand,
                            value = when {
                                hotspot.active && hotspot.bandLabel.isNotBlank() -> hotspot.bandLabel
                                telemetry.band == WifiBand.BAND_6GHZ -> "6 GHz"
                                telemetry.band == WifiBand.BAND_5GHZ -> "5 GHz"
                                telemetry.band == WifiBand.BAND_2_4GHZ -> "2.4 GHz"
                                else -> "Ready"
                            },
                            accent = if (is5GhzLive) Color(0xFF34D399) else accent,
                            textSecondary = textSecondary,
                            modifier = Modifier.weight(1f)
                        )
                        TelemetryStatTile(
                            label = strings.frequency,
                            value = when {
                                hotspot.active && hotspot.frequencyMhz > 0 -> "${hotspot.frequencyMhz} MHz"
                                telemetry.frequencyMhz > 0 -> "${telemetry.frequencyMhz} MHz"
                                else -> "—"
                            },
                            accent = textPrimary,
                            textSecondary = textSecondary,
                            modifier = Modifier.weight(1f)
                        )
                        TelemetryStatTile(
                            label = strings.linkSpeed,
                            value = if (telemetry.linkSpeedMbps > 0) "${telemetry.linkSpeedMbps} Mbps" else "—",
                            accent = accent,
                            textSecondary = textSecondary,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${strings.wifiStandard}: ${telemetry.wifiStandardLabel}",
                            color = textSecondary,
                            fontSize = 11.sp
                        )
                        Text(
                            text = "${strings.deviceIp}: ${hotspot.hostIp.ifBlank { telemetry.localIp }}",
                            color = textSecondary,
                            fontSize = 11.sp
                        )
                    }

                    if (telemetry.band == WifiBand.BAND_2_4GHZ && !hotspot.active) {
                        Text(
                            text = strings.fallback24GhzNotice,
                            color = Color(0xFFFBBF24),
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ModeActionCard(
    title: String,
    description: String,
    badge: String,
    icon: ImageVector,
    accent: Color,
    textPrimary: Color,
    textSecondary: Color,
    onClick: () -> Unit
) {
    LiquidGlassCard(highlightAccent = accent, onClick = onClick) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(15.dp))
                    .background(accent.copy(alpha = 0.2f))
                    .border(1.dp, accent.copy(alpha = 0.5f), RoundedCornerShape(15.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, null, tint = accent, modifier = Modifier.size(24.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        color = textPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(6.dp))
                    LiquidGlassBadge(text = badge, color = accent)
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = description,
                    color = textSecondary,
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )
            }
        }
    }
}

@Composable
private fun TelemetryStatTile(
    label: String,
    value: String,
    accent: Color,
    textSecondary: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White.copy(alpha = 0.06f))
            .border(0.8.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(16.dp))
            .padding(horizontal = 10.dp, vertical = 10.dp)
    ) {
        Column {
            Text(text = label, color = textSecondary, fontSize = 10.sp)
            Spacer(Modifier.height(3.dp))
            Text(text = value, color = accent, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
        }
    }
}
