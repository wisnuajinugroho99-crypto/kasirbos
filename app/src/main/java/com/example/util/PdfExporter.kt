package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.FileProvider
import com.example.domain.model.CashFlowRecord
import com.example.domain.model.FinancialSummary
import com.example.domain.model.Product
import com.example.domain.model.StockMovement
import com.example.domain.model.TransactionRecord
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

object PdfExporter {

    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val LANDSCAPE_WIDTH = 842
    private const val LANDSCAPE_HEIGHT = 595
    private const val MARGIN = 36f
    private const val LANDSCAPE_MARGIN = 28f

    data class AccRow(
        val label: String,
        val amount: Long?,
        val isGroupHeader: Boolean = false,
        val isTotal: Boolean = false
    )

    data class SoldItemPdfRow(
        val trxLabel: String,
        val kasir: String,
        val itemName: String,
        val qtyLabel: String,
        val qty: Int,
        val subtotal: Long
    )

    data class LabelSlot(
        val pageIndex: Int,
        val row: Int,
        val col: Int,
        val left: Float,
        val top: Float,
        val right: Float,
        val bottom: Float
    ) {
        val centerX: Float get() = (left + right) / 2f
        val width: Float get() = right - left
        val height: Float get() = bottom - top
    }

    fun buildAccountingRows(summary: FinancialSummary): List<AccRow> {
        val totalPendapatan = summary.pemasukanPenjualan + summary.kasMasukLain
        val totalPengeluaran = summary.kasKeluar
        return listOf(
            AccRow("A. PENDAPATAN", null, isGroupHeader = true),
            AccRow("   Pendapatan Penjualan (${summary.totalTransaksiSelesai} transaksi selesai)", summary.pemasukanPenjualan),
            AccRow("   Pendapatan / Kas Masuk Lain-lain", summary.kasMasukLain),
            AccRow("   Total Pendapatan", totalPendapatan, isTotal = true),
            AccRow("B. PENGELUARAN", null, isGroupHeader = true),
            AccRow("   Pengeluaran / Kas Keluar Operasional", -totalPengeluaran),
            AccRow("   Total Pengeluaran", -totalPengeluaran, isTotal = true),
            AccRow("C. LABA BERSIH / SALDO BERSIH PERIODE", summary.labaBersih, isTotal = true),
            AccRow("D. POSISI KAS AKHIR", null, isGroupHeader = true),
            AccRow("   Saldo Kas Tunai", summary.saldoTunai),
            AccRow("   Saldo Kas Non-Tunai (QRIS / Transfer)", summary.saldoNonTunai),
            AccRow("   TOTAL SALDO KAS", summary.totalSaldo, isTotal = true)
        )
    }

    fun buildSoldItemRows(transactions: List<TransactionRecord>): List<SoldItemPdfRow> {
        val soldRows = mutableListOf<SoldItemPdfRow>()
        transactions.forEach { t ->
            val items = t.parseItems()
            if (items.isEmpty()) {
                soldRows.add(
                    SoldItemPdfRow(
                        trxLabel = "${t.tanggal} ${t.idTransaksi.takeLast(6)}",
                        kasir = t.kasir,
                        itemName = t.metodePesanan.ifBlank { "Transaksi" },
                        qtyLabel = "1",
                        qty = 1,
                        subtotal = t.totalHarga
                    )
                )
            } else {
                items.forEachIndexed { i, item ->
                    soldRows.add(
                        SoldItemPdfRow(
                            trxLabel = if (i == 0) "${t.tanggal} ${t.idTransaksi.takeLast(6)}" else "  \"",
                            kasir = if (i == 0) t.kasir else "",
                            itemName = item.namaProduk,
                            qtyLabel = "${item.qty} ${item.satuan}",
                            qty = item.qty,
                            subtotal = item.subtotal
                        )
                    )
                }
            }
        }
        return soldRows
    }

    fun computeLabelIsi10Slots(itemCount: Int): List<LabelSlot> {
        if (itemCount <= 0) return emptyList()
        val cols = 2
        val rowsPerPage = 5
        val perPage = cols * rowsPerPage
        val pageMarginX = 28f
        val pageMarginY = 28f
        val gapX = 14f
        val gapY = 10f
        val cellW = (PAGE_WIDTH - pageMarginX * 2f - gapX * (cols - 1)) / cols
        val cellH = (PAGE_HEIGHT - pageMarginY * 2f - gapY * (rowsPerPage - 1)) / rowsPerPage

        return (0 until itemCount).map { globalIdx ->
            val pageIndex = globalIdx / perPage
            val idxInPage = globalIdx % perPage
            val col = idxInPage % cols
            val row = idxInPage / cols
            val left = pageMarginX + col * (cellW + gapX)
            val top = pageMarginY + row * (cellH + gapY)
            LabelSlot(
                pageIndex = pageIndex,
                row = row,
                col = col,
                left = left,
                top = top,
                right = left + cellW,
                bottom = top + cellH
            )
        }
    }

    /**
     * Generates a standardized Landscape A4 PDF using the canonical 10-column Ekonom Pro table,
     * executive KPI header strip, right-aligned Rupiah formatting, and bottom Total summary row.
     */
    fun exportEkonomProPdf(
        context: Context,
        document: EkonomProDocument,
        filePrefix: String = "Laporan_EkonomPro",
        accountingSummary: FinancialSummary? = null
    ): File {
        val doc = PdfDocument()
        try {
            var pageNum = 1
            var pageInfo = PdfDocument.PageInfo.Builder(LANDSCAPE_WIDTH, LANDSCAPE_HEIGHT, pageNum).create()
            var page = doc.startPage(pageInfo)
            var canvas = page.canvas
            var y = LANDSCAPE_MARGIN
            val contentRight = LANDSCAPE_WIDTH - LANDSCAPE_MARGIN
            val contentW = contentRight - LANDSCAPE_MARGIN

            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#0F172A")
                textSize = 15f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#1E3A8A")
                textSize = 10f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#475569")
                textSize = 8.5f
            }
            val kpiLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#475569")
                textSize = 7.5f
            }
            val kpiValuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#0F172A")
                textSize = 10.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val thLeft = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#0F172A")
                textSize = 7.4f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val thRight = Paint(thLeft).apply { textAlign = Paint.Align.RIGHT }
            val cellLeft = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#1E293B")
                textSize = 7.4f
            }
            val cellLeftBold = Paint(cellLeft).apply {
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                color = Color.parseColor("#0F172A")
            }
            val cellRight = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#0F172A")
                textSize = 7.4f
                textAlign = Paint.Align.RIGHT
            }
            val cellRightBold = Paint(cellRight).apply {
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }

            val kpiBoxBg = Paint().apply { color = Color.parseColor("#F1F5F9") }
            val kpiBoxStroke = Paint().apply {
                color = Color.parseColor("#CBD5E1")
                style = Paint.Style.STROKE
                strokeWidth = 0.8f
            }
            val headerBg = Paint().apply { color = Color.parseColor("#E2E8F0") }
            val zebraBg = Paint().apply { color = Color.parseColor("#F8FAFC") }
            val totalBg = Paint().apply { color = Color.parseColor("#DBEAFE") }
            val ruleThick = Paint().apply { color = Color.parseColor("#1E293B"); strokeWidth = 1.2f }
            val ruleThin = Paint().apply { color = Color.parseColor("#CBD5E1"); strokeWidth = 0.55f }

            fun drawFooter() {
                canvas.drawText(
                    "${document.namaUsaha} • ${document.judulLaporan} • Halaman $pageNum • ${document.periodeCetak}",
                    LANDSCAPE_MARGIN,
                    LANDSCAPE_HEIGHT - 14f,
                    subPaint
                )
            }

            fun newPage(onAfterBreak: (() -> Unit)? = null) {
                drawFooter()
                doc.finishPage(page)
                pageNum++
                pageInfo = PdfDocument.PageInfo.Builder(LANDSCAPE_WIDTH, LANDSCAPE_HEIGHT, pageNum).create()
                page = doc.startPage(pageInfo)
                canvas = page.canvas
                y = LANDSCAPE_MARGIN
                onAfterBreak?.invoke()
            }

            fun ensureSpace(needed: Float, onAfterBreak: (() -> Unit)? = null) {
                if (y + needed > LANDSCAPE_HEIGHT - LANDSCAPE_MARGIN - 16f) {
                    newPage(onAfterBreak)
                }
            }

            // 1. Report Banner Header
            canvas.drawText(document.namaUsaha.uppercase(), LANDSCAPE_MARGIN, y + 13f, titlePaint)
            y += 18f
            canvas.drawText(document.judulLaporan.uppercase(), LANDSCAPE_MARGIN, y + 9f, sectionPaint)
            y += 13f
            canvas.drawText("Periode / Tanggal Cetak: ${document.periodeCetak}  |  Standar Tabel Ekonom Pro (IDR)", LANDSCAPE_MARGIN, y + 8f, subPaint)
            y += 13f
            canvas.drawLine(LANDSCAPE_MARGIN, y, contentRight, y, ruleThick)
            canvas.drawLine(LANDSCAPE_MARGIN, y + 2.2f, contentRight, y + 2.2f, ruleThin)
            y += 10f

            // 2. KPI Strip (4 mandatory Ekonom Pro KPIs)
            val kpiGap = 8f
            val kpiBoxW = (contentW - kpiGap * 3f) / 4f
            val kpiBoxH = 34f
            val kpiItems = listOf(
                "Total Omzet / Pendapatan" to EkonomProReport.formatRp(document.kpi.totalOmzet),
                "Total Beban / Modal" to EkonomProReport.formatRp(document.kpi.totalBebanModal),
                "Laba / Rugi Bersih" to EkonomProReport.formatRp(document.kpi.labaRugiBersih),
                "Jumlah Transaksi" to "${Formatters.number(document.kpi.jumlahTransaksi.toLong())} Trx"
            )
            kpiItems.forEachIndexed { idx, (kLabel, kVal) ->
                val x0 = LANDSCAPE_MARGIN + idx * (kpiBoxW + kpiGap)
                canvas.drawRoundRect(x0, y, x0 + kpiBoxW, y + kpiBoxH, 4f, 4f, kpiBoxBg)
                canvas.drawRoundRect(x0, y, x0 + kpiBoxW, y + kpiBoxH, 4f, 4f, kpiBoxStroke)
                canvas.drawText(kLabel, x0 + 8f, y + 12f, kpiLabelPaint)
                canvas.drawText(kVal, x0 + 8f, y + 26f, kpiValuePaint)
            }
            y += kpiBoxH + 12f

            // Optional Accounting Summary Table when requested
            if (accountingSummary != null) {
                canvas.drawText("I. IKHTISAR AKUNTANSI PENDAPATAN, PENGELUARAN & POSISI KAS", LANDSCAPE_MARGIN, y + 9f, sectionPaint)
                y += 14f
                val t1H = 16f
                canvas.drawRect(LANDSCAPE_MARGIN, y, contentRight, y + t1H, headerBg)
                canvas.drawLine(LANDSCAPE_MARGIN, y, contentRight, y, ruleThick)
                canvas.drawText("Akun / Uraian", LANDSCAPE_MARGIN + 6f, y + 11f, thLeft)
                canvas.drawText("Nominal (Rp)", contentRight - 6f, y + 11f, thRight)
                y += t1H

                buildAccountingRows(accountingSummary).forEachIndexed { idx, acc ->
                    val rH = if (acc.isTotal) 16f else 14f
                    ensureSpace(rH + 4f)
                    when {
                        acc.isTotal -> canvas.drawRect(LANDSCAPE_MARGIN, y, contentRight, y + rH, totalBg)
                        acc.isGroupHeader || idx % 2 == 1 -> canvas.drawRect(LANDSCAPE_MARGIN, y, contentRight, y + rH, zebraBg)
                    }
                    canvas.drawText(acc.label, LANDSCAPE_MARGIN + 6f, y + 10.5f, if (acc.isGroupHeader || acc.isTotal) cellLeftBold else cellLeft)
                    if (acc.amount != null) {
                        canvas.drawText(
                            EkonomProReport.formatRp(acc.amount),
                            contentRight - 6f,
                            y + 10.5f,
                            if (acc.isTotal) cellRightBold else cellRight
                        )
                    }
                    canvas.drawLine(LANDSCAPE_MARGIN, y + rH, contentRight, y + rH, if (acc.isTotal) ruleThick else ruleThin)
                    y += rH
                }
                y += 14f
            }

            // 3. Canonical 10-column Ekonom Pro Table (Total = 786pt)
            // Column layout:
            // [24, 78, 74, 152, 76, 54, 80, 82, 82, 84] = 786pt
            val colWidths = floatArrayOf(24f, 78f, 74f, 152f, 76f, 54f, 80f, 82f, 82f, 84f)
            val colStarts = FloatArray(10)
            val colEnds = FloatArray(10)
            var curX = LANDSCAPE_MARGIN
            for (i in 0 until 10) {
                colStarts[i] = curX
                curX += colWidths[i]
                colEnds[i] = curX
            }
            val shortHeaders = arrayOf(
                "No.",
                "Tanggal/Waktu",
                "Kode/ID Ref",
                "Keterangan/Item",
                "Kategori/Metode",
                "Qty/Vol",
                "Harga Satuan",
                "Subtotal/Bruto",
                "Potongan/Beban",
                "Total Bersih"
            )

            val drawTableHeader: () -> Unit = {
                val sectionTitle = if (accountingSummary != null) {
                    "II. TABEL RINCIAN TRANSAKSI & ARUS KAS (EKONOM PRO — ${document.rows.size} BARIS)"
                } else {
                    "TABEL RINCIAN EKONOM PRO (${document.rows.size} BARIS)"
                }
                canvas.drawText(sectionTitle, LANDSCAPE_MARGIN, y + 9f, sectionPaint)
                y += 14f
                val hH = 20f
                canvas.drawRect(LANDSCAPE_MARGIN, y, contentRight, y + hH, headerBg)
                canvas.drawLine(LANDSCAPE_MARGIN, y, contentRight, y, ruleThick)
                canvas.drawLine(LANDSCAPE_MARGIN, y + hH, contentRight, y + hH, ruleThick)
                for (i in 0 until 10) {
                    if (i >= 5) {
                        canvas.drawText(shortHeaders[i], colEnds[i] - 4f, y + 13f, thRight)
                    } else {
                        canvas.drawText(shortHeaders[i], colStarts[i] + 4f, y + 13f, thLeft)
                    }
                }
                y += hH
            }

            ensureSpace(44f)
            drawTableHeader()

            if (document.rows.isEmpty()) {
                canvas.drawText("Tidak ada data pada periode yang dipilih.", LANDSCAPE_MARGIN + 6f, y + 13f, subPaint)
                y += 18f
            } else {
                document.rows.forEachIndexed { idx, r ->
                    val rowH = 15.5f
                    ensureSpace(rowH + 20f, onAfterBreak = drawTableHeader)
                    if (idx % 2 == 1) {
                        canvas.drawRect(LANDSCAPE_MARGIN, y, contentRight, y + rowH, zebraBg)
                    }
                    canvas.drawText(r.no.toString(), colStarts[0] + 4f, y + 11f, cellLeft)
                    canvas.drawText(r.tanggalWaktu.take(16), colStarts[1] + 4f, y + 11f, cellLeft)
                    canvas.drawText(r.kodeReferensi.take(14), colStarts[2] + 4f, y + 11f, cellLeft)
                    canvas.drawText(r.keteranganItem.take(30), colStarts[3] + 4f, y + 11f, cellLeft)
                    canvas.drawText(r.kategoriMetode.take(15), colStarts[4] + 4f, y + 11f, cellLeft)
                    canvas.drawText(r.kuantitasDisplay.take(10), colEnds[5] - 4f, y + 11f, cellRight)
                    canvas.drawText(EkonomProReport.formatRp(r.hargaSatuan), colEnds[6] - 4f, y + 11f, cellRight)
                    canvas.drawText(EkonomProReport.formatRp(r.subtotalBruto), colEnds[7] - 4f, y + 11f, cellRight)
                    canvas.drawText(EkonomProReport.formatRp(r.potonganBebanPajak), colEnds[8] - 4f, y + 11f, cellRight)
                    canvas.drawText(EkonomProReport.formatRp(r.totalBersihSaldo), colEnds[9] - 4f, y + 11f, cellRightBold)
                    canvas.drawLine(LANDSCAPE_MARGIN, y + rowH, contentRight, y + rowH, ruleThin)
                    y += rowH
                }
            }

            // Bottom TOTAL / RINGKASAN AKHIR row
            ensureSpace(24f, onAfterBreak = drawTableHeader)
            val totH = 19f
            canvas.drawRect(LANDSCAPE_MARGIN, y, contentRight, y + totH, totalBg)
            canvas.drawLine(LANDSCAPE_MARGIN, y, contentRight, y, ruleThick)
            canvas.drawLine(LANDSCAPE_MARGIN, y + totH, contentRight, y + totH, ruleThick)
            canvas.drawText("TOTAL / RINGKASAN AKHIR (${document.rows.size} baris)", colStarts[0] + 4f, y + 13f, cellLeftBold)
            canvas.drawText(Formatters.number(document.totalKuantitas), colEnds[5] - 4f, y + 13f, cellRightBold)
            canvas.drawText("-", colEnds[6] - 4f, y + 13f, cellRightBold)
            canvas.drawText(EkonomProReport.formatRp(document.totalSubtotalBruto), colEnds[7] - 4f, y + 13f, cellRightBold)
            canvas.drawText(EkonomProReport.formatRp(document.totalPotonganBebanPajak), colEnds[8] - 4f, y + 13f, cellRightBold)
            canvas.drawText(EkonomProReport.formatRp(document.totalBersihSaldo), colEnds[9] - 4f, y + 13f, cellRightBold)
            y += totH

            drawFooter()
            doc.finishPage(page)

            val dir = File(context.cacheDir, "exports").apply { mkdirs() }
            val file = File(dir, "${filePrefix}_${System.currentTimeMillis()}.pdf")
            FileOutputStream(file).use { out -> doc.writeTo(out) }
            return file
        } finally {
            doc.close()
        }
    }

    fun exportFinancialReportPdf(
        context: Context,
        storeName: String,
        periodLabel: String,
        summary: FinancialSummary,
        transactions: List<TransactionRecord>,
        cashFlows: List<CashFlowRecord>
    ): File {
        val docModel = ReportExcelCodec.buildFinancialTotalDocument(
            transactions = transactions,
            cashFlows = cashFlows,
            storeName = storeName,
            periodLabel = periodLabel,
            summary = summary
        )
        return exportEkonomProPdf(
            context = context,
            document = docModel,
            filePrefix = "Laporan_Keuangan_EkonomPro_KasirKU",
            accountingSummary = summary
        )
    }

    fun exportWarehouseReportPdf(
        context: Context,
        storeName: String,
        summary: com.example.domain.model.WarehouseSummary,
        products: List<Product>,
        movements: List<StockMovement>
    ): File {
        val docModel = ReportExcelCodec.buildWarehouseProductsDocument(
            products = products,
            storeName = storeName,
            periodLabel = "Gudang (${summary.totalSku} SKU / ${summary.totalUnit} unit • ${movements.size} mutasi)"
        )
        return exportEkonomProPdf(
            context = context,
            document = docModel,
            filePrefix = "Laporan_Gudang_EkonomPro_KasirKU"
        )
    }

    fun printEkonomProReport(
        context: Context,
        document: EkonomProDocument,
        accountingSummary: FinancialSummary? = null
    ): Result<Unit> = runCatching {
        val pdfFile = exportEkonomProPdf(
            context = context,
            document = document,
            filePrefix = "Cetak_EkonomPro",
            accountingSummary = accountingSummary
        )
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
            ?: throw IllegalStateException("Layanan cetak sistem tidak tersedia di perangkat ini.")
        val jobName = "KasirKU_EkonomPro_${System.currentTimeMillis()}"
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes?,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder(pdfFile.name)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
                    .build()
                callback.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback.onWriteCancelled()
                    return
                }
                try {
                    FileInputStream(pdfFile).use { input ->
                        FileOutputStream(destination.fileDescriptor).use { output ->
                            input.copyTo(output)
                        }
                    }
                    callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback.onWriteFailed(e.message)
                }
            }
        }
        val attrs = PrintAttributes.Builder()
            .setMediaSize(PrintAttributes.MediaSize.ISO_A4.asLandscape())
            .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
            .build()
        printManager.print(jobName, adapter, attrs)
    }

    /**
     * Export Label Harga/Barcode/QR presisi untuk kertas stiker Label Isi 10 (2 kolom x 5 baris = 10 label/halaman).
     */
    fun exportBarcodeLabelsPdf(
        context: Context,
        products: List<Product>,
        isQrCode: Boolean
    ): File {
        val doc = PdfDocument()
        try {
            val perPage = 10
            val allSlots = computeLabelIsi10Slots(products.size)

            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#CBD5E1")
                style = Paint.Style.STROKE
                strokeWidth = 0.9f
            }
            val nameTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#0F172A")
                textSize = 10.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val pricePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#1D4ED8")
                textSize = 11.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            val codePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#475569")
                textSize = 8.5f
                textAlign = Paint.Align.CENTER
            }

            val chunks = products.chunked(perPage).ifEmpty { listOf(emptyList()) }
            chunks.forEachIndexed { pageIndex, pageItems ->
                val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageIndex + 1).create()
                val page = doc.startPage(pageInfo)
                val canvas = page.canvas

                pageItems.forEachIndexed { idx, product ->
                    val slot = allSlots[pageIndex * perPage + idx]
                    val left = slot.left
                    val top = slot.top
                    val right = slot.right
                    val bottom = slot.bottom
                    val cellW = slot.width
                    val cx = slot.centerX

                    canvas.drawRoundRect(left, top, right, bottom, 8f, 8f, borderPaint)

                    val innerWidth = (cellW - 20f).toInt().coerceAtLeast(60)
                    val staticName = StaticLayout.Builder.obtain(
                        product.namaProduk,
                        0,
                        product.namaProduk.length,
                        nameTextPaint,
                        innerWidth
                    )
                        .setAlignment(Layout.Alignment.ALIGN_CENTER)
                        .setMaxLines(2)
                        .setEllipsize(TextUtils.TruncateAt.END)
                        .setIncludePad(false)
                        .build()

                    canvas.save()
                    val nameTop = top + 10f
                    canvas.translate(left + 10f, nameTop)
                    staticName.draw(canvas)
                    canvas.restore()

                    val code = product.kodeBarcode.ifBlank { product.id }
                    val bmp = if (isQrCode) {
                        BarcodeGenerator.generateQrBitmap(code, 220)
                    } else {
                        BarcodeGenerator.generateCode128Bitmap(code, 340, 96)
                    }

                    val codeSectionTop = nameTop + staticName.height + 6f
                    if (bmp != null) {
                        val dst = if (isQrCode) {
                            val qrSize = 68
                            val qrTop = codeSectionTop.toInt()
                            Rect(
                                (cx - qrSize / 2).toInt(),
                                qrTop,
                                (cx + qrSize / 2).toInt(),
                                qrTop + qrSize
                            )
                        } else {
                            val barW = (cellW - 36f).toInt().coerceAtMost(210)
                            val barH = 44
                            val barTop = (codeSectionTop + 10f).toInt()
                            Rect(
                                (cx - barW / 2).toInt(),
                                barTop,
                                (cx + barW / 2).toInt(),
                                barTop + barH
                            )
                        }
                        canvas.drawBitmap(bmp, null, dst, null)
                    }

                    canvas.drawText(code.take(24), cx, bottom - 23f, codePaint)
                    canvas.drawText(Formatters.rupiah(product.hargaJual), cx, bottom - 9f, pricePaint)
                }
                doc.finishPage(page)
            }

            val dir = File(context.cacheDir, "exports").apply { mkdirs() }
            val tag = if (isQrCode) "QR" else "Barcode"
            val file = File(dir, "Label_${tag}_Isi10_KasirKU_${System.currentTimeMillis()}.pdf")
            FileOutputStream(file).use { out -> doc.writeTo(out) }
            return file
        } finally {
            doc.close()
        }
    }

    fun shareOrOpenFile(context: Context, file: File, mimeType: String, title: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, title).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(chooser)
    }

    fun printBarcodeLabelsA4(
        context: Context,
        products: List<Product>,
        isQrCode: Boolean
    ): Result<Unit> = runCatching {
        val pdfFile = exportBarcodeLabelsPdf(context, products, isQrCode)
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
            ?: throw IllegalStateException("Layanan cetak sistem tidak tersedia di perangkat ini.")
        val jobName = "KasirKU_Label_${if (isQrCode) "QR" else "Barcode"}_A4"
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes?,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback.onLayoutCancelled()
                    return
                }
                val pageCount = ((products.size.coerceAtLeast(1) + 9) / 10)
                val info = PrintDocumentInfo.Builder(pdfFile.name)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(pageCount)
                    .build()
                callback.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback.onWriteCancelled()
                    return
                }
                try {
                    FileInputStream(pdfFile).use { input ->
                        FileOutputStream(destination.fileDescriptor).use { output ->
                            input.copyTo(output)
                        }
                    }
                    callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback.onWriteFailed(e.message)
                }
            }
        }
        val attrs = PrintAttributes.Builder()
            .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
            .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
            .build()
        printManager.print(jobName, adapter, attrs)
    }
}
