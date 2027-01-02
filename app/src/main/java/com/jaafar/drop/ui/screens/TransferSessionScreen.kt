package com.jaafar.drop.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jaafar.drop.data.AppStrings
import com.jaafar.drop.data.DeviceFileOpener
import com.jaafar.drop.data.FileCatalogRepository
import com.jaafar.drop.data.OpenFileOutcome
import com.jaafar.drop.model.ActiveTransferState
import com.jaafar.drop.model.AppLanguage
import com.jaafar.drop.model.NetworkTelemetry
import com.jaafar.drop.model.PeerDevice
import com.jaafar.drop.model.ReceivedFileRecord
import com.jaafar.drop.model.SessionRole
import com.jaafar.drop.model.ShareableFile
import com.jaafar.drop.model.TransferMode
import com.jaafar.drop.model.TransferStatus
import com.jaafar.drop.model.WebClientTarget
import com.jaafar.drop.network.HotspotSessionInfo
import com.jaafar.drop.network.SystemReadinessHelper
import com.jaafar.drop.network.WebShareStatus
import com.jaafar.drop.ui.components.QrBitmapImage
import com.jaafar.drop.ui.theme.BespokeQrScanIcon
import com.jaafar.drop.ui.theme.LiquidGlassBadge
import com.jaafar.drop.ui.theme.LiquidGlassButton
import com.jaafar.drop.ui.theme.LiquidGlassCard
import com.jaafar.drop.ui.theme.LiquidRadarPulse
import com.jaafar.drop.ui.theme.LiquidSpeedSparkline
import com.jaafar.drop.ui.theme.LocalGlassSettings
import com.jaafar.drop.ui.theme.LuxuryBronzeIconBadge
import com.jaafar.drop.ui.theme.onAccentColor
import androidx.compose.ui.text.TextStyle

@Composable
fun TransferSessionScreen(
    strings: AppStrings,
    language: AppLanguage,
    activeMode: TransferMode,
    sessionRole: SessionRole,
    webClientTarget: WebClientTarget,
    autoBoostBrightness: Boolean,
    telemetry: NetworkTelemetry,
    hotspot: HotspotSessionInfo,
    transferState: ActiveTransferState,
    sessionReceivedFiles: List<ReceivedFileRecord>,
    receiverListening: Boolean,
    discoveredPeers: List<PeerDevice>,
    selectedFiles: List<ShareableFile>,
    jaafardropQrPayload: String,
    webShareStatus: WebShareStatus,
    onBack: () -> Unit,
    onPickFiles: () -> Unit,
    onOpenQrScanner: () -> Unit,
    onStart5GhzGroup: () -> Unit,
    onStartLocalHotspot: () -> Unit,
    onStopAllBroadcasts: () -> Unit,
    onStartPeerDiscovery: () -> Unit,
    onSendToPeer: (PeerDevice) -> Unit,
    onSendToManualIp: (String, Int) -> Unit,
    onToggleAutoBrightness: (Boolean) -> Unit,
    onCancelTransfer: () -> Unit,
    onDismissTransferState: () -> Unit,
    onClearReceivedFiles: () -> Unit,
    onStartWebShare: () -> Unit,
    onStopWebShare: () -> Unit
) {
    val isArabic = language == AppLanguage.AR
    val settings = LocalGlassSettings.current
    val preset = settings.preset
    val accent = Color(settings.activeAccent)
    val emerald = Color(0xFF56C99E)
    val textPrimary = Color(preset.textPrimary)
    val textSecondary = Color(preset.textSecondary)

    val modeReceivedFiles = remember(sessionReceivedFiles, activeMode) {
        sessionReceivedFiles.filter { it.mode == activeMode }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Strictly Isolated Back Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LiquidGlassCard(
                        modifier = Modifier.size(40.dp),
                        cornerRadius = 999.dp,
                        isFloatingGlass = true,
                        contentPadding = PaddingValues(0.dp),
                        onClick = onBack
                    ) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, null, tint = textPrimary, modifier = Modifier.size(20.dp))
                        }
                    }
                    Text(
                        text = when (activeMode) {
                            TransferMode.JAAFARDROP -> when (sessionRole) {
                                SessionRole.SEND -> if (isArabic) "إرسال عبر Jaafardrop" else "Send via Jaafardrop"
                                SessionRole.RECEIVE -> if (isArabic) "استقبال عبر Jaafardrop" else "Receive via Jaafardrop"
                            }
                            TransferMode.WEBSHARE -> when (webClientTarget) {
                                WebClientTarget.PC -> strings.webSharePcTitle
                                WebClientTarget.IOS -> strings.webShareIosTitle
                            }
                        },
                        color = textPrimary,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.4).sp
                    )
                }
                if (selectedFiles.isNotEmpty() && (activeMode != TransferMode.JAAFARDROP || sessionRole == SessionRole.SEND)) {
                    LiquidGlassBadge(
                        text = strings.selectedFilesCount(selectedFiles.size),
                        color = accent
                    )
                }
            }
        }

        // Live Transfer Progress Card with Prominent Always-Working Cancel Button
        if (transferState.status != TransferStatus.IDLE) {
            item {
                val isBusy = transferState.status == TransferStatus.PREPARING ||
                    transferState.status == TransferStatus.CONNECTING ||
                    transferState.status == TransferStatus.TRANSFERRING
                val cardHighlight = when (transferState.status) {
                    TransferStatus.COMPLETED -> emerald
                    TransferStatus.CANCELLED -> Color(0xFFFFB020)
                    TransferStatus.FAILED -> Color(0xFFFF453A)
                    else -> accent
                }
                LiquidGlassCard(highlightAccent = cardHighlight) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = transferState.currentFileName.ifBlank { transferState.peerName },
                                    color = textPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = transferState.statusMessage,
                                    color = textSecondary,
                                    fontSize = 12.sp
                                )
                            }
                            if (transferState.currentSpeedMbps > 0.0) {
                                LiquidGlassBadge(
                                    text = String.format("%.1f MB/s", transferState.currentSpeedMbps),
                                    color = emerald
                                )
                            } else {
                                val statusTag = when (transferState.status) {
                                    TransferStatus.COMPLETED -> if (isArabic) "مكتمل" else "Done"
                                    TransferStatus.CANCELLED -> if (isArabic) "ملغى" else "Cancelled"
                                    TransferStatus.FAILED -> if (isArabic) "فشل" else "Failed"
                                    else -> if (isArabic) "جاري..." else "Active"
                                }
                                LiquidGlassBadge(text = statusTag, color = cardHighlight)
                            }
                        }

                        if (isBusy && transferState.totalBytes <= 0L) {
                            LinearProgressIndicator(
                                color = accent,
                                trackColor = Color.White.copy(alpha = 0.12f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(999.dp))
                            )
                        } else {
                            LinearProgressIndicator(
                                progress = { transferState.progressFraction.coerceIn(0f, 1f) },
                                color = cardHighlight,
                                trackColor = Color.White.copy(alpha = 0.12f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(999.dp))
                            )
                        }

                        if (transferState.speedSamples.size >= 2) {
                            LiquidSpeedSparkline(
                                samples = transferState.speedSamples,
                                accentColor = accent,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                            )
                        }

                        if (transferState.totalBytes > 0L) {
                            Text(
                                text = "${FileCatalogRepository.formatSize(transferState.bytesTransferred)} / ${FileCatalogRepository.formatSize(transferState.totalBytes)} • Peak ${String.format("%.1f", transferState.peakSpeedMbps)} MB/s",
                                color = textSecondary,
                                fontSize = 11.sp,
                                style = TextStyle(fontFeatureSettings = "tnum")
                            )
                        }

                        if (isBusy) {
                            LiquidGlassButton(
                                text = strings.cancelTransfer,
                                icon = Icons.Rounded.Close,
                                accentColor = Color(0xFFFF453A),
                                onClick = onCancelTransfer,
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else {
                            LiquidGlassButton(
                                text = if (isArabic) "إخفاء الإشعار" else "Dismiss",
                                isPrimary = false,
                                accentColor = cardHighlight,
                                onClick = onDismissTransferState,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }

        // Received Files Displayed Directly Inside This Screen (Open / Install APK)
        if (modeReceivedFiles.isNotEmpty()) {
            item {
                SessionReceivedFilesCard(
                    strings = strings,
                    isArabic = isArabic,
                    records = modeReceivedFiles,
                    accent = accent,
                    onClear = onClearReceivedFiles
                )
            }
        }

        when (activeMode) {
            TransferMode.JAAFARDROP -> {
                item {
                    Jaafardrop5GhzSection(
                        strings = strings,
                        isArabic = isArabic,
                        sessionRole = sessionRole,
                        autoBoostBrightness = autoBoostBrightness,
                        hotspot = hotspot,
                        telemetry = telemetry,
                        receiverListening = receiverListening,
                        selectedCount = selectedFiles.size,
                        qrPayload = jaafardropQrPayload,
                        discoveredPeers = discoveredPeers,
                        onPickFiles = onPickFiles,
                        onOpenQrScanner = onOpenQrScanner,
                        onStart5GhzGroup = onStart5GhzGroup,
                        onStartLocalHotspot = onStartLocalHotspot,
                        onStopAll = onStopAllBroadcasts,
                        onDiscoverPeers = onStartPeerDiscovery,
                        onSendToPeer = onSendToPeer,
                        onSendManualIp = onSendToManualIp,
                        onToggleAutoBrightness = onToggleAutoBrightness
                    )
                }
            }

            TransferMode.WEBSHARE -> {
                item {
                    WebShareSection(
                        strings = strings,
                        isArabic = isArabic,
                        target = webClientTarget,
                        status = webShareStatus,
                        hotspot = hotspot,
                        selectedCount = selectedFiles.size,
                        onPickFiles = onPickFiles,
                        onStart = onStartWebShare,
                        onStop = onStopWebShare,
                        onStartHotspot = onStartLocalHotspot
                    )
                }
            }
        }
    }
}

@Composable
private fun SessionReceivedFilesCard(
    strings: AppStrings,
    isArabic: Boolean,
    records: List<ReceivedFileRecord>,
    accent: Color,
    onClear: () -> Unit
) {
    val context = LocalContext.current
    val settings = LocalGlassSettings.current
    val textPrimary = Color(settings.preset.textPrimary)
    val textSecondary = Color(settings.preset.textSecondary)
    val emerald = Color(0xFF34D399)

    LiquidGlassCard(highlightAccent = emerald, cornerRadius = 26.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.CheckCircle, null, tint = emerald, modifier = Modifier.size(20.dp))
                    Text(
                        text = if (isArabic) "الملفات المستلمة (${records.size})" else "Received Files (${records.size})",
                        color = textPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                }
                IconButton(onClick = onClear, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.Close, null, tint = textSecondary, modifier = Modifier.size(18.dp))
                }
            }

            records.forEach { rec ->
                val isApk = rec.isApk || DeviceFileOpener.isApkFile(rec.name, rec.mimeType)
                val openAction: () -> Unit = {
                    DeviceFileOpener.openOrInstall(context, rec.savedPath, rec.mimeType)
                        .onSuccess { outcome ->
                            if (outcome == OpenFileOutcome.NEEDS_UNKNOWN_SOURCES_PERMISSION) {
                                Toast.makeText(
                                    context,
                                    if (isArabic) "اسمح بتثبيت التطبيقات من Jaafardrop ثم اضغط تثبيت مجدداً"
                                    else "Allow installing unknown apps for Jaafardrop, then tap Install again",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        }
                        .onFailure { err ->
                            Toast.makeText(
                                context,
                                if (isArabic) "تعذر فتح الملف: ${err.message}" else "Cannot open file: ${err.message}",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                }

                LiquidGlassCard(
                    cornerRadius = 18.dp,
                    contentPadding = PaddingValues(10.dp),
                    highlightAccent = if (isApk) emerald else accent,
                    onClick = openAction
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val badgeTint = if (isApk) emerald else accent
                        LuxuryBronzeIconBadge(accent = badgeTint, size = 40.dp, cornerRadius = 12.dp) {
                            Icon(
                                imageVector = if (isApk) Icons.Rounded.Android else Icons.AutoMirrored.Rounded.InsertDriveFile,
                                contentDescription = null,
                                tint = badgeTint,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = rec.name,
                                color = textPrimary,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = buildString {
                                    append(FileCatalogRepository.formatSize(rec.sizeBytes))
                                    if (isApk) {
                                        append(if (isArabic) " • تطبيق (APK)" else " • Android App (APK)")
                                    } else if (rec.peerName.isNotBlank()) {
                                        append(" • ${rec.peerName}")
                                    }
                                },
                                color = textSecondary,
                                fontSize = 11.sp,
                                style = TextStyle(fontFeatureSettings = "tnum"),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        LiquidGlassButton(
                            text = if (isApk) strings.installApkBtn else strings.openFileBtn,
                            icon = if (isApk) Icons.Rounded.Android else Icons.AutoMirrored.Rounded.OpenInNew,
                            accentColor = if (isApk) emerald else accent,
                            onClick = openAction
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Jaafardrop5GhzSection(
    strings: AppStrings,
    isArabic: Boolean,
    sessionRole: SessionRole,
    autoBoostBrightness: Boolean,
    hotspot: HotspotSessionInfo,
    telemetry: NetworkTelemetry,
    receiverListening: Boolean,
    selectedCount: Int,
    qrPayload: String,
    discoveredPeers: List<PeerDevice>,
    onPickFiles: () -> Unit,
    onOpenQrScanner: () -> Unit,
    onStart5GhzGroup: () -> Unit,
    onStartLocalHotspot: () -> Unit,
    onStopAll: () -> Unit,
    onDiscoverPeers: () -> Unit,
    onSendToPeer: (PeerDevice) -> Unit,
    onSendManualIp: (String, Int) -> Unit,
    onToggleAutoBrightness: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val settings = LocalGlassSettings.current
    val accent = Color(settings.activeAccent)
    val emerald = Color(0xFF56C99E)
    val textPrimary = Color(settings.preset.textPrimary)
    val textSecondary = Color(settings.preset.textSecondary)

    var showAdvancedSend by remember { mutableStateOf(false) }
    var manualIp by remember(telemetry.gatewayIp) {
        mutableStateOf(telemetry.gatewayIp.ifBlank { "192.168.49.1" })
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (sessionRole == SessionRole.SEND) {
            LiquidGlassCard(highlightAccent = accent, cornerRadius = 28.dp, contentPadding = PaddingValues(20.dp)) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            BespokeQrScanIcon(accent = accent, modifier = Modifier.size(22.dp))
                            Text(
                                text = if (isArabic) "امسح رمز الاستقبال" else "Scan Receiver QR",
                                color = textPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 17.sp
                            )
                        }
                        LiquidGlassBadge(
                            text = strings.selectedFilesCount(selectedCount),
                            color = if (selectedCount > 0) accent else Color(0xFFFFB020)
                        )
                    }

                    Text(
                        text = if (isArabic) {
                            "افتح «استقبال» على الهاتف الآخر ليظهر رمز QR، ثم امسحه ليبدأ النقل الفائق 5GHz تلقائياً."
                        } else {
                            "Open Receive on the other phone to show its QR code, then scan it to start 5GHz transfer instantly."
                        },
                        color = textSecondary,
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        modifier = Modifier.fillMaxWidth()
                    )

                    LiquidGlassButton(
                        text = strings.scanQrConnect,
                        icon = Icons.Rounded.QrCodeScanner,
                        accentColor = accent,
                        onClick = onOpenQrScanner,
                        modifier = Modifier.fillMaxWidth()
                    )

                    LiquidGlassButton(
                        text = if (isArabic) {
                            if (selectedCount > 0) "تعديل الملفات ($selectedCount)" else "اختيار ملفات للإرسال"
                        } else {
                            if (selectedCount > 0) "Edit Selected ($selectedCount)" else "Pick Files to Send"
                        },
                        icon = Icons.Rounded.Folder,
                        isPrimary = false,
                        accentColor = accent,
                        onClick = onPickFiles,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Collapsed optional Advanced Radar / Manual IP drawer
            LiquidGlassCard(
                cornerRadius = 18.dp,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                onClick = { showAdvancedSend = !showAdvancedSend }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Tune, null, tint = textSecondary, modifier = Modifier.size(16.dp))
                        Text(
                            text = if (isArabic) "خيارات متقدمة (الرادار / IP يدوي)" else "Advanced (Radar / Manual IP)",
                            color = textSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    LiquidGlassBadge(
                        text = if (showAdvancedSend) (if (isArabic) "إخفاء" else "Hide") else (if (isArabic) "عرض" else "Show"),
                        color = accent
                    )
                }
            }

            if (showAdvancedSend) {
                LiquidGlassCard(cornerRadius = 22.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(strings.nearbyDevices, color = textPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            LiquidGlassButton(
                                text = if (isArabic) "تحديث" else "Refresh",
                                icon = Icons.Rounded.Radar,
                                isPrimary = false,
                                onClick = onDiscoverPeers
                            )
                        }
                        if (discoveredPeers.isEmpty()) {
                            Text(strings.scanningPeers, color = textSecondary, fontSize = 12.sp)
                        } else {
                            discoveredPeers.forEach { peer ->
                                LiquidGlassCard(
                                    cornerRadius = 16.dp,
                                    contentPadding = PaddingValues(12.dp),
                                    onClick = { onSendToPeer(peer) }
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(peer.name, color = textPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                            Text(
                                                text = "${peer.bandLabel} • ${peer.ipAddress.ifBlank { peer.p2pDeviceAddress }}",
                                                color = textSecondary,
                                                fontSize = 11.sp
                                            )
                                        }
                                        LiquidGlassBadge(text = strings.sendNow, color = accent)
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = manualIp,
                                onValueChange = { manualIp = it },
                                label = { Text("IP (192.168.49.1)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            LiquidGlassButton(
                                text = strings.sendNow,
                                icon = Icons.AutoMirrored.Rounded.Send,
                                onClick = { onSendManualIp(manualIp, 47777) }
                            )
                        }
                    }
                }
            }
        } else {
            // RECEIVE ROLE: Clean QR display + Auto-Brightness Toggle Pill RIGHT HERE!
            val qrReady = hotspot.active || telemetry.localIp != "0.0.0.0"
            val activeBandText = when {
                hotspot.frequencyMhz >= 4900 -> "5 GHz"
                hotspot.frequencyMhz > 0 -> "2.4 GHz"
                telemetry.frequencyMhz >= 4900 -> "5 GHz"
                telemetry.frequencyMhz > 0 -> "2.4 GHz"
                else -> "Wi-Fi"
            }

            LiquidGlassCard(highlightAccent = emerald, cornerRadius = 28.dp, contentPadding = PaddingValues(20.dp)) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(strings.radarDiscoverTitle, color = textPrimary, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                            Text(
                                text = if (receiverListening) {
                                    if (isArabic) "جاهز لاستلام الملفات" else "Ready to receive files"
                                } else {
                                    if (isArabic) "جاري تشغيل المستقبل..." else "Starting receiver..."
                                },
                                color = if (receiverListening) emerald else textSecondary,
                                fontSize = 12.sp
                            )
                        }
                        LiquidGlassBadge(text = activeBandText, color = emerald)
                    }

                    if (qrReady) {
                        Text(
                            text = if (isArabic) "اعرض هذا الرمز ليمسحه هاتف المُرسِل" else "Show this QR to the sender",
                            color = accent,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center
                        )

                        QrBitmapImage(payload = qrPayload, modifier = Modifier.size(230.dp))

                        if (hotspot.active) {
                            LiquidGlassBadge(
                                text = "Wi-Fi: ${hotspot.ssid}  |  ${hotspot.passphrase}",
                                color = emerald
                            )
                        } else {
                            LiquidGlassBadge(
                                text = "IP: ${telemetry.localIp}",
                                color = accent
                            )
                        }

                        Text(strings.savedToDownloads, color = textSecondary, fontSize = 11.sp)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (hotspot.active) {
                                LiquidGlassButton(
                                    text = strings.stopHotspot,
                                    icon = Icons.Rounded.Stop,
                                    isPrimary = false,
                                    accentColor = Color(0xFFFF453A),
                                    onClick = onStopAll,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            } else {
                                LiquidGlassButton(
                                    text = strings.start5GhzGroup,
                                    icon = Icons.Rounded.Bolt,
                                    accentColor = accent,
                                    onClick = onStart5GhzGroup,
                                    modifier = Modifier.weight(1f)
                                )
                                LiquidGlassButton(
                                    text = strings.startLocalHotspot,
                                    icon = Icons.Rounded.WifiTethering,
                                    isPrimary = false,
                                    onClick = onStartLocalHotspot,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    } else {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            LiquidRadarPulse(
                                active = true,
                                accentColor = emerald,
                                centerLabel = "5 GHz",
                                modifier = Modifier.size(134.dp)
                            )
                        }
                        Text(
                            text = if (isArabic) "جاري تشغيل 5GHz وتجهيز رمز QR..." else "Starting 5GHz link & Receive QR...",
                            color = textSecondary,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            LiquidGlassButton(
                                text = strings.startLocalHotspot,
                                icon = Icons.Rounded.WifiTethering,
                                accentColor = emerald,
                                onClick = onStartLocalHotspot,
                                modifier = Modifier.weight(1f)
                            )
                            LiquidGlassButton(
                                text = strings.prepOpenHotspotBtn,
                                icon = Icons.Rounded.Refresh,
                                isPrimary = false,
                                onClick = { SystemReadinessHelper.openHotspotSettings(context) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Inline Auto-Brightness Control right inside Receive QR screen!
            LiquidGlassCard(
                cornerRadius = 20.dp,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onToggleAutoBrightness(!autoBoostBrightness) },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Rounded.BrightnessHigh, null, tint = Color(0xFFFFB020), modifier = Modifier.size(20.dp))
                    Text(
                        text = strings.autoBrightnessShort,
                        color = textPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f)
                    )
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
    }
}

@Composable
private fun WebShareSection(
    strings: AppStrings,
    isArabic: Boolean,
    target: WebClientTarget,
    status: WebShareStatus,
    hotspot: HotspotSessionInfo,
    selectedCount: Int,
    onPickFiles: () -> Unit,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onStartHotspot: () -> Unit
) {
    val settings = LocalGlassSettings.current
    val cyan = Color(settings.activeAccent)
    val textPrimary = Color(settings.preset.textPrimary)
    val textSecondary = Color(settings.preset.textSecondary)

    LiquidGlassCard(highlightAccent = cyan, cornerRadius = 28.dp, contentPadding = PaddingValues(20.dp)) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = if (target == WebClientTarget.PC) strings.webSharePcTitle else strings.webShareIosTitle,
                color = textPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp
            )
            Text(
                text = if (target == WebClientTarget.PC) strings.webSharePcDesc else strings.webShareIosDesc,
                color = textSecondary,
                fontSize = 13.sp,
                lineHeight = 19.sp,
                textAlign = TextAlign.Center
            )

            if (status.running) {
                LiquidGlassBadge(
                    text = "${status.url} • $selectedCount file(s)",
                    color = Color(0xFF34D399)
                )
                QrBitmapImage(payload = status.url, modifier = Modifier.size(210.dp))
                if (hotspot.active) {
                    LiquidGlassBadge(
                        text = "Wi-Fi: ${hotspot.ssid}  |  ${hotspot.passphrase}",
                        color = cyan
                    )
                }
                if (status.uploadedFilesCount > 0) {
                    Text(
                        text = if (isArabic) "تم استلام ${status.uploadedFilesCount} ملف عبر الويب (${status.lastUploadName})"
                        else "Received ${status.uploadedFilesCount} file(s) (${status.lastUploadName})",
                        color = Color(0xFF34D399),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            LiquidGlassButton(
                text = if (isArabic) "اختيار ملفات للمشاركة ($selectedCount)" else "Pick Files ($selectedCount)",
                icon = Icons.Rounded.Folder,
                isPrimary = false,
                accentColor = cyan,
                onClick = onPickFiles,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LiquidGlassButton(
                    text = if (status.running) strings.stopWebShare else strings.startWebShare,
                    icon = if (status.running) Icons.Rounded.Stop else Icons.Rounded.QrCode2,
                    accentColor = cyan,
                    onClick = if (status.running) onStop else onStart,
                    modifier = Modifier.weight(1f)
                )
                if (!hotspot.active) {
                    LiquidGlassButton(
                        text = strings.startLocalHotspot,
                        icon = Icons.Rounded.WifiTethering,
                        isPrimary = false,
                        onClick = onStartHotspot,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}
