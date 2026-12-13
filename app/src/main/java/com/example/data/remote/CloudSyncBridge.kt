package com.example.data.remote

import android.util.Log
import com.example.data.local.ActivityLogEntity
import com.example.data.local.CashFlowEntity
import com.example.data.local.CustomItemHistoryEntity
import com.example.data.local.CustomerEntity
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
import com.example.domain.model.ReturnResolutionMode
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject

data class SyncBridgeResult(
    val syncedChanges: Int,
    val missingOptionalTables: Set<String> = emptySet()
)

object CloudSyncBridge {

    private const val TAG = "CloudSyncBridge"
    private const val DELTA_LOOKBACK_BUFFER_MS = 10_000L
    private const val FULL_RECONCILE_INTERVAL_MS = 3L * 60L * 60L * 1000L

    private suspend fun safeOptionalPush(
        table: String,
        missingTables: MutableSet<String>,
        block: suspend () -> Unit
    ) {
        try {
            block()
        } catch (err: Throwable) {
            if (PrivateApiClient.isMissingOptionalResourceError(err)) {
                missingTables += table
                Log.w(TAG, "Optional endpoint '$table' unavailable: ${err.message}")
            } else {
                throw err
            }
        }
    }

    private suspend fun safeOptionalPull(
        table: String,
        missingTables: MutableSet<String>,
        block: suspend () -> List<JSONObject>
    ): List<JSONObject>? {
        return try {
            block()
        } catch (err: Throwable) {
            if (PrivateApiClient.isMissingOptionalResourceError(err)) {
                missingTables += table
                Log.w(TAG, "Optional table '$table' skipped: ${err.message}")
                null
            } else {
                throw err
            }
        }
    }

    suspend fun syncUsersOnly(
        dao: KasirDao,
        sessionPrefs: SessionPreferences,
        baseUrl: String,
        authToken: String,
        clientKey: String = ""
    ): Int {
        var changes = 0
        val pendingDelUsers = sessionPrefs.getPendingDeletedUsers()
        if (pendingDelUsers.isNotEmpty()) {
            PrivateApiClient.deleteByIds(baseUrl, authToken, clientKey, "users", "id", pendingDelUsers)
            sessionPrefs.removePendingDeletedUsers(pendingDelUsers)
            changes += pendingDelUsers.size
        }

        val pendingUsers = dao.observePendingSyncUsers().first()
        if (pendingUsers.isNotEmpty()) {
            changes += PrivateApiClient.upsertRows(
                baseUrl,
                authToken,
                clientKey,
                "users",
                pendingUsers.map { userToJson(it) }
            )
            dao.markAllUsersSynced()
        }

        val remoteUsers = PrivateApiClient.fetchTable(baseUrl, authToken, clientKey, "users")
            .map { jsonToUser(it) }
        val deletedIds = sessionPrefs.getPendingDeletedUsers()
        val cleaned = remoteUsers.filter { it.id !in deletedIds }
        if (cleaned.isNotEmpty()) {
            val localById = dao.getUsersOnce().associateBy { it.id }
            val merged = cleaned.map { r ->
                val local = localById[r.id]
                val resolvedPassword = if (r.password.isNotBlank() && !r.password.startsWith("$2")) {
                    r.password
                } else {
                    local?.password?.takeIf { !it.startsWith("$2") }.orEmpty()
                }
                when {
                    local != null && local.pendingSync -> local
                    local != null && local.sessionToken.isNotBlank() -> r.copy(
                        password = resolvedPassword,
                        sessionToken = local.sessionToken
                    )
                    else -> r.copy(password = resolvedPassword)
                }
            }
            val remoteIds = merged.mapTo(HashSet()) { it.id }
            val localOnlyPending = localById.values.filter { it.pendingSync && it.id !in remoteIds }
            dao.replaceAllUsers(merged + localOnlyPending)
        }
        return changes
    }

    suspend fun syncAllTables(
        dao: KasirDao,
        sessionPrefs: SessionPreferences,
        baseUrl: String,
        authToken: String,
        clientKey: String = "",
        forceFullReconcile: Boolean = false
    ): SyncBridgeResult {
        var pushedChanges = 0
        val missingOptionalTables = LinkedHashSet<String>()

        val dbTag = PrivateApiClient.buildDatabaseTag(baseUrl)
        val (lastDeltaMs, lastFullReconcileMs) = sessionPrefs.getDeltaSyncState(dbTag)
        val nowMs = System.currentTimeMillis()
        val hasLocalData = dao.getProductsOnce().isNotEmpty() ||
            dao.getTransactionsOnce().isNotEmpty() ||
            dao.getCustomersOnce().isNotEmpty() ||
            dao.getUsersOnce().isNotEmpty()

        val shouldFullReconcile = forceFullReconcile ||
            lastDeltaMs <= 0L ||
            !hasLocalData ||
            (nowMs - lastFullReconcileMs) >= FULL_RECONCILE_INTERVAL_MS

        val deltaAfterMs = if (shouldFullReconcile) {
            null
        } else {
            (lastDeltaMs - DELTA_LOOKBACK_BUFFER_MS).coerceAtLeast(1L)
        }

        if (sessionPrefs.isPendingResetSaldo()) {
            PrivateApiClient.deleteAllRows(baseUrl, authToken, clientKey, "transactions")
            PrivateApiClient.deleteAllRows(baseUrl, authToken, clientKey, "cash_flows")
            sessionPrefs.setPendingResetSaldo(false)
            pushedChanges++
        }

        pushedChanges += pushDeletes(baseUrl, authToken, clientKey, sessionPrefs, missingOptionalTables)

        val pushedProducts = pushPendingEntities(
            dao = dao,
            baseUrl = baseUrl,
            authToken = authToken,
            clientKey = clientKey,
            missingOptionalTables = missingOptionalTables
        )
        pushedChanges += pushedProducts.first
        val newlyPushedMovements = pushedProducts.second

        if (shouldFullReconcile) {
            pullFullReconcile(dao, sessionPrefs, baseUrl, authToken, clientKey, missingOptionalTables)
            sessionPrefs.recordDeltaSyncCursor(
                databaseId = dbTag,
                cursorMs = nowMs,
                fullReconciledAtMs = nowMs
            )
        } else {
            val deltaCount = pullDeltaReconcile(
                dao = dao,
                sessionPrefs = sessionPrefs,
                baseUrl = baseUrl,
                authToken = authToken,
                clientKey = clientKey,
                updatedAfterMs = deltaAfterMs!!,
                missingOptionalTables = missingOptionalTables
            )
            pushedChanges += deltaCount
            sessionPrefs.recordDeltaSyncCursor(
                databaseId = dbTag,
                cursorMs = nowMs,
                fullReconciledAtMs = null
            )
        }

        if (newlyPushedMovements.isNotEmpty()) {
            applyMovementDeltaToRemote(dao, baseUrl, authToken, clientKey, newlyPushedMovements)
        }

        return SyncBridgeResult(
            syncedChanges = pushedChanges,
            missingOptionalTables = missingOptionalTables
        )
    }

    private suspend fun pushDeletes(
        baseUrl: String,
        authToken: String,
        clientKey: String,
        sessionPrefs: SessionPreferences,
        missingOptionalTables: MutableSet<String>
    ): Int {
        var count = 0

        val delProducts = sessionPrefs.getPendingDeletedProducts()
        if (delProducts.isNotEmpty()) {
            PrivateApiClient.deleteByIds(baseUrl, authToken, clientKey, "products", "id", delProducts)
            sessionPrefs.removePendingDeletedProducts(delProducts)
            count += delProducts.size
        }

        val delUsers = sessionPrefs.getPendingDeletedUsers()
        if (delUsers.isNotEmpty()) {
            PrivateApiClient.deleteByIds(baseUrl, authToken, clientKey, "users", "id", delUsers)
            sessionPrefs.removePendingDeletedUsers(delUsers)
            count += delUsers.size
        }

        val delTransactions = sessionPrefs.getPendingDeletedTransactions()
        if (delTransactions.isNotEmpty()) {
            PrivateApiClient.deleteByIds(baseUrl, authToken, clientKey, "transactions", "id_transaksi", delTransactions)
            sessionPrefs.removePendingDeletedTransactions(delTransactions)
            count += delTransactions.size
        }

        val delCustomers = sessionPrefs.getPendingDeletedCustomers()
        if (delCustomers.isNotEmpty()) {
            PrivateApiClient.deleteByIds(baseUrl, authToken, clientKey, "customers", "id", delCustomers)
            sessionPrefs.removePendingDeletedCustomers(delCustomers)
            count += delCustomers.size
        }

        val delCashFlows = sessionPrefs.getPendingDeletedCashFlows()
        if (delCashFlows.isNotEmpty()) {
            PrivateApiClient.deleteByIds(baseUrl, authToken, clientKey, "cash_flows", "id_kas", delCashFlows)
            sessionPrefs.removePendingDeletedCashFlows(delCashFlows)
            count += delCashFlows.size
        }

        val delSuppliers = sessionPrefs.getPendingDeletedSuppliers()
        if (delSuppliers.isNotEmpty()) {
            safeOptionalPush("suppliers", missingOptionalTables) {
                PrivateApiClient.deleteByIds(baseUrl, authToken, clientKey, "suppliers", "id", delSuppliers)
                sessionPrefs.removePendingDeletedSuppliers(delSuppliers)
                count += delSuppliers.size
            }
        }

        val delDiscounts = sessionPrefs.getPendingDeletedDiscounts()
        if (delDiscounts.isNotEmpty()) {
            safeOptionalPush("product_discounts", missingOptionalTables) {
                PrivateApiClient.deleteByIds(baseUrl, authToken, clientKey, "product_discounts", "product_id", delDiscounts)
                sessionPrefs.removePendingDeletedDiscounts(delDiscounts)
                count += delDiscounts.size
            }
        }

        val delVouchers = sessionPrefs.getPendingDeletedVouchers()
        if (delVouchers.isNotEmpty()) {
            safeOptionalPush("promo_vouchers", missingOptionalTables) {
                PrivateApiClient.deleteByIds(baseUrl, authToken, clientKey, "promo_vouchers", "id", delVouchers)
                sessionPrefs.removePendingDeletedVouchers(delVouchers)
                count += delVouchers.size
            }
        }

        val delReturns = sessionPrefs.getPendingDeletedReturns()
        if (delReturns.isNotEmpty()) {
            safeOptionalPush("sales_returns", missingOptionalTables) {
                PrivateApiClient.deleteByIds(baseUrl, authToken, clientKey, "sales_returns", "id", delReturns)
                sessionPrefs.removePendingDeletedReturns(delReturns)
                count += delReturns.size
            }
        }

        return count
    }

    private suspend fun pushPendingEntities(
        dao: KasirDao,
        baseUrl: String,
        authToken: String,
        clientKey: String,
        missingOptionalTables: MutableSet<String>
    ): Pair<Int, List<StockMovementEntity>> {
        var pushedCount = 0

        val pendingUsers = dao.observePendingSyncUsers().first()
        if (pendingUsers.isNotEmpty()) {
            pushedCount += PrivateApiClient.upsertRows(
                baseUrl, authToken, clientKey, "users", pendingUsers.map { userToJson(it) }
            )
            dao.markAllUsersSynced()
        }

        val pendingCustomers = dao.observePendingSyncCustomers().first()
        if (pendingCustomers.isNotEmpty()) {
            pushedCount += PrivateApiClient.upsertRows(
                baseUrl, authToken, clientKey, "customers", pendingCustomers.map { customerToJson(it) }
            )
            dao.markAllCustomersSynced()
        }

        val pendingProducts = dao.observePendingSyncProducts().first()
        if (pendingProducts.isNotEmpty()) {
            pushedCount += PrivateApiClient.upsertRows(
                baseUrl, authToken, clientKey, "products", pendingProducts.map { productToJson(it) }
            )
            dao.markAllProductsSynced()
        }

        val pendingTransactions = dao.observePendingSyncTransactions().first()
        if (pendingTransactions.isNotEmpty()) {
            pushedCount += PrivateApiClient.upsertRows(
                baseUrl, authToken, clientKey, "transactions", pendingTransactions.map { transactionToJson(it) }
            )
            dao.markAllTransactionsSynced()
        }

        val pendingCashFlows = dao.observePendingSyncCashFlows().first()
        if (pendingCashFlows.isNotEmpty()) {
            pushedCount += PrivateApiClient.upsertRows(
                baseUrl, authToken, clientKey, "cash_flows", pendingCashFlows.map { cashFlowToJson(it) }
            )
            dao.markAllCashFlowsSynced()
        }

        val storeSettings = dao.getStoreSettingsOnce()
        if (storeSettings != null && storeSettings.pendingSync) {
            pushedCount += PrivateApiClient.upsertRows(
                baseUrl, authToken, clientKey, "store_settings", listOf(storeSettingsToJson(storeSettings))
            )
            dao.markStoreSettingsSynced()
        }

        val pendingSuppliers = dao.observePendingSyncSuppliers().first()
        if (pendingSuppliers.isNotEmpty()) {
            safeOptionalPush("suppliers", missingOptionalTables) {
                pushedCount += PrivateApiClient.upsertRows(
                    baseUrl, authToken, clientKey, "suppliers", pendingSuppliers.map { supplierToJson(it) }
                )
                dao.insertSuppliers(pendingSuppliers.map { it.copy(pendingSync = false) })
            }
        }

        val pendingMovements = dao.observePendingSyncStockMovements().first()
        var pushedMovements = emptyList<StockMovementEntity>()
        if (pendingMovements.isNotEmpty()) {
            safeOptionalPush("stock_movements", missingOptionalTables) {
                pushedCount += PrivateApiClient.upsertRows(
                    baseUrl, authToken, clientKey, "stock_movements", pendingMovements.map { stockMovementToJson(it) }
                )
                dao.insertStockMovements(pendingMovements.map { it.copy(pendingSync = false) })
                pushedMovements = pendingMovements
            }
        }

        val pendingOpnames = dao.observePendingSyncStockOpnames().first()
        if (pendingOpnames.isNotEmpty()) {
            safeOptionalPush("stock_opname", missingOptionalTables) {
                pushedCount += PrivateApiClient.upsertRows(
                    baseUrl, authToken, clientKey, "stock_opname", pendingOpnames.map { stockOpnameToJson(it) }
                )
                dao.insertStockOpnames(pendingOpnames.map { it.copy(pendingSync = false) })
            }
        }

        val pendingDiscounts = dao.observePendingSyncProductDiscounts().first()
        if (pendingDiscounts.isNotEmpty()) {
            safeOptionalPush("product_discounts", missingOptionalTables) {
                pushedCount += PrivateApiClient.upsertRows(
                    baseUrl, authToken, clientKey, "product_discounts", pendingDiscounts.map { discountToJson(it) }
                )
                dao.insertProductDiscounts(pendingDiscounts.map { it.copy(pendingSync = false) })
            }
        }

        val pendingLogs = dao.observePendingSyncActivityLogs().first()
        if (pendingLogs.isNotEmpty()) {
            safeOptionalPush("activity_logs", missingOptionalTables) {
                pushedCount += PrivateApiClient.upsertRows(
                    baseUrl, authToken, clientKey, "activity_logs", pendingLogs.map { activityLogToJson(it) }
                )
                dao.insertActivityLogs(pendingLogs.map { it.copy(pendingSync = false) })
            }
        }

        val pendingTutup = dao.observePendingSyncTutupKasir().first()
        if (pendingTutup.isNotEmpty()) {
            safeOptionalPush("tutup_kasir", missingOptionalTables) {
                pushedCount += PrivateApiClient.upsertRows(
                    baseUrl, authToken, clientKey, "tutup_kasir", pendingTutup.map { tutupKasirToJson(it) }
                )
                dao.insertTutupKasirList(pendingTutup.map { it.copy(pendingSync = false) })
            }
        }

        val pendingVouchers = dao.observePendingSyncPromoVouchers().first()
        if (pendingVouchers.isNotEmpty()) {
            safeOptionalPush("promo_vouchers", missingOptionalTables) {
                pushedCount += PrivateApiClient.upsertRows(
                    baseUrl, authToken, clientKey, "promo_vouchers", pendingVouchers.map { voucherToJson(it) }
                )
                dao.insertPromoVouchers(pendingVouchers.map { it.copy(pendingSync = false) })
            }
        }

        val pendingReturns = dao.observePendingSyncSalesReturns().first()
        if (pendingReturns.isNotEmpty()) {
            safeOptionalPush("sales_returns", missingOptionalTables) {
                pushedCount += PrivateApiClient.upsertRows(
                    baseUrl, authToken, clientKey, "sales_returns", pendingReturns.map { returnToJson(it) }
                )
                dao.insertSalesReturns(pendingReturns.map { it.copy(pendingSync = false) })
            }
        }

        val pendingCustomItems = dao.getPendingSyncCustomItemsHistoryOnce()
        if (pendingCustomItems.isNotEmpty()) {
            safeOptionalPush("custom_items_history", missingOptionalTables) {
                pushedCount += PrivateApiClient.upsertRows(
                    baseUrl, authToken, clientKey, "custom_items_history", pendingCustomItems.map { customItemToJson(it) }
                )
                dao.insertCustomItemsHistory(pendingCustomItems.map { it.copy(pendingSync = false) })
            }
        }

        return pushedCount to pushedMovements
    }

    private suspend fun applyMovementDeltaToRemote(
        dao: KasirDao,
        baseUrl: String,
        authToken: String,
        clientKey: String,
        movements: List<StockMovementEntity>
    ) {
        val localProducts = dao.getProductsOnce().associateBy { it.id }
        val grouped = movements.filter { it.jenis == "PENJUALAN" || it.jenis == "RETUR" }
            .groupBy { it.productId }
        grouped.forEach { (productId, list) ->
            val p = localProducts[productId] ?: return@forEach
            if (p.stok < 0) return@forEach
            val netDelta = list.sumOf { it.qtyPerubahan }
            if (netDelta != 0) {
                runCatching {
                    PrivateApiClient.adjustProductStock(baseUrl, authToken, clientKey, productId, netDelta)
                }
            }
        }
    }

    private suspend fun pullFullReconcile(
        dao: KasirDao,
        sessionPrefs: SessionPreferences,
        baseUrl: String,
        authToken: String,
        clientKey: String,
        missingOptionalTables: MutableSet<String>
    ) {
        val delUsers = sessionPrefs.getPendingDeletedUsers()
        val existingUsersById = dao.getUsersOnce().associateBy { it.id }
        val remoteUsers = PrivateApiClient.fetchTable(baseUrl, authToken, clientKey, "users")
            .map { jsonToUser(it) }
            .filter { it.id !in delUsers }
            .map { remote ->
                val local = existingUsersById[remote.id]
                val localToken = local?.sessionToken.orEmpty()
                val resolvedPassword = if (remote.password.isNotBlank() && !remote.password.startsWith("$2")) {
                    remote.password
                } else {
                    local?.password?.takeIf { !it.startsWith("$2") }.orEmpty()
                }
                remote.copy(
                    password = resolvedPassword,
                    sessionToken = if (localToken.isNotBlank()) localToken else remote.sessionToken
                )
            }
        if (remoteUsers.isNotEmpty()) {
            dao.replaceAllUsers(remoteUsers)
        }

        val delCust = sessionPrefs.getPendingDeletedCustomers()
        val remoteCust = PrivateApiClient.fetchTable(baseUrl, authToken, clientKey, "customers")
            .map { jsonToCustomer(it) }
            .filter { it.id !in delCust }
        dao.replaceAllCustomers(remoteCust)

        val delProd = sessionPrefs.getPendingDeletedProducts()
        val remoteProd = PrivateApiClient.fetchTable(baseUrl, authToken, clientKey, "products")
            .map { jsonToProduct(it) }
            .filter { it.id !in delProd }
        dao.replaceAllProducts(remoteProd)

        val delTrx = sessionPrefs.getPendingDeletedTransactions()
        val remoteTrx = PrivateApiClient.fetchTable(baseUrl, authToken, clientKey, "transactions")
            .map { jsonToTransaction(it) }
            .filter { it.idTransaksi !in delTrx }
        val items = remoteTrx.flatMap { parseItemsFromJson(it.idTransaksi, it.detailItemJson) }
        dao.replaceAllTransactionsWithItems(remoteTrx, items)

        val delCash = sessionPrefs.getPendingDeletedCashFlows()
        val remoteCash = PrivateApiClient.fetchTable(baseUrl, authToken, clientKey, "cash_flows")
            .map { jsonToCashFlow(it) }
            .filter { it.idKas !in delCash }
        dao.replaceAllCashFlows(remoteCash)

        val remoteStore = PrivateApiClient.fetchTable(baseUrl, authToken, clientKey, "store_settings")
            .firstOrNull()
        if (remoteStore != null) {
            dao.upsertStoreSettings(jsonToStoreSettings(remoteStore))
        }

        safeOptionalPull("suppliers", missingOptionalTables) {
            PrivateApiClient.fetchTable(baseUrl, authToken, clientKey, "suppliers")
        }?.let { rows ->
            val del = sessionPrefs.getPendingDeletedSuppliers()
            dao.replaceAllSuppliers(rows.map { jsonToSupplier(it) }.filter { it.id !in del })
        }

        safeOptionalPull("stock_movements", missingOptionalTables) {
            PrivateApiClient.fetchTable(baseUrl, authToken, clientKey, "stock_movements")
        }?.let { rows ->
            dao.replaceAllStockMovements(rows.map { jsonToStockMovement(it) })
        }

        safeOptionalPull("stock_opname", missingOptionalTables) {
            PrivateApiClient.fetchTable(baseUrl, authToken, clientKey, "stock_opname")
        }?.let { rows ->
            dao.replaceAllStockOpnames(rows.map { jsonToStockOpname(it) })
        }

        safeOptionalPull("product_discounts", missingOptionalTables) {
            PrivateApiClient.fetchTable(baseUrl, authToken, clientKey, "product_discounts")
        }?.let { rows ->
            val del = sessionPrefs.getPendingDeletedDiscounts()
            dao.replaceAllProductDiscounts(rows.map { jsonToDiscount(it) }.filter { it.productId !in del })
        }

        safeOptionalPull("activity_logs", missingOptionalTables) {
            PrivateApiClient.fetchTable(baseUrl, authToken, clientKey, "activity_logs")
        }?.let { rows ->
            dao.replaceAllActivityLogs(rows.map { jsonToActivityLog(it) })
        }

        safeOptionalPull("tutup_kasir", missingOptionalTables) {
            PrivateApiClient.fetchTable(baseUrl, authToken, clientKey, "tutup_kasir")
        }?.let { rows ->
            dao.replaceAllTutupKasir(rows.map { jsonToTutupKasir(it) })
        }

        safeOptionalPull("promo_vouchers", missingOptionalTables) {
            PrivateApiClient.fetchTable(baseUrl, authToken, clientKey, "promo_vouchers")
        }?.let { rows ->
            val del = sessionPrefs.getPendingDeletedVouchers()
            dao.replaceAllPromoVouchers(rows.map { jsonToVoucher(it) }.filter { it.id !in del })
        }

        safeOptionalPull("sales_returns", missingOptionalTables) {
            PrivateApiClient.fetchTable(baseUrl, authToken, clientKey, "sales_returns")
        }?.let { rows ->
            val del = sessionPrefs.getPendingDeletedReturns()
            dao.replaceAllSalesReturns(rows.map { jsonToReturn(it) }.filter { it.id !in del })
        }

        safeOptionalPull("custom_items_history", missingOptionalTables) {
            PrivateApiClient.fetchTable(baseUrl, authToken, clientKey, "custom_items_history")
        }?.let { rows ->
            dao.replaceAllCustomItemsHistory(rows.map { jsonToCustomItem(it) })
        }
    }

    private suspend fun pullDeltaReconcile(
        dao: KasirDao,
        sessionPrefs: SessionPreferences,
        baseUrl: String,
        authToken: String,
        clientKey: String,
        updatedAfterMs: Long,
        missingOptionalTables: MutableSet<String>
    ): Int {
        var applied = 0

        val delCust = sessionPrefs.getPendingDeletedCustomers()
        val deltaCust = PrivateApiClient.fetchTable(baseUrl, authToken, clientKey, "customers", updatedAfterMs)
            .map { jsonToCustomer(it) }
            .filter { it.id !in delCust }
        if (deltaCust.isNotEmpty()) {
            dao.insertCustomers(deltaCust)
            applied += deltaCust.size
        }

        val delProd = sessionPrefs.getPendingDeletedProducts()
        val deltaProd = PrivateApiClient.fetchTable(baseUrl, authToken, clientKey, "products", updatedAfterMs)
            .map { jsonToProduct(it) }
            .filter { it.id !in delProd }
        if (deltaProd.isNotEmpty()) {
            dao.insertProducts(deltaProd)
            applied += deltaProd.size
        }

        val delTrx = sessionPrefs.getPendingDeletedTransactions()
        val deltaTrx = PrivateApiClient.fetchTable(baseUrl, authToken, clientKey, "transactions", updatedAfterMs)
            .map { jsonToTransaction(it) }
            .filter { it.idTransaksi !in delTrx }
        if (deltaTrx.isNotEmpty()) {
            val items = deltaTrx.flatMap { parseItemsFromJson(it.idTransaksi, it.detailItemJson) }
            dao.upsertDeltaTransactionsWithItems(deltaTrx, items)
            applied += deltaTrx.size
        }

        safeOptionalPull("suppliers", missingOptionalTables) {
            PrivateApiClient.fetchTable(baseUrl, authToken, clientKey, "suppliers", updatedAfterMs)
        }?.let { rows ->
            val del = sessionPrefs.getPendingDeletedSuppliers()
            val list = rows.map { jsonToSupplier(it) }.filter { it.id !in del }
            if (list.isNotEmpty()) {
                dao.insertSuppliers(list)
                applied += list.size
            }
        }

        safeOptionalPull("stock_movements", missingOptionalTables) {
            PrivateApiClient.fetchTable(baseUrl, authToken, clientKey, "stock_movements", updatedAfterMs)
        }?.let { rows ->
            val list = rows.map { jsonToStockMovement(it) }
            if (list.isNotEmpty()) {
                dao.insertStockMovements(list)
                applied += list.size
            }
        }

        safeOptionalPull("product_discounts", missingOptionalTables) {
            PrivateApiClient.fetchTable(baseUrl, authToken, clientKey, "product_discounts", updatedAfterMs)
        }?.let { rows ->
            val del = sessionPrefs.getPendingDeletedDiscounts()
            val list = rows.map { jsonToDiscount(it) }.filter { it.productId !in del }
            if (list.isNotEmpty()) {
                dao.insertProductDiscounts(list)
                applied += list.size
            }
        }

        safeOptionalPull("promo_vouchers", missingOptionalTables) {
            PrivateApiClient.fetchTable(baseUrl, authToken, clientKey, "promo_vouchers", updatedAfterMs)
        }?.let { rows ->
            val del = sessionPrefs.getPendingDeletedVouchers()
            val list = rows.map { jsonToVoucher(it) }.filter { it.id !in del }
            if (list.isNotEmpty()) {
                dao.insertPromoVouchers(list)
                applied += list.size
            }
        }

        safeOptionalPull("sales_returns", missingOptionalTables) {
            PrivateApiClient.fetchTable(baseUrl, authToken, clientKey, "sales_returns", updatedAfterMs)
        }?.let { rows ->
            val del = sessionPrefs.getPendingDeletedReturns()
            val list = rows.map { jsonToReturn(it) }.filter { it.id !in del }
            if (list.isNotEmpty()) {
                dao.insertSalesReturns(list)
                applied += list.size
            }
        }

        return applied
    }

    private fun parseItemsFromJson(transactionId: String, rawJson: String): List<TransactionItemEntity> {
        val clean = rawJson.trim()
        if (!clean.startsWith("[")) return emptyList()
        return runCatching {
            val arr = JSONArray(clean)
            List(arr.length()) { idx ->
                val obj = arr.optJSONObject(idx) ?: return@List null
                val hargaJual = obj.optLong("hargaJual", obj.optLong("harga_jual", 0L))
                val qty = obj.optInt("qty", 1)
                TransactionItemEntity(
                    transactionId = transactionId,
                    productId = obj.optString("productId", obj.optString("product_id")),
                    kodeBarcode = obj.optString("kodeBarcode", obj.optString("kode_barcode")),
                    namaProduk = obj.optString("namaProduk", obj.optString("nama_produk")),
                    hargaJual = hargaJual,
                    qty = qty,
                    satuan = obj.optString("satuan", "pcs"),
                    subtotal = hargaJual * qty
                )
            }.filterNotNull()
        }.getOrDefault(emptyList())
    }

    // --- Entity <-> JSON Mappers ---

    private fun userToJson(u: UserEntity) = JSONObject().apply {
        put("id", u.id)
        put("nama", u.nama)
        put("username", u.username)
        if (u.password.isNotBlank() && !u.password.startsWith("$2")) {
            put("password", u.password)
        }
        put("role", u.role)
        put("email", com.example.domain.model.EmailNormalizer.normalizeStrict(u.email).ifBlank { u.email.trim().lowercase() })
        put("foto_url", u.fotoUrl)
        put("no_telepon", u.noTelepon)
        put("token_kasir", u.tokenKasir)
        put("status_akun", u.statusAkun.ifBlank { "ACTIVE" })
        put("active_device_phone", u.activeDevicePhone)
    }

    private fun jsonToUser(j: JSONObject) = UserEntity(
        id = j.optString("id"),
        nama = j.optString("nama"),
        username = j.optString("username"),
        password = j.optString("password"),
        role = j.optString("role", "Kasir"),
        email = j.optString("email").trim().lowercase(),
        fotoUrl = j.optString("foto_url"),
        noTelepon = j.optString("no_telepon").ifBlank { j.optString("phone") },
        tokenKasir = j.optString("token_kasir"),
        statusAkun = j.optString("status_akun").ifBlank { "ACTIVE" },
        activeDevicePhone = j.optString("active_device_phone").let {
            com.example.domain.model.PhoneNormalizer.normalize628(it).ifBlank { it }
        },
        pendingSync = false
    )

    private fun customerToJson(c: CustomerEntity) = JSONObject().apply {
        put("id", c.id)
        put("nama", c.nama)
        put("no_telepon", c.noTelepon)
        put("alamat", c.alamat)
        put("catatan", c.catatan)
        put("total_transaksi", c.totalTransaksi)
        put("total_belanja", c.totalBelanja)
        put("total_hutang", c.totalHutang)
        put("loyalty_points", c.loyaltyPoints)
        put("credit_balance", c.creditBalance)
        put("tier_override", c.tierOverride)
        put("updated_at_ms", c.updatedAtMs)
    }

    private fun jsonToCustomer(j: JSONObject) = CustomerEntity(
        id = j.optString("id"),
        nama = j.optString("nama"),
        noTelepon = j.optString("no_telepon"),
        alamat = j.optString("alamat"),
        catatan = j.optString("catatan"),
        totalTransaksi = j.optInt("total_transaksi", 0),
        totalBelanja = j.optLong("total_belanja", 0L),
        totalHutang = j.optLong("total_hutang", 0L),
        loyaltyPoints = j.optInt("loyalty_points", 0),
        creditBalance = j.optLong("credit_balance", 0L),
        tierOverride = j.optString("tier_override"),
        updatedAtMs = j.optLong("updated_at_ms", 0L),
        pendingSync = false
    )

    private fun productToJson(p: ProductEntity) = JSONObject().apply {
        put("id", p.id)
        put("kode_barcode", p.kodeBarcode)
        put("nama_produk", p.namaProduk)
        put("kategori", p.kategori)
        put("harga_beli", p.hargaBeli)
        put("harga_jual", p.hargaJual)
        put("stok", p.stok)
        put("satuan", p.satuan)
        put("foto_url", p.fotoUrl)
        put("expired_date", p.expiredDate)
        put("updated_at_ms", p.updatedAtMs)
    }

    private fun jsonToProduct(j: JSONObject) = ProductEntity(
        id = j.optString("id"),
        kodeBarcode = j.optString("kode_barcode"),
        namaProduk = j.optString("nama_produk"),
        kategori = j.optString("kategori", "Umum"),
        hargaBeli = j.optLong("harga_beli", 0L),
        hargaJual = j.optLong("harga_jual", 0L),
        stok = j.optInt("stok", 0),
        satuan = j.optString("satuan", "pcs"),
        fotoUrl = j.optString("foto_url"),
        expiredDate = j.optString("expired_date"),
        updatedAtMs = j.optLong("updated_at_ms", 0L),
        pendingSync = false
    )

    private fun transactionToJson(t: TransactionEntity) = JSONObject().apply {
        put("id_transaksi", t.idTransaksi)
        put("tanggal", t.tanggal)
        put("waktu", t.waktu)
        put("kasir", t.kasir)
        put("metode_pesanan", t.metodePesanan)
        put("metode_bayar", t.metodeBayar)
        put("total_harga", t.totalHarga)
        put("bayar", t.bayar)
        put("kembalian", t.kembalian)
        put("status", t.status)
        put("detail_item_json", t.detailItemJson)
        put("customer_id", t.customerId ?: JSONObject.NULL)
        put("updated_at_ms", t.updatedAtMs)
    }

    private fun jsonToTransaction(j: JSONObject) = TransactionEntity(
        idTransaksi = j.optString("id_transaksi"),
        tanggal = j.optString("tanggal"),
        waktu = j.optString("waktu"),
        kasir = j.optString("kasir"),
        metodePesanan = j.optString("metode_pesanan", "Langsung"),
        metodeBayar = j.optString("metode_bayar", "Tunai"),
        totalHarga = j.optLong("total_harga", 0L),
        bayar = j.optLong("bayar", 0L),
        kembalian = j.optLong("kembalian", 0L),
        status = j.optString("status", "Selesai"),
        detailItemJson = j.optString("detail_item_json", "[]"),
        customerId = j.optString("customer_id").takeIf { it.isNotBlank() && it != "null" },
        updatedAtMs = j.optLong("updated_at_ms", 0L),
        pendingSync = false
    )

    private fun cashFlowToJson(c: CashFlowEntity) = JSONObject().apply {
        put("id_kas", c.idKas)
        put("tanggal", c.tanggal)
        put("waktu", c.waktu)
        put("jenis_transaksi", c.jenisTransaksi)
        put("metode", c.metode)
        put("nominal", c.nominal)
        put("keterangan", c.keterangan)
        put("input_oleh", c.inputOleh)
    }

    private fun jsonToCashFlow(j: JSONObject) = CashFlowEntity(
        idKas = j.optString("id_kas"),
        tanggal = j.optString("tanggal"),
        waktu = j.optString("waktu"),
        jenisTransaksi = j.optString("jenis_transaksi"),
        metode = j.optString("metode", "Tunai"),
        nominal = j.optLong("nominal", 0L),
        keterangan = j.optString("keterangan"),
        inputOleh = j.optString("input_oleh"),
        pendingSync = false
    )

    private fun storeSettingsToJson(s: StoreSettingsEntity) = JSONObject().apply {
        put("id", s.id)
        put("nama_warung", s.namaWarung)
        put("alamat", s.alamat)
        put("no_telepon", s.noTelepon)
        put("catatan_struk", s.catatanStruk)
        put("logo_url", s.logoUrl)
        put("printer_modul", s.printerModul)
        put("printer_tipe", s.printerTipe)
        put("kertas_ukuran", s.kertasUkuran)
        put("tampil_alamat", s.tampilAlamat)
        put("tampil_telp", s.tampilTelp)
        put("service_fee_enabled", s.serviceFeeEnabled)
        put("service_fee_name", s.serviceFeeName)
        put("service_fee_type", s.serviceFeeType)
        put("service_fee_value", s.serviceFeeValue)
        put("tax_enabled", s.taxEnabled)
        put("tax_name", s.taxName)
        put("tax_percent", s.taxPercent)
    }

    private fun jsonToStoreSettings(j: JSONObject) = StoreSettingsEntity(
        id = j.optInt("id", 1),
        namaWarung = j.optString("nama_warung", "Kasir KU"),
        alamat = j.optString("alamat"),
        noTelepon = j.optString("no_telepon"),
        catatanStruk = j.optString("catatan_struk", "Terima kasih telah berbelanja!"),
        logoUrl = j.optString("logo_url"),
        printerModul = j.optString("printer_modul", "v1"),
        printerTipe = j.optString("printer_tipe", "Bluetooth"),
        kertasUkuran = j.optString("kertas_ukuran", "58mm"),
        tampilAlamat = j.optBoolean("tampil_alamat", true),
        tampilTelp = j.optBoolean("tampil_telp", true),
        serviceFeeEnabled = j.optBoolean("service_fee_enabled", false),
        serviceFeeName = j.optString("service_fee_name", "Biaya Layanan"),
        serviceFeeType = j.optString("service_fee_type", "NOMINAL"),
        serviceFeeValue = j.optLong("service_fee_value", 0L),
        taxEnabled = j.optBoolean("tax_enabled", false),
        taxName = j.optString("tax_name", "Pajak"),
        taxPercent = j.optDouble("tax_percent", 0.0),
        pendingSync = false
    )

    private fun supplierToJson(s: SupplierEntity) = JSONObject().apply {
        put("id", s.id)
        put("nama", s.nama)
        put("kontak", s.kontak)
        put("no_telepon", s.noTelepon)
        put("alamat", s.alamat)
        put("kategori_pasokan", s.kategoriPasokan)
        put("catatan", s.catatan)
        put("updated_at_ms", s.updatedAtMs)
    }

    private fun jsonToSupplier(j: JSONObject) = SupplierEntity(
        id = j.optString("id"),
        nama = j.optString("nama"),
        kontak = j.optString("kontak"),
        noTelepon = j.optString("no_telepon"),
        alamat = j.optString("alamat"),
        kategoriPasokan = j.optString("kategori_pasokan"),
        catatan = j.optString("catatan"),
        updatedAtMs = j.optLong("updated_at_ms", 0L),
        pendingSync = false
    )

    private fun stockMovementToJson(m: StockMovementEntity) = JSONObject().apply {
        put("id", m.id)
        put("product_id", m.productId)
        put("nama_produk", m.namaProduk)
        put("jenis", m.jenis)
        put("qty_perubahan", m.qtyPerubahan)
        put("stok_sebelum", m.stokSebelum)
        put("stok_sesudah", m.stokSesudah)
        put("harga_satuan", m.hargaSatuan)
        put("supplier_id", m.supplierId)
        put("supplier_nama", m.supplierNama)
        put("no_referensi", m.noReferensi)
        put("catatan", m.catatan)
        put("tanggal", m.tanggal)
        put("waktu", m.waktu)
        put("petugas", m.petugas)
        put("updated_at_ms", m.updatedAtMs)
    }

    private fun jsonToStockMovement(j: JSONObject) = StockMovementEntity(
        id = j.optString("id"),
        productId = j.optString("product_id"),
        namaProduk = j.optString("nama_produk"),
        jenis = j.optString("jenis"),
        qtyPerubahan = j.optInt("qty_perubahan", 0),
        stokSebelum = j.optInt("stok_sebelum", 0),
        stokSesudah = j.optInt("stok_sesudah", 0),
        hargaSatuan = j.optLong("harga_satuan", 0L),
        supplierId = j.optString("supplier_id"),
        supplierNama = j.optString("supplier_nama"),
        noReferensi = j.optString("no_referensi"),
        catatan = j.optString("catatan"),
        tanggal = j.optString("tanggal"),
        waktu = j.optString("waktu"),
        petugas = j.optString("petugas"),
        updatedAtMs = j.optLong("updated_at_ms", 0L),
        pendingSync = false
    )

    private fun stockOpnameToJson(o: StockOpnameEntity) = JSONObject().apply {
        put("id", o.id)
        put("tanggal", o.tanggal)
        put("waktu", o.waktu)
        put("product_id", o.productId)
        put("nama_produk", o.namaProduk)
        put("stok_sistem", o.stokSistem)
        put("stok_fisik", o.stokFisik)
        put("selisih", o.selisih)
        put("nilai_selisih", o.nilaiSelisih)
        put("catatan", o.catatan)
        put("petugas", o.petugas)
    }

    private fun jsonToStockOpname(j: JSONObject) = StockOpnameEntity(
        id = j.optString("id"),
        tanggal = j.optString("tanggal"),
        waktu = j.optString("waktu"),
        productId = j.optString("product_id"),
        namaProduk = j.optString("nama_produk"),
        stokSistem = j.optInt("stok_sistem", 0),
        stokFisik = j.optInt("stok_fisik", 0),
        selisih = j.optInt("selisih", 0),
        nilaiSelisih = j.optLong("nilai_selisih", 0L),
        catatan = j.optString("catatan"),
        petugas = j.optString("petugas"),
        pendingSync = false
    )

    private fun discountToJson(d: ProductDiscountEntity) = JSONObject().apply {
        put("product_id", d.productId)
        put("product_name", d.productName)
        put("discount_type", d.discountType)
        put("discount_value", d.discountValue)
        put("active", d.active)
        put("updated_at_ms", d.updatedAtMs)
    }

    private fun jsonToDiscount(j: JSONObject) = ProductDiscountEntity(
        productId = j.optString("product_id"),
        productName = j.optString("product_name"),
        discountType = j.optString("discount_type", "PERCENT"),
        discountValue = j.optLong("discount_value", 0L),
        active = j.optBoolean("active", true),
        updatedAtMs = j.optLong("updated_at_ms", 0L),
        pendingSync = false
    )

    private fun activityLogToJson(a: ActivityLogEntity) = JSONObject().apply {
        put("id", a.id)
        put("user_id", a.userId)
        put("user_name", a.userName)
        put("user_role", a.userRole)
        put("category", a.category)
        put("action_title", a.actionTitle)
        put("description", a.description)
        put("tanggal", a.tanggal)
        put("waktu", a.waktu)
        put("created_at_ms", a.createdAtMs)
    }

    private fun jsonToActivityLog(j: JSONObject) = ActivityLogEntity(
        id = j.optString("id"),
        userId = j.optString("user_id"),
        userName = j.optString("user_name"),
        userRole = j.optString("user_role"),
        category = j.optString("category"),
        actionTitle = j.optString("action_title"),
        description = j.optString("description"),
        tanggal = j.optString("tanggal"),
        waktu = j.optString("waktu"),
        createdAtMs = j.optLong("created_at_ms", 0L),
        pendingSync = false
    )

    private fun tutupKasirToJson(r: TutupKasirEntity) = JSONObject().apply {
        put("id", r.id)
        put("tanggal", r.tanggal)
        put("waktu", r.waktu)
        put("kasir", r.kasir)
        put("modal_awal", r.modalAwal)
        put("penjualan_tunai", r.penjualanTunai)
        put("penjualan_non_tunai", r.penjualanNonTunai)
        put("kas_masuk_tunai", r.kasMasukTunai)
        put("kas_keluar_tunai", r.kasKeluarTunai)
        put("kas_seharusnya", r.kasSeharusnya)
        put("kas_fisik", r.kasFisik)
        put("selisih", r.selisih)
        put("total_transaksi", r.totalTransaksi)
        put("catatan", r.catatan)
        put("created_at_ms", r.createdAtMs)
    }

    private fun jsonToTutupKasir(j: JSONObject) = TutupKasirEntity(
        id = j.optString("id"),
        tanggal = j.optString("tanggal"),
        waktu = j.optString("waktu"),
        kasir = j.optString("kasir"),
        modalAwal = j.optLong("modal_awal", 0L),
        penjualanTunai = j.optLong("penjualan_tunai", 0L),
        penjualanNonTunai = j.optLong("penjualan_non_tunai", 0L),
        kasMasukTunai = j.optLong("kas_masuk_tunai", 0L),
        kasKeluarTunai = j.optLong("kas_keluar_tunai", 0L),
        kasSeharusnya = j.optLong("kas_seharusnya", 0L),
        kasFisik = j.optLong("kas_fisik", 0L),
        selisih = j.optLong("selisih", 0L),
        totalTransaksi = j.optInt("total_transaksi", 0),
        catatan = j.optString("catatan"),
        createdAtMs = j.optLong("created_at_ms", 0L),
        pendingSync = false
    )

    private fun voucherToJson(v: PromoVoucherEntity) = JSONObject().apply {
        put("id", v.id)
        put("code", v.code)
        put("name", v.name)
        put("discount_type", v.discountType)
        put("discount_value", v.discountValue)
        put("min_purchase", v.minPurchase)
        put("max_discount", v.maxDiscount)
        put("quota", v.quota)
        put("used_count", v.usedCount)
        put("expiry_date", v.expiryDate)
        put("min_tier", v.minTier)
        put("active", v.active)
        put("updated_at_ms", v.updatedAtMs)
    }

    private fun jsonToVoucher(j: JSONObject) = PromoVoucherEntity(
        id = j.optString("id"),
        code = j.optString("code"),
        name = j.optString("name"),
        discountType = j.optString("discount_type", "PERCENT"),
        discountValue = j.optLong("discount_value", 0L),
        minPurchase = j.optLong("min_purchase", 0L),
        maxDiscount = j.optLong("max_discount", 0L),
        quota = j.optInt("quota", 0),
        usedCount = j.optInt("used_count", 0),
        expiryDate = j.optString("expiry_date"),
        minTier = j.optString("min_tier", "REGULER"),
        active = j.optBoolean("active", true),
        updatedAtMs = j.optLong("updated_at_ms", 0L),
        pendingSync = false
    )

    private fun returnToJson(r: SalesReturnEntity) = JSONObject().apply {
        put("id", r.id)
        put("transaction_id", r.transactionId)
        put("customer_id", r.customerId ?: JSONObject.NULL)
        put("customer_name", r.customerName)
        put("customer_phone", r.customerPhone)
        put("tanggal", r.tanggal)
        put("waktu", r.waktu)
        put("kasir", r.kasir)
        put("resolution_mode", r.resolutionMode)
        put("payment_method", r.paymentMethod)
        put("alasan", r.alasan)
        put("catatan", r.catatan)
        put("returned_items_json", r.returnedItemsJson)
        put("exchange_items_json", r.exchangeItemsJson)
        put("total_return_value", r.totalReturnValue)
        put("total_exchange_value", r.totalExchangeValue)
        put("net_adjustment_amount", r.netAdjustmentAmount)
        put("stock_restored_count", r.stockRestoredCount)
        put("created_at_ms", r.createdAtMs)
        put("updated_at_ms", r.updatedAtMs)
    }

    private fun jsonToReturn(j: JSONObject) = SalesReturnEntity(
        id = j.optString("id"),
        transactionId = j.optString("transaction_id"),
        customerId = j.optString("customer_id").takeIf { it.isNotBlank() && it != "null" },
        customerName = j.optString("customer_name"),
        customerPhone = j.optString("customer_phone"),
        tanggal = j.optString("tanggal"),
        waktu = j.optString("waktu"),
        kasir = j.optString("kasir"),
        resolutionMode = j.optString("resolution_mode", ReturnResolutionMode.REFUND_CASH.name),
        paymentMethod = j.optString("payment_method", "Tunai"),
        alasan = j.optString("alasan"),
        catatan = j.optString("catatan"),
        returnedItemsJson = j.optString("returned_items_json", "[]"),
        exchangeItemsJson = j.optString("exchange_items_json", "[]"),
        totalReturnValue = j.optLong("total_return_value", 0L),
        totalExchangeValue = j.optLong("total_exchange_value", 0L),
        netAdjustmentAmount = j.optLong("net_adjustment_amount", 0L),
        stockRestoredCount = j.optInt("stock_restored_count", 0),
        createdAtMs = j.optLong("created_at_ms", 0L),
        updatedAtMs = j.optLong("updated_at_ms", 0L),
        pendingSync = false
    )

    private fun customItemToJson(c: CustomItemHistoryEntity) = JSONObject().apply {
        put("id", c.id)
        put("nama_produk", c.namaProduk)
        put("satuan", c.satuan)
        put("harga_terakhir", c.hargaTerakhir)
        put("usage_count", c.usageCount)
        put("last_used_at_ms", c.lastUsedAtMs)
    }

    private fun jsonToCustomItem(j: JSONObject) = CustomItemHistoryEntity(
        id = j.optString("id"),
        namaProduk = j.optString("nama_produk"),
        satuan = j.optString("satuan", "pcs"),
        hargaTerakhir = j.optLong("harga_terakhir", 0L),
        usageCount = j.optInt("usage_count", 1),
        lastUsedAtMs = j.optLong("last_used_at_ms", 0L),
        pendingSync = false
    )
}
