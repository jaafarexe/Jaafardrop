package com.jaafar.drop

import com.jaafar.drop.network.FtpListParser
import com.jaafar.drop.network.ShareMeProtocolCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShareMeProtocolTest {

    @Test
    fun sendFiles2RoundTripAndSilenceIsFalse() {
        val json = ShareMeProtocolCodec.buildSendFiles2Message(
            deviceName = "S24 Ultra",
            files = listOf(
                ShareMeProtocolCodec.OfferFileDescriptor(
                    name = "clip.mp4",
                    sizeBytes = 1048576L,
                    uriPath = ":22222/0/clip.mp4",
                    md5 = "d41d8cd98f00b204e9800998ecf8427e"
                )
            )
        )
        val parsed = ShareMeProtocolCodec.parseIqMessage(json)
        assertNotNull(parsed)
        assertEquals("send_files2", parsed!!.action)
        assertEquals("S24 Ultra", parsed.from)
        assertFalse(parsed.rawParam.contains("\"silence\":true"))
        assertTrue(parsed.rawParam.contains("\"silence\":false"))
        assertEquals(1, parsed.files.size)
        assertEquals("clip.mp4", parsed.files.first().name)
        assertEquals(1048576L, parsed.files.first().sizeBytes)
    }

    @Test
    fun ftpPasvAndListParsing() {
        val pasv = FtpListParser.parsePasvResponse("227 Entering Passive Mode (192,168,43,1,8,73).")
        assertNotNull(pasv)
        assertEquals("192.168.43.1", pasv!!.first)
        assertEquals(2121, pasv.second)

        val dir = FtpListParser.parseListLine("drwxr-xr-x 1 owner group 4096 Jan 01 12:00 Camera", "/")
        assertNotNull(dir)
        assertTrue(dir!!.isDirectory)
        assertEquals("Camera", dir.name)
        assertEquals("/Camera", dir.fullPath)

        val file = FtpListParser.parseListLine("-rw-r--r-- 1 owner group 5242880 Jan 01 12:00 video.mp4", "/DCIM")
        assertNotNull(file)
        assertFalse(file!!.isDirectory)
        assertEquals("video.mp4", file.name)
        assertEquals(5242880L, file.sizeBytes)
        assertEquals("/DCIM/video.mp4", file.fullPath)
    }
}
