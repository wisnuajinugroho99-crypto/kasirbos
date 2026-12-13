package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.QrCode
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.model.BusinessCategoryTemplate
import com.example.domain.model.BusinessTemplates
import com.example.domain.model.Product
import com.example.domain.model.ProductExpiryState
import com.example.domain.model.ScannerMode
import com.example.domain.model.computeExpiryDaysRemaining
import com.example.domain.model.resolveProductExpiryState
import com.example.ui.components.CameraBarcodeScannerDialog
import com.example.ui.components.ImageCropDialog
import com.example.ui.components.ProductThumbnail
import com.example.ui.components.hardwareBarcodeScanner
import com.example.ui.components.playBarcodeFeedback
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DangerRedContainer
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SlateBackground
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateTextMuted
import com.example.ui.theme.SlateTextPrimary
import com.example.ui.theme.SlateTextSecondary
import com.example.ui.theme.OnSuccessGreenContainer
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SuccessGreenContainer
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberContainer
import com.example.ui.viewmodel.KasirViewModel
import com.example.ui.viewmodel.ManualAiPhotoState
import com.example.util.ExcelManager
import com.example.util.Formatters
import com.example.util.PdfExporter
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ProductManagementScreen(
    viewModel: KasirViewModel,
    readOnly: Boolean = false
) {
    val context = LocalContext.current
    val session by viewModel.sessionState.collectAsStateWithLifecycle()
    val products by viewModel.products.collectAsStateWithLifecycle()
    val scannerSettings by viewModel.scannerSettings.collectAsStateWithLifecycle()

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("Semua") }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var editingProduct by remember { mutableStateOf<Product?>(null) }
    var deletingSingle by remember { mutableStateOf<Product?>(null) }
    var showBulkDeleteConfirm by remember { mutableStateOf(false) }
    var showManualForm by remember { mutableStateOf(false) }
    var showTemplatePicker by remember { mutableStateOf(false) }
    var selectedTemplate by remember { mutableStateOf<BusinessCategoryTemplate?>(null) }

    val existingCategories = remember(products) {
        products.map { it.kategori.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .sorted()
    }
    val filterCategories = remember(existingCategories) {
        listOf("Semua") + existingCategories
    }

    LaunchedEffect(products, filterCategories) {
        val existingIds = products.map { it.id }.toSet()
        if (selectedIds.any { it !in existingIds }) {
            selectedIds = selectedIds.intersect(existingIds)
        }
        if (selectedCategory != "Semua" && selectedCategory !in existingCategories) {
            selectedCategory = "Semua"
        }
    }

    val importExcelLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importProductsFromExcelUri(uri)
        }
    }

    val filteredProducts = remember(products, searchQuery, selectedCategory) {
        products.filter { p ->
            val matchCat = selectedCategory == "Semua" || p.kategori.trim().equals(selectedCategory, ignoreCase = true)
            val matchQuery = searchQuery.isBlank() ||
                p.namaProduk.contains(searchQuery, true) ||
                p.kategori.contains(searchQuery, true) ||
                p.kodeBarcode.contains(searchQuery, true)
            matchCat && matchQuery
        }
    }

    val allFilteredIds = remember(filteredProducts) { filteredProducts.map { it.id }.toSet() }
    val isAllSelected = allFilteredIds.isNotEmpty() && allFilteredIds.all { it in selectedIds }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SlateBackground)
            .hardwareBarcodeScanner(
                enabled = scannerSettings.mode != ScannerMode.CAMERA_ONLY && !showManualForm,
                autoSubmitEnterTab = scannerSettings.autoSubmitHid
            ) { scanned ->
                searchQuery = scanned
                playBarcodeFeedback(context, scannerSettings)
            }
    ) {
        // Freeze Header
        Surface(color = PureWhite, shadowElevation = 2.dp) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (!readOnly) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                importExcelLauncher.launch(
                                    arrayOf(
                                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                        "text/csv",
                                        "text/comma-separated-values",
                                        "*/*"
                                    )
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("product_import_excel_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Import Excel", maxLines = 1)
                        }

                        OutlinedButton(
                            onClick = {
                                val file = ExcelManager.createProductImportTemplateXlsx(context)
                                PdfExporter.shareOrOpenFile(
                                    context,
                                    file,
                                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                    "Download Template Produk Excel"
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("product_download_template_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Template .xlsx", maxLines = 1)
                        }
                    }
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Cari produk, kategori, atau barcode...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("product_search_input"),
                    shape = RoundedCornerShape(12.dp)
                )

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth().testTag("product_category_filter_row")
                ) {
                    items(filterCategories, key = { it }) { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat) },
                            modifier = Modifier.testTag("product_filter_cat_$cat"),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PrimaryBlue,
                                selectedLabelColor = PureWhite
                            )
                        )
                    }
                }

                if (!readOnly) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clickable(enabled = filteredProducts.isNotEmpty()) {
                                    selectedIds = if (isAllSelected) {
                                        selectedIds - allFilteredIds
                                    } else {
                                        selectedIds + allFilteredIds
                                    }
                                }
                                .testTag("product_select_all_row")
                        ) {
                            Checkbox(
                                checked = isAllSelected,
                                onCheckedChange = { checked ->
                                    selectedIds = if (checked) {
                                        selectedIds + allFilteredIds
                                    } else {
                                        selectedIds - allFilteredIds
                                    }
                                },
                                enabled = filteredProducts.isNotEmpty(),
                                modifier = Modifier.testTag("product_select_all_checkbox")
                            )
                            Text(
                                text = "Pilih Semua (${filteredProducts.size})",
                                style = MaterialTheme.typography.titleSmall,
                                color = SlateTextPrimary
                            )
                        }

                        if (selectedIds.isNotEmpty()) {
                            Button(
                                onClick = { showBulkDeleteConfirm = true },
                                colors = ButtonDefaults.buttonColors(containerColor = DangerRed),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("product_bulk_delete_button")
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Hapus (${selectedIds.size})")
                            }
                        } else {
                            Text(
                                text = "${products.size} Produk",
                                style = MaterialTheme.typography.labelMedium,
                                color = PrimaryBlue,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }

        // Body: List of Products
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (filteredProducts.isEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = PureWhite),
                        border = BorderStroke(1.dp, SlateBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (readOnly) "Belum ada data produk di database."
                            else "Belum ada produk. Gunakan 'Template Produk' atau 'Tambah Manual' di bawah.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SlateTextSecondary,
                            modifier = Modifier.padding(20.dp)
                        )
                    }
                }
            } else {
                itemsIndexed(filteredProducts, key = { _, p -> p.id }) { index, product ->
                    val isSelected = !readOnly && product.id in selectedIds
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = PureWhite),
                        border = BorderStroke(
                            width = if (isSelected) 2.dp else 1.dp,
                            color = if (isSelected) PrimaryBlue else SlateBorder
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (!readOnly) {
                                    Modifier.clickable {
                                        selectedIds = if (isSelected) {
                                            selectedIds - product.id
                                        } else {
                                            selectedIds + product.id
                                        }
                                    }
                                } else {
                                    Modifier
                                }
                            )
                            .testTag("product_card_${product.id}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (!readOnly) {
                                Checkbox(
                                    checked = isSelected,
                                    onCheckedChange = { checked ->
                                        selectedIds = if (checked) {
                                            selectedIds + product.id
                                        } else {
                                            selectedIds - product.id
                                        }
                                    },
                                    modifier = Modifier.testTag("product_checkbox_${product.id}")
                                )
                            }
                            ProductThumbnail(
                                fotoUrl = product.fotoUrl,
                                name = product.namaProduk,
                                modifier = Modifier.size(56.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = product.namaProduk,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = SlateTextPrimary
                                )
                                Text(
                                    text = "${product.kategori} • Kode: ${product.kodeBarcode}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SlateTextMuted
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text(
                                        text = Formatters.rupiah(product.hargaJual),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = PrimaryBlue
                                    )
                                    Text(
                                        text = "Stok: ${product.displayStock()}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (!product.isUnlimitedStock && product.stok <= 0) DangerRed else SuccessGreen
                                    )
                                }
                                if (product.expiredDate.isNotBlank()) {
                                    val daysLeft = computeExpiryDaysRemaining(product.expiredDate, Formatters.todayDate())
                                    val expState = resolveProductExpiryState(daysLeft)
                                    val expColor = when (expState) {
                                        ProductExpiryState.EXPIRED -> DangerRed
                                        ProductExpiryState.NEAR_EXPIRY -> DangerRed
                                        ProductExpiryState.WARNING -> WarningAmber
                                        else -> SlateTextMuted
                                    }
                                    Text(
                                        text = "Exp: ${product.expiredDate}" + when {
                                            daysLeft == null -> ""
                                            daysLeft < 0 -> " (Kadaluarsa)"
                                            daysLeft <= 7 -> " (${daysLeft}h lagi)"
                                            else -> ""
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = expColor,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                            if (!readOnly) {
                                IconButton(
                                    onClick = {
                                        editingProduct = product
                                        showManualForm = true
                                    },
                                    modifier = Modifier.testTag("product_edit_${product.id}")
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit Produk", tint = PrimaryBlue)
                                }
                                IconButton(
                                    onClick = { deletingSingle = product },
                                    modifier = Modifier.testTag("product_delete_${product.id}")
                                ) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = "Hapus Produk", tint = DangerRed)
                                }
                            }
                        }
                    }
                    if (index < filteredProducts.lastIndex) {
                        HorizontalDivider(
                            thickness = 0.75.dp,
                            color = SlateBorder.copy(alpha = 0.75f),
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    }
                }
            }
        }

        // Freeze Footer (Owner & Karyawan full access)
        if (!readOnly) {
            Surface(
                color = PureWhite,
                shadowElevation = 8.dp,
                border = BorderStroke(1.dp, SlateBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .navigationBarsPadding(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { showTemplatePicker = true },
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("product_template_button"),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.5.dp, PrimaryBlue)
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = PrimaryBlue, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Template Produk", color = PrimaryBlue, maxLines = 1)
                    }

                    Button(
                        onClick = {
                            editingProduct = null
                            showManualForm = true
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("product_add_manual_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Tambah Manual", maxLines = 1)
                    }
                }
            }
        }
    }

    if (showManualForm) {
        ManualProductDialog(
            initial = editingProduct,
            existingCategories = existingCategories,
            viewModel = viewModel,
            onDismiss = {
                viewModel.clearManualAiPhotoState()
                showManualForm = false
            },
            onSave = { barcode, nama, kategori, beli, jual, stok, satuan, foto, expDate ->
                viewModel.saveProduct(
                    existingId = editingProduct?.id,
                    kodeBarcode = barcode,
                    namaProduk = nama,
                    kategori = kategori,
                    hargaBeli = beli,
                    hargaJual = jual,
                    stok = stok,
                    satuan = satuan,
                    fotoUrl = foto,
                    expiredDate = expDate
                ) {
                    viewModel.clearManualAiPhotoState()
                    showManualForm = false
                }
            }
        )
    }

    if (deletingSingle != null) {
        val target = deletingSingle!!
        AlertDialog(
            onDismissRequest = { deletingSingle = null },
            title = { Text("Hapus Produk?") },
            text = { Text("Produk '${target.namaProduk}' akan dihapus dari perangkat dan disinkronkan ke server cloud.") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteProduct(target)
                        selectedIds = selectedIds - target.id
                        deletingSingle = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DangerRed),
                    modifier = Modifier.testTag("product_confirm_single_delete")
                ) { Text("Hapus") }
            },
            dismissButton = {
                TextButton(onClick = { deletingSingle = null }) { Text("Batal") }
            }
        )
    }

    if (showBulkDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showBulkDeleteConfirm = false },
            title = { Text("Hapus ${selectedIds.size} Produk?") },
            text = { Text("Sebanyak ${selectedIds.size} produk terpilih akan dihapus permanen dari perangkat dan disinkronkan ke server cloud.") },
            confirmButton = {
                Button(
                    onClick = {
                        val idsToDelete = selectedIds
                        showBulkDeleteConfirm = false
                        viewModel.deleteProductsBatch(idsToDelete) {
                            selectedIds = emptySet()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DangerRed),
                    modifier = Modifier.testTag("product_confirm_bulk_delete")
                ) { Text("Hapus Semua Terpilih") }
            },
            dismissButton = {
                TextButton(onClick = { showBulkDeleteConfirm = false }) { Text("Batal") }
            }
        )
    }

    if (showTemplatePicker) {
        AlertDialog(
            onDismissRequest = { showTemplatePicker = false },
            title = { Text("Pilih Kategori Usaha") },
            text = {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(BusinessTemplates.all) { tpl ->
                        Surface(
                            color = SlateBackground,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, SlateBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    showTemplatePicker = false
                                    selectedTemplate = tpl
                                }
                                .testTag("template_cat_${tpl.id}")
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(tpl.title, style = MaterialTheme.typography.titleMedium, color = PrimaryBlue)
                                Text(tpl.subtitle, style = MaterialTheme.typography.bodySmall, color = SlateTextSecondary)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showTemplatePicker = false }) { Text("Tutup") }
            }
        )
    }

    if (selectedTemplate != null) {
        TemplateProductSelectionDialog(
            template = selectedTemplate!!,
            onDismiss = { selectedTemplate = null },
            onSaveSelected = { itemsToSave ->
                val newProducts = itemsToSave.map {
                    Product(
                        id = Formatters.generateId("PRD"),
                        kodeBarcode = it.kodeBarcode,
                        namaProduk = it.namaProduk,
                        kategori = it.kategori,
                        hargaBeli = it.hargaBeli,
                        hargaJual = it.hargaJual,
                        stok = it.stok,
                        satuan = it.satuan,
                        fotoUrl = ""
                    )
                }
                viewModel.saveProductsBatch(newProducts) {
                    selectedTemplate = null
                }
            }
        )
    }
}

@Composable
private fun TemplateProductSelectionDialog(
    template: BusinessCategoryTemplate,
    onDismiss: () -> Unit,
    onSaveSelected: (List<com.example.domain.model.TemplateProductItem>) -> Unit
) {
    var selectedCodes by remember(template) {
        mutableStateOf(template.items.map { it.kodeBarcode }.toSet())
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Template ${template.title}") },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("${selectedCodes.size} / ${template.items.size} dipilih", style = MaterialTheme.typography.bodySmall)
                    TextButton(
                        onClick = {
                            selectedCodes = if (selectedCodes.size == template.items.size) emptySet()
                            else template.items.map { it.kodeBarcode }.toSet()
                        }
                    ) {
                        Text(if (selectedCodes.size == template.items.size) "Hapus Semua" else "Pilih Semua")
                    }
                }
                LazyColumn(modifier = Modifier.height(300.dp)) {
                    items(template.items) { item ->
                        val checked = item.kodeBarcode in selectedCodes
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedCodes = if (checked) selectedCodes - item.kodeBarcode
                                    else selectedCodes + item.kodeBarcode
                                }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = {
                                    selectedCodes = if (it) selectedCodes + item.kodeBarcode
                                    else selectedCodes - item.kodeBarcode
                                }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.namaProduk, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${item.kategori} • Jual: ${Formatters.rupiah(item.hargaJual)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SlateTextSecondary
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSaveSelected(template.items.filter { it.kodeBarcode in selectedCodes })
                },
                modifier = Modifier.testTag("template_save_mass_button")
            ) {
                Text("Simpan ke Database")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ManualProductDialog(
    initial: Product?,
    existingCategories: List<String>,
    viewModel: KasirViewModel,
    onDismiss: () -> Unit,
    onSave: (String, String, String, Long, Long, Int, String, String, String) -> Unit
) {
    var kodeBarcode by remember(initial?.id) { mutableStateOf(initial?.kodeBarcode ?: Formatters.generateBarcodeNumber()) }
    var nama by remember(initial?.id) { mutableStateOf(initial?.namaProduk ?: "") }
    var kategori by remember(initial?.id) { mutableStateOf(initial?.kategori ?: "") }
    var hargaBeli by remember(initial?.id) { mutableStateOf(initial?.hargaBeli?.toString() ?: "") }
    var hargaJual by remember(initial?.id) { mutableStateOf(initial?.hargaJual?.toString() ?: "") }
    var isUnlimitedStock by remember(initial?.id) { mutableStateOf(initial?.isUnlimitedStock == true) }
    var stok by remember(initial?.id) {
        mutableStateOf(
            if (initial?.isUnlimitedStock == true) "" else (initial?.stok?.toString() ?: "10")
        )
    }
    var satuan by remember(initial?.id) { mutableStateOf(initial?.satuan ?: "pcs") }
    var fotoUrl by remember(initial?.id) { mutableStateOf(initial?.fotoUrl ?: "") }
    var expiredDate by remember(initial?.id) { mutableStateOf(initial?.expiredDate ?: "") }

    val context = LocalContext.current
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var pendingCropUri by remember { mutableStateOf<Uri?>(null) }
    var showAiPhotoPromptDialog by remember { mutableStateOf(false) }
    var showExpiryDatePicker by remember { mutableStateOf(false) }
    var showBarcodeCameraScanner by remember { mutableStateOf(false) }

    val aiPhotoState by viewModel.manualAiPhotoState.collectAsStateWithLifecycle()
    val aiImageCooldownSec by viewModel.aiImageCooldownSec.collectAsStateWithLifecycle()
    val scannerSettings by viewModel.scannerSettings.collectAsStateWithLifecycle()

    LaunchedEffect(initial?.id) {
        viewModel.clearManualAiPhotoState()
    }

    DisposableEffect(Unit) {
        onDispose { viewModel.clearManualAiPhotoState() }
    }

    LaunchedEffect(aiPhotoState) {
        val state = aiPhotoState
        if (state is ManualAiPhotoState.Success && state.url.isNotBlank()) {
            fotoUrl = state.url
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pendingCropUri = uri
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { captured ->
        val uri = pendingCameraUri
        if (captured && uri != null) {
            pendingCropUri = uri
        }
    }

    fun launchCameraCapture() {
        runCatching {
            val dir = File(context.cacheDir, "camera_photos").apply { mkdirs() }
            val photoFile = File(dir, "prd_cam_${System.currentTimeMillis()}.jpg")
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                photoFile
            )
            pendingCameraUri = uri
            cameraLauncher.launch(uri)
        }.onFailure { err ->
            viewModel.emitMessage("Gagal membuka kamera: ${err.message}")
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchCameraCapture()
        } else {
            viewModel.emitMessage("Izin kamera ditolak. Anda tetap bisa memilih foto dari Galeri atau AI.")
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Tambah Produk Manual" else "Edit Produk") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = SlateBackground,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, SlateBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            ProductThumbnail(
                                fotoUrl = fotoUrl,
                                name = nama.ifBlank { "Produk" },
                                modifier = Modifier.size(64.dp)
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedButton(
                                        onClick = {
                                            photoPicker.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("manual_product_gallery_button")
                                    ) {
                                        Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Galeri", maxLines = 1)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            val granted = ContextCompat.checkSelfPermission(
                                                context,
                                                Manifest.permission.CAMERA
                                            ) == PackageManager.PERMISSION_GRANTED
                                            if (granted) {
                                                launchCameraCapture()
                                            } else {
                                                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                            }
                                        },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("manual_product_camera_button")
                                    ) {
                                        Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Kamera", maxLines = 1)
                                    }
                                }
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val isAiLoading = aiPhotoState is ManualAiPhotoState.Loading
                            OutlinedButton(
                                onClick = {
                                    viewModel.generateManualProductPhoto(nama, kategori) { generatedUrl ->
                                        fotoUrl = generatedUrl
                                    }
                                },
                                enabled = !isAiLoading && aiImageCooldownSec == 0,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("manual_product_ai_photo_button")
                            ) {
                                if (isAiLoading) {
                                    CircularProgressIndicator(
                                        color = PrimaryBlue,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text("AI Membuat Foto...", color = PrimaryBlue, maxLines = 1)
                                } else if (aiImageCooldownSec > 0) {
                                    Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = SlateTextMuted, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Tunggu ${aiImageCooldownSec}d", color = SlateTextMuted, maxLines = 1)
                                } else {
                                    Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = PrimaryBlue, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = if (fotoUrl.isNotBlank()) "Buat Ulang Foto AI" else "Buat Foto AI",
                                        color = PrimaryBlue,
                                        maxLines = 1
                                    )
                                }
                            }

                            if (fotoUrl.startsWith("file://") || fotoUrl.startsWith("content://") || fotoUrl.startsWith("/")) {
                                IconButton(
                                    onClick = {
                                        pendingCropUri = if (fotoUrl.startsWith("/")) {
                                            Uri.fromFile(File(fotoUrl))
                                        } else {
                                            Uri.parse(fotoUrl)
                                        }
                                    },
                                    modifier = Modifier.testTag("manual_product_crop_photo_button")
                                ) {
                                    Icon(Icons.Default.Crop, contentDescription = "Sesuaikan Area Foto", tint = PrimaryBlue)
                                }
                            }

                            if (fotoUrl.isNotBlank()) {
                                IconButton(
                                    onClick = {
                                        fotoUrl = ""
                                        viewModel.clearManualAiPhotoState()
                                    },
                                    modifier = Modifier.testTag("manual_product_clear_photo_button")
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = "Hapus Foto Produk", tint = DangerRed)
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(
                                onClick = { showAiPhotoPromptDialog = true },
                                enabled = aiPhotoState !is ManualAiPhotoState.Loading && aiImageCooldownSec == 0,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                modifier = Modifier.testTag("manual_product_custom_ai_prompt_button")
                            ) {
                                Text(
                                    text = "Sesuaikan Prompt Foto AI",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (aiPhotoState !is ManualAiPhotoState.Loading && aiImageCooldownSec == 0) PrimaryBlue else SlateTextMuted
                                )
                            }
                        }

                        if (aiPhotoState is ManualAiPhotoState.Success && fotoUrl.isNotBlank()) {
                            Surface(
                                color = SuccessGreenContainer,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, SuccessGreen.copy(alpha = 0.4f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("manual_product_ai_photo_success")
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = SuccessGreen,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Foto produk AI berhasil dibuat dan ditempelkan ke produk ini.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = OnSuccessGreenContainer,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }

                        if (aiPhotoState is ManualAiPhotoState.Error) {
                            val errMsg = (aiPhotoState as ManualAiPhotoState.Error).message
                            Surface(
                                color = DangerRedContainer,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = DangerRed, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = errMsg,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = DangerRed
                                        )
                                    }
                                    TextButton(
                                        enabled = aiImageCooldownSec == 0,
                                        onClick = {
                                            if (nama.isNotBlank()) {
                                                viewModel.generateManualProductPhoto(nama, kategori) { generatedUrl ->
                                                    fotoUrl = generatedUrl
                                                }
                                            } else {
                                                showAiPhotoPromptDialog = true
                                            }
                                        },
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                                    ) {
                                        Text(
                                            text = if (aiImageCooldownSec > 0) {
                                                "Coba Lagi / Generate Ulang (${aiImageCooldownSec}d)"
                                            } else {
                                                "Coba Lagi / Generate Ulang"
                                            },
                                            color = if (aiImageCooldownSec > 0) SlateTextMuted else DangerRed,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(thickness = 0.75.dp, color = SlateBorder.copy(alpha = 0.75f))

                OutlinedTextField(
                    value = nama,
                    onValueChange = { nama = it },
                    label = { Text("Nama Produk *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("manual_product_name"),
                    shape = RoundedCornerShape(12.dp)
                )

                OutlinedTextField(
                    value = kategori,
                    onValueChange = { kategori = it },
                    label = { Text("Kategori") },
                    placeholder = { Text("Misal: Makanan, Minuman") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("manual_product_category"),
                    shape = RoundedCornerShape(12.dp)
                )

                val catSuggestions = remember(kategori, existingCategories) {
                    val q = kategori.trim()
                    if (q.isEmpty()) {
                        existingCategories.take(6)
                    } else {
                        existingCategories.filter {
                            it.contains(q, ignoreCase = true) && !it.equals(q, ignoreCase = true)
                        }.take(6)
                    }
                }
                if (catSuggestions.isNotEmpty()) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth().testTag("manual_category_suggestions")
                    ) {
                        items(catSuggestions, key = { it }) { suggestion ->
                            SuggestionChip(
                                onClick = { kategori = suggestion },
                                label = { Text(suggestion, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }

                HorizontalDivider(thickness = 0.75.dp, color = SlateBorder.copy(alpha = 0.75f))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = hargaBeli,
                        onValueChange = { hargaBeli = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Harga Beli") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    )
                    OutlinedTextField(
                        value = hargaJual,
                        onValueChange = { hargaJual = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Harga Jual *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("manual_product_price"),
                        shape = RoundedCornerShape(12.dp)
                    )
                }

                HorizontalDivider(thickness = 0.75.dp, color = SlateBorder.copy(alpha = 0.75f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Stok Tak Terbatas", style = MaterialTheme.typography.titleSmall, color = SlateTextPrimary)
                        Text(
                            text = "Cocok untuk produk jasa, digital, atau dibuat langsung",
                            style = MaterialTheme.typography.bodySmall,
                            color = SlateTextSecondary
                        )
                    }
                    Switch(
                        checked = isUnlimitedStock,
                        onCheckedChange = { isUnlimitedStock = it },
                        modifier = Modifier.testTag("manual_product_unlimited_switch")
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = if (isUnlimitedStock) "Tak Terbatas" else stok,
                        onValueChange = { if (!isUnlimitedStock) stok = it.filter { ch -> ch.isDigit() } },
                        enabled = !isUnlimitedStock,
                        label = { Text("Stok") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("manual_product_stock_input"),
                        shape = RoundedCornerShape(12.dp)
                    )
                    OutlinedTextField(
                        value = satuan,
                        onValueChange = { satuan = it },
                        label = { Text("Satuan") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    )
                }

                OutlinedTextField(
                    value = kodeBarcode,
                    onValueChange = { kodeBarcode = it },
                    label = { Text("Kode Barcode / QR") },
                    trailingIcon = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { showBarcodeCameraScanner = true },
                                modifier = Modifier.testTag("manual_product_scan_barcode_button")
                            ) {
                                Icon(Icons.Default.QrCodeScanner, contentDescription = "Scan Barcode Produk", tint = PrimaryBlue)
                            }
                            IconButton(onClick = { kodeBarcode = Formatters.generateBarcodeNumber() }) {
                                Icon(Icons.Default.QrCode, contentDescription = "Generate Barcode", tint = PrimaryBlue)
                            }
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().hardwareBarcodeScanner(
                        enabled = scannerSettings.mode != ScannerMode.CAMERA_ONLY,
                        autoSubmitEnterTab = scannerSettings.autoSubmitHid
                    ) { scanned ->
                        kodeBarcode = scanned
                        playBarcodeFeedback(context, scannerSettings)
                    },
                    shape = RoundedCornerShape(12.dp)
                )

                HorizontalDivider(thickness = 0.75.dp, color = SlateBorder.copy(alpha = 0.75f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { showExpiryDatePicker = true },
                        modifier = Modifier.weight(1f).height(48.dp).testTag("manual_product_expiry_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (expiredDate.isBlank()) "Masa Berlaku / Exp (Opsional)" else "Exp: $expiredDate",
                            maxLines = 1
                        )
                    }
                    if (expiredDate.isNotBlank()) {
                        IconButton(
                            onClick = { expiredDate = "" },
                            modifier = Modifier.testTag("manual_product_expiry_clear")
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Hapus Tanggal Kadaluarsa", tint = DangerRed)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        kodeBarcode,
                        nama,
                        kategori,
                        hargaBeli.toLongOrNull() ?: 0L,
                        hargaJual.toLongOrNull() ?: 0L,
                        if (isUnlimitedStock) Product.UNLIMITED_STOCK else (stok.toIntOrNull() ?: 0),
                        satuan,
                        fotoUrl,
                        expiredDate
                    )
                },
                modifier = Modifier.testTag("manual_product_save")
            ) {
                Text("Simpan Produk")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )

    if (showBarcodeCameraScanner) {
        CameraBarcodeScannerDialog(
            onDismiss = { showBarcodeCameraScanner = false },
            scannerSettings = scannerSettings,
            allowContinuous = false,
            onCodeDetected = { code ->
                kodeBarcode = code
                showBarcodeCameraScanner = false
            }
        )
    }

    if (showExpiryDatePicker) {
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = System.currentTimeMillis())
        DatePickerDialog(
            onDismissRequest = { showExpiryDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            expiredDate = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(millis))
                        }
                        showExpiryDatePicker = false
                    }
                ) { Text("Pilih") }
            },
            dismissButton = {
                TextButton(onClick = { showExpiryDatePicker = false }) { Text("Batal") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (pendingCropUri != null) {
        ImageCropDialog(
            imageUri = pendingCropUri!!,
            title = "Sesuaikan Area Foto Produk",
            onDismiss = { pendingCropUri = null },
            onCropped = { croppedUri ->
                pendingCropUri = null
                viewModel.clearManualAiPhotoState()
                viewModel.uploadImage(croppedUri, "produk") { uploadedUrl ->
                    fotoUrl = uploadedUrl
                }
            }
        )
    }

    if (showAiPhotoPromptDialog) {
        var customPrompt by remember { mutableStateOf(nama) }
        AlertDialog(
            onDismissRequest = { showAiPhotoPromptDialog = false },
            icon = { Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = PrimaryBlue) },
            title = { Text("Buat Foto Produk AI") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Masukkan nama atau deskripsi produk untuk dibuatkan foto studio otomatis oleh AI.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateTextSecondary
                    )
                    OutlinedTextField(
                        value = customPrompt,
                        onValueChange = { customPrompt = it },
                        label = { Text("Deskripsi / Nama Produk") },
                        placeholder = { Text("Misal: Es Kopi Susu Gula Aren Cup") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("manual_ai_photo_prompt_input"),
                        shape = RoundedCornerShape(12.dp)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = customPrompt.trim()
                        if (trimmed.isBlank()) {
                            viewModel.emitMessage("Masukkan nama atau deskripsi produk.")
                        } else {
                            if (nama.isBlank()) nama = trimmed
                            showAiPhotoPromptDialog = false
                            viewModel.generateManualProductPhoto(trimmed, kategori) { generatedUrl ->
                                fotoUrl = generatedUrl
                            }
                        }
                    },
                    modifier = Modifier.testTag("manual_ai_photo_generate_confirm")
                ) {
                    Text("Buat Foto AI")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAiPhotoPromptDialog = false }) { Text("Batal") }
            }
        )
    }
}
