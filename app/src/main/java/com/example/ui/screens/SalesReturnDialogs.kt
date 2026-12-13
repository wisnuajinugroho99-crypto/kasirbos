package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.Product
import com.example.domain.model.ReturnResolutionMode
import com.example.domain.model.SalesReturnRecord
import com.example.ui.theme.DangerRed
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.SlateBackground
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateTextPrimary
import com.example.ui.theme.SlateTextSecondary
import com.example.ui.theme.SuccessGreen
import com.example.util.Formatters

@Composable
fun ExchangeProductPickerDialog(
    products: List<Product>,
    onDismiss: () -> Unit,
    onSelectProduct: (Product) -> Unit
) {
    var search by remember { mutableStateOf("") }
    val filtered = remember(products, search) {
        val q = search.trim()
        products.filter { prod ->
            (prod.isUnlimitedStock || prod.stok > 0) &&
                (q.isEmpty() || prod.namaProduk.contains(q, true) || prod.kodeBarcode.contains(q, true))
        }.take(25)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pilih Barang Pengganti") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Cari nama produk atau barcode...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("retur_exchange_search"),
                    shape = RoundedCornerShape(12.dp)
                )
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (filtered.isEmpty()) {
                        item {
                            Text("Tidak ada produk dengan stok tersedia.", style = MaterialTheme.typography.bodySmall, color = SlateTextSecondary)
                        }
                    } else {
                        items(filtered, key = { it.id }) { p ->
                            Surface(
                                color = SlateBackground,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, SlateBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectProduct(p) }
                                    .testTag("retur_exchange_pick_${p.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(p.namaProduk, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                        Text("Stok: ${p.displayStock()}", style = MaterialTheme.typography.bodySmall, color = SlateTextSecondary)
                                    }
                                    Text(Formatters.rupiah(p.hargaJual), fontWeight = FontWeight.Bold, color = PrimaryBlue)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            OutlinedButton(onClick = onDismiss) { Text("Tutup") }
        }
    )
}

@Composable
fun SalesReturnNotaDialog(
    record: SalesReturnRecord,
    onDismiss: () -> Unit
) {
    val returned = remember(record) { record.parseReturnedItems() }
    val exchanged = remember(record) { record.parseExchangeItems() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nota Retur & Penyesuaian") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("No. Retur: ${record.id}", fontWeight = FontWeight.Bold, color = PrimaryBlue)
                Text("Ref Transaksi: ${record.transactionId}", style = MaterialTheme.typography.bodySmall)
                Text("Tanggal: ${record.tanggal} ${record.waktu} • Petugas: ${record.kasir}", style = MaterialTheme.typography.bodySmall)
                if (record.customerName.isNotBlank()) {
                    Text("Pelanggan: ${record.customerName}", style = MaterialTheme.typography.bodySmall)
                }
                Text("Penyelesaian: ${record.modeEnum().label} (${record.paymentMethod})", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Text("Alasan: ${record.alasan}", style = MaterialTheme.typography.bodySmall, color = SlateTextSecondary)
                if (record.catatan.isNotBlank()) {
                    Text("Catatan: ${record.catatan}", style = MaterialTheme.typography.bodySmall, color = SlateTextSecondary)
                }

                HorizontalDivider(color = SlateBorder)
                Text("Barang Diretur:", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                returned.forEach { item ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${item.qty} ${item.satuan} x ${item.namaProduk}", style = MaterialTheme.typography.bodySmall)
                            Text(
                                if (item.restoreStock) "Dipulihkan ke stok gudang" else "Tidak dipulihkan (${item.kondisi})",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (item.restoreStock) SuccessGreen else DangerRed
                            )
                        }
                        Text(Formatters.rupiah(item.subtotal), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                    }
                }

                if (record.modeEnum() == ReturnResolutionMode.EXCHANGE_GOODS && exchanged.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    HorizontalDivider(color = SlateBorder)
                    Text("Barang Pengganti:", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    exchanged.forEach { item ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${item.qty} ${item.satuan} x ${item.namaProduk}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                            Text(Formatters.rupiah(item.subtotal), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                HorizontalDivider(color = SlateBorder)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Total Nilai Retur", fontWeight = FontWeight.Bold, color = SlateTextPrimary)
                    Text(Formatters.rupiah(record.totalReturnValue), fontWeight = FontWeight.Bold, color = PrimaryBlue)
                }
                if (record.totalExchangeValue > 0L) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Total Barang Pengganti", style = MaterialTheme.typography.bodySmall)
                        Text(Formatters.rupiah(record.totalExchangeValue), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                    }
                }
                if (record.netAdjustmentAmount != 0L) {
                    val diffLabel = if (record.netAdjustmentAmount > 0L) "Selisih Dibayar Pelanggan" else "Selisih Dikembalikan Toko"
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(diffLabel, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            Formatters.rupiah(kotlin.math.abs(record.netAdjustmentAmount)),
                            fontWeight = FontWeight.Bold,
                            color = if (record.netAdjustmentAmount > 0L) SuccessGreen else DangerRed
                        )
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Unit Stok Dipulihkan", style = MaterialTheme.typography.bodySmall)
                    Text("+${record.stockRestoredCount} unit", fontWeight = FontWeight.Bold, color = SuccessGreen)
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss, modifier = Modifier.testTag("retur_nota_close_button")) {
                Text("Selesai")
            }
        }
    )
}
