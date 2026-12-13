package com.example.data.remote

import com.example.BuildConfig
import com.example.domain.model.CashierDeviceRecord
import com.example.domain.model.CoinServerConfig
import com.example.domain.model.DeviceAuditLogRecord
import com.example.domain.model.DeviceTransferRequestRecord
import com.example.domain.model.EmailNormalizer
import com.example.domain.model.PhoneNormalizer
import com.example.domain.model.StoreSettings
import com.example.domain.model.UserAccount
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

data class AuthApiResult(
    val token: String = "",
    val user: UserAccount,
    val storeSettings: StoreSettings? = null,
    val coinPhone: String = "",
    val message: String = "",
    val requiresVerification: Boolean = false,
    val isVerified: Boolean = true,
    val bindingStatus: String = "",
    val deviceRecord: CashierDeviceRecord? = null
)

data class AdminDeviceOverviewResult(
    val devices: List<CashierDeviceRecord> = emptyList(),
    val transferRequests: List<DeviceTransferRequestRecord> = emptyList(),
    val auditLogs: List<DeviceAuditLogRecord> = emptyList()
)

class PrivateApiException(
    val statusCode: Int,
    override val message: String,
    val body: String = "",
    val errorCode: String = ""
) : IOException(message)

object PrivateApiClient {

    const val DEFAULT_API_BASE_URL = "https://mahika.mitraweb.it/kasirku"
    const val STORAGE_BUCKET_IMAGES = "kasir-images"

    @Volatile
    var deviceBindingHeadersProvider: (() -> Triple<String, String, String>)? = null

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val jpegMediaType = "image/jpeg".toMediaType()

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(45, TimeUnit.SECONDS)
        .callTimeout(90, TimeUnit.SECONDS)
        .connectionPool(okhttp3.ConnectionPool(5, 5, TimeUnit.MINUTES))
        .retryOnConnectionFailure(true)
        .build()

    fun resolveDefaultBaseUrl(): String {
        val fromEnv = BuildConfig.VITE_API_BASE_URL.ifBlank { BuildConfig.API_BASE_URL }.trim().trimEnd('/')
        return if (fromEnv.startsWith("https://")) fromEnv else DEFAULT_API_BASE_URL
    }

    fun normalizeBaseUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim().trimEnd('/')
        if (trimmed.isBlank()) return resolveDefaultBaseUrl()
        val withScheme = if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            trimmed
        } else {
            "https://$trimmed"
        }
        var cleaned = withScheme.replace(Regex("(?<!:)/{2,}"), "/").trimEnd('/')
        while (true) {
            val lower = cleaned.lowercase()
            cleaned = when {
                lower.endsWith("/api/index.php") -> cleaned.dropLast("/api/index.php".length).trimEnd('/')
                lower.endsWith("/index.php") -> cleaned.dropLast("/index.php".length).trimEnd('/')
                lower.endsWith("/api") -> cleaned.dropLast("/api".length).trimEnd('/')
                else -> return cleaned.ifBlank { resolveDefaultBaseUrl() }
            }
        }
    }

    fun buildDatabaseTag(baseUrl: String): String {
        val clean = normalizeBaseUrl(baseUrl)
            .removePrefix("https://")
            .removePrefix("http://")
            .substringBefore("/")
            .ifBlank { "mahika.mitraweb.it" }
        return "HOSTING:$clean"
    }

    fun isMissingOptionalResourceError(err: Throwable?): Boolean {
        val e = err as? PrivateApiException ?: return false
        if (e.statusCode == 404 || e.statusCode == 501) return true
        val lower = (e.message + " " + e.body).lowercase()
        return "unknown table" in lower || "doesn't exist" in lower || "route not found" in lower
    }

    fun isVerificationRequiredError(err: Throwable?): Boolean {
        val e = err as? PrivateApiException ?: return false
        if (e.statusCode != 403) return false
        val lower = (e.body + " " + e.message).lowercase()
        return "needs_verification" in lower ||
            "belum diverifikasi" in lower ||
            "\"is_verified\":false" in lower
    }

    fun isAccountPurgedError(err: Throwable?): Boolean {
        val e = err as? PrivateApiException ?: return false
        if (e.statusCode == 410) return true
        val lower = (e.body + " " + e.message).lowercase()
        return "\"account_purged\":true" in lower ||
            "\"account_purged\": true" in lower ||
            "dihapus otomatis" in lower
    }

    fun extractVerificationEmail(err: Throwable?): String {
        val e = err as? PrivateApiException ?: return ""
        val clean = e.body.trim()
        if (!clean.startsWith("{")) return ""
        val fromJson = runCatching { JSONObject(clean).optString("email").trim() }.getOrDefault("")
        if (fromJson.isNotBlank()) return fromJson
        val regex = Regex(""""email"\s*:\s*"([^"]+)"""")
        return regex.find(clean)?.groupValues?.getOrNull(1).orEmpty().trim()
    }

    private fun looksLikeHtml(raw: String): Boolean {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return false
        val lower = trimmed.lowercase()
        return trimmed.startsWith("<") ||
            "<html" in lower ||
            "<!doctype" in lower ||
            "<head" in lower ||
            "<body" in lower
    }

    fun extractReadableError(err: Throwable?): String {
        if (err == null) return "Kesalahan tidak diketahui"
        if (err is PrivateApiException) {
            if (looksLikeHtml(err.body)) {
                return "URL server mengembalikan halaman HTML (${err.statusCode} Not Found), bukan JSON API. Periksa URL Server Hosting (misal: https://mahika.mitraweb.it/kasirku)."
            }
            val parsedMsg = parseErrorMessageFromBody(err.body)
            if (parsedMsg.isNotBlank()) {
                val lowerParsed = parsedMsg.lowercase()
                if ((err.statusCode == 401 || err.statusCode == 403) && "x-client-key" in lowerParsed) {
                    return "$parsedMsg (HTTP ${err.statusCode}) Samakan nilainya di Pengaturan Server & Client Key atau api_client_key di api/config.php."
                }
                if ("1062" in lowerParsed || "duplicate entry" in lowerParsed) {
                    return when {
                        "username" in lowerParsed -> "Username tersebut sudah dipakai oleh akun lain. Silakan buat username lain."
                        "phone" in lowerParsed || "telepon" in lowerParsed -> "Nomor HP sudah terdaftar pada akun lain."
                        else -> "Data duplikat sudah terdaftar pada akun/rekaman lain. Silakan gunakan data berbeda."
                    }
                }
                return parsedMsg
            }
            return when (err.statusCode) {
                401 -> "Sesi tidak valid atau kredensial salah. Silakan login ulang."
                403 -> "Akses ditolak server hosting (403 Forbidden). Periksa X-Client-Key atau status verifikasi akun Anda."
                404 -> "Endpoint server tidak ditemukan (404 Not Found). Pastikan URL Server mengarah ke https://mahika.mitraweb.it/kasirku."
                409 -> "Data sudah terdaftar di server (konflik duplikat)."
                410 -> "Akun dan seluruh data Anda telah dihapus otomatis karena tidak ada aktivitas selama 1 tahun (365 hari). Silakan daftar akun baru."
                422 -> "Data yang dikirim tidak valid. Periksa kembali isian Anda."
                in 500..599 -> "Server hosting mahika.mitraweb.it sedang mengalami gangguan (${err.statusCode})."
                else -> err.message
            }
        }
        if (err is UnknownHostException || err is SocketTimeoutException || err is IOException) {
            return com.example.sync.SyncCoordinator.NETWORK_CHECK_INFO_MESSAGE
        }
        return err.message?.takeIf { it.isNotBlank() } ?: err.javaClass.simpleName
    }

    private fun parseErrorMessageFromBody(body: String): String {
        val clean = body.trim()
        if (!clean.startsWith("{")) return ""
        val fromJson = runCatching {
            val obj = JSONObject(clean)
            obj.optString("message").orEmpty().ifBlank {
                obj.optString("error").orEmpty().ifBlank { obj.optString("detail").orEmpty() }
            }
        }.getOrDefault("")
        if (fromJson.isNotBlank()) return fromJson
        val regex = Regex(""""(?:message|error|detail)"\s*:\s*"([^"]+)"""")
        return regex.find(clean)?.groupValues?.getOrNull(1).orEmpty()
    }

    private fun parseErrorCodeFromBody(body: String): String {
        val clean = body.trim()
        if (!clean.startsWith("{")) return ""
        return runCatching { JSONObject(clean).optString("code").trim() }.getOrDefault("")
    }

    fun sanitizeClientKey(raw: String?): String {
        val trimmed = raw.orEmpty().trim()
        if (trimmed.equals("CONFIGURE_IN_SECRETS_PANEL", ignoreCase = true) ||
            trimmed.equals("CONFIG_IN_SECRETS_PANEL", ignoreCase = true)
        ) {
            return ""
        }
        return trimmed
    }

    private fun buildRequestBuilder(
        url: String,
        authToken: String = "",
        clientKey: String = "",
        cashierEmail: String = "",
        devicePhone: String = "",
        deviceLabel: String = ""
    ): Request.Builder {
        val envKey = sanitizeClientKey(BuildConfig.API_CLIENT_KEY)
        val effectiveKey = sanitizeClientKey(clientKey).ifBlank { envKey }
        val builder = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("X-Server-Code", CoinServerConfig().serverCode)
            .header("X-App-Signature", CoinServerConfig().clientAccessKey)
        if (effectiveKey.isNotBlank()) {
            builder.header("X-Client-Key", effectiveKey)
        }
        if (authToken.isNotBlank()) {
            builder.header("Authorization", "Bearer ${authToken.trim()}")
        }
        val fallbackCtx = deviceBindingHeadersProvider?.invoke()
        val resolvedEmail = cashierEmail.trim().ifBlank { fallbackCtx?.first.orEmpty() }
        val resolvedPhone = devicePhone.trim().ifBlank { fallbackCtx?.second.orEmpty() }
        val resolvedLabel = deviceLabel.trim().ifBlank { fallbackCtx?.third.orEmpty() }
        if (resolvedEmail.isNotBlank()) {
            builder.header("X-Cashier-Email", EmailNormalizer.normalizeStrict(resolvedEmail).ifBlank { resolvedEmail })
        }
        if (resolvedPhone.isNotBlank()) {
            builder.header("X-Device-Phone", PhoneNormalizer.normalize628(resolvedPhone).ifBlank { resolvedPhone })
        }
        if (resolvedLabel.isNotBlank()) {
            builder.header("X-Device-Label", resolvedLabel)
        }
        return builder
    }

    private suspend fun execute(request: Request): String = withContext(Dispatchers.IO) {
        httpClient.newCall(request).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                if (looksLikeHtml(raw)) {
                    throw PrivateApiException(
                        statusCode = resp.code,
                        message = "Server mengembalikan halaman HTML (${resp.code} Not Found), bukan JSON API. Periksa URL Server Hosting Anda.",
                        body = raw
                    )
                }
                val parsed = parseErrorMessageFromBody(raw)
                val parsedCode = parseErrorCodeFromBody(raw)
                throw PrivateApiException(
                    statusCode = resp.code,
                    message = parsed.ifBlank { "HTTP ${resp.code}: ${resp.message}" },
                    body = raw,
                    errorCode = parsedCode
                )
            }
            if (looksLikeHtml(raw)) {
                throw PrivateApiException(
                    statusCode = 404,
                    message = "Server mengembalikan halaman HTML bukan JSON API. Pastikan URL mengarah ke https://mahika.mitraweb.it/kasirku dan .htaccess aktif.",
                    body = raw
                )
            }
            raw
        }
    }

    private suspend fun executeWithWeakNetworkRetry(requestFactory: () -> Request): String =
        com.example.sync.WeakNetworkSyncStabilizer.executeWithWeakNetworkRetry {
            execute(requestFactory())
        }

    suspend fun pingServer(
        baseUrl: String = resolveDefaultBaseUrl(),
        clientKey: String = ""
    ): Long = withContext(Dispatchers.IO) {
        val cleanUrl = normalizeBaseUrl(baseUrl)
        val start = System.currentTimeMillis()
        val raw = executeWithWeakNetworkRetry {
            buildRequestBuilder("$cleanUrl/api/health?check_key=1", clientKey = clientKey)
                .get()
                .build()
        }
        val json = runCatching { JSONObject(raw) }.getOrNull()
        if (json == null || !json.optBoolean("ok", true)) {
            throw PrivateApiException(
                statusCode = 404,
                message = "Respon health server bukan JSON KasirKu yang valid.",
                body = raw
            )
        }
        (System.currentTimeMillis() - start).coerceAtLeast(1L)
    }

    suspend fun testConnection(
        baseUrl: String = resolveDefaultBaseUrl(),
        authToken: String = "",
        clientKey: String = ""
    ): Boolean {
        val cleanUrl = normalizeBaseUrl(baseUrl)
        executeWithWeakNetworkRetry {
            buildRequestBuilder("$cleanUrl/api/health?check_key=1", authToken = authToken, clientKey = clientKey)
                .get()
                .build()
        }
        return true
    }

    suspend fun sendRegistrationOtp(
        baseUrl: String,
        email: String,
        phone: String,
        clientKey: String = ""
    ): String {
        val cleanUrl = normalizeBaseUrl(baseUrl)
        val payload = JSONObject().apply {
            put("email", email.trim())
            put("phone", PhoneNormalizer.normalize628(phone).ifBlank { phone.trim() })
            put("no_telepon", PhoneNormalizer.normalize08OrNull(phone) ?: phone.trim())
        }
        val req = buildRequestBuilder("$cleanUrl/api/auth/send-otp", clientKey = clientKey)
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()
        val raw = execute(req)
        return runCatching {
            JSONObject(raw).optString("message")
        }.getOrDefault("").ifBlank { "Kode verifikasi OTP 6 digit berhasil dikirim ke email." }
    }

    suspend fun resendOtp(
        baseUrl: String,
        email: String,
        phone: String = "",
        clientKey: String = ""
    ): String {
        val cleanUrl = normalizeBaseUrl(baseUrl)
        val payload = JSONObject().apply {
            put("email", email.trim())
            if (phone.isNotBlank()) {
                put("phone", PhoneNormalizer.normalize628(phone).ifBlank { phone.trim() })
                put("no_telepon", PhoneNormalizer.normalize08OrNull(phone) ?: phone.trim())
            }
        }
        val req = buildRequestBuilder("$cleanUrl/api/auth/resend-otp", clientKey = clientKey)
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()
        val raw = execute(req)
        return runCatching {
            JSONObject(raw).optString("message")
        }.getOrDefault("").ifBlank { "Kode OTP 6 digit baru telah dikirim ulang ke email Anda." }
    }

    suspend fun verifyRegistrationOtp(
        baseUrl: String,
        email: String,
        otpCode: String,
        clientKey: String = ""
    ): AuthApiResult {
        val cleanUrl = normalizeBaseUrl(baseUrl)
        val payload = JSONObject().apply {
            put("email", email.trim())
            put("otp_code", otpCode.filter(Char::isDigit).take(6))
        }
        val req = buildRequestBuilder("$cleanUrl/api/auth/verify-otp", clientKey = clientKey)
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()
        val raw = execute(req)
        return parseAuthApiResult(raw, fallbackEmail = email.trim(), fallbackPhone = "")
    }

    suspend fun registerAccount(
        baseUrl: String,
        name: String,
        storeName: String,
        email: String,
        phone: String,
        password: String,
        otpCode: String = "",
        clientKey: String = ""
    ): AuthApiResult {
        val cleanUrl = normalizeBaseUrl(baseUrl)
        val norm628 = PhoneNormalizer.normalize628(phone)
        val norm08 = PhoneNormalizer.normalize08OrNull(phone).orEmpty()
        val payload = JSONObject().apply {
            put("name", name.trim())
            put("nama", name.trim())
            put("store_name", storeName.trim())
            put("nama_warung", storeName.trim())
            put("email", email.trim())
            put("phone", norm628.ifBlank { phone.trim() })
            put("no_telepon", norm628.ifBlank { phone.trim() })
            put("phone_local", norm08)
            put("password", password)
            if (otpCode.isNotBlank()) {
                put("otp_code", otpCode.trim())
            }
        }
        val req = buildRequestBuilder("$cleanUrl/api/auth/register", clientKey = clientKey)
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()
        val raw = execute(req)
        return parseAuthApiResult(raw, fallbackEmail = email.trim(), fallbackPhone = norm628.ifBlank { phone.trim() })
    }

    suspend fun login(
        baseUrl: String,
        identifier: String,
        password: String,
        clientKey: String = ""
    ): AuthApiResult {
        val cleanUrl = normalizeBaseUrl(baseUrl)
        val payload = JSONObject().apply {
            put("identifier", identifier.trim())
            put("username", identifier.trim())
            put("password", password)
        }
        val req = buildRequestBuilder("$cleanUrl/api/auth/login", clientKey = clientKey)
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()
        val raw = execute(req)
        return parseAuthApiResult(raw, fallbackEmail = identifier.trim(), fallbackPhone = "")
    }

    suspend fun loginCashierToken(
        baseUrl: String,
        tokenKasir: String,
        clientKey: String = ""
    ): AuthApiResult {
        val cleanUrl = normalizeBaseUrl(baseUrl)
        val payload = JSONObject().apply {
            put("token_kasir", tokenKasir.trim())
        }
        val req = buildRequestBuilder("$cleanUrl/api/auth/kasir-login", clientKey = clientKey)
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()
        val raw = execute(req)
        return parseAuthApiResult(raw, fallbackEmail = "", fallbackPhone = "")
    }

    suspend fun loginCashierCredentials(
        baseUrl: String,
        username: String,
        password: String,
        tokenKasir: String,
        clientKey: String = "",
        cashierEmail: String = "",
        devicePhone: String = "",
        deviceLabel: String = ""
    ): AuthApiResult {
        val cleanUrl = normalizeBaseUrl(baseUrl)
        val normEmail = EmailNormalizer.normalizeStrict(cashierEmail)
        val normPhone = PhoneNormalizer.normalize628(devicePhone)
        val payload = JSONObject().apply {
            put("username", username.trim())
            put("password", password)
            put("token_kasir", tokenKasir.trim())
            if (normEmail.isNotBlank()) put("cashier_email", normEmail)
            if (normPhone.isNotBlank()) put("device_phone", normPhone)
            if (deviceLabel.isNotBlank()) put("device_label", deviceLabel.trim())
        }
        val endpoint = if (normEmail.isNotBlank() && normPhone.isNotBlank()) {
            "$cleanUrl/api/auth/device-bind-login"
        } else {
            "$cleanUrl/api/auth/kasir-login"
        }
        val req = buildRequestBuilder(
            url = endpoint,
            clientKey = clientKey,
            cashierEmail = normEmail,
            devicePhone = normPhone,
            deviceLabel = deviceLabel
        ).post(payload.toString().toRequestBody(jsonMediaType)).build()
        val raw = execute(req)
        return parseAuthApiResult(
            raw = raw,
            fallbackEmail = normEmail.ifBlank { username.trim() },
            fallbackPhone = normPhone
        )
    }

    suspend fun logoutDeviceSession(
        baseUrl: String,
        authToken: String,
        clientKey: String = ""
    ) {
        if (authToken.isBlank()) return
        val cleanUrl = normalizeBaseUrl(baseUrl)
        val req = buildRequestBuilder("$cleanUrl/api/auth/device-logout", authToken = authToken, clientKey = clientKey)
            .post("{}".toRequestBody(jsonMediaType))
            .build()
        runCatching { execute(req) }
    }

    suspend fun requestPhoneChangeOtp(
        baseUrl: String,
        email: String,
        newPhone: String,
        reason: String = "Ganti nomor HP akun",
        deviceLabel: String = "Bebas Device",
        authToken: String = "",
        clientKey: String = ""
    ): String {
        val cleanUrl = normalizeBaseUrl(baseUrl)
        val normEmail = EmailNormalizer.normalizeStrict(email).ifBlank { email.trim().lowercase() }
        val normPhone = PhoneNormalizer.normalize628(newPhone).ifBlank { newPhone.trim() }
        val payload = JSONObject().apply {
            put("email", normEmail)
            put("new_phone", normPhone)
            put("reason", reason.trim())
            put("device_label", deviceLabel.trim().ifBlank { "Bebas Device" })
        }
        val req = buildRequestBuilder(
            url = "$cleanUrl/api/auth/request-phone-change-otp",
            authToken = authToken,
            clientKey = clientKey
        ).post(payload.toString().toRequestBody(jsonMediaType)).build()
        val raw = execute(req)
        return runCatching { JSONObject(raw).optString("message") }
            .getOrDefault("")
            .ifBlank { "Kode OTP 6 digit telah dikirim ke email $normEmail." }
    }

    suspend fun verifyPhoneChangeOtp(
        baseUrl: String,
        email: String,
        newPhone: String,
        otpCode: String,
        deviceLabel: String = "Bebas Device",
        authToken: String = "",
        clientKey: String = ""
    ): AuthApiResult {
        val cleanUrl = normalizeBaseUrl(baseUrl)
        val normEmail = EmailNormalizer.normalizeStrict(email).ifBlank { email.trim().lowercase() }
        val normPhone = PhoneNormalizer.normalize628(newPhone).ifBlank { newPhone.trim() }
        val payload = JSONObject().apply {
            put("email", normEmail)
            put("new_phone", normPhone)
            put("otp_code", otpCode.filter(Char::isDigit).take(6))
            put("device_label", deviceLabel.trim().ifBlank { "Bebas Device" })
        }
        val req = buildRequestBuilder(
            url = "$cleanUrl/api/auth/verify-phone-change-otp",
            authToken = authToken,
            clientKey = clientKey
        ).post(payload.toString().toRequestBody(jsonMediaType)).build()
        val raw = execute(req)
        return parseAuthApiResult(raw, fallbackEmail = normEmail, fallbackPhone = normPhone)
    }

    suspend fun requestDeviceTransfer(
        baseUrl: String,
        cashierEmail: String,
        requestedDevicePhone: String,
        deviceLabel: String,
        reason: String,
        sendOtp: Boolean = true,
        clientKey: String = ""
    ): String {
        val cleanUrl = normalizeBaseUrl(baseUrl)
        val payload = JSONObject().apply {
            put("cashier_email", EmailNormalizer.normalizeStrict(cashierEmail).ifBlank { cashierEmail.trim() })
            put("requested_device_phone", PhoneNormalizer.normalize628(requestedDevicePhone).ifBlank { requestedDevicePhone.trim() })
            put("device_label", deviceLabel.trim())
            put("reason", reason.trim())
            put("send_otp", true)
        }
        val req = buildRequestBuilder("$cleanUrl/api/device/request-transfer", clientKey = clientKey)
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()
        val raw = execute(req)
        return runCatching { JSONObject(raw).optString("message") }
            .getOrDefault("")
            .ifBlank { "Kode OTP ganti nomor HP berhasil dikirim ke email terdaftar." }
    }

    suspend fun verifyDeviceTransferOtp(
        baseUrl: String,
        cashierEmail: String,
        newDevicePhone: String,
        deviceLabel: String,
        otpCode: String,
        clientKey: String = ""
    ): String {
        val cleanUrl = normalizeBaseUrl(baseUrl)
        val payload = JSONObject().apply {
            put("cashier_email", EmailNormalizer.normalizeStrict(cashierEmail).ifBlank { cashierEmail.trim() })
            put("new_device_phone", PhoneNormalizer.normalize628(newDevicePhone).ifBlank { newDevicePhone.trim() })
            put("device_label", deviceLabel.trim())
            put("otp_code", otpCode.filter(Char::isDigit).take(6))
        }
        val req = buildRequestBuilder("$cleanUrl/api/device/verify-transfer-otp", clientKey = clientKey)
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()
        val raw = execute(req)
        return runCatching { JSONObject(raw).optString("message") }
            .getOrDefault("")
            .ifBlank { "Nomor HP berhasil diganti via OTP email." }
    }

    suspend fun fetchAdminDevicesAndLogs(
        baseUrl: String,
        authToken: String,
        clientKey: String = ""
    ): AdminDeviceOverviewResult {
        val cleanUrl = normalizeBaseUrl(baseUrl)
        val req = buildRequestBuilder("$cleanUrl/api/admin/devices", authToken = authToken, clientKey = clientKey)
            .get()
            .build()
        val raw = execute(req)
        val root = JSONObject(raw)
        val devicesArr = root.optJSONArray("devices") ?: JSONArray()
        val reqArr = root.optJSONArray("transfer_requests") ?: JSONArray()
        val logArr = root.optJSONArray("audit_logs") ?: JSONArray()

        val devices = List(devicesArr.length()) { idx ->
            val o = devicesArr.optJSONObject(idx) ?: return@List null
            CashierDeviceRecord(
                devicePhone = o.optString("device_phone"),
                deviceLabel = o.optString("device_label"),
                statusDevice = o.optString("status_device", "ACTIVE"),
                boundEmail = o.optString("bound_email"),
                boundAt = o.optLong("bound_at", 0L),
                lastSeen = o.optLong("last_seen", 0L)
            )
        }.filterNotNull()

        val transfers = List(reqArr.length()) { idx ->
            val o = reqArr.optJSONObject(idx) ?: return@List null
            DeviceTransferRequestRecord(
                id = o.optString("id"),
                cashierEmail = o.optString("cashier_email"),
                oldDevicePhone = o.optString("old_device_phone"),
                requestedDevicePhone = o.optString("requested_device_phone"),
                deviceLabel = o.optString("device_label"),
                reason = o.optString("reason"),
                status = o.optString("status", "PENDING"),
                reviewedBy = o.optString("reviewed_by"),
                reviewedAt = o.optLong("reviewed_at", 0L),
                createdAtMs = o.optLong("created_at_ms", 0L)
            )
        }.filterNotNull()

        val logs = List(logArr.length()) { idx ->
            val o = logArr.optJSONObject(idx) ?: return@List null
            DeviceAuditLogRecord(
                id = o.optString("id"),
                eventType = o.optString("event_type"),
                cashierEmail = o.optString("cashier_email"),
                devicePhone = o.optString("device_phone"),
                previousDevicePhone = o.optString("previous_device_phone"),
                actor = o.optString("actor"),
                status = o.optString("status", "INFO"),
                detail = o.optString("detail"),
                createdAtMs = o.optLong("created_at_ms", 0L)
            )
        }.filterNotNull()

        return AdminDeviceOverviewResult(devices, transfers, logs)
    }

    suspend fun adminUnbindDevice(
        baseUrl: String,
        authToken: String,
        cashierEmail: String,
        devicePhone: String,
        clientKey: String = ""
    ): String {
        val cleanUrl = normalizeBaseUrl(baseUrl)
        val payload = JSONObject().apply {
            if (cashierEmail.isNotBlank()) put("cashier_email", EmailNormalizer.normalizeStrict(cashierEmail))
            if (devicePhone.isNotBlank()) put("device_phone", PhoneNormalizer.normalize628(devicePhone))
        }
        val req = buildRequestBuilder("$cleanUrl/api/admin/devices/unbind", authToken = authToken, clientKey = clientKey)
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()
        val raw = execute(req)
        return runCatching { JSONObject(raw).optString("message") }.getOrDefault("Ikatan perangkat dilepas.")
    }

    suspend fun adminTransferDevice(
        baseUrl: String,
        authToken: String,
        cashierEmail: String,
        newDevicePhone: String,
        newDeviceLabel: String,
        otpCode: String = "",
        clientKey: String = ""
    ): String {
        val cleanUrl = normalizeBaseUrl(baseUrl)
        val cleanOtp = otpCode.filter(Char::isDigit).take(6)
        val payload = JSONObject().apply {
            put("cashier_email", EmailNormalizer.normalizeStrict(cashierEmail))
            put("new_device_phone", PhoneNormalizer.normalize628(newDevicePhone))
            put("new_device_label", newDeviceLabel.trim())
            if (cleanOtp.isNotBlank()) {
                put("otp_code", cleanOtp)
            }
        }
        val req = buildRequestBuilder("$cleanUrl/api/admin/devices/transfer", authToken = authToken, clientKey = clientKey)
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()
        val raw = execute(req)
        return runCatching { JSONObject(raw).optString("message") }.getOrDefault("Nomor HP kasir diperbarui.")
    }

    suspend fun adminBlockDeviceOrAccount(
        baseUrl: String,
        authToken: String,
        cashierEmail: String,
        devicePhone: String,
        blocked: Boolean,
        clientKey: String = ""
    ): String {
        val cleanUrl = normalizeBaseUrl(baseUrl)
        val payload = JSONObject().apply {
            if (cashierEmail.isNotBlank()) put("cashier_email", EmailNormalizer.normalizeStrict(cashierEmail))
            if (devicePhone.isNotBlank()) put("device_phone", PhoneNormalizer.normalize628(devicePhone))
            put("blocked", blocked)
        }
        val req = buildRequestBuilder("$cleanUrl/api/admin/devices/block", authToken = authToken, clientKey = clientKey)
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()
        val raw = execute(req)
        return runCatching { JSONObject(raw).optString("message") }.getOrDefault("Status blokir diperbarui.")
    }

    private fun parseAuthApiResult(
        raw: String,
        fallbackEmail: String,
        fallbackPhone: String
    ): AuthApiResult {
        val root = JSONObject(raw)
        val dataObj = root.optJSONObject("data") ?: root
        val token = dataObj.optString("token")
            .ifBlank { root.optString("token") }
            .ifBlank { dataObj.optString("session_token") }
            .ifBlank { dataObj.optString("access_token") }
        val userObj = dataObj.optJSONObject("user")
            ?: root.optJSONObject("user")
            ?: dataObj
        val user = UserAccount(
            id = userObj.optString("id").ifBlank { "USR-ADMIN" },
            nama = com.example.domain.model.sanitizeDefaultOwnerName(
                userObj.optString("nama").ifBlank { userObj.optString("name", "") }
            ),
            username = userObj.optString("username").ifBlank { fallbackEmail },
            password = userObj.optString("password", ""),
            role = userObj.optString("role", "Admin"),
            email = userObj.optString("email").ifBlank { fallbackEmail },
            fotoUrl = userObj.optString("foto_url").ifBlank { userObj.optString("avatar_url") },
            noTelepon = userObj.optString("no_telepon").ifBlank {
                userObj.optString("phone").ifBlank { fallbackPhone }
            },
            tokenKasir = userObj.optString("token_kasir"),
            statusAkun = userObj.optString("status_akun", "ACTIVE"),
            activeDevicePhone = userObj.optString("active_device_phone"),
            sessionToken = token
        )
        val storeObj = dataObj.optJSONObject("store_settings") ?: root.optJSONObject("store_settings")
        val store = storeObj?.let { s ->
            StoreSettings(
                namaWarung = s.optString("nama_warung").ifBlank { s.optString("store_name", "Kasir KU") },
                alamat = s.optString("alamat"),
                noTelepon = s.optString("no_telepon").ifBlank { s.optString("phone") },
                catatanStruk = s.optString("catatan_struk", "Terima kasih telah berbelanja!"),
                logoUrl = s.optString("logo_url"),
                printerModul = s.optString("printer_modul", "v1"),
                printerTipe = s.optString("printer_tipe", "Bluetooth"),
                kertasUkuran = s.optString("kertas_ukuran", "58mm"),
                tampilAlamat = s.optBoolean("tampil_alamat", true),
                tampilTelp = s.optBoolean("tampil_telp", true),
                tampilLogo = s.optBoolean("tampil_logo", true),
                serviceFeeEnabled = s.optBoolean("service_fee_enabled", false),
                serviceFeeName = s.optString("service_fee_name", "Biaya Layanan"),
                serviceFeeType = s.optString("service_fee_type", "NOMINAL"),
                serviceFeeValue = s.optLong("service_fee_value", 0L),
                taxEnabled = s.optBoolean("tax_enabled", false),
                taxName = s.optString("tax_name", "Pajak"),
                taxPercent = s.optDouble("tax_percent", 0.0)
            )
        }
        val devObj = dataObj.optJSONObject("device") ?: root.optJSONObject("device")
        val deviceRecord = devObj?.let { d ->
            CashierDeviceRecord(
                devicePhone = d.optString("device_phone", fallbackPhone),
                deviceLabel = d.optString("device_label", "Perangkat Kasir"),
                statusDevice = d.optString("status_device", "ACTIVE"),
                boundEmail = d.optString("bound_email", user.email),
                boundAt = d.optLong("bound_at", 0L),
                lastSeen = d.optLong("last_seen", 0L)
            )
        }
        val coinPhone = dataObj.optString("coin_phone")
            .ifBlank { root.optString("coin_phone") }
            .ifBlank { PhoneNormalizer.normalize08OrNull(user.noTelepon).orEmpty() }
        val message = root.optString("message").ifBlank { dataObj.optString("message") }
        val requiresVerification = root.optBoolean("requires_verification", dataObj.optBoolean("requires_verification", false))
        val isVerified = root.optBoolean("is_verified", dataObj.optBoolean("is_verified", !requiresVerification))
        val bindingStatus = dataObj.optString("binding_status").ifBlank { root.optString("binding_status") }
        return AuthApiResult(
            token = token,
            user = user,
            storeSettings = store,
            coinPhone = coinPhone,
            message = message,
            requiresVerification = requiresVerification,
            isVerified = isVerified,
            bindingStatus = bindingStatus,
            deviceRecord = deviceRecord
        )
    }

    suspend fun fetchTable(
        baseUrl: String,
        authToken: String,
        clientKey: String,
        table: String,
        updatedAfterMs: Long? = null
    ): List<JSONObject> {
        val cleanUrl = normalizeBaseUrl(baseUrl)
        val query = if (updatedAfterMs != null && updatedAfterMs > 0L) {
            "?updated_after_ms=$updatedAfterMs"
        } else {
            ""
        }
        val raw = executeWithWeakNetworkRetry {
            buildRequestBuilder(
                url = "$cleanUrl/api/sync/$table$query",
                authToken = authToken,
                clientKey = clientKey
            ).get().build()
        }.trim()
        if (raw.isEmpty()) return emptyList()
        val array = when {
            raw.startsWith("[") -> JSONArray(raw)
            raw.startsWith("{") -> {
                val obj = JSONObject(raw)
                obj.optJSONArray("rows")
                    ?: obj.optJSONArray("data")
                    ?: obj.optJSONArray("items")
                    ?: JSONArray()
            }
            else -> JSONArray()
        }
        return List(array.length()) { idx -> array.optJSONObject(idx) }.filterNotNull()
    }

    suspend fun upsertRows(
        baseUrl: String,
        authToken: String,
        clientKey: String,
        table: String,
        rows: List<JSONObject>
    ): Int {
        if (rows.isEmpty()) return 0
        val cleanUrl = normalizeBaseUrl(baseUrl)
        var total = 0
        var idx = 0
        while (idx < rows.size) {
            val batchSize = com.example.sync.WeakNetworkSyncStabilizer.recommendedBatchSize().coerceAtLeast(1)
            val end = (idx + batchSize).coerceAtMost(rows.size)
            val chunk = rows.subList(idx, end)
            val payloadJson = JSONObject().apply {
                put("rows", JSONArray(chunk))
            }.toString()
            executeWithWeakNetworkRetry {
                buildRequestBuilder(
                    url = "$cleanUrl/api/sync/$table/upsert",
                    authToken = authToken,
                    clientKey = clientKey
                ).post(payloadJson.toRequestBody(jsonMediaType)).build()
            }
            total += chunk.size
            idx = end
        }
        return total
    }

    suspend fun deleteByIds(
        baseUrl: String,
        authToken: String,
        clientKey: String,
        table: String,
        idColumn: String,
        ids: Collection<String>
    ) {
        val cleanIds = ids.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        if (cleanIds.isEmpty()) return
        val cleanUrl = normalizeBaseUrl(baseUrl)
        var idx = 0
        while (idx < cleanIds.size) {
            val batchSize = com.example.sync.WeakNetworkSyncStabilizer.recommendedBatchSize().coerceAtLeast(1)
            val end = (idx + batchSize).coerceAtMost(cleanIds.size)
            val chunk = cleanIds.subList(idx, end)
            val payloadJson = JSONObject().apply {
                put("id_column", idColumn)
                put("ids", JSONArray(chunk))
            }.toString()
            executeWithWeakNetworkRetry {
                buildRequestBuilder(
                    url = "$cleanUrl/api/sync/$table/delete",
                    authToken = authToken,
                    clientKey = clientKey
                ).post(payloadJson.toRequestBody(jsonMediaType)).build()
            }
            idx = end
        }
    }

    suspend fun deleteAllRows(
        baseUrl: String,
        authToken: String,
        clientKey: String,
        table: String
    ) {
        val cleanUrl = normalizeBaseUrl(baseUrl)
        executeWithWeakNetworkRetry {
            buildRequestBuilder(
                url = "$cleanUrl/api/sync/$table",
                authToken = authToken,
                clientKey = clientKey
            ).delete().build()
        }
    }

    suspend fun adjustProductStock(
        baseUrl: String,
        authToken: String,
        clientKey: String,
        productId: String,
        delta: Int
    ) {
        if (delta == 0 || productId.isBlank()) return
        val cleanUrl = normalizeBaseUrl(baseUrl)
        val payload = JSONObject().apply {
            put("product_id", productId)
            put("delta", delta)
        }
        val req = buildRequestBuilder(
            url = "$cleanUrl/api/sync/products/adjust-stock",
            authToken = authToken,
            clientKey = clientKey
        ).post(payload.toString().toRequestBody(jsonMediaType)).build()
        execute(req)
    }

    suspend fun uploadImage(
        baseUrl: String,
        authToken: String,
        clientKey: String,
        fileName: String,
        jpegBytes: ByteArray
    ): String {
        val cleanUrl = normalizeBaseUrl(baseUrl)
        val multipartBody = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("folder", STORAGE_BUCKET_IMAGES)
            .addFormDataPart(
                "file",
                fileName,
                jpegBytes.toRequestBody(jpegMediaType)
            )
            .build()
        val req = buildRequestBuilder(
            url = "$cleanUrl/api/storage/upload",
            authToken = authToken,
            clientKey = clientKey
        ).post(multipartBody).build()
        val raw = execute(req)
        val obj = JSONObject(raw)
        val url = obj.optString("url")
            .ifBlank { obj.optJSONObject("data")?.optString("url").orEmpty() }
        if (url.isBlank()) {
            throw IOException("Server tidak mengembalikan URL gambar.")
        }
        return if (url.startsWith("http")) url else "$cleanUrl/${url.trimStart('/')}"
    }
}
