package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.AssignmentReturn
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Loyalty
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RoomService
import androidx.compose.material.icons.filled.Today
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.remote.KasirRepository
import com.example.domain.model.CashFlowRecord
import com.example.domain.model.DashboardQuickMenu
import com.example.domain.model.TransactionRecord
import com.example.domain.model.UserAccount
import com.example.ui.components.CashFlowBottomSheet
import com.example.ui.components.CoinLetterBadge
import com.example.ui.components.DashboardPromoMarqueeBanner
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DangerRedContainer
import com.example.ui.theme.InfoTeal
import com.example.ui.theme.InfoTealContainer
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PrimaryBlueContainer
import com.example.ui.theme.PrimaryBlueDark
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
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private enum class SaldoBreakdownType(val title: String) {
    TOTAL("Rekap Total Saldo per Role"),
    TUNAI("Rekap Uang Tunai (Cash) per Role"),
    NON_TUNAI("Rekap Non-Tunai (QRIS/TF) per Role")
}

private data class RoleBreakdownRow(
    val displayName: String,
    val roleLabel: String,
    val salesTunai: Long,
    val salesNonTunai: Long,
    val cashInTunai: Long,
    val cashInNonTunai: Long,
    val cashOutTunai: Long,
    val cashOutNonTunai: Long,
    val trxCount: Int
) {
    val netTunai: Long get() = salesTunai + cashInTunai - cashOutTunai
    val netNonTunai: Long get() = salesNonTunai + cashInNonTunai - cashOutNonTunai
    val netTotal: Long get() = netTunai + netNonTunai
}

private enum class ChartPeriodMode(val label: String) {
    DAILY_7("7 Hari"),
    MONTHLY_6("6 Bulan")
}

private data class TrendPoint(
    val key: String,
    val label: String,
    val salesAmount: Long,
    val expenseAmount: Long
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    viewModel: KasirViewModel,
    onOpenQuickMenu: (DashboardQuickMenu) -> Unit,
    onOpenPusatCoin: () -> Unit = {}
) {
    val session by viewModel.sessionState.collectAsStateWithLifecycle()
    val summary by viewModel.financialSummary.collectAsStateWithLifecycle()
    val transactions by viewModel.transactions.collectAsStateWithLifecycle()
    val cashFlows by viewModel.cashFlows.collectAsStateWithLifecycle()
    val products by viewModel.products.collectAsStateWithLifecycle()
    val discounts by viewModel.productDiscounts.collectAsStateWithLifecycle()
    val users by viewModel.users.collectAsStateWithLifecycle()
    val customers by viewModel.customers.collectAsStateWithLifecycle()
    val storeSettings by viewModel.storeSettings.collectAsStateWithLifecycle()
    val warehouseSummary by viewModel.warehouseSummary.collectAsStateWithLifecycle()
    val quickAccessMenuIds by viewModel.quickAccessMenuIds.collectAsStateWithLifecycle()
    val localDailyUsed by viewModel.localDailyTransactionCount.collectAsStateWithLifecycle()
    val coinState by viewModel.coinUiState.collectAsStateWithLifecycle()

    val quickMenus = remember(quickAccessMenuIds) {
        DashboardQuickMenu.fromIds(quickAccessMenuIds)
    }

    val activeDiscountCount = remember(discounts) {
        discounts.count { it.active && it.discountValue > 0L }
    }

    val pendingCount = remember(transactions) {
        transactions.count {
            it.status.equals("Pending", true) || it.status.equals("Hutang", true)
        }
    }
    val todayDate = remember(transactions, cashFlows) { Formatters.todayDate() }
    val todaySummary = remember(transactions, cashFlows, todayDate) {
        val todayTrx = transactions.filter { it.tanggal.trim().take(10) == todayDate }
        val todayCash = cashFlows.filter { it.tanggal.trim().take(10) == todayDate }
        KasirViewModel.computeSummary(todayTrx, todayCash)
    }

    var cashFlowInitialType by remember { mutableStateOf<String?>(null) }
    var activeBreakdownType by remember { mutableStateOf<SaldoBreakdownType?>(null) }
    var showSaldo by remember { mutableStateOf(true) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SlateBackground)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        DashboardPromoMarqueeBanner(
            packages = coinState.packages,
            onSelectPromo = { pkg ->
                viewModel.selectPromoPackage(pkg.id)
                onOpenPusatCoin()
            }
        )

        DashboardCoinSlimPrompt(
            coinState = coinState,
            onOpenPusatCoin = onOpenPusatCoin
        )

        // Kartu Ringkasan Saldo (Klik untuk Rekapitulasi per Role)
        Card(
            shape = RoundedCornerShape(18.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
            border = BorderStroke(1.dp, PureWhite.copy(alpha = 0.2f)),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .clickable { activeBreakdownType = SaldoBreakdownType.TOTAL }
                .testTag("dashboard_total_saldo_card")
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(PrimaryBlue, PrimaryBlueDark)
                        )
                    )
                    .padding(20.dp)
            ) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.AccountBalanceWallet,
                                contentDescription = null,
                                tint = PureWhite.copy(alpha = 0.9f)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Total Saldo Utama",
                                style = MaterialTheme.typography.titleMedium,
                                color = PureWhite.copy(alpha = 0.9f)
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                color = PureWhite.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(20.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Default.TouchApp,
                                        contentDescription = null,
                                        tint = PureWhite,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = "Rincian Role",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = PureWhite
                                    )
                                }
                            }
                            IconButton(
                                onClick = { showSaldo = !showSaldo },
                                modifier = Modifier.testTag("dashboard_toggle_saldo_privacy")
                            ) {
                                Icon(
                                    imageVector = if (showSaldo) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                    contentDescription = if (showSaldo) "Sembunyikan Saldo" else "Tampilkan Saldo",
                                    tint = PureWhite
                                )
                            }
                            IconButton(
                                onClick = { viewModel.syncDatabase() },
                                modifier = Modifier.testTag("dashboard_sync_button")
                            ) {
                                Icon(
                                    Icons.Default.Refresh,
                                    contentDescription = "Sinkronkan Database",
                                    tint = PureWhite
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(6.dp))
                    val totalSaldoFormatted = Formatters.rupiah(summary.totalSaldo)
                    val todaySaldoFormatted = Formatters.rupiah(todaySummary.totalSaldo)
                    val balanceAmountStyle = if (totalSaldoFormatted.length > 13 || todaySaldoFormatted.length > 13) {
                        MaterialTheme.typography.headlineMedium
                    } else {
                        MaterialTheme.typography.displaySmall
                    }
                    Text(
                        text = if (showSaldo) totalSaldoFormatted else "Rp •••••••",
                        style = balanceAmountStyle,
                        fontWeight = FontWeight.Bold,
                        color = PureWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dashboard_total_saldo")
                    )

                    Spacer(Modifier.height(10.dp))
                    HorizontalDivider(color = PureWhite.copy(alpha = 0.16f))
                    Spacer(Modifier.height(10.dp))

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dashboard_saldo_hari_ini_card")
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.Today,
                                contentDescription = null,
                                tint = PureWhite.copy(alpha = 0.88f),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Saldo Hari Ini",
                                style = MaterialTheme.typography.titleMedium,
                                color = PureWhite.copy(alpha = 0.9f)
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (showSaldo) todaySaldoFormatted else "Rp •••••••",
                            style = balanceAmountStyle,
                            fontWeight = FontWeight.Bold,
                            color = PureWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("dashboard_saldo_hari_ini_value")
                        )
                    }

                    Spacer(Modifier.height(10.dp))
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SaldoSubBox(
                            icon = Icons.Default.Payments,
                            label = "Uang Tunai (Cash)",
                            utamaAmount = if (showSaldo) Formatters.rupiah(summary.saldoTunai) else "Rp •••••••",
                            hariIniAmount = if (showSaldo) Formatters.rupiah(todaySummary.saldoTunai) else "Rp •••••••",
                            onClick = { activeBreakdownType = SaldoBreakdownType.TUNAI },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("dashboard_tunai_card")
                        )
                        SaldoSubBox(
                            icon = Icons.Default.CreditCard,
                            label = "Non-Tunai (QRIS/TF)",
                            utamaAmount = if (showSaldo) Formatters.rupiah(summary.saldoNonTunai) else "Rp •••••••",
                            hariIniAmount = if (showSaldo) Formatters.rupiah(todaySummary.saldoNonTunai) else "Rp •••••••",
                            onClick = { activeBreakdownType = SaldoBreakdownType.NON_TUNAI },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("dashboard_nontunai_card")
                        )
                    }
                }
            }
        }

        // Action Row: Pemasukan (Kas Masuk) & Pengeluaran (Kas Keluar) ukuran ringkas
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = { cashFlowInitialType = "Masuk" },
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp)
                    .testTag("dashboard_cash_in_button"),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Icon(Icons.Default.ArrowDownward, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(5.dp))
                Text("Kas Masuk", maxLines = 1, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            }

            Button(
                onClick = { cashFlowInitialType = "Keluar" },
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp)
                    .testTag("dashboard_cash_out_button"),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = DangerRed),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Icon(Icons.Default.ArrowUpward, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(5.dp))
                Text("Kas Keluar", maxLines = 1, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            }
        }

        // Quick Access Header (Maksimal 4 menu terkonfigurasi)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Menu Akses Cepat",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = SlateTextPrimary
            )
            Text(
                text = "${quickMenus.size} Menu",
                style = MaterialTheme.typography.labelSmall,
                color = SlateTextMuted
            )
        }

        val criticalStockCount = warehouseSummary.outOfStockCount + warehouseSummary.lowStockCount
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            quickMenus.chunked(2).forEach { rowMenus ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rowMenus.forEach { menu ->
                        val spec = quickMenuVisualSpec(
                            menu = menu,
                            productsCount = products.size,
                            pendingCount = pendingCount,
                            completedCount = summary.totalTransaksiSelesai,
                            activeDiscountCount = activeDiscountCount,
                            warehouseTotalUnit = warehouseSummary.totalUnit,
                            criticalStockCount = criticalStockCount,
                            customersCount = customers.size,
                            cashierCount = users.count { !it.isOwner },
                            serviceActive = storeSettings.serviceFeeEnabled || storeSettings.taxEnabled
                        )
                        QuickAccessTile(
                            title = spec.title,
                            subtitle = spec.subtitle,
                            icon = spec.icon,
                            iconBg = spec.iconBg,
                            iconTint = spec.iconTint,
                            badgeText = spec.badgeText,
                            isPosHighlight = menu == DashboardQuickMenu.POS,
                            testTag = spec.testTag,
                            onClick = { onOpenQuickMenu(menu) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (rowMenus.size == 1) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }

        // Aesthetic Responsive Sales & Expense Trend Chart visible comfortably on Dashboard
        SalesTrendChartCard(
            transactions = transactions,
            cashFlows = cashFlows
        )
    }

    if (activeBreakdownType != null) {
        val breakdownRows = remember(users, transactions, cashFlows) {
            computeRoleBreakdowns(users, transactions, cashFlows)
        }
        RoleBreakdownBottomSheet(
            type = activeBreakdownType!!,
            rows = breakdownRows,
            onDismiss = { activeBreakdownType = null }
        )
    }

    if (cashFlowInitialType != null) {
        CashFlowBottomSheet(
            initialType = cashFlowInitialType!!,
            onDismiss = { cashFlowInitialType = null },
            onSave = { metode, nominal, jenis, tanggal, waktu, keterangan ->
                viewModel.addCashFlow(metode, nominal, jenis, tanggal, waktu, keterangan) {
                    cashFlowInitialType = null
                }
            }
        )
    }
}

@Composable
private fun SaldoSubBox(
    icon: ImageVector,
    label: String,
    utamaAmount: String,
    hariIniAmount: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = PureWhite.copy(alpha = 0.13f),
        shape = RoundedCornerShape(9.dp),
        modifier = modifier
            .clip(RoundedCornerShape(9.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(icon, contentDescription = null, tint = PureWhite.copy(alpha = 0.9f), modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = PureWhite.copy(alpha = 0.92f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "Utama: $utamaAmount",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = PureWhite,
                    maxLines = 1
                )
                Text(
                    text = "Hari Ini: $hariIniAmount",
                    fontSize = 10.sp,
                    color = PureWhite.copy(alpha = 0.84f),
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun DashboardCoinSlimPrompt(
    coinState: com.example.domain.model.CoinUiState,
    onOpenPusatCoin: () -> Unit
) {
    val client = coinState.statusSnapshot?.client
    val isExhausted = client?.isExhaustedOrBlocked == true
    val isLow = client != null &&
        client.coinReguler <= com.example.domain.model.CoinRuleHelper.LOW_FREE_COIN_BANNER_THRESHOLD &&
        client.isLowWarning

    if (!isExhausted && !isLow) return

    val isDanger = isExhausted

    Surface(
        color = if (isDanger) DangerRedContainer else WarningAmberContainer,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(
            1.dp,
            if (isDanger) DangerRed.copy(alpha = 0.45f) else WarningAmber.copy(alpha = 0.5f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("dashboard_coin_slim_prompt")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpenPusatCoin)
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                CoinLetterBadge(sizeDp = 20, highlightDanger = isDanger)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (isExhausted) {
                        "Koin habis / diblokir! Ketuk untuk Top Up di Pusat Koin."
                    } else {
                        "Sisa koin menipis (${client?.usableCoins ?: 0} Koin). Isi ulang di Pusat Koin."
                    },
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (isDanger) DangerRed else SlateTextPrimary
                )
            }
            Spacer(Modifier.width(6.dp))
            Text(
                text = "Pusat Koin",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.ExtraBold,
                color = PrimaryBlue
            )
        }
    }
}

private data class QuickMenuVisualSpec(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val iconBg: Color,
    val iconTint: Color,
    val badgeText: String?,
    val testTag: String
)

private fun quickMenuVisualSpec(
    menu: DashboardQuickMenu,
    productsCount: Int,
    pendingCount: Int,
    completedCount: Int,
    activeDiscountCount: Int,
    warehouseTotalUnit: Int,
    criticalStockCount: Int,
    customersCount: Int,
    cashierCount: Int,
    serviceActive: Boolean
): QuickMenuVisualSpec = when (menu) {
    DashboardQuickMenu.POS -> QuickMenuVisualSpec(
        title = "Transaksi (POS)",
        subtitle = "Kasir cepat & bayar",
        icon = Icons.Default.PointOfSale,
        iconBg = PureWhite.copy(alpha = 0.22f),
        iconTint = PureWhite,
        badgeText = null,
        testTag = "tile_kasir_pos"
    )
    DashboardQuickMenu.PRODUK -> QuickMenuVisualSpec(
        title = "Produk",
        subtitle = "$productsCount produk tersimpan",
        icon = Icons.Default.Inventory2,
        iconBg = SuccessGreenContainer,
        iconTint = SuccessGreen,
        badgeText = null,
        testTag = "tile_manajemen_produk"
    )
    DashboardQuickMenu.PESANAN -> QuickMenuVisualSpec(
        title = "Pesanan",
        subtitle = "Open bill & hutang",
        icon = Icons.Default.ReceiptLong,
        iconBg = WarningAmberContainer,
        iconTint = WarningAmber,
        badgeText = if (pendingCount > 0) "$pendingCount" else null,
        testTag = "tile_daftar_pesanan"
    )
    DashboardQuickMenu.RIWAYAT -> QuickMenuVisualSpec(
        title = "Riwayat",
        subtitle = "$completedCount transaksi selesai",
        icon = Icons.Default.History,
        iconBg = Color(0xFFE0E7FF),
        iconTint = Color(0xFF4338CA),
        badgeText = null,
        testTag = "tile_riwayat_transaksi"
    )
    DashboardQuickMenu.DISKON -> QuickMenuVisualSpec(
        title = "Diskon",
        subtitle = "Promo & diskon barang",
        icon = Icons.Default.LocalOffer,
        iconBg = Color(0xFFFEE2E2),
        iconTint = Color(0xFFDC2626),
        badgeText = if (activeDiscountCount > 0) "$activeDiscountCount" else null,
        testTag = "tile_pengaturan_diskon"
    )
    DashboardQuickMenu.GUDANG -> QuickMenuVisualSpec(
        title = "Gudang",
        subtitle = "$warehouseTotalUnit unit stok",
        icon = Icons.Default.LocalShipping,
        iconBg = Color(0xFFCCFBF1),
        iconTint = Color(0xFF0F766E),
        badgeText = if (criticalStockCount > 0) "$criticalStockCount" else null,
        testTag = "tile_gudang"
    )
    DashboardQuickMenu.PELANGGAN -> QuickMenuVisualSpec(
        title = "Pelanggan",
        subtitle = "$customersCount pelanggan",
        icon = Icons.Default.People,
        iconBg = Color(0xFFF3E8FF),
        iconTint = Color(0xFF7E22CE),
        badgeText = null,
        testTag = "tile_pelanggan"
    )
    DashboardQuickMenu.MANAJEMEN_KASIR -> QuickMenuVisualSpec(
        title = "Karyawan",
        subtitle = "$cashierCount akun kasir",
        icon = Icons.Default.Group,
        iconBg = PrimaryBlueContainer,
        iconTint = PrimaryBlue,
        badgeText = null,
        testTag = "tile_karyawan"
    )
    DashboardQuickMenu.LOG_AKTIVITAS -> QuickMenuVisualSpec(
        title = "Log Aktivitas",
        subtitle = "Pantau aktivitas kasir",
        icon = Icons.Default.Assignment,
        iconBg = Color(0xFFFEF3C7),
        iconTint = Color(0xFFB45309),
        badgeText = null,
        testTag = "tile_log_aktivitas"
    )
    DashboardQuickMenu.LAPORAN_KEUANGAN -> QuickMenuVisualSpec(
        title = "Laporan",
        subtitle = "Laba rugi & arus kas",
        icon = Icons.Default.Assessment,
        iconBg = Color(0xFFDCFCE7),
        iconTint = Color(0xFF15803D),
        badgeText = null,
        testTag = "tile_laporan_keuangan"
    )
    DashboardQuickMenu.GENERATE_BARCODE -> QuickMenuVisualSpec(
        title = "Barcode / QR",
        subtitle = "Cetak label & stiker",
        icon = Icons.Default.QrCode2,
        iconBg = Color(0xFFE0F2FE),
        iconTint = Color(0xFF0369A1),
        badgeText = null,
        testTag = "tile_generate_barcode"
    )
    DashboardQuickMenu.LAYANAN -> QuickMenuVisualSpec(
        title = "Layanan",
        subtitle = if (serviceActive) "Layanan / Pajak aktif" else "Atur layanan & pajak",
        icon = Icons.Default.RoomService,
        iconBg = Color(0xFFFCE7F3),
        iconTint = Color(0xFFBE185D),
        badgeText = null,
        testTag = "tile_layanan"
    )
    DashboardQuickMenu.AI_PRODUK -> QuickMenuVisualSpec(
        title = "AI Produk",
        subtitle = "Buat produk & foto AI",
        icon = Icons.Default.AutoAwesome,
        iconBg = Color(0xFFEDE9FE),
        iconTint = Color(0xFF6D28D9),
        badgeText = null,
        testTag = "tile_ai_produk"
    )
    DashboardQuickMenu.RETUR_PENJUALAN -> QuickMenuVisualSpec(
        title = "Retur Nota",
        subtitle = "Refund & pulih stok",
        icon = Icons.Default.AssignmentReturn,
        iconBg = DangerRedContainer,
        iconTint = DangerRed,
        badgeText = null,
        testTag = "tile_retur_penjualan"
    )
    DashboardQuickMenu.LOYALTY_VOUCHER -> QuickMenuVisualSpec(
        title = "Poin & Promo",
        subtitle = "Voucher & tier member",
        icon = Icons.Default.Loyalty,
        iconBg = PrimaryBlueContainer,
        iconTint = PrimaryBlue,
        badgeText = null,
        testTag = "tile_loyalty_voucher"
    )
    DashboardQuickMenu.PUSAT_COIN -> QuickMenuVisualSpec(
        title = "Pusat Coin",
        subtitle = "Saldo, order & top up",
        icon = Icons.Default.MonetizationOn,
        iconBg = DangerRedContainer,
        iconTint = DangerRed,
        badgeText = null,
        testTag = "tile_pusat_coin"
    )
}

@Composable
private fun QuickAccessTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    iconBg: Color,
    iconTint: Color,
    badgeText: String?,
    isPosHighlight: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isPosHighlight) Color.Transparent else PureWhite
        ),
        border = BorderStroke(
            width = 1.dp,
            color = if (isPosHighlight) Color(0xFF0EA5E9) else SlateBorder.copy(alpha = 0.9f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isPosHighlight) 4.dp else 1.5.dp),
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        val containerMod = if (isPosHighlight) {
            Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(Color(0xFF0F766E), Color(0xFF0EA5E9))
                    )
                )
                .padding(horizontal = 12.dp, vertical = 10.dp)
        } else {
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp)
        }
        Column(modifier = containerMod) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = iconBg,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(icon, contentDescription = title, tint = iconTint, modifier = Modifier.size(20.dp))
                    }
                }
                if (badgeText != null) {
                    Badge(containerColor = DangerRed, contentColor = PureWhite) {
                        Text(badgeText, modifier = Modifier.padding(horizontal = 4.dp))
                    }
                } else if (isPosHighlight) {
                    Surface(
                        color = PureWhite.copy(alpha = 0.22f),
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Text(
                            text = "UTAMA",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = PureWhite,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = if (isPosHighlight) PureWhite else SlateTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = if (isPosHighlight) PureWhite.copy(alpha = 0.88f) else SlateTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SalesTrendChartCard(
    transactions: List<TransactionRecord>,
    cashFlows: List<CashFlowRecord>
) {
    var periodMode by remember { mutableStateOf(ChartPeriodMode.DAILY_7) }
    val points = remember(transactions, cashFlows, periodMode) {
        buildTrendPoints(transactions, cashFlows, periodMode)
    }
    var selectedIdx by remember(points) { mutableIntStateOf((points.size - 1).coerceAtLeast(0)) }

    val maxAmount = remember(points) {
        points.maxOfOrNull { maxOf(it.salesAmount, it.expenseAmount) }?.coerceAtLeast(1L) ?: 1L
    }
    val totalSalesPeriod = remember(points) { points.sumOf { it.salesAmount } }
    val totalExpensePeriod = remember(points) { points.sumOf { it.expenseAmount } }
    val selectedPoint = points.getOrNull(selectedIdx)

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = PureWhite),
        border = BorderStroke(1.dp, SlateBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("dashboard_trend_chart_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        color = PrimaryBlueContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.BarChart, contentDescription = null, tint = PrimaryBlue)
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Grafik Tren Penjualan",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = SlateTextPrimary
                        )
                        Text(
                            text = if (periodMode == ChartPeriodMode.DAILY_7) "7 Hari Terakhir" else "6 Bulan Terakhir",
                            style = MaterialTheme.typography.bodySmall,
                            color = SlateTextSecondary
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ChartPeriodMode.entries.forEach { mode ->
                        FilterChip(
                            selected = periodMode == mode,
                            onClick = { periodMode = mode },
                            label = { Text(mode.label, style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PrimaryBlue,
                                selectedLabelColor = PureWhite
                            ),
                            modifier = Modifier.testTag("chart_period_${mode.name.lowercase()}")
                        )
                    }
                }
            }

            // Highlight selected bar / point
            if (selectedPoint != null) {
                Surface(
                    color = SlateBackground,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, SlateBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateContentSize(tween(180))
                ) {
                    AnimatedContent(
                        targetState = selectedPoint,
                        transitionSpec = {
                            fadeIn(tween(160)).togetherWith(fadeOut(tween(120)))
                        },
                        label = "dashboard_chart_selected_point"
                    ) { pt ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Periode ${pt.label}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = SlateTextPrimary
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text(
                                    text = "Masuk: ${Formatters.rupiah(pt.salesAmount)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = PrimaryBlue
                                )
                                Text(
                                    text = "Keluar: ${Formatters.rupiah(pt.expenseAmount)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = DangerRed
                                )
                            }
                        }
                    }
                }
            }

            // Responsive Canvas Chart (Bars + Smooth Trend Line + Area Gradient)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(176.dp)
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(points) {
                            detectTapGestures { offset ->
                                if (points.isNotEmpty() && size.width > 0) {
                                    val slotW = size.width.toFloat() / points.size
                                    val idx = (offset.x / slotW).toInt().coerceIn(0, points.lastIndex)
                                    selectedIdx = idx
                                }
                            }
                        }
                ) {
                    val leftPad = 8.dp.toPx()
                    val rightPad = 8.dp.toPx()
                    val topPad = 14.dp.toPx()
                    val bottomPad = 10.dp.toPx()
                    val chartW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
                    val chartH = (size.height - topPad - bottomPad).coerceAtLeast(1f)

                    // Subtle horizontal dashed gridlines
                    val gridPaintColor = Color(0xFFE2E8F0)
                    for (g in 0..3) {
                        val gy = topPad + chartH * (g / 3f)
                        drawLine(
                            color = gridPaintColor,
                            start = Offset(leftPad, gy),
                            end = Offset(leftPad + chartW, gy),
                            strokeWidth = 1.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))
                        )
                    }

                    if (points.isEmpty()) return@Canvas

                    val slotW = chartW / points.size
                    val barW = (slotW * 0.34f).coerceIn(10f, 34f)
                    val salesOffsets = mutableListOf<Offset>()

                    points.forEachIndexed { idx, pt ->
                        val cx = leftPad + slotW * idx + slotW / 2f
                        val salesRatio = (pt.salesAmount.toFloat() / maxAmount.toFloat()).coerceIn(0f, 1f)
                        val expenseRatio = (pt.expenseAmount.toFloat() / maxAmount.toFloat()).coerceIn(0f, 1f)

                        val salesH = (chartH * salesRatio).coerceAtLeast(if (pt.salesAmount > 0) 6f else 2f)
                        val expH = (chartH * expenseRatio).coerceAtLeast(if (pt.expenseAmount > 0) 6f else 0f)

                        val isSelected = idx == selectedIdx
                        if (isSelected) {
                            drawRoundRect(
                                color = PrimaryBlueContainer.copy(alpha = 0.45f),
                                topLeft = Offset(cx - slotW * 0.42f, topPad - 4f),
                                size = Size(slotW * 0.84f, chartH + 8f),
                                cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
                            )
                        }

                        // Sales bar
                        val salesLeft = if (expH > 0f) cx - barW - 2f else cx - barW / 2f
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    PrimaryBlue,
                                    PrimaryBlue.copy(alpha = 0.72f)
                                )
                            ),
                            topLeft = Offset(salesLeft, topPad + chartH - salesH),
                            size = Size(barW, salesH),
                            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                        )

                        // Expense bar
                        if (expH > 0f) {
                            drawRoundRect(
                                color = DangerRed.copy(alpha = 0.82f),
                                topLeft = Offset(cx + 2f, topPad + chartH - expH),
                                size = Size(barW * 0.78f, expH),
                                cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
                            )
                        }

                        salesOffsets.add(Offset(cx, topPad + chartH - salesH))
                    }

                    // Trend line overlay across sales tops
                    if (salesOffsets.size >= 2) {
                        val linePath = Path().apply {
                            moveTo(salesOffsets.first().x, salesOffsets.first().y)
                            for (i in 1 until salesOffsets.size) {
                                val prev = salesOffsets[i - 1]
                                val curr = salesOffsets[i]
                                val midX = (prev.x + curr.x) / 2f
                                cubicTo(midX, prev.y, midX, curr.y, curr.x, curr.y)
                            }
                        }
                        drawPath(
                            path = linePath,
                            color = SuccessGreen,
                            style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }

                    salesOffsets.forEachIndexed { idx, pt ->
                        val active = idx == selectedIdx
                        drawCircle(
                            color = PureWhite,
                            radius = if (active) 5.5.dp.toPx() else 4.dp.toPx(),
                            center = pt
                        )
                        drawCircle(
                            color = if (active) PrimaryBlueDark else SuccessGreen,
                            radius = if (active) 3.8.dp.toPx() else 2.6.dp.toPx(),
                            center = pt
                        )
                    }
                }
            }

            // X-axis Labels row (tappable too)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                points.forEachIndexed { idx, pt ->
                    val isSelected = idx == selectedIdx
                    Text(
                        text = pt.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                        color = if (isSelected) PrimaryBlue else SlateTextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Clip,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { selectedIdx = idx }
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                    )
                }
            }

            HorizontalDivider(color = SlateBorder)

            // Legend + Period Totals
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ChartLegendItem(color = PrimaryBlue, label = "Penjualan (${Formatters.rupiah(totalSalesPeriod)})")
                    ChartLegendItem(color = DangerRed, label = "Keluar (${Formatters.rupiah(totalExpensePeriod)})")
                }
            }
        }
    }
}

@Composable
private fun ChartLegendItem(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = SlateTextSecondary,
            maxLines = 1
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RoleBreakdownBottomSheet(
    type: SaldoBreakdownType,
    rows: List<RoleBreakdownRow>,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val grandTotal = remember(type, rows) {
        rows.sumOf { row ->
            when (type) {
                SaldoBreakdownType.TOTAL -> row.netTotal
                SaldoBreakdownType.TUNAI -> row.netTunai
                SaldoBreakdownType.NON_TUNAI -> row.netNonTunai
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = PureWhite
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
                .navigationBarsPadding()
                .testTag("role_breakdown_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = type.title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = SlateTextPrimary
            )
            Surface(
                color = PrimaryBlueContainer.copy(alpha = 0.5f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Total Keseluruhan", style = MaterialTheme.typography.titleSmall, color = PrimaryBlue)
                    Text(
                        text = Formatters.rupiah(grandTotal),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = PrimaryBlue
                    )
                }
            }

            if (rows.isEmpty()) {
                Text(
                    text = "Belum ada transaksi atau catatan arus kas per role.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SlateTextMuted,
                    modifier = Modifier.padding(vertical = 12.dp)
                )
            } else {
                rows.forEach { r ->
                    val nominal = when (type) {
                        SaldoBreakdownType.TOTAL -> r.netTotal
                        SaldoBreakdownType.TUNAI -> r.netTunai
                        SaldoBreakdownType.NON_TUNAI -> r.netNonTunai
                    }
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = SlateBackground),
                        border = BorderStroke(1.dp, SlateBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Surface(
                                        color = PrimaryBlueContainer,
                                        shape = CircleShape,
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(Icons.Default.Person, contentDescription = null, tint = PrimaryBlue, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Column {
                                        Text(r.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text(
                                            text = "${r.roleLabel} • ${r.trxCount} transaksi selesai",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = SlateTextSecondary
                                        )
                                    }
                                }
                                Text(
                                    text = Formatters.rupiah(nominal),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (nominal >= 0) PrimaryBlue else DangerRed
                                )
                            }

                            if (type == SaldoBreakdownType.TOTAL) {
                                HorizontalDivider(color = SlateBorder)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Tunai: ${Formatters.rupiah(r.netTunai)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SuccessGreen
                                    )
                                    Text(
                                        text = "Non-Tunai: ${Formatters.rupiah(r.netNonTunai)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = PrimaryBlue
                                    )
                                }
                            }
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Tutup")
            }
        }
    }
}

private fun computeRoleBreakdowns(
    users: List<UserAccount>,
    transactions: List<TransactionRecord>,
    cashFlows: List<CashFlowRecord>
): List<RoleBreakdownRow> {
    data class Acc(
        val displayName: String,
        val roleLabel: String,
        var salesTunai: Long = 0L,
        var salesNonTunai: Long = 0L,
        var cashInTunai: Long = 0L,
        var cashInNonTunai: Long = 0L,
        var cashOutTunai: Long = 0L,
        var cashOutNonTunai: Long = 0L,
        var trxCount: Int = 0
    )

    val byKey = linkedMapOf<String, Acc>()
    val kasirNumberByName = mutableMapOf<String, String>()
    var kasirIdx = 1
    users.forEach { u ->
        val roleTag = if (u.isOwner) {
            "Owner"
        } else {
            val tag = "Karyawan $kasirIdx"
            kasirIdx++
            tag
        }
        kasirNumberByName[u.nama.trim().lowercase()] = roleTag
        byKey[u.nama.trim().lowercase()] = Acc(
            displayName = u.nama,
            roleLabel = roleTag
        )
    }

    fun getOrCreate(actorName: String): Acc {
        val clean = actorName.trim().ifBlank { "Karyawan" }
        val key = clean.lowercase()
        return byKey.getOrPut(key) {
            val guessedRole = when {
                key.contains("owner") -> "Owner"
                else -> kasirNumberByName[key] ?: "Karyawan"
            }
            Acc(displayName = clean, roleLabel = guessedRole)
        }
    }

    transactions
        .filter { it.status.equals("Selesai", true) || it.status.equals("Lunas", true) }
        .forEach { trx ->
            val acc = getOrCreate(trx.kasir)
            acc.trxCount += 1
            val splits = trx.parseSplitPayments()
            if (splits.isNotEmpty()) {
                splits.forEach { part ->
                    if (part.method.equals("Tunai", true)) {
                        acc.salesTunai += part.amount
                    } else {
                        acc.salesNonTunai += part.amount
                    }
                }
            } else if (trx.metodeBayar.equals("Tunai", true)) {
                acc.salesTunai += trx.totalHarga
            } else {
                acc.salesNonTunai += trx.totalHarga
            }
        }

    cashFlows.forEach { cf ->
        val acc = getOrCreate(cf.inputOleh)
        val isMasuk = cf.jenisTransaksi.equals("Masuk", true)
        val isTunai = cf.metode.equals("Tunai", true)
        when {
            isMasuk && isTunai -> acc.cashInTunai += cf.nominal
            isMasuk && !isTunai -> acc.cashInNonTunai += cf.nominal
            !isMasuk && isTunai -> acc.cashOutTunai += cf.nominal
            else -> acc.cashOutNonTunai += cf.nominal
        }
    }

    return byKey.values
        .map {
            RoleBreakdownRow(
                displayName = it.displayName,
                roleLabel = it.roleLabel,
                salesTunai = it.salesTunai,
                salesNonTunai = it.salesNonTunai,
                cashInTunai = it.cashInTunai,
                cashInNonTunai = it.cashInNonTunai,
                cashOutTunai = it.cashOutTunai,
                cashOutNonTunai = it.cashOutNonTunai,
                trxCount = it.trxCount
            )
        }
        .sortedWith(compareByDescending<RoleBreakdownRow> { it.roleLabel == "Owner" }.thenByDescending { it.netTotal })
}

private fun buildTrendPoints(
    transactions: List<TransactionRecord>,
    cashFlows: List<CashFlowRecord>,
    mode: ChartPeriodMode
): List<TrendPoint> {
    val idLocale = Locale.Builder().setLanguage("id").setRegion("ID").build()
    val completed = transactions.filter {
        it.status.equals("Selesai", true) || it.status.equals("Lunas", true)
    }
    val expenses = cashFlows.filter { it.jenisTransaksi.equals("Keluar", true) }

    return if (mode == ChartPeriodMode.DAILY_7) {
        val keyFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val lblFmt = SimpleDateFormat("dd/MM", idLocale)
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -6)
        (0 until 7).map { offset ->
            val date = cal.time
            val key = keyFmt.format(date)
            val label = lblFmt.format(date)
            cal.add(Calendar.DAY_OF_YEAR, 1)
            val sales = completed.filter { it.tanggal == key }.sumOf { it.totalHarga }
            val exp = expenses.filter { it.tanggal == key }.sumOf { it.nominal }
            TrendPoint(key = key, label = label, salesAmount = sales, expenseAmount = exp)
        }
    } else {
        val keyFmt = SimpleDateFormat("yyyy-MM", Locale.US)
        val lblFmt = SimpleDateFormat("MMM", idLocale)
        val cal = Calendar.getInstance()
        cal.set(Calendar.DAY_OF_MONTH, 1)
        cal.add(Calendar.MONTH, -5)
        (0 until 6).map {
            val date = cal.time
            val key = keyFmt.format(date)
            val label = lblFmt.format(date)
            cal.add(Calendar.MONTH, 1)
            val sales = completed.filter { it.tanggal.startsWith(key) }.sumOf { it.totalHarga }
            val exp = expenses.filter { it.tanggal.startsWith(key) }.sumOf { it.nominal }
            TrendPoint(key = key, label = label, salesAmount = sales, expenseAmount = exp)
        }
    }
}

