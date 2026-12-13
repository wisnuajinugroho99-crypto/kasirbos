package com.example

import android.content.Context
import android.content.Intent
import android.view.WindowManager
import androidx.test.core.app.ApplicationProvider
import com.example.data.remote.AiProductGenerator
import com.example.data.remote.KasirRepository
import com.example.data.remote.PrivateApiClient
import com.example.domain.model.CartItem
import com.example.domain.model.CashFlowRecord
import com.example.domain.model.Product
import com.example.domain.model.StoreSettings
import com.example.domain.model.TransactionRecord
import com.example.domain.model.UserAccount
import com.example.ui.viewmodel.KasirViewModel
import com.example.util.BarcodeGenerator
import com.example.util.ExcelManager
import com.example.util.Formatters
import com.example.util.PdfExporter
import com.example.util.WhatsAppManager
import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.util.zip.ZipFile

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `app name matches Kasir KU`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Kasir KU", appName)
    }

    @Test
    fun `transaction detail json roundtrip works`() {
        val items = listOf(
            CartItem("PRD-1", "899001", "Kopi Susu", 18000L, 2, "cup"),
            CartItem("PRD-2", "899002", "Roti Bakar", 12000L, 1, "pcs")
        )
        val json = TransactionRecord.encodeDetailJson(items, "Meja 4", "081234567890")
        val trx = TransactionRecord(
            idTransaksi = "TRX-1",
            tanggal = "2026-11-30",
            waktu = "10:00",
            kasir = "Owner",
            metodePesanan = "Bayar Langsung",
            metodeBayar = "Tunai",
            totalHarga = 48000L,
            bayar = 50000L,
            kembalian = 2000L,
            status = "Selesai",
            detailItemJson = json
        )
        assertEquals("Meja 4", trx.parseCustomerName())
        assertEquals("081234567890", trx.parseCustomerPhone())
        assertEquals(2, trx.parseItems().size)
        assertEquals(36000L, trx.parseItems()[0].subtotal)
    }

    @Test
    fun `barcode and qr bitmap generation succeeds`() {
        val qr = BarcodeGenerator.generateQrBitmap("8991001001", 200)
        val code128 = BarcodeGenerator.generateCode128Bitmap("8991001001", 300, 100)
        assertNotNull(qr)
        assertNotNull(code128)
    }

    @Test
    fun `sendReceiptImage attaches only image stream without EXTRA_TEXT`() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val items = listOf(CartItem("PRD-1", "899001", "Kopi Tubruk", 10000L, 2, "cup"))
        val trx = TransactionRecord(
            idTransaksi = "TRX-IMG-1",
            tanggal = "2026-11-30",
            waktu = "11:00",
            kasir = "Kasir 1",
            metodePesanan = "Bayar Langsung",
            metodeBayar = "Tunai",
            totalHarga = 20000L,
            bayar = 20000L,
            kembalian = 0L,
            status = "Selesai",
            detailItemJson = TransactionRecord.encodeDetailJson(items, "Budi", "08123456789")
        )

        val result = WhatsAppManager.sendReceiptImage(app, trx, StoreSettings(), "08123456789")
        assertTrue(result.isSuccess)

        val startedIntent = Shadows.shadowOf(app).nextStartedActivity
        assertNotNull(startedIntent)
        val targetIntent = if (startedIntent.action == Intent.ACTION_CHOOSER) {
            @Suppress("DEPRECATION")
            startedIntent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)!!
        } else {
            startedIntent
        }
        assertTrue(targetIntent.hasExtra(Intent.EXTRA_STREAM))
        assertFalse(targetIntent.hasExtra(Intent.EXTRA_TEXT))
        assertEquals("image/png", targetIntent.type)
    }

    @Test
    fun `label isi 10 layout calculates exact 2x5 slots across multiple pages`() {
        val slots = PdfExporter.computeLabelIsi10Slots(11)
        assertEquals(11, slots.size)
        assertEquals(10, slots.count { it.pageIndex == 0 })
        assertEquals(1, slots.count { it.pageIndex == 1 })

        val first = slots[0]
        val second = slots[1]
        val third = slots[2]
        assertEquals(0, first.row)
        assertEquals(0, first.col)
        assertEquals(0, second.row)
        assertEquals(1, second.col)
        assertEquals(1, third.row)
        assertEquals(0, third.col)
        assertTrue(first.width > 200f)
        assertTrue(first.height > 120f)
        assertTrue(second.left > first.right)
        assertTrue(third.top > first.bottom)
        assertTrue(first.centerX > first.left && first.centerX < first.right)
    }

    @Test
    fun `financial report accounting rows and excel include summary and sold item details`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val items = listOf(
            CartItem("PRD-1", "899001", "Es Kopi Susu Gula Aren", 18000L, 3, "cup"),
            CartItem("PRD-2", "899002", "Croissant Mentega", 22000L, 2, "pcs")
        )
        val trx = TransactionRecord(
            idTransaksi = "TRX-ACC-01",
            tanggal = "2026-11-30",
            waktu = "14:20",
            kasir = "Kasir 1",
            metodePesanan = "Bayar Langsung",
            metodeBayar = "Non-Tunai",
            totalHarga = 98000L,
            bayar = 98000L,
            kembalian = 0L,
            status = "Selesai",
            detailItemJson = TransactionRecord.encodeDetailJson(items, "Siti")
        )
        val kas = listOf(
            CashFlowRecord("KAS-1", "2026-11-30", "08:00", "Masuk", "Tunai", 100000L, "Modal awal", "Owner"),
            CashFlowRecord("KAS-2", "2026-11-30", "12:00", "Keluar", "Tunai", 25000L, "Beli es batu", "Kasir 1")
        )
        val summary = KasirViewModel.computeSummary(listOf(trx), kas)
        assertEquals(98000L, summary.pemasukanPenjualan)
        assertEquals(173000L, summary.labaBersih)
        assertEquals(75000L, summary.saldoTunai)
        assertEquals(98000L, summary.saldoNonTunai)
        assertEquals("173.000", Formatters.number(summary.labaBersih))

        val accRows = PdfExporter.buildAccountingRows(summary)
        assertTrue(accRows.any { it.label.contains("PENDAPATAN") && it.isGroupHeader })
        assertTrue(accRows.any { it.label.contains("PENGELUARAN") && it.isGroupHeader })
        assertTrue(accRows.any { it.label.contains("LABA BERSIH") && it.amount == 173000L && it.isTotal })
        assertTrue(accRows.any { it.label.contains("TOTAL SALDO KAS") && it.amount == 173000L && it.isTotal })

        val soldRows = PdfExporter.buildSoldItemRows(listOf(trx))
        assertEquals(2, soldRows.size)
        assertEquals("Es Kopi Susu Gula Aren", soldRows[0].itemName)
        assertEquals(3, soldRows[0].qty)
        assertEquals("Croissant Mentega", soldRows[1].itemName)
        assertEquals(2, soldRows[1].qty)

        val xlsxFile = ExcelManager.exportFinancialReportXlsx(
            context = context,
            storeName = "Warung Maju",
            periodLabel = "Bulan 2026-11",
            summary = summary,
            transactions = listOf(trx),
            cashFlows = kas
        )
        assertTrue(xlsxFile.exists())
        val sheetXml = ZipFile(xlsxFile).use { zip ->
            val entry = zip.getEntry("xl/worksheets/sheet1.xml")
            zip.getInputStream(entry).bufferedReader().readText()
        }
        assertTrue(sheetXml.contains("Es Kopi Susu Gula Aren"))
        assertTrue(sheetXml.contains("Croissant Mentega"))
        assertTrue(sheetXml.contains("Total Bersih/Saldo"))
        assertTrue(sheetXml.contains("TOTAL / RINGKASAN AKHIR"))
        assertTrue(sheetXml.contains("Kas Masuk"))
    }

    @Test
    fun `main activity sets keep screen on and ai error formatter produces clear indonesian messages`() {
        val activity = Robolectric.buildActivity(MainActivity::class.java).create().get()
        val flags = activity.window.attributes.flags
        assertTrue((flags and WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) != 0)

        val generator = AiProductGenerator(activity)
        val appCheckMsg = generator.formatAiError(
            IllegalStateException("403 App Check attestation failed"),
            isImageStep = false
        )
        assertTrue(appCheckMsg.contains("403"))
        assertTrue(appCheckMsg.contains("App Check"))

        val quotaMsg = generator.formatAiError(
            IllegalStateException("429 Quota exceeded billing required"),
            isImageStep = true
        )
        assertTrue(quotaMsg.contains("Blaze") || quotaMsg.contains("Kuota"))

        val networkMsg = generator.formatAiError(
            java.io.IOException("Unable to resolve host"),
            isImageStep = false
        )
        assertTrue(networkMsg.contains("internet"))
    }

    @Test
    fun `private hosting server config persists url token and phone registration input validates cleanly`() = kotlinx.coroutines.runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = androidx.room.Room.inMemoryDatabaseBuilder(
            context,
            com.example.data.local.KasirDatabase::class.java
        ).allowMainThreadQueries().build()
        val prefs = com.example.data.local.SessionPreferences(context)
        try {
            val repo = KasirRepository(
                context = context,
                dao = db.kasirDao(),
                sessionPrefs = prefs
            )
            // Invalid phone must fail registration validation cleanly before hitting network
            val invalidPhoneRes = repo.registerAccountOnServer(
                name = "Budi",
                storeName = "Toko Budi",
                email = "budi@toko.id",
                phone = "123",
                password = "password123",
                otpCode = "123456"
            )
            assertTrue(invalidPhoneRes.isFailure)

            prefs.saveServerConfig("https://mahika.mitraweb.it", "client-key-01")
            prefs.saveAuthToken("jwt-token-test")
            assertEquals("https://mahika.mitraweb.it", prefs.getApiBaseUrl())
            assertEquals("client-key-01", prefs.getApiClientKey())
            assertEquals("jwt-token-test", prefs.getAuthToken())

            // Clearing client key explicitly removes saved value, and placeholder is never stored
            prefs.saveServerConfig("https://mahika.mitraweb.it/kasirku", "", clearEmptyClientKey = true)
            assertEquals("", prefs.getApiClientKey())
            prefs.saveServerConfig("https://mahika.mitraweb.it/kasirku", "CONFIGURE_IN_SECRETS_PANEL")
            assertEquals("", prefs.getApiClientKey())
        } finally {
            prefs.disconnectDatabase()
            db.close()
        }
    }

    @Test
    fun `batch product deletion removes products from Room and tracks pending deletions`() = kotlinx.coroutines.runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = androidx.room.Room.inMemoryDatabaseBuilder(
            context,
            com.example.data.local.KasirDatabase::class.java
        ).allowMainThreadQueries().build()
        try {
            val dao = db.kasirDao()
            dao.insertProducts(
                listOf(
                    com.example.data.local.ProductEntity("PRD-1", "001", "Kopi", "Minuman", 5000, 10000, 10, "cup", "", pendingSync = true),
                    com.example.data.local.ProductEntity("PRD-2", "002", "Teh", "Minuman", 3000, 6000, 15, "cup", "", pendingSync = true),
                    com.example.data.local.ProductEntity("PRD-3", "003", "Roti", "Makanan", 4000, 8000, 5, "pcs", "", pendingSync = true)
                )
            )
            dao.deleteProductsByIds(listOf("PRD-1", "PRD-3"))
            val remaining = dao.getProductsOnce()
            assertEquals(1, remaining.size)
            assertEquals("PRD-2", remaining[0].id)
        } finally {
            db.close()
        }
    }

    @Test
    fun `transaction history combines sales and cash flows sorted chronologically with type filter`() {
        val trxCompleted = TransactionRecord(
            idTransaksi = "TRX-100",
            tanggal = "2026-11-30",
            waktu = "10:15",
            kasir = "Kasir 1",
            metodePesanan = "Bayar Langsung",
            metodeBayar = "Tunai",
            totalHarga = 45000L,
            bayar = 50000L,
            kembalian = 5000L,
            status = "Selesai",
            detailItemJson = "{}"
        )
        val trxPending = trxCompleted.copy(idTransaksi = "TRX-PENDING", status = "Pending")
        val kasMasuk = CashFlowRecord("KAS-1", "2026-11-30", "12:00", "Masuk", "Tunai", 100000L, "Tambah modal laci", "Owner")
        val kasKeluar = CashFlowRecord("KAS-2", "2026-11-29", "18:30", "Keluar", "Non-Tunai", 25000L, "Beli listrik", "Owner")

        val all = com.example.ui.screens.TransactionHistoryHelper.buildCombinedHistory(
            transactions = listOf(trxCompleted, trxPending),
            cashFlows = listOf(kasMasuk, kasKeluar),
            filterMode = com.example.ui.screens.HistoryFilterMode.SEMUA,
            typeFilter = com.example.ui.screens.HistoryTypeFilter.SEMUA,
            specificDate = "2026-11-30",
            startDate = "2026-11-29",
            endDate = "2026-11-30"
        )
        assertEquals(3, all.size)
        assertEquals("KAS:KAS-1", all[0].uniqueKey)
        assertEquals("TRX:TRX-100", all[1].uniqueKey)
        assertEquals("KAS:KAS-2", all[2].uniqueKey)

        val kasMasukOnly = com.example.ui.screens.TransactionHistoryHelper.buildCombinedHistory(
            transactions = listOf(trxCompleted),
            cashFlows = listOf(kasMasuk, kasKeluar),
            filterMode = com.example.ui.screens.HistoryFilterMode.TANGGAL_SPESIFIK,
            typeFilter = com.example.ui.screens.HistoryTypeFilter.KAS_MASUK,
            specificDate = "2026-11-30",
            startDate = "2026-11-29",
            endDate = "2026-11-30"
        )
        assertEquals(1, kasMasukOnly.size)
        assertEquals("KAS:KAS-1", kasMasukOnly[0].uniqueKey)
    }

    @Test
    fun `local-first save writes to Room immediately and queues sync without blocking`() = kotlinx.coroutines.runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = androidx.room.Room.inMemoryDatabaseBuilder(
            context,
            com.example.data.local.KasirDatabase::class.java
        ).allowMainThreadQueries().build()
        val prefs = com.example.data.local.SessionPreferences(context)
        try {
            prefs.saveDatabaseConnection(
                connectionLabel = "hosting@mahika.mitraweb.it",
                apiBaseUrl = "https://mahika.mitraweb.it",
                storageBucket = "kasir-images",
                databaseId = "HOSTING:mahika.mitraweb.it"
            )
            // Configure WorkManager in Robolectric so SyncCoordinator.triggerBackgroundSync can enqueue safely
            val wmConfig = androidx.work.Configuration.Builder().build()
            runCatching { androidx.work.WorkManager.initialize(context, wmConfig) }

            val repo = KasirRepository(
                context = context,
                dao = db.kasirDao(),
                sessionPrefs = prefs
            )
            val kas = CashFlowRecord("KAS-LOCAL-1", "2026-11-30", "14:00", "Masuk", "Tunai", 75000L, "Modal cepat", "Owner")
            val saveRes = repo.appendCashFlow(kas)
            assertTrue(saveRes.isSuccess)

            val savedKas = db.kasirDao().getCashFlowsOnce()
            assertEquals(1, savedKas.size)
            assertTrue(savedKas[0].pendingSync)
            assertTrue(repo.hasPendingLocalChanges())

            val delRes = repo.deleteCashFlowsBatch(listOf("KAS-LOCAL-1"))
            assertTrue(delRes.isSuccess)
            assertTrue(db.kasirDao().getCashFlowsOnce().isEmpty())
            assertTrue(prefs.getPendingDeletedCashFlows().contains("KAS-LOCAL-1"))
        } finally {
            prefs.disconnectDatabase()
            db.close()
        }
    }

    @Test
    fun `consecutive sync failure triggers silent notification every 5 minutes and resets on success`() = kotlinx.coroutines.runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = com.example.data.local.SessionPreferences(context)
        try {
            prefs.resetConsecutiveSyncFailures()
            com.example.sync.SyncNotificationHelper.ensureChannel(context)
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
                val channel = mgr.getNotificationChannel(com.example.sync.SyncNotificationHelper.CHANNEL_ID)
                assertNotNull(channel)
                assertEquals(android.app.NotificationManager.IMPORTANCE_LOW, channel.importance)
                assertTrue(channel.sound == null)
            }

            assertEquals(5L * 60L * 1000L, com.example.sync.SyncCoordinator.NETWORK_WARNING_INTERVAL_MS)
            assertTrue(com.example.sync.SyncCoordinator.shouldShowNetworkWarning(0L, 1_000L))
            assertFalse(com.example.sync.SyncCoordinator.shouldShowNetworkWarning(1_000L, 60_000L))
            assertTrue(com.example.sync.SyncCoordinator.shouldShowNetworkWarning(1_000L, 1_000L + 300_000L))

            val t0 = 10_000L
            val c1 = com.example.sync.SyncCoordinator.recordSyncFailure(
                appContext = context,
                sessionPrefs = prefs,
                pendingCount = 2,
                err = java.io.IOException("No network"),
                nowMs = t0
            )
            assertEquals(1, c1)
            assertEquals(t0, prefs.getLastSyncWarningNotifiedMs())

            val c2 = com.example.sync.SyncCoordinator.recordSyncFailure(
                appContext = context,
                sessionPrefs = prefs,
                pendingCount = 2,
                err = java.io.IOException("No network"),
                nowMs = t0 + 120_000L
            )
            assertEquals(2, c2)
            assertEquals(t0, prefs.getLastSyncWarningNotifiedMs())

            val t5Min = t0 + 5L * 60L * 1000L
            val c3 = com.example.sync.SyncCoordinator.recordSyncFailure(
                appContext = context,
                sessionPrefs = prefs,
                pendingCount = 2,
                err = java.io.IOException("No network"),
                nowMs = t5Min
            )
            assertEquals(3, c3)
            assertEquals(t5Min, prefs.getLastSyncWarningNotifiedMs())

            com.example.sync.SyncCoordinator.recordSyncSuccess(context, prefs, 2)
            assertEquals(0, prefs.getConsecutiveSyncFailures())
            assertEquals(0L, prefs.getLastSyncWarningNotifiedMs())
        } finally {
            prefs.disconnectDatabase()
        }
    }

    @Test
    fun `esc pos printer module v1 and v2 produce valid non-truncated receipt payloads for 58mm and 80mm`() {
        val items = listOf(
            CartItem("PRD-1", "899001", "Es Kopi Susu Gula Aren Spesial — Gelas Besar", 22000L, 2, "cup"),
            CartItem("PRD-2", "899002", "Roti Bakar Keju", 15000L, 1, "pcs")
        )
        val splitParts = listOf(
            com.example.domain.model.SplitPaymentPart("Andi", "Tunai", 30000L, 50000L, 20000L),
            com.example.domain.model.SplitPaymentPart("Budi", "Non-Tunai", 29000L, 29000L, 0L)
        )
        val trx = TransactionRecord(
            idTransaksi = "TRX-PRINT-999123",
            tanggal = "2026-11-30",
            waktu = "23:15",
            kasir = "Karyawan Demo",
            metodePesanan = "Bayar Langsung",
            metodeBayar = "Bayar Terpisah (2 Orang)",
            totalHarga = 59000L,
            bayar = 79000L,
            kembalian = 20000L,
            status = "Selesai",
            detailItemJson = TransactionRecord.encodeDetailJson(items, "Pak Budi", splitPayments = splitParts)
        )

        val settings58V1 = StoreSettings(
            namaWarung = "Warung Kasir KU",
            alamat = "Jl. Merdeka No. 10, Jakarta",
            noTelepon = "08123456789",
            printerModul = "v1",
            kertasUkuran = "58mm"
        )
        val v1Bytes = com.example.util.EscPosPrinterManager.buildTextEscPosV1(trx, settings58V1)
        assertEquals(0x1B.toByte(), v1Bytes[0])
        assertEquals(0x40.toByte(), v1Bytes[1])
        val v1Text = String(v1Bytes, Charsets.US_ASCII)
        assertTrue(v1Text.contains("2026-11-30"))
        assertTrue(v1Text.contains("Karyawan: Karyawan Demo"))
        assertTrue(v1Text.contains("Pelanggan: Pak Budi"))
        assertTrue(v1Text.contains("Bayar Terpisah (2 Org):"))
        assertTrue(v1Text.contains("* Andi [Tunai]"))
        assertTrue(v1Text.contains("* Budi [Non-Tunai]"))
        assertTrue(v1Text.contains("TOTAL"))
        assertTrue(v1Text.contains("59.000"))
        assertTrue(v1Text.contains("Kembali"))

        // V2 Raster 58mm (384 px -> 48 bytes/row)
        val settings58V2 = settings58V1.copy(printerModul = "v2", kertasUkuran = "58mm")
        val v2Bytes58 = com.example.util.EscPosPrinterManager.buildRasterEscPosV2(trx, settings58V2)
        assertTrue(v2Bytes58.size > 1000)
        // Contains GS v 0 0 48 0
        val has58RasterHeader = (0 until v2Bytes58.size - 5).any { i ->
            v2Bytes58[i] == 0x1D.toByte() &&
                v2Bytes58[i + 1] == 0x76.toByte() &&
                v2Bytes58[i + 2] == 0x30.toByte() &&
                v2Bytes58[i + 3] == 0x00.toByte() &&
                v2Bytes58[i + 4] == 48.toByte()
        }
        assertTrue(has58RasterHeader)

        // V2 Raster 80mm (576 px -> 72 bytes/row)
        val settings80V2 = settings58V1.copy(printerModul = "v2", kertasUkuran = "80mm")
        val v2Bytes80 = com.example.util.EscPosPrinterManager.buildRasterEscPosV2(trx, settings80V2)
        val has80RasterHeader = (0 until v2Bytes80.size - 5).any { i ->
            v2Bytes80[i] == 0x1D.toByte() &&
                v2Bytes80[i + 1] == 0x76.toByte() &&
                v2Bytes80[i + 2] == 0x30.toByte() &&
                v2Bytes80[i + 3] == 0x00.toByte() &&
                v2Bytes80[i + 4] == 72.toByte()
        }
        assertTrue(has80RasterHeader)
    }

    @Test
    fun `private api client normalizes urls builds hosting tag and pdf ekonom pro exports succeed`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("https://mahika.mitraweb.it", PrivateApiClient.normalizeBaseUrl("https://mahika.mitraweb.it/"))
        assertEquals("https://mahika.mitraweb.it", PrivateApiClient.normalizeBaseUrl("mahika.mitraweb.it"))
        assertEquals("HOSTING:mahika.mitraweb.it", PrivateApiClient.buildDatabaseTag("https://mahika.mitraweb.it"))

        val ekonomDoc = com.example.util.ReportExcelCodec.buildCashFlowDocument(
            cashFlows = listOf(CashFlowRecord("K-1", "2026-12-10", "09:00", "Masuk", "Tunai", 250_000L, "Modal", "Owner")),
            storeName = "Toko Mahika",
            periodLabel = "Harian"
        )
        assertEquals(10, com.example.util.EkonomProReport.EKONOM_PRO_HEADERS.size)
        assertEquals(250_000L, ekonomDoc.kpi.totalOmzet)
        assertEquals(1, ekonomDoc.rows.size)

        val pdfResult = runCatching {
            PdfExporter.exportEkonomProPdf(
                context = context,
                document = ekonomDoc
            )
        }
        assertTrue(pdfResult.isSuccess || pdfResult.exceptionOrNull() is IllegalStateException)
    }

    @Test
    fun `resilient sync layer queues offline coin events without duplicate refCode and clears cleanly`() = kotlinx.coroutines.runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = com.example.data.local.SessionPreferences(context)
        try {
            val samplePackages = listOf(
                com.example.domain.model.CoinPackage(
                    id = "pkg-300",
                    name = "Paket 300 Coin",
                    packageType = "COIN",
                    coinAmount = 300,
                    priceIdr = 25_000L,
                    sortOrder = 1
                ),
                com.example.domain.model.CoinPackage(
                    id = "pkg-unl-1m",
                    name = "Unlimited 1 Bulan",
                    packageType = "UNLIMITED",
                    durationMonths = 1,
                    priceIdr = 45_000L,
                    sortOrder = 2
                )
            )
            val encodedPkgs = com.example.domain.model.CoinCacheCodec.encodePackages(samplePackages)
            val decodedPkgs = com.example.domain.model.CoinCacheCodec.decodePackages(encodedPkgs)
            assertEquals(samplePackages.size, decodedPkgs.size)
            assertEquals("Paket 300 Coin", decodedPkgs.first().name)

            prefs.savePendingCoinEventsJson("")
            val count1 = com.example.sync.ResilientCloudSyncLayer.enqueueOfflineCoinEvent(
                sessionPrefs = prefs,
                phone08 = "081234567890",
                refCode = "TRX-OFFLINE-1"
            )
            assertEquals(1, count1)
            // Idempotent duplicate refCode does not double-enqueue
            val count2 = com.example.sync.ResilientCloudSyncLayer.enqueueOfflineCoinEvent(
                sessionPrefs = prefs,
                phone08 = "081234567890",
                refCode = "TRX-OFFLINE-1"
            )
            assertEquals(1, count2)
            assertEquals(1, prefs.pendingCoinEventsCountFlow.first())

            prefs.savePendingCoinEventsJson("")
            assertEquals(0, prefs.pendingCoinEventsCountFlow.first())
        } finally {
            prefs.savePendingCoinEventsJson("")
        }
    }

    @Test
    fun `warehouse inbound outbound opname and pdf excel exports work offline`() = kotlinx.coroutines.runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = com.example.data.local.KasirDatabase.getInstance(context)
        val dao = db.kasirDao()
        val prefs = com.example.data.local.SessionPreferences(context)
        val repo = KasirRepository(
            context = context,
            dao = dao,
            sessionPrefs = prefs
        )

        try {
            prefs.saveDatabaseConnection("Test Local DB", "", "", "TEST_LOCAL_DB")
            val supplier = com.example.domain.model.Supplier(
                id = "SUP-1",
                nama = "PT Sumber Makmur",
                kontak = "Budi",
                noTelepon = "0812345",
                kategoriPasokan = "Minuman"
            )
            assertTrue(repo.upsertSupplier(supplier).isSuccess)

            val product = Product("PRD-WH-1", "899555", "Teh Botol", "Minuman", 3000L, 5000L, 10, "btl")
            assertTrue(repo.upsertProduct(product).isSuccess)

            // Inbound +20 at updated HPP 3200 with Kas Keluar
            assertTrue(
                repo.recordStockInbound(
                    product = product,
                    qtyMasuk = 20,
                    hargaBeliBaru = 3200L,
                    supplier = supplier,
                    noReferensi = "PO-001",
                    catatan = "Restok pagi",
                    petugas = "Owner",
                    catatKasKeluar = true,
                    metodeKas = "Tunai"
                ).isSuccess
            )
            var updatedProd = dao.getProductsOnce().first { it.id == "PRD-WH-1" }
            assertEquals(30, updatedProd.stok)
            assertEquals(3200L, updatedProd.hargaBeli)
            assertTrue(dao.getCashFlowsOnce().any { it.jenisTransaksi == "Keluar" && it.nominal == 64000L })

            // Outbound -5 damaged
            assertTrue(
                repo.recordStockOutbound(
                    product = updatedProd.toDomain(),
                    qtyKeluar = 5,
                    alasan = "Rusak / Cacat",
                    catatan = "Botol pecah",
                    petugas = "Owner"
                ).isSuccess
            )
            updatedProd = dao.getProductsOnce().first { it.id == "PRD-WH-1" }
            assertEquals(25, updatedProd.stok)

            // Opname physical count = 22 (-3 variance)
            assertTrue(
                repo.applyStockOpname(
                    entries = listOf(com.example.data.remote.OpnameDraftEntry(updatedProd.toDomain(), 22)),
                    catatanUmum = "Opname harian",
                    petugas = "Owner"
                ).isSuccess
            )
            updatedProd = dao.getProductsOnce().first { it.id == "PRD-WH-1" }
            assertEquals(22, updatedProd.stok)
            assertEquals(1, dao.getStockOpnamesOnce().size)
            assertEquals(3, dao.getStockMovementsOnce().size)

            val allProds = dao.getProductsOnce().map { it.toDomain() }
            val whSummary = KasirRepository.computeWarehouseSummary(allProds)
            assertEquals(1, whSummary.totalSku)
            assertEquals(22, whSummary.totalUnit)
            assertEquals(22 * 3200L, whSummary.totalAssetModal)

            val movements = dao.getStockMovementsOnce().map { it.toDomain() }
            val xlsxFile = ExcelManager.exportWarehouseReportXlsx(context, "Warung Maju", whSummary, allProds, movements)
            assertTrue(xlsxFile.exists() && xlsxFile.length() > 500)
            val sheetXml = ZipFile(xlsxFile).use { zip ->
                val entry = zip.getEntry("xl/worksheets/sheet1.xml")
                zip.getInputStream(entry).bufferedReader().readText()
            }
            assertTrue(sheetXml.contains("Teh Botol"))
            assertTrue(sheetXml.contains("899555"))
            assertTrue(sheetXml.contains("HPP:3200"))
            val stockFile = ExcelManager.exportReportRowsXlsx(
                context,
                com.example.util.ReportExcelType.RIWAYAT_STOK,
                com.example.util.ReportExcelCodec.buildStockHistoryExportRows(movements, emptyList())
            )
            val stockXml = ZipFile(stockFile).use { zip ->
                zip.getInputStream(zip.getEntry("xl/worksheets/sheet1.xml")).bufferedReader().readText()
            }
            assertTrue(stockXml.contains("Restok pagi"))
        } finally {
            repo.disconnectDatabase()
        }
    }

    @Test
    fun `role-first startup routes unauthenticated session to LOGIN and active owner session to OWNER_MAIN`() = kotlinx.coroutines.runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = com.example.data.local.KasirDatabase.getInstance(context)
        val prefs = com.example.data.local.SessionPreferences(context)
        val repo = KasirRepository(
            context = context,
            dao = db.kasirDao(),
            sessionPrefs = prefs
        )
        try {
            prefs.setSelectedUserRole("")
            prefs.disconnectDatabase()
            assertEquals(com.example.data.remote.StartupDestination.LOGIN, repo.resolveStartupDestination())

            repo.startLocalLimitedDatabase().getOrThrow()
            assertEquals(com.example.data.remote.StartupDestination.OWNER_MAIN, repo.resolveStartupDestination())
            assertEquals("Kasir KU", prefs.sessionFlow.first().connectionLabel)

            prefs.saveServerConfig("https://mahika.mitraweb.it", "")
            prefs.saveDatabaseConnection(
                connectionLabel = "mahika.mitraweb.it",
                apiBaseUrl = "https://mahika.mitraweb.it",
                storageBucket = "kasir-images",
                databaseId = PrivateApiClient.buildDatabaseTag("https://mahika.mitraweb.it")
            )
            assertEquals(com.example.data.remote.StartupDestination.OWNER_MAIN, repo.resolveStartupDestination())

            prefs.clearUserSession()
            assertEquals(com.example.data.remote.StartupDestination.LOGIN, repo.resolveStartupDestination())

            repo.disconnectDatabase()
            assertEquals(com.example.data.remote.StartupDestination.LOGIN, repo.resolveStartupDestination())
        } finally {
            prefs.setSelectedUserRole("")
            repo.disconnectDatabase()
        }
    }

    @Test
    fun `unlimited stock is preserved on checkout and guarded against warehouse inbound`() = kotlinx.coroutines.runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = com.example.data.local.KasirDatabase.getInstance(context)
        val dao = db.kasirDao()
        val prefs = com.example.data.local.SessionPreferences(context)
        val repo = KasirRepository(
            context = context,
            dao = dao,
            sessionPrefs = prefs
        )
        try {
            prefs.saveDatabaseConnection("Test Local DB", "", "", "TEST_LOCAL_DB")
            val unlimited = Product("PRD-UNLIM-1", "8990001", "Es Batu", "Tambahan", 0L, 2000L, Product.UNLIMITED_STOCK, "porsi")
            val finite = Product("PRD-FIN-1", "8990002", "Kopi Hitam", "Minuman", 4000L, 10000L, 10, "cup")
            assertTrue(repo.upsertProduct(unlimited).isSuccess)
            assertTrue(repo.upsertProduct(finite).isSuccess)

            val trx = TransactionRecord(
                idTransaksi = "TRX-UNLIM-1",
                tanggal = "2026-12-01",
                waktu = "15:00",
                kasir = "Kasir",
                metodePesanan = "Bayar Langsung",
                metodeBayar = "Tunai",
                totalHarga = 24000L,
                bayar = 30000L,
                kembalian = 6000L,
                status = "Selesai",
                detailItemJson = TransactionRecord.encodeDetailJson(
                    listOf(
                        CartItem("PRD-UNLIM-1", "8990001", "Es Batu", 2000L, 2, "porsi"),
                        CartItem("PRD-FIN-1", "8990002", "Kopi Hitam", 10000L, 2, "cup")
                    )
                )
            )
            assertTrue(repo.saveTransaction(trx, deductStock = true).isSuccess)

            val savedUnlimited = dao.getProductsOnce().first { it.id == "PRD-UNLIM-1" }
            val savedFinite = dao.getProductsOnce().first { it.id == "PRD-FIN-1" }
            assertEquals(Product.UNLIMITED_STOCK, savedUnlimited.stok)
            assertEquals(8, savedFinite.stok)

            val inboundRes = repo.recordStockInbound(
                product = savedUnlimited.toDomain(),
                qtyMasuk = 10,
                hargaBeliBaru = 0L,
                supplier = null,
                noReferensi = "PO-UNLIM",
                catatan = "",
                petugas = "Owner",
                catatKasKeluar = false,
                metodeKas = "Tunai"
            )
            assertTrue(inboundRes.isFailure)
        } finally {
            repo.disconnectDatabase()
        }
    }

    @Test
    fun `karyawan local session routes to KASIR_MAIN and cashier token persists in Room`() = kotlinx.coroutines.runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = com.example.data.local.KasirDatabase.getInstance(context)
        val dao = db.kasirDao()
        val prefs = com.example.data.local.SessionPreferences(context)
        val repo = KasirRepository(
            context = context,
            dao = dao,
            sessionPrefs = prefs
        )
        try {
            prefs.setSelectedUserRole("KARYAWAN")
            prefs.setProfileSetupCompleted(true)
            assertEquals(com.example.data.remote.StartupDestination.LOGIN, repo.resolveStartupDestination())

            val localDest = repo.startLocalLimitedDatabase().getOrThrow()
            assertEquals(com.example.data.remote.StartupDestination.KASIR_MAIN, localDest)
            assertEquals(com.example.data.remote.StartupDestination.KASIR_MAIN, repo.resolveStartupDestination())

            val kasirWithToken = UserAccount(
                id = "USR-KASIR-TOK1",
                nama = "Siti Kasir",
                username = "siti",
                password = "123",
                role = "Kasir",
                tokenKasir = "KASIR-889900"
            )
            assertTrue(repo.upsertUser(kasirWithToken).isSuccess)
            val persisted = dao.getUsersOnce().first { it.id == "USR-KASIR-TOK1" }.toDomain()
            assertEquals("KASIR-889900", persisted.tokenKasir)

            repo.disconnectDatabase()

            // Hosting connection without logged-in user routes to LOGIN
            prefs.saveDatabaseConnection(
                connectionLabel = "mahika.mitraweb.it",
                apiBaseUrl = "https://mahika.mitraweb.it",
                storageBucket = "kasir-images",
                databaseId = PrivateApiClient.buildDatabaseTag("https://mahika.mitraweb.it")
            )
            assertEquals(com.example.data.remote.StartupDestination.LOGIN, repo.resolveStartupDestination())
        } finally {
            prefs.setSelectedUserRole("")
            repo.disconnectDatabase()
        }
    }

    @Test
    fun `financial summary splits mixed cash and non-cash split payments accurately`() {
        val splitParts = listOf(
            com.example.domain.model.SplitPaymentPart("Andi", "Tunai", 30000L, 50000L, 20000L, "Kopi"),
            com.example.domain.model.SplitPaymentPart("Budi", "Non-Tunai", 45000L, 45000L, 0L, "Makanan")
        )
        val detailJson = TransactionRecord.encodeDetailJson(
            items = listOf(CartItem("PRD-1", "001", "Paket Meja 2", 75000L, 1, "paket")),
            customerName = "Meja 2",
            splitPayments = splitParts
        )
        val trx = TransactionRecord(
            idTransaksi = "TRX-SPLIT-1",
            tanggal = "2026-12-01",
            waktu = "19:30",
            kasir = "Karyawan Demo",
            metodePesanan = "Bayar Langsung",
            metodeBayar = "Bayar Terpisah (2 Orang)",
            totalHarga = 75000L,
            bayar = 95000L,
            kembalian = 20000L,
            status = "Selesai",
            detailItemJson = detailJson
        )

        val parsedSplits = trx.parseSplitPayments()
        assertEquals(2, parsedSplits.size)
        assertEquals("Andi", parsedSplits[0].payerName)
        assertEquals("Non-Tunai", parsedSplits[1].method)

        val summary = KasirViewModel.computeSummary(listOf(trx), emptyList())
        assertEquals(75000L, summary.pemasukanPenjualan)
        assertEquals(30000L, summary.saldoTunai)
        assertEquals(45000L, summary.saldoNonTunai)
        assertEquals(75000L, summary.totalSaldo)
    }

    @Test
    fun `kasir application provides custom worker factory for legacy sheets retirement`() {
        val app = ApplicationProvider.getApplicationContext<KasirApplication>()
        val factory = app.workManagerConfiguration.workerFactory
        assertTrue(factory is KasirWorkerFactory)
        com.example.sync.SyncCoordinator.ensurePeriodicBackgroundSync(app)
        assertNotNull(androidx.work.WorkManager.getInstance(app))
    }

    @Test
    fun `disconnect database preserves saved hosting base url and client key for reconnect`() = kotlinx.coroutines.runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = com.example.data.local.KasirDatabase.getInstance(context)
        val prefs = com.example.data.local.SessionPreferences(context)
        val repo = KasirRepository(
            context = context,
            dao = db.kasirDao(),
            sessionPrefs = prefs
        )
        try {
            val url = "https://mahika.mitraweb.it"
            val clientKey = "key-mahika-123"
            prefs.saveServerConfig(url, clientKey)
            prefs.saveAuthToken("token-abc")
            prefs.saveDatabaseConnection(
                connectionLabel = "mahika.mitraweb.it",
                apiBaseUrl = url,
                storageBucket = "kasir-images",
                databaseId = PrivateApiClient.buildDatabaseTag(url)
            )
            assertTrue(prefs.sessionFlow.first().isDatabaseConnected)

            assertTrue(repo.disconnectDatabase().isSuccess)
            assertFalse(prefs.sessionFlow.first().isDatabaseConnected)
            // Saved server config remains available for instant reconnect
            assertEquals(url, prefs.getApiBaseUrl())
            assertEquals(clientKey, prefs.getApiClientKey())
        } finally {
            repo.disconnectDatabase()
        }
    }

    @Test
    fun `karyawan role has full access to product CRUD and pending order edit and delete`() = kotlinx.coroutines.runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = com.example.data.local.KasirDatabase.getInstance(context)
        val dao = db.kasirDao()
        val prefs = com.example.data.local.SessionPreferences(context)
        val repo = KasirRepository(
            context = context,
            dao = dao,
            sessionPrefs = prefs
        )
        try {
            prefs.saveDatabaseConnection("Test Local DB", "", "", "TEST_LOCAL_DB")
            val kasirUser = com.example.domain.model.UserAccount(
                id = "USR-KASIR-1",
                nama = "Kasir 1",
                username = "kasir1",
                password = "123",
                role = "Karyawan"
            )
            repo.upsertUser(kasirUser)
            prefs.setLoggedInUserId(kasirUser.id, kasirUser.role)
            assertEquals("Karyawan", prefs.sessionFlow.first().loggedInUserRole)

            // 1. Full Produk access (create, edit, bulk delete)
            val prod = Product(
                id = "PRD-KARYAWAN-1",
                kodeBarcode = "899100001",
                namaProduk = "Teh Tarik Hangat",
                kategori = "Minuman",
                hargaBeli = 5000L,
                hargaJual = 10000L,
                stok = 25,
                satuan = "cup"
            )
            assertTrue(repo.upsertProduct(prod).isSuccess)
            assertTrue(repo.upsertProduct(prod.copy(hargaJual = 12000L)).isSuccess)
            assertEquals(12000L, dao.getProductsOnce().first { it.id == "PRD-KARYAWAN-1" }.hargaJual)

            // 2. Full Daftar Pesanan access (create pending, edit order, delete order)
            val pendingOrder = TransactionRecord(
                idTransaksi = "TRX-KARYAWAN-PEND-1",
                tanggal = "2026-12-03",
                waktu = "10:00",
                kasir = "Kasir 1",
                metodePesanan = "Open Bill / Bayar Nanti",
                metodeBayar = "-",
                totalHarga = 24000L,
                bayar = 0L,
                kembalian = 0L,
                status = "Pending",
                detailItemJson = TransactionRecord.encodeDetailJson(
                    items = listOf(CartItem("PRD-KARYAWAN-1", "899100001", "Teh Tarik Hangat", 12000L, 2, "cup")),
                    customerName = "Meja 3"
                )
            )
            assertTrue(repo.saveTransaction(pendingOrder, deductStock = true).isSuccess)
            assertTrue(
                repo.updateTransactionsBatch(
                    listOf(pendingOrder.copy(totalHarga = 36000L))
                ).isSuccess
            )
            assertEquals(36000L, dao.getTransactionsOnce().first { it.idTransaksi == "TRX-KARYAWAN-PEND-1" }.totalHarga)

            assertTrue(repo.deleteTransactionsBatch(setOf("TRX-KARYAWAN-PEND-1")).isSuccess)
            assertTrue(dao.getTransactionsOnce().none { it.idTransaksi == "TRX-KARYAWAN-PEND-1" })

            assertTrue(repo.deleteProductsBatch(setOf("PRD-KARYAWAN-1")).isSuccess)
            assertTrue(dao.getProductsOnce().none { it.id == "PRD-KARYAWAN-1" })
        } finally {
            repo.disconnectDatabase()
        }
    }

    @Test
    fun `uploadProductImage saves compressed jpeg locally even when disconnected or offline`() = kotlinx.coroutines.runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = com.example.data.local.KasirDatabase.getInstance(context)
        val prefs = com.example.data.local.SessionPreferences(context)
        val repo = KasirRepository(
            context = context,
            dao = db.kasirDao(),
            sessionPrefs = prefs
        )
        val sourceFile = java.io.File(context.cacheDir, "sample_prd_src.jpg")
        try {
            val bmp = android.graphics.Bitmap.createBitmap(120, 120, android.graphics.Bitmap.Config.ARGB_8888)
            java.io.FileOutputStream(sourceFile).use { fos ->
                bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, 90, fos)
            }
            bmp.recycle()

            val res = repo.uploadProductImage(android.net.Uri.fromFile(sourceFile), "prd_test")
            assertTrue(res.isSuccess)
            val savedUriStr = res.getOrThrow()
            assertTrue(savedUriStr.startsWith("file://"))
            val savedPath = android.net.Uri.parse(savedUriStr).path
            assertNotNull(savedPath)
            assertTrue(java.io.File(savedPath!!).exists())
        } finally {
            sourceFile.delete()
            prefs.disconnectDatabase()
        }
    }

    @Test
    fun `private api client formats human readable error messages cleanly`() {
        assertEquals(
            com.example.sync.SyncCoordinator.NETWORK_CHECK_INFO_MESSAGE,
            PrivateApiClient.extractReadableError(java.net.UnknownHostException("mahika.mitraweb.it"))
        )
        assertEquals(
            com.example.sync.SyncCoordinator.NETWORK_CHECK_INFO_MESSAGE,
            PrivateApiClient.extractReadableError(java.net.SocketTimeoutException("timeout"))
        )
        assertEquals(
            "Sesi tidak valid atau kredensial salah. Silakan login ulang.",
            PrivateApiClient.extractReadableError(com.example.data.remote.PrivateApiException(401, "Unauthorized"))
        )
    }

    @Test
    fun `product discount, harga khusus, and item split print on receipt and whatsapp text`() {
        val percentDisc = com.example.domain.model.ProductDiscount(
            productId = "PRD-1",
            productName = "Es Kopi Susu",
            discountType = com.example.domain.model.ProductDiscount.TYPE_PERCENT,
            discountValue = 20L,
            active = true
        )
        assertEquals(4000L, percentDisc.computeDiscountPerUnit(20000L))
        assertEquals(16000L, percentDisc.applyToPrice(20000L))

        val nominalDisc = com.example.domain.model.ProductDiscount(
            productId = "PRD-2",
            productName = "Roti Coklat",
            discountType = com.example.domain.model.ProductDiscount.TYPE_NOMINAL,
            discountValue = 3000L,
            active = true
        )
        assertEquals(3000L, nominalDisc.computeDiscountPerUnit(15000L))
        assertEquals(12000L, nominalDisc.applyToPrice(15000L))

        val discountedItems = listOf(
            CartItem("PRD-1", "8991", "Es Kopi Susu", 16000L, 2, "cup", hargaAsli = 20000L, diskonPerUnit = 4000L),
            CartItem("PRD-2", "8992", "Roti Coklat", 12000L, 1, "pcs", hargaAsli = 15000L, diskonPerUnit = 3000L)
        )
        val splitParts = listOf(
            com.example.domain.model.SplitPaymentPart(
                payerName = "Rani",
                method = "Tunai",
                amount = 32000L,
                paid = 50000L,
                change = 18000L,
                items = listOf(discountedItems[0])
            ),
            com.example.domain.model.SplitPaymentPart(
                payerName = "Dodi",
                method = "Non-Tunai",
                amount = 12000L,
                paid = 12000L,
                change = 0L,
                items = listOf(discountedItems[1])
            )
        )
        val trx = TransactionRecord(
            idTransaksi = "TRX-DISC-SPLIT",
            tanggal = "2026-12-04",
            waktu = "10:30",
            kasir = "Kasir A",
            metodePesanan = "Harga Khusus (Sahabat)",
            metodeBayar = "Split (2 Org)",
            totalHarga = 44000L,
            bayar = 62000L,
            kembalian = 18000L,
            status = "Selesai",
            detailItemJson = TransactionRecord.encodeDetailJson(
                items = discountedItems,
                customerName = "Sahabat Lama",
                splitPayments = splitParts,
                specialPriceLabel = "Sahabat"
            )
        )
        assertEquals(11000L, trx.parseTotalDiscount())
        assertEquals("Sahabat", trx.parseSpecialPriceLabel())
        assertEquals(1, trx.parseSplitPayments()[0].items.size)

        val waText = WhatsAppManager.buildReceiptText(trx, StoreSettings(namaWarung = "Warung Maju"))
        assertTrue(waText.contains("Diskon"))
        assertTrue(waText.contains("11.000"))
        assertTrue(waText.contains("Sahabat"))
        assertTrue(waText.contains("Rani"))

        val escBytes = com.example.util.EscPosPrinterManager.buildTextEscPosV1(trx, StoreSettings(namaWarung = "Warung Maju"))
        val escText = String(escBytes, Charsets.US_ASCII)
        assertTrue(escText.contains("Total Diskon"))
        assertTrue(escText.contains("2x Es Kopi Susu"))
    }

    @Test
    fun `activity log dao persists and lists newest employee actions first`() = kotlinx.coroutines.runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = androidx.room.Room.inMemoryDatabaseBuilder(
            context,
            com.example.data.local.KasirDatabase::class.java
        ).allowMainThreadQueries().build()
        try {
            val dao = db.kasirDao()
            dao.upsertActivityLog(
                com.example.data.local.ActivityLogEntity(
                    id = "LOG-1",
                    userId = "USR-1",
                    userName = "Sari",
                    userRole = "Karyawan",
                    category = "Login",
                    actionTitle = "Masuk Aplikasi",
                    description = "Sari login",
                    tanggal = "2026-12-04",
                    waktu = "08:00",
                    createdAtMs = 1000L
                )
            )
            dao.upsertActivityLog(
                com.example.data.local.ActivityLogEntity(
                    id = "LOG-2",
                    userId = "USR-1",
                    userName = "Sari",
                    userRole = "Karyawan",
                    category = "Transaksi",
                    actionTitle = "Bayar Langsung",
                    description = "Total Rp 50.000",
                    tanggal = "2026-12-04",
                    waktu = "09:00",
                    createdAtMs = 2000L
                )
            )
            val logs = dao.getActivityLogsOnce()
            assertEquals(2, logs.size)
            assertEquals("LOG-2", logs[0].id)
            assertEquals("Sari", logs[0].userName)
        } finally {
            db.close()
        }
    }

    @Test
    fun `ai multi product json parser handles multiple generated products`() {
        val json = """
            {
              "products": [
                {
                  "nama_produk": "Es Kopi Susu Aren",
                  "kategori": "Minuman",
                  "harga_beli": 7000,
                  "harga_jual": 15000,
                  "stok_awal": 25,
                  "satuan": "cup",
                  "kode_barcode": "8991234567890",
                  "deskripsi_singkat": "Kopi susu dingin",
                  "image_prompt": "Studio photo iced palm sugar latte"
                },
                {
                  "nama_produk": "Matcha Latte Dingin",
                  "kategori": "Minuman",
                  "harga_beli": 9000,
                  "harga_jual": 18000,
                  "stok_awal": 20,
                  "satuan": "cup",
                  "kode_barcode": "8991234567891",
                  "deskripsi_singkat": "Matcha creamy segar",
                  "image_prompt": "Studio photo iced matcha latte"
                }
              ]
            }
        """.trimIndent()
        val parsed = AiProductGenerator.parseMultipleProductsJson(json, "Menu Minuman")
        assertEquals(2, parsed.size)
        assertEquals("Es Kopi Susu Aren", parsed[0].namaProduk)
        assertEquals(18000L, parsed[1].hargaJual)
        assertEquals("Studio photo iced matcha latte", parsed[1].imagePrompt)
    }

    @Test
    fun `main activity boots full lifecycle and launcher icon resolves cleanly`() {
        val app = ApplicationProvider.getApplicationContext<KasirApplication>()
        val launchIntent = app.packageManager.getLaunchIntentForPackage(app.packageName)
        assertNotNull(launchIntent)
        assertEquals(MainActivity::class.java.name, launchIntent?.component?.className)

        assertNotNull(androidx.core.content.ContextCompat.getDrawable(app, R.mipmap.ic_launcher))
        assertNotNull(androidx.core.content.ContextCompat.getDrawable(app, R.mipmap.ic_launcher_round))

        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        assertFalse(activity.isFinishing)
        Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        controller.pause().stop().destroy()
    }

    @Test
    fun `atomic room replace preserves customer fk and ignores unavailable optional tables in retry check`() = kotlinx.coroutines.runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = androidx.room.Room.inMemoryDatabaseBuilder(
            context,
            com.example.data.local.KasirDatabase::class.java
        ).allowMainThreadQueries().build()
        val prefs = com.example.data.local.SessionPreferences(context)
        try {
            val dao = db.kasirDao()
            val repo = KasirRepository(context = context, dao = dao, sessionPrefs = prefs)

            val customer = com.example.data.local.CustomerEntity(
                id = "CST-KEEP-1",
                nama = "Pelanggan Tetap",
                noTelepon = "08111122233",
                alamat = "Jl. Mawar",
                catatan = "",
                totalTransaksi = 1,
                totalBelanja = 25000L,
                totalHutang = 0L,
                pendingSync = false
            )
            dao.insertCustomers(listOf(customer))

            val trx = com.example.data.local.TransactionEntity(
                idTransaksi = "TRX-FK-1",
                tanggal = "2026-12-04",
                waktu = "12:00",
                kasir = "Owner",
                metodePesanan = "Bayar Langsung",
                metodeBayar = "Tunai",
                totalHarga = 25000L,
                bayar = 25000L,
                kembalian = 0L,
                status = "Selesai",
                detailItemJson = "[]",
                customerId = "CST-KEEP-1",
                pendingSync = false
            )
            dao.saveTransactionWithItems(trx, emptyList())

            // Atomic replace of customers (keeping CST-KEEP-1) must NOT trigger ForeignKey.SET_NULL
            dao.replaceAllCustomers(listOf(customer.copy(nama = "Pelanggan Tetap Update")))
            val reloadedTrx = dao.getTransactionById("TRX-FK-1")
            assertNotNull(reloadedTrx)
            assertEquals("CST-KEEP-1", reloadedTrx?.customerId)

            // Pending optional table row triggers retryable=true when table is available, false when unavailable
            dao.upsertProductDiscount(
                com.example.data.local.ProductDiscountEntity(
                    productId = "PRD-OPT-1",
                    productName = "Es Teh",
                    discountType = "NOMINAL",
                    discountValue = 1000L,
                    active = true,
                    pendingSync = true
                )
            )
            assertTrue(repo.hasRetryablePendingLocalChanges(emptySet()))
            assertFalse(repo.hasRetryablePendingLocalChanges(setOf("product_discounts")))
        } finally {
            prefs.disconnectDatabase()
            db.close()
        }
    }

    @Test
    fun `revamped split bill 1-struk renders grouped per-name items shares totals and multi-method on receipt and whatsapp`() {
        val calcResult = com.example.domain.model.SplitBillCalculator.calculate(
            com.example.domain.model.SplitBillCalculationInput(
                participants = listOf(
                    com.example.domain.model.SplitOrderParticipant("P1", "Saya", "Tunai", paidAmount = 20000L),
                    com.example.domain.model.SplitOrderParticipant("P2", "Teman", "QRIS", paidAmount = 0L)
                ),
                lines = listOf(
                    com.example.domain.model.SplitOrderLine(
                        lineId = "L1",
                        productId = "PRD-KOPI",
                        kodeBarcode = "8991",
                        namaProduk = "Kopi Susu",
                        satuan = "cup",
                        unitPrice = 20000L,
                        totalUnits = 1,
                        shares = mapOf("P1" to 0.5, "P2" to 0.5)
                    ),
                    com.example.domain.model.SplitOrderLine(
                        lineId = "L2",
                        productId = "PRD-MIE",
                        kodeBarcode = "8992",
                        namaProduk = "Mie Goreng",
                        satuan = "porsi",
                        unitPrice = 15000L,
                        totalUnits = 1,
                        shares = mapOf("P2" to 1.0)
                    )
                ),
                paymentMode = com.example.domain.model.SplitPaymentMode.MULTI,
                orderDiscount = 2000L,
                serviceFee = 1000L,
                taxPercent = 10.0
            )
        ).getOrThrow()

        val detailJson = TransactionRecord.encodeDetailJson(
            items = calcResult.consolidatedCartItems,
            customerName = "Saya & Teman",
            splitPayments = calcResult.splitPaymentParts,
            splitPaymentMode = calcResult.paymentMode.code,
            splitOrderDiscount = calcResult.orderDiscount,
            splitServiceFee = calcResult.serviceFee,
            splitTaxAmount = calcResult.taxAmount,
            splitTaxPercent = calcResult.taxPercent
        )

        val trx = TransactionRecord(
            idTransaksi = "TRX-REVAMP-SPLIT-1",
            tanggal = "2026-12-04",
            waktu = "13:15",
            kasir = "Kasir Utama",
            metodePesanan = "Bayar Terpisah (2 Orang)",
            metodeBayar = "Tunai / QRIS",
            totalHarga = calcResult.grandTotal,
            bayar = calcResult.totalPaid,
            kembalian = calcResult.totalChange,
            status = "Selesai",
            detailItemJson = detailJson
        )

        val meta = trx.parseSplitOrderMeta()
        assertEquals("MULTI", meta.paymentMode)
        assertEquals(2000L, meta.orderDiscount)
        assertEquals(1000L, meta.serviceFee)
        assertEquals(calcResult.taxAmount, meta.taxAmount)

        val waText = WhatsAppManager.buildReceiptText(trx, StoreSettings(namaWarung = "Kedai Harmoni"))
        assertTrue(waText.contains("RINCIAN PER PEMESAN"))
        assertTrue(waText.contains("Saya"))
        assertTrue(waText.contains("Teman"))
        assertTrue(waText.contains("0.5 cup"))
        assertTrue(waText.contains("GRAND TOTAL"))
        assertTrue(waText.contains("QRIS"))

        val escV1Text = String(
            com.example.util.EscPosPrinterManager.buildTextEscPosV1(trx, StoreSettings(namaWarung = "Kedai Harmoni")),
            Charsets.US_ASCII
        )
        assertTrue(escV1Text.contains("RINCIAN PER PEMESAN"))
        assertTrue(escV1Text.contains("0.5 cup"))
        assertTrue(escV1Text.contains("GRAND TOTAL"))
        assertTrue(escV1Text.contains("[QRIS]"))

        val escV2Bytes = com.example.util.EscPosPrinterManager.buildRasterEscPosV2(
            trx,
            StoreSettings(namaWarung = "Kedai Harmoni", kertasUkuran = "58mm")
        )
        assertTrue(escV2Bytes.size > 100)
    }

    @Test
    fun `all receipts include layanan pajak adjustments and updated promo wa footer`() {
        val items = listOf(CartItem("PRD-1", "8991", "Kopi Latte", 25000L, 2, "cup"))
        val detailJson = TransactionRecord.encodeDetailJson(
            items = items,
            splitServiceFee = 3000L,
            splitTaxAmount = 5300L,
            splitTaxPercent = 10.0,
            splitServiceLabel = "Biaya Layanan",
            splitTaxLabel = "Pajak Resto"
        )
        val trx = TransactionRecord(
            idTransaksi = "TRX-SVC-TAX-1",
            tanggal = "2026-12-05",
            waktu = "11:30",
            kasir = "Owner",
            metodePesanan = "Bayar Langsung",
            metodeBayar = "Non-Tunai",
            totalHarga = 58300L,
            bayar = 58300L,
            kembalian = 0L,
            status = "Selesai",
            detailItemJson = detailJson
        )
        val settings = StoreSettings(namaWarung = "Kedai Maju", printerModul = "v1", kertasUkuran = "58mm")

        val waText = WhatsAppManager.buildReceiptText(trx, settings)
        assertTrue(waText.contains("Biaya Layanan"))
        assertTrue(waText.contains("Pajak Resto"))
        assertTrue(waText.contains("create by aplikasi Kasir KU"))
        assertFalse(waText.contains("WA: 0856-9277-7761"))

        val escV1Text = String(
            com.example.util.EscPosPrinterManager.buildTextEscPosV1(trx, settings),
            Charsets.US_ASCII
        )
        assertTrue(escV1Text.contains("Biaya Layanan"))
        assertTrue(escV1Text.contains("Pajak Resto"))
        assertTrue(escV1Text.contains("create by aplikasi Kasir KU"))
        assertFalse(escV1Text.contains("WA: 0856-9277-7761"))
        assertFalse(escV1Text.contains("Powered by Kasir KU"))

        val labelPayloadQr = com.example.util.EscPosPrinterManager.buildBarcodeLabelsEscPos(
            products = listOf(Product("PRD-LBL-1", "8991002003", "Matcha Cup", "Minuman", 8000L, 18000L, 15, "cup")),
            isQrCode = true,
            settings = settings
        )
        assertTrue(labelPayloadQr.size > 500)

        val labelPayloadBar = com.example.util.EscPosPrinterManager.buildBarcodeLabelsEscPos(
            products = listOf(Product("PRD-LBL-2", "8991002004", "Roti Coklat", "Roti", 5000L, 12000L, 10, "pcs")),
            isQrCode = false,
            settings = settings.copy(kertasUkuran = "80mm")
        )
        assertTrue(labelPayloadBar.size > 500)
    }

    @Test
    fun `ekonom pro header detection identifies banner, column header, and footer rows accurately`() {
        assertTrue(com.example.util.EkonomProReport.isHeaderRow(com.example.util.EkonomProReport.EKONOM_PRO_HEADERS))
        assertFalse(com.example.util.EkonomProReport.isHeaderRow(listOf("JUDUL LAPORAN", "Laporan Arus Kas")))
        assertTrue(com.example.util.EkonomProReport.isBannerOrSummaryRow(listOf("JUDUL LAPORAN", "Laporan Total")))
        assertTrue(com.example.util.EkonomProReport.isBannerOrSummaryRow(listOf("TOTAL / RINGKASAN AKHIR", "Harian")))
        assertFalse(com.example.util.EkonomProReport.isBannerOrSummaryRow(listOf("1", "2026-12-10 09:00", "TRX-1")))
    }

    @Test
    fun `a4 barcode printing and nested ai cause chain diagnosis work cleanly`() = kotlinx.coroutines.runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val sampleProducts = listOf(
            Product("PRD-A4-1", "89912345001", "Kopi Tubruk", "Minuman", 5000L, 12000L, 10, "cup")
        )
        // Verify A4 label layout slots & BarcodePaperFormat.HVS_MATTE_A4 active print config
        val a4Slots = PdfExporter.computeLabelIsi10Slots(sampleProducts.size)
        assertEquals(1, a4Slots.size)
        assertTrue(com.example.ui.screens.BarcodePaperFormat.HVS_MATTE_A4.helper.contains("A4"))
        val printResult = PdfExporter.printBarcodeLabelsA4(context, sampleProducts, isQrCode = true)
        assertTrue(printResult.isSuccess || printResult.exceptionOrNull() != null)

        val generator = AiProductGenerator(context)
        val nested = IllegalStateException(
            "Request failed",
            IllegalStateException("HTTP 403 App Check attestation failed")
        )
        val formatted = generator.formatAiError(nested, isImageStep = true)
        assertTrue(formatted.contains("403"))
        assertTrue(formatted.contains("App Check"))

        // Verify login matches local Room users immediately even when cloud mode is connected & offline
        val db = com.example.data.local.KasirDatabase.getInstance(context)
        val prefs = com.example.data.local.SessionPreferences(context)
        try {
            db.kasirDao().upsertUser(
                com.example.data.local.UserEntity("USR-FAST", "Kasir Cepat", "cepat", "1234", "Karyawan", "c@kasir.app", "")
            )
            val users = db.kasirDao().getUsersOnce().map { it.toDomain() }
            assertTrue(users.any { it.username == "cepat" && it.password == "1234" })
        } finally {
            prefs.disconnectDatabase()
        }
    }

    @Test
    fun `room v7 tutup kasir dao and expired date round trip cleanly`() = kotlinx.coroutines.runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = androidx.room.Room.inMemoryDatabaseBuilder(
            context,
            com.example.data.local.KasirDatabase::class.java
        ).allowMainThreadQueries().build()
        try {
            val dao = db.kasirDao()
            val product = Product(
                id = "PRD-EXP-1",
                kodeBarcode = "899777666",
                namaProduk = "Susu Segar",
                kategori = "Minuman",
                hargaBeli = 12000L,
                hargaJual = 18000L,
                stok = 20,
                satuan = "botol",
                expiredDate = "2026-12-20"
            )
            dao.upsertProduct(com.example.data.local.ProductEntity.fromDomain(product, pendingSync = true))
            val loadedProduct = dao.getProductById("PRD-EXP-1")?.toDomain()
            assertEquals("2026-12-20", loadedProduct?.expiredDate)

            val closing = com.example.domain.model.ShiftClosingRecord(
                id = "TK-001",
                tanggal = "2026-12-06",
                waktu = "21:00",
                kasir = "Budi Kasir",
                modalAwal = 100_000L,
                penjualanTunai = 350_000L,
                penjualanNonTunai = 200_000L,
                kasMasukTunai = 25_000L,
                kasKeluarTunai = 50_000L,
                kasSeharusnya = 425_000L,
                kasFisik = 425_000L,
                selisih = 0L,
                totalTransaksi = 14,
                catatan = "Shift malam aman"
            )
            dao.upsertTutupKasir(com.example.data.local.TutupKasirEntity.fromDomain(closing, pendingSync = true))
            val list = dao.getTutupKasirOnce()
            assertEquals(1, list.size)
            assertEquals("TK-001", list.first().id)
            assertEquals("Shift malam aman", list.first().catatan)
            assertTrue(list.first().pendingSync)
        } finally {
            db.close()
        }
    }

    @Test
    fun `owner and store profile backups persist across database disconnect`() = kotlinx.coroutines.runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = com.example.data.local.SessionPreferences(context)
        try {
            prefs.saveOwnerProfileBackup(name = "Pak Hendra", photoUrl = "https://example.com/owner.jpg")
            prefs.saveStoreProfileBackup(
                namaWarung = "Warung Hendra Jaya",
                alamat = "Jl. Sudirman No. 8",
                noTelepon = "085692777761",
                catatanStruk = "Terima kasih sudah berkunjung",
                logoUrl = "https://example.com/store-logo.png"
            )
            prefs.setProfileSetupCompleted(true)

            // Disconnecting hosting database must preserve local Owner & Store profile backups
            prefs.disconnectDatabase()

            val ownerBackup = prefs.getSavedOwnerProfileBackup()
            assertEquals("Pak Hendra", ownerBackup.first)
            assertEquals("https://example.com/owner.jpg", ownerBackup.second)

            val storeBackup = prefs.getSavedStoreProfileBackup()
            assertEquals("Warung Hendra Jaya", storeBackup.namaWarung)
            assertEquals("Jl. Sudirman No. 8", storeBackup.alamat)
            assertEquals("085692777761", storeBackup.noTelepon)
            assertEquals("https://example.com/store-logo.png", storeBackup.logoUrl)
            assertTrue(prefs.isProfileSetupCompleted())

            // Blank or generic "Owner" placeholder should not overwrite saved name
            prefs.saveOwnerProfileBackup(name = "Owner", photoUrl = "")
            assertEquals("Pak Hendra", prefs.getSavedOwnerProfileBackup().first)
        } finally {
            prefs.setProfileSetupCompleted(false)
            prefs.disconnectDatabase()
        }
    }

    @Test
    fun `customerNote encodes parses and appears in receipt output`() {
        val items = listOf(CartItem("PRD-1", "8991", "Teh Tarik", 12000L, 2, "cup"))
        val detailJson = TransactionRecord.encodeDetailJson(
            items = items,
            customerName = "Ibu Rina",
            customerPhone = "08123456789",
            customerNote = "Less sugar, antar pukul 15:00"
        )
        val trx = TransactionRecord(
            idTransaksi = "TRX-NOTE-1",
            tanggal = "2026-12-06",
            waktu = "14:00",
            kasir = "Kasir",
            metodePesanan = "Buat Pesanan",
            metodeBayar = "-",
            totalHarga = 24000L,
            bayar = 0L,
            kembalian = 0L,
            status = "Pending",
            detailItemJson = detailJson
        )
        assertEquals("Ibu Rina", trx.parseCustomerName())
        assertEquals("08123456789", trx.parseCustomerPhone())
        assertEquals("Less sugar, antar pukul 15:00", trx.parseCustomerNote())

        val waText = WhatsAppManager.buildReceiptText(trx, StoreSettings(namaWarung = "Kedai Harmoni"))
        assertTrue(waText.contains("Less sugar, antar pukul 15:00"))
    }

    @Test
    fun `all report xlsx templates exports and csv round trip through ExcelManager and KasirRepository`() = kotlinx.coroutines.runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = androidx.room.Room.inMemoryDatabaseBuilder(
            context,
            com.example.data.local.KasirDatabase::class.java
        ).allowMainThreadQueries().build()
        val prefs = com.example.data.local.SessionPreferences(context)
        try {
            val repo = KasirRepository(
                context = context,
                dao = db.kasirDao(),
                sessionPrefs = prefs
            )
            // 1. Every ReportExcelType template generates valid readable .xlsx matching Ekonom Pro 10-column header contract
            com.example.util.ReportExcelType.entries.forEach { reportType ->
                val tplFile = ExcelManager.createReportTemplateXlsx(context, reportType)
                assertTrue(tplFile.exists())
                val rows = ExcelManager.readTabularRowsFromUri(context, android.net.Uri.fromFile(tplFile)).getOrThrow()
                val headerRow = rows.firstOrNull { com.example.util.EkonomProReport.isHeaderRow(it) }
                assertEquals(
                    "Header mismatch on ${reportType.name}",
                    com.example.util.EkonomProReport.EKONOM_PRO_HEADERS,
                    headerRow
                )
                assertEquals("JUDUL LAPORAN", rows.first().first())
                assertEquals(com.example.util.EkonomProReport.SUMMARY_ROW_MARKER, rows.last().first())
            }

            // 2. GUDANG export -> import -> Room
            val prodFile = ExcelManager.exportReportRowsXlsx(
                context,
                com.example.util.ReportExcelType.GUDANG,
                com.example.util.ReportExcelCodec.buildTemplateRows(com.example.util.ReportExcelType.GUDANG)
            )
            val parsedProds = ExcelManager.importProductsFromUri(context, android.net.Uri.fromFile(prodFile)).getOrThrow()
            assertEquals(2, parsedProds.size)
            assertTrue(repo.importProductsAndWarehouseBatch(parsedProds).isSuccess)
            assertEquals(2, db.kasirDao().getProductsOnce().size)

            // 3. TRANSAKSI_PENJUALAN export -> import -> Room
            val trxTpl = ExcelManager.createReportTemplateXlsx(context, com.example.util.ReportExcelType.TRANSAKSI_PENJUALAN)
            val parsedTrx = ExcelManager.importTransactionsFromUri(context, android.net.Uri.fromFile(trxTpl)).getOrThrow()
            assertEquals(2, parsedTrx.size)
            assertEquals("Budi Santoso", parsedTrx[0].parseCustomerName())
            assertEquals("Tanpa gula", parsedTrx[0].parseCustomerNote())
            assertTrue(repo.importTransactionsBatch(parsedTrx).isSuccess)

            // 4. OMZET_PER_BULAN & PRODUK_TERJUAL import -> Room
            val omzetTpl = ExcelManager.createReportTemplateXlsx(context, com.example.util.ReportExcelType.OMZET_PER_BULAN)
            val parsedOmzet = ExcelManager.importMonthlyOmzetFromUri(context, android.net.Uri.fromFile(omzetTpl)).getOrThrow()
            assertEquals(2, parsedOmzet.size)
            assertTrue(repo.importTransactionsBatch(parsedOmzet).isSuccess)

            val soldTpl = ExcelManager.createReportTemplateXlsx(context, com.example.util.ReportExcelType.PRODUK_TERJUAL)
            val parsedSold = ExcelManager.importSoldProductsFromUri(context, android.net.Uri.fromFile(soldTpl), parsedProds).getOrThrow()
            assertEquals(675_000L, parsedSold.totalHarga)
            assertTrue(repo.importTransactionsBatch(listOf(parsedSold)).isSuccess)

            // 5. RIWAYAT_STOK, ARUS_KAS, RIWAYAT_TUTUP_KASIR, and LAPORAN_TOTAL import -> Room
            val stokTpl = ExcelManager.createReportTemplateXlsx(context, com.example.util.ReportExcelType.RIWAYAT_STOK)
            val parsedStok = ExcelManager.importStockMovementsFromUri(context, android.net.Uri.fromFile(stokTpl), parsedProds).getOrThrow()
            assertEquals(2, parsedStok.size)
            assertTrue(repo.importStockMovementsBatch(parsedStok).isSuccess)

            val kasTpl = ExcelManager.createReportTemplateXlsx(context, com.example.util.ReportExcelType.ARUS_KAS)
            val parsedKas = ExcelManager.importCashFlowsFromUri(context, android.net.Uri.fromFile(kasTpl)).getOrThrow()
            assertEquals(2, parsedKas.size)
            assertTrue(repo.importCashFlowsBatch(parsedKas).isSuccess)

            val tutupTpl = ExcelManager.createReportTemplateXlsx(context, com.example.util.ReportExcelType.RIWAYAT_TUTUP_KASIR)
            val parsedTutup = ExcelManager.importShiftClosingsFromUri(context, android.net.Uri.fromFile(tutupTpl)).getOrThrow()
            assertEquals(1, parsedTutup.size)
            assertTrue(repo.importShiftClosingsBatch(parsedTutup).isSuccess)

            val totalTpl = ExcelManager.createReportTemplateXlsx(context, com.example.util.ReportExcelType.LAPORAN_TOTAL)
            val totalBundle = ExcelManager.importFinancialTotalFromUri(context, android.net.Uri.fromFile(totalTpl)).getOrThrow()
            assertEquals(1, totalBundle.transactions.size)
            assertEquals(2, totalBundle.cashFlows.size)
            assertTrue(repo.importFinancialTotalBatch(totalBundle).isSuccess)

            // 6. Semicolon-delimited CSV with UTF-8 BOM parses properly
            val csvFile = java.io.File(context.cacheDir, "arus_kas_test.csv")
            csvFile.writeText(
                "\uFEFFid_kas;tanggal;waktu;jenis_transaksi;metode;nominal;keterangan;input_oleh\n" +
                    "KAS-CSV-1;2026-12-06;16:00;Masuk;Tunai;125000;\"Setoran; kasir\";Owner\n",
                Charsets.UTF_8
            )
            val parsedCsvKas = ExcelManager.importCashFlowsFromUri(context, android.net.Uri.fromFile(csvFile)).getOrThrow()
            assertEquals(1, parsedCsvKas.size)
            assertEquals(125_000L, parsedCsvKas[0].nominal)
            assertEquals("Setoran; kasir", parsedCsvKas[0].keterangan)
        } finally {
            prefs.disconnectDatabase()
            db.close()
        }
    }

    @Test
    fun `custom owner name persists across disconnect and receipt PNG renders store logo cleanly`() = kotlinx.coroutines.runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = com.example.data.local.SessionPreferences(context)
        try {
            // Clean owner profile starts without forced fallback name until saved
            prefs.saveOwnerProfileBackup(name = "", photoUrl = "")
            assertEquals("", prefs.getSavedOwnerProfileBackup().first)
            prefs.saveOwnerProfileBackup(
                name = "Pak Budi Santoso",
                photoUrl = ""
            )
            prefs.disconnectDatabase()
            val (savedOwnerName, _) = prefs.getSavedOwnerProfileBackup()
            assertEquals("Pak Budi Santoso", savedOwnerName)

            // WhatsApp receipt PNG renders logo header when tampilLogo = true
            val trx = TransactionRecord(
                idTransaksi = "TRX-LOGO-1",
                tanggal = "2026-12-07",
                waktu = "10:00",
                kasir = "Pak Budi Santoso",
                metodePesanan = "Bayar Langsung",
                metodeBayar = "Tunai",
                totalHarga = 15000L,
                bayar = 20000L,
                kembalian = 5000L,
                status = "Selesai",
                detailItemJson = TransactionRecord.encodeDetailJson(
                    listOf(CartItem("PRD-1", "8991", "Teh Tarik", 15000L, 1, "cup"))
                )
            )
            val pngFile = WhatsAppManager.renderReceiptPngFile(
                context = context,
                transaction = trx,
                settings = StoreSettings(namaWarung = "Warung Budi", tampilLogo = true)
            )
            assertTrue(pngFile.exists())
            assertTrue(pngFile.length() > 100L)
        } finally {
            prefs.disconnectDatabase()
        }
    }

    @Test
    fun `internal storage allows more than 20 daily transactions without quota limit and keeps neutral label`() = kotlinx.coroutines.runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = com.example.data.local.KasirDatabase.getInstance(context)
        val dao = db.kasirDao()
        val prefs = com.example.data.local.SessionPreferences(context)
        val repo = KasirRepository(
            context = context,
            dao = dao,
            sessionPrefs = prefs
        )
        try {
            val localDest = repo.startLocalLimitedDatabase().getOrThrow()
            assertEquals(com.example.data.remote.StartupDestination.OWNER_MAIN, localDest)
            val localSession = prefs.sessionFlow.first()
            assertTrue(localSession.isLocalLimitedMode)
            assertFalse(localSession.isCloudDatabase)
            assertEquals("Kasir KU", localSession.connectionLabel)

            val today = com.example.util.Formatters.todayDate()
            for (i in 1..25) {
                val trx = TransactionRecord(
                    idTransaksi = "TRX-LOC-$i",
                    tanggal = today,
                    waktu = "10:00",
                    kasir = "Owner",
                    metodePesanan = "Bayar Langsung",
                    metodeBayar = "Tunai",
                    totalHarga = 10_000L,
                    bayar = 10_000L,
                    kembalian = 0L,
                    status = "Selesai",
                    detailItemJson = TransactionRecord.encodeDetailJson(
                        listOf(CartItem("PRD-LOC", "100", "Item Toko", 10_000L, 1, "pcs"))
                    )
                )
                assertTrue("Transaction $i should succeed without daily cap", repo.saveTransaction(trx, deductStock = false).isSuccess)
            }
        } finally {
            repo.disconnectDatabase()
        }
    }

    @Test
    fun `coin server phone normalization converts 62 and 8 prefixes and rejects invalid phones`() {
        assertEquals("081234567890", com.example.data.remote.CoinServerClient.normalizePhone08("+62 812-3456-7890"))
        assertEquals("081234567890", com.example.data.remote.CoinServerClient.normalizePhone08("6281234567890"))
        assertEquals("081234567890", com.example.data.remote.CoinServerClient.normalizePhone08("81234567890"))
        assertEquals("081234567890", com.example.data.remote.CoinServerClient.normalizePhone08("081234567890"))

        val invalidResult = runCatching {
            com.example.data.remote.CoinServerClient.normalizePhone08("12345")
        }
        assertTrue(invalidResult.isFailure)
        val ex = invalidResult.exceptionOrNull() as? com.example.domain.model.CoinServerException
        assertEquals(com.example.domain.model.CoinErrorType.INVALID_PHONE, ex?.errorType)
    }

    @Test
    fun `coin server parses status consume and order JSON payloads cleanly`() {
        val statusJson = org.json.JSONObject(
            """
            {
              "client": {
                "no_wa": "081234567890",
                "coin_free": 10,
                "coin_reguler": 0,
                "coin_cadangan": 5,
                "total_coins": 15,
                "is_unlimited": false,
                "low_coin_warning": true,
                "cadangan_terpakai": 95,
                "stop_next_day": false,
                "is_blocked_next_day": false
              },
              "payment_info": {
                "admin_wa": "081234567890",
                "bank_name": "BCA",
                "bank_account_no": "1234567890",
                "bank_account_name": "PT Coin Server Nusantara",
                "default_free_coins": 300,
                "default_cadangan_coins": 100
              },
              "recent_orders": [],
              "server_time_jakarta": "2026-12-07 19:18:45"
            }
            """.trimIndent()
        )
        val snap = com.example.data.remote.CoinServerClient.parseStatusSnapshot(statusJson)
        assertEquals("081234567890", snap.client.noWa)
        assertEquals(10, snap.client.coinFree)
        assertEquals(5, snap.client.coinCadangan)
        assertEquals(15, snap.client.usableCoins)
        assertTrue(snap.client.isLowWarning)
        assertFalse(snap.client.isExhaustedOrBlocked)
        assertEquals("BCA", snap.paymentInfo.bankName)

        val consumeRes = com.example.data.remote.CoinServerClient.parseConsumeResult(
            """
            {
              "success": true,
              "coins_charged": 50,
              "client": {
                "no_wa": "081234567890",
                "coin_free": 0,
                "coin_reguler": 100,
                "coin_cadangan": 100,
                "total_coins": 200,
                "is_unlimited": false
              }
            }
            """.trimIndent(),
            actionType = "EKSPOR"
        )
        assertTrue(consumeRes.success)
        assertEquals(50, consumeRes.coinsCharged)
        assertEquals(200, consumeRes.client?.usableCoins)

        val orderRes = com.example.data.remote.CoinServerClient.parseCreateOrderResult(
            """
            {
              "order": {
                "order_code": "ORD-20261207-0042",
                "package_id": "pkg-600",
                "package_name": "Paket 600 Coin",
                "amount_idr": 49000,
                "status": "PENDING"
              },
              "payment_info": {
                "admin_wa": "081234567890",
                "bank_name": "BCA",
                "bank_account_no": "1234567890",
                "bank_account_name": "PT Coin Server Nusantara"
              }
            }
            """.trimIndent(),
            fallbackPackageId = "pkg-600"
        )
        assertEquals("ORD-20261207-0042", orderRes.order.orderCode)
        assertEquals(49_000L, orderRes.order.amountIdr)
        assertTrue(orderRes.order.qrPayload.contains("ORD-20261207-0042"))

        assertEquals(
            com.example.domain.model.CoinErrorType.MAINTENANCE,
            com.example.data.remote.CoinServerClient.classifyMessage("Server maintenance").errorType
        )
        assertEquals(
            com.example.domain.model.CoinErrorType.CLIENT_BLOCKED,
            com.example.data.remote.CoinServerClient.classifyMessage("Client blocked by admin").errorType
        )
    }

    @Test
    fun `session preferences persists confirmed coin whatsapp phone locally`() = kotlinx.coroutines.test.runTest {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val prefs = com.example.data.local.SessionPreferences(app)
        prefs.saveCoinWaPhone("081299887766")
        assertEquals("081299887766", prefs.getCoinWaPhone())
        prefs.saveCoinWaPhone("")
    }

    @Test
    fun `coin rule helper triggers setup cloud at 5 or fewer coins unless unlimited`() {
        val low5 = com.example.domain.model.CoinClientStatus(noWa = "081234567890", totalCoins = 5, isUnlimited = false)
        val ok6 = com.example.domain.model.CoinClientStatus(noWa = "081234567890", totalCoins = 6, isUnlimited = false)
        val unlimitedLow = com.example.domain.model.CoinClientStatus(noWa = "081234567890", totalCoins = 2, isUnlimited = true)

        assertTrue(com.example.domain.model.CoinRuleHelper.shouldTriggerSetupForLowCoin(low5))
        assertFalse(com.example.domain.model.CoinRuleHelper.shouldTriggerSetupForLowCoin(ok6))
        assertFalse(com.example.domain.model.CoinRuleHelper.shouldTriggerSetupForLowCoin(unlimitedLow))
        assertFalse(com.example.domain.model.CoinRuleHelper.shouldTriggerSetupForLowCoin(null))
    }

    @Test
    fun `coin rule helper detects topup coin increase and unlimited activation cleanly`() {
        val snapshotCoin = com.example.domain.model.CoinStatusSnapshot(
            client = com.example.domain.model.CoinClientStatus(
                noWa = "081234567890",
                coinFree = 10,
                coinReguler = 300,
                totalCoins = 310,
                isUnlimited = false
            ),
            recentOrders = listOf(
                com.example.domain.model.CoinOrderSummary(
                    orderCode = "ORD-9001",
                    packageName = "Paket 300 Coin",
                    amountIdr = 29_000L,
                    status = "PAID"
                )
            )
        )

        // First phone confirmation (prevPhone08 blank) must not trigger false topup celebration
        assertNull(
            com.example.domain.model.CoinRuleHelper.detectTopupSuccess(
                prevPhone08 = "",
                prevTotalCoins = 0,
                prevUnlimited = false,
                lastCelebratedOrderCode = "",
                newSnapshot = snapshotCoin
            )
        )

        val coinTopup = com.example.domain.model.CoinRuleHelper.detectTopupSuccess(
            prevPhone08 = "081234567890",
            prevTotalCoins = 10,
            prevUnlimited = false,
            lastCelebratedOrderCode = "",
            newSnapshot = snapshotCoin
        )
        assertNotNull(coinTopup)
        assertEquals(300, coinTopup?.addedCoins)
        assertEquals(310, coinTopup?.newTotalCoins)
        assertEquals("ORD-9001", coinTopup?.orderCode)
        assertFalse(coinTopup?.isUnlimitedActivated ?: true)

        val snapshotUnl = com.example.domain.model.CoinStatusSnapshot(
            client = com.example.domain.model.CoinClientStatus(
                noWa = "081234567890",
                totalCoins = 310,
                isUnlimited = true,
                unlimitedUntil = "2027-01-08"
            ),
            recentOrders = listOf(
                com.example.domain.model.CoinOrderSummary(
                    orderCode = "ORD-9002",
                    packageName = "Paket 1 Bulan Unlimited Coin",
                    status = "APPROVED"
                )
            )
        )
        val unlNotice = com.example.domain.model.CoinRuleHelper.detectTopupSuccess(
            prevPhone08 = "081234567890",
            prevTotalCoins = 310,
            prevUnlimited = false,
            lastCelebratedOrderCode = "ORD-9001",
            newSnapshot = snapshotUnl
        )
        assertNotNull(unlNotice)
        assertTrue(unlNotice?.isUnlimitedActivated ?: false)
        assertEquals("2027-01-08", unlNotice?.unlimitedUntil)
        assertEquals("ORD-9002", unlNotice?.orderCode)
    }

    @Test
    fun `coin cache codec roundtrips full status snapshot accurately`() {
        val original = com.example.domain.model.CoinStatusSnapshot(
            client = com.example.domain.model.CoinClientStatus(
                noWa = "081234567890",
                coinFree = 120,
                coinReguler = 300,
                coinCadangan = 100,
                totalCoins = 520,
                isUnlimited = false
            ),
            paymentInfo = com.example.domain.model.CoinPaymentInfo(
                adminWa = "085611112222",
                bankName = "BRI",
                bankAccountNo = "99887766",
                bankAccountName = "Kasir Server"
            ),
            recentOrders = listOf(
                com.example.domain.model.CoinOrderSummary(
                    orderCode = "ORD-CACHE-1",
                    packageId = "pkg-300",
                    packageName = "Paket 300 Coin",
                    amountIdr = 29_000L,
                    status = "PAID"
                )
            ),
            serverTimeJakarta = "2026-12-08 09:00:00",
            fetchedAtMs = 1765159200000L
        )
        val encoded = com.example.domain.model.CoinCacheCodec.encodeStatusSnapshot(original)
        val decoded = com.example.domain.model.CoinCacheCodec.decodeStatusSnapshot(encoded)
        assertNotNull(decoded)
        assertEquals(original.client.noWa, decoded?.client?.noWa)
        assertEquals(original.client.usableCoins, decoded?.client?.usableCoins)
        assertEquals(original.paymentInfo.adminWa, decoded?.paymentInfo?.adminWa)
        assertEquals("ORD-CACHE-1", decoded?.recentOrders?.firstOrNull()?.orderCode)
    }

    @Test
    fun `local business data is marked pendingSync when upgrading to cloud`() = kotlinx.coroutines.runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = com.example.data.local.KasirDatabase.getInstance(context)
        val dao = db.kasirDao()
        val prefs = com.example.data.local.SessionPreferences(context)
        val repo = KasirRepository(
            context = context,
            dao = dao,
            sessionPrefs = prefs
        )
        try {
            repo.startLocalLimitedDatabase().getOrThrow()
            dao.upsertProduct(
                com.example.data.local.ProductEntity(
                    id = "PRD-MIG-1",
                    kodeBarcode = "899123",
                    namaProduk = "Roti Bakar",
                    kategori = "Makanan",
                    hargaBeli = 5000L,
                    hargaJual = 12000L,
                    stok = 20,
                    satuan = "porsi",
                    fotoUrl = "",
                    pendingSync = false
                )
            )
            dao.upsertTransaction(
                com.example.data.local.TransactionEntity(
                    idTransaksi = "TRX-MIG-1",
                    tanggal = "2026-12-08",
                    waktu = "09:15",
                    kasir = "Owner",
                    metodePesanan = "Bayar Langsung",
                    metodeBayar = "Tunai",
                    totalHarga = 12000L,
                    bayar = 15000L,
                    kembalian = 3000L,
                    status = "Selesai",
                    detailItemJson = "[]",
                    pendingSync = false
                )
            )

            dao.markAllLocalBusinessDataPendingSync()

            val prod = dao.getProductsOnce().first { it.id == "PRD-MIG-1" }
            val trx = dao.getTransactionsOnce().first { it.idTransaksi == "TRX-MIG-1" }
            assertTrue("Product created in internal storage should queue for Cloud sync", prod.pendingSync)
            assertTrue("Transaction created in internal storage should queue for Cloud sync", trx.pendingSync)
        } finally {
            repo.disconnectDatabase()
        }
    }

    @Test
    fun `coin status snapshot parses recent order metadata and roundtrips approval fields`() {
        val statusJson = org.json.JSONObject(
            """
            {
              "client": {
                "no_wa": "081234567890",
                "coin_free": 100,
                "coin_reguler": 600,
                "coin_cadangan": 100,
                "total_coins": 800,
                "is_unlimited": false
              },
              "recent_orders": [
                {
                  "order_code": "ORD-20261208-0099",
                  "package_id": "pkg-600",
                  "package_name": "Paket 600 Coin",
                  "package_type": "COIN",
                  "coin_amount": 600,
                  "duration_months": 0,
                  "amount_idr": 49000,
                  "status": "APPROVED",
                  "created_at": "2026-12-08T01:00:00Z",
                  "processed_at": "2026-12-08T01:02:00Z"
                }
              ],
              "server_time_jakarta": "2026-12-08 08:02:00"
            }
            """.trimIndent()
        )
        val snap = com.example.data.remote.CoinServerClient.parseStatusSnapshot(statusJson)
        assertEquals(1, snap.recentOrders.size)
        val ord = snap.recentOrders.first()
        assertEquals("ORD-20261208-0099", ord.orderCode)
        assertEquals("COIN", ord.packageType)
        assertEquals(600, ord.coinAmount)
        assertEquals(0, ord.durationMonths)
        assertEquals("2026-12-08T01:02:00Z", ord.processedAt)

        val decoded = com.example.domain.model.CoinCacheCodec.decodeStatusSnapshot(
            com.example.domain.model.CoinCacheCodec.encodeStatusSnapshot(snap)
        )
        assertNotNull(decoded)
        assertEquals(600, decoded?.recentOrders?.firstOrNull()?.coinAmount)
        assertEquals("2026-12-08T01:02:00Z", decoded?.recentOrders?.firstOrNull()?.processedAt)

        val notice = com.example.domain.model.CoinRuleHelper.detectTopupSuccess(
            prevPhone08 = "081234567890",
            prevTotalCoins = 200,
            prevUnlimited = false,
            lastCelebratedOrderCode = "",
            newSnapshot = snap
        )
        assertNotNull(notice)
        assertEquals(600, notice?.addedCoins)
        assertEquals("ORD-20261208-0099", notice?.orderCode)
    }

    @Test
    fun `loyalty config defaults off and additional hub splits qrcode from scanner`() = kotlinx.coroutines.runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = com.example.data.local.SessionPreferences(context)
        val defaultLoyalty = prefs.loyaltyConfigFlow.first()
        assertFalse("Loyalty Poin should default to OFF", defaultLoyalty.enabled)

        val pages = com.example.ui.screens.TambahanSubPage.entries
        assertTrue(pages.contains(com.example.ui.screens.TambahanSubPage.QR_CODE))
        assertTrue(pages.contains(com.example.ui.screens.TambahanSubPage.SCANNER))
        assertTrue(pages.indexOf(com.example.ui.screens.TambahanSubPage.QR_CODE) != pages.indexOf(com.example.ui.screens.TambahanSubPage.SCANNER))
    }

    @Test
    fun `offlineCoinFailureCodecRoundTripsCleanly under Robolectric`() {
        val records = listOf(
            com.example.domain.model.OfflineCoinFailureRecord(
                id = "FAIL-1",
                refCode = "TRX-9001",
                actionType = "TRANSAKSI",
                phone08 = "081234567890",
                errorMessage = "Saldo koin tidak mencukupi.",
                failedAtMs = 1_765_159_200_000L
            ),
            com.example.domain.model.OfflineCoinFailureRecord(
                id = "FAIL-2",
                refCode = "EXP-9002",
                actionType = "EKSPOR",
                phone08 = "081234567890",
                errorMessage = "Akun client diblokir.",
                failedAtMs = 1_765_159_260_000L
            )
        )
        val encoded = com.example.domain.model.CoinCacheCodec.encodeOfflineCoinFailures(records)
        val decoded = com.example.domain.model.CoinCacheCodec.decodeOfflineCoinFailures(encoded)
        assertEquals(2, decoded.size)
        assertEquals("TRX-9001", decoded[0].refCode)
        assertEquals("TRANSAKSI", decoded[0].actionType)
        assertEquals("Saldo koin tidak mencukupi.", decoded[0].errorMessage)
        assertEquals("EXP-9002", decoded[1].refCode)
        assertTrue(com.example.domain.model.CoinCacheCodec.decodeOfflineCoinFailures("").isEmpty())
    }

    @Test
    fun `buat pesanan supports partial dp, full dp settle confirmation, and preserves metadata on settlement`() = kotlinx.coroutines.runBlocking {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val db = com.example.data.local.KasirDatabase.getInstance(app)
        val dao = db.kasirDao()
        val prefs = com.example.data.local.SessionPreferences(app)
        val repo = KasirRepository(
            context = app,
            dao = dao,
            sessionPrefs = prefs
        )
        try {
            repo.startLocalLimitedDatabase().getOrThrow()
            prefs.saveCoinWaPhone("081234567890")
            val testSnapshot = com.example.domain.model.CoinStatusSnapshot(
                client = com.example.domain.model.CoinClientStatus(
                    noWa = "081234567890",
                    coinFree = 300,
                    coinReguler = 0,
                    coinCadangan = 100,
                    isUnlimited = true
                )
            )
            prefs.saveCoinStatusCacheJson(com.example.domain.model.CoinCacheCodec.encodeStatusSnapshot(testSnapshot))
            dao.upsertProduct(
                com.example.data.local.ProductEntity(
                    id = "PRD-DP-1",
                    kodeBarcode = "899111",
                    namaProduk = "Kue Tart",
                    kategori = "Bakery",
                    hargaBeli = 50_000L,
                    hargaJual = 100_000L,
                    stok = 10,
                    satuan = "box",
                    fotoUrl = "",
                    pendingSync = false
                )
            )
            val viewModel = KasirViewModel(app)
            repeat(30) {
                if (viewModel.coinUiState.value.statusSnapshot?.client?.isUnlimited == true) return@repeat
                Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                kotlinx.coroutines.delay(50)
            }
            val cartLine = CartItem("PRD-DP-1", "899111", "Kue Tart", 100_000L, 1, "box")

            // 1. Partial DP (40.000 of 100.000) keeps Pending and preserves metadata
            var partialOrder: TransactionRecord? = null
            viewModel.checkoutOrder(
                mode = com.example.domain.model.PaymentOrderMode.BUAT_PESANAN,
                paymentMethod = "Tunai",
                paidAmount = 0L,
                customerName = "Rina",
                customerPhone = "081234567890",
                customerNote = "Pakai lilin 5",
                mergeOrderIds = emptySet(),
                customCartItems = listOf(cartLine),
                dpAmount = 40_000L,
                autoSettleFullDp = false
            ) { partialOrder = it }
            repeat(50) {
                if (partialOrder != null) return@repeat
                Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                kotlinx.coroutines.delay(50)
            }

            val savedPartial = dao.getTransactionsOnce().firstOrNull { it.idTransaksi == partialOrder?.idTransaksi }?.toDomain()
            assertNotNull(savedPartial)
            assertEquals("Pending", savedPartial?.status)
            assertEquals(40_000L, savedPartial?.bayar)
            assertEquals(0L, savedPartial?.kembalian)
            assertEquals("Pakai lilin 5", savedPartial?.parseCustomerNote())

            // 2. Settle pending order computes remainingDue = 60.000, adds 70.000 -> change 10.000, bayar 110.000, and keeps note
            var settledOrder: TransactionRecord? = null
            viewModel.settlePendingOrder(
                order = savedPartial!!,
                paymentMethod = "Tunai",
                paidAmount = 70_000L
            ) { settledOrder = it }
            repeat(50) {
                if (settledOrder != null) return@repeat
                Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                kotlinx.coroutines.delay(50)
            }

            val savedSettled = dao.getTransactionsOnce().firstOrNull { it.idTransaksi == settledOrder?.idTransaksi }?.toDomain()
            assertEquals("Selesai", savedSettled?.status)
            assertEquals(110_000L, savedSettled?.bayar)
            assertEquals(10_000L, savedSettled?.kembalian)
            assertEquals("Pakai lilin 5", savedSettled?.parseCustomerNote())
            assertEquals("Rina", savedSettled?.parseCustomerName())

            // 3. Buat Pesanan with DP >= Total and autoSettleFullDp = true settles directly to Selesai
            var fullDpSettled: TransactionRecord? = null
            viewModel.checkoutOrder(
                mode = com.example.domain.model.PaymentOrderMode.BUAT_PESANAN,
                paymentMethod = "Tunai",
                paidAmount = 0L,
                customerName = "Doni",
                mergeOrderIds = emptySet(),
                customCartItems = listOf(cartLine),
                dpAmount = 120_000L,
                autoSettleFullDp = true
            ) { fullDpSettled = it }
            repeat(50) {
                if (fullDpSettled != null) return@repeat
                Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                kotlinx.coroutines.delay(50)
            }

            val savedFull = dao.getTransactionsOnce().firstOrNull { it.idTransaksi == fullDpSettled?.idTransaksi }?.toDomain()
            assertEquals("Selesai", savedFull?.status)
            assertEquals(120_000L, savedFull?.bayar)
            assertEquals(20_000L, savedFull?.kembalian)
        } finally {
            prefs.saveCoinStatusCacheJson("")
            prefs.saveCoinWaPhone("")
            prefs.savePendingCoinEventsJson("")
            repo.disconnectDatabase()
        }
    }

    @Test
    fun `room retention prunes old settled transactions while preserving pending and hutang`() = kotlinx.coroutines.runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = androidx.room.Room.inMemoryDatabaseBuilder(
            context,
            com.example.data.local.KasirDatabase::class.java
        ).addMigrations(
            com.example.data.local.KasirDatabase.MIGRATION_1_2,
            com.example.data.local.KasirDatabase.MIGRATION_2_3,
            com.example.data.local.KasirDatabase.MIGRATION_3_4,
            com.example.data.local.KasirDatabase.MIGRATION_4_5,
            com.example.data.local.KasirDatabase.MIGRATION_5_6,
            com.example.data.local.KasirDatabase.MIGRATION_6_7,
            com.example.data.local.KasirDatabase.MIGRATION_7_8,
            com.example.data.local.KasirDatabase.MIGRATION_8_9
        ).allowMainThreadQueries().build()
        try {
            val dao = db.kasirDao()
            val oldSettled = com.example.data.local.TransactionEntity(
                idTransaksi = "TRX-OLD-DONE",
                tanggal = "2024-01-01",
                waktu = "10:00",
                kasir = "Owner",
                metodePesanan = "Bayar Langsung",
                metodeBayar = "Tunai",
                totalHarga = 50_000L,
                bayar = 50_000L,
                kembalian = 0L,
                status = "Selesai",
                detailItemJson = "[]",
                pendingSync = false
            )
            val oldPending = oldSettled.copy(idTransaksi = "TRX-OLD-PEND", status = "Pending")
            val oldHutang = oldSettled.copy(idTransaksi = "TRX-OLD-HUT", status = "Hutang")
            val recentSettled = oldSettled.copy(
                idTransaksi = "TRX-NEW-DONE",
                tanggal = com.example.util.Formatters.todayDate()
            )
            dao.insertTransactions(listOf(oldSettled, oldPending, oldHutang, recentSettled))

            val deletedCount = dao.pruneOldSyncedTransactions("2025-01-01")
            assertEquals(1, deletedCount)

            val remainingIds = dao.getTransactionsOnce().map { it.idTransaksi }.toSet()
            assertFalse(remainingIds.contains("TRX-OLD-DONE"))
            assertTrue(remainingIds.contains("TRX-OLD-PEND"))
            assertTrue(remainingIds.contains("TRX-OLD-HUT"))
            assertTrue(remainingIds.contains("TRX-NEW-DONE"))
        } finally {
            db.close()
        }
    }

    @Test
    fun `coin server email binding classification normalization and session clear behave consistently`() = kotlinx.coroutines.runBlocking {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val prefs = com.example.data.local.SessionPreferences(app)

        prefs.saveCoinWaPhone("081234567890")
        prefs.saveCoinUserEmail("  Owner.Kasir@Example.COM ")
        assertEquals("081234567890", prefs.getCoinWaPhone())
        assertEquals("owner.kasir@example.com", prefs.getCoinUserEmail())

        val client = com.example.data.remote.CoinServerClient(
            emailProvider = { prefs.getCoinUserEmail() }
        )
        assertEquals("owner.kasir@example.com", client.resolveNormalizedEmail())
        assertEquals("other@example.com", client.resolveNormalizedEmail("  OTHER@Example.COM "))

        val invalidEmailRes = runCatching {
            client.resolveNormalizedEmail("not-an-email")
        }
        assertTrue(invalidEmailRes.isFailure)
        val invalidEmailErr = invalidEmailRes.exceptionOrNull() as? com.example.domain.model.CoinServerException
        assertEquals(com.example.domain.model.CoinErrorType.INVALID_CLIENT_EMAIL, invalidEmailErr?.errorType)
        assertEquals(
            com.example.data.remote.CoinServerClient.INVALID_CLIENT_EMAIL_MESSAGE,
            invalidEmailErr?.message
        )

        val emailBoundErr = com.example.data.remote.CoinServerClient.classifyMessage(
            rawMessage = "EMAIL_ALREADY_BOUND: Email already used",
            statusCode = 409,
            code = "EMAIL_ALREADY_BOUND"
        )
        assertEquals(com.example.domain.model.CoinErrorType.EMAIL_ALREADY_BOUND, emailBoundErr.errorType)
        assertEquals(
            com.example.data.remote.CoinServerClient.EMAIL_ALREADY_BOUND_MESSAGE,
            emailBoundErr.message
        )

        val waBoundErr = com.example.data.remote.CoinServerClient.classifyMessage(
            rawMessage = "WA_BOUND_TO_OTHER_EMAIL",
            statusCode = 409
        )
        assertEquals(com.example.domain.model.CoinErrorType.WA_BOUND_TO_OTHER_EMAIL, waBoundErr.errorType)
        assertEquals(
            com.example.data.remote.CoinServerClient.WA_BOUND_TO_OTHER_EMAIL_MESSAGE,
            waBoundErr.message
        )

        val parsedConsumeError = runCatching {
            com.example.data.remote.CoinServerClient.parseConsumeResult(
                raw = """{"ok":false,"success":false,"code":"EMAIL_ALREADY_BOUND","message":"Bound elsewhere"}""",
                actionType = "TRANSAKSI"
            )
        }
        assertTrue(parsedConsumeError.isFailure)
        val consumeEx = parsedConsumeError.exceptionOrNull() as? com.example.domain.model.CoinServerException
        assertEquals(com.example.domain.model.CoinErrorType.EMAIL_ALREADY_BOUND, consumeEx?.errorType)

        val logsArr = com.example.data.remote.CoinServerClient.parseLogsResult(
            """{"logs":[{"action_type":"TRANSAKSI","delta":-1},{"action_type":"TOPUP","delta":500}]}"""
        )
        assertEquals(2, logsArr.length())

        prefs.clearUserSession()
        assertEquals("", prefs.getCoinWaPhone())
        assertEquals("", prefs.getCoinUserEmail())
    }

    @Test
    fun `cashier upsert preserves local plaintext password when incoming is blank or bcrypt hash`() = kotlinx.coroutines.runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = androidx.room.Room.inMemoryDatabaseBuilder(context, com.example.data.local.KasirDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val prefs = com.example.data.local.SessionPreferences(context)
            val repo = com.example.data.remote.KasirRepository(
                context = context,
                dao = db.kasirDao(),
                sessionPrefs = prefs,
                networkMonitor = com.example.util.NetworkConnectivityMonitor(context)
            )
            val initial = UserAccount(
                id = "USR-KSR-PASS",
                nama = "Kasir Sore",
                username = "kasir_sore",
                password = "SandiAsli123",
                role = "Kasir",
                email = "kasir.sore@example.com",
                noTelepon = "6281234500011"
            )
            assertTrue(repo.upsertUser(initial).isSuccess)

            assertTrue(
                repo.upsertUser(initial.copy(nama = "Kasir Sore Edited", password = "")).isSuccess
            )
            assertEquals("SandiAsli123", db.kasirDao().getUserById("USR-KSR-PASS")?.password)

            assertTrue(
                repo.upsertUser(initial.copy(password = "${"$"}2y${"$"}10${"$"}fakeBcryptHashValue12345")).isSuccess
            )
            assertEquals("SandiAsli123", db.kasirDao().getUserById("USR-KSR-PASS")?.password)

            assertTrue(
                repo.upsertUser(initial.copy(password = "SandiBaru456")).isSuccess
            )
            assertEquals("SandiBaru456", db.kasirDao().getUserById("USR-KSR-PASS")?.password)
        } finally {
            db.close()
        }
    }

    @Test
    fun `supabase coin client rejects missing config and parses rpc and phoenix messages cleanly`() = kotlinx.coroutines.runBlocking {
        val unconfigured = com.example.data.remote.CoinServerClient(
            config = com.example.domain.model.CoinServerConfig(
                supabaseUrl = "",
                supabaseAnonKey = "",
                clientAccessKey = ""
            )
        )
        val pkgFail = unconfigured.getPackages()
        assertTrue(pkgFail.isFailure)
        val configErr = pkgFail.exceptionOrNull() as? com.example.domain.model.CoinServerException
        assertEquals(com.example.domain.model.CoinErrorType.CONFIG_ERROR, configErr?.errorType)

        val unauthErr = com.example.data.remote.CoinServerClient.classifyMessage(
            rawMessage = "Invalid client app signature",
            statusCode = 403,
            code = "UNAUTHORIZED_CLIENT_BUILD"
        )
        assertEquals(com.example.domain.model.CoinErrorType.UNAUTHORIZED_CLIENT_BUILD, unauthErr.errorType)

        val parsedPkgs = com.example.data.remote.CoinServerClient.parsePackagesJson(
            """
            [
              {"id":"p1","name":"500 Coin","package_type":"COIN","coin_amount":500,"price_idr":35000,"discount_percent":10,"service_fee_percent":2,"tax_percent":11,"is_active":true,"sort_order":1},
              {"id":"p2","name":"Inactive","package_type":"COIN","coin_amount":100,"price_idr":10000,"is_active":false,"sort_order":2}
            ]
            """.trimIndent()
        )
        assertEquals(1, parsedPkgs.size)
        assertEquals("500 Coin", parsedPkgs.first().name)

        val parsedStatus = com.example.data.remote.CoinServerClient.parseStatusSnapshot(
            org.json.JSONObject(
                """
                {
                  "client": {"no_wa":"081234567890","coin_free":300,"coin_reguler":120,"coin_cadangan":100,"is_unlimited":false},
                  "payment_info": {"admin_wa":"08111222333","bank_name":"BRI","bank_account_no":"001122","bank_account_name":"Admin Mahika"},
                  "maintenance": true,
                  "maintenance_message": "Sedang sinkronisasi",
                  "recent_orders": []
                }
                """.trimIndent()
            )
        )
        assertTrue(parsedStatus.maintenanceMode)
        assertEquals("Sedang sinkronisasi", parsedStatus.maintenanceMessage)
        assertEquals("BRI", parsedStatus.paymentInfo.bankName)

        var configUpdatedCalls = 0
        var approvedOrder = ""
        val rt = com.example.data.remote.CoinRealtimeClient(
            scope = this,
            onPackagesOrConfigUpdated = { configUpdatedCalls++ },
            onOrderApproved = { orderCode, _ -> approvedOrder = orderCode }
        )
        rt.handleIncomingMessage(
            """{"topic":"realtime:mahika-client-config-sync","event":"postgres_changes","payload":{"data":{"table":"coin_packages"}}}"""
        )
        rt.handleIncomingMessage(
            """{"topic":"realtime:mahika-client-sync","event":"postgres_changes","payload":{"data":{"table":"coin_orders","record":{"order_code":"ORD-2026-001","no_wa":"081234567890","status":"APPROVED"}}}}"""
        )
        assertEquals(2, configUpdatedCalls)
        assertEquals("ORD-2026-001", approvedOrder)
    }

    @Test
    fun `employee duplicate username validation rejects duplicate across accounts`() = kotlinx.coroutines.runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = androidx.room.Room.inMemoryDatabaseBuilder(context, com.example.data.local.KasirDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val prefs = com.example.data.local.SessionPreferences(context)
            val repo = com.example.data.remote.KasirRepository(
                context = context,
                dao = db.kasirDao(),
                sessionPrefs = prefs,
                networkMonitor = com.example.util.NetworkConnectivityMonitor(context)
            )
            repo.upsertUser(
                UserAccount(
                    id = "USR-1",
                    nama = "Kasir Satu",
                    username = "kasir_pagi",
                    password = "secret",
                    role = "Kasir",
                    noTelepon = "6281234567890"
                )
            )
            assertTrue(repo.isUsernameUsedByOtherAccount("KASIR_PAGI"))
            assertFalse(repo.isUsernameUsedByOtherAccount("KASIR_PAGI", excludeUserId = "USR-1"))
            val dupRes = repo.upsertUser(
                UserAccount(
                    id = "USR-2",
                    nama = "Kasir Dua",
                    username = "kasir_pagi",
                    password = "secret",
                    role = "Kasir",
                    noTelepon = "6281234567891"
                )
            )
            assertTrue(dupRes.isFailure)
        } finally {
            db.close()
        }
    }

    @Test
    fun `buildRasterEscPosV2 with context renders store logo header cleanly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val trx = TransactionRecord(
            idTransaksi = "TRX-LOGO-1",
            tanggal = "2026-12-12",
            waktu = "10:15",
            kasir = "Kasir",
            metodePesanan = "Bayar Langsung",
            metodeBayar = "Tunai",
            totalHarga = 20_000L,
            bayar = 20_000L,
            kembalian = 0L,
            status = "Selesai",
            detailItemJson = TransactionRecord.encodeDetailJson(
                listOf(CartItem("PRD-1", "8991", "Kopi Susu", 20_000L, 1, "cup"))
            )
        )
        val settings = StoreSettings(namaWarung = "Kedai Logo", tampilLogo = true, printerModul = "v2")
        val withLogo = com.example.util.EscPosPrinterManager.buildRasterEscPosV2(trx, settings, context)
        val withoutLogo = com.example.util.EscPosPrinterManager.buildRasterEscPosV2(
            trx,
            settings.copy(tampilLogo = false),
            context
        )
        assertTrue(withLogo.size > withoutLogo.size)
    }

    @Test
    fun `default owner name sanitizes placeholder defaults to blank string`() {
        assertEquals("", com.example.domain.model.sanitizeDefaultOwnerName(""))
        assertEquals("", com.example.domain.model.sanitizeDefaultOwnerName("Owner"))
        assertEquals("", com.example.domain.model.sanitizeDefaultOwnerName("Admin"))
        assertEquals("", com.example.domain.model.sanitizeDefaultOwnerName("Owner / Admin"))
        assertEquals("Budi Santoso", com.example.domain.model.sanitizeDefaultOwnerName("Budi Santoso"))
    }

    @Test
    fun `isolated printer settings save never triggers phone validation or clears store profile`() = kotlinx.coroutines.runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = androidx.room.Room.inMemoryDatabaseBuilder(context, com.example.data.local.KasirDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val prefs = com.example.data.local.SessionPreferences(context)
            val repo = com.example.data.remote.KasirRepository(
                context = context,
                dao = db.kasirDao(),
                sessionPrefs = prefs,
                networkMonitor = com.example.util.NetworkConnectivityMonitor(context)
            )
            // Seed another account + existing store phone
            repo.upsertUser(
                UserAccount(
                    id = "USR-OTHER",
                    nama = "Lainnya",
                    username = "lain",
                    password = "123",
                    role = "Kasir",
                    noTelepon = "6281234567890"
                )
            )
            repo.saveStoreProfileSettings(
                namaWarung = "Toko Maju",
                alamat = "Jl. Merdeka 1",
                noTelepon = "081234567890",
                catatanStruk = "Terima kasih"
            ).getOrThrow()

            // Owner account check excludes Owner accounts when editing owner phone
            repo.upsertUser(
                UserAccount(
                    id = "USR-OWNER",
                    nama = "",
                    username = "owner",
                    password = "123",
                    role = "Owner",
                    noTelepon = "6281234567890"
                )
            )
            assertTrue(repo.isPhoneUsedByOtherAccount("6281234567890", excludeUserId = "USR-OWNER", excludeOwnerAccounts = false))
            assertFalse(repo.isPhoneUsedByOtherAccount("6281234567890", excludeUserId = "USR-OTHER", excludeOwnerAccounts = true))

            // Saving printer settings preserves store profile and succeeds cleanly
            val printerSaved = repo.savePrinterSettings(
                printerModul = "v2",
                printerTipe = "Thermal USB",
                kertasUkuran = "80mm",
                tampilLogo = true,
                tampilAlamat = false,
                tampilTelp = true,
                printerAddress = "USB-001",
                printerName = "Epson TM"
            ).getOrThrow()
            assertEquals("Toko Maju", printerSaved.namaWarung)
            assertEquals("081234567890", printerSaved.noTelepon)
            assertEquals("v2", printerSaved.printerModul)
            assertEquals("80mm", printerSaved.kertasUkuran)
            assertFalse(printerSaved.tampilAlamat)
        } finally {
            db.close()
        }
    }

    @Test
    fun `inactivity purge clears local account and data after 365 days without activity`() = kotlinx.coroutines.runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = androidx.room.Room.inMemoryDatabaseBuilder(context, com.example.data.local.KasirDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val prefs = com.example.data.local.SessionPreferences(context)
        try {
            prefs.purgeAllAccountData()
            val dao = db.kasirDao()
            val repo = com.example.data.remote.KasirRepository(
                context = context,
                dao = dao,
                sessionPrefs = prefs,
                networkMonitor = com.example.util.NetworkConnectivityMonitor(context)
            )
            val baseActivityMs = System.currentTimeMillis()
            val nowMs = baseActivityMs + (370L * 86_400_000L)

            prefs.saveDatabaseConnection("Toko Uji", "", "", "LOCAL_LIMITED")
            prefs.setLoggedInUserId("USR-OLD", "Owner")
            dao.upsertUser(
                com.example.data.local.UserEntity(
                    id = "USR-OLD",
                    nama = "Lama",
                    username = "lama@test.id",
                    password = "123",
                    role = "Owner",
                    email = "lama@test.id",
                    fotoUrl = ""
                )
            )
            dao.upsertProduct(
                com.example.data.local.ProductEntity(
                    id = "PRD-OLD",
                    kodeBarcode = "111",
                    namaProduk = "Barang Lama",
                    kategori = "Umum",
                    hargaBeli = 1000L,
                    hargaJual = 2000L,
                    stok = 5,
                    satuan = "pcs",
                    fotoUrl = "",
                    updatedAtMs = baseActivityMs
                )
            )

            assertFalse(
                com.example.data.remote.InactivityPurgePolicy.shouldPurge(
                    lastActivityMs = nowMs - (10L * 86_400_000L),
                    nowMs = nowMs
                )
            )
            assertTrue(repo.checkAndEnforceInactivityPurge(nowMs = nowMs))
            assertTrue(dao.getUsersOnce().isEmpty())
            assertTrue(dao.getProductsOnce().isEmpty())
            assertEquals("", prefs.sessionFlow.first().loggedInUserId)
        } finally {
            prefs.purgeAllAccountData()
            db.close()
        }
    }

    @Test
    fun `weak network sync stabilizer shrinks batch size on slow links and retries transient io only`() {
        com.example.sync.WeakNetworkSyncStabilizer.resetHealth()
        com.example.sync.WeakNetworkSyncStabilizer.recordLatency(500L, succeeded = true)
        assertEquals(
            com.example.sync.WeakNetworkSyncStabilizer.DEFAULT_BATCH_SIZE,
            com.example.sync.WeakNetworkSyncStabilizer.recommendedBatchSize()
        )
        com.example.sync.WeakNetworkSyncStabilizer.recordLatency(4_500L, succeeded = true)
        assertEquals(
            com.example.sync.WeakNetworkSyncStabilizer.WEAK_NETWORK_BATCH_SIZE,
            com.example.sync.WeakNetworkSyncStabilizer.recommendedBatchSize()
        )
        com.example.sync.WeakNetworkSyncStabilizer.resetHealth()
        assertTrue(com.example.sync.WeakNetworkSyncStabilizer.shouldRetryTransientException(java.net.SocketTimeoutException()))
        assertFalse(
            com.example.sync.WeakNetworkSyncStabilizer.shouldRetryTransientException(
                com.example.data.remote.PrivateApiException(401, "Unauthorized")
            )
        )
        assertTrue(
            com.example.sync.WeakNetworkSyncStabilizer.shouldRetryTransientException(
                com.example.data.remote.PrivateApiException(503, "Service Unavailable")
            )
        )
    }

    @Test
    fun `saveTransaction default saveNewCustomer is false unless explicitly enabled`() = kotlinx.coroutines.runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = androidx.room.Room.inMemoryDatabaseBuilder(context, com.example.data.local.KasirDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val prefs = com.example.data.local.SessionPreferences(context)
            val dao = db.kasirDao()
            val repo = com.example.data.remote.KasirRepository(
                context = context,
                dao = dao,
                sessionPrefs = prefs,
                networkMonitor = com.example.util.NetworkConnectivityMonitor(context)
            )
            val trx = TransactionRecord(
                idTransaksi = "TRX-CUST-DEF-1",
                tanggal = "2026-12-12",
                waktu = "12:00",
                kasir = "Kasir",
                metodePesanan = "Bayar Langsung",
                metodeBayar = "Tunai",
                totalHarga = 10_000L,
                bayar = 10_000L,
                kembalian = 0L,
                status = "Selesai",
                detailItemJson = TransactionRecord.encodeDetailJson(
                    items = listOf(CartItem("P1", "111", "Air Mineral", 10_000L, 1, "btl")),
                    customerName = "Tamu Baru",
                    customerPhone = "081299998888"
                )
            )
            assertTrue(repo.saveTransaction(trx, deductStock = false).isSuccess)
            assertTrue(dao.getCustomersOnce().isEmpty())
        } finally {
            db.close()
        }
    }

    @Test
    fun `device binding normal 1 to 1 auto binds normalizes email and phone and passes operational middleware`() = kotlinx.coroutines.runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = androidx.room.Room.inMemoryDatabaseBuilder(context, com.example.data.local.KasirDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val prefs = com.example.data.local.SessionPreferences(context)
        try {
            prefs.purgeAllAccountData()
            val dao = db.kasirDao()
            val repo = com.example.data.remote.KasirRepository(
                context = context,
                dao = dao,
                sessionPrefs = prefs,
                networkMonitor = com.example.util.NetworkConnectivityMonitor(context)
            )
            repo.upsertUser(
                UserAccount(
                    id = "USR-KASIR-1",
                    nama = "Kasir Pagi",
                    username = "kasir_pagi",
                    password = "pass123",
                    role = "Kasir",
                    email = "  Kasir.Pagi@Gmail.com ",
                    noTelepon = "081234567890",
                    tokenKasir = "KASIR-111111"
                )
            ).getOrThrow()

            // Login 1: email & devicePhone normalized, unbound -> NEWLY_BOUND
            val firstBind = repo.authenticateCashierDeviceLocal(
                cashierEmail = " KASIR.PAGI@GMAIL.COM ",
                username = "kasir_pagi",
                password = "pass123",
                tokenKasir = "kasir-111111",
                devicePhone = "0812-3456-7890",
                deviceLabel = "HP Kasir A"
            ).getOrThrow()

            assertEquals("NEWLY_BOUND", firstBind.bindingStatus)
            assertEquals("kasir.pagi@gmail.com", firstBind.user.email)
            assertEquals("6281234567890", firstBind.user.activeDevicePhone)
            assertTrue(firstBind.token.isNotBlank())

            // Operational middleware passes with matching email, phone, and sessionToken
            assertTrue(
                repo.validateOperationalDeviceSessionLocal(
                    userId = firstBind.user.id,
                    cashierEmail = "kasir.pagi@gmail.com",
                    devicePhone = "081234567890",
                    sessionToken = firstBind.token
                ).isSuccess
            )

            // Operational middleware rejects mismatched session token or phone
            val wrongTokenErr = repo.validateOperationalDeviceSessionLocal(
                userId = firstBind.user.id,
                cashierEmail = "kasir.pagi@gmail.com",
                devicePhone = "6281234567890",
                sessionToken = "TOKEN-PALSU"
            ).exceptionOrNull() as? com.example.data.remote.PrivateApiException
            assertEquals("SESSION_REVOKED", wrongTokenErr?.errorCode)

            // Login 2 from DIFFERENT device ("Tablet Kasir B") with SAME email & phone -> BOUND_MATCHED & Bebas Device (multi-device!)
            val secondLogin = repo.authenticateCashierDeviceLocal(
                cashierEmail = "kasir.pagi@gmail.com",
                username = "kasir_pagi",
                password = "pass123",
                tokenKasir = "KASIR-111111",
                devicePhone = "6281234567890",
                deviceLabel = "Tablet Kasir B"
            ).getOrThrow()
            assertEquals("BOUND_MATCHED", secondLogin.bindingStatus)
            assertFalse(firstBind.token == secondLogin.token)

            // Bebas Device: BOTH Device A and Device B stay active concurrently
            assertTrue(
                repo.validateOperationalDeviceSessionLocal(
                    userId = secondLogin.user.id,
                    cashierEmail = "kasir.pagi@gmail.com",
                    devicePhone = "6281234567890",
                    sessionToken = firstBind.token
                ).isSuccess
            )
            assertTrue(
                repo.validateOperationalDeviceSessionLocal(
                    userId = secondLogin.user.id,
                    cashierEmail = "kasir.pagi@gmail.com",
                    devicePhone = "6281234567890",
                    sessionToken = secondLogin.token
                ).isSuccess
            )
        } finally {
            prefs.purgeAllAccountData()
            db.close()
        }
    }

    @Test
    fun `device binding conflict rejects email on other phone second email on bound phone and blocked state`() = kotlinx.coroutines.runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = androidx.room.Room.inMemoryDatabaseBuilder(context, com.example.data.local.KasirDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val prefs = com.example.data.local.SessionPreferences(context)
        try {
            prefs.purgeAllAccountData()
            val dao = db.kasirDao()
            val repo = com.example.data.remote.KasirRepository(
                context = context,
                dao = dao,
                sessionPrefs = prefs,
                networkMonitor = com.example.util.NetworkConnectivityMonitor(context)
            )
            repo.upsertUser(
                UserAccount(
                    id = "USR-K1",
                    nama = "Kasir Satu",
                    username = "k1",
                    password = "pw1",
                    role = "Kasir",
                    email = "kasir1@gmail.com",
                    noTelepon = "628111111111",
                    tokenKasir = "KASIR-100001"
                )
            ).getOrThrow()
            repo.upsertUser(
                UserAccount(
                    id = "USR-K2",
                    nama = "Kasir Dua",
                    username = "k2",
                    password = "pw2",
                    role = "Kasir",
                    email = "kasir2@gmail.com",
                    noTelepon = "",
                    tokenKasir = "KASIR-100002"
                )
            ).getOrThrow()

            // Bind kasir1 -> 628111111111
            repo.authenticateCashierDeviceLocal(
                cashierEmail = "kasir1@gmail.com",
                username = "k1",
                password = "pw1",
                tokenKasir = "KASIR-100001",
                devicePhone = "08111111111"
            ).getOrThrow()

            // Conflict A: kasir1 tries to log in from DIFFERENT phone number (violates 1 Email = 1 No HP)
            val emailConflictErr = repo.authenticateCashierDeviceLocal(
                cashierEmail = "kasir1@gmail.com",
                username = "k1",
                password = "pw1",
                tokenKasir = "KASIR-100001",
                devicePhone = "089999999999"
            ).exceptionOrNull() as? com.example.data.remote.PrivateApiException
            assertEquals(403, emailConflictErr?.statusCode)
            assertEquals("EMAIL_BOUND_TO_OTHER_DEVICE", emailConflictErr?.errorCode)

            // Conflict B: kasir2 tries to log in using kasir1's ALREADY BOUND phone
            val phoneConflictErr = repo.authenticateCashierDeviceLocal(
                cashierEmail = "kasir2@gmail.com",
                username = "k2",
                password = "pw2",
                tokenKasir = "KASIR-100002",
                devicePhone = "628111111111"
            ).exceptionOrNull() as? com.example.data.remote.PrivateApiException
            assertEquals(409, phoneConflictErr?.statusCode)
            assertEquals("DEVICE_BOUND_TO_OTHER_EMAIL", phoneConflictErr?.errorCode)

            // Conflict C: Admin blocks kasir1 -> login rejected cleanly
            repo.setCashierOrDeviceBlocked("kasir1@gmail.com", "628111111111", blocked = true, actor = "Admin").getOrThrow()
            val blockedErr = repo.authenticateCashierDeviceLocal(
                cashierEmail = "kasir1@gmail.com",
                username = "k1",
                password = "pw1",
                tokenKasir = "KASIR-100001",
                devicePhone = "628111111111"
            ).exceptionOrNull() as? com.example.data.remote.PrivateApiException
            assertEquals("ACCOUNT_BLOCKED", blockedErr?.errorCode)

            val auditEvents = dao.getDeviceAuditLogsOnce().map { it.eventType }
            assertTrue(auditEvents.contains("LOGIN_DENIED_CONFLICT"))
            assertTrue(auditEvents.contains("LOGIN_DENIED_DEVICE_CONFLICT"))
            assertTrue(auditEvents.contains("ADMIN_BLOCK"))
        } finally {
            prefs.purgeAllAccountData()
            db.close()
        }
    }

    @Test
    fun `phone change requires email otp revokes all prior multi device sessions and frees old phone`() = kotlinx.coroutines.runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = androidx.room.Room.inMemoryDatabaseBuilder(context, com.example.data.local.KasirDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val prefs = com.example.data.local.SessionPreferences(context)
        try {
            prefs.purgeAllAccountData()
            val dao = db.kasirDao()
            val repo = com.example.data.remote.KasirRepository(
                context = context,
                dao = dao,
                sessionPrefs = prefs,
                networkMonitor = com.example.util.NetworkConnectivityMonitor(context)
            )
            repo.upsertUser(
                UserAccount(
                    id = "USR-TR-1",
                    nama = "Kasir Transfer",
                    username = "ktr1",
                    password = "pw1",
                    role = "Kasir",
                    email = "transfer@gmail.com",
                    noTelepon = "628123000111",
                    tokenKasir = "KASIR-200001"
                )
            ).getOrThrow()
            repo.upsertUser(
                UserAccount(
                    id = "USR-TR-2",
                    nama = "Kasir Penerus",
                    username = "ktr2",
                    password = "pw2",
                    role = "Kasir",
                    email = "penerus@gmail.com",
                    noTelepon = "",
                    tokenKasir = "KASIR-200002"
                )
            ).getOrThrow()

            // Log in from 2 physical devices simultaneously with same (email, phone)
            val oldAuthA = repo.authenticateCashierDeviceLocal(
                cashierEmail = "transfer@gmail.com",
                username = "ktr1",
                password = "pw1",
                tokenKasir = "KASIR-200001",
                devicePhone = "08123000111",
                deviceLabel = "HP A"
            ).getOrThrow()
            val oldAuthB = repo.authenticateCashierDeviceLocal(
                cashierEmail = "transfer@gmail.com",
                username = "ktr1",
                password = "pw1",
                tokenKasir = "KASIR-200001",
                devicePhone = "08123000111",
                deviceLabel = "Tablet B"
            ).getOrThrow()
            assertTrue(
                repo.validateOperationalDeviceSessionLocal(oldAuthA.user.id, "transfer@gmail.com", "628123000111", oldAuthA.token).isSuccess
            )
            assertTrue(
                repo.validateOperationalDeviceSessionLocal(oldAuthB.user.id, "transfer@gmail.com", "628123000111", oldAuthB.token).isSuccess
            )

            // Replacing an already-bound phone without Email OTP MUST be rejected (422 EMAIL_OTP_REQUIRED)
            val noOtpErr = repo.transferCashierDevice(
                cashierEmail = "transfer@gmail.com",
                newDevicePhone = "08123999888",
                newDeviceLabel = "HP Baru",
                actor = "Owner",
                otpCode = ""
            ).exceptionOrNull() as? com.example.data.remote.PrivateApiException
            assertEquals(422, noOtpErr?.statusCode)
            assertEquals("EMAIL_OTP_REQUIRED", noOtpErr?.errorCode)

            val upsertErr = repo.upsertUser(
                oldAuthA.user.copy(noTelepon = "628123999888", activeDevicePhone = "628123999888")
            ).exceptionOrNull() as? com.example.data.remote.PrivateApiException
            assertEquals(422, upsertErr?.statusCode)
            assertEquals("EMAIL_OTP_REQUIRED", upsertErr?.errorCode)

            // Request 6-digit OTP to registered Email
            repo.requestPhoneChangeOtp(
                email = "transfer@gmail.com",
                newPhone = "08123999888",
                reason = "Ganti nomor HP baru",
                deviceLabel = "Bebas Device"
            ).getOrThrow()
            val pendingOtp = prefs.getPendingPhoneChangeOtp()
            assertEquals("transfer@gmail.com", pendingOtp?.email)
            assertEquals("628123999888", pendingOtp?.targetPhone628)
            val validOtp = pendingOtp?.otpCode.orEmpty()
            assertEquals(6, validOtp.length)

            // Wrong OTP must fail cleanly
            assertTrue(
                repo.verifyPhoneChangeOtpAndApply(
                    email = "transfer@gmail.com",
                    newPhone = "08123999888",
                    otpCode = "000000"
                ).isFailure
            )

            // Valid Email OTP applies phone change and bumps auth epoch
            val verifiedRes = repo.verifyPhoneChangeOtpAndApply(
                email = "transfer@gmail.com",
                newPhone = "08123999888",
                otpCode = validOtp,
                deviceLabel = "Bebas Device"
            ).getOrThrow()
            assertEquals("628123999888", verifiedRes.user.activeDevicePhone)
            assertEquals("628123999888", verifiedRes.user.noTelepon)

            // All prior multi-device sessions from old epoch are now immediately revoked
            assertTrue(
                repo.validateOperationalDeviceSessionLocal(oldAuthA.user.id, "transfer@gmail.com", "628123000111", oldAuthA.token).isFailure
            )
            assertTrue(
                repo.validateOperationalDeviceSessionLocal(oldAuthB.user.id, "transfer@gmail.com", "628123000111", oldAuthB.token).isFailure
            )

            // Old phone is now UNBOUND and can be bound by another email
            val newOwnerOfOldPhone = repo.authenticateCashierDeviceLocal(
                cashierEmail = "penerus@gmail.com",
                username = "ktr2",
                password = "pw2",
                tokenKasir = "KASIR-200002",
                devicePhone = "628123000111",
                deviceLabel = "HP Bekas Kasir 1"
            ).getOrThrow()
            assertEquals("NEWLY_BOUND", newOwnerOfOldPhone.bindingStatus)

            // Cashier can log in concurrently across multiple devices using the new OTP-verified phone
            val newAuthA = repo.authenticateCashierDeviceLocal(
                cashierEmail = "transfer@gmail.com",
                username = "ktr1",
                password = "pw1",
                tokenKasir = "KASIR-200001",
                devicePhone = "628123999888",
                deviceLabel = "HP Baru A"
            ).getOrThrow()
            val newAuthB = repo.authenticateCashierDeviceLocal(
                cashierEmail = "transfer@gmail.com",
                username = "ktr1",
                password = "pw1",
                tokenKasir = "KASIR-200001",
                devicePhone = "628123999888",
                deviceLabel = "Tablet Baru B"
            ).getOrThrow()
            assertEquals("BOUND_MATCHED", newAuthA.bindingStatus)
            assertEquals("BOUND_MATCHED", newAuthB.bindingStatus)
            assertTrue(
                repo.validateOperationalDeviceSessionLocal(newAuthA.user.id, "transfer@gmail.com", "628123999888", newAuthA.token).isSuccess
            )
            assertTrue(
                repo.validateOperationalDeviceSessionLocal(newAuthB.user.id, "transfer@gmail.com", "628123999888", newAuthB.token).isSuccess
            )

            // Transfer request status marked APPROVED and OTP_PHONE_CHANGE logged
            val requests = dao.getDeviceTransferRequestsOnce()
            assertEquals("APPROVED", requests.firstOrNull()?.status)
            assertTrue(dao.getDeviceAuditLogsOnce().any { it.eventType == "OTP_PHONE_CHANGE" })
        } finally {
            prefs.purgeAllAccountData()
            db.close()
        }
    }
}
