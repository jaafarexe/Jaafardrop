package com.jaafar.drop.model

import java.net.URLDecoder
import java.net.URLEncoder

sealed class ParsedQrPayload {
    data class JaafardropSession(
        val ssid: String,
        val passphrase: String,
        val hostIp: String,
        val controlPort: Int,
        val webPort: Int,
        val deviceName: String,
        val band: String
    ) : ParsedQrPayload()

    data class WifiCredentials(
        val ssid: String,
        val passphrase: String,
        val securityType: String
    ) : ParsedQrPayload()

    data class HttpUrl(val url: String) : ParsedQrPayload()

    data class UnknownText(val raw: String) : ParsedQrPayload()
}

object QrPayloadCodec {

    fun encodeJaafardrop(
        ssid: String,
        passphrase: String,
        hostIp: String,
        controlPort: Int,
        webPort: Int,
        deviceName: String,
        band: String
    ): String {
        fun enc(v: String) = URLEncoder.encode(v, "UTF-8")
        return buildString {
            append("jaafardrop://v1?")
            append("ssid=").append(enc(ssid))
            append("&pass=").append(enc(passphrase))
            append("&ip=").append(enc(hostIp))
            append("&port=").append(controlPort)
            append("&web=").append(webPort)
            append("&name=").append(enc(deviceName))
            append("&band=").append(enc(band))
        }
    }

    fun parse(rawInput: String): ParsedQrPayload {
        val raw = rawInput.trim()
        if (raw.isEmpty()) return ParsedQrPayload.UnknownText(raw)

        // 1. Jaafardrop native QR
        if (raw.startsWith("jaafardrop://", ignoreCase = true)) {
            val queryPart = raw.substringAfter("?", "")
            val params = parseQueryParams(queryPart)
            val ip = params["ip"].orEmpty()
            if (ip.isNotBlank() || !params["ssid"].isNullOrBlank()) {
                return ParsedQrPayload.JaafardropSession(
                    ssid = params["ssid"].orEmpty(),
                    passphrase = params["pass"].orEmpty(),
                    hostIp = ip.ifBlank { "192.168.49.1" },
                    controlPort = params["port"]?.toIntOrNull() ?: 47777,
                    webPort = params["web"]?.toIntOrNull() ?: 8088,
                    deviceName = params["name"].orEmpty().ifBlank { "Jaafardrop Device" },
                    band = params["band"].orEmpty().ifBlank { "5 GHz" }
                )
            }
        }

        // 2. Standard WIFI:T:WPA;S:...;P:...;;
        if (raw.startsWith("WIFI:", ignoreCase = true)) {
            val fields = parseWifiQrFields(raw.removePrefix("WIFI:").removePrefix("wifi:"))
            val ssid = fields["S"].orEmpty()
            if (ssid.isNotBlank()) {
                return ParsedQrPayload.WifiCredentials(
                    ssid = ssid,
                    passphrase = fields["P"].orEmpty(),
                    securityType = fields["T"].orEmpty().ifBlank { "WPA" }
                )
            }
        }

        // 3. Local WebShare / HTTP URL
        if (raw.startsWith("http://", ignoreCase = true) || raw.startsWith("https://", ignoreCase = true)) {
            return ParsedQrPayload.HttpUrl(raw)
        }

        // 4. Bare IP:port -> Jaafardrop session or HTTP URL
        if (raw.substringBefore(":").isIpLike()) {
            val host = raw.substringBefore(":")
            val port = raw.substringAfter(":", "47777").toIntOrNull() ?: 47777
            return when (port) {
                47777 -> ParsedQrPayload.JaafardropSession("", "", host, 47777, 8088, "Jaafardrop", "Wi-Fi")
                else -> ParsedQrPayload.HttpUrl("http://$raw")
            }
        }

        return ParsedQrPayload.UnknownText(raw)
    }

    private fun parseQueryParams(query: String): Map<String, String> {
        if (query.isBlank()) return emptyMap()
        return query.split("&").mapNotNull { pair ->
            val idx = pair.indexOf('=')
            if (idx <= 0) null
            else {
                val k = URLDecoder.decode(pair.substring(0, idx), "UTF-8")
                val v = URLDecoder.decode(pair.substring(idx + 1), "UTF-8")
                k to v
            }
        }.toMap()
    }

    private fun parseWifiQrFields(body: String): Map<String, String> {
        val result = mutableMapOf<String, String>()
        val parts = body.split(";")
        for (part in parts) {
            val idx = part.indexOf(':')
            if (idx > 0) {
                val key = part.substring(0, idx).uppercase()
                val value = part.substring(idx + 1)
                result[key] = value
            }
        }
        return result
    }

    private fun String.isIpLike(): Boolean {
        val segs = split(".")
        if (segs.size != 4) return false
        return segs.all { s ->
            val n = s.toIntOrNull()
            n != null && n in 0..255
        }
    }
}
