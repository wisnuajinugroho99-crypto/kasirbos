package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TableView
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.model.Product
import com.example.ui.theme.DangerRed
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PrimaryBlueContainer
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SlateBackground
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateTextMuted
import com.example.ui.theme.SlateTextPrimary
import com.example.ui.theme.SlateTextSecondary
import com.example.ui.theme.SuccessGreen
import com.example.ui.viewmodel.KasirViewModel
import com.example.util.BarcodeGenerator
import com.example.util.EscPosPrinterManager
import com.example.util.ExcelManager
import com.example.util.Formatters
import com.example.util.PdfExporter

enum class BarcodePaperFormat(val label: String, val helper: String) {
    THERMAL_STICKER("Sticker Label Thermal", "Tombol Print mencetak langsung ke printer thermal label."),
    HVS_MATTE_A4("HVS / Matte A4", "Tombol Print mencetak lembar HVS / Matte A4 (Isi 10) ke printer atau PDF.")
}

@Composable
fun BarcodeGeneratorScreen(viewModel: KasirViewModel) {
    val context = LocalContext.current
    val products by viewModel.products.collectAsStateWithLifecycle()
    val storeSettings by viewModel.storeSettings.collectAsStateWithLifecycle()

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("Semua") }
    var isQrCode by remember { mutableStateOf(true) }
    var selectedPaperFormat by remember { mutableStateOf(BarcodePaperFormat.THERMAL_STICKER) }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var previewProduct by remember { mutableStateOf<Product?>(null) }

    val categories = remember(products) {
        listOf("Semua") + products.map { it.kategori }.filter { it.isNotBlank() }.distinct().sorted()
    }

    val filtered = remember(products, searchQuery, selectedCategory) {
        products.filter { p ->
            val matchCat = selectedCategory == "Semua" || p.kategori.equals(selectedCategory, true)
            val matchName = searchQuery.isBlank() ||
                p.namaProduk.contains(searchQuery, true) ||
                p.kodeBarcode.contains(searchQuery, true)
            matchCat && matchName
        }
    }

    LaunchedEffect(filtered) {
        if (previewProduct == null && filtered.isNotEmpty()) {
            previewProduct = filtered.first()
        }
    }

    val exportList = remember(filtered, selectedIds, previewProduct) {
        val chosen = filtered.filter { it.id in selectedIds }
        when {
            chosen.isNotEmpty() -> chosen
            previewProduct != null -> listOf(previewProduct!!)
            else -> filtered
        }
    }

    val btPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { granted ->
        if (granted.values.all { it }) {
            viewModel.printBarcodeLabels(exportList, isQrCode)
        } else {
            viewModel.emitMessage("Izin Bluetooth diperlukan untuk mencetak sticker label thermal.")
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SlateBackground)
    ) {
        Surface(color = PureWhite, shadowElevation = 2.dp) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Filter nama produk atau kode...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("barcode_search_input"),
                    shape = RoundedCornerShape(12.dp)
                )

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(categories) { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PrimaryBlue,
                                selectedLabelColor = PureWhite
                            )
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = isQrCode,
                            onClick = { isQrCode = true },
                            label = { Text("QR Code") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PrimaryBlueContainer,
                                selectedLabelColor = PrimaryBlue
                            )
                        )
                        FilterChip(
                            selected = !isQrCode,
                            onClick = { isQrCode = false },
                            label = { Text("Barcode 128") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PrimaryBlueContainer,
                                selectedLabelColor = PrimaryBlue
                            )
                        )
                    }
                    TextButton(
                        onClick = {
                            selectedIds = if (selectedIds.size == filtered.size && filtered.isNotEmpty()) {
                                emptySet()
                            } else {
                                filtered.map { it.id }.toSet()
                            }
                        }
                    ) {
                        Text(if (selectedIds.size == filtered.size && filtered.isNotEmpty()) "Batal Semua" else "Pilih Semua")
                    }
                }

                // Paper Size Format Selector
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Ukuran Kertas Print",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = SlateTextSecondary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BarcodePaperFormat.entries.forEach { format ->
                            FilterChip(
                                selected = selectedPaperFormat == format,
                                onClick = { selectedPaperFormat = format },
                                label = { Text(format.label, maxLines = 1) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("barcode_paper_${format.name.lowercase()}"),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = PrimaryBlue,
                                    selectedLabelColor = PureWhite
                                )
                            )
                        }
                    }
                    Text(
                        text = selectedPaperFormat.helper,
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateTextMuted
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (previewProduct != null) {
                item {
                    val p = previewProduct!!
                    val code = p.kodeBarcode.ifBlank { p.id }
                    val bmp = remember(code, isQrCode) {
                        if (isQrCode) BarcodeGenerator.generateQrBitmap(code, 300)
                        else BarcodeGenerator.generateCode128Bitmap(code, 460, 140)
                    }
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = PureWhite),
                        border = BorderStroke(1.5.dp, PrimaryBlue),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("Pratinjau Label Produk (Isi 10 • 2x5)", style = MaterialTheme.typography.labelMedium, color = PrimaryBlue)
                            Spacer(Modifier.height(6.dp))
                            Text(p.namaProduk, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
                            Spacer(Modifier.height(8.dp))
                            if (bmp != null) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = "Label ${p.namaProduk}",
                                    modifier = if (isQrCode) Modifier.size(136.dp) else Modifier.fillMaxWidth(0.8f).height(84.dp)
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(code, style = MaterialTheme.typography.bodySmall, color = SlateTextMuted)
                            Text(
                                text = Formatters.rupiah(p.hargaJual),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = PrimaryBlue
                            )
                        }
                    }
                }
            }

            items(filtered, key = { it.id }) { product ->
                val checked = product.id in selectedIds
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                    border = BorderStroke(1.dp, if (checked) PrimaryBlue else SlateBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            previewProduct = product
                            selectedIds = if (checked) selectedIds - product.id else selectedIds + product.id
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = {
                                previewProduct = product
                                selectedIds = if (it) selectedIds + product.id else selectedIds - product.id
                            }
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(product.namaProduk, style = MaterialTheme.typography.titleSmall, color = SlateTextPrimary)
                            Text(
                                "${product.kategori} • ${product.kodeBarcode.ifBlank { product.id }}",
                                style = MaterialTheme.typography.bodySmall,
                                color = SlateTextSecondary
                            )
                        }
                        Text(
                            Formatters.rupiah(product.hargaJual),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = PrimaryBlue
                        )
                    }
                }
            }
        }

        // Bottom Export & Thermal Print Bar
        Surface(
            color = PureWhite,
            shadowElevation = 8.dp,
            border = BorderStroke(1.dp, SlateBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            val isThermalStickerSelected = selectedPaperFormat == BarcodePaperFormat.THERMAL_STICKER
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            if (exportList.isEmpty()) {
                                viewModel.emitMessage("Tidak ada produk untuk di-export.")
                            } else {
                                viewModel.runExportWithCoinCharge(
                                    refCode = "PDF-BARCODE-${System.currentTimeMillis()}",
                                    exportLabel = "Ekspor Barcode/QR PDF"
                                ) {
                                    val pdf = PdfExporter.exportBarcodeLabelsPdf(context, exportList, isQrCode)
                                    PdfExporter.shareOrOpenFile(
                                        context,
                                        pdf,
                                        "application/pdf",
                                        "Export Label Barcode/QR PDF"
                                    )
                                }
                            }
                        },
                        modifier = Modifier.weight(1f).height(46.dp).testTag("barcode_export_pdf"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = DangerRed)
                    ) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("PDF (${exportList.size})", maxLines = 1)
                    }
                    Button(
                        onClick = {
                            if (exportList.isEmpty()) {
                                viewModel.emitMessage("Tidak ada produk untuk di-export.")
                            } else {
                                viewModel.runExportWithCoinCharge(
                                    refCode = "XLSX-BARCODE-${System.currentTimeMillis()}",
                                    exportLabel = "Ekspor Barcode Excel"
                                ) {
                                    val xlsx = ExcelManager.exportBarcodeCatalogXlsx(
                                        context,
                                        exportList,
                                        if (isQrCode) "QR" else "Barcode"
                                    )
                                    PdfExporter.shareOrOpenFile(
                                        context,
                                        xlsx,
                                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                        "Export Label Produk Excel"
                                    )
                                }
                            }
                        },
                        modifier = Modifier.weight(1f).height(46.dp).testTag("barcode_export_excel"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen)
                    ) {
                        Icon(Icons.Default.TableView, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Export Excel", maxLines = 1)
                    }
                }

                // Centered Bottom Print Button (Active for both Sticker Label Thermal & HVS / Matte A4)
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Button(
                        onClick = {
                            if (exportList.isEmpty()) {
                                viewModel.emitMessage("Pilih minimal 1 produk untuk dicetak.")
                            } else if (isThermalStickerSelected) {
                                val perms = EscPosPrinterManager.requiredBluetoothPermissions()
                                if (storeSettings.printerTipe.equals("Bluetooth", ignoreCase = true) &&
                                    perms.isNotEmpty() &&
                                    !EscPosPrinterManager.hasBluetoothConnectPermission(context)
                                ) {
                                    btPermissionLauncher.launch(perms)
                                } else {
                                    viewModel.printBarcodeLabels(exportList, isQrCode)
                                }
                            } else {
                                PdfExporter.printBarcodeLabelsA4(context, exportList, isQrCode)
                                    .onFailure { err ->
                                        viewModel.emitMessage("Gagal membuka dialog cetak A4: ${err.message}")
                                    }
                            }
                        },
                        enabled = exportList.isNotEmpty(),
                        modifier = Modifier
                            .fillMaxWidth(0.7f)
                            .height(48.dp)
                            .testTag("barcode_print_thermal_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)
                    ) {
                        Icon(
                            Icons.Default.Print,
                            contentDescription = if (isThermalStickerSelected) "Print Label Thermal" else "Print HVS / Matte A4",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (isThermalStickerSelected) "Print Sticker Thermal" else "Print HVS / Matte A4",
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
