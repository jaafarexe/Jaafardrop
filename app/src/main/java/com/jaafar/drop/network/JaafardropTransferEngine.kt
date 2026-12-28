package com.jaafar.drop.network

import android.content.Context
import android.media.MediaScannerConnection
import com.jaafar.drop.data.FileCatalogRepository
import com.jaafar.drop.model.ActiveTransferState
import com.jaafar.drop.model.ShareableFile
import com.jaafar.drop.model.TransferDirection
import com.jaafar.drop.model.TransferHistoryEntry
import com.jaafar.drop.model.TransferMode
import com.jaafar.drop.model.TransferStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.BufferedReader
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.io.PrintWriter
import java.io.RandomAccessFile
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.util.Collections
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import java.util.zip.CRC32

interface TransferFileBridge {
    fun openInputStream(file: ShareableFile): InputStream?
    fun resolveUniqueOutputFile(fileName: String): File
    fun onFileSaved(file: File, mimeType: String) {}
}

class AndroidTransferFileBridge(
    private val context: Context,
    private val repo: FileCatalogRepository
) : TransferFileBridge {
    override fun openInputStream(file: ShareableFile): InputStream? = repo.openInputStream(file)

    override fun resolveUniqueOutputFile(fileName: String): File {
        val dir = repo.getOutputDirectory()
        return repo.createUniqueTargetFile(dir, fileName)
    }

    override fun onFileSaved(file: File, mimeType: String) {
        runCatching {
            MediaScannerConnection.scanFile(context, arrayOf(file.absolutePath), arrayOf(mimeType), null)
        }
    }
}

class JaafardropTransferEngine(
    private val context: Context?,
    private val fileBridge: TransferFileBridge,
    private val socketConnector: (String, Int) -> Socket = { host, port ->
        Socket().apply {
            tcpNoDelay = true
            sendBufferSize = 1024 * 1024
            receiveBufferSize = 1024 * 1024
            connect(InetSocketAddress(host, port), 10_000)
        }
    },
    private val onHistoryRecorded: suspend (TransferHistoryEntry) -> Unit = {},
    private val onEachFileReceived: (File, String, String, String) -> Unit = { _, _, _, _ -> }
) {
    companion object {
        const val DEFAULT_CONTROL_PORT = 47777
        const val DEFAULT_DATA_PORT = 47778
        private const val MAGIC = 0x4A445250 // "JDRP"
        private const val CHUNK_SIZE = 512 * 1024 // 512 KB per frame across parallel lanes
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _transferState = MutableStateFlow(ActiveTransferState())
    val transferState: StateFlow<ActiveTransferState> = _transferState.asStateFlow()

    private val _serverListening = MutableStateFlow(false)
    val serverListening: StateFlow<Boolean> = _serverListening.asStateFlow()

    private var controlServerSocket: ServerSocket? = null
    private var dataServerSocket: ServerSocket? = null
    private var serverJob: Job? = null
    private var activeTransferJob: Job? = null
    private val cancelRequested = AtomicBoolean(false)
    private val activeControlSockets = Collections.synchronizedSet(mutableSetOf<Socket>())
    private val activeDataSockets = Collections.synchronizedSet(mutableSetOf<Socket>())

    var actualControlPort: Int = DEFAULT_CONTROL_PORT
        private set
    var actualDataPort: Int = DEFAULT_DATA_PORT
        private set

    private data class IncomingFileTarget(
        val index: Int,
        val name: String,
        val expectedSize: Long,
        val mime: String,
        val partFile: File,
        val finalFile: File,
        val raf: RandomAccessFile,
        val channel: FileChannel,
        val receivedBytes: AtomicLong = AtomicLong(0L)
    )

    private data class IncomingSession(
        val sessionId: String,
        val senderName: String,
        val band: String,
        val streams: Int,
        val targets: Map<Int, IncomingFileTarget>,
        val totalBytes: Long,
        val transferredBytes: AtomicLong = AtomicLong(0L),
        val startTimeMs: Long = System.currentTimeMillis()
    )

    private val activeSessions = ConcurrentHashMap<String, IncomingSession>()

    fun startReceiverServers(
        myDeviceName: String,
        controlPort: Int = DEFAULT_CONTROL_PORT,
        dataPort: Int = DEFAULT_DATA_PORT,
        currentBandProvider: () -> String = { "5 GHz" }
    ) {
        if (_serverListening.value) return
        serverJob = scope.launch {
            try {
                val ctrlSrv = ServerSocket().apply {
                    reuseAddress = true
                    bind(InetSocketAddress(controlPort))
                }
                val dataSrv = ServerSocket().apply {
                    reuseAddress = true
                    bind(InetSocketAddress(dataPort))
                }
                controlServerSocket = ctrlSrv
                dataServerSocket = dataSrv
                actualControlPort = ctrlSrv.localPort
                actualDataPort = dataSrv.localPort
                _serverListening.value = true

                // Accept parallel data lane connections
                launch {
                    while (isActive && !dataSrv.isClosed) {
                        val sock = runCatching { dataSrv.accept() }.getOrNull() ?: break
                        launch { handleIncomingDataLane(sock) }
                    }
                }

                // Accept control connections
                while (isActive && !ctrlSrv.isClosed) {
                    val sock = runCatching { ctrlSrv.accept() }.getOrNull() ?: break
                    launch { handleIncomingControl(sock, myDeviceName, currentBandProvider) }
                }
            } catch (_: Exception) {
            } finally {
                _serverListening.value = false
            }
        }
    }

    fun stopReceiverServers() {
        runCatching { controlServerSocket?.close() }
        runCatching { dataServerSocket?.close() }
        controlServerSocket = null
        dataServerSocket = null
        serverJob?.cancel()
        serverJob = null
        _serverListening.value = false
        activeSessions.values.forEach { cleanupSessionOnError(it) }
        activeSessions.clear()
    }

    private suspend fun handleIncomingControl(
        socket: Socket,
        myDeviceName: String,
        currentBandProvider: () -> String
    ) {
        var session: IncomingSession? = null
        var meterJob: Job? = null
        activeControlSockets.add(socket)
        try {
            socket.tcpNoDelay = true
            val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8))
            val writer = PrintWriter(OutputStreamWriter(socket.getOutputStream(), Charsets.UTF_8), true)

            while (true) {
                val line = reader.readLine() ?: break
                val msg = JSONObject(line)
                when (msg.optString("type")) {
                    "PING" -> {
                        writer.println(
                            JSONObject().apply {
                                put("type", "PONG")
                                put("deviceName", myDeviceName)
                                put("band", currentBandProvider())
                            }.toString()
                        )
                    }
                    "OFFER" -> {
                        cancelRequested.set(false)
                        val sessionId = msg.optString("sessionId", UUID.randomUUID().toString())
                        val sender = msg.optString("sender", "Peer")
                        val band = msg.optString("band", currentBandProvider())
                        val streams = msg.optInt("streams", 4).coerceIn(1, 8)
                        val arr = msg.optJSONArray("files") ?: JSONArray()
                        val targets = mutableMapOf<Int, IncomingFileTarget>()
                        var totalBytes = 0L

                        for (i in 0 until arr.length()) {
                            val fObj = arr.getJSONObject(i)
                            val idx = fObj.optInt("index", i)
                            val name = fObj.optString("name", "file_$idx")
                            val size = fObj.optLong("size", 0L).coerceAtLeast(0L)
                            val mime = fObj.optString("mime", "application/octet-stream")
                            val finalFile = fileBridge.resolveUniqueOutputFile(name)
                            val partFile = File(finalFile.parentFile, ".${finalFile.name}.part")
                            val raf = RandomAccessFile(partFile, "rw")
                            if (size > 0L) raf.setLength(size)
                            val target = IncomingFileTarget(
                                index = idx,
                                name = finalFile.name,
                                expectedSize = size,
                                mime = mime,
                                partFile = partFile,
                                finalFile = finalFile,
                                raf = raf,
                                channel = raf.channel
                            )
                            targets[idx] = target
                            totalBytes += size
                        }

                        val newSession = IncomingSession(
                            sessionId = sessionId,
                            senderName = sender,
                            band = band,
                            streams = streams,
                            targets = targets,
                            totalBytes = totalBytes
                        )
                        session = newSession
                        activeSessions[sessionId] = newSession

                        context?.let {
                            TransferForegroundService.startOrUpdate(
                                it,
                                "Receiving from $sender",
                                "${targets.size} file(s) • $band"
                            )
                        }

                        meterJob = scope.launch {
                            var lastBytes = 0L
                            var lastTs = System.currentTimeMillis()
                            var peak = 0.0
                            val samples = mutableListOf<Float>()
                            while (isActive && activeSessions.containsKey(sessionId) && !cancelRequested.get()) {
                                delay(250)
                                val now = System.currentTimeMillis()
                                val dt = (now - lastTs).coerceAtLeast(1L)
                                val cur = newSession.transferredBytes.get()
                                val delta = (cur - lastBytes).coerceAtLeast(0L)
                                val speedMBps = (delta / 1_048_576.0) / (dt / 1000.0)
                                if (speedMBps > peak) peak = speedMBps
                                samples.add(speedMBps.toFloat())
                                if (samples.size > 36) samples.removeAt(0)

                                val currentFile = newSession.targets.values
                                    .firstOrNull { it.receivedBytes.get() < it.expectedSize }?.name
                                    ?: newSession.targets.values.lastOrNull()?.name.orEmpty()
                                val doneFiles = newSession.targets.values
                                    .count { it.receivedBytes.get() >= it.expectedSize }

                                if (!cancelRequested.get()) {
                                    _transferState.value = ActiveTransferState(
                                        status = TransferStatus.TRANSFERRING,
                                        direction = TransferDirection.RECEIVING,
                                        mode = TransferMode.JAAFARDROP,
                                        peerName = sender,
                                        currentFileName = currentFile,
                                        completedFiles = doneFiles,
                                        totalFiles = newSession.targets.size,
                                        bytesTransferred = cur,
                                        totalBytes = newSession.totalBytes,
                                        currentSpeedMbps = speedMBps,
                                        peakSpeedMbps = peak,
                                        activeStreams = streams,
                                        speedSamples = samples.toList(),
                                        statusMessage = "Receiving via $band ($streams streams)"
                                    )
                                }

                                val pct = if (newSession.totalBytes > 0) {
                                    ((cur * 100) / newSession.totalBytes).toInt().coerceIn(0, 100)
                                } else 100
                                context?.let {
                                    TransferForegroundService.startOrUpdate(
                                        it,
                                        "Receiving: $currentFile",
                                        String.format("%.1f MB/s • %d%%", speedMBps, pct),
                                        pct
                                    )
                                }
                                lastBytes = cur
                                lastTs = now
                            }
                        }

                        writer.println(
                            JSONObject().apply {
                                put("type", "ACCEPT")
                                put("sessionId", sessionId)
                                put("dataPort", actualDataPort)
                                put("receiver", myDeviceName)
                            }.toString()
                        )
                    }
                    "COMPLETE" -> {
                        val s = session
                        meterJob?.cancel()
                        if (s != null) {
                            var allOk = true
                            var firstSavedPath: String? = null
                            val savedList = mutableListOf<IncomingFileTarget>()
                            s.targets.values.sortedBy { it.index }.forEach { t ->
                                runCatching { t.channel.force(true) }
                                runCatching { t.channel.close() }
                                runCatching { t.raf.close() }
                                if (t.partFile.length() == t.expectedSize || t.expectedSize == 0L) {
                                    if (t.finalFile.exists()) t.finalFile.delete()
                                    t.partFile.renameTo(t.finalFile)
                                    if (firstSavedPath == null) firstSavedPath = t.finalFile.absolutePath
                                    fileBridge.onFileSaved(t.finalFile, t.mime)
                                    savedList.add(t)
                                } else {
                                    allOk = false
                                }
                            }
                            activeSessions.remove(s.sessionId)
                            val elapsedSec = ((System.currentTimeMillis() - s.startTimeMs) / 1000.0).coerceAtLeast(0.05)
                            val avgMBps = (s.totalBytes / 1_048_576.0) / elapsedSec
                            val peak = maxOf(_transferState.value.peakSpeedMbps, avgMBps)

                            _transferState.update { prev ->
                                prev.copy(
                                    status = if (allOk) TransferStatus.COMPLETED else TransferStatus.FAILED,
                                    completedFiles = s.targets.size,
                                    bytesTransferred = s.totalBytes,
                                    currentSpeedMbps = avgMBps,
                                    peakSpeedMbps = peak,
                                    statusMessage = if (allOk) "Saved ${s.targets.size} file(s)" else "Size mismatch",
                                    errorMessage = if (allOk) null else "Some chunks were incomplete"
                                )
                            }

                            savedList.forEach { t ->
                                onEachFileReceived(t.finalFile, t.mime, s.senderName, s.band)
                            }

                            onHistoryRecorded(
                                TransferHistoryEntry(
                                    id = s.sessionId,
                                    timestampMillis = System.currentTimeMillis(),
                                    fileName = s.targets.values.firstOrNull()?.name ?: "Files",
                                    fileCount = s.targets.size,
                                    totalBytes = s.totalBytes,
                                    averageSpeedMBps = avgMBps,
                                    peakSpeedMBps = peak,
                                    direction = TransferDirection.RECEIVING,
                                    mode = TransferMode.JAAFARDROP,
                                    peerName = s.senderName,
                                    bandUsed = s.band,
                                    savedPath = firstSavedPath,
                                    success = allOk
                                )
                            )

                            writer.println(
                                JSONObject().apply {
                                    put("type", "CONFIRMED")
                                    put("sessionId", s.sessionId)
                                    put("ok", allOk)
                                }.toString()
                            )
                            context?.let { TransferForegroundService.stop(it) }
                        }
                        break
                    }
                    "CANCEL" -> {
                        meterJob?.cancel()
                        session?.let {
                            activeSessions.remove(it.sessionId)
                            cleanupSessionOnError(it)
                        }
                        _transferState.update {
                            it.copy(status = TransferStatus.CANCELLED, statusMessage = "Cancelled by sender", errorMessage = null)
                        }
                        context?.let { TransferForegroundService.stop(it) }
                        break
                    }
                }
            }
        } catch (_: Exception) {
            meterJob?.cancel()
            session?.let {
                if (activeSessions.remove(it.sessionId) != null) {
                    cleanupSessionOnError(it)
                    if (!cancelRequested.get() && _transferState.value.status != TransferStatus.CANCELLED) {
                        _transferState.update { st ->
                            st.copy(status = TransferStatus.FAILED, errorMessage = "Connection interrupted")
                        }
                    }
                    context?.let { ctx -> TransferForegroundService.stop(ctx) }
                }
            }
        } finally {
            activeControlSockets.remove(socket)
            runCatching { socket.close() }
        }
    }

    private suspend fun handleIncomingDataLane(socket: Socket) {
        activeDataSockets.add(socket)
        try {
            socket.tcpNoDelay = true
            socket.receiveBufferSize = 1024 * 1024
            val input = DataInputStream(BufferedInputStream(socket.getInputStream(), 512 * 1024))
            val output = DataOutputStream(socket.getOutputStream())

            val magic = input.readInt()
            if (magic != MAGIC) return
            val sidLen = input.readUnsignedShort()
            val sidBytes = ByteArray(sidLen)
            input.readFully(sidBytes)
            val sessionId = String(sidBytes, Charsets.UTF_8)
            val session = activeSessions[sessionId] ?: return

            while (!cancelRequested.get()) {
                val fileIndex = input.readInt()
                if (fileIndex < 0) break // End of worker stream
                val offset = input.readLong()
                val length = input.readInt()
                val expectedCrc = input.readLong()

                val buffer = ByteArray(length)
                if (length > 0) {
                    input.readFully(buffer)
                }

                val crc = CRC32().apply { update(buffer) }.value
                if (crc != expectedCrc) {
                    output.writeByte(0x15) // NAK
                    output.flush()
                    continue
                }

                val target = session.targets[fileIndex] ?: break
                if (length > 0) {
                    val bb = ByteBuffer.wrap(buffer)
                    var pos = offset
                    while (bb.hasRemaining()) {
                        val written = target.channel.write(bb, pos)
                        pos += written
                    }
                    target.receivedBytes.addAndGet(length.toLong())
                    session.transferredBytes.addAndGet(length.toLong())
                }
                output.writeByte(0x06) // ACK
                output.flush()
            }
        } catch (_: Exception) {
        } finally {
            activeDataSockets.remove(socket)
            runCatching { socket.close() }
        }
    }

    fun sendFiles(
        targetIp: String,
        controlPort: Int = DEFAULT_CONTROL_PORT,
        files: List<ShareableFile>,
        myDeviceName: String,
        bandLabel: String,
        parallelStreams: Int = 4,
        onComplete: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        if (files.isEmpty()) {
            onComplete(false, "No files selected")
            return
        }
        cancelRequested.set(false)
        activeTransferJob?.cancel()
        activeTransferJob = scope.launch {
            val result = sendFilesBlocking(
                targetIp = targetIp,
                controlPort = controlPort,
                files = files,
                myDeviceName = myDeviceName,
                bandLabel = bandLabel,
                parallelStreams = parallelStreams
            )
            onComplete(result.first, result.second)
        }
    }

    suspend fun sendFilesBlocking(
        targetIp: String,
        controlPort: Int = DEFAULT_CONTROL_PORT,
        files: List<ShareableFile>,
        myDeviceName: String,
        bandLabel: String,
        parallelStreams: Int = 4
    ): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val sessionId = UUID.randomUUID().toString()
        val streams = parallelStreams.coerceIn(1, 8)
        val totalBytes = files.sumOf { it.sizeBytes.coerceAtLeast(0L) }
        val startTime = System.currentTimeMillis()
        var controlSocket: Socket? = null
        cancelRequested.set(false)

        try {
            _transferState.value = ActiveTransferState(
                status = TransferStatus.CONNECTING,
                direction = TransferDirection.SENDING,
                mode = TransferMode.JAAFARDROP,
                peerName = targetIp,
                totalFiles = files.size,
                totalBytes = totalBytes,
                activeStreams = streams,
                statusMessage = "Connecting to $targetIp:$controlPort..."
            )

            controlSocket = socketConnector(targetIp, controlPort)
            activeControlSockets.add(controlSocket)
            if (cancelRequested.get()) throw CancellationException("Cancelled")

            val writer = PrintWriter(OutputStreamWriter(controlSocket.getOutputStream(), Charsets.UTF_8), true)
            val reader = BufferedReader(InputStreamReader(controlSocket.getInputStream(), Charsets.UTF_8))

            val filesArray = JSONArray()
            files.forEachIndexed { idx, f ->
                filesArray.put(
                    JSONObject().apply {
                        put("index", idx)
                        put("name", f.name)
                        put("size", f.sizeBytes)
                        put("mime", f.mimeType)
                    }
                )
            }

            writer.println(
                JSONObject().apply {
                    put("type", "OFFER")
                    put("sessionId", sessionId)
                    put("sender", myDeviceName)
                    put("band", bandLabel)
                    put("streams", streams)
                    put("files", filesArray)
                }.toString()
            )

            val respLine = reader.readLine() ?: throw IllegalStateException("Receiver closed connection")
            if (cancelRequested.get()) throw CancellationException("Cancelled")
            val resp = JSONObject(respLine)
            if (resp.optString("type") != "ACCEPT") {
                throw IllegalStateException("Transfer rejected by receiver")
            }
            val dataPort = resp.optInt("dataPort", DEFAULT_DATA_PORT)
            val receiverName = resp.optString("receiver", targetIp)

            context?.let {
                TransferForegroundService.startOrUpdate(
                    it,
                    "Sending to $receiverName",
                    "${files.size} file(s) • $bandLabel ($streams streams)"
                )
            }

            val sentBytes = AtomicLong(0L)
            val completedFiles = AtomicLong(0L)
            val currentFileName = MutableStateFlow(files.first().name)

            data class ChunkWork(
                val fileIndex: Int,
                val offset: Long,
                val data: ByteArray,
                val crc32: Long
            )

            val channel = Channel<ChunkWork>(capacity = streams * 2)

            val meterJob = launch {
                var lastBytes = 0L
                var lastTs = System.currentTimeMillis()
                var peak = 0.0
                val samples = mutableListOf<Float>()
                while (isActive && !cancelRequested.get()) {
                    delay(250)
                    val now = System.currentTimeMillis()
                    val dt = (now - lastTs).coerceAtLeast(1L)
                    val cur = sentBytes.get()
                    val delta = (cur - lastBytes).coerceAtLeast(0L)
                    val speedMBps = (delta / 1_048_576.0) / (dt / 1000.0)
                    if (speedMBps > peak) peak = speedMBps
                    samples.add(speedMBps.toFloat())
                    if (samples.size > 36) samples.removeAt(0)

                    if (!cancelRequested.get()) {
                        _transferState.value = ActiveTransferState(
                            status = TransferStatus.TRANSFERRING,
                            direction = TransferDirection.SENDING,
                            mode = TransferMode.JAAFARDROP,
                            peerName = receiverName,
                            currentFileName = currentFileName.value,
                            completedFiles = completedFiles.get().toInt(),
                            totalFiles = files.size,
                            bytesTransferred = cur,
                            totalBytes = totalBytes,
                            currentSpeedMbps = speedMBps,
                            peakSpeedMbps = peak,
                            activeStreams = streams,
                            speedSamples = samples.toList(),
                            statusMessage = "Ultra-Fast $bandLabel • $streams parallel lanes"
                        )
                    }
                    val pct = if (totalBytes > 0) ((cur * 100) / totalBytes).toInt().coerceIn(0, 100) else 100
                    context?.let {
                        TransferForegroundService.startOrUpdate(
                            it,
                            "Sending: ${currentFileName.value}",
                            String.format("%.1f MB/s • %d%%", speedMBps, pct),
                            pct
                        )
                    }
                    lastBytes = cur
                    lastTs = now
                }
            }

            coroutineScope {
                // Producer coroutine reading files into CHUNK_SIZE frames
                val producer = launch {
                    files.forEachIndexed { fileIdx, shareable ->
                        if (cancelRequested.get() || !isActive) throw CancellationException("Cancelled")
                        currentFileName.value = shareable.name
                        val stream = fileBridge.openInputStream(shareable)
                            ?: throw IllegalStateException("Cannot open ${shareable.name}")
                        stream.use { input ->
                            val buf = ByteArray(CHUNK_SIZE)
                            var offset = 0L
                            var emittedAny = false
                            while (!cancelRequested.get() && isActive) {
                                val read = readFullyChunk(input, buf)
                                if (read <= 0) break
                                emittedAny = true
                                val payload = if (read == buf.size) buf.copyOf() else buf.copyOf(read)
                                val crc = CRC32().apply { update(payload) }.value
                                channel.send(ChunkWork(fileIdx, offset, payload, crc))
                                offset += read
                            }
                            if (!emittedAny && !cancelRequested.get()) {
                                channel.send(ChunkWork(fileIdx, 0L, ByteArray(0), 0L))
                            }
                        }
                        completedFiles.incrementAndGet()
                    }
                    channel.close()
                }

                // Parallel TCP worker lanes
                val workers = (0 until streams).map {
                    launch {
                        val dataSock = socketConnector(targetIp, dataPort)
                        activeDataSockets.add(dataSock)
                        try {
                            val out = DataOutputStream(BufferedOutputStream(dataSock.getOutputStream(), 512 * 1024))
                            val inp = DataInputStream(dataSock.getInputStream())

                            val sidBytes = sessionId.toByteArray(Charsets.UTF_8)
                            out.writeInt(MAGIC)
                            out.writeShort(sidBytes.size)
                            out.write(sidBytes)
                            out.flush()

                            for (work in channel) {
                                if (cancelRequested.get() || !isActive) throw CancellationException("Cancelled")
                                out.writeInt(work.fileIndex)
                                out.writeLong(work.offset)
                                out.writeInt(work.data.size)
                                out.writeLong(work.crc32)
                                if (work.data.isNotEmpty()) {
                                    out.write(work.data)
                                }
                                out.flush()
                                val ack = inp.readUnsignedByte()
                                if (ack != 0x06) {
                                    out.writeInt(work.fileIndex)
                                    out.writeLong(work.offset)
                                    out.writeInt(work.data.size)
                                    out.writeLong(work.crc32)
                                    if (work.data.isNotEmpty()) out.write(work.data)
                                    out.flush()
                                    if (inp.readUnsignedByte() != 0x06) {
                                        throw IllegalStateException("Checksum verification failed")
                                    }
                                }
                                sentBytes.addAndGet(work.data.size.toLong())
                            }
                            // End of stream marker
                            out.writeInt(-1)
                            out.flush()
                        } finally {
                            activeDataSockets.remove(dataSock)
                            runCatching { dataSock.close() }
                        }
                    }
                }

                producer.join()
                workers.forEach { it.join() }
            }

            meterJob.cancel()
            if (cancelRequested.get()) throw CancellationException("Cancelled")

            writer.println(
                JSONObject().apply {
                    put("type", "COMPLETE")
                    put("sessionId", sessionId)
                }.toString()
            )
            val confirmLine = reader.readLine()
            val ok = confirmLine != null && JSONObject(confirmLine).optBoolean("ok", true)

            val elapsedSec = ((System.currentTimeMillis() - startTime) / 1000.0).coerceAtLeast(0.05)
            val avgMBps = (totalBytes / 1_048_576.0) / elapsedSec
            val peak = maxOf(_transferState.value.peakSpeedMbps, avgMBps)

            _transferState.update { prev ->
                prev.copy(
                    status = if (ok) TransferStatus.COMPLETED else TransferStatus.FAILED,
                    completedFiles = files.size,
                    bytesTransferred = totalBytes,
                    currentSpeedMbps = avgMBps,
                    peakSpeedMbps = peak,
                    statusMessage = if (ok) "Sent ${files.size} file(s) at ${String.format("%.1f", avgMBps)} MB/s" else "Transfer verification failed"
                )
            }

            onHistoryRecorded(
                TransferHistoryEntry(
                    id = sessionId,
                    timestampMillis = System.currentTimeMillis(),
                    fileName = files.first().name,
                    fileCount = files.size,
                    totalBytes = totalBytes,
                    averageSpeedMBps = avgMBps,
                    peakSpeedMBps = peak,
                    direction = TransferDirection.SENDING,
                    mode = TransferMode.JAAFARDROP,
                    peerName = receiverName,
                    bandUsed = bandLabel,
                    success = ok
                )
            )
            context?.let { TransferForegroundService.stop(it) }
            ok to if (ok) "Transfer completed" else "Receiver verification failed"
        } catch (_: CancellationException) {
            runCatching {
                controlSocket?.getOutputStream()?.let {
                    PrintWriter(OutputStreamWriter(it, Charsets.UTF_8), true).println(
                        JSONObject().put("type", "CANCEL").put("sessionId", sessionId).toString()
                    )
                }
            }
            _transferState.update { it.copy(status = TransferStatus.CANCELLED, statusMessage = "Cancelled", errorMessage = null) }
            context?.let { TransferForegroundService.stop(it) }
            false to "Cancelled"
        } catch (e: Exception) {
            if (cancelRequested.get() || _transferState.value.status == TransferStatus.CANCELLED) {
                _transferState.update { it.copy(status = TransferStatus.CANCELLED, statusMessage = "Cancelled", errorMessage = null) }
                context?.let { TransferForegroundService.stop(it) }
                false to "Cancelled"
            } else {
                _transferState.update {
                    it.copy(
                        status = TransferStatus.FAILED,
                        errorMessage = e.message ?: "Transfer failed",
                        statusMessage = e.message ?: "Transfer failed"
                    )
                }
                context?.let { TransferForegroundService.stop(it) }
                false to (e.message ?: "Transfer failed")
            }
        } finally {
            controlSocket?.let {
                activeControlSockets.remove(it)
                runCatching { it.close() }
            }
        }
    }

    fun setExternalState(state: ActiveTransferState) {
        _transferState.value = state
    }

    fun cancelActiveTransfer() {
        cancelRequested.set(true)
        _transferState.update { prev ->
            if (prev.status == TransferStatus.IDLE) prev
            else prev.copy(status = TransferStatus.CANCELLED, statusMessage = "تم إلغاء النقل", errorMessage = null)
        }
        val ctrls = synchronized(activeControlSockets) { activeControlSockets.toList() }
        val datas = synchronized(activeDataSockets) { activeDataSockets.toList() }
        // Interrupt all blocking sockets immediately on IO
        scope.launch {
            ctrls.forEach { sock ->
                runCatching {
                    PrintWriter(OutputStreamWriter(sock.getOutputStream(), Charsets.UTF_8), true)
                        .println(JSONObject().put("type", "CANCEL").toString())
                }
                runCatching { sock.close() }
            }
            datas.forEach { runCatching { it.close() } }
        }
        ctrls.forEach { runCatching { it.close() } }
        datas.forEach { runCatching { it.close() } }

        activeSessions.values.toList().forEach { sess ->
            activeSessions.remove(sess.sessionId)
            cleanupSessionOnError(sess)
        }
        activeTransferJob?.cancel()
        activeTransferJob = null
        context?.let { TransferForegroundService.stop(it) }
    }

    fun resetTransferBanner() {
        cancelRequested.set(false)
        _transferState.value = ActiveTransferState()
    }

    private fun readFullyChunk(input: InputStream, buf: ByteArray): Int {
        var total = 0
        while (total < buf.size) {
            val n = input.read(buf, total, buf.size - total)
            if (n < 0) break
            total += n
        }
        return total
    }

    private fun cleanupSessionOnError(session: IncomingSession) {
        session.targets.values.forEach { t ->
            runCatching { t.channel.close() }
            runCatching { t.raf.close() }
            runCatching { t.partFile.delete() }
        }
    }
}
