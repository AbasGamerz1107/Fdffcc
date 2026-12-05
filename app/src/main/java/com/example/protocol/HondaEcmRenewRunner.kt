package com.example.protocol

import kotlinx.coroutines.delay

/**
 * Orchestrates Honda PGM-FI ECM Pre-Check and 5-step Renew / Virginize / Adaptation Reset
 * sequences over K-Line, reporting per-step TX/RX telemetry to the UI.
 */
class HondaEcmRenewRunner(
    private val sendFastInit: suspend () -> Result<Unit>,
    private val transact: suspend (request: ByteArray, note: String, timeoutMs: Int) -> ByteArray?,
) {
    data class PreCheckOutcome(
        val ecuIdText: String?,
        val ecuRawHex: String?,
        val familyInfo: HondaEcmCatalog.EcmFamilyInfo?,
        val batteryOk: Boolean?,
        val engineOffOk: Boolean?,
        val smartKeyReady: Boolean?,
        val summaryMessage: String,
    )

    data class ReadIdOutcome(
        val success: Boolean,
        val ecuIdText: String?,
        val ecuRawHex: String?,
        val smartKeyInfo: HondaKLineProtocol.SmartKeyEcmIdInfo?,
        val smartKeyEcmId: String?,
        val isSmartKeyVirgin: Boolean?,
        val statusRawHex: String?,
        val familyInfo: HondaEcmCatalog.EcmFamilyInfo?,
        val effectiveVendor: HondaEcuVendor,
        val matchedSpec: HondaKeylessSpec?,
        val summaryMessage: String,
    )

    suspend fun readEcmIdentity(
        selectedModel: HondaBikeModel,
        runFastInitIfNeeded: Boolean,
        selectedVendor: HondaEcuVendor = HondaEcuVendor.AUTO_DETECT,
    ): ReadIdOutcome {
        if (runFastInitIfNeeded) {
            val initRes = sendFastInit()
            if (initRes.isFailure) {
                val fallbackFamily = HondaEcmCatalog.identify(null, selectedModel)
                val fallbackVendor = if (selectedVendor != HondaEcuVendor.AUTO_DETECT) {
                    selectedVendor
                } else {
                    fallbackFamily?.vendor ?: HondaEcuVendor.KEIHIN_PGM_FI
                }
                return ReadIdOutcome(
                    success = false,
                    ecuIdText = null,
                    ecuRawHex = null,
                    smartKeyInfo = null,
                    smartKeyEcmId = null,
                    isSmartKeyVirgin = null,
                    statusRawHex = null,
                    familyInfo = fallbackFamily,
                    effectiveVendor = fallbackVendor,
                    matchedSpec = HondaKeylessSpecsCatalog.findMatchingSpec(null, selectedModel, fallbackVendor),
                    summaryMessage = initRes.exceptionOrNull()?.message ?: "Gagal mengirim sinyal Fast-Init ke ECM.",
                )
            }
            transact(HondaKLineProtocol.buildWakeupFrame(), "Read ID ECM: Wakeup K-Line", 160)
            delay(40)
            transact(HondaKLineProtocol.buildInitSessionFrame(), "Read ID ECM: Init Sesi ECM", 220)
            delay(30)
        }

        val ecuIdReq = HondaKLineProtocol.buildReadEcuIdFrame()
        var ecuIdResp = transact(ecuIdReq, "Read ID ECM: Baca ROM ID (72 05 71 00)", 250)

        // Fallback wakeup if session wasn't awake yet
        if (ecuIdResp == null && !runFastInitIfNeeded) {
            val breakRes = sendFastInit()
            if (breakRes.isSuccess) {
                transact(HondaKLineProtocol.buildWakeupFrame(), "Read ID ECM: Wakeup K-Line", 160)
                delay(40)
                transact(HondaKLineProtocol.buildInitSessionFrame(), "Read ID ECM: Init Sesi ECM", 220)
                delay(30)
                ecuIdResp = transact(ecuIdReq, "Read ID ECM: Baca ROM ID (Ulang)", 250)
            }
        }

        val parsedId = ecuIdResp?.let { HondaKLineProtocol.parseEcuIdResponse(it) }
        val rawIdHex = ecuIdResp?.let { HondaKLineProtocol.formatHex(it) }
        val family = HondaEcmCatalog.identify(parsedId, selectedModel)
        val effectiveVendor = when (selectedVendor) {
            HondaEcuVendor.AUTO_DETECT -> family?.vendor ?: HondaEcuVendor.KEIHIN_PGM_FI
            else -> selectedVendor
        }
        val matchedSpec = HondaKeylessSpecsCatalog.findMatchingSpec(parsedId, selectedModel, effectiveVendor)

        // Unlock extended session for reading Smart Key ECMID memory on Keihin (0xF1) & Shindengen (0xF2)
        delay(30)
        val extReq = HondaKLineProtocol.buildExtendedSessionFrame(effectiveVendor)
        transact(extReq, "Read ID ECM: Extended Session (${effectiveVendor.displayName})", 220)

        val candidateTables = listOf(
            0xD0.toByte() to "Table 0xD0 (ECMID Utama)",
            0xD1.toByte() to "Table 0xD1 (ECMID Smart Key Alt)",
            0xD2.toByte() to "Table 0xD2 (Key Tag Memori)",
            0x20.toByte() to "Table 0x20 (Smart Key ID Legacy)",
        )

        var statusResp: ByteArray? = null
        var smartKeyInfo: HondaKLineProtocol.SmartKeyEcmIdInfo? = null
        var lastRawStatusHex: String? = null

        for ((tableId, label) in candidateTables) {
            delay(30)
            val req = HondaKLineProtocol.buildReadSmartKeyTableFrame(tableId)
            val resp = transact(req, "Read ID Smart Key: $label", 240)
            if (resp != null) {
                lastRawStatusHex = HondaKLineProtocol.formatHex(resp)
                val parsedKey = HondaKLineProtocol.parseEcmSmartKeyIdResponse(resp)
                if (parsedKey != null) {
                    statusResp = resp
                    smartKeyInfo = parsedKey
                    break
                }
            }
        }

        val statusRawHex = statusResp?.let { HondaKLineProtocol.formatHex(it) } ?: lastRawStatusHex
        val success = ecuIdResp != null || smartKeyInfo != null

        val summary = when {
            smartKeyInfo != null && smartKeyInfo.isVirgin ->
                "Read ID ECM selesai (${parsedId ?: effectiveVendor.displayName}) • Memori Smart Key berstatus VIRGIN (belum ada ID Tag 9 angka tersimpan)."
            smartKeyInfo != null ->
                "ID Tag Smart Key 9 Angka terbaca: ${smartKeyInfo.keyTag9Formatted} (${effectiveVendor.displayName}, ${smartKeyInfo.sourceTableHex}) — siap untuk daftar ulang remote baru."
            ecuIdResp != null ->
                "ID ROM ECM terbaca (${parsedId ?: rawIdHex}), namun tabel ID Smart Key (0xD0/0xD1/0xD2/0x20) tidak merespons. Pastikan tipe motor Keyless & kunci kontak ON."
            else ->
                "Tidak ada balasan saat Read ID ECM & Smart Key. Pastikan kunci kontak ON, kabel K-Line terhubung, dan adapter FTDI aktif."
        }

        return ReadIdOutcome(
            success = success,
            ecuIdText = parsedId,
            ecuRawHex = rawIdHex,
            smartKeyInfo = smartKeyInfo,
            smartKeyEcmId = smartKeyInfo?.formattedId,
            isSmartKeyVirgin = smartKeyInfo?.isVirgin,
            statusRawHex = statusRawHex,
            familyInfo = family,
            effectiveVendor = effectiveVendor,
            matchedSpec = matchedSpec,
            summaryMessage = summary,
        )
    }

    suspend fun runPreCheck(
        selectedModel: HondaBikeModel,
        currentTelemetry: HondaLiveTelemetry?,
        currentEcuId: String?,
    ): PreCheckOutcome {
        val ecuIdReq = HondaKLineProtocol.buildReadEcuIdFrame()
        val ecuIdResp = transact(ecuIdReq, "Renew Pre-Check: Baca ID ECM", 250)
        val parsedId = ecuIdResp?.let { HondaKLineProtocol.parseEcuIdResponse(it) } ?: currentEcuId
        val rawIdHex = ecuIdResp?.let { HondaKLineProtocol.formatHex(it) }

        delay(30)
        val tableReq = HondaKLineProtocol.buildReadTableFrame(selectedModel.primaryTableId)
        val tableResp = transact(tableReq, "Renew Pre-Check: Baca Sensor", 260)
        val telemetry = tableResp?.let { HondaKLineProtocol.parseLiveTableResponse(it) } ?: currentTelemetry

        delay(30)
        val statusReq = HondaKLineProtocol.buildReadEcmStatusFrame()
        val statusResp = transact(statusReq, "Renew Pre-Check: Status Smart Key/ECM", 220)

        val family = HondaEcmCatalog.identify(parsedId, selectedModel)
        val rpm = telemetry?.rpm
        val batt = telemetry?.batteryVoltage

        val engineOffOk = rpm?.let { it <= 50 }
        val batteryOk = batt?.let { it >= 11.5f }
        val smartKeyReady = when {
            statusResp != null && HondaKLineProtocol.isPositiveEcmResponse(statusResp) -> true
            family != null -> family.supportsSmartKey
            else -> null
        }

        val summary = buildString {
            if (ecuIdResp == null && tableResp == null) {
                append("ECU tidak merespons pre-check. Pastikan kontak ON dan kabel K-Line terhubung.")
            } else {
                append("Pre-check selesai")
                if (engineOffOk == false) {
                    append(" • PERINGATAN: Mesin masih menyala (${rpm} RPM), matikan mesin!")
                } else if (engineOffOk == true) {
                    append(" • Mesin mati (aman)")
                }
                if (batteryOk == false) {
                    append(" • Tegangan aki rendah (${"%.1f".format(batt)}V < 11.5V)")
                } else if (batteryOk == true) {
                    append(" • Aki ${"%.1f".format(batt)}V OK")
                }
            }
        }

        return PreCheckOutcome(
            ecuIdText = parsedId,
            ecuRawHex = rawIdHex,
            familyInfo = family,
            batteryOk = batteryOk,
            engineOffOk = engineOffOk,
            smartKeyReady = smartKeyReady,
            summaryMessage = summary,
        )
    }

    suspend fun executeRenew(
        initialState: EcmRenewUiState,
        selectedModel: HondaBikeModel,
        currentEcuId: String?,
        currentTelemetry: HondaLiveTelemetry?,
        onProgress: (EcmRenewUiState) -> Unit,
    ): EcmRenewUiState {
        var state = initialState.copy(
            isRunning = true,
            progress = 0.05f,
            steps = defaultRenewSteps(initialState.selectedMode),
            lastRenewSuccess = null,
            lastRenewMessage = null,
            postRenewCountdownSec = 0,
        )
        onProgress(state)

        fun updateStep(
            index: Int,
            status: RenewStepStatus,
            cmdHex: String? = null,
            respHex: String? = null,
            progress: Float,
        ) {
            val updatedSteps = state.steps.mapIndexed { idx, step ->
                if (idx == index) {
                    step.copy(
                        status = status,
                        commandHex = cmdHex ?: step.commandHex,
                        responseHex = respHex ?: step.responseHex,
                    )
                } else {
                    step
                }
            }
            state = state.copy(steps = updatedSteps, progress = progress)
            onProgress(state)
        }

        // Step 1: Fast-Init K-Line & Wakeup
        val wakeupFrame = HondaKLineProtocol.buildWakeupFrame()
        val initFrame = HondaKLineProtocol.buildInitSessionFrame()
        updateStep(
            0,
            RenewStepStatus.RUNNING,
            cmdHex = "BREAK 70/130ms -> ${HondaKLineProtocol.formatHex(wakeupFrame)}",
            progress = 0.12f,
        )

        val breakRes = sendFastInit()
        if (breakRes.isFailure) {
            val err = breakRes.exceptionOrNull()?.message ?: "Gagal mengirim sinyal Fast-Init"
            updateStep(0, RenewStepStatus.FAILED, respHex = err, progress = 0.12f)
            return state.copy(
                isRunning = false,
                lastRenewSuccess = false,
                lastRenewMessage = err,
            )
        }

        val wakeupResp = transact(wakeupFrame, "Renew Step 1: Wakeup K-Line", 180)
        delay(40)
        val initResp = transact(initFrame, "Renew Step 1: Init Sesi ECM", 240)
        delay(30)

        if (initResp == null && wakeupResp == null) {
            updateStep(
                0,
                RenewStepStatus.WARNING,
                respHex = "(tanpa balasan init — lanjut cek ID)",
                progress = 0.22f,
            )
        } else {
            val respText = initResp?.let { HondaKLineProtocol.formatHex(it) }
                ?: wakeupResp?.let { HondaKLineProtocol.formatHex(it) }
                ?: "OK"
            updateStep(0, RenewStepStatus.SUCCESS, respHex = respText, progress = 0.24f)
        }

        // Step 2: Verifikasi ID & Keamanan ECM
        val ecuIdReq = HondaKLineProtocol.buildReadEcuIdFrame()
        updateStep(
            1,
            RenewStepStatus.RUNNING,
            cmdHex = HondaKLineProtocol.formatHex(ecuIdReq),
            progress = 0.30f,
        )

        val ecuIdResp = transact(ecuIdReq, "Renew Step 2: Baca ID ECM", 240)
        val parsedId = ecuIdResp?.let { HondaKLineProtocol.parseEcuIdResponse(it) } ?: currentEcuId
        val family = HondaEcmCatalog.identify(parsedId, selectedModel)

        delay(30)
        val tableReq = HondaKLineProtocol.buildReadTableFrame(selectedModel.primaryTableId)
        val tableResp = transact(tableReq, "Renew Step 2: Cek RPM & Aki", 240)
        val telemetry = tableResp?.let { HondaKLineProtocol.parseLiveTableResponse(it) } ?: currentTelemetry

        val rpm = telemetry?.rpm
        if (rpm != null && rpm > 50) {
            updateStep(
                1,
                RenewStepStatus.FAILED,
                respHex = "RPM=$rpm (Mesin hidup!)",
                progress = 0.38f,
            )
            return state.copy(
                isRunning = false,
                preCheckEngineOffOk = false,
                lastRenewSuccess = false,
                lastRenewMessage = "Renew dibatalkan: mesin terdeteksi menyala (${rpm} RPM). Matikan mesin lalu coba lagi dengan kontak ON.",
            )
        }

        val batteryOk = telemetry?.batteryVoltage?.let { it >= 11.5f }
        state = state.copy(
            detectedPartPrefix = family?.prefix,
            detectedVendorName = family?.vendor?.displayName,
            ecuRawIdHex = ecuIdResp?.let { HondaKLineProtocol.formatHex(it) } ?: state.ecuRawIdHex,
            preCheckEngineOffOk = rpm?.let { it <= 50 } ?: true,
            preCheckBatteryOk = batteryOk,
            smartKeyReady = family?.supportsSmartKey,
        )

        val idDisplay = parsedId ?: ecuIdResp?.let { HondaKLineProtocol.formatHex(it) } ?: "ECM Terdeteksi"
        if (ecuIdResp == null && tableResp == null && initResp == null) {
            updateStep(1, RenewStepStatus.FAILED, respHex = "(timeout — ECU tidak merespons)", progress = 0.38f)
            return state.copy(
                isRunning = false,
                lastRenewSuccess = false,
                lastRenewMessage = "ECU tidak merespons jalur K-Line. Periksa kontak motor ON, sekring DLC, dan kabel FTDI K-Line.",
            )
        }

        updateStep(
            1,
            if (batteryOk == false) RenewStepStatus.WARNING else RenewStepStatus.SUCCESS,
            respHex = idDisplay,
            progress = 0.44f,
        )

        // Resolve effective ECM vendor (Auto -> detected family -> Keihin fallback)
        val effectiveVendor = when (state.selectedVendor) {
            HondaEcuVendor.AUTO_DETECT -> family?.vendor ?: HondaEcuVendor.KEIHIN_PGM_FI
            else -> state.selectedVendor
        }

        // Step 3: Extended Service Session
        val extFrame = HondaKLineProtocol.buildExtendedSessionFrame(effectiveVendor)
        updateStep(
            2,
            RenewStepStatus.RUNNING,
            cmdHex = HondaKLineProtocol.formatHex(extFrame),
            progress = 0.52f,
        )
        delay(40)
        val extResp = transact(extFrame, "Renew Step 3: Extended Session (${effectiveVendor.displayName})", 260)
        val extOk = HondaKLineProtocol.isPositiveEcmResponse(extResp)
        updateStep(
            2,
            if (extOk) RenewStepStatus.SUCCESS else RenewStepStatus.WARNING,
            respHex = extResp?.let { HondaKLineProtocol.formatHex(it) } ?: "(sesi standar)",
            progress = 0.62f,
        )

        // Step 4: Execute Renew / Virgin / Reset Command
        val renewFrame = HondaKLineProtocol.buildRenewEcmFrame(state.selectedMode, effectiveVendor)
        updateStep(
            3,
            RenewStepStatus.RUNNING,
            cmdHex = HondaKLineProtocol.formatHex(renewFrame),
            progress = 0.72f,
        )
        delay(60)
        val renewResp = transact(renewFrame, "Renew Step 4: ${state.selectedMode.shortTitle}", 350)

        var renewAccepted = HondaKLineProtocol.isPositiveEcmResponse(renewResp) ||
            (renewResp != null && renewResp.isNotEmpty() && (renewResp.getOrNull(2)?.toInt()?.and(0xFF) != 0x7F))

        // For FULL_RENEW_VIRGIN, also send standard ECM memory clear/commit 72 05 60 00 29
        if (state.selectedMode == EcmRenewMode.FULL_RENEW_VIRGIN) {
            delay(80)
            val commitResp = transact(HondaKLineProtocol.buildClearDtcFrame(), "Renew Step 4b: Commit Reset Memori ECM", 320)
            if (HondaKLineProtocol.isPositiveEcmResponse(commitResp) || (commitResp != null && commitResp.isNotEmpty())) {
                renewAccepted = true
            }
        }

        if (!renewAccepted) {
            val failHex = renewResp?.let { HondaKLineProtocol.formatHex(it) } ?: "(tidak ada konfirmasi ACK)"
            updateStep(3, RenewStepStatus.FAILED, respHex = failHex, progress = 0.80f)
            return state.copy(
                isRunning = false,
                lastRenewSuccess = false,
                lastRenewMessage = "Perintah ${state.selectedMode.shortTitle} tidak mendapat konfirmasi ACK dari ECM. Coba pilih vendor Keihin/Shindengen manual atau periksa tegangan aki.",
            )
        }

        updateStep(
            3,
            RenewStepStatus.SUCCESS,
            respHex = renewResp?.let { HondaKLineProtocol.formatHex(it) } ?: "ACK OK",
            progress = 0.84f,
        )

        // Step 5: Verify clean DTCs
        val verifyFrame = HondaKLineProtocol.buildReadCurrentDtcFrame()
        updateStep(
            4,
            RenewStepStatus.RUNNING,
            cmdHex = HondaKLineProtocol.formatHex(verifyFrame),
            progress = 0.90f,
        )
        delay(60)
        val verifyResp = transact(verifyFrame, "Renew Step 5: Verifikasi DTC Pasca-Renew", 250)
        val remainingDtcs = verifyResp?.let { HondaKLineProtocol.parseDtcResponse(it, isCurrent = true) }.orEmpty()

        val verifyStatus = if (remainingDtcs.isEmpty()) RenewStepStatus.SUCCESS else RenewStepStatus.WARNING
        val verifyRespText = if (verifyResp == null) {
            "Selesai (siap siklus kontak OFF/ON)"
        } else if (remainingDtcs.isEmpty()) {
            "0 DTC • Memori ECM bersih"
        } else {
            "${remainingDtcs.size} DTC masih aktif (${remainingDtcs.joinToString { it.code }})"
        }
        updateStep(4, verifyStatus, respHex = verifyRespText, progress = 1.0f)

        val successMsg = when (state.selectedMode) {
            EcmRenewMode.FULL_RENEW_VIRGIN ->
                "Renew ECM (Virgin) berhasil pada ${effectiveVendor.displayName}. Matikan kontak OFF 10 detik lalu putar ON untuk sinkronisasi SCU / kalibrasi awal."
            EcmRenewMode.FACTORY_RESET_ADAPTATION ->
                "Reset Pabrik & Adaptasi ECM berhasil. Matikan kontak OFF 10 detik, nyalakan mesin idle 10 menit tanpa memutar gas."
            EcmRenewMode.TPS_IDLE_CALIBRATION ->
                "Kalibrasi ulang sensor TPS 0° & IACV selesai. Matikan kontak OFF 10 detik lalu putar ON kembali."
        }

        return state.copy(
            isRunning = false,
            progress = 1.0f,
            lastRenewSuccess = true,
            lastRenewMessage = successMsg,
            postRenewCountdownSec = 10,
            lastRenewTimestampMs = System.currentTimeMillis(),
        )
    }
}
