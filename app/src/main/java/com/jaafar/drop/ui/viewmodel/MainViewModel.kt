package com.jaafar.drop.ui.viewmodel

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.os.Environment
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.jaafar.drop.data.FileCatalogRepository
import com.jaafar.drop.data.PreferencesStore
import com.jaafar.drop.data.StorageEntry
import com.jaafar.drop.model.ActiveTransferState
import com.jaafar.drop.model.AppLanguage
import com.jaafar.drop.model.FileCategory
import com.jaafar.drop.model.FtpRemoteEntry
import com.jaafar.drop.model.GlassSettings
import com.jaafar.drop.model.GlassThemePreset
import com.jaafar.drop.model.NetworkTelemetry
import com.jaafar.drop.model.ParsedQrPayload
import com.jaafar.drop.model.PeerDevice
import com.jaafar.drop.model.QrPayloadCodec
import com.jaafar.drop.model.ShareableFile
import com.jaafar.drop.model.TransferDirection
import com.jaafar.drop.model.TransferHistoryEntry
import com.jaafar.drop.model.TransferMode
import com.jaafar.drop.model.TransferStatus
import com.jaafar.drop.model.WifiBand
import com.jaafar.drop.network.AndroidTransferFileBridge
import com.jaafar.drop.network.DiscoveredBridgeHost
import com.jaafar.drop.network.HotspotSessionInfo
import com.jaafar.drop.network.JaafardropTransferEngine
import com.jaafar.drop.network.LanBridgeScanner
import com.jaafar.drop.network.NetworkTelemetryMonitor
import com.jaafar.drop.network.ShareItBridge
import com.jaafar.drop.network.ShareItEnhancedBridge
import com.jaafar.drop.network.ShareItProbeResult
import com.jaafar.drop.network.ShareMeBridge
import com.jaafar.drop.network.ShareMeDirectV2Engine
import com.jaafar.drop.network.ShareMeQrCodec
import com.jaafar.drop.network.SmartQrClassifier
import com.jaafar.drop.network.SmartQrOutcome
import com.jaafar.drop.network.WebShareHostProvider
import com.jaafar.drop.network.WebShareHttpServer
import com.jaafar.drop.network.WebShareStatus
import com.jaafar.drop.network.WifiDirect5GhzManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream
import java.util.UUID

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    val prefs = PreferencesStore(appContext)
    val fileRepo = FileCatalogRepository(appContext)
    val telemetryMonitor = NetworkTelemetryMonitor(appContext)
    val wifiManager = WifiDirect5GhzManager(appContext, telemetryMonitor)

    val transferEngine = JaafardropTransferEngine(
        context = appContext,
        fileBridge = AndroidTransferFileBridge(appContext, fileRepo),
        socketConnector = { host, port -> wifiManager.createSocketConnectedTo(host, port) },
        onHistoryRecorded = { entry -> prefs.addHistoryEntry(entry) }
    )

    val shareMeBridge = ShareMeBridge(appContext, wifiManager, fileRepo) { _selectedFiles.value }
    val shareMeDirectEngine = ShareMeDirectV2Engine(
        fileRepo = fileRepo,
        wifiManager = wifiManager,
        bandProvider = { currentBandLabel() },
        onHistoryRecorded = { entry ->
            viewModelScope.launch { prefs.addHistoryEntry(entry) }
        }
    )
    val shareItBridge = ShareItBridge(wifiManager, fileRepo)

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
    val shareMeDirectLog: StateFlow<List<String>> = shareMeDirectEngine.directLog
    val shareMeDirectReceiving: StateFlow<Boolean> = shareMeDirectEngine.directReceiving
    val ftpServerRunning: StateFlow<Boolean> = shareMeBridge.ftpServer.running
    val ftpServerUrl: StateFlow<String> = shareMeBridge.ftpServer.ftpUrl

    private val _discoveredBridgeHosts = MutableStateFlow<List<com.jaafar.drop.network.DiscoveredBridgeHost>>(emptyList())
    val discoveredBridgeHosts: StateFlow<List<com.jaafar.drop.network.DiscoveredBridgeHost>> = _discoveredBridgeHosts.asStateFlow()

    private val _scanningBridges = MutableStateFlow(false)
    val scanningBridges: StateFlow<Boolean> = _scanningBridges.asStateFlow()

    private val _bridgePrefillHost = MutableStateFlow<String?>(null)
    val bridgePrefillHost: StateFlow<String?> = _bridgePrefillHost.asStateFlow()

    val allDiscoveredPeers: StateFlow<List<PeerDevice>> = combine(
        wifiManager.discoveredPeers,
        shareMeBridge.blePeers
    ) { wifiPeers, blePeers ->
        (wifiPeers + blePeers).distinctBy { it.id }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _currentTab = MutableStateFlow(0)
    val currentTab: StateFlow<Int> = _currentTab.asStateFlow()

    private val _isConnectSheetOpen = MutableStateFlow(false)
    val isConnectSheetOpen: StateFlow<Boolean> = _isConnectSheetOpen.asStateFlow()

    private val _activeTransferMode = MutableStateFlow(TransferMode.JAAFARDROP)
    val activeTransferMode: StateFlow<TransferMode> = _activeTransferMode.asStateFlow()

    private val _bannerMessage = MutableStateFlow<String?>(null)
    val bannerMessage: StateFlow<String?> = _bannerMessage.asStateFlow()

    // Files browser state
    private val _activeFileCategory = MutableStateFlow(FileCategory.APPS)
    val activeFileCategory: StateFlow<FileCategory> = _activeFileCategory.asStateFlow()

    private val _categoryFiles = MutableStateFlow<List<ShareableFile>>(emptyList())
    val categoryFiles: StateFlow<List<ShareableFile>> = _categoryFiles.asStateFlow()

    private val _filesLoading = MutableStateFlow(false)
    val filesLoading: StateFlow<Boolean> = _filesLoading.asStateFlow()

    private val _currentStorageDir = MutableStateFlow(Environment.getExternalStorageDirectory())
    val currentStorageDir: StateFlow<File> = _currentStorageDir.asStateFlow()

    private val _storageEntries = MutableStateFlow<List<StorageEntry>>(emptyList())
    val storageEntries: StateFlow<List<StorageEntry>> = _storageEntries.asStateFlow()

    // ShareMe FTP Client State
    private val _ftpConnected = MutableStateFlow(false)
    val ftpConnected: StateFlow<Boolean> = _ftpConnected.asStateFlow()

    private val _ftpCurrentPath = MutableStateFlow("/")
    val ftpCurrentPath: StateFlow<String> = _ftpCurrentPath.asStateFlow()

    private val _ftpEntries = MutableStateFlow<List<FtpRemoteEntry>>(emptyList())
    val ftpEntries: StateFlow<List<FtpRemoteEntry>> = _ftpEntries.asStateFlow()

    private val _ftpStatusText = MutableStateFlow("")
    val ftpStatusText: StateFlow<String> = _ftpStatusText.asStateFlow()

    // SHAREit WebShare Probe State
    private val _shareItProbe = MutableStateFlow<ShareItProbeResult?>(null)
    val shareItProbe: StateFlow<ShareItProbeResult?> = _shareItProbe.asStateFlow()

    private val _shareItStatus = MutableStateFlow("")
    val shareItStatus: StateFlow<String> = _shareItStatus.asStateFlow()

    private val _showQrScanner = MutableStateFlow(false)
    val showQrScanner: StateFlow<Boolean> = _showQrScanner.asStateFlow()

    private val _showWebSharePortalDialog = MutableStateFlow(false)
    val showWebSharePortalDialog: StateFlow<Boolean> = _showWebSharePortalDialog.asStateFlow()

    private val _shareItPortalUrl = MutableStateFlow<String?>(null)
    val shareItPortalUrl: StateFlow<String?> = _shareItPortalUrl.asStateFlow()

    init {
        telemetryMonitor.startMonitoring()
        wifiManager.initialize()
        loadCategory(FileCategory.APPS)
        viewModelScope.launch {
            hotspotState.collect { hs ->
                if (hs.active && hs.hostIp.isNotBlank() && webShareStatus.value.running) {
                    webShareServer.refreshUrls(hs.hostIp)
                }
            }
        }
    }

    fun selectTab(index: Int) {
        _isConnectSheetOpen.value = false
        _currentTab.value = index
        telemetryMonitor.refreshNow()
    }

    fun openConnectSheet(mode: TransferMode = _activeTransferMode.value) {
        _activeTransferMode.value = mode
        _isConnectSheetOpen.value = true
        telemetryMonitor.refreshNow()
        if (mode == TransferMode.SHAREME) {
            shareMeBridge.startBleDiscovery()
        }
    }

    fun closeConnectSheet() {
        _isConnectSheetOpen.value = false
    }

    fun selectModeAndOpenConnect(mode: TransferMode) {
        openConnectSheet(mode)
    }

    fun setActiveMode(mode: TransferMode) {
        _activeTransferMode.value = mode
    }

    fun toggleLanguage() {
        val next = if (language.value == AppLanguage.AR) AppLanguage.EN else AppLanguage.AR
        viewModelScope.launch { prefs.setLanguage(next) }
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

    // ---- File Selection & Catalog ----

    fun loadCategory(category: FileCategory) {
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

    // ---- Share Jaafardrop APK to Friends ----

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
        shareMeBridge.stopDirect8181Receiver()
        shareMeBridge.ftpServer.stop()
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
                if (language.value == AppLanguage.AR) "اختر ملفات أولاً من تبويب الملفات"
                else "Select files first from the Files tab"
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
            ) { ok, msg ->
                showMessage(msg)
            }
        } else if (peer.p2pDeviceAddress.isNotBlank()) {
            wifiManager.connectToP2pPeer(peer.p2pDeviceAddress, glassSettings.value.prefer5GhzBand) { ok, msg ->
                showMessage(msg)
                if (ok) {
                    viewModelScope.launch {
                        kotlinx.coroutines.delay(2500)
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

    // ---- Universal QR Handling (Jaafardrop / ShareMe / SHAREit / FTP / Wi-Fi) ----

    fun setShowQrScanner(show: Boolean) {
        _showQrScanner.value = show
    }

    fun handleScannedQr(rawText: String) {
        _showQrScanner.value = false
        when (val parsed = QrPayloadCodec.parse(rawText)) {
            is ParsedQrPayload.JaafardropSession -> {
                _activeTransferMode.value = TransferMode.JAAFARDROP
                _isConnectSheetOpen.value = true
                val actionAfterJoin = {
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
                        sendSelectedToPeer(peer)
                    } else {
                        showMessage("Connected to ${parsed.deviceName} (${parsed.hostIp})")
                    }
                }
                if (parsed.ssid.isNotBlank()) {
                    wifiManager.connectToWifiWithSpecifier(parsed.ssid, parsed.passphrase) { ok, msg ->
                        showMessage(msg)
                        if (ok) actionAfterJoin()
                    }
                } else {
                    actionAfterJoin()
                }
            }

            is ParsedQrPayload.FtpEndpoint -> {
                _activeTransferMode.value = TransferMode.SHAREME
                _isConnectSheetOpen.value = true
                connectShareMeFtp(parsed.host, parsed.port, parsed.username, parsed.password)
            }

            is ParsedQrPayload.ShareMeDirect -> {
                _activeTransferMode.value = TransferMode.SHAREME
                _isConnectSheetOpen.value = true
                val connectDirect = {
                    val peer = PeerDevice(
                        id = "shareme_${parsed.hostIp}",
                        name = parsed.deviceName,
                        ipAddress = parsed.hostIp,
                        port = parsed.port,
                        source = TransferMode.SHAREME,
                        bandLabel = "ShareMe :${parsed.port}"
                    )
                    wifiManager.addManualOrQrPeer(peer)
                    if (_selectedFiles.value.isNotEmpty()) {
                        sendSelectedViaShareMeDirect(parsed.hostIp, parsed.port)
                    } else {
                        showMessage("ShareMe ready at ${parsed.hostIp}:${parsed.port}")
                    }
                }
                if (parsed.ssid.isNotBlank()) {
                    wifiManager.connectToWifiWithSpecifier(parsed.ssid, parsed.passphrase) { ok, msg ->
                        showMessage(msg)
                        if (ok) connectDirect()
                    }
                } else {
                    connectDirect()
                }
            }

            is ParsedQrPayload.ShareItWebShare -> {
                _activeTransferMode.value = TransferMode.SHAREIT
                _isConnectSheetOpen.value = true
                if (!parsed.ssid.isNullOrBlank()) {
                    wifiManager.connectToWifiWithSpecifier(parsed.ssid, parsed.passphrase.orEmpty()) { ok, msg ->
                        showMessage(msg)
                        if (ok) probeShareIt(parsed.url)
                    }
                } else {
                    probeShareIt(parsed.url)
                }
            }

            is ParsedQrPayload.WifiCredentials -> {
                wifiManager.connectToWifiWithSpecifier(parsed.ssid, parsed.passphrase) { _, msg ->
                    showMessage(msg)
                }
            }

            is ParsedQrPayload.HttpUrl -> {
                _shareItPortalUrl.value = parsed.url
            }

            is ParsedQrPayload.UnknownText -> {
                showMessage("QR: ${parsed.raw.take(80)}")
            }
        }
    }

    // ---- ShareMe Actions ----

    fun connectShareMeFtp(host: String, port: Int, user: String = "anonymous", pass: String = "") {
        viewModelScope.launch {
            telemetryMonitor.refreshNow()
            wifiManager.bindProcessToWifiNetwork(true)
            val cleanHost = host.trim()
            _ftpStatusText.value = if (language.value == AppLanguage.AR) "جاري الاتصال بـ $cleanHost:$port..." else "Connecting to $cleanHost:$port..."
            val res = shareMeBridge.ftpClient.connect(cleanHost, port, user.ifBlank { "anonymous" }, pass)
            res.onSuccess { pwd ->
                _ftpConnected.value = true
                _ftpCurrentPath.value = pwd
                _ftpStatusText.value = if (language.value == AppLanguage.AR) "متصل بـ ShareMe ($cleanHost:$port)" else "Connected ($cleanHost:$port)"
                listShareMeFtp(pwd)
            }.onFailure { err ->
                _ftpConnected.value = false
                _ftpStatusText.value = err.message ?: "FTP connection failed"
            }
        }
    }

    fun listShareMeFtp(path: String) {
        viewModelScope.launch {
            shareMeBridge.ftpClient.listDirectory(path).onSuccess { entries ->
                _ftpCurrentPath.value = path
                _ftpEntries.value = entries
            }.onFailure { err ->
                _ftpStatusText.value = err.message ?: "Failed listing $path"
            }
        }
    }

    fun navigateUpShareMeFtp() {
        val cur = _ftpCurrentPath.value.trimEnd('/')
        if (cur.isBlank() || cur == "/") return
        val parent = cur.substringBeforeLast('/', "").ifBlank { "/" }
        listShareMeFtp(parent)
    }

    fun downloadShareMeFtpEntry(entry: FtpRemoteEntry) {
        if (entry.isDirectory) {
            listShareMeFtp(entry.fullPath)
            return
        }
        viewModelScope.launch {
            val outDir = fileRepo.getOutputDirectory("ShareMe")
            val target = fileRepo.createUniqueTargetFile(outDir, entry.name)
            _ftpStatusText.value = "Downloading ${entry.name}..."
            val res = shareMeBridge.ftpClient.downloadFile(entry.fullPath, target, entry.sizeBytes) { bytes, speed ->
                _ftpStatusText.value = "${entry.name}: ${FileCatalogRepository.formatSize(bytes)} (${String.format("%.1f", speed)} MB/s)"
            }
            res.onSuccess { saved ->
                _ftpStatusText.value = "Saved: ${saved.name}"
                prefs.addHistoryEntry(
                    TransferHistoryEntry(
                        id = UUID.randomUUID().toString(),
                        timestampMillis = System.currentTimeMillis(),
                        fileName = saved.name,
                        fileCount = 1,
                        totalBytes = saved.length(),
                        averageSpeedMBps = 0.0,
                        peakSpeedMBps = 0.0,
                        direction = TransferDirection.RECEIVING,
                        mode = TransferMode.SHAREME,
                        peerName = "ShareMe FTP",
                        bandUsed = currentBandLabel(),
                        savedPath = saved.absolutePath
                    )
                )
            }.onFailure { err ->
                _ftpStatusText.value = "Download failed: ${err.message}"
            }
        }
    }

    fun uploadSelectedToShareMeFtp() {
        val files = _selectedFiles.value
        if (files.isEmpty()) {
            showMessage(if (language.value == AppLanguage.AR) "اختر ملفات أولاً" else "Select files first")
            return
        }
        viewModelScope.launch {
            for (f in files) {
                val stream = fileRepo.openInputStream(f) ?: continue
                _ftpStatusText.value = "Uploading ${f.name}..."
                shareMeBridge.ftpClient.uploadFile(f.name, stream) { bytes, speed ->
                    _ftpStatusText.value = "Uploading ${f.name}: ${String.format("%.1f", speed)} MB/s"
                }.onFailure { err ->
                    _ftpStatusText.value = "Upload error: ${err.message}"
                }
            }
            listShareMeFtp(_ftpCurrentPath.value)
        }
    }

    fun disconnectShareMeFtp() {
        viewModelScope.launch(Dispatchers.IO) {
            shareMeBridge.ftpClient.disconnect()
            wifiManager.bindProcessToWifiNetwork(false)
            _ftpConnected.value = false
            _ftpEntries.value = emptyList()
            _ftpStatusText.value = ""
        }
    }

    fun toggleShareMeFtpServer() {
        if (ftpServerRunning.value) {
            shareMeBridge.ftpServer.stop()
        } else {
            telemetryMonitor.refreshNow()
            shareMeBridge.ftpServer.start()
        }
    }

    fun toggleShareMeDirect8181Receiver() {
        if (shareMeDirectReceiving.value) {
            shareMeDirectEngine.stopDirect8181Receiver()
        } else {
            telemetryMonitor.refreshNow()
            wifiManager.bindProcessToWifiNetwork(true)
            shareMeDirectEngine.startDirect8181Receiver(deviceName.value)
        }
    }

    fun sendSelectedViaShareMeDirect(targetIp: String, port: Int = 8181) {
        val files = _selectedFiles.value
        if (files.isEmpty()) {
            showMessage(if (language.value == AppLanguage.AR) "اختر ملفات أولاً" else "Select files first")
            return
        }
        viewModelScope.launch {
            telemetryMonitor.refreshNow()
            wifiManager.bindProcessToWifiNetwork(true)
            val res = shareMeDirectEngine.sendViaDirect8181(targetIp.trim(), port, files, deviceName.value)
            res.onSuccess { showMessage(it) }.onFailure { showMessage("ShareMe :8181 -> ${it.message}") }
        }
    }

    fun currentShareMeQrPayload(wifiPassword: String = ""): String {
        val hs = hotspotState.value
        val tel = telemetry.value
        val ssid = hs.ssid.ifBlank { tel.p2pGroupSsid }.ifBlank { tel.ssid }.ifBlank { "Jaafardrop_ShareMe" }
        val pass = hs.passphrase.ifBlank { tel.p2pGroupPassphrase }.ifBlank { wifiPassword }
        val ip = hs.hostIp.ifBlank { tel.localIp }.takeIf { it.isNotBlank() && it != "0.0.0.0" } ?: "192.168.43.1"
        return ShareMeQrCodec.buildReceiveQrPayload(
            deviceName = deviceName.value,
            ssid = ssid,
            passphrase = pass,
            ipAddress = ip,
            port = 8181
        )
    }

    fun scanLanForBridges(ports: List<Int>) {
        if (_scanningBridges.value) return
        viewModelScope.launch {
            _scanningBridges.value = true
            telemetryMonitor.refreshNow()
            wifiManager.bindProcessToWifiNetwork(true)
            val tel = telemetry.value
            val found = LanBridgeScanner.scanForServices(
                wifiManager = wifiManager,
                localIp = tel.localIp,
                gatewayIp = tel.gatewayIp,
                ports = ports
            )
            _discoveredBridgeHosts.value = found
            _scanningBridges.value = false
            if (found.isEmpty()) {
                showMessage(
                    if (language.value == AppLanguage.AR) "لم يتم العثور على منافذ مفتوحة — تأكد من الاتصال بنقطة الاتصال أو الواي فاي المشترك"
                    else "No open ShareMe/SHAREit bridge ports found on Wi-Fi"
                )
            } else {
                val first = found.first()
                _bridgePrefillHost.value = "${first.ip}:${first.port}"
                showMessage(
                    if (language.value == AppLanguage.AR) "تم العثور على ${first.serviceLabel}: ${first.ip}:${first.port}"
                    else "Found ${first.serviceLabel}: ${first.ip}:${first.port}"
                )
            }
        }
    }

    fun bindWifiForBridge(enable: Boolean) {
        telemetryMonitor.refreshNow()
        wifiManager.bindProcessToWifiNetwork(enable)
    }

    fun handleScannedQrSmart(raw: String) {
        setShowQrScanner(false)
        when (val outcome = SmartQrClassifier.classify(raw)) {
            is SmartQrOutcome.ProprietaryShareItAppQr -> {
                _activeTransferMode.value = TransferMode.SHAREIT
                _isConnectSheetOpen.value = true
                val msg = if (language.value == AppLanguage.AR) {
                    "هذا رمز SHAREit التطبيقي المغلق. في SHAREit افتح «WebShare (:2999)» أو استخدم «إرسال Jaafardrop عبر QR» لنقل التطبيق فوراً."
                } else {
                    "This is SHAREit's closed app-to-app QR. Switch SHAREit to 'WebShare (:2999)' or beam Jaafardrop APK."
                }
                _shareItStatus.value = msg
                showMessage(msg)
            }
            is SmartQrOutcome.Standard -> {
                val parsed = outcome.parsed
                if (parsed is ParsedQrPayload.ShareMeDirect) {
                    _activeTransferMode.value = TransferMode.SHAREME
                    _isConnectSheetOpen.value = true
                    _bridgePrefillHost.value = "${parsed.hostIp}:${parsed.port}"
                    if (parsed.ssid.isNotBlank()) {
                        wifiManager.connectToWifiWithSpecifier(parsed.ssid, parsed.passphrase) { ok, msg ->
                            telemetryMonitor.refreshNow()
                            if (ok) {
                                showMessage(
                                    if (language.value == AppLanguage.AR) "تم الاتصال بـ ${parsed.ssid} — الهدف ${parsed.hostIp}:${parsed.port}"
                                    else "Joined ${parsed.ssid} -> ${parsed.hostIp}:${parsed.port}"
                                )
                            } else {
                                showMessage("$msg • كلمة السر: ${parsed.passphrase}")
                            }
                        }
                    } else {
                        showMessage("ShareMe -> ${parsed.hostIp}:${parsed.port}")
                    }
                } else {
                    handleScannedQr(raw)
                }
            }
        }
    }

    // ---- SHAREit WebShare Actions ----

    fun probeShareIt(customIpOrUrl: String? = null) {
        viewModelScope.launch {
            telemetryMonitor.refreshNow()
            wifiManager.bindProcessToWifiNetwork(true)
            _shareItStatus.value = if (language.value == AppLanguage.AR) "جاري فحص بوابة SHAREit WebShare (:2999)..." else "Probing SHAREit WebShare (:2999)..."
            val tel = telemetry.value
            val result = ShareItEnhancedBridge.probeAndExtract(
                wifiManager = wifiManager,
                customIpOrUrl = customIpOrUrl,
                gatewayIp = tel.gatewayIp,
                localIp = tel.localIp
            )
            _shareItProbe.value = result
            _shareItStatus.value = result.message
        }
    }

    fun downloadShareItLink(url: String, fileName: String) {
        viewModelScope.launch {
            wifiManager.bindProcessToWifiNetwork(true)
            _shareItStatus.value = "Downloading $fileName..."
            val res = shareItBridge.downloadFromUrl(url, fileName) { received, total, speed ->
                val pct = if (total > 0) " (${(received * 100 / total)}%)" else ""
                _shareItStatus.value = "$fileName$pct • ${String.format("%.1f", speed)} MB/s"
            }
            res.onSuccess { saved ->
                _shareItStatus.value = "Saved to Download/Jaafardrop/SHAREit/${saved.name}"
                prefs.addHistoryEntry(
                    TransferHistoryEntry(
                        id = UUID.randomUUID().toString(),
                        timestampMillis = System.currentTimeMillis(),
                        fileName = saved.name,
                        fileCount = 1,
                        totalBytes = saved.length(),
                        averageSpeedMBps = 0.0,
                        peakSpeedMBps = 0.0,
                        direction = TransferDirection.RECEIVING,
                        mode = TransferMode.SHAREIT,
                        peerName = "SHAREit WebShare",
                        bandUsed = currentBandLabel(),
                        savedPath = saved.absolutePath
                    )
                )
            }.onFailure { err ->
                _shareItStatus.value = "Download error: ${err.message}"
            }
        }
    }

    fun openShareItPortal(url: String) {
        wifiManager.bindProcessToWifiNetwork(true)
        _shareItPortalUrl.value = url
    }

    fun closeShareItPortal() {
        _shareItPortalUrl.value = null
        wifiManager.bindProcessToWifiNetwork(false)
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
        shareMeBridge.stopBleDiscovery()
        shareMeDirectEngine.stopDirect8181Receiver()
        stopBroadcastAndServers()
        wifiManager.release()
    }
}
