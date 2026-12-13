package com.example.domain.model

import java.math.BigInteger
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.roundToLong

enum class SplitPaymentMode(val code: String, val label: String) {
    SINGLE("SINGLE", "1 Metode (Grand Total)"),
    MULTI("MULTI", "Multi-Metode (Per Nama)")
}

data class SplitOrderParticipant(
    val id: String,
    val name: String,
    val method: String = "Tunai",
    val paidAmount: Long = 0L
)

data class SplitOrderLine(
    val lineId: String,
    val productId: String,
    val kodeBarcode: String = "",
    val namaProduk: String,
    val satuan: String = "pcs",
    val unitPrice: Long,
    val originalPrice: Long = unitPrice,
    val discountPerUnit: Long = 0L,
    val fotoUrl: String = "",
    val maxStock: Int = Product.UNLIMITED_STOCK,
    val totalUnits: Int = 1,
    val shares: Map<String, Double> = emptyMap()
)

data class SplitBillCalculationInput(
    val participants: List<SplitOrderParticipant>,
    val lines: List<SplitOrderLine>,
    val paymentMode: SplitPaymentMode = SplitPaymentMode.SINGLE,
    val singlePaymentMethod: String = "Tunai",
    val singlePaidAmount: Long = 0L,
    val orderDiscount: Long = 0L,
    val serviceFee: Long = 0L,
    val taxPercent: Double = 0.0,
    val productStockById: Map<String, Int> = emptyMap()
)

data class SplitAllocatedItemDisplay(
    val lineId: String,
    val productId: String,
    val kodeBarcode: String,
    val namaProduk: String,
    val satuan: String,
    val unitPrice: Long,
    val originalPrice: Long,
    val discountPerUnit: Long,
    val fotoUrl: String,
    val shareUnits: Double,
    val shareLabel: String,
    val allocatedSubtotal: Long,
    val isShared: Boolean
)

data class SplitPersonAllocation(
    val participantId: String,
    val name: String,
    val items: List<SplitAllocatedItemDisplay>,
    val itemsSubtotal: Long,
    val discountShare: Long,
    val serviceShare: Long,
    val taxShare: Long,
    val finalTotal: Long,
    val paymentMethod: String,
    val paidAmount: Long,
    val changeAmount: Long
)

data class SplitBillCalculationResult(
    val allocations: List<SplitPersonAllocation>,
    val itemsSubtotal: Long,
    val productDiscountTotal: Long,
    val orderDiscount: Long,
    val serviceFee: Long,
    val taxAmount: Long,
    val grandTotal: Long,
    val totalPaid: Long,
    val totalChange: Long,
    val consolidatedCartItems: List<CartItem>,
    val splitPaymentParts: List<SplitPaymentPart>,
    val paymentMode: SplitPaymentMode,
    val taxPercent: Double
)

object SplitBillCalculator {

    val SUPPORTED_PAYMENT_METHODS = listOf("Tunai", "Non-Tunai")

    fun formatShareUnits(units: Double, satuan: String): String {
        val roundedInt = units.roundToInt()
        val qtyText = if (abs(units - roundedInt) < 0.005) {
            roundedInt.toString()
        } else {
            val formatted = String.format(Locale.US, "%.2f", units)
                .trimEnd('0')
                .trimEnd('.')
            formatted.ifBlank { "0" }
        }
        val cleanUnit = satuan.trim().ifBlank { "pcs" }
        return "$qtyText $cleanUnit"
    }

    /**
     * Hamilton / Largest Remainder apportionment using exact BigInteger arithmetic.
     * Guarantees sum(output) == totalAmount whenever weights.sum() > 0.
     */
    fun allocateProportionally(totalAmount: Long, weights: List<Long>): List<Long> {
        if (weights.isEmpty()) return emptyList()
        if (totalAmount <= 0L) return List(weights.size) { 0L }
        val sanitized = weights.map { it.coerceAtLeast(0L) }
        val totalWeight = sanitized.sum()
        if (totalWeight <= 0L) return List(weights.size) { 0L }

        val bigTotal = BigInteger.valueOf(totalAmount)
        val bigTotalWeight = BigInteger.valueOf(totalWeight)
        val quotients = LongArray(sanitized.size)
        val remainders = ArrayList<Pair<Int, BigInteger>>(sanitized.size)

        var baseSum = 0L
        sanitized.forEachIndexed { idx, weight ->
            val product = bigTotal.multiply(BigInteger.valueOf(weight))
            val divRem = product.divideAndRemainder(bigTotalWeight)
            val q = divRem[0].toLong()
            quotients[idx] = q
            baseSum += q
            remainders.add(idx to divRem[1])
        }

        val leftOver = (totalAmount - baseSum).toInt().coerceAtLeast(0)
        if (leftOver > 0) {
            remainders.sortedWith(
                compareByDescending<Pair<Int, BigInteger>> { it.second }.thenBy { it.first }
            ).take(leftOver).forEach { (idx, _) ->
                quotients[idx] += 1L
            }
        }
        return quotients.toList()
    }

    fun validateInput(input: SplitBillCalculationInput, validatePayment: Boolean = true): String? {
        if (input.lines.isEmpty()) {
            return "Tambahkan minimal 1 item pesanan terlebih dahulu."
        }
        if (input.participants.isEmpty()) {
            return "Tambahkan minimal 1 nama pemesan."
        }
        val participantMap = input.participants.associateBy { it.id }
        if (input.participants.any { it.name.trim().isEmpty() }) {
            return "Semua nama pemesan harus diisi."
        }

        val requestedQtyByProduct = linkedMapOf<String, Int>()
        val productNameById = linkedMapOf<String, String>()

        input.lines.forEach { line ->
            if (line.totalUnits <= 0) {
                return "Kuantitas '${line.namaProduk}' harus lebih dari 0."
            }
            if (line.unitPrice < 0L) {
                return "Harga '${line.namaProduk}' tidak valid."
            }
            val positiveShares = line.shares.filterValues { it > 0.0001 }
            if (positiveShares.isEmpty()) {
                return "Item '${line.namaProduk}' belum memiliki pemesan."
            }
            positiveShares.keys.forEach { pid ->
                if (pid !in participantMap) {
                    return "Pemesan pada item '${line.namaProduk}' tidak ditemukan."
                }
            }
            val sumShares = positiveShares.values.sum()
            if (abs(sumShares - line.totalUnits.toDouble()) > 0.02) {
                return "Pembagian porsi '${line.namaProduk}' (${formatShareUnits(sumShares, line.satuan)}) belum sesuai jumlah (${line.totalUnits} ${line.satuan})."
            }

            requestedQtyByProduct[line.productId] = (requestedQtyByProduct[line.productId] ?: 0) + line.totalUnits
            productNameById[line.productId] = line.namaProduk
        }

        // Stock validation
        requestedQtyByProduct.forEach { (productId, reqQty) ->
            val stock = input.productStockById[productId]
                ?: input.lines.firstOrNull { it.productId == productId }?.maxStock
            if (stock != null && stock >= 0 && reqQty > stock) {
                val pName = productNameById[productId] ?: "Produk"
                return "Stok '$pName' tidak mencukupi (tersedia $stock, dipesan $reqQty)."
            }
        }

        if (input.orderDiscount < 0L || input.serviceFee < 0L || input.taxPercent < 0.0 || input.taxPercent > 100.0) {
            return "Diskon, biaya layanan, atau pajak tidak boleh bernilai negatif."
        }

        if (validatePayment) {
            val preview = calculateUnvalidated(input)
            when (input.paymentMode) {
                SplitPaymentMode.SINGLE -> {
                    if (input.singlePaymentMethod.equals("Tunai", ignoreCase = true) &&
                        input.singlePaidAmount < preview.grandTotal
                    ) {
                        return "Uang bayar Tunai kurang dari Grand Total."
                    }
                }
                SplitPaymentMode.MULTI -> {
                    preview.allocations.forEach { alloc ->
                        if (alloc.finalTotal > 0L &&
                            alloc.paymentMethod.equals("Tunai", ignoreCase = true) &&
                            alloc.paidAmount < alloc.finalTotal
                        ) {
                            return "Pembayaran Tunai '${alloc.name}' masih kurang."
                        }
                    }
                }
            }
        }
        return null
    }

    fun calculate(input: SplitBillCalculationInput, validatePayment: Boolean = true): Result<SplitBillCalculationResult> {
        validateInput(input, validatePayment = validatePayment)?.let { err ->
            return Result.failure(IllegalArgumentException(err))
        }
        return Result.success(calculateUnvalidated(input))
    }

    fun calculateUnvalidated(input: SplitBillCalculationInput): SplitBillCalculationResult {
        val allocatedItemsByPerson = linkedMapOf<String, MutableList<SplitAllocatedItemDisplay>>()
        input.participants.forEach { p -> allocatedItemsByPerson[p.id] = mutableListOf() }

        input.lines.forEach { line ->
            val lineTotal = line.unitPrice * line.totalUnits.coerceAtLeast(0)
            val entries = input.participants.mapNotNull { p ->
                val share = line.shares[p.id] ?: 0.0
                if (share > 0.0001) p.id to share else null
            }
            if (entries.isEmpty()) return@forEach

            val weights = entries.map { (_, share) ->
                (share * 10_000.0).roundToLong().coerceAtLeast(1L)
            }
            val allocatedAmounts = allocateProportionally(lineTotal, weights)
            val isShared = entries.size > 1 || abs(entries.first().second - line.totalUnits.toDouble()) > 0.005

            entries.forEachIndexed { idx, (participantId, share) ->
                val list = allocatedItemsByPerson.getOrPut(participantId) { mutableListOf() }
                list.add(
                    SplitAllocatedItemDisplay(
                        lineId = line.lineId,
                        productId = line.productId,
                        kodeBarcode = line.kodeBarcode,
                        namaProduk = line.namaProduk,
                        satuan = line.satuan,
                        unitPrice = line.unitPrice,
                        originalPrice = line.originalPrice,
                        discountPerUnit = line.discountPerUnit,
                        fotoUrl = line.fotoUrl,
                        shareUnits = share,
                        shareLabel = formatShareUnits(share, line.satuan),
                        allocatedSubtotal = allocatedAmounts[idx],
                        isShared = isShared
                    )
                )
            }
        }

        val activeParticipants = input.participants.filter { p ->
            allocatedItemsByPerson[p.id]?.isNotEmpty() == true
        }
        val effectiveParticipants = activeParticipants.ifEmpty { input.participants }

        val personSubtotals = effectiveParticipants.map { p ->
            allocatedItemsByPerson[p.id]?.sumOf { it.allocatedSubtotal } ?: 0L
        }
        val itemsSubtotal = personSubtotals.sum()
        val effectiveOrderDiscount = input.orderDiscount.coerceIn(0L, itemsSubtotal)
        val effectiveServiceFee = input.serviceFee.coerceAtLeast(0L)
        val taxBase = (itemsSubtotal - effectiveOrderDiscount + effectiveServiceFee).coerceAtLeast(0L)
        val clampedTaxPercent = input.taxPercent.coerceIn(0.0, 100.0)
        val taxAmount = (taxBase * (clampedTaxPercent / 100.0)).roundToLong().coerceAtLeast(0L)
        val grandTotal = (taxBase + taxAmount).coerceAtLeast(0L)

        val discountShares = allocateProportionally(effectiveOrderDiscount, personSubtotals)
        val serviceShares = allocateProportionally(effectiveServiceFee, personSubtotals)
        val taxShares = allocateProportionally(taxAmount, personSubtotals)

        val preliminaryTotals = effectiveParticipants.indices.map { i ->
            (personSubtotals[i] - discountShares[i] + serviceShares[i] + taxShares[i]).coerceAtLeast(0L)
        }

        // Single-method proportional paid/change display vs Multi-method per person
        val singleEffectivePaid = if (input.paymentMode == SplitPaymentMode.SINGLE) {
            if (input.singlePaymentMethod.equals("Tunai", ignoreCase = true)) {
                input.singlePaidAmount.coerceAtLeast(0L)
            } else {
                grandTotal
            }
        } else {
            0L
        }

        val singlePaidShares = if (input.paymentMode == SplitPaymentMode.SINGLE) {
            allocateProportionally(singleEffectivePaid, preliminaryTotals)
        } else {
            emptyList()
        }

        val allocations = effectiveParticipants.mapIndexed { idx, p ->
            val items = allocatedItemsByPerson[p.id].orEmpty()
            val sub = personSubtotals[idx]
            val disc = discountShares[idx]
            val svc = serviceShares[idx]
            val tax = taxShares[idx]
            val finalTotal = preliminaryTotals[idx]

            val method = if (input.paymentMode == SplitPaymentMode.SINGLE) {
                input.singlePaymentMethod.ifBlank { "Tunai" }
            } else {
                p.method.ifBlank { "Tunai" }
            }
            val paid = if (input.paymentMode == SplitPaymentMode.SINGLE) {
                if (method.equals("Tunai", ignoreCase = true)) {
                    singlePaidShares.getOrElse(idx) { finalTotal }
                } else {
                    finalTotal
                }
            } else {
                if (method.equals("Tunai", ignoreCase = true)) p.paidAmount.coerceAtLeast(0L) else finalTotal
            }
            val change = if (method.equals("Tunai", ignoreCase = true)) {
                (paid - finalTotal).coerceAtLeast(0L)
            } else {
                0L
            }

            SplitPersonAllocation(
                participantId = p.id,
                name = p.name.trim().ifBlank { "Pemesan ${idx + 1}" },
                items = items,
                itemsSubtotal = sub,
                discountShare = disc,
                serviceShare = svc,
                taxShare = tax,
                finalTotal = finalTotal,
                paymentMethod = method,
                paidAmount = paid,
                changeAmount = change
            )
        }

        val totalPaid = if (input.paymentMode == SplitPaymentMode.SINGLE) {
            singleEffectivePaid
        } else {
            allocations.sumOf { it.paidAmount }
        }
        val totalChange = if (input.paymentMode == SplitPaymentMode.SINGLE) {
            if (input.singlePaymentMethod.equals("Tunai", ignoreCase = true)) {
                (singleEffectivePaid - grandTotal).coerceAtLeast(0L)
            } else {
                0L
            }
        } else {
            allocations.sumOf { it.changeAmount }
        }

        // Consolidate whole-unit inventory items for stock deduction & order JSON
        val groupedLines = linkedMapOf<String, MutableList<SplitOrderLine>>()
        input.lines.forEach { line ->
            groupedLines.getOrPut(line.productId) { mutableListOf() }.add(line)
        }
        val consolidatedCartItems = groupedLines.values.map { list ->
            val first = list.first()
            val qtySum = list.sumOf { it.totalUnits }
            val priceSum = list.sumOf { it.unitPrice * it.totalUnits }
            val discSum = list.sumOf { it.discountPerUnit * it.totalUnits }
            val avgUnitPrice = if (qtySum > 0) priceSum / qtySum else first.unitPrice
            val avgDiscUnit = if (qtySum > 0) discSum / qtySum else first.discountPerUnit
            CartItem(
                productId = first.productId,
                kodeBarcode = first.kodeBarcode,
                namaProduk = first.namaProduk,
                hargaJual = avgUnitPrice,
                qty = qtySum,
                satuan = first.satuan,
                fotoUrl = first.fotoUrl,
                hargaAsli = first.originalPrice,
                diskonPerUnit = avgDiscUnit,
                customSubtotal = if (qtySum * avgUnitPrice != priceSum) priceSum else null
            )
        }

        val splitPaymentParts = allocations.map { alloc ->
            val cartPartItems = alloc.items.map { item ->
                val roundedQty = item.shareUnits.roundToInt().coerceAtLeast(1)
                CartItem(
                    productId = item.productId,
                    kodeBarcode = item.kodeBarcode,
                    namaProduk = item.namaProduk,
                    hargaJual = item.unitPrice,
                    qty = roundedQty,
                    satuan = item.satuan,
                    fotoUrl = item.fotoUrl,
                    hargaAsli = item.originalPrice,
                    diskonPerUnit = item.discountPerUnit,
                    catatanKhusus = if (item.isShared) "Patungan ${item.shareLabel}" else "",
                    customSubtotal = item.allocatedSubtotal,
                    shareLabel = item.shareLabel
                )
            }
            SplitPaymentPart(
                payerName = alloc.name,
                method = alloc.paymentMethod,
                amount = alloc.finalTotal,
                paid = alloc.paidAmount,
                change = alloc.changeAmount,
                note = alloc.items.joinToString(", ") { "${it.shareLabel} ${it.namaProduk}" },
                items = cartPartItems,
                subtotalItems = alloc.itemsSubtotal,
                discountShare = alloc.discountShare,
                serviceShare = alloc.serviceShare,
                taxShare = alloc.taxShare
            )
        }

        val productDiscountTotal = input.lines.sumOf { it.discountPerUnit.coerceAtLeast(0L) * it.totalUnits }

        return SplitBillCalculationResult(
            allocations = allocations,
            itemsSubtotal = itemsSubtotal,
            productDiscountTotal = productDiscountTotal,
            orderDiscount = effectiveOrderDiscount,
            serviceFee = effectiveServiceFee,
            taxAmount = taxAmount,
            grandTotal = grandTotal,
            totalPaid = totalPaid,
            totalChange = totalChange,
            consolidatedCartItems = consolidatedCartItems,
            splitPaymentParts = splitPaymentParts,
            paymentMode = input.paymentMode,
            taxPercent = clampedTaxPercent
        )
    }
}
