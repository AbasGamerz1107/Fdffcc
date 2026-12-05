package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.DiagnosticRepository
import com.example.data.DiagnosticSnapshotEntity
import com.example.data.HondaScanDatabase
import com.example.protocol.DtcEntry
import com.example.protocol.EcmRenewMode
import com.example.protocol.EcmRenewUiState
import com.example.protocol.EcuConnectionStage
import com.example.protocol.HexDirection
import com.example.protocol.HexLogEntry
import com.example.protocol.HondaBikeModel
import com.example.protocol.HondaDtcCatalog
import com.example.protocol.HondaEcmCatalog
import com.example.protocol.HondaEcmRenewRunner
import com.example.protocol.HondaEcuVendor
import com.example.protocol.HondaKLineProtocol
import com.example.protocol.HondaKeylessSpec
import com.example.protocol.HondaLiveTelemetry
import com.example.protocol.defaultRenewSteps
import com.example.usb.FtdiUsbDriver
import com.example.usb.UsbDeviceSummary
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

data class ScannerUiState(
    val usbHostSupported: Boolean = true,
    val attachedDevices: List<UsbDeviceSummary> = emptyList(),
    val selectedDevice: UsbDeviceSummary? = null,
    val connectedDevice: UsbDeviceSummary? = null,
    val selectedModel: HondaBikeModel = HondaBikeModel.BEAT_SCOOPY_GENIO,
    val selectedBaudRate: Int = 10400,
    val connectionStage: EcuConnectionStage = EcuConnectionStage.DISCONNECTED,
    val ecuId: String? = null,
    val statusBanner: String? = null,
    val isBusy: Boolean = false,
    val isLivePolling: Boolean = false,
    val pollingIntervalMs: Long = 200L,
    val telemetry: HondaLiveTelemetry? = null,
    val rpmHistory: List<Int> = emptyList(),
    val tpsHistory: List<Float> = emptyList(),
    val activeDtcs: List<DtcEntry> = emptyList(),
    val storedDtcs: List<DtcEntry> = emptyList(),
    val dtcSearchQuery: String = "",
    val dtcCatalog: List<DtcEntry> = HondaDtcCatalog.allCodes,
    val hexLogs: List<HexLogEntry> = emptyList(),
    val savedSnapshots: List<DiagnosticSnapshotEntity> = emptyList(),
    val ecmRenew: EcmRenewUiState = EcmRenewUiState(),
)

private data class InternalScannerState(
    val selectedDeviceId: Int? = null,
    val selectedModel: HondaBikeModel = HondaBikeModel.BEAT_SCOOPY_GENIO,
    val selectedBaudRate: Int = 10400,
    val connectionStage: EcuConnectionStage = EcuConnectionStage.DISCONNECTED,
    val ecuId: String? = null,
    val statusBanner: String? = null,
    val isBusy: Boolean = false,
    val isLivePolling: Boolean = false,
    val pollingIntervalMs: Long = 200L,
    val telemetry: HondaLiveTelemetry? = null,
    val rpmHistory: List<Int> = emptyList(),
    val tpsHistory: List<Float> = emptyList(),
    val activeDtcs: List<DtcEntry> = emptyList(),
    val storedDtcs: List<DtcEntry> = emptyList(),
    val dtcSearchQuery: String = "",
    val hexLogs: List<HexLogEntry> = emptyList(),
    val ecmRenew: EcmRenewUiState = EcmRenewUiState(),
)

class ScannerViewModel(application: Application) : AndroidViewModel(application) {

    private val ftdiDriver = FtdiUsbDriver(application.applicationContext)
    private val repository = DiagnosticRepository(
        HondaScanDatabase.getInstance(application.applicationContext).snapshotDao()
    )

    private val internalState = MutableStateFlow(InternalScannerState())
    private val logIdGen = AtomicLong(1L)
    private val timeFormat = SimpleDateFormat("HH:mm:ss.SSS", Locale.getDefault())
    private var pollingJob: Job? = null
    private var renewCountdownJob: Job? = null

    private val renewRunner = HondaEcmRenewRunner(
        sendFastInit = { ftdiDriver.sendFastInitPulse(lowMs = 70L, highMs = 130L) },
        transact = { req, note, timeout -> transactFrame(req, note, timeoutMs = timeout, logToConsole = true) },
    )

    val uiState: StateFlow<ScannerUiState> = combine(
        ftdiDriver.usbHostSupported,
        ftdiDriver.attachedDevices,
        ftdiDriver.connectedDevice,
        repository.snapshots,
        internalState,
    ) { hostSupported, devices, connectedDev, snapshots, internal ->
        val selected = devices.firstOrNull { it.deviceId == internal.selectedDeviceId }
            ?: devices.firstOrNull { it.isFtdi }
            ?: devices.firstOrNull()

        val computedStage = when {
            connectedDev == null && selected?.hasPermission == true -> EcuConnectionStage.USB_READY
            connectedDev == null -> EcuConnectionStage.DISCONNECTED
            else -> internal.connectionStage
        }

        val query = internal.dtcSearchQuery.trim()
        val filteredCatalog = if (query.isEmpty()) {
            HondaDtcCatalog.allCodes
        } else {
            HondaDtcCatalog.allCodes.filter { entry ->
                entry.code.contains(query, ignoreCase = true) ||
                    entry.title.contains(query, ignoreCase = true) ||
                    entry.component.contains(query, ignoreCase = true)
            }
        }

        ScannerUiState(
            usbHostSupported = hostSupported,
            attachedDevices = devices,
            selectedDevice = selected,
            connectedDevice = connectedDev,
            selectedModel = internal.selectedModel,
            selectedBaudRate = internal.selectedBaudRate,
            connectionStage = computedStage,
            ecuId = internal.ecuId,
            statusBanner = internal.statusBanner,
            isBusy = internal.isBusy,
            isLivePolling = internal.isLivePolling,
            pollingIntervalMs = internal.pollingIntervalMs,
            telemetry = internal.telemetry,
            rpmHistory = internal.rpmHistory,
            tpsHistory = internal.tpsHistory,
            activeDtcs = internal.activeDtcs,
            storedDtcs = internal.storedDtcs,
            dtcSearchQuery = internal.dtcSearchQuery,
            dtcCatalog = filteredCatalog,
            hexLogs = internal.hexLogs,
            savedSnapshots = snapshots,
            ecmRenew = internal.ecmRenew,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ScannerUiState(),
    )

    init {
        ftdiDriver.registerReceiver()
        viewModelScope.launch {
            ftdiDriver.lastDriverMessage.collect { msg ->
                if (!msg.isNullOrBlank()) {
                    appendLog(HexDirection.SYS, "--", msg)
                    internalState.value = internalState.value.copy(statusBanner = msg)
                }
            }
        }
        viewModelScope.launch {
            ftdiDriver.connectedDevice.collect { dev ->
                if (dev == null && internalState.value.connectionStage != EcuConnectionStage.DISCONNECTED) {
                    stopPolling()
                    internalState.value = internalState.value.copy(
                        connectionStage = EcuConnectionStage.DISCONNECTED,
                        ecuId = null,
                        isLivePolling = false,
                        telemetry = null,
                    )
                }
            }
        }
    }

    override fun onCleared() {
        pollingJob?.cancel()
        renewCountdownJob?.cancel()
        ftdiDriver.unregisterReceiver()
        super.onCleared()
    }

    fun scanUsbDevices() {
        val list = ftdiDriver.refreshDevices()
        val ftdiCount = list.count { it.isFtdi }
        val msg = when {
            list.isEmpty() -> "Tidak ada perangkat USB OTG terdeteksi. Periksa kabel OTG dan modul FTDI."
            ftdiCount > 0 -> "Ditemukan $ftdiCount adapter FTDI (${list.size} perangkat USB)."
            else -> "Ditemukan ${list.size} perangkat USB (bukan chip FTDI 0x0403)."
        }
        appendLog(HexDirection.SYS, "--", msg)
        internalState.value = internalState.value.copy(statusBanner = msg)
    }

    fun selectDevice(device: UsbDeviceSummary) {
        internalState.value = internalState.value.copy(selectedDeviceId = device.deviceId)
    }

    fun requestUsbPermission(device: UsbDeviceSummary) {
        ftdiDriver.requestPermission(device.usbDevice)
    }

    fun selectBikeModel(model: HondaBikeModel) {
        val family = HondaEcmCatalog.identify(internalState.value.ecuId, model)
        internalState.value = internalState.value.copy(
            selectedModel = model,
            selectedBaudRate = model.defaultBaudRate,
            ecmRenew = internalState.value.ecmRenew.copy(
                detectedVendorName = family?.vendor?.displayName,
                detectedPartPrefix = family?.prefix,
                smartKeyReady = family?.supportsSmartKey,
            ),
        )
    }

    fun selectBaudRate(baudRate: Int) {
        internalState.value = internalState.value.copy(selectedBaudRate = baudRate)
        if (ftdiDriver.isOpen()) {
            viewModelScope.launch {
                val res = ftdiDriver.setBaudRate(baudRate)
                res.onSuccess {
                    appendLog(HexDirection.SYS, "--", "Baud rate diubah ke $baudRate bps")
                }.onFailure { err ->
                    internalState.value = internalState.value.copy(statusBanner = err.message)
                }
            }
        }
    }

    fun connectEcu() {
        val current = uiState.value
        val device = current.selectedDevice
        if (device == null) {
            internalState.value = internalState.value.copy(
                statusBanner = "Pasang adapter FTDI via USB OTG terlebih dahulu."
            )
            return
        }
        if (!device.hasPermission) {
            ftdiDriver.requestPermission(device.usbDevice)
            internalState.value = internalState.value.copy(
                statusBanner = "Meminta izin akses USB OTG dari sistem Android..."
            )
            return
        }

        viewModelScope.launch {
            stopPolling()
            internalState.value = internalState.value.copy(
                isBusy = true,
                statusBanner = "Membuka port FTDI (${current.selectedBaudRate} bps)...",
            )

            val openResult = ftdiDriver.openDevice(device, current.selectedBaudRate)
            if (openResult.isFailure) {
                val err = openResult.exceptionOrNull()?.message ?: "Gagal membuka port FTDI"
                appendLog(HexDirection.SYS, "--", err)
                internalState.value = internalState.value.copy(
                    isBusy = false,
                    connectionStage = EcuConnectionStage.DISCONNECTED,
                    statusBanner = err,
                )
                return@launch
            }

            internalState.value = internalState.value.copy(
                connectionStage = EcuConnectionStage.FTDI_OPENED,
                statusBanner = "Port FTDI terbuka. Mengirim Fast-Init K-Line (70/130ms)...",
            )
            appendLog(HexDirection.SYS, "BREAK", "Fast-Init 70ms LOW / 130ms HIGH")

            val breakResult = ftdiDriver.sendFastInitPulse(lowMs = 70L, highMs = 130L)
            if (breakResult.isFailure) {
                val err = breakResult.exceptionOrNull()?.message ?: "Gagal mengirim pulse Fast-Init"
                appendLog(HexDirection.SYS, "--", err)
                internalState.value = internalState.value.copy(isBusy = false, statusBanner = err)
                return@launch
            }

            internalState.value = internalState.value.copy(
                connectionStage = EcuConnectionStage.FAST_INIT_WAKEUP
            )

            // Step 1: Wakeup frame FE 04 72 8C
            val wakeupFrame = HondaKLineProtocol.buildWakeupFrame()
            transactFrame(wakeupFrame, "Wakeup K-Line", timeoutMs = 160)
            delay(40)

            // Step 2: Init session frame 72 05 00 F0 99
            internalState.value = internalState.value.copy(
                connectionStage = EcuConnectionStage.SESSION_INIT,
                statusBanner = "Menginisialisasi sesi komunikasi ECM...",
            )
            val initFrame = HondaKLineProtocol.buildInitSessionFrame()
            val initResp = transactFrame(initFrame, "Init Sesi ECM", timeoutMs = 240)
            delay(30)

            // Step 3: Read ECU ID 72 05 71 00 18
            val ecuIdFrame = HondaKLineProtocol.buildReadEcuIdFrame()
            val ecuIdResp = transactFrame(ecuIdFrame, "Baca ID ECU", timeoutMs = 240)
            val parsedEcuId = ecuIdResp?.let { HondaKLineProtocol.parseEcuIdResponse(it) }

            // Step 4: Verify live table response
            val tableFrame = HondaKLineProtocol.buildReadTableFrame(current.selectedModel.primaryTableId)
            val tableResp = transactFrame(
                tableFrame,
                "Baca Table 0x%02X".format(current.selectedModel.primaryTableId),
                timeoutMs = 260
            )
            val initialTelemetry = tableResp?.let { HondaKLineProtocol.parseLiveTableResponse(it) }

            val ecuResponded =
                initialTelemetry != null ||
                    parsedEcuId != null ||
                    (initResp != null && initResp.isNotEmpty())

            if (ecuResponded) {
                internalState.value = internalState.value.copy(
                    isBusy = false,
                    connectionStage = EcuConnectionStage.CONNECTED,
                    ecuId = parsedEcuId ?: "Honda PGM-FI ECM",
                    telemetry = initialTelemetry ?: internalState.value.telemetry,
                    isLivePolling = true,
                    statusBanner = "ECU Honda terhubung. Pembacaan data langsung aktif.",
                )
                startPollingLoop()
            } else {
                internalState.value = internalState.value.copy(
                    isBusy = false,
                    connectionStage = EcuConnectionStage.FTDI_OPENED,
                    isLivePolling = false,
                    statusBanner = "Port FTDI siap, namun ECU belum merespons. Pastikan kontak motor ON dan jalur K-Line DLC terhubung.",
                )
            }
        }
    }

    fun disconnectEcu() {
        stopPolling()
        viewModelScope.launch {
            ftdiDriver.close()
            appendLog(HexDirection.SYS, "--", "Koneksi FTDI & ECU diputus")
            internalState.value = internalState.value.copy(
                connectionStage = EcuConnectionStage.DISCONNECTED,
                ecuId = null,
                isLivePolling = false,
                telemetry = null,
                statusBanner = "Koneksi diputus.",
            )
        }
    }

    fun toggleLivePolling(enabled: Boolean) {
        if (enabled && !ftdiDriver.isOpen()) {
            internalState.value = internalState.value.copy(
                statusBanner = "Hubungkan adapter FTDI & ECU terlebih dahulu."
            )
            return
        }
        internalState.value = internalState.value.copy(isLivePolling = enabled)
        if (enabled) {
            startPollingLoop()
        } else {
            stopPolling()
        }
    }

    fun setPollingInterval(intervalMs: Long) {
        internalState.value = internalState.value.copy(pollingIntervalMs = intervalMs)
    }

    private fun startPollingLoop() {
        pollingJob?.cancel()
        pollingJob = viewModelScope.launch {
            while (isActive && internalState.value.isLivePolling && ftdiDriver.isOpen()) {
                val model = internalState.value.selectedModel
                val req = HondaKLineProtocol.buildReadTableFrame(model.primaryTableId)
                val rx = transactFrame(
                    req,
                    "Polling Table 0x%02X".format(model.primaryTableId),
                    timeoutMs = 220,
                    logToConsole = false
                )
                if (rx != null) {
                    val decoded = HondaKLineProtocol.parseLiveTableResponse(rx)
                    if (decoded != null) {
                        val prevRpm = internalState.value.rpmHistory
                        val prevTps = internalState.value.tpsHistory
                        val nextRpm = if (decoded.rpm != null) (prevRpm + decoded.rpm).takeLast(32) else prevRpm
                        val nextTps = if (decoded.tpsPercent != null) (prevTps + decoded.tpsPercent).takeLast(32) else prevTps
                        internalState.value = internalState.value.copy(
                            telemetry = decoded,
                            rpmHistory = nextRpm,
                            tpsHistory = nextTps,
                            connectionStage = EcuConnectionStage.CONNECTED,
                        )
                    }
                }
                delay(internalState.value.pollingIntervalMs)
            }
        }
    }

    private fun stopPolling() {
        pollingJob?.cancel()
        pollingJob = null
    }

    fun readDtcs() {
        if (!ftdiDriver.isOpen()) {
            internalState.value = internalState.value.copy(
                statusBanner = "Hubungkan ECU via FTDI OTG untuk membaca kode DTC."
            )
            return
        }
        viewModelScope.launch {
            val wasPolling = internalState.value.isLivePolling
            stopPolling()
            internalState.value = internalState.value.copy(
                isBusy = true,
                statusBanner = "Membaca kode kerusakan (DTC) aktif & tersimpan...",
            )

            val currResp = transactFrame(HondaKLineProtocol.buildReadCurrentDtcFrame(), "Baca DTC Aktif")
            delay(40)
            val storedResp = transactFrame(HondaKLineProtocol.buildReadStoredDtcFrame(), "Baca DTC Tersimpan")

            val activeList = currResp?.let { HondaKLineProtocol.parseDtcResponse(it, isCurrent = true) }.orEmpty()
            val storedList = storedResp?.let { HondaKLineProtocol.parseDtcResponse(it, isCurrent = false) }.orEmpty()

            val total = activeList.size + storedList.size
            val msg = if (total == 0) {
                "Pembacaan selesai: Tidak ada kode kerusakan (DTC) pada ECM."
            } else {
                "Ditemukan ${activeList.size} DTC aktif dan ${storedList.size} DTC tersimpan."
            }

            internalState.value = internalState.value.copy(
                isBusy = false,
                activeDtcs = activeList,
                storedDtcs = storedList,
                statusBanner = msg,
            )

            if (wasPolling) {
                internalState.value = internalState.value.copy(isLivePolling = true)
                startPollingLoop()
            }
        }
    }

    fun clearDtcs() {
        if (!ftdiDriver.isOpen()) {
            internalState.value = internalState.value.copy(
                statusBanner = "Hubungkan ECU via FTDI OTG untuk melakukan Reset ECM."
            )
            return
        }
        viewModelScope.launch {
            val wasPolling = internalState.value.isLivePolling
            stopPolling()
            internalState.value = internalState.value.copy(
                isBusy = true,
                statusBanner = "Mengirim perintah Reset ECM & hapus DTC...",
            )

            val resp = transactFrame(HondaKLineProtocol.buildClearDtcFrame(), "Reset ECM / Hapus DTC")
            val ok = resp != null && resp.isNotEmpty()
            internalState.value = internalState.value.copy(
                isBusy = false,
                activeDtcs = if (ok) emptyList() else internalState.value.activeDtcs,
                storedDtcs = if (ok) emptyList() else internalState.value.storedDtcs,
                statusBanner = if (ok) {
                    "Perintah Reset ECM terkirim. Matikan kontak OFF 5 detik lalu ON kembali."
                } else {
                    "Tidak ada konfirmasi dari ECM saat mengirim perintah Reset."
                },
            )

            if (wasPolling) {
                internalState.value = internalState.value.copy(isLivePolling = true)
                startPollingLoop()
            }
        }
    }

    fun sendCustomHex(hexText: String, appendChecksum: Boolean) {
        val parsed = HondaKLineProtocol.parseHexString(hexText)
        if (parsed == null || parsed.isEmpty()) {
            internalState.value = internalState.value.copy(
                statusBanner = "Format Hex tidak valid. Contoh: 72 05 71 11"
            )
            return
        }
        if (!ftdiDriver.isOpen()) {
            internalState.value = internalState.value.copy(
                statusBanner = "Buka koneksi port FTDI terlebih dahulu untuk mengirim frame Hex."
            )
            return
        }
        val frame = if (appendChecksum) HondaKLineProtocol.appendChecksum(parsed) else parsed
        viewModelScope.launch {
            transactFrame(frame, "Manual Hex", timeoutMs = 250, logToConsole = true)
        }
    }

    fun sendQuickCommand(label: String, frame: ByteArray) {
        if (!ftdiDriver.isOpen()) {
            internalState.value = internalState.value.copy(
                statusBanner = "Buka koneksi FTDI terlebih dahulu."
            )
            return
        }
        viewModelScope.launch {
            transactFrame(frame, label, timeoutMs = 250, logToConsole = true)
        }
    }

    fun saveCurrentSnapshot() {
        val state = uiState.value
        val t = state.telemetry
        val dtcList = (state.activeDtcs + state.storedDtcs).map { it.code }.distinct()
        val dtcSummary = if (dtcList.isEmpty()) "Bersih (0 DTC)" else dtcList.joinToString(", ")

        viewModelScope.launch {
            repository.saveSnapshot(
                DiagnosticSnapshotEntity(
                    bikeModelName = state.selectedModel.displayName,
                    ecuId = state.ecuId ?: "ECM Honda PGM-FI",
                    rpm = t?.rpm,
                    tpsPercent = t?.tpsPercent,
                    tpsVoltage = t?.tpsVoltage,
                    ectCelsius = t?.ectCelsius,
                    batteryVoltage = t?.batteryVoltage,
                    injectorMs = t?.injectorMs,
                    dtcSummary = dtcSummary,
                    rawHex = t?.rawHex.orEmpty(),
                )
            )
            internalState.value = internalState.value.copy(
                statusBanner = "Snapshot diagnosa disimpan ke riwayat lokal."
            )
        }
    }

    fun deleteSnapshot(id: Long) {
        viewModelScope.launch {
            repository.deleteSnapshot(id)
        }
    }

    fun clearAllSnapshots() {
        viewModelScope.launch {
            repository.clearAllSnapshots()
        }
    }

    fun updateDtcSearchQuery(query: String) {
        internalState.value = internalState.value.copy(dtcSearchQuery = query)
    }

    fun clearHexLogs() {
        internalState.value = internalState.value.copy(hexLogs = emptyList())
    }

    fun selectRenewVendor(vendor: HondaEcuVendor) {
        if (internalState.value.ecmRenew.isRunning) return
        internalState.value = internalState.value.copy(
            ecmRenew = internalState.value.ecmRenew.copy(selectedVendor = vendor)
        )
    }

    fun selectRenewMode(mode: EcmRenewMode) {
        if (internalState.value.ecmRenew.isRunning) return
        internalState.value = internalState.value.copy(
            ecmRenew = internalState.value.ecmRenew.copy(
                selectedMode = mode,
                steps = defaultRenewSteps(mode),
                progress = 0f,
                lastRenewSuccess = null,
                lastRenewMessage = null,
                postRenewCountdownSec = 0,
            )
        )
    }

    fun resetRenewStatus() {
        if (internalState.value.ecmRenew.isRunning) return
        renewCountdownJob?.cancel()
        val mode = internalState.value.ecmRenew.selectedMode
        internalState.value = internalState.value.copy(
            ecmRenew = internalState.value.ecmRenew.copy(
                steps = defaultRenewSteps(mode),
                progress = 0f,
                lastRenewSuccess = null,
                lastRenewMessage = null,
                postRenewCountdownSec = 0,
            )
        )
    }

    fun selectKeylessSpec(spec: HondaKeylessSpec) {
        if (internalState.value.ecmRenew.isRunning) return
        internalState.value = internalState.value.copy(
            selectedModel = spec.mappedBikeModel,
            selectedBaudRate = spec.mappedBikeModel.defaultBaudRate,
            statusBanner = "Profil Keyless dipilih: ${spec.modelName} (${spec.ecmPartPrefix} • ${spec.vendor.displayName})",
            ecmRenew = internalState.value.ecmRenew.copy(
                selectedVendor = spec.vendor,
                selectedKeylessSpecId = spec.id,
                detectedVendorName = spec.vendor.displayName,
                detectedPartPrefix = spec.ecmPartPrefix,
                readEcuModelHint = spec.modelName,
                smartKeyReady = true,
            ),
        )
    }

    fun updateManualHexInput(input: String) {
        internalState.value = internalState.value.copy(
            ecmRenew = internalState.value.ecmRenew.copy(
                manualHexInput = input,
                manualHexError = null,
            )
        )
    }

    fun convertManualHexToKeyTag9() {
        val raw = internalState.value.ecmRenew.manualHexInput.trim()
        if (raw.isEmpty()) {
            internalState.value = internalState.value.copy(
                ecmRenew = internalState.value.ecmRenew.copy(
                    manualHexResult = null,
                    manualHexError = "Masukkan byte Hex ECMID terlebih dahulu (contoh: 07 5B CD 15).",
                )
            )
            return
        }
        val decoded = HondaKLineProtocol.decodeManualHexToSmartKeyTag9(raw)
        if (decoded == null) {
            internalState.value = internalState.value.copy(
                ecmRenew = internalState.value.ecmRenew.copy(
                    manualHexResult = null,
                    manualHexError = "Format Hex tidak valid. Gunakan minimal 4 byte hex seperti: 07 5B CD 15.",
                )
            )
        } else {
            internalState.value = internalState.value.copy(
                ecmRenew = internalState.value.ecmRenew.copy(
                    manualHexResult = decoded,
                    manualHexError = null,
                )
            )
        }
    }

    fun clearManualHexConversion() {
        internalState.value = internalState.value.copy(
            ecmRenew = internalState.value.ecmRenew.copy(
                manualHexInput = "",
                manualHexResult = null,
                manualHexError = null,
            )
        )
    }

    fun readEcmIdInRenewMenu() {
        if (internalState.value.ecmRenew.isRunning || internalState.value.ecmRenew.isReadingId) return
        val current = uiState.value
        val device = current.selectedDevice

        if (!ftdiDriver.isOpen() && device == null) {
            val msg = "Pasang adapter FTDI USB OTG terlebih dahulu untuk membaca ID Tag 9 angka Smart Key dari ECM."
            internalState.value = internalState.value.copy(
                statusBanner = msg,
                ecmRenew = internalState.value.ecmRenew.copy(readIdMessage = msg),
            )
            return
        }

        if (!ftdiDriver.isOpen() && device != null && !device.hasPermission) {
            ftdiDriver.requestPermission(device.usbDevice)
            val msg = "Meminta izin akses USB OTG. Setelah disetujui, tekan Read ID ECM lagi."
            internalState.value = internalState.value.copy(
                statusBanner = msg,
                ecmRenew = internalState.value.ecmRenew.copy(readIdMessage = msg),
            )
            return
        }

        viewModelScope.launch {
            val wasPolling = internalState.value.isLivePolling
            stopPolling()
            internalState.value = internalState.value.copy(
                isBusy = true,
                ecmRenew = internalState.value.ecmRenew.copy(
                    isReadingId = true,
                    readIdMessage = "Membaca ID ROM ECM & ID Tag Smart Key 9 Angka via K-Line...",
                ),
            )

            var needFastInit = !ftdiDriver.isOpen() ||
                internalState.value.connectionStage != EcuConnectionStage.CONNECTED

            if (!ftdiDriver.isOpen() && device != null) {
                val openRes = ftdiDriver.openDevice(device, current.selectedBaudRate)
                if (openRes.isFailure) {
                    val err = openRes.exceptionOrNull()?.message ?: "Gagal membuka port FTDI"
                    appendLog(HexDirection.SYS, "--", err)
                    internalState.value = internalState.value.copy(
                        isBusy = false,
                        statusBanner = err,
                        ecmRenew = internalState.value.ecmRenew.copy(
                            isReadingId = false,
                            readIdMessage = err,
                        ),
                    )
                    return@launch
                }
                needFastInit = true
            }

            appendLog(HexDirection.SYS, "READ_ID", "Membaca ROM ECM & ID Tag Smart Key 9 Angka (72 05 71 00 / D0..D2)")
            val outcome = renewRunner.readEcmIdentity(
                selectedModel = internalState.value.selectedModel,
                runFastInitIfNeeded = needFastInit,
                selectedVendor = internalState.value.ecmRenew.selectedVendor,
            )

            internalState.value = internalState.value.copy(
                isBusy = false,
                ecuId = outcome.ecuIdText ?: internalState.value.ecuId,
                connectionStage = if (outcome.success) EcuConnectionStage.CONNECTED else internalState.value.connectionStage,
                statusBanner = outcome.summaryMessage,
                ecmRenew = internalState.value.ecmRenew.copy(
                    isReadingId = false,
                    readEcuIdText = outcome.ecuIdText ?: outcome.ecuRawHex,
                    ecuRawIdHex = outcome.ecuRawHex,
                    readSmartKeyEcmId = outcome.smartKeyEcmId,
                    readSmartKeyTag9Digits = outcome.smartKeyInfo?.keyTag9Digits,
                    readSmartKeyTag9Formatted = outcome.smartKeyInfo?.keyTag9Formatted,
                    readSmartKeyAltTag9 = outcome.smartKeyInfo?.alternateKeyTag9,
                    readSmartKeyEncoding = outcome.smartKeyInfo?.encodingLabel,
                    readSmartKeySourceTable = outcome.smartKeyInfo?.sourceTableHex,
                    readSmartKeyVendorUsed = outcome.effectiveVendor,
                    isSmartKeyVirgin = outcome.isSmartKeyVirgin,
                    readEcuStatusRawHex = outcome.statusRawHex,
                    readEcuModelHint = outcome.matchedSpec?.modelName ?: outcome.familyInfo?.modelHint,
                    detectedVendorName = outcome.effectiveVendor.displayName,
                    detectedPartPrefix = outcome.familyInfo?.prefix ?: outcome.matchedSpec?.ecmPartPrefix,
                    selectedKeylessSpecId = outcome.matchedSpec?.id ?: internalState.value.ecmRenew.selectedKeylessSpecId,
                    smartKeyReady = outcome.familyInfo?.supportsSmartKey ?: true,
                    readIdTimestampMs = if (outcome.success) System.currentTimeMillis() else internalState.value.ecmRenew.readIdTimestampMs,
                    readIdMessage = outcome.summaryMessage,
                ),
            )

            if (wasPolling && ftdiDriver.isOpen()) {
                internalState.value = internalState.value.copy(isLivePolling = true)
                startPollingLoop()
            }
        }
    }

    fun runRenewPreCheck() {
        if (!ftdiDriver.isOpen()) {
            val family = HondaEcmCatalog.identify(internalState.value.ecuId, internalState.value.selectedModel)
            internalState.value = internalState.value.copy(
                statusBanner = "Hubungkan adapter FTDI USB OTG terlebih dahulu untuk Pre-Check ECM.",
                ecmRenew = internalState.value.ecmRenew.copy(
                    detectedVendorName = family?.vendor?.displayName,
                    detectedPartPrefix = family?.prefix,
                    smartKeyReady = family?.supportsSmartKey,
                    preCheckMessage = "Adapter FTDI belum terhubung. Pasang OTG & lakukan Fast-Init di tab Koneksi.",
                ),
            )
            return
        }

        viewModelScope.launch {
            val wasPolling = internalState.value.isLivePolling
            stopPolling()
            internalState.value = internalState.value.copy(
                isBusy = true,
                ecmRenew = internalState.value.ecmRenew.copy(
                    isPreChecking = true,
                    preCheckMessage = "Memeriksa ID ECM, tegangan aki, dan status mesin...",
                ),
            )

            val outcome = renewRunner.runPreCheck(
                selectedModel = internalState.value.selectedModel,
                currentTelemetry = internalState.value.telemetry,
                currentEcuId = internalState.value.ecuId,
            )

            internalState.value = internalState.value.copy(
                isBusy = false,
                ecuId = outcome.ecuIdText ?: internalState.value.ecuId,
                statusBanner = outcome.summaryMessage,
                ecmRenew = internalState.value.ecmRenew.copy(
                    isPreChecking = false,
                    detectedVendorName = outcome.familyInfo?.vendor?.displayName,
                    detectedPartPrefix = outcome.familyInfo?.prefix,
                    ecuRawIdHex = outcome.ecuRawHex,
                    smartKeyReady = outcome.smartKeyReady,
                    preCheckBatteryOk = outcome.batteryOk,
                    preCheckEngineOffOk = outcome.engineOffOk,
                    preCheckMessage = outcome.summaryMessage,
                ),
            )

            if (wasPolling) {
                internalState.value = internalState.value.copy(isLivePolling = true)
                startPollingLoop()
            }
        }
    }

    fun startEcmRenew() {
        if (internalState.value.ecmRenew.isRunning) return
        val current = uiState.value
        if (!ftdiDriver.isOpen()) {
            val device = current.selectedDevice
            val msg = if (device == null) {
                "Pasang adapter FTDI via USB OTG dan buka koneksi di tab Koneksi sebelum melakukan Renew ECM."
            } else if (!device.hasPermission) {
                ftdiDriver.requestPermission(device.usbDevice)
                "Meminta izin USB OTG. Setelah diizinkan, hubungkan ECU di tab Koneksi lalu jalankan Renew ECM."
            } else {
                "Port FTDI belum terbuka. Tekan 'Hubungkan ECU' di tab Koneksi terlebih dahulu."
            }
            internalState.value = internalState.value.copy(
                statusBanner = msg,
                ecmRenew = internalState.value.ecmRenew.copy(
                    lastRenewSuccess = false,
                    lastRenewMessage = msg,
                ),
            )
            return
        }

        viewModelScope.launch {
            stopPolling()
            renewCountdownJob?.cancel()
            internalState.value = internalState.value.copy(
                isBusy = true,
                isLivePolling = false,
                statusBanner = "Menjalankan ${internalState.value.ecmRenew.selectedMode.fullTitle}...",
            )
            appendLog(
                HexDirection.SYS,
                "RENEW",
                "Memulai ${internalState.value.ecmRenew.selectedMode.fullTitle} (${internalState.value.ecmRenew.selectedVendor.displayName})",
            )

            val finalRenewState = renewRunner.executeRenew(
                initialState = internalState.value.ecmRenew,
                selectedModel = internalState.value.selectedModel,
                currentEcuId = internalState.value.ecuId,
                currentTelemetry = internalState.value.telemetry,
                onProgress = { progressState ->
                    internalState.value = internalState.value.copy(ecmRenew = progressState)
                },
            )

            val clearedDtcs = finalRenewState.lastRenewSuccess == true
            internalState.value = internalState.value.copy(
                isBusy = false,
                activeDtcs = if (clearedDtcs) emptyList() else internalState.value.activeDtcs,
                storedDtcs = if (clearedDtcs) emptyList() else internalState.value.storedDtcs,
                statusBanner = finalRenewState.lastRenewMessage,
                ecmRenew = finalRenewState,
            )

            if (clearedDtcs) {
                val t = internalState.value.telemetry
                repository.saveSnapshot(
                    DiagnosticSnapshotEntity(
                        bikeModelName = internalState.value.selectedModel.displayName,
                        ecuId = internalState.value.ecuId ?: "ECM Honda PGM-FI",
                        rpm = t?.rpm,
                        tpsPercent = t?.tpsPercent,
                        tpsVoltage = t?.tpsVoltage,
                        ectCelsius = t?.ectCelsius,
                        batteryVoltage = t?.batteryVoltage,
                        injectorMs = t?.injectorMs,
                        dtcSummary = "Renew ECM: ${finalRenewState.selectedMode.shortTitle} (Sukses)",
                        rawHex = finalRenewState.ecuRawIdHex ?: t?.rawHex.orEmpty(),
                    )
                )
                startPostRenewCountdown()
            }
        }
    }

    private fun startPostRenewCountdown() {
        renewCountdownJob?.cancel()
        renewCountdownJob = viewModelScope.launch {
            var remaining = 10
            while (remaining > 0 && isActive) {
                internalState.value = internalState.value.copy(
                    ecmRenew = internalState.value.ecmRenew.copy(postRenewCountdownSec = remaining)
                )
                delay(1000L)
                remaining--
            }
            internalState.value = internalState.value.copy(
                ecmRenew = internalState.value.ecmRenew.copy(postRenewCountdownSec = 0)
            )
        }
    }

    private suspend fun transactFrame(
        request: ByteArray,
        note: String,
        timeoutMs: Int = 220,
        logToConsole: Boolean = true,
    ): ByteArray? {
        ftdiDriver.purgeRxBuffer()
        if (logToConsole) {
            appendLog(HexDirection.TX, HondaKLineProtocol.formatHex(request), note)
        }
        val writeRes = ftdiDriver.write(request)
        if (writeRes.isFailure) {
            val err = writeRes.exceptionOrNull()?.message ?: "Error TX"
            if (logToConsole) appendLog(HexDirection.SYS, "--", err)
            return null
        }

        val rawRx = ftdiDriver.readAvailable(timeoutMs = timeoutMs)
        if (rawRx.isEmpty()) {
            if (logToConsole) appendLog(HexDirection.RX, "(timeout)", "Tidak ada balasan dari K-Line")
            return null
        }
        val stripped = HondaKLineProtocol.stripEcho(request, rawRx)
        if (logToConsole) {
            val displayBytes = if (stripped.isNotEmpty()) stripped else rawRx
            val chkValid = HondaKLineProtocol.verifyChecksum(displayBytes)
            val chkNote = if (stripped.isEmpty()) "Echo saja" else if (chkValid) "Checksum OK" else "Frame mentah"
            appendLog(HexDirection.RX, HondaKLineProtocol.formatHex(displayBytes), chkNote)
        }
        return stripped.takeIf { it.isNotEmpty() }
    }

    private fun appendLog(direction: HexDirection, hex: String, note: String) {
        val entry = HexLogEntry(
            id = logIdGen.getAndIncrement(),
            timeLabel = timeFormat.format(Date()),
            direction = direction,
            payloadHex = hex,
            note = note,
        )
        val updated = (internalState.value.hexLogs + entry).takeLast(150)
        internalState.value = internalState.value.copy(hexLogs = updated)
    }
}
