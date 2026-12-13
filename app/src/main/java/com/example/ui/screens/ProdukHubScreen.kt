package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.EventBusy
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.model.Product
import com.example.domain.model.ProductExpiryState
import com.example.domain.model.computeExpiryDaysRemaining
import com.example.domain.model.resolveProductExpiryState
import com.example.ui.components.EconomicEmptyRow
import com.example.ui.components.EconomicHeaderCell
import com.example.ui.components.EconomicNumericCell
import com.example.ui.components.EconomicTableCard
import com.example.ui.components.EconomicTableDataRow
import com.example.ui.components.EconomicTableFooterRow
import com.example.ui.components.EconomicTableHeaderRow
import com.example.ui.components.ProductThumbnail
import com.example.ui.components.ReportExcelActionBar
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DangerRedContainer
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PrimaryBlueContainer
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SlateBackground
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateSurfaceVariant
import com.example.ui.theme.SlateTextMuted
import com.example.ui.theme.SlateTextPrimary
import com.example.ui.theme.SlateTextSecondary
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SuccessGreenContainer
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberContainer
import com.example.ui.viewmodel.KasirViewModel
import com.example.util.Formatters
import com.example.util.ReportExcelCodec
import com.example.util.ReportExcelType
import com.example.util.SoldProductExportRow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class ProdukSubPage(val title: String) {
    MENU("Produk"),
    DAFTAR_PRODUK("Daftar Produk"),
    GUDANG("Gudang"),
    DISKON("Diskon Produk"),
    PRODUK_TERJUAL("Produk Terjual"),
    RIWAYAT_STOK("Riwayat Stok"),
    MASA_BERLAKU("Masa Berlaku Produk"),
    AI_PRODUK("AI Produk")
}

private data class ProdukMenuOption(
    val subPage: ProdukSubPage,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val badgeText: String = "",
    val badgeColor: Color = PrimaryBlue
)

@Composable
fun ProdukHubScreen(
    viewModel: KasirViewModel,
    requestedSubPage: ProdukSubPage = ProdukSubPage.MENU,
    navigationNonce: Int = 0,
    onSubPageChange: (ProdukSubPage) -> Unit = {}
) {
    val products by viewModel.products.collectAsStateWithLifecycle()
    val discounts by viewModel.productDiscounts.collectAsStateWithLifecycle()
    val warehouseSummary by viewModel.warehouseSummary.collectAsStateWithLifecycle()
    val transactions by viewModel.transactions.collectAsStateWithLifecycle()

    var currentSubPage by remember { mutableStateOf(requestedSubPage) }

    LaunchedEffect(requestedSubPage, navigationNonce) {
        currentSubPage = requestedSubPage
    }

    fun navigateTo(sub: ProdukSubPage) {
        currentSubPage = sub
        onSubPageChange(sub)
    }

    BackHandler(enabled = currentSubPage != ProdukSubPage.MENU) {
        navigateTo(ProdukSubPage.MENU)
    }

    if (currentSubPage == ProdukSubPage.MENU) {
        val today = remember { Formatters.todayDate() }
        val nearOrExpiredCount = remember(products, today) {
            products.count { p ->
                val state = resolveProductExpiryState(computeExpiryDaysRemaining(p.expiredDate, today))
                state == ProductExpiryState.EXPIRED || state == ProductExpiryState.NEAR_EXPIRY
            }
        }
        val activeDiscountsCount = remember(discounts) { discounts.count { it.active && it.discountValue > 0L } }
        val lowOrOutCount = warehouseSummary.lowStockCount + warehouseSummary.outOfStockCount
        val soldTodayQty = remember(transactions, today) {
            transactions.filter {
                it.tanggal == today && (it.status.equals("Selesai", true) || it.status.equals("Lunas", true))
            }.sumOf { trx -> trx.parseItems().sumOf { it.qty } }
        }

        val mainOptions = listOf(
            ProdukMenuOption(
                subPage = ProdukSubPage.DAFTAR_PRODUK,
                title = "Daftar Produk",
                subtitle = "Kelola katalog barang, harga beli/jual, barcode, dan foto.",
                icon = Icons.Default.Inventory2,
                badgeText = "${products.size} SKU"
            ),
            ProdukMenuOption(
                subPage = ProdukSubPage.GUDANG,
                title = "Gudang",
                subtitle = "Barang masuk, stok keluar, stock opname, dan supplier.",
                icon = Icons.Default.LocalShipping,
                badgeText = if (lowOrOutCount > 0) "$lowOrOutCount Perlu Cek" else "Aman",
                badgeColor = if (lowOrOutCount > 0) WarningAmber else SuccessGreen
            ),
            ProdukMenuOption(
                subPage = ProdukSubPage.DISKON,
                title = "Diskon",
                subtitle = "Atur potongan persen atau nominal per produk.",
                icon = Icons.Default.LocalOffer,
                badgeText = if (activeDiscountsCount > 0) "$activeDiscountsCount Aktif" else "",
                badgeColor = SuccessGreen
            ),
            ProdukMenuOption(
                subPage = ProdukSubPage.AI_PRODUK,
                title = "AI Produk",
                subtitle = "Buat produk otomatis beserta gambar dengan AI.",
                icon = Icons.Default.AutoAwesome
            )
        )

        val monitoringOptions = listOf(
            ProdukMenuOption(
                subPage = ProdukSubPage.PRODUK_TERJUAL,
                title = "Produk Terjual",
                subtitle = "Rekap jumlah unit terjual, omzet, dan profit per barang.",
                icon = Icons.Default.ShoppingBag,
                badgeText = if (soldTodayQty > 0) "$soldTodayQty Hari Ini" else ""
            ),
            ProdukMenuOption(
                subPage = ProdukSubPage.RIWAYAT_STOK,
                title = "Riwayat Stok",
                subtitle = "Pantau log stok masuk, keluar, penjualan, dan opname.",
                icon = Icons.Default.History
            ),
            ProdukMenuOption(
                subPage = ProdukSubPage.MASA_BERLAKU,
                title = "Masa Berlaku Produk",
                subtitle = "Pantau barang kedaluwarsa & mendekati expired.",
                icon = Icons.Default.EventBusy,
                badgeText = if (nearOrExpiredCount > 0) "$nearOrExpiredCount Peringatan" else "",
                badgeColor = DangerRed
            )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFFF5F6FA))
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Katalog & Operasional",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color(0xFFE65100),
                modifier = Modifier.padding(horizontal = 4.dp)
            )
            ProdukHubGroupCard(options = mainOptions, onSelect = ::navigateTo)

            Text(
                text = "Pemantauan & Riwayat",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color(0xFFE65100),
                modifier = Modifier.padding(horizontal = 4.dp)
            )
            ProdukHubGroupCard(options = monitoringOptions, onSelect = ::navigateTo)
        }
    } else {
        Column(modifier = Modifier.fillMaxSize()) {
            Surface(color = PureWhite, shadowElevation = 1.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { navigateTo(ProdukSubPage.MENU) },
                        modifier = Modifier.testTag("produk_hub_back_button")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Kembali ke Menu Produk",
                            tint = PrimaryBlue
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = currentSubPage.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = SlateTextPrimary
                        )
                        Text(
                            text = "Produk / ${currentSubPage.title}",
                            style = MaterialTheme.typography.labelSmall,
                            color = SlateTextMuted
                        )
                    }
                }
            }
            HorizontalDivider(color = SlateBorder)
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when (currentSubPage) {
                    ProdukSubPage.MENU -> Unit
                    ProdukSubPage.DAFTAR_PRODUK -> ProductManagementScreen(viewModel = viewModel, readOnly = false)
                    ProdukSubPage.GUDANG -> WarehouseScreen(viewModel = viewModel)
                    ProdukSubPage.DISKON -> DiscountManagementScreen(viewModel = viewModel)
                    ProdukSubPage.PRODUK_TERJUAL -> ProdukTerjualReportView(viewModel = viewModel)
                    ProdukSubPage.RIWAYAT_STOK -> RiwayatStokReportView(viewModel = viewModel)
                    ProdukSubPage.MASA_BERLAKU -> MasaBerlakuProdukView(viewModel = viewModel)
                    ProdukSubPage.AI_PRODUK -> AiProductScreen(
                        viewModel = viewModel,
                        onProductAdded = { navigateTo(ProdukSubPage.DAFTAR_PRODUK) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ProdukHubGroupCard(
    options: List<ProdukMenuOption>,
    onSelect: (ProdukSubPage) -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = PureWhite),
        border = BorderStroke(1.dp, SlateBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            options.forEachIndexed { idx, opt ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelect(opt.subPage) }
                        .padding(horizontal = 14.dp, vertical = 14.dp)
                        .testTag("produk_menu_${opt.subPage.name.lowercase()}"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = SlateBackground,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, SlateBorder),
                        modifier = Modifier.size(42.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = opt.icon,
                                contentDescription = opt.title,
                                tint = SlateTextSecondary,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = opt.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = SlateTextPrimary
                            )
                            if (opt.badgeText.isNotBlank()) {
                                Surface(
                                    color = opt.badgeColor.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = opt.badgeText,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = opt.badgeColor,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = opt.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = SlateTextSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = SlateTextMuted
                    )
                }
                if (idx < options.lastIndex) {
                    HorizontalDivider(
                        color = SlateBorder.copy(alpha = 0.7f),
                        modifier = Modifier.padding(start = 68.dp, end = 14.dp)
                    )
                }
            }
        }
    }
}

data class SoldSkuAggregate(
    val key: String,
    val name: String,
    val unit: String,
    val qty: Int,
    val revenue: Long,
    val estimatedCogs: Long,
    val transactionCount: Int
) {
    val grossProfit: Long get() = revenue - estimatedCogs
    val marginPct: Double get() = if (revenue > 0L) (grossProfit * 100.0) / revenue else 0.0
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProdukTerjualReportView(viewModel: KasirViewModel) {
    val transactions by viewModel.transactions.collectAsStateWithLifecycle()
    val products by viewModel.products.collectAsStateWithLifecycle()

    var periodFilter by remember { mutableStateOf("Semua") } // Semua, Hari Ini, Bulan Ini, Rentang
    var startDate by remember { mutableStateOf(Formatters.todayDate()) }
    var endDate by remember { mutableStateOf(Formatters.todayDate()) }
    var dateTarget by remember { mutableStateOf<String?>(null) }
    var searchQuery by remember { mutableStateOf("") }

    val today = remember { Formatters.todayDate() }
    val currentMonth = remember { Formatters.currentMonthYear() }
    val productCostById = remember(products) { products.associate { it.id to it.hargaBeli } }

    val matchingTrx = remember(transactions, periodFilter, startDate, endDate, today, currentMonth) {
        transactions.filter { trx ->
            val paid = trx.status.equals("Selesai", true) || trx.status.equals("Lunas", true)
            if (!paid) return@filter false
            when (periodFilter) {
                "Hari Ini" -> trx.tanggal == today
                "Bulan Ini" -> trx.tanggal.startsWith(currentMonth)
                "Rentang" -> trx.tanggal in startDate..endDate
                else -> true
            }
        }
    }

    val skuRows = remember(matchingTrx, productCostById, searchQuery) {
        val map = linkedMapOf<String, SoldSkuAggregate>()
        val trxSeenPerKey = hashMapOf<String, MutableSet<String>>()
        matchingTrx.forEach { trx ->
            trx.parseItems().forEach { item ->
                val key = item.productId.ifBlank { item.namaProduk.lowercase() }
                val unitCost = productCostById[item.productId] ?: 0L
                val cogs = unitCost * item.qty
                val seenSet = trxSeenPerKey.getOrPut(key) { hashSetOf() }
                val isNewTrx = seenSet.add(trx.idTransaksi)
                val prev = map[key]
                map[key] = if (prev == null) {
                    SoldSkuAggregate(
                        key = key,
                        name = item.namaProduk,
                        unit = item.satuan,
                        qty = item.qty,
                        revenue = item.subtotal,
                        estimatedCogs = cogs,
                        transactionCount = 1
                    )
                } else {
                    prev.copy(
                        qty = prev.qty + item.qty,
                        revenue = prev.revenue + item.subtotal,
                        estimatedCogs = prev.estimatedCogs + cogs,
                        transactionCount = prev.transactionCount + if (isNewTrx) 1 else 0
                    )
                }
            }
        }
        val q = searchQuery.trim()
        map.values.filter { q.isBlank() || it.name.contains(q, true) }
            .sortedByDescending { it.revenue }
    }

    val totalUnits = remember(skuRows) { skuRows.sumOf { it.qty } }
    val totalRevenue = remember(skuRows) { skuRows.sumOf { it.revenue } }
    val totalCogs = remember(skuRows) { skuRows.sumOf { it.estimatedCogs } }
    val totalProfit = totalRevenue - totalCogs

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
                    placeholder = { Text("Cari nama produk terjual...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("Semua", "Hari Ini", "Bulan Ini", "Rentang").forEach { p ->
                        FilterChip(
                            selected = periodFilter == p,
                            onClick = { periodFilter = p },
                            label = { Text(p) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PrimaryBlueContainer,
                                selectedLabelColor = PrimaryBlue
                            )
                        )
                    }
                }
                if (periodFilter == "Rentang") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(onClick = { dateTarget = "start" }, modifier = Modifier.weight(1f).height(48.dp), shape = RoundedCornerShape(12.dp)) {
                            Text("Dari: $startDate", maxLines = 1)
                        }
                        OutlinedButton(onClick = { dateTarget = "end" }, modifier = Modifier.weight(1f).height(48.dp), shape = RoundedCornerShape(12.dp)) {
                            Text("Sampai: $endDate", maxLines = 1)
                        }
                    }
                }
                Surface(
                    color = PrimaryBlueContainer.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Total Unit Terjual", style = MaterialTheme.typography.labelSmall, color = SlateTextSecondary)
                                Text("$totalUnits pcs/unit", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = PrimaryBlue)
                            }
                            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                                Text("Total Omzet Produk", style = MaterialTheme.typography.labelSmall, color = SlateTextSecondary)
                                Text(Formatters.rupiah(totalRevenue), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = SlateTextPrimary)
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Estimasi HPP", style = MaterialTheme.typography.labelSmall, color = SlateTextSecondary)
                                Text(Formatters.rupiah(totalCogs), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = SlateTextSecondary)
                            }
                            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                                Text("Laba Kotor Produk", style = MaterialTheme.typography.labelSmall, color = SlateTextSecondary)
                                Text(Formatters.rupiah(totalProfit), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = SuccessGreen)
                            }
                        }
                    }
                }
                ReportExcelActionBar(
                    reportType = ReportExcelType.PRODUK_TERJUAL,
                    viewModel = viewModel,
                    onBuildExportRows = {
                        ReportExcelCodec.buildSoldProductsExportRows(
                            skuRows.map {
                                SoldProductExportRow(
                                    productCode = it.key,
                                    productName = it.name,
                                    unit = it.unit,
                                    qty = it.qty,
                                    transactionCount = it.transactionCount,
                                    revenue = it.revenue,
                                    cogs = it.estimatedCogs,
                                    grossProfit = it.grossProfit
                                )
                            }
                        )
                    }
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                val totalMargin = if (totalRevenue > 0L) (totalProfit * 100.0) / totalRevenue else 0.0
                EconomicTableCard(
                    title = "Tabel Penjualan Produk (${skuRows.size} SKU)",
                    subtitle = "Analisis Omzet, HPP, Laba Kotor & Margin per Produk",
                    scrollableHorizontally = true,
                    minScrollTableWidth = 660.dp
                ) {
                    EconomicTableHeaderRow {
                        EconomicHeaderCell("Nama Produk", Modifier.weight(0.28f))
                        EconomicHeaderCell("Qty", Modifier.weight(0.11f), TextAlign.End)
                        EconomicHeaderCell("Trx", Modifier.weight(0.08f), TextAlign.End)
                        EconomicHeaderCell("Omzet (Rp)", Modifier.weight(0.16f), TextAlign.End)
                        EconomicHeaderCell("HPP (Rp)", Modifier.weight(0.14f), TextAlign.End)
                        EconomicHeaderCell("Laba (Rp)", Modifier.weight(0.14f), TextAlign.End)
                        EconomicHeaderCell("Margin", Modifier.weight(0.09f), TextAlign.End)
                    }
                    if (skuRows.isEmpty()) {
                        EconomicEmptyRow("Belum ada produk terjual pada periode ini.")
                    } else {
                        skuRows.forEachIndexed { idx, row ->
                            EconomicTableDataRow(index = idx) {
                                Text(
                                    text = row.name,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = SlateTextPrimary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(0.28f)
                                )
                                EconomicNumericCell("${Formatters.number(row.qty.toLong())} ${row.unit}", Modifier.weight(0.11f))
                                EconomicNumericCell("${row.transactionCount}", Modifier.weight(0.08f), SlateTextSecondary)
                                EconomicNumericCell(Formatters.number(row.revenue), Modifier.weight(0.16f), PrimaryBlue, FontWeight.SemiBold)
                                EconomicNumericCell(Formatters.number(row.estimatedCogs), Modifier.weight(0.14f), SlateTextSecondary)
                                EconomicNumericCell(Formatters.number(row.grossProfit), Modifier.weight(0.14f), if (row.grossProfit >= 0L) SuccessGreen else DangerRed, FontWeight.Bold)
                                EconomicNumericCell(
                                    text = "${String.format(Locale.US, "%.1f", row.marginPct)}%",
                                    color = if (row.grossProfit >= 0L) SuccessGreen else DangerRed,
                                    modifier = Modifier.weight(0.09f)
                                )
                            }
                        }
                        EconomicTableFooterRow {
                            Text("TOTAL", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = PrimaryBlue, modifier = Modifier.weight(0.28f))
                            EconomicNumericCell(Formatters.number(totalUnits.toLong()), Modifier.weight(0.11f), PrimaryBlue, FontWeight.Bold)
                            EconomicNumericCell("-", Modifier.weight(0.08f), SlateTextMuted)
                            EconomicNumericCell(Formatters.number(totalRevenue), Modifier.weight(0.16f), PrimaryBlue, FontWeight.Bold)
                            EconomicNumericCell(Formatters.number(totalCogs), Modifier.weight(0.14f), SlateTextPrimary, FontWeight.Bold)
                            EconomicNumericCell(Formatters.number(totalProfit), Modifier.weight(0.14f), if (totalProfit >= 0L) SuccessGreen else DangerRed, FontWeight.Bold)
                            EconomicNumericCell("${String.format(Locale.US, "%.1f", totalMargin)}%", Modifier.weight(0.09f), SuccessGreen, FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    if (dateTarget != null) {
        val state = rememberDatePickerState(initialSelectedDateMillis = System.currentTimeMillis())
        DatePickerDialog(
            onDismissRequest = { dateTarget = null },
            confirmButton = {
                TextButton(
                    onClick = {
                        state.selectedDateMillis?.let { millis ->
                            val formatted = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(millis))
                            if (dateTarget == "start") startDate = formatted else endDate = formatted
                        }
                        dateTarget = null
                    }
                ) { Text("Pilih") }
            },
            dismissButton = {
                TextButton(onClick = { dateTarget = null }) { Text("Batal") }
            }
        ) { DatePicker(state = state) }
    }
}

private data class CombinedStockLogRow(
    val uniqueKey: String,
    val productName: String,
    val jenis: String,
    val qtyDelta: Int,
    val stockBefore: Int,
    val stockAfter: Int,
    val tanggal: String,
    val waktu: String,
    val petugas: String,
    val note: String
)

@Composable
fun RiwayatStokReportView(viewModel: KasirViewModel) {
    val movements by viewModel.stockMovements.collectAsStateWithLifecycle()
    val opnames by viewModel.stockOpnames.collectAsStateWithLifecycle()

    var searchQuery by remember { mutableStateOf("") }
    var typeFilter by remember { mutableStateOf("Semua") } // Semua, MASUK, KELUAR, PENJUALAN, OPNAME

    val combinedLogs = remember(movements, opnames, searchQuery, typeFilter) {
        val moveRows = movements.map { m ->
            val infoParts = listOfNotNull(
                m.supplierNama.takeIf { it.isNotBlank() }?.let { "Supplier: $it" },
                m.noReferensi.takeIf { it.isNotBlank() }?.let { "Ref: $it" },
                m.catatan.takeIf { it.isNotBlank() }
            )
            CombinedStockLogRow(
                uniqueKey = "MV:${m.id}",
                productName = m.namaProduk,
                jenis = m.jenis.uppercase(),
                qtyDelta = m.qtyPerubahan,
                stockBefore = m.stokSebelum,
                stockAfter = m.stokSesudah,
                tanggal = m.tanggal,
                waktu = m.waktu,
                petugas = m.petugas,
                note = infoParts.joinToString(" • ")
            )
        }
        val opnameRows = opnames.map { op ->
            CombinedStockLogRow(
                uniqueKey = "OP:${op.id}",
                productName = op.namaProduk,
                jenis = "OPNAME",
                qtyDelta = op.selisih,
                stockBefore = op.stokSistem,
                stockAfter = op.stokFisik,
                tanggal = op.tanggal,
                waktu = op.waktu,
                petugas = op.petugas,
                note = buildString {
                    append("Nilai selisih ${Formatters.rupiah(op.nilaiSelisih)}")
                    if (op.catatan.isNotBlank()) append(" • ${op.catatan}")
                }
            )
        }
        val q = searchQuery.trim()
        (moveRows + opnameRows)
            .filter { row ->
                val matchType = typeFilter == "Semua" || row.jenis.contains(typeFilter, ignoreCase = true)
                val matchQuery = q.isBlank() ||
                    row.productName.contains(q, true) ||
                    row.note.contains(q, true) ||
                    row.petugas.contains(q, true)
                matchType && matchQuery
            }
            .sortedWith(compareByDescending<CombinedStockLogRow> { it.tanggal }.thenByDescending { it.waktu })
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
                    placeholder = { Text("Cari nama produk, petugas, atau catatan stok...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("Semua", "MASUK", "KELUAR", "PENJUALAN", "OPNAME").forEach { kind ->
                        FilterChip(
                            selected = typeFilter == kind,
                            onClick = { typeFilter = kind },
                            label = { Text(kind) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PrimaryBlueContainer,
                                selectedLabelColor = PrimaryBlue
                            )
                        )
                    }
                }
                Text(
                    text = "${combinedLogs.size} aktivitas perubahan stok tercatat",
                    style = MaterialTheme.typography.labelMedium,
                    color = SlateTextSecondary
                )
                ReportExcelActionBar(
                    reportType = ReportExcelType.RIWAYAT_STOK,
                    viewModel = viewModel,
                    onBuildExportRows = {
                        ReportExcelCodec.buildStockHistoryExportRows(movements, opnames)
                    }
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                val netQtyDelta = remember(combinedLogs) { combinedLogs.sumOf { it.qtyDelta } }
                EconomicTableCard(
                    title = "Buku Mutasi Stok (${combinedLogs.size} Aktivitas)",
                    subtitle = "Pencatatan kronologis stok masuk, keluar, penjualan & opname",
                    scrollableHorizontally = true,
                    minScrollTableWidth = 640.dp
                ) {
                    EconomicTableHeaderRow {
                        EconomicHeaderCell("Tanggal", Modifier.weight(0.18f))
                        EconomicHeaderCell("Produk & Keterangan", Modifier.weight(0.32f))
                        EconomicHeaderCell("Jenis", Modifier.weight(0.13f))
                        EconomicHeaderCell("Mutasi", Modifier.weight(0.11f), TextAlign.End)
                        EconomicHeaderCell("Stok", Modifier.weight(0.13f), TextAlign.End)
                        EconomicHeaderCell("Petugas", Modifier.weight(0.13f))
                    }
                    if (combinedLogs.isEmpty()) {
                        EconomicEmptyRow("Belum ada riwayat perubahan stok yang tercatat.")
                    } else {
                        combinedLogs.forEachIndexed { idx, row ->
                            val isPositive = row.qtyDelta > 0
                            val badgeColor = when {
                                row.jenis == "OPNAME" -> WarningAmber
                                isPositive -> SuccessGreen
                                else -> DangerRed
                            }
                            EconomicTableDataRow(index = idx) {
                                Text(
                                    text = "${row.tanggal}\n${row.waktu}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SlateTextSecondary,
                                    maxLines = 2,
                                    modifier = Modifier.weight(0.18f)
                                )
                                Column(modifier = Modifier.weight(0.32f)) {
                                    Text(row.productName, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    if (row.note.isNotBlank()) {
                                        Text(row.note, style = MaterialTheme.typography.labelSmall, color = SlateTextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                                Text(
                                    text = row.jenis,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = badgeColor,
                                    modifier = Modifier.weight(0.13f)
                                )
                                EconomicNumericCell(
                                    text = "${if (isPositive) "+" else ""}${row.qtyDelta}",
                                    color = if (isPositive) SuccessGreen else DangerRed,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(0.11f)
                                )
                                EconomicNumericCell(
                                    text = "${row.stockBefore}->${row.stockAfter}",
                                    color = SlateTextSecondary,
                                    modifier = Modifier.weight(0.13f)
                                )
                                Text(
                                    text = row.petugas.ifBlank { "-" },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SlateTextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(0.13f)
                                )
                            }
                        }
                        EconomicTableFooterRow {
                            Text("NET MUTASI", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = PrimaryBlue, modifier = Modifier.weight(0.63f))
                            EconomicNumericCell(
                                text = "${if (netQtyDelta > 0) "+" else ""}$netQtyDelta",
                                color = if (netQtyDelta >= 0) SuccessGreen else DangerRed,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(0.11f)
                            )
                            Text("${combinedLogs.size} log", style = MaterialTheme.typography.labelSmall, color = SlateTextSecondary, textAlign = TextAlign.End, modifier = Modifier.weight(0.26f))
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MasaBerlakuProdukView(viewModel: KasirViewModel) {
    val products by viewModel.products.collectAsStateWithLifecycle()
    val today = remember { Formatters.todayDate() }

    var filterTab by remember { mutableStateOf("Perlu Cek") } // Perlu Cek, Kadaluarsa, <= 30 Hari, Aman, Belum Diatur
    var searchQuery by remember { mutableStateOf("") }
    var editingProductExpiry by remember { mutableStateOf<Product?>(null) }

    val productsWithStatus = remember(products, today) {
        products.map { p ->
            val days = computeExpiryDaysRemaining(p.expiredDate, today)
            val state = resolveProductExpiryState(days)
            Triple(p, days, state)
        }.sortedWith(
            compareBy<Triple<Product, Int?, ProductExpiryState>> {
                when (it.third) {
                    ProductExpiryState.EXPIRED -> 0
                    ProductExpiryState.NEAR_EXPIRY -> 1
                    ProductExpiryState.WARNING -> 2
                    ProductExpiryState.SAFE -> 3
                    ProductExpiryState.NONE -> 4
                }
            }.thenBy { it.second ?: Int.MAX_VALUE }
        )
    }

    val filtered = remember(productsWithStatus, filterTab, searchQuery) {
        val q = searchQuery.trim()
        productsWithStatus.filter { (p, _, st) ->
            val matchQuery = q.isBlank() || p.namaProduk.contains(q, true) || p.kodeBarcode.contains(q, true)
            val matchFilter = when (filterTab) {
                "Perlu Cek" -> st == ProductExpiryState.EXPIRED || st == ProductExpiryState.NEAR_EXPIRY || st == ProductExpiryState.WARNING
                "Kadaluarsa" -> st == ProductExpiryState.EXPIRED
                "<= 30 Hari" -> st == ProductExpiryState.NEAR_EXPIRY || st == ProductExpiryState.WARNING
                "Aman" -> st == ProductExpiryState.SAFE
                "Belum Diatur" -> st == ProductExpiryState.NONE
                else -> true
            }
            matchQuery && matchFilter
        }
    }

    val atRiskCount = remember(productsWithStatus) {
        productsWithStatus.count {
            it.third == ProductExpiryState.EXPIRED || it.third == ProductExpiryState.NEAR_EXPIRY
        }
    }
    val atRiskModalValue = remember(productsWithStatus) {
        productsWithStatus
            .filter { it.third == ProductExpiryState.EXPIRED || it.third == ProductExpiryState.NEAR_EXPIRY }
            .sumOf { (p, _, _) ->
                val stockQty = if (p.isUnlimitedStock) 0 else p.stok.coerceAtLeast(0)
                p.hargaBeli * stockQty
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
                    placeholder = { Text("Cari produk untuk cek masa berlaku...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("Perlu Cek", "Kadaluarsa", "<= 30 Hari", "Aman", "Belum Diatur").forEach { tab ->
                        FilterChip(
                            selected = filterTab == tab,
                            onClick = { filterTab = tab },
                            label = { Text(tab) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PrimaryBlueContainer,
                                selectedLabelColor = PrimaryBlue
                            )
                        )
                    }
                }
                Surface(
                    color = if (atRiskCount > 0) DangerRedContainer else SuccessGreenContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(
                                Icons.Default.Warning,
                                contentDescription = null,
                                tint = if (atRiskCount > 0) DangerRed else SuccessGreen,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = if (atRiskCount > 0) "$atRiskCount SKU Kedaluwarsa / <= 7 Hari" else "Tidak Ada Risiko Kedaluwarsa Dekat",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (atRiskCount > 0) DangerRed else SuccessGreen
                                )
                                Text(
                                    text = "Nilai modal berisiko: ${Formatters.rupiah(atRiskModalValue)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SlateTextPrimary
                                )
                            }
                        }
                    }
                }
                ReportExcelActionBar(
                    reportType = ReportExcelType.MASA_BERLAKU,
                    viewModel = viewModel,
                    onBuildExportRows = {
                        ReportExcelCodec.buildProductExpiryExportRows(filtered.map { it.first })
                    }
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                val filteredModalTotal = remember(filtered) {
                    filtered.sumOf { (p, _, _) ->
                        val qty = if (p.isUnlimitedStock) 0 else p.stok.coerceAtLeast(0)
                        p.hargaBeli * qty
                    }
                }
                EconomicTableCard(
                    title = "Tabel Masa Berlaku Produk ($filterTab)",
                    subtitle = "${filtered.size} SKU • Nilai Modal Filter: ${Formatters.rupiah(filteredModalTotal)}",
                    scrollableHorizontally = true,
                    minScrollTableWidth = 650.dp
                ) {
                    EconomicTableHeaderRow {
                        EconomicHeaderCell("Produk", Modifier.weight(0.28f))
                        EconomicHeaderCell("Stok", Modifier.weight(0.11f), TextAlign.End)
                        EconomicHeaderCell("Tgl Exp", Modifier.weight(0.15f))
                        EconomicHeaderCell("Status", Modifier.weight(0.16f))
                        EconomicHeaderCell("Modal (Rp)", Modifier.weight(0.15f), TextAlign.End)
                        EconomicHeaderCell("Aksi", Modifier.weight(0.15f), TextAlign.End)
                    }
                    if (filtered.isEmpty()) {
                        EconomicEmptyRow("Tidak ada produk pada filter '$filterTab'.")
                    } else {
                        filtered.forEachIndexed { idx, (p, days, st) ->
                            val (badgeLabel, badgeFg, _) = when (st) {
                                ProductExpiryState.EXPIRED -> Triple("Exp (${kotlin.math.abs(days ?: 0)}h lalu)", DangerRed, DangerRedContainer)
                                ProductExpiryState.NEAR_EXPIRY -> Triple(if ((days ?: 0) == 0) "Exp Hari Ini" else "$days hr lagi", DangerRed, DangerRedContainer)
                                ProductExpiryState.WARNING -> Triple("$days hr lagi", WarningAmber, WarningAmberContainer)
                                ProductExpiryState.SAFE -> Triple("Aman ($days hr)", SuccessGreen, SuccessGreenContainer)
                                ProductExpiryState.NONE -> Triple("Belum Diatur", SlateTextMuted, SlateSurfaceVariant)
                            }
                            val modalValue = if (p.isUnlimitedStock) 0L else p.hargaBeli * p.stok.coerceAtLeast(0)
                            EconomicTableDataRow(index = idx) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(0.28f)
                                ) {
                                    ProductThumbnail(fotoUrl = p.fotoUrl, name = p.namaProduk, modifier = Modifier.size(32.dp))
                                    Text(p.namaProduk, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                                EconomicNumericCell(p.displayStock(), Modifier.weight(0.11f), SlateTextSecondary)
                                Text(p.expiredDate.ifBlank { "-" }, style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(0.15f))
                                Text(badgeLabel, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = badgeFg, modifier = Modifier.weight(0.16f))
                                EconomicNumericCell(Formatters.number(modalValue), Modifier.weight(0.15f), SlateTextPrimary)
                                Row(
                                    modifier = Modifier.weight(0.15f),
                                    horizontalArrangement = Arrangement.End,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedButton(
                                        onClick = { editingProductExpiry = p },
                                        shape = RoundedCornerShape(8.dp),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                        modifier = Modifier.height(34.dp)
                                    ) {
                                        Text("Atur", style = MaterialTheme.typography.labelSmall)
                                    }
                                    if (p.expiredDate.isNotBlank()) {
                                        IconButton(
                                            onClick = {
                                                viewModel.saveProduct(
                                                    existingId = p.id,
                                                    kodeBarcode = p.kodeBarcode,
                                                    namaProduk = p.namaProduk,
                                                    kategori = p.kategori,
                                                    hargaBeli = p.hargaBeli,
                                                    hargaJual = p.hargaJual,
                                                    stok = p.stok,
                                                    satuan = p.satuan,
                                                    fotoUrl = p.fotoUrl,
                                                    expiredDate = "",
                                                    onDone = {}
                                                )
                                            },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(Icons.Default.Clear, contentDescription = "Hapus tanggal exp", tint = SlateTextMuted, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }
                        }
                        EconomicTableFooterRow {
                            Text("TOTAL MODAL FILTER", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = PrimaryBlue, modifier = Modifier.weight(0.70f))
                            EconomicNumericCell(Formatters.number(filteredModalTotal), Modifier.weight(0.15f), PrimaryBlue, FontWeight.Bold)
                            Text("${filtered.size} SKU", style = MaterialTheme.typography.labelSmall, color = SlateTextSecondary, textAlign = TextAlign.End, modifier = Modifier.weight(0.15f))
                        }
                    }
                }
            }
        }
    }

    editingProductExpiry?.let { target ->
        val state = rememberDatePickerState(initialSelectedDateMillis = System.currentTimeMillis())
        DatePickerDialog(
            onDismissRequest = { editingProductExpiry = null },
            confirmButton = {
                TextButton(
                    onClick = {
                        state.selectedDateMillis?.let { millis ->
                            val formatted = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(millis))
                            viewModel.saveProduct(
                                existingId = target.id,
                                kodeBarcode = target.kodeBarcode,
                                namaProduk = target.namaProduk,
                                kategori = target.kategori,
                                hargaBeli = target.hargaBeli,
                                hargaJual = target.hargaJual,
                                stok = target.stok,
                                satuan = target.satuan,
                                fotoUrl = target.fotoUrl,
                                expiredDate = formatted,
                                onDone = {}
                            )
                        }
                        editingProductExpiry = null
                    }
                ) { Text("Simpan") }
            },
            dismissButton = {
                TextButton(onClick = { editingProductExpiry = null }) { Text("Batal") }
            }
        ) { DatePicker(state = state) }
    }
}
