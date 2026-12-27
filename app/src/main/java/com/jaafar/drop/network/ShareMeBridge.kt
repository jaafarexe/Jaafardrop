package com.jaafar.drop.network

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.os.ParcelUuid
import com.jaafar.drop.data.FileCatalogRepository
import com.jaafar.drop.model.FtpRemoteEntry
import com.jaafar.drop.model.PeerDevice
import com.jaafar.drop.model.ShareableFile
import com.jaafar.drop.model.TransferMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.BufferedReader
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.io.PrintWriter
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.UUID

object ShareMeProtocolCodec {
    private const val XMLNS = "http://www.xiaomi.com/midrop"

    fun buildSendPkMessage(deviceName: String, versionCode: Int = 34608): String {
        val param = URLEncoder.encode("""{"pk":"jaafardrop"}""", "UTF-8").replace("+", "%20")
        return JSONObject().put(
            "iq",
            JSONObject().apply {
                put("type", "set")
                put("xmlns", XMLNS)
                put("action", "send_pk")
                put("param", param)
                put("from", deviceName)
                put("profile", 0)
                put("versionCode", versionCode)
            }
        ).toString()
    }

    fun buildSendPkAckMessage(deviceName: String, versionCode: Int = 34608): String {
        return JSONObject().put(
            "iq",
            JSONObject().apply {
                put("type", "result")
                put("xmlns", XMLNS)
                put("action", "send_pk_ack")
                put("from", deviceName)
                put("versionCode", versionCode)
            }
        ).toString()
    }

    data class OfferFileDescriptor(
        val name: String,
        val sizeBytes: Long,
        val uriPath: String,
        val md5: String
    )

    fun buildSendFiles2Message(
        deviceName: String,
        files: List<OfferFileDescriptor>,
        versionCode: Int = 34608
    ): String {
        val arr = JSONArray()
        files.forEach { f ->
            arr.put(
                JSONObject().apply {
                    put("type", "NormalFile")
                    put("name", f.name)
                    put("sze", f.sizeBytes)
                    put("size", f.sizeBytes)
                    put("uri", f.uriPath)
                    put("file_path", "/storage/emulated/0/Download/${f.name}")
                    put("is_dir", false)
                    put("silence", false) // Always require explicit user visibility & consent
                    put("md5", f.md5)
                    put("packageName", "null")
                }
            )
        }
        val paramJson = JSONObject().put("list", arr).toString()
        val encodedParam = URLEncoder.encode(paramJson, "UTF-8").replace("+", "%20")
        return JSONObject().put(
            "iq",
            JSONObject().apply {
                put("type", "set")
                put("id", UUID.randomUUID().toString().take(8))
                put("xmlns", XMLNS)
                put("action", "send_files2")
                put("param", encodedParam)
                put("from", deviceName)
                put("profile", 1)
                put("versionCode", versionCode)
            }
        ).toString()
    }

    data class ParsedIq(
        val action: String,
        val from: String,
        val rawParam: String,
        val files: List<OfferFileDescriptor>
    )

    fun parseIqMessage(jsonLine: String): ParsedIq? {
        return try {
            val root = JSONObject(jsonLine)
            val iq = root.optJSONObject("iq") ?: return null
            val action = iq.optString("action")
            val from = iq.optString("from", "ShareMe")
            val rawParam = iq.optString("param", "")
            val decodedParam = if (rawParam.contains("%")) {
                runCatching { URLDecoder.decode(rawParam, "UTF-8") }.getOrDefault(rawParam)
            } else {
                rawParam
            }
            val files = mutableListOf<OfferFileDescriptor>()
            if (action == "send_files2" && decodedParam.startsWith("{")) {
                val pObj = JSONObject(decodedParam)
                val list = pObj.optJSONArray("list")
                if (list != null) {
                    for (i in 0 until list.length()) {
                        val item = list.getJSONObject(i)
                        val name = item.optString("name", "file_$i")
                        val size = item.optLong("sze", item.optLong("size", 0L))
                        val uri = item.optString("uri", "")
                        val md5 = item.optString("md5", "")
                        files.add(OfferFileDescriptor(name, size, uri, md5))
                    }
                }
            }
            ParsedIq(action, from, decodedParam, files)
        } catch (_: Exception) {
            null
        }
    }
}

object FtpListParser {
    fun parsePasvResponse(line: String): Pair<String, Int>? {
        val start = line.indexOf('(')
        val end = line.indexOf(')', start + 1)
        if (start < 0 || end < 0) return null
        val nums = line.substring(start + 1, end).split(",").mapNotNull { it.trim().toIntOrNull() }
        if (nums.size != 6) return null
        val ip = "${nums[0]}.${nums[1]}.${nums[2]}.${nums[3]}"
        val port = (nums[4] shl 8) + nums[5]
        return ip to port
    }

    fun parseEpsvResponse(line: String): Int? {
        val start = line.indexOf('(')
        val end = line.indexOf(')', start + 1)
        if (start < 0 || end < 0) return null
        val inner = line.substring(start + 1, end).trim()
        if (inner.length < 4) return null
        val delim = inner.first()
        val parts = inner.split(delim).filter { it.isNotBlank() }
        return parts.lastOrNull()?.toIntOrNull()?.takeIf { it in 1..65535 }
    }

    fun parseListLine(line: String, parentPath: String): FtpRemoteEntry? {
        val trimmed = line.trim()
        if (trimmed.isEmpty() || trimmed.startsWith("total ")) return null

        // Unix format: drwxr-xr-x 1 owner group 4096 Jan 01 12:00 FolderName
        if (trimmed.first() in setOf('d', '-', 'l', 'b', 'c', 'p', 's')) {
            val isDir = trimmed.startsWith("d")
            val regex = Regex("""^([dlcbps-])([rwxstST-]{9})\s+\d+\s+\S+\s+\S+\s+(\d+)\s+\S+\s+\S+\s+\S+\s+(.+)$""")
            val match = regex.find(trimmed)
            if (match != null) {
                val size = match.groupValues[3].toLongOrNull() ?: 0L
                val name = match.groupValues[4].trim()
                if (name == "." || name == "..") return null
                val fullPath = joinPath(parentPath, name)
                return FtpRemoteEntry(name, fullPath, isDir, size, trimmed)
            }
        }

        // DOS/Windows format: 12-26-26  07:50AM       <DIR>          Downloads
        val dosRegex = Regex("""^\d{2}[-/]\d{2}[-/]\d{2,4}\s+\d{2}:\d{2}(?:AM|PM)?\s+(<DIR>|\d+)\s+(.+)$""", RegexOption.IGNORE_CASE)
        val dosMatch = dosRegex.find(trimmed)
        if (dosMatch != null) {
            val typeOrSize = dosMatch.groupValues[1]
            val isDir = typeOrSize.equals("<DIR>", ignoreCase = true)
            val size = if (isDir) 0L else (typeOrSize.toLongOrNull() ?: 0L)
            val name = dosMatch.groupValues[2].trim()
            if (name == "." || name == "..") return null
            return FtpRemoteEntry(name, joinPath(parentPath, name), isDir, size, trimmed)
        }

        // Fallback name-only (NLST)
        if (!trimmed.contains(" ") && trimmed != "." && trimmed != "..") {
            return FtpRemoteEntry(trimmed, joinPath(parentPath, trimmed), false, 0L, trimmed)
        }
        return null
    }

    private fun joinPath(parent: String, name: String): String {
        val cleanParent = parent.trimEnd('/')
        return if (cleanParent.isEmpty()) "/$name" else "$cleanParent/$name"
    }
}

class FtpBridgeClient(
    private val socketConnector: (String, Int) -> Socket = { host, port ->
        Socket().apply {
            tcpNoDelay = true
            receiveBufferSize = 512 * 1024
            sendBufferSize = 512 * 1024
            connect(InetSocketAddress(host, port), 8_000)
        }
    }
) {
    private var controlSocket: Socket? = null
    private var reader: BufferedReader? = null
    private var writer: PrintWriter? = null
    private var currentHost: String = ""

    suspend fun connect(
        host: String,
        port: Int = 2121,
        user: String = "anonymous",
        pass: String = ""
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            disconnect()
            val sock = socketConnector(host, port).apply {
                soTimeout = 10_000
            }
            controlSocket = sock
            currentHost = host
            reader = BufferedReader(InputStreamReader(sock.getInputStream(), Charsets.UTF_8))
            writer = PrintWriter(OutputStreamWriter(sock.getOutputStream(), Charsets.UTF_8), true)

            val welcome = readResponse()
            if (!welcome.startsWith("2")) throw IllegalStateException("FTP Error: $welcome")

            sendCmd("USER $user")
            val userResp = readResponse()
            if (userResp.startsWith("3")) {
                sendCmd("PASS $pass")
                val passResp = readResponse()
                if (!passResp.startsWith("2")) throw IllegalStateException("Auth failed: $passResp")
            } else if (!userResp.startsWith("2")) {
                throw IllegalStateException("USER failed: $userResp")
            }

            runCatching {
                sendCmd("OPTS UTF8 ON")
                readResponse()
            }
            runCatching {
                sendCmd("TYPE I")
                readResponse()
            }
            val pwd = runCatching {
                sendCmd("PWD")
                val pwdResp = readResponse()
                if (pwdResp.contains("\"")) pwdResp.substringAfter("\"").substringBefore("\"") else "/"
            }.getOrDefault("/").ifBlank { "/" }
            pwd
        }
    }

    suspend fun listDirectory(path: String): Result<List<FtpRemoteEntry>> = withContext(Dispatchers.IO) {
        runCatching {
            if (path.isNotBlank() && path != ".") {
                sendCmd("CWD $path")
                val cwdResp = readResponse()
                if (!cwdResp.startsWith("2") && path != "/") {
                    throw IllegalStateException("CWD failed: $cwdResp")
                }
            }

            val dataSocket = openPassiveSocket()
            sendCmd("LIST")
            var listResp = readResponse()
            if (!listResp.startsWith("1")) {
                runCatching { dataSocket.close() }
                // Fallback to NLST for minimal FTP servers
                val nlstSock = openPassiveSocket()
                sendCmd("NLST")
                listResp = readResponse()
                if (!listResp.startsWith("1")) {
                    runCatching { nlstSock.close() }
                    throw IllegalStateException("LIST/NLST failed: $listResp")
                }
                val nlstLines = nlstSock.getInputStream().bufferedReader(Charsets.UTF_8).readLines()
                runCatching { nlstSock.close() }
                readResponse()
                return@runCatching nlstLines.mapNotNull { FtpListParser.parseListLine(it, path) }
            }
            val lines = dataSocket.getInputStream().bufferedReader(Charsets.UTF_8).readLines()
            runCatching { dataSocket.close() }
            readResponse() // 226 Transfer complete
            lines.mapNotNull { FtpListParser.parseListLine(it, path) }
        }
    }

    suspend fun downloadFile(
        remotePath: String,
        localFile: File,
        expectedSize: Long,
        onProgress: (Long, Double) -> Unit = { _, _ -> }
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val dataSocket = openPassiveSocket()
            sendCmd("RETR $remotePath")
            val resp = readResponse()
            if (!resp.startsWith("1")) {
                runCatching { dataSocket.close() }
                localFile.delete()
                throw IllegalStateException("RETR failed: $resp")
            }
            val startMs = System.currentTimeMillis()
            var total = 0L
            dataSocket.getInputStream().use { inp ->
                FileOutputStream(localFile).use { out ->
                    val buf = ByteArray(256 * 1024)
                    while (true) {
                        val n = inp.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        total += n
                        val sec = ((System.currentTimeMillis() - startMs) / 1000.0).coerceAtLeast(0.05)
                        onProgress(total, (total / 1_048_576.0) / sec)
                    }
                }
            }
            runCatching { dataSocket.close() }
            readResponse()
            localFile
        }
    }

    suspend fun uploadFile(
        remoteFileName: String,
        inputStream: InputStream,
        onProgress: (Long, Double) -> Unit = { _, _ -> }
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val dataSocket = openPassiveSocket()
            sendCmd("STOR $remoteFileName")
            val resp = readResponse()
            if (!resp.startsWith("1")) {
                runCatching { dataSocket.close() }
                throw IllegalStateException("STOR failed: $resp")
            }
            val startMs = System.currentTimeMillis()
            var total = 0L
            dataSocket.getOutputStream().use { out ->
                inputStream.use { inp ->
                    val buf = ByteArray(256 * 1024)
                    while (true) {
                        val n = inp.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        total += n
                        val sec = ((System.currentTimeMillis() - startMs) / 1000.0).coerceAtLeast(0.05)
                        onProgress(total, (total / 1_048_576.0) / sec)
                    }
                    out.flush()
                }
            }
            runCatching { dataSocket.close() }
            readResponse()
            Unit
        }
    }

    private fun openPassiveSocket(): Socket {
        sendCmd("PASV")
        val pasv = readResponse()
        if (pasv.startsWith("2")) {
            val parsed = FtpListParser.parsePasvResponse(pasv)
            if (parsed != null) {
                val hostToUse = if (parsed.first == "0.0.0.0" || parsed.first.startsWith("127.")) currentHost else parsed.first
                return try {
                    socketConnector(hostToUse, parsed.second).apply { soTimeout = 15_000 }
                } catch (e: Exception) {
                    if (hostToUse != currentHost) {
                        socketConnector(currentHost, parsed.second).apply { soTimeout = 15_000 }
                    } else {
                        throw e
                    }
                }
            }
        }

        // EPSV fallback (RFC 2428)
        sendCmd("EPSV")
        val epsv = readResponse()
        val epsvPort = FtpListParser.parseEpsvResponse(epsv)
            ?: throw IllegalStateException("PASV/EPSV failed: $pasv / $epsv")
        return socketConnector(currentHost, epsvPort).apply { soTimeout = 15_000 }
    }

    private fun sendCmd(cmd: String) {
        writer?.print("$cmd\r\n")
        writer?.flush()
    }

    private fun readResponse(): String {
        val r = reader ?: throw IllegalStateException("Not connected")
        val first = r.readLine() ?: throw IllegalStateException("FTP connection closed")
        if (first.length >= 4 && first[3] == '-') {
            val code = first.substring(0, 3)
            var last = first
            while (true) {
                val line = r.readLine() ?: break
                last = line
                if (line.startsWith("$code ")) break
            }
            return last
        }
        return first
    }

    fun disconnect() {
        runCatching { sendCmd("QUIT") }
        runCatching { controlSocket?.close() }
        controlSocket = null
        reader = null
        writer = null
    }
}

class FtpBridgeServer(
    private val rootDirProvider: () -> File,
    private val sharedFilesProvider: () -> List<ShareableFile>,
    private val streamOpener: (ShareableFile) -> InputStream?,
    private val ipProvider: () -> String
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var serverSocket: ServerSocket? = null
    private var job: Job? = null

    private val _running = MutableStateFlow(false)
    val running: StateFlow<Boolean> = _running.asStateFlow()

    private val _ftpUrl = MutableStateFlow("")
    val ftpUrl: StateFlow<String> = _ftpUrl.asStateFlow()

    var actualPort: Int = 2121
        private set

    fun start(port: Int = 2121) {
        if (_running.value) return
        job = scope.launch {
            try {
                val srv = ServerSocket().apply {
                    reuseAddress = true
                    bind(InetSocketAddress(port))
                }
                serverSocket = srv
                actualPort = srv.localPort
                val ip = ipProvider().takeIf { it != "0.0.0.0" } ?: "192.168.43.1"
                _ftpUrl.value = "ftp://$ip:$actualPort"
                _running.value = true
                while (isActive && !srv.isClosed) {
                    val sock = runCatching { srv.accept() }.getOrNull() ?: break
                    launch { handleFtpClient(sock) }
                }
            } catch (_: Exception) {
                _running.value = false
            }
        }
    }

    fun stop() {
        runCatching { serverSocket?.close() }
        serverSocket = null
        job?.cancel()
        _running.value = false
        _ftpUrl.value = ""
    }

    private fun handleFtpClient(socket: Socket) {
        var passiveServer: ServerSocket? = null
        var currentDir = rootDirProvider()
        try {
            val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8))
            val writer = PrintWriter(OutputStreamWriter(socket.getOutputStream(), Charsets.UTF_8), true)
            fun reply(msg: String) {
                writer.print("$msg\r\n")
                writer.flush()
            }
            reply("220 Jaafardrop FTP Bridge Ready")

            while (true) {
                val line = reader.readLine() ?: break
                val cmd = line.substringBefore(" ").uppercase()
                val arg = line.substringAfter(" ", "").trim()

                when (cmd) {
                    "USER" -> reply("331 Anonymous ok, send anything")
                    "PASS" -> reply("230 Login successful")
                    "SYST" -> reply("215 UNIX Type: L8")
                    "FEAT" -> {
                        writer.print("211-Features:\r\n UTF8\r\n SIZE\r\n PASV\r\n211 End\r\n")
                        writer.flush()
                    }
                    "OPTS" -> reply("200 UTF8 set to on")
                    "TYPE" -> reply("200 Type set to $arg")
                    "PWD", "XPWD" -> reply("257 \"/\" is current directory")
                    "CWD" -> {
                        val target = if (arg == "/" || arg.isBlank()) rootDirProvider() else File(rootDirProvider(), arg.trimStart('/'))
                        if (target.exists() && target.isDirectory) {
                            currentDir = target
                            reply("250 Directory changed")
                        } else {
                            reply("550 Directory not found")
                        }
                    }
                    "CDUP" -> {
                        currentDir = rootDirProvider()
                        reply("250 Directory changed")
                    }
                    "PASV" -> {
                        runCatching { passiveServer?.close() }
                        val ps = ServerSocket(0)
                        passiveServer = ps
                        val ip = ipProvider().takeIf { addr -> addr.count { ch -> ch == '.' } == 3 && addr != "0.0.0.0" } ?: "127.0.0.1"
                        val p1 = ps.localPort shr 8
                        val p2 = ps.localPort and 0xFF
                        val ipComma = ip.replace('.', ',')
                        reply("227 Entering Passive Mode ($ipComma,$p1,$p2)")
                    }
                    "LIST", "NLST" -> {
                        val ps = passiveServer
                        if (ps == null) {
                            reply("425 Use PASV first")
                            continue
                        }
                        reply("150 Opening data connection")
                        val dataSock = ps.accept()
                        dataSock.use { ds ->
                            val out = PrintWriter(OutputStreamWriter(ds.getOutputStream(), Charsets.UTF_8), true)
                            val shared = sharedFilesProvider()
                            shared.forEach { f ->
                                out.print("-rw-r--r-- 1 owner group ${f.sizeBytes} Jan 01 12:00 ${f.name}\r\n")
                            }
                            currentDir.listFiles()?.forEach { f ->
                                val perms = if (f.isDirectory) "drwxr-xr-x" else "-rw-r--r--"
                                val sz = if (f.isDirectory) 4096L else f.length()
                                out.print("$perms 1 owner group $sz Jan 01 12:00 ${f.name}\r\n")
                            }
                            out.flush()
                        }
                        ps.close()
                        passiveServer = null
                        reply("226 Transfer complete")
                    }
                    "RETR" -> {
                        val ps = passiveServer
                        if (ps == null) {
                            reply("425 Use PASV first")
                            continue
                        }
                        val cleanName = arg.substringAfterLast('/')
                        val sharedMatch = sharedFilesProvider().firstOrNull { it.name == cleanName }
                        val diskFile = File(currentDir, cleanName)
                        val stream = sharedMatch?.let { streamOpener(it) }
                            ?: if (diskFile.exists() && diskFile.isFile) FileInputStream(diskFile) else null
                        if (stream == null) {
                            reply("550 File not found")
                            continue
                        }
                        reply("150 Opening binary data connection")
                        val dataSock = ps.accept()
                        dataSock.use { ds ->
                            stream.use { inp -> inp.copyTo(ds.getOutputStream(), 256 * 1024) }
                        }
                        ps.close()
                        passiveServer = null
                        reply("226 Transfer complete")
                    }
                    "STOR" -> {
                        val ps = passiveServer
                        if (ps == null) {
                            reply("425 Use PASV first")
                            continue
                        }
                        val cleanName = arg.substringAfterLast('/').ifBlank { "ftp_upload_${System.currentTimeMillis()}" }
                        val outFile = File(rootDirProvider(), cleanName)
                        reply("150 Ready to receive $cleanName")
                        val dataSock = ps.accept()
                        dataSock.use { ds ->
                            FileOutputStream(outFile).use { fos ->
                                ds.getInputStream().copyTo(fos, 256 * 1024)
                            }
                        }
                        ps.close()
                        passiveServer = null
                        reply("226 File received")
                    }
                    "QUIT" -> {
                        reply("221 Goodbye")
                        break
                    }
                    else -> reply("502 Command not implemented")
                }
            }
        } catch (_: Exception) {
        } finally {
            runCatching { passiveServer?.close() }
            runCatching { socket.close() }
        }
    }
}

class ShareMeBridge(
    private val context: Context,
    private val wifiManager: WifiDirect5GhzManager,
    private val fileRepo: FileCatalogRepository,
    private val sharedFilesProvider: () -> List<ShareableFile> = { emptyList() }
) {
    companion object {
        const val SHAREME_CONTROL_PORT = 8181
        const val SHAREME_BLE_UUID = "0000fcc0-0000-1000-8000-00805f9b34fb"
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val ftpClient = FtpBridgeClient { host, port ->
        wifiManager.createSocketConnectedTo(host, port)
    }

    val ftpServer = FtpBridgeServer(
        rootDirProvider = { fileRepo.getOutputDirectory("ShareMe") },
        sharedFilesProvider = { sharedFilesProvider() },
        streamOpener = { fileRepo.openInputStream(it) },
        ipProvider = { NetworkTelemetryMonitor.resolveBestLocalIp() }
    )

    private val _directLog = MutableStateFlow<List<String>>(emptyList())
    val directLog: StateFlow<List<String>> = _directLog.asStateFlow()

    private val _directReceiving = MutableStateFlow(false)
    val directReceiving: StateFlow<Boolean> = _directReceiving.asStateFlow()

    private val _blePeers = MutableStateFlow<List<PeerDevice>>(emptyList())
    val blePeers: StateFlow<List<PeerDevice>> = _blePeers.asStateFlow()

    private var directServerSocket: ServerSocket? = null
    private var directServerJob: Job? = null
    private var bleCallback: ScanCallback? = null

    private fun log(msg: String) {
        _directLog.value = (listOf(msg) + _directLog.value).take(25)
    }

    fun startDirect8181Receiver(myDeviceName: String) {
        if (_directReceiving.value) return
        directServerJob = scope.launch {
            try {
                val srv = ServerSocket().apply {
                    reuseAddress = true
                    bind(InetSocketAddress(SHAREME_CONTROL_PORT))
                }
                directServerSocket = srv
                _directReceiving.value = true
                log("ShareMe :8181 receiver listening (Experimental)")
                while (isActive && !srv.isClosed) {
                    val sock = runCatching { srv.accept() }.getOrNull() ?: break
                    launch { handleDirect8181Client(sock, myDeviceName) }
                }
            } catch (e: Exception) {
                log("ShareMe :8181 failed: ${e.message}")
            } finally {
                _directReceiving.value = false
            }
        }
    }

    fun stopDirect8181Receiver() {
        runCatching { directServerSocket?.close() }
        directServerSocket = null
        directServerJob?.cancel()
        _directReceiving.value = false
    }

    private fun handleDirect8181Client(socket: Socket, myDeviceName: String) {
        try {
            val remoteIp = socket.inetAddress.hostAddress ?: "192.168.49.1"
            val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8))
            val writer = PrintWriter(OutputStreamWriter(socket.getOutputStream(), Charsets.UTF_8), true)
            while (true) {
                val line = reader.readLine() ?: break
                val parsed = ShareMeProtocolCodec.parseIqMessage(line) ?: continue
                when (parsed.action) {
                    "send_pk" -> {
                        log("ShareMe handshake from ${parsed.from}")
                        writer.println(ShareMeProtocolCodec.buildSendPkAckMessage(myDeviceName))
                    }
                    "send_files2" -> {
                        log("ShareMe incoming offer: ${parsed.files.size} file(s)")
                        writer.println(
                            JSONObject().put(
                                "iq",
                                JSONObject().put("type", "result").put("action", "ReceptionStatus").put("status", "Accept")
                            ).toString()
                        )
                        val outDir = fileRepo.getOutputDirectory("ShareMe")
                        parsed.files.forEach { desc ->
                            val targetUrl = when {
                                desc.uriPath.startsWith("http") -> desc.uriPath
                                desc.uriPath.startsWith(":") -> "http://$remoteIp${desc.uriPath}"
                                else -> "http://$remoteIp:22222/${desc.uriPath.trimStart('/')}"
                            }
                            val outFile = fileRepo.createUniqueTargetFile(outDir, desc.name)
                            runCatching {
                                wifiManager.openUrlConnection(targetUrl).getInputStream().use { inp ->
                                    FileOutputStream(outFile).use { fos -> inp.copyTo(fos, 256 * 1024) }
                                }
                                log("Saved ShareMe file: ${outFile.name}")
                            }.onFailure {
                                log("Failed pulling ${desc.name}: ${it.message}")
                            }
                        }
                        writer.println(
                            JSONObject().put(
                                "iq",
                                JSONObject().put("type", "set").put("action", "DownloadFinished")
                            ).toString()
                        )
                    }
                }
            }
        } catch (e: Exception) {
            log("ShareMe session ended: ${e.message}")
        } finally {
            runCatching { socket.close() }
        }
    }

    suspend fun sendViaDirect8181(
        targetIp: String,
        port: Int = SHAREME_CONTROL_PORT,
        files: List<ShareableFile>,
        myDeviceName: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            if (files.isEmpty()) error("No files selected")
            val httpSrv = ServerSocket(0)
            val httpPort = httpSrv.localPort
            val httpJob = launch {
                while (isActive && !httpSrv.isClosed) {
                    val c = runCatching { httpSrv.accept() }.getOrNull() ?: break
                    launch {
                        c.use { sock ->
                            val r = BufferedReader(InputStreamReader(sock.getInputStream()))
                            val req = r.readLine() ?: return@launch
                            val path = req.split(" ").getOrNull(1)?.trimStart('/') ?: "0"
                            val idx = path.substringBefore("/").toIntOrNull() ?: 0
                            val f = files.getOrNull(idx) ?: return@launch
                            val out = BufferedOutputStream(sock.getOutputStream(), 256 * 1024)
                            val hdr = "HTTP/1.1 200 OK\r\nContent-Length: ${f.sizeBytes}\r\nContent-Type: application/octet-stream\r\nConnection: close\r\n\r\n"
                            out.write(hdr.toByteArray())
                            fileRepo.openInputStream(f)?.use { it.copyTo(out, 256 * 1024) }
                            out.flush()
                        }
                    }
                }
            }

            try {
                log("Connecting to ShareMe $targetIp:$port...")
                val sock = wifiManager.createSocketConnectedTo(targetIp, port)
                sock.use { s ->
                    val writer = PrintWriter(OutputStreamWriter(s.getOutputStream(), Charsets.UTF_8), true)
                    val reader = BufferedReader(InputStreamReader(s.getInputStream(), Charsets.UTF_8))

                    writer.println(ShareMeProtocolCodec.buildSendPkMessage(myDeviceName))
                    val ack = reader.readLine()
                    log("ShareMe PK response: ${ack ?: "timeout"}")

                    val descriptors = files.mapIndexed { idx, f ->
                        val md5 = computeMd5Quick(f)
                        ShareMeProtocolCodec.OfferFileDescriptor(
                            name = f.name,
                            sizeBytes = f.sizeBytes,
                            uriPath = ":$httpPort/$idx/${URLEncoder.encode(f.name, "UTF-8")}",
                            md5 = md5
                        )
                    }
                    writer.println(ShareMeProtocolCodec.buildSendFiles2Message(myDeviceName, descriptors))
                    val offerResp = reader.readLine()
                    log("ShareMe response: ${offerResp ?: "no response"}")
                    // Wait briefly for HTTP downloads to finish
                    var waitLoops = 0
                    while (waitLoops < 40) {
                        val next = runCatching {
                            s.soTimeout = 1500
                            reader.readLine()
                        }.getOrNull() ?: break
                        log("ShareMe: $next")
                        if (next.contains("DownloadFinished", ignoreCase = true)) break
                        waitLoops++
                    }
                }
                "Sent ShareMe offer to $targetIp"
            } finally {
                runCatching { httpSrv.close() }
                httpJob.cancel()
            }
        }
    }

    private fun computeMd5Quick(f: ShareableFile): String {
        if (f.sizeBytes > 64L * 1024 * 1024) return "00000000000000000000000000000000"
        return runCatching {
            val md = MessageDigest.getInstance("MD5")
            fileRepo.openInputStream(f)?.use { inp ->
                val buf = ByteArray(64 * 1024)
                while (true) {
                    val n = inp.read(buf)
                    if (n < 0) break
                    md.update(buf, 0, n)
                }
            }
            md.digest().joinToString("") { "%02x".format(it) }
        }.getOrDefault("00000000000000000000000000000000")
    }

    @SuppressLint("MissingPermission")
    fun startBleDiscovery() {
        stopBleDiscovery()
        runCatching {
            val bm = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
            val adapter: BluetoothAdapter? = bm?.adapter
            val scanner = adapter?.bluetoothLeScanner ?: return
            val filter = ScanFilter.Builder()
                .setServiceUuid(ParcelUuid.fromString(SHAREME_BLE_UUID))
                .build()
            val settings = ScanSettings.Builder()
                .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
                .setLegacy(false)
                .build()
            val cb = object : ScanCallback() {
                override fun onScanResult(callbackType: Int, result: ScanResult) {
                    val devName = result.device?.name ?: result.scanRecord?.deviceName ?: "ShareMe Device"
                    val mac = result.device?.address ?: return
                    val serviceAscii = result.scanRecord?.serviceData?.values
                        ?.mapNotNull { runCatching { String(it, Charsets.UTF_8) }.getOrNull() }
                        ?.firstOrNull { it.contains("AndroidShare_") }
                    val hintText = serviceAscii ?: "افتح ShareMe ← استلام وامسح رمز QR"
                    val peer = PeerDevice(
                        id = "ble_shareme_$mac",
                        name = devName,
                        model = "ShareMe BLE (${result.rssi} dBm)",
                        source = TransferMode.SHAREME,
                        bandLabel = "ShareMe BLE",
                        extraHint = hintText
                    )
                    _blePeers.value = (_blePeers.value.filterNot { it.id == peer.id } + peer)
                }
            }
            bleCallback = cb
            scanner.startScan(listOf(filter), settings, cb)
        }
    }

    @SuppressLint("MissingPermission")
    fun stopBleDiscovery() {
        runCatching {
            val bm = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
            bm?.adapter?.bluetoothLeScanner?.let { scanner ->
                bleCallback?.let { scanner.stopScan(it) }
            }
        }
        bleCallback = null
    }
}
