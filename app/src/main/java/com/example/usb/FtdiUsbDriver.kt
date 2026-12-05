package com.example.usb

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbDeviceConnection
import android.hardware.usb.UsbEndpoint
import android.hardware.usb.UsbInterface
import android.hardware.usb.UsbManager
import android.os.Build
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

data class UsbDeviceSummary(
    val deviceId: Int,
    val deviceName: String,
    val productName: String,
    val manufacturerName: String,
    val vendorId: Int,
    val productId: Int,
    val isFtdi: Boolean,
    val hasPermission: Boolean,
    val usbDevice: UsbDevice,
) {
    val vidPidHex: String
        get() = "0x%04X:0x%04X".format(vendorId, productId)
}

/**
 * Native Android USB Host driver for FTDI USB-to-UART chips (FT232R, FT231X, FT232H, FT2232, etc.)
 * implementing FTDI SIO control transfers, fractional baud rate divisors (including 10400 bps
 * Honda K-Line), TX Break signaling for Fast-Init, and 2-byte modem status header stripping.
 */
class FtdiUsbDriver(private val context: Context) {

    companion object {
        const val FTDI_VENDOR_ID = 0x0403
        private val FTDI_PRODUCT_IDS = setOf(0x6001, 0x6010, 0x6011, 0x6014, 0x6015)

        private const val ACTION_USB_PERMISSION = "com.aistudio.hondascan.klinez.USB_PERMISSION"

        // FTDI SIO USB control request types & codes
        private const val USB_TYPE_VENDOR_OUT =
            UsbConstants.USB_TYPE_VENDOR or UsbConstants.USB_DIR_OUT // 0x40
        private const val SIO_RESET_REQUEST = 0x00
        private const val SIO_MODEM_CTRL_REQUEST = 0x01
        private const val SIO_SET_FLOW_CTRL_REQUEST = 0x02
        private const val SIO_SET_BAUD_RATE_REQUEST = 0x03
        private const val SIO_SET_DATA_REQUEST = 0x04
        private const val SIO_SET_LATENCY_TIMER_REQUEST = 0x09

        private const val SIO_RESET_SIO = 0x0000
        private const val SIO_RESET_PURGE_RX = 0x0001
        private const val SIO_RESET_PURGE_TX = 0x0002

        private const val SIO_SET_DTR_RTS_HIGH = 0x0303 // DTR=1, RTS=1 + masks
        private const val CONTROL_TIMEOUT_MS = 1000
        private const val FTDI_PACKET_SIZE = 64
        private const val FTDI_MODEM_HEADER_BYTES = 2
    }

    private val usbManager: UsbManager? =
        context.getSystemService(Context.USB_SERVICE) as? UsbManager

    private val ioMutex = Mutex()
    private var connection: UsbDeviceConnection? = null
    private var usbInterface: UsbInterface? = null
    private var readEndpoint: UsbEndpoint? = null
    private var writeEndpoint: UsbEndpoint? = null
    private var activeDevice: UsbDevice? = null

    private val _usbHostSupported = MutableStateFlow(
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_USB_HOST)
    )
    val usbHostSupported: StateFlow<Boolean> = _usbHostSupported.asStateFlow()

    private val _attachedDevices = MutableStateFlow<List<UsbDeviceSummary>>(emptyList())
    val attachedDevices: StateFlow<List<UsbDeviceSummary>> = _attachedDevices.asStateFlow()

    private val _connectedDevice = MutableStateFlow<UsbDeviceSummary?>(null)
    val connectedDevice: StateFlow<UsbDeviceSummary?> = _connectedDevice.asStateFlow()

    private val _lastDriverMessage = MutableStateFlow<String?>(null)
    val lastDriverMessage: StateFlow<String?> = _lastDriverMessage.asStateFlow()

    private var receiverRegistered = false

    private val usbReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            when (intent?.action) {
                ACTION_USB_PERMISSION -> {
                    val granted = intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false)
                    val device = getParcelableDevice(intent)
                    _lastDriverMessage.value = if (granted && device != null) {
                        "Izin USB diberikan untuk ${device.productName ?: "FTDI"}"
                    } else {
                        "Izin akses USB ditolak oleh pengguna"
                    }
                    refreshDevices()
                }
                UsbManager.ACTION_USB_DEVICE_ATTACHED -> {
                    _lastDriverMessage.value = "Perangkat USB OTG terpasang"
                    refreshDevices()
                }
                UsbManager.ACTION_USB_DEVICE_DETACHED -> {
                    val detached = getParcelableDevice(intent)
                    if (detached != null && detached.deviceId == activeDevice?.deviceId) {
                        closeSync()
                    }
                    _lastDriverMessage.value = "Perangkat USB OTG dilepas"
                    refreshDevices()
                }
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun getParcelableDevice(intent: Intent): UsbDevice? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(UsbManager.EXTRA_DEVICE, UsbDevice::class.java)
        } else {
            intent.getParcelableExtra(UsbManager.EXTRA_DEVICE)
        }
    }

    fun registerReceiver() {
        if (receiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(ACTION_USB_PERMISSION)
            addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED)
            addAction(UsbManager.ACTION_USB_DEVICE_DETACHED)
        }
        ContextCompat.registerReceiver(
            context,
            usbReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        receiverRegistered = true
        refreshDevices()
    }

    fun unregisterReceiver() {
        if (!receiverRegistered) return
        runCatching { context.unregisterReceiver(usbReceiver) }
        receiverRegistered = false
    }

    fun refreshDevices(): List<UsbDeviceSummary> {
        val manager = usbManager
        if (manager == null) {
            _attachedDevices.value = emptyList()
            return emptyList()
        }
        val list = manager.deviceList.values.map { device ->
            val isFtdi = device.vendorId == FTDI_VENDOR_ID &&
                (device.productId in FTDI_PRODUCT_IDS || device.vendorId == FTDI_VENDOR_ID)
            UsbDeviceSummary(
                deviceId = device.deviceId,
                deviceName = device.deviceName,
                productName = device.productName?.takeIf { it.isNotBlank() }
                    ?: if (isFtdi) "FTDI USB Serial" else "Perangkat USB",
                manufacturerName = device.manufacturerName?.takeIf { it.isNotBlank() }
                    ?: if (isFtdi) "FTDI" else "Tidak diketahui",
                vendorId = device.vendorId,
                productId = device.productId,
                isFtdi = isFtdi,
                hasPermission = manager.hasPermission(device),
                usbDevice = device,
            )
        }.sortedByDescending { it.isFtdi }

        _attachedDevices.value = list
        return list
    }

    fun requestPermission(device: UsbDevice) {
        val manager = usbManager ?: return
        val explicitIntent = Intent(ACTION_USB_PERMISSION).apply {
            setPackage(context.packageName)
        }
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        val pendingIntent = PendingIntent.getBroadcast(context, device.deviceId, explicitIntent, flags)
        manager.requestPermission(device, pendingIntent)
    }

    suspend fun openDevice(summary: UsbDeviceSummary, baudRate: Int): Result<Unit> =
        withContext(Dispatchers.IO) {
            ioMutex.withLock {
                val manager = usbManager
                    ?: return@withLock Result.failure(IllegalStateException("Layanan USB Host tidak tersedia"))

                if (!manager.hasPermission(summary.usbDevice)) {
                    return@withLock Result.failure(SecurityException("Izin USB belum diberikan"))
                }

                closeInternal()

                val device = summary.usbDevice
                if (device.interfaceCount == 0) {
                    return@withLock Result.failure(IllegalStateException("Interface USB tidak ditemukan"))
                }

                val iface = device.getInterface(0)
                var bulkIn: UsbEndpoint? = null
                var bulkOut: UsbEndpoint? = null
                for (i in 0 until iface.endpointCount) {
                    val ep = iface.getEndpoint(i)
                    if (ep.type == UsbConstants.USB_ENDPOINT_XFER_BULK) {
                        if (ep.direction == UsbConstants.USB_DIR_IN) {
                            bulkIn = ep
                        } else if (ep.direction == UsbConstants.USB_DIR_OUT) {
                            bulkOut = ep
                        }
                    }
                }

                if (bulkIn == null || bulkOut == null) {
                    return@withLock Result.failure(
                        IllegalStateException("Endpoint Bulk IN/OUT FTDI tidak lengkap")
                    )
                }

                val conn = manager.openDevice(device)
                    ?: return@withLock Result.failure(
                        IllegalStateException("Gagal membuka koneksi ke perangkat USB")
                    )

                if (!conn.claimInterface(iface, true)) {
                    conn.close()
                    return@withLock Result.failure(
                        IllegalStateException("Gagal mengklaim interface FTDI")
                    )
                }

                connection = conn
                usbInterface = iface
                readEndpoint = bulkIn
                writeEndpoint = bulkOut
                activeDevice = device

                // Initialize FTDI SIO parameters
                val initResult = configureFtdiPort(conn, baudRate)
                if (initResult.isFailure) {
                    closeInternal()
                    return@withLock initResult
                }

                _connectedDevice.value = summary.copy(hasPermission = true)
                _lastDriverMessage.value = "Port FTDI terbuka (${baudRate} bps, 8N1)"
                Result.success(Unit)
            }
        }

    private fun configureFtdiPort(conn: UsbDeviceConnection, baudRate: Int): Result<Unit> {
        fun ctrl(request: Int, value: Int, index: Int = 0): Boolean {
            return conn.controlTransfer(
                USB_TYPE_VENDOR_OUT,
                request,
                value,
                index,
                null,
                0,
                CONTROL_TIMEOUT_MS
            ) >= 0
        }

        if (!ctrl(SIO_RESET_REQUEST, SIO_RESET_SIO)) {
            return Result.failure(IllegalStateException("Gagal reset chip FTDI"))
        }
        ctrl(SIO_RESET_REQUEST, SIO_RESET_PURGE_RX)
        ctrl(SIO_RESET_REQUEST, SIO_RESET_PURGE_TX)
        ctrl(SIO_SET_FLOW_CTRL_REQUEST, 0x0000, 0)
        ctrl(SIO_MODEM_CTRL_REQUEST, SIO_SET_DTR_RTS_HIGH)
        ctrl(SIO_SET_LATENCY_TIMER_REQUEST, 2)
        ctrl(SIO_SET_DATA_REQUEST, 8) // 8 data bits, no parity, 1 stop bit

        val (baudValue, baudIndex) = encodeFtdiBaudRate(baudRate)
        if (!ctrl(SIO_SET_BAUD_RATE_REQUEST, baudValue, baudIndex)) {
            return Result.failure(IllegalStateException("Gagal mengatur baud rate $baudRate bps"))
        }
        return Result.success(Unit)
    }

    /**
     * Encodes baud rate into FTDI FT232R/FT-X (value, index) divisor format.
     * Supports 10400 bps (Honda K-Line), 9600 bps, 38400 bps, 115200 bps, etc.
     */
    internal fun encodeFtdiBaudRate(baudRate: Int): Pair<Int, Int> {
        val fracCode = intArrayOf(0, 3, 2, 4, 1, 5, 6, 7)
        val baseClock = 3_000_000
        val divisor8 = (baseClock * 8 + baudRate / 2) / baudRate
        val integerPart = divisor8 / 8
        val fracPart = divisor8 % 8
        val encodedFrac = fracCode[fracPart]
        val value = (integerPart and 0x3FFF) or ((encodedFrac and 0x03) shl 14)
        val index = (encodedFrac shr 2) and 0x01
        return value to index
    }

    suspend fun setBaudRate(baudRate: Int): Result<Unit> = withContext(Dispatchers.IO) {
        ioMutex.withLock {
            val conn = connection
                ?: return@withLock Result.failure(IllegalStateException("FTDI belum terhubung"))
            val (value, index) = encodeFtdiBaudRate(baudRate)
            val rc = conn.controlTransfer(
                USB_TYPE_VENDOR_OUT,
                SIO_SET_BAUD_RATE_REQUEST,
                value,
                index,
                null,
                0,
                CONTROL_TIMEOUT_MS
            )
            if (rc >= 0) Result.success(Unit)
            else Result.failure(IllegalStateException("Gagal ubah baud rate ke $baudRate"))
        }
    }

    /**
     * Generates Honda K-Line Fast-Init Wakeup pulse:
     * 70 ms TX Break LOW followed by 130 ms TX IDLE HIGH.
     */
    suspend fun sendFastInitPulse(lowMs: Long = 70L, highMs: Long = 130L): Result<Unit> =
        withContext(Dispatchers.IO) {
            ioMutex.withLock {
                val conn = connection
                    ?: return@withLock Result.failure(IllegalStateException("FTDI belum terhubung"))
                // Purge buffers before wakeup
                conn.controlTransfer(USB_TYPE_VENDOR_OUT, SIO_RESET_REQUEST, SIO_RESET_PURGE_RX, 0, null, 0, CONTROL_TIMEOUT_MS)
                conn.controlTransfer(USB_TYPE_VENDOR_OUT, SIO_RESET_REQUEST, SIO_RESET_PURGE_TX, 0, null, 0, CONTROL_TIMEOUT_MS)

                // Break ON (bit 14 set on 8N1 -> 0x4008)
                val onRc = conn.controlTransfer(
                    USB_TYPE_VENDOR_OUT,
                    SIO_SET_DATA_REQUEST,
                    8 or (1 shl 14),
                    0,
                    null,
                    0,
                    CONTROL_TIMEOUT_MS
                )
                if (onRc < 0) {
                    return@withLock Result.failure(IllegalStateException("Gagal mengirim sinyal Break LOW"))
                }
                delay(lowMs)

                // Break OFF (8N1 -> 0x0008)
                val offRc = conn.controlTransfer(
                    USB_TYPE_VENDOR_OUT,
                    SIO_SET_DATA_REQUEST,
                    8,
                    0,
                    null,
                    0,
                    CONTROL_TIMEOUT_MS
                )
                if (offRc < 0) {
                    return@withLock Result.failure(IllegalStateException("Gagal melepas sinyal Break HIGH"))
                }
                delay(highMs)
                Result.success(Unit)
            }
        }

    suspend fun purgeRxBuffer() = withContext(Dispatchers.IO) {
        ioMutex.withLock {
            connection?.controlTransfer(
                USB_TYPE_VENDOR_OUT,
                SIO_RESET_REQUEST,
                SIO_RESET_PURGE_RX,
                0,
                null,
                0,
                CONTROL_TIMEOUT_MS
            )
        }
    }

    suspend fun write(data: ByteArray, timeoutMs: Int = 500): Result<Int> =
        withContext(Dispatchers.IO) {
            ioMutex.withLock {
                val conn = connection
                    ?: return@withLock Result.failure(IllegalStateException("FTDI belum terhubung"))
                val ep = writeEndpoint
                    ?: return@withLock Result.failure(IllegalStateException("Write endpoint tidak tersedia"))
                val written = conn.bulkTransfer(ep, data, data.size, timeoutMs)
                if (written < 0) {
                    Result.failure(IllegalStateException("Gagal menulis data ke FTDI"))
                } else {
                    Result.success(written)
                }
            }
        }

    /**
     * Reads bytes from FTDI bulk IN endpoint within [timeoutMs], automatically stripping
     * the 2-byte FTDI modem/line status prefix from every 64-byte USB packet.
     */
    suspend fun readAvailable(timeoutMs: Int = 220, maxBytes: Int = 256): ByteArray =
        withContext(Dispatchers.IO) {
            ioMutex.withLock {
                val conn = connection ?: return@withLock ByteArray(0)
                val ep = readEndpoint ?: return@withLock ByteArray(0)
                val packetSize = ep.maxPacketSize.coerceAtLeast(FTDI_PACKET_SIZE)
                val rawBuf = ByteArray(packetSize)
                val collected = ArrayList<Byte>()
                val deadline = System.currentTimeMillis() + timeoutMs

                while (System.currentTimeMillis() < deadline && collected.size < maxBytes) {
                    val remaining = (deadline - System.currentTimeMillis()).toInt().coerceIn(20, 120)
                    val len = conn.bulkTransfer(ep, rawBuf, rawBuf.size, remaining)
                    if (len > FTDI_MODEM_HEADER_BYTES) {
                        var offset = 0
                        while (offset < len) {
                            val chunkEnd = minOf(offset + packetSize, len)
                            val payloadStart = offset + FTDI_MODEM_HEADER_BYTES
                            if (payloadStart < chunkEnd) {
                                for (i in payloadStart until chunkEnd) {
                                    collected.add(rawBuf[i])
                                }
                            }
                            offset += packetSize
                        }
                        // Give short inter-byte gap for trailing bytes of a K-Line frame
                        if (collected.size >= 4) {
                            delay(15)
                        }
                    } else if (collected.isNotEmpty()) {
                        break
                    }
                }
                collected.toByteArray()
            }
        }

    fun isOpen(): Boolean = connection != null

    suspend fun close() = withContext(Dispatchers.IO) {
        ioMutex.withLock {
            closeInternal()
        }
    }

    private fun closeSync() {
        closeInternal()
    }

    private fun closeInternal() {
        runCatching {
            usbInterface?.let { iface -> connection?.releaseInterface(iface) }
            connection?.close()
        }
        connection = null
        usbInterface = null
        readEndpoint = null
        writeEndpoint = null
        activeDevice = null
        _connectedDevice.value = null
    }
}
