package com.jaafar.drop

import com.jaafar.drop.model.ParsedQrPayload
import com.jaafar.drop.model.QrPayloadCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QrPayloadTest {

    @Test
    fun roundTripJaafardropQr() {
        val qr = QrPayloadCodec.encodeJaafardrop(
            ssid = "DIRECT-JD-S24",
            passphrase = "Pass 1234",
            hostIp = "192.168.49.1",
            controlPort = 47777,
            webPort = 8088,
            deviceName = "Jaafar S24 Ultra",
            band = "5 GHz"
        )
        val parsed = QrPayloadCodec.parse(qr)
        assertTrue(parsed is ParsedQrPayload.JaafardropSession)
        val s = parsed as ParsedQrPayload.JaafardropSession
        assertEquals("DIRECT-JD-S24", s.ssid)
        assertEquals("Pass 1234", s.passphrase)
        assertEquals("192.168.49.1", s.hostIp)
        assertEquals(47777, s.controlPort)
        assertEquals("Jaafar S24 Ultra", s.deviceName)
        assertEquals("5 GHz", s.band)
    }

    @Test
    fun parsesStandardWifiQr() {
        val parsed = QrPayloadCodec.parse("WIFI:T:WPA;S:DIRECT-5G-Test;P:secret777;;")
        assertTrue(parsed is ParsedQrPayload.WifiCredentials)
        val w = parsed as ParsedQrPayload.WifiCredentials
        assertEquals("DIRECT-5G-Test", w.ssid)
        assertEquals("secret777", w.passphrase)
        assertEquals("WPA", w.securityType)
    }

    @Test
    fun parsesHttpUrlAndBareJaafardropIp() {
        val http = QrPayloadCodec.parse("http://192.168.49.1:8088")
        assertTrue(http is ParsedQrPayload.HttpUrl)
        assertEquals("http://192.168.49.1:8088", (http as ParsedQrPayload.HttpUrl).url)

        val bare = QrPayloadCodec.parse("192.168.49.1:47777")
        assertTrue(bare is ParsedQrPayload.JaafardropSession)
        assertEquals("192.168.49.1", (bare as ParsedQrPayload.JaafardropSession).hostIp)
    }
}
