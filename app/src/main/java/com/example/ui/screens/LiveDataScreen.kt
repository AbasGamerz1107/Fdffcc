package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Compress
import androidx.compose.material.icons.filled.ElectricBolt
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.protocol.EcuConnectionStage
import com.example.ui.ScannerUiState
import com.example.ui.components.StatusBadgePill
import com.example.ui.components.TachometerGauge
import com.example.ui.components.TelemetrySparkline
import com.example.ui.theme.DiagnosticAmber
import com.example.ui.theme.HealthyEmerald
import com.example.ui.theme.MonoMetricMedium
import com.example.ui.theme.TelemetryCyan
import java.util.Locale

private data class SensorTileModel(
    val title: String,
    val value: String,
    val unit: String,
    val subText: String,
    val icon: ImageVector,
    val accentColor: Color,
)

@Composable
fun LiveDataScreen(
    uiState: ScannerUiState,
    onTogglePolling: (Boolean) -> Unit,
    onSelectPollingInterval: (Long) -> Unit,
    onSaveSnapshot: () -> Unit,
    onGoToConnection: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val t = uiState.telemetry
    val isConnected = uiState.connectionStage == EcuConnectionStage.CONNECTED

    val tiles = listOf(
        SensorTileModel(
            title = "Tegangan Aki",
            value = t?.batteryVoltage?.let { String.format(Locale.US, "%.1f", it) } ?: "--",
            unit = "V",
            subText = when {
                t?.batteryVoltage == null -> "Menunggu ECM"
                t.batteryVoltage < 11.8f -> "Aki Lemah"
                t.batteryVoltage > 14.8f -> "Overcharge"
                else -> "Pengisian Normal"
            },
            icon = Icons.Filled.BatteryChargingFull,
            accentColor = HealthyEmerald,
        ),
        SensorTileModel(
            title = "Bukaan TPS",
            value = t?.tpsPercent?.let { String.format(Locale.US, "%.1f", it) } ?: "--",
            unit = "%",
            subText = t?.tpsVoltage?.let { String.format(Locale.US, "%.2f V", it) } ?: "Tegangan -- V",
            icon = Icons.Filled.Tune,
            accentColor = MaterialTheme.colorScheme.primary,
        ),
        SensorTileModel(
            title = "Suhu Mesin (ECT)",
            value = t?.ectCelsius?.toString() ?: "--",
            unit = "°C",
            subText = t?.ectVoltage?.let { String.format(Locale.US, "%.2f V", it) } ?: "Sensor EOT/ECT",
            icon = Icons.Filled.Thermostat,
            accentColor = DiagnosticAmber,
        ),
        SensorTileModel(
            title = "Suhu Udara (IAT)",
            value = t?.iatCelsius?.toString() ?: "--",
            unit = "°C",
            subText = t?.iatVoltage?.let { String.format(Locale.US, "%.2f V", it) } ?: "Intake Air",
            icon = Icons.Filled.Air,
            accentColor = TelemetryCyan,
        ),
        SensorTileModel(
            title = "Tekanan MAP",
            value = t?.mapKpa?.toString() ?: "--",
            unit = "kPa",
            subText = t?.mapVoltage?.let { String.format(Locale.US, "%.2f V", it) } ?: "Manifold Vacuum",
            icon = Icons.Filled.Compress,
            accentColor = TelemetryCyan,
        ),
        SensorTileModel(
            title = "Durasi Injektor",
            value = t?.injectorMs?.let { String.format(Locale.US, "%.2f", it) } ?: "--",
            unit = "ms",
            subText = "Pulse Width BBM",
            icon = Icons.Filled.LocalGasStation,
            accentColor = MaterialTheme.colorScheme.primary,
        ),
        SensorTileModel(
            title = "Waktu Pengapian",
            value = t?.ignitionDeg?.let { String.format(Locale.US, "%.1f", it) } ?: "--",
            unit = "°",
            subText = "Advance BTDC",
            icon = Icons.Filled.ElectricBolt,
            accentColor = DiagnosticAmber,
        ),
        SensorTileModel(
            title = "Sensor O2",
            value = t?.o2Voltage?.let { String.format(Locale.US, "%.2f", it) } ?: "--",
            unit = "V",
            subText = "Loop Campuran",
            icon = Icons.Filled.Sensors,
            accentColor = HealthyEmerald,
        ),
        SensorTileModel(
            title = "Katup IACV",
            value = t?.iacvSteps?.toString() ?: "--",
            unit = "step",
            subText = "Kontrol Idle",
            icon = Icons.Filled.Tune,
            accentColor = TelemetryCyan,
        ),
        SensorTileModel(
            title = "Kecepatan (VSS)",
            value = t?.speedKmh?.toString() ?: "--",
            unit = "km/h",
            subText = "Sensor Roda/Girboks",
            icon = Icons.Filled.Speed,
            accentColor = HealthyEmerald,
        ),
    )

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (!isConnected) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 820.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f)
                    ),
                    border = CardDefaults.outlinedCardBorder(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "ECU Belum Terhubung",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Pasang FTDI USB OTG dan jalankan Fast-Init pada tab Koneksi untuk melihat data sensor langsung.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Button(
                            onClick = onGoToConnection,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("goto_connection_button"),
                        ) {
                            Text("Koneksi")
                        }
                    }
                }
            }
        }

        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 820.dp),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = CardDefaults.outlinedCardBorder(),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(
                                text = uiState.selectedModel.displayName,
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                text = uiState.ecuId ?: "Siap membaca Table 0x%02X".format(uiState.selectedModel.primaryTableId),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        StatusBadgePill(
                            stage = uiState.connectionStage,
                            isPolling = uiState.isLivePolling,
                        )
                    }

                    TachometerGauge(rpm = t?.rpm)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedButton(
                            onClick = { onTogglePolling(!uiState.isLivePolling) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("toggle_polling_button"),
                        ) {
                            Icon(
                                imageVector = if (uiState.isLivePolling) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (uiState.isLivePolling) "Jeda Scan" else "Mulai Scan")
                        }

                        Button(
                            onClick = onSaveSnapshot,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("save_snapshot_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.BookmarkAdd,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(id = R.string.action_save_snapshot))
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Interval:",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        listOf(100L, 200L, 500L).forEach { ms ->
                            FilterChip(
                                selected = uiState.pollingIntervalMs == ms,
                                onClick = { onSelectPollingInterval(ms) },
                                label = { Text("${ms}ms", style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.height(48.dp),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    TelemetrySparkline(
                        rpmSamples = uiState.rpmHistory,
                        tpsSamples = uiState.tpsHistory,
                    )
                }
            }
        }

        // Responsive sensor grid
        item {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 820.dp)
            ) {
                val columns = if (maxWidth >= 600.dp) 3 else 2
                val rows = tiles.chunked(columns)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    rows.forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            rowItems.forEach { tile ->
                                SensorMetricCard(
                                    tile = tile,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            repeat(columns - rowItems.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        // Switch status flags
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 820.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                FlagStatusCard(
                    label = "Standar Samping",
                    status = when (t?.sideStandDown) {
                        null -> "--"
                        true -> "TURUN (Safety)"
                        false -> "NAIK (Siap)"
                    },
                    isNormal = t?.sideStandDown != true,
                    modifier = Modifier.weight(1f),
                )
                FlagStatusCard(
                    label = "Bank Angle Sensor",
                    status = when (t?.bankAngleOk) {
                        null -> "--"
                        true -> "NORMAL (Tegak)"
                        false -> "TERJATUH (Cut)"
                    },
                    isNormal = t?.bankAngleOk != false,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun SensorMetricCard(
    tile: SensorTileModel,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = CardDefaults.outlinedCardBorder(),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = tile.title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Icon(
                    imageVector = tile.icon,
                    contentDescription = tile.title,
                    tint = tile.accentColor,
                    modifier = Modifier.size(18.dp),
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = tile.value,
                    style = MonoMetricMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = tile.unit,
                    style = MaterialTheme.typography.labelMedium,
                    color = tile.accentColor,
                    modifier = Modifier.padding(bottom = 2.dp),
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = tile.subText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun FlagStatusCard(
    label: String,
    status: String,
    isNormal: Boolean,
    modifier: Modifier = Modifier,
) {
    val accent = if (status == "--") MaterialTheme.colorScheme.onSurfaceVariant else if (isNormal) HealthyEmerald else DiagnosticAmber
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
            .padding(12.dp),
    ) {
        Column {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Surface(
                color = accent.copy(alpha = 0.14f),
                shape = RoundedCornerShape(6.dp),
            ) {
                Text(
                    text = status,
                    style = MaterialTheme.typography.labelMedium,
                    color = accent,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }
    }
}
