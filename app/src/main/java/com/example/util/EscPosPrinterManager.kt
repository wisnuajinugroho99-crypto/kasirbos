package com.example.util

import android.Manifest
import android.annotation.SuppressLint
import android.app.PendingIntent
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.net.Uri
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.R
import com.example.domain.model.Product
import com.example.domain.model.RECEIPT_PROMO_FOOTER
import com.example.domain.model.StoreSettings
import com.example.domain.model.TransactionRecord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

data class PrinterDeviceInfo(
    val name: String,
    val address: String,
    val type: String // "Bluetooth" or "Thermal USB"
)

object EscPosPrinterManager {

    private val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
    private const val ACTION_USB_PERMISSION = "com.example.KASIR_KU_USB_PERMISSION"
    private const val RASTER_MAX_BAND_HEIGHT = 128

    fun hasBluetoothConnectPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun hasBluetoothScanPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH_SCAN
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun requiredBluetoothPermissions(): Array<String> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.BLUETOOTH_SCAN
            )
        } else {
            emptyArray()
        }
    }

    @SuppressLint("MissingPermission")
    fun getPairedBluetoothPrinters(context: Context): List<PrinterDeviceInfo> {
        if (!hasBluetoothConnectPermission(context)) return emptyList()
        return try {
            val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
            val adapter: BluetoothAdapter? = manager?.adapter
            adapter?.bondedDevices?.map { device ->
                PrinterDeviceInfo(
                    name = device.name ?: "Perangkat Bluetooth",
                    address = device.address ?: "",
                    type = "Bluetooth"
                )
            }?.sortedBy { it.name } ?: emptyList()
        } catch (_: SecurityException) {
            emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun getConnectedUsbPrinters(context: Context): List<PrinterDeviceInfo> {
        return try {
            val usbManager = context.getSystemService(Context.USB_SERVICE) as? UsbManager ?: return emptyList()
            usbManager.deviceList.values.map { dev ->
                PrinterDeviceInfo(
                    name = dev.productName ?: "USB Thermal (${dev.vendorId}:${dev.productId})",
                    address = dev.deviceName,
                    type = "Thermal USB"
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun testPrint(context: Context, settings: StoreSettings): Result<String> =
        withContext(Dispatchers.IO) {
            val dummy = TransactionRecord(
                idTransaksi = "TEST-PRINT-001",
                tanggal = Formatters.todayDate(),
                waktu = Formatters.currentTime(),
                kasir = "Owner",
                metodePesanan = "Bayar Langsung",
                metodeBayar = "Tunai",
                totalHarga = 25000L,
                bayar = 50000L,
                kembalian = 25000L,
                status = "Selesai",
                detailItemJson = TransactionRecord.encodeDetailJson(
                    items = listOf(
                        com.example.domain.model.CartItem(
                            productId = "1",
                            kodeBarcode = "8991001",
                            namaProduk = "Contoh Produk Kasir KU",
                            hargaJual = 25000L,
                            qty = 1,
                            satuan = "pcs"
                        )
                    )
                )
            )
            printReceipt(context, dummy, settings)
        }

    suspend fun printReceipt(
        context: Context,
        transaction: TransactionRecord,
        settings: StoreSettings
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = if (settings.printerModul.equals("v2", ignoreCase = true)) {
                buildRasterEscPosV2(transaction, settings, context)
            } else {
                buildTextEscPosV1(transaction, settings, context)
            }

            if (settings.printerTipe.equals("Thermal USB", ignoreCase = true)) {
                sendViaUsb(context, settings.printerAddress, payload)
                "Struk berhasil dikirim ke Printer USB (${settings.printerName.ifBlank { "USB Thermal" }})."
            } else {
                sendViaBluetooth(context, settings.printerAddress, payload)
                "Struk berhasil dicetak via Bluetooth (${settings.printerName.ifBlank { settings.printerAddress }})."
            }
        }
    }

    suspend fun printBarcodeLabels(
        context: Context,
        products: List<Product>,
        isQrCode: Boolean,
        settings: StoreSettings
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = buildBarcodeLabelsEscPos(products, isQrCode, settings)
            if (settings.printerTipe.equals("Thermal USB", ignoreCase = true)) {
                sendViaUsb(context, settings.printerAddress, payload)
                "${products.size} sticker label dikirim ke Printer USB (${settings.printerName.ifBlank { "USB Thermal" }})."
            } else {
                sendViaBluetooth(context, settings.printerAddress, payload)
                "${products.size} sticker label dicetak via Bluetooth (${settings.printerName.ifBlank { settings.printerAddress }})."
            }
        }
    }

    internal fun buildBarcodeLabelsEscPos(
        products: List<Product>,
        isQrCode: Boolean,
        settings: StoreSettings
    ): ByteArray {
        val widthPx = if (settings.kertasUkuran == "80mm") 576 else 384
        val out = ByteArrayOutputStream()
        products.forEach { product ->
            val labelBmp = renderBarcodeLabelBitmap(product, isQrCode, widthPx)
            try {
                out.write(encodeRasterBitmapCommand(labelBmp))
            } finally {
                labelBmp.recycle()
            }
        }
        return out.toByteArray()
    }

    private fun renderBarcodeLabelBitmap(
        product: Product,
        isQrCode: Boolean,
        widthPx: Int
    ): Bitmap {
        val code = product.kodeBarcode.ifBlank { product.id }
        val heightPx = if (isQrCode) 320 else 250
        val bmp = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp).apply { drawColor(Color.WHITE) }
        val cx = widthPx / 2f

        val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = if (widthPx >= 576) 24f else 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val codePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = if (widthPx >= 576) 19f else 16f
            textAlign = Paint.Align.CENTER
        }
        val pricePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = if (widthPx >= 576) 26f else 22f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }

        canvas.drawText(sanitizeEscPosText(product.namaProduk).take(28), cx, 30f, namePaint)
        if (isQrCode) {
            val qr = BarcodeGenerator.generateQrBitmap(code, 176)
            if (qr != null) {
                canvas.drawBitmap(qr, cx - qr.width / 2f, 44f, null)
                qr.recycle()
            }
            canvas.drawText(sanitizeEscPosText(code).take(32), cx, 242f, codePaint)
            canvas.drawText(Formatters.rupiah(product.hargaJual), cx, 274f, pricePaint)
        } else {
            val barW = (widthPx - 48).coerceAtLeast(240)
            val bar = BarcodeGenerator.generateCode128Bitmap(code, barW, 108)
            if (bar != null) {
                canvas.drawBitmap(bar, cx - bar.width / 2f, 44f, null)
                bar.recycle()
            }
            canvas.drawText(sanitizeEscPosText(code).take(32), cx, 174f, codePaint)
            canvas.drawText(Formatters.rupiah(product.hargaJual), cx, 206f, pricePaint)
        }
        return bmp
    }

    @SuppressLint("MissingPermission")
    private fun sendViaBluetooth(context: Context, address: String, data: ByteArray) {
        if (!hasBluetoothConnectPermission(context)) {
            throw IllegalStateException("Izin Bluetooth belum diberikan. Izinkan akses Bluetooth lalu tekan Cetak Struk kembali.")
        }
        if (address.isBlank()) {
            throw IllegalStateException("Printer Bluetooth belum dipilih. Silakan pilih perangkat di Pengaturan -> Pengaturan Struk & Printer.")
        }
        val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val adapter = manager?.adapter
            ?: throw IllegalStateException("Perangkat tidak mendukung Bluetooth.")
        if (!adapter.isEnabled) {
            throw IllegalStateException("Bluetooth belum diaktifkan. Aktifkan Bluetooth terlebih dahulu.")
        }

        val device = adapter.getRemoteDevice(address)
        if (hasBluetoothScanPermission(context)) {
            runCatching { adapter.cancelDiscovery() }
        }

        val socket = connectBluetoothWithFallback(device)
        socket.use { sock ->
            sock.outputStream.use { out ->
                val chunkSize = 512
                var offset = 0
                while (offset < data.size) {
                    val len = minOf(chunkSize, data.size - offset)
                    out.write(data, offset, len)
                    out.flush()
                    offset += len
                    if (offset < data.size) {
                        Thread.sleep(15L)
                    }
                }
                // Beri jeda singkat agar buffer RFCOMM selesai dikirim sebelum socket ditutup
                Thread.sleep(300L)
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun connectBluetoothWithFallback(device: BluetoothDevice): BluetoothSocket {
        val attempts: List<() -> BluetoothSocket> = listOf(
            { device.createRfcommSocketToServiceRecord(SPP_UUID) },
            { device.createInsecureRfcommSocketToServiceRecord(SPP_UUID) },
            {
                val method = device.javaClass.getMethod("createRfcommSocket", Int::class.javaPrimitiveType)
                method.invoke(device, 1) as BluetoothSocket
            }
        )

        var lastError: Throwable? = null
        for (factory in attempts) {
            var sock: BluetoothSocket? = null
            try {
                sock = factory()
                sock.connect()
                return sock
            } catch (e: Throwable) {
                lastError = e
                runCatching { sock?.close() }
            }
        }
        throw IllegalStateException(
            "Gagal terhubung ke printer Bluetooth (${device.name ?: device.address}). Pastikan printer menyala & berada dalam jangkauan. Detail: ${lastError?.message ?: "Connection failed"}",
            lastError
        )
    }

    private fun sendViaUsb(context: Context, deviceName: String, data: ByteArray) {
        val usbManager = context.getSystemService(Context.USB_SERVICE) as? UsbManager
            ?: throw IllegalStateException("USB Host tidak tersedia pada perangkat ini.")
        val device = usbManager.deviceList.values.firstOrNull { it.deviceName == deviceName }
            ?: usbManager.deviceList.values.firstOrNull()
            ?: throw IllegalStateException("Printer Thermal USB tidak terdeteksi. Pastikan kabel OTG & printer menyala.")

        if (!usbManager.hasPermission(device)) {
            requestUsbPermission(context, usbManager, device)
            throw IllegalStateException(
                "Meminta izin akses USB untuk printer ${device.productName ?: device.deviceName}. Ketuk Izinkan lalu tekan Cetak Struk kembali."
            )
        }

        if (device.interfaceCount == 0) {
            throw IllegalStateException("Interface USB pada printer tidak tersedia.")
        }
        val iface = (0 until device.interfaceCount).map { device.getInterface(it) }
            .firstOrNull { it.interfaceClass == UsbConstants.USB_CLASS_PRINTER }
            ?: device.getInterface(0)
        val endpoint = (0 until iface.endpointCount).map { iface.getEndpoint(it) }
            .firstOrNull { it.direction == UsbConstants.USB_DIR_OUT }
            ?: throw IllegalStateException("Endpoint output printer USB tidak ditemukan.")

        val conn = usbManager.openDevice(device)
            ?: throw IllegalStateException("Gagal membuka koneksi ke printer USB.")
        try {
            if (!conn.claimInterface(iface, true)) {
                throw IllegalStateException("Gagal mengklaim interface printer USB.")
            }
            val chunkSize = 4096
            var offset = 0
            while (offset < data.size) {
                val len = minOf(chunkSize, data.size - offset)
                val slice = data.copyOfRange(offset, offset + len)
                val transferred = conn.bulkTransfer(endpoint, slice, len, 5000)
                if (transferred < 0) {
                    throw IllegalStateException("Gagal mengirim data cetak ke printer USB (bulkTransfer error).")
                }
                offset += len
            }
        } finally {
            runCatching { conn.releaseInterface(iface) }
            runCatching { conn.close() }
        }
    }

    private fun requestUsbPermission(context: Context, usbManager: UsbManager, device: UsbDevice) {
        val intent = Intent(ACTION_USB_PERMISSION).apply {
            setPackage(context.packageName)
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_ALLOW_UNSAFE_IMPLICIT_INTENT
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                PendingIntent.FLAG_MUTABLE
            } else {
                0
            }
        val permissionIntent = PendingIntent.getBroadcast(context, 0, intent, flags)
        runCatching { usbManager.requestPermission(device, permissionIntent) }
    }

    internal fun sanitizeEscPosText(input: String): String {
        val normalized = input
            .replace("\u2014", "-")
            .replace("\u2013", "-")
            .replace("\u2022", "*")
            .replace("\u2018", "'")
            .replace("\u2019", "'")
            .replace("\u201C", "\"")
            .replace("\u201D", "\"")
        return buildString(normalized.length) {
            for (ch in normalized) {
                append(if (ch.code in 32..126) ch else ' ')
            }
        }
    }

    private fun wrapText(text: String, maxCols: Int): List<String> {
        val clean = sanitizeEscPosText(text).trim()
        if (clean.isEmpty()) return emptyList()
        if (clean.length <= maxCols) return listOf(clean)
        val lines = mutableListOf<String>()
        var remaining = clean
        while (remaining.length > maxCols) {
            val splitAt = remaining.lastIndexOf(' ', maxCols).takeIf { it > 0 } ?: maxCols
            lines.add(remaining.substring(0, splitAt).trimEnd())
            remaining = remaining.substring(splitAt).trimStart()
        }
        if (remaining.isNotEmpty()) lines.add(remaining)
        return lines
    }

    internal fun buildTextEscPosV1(
        transaction: TransactionRecord,
        settings: StoreSettings,
        context: Context? = null
    ): ByteArray {
        val cols = if (settings.kertasUkuran == "80mm") 48 else 32
        val sep = "-".repeat(cols)
        val out = ByteArrayOutputStream()

        fun cmd(vararg bytes: Int) {
            bytes.forEach { out.write(it) }
        }

        fun line(text: String = "") {
            val safe = sanitizeEscPosText(text)
            out.write((safe + "\n").toByteArray(Charsets.US_ASCII))
        }

        fun twoCol(left: String, right: String): String {
            val safeLeft = sanitizeEscPosText(left)
            val safeRight = sanitizeEscPosText(right)
            val maxLeft = (cols - safeRight.length - 1).coerceAtLeast(4)
            val l = safeLeft.take(maxLeft)
            val spaces = (cols - l.length - safeRight.length).coerceAtLeast(1)
            return l + " ".repeat(spaces) + safeRight
        }

        cmd(0x1B, 0x40) // ESC @ Initialize
        cmd(0x1B, 0x61, 0x01) // Center
        if (settings.tampilLogo && context != null) {
            val logoBmp = loadReceiptLogoBitmap(context, settings.logoUrl)
            if (logoBmp != null) {
                val logoBox = if (settings.kertasUkuran == "80mm") 112 else 88
                val scaled = scaleLogoBitmap(logoBmp, logoBox)
                writeCenteredRasterImageOnly(out, scaled)
                if (scaled !== logoBmp) scaled.recycle()
                logoBmp.recycle()
                cmd(0x1B, 0x61, 0x01) // Ensure center alignment after image
            }
        }
        cmd(0x1B, 0x45, 0x01) // Bold on
        cmd(0x1D, 0x21, 0x01) // Double height
        wrapText(settings.namaWarung.ifBlank { "KASIR KU" }, cols).forEach { line(it) }
        cmd(0x1D, 0x21, 0x00)
        cmd(0x1B, 0x45, 0x00)

        if (settings.tampilAlamat && settings.alamat.isNotBlank()) {
            wrapText(settings.alamat, cols).forEach { line(it) }
        }
        if (settings.tampilTelp && settings.noTelepon.isNotBlank()) {
            line("Telp: ${settings.noTelepon}")
        }
        line(sep)

        cmd(0x1B, 0x61, 0x00) // Left align
        line(twoCol("No: ${transaction.idTransaksi.takeLast(12)}", transaction.waktu))
        line(twoCol("Tgl: ${transaction.tanggal}", transaction.status))
        line("Karyawan: ${transaction.kasir}")
        val customer = transaction.parseCustomerName()
        if (customer.isNotBlank()) {
            wrapText("Pelanggan: $customer", cols).forEach { line(it) }
        }
        val customerNote = transaction.parseCustomerNote()
        if (customerNote.isNotBlank()) {
            wrapText("Ket: $customerNote", cols).forEach { line(it) }
        }
        val specialLabel = transaction.parseSpecialPriceLabel()
        if (specialLabel.isNotBlank() || transaction.metodePesanan.startsWith("Harga Khusus", ignoreCase = true)) {
            line(twoCol("Mode", transaction.metodePesanan.ifBlank { "Harga Khusus ($specialLabel)" }))
        }
        line(sep)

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
            cmd(0x1B, 0x45, 0x01)
            line("RINCIAN PER PEMESAN (${splits.size} Org)")
            cmd(0x1B, 0x45, 0x00)
            splits.forEachIndexed { idx, sp ->
                val header = if (splitMeta.paymentMode == "SINGLE") {
                    "${idx + 1}. ${sp.payerName}"
                } else {
                    "${idx + 1}. ${sp.payerName} [${sp.method}]"
                }
                cmd(0x1B, 0x45, 0x01)
                wrapText(header, cols).forEach { line(it) }
                cmd(0x1B, 0x45, 0x00)
                sp.items.forEach { spItem ->
                    val label = " ${spItem.displayQtyLabel} ${spItem.namaProduk}"
                    line(twoCol(label, Formatters.rupiah(spItem.subtotal)))
                }
                if (sp.discountShare > 0L || sp.serviceShare > 0L || sp.taxShare > 0L) {
                    line(twoCol(" Subtotal", Formatters.rupiah(sp.subtotalItems)))
                    if (sp.discountShare > 0L) line(twoCol(" Diskon", "-${Formatters.rupiah(sp.discountShare)}"))
                    if (sp.serviceShare > 0L) line(twoCol(" ${splitMeta.serviceLabel}", "+${Formatters.rupiah(sp.serviceShare)}"))
                    if (sp.taxShare > 0L) line(twoCol(" ${splitMeta.taxLabel}", "+${Formatters.rupiah(sp.taxShare)}"))
                }
                cmd(0x1B, 0x45, 0x01)
                line(twoCol(" Total ${sp.payerName}", Formatters.rupiah(sp.amount)))
                cmd(0x1B, 0x45, 0x00)
            }
            line(sep)

            val itemsSubTotal = splits.sumOf { it.subtotalItems }
            if (totalDiskon > 0L || splitMeta.serviceFee > 0L || splitMeta.taxAmount > 0L) {
                line(twoCol("Subtotal Item", Formatters.rupiah(itemsSubTotal)))
                if (totalDiskon > 0L) line(twoCol("Total Diskon", "-${Formatters.rupiah(totalDiskon)}"))
                if (splitMeta.serviceFee > 0L) line(twoCol(splitMeta.serviceLabel, "+${Formatters.rupiah(splitMeta.serviceFee)}"))
                if (splitMeta.taxAmount > 0L) line(twoCol("${splitMeta.taxLabel} (${splitMeta.taxPercent}%)", "+${Formatters.rupiah(splitMeta.taxAmount)}"))
            }
            cmd(0x1B, 0x45, 0x01)
            line(twoCol("GRAND TOTAL", Formatters.rupiah(transaction.totalHarga)))
            cmd(0x1B, 0x45, 0x00)
            line("Pembayaran:")
            if (splitMeta.paymentMode == "SINGLE") {
                line(twoCol(" ${transaction.metodeBayar}", Formatters.rupiah(transaction.bayar)))
                line(twoCol(" Kembali", Formatters.rupiah(transaction.kembalian)))
            } else {
                splits.forEach { sp ->
                    val right = if (sp.change > 0L) {
                        "${Formatters.rupiah(sp.paid)} (K:${Formatters.rupiah(sp.change)})"
                    } else {
                        Formatters.rupiah(sp.paid)
                    }
                    line(twoCol(" ${sp.payerName} [${sp.method}]", right))
                }
                line(twoCol(" Total Bayar", Formatters.rupiah(transaction.bayar)))
                line(twoCol(" Total Kembali", Formatters.rupiah(transaction.kembalian)))
            }
        } else {
            val parsedItems = transaction.parseItems()
            parsedItems.forEach { item ->
                wrapText(item.namaProduk, cols).forEach { line(it) }
                if (item.diskonPerUnit > 0L && item.hargaAsli > item.hargaJual) {
                    line(twoCol("  ${item.qty} ${item.satuan} x ${Formatters.rupiah(item.hargaAsli)}", Formatters.rupiah(item.hargaAsli * item.qty)))
                    line(twoCol("  Diskon (-${Formatters.rupiah(item.diskonPerUnit)}/ut)", "-${Formatters.rupiah(item.diskonSubtotal)}"))
                } else {
                    line(twoCol("  ${item.qty} ${item.satuan} x ${Formatters.rupiah(item.hargaJual)}", Formatters.rupiah(item.subtotal)))
                }
            }
            line(sep)

            val itemDisc = parsedItems.sumOf { it.diskonSubtotal }
            val promoDisc = tierDisc + voucherDisc + ptsDisc
            val subtotalBeforeAdj = (transaction.totalHarga + creditUsed + totalDiskon - splitMeta.serviceFee - splitMeta.taxAmount).coerceAtLeast(0L)
            if (totalDiskon > 0L || splitMeta.serviceFee > 0L || splitMeta.taxAmount > 0L || creditUsed > 0L) {
                line(twoCol("Subtotal", Formatters.rupiah(subtotalBeforeAdj)))
                if (promoDisc == 0L) {
                    if (totalDiskon > 0L) line(twoCol("Total Diskon", "-${Formatters.rupiah(totalDiskon)}"))
                } else {
                    if (itemDisc > 0L) line(twoCol("Diskon Produk", "-${Formatters.rupiah(itemDisc)}"))
                    if (tierDisc > 0L) line(twoCol("Diskon ${tierName.ifBlank { "Member" }}", "-${Formatters.rupiah(tierDisc)}"))
                    if (voucherDisc > 0L) line(twoCol("Voucher ($voucherCode)", "-${Formatters.rupiah(voucherDisc)}"))
                    if (ptsDisc > 0L) line(twoCol("Tukar $ptsRedeemed Poin", "-${Formatters.rupiah(ptsDisc)}"))
                }
                if (splitMeta.serviceFee > 0L) line(twoCol(splitMeta.serviceLabel, "+${Formatters.rupiah(splitMeta.serviceFee)}"))
                if (splitMeta.taxAmount > 0L) line(twoCol("${splitMeta.taxLabel} (${splitMeta.taxPercent}%)", "+${Formatters.rupiah(splitMeta.taxAmount)}"))
                if (creditUsed > 0L) line(twoCol("Saldo Kredit", "-${Formatters.rupiah(creditUsed)}"))
            }
            cmd(0x1B, 0x45, 0x01)
            line(twoCol("TOTAL", Formatters.rupiah(transaction.totalHarga)))
            cmd(0x1B, 0x45, 0x00)
            val payLabel = if (transaction.metodeBayar.isBlank() || transaction.metodeBayar == "-") {
                "Bayar"
            } else {
                "Bayar (${transaction.metodeBayar})"
            }
            line(twoCol(payLabel, Formatters.rupiah(transaction.bayar)))
            line(twoCol("Kembali", Formatters.rupiah(transaction.kembalian)))

            if (splits.isNotEmpty()) {
                line(sep)
                line("Bayar Terpisah (${splits.size} Org):")
                splits.forEach { sp ->
                    val label = if (sp.note.isNotBlank()) "${sp.payerName} (${sp.note})" else sp.payerName
                    wrapText("* $label [${sp.method}]", cols).forEach { line(it) }
                    line(twoCol("  Tagihan", Formatters.rupiah(sp.amount)))
                    line(twoCol("  Bayar/Kmb", "${Formatters.rupiah(sp.paid)}/${Formatters.rupiah(sp.change)}"))
                }
            }
        }
        if (ptsEarned > 0 || tierName.isNotBlank()) {
            line(sep)
            val loyaltyTxt = buildString {
                if (tierName.isNotBlank()) append("Member: $tierName")
                if (ptsEarned > 0) {
                    if (isNotEmpty()) append(" | ")
                    append("+$ptsEarned Poin")
                }
            }
            cmd(0x1B, 0x61, 0x01)
            line(loyaltyTxt)
            cmd(0x1B, 0x61, 0x00)
        }
        line(sep)

        cmd(0x1B, 0x61, 0x01)
        if (settings.catatanStruk.isNotBlank()) {
            wrapText(settings.catatanStruk, cols).forEach { line(it) }
        }
        RECEIPT_PROMO_FOOTER.lines().forEach { line(it) }
        line("")
        line("")
        line("")
        line("")
        cmd(0x1D, 0x56, 0x42, 0x02) // GS V B 2 - feed & partial cut

        return out.toByteArray()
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

    private fun scaleLogoBitmap(source: Bitmap, maxBoxPx: Int): Bitmap {
        val maxSide = maxOf(source.width, source.height).coerceAtLeast(1)
        val scale = maxBoxPx.toFloat() / maxSide.toFloat()
        val w = (source.width * scale).toInt().coerceAtLeast(1)
        val h = (source.height * scale).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, w, h, true)
    }

    internal fun buildRasterEscPosV2(
        transaction: TransactionRecord,
        settings: StoreSettings,
        context: Context? = null
    ): ByteArray {
        val widthPx = if (settings.kertasUkuran == "80mm") 576 else 384
        val logoBitmap = if (settings.tampilLogo && context != null) {
            loadReceiptLogoBitmap(context, settings.logoUrl)
        } else {
            null
        }
        val logoTargetSize = if (widthPx >= 576) 96 else 76
        val logoBlockHeight = if (logoBitmap != null) logoTargetSize + 24 else 0
        val items = transaction.parseItems()
        val splits = transaction.parseSplitPayments()
        val splitMeta = transaction.parseSplitOrderMeta()
        val hasItemizedSplit = splits.any {
            it.items.isNotEmpty() || it.discountShare > 0L || it.serviceShare > 0L || it.taxShare > 0L
        }
        val totalDiskon = transaction.parseTotalDiscount()
        val specialLabel = transaction.parseSpecialPriceLabel()
        val splitItemsTotalCount = splits.sumOf { it.items.size }
        val customer = transaction.parseCustomerName()
        val customerNote = transaction.parseCustomerNote()
        val hasAlamat = settings.tampilAlamat && settings.alamat.isNotBlank()
        val hasTelp = settings.tampilTelp && settings.noTelepon.isNotBlank()
        val hasCatatan = settings.catatanStruk.isNotBlank()

        val voucherCode = transaction.parseVoucherCode()
        val voucherDisc = transaction.parseVoucherDiscount()
        val tierName = transaction.parseMemberTierName()
        val tierDisc = transaction.parseMemberTierDiscount()
        val ptsRedeemed = transaction.parsePointsRedeemed()
        val ptsDisc = transaction.parsePointsDiscount()
        val creditUsed = transaction.parseCreditUsed()
        val ptsEarned = transaction.parsePointsEarned()

        // Hitung kebutuhan tinggi kanvas secara dinamis agar tidak pernah terpotong
        val maxHeightPx = (
            300 +
                logoBlockHeight +
                (if (hasAlamat) 32 else 0) +
                (if (hasTelp) 30 else 0) +
                (if (customer.isNotBlank()) 30 else 0) +
                (if (customerNote.isNotBlank()) 28 else 0) +
                (if (specialLabel.isNotBlank()) 30 else 0) +
                (if (totalDiskon > 0L) 110 else 0) +
                (if (creditUsed > 0L) 28 else 0) +
                (if (ptsEarned > 0 || tierName.isNotBlank()) 36 else 0) +
                (if (splitMeta.serviceFee > 0L) 28 else 0) +
                (if (splitMeta.taxAmount > 0L) 28 else 0) +
                (if (hasItemizedSplit) 0 else items.size.coerceAtLeast(1) * 76) +
                (if (splits.isNotEmpty()) 96 + splits.size * 140 + splitItemsTotalCount * 28 else 0) +
                (if (hasCatatan) 40 else 0) +
                240
            ).coerceAtLeast(520)

        val bmp = Bitmap.createBitmap(widthPx, maxHeightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp).apply { drawColor(Color.WHITE) }

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = if (widthPx >= 576) 32f else 26f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val centerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = if (widthPx >= 576) 22f else 19f
            textAlign = Paint.Align.CENTER
        }
        val leftPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = if (widthPx >= 576) 22f else 19f
            textAlign = Paint.Align.LEFT
        }
        val rightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = if (widthPx >= 576) 22f else 19f
            textAlign = Paint.Align.RIGHT
        }
        val boldLeftPaint = Paint(leftPaint).apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val boldRightPaint = Paint(rightPaint).apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val linePaint = Paint().apply {
            color = Color.BLACK
            strokeWidth = 2f
        }

        val cx = widthPx / 2f
        val maxTextChars = if (widthPx >= 576) 44 else 30
        var y = 36f
        if (logoBitmap != null) {
            val scaledLogo = scaleLogoBitmap(logoBitmap, logoTargetSize)
            val logoLeft = (widthPx - scaledLogo.width) / 2f
            canvas.drawBitmap(scaledLogo, logoLeft, 18f, null)
            y = 18f + scaledLogo.height + 28f
            if (scaledLogo !== logoBitmap) scaledLogo.recycle()
            logoBitmap.recycle()
        }
        canvas.drawText(settings.namaWarung.ifBlank { "KASIR KU" }.take(maxTextChars), cx, y, titlePaint)
        y += 28f
        if (hasAlamat) {
            canvas.drawText(settings.alamat.take(maxTextChars), cx, y, centerPaint)
            y += 24f
        }
        if (hasTelp) {
            canvas.drawText("Telp: ${settings.noTelepon}", cx, y, centerPaint)
            y += 24f
        }
        canvas.drawLine(8f, y, widthPx - 8f, y, linePaint)
        y += 26f

        canvas.drawText("No: ${transaction.idTransaksi.takeLast(12)}", 8f, y, leftPaint)
        canvas.drawText("${transaction.tanggal} ${transaction.waktu}", widthPx - 8f, y, rightPaint)
        y += 24f
        canvas.drawText("Karyawan: ${transaction.kasir}", 8f, y, leftPaint)
        canvas.drawText(transaction.status, widthPx - 8f, y, rightPaint)
        y += 24f
        if (customer.isNotBlank()) {
            canvas.drawText("Pelanggan: ${customer.take(maxTextChars - 10)}", 8f, y, leftPaint)
            y += 24f
        }
        if (customerNote.isNotBlank()) {
            canvas.drawText("Ket: ${customerNote.take(maxTextChars - 5)}", 8f, y, leftPaint)
            y += 24f
        }
        if (specialLabel.isNotBlank() || transaction.metodePesanan.startsWith("Harga Khusus", ignoreCase = true)) {
            canvas.drawText("Mode: ${transaction.metodePesanan.take(maxTextChars - 6)}", 8f, y, boldLeftPaint)
            y += 24f
        }
        canvas.drawLine(8f, y, widthPx - 8f, y, linePaint)
        y += 26f

        if (hasItemizedSplit) {
            canvas.drawText("RINCIAN PER PEMESAN (${splits.size} Org)", 8f, y, boldLeftPaint)
            y += 26f
            splits.forEachIndexed { idx, sp ->
                val hdr = if (splitMeta.paymentMode == "SINGLE") {
                    "${idx + 1}. ${sp.payerName}"
                } else {
                    "${idx + 1}. ${sp.payerName} [${sp.method}]"
                }
                canvas.drawText(hdr.take(maxTextChars), 8f, y, boldLeftPaint)
                y += 22f
                sp.items.forEach { spItem ->
                    val label = " ${spItem.displayQtyLabel} ${spItem.namaProduk}".take(maxTextChars - 12)
                    canvas.drawText(label, 12f, y, leftPaint)
                    canvas.drawText(Formatters.rupiah(spItem.subtotal), widthPx - 8f, y, rightPaint)
                    y += 22f
                }
                if (sp.discountShare > 0L || sp.serviceShare > 0L || sp.taxShare > 0L) {
                    canvas.drawText(" Subtotal", 12f, y, leftPaint)
                    canvas.drawText(Formatters.rupiah(sp.subtotalItems), widthPx - 8f, y, rightPaint)
                    y += 20f
                    if (sp.discountShare > 0L) {
                        canvas.drawText(" Diskon", 12f, y, leftPaint)
                        canvas.drawText("-${Formatters.rupiah(sp.discountShare)}", widthPx - 8f, y, rightPaint)
                        y += 20f
                    }
                    if (sp.serviceShare > 0L) {
                        canvas.drawText(" ${splitMeta.serviceLabel}", 12f, y, leftPaint)
                        canvas.drawText("+${Formatters.rupiah(sp.serviceShare)}", widthPx - 8f, y, rightPaint)
                        y += 20f
                    }
                    if (sp.taxShare > 0L) {
                        canvas.drawText(" ${splitMeta.taxLabel}", 12f, y, leftPaint)
                        canvas.drawText("+${Formatters.rupiah(sp.taxShare)}", widthPx - 8f, y, rightPaint)
                        y += 20f
                    }
                }
                canvas.drawText(" Total ${sp.payerName}".take(maxTextChars - 12), 12f, y, boldLeftPaint)
                canvas.drawText(Formatters.rupiah(sp.amount), widthPx - 8f, y, boldRightPaint)
                y += 26f
            }

            canvas.drawLine(8f, y, widthPx - 8f, y, linePaint)
            y += 26f
            val itemsSubTotal = splits.sumOf { it.subtotalItems }
            if (totalDiskon > 0L || splitMeta.serviceFee > 0L || splitMeta.taxAmount > 0L) {
                canvas.drawText("Subtotal Item", 8f, y, leftPaint)
                canvas.drawText(Formatters.rupiah(itemsSubTotal), widthPx - 8f, y, rightPaint)
                y += 22f
                if (totalDiskon > 0L) {
                    canvas.drawText("Total Diskon", 8f, y, leftPaint)
                    canvas.drawText("-${Formatters.rupiah(totalDiskon)}", widthPx - 8f, y, rightPaint)
                    y += 22f
                }
                if (splitMeta.serviceFee > 0L) {
                    canvas.drawText(splitMeta.serviceLabel.take(maxTextChars - 12), 8f, y, leftPaint)
                    canvas.drawText("+${Formatters.rupiah(splitMeta.serviceFee)}", widthPx - 8f, y, rightPaint)
                    y += 22f
                }
                if (splitMeta.taxAmount > 0L) {
                    canvas.drawText("${splitMeta.taxLabel} (${splitMeta.taxPercent}%)".take(maxTextChars - 12), 8f, y, leftPaint)
                    canvas.drawText("+${Formatters.rupiah(splitMeta.taxAmount)}", widthPx - 8f, y, rightPaint)
                    y += 22f
                }
            }
            canvas.drawText("GRAND TOTAL", 8f, y, boldLeftPaint)
            canvas.drawText(Formatters.rupiah(transaction.totalHarga), widthPx - 8f, y, boldRightPaint)
            y += 26f
            canvas.drawText("Pembayaran:", 8f, y, boldLeftPaint)
            y += 22f
            if (splitMeta.paymentMode == "SINGLE") {
                canvas.drawText(" ${transaction.metodeBayar}", 12f, y, leftPaint)
                canvas.drawText(Formatters.rupiah(transaction.bayar), widthPx - 8f, y, rightPaint)
                y += 22f
                canvas.drawText(" Kembali", 12f, y, leftPaint)
                canvas.drawText(Formatters.rupiah(transaction.kembalian), widthPx - 8f, y, rightPaint)
                y += 22f
            } else {
                splits.forEach { sp ->
                    canvas.drawText(" ${sp.payerName} [${sp.method}]".take(maxTextChars - 14), 12f, y, leftPaint)
                    canvas.drawText(Formatters.rupiah(sp.paid), widthPx - 8f, y, rightPaint)
                    y += 22f
                }
                canvas.drawText(" Total Bayar", 12f, y, boldLeftPaint)
                canvas.drawText(Formatters.rupiah(transaction.bayar), widthPx - 8f, y, rightPaint)
                y += 22f
                canvas.drawText(" Total Kembali", 12f, y, leftPaint)
                canvas.drawText(Formatters.rupiah(transaction.kembalian), widthPx - 8f, y, rightPaint)
                y += 22f
            }
        } else {
            items.forEach { item ->
                canvas.drawText(item.namaProduk.take(maxTextChars), 8f, y, boldLeftPaint)
                y += 24f
                if (item.diskonPerUnit > 0L && item.hargaAsli > item.hargaJual) {
                    canvas.drawText("${item.qty} ${item.satuan} x ${Formatters.rupiah(item.hargaAsli)}", 16f, y, leftPaint)
                    canvas.drawText(Formatters.rupiah(item.hargaAsli * item.qty), widthPx - 8f, y, rightPaint)
                    y += 22f
                    canvas.drawText("Diskon (-${Formatters.rupiah(item.diskonPerUnit)})", 16f, y, leftPaint)
                    canvas.drawText("-${Formatters.rupiah(item.diskonSubtotal)}", widthPx - 8f, y, rightPaint)
                    y += 26f
                } else {
                    canvas.drawText("${item.qty} ${item.satuan} x ${Formatters.rupiah(item.hargaJual)}", 16f, y, leftPaint)
                    canvas.drawText(Formatters.rupiah(item.subtotal), widthPx - 8f, y, rightPaint)
                    y += 26f
                }
            }

            canvas.drawLine(8f, y, widthPx - 8f, y, linePaint)
            y += 28f
            val itemDisc = items.sumOf { it.diskonSubtotal }
            val promoDisc = tierDisc + voucherDisc + ptsDisc
            val subtotalBeforeAdj = (transaction.totalHarga + creditUsed + totalDiskon - splitMeta.serviceFee - splitMeta.taxAmount).coerceAtLeast(0L)
            if (totalDiskon > 0L || splitMeta.serviceFee > 0L || splitMeta.taxAmount > 0L || creditUsed > 0L) {
                canvas.drawText("Subtotal", 8f, y, leftPaint)
                canvas.drawText(Formatters.rupiah(subtotalBeforeAdj), widthPx - 8f, y, rightPaint)
                y += 24f
                if (promoDisc == 0L) {
                    if (totalDiskon > 0L) {
                        canvas.drawText("Total Diskon", 8f, y, leftPaint)
                        canvas.drawText("-${Formatters.rupiah(totalDiskon)}", widthPx - 8f, y, rightPaint)
                        y += 24f
                    }
                } else {
                    if (itemDisc > 0L) {
                        canvas.drawText("Diskon Produk", 8f, y, leftPaint)
                        canvas.drawText("-${Formatters.rupiah(itemDisc)}", widthPx - 8f, y, rightPaint)
                        y += 24f
                    }
                    if (tierDisc > 0L) {
                        canvas.drawText("Diskon ${tierName.ifBlank { "Member" }}".take(maxTextChars - 12), 8f, y, leftPaint)
                        canvas.drawText("-${Formatters.rupiah(tierDisc)}", widthPx - 8f, y, rightPaint)
                        y += 24f
                    }
                    if (voucherDisc > 0L) {
                        canvas.drawText("Voucher ($voucherCode)".take(maxTextChars - 12), 8f, y, leftPaint)
                        canvas.drawText("-${Formatters.rupiah(voucherDisc)}", widthPx - 8f, y, rightPaint)
                        y += 24f
                    }
                    if (ptsDisc > 0L) {
                        canvas.drawText("Tukar $ptsRedeemed Poin".take(maxTextChars - 12), 8f, y, leftPaint)
                        canvas.drawText("-${Formatters.rupiah(ptsDisc)}", widthPx - 8f, y, rightPaint)
                        y += 24f
                    }
                }
                if (splitMeta.serviceFee > 0L) {
                    canvas.drawText(splitMeta.serviceLabel.take(maxTextChars - 12), 8f, y, leftPaint)
                    canvas.drawText("+${Formatters.rupiah(splitMeta.serviceFee)}", widthPx - 8f, y, rightPaint)
                    y += 24f
                }
                if (splitMeta.taxAmount > 0L) {
                    canvas.drawText("${splitMeta.taxLabel} (${splitMeta.taxPercent}%)".take(maxTextChars - 12), 8f, y, leftPaint)
                    canvas.drawText("+${Formatters.rupiah(splitMeta.taxAmount)}", widthPx - 8f, y, rightPaint)
                    y += 24f
                }
                if (creditUsed > 0L) {
                    canvas.drawText("Saldo Kredit", 8f, y, leftPaint)
                    canvas.drawText("-${Formatters.rupiah(creditUsed)}", widthPx - 8f, y, rightPaint)
                    y += 24f
                }
            }
            canvas.drawText("TOTAL", 8f, y, boldLeftPaint)
            canvas.drawText(Formatters.rupiah(transaction.totalHarga), widthPx - 8f, y, boldRightPaint)
            y += 24f
            canvas.drawText("Bayar (${transaction.metodeBayar})", 8f, y, leftPaint)
            canvas.drawText(Formatters.rupiah(transaction.bayar), widthPx - 8f, y, rightPaint)
            y += 24f
            canvas.drawText("Kembalian", 8f, y, leftPaint)
            canvas.drawText(Formatters.rupiah(transaction.kembalian), widthPx - 8f, y, rightPaint)
            y += 22f
            if (splits.isNotEmpty()) {
                canvas.drawLine(8f, y, widthPx - 8f, y, linePaint)
                y += 24f
                canvas.drawText("Bayar Terpisah (${splits.size} Org):", 8f, y, boldLeftPaint)
                y += 24f
                splits.forEach { sp ->
                    val label = if (sp.note.isNotBlank()) "${sp.payerName} (${sp.note})" else sp.payerName
                    canvas.drawText("${label.take(maxTextChars - 12)} [${sp.method}]", 8f, y, leftPaint)
                    canvas.drawText(Formatters.rupiah(sp.amount), widthPx - 8f, y, rightPaint)
                    y += 22f
                    canvas.drawText("  Bayar ${Formatters.rupiah(sp.paid)}", 12f, y, leftPaint)
                    canvas.drawText("Kmb ${Formatters.rupiah(sp.change)}", widthPx - 8f, y, rightPaint)
                    y += 24f
                }
            }
        }
        if (ptsEarned > 0 || tierName.isNotBlank()) {
            canvas.drawLine(8f, y, widthPx - 8f, y, linePaint)
            y += 24f
            val loyaltyTxt = buildString {
                if (tierName.isNotBlank()) append("Member: $tierName")
                if (ptsEarned > 0) {
                    if (isNotEmpty()) append(" • ")
                    append("+$ptsEarned Poin")
                }
            }
            canvas.drawText(loyaltyTxt.take(maxTextChars), cx, y, centerPaint)
            y += 22f
        }
        canvas.drawLine(8f, y, widthPx - 8f, y, linePaint)
        y += 28f
        if (hasCatatan) {
            canvas.drawText(settings.catatanStruk.take(maxTextChars), cx, y, centerPaint)
            y += 26f
        }
        RECEIPT_PROMO_FOOTER.lines().forEach { footerLine ->
            canvas.drawText(footerLine, cx, y, centerPaint)
            y += 24f
        }

        val finalHeight = (y + 24f).toInt().coerceIn(1, bmp.height)
        val cropped = Bitmap.createBitmap(bmp, 0, 0, widthPx, finalHeight)
        bmp.recycle()
        return try {
            encodeRasterBitmapCommand(cropped)
        } finally {
            cropped.recycle()
        }
    }

    private fun encodeRasterBitmapCommand(bitmap: Bitmap): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(byteArrayOf(0x1B, 0x40)) // ESC @
        val widthBytes = (bitmap.width + 7) / 8
        val totalHeight = bitmap.height

        // Cetak dalam pita horizontal (<= 128 baris) agar buffer printer 58mm/80mm tidak meluap
        var startY = 0
        while (startY < totalHeight) {
            val bandHeight = minOf(RASTER_MAX_BAND_HEIGHT, totalHeight - startY)
            // GS v 0 m xL xH yL yH
            out.write(
                byteArrayOf(
                    0x1D, 0x76, 0x30, 0x00,
                    (widthBytes and 0xFF).toByte(),
                    ((widthBytes shr 8) and 0xFF).toByte(),
                    (bandHeight and 0xFF).toByte(),
                    ((bandHeight shr 8) and 0xFF).toByte()
                )
            )

            for (y in startY until (startY + bandHeight)) {
                for (byteIdx in 0 until widthBytes) {
                    var b = 0
                    for (bit in 0 until 8) {
                        val x = byteIdx * 8 + bit
                        if (x < bitmap.width) {
                            val pixel = bitmap.getPixel(x, y)
                            val lum = (Color.red(pixel) * 299 + Color.green(pixel) * 587 + Color.blue(pixel) * 114) / 1000
                            if (lum < 128) {
                                b = b or (1 shl (7 - bit))
                            }
                        }
                    }
                    out.write(b)
                }
            }
            startY += bandHeight
        }

        out.write(byteArrayOf(0x0A, 0x0A, 0x0A, 0x0A, 0x1D, 0x56, 0x42, 0x02))
        return out.toByteArray()
    }

    private fun writeCenteredRasterImageOnly(out: ByteArrayOutputStream, bitmap: Bitmap) {
        val widthBytes = (bitmap.width + 7) / 8
        val totalHeight = bitmap.height
        out.write(
            byteArrayOf(
                0x1D, 0x76, 0x30, 0x00,
                (widthBytes and 0xFF).toByte(),
                ((widthBytes shr 8) and 0xFF).toByte(),
                (totalHeight and 0xFF).toByte(),
                ((totalHeight shr 8) and 0xFF).toByte()
            )
        )
        for (y in 0 until totalHeight) {
            for (byteIdx in 0 until widthBytes) {
                var b = 0
                for (bit in 0 until 8) {
                    val x = byteIdx * 8 + bit
                    if (x < bitmap.width) {
                        val pixel = bitmap.getPixel(x, y)
                        val alpha = Color.alpha(pixel)
                        if (alpha >= 128) {
                            val lum = (Color.red(pixel) * 299 + Color.green(pixel) * 587 + Color.blue(pixel) * 114) / 1000
                            if (lum < 140) {
                                b = b or (1 shl (7 - bit))
                            }
                        }
                    }
                }
                out.write(b)
            }
        }
        out.write(0x0A)
    }
}
