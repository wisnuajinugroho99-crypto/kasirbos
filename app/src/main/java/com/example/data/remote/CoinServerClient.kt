package com.example.data.remote

import com.example.domain.model.CoinClientStatus
import com.example.domain.model.CoinConsumeResult
import com.example.domain.model.CoinCreateOrderResult
import com.example.domain.model.CoinErrorType
import com.example.domain.model.CoinOrderSummary
import com.example.domain.model.CoinPackage
import com.example.domain.model.CoinPaymentInfo
import com.example.domain.model.CoinRuleHelper
import com.example.domain.model.CoinServerConfig
import com.example.domain.model.CoinServerException
import com.example.domain.model.CoinStatusSnapshot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

class CoinServerClient(
    private val config: CoinServerConfig = CoinServerConfig(),
    private val deviceIdProvider: (suspend () -> String)? = null,
    private val configProvider: (suspend () -> CoinServerConfig)? = null
) {
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val fallbackDeviceId: String by lazy { "AND-${java.util.UUID.randomUUID()}" }

    suspend fun getOrCreateDeviceId(): String {
        val provided = runCatching { deviceIdProvider?.invoke()?.trim().orEmpty() }.getOrDefault("")
        return provided.ifBlank { fallbackDeviceId }
    }

    private suspend fun resolveConfig(): CoinServerConfig {
        return runCatching { configProvider?.invoke() }.getOrNull() ?: config
    }

    private fun ensureSupabaseConfig(activeConfig: CoinServerConfig) {
        if (!activeConfig.isConfigured) {
            throw CoinServerException(
                CoinErrorType.CONFIG_ERROR,
                CoinServerConfig.SUPABASE_CONFIG_ERROR_MESSAGE
            )
        }
    }

    suspend fun getStatus(rawPhone: String): Result<CoinStatusSnapshot> = withContext(Dispatchers.IO) {
        runCatching {
            val activeConfig = resolveConfig()
            ensureSupabaseConfig(activeConfig)
            val phone = normalizePhone08(rawPhone)
            val deviceId = getOrCreateDeviceId()
            val payload = JSONObject().apply {
                put("p_no_wa", phone)
                put("p_app_signature", activeConfig.clientAccessKey)
                put("p_device_id", deviceId)
            }
            val raw = executeRpc("rpc_client_get_status", payload, activeConfig)
            val json = JSONObject(raw)
            checkBusinessErrorJson(json)
            if (json.optBoolean("is_locked", false) || json.optBoolean("device_locked", false)) {
                throw CoinServerException(
                    CoinErrorType.DEVICE_LOCKED,
                    CoinRuleHelper.DEVICE_LOCKED_MESSAGE
                )
            }
            if (json.optBoolean("is_blocked", false)) {
                val reason = json.optString("block_reason", "")
                    .takeIf { it.isNotBlank() && it != "null" }
                    ?: "Akun client sedang diblokir oleh Coin Server. Hubungi Admin Server."
                throw CoinServerException(CoinErrorType.CLIENT_BLOCKED, reason)
            }
            parseStatusSnapshot(json)
        }
    }

    suspend fun getPackages(): Result<List<CoinPackage>> = withContext(Dispatchers.IO) {
        runCatching {
            val activeConfig = resolveConfig()
            ensureSupabaseConfig(activeConfig)
            val endpoint = "${activeConfig.supabaseUrl}/rest/v1/coin_packages" +
                "?select=$PACKAGE_SELECT_COLUMNS&is_active=eq.true&order=sort_order.asc"
            val req = supabaseBuilder(endpoint, activeConfig).get().build()
            val bodyStr = executeHttp(req)
            parsePackagesJson(bodyStr)
        }
    }

    suspend fun getLogs(rawPhone: String, limit: Int = 50): Result<JSONArray> = withContext(Dispatchers.IO) {
        runCatching {
            val activeConfig = resolveConfig()
            ensureSupabaseConfig(activeConfig)
            val phone = normalizePhone08(rawPhone)
            val safeLimit = limit.coerceIn(1, 200)
            val encodedPhone = URLEncoder.encode(phone, "UTF-8")
            val endpoint = "${activeConfig.supabaseUrl}/rest/v1/coin_mutations" +
                "?no_wa=eq.$encodedPhone&order=id.desc&limit=$safeLimit"
            val req = supabaseBuilder(endpoint, activeConfig).get().build()
            val raw = executeHttp(req).trim()
            if (raw.startsWith("[")) JSONArray(raw) else JSONArray()
        }
    }

    suspend fun consumeTransaction(rawPhone: String, refCode: String = ""): Result<CoinConsumeResult> =
        consumeCoins(rawPhone, actionType = "TRANSAKSI", refCode = refCode)

    suspend fun consumeExport(rawPhone: String, refCode: String = ""): Result<CoinConsumeResult> =
        consumeCoins(rawPhone, actionType = "EKSPOR", refCode = refCode)

    suspend fun consumeAddEmployee(rawPhone: String, refCode: String = ""): Result<CoinConsumeResult> =
        consumeActionCoins(
            rawPhone = rawPhone,
            actionType = CoinRuleHelper.ACTION_ADD_KARYAWAN,
            cost = CoinRuleHelper.ADD_KARYAWAN_COIN_COST,
            refCode = refCode
        )

    suspend fun consumeRegisterCloud(rawPhone: String, refCode: String = ""): Result<CoinConsumeResult> =
        consumeActionCoins(
            rawPhone = rawPhone,
            actionType = CoinRuleHelper.ACTION_REGISTER_CLOUD,
            cost = CoinRuleHelper.REGISTER_CLOUD_COIN_COST,
            refCode = refCode
        )

    suspend fun consumeActionCoins(
        rawPhone: String,
        actionType: String,
        cost: Int,
        refCode: String = ""
    ): Result<CoinConsumeResult> = withContext(Dispatchers.IO) {
        runCatching {
            val activeConfig = resolveConfig()
            ensureSupabaseConfig(activeConfig)
            val phone = normalizePhone08(rawPhone)
            val deviceId = getOrCreateDeviceId()
            val cleanAction = actionType.trim().uppercase()
            val cleanCost = cost.coerceAtLeast(1)
            val cleanRef = refCode.trim()
            val payload = JSONObject().apply {
                put("p_no_wa", phone)
                put("p_action_type", cleanAction)
                put("p_ref_code", cleanRef)
                put("p_app_signature", activeConfig.clientAccessKey)
                put("p_device_id", deviceId)
            }
            val raw = try {
                executeRpc("rpc_client_consume_coins", payload, activeConfig)
            } catch (err: Throwable) {
                if (cleanAction !in setOf("TRANSAKSI", "EKSPOR") && isInvalidActionTypeError(err)) {
                    val fallbackRef = if (cleanRef.isNotBlank()) "$cleanAction:$cleanRef" else cleanAction
                    val fallbackActions = listOf("TRANSAKSI", "EKSPOR")
                    var fallbackResult: String? = null
                    var lastFallbackErr: Throwable = err
                    for (candidateAction in fallbackActions) {
                        val fallbackPayload = JSONObject().apply {
                            put("p_no_wa", phone)
                            put("p_action_type", candidateAction)
                            put("p_ref_code", fallbackRef)
                            put("p_app_signature", activeConfig.clientAccessKey)
                            put("p_device_id", deviceId)
                        }
                        try {
                            fallbackResult = executeRpc("rpc_client_consume_coins", fallbackPayload, activeConfig)
                            break
                        } catch (fbErr: Throwable) {
                            lastFallbackErr = fbErr
                            if (!isInvalidActionTypeError(fbErr)) {
                                throw fbErr
                            }
                        }
                    }
                    fallbackResult ?: throw lastFallbackErr
                } else {
                    throw err
                }
            }
            parseConsumeResult(raw, cleanAction, defaultCharged = cleanCost)
        }
    }

    private suspend fun consumeCoins(
        rawPhone: String,
        actionType: String,
        refCode: String
    ): Result<CoinConsumeResult> = withContext(Dispatchers.IO) {
        runCatching {
            val activeConfig = resolveConfig()
            ensureSupabaseConfig(activeConfig)
            val phone = normalizePhone08(rawPhone)
            val deviceId = getOrCreateDeviceId()
            val cleanAction = actionType.trim().uppercase()
            val payload = JSONObject().apply {
                put("p_no_wa", phone)
                put("p_action_type", cleanAction)
                put("p_ref_code", refCode.trim())
                put("p_app_signature", activeConfig.clientAccessKey)
                put("p_device_id", deviceId)
            }
            val raw = executeRpc("rpc_client_consume_coins", payload, activeConfig)
            parseConsumeResult(raw, cleanAction)
        }
    }

    suspend fun createOrder(rawPhone: String, packageId: String): Result<CoinCreateOrderResult> =
        withContext(Dispatchers.IO) {
            runCatching {
                val activeConfig = resolveConfig()
                ensureSupabaseConfig(activeConfig)
                val phone = normalizePhone08(rawPhone)
                val deviceId = getOrCreateDeviceId()
                val cleanPkg = packageId.trim()
                if (cleanPkg.isBlank()) {
                    throw CoinServerException(CoinErrorType.SERVER_ERROR, "Pilih paket coin terlebih dahulu.")
                }
                val payload = JSONObject().apply {
                    put("p_no_wa", phone)
                    put("p_package_id", cleanPkg)
                    put("p_app_signature", activeConfig.clientAccessKey)
                    put("p_device_id", deviceId)
                }
                val raw = executeRpc("rpc_client_create_order", payload, activeConfig)
                parseCreateOrderResult(raw, cleanPkg)
            }
        }

    private fun supabaseBuilder(
        url: String,
        activeConfig: CoinServerConfig = config
    ): Request.Builder {
        return Request.Builder()
            .url(url)
            .addHeader("apikey", activeConfig.supabaseAnonKey)
            .addHeader("Authorization", "Bearer ${activeConfig.supabaseAnonKey}")
            .addHeader("Accept", "application/json")
    }

    private fun executeRpc(
        rpcName: String,
        body: JSONObject,
        activeConfig: CoinServerConfig = config
    ): String {
        val url = "${activeConfig.supabaseUrl}/rest/v1/rpc/$rpcName"
        val req = supabaseBuilder(url, activeConfig)
            .post(body.toString().toRequestBody(jsonMediaType))
            .addHeader("Content-Type", "application/json")
            .build()
        return executeHttp(req)
    }

    private fun executeHttp(request: Request): String {
        val response = try {
            httpClient.newCall(request).execute()
        } catch (_: IOException) {
            throw CoinServerException(
                CoinErrorType.OFFLINE_OR_TIMEOUT,
                "Tidak dapat menjangkau Supabase Coin Server. Periksa koneksi internet Anda."
            )
        }
        return response.use { resp ->
            val bodyStr = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw mapHttpOrPayloadError(resp.code, bodyStr)
            }
            bodyStr
        }
    }

    companion object {
        private const val PACKAGE_SELECT_COLUMNS =
            "id,name,package_type,coin_amount,duration_months,price_idr,description,qr_code_url,is_active,sort_order,discount_percent,service_fee_percent,tax_percent,promo_active,promo_poster_url,promo_interval_minutes"

        fun normalizePhone08(raw: String): String {
            val digits = raw.filter { it.isDigit() }
            if (digits.isEmpty()) {
                throw CoinServerException(
                    CoinErrorType.INVALID_PHONE,
                    "Nomor WhatsApp wajib diisi dalam format 08xxxxxxxxxx."
                )
            }
            val normalized = when {
                digits.startsWith("6208") -> "0" + digits.drop(3)
                digits.startsWith("62") -> "0" + digits.drop(2)
                digits.startsWith("8") -> "0$digits"
                else -> digits
            }
            if (!normalized.startsWith("08") || normalized.length !in 10..14) {
                throw CoinServerException(
                    CoinErrorType.INVALID_PHONE,
                    "Nomor WhatsApp tidak valid. Gunakan format 08xxxxxxxxxx (10-14 digit)."
                )
            }
            return normalized
        }

        internal fun parseStatusSnapshot(root: JSONObject): CoinStatusSnapshot {
            val clientObj = root.optJSONObject("client") ?: root
            val paymentObj = root.optJSONObject("payment_info") ?: JSONObject()
            val ordersArr = root.optJSONArray("recent_orders") ?: JSONArray()

            val client = CoinClientStatus(
                noWa = clientObj.optString("no_wa", ""),
                customerName = clientObj.optString("customer_name", "").takeIf { it != "null" } ?: "",
                coinFree = clientObj.optInt("coin_free", 0),
                coinReguler = clientObj.optInt("coin_reguler", 0),
                coinCadangan = clientObj.optInt("coin_cadangan", 0),
                totalCoins = clientObj.optInt(
                    "total_coins",
                    clientObj.optInt("coin_free", 0) +
                        clientObj.optInt("coin_reguler", 0) +
                        clientObj.optInt("coin_cadangan", 0)
                ),
                isUnlimited = clientObj.optBoolean("is_unlimited", false),
                unlimitedUntil = clientObj.optString("unlimited_until", "").takeIf { it.isNotBlank() && it != "null" },
                freeResetMonth = clientObj.optString("free_reset_month", "").takeIf { it != "null" } ?: "",
                lowCoinWarning = clientObj.optBoolean("low_coin_warning", false),
                cadanganTerpakai = clientObj.optInt("cadangan_terpakai", 0),
                cadanganResetAt = clientObj.optString("cadangan_reset_at", "").takeIf { it != "null" } ?: "",
                stopNextDay = clientObj.optBoolean("stop_next_day", false),
                isBlockedNextDay = clientObj.optBoolean("is_blocked_next_day", false),
                stopTriggeredDate = clientObj.optString("stop_triggered_date", "").takeIf { it.isNotBlank() && it != "null" },
                usedCoinAccumulator = clientObj.optInt("used_coin_accumulator", 0),
                serverPurchaseUnits = clientObj.optInt("server_purchase_units", 0)
            )

            val paymentInfo = CoinPaymentInfo(
                adminWa = paymentObj.optString("admin_wa", "081234567890").takeIf { it.isNotBlank() && it != "null" } ?: "081234567890",
                bankName = paymentObj.optString("bank_name", "BCA").takeIf { it.isNotBlank() && it != "null" } ?: "BCA",
                bankAccountNo = paymentObj.optString("bank_account_no", "1234567890").takeIf { it.isNotBlank() && it != "null" } ?: "1234567890",
                bankAccountName = paymentObj.optString("bank_account_name", "PT Coin Server Nusantara").takeIf { it.isNotBlank() && it != "null" } ?: "PT Coin Server Nusantara",
                qrCodeUrl = paymentObj.optString("qr_code_url", "").takeIf { it.isNotBlank() && it != "null" } ?: "",
                defaultFreeCoins = paymentObj.optInt("default_free_coins", 300),
                defaultCadanganCoins = paymentObj.optInt("default_cadangan_coins", 100)
            )

            val recentOrders = buildList {
                for (i in 0 until ordersArr.length()) {
                    val o = ordersArr.optJSONObject(i) ?: continue
                    val code = o.optString("order_code", o.optString("id", ""))
                    if (code.isBlank()) continue
                    add(parseOrderObject(o, paymentInfo))
                }
            }

            return CoinStatusSnapshot(
                client = client,
                paymentInfo = paymentInfo,
                recentOrders = recentOrders,
                serverTimeJakarta = root.optString("server_time_jakarta", "").takeIf { it != "null" } ?: "",
                maintenanceMode = root.optBoolean("maintenance", root.optBoolean("maintenance_mode", false)),
                maintenanceMessage = root.optString("maintenance_message", "").takeIf { it != "null" } ?: "",
                isBlocked = root.optBoolean("is_blocked", false),
                blockReason = root.optString("block_reason", "").takeIf { it != "null" } ?: ""
            )
        }

        internal fun parsePackagesJson(raw: String): List<CoinPackage> {
            val trimmed = raw.trim()
            val arr = when {
                trimmed.startsWith("[") -> JSONArray(trimmed)
                trimmed.startsWith("{") -> JSONObject(trimmed).optJSONArray("packages") ?: return emptyList()
                else -> return emptyList()
            }
            return buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val active = if (o.has("is_active")) o.optBoolean("is_active", true) else true
                    if (!active) continue
                    add(
                        CoinPackage(
                            id = o.optString("id", ""),
                            name = o.optString("name", ""),
                            packageType = o.optString("package_type", "COIN"),
                            coinAmount = o.optInt("coin_amount", 0),
                            durationMonths = o.optInt("duration_months", 0),
                            priceIdr = o.optLong("price_idr", 0L),
                            serviceFeePercent = o.optDouble("service_fee_percent", 0.0).takeIf { !it.isNaN() } ?: 0.0,
                            taxPercent = o.optDouble("tax_percent", 0.0).takeIf { !it.isNaN() } ?: 0.0,
                            discountPercent = o.optDouble("discount_percent", 0.0).takeIf { !it.isNaN() } ?: 0.0,
                            promoActive = o.optBoolean("promo_active", false),
                            promoPosterUrl = o.optString("promo_poster_url", "").takeIf { it.isNotBlank() && it != "null" } ?: "",
                            promoIntervalMinutes = o.optInt("promo_interval_minutes", 0).coerceAtLeast(0),
                            description = o.optString("description", "").takeIf { it.isNotBlank() && it != "null" } ?: "",
                            qrCodeUrl = o.optString("qr_code_url", "").takeIf { it.isNotBlank() && it != "null" } ?: "",
                            isActive = true,
                            sortOrder = o.optInt("sort_order", i + 1)
                        )
                    )
                }
            }.filter { it.id.isNotBlank() && it.name.isNotBlank() }
                .sortedBy { it.sortOrder }
        }

        internal fun parseConsumeResult(
            raw: String,
            actionType: String,
            defaultCharged: Int? = null
        ): CoinConsumeResult {
            val json = JSONObject(raw)
            checkBusinessErrorJson(json)
            val clientObj = json.optJSONObject("client")
            val parsedClient = if (clientObj != null) {
                parseStatusSnapshot(JSONObject().put("client", clientObj)).client
            } else null
            val fallbackCharge = defaultCharged ?: if (actionType == "EKSPOR") 50 else 1
            val charged = json.optInt(
                "charged_coins",
                json.optInt(
                    "coins_charged",
                    json.optInt("charged", if (parsedClient?.isUnlimited == true) 0 else fallbackCharge)
                )
            )
            return CoinConsumeResult(
                success = json.optBoolean("success", true),
                actionType = actionType,
                coinsCharged = charged,
                client = parsedClient,
                message = json.optString("message", "").takeIf { it != "null" } ?: ""
            )
        }

        internal fun parseCreateOrderResult(raw: String, fallbackPackageId: String): CoinCreateOrderResult {
            val json = JSONObject(raw)
            checkBusinessErrorJson(json)
            val paymentObj = json.optJSONObject("payment_info") ?: JSONObject()
            val fallbackPayment = CoinPaymentInfo(
                adminWa = paymentObj.optString("admin_wa", json.optString("admin_wa", "081234567890")).takeIf { it.isNotBlank() && it != "null" } ?: "081234567890",
                bankName = paymentObj.optString("bank_name", json.optString("bank_name", "BCA")).takeIf { it.isNotBlank() && it != "null" } ?: "BCA",
                bankAccountNo = paymentObj.optString("bank_account_no", json.optString("bank_account_no", "1234567890")).takeIf { it.isNotBlank() && it != "null" } ?: "1234567890",
                bankAccountName = paymentObj.optString("bank_account_name", json.optString("bank_account_name", "PT Coin Server Nusantara")).takeIf { it.isNotBlank() && it != "null" } ?: "PT Coin Server Nusantara",
                qrCodeUrl = paymentObj.optString("qr_code_url", json.optString("qr_code_url", "")).takeIf { it.isNotBlank() && it != "null" } ?: ""
            )
            val orderObj = json.optJSONObject("order") ?: json
            val order = parseOrderObject(orderObj, fallbackPayment, fallbackPackageId)
            return CoinCreateOrderResult(
                order = order,
                paymentInfo = fallbackPayment,
                message = json.optString("message", "Order ${order.orderCode} berhasil dibuat.")
            )
        }

        private fun parseOrderObject(
            o: JSONObject,
            payment: CoinPaymentInfo,
            fallbackPackageId: String = ""
        ): CoinOrderSummary {
            val code = o.optString("order_code", o.optString("id", ""))
            val pkgName = o.optString("package_name", o.optString("name", ""))
            val amount = o.optLong("amount_idr", o.optLong("price_idr", 0L))
            val qrUrl = o.optString("qr_code_url", payment.qrCodeUrl).takeIf { it.isNotBlank() && it != "null" } ?: ""
            val bankName = o.optString("bank_name", payment.bankName).takeIf { it.isNotBlank() && it != "null" } ?: payment.bankName
            val bankAcc = o.optString("bank_account_no", payment.bankAccountNo).takeIf { it.isNotBlank() && it != "null" } ?: payment.bankAccountNo
            val bankHolder = o.optString("bank_account_name", payment.bankAccountName).takeIf { it.isNotBlank() && it != "null" } ?: payment.bankAccountName
            val adminWa = o.optString("admin_wa", payment.adminWa).takeIf { it.isNotBlank() && it != "null" } ?: payment.adminWa
            val qrPayload = o.optString("qr_payload", o.optString("qr_string", "")).takeIf { it.isNotBlank() && it != "null" }
                ?: "KASIRKU-ORDER|$code|NOMINAL=$amount|BANK=$bankName:$bankAcc ($bankHolder)"
            return CoinOrderSummary(
                orderCode = code,
                packageId = o.optString("package_id", fallbackPackageId).takeIf { it != "null" } ?: fallbackPackageId,
                packageName = pkgName.takeIf { it != "null" } ?: "",
                packageType = o.optString("package_type", "").takeIf { it != "null" } ?: "",
                coinAmount = o.optInt("coin_amount", 0),
                durationMonths = o.optInt("duration_months", 0),
                amountIdr = amount,
                status = o.optString("status", "PENDING"),
                createdAt = o.optString("created_at", "").takeIf { it != "null" } ?: "",
                processedAt = o.optString("processed_at", "").takeIf { it != "null" } ?: "",
                qrPayload = qrPayload,
                qrCodeUrl = qrUrl,
                bankName = bankName,
                bankAccountNo = bankAcc,
                bankAccountName = bankHolder,
                adminWa = adminWa
            )
        }

        fun isDeviceLockedError(err: Throwable?): Boolean {
            var current: Throwable? = err
            var depth = 0
            while (current != null && depth < 5) {
                if (current is CoinServerException && current.errorType == CoinErrorType.DEVICE_LOCKED) {
                    return true
                }
                val msg = current.message.orEmpty().lowercase()
                if ("device_locked" in msg ||
                    "device locked" in msg ||
                    "terkunci pada perangkat lain" in msg ||
                    "terkunci di perangkat lain" in msg
                ) {
                    return true
                }
                current = current.cause
                depth++
            }
            return false
        }

        internal fun isInvalidActionTypeError(err: Throwable?): Boolean {
            var current: Throwable? = err
            var depth = 0
            while (current != null && depth < 5) {
                val msg = current.message.orEmpty().lowercase()
                if ("invalid action type" in msg ||
                    "unknown action" in msg ||
                    "unsupported action" in msg ||
                    "invalid action" in msg ||
                    "invalid input value" in msg ||
                    "22p02" in msg ||
                    ("p0001" in msg && ("action" in msg || "aksi" in msg || "type" in msg)) ||
                    "tidak dikenal" in msg ||
                    ("jenis aksi" in msg && ("tidak valid" in msg || "salah" in msg || "ditolak" in msg)) ||
                    ("action_type" in msg && ("invalid" in msg || "tidak valid" in msg || "check constraint" in msg || "enum" in msg || "not allowed" in msg)) ||
                    ("action type" in msg && ("invalid" in msg || "tidak valid" in msg || "unsupported" in msg || "not allowed" in msg))
                ) {
                    return true
                }
                current = current.cause
                depth++
            }
            return false
        }

        private fun isDeviceLockedPayloadOrMessage(code: String, rawMessage: String): Boolean {
            val codeLower = code.trim().lowercase()
            val msgLower = rawMessage.lowercase()
            return "device_locked" in codeLower ||
                "device_locked" in msgLower ||
                "device locked" in msgLower ||
                "terkunci" in msgLower ||
                "perangkat lain" in msgLower
        }

        private fun checkBusinessErrorJson(json: JSONObject) {
            val errCode = json.optString("error_code", json.optString("code", "")).trim()
            val candidateMsg = json.optString("message", json.optString("error", "")).trim()
            if (isDeviceLockedPayloadOrMessage(errCode, candidateMsg)) {
                throw CoinServerException(
                    CoinErrorType.DEVICE_LOCKED,
                    CoinRuleHelper.DEVICE_LOCKED_MESSAGE
                )
            }
            if (json.has("ok") && !json.optBoolean("ok", true)) {
                val msg = json.optString("message", json.optString("error", "Permintaan ditolak oleh Coin Server."))
                throw classifyMessage(msg, code = errCode)
            }
            if (json.has("success") && !json.optBoolean("success", true)) {
                val msg = json.optString("message", json.optString("error", "Permintaan ditolak oleh Coin Server."))
                throw classifyMessage(msg, code = errCode)
            }
            val errStr = json.optString("error", "").takeIf { it.isNotBlank() && it != "null" }
            if (errStr != null) {
                throw classifyMessage(json.optString("message", errStr), code = errCode)
            }
        }

        private fun mapHttpOrPayloadError(statusCode: Int, body: String): CoinServerException {
            var extractedCode = ""
            val extracted = runCatching {
                val obj = JSONObject(body)
                extractedCode = obj.optString("error_code", obj.optString("code", "")).trim()
                obj.optString("message", obj.optString("error", obj.optString("hint", body)))
            }.getOrDefault(body).ifBlank { "HTTP $statusCode" }
            return classifyMessage(extracted, statusCode, extractedCode)
        }

        internal fun classifyMessage(
            rawMessage: String,
            statusCode: Int = 400,
            code: String = ""
        ): CoinServerException {
            val lower = rawMessage.lowercase()
            val codeUpper = code.trim().uppercase()
            return when {
                isDeviceLockedPayloadOrMessage(code, rawMessage) ->
                    CoinServerException(
                        CoinErrorType.DEVICE_LOCKED,
                        CoinRuleHelper.DEVICE_LOCKED_MESSAGE
                    )
                "UNAUTHORIZED_CLIENT_BUILD" in codeUpper || "unauthorized_client_build" in lower || "signature" in lower ->
                    CoinServerException(
                        CoinErrorType.UNAUTHORIZED_CLIENT_BUILD,
                        rawMessage.ifBlank { "Signature aplikasi tidak valid / tidak terdaftar pada Admin Server." }
                    )
                "CLIENT_BLOCKED" in codeUpper || "blocked" in lower || "diblokir" in lower || "nonaktif" in lower || "suspended" in lower ->
                    CoinServerException(
                        CoinErrorType.CLIENT_BLOCKED,
                        rawMessage.ifBlank { "Akun client sedang diblokir oleh Coin Server. Hubungi Admin Server." }
                    )
                "NEXT_DAY_STOPPED" in codeUpper || "NEXT_DAY_BLOCKED" in codeUpper || "STOP_NEXT_DAY" in codeUpper ||
                    "next_day" in lower || "besok" in lower || "exhausted" in lower || "coin habis" in lower ->
                    CoinServerException(
                        CoinErrorType.NEXT_DAY_BLOCKED,
                        rawMessage.ifBlank { "Coin habis dan diblokir di hari berikutnya. Silakan top up di Pusat Coin." }
                    )
                "INSUFFICIENT_COINS" in codeUpper || "insufficient" in lower || "tidak mencukupi" in lower ||
                    "tidak cukup" in lower || "saldo habis" in lower || "kurang" in lower ->
                    CoinServerException(
                        CoinErrorType.INSUFFICIENT_COINS,
                        rawMessage.ifBlank { "Saldo coin tidak mencukupi. Silakan isi ulang di Pusat Coin." }
                    )
                "MAINTENANCE" in codeUpper || "maintenance" in lower || "pemeliharaan" in lower ->
                    CoinServerException(
                        CoinErrorType.MAINTENANCE,
                        rawMessage.ifBlank { "Coin Server sedang dalam pemeliharaan. Coba lagi beberapa saat." }
                    )
                "INVALID_PHONE" in codeUpper || "no_wa" in lower || "nomor" in lower || "phone" in lower ->
                    CoinServerException(
                        CoinErrorType.INVALID_PHONE,
                        rawMessage.ifBlank { "Nomor WhatsApp 08... tidak valid." }
                    )
                statusCode >= 500 ->
                    CoinServerException(CoinErrorType.SERVER_ERROR, "Supabase Coin Server sedang gangguan ($statusCode): $rawMessage")
                else ->
                    CoinServerException(CoinErrorType.SERVER_ERROR, rawMessage)
            }
        }
    }
}

/**
 * Lifecycle-aware OkHttp WebSocket listener using the Supabase Realtime Phoenix protocol.
 */
class CoinRealtimeClient(
    private val config: CoinServerConfig = CoinServerConfig(),
    private val scope: CoroutineScope,
    private val deviceIdProvider: (suspend () -> String)? = null,
    private val configProvider: (suspend () -> CoinServerConfig)? = null,
    private val onPackagesOrConfigUpdated: () -> Unit,
    private val onOrderApproved: (orderCode: String, noWa: String) -> Unit = { _, _ -> },
    private val onDeviceLocked: (String) -> Unit = {}
) {
    private val wsHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.SECONDS)
        .writeTimeout(12, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    @Volatile
    private var webSocket: WebSocket? = null
    private var connectJob: Job? = null
    private var heartbeatJob: Job? = null
    private var reconnectJob: Job? = null
    @Volatile
    private var shouldStayConnected = false
    private val refSeq = AtomicInteger(1)
    private val fallbackDeviceId: String by lazy { "AND-${java.util.UUID.randomUUID()}" }

    private suspend fun resolveDeviceId(): String {
        val provided = runCatching { deviceIdProvider?.invoke()?.trim().orEmpty() }.getOrDefault("")
        return provided.ifBlank { fallbackDeviceId }
    }

    private suspend fun resolveConfig(): CoinServerConfig {
        return runCatching { configProvider?.invoke() }.getOrNull() ?: config
    }

    fun connect() {
        shouldStayConnected = true
        if (webSocket != null || connectJob?.isActive == true) return
        connectJob = scope.launch(Dispatchers.IO) {
            resolveDeviceId()
            val activeConfig = resolveConfig()
            if (!activeConfig.isConfigured) return@launch
            if (shouldStayConnected && webSocket == null) {
                openSocket(activeConfig)
            }
        }
    }

    fun disconnect() {
        shouldStayConnected = false
        connectJob?.cancel()
        connectJob = null
        reconnectJob?.cancel()
        reconnectJob = null
        heartbeatJob?.cancel()
        heartbeatJob = null
        webSocket?.close(1000, "background")
        webSocket = null
    }

    private fun openSocket(activeConfig: CoinServerConfig = config) {
        if (!activeConfig.isConfigured) return
        val baseWs = activeConfig.supabaseUrl
            .trim()
            .trimEnd('/')
            .replaceFirst("https://", "wss://")
            .replaceFirst("http://", "ws://")
        val encodedKey = URLEncoder.encode(activeConfig.supabaseAnonKey, "UTF-8")
        val wsUrl = "$baseWs/realtime/v1/websocket?apikey=$encodedKey&vsn=1.0.0"
        val req = Request.Builder().url(wsUrl).build()

        webSocket = wsHttpClient.newWebSocket(req, object : WebSocketListener() {
            override fun onOpen(ws: WebSocket, response: Response) {
                joinPhoenixChannel(
                    ws = ws,
                    topic = "realtime:mahika-client-config-sync",
                    table = "coin_packages"
                )
                joinPhoenixChannel(
                    ws = ws,
                    topic = "realtime:mahika-client-sync",
                    table = "coin_orders"
                )
                startHeartbeat(ws)
            }

            override fun onMessage(ws: WebSocket, text: String) {
                handleIncomingMessage(text)
            }

            override fun onClosing(ws: WebSocket, code: Int, reason: String) {
                ws.close(1000, null)
            }

            override fun onClosed(ws: WebSocket, code: Int, reason: String) {
                if (webSocket === ws) webSocket = null
                heartbeatJob?.cancel()
                scheduleReconnectIfNeeded()
            }

            override fun onFailure(ws: WebSocket, t: Throwable, response: Response?) {
                if (webSocket === ws) webSocket = null
                heartbeatJob?.cancel()
                scheduleReconnectIfNeeded()
            }
        })
    }

    private fun joinPhoenixChannel(ws: WebSocket, topic: String, table: String) {
        val joinMsg = JSONObject().apply {
            put("topic", topic)
            put("event", "phx_join")
            put("ref", refSeq.getAndIncrement().toString())
            put(
                "payload",
                JSONObject().put(
                    "config",
                    JSONObject()
                        .put("broadcast", JSONObject().put("self", false))
                        .put("presence", JSONObject().put("key", ""))
                        .put(
                            "postgres_changes",
                            JSONArray().put(
                                JSONObject()
                                    .put("event", "*")
                                    .put("schema", "public")
                                    .put("table", table)
                            )
                        )
                )
            )
        }
        ws.send(joinMsg.toString())
    }

    private fun startHeartbeat(ws: WebSocket) {
        heartbeatJob?.cancel()
        heartbeatJob = scope.launch(Dispatchers.IO) {
            while (isActive && shouldStayConnected && webSocket === ws) {
                delay(25_000L)
                val hb = JSONObject()
                    .put("topic", "phoenix")
                    .put("event", "heartbeat")
                    .put("payload", JSONObject())
                    .put("ref", "hb-${refSeq.getAndIncrement()}")
                    .toString()
                if (!ws.send(hb)) break
            }
        }
    }

    private fun scheduleReconnectIfNeeded() {
        if (!shouldStayConnected) return
        if (reconnectJob?.isActive == true) return
        reconnectJob = scope.launch(Dispatchers.IO) {
            delay(8_000L)
            val activeConfig = resolveConfig()
            if (shouldStayConnected && webSocket == null && activeConfig.isConfigured) {
                openSocket(activeConfig)
            }
        }
    }

    internal fun handleIncomingMessage(raw: String) {
        runCatching {
            val envelope = JSONObject(raw)
            val rawEvent = envelope.optString("event", "").trim()
            val payload = envelope.optJSONObject("payload") ?: JSONObject()

            val payloadCode = payload.optString("code", payload.optString("error_code", "")).uppercase()
            val payloadMsg = payload.optString("message", payload.optString("error", "")).uppercase()
            if ("DEVICE_LOCKED" in payloadCode || "DEVICE_LOCKED" in payloadMsg) {
                disconnect()
                onDeviceLocked(CoinRuleHelper.DEVICE_LOCKED_MESSAGE)
                return
            }

            when (rawEvent.lowercase()) {
                "postgres_changes" -> {
                    val data = payload.optJSONObject("data") ?: return
                    val table = data.optString("table", "").lowercase()
                    when (table) {
                        "coin_packages" -> {
                            onPackagesOrConfigUpdated()
                        }
                        "coin_orders" -> {
                            val record = data.optJSONObject("record")
                                ?: data.optJSONObject("new")
                                ?: JSONObject()
                            val status = record.optString("status", "").uppercase()
                            val orderCode = record.optString("order_code", "")
                            val noWa = record.optString("no_wa", "")
                            if (status == "APPROVED" || status == "PAID") {
                                onOrderApproved(orderCode, noWa)
                            }
                            onPackagesOrConfigUpdated()
                        }
                    }
                }
                "broadcast" -> {
                    val broadcastEvent = payload.optString("event", "").lowercase()
                    val inner = payload.optJSONObject("payload") ?: payload
                    val type = inner.optString("type", "").uppercase()
                    when {
                        type == "CONFIG_UPDATED" || type == "PACKAGES_UPDATED" -> {
                            onPackagesOrConfigUpdated()
                        }
                        type == "ORDER_APPROVED" || (broadcastEvent == "sync" && type.isBlank()) -> {
                            val orderCode = inner.optString("order_code", inner.optString("orderCode", ""))
                            val noWa = inner.optString("no_wa", inner.optString("noWa", ""))
                            onOrderApproved(orderCode, noWa)
                            onPackagesOrConfigUpdated()
                        }
                        broadcastEvent == "sync" -> {
                            onPackagesOrConfigUpdated()
                        }
                    }
                }
                else -> {
                    val upperEvent = rawEvent.uppercase()
                    if (upperEvent == "ORDER_APPROVED") {
                        val orderCode = envelope.optString("order_code", envelope.optString("orderCode", ""))
                        val noWa = envelope.optString("no_wa", envelope.optString("noWa", ""))
                        onOrderApproved(orderCode, noWa)
                        onPackagesOrConfigUpdated()
                    } else if (upperEvent == "CONFIG_UPDATED" || upperEvent == "PACKAGES_UPDATED") {
                        onPackagesOrConfigUpdated()
                    }
                }
            }
        }
    }
}
