package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.Percent
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.model.Product
import com.example.domain.model.ProductDiscount
import com.example.ui.components.ProductThumbnail
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DangerRedContainer
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PrimaryBlueContainer
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateSurfaceVariant
import com.example.ui.theme.SlateTextMuted
import com.example.ui.theme.SlateTextPrimary
import com.example.ui.theme.SlateTextSecondary
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SuccessGreenContainer
import com.example.ui.viewmodel.KasirViewModel
import com.example.util.Formatters

@Composable
fun DiscountManagementScreen(viewModel: KasirViewModel) {
    val products by viewModel.products.collectAsStateWithLifecycle()
    val discounts by viewModel.productDiscounts.collectAsStateWithLifecycle()

    var searchQuery by remember { mutableStateOf("") }
    var filterMode by remember { mutableStateOf("Semua") } // Semua, Sedang Diskon, Belum Diskon
    var editingProduct by remember { mutableStateOf<Product?>(null) }

    val discountByProductId = remember(discounts) {
        discounts.associateBy { it.productId }
    }

    val activeCount = remember(discounts, products) {
        val productIds = products.map { it.id }.toSet()
        discounts.count { it.active && it.discountValue > 0L && it.productId in productIds }
    }

    val filteredProducts = remember(products, discountByProductId, searchQuery, filterMode) {
        products.filter { product ->
            val matchQuery = searchQuery.isBlank() ||
                product.namaProduk.contains(searchQuery, ignoreCase = true) ||
                product.kategori.contains(searchQuery, ignoreCase = true) ||
                product.kodeBarcode.contains(searchQuery, ignoreCase = true)
            val disc = discountByProductId[product.id]
            val matchFilter = when (filterMode) {
                "Sedang Diskon" -> disc != null && disc.discountValue > 0L
                "Belum Diskon" -> disc == null || disc.discountValue <= 0L
                else -> true
            }
            matchQuery && matchFilter
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Header Summary Card
        Surface(
            color = PrimaryBlueContainer.copy(alpha = 0.65f),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, PrimaryBlue.copy(alpha = 0.25f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.LocalOffer, contentDescription = null, tint = PrimaryBlue)
                    Column {
                        Text(
                            text = "Pengaturan Diskon Barang",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = SlateTextPrimary
                        )
                        Text(
                            text = "Diskon aktif otomatis memotong harga di kasir & tampil di struk belanja.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SlateTextSecondary
                        )
                    }
                }
                Surface(
                    color = PureWhite,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, SlateBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "$activeCount",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = PrimaryBlue
                        )
                        Text(
                            text = "Aktif",
                            style = MaterialTheme.typography.labelSmall,
                            color = SlateTextMuted
                        )
                    }
                }
            }
        }

        // Search
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Cari nama barang, kategori, atau barcode...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = {
                if (searchQuery.isNotBlank()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Default.Clear, contentDescription = "Hapus pencarian")
                    }
                }
            },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("discount_search_input"),
            shape = RoundedCornerShape(12.dp)
        )

        // Filter Chips
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Semua", "Sedang Diskon", "Belum Diskon").forEach { option ->
                FilterChip(
                    selected = filterMode == option,
                    onClick = { filterMode = option },
                    label = { Text(option) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = PrimaryBlueContainer,
                        selectedLabelColor = PrimaryBlue
                    )
                )
            }
        }

        // Product Discount List
        if (filteredProducts.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (products.isEmpty()) "Belum ada produk di katalog." else "Tidak ada produk yang cocok dengan pencarian.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SlateTextMuted
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filteredProducts, key = { it.id }) { product ->
                    val disc = discountByProductId[product.id]
                    DiscountProductCard(
                        product = product,
                        discount = disc,
                        onConfigure = { editingProduct = product },
                        onToggleActive = { active ->
                            disc?.let { viewModel.toggleProductDiscount(it, active) }
                        },
                        onDelete = {
                            disc?.let { viewModel.deleteProductDiscount(it) }
                        }
                    )
                }
            }
        }
    }

    editingProduct?.let { targetProduct ->
        val existing = discountByProductId[targetProduct.id]
        DiscountEditorDialog(
            product = targetProduct,
            existingDiscount = existing,
            onDismiss = { editingProduct = null },
            onSave = { type, value, active ->
                viewModel.saveProductDiscount(
                    product = targetProduct,
                    discountType = type,
                    discountValue = value,
                    active = active
                ) {
                    editingProduct = null
                }
            }
        )
    }
}

@Composable
private fun DiscountProductCard(
    product: Product,
    discount: ProductDiscount?,
    onConfigure: () -> Unit,
    onToggleActive: (Boolean) -> Unit,
    onDelete: () -> Unit
) {
    val perUnitCut = discount?.computeDiscountPerUnit(product.hargaJual) ?: 0L
    val finalPrice = (product.hargaJual - perUnitCut).coerceAtLeast(0L)
    val hasActiveDiscount = discount != null && discount.active && perUnitCut > 0L

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = PureWhite),
        border = BorderStroke(1.dp, if (hasActiveDiscount) PrimaryBlue.copy(alpha = 0.45f) else SlateBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ProductThumbnail(
                    fotoUrl = product.fotoUrl,
                    name = product.namaProduk,
                    modifier = Modifier.size(54.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = product.namaProduk,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = SlateTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${product.kategori} • ${product.satuan}",
                        style = MaterialTheme.typography.labelSmall,
                        color = SlateTextMuted
                    )
                    Spacer(Modifier.height(2.dp))
                    if (hasActiveDiscount && discount != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = Formatters.rupiah(product.hargaJual),
                                style = MaterialTheme.typography.labelSmall,
                                color = SlateTextMuted,
                                textDecoration = TextDecoration.LineThrough
                            )
                            Text(
                                text = Formatters.rupiah(finalPrice),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = SuccessGreen
                            )
                            Surface(
                                color = DangerRedContainer,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                val badgeLabel = if (discount.discountType == ProductDiscount.TYPE_PERCENT) {
                                    "-${discount.discountValue}%"
                                } else {
                                    "-${Formatters.rupiah(discount.discountValue)}"
                                }
                                Text(
                                    text = badgeLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = DangerRed,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    } else {
                        Text(
                            text = Formatters.rupiah(product.hargaJual),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = SlateTextPrimary
                        )
                    }
                }

                if (discount != null && discount.discountValue > 0L) {
                    Switch(
                        checked = discount.active,
                        onCheckedChange = onToggleActive,
                        modifier = Modifier.testTag("discount_switch_${product.id}")
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onConfigure,
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .testTag("discount_config_btn_${product.id}"),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, PrimaryBlue.copy(alpha = 0.5f))
                ) {
                    Icon(
                        imageVector = if (discount != null) Icons.Default.Edit else Icons.Default.Percent,
                        contentDescription = null,
                        tint = PrimaryBlue,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (discount != null) "Ubah Diskon" else "Atur Diskon",
                        color = PrimaryBlue,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
                if (discount != null) {
                    OutlinedButton(
                        onClick = onDelete,
                        modifier = Modifier
                            .height(42.dp)
                            .testTag("discount_delete_btn_${product.id}"),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, DangerRed.copy(alpha = 0.4f))
                    ) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = "Hapus diskon",
                            tint = DangerRed,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DiscountEditorDialog(
    product: Product,
    existingDiscount: ProductDiscount?,
    onDismiss: () -> Unit,
    onSave: (type: String, value: Long, active: Boolean) -> Unit
) {
    var discountType by remember(existingDiscount) {
        mutableStateOf(existingDiscount?.discountType ?: ProductDiscount.TYPE_PERCENT)
    }
    var valueText by remember(existingDiscount) {
        mutableStateOf(existingDiscount?.discountValue?.takeIf { it > 0L }?.toString() ?: "")
    }
    var active by remember(existingDiscount) {
        mutableStateOf(existingDiscount?.active ?: true)
    }

    val rawVal = valueText.toLongOrNull() ?: 0L
    val previewDiscount = ProductDiscount(
        productId = product.id,
        productName = product.namaProduk,
        discountType = discountType,
        discountValue = rawVal,
        active = true
    )
    val cutPerUnit = previewDiscount.computeDiscountPerUnit(product.hargaJual)
    val finalPrice = (product.hargaJual - cutPerUnit).coerceAtLeast(0L)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Atur Diskon: ${product.namaProduk}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    color = SlateSurfaceVariant,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Harga Normal", style = MaterialTheme.typography.bodySmall, color = SlateTextSecondary)
                        Text(
                            Formatters.rupiah(product.hargaJual),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Text("Jenis Diskon", style = MaterialTheme.typography.labelMedium, color = SlateTextSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = discountType == ProductDiscount.TYPE_PERCENT,
                        onClick = { discountType = ProductDiscount.TYPE_PERCENT },
                        label = { Text("Persentase (%)") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PrimaryBlueContainer,
                            selectedLabelColor = PrimaryBlue
                        )
                    )
                    FilterChip(
                        selected = discountType == ProductDiscount.TYPE_NOMINAL,
                        onClick = { discountType = ProductDiscount.TYPE_NOMINAL },
                        label = { Text("Nominal (Rp)") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PrimaryBlueContainer,
                            selectedLabelColor = PrimaryBlue
                        )
                    )
                }

                OutlinedTextField(
                    value = valueText,
                    onValueChange = { valueText = it.filter { ch -> ch.isDigit() } },
                    label = {
                        Text(
                            if (discountType == ProductDiscount.TYPE_PERCENT) "Besar Diskon (%)"
                            else "Potongan Harga (Rp)"
                        )
                    },
                    prefix = if (discountType == ProductDiscount.TYPE_NOMINAL) {
                        { Text("Rp ") }
                    } else null,
                    suffix = if (discountType == ProductDiscount.TYPE_PERCENT) {
                        { Text("%") }
                    } else null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("discount_value_input"),
                    shape = RoundedCornerShape(12.dp)
                )

                Surface(
                    color = SuccessGreenContainer.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Potongan per unit", style = MaterialTheme.typography.bodySmall, color = SlateTextSecondary)
                            Text(
                                "-${Formatters.rupiah(cutPerUnit)}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = DangerRed
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Harga Setelah Diskon", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                            Text(
                                Formatters.rupiah(finalPrice),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = SuccessGreen
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Aktifkan Diskon", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = active, onCheckedChange = { active = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(discountType, rawVal, active) },
                enabled = rawVal > 0L,
                modifier = Modifier.testTag("discount_save_button")
            ) {
                Text("Simpan Diskon")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}
