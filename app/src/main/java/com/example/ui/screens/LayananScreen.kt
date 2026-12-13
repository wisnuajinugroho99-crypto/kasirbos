package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Percent
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.RoomService
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.model.StoreSettings
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PrimaryBlueContainer
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SlateBackground
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateTextMuted
import com.example.ui.theme.SlateTextPrimary
import com.example.ui.theme.SlateTextSecondary
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SuccessGreenContainer
import com.example.ui.viewmodel.KasirViewModel
import com.example.util.Formatters

@Composable
fun LayananScreen(viewModel: KasirViewModel) {
    val storeSettings by viewModel.storeSettings.collectAsStateWithLifecycle()

    var serviceEnabled by remember { mutableStateOf(storeSettings.serviceFeeEnabled) }
    var serviceName by remember { mutableStateOf(storeSettings.serviceFeeName.ifBlank { "Biaya Layanan" }) }
    var serviceType by remember { mutableStateOf(storeSettings.serviceFeeType.ifBlank { "NOMINAL" }) }
    var serviceValueText by remember { mutableStateOf(storeSettings.serviceFeeValue.toString()) }

    var taxEnabled by remember { mutableStateOf(storeSettings.taxEnabled) }
    var taxName by remember { mutableStateOf(storeSettings.taxName.ifBlank { "Pajak" }) }
    var taxPercentText by remember {
        mutableStateOf(
            if (storeSettings.taxPercent > 0.0) {
                if (storeSettings.taxPercent % 1.0 == 0.0) {
                    storeSettings.taxPercent.toInt().toString()
                } else {
                    storeSettings.taxPercent.toString()
                }
            } else {
                ""
            }
        )
    }

    LaunchedEffect(
        storeSettings.serviceFeeEnabled,
        storeSettings.serviceFeeName,
        storeSettings.serviceFeeType,
        storeSettings.serviceFeeValue,
        storeSettings.taxEnabled,
        storeSettings.taxName,
        storeSettings.taxPercent
    ) {
        serviceEnabled = storeSettings.serviceFeeEnabled
        serviceName = storeSettings.serviceFeeName.ifBlank { "Biaya Layanan" }
        serviceType = storeSettings.serviceFeeType.ifBlank { "NOMINAL" }
        serviceValueText = storeSettings.serviceFeeValue.toString()
        taxEnabled = storeSettings.taxEnabled
        taxName = storeSettings.taxName.ifBlank { "Pajak" }
        taxPercentText = if (storeSettings.taxPercent > 0.0) {
            if (storeSettings.taxPercent % 1.0 == 0.0) {
                storeSettings.taxPercent.toInt().toString()
            } else {
                storeSettings.taxPercent.toString()
            }
        } else {
            ""
        }
    }

    val parsedServiceValue = serviceValueText.filter { it.isDigit() }.toLongOrNull() ?: 0L
    val parsedTaxPercent = taxPercentText.replace(',', '.').toDoubleOrNull()?.coerceIn(0.0, 100.0) ?: 0.0

    val previewSettings = remember(
        serviceEnabled,
        serviceName,
        serviceType,
        parsedServiceValue,
        taxEnabled,
        taxName,
        parsedTaxPercent
    ) {
        StoreSettings(
            serviceFeeEnabled = serviceEnabled,
            serviceFeeName = serviceName.ifBlank { "Biaya Layanan" },
            serviceFeeType = serviceType,
            serviceFeeValue = parsedServiceValue,
            taxEnabled = taxEnabled,
            taxName = taxName.ifBlank { "Pajak" },
            taxPercent = parsedTaxPercent
        )
    }
    val sampleSubtotal = 50_000L
    val sampleAdj = remember(previewSettings) {
        previewSettings.computeOrderAdjustments(sampleSubtotal)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SlateBackground)
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header banner
        Surface(
            color = PrimaryBlueContainer.copy(alpha = 0.45f),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, PrimaryBlue.copy(alpha = 0.25f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = PrimaryBlue,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Default.ReceiptLong,
                            contentDescription = "Pengaturan Layanan dan Pajak",
                            tint = PureWhite,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Biaya Layanan & Pajak Struk",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = SlateTextPrimary
                    )
                    Text(
                        text = "Diterapkan otomatis & proporsional di seluruh transaksi serta semua cetakan struk (Regular & Split Bill).",
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateTextSecondary
                    )
                }
            }
        }

        // Card 1: Biaya Layanan
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = PureWhite),
            border = BorderStroke(1.dp, SlateBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Surface(
                            color = PrimaryBlueContainer,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.size(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Default.RoomService,
                                    contentDescription = "Biaya Layanan",
                                    tint = PrimaryBlue,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Biaya Layanan",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = SlateTextPrimary
                            )
                            Text(
                                text = if (serviceEnabled) "Aktif di setiap transaksi" else "Nonaktif",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (serviceEnabled) SuccessGreen else SlateTextMuted
                            )
                        }
                    }
                    Switch(
                        checked = serviceEnabled,
                        onCheckedChange = { serviceEnabled = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = PureWhite,
                            checkedTrackColor = PrimaryBlue
                        ),
                        modifier = Modifier.testTag("layanan_service_switch")
                    )
                }

                HorizontalDivider(thickness = 0.75.dp, color = SlateBorder)

                OutlinedTextField(
                    value = serviceName,
                    onValueChange = { serviceName = it },
                    label = { Text("Label Biaya Layanan di Struk") },
                    placeholder = { Text("Contoh: Biaya Layanan / Service Charge") },
                    singleLine = true,
                    enabled = serviceEnabled,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("layanan_service_name_input"),
                    shape = RoundedCornerShape(12.dp)
                )

                Text(
                    text = "Tipe Perhitungan",
                    style = MaterialTheme.typography.labelLarge,
                    color = SlateTextSecondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FilterChip(
                        selected = serviceType == "NOMINAL",
                        onClick = { serviceType = "NOMINAL" },
                        enabled = serviceEnabled,
                        label = { Text("Nominal Tetap (Rp)") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PrimaryBlue,
                            selectedLabelColor = PureWhite
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("layanan_type_nominal")
                    )
                    FilterChip(
                        selected = serviceType == "PERCENT",
                        onClick = { serviceType = "PERCENT" },
                        enabled = serviceEnabled,
                        label = { Text("Persentase (%)") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PrimaryBlue,
                            selectedLabelColor = PureWhite
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("layanan_type_percent")
                    )
                }

                OutlinedTextField(
                    value = serviceValueText,
                    onValueChange = { raw ->
                        val digits = raw.filter { it.isDigit() }
                        serviceValueText = if (serviceType == "PERCENT") {
                            val clamped = (digits.toLongOrNull() ?: 0L).coerceAtMost(100L)
                            if (digits.isEmpty()) "" else clamped.toString()
                        } else {
                            digits
                        }
                    },
                    label = {
                        Text(if (serviceType == "PERCENT") "Persentase Layanan (%)" else "Nominal Biaya Layanan (Rp)")
                    },
                    prefix = if (serviceType == "NOMINAL") ({ Text("Rp ") }) else null,
                    suffix = if (serviceType == "PERCENT") ({ Text("%") }) else null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    enabled = serviceEnabled,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("layanan_service_value_input"),
                    shape = RoundedCornerShape(12.dp)
                )
            }
        }

        // Card 2: Pajak / PPN
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = PureWhite),
            border = BorderStroke(1.dp, SlateBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Surface(
                            color = SuccessGreenContainer,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.size(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Default.Percent,
                                    contentDescription = "Pajak",
                                    tint = SuccessGreen,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Pajak / PB1 / PPN",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = SlateTextPrimary
                            )
                            Text(
                                text = if (taxEnabled) "Aktif (${taxPercentText.ifBlank { "0" }}%)" else "Nonaktif",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (taxEnabled) SuccessGreen else SlateTextMuted
                            )
                        }
                    }
                    Switch(
                        checked = taxEnabled,
                        onCheckedChange = { taxEnabled = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = PureWhite,
                            checkedTrackColor = SuccessGreen
                        ),
                        modifier = Modifier.testTag("layanan_tax_switch")
                    )
                }

                HorizontalDivider(thickness = 0.75.dp, color = SlateBorder)

                OutlinedTextField(
                    value = taxName,
                    onValueChange = { taxName = it },
                    label = { Text("Label Pajak di Struk") },
                    placeholder = { Text("Contoh: Pajak / PB1 / PPN") },
                    singleLine = true,
                    enabled = taxEnabled,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("layanan_tax_name_input"),
                    shape = RoundedCornerShape(12.dp)
                )

                OutlinedTextField(
                    value = taxPercentText,
                    onValueChange = { raw ->
                        val filtered = buildString {
                            var dotSeen = false
                            raw.replace(',', '.').forEach { ch ->
                                when {
                                    ch.isDigit() -> append(ch)
                                    ch == '.' && !dotSeen -> {
                                        dotSeen = true
                                        append(ch)
                                    }
                                }
                            }
                        }
                        taxPercentText = filtered
                    },
                    label = { Text("Persentase Pajak (%)") },
                    placeholder = { Text("Contoh: 10 atau 11") },
                    suffix = { Text("%") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    enabled = taxEnabled,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("layanan_tax_percent_input"),
                    shape = RoundedCornerShape(12.dp)
                )
            }
        }

        // Card 3: Simulasi Struk Live
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = PureWhite),
            border = BorderStroke(1.dp, SlateBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.Calculate,
                        contentDescription = null,
                        tint = PrimaryBlue,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Simulasi Penyesuaian Struk",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = SlateTextPrimary
                    )
                }
                HorizontalDivider(thickness = 0.75.dp, color = SlateBorder)
                PreviewReceiptRow("Contoh Subtotal Belanja", Formatters.rupiah(sampleSubtotal))
                if (sampleAdj.serviceFee > 0L) {
                    val svcLabel = if (serviceType == "PERCENT") {
                        "${sampleAdj.serviceLabel} ($parsedServiceValue%)"
                    } else {
                        sampleAdj.serviceLabel
                    }
                    PreviewReceiptRow(svcLabel, "+${Formatters.rupiah(sampleAdj.serviceFee)}")
                } else {
                    PreviewReceiptRow(sampleAdj.serviceLabel, "Rp 0 (Tidak aktif)")
                }
                if (sampleAdj.taxAmount > 0L) {
                    val taxFmt = if (sampleAdj.taxPercent % 1.0 == 0.0) {
                        "${sampleAdj.taxPercent.toInt()}%"
                    } else {
                        "${sampleAdj.taxPercent}%"
                    }
                    PreviewReceiptRow("${sampleAdj.taxLabel} ($taxFmt)", "+${Formatters.rupiah(sampleAdj.taxAmount)}")
                } else {
                    PreviewReceiptRow(sampleAdj.taxLabel, "Rp 0 (Tidak aktif)")
                }
                HorizontalDivider(thickness = 0.75.dp, color = SlateBorder)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Total Akhir di Struk",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = SlateTextPrimary
                    )
                    Text(
                        text = Formatters.rupiah(sampleAdj.grandTotal),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = PrimaryBlue
                    )
                }
            }
        }

        Button(
            onClick = {
                viewModel.saveLayananSettings(
                    serviceEnabled = serviceEnabled,
                    serviceName = serviceName,
                    serviceType = serviceType,
                    serviceValue = parsedServiceValue,
                    taxEnabled = taxEnabled,
                    taxName = taxName,
                    taxPercent = parsedTaxPercent
                )
            },
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("layanan_save_button")
        ) {
            Icon(Icons.Default.Save, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Simpan Pengaturan Layanan", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun PreviewReceiptRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = SlateTextSecondary
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = SlateTextPrimary
        )
    }
}
