package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.protocol.EcmRenewMode
import com.example.protocol.EcuConnectionStage
import com.example.protocol.HondaEcmCatalog
import com.example.protocol.HondaEcuVendor
import com.example.protocol.RenewStepItem
import com.example.protocol.RenewStepStatus
import com.example.ui.ScannerUiState
import com.example.ui.theme.DiagnosticAmber
import com.example.ui.theme.HealthyEmerald
import com.example.ui.theme.HondaCrimson
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.MonoMetricMedium
import com.example.ui.theme.TelemetryCyan

@Composable
fun RenewEcmScreen(
    uiState: ScannerUiState,
    onSelectVendor: (HondaEcuVendor) -> Unit,
    onSelectMode: (EcmRenewMode) -> Unit,
    onReadEcmId: () -> Unit,
    onRunPreCheck: () -> Unit,
    onStartRenew: () -> Unit,
    onResetRenewStatus: () -> Unit,
    onGoToConnection: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showConfirmDialog by remember { mutableStateOf(false) }
    val renewState = uiState.ecmRenew
    val isConnected = uiState.connectionStage == EcuConnectionStage.CONNECTED
    val isPortReady = uiState.connectedDevice != null
    val family = remember(uiState.ecuId, uiState.selectedModel) {
        HondaEcmCatalog.identify(uiState.ecuId, uiState.selectedModel)
    }

    if (showConfirmDialog) {
        RenewConfirmDialog(
            mode = renewState.selectedMode,
            vendor = renewState.selectedVendor,
            modelName = uiState.selectedModel.displayName,
            onConfirm = {
                showConfirmDialog = false
                onStartRenew()
            },
            onDismiss = { showConfirmDialog = false },
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (!isPortReady) {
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
                                text = "Adapter FTDI OTG Belum Terbuka",
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Text(
                                text = "Hubungkan kabel OTG + FTDI K-Line di tab Koneksi dengan kunci kontak ON sebelum eksekusi Renew ECM.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Button(
                            onClick = onGoToConnection,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("renew_goto_connection_button"),
                        ) {
                            Text("Koneksi")
                        }
                    }
                }
            }
        }

        // ECM Summary & Safety Pre-Check Card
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
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Surface(
                                color = HondaCrimson.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AutoFixHigh,
                                    contentDescription = "Ikon Renew ECM Honda",
                                    tint = HondaCrimson,
                                    modifier = Modifier.padding(10.dp),
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Renew ECM Honda PGM-FI",
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Text(
                                    text = "${uiState.selectedModel.displayName} • ${uiState.ecuId ?: (renewState.detectedPartPrefix ?: "Siap Scan ID")}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Surface(
                            color = (if (isConnected) HealthyEmerald else DiagnosticAmber).copy(alpha = 0.16f),
                            shape = RoundedCornerShape(20.dp),
                        ) {
                            Text(
                                text = if (isConnected) "ECM SIAP" else if (isPortReady) "PORT SIAP" else "STANDBY",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isConnected) HealthyEmerald else DiagnosticAmber,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SafetyChip(
                            icon = Icons.Filled.Memory,
                            label = "Vendor: ${renewState.detectedVendorName ?: family?.vendor?.displayName ?: "Auto"}",
                            tint = TelemetryCyan,
                        )
                        SafetyChip(
                            icon = Icons.Filled.Key,
                            label = if ((renewState.smartKeyReady ?: family?.supportsSmartKey) == true) "Support Smart Key" else "PGM-FI Standar",
                            tint = DiagnosticAmber,
                        )
                        SafetyChip(
                            icon = Icons.Filled.PowerSettingsNew,
                            label = when (renewState.preCheckEngineOffOk) {
                                true -> "Mesin Mati (Aman)"
                                false -> "Mesin Hidup!"
                                null -> "Cek RPM=0"
                            },
                            tint = if (renewState.preCheckEngineOffOk == false) HondaCrimson else HealthyEmerald,
                        )
                        SafetyChip(
                            icon = Icons.Filled.BatteryChargingFull,
                            label = when (renewState.preCheckBatteryOk) {
                                true -> "Aki Normal"
                                false -> "Aki Lemah"
                                null -> "Aki >=11.5V"
                            },
                            tint = if (renewState.preCheckBatteryOk == false) DiagnosticAmber else HealthyEmerald,
                        )
                    }

                    AnimatedVisibility(visible = !renewState.preCheckMessage.isNullOrBlank()) {
                        Column {
                            Spacer(modifier = Modifier.height(10.dp))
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
                                        imageVector = Icons.Filled.Info,
                                        contentDescription = null,
                                        tint = TelemetryCyan,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = renewState.preCheckMessage.orEmpty(),
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Dedicated Read ID ECM Card
        item {
            ReadIdEcmCard(
                uiState = uiState,
                onReadEcmId = onReadEcmId,
                modifier = Modifier.widthIn(max = 820.dp),
            )
        }

        // Mode & Vendor Selection Card
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 820.dp),
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = CardDefaults.outlinedCardBorder(),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Pilih Mode Renew / Reset ECM",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        EcmRenewMode.entries.forEach { mode ->
                            val selected = renewState.selectedMode == mode
                            RenewModeCard(
                                mode = mode,
                                selected = selected,
                                enabled = !renewState.isRunning,
                                onClick = { onSelectMode(mode) },
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "Arsitektur ECM Honda",
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        HondaEcuVendor.entries.forEach { vendor ->
                            FilterChip(
                                selected = renewState.selectedVendor == vendor,
                                onClick = { onSelectVendor(vendor) },
                                enabled = !renewState.isRunning,
                                label = {
                                    Text(
                                        text = vendor.displayName,
                                        style = MaterialTheme.typography.labelMedium,
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                ),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("renew_vendor_${vendor.name.lowercase()}"),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = renewState.selectedVendor.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Execution & Progress Pipeline Card
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 820.dp),
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = CardDefaults.outlinedCardBorder(),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(
                            onClick = onRunPreCheck,
                            enabled = !renewState.isRunning && !renewState.isPreChecking,
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("renew_precheck_button"),
                        ) {
                            if (renewState.isPreChecking) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Filled.FactCheck, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Pre-Check")
                        }

                        Button(
                            onClick = { showConfirmDialog = true },
                            enabled = !renewState.isRunning && !renewState.isPreChecking,
                            colors = ButtonDefaults.buttonColors(containerColor = HondaCrimson),
                            modifier = Modifier
                                .weight(1.3f)
                                .height(50.dp)
                                .testTag("start_renew_ecm_button"),
                        ) {
                            if (renewState.isRunning) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = Color.White,
                                )
                            } else {
                                Icon(Icons.Filled.RestartAlt, contentDescription = null, modifier = Modifier.size(20.dp))
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (renewState.isRunning) "Memproses..." else "Jalankan Renew")
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Urutan Eksekusi K-Line",
                            style = MaterialTheme.typography.titleSmall,
                        )
                        if (renewState.progress > 0f && !renewState.isRunning) {
                            TextButton(onClick = onResetRenewStatus) {
                                Text("Reset Status")
                            }
                        }
                    }

                    if (renewState.isRunning || renewState.progress > 0f) {
                        Spacer(modifier = Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { renewState.progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = when (renewState.lastRenewSuccess) {
                                true -> HealthyEmerald
                                false -> HondaCrimson
                                null -> TelemetryCyan
                            },
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        renewState.steps.forEach { step ->
                            RenewStepRow(step)
                        }
                    }

                    AnimatedVisibility(visible = !renewState.lastRenewMessage.isNullOrBlank()) {
                        val isOk = renewState.lastRenewSuccess == true
                        val bannerColor = if (isOk) HealthyEmerald else HondaCrimson
                        Column {
                            Spacer(modifier = Modifier.height(12.dp))
                            Surface(
                                color = bannerColor.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.border(
                                    width = 1.dp,
                                    color = bannerColor.copy(alpha = 0.4f),
                                    shape = RoundedCornerShape(12.dp),
                                ),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = if (isOk) Icons.Filled.CheckCircle else Icons.Filled.ErrorOutline,
                                        contentDescription = null,
                                        tint = bannerColor,
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = renewState.lastRenewMessage.orEmpty(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Post-Renew Countdown & Ignition Cycle Guide
        if (renewState.postRenewCountdownSec > 0 || renewState.lastRenewSuccess == true) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 820.dp),
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.35f)
                    ),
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
                                    imageVector = Icons.Filled.Shield,
                                    contentDescription = null,
                                    tint = TelemetryCyan,
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Prosedur Wajib Pasca-Renew",
                                    style = MaterialTheme.typography.titleSmall,
                                )
                            }
                            if (renewState.postRenewCountdownSec > 0) {
                                Surface(
                                    color = TelemetryCyan.copy(alpha = 0.2f),
                                    shape = RoundedCornerShape(8.dp),
                                ) {
                                    Text(
                                        text = "OFF ${renewState.postRenewCountdownSec}s",
                                        style = MonoMetricMedium,
                                        color = TelemetryCyan,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "1. Putar kunci kontak / knob Smart Key ke posisi OFF selama minimal 10 detik.\n" +
                                "2. Jika memakai mode Renew Virgin untuk ganti ECM/SCU Smart Key, lakukan registrasi ECMID atau tekan tombol starter sesuai prosedur SCU Honda.\n" +
                                "3. Putar kontak ON, nyalakan mesin tanpa memutar gas (idle) selama 5–10 menit hingga kipas/suhu kerja tercapai.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }

        // Technical Workshop Reference Card
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 820.dp),
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = CardDefaults.outlinedCardBorder(),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Panduan Teknis Renew ECM Honda",
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "• Renew ECM (Virgin): Mengembalikan status EEPROM pairing Smart Key & learning ECM agar ECM bekas dapat dipasangkan ke unit SCU/motor lain.\n" +
                            "• Reset Pabrik: Cocok setelah penggantian injektor, sensor O2, atau kondisi motor brebet akibat koreksi bahan bakar (fuel trim) menumpuk.\n" +
                            "• Reset TPS & IACV: Wajib dilakukan setelah membersihkan throttle body atau menyetel baut idle agar bukaan gas 0% terbaca presisi.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun SafetyChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color,
) {
    Surface(
        color = tint.copy(alpha = 0.14f),
        shape = RoundedCornerShape(10.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(15.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun RenewModeCard(
    mode: EcmRenewMode,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val borderColor = if (selected) HondaCrimson else MaterialTheme.colorScheme.outline
    val bgColor = if (selected) {
        HondaCrimson.copy(alpha = 0.10f)
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .border(if (selected) 1.5.dp else 1.dp, borderColor, RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(12.dp)
            .testTag("renew_mode_${mode.name.lowercase()}"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = mode.fullTitle,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                color = if (selected) HondaCrimson.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(6.dp),
            ) {
                Text(
                    text = mode.badgeText,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) HondaCrimson else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = mode.description,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun RenewStepRow(step: RenewStepItem) {
    val accent = when (step.status) {
        RenewStepStatus.PENDING -> MaterialTheme.colorScheme.onSurfaceVariant
        RenewStepStatus.RUNNING -> TelemetryCyan
        RenewStepStatus.SUCCESS -> HealthyEmerald
        RenewStepStatus.WARNING -> DiagnosticAmber
        RenewStepStatus.FAILED -> HondaCrimson
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
            .padding(10.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center,
        ) {
            when (step.status) {
                RenewStepStatus.RUNNING -> CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    strokeWidth = 2.dp,
                    color = accent,
                )
                RenewStepStatus.SUCCESS -> Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = "Berhasil",
                    tint = accent,
                    modifier = Modifier.size(16.dp),
                )
                RenewStepStatus.WARNING -> Icon(
                    imageVector = Icons.Filled.Warning,
                    contentDescription = "Peringatan",
                    tint = accent,
                    modifier = Modifier.size(16.dp),
                )
                RenewStepStatus.FAILED -> Icon(
                    imageVector = Icons.Filled.ErrorOutline,
                    contentDescription = "Gagal",
                    tint = accent,
                    modifier = Modifier.size(16.dp),
                )
                RenewStepStatus.PENDING -> Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.6f))
                )
            }
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = step.title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = step.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (step.commandHex.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "TX: ${step.commandHex}",
                    style = MonoCodeStyle,
                    color = TelemetryCyan,
                )
            }
            if (step.responseHex.isNotBlank()) {
                Text(
                    text = "RX: ${step.responseHex}",
                    style = MonoCodeStyle,
                    color = accent,
                )
            }
        }
    }
}

@Composable
private fun RenewConfirmDialog(
    mode: EcmRenewMode,
    vendor: HondaEcuVendor,
    modelName: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("confirm_renew_ecm_dialog"),
        title = { Text("Konfirmasi ${mode.shortTitle}") },
        text = {
            Text(
                "Motor: $modelName\n" +
                    "Protokol: ${vendor.displayName}\n" +
                    "Operasi: ${mode.fullTitle}\n\n" +
                    "Pastikan kunci kontak ON, mesin dalam keadaan MATI (0 RPM), tegangan aki stabil (>= 11.5V), dan jangan mencabut kabel USB OTG selama proses berlangsung."
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = HondaCrimson),
                modifier = Modifier.testTag("confirm_renew_ecm_button"),
            ) {
                Text("Ya, Eksekusi Renew")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        },
    )
}

@Composable
private fun ReadIdEcmCard(
    uiState: ScannerUiState,
    onReadEcmId: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val renewState = uiState.ecmRenew
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    var copiedFeedback by remember { mutableStateOf(false) }

    val displayedEcuId = renewState.readEcuIdText ?: uiState.ecuId
    val hasIdentityData = !displayedEcuId.isNullOrBlank() ||
        !renewState.readSmartKeyEcmId.isNullOrBlank() ||
        !renewState.ecuRawIdHex.isNullOrBlank()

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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Filled.QrCodeScanner,
                        contentDescription = "Read ID ECM",
                        tint = TelemetryCyan,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "Read ID ECM & Smart Key",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = "Baca ROM Part Number ECM (72 05 71 00) & status ECMID (0xD0)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = onReadEcmId,
                    enabled = !renewState.isRunning && !renewState.isReadingId && !renewState.isPreChecking,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondary,
                        contentColor = MaterialTheme.colorScheme.onSecondary,
                    ),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("renew_read_id_button"),
                ) {
                    if (renewState.isReadingId) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onSecondary,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.QrCodeScanner,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (renewState.isReadingId) "Membaca..." else "Read ID")
                }
            }

            if (hasIdentityData) {
                Spacer(modifier = Modifier.height(12.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "ID ROM / Part Number ECM",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = displayedEcuId ?: "--",
                                style = MonoMetricMedium,
                                color = TelemetryCyan,
                            )
                        }
                        if (!displayedEcuId.isNullOrBlank()) {
                            IconButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(displayedEcuId))
                                    copiedFeedback = true
                                },
                                modifier = Modifier.testTag("copy_ecm_id_button"),
                            ) {
                                Icon(
                                    imageVector = if (copiedFeedback) Icons.Filled.CheckCircle else Icons.Filled.ContentCopy,
                                    contentDescription = "Salin ID ECM",
                                    tint = if (copiedFeedback) HealthyEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    if (!renewState.readSmartKeyEcmId.isNullOrBlank()) {
                        val isVirgin = renewState.isSmartKeyVirgin == true
                        val statusColor = if (isVirgin) HealthyEmerald else DiagnosticAmber
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Status / ECMID Smart Key (Table 0xD0)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = renewState.readSmartKeyEcmId,
                                    style = MonoCodeStyle,
                                    color = statusColor,
                                )
                            }
                            Surface(
                                color = statusColor.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(6.dp),
                            ) {
                                Text(
                                    text = if (isVirgin) "VIRGIN" else "TERDAFTAR",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = statusColor,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                        }
                    }

                    if (!renewState.detectedPartPrefix.isNullOrBlank() || !renewState.ecuRawIdHex.isNullOrBlank()) {
                        Text(
                            text = buildString {
                                if (!renewState.detectedPartPrefix.isNullOrBlank()) {
                                    append("Prefix: ${renewState.detectedPartPrefix}")
                                }
                                if (!renewState.readEcuModelHint.isNullOrBlank()) {
                                    if (isNotEmpty()) append(" • ")
                                    append(renewState.readEcuModelHint)
                                }
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }

                    if (!renewState.ecuRawIdHex.isNullOrBlank()) {
                        Text(
                            text = "RX ID: ${renewState.ecuRawIdHex}",
                            style = MonoCodeStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (!renewState.readEcuStatusRawHex.isNullOrBlank()) {
                        Text(
                            text = "RX 0xD0: ${renewState.readEcuStatusRawHex}",
                            style = MonoCodeStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            AnimatedVisibility(visible = !renewState.readIdMessage.isNullOrBlank()) {
                Column {
                    Spacer(modifier = Modifier.height(10.dp))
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
                                imageVector = Icons.Filled.Info,
                                contentDescription = null,
                                tint = TelemetryCyan,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = renewState.readIdMessage.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }
            }
        }
    }
}

