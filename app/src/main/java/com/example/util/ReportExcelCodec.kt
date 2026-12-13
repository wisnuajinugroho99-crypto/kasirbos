package com.example.util

import com.example.domain.model.CartItem
import com.example.domain.model.CashFlowRecord
import com.example.domain.model.FinancialSummary
import com.example.domain.model.Product
import com.example.domain.model.ShiftClosingRecord
import com.example.domain.model.StockMovement
import com.example.domain.model.StockOpnameRecord
import com.example.domain.model.TransactionRecord
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

enum class ReportExcelType(
    val title: String,
    val templateFileName: String,
    val exportPrefix: String,
    val sheetName: String
) {
    TRANSAKSI_PENJUALAN(
        title = "Laporan Transaksi Penjualan",
        templateFileName = "Template_Transaksi_Penjualan_EkonomPro_KasirKU.xlsx",
        exportPrefix = "Laporan_Transaksi_Penjualan_EkonomPro",
        sheetName = "Transaksi_Penjualan"
    ),
    OMZET_PER_BULAN(
        title = "Laporan Omzet Per Bulan",
        templateFileName = "Template_Omzet_Per_Bulan_EkonomPro_KasirKU.xlsx",
        exportPrefix = "Laporan_Omzet_Per_Bulan_EkonomPro",
        sheetName = "Omzet_Per_Bulan"
    ),
    PRODUK_TERJUAL(
        title = "Laporan Produk Terjual",
        templateFileName = "Template_Produk_Terjual_EkonomPro_KasirKU.xlsx",
        exportPrefix = "Laporan_Produk_Terjual_EkonomPro",
        sheetName = "Produk_Terjual"
    ),
    GUDANG(
        title = "Laporan Gudang & Produk",
        templateFileName = "Template_Gudang_Produk_EkonomPro_KasirKU.xlsx",
        exportPrefix = "Laporan_Gudang_EkonomPro",
        sheetName = "Gudang_Produk"
    ),
    RIWAYAT_STOK(
        title = "Laporan Riwayat Stok",
        templateFileName = "Template_Riwayat_Stok_EkonomPro_KasirKU.xlsx",
        exportPrefix = "Laporan_Riwayat_Stok_EkonomPro",
        sheetName = "Riwayat_Stok"
    ),
    MASA_BERLAKU(
        title = "Laporan Masa Berlaku Produk",
        templateFileName = "Template_Masa_Berlaku_EkonomPro_KasirKU.xlsx",
        exportPrefix = "Laporan_Masa_Berlaku_EkonomPro",
        sheetName = "Masa_Berlaku"
    ),
    ARUS_KAS(
        title = "Laporan Arus Kas",
        templateFileName = "Template_Arus_Kas_EkonomPro_KasirKU.xlsx",
        exportPrefix = "Laporan_Arus_Kas_EkonomPro",
        sheetName = "Arus_Kas"
    ),
    RIWAYAT_TUTUP_KASIR(
        title = "Laporan Riwayat Tutup Kasir",
        templateFileName = "Template_Tutup_Kasir_EkonomPro_KasirKU.xlsx",
        exportPrefix = "Laporan_Tutup_Kasir_EkonomPro",
        sheetName = "Tutup_Kasir"
    ),
    LAPORAN_TOTAL(
        title = "Laporan Keuangan Total (Ekonom Pro)",
        templateFileName = "Template_Laporan_Total_EkonomPro_KasirKU.xlsx",
        exportPrefix = "Laporan_Total_EkonomPro",
        sheetName = "Laporan_Total"
    )
}

data class FinancialTotalImportBundle(
    val transactions: List<TransactionRecord>,
    val cashFlows: List<CashFlowRecord>
)

data class MonthlyOmzetExportRow(
    val yearMonth: String,
    val txCount: Int,
    val revenue: Long,
    val cogs: Long,
    val avgTicket: Long,
    val grossProfit: Long
)

data class SoldProductExportRow(
    val productCode: String,
    val productName: String,
    val unit: String,
    val qty: Int,
    val transactionCount: Int,
    val revenue: Long,
    val cogs: Long,
    val grossProfit: Long
)

/**
 * Unified "Ekonom Pro" report codec for XLSX, CSV, PDF, and Print exports
 * with lossless bidirectional template/export round-trip import support.
 */
object ReportExcelCodec {

    // Legacy header keys retained strictly for scanning backward-compatible import files
    val TRANSAKSI_HEADERS = listOf(
        "id_transaksi", "tanggal", "waktu", "kasir", "pelanggan", "no_hp",
        "keterangan", "metode_pesanan", "metode_bayar", "total_harga",
        "bayar", "kembalian", "status", "rincian_barang"
    )

    val OMZET_BULANAN_HEADERS = listOf(
        "bulan", "jumlah_transaksi", "total_omzet", "estimasi_hpp",
        "rata_rata_transaksi", "laba_kotor"
    )

    val PRODUK_TERJUAL_HEADERS = listOf(
        "kode_produk", "nama_produk", "satuan", "qty_terjual",
        "jumlah_transaksi", "omzet_penjualan", "estimasi_hpp", "laba_kotor"
    )

    val GUDANG_HEADERS = listOf(
        "kode_barcode", "nama_produk", "kategori", "harga_beli",
        "harga_jual", "stok", "satuan", "expired_date"
    )

    val RIWAYAT_STOK_HEADERS = listOf(
        "tanggal", "waktu", "nama_produk", "jenis", "perubahan_qty",
        "stok_sebelum", "stok_sesudah", "supplier", "no_referensi",
        "petugas", "catatan"
    )

    val MASA_BERLAKU_HEADERS = listOf(
        "id_produk", "kode_barcode", "nama_produk", "kategori",
        "stok", "satuan", "tanggal_kadaluarsa"
    )

    val ARUS_KAS_HEADERS = listOf(
        "id_kas", "tanggal", "waktu", "jenis_transaksi",
        "metode", "nominal", "keterangan", "input_oleh"
    )

    val TUTUP_KASIR_HEADERS = listOf(
        "id", "tanggal", "waktu", "kasir", "modal_awal",
        "penjualan_tunai", "penjualan_non_tunai", "kas_masuk_tunai",
        "kas_keluar_tunai", "kas_seharusnya", "kas_fisik", "selisih",
        "total_transaksi", "catatan"
    )

    val LAPORAN_TOTAL_HEADERS = listOf(
        "kategori", "id_referensi", "tanggal", "waktu", "kasir_petugas",
        "uraian_pelanggan", "metode", "nominal_masuk", "nominal_keluar",
        "status", "keterangan"
    )

    // --- Ekonom Pro Document & Export Builders ---

    fun buildTemplateDocument(
        type: ReportExcelType,
        storeName: String = "Kasir KU"
    ): EkonomProDocument {
        return when (type) {
            ReportExcelType.TRANSAKSI_PENJUALAN -> {
                val sampleTrx = listOf(
                    TransactionRecord(
                        idTransaksi = "TRX-CONTOH-001",
                        tanggal = "2026-12-06",
                        waktu = "09:30",
                        kasir = "Owner",
                        metodePesanan = "Bayar Langsung",
                        metodeBayar = "Tunai",
                        totalHarga = 50_000L,
                        bayar = 50_000L,
                        kembalian = 0L,
                        status = "Selesai",
                        detailItemJson = TransactionRecord.encodeDetailJson(
                            items = listOf(
                                CartItem("PRD-1", "8991", "Es Kopi Susu", 18_000L, 2, "cup"),
                                CartItem("PRD-2", "8992", "Roti Bakar", 14_000L, 1, "pcs")
                            ),
                            customerName = "Budi Santoso",
                            customerPhone = "081234567890",
                            customerNote = "Tanpa gula"
                        )
                    ),
                    TransactionRecord(
                        idTransaksi = "TRX-CONTOH-002",
                        tanggal = "2026-12-06",
                        waktu = "11:15",
                        kasir = "Kasir 1",
                        metodePesanan = "Buat Pesanan",
                        metodeBayar = "Non-Tunai",
                        totalHarga = 36_000L,
                        bayar = 0L,
                        kembalian = 0L,
                        status = "Pending",
                        detailItemJson = TransactionRecord.encodeDetailJson(
                            items = listOf(CartItem("PRD-3", "8993", "Matcha Latte", 18_000L, 2, "cup")),
                            customerName = "Siti Aminah",
                            customerPhone = "085611223344",
                            customerNote = "Ambil sore"
                        )
                    )
                )
                buildTransactionsDocument(sampleTrx, storeName = storeName, periodLabel = "Template Transaksi")
            }

            ReportExcelType.OMZET_PER_BULAN -> buildMonthlyOmzetDocument(
                stats = listOf(
                    MonthlyOmzetExportRow("2026-11", 32, 3_200_000L, 1_920_000L, 100_000L, 1_280_000L),
                    MonthlyOmzetExportRow("2026-12", 45, 4_500_000L, 2_700_000L, 100_000L, 1_800_000L)
                ),
                storeName = storeName,
                periodLabel = "Template Omzet Bulanan"
            )

            ReportExcelType.PRODUK_TERJUAL -> buildSoldProductsDocument(
                stats = listOf(
                    SoldProductExportRow("PRD-001", "Es Kopi Susu", "cup", 25, 18, 450_000L, 225_000L, 225_000L),
                    SoldProductExportRow("PRD-002", "Roti Bakar Coklat", "pcs", 15, 12, 225_000L, 120_000L, 105_000L)
                ),
                storeName = storeName,
                periodLabel = "Template Produk Terjual"
            )

            ReportExcelType.GUDANG -> buildWarehouseProductsDocument(
                products = listOf(
                    Product("PRD-001", "8991001001", "Contoh Produk 1", "Makanan", 5_000L, 8_000L, 25, "pcs", expiredDate = "2027-06-30"),
                    Product("PRD-002", "8991001002", "Contoh Produk 2", "Minuman", 3_000L, 5_000L, 40, "btl", expiredDate = "2027-12-31")
                ),
                storeName = storeName,
                periodLabel = "Template Gudang & Produk"
            )

            ReportExcelType.RIWAYAT_STOK -> buildStockHistoryDocument(
                movements = listOf(
                    StockMovement(
                        id = "MOV-1",
                        productId = "PRD-001",
                        namaProduk = "Es Kopi Susu",
                        jenis = "MASUK",
                        qtyPerubahan = 20,
                        stokSebelum = 10,
                        stokSesudah = 30,
                        hargaSatuan = 9_000L,
                        supplierNama = "PT Kopi Jaya",
                        noReferensi = "PO-001",
                        catatan = "Restock pagi",
                        tanggal = "2026-12-06",
                        waktu = "09:00",
                        petugas = "Owner"
                    ),
                    StockMovement(
                        id = "MOV-2",
                        productId = "PRD-002",
                        namaProduk = "Roti Bakar Coklat",
                        jenis = "KELUAR",
                        qtyPerubahan = -2,
                        stokSebelum = 15,
                        stokSesudah = 13,
                        hargaSatuan = 8_000L,
                        supplierNama = "",
                        noReferensi = "ADJ-01",
                        catatan = "Kemasan rusak",
                        tanggal = "2026-12-06",
                        waktu = "15:00",
                        petugas = "Kasir 1"
                    )
                ),
                opnames = emptyList(),
                storeName = storeName,
                periodLabel = "Template Riwayat Stok"
            )

            ReportExcelType.MASA_BERLAKU -> buildProductExpiryDocument(
                products = listOf(
                    Product("PRD-001", "8991001001", "Susu UHT Full Cream", "Minuman", 12_000L, 16_000L, 24, "btl", expiredDate = "2026-12-25"),
                    Product("PRD-002", "8991001002", "Roti Tawar Kupas", "Roti", 10_000L, 14_000L, 12, "bks", expiredDate = "2026-12-12")
                ),
                storeName = storeName,
                periodLabel = "Template Masa Berlaku"
            )

            ReportExcelType.ARUS_KAS -> buildCashFlowDocument(
                cashFlows = listOf(
                    CashFlowRecord("KAS-CONTOH-001", "2026-12-06", "08:00", "Masuk", "Tunai", 500_000L, "Modal awal laci", "Owner"),
                    CashFlowRecord("KAS-CONTOH-002", "2026-12-06", "13:30", "Keluar", "Tunai", 35_000L, "Beli es batu dan plastik", "Kasir 1")
                ),
                storeName = storeName,
                periodLabel = "Template Arus Kas"
            )

            ReportExcelType.RIWAYAT_TUTUP_KASIR -> buildShiftClosingDocument(
                records = listOf(
                    ShiftClosingRecord("TK-CONTOH-001", "2026-12-06", "21:30", "Kasir 1", 100_000L, 450_000L, 200_000L, 50_000L, 25_000L, 575_000L, 575_000L, 0L, 18, "Shift tutup aman")
                ),
                storeName = storeName,
                periodLabel = "Template Tutup Kasir"
            )

            ReportExcelType.LAPORAN_TOTAL -> buildFinancialTotalDocument(
                transactions = listOf(
                    TransactionRecord(
                        idTransaksi = "TRX-CONTOH-001",
                        tanggal = "2026-12-06",
                        waktu = "10:00",
                        kasir = "Owner",
                        metodePesanan = "Bayar Langsung",
                        metodeBayar = "Tunai",
                        totalHarga = 75_000L,
                        bayar = 75_000L,
                        kembalian = 0L,
                        status = "Selesai",
                        detailItemJson = TransactionRecord.encodeDetailJson(
                            items = listOf(CartItem("PRD-1", "8991", "Es Kopi", 25_000L, 3, "cup")),
                            customerName = "Budi Santoso",
                            customerNote = "Es Kopi x3 @25000"
                        )
                    )
                ),
                cashFlows = listOf(
                    CashFlowRecord("KAS-CONTOH-001", "2026-12-06", "08:00", "Masuk", "Tunai", 200_000L, "Modal awal", "Owner"),
                    CashFlowRecord("KAS-CONTOH-002", "2026-12-06", "14:00", "Keluar", "Tunai", 25_000L, "Operasional toko", "Kasir 1")
                ),
                storeName = storeName,
                periodLabel = "Template Laporan Total"
            )
        }
    }

    fun buildTemplateRows(type: ReportExcelType, storeName: String = "Kasir KU"): List<List<String>> =
        buildTemplateDocument(type, storeName).toSheetRows()

    fun buildTransactionsDocument(
        transactions: List<TransactionRecord>,
        storeName: String = "Kasir KU",
        periodLabel: String = "Semua Periode",
        costById: Map<String, Long> = emptyMap()
    ): EkonomProDocument {
        val visible = transactions.filterNot { it.status.equals("Digabung", true) }
        val rows = visible.mapIndexed { idx, t ->
            val items = t.parseItems()
            val qtySum = items.sumOf { it.qty }.coerceAtLeast(1)
            val customer = t.parseCustomerName().ifBlank { "Umum" }
            val note = t.parseCustomerNote()
            val itemText = formatCartItemsSummary(items).ifBlank { t.metodePesanan.ifBlank { "Transaksi POS" } }
            val desc = listOfNotNull(
                customer,
                itemText,
                note.takeIf { it.isNotBlank() }
            ).joinToString(" | ")
            val bruto = items.sumOf { it.subtotal }.takeIf { it > 0L } ?: t.totalHarga
            val discountOrHpp = (bruto - t.totalHarga).coerceAtLeast(0L).let { disc ->
                if (disc > 0L) disc else items.sumOf { (costById[it.productId] ?: 0L) * it.qty }
            }
            val unitBase = if (qtySum > 0) bruto / qtySum else t.totalHarga
            EkonomProRow(
                no = idx + 1,
                tanggalWaktu = "${t.tanggal} ${t.waktu}".trim(),
                kodeReferensi = t.idTransaksi,
                keteranganItem = desc,
                kategoriMetode = "${t.status} | ${t.metodePesanan} | ${t.metodeBayar} | ${t.kasir}",
                kuantitasVolume = qtySum.toLong(),
                hargaSatuan = unitBase,
                subtotalBruto = bruto,
                potonganBebanPajak = discountOrHpp,
                totalBersihSaldo = t.totalHarga
            )
        }
        val totalOmzet = visible.filter { it.status.equals("Selesai", true) || it.status.equals("Lunas", true) }
            .sumOf { it.totalHarga }
        val totalBeban = rows.sumOf { it.potonganBebanPajak }
        return EkonomProDocument(
            judulLaporan = ReportExcelType.TRANSAKSI_PENJUALAN.title,
            namaUsaha = storeName.ifBlank { "Kasir KU" },
            periodeCetak = EkonomProReport.defaultPrintPeriod(periodLabel),
            kpi = EkonomProKpi(
                totalOmzet = totalOmzet,
                totalBebanModal = totalBeban,
                labaRugiBersih = totalOmzet - totalBeban,
                jumlahTransaksi = visible.size
            ),
            rows = rows
        )
    }

    fun buildTransactionsExportRows(
        transactions: List<TransactionRecord>,
        storeName: String = "Kasir KU",
        periodLabel: String = "Semua Periode"
    ): List<List<String>> = buildTransactionsDocument(transactions, storeName, periodLabel).toSheetRows()

    fun buildMonthlyOmzetDocument(
        stats: List<MonthlyOmzetExportRow>,
        storeName: String = "Kasir KU",
        periodLabel: String = "Rekap Bulanan"
    ): EkonomProDocument {
        val rows = stats.mapIndexed { idx, s ->
            EkonomProRow(
                no = idx + 1,
                tanggalWaktu = s.yearMonth,
                kodeReferensi = "BLN-${s.yearMonth}",
                keteranganItem = "Omzet Penjualan Bulan ${s.yearMonth}",
                kategoriMetode = "Rekap Bulanan",
                kuantitasVolume = s.txCount.toLong(),
                kuantitasDisplay = "${Formatters.number(s.txCount.toLong())} trx",
                hargaSatuan = s.avgTicket,
                subtotalBruto = s.revenue,
                potonganBebanPajak = s.cogs,
                totalBersihSaldo = s.grossProfit
            )
        }
        val omzet = stats.sumOf { it.revenue }
        val beban = stats.sumOf { it.cogs }
        return EkonomProDocument(
            judulLaporan = ReportExcelType.OMZET_PER_BULAN.title,
            namaUsaha = storeName.ifBlank { "Kasir KU" },
            periodeCetak = EkonomProReport.defaultPrintPeriod(periodLabel),
            kpi = EkonomProKpi(
                totalOmzet = omzet,
                totalBebanModal = beban,
                labaRugiBersih = omzet - beban,
                jumlahTransaksi = stats.sumOf { it.txCount }
            ),
            rows = rows
        )
    }

    fun buildMonthlyOmzetExportRows(
        stats: List<MonthlyOmzetExportRow>,
        storeName: String = "Kasir KU",
        periodLabel: String = "Rekap Bulanan"
    ): List<List<String>> = buildMonthlyOmzetDocument(stats, storeName, periodLabel).toSheetRows()

    fun buildSoldProductsDocument(
        stats: List<SoldProductExportRow>,
        storeName: String = "Kasir KU",
        periodLabel: String = "Produk Terjual"
    ): EkonomProDocument {
        val rows = stats.mapIndexed { idx, s ->
            val unitPrice = if (s.qty > 0) s.revenue / s.qty else 0L
            EkonomProRow(
                no = idx + 1,
                tanggalWaktu = Formatters.todayDate(),
                kodeReferensi = s.productCode.ifBlank { "SKU-${idx + 1}" },
                keteranganItem = "${s.productName} [${s.unit.ifBlank { "pcs" }}]",
                kategoriMetode = "Produk Terjual • ${s.transactionCount} trx",
                kuantitasVolume = s.qty.toLong(),
                kuantitasDisplay = "${Formatters.number(s.qty.toLong())} ${s.unit.ifBlank { "pcs" }}",
                hargaSatuan = unitPrice,
                subtotalBruto = s.revenue,
                potonganBebanPajak = s.cogs,
                totalBersihSaldo = s.grossProfit
            )
        }
        val omzet = stats.sumOf { it.revenue }
        val beban = stats.sumOf { it.cogs }
        return EkonomProDocument(
            judulLaporan = ReportExcelType.PRODUK_TERJUAL.title,
            namaUsaha = storeName.ifBlank { "Kasir KU" },
            periodeCetak = EkonomProReport.defaultPrintPeriod(periodLabel),
            kpi = EkonomProKpi(
                totalOmzet = omzet,
                totalBebanModal = beban,
                labaRugiBersih = omzet - beban,
                jumlahTransaksi = stats.sumOf { it.transactionCount }
            ),
            rows = rows
        )
    }

    fun buildSoldProductsExportRows(
        stats: List<SoldProductExportRow>,
        storeName: String = "Kasir KU",
        periodLabel: String = "Produk Terjual"
    ): List<List<String>> = buildSoldProductsDocument(stats, storeName, periodLabel).toSheetRows()

    fun buildWarehouseProductsDocument(
        products: List<Product>,
        storeName: String = "Kasir KU",
        periodLabel: String = "Stok Gudang Saat Ini"
    ): EkonomProDocument {
        val rows = products.mapIndexed { idx, p ->
            val qty = if (p.isUnlimitedStock) 0L else p.stok.coerceAtLeast(0).toLong()
            val brutoVal = p.hargaJual * qty
            val modalVal = p.hargaBeli * qty
            val expTag = p.expiredDate.ifBlank { "-" }
            EkonomProRow(
                no = idx + 1,
                tanggalWaktu = "exp:$expTag | HPP:${p.hargaBeli}",
                kodeReferensi = p.kodeBarcode.ifBlank { p.id },
                keteranganItem = "${p.namaProduk} [${p.satuan.ifBlank { "pcs" }}]",
                kategoriMetode = p.kategori.ifBlank { "Umum" },
                kuantitasVolume = qty,
                kuantitasDisplay = if (p.isUnlimitedStock) "Tak Terbatas" else "${Formatters.number(qty)} ${p.satuan.ifBlank { "pcs" }}",
                hargaSatuan = p.hargaJual,
                subtotalBruto = brutoVal,
                potonganBebanPajak = modalVal,
                totalBersihSaldo = brutoVal - modalVal
            )
        }
        val totalJual = rows.sumOf { it.subtotalBruto }
        val totalModal = rows.sumOf { it.potonganBebanPajak }
        return EkonomProDocument(
            judulLaporan = ReportExcelType.GUDANG.title,
            namaUsaha = storeName.ifBlank { "Kasir KU" },
            periodeCetak = EkonomProReport.defaultPrintPeriod(periodLabel),
            kpi = EkonomProKpi(
                totalOmzet = totalJual,
                totalBebanModal = totalModal,
                labaRugiBersih = totalJual - totalModal,
                jumlahTransaksi = products.size
            ),
            rows = rows
        )
    }

    fun buildWarehouseProductsExportRows(
        products: List<Product>,
        storeName: String = "Kasir KU",
        periodLabel: String = "Stok Gudang Saat Ini"
    ): List<List<String>> = buildWarehouseProductsDocument(products, storeName, periodLabel).toSheetRows()

    fun buildStockHistoryDocument(
        movements: List<StockMovement>,
        opnames: List<StockOpnameRecord>,
        storeName: String = "Kasir KU",
        periodLabel: String = "Riwayat Mutasi & Opname"
    ): EkonomProDocument {
        data class RawMove(
            val dateTime: String,
            val ref: String,
            val desc: String,
            val catMethod: String,
            val delta: Long,
            val unitCost: Long,
            val bruto: Long,
            val beban: Long,
            val net: Long
        )
        val combined = buildList {
            movements.forEach { m ->
                val absVal = kotlin.math.abs(m.qtyPerubahan) * m.hargaSatuan
                val isMasuk = m.jenis.equals("MASUK", true) || m.qtyPerubahan > 0
                add(
                    RawMove(
                        dateTime = "${m.tanggal} ${m.waktu}".trim(),
                        ref = m.noReferensi.ifBlank { m.id },
                        desc = "${m.namaProduk} | Awal:${m.stokSebelum} -> Akhir:${m.stokSesudah} | ${m.catatan}".trim(),
                        catMethod = "${m.jenis.uppercase()} | ${m.supplierNama.ifBlank { "-" }} | ${m.petugas}",
                        delta = m.qtyPerubahan.toLong(),
                        unitCost = m.hargaSatuan,
                        bruto = absVal,
                        beban = if (isMasuk) absVal else 0L,
                        net = m.qtyPerubahan.toLong() * m.hargaSatuan
                    )
                )
            }
            opnames.forEach { op ->
                add(
                    RawMove(
                        dateTime = "${op.tanggal} ${op.waktu}".trim(),
                        ref = op.id,
                        desc = "${op.namaProduk} | Awal:${op.stokSistem} -> Akhir:${op.stokFisik} | ${op.catatan}".trim(),
                        catMethod = "OPNAME | - | ${op.petugas}",
                        delta = op.selisih.toLong(),
                        unitCost = 0L,
                        bruto = 0L,
                        beban = 0L,
                        net = 0L
                    )
                )
            }
        }.sortedByDescending { it.dateTime }

        val rows = combined.mapIndexed { idx, item ->
            EkonomProRow(
                no = idx + 1,
                tanggalWaktu = item.dateTime,
                kodeReferensi = item.ref,
                keteranganItem = item.desc,
                kategoriMetode = item.catMethod,
                kuantitasVolume = item.delta,
                kuantitasDisplay = if (item.delta > 0) "+${item.delta}" else "${item.delta}",
                hargaSatuan = item.unitCost,
                subtotalBruto = item.bruto,
                potonganBebanPajak = item.beban,
                totalBersihSaldo = item.net
            )
        }
        return EkonomProDocument(
            judulLaporan = ReportExcelType.RIWAYAT_STOK.title,
            namaUsaha = storeName.ifBlank { "Kasir KU" },
            periodeCetak = EkonomProReport.defaultPrintPeriod(periodLabel),
            kpi = EkonomProKpi(
                totalOmzet = rows.filter { it.kuantitasVolume > 0 }.sumOf { it.subtotalBruto },
                totalBebanModal = rows.sumOf { it.potonganBebanPajak },
                labaRugiBersih = rows.sumOf { it.totalBersihSaldo },
                jumlahTransaksi = rows.size
            ),
            rows = rows
        )
    }

    fun buildStockHistoryExportRows(
        movements: List<StockMovement>,
        opnames: List<StockOpnameRecord>,
        storeName: String = "Kasir KU",
        periodLabel: String = "Riwayat Mutasi & Opname"
    ): List<List<String>> = buildStockHistoryDocument(movements, opnames, storeName, periodLabel).toSheetRows()

    fun buildProductExpiryDocument(
        products: List<Product>,
        storeName: String = "Kasir KU",
        periodLabel: String = "Monitoring Masa Berlaku"
    ): EkonomProDocument {
        val rows = products.mapIndexed { idx, p ->
            val qty = if (p.isUnlimitedStock) 0L else p.stok.coerceAtLeast(0).toLong()
            val jual = p.hargaJual * qty
            val modal = p.hargaBeli * qty
            EkonomProRow(
                no = idx + 1,
                tanggalWaktu = p.expiredDate.ifBlank { "-" },
                kodeReferensi = "${p.id} | ${p.kodeBarcode}",
                keteranganItem = "${p.namaProduk} [${p.satuan.ifBlank { "pcs" }}]",
                kategoriMetode = p.kategori.ifBlank { "Umum" },
                kuantitasVolume = qty,
                kuantitasDisplay = if (p.isUnlimitedStock) "Tak Terbatas" else "${Formatters.number(qty)} ${p.satuan.ifBlank { "pcs" }}",
                hargaSatuan = p.hargaJual,
                subtotalBruto = jual,
                potonganBebanPajak = modal,
                totalBersihSaldo = jual - modal
            )
        }
        val totalJual = rows.sumOf { it.subtotalBruto }
        val totalModal = rows.sumOf { it.potonganBebanPajak }
        return EkonomProDocument(
            judulLaporan = ReportExcelType.MASA_BERLAKU.title,
            namaUsaha = storeName.ifBlank { "Kasir KU" },
            periodeCetak = EkonomProReport.defaultPrintPeriod(periodLabel),
            kpi = EkonomProKpi(
                totalOmzet = totalJual,
                totalBebanModal = totalModal,
                labaRugiBersih = totalJual - totalModal,
                jumlahTransaksi = products.size
            ),
            rows = rows
        )
    }

    fun buildProductExpiryExportRows(
        products: List<Product>,
        storeName: String = "Kasir KU",
        periodLabel: String = "Monitoring Masa Berlaku"
    ): List<List<String>> = buildProductExpiryDocument(products, storeName, periodLabel).toSheetRows()

    fun buildCashFlowDocument(
        cashFlows: List<CashFlowRecord>,
        storeName: String = "Kasir KU",
        periodLabel: String = "Arus Kas Operasional"
    ): EkonomProDocument {
        val rows = cashFlows.mapIndexed { idx, c ->
            val isMasuk = c.jenisTransaksi.equals("Masuk", true)
            EkonomProRow(
                no = idx + 1,
                tanggalWaktu = "${c.tanggal} ${c.waktu}".trim(),
                kodeReferensi = c.idKas,
                keteranganItem = c.keterangan.ifBlank { "Catatan Arus Kas" },
                kategoriMetode = "Kas ${c.jenisTransaksi} | ${c.metode} | ${c.inputOleh}",
                kuantitasVolume = 1L,
                hargaSatuan = c.nominal,
                subtotalBruto = if (isMasuk) c.nominal else 0L,
                potonganBebanPajak = if (isMasuk) 0L else c.nominal,
                totalBersihSaldo = if (isMasuk) c.nominal else -c.nominal
            )
        }
        val masuk = rows.sumOf { it.subtotalBruto }
        val keluar = rows.sumOf { it.potonganBebanPajak }
        return EkonomProDocument(
            judulLaporan = ReportExcelType.ARUS_KAS.title,
            namaUsaha = storeName.ifBlank { "Kasir KU" },
            periodeCetak = EkonomProReport.defaultPrintPeriod(periodLabel),
            kpi = EkonomProKpi(
                totalOmzet = masuk,
                totalBebanModal = keluar,
                labaRugiBersih = masuk - keluar,
                jumlahTransaksi = cashFlows.size
            ),
            rows = rows
        )
    }

    fun buildCashFlowExportRows(
        cashFlows: List<CashFlowRecord>,
        storeName: String = "Kasir KU",
        periodLabel: String = "Arus Kas Operasional"
    ): List<List<String>> = buildCashFlowDocument(cashFlows, storeName, periodLabel).toSheetRows()

    fun buildShiftClosingDocument(
        records: List<ShiftClosingRecord>,
        storeName: String = "Kasir KU",
        periodLabel: String = "Riwayat Tutup Kasir"
    ): EkonomProDocument {
        val rows = records.mapIndexed { idx, r ->
            val beban = r.kasKeluarTunai + if (r.selisih < 0L) kotlin.math.abs(r.selisih) else 0L
            val desc = "Modal:${r.modalAwal} | Tunai:${r.penjualanTunai} | NonTunai:${r.penjualanNonTunai} | In:${r.kasMasukTunai} | Out:${r.kasKeluarTunai} | ${r.catatan}"
            EkonomProRow(
                no = idx + 1,
                tanggalWaktu = "${r.tanggal} ${r.waktu}".trim(),
                kodeReferensi = r.id,
                keteranganItem = desc,
                kategoriMetode = "Tutup Kasir | ${r.kasir}",
                kuantitasVolume = r.totalTransaksi.toLong(),
                kuantitasDisplay = "${r.totalTransaksi} trx",
                hargaSatuan = r.modalAwal,
                subtotalBruto = r.penjualanTunai + r.penjualanNonTunai,
                potonganBebanPajak = beban,
                totalBersihSaldo = r.kasFisik
            )
        }
        val omzet = rows.sumOf { it.subtotalBruto }
        val beban = rows.sumOf { it.potonganBebanPajak }
        return EkonomProDocument(
            judulLaporan = ReportExcelType.RIWAYAT_TUTUP_KASIR.title,
            namaUsaha = storeName.ifBlank { "Kasir KU" },
            periodeCetak = EkonomProReport.defaultPrintPeriod(periodLabel),
            kpi = EkonomProKpi(
                totalOmzet = omzet,
                totalBebanModal = beban,
                labaRugiBersih = omzet - beban,
                jumlahTransaksi = records.sumOf { it.totalTransaksi }
            ),
            rows = rows
        )
    }

    fun buildShiftClosingExportRows(
        records: List<ShiftClosingRecord>,
        storeName: String = "Kasir KU",
        periodLabel: String = "Riwayat Tutup Kasir"
    ): List<List<String>> = buildShiftClosingDocument(records, storeName, periodLabel).toSheetRows()

    fun buildFinancialTotalDocument(
        transactions: List<TransactionRecord>,
        cashFlows: List<CashFlowRecord>,
        storeName: String = "Kasir KU",
        periodLabel: String = "Semua Periode",
        summary: FinancialSummary? = null,
        costById: Map<String, Long> = emptyMap()
    ): EkonomProDocument {
        val combined = mutableListOf<EkonomProRow>()
        val visibleTrx = transactions.filterNot { it.status.equals("Digabung", true) }
        visibleTrx.forEach { t ->
            val items = t.parseItems()
            val qtySum = items.sumOf { it.qty }.coerceAtLeast(1)
            val bruto = items.sumOf { it.subtotal }.takeIf { it > 0L } ?: t.totalHarga
            val hppOrDisc = (bruto - t.totalHarga).coerceAtLeast(0L).let { d ->
                d + items.sumOf { (costById[it.productId] ?: 0L) * it.qty }
            }
            val uraian = listOfNotNull(
                t.parseCustomerName().ifBlank { t.metodePesanan },
                formatCartItemsSummary(items).takeIf { it.isNotBlank() },
                t.parseCustomerNote().takeIf { it.isNotBlank() }
            ).joinToString(" | ")
            combined.add(
                EkonomProRow(
                    no = 0,
                    tanggalWaktu = "${t.tanggal} ${t.waktu}".trim(),
                    kodeReferensi = t.idTransaksi,
                    keteranganItem = uraian,
                    kategoriMetode = "Penjualan | ${t.metodeBayar} | ${t.status} | ${t.kasir}",
                    kuantitasVolume = qtySum.toLong(),
                    hargaSatuan = if (qtySum > 0) bruto / qtySum else t.totalHarga,
                    subtotalBruto = bruto,
                    potonganBebanPajak = hppOrDisc,
                    totalBersihSaldo = t.totalHarga - hppOrDisc
                )
            )
        }
        cashFlows.forEach { c ->
            val isMasuk = c.jenisTransaksi.equals("Masuk", true)
            combined.add(
                EkonomProRow(
                    no = 0,
                    tanggalWaktu = "${c.tanggal} ${c.waktu}".trim(),
                    kodeReferensi = c.idKas,
                    keteranganItem = c.keterangan.ifBlank { "Arus Kas" },
                    kategoriMetode = "${if (isMasuk) "Kas Masuk" else "Kas Keluar"} | ${c.metode} | ${c.inputOleh}",
                    kuantitasVolume = 1L,
                    hargaSatuan = c.nominal,
                    subtotalBruto = if (isMasuk) c.nominal else 0L,
                    potonganBebanPajak = if (isMasuk) 0L else c.nominal,
                    totalBersihSaldo = if (isMasuk) c.nominal else -c.nominal
                )
            )
        }
        val numbered = combined
            .sortedByDescending { it.tanggalWaktu }
            .mapIndexed { idx, r -> r.copy(no = idx + 1) }

        val completedTrx = visibleTrx.filter { it.status.equals("Selesai", true) || it.status.equals("Lunas", true) }
        val omzetTotal = summary?.let { it.pemasukanPenjualan + it.kasMasukLain }
            ?: (completedTrx.sumOf { it.totalHarga } + cashFlows.filter { it.jenisTransaksi.equals("Masuk", true) }.sumOf { it.nominal })
        val totalBeban = summary?.let { it.kasKeluar + numbered.filter { r -> r.kategoriMetode.startsWith("Penjualan") }.sumOf { r -> r.potonganBebanPajak } }
            ?: numbered.sumOf { it.potonganBebanPajak }

        return EkonomProDocument(
            judulLaporan = ReportExcelType.LAPORAN_TOTAL.title,
            namaUsaha = storeName.ifBlank { "Kasir KU" },
            periodeCetak = EkonomProReport.defaultPrintPeriod(periodLabel),
            kpi = EkonomProKpi(
                totalOmzet = omzetTotal,
                totalBebanModal = totalBeban,
                labaRugiBersih = omzetTotal - totalBeban,
                jumlahTransaksi = summary?.totalTransaksiSelesai ?: completedTrx.size
            ),
            rows = numbered
        )
    }

    fun buildFinancialTotalExportRows(
        transactions: List<TransactionRecord>,
        cashFlows: List<CashFlowRecord>,
        storeName: String = "Kasir KU",
        periodLabel: String = "Semua Periode",
        summary: FinancialSummary? = null
    ): List<List<String>> = buildFinancialTotalDocument(
        transactions = transactions,
        cashFlows = cashFlows,
        storeName = storeName,
        periodLabel = periodLabel,
        summary = summary
    ).toSheetRows()

    // --- Parsing / Import Codec (Supports BOTH Ekonom Pro 10-col & Classic Templates) ---

    fun parseTransactions(rawRows: List<List<String>>): List<TransactionRecord> {
        if (rawRows.isEmpty()) return emptyList()
        val (headerMap, dataRows, isEkonom) = splitHeaderAndRows(
            rawRows,
            listOf("id_transaksi", "tanggal", "pelanggan", "total_harga", "status")
        )
        return dataRows.mapIndexedNotNull { idx, row ->
            if (isEkonom) {
                val (tanggal, waktu) = splitDateAndTime(readEkonomCol(row, headerMap, 1))
                val id = readEkonomCol(row, headerMap, 2).ifBlank { Formatters.generateId("TRX") }
                val descParts = readEkonomCol(row, headerMap, 3).split("|").map { it.trim() }
                val catParts = readEkonomCol(row, headerMap, 4).split("|").map { it.trim() }
                val status = catParts.getOrNull(0)?.takeIf { it.isNotBlank() } ?: "Selesai"
                val metodePesanan = catParts.getOrNull(1)?.takeIf { it.isNotBlank() } ?: "Bayar Langsung"
                val metodeBayar = catParts.getOrNull(2)?.takeIf { it.isNotBlank() } ?: "Tunai"
                val kasir = catParts.getOrNull(3)?.takeIf { it.isNotBlank() } ?: "Owner"
                val totalHarga = kotlin.math.abs(parseLongCell(readEkonomCol(row, headerMap, 9)))
                val customer = descParts.getOrNull(0).orEmpty()
                val rawItemsStr = descParts.getOrNull(1).orEmpty()
                val note = descParts.getOrNull(2).orEmpty()
                if (totalHarga <= 0L && customer.isBlank()) return@mapIndexedNotNull null
                val parsedItems = parseCartItemsSummary(rawItemsStr).ifEmpty {
                    listOf(CartItem("IMP-ITEM-${idx + 1}", "", customer.ifBlank { metodePesanan }, totalHarga, 1, "paket"))
                }
                val isPaid = status.equals("Selesai", true) || status.equals("Lunas", true)
                return@mapIndexedNotNull TransactionRecord(
                    idTransaksi = id,
                    tanggal = tanggal,
                    waktu = waktu,
                    kasir = kasir,
                    metodePesanan = metodePesanan,
                    metodeBayar = metodeBayar,
                    totalHarga = totalHarga,
                    bayar = if (isPaid) totalHarga else 0L,
                    kembalian = 0L,
                    status = status,
                    detailItemJson = TransactionRecord.encodeDetailJson(
                        items = parsedItems,
                        customerName = customer,
                        customerNote = note
                    )
                )
            }

            fun col(pos: Int, vararg names: String): String = readCol(row, headerMap, pos, *names)
            val tanggal = normalizeDateCell(col(1, "tanggal", "date")).ifBlank { Formatters.todayDate() }
            val totalHarga = parseLongCell(col(9, "total_harga", "total", "omzet")).coerceAtLeast(0L)
            val rincianRaw = col(13, "rincian_barang", "detail_barang", "items")
            val customerName = col(4, "pelanggan", "customer", "nama_pelanggan")
            val customerPhone = col(5, "no_hp", "telepon", "phone")
            val note = col(6, "keterangan", "catatan", "note")
            val metodePesanan = col(7, "metode_pesanan", "jenis_pesanan").ifBlank { "Bayar Langsung" }
            val metodeBayar = col(8, "metode_bayar", "metode").ifBlank { "Tunai" }
            val statusRaw = col(12, "status").ifBlank { "Selesai" }
            if (totalHarga <= 0L && rincianRaw.isBlank() && customerName.isBlank()) return@mapIndexedNotNull null

            val parsedItems = parseCartItemsSummary(rincianRaw).ifEmpty {
                if (totalHarga > 0L) {
                    listOf(
                        CartItem(
                            productId = "IMP-ITEM-${idx + 1}",
                            kodeBarcode = "",
                            namaProduk = customerName.ifBlank { metodePesanan },
                            hargaJual = totalHarga,
                            qty = 1,
                            satuan = "paket"
                        )
                    )
                } else emptyList()
            }
            val effectiveTotal = if (totalHarga > 0L) totalHarga else parsedItems.sumOf { it.subtotal }
            val bayarRaw = parseLongCell(col(10, "bayar", "dibayar"))
            val effectiveBayar = when {
                bayarRaw > 0L -> bayarRaw
                statusRaw.equals("Selesai", true) || statusRaw.equals("Lunas", true) -> effectiveTotal
                else -> 0L
            }
            val kembalianRaw = parseLongCell(col(11, "kembalian"))
            val effectiveKembalian = if (kembalianRaw > 0L) kembalianRaw else (effectiveBayar - effectiveTotal).coerceAtLeast(0L)
            val id = col(0, "id_transaksi", "id").ifBlank { Formatters.generateId("TRX") }
            val detailJson = TransactionRecord.encodeDetailJson(
                items = parsedItems,
                customerName = customerName,
                customerPhone = customerPhone,
                customerNote = note
            )
            TransactionRecord(
                idTransaksi = id,
                tanggal = tanggal,
                waktu = col(2, "waktu", "jam").ifBlank { Formatters.currentTime() },
                kasir = col(3, "kasir", "petugas").ifBlank { "Owner" },
                metodePesanan = metodePesanan,
                metodeBayar = metodeBayar,
                totalHarga = effectiveTotal,
                bayar = effectiveBayar,
                kembalian = effectiveKembalian,
                status = statusRaw,
                detailItemJson = detailJson
            )
        }
    }

    fun parseMonthlyOmzetAsTransactions(rawRows: List<List<String>>): List<TransactionRecord> {
        if (rawRows.isEmpty()) return emptyList()
        val (headerMap, dataRows, isEkonom) = splitHeaderAndRows(
            rawRows,
            listOf("bulan", "total_omzet", "jumlah_transaksi", "omzet")
        )
        return dataRows.mapNotNull { row ->
            if (isEkonom) {
                val month = normalizeMonthCell(readEkonomCol(row, headerMap, 1))
                val revenue = kotlin.math.abs(parseLongCell(readEkonomCol(row, headerMap, 7)))
                if (month.isBlank() || revenue <= 0L) return@mapNotNull null
                val txCount = parseLongCell(readEkonomCol(row, headerMap, 5)).toInt().coerceAtLeast(1)
                val perUnit = (revenue / txCount).coerceAtLeast(1L)
                val item = CartItem("IMP-BLN-$month", "", "Rekap Omzet $month", perUnit, txCount, "trx", customSubtotal = revenue)
                return@mapNotNull TransactionRecord(
                    idTransaksi = "IMP-OMZET-$month",
                    tanggal = "$month-01",
                    waktu = "12:00",
                    kasir = "Impor Laporan",
                    metodePesanan = "Impor Omzet Per Bulan",
                    metodeBayar = "Tunai",
                    totalHarga = revenue,
                    bayar = revenue,
                    kembalian = 0L,
                    status = "Selesai",
                    detailItemJson = TransactionRecord.encodeDetailJson(listOf(item), customerNote = "Impor rekap bulanan ($txCount transaksi)")
                )
            }

            fun col(pos: Int, vararg names: String): String = readCol(row, headerMap, pos, *names)
            val month = normalizeMonthCell(col(0, "bulan", "periode", "month"))
            val revenue = parseLongCell(col(2, "total_omzet", "omzet", "pendapatan")).coerceAtLeast(0L)
            if (month.isBlank() || revenue <= 0L) return@mapNotNull null
            val txCount = parseLongCell(col(1, "jumlah_transaksi", "transaksi")).toInt().coerceAtLeast(1)
            val perUnit = (revenue / txCount).coerceAtLeast(1L)
            val item = CartItem(
                productId = "IMP-BLN-$month",
                kodeBarcode = "",
                namaProduk = "Rekap Omzet $month",
                hargaJual = perUnit,
                qty = txCount,
                satuan = "trx",
                customSubtotal = revenue
            )
            TransactionRecord(
                idTransaksi = "IMP-OMZET-$month",
                tanggal = "$month-01",
                waktu = "12:00",
                kasir = "Impor Laporan",
                metodePesanan = "Impor Omzet Per Bulan",
                metodeBayar = "Tunai",
                totalHarga = revenue,
                bayar = revenue,
                kembalian = 0L,
                status = "Selesai",
                detailItemJson = TransactionRecord.encodeDetailJson(
                    items = listOf(item),
                    customerNote = "Impor rekap bulanan ($txCount transaksi)"
                )
            )
        }
    }

    fun parseSoldProductsAsTransaction(
        rawRows: List<List<String>>,
        existingProducts: List<Product>
    ): TransactionRecord? {
        if (rawRows.isEmpty()) return null
        val (headerMap, dataRows, isEkonom) = splitHeaderAndRows(
            rawRows,
            listOf("nama_produk", "qty_terjual", "omzet_penjualan", "kode_produk")
        )
        val byCodeOrId = existingProducts.associateBy { it.id.lowercase() } +
            existingProducts.filter { it.kodeBarcode.isNotBlank() }.associateBy { it.kodeBarcode.lowercase() }
        val byName = existingProducts.associateBy { it.namaProduk.trim().lowercase() }

        val cartItems = dataRows.mapIndexedNotNull { idx, row ->
            if (isEkonom) {
                val code = readEkonomCol(row, headerMap, 2)
                val (name, unit) = splitNameAndBracketUnit(readEkonomCol(row, headerMap, 3))
                if (name.isBlank()) return@mapIndexedNotNull null
                val qty = parseLongCell(readEkonomCol(row, headerMap, 5)).toInt().coerceAtLeast(1)
                val revenue = kotlin.math.abs(parseLongCell(readEkonomCol(row, headerMap, 7)))
                val matchedProd = byCodeOrId[code.lowercase()] ?: byName[name.trim().lowercase()]
                val unitPrice = if (revenue > 0L) (revenue / qty).coerceAtLeast(0L) else (matchedProd?.hargaJual ?: 0L)
                val subtotal = if (revenue > 0L) revenue else unitPrice * qty
                return@mapIndexedNotNull CartItem(
                    productId = matchedProd?.id ?: code.ifBlank { "IMP-SKU-${idx + 1}" },
                    kodeBarcode = matchedProd?.kodeBarcode ?: code,
                    namaProduk = name,
                    hargaJual = unitPrice,
                    qty = qty,
                    satuan = unit,
                    customSubtotal = subtotal
                )
            }

            fun col(pos: Int, vararg names: String): String = readCol(row, headerMap, pos, *names)
            val code = col(0, "kode_produk", "id_produk", "kode")
            val name = col(1, "nama_produk", "produk", "nama")
            if (name.isBlank()) return@mapIndexedNotNull null
            val unit = col(2, "satuan", "unit").ifBlank { "pcs" }
            val qty = parseLongCell(col(3, "qty_terjual", "qty", "jumlah")).toInt().coerceAtLeast(1)
            val revenue = parseLongCell(col(5, "omzet_penjualan", "omzet", "total")).coerceAtLeast(0L)
            val matchedProd = byCodeOrId[code.lowercase()] ?: byName[name.trim().lowercase()]
            val unitPrice = if (revenue > 0L) (revenue / qty).coerceAtLeast(0L) else (matchedProd?.hargaJual ?: 0L)
            val subtotal = if (revenue > 0L) revenue else unitPrice * qty
            CartItem(
                productId = matchedProd?.id ?: code.ifBlank { "IMP-SKU-${idx + 1}" },
                kodeBarcode = matchedProd?.kodeBarcode ?: code,
                namaProduk = name,
                hargaJual = unitPrice,
                qty = qty,
                satuan = unit,
                customSubtotal = subtotal
            )
        }
        if (cartItems.isEmpty()) return null
        val grandTotal = cartItems.sumOf { it.subtotal }
        return TransactionRecord(
            idTransaksi = Formatters.generateId("IMP-SKU"),
            tanggal = Formatters.todayDate(),
            waktu = Formatters.currentTime(),
            kasir = "Impor Laporan",
            metodePesanan = "Impor Produk Terjual",
            metodeBayar = "Tunai",
            totalHarga = grandTotal,
            bayar = grandTotal,
            kembalian = 0L,
            status = "Selesai",
            detailItemJson = TransactionRecord.encodeDetailJson(
                items = cartItems,
                customerNote = "Impor ${cartItems.size} SKU terjual"
            )
        )
    }

    fun parseProducts(rawRows: List<List<String>>): List<Product> {
        if (rawRows.isEmpty()) return emptyList()
        val (headerMap, dataRows, isEkonom) = splitHeaderAndRows(
            rawRows,
            listOf("nama_produk", "kode_barcode", "harga_jual", "stok")
        )
        return dataRows.mapNotNull { row ->
            if (isEkonom) {
                val colDateMeta = readEkonomCol(row, headerMap, 1)
                val expRaw = Regex("""exp:([^\s|]+)""", RegexOption.IGNORE_CASE).find(colDateMeta)?.groupValues?.get(1).orEmpty()
                val hppMeta = Regex("""HPP:(\d+)""", RegexOption.IGNORE_CASE).find(colDateMeta)?.groupValues?.get(1)?.toLongOrNull()
                val barcode = readEkonomCol(row, headerMap, 2).ifBlank { Formatters.generateBarcodeNumber() }
                val (nama, satuan) = splitNameAndBracketUnit(readEkonomCol(row, headerMap, 3))
                if (nama.isBlank()) return@mapNotNull null
                val kategori = readEkonomCol(row, headerMap, 4).ifBlank { "Umum" }
                val stokRaw = readEkonomCol(row, headerMap, 5)
                val stok = if (stokRaw.contains("tak terbatas", true) || stokRaw.trim() == "-1") {
                    Product.UNLIMITED_STOCK
                } else {
                    parseLongCell(stokRaw).toInt().coerceAtLeast(0)
                }
                val hargaJual = kotlin.math.abs(parseLongCell(readEkonomCol(row, headerMap, 6)))
                val modalTotal = kotlin.math.abs(parseLongCell(readEkonomCol(row, headerMap, 8)))
                val hargaBeli = hppMeta ?: if (stok > 0) (modalTotal / stok) else 0L
                val expiredDate = if (expRaw == "-") "" else normalizeDateCell(expRaw.ifBlank { colDateMeta })
                return@mapNotNull Product(
                    id = Formatters.generateId("PRD"),
                    kodeBarcode = barcode,
                    namaProduk = nama,
                    kategori = kategori,
                    hargaBeli = hargaBeli,
                    hargaJual = hargaJual,
                    stok = stok,
                    satuan = satuan,
                    fotoUrl = "",
                    expiredDate = expiredDate
                )
            }

            fun col(pos: Int, vararg names: String): String = readCol(row, headerMap, pos, *names)
            val nama = col(1, "nama_produk", "nama", "produk")
            if (nama.isBlank()) return@mapNotNull null
            val barcode = col(0, "kode_barcode", "barcode", "kode").ifBlank { Formatters.generateBarcodeNumber() }
            val kategori = col(2, "kategori", "category").ifBlank { "Umum" }
            val hargaBeli = parseLongCell(col(3, "harga_beli", "hpp", "modal")).coerceAtLeast(0L)
            val hargaJual = parseLongCell(col(4, "harga_jual", "harga")).coerceAtLeast(0L)
            val stokRaw = col(5, "stok", "stock", "qty")
            val stok = if (stokRaw.contains("tak terbatas", true) || stokRaw.trim() == "-1") {
                Product.UNLIMITED_STOCK
            } else {
                parseLongCell(stokRaw).toInt().coerceAtLeast(0)
            }
            val satuan = col(6, "satuan", "unit").ifBlank { "pcs" }
            val expiredDate = normalizeDateCell(col(7, "expired_date", "tanggal_kadaluarsa", "expired"))
            Product(
                id = Formatters.generateId("PRD"),
                kodeBarcode = barcode,
                namaProduk = nama,
                kategori = kategori,
                hargaBeli = hargaBeli,
                hargaJual = hargaJual,
                stok = stok,
                satuan = satuan,
                fotoUrl = "",
                expiredDate = expiredDate
            )
        }
    }

    fun parseStockMovements(
        rawRows: List<List<String>>,
        existingProducts: List<Product>
    ): List<StockMovement> {
        if (rawRows.isEmpty()) return emptyList()
        val (headerMap, dataRows, isEkonom) = splitHeaderAndRows(
            rawRows,
            listOf("nama_produk", "jenis", "perubahan_qty", "stok_sesudah")
        )
        val byName = existingProducts.associateBy { it.namaProduk.trim().lowercase() }
        return dataRows.mapNotNull { row ->
            if (isEkonom) {
                val (tanggal, waktu) = splitDateAndTime(readEkonomCol(row, headerMap, 1))
                val noRef = readEkonomCol(row, headerMap, 2)
                val descParts = readEkonomCol(row, headerMap, 3).split("|").map { it.trim() }
                val namaProduk = descParts.getOrNull(0).orEmpty()
                if (namaProduk.isBlank()) return@mapNotNull null
                val matched = byName[namaProduk.lowercase()]
                val stockRange = descParts.getOrNull(1).orEmpty()
                val stokSebelum = Regex("""Awal:(-?\d+)""").find(stockRange)?.groupValues?.get(1)?.toIntOrNull() ?: 0
                val stokSesudah = Regex("""Akhir:(-?\d+)""").find(stockRange)?.groupValues?.get(1)?.toIntOrNull() ?: 0
                val catatan = descParts.getOrNull(2).orEmpty()
                val catParts = readEkonomCol(row, headerMap, 4).split("|").map { it.trim() }
                val jenis = catParts.getOrNull(0)?.takeIf { it.isNotBlank() }?.uppercase() ?: "MASUK"
                val supplier = catParts.getOrNull(1)?.takeUnless { it == "-" }.orEmpty()
                val petugas = catParts.getOrNull(2)?.takeIf { it.isNotBlank() } ?: "Owner"
                val qtyDelta = parseSignedIntCell(readEkonomCol(row, headerMap, 5))
                return@mapNotNull StockMovement(
                    id = Formatters.generateId("MOV"),
                    productId = matched?.id ?: "",
                    namaProduk = namaProduk,
                    jenis = jenis,
                    qtyPerubahan = qtyDelta,
                    stokSebelum = stokSebelum,
                    stokSesudah = stokSesudah,
                    hargaSatuan = matched?.hargaBeli ?: kotlin.math.abs(parseLongCell(readEkonomCol(row, headerMap, 6))),
                    supplierNama = supplier,
                    noReferensi = noRef,
                    petugas = petugas,
                    catatan = catatan,
                    tanggal = tanggal,
                    waktu = waktu
                )
            }

            fun col(pos: Int, vararg names: String): String = readCol(row, headerMap, pos, *names)
            val namaProduk = col(2, "nama_produk", "produk")
            if (namaProduk.isBlank()) return@mapNotNull null
            val matched = byName[namaProduk.trim().lowercase()]
            val jenis = col(3, "jenis", "tipe").ifBlank { "MASUK" }.uppercase()
            val qtyDelta = parseSignedIntCell(col(4, "perubahan_qty", "qty", "perubahan"))
            val stokSebelum = parseSignedIntCell(col(5, "stok_sebelum", "sebelum"))
            val stokSesudah = parseSignedIntCell(col(6, "stok_sesudah", "sesudah"))
            StockMovement(
                id = Formatters.generateId("MOV"),
                productId = matched?.id ?: "",
                namaProduk = namaProduk,
                jenis = jenis,
                qtyPerubahan = qtyDelta,
                stokSebelum = stokSebelum,
                stokSesudah = stokSesudah,
                hargaSatuan = matched?.hargaBeli ?: 0L,
                supplierNama = col(7, "supplier", "pemasok"),
                noReferensi = col(8, "no_referensi", "referensi"),
                petugas = col(9, "petugas", "kasir").ifBlank { "Owner" },
                catatan = col(10, "catatan", "keterangan"),
                tanggal = normalizeDateCell(col(0, "tanggal")).ifBlank { Formatters.todayDate() },
                waktu = col(1, "waktu").ifBlank { Formatters.currentTime() }
            )
        }
    }

    fun parseProductExpiryUpdates(
        rawRows: List<List<String>>,
        existingProducts: List<Product>
    ): List<Product> {
        if (rawRows.isEmpty()) return emptyList()
        val (headerMap, dataRows, isEkonom) = splitHeaderAndRows(
            rawRows,
            listOf("id_produk", "nama_produk", "tanggal_kadaluarsa", "kode_barcode")
        )
        val byId = existingProducts.associateBy { it.id.lowercase() }
        val byBarcode = existingProducts.filter { it.kodeBarcode.isNotBlank() }.associateBy { it.kodeBarcode.lowercase() }
        val byName = existingProducts.associateBy { it.namaProduk.trim().lowercase() }

        return dataRows.mapNotNull { row ->
            if (isEkonom) {
                val rawExp = readEkonomCol(row, headerMap, 1)
                val normalizedExp = if (rawExp == "-") "" else normalizeDateCell(rawExp)
                val refParts = readEkonomCol(row, headerMap, 2).split("|").map { it.trim() }
                val id = refParts.getOrNull(0).orEmpty()
                val barcode = refParts.getOrNull(1).orEmpty()
                val (name, unit) = splitNameAndBracketUnit(readEkonomCol(row, headerMap, 3))
                if (name.isBlank() && id.isBlank() && barcode.isBlank()) return@mapNotNull null
                val existing = byId[id.lowercase()]
                    ?: byBarcode[barcode.lowercase()]
                    ?: byName[name.trim().lowercase()]
                return@mapNotNull if (existing != null) {
                    existing.copy(expiredDate = normalizedExp)
                } else if (name.isNotBlank()) {
                    val stokRaw = readEkonomCol(row, headerMap, 5)
                    val stok = if (stokRaw.contains("tak terbatas", true) || stokRaw.trim() == "-1") {
                        Product.UNLIMITED_STOCK
                    } else {
                        parseLongCell(stokRaw).toInt().coerceAtLeast(0)
                    }
                    Product(
                        id = id.ifBlank { Formatters.generateId("PRD") },
                        kodeBarcode = barcode.ifBlank { Formatters.generateBarcodeNumber() },
                        namaProduk = name,
                        kategori = readEkonomCol(row, headerMap, 4).ifBlank { "Umum" },
                        hargaBeli = 0L,
                        hargaJual = kotlin.math.abs(parseLongCell(readEkonomCol(row, headerMap, 6))),
                        stok = stok,
                        satuan = unit,
                        fotoUrl = "",
                        expiredDate = normalizedExp
                    )
                } else null
            }

            fun col(pos: Int, vararg names: String): String = readCol(row, headerMap, pos, *names)
            val id = col(0, "id_produk", "id")
            val barcode = col(1, "kode_barcode", "barcode")
            val name = col(2, "nama_produk", "nama", "produk")
            val rawExp = col(6, "tanggal_kadaluarsa", "expired_date", "expired")
            val normalizedExp = normalizeDateCell(rawExp)
            if (name.isBlank() && id.isBlank() && barcode.isBlank()) return@mapNotNull null

            val existing = byId[id.lowercase()]
                ?: byBarcode[barcode.lowercase()]
                ?: byName[name.trim().lowercase()]

            if (existing != null) {
                existing.copy(expiredDate = normalizedExp)
            } else if (name.isNotBlank()) {
                val stokRaw = col(4, "stok")
                val stok = if (stokRaw.contains("tak terbatas", true) || stokRaw.trim() == "-1") {
                    Product.UNLIMITED_STOCK
                } else {
                    parseLongCell(stokRaw).toInt().coerceAtLeast(0)
                }
                Product(
                    id = id.ifBlank { Formatters.generateId("PRD") },
                    kodeBarcode = barcode.ifBlank { Formatters.generateBarcodeNumber() },
                    namaProduk = name,
                    kategori = col(3, "kategori").ifBlank { "Umum" },
                    hargaBeli = 0L,
                    hargaJual = 0L,
                    stok = stok,
                    satuan = col(5, "satuan").ifBlank { "pcs" },
                    fotoUrl = "",
                    expiredDate = normalizedExp
                )
            } else null
        }
    }

    fun parseCashFlows(rawRows: List<List<String>>): List<CashFlowRecord> {
        if (rawRows.isEmpty()) return emptyList()
        val (headerMap, dataRows, isEkonom) = splitHeaderAndRows(
            rawRows,
            listOf("id_kas", "jenis_transaksi", "nominal", "keterangan")
        )
        return dataRows.mapNotNull { row ->
            if (isEkonom) {
                val (tanggal, waktu) = splitDateAndTime(readEkonomCol(row, headerMap, 1))
                val id = readEkonomCol(row, headerMap, 2).ifBlank { Formatters.generateId("KAS") }
                val keterangan = readEkonomCol(row, headerMap, 3)
                val catParts = readEkonomCol(row, headerMap, 4).split("|").map { it.trim() }
                val rawJenis = catParts.getOrNull(0).orEmpty()
                val rawMetode = catParts.getOrNull(1).orEmpty()
                val petugas = catParts.getOrNull(2)?.takeIf { it.isNotBlank() } ?: "Owner"
                val nominal = kotlin.math.abs(parseLongCell(readEkonomCol(row, headerMap, 6)))
                    .takeIf { it > 0L }
                    ?: kotlin.math.abs(parseLongCell(readEkonomCol(row, headerMap, 9)))
                if (nominal <= 0L && keterangan.isBlank()) return@mapNotNull null
                val jenis = if (rawJenis.contains("keluar", true) || rawJenis.contains("out", true) ||
                    parseLongCell(readEkonomCol(row, headerMap, 8)) > 0L
                ) "Keluar" else "Masuk"
                val metode = if (rawMetode.contains("non", true) || rawMetode.contains("qris", true) || rawMetode.contains("transfer", true)) {
                    "Non-Tunai"
                } else "Tunai"
                return@mapNotNull CashFlowRecord(
                    idKas = id,
                    tanggal = tanggal,
                    waktu = waktu,
                    jenisTransaksi = jenis,
                    metode = metode,
                    nominal = nominal,
                    keterangan = keterangan.ifBlank { "Impor Arus Kas" },
                    inputOleh = petugas
                )
            }

            fun col(pos: Int, vararg names: String): String = readCol(row, headerMap, pos, *names)
            val nominal = kotlin.math.abs(parseLongCell(col(5, "nominal", "jumlah", "amount")))
            val keterangan = col(6, "keterangan", "catatan", "uraian")
            if (nominal <= 0L && keterangan.isBlank()) return@mapNotNull null
            val rawJenis = col(3, "jenis_transaksi", "jenis", "tipe")
            val jenis = if (rawJenis.contains("keluar", true) || rawJenis.contains("out", true)) "Keluar" else "Masuk"
            val rawMetode = col(4, "metode", "pembayaran")
            val metode = if (rawMetode.contains("non", true) || rawMetode.contains("qris", true) || rawMetode.contains("transfer", true)) "Non-Tunai" else "Tunai"
            CashFlowRecord(
                idKas = col(0, "id_kas", "id").ifBlank { Formatters.generateId("KAS") },
                tanggal = normalizeDateCell(col(1, "tanggal")).ifBlank { Formatters.todayDate() },
                waktu = col(2, "waktu").ifBlank { Formatters.currentTime() },
                jenisTransaksi = jenis,
                metode = metode,
                nominal = nominal,
                keterangan = keterangan.ifBlank { "Impor Arus Kas" },
                inputOleh = col(7, "input_oleh", "petugas", "kasir").ifBlank { "Owner" }
            )
        }
    }

    fun parseShiftClosings(rawRows: List<List<String>>): List<ShiftClosingRecord> {
        if (rawRows.isEmpty()) return emptyList()
        val (headerMap, dataRows, isEkonom) = splitHeaderAndRows(
            rawRows,
            listOf("kasir", "modal_awal", "kas_fisik", "penjualan_tunai")
        )
        return dataRows.mapNotNull { row ->
            if (isEkonom) {
                val (tanggal, waktu) = splitDateAndTime(readEkonomCol(row, headerMap, 1))
                val id = readEkonomCol(row, headerMap, 2).ifBlank { Formatters.generateId("TK") }
                val desc = readEkonomCol(row, headerMap, 3)
                val catParts = readEkonomCol(row, headerMap, 4).split("|").map { it.trim() }
                val kasir = catParts.getOrNull(1)?.takeIf { it.isNotBlank() } ?: "Kasir"
                val totalTrx = parseLongCell(readEkonomCol(row, headerMap, 5)).toInt().coerceAtLeast(0)
                val modalAwal = Regex("""Modal:(\d+)""").find(desc)?.groupValues?.get(1)?.toLongOrNull()
                    ?: kotlin.math.abs(parseLongCell(readEkonomCol(row, headerMap, 6)))
                val penjualanTunai = Regex("""Tunai:(\d+)""").find(desc)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
                val penjualanNonTunai = Regex("""NonTunai:(\d+)""").find(desc)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
                val kasMasukTunai = Regex("""In:(\d+)""").find(desc)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
                val kasKeluarTunai = Regex("""Out:(\d+)""").find(desc)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
                val catatan = desc.substringAfterLast("|", "").trim()
                val kasFisik = kotlin.math.abs(parseLongCell(readEkonomCol(row, headerMap, 9)))
                if (kasir.isBlank() && kasFisik <= 0L) return@mapNotNull null
                val kasSeharusnya = (modalAwal + penjualanTunai + kasMasukTunai - kasKeluarTunai).coerceAtLeast(0L)
                return@mapNotNull ShiftClosingRecord(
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
                    selisih = kasFisik - kasSeharusnya,
                    totalTransaksi = totalTrx,
                    catatan = catatan
                )
            }

            fun col(pos: Int, vararg names: String): String = readCol(row, headerMap, pos, *names)
            val kasir = col(3, "kasir", "petugas")
            val kasFisik = parseLongCell(col(10, "kas_fisik", "fisik"))
            if (kasir.isBlank() && kasFisik <= 0L) return@mapNotNull null
            val modalAwal = parseLongCell(col(4, "modal_awal", "modal"))
            val penjualanTunai = parseLongCell(col(5, "penjualan_tunai", "tunai"))
            val penjualanNonTunai = parseLongCell(col(6, "penjualan_non_tunai", "non_tunai"))
            val kasMasukTunai = parseLongCell(col(7, "kas_masuk_tunai", "kas_masuk"))
            val kasKeluarTunai = parseLongCell(col(8, "kas_keluar_tunai", "kas_keluar"))
            val rawSeharusnya = col(9, "kas_seharusnya", "seharusnya")
            val kasSeharusnya = if (rawSeharusnya.isNotBlank()) {
                parseLongCell(rawSeharusnya)
            } else {
                (modalAwal + penjualanTunai + kasMasukTunai - kasKeluarTunai).coerceAtLeast(0L)
            }
            val rawSelisih = col(11, "selisih")
            val selisih = if (rawSelisih.isNotBlank()) {
                parseLongCell(rawSelisih)
            } else {
                kasFisik - kasSeharusnya
            }
            ShiftClosingRecord(
                id = col(0, "id").ifBlank { Formatters.generateId("TK") },
                tanggal = normalizeDateCell(col(1, "tanggal")).ifBlank { Formatters.todayDate() },
                waktu = col(2, "waktu").ifBlank { Formatters.currentTime() },
                kasir = kasir.ifBlank { "Kasir" },
                modalAwal = modalAwal,
                penjualanTunai = penjualanTunai,
                penjualanNonTunai = penjualanNonTunai,
                kasMasukTunai = kasMasukTunai,
                kasKeluarTunai = kasKeluarTunai,
                kasSeharusnya = kasSeharusnya,
                kasFisik = kasFisik,
                selisih = selisih,
                totalTransaksi = parseLongCell(col(12, "total_transaksi")).toInt().coerceAtLeast(0),
                catatan = col(13, "catatan", "keterangan")
            )
        }
    }

    fun parseFinancialTotalBundle(rawRows: List<List<String>>): FinancialTotalImportBundle {
        if (rawRows.isEmpty()) return FinancialTotalImportBundle(emptyList(), emptyList())
        val (headerMap, dataRows, isEkonom) = splitHeaderAndRows(
            rawRows,
            listOf("kategori", "nominal_masuk", "nominal_keluar", "uraian_pelanggan")
        )
        val transactions = mutableListOf<TransactionRecord>()
        val cashFlows = mutableListOf<CashFlowRecord>()

        dataRows.forEachIndexed { idx, row ->
            if (isEkonom) {
                val (tanggal, waktu) = splitDateAndTime(readEkonomCol(row, headerMap, 1))
                val id = readEkonomCol(row, headerMap, 2)
                val descParts = readEkonomCol(row, headerMap, 3).split("|").map { it.trim() }
                val catParts = readEkonomCol(row, headerMap, 4).split("|").map { it.trim() }
                val kind = catParts.getOrNull(0).orEmpty()
                val metode = catParts.getOrNull(1)?.takeIf { it.isNotBlank() } ?: "Tunai"
                val bruto = kotlin.math.abs(parseLongCell(readEkonomCol(row, headerMap, 7)))
                val beban = kotlin.math.abs(parseLongCell(readEkonomCol(row, headerMap, 8)))

                when {
                    kind.contains("kas masuk", true) -> {
                        if (bruto > 0L) {
                            cashFlows.add(
                                CashFlowRecord(
                                    idKas = id.ifBlank { Formatters.generateId("KAS") },
                                    tanggal = tanggal,
                                    waktu = waktu,
                                    jenisTransaksi = "Masuk",
                                    metode = if (metode.contains("non", true)) "Non-Tunai" else "Tunai",
                                    nominal = bruto,
                                    keterangan = descParts.firstOrNull().orEmpty().ifBlank { "Impor Kas Masuk" },
                                    inputOleh = catParts.getOrNull(2)?.takeIf { it.isNotBlank() } ?: "Owner"
                                )
                            )
                        }
                    }
                    kind.contains("kas keluar", true) || (beban > 0L && bruto == 0L) -> {
                        val amount = if (beban > 0L) beban else bruto
                        if (amount > 0L) {
                            cashFlows.add(
                                CashFlowRecord(
                                    idKas = id.ifBlank { Formatters.generateId("KAS") },
                                    tanggal = tanggal,
                                    waktu = waktu,
                                    jenisTransaksi = "Keluar",
                                    metode = if (metode.contains("non", true)) "Non-Tunai" else "Tunai",
                                    nominal = amount,
                                    keterangan = descParts.firstOrNull().orEmpty().ifBlank { "Impor Kas Keluar" },
                                    inputOleh = catParts.getOrNull(2)?.takeIf { it.isNotBlank() } ?: "Owner"
                                )
                            )
                        }
                    }
                    bruto > 0L -> {
                        val status = catParts.getOrNull(2)?.takeIf { it.isNotBlank() } ?: "Selesai"
                        val kasir = catParts.getOrNull(3)?.takeIf { it.isNotBlank() } ?: "Owner"
                        val customer = descParts.getOrNull(0).orEmpty()
                        val itemText = descParts.getOrNull(1).orEmpty()
                        val note = descParts.getOrNull(2).orEmpty()
                        val parsedItems = parseCartItemsSummary(itemText).ifEmpty {
                            listOf(CartItem("IMP-TOT-${idx + 1}", "", customer.ifBlank { "Penjualan Impor" }, bruto, 1, "trx"))
                        }
                        val isDone = status.equals("Selesai", true) || status.equals("Lunas", true)
                        transactions.add(
                            TransactionRecord(
                                idTransaksi = id.ifBlank { Formatters.generateId("TRX") },
                                tanggal = tanggal,
                                waktu = waktu,
                                kasir = kasir,
                                metodePesanan = "Bayar Langsung",
                                metodeBayar = metode,
                                totalHarga = bruto,
                                bayar = if (isDone) bruto else 0L,
                                kembalian = 0L,
                                status = status,
                                detailItemJson = TransactionRecord.encodeDetailJson(
                                    items = parsedItems,
                                    customerName = customer,
                                    customerNote = note
                                )
                            )
                        )
                    }
                }
                return@forEachIndexed
            }

            fun col(pos: Int, vararg names: String): String = readCol(row, headerMap, pos, *names)
            val kategori = col(0, "kategori", "jenis", "tipe")
            val id = col(1, "id_referensi", "id")
            val tanggal = normalizeDateCell(col(2, "tanggal")).ifBlank { Formatters.todayDate() }
            val waktu = col(3, "waktu").ifBlank { Formatters.currentTime() }
            val petugas = col(4, "kasir_petugas", "kasir", "petugas").ifBlank { "Owner" }
            val uraian = col(5, "uraian_pelanggan", "pelanggan", "uraian")
            val metode = col(6, "metode", "metode_bayar").ifBlank { "Tunai" }
            val masuk = kotlin.math.abs(parseLongCell(col(7, "nominal_masuk", "masuk", "debit")))
            val keluar = kotlin.math.abs(parseLongCell(col(8, "nominal_keluar", "keluar", "kredit")))
            val status = col(9, "status").ifBlank { "Selesai" }
            val ket = col(10, "keterangan", "catatan")

            when {
                kategori.contains("kas masuk", true) || (kategori.contains("masuk", true) && !kategori.contains("penjualan", true)) -> {
                    if (masuk > 0L) {
                        cashFlows.add(
                            CashFlowRecord(
                                idKas = id.ifBlank { Formatters.generateId("KAS") },
                                tanggal = tanggal,
                                waktu = waktu,
                                jenisTransaksi = "Masuk",
                                metode = if (metode.contains("non", true)) "Non-Tunai" else "Tunai",
                                nominal = masuk,
                                keterangan = uraian.ifBlank { ket }.ifBlank { "Impor Kas Masuk" },
                                inputOleh = petugas
                            )
                        )
                    }
                }
                kategori.contains("kas keluar", true) || kategori.contains("keluar", true) || keluar > 0L && masuk == 0L -> {
                    val amount = if (keluar > 0L) keluar else masuk
                    if (amount > 0L) {
                        cashFlows.add(
                            CashFlowRecord(
                                idKas = id.ifBlank { Formatters.generateId("KAS") },
                                tanggal = tanggal,
                                waktu = waktu,
                                jenisTransaksi = "Keluar",
                                metode = if (metode.contains("non", true)) "Non-Tunai" else "Tunai",
                                nominal = amount,
                                keterangan = uraian.ifBlank { ket }.ifBlank { "Impor Kas Keluar" },
                                inputOleh = petugas
                            )
                        )
                    }
                }
                masuk > 0L || uraian.isNotBlank() -> {
                    val parsedItems = parseCartItemsSummary(ket.substringAfter("|", ket)).ifEmpty {
                        listOf(
                            CartItem(
                                productId = "IMP-TOT-${idx + 1}",
                                kodeBarcode = "",
                                namaProduk = uraian.ifBlank { "Penjualan Impor" },
                                hargaJual = masuk,
                                qty = 1,
                                satuan = "trx"
                            )
                        )
                    }
                    val noteOnly = if (ket.contains("|")) ket.substringBefore("|").trim() else ket
                    val isDone = status.equals("Selesai", true) || status.equals("Lunas", true)
                    transactions.add(
                        TransactionRecord(
                            idTransaksi = id.ifBlank { Formatters.generateId("TRX") },
                            tanggal = tanggal,
                            waktu = waktu,
                            kasir = petugas,
                            metodePesanan = "Bayar Langsung",
                            metodeBayar = metode,
                            totalHarga = masuk,
                            bayar = if (isDone) masuk else 0L,
                            kembalian = 0L,
                            status = status,
                            detailItemJson = TransactionRecord.encodeDetailJson(
                                items = parsedItems,
                                customerName = uraian,
                                customerNote = noteOnly
                            )
                        )
                    )
                }
            }
        }
        return FinancialTotalImportBundle(transactions = transactions, cashFlows = cashFlows)
    }

    // --- Cell / Text / Date Parsing Utilities ---

    fun formatCartItemsSummary(items: List<CartItem>): String {
        if (items.isEmpty()) return ""
        return items.joinToString("; ") { item ->
            "${item.namaProduk} x${item.qty} @${item.hargaJual} (${item.satuan.ifBlank { "pcs" }})"
        }
    }

    fun parseCartItemsSummary(raw: String): List<CartItem> {
        val clean = raw.trim()
        if (clean.isBlank()) return emptyList()
        if (clean.startsWith("[")) {
            return TransactionRecord(
                idTransaksi = "", tanggal = "", waktu = "", kasir = "",
                metodePesanan = "", metodeBayar = "", totalHarga = 0L,
                bayar = 0L, kembalian = 0L, status = "", detailItemJson = clean
            ).parseItems()
        }
        val regex = Regex("""^(.+?)\s+x(\d+)\s*(?:@\s*([\d.,]+))?(?:\s*\(([^)]+)\))?$""", RegexOption.IGNORE_CASE)
        return clean.split(";").mapIndexedNotNull { idx, part ->
            val token = part.trim()
            if (token.isBlank()) return@mapIndexedNotNull null
            val m = regex.matchEntire(token)
            if (m != null) {
                val name = m.groupValues[1].trim()
                val qty = m.groupValues[2].toIntOrNull()?.coerceAtLeast(1) ?: 1
                val price = parseLongCell(m.groupValues[3]).coerceAtLeast(0L)
                val unit = m.groupValues[4].trim().ifBlank { "pcs" }
                CartItem(
                    productId = "IMP-SKU-${idx + 1}",
                    kodeBarcode = "",
                    namaProduk = name,
                    hargaJual = price,
                    qty = qty,
                    satuan = unit
                )
            } else {
                CartItem(
                    productId = "IMP-SKU-${idx + 1}",
                    kodeBarcode = "",
                    namaProduk = token,
                    hargaJual = 0L,
                    qty = 1,
                    satuan = "pcs"
                )
            }
        }
    }

    fun parseLongCell(raw: String?): Long {
        val s = raw.orEmpty()
            .replace("Rp", "", ignoreCase = true)
            .replace("IDR", "", ignoreCase = true)
            .trim()
        if (s.isBlank() || s == "-") return 0L
        val negative = s.startsWith("-")
        val unsigned = s.removePrefix("-").removePrefix("+").trim()
        if (unsigned.matches(Regex("""^\d+\.\d{1,2}$"""))) {
            val v = unsigned.toDoubleOrNull()?.toLong() ?: 0L
            return if (negative) -v else v
        }
        if (unsigned.matches(Regex("""^\d+(,\d{1,2})?$""")) && unsigned.contains(",")) {
            val v = unsigned.replace(',', '.').toDoubleOrNull()?.toLong() ?: 0L
            return if (negative) -v else v
        }
        val digits = unsigned.filter { it.isDigit() }
        val v = digits.toLongOrNull() ?: 0L
        return if (negative) -v else v
    }

    fun parseSignedIntCell(raw: String?): Int {
        val v = parseLongCell(raw)
        return v.coerceIn(Int.MIN_VALUE.toLong(), Int.MAX_VALUE.toLong()).toInt()
    }

    fun normalizeDateCell(raw: String?): String {
        val s = raw.orEmpty().trim()
        if (s.isBlank() || s == "-") return ""
        val serialCandidate = if (s.matches(Regex("""^\d+(\.0+)?$"""))) {
            s.toDoubleOrNull()?.toInt()
        } else null
        if (serialCandidate != null && serialCandidate in 20000..80000) {
            val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"), Locale.US).apply {
                set(1899, Calendar.DECEMBER, 30, 0, 0, 0)
                set(Calendar.MILLISECOND, 0)
                add(Calendar.DAY_OF_YEAR, serialCandidate)
            }
            return SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }.format(cal.time)
        }
        val patterns = listOf("yyyy-MM-dd", "yyyy/MM/dd", "dd-MM-yyyy", "dd/MM/yyyy", "yyyy-MM-dd HH:mm")
        for (pattern in patterns) {
            try {
                val parser = SimpleDateFormat(pattern, Locale.US).apply { isLenient = false }
                val parsed = parser.parse(s.take(16))
                if (parsed != null) {
                    return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(parsed)
                }
            } catch (_: Exception) {
            }
        }
        return if (s.matches(Regex("""^\d{4}-\d{2}-\d{2}.*"""))) s.take(10) else ""
    }

    fun normalizeMonthCell(raw: String?): String {
        val s = raw.orEmpty().trim()
        if (s.isBlank()) return ""
        if (s.matches(Regex("""^\d{4}[-/]\d{2}([-/]\d{2}.*)?$"""))) {
            return s.take(7).replace('/', '-')
        }
        val mYMatch = Regex("""^(\d{1,2})[-/](\d{4})$""").matchEntire(s)
        if (mYMatch != null) {
            val m = mYMatch.groupValues[1].padStart(2, '0')
            val y = mYMatch.groupValues[2]
            return "$y-$m"
        }
        val normalizedDate = normalizeDateCell(s)
        return if (normalizedDate.length >= 7) normalizedDate.take(7) else ""
    }

    private fun splitDateAndTime(raw: String): Pair<String, String> {
        val tokens = raw.trim().split(Regex("""\s+""")).filter { it.isNotBlank() }
        val date = normalizeDateCell(tokens.getOrNull(0)).ifBlank { Formatters.todayDate() }
        val time = tokens.getOrNull(1)?.takeIf { it.contains(":") } ?: Formatters.currentTime()
        return date to time
    }

    private fun splitNameAndBracketUnit(raw: String): Pair<String, String> {
        val m = Regex("""^(.+?)\s*\[([^\]]+)]$""").matchEntire(raw.trim())
        return if (m != null) {
            m.groupValues[1].trim() to m.groupValues[2].trim().ifBlank { "pcs" }
        } else {
            raw.trim() to "pcs"
        }
    }

    private data class SplitHeaderResult(
        val headerMap: Map<String, Int>,
        val dataRows: List<List<String>>,
        val isEkonomPro: Boolean
    )

    private fun splitHeaderAndRows(
        rawRows: List<List<String>>,
        knownHeaderKeys: List<String>
    ): SplitHeaderResult {
        val scanLimit = minOf(rawRows.size, 12)
        // Pass 1: Prioritaskan deteksi header standar 10-kolom Ekonom Pro
        for (rowIdx in 0 until scanLimit) {
            val row = rawRows[rowIdx]
            if (EkonomProReport.isHeaderRow(row)) {
                val map = buildHeaderIndexMap(row)
                val remaining = rawRows.drop(rowIdx + 1)
                    .filter { r -> r.any { it.isNotBlank() } && !EkonomProReport.isBannerOrSummaryRow(r) }
                return SplitHeaderResult(map, remaining, isEkonomPro = true)
            }
        }
        // Pass 2: Deteksi header format klasik (lewati baris banner/KPI Ekonom Pro)
        for (rowIdx in 0 until scanLimit) {
            val row = rawRows[rowIdx]
            if (EkonomProReport.isBannerOrSummaryRow(row)) continue
            val normalized = row.map { normalizeHeaderKey(it) }
            val isLegacyHeader = normalized.any { cell ->
                knownHeaderKeys.any { key -> cell == key || cell.contains(key) }
            }
            if (isLegacyHeader) {
                val map = buildHeaderIndexMap(row)
                val remaining = rawRows.drop(rowIdx + 1)
                    .filter { r -> r.any { it.isNotBlank() } && !EkonomProReport.isBannerOrSummaryRow(r) }
                return SplitHeaderResult(map, remaining, isEkonomPro = false)
            }
        }
        val filtered = rawRows.filter { r -> r.any { it.isNotBlank() } && !EkonomProReport.isBannerOrSummaryRow(r) }
        return SplitHeaderResult(emptyMap(), filtered, isEkonomPro = false)
    }

    private fun buildHeaderIndexMap(row: List<String>): Map<String, Int> = buildMap {
        row.forEachIndexed { idx, cell ->
            val key = normalizeHeaderKey(cell)
            if (key.isNotBlank() && !containsKey(key)) {
                put(key, idx)
            }
        }
    }

    private fun normalizeHeaderKey(raw: String): String =
        raw.trim()
            .lowercase()
            .replace(" ", "_")
            .replace("-", "_")
            .replace("/", "_")
            .replace("(", "")
            .replace(")", "")

    private fun readEkonomCol(row: List<String>, headerMap: Map<String, Int>, canonicalIndex: Int): String {
        val key = EkonomProReport.EKONOM_PRO_NORMALIZED_KEYS.getOrNull(canonicalIndex)
        if (key != null) {
            val mappedIdx = headerMap[key]
            if (mappedIdx != null) {
                return row.getOrNull(mappedIdx)?.trim().orEmpty()
            }
        }
        return row.getOrNull(canonicalIndex)?.trim().orEmpty()
    }

    private fun readCol(
        row: List<String>,
        headerMap: Map<String, Int>,
        fallbackPos: Int,
        vararg headerNames: String
    ): String {
        if (headerMap.isNotEmpty()) {
            for (name in headerNames) {
                val idx = headerMap[name]
                if (idx != null) {
                    return row.getOrNull(idx)?.trim().orEmpty()
                }
            }
        }
        return row.getOrNull(fallbackPos)?.trim().orEmpty()
    }
}
