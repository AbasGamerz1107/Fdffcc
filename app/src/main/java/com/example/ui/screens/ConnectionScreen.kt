package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cable
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DirectionsBike
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Power
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.protocol.EcuConnectionStage
import com.example.protocol.HondaBikeModel
import com.example.ui.ScannerUiState
import com.example.ui.components.StatusBadgePill
import com.example.ui.theme.DiagnosticAmber
import com.example.ui.theme.HealthyEmerald
import com.example.ui.theme.HondaCrimson
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.TelemetryCyan
import com.example.usb.UsbDeviceSummary

@Composable
fun ConnectionScreen(
    uiState: ScannerUiState,
    onScanUsb: () -> Unit,
    onSelectDevice: (UsbDeviceSummary) -> Unit,
    onRequestPermission: (UsbDeviceSummary) -> Unit,
    onSelectModel: (HondaBikeModel) -> Unit,
    onSelectBaudRate: (Int) -> Unit,
    onConnectEcu: () -> Unit,
    onDisconnectEcu: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isPortOpen = uiState.connectionStage != EcuConnectionStage.DISCONNECTED &&
        uiState.connectionStage != EcuConnectionStage.USB_READY

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        item {
            HeroBannerCard(
                uiState = uiState,
                modifier = Modifier.widthIn(max = 760.dp),
            )
        }

        item {
            UsbOtgAdapterCard(
                uiState = uiState,
                onScanUsb = onScanUsb,
                onSelectDevice = onSelectDevice,
                onRequestPermission = onRequestPermission,
                modifier = Modifier.widthIn(max = 760.dp),
            )
        }

        item {
            BikeAndProtocolCard(
                uiState = uiState,
                onSelectModel = onSelectModel,
                onSelectBaudRate = onSelectBaudRate,
                modifier = Modifier.widthIn(max = 760.dp),
            )
        }

        item {
            HandshakeControlCard(
                uiState = uiState,
                isPortOpen = isPortOpen,
                onConnectEcu = onConnectEcu,
                onDisconnectEcu = onDisconnectEcu,
                modifier = Modifier.widthIn(max = 760.dp),
            )
        }

        item {
            HondaDlcPinoutGuideCard(
                modifier = Modifier.widthIn(max = 760.dp),
            )
        }
    }
}

@Composable
private fun HeroBannerCard(
    uiState: ScannerUiState,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = CardDefaults.outlinedCardBorder(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(176.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_honda_dlc_hero),
                contentDescription = stringResource(id = R.string.desc_app_hero),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.background.copy(alpha = 0.25f),
                                MaterialTheme.colorScheme.background.copy(alpha = 0.92f),
                            )
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
                        shape = RoundedCornerShape(8.dp),
                    ) {
                        Text(
                            text = "PGM-FI K-LINE",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                    StatusBadgePill(
                        stage = uiState.connectionStage,
                        isPolling = uiState.isLivePolling,
                    )
                }

                Column {
                    Text(
                        text = stringResource(id = R.string.app_name),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = uiState.ecuId?.let { "ECM: $it" }
                            ?: "Komunikasi FTDI USB Serial • ISO 9141 (${uiState.selectedBaudRate} bps)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
            }
        }
    }
}

@Composable
private fun UsbOtgAdapterCard(
    uiState: ScannerUiState,
    onScanUsb: () -> Unit,
    onSelectDevice: (UsbDeviceSummary) -> Unit,
    onRequestPermission: (UsbDeviceSummary) -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = CardDefaults.outlinedCardBorder(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Usb,
                        contentDescription = stringResource(id = R.string.desc_usb_icon),
                        tint = MaterialTheme.colorScheme.secondary,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "Perangkat USB OTG & FTDI",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = if (uiState.usbHostSupported) {
                                "USB Host Android Aktif"
                            } else {
                                "Perangkat tidak mendukung USB Host OTG"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (uiState.usbHostSupported) HealthyEmerald else DiagnosticAmber,
                        )
                    }
                }

                OutlinedButton(
                    onClick = onScanUsb,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("scan_usb_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "Pindai USB",
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Pindai")
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (uiState.attachedDevices.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
                        .padding(14.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Cable,
                            contentDescription = "Kabel OTG",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Belum ada adapter FTDI terdeteksi. Hubungkan kabel USB OTG dan modul FT232R/FT231X ke port USB ponsel.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    uiState.attachedDevices.forEach { device ->
                        val isSelected = uiState.selectedDevice?.deviceId == device.deviceId
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (isSelected) {
                                        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.35f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                    }
                                )
                                .border(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) TelemetryCyan else MaterialTheme.colorScheme.outline,
                                    shape = RoundedCornerShape(12.dp),
                                )
                                .clickable { onSelectDevice(device) }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = device.productName,
                                        style = MaterialTheme.typography.titleSmall,
                                    )
                                    if (device.isFtdi) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Surface(
                                            color = HealthyEmerald.copy(alpha = 0.16f),
                                            shape = RoundedCornerShape(6.dp),
                                        ) {
                                            Text(
                                                text = "FTDI",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = HealthyEmerald,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = "${device.manufacturerName} • ${device.vidPidHex}",
                                    style = MonoCodeStyle,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }

                            if (device.hasPermission) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = "Izin diberikan",
                                        tint = HealthyEmerald,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Izin OK",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = HealthyEmerald,
                                    )
                                }
                            } else {
                                Button(
                                    onClick = { onRequestPermission(device) },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("grant_usb_permission_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Security,
                                        contentDescription = "Minta Izin USB",
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Beri Izin")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BikeAndProtocolCard(
    uiState: ScannerUiState,
    onSelectModel: (HondaBikeModel) -> Unit,
    onSelectBaudRate: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = CardDefaults.outlinedCardBorder(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.DirectionsBike,
                    contentDescription = "Pilih Tipe Motor Honda",
                    tint = MaterialTheme.colorScheme.primary,
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Profil Motor Honda & Baud Rate",
                    style = MaterialTheme.typography.titleMedium,
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                HondaBikeModel.entries.forEach { model ->
                    val selected = uiState.selectedModel == model
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectModel(model) },
                        label = {
                            Text(
                                text = model.displayName,
                                style = MaterialTheme.typography.labelMedium,
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                        modifier = Modifier.height(48.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = uiState.selectedModel.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.Speed,
                    contentDescription = "Baud Rate",
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Kecepatan Serial FTDI",
                    style = MaterialTheme.typography.titleSmall,
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(10400 to "10400 bps\n(K-Line)", 9600 to "9600 bps\n(Alt)", 38400 to "38400 bps\n(Bridge)")
                    .forEach { (baud, label) ->
                        val selected = uiState.selectedBaudRate == baud
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectBaudRate(baud) },
                            label = {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                        )
                    }
            }
        }
    }
}

@Composable
private fun HandshakeControlCard(
    uiState: ScannerUiState,
    isPortOpen: Boolean,
    onConnectEcu: () -> Unit,
    onDisconnectEcu: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = CardDefaults.outlinedCardBorder(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Memory,
                        contentDescription = stringResource(id = R.string.desc_ecu_icon),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Inisialisasi K-Line ECM",
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
                if (uiState.isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // 4-step pipeline indicators
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                HandshakeStepChip(
                    label = "1. USB",
                    active = uiState.selectedDevice?.hasPermission == true || isPortOpen,
                    modifier = Modifier.weight(1f),
                )
                HandshakeStepChip(
                    label = "2. FTDI",
                    active = uiState.connectionStage.ordinal >= EcuConnectionStage.FTDI_OPENED.ordinal,
                    modifier = Modifier.weight(1f),
                )
                HandshakeStepChip(
                    label = "3. Wakeup",
                    active = uiState.connectionStage.ordinal >= EcuConnectionStage.FAST_INIT_WAKEUP.ordinal,
                    modifier = Modifier.weight(1f),
                )
                HandshakeStepChip(
                    label = "4. ECM",
                    active = uiState.connectionStage == EcuConnectionStage.CONNECTED,
                    modifier = Modifier.weight(1f),
                )
            }

            AnimatedVisibility(visible = !uiState.statusBanner.isNullOrBlank()) {
                Column {
                    Spacer(modifier = Modifier.height(12.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Info,
                                contentDescription = "Info status",
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = uiState.statusBanner.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (isPortOpen) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = onConnectEcu,
                        enabled = !uiState.isBusy,
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("retry_init_button"),
                    ) {
                        Icon(imageVector = Icons.Filled.Refresh, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Ulang Fast-Init")
                    }
                    OutlinedButton(
                        onClick = onDisconnectEcu,
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("disconnect_ecu_button"),
                    ) {
                        Icon(imageVector = Icons.Filled.LinkOff, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Putuskan")
                    }
                }
            } else {
                Button(
                    onClick = onConnectEcu,
                    enabled = !uiState.isBusy,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("connect_ecu_button"),
                ) {
                    Icon(imageVector = Icons.Filled.Power, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(id = R.string.action_connect_ecu),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}

@Composable
private fun HandshakeStepChip(
    label: String,
    active: Boolean,
    modifier: Modifier = Modifier,
) {
    val bg = if (active) HealthyEmerald.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant
    val fg = if (active) HealthyEmerald else MaterialTheme.colorScheme.onSurfaceVariant
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .border(1.dp, fg.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun HondaDlcPinoutGuideCard(modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = CardDefaults.outlinedCardBorder(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Skema Pinout DLC 4-Pin Honda -> FTDI",
                style = MaterialTheme.typography.titleMedium,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Gunakan rangkaian transceiver K-Line (L9637D / LM393 / dual transistor) antara TX/RX FTDI (5V) dan pin K-Line motor (12V).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(12.dp))

            PinoutRow(
                pin = "Pin 1",
                wireColor = Color(0xFF22C55E),
                wireName = "Hijau (GND)",
                mapping = "Massa Aki -> GND FTDI & IC K-Line",
            )
            Spacer(modifier = Modifier.height(8.dp))
            PinoutRow(
                pin = "Pin 2",
                wireColor = Color(0xFFF97316),
                wireName = "Oranye / Putih (K-Line)",
                mapping = "Data 10400 bps -> Pin K-Line -> TX & RX FTDI",
            )
            Spacer(modifier = Modifier.height(8.dp))
            PinoutRow(
                pin = "Pin 3",
                wireColor = HondaCrimson,
                wireName = "Hitam / Coklat (+12V)",
                mapping = "Tegangan Kontak ON -> VBAT Transceiver",
            )
            Spacer(modifier = Modifier.height(8.dp))
            PinoutRow(
                pin = "Pin 4",
                wireColor = Color(0xFF94A3B8),
                wireName = "Coklat / Kuning (SCS)",
                mapping = "Tidak disambung (khusus jumper manual)",
            )
        }
    }
}

@Composable
private fun PinoutRow(
    pin: String,
    wireColor: Color,
    wireName: String,
    mapping: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(12.dp)
                .clip(CircleShape)
                .background(wireColor)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = pin,
            style = MonoCodeStyle,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.width(48.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = wireName,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = mapping,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
