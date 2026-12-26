package com.jaafar.drop.network

import com.jaafar.drop.data.FileCatalogRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URLDecoder

data class ShareItProbeResult(
    val reachable: Boolean,
    val baseUrl: String,
    val statusCode: Int = 0,
    val detectedLinks: List<Pair<String, String>> = emptyList(),
    val message: String = ""
)

class ShareItBridge(
    private val wifiManager: WifiDirect5GhzManager,
    private val fileRepo: FileCatalogRepository
) {
    companion object {
        const val SHAREIT_WEBSHARE_PORT = 2999
    }

    suspend fun probeGateways(
        customIpOrUrl: String? = null,
        currentGateway: String = ""
    ): ShareItProbeResult = withContext(Dispatchers.IO) {
        val candidates = buildList {
            if (!customIpOrUrl.isNullOrBlank()) {
                val normalized = when {
                    customIpOrUrl.startsWith("http://") || customIpOrUrl.startsWith("https://") -> customIpOrUrl
                    customIpOrUrl.contains(":") -> "http://$customIpOrUrl"
                    else -> "http://$customIpOrUrl:$SHAREIT_WEBSHARE_PORT"
                }
                add(normalized.trimEnd('/'))
            }
            if (currentGateway.isNotBlank() && currentGateway != "0.0.0.0") {
                add("http://$currentGateway:$SHAREIT_WEBSHARE_PORT")
            }
            add("http://192.168.43.1:$SHAREIT_WEBSHARE_PORT")
            add("http://192.168.49.1:$SHAREIT_WEBSHARE_PORT")
        }.distinct()

        for (baseUrl in candidates) {
            try {
                val conn = (wifiManager.openUrlConnection(baseUrl) as HttpURLConnection).apply {
                    connectTimeout = 2500
                    readTimeout = 3500
                    instanceFollowRedirects = true
                }
                val code = conn.responseCode
                val body = runCatching {
                    val stream = if (code < 400) conn.inputStream else conn.errorStream
                    stream?.bufferedReader()?.readText().orEmpty()
                }.getOrDefault("")
                conn.disconnect()

                if (code in 200..399) {
                    val links = extractDownloadLinks(baseUrl, body)
                    return@withContext ShareItProbeResult(
                        reachable = true,
                        baseUrl = baseUrl,
                        statusCode = code,
                        detectedLinks = links,
                        message = "Connected to SHAREit WebShare ($baseUrl)"
                    )
                }
            } catch (_: Exception) {
            }
        }

        ShareItProbeResult(
            reachable = false,
            baseUrl = candidates.firstOrNull() ?: "http://192.168.43.1:2999",
            message = "No active SHAREit WebShare (:2999) found. Connect to SHAREit's hotspot first."
        )
    }

    suspend fun downloadFromUrl(
        fileUrl: String,
        suggestedName: String,
        onProgress: (Long, Long, Double) -> Unit = { _, _, _ -> }
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val conn = (wifiManager.openUrlConnection(fileUrl) as HttpURLConnection).apply {
                connectTimeout = 8000
                readTimeout = 15000
                instanceFollowRedirects = true
            }
            val code = conn.responseCode
            if (code !in 200..299) {
                conn.disconnect()
                error("HTTP $code")
            }
            val total = conn.contentLengthLong
            val dispName = conn.getHeaderField("Content-Disposition")
                ?.let { d ->
                    Regex("""filename\*?=(?:UTF-8'')?"?([^";]+)"?""", RegexOption.IGNORE_CASE)
                        .find(d)?.groupValues?.getOrNull(1)
                }
                ?.let { runCatching { URLDecoder.decode(it, "UTF-8") }.getOrDefault(it) }
            val cleanName = (dispName ?: suggestedName).ifBlank { "shareit_file_${System.currentTimeMillis()}" }
            val outDir = fileRepo.getOutputDirectory("SHAREit")
            val target = fileRepo.createUniqueTargetFile(outDir, cleanName)

            val startMs = System.currentTimeMillis()
            var received = 0L
            conn.inputStream.use { inp ->
                FileOutputStream(target).use { fos ->
                    val buf = ByteArray(256 * 1024)
                    while (true) {
                        val n = inp.read(buf)
                        if (n < 0) break
                        fos.write(buf, 0, n)
                        received += n
                        val sec = ((System.currentTimeMillis() - startMs) / 1000.0).coerceAtLeast(0.05)
                        onProgress(received, total, (received / 1_048_576.0) / sec)
                    }
                }
            }
            conn.disconnect()
            target
        }
    }

    private fun extractDownloadLinks(baseUrl: String, html: String): List<Pair<String, String>> {
        if (html.isBlank()) return emptyList()
        val hrefRegex = Regex("""href\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
        val results = mutableListOf<Pair<String, String>>()
        for (m in hrefRegex.findAll(html)) {
            val href = m.groupValues[1]
            if (href.startsWith("#") || href.startsWith("javascript:") || href.endsWith(".css") || href.endsWith(".js")) {
                continue
            }
            if (href.contains("download", true) || href.contains("file", true) || href.contains("apps/", true) || href.contains(".")) {
                val abs = when {
                    href.startsWith("http") -> href
                    href.startsWith("/") -> "$baseUrl$href"
                    else -> "$baseUrl/$href"
                }
                val label = href.substringAfterLast('/').substringBefore('?').ifBlank { "Download" }
                results.add(label to abs)
            }
        }
        return results.distinctBy { it.second }.take(30)
    }
}
