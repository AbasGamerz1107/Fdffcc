package com.example.protocol

enum class HondaBikeModel(
    val displayName: String,
    val subtitle: String,
    val primaryTableId: Byte,
    val defaultBaudRate: Int = 10400,
) {
    BEAT_SCOOPY_GENIO(
        displayName = "BeAT / Scoopy / Genio eSP",
        subtitle = "110cc PGM-FI • K-Line 10400 bps • DLC 4-Pin",
        primaryTableId = 0x11,
    ),
    VARIO_125_150_160(
        displayName = "Vario 125 / 150 / 160",
        subtitle = "eSP / eSP+ • K-Line 10400 bps • Table 0x11/0x17",
        primaryTableId = 0x17,
    ),
    PCX_ADV_STYLO(
        displayName = "PCX 160 / ADV 160 / Stylo",
        subtitle = "Smart Key & ISS • K-Line 10400 bps",
        primaryTableId = 0x17,
    ),
    CBR150R_CB150R_SONIC(
        displayName = "CBR150R / CB150R / Sonic / GTR",
        subtitle = "DOHC 150cc PGM-FI • K-Line 10400 bps",
        primaryTableId = 0x11,
    ),
    CRF_150L_250L(
        displayName = "CRF150L / CRF250 Rally",
        subtitle = "Trail PGM-FI • K-Line 10400 bps",
        primaryTableId = 0x11,
    ),
    CBR250RR_FORZA(
        displayName = "CBR250RR / Forza 250",
        subtitle = "Twin / Big Scooter • K-Line 10400 bps",
        primaryTableId = 0x17,
    ),
}

enum class EcuConnectionStage(val label: String) {
    DISCONNECTED("Terputus"),
    USB_READY("OTG / FTDI Siap"),
    FTDI_OPENED("Port Serial Terbuka"),
    FAST_INIT_WAKEUP("Sinyal Wakeup K-Line (70/130ms)"),
    SESSION_INIT("Inisialisasi Sesi ECM"),
    CONNECTED("ECU Terhubung"),
}

data class HondaLiveTelemetry(
    val timestampMs: Long = System.currentTimeMillis(),
    val rpm: Int? = null,
    val tpsVoltage: Float? = null,
    val tpsPercent: Float? = null,
    val ectCelsius: Int? = null,
    val ectVoltage: Float? = null,
    val iatCelsius: Int? = null,
    val iatVoltage: Float? = null,
    val mapKpa: Int? = null,
    val mapVoltage: Float? = null,
    val batteryVoltage: Float? = null,
    val injectorMs: Float? = null,
    val ignitionDeg: Float? = null,
    val o2Voltage: Float? = null,
    val iacvSteps: Int? = null,
    val speedKmh: Int? = null,
    val sideStandDown: Boolean? = null,
    val bankAngleOk: Boolean? = null,
    val rawHex: String = "",
)

enum class DtcSeverity {
    CRITICAL,
    WARNING,
    INFO,
}

data class DtcEntry(
    val code: String,
    val milLong: Int,
    val milShort: Int,
    val title: String,
    val component: String,
    val symptoms: String,
    val inspectionSteps: String,
    val severity: DtcSeverity = DtcSeverity.WARNING,
    val isCurrent: Boolean = false,
    val isStored: Boolean = false,
)

enum class HexDirection {
    TX,
    RX,
    SYS,
}

data class HexLogEntry(
    val id: Long,
    val timeLabel: String,
    val direction: HexDirection,
    val payloadHex: String,
    val note: String,
)
