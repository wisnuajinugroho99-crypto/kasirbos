package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface KasirDao {

    // Users
    @Query("SELECT * FROM users ORDER BY role DESC, nama ASC")
    fun observeUsers(): Flow<List<UserEntity>>

    @Query("SELECT * FROM users")
    suspend fun getUsersOnce(): List<UserEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUser(user: UserEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUsers(users: List<UserEntity>)

    @Query("SELECT * FROM users WHERE id = :id LIMIT 1")
    suspend fun getUserById(id: String): UserEntity?

    @Query("SELECT * FROM users WHERE pendingSync = 1")
    fun observePendingSyncUsers(): Flow<List<UserEntity>>

    @Query("UPDATE users SET pendingSync = 0 WHERE pendingSync = 1")
    suspend fun markAllUsersSynced()

    @Query("DELETE FROM users WHERE id = :id")
    suspend fun deleteUserById(id: String)

    @Query("DELETE FROM users")
    suspend fun clearUsers()

    @Transaction
    suspend fun replaceAllUsers(users: List<UserEntity>) {
        clearUsers()
        if (users.isNotEmpty()) insertUsers(users)
    }

    // Customers (Offline-First Local Persistence)
    @Query("SELECT * FROM customers ORDER BY nama ASC")
    fun observeCustomers(): Flow<List<CustomerEntity>>

    @Query(
        "SELECT * FROM customers WHERE nama LIKE '%' || :query || '%' OR noTelepon LIKE '%' || :query || '%' ORDER BY nama ASC"
    )
    fun searchCustomers(query: String): Flow<List<CustomerEntity>>

    @Query("SELECT * FROM customers WHERE totalHutang > 0 ORDER BY totalHutang DESC, nama ASC")
    fun observeDebtCustomers(): Flow<List<CustomerEntity>>

    @Query("SELECT * FROM customers WHERE pendingSync = 1")
    fun observePendingSyncCustomers(): Flow<List<CustomerEntity>>

    @Query("SELECT * FROM customers ORDER BY nama ASC")
    suspend fun getCustomersOnce(): List<CustomerEntity>

    @Query("SELECT * FROM customers WHERE id = :id LIMIT 1")
    suspend fun getCustomerById(id: String): CustomerEntity?

    @Query("SELECT * FROM customers WHERE noTelepon = :phone AND noTelepon != '' LIMIT 1")
    suspend fun getCustomerByPhone(phone: String): CustomerEntity?

    @Query("SELECT * FROM customers WHERE LOWER(nama) = LOWER(:name) LIMIT 1")
    suspend fun getCustomerByName(name: String): CustomerEntity?

    @Upsert
    suspend fun upsertCustomer(customer: CustomerEntity)

    @Upsert
    suspend fun insertCustomers(customers: List<CustomerEntity>)

    @Query("UPDATE customers SET pendingSync = 0 WHERE pendingSync = 1")
    suspend fun markAllCustomersSynced()

    @Query("DELETE FROM customers WHERE id = :id")
    suspend fun deleteCustomerById(id: String)

    @Query("DELETE FROM customers WHERE id IN (:ids)")
    suspend fun deleteCustomersByIds(ids: List<String>)

    @Query("DELETE FROM customers")
    suspend fun clearCustomers()

    @Transaction
    suspend fun replaceAllCustomers(customers: List<CustomerEntity>) {
        if (customers.isEmpty()) {
            clearCustomers()
            return
        }
        val keepIds = customers.mapTo(HashSet(customers.size)) { it.id }
        val obsoleteIds = getCustomersOnce().map { it.id }.filterNot { it in keepIds }
        obsoleteIds.chunked(500).forEach { deleteCustomersByIds(it) }
        insertCustomers(customers)
    }

    // Products
    @Query("SELECT * FROM products ORDER BY namaProduk ASC")
    fun observeProducts(): Flow<List<ProductEntity>>

    @Query("SELECT * FROM products WHERE kategori = :category ORDER BY namaProduk ASC")
    fun observeProductsByCategory(category: String): Flow<List<ProductEntity>>

    @Query(
        "SELECT * FROM products WHERE namaProduk LIKE '%' || :query || '%' OR kodeBarcode LIKE '%' || :query || '%' ORDER BY namaProduk ASC"
    )
    fun searchProducts(query: String): Flow<List<ProductEntity>>

    @Query("SELECT * FROM products WHERE stok <= :threshold ORDER BY stok ASC, namaProduk ASC")
    fun observeLowStockProducts(threshold: Int = 5): Flow<List<ProductEntity>>

    @Query("SELECT * FROM products WHERE pendingSync = 1")
    fun observePendingSyncProducts(): Flow<List<ProductEntity>>

    @Query("SELECT * FROM products")
    suspend fun getProductsOnce(): List<ProductEntity>

    @Query("SELECT * FROM products WHERE id = :id LIMIT 1")
    suspend fun getProductById(id: String): ProductEntity?

    @Query("SELECT * FROM products WHERE kodeBarcode = :barcode LIMIT 1")
    suspend fun getProductByBarcode(barcode: String): ProductEntity?

    @Upsert
    suspend fun upsertProduct(product: ProductEntity)

    @Upsert
    suspend fun insertProducts(products: List<ProductEntity>)

    @Query(
        "UPDATE products SET stok = :newStock, updatedAtMs = :updatedAtMs, pendingSync = :pendingSync WHERE id = :productId"
    )
    suspend fun updateProductStock(
        productId: String,
        newStock: Int,
        updatedAtMs: Long = System.currentTimeMillis(),
        pendingSync: Boolean = true
    )

    @Query("UPDATE products SET pendingSync = 0 WHERE pendingSync = 1")
    suspend fun markAllProductsSynced()

    @Query("DELETE FROM products WHERE id = :id")
    suspend fun deleteProductById(id: String)

    @Query("DELETE FROM products WHERE id IN (:ids)")
    suspend fun deleteProductsByIds(ids: List<String>)

    @Query("DELETE FROM products")
    suspend fun clearProducts()

    @Transaction
    suspend fun replaceAllProducts(products: List<ProductEntity>) {
        if (products.isEmpty()) {
            clearProducts()
            return
        }
        val keepIds = products.mapTo(HashSet(products.size)) { it.id }
        val obsoleteIds = getProductsOnce().map { it.id }.filterNot { it in keepIds }
        obsoleteIds.chunked(500).forEach { deleteProductsByIds(it) }
        insertProducts(products)
    }

    // Transactions & Line Items
    @Query("SELECT * FROM transactions ORDER BY tanggal DESC, waktu DESC, idTransaksi DESC")
    fun observeTransactions(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE status = :status ORDER BY tanggal DESC, waktu DESC, idTransaksi DESC")
    fun observeTransactionsByStatus(status: String): Flow<List<TransactionEntity>>

    @Query(
        "SELECT * FROM transactions WHERE tanggal BETWEEN :startDate AND :endDate ORDER BY tanggal DESC, waktu DESC, idTransaksi DESC"
    )
    fun observeTransactionsByDateRange(startDate: String, endDate: String): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE customerId = :customerId ORDER BY tanggal DESC, waktu DESC")
    fun observeTransactionsByCustomer(customerId: String): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE pendingSync = 1")
    fun observePendingSyncTransactions(): Flow<List<TransactionEntity>>

    @Transaction
    @Query("SELECT * FROM transactions ORDER BY tanggal DESC, waktu DESC, idTransaksi DESC")
    fun observeTransactionsWithItems(): Flow<List<TransactionWithItems>>

    @Transaction
    @Query("SELECT * FROM transactions WHERE idTransaksi = :id LIMIT 1")
    suspend fun getTransactionWithItems(id: String): TransactionWithItems?

    @Query("SELECT * FROM transactions ORDER BY tanggal DESC, waktu DESC")
    suspend fun getTransactionsOnce(): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE idTransaksi = :id LIMIT 1")
    suspend fun getTransactionById(id: String): TransactionEntity?

    @Upsert
    suspend fun upsertTransaction(transaction: TransactionEntity)

    @Upsert
    suspend fun insertTransactions(transactions: List<TransactionEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransactionItems(items: List<TransactionItemEntity>)

    @Query("DELETE FROM transaction_items WHERE transactionId = :transactionId")
    suspend fun deleteTransactionItems(transactionId: String)

    @Transaction
    suspend fun saveTransactionWithItems(
        transaction: TransactionEntity,
        items: List<TransactionItemEntity>
    ) {
        upsertTransaction(transaction)
        deleteTransactionItems(transaction.idTransaksi)
        if (items.isNotEmpty()) {
            insertTransactionItems(items)
        }
    }

    @Query("UPDATE transactions SET pendingSync = 0 WHERE pendingSync = 1")
    suspend fun markAllTransactionsSynced()

    @Query("DELETE FROM transactions WHERE idTransaksi = :id")
    suspend fun deleteTransactionById(id: String)

    @Query("DELETE FROM transactions WHERE idTransaksi IN (:ids)")
    suspend fun deleteTransactionsByIds(ids: List<String>)

    @Query(
        "DELETE FROM transactions WHERE pendingSync = 0 AND status NOT IN ('Pending', 'Hutang') AND tanggal != '' AND tanggal < :cutoffDate"
    )
    suspend fun pruneOldSyncedTransactions(cutoffDate: String): Int

    @Query("DELETE FROM transactions")
    suspend fun clearTransactions()

    @Query("DELETE FROM transaction_items")
    suspend fun clearAllTransactionItems()

    @Transaction
    suspend fun replaceAllTransactionsWithItems(
        transactions: List<TransactionEntity>,
        items: List<TransactionItemEntity>
    ) {
        if (transactions.isEmpty()) {
            clearTransactions()
            return
        }
        val keepIds = transactions.mapTo(HashSet(transactions.size)) { it.idTransaksi }
        val obsoleteIds = getTransactionsOnce().map { it.idTransaksi }.filterNot { it in keepIds }
        obsoleteIds.chunked(500).forEach { deleteTransactionsByIds(it) }
        insertTransactions(transactions)
        clearAllTransactionItems()
        if (items.isNotEmpty()) {
            insertTransactionItems(items)
        }
    }

    @Transaction
    suspend fun upsertDeltaTransactionsWithItems(
        transactions: List<TransactionEntity>,
        items: List<TransactionItemEntity>
    ) {
        if (transactions.isEmpty()) return
        insertTransactions(transactions)
        transactions.forEach { deleteTransactionItems(it.idTransaksi) }
        if (items.isNotEmpty()) {
            insertTransactionItems(items)
        }
    }

    // Cash Flows
    @Query("SELECT * FROM cash_flows ORDER BY tanggal DESC, waktu DESC, idKas DESC")
    fun observeCashFlows(): Flow<List<CashFlowEntity>>

    @Query("SELECT * FROM cash_flows WHERE pendingSync = 1")
    fun observePendingSyncCashFlows(): Flow<List<CashFlowEntity>>

    @Query("SELECT * FROM cash_flows ORDER BY tanggal DESC, waktu DESC")
    suspend fun getCashFlowsOnce(): List<CashFlowEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCashFlow(cashFlow: CashFlowEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCashFlows(cashFlows: List<CashFlowEntity>)

    @Query("UPDATE cash_flows SET pendingSync = 0 WHERE pendingSync = 1")
    suspend fun markAllCashFlowsSynced()

    @Query("DELETE FROM cash_flows WHERE idKas = :id")
    suspend fun deleteCashFlowById(id: String)

    @Query("DELETE FROM cash_flows WHERE idKas IN (:ids)")
    suspend fun deleteCashFlowsByIds(ids: List<String>)

    @Query("DELETE FROM cash_flows")
    suspend fun clearCashFlows()

    @Transaction
    suspend fun replaceAllCashFlows(cashFlows: List<CashFlowEntity>) {
        clearCashFlows()
        if (cashFlows.isNotEmpty()) insertCashFlows(cashFlows)
    }

    // Store Settings
    @Query("SELECT * FROM store_settings WHERE id = 1 LIMIT 1")
    fun observeStoreSettings(): Flow<StoreSettingsEntity?>

    @Query("SELECT * FROM store_settings WHERE id = 1 LIMIT 1")
    suspend fun getStoreSettingsOnce(): StoreSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStoreSettings(settings: StoreSettingsEntity)

    @Query("UPDATE store_settings SET pendingSync = 0 WHERE pendingSync = 1")
    suspend fun markStoreSettingsSynced()

    @Query("DELETE FROM store_settings")
    suspend fun clearStoreSettings()

    // Suppliers (Gudang)
    @Query("SELECT * FROM suppliers ORDER BY nama ASC")
    fun observeSuppliers(): Flow<List<SupplierEntity>>

    @Query("SELECT * FROM suppliers WHERE pendingSync = 1")
    fun observePendingSyncSuppliers(): Flow<List<SupplierEntity>>

    @Query("SELECT * FROM suppliers ORDER BY nama ASC")
    suspend fun getSuppliersOnce(): List<SupplierEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSupplier(supplier: SupplierEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSuppliers(suppliers: List<SupplierEntity>)

    @Query("DELETE FROM suppliers WHERE id = :id")
    suspend fun deleteSupplierById(id: String)

    @Query("DELETE FROM suppliers")
    suspend fun clearSuppliers()

    @Transaction
    suspend fun replaceAllSuppliers(suppliers: List<SupplierEntity>) {
        clearSuppliers()
        if (suppliers.isNotEmpty()) insertSuppliers(suppliers)
    }

    // Stock Movements (Kartu Stok Gudang)
    @Query("SELECT * FROM stock_movements ORDER BY tanggal DESC, waktu DESC, updatedAtMs DESC")
    fun observeStockMovements(): Flow<List<StockMovementEntity>>

    @Query("SELECT * FROM stock_movements WHERE pendingSync = 1")
    fun observePendingSyncStockMovements(): Flow<List<StockMovementEntity>>

    @Query("SELECT * FROM stock_movements ORDER BY tanggal DESC, waktu DESC, updatedAtMs DESC")
    suspend fun getStockMovementsOnce(): List<StockMovementEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStockMovement(movement: StockMovementEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStockMovements(movements: List<StockMovementEntity>)

    @Query("DELETE FROM stock_movements")
    suspend fun clearStockMovements()

    @Transaction
    suspend fun replaceAllStockMovements(movements: List<StockMovementEntity>) {
        clearStockMovements()
        if (movements.isNotEmpty()) insertStockMovements(movements)
    }

    // Stock Opname
    @Query("SELECT * FROM stock_opname ORDER BY tanggal DESC, waktu DESC")
    fun observeStockOpnames(): Flow<List<StockOpnameEntity>>

    @Query("SELECT * FROM stock_opname WHERE pendingSync = 1")
    fun observePendingSyncStockOpnames(): Flow<List<StockOpnameEntity>>

    @Query("SELECT * FROM stock_opname ORDER BY tanggal DESC, waktu DESC")
    suspend fun getStockOpnamesOnce(): List<StockOpnameEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStockOpname(opname: StockOpnameEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStockOpnames(opnames: List<StockOpnameEntity>)

    @Query("DELETE FROM stock_opname")
    suspend fun clearStockOpnames()

    @Transaction
    suspend fun replaceAllStockOpnames(opnames: List<StockOpnameEntity>) {
        clearStockOpnames()
        if (opnames.isNotEmpty()) insertStockOpnames(opnames)
    }

    // Product Discounts
    @Query("SELECT * FROM product_discounts ORDER BY productName ASC")
    fun observeProductDiscounts(): Flow<List<ProductDiscountEntity>>

    @Query("SELECT * FROM product_discounts WHERE pendingSync = 1")
    fun observePendingSyncProductDiscounts(): Flow<List<ProductDiscountEntity>>

    @Query("SELECT * FROM product_discounts ORDER BY productName ASC")
    suspend fun getProductDiscountsOnce(): List<ProductDiscountEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProductDiscount(discount: ProductDiscountEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProductDiscounts(discounts: List<ProductDiscountEntity>)

    @Query("DELETE FROM product_discounts WHERE productId = :productId")
    suspend fun deleteProductDiscountByProductId(productId: String)

    @Query("DELETE FROM product_discounts")
    suspend fun clearProductDiscounts()

    @Transaction
    suspend fun replaceAllProductDiscounts(discounts: List<ProductDiscountEntity>) {
        clearProductDiscounts()
        if (discounts.isNotEmpty()) insertProductDiscounts(discounts)
    }

    // Employee Activity Logs
    @Query("SELECT * FROM activity_logs ORDER BY createdAtMs DESC")
    fun observeActivityLogs(): Flow<List<ActivityLogEntity>>

    @Query("SELECT * FROM activity_logs WHERE pendingSync = 1")
    fun observePendingSyncActivityLogs(): Flow<List<ActivityLogEntity>>

    @Query("SELECT * FROM activity_logs ORDER BY createdAtMs DESC LIMIT 500")
    suspend fun getActivityLogsOnce(): List<ActivityLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertActivityLog(log: ActivityLogEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertActivityLogs(logs: List<ActivityLogEntity>)

    @Query("DELETE FROM activity_logs")
    suspend fun clearActivityLogs()

    @Transaction
    suspend fun replaceAllActivityLogs(logs: List<ActivityLogEntity>) {
        clearActivityLogs()
        if (logs.isNotEmpty()) insertActivityLogs(logs)
    }

    // Tutup Kasir (Shift Closing History)
    @Query("SELECT * FROM tutup_kasir ORDER BY createdAtMs DESC")
    fun observeTutupKasir(): Flow<List<TutupKasirEntity>>

    @Query("SELECT * FROM tutup_kasir WHERE pendingSync = 1")
    fun observePendingSyncTutupKasir(): Flow<List<TutupKasirEntity>>

    @Query("SELECT * FROM tutup_kasir ORDER BY createdAtMs DESC LIMIT 300")
    suspend fun getTutupKasirOnce(): List<TutupKasirEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTutupKasir(record: TutupKasirEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTutupKasirList(records: List<TutupKasirEntity>)

    @Query("DELETE FROM tutup_kasir")
    suspend fun clearTutupKasir()

    @Transaction
    suspend fun replaceAllTutupKasir(records: List<TutupKasirEntity>) {
        clearTutupKasir()
        if (records.isNotEmpty()) insertTutupKasirList(records)
    }

    // Promo Vouchers (Loyalty & Kupon)
    @Query("SELECT * FROM promo_vouchers ORDER BY active DESC, updatedAtMs DESC, code ASC")
    fun observePromoVouchers(): Flow<List<PromoVoucherEntity>>

    @Query("SELECT * FROM promo_vouchers WHERE pendingSync = 1")
    fun observePendingSyncPromoVouchers(): Flow<List<PromoVoucherEntity>>

    @Query("SELECT * FROM promo_vouchers ORDER BY code ASC")
    suspend fun getPromoVouchersOnce(): List<PromoVoucherEntity>

    @Query("SELECT * FROM promo_vouchers WHERE UPPER(code) = UPPER(:code) LIMIT 1")
    suspend fun getPromoVoucherByCode(code: String): PromoVoucherEntity?

    @Upsert
    suspend fun upsertPromoVoucher(voucher: PromoVoucherEntity)

    @Upsert
    suspend fun insertPromoVouchers(vouchers: List<PromoVoucherEntity>)

    @Query("DELETE FROM promo_vouchers WHERE id = :id")
    suspend fun deletePromoVoucherById(id: String)

    @Query("DELETE FROM promo_vouchers")
    suspend fun clearPromoVouchers()

    @Transaction
    suspend fun replaceAllPromoVouchers(vouchers: List<PromoVoucherEntity>) {
        clearPromoVouchers()
        if (vouchers.isNotEmpty()) insertPromoVouchers(vouchers)
    }

    // Sales Returns (Retur Penjualan)
    @Query("SELECT * FROM sales_returns ORDER BY createdAtMs DESC, tanggal DESC, waktu DESC")
    fun observeSalesReturns(): Flow<List<SalesReturnEntity>>

    @Query("SELECT * FROM sales_returns WHERE pendingSync = 1")
    fun observePendingSyncSalesReturns(): Flow<List<SalesReturnEntity>>

    @Query("SELECT * FROM sales_returns ORDER BY createdAtMs DESC")
    suspend fun getSalesReturnsOnce(): List<SalesReturnEntity>

    @Query("SELECT * FROM sales_returns WHERE transactionId = :transactionId")
    suspend fun getSalesReturnsByTransactionId(transactionId: String): List<SalesReturnEntity>

    @Upsert
    suspend fun upsertSalesReturn(record: SalesReturnEntity)

    @Upsert
    suspend fun insertSalesReturns(records: List<SalesReturnEntity>)

    @Query("DELETE FROM sales_returns WHERE id = :id")
    suspend fun deleteSalesReturnById(id: String)

    @Query("DELETE FROM sales_returns")
    suspend fun clearSalesReturns()

    @Transaction
    suspend fun replaceAllSalesReturns(records: List<SalesReturnEntity>) {
        clearSalesReturns()
        if (records.isNotEmpty()) insertSalesReturns(records)
    }

    @Query("UPDATE users SET pendingSync = 1 WHERE id != 'USR-OWNER' OR (nama != '' AND LOWER(nama) != 'owner')")
    suspend fun markCustomUsersPendingSync()

    @Query("UPDATE customers SET pendingSync = 1")
    suspend fun markAllCustomersPendingSync()

    @Query("UPDATE products SET pendingSync = 1")
    suspend fun markAllProductsPendingSync()

    @Query("UPDATE transactions SET pendingSync = 1")
    suspend fun markAllTransactionsPendingSync()

    @Query("UPDATE cash_flows SET pendingSync = 1")
    suspend fun markAllCashFlowsPendingSync()

    @Query("UPDATE store_settings SET pendingSync = 1 WHERE namaWarung != 'Kasir KU' OR alamat != '' OR noTelepon != '' OR logoUrl != ''")
    suspend fun markCustomizedStoreSettingsPendingSync()

    @Query("UPDATE suppliers SET pendingSync = 1")
    suspend fun markAllSuppliersPendingSync()

    @Query("UPDATE stock_movements SET pendingSync = 1")
    suspend fun markAllStockMovementsPendingSync()

    @Query("UPDATE stock_opname SET pendingSync = 1")
    suspend fun markAllStockOpnamesPendingSync()

    @Query("UPDATE product_discounts SET pendingSync = 1")
    suspend fun markAllProductDiscountsPendingSync()

    @Query("UPDATE activity_logs SET pendingSync = 1")
    suspend fun markAllActivityLogsPendingSync()

    @Query("UPDATE tutup_kasir SET pendingSync = 1")
    suspend fun markAllTutupKasirPendingSync()

    @Query("UPDATE promo_vouchers SET pendingSync = 1")
    suspend fun markAllPromoVouchersPendingSync()

    @Query("UPDATE sales_returns SET pendingSync = 1")
    suspend fun markAllSalesReturnsPendingSync()

    // Custom Items History (Mode Custom Autocomplete)
    @Query("SELECT * FROM custom_items_history ORDER BY usageCount DESC, lastUsedAtMs DESC")
    fun observeCustomItemsHistory(): Flow<List<CustomItemHistoryEntity>>

    @Query("SELECT * FROM custom_items_history ORDER BY usageCount DESC, lastUsedAtMs DESC")
    suspend fun getCustomItemsHistoryOnce(): List<CustomItemHistoryEntity>

    @Query("SELECT * FROM custom_items_history WHERE pendingSync = 1")
    suspend fun getPendingSyncCustomItemsHistoryOnce(): List<CustomItemHistoryEntity>

    @Upsert
    suspend fun upsertCustomItemHistory(item: CustomItemHistoryEntity)

    @Upsert
    suspend fun insertCustomItemsHistory(items: List<CustomItemHistoryEntity>)

    @Query("DELETE FROM custom_items_history")
    suspend fun clearCustomItemsHistory()

    @Transaction
    suspend fun replaceAllCustomItemsHistory(items: List<CustomItemHistoryEntity>) {
        clearCustomItemsHistory()
        if (items.isNotEmpty()) insertCustomItemsHistory(items)
    }

    @Query("UPDATE custom_items_history SET pendingSync = 1")
    suspend fun markAllCustomItemHistoryPendingSync()

    @Transaction
    suspend fun markAllLocalBusinessDataPendingSync() {
        markCustomUsersPendingSync()
        markAllCustomersPendingSync()
        markAllProductsPendingSync()
        markAllTransactionsPendingSync()
        markAllCashFlowsPendingSync()
        markCustomizedStoreSettingsPendingSync()
        markAllSuppliersPendingSync()
        markAllStockMovementsPendingSync()
        markAllStockOpnamesPendingSync()
        markAllProductDiscountsPendingSync()
        markAllActivityLogsPendingSync()
        markAllTutupKasirPendingSync()
        markAllPromoVouchersPendingSync()
        markAllSalesReturnsPendingSync()
        markAllCustomItemHistoryPendingSync()
    }

    // Cashier Devices (1 Email = 1 Device Phone)
    @Query("SELECT * FROM cashier_devices ORDER BY lastSeen DESC")
    fun observeCashierDevices(): Flow<List<CashierDeviceEntity>>

    @Query("SELECT * FROM cashier_devices ORDER BY lastSeen DESC")
    suspend fun getCashierDevicesOnce(): List<CashierDeviceEntity>

    @Query("SELECT * FROM cashier_devices WHERE devicePhone = :phone LIMIT 1")
    suspend fun getCashierDeviceByPhone(phone: String): CashierDeviceEntity?

    @Query("SELECT * FROM cashier_devices WHERE LOWER(boundEmail) = LOWER(:email) AND boundEmail != '' LIMIT 1")
    suspend fun getCashierDeviceByEmail(email: String): CashierDeviceEntity?

    @Upsert
    suspend fun upsertCashierDevice(device: CashierDeviceEntity)

    @Upsert
    suspend fun insertCashierDevices(devices: List<CashierDeviceEntity>)

    @Query("DELETE FROM cashier_devices")
    suspend fun clearCashierDevices()

    @Transaction
    suspend fun replaceAllCashierDevices(devices: List<CashierDeviceEntity>) {
        clearCashierDevices()
        if (devices.isNotEmpty()) insertCashierDevices(devices)
    }

    // Device Transfer Requests
    @Query("SELECT * FROM device_transfer_requests ORDER BY createdAtMs DESC")
    fun observeDeviceTransferRequests(): Flow<List<DeviceTransferRequestEntity>>

    @Query("SELECT * FROM device_transfer_requests ORDER BY createdAtMs DESC")
    suspend fun getDeviceTransferRequestsOnce(): List<DeviceTransferRequestEntity>

    @Upsert
    suspend fun upsertDeviceTransferRequest(request: DeviceTransferRequestEntity)

    @Upsert
    suspend fun insertDeviceTransferRequests(requests: List<DeviceTransferRequestEntity>)

    @Query("DELETE FROM device_transfer_requests")
    suspend fun clearDeviceTransferRequests()

    // Device Binding Audit Logs
    @Query("SELECT * FROM cashier_device_audit_logs ORDER BY createdAtMs DESC LIMIT 200")
    fun observeDeviceAuditLogs(): Flow<List<CashierDeviceAuditLogEntity>>

    @Query("SELECT * FROM cashier_device_audit_logs ORDER BY createdAtMs DESC LIMIT 200")
    suspend fun getDeviceAuditLogsOnce(): List<CashierDeviceAuditLogEntity>

    @Upsert
    suspend fun insertDeviceAuditLog(log: CashierDeviceAuditLogEntity)

    @Upsert
    suspend fun insertDeviceAuditLogs(logs: List<CashierDeviceAuditLogEntity>)

    @Query("DELETE FROM cashier_device_audit_logs")
    suspend fun clearDeviceAuditLogs()
}
