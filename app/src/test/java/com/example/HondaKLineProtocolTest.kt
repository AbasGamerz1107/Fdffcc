package com.example

import com.example.protocol.HondaKLineProtocol
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HondaKLineProtocolTest {

    @Test
    fun wakeupAndInitFramesHaveValidHondaChecksums() {
        val wakeup = HondaKLineProtocol.buildWakeupFrame()
        assertArrayEquals(
            byteArrayOf(0xFE.toByte(), 0x04, 0x72, 0x8C.toByte()),
            wakeup,
        )
        assertTrue(HondaKLineProtocol.verifyChecksum(wakeup))

        val initSession = HondaKLineProtocol.buildInitSessionFrame()
        assertArrayEquals(
            byteArrayOf(0x72, 0x05, 0x00, 0xF0.toByte(), 0x99.toByte()),
            initSession,
        )
        assertTrue(HondaKLineProtocol.verifyChecksum(initSession))
    }

    @Test
    fun stripEchoRemovesTransmittedRequestPrefix() {
        val req = HondaKLineProtocol.buildReadTableFrame(0x11)
        val simulatedRxWithEcho = req + byteArrayOf(0x02, 0x06, 0x71, 0x11, 0x00, 0x80.toByte())
        val stripped = HondaKLineProtocol.stripEcho(req, simulatedRxWithEcho)
        assertEquals(6, stripped.size)
        assertEquals(0x02.toByte(), stripped[0])
    }

    @Test
    fun parseLiveTable11DecodesRpmBatteryAndTemperatures() {
        // Construct valid Table 0x11 frame: header [02, 1B, 71, 11] + 22 bytes + checksum
        // RPM = 1500 (0x05DC), TPS volt = 26 (~0.5V), TPS % = 0, ECT = 125 (85°C), IAT = 72 (32°C),
        // MAP = 38 kPa, Batt = 138 (13.8V), Inj = 245 (2.45ms)
        val payload = byteArrayOf(
            0x02, 0x1B, 0x71, 0x11,
            0x05, 0xDC.toByte(), // D0..D1 RPM = 1500
            26,                  // D2 TPS volt raw
            0,                   // D3 TPS % * 2
            80,                  // D4 ECT volt raw
            125,                 // D5 ECT temp + 40 = 85°C
            90,                  // D6 IAT volt raw
            72,                  // D7 IAT temp + 40 = 32°C
            140.toByte(),        // D8 MAP volt raw
            38,                  // D9 MAP kPa
            0,                   // D10 reserved
            0,                   // D11 switch flags
            138.toByte(),        // D12 battery * 10 = 13.8V
            0x00, 0xF5.toByte(), // D13..D14 injector = 245 -> 2.45ms
            148.toByte(),        // D15 ignition = (148/2)-64 = 10°
            32,                  // D16 IACV steps
            0,                   // D17 speed km/h
            45,                  // D18 O2 volt raw
            0,                   // D19 extra
            0,                   // D20 flags
            0,                   // D21 spare
        )
        val frame = HondaKLineProtocol.appendChecksum(payload)
        val decoded = HondaKLineProtocol.parseLiveTableResponse(frame)

        assertNotNull(decoded)
        assertEquals(1500, decoded?.rpm)
        assertEquals(85, decoded?.ectCelsius)
        assertEquals(32, decoded?.iatCelsius)
        assertEquals(38, decoded?.mapKpa)
        assertEquals(13.8f, decoded?.batteryVoltage ?: 0f, 0.05f)
        assertEquals(2.45f, decoded?.injectorMs ?: 0f, 0.02f)
        assertEquals(10.0f, decoded?.ignitionDeg ?: 0f, 0.1f)
    }

    @Test
    fun parseDtcResponseMapsKnownHondaCodes() {
        val payload = byteArrayOf(
            0x02, 0x09, 0x74, 0x01,
            0x08, 0x01, // 8-1 TPS
            0x07, 0x01, // 7-1 ECT
        )
        val frame = HondaKLineProtocol.appendChecksum(payload)
        val dtcs = HondaKLineProtocol.parseDtcResponse(frame, isCurrent = true)
        assertEquals(2, dtcs.size)
        assertEquals("8-1", dtcs[0].code)
        assertEquals("7-1", dtcs[1].code)
        assertTrue(dtcs[0].isCurrent)
    }
}
