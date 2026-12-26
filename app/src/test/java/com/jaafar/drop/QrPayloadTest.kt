package com.jaafar.drop

import com.jaafar.drop.model.ParsedQrPayload
import com.jaafar.drop.model.QrPayloadCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QrPayloadTest {

    @Test
    fun roundTripJaafardropQr() {
        val encoded = QrPayloadCodec.encodeJaafardrop(
            ssid = "DIRECT-JD-S24",
            passphrase = "Pass123456",
            hostIp = "192.168.49.1",
            controlPort = 47777,
            webPort = 8088,
            deviceName = "Jaafar S24 Ultra",
            band = "5 GHz"
        )
        val parsed = QrPayloadCodec.parse(encoded)
        assertTrue(parsed is ParsedQrPayload.JaafardropSession)
        val session = parsed as ParsedQrPayload.JaafardropSession
        assertEquals("DIRECT-JD-S24", session.ssid)
        assertEquals("Pass123456", session.passphrase)
        assertEquals("192.168.49.1", session.hostIp)
        assertEquals(47777, session.controlPort)
        assertEquals(8088, session.webPort)
        assertEquals("Jaafar S24 Ultra", session.deviceName)
        assertEquals("5 GHz", session.band)
    }

    @Test
    fun parsesShareMeCommaTuple() {
        val raw = "REDMI Note 15,AndroidShare_5943,wztdj7mv84gmdbf,10.188.175.166,8181"
        val parsed = QrPayloadCodec.parse(raw)
        assertTrue(parsed is ParsedQrPayload.ShareMeDirect)
        val sm = parsed as ParsedQrPayload.ShareMeDirect
        assertEquals("REDMI Note 15", sm.deviceName)
        assertEquals("AndroidShare_5943", sm.ssid)
        assertEquals("wztdj7mv84gmdbf", sm.passphrase)
        assertEquals("10.188.175.166", sm.hostIp)
        assertEquals(8181, sm.port)
    }

    @Test
    fun parsesShareMeFtpUrl() {
        val parsed = QrPayloadCodec.parse("ftp://user1:secret@192.168.43.1:2121/DCIM")
        assertTrue(parsed is ParsedQrPayload.FtpEndpoint)
        val ftp = parsed as ParsedQrPayload.FtpEndpoint
        assertEquals("192.168.43.1", ftp.host)
        assertEquals(2121, ftp.port)
        assertEquals("user1", ftp.username)
        assertEquals("secret", ftp.password)
    }

    @Test
    fun parsesShareItWebShareUrl() {
        val parsed = QrPayloadCodec.parse("http://192.168.43.1:2999/webshare")
        assertTrue(parsed is ParsedQrPayload.ShareItWebShare)
        val si = parsed as ParsedQrPayload.ShareItWebShare
        assertEquals("192.168.43.1", si.hostIp)
        assertEquals(2999, si.port)
    }

    @Test
    fun parsesStandardWifiQr() {
        val parsed = QrPayloadCodec.parse("WIFI:T:WPA;S:Galaxy_5G;P:turbo999;;")
        assertTrue(parsed is ParsedQrPayload.WifiCredentials)
        val wifi = parsed as ParsedQrPayload.WifiCredentials
        assertEquals("Galaxy_5G", wifi.ssid)
        assertEquals("turbo999", wifi.passphrase)
        assertEquals("WPA", wifi.securityType)
    }
}
