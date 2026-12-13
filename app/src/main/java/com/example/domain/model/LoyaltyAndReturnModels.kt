package com.example.domain.model

import org.json.JSONArray
import org.json.JSONObject

enum class MemberTier(
    val label: String,
    val level: Int,
    val defaultMultiplier: Double,
    val defaultDiscountPercent: Int
) {
    REGULER("Reguler", 0, 1.0, 0),
    SILVER("Silver", 1, 1.25, 2),
    GOLD("Gold", 2, 1.5, 5),
    PLATINUM("Platinum", 3, 2.0, 10);

    companion object {
        fun fromRaw(raw: String): MemberTier {
            val clean = raw.trim().uppercase()
            return entries.firstOrNull {
                it.name == clean || it.label.uppercase() == clean
            } ?: REGULER
        }
    }
}

data class LoyaltyConfig(
    val enabled: Boolean = false,
    val earnStepRp: Long = 10_000L,
    val pointsPerStep: Int = 1,
    val redeemValuePerPointRp: Long = 100L,
    val silverMinSpendRp: Long = 500_000L,
    val goldMinSpendRp: Long = 2_000_000L,
    val platinumMinSpendRp: Long = 5_000_000L,
    val silverMultiplier: Double = 1.25,
    val goldMultiplier: Double = 1.5,
    val platinumMultiplier: Double = 2.0,
    val silverDiscountPercent: Int = 2,
    val goldDiscountPercent: Int = 5,
    val platinumDiscountPercent: Int = 10
)

data class PromoVoucher(
    val id: String,
    val code: String,
    val name: String,
    val discountType: String = TYPE_PERCENT, // "PERCENT" or "NOMINAL"
    val discountValue: Long = 0L,
    val minPurchase: Long = 0L,
    val maxDiscount: Long = 0L,
    val quota: Int = 0, // 0 = tidak terbatas
    val usedCount: Int = 0,
    val expiryDate: String = "", // yyyy-MM-dd (opsional)
    val minTier: String = MemberTier.REGULER.name,
    val active: Boolean = true,
    val updatedAtMs: Long = System.currentTimeMillis()
) {
    val normalizedCode: String get() = code.trim().uppercase()

    val remainingQuota: Int?
        get() = if (quota <= 0) null else (quota - usedCount).coerceAtLeast(0)

    fun isExhausted(): Boolean = quota > 0 && usedCount >= quota

    companion object {
        const val TYPE_PERCENT = "PERCENT"
        const val TYPE_NOMINAL = "NOMINAL"
    }
}

data class VoucherValidationResult(
    val valid: Boolean,
    val discountAmount: Long = 0L,
    val errorMessage: String = ""
)

object LoyaltyCalculator {

    fun resolveMemberTier(
        totalBelanja: Long,
        tierOverride: String = "",
        config: LoyaltyConfig = LoyaltyConfig()
    ): MemberTier {
        if (tierOverride.isNotBlank()) {
            val overridden = MemberTier.entries.firstOrNull {
                it.name.equals(tierOverride.trim(), ignoreCase = true) ||
                    it.label.equals(tierOverride.trim(), ignoreCase = true)
            }
            if (overridden != null) return overridden
        }
        val spend = totalBelanja.coerceAtLeast(0L)
        return when {
            spend >= config.platinumMinSpendRp.coerceAtLeast(1L) -> MemberTier.PLATINUM
            spend >= config.goldMinSpendRp.coerceAtLeast(1L) -> MemberTier.GOLD
            spend >= config.silverMinSpendRp.coerceAtLeast(1L) -> MemberTier.SILVER
            else -> MemberTier.REGULER
        }
    }

    fun nextTierThreshold(current: MemberTier, config: LoyaltyConfig): Pair<MemberTier, Long>? {
        return when (current) {
            MemberTier.REGULER -> MemberTier.SILVER to config.silverMinSpendRp
            MemberTier.SILVER -> MemberTier.GOLD to config.goldMinSpendRp
            MemberTier.GOLD -> MemberTier.PLATINUM to config.platinumMinSpendRp
            MemberTier.PLATINUM -> null
        }
    }

    fun multiplierForTier(tier: MemberTier, config: LoyaltyConfig): Double = when (tier) {
        MemberTier.REGULER -> 1.0
        MemberTier.SILVER -> config.silverMultiplier.coerceAtLeast(1.0)
        MemberTier.GOLD -> config.goldMultiplier.coerceAtLeast(1.0)
        MemberTier.PLATINUM -> config.platinumMultiplier.coerceAtLeast(1.0)
    }

    fun discountPercentForTier(tier: MemberTier, config: LoyaltyConfig): Int = when (tier) {
        MemberTier.REGULER -> 0
        MemberTier.SILVER -> config.silverDiscountPercent.coerceIn(0, 50)
        MemberTier.GOLD -> config.goldDiscountPercent.coerceIn(0, 50)
        MemberTier.PLATINUM -> config.platinumDiscountPercent.coerceIn(0, 50)
    }

    fun computeMemberTierDiscount(
        subtotal: Long,
        tier: MemberTier,
        config: LoyaltyConfig
    ): Long {
        if (!config.enabled || subtotal <= 0L) return 0L
        val pct = discountPercentForTier(tier, config)
        if (pct <= 0) return 0L
        return ((subtotal * pct) / 100L).coerceIn(0L, subtotal)
    }

    fun computeEarnedPoints(
        netTransactionAmount: Long,
        tier: MemberTier,
        config: LoyaltyConfig
    ): Int {
        if (!config.enabled || netTransactionAmount <= 0L) return 0
        val step = config.earnStepRp.coerceAtLeast(1L)
        val perStep = config.pointsPerStep.coerceAtLeast(0)
        if (perStep == 0) return 0
        val baseSteps = netTransactionAmount / step
        if (baseSteps <= 0L) return 0
        val multiplier = multiplierForTier(tier, config)
        return kotlin.math.floor(baseSteps * perStep * multiplier).toInt().coerceAtLeast(0)
    }

    fun computePointRedemption(
        requestedPoints: Int,
        availablePoints: Int,
        maxDiscountableRp: Long,
        config: LoyaltyConfig
    ): Pair<Int, Long> {
        if (!config.enabled || requestedPoints <= 0 || availablePoints <= 0 || maxDiscountableRp <= 0L) {
            return 0 to 0L
        }
        val valuePerPoint = config.redeemValuePerPointRp.coerceAtLeast(1L)
        val maxPointsByAmount = (maxDiscountableRp / valuePerPoint).toInt()
            .let { floorPts ->
                if (floorPts * valuePerPoint < maxDiscountableRp && availablePoints > floorPts) {
                    floorPts
                } else {
                    floorPts
                }
            }
        val cappedPoints = minOf(requestedPoints, availablePoints, maxPointsByAmount).coerceAtLeast(0)
        val discountRp = (cappedPoints.toLong() * valuePerPoint).coerceIn(0L, maxDiscountableRp)
        return cappedPoints to discountRp
    }

    fun validateAndComputeVoucher(
        voucher: PromoVoucher,
        subtotal: Long,
        customerTier: MemberTier,
        todayIso: String
    ): VoucherValidationResult {
        if (!voucher.active) {
            return VoucherValidationResult(false, 0L, "Voucher ${voucher.normalizedCode} sedang nonaktif.")
        }
        if (voucher.isExhausted()) {
            return VoucherValidationResult(false, 0L, "Kuota voucher ${voucher.normalizedCode} sudah habis.")
        }
        val cleanExpiry = voucher.expiryDate.trim().take(10)
        if (cleanExpiry.length == 10 && todayIso.length >= 10 && cleanExpiry < todayIso.take(10)) {
            return VoucherValidationResult(false, 0L, "Voucher ${voucher.normalizedCode} sudah kedaluwarsa ($cleanExpiry).")
        }
        val requiredTier = MemberTier.fromRaw(voucher.minTier)
        if (customerTier.level < requiredTier.level) {
            return VoucherValidationResult(
                false,
                0L,
                "Voucher ini khusus member minimal ${requiredTier.label}."
            )
        }
        if (subtotal < voucher.minPurchase.coerceAtLeast(0L)) {
            return VoucherValidationResult(
                false,
                0L,
                "Minimal belanja untuk voucher ini Rp ${voucher.minPurchase}."
            )
        }
        if (subtotal <= 0L || voucher.discountValue <= 0L) {
            return VoucherValidationResult(false, 0L, "Nominal voucher tidak valid.")
        }
        val rawDiscount = if (voucher.discountType.equals(PromoVoucher.TYPE_NOMINAL, ignoreCase = true)) {
            voucher.discountValue
        } else {
            val pct = voucher.discountValue.coerceIn(0L, 100L)
            val pctDiscount = (subtotal * pct) / 100L
            if (voucher.maxDiscount > 0L) minOf(pctDiscount, voucher.maxDiscount) else pctDiscount
        }
        val finalDiscount = rawDiscount.coerceIn(0L, subtotal)
        return VoucherValidationResult(
            valid = finalDiscount > 0L,
            discountAmount = finalDiscount,
            errorMessage = if (finalDiscount > 0L) "" else "Diskon voucher bernilai Rp 0."
        )
    }
}

enum class ReturnResolutionMode(val label: String, val shortLabel: String) {
    REFUND_CASH("Refund Tunai / Transfer", "Refund"),
    STORE_CREDIT("Saldo Kredit Pelanggan", "Saldo Kredit"),
    EXCHANGE_GOODS("Tukar Barang", "Tukar Barang");

    companion object {
        fun fromRaw(raw: String): ReturnResolutionMode {
            val clean = raw.trim().uppercase()
            return entries.firstOrNull {
                it.name == clean || it.label.equals(raw.trim(), ignoreCase = true)
            } ?: REFUND_CASH
        }
    }
}

data class ReturnedLineItem(
    val productId: String,
    val namaProduk: String,
    val hargaSatuan: Long,
    val qty: Int,
    val satuan: String = "pcs",
    val restoreStock: Boolean = true,
    val kondisi: String = "Layak Jual"
) {
    val subtotal: Long get() = hargaSatuan.coerceAtLeast(0L) * qty.coerceAtLeast(0)
}

data class SalesReturnRecord(
    val id: String,
    val transactionId: String,
    val customerId: String? = null,
    val customerName: String = "",
    val customerPhone: String = "",
    val tanggal: String,
    val waktu: String,
    val kasir: String,
    val resolutionMode: String = ReturnResolutionMode.REFUND_CASH.name,
    val paymentMethod: String = "Tunai", // Tunai, Non-Tunai, Saldo, Tukar
    val alasan: String = "",
    val catatan: String = "",
    val returnedItemsJson: String = "[]",
    val exchangeItemsJson: String = "[]",
    val totalReturnValue: Long = 0L,
    val totalExchangeValue: Long = 0L,
    val netAdjustmentAmount: Long = 0L, // >0: pelanggan tambah bayar, <0: toko kembalikan selisih
    val stockRestoredCount: Int = 0,
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis()
) {
    fun parseReturnedItems(): List<ReturnedLineItem> = ReturnJsonCodec.decodeReturnedItems(returnedItemsJson)
    fun parseExchangeItems(): List<CartItem> = ReturnJsonCodec.decodeExchangeItems(exchangeItemsJson)
    fun modeEnum(): ReturnResolutionMode = ReturnResolutionMode.fromRaw(resolutionMode)
}

object ReturnCalculator {

    fun computeRemainingReturnableByProduct(
        purchasedItems: List<CartItem>,
        previousReturnedItems: List<ReturnedLineItem>
    ): Map<String, Int> {
        val boughtById = linkedMapOf<String, Int>()
        purchasedItems.forEach { item ->
            boughtById[item.productId] = (boughtById[item.productId] ?: 0) + item.qty.coerceAtLeast(0)
        }
        val returnedById = mutableMapOf<String, Int>()
        previousReturnedItems.forEach { ret ->
            returnedById[ret.productId] = (returnedById[ret.productId] ?: 0) + ret.qty.coerceAtLeast(0)
        }
        return boughtById.mapValues { (productId, boughtQty) ->
            (boughtQty - (returnedById[productId] ?: 0)).coerceAtLeast(0)
        }
    }

    /**
     * Returns net settlement difference for EXCHANGE_GOODS:
     * positive -> customer pays extra, negative -> store refunds/credits difference, 0 -> even.
     */
    fun computeExchangeNetDifference(
        totalReturnValue: Long,
        totalExchangeValue: Long
    ): Long = totalExchangeValue.coerceAtLeast(0L) - totalReturnValue.coerceAtLeast(0L)
}

object ReturnJsonCodec {

    fun encodeReturnedItems(items: List<ReturnedLineItem>): String {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("productId", item.productId)
                    put("namaProduk", item.namaProduk)
                    put("hargaSatuan", item.hargaSatuan)
                    put("qty", item.qty)
                    put("satuan", item.satuan)
                    put("restoreStock", item.restoreStock)
                    put("kondisi", item.kondisi)
                }
            )
        }
        return arr.toString()
    }

    fun decodeReturnedItems(rawJson: String): List<ReturnedLineItem> {
        val clean = rawJson.trim()
        if (!clean.startsWith("[")) return emptyList()
        return try {
            val arr = JSONArray(clean)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        ReturnedLineItem(
                            productId = o.optString("productId", ""),
                            namaProduk = o.optString("namaProduk", ""),
                            hargaSatuan = o.optLong("hargaSatuan", 0L),
                            qty = o.optInt("qty", 1),
                            satuan = o.optString("satuan", "pcs"),
                            restoreStock = o.optBoolean("restoreStock", true),
                            kondisi = o.optString("kondisi", "Layak Jual")
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun encodeExchangeItems(items: List<CartItem>): String {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("productId", item.productId)
                    put("kodeBarcode", item.kodeBarcode)
                    put("namaProduk", item.namaProduk)
                    put("hargaJual", item.hargaJual)
                    put("qty", item.qty)
                    put("satuan", item.satuan)
                    put("fotoUrl", item.fotoUrl)
                }
            )
        }
        return arr.toString()
    }

    fun decodeExchangeItems(rawJson: String): List<CartItem> {
        val clean = rawJson.trim()
        if (!clean.startsWith("[")) return emptyList()
        return try {
            val arr = JSONArray(clean)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        CartItem(
                            productId = o.optString("productId", ""),
                            kodeBarcode = o.optString("kodeBarcode", ""),
                            namaProduk = o.optString("namaProduk", ""),
                            hargaJual = o.optLong("hargaJual", 0L),
                            qty = o.optInt("qty", 1),
                            satuan = o.optString("satuan", "pcs"),
                            fotoUrl = o.optString("fotoUrl", "")
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }
}
