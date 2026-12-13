package com.example.domain.model

import org.json.JSONArray
import org.json.JSONObject

data class UserAccount(
    val id: String,
    val nama: String,
    val username: String,
    val password: String,
    val role: String, // "Admin" or "Kasir"
    val email: String = "",
    val fotoUrl: String = "",
    val noTelepon: String = "",
    val tokenKasir: String = "",
    val statusAkun: String = "ACTIVE", // "ACTIVE" | "SUSPENDED" | "BLOCKED"
    val activeDevicePhone: String = "", // Canonical 628... bound 1:1
    val sessionToken: String = ""
) {
    val isAdmin: Boolean get() = role.equals("Admin", ignoreCase = true) || role.equals("Owner", ignoreCase = true)
    val isOwner: Boolean get() = isAdmin
    val isBlocked: Boolean get() = !statusAkun.equals("ACTIVE", ignoreCase = true)
    val isBoundToDevice: Boolean get() = activeDevicePhone.isNotBlank()
}

object EmailNormalizer {
    private val EMAIL_REGEX = Regex("^[a-z0-9._%+\\-]+@[a-z0-9.\\-]+\\.[a-z]{2,}$")

    fun normalizeStrict(raw: String): String {
        val cleaned = raw.trim().replace(Regex("\\s+"), "").lowercase()
        return if (cleaned.isNotBlank() && EMAIL_REGEX.matches(cleaned)) cleaned else ""
    }

    fun isValidEmail(raw: String): Boolean = normalizeStrict(raw).isNotBlank()
}

object PhoneNormalizer {
    /**
     * Normalizes Indonesian mobile numbers consistently to `628xxxxxxxxxx` (11-15 digits)
     * for 1-phone-per-account checks and database storage. Returns "" when invalid.
     */
    fun normalize628(raw: String): String {
        val digits = raw.filter { it.isDigit() }
        if (digits.isEmpty()) return ""
        val normalized = when {
            digits.startsWith("6208") -> "62" + digits.drop(3)
            digits.startsWith("628") -> digits
            digits.startsWith("08") -> "62" + digits.drop(1)
            digits.startsWith("8") -> "62$digits"
            else -> return ""
        }
        return if (normalized.startsWith("628") && normalized.length in 11..15) normalized else ""
    }

    /**
     * Converts any valid Indonesian mobile number into `08xxxxxxxxxx` (10-14 digits)
     * required by Coin Server RPCs. Returns null when invalid.
     */
    fun normalize08OrNull(raw: String): String? {
        val norm628 = normalize628(raw)
        if (norm628.isBlank()) return null
        return "0" + norm628.drop(2)
    }

    fun isValidIndonesianPhone(raw: String): Boolean = normalize628(raw).isNotBlank()
}

data class CustomItemHistory(
    val id: String,
    val namaProduk: String,
    val satuan: String = "pcs",
    val hargaTerakhir: Long = 0L,
    val usageCount: Int = 1,
    val lastUsedAtMs: Long = System.currentTimeMillis()
)

data class Product(
    val id: String,
    val kodeBarcode: String,
    val namaProduk: String,
    val kategori: String,
    val hargaBeli: Long,
    val hargaJual: Long,
    val stok: Int,
    val satuan: String = "pcs",
    val fotoUrl: String = "",
    val expiredDate: String = "" // yyyy-MM-dd (opsional)
) {
    val isUnlimitedStock: Boolean get() = stok == UNLIMITED_STOCK || stok < 0

    fun displayStock(includeUnit: Boolean = true): String {
        return when {
            isUnlimitedStock -> "Tak Terbatas"
            includeUnit -> "$stok $satuan"
            else -> stok.toString()
        }
    }

    companion object {
        const val UNLIMITED_STOCK = -1
    }
}

enum class ProductExpiryState {
    NONE,
    EXPIRED,
    NEAR_EXPIRY,
    WARNING,
    SAFE
}

fun computeExpiryDaysRemaining(expiredDateIso: String, todayDateIso: String): Int? {
    val clean = expiredDateIso.trim()
    if (clean.length < 10) return null
    return try {
        val fmt = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).apply {
            isLenient = false
        }
        val exp = fmt.parse(clean.take(10)) ?: return null
        val today = fmt.parse(todayDateIso.take(10)) ?: return null
        ((exp.time - today.time) / 86_400_000L).toInt()
    } catch (_: Exception) {
        null
    }
}

fun resolveProductExpiryState(daysRemaining: Int?): ProductExpiryState = when {
    daysRemaining == null -> ProductExpiryState.NONE
    daysRemaining < 0 -> ProductExpiryState.EXPIRED
    daysRemaining <= 7 -> ProductExpiryState.NEAR_EXPIRY
    daysRemaining <= 30 -> ProductExpiryState.WARNING
    else -> ProductExpiryState.SAFE
}

data class SplitPaymentPart(
    val payerName: String,
    val method: String, // "Tunai", "QRIS", "Transfer", "Debit", or "Non-Tunai"
    val amount: Long,
    val paid: Long,
    val change: Long = (paid - amount).coerceAtLeast(0L),
    val note: String = "",
    val items: List<CartItem> = emptyList(),
    val subtotalItems: Long = amount,
    val discountShare: Long = 0L,
    val serviceShare: Long = 0L,
    val taxShare: Long = 0L
)

data class SplitOrderMeta(
    val paymentMode: String = "SINGLE",
    val orderDiscount: Long = 0L,
    val serviceFee: Long = 0L,
    val taxAmount: Long = 0L,
    val taxPercent: Double = 0.0,
    val serviceLabel: String = "Biaya Layanan",
    val taxLabel: String = "Pajak"
)

const val RECEIPT_PROMO_FOOTER = "create by aplikasi Kasir KU"

fun sanitizeDefaultOwnerName(rawName: String): String {
    val trimmed = rawName.trim()
    return if (
        trimmed.equals("Owner", ignoreCase = true) ||
        trimmed.equals("Owner Demo", ignoreCase = true) ||
        trimmed.equals("Owner / Admin", ignoreCase = true) ||
        trimmed.equals("Admin", ignoreCase = true)
    ) "" else trimmed
}
val QUICK_CASH_NOMINALS = listOf(5_000L, 10_000L, 20_000L, 50_000L, 100_000L)

fun addQuickCashNominal(currentText: String, nominal: Long): String {
    val current = currentText.filter { it.isDigit() }.toLongOrNull() ?: 0L
    return (current + nominal.coerceAtLeast(0L)).toString()
}

data class CartItem(
    val productId: String,
    val kodeBarcode: String,
    val namaProduk: String,
    val hargaJual: Long,
    val qty: Int,
    val satuan: String = "pcs",
    val fotoUrl: String = "",
    val hargaAsli: Long = hargaJual,
    val diskonPerUnit: Long = 0L,
    val catatanKhusus: String = "",
    val customSubtotal: Long? = null,
    val shareLabel: String = ""
) {
    val subtotal: Long get() = customSubtotal ?: (hargaJual * qty)
    val diskonSubtotal: Long get() = diskonPerUnit.coerceAtLeast(0L) * qty
    val displayQtyLabel: String get() = shareLabel.ifBlank { "${qty}x" }
}

data class Customer(
    val id: String,
    val nama: String,
    val noTelepon: String = "",
    val alamat: String = "",
    val catatan: String = "",
    val totalTransaksi: Int = 0,
    val totalBelanja: Long = 0L,
    val totalHutang: Long = 0L,
    val loyaltyPoints: Int = 0,
    val creditBalance: Long = 0L,
    val tierOverride: String = "",
    val updatedAtMs: Long = System.currentTimeMillis(),
    val pendingSync: Boolean = false
)

enum class PaymentOrderMode(val label: String) {
    BAYAR_LANGSUNG("Bayar Langsung"),
    BUAT_PESANAN("Buat Pesanan"),
    HARGA_KHUSUS("Harga Khusus"),
    HUTANG("Hutang"),
    GABUNGKAN_PESANAN("Gabungkan Pesanan")
}

data class TransactionRecord(
    val idTransaksi: String,
    val tanggal: String,       // yyyy-MM-dd
    val waktu: String,         // HH:mm
    val kasir: String,
    val metodePesanan: String, // "Bayar Langsung", "Harga Khusus", "Hutang", "Buat Pesanan", "Gabungkan Pesanan", "Bayar Terpisah (1 Struk)"
    val metodeBayar: String,   // "Tunai", "Non-Tunai", or "-"
    val totalHarga: Long,
    val bayar: Long,
    val kembalian: Long,
    val status: String,        // "Selesai", "Pending", "Hutang", "Digabung"
    val detailItemJson: String, // JSON object/array holding items, discounts, customerName, specialPriceLabel, splitPayments
    val customerId: String? = null
) {
    fun parseCustomerName(): String {
        return try {
            val trimmed = detailItemJson.trim()
            if (trimmed.startsWith("{")) {
                JSONObject(trimmed).optString("customer", "")
            } else {
                ""
            }
        } catch (_: Exception) {
            ""
        }
    }

    fun parseCustomerPhone(): String {
        return try {
            val trimmed = detailItemJson.trim()
            if (trimmed.startsWith("{")) {
                JSONObject(trimmed).optString("customerPhone", "")
            } else {
                ""
            }
        } catch (_: Exception) {
            ""
        }
    }

    fun parseCustomerNote(): String {
        return try {
            val trimmed = detailItemJson.trim()
            if (trimmed.startsWith("{")) {
                JSONObject(trimmed).optString("customerNote", "")
            } else {
                ""
            }
        } catch (_: Exception) {
            ""
        }
    }

    fun parseTotalDiscount(): Long {
        return try {
            val trimmed = detailItemJson.trim()
            if (trimmed.startsWith("{")) {
                val obj = JSONObject(trimmed)
                if (obj.has("totalDiskon")) {
                    return obj.optLong("totalDiskon", 0L).coerceAtLeast(0L)
                }
            }
            parseItems().sumOf { it.diskonSubtotal }
        } catch (_: Exception) {
            parseItems().sumOf { it.diskonSubtotal }
        }
    }

    fun parseSpecialPriceLabel(): String {
        return try {
            val trimmed = detailItemJson.trim()
            if (trimmed.startsWith("{")) {
                JSONObject(trimmed).optString("specialPriceLabel", "")
            } else {
                ""
            }
        } catch (_: Exception) {
            ""
        }
    }

    fun parseSplitPayments(): List<SplitPaymentPart> {
        return try {
            val trimmed = detailItemJson.trim()
            if (!trimmed.startsWith("{")) return emptyList()
            val array = JSONObject(trimmed).optJSONArray("splitPayments") ?: return emptyList()
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val amount = obj.optLong("amount", 0L)
                    val paid = obj.optLong("paid", amount)
                    val change = obj.optLong("change", (paid - amount).coerceAtLeast(0L))
                    val spItemsArr = obj.optJSONArray("items")
                    val spItems = if (spItemsArr != null) parseCartItemsArray(spItemsArr) else emptyList()
                    add(
                        SplitPaymentPart(
                            payerName = obj.optString("payerName", "Pemesan ${i + 1}"),
                            method = obj.optString("method", "Tunai").ifBlank { "Tunai" },
                            amount = amount,
                            paid = paid,
                            change = change,
                            note = obj.optString("note", ""),
                            items = spItems,
                            subtotalItems = if (obj.has("subtotalItems")) obj.optLong("subtotalItems", amount) else amount,
                            discountShare = obj.optLong("discountShare", 0L).coerceAtLeast(0L),
                            serviceShare = obj.optLong("serviceShare", 0L).coerceAtLeast(0L),
                            taxShare = obj.optLong("taxShare", 0L).coerceAtLeast(0L)
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun parseSplitOrderMeta(): SplitOrderMeta {
        return try {
            val trimmed = detailItemJson.trim()
            if (!trimmed.startsWith("{")) return SplitOrderMeta()
            val obj = JSONObject(trimmed)
            SplitOrderMeta(
                paymentMode = obj.optString("splitPaymentMode", "SINGLE").ifBlank { "SINGLE" },
                orderDiscount = obj.optLong("splitOrderDiscount", 0L).coerceAtLeast(0L),
                serviceFee = obj.optLong("splitServiceFee", 0L).coerceAtLeast(0L),
                taxAmount = obj.optLong("splitTaxAmount", 0L).coerceAtLeast(0L),
                taxPercent = obj.optDouble("splitTaxPercent", 0.0).coerceAtLeast(0.0),
                serviceLabel = obj.optString("splitServiceLabel", "Biaya Layanan").ifBlank { "Biaya Layanan" },
                taxLabel = obj.optString("splitTaxLabel", "Pajak").ifBlank { "Pajak" }
            )
        } catch (_: Exception) {
            SplitOrderMeta()
        }
    }

    fun parseVoucherCode(): String = try {
        val trimmed = detailItemJson.trim()
        if (trimmed.startsWith("{")) JSONObject(trimmed).optString("voucherCode", "") else ""
    } catch (_: Exception) { "" }

    fun parseVoucherDiscount(): Long = try {
        val trimmed = detailItemJson.trim()
        if (trimmed.startsWith("{")) JSONObject(trimmed).optLong("voucherDiscount", 0L).coerceAtLeast(0L) else 0L
    } catch (_: Exception) { 0L }

    fun parseMemberTierName(): String = try {
        val trimmed = detailItemJson.trim()
        if (trimmed.startsWith("{")) JSONObject(trimmed).optString("memberTierName", "") else ""
    } catch (_: Exception) { "" }

    fun parseMemberTierDiscount(): Long = try {
        val trimmed = detailItemJson.trim()
        if (trimmed.startsWith("{")) JSONObject(trimmed).optLong("memberTierDiscount", 0L).coerceAtLeast(0L) else 0L
    } catch (_: Exception) { 0L }

    fun parsePointsEarned(): Int = try {
        val trimmed = detailItemJson.trim()
        if (trimmed.startsWith("{")) JSONObject(trimmed).optInt("pointsEarned", 0).coerceAtLeast(0) else 0
    } catch (_: Exception) { 0 }

    fun parsePointsRedeemed(): Int = try {
        val trimmed = detailItemJson.trim()
        if (trimmed.startsWith("{")) JSONObject(trimmed).optInt("pointsRedeemed", 0).coerceAtLeast(0) else 0
    } catch (_: Exception) { 0 }

    fun parsePointsDiscount(): Long = try {
        val trimmed = detailItemJson.trim()
        if (trimmed.startsWith("{")) JSONObject(trimmed).optLong("pointsDiscount", 0L).coerceAtLeast(0L) else 0L
    } catch (_: Exception) { 0L }

    fun parseCreditUsed(): Long = try {
        val trimmed = detailItemJson.trim()
        if (trimmed.startsWith("{")) JSONObject(trimmed).optLong("creditUsed", 0L).coerceAtLeast(0L) else 0L
    } catch (_: Exception) { 0L }

    fun parseItems(): List<CartItem> {
        return try {
            val trimmed = detailItemJson.trim()
            val array = when {
                trimmed.startsWith("{") -> JSONObject(trimmed).optJSONArray("items") ?: JSONArray()
                trimmed.startsWith("[") -> JSONArray(trimmed)
                else -> JSONArray()
            }
            parseCartItemsArray(array)
        } catch (_: Exception) {
            emptyList()
        }
    }

    companion object {
        private fun parseCartItemsArray(array: JSONArray): List<CartItem> = buildList {
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val hargaJual = obj.optLong("hargaJual", 0L)
                val hargaAsli = if (obj.has("hargaAsli")) obj.optLong("hargaAsli", hargaJual) else hargaJual
                val diskonPerUnit = obj.optLong("diskonPerUnit", 0L).coerceAtLeast(0L)
                val customSubtotal = if (obj.has("customSubtotal")) obj.optLong("customSubtotal", -1L).takeIf { it >= 0L } else null
                add(
                    CartItem(
                        productId = obj.optString("productId", ""),
                        kodeBarcode = obj.optString("kodeBarcode", ""),
                        namaProduk = obj.optString("namaProduk", ""),
                        hargaJual = hargaJual,
                        qty = obj.optInt("qty", 1),
                        satuan = obj.optString("satuan", "pcs"),
                        fotoUrl = obj.optString("fotoUrl", ""),
                        hargaAsli = hargaAsli,
                        diskonPerUnit = diskonPerUnit,
                        catatanKhusus = obj.optString("catatanKhusus", ""),
                        customSubtotal = customSubtotal,
                        shareLabel = obj.optString("shareLabel", "")
                    )
                )
            }
        }

        private fun encodeCartItemJson(item: CartItem): JSONObject = JSONObject().apply {
            put("productId", item.productId)
            put("kodeBarcode", item.kodeBarcode)
            put("namaProduk", item.namaProduk)
            put("hargaJual", item.hargaJual)
            put("qty", item.qty)
            put("satuan", item.satuan)
            put("fotoUrl", item.fotoUrl)
            if (item.hargaAsli != item.hargaJual || item.diskonPerUnit > 0L) {
                put("hargaAsli", item.hargaAsli)
            }
            if (item.diskonPerUnit > 0L) {
                put("diskonPerUnit", item.diskonPerUnit)
            }
            if (item.catatanKhusus.isNotBlank()) {
                put("catatanKhusus", item.catatanKhusus)
            }
            if (item.customSubtotal != null) {
                put("customSubtotal", item.customSubtotal)
            }
            if (item.shareLabel.isNotBlank()) {
                put("shareLabel", item.shareLabel)
            }
        }

        fun encodeDetailJson(
            items: List<CartItem>,
            customerName: String = "",
            customerPhone: String = "",
            splitPayments: List<SplitPaymentPart> = emptyList(),
            specialPriceLabel: String = "",
            totalDiscountOverride: Long? = null,
            splitPaymentMode: String = "",
            splitOrderDiscount: Long = 0L,
            splitServiceFee: Long = 0L,
            splitTaxAmount: Long = 0L,
            splitTaxPercent: Double = 0.0,
            splitServiceLabel: String = "",
            splitTaxLabel: String = "",
            customerNote: String = "",
            voucherCode: String = "",
            voucherDiscount: Long = 0L,
            memberTierName: String = "",
            memberTierDiscount: Long = 0L,
            pointsEarned: Int = 0,
            pointsRedeemed: Int = 0,
            pointsDiscount: Long = 0L,
            creditUsed: Long = 0L
        ): String {
            val itemsArray = JSONArray()
            items.forEach { item -> itemsArray.put(encodeCartItemJson(item)) }
            val computedDiscount = (totalDiscountOverride ?: (
                items.sumOf { it.diskonSubtotal } +
                    splitOrderDiscount +
                    voucherDiscount.coerceAtLeast(0L) +
                    memberTierDiscount.coerceAtLeast(0L) +
                    pointsDiscount.coerceAtLeast(0L)
                )).coerceAtLeast(0L)
            return JSONObject().apply {
                if (customerName.isNotBlank()) put("customer", customerName.trim())
                if (customerPhone.isNotBlank()) put("customerPhone", customerPhone.trim())
                if (customerNote.isNotBlank()) put("customerNote", customerNote.trim())
                if (specialPriceLabel.isNotBlank()) put("specialPriceLabel", specialPriceLabel.trim())
                if (computedDiscount > 0L) put("totalDiskon", computedDiscount)
                if (splitPaymentMode.isNotBlank()) put("splitPaymentMode", splitPaymentMode)
                if (splitOrderDiscount > 0L) put("splitOrderDiscount", splitOrderDiscount)
                if (splitServiceFee > 0L) put("splitServiceFee", splitServiceFee)
                if (splitTaxAmount > 0L) put("splitTaxAmount", splitTaxAmount)
                if (splitTaxPercent > 0.0) put("splitTaxPercent", splitTaxPercent)
                if (splitServiceLabel.isNotBlank() && splitServiceFee > 0L) put("splitServiceLabel", splitServiceLabel.trim())
                if (splitTaxLabel.isNotBlank() && splitTaxAmount > 0L) put("splitTaxLabel", splitTaxLabel.trim())
                if (voucherCode.isNotBlank()) put("voucherCode", voucherCode.trim().uppercase())
                if (voucherDiscount > 0L) put("voucherDiscount", voucherDiscount)
                if (memberTierName.isNotBlank()) put("memberTierName", memberTierName.trim())
                if (memberTierDiscount > 0L) put("memberTierDiscount", memberTierDiscount)
                if (pointsEarned > 0) put("pointsEarned", pointsEarned)
                if (pointsRedeemed > 0) put("pointsRedeemed", pointsRedeemed)
                if (pointsDiscount > 0L) put("pointsDiscount", pointsDiscount)
                if (creditUsed > 0L) put("creditUsed", creditUsed)
                put("items", itemsArray)
                if (splitPayments.isNotEmpty()) {
                    val splitArray = JSONArray()
                    splitPayments.forEach { sp ->
                        splitArray.put(
                            JSONObject().apply {
                                put("payerName", sp.payerName.trim())
                                put("method", sp.method)
                                put("amount", sp.amount)
                                put("paid", sp.paid)
                                put("change", sp.change)
                                if (sp.subtotalItems != sp.amount) put("subtotalItems", sp.subtotalItems)
                                if (sp.discountShare > 0L) put("discountShare", sp.discountShare)
                                if (sp.serviceShare > 0L) put("serviceShare", sp.serviceShare)
                                if (sp.taxShare > 0L) put("taxShare", sp.taxShare)
                                if (sp.note.isNotBlank()) put("note", sp.note.trim())
                                if (sp.items.isNotEmpty()) {
                                    val spItemsArr = JSONArray()
                                    sp.items.forEach { spItem -> spItemsArr.put(encodeCartItemJson(spItem)) }
                                    put("items", spItemsArr)
                                }
                            }
                        )
                    }
                    put("splitPayments", splitArray)
                }
            }.toString()
        }
    }
}

data class CashFlowRecord(
    val idKas: String,
    val tanggal: String,         // yyyy-MM-dd
    val waktu: String,           // HH:mm
    val jenisTransaksi: String,  // "Masuk" or "Keluar"
    val metode: String,          // "Tunai" or "Non-Tunai"
    val nominal: Long,
    val keterangan: String,
    val inputOleh: String
)

data class OrderAdjustmentSummary(
    val netSubtotal: Long,
    val serviceFee: Long,
    val serviceLabel: String,
    val taxAmount: Long,
    val taxPercent: Double,
    val taxLabel: String,
    val grandTotal: Long
)

data class StoreSettings(
    val namaWarung: String = "Warung Kasir KU",
    val alamat: String = "",
    val noTelepon: String = "",
    val catatanStruk: String = "Terima kasih telah berbelanja!",
    val logoUrl: String = "",
    val printerModul: String = "v1",         // "v1" or "v2"
    val printerTipe: String = "Bluetooth",   // "Bluetooth" or "Thermal USB"
    val kertasUkuran: String = "58mm",       // "58mm" or "80mm"
    val tampilAlamat: Boolean = true,
    val tampilTelp: Boolean = true,
    val tampilLogo: Boolean = true,
    val printerAddress: String = "",
    val printerName: String = "",
    val waStoreNumber: String = "",
    val waPreferBusiness: Boolean = false,
    val serviceFeeEnabled: Boolean = false,
    val serviceFeeName: String = "Biaya Layanan",
    val serviceFeeType: String = "NOMINAL",  // "NOMINAL" or "PERCENT"
    val serviceFeeValue: Long = 0L,
    val taxEnabled: Boolean = false,
    val taxName: String = "Pajak",
    val taxPercent: Double = 0.0
) {
    fun computeServiceFee(netSubtotal: Long): Long {
        if (!serviceFeeEnabled || netSubtotal <= 0L || serviceFeeValue <= 0L) return 0L
        return if (serviceFeeType.equals("PERCENT", ignoreCase = true)) {
            ((netSubtotal * serviceFeeValue.coerceIn(0L, 100L)) / 100.0).toLong().coerceAtLeast(0L)
        } else {
            serviceFeeValue.coerceAtLeast(0L)
        }
    }

    fun computeOrderAdjustments(netSubtotal: Long): OrderAdjustmentSummary {
        val safeSub = netSubtotal.coerceAtLeast(0L)
        val svc = if (safeSub > 0L) computeServiceFee(safeSub) else 0L
        val clampedTax = if (taxEnabled && taxPercent > 0.0) taxPercent.coerceIn(0.0, 100.0) else 0.0
        val taxBase = (safeSub + svc).coerceAtLeast(0L)
        val tax = if (clampedTax > 0.0) {
            kotlin.math.round(taxBase * (clampedTax / 100.0)).toLong().coerceAtLeast(0L)
        } else 0L
        return OrderAdjustmentSummary(
            netSubtotal = safeSub,
            serviceFee = svc,
            serviceLabel = serviceFeeName.ifBlank { "Biaya Layanan" },
            taxAmount = tax,
            taxPercent = clampedTax,
            taxLabel = taxName.ifBlank { "Pajak" },
            grandTotal = (taxBase + tax).coerceAtLeast(0L)
        )
    }
}

enum class DashboardQuickMenu(val id: String, val label: String) {
    POS("POS", "Transaksi (POS)"),
    PRODUK("PRODUK", "Produk"),
    PESANAN("PESANAN", "Pesanan"),
    RIWAYAT("RIWAYAT", "Riwayat"),
    DISKON("DISKON", "Diskon"),
    GUDANG("GUDANG", "Gudang"),
    PELANGGAN("PELANGGAN", "Pelanggan"),
    MANAJEMEN_KASIR("MANAJEMEN_KASIR", "Karyawan"),
    LOG_AKTIVITAS("LOG_AKTIVITAS", "Log Aktivitas"),
    LAPORAN_KEUANGAN("LAPORAN_KEUANGAN", "Laporan"),
    GENERATE_BARCODE("GENERATE_BARCODE", "Barcode / QR"),
    LAYANAN("LAYANAN", "Layanan"),
    AI_PRODUK("AI_PRODUK", "AI Produk"),
    RETUR_PENJUALAN("RETUR_PENJUALAN", "Retur"),
    LOYALTY_VOUCHER("LOYALTY_VOUCHER", "Poin & Promo"),
    PUSAT_COIN("PUSAT_COIN", "Pusat Coin");

    companion object {
        const val MAX_QUICK_ACCESS_MENUS = 4
        val DEFAULT_IDS = listOf(POS.id, PRODUK.id, PESANAN.id, RIWAYAT.id)

        fun normalizeIds(ids: Collection<String>): List<String> {
            val valid = entries.map { it.id }.toSet()
            val filtered = ids.map { it.trim().uppercase() }
                .filter { it in valid }
                .distinct()
                .take(MAX_QUICK_ACCESS_MENUS)
            return filtered.ifEmpty { DEFAULT_IDS }
        }

        fun fromIds(ids: List<String>): List<DashboardQuickMenu> {
            val byId = entries.associateBy { it.id }
            return normalizeIds(ids).mapNotNull { byId[it] }
        }
    }
}

data class FinancialSummary(
    val totalSaldo: Long = 0L,
    val saldoTunai: Long = 0L,
    val saldoNonTunai: Long = 0L,
    val pemasukanPenjualan: Long = 0L,
    val kasMasukLain: Long = 0L,
    val kasKeluar: Long = 0L,
    val labaBersih: Long = 0L,
    val totalTransaksiSelesai: Int = 0
)

data class SessionState(
    val isDatabaseConnected: Boolean = false,
    val connectionLabel: String = "",
    val apiBaseUrl: String = "",
    val storageBucket: String = "",
    val databaseId: String = "",
    val loggedInUserId: String = "",
    val loggedInUserRole: String = "",
    val isLocalLimitedMode: Boolean = false
) {
    val isCloudDatabase: Boolean
        get() = isDatabaseConnected &&
            databaseId.isNotBlank() &&
            !isLocalLimitedMode &&
            databaseId != "DEMO_MODE_DB" &&
            databaseId != "LOCAL_LIMITED_DB"
}

data class Supplier(
    val id: String,
    val nama: String,
    val kontak: String = "",
    val noTelepon: String = "",
    val alamat: String = "",
    val kategoriPasokan: String = "",
    val catatan: String = "",
    val updatedAtMs: Long = System.currentTimeMillis()
)

data class StockMovement(
    val id: String,
    val productId: String,
    val namaProduk: String,
    val jenis: String, // "MASUK", "KELUAR", "OPNAME", "PENYESUAIAN", "PENJUALAN"
    val qtyPerubahan: Int,
    val stokSebelum: Int,
    val stokSesudah: Int,
    val hargaSatuan: Long = 0L,
    val supplierId: String = "",
    val supplierNama: String = "",
    val noReferensi: String = "",
    val catatan: String = "",
    val tanggal: String,
    val waktu: String,
    val petugas: String,
    val updatedAtMs: Long = System.currentTimeMillis()
)

data class StockOpnameRecord(
    val id: String,
    val tanggal: String,
    val waktu: String,
    val productId: String,
    val namaProduk: String,
    val stokSistem: Int,
    val stokFisik: Int,
    val selisih: Int,
    val nilaiSelisih: Long,
    val catatan: String = "",
    val petugas: String = ""
)

data class WarehouseSummary(
    val totalSku: Int = 0,
    val totalUnit: Int = 0,
    val totalAssetModal: Long = 0L,
    val totalAssetJual: Long = 0L,
    val outOfStockCount: Int = 0,
    val lowStockCount: Int = 0
) {
    val potentialProfit: Long get() = (totalAssetJual - totalAssetModal).coerceAtLeast(0L)
}

data class ProductDiscount(
    val productId: String,
    val productName: String,
    val discountType: String = TYPE_PERCENT, // "PERCENT" or "NOMINAL"
    val discountValue: Long = 0L,
    val active: Boolean = true,
    val updatedAtMs: Long = System.currentTimeMillis()
) {
    fun computeDiscountPerUnit(originalPrice: Long): Long {
        if (!active || discountValue <= 0L || originalPrice <= 0L) return 0L
        return when (discountType.uppercase()) {
            TYPE_NOMINAL -> discountValue.coerceIn(0L, originalPrice)
            else -> ((originalPrice * discountValue.coerceIn(0L, 100L)) / 100L).coerceIn(0L, originalPrice)
        }
    }

    fun applyToPrice(originalPrice: Long): Long =
        (originalPrice - computeDiscountPerUnit(originalPrice)).coerceAtLeast(0L)

    companion object {
        const val TYPE_PERCENT = "PERCENT"
        const val TYPE_NOMINAL = "NOMINAL"
    }
}

data class ActivityLog(
    val id: String,
    val userId: String,
    val userName: String,
    val userRole: String,
    val category: String,
    val actionTitle: String,
    val description: String,
    val tanggal: String,
    val waktu: String,
    val createdAtMs: Long = System.currentTimeMillis()
)

data class ShiftClosingRecord(
    val id: String,
    val tanggal: String,
    val waktu: String,
    val kasir: String,
    val modalAwal: Long = 0L,
    val penjualanTunai: Long = 0L,
    val penjualanNonTunai: Long = 0L,
    val kasMasukTunai: Long = 0L,
    val kasKeluarTunai: Long = 0L,
    val kasSeharusnya: Long = 0L,
    val kasFisik: Long = 0L,
    val selisih: Long = 0L,
    val totalTransaksi: Int = 0,
    val catatan: String = "",
    val createdAtMs: Long = System.currentTimeMillis()
)

enum class ScannerMode(val label: String) {
    ALL("Kamera + Scanner Hardware"),
    CAMERA_ONLY("Kamera HP Saja"),
    HID_ONLY("Scanner USB / Bluetooth Saja")
}

data class ScannerSettings(
    val mode: ScannerMode = ScannerMode.ALL,
    val beepSound: Boolean = true,
    val vibrateFeedback: Boolean = true,
    val continuousScan: Boolean = false,
    val autoSubmitHid: Boolean = true
)

data class ServerKeepAliveStatus(
    val lastPingMs: Long = 0L,
    val lastSuccess: Boolean? = null,
    val lastMessage: String = ""
)

data class CashierDeviceRecord(
    val devicePhone: String,
    val deviceLabel: String = "",
    val statusDevice: String = "ACTIVE", // "ACTIVE" | "BLOCKED" | "UNBOUND"
    val boundEmail: String = "",
    val boundAt: Long = 0L,
    val lastSeen: Long = 0L
) {
    val isBlocked: Boolean get() = statusDevice.equals("BLOCKED", ignoreCase = true)
    val isActiveBound: Boolean get() = statusDevice.equals("ACTIVE", ignoreCase = true) && boundEmail.isNotBlank()
}

data class DeviceTransferRequestRecord(
    val id: String,
    val cashierEmail: String,
    val oldDevicePhone: String = "",
    val requestedDevicePhone: String,
    val deviceLabel: String = "",
    val reason: String = "",
    val status: String = "PENDING", // "PENDING" | "APPROVED" | "REJECTED"
    val reviewedBy: String = "",
    val reviewedAt: Long = 0L,
    val createdAtMs: Long = 0L
)

data class DeviceAuditLogRecord(
    val id: String,
    val eventType: String,
    val cashierEmail: String = "",
    val devicePhone: String = "",
    val previousDevicePhone: String = "",
    val actor: String = "",
    val status: String = "INFO", // "SUCCESS" | "DENIED" | "WARNING"
    val detail: String = "",
    val createdAtMs: Long = 0L
)

data class DeviceBindingUiStatus(
    val state: String = "UNBOUND", // "UNBOUND" | "BOUND_ACTIVE" | "EMAIL_BOUND_OTHER_DEVICE" | "DEVICE_BOUND_OTHER_EMAIL" | "ACCOUNT_BLOCKED" | "DEVICE_BLOCKED" | "SESSION_REVOKED"
    val cashierEmail: String = "",
    val devicePhone: String = "",
    val deviceLabel: String = "",
    val message: String = "Aturan 1 Email = 1 No HP (Bebas Device). Login pertama mengikat email & nomor HP Anda secara 1:1.",
    val boundAtMs: Long = 0L,
    val canRequestTransfer: Boolean = false
)

data class FriendlyDeviceAuthError(
    val code: String,
    val title: String,
    val message: String,
    val showTransferAction: Boolean = false
)

object DeviceBindingErrorMapper {
    fun map(code: String, rawMessage: String): FriendlyDeviceAuthError {
        val normCode = code.trim().uppercase()
        val msg = rawMessage.trim()
        return when {
            normCode == "EMAIL_BOUND_TO_OTHER_DEVICE" || "sudah terikat ke" in msg.lowercase() || "1 email hanya berlaku" in msg.lowercase() ->
                FriendlyDeviceAuthError(
                    code = "EMAIL_BOUND_TO_OTHER_DEVICE",
                    title = "Email Sudah Terikat Nomor HP Lain",
                    message = msg.ifBlank { "1 akun email hanya berlaku untuk 1 nomor HP terdaftar. Ganti nomor HP menggunakan kode OTP dari email jika nomor Anda berubah." },
                    showTransferAction = true
                )
            normCode == "DEVICE_BOUND_TO_OTHER_EMAIL" || "dipakai dan terikat pada akun email lain" in msg.lowercase() ->
                FriendlyDeviceAuthError(
                    code = "DEVICE_BOUND_TO_OTHER_EMAIL",
                    title = "Nomor HP Sudah Terpakai",
                    message = msg.ifBlank { "Nomor HP ini sudah terikat dengan akun email lain. Gunakan nomor HP lain." },
                    showTransferAction = false
                )
            normCode == "EMAIL_OTP_REQUIRED" || normCode == "OTP_REQUIRED" ->
                FriendlyDeviceAuthError(
                    code = "EMAIL_OTP_REQUIRED",
                    title = "Verifikasi OTP Email Diperlukan",
                    message = msg.ifBlank { "Mengganti nomor HP wajib memverifikasi kode OTP 6 digit dari email Anda." },
                    showTransferAction = true
                )
            normCode == "ACCOUNT_BLOCKED" || "akun" in msg.lowercase() && "diblokir" in msg.lowercase() ->
                FriendlyDeviceAuthError(
                    code = "ACCOUNT_BLOCKED",
                    title = "Akun Kasir Diblokir",
                    message = msg.ifBlank { "Akun kasir Anda sedang diblokir oleh Admin. Hubungi Admin toko." },
                    showTransferAction = false
                )
            normCode == "DEVICE_BLOCKED" || "perangkat" in msg.lowercase() && "diblokir" in msg.lowercase() ->
                FriendlyDeviceAuthError(
                    code = "DEVICE_BLOCKED",
                    title = "Nomor HP Diblokir",
                    message = msg.ifBlank { "Nomor HP ini diblokir oleh Admin. Hubungi Admin toko." },
                    showTransferAction = false
                )
            normCode in setOf("SESSION_REVOKED", "SESSION_EXPIRED", "SESSION_INVALID", "DEVICE_UNBOUND") ->
                FriendlyDeviceAuthError(
                    code = normCode,
                    title = "Sesi Berakhir / Dicabut",
                    message = msg.ifBlank { "Sesi berakhir atau nomor HP telah diganti/dilepas. Silakan login kembali." },
                    showTransferAction = true
                )
            normCode in setOf("DEVICE_MISMATCH", "DEVICE_BINDING_MISMATCH", "EMAIL_MISMATCH") ->
                FriendlyDeviceAuthError(
                    code = normCode,
                    title = "Nomor HP Tidak Cocok",
                    message = msg.ifBlank { "Nomor HP tidak cocok dengan ikatan email Anda. Gunakan Ganti No HP (OTP Email) jika nomor HP berubah." },
                    showTransferAction = true
                )
            else ->
                FriendlyDeviceAuthError(
                    code = normCode.ifBlank { "AUTH_ERROR" },
                    title = "Aktivasi / Login Ditolak",
                    message = msg.ifBlank { "Gagal memverifikasi email dan nomor HP Anda." },
                    showTransferAction = false
                )
        }
    }
}


