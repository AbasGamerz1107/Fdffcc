package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.DiagnosticSnapshotEntity
import com.example.protocol.HexDirection
import com.example.protocol.HexLogEntry
import com.example.protocol.HondaKLineProtocol
import com.example.ui.ScannerUiState
import com.example.ui.theme.DiagnosticAmber
import com.example.ui.theme.HealthyEmerald
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.TelemetryCyan
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun TerminalHistoryScreen(
    uiState: ScannerUiState,
    onSendCustomHex: (String, Boolean) -> Unit,
    onSendQuickCommand: (String, ByteArray) -> Unit,
    onClearHexLogs: () -> Unit,
    onDeleteSnapshot: (Long) -> Unit,
    onClearSnapshots: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Hex Terminal, 1 = History

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 820.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            FilterChip(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                leadingIcon = {
                    Icon(Icons.Filled.Terminal, contentDescription = null, modifier = Modifier.size(18.dp))
                },
                label = { Text("Terminal Hex FTDI") },
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("tab_hex_terminal"),
            )
            FilterChip(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                leadingIcon = {
                    Icon(Icons.Filled.History, contentDescription = null, modifier = Modifier.size(18.dp))
                },
                label = { Text("Riwayat (${uiState.savedSnapshots.size})") },
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("tab_scan_history"),
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (selectedTab == 0) {
            HexTerminalPane(
                uiState = uiState,
                onSendCustomHex = onSendCustomHex,
                onSendQuickCommand = onSendQuickCommand,
                onClearHexLogs = onClearHexLogs,
                modifier = Modifier.widthIn(max = 820.dp),
            )
        } else {
            HistoryPane(
                snapshots = uiState.savedSnapshots,
                onDeleteSnapshot = onDeleteSnapshot,
                onClearSnapshots = onClearSnapshots,
                modifier = Modifier.widthIn(max = 820.dp),
            )
        }
    }
}

@Composable
private fun HexTerminalPane(
    uiState: ScannerUiState,
    onSendCustomHex: (String, Boolean) -> Unit,
    onSendQuickCommand: (String, ByteArray) -> Unit,
    onClearHexLogs: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var hexInput by remember { mutableStateOf("72 05 71 11") }
    var autoChecksum by remember { mutableStateOf(true) }

    Column(modifier = modifier.fillMaxSize()) {
        Card(
            modifier = Modifier.fillMaxWidth(),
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
                        text = "Kirim Frame K-Line / Uji Loopback",
                        style = MaterialTheme.typography.titleSmall,
                    )
                    TextButton(onClick = onClearHexLogs) {
                        Icon(Icons.Filled.CleaningServices, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Bersihkan")
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AssistChip(
                        onClick = { onSendQuickCommand("Wakeup", HondaKLineProtocol.buildWakeupFrame()) },
                        label = { Text("Wakeup FE 04 72", style = MonoCodeStyle) },
                    )
                    AssistChip(
                        onClick = { onSendQuickCommand("Init Sesi", HondaKLineProtocol.buildInitSessionFrame()) },
                        label = { Text("Init 72 05 00 F0", style = MonoCodeStyle) },
                    )
                    AssistChip(
                        onClick = { onSendQuickCommand("ECU ID", HondaKLineProtocol.buildReadEcuIdFrame()) },
                        label = { Text("ID 72 05 71 00", style = MonoCodeStyle) },
                    )
                    AssistChip(
                        onClick = { onSendQuickCommand("Table 0x11", HondaKLineProtocol.buildReadTableFrame(0x11)) },
                        label = { Text("Data 72 05 71 11", style = MonoCodeStyle) },
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = hexInput,
                        onValueChange = { hexInput = it.uppercase() },
                        label = { Text("Byte Hex (spasi)") },
                        singleLine = true,
                        textStyle = MonoCodeStyle,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("hex_command_input"),
                    )
                    Button(
                        onClick = { onSendCustomHex(hexInput, autoChecksum) },
                        modifier = Modifier
                            .height(54.dp)
                            .testTag("send_hex_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Kirim Hex")
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = autoChecksum,
                        onCheckedChange = { autoChecksum = it },
                    )
                    Text(
                        text = "Tambahkan Checksum Honda K-Line otomatis",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            shape = MaterialTheme.shapes.medium,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = CardDefaults.outlinedCardBorder(),
        ) {
            if (uiState.hexLogs.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Terminal,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(36.dp),
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Log komunikasi serial FTDI TX/RX akan tampil di sini secara real-time.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    reverseLayout = true,
                ) {
                    items(uiState.hexLogs.asReversed(), key = { it.id }) { log ->
                        HexLogRow(log)
                    }
                }
            }
        }
    }
}

@Composable
private fun HexLogRow(log: HexLogEntry) {
    val dirColor = when (log.direction) {
        HexDirection.TX -> TelemetryCyan
        HexDirection.RX -> HealthyEmerald
        HexDirection.SYS -> DiagnosticAmber
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                RoundedCornerShape(8.dp),
            )
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            color = dirColor.copy(alpha = 0.16f),
            shape = RoundedCornerShape(6.dp),
        ) {
            Text(
                text = log.direction.name,
                style = MonoCodeStyle,
                color = dirColor,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = log.payloadHex,
                style = MonoCodeStyle,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "${log.timeLabel} • ${log.note}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun HistoryPane(
    snapshots: List<DiagnosticSnapshotEntity>,
    onDeleteSnapshot: (Long) -> Unit,
    onClearSnapshots: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dateFmt = remember { SimpleDateFormat("dd MMM yyyy • HH:mm", Locale.getDefault()) }

    Column(modifier = modifier.fillMaxSize()) {
        if (snapshots.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(onClick = onClearSnapshots) {
                    Text("Hapus Semua Riwayat")
                }
            }
        }

        if (snapshots.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = CardDefaults.outlinedCardBorder(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        imageVector = Icons.Filled.History,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(36.dp),
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Belum ada snapshot diagnosa tersimpan",
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Gunakan tombol 'Simpan Snapshot' pada tab Live Data untuk mencatat kondisi sensor motor.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(snapshots, key = { it.id }) { snap ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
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
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = snap.bikeModelName,
                                        style = MaterialTheme.typography.titleSmall,
                                    )
                                    Text(
                                        text = "${dateFmt.format(Date(snap.timestampMs))} • ${snap.ecuId}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                IconButton(onClick = { onDeleteSnapshot(snap.id) }) {
                                    Icon(
                                        imageVector = Icons.Filled.DeleteOutline,
                                        contentDescription = "Hapus snapshot",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "RPM: ${snap.rpm ?: "--"} | TPS: ${snap.tpsPercent?.let { "%.1f%%".format(it) } ?: "--"} | ECT: ${snap.ectCelsius ?: "--"}°C | Aki: ${snap.batteryVoltage?.let { "%.1fV".format(it) } ?: "--"}",
                                style = MonoCodeStyle,
                                color = MaterialTheme.colorScheme.secondary,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "DTC: ${snap.dtcSummary}",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (snap.dtcSummary.startsWith("Bersih")) HealthyEmerald else DiagnosticAmber,
                            )
                        }
                    }
                }
            }
        }
    }
}
