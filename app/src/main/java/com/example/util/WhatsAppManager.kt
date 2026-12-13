package com.example.util

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.R
import com.example.domain.model.RECEIPT_PROMO_FOOTER
import com.example.domain.model.StoreSettings
import com.example.domain.model.TransactionRecord
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

data class WhatsAppInstallStatus(
    val hasRegular: Boolean,
    val hasBusiness: Boolean
) {
    val isConnected: Boolean get() = hasRegular || hasBusiness
    val summaryLabel: String
        get() = when {
            hasRegular && hasBusiness -> "WhatsApp & WA Business Terdeteksi"
            hasBusiness -> "WhatsApp Business Terdeteksi"
            hasRegular -> "WhatsApp Terdeteksi"
            else -> "WhatsApp Belum Terpasang (Mode Browser wa.me)"
        }
}

object WhatsAppManager {

    const val PKG_WHATSAPP = "com.whatsapp"
    const val PKG_WHATSAPP_BUSINESS = "com.whatsapp.w4b"

    fun detectInstalledWhatsApp(context: Context): WhatsAppInstallStatus {
        val pm = context.packageManager
        val regular = isPackageInstalled(pm, PKG_WHATSAPP)
        val business = isPackageInstalled(pm, PKG_WHATSAPP_BUSINESS)
        return WhatsAppInstallStatus(hasRegular = regular, hasBusiness = business)
    }

    private fun isPackageInstalled(pm: PackageManager, pkg: String): Boolean {
        return try {
            pm.getPackageInfo(pkg, 0)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun resolvePreferredPackage(context: Context, preferBusiness: Boolean): String? {
        val status = detectInstalledWhatsApp(context)
        return if (preferBusiness) {
            when {
                status.hasBusiness -> PKG_WHATSAPP_BUSINESS
                status.hasRegular -> PKG_WHATSAPP
                else -> null
            }
        } else {
            when {
                status.hasRegular -> PKG_WHATSAPP
                status.hasBusiness -> PKG_WHATSAPP_BUSINESS
                else -> null
            }
        }
    }

    fun normalizePhoneNumber(rawPhone: String, defaultCountryCode: String = "62"): String {
        val digits = rawPhone.filter { it.isDigit() }
        if (digits.isEmpty()) return ""
        return when {
            digits.startsWith("0") -> defaultCountryCode + digits.drop(1)
            digits.startsWith(defaultCountryCode) -> digits
            else -> defaultCountryCode + digits
        }
    }

    fun buildReceiptText(transaction: TransactionRecord, settings: StoreSettings): String {
        val sb = StringBuilder()
        sb.appendLine("*${settings.namaWarung.ifBlank { "KASIR KU" }}*")
        if (settings.tampilAlamat && settings.alamat.isNotBlank()) {
            sb.appendLine(settings.alamat)
        }
        if (settings.tampilTelp && settings.noTelepon.isNotBlank()) {
            sb.appendLine("Telp: ${settings.noTelepon}")
        }
        sb.appendLine("--------------------------------")
        sb.appendLine("No. Trx : ${transaction.idTransaksi}")
        sb.appendLine("Tanggal : ${transaction.tanggal} ${transaction.waktu}")
        sb.appendLine("Karyawan: ${transaction.kasir}")
        val customer = transaction.parseCustomerName()
        if (customer.isNotBlank()) {
            sb.appendLine("Pelanggan: $customer")
        }
        val customerNote = transaction.parseCustomerNote()
        if (customerNote.isNotBlank()) {
            sb.appendLine("Ket     : $customerNote")
        }
        val specialLabel = transaction.parseSpecialPriceLabel()
        if (specialLabel.isNotBlank() || transaction.metodePesanan.startsWith("Harga Khusus", ignoreCase = true)) {
            sb.appendLine("Mode    : ${transaction.metodePesanan}")
        }
        sb.appendLine("Status  : ${transaction.status}")
        sb.appendLine("--------------------------------")
        val splits = transaction.parseSplitPayments()
        val splitMeta = transaction.parseSplitOrderMeta()
        val hasItemizedSplit = splits.any {
            it.items.isNotEmpty() || it.discountShare > 0L || it.serviceShare > 0L || it.taxShare > 0L
        }
        val totalDiskon = transaction.parseTotalDiscount()

        val voucherCode = transaction.parseVoucherCode()
        val voucherDisc = transaction.parseVoucherDiscount()
        val tierName = transaction.parseMemberTierName()
        val tierDisc = transaction.parseMemberTierDiscount()
        val ptsRedeemed = transaction.parsePointsRedeemed()
        val ptsDisc = transaction.parsePointsDiscount()
        val creditUsed = transaction.parseCreditUsed()
        val ptsEarned = transaction.parsePointsEarned()

        if (hasItemizedSplit) {
            sb.appendLine("*RINCIAN PER PEMESAN (${splits.size} Org):*")
            splits.forEachIndexed { idx, sp ->
                val methodSuffix = if (splitMeta.paymentMode == "SINGLE") "" else " [${sp.method}]"
                sb.appendLine("*${idx + 1}. ${sp.payerName}$methodSuffix*")
                sp.items.forEach { spItem ->
                    sb.appendLine("  • ${spItem.displayQtyLabel} ${spItem.namaProduk}: ${Formatters.rupiah(spItem.subtotal)}")
                }
                if (sp.discountShare > 0L || sp.serviceShare > 0L || sp.taxShare > 0L) {
                    sb.appendLine("  Subtotal: ${Formatters.rupiah(sp.subtotalItems)}")
                    if (sp.discountShare > 0L) sb.appendLine("  Diskon  : -${Formatters.rupiah(sp.discountShare)}")
                    if (sp.serviceShare > 0L) sb.appendLine("  ${splitMeta.serviceLabel} : +${Formatters.rupiah(sp.serviceShare)}")
                    if (sp.taxShare > 0L) sb.appendLine("  ${splitMeta.taxLabel}   : +${Formatters.rupiah(sp.taxShare)}")
                }
                sb.appendLine("  *Total ${sp.payerName}: ${Formatters.rupiah(sp.amount)}*")
            }
            sb.appendLine("--------------------------------")
            val itemsSubTotal = splits.sumOf { it.subtotalItems }
            if (totalDiskon > 0L || splitMeta.serviceFee > 0L || splitMeta.taxAmount > 0L) {
                sb.appendLine("Subtotal Item : ${Formatters.rupiah(itemsSubTotal)}")
                if (totalDiskon > 0L) sb.appendLine("Total Diskon  : -${Formatters.rupiah(totalDiskon)}")
                if (splitMeta.serviceFee > 0L) sb.appendLine("${splitMeta.serviceLabel} : +${Formatters.rupiah(splitMeta.serviceFee)}")
                if (splitMeta.taxAmount > 0L) sb.appendLine("${splitMeta.taxLabel} (${splitMeta.taxPercent}%): +${Formatters.rupiah(splitMeta.taxAmount)}")
            }
            sb.appendLine("*GRAND TOTAL : ${Formatters.rupiah(transaction.totalHarga)}*")
            sb.appendLine("Rincian Pembayaran:")
            if (splitMeta.paymentMode == "SINGLE") {
                sb.appendLine("• ${transaction.metodeBayar}: ${Formatters.rupiah(transaction.bayar)}")
                sb.appendLine("• Kembalian: ${Formatters.rupiah(transaction.kembalian)}")
            } else {
                splits.forEach { sp ->
                    val changeTxt = if (sp.change > 0L) " (Kembali ${Formatters.rupiah(sp.change)})" else ""
                    sb.appendLine("• ${sp.payerName} [${sp.method}]: ${Formatters.rupiah(sp.paid)}$changeTxt")
                }
                sb.appendLine("Total Dibayar : ${Formatters.rupiah(transaction.bayar)}")
                sb.appendLine("Total Kembali : ${Formatters.rupiah(transaction.kembalian)}")
            }
        } else {
            val parsedItems = transaction.parseItems()
            parsedItems.forEach { item ->
                sb.appendLine("• ${item.namaProduk}")
                if (item.diskonPerUnit > 0L && item.hargaAsli > item.hargaJual) {
                    sb.appendLine("  ${item.qty} ${item.satuan} x ${Formatters.rupiah(item.hargaAsli)} = ${Formatters.rupiah(item.hargaAsli * item.qty)}")
                    sb.appendLine("  Diskon (-${Formatters.rupiah(item.diskonPerUnit)}/ut) = -${Formatters.rupiah(item.diskonSubtotal)}")
                    sb.appendLine("  Subtotal = *${Formatters.rupiah(item.subtotal)}*")
                } else {
                    sb.appendLine("  ${item.qty} ${item.satuan} x ${Formatters.rupiah(item.hargaJual)} = *${Formatters.rupiah(item.subtotal)}*")
                }
            }
            sb.appendLine("--------------------------------")
            val itemDisc = parsedItems.sumOf { it.diskonSubtotal }
            val promoDisc = tierDisc + voucherDisc + ptsDisc
            val subtotalBeforeAdj = (transaction.totalHarga + creditUsed + totalDiskon - splitMeta.serviceFee - splitMeta.taxAmount).coerceAtLeast(0L)
            if (totalDiskon > 0L || splitMeta.serviceFee > 0L || splitMeta.taxAmount > 0L || creditUsed > 0L) {
                sb.appendLine("Subtotal      : ${Formatters.rupiah(subtotalBeforeAdj)}")
                if (promoDisc == 0L) {
                    if (totalDiskon > 0L) sb.appendLine("Total Diskon  : -${Formatters.rupiah(totalDiskon)}")
                } else {
                    if (itemDisc > 0L) sb.appendLine("Diskon Produk : -${Formatters.rupiah(itemDisc)}")
                    if (tierDisc > 0L) sb.appendLine("Diskon ${tierName.ifBlank { "Member" }}: -${Formatters.rupiah(tierDisc)}")
                    if (voucherDisc > 0L) sb.appendLine("Voucher ($voucherCode): -${Formatters.rupiah(voucherDisc)}")
                    if (ptsDisc > 0L) sb.appendLine("Tukar $ptsRedeemed Poin: -${Formatters.rupiah(ptsDisc)}")
                }
                if (splitMeta.serviceFee > 0L) sb.appendLine("${splitMeta.serviceLabel} : +${Formatters.rupiah(splitMeta.serviceFee)}")
                if (splitMeta.taxAmount > 0L) sb.appendLine("${splitMeta.taxLabel} (${splitMeta.taxPercent}%): +${Formatters.rupiah(splitMeta.taxAmount)}")
                if (creditUsed > 0L) sb.appendLine("Saldo Kredit  : -${Formatters.rupiah(creditUsed)}")
            }
            sb.appendLine("*TOTAL   : ${Formatters.rupiah(transaction.totalHarga)}*")
            sb.appendLine("Bayar (${transaction.metodeBayar}): ${Formatters.rupiah(transaction.bayar)}")
            sb.appendLine("Kembali : ${Formatters.rupiah(transaction.kembalian)}")
            if (splits.isNotEmpty()) {
                sb.appendLine("--------------------------------")
                sb.appendLine("*Bayar Terpisah (${splits.size} Org):*")
                splits.forEach { sp ->
                    val notePart = if (sp.note.isNotBlank()) " (${sp.note})" else ""
                    sb.appendLine("• ${sp.payerName}$notePart [${sp.method}]: *${Formatters.rupiah(sp.amount)}*")
                    sb.appendLine("  Bayar ${Formatters.rupiah(sp.paid)} • Kembali ${Formatters.rupiah(sp.change)}")
                }
            }
        }
        if (ptsEarned > 0 || tierName.isNotBlank()) {
            sb.appendLine("--------------------------------")
            val loyaltyTxt = buildString {
                if (tierName.isNotBlank()) append("Member: $tierName")
                if (ptsEarned > 0) {
                    if (isNotEmpty()) append(" • ")
                    append("+$ptsEarned Poin Loyalty")
                }
            }
            sb.appendLine(loyaltyTxt)
        }
        sb.appendLine("--------------------------------")
        if (settings.catatanStruk.isNotBlank()) {
            sb.appendLine("_${settings.catatanStruk}_")
        }
        sb.append(RECEIPT_PROMO_FOOTER)
        return sb.toString()
    }

    fun sendReceiptText(
        context: Context,
        transaction: TransactionRecord,
        settings: StoreSettings,
        customerPhone: String,
        preferBusiness: Boolean = settings.waPreferBusiness
    ): Result<String> = runCatching {
        val text = buildReceiptText(transaction, settings)
        val normalized = normalizePhoneNumber(customerPhone)
        val targetPkg = resolvePreferredPackage(context, preferBusiness)

        if (normalized.isNotBlank()) {
            val encoded = Uri.encode(text)
            val uri = Uri.parse("https://wa.me/$normalized?text=$encoded")
            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                if (targetPkg != null) setPackage(targetPkg)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            "Membuka chat WhatsApp ke +$normalized..."
        } else {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, text)
                if (targetPkg != null) setPackage(targetPkg)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val finalIntent = if (targetPkg != null) {
                intent
            } else {
                Intent.createChooser(intent, "Kirim Struk via WhatsApp").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            context.startActivity(finalIntent)
            "Membuka WhatsApp untuk mengirim struk..."
        }
    }

    fun buildReceiptImageIntent(
        context: Context,
        transaction: TransactionRecord,
        settings: StoreSettings,
        customerPhone: String,
        preferBusiness: Boolean = settings.waPreferBusiness
    ): Intent {
        val file = renderReceiptPngFile(context, transaction, settings)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val normalized = normalizePhoneNumber(customerPhone)
        val targetPkg = resolvePreferredPackage(context, preferBusiness)

        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newRawUri("Struk Kasir KU", uri)
            if (normalized.isNotBlank()) {
                putExtra("jid", "$normalized@s.whatsapp.net")
            }
            if (targetPkg != null) setPackage(targetPkg)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return if (targetPkg != null) {
            intent
        } else {
            Intent.createChooser(intent, "Kirim Gambar Struk ke WhatsApp").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
    }

    fun sendReceiptImage(
        context: Context,
        transaction: TransactionRecord,
        settings: StoreSettings,
        customerPhone: String,
        preferBusiness: Boolean = settings.waPreferBusiness
    ): Result<String> = runCatching {
        val finalIntent = buildReceiptImageIntent(context, transaction, settings, customerPhone, preferBusiness)
        context.startActivity(finalIntent)
        "Mengirim gambar struk ke WhatsApp..."
    }

    fun openWhatsAppChatWithMessage(
        context: Context,
        rawPhone: String,
        message: String,
        preferBusiness: Boolean = false
    ): Result<String> = runCatching {
        val normalized = normalizePhoneNumber(rawPhone)
        val targetPkg = resolvePreferredPackage(context, preferBusiness)
        if (normalized.isNotBlank()) {
            val encoded = Uri.encode(message)
            val uri = Uri.parse("https://wa.me/$normalized?text=$encoded")
            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                if (targetPkg != null) setPackage(targetPkg)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            "Membuka WhatsApp ke +$normalized..."
        } else {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, message)
                if (targetPkg != null) setPackage(targetPkg)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val finalIntent = if (targetPkg != null) {
                intent
            } else {
                Intent.createChooser(intent, "Kirim Pesan via WhatsApp").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            context.startActivity(finalIntent)
            "Membuka WhatsApp..."
        }
    }

    fun openDirectWhatsAppChat(
        context: Context,
        phone: String,
        message: String,
        preferBusiness: Boolean
    ): Result<String> = runCatching {
        val normalized = normalizePhoneNumber(phone)
        if (normalized.isBlank()) {
            throw IllegalStateException("Masukkan nomor WhatsApp yang valid terlebih dahulu.")
        }
        val targetPkg = resolvePreferredPackage(context, preferBusiness)
        val uri = Uri.parse("https://wa.me/$normalized?text=${Uri.encode(message)}")
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            if (targetPkg != null) setPackage(targetPkg)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        "Terhubung ke WhatsApp (+$normalized)!"
    }

    private fun loadReceiptLogoBitmap(context: Context, rawLogoUrl: String): Bitmap? {
        val trimmed = rawLogoUrl.trim()
        val decoded: Bitmap? = runCatching {
            when {
                trimmed.startsWith("http://", ignoreCase = true) ||
                    trimmed.startsWith("https://", ignoreCase = true) -> {
                    val conn = (URL(trimmed).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 5_000
                        readTimeout = 7_000
                        instanceFollowRedirects = true
                    }
                    try {
                        conn.inputStream.use { stream -> BitmapFactory.decodeStream(stream) }
                    } finally {
                        conn.disconnect()
                    }
                }
                trimmed.startsWith("content://", ignoreCase = true) -> {
                    context.contentResolver.openInputStream(Uri.parse(trimmed))?.use { stream ->
                        BitmapFactory.decodeStream(stream)
                    }
                }
                trimmed.startsWith("file://", ignoreCase = true) -> {
                    val path = Uri.parse(trimmed).path ?: return@runCatching null
                    BitmapFactory.decodeFile(path)
                }
                trimmed.startsWith("/") -> {
                    BitmapFactory.decodeFile(trimmed)
                }
                trimmed.isNotBlank() -> {
                    context.contentResolver.openInputStream(Uri.parse(trimmed))?.use { stream ->
                        BitmapFactory.decodeStream(stream)
                    }
                }
                else -> null
            }
        }.getOrNull()

        return decoded ?: runCatching {
            val drawable = ContextCompat.getDrawable(context, R.drawable.logo_kasir_ku)
            if (drawable != null) {
                val w = drawable.intrinsicWidth.takeIf { it > 0 } ?: 120
                val h = drawable.intrinsicHeight.takeIf { it > 0 } ?: 120
                Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { bmp ->
                    val c = Canvas(bmp)
                    drawable.setBounds(0, 0, c.width, c.height)
                    drawable.draw(c)
                }
            } else {
                BitmapFactory.decodeResource(context.resources, R.drawable.logo_kasir_ku)
            }
        }.getOrNull()
    }

    internal fun renderReceiptPngFile(
        context: Context,
        transaction: TransactionRecord,
        settings: StoreSettings
    ): File {
        val width = 540
        val logoBitmap = if (settings.tampilLogo) {
            loadReceiptLogoBitmap(context, settings.logoUrl)
        } else {
            null
        }
        val items = transaction.parseItems()
        val splits = transaction.parseSplitPayments()
        val splitMeta = transaction.parseSplitOrderMeta()
        val hasItemizedSplit = splits.any {
            it.items.isNotEmpty() || it.discountShare > 0L || it.serviceShare > 0L || it.taxShare > 0L
        }
        val totalDiskon = transaction.parseTotalDiscount()
        val specialLabel = transaction.parseSpecialPriceLabel()
        val customerNote = transaction.parseCustomerNote()
        val voucherCode = transaction.parseVoucherCode()
        val voucherDisc = transaction.parseVoucherDiscount()
        val tierName = transaction.parseMemberTierName()
        val tierDisc = transaction.parseMemberTierDiscount()
        val ptsRedeemed = transaction.parsePointsRedeemed()
        val ptsDisc = transaction.parsePointsDiscount()
        val creditUsed = transaction.parseCreditUsed()
        val ptsEarned = transaction.parsePointsEarned()
        val splitItemsTotal = splits.sumOf { it.items.size }
        val estHeight = 620 +
            (if (logoBitmap != null) 128 else 0) +
            (if (hasItemizedSplit) 0 else items.size * 76) +
            (if (totalDiskon > 0L) 100 else 0) +
            (if (creditUsed > 0L) 28 else 0) +
            (if (ptsEarned > 0 || tierName.isNotBlank()) 32 else 0) +
            (if (splitMeta.serviceFee > 0L) 30 else 0) +
            (if (splitMeta.taxAmount > 0L) 30 else 0) +
            (if (specialLabel.isNotBlank()) 32 else 0) +
            (if (customerNote.isNotBlank()) 28 else 0) +
            (if (splits.isNotEmpty()) 96 + splits.size * 150 + splitItemsTotal * 28 else 0)
        val bitmap = Bitmap.createBitmap(width, estHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap).apply { drawColor(Color.WHITE) }

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 26f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val centerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#475569")
            textSize = 17f
            textAlign = Paint.Align.CENTER
        }
        val leftPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 18f
            textAlign = Paint.Align.LEFT
        }
        val rightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 18f
            textAlign = Paint.Align.RIGHT
        }
        val boldLeft = Paint(leftPaint).apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val boldRight = Paint(rightPaint).apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            color = Color.parseColor("#1D4ED8")
        }
        val dividerPaint = Paint().apply {
            color = Color.parseColor("#CBD5E1")
            strokeWidth = 2f
        }

        val cx = width / 2f
        val pad = 28f
        var y = 30f

        if (logoBitmap != null && logoBitmap.width > 0 && logoBitmap.height > 0) {
            val maxLogoW = 136f
            val maxLogoH = 88f
            val scale = minOf(maxLogoW / logoBitmap.width.toFloat(), maxLogoH / logoBitmap.height.toFloat())
            val drawW = (logoBitmap.width * scale).toInt().coerceAtLeast(1)
            val drawH = (logoBitmap.height * scale).toInt().coerceAtLeast(1)
            val left = ((width - drawW) / 2f).toInt()
            val top = y.toInt()
            val dstRect = Rect(left, top, left + drawW, top + drawH)
            canvas.drawBitmap(logoBitmap, null, dstRect, Paint(Paint.FILTER_BITMAP_FLAG))
            y += drawH + 28f
        } else {
            y += 14f
        }

        canvas.drawText(settings.namaWarung.ifBlank { "KASIR KU" }, cx, y, titlePaint)
        y += 26f
        if (settings.tampilAlamat && settings.alamat.isNotBlank()) {
            canvas.drawText(settings.alamat.take(44), cx, y, centerPaint)
            y += 22f
        }
        if (settings.tampilTelp && settings.noTelepon.isNotBlank()) {
            canvas.drawText("Telp: ${settings.noTelepon}", cx, y, centerPaint)
            y += 22f
        }
        y += 8f
        canvas.drawLine(pad, y, width - pad, y, dividerPaint)
        y += 28f

        canvas.drawText("No: ${transaction.idTransaksi.takeLast(14)}", pad, y, leftPaint)
        canvas.drawText("${transaction.tanggal} ${transaction.waktu}", width - pad, y, rightPaint)
        y += 24f
        canvas.drawText("Karyawan: ${transaction.kasir}", pad, y, leftPaint)
        canvas.drawText(transaction.status, width - pad, y, rightPaint)
        y += 24f
        val customer = transaction.parseCustomerName()
        if (customer.isNotBlank()) {
            canvas.drawText("Pelanggan: $customer", pad, y, leftPaint)
            y += 24f
        }
        if (customerNote.isNotBlank()) {
            canvas.drawText("Ket: ${customerNote.take(40)}", pad, y, leftPaint)
            y += 24f
        }
        if (specialLabel.isNotBlank() || transaction.metodePesanan.startsWith("Harga Khusus", ignoreCase = true)) {
            canvas.drawText("Mode: ${transaction.metodePesanan}", pad, y, boldLeft)
            y += 24f
        }
        canvas.drawLine(pad, y, width - pad, y, dividerPaint)
        y += 28f

        if (hasItemizedSplit) {
            canvas.drawText("RINCIAN PER PEMESAN (${splits.size} Org)", pad, y, boldLeft)
            y += 26f
            splits.forEachIndexed { idx, sp ->
                val title = if (splitMeta.paymentMode == "SINGLE") {
                    "${idx + 1}. ${sp.payerName}"
                } else {
                    "${idx + 1}. ${sp.payerName} [${sp.method}]"
                }
                canvas.drawText(title.take(36), pad, y, boldLeft)
                y += 22f
                sp.items.forEach { spItem ->
                    canvas.drawText("  ${spItem.displayQtyLabel} ${spItem.namaProduk}".take(28), pad, y, leftPaint)
                    canvas.drawText(Formatters.rupiah(spItem.subtotal), width - pad, y, rightPaint)
                    y += 22f
                }
                if (sp.discountShare > 0L || sp.serviceShare > 0L || sp.taxShare > 0L) {
                    canvas.drawText("  Subtotal", pad, y, leftPaint)
                    canvas.drawText(Formatters.rupiah(sp.subtotalItems), width - pad, y, rightPaint)
                    y += 20f
                    if (sp.discountShare > 0L) {
                        canvas.drawText("  Diskon", pad, y, leftPaint)
                        canvas.drawText("-${Formatters.rupiah(sp.discountShare)}", width - pad, y, rightPaint)
                        y += 20f
                    }
                    if (sp.serviceShare > 0L) {
                        canvas.drawText("  ${splitMeta.serviceLabel}", pad, y, leftPaint)
                        canvas.drawText("+${Formatters.rupiah(sp.serviceShare)}", width - pad, y, rightPaint)
                        y += 20f
                    }
                    if (sp.taxShare > 0L) {
                        canvas.drawText("  ${splitMeta.taxLabel}", pad, y, leftPaint)
                        canvas.drawText("+${Formatters.rupiah(sp.taxShare)}", width - pad, y, rightPaint)
                        y += 20f
                    }
                }
                canvas.drawText("  Total ${sp.payerName}".take(26), pad, y, boldLeft)
                canvas.drawText(Formatters.rupiah(sp.amount), width - pad, y, boldRight)
                y += 28f
            }
            canvas.drawLine(pad, y, width - pad, y, dividerPaint)
            y += 28f
            val itemsSubTotal = splits.sumOf { it.subtotalItems }
            if (totalDiskon > 0L || splitMeta.serviceFee > 0L || splitMeta.taxAmount > 0L) {
                canvas.drawText("Subtotal Item", pad, y, leftPaint)
                canvas.drawText(Formatters.rupiah(itemsSubTotal), width - pad, y, rightPaint)
                y += 24f
                if (totalDiskon > 0L) {
                    canvas.drawText("Total Diskon", pad, y, leftPaint)
                    canvas.drawText("-${Formatters.rupiah(totalDiskon)}", width - pad, y, rightPaint)
                    y += 24f
                }
                if (splitMeta.serviceFee > 0L) {
                    canvas.drawText(splitMeta.serviceLabel.take(26), pad, y, leftPaint)
                    canvas.drawText("+${Formatters.rupiah(splitMeta.serviceFee)}", width - pad, y, rightPaint)
                    y += 24f
                }
                if (splitMeta.taxAmount > 0L) {
                    canvas.drawText("${splitMeta.taxLabel} (${splitMeta.taxPercent}%)".take(26), pad, y, leftPaint)
                    canvas.drawText("+${Formatters.rupiah(splitMeta.taxAmount)}", width - pad, y, rightPaint)
                    y += 24f
                }
            }
            canvas.drawText("GRAND TOTAL", pad, y, boldLeft)
            canvas.drawText(Formatters.rupiah(transaction.totalHarga), width - pad, y, boldRight)
            y += 26f
            canvas.drawText("Rincian Pembayaran:", pad, y, boldLeft)
            y += 24f
            if (splitMeta.paymentMode == "SINGLE") {
                canvas.drawText("  ${transaction.metodeBayar}", pad, y, leftPaint)
                canvas.drawText(Formatters.rupiah(transaction.bayar), width - pad, y, rightPaint)
                y += 22f
                canvas.drawText("  Kembalian", pad, y, leftPaint)
                canvas.drawText(Formatters.rupiah(transaction.kembalian), width - pad, y, rightPaint)
                y += 24f
            } else {
                splits.forEach { sp ->
                    canvas.drawText("  ${sp.payerName} [${sp.method}]".take(26), pad, y, leftPaint)
                    canvas.drawText(Formatters.rupiah(sp.paid), width - pad, y, rightPaint)
                    y += 22f
                }
                canvas.drawText("Total Dibayar", pad, y, boldLeft)
                canvas.drawText(Formatters.rupiah(transaction.bayar), width - pad, y, rightPaint)
                y += 22f
                canvas.drawText("Total Kembali", pad, y, leftPaint)
                canvas.drawText(Formatters.rupiah(transaction.kembalian), width - pad, y, rightPaint)
                y += 24f
            }
        } else {
            items.forEach { item ->
                canvas.drawText(item.namaProduk.take(36), pad, y, boldLeft)
                y += 24f
                if (item.diskonPerUnit > 0L && item.hargaAsli > item.hargaJual) {
                    canvas.drawText("  ${item.qty} ${item.satuan} x ${Formatters.rupiah(item.hargaAsli)}", pad, y, leftPaint)
                    canvas.drawText(Formatters.rupiah(item.hargaAsli * item.qty), width - pad, y, rightPaint)
                    y += 22f
                    canvas.drawText("  Diskon (-${Formatters.rupiah(item.diskonPerUnit)}/ut)", pad, y, leftPaint)
                    canvas.drawText("-${Formatters.rupiah(item.diskonSubtotal)}", width - pad, y, rightPaint)
                    y += 26f
                } else {
                    canvas.drawText("  ${item.qty} ${item.satuan} x ${Formatters.rupiah(item.hargaJual)}", pad, y, leftPaint)
                    canvas.drawText(Formatters.rupiah(item.subtotal), width - pad, y, rightPaint)
                    y += 28f
                }
            }

            canvas.drawLine(pad, y, width - pad, y, dividerPaint)
            y += 30f
            val itemDisc = items.sumOf { it.diskonSubtotal }
            val promoDisc = tierDisc + voucherDisc + ptsDisc
            val subtotalBeforeAdj = (transaction.totalHarga + creditUsed + totalDiskon - splitMeta.serviceFee - splitMeta.taxAmount).coerceAtLeast(0L)
            if (totalDiskon > 0L || splitMeta.serviceFee > 0L || splitMeta.taxAmount > 0L || creditUsed > 0L) {
                canvas.drawText("Subtotal", pad, y, leftPaint)
                canvas.drawText(Formatters.rupiah(subtotalBeforeAdj), width - pad, y, rightPaint)
                y += 24f
                if (promoDisc == 0L) {
                    if (totalDiskon > 0L) {
                        canvas.drawText("Total Diskon", pad, y, leftPaint)
                        canvas.drawText("-${Formatters.rupiah(totalDiskon)}", width - pad, y, rightPaint)
                        y += 24f
                    }
                } else {
                    if (itemDisc > 0L) {
                        canvas.drawText("Diskon Produk", pad, y, leftPaint)
                        canvas.drawText("-${Formatters.rupiah(itemDisc)}", width - pad, y, rightPaint)
                        y += 24f
                    }
                    if (tierDisc > 0L) {
                        canvas.drawText("Diskon ${tierName.ifBlank { "Member" }}".take(26), pad, y, leftPaint)
                        canvas.drawText("-${Formatters.rupiah(tierDisc)}", width - pad, y, rightPaint)
                        y += 24f
                    }
                    if (voucherDisc > 0L) {
                        canvas.drawText("Voucher ($voucherCode)".take(26), pad, y, leftPaint)
                        canvas.drawText("-${Formatters.rupiah(voucherDisc)}", width - pad, y, rightPaint)
                        y += 24f
                    }
                    if (ptsDisc > 0L) {
                        canvas.drawText("Tukar $ptsRedeemed Poin".take(26), pad, y, leftPaint)
                        canvas.drawText("-${Formatters.rupiah(ptsDisc)}", width - pad, y, rightPaint)
                        y += 24f
                    }
                }
                if (splitMeta.serviceFee > 0L) {
                    canvas.drawText(splitMeta.serviceLabel.take(26), pad, y, leftPaint)
                    canvas.drawText("+${Formatters.rupiah(splitMeta.serviceFee)}", width - pad, y, rightPaint)
                    y += 24f
                }
                if (splitMeta.taxAmount > 0L) {
                    canvas.drawText("${splitMeta.taxLabel} (${splitMeta.taxPercent}%)".take(26), pad, y, leftPaint)
                    canvas.drawText("+${Formatters.rupiah(splitMeta.taxAmount)}", width - pad, y, rightPaint)
                    y += 24f
                }
                if (creditUsed > 0L) {
                    canvas.drawText("Saldo Kredit", pad, y, leftPaint)
                    canvas.drawText("-${Formatters.rupiah(creditUsed)}", width - pad, y, rightPaint)
                    y += 24f
                }
            }
            canvas.drawText("TOTAL", pad, y, boldLeft)
            canvas.drawText(Formatters.rupiah(transaction.totalHarga), width - pad, y, boldRight)
            y += 26f
            canvas.drawText("Bayar (${transaction.metodeBayar})", pad, y, leftPaint)
            canvas.drawText(Formatters.rupiah(transaction.bayar), width - pad, y, rightPaint)
            y += 24f
            canvas.drawText("Kembalian", pad, y, leftPaint)
            canvas.drawText(Formatters.rupiah(transaction.kembalian), width - pad, y, rightPaint)
            y += 24f
            if (splits.isNotEmpty()) {
                canvas.drawLine(pad, y, width - pad, y, dividerPaint)
                y += 26f
                canvas.drawText("Bayar Terpisah (${splits.size} Org)", pad, y, boldLeft)
                y += 24f
                splits.forEach { sp ->
                    val title = if (sp.note.isNotBlank()) "${sp.payerName} (${sp.note})" else sp.payerName
                    canvas.drawText("${title.take(26)} [${sp.method}]", pad, y, leftPaint)
                    canvas.drawText(Formatters.rupiah(sp.amount), width - pad, y, rightPaint)
                    y += 22f
                    canvas.drawText("  Bayar ${Formatters.rupiah(sp.paid)}", pad, y, centerPaint.apply { textAlign = Paint.Align.LEFT })
                    canvas.drawText("Kembali ${Formatters.rupiah(sp.change)}", width - pad, y, rightPaint)
                    y += 24f
                }
                centerPaint.textAlign = Paint.Align.CENTER
            }
        }
        if (ptsEarned > 0 || tierName.isNotBlank()) {
            val loyaltyTxt = buildString {
                if (tierName.isNotBlank()) append("Member: $tierName")
                if (ptsEarned > 0) {
                    if (isNotEmpty()) append(" • ")
                    append("+$ptsEarned Poin")
                }
            }
            canvas.drawLine(pad, y, width - pad, y, dividerPaint)
            y += 26f
            canvas.drawText(loyaltyTxt, cx, y, centerPaint)
            y += 22f
        }
        canvas.drawLine(pad, y, width - pad, y, dividerPaint)
        y += 30f
        if (settings.catatanStruk.isNotBlank()) {
            canvas.drawText(settings.catatanStruk.take(44), cx, y, centerPaint)
            y += 24f
        }
        RECEIPT_PROMO_FOOTER.lines().forEach { footerLine ->
            canvas.drawText(footerLine, cx, y, centerPaint)
            y += 22f
        }
        y += 10f

        val finalBitmap = Bitmap.createBitmap(bitmap, 0, 0, width, y.toInt().coerceAtMost(bitmap.height))
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val outFile = File(dir, "Struk_${transaction.idTransaksi}_${System.currentTimeMillis()}.png")
        FileOutputStream(outFile).use { out ->
            finalBitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
        }
        return outFile
    }
}
