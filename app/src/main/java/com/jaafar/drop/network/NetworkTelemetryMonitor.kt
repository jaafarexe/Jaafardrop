package com.jaafar.drop.network

import android.annotation.SuppressLint
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.ScanResult
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.Build
import com.jaafar.drop.model.NetworkTelemetry
import com.jaafar.drop.model.WifiBand
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.net.Inet4Address
import java.net.NetworkInterface

class NetworkTelemetryMonitor(private val context: Context) {

    private val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
    private val connectivityManager = context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    private val _telemetry = MutableStateFlow(NetworkTelemetry())
    val telemetry: StateFlow<NetworkTelemetry> = _telemetry.asStateFlow()

    private var callback: ConnectivityManager.NetworkCallback? = null

    fun startMonitoring() {
        refreshNow()
        if (callback != null) return
        val cb = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            object : ConnectivityManager.NetworkCallback(FLAG_INCLUDE_LOCATION_INFO) {
                override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                    val wifiInfo = caps.transportInfo as? WifiInfo
                    updateFromWifiInfo(wifiInfo)
                }

                override fun onLost(network: Network) {
                    refreshNow()
                }
            }
        } else {
            object : ConnectivityManager.NetworkCallback() {
                override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                    refreshNow()
                }

                override fun onLost(network: Network) {
                    refreshNow()
                }
            }
        }
        callback = cb
        val req = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .build()
        runCatching {
            connectivityManager.registerNetworkCallback(req, cb)
        }
    }

    fun stopMonitoring() {
        callback?.let { runCatching { connectivityManager.unregisterNetworkCallback(it) } }
        callback = null
    }

    fun updateP2pGroupInfo(ssid: String, passphrase: String, frequencyMhz: Int, isGroupOwner: Boolean) {
        _telemetry.update {
            it.copy(
                p2pGroupSsid = ssid,
                p2pGroupPassphrase = passphrase,
                p2pGroupFrequencyMhz = frequencyMhz,
                p2pIsGroupOwner = isGroupOwner,
                localIp = resolveBestLocalIp()
            )
        }
    }

    fun clearP2pGroupInfo() {
        _telemetry.update {
            it.copy(
                p2pGroupSsid = "",
                p2pGroupPassphrase = "",
                p2pGroupFrequencyMhz = 0,
                p2pIsGroupOwner = false
            )
        }
    }

    @SuppressLint("MissingPermission")
    fun refreshNow() {
        var wifiInfo: WifiInfo? = null
        var wifiNetwork: Network? = findBestWifiNetwork()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && wifiNetwork != null) {
            val caps = connectivityManager.getNetworkCapabilities(wifiNetwork)
            if (caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true) {
                wifiInfo = caps.transportInfo as? WifiInfo
            }
        }
        if (wifiInfo == null) {
            @Suppress("DEPRECATION")
            wifiInfo = runCatching { wifiManager.connectionInfo }.getOrNull()
        }
        updateFromWifiInfo(wifiInfo, wifiNetwork)
    }

    private fun findBestWifiNetwork(): Network? {
        val active = connectivityManager.activeNetwork
        if (active != null &&
            connectivityManager.getNetworkCapabilities(active)
                ?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        ) {
            return active
        }
        val all = runCatching { connectivityManager.allNetworks }.getOrNull().orEmpty()
        return all.firstOrNull { net ->
            connectivityManager.getNetworkCapabilities(net)
                ?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        }
    }

    @SuppressLint("MissingPermission")
    private fun updateFromWifiInfo(info: WifiInfo?, wifiNetwork: Network? = findBestWifiNetwork()) {
        val support5 = runCatching { wifiManager.is5GHzBandSupported }.getOrDefault(true)
        val support6 = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching { wifiManager.is6GHzBandSupported }.getOrDefault(false)
        } else {
            false
        }

        val freq = info?.frequency ?: 0
        val band = frequencyToBand(freq)
        val ssidRaw = info?.ssid?.trim('"').orEmpty()
        val cleanSsid = if (ssidRaw == "<unknown ssid>") "" else ssidRaw
        val linkSpeed = info?.linkSpeed ?: 0
        val maxTx = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) info?.maxSupportedTxLinkSpeedMbps ?: 0 else 0
        val maxRx = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) info?.maxSupportedRxLinkSpeedMbps ?: 0 else 0
        val standardLabel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            when (info?.wifiStandard) {
                ScanResult.WIFI_STANDARD_11BE -> "Wi-Fi 7 (802.11be)"
                ScanResult.WIFI_STANDARD_11AX -> "Wi-Fi 6 / 6E (802.11ax)"
                ScanResult.WIFI_STANDARD_11AC -> "Wi-Fi 5 (802.11ac)"
                ScanResult.WIFI_STANDARD_11N -> "Wi-Fi 4 (802.11n)"
                ScanResult.WIFI_STANDARD_LEGACY -> "Wi-Fi Legacy"
                else -> if (freq >= 5000) "Wi-Fi 5GHz+" else "Wi-Fi"
            }
        } else {
            if (freq >= 5000) "Wi-Fi 5GHz (802.11ac/n)" else "Wi-Fi 2.4GHz"
        }

        val linkLocalIp = resolveWifiNetworkIp(wifiNetwork)
        val localIp = if (_telemetry.value.p2pIsGroupOwner) {
            resolveBestLocalIp().takeIf { it != "0.0.0.0" } ?: linkLocalIp
        } else {
            linkLocalIp.takeIf { it != "0.0.0.0" } ?: resolveBestLocalIp()
        }
        val gatewayIp = resolveGatewayIp(localIp, wifiNetwork)

        _telemetry.update { prev ->
            prev.copy(
                isWifiConnected = freq > 0 || localIp != "0.0.0.0" || wifiNetwork != null,
                ssid = cleanSsid,
                frequencyMhz = freq,
                band = band,
                wifiStandardLabel = standardLabel,
                linkSpeedMbps = linkSpeed.coerceAtLeast(0),
                maxTxSpeedMbps = maxTx,
                maxRxSpeedMbps = maxRx,
                localIp = localIp,
                gatewayIp = gatewayIp,
                is5GhzSupported = support5,
                is6GhzSupported = support6
            )
        }
    }

    private fun resolveWifiNetworkIp(wifiNetwork: Network?): String {
        val lp = wifiNetwork?.let { runCatching { connectivityManager.getLinkProperties(it) }.getOrNull() }
        val ipv4 = lp?.linkAddresses
            ?.mapNotNull { it.address as? Inet4Address }
            ?.firstOrNull { !it.isLoopbackAddress && !(it.hostAddress ?: "").startsWith("169.254.") }
            ?.hostAddress
        return ipv4 ?: "0.0.0.0"
    }

    @Suppress("DEPRECATION")
    private fun resolveGatewayIp(localIp: String, wifiNetwork: Network? = findBestWifiNetwork()): String {
        val lp = wifiNetwork?.let { runCatching { connectivityManager.getLinkProperties(it) }.getOrNull() }
        if (lp != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val dhcpSrv = lp.dhcpServerAddress?.hostAddress
                if (!dhcpSrv.isNullOrBlank() && dhcpSrv != "0.0.0.0") {
                    return dhcpSrv
                }
            }
            val routeGw = lp.routes
                .firstOrNull { it.hasGateway() && it.gateway is Inet4Address && (it.gateway?.hostAddress ?: "") != "0.0.0.0" }
                ?.gateway
                ?.hostAddress
            if (!routeGw.isNullOrBlank()) {
                return routeGw
            }
        }
        val dhcp = runCatching { wifiManager.dhcpInfo }.getOrNull()
        val gwInt = dhcp?.gateway ?: 0
        if (gwInt != 0) {
            return formatIntIp(gwInt)
        }
        if (localIp.startsWith("192.168.43.")) return "192.168.43.1"
        if (localIp.startsWith("192.168.49.")) return "192.168.49.1"
        if (localIp.count { it == '.' } == 3 && localIp != "0.0.0.0") {
            return localIp.substringBeforeLast('.') + ".1"
        }
        return "192.168.43.1"
    }

    companion object {
        fun frequencyToBand(freqMhz: Int): WifiBand = when {
            freqMhz in 5925..7125 -> WifiBand.BAND_6GHZ
            freqMhz in 4900..5900 -> WifiBand.BAND_5GHZ
            freqMhz in 2400..2500 -> WifiBand.BAND_2_4GHZ
            else -> WifiBand.UNKNOWN
        }

        fun formatIntIp(ip: Int): String {
            return "${ip and 0xff}.${ip shr 8 and 0xff}.${ip shr 16 and 0xff}.${ip shr 24 and 0xff}"
        }

        fun resolveBestLocalIp(): String {
            return try {
                val interfaces = NetworkInterface.getNetworkInterfaces().toList()
                val candidates = mutableListOf<Pair<Int, String>>()
                for (intf in interfaces) {
                    if (!intf.isUp || intf.isLoopback) continue
                    val name = intf.name.lowercase()
                    val priority = when {
                        name.contains("p2p") -> 100
                        name.contains("swlan") || name.contains("ap") -> 95
                        name.contains("wlan") -> 90
                        name.contains("eth") -> 80
                        else -> 10
                    }
                    for (addr in intf.inetAddresses) {
                        if (!addr.isLoopbackAddress && addr is Inet4Address) {
                            val ip = addr.hostAddress ?: continue
                            if (!ip.startsWith("169.254.")) {
                                candidates.add(priority to ip)
                            }
                        }
                    }
                }
                candidates.maxByOrNull { it.first }?.second ?: "0.0.0.0"
            } catch (_: Exception) {
                "0.0.0.0"
            }
        }
    }
}
