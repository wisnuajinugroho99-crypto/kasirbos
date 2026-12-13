package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Loyalty
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.domain.model.Customer
import com.example.domain.model.LoyaltyCalculator
import com.example.domain.model.LoyaltyConfig
import com.example.domain.model.MemberTier
import com.example.domain.model.PromoVoucher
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
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberContainer
import com.example.ui.viewmodel.KasirViewModel
import com.example.util.Formatters

@Composable
fun LoyaltyManagementScreen(viewModel: KasirViewModel) {
    val loyaltyConfig by viewModel.loyaltyConfig.collectAsStateWithLifecycle()
    val promoVouchers by viewModel.promoVouchers.collectAsStateWithLifecycle()
    val customers by viewModel.customers.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Poin Otomatis, 1 = Voucher & Promo, 2 = Tingkatan Member
    var editingVoucher by remember { mutableStateOf<PromoVoucher?>(null) }
    var showVoucherDialog by remember { mutableStateOf(false) }
    var deletingVoucher by remember { mutableStateOf<PromoVoucher?>(null) }
    var adjustingCustomer by remember { mutableStateOf<Customer?>(null) }

    Scaffold(
        containerColor = SlateBackground,
        floatingActionButton = {
            if (selectedTab == 1) {
                FloatingActionButton(
                    onClick = {
                        editingVoucher = null
                        showVoucherDialog = true
                    },
                    containerColor = PrimaryBlue,
                    contentColor = PureWhite,
                    modifier = Modifier.testTag("loyalty_add_voucher_fab")
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Tambah Voucher")
                }
            }
        }
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            TabRow(selectedTabIndex = selectedTab, containerColor = PureWhite, contentColor = PrimaryBlue) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Poin Otomatis") },
                    modifier = Modifier.testTag("loyalty_tab_points")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Voucher (${promoVouchers.size})") },
                    modifier = Modifier.testTag("loyalty_tab_vouchers")
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text("Tingkatan Member") },
                    modifier = Modifier.testTag("loyalty_tab_tiers")
                )
            }

            when (selectedTab) {
                0 -> PointsAutomationTab(
                    config = loyaltyConfig,
                    customers = customers,
                    onSaveConfig = { viewModel.saveLoyaltyConfig(it) },
                    onAdjustCustomer = { adjustingCustomer = it }
                )
                1 -> VoucherPromoTab(
                    vouchers = promoVouchers,
                    onToggleVoucher = { viewModel.togglePromoVoucher(it) },
                    onEditVoucher = {
                        editingVoucher = it
                        showVoucherDialog = true
                    },
                    onDeleteVoucher = { deletingVoucher = it }
                )
                2 -> MemberTiersTab(
                    config = loyaltyConfig,
                    customers = customers,
                    onSaveConfig = { viewModel.saveLoyaltyConfig(it) },
                    onAdjustCustomer = { adjustingCustomer = it }
                )
            }
        }
    }

    if (showVoucherDialog) {
        PromoVoucherFormDialog(
            initial = editingVoucher,
            onDismiss = { showVoucherDialog = false },
            onSave = { voucher ->
                viewModel.savePromoVoucher(voucher) { showVoucherDialog = false }
            }
        )
    }

    if (deletingVoucher != null) {
        val target = deletingVoucher!!
        AlertDialog(
            onDismissRequest = { deletingVoucher = null },
            title = { Text("Hapus Voucher ${target.normalizedCode}?") },
            text = { Text("Kode promo '${target.name}' akan dihapus dari perangkat dan server cloud.") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deletePromoVoucher(target)
                        deletingVoucher = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DangerRed)
                ) { Text("Hapus") }
            },
            dismissButton = { TextButton(onClick = { deletingVoucher = null }) { Text("Batal") } }
        )
    }

    if (adjustingCustomer != null) {
        CustomerLoyaltyAdjustDialog(
            customer = adjustingCustomer!!,
            config = loyaltyConfig,
            onDismiss = { adjustingCustomer = null },
            onSave = { ptsDelta, creditDelta, tierOverride, reason ->
                viewModel.adjustCustomerLoyalty(
                    customerId = adjustingCustomer!!.id,
                    pointsDelta = ptsDelta,
                    creditDelta = creditDelta,
                    tierOverride = tierOverride,
                    reason = reason
                ) { adjustingCustomer = null }
            }
        )
    }
}

@Composable
private fun PointsAutomationTab(
    config: LoyaltyConfig,
    customers: List<Customer>,
    onSaveConfig: (LoyaltyConfig) -> Unit,
    onAdjustCustomer: (Customer) -> Unit
) {
    var enabled by remember { mutableStateOf(config.enabled) }
    var earnStepText by remember { mutableStateOf(config.earnStepRp.toString()) }
    var pointsPerStepText by remember { mutableStateOf(config.pointsPerStep.toString()) }
    var redeemValText by remember { mutableStateOf(config.redeemValuePerPointRp.toString()) }
    var custSearch by remember { mutableStateOf("") }

    LaunchedEffect(config) {
        enabled = config.enabled
        earnStepText = config.earnStepRp.toString()
        pointsPerStepText = config.pointsPerStep.toString()
        redeemValText = config.redeemValuePerPointRp.toString()
    }

    val previewConfig = config.copy(
        enabled = enabled,
        earnStepRp = earnStepText.toLongOrNull()?.coerceAtLeast(1000L) ?: config.earnStepRp,
        pointsPerStep = pointsPerStepText.toIntOrNull()?.coerceAtLeast(1) ?: config.pointsPerStep,
        redeemValuePerPointRp = redeemValText.toLongOrNull()?.coerceAtLeast(1L) ?: config.redeemValuePerPointRp
    )
    val filteredCustomers = remember(customers, custSearch) {
        val q = custSearch.trim()
        customers.filter { q.isEmpty() || it.nama.contains(q, true) || it.noTelepon.contains(q, true) }
            .sortedByDescending { it.loyaltyPoints + (it.creditBalance / 1000L).toInt() }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().navigationBarsPadding(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = PureWhite),
                border = BorderStroke(1.dp, SlateBorder)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.Loyalty, contentDescription = null, tint = PrimaryBlue)
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text("Aktifkan Poin & Member Loyalty", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("Poin otomatis bertambah tiap transaksi lunas.", style = MaterialTheme.typography.bodySmall, color = SlateTextSecondary)
                            }
                        }
                        Switch(checked = enabled, onCheckedChange = { enabled = it }, modifier = Modifier.testTag("loyalty_enabled_switch"))
                    }
                    HorizontalDivider(color = SlateBorder)
                    OutlinedTextField(
                        value = earnStepText,
                        onValueChange = { earnStepText = it.filter { c -> c.isDigit() } },
                        label = { Text("Setiap Kelipatan Belanja (Rp)") },
                        prefix = { Text("Rp ") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("loyalty_earn_step_input"),
                        shape = RoundedCornerShape(12.dp)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = pointsPerStepText,
                            onValueChange = { pointsPerStepText = it.filter { c -> c.isDigit() } },
                            label = { Text("Poin Didapat") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("loyalty_points_per_step_input"),
                            shape = RoundedCornerShape(12.dp)
                        )
                        OutlinedTextField(
                            value = redeemValText,
                            onValueChange = { redeemValText = it.filter { c -> c.isDigit() } },
                            label = { Text("Nilai 1 Poin (Rp)") },
                            prefix = { Text("Rp ") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("loyalty_redeem_val_input"),
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                    val sampleEarn = LoyaltyCalculator.computeEarnedPoints(100_000L, MemberTier.REGULER, previewConfig)
                    Surface(color = PrimaryBlueContainer.copy(alpha = 0.45f), shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "Simulasi: Belanja Rp 100.000 (Reguler) dapat +$sampleEarn poin = senilai ${Formatters.rupiah(sampleEarn * previewConfig.redeemValuePerPointRp)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = PrimaryBlue,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                    Button(
                        onClick = { onSaveConfig(previewConfig) },
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("loyalty_save_points_config"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Simpan Aturan Poin", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        item {
            OutlinedTextField(
                value = custSearch,
                onValueChange = { custSearch = it },
                placeholder = { Text("Cari pelanggan untuk cek atau sesuaikan poin & saldo...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )
        }

        items(filteredCustomers, key = { it.id }) { cust ->
            CustomerLoyaltyRowCard(cust = cust, config = config, onAdjust = { onAdjustCustomer(cust) })
        }
    }
}

@Composable
private fun VoucherPromoTab(
    vouchers: List<PromoVoucher>,
    onToggleVoucher: (PromoVoucher) -> Unit,
    onEditVoucher: (PromoVoucher) -> Unit,
    onDeleteVoucher: (PromoVoucher) -> Unit
) {
    var search by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("Semua") }
    val filtered = remember(vouchers, search, filter) {
        val q = search.trim()
        vouchers.filter { v ->
            val fMatch = when (filter) {
                "Aktif" -> v.active && !v.isExhausted()
                "Nonaktif" -> !v.active || v.isExhausted()
                else -> true
            }
            val sMatch = q.isEmpty() || v.normalizedCode.contains(q, true) || v.name.contains(q, true)
            fMatch && sMatch
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Surface(color = PureWhite, shadowElevation = 1.dp) {
            Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Cari kode atau nama promo...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Semua", "Aktif", "Nonaktif").forEach { f ->
                        FilterChip(selected = filter == f, onClick = { filter = f }, label = { Text(f) })
                    }
                }
            }
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize().navigationBarsPadding(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (filtered.isEmpty()) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = PureWhite), border = BorderStroke(1.dp, SlateBorder)) {
                        Column(modifier = Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Default.CardGiftcard, contentDescription = null, tint = SlateTextMuted, modifier = Modifier.size(38.dp))
                            Spacer(Modifier.height(8.dp))
                            Text("Belum ada voucher promo. Tekan + untuk membuat.", color = SlateTextMuted)
                        }
                    }
                }
            } else {
                items(filtered, key = { it.id }) { v ->
                    val discountTxt = if (v.discountType == PromoVoucher.TYPE_NOMINAL) {
                        Formatters.rupiah(v.discountValue)
                    } else "${v.discountValue}%" + if (v.maxDiscount > 0L) " (Maks ${Formatters.rupiah(v.maxDiscount)})" else ""
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = PureWhite),
                        border = BorderStroke(1.dp, if (v.active) PrimaryBlue.copy(alpha = 0.45f) else SlateBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Surface(color = PrimaryBlue, shape = RoundedCornerShape(6.dp)) {
                                            Text(v.normalizedCode, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = PureWhite, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                                        }
                                        Surface(color = SuccessGreenContainer, shape = RoundedCornerShape(6.dp)) {
                                            Text(discountTxt, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = SuccessGreen, modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp))
                                        }
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(v.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                }
                                Switch(checked = v.active, onCheckedChange = { onToggleVoucher(v) }, modifier = Modifier.testTag("voucher_toggle_${v.normalizedCode}"))
                            }
                            val quotaTxt = if (v.quota <= 0) "Tanpa batas (${v.usedCount} terpakai)" else "${v.usedCount} / ${v.quota} terpakai"
                            val expTxt = if (v.expiryDate.isBlank()) "Tanpa batas waktu" else "Exp ${v.expiryDate}"
                            Text(
                                text = "Min. belanja ${Formatters.rupiah(v.minPurchase)} • Min. Tier ${MemberTier.fromRaw(v.minTier).label}",
                                style = MaterialTheme.typography.bodySmall,
                                color = SlateTextSecondary
                            )
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("$quotaTxt • $expTxt", style = MaterialTheme.typography.labelSmall, color = SlateTextMuted, modifier = Modifier.weight(1f))
                                Row {
                                    IconButton(onClick = { onEditVoucher(v) }) {
                                        Icon(Icons.Default.Edit, contentDescription = "Edit voucher", tint = PrimaryBlue)
                                    }
                                    IconButton(onClick = { onDeleteVoucher(v) }) {
                                        Icon(Icons.Default.DeleteOutline, contentDescription = "Hapus voucher", tint = DangerRed)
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
private fun MemberTiersTab(
    config: LoyaltyConfig,
    customers: List<Customer>,
    onSaveConfig: (LoyaltyConfig) -> Unit,
    onAdjustCustomer: (Customer) -> Unit
) {
    var silverSpend by remember { mutableStateOf(config.silverMinSpendRp.toString()) }
    var goldSpend by remember { mutableStateOf(config.goldMinSpendRp.toString()) }
    var platinumSpend by remember { mutableStateOf(config.platinumMinSpendRp.toString()) }
    var silverDisc by remember { mutableStateOf(config.silverDiscountPercent.toString()) }
    var goldDisc by remember { mutableStateOf(config.goldDiscountPercent.toString()) }
    var platinumDisc by remember { mutableStateOf(config.platinumDiscountPercent.toString()) }
    var selectedTierFilter by remember { mutableStateOf<MemberTier?>(null) }

    LaunchedEffect(config) {
        silverSpend = config.silverMinSpendRp.toString()
        goldSpend = config.goldMinSpendRp.toString()
        platinumSpend = config.platinumMinSpendRp.toString()
        silverDisc = config.silverDiscountPercent.toString()
        goldDisc = config.goldDiscountPercent.toString()
        platinumDisc = config.platinumDiscountPercent.toString()
    }

    val tierCounts = remember(customers, config) {
        MemberTier.entries.associateWith { tier ->
            customers.count { LoyaltyCalculator.resolveMemberTier(it.totalBelanja, it.tierOverride, config) == tier }
        }
    }
    val shownCustomers = remember(customers, config, selectedTierFilter) {
        customers.filter { cust ->
            selectedTierFilter == null || LoyaltyCalculator.resolveMemberTier(cust.totalBelanja, cust.tierOverride, config) == selectedTierFilter
        }.sortedByDescending { it.totalBelanja }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().navigationBarsPadding(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = selectedTierFilter == null,
                    onClick = { selectedTierFilter = null },
                    label = { Text("Semua (${customers.size})") }
                )
                MemberTier.entries.forEach { tier ->
                    FilterChip(
                        selected = selectedTierFilter == tier,
                        onClick = { selectedTierFilter = tier },
                        label = { Text("${tier.label} (${tierCounts[tier] ?: 0})") },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = PrimaryBlue, selectedLabelColor = PureWhite)
                    )
                }
            }
        }

        item {
            Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = PureWhite), border = BorderStroke(1.dp, SlateBorder)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.WorkspacePremium, contentDescription = null, tint = PrimaryBlue)
                        Spacer(Modifier.width(8.dp))
                        Text("Aturan Tingkatan Member (Auto-Upgrade)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                    TierRuleEditorRow("Silver (${config.silverMultiplier}x poin)", silverSpend, { silverSpend = it }, silverDisc, { silverDisc = it })
                    TierRuleEditorRow("Gold (${config.goldMultiplier}x poin)", goldSpend, { goldSpend = it }, goldDisc, { goldDisc = it })
                    TierRuleEditorRow("Platinum (${config.platinumMultiplier}x poin)", platinumSpend, { platinumSpend = it }, platinumDisc, { platinumDisc = it })
                    Button(
                        onClick = {
                            onSaveConfig(
                                config.copy(
                                    silverMinSpendRp = silverSpend.toLongOrNull()?.coerceAtLeast(1000L) ?: config.silverMinSpendRp,
                                    goldMinSpendRp = goldSpend.toLongOrNull()?.coerceAtLeast(1000L) ?: config.goldMinSpendRp,
                                    platinumMinSpendRp = platinumSpend.toLongOrNull()?.coerceAtLeast(1000L) ?: config.platinumMinSpendRp,
                                    silverDiscountPercent = silverDisc.toIntOrNull()?.coerceIn(0, 50) ?: config.silverDiscountPercent,
                                    goldDiscountPercent = goldDisc.toIntOrNull()?.coerceIn(0, 50) ?: config.goldDiscountPercent,
                                    platinumDiscountPercent = platinumDisc.toIntOrNull()?.coerceIn(0, 50) ?: config.platinumDiscountPercent
                                )
                            )
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("loyalty_save_tier_config"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Simpan Tingkatan Member", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        items(shownCustomers, key = { it.id }) { cust ->
            CustomerLoyaltyRowCard(cust = cust, config = config, onAdjust = { onAdjustCustomer(cust) })
        }
    }
}

@Composable
private fun TierRuleEditorRow(
    title: String,
    minSpend: String,
    onMinSpendChange: (String) -> Unit,
    discountPct: String,
    onDiscountChange: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = PrimaryBlue)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = minSpend,
                onValueChange = { onMinSpendChange(it.filter { c -> c.isDigit() }) },
                label = { Text("Min. Belanja (Rp)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(0.65f),
                shape = RoundedCornerShape(10.dp)
            )
            OutlinedTextField(
                value = discountPct,
                onValueChange = { onDiscountChange(it.filter { c -> c.isDigit() }) },
                label = { Text("Diskon %") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(0.35f),
                shape = RoundedCornerShape(10.dp)
            )
        }
    }
}

@Composable
private fun CustomerLoyaltyRowCard(cust: Customer, config: LoyaltyConfig, onAdjust: () -> Unit) {
    val tier = LoyaltyCalculator.resolveMemberTier(cust.totalBelanja, cust.tierOverride, config)
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = PureWhite),
        border = BorderStroke(1.dp, SlateBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(cust.nama, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = SlateTextPrimary)
                Text("Belanja ${Formatters.rupiah(cust.totalBelanja)} • ${cust.totalTransaksi} Trx", style = MaterialTheme.typography.bodySmall, color = SlateTextSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(color = PrimaryBlueContainer, shape = RoundedCornerShape(6.dp)) {
                        Text(tier.label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = PrimaryBlue, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                    }
                    Surface(color = WarningAmberContainer, shape = RoundedCornerShape(6.dp)) {
                        Text("${cust.loyaltyPoints} Poin", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = WarningAmber, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                    }
                    if (cust.creditBalance > 0L) {
                        Surface(color = SuccessGreenContainer, shape = RoundedCornerShape(6.dp)) {
                            Text("Saldo ${Formatters.rupiah(cust.creditBalance)}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = SuccessGreen, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                        }
                    }
                }
            }
            OutlinedButton(onClick = onAdjust, modifier = Modifier.height(48.dp)) {
                Text("Atur")
            }
        }
    }
}
