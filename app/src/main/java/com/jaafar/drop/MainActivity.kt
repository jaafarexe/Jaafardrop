package com.jaafar.drop

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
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
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.jaafar.drop.data.StringsProvider
import com.jaafar.drop.model.ActiveTransferState
import com.jaafar.drop.model.AppLanguage
import com.jaafar.drop.model.SessionRole
import com.jaafar.drop.model.TransferMode
import com.jaafar.drop.network.SystemReadinessHelper
import com.jaafar.drop.ui.components.QrBitmapImage
import com.jaafar.drop.ui.components.QrScannerDialog
import com.jaafar.drop.ui.screens.FilesBrowserScreen
import com.jaafar.drop.ui.screens.HistoryScreen
import com.jaafar.drop.ui.screens.HomeHubScreen
import com.jaafar.drop.ui.screens.PreparationsScreen
import com.jaafar.drop.ui.screens.ThemeStudioScreen
import com.jaafar.drop.ui.screens.TransferSessionScreen
import com.jaafar.drop.ui.screens.VpnWarningDialog
import com.jaafar.drop.ui.theme.JaafardropTheme
import com.jaafar.drop.ui.theme.LiquidGlassBackdrop
import com.jaafar.drop.ui.theme.LiquidGlassBadge
import com.jaafar.drop.ui.theme.LiquidGlassBottomBar
import com.jaafar.drop.ui.theme.LiquidGlassButton
import com.jaafar.drop.ui.theme.LiquidGlassCard
import com.jaafar.drop.ui.theme.LocalGlassSettings
import com.jaafar.drop.ui.theme.NavTabItem
import com.jaafar.drop.ui.viewmodel.MainViewModel
import com.jaafar.drop.ui.viewmodel.PendingFlowAction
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
                    vm.requestStartFlow(PendingFlowAction.SEND)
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
    val activity = context as? Activity
    val lifecycleOwner = LocalLifecycleOwner.current

    val language by vm.language.collectAsState()
    val deviceName by vm.deviceName.collectAsState()
    val glassSettings by vm.glassSettings.collectAsState()
    val currentTab by vm.currentTab.collectAsState()
    val showHistoryScreen by vm.showHistoryScreen.collectAsState()
    val preparationsRole by vm.preparationsRole.collectAsState()
    val pendingVpnFlow by vm.pendingVpnFlow.collectAsState()
    val isConnectSheetOpen by vm.isConnectSheetOpen.collectAsState()
    val activeMode by vm.activeTransferMode.collectAsState()
    val sessionRole by vm.sessionRole.collectAsState()
    val webClientTarget by vm.webClientTarget.collectAsState()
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

    val filesOverviewMode by vm.filesOverviewMode.collectAsState()
    val categoryCounts by vm.categoryCounts.collectAsState()
    val storageStats by vm.storageStats.collectAsState()
    val recentGroups by vm.recentGroups.collectAsState()
    val activeFileCategory by vm.activeFileCategory.collectAsState()
    val categoryFiles by vm.categoryFiles.collectAsState()
    val filesLoading by vm.filesLoading.collectAsState()
    val currentStorageDir by vm.currentStorageDir.collectAsState()
    val storageEntries by vm.storageEntries.collectAsState()

    val showQrScanner by vm.showQrScanner.collectAsState()
    val showWebShareDialog by vm.showWebSharePortalDialog.collectAsState()

    // Auto Max Brightness while on Receive QR screen (with instant restore when leaving or toggled off)
    val shouldBoostBrightness = isConnectSheetOpen &&
        preparationsRole == null &&
        activeMode == TransferMode.JAAFARDROP &&
        sessionRole == SessionRole.RECEIVE &&
        glassSettings.autoBoostBrightnessOnReceive

    DisposableEffect(shouldBoostBrightness) {
        val window = activity?.window
        val prevBrightness = window?.attributes?.screenBrightness ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        if (shouldBoostBrightness && window != null) {
            val lp = window.attributes
            lp.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_FULL
            window.attributes = lp
        }
        onDispose {
            if (shouldBoostBrightness && window != null) {
                val lp = window.attributes
                lp.screenBrightness = prevBrightness
                window.attributes = lp
            }
        }
    }

    // Track live VPN status for Home badge
    var isVpnActive by remember { mutableStateOf(SystemReadinessHelper.readState(context).isVpnActive) }
    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                isVpnActive = SystemReadinessHelper.readState(context).isVpnActive
                vm.telemetryMonitor.refreshNow()
                if (currentTab == 1 && filesOverviewMode) {
                    vm.refreshFilesOverview()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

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
        vm.refreshFilesOverview()
    }

    LaunchedEffect(bannerMessage) {
        if (bannerMessage != null) {
            delay(4000)
            vm.dismissBanner()
        }
    }

    BackHandler(enabled = showHistoryScreen || preparationsRole != null || isConnectSheetOpen || (currentTab == 1 && !filesOverviewMode)) {
        when {
            showHistoryScreen -> vm.closeHistory()
            preparationsRole != null -> vm.closePreparations()
            isConnectSheetOpen -> vm.closeConnectSheet()
            currentTab == 1 && !filesOverviewMode -> {
                if (!vm.navigateUpDirectory()) vm.backToFilesOverview()
            }
        }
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
                    when {
                        showHistoryScreen -> {
                            HistoryScreen(
                                strings = strings,
                                language = language,
                                history = history,
                                onBack = { vm.closeHistory() },
                                onClearHistory = { vm.clearHistory() }
                            )
                        }

                        preparationsRole != null -> {
                            PreparationsScreen(
                                strings = strings,
                                language = language,
                                role = preparationsRole!!,
                                deviceName = deviceName,
                                autoBoostBrightness = glassSettings.autoBoostBrightnessOnReceive,
                                onToggleAutoBrightness = { enabled ->
                                    vm.updateGlassSettings { it.copy(autoBoostBrightnessOnReceive = enabled) }
                                },
                                onRequestPermissions = { permLauncher.launch(requiredPermissions.toTypedArray()) },
                                onBack = { vm.closePreparations() },
                                onNext = { vm.completePreparations() }
                            )
                        }

                        isConnectSheetOpen -> {
                            TransferSessionScreen(
                                strings = strings,
                                language = language,
                                activeMode = activeMode,
                                sessionRole = sessionRole,
                                webClientTarget = webClientTarget,
                                autoBoostBrightness = glassSettings.autoBoostBrightnessOnReceive,
                                telemetry = telemetry,
                                hotspot = hotspot,
                                transferState = transferState,
                                sessionReceivedFiles = sessionReceivedFiles,
                                receiverListening = receiverListening,
                                discoveredPeers = discoveredPeers,
                                selectedFiles = selectedFiles,
                                jaafardropQrPayload = vm.currentJaafardropQrPayload(),
                                webShareStatus = webShareStatus,
                                onBack = { vm.closeConnectSheet() },
                                onPickFiles = { vm.selectTab(1) },
                                onOpenQrScanner = { vm.setShowQrScanner(true) },
                                onStart5GhzGroup = { vm.startUltraFastReceiveMode() },
                                onStartLocalHotspot = { vm.startLocalHotspotWithWebShare() },
                                onStopAllBroadcasts = { vm.stopBroadcastAndServers() },
                                onStartPeerDiscovery = { vm.startPeerDiscovery() },
                                onSendToPeer = { vm.sendSelectedToPeer(it) },
                                onSendToManualIp = { ip, port -> vm.sendSelectedToManualIp(ip, port) },
                                onToggleAutoBrightness = { enabled ->
                                    vm.updateGlassSettings { it.copy(autoBoostBrightnessOnReceive = enabled) }
                                },
                                onCancelTransfer = { vm.cancelAllTransfers() },
                                onDismissTransferState = { vm.transferEngine.setExternalState(ActiveTransferState()) },
                                onClearReceivedFiles = { vm.clearSessionReceivedFiles() },
                                onStartWebShare = { vm.startWebShareWithHotspotIfNeeded() },
                                onStopWebShare = { vm.webShareServer.stop() }
                            )
                        }

                        else -> {
                            when (currentTab) {
                                0 -> HomeHubScreen(
                                    strings = strings,
                                    language = language,
                                    deviceName = deviceName,
                                    telemetry = telemetry,
                                    hotspot = hotspot,
                                    selectedCount = selectedFiles.size,
                                    hasMissingPermissions = hasMissingPerms,
                                    isVpnActive = isVpnActive,
                                    onRequestPermissions = { permLauncher.launch(requiredPermissions.toTypedArray()) },
                                    onOpenVpnSettings = { SystemReadinessHelper.openVpnSettings(context) },
                                    onOpenHistory = { vm.openHistory() },
                                    onOpenQrScanner = { vm.setShowQrScanner(true) },
                                    onStartSendFlow = { vm.requestStartFlow(PendingFlowAction.SEND) },
                                    onStartReceiveFlow = { vm.requestStartFlow(PendingFlowAction.RECEIVE) },
                                    onConnectPc = { vm.requestStartFlow(PendingFlowAction.PC) },
                                    onConnectIos = { vm.requestStartFlow(PendingFlowAction.IOS) },
                                    onInviteFriends = { vm.startApkWebShareBeam() }
                                )

                                1 -> FilesBrowserScreen(
                                    strings = strings,
                                    language = language,
                                    fileRepo = vm.fileRepo,
                                    isOverview = filesOverviewMode,
                                    categoryCounts = categoryCounts,
                                    storageStats = storageStats,
                                    recentGroups = recentGroups,
                                    activeCategory = activeFileCategory,
                                    categoryFiles = categoryFiles,
                                    selectedFiles = selectedFiles,
                                    loading = filesLoading,
                                    currentStorageDir = currentStorageDir,
                                    storageEntries = storageEntries,
                                    onOpenCategory = { vm.openFileCategory(it) },
                                    onBackToOverview = { vm.backToFilesOverview() },
                                    onToggleFile = { vm.toggleFileSelection(it) },
                                    onBrowseDir = { vm.browseDirectory(it) },
                                    onNavigateUpDir = { vm.navigateUpDirectory() },
                                    onSystemPickedUris = { vm.addSystemPickedUris(it) },
                                    onClearSelection = { vm.clearSelectedFiles() },
                                    onOpenHistory = { vm.openHistory() },
                                    onSendNow = { vm.requestStartFlow(PendingFlowAction.SEND) }
                                )

                                2 -> ThemeStudioScreen(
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

                    // Ultra-Clean 3-Tab Floating Liquid Glass Pill Bar (hidden during Preparations so NEXT stays focused)
                    if (preparationsRole == null && !showHistoryScreen && !isConnectSheetOpen) {
                        LiquidGlassBottomBar(
                            items = listOf(
                                NavTabItem("home", strings.navHome, Icons.Rounded.Home),
                                NavTabItem("files", strings.navFiles, Icons.Rounded.Folder),
                                NavTabItem("me", strings.navMe, Icons.Rounded.Person)
                            ),
                            selectedIndex = currentTab,
                            onSelect = { vm.selectTab(it) },
                            modifier = Modifier.align(Alignment.BottomCenter)
                        )
                    }
                }

                if (pendingVpnFlow != PendingFlowAction.NONE) {
                    VpnWarningDialog(
                        strings = strings,
                        onSkip = { vm.skipVpnWarning() },
                        onOpenVpnSettings = { SystemReadinessHelper.openVpnSettings(context) },
                        onDismiss = { vm.dismissVpnWarning() }
                    )
                }

                if (showQrScanner) {
                    QrScannerDialog(
                        isArabic = isArabic,
                        onDismiss = { vm.setShowQrScanner(false) },
                        onQrScanned = { raw -> vm.handleScannedQr(raw) }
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
                        text = if (isArabic) "دعوة صديق — Jaafardrop" else "Invite a Friend",
                        color = textPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, null, tint = textPrimary)
                    }
                }
                Text(
                    text = if (isArabic) {
                        "1) يتصل الهاتف الآخر بنفس الواي فاي أو نقطة الاتصال\n2) يمسح الرمز لتحميل Jaafardrop.apk بدون إنترنت"
                    } else {
                        "1) Join the same Wi-Fi/hotspot on the other phone\n2) Scan this QR to download Jaafardrop.apk offline"
                    },
                    color = textSecondary,
                    fontSize = 12.sp
                )
                if (hotspotSsid.isNotBlank()) {
                    LiquidGlassBadge(
                        text = "Wi-Fi: $hotspotSsid  |  $hotspotPass",
                        color = Color(0xFF34C759)
                    )
                }
                QrBitmapImage(payload = apkUrl, modifier = Modifier.size(205.dp))
                Text(apkUrl, color = Color(settings.activeAccent), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                LiquidGlassButton(
                    text = if (isArabic) "أو شارك ملف APK مباشرة" else "Or Share APK via System",
                    icon = Icons.Rounded.Share,
                    onClick = onShareSystem,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
