package com.jaafar.drop.network

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.net.wifi.WifiNetworkSpecifier
import android.net.wifi.p2p.WifiP2pConfig
import android.net.wifi.p2p.WifiP2pDevice
import android.net.wifi.p2p.WifiP2pGroup
import android.net.wifi.p2p.WifiP2pInfo
import android.net.wifi.p2p.WifiP2pManager
import android.net.wifi.WpsInfo
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import com.jaafar.drop.model.PeerDevice
import com.jaafar.drop.model.TransferMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URL
import java.net.URLConnection
import kotlin.random.Random

data class HotspotSessionInfo(
    val active: Boolean = false,
    val type: String = "",
    val ssid: String = "",
    val passphrase: String = "",
    val hostIp: String = "",
    val frequencyMhz: Int = 0,
    val bandLabel: String = "5 GHz",
    val statusNote: String = ""
)

class WifiDirect5GhzManager(
    private val context: Context,
    private val telemetryMonitor: NetworkTelemetryMonitor
) {
    private val appContext = context.applicationContext
    private val wifiManager = appContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
    private val connectivityManager = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    private val nsdManager = appContext.getSystemService(Context.NSD_SERVICE) as NsdManager
    private val p2pManager: WifiP2pManager? =
        appContext.getSystemService(Context.WIFI_P2P_SERVICE) as? WifiP2pManager
    private var p2pChannel: WifiP2pManager.Channel? = null

    private val _hotspotState = MutableStateFlow(HotspotSessionInfo())
    val hotspotState: StateFlow<HotspotSessionInfo> = _hotspotState.asStateFlow()

    private val _discoveredPeers = MutableStateFlow<List<PeerDevice>>(emptyList())
    val discoveredPeers: StateFlow<List<PeerDevice>> = _discoveredPeers.asStateFlow()

    private val _p2pConnectionIp = MutableStateFlow<String?>(null)
    val p2pConnectionIp: StateFlow<String?> = _p2pConnectionIp.asStateFlow()

    private val _boundNetworkStatus = MutableStateFlow<String?>(null)
    val boundNetworkStatus: StateFlow<String?> = _boundNetworkStatus.asStateFlow()

    private var localHotspotReservation: WifiManager.LocalOnlyHotspotReservation? = null
    private var boundNetwork: Network? = null
    private var wifiNetworkCallback: ConnectivityManager.NetworkCallback? = null

    private var nsdRegListener: NsdManager.RegistrationListener? = null
    private var nsdDiscoveryListener: NsdManager.DiscoveryListener? = null
    private var receiverRegistered = false

    private val mainHandler = Handler(Looper.getMainLooper())

    private val p2pReceiver = object : BroadcastReceiver() {
        @SuppressLint("MissingPermission")
        override fun onReceive(ctx: Context?, intent: Intent?) {
            val action = intent?.action ?: return
            val channel = p2pChannel ?: return
            val mgr = p2pManager ?: return
            when (action) {
                WifiP2pManager.WIFI_P2P_PEERS_CHANGED_ACTION -> {
                    runCatching {
                        mgr.requestPeers(channel) { peers ->
                            val mapped = peers.deviceList.map { dev ->
                                PeerDevice(
                                    id = "p2p_${dev.deviceAddress}",
                                    name = dev.deviceName.ifBlank { dev.deviceAddress },
                                    model = dev.primaryDeviceType.orEmpty(),
                                    p2pDeviceAddress = dev.deviceAddress,
                                    source = TransferMode.JAAFARDROP,
                                    supports5Ghz = true,
                                    bandLabel = if (dev.status == WifiP2pDevice.CONNECTED) "Connected P2P" else "Wi-Fi Direct"
                                )
                            }
                            mergePeers("p2p_", mapped)
                        }
                    }
                }
                WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION -> {
                    runCatching {
                        mgr.requestConnectionInfo(channel) { info: WifiP2pInfo? ->
                            val goIp = info?.groupOwnerAddress?.hostAddress
                            if (info?.groupFormed == true && !goIp.isNullOrBlank()) {
                                _p2pConnectionIp.value = goIp
                            }
                        }
                        mgr.requestGroupInfo(channel) { group: WifiP2pGroup? ->
                            if (group != null) {
                                val freq = group.frequency
                                val band = when {
                                    freq >= 5925 -> "6 GHz"
                                    freq >= 4900 -> "5 GHz"
                                    freq >= 2400 -> "2.4 GHz"
                                    else -> "Wi-Fi Direct"
                                }
                                val ip = if (group.isGroupOwner) "192.168.49.1" else (_p2pConnectionIp.value ?: "192.168.49.1")
                                telemetryMonitor.updateP2pGroupInfo(
                                    ssid = group.networkName.orEmpty(),
                                    passphrase = group.passphrase.orEmpty(),
                                    frequencyMhz = freq,
                                    isGroupOwner = group.isGroupOwner
                                )
                                _hotspotState.value = HotspotSessionInfo(
                                    active = true,
                                    type = "Wi-Fi Direct $band",
                                    ssid = group.networkName.orEmpty(),
                                    passphrase = group.passphrase.orEmpty(),
                                    hostIp = ip,
                                    frequencyMhz = freq,
                                    bandLabel = band,
                                    statusNote = if (freq >= 4900) "5GHz Ultra-Fast Group Active" else "Wi-Fi Direct Group Active"
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    fun initialize() {
        if (p2pChannel == null && p2pManager != null) {
            p2pChannel = p2pManager.initialize(appContext, Looper.getMainLooper(), null)
        }
        if (!receiverRegistered) {
            val filter = IntentFilter().apply {
                addAction(WifiP2pManager.WIFI_P2P_STATE_CHANGED_ACTION)
                addAction(WifiP2pManager.WIFI_P2P_PEERS_CHANGED_ACTION)
                addAction(WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION)
                addAction(WifiP2pManager.WIFI_P2P_THIS_DEVICE_CHANGED_ACTION)
            }
            ContextCompat.registerReceiver(
                appContext,
                p2pReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            receiverRegistered = true
        }
    }

    @SuppressLint("MissingPermission")
    fun startUltraFast5GhzGroup(
        deviceName: String,
        prefer5Ghz: Boolean = true,
        onStatus: (String) -> Unit = {}
    ) {
        initialize()
        val mgr = p2pManager
        val channel = p2pChannel
        if (mgr == null || channel == null) {
            onStatus("Wi-Fi Direct unavailable, starting Local Hotspot...")
            startLocalOnlyHotspot(onStatus)
            return
        }

        // Remove any stale group first
        mgr.removeGroup(channel, object : WifiP2pManager.ActionListener {
            override fun onSuccess() {
                createGroupInternal(mgr, channel, deviceName, prefer5Ghz, onStatus)
            }

            override fun onFailure(reason: Int) {
                createGroupInternal(mgr, channel, deviceName, prefer5Ghz, onStatus)
            }
        })
    }

    @SuppressLint("MissingPermission")
    private fun createGroupInternal(
        mgr: WifiP2pManager,
        channel: WifiP2pManager.Channel,
        deviceName: String,
        prefer5Ghz: Boolean,
        onStatus: (String) -> Unit
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val tag = randomAlphaNum(2)
            val cleanDev = deviceName.replace(Regex("[^a-zA-Z0-9-]"), "").take(12).ifBlank { "S24" }
            val ssid = "DIRECT-$tag-JD-$cleanDev"
            val pass = randomAlphaNum(10)
            val band = if (prefer5Ghz) WifiP2pConfig.GROUP_OWNER_BAND_5GHZ else WifiP2pConfig.GROUP_OWNER_BAND_AUTO
            val config = WifiP2pConfig.Builder()
                .setNetworkName(ssid)
                .setPassphrase(pass)
                .setGroupOperatingBand(band)
                .build()

            mgr.createGroup(channel, config, object : WifiP2pManager.ActionListener {
                override fun onSuccess() {
                    onStatus(if (prefer5Ghz) "5GHz Wi-Fi Direct Group Created" else "Wi-Fi Direct Group Created")
                    scheduleP2pGroupCheckOrFallback(mgr, channel, onStatus)
                }

                override fun onFailure(reason: Int) {
                    // Fallback to AUTO band if 5GHz GO is rejected by hardware/country policy
                    val autoConfig = WifiP2pConfig.Builder()
                        .setNetworkName(ssid)
                        .setPassphrase(pass)
                        .setGroupOperatingBand(WifiP2pConfig.GROUP_OWNER_BAND_AUTO)
                        .build()
                    mgr.createGroup(channel, autoConfig, object : WifiP2pManager.ActionListener {
                        override fun onSuccess() {
                            onStatus("Wi-Fi Direct Group Created (Auto Band Fallback)")
                            scheduleP2pGroupCheckOrFallback(mgr, channel, onStatus)
                        }

                        override fun onFailure(r2: Int) {
                            // Final fallback to system default createGroup
                            mgr.createGroup(channel, object : WifiP2pManager.ActionListener {
                                override fun onSuccess() {
                                    onStatus("Wi-Fi Direct Legacy Group Created")
                                    scheduleP2pGroupCheckOrFallback(mgr, channel, onStatus)
                                }

                                override fun onFailure(r3: Int) {
                                    onStatus("Wi-Fi Direct failed ($r3), switching to Local Hotspot...")
                                    startLocalOnlyHotspot(onStatus)
                                }
                            })
                        }
                    })
                }
            })
        } else {
            mgr.createGroup(channel, object : WifiP2pManager.ActionListener {
                override fun onSuccess() {
                    onStatus("Wi-Fi Direct Group Created")
                    scheduleP2pGroupCheckOrFallback(mgr, channel, onStatus)
                }

                override fun onFailure(reason: Int) {
                    startLocalOnlyHotspot(onStatus)
                }
            })
        }
    }

    private fun scheduleP2pGroupCheckOrFallback(
        mgr: WifiP2pManager,
        channel: WifiP2pManager.Channel,
        onStatus: (String) -> Unit
    ) {
        mainHandler.postDelayed({ refreshP2pGroup(mgr, channel) }, 650)
        mainHandler.postDelayed({
            if (!_hotspotState.value.active) {
                refreshP2pGroup(mgr, channel)
            }
        }, 1600)
        mainHandler.postDelayed({
            if (!_hotspotState.value.active && localHotspotReservation == null) {
                startLocalOnlyHotspot(onStatus)
            }
        }, 3500)
    }

    @SuppressLint("MissingPermission")
    private fun refreshP2pGroup(mgr: WifiP2pManager, channel: WifiP2pManager.Channel) {
        runCatching {
            mgr.requestGroupInfo(channel) { group ->
                if (group != null) {
                    val freq = group.frequency
                    val band = when {
                        freq >= 5925 -> "6 GHz"
                        freq >= 4900 -> "5 GHz"
                        freq >= 2400 -> "2.4 GHz"
                        else -> "Wi-Fi Direct"
                    }
                    telemetryMonitor.updateP2pGroupInfo(
                        ssid = group.networkName.orEmpty(),
                        passphrase = group.passphrase.orEmpty(),
                        frequencyMhz = freq,
                        isGroupOwner = group.isGroupOwner
                    )
                    _hotspotState.value = HotspotSessionInfo(
                        active = true,
                        type = "Wi-Fi Direct $band",
                        ssid = group.networkName.orEmpty(),
                        passphrase = group.passphrase.orEmpty(),
                        hostIp = NetworkTelemetryMonitor.resolveBestLocalIp().takeIf { it != "0.0.0.0" } ?: "192.168.49.1",
                        frequencyMhz = freq,
                        bandLabel = band,
                        statusNote = if (freq >= 4900) "5GHz Ultra-Fast Ready" else "Active on $band"
                    )
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun startLocalOnlyHotspot(onStatus: (String) -> Unit = {}) {
        stopLocalHotspotOnly()
        try {
            wifiManager.startLocalOnlyHotspot(object : WifiManager.LocalOnlyHotspotCallback() {
                override fun onStarted(reservation: WifiManager.LocalOnlyHotspotReservation?) {
                    localHotspotReservation = reservation
                    val ssid: String
                    val pass: String
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        val cfg = reservation?.softApConfiguration
                        ssid = cfg?.wifiSsid?.toString()?.trim('"') ?: cfg?.ssid ?: "Jaafardrop_AP"
                        pass = cfg?.passphrase.orEmpty()
                    } else {
                        @Suppress("DEPRECATION")
                        val cfg = reservation?.wifiConfiguration
                        @Suppress("DEPRECATION")
                        ssid = cfg?.SSID?.trim('"').orEmpty()
                        @Suppress("DEPRECATION")
                        pass = cfg?.preSharedKey.orEmpty()
                    }
                    mainHandler.postDelayed({
                        val ip = NetworkTelemetryMonitor.resolveBestLocalIp().takeIf { it != "0.0.0.0" } ?: "192.168.43.1"
                        _hotspotState.value = HotspotSessionInfo(
                            active = true,
                            type = "Local Hotspot",
                            ssid = ssid,
                            passphrase = pass,
                            hostIp = ip,
                            frequencyMhz = 0,
                            bandLabel = "Hotspot AP",
                            statusNote = "Local Hotspot Ready ($ip)"
                        )
                        telemetryMonitor.refreshNow()
                        onStatus("Local Hotspot started: $ssid")
                    }, 500)
                }

                override fun onStopped() {
                    localHotspotReservation = null
                }

                override fun onFailed(reason: Int) {
                    onStatus("Local Hotspot failed (code $reason). Ensure Wi-Fi is on & no regular hotspot is active.")
                }
            }, mainHandler)
        } catch (e: Exception) {
            onStatus("Hotspot error: ${e.message}")
        }
    }

    @SuppressLint("MissingPermission")
    fun stopAllBroadcasts() {
        stopLocalHotspotOnly()
        val mgr = p2pManager
        val ch = p2pChannel
        if (mgr != null && ch != null) {
            runCatching { mgr.removeGroup(ch, null) }
            runCatching { mgr.stopPeerDiscovery(ch, null) }
        }
        telemetryMonitor.clearP2pGroupInfo()
        _hotspotState.value = HotspotSessionInfo(active = false)
    }

    private fun stopLocalHotspotOnly() {
        runCatching { localHotspotReservation?.close() }
        localHotspotReservation = null
    }

    @SuppressLint("MissingPermission")
    fun startDiscovery(myDeviceName: String, controlPort: Int = 47777) {
        initialize()
        p2pManager?.let { mgr ->
            p2pChannel?.let { ch ->
                runCatching { mgr.discoverPeers(ch, null) }
            }
        }
        startNsd(myDeviceName, controlPort)
    }

    @SuppressLint("MissingPermission")
    fun connectToP2pPeer(deviceAddress: String, prefer5Ghz: Boolean, onResult: (Boolean, String) -> Unit) {
        initialize()
        val mgr = p2pManager ?: return onResult(false, "Wi-Fi Direct unsupported")
        val ch = p2pChannel ?: return onResult(false, "Wi-Fi Direct not initialized")
        val config = WifiP2pConfig().apply {
            this.deviceAddress = deviceAddress
            wps.setup = WpsInfo.PBC
            groupOwnerIntent = if (prefer5Ghz) 14 else 7
        }
        mgr.connect(ch, config, object : WifiP2pManager.ActionListener {
            override fun onSuccess() {
                onResult(true, "Connecting to Wi-Fi Direct peer...")
            }

            override fun onFailure(reason: Int) {
                onResult(false, "Wi-Fi Direct connect failed (code $reason)")
            }
        })
    }

    fun connectToWifiWithSpecifier(
        ssid: String,
        passphrase: String,
        onConnected: (Boolean, String) -> Unit
    ) {
        if (ssid.isBlank()) {
            onConnected(false, "SSID is empty")
            return
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            onConnected(false, "Please connect to Wi-Fi '$ssid' in system Wi-Fi settings (Android < 10)")
            return
        }
        disconnectBoundWifi()
        val specBuilder = WifiNetworkSpecifier.Builder().setSsid(ssid)
        if (passphrase.isNotBlank()) {
            specBuilder.setWpa2Passphrase(passphrase)
        }
        val request = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .removeCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .setNetworkSpecifier(specBuilder.build())
            .build()

        val cb = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                boundNetwork = network
                runCatching { connectivityManager.bindProcessToNetwork(network) }
                _boundNetworkStatus.value = "Connected to $ssid"
                telemetryMonitor.refreshNow()
                onConnected(true, "Connected to $ssid")
            }

            override fun onUnavailable() {
                boundNetwork = null
                _boundNetworkStatus.value = "Connection to $ssid declined or unavailable"
                onConnected(false, "Failed to join $ssid")
            }

            override fun onLost(network: Network) {
                if (boundNetwork == network) {
                    boundNetwork = null
                    runCatching { connectivityManager.bindProcessToNetwork(null) }
                    _boundNetworkStatus.value = null
                }
            }
        }
        wifiNetworkCallback = cb
        _boundNetworkStatus.value = "Requesting connection to $ssid..."
        runCatching {
            connectivityManager.requestNetwork(request, cb, 25_000)
        }.onFailure { err ->
            onConnected(false, err.message ?: "Failed to request Wi-Fi")
        }
    }

    fun disconnectBoundWifi() {
        wifiNetworkCallback?.let { runCatching { connectivityManager.unregisterNetworkCallback(it) } }
        wifiNetworkCallback = null
        boundNetwork = null
        runCatching { connectivityManager.bindProcessToNetwork(null) }
        _boundNetworkStatus.value = null
    }

    @Suppress("DEPRECATION")
    fun bindProcessToWifiNetwork(enable: Boolean): Boolean {
        if (!enable) {
            runCatching { connectivityManager.bindProcessToNetwork(boundNetwork) }
            return false
        }
        val net = resolveWifiNetworkForHost(null)
        if (net != null) {
            val ok = runCatching { connectivityManager.bindProcessToNetwork(net) }.getOrDefault(false)
            return ok
        }
        return false
    }

    fun isWifiTransportAvailable(): Boolean = resolveWifiNetworkForHost(null) != null

    @Suppress("DEPRECATION")
    fun resolveWifiNetworkForHost(targetHost: String? = null): Network? {
        val currentBound = boundNetwork
        if (currentBound != null) {
            val caps = runCatching { connectivityManager.getNetworkCapabilities(currentBound) }.getOrNull()
            if (caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true) {
                return currentBound
            }
        }
        val allNets = runCatching { connectivityManager.allNetworks }.getOrNull().orEmpty()
        val wifiNets = allNets.filter { net ->
            runCatching {
                connectivityManager.getNetworkCapabilities(net)
                    ?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
            }.getOrDefault(false)
        }
        if (wifiNets.isEmpty()) return null

        val targetPrefix = targetHost
            ?.takeIf { it.count { ch -> ch == '.' } == 3 }
            ?.substringBeforeLast('.')

        if (!targetPrefix.isNullOrBlank()) {
            val subnetMatch = wifiNets.firstOrNull { net ->
                val lp = runCatching { connectivityManager.getLinkProperties(net) }.getOrNull() ?: return@firstOrNull false
                val addrMatch = lp.linkAddresses.any { la ->
                    (la.address as? java.net.Inet4Address)?.hostAddress?.startsWith("$targetPrefix.") == true
                }
                val gwMatch = lp.routes.any { route ->
                    (route.gateway as? java.net.Inet4Address)?.hostAddress?.startsWith("$targetPrefix.") == true
                }
                addrMatch || gwMatch
            }
            if (subnetMatch != null) return subnetMatch

            // If target matches a local Wi-Fi Direct P2P / SoftAP interface (e.g. p2p-wlan0 192.168.49.x),
            // do not force home wlan0 STA network.
            if (hasDirectInterfaceForPrefix(targetPrefix)) {
                return null
            }
        }

        // Prefer unvalidated/offline Wi-Fi hotspot first when cellular is internet default, then active/any Wi-Fi
        val unvalidatedWifi = wifiNets.firstOrNull { net ->
            val caps = runCatching { connectivityManager.getNetworkCapabilities(net) }.getOrNull()
            caps != null && !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        }
        return unvalidatedWifi ?: wifiNets.firstOrNull()
    }

    private fun hasDirectInterfaceForPrefix(prefix: String): Boolean {
        return runCatching {
            val ifaces = java.net.NetworkInterface.getNetworkInterfaces().toList()
            ifaces.any { intf ->
                if (!intf.isUp || intf.isLoopback) return@any false
                val name = intf.name.lowercase()
                val isDirect = name.contains("p2p") || name.contains("swlan") || name.contains("ap")
                isDirect && intf.inetAddresses.toList().any { addr ->
                    addr is java.net.Inet4Address && (addr.hostAddress ?: "").startsWith("$prefix.")
                }
            }
        }.getOrDefault(false)
    }

    private fun isLoopbackHost(host: String): Boolean {
        val h = host.trim().lowercase()
        return h == "localhost" || h == "::1" || h.startsWith("127.")
    }

    fun createSocketConnectedTo(host: String, port: Int, timeoutMs: Int = 8000): Socket {
        if (isLoopbackHost(host)) {
            return Socket().apply {
                tcpNoDelay = true
                sendBufferSize = 1024 * 1024
                receiveBufferSize = 1024 * 1024
                connect(InetSocketAddress(host, port), timeoutMs)
            }
        }
        val net = resolveWifiNetworkForHost(host)
        if (net != null) {
            try {
                val socket = net.socketFactory.createSocket()
                socket.tcpNoDelay = true
                socket.sendBufferSize = 1024 * 1024
                socket.receiveBufferSize = 1024 * 1024
                socket.connect(InetSocketAddress(host, port), timeoutMs)
                return socket
            } catch (primaryErr: Exception) {
                if (boundNetwork != null) throw primaryErr
                // Fallback to OS routing (e.g. Wi-Fi Direct p2p0) if heuristic network failed
            }
        }
        val fallbackSocket = Socket()
        fallbackSocket.tcpNoDelay = true
        fallbackSocket.sendBufferSize = 1024 * 1024
        fallbackSocket.receiveBufferSize = 1024 * 1024
        fallbackSocket.connect(InetSocketAddress(host, port), timeoutMs)
        return fallbackSocket
    }

    fun openUrlConnection(urlString: String): URLConnection {
        val url = URL(urlString)
        val host = url.host ?: ""
        if (isLoopbackHost(host)) {
            return url.openConnection()
        }
        val net = resolveWifiNetworkForHost(host)
        return net?.openConnection(url) ?: url.openConnection()
    }

    private fun startNsd(deviceName: String, controlPort: Int) {
        stopNsd()
        val serviceType = "_jaafardrop._tcp."
        val serviceInfo = NsdServiceInfo().apply {
            serviceName = "JD_${deviceName.take(18)}_${Random.nextInt(100, 999)}"
            this.serviceType = serviceType
            port = controlPort
            setAttribute("name", deviceName)
            setAttribute("model", Build.MODEL ?: "Android")
            setAttribute("band", if (telemetryMonitor.telemetry.value.is5GhzSupported) "5GHz" else "2.4GHz")
        }
        val regListener = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(info: NsdServiceInfo) {}
            override fun onRegistrationFailed(info: NsdServiceInfo, errorCode: Int) {}
            override fun onServiceUnregistered(info: NsdServiceInfo) {}
            override fun onUnregistrationFailed(info: NsdServiceInfo, errorCode: Int) {}
        }
        nsdRegListener = regListener
        runCatching { nsdManager.registerService(serviceInfo, NsdManager.PROTOCOL_DNS_SD, regListener) }

        val discListener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(regType: String) {}
            override fun onServiceFound(service: NsdServiceInfo) {
                if (service.serviceType.contains("jaafardrop")) {
                    @Suppress("DEPRECATION")
                    runCatching {
                        nsdManager.resolveService(service, object : NsdManager.ResolveListener {
                            override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {}
                            override fun onServiceResolved(resolved: NsdServiceInfo) {
                                val host = resolved.host?.hostAddress ?: return
                                if (host == NetworkTelemetryMonitor.resolveBestLocalIp()) return
                                val nameBytes = resolved.attributes["name"]
                                val modelBytes = resolved.attributes["model"]
                                val bandBytes = resolved.attributes["band"]
                                val peer = PeerDevice(
                                    id = "nsd_${host}:${resolved.port}",
                                    name = nameBytes?.decodeToString() ?: resolved.serviceName,
                                    model = modelBytes?.decodeToString() ?: "",
                                    ipAddress = host,
                                    port = resolved.port,
                                    source = TransferMode.JAAFARDROP,
                                    supports5Ghz = bandBytes?.decodeToString()?.contains("5GHz") != false,
                                    bandLabel = bandBytes?.decodeToString() ?: "LAN"
                                )
                                mergePeers("nsd_${host}", listOf(peer))
                            }
                        })
                    }
                }
            }

            override fun onServiceLost(service: NsdServiceInfo) {}
            override fun onDiscoveryStopped(serviceType: String) {}
            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {}
            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {}
        }
        nsdDiscoveryListener = discListener
        runCatching { nsdManager.discoverServices(serviceType, NsdManager.PROTOCOL_DNS_SD, discListener) }
    }

    fun stopNsd() {
        nsdRegListener?.let { runCatching { nsdManager.unregisterService(it) } }
        nsdDiscoveryListener?.let { runCatching { nsdManager.stopServiceDiscovery(it) } }
        nsdRegListener = null
        nsdDiscoveryListener = null
    }

    private fun mergePeers(prefix: String, newItems: List<PeerDevice>) {
        _discoveredPeers.update { old ->
            val kept = old.filterNot { it.id.startsWith(prefix) }
            (kept + newItems).distinctBy { it.id }
        }
    }

    fun addManualOrQrPeer(peer: PeerDevice) {
        _discoveredPeers.update { old ->
            (listOf(peer) + old.filterNot { it.id == peer.id }).distinctBy { it.id }
        }
    }

    fun release() {
        stopAllBroadcasts()
        stopNsd()
        disconnectBoundWifi()
        if (receiverRegistered) {
            runCatching { appContext.unregisterReceiver(p2pReceiver) }
            receiverRegistered = false
        }
    }

    private fun randomAlphaNum(len: Int): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789abcdefghjkmnpqrstuvwxyz"
        return buildString(len) {
            repeat(len) { append(chars[Random.nextInt(chars.length)]) }
        }
    }
}
