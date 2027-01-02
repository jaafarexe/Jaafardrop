package com.jaafar.drop.ui.viewmodel

import android.app.Application
import android.content.Intent
import android.os.Environment
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.jaafar.drop.data.CategoryCounts
import com.jaafar.drop.data.DeviceFileOpener
import com.jaafar.drop.data.FileCatalogRepository
import com.jaafar.drop.data.PreferencesStore
import com.jaafar.drop.data.RecentFileGroup
import com.jaafar.drop.data.StorageEntry
import com.jaafar.drop.data.StorageStats
import com.jaafar.drop.model.ActiveTransferState
import com.jaafar.drop.model.AppLanguage
import com.jaafar.drop.model.FileCategory
import com.jaafar.drop.model.GlassSettings
import com.jaafar.drop.model.GlassThemePreset
import com.jaafar.drop.model.NetworkTelemetry
import com.jaafar.drop.model.ParsedQrPayload
import com.jaafar.drop.model.PeerDevice
import com.jaafar.drop.model.QrPayloadCodec
import com.jaafar.drop.model.ReceivedFileRecord
import com.jaafar.drop.model.SessionRole
import com.jaafar.drop.model.ShareableFile
import com.jaafar.drop.model.TransferDirection
import com.jaafar.drop.model.TransferHistoryEntry
import com.jaafar.drop.model.TransferMode
import com.jaafar.drop.model.TransferStatus
import com.jaafar.drop.model.WebClientTarget
import com.jaafar.drop.model.WifiBand
import com.jaafar.drop.network.AndroidTransferFileBridge
import com.jaafar.drop.network.HotspotSessionInfo
import com.jaafar.drop.network.JaafardropTransferEngine
import com.jaafar.drop.network.NetworkTelemetryMonitor
import com.jaafar.drop.network.SystemReadinessHelper
import com.jaafar.drop.network.WebShareHostProvider
import com.jaafar.drop.network.WebShareHttpServer
import com.jaafar.drop.network.WebShareStatus
import com.jaafar.drop.network.WifiDirect5GhzManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.io.InputStream
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean

enum class PendingFlowAction {
    NONE,
    SEND,
    RECEIVE,
    PC,
    IOS
}

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    val prefs = PreferencesStore(appContext)
    val fileRepo = FileCatalogRepository(appContext)
    val telemetryMonitor = NetworkTelemetryMonitor(appContext)
    val wifiManager = WifiDirect5GhzManager(appContext, telemetryMonitor)

    private val _sessionReceivedFiles = MutableStateFlow<List<ReceivedFileRecord>>(emptyList())
    val sessionReceivedFiles: StateFlow<List<ReceivedFileRecord>> = _sessionReceivedFiles.asStateFlow()

    private val wifiJoinCancelled = AtomicBoolean(false)

    private fun pushReceivedFileRecord(
        file: File,
        mime: String,
        mode: TransferMode,
        peerName: String
    ) {
        if (!file.exists()) return
        val record = ReceivedFileRecord(
            id = "${file.absolutePath}_${file.lastModified()}_${UUID.randomUUID().toString().take(6)}",
            name = file.name,
            savedPath = file.absolutePath,
            sizeBytes = file.length(),
            mimeType = mime.ifBlank { FileCatalogRepository.guessMime(file.name) },
            isApk = DeviceFileOpener.isApkFile(file.name, mime),
            mode = mode,
            peerName = peerName
        )
        _sessionReceivedFiles.update { list ->
            (listOf(record) + list.filterNot { it.savedPath == record.savedPath }).take(50)
        }
    }

    val transferEngine = JaafardropTransferEngine(
        context = appContext,
        fileBridge = AndroidTransferFileBridge(appContext, fileRepo),
        socketConnector = { host, port -> wifiManager.createSocketConnectedTo(host, port) },
        onHistoryRecorded = { entry -> prefs.addHistoryEntry(entry) },
        onEachFileReceived = { file, mime, senderName, _ ->
            pushReceivedFileRecord(file, mime, TransferMode.JAAFARDROP, senderName)
            refreshFilesOverview()
        }
    )

    private val _selectedFiles = MutableStateFlow<List<ShareableFile>>(emptyList())
    val selectedFiles: StateFlow<List<ShareableFile>> = _selectedFiles.asStateFlow()

    val language: StateFlow<AppLanguage> = prefs.languageFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppLanguage.AR)

    val deviceName: StateFlow<String> = prefs.deviceNameFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, android.os.Build.MODEL ?: "Galaxy S24 Ultra")

    val glassSettings: StateFlow<GlassSettings> = prefs.glassSettingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, GlassSettings())

    val history: StateFlow<List<TransferHistoryEntry>> = prefs.historyFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val webShareServer = WebShareHttpServer(object : WebShareHostProvider {
        override fun getDeviceName(): String = deviceName.value
        override fun getSharedFiles(): List<ShareableFile> = _selectedFiles.value
        override fun openSharedStream(file: ShareableFile): InputStream? = fileRepo.openInputStream(file)
        override fun getOwnApkFile(): File? = File(appContext.applicationInfo.sourceDir).takeIf { it.exists() }
        override fun createUploadTargetFile(fileName: String): File =
            fileRepo.createUniqueTargetFile(fileRepo.getOutputDirectory("WebShare"), fileName)

        override fun onUploadCompleted(file: File) {
            pushReceivedFileRecord(
                file = file,
                mime = FileCatalogRepository.guessMime(file.name),
                mode = TransferMode.WEBSHARE,
                peerName = "WebShare"
            )
            refreshFilesOverview()
            viewModelScope.launch {
                prefs.addHistoryEntry(
                    TransferHistoryEntry(
                        id = UUID.randomUUID().toString(),
                        timestampMillis = System.currentTimeMillis(),
                        fileName = file.name,
                        fileCount = 1,
                        totalBytes = file.length(),
                        averageSpeedMBps = 0.0,
                        peakSpeedMBps = 0.0,
                        direction = TransferDirection.RECEIVING,
                        mode = TransferMode.WEBSHARE,
                        peerName = "Browser WebShare",
                        bandUsed = currentBandLabel(),
                        savedPath = file.absolutePath,
                        success = true
                    )
                )
            }
        }
    })

    val telemetry: StateFlow<NetworkTelemetry> = telemetryMonitor.telemetry
    val hotspotState: StateFlow<HotspotSessionInfo> = wifiManager.hotspotState
    val transferState: StateFlow<ActiveTransferState> = transferEngine.transferState
    val receiverListening: StateFlow<Boolean> = transferEngine.serverListening
    val webShareStatus: StateFlow<WebShareStatus> = webShareServer.status
    val allDiscoveredPeers: StateFlow<List<PeerDevice>> = wifiManager.discoveredPeers

    // Navigation & Pre-flight States
    private val _currentTab = MutableStateFlow(0) // 0=Home, 1=Files, 2=Me
    val currentTab: StateFlow<Int> = _currentTab.asStateFlow()

    private val _showHistoryScreen = MutableStateFlow(false)
    val showHistoryScreen: StateFlow<Boolean> = _showHistoryScreen.asStateFlow()

    private val _isConnectSheetOpen = MutableStateFlow(false)
    val isConnectSheetOpen: StateFlow<Boolean> = _isConnectSheetOpen.asStateFlow()

    private val _activeTransferMode = MutableStateFlow(TransferMode.JAAFARDROP)
    val activeTransferMode: StateFlow<TransferMode> = _activeTransferMode.asStateFlow()

    private val _sessionRole = MutableStateFlow(SessionRole.RECEIVE)
    val sessionRole: StateFlow<SessionRole> = _sessionRole.asStateFlow()

    private val _webClientTarget = MutableStateFlow(WebClientTarget.PC)
    val webClientTarget: StateFlow<WebClientTarget> = _webClientTarget.asStateFlow()

    private val _preparationsRole = MutableStateFlow<SessionRole?>(null)
    val preparationsRole: StateFlow<SessionRole?> = _preparationsRole.asStateFlow()

    private val _pendingVpnFlow = MutableStateFlow(PendingFlowAction.NONE)
    val pendingVpnFlow: StateFlow<PendingFlowAction> = _pendingVpnFlow.asStateFlow()

    private val _bannerMessage = MutableStateFlow<String?>(null)
    val bannerMessage: StateFlow<String?> = _bannerMessage.asStateFlow()

    // Files Hub State (Overview + Drill-down)
    private val _filesOverviewMode = MutableStateFlow(true)
    val filesOverviewMode: StateFlow<Boolean> = _filesOverviewMode.asStateFlow()

    private val _categoryCounts = MutableStateFlow(CategoryCounts())
    val categoryCounts: StateFlow<CategoryCounts> = _categoryCounts.asStateFlow()

    private val _storageStats = MutableStateFlow(StorageStats())
    val storageStats: StateFlow<StorageStats> = _storageStats.asStateFlow()

    private val _recentGroups = MutableStateFlow<List<RecentFileGroup>>(emptyList())
    val recentGroups: StateFlow<List<RecentFileGroup>> = _recentGroups.asStateFlow()

    private val _activeFileCategory = MutableStateFlow(FileCategory.VIDEOS)
    val activeFileCategory: StateFlow<FileCategory> = _activeFileCategory.asStateFlow()

    private val _categoryFiles = MutableStateFlow<List<ShareableFile>>(emptyList())
    val categoryFiles: StateFlow<List<ShareableFile>> = _categoryFiles.asStateFlow()

    private val _filesLoading = MutableStateFlow(false)
    val filesLoading: StateFlow<Boolean> = _filesLoading.asStateFlow()

    private val _currentStorageDir = MutableStateFlow(Environment.getExternalStorageDirectory())
    val currentStorageDir: StateFlow<File> = _currentStorageDir.asStateFlow()

    private val _storageEntries = MutableStateFlow<List<StorageEntry>>(emptyList())
    val storageEntries: StateFlow<List<StorageEntry>> = _storageEntries.asStateFlow()

    private val _showQrScanner = MutableStateFlow(false)
    val showQrScanner: StateFlow<Boolean> = _showQrScanner.asStateFlow()

    private val _showWebSharePortalDialog = MutableStateFlow(false)
    val showWebSharePortalDialog: StateFlow<Boolean> = _showWebSharePortalDialog.asStateFlow()

    init {
        telemetryMonitor.startMonitoring()
        wifiManager.initialize()
        refreshFilesOverview()
        viewModelScope.launch {
            hotspotState.collect { hs ->
                if (hs.active && hs.hostIp.isNotBlank() && webShareStatus.value.running) {
                    webShareServer.refreshUrls(hs.hostIp)
                }
            }
        }
    }

    // ---- Navigation & Pre-flight Flow ----

    fun selectTab(index: Int) {
        _isConnectSheetOpen.value = false
        _preparationsRole.value = null
        _showHistoryScreen.value = false
        _currentTab.value = index
        telemetryMonitor.refreshNow()
        if (index == 1 && _filesOverviewMode.value) {
            refreshFilesOverview()
        }
    }

    fun openHistory() {
        _showHistoryScreen.value = true
    }

    fun closeHistory() {
        _showHistoryScreen.value = false
    }

    fun requestStartFlow(action: PendingFlowAction) {
        val readiness = SystemReadinessHelper.readState(appContext)
        if (readiness.isVpnActive) {
            _pendingVpnFlow.value = action
            return
        }
        proceedFlowAfterVpn(action)
    }

    fun skipVpnWarning() {
        val action = _pendingVpnFlow.value
        _pendingVpnFlow.value = PendingFlowAction.NONE
        if (action != PendingFlowAction.NONE) {
            proceedFlowAfterVpn(action)
        }
    }

    fun dismissVpnWarning() {
        _pendingVpnFlow.value = PendingFlowAction.NONE
    }

    private fun proceedFlowAfterVpn(action: PendingFlowAction) {
        when (action) {
            PendingFlowAction.SEND -> {
                _activeTransferMode.value = TransferMode.JAAFARDROP
                _sessionRole.value = SessionRole.SEND
                _preparationsRole.value = SessionRole.SEND
            }
            PendingFlowAction.RECEIVE -> {
                _activeTransferMode.value = TransferMode.JAAFARDROP
                _sessionRole.value = SessionRole.RECEIVE
                _preparationsRole.value = SessionRole.RECEIVE
            }
            PendingFlowAction.PC -> {
                _webClientTarget.value = WebClientTarget.PC
                _activeTransferMode.value = TransferMode.WEBSHARE
                _preparationsRole.value = null
                startWebShareWithHotspotIfNeeded()
                _isConnectSheetOpen.value = true
            }
            PendingFlowAction.IOS -> {
                _webClientTarget.value = WebClientTarget.IOS
                _activeTransferMode.value = TransferMode.WEBSHARE
                _preparationsRole.value = null
                startWebShareWithHotspotIfNeeded()
                _isConnectSheetOpen.value = true
            }
            PendingFlowAction.NONE -> Unit
        }
    }

    fun completePreparations() {
        val role = _preparationsRole.value ?: return
        _preparationsRole.value = null
        if (role == SessionRole.SEND) {
            if (_selectedFiles.value.isEmpty()) {
                _activeTransferMode.value = TransferMode.JAAFARDROP
                _sessionRole.value = SessionRole.SEND
                _isConnectSheetOpen.value = false
                _filesOverviewMode.value = true
                _currentTab.value = 1
                refreshFilesOverview()
            } else {
                openSendSessionWithQr(autoOpenScanner = true)
            }
        } else {
            openReceiveSession5Ghz()
        }
    }

    fun closePreparations() {
        _preparationsRole.value = null
    }

    fun openSendSessionWithQr(autoOpenScanner: Boolean = true) {
        if (_selectedFiles.value.isEmpty()) {
            _activeTransferMode.value = TransferMode.JAAFARDROP
            _sessionRole.value = SessionRole.SEND
            _isConnectSheetOpen.value = false
            _currentTab.value = 1
            return
        }
        _activeTransferMode.value = TransferMode.JAAFARDROP
        _sessionRole.value = SessionRole.SEND
        _isConnectSheetOpen.value = true
        telemetryMonitor.refreshNow()
        if (autoOpenScanner) {
            _showQrScanner.value = true
        }
    }

    fun openReceiveSession5Ghz() {
        _activeTransferMode.value = TransferMode.JAAFARDROP
        _sessionRole.value = SessionRole.RECEIVE
        _isConnectSheetOpen.value = true
        startUltraFastReceiveMode()
    }

    fun closeConnectSheet() {
        _isConnectSheetOpen.value = false
    }

    fun clearSessionReceivedFiles() {
        _sessionReceivedFiles.value = emptyList()
    }

    fun toggleLanguage() {
        val next = if (language.value == AppLanguage.AR) AppLanguage.EN else AppLanguage.AR
        viewModelScope.launch {
            prefs.setLanguage(next)
            refreshFilesOverview()
        }
    }

    fun updateDeviceName(name: String) {
        viewModelScope.launch { prefs.setDeviceName(name) }
    }

    fun applyThemePreset(preset: GlassThemePreset) {
        viewModelScope.launch {
            prefs.updateGlassSettings(
                glassSettings.value.copy(preset = preset, customAccentArgb = null)
            )
        }
    }

    fun updateGlassSettings(transform: (GlassSettings) -> GlassSettings) {
        viewModelScope.launch {
            prefs.updateGlassSettings(transform(glassSettings.value))
        }
    }

    fun clearHistory() {
        viewModelScope.launch { prefs.clearHistory() }
    }

    fun dismissBanner() {
        _bannerMessage.value = null
    }

    fun showMessage(msg: String) {
        _bannerMessage.value = msg
    }

    // ---- Files Hub (Overview + Drill-down) ----

    fun refreshFilesOverview() {
        viewModelScope.launch {
            _filesLoading.value = true
            _storageStats.value = fileRepo.loadStorageStats()
            _categoryCounts.value = fileRepo.loadCategoryCounts()
            _recentGroups.value = fileRepo.loadRecentGrouped(language.value == AppLanguage.AR)
            _filesLoading.value = false
        }
    }

    fun openFileCategory(category: FileCategory) {
        _filesOverviewMode.value = false
        _activeFileCategory.value = category
        if (category == FileCategory.STORAGE) {
            browseDirectory(_currentStorageDir.value)
            return
        }
        viewModelScope.launch {
            _filesLoading.value = true
            _categoryFiles.value = fileRepo.loadMedia(category)
            _filesLoading.value = false
        }
    }

    fun backToFilesOverview() {
        _filesOverviewMode.value = true
        refreshFilesOverview()
    }

    fun browseDirectory(dir: File) {
        viewModelScope.launch {
            _filesLoading.value = true
            _currentStorageDir.value = dir
            _storageEntries.value = fileRepo.listDirectory(dir)
            _filesLoading.value = false
        }
    }

    fun navigateUpDirectory(): Boolean {
        val root = Environment.getExternalStorageDirectory()
        val cur = _currentStorageDir.value
        if (cur.absolutePath == root.absolutePath) return false
        val parent = cur.parentFile ?: return false
        browseDirectory(parent)
        return true
    }

    fun toggleFileSelection(file: ShareableFile) {
        _selectedFiles.update { list ->
            if (list.any { it.id == file.id }) {
                list.filterNot { it.id == file.id }
            } else {
                list + file
            }
        }
        if (webShareStatus.value.running) {
            webShareServer.refreshUrls(telemetry.value.localIp)
        }
    }

    fun addSystemPickedUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            val mapped = uris.mapNotNull { fileRepo.uriToShareable(it) }
            if (mapped.isNotEmpty()) {
                _selectedFiles.update { old ->
                    (old + mapped).distinctBy { it.id }
                }
                showMessage(
                    if (language.value == AppLanguage.AR) "تمت إضافة ${mapped.size} ملف للإرسال"
                    else "Added ${mapped.size} file(s) to queue"
                )
            }
        }
    }

    fun clearSelectedFiles() {
        _selectedFiles.value = emptyList()
    }

    // ---- Invite / Share Jaafardrop App ----

    fun shareOwnApkViaSystem() {
        viewModelScope.launch {
            val apkFile = runCatching { fileRepo.exportOwnApkToCache() }.getOrNull()
            if (apkFile == null || !apkFile.exists()) {
                showMessage("Could not prepare Jaafardrop.apk")
                return@launch
            }
            val uri = FileProvider.getUriForFile(appContext, "${appContext.packageName}.fileprovider", apkFile)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/vnd.android.package-archive"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Jaafardrop 5GHz App")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val chooser = Intent.createChooser(intent, "Share Jaafardrop.apk").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            appContext.startActivity(chooser)
        }
    }

    fun startApkWebShareBeam() {
        val ownApk = fileRepo.getOwnApkFile()
        if (_selectedFiles.value.none { it.id == ownApk.id }) {
            _selectedFiles.update { listOf(ownApk) + it }
        }
        startWebShareWithHotspotIfNeeded()
        _showWebSharePortalDialog.value = true
    }

    // ---- 5GHz Wi-Fi Direct / Receiver / Discovery ----

    fun startUltraFastReceiveMode() {
        transferEngine.startReceiverServers(
            myDeviceName = deviceName.value,
            currentBandProvider = { currentBandLabel() }
        )
        wifiManager.startUltraFast5GhzGroup(
            deviceName = deviceName.value,
            prefer5Ghz = glassSettings.value.prefer5GhzBand
        ) { status ->
            showMessage(status)
        }
        wifiManager.startDiscovery(deviceName.value, transferEngine.actualControlPort)
        webShareServer.start(hostIpProvider = {
            hotspotState.value.hostIp.ifBlank { telemetry.value.localIp }
        })
    }

    fun startLocalHotspotWithWebShare() {
        transferEngine.startReceiverServers(
            myDeviceName = deviceName.value,
            currentBandProvider = { currentBandLabel() }
        )
        wifiManager.startLocalOnlyHotspot { status ->
            showMessage(status)
            webShareServer.start(hostIpProvider = {
                hotspotState.value.hostIp.ifBlank { telemetry.value.localIp }
            })
        }
    }

    fun stopBroadcastAndServers() {
        wifiManager.stopAllBroadcasts()
        wifiManager.stopNsd()
        transferEngine.stopReceiverServers()
        webShareServer.stop()
    }

    fun startPeerDiscovery() {
        transferEngine.startReceiverServers(
            myDeviceName = deviceName.value,
            currentBandProvider = { currentBandLabel() }
        )
        wifiManager.startDiscovery(deviceName.value, transferEngine.actualControlPort)
        telemetryMonitor.refreshNow()
    }

    fun startWebShareWithHotspotIfNeeded() {
        if (!hotspotState.value.active && telemetry.value.localIp == "0.0.0.0") {
            wifiManager.startLocalOnlyHotspot { status -> showMessage(status) }
        }
        webShareServer.start(hostIpProvider = {
            hotspotState.value.hostIp.ifBlank { telemetry.value.localIp }
        })
    }

    fun toggleWebSharePortalDialog(show: Boolean) {
        _showWebSharePortalDialog.value = show
    }

    fun currentJaafardropQrPayload(): String {
        val hs = hotspotState.value
        val tel = telemetry.value
        val ip = hs.hostIp.ifBlank { tel.localIp }.takeIf { it != "0.0.0.0" } ?: "192.168.49.1"
        return QrPayloadCodec.encodeJaafardrop(
            ssid = hs.ssid,
            passphrase = hs.passphrase,
            hostIp = ip,
            controlPort = transferEngine.actualControlPort,
            webPort = webShareServer.actualPort,
            deviceName = deviceName.value,
            band = hs.bandLabel.ifBlank { currentBandLabel() }
        )
    }

    fun sendSelectedToPeer(peer: PeerDevice) {
        val files = _selectedFiles.value
        if (files.isEmpty()) {
            showMessage(
                if (language.value == AppLanguage.AR) "اختر ملفات أولاً من الملفات"
                else "Select files first"
            )
            _currentTab.value = 1
            return
        }
        if (peer.ipAddress.isNotBlank()) {
            transferEngine.sendFiles(
                targetIp = peer.ipAddress,
                controlPort = peer.port,
                files = files,
                myDeviceName = deviceName.value,
                bandLabel = currentBandLabel(),
                parallelStreams = glassSettings.value.parallelStreams
            ) { _, msg ->
                showMessage(msg)
            }
        } else if (peer.p2pDeviceAddress.isNotBlank()) {
            wifiManager.connectToP2pPeer(peer.p2pDeviceAddress, glassSettings.value.prefer5GhzBand) { ok, msg ->
                showMessage(msg)
                if (ok) {
                    viewModelScope.launch {
                        delay(2500)
                        val goIp = wifiManager.p2pConnectionIp.value ?: "192.168.49.1"
                        transferEngine.sendFiles(
                            targetIp = goIp,
                            controlPort = JaafardropTransferEngine.DEFAULT_CONTROL_PORT,
                            files = files,
                            myDeviceName = deviceName.value,
                            bandLabel = currentBandLabel(),
                            parallelStreams = glassSettings.value.parallelStreams
                        ) { _, m -> showMessage(m) }
                    }
                }
            }
        }
    }

    fun sendSelectedToManualIp(ip: String, port: Int = 47777) {
        val cleanIp = ip.trim()
        if (cleanIp.isBlank()) return
        sendSelectedToPeer(
            PeerDevice(
                id = "manual_$cleanIp",
                name = cleanIp,
                ipAddress = cleanIp,
                port = port,
                source = TransferMode.JAAFARDROP
            )
        )
    }

    fun setShowQrScanner(show: Boolean) {
        _showQrScanner.value = show
    }

    fun cancelAllTransfers() {
        wifiJoinCancelled.set(true)
        transferEngine.cancelActiveTransfer()
        runCatching { wifiManager.disconnectBoundWifi() }
    }

    fun handleScannedQr(rawText: String) {
        _showQrScanner.value = false
        wifiJoinCancelled.set(false)
        when (val parsed = QrPayloadCodec.parse(rawText)) {
            is ParsedQrPayload.JaafardropSession -> {
                _activeTransferMode.value = TransferMode.JAAFARDROP
                _sessionRole.value = SessionRole.SEND
                _isConnectSheetOpen.value = true
                val actionAfterJoin = {
                    if (!wifiJoinCancelled.get()) {
                        val peer = PeerDevice(
                            id = "qr_${parsed.hostIp}",
                            name = parsed.deviceName,
                            ipAddress = parsed.hostIp,
                            port = parsed.controlPort,
                            source = TransferMode.JAAFARDROP,
                            bandLabel = parsed.band
                        )
                        wifiManager.addManualOrQrPeer(peer)
                        if (_selectedFiles.value.isNotEmpty()) {
                            viewModelScope.launch {
                                delay(350)
                                if (!wifiJoinCancelled.get()) {
                                    sendSelectedToPeer(peer)
                                }
                            }
                        } else {
                            transferEngine.resetTransferBanner()
                            showMessage(
                                if (language.value == AppLanguage.AR) "متصل بـ ${parsed.deviceName} — اختر الملفات للإرسال"
                                else "Connected to ${parsed.deviceName} — pick files to send"
                            )
                        }
                    }
                }
                val alreadyOnSameWifi = parsed.ssid.isNotBlank() &&
                    parsed.ssid == telemetry.value.ssid &&
                    telemetry.value.localIp != "0.0.0.0"

                if (parsed.ssid.isNotBlank() && !alreadyOnSameWifi) {
                    transferEngine.setExternalState(
                        ActiveTransferState(
                            status = TransferStatus.CONNECTING,
                            direction = TransferDirection.SENDING,
                            mode = TransferMode.JAAFARDROP,
                            peerName = parsed.deviceName,
                            totalFiles = _selectedFiles.value.size,
                            totalBytes = _selectedFiles.value.sumOf { it.sizeBytes },
                            statusMessage = if (language.value == AppLanguage.AR) "جاري الاتصال بشبكة ${parsed.ssid}..." else "Joining ${parsed.ssid}..."
                        )
                    )
                    wifiManager.connectToWifiWithSpecifier(parsed.ssid, parsed.passphrase) { ok, msg ->
                        if (wifiJoinCancelled.get()) {
                            transferEngine.setExternalState(
                                ActiveTransferState(status = TransferStatus.CANCELLED, statusMessage = "تم إلغاء النقل")
                            )
                            return@connectToWifiWithSpecifier
                        }
                        showMessage(msg)
                        if (ok) {
                            actionAfterJoin()
                        } else {
                            transferEngine.setExternalState(
                                ActiveTransferState(
                                    status = TransferStatus.FAILED,
                                    direction = TransferDirection.SENDING,
                                    mode = TransferMode.JAAFARDROP,
                                    peerName = parsed.deviceName,
                                    errorMessage = msg,
                                    statusMessage = msg
                                )
                            )
                        }
                    }
                } else {
                    actionAfterJoin()
                }
            }

            is ParsedQrPayload.WifiCredentials -> {
                wifiManager.connectToWifiWithSpecifier(parsed.ssid, parsed.passphrase) { _, msg ->
                    showMessage(msg)
                }
            }

            is ParsedQrPayload.HttpUrl -> {
                showMessage(parsed.url)
            }

            is ParsedQrPayload.UnknownText -> {
                showMessage(
                    if (language.value == AppLanguage.AR) "رمز غير مدعوم — امسح رمز Jaafardrop فقط"
                    else "Unsupported QR — scan a Jaafardrop code"
                )
            }
        }
    }

    fun currentBandLabel(): String {
        val hs = hotspotState.value
        if (hs.active && hs.frequencyMhz > 0) {
            return if (hs.frequencyMhz >= 4900) "5 GHz (${hs.frequencyMhz} MHz)" else "2.4 GHz (${hs.frequencyMhz} MHz)"
        }
        val tel = telemetry.value
        return when (tel.band) {
            WifiBand.BAND_6GHZ -> "6 GHz (${tel.frequencyMhz} MHz)"
            WifiBand.BAND_5GHZ -> "5 GHz (${tel.frequencyMhz} MHz)"
            WifiBand.BAND_2_4GHZ -> "2.4 GHz (${tel.frequencyMhz} MHz)"
            WifiBand.UNKNOWN -> if (tel.is5GhzSupported) "5 GHz Ready" else "Wi-Fi"
        }
    }

    override fun onCleared() {
        super.onCleared()
        telemetryMonitor.stopMonitoring()
        stopBroadcastAndServers()
        wifiManager.release()
    }
}
