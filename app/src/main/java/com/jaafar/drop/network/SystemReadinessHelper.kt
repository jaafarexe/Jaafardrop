package com.jaafar.drop.network

import android.Manifest
import android.bluetooth.BluetoothManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat

data class SystemReadinessState(
    val isVpnActive: Boolean = false,
    val isLocationEnabled: Boolean = false,
    val isWifiEnabled: Boolean = false,
    val isBluetoothEnabled: Boolean = false,
    val hasNearbyPermissions: Boolean = false,
    val hasCameraPermission: Boolean = false
)

object SystemReadinessHelper {

    fun readState(context: Context): SystemReadinessState {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        val bm = runCatching { context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager }.getOrNull()

        val vpnActive = runCatching {
            val activeHasVpn = cm.activeNetwork?.let { net ->
                cm.getNetworkCapabilities(net)?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
            } == true
            @Suppress("DEPRECATION")
            val anyHasVpn = cm.allNetworks.any { net ->
                cm.getNetworkCapabilities(net)?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
            }
            activeHasVpn || anyHasVpn
        }.getOrDefault(false)

        val locationOn = runCatching {
            LocationManagerCompat.isLocationEnabled(lm)
        }.getOrDefault(false)

        val wifiOn = runCatching {
            wm.isWifiEnabled
        }.getOrDefault(false)

        val btOn = runCatching {
            bm?.adapter?.isEnabled == true
        }.getOrDefault(false)

        val hasFineLoc = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val hasNearby = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.NEARBY_WIFI_DEVICES
            ) == PackageManager.PERMISSION_GRANTED
        } else true

        val hasCam = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED

        return SystemReadinessState(
            isVpnActive = vpnActive,
            isLocationEnabled = locationOn,
            isWifiEnabled = wifiOn,
            isBluetoothEnabled = btOn,
            hasNearbyPermissions = hasFineLoc && hasNearby,
            hasCameraPermission = hasCam
        )
    }

    fun openVpnSettings(context: Context) {
        val candidates = listOf(
            Intent(Settings.ACTION_VPN_SETTINGS),
            Intent(Settings.ACTION_WIRELESS_SETTINGS),
            Intent(Settings.ACTION_SETTINGS)
        )
        startFirstResolvable(context, candidates)
    }

    fun openLocationSettings(context: Context) {
        startFirstResolvable(
            context,
            listOf(
                Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS),
                Intent(Settings.ACTION_SETTINGS)
            )
        )
    }

    fun openWifiSettings(context: Context) {
        val candidates = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(Intent(Settings.Panel.ACTION_WIFI))
            }
            add(Intent(Settings.ACTION_WIFI_SETTINGS))
            add(Intent(Settings.ACTION_WIRELESS_SETTINGS))
        }
        startFirstResolvable(context, candidates)
    }

    fun openHotspotSettings(context: Context) {
        val candidates = listOf(
            // Samsung One UI Mobile Hotspot exact page
            Intent().apply {
                component = ComponentName(
                    "com.android.settings",
                    "com.samsung.android.settings.wifi.mobileap.WifiApSettings"
                )
            },
            // Standard Android Tether / Hotspot page
            Intent().apply {
                component = ComponentName(
                    "com.android.settings",
                    "com.android.settings.TetherSettings"
                )
            },
            Intent("android.settings.TETHER_SETTINGS"),
            Intent(Settings.ACTION_WIRELESS_SETTINGS),
            Intent(Settings.ACTION_SETTINGS)
        )
        startFirstResolvable(context, candidates)
    }

    fun openBluetoothSettings(context: Context) {
        startFirstResolvable(
            context,
            listOf(
                Intent(Settings.ACTION_BLUETOOTH_SETTINGS),
                Intent(Settings.ACTION_WIRELESS_SETTINGS)
            )
        )
    }

    private fun startFirstResolvable(context: Context, intents: List<Intent>) {
        val pm = context.packageManager
        for (intent in intents) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val ok = runCatching {
                if (intent.resolveActivity(pm) != null) {
                    context.startActivity(intent)
                    true
                } else {
                    false
                }
            }.getOrDefault(false)
            if (ok) return
        }
        runCatching {
            context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}
