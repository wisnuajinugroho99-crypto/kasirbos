package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        UserEntity::class,
        CustomerEntity::class,
        ProductEntity::class,
        TransactionEntity::class,
        TransactionItemEntity::class,
        CashFlowEntity::class,
        StoreSettingsEntity::class,
        SupplierEntity::class,
        StockMovementEntity::class,
        StockOpnameEntity::class,
        ProductDiscountEntity::class,
        ActivityLogEntity::class,
        TutupKasirEntity::class,
        PromoVoucherEntity::class,
        SalesReturnEntity::class,
        CustomItemHistoryEntity::class,
        CashierDeviceEntity::class,
        DeviceTransferRequestEntity::class,
        CashierDeviceAuditLogEntity::class
    ],
    version = 11,
    exportSchema = false
)
abstract class KasirDatabase : RoomDatabase() {
    abstract fun kasirDao(): KasirDao

    companion object {
        @Volatile
        private var INSTANCE: KasirDatabase? = null

        private fun ensureTableColumns(
            db: SupportSQLiteDatabase,
            tableName: String,
            columns: List<Pair<String, String>>
        ) {
            val existing = HashSet<String>()
            db.query("PRAGMA table_info(`$tableName`)").use { cursor ->
                val nameIdx = cursor.getColumnIndex("name")
                while (cursor.moveToNext()) {
                    if (nameIdx >= 0) existing.add(cursor.getString(nameIdx))
                }
            }
            columns.forEach { (colName, colDef) ->
                if (colName !in existing) {
                    db.execSQL("ALTER TABLE `$tableName` ADD COLUMN `$colName` $colDef")
                }
            }
        }

        private fun ensureCoreAndExtendedTablesV5(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `users` (
                    `id` TEXT NOT NULL,
                    `nama` TEXT NOT NULL,
                    `username` TEXT NOT NULL,
                    `password` TEXT NOT NULL,
                    `role` TEXT NOT NULL,
                    `email` TEXT NOT NULL,
                    `fotoUrl` TEXT NOT NULL,
                    `noTelepon` TEXT NOT NULL DEFAULT '',
                    `tokenKasir` TEXT NOT NULL DEFAULT '',
                    `pendingSync` INTEGER NOT NULL DEFAULT 0,
                    PRIMARY KEY(`id`)
                )
                """.trimIndent()
            )
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `customers` (
                    `id` TEXT NOT NULL,
                    `nama` TEXT NOT NULL,
                    `noTelepon` TEXT NOT NULL DEFAULT '',
                    `alamat` TEXT NOT NULL DEFAULT '',
                    `catatan` TEXT NOT NULL DEFAULT '',
                    `totalTransaksi` INTEGER NOT NULL DEFAULT 0,
                    `totalBelanja` INTEGER NOT NULL DEFAULT 0,
                    `totalHutang` INTEGER NOT NULL DEFAULT 0,
                    `loyaltyPoints` INTEGER NOT NULL DEFAULT 0,
                    `creditBalance` INTEGER NOT NULL DEFAULT 0,
                    `tierOverride` TEXT NOT NULL DEFAULT '',
                    `updatedAtMs` INTEGER NOT NULL DEFAULT 0,
                    `pendingSync` INTEGER NOT NULL DEFAULT 0,
                    PRIMARY KEY(`id`)
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_customers_nama` ON `customers` (`nama`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_customers_noTelepon` ON `customers` (`noTelepon`)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `products` (
                    `id` TEXT NOT NULL,
                    `kodeBarcode` TEXT NOT NULL,
                    `namaProduk` TEXT NOT NULL,
                    `kategori` TEXT NOT NULL,
                    `hargaBeli` INTEGER NOT NULL,
                    `hargaJual` INTEGER NOT NULL,
                    `stok` INTEGER NOT NULL,
                    `satuan` TEXT NOT NULL,
                    `fotoUrl` TEXT NOT NULL,
                    `expiredDate` TEXT NOT NULL DEFAULT '',
                    `updatedAtMs` INTEGER NOT NULL DEFAULT 0,
                    `pendingSync` INTEGER NOT NULL DEFAULT 0,
                    PRIMARY KEY(`id`)
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_products_kodeBarcode` ON `products` (`kodeBarcode`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_products_kategori` ON `products` (`kategori`)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `transactions` (
                    `idTransaksi` TEXT NOT NULL,
                    `tanggal` TEXT NOT NULL,
                    `waktu` TEXT NOT NULL,
                    `kasir` TEXT NOT NULL,
                    `metodePesanan` TEXT NOT NULL,
                    `metodeBayar` TEXT NOT NULL,
                    `totalHarga` INTEGER NOT NULL,
                    `bayar` INTEGER NOT NULL,
                    `kembalian` INTEGER NOT NULL,
                    `status` TEXT NOT NULL,
                    `detailItemJson` TEXT NOT NULL,
                    `customerId` TEXT,
                    `updatedAtMs` INTEGER NOT NULL DEFAULT 0,
                    `pendingSync` INTEGER NOT NULL DEFAULT 0,
                    PRIMARY KEY(`idTransaksi`),
                    FOREIGN KEY(`customerId`) REFERENCES `customers`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_tanggal` ON `transactions` (`tanggal`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_status` ON `transactions` (`status`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_customerId` ON `transactions` (`customerId`)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `transaction_items` (
                    `itemId` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `transactionId` TEXT NOT NULL,
                    `productId` TEXT NOT NULL,
                    `kodeBarcode` TEXT NOT NULL,
                    `namaProduk` TEXT NOT NULL,
                    `hargaJual` INTEGER NOT NULL,
                    `qty` INTEGER NOT NULL,
                    `satuan` TEXT NOT NULL,
                    `subtotal` INTEGER NOT NULL,
                    FOREIGN KEY(`transactionId`) REFERENCES `transactions`(`idTransaksi`) ON UPDATE NO ACTION ON DELETE CASCADE
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_transaction_items_transactionId` ON `transaction_items` (`transactionId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_transaction_items_productId` ON `transaction_items` (`productId`)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `cash_flows` (
                    `idKas` TEXT NOT NULL,
                    `tanggal` TEXT NOT NULL,
                    `waktu` TEXT NOT NULL,
                    `jenisTransaksi` TEXT NOT NULL,
                    `metode` TEXT NOT NULL,
                    `nominal` INTEGER NOT NULL,
                    `keterangan` TEXT NOT NULL,
                    `inputOleh` TEXT NOT NULL,
                    `pendingSync` INTEGER NOT NULL DEFAULT 0,
                    PRIMARY KEY(`idKas`)
                )
                """.trimIndent()
            )
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `store_settings` (
                    `id` INTEGER NOT NULL,
                    `namaWarung` TEXT NOT NULL,
                    `alamat` TEXT NOT NULL,
                    `noTelepon` TEXT NOT NULL,
                    `catatanStruk` TEXT NOT NULL,
                    `logoUrl` TEXT NOT NULL,
                    `printerModul` TEXT NOT NULL,
                    `printerTipe` TEXT NOT NULL,
                    `kertasUkuran` TEXT NOT NULL,
                    `tampilAlamat` INTEGER NOT NULL,
                    `tampilTelp` INTEGER NOT NULL,
                    `pendingSync` INTEGER NOT NULL DEFAULT 0,
                    PRIMARY KEY(`id`)
                )
                """.trimIndent()
            )
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `suppliers` (
                    `id` TEXT NOT NULL,
                    `nama` TEXT NOT NULL,
                    `kontak` TEXT NOT NULL DEFAULT '',
                    `noTelepon` TEXT NOT NULL DEFAULT '',
                    `alamat` TEXT NOT NULL DEFAULT '',
                    `kategoriPasokan` TEXT NOT NULL DEFAULT '',
                    `catatan` TEXT NOT NULL DEFAULT '',
                    `updatedAtMs` INTEGER NOT NULL DEFAULT 0,
                    `pendingSync` INTEGER NOT NULL DEFAULT 0,
                    PRIMARY KEY(`id`)
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_suppliers_nama` ON `suppliers` (`nama`)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `stock_movements` (
                    `id` TEXT NOT NULL,
                    `productId` TEXT NOT NULL,
                    `namaProduk` TEXT NOT NULL,
                    `jenis` TEXT NOT NULL,
                    `qtyPerubahan` INTEGER NOT NULL,
                    `stokSebelum` INTEGER NOT NULL,
                    `stokSesudah` INTEGER NOT NULL,
                    `hargaSatuan` INTEGER NOT NULL DEFAULT 0,
                    `supplierId` TEXT NOT NULL DEFAULT '',
                    `supplierNama` TEXT NOT NULL DEFAULT '',
                    `noReferensi` TEXT NOT NULL DEFAULT '',
                    `catatan` TEXT NOT NULL DEFAULT '',
                    `tanggal` TEXT NOT NULL,
                    `waktu` TEXT NOT NULL,
                    `petugas` TEXT NOT NULL,
                    `updatedAtMs` INTEGER NOT NULL DEFAULT 0,
                    `pendingSync` INTEGER NOT NULL DEFAULT 0,
                    PRIMARY KEY(`id`)
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_stock_movements_productId` ON `stock_movements` (`productId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_stock_movements_tanggal` ON `stock_movements` (`tanggal`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_stock_movements_jenis` ON `stock_movements` (`jenis`)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `stock_opname` (
                    `id` TEXT NOT NULL,
                    `tanggal` TEXT NOT NULL,
                    `waktu` TEXT NOT NULL,
                    `productId` TEXT NOT NULL,
                    `namaProduk` TEXT NOT NULL,
                    `stokSistem` INTEGER NOT NULL,
                    `stokFisik` INTEGER NOT NULL,
                    `selisih` INTEGER NOT NULL,
                    `nilaiSelisih` INTEGER NOT NULL,
                    `catatan` TEXT NOT NULL DEFAULT '',
                    `petugas` TEXT NOT NULL DEFAULT '',
                    `pendingSync` INTEGER NOT NULL DEFAULT 0,
                    PRIMARY KEY(`id`)
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_stock_opname_productId` ON `stock_opname` (`productId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_stock_opname_tanggal` ON `stock_opname` (`tanggal`)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `product_discounts` (
                    `productId` TEXT NOT NULL,
                    `productName` TEXT NOT NULL,
                    `discountType` TEXT NOT NULL DEFAULT 'PERCENT',
                    `discountValue` INTEGER NOT NULL DEFAULT 0,
                    `active` INTEGER NOT NULL DEFAULT 1,
                    `updatedAtMs` INTEGER NOT NULL DEFAULT 0,
                    `pendingSync` INTEGER NOT NULL DEFAULT 0,
                    PRIMARY KEY(`productId`)
                )
                """.trimIndent()
            )
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `activity_logs` (
                    `id` TEXT NOT NULL,
                    `userId` TEXT NOT NULL,
                    `userName` TEXT NOT NULL,
                    `userRole` TEXT NOT NULL,
                    `category` TEXT NOT NULL,
                    `actionTitle` TEXT NOT NULL,
                    `description` TEXT NOT NULL,
                    `tanggal` TEXT NOT NULL,
                    `waktu` TEXT NOT NULL,
                    `createdAtMs` INTEGER NOT NULL DEFAULT 0,
                    `pendingSync` INTEGER NOT NULL DEFAULT 0,
                    PRIMARY KEY(`id`)
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_activity_logs_tanggal` ON `activity_logs` (`tanggal`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_activity_logs_userRole` ON `activity_logs` (`userRole`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_activity_logs_category` ON `activity_logs` (`category`)")
        }

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                ensureCoreAndExtendedTablesV5(db)
                ensureTableColumns(
                    db,
                    "products",
                    listOf("updatedAtMs" to "INTEGER NOT NULL DEFAULT 0", "pendingSync" to "INTEGER NOT NULL DEFAULT 0")
                )
                ensureTableColumns(
                    db,
                    "transactions",
                    listOf(
                        "customerId" to "TEXT",
                        "updatedAtMs" to "INTEGER NOT NULL DEFAULT 0",
                        "pendingSync" to "INTEGER NOT NULL DEFAULT 0"
                    )
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                ensureCoreAndExtendedTablesV5(db)
                ensureTableColumns(
                    db,
                    "customers",
                    listOf("updatedAtMs" to "INTEGER NOT NULL DEFAULT 0", "pendingSync" to "INTEGER NOT NULL DEFAULT 0")
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                ensureCoreAndExtendedTablesV5(db)
                ensureTableColumns(
                    db,
                    "suppliers",
                    listOf("updatedAtMs" to "INTEGER NOT NULL DEFAULT 0", "pendingSync" to "INTEGER NOT NULL DEFAULT 0")
                )
                ensureTableColumns(
                    db,
                    "stock_movements",
                    listOf("updatedAtMs" to "INTEGER NOT NULL DEFAULT 0", "pendingSync" to "INTEGER NOT NULL DEFAULT 0")
                )
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                ensureCoreAndExtendedTablesV5(db)
                ensureTableColumns(
                    db,
                    "product_discounts",
                    listOf("updatedAtMs" to "INTEGER NOT NULL DEFAULT 0", "pendingSync" to "INTEGER NOT NULL DEFAULT 0")
                )
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                ensureTableColumns(
                    db,
                    "store_settings",
                    listOf(
                        "serviceFeeEnabled" to "INTEGER NOT NULL DEFAULT 0",
                        "serviceFeeName" to "TEXT NOT NULL DEFAULT 'Biaya Layanan'",
                        "serviceFeeType" to "TEXT NOT NULL DEFAULT 'NOMINAL'",
                        "serviceFeeValue" to "INTEGER NOT NULL DEFAULT 0",
                        "taxEnabled" to "INTEGER NOT NULL DEFAULT 0",
                        "taxName" to "TEXT NOT NULL DEFAULT 'Pajak'",
                        "taxPercent" to "REAL NOT NULL DEFAULT 0.0"
                    )
                )
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                ensureTableColumns(db, "products", listOf("expiredDate" to "TEXT NOT NULL DEFAULT ''"))
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `tutup_kasir` (
                        `id` TEXT NOT NULL,
                        `tanggal` TEXT NOT NULL,
                        `waktu` TEXT NOT NULL,
                        `kasir` TEXT NOT NULL,
                        `modalAwal` INTEGER NOT NULL DEFAULT 0,
                        `penjualanTunai` INTEGER NOT NULL DEFAULT 0,
                        `penjualanNonTunai` INTEGER NOT NULL DEFAULT 0,
                        `kasMasukTunai` INTEGER NOT NULL DEFAULT 0,
                        `kasKeluarTunai` INTEGER NOT NULL DEFAULT 0,
                        `kasSeharusnya` INTEGER NOT NULL DEFAULT 0,
                        `kasFisik` INTEGER NOT NULL DEFAULT 0,
                        `selisih` INTEGER NOT NULL DEFAULT 0,
                        `totalTransaksi` INTEGER NOT NULL DEFAULT 0,
                        `catatan` TEXT NOT NULL DEFAULT '',
                        `createdAtMs` INTEGER NOT NULL DEFAULT 0,
                        `pendingSync` INTEGER NOT NULL DEFAULT 0,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tutup_kasir_tanggal` ON `tutup_kasir` (`tanggal`)")
            }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                ensureTableColumns(
                    db,
                    "customers",
                    listOf(
                        "loyaltyPoints" to "INTEGER NOT NULL DEFAULT 0",
                        "creditBalance" to "INTEGER NOT NULL DEFAULT 0",
                        "tierOverride" to "TEXT NOT NULL DEFAULT ''"
                    )
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `promo_vouchers` (
                        `id` TEXT NOT NULL,
                        `code` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `discountType` TEXT NOT NULL DEFAULT 'PERCENT',
                        `discountValue` INTEGER NOT NULL DEFAULT 0,
                        `minPurchase` INTEGER NOT NULL DEFAULT 0,
                        `maxDiscount` INTEGER NOT NULL DEFAULT 0,
                        `quota` INTEGER NOT NULL DEFAULT 0,
                        `usedCount` INTEGER NOT NULL DEFAULT 0,
                        `expiryDate` TEXT NOT NULL DEFAULT '',
                        `minTier` TEXT NOT NULL DEFAULT 'REGULER',
                        `active` INTEGER NOT NULL DEFAULT 1,
                        `updatedAtMs` INTEGER NOT NULL DEFAULT 0,
                        `pendingSync` INTEGER NOT NULL DEFAULT 0,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_promo_vouchers_code` ON `promo_vouchers` (`code`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `sales_returns` (
                        `id` TEXT NOT NULL,
                        `transactionId` TEXT NOT NULL,
                        `customerId` TEXT,
                        `customerName` TEXT NOT NULL DEFAULT '',
                        `customerPhone` TEXT NOT NULL DEFAULT '',
                        `tanggal` TEXT NOT NULL,
                        `waktu` TEXT NOT NULL,
                        `kasir` TEXT NOT NULL,
                        `resolutionMode` TEXT NOT NULL DEFAULT 'REFUND_CASH',
                        `paymentMethod` TEXT NOT NULL DEFAULT 'Tunai',
                        `alasan` TEXT NOT NULL DEFAULT '',
                        `catatan` TEXT NOT NULL DEFAULT '',
                        `returnedItemsJson` TEXT NOT NULL DEFAULT '[]',
                        `exchangeItemsJson` TEXT NOT NULL DEFAULT '[]',
                        `totalReturnValue` INTEGER NOT NULL DEFAULT 0,
                        `totalExchangeValue` INTEGER NOT NULL DEFAULT 0,
                        `netAdjustmentAmount` INTEGER NOT NULL DEFAULT 0,
                        `stockRestoredCount` INTEGER NOT NULL DEFAULT 0,
                        `createdAtMs` INTEGER NOT NULL DEFAULT 0,
                        `updatedAtMs` INTEGER NOT NULL DEFAULT 0,
                        `pendingSync` INTEGER NOT NULL DEFAULT 0,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sales_returns_transactionId` ON `sales_returns` (`transactionId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sales_returns_tanggal` ON `sales_returns` (`tanggal`)")
            }
        }

        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                ensureTableColumns(db, "users", listOf("noTelepon" to "TEXT NOT NULL DEFAULT ''"))
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `custom_items_history` (
                        `id` TEXT NOT NULL,
                        `namaProduk` TEXT NOT NULL,
                        `satuan` TEXT NOT NULL DEFAULT 'pcs',
                        `hargaTerakhir` INTEGER NOT NULL DEFAULT 0,
                        `usageCount` INTEGER NOT NULL DEFAULT 1,
                        `lastUsedAtMs` INTEGER NOT NULL DEFAULT 0,
                        `pendingSync` INTEGER NOT NULL DEFAULT 0,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_custom_items_history_namaProduk` ON `custom_items_history` (`namaProduk`)")
            }
        }

        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                ensureTableColumns(db, "users", listOf("tokenKasir" to "TEXT NOT NULL DEFAULT ''"))
            }
        }

        val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                ensureTableColumns(
                    db,
                    "users",
                    listOf(
                        "statusAkun" to "TEXT NOT NULL DEFAULT 'ACTIVE'",
                        "activeDevicePhone" to "TEXT NOT NULL DEFAULT ''",
                        "sessionToken" to "TEXT NOT NULL DEFAULT ''"
                    )
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `cashier_devices` (
                        `devicePhone` TEXT NOT NULL,
                        `deviceLabel` TEXT NOT NULL DEFAULT '',
                        `statusDevice` TEXT NOT NULL DEFAULT 'ACTIVE',
                        `boundEmail` TEXT NOT NULL DEFAULT '',
                        `boundAt` INTEGER NOT NULL DEFAULT 0,
                        `lastSeen` INTEGER NOT NULL DEFAULT 0,
                        PRIMARY KEY(`devicePhone`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_cashier_devices_boundEmail` ON `cashier_devices` (`boundEmail`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `device_transfer_requests` (
                        `id` TEXT NOT NULL,
                        `cashierEmail` TEXT NOT NULL,
                        `oldDevicePhone` TEXT NOT NULL DEFAULT '',
                        `requestedDevicePhone` TEXT NOT NULL,
                        `deviceLabel` TEXT NOT NULL DEFAULT '',
                        `reason` TEXT NOT NULL DEFAULT '',
                        `status` TEXT NOT NULL DEFAULT 'PENDING',
                        `reviewedBy` TEXT NOT NULL DEFAULT '',
                        `reviewedAt` INTEGER NOT NULL DEFAULT 0,
                        `createdAtMs` INTEGER NOT NULL DEFAULT 0,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_device_transfer_requests_cashierEmail` ON `device_transfer_requests` (`cashierEmail`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_device_transfer_requests_status` ON `device_transfer_requests` (`status`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `cashier_device_audit_logs` (
                        `id` TEXT NOT NULL,
                        `eventType` TEXT NOT NULL,
                        `cashierEmail` TEXT NOT NULL DEFAULT '',
                        `devicePhone` TEXT NOT NULL DEFAULT '',
                        `previousDevicePhone` TEXT NOT NULL DEFAULT '',
                        `actor` TEXT NOT NULL DEFAULT '',
                        `status` TEXT NOT NULL DEFAULT 'INFO',
                        `detail` TEXT NOT NULL DEFAULT '',
                        `createdAtMs` INTEGER NOT NULL DEFAULT 0,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_cashier_device_audit_logs_cashierEmail` ON `cashier_device_audit_logs` (`cashierEmail`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_cashier_device_audit_logs_devicePhone` ON `cashier_device_audit_logs` (`devicePhone`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_cashier_device_audit_logs_createdAtMs` ON `cashier_device_audit_logs` (`createdAtMs`)")
            }
        }

        fun getInstance(context: Context): KasirDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    KasirDatabase::class.java,
                    "kasir_ku_cache.db"
                ).addMigrations(
                    MIGRATION_1_2,
                    MIGRATION_2_3,
                    MIGRATION_3_4,
                    MIGRATION_4_5,
                    MIGRATION_5_6,
                    MIGRATION_6_7,
                    MIGRATION_7_8,
                    MIGRATION_8_9,
                    MIGRATION_9_10,
                    MIGRATION_10_11
                ).build().also { INSTANCE = it }
            }
        }
    }
}
