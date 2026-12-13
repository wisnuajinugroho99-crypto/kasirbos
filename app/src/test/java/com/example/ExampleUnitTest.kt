package com.example

import com.example.data.local.CustomerEntity
import com.example.data.local.ProductEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionItemEntity
import com.example.data.remote.KasirRepository
import com.example.data.remote.PrivateApiClient
import com.example.domain.model.BusinessTemplates
import com.example.domain.model.CartItem
import com.example.domain.model.CashFlowRecord
import com.example.domain.model.Customer
import com.example.domain.model.CustomItemHistory
import com.example.domain.model.DashboardQuickMenu
import com.example.domain.model.PhoneNormalizer
import com.example.domain.model.Product
import com.example.domain.model.QUICK_CASH_NOMINALS
import com.example.domain.model.RECEIPT_PROMO_FOOTER
import com.example.domain.model.SplitBillCalculationInput
import com.example.domain.model.SplitBillCalculator
import com.example.domain.model.SplitOrderLine
import com.example.domain.model.SplitOrderParticipant
import com.example.domain.model.SplitPaymentMode
import com.example.domain.model.SplitPaymentPart
import com.example.domain.model.StoreSettings
import com.example.domain.model.TransactionRecord
import com.example.domain.model.UserAccount
import com.example.domain.model.addQuickCashNominal
import com.example.ui.viewmodel.KasirViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun financialSummaryCalculatesCashAndNonCashCorrectly() {
        val transactions = listOf(
            TransactionRecord("T1", "2026-11-30", "09:00", "Owner", "Bayar Langsung", "Tunai", 50000L, 50000L, 0L, "Selesai", "[]"),
            TransactionRecord("T2", "2026-11-30", "10:00", "Karyawan 1", "Bayar Langsung", "Non-Tunai", 75000L, 75000L, 0L, "Selesai", "[]"),
            TransactionRecord("T3", "2026-11-30", "11:00", "Karyawan 1", "Hutang", "-", 30000L, 0L, 0L, "Hutang", "[]")
        )
        val cashFlows = listOf(
            CashFlowRecord("K1", "2026-11-30", "08:00", "Masuk", "Tunai", 100000L, "Modal awal", "Owner"),
            CashFlowRecord("K2", "2026-11-30", "12:00", "Keluar", "Tunai", 20000L, "Beli es batu", "Karyawan 1")
        )

        val summary = KasirViewModel.computeSummary(transactions, cashFlows)

        assertEquals(125000L, summary.pemasukanPenjualan)
        assertEquals(100000L, summary.kasMasukLain)
        assertEquals(20000L, summary.kasKeluar)
        assertEquals(130000L, summary.saldoTunai)
        assertEquals(75000L, summary.saldoNonTunai)
        assertEquals(205000L, summary.totalSaldo)
        assertEquals(205000L, summary.labaBersih)
        assertEquals(2, summary.totalTransaksiSelesai)
    }

    @Test
    fun unlimitedStockDisplaysAndExcludedFromWarehouseTotals() {
        val unlimitedProduct = Product(
            id = "PRD-UNLIM",
            kodeBarcode = "899999",
            namaProduk = "Jasa Tambah Es",
            kategori = "Tambahan",
            hargaBeli = 500L,
            hargaJual = 2000L,
            stok = Product.UNLIMITED_STOCK,
            satuan = "porsi"
        )
        val finiteProduct = Product(
            id = "PRD-FIN",
            kodeBarcode = "899888",
            namaProduk = "Roti",
            kategori = "Makanan",
            hargaBeli = 5000L,
            hargaJual = 10000L,
            stok = 4,
            satuan = "pcs"
        )

        assertTrue(unlimitedProduct.isUnlimitedStock)
        assertFalse(finiteProduct.isUnlimitedStock)
        assertEquals("Tak Terbatas", unlimitedProduct.displayStock())
        assertEquals("4 pcs", finiteProduct.displayStock())
        assertEquals("4", finiteProduct.displayStock(includeUnit = false))

        val warehouseSummary = KasirRepository.computeWarehouseSummary(listOf(unlimitedProduct, finiteProduct))
        assertEquals(2, warehouseSummary.totalSku)
        assertEquals(4, warehouseSummary.totalUnit)
        assertEquals(20000L, warehouseSummary.totalAssetModal)
        assertEquals(0, warehouseSummary.outOfStockCount)
        assertEquals(1, warehouseSummary.lowStockCount)
    }

    @Test
    fun businessTemplatesCoverAll8Categories() {
        assertEquals(8, BusinessTemplates.all.size)
    }

    @Test
    fun whatsAppPhoneNormalizationConvertsIndonesianNumbers() {
        assertEquals("6281234567890", com.example.util.WhatsAppManager.normalizePhoneNumber("0812-3456-7890"))
        assertEquals("6281234567890", com.example.util.WhatsAppManager.normalizePhoneNumber("+62 812 3456 7890"))
        assertEquals("6281234567890", com.example.util.WhatsAppManager.normalizePhoneNumber("81234567890"))
    }

    @Test
    fun customerEntityRoundTripPreservesFieldsAndPendingFlag() {
        val customer = Customer(
            id = "CST-001",
            nama = "Budi Santoso",
            noTelepon = "08123456789",
            alamat = "Jl. Merdeka No. 10",
            catatan = "Pelanggan tetap",
            totalTransaksi = 4,
            totalBelanja = 240000L,
            totalHutang = 25000L,
            pendingSync = true
        )
        val entity = CustomerEntity.fromDomain(customer)
        val mappedBack = entity.toDomain()

        assertEquals(customer.id, mappedBack.id)
        assertEquals(customer.nama, mappedBack.nama)
        assertEquals(customer.noTelepon, mappedBack.noTelepon)
        assertEquals(customer.alamat, mappedBack.alamat)
        assertEquals(customer.catatan, mappedBack.catatan)
        assertEquals(customer.totalTransaksi, mappedBack.totalTransaksi)
        assertEquals(customer.totalBelanja, mappedBack.totalBelanja)
        assertEquals(customer.totalHutang, mappedBack.totalHutang)
        assertTrue(mappedBack.pendingSync)
    }

    @Test
    fun productAndTransactionEntitiesMapCorrectly() {
        val product = Product(
            id = "PRD-001",
            kodeBarcode = "8991234567890",
            namaProduk = "Kopi Susu Gula Aren",
            kategori = "Minuman",
            hargaBeli = 9000L,
            hargaJual = 18000L,
            stok = 40,
            satuan = "cup",
            fotoUrl = ""
        )
        val productEntity = ProductEntity.fromDomain(product, pendingSync = true)
        assertTrue(productEntity.pendingSync)
        assertEquals(product, productEntity.toDomain())

        val cartItem = CartItem(
            productId = product.id,
            kodeBarcode = product.kodeBarcode,
            namaProduk = product.namaProduk,
            hargaJual = product.hargaJual,
            qty = 3,
            satuan = product.satuan
        )
        val itemEntity = TransactionItemEntity.fromCartItem("TRX-100", cartItem)
        assertEquals("TRX-100", itemEntity.transactionId)
        assertEquals(54000L, itemEntity.subtotal)
        assertEquals(cartItem, itemEntity.toDomain())

        val trx = TransactionRecord(
            idTransaksi = "TRX-100",
            tanggal = "2026-11-30",
            waktu = "14:20",
            kasir = "Owner",
            metodePesanan = "Bayar Langsung",
            metodeBayar = "Tunai",
            totalHarga = 54000L,
            bayar = 60000L,
            kembalian = 6000L,
            status = "Selesai",
            detailItemJson = "[]",
            customerId = "CST-001"
        )
        val trxEntity = TransactionEntity.fromDomain(trx, pendingSync = true)
        assertTrue(trxEntity.pendingSync)
        assertEquals(trx, trxEntity.toDomain())
    }

    @Test
    fun resilientCoinPackageSyncPaymentModeAndGoogleSitesEmbedWorkCorrectly() {
        val now = 1_700_000_000_000L
        assertTrue(com.example.sync.ResilientCloudSyncLayer.isPackageSyncStale(0L, now))
        assertFalse(com.example.sync.ResilientCloudSyncLayer.isPackageSyncStale(now - 3_600_000L, now))
        assertTrue(
            com.example.sync.ResilientCloudSyncLayer.isPackageSyncStale(
                now - com.example.domain.model.CoinCacheCodec.PACKAGE_SYNC_INTERVAL_MS - 1L,
                now
            )
        )

        // Buat Pesanan appears right next to Bayar Langsung
        val modes = com.example.domain.model.PaymentOrderMode.entries
        assertEquals(com.example.domain.model.PaymentOrderMode.BAYAR_LANGSUNG, modes[0])
        assertEquals(com.example.domain.model.PaymentOrderMode.BUAT_PESANAN, modes[1])

        // Google Sites embed snippet contains responsive iframe and target URL
        val embedHtml = com.example.ui.components.buildGoogleSitesEmbedHtml(
            com.example.data.local.SessionPreferences.DEFAULT_WEB_APP_URL
        )
        assertTrue(embedHtml.contains("<iframe"))
        assertTrue(embedHtml.contains(com.example.data.local.SessionPreferences.DEFAULT_WEB_APP_URL))
    }

    @Test
    fun privateApiClientNormalizesUrlsBuildsTagsAndExtractsErrors() {
        assertEquals("https://mahika.mitraweb.it/kasirku", PrivateApiClient.DEFAULT_API_BASE_URL)
        assertEquals(
            "https://mahika.mitraweb.it",
            PrivateApiClient.normalizeBaseUrl("mahika.mitraweb.it/")
        )
        assertEquals(
            "HOSTING:mahika.mitraweb.it",
            PrivateApiClient.buildDatabaseTag("https://mahika.mitraweb.it/")
        )
        val errMsg = PrivateApiClient.extractReadableError(
            com.example.data.remote.PrivateApiException(
                statusCode = 422,
                message = "HTTP 422",
                body = """{"message":"Nomor HP sudah terdaftar di server."}"""
            )
        )
        assertEquals("Nomor HP sudah terdaftar di server.", errMsg)

        assertEquals("", PrivateApiClient.sanitizeClientKey("CONFIGURE_IN_SECRETS_PANEL"))
        assertEquals("", PrivateApiClient.sanitizeClientKey("  configure_in_secrets_panel  "))
        assertEquals("my-secret-key", PrivateApiClient.sanitizeClientKey("  my-secret-key  "))

        val clientKeyErr = PrivateApiClient.extractReadableError(
            com.example.data.remote.PrivateApiException(
                statusCode = 403,
                message = "HTTP 403",
                body = """{"message":"X-Client-Key tidak valid atau tidak disertakan."}"""
            )
        )
        assertTrue(clientKeyErr.contains("X-Client-Key tidak valid"))
        assertTrue(clientKeyErr.contains("Pengaturan Server"))
    }

    @Test
    fun splitBillCalculatorSupportsPatunganProportionalSharesAndRoundingParity() {
        val saya = SplitOrderParticipant(id = "P1", name = "Saya", method = "Tunai", paidAmount = 20000L)
        val teman = SplitOrderParticipant(id = "P2", name = "Teman", method = "QRIS", paidAmount = 0L)

        val sharedCoffee = SplitOrderLine(
            lineId = "L1",
            productId = "PRD-KOPI",
            kodeBarcode = "89901",
            namaProduk = "Es Kopi Susu",
            satuan = "cup",
            unitPrice = 18000L,
            originalPrice = 20000L,
            discountPerUnit = 2000L,
            maxStock = 10,
            totalUnits = 1,
            shares = mapOf("P1" to 0.5, "P2" to 0.5)
        )
        val temanBread = SplitOrderLine(
            lineId = "L2",
            productId = "PRD-ROTI",
            kodeBarcode = "89902",
            namaProduk = "Roti Bakar",
            satuan = "pcs",
            unitPrice = 15000L,
            maxStock = 5,
            totalUnits = 1,
            shares = mapOf("P2" to 1.0)
        )

        val result = SplitBillCalculator.calculate(
            SplitBillCalculationInput(
                participants = listOf(saya, teman),
                lines = listOf(sharedCoffee, temanBread),
                paymentMode = SplitPaymentMode.MULTI,
                orderDiscount = 3000L,
                serviceFee = 1500L,
                taxPercent = 11.0,
                productStockById = mapOf("PRD-KOPI" to 10, "PRD-ROTI" to 5)
            )
        ).getOrThrow()

        assertEquals(33000L, result.itemsSubtotal)
        assertEquals(2000L, result.productDiscountTotal)
        assertEquals(3000L, result.orderDiscount)
        assertEquals(1500L, result.serviceFee)
        // Tax base = 33000 - 3000 + 1500 = 31500 -> 11% = 3465 -> Grand Total = 34965
        assertEquals(3465L, result.taxAmount)
        assertEquals(34965L, result.grandTotal)
        assertEquals(result.grandTotal, result.allocations.sumOf { it.finalTotal })

        val sayaAlloc = result.allocations[0]
        val temanAlloc = result.allocations[1]
        assertEquals(9000L, sayaAlloc.itemsSubtotal)
        assertEquals(24000L, temanAlloc.itemsSubtotal)
        assertEquals("0.5 cup", sayaAlloc.items[0].shareLabel)
        assertEquals("Tunai", sayaAlloc.paymentMethod)
        assertEquals("QRIS", temanAlloc.paymentMethod)
        assertEquals(temanAlloc.finalTotal, temanAlloc.paidAmount)
        assertEquals((20000L - sayaAlloc.finalTotal).coerceAtLeast(0L), sayaAlloc.changeAmount)

        // Stock deduction consolidation remains exact whole units
        val coffeeStockItem = result.consolidatedCartItems.first { it.productId == "PRD-KOPI" }
        assertEquals(1, coffeeStockItem.qty)
    }

    @Test
    fun splitBillCalculatorHandlesThreeWayEvenSplitWithoutPennyDrift() {
        val allocated = SplitBillCalculator.allocateProportionally(10000L, listOf(1L, 1L, 1L))
        assertEquals(3, allocated.size)
        assertEquals(10000L, allocated.sum())
        assertEquals(listOf(3334L, 3333L, 3333L), allocated)
    }

    @Test
    fun splitBillCalculatorRejectsInvalidStockAndPortionMismatch() {
        val p1 = SplitOrderParticipant(id = "P1", name = "Andi", method = "Tunai", paidAmount = 50000L)
        val p2 = SplitOrderParticipant(id = "P2", name = "Budi", method = "QRIS", paidAmount = 0L)

        // Over stock check (stock 2, ordered 3 across two lines)
        val overStockResult = SplitBillCalculator.calculate(
            SplitBillCalculationInput(
                participants = listOf(p1, p2),
                lines = listOf(
                    SplitOrderLine("L1", "PRD-1", "001", "Snack", "pcs", 10000L, totalUnits = 2, shares = mapOf("P1" to 2.0)),
                    SplitOrderLine("L2", "PRD-1", "001", "Snack", "pcs", 10000L, totalUnits = 1, shares = mapOf("P2" to 1.0))
                ),
                productStockById = mapOf("PRD-1" to 2)
            )
        )
        assertTrue(overStockResult.isFailure)
        assertTrue(overStockResult.exceptionOrNull()?.message.orEmpty().contains("Stok"))

        // Portion mismatch check (0.5 allocated out of 1 unit)
        val mismatchResult = SplitBillCalculator.calculate(
            SplitBillCalculationInput(
                participants = listOf(p1),
                lines = listOf(
                    SplitOrderLine("L1", "PRD-1", "001", "Snack", "pcs", 10000L, totalUnits = 1, shares = mapOf("P1" to 0.5))
                )
            )
        )
        assertTrue(mismatchResult.isFailure)
        assertTrue(mismatchResult.exceptionOrNull()?.message.orEmpty().contains("Pembagian porsi"))

        // Single payment Tunai insufficient check
        val underpaidSingle = SplitBillCalculator.calculate(
            SplitBillCalculationInput(
                participants = listOf(p1),
                lines = listOf(
                    SplitOrderLine("L1", "PRD-1", "001", "Snack", "pcs", 10000L, totalUnits = 1, shares = mapOf("P1" to 1.0))
                ),
                paymentMode = SplitPaymentMode.SINGLE,
                singlePaymentMethod = "Tunai",
                singlePaidAmount = 5000L
            )
        )
        assertTrue(underpaidSingle.isFailure)
    }

    @Test
    fun splitBillDefaultsAndPaymentMethodsMatchRequirements() {
        assertEquals(listOf("Tunai", "Non-Tunai"), SplitBillCalculator.SUPPORTED_PAYMENT_METHODS)
        val defaultInput = SplitBillCalculationInput(
            participants = listOf(SplitOrderParticipant("P1", "Pemesan 1")),
            lines = emptyList()
        )
        assertEquals(SplitPaymentMode.SINGLE, defaultInput.paymentMode)
        assertEquals(listOf(5_000L, 10_000L, 20_000L, 50_000L, 100_000L), QUICK_CASH_NOMINALS)
        assertEquals("create by aplikasi Kasir KU", RECEIPT_PROMO_FOOTER)
    }

    @Test
    fun addQuickCashNominalAccumulatesRepeatedTaps() {
        var cashText = ""
        cashText = addQuickCashNominal(cashText, 10_000L)
        assertEquals("10000", cashText)
        cashText = addQuickCashNominal(cashText, 10_000L)
        assertEquals("20000", cashText)
        cashText = addQuickCashNominal(cashText, 50_000L)
        assertEquals("70000", cashText)
        cashText = addQuickCashNominal(cashText, 100_000L)
        assertEquals("170000", cashText)
    }

    @Test
    fun storeSettingsComputeOrderAdjustmentsSupportsNominalAndPercentServiceAndTax() {
        val nominalSettings = StoreSettings(
            serviceFeeEnabled = true,
            serviceFeeName = "Biaya Kemasan",
            serviceFeeType = "NOMINAL",
            serviceFeeValue = 2500L,
            taxEnabled = true,
            taxName = "PB1",
            taxPercent = 10.0
        )
        val summary1 = nominalSettings.computeOrderAdjustments(50_000L)
        assertEquals(2500L, summary1.serviceFee)
        assertEquals("Biaya Kemasan", summary1.serviceLabel)
        // Tax base = 50000 + 2500 = 52500; 10% = 5250 -> grandTotal = 57750
        assertEquals(5250L, summary1.taxAmount)
        assertEquals("PB1", summary1.taxLabel)
        assertEquals(57_750L, summary1.grandTotal)

        val percentSettings = nominalSettings.copy(
            serviceFeeType = "PERCENT",
            serviceFeeValue = 5L
        )
        val summary2 = percentSettings.computeOrderAdjustments(100_000L)
        assertEquals(5000L, summary2.serviceFee)
        // Tax base = 105000; 10% = 10500 -> grandTotal = 115500
        assertEquals(10_500L, summary2.taxAmount)
        assertEquals(115_500L, summary2.grandTotal)
    }

    @Test
    fun dashboardQuickMenuNormalizesMaxFourAndFallbackDefaults() {
        assertEquals(4, DashboardQuickMenu.MAX_QUICK_ACCESS_MENUS)
        val normalized = DashboardQuickMenu.normalizeIds(
            listOf("POS", "LAYANAN", "PRODUK", "AI_PRODUK", "RIWAYAT", "POS", "INVALID")
        )
        assertEquals(listOf("POS", "LAYANAN", "PRODUK", "AI_PRODUK"), normalized)
        assertEquals(DashboardQuickMenu.DEFAULT_IDS, DashboardQuickMenu.normalizeIds(emptyList()))
    }

    @Test
    fun ekonomProDocumentContainsBannerKpiTenColumnsAndSummaryRow() {
        val doc = com.example.util.ReportExcelCodec.buildTransactionsDocument(
            transactions = listOf(
                TransactionRecord("T-1", "2026-12-10", "09:15", "Kasir 1", "Bayar Langsung", "Tunai", 50_000L, 50_000L, 0L, "Selesai", "[]")
            ),
            storeName = "Toko Mahika",
            periodLabel = "Desember 2026"
        )
        val sheet = doc.toSheetRows()
        assertEquals("JUDUL LAPORAN", sheet[0][0])
        assertEquals("NAMA USAHA / APLIKASI", sheet[1][0])
        assertEquals("Toko Mahika", sheet[1][1])
        assertEquals("PERIODE / TANGGAL CETAK", sheet[2][0])
        assertEquals("RINGKASAN KPI UTAMA", sheet[3][0])
        assertEquals(10, sheet[5].size)
        assertEquals(com.example.util.EkonomProReport.EKONOM_PRO_HEADERS, sheet[5])
        assertEquals(com.example.util.EkonomProReport.SUMMARY_ROW_MARKER, sheet.last().first())
    }

    @Test
    fun expiryDateHelpersWorkAccurately() {
        assertEquals(-2, com.example.domain.model.computeExpiryDaysRemaining("2026-12-04", "2026-12-06"))
        assertEquals(5, com.example.domain.model.computeExpiryDaysRemaining("2026-12-11", "2026-12-06"))
        assertEquals(20, com.example.domain.model.computeExpiryDaysRemaining("2026-12-26", "2026-12-06"))
        assertEquals(60, com.example.domain.model.computeExpiryDaysRemaining("2027-02-04", "2026-12-06"))
        assertNull(com.example.domain.model.computeExpiryDaysRemaining("", "2026-12-06"))

        assertEquals(com.example.domain.model.ProductExpiryState.EXPIRED, com.example.domain.model.resolveProductExpiryState(-1))
        assertEquals(com.example.domain.model.ProductExpiryState.NEAR_EXPIRY, com.example.domain.model.resolveProductExpiryState(7))
        assertEquals(com.example.domain.model.ProductExpiryState.WARNING, com.example.domain.model.resolveProductExpiryState(15))
        assertEquals(com.example.domain.model.ProductExpiryState.SAFE, com.example.domain.model.resolveProductExpiryState(45))
        assertEquals(com.example.domain.model.ProductExpiryState.NONE, com.example.domain.model.resolveProductExpiryState(null))
    }

    @Test
    fun transactionHistoryStatusFilterSeparatesLunasBelumLunasAndExcludesMerged() {
        val tLunas = TransactionRecord("T1", "2026-12-06", "09:00", "Owner", "Bayar Langsung", "Tunai", 50000L, 50000L, 0L, "Selesai", "[]")
        val tPending = TransactionRecord("T2", "2026-12-06", "10:00", "Kasir", "Buat Pesanan", "-", 40000L, 0L, 0L, "Pending", "[]")
        val tHutang = TransactionRecord("T3", "2026-12-06", "11:00", "Kasir", "Hutang", "-", 30000L, 10000L, 0L, "Hutang", "[]")
        val tMerged = TransactionRecord("T4", "2026-12-06", "12:00", "Kasir", "Gabungkan Pesanan", "-", 20000L, 0L, 0L, "Digabung", "[]")
        val allTrx = listOf(tLunas, tPending, tHutang, tMerged)

        val lunasOnly = com.example.ui.screens.TransactionHistoryHelper.buildCombinedHistoryWithStatus(
            transactions = allTrx,
            cashFlows = emptyList(),
            filterMode = com.example.ui.screens.HistoryFilterMode.SEMUA,
            typeFilter = com.example.ui.screens.HistoryTypeFilter.PENJUALAN,
            statusFilter = com.example.ui.screens.SalesStatusFilter.LUNAS,
            specificDate = "2026-12-06",
            startDate = "2026-12-06",
            endDate = "2026-12-06"
        )
        assertEquals(1, lunasOnly.size)
        assertEquals("T1", lunasOnly.first().rawId)

        val belumLunasOnly = com.example.ui.screens.TransactionHistoryHelper.buildCombinedHistoryWithStatus(
            transactions = allTrx,
            cashFlows = emptyList(),
            filterMode = com.example.ui.screens.HistoryFilterMode.SEMUA,
            typeFilter = com.example.ui.screens.HistoryTypeFilter.PENJUALAN,
            statusFilter = com.example.ui.screens.SalesStatusFilter.BELUM_LUNAS,
            specificDate = "2026-12-06",
            startDate = "2026-12-06",
            endDate = "2026-12-06"
        )
        assertEquals(setOf("T2", "T3"), belumLunasOnly.map { it.rawId }.toSet())

        val semuaAktif = com.example.ui.screens.TransactionHistoryHelper.buildCombinedHistoryWithStatus(
            transactions = allTrx,
            cashFlows = emptyList(),
            filterMode = com.example.ui.screens.HistoryFilterMode.SEMUA,
            typeFilter = com.example.ui.screens.HistoryTypeFilter.PENJUALAN,
            statusFilter = com.example.ui.screens.SalesStatusFilter.SEMUA,
            specificDate = "2026-12-06",
            startDate = "2026-12-06",
            endDate = "2026-12-06"
        )
        assertEquals(3, semuaAktif.size)
        assertFalse(semuaAktif.any { it.rawId == "T4" })
    }

    @Test
    fun shiftClosingVarianceCalculationIsExact() {
        val modalAwal = 150_000L
        val penjualanTunai = 420_000L
        val kasMasukTunai = 50_000L
        val kasKeluarTunai = 70_000L
        val kasSeharusnya = modalAwal + penjualanTunai + kasMasukTunai - kasKeluarTunai
        val kasFisik = 545_000L
        val selisih = kasFisik - kasSeharusnya

        assertEquals(550_000L, kasSeharusnya)
        assertEquals(-5_000L, selisih)
    }

    @Test
    fun reportExcelCodecParsesNumbersDatesMonthsAndMatchesTemplateHeaders() {
        assertEquals(50_000L, com.example.util.ReportExcelCodec.parseLongCell("50000.0"))
        assertEquals(25_000L, com.example.util.ReportExcelCodec.parseLongCell("Rp 25.000"))
        assertEquals(-5_000L, com.example.util.ReportExcelCodec.parseLongCell("-5.000"))
        assertEquals(-12, com.example.util.ReportExcelCodec.parseSignedIntCell("-12.0"))

        assertEquals("2026-12-06", com.example.util.ReportExcelCodec.normalizeDateCell("2026-12-06"))
        assertEquals("2026-12-06", com.example.util.ReportExcelCodec.normalizeDateCell("06/12/2026"))
        // Excel serial 46362 -> 2026-12-06
        assertEquals("2026-12-06", com.example.util.ReportExcelCodec.normalizeDateCell("46362"))
        assertEquals("2026-12", com.example.util.ReportExcelCodec.normalizeMonthCell("12/2026"))
        assertEquals("2026-11", com.example.util.ReportExcelCodec.normalizeMonthCell("2026-11-15"))

        // Template headers & Export headers must strictly follow Ekonom Pro 10-column layout
        val monthlyTpl = com.example.util.ReportExcelCodec.buildTemplateRows(com.example.util.ReportExcelType.OMZET_PER_BULAN)
        val monthlyExp = com.example.util.ReportExcelCodec.buildMonthlyOmzetExportRows(
            listOf(com.example.util.MonthlyOmzetExportRow("2026-12", 10, 500_000L, 300_000L, 50_000L, 200_000L))
        )
        assertEquals(com.example.util.EkonomProReport.EKONOM_PRO_HEADERS, monthlyTpl[5])
        assertEquals(monthlyTpl[5], monthlyExp[5])
        assertEquals(10, monthlyTpl[5].size)

        val gudangTpl = com.example.util.ReportExcelCodec.buildTemplateRows(com.example.util.ReportExcelType.GUDANG)
        val sampleProd = Product("PRD-1", "8991001", "Kopi Tubruk", "Minuman", 4000L, 10000L, 25, "cup", "", "2027-06-30")
        val gudangExp = com.example.util.ReportExcelCodec.buildWarehouseProductsExportRows(listOf(sampleProd))
        assertEquals(gudangTpl[5], gudangExp[5])
        val parsedProds = com.example.util.ReportExcelCodec.parseProducts(gudangExp)
        assertEquals(1, parsedProds.size)
        assertEquals("Kopi Tubruk", parsedProds[0].namaProduk)
        assertEquals("2027-06-30", parsedProds[0].expiredDate)

        val stokTpl = com.example.util.ReportExcelCodec.buildTemplateRows(com.example.util.ReportExcelType.RIWAYAT_STOK)
        val stokExp = com.example.util.ReportExcelCodec.buildStockHistoryExportRows(
            movements = listOf(
                com.example.domain.model.StockMovement(
                    id = "M1",
                    productId = "PRD-1",
                    namaProduk = "Kopi Tubruk",
                    jenis = "MASUK",
                    qtyPerubahan = 10,
                    stokSebelum = 15,
                    stokSesudah = 25,
                    hargaSatuan = 4000L,
                    supplierNama = "PT Kopi",
                    noReferensi = "PO-1",
                    catatan = "Restock",
                    tanggal = "2026-12-06",
                    waktu = "09:00",
                    petugas = "Owner"
                )
            ),
            opnames = emptyList()
        )
        assertEquals(stokTpl[5], stokExp[5])
        val parsedStok = com.example.util.ReportExcelCodec.parseStockMovements(stokExp, listOf(sampleProd))
        assertEquals(1, parsedStok.size)
        assertEquals("PRD-1", parsedStok[0].productId)
        assertEquals(10, parsedStok[0].qtyPerubahan)

        val expTpl = com.example.util.ReportExcelCodec.buildTemplateRows(com.example.util.ReportExcelType.MASA_BERLAKU)
        val expExp = com.example.util.ReportExcelCodec.buildProductExpiryExportRows(listOf(sampleProd))
        assertEquals(expTpl[5], expExp[5])
        val parsedExp = com.example.util.ReportExcelCodec.parseProductExpiryUpdates(expExp, listOf(sampleProd))
        assertEquals(1, parsedExp.size)
        assertEquals("2027-06-30", parsedExp[0].expiredDate)

        val kasTpl = com.example.util.ReportExcelCodec.buildTemplateRows(com.example.util.ReportExcelType.ARUS_KAS)
        val kasExp = com.example.util.ReportExcelCodec.buildCashFlowExportRows(
            listOf(CashFlowRecord("KAS-1", "2026-12-06", "08:00", "Keluar", "Tunai", 35_000L, "Beli es batu", "Kasir 1"))
        )
        assertEquals(kasTpl[5], kasExp[5])
        val parsedKas = com.example.util.ReportExcelCodec.parseCashFlows(kasExp)
        assertEquals(1, parsedKas.size)
        assertEquals("Keluar", parsedKas[0].jenisTransaksi)
        assertEquals(35_000L, parsedKas[0].nominal)

        val tutupTpl = com.example.util.ReportExcelCodec.buildTemplateRows(com.example.util.ReportExcelType.RIWAYAT_TUTUP_KASIR)
        val tutupExp = com.example.util.ReportExcelCodec.buildShiftClosingExportRows(
            listOf(com.example.domain.model.ShiftClosingRecord("TK-1", "2026-12-06", "21:30", "Kasir 1", 100_000L, 450_000L, 200_000L, 50_000L, 25_000L, 575_000L, 570_000L, -5_000L, 18, "Aman"))
        )
        assertEquals(tutupTpl[5], tutupExp[5])
        val parsedTutup = com.example.util.ReportExcelCodec.parseShiftClosings(tutupExp)
        assertEquals(1, parsedTutup.size)
        assertEquals(-5_000L, parsedTutup[0].selisih)
    }

    @Test
    fun phoneNormalizerHandlesIndonesianFormatsAndValidation() {
        assertEquals("6281234567890", PhoneNormalizer.normalize628("0812-3456-7890"))
        assertEquals("6281234567890", PhoneNormalizer.normalize628("+62 812 3456 7890"))
        assertEquals("6281234567890", PhoneNormalizer.normalize628("81234567890"))
        assertEquals("6281234567890", PhoneNormalizer.normalize628("62081234567890"))
        assertEquals("", PhoneNormalizer.normalize628("08123"))
        assertEquals("", PhoneNormalizer.normalize628("021778899"))

        assertEquals("081234567890", PhoneNormalizer.normalize08OrNull("+62 812-3456-7890"))
        assertNull(PhoneNormalizer.normalize08OrNull("12345"))
        assertTrue(PhoneNormalizer.isValidIndonesianPhone("081234567890"))
        assertFalse(PhoneNormalizer.isValidIndonesianPhone("invalid"))
    }

    @Test
    fun privateApiClientIdentifiesOptionalResourceErrors() {
        assertTrue(
            PrivateApiClient.isMissingOptionalResourceError(
                com.example.data.remote.PrivateApiException(404, "Not Found")
            )
        )
        assertTrue(
            PrivateApiClient.isMissingOptionalResourceError(
                com.example.data.remote.PrivateApiException(500, "Error", """{"message":"Unknown table 'suppliers'"}""")
            )
        )
        assertFalse(
            PrivateApiClient.isMissingOptionalResourceError(
                com.example.data.remote.PrivateApiException(401, "Unauthorized")
            )
        )
    }

    @Test
    fun coinActionCostsAndModelsMatchBusinessRules() {
        assertEquals(75, com.example.domain.model.CoinRuleHelper.ADD_KARYAWAN_COIN_COST)
        assertEquals(100, com.example.domain.model.CoinRuleHelper.REGISTER_CLOUD_COIN_COST)

        val owner = UserAccount("USR-1", "Budi", "owner", "123456", "Owner", noTelepon = "6281234567890")
        assertEquals("6281234567890", owner.noTelepon)
        val hist = CustomItemHistory("C1", "Jasa Kado", "pcs", 15_000L, 2, 1000L)
        assertEquals("Jasa Kado", hist.namaProduk)
        assertEquals(15_000L, hist.hargaTerakhir)
    }

    @Test
    fun coinLowBannerRepeaterAndCadanganDepletedAndLoyaltyDefaultsWork() {
        assertEquals(15, com.example.domain.model.CoinRuleHelper.LOW_FREE_COIN_BANNER_THRESHOLD)
        assertEquals(3L * 60L * 60L * 1000L, com.example.domain.model.CoinRuleHelper.LOW_COIN_ALERT_INTERVAL_MS)

        val free15 = com.example.domain.model.CoinClientStatus(noWa = "081234567890", coinFree = 15, coinCadangan = 100, isUnlimited = false)
        val free14 = free15.copy(coinFree = 14)
        val free20CadUsed = free15.copy(coinFree = 20, cadanganTerpakai = 5)
        val free20Safe = free15.copy(coinFree = 20, cadanganTerpakai = 0)
        val cadanganZero = free15.copy(coinFree = 0, coinCadangan = 0, cadanganTerpakai = 100)
        val unlimitedZero = cadanganZero.copy(isUnlimited = true)

        assertTrue(com.example.domain.model.CoinRuleHelper.shouldShowTopLowCoinBanner(free15))
        assertTrue(com.example.domain.model.CoinRuleHelper.shouldShowTopLowCoinBanner(free20CadUsed))
        assertFalse(com.example.domain.model.CoinRuleHelper.shouldShowTopLowCoinBanner(free20Safe))
        assertFalse(com.example.domain.model.CoinRuleHelper.shouldShowTopLowCoinBanner(unlimitedZero))

        assertFalse(com.example.domain.model.CoinRuleHelper.shouldRepeatLowCoinBannerTimer(free15))
        assertTrue(com.example.domain.model.CoinRuleHelper.shouldRepeatLowCoinBannerTimer(free14))

        assertFalse(com.example.domain.model.CoinRuleHelper.isCadanganDepleted(free14))
        assertTrue(com.example.domain.model.CoinRuleHelper.isCadanganDepleted(cadanganZero))
        assertFalse(com.example.domain.model.CoinRuleHelper.isCadanganDepleted(unlimitedZero))

        assertFalse(com.example.domain.model.LoyaltyConfig().enabled)
        val emptyUnitCartItem = CartItem("CUSTOM-1", "", "Jasa", 10_000L, 2, "")
        assertEquals("", emptyUnitCartItem.satuan)
    }

    @Test
    fun dynamicPackagePriceAndPromoBannerEligibilityWorkAccurately() {
        val pkgWithAdjustments = com.example.domain.model.CoinPackage(
            id = "pkg-promo",
            name = "Paket 600 Coin Promo",
            packageType = "COIN",
            coinAmount = 600,
            priceIdr = 100_000L,
            serviceFeePercent = 2.0,
            taxPercent = 11.0,
            discountPercent = 10.0,
            promoActive = true,
            promoPosterUrl = "https://cdn.example.com/poster.png",
            promoIntervalMinutes = 15,
            isActive = true
        )
        val priced = com.example.domain.model.computeDynamicPackagePrice(pkgWithAdjustments)
        assertFalse(priced.isNego)
        assertTrue(priced.hasAdjustments)
        assertEquals(100_000L, priced.basePrice)
        assertEquals(10_000L, priced.discountAmount)
        assertEquals(2_000L, priced.serviceFeeAmount)
        assertEquals(11_000L, priced.taxAmount)
        // base - discount + fee + tax = 100_000 - 10_000 + 2_000 + 11_000 = 103_000
        assertEquals(103_000L, priced.finalPrice)
        assertTrue(com.example.domain.model.isPromoBannerEligible(pkgWithAdjustments))

        val negoPkg = pkgWithAdjustments.copy(packageType = "NEGO", priceIdr = 0L)
        val negoPriced = com.example.domain.model.computeDynamicPackagePrice(negoPkg)
        assertTrue(negoPriced.isNego)
        assertFalse(negoPriced.hasAdjustments)
        assertEquals(0L, negoPriced.finalPrice)

        assertFalse(com.example.domain.model.isPromoBannerEligible(pkgWithAdjustments.copy(isActive = false)))
        assertFalse(com.example.domain.model.isPromoBannerEligible(pkgWithAdjustments.copy(promoActive = false)))
        assertFalse(com.example.domain.model.isPromoBannerEligible(pkgWithAdjustments.copy(promoPosterUrl = "  ")))
    }

    @Test
    fun normalizeBaseUrlPreventsDoubleApiAndExtractReadableErrorHandlesHtmlAndAuth() {
        assertEquals("https://mahika.mitraweb.it", PrivateApiClient.normalizeBaseUrl("mahika.mitraweb.it/"))
        assertEquals(
            "https://mahika.mitraweb.it/kasirku",
            PrivateApiClient.normalizeBaseUrl("https://mahika.mitraweb.it/kasirku/api/")
        )
        assertEquals(
            "https://mahika.mitraweb.it/kasirku",
            PrivateApiClient.normalizeBaseUrl("https://mahika.mitraweb.it/kasirku/api/api/index.php")
        )
        assertEquals(
            "https://mahika.mitraweb.it/kasirku",
            PrivateApiClient.normalizeBaseUrl("  ")
        )

        val htmlErr = com.example.data.remote.PrivateApiException(
            404,
            "Not Found",
            "<!DOCTYPE html><html><body><h1>404 Not Found</h1></body></html>"
        )
        assertTrue(PrivateApiClient.extractReadableError(htmlErr).contains("HTML", ignoreCase = true))

        val unverifiedErr = com.example.data.remote.PrivateApiException(
            403,
            "Forbidden",
            """{"ok":false,"needs_verification":true,"is_verified":false,"email":"owner@toko.id","message":"Email akun Anda belum diverifikasi."}"""
        )
        assertTrue(PrivateApiClient.isVerificationRequiredError(unverifiedErr))
        assertEquals("owner@toko.id", PrivateApiClient.extractVerificationEmail(unverifiedErr))
    }

    @Test
    fun validPublicWebUrlRejectsPreviewUrlsAndRequiresHttps() {
        assertTrue(com.example.data.local.SessionPreferences.isValidPublicWebUrl("https://kasirku.example.com/app"))
        assertFalse(com.example.data.local.SessionPreferences.isValidPublicWebUrl(""))
        assertFalse(com.example.data.local.SessionPreferences.isValidPublicWebUrl("http://kasirku.example.com"))
        assertFalse(com.example.data.local.SessionPreferences.isValidPublicWebUrl("https://ais-pre-12345.run.app"))
        assertFalse(com.example.data.local.SessionPreferences.isValidPublicWebUrl("https://ais-dev-xyz.example.com"))
        assertFalse(com.example.data.local.SessionPreferences.isValidPublicWebUrl("https://demo.googleusercontent.com"))
        assertFalse(com.example.data.local.SessionPreferences.isValidPublicWebUrl("https://localhost:8080"))
    }

    @Test
    fun ekonomProCsvOutputContainsUtf8BomAndTenColumns() {
        val doc = com.example.util.ReportExcelCodec.buildCashFlowDocument(
            cashFlows = listOf(CashFlowRecord("KAS-1", "2026-12-10", "10:00", "Masuk", "Tunai", 150_000L, "Modal laci", "Owner")),
            storeName = "Warung Mahika",
            periodLabel = "Harian"
        )
        val csv = doc.toCsvString()
        assertTrue(csv.startsWith("\uFEFF"))
        assertTrue(csv.contains("\"JUDUL LAPORAN\",\"Laporan Arus Kas\""))
        assertTrue(csv.contains("\"Total Bersih/Saldo\""))
        assertTrue(csv.contains("\"TOTAL / RINGKASAN AKHIR\""))
    }

    @Test
    fun sanitizeDefaultOwnerNameClearsPlaceholdersAndPreservesRealNames() {
        assertEquals("", com.example.domain.model.sanitizeDefaultOwnerName(""))
        assertEquals("", com.example.domain.model.sanitizeDefaultOwnerName("Owner"))
        assertEquals("", com.example.domain.model.sanitizeDefaultOwnerName("Owner Demo"))
        assertEquals("", com.example.domain.model.sanitizeDefaultOwnerName("Admin"))
        assertEquals("Budi Santoso", com.example.domain.model.sanitizeDefaultOwnerName("  Budi Santoso  "))
    }

    @Test
    fun computeSummaryAccuratelyCalculatesTodayBalanceForDashboard() {
        val today = com.example.util.Formatters.todayDate()
        val todayTrx = listOf(
            TransactionRecord("TRX-1", today, "09:00", "Kasir", "Bayar Langsung", "Tunai", 50_000L, 50_000L, 0L, "Selesai", "[]"),
            TransactionRecord("TRX-2", today, "10:00", "Kasir", "Bayar Langsung", "Non-Tunai", 30_000L, 30_000L, 0L, "Lunas", "[]"),
            TransactionRecord("TRX-3", today, "11:00", "Kasir", "Bayar Langsung", "Tunai", 20_000L, 20_000L, 0L, "Batal", "[]")
        )
        val todayCash = listOf(
            CashFlowRecord("KAS-1", today, "08:00", "Masuk", "Tunai", 100_000L, "Modal", "Owner"),
            CashFlowRecord("KAS-2", today, "12:00", "Keluar", "Tunai", 15_000L, "Es batu", "Kasir")
        )
        val summary = com.example.ui.viewmodel.KasirViewModel.computeSummary(todayTrx, todayCash)
        assertEquals(80_000L, summary.pemasukanPenjualan)
        assertEquals(135_000L, summary.saldoTunai)
        assertEquals(30_000L, summary.saldoNonTunai)
        assertEquals(100_000L, summary.kasMasukLain)
        assertEquals(15_000L, summary.kasKeluar)
        assertEquals(165_000L, summary.totalSaldo)
        assertEquals(2, summary.totalTransaksiSelesai)
    }

    @Test
    fun isInvalidActionTypeErrorDetectsRpcAndPostgresRejections() {
        assertTrue(com.example.data.remote.CoinServerClient.isInvalidActionTypeError(IllegalStateException("Invalid action type")))
        assertTrue(com.example.data.remote.CoinServerClient.isInvalidActionTypeError(IllegalStateException("invalid input value for enum coin_action: ADD_KARYAWAN (22P02)")))
        assertTrue(com.example.data.remote.CoinServerClient.isInvalidActionTypeError(IllegalStateException("new row violates check constraint action_type")))
        assertFalse(com.example.data.remote.CoinServerClient.isInvalidActionTypeError(IllegalStateException("Saldo coin tidak mencukupi")))
    }

    @Test
    fun extractReadableErrorMapsSqlDuplicateUsernameAndPhoneCleanly() {
        val dupUsername = com.example.data.remote.PrivateApiException(
            409,
            "Conflict",
            """{"ok":false,"message":"SQLSTATE[23000]: Integrity constraint violation: 1062 Duplicate entry 'kasir_andi' for key 'username'"}"""
        )
        val msg = PrivateApiClient.extractReadableError(dupUsername)
        assertTrue(msg.contains("username", ignoreCase = true))
        assertTrue(msg.contains("sudah dipakai", ignoreCase = true) || msg.contains("username lain", ignoreCase = true))
    }
}



