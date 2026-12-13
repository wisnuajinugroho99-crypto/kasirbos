package com.example.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.example.domain.model.ActivityLog
import com.example.domain.model.CartItem
import com.example.domain.model.CashFlowRecord
import com.example.domain.model.CustomItemHistory
import com.example.domain.model.Customer
import com.example.domain.model.Product
import com.example.domain.model.ProductDiscount
import com.example.domain.model.PromoVoucher
import com.example.domain.model.ReturnResolutionMode
import com.example.domain.model.SalesReturnRecord
import com.example.domain.model.ShiftClosingRecord
import com.example.domain.model.StockMovement
import com.example.domain.model.StockOpnameRecord
import com.example.domain.model.StoreSettings
import com.example.domain.model.Supplier
import com.example.domain.model.TransactionRecord
import com.example.domain.model.CashierDeviceRecord
import com.example.domain.model.DeviceAuditLogRecord
import com.example.domain.model.DeviceTransferRequestRecord
import com.example.domain.model.UserAccount

@Entity(tableName = "users")
data class UserEntity(
    @PrimaryKey val id: String,
    val nama: String,
    val username: String,
    val password: String,
    val role: String,
    val email: String,
    val fotoUrl: String,
    val noTelepon: String = "",
    val tokenKasir: String = "",
    val statusAkun: String = "ACTIVE",
    val activeDevicePhone: String = "",
    val sessionToken: String = "",
    val pendingSync: Boolean = false
) {
    fun toDomain() = UserAccount(
        id = id,
        nama = nama,
        username = username,
        password = password,
        role = role,
        email = email,
        fotoUrl = fotoUrl,
        noTelepon = noTelepon,
        tokenKasir = tokenKasir,
        statusAkun = statusAkun,
        activeDevicePhone = activeDevicePhone,
        sessionToken = sessionToken
    )

    companion object {
        fun fromDomain(u: UserAccount, pendingSync: Boolean = false) = UserEntity(
            id = u.id,
            nama = u.nama,
            username = u.username,
            password = u.password,
            role = u.role,
            email = u.email,
            fotoUrl = u.fotoUrl,
            noTelepon = u.noTelepon,
            tokenKasir = u.tokenKasir,
            statusAkun = u.statusAkun,
            activeDevicePhone = u.activeDevicePhone,
            sessionToken = u.sessionToken,
            pendingSync = pendingSync
        )
    }
}

@Entity(
    tableName = "customers",
    indices = [
        Index(value = ["nama"]),
        Index(value = ["noTelepon"])
    ]
)
data class CustomerEntity(
    @PrimaryKey val id: String,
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
) {
    fun toDomain() = Customer(
        id = id,
        nama = nama,
        noTelepon = noTelepon,
        alamat = alamat,
        catatan = catatan,
        totalTransaksi = totalTransaksi,
        totalBelanja = totalBelanja,
        totalHutang = totalHutang,
        loyaltyPoints = loyaltyPoints,
        creditBalance = creditBalance,
        tierOverride = tierOverride,
        updatedAtMs = updatedAtMs,
        pendingSync = pendingSync
    )

    companion object {
        fun fromDomain(c: Customer, pendingSync: Boolean = c.pendingSync) = CustomerEntity(
            id = c.id,
            nama = c.nama,
            noTelepon = c.noTelepon,
            alamat = c.alamat,
            catatan = c.catatan,
            totalTransaksi = c.totalTransaksi,
            totalBelanja = c.totalBelanja,
            totalHutang = c.totalHutang,
            loyaltyPoints = c.loyaltyPoints,
            creditBalance = c.creditBalance,
            tierOverride = c.tierOverride,
            updatedAtMs = System.currentTimeMillis(),
            pendingSync = pendingSync
        )
    }
}

@Entity(
    tableName = "products",
    indices = [
        Index(value = ["kodeBarcode"]),
        Index(value = ["kategori"])
    ]
)
data class ProductEntity(
    @PrimaryKey val id: String,
    val kodeBarcode: String,
    val namaProduk: String,
    val kategori: String,
    val hargaBeli: Long,
    val hargaJual: Long,
    val stok: Int,
    val satuan: String,
    val fotoUrl: String,
    val expiredDate: String = "",
    val updatedAtMs: Long = System.currentTimeMillis(),
    val pendingSync: Boolean = false
) {
    fun toDomain() = Product(
        id, kodeBarcode, namaProduk, kategori, hargaBeli, hargaJual, stok, satuan, fotoUrl, expiredDate
    )

    companion object {
        fun fromDomain(p: Product, pendingSync: Boolean = false) = ProductEntity(
            id = p.id,
            kodeBarcode = p.kodeBarcode,
            namaProduk = p.namaProduk,
            kategori = p.kategori,
            hargaBeli = p.hargaBeli,
            hargaJual = p.hargaJual,
            stok = p.stok,
            satuan = p.satuan,
            fotoUrl = p.fotoUrl,
            expiredDate = p.expiredDate,
            updatedAtMs = System.currentTimeMillis(),
            pendingSync = pendingSync
        )
    }
}

@Entity(
    tableName = "transactions",
    foreignKeys = [
        ForeignKey(
            entity = CustomerEntity::class,
            parentColumns = ["id"],
            childColumns = ["customerId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["tanggal"]),
        Index(value = ["status"]),
        Index(value = ["customerId"])
    ]
)
data class TransactionEntity(
    @PrimaryKey val idTransaksi: String,
    val tanggal: String,
    val waktu: String,
    val kasir: String,
    val metodePesanan: String,
    val metodeBayar: String,
    val totalHarga: Long,
    val bayar: Long,
    val kembalian: Long,
    val status: String,
    val detailItemJson: String,
    val customerId: String? = null,
    val updatedAtMs: Long = System.currentTimeMillis(),
    val pendingSync: Boolean = false
) {
    fun toDomain() = TransactionRecord(
        idTransaksi = idTransaksi,
        tanggal = tanggal,
        waktu = waktu,
        kasir = kasir,
        metodePesanan = metodePesanan,
        metodeBayar = metodeBayar,
        totalHarga = totalHarga,
        bayar = bayar,
        kembalian = kembalian,
        status = status,
        detailItemJson = detailItemJson,
        customerId = customerId
    )

    companion object {
        fun fromDomain(t: TransactionRecord, pendingSync: Boolean = false) = TransactionEntity(
            idTransaksi = t.idTransaksi,
            tanggal = t.tanggal,
            waktu = t.waktu,
            kasir = t.kasir,
            metodePesanan = t.metodePesanan,
            metodeBayar = t.metodeBayar,
            totalHarga = t.totalHarga,
            bayar = t.bayar,
            kembalian = t.kembalian,
            status = t.status,
            detailItemJson = t.detailItemJson,
            customerId = t.customerId,
            updatedAtMs = System.currentTimeMillis(),
            pendingSync = pendingSync
        )
    }
}

@Entity(
    tableName = "transaction_items",
    foreignKeys = [
        ForeignKey(
            entity = TransactionEntity::class,
            parentColumns = ["idTransaksi"],
            childColumns = ["transactionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["transactionId"]),
        Index(value = ["productId"])
    ]
)
data class TransactionItemEntity(
    @PrimaryKey(autoGenerate = true) val itemId: Long = 0L,
    val transactionId: String,
    val productId: String,
    val kodeBarcode: String,
    val namaProduk: String,
    val hargaJual: Long,
    val qty: Int,
    val satuan: String,
    val subtotal: Long
) {
    fun toDomain() = CartItem(
        productId = productId,
        kodeBarcode = kodeBarcode,
        namaProduk = namaProduk,
        hargaJual = hargaJual,
        qty = qty,
        satuan = satuan
    )

    companion object {
        fun fromCartItem(transactionId: String, item: CartItem) = TransactionItemEntity(
            transactionId = transactionId,
            productId = item.productId,
            kodeBarcode = item.kodeBarcode,
            namaProduk = item.namaProduk,
            hargaJual = item.hargaJual,
            qty = item.qty,
            satuan = item.satuan,
            subtotal = item.subtotal
        )
    }
}

data class TransactionWithItems(
    @Embedded val transaction: TransactionEntity,
    @Relation(
        parentColumn = "idTransaksi",
        entityColumn = "transactionId"
    )
    val items: List<TransactionItemEntity>
)

@Entity(tableName = "cash_flows")
data class CashFlowEntity(
    @PrimaryKey val idKas: String,
    val tanggal: String,
    val waktu: String,
    val jenisTransaksi: String,
    val metode: String,
    val nominal: Long,
    val keterangan: String,
    val inputOleh: String,
    val pendingSync: Boolean = false
) {
    fun toDomain() = CashFlowRecord(
        idKas, tanggal, waktu, jenisTransaksi, metode, nominal, keterangan, inputOleh
    )

    companion object {
        fun fromDomain(c: CashFlowRecord, pendingSync: Boolean = false) = CashFlowEntity(
            c.idKas, c.tanggal, c.waktu, c.jenisTransaksi, c.metode, c.nominal, c.keterangan, c.inputOleh, pendingSync
        )
    }
}

@Entity(tableName = "store_settings")
data class StoreSettingsEntity(
    @PrimaryKey val id: Int = 1,
    val namaWarung: String,
    val alamat: String,
    val noTelepon: String,
    val catatanStruk: String,
    val logoUrl: String,
    val printerModul: String,
    val printerTipe: String,
    val kertasUkuran: String,
    val tampilAlamat: Boolean,
    val tampilTelp: Boolean,
    val serviceFeeEnabled: Boolean = false,
    val serviceFeeName: String = "Biaya Layanan",
    val serviceFeeType: String = "NOMINAL",
    val serviceFeeValue: Long = 0L,
    val taxEnabled: Boolean = false,
    val taxName: String = "Pajak",
    val taxPercent: Double = 0.0,
    val pendingSync: Boolean = false
) {
    fun toDomain(tampilLogo: Boolean, printerAddress: String, printerName: String) = StoreSettings(
        namaWarung = namaWarung,
        alamat = alamat,
        noTelepon = noTelepon,
        catatanStruk = catatanStruk,
        logoUrl = logoUrl,
        printerModul = printerModul,
        printerTipe = printerTipe,
        kertasUkuran = kertasUkuran,
        tampilAlamat = tampilAlamat,
        tampilTelp = tampilTelp,
        tampilLogo = tampilLogo,
        printerAddress = printerAddress,
        printerName = printerName,
        serviceFeeEnabled = serviceFeeEnabled,
        serviceFeeName = serviceFeeName,
        serviceFeeType = serviceFeeType,
        serviceFeeValue = serviceFeeValue,
        taxEnabled = taxEnabled,
        taxName = taxName,
        taxPercent = taxPercent
    )

    companion object {
        fun fromDomain(s: StoreSettings, pendingSync: Boolean = false) = StoreSettingsEntity(
            id = 1,
            namaWarung = s.namaWarung,
            alamat = s.alamat,
            noTelepon = s.noTelepon,
            catatanStruk = s.catatanStruk,
            logoUrl = s.logoUrl,
            printerModul = s.printerModul,
            printerTipe = s.printerTipe,
            kertasUkuran = s.kertasUkuran,
            tampilAlamat = s.tampilAlamat,
            tampilTelp = s.tampilTelp,
            serviceFeeEnabled = s.serviceFeeEnabled,
            serviceFeeName = s.serviceFeeName,
            serviceFeeType = s.serviceFeeType,
            serviceFeeValue = s.serviceFeeValue,
            taxEnabled = s.taxEnabled,
            taxName = s.taxName,
            taxPercent = s.taxPercent,
            pendingSync = pendingSync
        )
    }
}

@Entity(
    tableName = "suppliers",
    indices = [Index(value = ["nama"])]
)
data class SupplierEntity(
    @PrimaryKey val id: String,
    val nama: String,
    val kontak: String = "",
    val noTelepon: String = "",
    val alamat: String = "",
    val kategoriPasokan: String = "",
    val catatan: String = "",
    val updatedAtMs: Long = System.currentTimeMillis(),
    val pendingSync: Boolean = false
) {
    fun toDomain() = Supplier(
        id = id,
        nama = nama,
        kontak = kontak,
        noTelepon = noTelepon,
        alamat = alamat,
        kategoriPasokan = kategoriPasokan,
        catatan = catatan,
        updatedAtMs = updatedAtMs
    )

    companion object {
        fun fromDomain(s: Supplier, pendingSync: Boolean = false) = SupplierEntity(
            id = s.id,
            nama = s.nama,
            kontak = s.kontak,
            noTelepon = s.noTelepon,
            alamat = s.alamat,
            kategoriPasokan = s.kategoriPasokan,
            catatan = s.catatan,
            updatedAtMs = s.updatedAtMs,
            pendingSync = pendingSync
        )
    }
}

@Entity(
    tableName = "stock_movements",
    indices = [
        Index(value = ["productId"]),
        Index(value = ["tanggal"]),
        Index(value = ["jenis"])
    ]
)
data class StockMovementEntity(
    @PrimaryKey val id: String,
    val productId: String,
    val namaProduk: String,
    val jenis: String,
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
    val updatedAtMs: Long = System.currentTimeMillis(),
    val pendingSync: Boolean = false
) {
    fun toDomain() = StockMovement(
        id = id,
        productId = productId,
        namaProduk = namaProduk,
        jenis = jenis,
        qtyPerubahan = qtyPerubahan,
        stokSebelum = stokSebelum,
        stokSesudah = stokSesudah,
        hargaSatuan = hargaSatuan,
        supplierId = supplierId,
        supplierNama = supplierNama,
        noReferensi = noReferensi,
        catatan = catatan,
        tanggal = tanggal,
        waktu = waktu,
        petugas = petugas,
        updatedAtMs = updatedAtMs
    )

    companion object {
        fun fromDomain(m: StockMovement, pendingSync: Boolean = false) = StockMovementEntity(
            id = m.id,
            productId = m.productId,
            namaProduk = m.namaProduk,
            jenis = m.jenis,
            qtyPerubahan = m.qtyPerubahan,
            stokSebelum = m.stokSebelum,
            stokSesudah = m.stokSesudah,
            hargaSatuan = m.hargaSatuan,
            supplierId = m.supplierId,
            supplierNama = m.supplierNama,
            noReferensi = m.noReferensi,
            catatan = m.catatan,
            tanggal = m.tanggal,
            waktu = m.waktu,
            petugas = m.petugas,
            updatedAtMs = m.updatedAtMs,
            pendingSync = pendingSync
        )
    }
}

@Entity(
    tableName = "stock_opname",
    indices = [
        Index(value = ["productId"]),
        Index(value = ["tanggal"])
    ]
)
data class StockOpnameEntity(
    @PrimaryKey val id: String,
    val tanggal: String,
    val waktu: String,
    val productId: String,
    val namaProduk: String,
    val stokSistem: Int,
    val stokFisik: Int,
    val selisih: Int,
    val nilaiSelisih: Long,
    val catatan: String = "",
    val petugas: String = "",
    val pendingSync: Boolean = false
) {
    fun toDomain() = StockOpnameRecord(
        id = id,
        tanggal = tanggal,
        waktu = waktu,
        productId = productId,
        namaProduk = namaProduk,
        stokSistem = stokSistem,
        stokFisik = stokFisik,
        selisih = selisih,
        nilaiSelisih = nilaiSelisih,
        catatan = catatan,
        petugas = petugas
    )

    companion object {
        fun fromDomain(r: StockOpnameRecord, pendingSync: Boolean = false) = StockOpnameEntity(
            id = r.id,
            tanggal = r.tanggal,
            waktu = r.waktu,
            productId = r.productId,
            namaProduk = r.namaProduk,
            stokSistem = r.stokSistem,
            stokFisik = r.stokFisik,
            selisih = r.selisih,
            nilaiSelisih = r.nilaiSelisih,
            catatan = r.catatan,
            petugas = r.petugas,
            pendingSync = pendingSync
        )
    }
}

@Entity(tableName = "product_discounts")
data class ProductDiscountEntity(
    @PrimaryKey val productId: String,
    val productName: String,
    val discountType: String = ProductDiscount.TYPE_PERCENT,
    val discountValue: Long = 0L,
    val active: Boolean = true,
    val updatedAtMs: Long = System.currentTimeMillis(),
    val pendingSync: Boolean = false
) {
    fun toDomain() = ProductDiscount(
        productId = productId,
        productName = productName,
        discountType = discountType,
        discountValue = discountValue,
        active = active,
        updatedAtMs = updatedAtMs
    )

    companion object {
        fun fromDomain(d: ProductDiscount, pendingSync: Boolean = false) = ProductDiscountEntity(
            productId = d.productId,
            productName = d.productName,
            discountType = d.discountType,
            discountValue = d.discountValue,
            active = d.active,
            updatedAtMs = d.updatedAtMs,
            pendingSync = pendingSync
        )
    }
}

@Entity(
    tableName = "activity_logs",
    indices = [
        Index(value = ["tanggal"]),
        Index(value = ["userRole"]),
        Index(value = ["category"])
    ]
)
data class ActivityLogEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val userName: String,
    val userRole: String,
    val category: String,
    val actionTitle: String,
    val description: String,
    val tanggal: String,
    val waktu: String,
    val createdAtMs: Long = System.currentTimeMillis(),
    val pendingSync: Boolean = false
) {
    fun toDomain() = ActivityLog(
        id = id,
        userId = userId,
        userName = userName,
        userRole = userRole,
        category = category,
        actionTitle = actionTitle,
        description = description,
        tanggal = tanggal,
        waktu = waktu,
        createdAtMs = createdAtMs
    )

    companion object {
        fun fromDomain(a: ActivityLog, pendingSync: Boolean = false) = ActivityLogEntity(
            id = a.id,
            userId = a.userId,
            userName = a.userName,
            userRole = a.userRole,
            category = a.category,
            actionTitle = a.actionTitle,
            description = a.description,
            tanggal = a.tanggal,
            waktu = a.waktu,
            createdAtMs = a.createdAtMs,
            pendingSync = pendingSync
        )
    }
}

@Entity(
    tableName = "tutup_kasir",
    indices = [Index(value = ["tanggal"])]
)
data class TutupKasirEntity(
    @PrimaryKey val id: String,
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
    val createdAtMs: Long = System.currentTimeMillis(),
    val pendingSync: Boolean = false
) {
    fun toDomain() = ShiftClosingRecord(
        id = id,
        tanggal = tanggal,
        waktu = waktu,
        kasir = kasir,
        modalAwal = modalAwal,
        penjualanTunai = penjualanTunai,
        penjualanNonTunai = penjualanNonTunai,
        kasMasukTunai = kasMasukTunai,
        kasKeluarTunai = kasKeluarTunai,
        kasSeharusnya = kasSeharusnya,
        kasFisik = kasFisik,
        selisih = selisih,
        totalTransaksi = totalTransaksi,
        catatan = catatan,
        createdAtMs = createdAtMs
    )

    companion object {
        fun fromDomain(r: ShiftClosingRecord, pendingSync: Boolean = false) = TutupKasirEntity(
            id = r.id,
            tanggal = r.tanggal,
            waktu = r.waktu,
            kasir = r.kasir,
            modalAwal = r.modalAwal,
            penjualanTunai = r.penjualanTunai,
            penjualanNonTunai = r.penjualanNonTunai,
            kasMasukTunai = r.kasMasukTunai,
            kasKeluarTunai = r.kasKeluarTunai,
            kasSeharusnya = r.kasSeharusnya,
            kasFisik = r.kasFisik,
            selisih = r.selisih,
            totalTransaksi = r.totalTransaksi,
            catatan = r.catatan,
            createdAtMs = r.createdAtMs,
            pendingSync = pendingSync
        )
    }
}

@Entity(
    tableName = "promo_vouchers",
    indices = [Index(value = ["code"])]
)
data class PromoVoucherEntity(
    @PrimaryKey val id: String,
    val code: String,
    val name: String,
    val discountType: String = PromoVoucher.TYPE_PERCENT,
    val discountValue: Long = 0L,
    val minPurchase: Long = 0L,
    val maxDiscount: Long = 0L,
    val quota: Int = 0,
    val usedCount: Int = 0,
    val expiryDate: String = "",
    val minTier: String = "REGULER",
    val active: Boolean = true,
    val updatedAtMs: Long = System.currentTimeMillis(),
    val pendingSync: Boolean = false
) {
    fun toDomain() = PromoVoucher(
        id = id,
        code = code,
        name = name,
        discountType = discountType,
        discountValue = discountValue,
        minPurchase = minPurchase,
        maxDiscount = maxDiscount,
        quota = quota,
        usedCount = usedCount,
        expiryDate = expiryDate,
        minTier = minTier,
        active = active,
        updatedAtMs = updatedAtMs
    )

    companion object {
        fun fromDomain(v: PromoVoucher, pendingSync: Boolean = false) = PromoVoucherEntity(
            id = v.id,
            code = v.normalizedCode,
            name = v.name,
            discountType = v.discountType,
            discountValue = v.discountValue,
            minPurchase = v.minPurchase,
            maxDiscount = v.maxDiscount,
            quota = v.quota,
            usedCount = v.usedCount,
            expiryDate = v.expiryDate,
            minTier = v.minTier,
            active = v.active,
            updatedAtMs = v.updatedAtMs,
            pendingSync = pendingSync
        )
    }
}

@Entity(
    tableName = "sales_returns",
    indices = [
        Index(value = ["transactionId"]),
        Index(value = ["tanggal"])
    ]
)
data class SalesReturnEntity(
    @PrimaryKey val id: String,
    val transactionId: String,
    val customerId: String? = null,
    val customerName: String = "",
    val customerPhone: String = "",
    val tanggal: String,
    val waktu: String,
    val kasir: String,
    val resolutionMode: String = ReturnResolutionMode.REFUND_CASH.name,
    val paymentMethod: String = "Tunai",
    val alasan: String = "",
    val catatan: String = "",
    val returnedItemsJson: String = "[]",
    val exchangeItemsJson: String = "[]",
    val totalReturnValue: Long = 0L,
    val totalExchangeValue: Long = 0L,
    val netAdjustmentAmount: Long = 0L,
    val stockRestoredCount: Int = 0,
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis(),
    val pendingSync: Boolean = false
) {
    fun toDomain() = SalesReturnRecord(
        id = id,
        transactionId = transactionId,
        customerId = customerId,
        customerName = customerName,
        customerPhone = customerPhone,
        tanggal = tanggal,
        waktu = waktu,
        kasir = kasir,
        resolutionMode = resolutionMode,
        paymentMethod = paymentMethod,
        alasan = alasan,
        catatan = catatan,
        returnedItemsJson = returnedItemsJson,
        exchangeItemsJson = exchangeItemsJson,
        totalReturnValue = totalReturnValue,
        totalExchangeValue = totalExchangeValue,
        netAdjustmentAmount = netAdjustmentAmount,
        stockRestoredCount = stockRestoredCount,
        createdAtMs = createdAtMs,
        updatedAtMs = updatedAtMs
    )

    companion object {
        fun fromDomain(r: SalesReturnRecord, pendingSync: Boolean = false) = SalesReturnEntity(
            id = r.id,
            transactionId = r.transactionId,
            customerId = r.customerId,
            customerName = r.customerName,
            customerPhone = r.customerPhone,
            tanggal = r.tanggal,
            waktu = r.waktu,
            kasir = r.kasir,
            resolutionMode = r.resolutionMode,
            paymentMethod = r.paymentMethod,
            alasan = r.alasan,
            catatan = r.catatan,
            returnedItemsJson = r.returnedItemsJson,
            exchangeItemsJson = r.exchangeItemsJson,
            totalReturnValue = r.totalReturnValue,
            totalExchangeValue = r.totalExchangeValue,
            netAdjustmentAmount = r.netAdjustmentAmount,
            stockRestoredCount = r.stockRestoredCount,
            createdAtMs = r.createdAtMs,
            updatedAtMs = r.updatedAtMs,
            pendingSync = pendingSync
        )
    }
}

@Entity(
    tableName = "custom_items_history",
    indices = [
        Index(value = ["namaProduk"])
    ]
)
data class CustomItemHistoryEntity(
    @PrimaryKey val id: String,
    val namaProduk: String,
    val satuan: String = "pcs",
    val hargaTerakhir: Long = 0L,
    val usageCount: Int = 1,
    val lastUsedAtMs: Long = System.currentTimeMillis(),
    val pendingSync: Boolean = false
) {
    fun toDomain() = CustomItemHistory(
        id = id,
        namaProduk = namaProduk,
        satuan = satuan,
        hargaTerakhir = hargaTerakhir,
        usageCount = usageCount,
        lastUsedAtMs = lastUsedAtMs
    )

    companion object {
        fun fromDomain(c: CustomItemHistory, pendingSync: Boolean = false) = CustomItemHistoryEntity(
            id = c.id,
            namaProduk = c.namaProduk,
            satuan = c.satuan,
            hargaTerakhir = c.hargaTerakhir,
            usageCount = c.usageCount,
            lastUsedAtMs = c.lastUsedAtMs,
            pendingSync = pendingSync
        )
    }
}

@Entity(
    tableName = "cashier_devices",
    indices = [
        Index(value = ["boundEmail"])
    ]
)
data class CashierDeviceEntity(
    @PrimaryKey val devicePhone: String,
    val deviceLabel: String = "",
    val statusDevice: String = "ACTIVE",
    val boundEmail: String = "",
    val boundAt: Long = 0L,
    val lastSeen: Long = 0L
) {
    fun toDomain() = CashierDeviceRecord(
        devicePhone = devicePhone,
        deviceLabel = deviceLabel,
        statusDevice = statusDevice,
        boundEmail = boundEmail,
        boundAt = boundAt,
        lastSeen = lastSeen
    )

    companion object {
        fun fromDomain(d: CashierDeviceRecord) = CashierDeviceEntity(
            devicePhone = d.devicePhone,
            deviceLabel = d.deviceLabel,
            statusDevice = d.statusDevice,
            boundEmail = d.boundEmail,
            boundAt = d.boundAt,
            lastSeen = d.lastSeen
        )
    }
}

@Entity(
    tableName = "device_transfer_requests",
    indices = [
        Index(value = ["cashierEmail"]),
        Index(value = ["status"])
    ]
)
data class DeviceTransferRequestEntity(
    @PrimaryKey val id: String,
    val cashierEmail: String,
    val oldDevicePhone: String = "",
    val requestedDevicePhone: String,
    val deviceLabel: String = "",
    val reason: String = "",
    val status: String = "PENDING",
    val reviewedBy: String = "",
    val reviewedAt: Long = 0L,
    val createdAtMs: Long = 0L
) {
    fun toDomain() = DeviceTransferRequestRecord(
        id = id,
        cashierEmail = cashierEmail,
        oldDevicePhone = oldDevicePhone,
        requestedDevicePhone = requestedDevicePhone,
        deviceLabel = deviceLabel,
        reason = reason,
        status = status,
        reviewedBy = reviewedBy,
        reviewedAt = reviewedAt,
        createdAtMs = createdAtMs
    )

    companion object {
        fun fromDomain(r: DeviceTransferRequestRecord) = DeviceTransferRequestEntity(
            id = r.id,
            cashierEmail = r.cashierEmail,
            oldDevicePhone = r.oldDevicePhone,
            requestedDevicePhone = r.requestedDevicePhone,
            deviceLabel = r.deviceLabel,
            reason = r.reason,
            status = r.status,
            reviewedBy = r.reviewedBy,
            reviewedAt = r.reviewedAt,
            createdAtMs = r.createdAtMs
        )
    }
}

@Entity(
    tableName = "cashier_device_audit_logs",
    indices = [
        Index(value = ["cashierEmail"]),
        Index(value = ["devicePhone"]),
        Index(value = ["createdAtMs"])
    ]
)
data class CashierDeviceAuditLogEntity(
    @PrimaryKey val id: String,
    val eventType: String,
    val cashierEmail: String = "",
    val devicePhone: String = "",
    val previousDevicePhone: String = "",
    val actor: String = "",
    val status: String = "INFO",
    val detail: String = "",
    val createdAtMs: Long = 0L
) {
    fun toDomain() = DeviceAuditLogRecord(
        id = id,
        eventType = eventType,
        cashierEmail = cashierEmail,
        devicePhone = devicePhone,
        previousDevicePhone = previousDevicePhone,
        actor = actor,
        status = status,
        detail = detail,
        createdAtMs = createdAtMs
    )

    companion object {
        fun fromDomain(l: DeviceAuditLogRecord) = CashierDeviceAuditLogEntity(
            id = l.id,
            eventType = l.eventType,
            cashierEmail = l.cashierEmail,
            devicePhone = l.devicePhone,
            previousDevicePhone = l.previousDevicePhone,
            actor = l.actor,
            status = l.status,
            detail = l.detail,
            createdAtMs = l.createdAtMs
        )
    }
}


