package com.jaafar.drop.model

import org.json.JSONObject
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

    data class ShareMeDirect(
        val ssid: String,
        val passphrase: String,
        val hostIp: String,
        val port: Int,
        val deviceName: String
    ) : ParsedQrPayload()

    data class FtpEndpoint(
        val host: String,
        val port: Int,
        val username: String,
        val password: String,
        val path: String
    ) : ParsedQrPayload()

    data class ShareItWebShare(
        val url: String,
        val hostIp: String,
        val port: Int,
        val ssid: String?,
        val passphrase: String?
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

    fun encodeShareMeQr(
        deviceName: String,
        ssid: String,
        passphrase: String,
        hostIp: String,
        port: Int = 8181
    ): String {
        return "$deviceName,$ssid,$passphrase,$hostIp,$port"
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

        // 3. FTP URL (ShareMe Share to PC)
        if (raw.startsWith("ftp://", ignoreCase = true)) {
            return parseFtpUrl(raw) ?: ParsedQrPayload.UnknownText(raw)
        }

        // 4. JSON payload (ShareMe or custom)
        if (raw.startsWith("{") && raw.endsWith("}")) {
            try {
                val json = JSONObject(raw)
                val ssid = json.optString("ssid", json.optString("S", ""))
                val pwd = json.optString("pwd", json.optString("password", json.optString("P", "")))
                val ip = json.optString("ip", json.optString("host", ""))
                val port = json.optInt("port", 8181)
                val name = json.optString("name", json.optString("device", "ShareMe"))
                if (ssid.isNotBlank() || ip.isNotBlank()) {
                    return ParsedQrPayload.ShareMeDirect(
                        ssid = ssid,
                        passphrase = pwd,
                        hostIp = ip.ifBlank { "192.168.49.1" },
                        port = port,
                        deviceName = name
                    )
                }
            } catch (_: Exception) {
            }
        }

        // 5. ShareMe comma-separated format: e.g. "AndroidShare_5943,pass,10.188.175.166,8181" or "Device,AndroidShare_5943,pass,ip,8181"
        if (raw.contains("AndroidShare_", ignoreCase = true) || raw.count { it == ',' } in 3..5) {
            val parts = raw.split(",").map { it.trim() }
            if (parts.size >= 4) {
                val ssidIdx = parts.indexOfFirst { it.startsWith("AndroidShare_", ignoreCase = true) }
                if (ssidIdx >= 0 && ssidIdx + 2 < parts.size) {
                    val devName = if (ssidIdx > 0) parts[0] else "ShareMe Device"
                    val ssid = parts[ssidIdx]
                    val pwd = parts.getOrNull(ssidIdx + 1).orEmpty()
                    val ip = parts.getOrNull(ssidIdx + 2).orEmpty()
                    val port = parts.getOrNull(ssidIdx + 3)?.toIntOrNull() ?: 8181
                    if (ip.isIpLike()) {
                        return ParsedQrPayload.ShareMeDirect(
                            ssid = ssid,
                            passphrase = pwd,
                            hostIp = ip,
                            port = port,
                            deviceName = devName
                        )
                    }
                }
            }
        }

        // 6. SHAREit WebShare / HTTP endpoints
        if (raw.startsWith("http://", ignoreCase = true) || raw.startsWith("https://", ignoreCase = true)) {
            val withoutProto = raw.substringAfter("://")
            val hostPort = withoutProto.substringBefore("/")
            val host = hostPort.substringBefore(":")
            val port = hostPort.substringAfter(":", "80").toIntOrNull() ?: 80
            val query = raw.substringAfter("?", "")
            val params = parseQueryParams(query)

            if (port == 2999 || raw.contains("ushareit", ignoreCase = true) || raw.contains("webshare", ignoreCase = true)) {
                return ParsedQrPayload.ShareItWebShare(
                    url = raw,
                    hostIp = if (host.isIpLike()) host else (params["ip"] ?: "192.168.43.1"),
                    port = if (port == 80 && !host.isIpLike()) 2999 else port,
                    ssid = params["ssid"] ?: params["ap"],
                    passphrase = params["pwd"] ?: params["pass"] ?: params["key"]
                )
            }
            return ParsedQrPayload.HttpUrl(raw)
        }

        // 7. Bare IP:port
        if (raw.substringBefore(":").isIpLike()) {
            val host = raw.substringBefore(":")
            val port = raw.substringAfter(":", "2999").toIntOrNull() ?: 2999
            return when (port) {
                2121, 2122 -> ParsedQrPayload.FtpEndpoint(host, port, "anonymous", "", "/")
                8181 -> ParsedQrPayload.ShareMeDirect("", "", host, 8181, "ShareMe")
                2999 -> ParsedQrPayload.ShareItWebShare("http://$host:2999", host, 2999, null, null)
                47777 -> ParsedQrPayload.JaafardropSession("", "", host, 47777, 8088, "Jaafardrop", "Wi-Fi")
                else -> ParsedQrPayload.HttpUrl("http://$raw")
            }
        }

        return ParsedQrPayload.UnknownText(raw)
    }

    private fun parseFtpUrl(raw: String): ParsedQrPayload.FtpEndpoint? {
        return try {
            val body = raw.removePrefix("ftp://").removePrefix("FTP://")
            val authAndRest = if (body.contains("@")) {
                val auth = body.substringBefore("@")
                val rest = body.substringAfter("@")
                auth to rest
            } else {
                "" to body
            }
            val user = authAndRest.first.substringBefore(":", "anonymous").ifBlank { "anonymous" }
            val pass = if (authAndRest.first.contains(":")) authAndRest.first.substringAfter(":") else ""
            val hostPort = authAndRest.second.substringBefore("/")
            val path = "/" + authAndRest.second.substringAfter("/", "")
            val host = hostPort.substringBefore(":")
            val port = hostPort.substringAfter(":", "2121").toIntOrNull() ?: 2121
            if (host.isBlank()) null else ParsedQrPayload.FtpEndpoint(host, port, user, pass, path)
        } catch (_: Exception) {
            null
        }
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
        val segments = this.split(".")
        if (segments.size != 4) return false
        return segments.all { seg -> seg.toIntOrNull()?.let { it in 0..255 } == true }
    }
}
