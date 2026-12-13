package com.example.data.remote

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.example.BuildConfig
import com.example.data.local.ActivityLogEntity
import com.example.data.local.CashFlowEntity
import com.example.data.local.CashierDeviceAuditLogEntity
import com.example.data.local.CashierDeviceEntity
import com.example.data.local.CustomItemHistoryEntity
import com.example.data.local.CustomerEntity
import com.example.data.local.DeviceTransferRequestEntity
import com.example.data.local.KasirDao
import com.example.data.local.ProductDiscountEntity
import com.example.data.local.ProductEntity
import com.example.data.local.PromoVoucherEntity
import com.example.data.local.SalesReturnEntity
import com.example.data.local.SessionPreferences
import com.example.data.local.StockMovementEntity
import com.example.data.local.StockOpnameEntity
import com.example.data.local.StoreSettingsEntity
import com.example.data.local.SupplierEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionItemEntity
import com.example.data.local.TutupKasirEntity
import com.example.data.local.UserEntity
import com.example.domain.model.ActivityLog
import com.example.domain.model.CartItem
import com.example.domain.model.CashFlowRecord
import com.example.domain.model.CashierDeviceRecord
import com.example.domain.model.CustomItemHistory
import com.example.domain.model.Customer
import com.example.domain.model.DeviceAuditLogRecord
import com.example.domain.model.DeviceBindingUiStatus
import com.example.domain.model.DeviceTransferRequestRecord
import com.example.domain.model.EmailNormalizer
import com.example.domain.model.LoyaltyConfig
import com.example.domain.model.PhoneNormalizer
import com.example.domain.model.Product
import com.example.domain.model.ProductDiscount
import com.example.domain.model.PromoVoucher
import com.example.domain.model.ReturnCalculator
import com.example.domain.model.ReturnJsonCodec
import com.example.domain.model.ReturnResolutionMode
import com.example.domain.model.ReturnedLineItem
import com.example.domain.model.SalesReturnRecord
import com.example.domain.model.SessionState
import com.example.domain.model.ShiftClosingRecord
import com.example.domain.model.StockMovement
import com.example.domain.model.StockOpnameRecord
import com.example.domain.model.StoreSettings
import com.example.domain.model.Supplier
import com.example.domain.model.TransactionRecord
import com.example.domain.model.UserAccount
import com.example.domain.model.WarehouseSummary
import com.example.sync.SyncCoordinator
import com.example.util.FinancialTotalImportBundle
import com.example.util.Formatters
import com.example.util.NetworkConnectivityMonitor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException

enum class StartupDestination {
    MODE_SELECT,
    OWNER_PROFILE,
    DATABASE_SELECT,
    KARYAWAN_CONNECT,
    SETUP,
    LOGIN,
    OWNER_MAIN,
    KASIR_MAIN
}

data class OpnameDraftEntry(
    val product: Product,
    val stokFisik: Int,
    val catatan: String = ""
)

object InactivityPurgePolicy {
    const val INACTIVITY_THRESHOLD_DAYS = 365L
    const val INACTIVITY_THRESHOLD_MS = 365L * 24L * 60L * 60L * 1000L

    fun parseDateEndOfDayMs(dateStr: String): Long {
        val clean = dateStr.trim()
        if (clean.isBlank()) return 0L
        return runCatching {
            val sdf = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
            sdf.isLenient = false
            val parsed = sdf.parse(clean) ?: return@runCatching 0L
            parsed.time + (24L * 60L * 60L * 1000L - 1L)
        }.getOrDefault(0L)
    }

    fun shouldPurge(lastActivityMs: Long, nowMs: Long = System.currentTimeMillis()): Boolean =
        lastActivityMs > 0L && (nowMs - lastActivityMs) >= INACTIVITY_THRESHOLD_MS
}

/**
 * Unified offline-first repository backed by Room (local SQLite) and
 * Private Hosting REST API + Storage (mahika.mitraweb.it).
 */
class KasirRepository(
    private val context: Context,
    private val dao: KasirDao,
    private val sessionPrefs: SessionPreferences,
    private val networkMonitor: NetworkConnectivityMonitor = NetworkConnectivityMonitor(context)
) {
    companion object {
        private val syncMutex = Mutex()

        const val LOCAL_LIMITED_DB_ID = "LOCAL_LIMITED_DB"
        const val MAX_LOCAL_DAILY_TRANSACTIONS = 20

        @Volatile
        private var cachedBindingHeaders: Triple<String, String, String> = Triple("", "", "")

        private fun extractEpochFromStoredToken(stored: String): Int {
            val clean = stored.trim()
            return when {
                clean.startsWith("EPOCH:") ->
                    clean.removePrefix("EPOCH:").substringBefore(":").toIntOrNull()?.coerceAtLeast(1) ?: 1
                clean.startsWith("REVOKED:") ->
                    clean.removePrefix("REVOKED:").toIntOrNull()?.coerceAtLeast(1) ?: 1
                clean.startsWith("SES.v") ->
                    clean.removePrefix("SES.v").substringBefore(".").toIntOrNull()?.coerceAtLeast(1) ?: 1
                else -> 1
            }
        }

        private fun buildActiveEpochKey(epoch: Int, phone628: String): String =
            "EPOCH:${epoch.coerceAtLeast(1)}:$phone628"

        private fun issueMultiDeviceToken(epoch: Int, phone628: String): String =
            "SES.v${epoch.coerceAtLeast(1)}.$phone628.${java.util.UUID.randomUUID()}"

        private fun isTokenValidForEpoch(
            userStoredToken: String,
            candidateToken: String,
            expectedPhone628: String
        ): Boolean {
            val stored = userStoredToken.trim()
            val candidate = candidateToken.trim()
            if (stored.isBlank() || candidate.isBlank() || expectedPhone628.isBlank()) return false
            if (stored.startsWith("REVOKED")) return false
            if (stored.startsWith("EPOCH:")) {
                val parts = stored.split(":")
                val storedEpoch = parts.getOrNull(1)?.toIntOrNull() ?: return false
                val storedPhone = parts.getOrNull(2).orEmpty()
                if (storedPhone != expectedPhone628) return false
                val prefix = "SES.v$storedEpoch.$expectedPhone628."
                return candidate.startsWith(prefix) && candidate.length > prefix.length
            }
            return stored == candidate
        }

        fun countDistinctCategories(products: List<Product>): Int =
            products.map { it.kategori.trim().ifBlank { "Umum" }.lowercase() }.toSet().size

        fun validateLocalDailyQuota(todayCount: Int): String? = null

        fun computeWarehouseSummary(
            products: List<Product>,
            lowStockThreshold: Int = 5
        ): WarehouseSummary {
            val trackedProducts = products.filter { !it.isUnlimitedStock }
            val totalUnit = trackedProducts.sumOf { it.stok.coerceAtLeast(0) }
            val totalAssetModal = trackedProducts.sumOf { it.hargaBeli * it.stok.coerceAtLeast(0) }
            val totalAssetJual = trackedProducts.sumOf { it.hargaJual * it.stok.coerceAtLeast(0) }
            val outOfStock = trackedProducts.count { it.stok <= 0 }
            val lowStock = trackedProducts.count { it.stok in 1..lowStockThreshold }
            return WarehouseSummary(
                totalSku = products.size,
                totalUnit = totalUnit,
                totalAssetModal = totalAssetModal,
                totalAssetJual = totalAssetJual,
                outOfStockCount = outOfStock,
                lowStockCount = lowStock
            )
        }
    }

    init {
        PrivateApiClient.deviceBindingHeadersProvider = { cachedBindingHeaders }
    }

    val sessionFlow: Flow<SessionState> = sessionPrefs.sessionFlow
    val deviceBindingStatusFlow: Flow<DeviceBindingUiStatus> = sessionPrefs.deviceBindingStatusFlow
    val cashierDevicesFlow: Flow<List<CashierDeviceRecord>> = dao.observeCashierDevices().map { list -> list.map { it.toDomain() } }
    val deviceTransferRequestsFlow: Flow<List<DeviceTransferRequestRecord>> = dao.observeDeviceTransferRequests().map { list -> list.map { it.toDomain() } }
    val deviceAuditLogsFlow: Flow<List<DeviceAuditLogRecord>> = dao.observeDeviceAuditLogs().map { list -> list.map { it.toDomain() } }
    val usersFlow: Flow<List<UserAccount>> = dao.observeUsers().map { list -> list.map { it.toDomain() } }
    val customersFlow: Flow<List<Customer>> = dao.observeCustomers().map { list -> list.map { it.toDomain() } }
    val productsFlow: Flow<List<Product>> = dao.observeProducts().map { list -> list.map { it.toDomain() } }
    val transactionsFlow: Flow<List<TransactionRecord>> = dao.observeTransactions().map { list -> list.map { it.toDomain() } }
    val cashFlowsFlow: Flow<List<CashFlowRecord>> = dao.observeCashFlows().map { list -> list.map { it.toDomain() } }
    val suppliersFlow: Flow<List<Supplier>> = dao.observeSuppliers().map { list -> list.map { it.toDomain() } }
    val stockMovementsFlow: Flow<List<StockMovement>> = dao.observeStockMovements().map { list -> list.map { it.toDomain() } }
    val stockOpnamesFlow: Flow<List<StockOpnameRecord>> = dao.observeStockOpnames().map { list -> list.map { it.toDomain() } }
    val productDiscountsFlow: Flow<List<ProductDiscount>> = dao.observeProductDiscounts().map { list -> list.map { it.toDomain() } }
    val activityLogsFlow: Flow<List<ActivityLog>> = dao.observeActivityLogs().map { list -> list.map { it.toDomain() } }
    val tutupKasirFlow: Flow<List<ShiftClosingRecord>> = dao.observeTutupKasir().map { list -> list.map { it.toDomain() } }
    val promoVouchersFlow: Flow<List<PromoVoucher>> = dao.observePromoVouchers().map { list -> list.map { it.toDomain() } }
    val salesReturnsFlow: Flow<List<SalesReturnRecord>> = dao.observeSalesReturns().map { list -> list.map { it.toDomain() } }
    val customItemsHistoryFlow: Flow<List<CustomItemHistory>> = dao.observeCustomItemsHistory().map { list -> list.map { it.toDomain() } }
    val loyaltyConfigFlow: Flow<LoyaltyConfig> = sessionPrefs.loyaltyConfigFlow

    val pendingSyncCountFlow: Flow<Int> = combine(
        listOf(
            dao.observePendingSyncProducts().map { "products" to it.size },
            dao.observePendingSyncTransactions().map { "transactions" to it.size },
            dao.observePendingSyncCustomers().map { "customers" to it.size },
            dao.observePendingSyncCashFlows().map { "cash_flows" to it.size },
            dao.observePendingSyncUsers().map { "users" to it.size },
            dao.observePendingSyncSuppliers().map { "suppliers" to it.size },
            dao.observePendingSyncStockMovements().map { "stock_movements" to it.size },
            dao.observePendingSyncStockOpnames().map { "stock_opname" to it.size },
            dao.observePendingSyncProductDiscounts().map { "product_discounts" to it.size },
            dao.observePendingSyncActivityLogs().map { "activity_logs" to it.size },
            dao.observePendingSyncTutupKasir().map { "tutup_kasir" to it.size },
            dao.observePendingSyncPromoVouchers().map { "promo_vouchers" to it.size },
            dao.observePendingSyncSalesReturns().map { "sales_returns" to it.size }
        )
    ) { pairs ->
        pairs.toList()
    }.combine(SyncCoordinator.unavailableOptionalTables) { pairs, unavailable ->
        pairs to unavailable
    }.combine(networkMonitor.isOnline) { (pairs, unavailable), online ->
        pairs.sumOf { (table, count) ->
            if (online && table in unavailable) 0 else count
        }
    }.distinctUntilChanged()

    fun searchProductsFlow(query: String): Flow<List<Product>> =
        dao.searchProducts(query).map { list -> list.map { it.toDomain() } }

    fun searchCustomersFlow(query: String): Flow<List<Customer>> =
        dao.searchCustomers(query).map { list -> list.map { it.toDomain() } }

    val storeSettingsFlow: Flow<StoreSettings> = combine(
        dao.observeStoreSettings(),
        sessionPrefs.printerConfigFlow,
        sessionPrefs.waConfigFlow
    ) { entity, printerCfg, waCfg ->
        val (printerAddr, printerName, showLogo) = printerCfg
        val (waNumber, waBusiness) = waCfg
        entity?.toDomain(showLogo, printerAddr, printerName)?.copy(
            waStoreNumber = waNumber,
            waPreferBusiness = waBusiness
        ) ?: StoreSettings(
            tampilLogo = showLogo,
            printerAddress = printerAddr,
            printerName = printerName,
            waStoreNumber = waNumber,
            waPreferBusiness = waBusiness
        )
    }

    /**
     * Connects this device to the centralized Private Hosting REST API (e.g. https://mahika.mitraweb.it)
     * and persists connection & authentication state locally.
     */
    suspend fun connectPrivateHosting(
        rawBaseUrl: String = "",
        authToken: String = "",
        clientKey: String = "",
        connectionLabel: String = "owner@kasirku.app",
        onProgress: (String) -> Unit = {}
    ): Result<SessionState> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanUrl = PrivateApiClient.normalizeBaseUrl(rawBaseUrl)
            val cleanToken = authToken.trim().ifBlank { sessionPrefs.getAuthToken() }
            val cleanKey = PrivateApiClient.sanitizeClientKey(clientKey)
                .ifBlank { sessionPrefs.getApiClientKey() }
                .ifBlank { PrivateApiClient.sanitizeClientKey(BuildConfig.API_CLIENT_KEY) }
            val resolvedLabel = connectionLabel.trim().ifBlank { "owner@kasirku.app" }

            onProgress("Menguji koneksi ke server hosting...")
            PrivateApiClient.testConnection(cleanUrl, cleanToken, cleanKey)

            val wasCloud = sessionPrefs.sessionFlow.first().isCloudDatabase
            sessionPrefs.saveServerConfig(cleanUrl, cleanKey)
            if (cleanToken.isNotBlank()) {
                sessionPrefs.saveAuthToken(cleanToken)
            }
            sessionPrefs.saveDatabaseConnection(
                connectionLabel = resolvedLabel,
                apiBaseUrl = cleanUrl,
                storageBucket = PrivateApiClient.STORAGE_BUCKET_IMAGES,
                databaseId = PrivateApiClient.buildDatabaseTag(cleanUrl)
            )
            if (!wasCloud) {
                dao.markAllLocalBusinessDataPendingSync()
            }
            ensureLocalOwnerUserIfEmpty(resolvedLabel)

            if (cleanToken.isNotBlank()) {
                onProgress("Menyinkronkan data server hosting dengan database lokal...")
                SyncCoordinator.clearUnavailableOptionalTablesCache()
                val bridgeRes = syncMutex.withLock {
                    CloudSyncBridge.syncAllTables(
                        dao = dao,
                        sessionPrefs = sessionPrefs,
                        baseUrl = cleanUrl,
                        authToken = cleanToken,
                        clientKey = cleanKey,
                        forceFullReconcile = true
                    )
                }
                SyncCoordinator.updateUnavailableOptionalTables(bridgeRes.missingOptionalTables)
            }
            sessionPrefs.sessionFlow.first()
        }
    }

    suspend fun testHostingServerConnection(
        rawBaseUrl: String,
        clientKey: String
    ): Result<Long> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanUrl = PrivateApiClient.normalizeBaseUrl(rawBaseUrl)
            val cleanKey = PrivateApiClient.sanitizeClientKey(clientKey)
            PrivateApiClient.pingServer(cleanUrl, cleanKey)
        }
    }

    suspend fun sendRegistrationOtp(email: String, phone: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val baseUrl = resolveConfiguredBaseUrl()
            val clientKey = resolveConfiguredClientKey()
            PrivateApiClient.sendRegistrationOtp(baseUrl, email, phone, clientKey)
        }
    }

    suspend fun resendRegistrationOtp(email: String, phone: String = ""): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val baseUrl = resolveConfiguredBaseUrl()
            val clientKey = resolveConfiguredClientKey()
            PrivateApiClient.resendOtp(baseUrl, email, phone, clientKey)
        }
    }

    suspend fun verifyRegistrationOtpOnServer(
        email: String,
        otpCode: String
    ): Result<AuthApiResult> = withContext(Dispatchers.IO) {
        runCatching {
            val baseUrl = resolveConfiguredBaseUrl()
            val clientKey = resolveConfiguredClientKey()
            val authRes = PrivateApiClient.verifyRegistrationOtp(
                baseUrl = baseUrl,
                email = email,
                otpCode = otpCode,
                clientKey = clientKey
            )
            persistServerAuthSession(baseUrl, clientKey, authRes, syncUsers = false)
            authRes
        }
    }

    suspend fun registerAccountOnServer(
        name: String,
        storeName: String,
        email: String,
        phone: String,
        password: String,
        otpCode: String = ""
    ): Result<AuthApiResult> = withContext(Dispatchers.IO) {
        runCatching {
            val baseUrl = resolveConfiguredBaseUrl()
            val clientKey = resolveConfiguredClientKey()
            val authRes = PrivateApiClient.registerAccount(
                baseUrl = baseUrl,
                name = name,
                storeName = storeName,
                email = email,
                phone = phone,
                password = password,
                otpCode = otpCode,
                clientKey = clientKey
            )
            if (authRes.token.isNotBlank() && !authRes.requiresVerification) {
                persistServerAuthSession(baseUrl, clientKey, authRes, syncUsers = false)
            }
            authRes
        }
    }

    suspend fun loginOnServer(identifier: String, password: String): Result<AuthApiResult> = withContext(Dispatchers.IO) {
        runCatching {
            val baseUrl = resolveConfiguredBaseUrl()
            val clientKey = resolveConfiguredClientKey()
            try {
                val authRes = PrivateApiClient.login(baseUrl, identifier, password, clientKey)
                persistServerAuthSession(
                    baseUrl = baseUrl,
                    clientKey = clientKey,
                    authRes = authRes,
                    syncUsers = true,
                    verifiedPassword = password
                )
                authRes
            } catch (err: Throwable) {
                if (PrivateApiClient.isAccountPurgedError(err)) {
                    purgeAllAccountDataLocally()
                }
                throw err
            }
        }
    }

    suspend fun loginByCashierTokenOnServer(tokenKasir: String): Result<AuthApiResult> = withContext(Dispatchers.IO) {
        runCatching {
            val baseUrl = resolveConfiguredBaseUrl()
            val clientKey = resolveConfiguredClientKey()
            try {
                val authRes = PrivateApiClient.loginCashierToken(baseUrl, tokenKasir, clientKey)
                persistServerAuthSession(baseUrl, clientKey, authRes, syncUsers = true)
                authRes
            } catch (err: Throwable) {
                if (PrivateApiClient.isAccountPurgedError(err)) {
                    purgeAllAccountDataLocally()
                }
                throw err
            }
        }
    }

    suspend fun loginByCashierCredentialsOnServer(
        username: String,
        password: String,
        tokenKasir: String,
        cashierEmail: String = "",
        devicePhone: String = "",
        deviceLabel: String = ""
    ): Result<AuthApiResult> = withContext(Dispatchers.IO) {
        runCatching {
            val baseUrl = resolveConfiguredBaseUrl()
            val clientKey = resolveConfiguredClientKey()
            val normEmail = EmailNormalizer.normalizeStrict(cashierEmail)
            val normPhone = PhoneNormalizer.normalize628(devicePhone)
            try {
                val authRes = PrivateApiClient.loginCashierCredentials(
                    baseUrl = baseUrl,
                    username = username,
                    password = password,
                    tokenKasir = tokenKasir,
                    clientKey = clientKey,
                    cashierEmail = normEmail,
                    devicePhone = normPhone,
                    deviceLabel = deviceLabel
                )
                persistServerAuthSession(
                    baseUrl = baseUrl,
                    clientKey = clientKey,
                    authRes = authRes,
                    syncUsers = true,
                    explicitDevicePhone = normPhone,
                    explicitDeviceLabel = deviceLabel,
                    verifiedPassword = password
                )
                authRes
            } catch (err: Throwable) {
                if (PrivateApiClient.isAccountPurgedError(err)) {
                    purgeAllAccountDataLocally()
                } else if (err is PrivateApiException && err.errorCode.isNotBlank()) {
                    val mappedStatus = when (err.errorCode.uppercase()) {
                        "EMAIL_BOUND_TO_OTHER_DEVICE" -> "EMAIL_BOUND_OTHER_DEVICE"
                        "DEVICE_BOUND_TO_OTHER_EMAIL" -> "DEVICE_BOUND_OTHER_EMAIL"
                        "ACCOUNT_BLOCKED" -> "ACCOUNT_BLOCKED"
                        "DEVICE_BLOCKED" -> "DEVICE_BLOCKED"
                        "SESSION_REVOKED", "DEVICE_UNBOUND" -> "SESSION_REVOKED"
                        else -> ""
                    }
                    if (mappedStatus.isNotBlank() && (normEmail.isNotBlank() || normPhone.isNotBlank())) {
                        sessionPrefs.saveDeviceBindingContext(
                            cashierEmail = normEmail,
                            devicePhone628 = normPhone,
                            deviceLabel = deviceLabel,
                            status = mappedStatus,
                            boundAtMs = 0L
                        )
                    }
                    appendLocalDeviceAuditLog(
                        eventType = "LOGIN_DENIED_${err.errorCode.uppercase()}",
                        cashierEmail = normEmail.ifBlank { cashierEmail.trim().lowercase() },
                        devicePhone = normPhone.ifBlank { devicePhone.trim() },
                        actor = normEmail.ifBlank { username.trim() },
                        status = "DENIED",
                        detail = err.message
                    )
                }
                throw err
            }
        }
    }

    suspend fun authenticateCashierDeviceLocal(
        cashierEmail: String,
        username: String,
        password: String,
        tokenKasir: String,
        devicePhone: String,
        deviceLabel: String = "Perangkat Kasir"
    ): Result<AuthApiResult> = withContext(Dispatchers.IO) {
        runCatching {
            val normEmail = EmailNormalizer.normalizeStrict(cashierEmail)
            if (normEmail.isBlank()) {
                throw PrivateApiException(
                    statusCode = 400,
                    message = "Email kasir (Gmail) wajib diisi dengan format email valid.",
                    errorCode = "INVALID_EMAIL"
                )
            }
            val normPhone = PhoneNormalizer.normalize628(devicePhone)
            if (normPhone.isBlank()) {
                throw PrivateApiException(
                    statusCode = 400,
                    message = "Nomor HP perangkat wajib valid (awalan 08... atau 628...).",
                    errorCode = "INVALID_DEVICE_PHONE"
                )
            }
            val cleanUser = username.trim()
            val cleanToken = tokenKasir.trim()
            val cleanLabel = deviceLabel.trim().ifBlank { "Perangkat Kasir" }
            val allUsers = dao.getUsersOnce()

            val byEmail = allUsers.firstOrNull {
                EmailNormalizer.normalizeStrict(it.email) == normEmail ||
                    it.email.trim().equals(normEmail, ignoreCase = true)
            }
            val byUsername = if (cleanUser.isNotBlank()) {
                allUsers.firstOrNull { it.username.trim().equals(cleanUser, ignoreCase = true) }
            } else null

            val matchedUser = when {
                byEmail != null && byUsername != null && byEmail.id != byUsername.id -> {
                    appendLocalDeviceAuditLog(
                        eventType = "LOGIN_DENIED_CREDENTIALS",
                        cashierEmail = normEmail,
                        devicePhone = normPhone,
                        actor = cleanUser.ifBlank { normEmail },
                        status = "DENIED",
                        detail = "Email kasir dan username tidak cocok pada akun yang sama."
                    )
                    throw PrivateApiException(
                        statusCode = 401,
                        message = "Email kasir dan username tidak cocok pada akun yang sama.",
                        errorCode = "INVALID_CREDENTIALS"
                    )
                }
                byEmail != null -> byEmail
                byUsername != null && byUsername.email.isBlank() -> byUsername
                else -> null
            }

            if (matchedUser == null) {
                appendLocalDeviceAuditLog(
                    eventType = "LOGIN_DENIED_NOT_FOUND",
                    cashierEmail = normEmail,
                    devicePhone = normPhone,
                    actor = cleanUser.ifBlank { normEmail },
                    status = "DENIED",
                    detail = "Akun kasir tidak ditemukan."
                )
                throw PrivateApiException(
                    statusCode = 401,
                    message = "Akun kasir dengan email tersebut tidak ditemukan.",
                    errorCode = "USER_NOT_FOUND"
                )
            }
            if (matchedUser.password != password) {
                appendLocalDeviceAuditLog(
                    eventType = "LOGIN_DENIED_PASSWORD",
                    cashierEmail = normEmail,
                    devicePhone = normPhone,
                    actor = normEmail,
                    status = "DENIED",
                    detail = "Password kasir salah."
                )
                throw PrivateApiException(
                    statusCode = 401,
                    message = "Password kasir tidak sesuai.",
                    errorCode = "INVALID_CREDENTIALS"
                )
            }
            if (matchedUser.tokenKasir.isNotBlank() && !matchedUser.tokenKasir.equals(cleanToken, ignoreCase = true)) {
                appendLocalDeviceAuditLog(
                    eventType = "LOGIN_DENIED_TOKEN",
                    cashierEmail = normEmail,
                    devicePhone = normPhone,
                    actor = normEmail,
                    status = "DENIED",
                    detail = "Token akses kasir tidak valid."
                )
                throw PrivateApiException(
                    statusCode = 401,
                    message = "Token kasir tidak valid.",
                    errorCode = "INVALID_CASHIER_TOKEN"
                )
            }
            if (!matchedUser.statusAkun.equals("ACTIVE", ignoreCase = true)) {
                sessionPrefs.saveDeviceBindingContext(
                    cashierEmail = normEmail,
                    devicePhone628 = normPhone,
                    deviceLabel = cleanLabel,
                    status = "ACCOUNT_BLOCKED",
                    boundAtMs = 0L
                )
                appendLocalDeviceAuditLog(
                    eventType = "LOGIN_DENIED_BLOCKED_ACCOUNT",
                    cashierEmail = normEmail,
                    devicePhone = normPhone,
                    actor = normEmail,
                    status = "DENIED",
                    detail = "Login ditolak karena akun kasir diblokir/nonaktif."
                )
                throw PrivateApiException(
                    statusCode = 403,
                    message = "Akun kasir Anda sedang diblokir oleh Admin.",
                    errorCode = "ACCOUNT_BLOCKED"
                )
            }

            val existingDevice = dao.getCashierDeviceByPhone(normPhone)
            if (existingDevice != null && existingDevice.statusDevice.equals("BLOCKED", ignoreCase = true)) {
                sessionPrefs.saveDeviceBindingContext(
                    cashierEmail = normEmail,
                    devicePhone628 = normPhone,
                    deviceLabel = cleanLabel,
                    status = "DEVICE_BLOCKED",
                    boundAtMs = 0L
                )
                appendLocalDeviceAuditLog(
                    eventType = "LOGIN_DENIED_BLOCKED_DEVICE",
                    cashierEmail = normEmail,
                    devicePhone = normPhone,
                    actor = normEmail,
                    status = "DENIED",
                    detail = "Nomor HP perangkat diblokir oleh Admin."
                )
                throw PrivateApiException(
                    statusCode = 403,
                    message = "Nomor HP perangkat ini diblokir oleh Admin.",
                    errorCode = "DEVICE_BLOCKED"
                )
            }

            val boundDeviceByEmail = dao.getCashierDeviceByEmail(normEmail)
                ?.takeIf { it.statusDevice.equals("ACTIVE", ignoreCase = true) }
            val preBoundUserPhone = PhoneNormalizer.normalize628(matchedUser.activeDevicePhone)
                .ifBlank { boundDeviceByEmail?.devicePhone.orEmpty() }
            val userBoundPhone = preBoundUserPhone
                .ifBlank { PhoneNormalizer.normalize628(matchedUser.noTelepon) }

            if (userBoundPhone.isNotBlank() && userBoundPhone != normPhone) {
                sessionPrefs.saveDeviceBindingContext(
                    cashierEmail = normEmail,
                    devicePhone628 = normPhone,
                    deviceLabel = cleanLabel,
                    status = "EMAIL_BOUND_OTHER_DEVICE",
                    boundAtMs = 0L
                )
                appendLocalDeviceAuditLog(
                    eventType = "LOGIN_DENIED_CONFLICT",
                    cashierEmail = normEmail,
                    devicePhone = normPhone,
                    previousDevicePhone = userBoundPhone,
                    actor = normEmail,
                    status = "DENIED",
                    detail = "1 akun email hanya berlaku untuk 1 nomor HP terdaftar ($userBoundPhone)."
                )
                throw PrivateApiException(
                    statusCode = 403,
                    message = "1 akun email ($normEmail) hanya berlaku untuk 1 nomor HP terdaftar (${maskPhoneForDisplay(userBoundPhone)}). Ganti nomor HP menggunakan kode OTP email jika nomor berubah.",
                    errorCode = "EMAIL_BOUND_TO_OTHER_DEVICE"
                )
            }

            val otherUserOnPhone = allUsers.firstOrNull {
                it.id != matchedUser.id && (
                    PhoneNormalizer.normalize628(it.activeDevicePhone) == normPhone ||
                        PhoneNormalizer.normalize628(it.noTelepon) == normPhone
                    )
            }
            val deviceBoundOtherEmail = existingDevice != null &&
                existingDevice.statusDevice.equals("ACTIVE", ignoreCase = true) &&
                existingDevice.boundEmail.isNotBlank() &&
                !existingDevice.boundEmail.equals(normEmail, ignoreCase = true)
            if (otherUserOnPhone != null || deviceBoundOtherEmail) {
                sessionPrefs.saveDeviceBindingContext(
                    cashierEmail = normEmail,
                    devicePhone628 = normPhone,
                    deviceLabel = cleanLabel,
                    status = "DEVICE_BOUND_OTHER_EMAIL",
                    boundAtMs = 0L
                )
                appendLocalDeviceAuditLog(
                    eventType = "LOGIN_DENIED_DEVICE_CONFLICT",
                    cashierEmail = normEmail,
                    devicePhone = normPhone,
                    actor = normEmail,
                    status = "DENIED",
                    detail = "Nomor HP sudah terikat ke email kasir lain."
                )
                throw PrivateApiException(
                    statusCode = 409,
                    message = "Nomor HP ini sudah dipakai dan terikat pada akun email lain.",
                    errorCode = "DEVICE_BOUND_TO_OTHER_EMAIL"
                )
            }

            val nowMs = System.currentTimeMillis()
            val newlyBound = preBoundUserPhone.isBlank()
            val expectedEpochKeyPrefix = "EPOCH:"
            val activeEpoch = if (matchedUser.sessionToken.startsWith(expectedEpochKeyPrefix)) {
                val storedPhone = matchedUser.sessionToken.split(":").getOrNull(2).orEmpty()
                if (storedPhone == normPhone) {
                    extractEpochFromStoredToken(matchedUser.sessionToken)
                } else {
                    extractEpochFromStoredToken(matchedUser.sessionToken) + 1
                }
            } else if (matchedUser.sessionToken.startsWith("REVOKED")) {
                extractEpochFromStoredToken(matchedUser.sessionToken)
            } else {
                extractEpochFromStoredToken(matchedUser.sessionToken)
            }
            val activeEpochKey = buildActiveEpochKey(activeEpoch, normPhone)
            val newSessionToken = issueMultiDeviceToken(activeEpoch, normPhone)
            val boundAtMs = existingDevice?.boundAt?.takeIf { it > 0L && !newlyBound } ?: nowMs

            val updatedUser = matchedUser.copy(
                email = normEmail,
                noTelepon = matchedUser.noTelepon.ifBlank { normPhone },
                statusAkun = "ACTIVE",
                activeDevicePhone = normPhone,
                sessionToken = activeEpochKey,
                pendingSync = isCloudSyncEnabled()
            )
            dao.upsertUser(updatedUser)

            val updatedDevice = CashierDeviceEntity(
                devicePhone = normPhone,
                deviceLabel = cleanLabel,
                statusDevice = "ACTIVE",
                boundEmail = normEmail,
                boundAt = boundAtMs,
                lastSeen = nowMs
            )
            dao.upsertCashierDevice(updatedDevice)

            val bindState = if (newlyBound) "NEWLY_BOUND" else "BOUND_MATCHED"
            sessionPrefs.saveAuthToken(newSessionToken)
            sessionPrefs.saveDeviceBindingContext(
                cashierEmail = normEmail,
                devicePhone628 = normPhone,
                deviceLabel = cleanLabel,
                status = bindState,
                boundAtMs = boundAtMs
            )
            cachedBindingHeaders = Triple(normEmail, normPhone, cleanLabel)

            appendLocalDeviceAuditLog(
                eventType = if (newlyBound) "BIND_CREATED" else "LOGIN_SUCCESS",
                cashierEmail = normEmail,
                devicePhone = normPhone,
                actor = normEmail,
                status = "SUCCESS",
                detail = if (newlyBound) {
                    "Pengikatan 1 Email = 1 No HP ($normEmail <-> $normPhone) berhasil (Bebas Device)."
                } else {
                    "Login kasir berhasil (Bebas Device) dengan nomor HP terikat $normPhone."
                }
            )

            AuthApiResult(
                token = newSessionToken,
                user = updatedUser.toDomain().copy(sessionToken = newSessionToken),
                message = if (newlyBound) {
                    "Email & nomor HP berhasil diikat 1:1 (Bebas Device)."
                } else {
                    "Login kasir berhasil."
                },
                bindingStatus = bindState,
                deviceRecord = updatedDevice.toDomain()
            )
        }
    }

    suspend fun validateOperationalDeviceSessionLocal(
        userId: String,
        cashierEmail: String,
        devicePhone: String,
        sessionToken: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val normEmail = EmailNormalizer.normalizeStrict(cashierEmail)
            val normPhone = PhoneNormalizer.normalize628(devicePhone)
            if (normEmail.isBlank() || normPhone.isBlank() || sessionToken.isBlank()) {
                throw PrivateApiException(
                    statusCode = 401,
                    message = "Header autentikasi (email, no HP, token sesi) wajib lengkap.",
                    errorCode = "SESSION_REVOKED"
                )
            }
            val user = dao.getUserById(userId)
                ?: dao.getUsersOnce().firstOrNull { EmailNormalizer.normalizeStrict(it.email) == normEmail }
                ?: throw PrivateApiException(
                    statusCode = 401,
                    message = "Akun kasir tidak ditemukan atau sesi dicabut.",
                    errorCode = "SESSION_REVOKED"
                )

            if (!user.statusAkun.equals("ACTIVE", ignoreCase = true)) {
                throw PrivateApiException(
                    statusCode = 403,
                    message = "Akun kasir diblokir oleh Admin.",
                    errorCode = "ACCOUNT_BLOCKED"
                )
            }
            val userEmail = EmailNormalizer.normalizeStrict(user.email)
            val userPhone = PhoneNormalizer.normalize628(user.activeDevicePhone)
                .ifBlank { PhoneNormalizer.normalize628(user.noTelepon) }
            if (userEmail != normEmail) {
                throw PrivateApiException(
                    statusCode = 403,
                    message = "Email kasir tidak cocok dengan pemilik sesi aktif.",
                    errorCode = "EMAIL_MISMATCH"
                )
            }
            if (userPhone.isBlank()) {
                throw PrivateApiException(
                    statusCode = 403,
                    message = "Ikatan nomor HP kasir telah dilepas Admin.",
                    errorCode = "DEVICE_UNBOUND"
                )
            }
            if (userPhone != normPhone) {
                throw PrivateApiException(
                    statusCode = 403,
                    message = "Nomor HP tidak cocok dengan ikatan 1:1 akun email.",
                    errorCode = "DEVICE_MISMATCH"
                )
            }
            if (!isTokenValidForEpoch(user.sessionToken, sessionToken, userPhone)) {
                throw PrivateApiException(
                    statusCode = 401,
                    message = "Sesi telah berakhir atau nomor HP berubah. Silakan login ulang.",
                    errorCode = "SESSION_REVOKED"
                )
            }
            val device = dao.getCashierDeviceByPhone(normPhone)
                ?: throw PrivateApiException(
                    statusCode = 403,
                    message = "Nomor HP belum terdaftar atau sudah di-unbind Admin.",
                    errorCode = "DEVICE_UNBOUND"
                )
            if (device.statusDevice.equals("BLOCKED", ignoreCase = true)) {
                throw PrivateApiException(
                    statusCode = 403,
                    message = "Nomor HP diblokir oleh Admin.",
                    errorCode = "DEVICE_BLOCKED"
                )
            }
            if (!device.statusDevice.equals("ACTIVE", ignoreCase = true) ||
                EmailNormalizer.normalizeStrict(device.boundEmail) != normEmail
            ) {
                throw PrivateApiException(
                    statusCode = 403,
                    message = "Ikatan nomor HP tidak aktif atau tidak cocok dengan email kasir.",
                    errorCode = "DEVICE_MISMATCH"
                )
            }
            dao.upsertCashierDevice(device.copy(lastSeen = System.currentTimeMillis()))
        }
    }

    suspend fun logoutDeviceSession() = withContext(Dispatchers.IO) {
        val currentSession = sessionPrefs.sessionFlow.first()
        val authToken = sessionPrefs.getAuthToken()
        val baseUrl = resolveConfiguredBaseUrl()
        val clientKey = resolveConfiguredClientKey()
        if (currentSession.isCloudDatabase && networkMonitor.isCurrentlyOnline() && authToken.isNotBlank()) {
            PrivateApiClient.logoutDeviceSession(baseUrl, authToken, clientKey)
        }
        // Bebas Device: hanya hentikan token di perangkat ini tanpa mencabut sesi perangkat lain
        val (boundEmail, boundPhone, boundLabel) = sessionPrefs.getDeviceBindingHeaders()
        if (boundEmail.isNotBlank() && boundPhone.isNotBlank()) {
            sessionPrefs.saveDeviceBindingContext(
                cashierEmail = boundEmail,
                devicePhone628 = boundPhone,
                deviceLabel = boundLabel,
                status = "BOUND_ACTIVE",
                boundAtMs = 0L
            )
            appendLocalDeviceAuditLog(
                eventType = "LOGOUT",
                cashierEmail = boundEmail,
                devicePhone = boundPhone,
                actor = boundEmail,
                status = "SUCCESS",
                detail = "Kasir keluar pada perangkat ini (Bebas Device: ikatan 1 Email = 1 No HP tetap dipertahankan)."
            )
        }
        sessionPrefs.saveAuthToken("")
        cachedBindingHeaders = Triple(boundEmail, boundPhone, boundLabel)
    }

    suspend fun refreshAdminDeviceOverview(): Result<AdminDeviceOverviewResult> = withContext(Dispatchers.IO) {
        runCatching {
            val session = sessionPrefs.sessionFlow.first()
            val authToken = sessionPrefs.getAuthToken()
            if (session.isCloudDatabase && networkMonitor.isCurrentlyOnline() && authToken.isNotBlank()) {
                val baseUrl = resolveConfiguredBaseUrl()
                val clientKey = resolveConfiguredClientKey()
                val overview = PrivateApiClient.fetchAdminDevicesAndLogs(baseUrl, authToken, clientKey)
                dao.replaceAllCashierDevices(overview.devices.map { CashierDeviceEntity.fromDomain(it) })
                if (overview.transferRequests.isNotEmpty()) {
                    dao.insertDeviceTransferRequests(overview.transferRequests.map { DeviceTransferRequestEntity.fromDomain(it) })
                }
                if (overview.auditLogs.isNotEmpty()) {
                    dao.insertDeviceAuditLogs(overview.auditLogs.map { CashierDeviceAuditLogEntity.fromDomain(it) })
                }
                overview
            } else {
                AdminDeviceOverviewResult(
                    devices = dao.getCashierDevicesOnce().map { it.toDomain() },
                    transferRequests = dao.getDeviceTransferRequestsOnce().map { it.toDomain() },
                    auditLogs = dao.getDeviceAuditLogsOnce().map { it.toDomain() }
                )
            }
        }
    }

    suspend fun unbindCashierDevice(
        cashierEmail: String,
        devicePhone: String,
        actor: String = "Admin"
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val normEmail = EmailNormalizer.normalizeStrict(cashierEmail)
            val normPhone = PhoneNormalizer.normalize628(devicePhone)
            val session = sessionPrefs.sessionFlow.first()
            val authToken = sessionPrefs.getAuthToken()
            var serverMsg = ""
            if (session.isCloudDatabase && networkMonitor.isCurrentlyOnline() && authToken.isNotBlank()) {
                serverMsg = PrivateApiClient.adminUnbindDevice(
                    baseUrl = resolveConfiguredBaseUrl(),
                    authToken = authToken,
                    cashierEmail = normEmail,
                    devicePhone = normPhone,
                    clientKey = resolveConfiguredClientKey()
                )
            }

            val allUsers = dao.getUsersOnce()
            val affectedUsers = allUsers.filter { u ->
                (normEmail.isNotBlank() && EmailNormalizer.normalizeStrict(u.email) == normEmail) ||
                    (normPhone.isNotBlank() && PhoneNormalizer.normalize628(u.activeDevicePhone) == normPhone)
            }
            affectedUsers.forEach { u ->
                val nextEpoch = extractEpochFromStoredToken(u.sessionToken) + 1
                dao.upsertUser(
                    u.copy(
                        noTelepon = "",
                        activeDevicePhone = "",
                        sessionToken = "REVOKED:$nextEpoch",
                        pendingSync = isCloudSyncEnabled()
                    )
                )
            }
            val affectedDevice = when {
                normPhone.isNotBlank() -> dao.getCashierDeviceByPhone(normPhone)
                normEmail.isNotBlank() -> dao.getCashierDeviceByEmail(normEmail)
                else -> null
            }
            if (affectedDevice != null) {
                dao.upsertCashierDevice(
                    affectedDevice.copy(
                        statusDevice = "UNBOUND",
                        boundEmail = "",
                        lastSeen = System.currentTimeMillis()
                    )
                )
            }
            val (curEmail, curPhone, _) = sessionPrefs.getDeviceBindingHeaders()
            if ((normEmail.isNotBlank() && curEmail == normEmail) || (normPhone.isNotBlank() && curPhone == normPhone)) {
                sessionPrefs.clearDeviceBindingContext()
                cachedBindingHeaders = Triple("", "", "")
            }
            appendLocalDeviceAuditLog(
                eventType = "ADMIN_UNBIND",
                cashierEmail = normEmail.ifBlank { affectedDevice?.boundEmail.orEmpty() },
                devicePhone = normPhone.ifBlank { affectedDevice?.devicePhone.orEmpty() },
                actor = actor,
                status = "SUCCESS",
                detail = "Admin melepas ikatan nomor HP (unbind) dan mencabut semua sesi."
            )
            serverMsg.ifBlank { "Ikatan nomor HP berhasil dilepas." }
        }
    }

    suspend fun transferCashierDevice(
        cashierEmail: String,
        newDevicePhone: String,
        newDeviceLabel: String = "Bebas Device",
        actor: String = "Admin",
        otpCode: String = ""
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val normEmail = EmailNormalizer.normalizeStrict(cashierEmail)
            if (normEmail.isBlank()) throw IllegalArgumentException("Email kasir wajib valid.")
            val normNewPhone = PhoneNormalizer.normalize628(newDevicePhone)
            if (normNewPhone.isBlank()) throw IllegalArgumentException("Nomor HP baru wajib valid (08... / 628...).")
            val cleanLabel = newDeviceLabel.trim().ifBlank { "Bebas Device" }
            val cleanOtp = otpCode.filter(Char::isDigit).take(6)

            val targetUser = dao.getUsersOnce().firstOrNull {
                EmailNormalizer.normalizeStrict(it.email) == normEmail
            }
            val oldPhone = targetUser?.activeDevicePhone?.let { PhoneNormalizer.normalize628(it) }.orEmpty()
                .ifBlank { targetUser?.noTelepon?.let { PhoneNormalizer.normalize628(it) }.orEmpty() }
                .ifBlank { dao.getCashierDeviceByEmail(normEmail)?.devicePhone.orEmpty() }

            if (oldPhone.isNotBlank() && oldPhone != normNewPhone) {
                if (cleanOtp.length != 6) {
                    throw PrivateApiException(
                        statusCode = 422,
                        message = "Mengganti nomor HP ($oldPhone -> $normNewPhone) wajib verifikasi kode OTP 6 digit dari email $normEmail.",
                        errorCode = "EMAIL_OTP_REQUIRED"
                    )
                }
                verifyPhoneChangeOtpAndApply(
                    email = normEmail,
                    newPhone = normNewPhone,
                    otpCode = cleanOtp,
                    deviceLabel = cleanLabel,
                    actor = actor
                ).getOrThrow()
                return@runCatching "Nomor HP kasir berhasil diganti ke $normNewPhone dengan OTP email."
            }

            val session = sessionPrefs.sessionFlow.first()
            val authToken = sessionPrefs.getAuthToken()
            var serverMsg = ""
            if (session.isCloudDatabase && networkMonitor.isCurrentlyOnline() && authToken.isNotBlank()) {
                serverMsg = PrivateApiClient.adminTransferDevice(
                    baseUrl = resolveConfiguredBaseUrl(),
                    authToken = authToken,
                    cashierEmail = normEmail,
                    newDevicePhone = normNewPhone,
                    newDeviceLabel = cleanLabel,
                    otpCode = cleanOtp,
                    clientKey = resolveConfiguredClientKey()
                )
            } else {
                val deviceInUse = dao.getCashierDeviceByPhone(normNewPhone)
                if (deviceInUse != null &&
                    deviceInUse.statusDevice.equals("ACTIVE", ignoreCase = true) &&
                    deviceInUse.boundEmail.isNotBlank() &&
                    !deviceInUse.boundEmail.equals(normEmail, ignoreCase = true)
                ) {
                    throw PrivateApiException(
                        statusCode = 409,
                        message = "Nomor HP tujuan ($normNewPhone) masih terikat ke ${deviceInUse.boundEmail}.",
                        errorCode = "DEVICE_BOUND_TO_OTHER_EMAIL"
                    )
                }
            }

            val nowMs = System.currentTimeMillis()
            dao.upsertCashierDevice(
                CashierDeviceEntity(
                    devicePhone = normNewPhone,
                    deviceLabel = cleanLabel,
                    statusDevice = "ACTIVE",
                    boundEmail = normEmail,
                    boundAt = nowMs,
                    lastSeen = nowMs
                )
            )
            if (targetUser != null) {
                val nextEpoch = extractEpochFromStoredToken(targetUser.sessionToken) + 1
                dao.upsertUser(
                    targetUser.copy(
                        noTelepon = normNewPhone,
                        activeDevicePhone = normNewPhone,
                        sessionToken = buildActiveEpochKey(nextEpoch, normNewPhone),
                        pendingSync = isCloudSyncEnabled()
                    )
                )
            }
            dao.getDeviceTransferRequestsOnce()
                .filter { it.cashierEmail.equals(normEmail, true) && it.status == "PENDING" }
                .forEach { req ->
                    dao.upsertDeviceTransferRequest(
                        req.copy(status = "APPROVED", reviewedBy = actor, reviewedAt = nowMs)
                    )
                }

            val (curEmail, _, _) = sessionPrefs.getDeviceBindingHeaders()
            if (curEmail == normEmail) {
                sessionPrefs.saveDeviceBindingContext(
                    cashierEmail = normEmail,
                    devicePhone628 = normNewPhone,
                    deviceLabel = cleanLabel,
                    status = "BOUND_ACTIVE",
                    boundAtMs = nowMs
                )
                cachedBindingHeaders = Triple(normEmail, normNewPhone, cleanLabel)
            }

            appendLocalDeviceAuditLog(
                eventType = "ADMIN_TRANSFER",
                cashierEmail = normEmail,
                devicePhone = normNewPhone,
                previousDevicePhone = oldPhone,
                actor = actor,
                status = "SUCCESS",
                detail = "Nomor HP awal $normEmail diikat ke $normNewPhone."
            )
            serverMsg.ifBlank { "Nomor HP kasir berhasil diperbarui ke $normNewPhone." }
        }
    }

    suspend fun setCashierOrDeviceBlocked(
        cashierEmail: String,
        devicePhone: String,
        blocked: Boolean,
        actor: String = "Admin"
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val normEmail = EmailNormalizer.normalizeStrict(cashierEmail)
            val normPhone = PhoneNormalizer.normalize628(devicePhone)
            val session = sessionPrefs.sessionFlow.first()
            val authToken = sessionPrefs.getAuthToken()
            var serverMsg = ""
            if (session.isCloudDatabase && networkMonitor.isCurrentlyOnline() && authToken.isNotBlank()) {
                serverMsg = PrivateApiClient.adminBlockDeviceOrAccount(
                    baseUrl = resolveConfiguredBaseUrl(),
                    authToken = authToken,
                    cashierEmail = normEmail,
                    devicePhone = normPhone,
                    blocked = blocked,
                    clientKey = resolveConfiguredClientKey()
                )
            }
            if (normEmail.isNotBlank()) {
                dao.getUsersOnce()
                    .filter { EmailNormalizer.normalizeStrict(it.email) == normEmail }
                    .forEach { u ->
                        val nextEpoch = extractEpochFromStoredToken(u.sessionToken) + 1
                        dao.upsertUser(
                            u.copy(
                                statusAkun = if (blocked) "BLOCKED" else "ACTIVE",
                                sessionToken = if (blocked) "REVOKED:$nextEpoch" else buildActiveEpochKey(
                                    nextEpoch,
                                    PhoneNormalizer.normalize628(u.activeDevicePhone).ifBlank { PhoneNormalizer.normalize628(u.noTelepon) }
                                ),
                                pendingSync = isCloudSyncEnabled()
                            )
                        )
                    }
            }
            if (normPhone.isNotBlank()) {
                dao.getCashierDeviceByPhone(normPhone)?.let { dev ->
                    dao.upsertCashierDevice(
                        dev.copy(
                            statusDevice = if (blocked) "BLOCKED" else if (dev.boundEmail.isNotBlank()) "ACTIVE" else "UNBOUND",
                            lastSeen = System.currentTimeMillis()
                        )
                    )
                }
            }
            appendLocalDeviceAuditLog(
                eventType = if (blocked) "ADMIN_BLOCK" else "ADMIN_UNBLOCK",
                cashierEmail = normEmail,
                devicePhone = normPhone,
                actor = actor,
                status = if (blocked) "WARNING" else "SUCCESS",
                detail = if (blocked) "Akun/nomor HP diblokir oleh Admin." else "Blokir akun/nomor HP dicabut Admin."
            )
            serverMsg.ifBlank { if (blocked) "Akun & nomor HP berhasil diblokir." else "Blokir berhasil dibuka." }
        }
    }

    suspend fun requestPhoneChangeOtp(
        email: String,
        newPhone: String,
        reason: String = "Ganti nomor HP akun",
        deviceLabel: String = "Bebas Device"
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val normEmail = EmailNormalizer.normalizeStrict(email)
            if (normEmail.isBlank()) throw IllegalArgumentException("Email akun wajib valid.")
            val normPhone = PhoneNormalizer.normalize628(newPhone)
            if (normPhone.isBlank()) throw IllegalArgumentException("Nomor HP baru wajib valid (08... / 628...).")
            val cleanLabel = deviceLabel.trim().ifBlank { "Bebas Device" }
            val cleanReason = reason.trim().ifBlank { "Ganti nomor HP via OTP email" }

            val allUsers = dao.getUsersOnce()
            val targetUser = allUsers.firstOrNull { EmailNormalizer.normalizeStrict(it.email) == normEmail }
            if (targetUser != null) {
                if (!targetUser.statusAkun.equals("ACTIVE", ignoreCase = true)) {
                    throw PrivateApiException(403, "Akun sedang diblokir oleh Admin.", errorCode = "ACCOUNT_BLOCKED")
                }
                val currentPhone = PhoneNormalizer.normalize628(targetUser.activeDevicePhone)
                    .ifBlank { PhoneNormalizer.normalize628(targetUser.noTelepon) }
                if (currentPhone.isNotBlank() && currentPhone == normPhone) {
                    throw PrivateApiException(422, "Nomor HP baru sama dengan nomor HP yang sudah terikat saat ini.", errorCode = "SAME_PHONE")
                }
            }
            val phoneConflictUser = allUsers.firstOrNull {
                EmailNormalizer.normalizeStrict(it.email) != normEmail && (
                    PhoneNormalizer.normalize628(it.activeDevicePhone) == normPhone ||
                        PhoneNormalizer.normalize628(it.noTelepon) == normPhone
                    )
            }
            val existingDev = dao.getCashierDeviceByPhone(normPhone)
            val deviceConflict = existingDev != null &&
                existingDev.statusDevice.equals("ACTIVE", ignoreCase = true) &&
                existingDev.boundEmail.isNotBlank() &&
                !existingDev.boundEmail.equals(normEmail, ignoreCase = true)
            if (phoneConflictUser != null || deviceConflict) {
                throw PrivateApiException(
                    statusCode = 409,
                    message = "Nomor HP tujuan ($normPhone) sudah dipakai akun email lain.",
                    errorCode = "DEVICE_BOUND_TO_OTHER_EMAIL"
                )
            }

            val session = sessionPrefs.sessionFlow.first()
            val authToken = sessionPrefs.getAuthToken()
            var serverMsg = ""
            if (session.isCloudDatabase && networkMonitor.isCurrentlyOnline()) {
                serverMsg = PrivateApiClient.requestPhoneChangeOtp(
                    baseUrl = resolveConfiguredBaseUrl(),
                    email = normEmail,
                    newPhone = normPhone,
                    reason = cleanReason,
                    deviceLabel = cleanLabel,
                    authToken = authToken,
                    clientKey = resolveConfiguredClientKey()
                )
            } else {
                val otp = (100000 + java.security.SecureRandom().nextInt(900000)).toString()
                val nowMs = System.currentTimeMillis()
                sessionPrefs.savePendingPhoneChangeOtp(
                    email = normEmail,
                    newPhone628 = normPhone,
                    otpCode = otp,
                    expiresAtMs = nowMs + 10L * 60L * 1000L
                )
            }

            val nowMs = System.currentTimeMillis()
            val oldPhone = targetUser?.let {
                PhoneNormalizer.normalize628(it.activeDevicePhone).ifBlank { PhoneNormalizer.normalize628(it.noTelepon) }
            }.orEmpty()
            dao.upsertDeviceTransferRequest(
                DeviceTransferRequestEntity(
                    id = Formatters.generateId("DTR"),
                    cashierEmail = normEmail,
                    oldDevicePhone = oldPhone,
                    requestedDevicePhone = normPhone,
                    deviceLabel = cleanLabel,
                    reason = cleanReason,
                    status = "PENDING",
                    createdAtMs = nowMs
                )
            )
            appendLocalDeviceAuditLog(
                eventType = "PHONE_CHANGE_OTP_SENT",
                cashierEmail = normEmail,
                devicePhone = normPhone,
                previousDevicePhone = oldPhone,
                actor = normEmail,
                status = "INFO",
                detail = "Kode OTP ganti nomor HP dikirim ke email $normEmail: $cleanReason"
            )
            serverMsg.ifBlank {
                "Kode OTP 6 digit telah dikirim ke email $normEmail (berlaku 10 menit). Periksa Kotak Masuk (Inbox) atau folder Spam."
            }
        }
    }

    suspend fun verifyPhoneChangeOtpAndApply(
        email: String,
        newPhone: String,
        otpCode: String,
        deviceLabel: String = "Bebas Device",
        actor: String = "OTP_EMAIL"
    ): Result<AuthApiResult> = withContext(Dispatchers.IO) {
        runCatching {
            val normEmail = EmailNormalizer.normalizeStrict(email)
            if (normEmail.isBlank()) throw IllegalArgumentException("Email akun wajib valid.")
            val normNewPhone = PhoneNormalizer.normalize628(newPhone)
            if (normNewPhone.isBlank()) throw IllegalArgumentException("Nomor HP baru wajib valid (08... / 628...).")
            val cleanOtp = otpCode.filter(Char::isDigit).take(6)
            if (cleanOtp.length != 6) {
                throw PrivateApiException(422, "Masukkan 6 digit kode OTP dari email Anda.", errorCode = "EMAIL_OTP_REQUIRED")
            }
            val cleanLabel = deviceLabel.trim().ifBlank { "Bebas Device" }

            val session = sessionPrefs.sessionFlow.first()
            val authToken = sessionPrefs.getAuthToken()
            val baseUrl = resolveConfiguredBaseUrl()
            val clientKey = resolveConfiguredClientKey()
            val useCloud = session.isCloudDatabase && networkMonitor.isCurrentlyOnline()

            val nowMs = System.currentTimeMillis()
            val allUsers = dao.getUsersOnce()
            val targetUser = allUsers.firstOrNull { EmailNormalizer.normalizeStrict(it.email) == normEmail }

            val phoneConflictUser = allUsers.firstOrNull {
                EmailNormalizer.normalizeStrict(it.email) != normEmail && (
                    PhoneNormalizer.normalize628(it.activeDevicePhone) == normNewPhone ||
                        PhoneNormalizer.normalize628(it.noTelepon) == normNewPhone
                    )
            }
            val existingDev = dao.getCashierDeviceByPhone(normNewPhone)
            val deviceConflict = existingDev != null &&
                existingDev.statusDevice.equals("ACTIVE", ignoreCase = true) &&
                existingDev.boundEmail.isNotBlank() &&
                !existingDev.boundEmail.equals(normEmail, ignoreCase = true)
            if (phoneConflictUser != null || deviceConflict) {
                throw PrivateApiException(
                    statusCode = 409,
                    message = "Nomor HP tujuan ($normNewPhone) sudah dipakai akun email lain.",
                    errorCode = "DEVICE_BOUND_TO_OTHER_EMAIL"
                )
            }

            if (useCloud) {
                val apiRes = PrivateApiClient.verifyPhoneChangeOtp(
                    baseUrl = baseUrl,
                    email = normEmail,
                    newPhone = normNewPhone,
                    otpCode = cleanOtp,
                    deviceLabel = cleanLabel,
                    authToken = authToken,
                    clientKey = clientKey
                )
                val oldPhone = targetUser?.let {
                    PhoneNormalizer.normalize628(it.activeDevicePhone).ifBlank { PhoneNormalizer.normalize628(it.noTelepon) }
                }.orEmpty().ifBlank { dao.getCashierDeviceByEmail(normEmail)?.devicePhone.orEmpty() }
                if (oldPhone.isNotBlank() && oldPhone != normNewPhone) {
                    dao.getCashierDeviceByPhone(oldPhone)?.let { oldDev ->
                        dao.upsertCashierDevice(
                            oldDev.copy(statusDevice = "UNBOUND", boundEmail = "", lastSeen = nowMs)
                        )
                    }
                }
                if (session.loggedInUserId == apiRes.user.id || session.loggedInUserId == targetUser?.id) {
                    persistServerAuthSession(
                        baseUrl = baseUrl,
                        clientKey = clientKey,
                        authRes = apiRes,
                        syncUsers = true,
                        explicitDevicePhone = normNewPhone,
                        explicitDeviceLabel = cleanLabel
                    )
                } else {
                    dao.upsertCashierDevice(
                        CashierDeviceEntity(
                            devicePhone = normNewPhone,
                            deviceLabel = cleanLabel,
                            statusDevice = "ACTIVE",
                            boundEmail = normEmail,
                            boundAt = nowMs,
                            lastSeen = nowMs
                        )
                    )
                    dao.upsertUser(
                        UserEntity.fromDomain(
                            apiRes.user.copy(
                                noTelepon = normNewPhone,
                                activeDevicePhone = normNewPhone,
                                sessionToken = "REVOKED:${extractEpochFromStoredToken(targetUser?.sessionToken.orEmpty()) + 1}"
                            ),
                            pendingSync = false
                        )
                    )
                }
                val isTargetOwner = targetUser?.role?.equals("Owner", ignoreCase = true) == true ||
                    targetUser?.role?.equals("Admin", ignoreCase = true) == true
                if (apiRes.user.isOwner || isTargetOwner) {
                    val coin08 = PhoneNormalizer.normalize08OrNull(normNewPhone).orEmpty()
                    if (coin08.isNotBlank()) sessionPrefs.saveCoinWaPhone(coin08)
                }
                dao.getDeviceTransferRequestsOnce()
                    .filter { it.cashierEmail.equals(normEmail, true) && it.status == "PENDING" }
                    .forEach { req ->
                        dao.upsertDeviceTransferRequest(
                            req.copy(status = "APPROVED", reviewedBy = actor, reviewedAt = nowMs)
                        )
                    }
                appendLocalDeviceAuditLog(
                    eventType = "OTP_PHONE_CHANGE",
                    cashierEmail = normEmail,
                    devicePhone = normNewPhone,
                    previousDevicePhone = oldPhone,
                    actor = actor,
                    status = "SUCCESS",
                    detail = "Nomor HP akun $normEmail berhasil diganti dari '$oldPhone' ke '$normNewPhone' via OTP email."
                )
                return@runCatching apiRes
            }

            // Offline / Local enforcement: consume 6-digit OTP stored for (normEmail, normNewPhone)
            sessionPrefs.consumeValidPhoneChangeOtp(
                email = normEmail,
                newPhone628 = normNewPhone,
                otpCode = cleanOtp,
                nowMs = nowMs
            ).getOrThrow()

            val localUser = targetUser
                ?: throw PrivateApiException(404, "Akun dengan email $normEmail tidak ditemukan.", errorCode = "USER_NOT_FOUND")
            if (!localUser.statusAkun.equals("ACTIVE", ignoreCase = true)) {
                throw PrivateApiException(403, "Akun sedang diblokir oleh Admin.", errorCode = "ACCOUNT_BLOCKED")
            }

            val oldPhone = PhoneNormalizer.normalize628(localUser.activeDevicePhone)
                .ifBlank { PhoneNormalizer.normalize628(localUser.noTelepon) }
                .ifBlank { dao.getCashierDeviceByEmail(normEmail)?.devicePhone.orEmpty() }

            if (oldPhone.isNotBlank() && oldPhone != normNewPhone) {
                dao.getCashierDeviceByPhone(oldPhone)?.let { oldDev ->
                    dao.upsertCashierDevice(
                        oldDev.copy(statusDevice = "UNBOUND", boundEmail = "", lastSeen = nowMs)
                    )
                }
            }
            val newDevice = CashierDeviceEntity(
                devicePhone = normNewPhone,
                deviceLabel = cleanLabel,
                statusDevice = "ACTIVE",
                boundEmail = normEmail,
                boundAt = nowMs,
                lastSeen = nowMs
            )
            dao.upsertCashierDevice(newDevice)

            val nextEpoch = extractEpochFromStoredToken(localUser.sessionToken) + 1
            val newEpochKey = buildActiveEpochKey(nextEpoch, normNewPhone)
            val freshToken = issueMultiDeviceToken(nextEpoch, normNewPhone)
            val updatedUser = localUser.copy(
                noTelepon = normNewPhone,
                activeDevicePhone = normNewPhone,
                sessionToken = newEpochKey,
                pendingSync = isCloudSyncEnabled()
            )
            dao.upsertUser(updatedUser)

            val isOwnerAcc = updatedUser.role.equals("Owner", ignoreCase = true) ||
                updatedUser.role.equals("Admin", ignoreCase = true)
            var updatedStoreDomain: StoreSettings? = null
            if (isOwnerAcc) {
                val phone08 = PhoneNormalizer.normalize08OrNull(normNewPhone).orEmpty()
                val existingStore = dao.getStoreSettingsOnce()
                if (existingStore != null && phone08.isNotBlank()) {
                    val savedStore = existingStore.copy(noTelepon = phone08, pendingSync = isCloudSyncEnabled())
                    dao.upsertStoreSettings(savedStore)
                    sessionPrefs.saveStoreProfileBackup(
                        savedStore.namaWarung,
                        savedStore.alamat,
                        savedStore.noTelepon,
                        savedStore.catatanStruk,
                        savedStore.logoUrl
                    )
                    updatedStoreDomain = savedStore.toDomain(
                        sessionPrefs.printerConfigFlow.first().third,
                        sessionPrefs.printerConfigFlow.first().first,
                        sessionPrefs.printerConfigFlow.first().second
                    )
                }
                if (phone08.isNotBlank()) sessionPrefs.saveCoinWaPhone(phone08)
            }

            dao.getDeviceTransferRequestsOnce()
                .filter { it.cashierEmail.equals(normEmail, true) && it.status == "PENDING" }
                .forEach { req ->
                    dao.upsertDeviceTransferRequest(
                        req.copy(status = "APPROVED", reviewedBy = actor, reviewedAt = nowMs)
                    )
                }

            val isSelfLoggedIn = session.loggedInUserId == updatedUser.id
            if (isSelfLoggedIn) {
                sessionPrefs.saveAuthToken(freshToken)
                sessionPrefs.saveDeviceBindingContext(
                    cashierEmail = normEmail,
                    devicePhone628 = normNewPhone,
                    deviceLabel = cleanLabel,
                    status = "BOUND_ACTIVE",
                    boundAtMs = nowMs
                )
                cachedBindingHeaders = Triple(normEmail, normNewPhone, cleanLabel)
            } else {
                val (curEmail, _, _) = sessionPrefs.getDeviceBindingHeaders()
                if (curEmail == normEmail) {
                    sessionPrefs.saveDeviceBindingContext(
                        cashierEmail = normEmail,
                        devicePhone628 = normNewPhone,
                        deviceLabel = cleanLabel,
                        status = "SESSION_REVOKED",
                        boundAtMs = nowMs
                    )
                    cachedBindingHeaders = Triple(normEmail, normNewPhone, cleanLabel)
                }
            }

            appendLocalDeviceAuditLog(
                eventType = "OTP_PHONE_CHANGE",
                cashierEmail = normEmail,
                devicePhone = normNewPhone,
                previousDevicePhone = oldPhone,
                actor = actor,
                status = "SUCCESS",
                detail = "Nomor HP akun $normEmail diganti dari '$oldPhone' ke '$normNewPhone' dengan verifikasi OTP email."
            )

            AuthApiResult(
                token = freshToken,
                user = updatedUser.toDomain().copy(sessionToken = freshToken),
                storeSettings = updatedStoreDomain,
                coinPhone = PhoneNormalizer.normalize08OrNull(normNewPhone).orEmpty(),
                message = "Nomor HP berhasil diganti ke $normNewPhone.",
                bindingStatus = "BOUND_ACTIVE",
                deviceRecord = newDevice.toDomain()
            )
        }
    }

    suspend fun requestDeviceTransfer(
        cashierEmail: String,
        requestedDevicePhone: String,
        deviceLabel: String = "Bebas Device",
        reason: String = "Ganti nomor HP via OTP email",
        sendOtp: Boolean = true
    ): Result<String> = requestPhoneChangeOtp(
        email = cashierEmail,
        newPhone = requestedDevicePhone,
        reason = reason,
        deviceLabel = deviceLabel
    )

    suspend fun verifyDeviceTransferOtp(
        cashierEmail: String,
        newDevicePhone: String,
        deviceLabel: String = "Bebas Device",
        otpCode: String
    ): Result<String> = verifyPhoneChangeOtpAndApply(
        email = cashierEmail,
        newPhone = newDevicePhone,
        otpCode = otpCode,
        deviceLabel = deviceLabel,
        actor = "OTP:${EmailNormalizer.normalizeStrict(cashierEmail)}"
    ).map { it.message.ifBlank { "Nomor HP berhasil diganti ke ${PhoneNormalizer.normalize628(newDevicePhone)}." } }

    private suspend fun appendLocalDeviceAuditLog(
        eventType: String,
        cashierEmail: String = "",
        devicePhone: String = "",
        previousDevicePhone: String = "",
        actor: String = "",
        status: String = "INFO",
        detail: String = ""
    ) {
        runCatching {
            dao.insertDeviceAuditLog(
                CashierDeviceAuditLogEntity(
                    id = Formatters.generateId("AUD"),
                    eventType = eventType,
                    cashierEmail = cashierEmail,
                    devicePhone = devicePhone,
                    previousDevicePhone = previousDevicePhone,
                    actor = actor,
                    status = status,
                    detail = detail,
                    createdAtMs = System.currentTimeMillis()
                )
            )
        }
    }

    private fun maskPhoneForDisplay(phone: String): String {
        val clean = phone.filter(Char::isDigit)
        if (clean.length <= 6) return clean
        return clean.take(5) + "****" + clean.takeLast(3)
    }

    private suspend fun persistServerAuthSession(
        baseUrl: String,
        clientKey: String,
        authRes: AuthApiResult,
        syncUsers: Boolean,
        explicitDevicePhone: String = "",
        explicitDeviceLabel: String = "",
        verifiedPassword: String = ""
    ) {
        sessionPrefs.saveServerConfig(baseUrl, clientKey)
        if (authRes.token.isNotBlank()) {
            sessionPrefs.saveAuthToken(authRes.token)
        }
        val normEmail = EmailNormalizer.normalizeStrict(authRes.user.email)
            .ifBlank { authRes.user.email.trim().lowercase() }
        val resolvedPhone = PhoneNormalizer.normalize628(explicitDevicePhone)
            .ifBlank { PhoneNormalizer.normalize628(authRes.user.activeDevicePhone) }
            .ifBlank { PhoneNormalizer.normalize628(authRes.deviceRecord?.devicePhone.orEmpty()) }
        val resolvedLabel = explicitDeviceLabel.trim()
            .ifBlank { authRes.deviceRecord?.deviceLabel.orEmpty() }
            .ifBlank { "Perangkat Kasir" }
        val resolvedBindState = authRes.bindingStatus.ifBlank {
            if (resolvedPhone.isNotBlank() && normEmail.isNotBlank()) "BOUND_ACTIVE" else ""
        }
        if (normEmail.isNotBlank() && resolvedPhone.isNotBlank()) {
            val boundAt = authRes.deviceRecord?.boundAt?.takeIf { it > 0L } ?: System.currentTimeMillis()
            sessionPrefs.saveDeviceBindingContext(
                cashierEmail = normEmail,
                devicePhone628 = resolvedPhone,
                deviceLabel = resolvedLabel,
                status = resolvedBindState.ifBlank { "BOUND_ACTIVE" },
                boundAtMs = boundAt
            )
            cachedBindingHeaders = Triple(normEmail, resolvedPhone, resolvedLabel)
            dao.upsertCashierDevice(
                CashierDeviceEntity(
                    devicePhone = resolvedPhone,
                    deviceLabel = resolvedLabel,
                    statusDevice = authRes.deviceRecord?.statusDevice?.ifBlank { "ACTIVE" } ?: "ACTIVE",
                    boundEmail = normEmail,
                    boundAt = boundAt,
                    lastSeen = System.currentTimeMillis()
                )
            )
            appendLocalDeviceAuditLog(
                eventType = if (resolvedBindState == "NEWLY_BOUND") "BIND_CREATED" else "LOGIN_SUCCESS",
                cashierEmail = normEmail,
                devicePhone = resolvedPhone,
                actor = normEmail,
                status = "SUCCESS",
                detail = authRes.message.ifBlank { "Login & verifikasi perangkat 1:1 berhasil." }
            )
        }
        sessionPrefs.saveDatabaseConnection(
            connectionLabel = authRes.user.email.ifBlank { authRes.user.username.ifBlank { "owner@kasirku.app" } },
            apiBaseUrl = baseUrl,
            storageBucket = PrivateApiClient.STORAGE_BUCKET_IMAGES,
            databaseId = PrivateApiClient.buildDatabaseTag(baseUrl)
        )
        sessionPrefs.touchActivityAt()
        val existingLocalPass = dao.getUserById(authRes.user.id)
            ?.password
            ?.takeIf { !it.startsWith("$2") }
            .orEmpty()
        val remotePlainPass = authRes.user.password
            .takeIf { it.isNotBlank() && !it.startsWith("$2") }
            .orEmpty()
        val resolvedPassword = verifiedPassword
            .ifBlank { remotePlainPass }
            .ifBlank { existingLocalPass }
        val mergedUser = authRes.user.copy(
            email = normEmail.ifBlank { authRes.user.email },
            password = resolvedPassword,
            activeDevicePhone = resolvedPhone.ifBlank { authRes.user.activeDevicePhone },
            sessionToken = authRes.token.ifBlank { authRes.user.sessionToken }
        )
        dao.upsertUser(UserEntity.fromDomain(mergedUser, pendingSync = false))
        authRes.storeSettings?.let { remoteStore ->
            dao.upsertStoreSettings(StoreSettingsEntity.fromDomain(remoteStore, pendingSync = false))
            sessionPrefs.saveStoreProfileBackup(
                remoteStore.namaWarung,
                remoteStore.alamat,
                remoteStore.noTelepon,
                remoteStore.catatanStruk,
                remoteStore.logoUrl
            )
        }
        if (syncUsers && authRes.token.isNotBlank()) {
            runCatching {
                CloudSyncBridge.syncUsersOnly(dao, sessionPrefs, baseUrl, authRes.token, clientKey)
            }
        }
    }

    private suspend fun resolveConfiguredBaseUrl(): String {
        val sess = sessionPrefs.sessionFlow.first()
        return PrivateApiClient.normalizeBaseUrl(
            sessionPrefs.getApiBaseUrl().ifBlank { sess.apiBaseUrl }
        )
    }

    private suspend fun resolveConfiguredClientKey(): String =
        PrivateApiClient.sanitizeClientKey(sessionPrefs.getApiClientKey())
            .ifBlank { PrivateApiClient.sanitizeClientKey(BuildConfig.API_CLIENT_KEY) }

    suspend fun saveServerConnectionSettings(baseUrl: String, clientKey: String) {
        val cleanUrl = PrivateApiClient.normalizeBaseUrl(baseUrl)
        val cleanKey = PrivateApiClient.sanitizeClientKey(clientKey)
        sessionPrefs.saveServerConfig(
            apiBaseUrl = cleanUrl,
            clientKey = cleanKey,
            clearEmptyClientKey = true
        )
    }

    private suspend fun ensureLocalOwnerUserIfEmpty(emailLabel: String) {
        val isCloud = isCloudSyncEnabled()
        val (savedOwnerName, savedOwnerPhoto) = sessionPrefs.getSavedOwnerProfileBackup()
        if (dao.getUsersOnce().isEmpty()) {
            dao.upsertUser(
                UserEntity(
                    id = "USR-OWNER",
                    nama = savedOwnerName,
                    username = "owner",
                    password = "owner123",
                    role = "Owner",
                    email = emailLabel.ifBlank { "owner@kasirku.app" },
                    fotoUrl = savedOwnerPhoto,
                    pendingSync = isCloud
                )
            )
        }
        val currentSettings = dao.getStoreSettingsOnce()
        val storeBackup = sessionPrefs.getSavedStoreProfileBackup()
        if (currentSettings == null && storeBackup.namaWarung.isNotBlank()) {
            dao.upsertStoreSettings(
                StoreSettingsEntity(
                    id = 1,
                    namaWarung = storeBackup.namaWarung,
                    alamat = storeBackup.alamat,
                    noTelepon = storeBackup.noTelepon,
                    catatanStruk = storeBackup.catatanStruk.ifBlank { "Terima kasih telah berbelanja!" },
                    logoUrl = storeBackup.logoUrl,
                    printerModul = "v1",
                    printerTipe = "Bluetooth",
                    kertasUkuran = "58mm",
                    tampilAlamat = true,
                    tampilTelp = true,
                    pendingSync = isCloud
                )
            )
        }
    }

    suspend fun syncAll(): Result<Unit> = withContext(Dispatchers.IO) {
        syncBidirectional().map { Unit }
    }

    suspend fun syncUsersOnly(): Result<Unit> = withContext(Dispatchers.IO) {
        syncMutex.withLock {
            runCatching {
                val session = sessionPrefs.sessionFlow.first()
                if (!session.isCloudDatabase) {
                    return@runCatching
                }
                if (!networkMonitor.isCurrentlyOnline()) {
                    throw IOException("Tidak ada koneksi internet.")
                }
                val url = PrivateApiClient.normalizeBaseUrl(
                    sessionPrefs.getApiBaseUrl().ifBlank { session.apiBaseUrl }
                )
                val authToken = sessionPrefs.getAuthToken()
                val clientKey = resolveConfiguredClientKey()
                if (cachedBindingHeaders.first.isBlank() && cachedBindingHeaders.second.isBlank()) {
                    cachedBindingHeaders = sessionPrefs.getDeviceBindingHeaders()
                }
                CloudSyncBridge.syncUsersOnly(dao, sessionPrefs, url, authToken, clientKey)
                Unit
            }
        }
    }

    suspend fun syncPendingOfflineData(): Result<Int> = withContext(Dispatchers.IO) {
        syncBidirectional()
    }

    suspend fun hasPendingLocalChanges(): Boolean =
        hasRetryablePendingLocalChanges(emptySet())

    suspend fun hasRetryablePendingLocalChanges(
        ignoredOptionalTables: Set<String> = emptySet()
    ): Boolean = withContext(Dispatchers.IO) {
        val coreCount = dao.observePendingSyncProducts().first().size +
            dao.observePendingSyncTransactions().first().size +
            dao.observePendingSyncCustomers().first().size +
            dao.observePendingSyncCashFlows().first().size +
            dao.observePendingSyncUsers().first().size
        val optionalCount =
            (if ("suppliers" in ignoredOptionalTables) 0 else dao.observePendingSyncSuppliers().first().size) +
            (if ("stock_movements" in ignoredOptionalTables) 0 else dao.observePendingSyncStockMovements().first().size) +
            (if ("stock_opname" in ignoredOptionalTables) 0 else dao.observePendingSyncStockOpnames().first().size) +
            (if ("product_discounts" in ignoredOptionalTables) 0 else dao.observePendingSyncProductDiscounts().first().size) +
            (if ("activity_logs" in ignoredOptionalTables) 0 else dao.observePendingSyncActivityLogs().first().size) +
            (if ("tutup_kasir" in ignoredOptionalTables) 0 else dao.observePendingSyncTutupKasir().first().size) +
            (if ("promo_vouchers" in ignoredOptionalTables) 0 else dao.observePendingSyncPromoVouchers().first().size) +
            (if ("sales_returns" in ignoredOptionalTables) 0 else dao.observePendingSyncSalesReturns().first().size)

        coreCount > 0 ||
            optionalCount > 0 ||
            sessionPrefs.getPendingDeletedProducts().isNotEmpty() ||
            sessionPrefs.getPendingDeletedUsers().isNotEmpty() ||
            sessionPrefs.getPendingDeletedTransactions().isNotEmpty() ||
            sessionPrefs.getPendingDeletedCustomers().isNotEmpty() ||
            sessionPrefs.getPendingDeletedCashFlows().isNotEmpty() ||
            ("suppliers" !in ignoredOptionalTables && sessionPrefs.getPendingDeletedSuppliers().isNotEmpty()) ||
            ("product_discounts" !in ignoredOptionalTables && sessionPrefs.getPendingDeletedDiscounts().isNotEmpty()) ||
            ("promo_vouchers" !in ignoredOptionalTables && sessionPrefs.getPendingDeletedVouchers().isNotEmpty()) ||
            ("sales_returns" !in ignoredOptionalTables && sessionPrefs.getPendingDeletedReturns().isNotEmpty()) ||
            sessionPrefs.isPendingResetSaldo()
    }

    /**
     * Bidirectional sync between local Room storage and Private Hosting REST API.
     * Local offline changes (pendingSync = true, pending deletions, pending reset) are merged
     * cleanly so neither local offline work nor remote updates are lost.
     */
    suspend fun syncBidirectional(forceFullReconcile: Boolean = false): Result<Int> =
        syncBidirectionalDetailed(forceFullReconcile).map { it.syncedChanges }

    suspend fun syncBidirectionalDetailed(forceFullReconcile: Boolean = false): Result<SyncBridgeResult> = withContext(Dispatchers.IO) {
        syncMutex.withLock {
            runCatching {
                val session = sessionPrefs.sessionFlow.first()
                if (session.isLocalLimitedMode || session.databaseId == LOCAL_LIMITED_DB_ID) {
                    return@runCatching SyncBridgeResult(0)
                }
                if (!session.isDatabaseConnected || session.databaseId.isBlank()) {
                    throw IllegalStateException("Server hosting belum terhubung.")
                }
                if (!networkMonitor.isCurrentlyOnline()) {
                    throw IOException("Tidak ada koneksi internet.")
                }

                val url = PrivateApiClient.normalizeBaseUrl(
                    sessionPrefs.getApiBaseUrl().ifBlank { session.apiBaseUrl }
                )
                val authToken = sessionPrefs.getAuthToken()
                val clientKey = resolveConfiguredClientKey()
                if (cachedBindingHeaders.first.isBlank() && cachedBindingHeaders.second.isBlank()) {
                    cachedBindingHeaders = sessionPrefs.getDeviceBindingHeaders()
                }

                val res = try {
                    CloudSyncBridge.syncAllTables(
                        dao = dao,
                        sessionPrefs = sessionPrefs,
                        baseUrl = url,
                        authToken = authToken,
                        clientKey = clientKey,
                        forceFullReconcile = forceFullReconcile
                    )
                } catch (err: Throwable) {
                    if (PrivateApiClient.isAccountPurgedError(err)) {
                        purgeAllAccountDataLocally()
                    }
                    throw err
                }
                if (res.syncedChanges > 0) {
                    sessionPrefs.touchActivityAt()
                }
                runCatching {
                    pruneOldSyncedTransactions()
                    cleanupOrphanLocalImages()
                }
                res
            }
        }
    }

    suspend fun pruneOldSyncedTransactions(
        retentionDays: Int? = null,
        todayDate: String = Formatters.todayDate()
    ): Int = withContext(Dispatchers.IO) {
        val days = (retentionDays ?: sessionPrefs.getTransactionRetentionDays()).coerceIn(90, 180)
        val cal = java.util.Calendar.getInstance()
        runCatching {
            val sdf = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
            cal.time = sdf.parse(todayDate) ?: java.util.Date()
            cal.add(java.util.Calendar.DAY_OF_YEAR, -days)
            val cutoff = sdf.format(cal.time)
            dao.pruneOldSyncedTransactions(cutoff)
        }.getOrDefault(0)
    }

    suspend fun cleanupOrphanLocalImages(minAgeMs: Long = 5L * 60L * 1000L): Int = withContext(Dispatchers.IO) {
        val dir = File(context.filesDir, "local_images")
        if (!dir.exists() || !dir.isDirectory) return@withContext 0
        val referenced = HashSet<String>()
        fun collectRef(uriOrPath: String?) {
            val clean = uriOrPath?.trim().orEmpty()
            if (clean.isBlank()) return
            val name = clean.substringAfterLast('/').substringBefore('?')
            if (name.isNotBlank()) referenced.add(name)
        }
        dao.getProductsOnce().forEach { collectRef(it.fotoUrl) }
        dao.getUsersOnce().forEach { collectRef(it.fotoUrl) }
        collectRef(dao.getStoreSettingsOnce()?.logoUrl)
        collectRef(sessionPrefs.getSavedOwnerProfileBackup().second)

        val cutoffMs = System.currentTimeMillis() - minAgeMs.coerceAtLeast(0L)
        var deleted = 0
        dir.listFiles()?.forEach { file ->
            if (file.isFile && file.name !in referenced && file.lastModified() < cutoffMs) {
                if (file.delete()) deleted++
            }
        }
        deleted
    }

    // --- Image Upload to Private Hosting Storage with local offline fallback ---

    suspend fun uploadProductImage(uri: Uri, prefix: String = "img"): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val session = sessionPrefs.sessionFlow.first()
                val bytes = compressUriToJpeg(uri)
                val fileName = "${prefix}_${System.currentTimeMillis()}.jpg"

                if (!session.isCloudDatabase || !networkMonitor.isCurrentlyOnline()) {
                    return@runCatching saveBytesLocally(fileName, bytes)
                }

                val url = PrivateApiClient.normalizeBaseUrl(
                    sessionPrefs.getApiBaseUrl().ifBlank { session.apiBaseUrl }
                )
                val authToken = sessionPrefs.getAuthToken()
                val clientKey = resolveConfiguredClientKey()

                runCatching {
                    PrivateApiClient.uploadImage(url, authToken, clientKey, fileName, bytes)
                }.getOrElse {
                    saveBytesLocally(fileName, bytes)
                }
            }
        }

    private fun saveBytesLocally(fileName: String, bytes: ByteArray): String {
        val dir = File(context.filesDir, "local_images").apply { mkdirs() }
        val dest = File(dir, fileName)
        dest.writeBytes(bytes)
        return Uri.fromFile(dest).toString()
    }

    private fun compressUriToJpeg(uri: Uri): ByteArray {
        val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw IllegalStateException("Gagal membaca gambar yang dipilih.")
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, boundsOpts)
        if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) {
            return rawBytes
        }
        val maxSide = 800
        var sampleSize = 1
        while (boundsOpts.outWidth / sampleSize > maxSide * 2 || boundsOpts.outHeight / sampleSize > maxSide * 2) {
            sampleSize *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts)
            ?: return rawBytes
        val scale = minOf(1f, maxSide.toFloat() / maxOf(decoded.width, decoded.height))
        val target = if (scale < 1f) {
            Bitmap.createScaledBitmap(
                decoded,
                (decoded.width * scale).toInt().coerceAtLeast(1),
                (decoded.height * scale).toInt().coerceAtLeast(1),
                true
            )
        } else {
            decoded
        }
        val out = ByteArrayOutputStream()
        target.compress(Bitmap.CompressFormat.JPEG, 82, out)
        if (target !== decoded) {
            target.recycle()
        }
        decoded.recycle()
        return out.toByteArray()
    }

    // --- CRUD Sync Helpers (Offline-first Room + Background Private Hosting Sync) ---

    suspend fun isPhoneUsedByOtherAccount(
        normalized628: String,
        excludeUserId: String? = null,
        excludeOwnerAccounts: Boolean = false
    ): Boolean = withContext(Dispatchers.IO) {
        if (normalized628.isBlank()) return@withContext false
        val duplicateInUsers = dao.getUsersOnce().any { u ->
            val excludedByOwnerRole = excludeOwnerAccounts && (
                u.id == "USR-OWNER" ||
                    u.role.equals("Owner", ignoreCase = true) ||
                    u.role.equals("Admin", ignoreCase = true)
                )
            u.id != excludeUserId &&
                !excludedByOwnerRole && (
                PhoneNormalizer.normalize628(u.noTelepon) == normalized628 ||
                    PhoneNormalizer.normalize628(u.activeDevicePhone) == normalized628
                )
        }
        if (duplicateInUsers) return@withContext true
        if (!excludeOwnerAccounts && excludeUserId != "USR-OWNER") {
            val storePhone = dao.getStoreSettingsOnce()?.noTelepon.orEmpty()
            if (PhoneNormalizer.normalize628(storePhone) == normalized628) {
                return@withContext true
            }
        }
        false
    }

    suspend fun isUsernameUsedByOtherAccount(
        username: String,
        excludeUserId: String? = null
    ): Boolean = withContext(Dispatchers.IO) {
        val clean = username.trim()
        if (clean.isBlank()) return@withContext false
        dao.getUsersOnce().any { u ->
            u.id != excludeUserId && u.username.trim().equals(clean, ignoreCase = true)
        }
    }

    suspend fun isEmailUsedByOtherAccount(
        normalizedEmail: String,
        excludeUserId: String? = null
    ): Boolean = withContext(Dispatchers.IO) {
        if (normalizedEmail.isBlank()) return@withContext false
        dao.getUsersOnce().any { u ->
            u.id != excludeUserId &&
                EmailNormalizer.normalizeStrict(u.email) == normalizedEmail
        }
    }

    suspend fun upsertUser(user: UserAccount): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanUsername = user.username.trim()
            if (cleanUsername.isNotBlank() && isUsernameUsedByOtherAccount(cleanUsername, excludeUserId = user.id)) {
                throw IllegalStateException("Username '$cleanUsername' sudah dipakai oleh akun lain. Silakan buat username lain.")
            }
            val normEmail = if (user.email.isNotBlank()) {
                EmailNormalizer.normalizeStrict(user.email).also {
                    if (it.isBlank()) {
                        throw IllegalArgumentException("Format email kasir tidak valid (contoh: kasir@gmail.com).")
                    }
                    if (isEmailUsedByOtherAccount(normalizedEmail = it, excludeUserId = user.id)) {
                        throw IllegalStateException("Email '$it' sudah dipakai oleh akun kasir lain.")
                    }
                }
            } else {
                ""
            }
            val norm628 = if (user.noTelepon.isNotBlank()) {
                PhoneNormalizer.normalize628(user.noTelepon).also {
                    if (it.isBlank()) {
                        throw IllegalArgumentException("Format nomor HP tidak valid (gunakan 08... atau 628...).")
                    }
                    if (isPhoneUsedByOtherAccount(
                            normalized628 = it,
                            excludeUserId = user.id,
                            excludeOwnerAccounts = user.isOwner
                        )
                    ) {
                        throw IllegalStateException("Nomor HP sudah terdaftar pada akun lain.")
                    }
                }
            } else {
                ""
            }
            val existing = dao.getUserById(user.id)
            val existingBoundPhone = existing?.let {
                PhoneNormalizer.normalize628(it.activeDevicePhone).ifBlank { PhoneNormalizer.normalize628(it.noTelepon) }
            }.orEmpty()
            val requestedBoundPhone = PhoneNormalizer.normalize628(user.activeDevicePhone).ifBlank { norm628 }
            if (existing != null &&
                existingBoundPhone.isNotBlank() &&
                requestedBoundPhone.isNotBlank() &&
                requestedBoundPhone != existingBoundPhone
            ) {
                throw PrivateApiException(
                    statusCode = 422,
                    message = "Mengganti nomor HP terdaftar ($existingBoundPhone -> $requestedBoundPhone) wajib verifikasi kode OTP dari email terlebih dahulu.",
                    errorCode = "EMAIL_OTP_REQUIRED"
                )
            }
            val resolvedActivePhone = PhoneNormalizer.normalize628(user.activeDevicePhone)
                .ifBlank { existing?.activeDevicePhone.orEmpty() }
            val existingLocalPass = existing?.password?.takeIf { !it.startsWith("$2") }.orEmpty()
            val resolvedPass = if (user.password.isNotBlank() && !user.password.startsWith("$2")) {
                user.password
            } else {
                existingLocalPass
            }
            val cleanUser = user.copy(
                username = cleanUsername,
                password = resolvedPass,
                email = normEmail,
                noTelepon = norm628.ifBlank { existing?.noTelepon.orEmpty() },
                statusAkun = user.statusAkun.ifBlank { existing?.statusAkun.orEmpty().ifBlank { "ACTIVE" } },
                activeDevicePhone = resolvedActivePhone,
                sessionToken = user.sessionToken.ifBlank { existing?.sessionToken.orEmpty() }
            )
            val isCloud = isCloudSyncEnabled()
            if (cleanUser.isOwner) {
                sessionPrefs.saveOwnerProfileBackup(cleanUser.nama, cleanUser.fotoUrl)
            }
            dao.upsertUser(UserEntity.fromDomain(cleanUser, pendingSync = isCloud))
            sessionPrefs.touchActivityAt()
            triggerAutomaticSyncIfCloudEnabled()
        }
    }

    suspend fun recordCustomItemHistory(
        namaProduk: String,
        satuan: String,
        harga: Long
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanName = namaProduk.trim()
            if (cleanName.isBlank()) return@runCatching
            val safeUnit = satuan.trim().ifBlank { "pcs" }
            val safePrice = harga.coerceAtLeast(0L)
            val existing = dao.getCustomItemsHistoryOnce().firstOrNull {
                it.namaProduk.equals(cleanName, ignoreCase = true)
            }
            val isCloud = isCloudSyncEnabled()
            val now = System.currentTimeMillis()
            val entity = if (existing != null) {
                existing.copy(
                    namaProduk = cleanName,
                    satuan = safeUnit,
                    hargaTerakhir = safePrice,
                    usageCount = existing.usageCount + 1,
                    lastUsedAtMs = now,
                    pendingSync = isCloud
                )
            } else {
                CustomItemHistoryEntity(
                    id = Formatters.generateId("CUSTITEM"),
                    namaProduk = cleanName,
                    satuan = safeUnit,
                    hargaTerakhir = safePrice,
                    usageCount = 1,
                    lastUsedAtMs = now,
                    pendingSync = isCloud
                )
            }
            dao.upsertCustomItemHistory(entity)
            triggerAutomaticSyncIfCloudEnabled()
        }
    }

    suspend fun deleteUser(userId: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            dao.deleteUserById(userId)
            if (isCloudSyncEnabled()) {
                sessionPrefs.addPendingDeletedUser(userId)
            }
            triggerAutomaticSyncIfCloudEnabled()
        }
    }

    suspend fun upsertCustomer(customer: Customer): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val isCloud = isCloudSyncEnabled()
            dao.upsertCustomer(CustomerEntity.fromDomain(customer, pendingSync = isCloud))
            triggerAutomaticSyncIfCloudEnabled()
        }
    }

    suspend fun deleteCustomer(customerId: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            dao.deleteCustomerById(customerId)
            if (isCloudSyncEnabled()) {
                sessionPrefs.addPendingDeletedCustomer(customerId)
            }
            triggerAutomaticSyncIfCloudEnabled()
        }
    }

    suspend fun deleteCustomersBatch(customerIds: Collection<String>): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            if (customerIds.isEmpty()) return@runCatching
            dao.deleteCustomersByIds(customerIds.toList())
            if (isCloudSyncEnabled()) {
                sessionPrefs.addPendingDeletedCustomers(customerIds)
            }
            triggerAutomaticSyncIfCloudEnabled()
        }
    }

    private suspend fun resolveOrUpsertCustomerFromTransaction(
        existingCustomerId: String?,
        customerName: String,
        customerPhone: String,
        totalHarga: Long,
        status: String,
        pendingSync: Boolean,
        saveNewCustomer: Boolean,
        pointsEarned: Int = 0,
        pointsRedeemed: Int = 0,
        creditUsed: Long = 0L
    ): CustomerEntity? {
        val cleanName = customerName.trim()
        val cleanPhone = customerPhone.trim()
        val existing = when {
            !existingCustomerId.isNullOrBlank() -> dao.getCustomerById(existingCustomerId)
            cleanPhone.isNotBlank() -> dao.getCustomerByPhone(cleanPhone)
            cleanName.isNotBlank() -> dao.getCustomerByName(cleanName)
            else -> null
        }

        if (existing == null && (!saveNewCustomer || (cleanName.isBlank() && cleanPhone.isBlank()))) {
            return null
        }

        val now = System.currentTimeMillis()
        val isHutang = status.equals("Hutang", ignoreCase = true)
        val updatedEntity = if (existing != null) {
            existing.copy(
                nama = cleanName.ifBlank { existing.nama },
                noTelepon = cleanPhone.ifBlank { existing.noTelepon },
                totalTransaksi = existing.totalTransaksi + 1,
                totalBelanja = existing.totalBelanja + totalHarga,
                totalHutang = if (isHutang) existing.totalHutang + totalHarga else existing.totalHutang,
                loyaltyPoints = (existing.loyaltyPoints - pointsRedeemed.coerceAtLeast(0) + pointsEarned.coerceAtLeast(0))
                    .coerceAtLeast(0),
                creditBalance = (existing.creditBalance - creditUsed.coerceAtLeast(0L)).coerceAtLeast(0L),
                updatedAtMs = now,
                pendingSync = pendingSync
            )
        } else {
            CustomerEntity(
                id = Formatters.generateId("CST"),
                nama = cleanName.ifBlank { cleanPhone },
                noTelepon = cleanPhone,
                totalTransaksi = 1,
                totalBelanja = totalHarga,
                totalHutang = if (isHutang) totalHarga else 0L,
                loyaltyPoints = pointsEarned.coerceAtLeast(0),
                creditBalance = 0L,
                updatedAtMs = now,
                pendingSync = pendingSync
            )
        }
        dao.upsertCustomer(updatedEntity)
        return updatedEntity
    }

    private suspend fun isCloudSyncEnabled(): Boolean =
        sessionPrefs.sessionFlow.first().isCloudDatabase

    private suspend fun triggerAutomaticSyncIfCloudEnabled() {
        if (isCloudSyncEnabled()) {
            SyncCoordinator.triggerBackgroundSync(context)
        }
    }

    suspend fun upsertProduct(product: Product): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val isCloud = isCloudSyncEnabled()
            dao.upsertProduct(ProductEntity.fromDomain(product, pendingSync = isCloud))
            triggerAutomaticSyncIfCloudEnabled()
        }
    }

    suspend fun insertProductsBatch(products: List<Product>): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val isCloud = isCloudSyncEnabled()
            dao.insertProducts(products.map { ProductEntity.fromDomain(it, pendingSync = isCloud) })
            triggerAutomaticSyncIfCloudEnabled()
        }
    }

    suspend fun deleteProduct(productId: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            dao.deleteProductById(productId)
            if (isCloudSyncEnabled()) {
                sessionPrefs.addPendingDeletedProduct(productId)
            }
            triggerAutomaticSyncIfCloudEnabled()
        }
    }

    suspend fun deleteProductsBatch(productIds: Collection<String>): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            if (productIds.isEmpty()) return@runCatching
            dao.deleteProductsByIds(productIds.toList())
            if (isCloudSyncEnabled()) {
                sessionPrefs.addPendingDeletedProducts(productIds)
            }
            triggerAutomaticSyncIfCloudEnabled()
        }
    }

    suspend fun saveTransaction(
        transaction: TransactionRecord,
        deductStock: Boolean = true,
        saveNewCustomer: Boolean = false,
        appliedVoucherCode: String = "",
        pointsEarned: Int = transaction.parsePointsEarned(),
        pointsRedeemed: Int = transaction.parsePointsRedeemed(),
        creditUsed: Long = transaction.parseCreditUsed()
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val existingTx = dao.getTransactionById(transaction.idTransaksi)
            val isCloud = isCloudSyncEnabled()
            val resolvedCustomer = if (existingTx == null) {
                resolveOrUpsertCustomerFromTransaction(
                    existingCustomerId = transaction.customerId,
                    customerName = transaction.parseCustomerName(),
                    customerPhone = transaction.parseCustomerPhone(),
                    totalHarga = transaction.totalHarga,
                    status = transaction.status,
                    pendingSync = isCloud,
                    saveNewCustomer = saveNewCustomer,
                    pointsEarned = pointsEarned,
                    pointsRedeemed = pointsRedeemed,
                    creditUsed = creditUsed
                )
            } else null

            val txWithCustomer = transaction.copy(
                customerId = resolvedCustomer?.id ?: transaction.customerId
            )
            val txEntity = TransactionEntity.fromDomain(txWithCustomer, pendingSync = isCloud)
            val items = txWithCustomer.parseItems()
            val itemEntities = items.map { TransactionItemEntity.fromCartItem(txWithCustomer.idTransaksi, it) }

            dao.saveTransactionWithItems(txEntity, itemEntities)

            val cleanCode = appliedVoucherCode.ifBlank { txWithCustomer.parseVoucherCode() }.trim().uppercase()
            if (existingTx == null && cleanCode.isNotBlank()) {
                dao.getPromoVoucherByCode(cleanCode)?.let { v ->
                    dao.upsertPromoVoucher(
                        v.copy(
                            usedCount = v.usedCount + 1,
                            updatedAtMs = System.currentTimeMillis(),
                            pendingSync = isCloud
                        )
                    )
                }
            }

            if (deductStock && items.isNotEmpty()) {
                val currentProducts = dao.getProductsOnce().associateBy { it.id }
                items.forEach { item ->
                    val existing = currentProducts[item.productId]
                    if (existing != null && existing.stok >= 0) {
                        val newStock = (existing.stok - item.qty).coerceAtLeast(0)
                        dao.updateProductStock(
                            productId = existing.id,
                            newStock = newStock,
                            pendingSync = isCloud
                        )
                        dao.upsertStockMovement(
                            StockMovementEntity(
                                id = Formatters.generateId("MOV"),
                                productId = existing.id,
                                namaProduk = existing.namaProduk,
                                jenis = "PENJUALAN",
                                qtyPerubahan = -item.qty,
                                stokSebelum = existing.stok,
                                stokSesudah = newStock,
                                hargaSatuan = item.hargaJual,
                                supplierId = "",
                                supplierNama = "",
                                noReferensi = txWithCustomer.idTransaksi,
                                catatan = "Penjualan POS (${txWithCustomer.metodePesanan})",
                                tanggal = txWithCustomer.tanggal,
                                waktu = txWithCustomer.waktu,
                                petugas = txWithCustomer.kasir,
                                pendingSync = isCloud
                            )
                        )
                    }
                }
            }
            sessionPrefs.touchActivityAt()
            triggerAutomaticSyncIfCloudEnabled()
        }
    }

    // --- Warehouse (Gudang) CRUD & Stock Audit Operations ---

    suspend fun upsertSupplier(supplier: Supplier): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val isCloud = isCloudSyncEnabled()
            dao.upsertSupplier(SupplierEntity.fromDomain(supplier, pendingSync = isCloud))
            triggerAutomaticSyncIfCloudEnabled()
        }
    }

    suspend fun deleteSupplier(supplierId: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            dao.deleteSupplierById(supplierId)
            if (isCloudSyncEnabled()) {
                sessionPrefs.addPendingDeletedSupplier(supplierId)
            }
            triggerAutomaticSyncIfCloudEnabled()
        }
    }

    suspend fun recordStockInbound(
        product: Product,
        qtyMasuk: Int,
        hargaBeliBaru: Long?,
        supplier: Supplier?,
        noReferensi: String,
        catatan: String,
        petugas: String,
        catatKasKeluar: Boolean,
        metodeKas: String = "Tunai"
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            if (qtyMasuk <= 0) throw IllegalArgumentException("Jumlah barang masuk harus > 0.")
            val isCloud = isCloudSyncEnabled()
            val current = dao.getProductById(product.id) ?: ProductEntity.fromDomain(product, pendingSync = isCloud)
            if (current.stok < 0) {
                throw IllegalStateException("Produk '${current.namaProduk}' menggunakan Stok Tak Terbatas.")
            }
            val newStock = current.stok + qtyMasuk
            val effectiveBuyPrice = hargaBeliBaru?.takeIf { it > 0L } ?: current.hargaBeli
            val nowDate = Formatters.todayDate()
            val nowTime = Formatters.currentTime()

            dao.upsertProduct(
                current.copy(
                    stok = newStock,
                    hargaBeli = effectiveBuyPrice,
                    updatedAtMs = System.currentTimeMillis(),
                    pendingSync = isCloud
                )
            )
            dao.upsertStockMovement(
                StockMovementEntity(
                    id = Formatters.generateId("MOV"),
                    productId = current.id,
                    namaProduk = current.namaProduk,
                    jenis = "MASUK",
                    qtyPerubahan = qtyMasuk,
                    stokSebelum = current.stok,
                    stokSesudah = newStock,
                    hargaSatuan = effectiveBuyPrice,
                    supplierId = supplier?.id.orEmpty(),
                    supplierNama = supplier?.nama.orEmpty(),
                    noReferensi = noReferensi.trim(),
                    catatan = catatan.trim().ifBlank { "Barang masuk gudang" },
                    tanggal = nowDate,
                    waktu = nowTime,
                    petugas = petugas,
                    pendingSync = isCloud
                )
            )
            if (catatKasKeluar && effectiveBuyPrice > 0L) {
                val totalCost = effectiveBuyPrice * qtyMasuk
                dao.upsertCashFlow(
                    CashFlowEntity(
                        idKas = Formatters.generateId("KAS"),
                        tanggal = nowDate,
                        waktu = nowTime,
                        jenisTransaksi = "Keluar",
                        metode = metodeKas,
                        nominal = totalCost,
                        keterangan = "Pembelian Stok ${current.namaProduk} ($qtyMasuk ${current.satuan})${if (supplier != null) " - ${supplier.nama}" else ""}",
                        inputOleh = petugas,
                        pendingSync = isCloud
                    )
                )
            }
            triggerAutomaticSyncIfCloudEnabled()
        }
    }

    suspend fun recordStockOutbound(
        product: Product,
        qtyKeluar: Int,
        alasan: String,
        catatan: String,
        petugas: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            if (qtyKeluar <= 0) throw IllegalArgumentException("Jumlah stok keluar harus > 0.")
            val isCloud = isCloudSyncEnabled()
            val current = dao.getProductById(product.id) ?: ProductEntity.fromDomain(product, pendingSync = isCloud)
            if (current.stok < 0) {
                throw IllegalStateException("Produk '${current.namaProduk}' menggunakan Stok Tak Terbatas.")
            }
            val newStock = (current.stok - qtyKeluar).coerceAtLeast(0)
            val actualDelta = newStock - current.stok
            val nowDate = Formatters.todayDate()
            val nowTime = Formatters.currentTime()

            dao.updateProductStock(
                productId = current.id,
                newStock = newStock,
                pendingSync = isCloud
            )
            dao.upsertStockMovement(
                StockMovementEntity(
                    id = Formatters.generateId("MOV"),
                    productId = current.id,
                    namaProduk = current.namaProduk,
                    jenis = "KELUAR",
                    qtyPerubahan = actualDelta,
                    stokSebelum = current.stok,
                    stokSesudah = newStock,
                    hargaSatuan = current.hargaBeli,
                    supplierId = "",
                    supplierNama = "",
                    noReferensi = alasan,
                    catatan = catatan.trim().ifBlank { alasan },
                    tanggal = nowDate,
                    waktu = nowTime,
                    petugas = petugas,
                    pendingSync = isCloud
                )
            )
            triggerAutomaticSyncIfCloudEnabled()
        }
    }

    suspend fun applyStockOpname(
        entries: List<OpnameDraftEntry>,
        catatanUmum: String,
        petugas: String
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            if (entries.isEmpty()) return@runCatching 0
            val isCloud = isCloudSyncEnabled()
            val nowDate = Formatters.todayDate()
            val nowTime = Formatters.currentTime()
            var adjustedCount = 0

            entries.forEach { entry ->
                val current = dao.getProductById(entry.product.id) ?: return@forEach
                if (current.stok < 0) return@forEach
                val sistem = current.stok
                val fisik = entry.stokFisik.coerceAtLeast(0)
                val selisih = fisik - sistem
                val nilaiSelisih = selisih.toLong() * current.hargaBeli
                val note = entry.catatan.ifBlank { catatanUmum }.ifBlank { "Stock Opname Gudang" }

                dao.upsertStockOpname(
                    StockOpnameEntity(
                        id = Formatters.generateId("OPN"),
                        tanggal = nowDate,
                        waktu = nowTime,
                        productId = current.id,
                        namaProduk = current.namaProduk,
                        stokSistem = sistem,
                        stokFisik = fisik,
                        selisih = selisih,
                        nilaiSelisih = nilaiSelisih,
                        catatan = note,
                        petugas = petugas,
                        pendingSync = isCloud
                    )
                )

                if (selisih != 0) {
                    dao.updateProductStock(
                        productId = current.id,
                        newStock = fisik,
                        pendingSync = isCloud
                    )
                    dao.upsertStockMovement(
                        StockMovementEntity(
                            id = Formatters.generateId("MOV"),
                            productId = current.id,
                            namaProduk = current.namaProduk,
                            jenis = "OPNAME",
                            qtyPerubahan = selisih,
                            stokSebelum = sistem,
                            stokSesudah = fisik,
                            hargaSatuan = current.hargaBeli,
                            supplierId = "",
                            supplierNama = "",
                            noReferensi = "OPN-$nowDate",
                            catatan = note,
                            tanggal = nowDate,
                            waktu = nowTime,
                            petugas = petugas,
                            pendingSync = isCloud
                        )
                    )
                    adjustedCount++
                }
            }
            triggerAutomaticSyncIfCloudEnabled()
            adjustedCount
        }
    }

    suspend fun deleteTransactionsBatch(transactionIds: Collection<String>): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                if (transactionIds.isEmpty()) return@runCatching
                dao.deleteTransactionsByIds(transactionIds.toList())
                if (isCloudSyncEnabled()) {
                    sessionPrefs.addPendingDeletedTransactions(transactionIds)
                }
                triggerAutomaticSyncIfCloudEnabled()
            }
        }

    suspend fun updateTransactionsBatch(updated: List<TransactionRecord>): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val isCloud = isCloudSyncEnabled()
                updated.forEach { tx ->
                    val previous = dao.getTransactionById(tx.idTransaksi)
                    val customerId = tx.customerId ?: previous?.customerId
                    val wasDebt = previous?.status.equals("Hutang", ignoreCase = true)
                    val isNowPaid = tx.status.equals("Selesai", ignoreCase = true) ||
                        tx.status.equals("Lunas", ignoreCase = true)
                    if (wasDebt && isNowPaid && !customerId.isNullOrBlank()) {
                        dao.getCustomerById(customerId)?.let { customer ->
                            dao.upsertCustomer(
                                customer.copy(
                                    totalHutang = (customer.totalHutang - tx.totalHarga).coerceAtLeast(0L),
                                    updatedAtMs = System.currentTimeMillis(),
                                    pendingSync = isCloud
                                )
                            )
                        }
                    }
                    val resolvedTx = tx.copy(customerId = customerId)
                    val txEntity = TransactionEntity.fromDomain(resolvedTx, pendingSync = isCloud)
                    val items = resolvedTx.parseItems().map {
                        TransactionItemEntity.fromCartItem(resolvedTx.idTransaksi, it)
                    }
                    dao.saveTransactionWithItems(txEntity, items)
                }
                triggerAutomaticSyncIfCloudEnabled()
            }
        }

    suspend fun appendCashFlow(record: CashFlowRecord): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val isCloud = isCloudSyncEnabled()
            dao.upsertCashFlow(CashFlowEntity.fromDomain(record, pendingSync = isCloud))
            triggerAutomaticSyncIfCloudEnabled()
        }
    }

    suspend fun updateCashFlow(record: CashFlowRecord): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val isCloud = isCloudSyncEnabled()
            dao.upsertCashFlow(CashFlowEntity.fromDomain(record, pendingSync = isCloud))
            triggerAutomaticSyncIfCloudEnabled()
        }
    }

    suspend fun deleteCashFlowsBatch(cashFlowIds: Collection<String>): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                if (cashFlowIds.isEmpty()) return@runCatching
                dao.deleteCashFlowsByIds(cashFlowIds.toList())
                if (isCloudSyncEnabled()) {
                    sessionPrefs.addPendingDeletedCashFlows(cashFlowIds)
                }
                triggerAutomaticSyncIfCloudEnabled()
            }
        }

    suspend fun saveStoreSettings(settings: StoreSettings): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val isCloud = isCloudSyncEnabled()
            sessionPrefs.saveStoreProfileBackup(
                settings.namaWarung,
                settings.alamat,
                settings.noTelepon,
                settings.catatanStruk,
                settings.logoUrl
            )
            dao.upsertStoreSettings(StoreSettingsEntity.fromDomain(settings, pendingSync = isCloud))
            sessionPrefs.savePrinterDevice(settings.printerAddress, settings.printerName)
            sessionPrefs.saveShowLogo(settings.tampilLogo)
            sessionPrefs.saveWhatsAppConfig(settings.waStoreNumber, settings.waPreferBusiness)
            sessionPrefs.touchActivityAt()
            triggerAutomaticSyncIfCloudEnabled()
        }
    }

    suspend fun saveStoreProfileSettings(
        namaWarung: String,
        alamat: String,
        noTelepon: String,
        catatanStruk: String,
        logoUrl: String? = null
    ): Result<StoreSettings> = withContext(Dispatchers.IO) {
        runCatching {
            val isCloud = isCloudSyncEnabled()
            val (printerAddr, printerName, showLogo) = sessionPrefs.printerConfigFlow.first()
            val (waNum, waBiz) = sessionPrefs.waConfigFlow.first()
            val existing = dao.getStoreSettingsOnce()?.toDomain(showLogo, printerAddr, printerName)
                ?: StoreSettings(
                    tampilLogo = showLogo,
                    printerAddress = printerAddr,
                    printerName = printerName,
                    waStoreNumber = waNum,
                    waPreferBusiness = waBiz
                )
            val resolvedLogo = logoUrl ?: existing.logoUrl
            val updated = existing.copy(
                namaWarung = namaWarung.trim(),
                alamat = alamat.trim(),
                noTelepon = noTelepon.trim(),
                catatanStruk = catatanStruk.trim(),
                logoUrl = resolvedLogo
            )
            sessionPrefs.saveStoreProfileBackup(
                updated.namaWarung,
                updated.alamat,
                updated.noTelepon,
                updated.catatanStruk,
                updated.logoUrl
            )
            dao.upsertStoreSettings(StoreSettingsEntity.fromDomain(updated, pendingSync = isCloud))
            sessionPrefs.touchActivityAt()
            triggerAutomaticSyncIfCloudEnabled()
            updated
        }
    }

    suspend fun savePrinterSettings(
        printerModul: String,
        printerTipe: String,
        kertasUkuran: String,
        tampilLogo: Boolean,
        tampilAlamat: Boolean,
        tampilTelp: Boolean,
        printerAddress: String,
        printerName: String
    ): Result<StoreSettings> = withContext(Dispatchers.IO) {
        runCatching {
            val isCloud = isCloudSyncEnabled()
            val (prevAddr, prevName, prevShowLogo) = sessionPrefs.printerConfigFlow.first()
            val (waNum, waBiz) = sessionPrefs.waConfigFlow.first()
            val existing = dao.getStoreSettingsOnce()?.toDomain(prevShowLogo, prevAddr, prevName)
                ?: StoreSettings(
                    tampilLogo = prevShowLogo,
                    printerAddress = prevAddr,
                    printerName = prevName,
                    waStoreNumber = waNum,
                    waPreferBusiness = waBiz
                )
            val updated = existing.copy(
                printerModul = printerModul,
                printerTipe = printerTipe,
                kertasUkuran = kertasUkuran,
                tampilLogo = tampilLogo,
                tampilAlamat = tampilAlamat,
                tampilTelp = tampilTelp,
                printerAddress = printerAddress,
                printerName = printerName
            )
            dao.upsertStoreSettings(StoreSettingsEntity.fromDomain(updated, pendingSync = isCloud))
            sessionPrefs.savePrinterDevice(printerAddress, printerName)
            sessionPrefs.saveShowLogo(tampilLogo)
            sessionPrefs.touchActivityAt()
            triggerAutomaticSyncIfCloudEnabled()
            updated
        }
    }

    suspend fun saveStoreLogoOnly(
        logoUrl: String,
        tampilLogo: Boolean = true
    ): Result<StoreSettings> = withContext(Dispatchers.IO) {
        runCatching {
            val isCloud = isCloudSyncEnabled()
            val (printerAddr, printerName, showLogo) = sessionPrefs.printerConfigFlow.first()
            val (waNum, waBiz) = sessionPrefs.waConfigFlow.first()
            val existing = dao.getStoreSettingsOnce()?.toDomain(showLogo, printerAddr, printerName)
                ?: StoreSettings(
                    tampilLogo = showLogo,
                    printerAddress = printerAddr,
                    printerName = printerName,
                    waStoreNumber = waNum,
                    waPreferBusiness = waBiz
                )
            val updated = existing.copy(
                logoUrl = logoUrl,
                tampilLogo = tampilLogo
            )
            sessionPrefs.saveStoreProfileBackup(
                updated.namaWarung,
                updated.alamat,
                updated.noTelepon,
                updated.catatanStruk,
                updated.logoUrl
            )
            sessionPrefs.saveShowLogo(tampilLogo)
            dao.upsertStoreSettings(StoreSettingsEntity.fromDomain(updated, pendingSync = isCloud))
            sessionPrefs.touchActivityAt()
            triggerAutomaticSyncIfCloudEnabled()
            updated
        }
    }

    suspend fun upsertProductDiscount(discount: ProductDiscount): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val isCloud = isCloudSyncEnabled()
            dao.upsertProductDiscount(ProductDiscountEntity.fromDomain(discount, pendingSync = isCloud))
            triggerAutomaticSyncIfCloudEnabled()
        }
    }

    suspend fun deleteProductDiscount(productId: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            dao.deleteProductDiscountByProductId(productId)
            if (isCloudSyncEnabled()) {
                sessionPrefs.addPendingDeletedDiscount(productId)
            }
            triggerAutomaticSyncIfCloudEnabled()
        }
    }

    suspend fun recordActivityLog(log: ActivityLog): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val isCloud = isCloudSyncEnabled()
            dao.upsertActivityLog(ActivityLogEntity.fromDomain(log, pendingSync = isCloud))
            triggerAutomaticSyncIfCloudEnabled()
        }
    }

    suspend fun saveShiftClosing(record: ShiftClosingRecord): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val isCloud = isCloudSyncEnabled()
            dao.upsertTutupKasir(TutupKasirEntity.fromDomain(record, pendingSync = isCloud))
            triggerAutomaticSyncIfCloudEnabled()
        }
    }

    // --- Loyalty, Promo Voucher, & Sales Return (Retur Penjualan) ---

    suspend fun saveLoyaltyConfig(config: LoyaltyConfig): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            sessionPrefs.saveLoyaltyConfig(config)
        }
    }

    suspend fun upsertPromoVoucher(voucher: PromoVoucher): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanCode = voucher.normalizedCode
            if (cleanCode.isBlank()) throw IllegalArgumentException("Kode voucher tidak boleh kosong.")
            val duplicate = dao.getPromoVoucherByCode(cleanCode)
            if (duplicate != null && duplicate.id != voucher.id) {
                throw IllegalStateException("Kode voucher '$cleanCode' sudah digunakan.")
            }
            val isCloud = isCloudSyncEnabled()
            val updated = voucher.copy(code = cleanCode, updatedAtMs = System.currentTimeMillis())
            dao.upsertPromoVoucher(PromoVoucherEntity.fromDomain(updated, pendingSync = isCloud))
            triggerAutomaticSyncIfCloudEnabled()
        }
    }

    suspend fun deletePromoVoucher(voucherId: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            dao.deletePromoVoucherById(voucherId)
            if (isCloudSyncEnabled()) {
                sessionPrefs.addPendingDeletedVoucher(voucherId)
            }
            triggerAutomaticSyncIfCloudEnabled()
        }
    }

    suspend fun adjustCustomerLoyalty(
        customerId: String,
        pointsDelta: Int,
        creditDelta: Long,
        tierOverride: String? = null
    ): Result<Customer> = withContext(Dispatchers.IO) {
        runCatching {
            val existing = dao.getCustomerById(customerId)
                ?: throw IllegalArgumentException("Pelanggan tidak ditemukan.")
            val isCloud = isCloudSyncEnabled()
            val updated = existing.copy(
                loyaltyPoints = (existing.loyaltyPoints + pointsDelta).coerceAtLeast(0),
                creditBalance = (existing.creditBalance + creditDelta).coerceAtLeast(0L),
                tierOverride = tierOverride ?: existing.tierOverride,
                updatedAtMs = System.currentTimeMillis(),
                pendingSync = isCloud
            )
            dao.upsertCustomer(updated)
            triggerAutomaticSyncIfCloudEnabled()
            updated.toDomain()
        }
    }

    suspend fun processSalesReturn(
        transactionId: String,
        returnedItems: List<ReturnedLineItem>,
        resolutionMode: ReturnResolutionMode,
        paymentMethod: String,
        exchangeItems: List<CartItem> = emptyList(),
        exchangeDifferenceSettlement: String = "Tunai",
        alasan: String,
        catatan: String,
        petugas: String
    ): Result<SalesReturnRecord> = withContext(Dispatchers.IO) {
        runCatching {
            val txEntity = dao.getTransactionById(transactionId)
                ?: throw IllegalArgumentException("Nota transaksi '$transactionId' tidak ditemukan.")
            val txDomain = txEntity.toDomain()
            val validReturned = returnedItems.filter { it.qty > 0 }
            if (validReturned.isEmpty()) {
                throw IllegalArgumentException("Pilih minimal 1 barang yang akan diretur.")
            }

            // Validate remaining returnable quantity per product against previous returns
            val priorReturns = dao.getSalesReturnsByTransactionId(transactionId)
                .flatMap { it.toDomain().parseReturnedItems() }
            val remainingMap = ReturnCalculator.computeRemainingReturnableByProduct(
                purchasedItems = txDomain.parseItems(),
                previousReturnedItems = priorReturns
            )
            validReturned.forEach { item ->
                val allowed = remainingMap[item.productId] ?: 0
                if (item.qty > allowed) {
                    throw IllegalStateException(
                        "Jumlah retur '${item.namaProduk}' (${item.qty}) melebihi sisa yang bisa diretur ($allowed)."
                    )
                }
            }

            if (resolutionMode == ReturnResolutionMode.EXCHANGE_GOODS && exchangeItems.none { it.qty > 0 }) {
                throw IllegalArgumentException("Pilih minimal 1 barang pengganti untuk mode Tukar Barang.")
            }

            val totalReturnValue = validReturned.sumOf { it.subtotal }.coerceAtLeast(0L)
            val validExchange = if (resolutionMode == ReturnResolutionMode.EXCHANGE_GOODS) {
                exchangeItems.filter { it.qty > 0 }
            } else {
                emptyList()
            }
            val totalExchangeValue = validExchange.sumOf { it.subtotal }.coerceAtLeast(0L)
            val netDifference = if (resolutionMode == ReturnResolutionMode.EXCHANGE_GOODS) {
                ReturnCalculator.computeExchangeNetDifference(totalReturnValue, totalExchangeValue)
            } else {
                0L
            }

            val custName = txDomain.parseCustomerName()
            val custPhone = txDomain.parseCustomerPhone()
            var targetCustomer = when {
                !txEntity.customerId.isNullOrBlank() -> dao.getCustomerById(txEntity.customerId)
                custPhone.isNotBlank() -> dao.getCustomerByPhone(custPhone)
                custName.isNotBlank() -> dao.getCustomerByName(custName)
                else -> null
            }

            val needsCustomerCredit = resolutionMode == ReturnResolutionMode.STORE_CREDIT ||
                (resolutionMode == ReturnResolutionMode.EXCHANGE_GOODS && netDifference < 0L && exchangeDifferenceSettlement.equals("Saldo", ignoreCase = true))

            if (needsCustomerCredit && targetCustomer == null && custName.isBlank() && custPhone.isBlank()) {
                throw IllegalStateException("Transaksi ini tidak memiliki data pelanggan. Pilih Refund Tunai/Non-Tunai atau Tukar Barang.")
            }

            val isCloud = isCloudSyncEnabled()
            val nowDate = Formatters.todayDate()
            val nowTime = Formatters.currentTime()
            val returnId = Formatters.generateId("RTR")
            val cleanReason = alasan.trim().ifBlank { "Retur Pelanggan" }
            val cleanNote = catatan.trim()
            val effectiveMethod = when (resolutionMode) {
                ReturnResolutionMode.REFUND_CASH -> if (paymentMethod == "Non-Tunai") "Non-Tunai" else "Tunai"
                ReturnResolutionMode.STORE_CREDIT -> "Saldo Pelanggan"
                ReturnResolutionMode.EXCHANGE_GOODS -> if (netDifference == 0L) "Tukar Setara" else exchangeDifferenceSettlement
            }

            // 1. Auto-restore warehouse stock for returned items marked restoreStock = true
            var restoredUnits = 0
            validReturned.forEach { retItem ->
                if (retItem.restoreStock) {
                    val prod = dao.getProductById(retItem.productId)
                    if (prod != null && prod.stok >= 0) {
                        val newStock = prod.stok + retItem.qty
                        dao.updateProductStock(
                            productId = prod.id,
                            newStock = newStock,
                            pendingSync = isCloud
                        )
                        dao.upsertStockMovement(
                            StockMovementEntity(
                                id = Formatters.generateId("MOV"),
                                productId = prod.id,
                                namaProduk = prod.namaProduk,
                                jenis = "RETUR",
                                qtyPerubahan = retItem.qty,
                                stokSebelum = prod.stok,
                                stokSesudah = newStock,
                                hargaSatuan = retItem.hargaSatuan,
                                supplierId = "",
                                supplierNama = custName,
                                noReferensi = returnId,
                                catatan = "Pemulihan stok retur ${txEntity.idTransaksi}: $cleanReason",
                                tanggal = nowDate,
                                waktu = nowTime,
                                petugas = petugas,
                                pendingSync = isCloud
                            )
                        )
                    }
                    restoredUnits += retItem.qty
                }
            }

            // 2. Deduct stock for exchange replacement items
            validExchange.forEach { exItem ->
                val prod = dao.getProductById(exItem.productId)
                if (prod != null && prod.stok >= 0) {
                    val newStock = (prod.stok - exItem.qty).coerceAtLeast(0)
                    dao.updateProductStock(
                        productId = prod.id,
                        newStock = newStock,
                        pendingSync = isCloud
                    )
                    dao.upsertStockMovement(
                        StockMovementEntity(
                            id = Formatters.generateId("MOV"),
                            productId = prod.id,
                            namaProduk = prod.namaProduk,
                            jenis = "TUKAR_KELUAR",
                            qtyPerubahan = -exItem.qty,
                            stokSebelum = prod.stok,
                            stokSesudah = newStock,
                            hargaSatuan = exItem.hargaJual,
                            supplierId = "",
                            supplierNama = custName,
                            noReferensi = returnId,
                            catatan = "Barang pengganti retur ${txEntity.idTransaksi}",
                            tanggal = nowDate,
                            waktu = nowTime,
                            petugas = petugas,
                            pendingSync = isCloud
                        )
                    )
                }
            }

            // 3. Apply financial settlement (CashFlow Keluar/Masuk or Customer Credit Balance)
            if (needsCustomerCredit) {
                val creditGain = if (resolutionMode == ReturnResolutionMode.STORE_CREDIT) totalReturnValue else (-netDifference)
                val nowMs = System.currentTimeMillis()
                val updatedCust = if (targetCustomer != null) {
                    targetCustomer.copy(
                        creditBalance = (targetCustomer.creditBalance + creditGain).coerceAtLeast(0L),
                        updatedAtMs = nowMs,
                        pendingSync = isCloud
                    )
                } else {
                    CustomerEntity(
                        id = Formatters.generateId("CST"),
                        nama = custName.ifBlank { custPhone },
                        noTelepon = custPhone,
                        creditBalance = creditGain.coerceAtLeast(0L),
                        updatedAtMs = nowMs,
                        pendingSync = isCloud
                    )
                }
                dao.upsertCustomer(updatedCust)
                targetCustomer = updatedCust
            }

            if (resolutionMode == ReturnResolutionMode.REFUND_CASH && totalReturnValue > 0L) {
                dao.upsertCashFlow(
                    CashFlowEntity(
                        idKas = Formatters.generateId("KAS"),
                        tanggal = nowDate,
                        waktu = nowTime,
                        jenisTransaksi = "Keluar",
                        metode = if (paymentMethod == "Non-Tunai") "Non-Tunai" else "Tunai",
                        nominal = totalReturnValue,
                        keterangan = "Refund Retur $returnId (${txEntity.idTransaksi}): $cleanReason",
                        inputOleh = petugas,
                        pendingSync = isCloud
                    )
                )
            } else if (resolutionMode == ReturnResolutionMode.EXCHANGE_GOODS && netDifference != 0L) {
                if (netDifference > 0L) {
                    dao.upsertCashFlow(
                        CashFlowEntity(
                            idKas = Formatters.generateId("KAS"),
                            tanggal = nowDate,
                            waktu = nowTime,
                            jenisTransaksi = "Masuk",
                            metode = if (exchangeDifferenceSettlement == "Non-Tunai") "Non-Tunai" else "Tunai",
                            nominal = netDifference,
                            keterangan = "Tambah Bayar Tukar Barang $returnId (${txEntity.idTransaksi})",
                            inputOleh = petugas,
                            pendingSync = isCloud
                        )
                    )
                } else if (!exchangeDifferenceSettlement.equals("Saldo", ignoreCase = true)) {
                    dao.upsertCashFlow(
                        CashFlowEntity(
                            idKas = Formatters.generateId("KAS"),
                            tanggal = nowDate,
                            waktu = nowTime,
                            jenisTransaksi = "Keluar",
                            metode = if (exchangeDifferenceSettlement == "Non-Tunai") "Non-Tunai" else "Tunai",
                            nominal = -netDifference,
                            keterangan = "Selisih Refund Tukar Barang $returnId (${txEntity.idTransaksi})",
                            inputOleh = petugas,
                            pendingSync = isCloud
                        )
                    )
                }
            }

            // 4. Persist SalesReturnEntity
            val nowMs = System.currentTimeMillis()
            val domainRecord = SalesReturnRecord(
                id = returnId,
                transactionId = txEntity.idTransaksi,
                customerId = targetCustomer?.id ?: txEntity.customerId,
                customerName = targetCustomer?.nama ?: custName,
                customerPhone = targetCustomer?.noTelepon ?: custPhone,
                tanggal = nowDate,
                waktu = nowTime,
                kasir = petugas,
                resolutionMode = resolutionMode.name,
                paymentMethod = effectiveMethod,
                alasan = cleanReason,
                catatan = cleanNote,
                returnedItemsJson = ReturnJsonCodec.encodeReturnedItems(validReturned),
                exchangeItemsJson = ReturnJsonCodec.encodeExchangeItems(validExchange),
                totalReturnValue = totalReturnValue,
                totalExchangeValue = totalExchangeValue,
                netAdjustmentAmount = netDifference,
                stockRestoredCount = restoredUnits,
                createdAtMs = nowMs,
                updatedAtMs = nowMs
            )
            dao.upsertSalesReturn(SalesReturnEntity.fromDomain(domainRecord, pendingSync = isCloud))
            triggerAutomaticSyncIfCloudEnabled()
            domainRecord
        }
    }

    // --- Report Batch Import Helpers (Offline-First Room + Sync Queue) ---

    suspend fun importTransactionsBatch(records: List<TransactionRecord>): Result<Int> =
        withContext(Dispatchers.IO) {
            runCatching {
                if (records.isEmpty()) return@runCatching 0
                val isCloud = isCloudSyncEnabled()
                val existingTxIds = dao.getTransactionsOnce().mapTo(HashSet()) { it.idTransaksi }
                var savedCount = 0
                records.forEach { trx ->
                    val isNew = trx.idTransaksi !in existingTxIds
                    val customerName = trx.parseCustomerName()
                    val customerPhone = trx.parseCustomerPhone()
                    val resolvedCustomer = if (isNew && (customerName.isNotBlank() || customerPhone.isNotBlank())) {
                        resolveOrUpsertCustomerFromTransaction(
                            existingCustomerId = trx.customerId,
                            customerName = customerName,
                            customerPhone = customerPhone,
                            totalHarga = trx.totalHarga,
                            status = trx.status,
                            pendingSync = isCloud,
                            saveNewCustomer = true
                        )
                    } else null
                    val finalTrx = trx.copy(customerId = resolvedCustomer?.id ?: trx.customerId)
                    val txEntity = TransactionEntity.fromDomain(finalTrx, pendingSync = isCloud)
                    val items = finalTrx.parseItems().map {
                        TransactionItemEntity.fromCartItem(finalTrx.idTransaksi, it)
                    }
                    dao.saveTransactionWithItems(txEntity, items)
                    existingTxIds.add(finalTrx.idTransaksi)
                    savedCount++
                }
                triggerAutomaticSyncIfCloudEnabled()
                savedCount
            }
        }

    suspend fun importProductsAndWarehouseBatch(
        incoming: List<Product>,
        petugas: String = "Owner"
    ): Result<Pair<Int, Int>> = withContext(Dispatchers.IO) {
        runCatching {
            if (incoming.isEmpty()) return@runCatching 0 to 0
            val isCloud = isCloudSyncEnabled()
            val existing = dao.getProductsOnce().map { it.toDomain() }
            val byBarcode = existing.filter { it.kodeBarcode.isNotBlank() }
                .associateBy { it.kodeBarcode.trim().lowercase() }
            val byName = existing.associateBy { it.namaProduk.trim().lowercase() }
            val today = Formatters.todayDate()
            val time = Formatters.currentTime()

            val toUpsert = mutableListOf<ProductEntity>()
            val movements = mutableListOf<StockMovementEntity>()
            var updated = 0
            var inserted = 0

            incoming.forEach { raw ->
                val match = byBarcode[raw.kodeBarcode.trim().lowercase()]
                    ?: byName[raw.namaProduk.trim().lowercase()]
                if (match != null) {
                    val merged = match.copy(
                        kodeBarcode = raw.kodeBarcode.ifBlank { match.kodeBarcode },
                        namaProduk = raw.namaProduk.ifBlank { match.namaProduk },
                        kategori = raw.kategori.ifBlank { match.kategori },
                        hargaBeli = if (raw.hargaBeli > 0L) raw.hargaBeli else match.hargaBeli,
                        hargaJual = if (raw.hargaJual > 0L) raw.hargaJual else match.hargaJual,
                        stok = raw.stok,
                        satuan = raw.satuan.ifBlank { match.satuan },
                        expiredDate = raw.expiredDate.ifBlank { match.expiredDate }
                    )
                    toUpsert.add(ProductEntity.fromDomain(merged, pendingSync = isCloud))
                    if (merged.stok != match.stok && merged.stok >= 0 && match.stok >= 0) {
                        val delta = merged.stok - match.stok
                        movements.add(
                            StockMovementEntity(
                                id = Formatters.generateId("MOV"),
                                productId = merged.id,
                                namaProduk = merged.namaProduk,
                                jenis = if (delta > 0) "MASUK" else "KOREKSI",
                                qtyPerubahan = delta,
                                stokSebelum = match.stok,
                                stokSesudah = merged.stok,
                                hargaSatuan = merged.hargaBeli,
                                supplierId = "",
                                supplierNama = "",
                                noReferensi = "IMPORT-GDG",
                                catatan = "Impor Excel Gudang",
                                tanggal = today,
                                waktu = time,
                                petugas = petugas,
                                pendingSync = isCloud
                            )
                        )
                    }
                    updated++
                } else {
                    toUpsert.add(ProductEntity.fromDomain(raw, pendingSync = isCloud))
                    inserted++
                }
            }
            if (toUpsert.isNotEmpty()) dao.insertProducts(toUpsert)
            if (movements.isNotEmpty()) dao.insertStockMovements(movements)
            triggerAutomaticSyncIfCloudEnabled()
            updated to inserted
        }
    }

    suspend fun importStockMovementsBatch(movements: List<StockMovement>): Result<Int> =
        withContext(Dispatchers.IO) {
            runCatching {
                if (movements.isEmpty()) return@runCatching 0
                val isCloud = isCloudSyncEnabled()
                dao.insertStockMovements(movements.map { StockMovementEntity.fromDomain(it, pendingSync = isCloud) })
                triggerAutomaticSyncIfCloudEnabled()
                movements.size
            }
        }

    suspend fun importProductExpiryBatch(updates: List<Product>): Result<Int> =
        withContext(Dispatchers.IO) {
            runCatching {
                if (updates.isEmpty()) return@runCatching 0
                val isCloud = isCloudSyncEnabled()
                dao.insertProducts(updates.map { ProductEntity.fromDomain(it, pendingSync = isCloud) })
                triggerAutomaticSyncIfCloudEnabled()
                updates.size
            }
        }

    suspend fun importCashFlowsBatch(cashFlows: List<CashFlowRecord>): Result<Int> =
        withContext(Dispatchers.IO) {
            runCatching {
                if (cashFlows.isEmpty()) return@runCatching 0
                val isCloud = isCloudSyncEnabled()
                dao.insertCashFlows(cashFlows.map { CashFlowEntity.fromDomain(it, pendingSync = isCloud) })
                triggerAutomaticSyncIfCloudEnabled()
                cashFlows.size
            }
        }

    suspend fun importShiftClosingsBatch(records: List<ShiftClosingRecord>): Result<Int> =
        withContext(Dispatchers.IO) {
            runCatching {
                if (records.isEmpty()) return@runCatching 0
                val isCloud = isCloudSyncEnabled()
                dao.insertTutupKasirList(records.map { TutupKasirEntity.fromDomain(it, pendingSync = isCloud) })
                triggerAutomaticSyncIfCloudEnabled()
                records.size
            }
        }

    suspend fun importFinancialTotalBatch(bundle: FinancialTotalImportBundle): Result<Pair<Int, Int>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val txCount = if (bundle.transactions.isNotEmpty()) {
                    importTransactionsBatch(bundle.transactions).getOrThrow()
                } else 0
                val kasCount = if (bundle.cashFlows.isNotEmpty()) {
                    val isCloud = isCloudSyncEnabled()
                    dao.insertCashFlows(bundle.cashFlows.map { CashFlowEntity.fromDomain(it, pendingSync = isCloud) })
                    bundle.cashFlows.size
                } else 0
                if (kasCount > 0 && txCount == 0) {
                    triggerAutomaticSyncIfCloudEnabled()
                }
                txCount to kasCount
            }
        }

    suspend fun verifySavedServerReachable(): Boolean = withContext(Dispatchers.IO) {
        val url = PrivateApiClient.normalizeBaseUrl(sessionPrefs.getApiBaseUrl())
        val authToken = sessionPrefs.getAuthToken()
        val clientKey = resolveConfiguredClientKey()
        if (url.isBlank()) return@withContext false
        if (!networkMonitor.isCurrentlyOnline()) return@withContext false
        runCatching {
            PrivateApiClient.testConnection(url, authToken, clientKey)
            true
        }.getOrDefault(false)
    }

    suspend fun resetSaldo(): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            dao.clearTransactions()
            dao.clearCashFlows()
            if (isCloudSyncEnabled()) {
                sessionPrefs.clearPendingDeletedTransactions()
                sessionPrefs.clearPendingDeletedCashFlows()
                sessionPrefs.setPendingResetSaldo(true)
                SyncCoordinator.triggerBackgroundSync(context)
            }
        }
    }

    suspend fun ensureActiveDatabaseSessionForAuth(
        defaultLabel: String = "Kasir KU",
        seedDefaultOwnerIfEmpty: Boolean = true
    ) = withContext(Dispatchers.IO) {
        val current = sessionPrefs.sessionFlow.first()
        if (current.databaseId.isBlank()) {
            sessionPrefs.saveDatabaseConnection(
                connectionLabel = defaultLabel.ifBlank { "Kasir KU" },
                apiBaseUrl = "",
                storageBucket = "",
                databaseId = LOCAL_LIMITED_DB_ID
            )
        }
        if (seedDefaultOwnerIfEmpty) {
            ensureLocalOwnerUserIfEmpty("admin@kasirku.app")
        }
    }

    suspend fun checkAndEnforceInactivityPurge(
        nowMs: Long = System.currentTimeMillis()
    ): Boolean = withContext(Dispatchers.IO) {
        val lastPrefMs = sessionPrefs.getLastActivityAtMs()
        val txMaxMs = dao.getTransactionsOnce().maxOfOrNull { tx ->
            maxOf(tx.updatedAtMs, InactivityPurgePolicy.parseDateEndOfDayMs(tx.tanggal))
        } ?: 0L
        val cfMaxMs = dao.getCashFlowsOnce().maxOfOrNull { cf ->
            InactivityPurgePolicy.parseDateEndOfDayMs(cf.tanggal)
        } ?: 0L
        val logMaxMs = dao.getActivityLogsOnce().maxOfOrNull { it.createdAtMs } ?: 0L
        val custMaxMs = dao.getCustomersOnce().maxOfOrNull { it.updatedAtMs } ?: 0L
        val latestActivityMs = maxOf(lastPrefMs, txMaxMs, cfMaxMs, logMaxMs, custMaxMs)

        if (latestActivityMs <= 0L) {
            if (dao.getUsersOnce().isNotEmpty() || sessionPrefs.sessionFlow.first().loggedInUserId.isNotBlank()) {
                sessionPrefs.touchActivityAt(nowMs)
            }
            return@withContext false
        }

        if (InactivityPurgePolicy.shouldPurge(latestActivityMs, nowMs)) {
            purgeAllAccountDataLocally()
            return@withContext true
        }
        false
    }

    suspend fun purgeAllAccountDataLocally() = withContext(Dispatchers.IO) {
        SyncCoordinator.cancelAllCloudWork(context)
        clearAllLocalTables()
        dao.clearStoreSettings()
        clearAllPendingDeletionFlags()
        cachedBindingHeaders = Triple("", "", "")
        sessionPrefs.purgeAllAccountData()
    }

    suspend fun resolveStartupDestination(): StartupDestination = withContext(Dispatchers.IO) {
        if (checkAndEnforceInactivityPurge()) {
            return@withContext StartupDestination.LOGIN
        }
        val session = sessionPrefs.sessionFlow.first()
        val userId = session.loggedInUserId
        if (userId.isBlank()) {
            return@withContext StartupDestination.LOGIN
        }
        if (cachedBindingHeaders.first.isBlank() && cachedBindingHeaders.second.isBlank()) {
            cachedBindingHeaders = sessionPrefs.getDeviceBindingHeaders()
        }
        var users = dao.getUsersOnce()
        if (users.isEmpty()) {
            ensureLocalOwnerUserIfEmpty("admin@kasirku.app")
            users = dao.getUsersOnce()
        }
        val matched = users.firstOrNull { it.id == userId }
        if (matched != null) {
            if (!matched.statusAkun.equals("ACTIVE", ignoreCase = true)) {
                sessionPrefs.setLoggedInUserId("", "")
                return@withContext StartupDestination.LOGIN
            }
            sessionPrefs.touchActivityAt()
            return@withContext if (matched.role.equals("Admin", ignoreCase = true) || matched.role.equals("Owner", ignoreCase = true)) {
                StartupDestination.OWNER_MAIN
            } else {
                StartupDestination.KASIR_MAIN
            }
        }
        StartupDestination.LOGIN
    }

    suspend fun startLocalLimitedDatabase(): Result<StartupDestination> = withContext(Dispatchers.IO) {
        runCatching {
            val selectedRole = sessionPrefs.getSelectedUserRole()
            sessionPrefs.saveDatabaseConnection(
                connectionLabel = "Kasir KU",
                apiBaseUrl = "",
                storageBucket = "",
                databaseId = LOCAL_LIMITED_DB_ID
            )
            ensureLocalOwnerUserIfEmpty("kasirku@app.local")
            if (selectedRole.equals("KARYAWAN", ignoreCase = true)) {
                var users = dao.getUsersOnce()
                var kasirUser = users.firstOrNull { !it.role.equals("Owner", ignoreCase = true) }
                if (kasirUser == null) {
                    val localKasir = UserEntity(
                        id = "USR-KASIR-LOCAL",
                        nama = "Karyawan",
                        username = "kasir",
                        password = "kasir123",
                        role = "Kasir",
                        email = "kasir@kasirku.app",
                        fotoUrl = "",
                        noTelepon = "",
                        pendingSync = false
                    )
                    dao.insertUsers(listOf(localKasir))
                    kasirUser = localKasir
                }
                sessionPrefs.setLoggedInUserId(kasirUser.id, kasirUser.role)
                StartupDestination.KASIR_MAIN
            } else {
                val ownerUser = dao.getUsersOnce().firstOrNull {
                    it.id == "USR-OWNER" || it.role.equals("Owner", ignoreCase = true)
                }
                if (ownerUser != null) {
                    sessionPrefs.setLoggedInUserId(ownerUser.id, ownerUser.role)
                    if (ownerUser.role.equals("Owner", ignoreCase = true)) {
                        StartupDestination.OWNER_MAIN
                    } else {
                        StartupDestination.KASIR_MAIN
                    }
                } else {
                    StartupDestination.LOGIN
                }
            }
        }
    }

    suspend fun disconnectDatabase(): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            SyncCoordinator.cancelAllCloudWork(context)
            dao.getUsersOnce().firstOrNull {
                it.id == "USR-OWNER" || it.role.equals("Owner", ignoreCase = true)
            }?.let { owner ->
                sessionPrefs.saveOwnerProfileBackup(owner.nama, owner.fotoUrl)
            }
            dao.getStoreSettingsOnce()?.let { st ->
                sessionPrefs.saveStoreProfileBackup(
                    st.namaWarung,
                    st.alamat,
                    st.noTelepon,
                    st.catatanStruk,
                    st.logoUrl
                )
            }
            clearAllLocalTables()
            clearAllPendingDeletionFlags()
            cachedBindingHeaders = Triple("", "", "")
            sessionPrefs.disconnectDatabase()
        }
    }

    private suspend fun clearAllPendingDeletionFlags() {
        sessionPrefs.clearPendingDeletedProducts()
        sessionPrefs.clearPendingDeletedUsers()
        sessionPrefs.clearPendingDeletedTransactions()
        sessionPrefs.clearPendingDeletedCustomers()
        sessionPrefs.clearPendingDeletedCashFlows()
        sessionPrefs.clearPendingDeletedSuppliers()
        sessionPrefs.clearPendingDeletedDiscounts()
        sessionPrefs.clearPendingDeletedVouchers()
        sessionPrefs.clearPendingDeletedReturns()
        sessionPrefs.setPendingResetSaldo(false)
    }

    private suspend fun clearAllLocalTables() {
        dao.clearDeviceAuditLogs()
        dao.clearDeviceTransferRequests()
        dao.clearCashierDevices()
        dao.clearSalesReturns()
        dao.clearPromoVouchers()
        dao.clearTransactions()
        dao.clearCashFlows()
        dao.clearTutupKasir()
        dao.clearStockMovements()
        dao.clearStockOpnames()
        dao.clearSuppliers()
        dao.clearProductDiscounts()
        dao.clearActivityLogs()
        dao.clearProducts()
        dao.clearCustomers()
        dao.clearUsers()
    }
}
