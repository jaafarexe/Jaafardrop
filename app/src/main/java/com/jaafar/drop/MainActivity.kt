package com.jaafar.drop

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.jaafar.drop.data.StringsProvider
import com.jaafar.drop.model.ActiveTransferState
import com.jaafar.drop.model.AppLanguage
import com.jaafar.drop.model.FileCategory
import com.jaafar.drop.model.SessionRole
import com.jaafar.drop.model.TransferMode
import com.jaafar.drop.ui.components.QrBitmapImage
import com.jaafar.drop.ui.components.QrScannerDialog
import com.jaafar.drop.ui.screens.FilesBrowserScreen
import com.jaafar.drop.ui.screens.HistoryScreen
import com.jaafar.drop.ui.screens.HomeHubScreen
import com.jaafar.drop.ui.screens.ThemeStudioScreen
import com.jaafar.drop.ui.screens.TransferSessionScreen
import com.jaafar.drop.ui.theme.JaafardropTheme
import com.jaafar.drop.ui.theme.LiquidGlassBackdrop
import com.jaafar.drop.ui.theme.LiquidGlassBadge
import com.jaafar.drop.ui.theme.LiquidGlassBottomBar
import com.jaafar.drop.ui.theme.LiquidGlassButton
import com.jaafar.drop.ui.theme.LiquidGlassCard
import com.jaafar.drop.ui.theme.LocalGlassSettings
import com.jaafar.drop.ui.theme.NavTabItem
import com.jaafar.drop.ui.viewmodel.MainViewModel
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {

    private var pendingIncomingUris: List<Uri> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        pendingIncomingUris = extractSharedUris(intent)

        setContent {
            val vm: MainViewModel = viewModel()
            val glassSettings by vm.glassSettings.collectAsState()
            val isDark = glassSettings.preset.isDark

            LaunchedEffect(isDark) {
                enableEdgeToEdge(
                    statusBarStyle = if (isDark) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                    },
                    navigationBarStyle = if (isDark) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                    }
                )
            }

            LaunchedEffect(pendingIncomingUris) {
                if (pendingIncomingUris.isNotEmpty()) {
                    vm.addSystemPickedUris(pendingIncomingUris)
                    vm.openSendSessionWithQr(autoOpenScanner = true)
                    pendingIncomingUris = emptyList()
                }
            }
            JaafardropRoot(vm)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        pendingIncomingUris = extractSharedUris(intent)
    }

    private fun extractSharedUris(intent: Intent?): List<Uri> {
        if (intent == null) return emptyList()
        return when (intent.action) {
            Intent.ACTION_SEND -> {
                val uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_STREAM)
                }
                listOfNotNull(uri)
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                val list = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM)
                }
                list ?: emptyList()
            }
            else -> emptyList()
        }
    }
}

@Composable
private fun JaafardropRoot(vm: MainViewModel) {
    val context = LocalContext.current
    val language by vm.language.collectAsState()
    val deviceName by vm.deviceName.collectAsState()
    val glassSettings by vm.glassSettings.collectAsState()
    val currentTab by vm.currentTab.collectAsState()
    val isConnectSheetOpen by vm.isConnectSheetOpen.collectAsState()
    val activeMode by vm.activeTransferMode.collectAsState()
    val sessionRole by vm.sessionRole.collectAsState()
    val telemetry by vm.telemetry.collectAsState()
    val hotspot by vm.hotspotState.collectAsState()
    val selectedFiles by vm.selectedFiles.collectAsState()
    val transferState by vm.transferState.collectAsState()
    val sessionReceivedFiles by vm.sessionReceivedFiles.collectAsState()
    val receiverListening by vm.receiverListening.collectAsState()
    val discoveredPeers by vm.allDiscoveredPeers.collectAsState()
    val webShareStatus by vm.webShareStatus.collectAsState()
    val history by vm.history.collectAsState()
    val bannerMessage by vm.bannerMessage.collectAsState()

    val activeFileCategory by vm.activeFileCategory.collectAsState()
    val categoryFiles by vm.categoryFiles.collectAsState()
    val filesLoading by vm.filesLoading.collectAsState()
    val currentStorageDir by vm.currentStorageDir.collectAsState()
    val storageEntries by vm.storageEntries.collectAsState()

    val ftpConnected by vm.ftpConnected.collectAsState()
    val ftpCurrentPath by vm.ftpCurrentPath.collectAsState()
    val ftpEntries by vm.ftpEntries.collectAsState()
    val ftpStatusText by vm.ftpStatusText.collectAsState()
    val ftpServerRunning by vm.ftpServerRunning.collectAsState()
    val ftpServerUrl by vm.ftpServerUrl.collectAsState()

    val shareMeDirectReceiving by vm.shareMeDirectReceiving.collectAsState()
    val shareMeDirectLog by vm.shareMeDirectLog.collectAsState()
    val shareItProbe by vm.shareItProbe.collectAsState()
    val shareItStatus by vm.shareItStatus.collectAsState()
    val shareItPortalUrl by vm.shareItPortalUrl.collectAsState()
    val discoveredBridgeHosts by vm.discoveredBridgeHosts.collectAsState()
    val scanningBridges by vm.scanningBridges.collectAsState()
    val bridgePrefillHost by vm.bridgePrefillHost.collectAsState()

    val showQrScanner by vm.showQrScanner.collectAsState()
    val showWebShareDialog by vm.showWebSharePortalDialog.collectAsState()

    val requiredPermissions = remember {
        buildList {
            add(Manifest.permission.ACCESS_FINE_LOCATION)
            add(Manifest.permission.ACCESS_COARSE_LOCATION)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.NEARBY_WIFI_DEVICES)
                add(Manifest.permission.POST_NOTIFICATIONS)
                add(Manifest.permission.READ_MEDIA_IMAGES)
                add(Manifest.permission.READ_MEDIA_VIDEO)
                add(Manifest.permission.READ_MEDIA_AUDIO)
            } else {
                add(Manifest.permission.READ_EXTERNAL_STORAGE)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(Manifest.permission.BLUETOOTH_SCAN)
                add(Manifest.permission.BLUETOOTH_CONNECT)
            }
        }
    }

    var permRefreshTick by remember { mutableIntStateOf(0) }
    val hasMissingPerms = remember(permRefreshTick) {
        requiredPermissions.any {
            ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
        }
    }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        permRefreshTick++
        vm.telemetryMonitor.refreshNow()
        vm.loadCategory(activeFileCategory)
    }

    LaunchedEffect(bannerMessage) {
        if (bannerMessage != null) {
            delay(4200)
            vm.dismissBanner()
        }
    }

    BackHandler(enabled = isConnectSheetOpen) {
        vm.closeConnectSheet()
    }

    val strings = StringsProvider.get(language)
    val layoutDir = if (language.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    val isArabic = language == AppLanguage.AR

    CompositionLocalProvider(LocalLayoutDirection provides layoutDir) {
        JaafardropTheme(settings = glassSettings) {
            Box(modifier = Modifier.fillMaxSize()) {
                LiquidGlassBackdrop(settings = glassSettings)

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .safeDrawingPadding()
                ) {
                    if (isConnectSheetOpen) {
                        TransferSessionScreen(
                            strings = strings,
                            language = language,
                            activeMode = activeMode,
                            sessionRole = sessionRole,
                            telemetry = telemetry,
                            hotspot = hotspot,
                            transferState = transferState,
                            sessionReceivedFiles = sessionReceivedFiles,
                            receiverListening = receiverListening,
                            discoveredPeers = discoveredPeers,
                            selectedFiles = selectedFiles,
                            jaafardropQrPayload = vm.currentJaafardropQrPayload(),
                            webShareStatus = webShareStatus,
                            ftpConnected = ftpConnected,
                            ftpCurrentPath = ftpCurrentPath,
                            ftpEntries = ftpEntries,
                            ftpStatusText = ftpStatusText,
                            ftpServerRunning = ftpServerRunning,
                            ftpServerUrl = ftpServerUrl,
                            shareMeDirectReceiving = shareMeDirectReceiving,
                            shareMeDirectLog = shareMeDirectLog,
                            shareItProbe = shareItProbe,
                            shareItStatus = shareItStatus,
                            shareItPortalUrl = shareItPortalUrl,
                            discoveredBridgeHosts = discoveredBridgeHosts,
                            scanningBridges = scanningBridges,
                            bridgePrefillHost = bridgePrefillHost,
                            shareMeQrPayloadProvider = { pass -> vm.currentShareMeQrPayload(pass) },
                            onBack = { vm.closeConnectSheet() },
                            onPickFiles = { vm.selectTab(1) },
                            onOpenQrScanner = { vm.setShowQrScanner(true) },
                            onStart5GhzGroup = { vm.startUltraFastReceiveMode() },
                            onStartLocalHotspot = { vm.startLocalHotspotWithWebShare() },
                            onStopAllBroadcasts = { vm.stopBroadcastAndServers() },
                            onStartPeerDiscovery = { vm.startPeerDiscovery() },
                            onSendToPeer = { vm.sendSelectedToPeer(it) },
                            onSendToManualIp = { ip, port -> vm.sendSelectedToManualIp(ip, port) },
                            onCancelTransfer = { vm.cancelAllTransfers() },
                            onDismissTransferState = { vm.transferEngine.setExternalState(ActiveTransferState()) },
                            onClearReceivedFiles = { vm.clearSessionReceivedFiles() },
                            onConnectFtp = { h, p, u, pw -> vm.connectShareMeFtp(h, p, u, pw) },
                            onDisconnectFtp = { vm.disconnectShareMeFtp() },
                            onDownloadFtpEntry = { vm.downloadShareMeFtpEntry(it) },
                            onNavigateUpFtp = { vm.navigateUpShareMeFtp() },
                            onUploadSelectedFtp = { vm.uploadSelectedToShareMeFtp() },
                            onToggleFtpServer = { vm.toggleShareMeFtpServer() },
                            onToggleShareMe8181Receiver = { vm.toggleShareMeDirect8181Receiver() },
                            onSendShareMe8181 = { ip, port -> vm.sendSelectedViaShareMeDirect(ip, port) },
                            onScanBridges = { ports -> vm.scanLanForBridges(ports) },
                            onBindWifiForBridge = { en -> vm.bindWifiForBridge(en) },
                            onProbeShareIt = { vm.probeShareIt(it) },
                            onDownloadShareItUrl = { u, name -> vm.downloadShareItLink(u, name) },
                            onOpenShareItPortal = { vm.openShareItPortal(it) },
                            onCloseShareItPortal = { vm.closeShareItPortal() },
                            onStartWebShare = { vm.startWebShareWithHotspotIfNeeded() },
                            onStopWebShare = { vm.webShareServer.stop() }
                        )
                    } else {
                        when (currentTab) {
                            0 -> HomeHubScreen(
                                strings = strings,
                                language = language,
                                deviceName = deviceName,
                                telemetry = telemetry,
                                hotspot = hotspot,
                                selectedCount = selectedFiles.size,
                                hasMissingPermissions = hasMissingPerms,
                                onRequestPermissions = { permLauncher.launch(requiredPermissions.toTypedArray()) },
                                onToggleLanguage = { vm.toggleLanguage() },
                                onOpenThemes = { vm.selectTab(3) },
                                onOpenSendFiles = {
                                    vm.setActiveMode(TransferMode.JAAFARDROP)
                                    vm.selectTab(1)
                                },
                                onOpenAppsExtractor = {
                                    vm.setActiveMode(TransferMode.JAAFARDROP)
                                    vm.loadCategory(FileCategory.APPS)
                                    vm.selectTab(1)
                                },
                                onStartReceive5Ghz = { vm.openReceiveSession5Ghz() },
                                onSelectMode = { mode ->
                                    when (mode) {
                                        TransferMode.JAAFARDROP -> vm.openSendSessionWithQr(autoOpenScanner = true)
                                        TransferMode.WEBSHARE -> {
                                            vm.startWebShareWithHotspotIfNeeded()
                                            vm.openConnectSheet(TransferMode.WEBSHARE, SessionRole.SEND)
                                        }
                                        else -> vm.openConnectSheet(mode, SessionRole.SEND)
                                    }
                                },
                                onOpenQrScanner = { vm.setShowQrScanner(true) },
                                onShareAppWebQr = { vm.startApkWebShareBeam() },
                                onShareAppSystem = { vm.shareOwnApkViaSystem() }
                            )

                            1 -> FilesBrowserScreen(
                                strings = strings,
                                fileRepo = vm.fileRepo,
                                activeCategory = activeFileCategory,
                                categoryFiles = categoryFiles,
                                selectedFiles = selectedFiles,
                                loading = filesLoading,
                                currentStorageDir = currentStorageDir,
                                storageEntries = storageEntries,
                                onSelectCategory = { vm.loadCategory(it) },
                                onToggleFile = { vm.toggleFileSelection(it) },
                                onBrowseDir = { vm.browseDirectory(it) },
                                onNavigateUpDir = { vm.navigateUpDirectory() },
                                onSystemPickedUris = { vm.addSystemPickedUris(it) },
                                onClearSelection = { vm.clearSelectedFiles() },
                                onSendNow = {
                                    if (activeMode == TransferMode.JAAFARDROP) {
                                        vm.openSendSessionWithQr(autoOpenScanner = true)
                                    } else {
                                        vm.openConnectSheet(activeMode, SessionRole.SEND)
                                    }
                                }
                            )

                            2 -> HistoryScreen(
                                strings = strings,
                                language = language,
                                history = history,
                                onClearHistory = { vm.clearHistory() }
                            )

                            3 -> ThemeStudioScreen(
                                strings = strings,
                                language = language,
                                deviceName = deviceName,
                                glassSettings = glassSettings,
                                onSelectPreset = { vm.applyThemePreset(it) },
                                onUpdateSettings = { vm.updateGlassSettings(it) },
                                onToggleLanguage = { vm.toggleLanguage() },
                                onSaveDeviceName = { vm.updateDeviceName(it) }
                            )
                        }
                    }

                    // Transient Glass Toast Banner
                    bannerMessage?.let { msg ->
                        LiquidGlassCard(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            cornerRadius = 999.dp,
                            isFloatingGlass = true,
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                            onClick = { vm.dismissBanner() }
                        ) {
                            Text(
                                text = msg,
                                color = Color(glassSettings.preset.textPrimary),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }

                    // Apple 4-Tab Floating Liquid Glass Capsule + Detached Companion QR Button
                    LiquidGlassBottomBar(
                        items = listOf(
                            NavTabItem("home", strings.navHome, Icons.Rounded.Home),
                            NavTabItem("files", strings.navFiles, Icons.Rounded.Folder),
                            NavTabItem("history", strings.navHistory, Icons.Rounded.History),
                            NavTabItem("me", strings.navThemes, Icons.Rounded.Person)
                        ),
                        selectedIndex = if (isConnectSheetOpen) 0 else currentTab,
                        onSelect = { vm.selectTab(it) },
                        companionIcon = Icons.Rounded.QrCodeScanner,
                        companionContentDescription = strings.scanQrConnect,
                        onCompanionClick = { vm.setShowQrScanner(true) },
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )
                }

                if (showQrScanner) {
                    QrScannerDialog(
                        isArabic = isArabic,
                        onDismiss = { vm.setShowQrScanner(false) },
                        onQrScanned = { raw -> vm.handleScannedQrSmart(raw) }
                    )
                }

                if (showWebShareDialog) {
                    ApkBeamDialog(
                        isArabic = isArabic,
                        webUrl = webShareStatus.url.ifBlank { "http://${hotspot.hostIp.ifBlank { telemetry.localIp }}:${vm.webShareServer.actualPort}" },
                        hotspotSsid = hotspot.ssid,
                        hotspotPass = hotspot.passphrase,
                        onShareSystem = { vm.shareOwnApkViaSystem() },
                        onDismiss = { vm.toggleWebSharePortalDialog(false) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ApkBeamDialog(
    isArabic: Boolean,
    webUrl: String,
    hotspotSsid: String,
    hotspotPass: String,
    onShareSystem: () -> Unit,
    onDismiss: () -> Unit
) {
    val settings = LocalGlassSettings.current
    val textPrimary = Color(settings.preset.textPrimary)
    val textSecondary = Color(settings.preset.textSecondary)
    val apkUrl = "${webUrl.trimEnd('/')}/download-app"

    Dialog(onDismissRequest = onDismiss) {
        LiquidGlassCard(cornerRadius = 28.dp, isFloatingGlass = true) {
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
                    Text(
                        text = if (isArabic) "إرسال Jaafardrop لصديقك" else "Beam Jaafardrop App",
                        color = textPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, null, tint = textPrimary)
                    }
                }
                Text(
                    text = if (isArabic) {
                        "1) يتصل الهاتف الآخر بنفس الواي فاي أو نقطة الاتصال\n2) يمسح رمز QR بالكاميرا ليحمّل Jaafardrop.apk فوراً بدون إنترنت"
                    } else {
                        "1) Connect the other phone to the hotspot/Wi-Fi\n2) Scan this QR with any camera to download Jaafardrop.apk offline"
                    },
                    color = textSecondary,
                    fontSize = 12.sp
                )
                if (hotspotSsid.isNotBlank()) {
                    LiquidGlassBadge(
                        text = "Wi-Fi: $hotspotSsid  |  Pass: $hotspotPass",
                        color = Color(0xFF34C759)
                    )
                }
                QrBitmapImage(payload = apkUrl, modifier = Modifier.size(200.dp))
                Text(apkUrl, color = Color(settings.activeAccent), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                LiquidGlassButton(
                    text = if (isArabic) "أو أرسل ملف APK بالمشاركة السريعة" else "Or Share APK via System",
                    icon = Icons.Rounded.Share,
                    onClick = onShareSystem,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
