package com.jaafar.drop.network

import com.jaafar.drop.data.FileCatalogRepository
import com.jaafar.drop.model.ShareableFile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.net.URLEncoder

data class WebShareStatus(
    val running: Boolean = false,
    val port: Int = 8088,
    val url: String = "",
    val sharedCount: Int = 0,
    val uploadedFilesCount: Int = 0,
    val lastUploadName: String = ""
)

interface WebShareHostProvider {
    fun getDeviceName(): String
    fun getSharedFiles(): List<ShareableFile>
    fun openSharedStream(file: ShareableFile): InputStream?
    fun getOwnApkFile(): File?
    fun createUploadTargetFile(fileName: String): File
    fun onUploadCompleted(file: File) {}
}

class WebShareHttpServer(
    private val hostProvider: WebShareHostProvider
) {
    companion object {
        const val DEFAULT_PORT = 8088
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var serverSocket: ServerSocket? = null
    private var serverJob: Job? = null

    private val _status = MutableStateFlow(WebShareStatus())
    val status: StateFlow<WebShareStatus> = _status.asStateFlow()

    var actualPort: Int = DEFAULT_PORT
        private set

    fun start(port: Int = DEFAULT_PORT, hostIpProvider: () -> String = { NetworkTelemetryMonitor.resolveBestLocalIp() }) {
        if (_status.value.running) {
            refreshUrls(hostIpProvider())
            return
        }
        serverJob = scope.launch {
            try {
                val srv = ServerSocket().apply {
                    reuseAddress = true
                    bind(InetSocketAddress(port))
                }
                serverSocket = srv
                actualPort = srv.localPort
                val ip = hostIpProvider().takeIf { it != "0.0.0.0" } ?: "192.168.43.1"
                _status.value = WebShareStatus(
                    running = true,
                    port = actualPort,
                    url = "http://$ip:$actualPort",
                    sharedCount = hostProvider.getSharedFiles().size
                )

                while (isActive && !srv.isClosed) {
                    val client = runCatching { srv.accept() }.getOrNull() ?: break
                    launch { handleClient(client) }
                }
            } catch (_: Exception) {
                _status.value = WebShareStatus(running = false)
            }
        }
    }

    fun refreshUrls(ip: String) {
        val cleanIp = ip.takeIf { it != "0.0.0.0" && it.isNotBlank() } ?: return
        _status.value = _status.value.copy(
            url = "http://$cleanIp:$actualPort",
            sharedCount = hostProvider.getSharedFiles().size
        )
    }

    fun stop() {
        runCatching { serverSocket?.close() }
        serverSocket = null
        serverJob?.cancel()
        serverJob = null
        _status.value = WebShareStatus(running = false)
    }

    private fun handleClient(socket: Socket) {
        try {
            socket.tcpNoDelay = true
            socket.sendBufferSize = 512 * 1024
            socket.receiveBufferSize = 512 * 1024
            val input = BufferedInputStream(socket.getInputStream(), 64 * 1024)
            val output = BufferedOutputStream(socket.getOutputStream(), 64 * 1024)

            val requestLine = readAsciiLine(input) ?: return
            val parts = requestLine.split(" ")
            if (parts.size < 2) return
            val method = parts[0].uppercase()
            val rawPath = parts[1]
            val path = rawPath.substringBefore("?")
            val query = rawPath.substringAfter("?", "")

            val headers = mutableMapOf<String, String>()
            while (true) {
                val hLine = readAsciiLine(input) ?: break
                if (hLine.isEmpty()) break
                val colon = hLine.indexOf(':')
                if (colon > 0) {
                    headers[hLine.substring(0, colon).trim().lowercase()] =
                        hLine.substring(colon + 1).trim()
                }
            }

            when {
                method == "GET" && path == "/" -> servePortalHtml(output)
                method == "GET" && path == "/app" -> serveApk(output, headers["range"])
                method == "GET" && path == "/download-app" -> serveApk(output, headers["range"])
                method == "GET" && path == "/api/files" -> serveFilesJson(output)
                method == "GET" && path.startsWith("/file/") -> {
                    val idx = path.removePrefix("/file/").substringBefore("/").toIntOrNull()
                    val files = hostProvider.getSharedFiles()
                    if (idx != null && idx in files.indices) {
                        serveSharedFile(output, files[idx], headers["range"])
                    } else {
                        sendText(output, 404, "Not Found", "text/plain", "File not found")
                    }
                }
                method == "POST" && path == "/upload" -> handleUpload(input, output, headers, query)
                else -> sendText(output, 404, "Not Found", "text/plain", "Unknown route")
            }
        } catch (_: Exception) {
        } finally {
            runCatching { socket.close() }
        }
    }

    private fun serveFilesJson(output: BufferedOutputStream) {
        val files = hostProvider.getSharedFiles()
        val json = buildString {
            append("{\"device\":\"")
            append(escapeJson(hostProvider.getDeviceName()))
            append("\",\"files\":[")
            files.forEachIndexed { idx, f ->
                if (idx > 0) append(',')
                append("{\"index\":").append(idx)
                append(",\"name\":\"").append(escapeJson(f.name)).append('"')
                append(",\"size\":").append(f.sizeBytes)
                append(",\"mime\":\"").append(escapeJson(f.mimeType)).append('"')
                append('}')
            }
            append("]}")
        }
        sendText(output, 200, "OK", "application/json; charset=utf-8", json)
    }

    private fun servePortalHtml(output: BufferedOutputStream) {
        val files = hostProvider.getSharedFiles()
        val device = escapeHtml(hostProvider.getDeviceName())
        val rows = if (files.isEmpty()) {
            """<div class="empty">لا توجد ملفات محددة حالياً — يمكنك إرسال ملفات من جهازك إلى $device بالأسفل، أو تحميل تطبيق Jaafardrop!</div>"""
        } else {
            files.mapIndexed { idx, f ->
                val urlName = URLEncoder.encode(f.name, "UTF-8").replace("+", "%20")
                """
                <div class="file-row">
                  <div class="file-meta">
                    <div class="file-name">${escapeHtml(f.name)}</div>
                    <div class="file-size">${FileCatalogRepository.formatSize(f.sizeBytes)} • ${escapeHtml(f.mimeType)}</div>
                  </div>
                  <a class="btn-glass" href="/file/$idx/$urlName" download="${escapeHtml(f.name)}">تنزيل</a>
                </div>
                """.trimIndent()
            }.joinToString("\n")
        }

        val html = """
            <!DOCTYPE html>
            <html lang="ar" dir="rtl">
            <head>
              <meta charset="utf-8" />
              <meta name="viewport" content="width=device-width,initial-scale=1" />
              <title>Jaafardrop • $device</title>
              <style>
                :root { color-scheme: dark; }
                * { box-sizing: border-box; font-family: system-ui, -apple-system, 'Segoe UI', sans-serif; }
                body {
                  margin: 0; min-height: 100vh; color: #f8fafc;
                  background: radial-gradient(circle at 15% 15%, rgba(56,189,248,0.28), transparent 45%),
                              radial-gradient(circle at 85% 80%, rgba(168,85,247,0.28), transparent 45%),
                              #070b14;
                  padding: 20px 14px 48px;
                }
                .wrap { max-width: 680px; margin: 0 auto; display: flex; flex-direction: column; gap: 16px; }
                .glass {
                  background: rgba(255,255,255,0.09);
                  backdrop-filter: blur(22px); -webkit-backdrop-filter: blur(22px);
                  border: 1px solid rgba(255,255,255,0.24);
                  border-radius: 24px; padding: 20px;
                  box-shadow: 0 18px 40px rgba(0,0,0,0.38);
                }
                h1 { margin: 0 0 6px; font-size: 1.55rem; background: linear-gradient(90deg, #67e8f9, #c084fc); -webkit-background-clip: text; -webkit-text-fill-color: transparent; }
                .sub { color: #cbd5e1; font-size: 0.92rem; }
                .apk-box { display: flex; align-items: center; justify-content: space-between; gap: 12px; flex-wrap: wrap; }
                .btn-primary {
                  display: inline-block; text-decoration: none; font-weight: 700; color: #05131f;
                  background: linear-gradient(135deg, #67e8f9, #38bdf8, #a78bfa);
                  padding: 12px 20px; border-radius: 16px; border: none; cursor: pointer; font-size: 0.95rem;
                }
                .btn-glass {
                  text-decoration: none; color: #f8fafc; font-weight: 600;
                  background: rgba(56,189,248,0.22); border: 1px solid rgba(103,232,249,0.45);
                  padding: 9px 16px; border-radius: 14px; white-space: nowrap;
                }
                .file-row {
                  display: flex; align-items: center; justify-content: space-between; gap: 12px;
                  padding: 12px; border-radius: 16px; background: rgba(255,255,255,0.06);
                  border: 1px solid rgba(255,255,255,0.12); margin-top: 10px;
                }
                .file-meta { min-width: 0; }
                .file-name { font-weight: 600; word-break: break-word; }
                .file-size { font-size: 0.8rem; color: #94a3b8; margin-top: 2px; }
                .upload-zone { display: flex; flex-direction: column; gap: 12px; }
                input[type=file] { color: #e2e8f0; }
                progress { width: 100%; height: 10px; border-radius: 99px; overflow: hidden; }
                .empty { color: #cbd5e1; font-size: 0.92rem; line-height: 1.6; }
              </style>
            </head>
            <body>
              <div class="wrap">
                <div class="glass">
                  <h1>Jaafardrop • $device</h1>
                  <div class="sub">بوابة النقل اللاسلكي السريع عبر Wi-Fi — بدون إنترنت</div>
                </div>

                <div class="glass apk-box">
                  <div>
                    <div style="font-weight:700;font-size:1.05rem">تطبيق Jaafardrop للأندرويد (5GHz)</div>
                    <div class="sub">حمّل التطبيق الآن للاتصال المباشر فائق السرعة مع جهاز $device</div>
                  </div>
                  <a class="btn-primary" href="/download-app" download="Jaafardrop.apk">تحميل Jaafardrop.apk</a>
                </div>

                <div class="glass">
                  <div style="font-weight:700;font-size:1.05rem;margin-bottom:6px">الملفات الجاهزة للتنزيل (${files.size})</div>
                  $rows
                </div>

                <div class="glass upload-zone">
                  <div style="font-weight:700;font-size:1.05rem">إرسال ملفات إلى $device</div>
                  <div class="sub">اختر أي صورة أو فيديو أو ملف من هاتفك أو الكمبيوتر لإرساله فوراً</div>
                  <input id="picker" type="file" multiple />
                  <button class="btn-primary" onclick="uploadFiles()">إرسال الملفات الآن</button>
                  <progress id="prog" value="0" max="100" style="display:none"></progress>
                  <div id="status" class="sub"></div>
                </div>
              </div>
              <script>
                async function uploadFiles() {
                  const files = document.getElementById('picker').files;
                  if (!files.length) return;
                  const prog = document.getElementById('prog');
                  const status = document.getElementById('status');
                  prog.style.display = 'block';
                  for (let i = 0; i < files.length; i++) {
                    const f = files[i];
                    status.textContent = 'جاري إرسال ' + f.name + ' (' + (i + 1) + '/' + files.length + ')...';
                    await new Promise((resolve, reject) => {
                      const xhr = new XMLHttpRequest();
                      xhr.open('POST', '/upload?name=' + encodeURIComponent(f.name));
                      xhr.upload.onprogress = (e) => {
                        if (e.lengthComputable) prog.value = Math.round((e.loaded / e.total) * 100);
                      };
                      xhr.onload = () => xhr.status < 300 ? resolve() : reject(new Error(xhr.statusText));
                      xhr.onerror = reject;
                      xhr.send(f);
                    });
                  }
                  prog.value = 100;
                  status.textContent = 'تم إرسال ' + files.length + ' ملف بنجاح إلى Download/Jaafardrop!';
                }
              </script>
            </body>
            </html>
        """.trimIndent()
        sendText(output, 200, "OK", "text/html; charset=utf-8", html)
    }

    private fun serveApk(output: BufferedOutputStream, rangeHeader: String?) {
        val apk = hostProvider.getOwnApkFile()
        if (apk == null || !apk.exists()) {
            sendText(output, 404, "Not Found", "text/plain", "APK unavailable")
            return
        }
        val length = apk.length()
        FileInputStream(apk).use { stream ->
            streamWithRange(
                output = output,
                input = stream,
                totalSize = length,
                mime = "application/vnd.android.package-archive",
                downloadName = "Jaafardrop.apk",
                rangeHeader = rangeHeader
            )
        }
    }

    private fun serveSharedFile(output: BufferedOutputStream, file: ShareableFile, rangeHeader: String?) {
        val stream = hostProvider.openSharedStream(file)
        if (stream == null) {
            sendText(output, 404, "Not Found", "text/plain", "Cannot open file")
            return
        }
        stream.use { inp ->
            streamWithRange(
                output = output,
                input = inp,
                totalSize = file.sizeBytes,
                mime = file.mimeType,
                downloadName = file.name,
                rangeHeader = rangeHeader
            )
        }
    }

    private fun streamWithRange(
        output: BufferedOutputStream,
        input: InputStream,
        totalSize: Long,
        mime: String,
        downloadName: String,
        rangeHeader: String?
    ) {
        val encodedName = URLEncoder.encode(downloadName, "UTF-8").replace("+", "%20")
        var start = 0L
        var end = if (totalSize > 0) totalSize - 1 else -1L
        var isPartial = false

        if (!rangeHeader.isNullOrBlank() && totalSize > 0 && rangeHeader.startsWith("bytes=")) {
            val spec = rangeHeader.removePrefix("bytes=").substringBefore(",")
            val sStr = spec.substringBefore("-")
            val eStr = spec.substringAfter("-", "")
            val parsedStart = sStr.toLongOrNull()
            if (parsedStart != null && parsedStart in 0 until totalSize) {
                start = parsedStart
                end = eStr.toLongOrNull()?.coerceIn(start, totalSize - 1) ?: (totalSize - 1)
                isPartial = true
            }
        }

        val contentLen = if (totalSize > 0) (end - start + 1) else -1L
        val statusLine = if (isPartial) "HTTP/1.1 206 Partial Content" else "HTTP/1.1 200 OK"
        val headers = buildString {
            append(statusLine).append("\r\n")
            append("Content-Type: ").append(mime).append("\r\n")
            append("Accept-Ranges: bytes\r\n")
            if (contentLen >= 0) append("Content-Length: ").append(contentLen).append("\r\n")
            if (isPartial) append("Content-Range: bytes ").append(start).append("-").append(end).append("/").append(totalSize).append("\r\n")
            append("Content-Disposition: attachment; filename=\"").append(downloadName.replace("\"", "_"))
                .append("\"; filename*=UTF-8''").append(encodedName).append("\r\n")
            append("Connection: close\r\n\r\n")
        }
        output.write(headers.toByteArray(Charsets.UTF_8))

        if (start > 0) {
            var remainingToSkip = start
            while (remainingToSkip > 0) {
                val skipped = input.skip(remainingToSkip)
                if (skipped <= 0) {
                    if (input.read() < 0) break
                    remainingToSkip--
                } else {
                    remainingToSkip -= skipped
                }
            }
        }

        val buf = ByteArray(256 * 1024)
        var remaining = contentLen
        while (true) {
            val toRead = if (remaining < 0) buf.size else minOf(buf.size.toLong(), remaining).toInt()
            if (toRead <= 0) break
            val n = input.read(buf, 0, toRead)
            if (n < 0) break
            output.write(buf, 0, n)
            if (remaining > 0) remaining -= n
        }
        output.flush()
    }

    private fun handleUpload(
        input: BufferedInputStream,
        output: BufferedOutputStream,
        headers: Map<String, String>,
        query: String
    ) {
        val contentLength = headers["content-length"]?.toLongOrNull() ?: -1L
        val rawName = query.split("&")
            .firstOrNull { it.startsWith("name=") }
            ?.substringAfter("name=")
            ?.let { URLDecoder.decode(it, "UTF-8") }
            ?.takeIf { it.isNotBlank() }
            ?: "upload_${System.currentTimeMillis()}"

        val targetFile = hostProvider.createUploadTargetFile(rawName)
        val buf = ByteArray(256 * 1024)
        var remaining = contentLength
        FileOutputStream(targetFile).use { fos ->
            while (remaining < 0 || remaining > 0) {
                val maxRead = if (remaining < 0) buf.size else minOf(buf.size.toLong(), remaining).toInt()
                val n = input.read(buf, 0, maxRead)
                if (n < 0) break
                fos.write(buf, 0, n)
                if (remaining > 0) remaining -= n
            }
        }
        hostProvider.onUploadCompleted(targetFile)
        _status.value = _status.value.copy(
            uploadedFilesCount = _status.value.uploadedFilesCount + 1,
            lastUploadName = targetFile.name
        )
        sendText(output, 200, "OK", "application/json", "{\"ok\":true,\"name\":\"${escapeJson(targetFile.name)}\"}")
    }

    private fun sendText(
        output: OutputStream,
        code: Int,
        reason: String,
        contentType: String,
        body: String
    ) {
        val bytes = body.toByteArray(Charsets.UTF_8)
        val hdr = "HTTP/1.1 $code $reason\r\nContent-Type: $contentType\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n"
        output.write(hdr.toByteArray(Charsets.UTF_8))
        output.write(bytes)
        output.flush()
    }

    private fun readAsciiLine(input: InputStream): String? {
        val out = ByteArrayOutputStream()
        while (true) {
            val b = input.read()
            if (b < 0) return if (out.size() == 0) null else out.toString("UTF-8")
            if (b == '\n'.code) break
            if (b != '\r'.code) out.write(b)
        }
        return out.toString("UTF-8")
    }

    private fun escapeHtml(s: String): String =
        s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

    private fun escapeJson(s: String): String =
        s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n")
}
