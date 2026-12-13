package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.DashboardQuickMenu
import com.example.domain.model.LoyaltyConfig
import com.example.domain.model.ScannerMode
import com.example.domain.model.ScannerSettings
import com.example.domain.model.ServerKeepAliveStatus
import com.example.domain.model.SessionState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.kasirDataStore: DataStore<Preferences> by preferencesDataStore(name = "kasir_ku_prefs")

class SessionPreferences(private val context: Context) {

    private object Keys {
        val IS_CONNECTED = booleanPreferencesKey("is_database_connected")
        val CONNECTION_LABEL = stringPreferencesKey("connection_label")
        val ACTIVE_API_BASE_URL = stringPreferencesKey("active_api_base_url")
        val STORAGE_BUCKET = stringPreferencesKey("storage_bucket")
        val DATABASE_ID = stringPreferencesKey("database_id")
        val LOGGED_IN_USER_ID = stringPreferencesKey("logged_in_user_id")
        val LOGGED_IN_USER_ROLE = stringPreferencesKey("logged_in_user_role")
        val IS_DEMO_MODE = booleanPreferencesKey("is_demo_mode")
        val PRINTER_ADDRESS = stringPreferencesKey("printer_address")
        val PRINTER_NAME = stringPreferencesKey("printer_name")
        val TAMPIL_LOGO = booleanPreferencesKey("tampil_logo")
        val WA_STORE_NUMBER = stringPreferencesKey("wa_store_number")
        val WA_PREFER_BUSINESS = booleanPreferencesKey("wa_prefer_business")
        val PENDING_DELETED_PRODUCTS = stringSetPreferencesKey("pending_deleted_products")
        val PENDING_DELETED_USERS = stringSetPreferencesKey("pending_deleted_users")
        val PENDING_DELETED_TRANSACTIONS = stringSetPreferencesKey("pending_deleted_transactions")
        val PENDING_DELETED_CUSTOMERS = stringSetPreferencesKey("pending_deleted_customers")
        val PENDING_DELETED_CASH_FLOWS = stringSetPreferencesKey("pending_deleted_cash_flows")
        val PENDING_RESET_SALDO = booleanPreferencesKey("pending_reset_saldo")
        val CONSECUTIVE_SYNC_FAILURES = intPreferencesKey("consecutive_sync_failures")
        val LAST_SYNC_WARNING_NOTIFIED_MS = longPreferencesKey("last_sync_warning_notified_ms")
        val API_BASE_URL = stringPreferencesKey("api_base_url")
        val API_AUTH_TOKEN = stringPreferencesKey("api_auth_token")
        val API_CLIENT_KEY = stringPreferencesKey("api_client_key")
        val PENDING_DELETED_SUPPLIERS = stringSetPreferencesKey("pending_deleted_suppliers")
        val WEB_APP_URL = stringPreferencesKey("web_app_url")
        val LAST_DELTA_SYNC_DB_ID = stringPreferencesKey("last_delta_sync_db_id")
        val LAST_DELTA_SYNC_MS = longPreferencesKey("last_delta_sync_ms")
        val LAST_FULL_RECONCILE_MS = longPreferencesKey("last_full_reconcile_ms")
        val PENDING_DELETED_DISCOUNTS = stringSetPreferencesKey("pending_deleted_discounts")
        val QUICK_ACCESS_MENU_IDS = stringPreferencesKey("quick_access_menu_ids")
        val SAVED_OWNER_NAME = stringPreferencesKey("saved_owner_name")
        val SAVED_OWNER_PHOTO = stringPreferencesKey("saved_owner_photo")
        val SAVED_STORE_NAME = stringPreferencesKey("saved_store_name")
        val SAVED_STORE_ADDRESS = stringPreferencesKey("saved_store_address")
        val SAVED_STORE_PHONE = stringPreferencesKey("saved_store_phone")
        val SAVED_STORE_NOTE = stringPreferencesKey("saved_store_note")
        val SAVED_STORE_LOGO_URL = stringPreferencesKey("saved_store_logo_url")
        val PROFILE_SETUP_COMPLETED = booleanPreferencesKey("profile_setup_completed")
        val LAST_KEEPALIVE_PING_MS = longPreferencesKey("last_keepalive_ping_ms")
        val LAST_KEEPALIVE_SUCCESS = booleanPreferencesKey("last_keepalive_success")
        val LAST_KEEPALIVE_MESSAGE = stringPreferencesKey("last_keepalive_message")
        val SCANNER_MODE = stringPreferencesKey("scanner_mode")
        val SCANNER_BEEP = booleanPreferencesKey("scanner_beep")
        val SCANNER_VIBRATE = booleanPreferencesKey("scanner_vibrate")
        val SCANNER_CONTINUOUS = booleanPreferencesKey("scanner_continuous")
        val SCANNER_AUTO_HID = booleanPreferencesKey("scanner_auto_hid")
        val PENDING_DELETED_VOUCHERS = stringSetPreferencesKey("pending_deleted_vouchers")
        val PENDING_DELETED_RETURNS = stringSetPreferencesKey("pending_deleted_returns")
        val LOYALTY_ENABLED = booleanPreferencesKey("loyalty_enabled")
        val LOYALTY_EARN_STEP_RP = longPreferencesKey("loyalty_earn_step_rp")
        val LOYALTY_POINTS_PER_STEP = intPreferencesKey("loyalty_points_per_step")
        val LOYALTY_REDEEM_VALUE_RP = longPreferencesKey("loyalty_redeem_value_rp")
        val LOYALTY_SILVER_MIN = longPreferencesKey("loyalty_silver_min")
        val LOYALTY_GOLD_MIN = longPreferencesKey("loyalty_gold_min")
        val LOYALTY_PLATINUM_MIN = longPreferencesKey("loyalty_platinum_min")
        val LOYALTY_SILVER_MULT = doublePreferencesKey("loyalty_silver_mult")
        val LOYALTY_GOLD_MULT = doublePreferencesKey("loyalty_gold_mult")
        val LOYALTY_PLATINUM_MULT = doublePreferencesKey("loyalty_platinum_mult")
        val LOYALTY_SILVER_DISC = intPreferencesKey("loyalty_silver_disc")
        val LOYALTY_GOLD_DISC = intPreferencesKey("loyalty_gold_disc")
        val LOYALTY_PLATINUM_DISC = intPreferencesKey("loyalty_platinum_disc")
        val LOCAL_DAILY_TRX_DATE = stringPreferencesKey("local_daily_trx_date")
        val LOCAL_DAILY_TRX_COUNT = intPreferencesKey("local_daily_trx_count")
        val COIN_WA_PHONE = stringPreferencesKey("coin_wa_phone")
        val COIN_STATUS_CACHE_JSON = stringPreferencesKey("coin_status_cache_json")
        val COIN_PACKAGES_SYNC_MS = longPreferencesKey("coin_packages_sync_ms")
        val COIN_PACKAGES_CACHE_JSON = stringPreferencesKey("coin_packages_cache_json")
        val PENDING_COIN_EVENTS_JSON = stringPreferencesKey("pending_coin_events_json")
        val LAST_KNOWN_COIN_PHONE = stringPreferencesKey("last_known_coin_phone")
        val LAST_KNOWN_COIN_TOTAL = intPreferencesKey("last_known_coin_total")
        val LAST_KNOWN_COIN_UNLIMITED = booleanPreferencesKey("last_known_coin_unlimited")
        val LAST_CELEBRATED_COIN_ORDER = stringPreferencesKey("last_celebrated_coin_order")
        val CLOUD_REGISTERED_PHONES = stringSetPreferencesKey("cloud_registered_phones")
        val SELECTED_USER_ROLE = stringPreferencesKey("selected_user_role")
        val TRANSACTION_RETENTION_DAYS = intPreferencesKey("transaction_retention_days")
        val OFFLINE_COIN_FAILURES_JSON = stringPreferencesKey("offline_coin_failures_json")
        val COIN_USER_EMAIL = stringPreferencesKey("coin_user_email")
        val LAST_ACTIVITY_AT_MS = longPreferencesKey("last_activity_at_ms")
        val DEVICE_BOUND_EMAIL = stringPreferencesKey("device_bound_email")
        val DEVICE_BOUND_PHONE = stringPreferencesKey("device_bound_phone")
        val DEVICE_BOUND_LABEL = stringPreferencesKey("device_bound_label")
        val DEVICE_BIND_STATUS = stringPreferencesKey("device_bind_status")
        val DEVICE_BOUND_AT_MS = longPreferencesKey("device_bound_at_ms")
        val PENDING_PHONE_OTP_EMAIL = stringPreferencesKey("pending_phone_otp_email")
        val PENDING_PHONE_OTP_TARGET = stringPreferencesKey("pending_phone_otp_target")
        val PENDING_PHONE_OTP_CODE = stringPreferencesKey("pending_phone_otp_code")
        val PENDING_PHONE_OTP_EXP_MS = longPreferencesKey("pending_phone_otp_exp_ms")
    }

    companion object {
        const val DEFAULT_API_BASE_URL = "https://mahika.mitraweb.it/kasirku"
        const val DEFAULT_WEB_APP_URL = "https://mahika.mitraweb.it/kasirku"
        const val DEFAULT_RETENTION_DAYS = 90

        fun isValidPublicWebUrl(url: String): Boolean {
            val trimmed = url.trim().lowercase()
            if (!trimmed.startsWith("https://")) return false
            if ("ais-pre-" in trimmed || "ais-dev-" in trimmed || "googleusercontent.com" in trimmed) return false
            val host = runCatching { java.net.URI(trimmed).host.orEmpty().lowercase() }.getOrDefault("")
            return host.contains(".") && host != "localhost" && host != "127.0.0.1"
        }
    }

    val sessionFlow: Flow<SessionState> = context.kasirDataStore.data.map { prefs ->
        val rawDbId = prefs[Keys.DATABASE_ID] ?: ""
        val legacyDemo = (prefs[Keys.IS_DEMO_MODE] ?: false) || rawDbId == "DEMO_MODE_DB"
        val validDb = rawDbId.isNotBlank() && rawDbId != "LOCAL_OFFLINE_DB" && !legacyDemo
        val isLocalLimited = validDb && rawDbId == "LOCAL_LIMITED_DB"
        SessionState(
            isDatabaseConnected = (prefs[Keys.IS_CONNECTED] ?: false) && validDb,
            connectionLabel = if (validDb) (prefs[Keys.CONNECTION_LABEL] ?: "") else "",
            apiBaseUrl = if (validDb) (prefs[Keys.ACTIVE_API_BASE_URL] ?: "") else "",
            storageBucket = if (validDb) (prefs[Keys.STORAGE_BUCKET] ?: "") else "",
            databaseId = if (validDb) rawDbId else "",
            loggedInUserId = if (validDb) (prefs[Keys.LOGGED_IN_USER_ID] ?: "") else "",
            loggedInUserRole = if (validDb) (prefs[Keys.LOGGED_IN_USER_ROLE] ?: "") else "",
            isLocalLimitedMode = isLocalLimited
        )
    }.distinctUntilChanged()

    val localDailyTransactionCountFlow: Flow<Int> = context.kasirDataStore.data.map { prefs ->
        val today = com.example.util.Formatters.todayDate()
        if ((prefs[Keys.LOCAL_DAILY_TRX_DATE] ?: "") == today) {
            (prefs[Keys.LOCAL_DAILY_TRX_COUNT] ?: 0).coerceAtLeast(0)
        } else {
            0
        }
    }.distinctUntilChanged()

    val printerConfigFlow: Flow<Triple<String, String, Boolean>> = context.kasirDataStore.data.map { prefs ->
        Triple(
            prefs[Keys.PRINTER_ADDRESS] ?: "",
            prefs[Keys.PRINTER_NAME] ?: "",
            prefs[Keys.TAMPIL_LOGO] ?: true
        )
    }.distinctUntilChanged()

    val waConfigFlow: Flow<Pair<String, Boolean>> = context.kasirDataStore.data.map { prefs ->
        Pair(
            prefs[Keys.WA_STORE_NUMBER] ?: "",
            prefs[Keys.WA_PREFER_BUSINESS] ?: false
        )
    }.distinctUntilChanged()

    val apiBaseUrlFlow: Flow<String> = context.kasirDataStore.data.map { prefs ->
        val saved = (prefs[Keys.API_BASE_URL] ?: "").trim().trimEnd('/')
        saved.ifBlank { com.example.data.remote.PrivateApiClient.resolveDefaultBaseUrl() }
    }.distinctUntilChanged()

    val apiAuthTokenFlow: Flow<String> = context.kasirDataStore.data.map { prefs ->
        prefs[Keys.API_AUTH_TOKEN] ?: ""
    }.distinctUntilChanged()

    val apiClientKeyFlow: Flow<String> = context.kasirDataStore.data.map { prefs ->
        com.example.data.remote.PrivateApiClient.sanitizeClientKey(prefs[Keys.API_CLIENT_KEY])
    }.distinctUntilChanged()

    val consecutiveSyncFailuresFlow: Flow<Int> = context.kasirDataStore.data.map { prefs ->
        prefs[Keys.CONSECUTIVE_SYNC_FAILURES] ?: 0
    }.distinctUntilChanged()

    val webAppUrlFlow: Flow<String> = context.kasirDataStore.data.map { prefs ->
        val raw = (prefs[Keys.WEB_APP_URL] ?: "").trim()
        if (isValidPublicWebUrl(raw)) raw else DEFAULT_WEB_APP_URL
    }.distinctUntilChanged()

    val transactionRetentionDaysFlow: Flow<Int> = context.kasirDataStore.data.map { prefs ->
        (prefs[Keys.TRANSACTION_RETENTION_DAYS] ?: DEFAULT_RETENTION_DAYS).coerceIn(90, 180)
    }.distinctUntilChanged()

    val offlineCoinFailuresFlow: Flow<List<com.example.domain.model.OfflineCoinFailureRecord>> =
        context.kasirDataStore.data.map { prefs ->
            com.example.domain.model.CoinCacheCodec.decodeOfflineCoinFailures(
                prefs[Keys.OFFLINE_COIN_FAILURES_JSON] ?: ""
            )
        }.distinctUntilChanged()

    val quickAccessMenusFlow: Flow<List<String>> = context.kasirDataStore.data.map { prefs ->
        val raw = prefs[Keys.QUICK_ACCESS_MENU_IDS].orEmpty()
        if (raw.isBlank()) {
            DashboardQuickMenu.DEFAULT_IDS
        } else {
            DashboardQuickMenu.normalizeIds(raw.split(","))
        }
    }.distinctUntilChanged()

    val profileSetupCompletedFlow: Flow<Boolean> = context.kasirDataStore.data.map { prefs ->
        prefs[Keys.PROFILE_SETUP_COMPLETED] ?: false
    }.distinctUntilChanged()

    val savedOwnerProfileFlow: Flow<Pair<String, String>> = context.kasirDataStore.data.map { prefs ->
        com.example.domain.model.sanitizeDefaultOwnerName(prefs[Keys.SAVED_OWNER_NAME] ?: "") to
            (prefs[Keys.SAVED_OWNER_PHOTO] ?: "")
    }.distinctUntilChanged()

    val savedStoreProfileBackupFlow: Flow<StoreProfileBackup> = context.kasirDataStore.data.map { prefs ->
        StoreProfileBackup(
            namaWarung = prefs[Keys.SAVED_STORE_NAME] ?: "",
            alamat = prefs[Keys.SAVED_STORE_ADDRESS] ?: "",
            noTelepon = prefs[Keys.SAVED_STORE_PHONE] ?: "",
            catatanStruk = prefs[Keys.SAVED_STORE_NOTE] ?: "",
            logoUrl = prefs[Keys.SAVED_STORE_LOGO_URL] ?: ""
        )
    }.distinctUntilChanged()

    val keepAliveStatusFlow: Flow<ServerKeepAliveStatus> = context.kasirDataStore.data.map { prefs ->
        ServerKeepAliveStatus(
            lastPingMs = prefs[Keys.LAST_KEEPALIVE_PING_MS] ?: 0L,
            lastSuccess = prefs[Keys.LAST_KEEPALIVE_SUCCESS],
            lastMessage = prefs[Keys.LAST_KEEPALIVE_MESSAGE] ?: ""
        )
    }.distinctUntilChanged()

    val scannerSettingsFlow: Flow<ScannerSettings> = context.kasirDataStore.data.map { prefs ->
        val rawMode = prefs[Keys.SCANNER_MODE].orEmpty()
        val parsedMode = ScannerMode.entries.firstOrNull { it.name == rawMode } ?: ScannerMode.ALL
        ScannerSettings(
            mode = parsedMode,
            beepSound = prefs[Keys.SCANNER_BEEP] ?: true,
            vibrateFeedback = prefs[Keys.SCANNER_VIBRATE] ?: true,
            continuousScan = prefs[Keys.SCANNER_CONTINUOUS] ?: false,
            autoSubmitHid = prefs[Keys.SCANNER_AUTO_HID] ?: true
        )
    }.distinctUntilChanged()

    val loyaltyConfigFlow: Flow<LoyaltyConfig> = context.kasirDataStore.data.map { prefs ->
        LoyaltyConfig(
            enabled = prefs[Keys.LOYALTY_ENABLED] ?: false,
            earnStepRp = (prefs[Keys.LOYALTY_EARN_STEP_RP] ?: 10_000L).coerceAtLeast(100L),
            pointsPerStep = (prefs[Keys.LOYALTY_POINTS_PER_STEP] ?: 1).coerceAtLeast(1),
            redeemValuePerPointRp = (prefs[Keys.LOYALTY_REDEEM_VALUE_RP] ?: 100L).coerceAtLeast(1L),
            silverMinSpendRp = (prefs[Keys.LOYALTY_SILVER_MIN] ?: 500_000L).coerceAtLeast(1L),
            goldMinSpendRp = (prefs[Keys.LOYALTY_GOLD_MIN] ?: 2_000_000L).coerceAtLeast(1L),
            platinumMinSpendRp = (prefs[Keys.LOYALTY_PLATINUM_MIN] ?: 5_000_000L).coerceAtLeast(1L),
            silverMultiplier = (prefs[Keys.LOYALTY_SILVER_MULT] ?: 1.25).coerceAtLeast(1.0),
            goldMultiplier = (prefs[Keys.LOYALTY_GOLD_MULT] ?: 1.5).coerceAtLeast(1.0),
            platinumMultiplier = (prefs[Keys.LOYALTY_PLATINUM_MULT] ?: 2.0).coerceAtLeast(1.0),
            silverDiscountPercent = (prefs[Keys.LOYALTY_SILVER_DISC] ?: 2).coerceIn(0, 50),
            goldDiscountPercent = (prefs[Keys.LOYALTY_GOLD_DISC] ?: 5).coerceIn(0, 50),
            platinumDiscountPercent = (prefs[Keys.LOYALTY_PLATINUM_DISC] ?: 10).coerceIn(0, 50)
        )
    }.distinctUntilChanged()

    val coinWaPhoneFlow: Flow<String> = context.kasirDataStore.data.map { prefs ->
        prefs[Keys.COIN_WA_PHONE] ?: ""
    }.distinctUntilChanged()

    val coinStatusCacheFlow: Flow<String> = context.kasirDataStore.data.map { prefs ->
        prefs[Keys.COIN_STATUS_CACHE_JSON] ?: ""
    }.distinctUntilChanged()

    val pendingCoinEventsCountFlow: Flow<Int> = context.kasirDataStore.data.map { prefs ->
        com.example.domain.model.CoinCacheCodec
            .decodePendingEvents(prefs[Keys.PENDING_COIN_EVENTS_JSON] ?: "")
            .size
    }.distinctUntilChanged()

    suspend fun saveDatabaseConnection(
        connectionLabel: String,
        apiBaseUrl: String,
        storageBucket: String,
        databaseId: String
    ) {
        context.kasirDataStore.edit { prefs ->
            prefs[Keys.IS_CONNECTED] = databaseId.isNotBlank()
            prefs[Keys.CONNECTION_LABEL] = connectionLabel
            prefs[Keys.ACTIVE_API_BASE_URL] = apiBaseUrl.trim().trimEnd('/')
            prefs[Keys.STORAGE_BUCKET] = storageBucket
            prefs[Keys.DATABASE_ID] = databaseId
            prefs[Keys.IS_DEMO_MODE] = false
        }
    }

    suspend fun setLoggedInUserId(userId: String, userRole: String = "") {
        context.kasirDataStore.edit { prefs ->
            prefs[Keys.LOGGED_IN_USER_ID] = userId
            prefs[Keys.LOGGED_IN_USER_ROLE] = userRole
            if (userId.isNotBlank()) {
                val prev = prefs[Keys.LAST_ACTIVITY_AT_MS] ?: 0L
                val now = System.currentTimeMillis()
                if (now > prev) prefs[Keys.LAST_ACTIVITY_AT_MS] = now
            }
        }
    }

    suspend fun getLastActivityAtMs(): Long =
        context.kasirDataStore.data.first()[Keys.LAST_ACTIVITY_AT_MS] ?: 0L

    suspend fun touchActivityAt(timestampMs: Long = System.currentTimeMillis()) {
        if (timestampMs <= 0L) return
        context.kasirDataStore.edit { prefs ->
            val current = prefs[Keys.LAST_ACTIVITY_AT_MS] ?: 0L
            if (timestampMs > current) {
                prefs[Keys.LAST_ACTIVITY_AT_MS] = timestampMs
            }
        }
    }

    suspend fun clearUserSession() {
        context.kasirDataStore.edit { prefs ->
            prefs[Keys.LOGGED_IN_USER_ID] = ""
            prefs[Keys.LOGGED_IN_USER_ROLE] = ""
            prefs.remove(Keys.API_AUTH_TOKEN)
            prefs.remove(Keys.COIN_WA_PHONE)
            prefs.remove(Keys.COIN_USER_EMAIL)
            prefs.remove(Keys.COIN_STATUS_CACHE_JSON)
            prefs.remove(Keys.LAST_KNOWN_COIN_PHONE)
            prefs.remove(Keys.LAST_KNOWN_COIN_TOTAL)
            prefs.remove(Keys.LAST_KNOWN_COIN_UNLIMITED)
            prefs.remove(Keys.LAST_CELEBRATED_COIN_ORDER)
        }
    }

    suspend fun disconnectDatabase() {
        context.kasirDataStore.edit { prefs ->
            prefs[Keys.IS_CONNECTED] = false
            prefs[Keys.CONNECTION_LABEL] = ""
            prefs[Keys.ACTIVE_API_BASE_URL] = ""
            prefs[Keys.STORAGE_BUCKET] = ""
            prefs[Keys.DATABASE_ID] = ""
            prefs[Keys.LOGGED_IN_USER_ID] = ""
            prefs[Keys.LOGGED_IN_USER_ROLE] = ""
            prefs[Keys.IS_DEMO_MODE] = false
            prefs.remove(Keys.API_AUTH_TOKEN)
            prefs.remove(Keys.PENDING_DELETED_PRODUCTS)
            prefs.remove(Keys.PENDING_DELETED_USERS)
            prefs.remove(Keys.PENDING_DELETED_TRANSACTIONS)
            prefs.remove(Keys.PENDING_DELETED_CUSTOMERS)
            prefs.remove(Keys.PENDING_DELETED_CASH_FLOWS)
            prefs.remove(Keys.PENDING_DELETED_SUPPLIERS)
            prefs.remove(Keys.PENDING_DELETED_DISCOUNTS)
            prefs.remove(Keys.PENDING_RESET_SALDO)
            prefs.remove(Keys.CONSECUTIVE_SYNC_FAILURES)
            prefs.remove(Keys.LAST_SYNC_WARNING_NOTIFIED_MS)
            prefs.remove(Keys.LAST_DELTA_SYNC_DB_ID)
            prefs.remove(Keys.LAST_DELTA_SYNC_MS)
            prefs.remove(Keys.LAST_FULL_RECONCILE_MS)
        }
    }

    suspend fun purgeAllAccountData() {
        context.kasirDataStore.edit { prefs ->
            prefs.remove(Keys.IS_CONNECTED)
            prefs.remove(Keys.CONNECTION_LABEL)
            prefs.remove(Keys.ACTIVE_API_BASE_URL)
            prefs.remove(Keys.STORAGE_BUCKET)
            prefs.remove(Keys.DATABASE_ID)
            prefs.remove(Keys.LOGGED_IN_USER_ID)
            prefs.remove(Keys.LOGGED_IN_USER_ROLE)
            prefs.remove(Keys.IS_DEMO_MODE)
            prefs.remove(Keys.API_AUTH_TOKEN)
            prefs.remove(Keys.PENDING_DELETED_PRODUCTS)
            prefs.remove(Keys.PENDING_DELETED_USERS)
            prefs.remove(Keys.PENDING_DELETED_TRANSACTIONS)
            prefs.remove(Keys.PENDING_DELETED_CUSTOMERS)
            prefs.remove(Keys.PENDING_DELETED_CASH_FLOWS)
            prefs.remove(Keys.PENDING_DELETED_SUPPLIERS)
            prefs.remove(Keys.PENDING_DELETED_DISCOUNTS)
            prefs.remove(Keys.PENDING_DELETED_VOUCHERS)
            prefs.remove(Keys.PENDING_DELETED_RETURNS)
            prefs.remove(Keys.PENDING_RESET_SALDO)
            prefs.remove(Keys.CONSECUTIVE_SYNC_FAILURES)
            prefs.remove(Keys.LAST_SYNC_WARNING_NOTIFIED_MS)
            prefs.remove(Keys.LAST_DELTA_SYNC_DB_ID)
            prefs.remove(Keys.LAST_DELTA_SYNC_MS)
            prefs.remove(Keys.LAST_FULL_RECONCILE_MS)
            prefs.remove(Keys.SAVED_OWNER_NAME)
            prefs.remove(Keys.SAVED_OWNER_PHOTO)
            prefs.remove(Keys.SAVED_STORE_NAME)
            prefs.remove(Keys.SAVED_STORE_ADDRESS)
            prefs.remove(Keys.SAVED_STORE_PHONE)
            prefs.remove(Keys.SAVED_STORE_NOTE)
            prefs.remove(Keys.SAVED_STORE_LOGO_URL)
            prefs.remove(Keys.PROFILE_SETUP_COMPLETED)
            prefs.remove(Keys.CLOUD_REGISTERED_PHONES)
            prefs.remove(Keys.SELECTED_USER_ROLE)
            prefs.remove(Keys.COIN_WA_PHONE)
            prefs.remove(Keys.COIN_USER_EMAIL)
            prefs.remove(Keys.COIN_STATUS_CACHE_JSON)
            prefs.remove(Keys.PENDING_COIN_EVENTS_JSON)
            prefs.remove(Keys.LAST_KNOWN_COIN_PHONE)
            prefs.remove(Keys.LAST_KNOWN_COIN_TOTAL)
            prefs.remove(Keys.LAST_KNOWN_COIN_UNLIMITED)
            prefs.remove(Keys.LAST_CELEBRATED_COIN_ORDER)
            prefs.remove(Keys.OFFLINE_COIN_FAILURES_JSON)
            prefs.remove(Keys.LAST_ACTIVITY_AT_MS)
            prefs.remove(Keys.DEVICE_BOUND_EMAIL)
            prefs.remove(Keys.DEVICE_BOUND_PHONE)
            prefs.remove(Keys.DEVICE_BOUND_LABEL)
            prefs.remove(Keys.DEVICE_BIND_STATUS)
            prefs.remove(Keys.DEVICE_BOUND_AT_MS)
            prefs.remove(Keys.PENDING_PHONE_OTP_EMAIL)
            prefs.remove(Keys.PENDING_PHONE_OTP_TARGET)
            prefs.remove(Keys.PENDING_PHONE_OTP_CODE)
            prefs.remove(Keys.PENDING_PHONE_OTP_EXP_MS)
        }
    }

    suspend fun savePrinterDevice(address: String, name: String) {
        context.kasirDataStore.edit { prefs ->
            prefs[Keys.PRINTER_ADDRESS] = address
            prefs[Keys.PRINTER_NAME] = name
        }
    }

    suspend fun saveShowLogo(showLogo: Boolean) {
        context.kasirDataStore.edit { prefs ->
            prefs[Keys.TAMPIL_LOGO] = showLogo
        }
    }

    suspend fun saveWhatsAppConfig(storeNumber: String, preferBusiness: Boolean) {
        context.kasirDataStore.edit { prefs ->
            prefs[Keys.WA_STORE_NUMBER] = storeNumber.trim()
            prefs[Keys.WA_PREFER_BUSINESS] = preferBusiness
        }
    }

    suspend fun addPendingDeletedProduct(productId: String) {
        context.kasirDataStore.edit { prefs ->
            val current = prefs[Keys.PENDING_DELETED_PRODUCTS].orEmpty().toMutableSet()
            current.add(productId)
            prefs[Keys.PENDING_DELETED_PRODUCTS] = current
        }
    }

    suspend fun addPendingDeletedProducts(productIds: Collection<String>) {
        if (productIds.isEmpty()) return
        context.kasirDataStore.edit { prefs ->
            val current = prefs[Keys.PENDING_DELETED_PRODUCTS].orEmpty().toMutableSet()
            current.addAll(productIds)
            prefs[Keys.PENDING_DELETED_PRODUCTS] = current
        }
    }

    suspend fun getPendingDeletedProducts(): Set<String> =
        context.kasirDataStore.data.first()[Keys.PENDING_DELETED_PRODUCTS].orEmpty()

    suspend fun clearPendingDeletedProducts() {
        context.kasirDataStore.edit { prefs -> prefs.remove(Keys.PENDING_DELETED_PRODUCTS) }
    }

    suspend fun removePendingDeletedProducts(ids: Collection<String>) {
        if (ids.isEmpty()) return
        context.kasirDataStore.edit { prefs ->
            val remaining = prefs[Keys.PENDING_DELETED_PRODUCTS].orEmpty() - ids.toSet()
            if (remaining.isEmpty()) prefs.remove(Keys.PENDING_DELETED_PRODUCTS)
            else prefs[Keys.PENDING_DELETED_PRODUCTS] = remaining
        }
    }

    suspend fun addPendingDeletedUser(userId: String) {
        context.kasirDataStore.edit { prefs ->
            val current = prefs[Keys.PENDING_DELETED_USERS].orEmpty().toMutableSet()
            current.add(userId)
            prefs[Keys.PENDING_DELETED_USERS] = current
        }
    }

    suspend fun getPendingDeletedUsers(): Set<String> =
        context.kasirDataStore.data.first()[Keys.PENDING_DELETED_USERS].orEmpty()

    suspend fun clearPendingDeletedUsers() {
        context.kasirDataStore.edit { prefs -> prefs.remove(Keys.PENDING_DELETED_USERS) }
    }

    suspend fun removePendingDeletedUsers(ids: Collection<String>) {
        if (ids.isEmpty()) return
        context.kasirDataStore.edit { prefs ->
            val remaining = prefs[Keys.PENDING_DELETED_USERS].orEmpty() - ids.toSet()
            if (remaining.isEmpty()) prefs.remove(Keys.PENDING_DELETED_USERS)
            else prefs[Keys.PENDING_DELETED_USERS] = remaining
        }
    }

    suspend fun setPendingResetSaldo(pending: Boolean) {
        context.kasirDataStore.edit { prefs ->
            prefs[Keys.PENDING_RESET_SALDO] = pending
        }
    }

    suspend fun isPendingResetSaldo(): Boolean =
        context.kasirDataStore.data.first()[Keys.PENDING_RESET_SALDO] ?: false

    suspend fun addPendingDeletedTransaction(transactionId: String) {
        context.kasirDataStore.edit { prefs ->
            val current = prefs[Keys.PENDING_DELETED_TRANSACTIONS].orEmpty().toMutableSet()
            current.add(transactionId)
            prefs[Keys.PENDING_DELETED_TRANSACTIONS] = current
        }
    }

    suspend fun addPendingDeletedTransactions(transactionIds: Collection<String>) {
        if (transactionIds.isEmpty()) return
        context.kasirDataStore.edit { prefs ->
            val current = prefs[Keys.PENDING_DELETED_TRANSACTIONS].orEmpty().toMutableSet()
            current.addAll(transactionIds)
            prefs[Keys.PENDING_DELETED_TRANSACTIONS] = current
        }
    }

    suspend fun getPendingDeletedTransactions(): Set<String> =
        context.kasirDataStore.data.first()[Keys.PENDING_DELETED_TRANSACTIONS].orEmpty()

    suspend fun clearPendingDeletedTransactions() {
        context.kasirDataStore.edit { prefs -> prefs.remove(Keys.PENDING_DELETED_TRANSACTIONS) }
    }

    suspend fun removePendingDeletedTransactions(ids: Collection<String>) {
        if (ids.isEmpty()) return
        context.kasirDataStore.edit { prefs ->
            val remaining = prefs[Keys.PENDING_DELETED_TRANSACTIONS].orEmpty() - ids.toSet()
            if (remaining.isEmpty()) prefs.remove(Keys.PENDING_DELETED_TRANSACTIONS)
            else prefs[Keys.PENDING_DELETED_TRANSACTIONS] = remaining
        }
    }

    suspend fun addPendingDeletedCustomer(customerId: String) {
        context.kasirDataStore.edit { prefs ->
            val current = prefs[Keys.PENDING_DELETED_CUSTOMERS].orEmpty().toMutableSet()
            current.add(customerId)
            prefs[Keys.PENDING_DELETED_CUSTOMERS] = current
        }
    }

    suspend fun addPendingDeletedCustomers(customerIds: Collection<String>) {
        if (customerIds.isEmpty()) return
        context.kasirDataStore.edit { prefs ->
            val current = prefs[Keys.PENDING_DELETED_CUSTOMERS].orEmpty().toMutableSet()
            current.addAll(customerIds)
            prefs[Keys.PENDING_DELETED_CUSTOMERS] = current
        }
    }

    suspend fun getPendingDeletedCustomers(): Set<String> =
        context.kasirDataStore.data.first()[Keys.PENDING_DELETED_CUSTOMERS].orEmpty()

    suspend fun clearPendingDeletedCustomers() {
        context.kasirDataStore.edit { prefs -> prefs.remove(Keys.PENDING_DELETED_CUSTOMERS) }
    }

    suspend fun removePendingDeletedCustomers(ids: Collection<String>) {
        if (ids.isEmpty()) return
        context.kasirDataStore.edit { prefs ->
            val remaining = prefs[Keys.PENDING_DELETED_CUSTOMERS].orEmpty() - ids.toSet()
            if (remaining.isEmpty()) prefs.remove(Keys.PENDING_DELETED_CUSTOMERS)
            else prefs[Keys.PENDING_DELETED_CUSTOMERS] = remaining
        }
    }

    suspend fun addPendingDeletedCashFlow(cashFlowId: String) {
        context.kasirDataStore.edit { prefs ->
            val current = prefs[Keys.PENDING_DELETED_CASH_FLOWS].orEmpty().toMutableSet()
            current.add(cashFlowId)
            prefs[Keys.PENDING_DELETED_CASH_FLOWS] = current
        }
    }

    suspend fun addPendingDeletedCashFlows(cashFlowIds: Collection<String>) {
        if (cashFlowIds.isEmpty()) return
        context.kasirDataStore.edit { prefs ->
            val current = prefs[Keys.PENDING_DELETED_CASH_FLOWS].orEmpty().toMutableSet()
            current.addAll(cashFlowIds)
            prefs[Keys.PENDING_DELETED_CASH_FLOWS] = current
        }
    }

    suspend fun getPendingDeletedCashFlows(): Set<String> =
        context.kasirDataStore.data.first()[Keys.PENDING_DELETED_CASH_FLOWS].orEmpty()

    suspend fun clearPendingDeletedCashFlows() {
        context.kasirDataStore.edit { prefs -> prefs.remove(Keys.PENDING_DELETED_CASH_FLOWS) }
    }

    suspend fun removePendingDeletedCashFlows(ids: Collection<String>) {
        if (ids.isEmpty()) return
        context.kasirDataStore.edit { prefs ->
            val remaining = prefs[Keys.PENDING_DELETED_CASH_FLOWS].orEmpty() - ids.toSet()
            if (remaining.isEmpty()) prefs.remove(Keys.PENDING_DELETED_CASH_FLOWS)
            else prefs[Keys.PENDING_DELETED_CASH_FLOWS] = remaining
        }
    }


    suspend fun getConsecutiveSyncFailures(): Int =
        context.kasirDataStore.data.first()[Keys.CONSECUTIVE_SYNC_FAILURES] ?: 0

    suspend fun incrementConsecutiveSyncFailures(): Int {
        var newValue = 0
        context.kasirDataStore.edit { prefs ->
            newValue = (prefs[Keys.CONSECUTIVE_SYNC_FAILURES] ?: 0) + 1
            prefs[Keys.CONSECUTIVE_SYNC_FAILURES] = newValue
        }
        return newValue
    }

    suspend fun resetConsecutiveSyncFailures() {
        context.kasirDataStore.edit { prefs ->
            prefs[Keys.CONSECUTIVE_SYNC_FAILURES] = 0
            prefs[Keys.LAST_SYNC_WARNING_NOTIFIED_MS] = 0L
        }
    }

    suspend fun getLastSyncWarningNotifiedMs(): Long =
        context.kasirDataStore.data.first()[Keys.LAST_SYNC_WARNING_NOTIFIED_MS] ?: 0L

    suspend fun setLastSyncWarningNotifiedMs(timestampMs: Long) {
        context.kasirDataStore.edit { prefs ->
            prefs[Keys.LAST_SYNC_WARNING_NOTIFIED_MS] = timestampMs
        }
    }

    suspend fun saveServerConfig(
        apiBaseUrl: String,
        clientKey: String = "",
        clearEmptyClientKey: Boolean = false
    ) {
        val cleanUrl = apiBaseUrl.trim().trimEnd('/')
        val cleanKey = com.example.data.remote.PrivateApiClient.sanitizeClientKey(clientKey)
        context.kasirDataStore.edit { prefs ->
            prefs[Keys.API_BASE_URL] = cleanUrl
            if (cleanKey.isNotBlank()) {
                prefs[Keys.API_CLIENT_KEY] = cleanKey
            } else if (clearEmptyClientKey) {
                prefs.remove(Keys.API_CLIENT_KEY)
            }
        }
    }

    suspend fun saveAuthToken(token: String) {
        context.kasirDataStore.edit { prefs ->
            val clean = token.trim()
            if (clean.isBlank()) prefs.remove(Keys.API_AUTH_TOKEN)
            else prefs[Keys.API_AUTH_TOKEN] = clean
        }
    }

    suspend fun getApiBaseUrl(): String =
        (context.kasirDataStore.data.first()[Keys.API_BASE_URL] ?: "")
            .trim()
            .trimEnd('/')
            .ifBlank { com.example.data.remote.PrivateApiClient.resolveDefaultBaseUrl() }

    suspend fun getAuthToken(): String =
        context.kasirDataStore.data.first()[Keys.API_AUTH_TOKEN] ?: ""

    suspend fun getApiClientKey(): String =
        com.example.data.remote.PrivateApiClient.sanitizeClientKey(
            context.kasirDataStore.data.first()[Keys.API_CLIENT_KEY]
        )

    suspend fun addPendingDeletedSupplier(supplierId: String) {
        context.kasirDataStore.edit { prefs ->
            val current = prefs[Keys.PENDING_DELETED_SUPPLIERS].orEmpty().toMutableSet()
            current.add(supplierId)
            prefs[Keys.PENDING_DELETED_SUPPLIERS] = current
        }
    }

    suspend fun getPendingDeletedSuppliers(): Set<String> =
        context.kasirDataStore.data.first()[Keys.PENDING_DELETED_SUPPLIERS].orEmpty()

    suspend fun clearPendingDeletedSuppliers() {
        context.kasirDataStore.edit { prefs -> prefs.remove(Keys.PENDING_DELETED_SUPPLIERS) }
    }

    suspend fun removePendingDeletedSuppliers(ids: Collection<String>) {
        if (ids.isEmpty()) return
        context.kasirDataStore.edit { prefs ->
            val remaining = prefs[Keys.PENDING_DELETED_SUPPLIERS].orEmpty() - ids.toSet()
            if (remaining.isEmpty()) prefs.remove(Keys.PENDING_DELETED_SUPPLIERS)
            else prefs[Keys.PENDING_DELETED_SUPPLIERS] = remaining
        }
    }

    suspend fun getDeltaSyncState(databaseId: String): Pair<Long, Long> {
        val prefs = context.kasirDataStore.data.first()
        val savedDbId = prefs[Keys.LAST_DELTA_SYNC_DB_ID] ?: ""
        if (savedDbId != databaseId) return 0L to 0L
        val deltaMs = prefs[Keys.LAST_DELTA_SYNC_MS] ?: 0L
        val fullMs = prefs[Keys.LAST_FULL_RECONCILE_MS] ?: 0L
        return deltaMs to fullMs
    }

    suspend fun recordDeltaSyncCursor(
        databaseId: String,
        cursorMs: Long,
        fullReconciledAtMs: Long? = null
    ) {
        context.kasirDataStore.edit { prefs ->
            prefs[Keys.LAST_DELTA_SYNC_DB_ID] = databaseId
            prefs[Keys.LAST_DELTA_SYNC_MS] = cursorMs
            if (fullReconciledAtMs != null) {
                prefs[Keys.LAST_FULL_RECONCILE_MS] = fullReconciledAtMs
            }
        }
    }

    suspend fun clearDeltaSyncState() {
        context.kasirDataStore.edit { prefs ->
            prefs.remove(Keys.LAST_DELTA_SYNC_DB_ID)
            prefs.remove(Keys.LAST_DELTA_SYNC_MS)
            prefs.remove(Keys.LAST_FULL_RECONCILE_MS)
        }
    }

    suspend fun saveWebAppUrl(url: String) {
        val cleaned = url.trim()
        context.kasirDataStore.edit { prefs ->
            prefs[Keys.WEB_APP_URL] = if (isValidPublicWebUrl(cleaned)) cleaned else DEFAULT_WEB_APP_URL
        }
    }

    suspend fun getWebAppUrl(): String {
        val raw = (context.kasirDataStore.data.first()[Keys.WEB_APP_URL] ?: "").trim()
        return if (isValidPublicWebUrl(raw)) raw else DEFAULT_WEB_APP_URL
    }

    suspend fun getTransactionRetentionDays(): Int =
        (context.kasirDataStore.data.first()[Keys.TRANSACTION_RETENTION_DAYS] ?: DEFAULT_RETENTION_DAYS)
            .coerceIn(90, 180)

    suspend fun saveTransactionRetentionDays(days: Int) {
        context.kasirDataStore.edit { prefs ->
            prefs[Keys.TRANSACTION_RETENTION_DAYS] = days.coerceIn(90, 180)
        }
    }

    suspend fun addPendingDeletedDiscount(productId: String) {
        context.kasirDataStore.edit { prefs ->
            val current = prefs[Keys.PENDING_DELETED_DISCOUNTS].orEmpty().toMutableSet()
            current.add(productId)
            prefs[Keys.PENDING_DELETED_DISCOUNTS] = current
        }
    }

    suspend fun getPendingDeletedDiscounts(): Set<String> =
        context.kasirDataStore.data.first()[Keys.PENDING_DELETED_DISCOUNTS].orEmpty()

    suspend fun clearPendingDeletedDiscounts() {
        context.kasirDataStore.edit { prefs -> prefs.remove(Keys.PENDING_DELETED_DISCOUNTS) }
    }

    suspend fun removePendingDeletedDiscounts(ids: Collection<String>) {
        if (ids.isEmpty()) return
        context.kasirDataStore.edit { prefs ->
            val remaining = prefs[Keys.PENDING_DELETED_DISCOUNTS].orEmpty() - ids.toSet()
            if (remaining.isEmpty()) prefs.remove(Keys.PENDING_DELETED_DISCOUNTS)
            else prefs[Keys.PENDING_DELETED_DISCOUNTS] = remaining
        }
    }

    suspend fun saveQuickAccessMenus(menuIds: List<String>) {
        val normalized = DashboardQuickMenu.normalizeIds(menuIds)
        context.kasirDataStore.edit { prefs ->
            prefs[Keys.QUICK_ACCESS_MENU_IDS] = normalized.joinToString(",")
        }
    }

    suspend fun getTotalPendingDeletesCount(): Int {
        val prefs = context.kasirDataStore.data.first()
        return prefs[Keys.PENDING_DELETED_PRODUCTS].orEmpty().size +
            prefs[Keys.PENDING_DELETED_USERS].orEmpty().size +
            prefs[Keys.PENDING_DELETED_TRANSACTIONS].orEmpty().size +
            prefs[Keys.PENDING_DELETED_CUSTOMERS].orEmpty().size +
            prefs[Keys.PENDING_DELETED_CASH_FLOWS].orEmpty().size +
            prefs[Keys.PENDING_DELETED_SUPPLIERS].orEmpty().size +
            prefs[Keys.PENDING_DELETED_DISCOUNTS].orEmpty().size +
            prefs[Keys.PENDING_DELETED_VOUCHERS].orEmpty().size +
            prefs[Keys.PENDING_DELETED_RETURNS].orEmpty().size +
            (if (prefs[Keys.PENDING_RESET_SALDO] == true) 1 else 0)
    }

    suspend fun saveOwnerProfileBackup(
        name: String,
        photoUrl: String = "",
        clearIfBlank: Boolean = false
    ) {
        val cleanName = com.example.domain.model.sanitizeDefaultOwnerName(name)
        context.kasirDataStore.edit { prefs ->
            if (cleanName.isNotBlank()) {
                prefs[Keys.SAVED_OWNER_NAME] = cleanName
            } else if (clearIfBlank) {
                prefs.remove(Keys.SAVED_OWNER_NAME)
            }
            if (photoUrl.isNotBlank()) {
                prefs[Keys.SAVED_OWNER_PHOTO] = photoUrl.trim()
            }
        }
    }

    suspend fun getSavedOwnerProfileBackup(): Pair<String, String> {
        val prefs = context.kasirDataStore.data.first()
        return com.example.domain.model.sanitizeDefaultOwnerName(prefs[Keys.SAVED_OWNER_NAME] ?: "") to
            (prefs[Keys.SAVED_OWNER_PHOTO] ?: "")
    }

    suspend fun saveStoreProfileBackup(
        namaWarung: String,
        alamat: String,
        noTelepon: String,
        catatanStruk: String,
        logoUrl: String = ""
    ) {
        context.kasirDataStore.edit { prefs ->
            if (namaWarung.isNotBlank()) prefs[Keys.SAVED_STORE_NAME] = namaWarung.trim()
            prefs[Keys.SAVED_STORE_ADDRESS] = alamat.trim()
            prefs[Keys.SAVED_STORE_PHONE] = noTelepon.trim()
            if (catatanStruk.isNotBlank()) prefs[Keys.SAVED_STORE_NOTE] = catatanStruk.trim()
            val cleanLogo = logoUrl.trim()
            if (cleanLogo.isNotBlank()) {
                prefs[Keys.SAVED_STORE_LOGO_URL] = cleanLogo
            } else {
                prefs.remove(Keys.SAVED_STORE_LOGO_URL)
            }
        }
    }

    suspend fun getSavedStoreProfileBackup(): StoreProfileBackup {
        val prefs = context.kasirDataStore.data.first()
        return StoreProfileBackup(
            namaWarung = prefs[Keys.SAVED_STORE_NAME] ?: "",
            alamat = prefs[Keys.SAVED_STORE_ADDRESS] ?: "",
            noTelepon = prefs[Keys.SAVED_STORE_PHONE] ?: "",
            catatanStruk = prefs[Keys.SAVED_STORE_NOTE] ?: "",
            logoUrl = prefs[Keys.SAVED_STORE_LOGO_URL] ?: ""
        )
    }

    suspend fun setProfileSetupCompleted(completed: Boolean) {
        context.kasirDataStore.edit { prefs ->
            prefs[Keys.PROFILE_SETUP_COMPLETED] = completed
        }
    }

    suspend fun isProfileSetupCompleted(): Boolean =
        context.kasirDataStore.data.first()[Keys.PROFILE_SETUP_COMPLETED] ?: false

    suspend fun recordKeepAlivePing(timestampMs: Long, success: Boolean, message: String) {
        context.kasirDataStore.edit { prefs ->
            prefs[Keys.LAST_KEEPALIVE_PING_MS] = timestampMs
            prefs[Keys.LAST_KEEPALIVE_SUCCESS] = success
            prefs[Keys.LAST_KEEPALIVE_MESSAGE] = message
        }
    }

    suspend fun saveScannerSettings(settings: ScannerSettings) {
        context.kasirDataStore.edit { prefs ->
            prefs[Keys.SCANNER_MODE] = settings.mode.name
            prefs[Keys.SCANNER_BEEP] = settings.beepSound
            prefs[Keys.SCANNER_VIBRATE] = settings.vibrateFeedback
            prefs[Keys.SCANNER_CONTINUOUS] = settings.continuousScan
            prefs[Keys.SCANNER_AUTO_HID] = settings.autoSubmitHid
        }
    }

    suspend fun saveLoyaltyConfig(config: LoyaltyConfig) {
        context.kasirDataStore.edit { prefs ->
            prefs[Keys.LOYALTY_ENABLED] = config.enabled
            prefs[Keys.LOYALTY_EARN_STEP_RP] = config.earnStepRp.coerceAtLeast(100L)
            prefs[Keys.LOYALTY_POINTS_PER_STEP] = config.pointsPerStep.coerceAtLeast(1)
            prefs[Keys.LOYALTY_REDEEM_VALUE_RP] = config.redeemValuePerPointRp.coerceAtLeast(1L)
            prefs[Keys.LOYALTY_SILVER_MIN] = config.silverMinSpendRp.coerceAtLeast(1L)
            prefs[Keys.LOYALTY_GOLD_MIN] = config.goldMinSpendRp.coerceAtLeast(config.silverMinSpendRp + 1L)
            prefs[Keys.LOYALTY_PLATINUM_MIN] = config.platinumMinSpendRp.coerceAtLeast(config.goldMinSpendRp + 1L)
            prefs[Keys.LOYALTY_SILVER_MULT] = config.silverMultiplier.coerceAtLeast(1.0)
            prefs[Keys.LOYALTY_GOLD_MULT] = config.goldMultiplier.coerceAtLeast(1.0)
            prefs[Keys.LOYALTY_PLATINUM_MULT] = config.platinumMultiplier.coerceAtLeast(1.0)
            prefs[Keys.LOYALTY_SILVER_DISC] = config.silverDiscountPercent.coerceIn(0, 50)
            prefs[Keys.LOYALTY_GOLD_DISC] = config.goldDiscountPercent.coerceIn(0, 50)
            prefs[Keys.LOYALTY_PLATINUM_DISC] = config.platinumDiscountPercent.coerceIn(0, 50)
        }
    }

    suspend fun addPendingDeletedVoucher(id: String) {
        context.kasirDataStore.edit { prefs ->
            val current = prefs[Keys.PENDING_DELETED_VOUCHERS].orEmpty().toMutableSet()
            current.add(id)
            prefs[Keys.PENDING_DELETED_VOUCHERS] = current
        }
    }

    suspend fun getPendingDeletedVouchers(): Set<String> =
        context.kasirDataStore.data.first()[Keys.PENDING_DELETED_VOUCHERS].orEmpty()

    suspend fun clearPendingDeletedVouchers() {
        context.kasirDataStore.edit { prefs -> prefs.remove(Keys.PENDING_DELETED_VOUCHERS) }
    }

    suspend fun removePendingDeletedVouchers(ids: Collection<String>) {
        if (ids.isEmpty()) return
        context.kasirDataStore.edit { prefs ->
            val remaining = prefs[Keys.PENDING_DELETED_VOUCHERS].orEmpty() - ids.toSet()
            if (remaining.isEmpty()) prefs.remove(Keys.PENDING_DELETED_VOUCHERS)
            else prefs[Keys.PENDING_DELETED_VOUCHERS] = remaining
        }
    }

    suspend fun addPendingDeletedReturn(id: String) {
        context.kasirDataStore.edit { prefs ->
            val current = prefs[Keys.PENDING_DELETED_RETURNS].orEmpty().toMutableSet()
            current.add(id)
            prefs[Keys.PENDING_DELETED_RETURNS] = current
        }
    }

    suspend fun getPendingDeletedReturns(): Set<String> =
        context.kasirDataStore.data.first()[Keys.PENDING_DELETED_RETURNS].orEmpty()

    suspend fun clearPendingDeletedReturns() {
        context.kasirDataStore.edit { prefs -> prefs.remove(Keys.PENDING_DELETED_RETURNS) }
    }

    suspend fun removePendingDeletedReturns(ids: Collection<String>) {
        if (ids.isEmpty()) return
        context.kasirDataStore.edit { prefs ->
            val remaining = prefs[Keys.PENDING_DELETED_RETURNS].orEmpty() - ids.toSet()
            if (remaining.isEmpty()) prefs.remove(Keys.PENDING_DELETED_RETURNS)
            else prefs[Keys.PENDING_DELETED_RETURNS] = remaining
        }
    }

    suspend fun getLocalDailyTransactionCount(todayDate: String): Int {
        val prefs = context.kasirDataStore.data.first()
        return if ((prefs[Keys.LOCAL_DAILY_TRX_DATE] ?: "") == todayDate) {
            (prefs[Keys.LOCAL_DAILY_TRX_COUNT] ?: 0).coerceAtLeast(0)
        } else {
            0
        }
    }

    suspend fun incrementLocalDailyTransactionCount(todayDate: String): Int {
        var updatedCount = 1
        context.kasirDataStore.edit { prefs ->
            val current = if ((prefs[Keys.LOCAL_DAILY_TRX_DATE] ?: "") == todayDate) {
                (prefs[Keys.LOCAL_DAILY_TRX_COUNT] ?: 0).coerceAtLeast(0)
            } else {
                0
            }
            updatedCount = current + 1
            prefs[Keys.LOCAL_DAILY_TRX_DATE] = todayDate
            prefs[Keys.LOCAL_DAILY_TRX_COUNT] = updatedCount
        }
        return updatedCount
    }

    suspend fun getCoinWaPhone(): String =
        context.kasirDataStore.data.first()[Keys.COIN_WA_PHONE] ?: ""

    suspend fun saveCoinWaPhone(phone08: String) {
        context.kasirDataStore.edit { prefs ->
            prefs[Keys.COIN_WA_PHONE] = phone08.trim()
        }
    }

    suspend fun getCoinUserEmail(): String =
        (context.kasirDataStore.data.first()[Keys.COIN_USER_EMAIL] ?: "").trim().lowercase()

    suspend fun saveCoinUserEmail(email: String) {
        val clean = email.trim().lowercase()
        context.kasirDataStore.edit { prefs ->
            if (clean.isBlank()) prefs.remove(Keys.COIN_USER_EMAIL)
            else prefs[Keys.COIN_USER_EMAIL] = clean
        }
    }

    suspend fun saveCoinStatusCacheJson(rawJson: String) {
        context.kasirDataStore.edit { prefs ->
            if (rawJson.isBlank()) {
                prefs.remove(Keys.COIN_STATUS_CACHE_JSON)
            } else {
                prefs[Keys.COIN_STATUS_CACHE_JSON] = rawJson
            }
        }
    }

    suspend fun getCoinStatusCacheJson(): String =
        context.kasirDataStore.data.first()[Keys.COIN_STATUS_CACHE_JSON] ?: ""

    suspend fun getCoinTopupBaseline(): CoinTopupBaseline {
        val prefs = context.kasirDataStore.data.first()
        return CoinTopupBaseline(
            phone08 = prefs[Keys.LAST_KNOWN_COIN_PHONE] ?: "",
            totalCoins = prefs[Keys.LAST_KNOWN_COIN_TOTAL] ?: -1,
            isUnlimited = prefs[Keys.LAST_KNOWN_COIN_UNLIMITED] ?: false,
            lastCelebratedOrderCode = prefs[Keys.LAST_CELEBRATED_COIN_ORDER] ?: ""
        )
    }

    suspend fun saveCoinTopupBaseline(
        phone08: String,
        totalCoins: Int,
        isUnlimited: Boolean,
        celebratedOrderCode: String? = null
    ) {
        context.kasirDataStore.edit { prefs ->
            prefs[Keys.LAST_KNOWN_COIN_PHONE] = phone08.trim()
            prefs[Keys.LAST_KNOWN_COIN_TOTAL] = totalCoins
            prefs[Keys.LAST_KNOWN_COIN_UNLIMITED] = isUnlimited
            if (!celebratedOrderCode.isNullOrBlank()) {
                prefs[Keys.LAST_CELEBRATED_COIN_ORDER] = celebratedOrderCode.trim()
            }
        }
    }

    suspend fun getCoinPackagesCache(): Pair<Long, String> {
        val prefs = context.kasirDataStore.data.first()
        val ms = prefs[Keys.COIN_PACKAGES_SYNC_MS] ?: 0L
        val json = prefs[Keys.COIN_PACKAGES_CACHE_JSON] ?: ""
        return ms to json
    }

    suspend fun saveCoinPackagesCache(syncMs: Long, rawJson: String) {
        context.kasirDataStore.edit { prefs ->
            prefs[Keys.COIN_PACKAGES_SYNC_MS] = syncMs
            if (rawJson.isBlank()) {
                prefs.remove(Keys.COIN_PACKAGES_CACHE_JSON)
            } else {
                prefs[Keys.COIN_PACKAGES_CACHE_JSON] = rawJson
            }
        }
    }

    suspend fun getPendingCoinEventsJson(): String =
        context.kasirDataStore.data.first()[Keys.PENDING_COIN_EVENTS_JSON] ?: ""

    suspend fun savePendingCoinEventsJson(rawJson: String) {
        context.kasirDataStore.edit { prefs ->
            if (rawJson.isBlank()) {
                prefs.remove(Keys.PENDING_COIN_EVENTS_JSON)
            } else {
                prefs[Keys.PENDING_COIN_EVENTS_JSON] = rawJson
            }
        }
    }

    val cloudRegisteredPhonesFlow: Flow<Set<String>> = context.kasirDataStore.data.map { prefs ->
        prefs[Keys.CLOUD_REGISTERED_PHONES].orEmpty()
    }.distinctUntilChanged()

    suspend fun isCloudRegistered(phoneOrKey: String): Boolean {
        val clean = phoneOrKey.trim()
        if (clean.isBlank()) return false
        val registered = context.kasirDataStore.data.first()[Keys.CLOUD_REGISTERED_PHONES].orEmpty()
        val norm628 = com.example.domain.model.PhoneNormalizer.normalize628(clean)
        val norm08 = com.example.domain.model.PhoneNormalizer.normalize08OrNull(clean).orEmpty()
        return clean in registered ||
            (norm628.isNotBlank() && norm628 in registered) ||
            (norm08.isNotBlank() && norm08 in registered)
    }

    suspend fun markCloudRegistered(phoneOrKey: String) {
        val clean = phoneOrKey.trim()
        if (clean.isBlank()) return
        val norm628 = com.example.domain.model.PhoneNormalizer.normalize628(clean)
        val norm08 = com.example.domain.model.PhoneNormalizer.normalize08OrNull(clean).orEmpty()
        context.kasirDataStore.edit { prefs ->
            val updated = prefs[Keys.CLOUD_REGISTERED_PHONES].orEmpty().toMutableSet()
            updated.add(clean)
            if (norm628.isNotBlank()) updated.add(norm628)
            if (norm08.isNotBlank()) updated.add(norm08)
            prefs[Keys.CLOUD_REGISTERED_PHONES] = updated
        }
    }

    val selectedUserRoleFlow: Flow<String> = context.kasirDataStore.data.map { prefs ->
        prefs[Keys.SELECTED_USER_ROLE] ?: ""
    }.distinctUntilChanged()

    suspend fun getSelectedUserRole(): String =
        context.kasirDataStore.data.first()[Keys.SELECTED_USER_ROLE] ?: ""

    suspend fun setSelectedUserRole(role: String) {
        context.kasirDataStore.edit { prefs ->
            prefs[Keys.SELECTED_USER_ROLE] = role.trim().uppercase()
        }
    }

    suspend fun appendOfflineCoinFailure(record: com.example.domain.model.OfflineCoinFailureRecord) {
        context.kasirDataStore.edit { prefs ->
            val current = com.example.domain.model.CoinCacheCodec.decodeOfflineCoinFailures(
                prefs[Keys.OFFLINE_COIN_FAILURES_JSON] ?: ""
            )
            if (current.any { it.refCode == record.refCode && it.actionType == record.actionType }) return@edit
            val updated = (current + record).takeLast(50)
            prefs[Keys.OFFLINE_COIN_FAILURES_JSON] =
                com.example.domain.model.CoinCacheCodec.encodeOfflineCoinFailures(updated)
        }
    }

    suspend fun dismissOfflineCoinFailure(id: String) {
        context.kasirDataStore.edit { prefs ->
            val current = com.example.domain.model.CoinCacheCodec.decodeOfflineCoinFailures(
                prefs[Keys.OFFLINE_COIN_FAILURES_JSON] ?: ""
            )
            val remaining = current.filterNot { it.id == id }
            if (remaining.isEmpty()) {
                prefs.remove(Keys.OFFLINE_COIN_FAILURES_JSON)
            } else {
                prefs[Keys.OFFLINE_COIN_FAILURES_JSON] =
                    com.example.domain.model.CoinCacheCodec.encodeOfflineCoinFailures(remaining)
            }
        }
    }

    suspend fun clearOfflineCoinFailures() {
        context.kasirDataStore.edit { prefs ->
            prefs.remove(Keys.OFFLINE_COIN_FAILURES_JSON)
        }
    }

    suspend fun getPromoLastShownMs(packageId: String): Long {
        val key = longPreferencesKey("mahika_promo_last_shown_${packageId.trim()}")
        return context.kasirDataStore.data.first()[key] ?: 0L
    }

    suspend fun setPromoLastShownMs(packageId: String, timestampMs: Long) {
        val key = longPreferencesKey("mahika_promo_last_shown_${packageId.trim()}")
        context.kasirDataStore.edit { prefs ->
            prefs[key] = timestampMs
        }
    }

    val deviceBindingStatusFlow: Flow<com.example.domain.model.DeviceBindingUiStatus> = context.kasirDataStore.data.map { prefs ->
        val email = prefs[Keys.DEVICE_BOUND_EMAIL] ?: ""
        val phone = prefs[Keys.DEVICE_BOUND_PHONE] ?: ""
        val label = prefs[Keys.DEVICE_BOUND_LABEL] ?: ""
        val state = prefs[Keys.DEVICE_BIND_STATUS] ?: if (email.isNotBlank() && phone.isNotBlank()) "BOUND_ACTIVE" else "UNBOUND"
        val boundAt = prefs[Keys.DEVICE_BOUND_AT_MS] ?: 0L
        val msg = when (state) {
            "BOUND_ACTIVE", "NEWLY_BOUND", "BOUND_MATCHED" ->
                "1 Email = 1 No HP ($email <-> $phone) • Bebas login dari perangkat mana saja."
            "ACCOUNT_BLOCKED" -> "Akun kasir sedang diblokir oleh Admin."
            "DEVICE_BLOCKED" -> "Nomor HP ini diblokir oleh Admin."
            "EMAIL_BOUND_OTHER_DEVICE" -> "Email ini sudah terikat ke nomor HP lain. Gunakan Ganti No HP (OTP Email) jika nomor HP Anda berubah."
            "DEVICE_BOUND_OTHER_EMAIL" -> "Nomor HP ini sudah terikat dengan akun email lain."
            "SESSION_REVOKED" -> "Sesi dicabut atau nomor HP baru saja diganti/dilepas. Silakan login kembali."
            else -> "Aturan 1 Email = 1 No HP (Bebas Device). Login pertama mengikat email & nomor HP Anda secara otomatis."
        }
        com.example.domain.model.DeviceBindingUiStatus(
            state = state,
            cashierEmail = email,
            devicePhone = phone,
            deviceLabel = label,
            message = msg,
            boundAtMs = boundAt,
            canRequestTransfer = state in setOf("BOUND_ACTIVE", "NEWLY_BOUND", "BOUND_MATCHED", "EMAIL_BOUND_OTHER_DEVICE", "SESSION_REVOKED")
        )
    }.distinctUntilChanged()

    suspend fun saveDeviceBindingContext(
        cashierEmail: String,
        devicePhone628: String,
        deviceLabel: String = "",
        status: String = "BOUND_ACTIVE",
        boundAtMs: Long = System.currentTimeMillis()
    ) {
        context.kasirDataStore.edit { prefs ->
            prefs[Keys.DEVICE_BOUND_EMAIL] = com.example.domain.model.EmailNormalizer.normalizeStrict(cashierEmail)
            prefs[Keys.DEVICE_BOUND_PHONE] = com.example.domain.model.PhoneNormalizer.normalize628(devicePhone628)
            prefs[Keys.DEVICE_BOUND_LABEL] = deviceLabel.trim()
            prefs[Keys.DEVICE_BIND_STATUS] = status
            if (boundAtMs > 0L) prefs[Keys.DEVICE_BOUND_AT_MS] = boundAtMs
        }
    }

    suspend fun getDeviceBindingHeaders(): Triple<String, String, String> {
        val prefs = context.kasirDataStore.data.first()
        return Triple(
            prefs[Keys.DEVICE_BOUND_EMAIL] ?: "",
            prefs[Keys.DEVICE_BOUND_PHONE] ?: "",
            prefs[Keys.DEVICE_BOUND_LABEL] ?: ""
        )
    }

    suspend fun clearDeviceBindingContext() {
        context.kasirDataStore.edit { prefs ->
            prefs.remove(Keys.DEVICE_BOUND_EMAIL)
            prefs.remove(Keys.DEVICE_BOUND_PHONE)
            prefs.remove(Keys.DEVICE_BOUND_LABEL)
            prefs.remove(Keys.DEVICE_BIND_STATUS)
            prefs.remove(Keys.DEVICE_BOUND_AT_MS)
            prefs.remove(Keys.PENDING_PHONE_OTP_EMAIL)
            prefs.remove(Keys.PENDING_PHONE_OTP_TARGET)
            prefs.remove(Keys.PENDING_PHONE_OTP_CODE)
            prefs.remove(Keys.PENDING_PHONE_OTP_EXP_MS)
        }
    }

    suspend fun savePendingPhoneChangeOtp(
        email: String,
        newPhone628: String,
        otpCode: String,
        expiresAtMs: Long
    ) {
        context.kasirDataStore.edit { prefs ->
            prefs[Keys.PENDING_PHONE_OTP_EMAIL] = com.example.domain.model.EmailNormalizer.normalizeStrict(email)
            prefs[Keys.PENDING_PHONE_OTP_TARGET] = com.example.domain.model.PhoneNormalizer.normalize628(newPhone628)
            prefs[Keys.PENDING_PHONE_OTP_CODE] = otpCode.filter(Char::isDigit).take(6)
            prefs[Keys.PENDING_PHONE_OTP_EXP_MS] = expiresAtMs
        }
    }

    suspend fun getPendingPhoneChangeOtp(): PendingPhoneChangeOtp? {
        val prefs = context.kasirDataStore.data.first()
        val email = prefs[Keys.PENDING_PHONE_OTP_EMAIL].orEmpty()
        val target = prefs[Keys.PENDING_PHONE_OTP_TARGET].orEmpty()
        val code = prefs[Keys.PENDING_PHONE_OTP_CODE].orEmpty()
        val exp = prefs[Keys.PENDING_PHONE_OTP_EXP_MS] ?: 0L
        if (email.isBlank() || target.isBlank() || code.isBlank() || exp <= 0L) return null
        return PendingPhoneChangeOtp(
            email = email,
            targetPhone628 = target,
            otpCode = code,
            expiresAtMs = exp
        )
    }

    suspend fun consumeValidPhoneChangeOtp(
        email: String,
        newPhone628: String,
        otpCode: String,
        nowMs: Long = System.currentTimeMillis()
    ): Result<Unit> {
        val normEmail = com.example.domain.model.EmailNormalizer.normalizeStrict(email)
        val normPhone = com.example.domain.model.PhoneNormalizer.normalize628(newPhone628)
        val cleanOtp = otpCode.filter(Char::isDigit).take(6)
        if (cleanOtp.length != 6) {
            return Result.failure(IllegalArgumentException("Kode OTP harus 6 digit angka."))
        }
        val stored = getPendingPhoneChangeOtp()
            ?: return Result.failure(IllegalStateException("Kode OTP belum dikirim ke email atau sudah kedaluwarsa."))
        if (stored.email != normEmail || stored.targetPhone628 != normPhone) {
            return Result.failure(IllegalStateException("Data email atau nomor HP tujuan tidak cocok dengan permintaan OTP aktif."))
        }
        if (nowMs > stored.expiresAtMs) {
            context.kasirDataStore.edit { prefs ->
                prefs.remove(Keys.PENDING_PHONE_OTP_EMAIL)
                prefs.remove(Keys.PENDING_PHONE_OTP_TARGET)
                prefs.remove(Keys.PENDING_PHONE_OTP_CODE)
                prefs.remove(Keys.PENDING_PHONE_OTP_EXP_MS)
            }
            return Result.failure(IllegalStateException("Kode OTP email sudah kedaluwarsa. Silakan minta OTP baru."))
        }
        if (stored.otpCode != cleanOtp) {
            return Result.failure(IllegalArgumentException("Kode OTP email salah."))
        }
        context.kasirDataStore.edit { prefs ->
            prefs.remove(Keys.PENDING_PHONE_OTP_EMAIL)
            prefs.remove(Keys.PENDING_PHONE_OTP_TARGET)
            prefs.remove(Keys.PENDING_PHONE_OTP_CODE)
            prefs.remove(Keys.PENDING_PHONE_OTP_EXP_MS)
        }
        return Result.success(Unit)
    }
}

data class PendingPhoneChangeOtp(
    val email: String,
    val targetPhone628: String,
    val otpCode: String,
    val expiresAtMs: Long
)

data class CoinTopupBaseline(
    val phone08: String = "",
    val totalCoins: Int = -1,
    val isUnlimited: Boolean = false,
    val lastCelebratedOrderCode: String = ""
)

data class StoreProfileBackup(
    val namaWarung: String = "",
    val alamat: String = "",
    val noTelepon: String = "",
    val catatanStruk: String = "",
    val logoUrl: String = ""
)
