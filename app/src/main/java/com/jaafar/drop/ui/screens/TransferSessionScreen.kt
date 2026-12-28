package com.jaafar.drop.ui.screens

import android.annotation.SuppressLint
import android.net.Uri
import android.webkit.DownloadListener
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Http
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiFind
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.jaafar.drop.data.AppStrings
import com.jaafar.drop.data.DeviceFileOpener
import com.jaafar.drop.data.FileCatalogRepository
import com.jaafar.drop.data.OpenFileOutcome
import com.jaafar.drop.model.ActiveTransferState
import com.jaafar.drop.model.AppLanguage
import com.jaafar.drop.model.FtpRemoteEntry
import com.jaafar.drop.model.NetworkTelemetry
import com.jaafar.drop.model.PeerDevice
import com.jaafar.drop.model.ReceivedFileRecord
import com.jaafar.drop.model.SessionRole
import com.jaafar.drop.model.ShareableFile
import com.jaafar.drop.model.TransferMode
import com.jaafar.drop.model.TransferStatus
import com.jaafar.drop.network.DiscoveredBridgeHost
import com.jaafar.drop.network.HotspotSessionInfo
import com.jaafar.drop.network.ShareItProbeResult
import com.jaafar.drop.network.WebShareStatus
import com.jaafar.drop.ui.components.QrBitmapImage
import com.jaafar.drop.ui.theme.LiquidGlassBadge
import com.jaafar.drop.ui.theme.LiquidGlassButton
import com.jaafar.drop.ui.theme.LiquidGlassCard
import com.jaafar.drop.ui.theme.LiquidRadarPulse
import com.jaafar.drop.ui.theme.LiquidSpeedSparkline
import com.jaafar.drop.ui.theme.LocalGlassSettings

@Composable
fun TransferSessionScreen(
    strings: AppStrings,
    language: AppLanguage,
    activeMode: TransferMode,
    sessionRole: SessionRole,
    telemetry: NetworkTelemetry,
    hotspot: HotspotSessionInfo,
    transferState: ActiveTransferState,
    sessionReceivedFiles: List<ReceivedFileRecord>,
    receiverListening: Boolean,
    discoveredPeers: List<PeerDevice>,
    selectedFiles: List<ShareableFile>,
    jaafardropQrPayload: String,
    webShareStatus: WebShareStatus,
    ftpConnected: Boolean,
    ftpCurrentPath: String,
    ftpEntries: List<FtpRemoteEntry>,
    ftpStatusText: String,
    ftpServerRunning: Boolean,
    ftpServerUrl: String,
    shareMeDirectReceiving: Boolean,
    shareMeDirectLog: List<String>,
    shareItProbe: ShareItProbeResult?,
    shareItStatus: String,
    shareItPortalUrl: String?,
    discoveredBridgeHosts: List<DiscoveredBridgeHost>,
    scanningBridges: Boolean,
    bridgePrefillHost: String?,
    shareMeQrPayloadProvider: (String) -> String,
    onBack: () -> Unit,
    onPickFiles: () -> Unit,
    onOpenQrScanner: () -> Unit,
    onStart5GhzGroup: () -> Unit,
    onStartLocalHotspot: () -> Unit,
    onStopAllBroadcasts: () -> Unit,
    onStartPeerDiscovery: () -> Unit,
    onSendToPeer: (PeerDevice) -> Unit,
    onSendToManualIp: (String, Int) -> Unit,
    onCancelTransfer: () -> Unit,
    onDismissTransferState: () -> Unit,
    onClearReceivedFiles: () -> Unit,
    onConnectFtp: (String, Int, String, String) -> Unit,
    onDisconnectFtp: () -> Unit,
    onDownloadFtpEntry: (FtpRemoteEntry) -> Unit,
    onNavigateUpFtp: () -> Unit,
    onUploadSelectedFtp: () -> Unit,
    onToggleFtpServer: () -> Unit,
    onToggleShareMe8181Receiver: () -> Unit,
    onSendShareMe8181: (String, Int) -> Unit,
    onScanBridges: (List<Int>) -> Unit,
    onBindWifiForBridge: (Boolean) -> Unit,
    onProbeShareIt: (String?) -> Unit,
    onDownloadShareItUrl: (String, String) -> Unit,
    onOpenShareItPortal: (String) -> Unit,
    onCloseShareItPortal: () -> Unit,
    onStartWebShare: () -> Unit,
    onStopWebShare: () -> Unit
) {
    val isArabic = language == AppLanguage.AR
    val settings = LocalGlassSettings.current
    val preset = settings.preset
    val accent = Color(settings.activeAccent)
    val textPrimary = Color(preset.textPrimary)
    val textSecondary = Color(preset.textSecondary)
    val modeReceivedFiles = remember(sessionReceivedFiles, activeMode) {
        sessionReceivedFiles.filter { it.mode == activeMode }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 115.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Strictly Isolated Apple Back Header (no cross-mode switcher tabs)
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
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, null, tint = accent, modifier = Modifier.size(20.dp))
                        }
                    }
                    Text(
                        text = when (activeMode) {
                            TransferMode.JAAFARDROP -> when (sessionRole) {
                                SessionRole.SEND -> if (isArabic) "إرسال عبر Jaafardrop" else "Send via Jaafardrop"
                                SessionRole.RECEIVE -> if (isArabic) "استقبال عبر Jaafardrop" else "Receive via Jaafardrop"
                            }
                            TransferMode.SHAREME -> if (isArabic) "النقل مع ShareMe" else "ShareMe Transfer"
                            TransferMode.SHAREIT -> if (isArabic) "النقل مع SHAREit" else "SHAREit Transfer"
                            TransferMode.WEBSHARE -> if (isArabic) "الكمبيوتر والآيفون" else "PC & iPhone Web"
                        },
                        color = textPrimary,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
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
                    TransferStatus.COMPLETED -> Color(0xFF34D399)
                    TransferStatus.CANCELLED -> Color(0xFFFBBF24)
                    TransferStatus.FAILED -> Color(0xFFFB7185)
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
                                    color = Color(0xFF34D399)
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
                                fontSize = 11.sp
                            )
                        }

                        if (isBusy) {
                            LiquidGlassButton(
                                text = strings.cancelTransfer,
                                icon = Icons.Rounded.Close,
                                accentColor = Color(0xFFFB7185),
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
                    isArabic = isArabic,
                    records = modeReceivedFiles,
                    accent = accent,
                    onClear = onClearReceivedFiles
                )
            }
        }

        // Active Mode Body (Strictly Isolated)
        when (activeMode) {
            TransferMode.JAAFARDROP -> {
                item {
                    Jaafardrop5GhzSection(
                        strings = strings,
                        isArabic = isArabic,
                        sessionRole = sessionRole,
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
                        onSendManualIp = onSendToManualIp
                    )
                }
            }

            TransferMode.SHAREME -> {
                item {
                    ShareMeBridgeSection(
                        strings = strings,
                        isArabic = isArabic,
                        telemetry = telemetry,
                        hotspot = hotspot,
                        selectedCount = selectedFiles.size,
                        ftpConnected = ftpConnected,
                        ftpCurrentPath = ftpCurrentPath,
                        ftpEntries = ftpEntries,
                        ftpStatusText = ftpStatusText,
                        ftpServerRunning = ftpServerRunning,
                        ftpServerUrl = ftpServerUrl,
                        shareMeDirectReceiving = shareMeDirectReceiving,
                        shareMeDirectLog = shareMeDirectLog,
                        discoveredBridgeHosts = discoveredBridgeHosts,
                        scanningBridges = scanningBridges,
                        bridgePrefillHost = bridgePrefillHost,
                        shareMeQrPayloadProvider = shareMeQrPayloadProvider,
                        onPickFiles = onPickFiles,
                        onOpenQrScanner = onOpenQrScanner,
                        onStartLocalHotspot = onStartLocalHotspot,
                        onConnectFtp = onConnectFtp,
                        onDisconnectFtp = onDisconnectFtp,
                        onDownloadEntry = onDownloadFtpEntry,
                        onNavigateUpFtp = onNavigateUpFtp,
                        onUploadSelected = onUploadSelectedFtp,
                        onToggleFtpServer = onToggleFtpServer,
                        onToggle8181Receiver = onToggleShareMe8181Receiver,
                        onSend8181 = onSendShareMe8181,
                        onScanBridges = onScanBridges
                    )
                }
            }

            TransferMode.SHAREIT -> {
                item {
                    ShareItBridgeSection(
                        strings = strings,
                        isArabic = isArabic,
                        telemetry = telemetry,
                        probe = shareItProbe,
                        statusText = shareItStatus,
                        discoveredBridgeHosts = discoveredBridgeHosts,
                        scanningBridges = scanningBridges,
                        bridgePrefillHost = bridgePrefillHost,
                        onOpenQrScanner = onOpenQrScanner,
                        onScanBridges = onScanBridges,
                        onProbe = onProbeShareIt,
                        onDownloadLink = onDownloadShareItUrl,
                        onOpenPortal = onOpenShareItPortal
                    )
                }
            }

            TransferMode.WEBSHARE -> {
                item {
                    WebShareSection(
                        strings = strings,
                        isArabic = isArabic,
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

    if (!shareItPortalUrl.isNullOrBlank()) {
        ShareItPortalDialog(
            url = shareItPortalUrl,
            isArabic = isArabic,
            onBindWifiForBridge = onBindWifiForBridge,
            onDismiss = onCloseShareItPortal,
            onDownloadTriggered = { dlUrl, suggested ->
                onDownloadShareItUrl(dlUrl, suggested)
            }
        )
    }
}

@Composable
private fun SessionReceivedFilesCard(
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

    LiquidGlassCard(highlightAccent = emerald) {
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
                    cornerRadius = 16.dp,
                    contentPadding = PaddingValues(10.dp),
                    highlightAccent = if (isApk) emerald else accent,
                    onClick = openAction
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background((if (isApk) emerald else accent).copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isApk) Icons.Rounded.Android else Icons.AutoMirrored.Rounded.InsertDriveFile,
                                contentDescription = null,
                                tint = if (isApk) emerald else accent,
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
                                        append(if (isArabic) " • تطبيق Android (APK)" else " • Android App (APK)")
                                    } else if (rec.peerName.isNotBlank()) {
                                        append(" • ${rec.peerName}")
                                    }
                                },
                                color = textSecondary,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        LiquidGlassButton(
                            text = if (isApk) (if (isArabic) "تثبيت" else "Install") else (if (isArabic) "فتح" else "Open"),
                            icon = if (isApk) Icons.Rounded.Android else Icons.Rounded.OpenInNew,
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
    onSendManualIp: (String, Int) -> Unit
) {
    val settings = LocalGlassSettings.current
    val accent = Color(settings.activeAccent)
    val textPrimary = Color(settings.preset.textPrimary)
    val textSecondary = Color(settings.preset.textSecondary)
    val emerald = Color(0xFF34D399)

    var showAdvancedSend by remember { mutableStateOf(false) }
    var manualIp by remember(telemetry.gatewayIp) {
        mutableStateOf(telemetry.gatewayIp.ifBlank { "192.168.49.1" })
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (sessionRole == SessionRole.SEND) {
            LiquidGlassCard(highlightAccent = accent) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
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
                            Icon(Icons.Rounded.QrCodeScanner, null, tint = accent, modifier = Modifier.size(22.dp))
                            Text(
                                text = if (isArabic) "إرسال عبر مسح QR" else "Send by Scanning QR",
                                color = textPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            )
                        }
                        LiquidGlassBadge(
                            text = strings.selectedFilesCount(selectedCount),
                            color = if (selectedCount > 0) accent else Color(0xFFFBBF24)
                        )
                    }

                    Text(
                        text = if (isArabic) {
                            "1) افتح «استقبال» على الهاتف الآخر ليظهر رمز QR\n2) اضغط الزر بالأسفل وامسح الرمز للإرسال بأقصى سرعة 5GHz"
                        } else {
                            "1) Open Receive on the other phone to display its QR code\n2) Tap Scan QR below to connect and send at 5GHz speed"
                        },
                        color = textSecondary,
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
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
                            if (selectedCount > 0) "تغيير الملفات المحددة ($selectedCount)" else "اختيار ملفات للإرسال"
                        } else {
                            if (selectedCount > 0) "Change Selected Files ($selectedCount)" else "Pick Files to Send"
                        },
                        icon = Icons.Rounded.Folder,
                        isPrimary = false,
                        accentColor = accent,
                        onClick = onPickFiles,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Optional Advanced Discovery / Manual IP (collapsed by default)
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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Tune, null, tint = textSecondary, modifier = Modifier.size(16.dp))
                        Text(
                            text = if (isArabic) "خيارات متقدمة (الرادار أو IP يدوي)" else "Advanced (Nearby Radar / Manual IP)",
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
                LiquidGlassCard {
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
                                        LiquidGlassBadge(
                                            text = if (selectedCount > 0) "${strings.sendNow} ($selectedCount)" else "Connect",
                                            color = accent
                                        )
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
                                label = { Text("IP (e.g. 192.168.49.1)") },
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
            // RECEIVE ROLE: Auto-show Receive QR cleanly without Send / Radar clutter
            val qrReady = hotspot.active || telemetry.localIp != "0.0.0.0"
            val activeBandText = when {
                hotspot.frequencyMhz >= 4900 -> "5 GHz"
                hotspot.frequencyMhz > 0 -> "2.4 GHz"
                telemetry.frequencyMhz >= 4900 -> "5 GHz"
                telemetry.frequencyMhz > 0 -> "2.4 GHz"
                else -> "Wi-Fi"
            }

            LiquidGlassCard(highlightAccent = emerald) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(strings.radarDiscoverTitle, color = textPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            Text(
                                text = if (receiverListening) {
                                    if (isArabic) "المستقبل جاهز ويستمع للملفات" else "Receiver active & listening"
                                } else {
                                    if (isArabic) "جاري تشغيل خدمة الاستقبال..." else "Starting receiver service..."
                                },
                                color = if (receiverListening) emerald else textSecondary,
                                fontSize = 12.sp
                            )
                        }
                        LiquidGlassBadge(text = activeBandText, color = emerald)
                    }

                    if (qrReady) {
                        Text(
                            text = if (isArabic) "اعرض هذا الرمز للمُرسِل ليمسحه بكاميرا Jaafardrop" else "Have the sender scan this QR with Jaafardrop",
                            color = accent,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center
                        )

                        QrBitmapImage(payload = qrPayload, modifier = Modifier.size(220.dp))

                        if (hotspot.active) {
                            LiquidGlassBadge(
                                text = "Wi-Fi: ${hotspot.ssid}  |  Pass: ${hotspot.passphrase}",
                                color = emerald
                            )
                        } else {
                            LiquidGlassBadge(
                                text = "IP: ${telemetry.localIp}",
                                color = accent
                            )
                        }

                        Text(
                            text = strings.savedToDownloads,
                            color = textSecondary,
                            fontSize = 11.sp
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (hotspot.active) {
                                LiquidGlassButton(
                                    text = strings.stopHotspot,
                                    icon = Icons.Rounded.Stop,
                                    isPrimary = false,
                                    accentColor = Color(0xFFFB7185),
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
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            LiquidRadarPulse(
                                active = true,
                                accentColor = accent,
                                centerLabel = if (hotspot.frequencyMhz >= 4900) "5 GHz" else "TURBO",
                                modifier = Modifier.size(130.dp)
                            )
                        }
                        Text(
                            text = if (isArabic) "جاري تشغيل 5GHz وتجهيز رمز QR للاستقبال..." else "Starting 5GHz group & generating Receive QR...",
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
                                accentColor = accent,
                                onClick = onStartLocalHotspot,
                                modifier = Modifier.weight(1f)
                            )
                            LiquidGlassButton(
                                text = strings.start5GhzGroup,
                                icon = Icons.Rounded.Refresh,
                                isPrimary = false,
                                onClick = onStart5GhzGroup,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BridgeDiagnosticsCard(
    isArabic: Boolean,
    telemetry: NetworkTelemetry,
    portsToScan: List<Int>,
    discoveredHosts: List<DiscoveredBridgeHost>,
    scanning: Boolean,
    onScan: (List<Int>) -> Unit,
    onSelectHost: (DiscoveredBridgeHost) -> Unit
) {
    val settings = LocalGlassSettings.current
    val accent = Color(settings.activeAccent)
    val textPrimary = Color(settings.preset.textPrimary)
    val textSecondary = Color(settings.preset.textSecondary)
    val wifiReady = telemetry.isWifiConnected && telemetry.localIp != "0.0.0.0"
    val matchingHosts = discoveredHosts.filter { it.port in portsToScan }

    LiquidGlassCard(
        cornerRadius = 18.dp,
        contentPadding = PaddingValues(12.dp),
        highlightAccent = if (wifiReady) Color(0xFF34D399) else Color(0xFFFB7185)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        Icons.Rounded.Wifi,
                        null,
                        tint = if (wifiReady) Color(0xFF34D399) else Color(0xFFFB7185),
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (wifiReady) {
                            "${telemetry.ssid.ifBlank { "Wi-Fi" }} • IP ${telemetry.localIp} • GW ${telemetry.gatewayIp.ifBlank { "—" }}"
                        } else {
                            if (isArabic) "اتصل بنقطة الاتصال أو نفس شبكة Wi-Fi أولاً" else "Join peer hotspot or same Wi-Fi first"
                        },
                        color = textPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                LiquidGlassButton(
                    text = if (scanning) (if (isArabic) "جاري الفحص..." else "Scanning...") else (if (isArabic) "فحص الشبكة" else "Auto-Find"),
                    icon = Icons.Rounded.WifiFind,
                    isPrimary = false,
                    accentColor = accent,
                    onClick = { onScan(portsToScan) }
                )
            }

            if (matchingHosts.isNotEmpty()) {
                Text(
                    text = if (isArabic) "تم العثور على أجهزة جاهزة (اضغط للاختيار):" else "Found ready services (tap to fill):",
                    color = Color(0xFF34D399),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
                matchingHosts.forEach { host ->
                    LiquidGlassCard(
                        cornerRadius = 12.dp,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        onClick = { onSelectHost(host) }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${host.serviceLabel} • ${host.ip}:${host.port}",
                                color = textPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text("${host.latencyMs}ms", color = textSecondary, fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ShareMeBridgeSection(
    strings: AppStrings,
    isArabic: Boolean,
    telemetry: NetworkTelemetry,
    hotspot: HotspotSessionInfo,
    selectedCount: Int,
    ftpConnected: Boolean,
    ftpCurrentPath: String,
    ftpEntries: List<FtpRemoteEntry>,
    ftpStatusText: String,
    ftpServerRunning: Boolean,
    ftpServerUrl: String,
    shareMeDirectReceiving: Boolean,
    shareMeDirectLog: List<String>,
    discoveredBridgeHosts: List<DiscoveredBridgeHost>,
    scanningBridges: Boolean,
    bridgePrefillHost: String?,
    shareMeQrPayloadProvider: (String) -> String,
    onPickFiles: () -> Unit,
    onOpenQrScanner: () -> Unit,
    onStartLocalHotspot: () -> Unit,
    onConnectFtp: (String, Int, String, String) -> Unit,
    onDisconnectFtp: () -> Unit,
    onDownloadEntry: (FtpRemoteEntry) -> Unit,
    onNavigateUpFtp: () -> Unit,
    onUploadSelected: () -> Unit,
    onToggleFtpServer: () -> Unit,
    onToggle8181Receiver: () -> Unit,
    onSend8181: (String, Int) -> Unit,
    onScanBridges: (List<Int>) -> Unit
) {
    val settings = LocalGlassSettings.current
    val accent = Color(0xFF34D399)
    val textPrimary = Color(settings.preset.textPrimary)
    val textSecondary = Color(settings.preset.textSecondary)

    var subTab by remember { mutableIntStateOf(0) } // 0 = FTP Stable, 1 = Direct :8181 DH+DES
    var ftpHost by remember(telemetry.gatewayIp) {
        mutableStateOf(telemetry.gatewayIp.ifBlank { "192.168.43.1" })
    }
    var ftpPort by remember { mutableStateOf("2121") }
    var showCredentials by remember { mutableStateOf(false) }
    var ftpUser by remember { mutableStateOf("anonymous") }
    var ftpPass by remember { mutableStateOf("") }

    var directIp by remember(telemetry.gatewayIp) {
        mutableStateOf(telemetry.gatewayIp.ifBlank { "192.168.49.1" })
    }
    var directPort by remember { mutableStateOf("8181") }
    var shareMeWifiPass by remember { mutableStateOf("") }

    androidx.compose.runtime.LaunchedEffect(bridgePrefillHost) {
        val raw = bridgePrefillHost ?: return@LaunchedEffect
        val host = raw.substringBefore(":").trim()
        val port = raw.substringAfter(":", "").trim()
        if (host.isNotBlank()) {
            if (port == "8181") {
                directIp = host
                directPort = port
                subTab = 1
            } else if (port in setOf("2121", "3121", "2221", "21")) {
                ftpHost = host
                ftpPort = port
                subTab = 0
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        BridgeDiagnosticsCard(
            isArabic = isArabic,
            telemetry = telemetry,
            portsToScan = listOf(2121, 3121, 8181),
            discoveredHosts = discoveredBridgeHosts,
            scanning = scanningBridges,
            onScan = onScanBridges,
            onSelectHost = { host ->
                if (host.port == 8181) {
                    directIp = host.ip
                    directPort = "8181"
                    subTab = 1
                } else {
                    ftpHost = host.ip
                    ftpPort = host.port.toString()
                    subTab = 0
                    onConnectFtp(host.ip, host.port, ftpUser, ftpPass)
                }
            }
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LiquidGlassButton(
                text = if (isArabic) "ShareMe FTP (:2121)" else "ShareMe FTP (:2121)",
                isPrimary = subTab == 0,
                accentColor = accent,
                onClick = { subTab = 0 },
                modifier = Modifier.weight(1f)
            )
            LiquidGlassButton(
                text = if (isArabic) "مباشر :8181 (DH)" else "Direct :8181 (DH)",
                isPrimary = subTab == 1,
                accentColor = Color(0xFFFBBF24),
                onClick = { subTab = 1 },
                modifier = Modifier.weight(1f)
            )
        }

        if (subTab == 0) {
            LiquidGlassCard(highlightAccent = accent) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(strings.shareMeFtpTitle, color = textPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text(strings.shareMeFtpDesc, color = textSecondary, fontSize = 12.sp)

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = ftpHost,
                            onValueChange = { ftpHost = it },
                            label = { Text("IP") },
                            singleLine = true,
                            modifier = Modifier.weight(2f)
                        )
                        OutlinedTextField(
                            value = ftpPort,
                            onValueChange = { ftpPort = it },
                            label = { Text("Port") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LiquidGlassBadge(
                            text = if (isArabic) "منفذ 2121" else "Port 2121",
                            color = if (ftpPort == "2121") accent else textSecondary,
                            modifier = Modifier.clickable { ftpPort = "2121" }
                        )
                        LiquidGlassBadge(
                            text = if (isArabic) "منفذ 3121" else "Port 3121",
                            color = if (ftpPort == "3121") accent else textSecondary,
                            modifier = Modifier.clickable { ftpPort = "3121" }
                        )
                        LiquidGlassBadge(
                            text = if (showCredentials) (if (isArabic) "إخفاء كلمة المرور" else "Hide Auth")
                            else (if (isArabic) "اسم مستخدم / كلمة سر؟" else "User / Pass?"),
                            color = Color(settings.activeAccent),
                            modifier = Modifier.clickable { showCredentials = !showCredentials }
                        )
                    }

                    if (showCredentials) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = ftpUser,
                                onValueChange = { ftpUser = it },
                                label = { Text("User") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = ftpPass,
                                onValueChange = { ftpPass = it },
                                label = { Text("Password") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LiquidGlassButton(
                            text = if (ftpConnected) (if (isArabic) "قطع" else "Disconnect") else strings.connectToShareMeFtp,
                            accentColor = accent,
                            onClick = {
                                if (ftpConnected) onDisconnectFtp()
                                else onConnectFtp(ftpHost, ftpPort.toIntOrNull() ?: 2121, ftpUser, ftpPass)
                            },
                            modifier = Modifier.weight(1f)
                        )
                        LiquidGlassButton(
                            text = strings.scanQrConnect,
                            icon = Icons.Rounded.QrCodeScanner,
                            isPrimary = false,
                            onClick = onOpenQrScanner,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (ftpStatusText.isNotBlank()) {
                        Text(ftpStatusText, color = accent, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    }

                    if (ftpConnected) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (ftpCurrentPath != "/" && ftpCurrentPath.isNotBlank()) {
                                LiquidGlassButton(
                                    text = "..",
                                    icon = Icons.Rounded.ArrowUpward,
                                    isPrimary = false,
                                    onClick = onNavigateUpFtp
                                )
                            }
                            Text(
                                text = "Path: $ftpCurrentPath",
                                color = textSecondary,
                                fontSize = 11.sp,
                                modifier = Modifier.weight(1f)
                            )
                            LiquidGlassButton(
                                text = if (isArabic) "رفع المحدد لـ ShareMe" else "Upload Selected",
                                icon = Icons.Rounded.Upload,
                                isPrimary = false,
                                accentColor = accent,
                                onClick = onUploadSelected
                            )
                        }
                        ftpEntries.forEach { entry ->
                            LiquidGlassCard(
                                cornerRadius = 14.dp,
                                contentPadding = PaddingValues(10.dp),
                                onClick = { onDownloadEntry(entry) }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        if (entry.isDirectory) Icons.Rounded.Folder else Icons.AutoMirrored.Rounded.InsertDriveFile,
                                        null,
                                        tint = if (entry.isDirectory) Color(0xFFFBBF24) else accent
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(entry.name, color = textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                        if (!entry.isDirectory) {
                                            Text(FileCatalogRepository.formatSize(entry.sizeBytes), color = textSecondary, fontSize = 11.sp)
                                        }
                                    }
                                    if (!entry.isDirectory) {
                                        Icon(Icons.Rounded.Download, null, tint = accent)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Host FTP Server for ShareMe / PC
            LiquidGlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(strings.hostFtpForShareMe, color = textPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    if (ftpServerRunning && ftpServerUrl.isNotBlank()) {
                        Text(ftpServerUrl, color = accent, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        QrBitmapImage(payload = ftpServerUrl, modifier = Modifier.size(160.dp))
                    }
                    LiquidGlassButton(
                        text = if (ftpServerRunning) (if (isArabic) "إيقاف خادم FTP" else "Stop FTP Server") else strings.hostFtpForShareMe,
                        isPrimary = !ftpServerRunning,
                        accentColor = accent,
                        onClick = onToggleFtpServer,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        } else {
            LiquidGlassCard(highlightAccent = Color(0xFFFBBF24)) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(strings.shareMeDirectTitle, color = textPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.weight(1f))
                        LiquidGlassBadge(text = "DH+DES", color = Color(0xFFFBBF24))
                    }
                    Text(strings.shareMeDirectDesc, color = textSecondary, fontSize = 12.sp)

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = directIp,
                            onValueChange = { directIp = it },
                            label = { Text("ShareMe IP") },
                            singleLine = true,
                            modifier = Modifier.weight(2f)
                        )
                        OutlinedTextField(
                            value = directPort,
                            onValueChange = { directPort = it },
                            label = { Text("Port") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    LiquidGlassButton(
                        text = if (isArabic) "اختيار ملفات للإرسال ($selectedCount)" else "Pick Files to Send ($selectedCount)",
                        icon = Icons.Rounded.Folder,
                        isPrimary = false,
                        accentColor = Color(0xFFFBBF24),
                        onClick = onPickFiles,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LiquidGlassButton(
                            text = if (isArabic) "إرسال إلى ShareMe" else "Send to ShareMe",
                            icon = Icons.AutoMirrored.Rounded.Send,
                            accentColor = Color(0xFFFBBF24),
                            onClick = { onSend8181(directIp, directPort.toIntOrNull() ?: 8181) },
                            modifier = Modifier.weight(1f)
                        )
                        LiquidGlassButton(
                            text = if (shareMeDirectReceiving) (if (isArabic) "إيقاف :8181" else "Stop :8181") else (if (isArabic) "استقبال :8181" else "Listen :8181"),
                            isPrimary = false,
                            accentColor = accent,
                            onClick = onToggle8181Receiver,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    LiquidGlassButton(
                        text = strings.scanQrConnect,
                        icon = Icons.Rounded.QrCodeScanner,
                        isPrimary = false,
                        onClick = onOpenQrScanner,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (shareMeDirectReceiving) {
                        if (!hotspot.active && telemetry.ssid.isNotBlank()) {
                            OutlinedTextField(
                                value = shareMeWifiPass,
                                onValueChange = { shareMeWifiPass = it },
                                label = {
                                    Text(
                                        if (isArabic) "كلمة سر الواي فاي '${telemetry.ssid}' (لرمز QR)"
                                        else "Wi-Fi Password for '${telemetry.ssid}' (optional)"
                                    )
                                },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else if (!hotspot.active) {
                            LiquidGlassButton(
                                text = strings.startLocalHotspot,
                                icon = Icons.Rounded.WifiTethering,
                                isPrimary = false,
                                onClick = onStartLocalHotspot,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        val smQr = shareMeQrPayloadProvider(shareMeWifiPass)
                        Text(
                            text = if (isArabic) "امسح هذا الرمز من كاميرا تطبيق ShareMe (إرسال):" else "Scan this QR directly in Xiaomi ShareMe (Send):",
                            color = accent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            QrBitmapImage(payload = smQr, modifier = Modifier.size(185.dp))
                        }
                    }

                    if (shareMeDirectLog.isNotEmpty()) {
                        shareMeDirectLog.take(6).forEach { line ->
                            Text("• $line", color = textSecondary, fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ShareItBridgeSection(
    strings: AppStrings,
    isArabic: Boolean,
    telemetry: NetworkTelemetry,
    probe: ShareItProbeResult?,
    statusText: String,
    discoveredBridgeHosts: List<DiscoveredBridgeHost>,
    scanningBridges: Boolean,
    bridgePrefillHost: String?,
    onOpenQrScanner: () -> Unit,
    onScanBridges: (List<Int>) -> Unit,
    onProbe: (String?) -> Unit,
    onDownloadLink: (String, String) -> Unit,
    onOpenPortal: (String) -> Unit
) {
    val settings = LocalGlassSettings.current
    val rose = Color(0xFFFB7185)
    val textPrimary = Color(settings.preset.textPrimary)
    val textSecondary = Color(settings.preset.textSecondary)
    var customIp by remember(telemetry.gatewayIp) {
        mutableStateOf(telemetry.gatewayIp.ifBlank { "192.168.43.1" })
    }

    androidx.compose.runtime.LaunchedEffect(bridgePrefillHost) {
        val raw = bridgePrefillHost ?: return@LaunchedEffect
        val host = raw.substringBefore(":").trim()
        val port = raw.substringAfter(":", "").trim()
        if (host.isNotBlank() && (port == "2999" || port == "8080")) {
            customIp = if (port == "2999") host else "$host:$port"
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        BridgeDiagnosticsCard(
            isArabic = isArabic,
            telemetry = telemetry,
            portsToScan = listOf(2999, 8080),
            discoveredHosts = discoveredBridgeHosts,
            scanning = scanningBridges,
            onScan = onScanBridges,
            onSelectHost = { host ->
                customIp = "${host.ip}:${host.port}"
                onProbe("${host.ip}:${host.port}")
            }
        )

        LiquidGlassCard(highlightAccent = rose) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(strings.shareItWebTitle, color = textPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text(strings.shareItWebDesc, color = textSecondary, fontSize = 12.sp)

                OutlinedTextField(
                    value = customIp,
                    onValueChange = { customIp = it },
                    label = { Text("SHAREit WebShare IP (:2999)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LiquidGlassButton(
                        text = strings.probeShareItGateway,
                        icon = Icons.Rounded.Http,
                        accentColor = rose,
                        onClick = { onProbe(customIp) },
                        modifier = Modifier.weight(1f)
                    )
                    LiquidGlassButton(
                        text = strings.scanQrConnect,
                        icon = Icons.Rounded.QrCodeScanner,
                        isPrimary = false,
                        onClick = onOpenQrScanner,
                        modifier = Modifier.weight(1f)
                    )
                }

                LiquidGlassButton(
                    text = strings.openShareItPortal,
                    icon = Icons.Rounded.Public,
                    isPrimary = false,
                    accentColor = rose,
                    onClick = {
                        val target = probe?.takeIf { it.reachable }?.baseUrl ?: run {
                            val clean = customIp.trim().ifBlank { "192.168.43.1" }
                            when {
                                clean.startsWith("http://", true) || clean.startsWith("https://", true) -> clean
                                clean.contains(":") -> "http://$clean"
                                else -> "http://$clean:2999"
                            }
                        }
                        onOpenPortal(target)
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                if (statusText.isNotBlank()) {
                    Text(statusText, color = rose, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }

                if (probe != null && probe.detectedLinks.isNotEmpty()) {
                    Text(
                        text = if (isArabic) "ملفات متوفرة للتنزيل الفوري:" else "Available Files:",
                        color = textPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                    probe.detectedLinks.forEach { (label, link) ->
                        LiquidGlassCard(
                            cornerRadius = 14.dp,
                            contentPadding = PaddingValues(10.dp),
                            onClick = { onDownloadLink(link, label) }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(label, color = textPrimary, fontSize = 12.sp, modifier = Modifier.weight(1f))
                                Icon(Icons.Rounded.Download, null, tint = rose)
                            }
                        }
                    }
                }
            }
        }

        // Honest Technical Note (SHAREit stays isolated in SHAREit mode)
        LiquidGlassCard {
            Text(
                text = strings.shareItHonestNote,
                color = textSecondary,
                fontSize = 12.sp,
                lineHeight = 18.sp
            )
        }
    }
}

@Composable
private fun WebShareSection(
    strings: AppStrings,
    isArabic: Boolean,
    status: WebShareStatus,
    hotspot: HotspotSessionInfo,
    selectedCount: Int,
    onPickFiles: () -> Unit,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onStartHotspot: () -> Unit
) {
    val settings = LocalGlassSettings.current
    val gold = Color(0xFFFBBF24)
    val textPrimary = Color(settings.preset.textPrimary)
    val textSecondary = Color(settings.preset.textSecondary)

    LiquidGlassCard(highlightAccent = gold) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(strings.webShareServerTitle, color = textPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Text(strings.webShareServerDesc, color = textSecondary, fontSize = 12.sp)

            if (status.running) {
                LiquidGlassBadge(
                    text = "${status.url} • $selectedCount file(s)",
                    color = Color(0xFF34D399)
                )
                QrBitmapImage(payload = status.url, modifier = Modifier.size(200.dp))
                if (hotspot.active) {
                    Text(
                        text = "Wi-Fi: ${hotspot.ssid}  |  Pass: ${hotspot.passphrase}",
                        color = textSecondary,
                        fontSize = 12.sp
                    )
                }
                if (status.uploadedFilesCount > 0) {
                    Text(
                        text = if (isArabic) "تم استلام ${status.uploadedFilesCount} ملف عبر الويب (${status.lastUploadName})"
                        else "Received ${status.uploadedFilesCount} web upload(s) (${status.lastUploadName})",
                        color = gold,
                        fontSize = 12.sp
                    )
                }
            }

            LiquidGlassButton(
                text = if (isArabic) "اختيار ملفات للمشاركة ($selectedCount)" else "Pick Files to Share ($selectedCount)",
                icon = Icons.Rounded.Folder,
                isPrimary = false,
                accentColor = gold,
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
                    accentColor = gold,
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

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun ShareItPortalDialog(
    url: String,
    isArabic: Boolean,
    onBindWifiForBridge: (Boolean) -> Unit,
    onDismiss: () -> Unit,
    onDownloadTriggered: (String, String) -> Unit
) {
    val settings = LocalGlassSettings.current
    val textPrimary = Color(settings.preset.textPrimary)
    val textSecondary = Color(settings.preset.textSecondary)

    DisposableEffect(Unit) {
        onBindWifiForBridge(true)
        onDispose {
            onBindWifiForBridge(false)
        }
    }

    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var loadProgress by remember { mutableIntStateOf(0) }
    var pageError by remember { mutableStateOf<String?>(null) }
    var pendingFileCallback by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        val cb = pendingFileCallback
        pendingFileCallback = null
        cb?.onReceiveValue(uris.toTypedArray())
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        LiquidGlassCard(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            cornerRadius = 24.dp
        ) {
            Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isArabic) "بوابة SHAREit WebShare ($url)" else "SHAREit WebShare ($url)",
                        color = textPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = {
                        pageError = null
                        webViewRef?.reload()
                    }) {
                        Icon(Icons.Rounded.Refresh, null, tint = textPrimary)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, null, tint = textPrimary)
                    }
                }
                if (loadProgress in 1..99) {
                    LinearProgressIndicator(
                        progress = { loadProgress / 100f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(999.dp))
                    )
                }
                if (pageError != null) {
                    Text(
                        text = if (isArabic) "تعذر فتح الصفحة ($pageError) — تأكد من تفعيل WebShare في SHAREit والاتصال بنقطته" else "Load error: $pageError",
                        color = Color(0xFFFB7185),
                        fontSize = 11.sp
                    )
                } else {
                    Text(
                        text = if (isArabic) "تم ربط الشبكة تلقائياً بالواي فاي متجاوزاً 4G/5G" else "Bound directly to Wi-Fi hotspot (bypassing Cellular)",
                        color = textSecondary,
                        fontSize = 11.sp
                    )
                }
                AndroidView(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(16.dp)),
                    factory = { ctx ->
                        WebView(ctx).apply {
                            this.settings.javaScriptEnabled = true
                            this.settings.domStorageEnabled = true
                            this.settings.allowFileAccess = true
                            this.settings.allowContentAccess = true
                            webViewClient = object : WebViewClient() {
                                override fun onReceivedError(
                                    view: WebView?,
                                    request: WebResourceRequest?,
                                    error: WebResourceError?
                                ) {
                                    if (request?.isForMainFrame == true) {
                                        pageError = error?.description?.toString() ?: "Unreachable"
                                    }
                                }

                                override fun onPageFinished(view: WebView?, finishedUrl: String?) {
                                    loadProgress = 100
                                }
                            }
                            webChromeClient = object : WebChromeClient() {
                                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                    loadProgress = newProgress
                                }

                                override fun onShowFileChooser(
                                    webView: WebView?,
                                    filePathCallback: ValueCallback<Array<Uri>>?,
                                    fileChooserParams: FileChooserParams?
                                ): Boolean {
                                    pendingFileCallback?.onReceiveValue(null)
                                    pendingFileCallback = filePathCallback
                                    val accept = fileChooserParams?.acceptTypes
                                        ?.filter { it.isNotBlank() }
                                        ?.toTypedArray()
                                        ?.takeIf { it.isNotEmpty() }
                                        ?: arrayOf("*/*")
                                    filePicker.launch(accept)
                                    return true
                                }
                            }
                            setDownloadListener(DownloadListener { dlUrl, _, contentDisposition, _, _ ->
                                val name = contentDisposition
                                    ?.substringAfter("filename=", "")
                                    ?.trim('"')
                                    ?.ifBlank { dlUrl.substringAfterLast('/').substringBefore('?') }
                                    ?: "shareit_download"
                                onDownloadTriggered(dlUrl, name)
                            })
                            webViewRef = this
                            loadUrl(url)
                        }
                    }
                )
            }
        }
    }
}
