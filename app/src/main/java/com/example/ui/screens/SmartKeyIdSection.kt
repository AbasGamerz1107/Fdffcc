package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DirectionsBike
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Transform
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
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
import com.example.protocol.HondaEcuVendor
import com.example.protocol.HondaKeylessSpec
import com.example.protocol.HondaKeylessSpecsCatalog
import com.example.ui.ScannerUiState
import com.example.ui.theme.DiagnosticAmber
import com.example.ui.theme.HealthyEmerald
import com.example.ui.theme.HondaCrimson
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.MonoMetricLarge
import com.example.ui.theme.MonoMetricMedium
import com.example.ui.theme.TelemetryCyan

@Composable
fun ReadIdEcmCard(
    uiState: ScannerUiState,
    onReadEcmId: () -> Unit,
    onManualHexInputChange: (String) -> Unit,
    onConvertManualHex: () -> Unit,
    onClearManualHex: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val renewState = uiState.ecmRenew
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    var copiedEcmId by remember { mutableStateOf(false) }
    var copiedTag9 by remember { mutableStateOf(false) }
    var showHexConverter by remember { mutableStateOf(false) }
    var showLostRemoteGuide by remember { mutableStateOf(true) }

    val displayedEcuId = renewState.readEcuIdText ?: uiState.ecuId
    val tag9Formatted = renewState.readSmartKeyTag9Formatted
    val tag9Digits = renewState.readSmartKeyTag9Digits
    val isVirgin = renewState.isSmartKeyVirgin == true
    val hasSmartKeyResult = !tag9Formatted.isNullOrBlank() || !renewState.readSmartKeyEcmId.isNullOrBlank()
    val hasIdentityData = !displayedEcuId.isNullOrBlank() ||
        hasSmartKeyResult ||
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
                    Surface(
                        color = TelemetryCyan.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.QrCodeScanner,
                            contentDescription = "Read ID ECM dan Smart Key 9 Angka",
                            tint = TelemetryCyan,
                            modifier = Modifier.padding(8.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Read ID ECM & Smart Key",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = "Baca ID Tag Kunci Smart Key 9 angka di memori ECM (Keihin & Shindengen) untuk daftar ulang remote hilang",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = {
                        copiedTag9 = false
                        copiedEcmId = false
                        onReadEcmId()
                    },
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
                            imageVector = Icons.Filled.VpnKey,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (renewState.isReadingId) "Membaca..." else "Read ID")
                }
            }

            if (hasIdentityData) {
                Spacer(modifier = Modifier.height(14.dp))

                // Prominent 9-Digit Smart Key ID Tag Box
                if (hasSmartKeyResult) {
                    val accent = if (isVirgin) HealthyEmerald else DiagnosticAmber
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(accent.copy(alpha = 0.11f))
                            .border(1.2.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                            .padding(14.dp),
                    ) {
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
                                    imageVector = Icons.Filled.Key,
                                    contentDescription = "ID Tag Smart Key 9 Angka",
                                    tint = accent,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "ID Tag Kunci Smart Key (9 Angka)",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            Surface(
                                color = accent.copy(alpha = 0.2f),
                                shape = RoundedCornerShape(6.dp),
                            ) {
                                Text(
                                    text = if (isVirgin) "VIRGIN" else "SIAP DAFTAR ULANG",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accent,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = tag9Formatted ?: renewState.readSmartKeyEcmId.orEmpty(),
                                style = if (isVirgin) MonoMetricMedium else MonoMetricLarge,
                                color = accent,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("smartkey_tag9_value"),
                            )
                            if (!isVirgin && !tag9Digits.isNullOrBlank()) {
                                IconButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(tag9Digits))
                                        copiedTag9 = true
                                    },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("copy_smartkey_tag9_button"),
                                ) {
                                    Icon(
                                        imageVector = if (copiedTag9) Icons.Filled.CheckCircle else Icons.Filled.ContentCopy,
                                        contentDescription = "Salin ID Tag 9 Angka",
                                        tint = if (copiedTag9) HealthyEmerald else accent,
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        val detailParts = buildList {
                            renewState.readSmartKeyVendorUsed?.let { add(it.displayName) }
                            renewState.readSmartKeySourceTable?.let { add("Tabel $it") }
                            renewState.readSmartKeyEncoding?.let { add(it) }
                        }
                        if (detailParts.isNotEmpty()) {
                            Text(
                                text = detailParts.joinToString(" • "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        if (!renewState.readSmartKeyAltTag9.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Alternatif Little-Endian: ${renewState.readSmartKeyAltTag9}",
                                style = MonoCodeStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        if (!isVirgin && !tag9Digits.isNullOrBlank() && tag9Digits.length == 9) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { showLostRemoteGuide = !showLostRemoteGuide }
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Cara Daftar Ulang Remote Baru (ID: $tag9Formatted)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = TelemetryCyan,
                                )
                                Icon(
                                    imageVector = if (showLostRemoteGuide) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                    contentDescription = "Tampilkan panduan daftar ulang remote",
                                    tint = TelemetryCyan,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            AnimatedVisibility(visible = showLostRemoteGuide) {
                                Text(
                                    text = "1. Siapkan remote FOB baru (LED indikator merah/OFF) & adaptor kabel EM Mode (+12V aki ke soket darurat SCU).\n" +
                                        "2. Masukkan 9 angka ID Tag (${tag9Digits.chunked(1).joinToString(" - ")}) satu per satu dengan menekan tombol starter / knob kontak sesuai jumlah kedipan lampu Smart Key.\n" +
                                        "3. Setelah ke-9 angka terkonfirmasi (lampu Smart Key menyala konstan), tekan tombol FOB baru hingga LED berubah hijau, lalu putar knob ke ON untuk mengunci pairing.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(top = 4.dp),
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }

                // ROM ID & Raw K-Line Frame Details
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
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
                                    copiedEcmId = true
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("copy_ecm_id_button"),
                            ) {
                                Icon(
                                    imageVector = if (copiedEcmId) Icons.Filled.CheckCircle else Icons.Filled.ContentCopy,
                                    contentDescription = "Salin ID ECM",
                                    tint = if (copiedEcmId) HealthyEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    if (!renewState.detectedPartPrefix.isNullOrBlank() || !renewState.readEcuModelHint.isNullOrBlank()) {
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
                            text = "RX ROM: ${renewState.ecuRawIdHex}",
                            style = MonoCodeStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (!renewState.readEcuStatusRawHex.isNullOrBlank()) {
                        Text(
                            text = "RX ECMID: ${renewState.readEcuStatusRawHex}",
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

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
            Spacer(modifier = Modifier.height(6.dp))

            // Collapsible Manual Hex -> 9-Digit Key ID Tag Converter (Hex2ID)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { showHexConverter = !showHexConverter }
                    .padding(horizontal = 4.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Transform,
                        contentDescription = null,
                        tint = TelemetryCyan,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Konversi Manual Hex ECM -> ID Tag 9 Angka (Hex2ID)",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Icon(
                    imageVector = if (showHexConverter) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = "Buka konverter Hex2ID",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            AnimatedVisibility(visible = showHexConverter) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = renewState.manualHexInput,
                        onValueChange = onManualHexInputChange,
                        label = { Text("Byte Hex ECMID (contoh: 07 5B CD 15)") },
                        singleLine = true,
                        textStyle = MonoCodeStyle,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("hex2id_input"),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = onConvertManualHex,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("hex2id_convert_button"),
                        ) {
                            Text("Konversi 9 Angka")
                        }
                        if (renewState.manualHexInput.isNotBlank() || renewState.manualHexResult != null) {
                            OutlinedButton(
                                onClick = onClearManualHex,
                                modifier = Modifier.height(48.dp),
                            ) {
                                Text("Bersihkan")
                            }
                        }
                    }

                    renewState.manualHexError?.let { err ->
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = HondaCrimson,
                        )
                    }

                    renewState.manualHexResult?.let { res ->
                        Surface(
                            color = DiagnosticAmber.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Hasil ID Tag 9 Angka (${res.encodingLabel})",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        text = res.keyTag9Formatted,
                                        style = MonoMetricMedium,
                                        color = if (res.isVirgin) HealthyEmerald else DiagnosticAmber,
                                    )
                                    res.alternateKeyTag9?.let { alt ->
                                        Text(
                                            text = "Alt Little-Endian: $alt",
                                            style = MonoCodeStyle,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                if (!res.isVirgin) {
                                    IconButton(
                                        onClick = { clipboard.setText(AnnotatedString(res.keyTag9Digits)) },
                                        modifier = Modifier.minimumInteractiveComponentSize(),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.ContentCopy,
                                            contentDescription = "Salin hasil konversi 9 angka",
                                            tint = DiagnosticAmber,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private enum class KeylessVendorFilter(val label: String) {
    ALL("Semua"),
    KEIHIN("Keihin"),
    SHINDENGEN("Shindengen"),
}

@Composable
fun KeylessSpecsCatalogCard(
    selectedSpecId: String?,
    onSelectKeylessSpec: (HondaKeylessSpec) -> Unit,
    modifier: Modifier = Modifier,
) {
    var vendorFilter by remember { mutableStateOf(KeylessVendorFilter.ALL) }
    var searchQuery by remember { mutableStateOf("") }
    var expandedSpecId by remember { mutableStateOf<String?>(selectedSpecId) }

    val filteredSpecs = remember(vendorFilter, searchQuery) {
        val q = searchQuery.trim()
        HondaKeylessSpecsCatalog.allSpecs.filter { spec ->
            val vendorMatch = when (vendorFilter) {
                KeylessVendorFilter.ALL -> true
                KeylessVendorFilter.KEIHIN -> spec.vendor == HondaEcuVendor.KEIHIN_PGM_FI
                KeylessVendorFilter.SHINDENGEN -> spec.vendor == HondaEcuVendor.SHINDENGEN_PGM_FI
            }
            val queryMatch = q.isEmpty() ||
                spec.modelName.contains(q, ignoreCase = true) ||
                spec.ecmPartPrefix.contains(q, ignoreCase = true) ||
                spec.ecmPartExample.contains(q, ignoreCase = true) ||
                spec.vendor.displayName.contains(q, ignoreCase = true)
            vendorMatch && queryMatch
        }
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = CardDefaults.outlinedCardBorder(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    color = DiagnosticAmber.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.DirectionsBike,
                        contentDescription = "Spesifikasi Motor Honda Keyless",
                        tint = DiagnosticAmber,
                        modifier = Modifier.padding(8.dp),
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Spesifikasi Motor Honda Keyless",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = "Daftar lengkap semua motor Smart Key Keihin & Shindengen (${HondaKeylessSpecsCatalog.allSpecs.size} model)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                val keihinCount = HondaKeylessSpecsCatalog.allSpecs.count { it.vendor == HondaEcuVendor.KEIHIN_PGM_FI }
                val shindengenCount = HondaKeylessSpecsCatalog.allSpecs.count { it.vendor == HondaEcuVendor.SHINDENGEN_PGM_FI }
                KeylessVendorFilter.entries.forEach { filter ->
                    val count = when (filter) {
                        KeylessVendorFilter.ALL -> HondaKeylessSpecsCatalog.allSpecs.size
                        KeylessVendorFilter.KEIHIN -> keihinCount
                        KeylessVendorFilter.SHINDENGEN -> shindengenCount
                    }
                    FilterChip(
                        selected = vendorFilter == filter,
                        onClick = { vendorFilter = filter },
                        label = { Text("${filter.label} ($count)") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("keyless_vendor_filter_${filter.name.lowercase()}"),
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Cari model atau kode ECM (K1Z, K2S, K59, K2F, Stylo...)") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = "Cari motor keyless",
                    )
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("keyless_search_input"),
            )

            Spacer(modifier = Modifier.height(12.dp))

            if (filteredSpecs.isEmpty()) {
                Text(
                    text = "Tidak ada spesifikasi motor keyless yang cocok dengan pencarian \"$searchQuery\".",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    filteredSpecs.forEach { spec ->
                        val isSelected = selectedSpecId == spec.id
                        val isExpanded = expandedSpecId == spec.id
                        val vendorAccent = if (spec.vendor == HondaEcuVendor.KEIHIN_PGM_FI) {
                            TelemetryCyan
                        } else {
                            DiagnosticAmber
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (isSelected) {
                                        vendorAccent.copy(alpha = 0.10f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                    }
                                )
                                .border(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) vendorAccent else MaterialTheme.colorScheme.outline,
                                    shape = RoundedCornerShape(12.dp),
                                )
                                .clickable {
                                    expandedSpecId = if (isExpanded) null else spec.id
                                }
                                .padding(12.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = spec.modelName,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = "${spec.ecmPartPrefix} (${spec.yearRange}) • ${spec.ecmPartExample}",
                                        style = MonoCodeStyle,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Surface(
                                    color = vendorAccent.copy(alpha = 0.18f),
                                    shape = RoundedCornerShape(6.dp),
                                ) {
                                    Text(
                                        text = if (spec.vendor == HondaEcuVendor.KEIHIN_PGM_FI) "KEIHIN" else "SHINDENGEN",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = vendorAccent,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    )
                                }
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    imageVector = if (isExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                    contentDescription = "Lihat detail spesifikasi",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }

                            AnimatedVisibility(visible = isExpanded) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                                    SpecDetailLine("Arsitektur ECM", spec.vendorArchitectureNote)
                                    SpecDetailLine("SCU & Remote", "${spec.scuCode} • ${spec.remoteType}")
                                    SpecDetailLine("Protokol K-Line", spec.klineProtocol)
                                    SpecDetailLine("Soket DLC", spec.dlcConnector)
                                    SpecDetailLine("Format ID Tag", spec.keyTagFormat)
                                    SpecDetailLine("Memori ECM", spec.memoryChipNote)

                                    Spacer(modifier = Modifier.height(2.dp))
                                    Surface(
                                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
                                        shape = RoundedCornerShape(8.dp),
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp)) {
                                            Text(
                                                text = "Prosedur Daftar Ulang Remote Hilang:",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = vendorAccent,
                                            )
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = spec.lostKeyRegistrationSteps,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurface,
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(4.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End,
                                    ) {
                                        TextButton(
                                            onClick = { onSelectKeylessSpec(spec) },
                                            modifier = Modifier
                                                .height(48.dp)
                                                .testTag("select_keyless_spec_${spec.id}"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.CheckCircle,
                                                contentDescription = null,
                                                tint = if (isSelected) HealthyEmerald else vendorAccent,
                                                modifier = Modifier.size(18.dp),
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = if (isSelected) "Profil Aktif" else "Pilih Profil Motor Ini",
                                                color = if (isSelected) HealthyEmerald else vendorAccent,
                                            )
                                        }
                                    }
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
private fun SpecDetailLine(
    label: String,
    value: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = "$label:",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(106.dp),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
    }
}
