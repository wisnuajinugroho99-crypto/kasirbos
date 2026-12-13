package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.model.CartItem
import com.example.domain.model.Product
import com.example.domain.model.ReturnCalculator
import com.example.domain.model.ReturnResolutionMode
import com.example.domain.model.ReturnedLineItem
import com.example.domain.model.SalesReturnRecord
import com.example.domain.model.TransactionRecord
import com.example.ui.components.EconomicEmptyRow
import com.example.ui.components.EconomicHeaderCell
import com.example.ui.components.EconomicNumericCell
import com.example.ui.components.EconomicTableCard
import com.example.ui.components.EconomicTableDataRow
import com.example.ui.components.EconomicTableFooterRow
import com.example.ui.components.EconomicTableHeaderRow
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
import com.example.ui.theme.SuccessGreenContainer
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberContainer
import com.example.ui.viewmodel.KasirViewModel
import com.example.util.Formatters

private val RETURN_REASONS = listOf(
    "Salah Ukuran / Varian",
    "Barang Rusak / Cacat",
    "Berubah Pikiran",
    "Salah Input Kasir",
    "Penyesuaian Nota"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SalesReturnScreen(viewModel: KasirViewModel) {
    val transactions by viewModel.transactions.collectAsStateWithLifecycle()
    val products by viewModel.products.collectAsStateWithLifecycle()
    val salesReturns by viewModel.salesReturns.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Proses Retur, 1 = Riwayat Retur
    var trxSearch by remember { mutableStateOf("") }
    var selectedTrx by remember { mutableStateOf<TransactionRecord?>(null) }

    var qtyByProduct by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    var restoreStockByProduct by remember { mutableStateOf<Map<String, Boolean>>(emptyMap()) }
    var resolutionMode by remember { mutableStateOf(ReturnResolutionMode.REFUND_CASH) }
    var refundMethod by remember { mutableStateOf("Tunai") }
    var exchangeCart by remember { mutableStateOf<List<CartItem>>(emptyList()) }
    var exchangeDiffMethod by remember { mutableStateOf("Tunai") }
    var alasan by remember { mutableStateOf(RETURN_REASONS.first()) }
    var catatan by remember { mutableStateOf("") }
    var showExchangePicker by remember { mutableStateOf(false) }

    var historyFilter by remember { mutableStateOf("Semua") }
    var historySearch by remember { mutableStateOf("") }
    var detailDialogRecord by remember { mutableStateOf<SalesReturnRecord?>(null) }

    val returnableTransactions = remember(transactions, trxSearch) {
        val eligible = transactions.filter {
            (it.status.equals("Selesai", true) || it.status.equals("Lunas", true)) &&
                it.parseItems().isNotEmpty()
        }
        val q = trxSearch.trim()
        val list = if (q.isEmpty()) eligible.take(15) else eligible.filter {
            it.idTransaksi.contains(q, true) ||
                it.parseCustomerName().contains(q, true) ||
                it.tanggal.contains(q, true)
        }.take(20)
        list
    }

    val totalRestoredUnits = remember(salesReturns) { salesReturns.sumOf { it.stockRestoredCount } }
    val totalReturnNominal = remember(salesReturns) { salesReturns.sumOf { it.totalReturnValue } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SlateBackground)
    ) {
        Surface(color = PureWhite, shadowElevation = 1.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ReturnSummaryPill("Total Retur", "${salesReturns.size} Nota", PrimaryBlue, Modifier.weight(1f))
                ReturnSummaryPill("Nilai Retur", Formatters.rupiah(totalReturnNominal), WarningAmber, Modifier.weight(1f))
                ReturnSummaryPill("Stok Pulih", "$totalRestoredUnits Unit", SuccessGreen, Modifier.weight(1f))
            }
        }

        TabRow(selectedTabIndex = selectedTab, containerColor = PureWhite, contentColor = PrimaryBlue) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("Proses Retur Baru") },
                modifier = Modifier.testTag("retur_tab_new")
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("Riwayat Retur (${salesReturns.size})") },
                modifier = Modifier.testTag("retur_tab_history")
            )
        }

        if (selectedTab == 0) {
            val activeTrx = selectedTrx
            val purchasedItems = remember(activeTrx) { activeTrx?.parseItems().orEmpty() }
            val previousReturned = remember(activeTrx, salesReturns) {
                if (activeTrx == null) emptyList()
                else salesReturns.filter { it.transactionId == activeTrx.idTransaksi }.flatMap { it.parseReturnedItems() }
            }
            val remainingById = remember(purchasedItems, previousReturned) {
                ReturnCalculator.computeRemainingReturnableByProduct(purchasedItems, previousReturned)
            }

            val draftReturnedItems = remember(purchasedItems, qtyByProduct, restoreStockByProduct) {
                purchasedItems.mapNotNull { item ->
                    val q = qtyByProduct[item.productId] ?: 0
                    if (q <= 0) null
                    else {
                        val restore = restoreStockByProduct[item.productId] ?: true
                        ReturnedLineItem(
                            productId = item.productId,
                            namaProduk = item.namaProduk,
                            hargaSatuan = item.hargaJual,
                            qty = q,
                            satuan = item.satuan,
                            restoreStock = restore,
                            kondisi = if (restore) "Layak Jual" else "Rusak / Tidak Dipulihkan"
                        )
                    }
                }
            }
            val totalReturnValue = draftReturnedItems.sumOf { it.subtotal }
            val totalExchangeValue = exchangeCart.sumOf { it.subtotal }
            val netDiff = ReturnCalculator.computeExchangeNetDifference(totalReturnValue, totalExchangeValue)

            LazyColumn(
                modifier = Modifier.fillMaxSize().navigationBarsPadding(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = PureWhite),
                        border = BorderStroke(1.dp, SlateBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.ReceiptLong, contentDescription = null, tint = PrimaryBlue)
                                Spacer(Modifier.width(8.dp))
                                Text("1. Pilih Transaksi Penjualan", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            }
                            OutlinedTextField(
                                value = trxSearch,
                                onValueChange = { trxSearch = it },
                                placeholder = { Text("Cari nomor struk (TRX-...) atau nama pelanggan...") },
                                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("retur_trx_search_input"),
                                shape = RoundedCornerShape(12.dp)
                            )
                            if (activeTrx != null) {
                                Surface(
                                    color = PrimaryBlueContainer.copy(alpha = 0.5f),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, PrimaryBlue),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(activeTrx.idTransaksi, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = PrimaryBlue)
                                            Text(
                                                "${activeTrx.tanggal} ${activeTrx.waktu} • ${activeTrx.parseCustomerName().ifBlank { "Pelanggan Umum" }}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = SlateTextSecondary
                                            )
                                            Text("Total Nota: ${Formatters.rupiah(activeTrx.totalHarga)}", style = MaterialTheme.typography.labelMedium, color = SuccessGreen)
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                selectedTrx = null
                                                qtyByProduct = emptyMap()
                                                restoreStockByProduct = emptyMap()
                                                exchangeCart = emptyList()
                                            },
                                            modifier = Modifier.height(48.dp)
                                        ) { Text("Ganti") }
                                    }
                                }
                            } else if (returnableTransactions.isEmpty()) {
                                Text("Belum ada transaksi lunas dengan item untuk diretur.", style = MaterialTheme.typography.bodySmall, color = SlateTextMuted)
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    returnableTransactions.forEach { trx ->
                                        Surface(
                                            color = SlateBackground,
                                            shape = RoundedCornerShape(10.dp),
                                            border = BorderStroke(1.dp, SlateBorder),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    selectedTrx = trx
                                                    qtyByProduct = emptyMap()
                                                    restoreStockByProduct = emptyMap()
                                                    exchangeCart = emptyList()
                                                }
                                                .testTag("retur_pick_trx_${trx.idTransaksi}")
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(12.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(trx.idTransaksi, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                                    Text(
                                                        "${trx.tanggal} ${trx.waktu} • ${trx.parseCustomerName().ifBlank { "Pelanggan Umum" }}",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = SlateTextSecondary
                                                    )
                                                }
                                                Text(Formatters.rupiah(trx.totalHarga), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = PrimaryBlue)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (activeTrx != null) {
                    item {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = PureWhite),
                            border = BorderStroke(1.dp, SlateBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Inventory2, contentDescription = null, tint = PrimaryBlue)
                                    Spacer(Modifier.width(8.dp))
                                    Text("2. Pilih Barang Retur & Pemulihan Stok", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                }
                                purchasedItems.forEach { item ->
                                    val maxQty = remainingById[item.productId] ?: 0
                                    val currentQty = qtyByProduct[item.productId] ?: 0
                                    val restoreStock = restoreStockByProduct[item.productId] ?: true
                                    Surface(
                                        color = SlateBackground,
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, if (currentQty > 0) PrimaryBlue else SlateBorder),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(item.namaProduk, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                                    Text(
                                                        "${Formatters.rupiah(item.hargaJual)}/${item.satuan} • Bisa diretur: $maxQty",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = if (maxQty > 0) SlateTextSecondary else DangerRed
                                                    )
                                                }
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    IconButton(
                                                        onClick = {
                                                            if (currentQty > 0) qtyByProduct = qtyByProduct + (item.productId to (currentQty - 1))
                                                        },
                                                        enabled = currentQty > 0
                                                    ) { Icon(Icons.Default.Remove, contentDescription = "Kurangi retur") }
                                                    Text("$currentQty", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                                    IconButton(
                                                        onClick = {
                                                            if (currentQty < maxQty) qtyByProduct = qtyByProduct + (item.productId to (currentQty + 1))
                                                        },
                                                        enabled = currentQty < maxQty,
                                                        modifier = Modifier.testTag("retur_inc_${item.productId}")
                                                    ) { Icon(Icons.Default.Add, contentDescription = "Tambah retur", tint = PrimaryBlue) }
                                                }
                                            }
                                            if (currentQty > 0) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        text = if (restoreStock) "Pulihkan otomatis ke stok gudang (+$currentQty)" else "Barang rusak (tidak masuk stok layak jual)",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = if (restoreStock) SuccessGreen else DangerRed,
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    Switch(
                                                        checked = restoreStock,
                                                        onCheckedChange = { restoreStockByProduct = restoreStockByProduct + (item.productId to it) }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = PureWhite),
                            border = BorderStroke(1.dp, SlateBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.SwapHoriz, contentDescription = null, tint = PrimaryBlue)
                                    Spacer(Modifier.width(8.dp))
                                    Text("3. Penyelesaian & Penyesuaian Nota", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                }
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    ReturnResolutionMode.entries.forEach { mode ->
                                        FilterChip(
                                            selected = resolutionMode == mode,
                                            onClick = { resolutionMode = mode },
                                            label = { Text(mode.label) },
                                            modifier = Modifier.testTag("retur_mode_${mode.name.lowercase()}"),
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = PrimaryBlue,
                                                selectedLabelColor = PureWhite
                                            )
                                        )
                                    }
                                }

                                when (resolutionMode) {
                                    ReturnResolutionMode.REFUND_CASH -> {
                                        Text("Metode Pengembalian Dana", style = MaterialTheme.typography.labelLarge)
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            listOf("Tunai", "Non-Tunai").forEach { m ->
                                                FilterChip(
                                                    selected = refundMethod == m,
                                                    onClick = { refundMethod = m },
                                                    label = { Text(m) }
                                                )
                                            }
                                        }
                                    }
                                    ReturnResolutionMode.STORE_CREDIT -> {
                                        val custHint = activeTrx.parseCustomerName().ifBlank { activeTrx.parseCustomerPhone() }
                                        Surface(
                                            color = if (custHint.isNotBlank()) SuccessGreenContainer else WarningAmberContainer,
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = if (custHint.isNotBlank()) {
                                                    "Nilai retur ${Formatters.rupiah(totalReturnValue)} akan ditambahkan ke Saldo Kredit '$custHint' untuk transaksi berikutnya."
                                                } else {
                                                    "Transaksi ini tidak memiliki nama/HP pelanggan. Gunakan Refund Tunai/Transfer atau Tukar Barang."
                                                },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = SlateTextPrimary,
                                                modifier = Modifier.padding(10.dp)
                                            )
                                        }
                                    }
                                    ReturnResolutionMode.EXCHANGE_GOODS -> {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text("Barang Pengganti (${exchangeCart.size} item)", style = MaterialTheme.typography.labelLarge)
                                            OutlinedButton(
                                                onClick = { showExchangePicker = true },
                                                modifier = Modifier.height(48.dp).testTag("retur_add_exchange_button")
                                            ) {
                                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Pilih Barang")
                                            }
                                        }
                                        exchangeCart.forEach { ex ->
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text("${ex.qty}x ${ex.namaProduk}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                                    Text(Formatters.rupiah(ex.subtotal), style = MaterialTheme.typography.labelSmall, color = PrimaryBlue)
                                                }
                                                IconButton(onClick = { exchangeCart = exchangeCart.filterNot { it.productId == ex.productId } }) {
                                                    Icon(Icons.Default.Remove, contentDescription = "Hapus pengganti", tint = DangerRed)
                                                }
                                            }
                                        }
                                        if (netDiff != 0L) {
                                            Surface(
                                                color = if (netDiff > 0L) PrimaryBlueContainer else SuccessGreenContainer,
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    Text(
                                                        text = if (netDiff > 0L) "Pelanggan Tambah Bayar: ${Formatters.rupiah(netDiff)}" else "Toko Kembalikan Selisih: ${Formatters.rupiah(-netDiff)}",
                                                        style = MaterialTheme.typography.labelLarge,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (netDiff > 0L) PrimaryBlue else SuccessGreen
                                                    )
                                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                        val settleOptions = if (netDiff < 0L) listOf("Tunai", "Non-Tunai", "Saldo") else listOf("Tunai", "Non-Tunai")
                                                        settleOptions.forEach { opt ->
                                                            FilterChip(
                                                                selected = exchangeDiffMethod == opt,
                                                                onClick = { exchangeDiffMethod = opt },
                                                                label = { Text(opt) }
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                HorizontalDivider(color = SlateBorder)
                                Text("Alasan Retur", style = MaterialTheme.typography.labelLarge)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    RETURN_REASONS.forEach { r ->
                                        FilterChip(selected = alasan == r, onClick = { alasan = r }, label = { Text(r) })
                                    }
                                }
                                OutlinedTextField(
                                    value = catatan,
                                    onValueChange = { catatan = it },
                                    label = { Text("Catatan Penyesuaian Nota (Opsional)") },
                                    maxLines = 2,
                                    modifier = Modifier.fillMaxWidth().testTag("retur_note_input"),
                                    shape = RoundedCornerShape(12.dp)
                                )

                                Surface(
                                    color = PrimaryBlueContainer.copy(alpha = 0.45f),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("Total Nilai Retur", style = MaterialTheme.typography.bodyMedium)
                                            Text(Formatters.rupiah(totalReturnValue), fontWeight = FontWeight.Bold, color = PrimaryBlue)
                                        }
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("Stok Dipulihkan ke Gudang", style = MaterialTheme.typography.bodySmall, color = SlateTextSecondary)
                                            Text("${draftReturnedItems.filter { it.restoreStock }.sumOf { it.qty }} Unit", fontWeight = FontWeight.SemiBold, color = SuccessGreen)
                                        }
                                    }
                                }

                                Button(
                                    onClick = {
                                        viewModel.submitSalesReturn(
                                            transactionId = activeTrx.idTransaksi,
                                            returnedItems = draftReturnedItems,
                                            resolutionMode = resolutionMode,
                                            paymentMethod = refundMethod,
                                            exchangeItems = exchangeCart,
                                            exchangeDifferenceSettlement = exchangeDiffMethod,
                                            alasan = alasan,
                                            catatan = catatan
                                        ) { saved ->
                                            selectedTrx = null
                                            qtyByProduct = emptyMap()
                                            restoreStockByProduct = emptyMap()
                                            exchangeCart = emptyList()
                                            catatan = ""
                                            detailDialogRecord = saved
                                            selectedTab = 1
                                        }
                                    },
                                    enabled = draftReturnedItems.isNotEmpty() &&
                                        (resolutionMode != ReturnResolutionMode.EXCHANGE_GOODS || exchangeCart.isNotEmpty()),
                                    modifier = Modifier.fillMaxWidth().height(52.dp).testTag("retur_submit_button"),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)
                                ) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Proses Retur & Pulihkan Stok", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        } else {
            val filteredReturns = remember(salesReturns, historyFilter, historySearch) {
                val q = historySearch.trim()
                salesReturns.filter { r ->
                    val modeMatch = when (historyFilter) {
                        "Refund" -> r.modeEnum() == ReturnResolutionMode.REFUND_CASH
                        "Saldo Kredit" -> r.modeEnum() == ReturnResolutionMode.STORE_CREDIT
                        "Tukar Barang" -> r.modeEnum() == ReturnResolutionMode.EXCHANGE_GOODS
                        else -> true
                    }
                    val textMatch = q.isEmpty() || r.id.contains(q, true) || r.transactionId.contains(q, true) ||
                        r.customerName.contains(q, true) || r.alasan.contains(q, true)
                    modeMatch && textMatch
                }
            }

            Column(modifier = Modifier.fillMaxSize()) {
                Surface(color = PureWhite, shadowElevation = 1.dp) {
                    Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = historySearch,
                            onValueChange = { historySearch = it },
                            placeholder = { Text("Cari ID retur, nomor struk, atau pelanggan...") },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("retur_history_search"),
                            shape = RoundedCornerShape(12.dp)
                        )
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("Semua", "Refund", "Saldo Kredit", "Tukar Barang").forEach { f ->
                                FilterChip(selected = historyFilter == f, onClick = { historyFilter = f }, label = { Text(f) })
                            }
                        }
                    }
                }
                LazyColumn(
                    modifier = Modifier.fillMaxSize().navigationBarsPadding(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        val totalReturnVal = filteredReturns.sumOf { it.totalReturnValue }
                        val totalRestoredStock = filteredReturns.sumOf { it.stockRestoredCount }
                        EconomicTableCard(
                            title = "Tabel Laporan Retur Penjualan",
                            subtitle = "Filter: $historyFilter • ${filteredReturns.size} transaksi retur • Ketuk baris untuk detail",
                            scrollableHorizontally = true,
                            minScrollTableWidth = 600.dp,
                            modifier = Modifier.testTag("retur_history_table")
                        ) {
                            EconomicTableHeaderRow {
                                EconomicHeaderCell("Tgl & ID / Nota", modifier = Modifier.weight(1.75f))
                                EconomicHeaderCell("Pelanggan", modifier = Modifier.weight(1.1f))
                                EconomicHeaderCell("Mode", modifier = Modifier.weight(0.9f), align = TextAlign.Center)
                                EconomicHeaderCell("Stok", modifier = Modifier.weight(0.55f), align = TextAlign.End)
                                EconomicHeaderCell("Nilai Retur (Rp)", modifier = Modifier.weight(1.25f), align = TextAlign.End)
                            }
                            if (filteredReturns.isEmpty()) {
                                EconomicEmptyRow("Belum ada riwayat retur penjualan untuk filter ini.")
                            } else {
                                filteredReturns.forEachIndexed { idx, rec ->
                                    EconomicTableDataRow(
                                        index = idx,
                                        onClick = { detailDialogRecord = rec }
                                    ) {
                                        Column(modifier = Modifier.weight(1.75f)) {
                                            Text(
                                                text = "${rec.id} • Ref ${rec.transactionId.takeLast(8)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = SlateTextPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${rec.tanggal} ${rec.waktu} • ${rec.alasan}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = SlateTextMuted,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Text(
                                            text = rec.customerName.ifBlank { "Pelanggan Umum" },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = SlateTextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1.1f)
                                        )
                                        Text(
                                            text = rec.modeEnum().shortLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = PrimaryBlue,
                                            textAlign = TextAlign.Center,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(0.9f)
                                        )
                                        EconomicNumericCell(
                                            text = if (rec.stockRestoredCount > 0) "+${rec.stockRestoredCount}" else "-",
                                            color = if (rec.stockRestoredCount > 0) SuccessGreen else SlateTextMuted,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.weight(0.55f)
                                        )
                                        EconomicNumericCell(
                                            text = Formatters.rupiah(rec.totalReturnValue),
                                            color = DangerRed,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.weight(1.25f)
                                        )
                                    }
                                }
                                EconomicTableFooterRow {
                                    Text(
                                        text = "TOTAL RETUR (${filteredReturns.size} NOTA)",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = SlateTextPrimary,
                                        modifier = Modifier.weight(3.75f)
                                    )
                                    EconomicNumericCell(
                                        text = "+$totalRestoredStock",
                                        color = SuccessGreen,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(0.55f)
                                    )
                                    EconomicNumericCell(
                                        text = Formatters.rupiah(totalReturnVal),
                                        color = DangerRed,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1.25f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showExchangePicker) {
        ExchangeProductPickerDialog(
            products = products,
            onDismiss = { showExchangePicker = false },
            onSelectProduct = { prod ->
                val existing = exchangeCart.firstOrNull { it.productId == prod.id }
                val nextQty = (existing?.qty ?: 0) + 1
                if (prod.isUnlimitedStock || nextQty <= prod.stok) {
                    val newItem = CartItem(
                        productId = prod.id,
                        kodeBarcode = prod.kodeBarcode,
                        namaProduk = prod.namaProduk,
                        hargaJual = prod.hargaJual,
                        qty = nextQty,
                        satuan = prod.satuan,
                        fotoUrl = prod.fotoUrl
                    )
                    exchangeCart = if (existing == null) exchangeCart + newItem else exchangeCart.map {
                        if (it.productId == prod.id) newItem else it
                    }
                } else {
                    viewModel.emitMessage("Stok '${prod.namaProduk}' tidak mencukupi.")
                }
                showExchangePicker = false
            }
        )
    }

    if (detailDialogRecord != null) {
        SalesReturnNotaDialog(record = detailDialogRecord!!, onDismiss = { detailDialogRecord = null })
    }
}

@Composable
private fun ReturnSummaryPill(title: String, value: String, color: androidx.compose.ui.graphics.Color, modifier: Modifier = Modifier) {
    Surface(
        color = color.copy(alpha = 0.08f),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, color.copy(alpha = 0.25f)),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(title, style = MaterialTheme.typography.labelSmall, color = SlateTextSecondary)
            Text(value, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = color)
        }
    }
}
