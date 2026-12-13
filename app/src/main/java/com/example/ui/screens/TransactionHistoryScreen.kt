package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.model.CashFlowRecord
import com.example.domain.model.TransactionRecord
import com.example.ui.components.ReceiptPreviewDialog
import com.example.ui.components.ReportExcelActionBar
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DangerRedContainer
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
import com.example.util.ReportExcelCodec
import com.example.util.ReportExcelType
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class HistoryFilterMode { SEMUA, TANGGAL_SPESIFIK, RENTANG_TANGGAL }

enum class HistoryTypeFilter(val label: String) {
    SEMUA("Semua"),
    PENJUALAN("Penjualan"),
    KAS_MASUK("Kas Masuk"),
    KAS_KELUAR("Kas Keluar")
}

enum class SalesStatusFilter(val label: String) {
    SEMUA("Semua Status"),
    LUNAS("Lunas"),
    BELUM_LUNAS("Belum Lunas")
}

sealed interface HistoryEntry {
    val uniqueKey: String
    val rawId: String
    val tanggal: String
    val waktu: String

    data class Sale(val transaction: TransactionRecord) : HistoryEntry {
        override val uniqueKey: String = "TRX:${transaction.idTransaksi}"
        override val rawId: String = transaction.idTransaksi
        override val tanggal: String = transaction.tanggal
        override val waktu: String = transaction.waktu
    }

    data class CashFlow(val cashFlow: CashFlowRecord) : HistoryEntry {
        override val uniqueKey: String = "KAS:${cashFlow.idKas}"
        override val rawId: String = cashFlow.idKas
        override val tanggal: String = cashFlow.tanggal
        override val waktu: String = cashFlow.waktu
    }
}

object TransactionHistoryHelper {
    fun buildCombinedHistory(
        transactions: List<TransactionRecord>,
        cashFlows: List<CashFlowRecord>,
        filterMode: HistoryFilterMode,
        typeFilter: HistoryTypeFilter,
        specificDate: String,
        startDate: String,
        endDate: String
    ): List<HistoryEntry> = buildCombinedHistoryWithStatus(
        transactions = transactions,
        cashFlows = cashFlows,
        filterMode = filterMode,
        typeFilter = typeFilter,
        statusFilter = SalesStatusFilter.LUNAS,
        specificDate = specificDate,
        startDate = startDate,
        endDate = endDate
    )

    fun buildCombinedHistoryWithStatus(
        transactions: List<TransactionRecord>,
        cashFlows: List<CashFlowRecord>,
        filterMode: HistoryFilterMode,
        typeFilter: HistoryTypeFilter,
        statusFilter: SalesStatusFilter,
        specificDate: String,
        startDate: String,
        endDate: String
    ): List<HistoryEntry> {
        fun matchesDate(tanggal: String): Boolean = when (filterMode) {
            HistoryFilterMode.SEMUA -> true
            HistoryFilterMode.TANGGAL_SPESIFIK -> tanggal == specificDate
            HistoryFilterMode.RENTANG_TANGGAL -> tanggal in startDate..endDate
        }

        val sales = if (typeFilter == HistoryTypeFilter.SEMUA || typeFilter == HistoryTypeFilter.PENJUALAN) {
            transactions.filter { trx ->
                if (trx.status.equals("Digabung", true)) return@filter false
                val isCompleted = trx.status.equals("Selesai", true) || trx.status.equals("Lunas", true)
                val statusOk = when (statusFilter) {
                    SalesStatusFilter.SEMUA -> true
                    SalesStatusFilter.LUNAS -> isCompleted
                    SalesStatusFilter.BELUM_LUNAS -> !isCompleted
                }
                statusOk && matchesDate(trx.tanggal)
            }.map { HistoryEntry.Sale(it) }
        } else {
            emptyList()
        }

        val flows = when (typeFilter) {
            HistoryTypeFilter.SEMUA -> cashFlows.filter { matchesDate(it.tanggal) }
            HistoryTypeFilter.KAS_MASUK -> cashFlows.filter {
                it.jenisTransaksi.equals("Masuk", true) && matchesDate(it.tanggal)
            }
            HistoryTypeFilter.KAS_KELUAR -> cashFlows.filter {
                it.jenisTransaksi.equals("Keluar", true) && matchesDate(it.tanggal)
            }
            HistoryTypeFilter.PENJUALAN -> emptyList()
        }.map { HistoryEntry.CashFlow(it) }

        return (sales + flows).sortedWith(
            compareByDescending<HistoryEntry> { it.tanggal }
                .thenByDescending { it.waktu }
                .thenByDescending { it.rawId }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionHistoryScreen(viewModel: KasirViewModel) {
    val transactions by viewModel.transactions.collectAsStateWithLifecycle()
    val cashFlows by viewModel.cashFlows.collectAsStateWithLifecycle()
    val storeSettings by viewModel.storeSettings.collectAsStateWithLifecycle()

    var filterMode by remember { mutableStateOf(HistoryFilterMode.SEMUA) }
    var typeFilter by remember { mutableStateOf(HistoryTypeFilter.SEMUA) }
    var statusFilter by remember { mutableStateOf(SalesStatusFilter.SEMUA) }
    var specificDate by remember { mutableStateOf(Formatters.todayDate()) }
    var startDate by remember { mutableStateOf(Formatters.todayDate()) }
    var endDate by remember { mutableStateOf(Formatters.todayDate()) }
    var activeDateTarget by remember { mutableStateOf<String?>(null) } // "specific", "start", "end"
    var selectedReceipt by remember { mutableStateOf<TransactionRecord?>(null) }

    // Entries filtered by date + status (for summary totals) and by date+type+status (for list)
    val periodEntries = remember(transactions, cashFlows, filterMode, statusFilter, specificDate, startDate, endDate) {
        TransactionHistoryHelper.buildCombinedHistoryWithStatus(
            transactions = transactions,
            cashFlows = cashFlows,
            filterMode = filterMode,
            typeFilter = HistoryTypeFilter.SEMUA,
            statusFilter = statusFilter,
            specificDate = specificDate,
            startDate = startDate,
            endDate = endDate
        )
    }

    val filteredEntries = remember(transactions, cashFlows, filterMode, typeFilter, statusFilter, specificDate, startDate, endDate) {
        TransactionHistoryHelper.buildCombinedHistoryWithStatus(
            transactions = transactions,
            cashFlows = cashFlows,
            filterMode = filterMode,
            typeFilter = typeFilter,
            statusFilter = statusFilter,
            specificDate = specificDate,
            startDate = startDate,
            endDate = endDate
        )
    }

    val periodSales = remember(periodEntries) {
        periodEntries.filterIsInstance<HistoryEntry.Sale>().map { it.transaction }
    }
    val jumlahTransaksi = periodSales.size
    val totalPenjualan = remember(periodSales) {
        periodSales.sumOf { it.totalHarga }
    }
    val totalProdukTerjual = remember(periodSales) {
        periodSales.sumOf { trx -> trx.parseItems().sumOf { it.qty } }
    }
    val totalTerbayar = remember(periodSales) {
        periodSales.sumOf { trx ->
            val isPaidDone = trx.status.equals("Selesai", true) || trx.status.equals("Lunas", true)
            if (isPaidDone) trx.totalHarga else trx.bayar.coerceIn(0L, trx.totalHarga)
        }
    }
    val totalKasMasuk = remember(periodEntries) {
        periodEntries.filterIsInstance<HistoryEntry.CashFlow>()
            .filter { it.cashFlow.jenisTransaksi.equals("Masuk", true) }
            .sumOf { it.cashFlow.nominal }
    }
    val totalKasKeluar = remember(periodEntries) {
        periodEntries.filterIsInstance<HistoryEntry.CashFlow>()
            .filter { it.cashFlow.jenisTransaksi.equals("Keluar", true) }
            .sumOf { it.cashFlow.nominal }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SlateBackground)
    ) {
        Surface(color = PureWhite, shadowElevation = 2.dp) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = filterMode == HistoryFilterMode.SEMUA,
                        onClick = { filterMode = HistoryFilterMode.SEMUA },
                        label = { Text("Semua") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PrimaryBlue,
                            selectedLabelColor = PureWhite
                        )
                    )
                    FilterChip(
                        selected = filterMode == HistoryFilterMode.TANGGAL_SPESIFIK,
                        onClick = { filterMode = HistoryFilterMode.TANGGAL_SPESIFIK },
                        label = { Text("Tanggal") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PrimaryBlue,
                            selectedLabelColor = PureWhite
                        )
                    )
                    FilterChip(
                        selected = filterMode == HistoryFilterMode.RENTANG_TANGGAL,
                        onClick = { filterMode = HistoryFilterMode.RENTANG_TANGGAL },
                        label = { Text("Rentang Tanggal") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PrimaryBlue,
                            selectedLabelColor = PureWhite
                        )
                    )
                }

                // Category filter: Penjualan + Kas Masuk + Kas Keluar
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HistoryTypeFilter.entries.forEach { option ->
                        val chipColor = when (option) {
                            HistoryTypeFilter.KAS_MASUK -> SuccessGreen
                            HistoryTypeFilter.KAS_KELUAR -> DangerRed
                            else -> PrimaryBlue
                        }
                        FilterChip(
                            selected = typeFilter == option,
                            onClick = { typeFilter = option },
                            label = { Text(option.label) },
                            modifier = Modifier.testTag("history_type_${option.name.lowercase()}"),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = chipColor.copy(alpha = 0.14f),
                                selectedLabelColor = chipColor
                            )
                        )
                    }
                }

                // Status Filter: Semua / Lunas / Belum Lunas
                if (typeFilter == HistoryTypeFilter.SEMUA || typeFilter == HistoryTypeFilter.PENJUALAN) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SalesStatusFilter.entries.forEach { st ->
                            val stColor = when (st) {
                                SalesStatusFilter.LUNAS -> SuccessGreen
                                SalesStatusFilter.BELUM_LUNAS -> DangerRed
                                SalesStatusFilter.SEMUA -> PrimaryBlue
                            }
                            FilterChip(
                                selected = statusFilter == st,
                                onClick = { statusFilter = st },
                                label = { Text(st.label) },
                                modifier = Modifier.testTag("history_status_${st.name.lowercase()}"),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = stColor.copy(alpha = 0.14f),
                                    selectedLabelColor = stColor
                                )
                            )
                        }
                    }
                }

                when (filterMode) {
                    HistoryFilterMode.TANGGAL_SPESIFIK -> {
                        OutlinedButton(
                            onClick = { activeDateTarget = "specific" },
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.CalendarToday, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Tanggal: ${Formatters.formatDateDisplay(specificDate)}")
                        }
                    }
                    HistoryFilterMode.RENTANG_TANGGAL -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { activeDateTarget = "start" },
                                modifier = Modifier.weight(1f).height(48.dp),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Dari: $startDate", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { activeDateTarget = "end" },
                                modifier = Modifier.weight(1f).height(48.dp),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Sampai: $endDate", maxLines = 1)
                            }
                        }
                    }
                    HistoryFilterMode.SEMUA -> Unit
                }

                // Rekapitulasi Card (Jumlah Transaksi, Omzet, Produk Terjual, Total Terbayar + Arus Kas)
                Surface(
                    color = PrimaryBlueContainer.copy(alpha = 0.52f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Rekapitulasi Penjualan",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = PrimaryBlue
                            )
                            Surface(
                                color = PureWhite,
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(
                                    text = "${filteredEntries.size} Riwayat",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = SlateTextPrimary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Jumlah Transaksi", style = MaterialTheme.typography.labelSmall, color = SlateTextSecondary)
                                Text(
                                    text = "$jumlahTransaksi Transaksi",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = SlateTextPrimary,
                                    modifier = Modifier.testTag("history_total_transaksi")
                                )
                            }
                            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                                Text("Omzet", style = MaterialTheme.typography.labelSmall, color = SlateTextSecondary)
                                Text(
                                    text = Formatters.rupiah(totalPenjualan),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = PrimaryBlue,
                                    modifier = Modifier.testTag("history_total_omzet")
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Produk Terjual", style = MaterialTheme.typography.labelSmall, color = SlateTextSecondary)
                                Text(
                                    text = "$totalProdukTerjual item",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = SlateTextPrimary,
                                    modifier = Modifier.testTag("history_total_qty_sold")
                                )
                            }
                            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                                Text("Total Terbayar", style = MaterialTheme.typography.labelSmall, color = SlateTextSecondary)
                                Text(
                                    text = Formatters.rupiah(totalTerbayar),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = SuccessGreen,
                                    modifier = Modifier.testTag("history_total_terbayar")
                                )
                            }
                        }
                        HorizontalDivider(color = PrimaryBlue.copy(alpha = 0.16f))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text("Kas Masuk", style = MaterialTheme.typography.labelSmall, color = SlateTextSecondary)
                                Text(
                                    text = "+ ${Formatters.rupiah(totalKasMasuk)}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = SuccessGreen,
                                    modifier = Modifier.testTag("history_total_kas_masuk")
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("Kas Keluar", style = MaterialTheme.typography.labelSmall, color = SlateTextSecondary)
                                Text(
                                    text = "- ${Formatters.rupiah(totalKasKeluar)}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = DangerRed,
                                    modifier = Modifier.testTag("history_total_kas_keluar")
                                )
                            }
                        }
                    }
                }

                ReportExcelActionBar(
                    reportType = ReportExcelType.TRANSAKSI_PENJUALAN,
                    viewModel = viewModel,
                    onBuildExportRows = {
                        ReportExcelCodec.buildTransactionsExportRows(periodSales)
                    }
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (filteredEntries.isEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = PureWhite),
                        border = BorderStroke(1.dp, SlateBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Belum ada riwayat transaksi atau arus kas pada periode ini.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SlateTextMuted,
                            modifier = Modifier.padding(20.dp)
                        )
                    }
                }
            } else {
                items(filteredEntries, key = { it.uniqueKey }) { entry ->
                    when (entry) {
                        is HistoryEntry.Sale -> {
                            val trx = entry.transaction
                            val isPaidDone = trx.status.equals("Selesai", true) || trx.status.equals("Lunas", true)
                            val statusColor = if (isPaidDone) SuccessGreen else DangerRed
                            val statusBg = if (isPaidDone) SuccessGreenContainer else DangerRedContainer
                            val statusLabel = if (isPaidDone) "Lunas" else trx.status.ifBlank { "Belum Lunas" }
                            Card(
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = PureWhite),
                                border = BorderStroke(1.dp, SlateBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedReceipt = trx }
                                    .testTag("history_item_${trx.idTransaksi}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        color = statusBg,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.size(44.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.Receipt,
                                            contentDescription = "Penjualan",
                                            tint = statusColor,
                                            modifier = Modifier.padding(10.dp)
                                        )
                                    }
                                    Spacer(Modifier.width(10.dp))

                                    Column(modifier = Modifier.weight(1f)) {
                                        val customerLabel = trx.parseCustomerName()
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = if (customerLabel.isNotBlank()) "$customerLabel • ${trx.idTransaksi.takeLast(8)}" else trx.idTransaksi,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = SlateTextPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            Surface(color = statusBg, shape = RoundedCornerShape(6.dp)) {
                                                Text(
                                                    text = statusLabel,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = statusColor,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        val splits = trx.parseSplitPayments()
                                        Text(
                                            text = "${trx.tanggal} ${trx.waktu} • Karyawan: ${trx.kasir}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = SlateTextSecondary
                                        )
                                        Text(
                                            text = "Penjualan • ${trx.metodePesanan} • ${trx.metodeBayar}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = SlateTextMuted
                                        )
                                        val customerNote = trx.parseCustomerNote()
                                        if (customerNote.isNotBlank()) {
                                            Text(
                                                text = "Ket: $customerNote",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = PrimaryBlue,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        if (splits.isNotEmpty()) {
                                            Text(
                                                text = "Bayar terpisah: " + splits.joinToString(", ") {
                                                    "${it.payerName} (${it.method} ${Formatters.rupiah(it.amount)})"
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = PrimaryBlue,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }

                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = Formatters.rupiah(trx.totalHarga),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = statusColor
                                        )
                                    }
                                }
                            }
                        }

                        is HistoryEntry.CashFlow -> {
                            val kas = entry.cashFlow
                            val isMasuk = kas.jenisTransaksi.equals("Masuk", ignoreCase = true)
                            val accentColor = if (isMasuk) SuccessGreen else DangerRed
                            val badgeBg = if (isMasuk) SuccessGreenContainer else DangerRedContainer
                            val amountPrefix = if (isMasuk) "+ " else "- "

                            Card(
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = PureWhite),
                                border = BorderStroke(1.dp, SlateBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("history_item_${kas.idKas}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        color = badgeBg,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.size(40.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (isMasuk) Icons.Default.ArrowDownward else Icons.Default.ArrowUpward,
                                            contentDescription = if (isMasuk) "Kas Masuk" else "Kas Keluar",
                                            tint = accentColor,
                                            modifier = Modifier.padding(9.dp)
                                        )
                                    }
                                    Spacer(Modifier.width(10.dp))

                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Surface(
                                                color = badgeBg,
                                                shape = RoundedCornerShape(6.dp)
                                            ) {
                                                Text(
                                                    text = if (isMasuk) "Kas Masuk" else "Kas Keluar",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = accentColor,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                            Text(
                                                text = kas.metode,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = SlateTextMuted
                                            )
                                        }
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            text = kas.keterangan.ifBlank { "Arus Kas (${kas.jenisTransaksi})" },
                                            style = MaterialTheme.typography.titleSmall,
                                            color = SlateTextPrimary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${kas.tanggal} ${kas.waktu} • Oleh: ${kas.inputOleh}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = SlateTextSecondary
                                        )
                                    }

                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = "$amountPrefix${Formatters.rupiah(kas.nominal)}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = accentColor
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

    if (activeDateTarget != null) {
        val state = rememberDatePickerState(initialSelectedDateMillis = System.currentTimeMillis())
        DatePickerDialog(
            onDismissRequest = { activeDateTarget = null },
            confirmButton = {
                TextButton(
                    onClick = {
                        state.selectedDateMillis?.let { millis ->
                            val formatted = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(millis))
                            when (activeDateTarget) {
                                "specific" -> specificDate = formatted
                                "start" -> startDate = formatted
                                "end" -> endDate = formatted
                            }
                        }
                        activeDateTarget = null
                    }
                ) { Text("Pilih") }
            },
            dismissButton = {
                TextButton(onClick = { activeDateTarget = null }) { Text("Batal") }
            }
        ) {
            DatePicker(state = state)
        }
    }

    if (selectedReceipt != null) {
        ReceiptPreviewDialog(
            transaction = selectedReceipt!!,
            settings = storeSettings,
            onDismiss = { selectedReceipt = null },
            onPrintClick = { viewModel.printTransactionReceipt(selectedReceipt!!) }
        )
    }
}
