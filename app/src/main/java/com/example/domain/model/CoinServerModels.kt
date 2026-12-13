package com.example.domain.model

import com.example.BuildConfig

data class CoinServerConfig(
    val serverCode: String = cleanEnvValue(BuildConfig.VITE_SERVER_CODE, DEFAULT_SERVER_CODE),
    val clientAccessKey: String = cleanEnvValue(BuildConfig.VITE_APP_SIGNATURE, DEFAULT_APP_SIGNATURE),
    val supabaseUrl: String = cleanEnvValue(BuildConfig.VITE_SUPABASE_URL, "").trimEnd('/'),
    val supabaseAnonKey: String = cleanEnvValue(BuildConfig.VITE_SUPABASE_ANON_KEY, "")
) {
    val isConfigured: Boolean
        get() = isValidSupabaseUrl(supabaseUrl) &&
            supabaseAnonKey.isNotBlank() &&
            clientAccessKey.isNotBlank()

    companion object {
        const val DEFAULT_SERVER_CODE = "SRV-CSH-2026-MAIN"
        const val DEFAULT_APP_SIGNATURE = "CS-WEB-APK-2026-SIG"
        const val SUPABASE_CONFIG_ERROR_MESSAGE =
            "Konfigurasi Supabase Coin Server belum lengkap atau tidak valid (VITE_SUPABASE_URL, VITE_SUPABASE_ANON_KEY, VITE_APP_SIGNATURE). Periksa menu Koneksi Client di Admin Server."

        fun isValidSupabaseUrl(url: String): Boolean {
            val trimmed = url.trim()
            if (trimmed.isBlank()) return false
            if ("CONFIGURE_IN_SECRETS_PANEL" in trimmed) return false
            if (!trimmed.startsWith("https://") && !trimmed.startsWith("http://")) return false
            val host = runCatching { java.net.URI(trimmed).host.orEmpty() }.getOrDefault("")
            return host.contains(".")
        }

        private fun cleanEnvValue(raw: String?, fallback: String): String {
            val cleaned = raw.orEmpty().trim().removeSurrounding("\"").trim()
                .takeIf { it != "CONFIGURE_IN_SECRETS_PANEL" }.orEmpty()
            return cleaned.ifBlank { fallback }
        }
    }
}

enum class CoinErrorType {
    CONFIG_ERROR,
    INVALID_PHONE,
    UNAUTHORIZED_CLIENT_BUILD,
    MAINTENANCE,
    CLIENT_BLOCKED,
    DEVICE_LOCKED,
    NEXT_DAY_BLOCKED,
    INSUFFICIENT_COINS,
    OFFLINE_OR_TIMEOUT,
    SERVER_ERROR
}

class CoinServerException(
    val errorType: CoinErrorType,
    override val message: String
) : Exception(message)

data class CoinClientStatus(
    val noWa: String = "",
    val customerName: String = "",
    val coinFree: Int = 0,
    val coinReguler: Int = 0,
    val coinCadangan: Int = 0,
    val totalCoins: Int = 0,
    val isUnlimited: Boolean = false,
    val unlimitedUntil: String? = null,
    val freeResetMonth: String = "",
    val lowCoinWarning: Boolean = false,
    val cadanganTerpakai: Int = 0,
    val cadanganResetAt: String = "",
    val stopNextDay: Boolean = false,
    val isBlockedNextDay: Boolean = false,
    val stopTriggeredDate: String? = null,
    val usedCoinAccumulator: Int = 0,
    val serverPurchaseUnits: Int = 0
) {
    val usableCoins: Int
        get() = maxOf(totalCoins, (coinFree + coinReguler + coinCadangan).coerceAtLeast(0))

    val isLowWarning: Boolean
        get() = !isUnlimited &&
            coinReguler <= CoinRuleHelper.LOW_FREE_COIN_BANNER_THRESHOLD &&
            (lowCoinWarning || (usableCoins in 1..CoinRuleHelper.LOW_FREE_COIN_BANNER_THRESHOLD))

    val isExhaustedOrBlocked: Boolean
        get() = !isUnlimited && (isBlockedNextDay || stopNextDay || usableCoins <= 0)
}

data class CoinPaymentInfo(
    val adminWa: String = "081234567890",
    val bankName: String = "BCA",
    val bankAccountNo: String = "1234567890",
    val bankAccountName: String = "PT Coin Server Nusantara",
    val qrCodeUrl: String = "",
    val defaultFreeCoins: Int = 300,
    val defaultCadanganCoins: Int = 100
)

data class CoinOrderSummary(
    val orderCode: String,
    val packageId: String = "",
    val packageName: String = "",
    val packageType: String = "",
    val coinAmount: Int = 0,
    val durationMonths: Int = 0,
    val amountIdr: Long = 0L,
    val status: String = "PENDING",
    val createdAt: String = "",
    val processedAt: String = "",
    val qrPayload: String = "",
    val qrCodeUrl: String = "",
    val bankName: String = "",
    val bankAccountNo: String = "",
    val bankAccountName: String = "",
    val adminWa: String = ""
)

data class CoinPackage(
    val id: String,
    val name: String,
    val packageType: String, // "COIN", "UNLIMITED", "NEGO"
    val coinAmount: Int = 0,
    val durationMonths: Int = 0,
    val priceIdr: Long = 0L,
    val serviceFeePercent: Double = 0.0,
    val taxPercent: Double = 0.0,
    val discountPercent: Double = 0.0,
    val promoActive: Boolean = false,
    val promoPosterUrl: String = "",
    val promoIntervalMinutes: Int = 0,
    val description: String = "",
    val qrCodeUrl: String = "",
    val isActive: Boolean = true,
    val sortOrder: Int = 0
) {
    val isNego: Boolean
        get() = packageType.equals("NEGO", ignoreCase = true) || priceIdr <= 0L
}

data class DynamicPackagePrice(
    val basePrice: Long,
    val discountAmount: Long,
    val serviceFeeAmount: Long,
    val taxAmount: Long,
    val finalPrice: Long,
    val isNego: Boolean
) {
    val hasAdjustments: Boolean
        get() = !isNego && (discountAmount > 0L || serviceFeeAmount > 0L || taxAmount > 0L)
}

fun computeDynamicPackagePrice(pkg: CoinPackage): DynamicPackagePrice {
    if (pkg.packageType.equals("NEGO", ignoreCase = true) || pkg.priceIdr <= 0L) {
        return DynamicPackagePrice(
            basePrice = 0L,
            discountAmount = 0L,
            serviceFeeAmount = 0L,
            taxAmount = 0L,
            finalPrice = 0L,
            isNego = true
        )
    }
    val base = pkg.priceIdr.coerceAtLeast(0L)
    val discPct = pkg.discountPercent.coerceIn(0.0, 100.0)
    val feePct = pkg.serviceFeePercent.coerceIn(0.0, 100.0)
    val taxPct = pkg.taxPercent.coerceIn(0.0, 100.0)
    val discAmt = kotlin.math.round(base * (discPct / 100.0)).toLong().coerceAtLeast(0L)
    val feeAmt = kotlin.math.round(base * (feePct / 100.0)).toLong().coerceAtLeast(0L)
    val taxAmt = kotlin.math.round(base * (taxPct / 100.0)).toLong().coerceAtLeast(0L)
    val finalAmt = (base - discAmt + feeAmt + taxAmt).coerceAtLeast(0L)
    return DynamicPackagePrice(
        basePrice = base,
        discountAmount = discAmt,
        serviceFeeAmount = feeAmt,
        taxAmount = taxAmt,
        finalPrice = finalAmt,
        isNego = false
    )
}

fun isPromoBannerEligible(pkg: CoinPackage): Boolean =
    pkg.isActive && pkg.promoActive && pkg.promoPosterUrl.isNotBlank()

data class CoinStatusSnapshot(
    val client: CoinClientStatus = CoinClientStatus(),
    val paymentInfo: CoinPaymentInfo = CoinPaymentInfo(),
    val recentOrders: List<CoinOrderSummary> = emptyList(),
    val serverTimeJakarta: String = "",
    val maintenanceMode: Boolean = false,
    val maintenanceMessage: String = "",
    val isBlocked: Boolean = false,
    val blockReason: String = "",
    val fetchedAtMs: Long = System.currentTimeMillis()
)

data class CoinConsumeResult(
    val success: Boolean,
    val actionType: String,
    val coinsCharged: Int,
    val client: CoinClientStatus? = null,
    val message: String = ""
)

data class CoinCreateOrderResult(
    val order: CoinOrderSummary,
    val paymentInfo: CoinPaymentInfo,
    val message: String = ""
)

data class CoinTopupSuccessNotice(
    val title: String = "Pembelian Koin Berhasil!",
    val subtitle: String,
    val addedCoins: Int = 0,
    val newTotalCoins: Int = 0,
    val isUnlimitedActivated: Boolean = false,
    val unlimitedUntil: String? = null,
    val orderCode: String = ""
)

data class CoinUiState(
    val phone08: String = "",
    val isLoadingStatus: Boolean = false,
    val isLoadingPackages: Boolean = false,
    val isCoinActionBusy: Boolean = false,
    val isCreatingOrder: Boolean = false,
    val statusSnapshot: CoinStatusSnapshot? = null,
    val packages: List<CoinPackage> = emptyList(),
    val packagesError: String? = null,
    val activeOrder: CoinOrderSummary? = null,
    val lastError: String? = null,
    val lastErrorType: CoinErrorType? = null,
    val lastUpdatedLabel: String = "",
    val lastPackageSyncMs: Long = 0L,
    val pendingOfflineCoinCount: Int = 0,
    val isCloudRegistered: Boolean = false,
    val isDeviceLocked: Boolean = false
) {
    val isPhoneConfirmed: Boolean get() = phone08.isNotBlank()
}

data class CoinMutationRecord(
    val id: String,
    val noWa: String,
    val actionType: String,
    val deltaCoins: Int,
    val balanceAfter: Int,
    val status: String,
    val refCode: String = "",
    val description: String = "",
    val createdAtMs: Long = System.currentTimeMillis()
)

data class PendingCoinTransactionEvent(
    val refCode: String,
    val phone08: String,
    val actionType: String = "TRANSAKSI",
    val createdAtMs: Long = System.currentTimeMillis()
)

data class OfflineCoinFailureRecord(
    val id: String,
    val refCode: String,
    val actionType: String,
    val phone08: String,
    val errorMessage: String,
    val failedAtMs: Long = System.currentTimeMillis()
)

enum class NotificationSeverity {
    INFO,
    SUCCESS,
    WARNING,
    ERROR
}

data class AppHeaderNotification(
    val id: String,
    val title: String,
    val message: String,
    val severity: NotificationSeverity = NotificationSeverity.INFO,
    val createdAtMs: Long = System.currentTimeMillis(),
    val isRead: Boolean = false,
    val targetAction: String = "NONE" // "NONE", "PUSAT_COIN", "SETUP_CLOUD"
)

object CoinRuleHelper {
    const val LOW_COIN_SETUP_THRESHOLD = 5
    const val LOW_FREE_COIN_BANNER_THRESHOLD = 15
    const val LOW_COIN_ALERT_INTERVAL_MS = 3L * 60L * 60L * 1000L
    const val ADD_KARYAWAN_COIN_COST = 75
    const val REGISTER_CLOUD_COIN_COST = 100
    const val ACTION_ADD_KARYAWAN = "ADD_KARYAWAN"
    const val ACTION_REGISTER_CLOUD = "REGISTER_CLOUD"
    const val DEVICE_LOCKED_MESSAGE =
        "Nomor WA ini sudah terdaftar dan terkunci pada perangkat lain. Hubungi Admin Server untuk Reset Perangkat."

    fun shouldTriggerSetupForLowCoin(client: CoinClientStatus?): Boolean {
        if (client == null || client.isUnlimited) return false
        return client.usableCoins <= LOW_COIN_SETUP_THRESHOLD
    }

    fun shouldShowTopLowCoinBanner(client: CoinClientStatus?): Boolean {
        if (client == null || client.isUnlimited) return false
        if (client.coinReguler > LOW_FREE_COIN_BANNER_THRESHOLD) return false
        return client.coinFree <= LOW_FREE_COIN_BANNER_THRESHOLD || client.cadanganTerpakai > 0
    }

    fun shouldRepeatLowCoinBannerTimer(client: CoinClientStatus?): Boolean {
        if (client == null || client.isUnlimited) return false
        if (client.coinReguler > LOW_FREE_COIN_BANNER_THRESHOLD) return false
        return client.coinFree < LOW_FREE_COIN_BANNER_THRESHOLD
    }

    fun isCadanganDepleted(client: CoinClientStatus?): Boolean {
        if (client == null || client.isUnlimited) return false
        return client.coinCadangan <= 0
    }

    fun detectTopupSuccess(
        prevPhone08: String,
        prevTotalCoins: Int,
        prevUnlimited: Boolean,
        lastCelebratedOrderCode: String,
        newSnapshot: CoinStatusSnapshot,
        activeOrderCode: String = ""
    ): CoinTopupSuccessNotice? {
        val client = newSnapshot.client
        val samePhone = prevPhone08.isNotBlank() && prevPhone08 == client.noWa
        if (!samePhone) return null

        val settledOrder = newSnapshot.recentOrders.firstOrNull { order ->
            (order.status.equals("PAID", ignoreCase = true) ||
                order.status.equals("APPROVED", ignoreCase = true)) &&
                order.orderCode.isNotBlank() &&
                order.orderCode != lastCelebratedOrderCode &&
                (activeOrderCode.isBlank() || order.orderCode == activeOrderCode)
        }

        if (!prevUnlimited && client.isUnlimited) {
            val durMonths = settledOrder?.durationMonths?.takeIf { it > 0 } ?: 1
            return CoinTopupSuccessNotice(
                subtitle = settledOrder?.packageName?.takeIf { it.isNotBlank() }
                    ?: "Paket Unlimited $durMonths Bulan telah aktif di akun Anda.",
                newTotalCoins = client.usableCoins,
                isUnlimitedActivated = true,
                unlimitedUntil = client.unlimitedUntil,
                orderCode = settledOrder?.orderCode.orEmpty()
            )
        }

        if (prevTotalCoins >= 0 && client.usableCoins > prevTotalCoins) {
            val delta = client.usableCoins - prevTotalCoins
            val added = settledOrder?.coinAmount?.takeIf { it > 0 } ?: delta
            return CoinTopupSuccessNotice(
                subtitle = settledOrder?.packageName?.takeIf { it.isNotBlank() }
                    ?: "+$added Coin Reguler ditambahkan dan siap digunakan.",
                addedCoins = added,
                newTotalCoins = client.usableCoins,
                isUnlimitedActivated = client.isUnlimited,
                unlimitedUntil = client.unlimitedUntil,
                orderCode = settledOrder?.orderCode.orEmpty()
            )
        }

        return null
    }
}

object CoinCacheCodec {
    const val PACKAGE_SYNC_INTERVAL_MS: Long = 24L * 60L * 60L * 1000L

    fun encodeStatusSnapshot(snapshot: CoinStatusSnapshot): String {
        val client = snapshot.client
        val pay = snapshot.paymentInfo
        val clientObj = org.json.JSONObject().apply {
            put("no_wa", client.noWa)
            put("customer_name", client.customerName)
            put("coin_free", client.coinFree)
            put("coin_reguler", client.coinReguler)
            put("coin_cadangan", client.coinCadangan)
            put("total_coins", client.totalCoins)
            put("is_unlimited", client.isUnlimited)
            put("unlimited_until", client.unlimitedUntil ?: org.json.JSONObject.NULL)
            put("free_reset_month", client.freeResetMonth)
            put("low_coin_warning", client.lowCoinWarning)
            put("cadangan_terpakai", client.cadanganTerpakai)
            put("cadangan_reset_at", client.cadanganResetAt)
            put("stop_next_day", client.stopNextDay)
            put("is_blocked_next_day", client.isBlockedNextDay)
            put("stop_triggered_date", client.stopTriggeredDate ?: org.json.JSONObject.NULL)
            put("used_coin_accumulator", client.usedCoinAccumulator)
            put("server_purchase_units", client.serverPurchaseUnits)
        }
        val payObj = org.json.JSONObject().apply {
            put("admin_wa", pay.adminWa)
            put("bank_name", pay.bankName)
            put("bank_account_no", pay.bankAccountNo)
            put("bank_account_name", pay.bankAccountName)
            put("qr_code_url", pay.qrCodeUrl)
            put("default_free_coins", pay.defaultFreeCoins)
            put("default_cadangan_coins", pay.defaultCadanganCoins)
        }
        val ordersArr = org.json.JSONArray()
        snapshot.recentOrders.forEach { o ->
            ordersArr.put(
                org.json.JSONObject().apply {
                    put("order_code", o.orderCode)
                    put("package_id", o.packageId)
                    put("package_name", o.packageName)
                    put("package_type", o.packageType)
                    put("coin_amount", o.coinAmount)
                    put("duration_months", o.durationMonths)
                    put("amount_idr", o.amountIdr)
                    put("status", o.status)
                    put("created_at", o.createdAt)
                    put("processed_at", o.processedAt)
                    put("qr_payload", o.qrPayload)
                    put("qr_code_url", o.qrCodeUrl)
                    put("bank_name", o.bankName)
                    put("bank_account_no", o.bankAccountNo)
                    put("bank_account_name", o.bankAccountName)
                    put("admin_wa", o.adminWa)
                }
            )
        }
        return org.json.JSONObject().apply {
            put("client", clientObj)
            put("payment_info", payObj)
            put("recent_orders", ordersArr)
            put("server_time_jakarta", snapshot.serverTimeJakarta)
            put("maintenance_mode", snapshot.maintenanceMode)
            put("maintenance_message", snapshot.maintenanceMessage)
            put("is_blocked", snapshot.isBlocked)
            put("block_reason", snapshot.blockReason)
            put("fetched_at_ms", snapshot.fetchedAtMs)
        }.toString()
    }

    fun decodeStatusSnapshot(rawJson: String): CoinStatusSnapshot? {
        if (rawJson.isBlank()) return null
        return runCatching {
            val root = org.json.JSONObject(rawJson)
            val c = root.optJSONObject("client") ?: return@runCatching null
            val client = CoinClientStatus(
                noWa = c.optString("no_wa", ""),
                customerName = c.optString("customer_name", ""),
                coinFree = c.optInt("coin_free", 0),
                coinReguler = c.optInt("coin_reguler", 0),
                coinCadangan = c.optInt("coin_cadangan", 0),
                totalCoins = c.optInt("total_coins", 0),
                isUnlimited = c.optBoolean("is_unlimited", false),
                unlimitedUntil = c.optString("unlimited_until", "").takeIf { it.isNotBlank() && it != "null" },
                freeResetMonth = c.optString("free_reset_month", ""),
                lowCoinWarning = c.optBoolean("low_coin_warning", false),
                cadanganTerpakai = c.optInt("cadangan_terpakai", 0),
                cadanganResetAt = c.optString("cadangan_reset_at", ""),
                stopNextDay = c.optBoolean("stop_next_day", false),
                isBlockedNextDay = c.optBoolean("is_blocked_next_day", false),
                stopTriggeredDate = c.optString("stop_triggered_date", "").takeIf { it.isNotBlank() && it != "null" },
                usedCoinAccumulator = c.optInt("used_coin_accumulator", 0),
                serverPurchaseUnits = c.optInt("server_purchase_units", 0)
            )
            val p = root.optJSONObject("payment_info")
            val pay = if (p != null) {
                CoinPaymentInfo(
                    adminWa = p.optString("admin_wa", "081234567890"),
                    bankName = p.optString("bank_name", "BCA"),
                    bankAccountNo = p.optString("bank_account_no", "1234567890"),
                    bankAccountName = p.optString("bank_account_name", "PT Coin Server Nusantara"),
                    qrCodeUrl = p.optString("qr_code_url", ""),
                    defaultFreeCoins = p.optInt("default_free_coins", 300),
                    defaultCadanganCoins = p.optInt("default_cadangan_coins", 100)
                )
            } else CoinPaymentInfo()
            val arr = root.optJSONArray("recent_orders")
            val orders = if (arr != null) {
                (0 until arr.length()).mapNotNull { i ->
                    val o = arr.optJSONObject(i) ?: return@mapNotNull null
                    val code = o.optString("order_code").trim()
                    if (code.isBlank()) return@mapNotNull null
                    CoinOrderSummary(
                        orderCode = code,
                        packageId = o.optString("package_id", ""),
                        packageName = o.optString("package_name", ""),
                        packageType = o.optString("package_type", ""),
                        coinAmount = o.optInt("coin_amount", 0),
                        durationMonths = o.optInt("duration_months", 0),
                        amountIdr = o.optLong("amount_idr", 0L),
                        status = o.optString("status", "PENDING"),
                        createdAt = o.optString("created_at", ""),
                        processedAt = o.optString("processed_at", ""),
                        qrPayload = o.optString("qr_payload", ""),
                        qrCodeUrl = o.optString("qr_code_url", ""),
                        bankName = o.optString("bank_name", ""),
                        bankAccountNo = o.optString("bank_account_no", ""),
                        bankAccountName = o.optString("bank_account_name", ""),
                        adminWa = o.optString("admin_wa", "")
                    )
                }
            } else emptyList()
            CoinStatusSnapshot(
                client = client,
                paymentInfo = pay,
                recentOrders = orders,
                serverTimeJakarta = root.optString("server_time_jakarta", ""),
                maintenanceMode = root.optBoolean("maintenance_mode", root.optBoolean("maintenance", false)),
                maintenanceMessage = root.optString("maintenance_message", "").takeIf { it != "null" }.orEmpty(),
                isBlocked = root.optBoolean("is_blocked", false),
                blockReason = root.optString("block_reason", "").takeIf { it != "null" }.orEmpty(),
                fetchedAtMs = root.optLong("fetched_at_ms", System.currentTimeMillis())
            )
        }.getOrNull()
    }

    fun encodePackages(packages: List<CoinPackage>): String {
        val arr = org.json.JSONArray()
        packages.forEach { p ->
            arr.put(
                org.json.JSONObject().apply {
                    put("id", p.id)
                    put("name", p.name)
                    put("packageType", p.packageType)
                    put("coinAmount", p.coinAmount)
                    put("durationMonths", p.durationMonths)
                    put("priceIdr", p.priceIdr)
                    put("serviceFeePercent", p.serviceFeePercent)
                    put("taxPercent", p.taxPercent)
                    put("discountPercent", p.discountPercent)
                    put("promoActive", p.promoActive)
                    put("promoPosterUrl", p.promoPosterUrl)
                    put("promoIntervalMinutes", p.promoIntervalMinutes)
                    put("description", p.description)
                    put("qrCodeUrl", p.qrCodeUrl)
                    put("isActive", p.isActive)
                    put("sortOrder", p.sortOrder)
                }
            )
        }
        return arr.toString()
    }

    fun decodePackages(rawJson: String): List<CoinPackage> {
        if (rawJson.isBlank()) return emptyList()
        return runCatching {
            val arr = org.json.JSONArray(rawJson)
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                val id = obj.optString("id").trim()
                if (id.isBlank()) return@mapNotNull null
                CoinPackage(
                    id = id,
                    name = obj.optString("name", id),
                    packageType = obj.optString("packageType", "COIN"),
                    coinAmount = obj.optInt("coinAmount", 0),
                    durationMonths = obj.optInt("durationMonths", 0),
                    priceIdr = obj.optLong("priceIdr", 0L),
                    serviceFeePercent = obj.optDouble("serviceFeePercent", 0.0).takeIf { !it.isNaN() } ?: 0.0,
                    taxPercent = obj.optDouble("taxPercent", 0.0).takeIf { !it.isNaN() } ?: 0.0,
                    discountPercent = obj.optDouble("discountPercent", 0.0).takeIf { !it.isNaN() } ?: 0.0,
                    promoActive = obj.optBoolean("promoActive", false),
                    promoPosterUrl = obj.optString("promoPosterUrl", "").takeIf { it != "null" }.orEmpty(),
                    promoIntervalMinutes = obj.optInt("promoIntervalMinutes", 0).coerceAtLeast(0),
                    description = obj.optString("description", "").takeIf { it != "null" }.orEmpty(),
                    qrCodeUrl = obj.optString("qrCodeUrl", "").takeIf { it != "null" }.orEmpty(),
                    isActive = obj.optBoolean("isActive", true),
                    sortOrder = obj.optInt("sortOrder", i + 1)
                )
            }.filter { it.isActive }.sortedBy { it.sortOrder }
        }.getOrDefault(emptyList())
    }

    fun encodePendingEvents(events: List<PendingCoinTransactionEvent>): String {
        val arr = org.json.JSONArray()
        events.forEach { e ->
            arr.put(
                org.json.JSONObject().apply {
                    put("refCode", e.refCode)
                    put("phone08", e.phone08)
                    put("actionType", e.actionType)
                    put("createdAtMs", e.createdAtMs)
                }
            )
        }
        return arr.toString()
    }

    fun decodePendingEvents(rawJson: String): List<PendingCoinTransactionEvent> {
        if (rawJson.isBlank()) return emptyList()
        return runCatching {
            val arr = org.json.JSONArray(rawJson)
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                val ref = obj.optString("refCode").trim()
                val phone = obj.optString("phone08").trim()
                if (ref.isBlank() || phone.isBlank()) return@mapNotNull null
                PendingCoinTransactionEvent(
                    refCode = ref,
                    phone08 = phone,
                    actionType = obj.optString("actionType", "TRANSAKSI"),
                    createdAtMs = obj.optLong("createdAtMs", 0L)
                )
            }
        }.getOrDefault(emptyList())
    }

    fun encodeOfflineCoinFailures(failures: List<OfflineCoinFailureRecord>): String {
        val arr = org.json.JSONArray()
        failures.takeLast(50).forEach { f ->
            arr.put(
                org.json.JSONObject().apply {
                    put("id", f.id)
                    put("refCode", f.refCode)
                    put("actionType", f.actionType)
                    put("phone08", f.phone08)
                    put("errorMessage", f.errorMessage)
                    put("failedAtMs", f.failedAtMs)
                }
            )
        }
        return arr.toString()
    }

    fun decodeOfflineCoinFailures(rawJson: String): List<OfflineCoinFailureRecord> {
        if (rawJson.isBlank()) return emptyList()
        return runCatching {
            val arr = org.json.JSONArray(rawJson)
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                val id = obj.optString("id").trim()
                val msg = obj.optString("errorMessage").trim()
                if (id.isBlank() || msg.isBlank()) return@mapNotNull null
                OfflineCoinFailureRecord(
                    id = id,
                    refCode = obj.optString("refCode", ""),
                    actionType = obj.optString("actionType", "TRANSAKSI"),
                    phone08 = obj.optString("phone08", ""),
                    errorMessage = msg,
                    failedAtMs = obj.optLong("failedAtMs", 0L)
                )
            }
        }.getOrDefault(emptyList())
    }
}
