package com.jaafar.drop

import com.jaafar.drop.network.FtpBridgeClient
import com.jaafar.drop.network.FtpBridgeServer
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.File
import java.nio.file.Files

class FtpBridgeIntegrationTest {

    @Test
    fun ftpServerAndClientListDownloadAndUpload() = runBlocking {
        val tempDir = Files.createTempDirectory("ftp_test").toFile()
        try {
            val existing = File(tempDir, "hello_shareme.txt").apply { writeText("Hello from ShareMe!") }
            val srv = FtpBridgeServer(
                rootDirProvider = { tempDir },
                sharedFilesProvider = { emptyList() },
                streamOpener = { null },
                ipProvider = { "127.0.0.1" }
            )
            srv.start(port = 0)
            var tries = 0
            while (!srv.running.value && tries < 50) {
                delay(50)
                tries++
            }
            assertTrue(srv.running.value)

            val client = FtpBridgeClient()
            val connRes = client.connect("127.0.0.1", srv.actualPort)
            assertTrue(connRes.isSuccess)

            val listRes = client.listDirectory("/")
            assertTrue(listRes.isSuccess)
            val items = listRes.getOrThrow()
            assertTrue(items.any { it.name == existing.name })

            val downloaded = File(tempDir, "downloaded_copy.txt")
            val dlRes = client.downloadFile("/hello_shareme.txt", downloaded, existing.length())
            assertTrue(dlRes.isSuccess)
            assertEquals("Hello from ShareMe!", downloaded.readText())

            val upRes = client.uploadFile("uploaded_from_client.txt", ByteArrayInputStream("UploadOK".toByteArray()))
            assertTrue(upRes.isSuccess)
            assertEquals("UploadOK", File(tempDir, "uploaded_from_client.txt").readText())

            client.disconnect()
            srv.stop()
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
