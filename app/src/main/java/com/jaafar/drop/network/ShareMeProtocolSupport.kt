package com.jaafar.drop.network

import android.content.Context
import com.jaafar.drop.data.FileCatalogRepository
import com.jaafar.drop.model.ParsedQrPayload
import com.jaafar.drop.model.QrPayloadCodec
import com.jaafar.drop.model.ShareableFile
import com.jaafar.drop.model.TransferDirection
import com.jaafar.drop.model.TransferHistoryEntry
import com.jaafar.drop.model.TransferMode
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStreamWriter
import java.io.PrintWriter
import java.math.BigInteger
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URL
import java.net.URLDecoder
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger
import javax.crypto.Cipher
import javax.crypto.spec.SecretKeySpec

/**
 * Diffie-Hellman (PKCS#3 + X9.42 SPKI DER) + DES/ECB/PKCS5Padding crypto engine
 * matching Xiaomi MiDrop / ShareMe native TCP :8181 control protocol.
 */
object ShareMeCrypto {

    data class DHGroup(val p: BigInteger, val g: BigInteger)
    data class DHKeyPair(val x: BigInteger, val y: BigInteger, val group: DHGroup, val publicKeyBase64: String)
    data class ParsedSpki(val y: BigInteger, val p: BigInteger, val g: BigInteger, val format: String)

    val DEFAULT_GROUP = DHGroup(
        p = BigInteger("ad2da572b49028ecd6e5ac40eeaf0d0a834805ba11e0aaee1357f8177a2190a3", 16),
        g = BigInteger("5c6a17022bdddf71c64b656da3896a97753af89782888653e6491031f19e46b7", 16)
    )

    private const val OID_PKCS3_HEX = "2a864886f70d010301"
    private const val OID_X942_HEX = "2a8648ce3e0201"
    private val OID_PKCS3_DER = byteArrayOf(0x06, 0x09, 0x2a, 0x86.toByte(), 0x48, 0x86.toByte(), 0xf7.toByte(), 0x0d, 0x01, 0x03, 0x01)
    private val random = SecureRandom()

    private data class DerTlv(val tag: Int, val value: ByteArray, val endOffset: Int)

    private fun derLength(len: Int): ByteArray {
        if (len < 0x80) return byteArrayOf(len.toByte())
        val bytes = mutableListOf<Byte>()
        var v = len
        while (v > 0) {
            bytes.add(0, (v and 0xFF).toByte())
            v = v ushr 8
        }
        return byteArrayOf((0x80 or bytes.size).toByte()) + bytes.toByteArray()
    }

    private fun tlv(tag: Int, value: ByteArray): ByteArray {
        return byteArrayOf(tag.toByte()) + derLength(value.size) + value
    }

    private fun bigToUnsignedBytes(bi: BigInteger, paddedSize: Int? = null): ByteArray {
        var raw = bi.toByteArray()
        while (raw.size > 1 && raw[0] == 0.toByte()) {
            raw = raw.copyOfRange(1, raw.size)
        }
        if (paddedSize != null) {
            if (raw.size > paddedSize) {
                throw IllegalArgumentException("BigInteger exceeds target size $paddedSize bytes")
            }
            if (raw.size < paddedSize) {
                val padded = ByteArray(paddedSize)
                System.arraycopy(raw, 0, padded, paddedSize - raw.size, raw.size)
                return padded
            }
        }
        return raw
    }

    private fun derInt(unsignedOrBig: BigInteger): ByteArray {
        val b = unsignedOrBig.toByteArray() // BigInteger.toByteArray() is already two's-complement minimal signed DER INTEGER!
        return tlv(0x02, b)
    }

    private fun readTlv(buf: ByteArray, offset: Int = 0): DerTlv {
        if (offset + 2 > buf.size) throw IllegalArgumentException("DER truncated")
        var pos = offset
        val tag = buf[pos++].toInt() and 0xFF
        var len = buf[pos++].toInt() and 0xFF
        if ((len and 0x80) != 0) {
            val numBytes = len and 0x7F
            if (numBytes == 0 || numBytes > 4 || pos + numBytes > buf.size) {
                throw IllegalArgumentException("Invalid DER length")
            }
            len = 0
            repeat(numBytes) {
                len = (len shl 8) or (buf[pos++].toInt() and 0xFF)
            }
        }
        val end = pos + len
        if (end > buf.size) throw IllegalArgumentException("DER TLV exceeds buffer")
        return DerTlv(tag, buf.copyOfRange(pos, end), end)
    }

    private fun checkGroup(group: DHGroup) {
        val bits = group.p.bitLength()
        require(bits in 64..4096) { "Unsupported DH modulus size: $bits" }
        require(group.p.testBit(0)) { "DH prime p must be odd" }
        require(group.g > BigInteger.ONE && group.g < group.p.subtract(BigInteger.ONE)) { "DH generator g out of bounds" }
    }

    fun buildSpki(y: BigInteger, group: DHGroup = DEFAULT_GROUP): String {
        val params = tlv(0x30, derInt(group.p) + derInt(group.g))
        val alg = tlv(0x30, OID_PKCS3_DER + params)
        val bits = tlv(0x03, byteArrayOf(0x00) + derInt(y))
        val spki = tlv(0x30, alg + bits)
        return Base64.getEncoder().encodeToString(spki)
    }

    fun parseSpki(base64: String): ParsedSpki {
        val clean = base64.replace("\\/", "/").trim()
        val raw = Base64.getMimeDecoder().decode(clean)
        val outer = readTlv(raw, 0)
        require(outer.tag == 0x30) { "SPKI must start with SEQUENCE" }

        val alg = readTlv(outer.value, 0)
        require(alg.tag == 0x30) { "Invalid AlgorithmIdentifier" }

        val bits = readTlv(outer.value, alg.endOffset)
        require(bits.tag == 0x03 && bits.value.isNotEmpty() && bits.value[0] == 0.toByte()) { "Invalid BIT STRING" }

        val yTlv = readTlv(bits.value, 1)
        require(yTlv.tag == 0x02) { "Public key Y is not INTEGER" }

        val oid = readTlv(alg.value, 0)
        val params = readTlv(alg.value, oid.endOffset)
        require(oid.tag == 0x06 && params.tag == 0x30) { "Missing DH parameters" }

        val pTlv = readTlv(params.value, 0)
        val gTlv = readTlv(params.value, pTlv.endOffset)
        require(pTlv.tag == 0x02 && gTlv.tag == 0x02) { "p/g not INTEGER" }

        val p = BigInteger(1, pTlv.value)
        val g = BigInteger(1, gTlv.value)
        val y = BigInteger(1, yTlv.value)
        checkGroup(DHGroup(p, g))

        val oidHex = oid.value.joinToString("") { "%02x".format(it) }
        val format = when (oidHex) {
            OID_X942_HEX -> "X9.42"
            OID_PKCS3_HEX -> "PKCS#3"
            else -> "OID:$oidHex"
        }
        return ParsedSpki(y, p, g, format)
    }

    fun generateKeyPair(group: DHGroup = DEFAULT_GROUP): DHKeyPair {
        checkGroup(group)
        val pByteLen = (group.p.bitLength() + 7) / 8
        val randBytes = ByteArray(pByteLen)
        random.nextBytes(randBytes)
        val range = group.p.subtract(BigInteger.valueOf(3))
        val x = BigInteger(1, randBytes).mod(range).add(BigInteger.TWO)
        val y = group.g.modPow(x, group.p)
        return DHKeyPair(x, y, group, buildSpki(y, group))
    }

    fun computeSharedSecret(peerY: BigInteger, x: BigInteger, group: DHGroup = DEFAULT_GROUP): ByteArray {
        require(peerY > BigInteger.ONE && peerY < group.p.subtract(BigInteger.ONE)) { "Peer Y out of range" }
        val k = peerY.modPow(x, group.p)
        require(k > BigInteger.ZERO) { "Zero shared secret" }
        val pByteLen = (group.p.bitLength() + 7) / 8
        return bigToUnsignedBytes(k, paddedSize = pByteLen)
    }

    fun encryptPacket(secret: ByteArray, plaintext: String): String {
        val keySpec = SecretKeySpec(secret.copyOfRange(0, 8), "DES")
        val cipher = Cipher.getInstance("DES/ECB/PKCS5Padding")
        cipher.init(Cipher.ENCRYPT_MODE, keySpec)
        val encrypted = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        return Base64.getEncoder().encodeToString(encrypted)
    }

    fun decryptPacket(secret: ByteArray, base64Ciphertext: String): String {
        val keySpec = SecretKeySpec(secret.copyOfRange(0, 8), "DES")
        val cipher = Cipher.getInstance("DES/ECB/PKCS5Padding")
        cipher.init(Cipher.DECRYPT_MODE, keySpec)
        val raw = Base64.getMimeDecoder().decode(base64Ciphertext.trim())
        val plain = cipher.doFinal(raw)
        return String(plain, Charsets.UTF_8)
    }
}

/**
 * Encoder/decoder for genuine Xiaomi ShareMe / MiDrop Base64 JSON QR codes.
 */
object ShareMeQrCodec {

    fun buildReceiveQrPayload(
        deviceName: String,
        ssid: String,
        passphrase: String,
        ipAddress: String,
        port: Int = 8181,
        macAddress: String = "02:00:00:00:00:00",
        versionCode: Int = 34805
    ): String {
        val apJson = JSONObject().apply {
            put("ss", ssid)
            put("pd", passphrase)
            put("ip", ipAddress)
            put("pt", port)
        }.toString()
        val apB64 = Base64.getEncoder().encodeToString(apJson.toByteArray(Charsets.UTF_8))

        val btJson = JSONObject().apply {
            put("ad", macAddress)
            put("5g", 1)
            put("p2", 1)
        }.toString()
        val btB64 = Base64.getEncoder().encodeToString(btJson.toByteArray(Charsets.UTF_8))

        val envelope = JSONObject().apply {
            put("nm", deviceName)
            put("id", (100000000..999999999).random().toString())
            put("ic", 1)
            put("ap", apB64)
            put("bt", btB64)
            put("sa", 1)
            put("rq", 0)
            put("vs", versionCode)
        }.toString()
        return Base64.getEncoder().encodeToString(envelope.toByteArray(Charsets.UTF_8))
    }

    fun tryParseShareMeBase64(raw: String): ParsedQrPayload.ShareMeDirect? {
        val trimmed = raw.trim()
        if (trimmed.length < 16 || trimmed.contains("://") || trimmed.startsWith("WIFI:", true)) return null
        val decodedOuter = decodeBase64Utf8(trimmed) ?: return null
        if (!decodedOuter.startsWith("{")) return null
        return try {
            val env = JSONObject(decodedOuter)
            val apB64 = env.optString("ap", "")
            if (apB64.isBlank()) return null
            val apJsonStr = decodeBase64Utf8(apB64) ?: apB64
            if (!apJsonStr.trimStart().startsWith("{")) return null
            val ap = JSONObject(apJsonStr)
            val ssid = ap.optString("ss", ap.optString("ssid", ""))
            val pass = ap.optString("pd", ap.optString("pwd", ""))
            val ip = ap.optString("ip", "")
            val port = ap.optInt("pt", 8181)
            if (ssid.isBlank() && ip.isBlank()) return null
            val peerName = env.optString("nm", "ShareMe")
            ParsedQrPayload.ShareMeDirect(
                deviceName = peerName,
                ssid = ssid,
                passphrase = pass,
                hostIp = ip.ifBlank { "192.168.43.1" },
                port = if (port > 0) port else 8181
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun decodeBase64Utf8(input: String): String? {
        val clean = input.trim().replace("\\s+".toRegex(), "")
        return try {
            val bytes = Base64.getDecoder().decode(clean)
            String(bytes, Charsets.UTF_8)
        } catch (_: Exception) {
            try {
                val urlBytes = Base64.getUrlDecoder().decode(clean)
                String(urlBytes, Charsets.UTF_8)
            } catch (_: Exception) {
                null
            }
        }
    }
}

sealed interface SmartQrOutcome {
    data class Standard(val parsed: ParsedQrPayload) : SmartQrOutcome
    data class ProprietaryShareItAppQr(val rawUrl: String) : SmartQrOutcome
}

object SmartQrClassifier {
    private val ipRegex = Regex("""(\d{1,3}\.){3}\d{1,3}""")

    fun classify(raw: String): SmartQrOutcome {
        val clean = raw.trim()
        // 1. Check real Xiaomi ShareMe Base64 JSON QR first
        ShareMeQrCodec.tryParseShareMeBase64(clean)?.let {
            return SmartQrOutcome.Standard(it)
        }
        // 2. Check proprietary SHAREit app-to-app URL that has no local LAN IP / :2999 port
        val lower = clean.lowercase()
        val isProprietaryShareIt = (lower.contains("ushareit.com") || lower.startsWith("shareit://")) &&
            !lower.contains(":2999") &&
            !lower.contains("ip=") &&
            !ipRegex.containsMatchIn(lower)
        if (isProprietaryShareIt) {
            return SmartQrOutcome.ProprietaryShareItAppQr(clean)
        }
        return SmartQrOutcome.Standard(QrPayloadCodec.parse(clean))
    }
}

data class DiscoveredBridgeHost(
    val ip: String,
    val port: Int,
    val latencyMs: Long,
    val serviceLabel: String
)

/**
 * Fast bounded-parallel LAN scanner over Wi-Fi TRANSPORT_WIFI sockets so peers running
 * ShareMe FTP (:2121/:3121), ShareMe Direct (:8181), or SHAREit WebShare (:2999)
 * are discovered automatically without guessing IPs.
 */
object LanBridgeScanner {
    suspend fun scanForServices(
        wifiManager: WifiDirect5GhzManager,
        localIp: String,
        gatewayIp: String,
        ports: List<Int>
    ): List<DiscoveredBridgeHost> = withContext(Dispatchers.IO) {
        val priorityHosts = linkedSetOf<String>()
        if (isValidIpv4(gatewayIp)) priorityHosts += gatewayIp
        if (isValidIpv4(localIp)) {
            val prefix = localIp.substringBeforeLast('.')
            priorityHosts += "$prefix.1"
        }
        priorityHosts += listOf("192.168.43.1", "192.168.49.1")

        val found = mutableListOf<DiscoveredBridgeHost>()
        // Fast check of priority hosts first
        coroutineScope {
            val jobs = priorityHosts.filter { it != localIp }.flatMap { host ->
                ports.map { port ->
                    async { probeTcpPort(wifiManager, host, port, 420) }
                }
            }
            found += jobs.awaitAll().filterNotNull()
        }
        if (found.isNotEmpty()) {
            return@withContext found.distinctBy { "${it.ip}:${it.port}" }.sortedBy { it.latencyMs }
        }

        // If priority gateways had nothing open, scan the local /24 subnet in bounded parallel
        if (!isValidIpv4(localIp) || localIp.startsWith("127.")) {
            return@withContext emptyList()
        }
        val prefix = localIp.substringBeforeLast('.')
        val subnetHosts = (1..254)
            .map { "$prefix.$it" }
            .filter { it != localIp && it !in priorityHosts }

        val semaphore = Semaphore(32)
        coroutineScope {
            val jobs = subnetHosts.flatMap { host ->
                ports.map { port ->
                    async {
                        semaphore.withPermit {
                            probeTcpPort(wifiManager, host, port, 260)
                        }
                    }
                }
            }
            found += jobs.awaitAll().filterNotNull()
        }
        found.distinctBy { "${it.ip}:${it.port}" }.sortedBy { it.latencyMs }
    }

    private fun probeTcpPort(
        wifiManager: WifiDirect5GhzManager,
        host: String,
        port: Int,
        timeoutMs: Int
    ): DiscoveredBridgeHost? {
        val t0 = System.currentTimeMillis()
        return try {
            wifiManager.createSocketConnectedTo(host, port, timeoutMs).use {
                val dt = (System.currentTimeMillis() - t0).coerceAtLeast(1L)
                val label = when (port) {
                    2121, 3121 -> "ShareMe FTP"
                    8181 -> "ShareMe Direct"
                    2999 -> "SHAREit WebShare"
                    else -> "Service"
                }
                DiscoveredBridgeHost(host, port, dt, label)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun isValidIpv4(ip: String): Boolean {
        if (ip.isBlank() || ip == "0.0.0.0") return false
        val parts = ip.split(".")
        return parts.size == 4 && parts.all { p -> p.toIntOrNull()?.let { it in 0..255 } == true }
    }
}

/**
 * Enhanced SHAREit WebShare (:2999) + alternative WebShare JSON/HTML prober using active Wi-Fi routing.
 */
object ShareItEnhancedBridge {
    private val linkRegex = Regex("""(?:href|src|data-url|data-href)=["']([^"'#]+)["']""", RegexOption.IGNORE_CASE)
    private val jsonUrlRegex = Regex("""["']((?:https?://[^"']+)?/(?:download|file|files|apps|media|storage)[^"']+)["']""", RegexOption.IGNORE_CASE)

    suspend fun probeAndExtract(
        wifiManager: WifiDirect5GhzManager,
        customIpOrUrl: String?,
        gatewayIp: String,
        localIp: String
    ): ShareItProbeResult = withContext(Dispatchers.IO) {
        val candidates = linkedSetOf<String>()
        if (!customIpOrUrl.isNullOrBlank()) {
            val clean = customIpOrUrl.trim()
            val formatted = when {
                clean.startsWith("http://", true) || clean.startsWith("https://", true) -> clean
                clean.contains(":") -> "http://$clean"
                else -> "http://$clean:2999"
            }
            candidates += formatted
            val hostOnly = formatted.removePrefix("http://").removePrefix("https://").substringBefore("/").substringBefore(":")
            if (hostOnly.isNotBlank()) {
                candidates += "http://$hostOnly:2999"
            }
        }
        if (gatewayIp.isNotBlank() && gatewayIp != "0.0.0.0") {
            candidates += "http://$gatewayIp:2999"
        }
        if (localIp.count { it == '.' } == 3 && localIp != "0.0.0.0") {
            candidates += "http://${localIp.substringBeforeLast('.')}.1:2999"
        }
        candidates += "http://192.168.43.1:2999"
        candidates += "http://192.168.49.1:2999"

        for (baseUrl in candidates) {
            try {
                val conn = (wifiManager.openUrlConnection(baseUrl) as HttpURLConnection).apply {
                    connectTimeout = 2800
                    readTimeout = 3500
                    instanceFollowRedirects = true
                    setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 15) Jaafardrop/1.3")
                }
                val code = conn.responseCode
                val body = runCatching {
                    val s = if (code >= 400) conn.errorStream else conn.inputStream
                    s?.bufferedReader()?.readText().orEmpty()
                }.getOrDefault("")
                conn.disconnect()

                if (code in 200..399) {
                    val links = mutableMapOf<String, String>()
                    links += extractLinks(baseUrl, body)

                    // Probe secondary SHAREit WebShare / KaiOS JSON endpoints if static HTML has few links
                    for (subPath in listOf("/list", "/files", "/api/files", "/webshare/list")) {
                        val subUrl = baseUrl.trimEnd('/') + subPath
                        runCatching {
                            val subConn = (wifiManager.openUrlConnection(subUrl) as HttpURLConnection).apply {
                                connectTimeout = 1200
                                readTimeout = 1500
                            }
                            if (subConn.responseCode in 200..299) {
                                val subBody = subConn.inputStream?.bufferedReader()?.readText().orEmpty()
                                links += extractLinks(baseUrl, subBody)
                            }
                            subConn.disconnect()
                        }
                    }

                    return@withContext ShareItProbeResult(
                        reachable = true,
                        baseUrl = baseUrl,
                        detectedLinks = links.entries.map { it.key to it.value },
                        message = "Connected to SHAREit WebShare ($baseUrl)"
                    )
                }
            } catch (_: Exception) {
            }
        }

        ShareItProbeResult(
            reachable = false,
            baseUrl = candidates.firstOrNull() ?: "http://192.168.43.1:2999",
            detectedLinks = emptyList(),
            message = "لم يُعثر على خادم SHAREit WebShare (:2999). تأكد من فتح وضع WebShare في SHAREit والاتصال بشبكته."
        )
    }

    private fun extractLinks(baseUrl: String, payload: String): Map<String, String> {
        val result = linkedMapOf<String, String>()
        val baseUri = URL(baseUrl)
        val trimmed = payload.trim()

        // Try JSON array/object extraction first
        if (trimmed.startsWith("{") || trimmed.startsWith("[")) {
            runCatching {
                val arr = if (trimmed.startsWith("[")) JSONArray(trimmed)
                else JSONObject(trimmed).optJSONArray("list")
                    ?: JSONObject(trimmed).optJSONArray("files")
                    ?: JSONObject(trimmed).optJSONArray("items")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val rawUrl = obj.optString("url")
                            .ifBlank { obj.optString("downloadUrl") }
                            .ifBlank { obj.optString("path") }
                            .ifBlank { obj.optString("uri") }
                        if (rawUrl.isBlank()) continue
                        val resolved = URL(baseUri, rawUrl).toString()
                        val name = obj.optString("name")
                            .ifBlank { resolved.substringAfterLast('/').substringBefore('?') }
                            .ifBlank { "file_$i" }
                        result[name] = resolved
                    }
                }
            }
        }

        // HTML / inline URL extraction
        linkRegex.findAll(payload).forEach { m ->
            val raw = m.groupValues[1].trim()
            if (isDownloadableRef(raw)) {
                val full = runCatching { URL(baseUri, raw).toString() }.getOrNull() ?: return@forEach
                val label = raw.substringAfterLast('/').substringBefore('?').ifBlank { "SHAREit File" }
                result[label] = full
            }
        }
        jsonUrlRegex.findAll(payload).forEach { m ->
            val raw = m.groupValues[1].trim()
            val full = runCatching { URL(baseUri, raw).toString() }.getOrNull() ?: return@forEach
            val label = raw.substringAfterLast('/').substringBefore('?').ifBlank { "SHAREit File" }
            result[label] = full
        }
        return result
    }

    private fun isDownloadableRef(raw: String): Boolean {
        val l = raw.lowercase()
        if (l.startsWith("javascript:") || l.endsWith(".css") || l.endsWith(".js") || l.endsWith(".ico")) {
            return false
        }
        return l.contains("download") || l.contains("file") || l.contains("apps/") ||
            l.endsWith(".apk") || l.endsWith(".mp4") || l.endsWith(".jpg") ||
            l.endsWith(".png") || l.endsWith(".pdf") || l.endsWith(".zip") ||
            (l.contains(".") && !l.endsWith(".html") && !l.endsWith(".htm"))
    }
}

/**
 * Full ShareMe / MiDrop TCP :8181 engine with real Diffie-Hellman SPKI + DES/ECB/PKCS5Padding
 * encryption (matching Xiaomi ShareMe / OpenShareMe), plaintext fallback, raw HTTP/1.0 TCP receiver,
 * and reliable sender streaming.
 */
class ShareMeDirectV2Engine(
    private val fileRepo: FileCatalogRepository,
    private val wifiManager: WifiDirect5GhzManager,
    private val bandProvider: () -> String = { "Wi-Fi" },
    private val onHistoryRecorded: (TransferHistoryEntry) -> Unit = {}
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var receiverServer: ServerSocket? = null
    private var receiverJob: Job? = null

    private val _directLog = MutableStateFlow<List<String>>(emptyList())
    val directLog: StateFlow<List<String>> = _directLog.asStateFlow()

    private val _directReceiving = MutableStateFlow(false)
    val directReceiving: StateFlow<Boolean> = _directReceiving.asStateFlow()

    private fun appendLog(msg: String) {
        _directLog.update { (listOf(msg) + it).take(30) }
    }

    fun startDirect8181Receiver(deviceName: String, port: Int = 8181) {
        if (_directReceiving.value) return
        receiverJob = scope.launch {
            try {
                val srv = ServerSocket().apply {
                    reuseAddress = true
                    bind(InetSocketAddress(port))
                }
                receiverServer = srv
                _directReceiving.value = true
                appendLog("ShareMe :$port استماع نشط (DH + DES/ECB جاهز)")
                while (isActive && !srv.isClosed) {
                    val client = runCatching { srv.accept() }.getOrNull() ?: break
                    launch { handleIncomingClient(client, deviceName) }
                }
            } catch (e: Exception) {
                appendLog("خطأ في منفذ ShareMe :$port — ${e.message}")
                _directReceiving.value = false
            }
        }
    }

    fun stopDirect8181Receiver() {
        runCatching { receiverServer?.close() }
        receiverServer = null
        receiverJob?.cancel()
        _directReceiving.value = false
        appendLog("تم إيقاف مستقبل ShareMe :8181")
    }

    private fun handleIncomingClient(client: Socket, myDeviceName: String) {
        val peerIp = client.inetAddress.hostAddress ?: "192.168.49.1"
        var sharedSecret: ByteArray? = null
        var peerDisplayName = "ShareMe"
        try {
            client.soTimeout = 60_000
            val out = PrintWriter(OutputStreamWriter(client.getOutputStream(), Charsets.UTF_8), true)
            fun sendRaw(line: String) {
                out.print("$line\n")
                out.flush()
            }
            fun sendEncrypted(jsonObj: JSONObject) {
                val sec = sharedSecret ?: return
                val enc = ShareMeCrypto.encryptPacket(sec, jsonObj.toString())
                sendRaw(enc)
            }

            val input = BufferedInputStream(client.getInputStream())
            val lineBuf = ByteArrayOutputStream()
            val byteBuf = ByteArray(4096)

            while (true) {
                val read = input.read(byteBuf)
                if (read < 0) break
                for (i in 0 until read) {
                    val b = byteBuf[i].toInt()
                    if (b == '\n'.code || b == '\r'.code || b == 0) {
                        if (lineBuf.size() > 0) {
                            val line = lineBuf.toString(Charsets.UTF_8.name()).trim()
                            lineBuf.reset()
                            if (line.isNotEmpty()) {
                                val nextSecret = processReceiverLine(
                                    line = line,
                                    peerIp = peerIp,
                                    myDeviceName = myDeviceName,
                                    currentSecret = sharedSecret,
                                    peerNameHolder = { peerDisplayName = it },
                                    peerNameGetter = { peerDisplayName },
                                    sendRaw = ::sendRaw,
                                    sendEncrypted = ::sendEncrypted
                                )
                                if (nextSecret != null) sharedSecret = nextSecret
                            }
                        }
                    } else {
                        lineBuf.write(b)
                    }
                }
            }
        } catch (e: Exception) {
            appendLog("انقطع اتصال ShareMe ($peerIp): ${e.message}")
        } finally {
            runCatching { client.close() }
        }
    }

    private fun processReceiverLine(
        line: String,
        peerIp: String,
        myDeviceName: String,
        currentSecret: ByteArray?,
        peerNameHolder: (String) -> Unit,
        peerNameGetter: () -> String,
        sendRaw: (String) -> Unit,
        sendEncrypted: (JSONObject) -> Unit
    ): ByteArray? {
        if (line.startsWith("{")) {
            val root = runCatching { JSONObject(line) }.getOrNull() ?: return null
            val iq = root.optJSONObject("iq") ?: return null
            val action = iq.optString("action")
            val from = iq.optString("from", "ShareMe")
            peerNameHolder(from)

            if (action == "send_pk") {
                val rawParam = iq.optString("param", "")
                val decoded = runCatching { URLDecoder.decode(rawParam, "UTF-8") }.getOrDefault(rawParam)
                val pk = runCatching { JSONObject(decoded).optString("pk", "") }.getOrDefault("")
                val versionCode = iq.optInt("versionCode", 34805)

                // Try real MiDrop SPKI Diffie-Hellman first
                val spkiAttempt = runCatching { ShareMeCrypto.parseSpki(pk) }.getOrNull()
                if (spkiAttempt != null) {
                    val group = ShareMeCrypto.DHGroup(spkiAttempt.p, spkiAttempt.g)
                    val ourKeys = ShareMeCrypto.generateKeyPair(group)
                    val secret = ShareMeCrypto.computeSharedSecret(spkiAttempt.y, ourKeys.x, group)
                    val ackParam = URLEncoder.encode(JSONObject().put("pk", ourKeys.publicKeyBase64).toString(), "UTF-8").replace("+", "%20")
                    val ack = JSONObject().put(
                        "iq",
                        JSONObject().apply {
                            put("type", "set")
                            put("xmlns", "http://www.xiaomi.com/midrop")
                            put("action", "send_pk_ack")
                            put("param", ackParam)
                            put("profile", 1)
                            put("versionCode", versionCode)
                        }
                    )
                    sendRaw(ack.toString())
                    appendLog("مصافحة DH (${spkiAttempt.format}) نجحت مع $from")
                    return secret
                } else {
                    // Fallback: dummy or unencrypted send_pk
                    sendRaw(ShareMeProtocolCodec.buildSendPkAckMessage(myDeviceName, versionCode))
                    appendLog("مصافحة مفتوحة (بدون تشفير) مع $from")
                    return null
                }
            }

            // Plaintext send_files2 fallback
            if (action == "send_files2") {
                val parsed = ShareMeProtocolCodec.parseIqMessage(line)
                if (parsed != null && parsed.files.isNotEmpty()) {
                    appendLog("عرض ملفات من $from: ${parsed.files.size} ملف")
                    sendRaw("""{"iq":{"type":"set","action":"ReceptionStatus","param":"Accept"}}""")
                    scope.launch { downloadOfferedFiles(peerIp, from, parsed.files) }
                }
            }
            return null
        }

        // Encrypted Base64 DES/ECB/PKCS5Padding packet
        val sec = currentSecret ?: return null
        val plain = runCatching { ShareMeCrypto.decryptPacket(sec, line) }.getOrElse { err ->
            appendLog("فشل فك تشفير حزمة ShareMe: ${err.message}")
            return null
        }
        val msg = runCatching { JSONObject(plain) }.getOrNull() ?: return null
        val ping = msg.optJSONObject("ping")
        if (ping != null) {
            val pid = ping.optString("id", "0")
            sendEncrypted(JSONObject().put("pong", JSONObject().put("type", "pong").put("id", pid)))
            return null
        }
        val iq = msg.optJSONObject("iq") ?: return null
        if (iq.optString("action") == "send_files2") {
            val parsed = ShareMeProtocolCodec.parseIqMessage(plain) ?: return null
            if (parsed.files.isNotEmpty()) {
                val fromName = parsed.from.ifBlank { peerNameGetter() }
                appendLog("استقبال مشفّر من $fromName: ${parsed.files.size} ملف")
                sendEncrypted(
                    JSONObject().put(
                        "iq",
                        JSONObject().apply {
                            put("type", "set")
                            put("xmlns", "http://www.xiaomi.com/midrop")
                            put("action", "ReceptionStatus")
                            put("param", "Accept")
                        }
                    )
                )
                scope.launch { downloadOfferedFiles(peerIp, fromName, parsed.files) }
            }
        }
        return null
    }

    private suspend fun downloadOfferedFiles(
        peerIp: String,
        peerName: String,
        files: List<ShareMeProtocolCodec.OfferFileDescriptor>
    ) = withContext(Dispatchers.IO) {
        val outDir = fileRepo.getOutputDirectory("ShareMe")
        for (desc in files) {
            val urlStr = resolveOfferUrl(peerIp, desc.uriPath)
            val safeName = File(desc.name).name.ifBlank { "shareme_file" }
            val outFile = fileRepo.createUniqueTargetFile(outDir, safeName)
            appendLog("جاري التنزيل: ${outFile.name}...")
            val t0 = System.currentTimeMillis()
            val ok = runCatching {
                downloadViaRawHttp(urlStr, outFile)
            }
            ok.onSuccess { bytes ->
                val sec = ((System.currentTimeMillis() - t0) / 1000.0).coerceAtLeast(0.05)
                val speed = (bytes / 1_048_576.0) / sec
                appendLog("تم حفظ ${outFile.name} (${FileCatalogRepository.formatSize(bytes)}) • ${String.format("%.1f", speed)} MB/s")
                onHistoryRecorded(
                    TransferHistoryEntry(
                        id = UUID.randomUUID().toString(),
                        timestampMillis = System.currentTimeMillis(),
                        fileName = outFile.name,
                        fileCount = 1,
                        totalBytes = bytes,
                        averageSpeedMBps = speed,
                        peakSpeedMBps = speed,
                        direction = TransferDirection.RECEIVING,
                        mode = TransferMode.SHAREME,
                        peerName = peerName,
                        bandUsed = bandProvider(),
                        savedPath = outFile.absolutePath,
                        success = true
                    )
                )
            }.onFailure { err ->
                outFile.delete()
                appendLog("فشل تنزيل ${desc.name}: ${err.message}")
            }
        }
    }

    /**
     * Raw HTTP/1.0 TCP downloader resilient to Xiaomi ShareMe servers sending duplicate
     * Content-Length headers (which crash Android's HttpURLConnection) and bound to active Wi-Fi.
     */
    private fun downloadViaRawHttp(urlString: String, outFile: File): Long {
        val u = URL(urlString)
        val host = u.host
        val port = if (u.port > 0) u.port else 80
        val path = (u.path.ifBlank { "/" }) + (if (!u.query.isNullOrBlank()) "?${u.query}" else "")

        wifiManager.createSocketConnectedTo(host, port, 10_000).use { sock ->
            sock.soTimeout = 20_000
            val out = sock.getOutputStream()
            val req = "GET $path HTTP/1.0\r\nHost: $host:$port\r\nConnection: close\r\n\r\n"
            out.write(req.toByteArray(Charsets.UTF_8))
            out.flush()

            val inp = sock.getInputStream()
            val buf = ByteArray(128 * 1024)
            val headerStream = ByteArrayOutputStream()
            var headerDone = false
            var totalBytes = 0L

            FileOutputStream(outFile).use { fos ->
                while (true) {
                    val n = inp.read(buf)
                    if (n < 0) break
                    if (!headerDone) {
                        headerStream.write(buf, 0, n)
                        val arr = headerStream.toByteArray()
                        val marker = findHeaderEnd(arr)
                        if (marker >= 0) {
                            headerDone = true
                            val headerText = String(arr, 0, marker, Charsets.ISO_8859_1)
                            val statusLine = headerText.lineSequence().firstOrNull().orEmpty()
                            if (!statusLine.contains("200") && !statusLine.contains("206")) {
                                throw IllegalStateException("HTTP error: $statusLine")
                            }
                            val bodyStart = marker + 4
                            if (bodyStart < arr.size) {
                                val len = arr.size - bodyStart
                                fos.write(arr, bodyStart, len)
                                totalBytes += len
                            }
                        }
                    } else {
                        fos.write(buf, 0, n)
                        totalBytes += n
                    }
                }
            }
            if (!headerDone) throw IllegalStateException("Empty HTTP response from ShareMe")
            return totalBytes
        }
    }

    private fun findHeaderEnd(bytes: ByteArray): Int {
        for (i in 0..bytes.size - 4) {
            if (bytes[i] == '\r'.code.toByte() &&
                bytes[i + 1] == '\n'.code.toByte() &&
                bytes[i + 2] == '\r'.code.toByte() &&
                bytes[i + 3] == '\n'.code.toByte()
            ) {
                return i
            }
        }
        return -1
    }

    private fun resolveOfferUrl(peerIp: String, uriPath: String): String {
        if (uriPath.startsWith("http://", true) || uriPath.startsWith("https://", true)) {
            return uriPath
        }
        if (uriPath.startsWith(":")) {
            val portStr = uriPath.removePrefix(":").substringBefore("/")
            val relPath = "/" + uriPath.substringAfter("/", "")
            return "http://$peerIp:${portStr.ifBlank { "80" }}$relPath"
        }
        val cleanPath = if (uriPath.startsWith("/")) uriPath else "/$uriPath"
        return "http://$peerIp$cleanPath"
    }

    suspend fun sendViaDirect8181(
        targetHost: String,
        targetPort: Int = 8181,
        files: List<ShareableFile>,
        myDeviceName: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            if (files.isEmpty()) throw IllegalStateException("لا توجد ملفات محددة للإرسال")

            var httpServer: ServerSocket? = null
            var controlSock: Socket? = null
            val servedFiles = files.mapIndexed { idx, file -> idx to file }.toMap()
            val filesCompleted = AtomicInteger(0)
            val allServedSignal = CompletableDeferred<Unit>()

            try {
                val srv = ServerSocket(0)
                httpServer = srv
                val filePort = srv.localPort

                val httpJob = launch {
                    while (isActive && !srv.isClosed) {
                        val s = runCatching { srv.accept() }.getOrNull() ?: break
                        launch {
                            var sentAny = false
                            try {
                                val reader = s.getInputStream().bufferedReader()
                                val reqLine = reader.readLine() ?: return@launch
                                while (true) {
                                    val h = reader.readLine() ?: break
                                    if (h.isEmpty()) break
                                }
                                val path = reqLine.split(" ").getOrNull(1).orEmpty()
                                val idx = path.trimStart('/').substringBefore("/").toIntOrNull()
                                val file = idx?.let { servedFiles[it] }
                                val out = BufferedOutputStream(s.getOutputStream())
                                if (file == null) {
                                    out.write("HTTP/1.0 404 Not Found\r\nContent-Length: 0\r\n\r\n".toByteArray())
                                    out.flush()
                                } else {
                                    val header = "HTTP/1.0 200 OK\r\nContent-Type: application/octet-stream\r\nContent-Length: ${file.sizeBytes}\r\nConnection: close\r\n\r\n"
                                    out.write(header.toByteArray(Charsets.US_ASCII))
                                    if (!reqLine.startsWith("HEAD", ignoreCase = true)) {
                                        fileRepo.openInputStream(file)?.use { it.copyTo(out, 256 * 1024) }
                                    }
                                    out.flush()
                                    sentAny = true
                                    appendLog("تم سحب الملف من ShareMe: ${file.name}")
                                }
                            } catch (_: Exception) {
                            } finally {
                                runCatching { s.close() }
                                if (sentAny && filesCompleted.incrementAndGet() >= servedFiles.size) {
                                    allServedSignal.complete(Unit)
                                }
                            }
                        }
                    }
                }

                appendLog("الاتصال بـ $targetHost:$targetPort...")
                val sock = wifiManager.createSocketConnectedTo(targetHost, targetPort, 8_000)
                controlSock = sock
                sock.soTimeout = 30_000
                val out = PrintWriter(OutputStreamWriter(sock.getOutputStream(), Charsets.UTF_8), true)
                val inp = BufferedInputStream(sock.getInputStream())

                fun readOneLine(): String? {
                    val b = ByteArrayOutputStream()
                    while (true) {
                        val c = inp.read()
                        if (c < 0) return if (b.size() > 0) b.toString(Charsets.UTF_8.name()) else null
                        if (c == '\n'.code || c == '\r'.code || c == 0) {
                            if (b.size() > 0) return b.toString(Charsets.UTF_8.name())
                        } else {
                            b.write(c)
                        }
                    }
                }

                // Compute MD5 hashes & build descriptors
                val descriptors = files.mapIndexed { idx, f ->
                    val safeName = f.name.replace(" ", "_")
                    ShareMeProtocolCodec.OfferFileDescriptor(
                        name = f.name,
                        sizeBytes = f.sizeBytes,
                        uriPath = ":$filePort/$idx/$safeName",
                        md5 = computeMd5(fileRepo.openInputStream(f))
                    )
                }

                // Send real PKCS#3 SPKI send_pk handshake
                val keys = ShareMeCrypto.generateKeyPair(ShareMeCrypto.DEFAULT_GROUP)
                val pkParam = URLEncoder.encode(JSONObject().put("pk", keys.publicKeyBase64).toString(), "UTF-8")
                val sendPkJson = JSONObject().put(
                    "iq",
                    JSONObject().apply {
                        put("type", "set")
                        put("xmlns", "http://www.xiaomi.com/midrop")
                        put("action", "send_pk")
                        put("param", pkParam)
                        put("from", myDeviceName)
                        put("profile", 0)
                        put("versionCode", 34805)
                    }
                ).toString()

                out.print("$sendPkJson\n")
                out.flush()
                appendLog("تم إرسال مفتاح DH (send_pk)...")

                val ackLine = readOneLine() ?: throw IllegalStateException("أغلق الطرف الآخر الاتصال بعد send_pk")
                val ackRoot = runCatching { JSONObject(ackLine) }.getOrNull()
                val ackIq = ackRoot?.optJSONObject("iq")
                val ackParamRaw = ackIq?.optString("param", "").orEmpty()
                val ackDecoded = runCatching { URLDecoder.decode(ackParamRaw, "UTF-8") }.getOrDefault(ackParamRaw)
                val ackPk = runCatching { JSONObject(ackDecoded).optString("pk", "") }.getOrDefault("")

                var sharedSecret: ByteArray? = null
                if (ackPk.isNotBlank()) {
                    val peerSpki = runCatching { ShareMeCrypto.parseSpki(ackPk) }.getOrNull()
                    if (peerSpki != null && peerSpki.p == keys.group.p && peerSpki.g == keys.group.g) {
                        sharedSecret = ShareMeCrypto.computeSharedSecret(peerSpki.y, keys.x, keys.group)
                        appendLog("اكتملت مصافحة DH المشفرة مع $targetHost")
                    }
                }

                val offerJson = ShareMeProtocolCodec.buildSendFiles2Message(myDeviceName, descriptors, 34805)
                val secretSnapshot = sharedSecret
                if (secretSnapshot != null) {
                    val encOffer = ShareMeCrypto.encryptPacket(secretSnapshot, offerJson)
                    out.print("$encOffer\n")
                    out.flush()
                } else {
                    out.print("$offerJson\n")
                    out.flush()
                }
                appendLog("تم إرسال عرض ${files.size} ملف — بانتظار قبول ShareMe...")

                // Wait for HTTP downloads (up to 90s) while answering encrypted pings
                withTimeoutOrNull(90_000) {
                    val controlReader = launch {
                        while (isActive) {
                            val line = runCatching { readOneLine() }.getOrNull() ?: break
                            val text = if (secretSnapshot != null && !line.startsWith("{")) {
                                runCatching { ShareMeCrypto.decryptPacket(secretSnapshot, line) }.getOrNull()
                            } else {
                                line
                            } ?: continue
                            val msg = runCatching { JSONObject(text) }.getOrNull() ?: continue
                            msg.optJSONObject("ping")?.let { ping ->
                                val pid = ping.optString("id", "0")
                                val pong = JSONObject().put("pong", JSONObject().put("type", "pong").put("id", pid)).toString()
                                val outLine = if (secretSnapshot != null) ShareMeCrypto.encryptPacket(secretSnapshot, pong) else pong
                                out.print("$outLine\n")
                                out.flush()
                            }
                            msg.optJSONObject("iq")?.let { respIq ->
                                val act = respIq.optString("action")
                                val prm = respIq.optString("param")
                                if (act.isNotBlank()) appendLog("رد ShareMe: $act $prm")
                            }
                        }
                    }
                    allServedSignal.await()
                    delay(500)
                    controlReader.cancel()
                }

                httpJob.cancel()
                val doneCount = filesCompleted.get()
                if (doneCount > 0) {
                    "تم إرسال $doneCount/${files.size} ملف إلى ShareMe"
                } else {
                    "تم إرسال العرض إلى ShareMe ($targetHost:$targetPort) — تحقق من القبول على الهاتف الآخر"
                }
            } finally {
                runCatching { controlSock?.close() }
                runCatching { httpServer?.close() }
            }
        }
    }

    private fun computeMd5(stream: InputStream?): String {
        if (stream == null) return "d41d8cd98f00b204e9800998ecf8427e"
        return try {
            val md = MessageDigest.getInstance("MD5")
            val buf = ByteArray(64 * 1024)
            stream.use { inp ->
                while (true) {
                    val n = inp.read(buf)
                    if (n < 0) break
                    md.update(buf, 0, n)
                }
            }
            md.digest().joinToString("") { "%02x".format(it) }
        } catch (_: Exception) {
            "d41d8cd98f00b204e9800998ecf8427e"
        }
    }
}
