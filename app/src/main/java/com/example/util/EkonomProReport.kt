package com.example.util

/**
 * Standardized "Ekonom Pro" accounting report model for all exports (XLSX, CSV, PDF, Print)
 * and UI tabular previews.
 *
 * Structure:
 * 1. Report Header Banner: Judul Laporan, Nama Usaha/Aplikasi, Periode/Tanggal Cetak
 * 2. Ringkasan KPI Utama: Total Omzet/Pendapatan, Total Beban/Modal, Laba/Rugi Bersih, Jumlah Transaksi
 * 3. Canonical 10-column Table:
 *    Nomor Urut | Tanggal/Waktu | Kode/ID Referensi | Keterangan/Item | Kategori/Metode |
 *    Kuantitas/Volume | Harga Satuan/Nominal Dasar | Subtotal/Bruto | Potongan/Beban/Pajak | Total Bersih/Saldo
 * 4. Bottom Row: TOTAL / RINGKASAN AKHIR
 */
data class EkonomProKpi(
    val totalOmzet: Long,
    val totalBebanModal: Long,
    val labaRugiBersih: Long,
    val jumlahTransaksi: Int
)

data class EkonomProRow(
    val no: Int,
    val tanggalWaktu: String,
    val kodeReferensi: String,
    val keteranganItem: String,
    val kategoriMetode: String,
    val kuantitasVolume: Long,
    val kuantitasDisplay: String = Formatters.number(kuantitasVolume),
    val hargaSatuan: Long,
    val subtotalBruto: Long,
    val potonganBebanPajak: Long,
    val totalBersihSaldo: Long
)

data class EkonomProDocument(
    val judulLaporan: String,
    val namaUsaha: String,
    val periodeCetak: String,
    val kpi: EkonomProKpi,
    val rows: List<EkonomProRow>,
    val summaryLabel: String = EkonomProReport.SUMMARY_ROW_MARKER
) {
    val totalKuantitas: Long get() = rows.sumOf { it.kuantitasVolume }
    val totalSubtotalBruto: Long get() = rows.sumOf { it.subtotalBruto }
    val totalPotonganBebanPajak: Long get() = rows.sumOf { it.potonganBebanPajak }
    val totalBersihSaldo: Long get() = rows.sumOf { it.totalBersihSaldo }

    fun toSheetRows(): List<List<String>> {
        val out = mutableListOf<List<String>>()
        out.add(listOf("JUDUL LAPORAN", judulLaporan))
        out.add(listOf("NAMA USAHA / APLIKASI", namaUsaha.ifBlank { "Kasir KU" }))
        out.add(listOf("PERIODE / TANGGAL CETAK", periodeCetak))
        out.add(
            listOf(
                "RINGKASAN KPI UTAMA",
                "Total Omzet/Pendapatan",
                EkonomProReport.formatRp(kpi.totalOmzet),
                "Total Beban/Modal",
                EkonomProReport.formatRp(kpi.totalBebanModal),
                "Laba/Rugi Bersih",
                EkonomProReport.formatRp(kpi.labaRugiBersih),
                "Jumlah Transaksi",
                Formatters.number(kpi.jumlahTransaksi.toLong())
            )
        )
        out.add(listOf(""))
        out.add(EkonomProReport.EKONOM_PRO_HEADERS)

        rows.forEach { r ->
            out.add(
                listOf(
                    r.no.toString(),
                    r.tanggalWaktu,
                    r.kodeReferensi,
                    r.keteranganItem,
                    r.kategoriMetode,
                    r.kuantitasDisplay,
                    EkonomProReport.formatRp(r.hargaSatuan),
                    EkonomProReport.formatRp(r.subtotalBruto),
                    EkonomProReport.formatRp(r.potonganBebanPajak),
                    EkonomProReport.formatRp(r.totalBersihSaldo)
                )
            )
        }

        out.add(
            listOf(
                summaryLabel,
                periodeCetak,
                "${rows.size} Baris",
                "Laba/Rugi Bersih: ${EkonomProReport.formatRp(kpi.labaRugiBersih)}",
                "${Formatters.number(kpi.jumlahTransaksi.toLong())} Transaksi",
                Formatters.number(totalKuantitas),
                "-",
                EkonomProReport.formatRp(totalSubtotalBruto),
                EkonomProReport.formatRp(totalPotonganBebanPajak),
                EkonomProReport.formatRp(totalBersihSaldo)
            )
        )
        return out
    }

    fun toCsvString(): String = EkonomProReport.rowsToCsvString(toSheetRows())
}

object EkonomProReport {

    const val SUMMARY_ROW_MARKER = "TOTAL / RINGKASAN AKHIR"

    val EKONOM_PRO_HEADERS = listOf(
        "Nomor Urut",
        "Tanggal/Waktu",
        "Kode/ID Referensi",
        "Keterangan/Item",
        "Kategori/Metode",
        "Kuantitas/Volume",
        "Harga Satuan/Nominal Dasar",
        "Subtotal/Bruto",
        "Potongan/Beban/Pajak",
        "Total Bersih/Saldo"
    )

    val EKONOM_PRO_NORMALIZED_KEYS = listOf(
        "nomor_urut",
        "tanggal_waktu",
        "kode_id_referensi",
        "keterangan_item",
        "kategori_metode",
        "kuantitas_volume",
        "harga_satuan_nominal_dasar",
        "subtotal_bruto",
        "potongan_beban_pajak",
        "total_bersih_saldo"
    )

    fun formatRp(amount: Long): String = Formatters.rupiah(amount)

    fun defaultPrintPeriod(periodLabel: String? = null): String {
        val stamp = "${Formatters.todayDate()} ${Formatters.currentTime()}"
        val clean = periodLabel?.trim().orEmpty()
        return if (clean.isBlank()) "Dicetak $stamp" else "$clean (Dicetak $stamp)"
    }

    fun rowsToCsvString(rows: List<List<String>>): String {
        val sb = StringBuilder("\uFEFF")
        rows.forEach { row ->
            sb.append(
                row.joinToString(",") { cell ->
                    val escaped = cell.replace("\"", "\"\"")
                    "\"$escaped\""
                }
            )
            sb.append("\r\n")
        }
        return sb.toString()
    }

    fun isHeaderRow(row: List<String>): Boolean {
        val norm = row.map { normalizeKey(it) }
        return norm.contains("nomor_urut") &&
            (norm.contains("keterangan_item") || norm.contains("kode_id_referensi"))
    }

    fun isBannerOrSummaryRow(row: List<String>): Boolean {
        val first = row.firstOrNull()?.trim().orEmpty().uppercase()
        return first == "JUDUL LAPORAN" ||
            first == "NAMA USAHA / APLIKASI" ||
            first == "PERIODE / TANGGAL CETAK" ||
            first == "RINGKASAN KPI UTAMA" ||
            first.startsWith("TOTAL / RINGKASAN") ||
            first == "TOTAL" ||
            first.startsWith("RINGKASAN AKHIR")
    }

    private fun normalizeKey(raw: String): String =
        raw.trim()
            .lowercase()
            .replace(" ", "_")
            .replace("-", "_")
            .replace("/", "_")
            .replace("(", "")
            .replace(")", "")
}
