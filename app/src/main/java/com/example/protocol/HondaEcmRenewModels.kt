package com.example.protocol

enum class HondaEcuVendor(
    val displayName: String,
    val description: String,
) {
    AUTO_DETECT(
        displayName = "Deteksi Otomatis",
        description = "Memilih protokol Keihin / Shindengen berdasarkan ID ECM & tipe motor",
    ),
    KEIHIN_PGM_FI(
        displayName = "Keihin PGM-FI",
        description = "BeAT FI/eSP, Scoopy, Vario 110/125/150, CBR150R, CB150R, CRF150L",
    ),
    SHINDENGEN_PGM_FI(
        displayName = "Shindengen PGM-FI",
        description = "Genio, BeAT Deluxe, Scoopy eSP+, Vario 160, PCX 160, ADV 160, Stylo",
    ),
}

enum class EcmRenewMode(
    val shortTitle: String,
    val fullTitle: String,
    val badgeText: String,
    val description: String,
) {
    FULL_RENEW_VIRGIN(
        shortTitle = "Renew Virgin",
        fullTitle = "Renew ECM (Virgin / Hapus ECMID)",
        badgeText = "Smart Key / Swap",
        description = "Mengosongkan pairing ECMID Smart Key & memori adaptasi EEPROM ke kondisi baru (Virgin) agar ECM bekas dapat dipairing dengan SCU baru.",
    ),
    FACTORY_RESET_ADAPTATION(
        shortTitle = "Reset Pabrik",
        fullTitle = "Reset ECM & Adaptasi Pabrik",
        badgeText = "Semua PGM-FI",
        description = "Menghapus seluruh kode DTC aktif/tersimpan, fuel trim, learning IACV, dan mengembalikan parameter ECM ke setelan awal pabrik.",
    ),
    TPS_IDLE_CALIBRATION(
        shortTitle = "Reset TPS/Idle",
        fullTitle = "Kalibrasi Ulang Sensor TPS & IACV",
        badgeText = "Idle / Gas",
        description = "Mengatur ulang titik nol (0°) bukaan Throttle Position Sensor (TPS) serta posisi dasar katup IACV setelah servis throttle body.",
    ),
}

enum class RenewStepStatus {
    PENDING,
    RUNNING,
    SUCCESS,
    WARNING,
    FAILED,
}

data class RenewStepItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val commandHex: String = "",
    val responseHex: String = "",
    val status: RenewStepStatus = RenewStepStatus.PENDING,
)

data class EcmRenewUiState(
    val selectedVendor: HondaEcuVendor = HondaEcuVendor.AUTO_DETECT,
    val selectedMode: EcmRenewMode = EcmRenewMode.FULL_RENEW_VIRGIN,
    val isRunning: Boolean = false,
    val isPreChecking: Boolean = false,
    val isReadingId: Boolean = false,
    val progress: Float = 0f,
    val detectedVendorName: String? = null,
    val detectedPartPrefix: String? = null,
    val ecuRawIdHex: String? = null,
    val readEcuIdText: String? = null,
    val readSmartKeyEcmId: String? = null,
    val isSmartKeyVirgin: Boolean? = null,
    val readEcuModelHint: String? = null,
    val readEcuStatusRawHex: String? = null,
    val readIdTimestampMs: Long? = null,
    val readIdMessage: String? = null,
    val smartKeyReady: Boolean? = null,
    val preCheckBatteryOk: Boolean? = null,
    val preCheckEngineOffOk: Boolean? = null,
    val preCheckMessage: String? = null,
    val steps: List<RenewStepItem> = defaultRenewSteps(EcmRenewMode.FULL_RENEW_VIRGIN),
    val lastRenewSuccess: Boolean? = null,
    val lastRenewMessage: String? = null,
    val postRenewCountdownSec: Int = 0,
    val lastRenewTimestampMs: Long? = null,
)

fun defaultRenewSteps(mode: EcmRenewMode): List<RenewStepItem> = listOf(
    RenewStepItem(
        id = "fast_init",
        title = "1. Fast-Init K-Line & Wakeup",
        subtitle = "Pulsa 70ms LOW / 130ms HIGH + frame FE 04 72 8C",
    ),
    RenewStepItem(
        id = "read_identity",
        title = "2. Verifikasi ID & Keamanan ECM",
        subtitle = "Membaca ID ROM ECM, cek RPM = 0 & tegangan aki",
    ),
    RenewStepItem(
        id = "extended_session",
        title = "3. Masuk Mode Servis Extended",
        subtitle = "Membuka sesi penulisan parameter diagnostik ECM",
    ),
    RenewStepItem(
        id = "execute_renew",
        title = "4. Eksekusi ${mode.shortTitle}",
        subtitle = when (mode) {
            EcmRenewMode.FULL_RENEW_VIRGIN -> "Menghapus ECMID Smart Key & mengembalikan status Virgin"
            EcmRenewMode.FACTORY_RESET_ADAPTATION -> "Mereset memori adaptasi fuel trim, IACV & DTC"
            EcmRenewMode.TPS_IDLE_CALIBRATION -> "Mereset kalibrasi titik 0° sensor TPS & langkah IACV"
        },
    ),
    RenewStepItem(
        id = "verify_clean",
        title = "5. Verifikasi Memori & Finalisasi",
        subtitle = "Konfirmasi respons ACK ECM & pastikan 0 kode DTC tersisa",
    ),
)

object HondaEcmCatalog {
    data class EcmFamilyInfo(
        val prefix: String,
        val modelHint: String,
        val vendor: HondaEcuVendor,
        val supportsSmartKey: Boolean,
    )

    val knownPrefixes = listOf(
        EcmFamilyInfo("K2F", "Scoopy eSP+ / Prestige", HondaEcuVendor.SHINDENGEN_PGM_FI, true),
        EcmFamilyInfo("K1Z", "PCX 160 / ADV 160", HondaEcuVendor.SHINDENGEN_PGM_FI, true),
        EcmFamilyInfo("K2S", "Vario 160 ABS/CBS", HondaEcuVendor.SHINDENGEN_PGM_FI, true),
        EcmFamilyInfo("K3V", "Stylo 160", HondaEcuVendor.SHINDENGEN_PGM_FI, true),
        EcmFamilyInfo("K0J", "Genio / BeAT Deluxe eSP", HondaEcuVendor.SHINDENGEN_PGM_FI, false),
        EcmFamilyInfo("K1A", "BeAT Street / Pop eSP", HondaEcuVendor.SHINDENGEN_PGM_FI, false),
        EcmFamilyInfo("K59", "Vario 150 eSP", HondaEcuVendor.KEIHIN_PGM_FI, true),
        EcmFamilyInfo("K60", "Vario 125 eSP", HondaEcuVendor.KEIHIN_PGM_FI, true),
        EcmFamilyInfo("K97", "PCX 150 Lokal", HondaEcuVendor.KEIHIN_PGM_FI, true),
        EcmFamilyInfo("K0W", "ADV 150", HondaEcuVendor.KEIHIN_PGM_FI, true),
        EcmFamilyInfo("K81", "BeAT eSP / Eco", HondaEcuVendor.KEIHIN_PGM_FI, false),
        EcmFamilyInfo("K44", "BeAT FI / Scoopy FI", HondaEcuVendor.KEIHIN_PGM_FI, false),
        EcmFamilyInfo("K15", "CB150R / CBR150R", HondaEcuVendor.KEIHIN_PGM_FI, false),
        EcmFamilyInfo("K56", "Sonic 150R / Supra GTR", HondaEcuVendor.KEIHIN_PGM_FI, false),
        EcmFamilyInfo("K84", "CRF150L", HondaEcuVendor.KEIHIN_PGM_FI, false),
        EcmFamilyInfo("K64", "CBR250RR", HondaEcuVendor.KEIHIN_PGM_FI, false),
    )

    fun identify(ecuIdText: String?, selectedModel: HondaBikeModel): EcmFamilyInfo? {
        if (!ecuIdText.isNullOrBlank()) {
            val normalized = ecuIdText.uppercase()
            knownPrefixes.firstOrNull { normalized.contains(it.prefix) }?.let { return it }
        }
        return when (selectedModel) {
            HondaBikeModel.PCX_ADV_STYLO -> EcmFamilyInfo(
                "K1Z/K2S",
                selectedModel.displayName,
                HondaEcuVendor.SHINDENGEN_PGM_FI,
                true,
            )
            HondaBikeModel.VARIO_125_150_160 -> EcmFamilyInfo(
                "K59/K60/K2S",
                selectedModel.displayName,
                HondaEcuVendor.KEIHIN_PGM_FI,
                true,
            )
            HondaBikeModel.BEAT_SCOOPY_GENIO -> EcmFamilyInfo(
                "K0J/K81/K2F",
                selectedModel.displayName,
                HondaEcuVendor.SHINDENGEN_PGM_FI,
                true,
            )
            HondaBikeModel.CBR150R_CB150R_SONIC,
            HondaBikeModel.CRF_150L_250L,
            HondaBikeModel.CBR250RR_FORZA,
            -> EcmFamilyInfo(
                "PGM-FI",
                selectedModel.displayName,
                HondaEcuVendor.KEIHIN_PGM_FI,
                selectedModel == HondaBikeModel.CBR250RR_FORZA,
            )
        }
    }
}
