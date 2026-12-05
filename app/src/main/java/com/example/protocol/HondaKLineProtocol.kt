package com.example.protocol

/**
 * Honda PGM-FI K-Line (ISO 9141 / Honda Diagnostic Protocol) frame builder,
 * checksum calculator, K-Line echo stripper, and telemetry / DTC decoder.
 */
object HondaKLineProtocol {

    /**
     * Honda K-Line checksum: two's complement of the 8-bit sum of all preceding bytes.
     * Example: FE 04 72 -> sum = 0x174 -> checksum = (0x100 - 0x74) & 0xFF = 0x8C.
     */
    fun calculateChecksum(bytesWithoutChecksum: ByteArray): Byte {
        var sum = 0
        for (b in bytesWithoutChecksum) {
            sum = (sum + (b.toInt() and 0xFF)) and 0xFF
        }
        return ((0x100 - sum) and 0xFF).toByte()
    }

    fun appendChecksum(payloadWithoutChecksum: ByteArray): ByteArray {
        val result = ByteArray(payloadWithoutChecksum.size + 1)
        payloadWithoutChecksum.copyInto(result)
        result[payloadWithoutChecksum.size] = calculateChecksum(payloadWithoutChecksum)
        return result
    }

    fun verifyChecksum(frame: ByteArray): Boolean {
        if (frame.size < 3) return false
        val expected = calculateChecksum(frame.copyOfRange(0, frame.size - 1))
        return frame.last() == expected
    }

    /** Wakeup command sent right after 70ms LOW / 130ms HIGH K-Line break pulse. */
    fun buildWakeupFrame(): ByteArray =
        appendChecksum(byteArrayOf(0xFE.toByte(), 0x04, 0x72))

    /** Standard Honda ECM diagnostic session init: 72 05 00 F0 99 */
    fun buildInitSessionFrame(): ByteArray =
        appendChecksum(byteArrayOf(0x72, 0x05, 0x00, 0xF0.toByte()))

    /** Read ECU ROM / Software ID: 72 05 71 00 18 */
    fun buildReadEcuIdFrame(): ByteArray =
        appendChecksum(byteArrayOf(0x72, 0x05, 0x71, 0x00))

    /** Read Live Data Table (0x11 standard PGM-FI, 0x17 newer eSP/ISS/SmartKey). */
    fun buildReadTableFrame(tableId: Byte = 0x11): ByteArray =
        appendChecksum(byteArrayOf(0x72, 0x05, 0x71, tableId))

    /** Read Current / Active DTCs: 72 05 74 01 14 */
    fun buildReadCurrentDtcFrame(): ByteArray =
        appendChecksum(byteArrayOf(0x72, 0x05, 0x74, 0x01))

    /** Read Stored / History DTCs: 72 05 73 01 15 */
    fun buildReadStoredDtcFrame(): ByteArray =
        appendChecksum(byteArrayOf(0x72, 0x05, 0x73, 0x01))

    /** Clear DTC & Reset ECM learned values: 72 05 60 00 29 */
    fun buildClearDtcFrame(): ByteArray =
        appendChecksum(byteArrayOf(0x72, 0x05, 0x60, 0x00))

    /** Extended diagnostic / service session unlock frame for Keihin & Shindengen ECMs. */
    fun buildExtendedSessionFrame(vendor: HondaEcuVendor): ByteArray = when (vendor) {
        HondaEcuVendor.SHINDENGEN_PGM_FI ->
            appendChecksum(byteArrayOf(0x72, 0x05, 0x00, 0xF2.toByte()))
        HondaEcuVendor.KEIHIN_PGM_FI,
        HondaEcuVendor.AUTO_DETECT,
        -> appendChecksum(byteArrayOf(0x72, 0x05, 0x00, 0xF1.toByte()))
    }

    /** Read ECM / Smart Key pairing status table (0xD0). */
    fun buildReadEcmStatusFrame(): ByteArray =
        appendChecksum(byteArrayOf(0x72, 0x05, 0x71, 0xD0.toByte()))

    /**
     * Builds Honda K-Line ECM Renew / Virginize / Reset command frame according to
     * selected [mode] and [vendor].
     */
    fun buildRenewEcmFrame(mode: EcmRenewMode, vendor: HondaEcuVendor): ByteArray = when (mode) {
        EcmRenewMode.FACTORY_RESET_ADAPTATION ->
            appendChecksum(byteArrayOf(0x72, 0x05, 0x60, 0x00))
        EcmRenewMode.TPS_IDLE_CALIBRATION ->
            appendChecksum(byteArrayOf(0x72, 0x05, 0x60, 0x01))
        EcmRenewMode.FULL_RENEW_VIRGIN -> when (vendor) {
            HondaEcuVendor.SHINDENGEN_PGM_FI ->
                appendChecksum(byteArrayOf(0x72, 0x06, 0x60, 0x02, 0x00))
            HondaEcuVendor.KEIHIN_PGM_FI,
            HondaEcuVendor.AUTO_DETECT,
            -> appendChecksum(byteArrayOf(0x72, 0x06, 0x72, 0x01, 0x00))
        }
    }

    /**
     * Checks if an ECM K-Line response frame is a valid positive response
     * (valid checksum, minimum length, and not negative response 0x7F).
     */
    fun isPositiveEcmResponse(frame: ByteArray?): Boolean {
        if (frame == null || frame.size < 4) return false
        if (!verifyChecksum(frame)) return false
        val serviceByte = frame[2].toInt() and 0xFF
        return serviceByte != 0x7F
    }

    /**
     * Strips K-Line single-wire TX echo if the adapter echoed back the request bytes,
     * and validates the minimum response header (typically 0x02 <len> 0x71 ... <chk>).
     */
    fun stripEcho(request: ByteArray, rawRx: ByteArray): ByteArray {
        if (rawRx.isEmpty()) return rawRx
        if (rawRx.size >= request.size) {
            var matches = true
            for (i in request.indices) {
                if (rawRx[i] != request[i]) {
                    matches = false
                    break
                }
            }
            if (matches) {
                return rawRx.copyOfRange(request.size, rawRx.size)
            }
        }
        return rawRx
    }

    fun formatHex(bytes: ByteArray): String =
        bytes.joinToString(" ") { "%02X".format(it.toInt() and 0xFF) }

    fun parseHexString(input: String): ByteArray? {
        val cleaned = input.trim()
            .replace("0x", "", ignoreCase = true)
            .replace(",", " ")
            .replace("-", " ")
        if (cleaned.isEmpty()) return null
        val tokens = if (cleaned.contains(" ")) {
            cleaned.split(Regex("\\s+")).filter { it.isNotEmpty() }
        } else {
            if (cleaned.length % 2 != 0) return null
            cleaned.chunked(2)
        }
        return runCatching {
            tokens.map { token -> token.toInt(16).toByte() }.toByteArray()
        }.getOrNull()
    }

    fun parseEcuIdResponse(frame: ByteArray): String? {
        if (frame.size < 6 || !verifyChecksum(frame)) return null
        val payload = frame.copyOfRange(4, frame.size - 1)
        return payload.joinToString("") { b ->
            val c = b.toInt() and 0xFF
            if (c in 32..126) c.toChar().toString() else "%02X".format(c)
        }.trim().ifEmpty { formatHex(payload) }
    }

    data class SmartKeyEcmIdInfo(
        val formattedId: String,
        val isVirgin: Boolean,
    )

    /**
     * Parses Honda K-Line ECM / Smart Key pairing status frame (Table 0xD0).
     * All-0xFF or all-0x00 payload indicates a Virgin / unregistered ECM.
     */
    fun parseEcmSmartKeyIdResponse(frame: ByteArray): SmartKeyEcmIdInfo? {
        if (frame.size < 6 || !verifyChecksum(frame)) return null
        val serviceByte = frame[2].toInt() and 0xFF
        if (serviceByte == 0x7F) return null
        val payload = frame.copyOfRange(4, frame.size - 1)
        if (payload.isEmpty()) return null

        val allZero = payload.all { (it.toInt() and 0xFF) == 0x00 }
        val allFf = payload.all { (it.toInt() and 0xFF) == 0xFF }
        if (allZero || allFf) {
            return SmartKeyEcmIdInfo(
                formattedId = "VIRGIN (${formatHex(payload)})",
                isVirgin = true,
            )
        }
        return SmartKeyEcmIdInfo(
            formattedId = formatHex(payload),
            isVirgin = false,
        )
    }

    /**
     * Decodes Honda K-Line Table 0x11 / 0x17 live sensor payload.
     * Frame structure: [02] [Len] [71] [TableId] [D0..Dn] [Checksum]
     */
    fun parseLiveTableResponse(frame: ByteArray): HondaLiveTelemetry? {
        if (frame.size < 14 || !verifyChecksum(frame)) return null
        val headerCmd = frame[2].toInt() and 0xFF
        if (headerCmd != 0x71) return null

        val tableId = frame[3].toInt() and 0xFF
        val data = frame.copyOfRange(4, frame.size - 1)
        if (data.size < 12) return null

        fun u8(idx: Int): Int? = data.getOrNull(idx)?.let { it.toInt() and 0xFF }
        fun u16(idx: Int): Int? {
            val hi = u8(idx) ?: return null
            val lo = u8(idx + 1) ?: return null
            return (hi shl 8) or lo
        }

        // Standard Honda Table 0x11 / 0x17 byte mapping
        val rpm = u16(0)
        val tpsVoltRaw = u8(2)
        val tpsDegRaw = u8(3)
        val ectVoltRaw = u8(4)
        val ectTempRaw = u8(5)
        val iatVoltRaw = u8(6)
        val iatTempRaw = u8(7)
        val mapVoltRaw = u8(8)
        val mapKpaRaw = u8(9)
        val battRaw = u8(12) ?: u8(10)
        val injRaw = u16(13) ?: u16(11)
        val ignRaw = u8(15)
        val iacvRaw = u8(16)
        val o2Raw = u8(18)
        val speedRaw = if (tableId == 0x17) u8(19) else u8(17)
        val switchFlags = u8(20) ?: u8(11)

        val tpsVoltage = tpsVoltRaw?.let { (it * 5.0f) / 256.0f }
        val tpsPercent = tpsDegRaw?.let { (it / 2.0f).coerceIn(0f, 100f) }
        val ectCelsius = ectTempRaw?.let { it - 40 }
        val ectVoltage = ectVoltRaw?.let { (it * 5.0f) / 256.0f }
        val iatCelsius = iatTempRaw?.let { it - 40 }
        val iatVoltage = iatVoltRaw?.let { (it * 5.0f) / 256.0f }
        val mapVoltage = mapVoltRaw?.let { (it * 5.0f) / 256.0f }
        val batteryVoltage = battRaw?.let { it / 10.0f }
        val injectorMs = injRaw?.let { it / 100.0f }
        val ignitionDeg = ignRaw?.let { (it / 2.0f) - 64.0f }
        val o2Voltage = o2Raw?.let { (it * 5.0f) / 256.0f }

        val sideStandDown = switchFlags?.let { (it and 0x01) != 0 }
        val bankAngleOk = switchFlags?.let { (it and 0x04) == 0 }

        return HondaLiveTelemetry(
            rpm = rpm,
            tpsVoltage = tpsVoltage,
            tpsPercent = tpsPercent,
            ectCelsius = ectCelsius,
            ectVoltage = ectVoltage,
            iatCelsius = iatCelsius,
            iatVoltage = iatVoltage,
            mapKpa = mapKpaRaw,
            mapVoltage = mapVoltage,
            batteryVoltage = batteryVoltage,
            injectorMs = injectorMs,
            ignitionDeg = ignitionDeg,
            o2Voltage = o2Voltage,
            iacvSteps = iacvRaw,
            speedKmh = speedRaw,
            sideStandDown = sideStandDown,
            bankAngleOk = bankAngleOk,
            rawHex = formatHex(frame),
        )
    }

    /**
     * Decodes Honda DTC list frame (commands 0x73 stored / 0x74 current).
     * Each DTC occupies 2 bytes: [milHigh, milLow] (e.g., 0x08, 0x01 -> "8-1").
     */
    fun parseDtcResponse(frame: ByteArray, isCurrent: Boolean): List<DtcEntry> {
        if (frame.size < 5 || !verifyChecksum(frame)) return emptyList()
        val payload = frame.copyOfRange(4, frame.size - 1)
        val entries = mutableListOf<DtcEntry>()
        var i = 0
        while (i + 1 < payload.size) {
            val high = payload[i].toInt() and 0xFF
            val low = payload[i + 1].toInt() and 0xFF
            if (high != 0 || low != 0) {
                val code = "$high-$low"
                val known = HondaDtcCatalog.lookup(code)
                entries += known?.copy(
                    isCurrent = isCurrent,
                    isStored = !isCurrent
                ) ?: DtcEntry(
                    code = code,
                    milLong = high / 10,
                    milShort = high % 10,
                    title = "Kode DTC $code",
                    component = "Sensor / Aktuator PGM-FI ($code)",
                    symptoms = "ECM mendeteksi penyimpangan sinyal atau rangkaian terbuka/hubung singkat pada kode $code.",
                    inspectionSteps = "Periksa soket sensor, kontinuitas kabel ke ECM, dan nilai tegangan referensi 5V.",
                    severity = DtcSeverity.WARNING,
                    isCurrent = isCurrent,
                    isStored = !isCurrent
                )
            }
            i += 2
        }
        return entries
    }
}
