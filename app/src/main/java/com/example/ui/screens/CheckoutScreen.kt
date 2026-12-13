package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.model.LoyaltyCalculator
import com.example.domain.model.MemberTier
import com.example.domain.model.PaymentOrderMode
import com.example.domain.model.PromoVoucher
import com.example.domain.model.QUICK_CASH_NOMINALS
import com.example.domain.model.TransactionRecord
import com.example.domain.model.VoucherValidationResult
import com.example.domain.model.addQuickCashNominal
import com.example.ui.components.ReceiptPreviewDialog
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

private val SPECIAL_TIER_PRESETS = listOf("Keluarga", "Sahabat", "Tetangga", "Reseller", "Karyawan")

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun CheckoutScreen(
    viewModel: KasirViewModel,
    onBack: () -> Unit,
    onOrderCompleted: () -> Unit
) {
    BackHandler(onBack = onBack)

    val cart by viewModel.cart.collectAsStateWithLifecycle()
    val transactions by viewModel.transactions.collectAsStateWithLifecycle()
    val customers by viewModel.customers.collectAsStateWithLifecycle()
    val storeSettings by viewModel.storeSettings.collectAsStateWithLifecycle()
    val promoVouchers by viewModel.promoVouchers.collectAsStateWithLifecycle()
    val loyaltyConfig by viewModel.loyaltyConfig.collectAsStateWithLifecycle()
    val coinState by viewModel.coinUiState.collectAsStateWithLifecycle()
    val isCadanganDepleted = com.example.domain.model.CoinRuleHelper.isCadanganDepleted(coinState.statusSnapshot?.client)
    val isDeviceLocked = coinState.isDeviceLocked
    val isCheckoutBlocked = isCadanganDepleted || isDeviceLocked

    var selectedMode by remember { mutableStateOf(PaymentOrderMode.BAYAR_LANGSUNG) }
    var paymentMethod by remember { mutableStateOf("Tunai") }
    var paidAmountText by remember { mutableStateOf("") }
    var customerName by remember { mutableStateOf("") }
    var customerPhone by remember { mutableStateOf("") }
    var customerNote by remember { mutableStateOf("") }
    var saveNewCustomer by remember { mutableStateOf(false) }
    var customerDropdownExpanded by remember { mutableStateOf(false) }
    var autoPrintReceipt by remember { mutableStateOf(false) }
    var selectedMergeIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var completedReceipt by remember { mutableStateOf<TransactionRecord?>(null) }
    var showCustomerAndPromo by remember { mutableStateOf(false) }
    var orderDpText by remember { mutableStateOf("") }
    var showFullDpConfirmDialog by remember { mutableStateOf(false) }

    // Promo Voucher, Member Loyalty & Store Credit state
    var voucherInput by remember { mutableStateOf("") }
    var appliedVoucherCode by remember { mutableStateOf("") }
    var voucherFeedback by remember { mutableStateOf("") }
    var useMemberTierDiscount by remember { mutableStateOf(true) }
    var pointsToRedeemText by remember { mutableStateOf("") }
    var useCreditBalance by remember { mutableStateOf(false) }

    // Harga Khusus state (misal Keluarga / Sahabat)
    var specialPriceLabel by remember { mutableStateOf("Keluarga") }
    var specialSettlementStatus by remember { mutableStateOf("Selesai") } // "Selesai", "Hutang", "Pending"
    var customUnitPricesText by remember { mutableStateOf<Map<String, String>>(emptyMap()) }

    LaunchedEffect(cart) {
        val currentMap = customUnitPricesText.toMutableMap()
        val idsInCart = cart.map { it.productId }.toSet()
        currentMap.keys.retainAll(idsInCart)
        cart.forEach { ci ->
            if (!currentMap.containsKey(ci.productId)) {
                currentMap[ci.productId] = ci.hargaJual.toString()
            }
        }
        customUnitPricesText = currentMap
    }

    val matchingCustomers = remember(customers, customerName) {
        val q = customerName.trim()
        if (q.isEmpty()) customers.take(8)
        else customers.filter {
            it.nama.contains(q, ignoreCase = true) || it.noTelepon.contains(q, ignoreCase = true)
        }.take(8)
    }

    val existingMatchedCustomer = remember(customers, customerName, customerPhone) {
        val cleanName = customerName.trim()
        val cleanPhone = customerPhone.trim()
        customers.firstOrNull { c ->
            (cleanPhone.isNotEmpty() && c.noTelepon.equals(cleanPhone, ignoreCase = true)) ||
                (cleanName.isNotEmpty() && c.nama.equals(cleanName, ignoreCase = true))
        }
    }

    LaunchedEffect(existingMatchedCustomer?.id) {
        pointsToRedeemText = ""
        useCreditBalance = false
    }

    val mergeableOrders = remember(transactions) {
        transactions.filter {
            it.status.equals("Pending", true) || it.status.equals("Hutang", true)
        }
    }

    val specialPriceCartItems = remember(cart, customUnitPricesText, specialPriceLabel) {
        val cleanLabel = specialPriceLabel.trim().ifBlank { "Khusus" }
        cart.map { item ->
            val customUnit = customUnitPricesText[item.productId]?.toLongOrNull()?.coerceAtLeast(0L) ?: item.hargaJual
            item.copy(
                hargaJual = customUnit,
                hargaAsli = item.hargaAsli,
                diskonPerUnit = 0L,
                catatanKhusus = if (customUnit != item.hargaJual) "Harga Khusus ($cleanLabel)" else item.catatanKhusus
            )
        }
    }

    val cartTotal = remember(cart) { cart.sumOf { it.subtotal } }
    val cartDiscountTotal = remember(cart) { cart.sumOf { it.diskonSubtotal } }
    val specialCartTotal = remember(specialPriceCartItems) { specialPriceCartItems.sumOf { it.subtotal } }
    val mergeItemsTotal = remember(mergeableOrders, selectedMergeIds, cartTotal) {
        cartTotal + mergeableOrders.filter { it.idTransaksi in selectedMergeIds }.sumOf { order ->
            order.parseItems().sumOf { it.subtotal }.takeIf { it > 0L } ?: order.totalHarga
        }
    }
    val rawOrderSubtotal = when (selectedMode) {
        PaymentOrderMode.GABUNGKAN_PESANAN -> mergeItemsTotal
        PaymentOrderMode.HARGA_KHUSUS -> specialCartTotal
        else -> cartTotal
    }

    val todayIso = remember { Formatters.todayDate() }
    val memberTier = remember(existingMatchedCustomer, loyaltyConfig) {
        existingMatchedCustomer?.let {
            LoyaltyCalculator.resolveMemberTier(it.totalBelanja, it.tierOverride, loyaltyConfig)
        } ?: MemberTier.REGULER
    }
    val memberTierDiscount = remember(rawOrderSubtotal, selectedMode, loyaltyConfig, existingMatchedCustomer, memberTier, useMemberTierDiscount) {
        if (selectedMode != PaymentOrderMode.HARGA_KHUSUS &&
            selectedMode != PaymentOrderMode.GABUNGKAN_PESANAN &&
            loyaltyConfig.enabled &&
            existingMatchedCustomer != null &&
            useMemberTierDiscount
        ) {
            LoyaltyCalculator.computeMemberTierDiscount(rawOrderSubtotal, memberTier, loyaltyConfig)
        } else 0L
    }
    val afterTier = (rawOrderSubtotal - memberTierDiscount).coerceAtLeast(0L)

    val appliedVoucherObj = remember(promoVouchers, appliedVoucherCode) {
        val code = appliedVoucherCode.trim().uppercase()
        if (code.isBlank()) null else promoVouchers.firstOrNull { it.normalizedCode == code }
    }
    val appliedVoucherValidation = remember(appliedVoucherObj, afterTier, memberTier, todayIso, selectedMode) {
        if (appliedVoucherObj == null ||
            selectedMode == PaymentOrderMode.HARGA_KHUSUS ||
            selectedMode == PaymentOrderMode.GABUNGKAN_PESANAN
        ) {
            VoucherValidationResult(false, 0L, "")
        } else {
            LoyaltyCalculator.validateAndComputeVoucher(
                voucher = appliedVoucherObj,
                subtotal = afterTier,
                customerTier = memberTier,
                todayIso = todayIso
            )
        }
    }
    val voucherDiscount = if (appliedVoucherValidation.valid) appliedVoucherValidation.discountAmount else 0L
    val afterVoucher = (afterTier - voucherDiscount).coerceAtLeast(0L)

    val requestedPoints = pointsToRedeemText.toIntOrNull() ?: 0
    val (actualPointsRedeemed, pointsDiscount) = remember(requestedPoints, existingMatchedCustomer, afterVoucher, loyaltyConfig, selectedMode) {
        if (existingMatchedCustomer != null &&
            requestedPoints > 0 &&
            selectedMode != PaymentOrderMode.HARGA_KHUSUS &&
            selectedMode != PaymentOrderMode.GABUNGKAN_PESANAN
        ) {
            LoyaltyCalculator.computePointRedemption(
                requestedPoints = requestedPoints,
                availablePoints = existingMatchedCustomer.loyaltyPoints,
                maxDiscountableRp = afterVoucher,
                config = loyaltyConfig
            )
        } else 0 to 0L
    }
    val netSubtotalAfterPromos = (afterVoucher - pointsDiscount).coerceAtLeast(0L)
    val orderAdjustments = remember(netSubtotalAfterPromos, storeSettings) {
        storeSettings.computeOrderAdjustments(netSubtotalAfterPromos)
    }
    val canSettleDirectly = selectedMode == PaymentOrderMode.BAYAR_LANGSUNG ||
        (selectedMode == PaymentOrderMode.HARGA_KHUSUS && specialSettlementStatus.equals("Selesai", ignoreCase = true))
    val creditUsed = remember(useCreditBalance, existingMatchedCustomer, orderAdjustments.grandTotal, canSettleDirectly) {
        if (useCreditBalance && existingMatchedCustomer != null && existingMatchedCustomer.creditBalance > 0L && canSettleDirectly) {
            minOf(existingMatchedCustomer.creditBalance, orderAdjustments.grandTotal)
        } else 0L
    }
    val effectiveTotal = (orderAdjustments.grandTotal - creditUsed).coerceAtLeast(0L)
    val estimatedEarnedPoints = remember(loyaltyConfig, canSettleDirectly, existingMatchedCustomer, saveNewCustomer, customerName, customerPhone, effectiveTotal, memberTier) {
        if (loyaltyConfig.enabled && canSettleDirectly &&
            (existingMatchedCustomer != null || (saveNewCustomer && (customerName.isNotBlank() || customerPhone.isNotBlank())))
        ) {
            LoyaltyCalculator.computeEarnedPoints(effectiveTotal, memberTier, loyaltyConfig)
        } else 0
    }
    val paidAmount = paidAmountText.toLongOrNull() ?: 0L
    val changeAmount = if (paymentMethod == "Non-Tunai") 0L else (paidAmount - effectiveTotal).coerceAtLeast(0L)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SlateBackground)
    ) {
        // Top Order Mode Selector
        Surface(color = PureWhite, shadowElevation = 2.dp) {
            Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
                Text("Metode Pemesanan", style = MaterialTheme.typography.titleSmall, color = SlateTextSecondary)
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(PaymentOrderMode.entries) { mode ->
                        FilterChip(
                            selected = selectedMode == mode,
                            onClick = { selectedMode = mode },
                            label = { Text(mode.label) },
                            modifier = Modifier.testTag("checkout_mode_${mode.name.lowercase()}"),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PrimaryBlue,
                                selectedLabelColor = PureWhite
                            )
                        )
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text("Rincian Item Pesanan", style = MaterialTheme.typography.titleMedium)
            }

            if (cart.isEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = PureWhite),
                        border = BorderStroke(1.dp, SlateBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Keranjang kosong. Tambahkan item atau pilih pesanan untuk digabungkan.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SlateTextMuted,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(cart, key = { it.productId }) { item ->
                    val displayUnitPrice = if (selectedMode == PaymentOrderMode.HARGA_KHUSUS) {
                        customUnitPricesText[item.productId]?.toLongOrNull() ?: item.hargaJual
                    } else {
                        item.hargaJual
                    }
                    val displaySubtotal = displayUnitPrice * item.qty
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = PureWhite),
                        border = BorderStroke(1.dp, SlateBorder)
                    ) {
                        Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.namaProduk, style = MaterialTheme.typography.titleSmall)
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        if (selectedMode != PaymentOrderMode.HARGA_KHUSUS && item.diskonPerUnit > 0L) {
                                            Text(
                                                text = Formatters.rupiah(item.hargaAsli),
                                                style = MaterialTheme.typography.labelSmall,
                                                textDecoration = TextDecoration.LineThrough,
                                                color = SlateTextMuted
                                            )
                                        }
                                        Text(
                                            text = "${Formatters.rupiah(displayUnitPrice)} / ${item.satuan}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (item.diskonPerUnit > 0L) SuccessGreen else SlateTextSecondary
                                        )
                                    }
                                    if (selectedMode != PaymentOrderMode.HARGA_KHUSUS && item.diskonPerUnit > 0L) {
                                        Text(
                                            text = "Diskon -${Formatters.rupiah(item.diskonPerUnit)}/unit (Hemat ${Formatters.rupiah(item.diskonSubtotal)})",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = SuccessGreen,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                    Text(
                                        text = Formatters.rupiah(displaySubtotal),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = PrimaryBlue
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(onClick = { viewModel.decrementCartItem(item.productId) }) {
                                        Icon(Icons.Default.Remove, contentDescription = "Kurangi")
                                    }
                                    Text("${item.qty}", fontWeight = FontWeight.Bold)
                                    IconButton(onClick = { viewModel.incrementCartItem(item.productId) }) {
                                        Icon(Icons.Default.Add, contentDescription = "Tambah", tint = PrimaryBlue)
                                    }
                                    IconButton(onClick = { viewModel.removeCartItem(item.productId) }) {
                                        Icon(Icons.Default.DeleteOutline, contentDescription = "Hapus", tint = DangerRed)
                                    }
                                }
                            }

                            if (selectedMode == PaymentOrderMode.HARGA_KHUSUS) {
                                Spacer(Modifier.height(8.dp))
                                OutlinedTextField(
                                    value = customUnitPricesText[item.productId] ?: item.hargaJual.toString(),
                                    onValueChange = { raw ->
                                        val clean = raw.filter { it.isDigit() }
                                        customUnitPricesText = customUnitPricesText.toMutableMap().apply {
                                            put(item.productId, clean)
                                        }
                                    },
                                    label = { Text("Harga Khusus per ${item.satuan} (Normal: ${Formatters.rupiah(item.hargaAsli)})") },
                                    prefix = { Text("Rp ") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("checkout_special_price_${item.productId}"),
                                    shape = RoundedCornerShape(10.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Collapsible Toggle for Data Pelanggan & Member Voucher (default hidden)
            item {
                OutlinedButton(
                    onClick = { showCustomerAndPromo = !showCustomerAndPromo },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, if (showCustomerAndPromo) PrimaryBlue else SlateBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("checkout_toggle_customer_promo_button")
                ) {
                    Icon(Icons.Default.Person, contentDescription = null, tint = PrimaryBlue, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (showCustomerAndPromo) {
                            "Sembunyikan Data Pelanggan & Member/Voucher"
                        } else {
                            "Tampilkan Data Pelanggan & Member/Voucher"
                        },
                        color = PrimaryBlue,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = if (showCustomerAndPromo) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = null,
                        tint = PrimaryBlue
                    )
                }
            }

            if (showCustomerAndPromo) {
            // Customer AutoComplete Section
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                    border = BorderStroke(1.dp, SlateBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Person, contentDescription = null, tint = PrimaryBlue, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Data Pelanggan", style = MaterialTheme.typography.titleSmall, color = SlateTextPrimary)
                            }
                            if (existingMatchedCustomer != null) {
                                Surface(
                                    color = SuccessGreenContainer,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = SuccessGreen, modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = "Pelanggan Terdaftar",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = SuccessGreen
                                        )
                                    }
                                }
                            }
                        }

                        ExposedDropdownMenuBox(
                            expanded = customerDropdownExpanded && matchingCustomers.isNotEmpty(),
                            onExpandedChange = { customerDropdownExpanded = it }
                        ) {
                            OutlinedTextField(
                                value = customerName,
                                onValueChange = {
                                    customerName = it
                                    customerDropdownExpanded = true
                                },
                                label = {
                                    Text(
                                        when (selectedMode) {
                                            PaymentOrderMode.HUTANG -> "Nama Pelanggan (Penghutang)"
                                            PaymentOrderMode.BUAT_PESANAN -> "Nama Pelanggan / Nomor Meja"
                                            PaymentOrderMode.GABUNGKAN_PESANAN -> "Nama Pelanggan / Pesanan Gabungan"
                                            PaymentOrderMode.HARGA_KHUSUS -> "Nama Keluarga / Sahabat"
                                            PaymentOrderMode.BAYAR_LANGSUNG -> "Nama Pelanggan (Opsional / Ketik untuk cari)"
                                        }
                                    )
                                },
                                trailingIcon = {
                                    if (customers.isNotEmpty()) {
                                        ExposedDropdownMenuDefaults.TrailingIcon(
                                            expanded = customerDropdownExpanded && matchingCustomers.isNotEmpty()
                                        )
                                    }
                                },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .menuAnchor(MenuAnchorType.PrimaryEditable, enabled = true)
                                    .testTag("checkout_customer_input"),
                                shape = RoundedCornerShape(12.dp)
                            )

                            ExposedDropdownMenu(
                                expanded = customerDropdownExpanded && matchingCustomers.isNotEmpty(),
                                onDismissRequest = { customerDropdownExpanded = false }
                            ) {
                                matchingCustomers.forEach { cust ->
                                    DropdownMenuItem(
                                        text = {
                                            Column {
                                                Text(cust.nama, fontWeight = FontWeight.SemiBold)
                                                val sub = buildString {
                                                    if (cust.noTelepon.isNotBlank()) append(cust.noTelepon)
                                                    if (cust.totalTransaksi > 0) {
                                                        if (isNotEmpty()) append(" • ")
                                                        append("${cust.totalTransaksi} trx")
                                                    }
                                                }
                                                if (sub.isNotBlank()) {
                                                    Text(sub, style = MaterialTheme.typography.bodySmall, color = SlateTextSecondary)
                                                }
                                            }
                                        },
                                        onClick = {
                                            customerName = cust.nama
                                            if (cust.noTelepon.isNotBlank()) {
                                                customerPhone = cust.noTelepon
                                            }
                                            customerDropdownExpanded = false
                                        }
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = customerPhone,
                            onValueChange = { customerPhone = it.filter { ch -> ch.isDigit() || ch == '+' } },
                            label = { Text("No. WhatsApp Pelanggan (Opsional untuk kirim struk)") },
                            placeholder = { Text("081234567890") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("checkout_wa_phone_input"),
                            shape = RoundedCornerShape(12.dp)
                        )

                        OutlinedTextField(
                            value = customerNote,
                            onValueChange = { customerNote = it },
                            label = { Text("Keterangan Pelanggan / Pesanan (Opsional)") },
                            placeholder = { Text("Misal: Meja 5 / Tanpa sambal / Antar jam 12") },
                            maxLines = 2,
                            modifier = Modifier.fillMaxWidth().testTag("checkout_customer_note_input"),
                            shape = RoundedCornerShape(12.dp)
                        )

                        if (existingMatchedCustomer != null) {
                            Surface(
                                color = PrimaryBlueContainer.copy(alpha = 0.45f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                FlowRow(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Surface(color = PrimaryBlue, shape = RoundedCornerShape(6.dp)) {
                                        Text(
                                            text = "Member ${memberTier.label}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = PureWhite,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                    Surface(color = WarningAmberContainer, shape = RoundedCornerShape(6.dp)) {
                                        Text(
                                            text = "${existingMatchedCustomer.loyaltyPoints} Poin",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = WarningAmber,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                    if (existingMatchedCustomer.creditBalance > 0L) {
                                        Surface(color = SuccessGreenContainer, shape = RoundedCornerShape(6.dp)) {
                                            Text(
                                                text = "Saldo ${Formatters.rupiah(existingMatchedCustomer.creditBalance)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = SuccessGreen,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (existingMatchedCustomer == null && (customerName.isNotBlank() || customerPhone.isNotBlank())) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Simpan Pelanggan Baru?",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    color = SlateTextSecondary
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilterChip(
                                        selected = saveNewCustomer,
                                        onClick = { saveNewCustomer = true },
                                        label = { Text("Ya") },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = SuccessGreenContainer,
                                            selectedLabelColor = SuccessGreen
                                        ),
                                        modifier = Modifier.testTag("checkout_save_customer_yes")
                                    )
                                    FilterChip(
                                        selected = !saveNewCustomer,
                                        onClick = { saveNewCustomer = false },
                                        label = { Text("Tidak") },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = PrimaryBlueContainer,
                                            selectedLabelColor = PrimaryBlue
                                        ),
                                        modifier = Modifier.testTag("checkout_save_customer_no")
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Member Loyalty, Voucher Promo & Saldo Kredit
            if (selectedMode != PaymentOrderMode.GABUNGKAN_PESANAN && cart.isNotEmpty()) {
                item {
                    val activeVouchers = remember(promoVouchers, todayIso) {
                        promoVouchers.filter { v ->
                            v.active && !v.isExhausted() &&
                                (v.expiryDate.isBlank() || v.expiryDate.take(10) >= todayIso.take(10))
                        }
                    }
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = PureWhite),
                        border = BorderStroke(1.dp, SlateBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.LocalOffer, contentDescription = null, tint = PrimaryBlue, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Member, Voucher & Poin Loyalty", style = MaterialTheme.typography.titleSmall)
                            }

                            if (selectedMode != PaymentOrderMode.HARGA_KHUSUS) {
                                val tierPct = LoyaltyCalculator.discountPercentForTier(memberTier, loyaltyConfig)
                                if (existingMatchedCustomer != null && loyaltyConfig.enabled && tierPct > 0) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                "Diskon Member ${memberTier.label} ($tierPct%)",
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Text(
                                                "Otomatis hemat ${Formatters.rupiah(LoyaltyCalculator.computeMemberTierDiscount(rawOrderSubtotal, memberTier, loyaltyConfig))}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = SuccessGreen
                                            )
                                        }
                                        Switch(
                                            checked = useMemberTierDiscount,
                                            onCheckedChange = { useMemberTierDiscount = it },
                                            modifier = Modifier.testTag("checkout_member_discount_switch")
                                        )
                                    }
                                    HorizontalDivider(color = SlateBorder)
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedTextField(
                                        value = voucherInput,
                                        onValueChange = {
                                            voucherInput = it.uppercase()
                                            voucherFeedback = ""
                                        },
                                        label = { Text("Kode Promo / Voucher") },
                                        placeholder = { Text("Misal: HEMAT10") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f).testTag("checkout_voucher_input"),
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                    if (appliedVoucherCode.isNotBlank() && appliedVoucherCode == voucherInput.trim().uppercase()) {
                                        OutlinedButton(
                                            onClick = {
                                                appliedVoucherCode = ""
                                                voucherInput = ""
                                                voucherFeedback = ""
                                            },
                                            modifier = Modifier.height(52.dp).testTag("checkout_voucher_clear_button"),
                                            shape = RoundedCornerShape(12.dp)
                                        ) { Text("Hapus") }
                                    } else {
                                        Button(
                                            onClick = {
                                                val code = voucherInput.trim().uppercase()
                                                val found = promoVouchers.firstOrNull { it.normalizedCode == code }
                                                if (found == null) {
                                                    voucherFeedback = "Kode '$code' tidak ditemukan."
                                                } else {
                                                    val res = LoyaltyCalculator.validateAndComputeVoucher(found, afterTier, memberTier, todayIso)
                                                    if (res.valid) {
                                                        appliedVoucherCode = found.normalizedCode
                                                        voucherInput = found.normalizedCode
                                                        voucherFeedback = "Voucher aktif: hemat ${Formatters.rupiah(res.discountAmount)}"
                                                    } else {
                                                        voucherFeedback = res.errorMessage
                                                    }
                                                }
                                            },
                                            enabled = voucherInput.isNotBlank(),
                                            modifier = Modifier.height(52.dp).testTag("checkout_voucher_apply_button"),
                                            shape = RoundedCornerShape(12.dp)
                                        ) { Text("Pakai") }
                                    }
                                }

                                if (activeVouchers.isNotEmpty()) {
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        items(activeVouchers, key = { it.id }) { v ->
                                            val isSelected = appliedVoucherCode == v.normalizedCode
                                            val benefitLabel = if (v.discountType == PromoVoucher.TYPE_NOMINAL) {
                                                Formatters.rupiah(v.discountValue)
                                            } else "${v.discountValue}%"
                                            FilterChip(
                                                selected = isSelected,
                                                onClick = {
                                                    if (isSelected) {
                                                        appliedVoucherCode = ""
                                                        voucherInput = ""
                                                        voucherFeedback = ""
                                                    } else {
                                                        voucherInput = v.normalizedCode
                                                        val res = LoyaltyCalculator.validateAndComputeVoucher(v, afterTier, memberTier, todayIso)
                                                        if (res.valid) {
                                                            appliedVoucherCode = v.normalizedCode
                                                            voucherFeedback = "Voucher aktif: hemat ${Formatters.rupiah(res.discountAmount)}"
                                                        } else {
                                                            voucherFeedback = res.errorMessage
                                                        }
                                                    }
                                                },
                                                label = { Text("${v.normalizedCode} ($benefitLabel)") },
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = SuccessGreenContainer,
                                                    selectedLabelColor = SuccessGreen
                                                )
                                            )
                                        }
                                    }
                                }

                                val displayedFeedback = when {
                                    appliedVoucherCode.isNotBlank() && !appliedVoucherValidation.valid && appliedVoucherValidation.errorMessage.isNotBlank() ->
                                        appliedVoucherValidation.errorMessage
                                    voucherFeedback.isNotBlank() -> voucherFeedback
                                    else -> ""
                                }
                                if (displayedFeedback.isNotBlank()) {
                                    Text(
                                        text = displayedFeedback,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (appliedVoucherValidation.valid) SuccessGreen else DangerRed
                                    )
                                }

                                if (existingMatchedCustomer != null && loyaltyConfig.enabled && existingMatchedCustomer.loyaltyPoints > 0) {
                                    HorizontalDivider(color = SlateBorder)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        OutlinedTextField(
                                            value = pointsToRedeemText,
                                            onValueChange = { pointsToRedeemText = it.filter { ch -> ch.isDigit() } },
                                            label = { Text("Tukar Poin (Tersedia: ${existingMatchedCustomer.loyaltyPoints})") },
                                            supportingText = {
                                                Text("1 poin = ${Formatters.rupiah(loyaltyConfig.redeemValuePerPointRp)}")
                                            },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            singleLine = true,
                                            modifier = Modifier.weight(1f).testTag("checkout_redeem_points_input"),
                                            shape = RoundedCornerShape(12.dp)
                                        )
                                        OutlinedButton(
                                            onClick = {
                                                val (maxPts, _) = LoyaltyCalculator.computePointRedemption(
                                                    requestedPoints = existingMatchedCustomer.loyaltyPoints,
                                                    availablePoints = existingMatchedCustomer.loyaltyPoints,
                                                    maxDiscountableRp = afterVoucher,
                                                    config = loyaltyConfig
                                                )
                                                pointsToRedeemText = if (maxPts > 0) maxPts.toString() else ""
                                            },
                                            modifier = Modifier.height(48.dp).testTag("checkout_redeem_max_points_button"),
                                            shape = RoundedCornerShape(12.dp)
                                        ) { Text("Maks") }
                                    }
                                }
                            }

                            if (existingMatchedCustomer != null && existingMatchedCustomer.creditBalance > 0L && canSettleDirectly) {
                                HorizontalDivider(color = SlateBorder)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            "Gunakan Saldo Kredit Pelanggan",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            "Tersedia ${Formatters.rupiah(existingMatchedCustomer.creditBalance)} (dari retur sebelumnya)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = PrimaryBlue
                                        )
                                    }
                                    Switch(
                                        checked = useCreditBalance,
                                        onCheckedChange = { useCreditBalance = it },
                                        modifier = Modifier.testTag("checkout_use_credit_switch")
                                    )
                                }
                            }
                        }
                    }
                }
            }
            } // end if (showCustomerAndPromo)

            // Dynamic section based on selected PaymentOrderMode
            item {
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
                        if (selectedMode != PaymentOrderMode.HARGA_KHUSUS && cartDiscountTotal > 0L) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Total Hemat Diskon Produk", style = MaterialTheme.typography.bodySmall, color = SuccessGreen)
                                Text(
                                    text = "-${Formatters.rupiah(cartDiscountTotal)}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = SuccessGreen
                                )
                            }
                        }
                        if (memberTierDiscount > 0L) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Diskon Member ${memberTier.label}", style = MaterialTheme.typography.bodySmall, color = SuccessGreen)
                                Text("-${Formatters.rupiah(memberTierDiscount)}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = SuccessGreen)
                            }
                        }
                        if (voucherDiscount > 0L) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Voucher ($appliedVoucherCode)", style = MaterialTheme.typography.bodySmall, color = SuccessGreen)
                                Text("-${Formatters.rupiah(voucherDiscount)}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = SuccessGreen)
                            }
                        }
                        if (pointsDiscount > 0L) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Tukar $actualPointsRedeemed Poin", style = MaterialTheme.typography.bodySmall, color = SuccessGreen)
                                Text("-${Formatters.rupiah(pointsDiscount)}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = SuccessGreen)
                            }
                        }
                        if (orderAdjustments.serviceFee > 0L || orderAdjustments.taxAmount > 0L) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Subtotal Item", style = MaterialTheme.typography.bodySmall, color = SlateTextSecondary)
                                Text(
                                    text = Formatters.rupiah(orderAdjustments.netSubtotal),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = SlateTextPrimary
                                )
                            }
                            if (orderAdjustments.serviceFee > 0L) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(orderAdjustments.serviceLabel, style = MaterialTheme.typography.bodySmall, color = SlateTextSecondary)
                                    Text(
                                        text = "+${Formatters.rupiah(orderAdjustments.serviceFee)}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = SlateTextPrimary
                                    )
                                }
                            }
                            if (orderAdjustments.taxAmount > 0L) {
                                val pctLabel = if (orderAdjustments.taxPercent % 1.0 == 0.0) {
                                    "${orderAdjustments.taxPercent.toInt()}%"
                                } else {
                                    "${orderAdjustments.taxPercent}%"
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("${orderAdjustments.taxLabel} ($pctLabel)", style = MaterialTheme.typography.bodySmall, color = SlateTextSecondary)
                                    Text(
                                        text = "+${Formatters.rupiah(orderAdjustments.taxAmount)}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = SlateTextPrimary
                                    )
                                }
                            }
                        }
                        if (creditUsed > 0L) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Potong Saldo Kredit", style = MaterialTheme.typography.bodySmall, color = PrimaryBlue)
                                Text("-${Formatters.rupiah(creditUsed)}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = PrimaryBlue)
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Total Tagihan Akhir", style = MaterialTheme.typography.titleMedium)
                                if (estimatedEarnedPoints > 0) {
                                    Text(
                                        text = "Estimasi dapat +$estimatedEarnedPoints Poin Loyalty",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SuccessGreen,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                            Text(
                                text = Formatters.rupiah(effectiveTotal),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = PrimaryBlue
                            )
                        }
                        HorizontalDivider(color = SlateBorder)

                        when (selectedMode) {
                            PaymentOrderMode.BAYAR_LANGSUNG -> {
                                DirectPaymentSection(
                                    effectiveTotal = effectiveTotal,
                                    paymentMethod = paymentMethod,
                                    paidAmountText = paidAmountText,
                                    changeAmount = changeAmount,
                                    autoPrintReceipt = autoPrintReceipt,
                                    onSelectPaymentMethod = { method ->
                                        paymentMethod = method
                                        if (method == "Non-Tunai") {
                                            paidAmountText = effectiveTotal.toString()
                                        }
                                    },
                                    onPaidAmountChange = { paidAmountText = it },
                                    onAutoPrintChange = { autoPrintReceipt = it }
                                )
                            }

                            PaymentOrderMode.HARGA_KHUSUS -> {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.LocalOffer, contentDescription = null, tint = PrimaryBlue, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Kategori Harga Khusus", style = MaterialTheme.typography.titleSmall)
                                    }
                                    TextButton(
                                        onClick = {
                                            customUnitPricesText = cart.associate { it.productId to it.hargaJual.toString() }
                                        }
                                    ) {
                                        Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Reset Harga")
                                    }
                                }

                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    SPECIAL_TIER_PRESETS.forEach { preset ->
                                        FilterChip(
                                            selected = specialPriceLabel.equals(preset, ignoreCase = true),
                                            onClick = { specialPriceLabel = preset },
                                            label = { Text(preset) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = PrimaryBlueContainer,
                                                selectedLabelColor = PrimaryBlue
                                            )
                                        )
                                    }
                                }

                                OutlinedTextField(
                                    value = specialPriceLabel,
                                    onValueChange = { specialPriceLabel = it },
                                    label = { Text("Label Harga Khusus (misal: Keluarga / Sahabat)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("checkout_special_label_input"),
                                    shape = RoundedCornerShape(12.dp)
                                )

                                Text(
                                    text = "Anda dapat mengubah harga jual tiap barang di daftar item di atas, lalu pilih status penyelesaian transaksi:",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SlateTextSecondary
                                )

                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    listOf(
                                        "Selesai" to "Bayar Langsung",
                                        "Pending" to "Buat Pesanan",
                                        "Hutang" to "Hutang"
                                    ).forEach { (statusVal, labelText) ->
                                        FilterChip(
                                            selected = specialSettlementStatus == statusVal,
                                            onClick = { specialSettlementStatus = statusVal },
                                            label = { Text(labelText) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = PrimaryBlueContainer,
                                                selectedLabelColor = PrimaryBlue
                                            )
                                        )
                                    }
                                }

                                if (specialSettlementStatus == "Selesai") {
                                    DirectPaymentSection(
                                        effectiveTotal = effectiveTotal,
                                        paymentMethod = paymentMethod,
                                        paidAmountText = paidAmountText,
                                        changeAmount = changeAmount,
                                        autoPrintReceipt = autoPrintReceipt,
                                        onSelectPaymentMethod = { method ->
                                            paymentMethod = method
                                            if (method == "Non-Tunai") {
                                                paidAmountText = effectiveTotal.toString()
                                            }
                                        },
                                        onPaidAmountChange = { paidAmountText = it },
                                        onAutoPrintChange = { autoPrintReceipt = it }
                                    )
                                }
                            }

                            PaymentOrderMode.HUTANG -> {
                                Text(
                                    text = "Transaksi akan dicatat dengan status Hutang dan terhubung ke saldo pelanggan.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SlateTextSecondary
                                )
                            }

                            PaymentOrderMode.BUAT_PESANAN -> {
                                val dpVal = orderDpText.toLongOrNull() ?: 0L
                                val remainingDue = (effectiveTotal - dpVal).coerceAtLeast(0L)
                                Text(
                                    text = "Pesanan akan disimpan ke Daftar Pesanan (Open Bill). Anda dapat memasukkan Uang Muka (DP) opsional di bawah ini:",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SlateTextSecondary
                                )
                                Text("Metode Bayar DP", style = MaterialTheme.typography.titleSmall)
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    listOf("Tunai", "Non-Tunai").forEach { methodKey ->
                                        FilterChip(
                                            selected = paymentMethod == methodKey,
                                            onClick = { paymentMethod = methodKey },
                                            label = { Text(methodKey) },
                                            modifier = Modifier.testTag(
                                                "checkout_dp_payment_${methodKey.lowercase().replace("-", "_")}"
                                            ),
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = PrimaryBlueContainer,
                                                selectedLabelColor = PrimaryBlue
                                            )
                                        )
                                    }
                                }
                                OutlinedTextField(
                                    value = orderDpText,
                                    onValueChange = { orderDpText = it.filter { ch -> ch.isDigit() } },
                                    label = { Text("Nominal Uang Muka / DP (Rp, Opsional)") },
                                    prefix = { Text("Rp ") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("checkout_dp_input"),
                                    shape = RoundedCornerShape(12.dp)
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { orderDpText = "" },
                                        modifier = Modifier.testTag("checkout_dp_zero_button")
                                    ) {
                                        Text("0 / Tanpa DP")
                                    }
                                    QUICK_CASH_NOMINALS.forEach { nominal ->
                                        OutlinedButton(
                                            onClick = { orderDpText = addQuickCashNominal(orderDpText, nominal) },
                                            modifier = Modifier.testTag("checkout_dp_nominal_$nominal")
                                        ) {
                                            Text("+${Formatters.rupiah(nominal)}")
                                        }
                                    }
                                }
                                Surface(
                                    color = if (dpVal >= effectiveTotal && effectiveTotal > 0L) SuccessGreenContainer else PrimaryBlueContainer.copy(alpha = 0.45f),
                                    border = BorderStroke(1.dp, if (dpVal >= effectiveTotal && effectiveTotal > 0L) SuccessGreen else PrimaryBlue.copy(alpha = 0.4f)),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth().testTag("checkout_dp_summary_card")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("Total Tagihan", style = MaterialTheme.typography.bodySmall, color = SlateTextSecondary)
                                            Text(Formatters.rupiah(effectiveTotal), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                        }
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("Uang Muka (DP)", style = MaterialTheme.typography.bodySmall, color = SlateTextSecondary)
                                            Text(Formatters.rupiah(dpVal), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = PrimaryBlue)
                                        }
                                        HorizontalDivider(color = SlateBorder)
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("Sisa Tagihan", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            Text(
                                                Formatters.rupiah(remainingDue),
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = if (remainingDue == 0L) SuccessGreen else DangerRed
                                            )
                                        }
                                        if (dpVal >= effectiveTotal && effectiveTotal > 0L) {
                                            Text(
                                                text = "DP sudah mencukupi total tagihan. Saat disimpan, Anda dapat memilih langsung lunas.",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = SuccessGreen,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                }
                            }

                            PaymentOrderMode.GABUNGKAN_PESANAN -> {
                                Text(
                                    "Pilih pesanan Pending/Hutang untuk digabung:",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                if (mergeableOrders.isEmpty()) {
                                    Text(
                                        "Belum ada pesanan Pending atau Hutang yang tersedia.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SlateTextMuted
                                    )
                                } else {
                                    mergeableOrders.forEach { order ->
                                        val checked = order.idTransaksi in selectedMergeIds
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    selectedMergeIds = if (checked) {
                                                        selectedMergeIds - order.idTransaksi
                                                    } else {
                                                        selectedMergeIds + order.idTransaksi
                                                    }
                                                }
                                                .padding(vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Checkbox(
                                                checked = checked,
                                                onCheckedChange = {
                                                    selectedMergeIds = if (it) {
                                                        selectedMergeIds + order.idTransaksi
                                                    } else {
                                                        selectedMergeIds - order.idTransaksi
                                                    }
                                                }
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = order.parseCustomerName().ifBlank { order.idTransaksi },
                                                    style = MaterialTheme.typography.titleSmall
                                                )
                                                Text(
                                                    text = "${order.status} • ${order.waktu} • ${Formatters.rupiah(order.totalHarga)}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = SlateTextSecondary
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
        }

        // Bottom Action Row: Back + "Bayar Langsung" & "Buat Pesanan" Side-by-Side Horizontally
        Surface(
            color = PureWhite,
            shadowElevation = 8.dp,
            border = BorderStroke(1.dp, SlateBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            val submitCheckout: (PaymentOrderMode, String, Long, Boolean) -> Unit = { targetMode, settlementStatus, dpOverride, settleFullDp ->
                viewModel.checkoutOrder(
                    mode = targetMode,
                    paymentMethod = paymentMethod,
                    paidAmount = if (paymentMethod == "Non-Tunai" && paidAmount == 0L) effectiveTotal else paidAmount,
                    customerName = customerName,
                    customerPhone = customerPhone,
                    customerNote = customerNote,
                    saveNewCustomer = saveNewCustomer,
                    mergeOrderIds = selectedMergeIds,
                    splitPayments = emptyList(),
                    specialPriceLabel = if (targetMode == PaymentOrderMode.HARGA_KHUSUS) {
                        specialPriceLabel.trim().ifBlank { "Khusus" }
                    } else "",
                    customCartItems = if (targetMode == PaymentOrderMode.HARGA_KHUSUS) {
                        specialPriceCartItems
                    } else null,
                    specialSettlementStatus = if (targetMode == PaymentOrderMode.HARGA_KHUSUS) {
                        settlementStatus
                    } else "Selesai",
                    voucherCode = if (appliedVoucherValidation.valid) appliedVoucherCode else "",
                    useMemberTierDiscount = useMemberTierDiscount,
                    pointsToRedeem = actualPointsRedeemed,
                    useCreditBalance = useCreditBalance,
                    dpAmount = dpOverride,
                    autoSettleFullDp = settleFullDp
                ) { savedTrx ->
                    val isDirectPaid = targetMode == PaymentOrderMode.BAYAR_LANGSUNG ||
                        (targetMode == PaymentOrderMode.HARGA_KHUSUS && settlementStatus == "Selesai") ||
                        (targetMode == PaymentOrderMode.BUAT_PESANAN && settleFullDp)
                    if (autoPrintReceipt && isDirectPaid) {
                        viewModel.printTransactionReceipt(savedTrx)
                    }
                    completedReceipt = savedTrx
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (isDeviceLocked) {
                    Text(
                        text = com.example.domain.model.CoinRuleHelper.DEVICE_LOCKED_MESSAGE,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = DangerRed,
                        modifier = Modifier.testTag("checkout_device_locked_banner")
                    )
                } else if (isCadanganDepleted) {
                    Text(
                        text = "Koin Cadangan habis (0). Isi koin atau beli Paket Unlimited di Pusat Coin untuk transaksi.",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = DangerRed
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onBack,
                        modifier = Modifier
                            .weight(0.34f)
                            .height(52.dp)
                            .testTag("checkout_back_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Kembali", maxLines = 1)
                    }
                    Button(
                        onClick = {
                            if (selectedMode == PaymentOrderMode.BUAT_PESANAN) {
                                val dpVal = orderDpText.toLongOrNull() ?: 0L
                                if (dpVal >= effectiveTotal && effectiveTotal > 0L) {
                                    showFullDpConfirmDialog = true
                                } else {
                                    submitCheckout(PaymentOrderMode.BUAT_PESANAN, "Pending", dpVal, false)
                                }
                            } else {
                                val settlement = if (selectedMode == PaymentOrderMode.HARGA_KHUSUS) {
                                    specialSettlementStatus
                                } else {
                                    "Selesai"
                                }
                                submitCheckout(selectedMode, settlement, 0L, false)
                            }
                        },
                        enabled = !isCheckoutBlocked,
                        modifier = Modifier
                            .weight(0.66f)
                            .height(52.dp)
                            .testTag("checkout_continue_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)
                    ) {
                        Text(
                            text = when (selectedMode) {
                                PaymentOrderMode.BAYAR_LANGSUNG -> "Bayar Langsung"
                                PaymentOrderMode.BUAT_PESANAN -> "Buat Pesanan"
                                PaymentOrderMode.HUTANG -> "Catat Hutang"
                                PaymentOrderMode.GABUNGKAN_PESANAN -> "Gabung Pesanan"
                                PaymentOrderMode.HARGA_KHUSUS -> "Lanjutkan"
                            },
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }

    if (showFullDpConfirmDialog) {
        val dpVal = orderDpText.toLongOrNull() ?: 0L
        AlertDialog(
            onDismissRequest = { showFullDpConfirmDialog = false },
            title = { Text("Langsung Lunasi Pesanan?") },
            text = {
                Text(
                    "Nominal DP (${Formatters.rupiah(dpVal)}) sudah memenuhi atau melebihi total tagihan (${Formatters.rupiah(effectiveTotal)}). Apakah pesanan ini ingin langsung dilunasi sekarang?"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showFullDpConfirmDialog = false
                        val settlement = "Selesai"
                        viewModel.checkoutOrder(
                            mode = PaymentOrderMode.BUAT_PESANAN,
                            paymentMethod = paymentMethod,
                            paidAmount = dpVal,
                            customerName = customerName,
                            customerPhone = customerPhone,
                            customerNote = customerNote,
                            saveNewCustomer = saveNewCustomer,
                            mergeOrderIds = selectedMergeIds,
                            splitPayments = emptyList(),
                            specialPriceLabel = "",
                            customCartItems = null,
                            specialSettlementStatus = settlement,
                            voucherCode = if (appliedVoucherValidation.valid) appliedVoucherCode else "",
                            useMemberTierDiscount = useMemberTierDiscount,
                            pointsToRedeem = actualPointsRedeemed,
                            useCreditBalance = useCreditBalance,
                            dpAmount = dpVal,
                            autoSettleFullDp = true
                        ) { savedTrx ->
                            if (autoPrintReceipt) {
                                viewModel.printTransactionReceipt(savedTrx)
                            }
                            completedReceipt = savedTrx
                        }
                    },
                    modifier = Modifier.testTag("checkout_full_dp_settle_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen)
                ) { Text("Lunasi Sekarang") }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showFullDpConfirmDialog = false
                        viewModel.checkoutOrder(
                            mode = PaymentOrderMode.BUAT_PESANAN,
                            paymentMethod = paymentMethod,
                            paidAmount = paidAmount,
                            customerName = customerName,
                            customerPhone = customerPhone,
                            customerNote = customerNote,
                            saveNewCustomer = saveNewCustomer,
                            mergeOrderIds = selectedMergeIds,
                            splitPayments = emptyList(),
                            specialPriceLabel = "",
                            customCartItems = null,
                            specialSettlementStatus = "Pending",
                            voucherCode = if (appliedVoucherValidation.valid) appliedVoucherCode else "",
                            useMemberTierDiscount = useMemberTierDiscount,
                            pointsToRedeem = actualPointsRedeemed,
                            useCreditBalance = useCreditBalance,
                            dpAmount = dpVal,
                            autoSettleFullDp = false
                        ) { savedTrx ->
                            completedReceipt = savedTrx
                        }
                    },
                    modifier = Modifier.testTag("checkout_full_dp_pending_button")
                ) { Text("Simpan Pending") }
            }
        )
    }

    if (completedReceipt != null) {
        ReceiptPreviewDialog(
            transaction = completedReceipt!!,
            settings = storeSettings,
            onDismiss = {
                completedReceipt = null
                onOrderCompleted()
            },
            onPrintClick = {
                viewModel.printTransactionReceipt(completedReceipt!!)
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DirectPaymentSection(
    effectiveTotal: Long,
    paymentMethod: String,
    paidAmountText: String,
    changeAmount: Long,
    autoPrintReceipt: Boolean,
    onSelectPaymentMethod: (String) -> Unit,
    onPaidAmountChange: (String) -> Unit,
    onAutoPrintChange: (Boolean) -> Unit
) {
    Text("Pilih Metode Bayar", style = MaterialTheme.typography.titleSmall)
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        listOf("Tunai", "Non-Tunai").forEach { methodKey ->
            FilterChip(
                selected = paymentMethod == methodKey,
                onClick = { onSelectPaymentMethod(methodKey) },
                label = { Text(methodKey) },
                modifier = Modifier.testTag(
                    "checkout_payment_${methodKey.lowercase().replace("-", "_")}"
                ),
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = PrimaryBlueContainer,
                    selectedLabelColor = PrimaryBlue
                )
            )
        }
    }

    OutlinedTextField(
        value = paidAmountText,
        onValueChange = { onPaidAmountChange(it.filter { ch -> ch.isDigit() }) },
        label = { Text("Uang Diterima (Rp)") },
        prefix = { Text("Rp ") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("checkout_paid_input"),
        shape = RoundedCornerShape(12.dp)
    )

    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedButton(
            onClick = { onPaidAmountChange(effectiveTotal.toString()) },
            modifier = Modifier.testTag("checkout_uang_pas_button")
        ) {
            Text("Uang Pas")
        }
        QUICK_CASH_NOMINALS.forEach { nominal ->
            OutlinedButton(
                onClick = { onPaidAmountChange(addQuickCashNominal(paidAmountText, nominal)) },
                modifier = Modifier.testTag("checkout_nominal_$nominal")
            ) {
                Text("+${Formatters.rupiah(nominal)}")
            }
        }
    }

    val paidVal = paidAmountText.toLongOrNull() ?: 0L
    val isCashShort = paymentMethod == "Tunai" && paidVal > 0L && paidVal < effectiveTotal
    val isCashEnough = paymentMethod != "Tunai" || paidVal >= effectiveTotal
    val changeBg = when {
        isCashShort -> com.example.ui.theme.DangerRedContainer
        isCashEnough && (paidVal > 0L || paymentMethod != "Tunai") -> SuccessGreenContainer
        else -> SlateBackground
    }
    val changeFg = when {
        isCashShort -> DangerRed
        isCashEnough && (paidVal > 0L || paymentMethod != "Tunai") -> SuccessGreen
        else -> SlateTextSecondary
    }
    Surface(
        color = changeBg,
        border = BorderStroke(1.5.dp, changeFg.copy(alpha = 0.7f)),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().testTag("checkout_change_card")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (isCashShort) "KURANG BAYAR" else "KEMBALIAN",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = changeFg
            )
            Text(
                text = if (isCashShort) {
                    Formatters.rupiah((effectiveTotal - paidVal).coerceAtLeast(0L))
                } else {
                    Formatters.rupiah(changeAmount)
                },
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.ExtraBold,
                color = changeFg
            )
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("Cetak Struk Otomatis", style = MaterialTheme.typography.bodyMedium)
        Switch(checked = autoPrintReceipt, onCheckedChange = onAutoPrintChange)
    }
}
