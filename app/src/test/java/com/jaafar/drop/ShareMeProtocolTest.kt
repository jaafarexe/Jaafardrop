package com.jaafar.drop

import com.jaafar.drop.network.FtpListParser
import com.jaafar.drop.network.ShareMeCrypto
import com.jaafar.drop.network.ShareMeProtocolCodec
import org.junit.Assert.assertArrayEquals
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
                    name = "clip file.mp4",
                    sizeBytes = 1048576L,
                    uriPath = ":22222/0/clip_file.mp4",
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
        assertEquals("clip file.mp4", parsed.files.first().name)
        assertEquals(1048576L, parsed.files.first().sizeBytes)
    }

    @Test
    fun ftpPasvEpsvAndListParsing() {
        val pasv = FtpListParser.parsePasvResponse("227 Entering Passive Mode (192,168,43,1,8,73).")
        assertNotNull(pasv)
        assertEquals("192.168.43.1", pasv!!.first)
        assertEquals(2121, pasv.second)

        val epsv = FtpListParser.parseEpsvResponse("229 Entering Extended Passive Mode (|||21210|)")
        assertEquals(21210, epsv)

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

    @Test
    fun miDropRealSpkiParsingAndDhDesRoundTrip() {
        // Real X9.42 SPKI from Redmi Note 8 Pro send_pk capture
        val realX942 = "MIGcMHUGByqGSM4+AgEwagIhAK0tpXK0kCjs1uWsQO6vDQqDSAW6EeCq7hNX+Bd6IZCjAiBcahcCK93fccZLZW2jiWqXdTr4l4KIhlPmSRAx8Z5GtwIgVpbSuVpIFHZrctYgd1eGhUGkAt0I8FV3Cav8C70QyFECAQIDIwACIChMShkKfRNt/VDWNqYftAkSjJ5iI6vcTfoZS+/H1OtL"
        val parsedSender = ShareMeCrypto.parseSpki(realX942)
        assertEquals("X9.42", parsedSender.format)
        assertEquals(ShareMeCrypto.DEFAULT_GROUP.p, parsedSender.p)
        assertEquals(ShareMeCrypto.DEFAULT_GROUP.g, parsedSender.g)

        // Real PKCS#3 SPKI from MiDrop send_pk_ack capture
        val realPkcs3 = "MHkwUgYJKoZIhvcNAQMBMEUCIQCtLaVytJAo7NblrEDurw0Kg0gFuhHgqu4TV/gXeiGQowIgXGoXAivd33HGS2Vto4lql3U6+JeCiIZT5kkQMfGeRrcDIwACIA8PAYMogta62uvBvZ7oM/AIX4/ricgx2JJBVRLMStaf"
        val parsedAck = ShareMeCrypto.parseSpki(realPkcs3)
        assertEquals("PKCS#3", parsedAck.format)
        assertEquals(ShareMeCrypto.DEFAULT_GROUP.p, parsedAck.p)

        // Full key exchange + DES/ECB/PKCS5Padding packet encryption round trip
        val alice = ShareMeCrypto.generateKeyPair(ShareMeCrypto.DEFAULT_GROUP)
        val parsedAlice = ShareMeCrypto.parseSpki(alice.publicKeyBase64)
        val bobGroup = ShareMeCrypto.DHGroup(parsedAlice.p, parsedAlice.g)
        val bob = ShareMeCrypto.generateKeyPair(bobGroup)
        val parsedBob = ShareMeCrypto.parseSpki(bob.publicKeyBase64)

        val secretAlice = ShareMeCrypto.computeSharedSecret(parsedBob.y, alice.x, alice.group)
        val secretBob = ShareMeCrypto.computeSharedSecret(parsedAlice.y, bob.x, bobGroup)
        assertArrayEquals(secretAlice, secretBob)

        val plainOffer = ShareMeProtocolCodec.buildSendFiles2Message(
            deviceName = "Jaafar S24 Ultra",
            files = listOf(
                ShareMeProtocolCodec.OfferFileDescriptor(
                    name = "photo.jpg",
                    sizeBytes = 204800L,
                    uriPath = ":31000/0/photo.jpg",
                    md5 = "098f6bcd4621d373cade4e832627b4f6"
                )
            )
        )
        val encryptedB64 = ShareMeCrypto.encryptPacket(secretAlice, plainOffer)
        val decrypted = ShareMeCrypto.decryptPacket(secretBob, encryptedB64)
        assertEquals(plainOffer, decrypted)
    }
}
