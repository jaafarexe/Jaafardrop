package com.jaafar.drop

import com.jaafar.drop.model.FileCategory
import com.jaafar.drop.model.ShareableFile
import com.jaafar.drop.network.WebShareHostProvider
import com.jaafar.drop.network.WebShareHttpServer
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.File
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.file.Files

class WebShareHttpServerTest {

    @Test
    fun webShareServesHtmlRangeDownloadsApkAndUploads() = runBlocking {
        val tempDir = Files.createTempDirectory("webshare_test").toFile()
        try {
            val payload = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ".toByteArray()
            val fakeApk = File(tempDir, "fake.apk").apply { writeText("APKDATA") }
            val shared = listOf(
                ShareableFile(
                    id = "s1",
                    name = "sample.txt",
                    sizeBytes = payload.size.toLong(),
                    mimeType = "text/plain",
                    category = FileCategory.DOCUMENTS
                )
            )
            var uploadedFile: File? = null
            val server = WebShareHttpServer(object : WebShareHostProvider {
                override fun getDeviceName(): String = "S24-Ultra"
                override fun getSharedFiles(): List<ShareableFile> = shared
                override fun openSharedStream(file: ShareableFile): InputStream = ByteArrayInputStream(payload)
                override fun getOwnApkFile(): File = fakeApk
                override fun createUploadTargetFile(fileName: String): File =
                    File(tempDir, fileName).also { uploadedFile = it }
            })

            server.start(port = 0, hostIpProvider = { "127.0.0.1" })
            var tries = 0
            while (!server.status.value.running && tries < 50) {
                delay(50)
                tries++
            }
            assertTrue(server.status.value.running)
            val base = "http://127.0.0.1:${server.actualPort}"

            // 1. HTML Portal
            val portalConn = URL("$base/").openConnection() as HttpURLConnection
            assertEquals(200, portalConn.responseCode)
            val html = portalConn.inputStream.bufferedReader().readText()
            assertTrue(html.contains("sample.txt"))
            assertTrue(html.contains("Jaafardrop.apk"))
            portalConn.disconnect()

            // 2. Range 206 partial file download
            val rangeConn = (URL("$base/file/0/sample.txt").openConnection() as HttpURLConnection).apply {
                setRequestProperty("Range", "bytes=10-19")
            }
            assertEquals(206, rangeConn.responseCode)
            val slice = rangeConn.inputStream.readBytes().toString(Charsets.UTF_8)
            assertEquals("ABCDEFGHIJ", slice)
            rangeConn.disconnect()

            // 3. APK download
            val apkConn = URL("$base/download-app").openConnection() as HttpURLConnection
            assertEquals(200, apkConn.responseCode)
            assertEquals("APKDATA", apkConn.inputStream.readBytes().toString(Charsets.UTF_8))
            apkConn.disconnect()

            // 4. Upload POST
            val upConn = (URL("$base/upload?name=photo.jpg").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                setFixedLengthStreamingMode(7)
            }
            upConn.outputStream.use { it.write("IMGDATA".toByteArray()) }
            assertEquals(200, upConn.responseCode)
            upConn.disconnect()
            assertEquals("IMGDATA", uploadedFile?.readText())

            server.stop()
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
