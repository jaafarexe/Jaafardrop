package com.jaafar.drop

import com.jaafar.drop.data.DeviceFileOpener
import com.jaafar.drop.model.FileCategory
import com.jaafar.drop.model.ShareableFile
import com.jaafar.drop.model.TransferStatus
import com.jaafar.drop.network.JaafardropTransferEngine
import com.jaafar.drop.network.TransferFileBridge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import java.nio.file.Files
import java.security.MessageDigest
import kotlin.random.Random

class JaafardropTransferTest {

    @Test
    fun multiStreamParallelTransferMatchesByteForByteAndReportsEveryReceivedFile() = runBlocking {
        val tempRoot = Files.createTempDirectory("jaafardrop_xfer_test").toFile()
        val srcDir = File(tempRoot, "src").apply { mkdirs() }
        val dstDir = File(tempRoot, "dst").apply { mkdirs() }

        try {
            // Create 5.5 MB random binary file + empty 0-byte edge file + fake .apk file
            val bigFile = File(srcDir, "ultra_test_5_5mb.bin")
            val randomBytes = Random(42).nextBytes(5 * 1024 * 1024 + 512 * 1024 + 137)
            bigFile.writeBytes(randomBytes)
            val emptyFile = File(srcDir, "empty.txt").apply { writeBytes(ByteArray(0)) }
            val apkFile = File(srcDir, "SampleApp.apk").apply { writeBytes(ByteArray(16384) { 0x5A }) }

            val receivedCallbacks = mutableListOf<String>()

            val receiverBridge = object : TransferFileBridge {
                override fun openInputStream(file: ShareableFile): InputStream? = null
                override fun resolveUniqueOutputFile(fileName: String): File = File(dstDir, fileName)
            }
            val senderBridge = object : TransferFileBridge {
                override fun openInputStream(file: ShareableFile): InputStream =
                    FileInputStream(File(file.absolutePath!!))
                override fun resolveUniqueOutputFile(fileName: String): File = File(dstDir, fileName)
            }

            val receiver = JaafardropTransferEngine(
                context = null,
                fileBridge = receiverBridge,
                onEachFileReceived = { file, _, _, _ ->
                    receivedCallbacks.add(file.name)
                }
            )
            val sender = JaafardropTransferEngine(null, senderBridge)

            receiver.startReceiverServers("Receiver-S24", controlPort = 0, dataPort = 0)
            var waited = 0
            while (!receiver.serverListening.value && waited < 50) {
                delay(50)
                waited++
            }
            assertTrue(receiver.serverListening.value)

            val filesToSend = listOf(
                ShareableFile(
                    id = "1",
                    name = bigFile.name,
                    sizeBytes = bigFile.length(),
                    mimeType = "application/octet-stream",
                    category = FileCategory.STORAGE,
                    absolutePath = bigFile.absolutePath
                ),
                ShareableFile(
                    id = "2",
                    name = emptyFile.name,
                    sizeBytes = emptyFile.length(),
                    mimeType = "text/plain",
                    category = FileCategory.DOCUMENTS,
                    absolutePath = emptyFile.absolutePath
                ),
                ShareableFile(
                    id = "3",
                    name = apkFile.name,
                    sizeBytes = apkFile.length(),
                    mimeType = "application/vnd.android.package-archive",
                    category = FileCategory.APPS,
                    absolutePath = apkFile.absolutePath
                )
            )

            val (ok, msg) = sender.sendFilesBlocking(
                targetIp = "127.0.0.1",
                controlPort = receiver.actualControlPort,
                files = filesToSend,
                myDeviceName = "Sender-S24",
                bandLabel = "5 GHz",
                parallelStreams = 4
            )
            assertTrue("Transfer failed: $msg", ok)

            val receivedBig = File(dstDir, bigFile.name)
            val receivedEmpty = File(dstDir, emptyFile.name)
            val receivedApk = File(dstDir, apkFile.name)
            assertTrue(receivedBig.exists())
            assertTrue(receivedEmpty.exists())
            assertTrue(receivedApk.exists())
            assertEquals(bigFile.length(), receivedBig.length())
            assertEquals(0L, receivedEmpty.length())

            // Every single file in batch must trigger onEachFileReceived (not only the first)
            assertEquals(listOf(bigFile.name, emptyFile.name, apkFile.name), receivedCallbacks)
            assertTrue(DeviceFileOpener.isApkFile(apkFile.name, null))
            assertFalse(DeviceFileOpener.isApkFile(bigFile.name, null))

            val srcSha = MessageDigest.getInstance("SHA-256").digest(randomBytes)
            val dstSha = MessageDigest.getInstance("SHA-256").digest(receivedBig.readBytes())
            assertArrayEquals(srcSha, dstSha)

            receiver.stopReceiverServers()
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    @Test
    fun cancelActiveTransferAbortsInFlightTransferPromptlyWithCancelledStatus() = runBlocking {
        val tempRoot = Files.createTempDirectory("jaafardrop_cancel_test").toFile()
        val srcDir = File(tempRoot, "src").apply { mkdirs() }
        val dstDir = File(tempRoot, "dst").apply { mkdirs() }

        try {
            val totalSize = 8 * 1024 * 1024L
            val slowStreamFile = ShareableFile(
                id = "slow1",
                name = "large_stream.bin",
                sizeBytes = totalSize,
                mimeType = "application/octet-stream",
                category = FileCategory.STORAGE,
                absolutePath = File(srcDir, "large_stream.bin").absolutePath
            )

            val receiverBridge = object : TransferFileBridge {
                override fun openInputStream(file: ShareableFile): InputStream? = null
                override fun resolveUniqueOutputFile(fileName: String): File = File(dstDir, fileName)
            }
            val senderBridge = object : TransferFileBridge {
                override fun openInputStream(file: ShareableFile): InputStream {
                    return object : InputStream() {
                        private var remaining = totalSize
                        override fun read(): Int = if (remaining > 0) { remaining--; 0x33 } else -1
                        override fun read(b: ByteArray, off: Int, len: Int): Int {
                            if (remaining <= 0) return -1
                            Thread.sleep(25)
                            val n = minOf(len.toLong(), 16 * 1024L, remaining).toInt()
                            b.fill(0x33, off, off + n)
                            remaining -= n
                            return n
                        }
                    }
                }
                override fun resolveUniqueOutputFile(fileName: String): File = File(dstDir, fileName)
            }

            val receiver = JaafardropTransferEngine(null, receiverBridge)
            val sender = JaafardropTransferEngine(null, senderBridge)

            receiver.startReceiverServers("Receiver-Slow", controlPort = 0, dataPort = 0)
            var waited = 0
            while (!receiver.serverListening.value && waited < 50) {
                delay(50)
                waited++
            }
            assertTrue(receiver.serverListening.value)

            val job = async(Dispatchers.IO) {
                sender.sendFilesBlocking(
                    targetIp = "127.0.0.1",
                    controlPort = receiver.actualControlPort,
                    files = listOf(slowStreamFile),
                    myDeviceName = "Sender-Cancel",
                    bandLabel = "5 GHz",
                    parallelStreams = 2
                )
            }

            var waitActive = 0
            while (sender.transferState.value.status != TransferStatus.TRANSFERRING && waitActive < 80) {
                delay(40)
                waitActive++
            }
            assertEquals(TransferStatus.TRANSFERRING, sender.transferState.value.status)

            sender.cancelActiveTransfer()
            val (ok, _) = job.await()
            assertFalse(ok)
            assertEquals(TransferStatus.CANCELLED, sender.transferState.value.status)

            receiver.stopReceiverServers()
        } finally {
            tempRoot.deleteRecursively()
        }
    }
}
