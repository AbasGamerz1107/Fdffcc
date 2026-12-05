package com.example

import com.example.protocol.EcmRenewMode
import com.example.protocol.EcmRenewUiState
import com.example.protocol.HondaBikeModel
import com.example.protocol.HondaEcmCatalog
import com.example.protocol.HondaEcmRenewRunner
import com.example.protocol.HondaEcuVendor
import com.example.protocol.HondaKLineProtocol
import com.example.protocol.RenewStepStatus
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HondaEcmRenewTest {

    @Test
    fun renewFramesHaveValidHondaChecksums() {
        val virginKeihin = HondaKLineProtocol.buildRenewEcmFrame(
            mode = EcmRenewMode.FULL_RENEW_VIRGIN,
            vendor = HondaEcuVendor.KEIHIN_PGM_FI,
        )
        assertTrue(HondaKLineProtocol.verifyChecksum(virginKeihin))

        val virginShindengen = HondaKLineProtocol.buildRenewEcmFrame(
            mode = EcmRenewMode.FULL_RENEW_VIRGIN,
            vendor = HondaEcuVendor.SHINDENGEN_PGM_FI,
        )
        assertTrue(HondaKLineProtocol.verifyChecksum(virginShindengen))

        val tpsReset = HondaKLineProtocol.buildRenewEcmFrame(
            mode = EcmRenewMode.TPS_IDLE_CALIBRATION,
            vendor = HondaEcuVendor.AUTO_DETECT,
        )
        assertTrue(HondaKLineProtocol.verifyChecksum(tpsReset))

        val extKeihin = HondaKLineProtocol.buildExtendedSessionFrame(HondaEcuVendor.KEIHIN_PGM_FI)
        assertTrue(HondaKLineProtocol.verifyChecksum(extKeihin))
    }

    @Test
    fun ecmCatalogIdentifiesShindengenSmartKeyFromPartPrefix() {
        val info = HondaEcmCatalog.identify("38770-K1Z-N21", HondaBikeModel.PCX_ADV_STYLO)
        assertEquals("K1Z", info?.prefix)
        assertEquals(HondaEcuVendor.SHINDENGEN_PGM_FI, info?.vendor)
        assertTrue(info?.supportsSmartKey == true)
    }

    @Test
    fun executeRenewSucceedsWhenEcmRespondsWithValidFrames() = runTest {
        val ackFrame = HondaKLineProtocol.appendChecksum(byteArrayOf(0x02, 0x05, 0x60, 0x00))
        val idFrame = HondaKLineProtocol.appendChecksum(
            byteArrayOf(0x02, 0x0B, 0x71, 0x00) + "K1Z-N21".encodeToByteArray()
        )
        val dtcEmptyFrame = HondaKLineProtocol.appendChecksum(byteArrayOf(0x02, 0x04, 0x74, 0x01))

        val runner = HondaEcmRenewRunner(
            sendFastInit = { Result.success(Unit) },
            transact = { req, _, _ ->
                when (req[2].toInt() and 0xFF) {
                    0x71 -> idFrame
                    0x74 -> dtcEmptyFrame
                    else -> ackFrame
                }
            },
        )

        val result = runner.executeRenew(
            initialState = EcmRenewUiState(selectedMode = EcmRenewMode.FULL_RENEW_VIRGIN),
            selectedModel = HondaBikeModel.PCX_ADV_STYLO,
            currentEcuId = null,
            currentTelemetry = null,
            onProgress = {},
        )

        assertTrue(result.lastRenewSuccess == true)
        assertEquals(1.0f, result.progress, 0.01f)
        assertEquals(10, result.postRenewCountdownSec)
        assertTrue(result.steps.all { it.status == RenewStepStatus.SUCCESS })
    }

    @Test
    fun executeRenewAbortsSafelyWhenEngineIsRunning() = runTest {
        val idFrame = HondaKLineProtocol.appendChecksum(
            byteArrayOf(0x02, 0x0B, 0x71, 0x00) + "K59-A71".encodeToByteArray()
        )
        // Table 0x17 frame with RPM = 1500 (0x05DC)
        val runningTable = HondaKLineProtocol.appendChecksum(
            byteArrayOf(
                0x02, 0x1B, 0x71, 0x17,
                0x05, 0xDC.toByte(),
                26, 0, 80, 120, 90, 72, 140.toByte(), 38,
                0, 0, 138.toByte(), 0x00, 0xF0.toByte(), 148.toByte(),
                30, 0, 45, 0, 0, 0,
            )
        )
        val ackFrame = HondaKLineProtocol.appendChecksum(byteArrayOf(0x02, 0x05, 0x00, 0xF0.toByte()))

        val runner = HondaEcmRenewRunner(
            sendFastInit = { Result.success(Unit) },
            transact = { req, _, _ ->
                if ((req[2].toInt() and 0xFF) == 0x71 && (req[3].toInt() and 0xFF) == 0x00) {
                    idFrame
                } else if ((req[2].toInt() and 0xFF) == 0x71) {
                    runningTable
                } else {
                    ackFrame
                }
            },
        )

        val result = runner.executeRenew(
            initialState = EcmRenewUiState(selectedMode = EcmRenewMode.FACTORY_RESET_ADAPTATION),
            selectedModel = HondaBikeModel.VARIO_125_150_160,
            currentEcuId = null,
            currentTelemetry = null,
            onProgress = {},
        )

        assertFalse(result.lastRenewSuccess == true)
        assertEquals(RenewStepStatus.FAILED, result.steps[1].status)
        assertFalse(result.preCheckEngineOffOk == true)
    }

    @Test
    fun parseSmartKeyStatusDistinguishesVirginVsRegistered() {
        val virginFrame = HondaKLineProtocol.appendChecksum(
            byteArrayOf(0x02, 0x09, 0x71, 0xD0.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte())
        )
        val virginInfo = HondaKLineProtocol.parseEcmSmartKeyIdResponse(virginFrame)
        assertTrue(virginInfo?.isVirgin == true)

        val registeredFrame = HondaKLineProtocol.appendChecksum(
            byteArrayOf(0x02, 0x09, 0x71, 0xD0.toByte(), 0x12, 0x34, 0x56, 0x78)
        )
        val registeredInfo = HondaKLineProtocol.parseEcmSmartKeyIdResponse(registeredFrame)
        assertFalse(registeredInfo?.isVirgin == true)
        assertEquals("12 34 56 78", registeredInfo?.formattedId)
    }

    @Test
    fun readEcmIdentityDecodesPartIdAndSmartKeyStatus() = runTest {
        val idFrame = HondaKLineProtocol.appendChecksum(
            byteArrayOf(0x02, 0x0E, 0x71, 0x00) + "38770-K1Z".encodeToByteArray()
        )
        val statusFrame = HondaKLineProtocol.appendChecksum(
            byteArrayOf(0x02, 0x09, 0x71, 0xD0.toByte(), 0x00, 0x00, 0x00, 0x00)
        )
        val ackFrame = HondaKLineProtocol.appendChecksum(byteArrayOf(0x02, 0x05, 0x00, 0xF0.toByte()))

        val runner = HondaEcmRenewRunner(
            sendFastInit = { Result.success(Unit) },
            transact = { req, _, _ ->
                val cmd = req.getOrNull(2)?.toInt()?.and(0xFF)
                val sub = req.getOrNull(3)?.toInt()?.and(0xFF)
                when {
                    cmd == 0x71 && sub == 0x00 -> idFrame
                    cmd == 0x71 && sub == 0xD0 -> statusFrame
                    else -> ackFrame
                }
            },
        )

        val outcome = runner.readEcmIdentity(
            selectedModel = HondaBikeModel.PCX_ADV_STYLO,
            runFastInitIfNeeded = true,
        )

        assertTrue(outcome.success)
        assertEquals("38770-K1Z", outcome.ecuIdText)
        assertEquals("K1Z", outcome.familyInfo?.prefix)
        assertTrue(outcome.isSmartKeyVirgin == true)
    }
}
