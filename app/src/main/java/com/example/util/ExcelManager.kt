package com.example.util

import android.content.Context
import android.net.Uri
import android.util.Xml
import com.example.domain.model.CashFlowRecord
import com.example.domain.model.FinancialSummary
import com.example.domain.model.Product
import com.example.domain.model.ShiftClosingRecord
import com.example.domain.model.StockMovement
import com.example.domain.model.StockOpnameRecord
import com.example.domain.model.TransactionRecord
import org.xmlpull.v1.XmlPullParser
import java.io.BufferedReader
import java.io.File
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Native Android OOXML (.xlsx) & CSV Reader/Writer with zero heavy JVM dependencies.
 */
object ExcelManager {

    fun createProductImportTemplateXlsx(context: Context): File =
        createReportTemplateXlsx(context, ReportExcelType.GUDANG)

    fun createReportTemplateXlsx(context: Context, type: ReportExcelType): File =
        writeSimpleXlsx(
            context = context,
            fileName = type.templateFileName,
            sheetName = type.sheetName,
            rows = ReportExcelCodec.buildTemplateRows(type)
        )

    fun exportReportRowsXlsx(
        context: Context,
        type: ReportExcelType,
        rows: List<List<String>>
    ): File = writeSimpleXlsx(
        context = context,
        fileName = "${type.exportPrefix}_${System.currentTimeMillis()}.xlsx",
        sheetName = type.sheetName,
        rows = rows
    )

    fun exportReportRowsCsv(
        context: Context,
        type: ReportExcelType,
        rows: List<List<String>>
    ): File {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val outFile = File(dir, "${type.exportPrefix}_${System.currentTimeMillis()}.csv")
        outFile.writeText(EkonomProReport.rowsToCsvString(rows), Charsets.UTF_8)
        return outFile
    }

    fun exportEkonomProXlsx(
        context: Context,
        type: ReportExcelType,
        document: EkonomProDocument
    ): File = exportReportRowsXlsx(context, type, document.toSheetRows())

    fun exportEkonomProCsv(
        context: Context,
        type: ReportExcelType,
        document: EkonomProDocument
    ): File = exportReportRowsCsv(context, type, document.toSheetRows())

    fun exportFinancialReportXlsx(
        context: Context,
        storeName: String,
        periodLabel: String,
        summary: FinancialSummary,
        transactions: List<TransactionRecord>,
        cashFlows: List<CashFlowRecord>
    ): File = exportReportRowsXlsx(
        context = context,
        type = ReportExcelType.LAPORAN_TOTAL,
        rows = ReportExcelCodec.buildFinancialTotalExportRows(
            transactions = transactions,
            cashFlows = cashFlows,
            storeName = storeName,
            periodLabel = periodLabel,
            summary = summary
        )
    )

    fun exportBarcodeCatalogXlsx(
        context: Context,
        products: List<Product>,
        codeType: String
    ): File {
        val rows = mutableListOf<List<String>>()
        rows.add(listOf("id_produk", "kode_barcode", "nama_produk", "kategori", "harga_jual", "stok", "satuan"))
        products.forEach { p ->
            rows.add(
                listOf(
                    p.id,
                    p.kodeBarcode.ifBlank { p.id },
                    p.namaProduk,
                    p.kategori,
                    p.hargaJual.toString(),
                    p.displayStock(includeUnit = false),
                    p.satuan
                )
            )
        }
        return writeSimpleXlsx(
            context = context,
            fileName = "Label_${codeType}_KasirKU_${System.currentTimeMillis()}.xlsx",
            sheetName = "Label_Produk",
            rows = rows
        )
    }

    fun exportWarehouseReportXlsx(
        context: Context,
        storeName: String,
        summary: com.example.domain.model.WarehouseSummary,
        products: List<Product>,
        movements: List<StockMovement>
    ): File = exportReportRowsXlsx(
        context = context,
        type = ReportExcelType.GUDANG,
        rows = ReportExcelCodec.buildWarehouseProductsExportRows(
            products = products,
            storeName = storeName,
            periodLabel = "Gudang (${summary.totalSku} SKU / ${summary.totalUnit} unit)"
        )
    )

    fun importProductsFromUri(context: Context, uri: Uri): Result<List<Product>> = runCatching {
        val rawRows = readTabularRowsFromUri(context, uri).getOrThrow()
        val parsed = ReportExcelCodec.parseProducts(rawRows)
        if (parsed.isEmpty()) throw IllegalStateException("Tidak ada baris produk valid yang ditemukan.")
        parsed
    }

    fun importTransactionsFromUri(context: Context, uri: Uri): Result<List<TransactionRecord>> = runCatching {
        val rawRows = readTabularRowsFromUri(context, uri).getOrThrow()
        val parsed = ReportExcelCodec.parseTransactions(rawRows)
        if (parsed.isEmpty()) throw IllegalStateException("Tidak ada baris transaksi valid yang ditemukan.")
        parsed
    }

    fun importMonthlyOmzetFromUri(context: Context, uri: Uri): Result<List<TransactionRecord>> = runCatching {
        val rawRows = readTabularRowsFromUri(context, uri).getOrThrow()
        val parsed = ReportExcelCodec.parseMonthlyOmzetAsTransactions(rawRows)
        if (parsed.isEmpty()) throw IllegalStateException("Tidak ada baris omzet bulanan valid (format bulan: yyyy-MM).")
        parsed
    }

    fun importSoldProductsFromUri(
        context: Context,
        uri: Uri,
        existingProducts: List<Product>
    ): Result<TransactionRecord> = runCatching {
        val rawRows = readTabularRowsFromUri(context, uri).getOrThrow()
        ReportExcelCodec.parseSoldProductsAsTransaction(rawRows, existingProducts)
            ?: throw IllegalStateException("Tidak ada baris produk terjual valid yang ditemukan.")
    }

    fun importStockMovementsFromUri(
        context: Context,
        uri: Uri,
        existingProducts: List<Product>
    ): Result<List<StockMovement>> = runCatching {
        val rawRows = readTabularRowsFromUri(context, uri).getOrThrow()
        val parsed = ReportExcelCodec.parseStockMovements(rawRows, existingProducts)
        if (parsed.isEmpty()) throw IllegalStateException("Tidak ada baris riwayat stok valid yang ditemukan.")
        parsed
    }

    fun importProductExpiryFromUri(
        context: Context,
        uri: Uri,
        existingProducts: List<Product>
    ): Result<List<Product>> = runCatching {
        val rawRows = readTabularRowsFromUri(context, uri).getOrThrow()
        val parsed = ReportExcelCodec.parseProductExpiryUpdates(rawRows, existingProducts)
        if (parsed.isEmpty()) throw IllegalStateException("Tidak ada baris masa berlaku produk valid yang ditemukan.")
        parsed
    }

    fun importCashFlowsFromUri(context: Context, uri: Uri): Result<List<CashFlowRecord>> = runCatching {
        val rawRows = readTabularRowsFromUri(context, uri).getOrThrow()
        val parsed = ReportExcelCodec.parseCashFlows(rawRows)
        if (parsed.isEmpty()) throw IllegalStateException("Tidak ada baris arus kas valid yang ditemukan.")
        parsed
    }

    fun importShiftClosingsFromUri(context: Context, uri: Uri): Result<List<ShiftClosingRecord>> = runCatching {
        val rawRows = readTabularRowsFromUri(context, uri).getOrThrow()
        val parsed = ReportExcelCodec.parseShiftClosings(rawRows)
        if (parsed.isEmpty()) throw IllegalStateException("Tidak ada baris tutup kasir valid yang ditemukan.")
        parsed
    }

    fun importFinancialTotalFromUri(context: Context, uri: Uri): Result<FinancialTotalImportBundle> = runCatching {
        val rawRows = readTabularRowsFromUri(context, uri).getOrThrow()
        val parsed = ReportExcelCodec.parseFinancialTotalBundle(rawRows)
        if (parsed.transactions.isEmpty() && parsed.cashFlows.isEmpty()) {
            throw IllegalStateException("Tidak ada baris Penjualan atau Arus Kas valid yang ditemukan.")
        }
        parsed
    }

    fun readTabularRowsFromUri(context: Context, uri: Uri): Result<List<List<String>>> = runCatching {
        val mime = context.contentResolver.getType(uri).orEmpty().lowercase()
        val fileName = uri.lastPathSegment.orEmpty().lowercase()
        val rawRows = if (mime.contains("csv") || mime.contains("text") || fileName.endsWith(".csv")) {
            readCsvRows(context, uri)
        } else {
            try {
                readXlsxRows(context, uri)
            } catch (xlsxErr: Exception) {
                // Fallback to CSV if user renamed a CSV file or picked generic document mime
                val fallback = runCatching { readCsvRows(context, uri) }.getOrDefault(emptyList())
                if (fallback.isNotEmpty()) fallback else throw xlsxErr
            }
        }
        if (rawRows.isEmpty()) throw IllegalStateException("File kosong atau format tidak terbaca.")
        rawRows
    }

    private fun readCsvRows(context: Context, uri: Uri): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).useLines { lines ->
                lines.forEachIndexed { idx, rawLine ->
                    val line = if (idx == 0) rawLine.removePrefix("\uFEFF") else rawLine
                    if (line.isNotBlank()) {
                        val delimiter = if (line.count { it == ';' } > line.count { it == ',' }) ';' else ','
                        rows.add(parseDelimitedCsvLine(line, delimiter))
                    }
                }
            }
        }
        return rows
    }

    private fun parseDelimitedCsvLine(line: String, delimiter: Char): List<String> {
        val cells = mutableListOf<String>()
        val sb = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                ch == '"' -> {
                    if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                        sb.append('"')
                        i++
                    } else {
                        inQuotes = !inQuotes
                    }
                }
                ch == delimiter && !inQuotes -> {
                    cells.add(sb.toString().trim())
                    sb.clear()
                }
                else -> sb.append(ch)
            }
            i++
        }
        cells.add(sb.toString().trim())
        return cells
    }

    private fun readXlsxRows(context: Context, uri: Uri): List<List<String>> {
        val sharedStrings = mutableListOf<String>()
        var sheetXmlBytes: ByteArray? = null

        context.contentResolver.openInputStream(uri)?.use { input ->
            ZipInputStream(input).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    when {
                        entry.name == "xl/sharedStrings.xml" -> {
                            val bytes = zip.readBytes()
                            sharedStrings.addAll(parseSharedStrings(bytes))
                        }
                        entry.name.startsWith("xl/worksheets/sheet") && sheetXmlBytes == null -> {
                            sheetXmlBytes = zip.readBytes()
                        }
                    }
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
            }
        }

        val sheetBytes = sheetXmlBytes
            ?: throw IllegalStateException("File .xlsx tidak valid (sheet tidak ditemukan).")
        return parseSheetXml(sheetBytes, sharedStrings)
    }

    private fun parseSharedStrings(xmlBytes: ByteArray): List<String> {
        val list = mutableListOf<String>()
        val parser = Xml.newPullParser()
        parser.setInput(xmlBytes.inputStream(), "UTF-8")
        var inSi = false
        val currentText = StringBuilder()
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    if (parser.name == "si") {
                        inSi = true
                        currentText.clear()
                    } else if (inSi && parser.name == "t") {
                        currentText.append(parser.nextText())
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name == "si") {
                        list.add(currentText.toString())
                        inSi = false
                    }
                }
            }
            event = parser.next()
        }
        return list
    }

    private fun parseSheetXml(xmlBytes: ByteArray, sharedStrings: List<String>): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val parser = Xml.newPullParser()
        parser.setInput(xmlBytes.inputStream(), "UTF-8")
        var currentRow = mutableListOf<String>()
        var cellType = ""
        var cellColIdx = -1
        var event = parser.eventType

        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    when (parser.name) {
                        "row" -> currentRow = mutableListOf()
                        "c" -> {
                            cellType = parser.getAttributeValue(null, "t").orEmpty()
                            val ref = parser.getAttributeValue(null, "r").orEmpty()
                            cellColIdx = colRefToIndex(ref)
                        }
                        "v" -> {
                            val rawVal = parser.nextText()
                            val resolved = if (cellType == "s") {
                                rawVal.toIntOrNull()?.let { sharedStrings.getOrNull(it) }.orEmpty()
                            } else rawVal
                            fillCellAt(currentRow, cellColIdx, resolved)
                        }
                        "t" -> {
                            if (cellType == "inlineStr") {
                                fillCellAt(currentRow, cellColIdx, parser.nextText())
                            }
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name == "row" && currentRow.any { it.isNotBlank() }) {
                        rows.add(currentRow)
                    }
                }
            }
            event = parser.next()
        }
        return rows
    }

    private fun fillCellAt(row: MutableList<String>, colIdx: Int, value: String) {
        val idx = if (colIdx >= 0) colIdx else row.size
        while (row.size <= idx) row.add("")
        row[idx] = value
    }

    private fun colRefToIndex(ref: String): Int {
        val letters = ref.takeWhile { it.isLetter() }.uppercase()
        if (letters.isEmpty()) return -1
        var idx = 0
        for (ch in letters) {
            idx = idx * 26 + (ch - 'A' + 1)
        }
        return idx - 1
    }

    private fun writeSimpleXlsx(
        context: Context,
        fileName: String,
        sheetName: String,
        rows: List<List<String>>
    ): File {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val outFile = File(dir, fileName)

        ZipOutputStream(FileOutputStream(outFile)).use { zip ->
            writeZipEntry(zip, "[Content_Types].xml", CONTENT_TYPES_XML)
            writeZipEntry(zip, "_rels/.rels", RELS_XML)
            writeZipEntry(zip, "xl/_rels/workbook.xml.rels", WORKBOOK_RELS_XML)
            writeZipEntry(zip, "xl/workbook.xml", buildWorkbookXml(escapeXml(sheetName)))
            writeZipEntry(zip, "xl/styles.xml", STYLES_XML)
            writeZipEntry(zip, "xl/worksheets/sheet1.xml", buildSheetXml(rows))
        }
        return outFile
    }

    private fun writeZipEntry(zip: ZipOutputStream, name: String, content: String) {
        zip.putNextEntry(ZipEntry(name))
        zip.write(content.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }

    private fun buildSheetXml(rows: List<List<String>>): String {
        val sb = StringBuilder()
        sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        sb.append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
        rows.forEachIndexed { rIdx, row ->
            val rowNum = rIdx + 1
            val isBoldRow = rIdx == 0 ||
                EkonomProReport.isHeaderRow(row) ||
                EkonomProReport.isBannerOrSummaryRow(row)
            val isSummaryFooter = row.firstOrNull()?.startsWith("TOTAL", ignoreCase = true) == true
            sb.append("""<row r="$rowNum">""")
            row.forEachIndexed { cIdx, value ->
                val cellRef = "${indexToColRef(cIdx)}$rowNum"
                val isNumericCol = cIdx >= 5 && row.size >= 10
                val styleAttr = when {
                    isSummaryFooter && isNumericCol -> """ s="3""""
                    isBoldRow -> """ s="1""""
                    isNumericCol -> """ s="2""""
                    else -> ""
                }
                sb.append("""<c r="$cellRef" t="inlineStr"$styleAttr><is><t>${escapeXml(value)}</t></is></c>""")
            }
            sb.append("</row>")
        }
        sb.append("</sheetData></worksheet>")
        return sb.toString()
    }

    private fun indexToColRef(index: Int): String {
        var n = index
        val sb = StringBuilder()
        while (n >= 0) {
            sb.append(('A' + (n % 26)))
            n = (n / 26) - 1
        }
        return sb.reverse().toString()
    }

    private fun escapeXml(raw: String): String {
        return raw
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")
    }

    private fun buildWorkbookXml(sheetName: String): String = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"
                  xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
            <sheets>
                <sheet name="$sheetName" sheetId="1" r:id="rId1"/>
            </sheets>
        </workbook>
    """.trimIndent()

    private val CONTENT_TYPES_XML = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
            <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
            <Default Extension="xml" ContentType="application/xml"/>
            <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
            <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
            <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
        </Types>
    """.trimIndent()

    private val RELS_XML = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
            <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
        </Relationships>
    """.trimIndent()

    private val WORKBOOK_RELS_XML = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
            <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
            <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
        </Relationships>
    """.trimIndent()

    private val STYLES_XML = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
            <fonts count="2">
                <font><sz val="11"/><name val="Calibri"/></font>
                <font><b/><sz val="11"/><name val="Calibri"/></font>
            </fonts>
            <fills count="2">
                <fill><patternFill patternType="none"/></fill>
                <fill><patternFill patternType="gray125"/></fill>
            </fills>
            <borders count="1"><border/></borders>
            <cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
            <cellXfs count="4">
                <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
                <xf numFmtId="0" fontId="1" fillId="0" borderId="0" xfId="0" applyFont="1"/>
                <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0" applyAlignment="1"><alignment horizontal="right"/></xf>
                <xf numFmtId="0" fontId="1" fillId="0" borderId="0" xfId="0" applyFont="1" applyAlignment="1"><alignment horizontal="right"/></xf>
            </cellXfs>
        </styleSheet>
    """.trimIndent()
}
