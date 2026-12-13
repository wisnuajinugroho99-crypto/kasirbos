package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.domain.model.CartItem
import com.example.domain.model.Product
import com.example.domain.model.ProductDiscount
import com.example.domain.model.QUICK_CASH_NOMINALS
import com.example.domain.model.SplitBillCalculationInput
import com.example.domain.model.SplitBillCalculator
import com.example.domain.model.SplitOrderLine
import com.example.domain.model.SplitOrderParticipant
import com.example.domain.model.SplitPaymentMode
import com.example.domain.model.StoreSettings
import com.example.domain.model.addQuickCashNominal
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
import com.example.util.Formatters
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SplitBillOrderDialog(
    initialCartItems: List<CartItem>,
    products: List<Product>,
    activeDiscountMap: Map<String, ProductDiscount>,
    isBusy: Boolean,
    storeSettings: StoreSettings = StoreSettings(),
    onDismiss: () -> Unit,
    onConfirm: (input: SplitBillCalculationInput, customerName: String, customerPhone: String, customerNote: String) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0: Pesanan, 1: Ringkasan, 2: Bayar
    var participantSeq by remember { mutableIntStateOf(0) }
    var lineSeq by remember { mutableIntStateOf(initialCartItems.size) }

    var participants by remember {
        mutableStateOf<List<SplitOrderParticipant>>(emptyList())
    }
    var activeParticipantId by remember { mutableStateOf("") }
    var newParticipantName by remember { mutableStateOf("") }

    val productById = remember(products) { products.associateBy { it.id } }

    var lines by remember(initialCartItems) {
        mutableStateOf(
            initialCartItems.mapIndexed { idx, ci ->
                val stock = productById[ci.productId]?.stok ?: Product.UNLIMITED_STOCK
                SplitOrderLine(
                    lineId = "LINE-${idx + 1}",
                    productId = ci.productId,
                    kodeBarcode = ci.kodeBarcode,
                    namaProduk = ci.namaProduk,
                    satuan = ci.satuan,
                    unitPrice = ci.hargaJual,
                    originalPrice = ci.hargaAsli,
                    discountPerUnit = ci.diskonPerUnit,
                    fotoUrl = ci.fotoUrl,
                    maxStock = stock,
                    totalUnits = ci.qty.coerceAtLeast(1),
                    shares = emptyMap()
                )
            }
        )
    }

    var paymentMode by remember { mutableStateOf(SplitPaymentMode.SINGLE) }
    var singlePaymentMethod by remember { mutableStateOf("Tunai") }
    var singlePaidText by remember { mutableStateOf("") }
    var multiPaidTextById by remember { mutableStateOf<Map<String, String>>(emptyMap()) }

    var customerName by remember { mutableStateOf("") }
    var customerPhone by remember { mutableStateOf("") }
    var customerNote by remember { mutableStateOf("") }

    var showProductPicker by remember { mutableStateOf(false) }
    var sharingTargetLine by remember { mutableStateOf<SplitOrderLine?>(null) }
    var movingTargetLine by remember { mutableStateOf<SplitOrderLine?>(null) }
    var inlineAlert by remember { mutableStateOf<String?>(null) }

    val stockById = remember(products) { products.associate { it.id to it.stok } }
    val participantsWithPaid = remember(participants, multiPaidTextById) {
        participants.map { p ->
            val typed = multiPaidTextById[p.id]?.toLongOrNull() ?: 0L
            p.copy(paidAmount = typed)
        }
    }

    val calculationInput = remember(
        participantsWithPaid,
        lines,
        paymentMode,
        singlePaymentMethod,
        singlePaidText,
        stockById
    ) {
        SplitBillCalculationInput(
            participants = participantsWithPaid,
            lines = lines,
            paymentMode = paymentMode,
            singlePaymentMethod = singlePaymentMethod,
            singlePaidAmount = singlePaidText.toLongOrNull() ?: 0L,
            orderDiscount = 0L,
            serviceFee = 0L,
            taxPercent = 0.0,
            productStockById = stockById
        )
    }

    val orderValidationError = remember(calculationInput) {
        SplitBillCalculator.validateInput(calculationInput, validatePayment = false)
    }
    val fullValidationError = remember(calculationInput) {
        SplitBillCalculator.validateInput(calculationInput, validatePayment = true)
    }
    val previewResult = remember(calculationInput) {
        SplitBillCalculator.calculateUnvalidated(calculationInput)
    }

    val activeParticipant = participants.firstOrNull { it.id == activeParticipantId } ?: participants.firstOrNull()

    fun addParticipantQuick(rawName: String) {
        var nextSeq = participantSeq + 1
        val candidateName = if (rawName.trim().isEmpty()) {
            while (participants.any { it.name.equals("Pemesan $nextSeq", ignoreCase = true) }) {
                nextSeq += 1
            }
            "Pemesan $nextSeq"
        } else {
            rawName.trim()
        }
        if (participants.any { it.name.equals(candidateName, ignoreCase = true) }) {
            inlineAlert = "Nama '$candidateName' sudah ada di daftar."
            return
        }
        participantSeq = nextSeq
        val newPerson = SplitOrderParticipant(
            id = "P$participantSeq",
            name = candidateName,
            method = "Tunai"
        )
        participants = participants + newPerson
        activeParticipantId = newPerson.id
        newParticipantName = ""
        inlineAlert = null
    }

    fun addProductToActiveOrderer(product: Product) {
        val targetId = activeParticipant?.id
        if (targetId == null) {
            inlineAlert = "Pilih atau tambahkan nama pemesan aktif terlebih dahulu."
            return
        }
        val alreadyOrderedQty = lines.filter { it.productId == product.id }.sumOf { it.totalUnits }
        if (!product.isUnlimitedStock && alreadyOrderedQty >= product.stok) {
            inlineAlert = "Stok '${product.namaProduk}' tersisa ${product.stok} ${product.satuan}."
            return
        }
        val disc = activeDiscountMap[product.id]
        val discUnit = disc?.computeDiscountPerUnit(product.hargaJual) ?: 0L
        val finalUnitPrice = (product.hargaJual - discUnit).coerceAtLeast(0L)

        // Merge with existing sole-owner line for same active orderer & product if available
        val existingSoleIdx = lines.indexOfFirst { line ->
            line.productId == product.id &&
                line.shares.size == 1 &&
                line.shares.containsKey(targetId)
        }
        if (existingSoleIdx >= 0) {
            lines = lines.mapIndexed { idx, line ->
                if (idx == existingSoleIdx) {
                    val nextQty = line.totalUnits + 1
                    line.copy(
                        totalUnits = nextQty,
                        shares = mapOf(targetId to nextQty.toDouble())
                    )
                } else {
                    line
                }
            }
        } else {
            lineSeq += 1
            lines = lines + SplitOrderLine(
                lineId = "LINE-$lineSeq",
                productId = product.id,
                kodeBarcode = product.kodeBarcode,
                namaProduk = product.namaProduk,
                satuan = product.satuan,
                unitPrice = finalUnitPrice,
                originalPrice = product.hargaJual,
                discountPerUnit = discUnit,
                fotoUrl = product.fotoUrl,
                maxStock = product.stok,
                totalUnits = 1,
                shares = mapOf(targetId to 1.0)
            )
        }
        inlineAlert = null
    }

    fun updateLineQuantity(line: SplitOrderLine, delta: Int) {
        val nextQty = line.totalUnits + delta
        if (nextQty <= 0) {
            lines = lines.filterNot { it.lineId == line.lineId }
            return
        }
        if (delta > 0) {
            val stock = stockById[line.productId] ?: line.maxStock
            val otherLinesQty = lines.filter { it.productId == line.productId && it.lineId != line.lineId }
                .sumOf { it.totalUnits }
            if (stock >= 0 && (otherLinesQty + nextQty) > stock) {
                inlineAlert = "Stok '${line.namaProduk}' maksimal $stock ${line.satuan}."
                return
            }
        }
        val updatedShares = when {
            line.shares.isEmpty() -> emptyMap()
            line.shares.size == 1 -> {
                val onlyOwner = line.shares.keys.first()
                mapOf(onlyOwner to nextQty.toDouble())
            }
            else -> {
                val sumBefore = line.shares.values.sum().coerceAtLeast(0.0001)
                val factor = nextQty.toDouble() / sumBefore
                val scaled = linkedMapOf<String, Double>()
                val keys = line.shares.keys.toList()
                var runningSum = 0.0
                keys.forEachIndexed { idx, k ->
                    if (idx == keys.lastIndex) {
                        scaled[k] = (nextQty.toDouble() - runningSum).coerceAtLeast(0.01)
                    } else {
                        val valScaled = ((line.shares[k] ?: 0.0) * factor * 100.0).roundToInt() / 100.0
                        scaled[k] = valScaled
                        runningSum += valScaled
                    }
                }
                scaled
            }
        }
        lines = lines.map { if (it.lineId == line.lineId) it.copy(totalUnits = nextQty, shares = updatedShares) else it }
        inlineAlert = null
    }

    fun splitAllLinesEvenly() {
        if (participants.isEmpty() || lines.isEmpty()) return
        val shareCount = participants.size
        lines = lines.map { line ->
            val eachShare = line.totalUnits.toDouble() / shareCount.toDouble()
            val map = linkedMapOf<String, Double>()
            participants.forEach { p -> map[p.id] = eachShare }
            line.copy(shares = map)
        }
        inlineAlert = null
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = SlateBackground,
            modifier = Modifier
                .fillMaxWidth(0.96f)
                .heightIn(max = 720.dp)
                .testTag("split_bill_dialog")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header
                Surface(color = PureWhite, shadowElevation = 2.dp) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Bayar Terpisah (1 Struk)",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = SlateTextPrimary
                                )
                                Text(
                                    text = "${lines.sumOf { it.totalUnits }} item • ${participants.size} pemesan • Total ${Formatters.rupiah(previewResult.grandTotal)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SlateTextSecondary
                                )
                            }
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Tutup")
                            }
                        }

                        // Step Tabs
                        val stepTitles = listOf("1. Pesanan", "2. Ringkasan", "3. Bayar")
                        TabRow(
                            selectedTabIndex = selectedTab,
                            containerColor = PureWhite,
                            contentColor = PrimaryBlue
                        ) {
                            stepTitles.forEachIndexed { idx, title ->
                                Tab(
                                    selected = selectedTab == idx,
                                    onClick = { selectedTab = idx },
                                    modifier = Modifier.testTag("split_tab_$idx"),
                                    text = {
                                        Text(
                                            text = title,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = if (selectedTab == idx) FontWeight.Bold else FontWeight.Medium,
                                            maxLines = 1
                                        )
                                    }
                                )
                            }
                        }
                    }
                }

                // Body
                Box(modifier = Modifier.weight(1f)) {
                    AnimatedContent(
                        targetState = selectedTab,
                        transitionSpec = {
                            fadeIn(tween(180)) togetherWith fadeOut(tween(140))
                        },
                        label = "split_step_transition"
                    ) { tab ->
                        when (tab) {
                            0 -> Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .verticalScroll(rememberScrollState())
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                if (inlineAlert != null) {
                                    Surface(
                                        color = DangerRedContainer,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(Icons.Default.Warning, contentDescription = null, tint = DangerRed, modifier = Modifier.size(18.dp))
                                            Text(inlineAlert!!, style = MaterialTheme.typography.bodySmall, color = DangerRed)
                                        }
                                    }
                                }

                                // Orderer Names Card
                                Card(
                                    shape = RoundedCornerShape(14.dp),
                                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                                    border = BorderStroke(1.dp, SlateBorder)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "Daftar Nama Pemesan",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = SlateTextPrimary
                                            )
                                            if (activeParticipant != null) {
                                                Surface(
                                                    color = PrimaryBlueContainer,
                                                    shape = RoundedCornerShape(8.dp)
                                                ) {
                                                    Text(
                                                        text = "Aktif: ${activeParticipant.name}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = PrimaryBlue,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                    )
                                                }
                                            }
                                        }

                                        if (participants.isEmpty()) {
                                            Text(
                                                text = "Belum ada pemesan. Tambahkan nama pemesan secara manual di bawah.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = SlateTextSecondary
                                            )
                                        } else {
                                            LazyRow(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                items(participants, key = { it.id }) { person ->
                                                    val isActive = person.id == activeParticipant?.id
                                                    val personAllocatedCount = lines.count { (it.shares[person.id] ?: 0.0) > 0.0001 }
                                                    val chipBg by animateColorAsState(
                                                        targetValue = if (isActive) PrimaryBlue else SlateBackground,
                                                        animationSpec = tween(180),
                                                        label = "chip_bg"
                                                    )
                                                    Surface(
                                                        color = chipBg,
                                                        shape = RoundedCornerShape(12.dp),
                                                        border = BorderStroke(
                                                            1.dp,
                                                            if (isActive) PrimaryBlue else SlateBorder
                                                        ),
                                                        modifier = Modifier
                                                            .clip(RoundedCornerShape(12.dp))
                                                            .clickable { activeParticipantId = person.id }
                                                            .testTag("split_person_chip_${person.id}")
                                                    ) {
                                                        Row(
                                                            modifier = Modifier.padding(start = 10.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                        ) {
                                                            if (isActive) {
                                                                Icon(
                                                                    Icons.Default.Check,
                                                                    contentDescription = null,
                                                                    tint = PureWhite,
                                                                    modifier = Modifier.size(15.dp)
                                                                )
                                                            }
                                                            Text(
                                                                text = if (personAllocatedCount > 0) "${person.name} ($personAllocatedCount)" else person.name,
                                                                style = MaterialTheme.typography.labelLarge,
                                                                fontWeight = FontWeight.SemiBold,
                                                                color = if (isActive) PureWhite else SlateTextPrimary
                                                            )
                                                            IconButton(
                                                                onClick = {
                                                                    participants = participants.filterNot { it.id == person.id }
                                                                    lines = lines.map { l ->
                                                                        if (l.shares.containsKey(person.id)) {
                                                                            l.copy(shares = l.shares - person.id)
                                                                        } else l
                                                                    }
                                                                    if (activeParticipantId == person.id) {
                                                                        activeParticipantId = participants.firstOrNull()?.id.orEmpty()
                                                                    }
                                                                },
                                                                modifier = Modifier.size(28.dp)
                                                            ) {
                                                                Icon(
                                                                    Icons.Default.Close,
                                                                    contentDescription = "Hapus ${person.name}",
                                                                    tint = if (isActive) PureWhite.copy(alpha = 0.85f) else DangerRed,
                                                                    modifier = Modifier.size(14.dp)
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }

                                        // Quick Add Name Row
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            OutlinedTextField(
                                                value = newParticipantName,
                                                onValueChange = { newParticipantName = it },
                                                placeholder = { Text("Nama baru (kosong = Pemesan ${participantSeq + 1})") },
                                                singleLine = true,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("split_new_name_input"),
                                                shape = RoundedCornerShape(10.dp)
                                            )
                                            Button(
                                                onClick = { addParticipantQuick(newParticipantName) },
                                                modifier = Modifier
                                                    .height(48.dp)
                                                    .testTag("split_add_name_button"),
                                                shape = RoundedCornerShape(10.dp),
                                                colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                                                contentPadding = PaddingValues(horizontal = 12.dp)
                                            ) {
                                                Icon(Icons.Default.PersonAdd, contentDescription = "Tambah Pemesan", modifier = Modifier.size(18.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Tambah", maxLines = 1)
                                            }
                                        }
                                    }
                                }

                                // Action Buttons: Tambah Item + Bagi Rata
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = { showProductPicker = true },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("split_add_item_button"),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = "Tambah Item (${activeParticipant?.name ?: "-"})",
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (lines.isNotEmpty() && participants.size >= 2) {
                                        OutlinedButton(
                                            onClick = { splitAllLinesEvenly() },
                                            modifier = Modifier
                                                .height(48.dp)
                                                .testTag("split_even_all_button"),
                                            shape = RoundedCornerShape(12.dp),
                                            border = BorderStroke(1.dp, PrimaryBlue)
                                        ) {
                                            Icon(Icons.Default.Group, contentDescription = null, tint = PrimaryBlue, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Bagi Rata", color = PrimaryBlue, maxLines = 1)
                                        }
                                    }
                                }

                                // Validation Status Banner
                                Surface(
                                    color = if (orderValidationError == null) SuccessGreenContainer else WarningAmberContainer,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (orderValidationError == null) Icons.Default.CheckCircle else Icons.Default.Warning,
                                            contentDescription = null,
                                            tint = if (orderValidationError == null) SuccessGreen else WarningAmber,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = orderValidationError ?: "Semua item & porsi valid. Lanjut ke Ringkasan / Bayar.",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (orderValidationError == null) SuccessGreen else SlateTextPrimary
                                        )
                                    }
                                }

                                // Order Lines List
                                if (lines.isEmpty()) {
                                    Card(
                                        shape = RoundedCornerShape(14.dp),
                                        colors = CardDefaults.cardColors(containerColor = PureWhite),
                                        border = BorderStroke(1.dp, SlateBorder),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(24.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(Icons.Default.ShoppingBag, contentDescription = null, tint = SlateTextMuted, modifier = Modifier.size(36.dp))
                                            Text(
                                                text = "Belum ada item di pesanan terpisah",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = SlateTextPrimary
                                            )
                                            Text(
                                                text = "Pilih nama pemesan aktif di atas lalu tekan 'Tambah Item' untuk memasukkan produk.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = SlateTextSecondary
                                            )
                                        }
                                    }
                                } else {
                                    lines.forEach { line ->
                                        val shareSum = line.shares.values.sum()
                                        val isValidLine = line.shares.isNotEmpty() && abs(shareSum - line.totalUnits.toDouble()) <= 0.02
                                        val lineSubtotal = line.unitPrice * line.totalUnits

                                        Card(
                                            shape = RoundedCornerShape(14.dp),
                                            colors = CardDefaults.cardColors(containerColor = PureWhite),
                                            border = BorderStroke(
                                                width = if (isValidLine) 1.dp else 1.5.dp,
                                                color = if (isValidLine) SlateBorder else DangerRed
                                            ),
                                            modifier = Modifier.fillMaxWidth().testTag("split_line_${line.lineId}")
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(12.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = line.namaProduk,
                                                            style = MaterialTheme.typography.titleSmall,
                                                            fontWeight = FontWeight.Bold,
                                                            color = SlateTextPrimary,
                                                            maxLines = 2,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        Text(
                                                            text = "${Formatters.rupiah(line.unitPrice)} / ${line.satuan} • Subtotal ${Formatters.rupiah(lineSubtotal)}",
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = SlateTextSecondary
                                                        )
                                                    }
                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        IconButton(
                                                            onClick = { updateLineQuantity(line, -1) },
                                                            modifier = Modifier.size(38.dp)
                                                        ) {
                                                            Icon(Icons.Default.Remove, contentDescription = "Kurangi qty ${line.namaProduk}")
                                                        }
                                                        Text(
                                                            text = "${line.totalUnits}",
                                                            style = MaterialTheme.typography.titleSmall,
                                                            fontWeight = FontWeight.Bold,
                                                            color = PrimaryBlue,
                                                            modifier = Modifier.padding(horizontal = 4.dp)
                                                        )
                                                        IconButton(
                                                            onClick = { updateLineQuantity(line, 1) },
                                                            modifier = Modifier.size(38.dp)
                                                        ) {
                                                            Icon(Icons.Default.Add, contentDescription = "Tambah qty ${line.namaProduk}", tint = PrimaryBlue)
                                                        }
                                                        IconButton(
                                                            onClick = {
                                                                lines = lines.filterNot { it.lineId == line.lineId }
                                                            },
                                                            modifier = Modifier.size(38.dp)
                                                        ) {
                                                            Icon(Icons.Default.DeleteOutline, contentDescription = "Hapus ${line.namaProduk}", tint = DangerRed)
                                                        }
                                                    }
                                                }

                                                // Owner & share summary chips
                                                val participantMap = participants.associateBy { it.id }
                                                val assignedSummary = line.shares.entries
                                                    .filter { it.value > 0.0001 }
                                                    .mapNotNull { (pid, share) ->
                                                        participantMap[pid]?.let { p ->
                                                            "${p.name}: ${SplitBillCalculator.formatShareUnits(share, line.satuan)}"
                                                        }
                                                    }

                                                Surface(
                                                    color = if (isValidLine) SlateBackground else DangerRedContainer,
                                                    shape = RoundedCornerShape(8.dp),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Text(
                                                        text = when {
                                                            assignedSummary.isEmpty() -> "Belum ada pemesan — pilih Pindah atau Patungan"
                                                            !isValidLine -> "Porsi belum pas (${SplitBillCalculator.formatShareUnits(shareSum, line.satuan)} / ${line.totalUnits} ${line.satuan}): " + assignedSummary.joinToString(" • ")
                                                            else -> assignedSummary.joinToString(" • ")
                                                        },
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = if (isValidLine) SlateTextPrimary else DangerRed,
                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                                    )
                                                }

                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    OutlinedButton(
                                                        onClick = { movingTargetLine = line },
                                                        modifier = Modifier.weight(1f).height(40.dp),
                                                        shape = RoundedCornerShape(10.dp),
                                                        contentPadding = PaddingValues(horizontal = 8.dp)
                                                    ) {
                                                        Icon(Icons.Default.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                                                        Spacer(Modifier.width(4.dp))
                                                        Text("Pindah", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                                                    }
                                                    OutlinedButton(
                                                        onClick = { sharingTargetLine = line },
                                                        modifier = Modifier.weight(1f).height(40.dp),
                                                        shape = RoundedCornerShape(10.dp),
                                                        border = BorderStroke(1.dp, PrimaryBlue),
                                                        contentPadding = PaddingValues(horizontal = 8.dp)
                                                    ) {
                                                        Icon(Icons.Default.Group, contentDescription = null, tint = PrimaryBlue, modifier = Modifier.size(16.dp))
                                                        Spacer(Modifier.width(4.dp))
                                                        Text("Patungan / Bagi", color = PrimaryBlue, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            1 -> Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .verticalScroll(rememberScrollState())
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                // Per-Person Allocation Breakdown
                                previewResult.allocations.forEach { alloc ->
                                    Card(
                                        shape = RoundedCornerShape(14.dp),
                                        colors = CardDefaults.cardColors(containerColor = PureWhite),
                                        border = BorderStroke(1.dp, SlateBorder),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = alloc.name,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = PrimaryBlue
                                                )
                                                Text(
                                                    text = Formatters.rupiah(alloc.finalTotal),
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = SlateTextPrimary
                                                )
                                            }
                                            HorizontalDivider(color = SlateBorder)
                                            alloc.items.forEach { item ->
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Text(
                                                        text = "${item.shareLabel} ${item.namaProduk}" + if (item.isShared) " (Patungan)" else "",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = SlateTextPrimary,
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    Text(
                                                        text = Formatters.rupiah(item.allocatedSubtotal),
                                                        style = MaterialTheme.typography.bodySmall,
                                                        fontWeight = FontWeight.Medium,
                                                        color = SlateTextPrimary
                                                    )
                                                }
                                            }
                                            if (alloc.discountShare > 0L || alloc.serviceShare > 0L || alloc.taxShare > 0L) {
                                                HorizontalDivider(color = SlateBorder.copy(alpha = 0.6f))
                                                SplitSummaryMiniRow("Subtotal Item", Formatters.rupiah(alloc.itemsSubtotal))
                                                if (alloc.discountShare > 0L) {
                                                    SplitSummaryMiniRow("Diskon Proporsional", "-${Formatters.rupiah(alloc.discountShare)}", SuccessGreen)
                                                }
                                                if (alloc.serviceShare > 0L) {
                                                    SplitSummaryMiniRow(storeSettings.serviceFeeName.ifBlank { "Biaya Layanan" }, "+${Formatters.rupiah(alloc.serviceShare)}")
                                                }
                                                if (alloc.taxShare > 0L) {
                                                    SplitSummaryMiniRow(storeSettings.taxName.ifBlank { "Pajak" }, "+${Formatters.rupiah(alloc.taxShare)}")
                                                }
                                            }
                                        }
                                    }
                                }

                                // Grand Total Consistency Card
                                Card(
                                    shape = RoundedCornerShape(14.dp),
                                    colors = CardDefaults.cardColors(containerColor = PrimaryBlueContainer),
                                    border = BorderStroke(1.dp, PrimaryBlue.copy(alpha = 0.35f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        SplitSummaryMiniRow("Subtotal Semua Item", Formatters.rupiah(previewResult.itemsSubtotal))
                                        if (previewResult.orderDiscount > 0L) {
                                            SplitSummaryMiniRow("Total Diskon Nota", "-${Formatters.rupiah(previewResult.orderDiscount)}", SuccessGreen)
                                        }
                                        if (previewResult.serviceFee > 0L) {
                                            SplitSummaryMiniRow("Total ${storeSettings.serviceFeeName.ifBlank { "Biaya Layanan" }}", "+${Formatters.rupiah(previewResult.serviceFee)}")
                                        }
                                        if (previewResult.taxAmount > 0L) {
                                            SplitSummaryMiniRow("Total ${storeSettings.taxName.ifBlank { "Pajak" }} (${previewResult.taxPercent}%)", "+${Formatters.rupiah(previewResult.taxAmount)}")
                                        }
                                        HorizontalDivider(color = PrimaryBlue.copy(alpha = 0.25f), modifier = Modifier.padding(vertical = 4.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text("GRAND TOTAL", fontWeight = FontWeight.Bold, color = PrimaryBlue)
                                            Text(Formatters.rupiah(previewResult.grandTotal), fontWeight = FontWeight.Bold, color = PrimaryBlue)
                                        }
                                        val sumPerName = previewResult.allocations.sumOf { it.finalTotal }
                                        Text(
                                            text = "Jumlah total per nama (${Formatters.rupiah(sumPerName)}) sinkron dengan Grand Total.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = PrimaryBlue
                                        )
                                    }
                                }
                            }

                            else -> Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .verticalScroll(rememberScrollState())
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                // Customer Info
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = customerName,
                                        onValueChange = { customerName = it },
                                        label = { Text("Nama Grup/Pelanggan") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                    OutlinedTextField(
                                        value = customerPhone,
                                        onValueChange = { customerPhone = it.filter { ch -> ch.isDigit() || ch == '+' } },
                                        label = { Text("No. WA (Opsional)") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                        singleLine = true,
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                }
                                OutlinedTextField(
                                    value = customerNote,
                                    onValueChange = { customerNote = it },
                                    label = { Text("Keterangan (Opsional)") },
                                    placeholder = { Text("Misal: Meja 4 / Bungkus terpisah") },
                                    maxLines = 2,
                                    modifier = Modifier.fillMaxWidth().testTag("split_customer_note_input"),
                                    shape = RoundedCornerShape(10.dp)
                                )

                                // Payment Mode Selector
                                Card(
                                    shape = RoundedCornerShape(14.dp),
                                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                                    border = BorderStroke(1.dp, SlateBorder)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = "Mode Pembayaran",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = SlateTextPrimary
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            SplitPaymentMode.entries.forEach { mode ->
                                                FilterChip(
                                                    selected = paymentMode == mode,
                                                    onClick = {
                                                        paymentMode = mode
                                                        if (mode == SplitPaymentMode.SINGLE && singlePaidText.isBlank()) {
                                                            singlePaidText = previewResult.grandTotal.toString()
                                                        }
                                                    },
                                                    modifier = Modifier.weight(1f).testTag("split_mode_${mode.code}"),
                                                    label = { Text(mode.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                                    colors = FilterChipDefaults.filterChipColors(
                                                        selectedContainerColor = PrimaryBlueContainer,
                                                        selectedLabelColor = PrimaryBlue
                                                    )
                                                )
                                            }
                                        }
                                    }
                                }

                                if (paymentMode == SplitPaymentMode.SINGLE) {
                                    Card(
                                        shape = RoundedCornerShape(14.dp),
                                        colors = CardDefaults.cardColors(containerColor = PureWhite),
                                        border = BorderStroke(1.dp, SlateBorder),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text("Total Pembayaran (1 Metode)", fontWeight = FontWeight.Bold, color = SlateTextPrimary)
                                                Text(Formatters.rupiah(previewResult.grandTotal), fontWeight = FontWeight.Bold, color = PrimaryBlue)
                                            }
                                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                items(SplitBillCalculator.SUPPORTED_PAYMENT_METHODS) { m ->
                                                    FilterChip(
                                                        selected = singlePaymentMethod == m,
                                                        onClick = {
                                                            singlePaymentMethod = m
                                                            if (!m.equals("Tunai", true)) {
                                                                singlePaidText = previewResult.grandTotal.toString()
                                                            }
                                                        },
                                                        label = { Text(m) },
                                                        colors = FilterChipDefaults.filterChipColors(
                                                            selectedContainerColor = PrimaryBlueContainer,
                                                            selectedLabelColor = PrimaryBlue
                                                        )
                                                    )
                                                }
                                            }
                                            if (singlePaymentMethod.equals("Tunai", ignoreCase = true)) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    OutlinedTextField(
                                                        value = singlePaidText,
                                                        onValueChange = { raw -> singlePaidText = raw.filter { it.isDigit() } },
                                                        label = { Text("Uang Dibayar (Rp)") },
                                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                                        singleLine = true,
                                                        modifier = Modifier.weight(1f).testTag("split_single_paid_input"),
                                                        shape = RoundedCornerShape(10.dp)
                                                    )
                                                    OutlinedButton(
                                                        onClick = { singlePaidText = previewResult.grandTotal.toString() },
                                                        modifier = Modifier.height(48.dp).testTag("split_single_exact_button")
                                                    ) { Text("Uang Pas") }
                                                }
                                                FlowRow(
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    QUICK_CASH_NOMINALS.forEach { nominal ->
                                                        OutlinedButton(
                                                            onClick = { singlePaidText = addQuickCashNominal(singlePaidText, nominal) },
                                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                            modifier = Modifier.height(40.dp).testTag("split_single_nominal_$nominal")
                                                        ) {
                                                            Text("+${Formatters.rupiah(nominal).removePrefix("Rp ")}")
                                                        }
                                                    }
                                                }
                                                val paidVal = singlePaidText.toLongOrNull() ?: 0L
                                                val isShort = paidVal < previewResult.grandTotal
                                                val changeAmt = (paidVal - previewResult.grandTotal).coerceAtLeast(0L)
                                                Surface(
                                                    color = if (isShort) DangerRedContainer else SuccessGreenContainer,
                                                    border = BorderStroke(1.5.dp, if (isShort) DangerRed else SuccessGreen),
                                                    shape = RoundedCornerShape(14.dp),
                                                    modifier = Modifier.fillMaxWidth().testTag("split_single_change_card")
                                                ) {
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Text(
                                                            text = if (isShort) "KURANG BAYAR" else "KEMBALIAN",
                                                            style = MaterialTheme.typography.titleSmall,
                                                            fontWeight = FontWeight.Bold,
                                                            color = if (isShort) DangerRed else SuccessGreen
                                                        )
                                                        Text(
                                                            text = Formatters.rupiah(if (isShort) (previewResult.grandTotal - paidVal) else changeAmt),
                                                            style = MaterialTheme.typography.headlineSmall,
                                                            fontWeight = FontWeight.ExtraBold,
                                                            color = if (isShort) DangerRed else SuccessGreen
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    // Multi-method payment card per active person
                                    previewResult.allocations.forEachIndexed { idx, alloc ->
                                        val person = participants.firstOrNull { it.id == alloc.participantId } ?: return@forEachIndexed
                                        val paidRaw = multiPaidTextById[person.id] ?: ""
                                        val paidVal = if (person.method.equals("Tunai", true)) (paidRaw.toLongOrNull() ?: 0L) else alloc.finalTotal
                                        val isShort = person.method.equals("Tunai", true) && paidVal < alloc.finalTotal

                                        Card(
                                            shape = RoundedCornerShape(14.dp),
                                            colors = CardDefaults.cardColors(containerColor = PureWhite),
                                            border = BorderStroke(1.dp, if (isShort) DangerRed.copy(alpha = 0.5f) else SlateBorder),
                                            modifier = Modifier.fillMaxWidth().testTag("split_multi_pay_$idx")
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(12.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(alloc.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = PrimaryBlue)
                                                    Text(Formatters.rupiah(alloc.finalTotal), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = SlateTextPrimary)
                                                }
                                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    items(SplitBillCalculator.SUPPORTED_PAYMENT_METHODS) { method ->
                                                        FilterChip(
                                                            selected = person.method == method,
                                                            onClick = {
                                                                participants = participants.map {
                                                                    if (it.id == person.id) it.copy(method = method) else it
                                                                }
                                                                if (!method.equals("Tunai", true)) {
                                                                    multiPaidTextById = multiPaidTextById + (person.id to alloc.finalTotal.toString())
                                                                }
                                                            },
                                                            label = { Text(method) },
                                                            colors = FilterChipDefaults.filterChipColors(
                                                                selectedContainerColor = PrimaryBlueContainer,
                                                                selectedLabelColor = PrimaryBlue
                                                            )
                                                        )
                                                    }
                                                }
                                                if (person.method.equals("Tunai", ignoreCase = true)) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                    ) {
                                                        OutlinedTextField(
                                                            value = paidRaw,
                                                            onValueChange = { raw ->
                                                                val clean = raw.filter { it.isDigit() }
                                                                multiPaidTextById = multiPaidTextById + (person.id to clean)
                                                            },
                                                            label = { Text("Bayar Tunai ${alloc.name}") },
                                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                                            singleLine = true,
                                                            modifier = Modifier.weight(1f).testTag("split_multi_paid_$idx"),
                                                            shape = RoundedCornerShape(10.dp)
                                                        )
                                                        OutlinedButton(
                                                            onClick = {
                                                                multiPaidTextById = multiPaidTextById + (person.id to alloc.finalTotal.toString())
                                                            },
                                                            modifier = Modifier.height(48.dp).testTag("split_multi_exact_$idx")
                                                        ) { Text("Uang Pas") }
                                                    }
                                                    FlowRow(
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                                    ) {
                                                        QUICK_CASH_NOMINALS.forEach { nominal ->
                                                            OutlinedButton(
                                                                onClick = {
                                                                    val updated = addQuickCashNominal(paidRaw, nominal)
                                                                    multiPaidTextById = multiPaidTextById + (person.id to updated)
                                                                },
                                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                                modifier = Modifier.height(40.dp).testTag("split_multi_nominal_${idx}_$nominal")
                                                            ) {
                                                                Text("+${Formatters.rupiah(nominal).removePrefix("Rp ")}")
                                                            }
                                                        }
                                                    }
                                                    Surface(
                                                        color = if (isShort) DangerRedContainer else SuccessGreenContainer,
                                                        border = BorderStroke(1.2.dp, if (isShort) DangerRed else SuccessGreen),
                                                        shape = RoundedCornerShape(12.dp),
                                                        modifier = Modifier.fillMaxWidth()
                                                    ) {
                                                        Row(
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                                            horizontalArrangement = Arrangement.SpaceBetween,
                                                            verticalAlignment = Alignment.CenterVertically
                                                        ) {
                                                            Text(
                                                                text = if (isShort) "KURANG BAYAR" else "KEMBALIAN",
                                                                style = MaterialTheme.typography.labelLarge,
                                                                fontWeight = FontWeight.Bold,
                                                                color = if (isShort) DangerRed else SuccessGreen
                                                            )
                                                            Text(
                                                                text = Formatters.rupiah(if (isShort) (alloc.finalTotal - paidVal) else (paidVal - alloc.finalTotal).coerceAtLeast(0L)),
                                                                style = MaterialTheme.typography.titleLarge,
                                                                fontWeight = FontWeight.ExtraBold,
                                                                color = if (isShort) DangerRed else SuccessGreen
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                if (fullValidationError != null) {
                                    Surface(
                                        color = DangerRedContainer,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = fullValidationError,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = DangerRed,
                                            modifier = Modifier.padding(10.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Footer Navigation / Confirm Bar
                Surface(color = PureWhite, shadowElevation = 4.dp) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                if (selectedTab == 0) onDismiss() else selectedTab -= 1
                            },
                            modifier = Modifier.weight(0.36f).height(48.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(if (selectedTab == 0) "Batal" else "Kembali", maxLines = 1)
                        }
                        if (selectedTab < 2) {
                            Button(
                                onClick = { selectedTab += 1 },
                                enabled = orderValidationError == null,
                                modifier = Modifier.weight(0.64f).height(48.dp).testTag("split_next_step_button"),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)
                            ) {
                                Text(
                                    text = if (selectedTab == 0) "Lihat Ringkasan" else "Lanjut Bayar",
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                        } else {
                            Button(
                                onClick = {
                                    onConfirm(calculationInput, customerName.trim(), customerPhone.trim(), customerNote.trim())
                                },
                                enabled = fullValidationError == null && !isBusy,
                                modifier = Modifier.weight(0.64f).height(48.dp).testTag("pos_split_confirm_button"),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)
                            ) {
                                Text(
                                    text = if (isBusy) "Memproses..." else "Bayar & Buat 1 Struk",
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Product Picker Dialog
    if (showProductPicker) {
        SplitProductPickerDialog(
            products = products,
            activeDiscountMap = activeDiscountMap,
            participants = participants,
            activeParticipantId = activeParticipantId,
            usedQtyByProductId = lines.groupBy { it.productId }.mapValues { (_, l) -> l.sumOf { it.totalUnits } },
            onSelectActiveParticipant = { activeParticipantId = it },
            onAddProduct = { addProductToActiveOrderer(it) },
            onDismiss = { showProductPicker = false }
        )
    }

    // Move Line Dialog
    if (movingTargetLine != null) {
        val targetLine = movingTargetLine!!
        AlertDialog(
            onDismissRequest = { movingTargetLine = null },
            title = { Text("Pindahkan '${targetLine.namaProduk}'") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (participants.isEmpty()) {
                        Text(
                            text = "Tambahkan nama pemesan terlebih dahulu di bagian atas.",
                            style = MaterialTheme.typography.bodySmall,
                            color = DangerRed
                        )
                    } else {
                        Text(
                            text = "Pilih pemesan baru untuk seluruh ${targetLine.totalUnits} ${targetLine.satuan} item ini:",
                            style = MaterialTheme.typography.bodySmall,
                            color = SlateTextSecondary
                        )
                        participants.forEach { person ->
                            OutlinedButton(
                                onClick = {
                                    lines = lines.map {
                                        if (it.lineId == targetLine.lineId) {
                                            it.copy(shares = mapOf(person.id to it.totalUnits.toDouble()))
                                        } else it
                                    }
                                    movingTargetLine = null
                                },
                                modifier = Modifier.fillMaxWidth().height(46.dp),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(person.name, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { movingTargetLine = null }) { Text("Tutup") }
            }
        )
    }

    // Patungan / Share Line Dialog
    if (sharingTargetLine != null) {
        SplitLineShareDialog(
            line = sharingTargetLine!!,
            participants = participants,
            onApplyShares = { updatedShares ->
                val targetId = sharingTargetLine!!.lineId
                lines = lines.map { if (it.lineId == targetId) it.copy(shares = updatedShares) else it }
                sharingTargetLine = null
            },
            onDismiss = { sharingTargetLine = null }
        )
    }
}

@Composable
private fun SplitSummaryMiniRow(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color = SlateTextPrimary
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = SlateTextSecondary)
        Text(value, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = valueColor)
    }
}

@Composable
private fun SplitProductPickerDialog(
    products: List<Product>,
    activeDiscountMap: Map<String, ProductDiscount>,
    participants: List<SplitOrderParticipant>,
    activeParticipantId: String,
    usedQtyByProductId: Map<String, Int>,
    onSelectActiveParticipant: (String) -> Unit,
    onAddProduct: (Product) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(products, query) {
        products.filter {
            query.isBlank() ||
                it.namaProduk.contains(query, ignoreCase = true) ||
                it.kodeBarcode.contains(query, ignoreCase = true)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = PureWhite,
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .heightIn(max = 580.dp)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Tambah Produk ke Pesanan", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Tutup Pilihan Produk")
                    }
                }

                // Active Orderer Switcher inside Picker
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(participants, key = { it.id }) { p ->
                        FilterChip(
                            selected = p.id == activeParticipantId,
                            onClick = { onSelectActiveParticipant(p.id) },
                            label = { Text("Untuk: ${p.name}") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PrimaryBlueContainer,
                                selectedLabelColor = PrimaryBlue
                            )
                        )
                    }
                }

                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Cari nama produk...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                )

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filtered, key = { it.id }) { product ->
                        val disc = activeDiscountMap[product.id]
                        val finalPrice = disc?.applyToPrice(product.hargaJual) ?: product.hargaJual
                        val usedQty = usedQtyByProductId[product.id] ?: 0
                        val remainingStock = if (product.isUnlimitedStock) Int.MAX_VALUE else (product.stok - usedQty).coerceAtLeast(0)
                        val outOfStock = !product.isUnlimitedStock && remainingStock <= 0

                        Card(
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = SlateBackground),
                            border = BorderStroke(1.dp, SlateBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(enabled = !outOfStock) { onAddProduct(product) }
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = product.namaProduk,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (outOfStock) SlateTextMuted else SlateTextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${Formatters.rupiah(finalPrice)}/${product.satuan} • Sisa: ${if (product.isUnlimitedStock) "∞" else "$remainingStock"}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (outOfStock) DangerRed else SlateTextSecondary
                                    )
                                }
                                Button(
                                    onClick = { onAddProduct(product) },
                                    enabled = !outOfStock,
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier.height(36.dp)
                                ) {
                                    Text(if (usedQty > 0) "+1 ($usedQty)" else "+ Tambah", maxLines = 1)
                                }
                            }
                        }
                    }
                }

                Button(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth().height(46.dp),
                    shape = RoundedCornerShape(10.dp)
                ) { Text("Selesai Pilih Produk") }
            }
        }
    }
}

@Composable
private fun SplitLineShareDialog(
    line: SplitOrderLine,
    participants: List<SplitOrderParticipant>,
    onApplyShares: (Map<String, Double>) -> Unit,
    onDismiss: () -> Unit
) {
    var shareModeEven by remember { mutableStateOf(true) }
    var selectedEvenIds by remember(line) {
        val current = line.shares.filterValues { it > 0.0001 }.keys
        mutableStateOf(if (current.isNotEmpty()) current else participants.map { it.id }.toSet())
    }
    var manualShareTextById by remember(line) {
        mutableStateOf(
            participants.associate { p ->
                val initial = line.shares[p.id] ?: 0.0
                val text = if (initial <= 0.0001) "" else String.format(Locale.US, "%.2f", initial).trimEnd('0').trimEnd('.')
                p.id to text
            }
        )
    }

    val computedShares: Map<String, Double> = remember(shareModeEven, selectedEvenIds, manualShareTextById, line.totalUnits) {
        if (shareModeEven) {
            if (selectedEvenIds.isEmpty()) emptyMap()
            else {
                val perPerson = line.totalUnits.toDouble() / selectedEvenIds.size.toDouble()
                selectedEvenIds.associateWith { perPerson }
            }
        } else {
            participants.mapNotNull { p ->
                val v = manualShareTextById[p.id]?.replace(',', '.')?.toDoubleOrNull() ?: 0.0
                if (v > 0.0001) p.id to v else null
            }.toMap()
        }
    }

    val totalAllocated = computedShares.values.sum()
    val isValid = computedShares.isNotEmpty() && abs(totalAllocated - line.totalUnits.toDouble()) <= 0.02

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("Patungan / Bagi Item", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    text = "${line.namaProduk} (${line.totalUnits} ${line.satuan} = ${Formatters.rupiah(line.unitPrice * line.totalUnits)})",
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateTextSecondary
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = shareModeEven,
                        onClick = { shareModeEven = true },
                        label = { Text("Bagi Rata") },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = !shareModeEven,
                        onClick = { shareModeEven = false },
                        label = { Text("Porsi Manual (0.5)") },
                        modifier = Modifier.weight(1f)
                    )
                }

                if (shareModeEven) {
                    Text("Pilih pemesan yang patungan:", style = MaterialTheme.typography.labelMedium, color = SlateTextSecondary)
                    participants.forEach { person ->
                        val checked = person.id in selectedEvenIds
                        val perShare = if (checked && selectedEvenIds.isNotEmpty()) {
                            line.totalUnits.toDouble() / selectedEvenIds.size.toDouble()
                        } else 0.0
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    selectedEvenIds = if (checked) selectedEvenIds - person.id else selectedEvenIds + person.id
                                }
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = { isChecked ->
                                        selectedEvenIds = if (isChecked) selectedEvenIds + person.id else selectedEvenIds - person.id
                                    }
                                )
                                Text(person.name, fontWeight = FontWeight.Medium)
                            }
                            if (checked) {
                                Text(
                                    text = SplitBillCalculator.formatShareUnits(perShare, line.satuan),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = PrimaryBlue,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                } else {
                    Text(
                        text = "Atur porsi per pemesan (total harus = ${line.totalUnits} ${line.satuan}):",
                        style = MaterialTheme.typography.labelMedium,
                        color = SlateTextSecondary
                    )
                    participants.forEach { person ->
                        val currentVal = manualShareTextById[person.id]?.replace(',', '.')?.toDoubleOrNull() ?: 0.0
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(person.name, modifier = Modifier.weight(1f), fontWeight = FontWeight.Medium)
                            OutlinedButton(
                                onClick = {
                                    val next = (currentVal - 0.5).coerceAtLeast(0.0)
                                    val formatted = if (next <= 0.0) "" else String.format(Locale.US, "%.2f", next).trimEnd('0').trimEnd('.')
                                    manualShareTextById = manualShareTextById + (person.id to formatted)
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp),
                                modifier = Modifier.height(38.dp)
                            ) { Text("-0.5") }
                            OutlinedTextField(
                                value = manualShareTextById[person.id] ?: "",
                                onValueChange = { raw ->
                                    val clean = raw.filter { it.isDigit() || it == '.' || it == ',' }
                                    manualShareTextById = manualShareTextById + (person.id to clean)
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                placeholder = { Text("0") },
                                modifier = Modifier.width(72.dp),
                                shape = RoundedCornerShape(8.dp)
                            )
                            OutlinedButton(
                                onClick = {
                                    val next = currentVal + 0.5
                                    val formatted = String.format(Locale.US, "%.2f", next).trimEnd('0').trimEnd('.')
                                    manualShareTextById = manualShareTextById + (person.id to formatted)
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp),
                                modifier = Modifier.height(38.dp)
                            ) { Text("+0.5") }
                        }
                    }
                }

                Surface(
                    color = if (isValid) SuccessGreenContainer else DangerRedContainer,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (isValid) {
                            "Pembagian valid: ${SplitBillCalculator.formatShareUnits(totalAllocated, line.satuan)}"
                        } else {
                            "Terbagi ${SplitBillCalculator.formatShareUnits(totalAllocated, line.satuan)} / ${line.totalUnits} ${line.satuan}"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isValid) SuccessGreen else DangerRed,
                        modifier = Modifier.padding(8.dp)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onApplyShares(computedShares) },
                enabled = isValid
            ) { Text("Terapkan Pembagian") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}
