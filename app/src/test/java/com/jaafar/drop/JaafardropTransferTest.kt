package com.jaafar.drop

import com.jaafar.drop.model.FileCategory
import com.jaafar.drop.model.ShareableFile
import com.jaafar.drop.network.JaafardropTransferEngine
import com.jaafar.drop.network.TransferFileBridge
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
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
    fun multiStreamParallelTransferMatchesByteForByte() = runBlocking {
        val tempRoot = Files.createTempDirectory("jaafardrop_xfer_test").toFile()
        val srcDir = File(tempRoot, "src").apply { mkdirs() }
        val dstDir = File(tempRoot, "dst").apply { mkdirs() }

        try {
            // Create 5.5 MB random binary file + empty 0-byte edge file
            val bigFile = File(srcDir, "ultra_test_5_5mb.bin")
            val randomBytes = Random(42).nextBytes(5 * 1024 * 1024 + 512 * 1024 + 137)
            bigFile.writeBytes(randomBytes)
            val emptyFile = File(srcDir, "empty.txt").apply { writeBytes(ByteArray(0)) }

            val receiverBridge = object : TransferFileBridge {
                override fun openInputStream(file: ShareableFile): InputStream? = null
                override fun resolveUniqueOutputFile(fileName: String): File = File(dstDir, fileName)
            }
            val senderBridge = object : TransferFileBridge {
                override fun openInputStream(file: ShareableFile): InputStream =
                    FileInputStream(File(file.absolutePath!!))
                override fun resolveUniqueOutputFile(fileName: String): File = File(dstDir, fileName)
            }

            val receiver = JaafardropTransferEngine(null, receiverBridge)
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
            assertTrue(receivedBig.exists())
            assertTrue(receivedEmpty.exists())
            assertEquals(bigFile.length(), receivedBig.length())
            assertEquals(0L, receivedEmpty.length())

            val srcSha = MessageDigest.getInstance("SHA-256").digest(randomBytes)
            val dstSha = MessageDigest.getInstance("SHA-256").digest(receivedBig.readBytes())
            assertArrayEquals(srcSha, dstSha)

            receiver.stopReceiverServers()
        } finally {
            tempRoot.deleteRecursively()
        }
    }
}
