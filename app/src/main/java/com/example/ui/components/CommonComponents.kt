package com.example.ui.components

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.MotionEvent
import android.view.ViewGroup
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Loop
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Store
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.domain.model.CashFlowRecord
import com.example.domain.model.PhoneNormalizer
import com.example.domain.model.RECEIPT_PROMO_FOOTER
import com.example.domain.model.ScannerSettings
import com.example.domain.model.StoreSettings
import com.example.domain.model.TransactionRecord
import com.example.sync.SyncStatus
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DangerRedContainer
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PrimaryBlueContainer
import com.example.ui.theme.PrimaryBlueDark
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SlateBackground
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateSurfaceVariant
import com.example.ui.theme.SlateTextMuted
import com.example.ui.theme.SlateTextPrimary
import com.example.ui.theme.SlateTextSecondary
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SuccessGreenContainer
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberContainer
import com.example.util.EscPosPrinterManager
import com.example.util.Formatters
import com.example.util.WhatsAppManager
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

@Composable
fun BusyOverlayDialog(isBusy: Boolean, message: String) {
    if (!isBusy) return
    Dialog(onDismissRequest = {}) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = PureWhite,
            tonalElevation = 8.dp,
            shadowElevation = 12.dp,
            border = BorderStroke(1.dp, SlateBorder.copy(alpha = 0.85f)),
            modifier = Modifier.widthIn(min = 210.dp, max = 280.dp)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    shape = CircleShape,
                    color = PrimaryBlueContainer.copy(alpha = 0.5f),
                    modifier = Modifier.size(60.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(
                            color = PrimaryBlue,
                            strokeWidth = 3.dp,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    text = message.ifBlank { "Memproses..." },
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = SlateTextPrimary,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
fun UserAvatar(
    fotoUrl: String,
    name: String,
    sizeDp: Int = 44
) {
    if (fotoUrl.isNotBlank()) {
        AsyncImage(
            model = fotoUrl,
            contentDescription = "Foto profil $name",
            modifier = Modifier
                .size(sizeDp.dp)
                .clip(CircleShape)
                .border(1.5.dp, SlateBorder, CircleShape),
            contentScale = ContentScale.Crop
        )
    } else {
        val initials = name.trim().split(" ")
            .mapNotNull { it.firstOrNull()?.uppercaseChar() }
            .take(2)
            .joinToString("")
            .ifEmpty { "K" }
        Box(
            modifier = Modifier
                .size(sizeDp.dp)
                .clip(CircleShape)
                .background(PrimaryBlueContainer),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = initials,
                color = PrimaryBlue,
                fontWeight = FontWeight.Bold,
                fontSize = (sizeDp * 0.36).sp
            )
        }
    }
}

@Composable
fun ProductThumbnail(
    fotoUrl: String,
    name: String,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(12.dp)
    val cleanUrl = fotoUrl.trim()
    if (cleanUrl.isNotBlank()) {
        val dataUriBitmap = remember(cleanUrl) { decodeImageDataUriBitmap(cleanUrl) }
        if (dataUriBitmap != null) {
            Image(
                bitmap = dataUriBitmap,
                contentDescription = "Foto produk $name",
                modifier = modifier
                    .clip(shape)
                    .background(SlateSurfaceVariant)
                    .border(1.dp, SlateBorder.copy(alpha = 0.7f), shape),
                contentScale = ContentScale.Crop
            )
        } else {
            val modelData: Any = when {
                cleanUrl.startsWith("/") -> File(cleanUrl)
                cleanUrl.startsWith("file://", ignoreCase = true) -> {
                    Uri.parse(cleanUrl).path?.let { File(it) } ?: cleanUrl
                }
                else -> cleanUrl
            }
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(modelData)
                    .crossfade(true)
                    .build(),
                contentDescription = "Foto produk $name",
                placeholder = painterResource(R.drawable.logo_kasir_ku),
                error = painterResource(R.drawable.logo_kasir_ku),
                fallback = painterResource(R.drawable.logo_kasir_ku),
                modifier = modifier
                    .clip(shape)
                    .background(SlateSurfaceVariant)
                    .border(1.dp, SlateBorder.copy(alpha = 0.7f), shape),
                contentScale = ContentScale.Crop
            )
        }
    } else {
        val initials = name.trim().split(" ")
            .mapNotNull { it.firstOrNull()?.uppercaseChar() }
            .take(2)
            .joinToString("")
            .ifEmpty { "KU" }
        Box(
            modifier = modifier
                .clip(shape)
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            PrimaryBlueContainer.copy(alpha = 0.9f),
                            PureWhite
                        )
                    )
                )
                .border(1.dp, SlateBorder.copy(alpha = 0.75f), shape),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Store,
                    contentDescription = name,
                    tint = PrimaryBlueDark.copy(alpha = 0.75f),
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = initials,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = PrimaryBlue
                )
            }
        }
    }
}

/**
 * BottomSheet Pemasukan / Pengeluaran Kas dengan urutan input persis sesuai spesifikasi:
 * 1. Tunai / Non-Tunai
 * 2. Input Nominal (Rp)
 * 3. Pilih Kas Masuk / Kas Keluar
 * 4. DatePicker Tanggal
 * 5. TimePicker Waktu
 * 6. Keterangan
 * 7. Tombol Simpan
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CashFlowBottomSheet(
    initialType: String = "Masuk",
    onDismiss: () -> Unit,
    onSave: (metode: String, nominal: Long, jenis: String, tanggal: String, waktu: String, keterangan: String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var metode by remember { mutableStateOf("Tunai") }
    var nominalText by remember { mutableStateOf("") }
    var jenis by remember(initialType) {
        mutableStateOf(if (initialType.equals("Keluar", ignoreCase = true)) "Keluar" else "Masuk")
    }
    var tanggal by remember { mutableStateOf(Formatters.todayDate()) }
    var waktu by remember { mutableStateOf(Formatters.currentTime()) }
    var keterangan by remember { mutableStateOf("") }

    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = PureWhite
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Catat Pemasukan / Pengeluaran",
                style = MaterialTheme.typography.headlineSmall,
                color = SlateTextPrimary
            )

            // 1. Pilih Tunai / Non-Tunai
            Text("1. Metode Pembayaran", style = MaterialTheme.typography.titleSmall, color = SlateTextSecondary)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf("Tunai", "Non-Tunai").forEach { option ->
                    FilterChip(
                        selected = metode == option,
                        onClick = { metode = option },
                        label = { Text(option) },
                        modifier = Modifier.testTag("cashflow_method_${option.lowercase()}"),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PrimaryBlueContainer,
                            selectedLabelColor = PrimaryBlue
                        )
                    )
                }
            }

            // 2. Input Nominal (Rp)
            Text("2. Nominal (Rp)", style = MaterialTheme.typography.titleSmall, color = SlateTextSecondary)
            OutlinedTextField(
                value = nominalText,
                onValueChange = { nominalText = it.filter { ch -> ch.isDigit() } },
                label = { Text("Nominal Rp") },
                prefix = { Text("Rp ") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("cashflow_nominal_input"),
                shape = RoundedCornerShape(12.dp)
            )

            // 3. Pilih Kas Masuk / Kas Keluar
            Text("3. Jenis Transaksi Kas", style = MaterialTheme.typography.titleSmall, color = SlateTextSecondary)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FilterChip(
                    selected = jenis == "Masuk",
                    onClick = { jenis = "Masuk" },
                    label = { Text("Kas Masuk") },
                    modifier = Modifier.testTag("cashflow_type_in"),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = SuccessGreenContainer,
                        selectedLabelColor = SuccessGreen
                    )
                )
                FilterChip(
                    selected = jenis == "Keluar",
                    onClick = { jenis = "Keluar" },
                    label = { Text("Kas Keluar") },
                    modifier = Modifier.testTag("cashflow_type_out"),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = DangerRedContainer,
                        selectedLabelColor = DangerRed
                    )
                )
            }

            // 4 & 5. DatePicker & TimePicker
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("4. Tanggal", style = MaterialTheme.typography.titleSmall, color = SlateTextSecondary)
                    Spacer(Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = { showDatePicker = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("cashflow_date_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.CalendarToday, contentDescription = "Pilih tanggal", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(tanggal, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("5. Waktu", style = MaterialTheme.typography.titleSmall, color = SlateTextSecondary)
                    Spacer(Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = { showTimePicker = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("cashflow_time_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.AccessTime, contentDescription = "Pilih waktu", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(waktu)
                    }
                }
            }

            // 6. Keterangan
            Text("6. Keterangan", style = MaterialTheme.typography.titleSmall, color = SlateTextSecondary)
            OutlinedTextField(
                value = keterangan,
                onValueChange = { keterangan = it },
                label = { Text("Keterangan transaksi") },
                placeholder = { Text("Misal: Tambah modal laci / Beli plastik") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("cashflow_note_input"),
                shape = RoundedCornerShape(12.dp),
                maxLines = 2
            )

            // 7. Tombol Simpan
            Button(
                onClick = {
                    val amount = nominalText.toLongOrNull() ?: 0L
                    onSave(metode, amount, jenis, tanggal, waktu, keterangan)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("cashflow_save_button"),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (jenis == "Masuk") SuccessGreen else PrimaryBlue
                )
            ) {
                Text("Simpan Catatan Kas", fontWeight = FontWeight.SemiBold)
            }
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = System.currentTimeMillis())
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            tanggal = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(millis))
                        }
                        showDatePicker = false
                    }
                ) { Text("Pilih") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Batal") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showTimePicker) {
        val parts = waktu.split(":")
        val timeState = rememberTimePickerState(
            initialHour = parts.getOrNull(0)?.toIntOrNull() ?: 9,
            initialMinute = parts.getOrNull(1)?.toIntOrNull() ?: 0,
            is24Hour = true
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text("Pilih Waktu") },
            text = { TimePicker(state = timeState) },
            confirmButton = {
                TextButton(
                    onClick = {
                        waktu = String.format(Locale.US, "%02d:%02d", timeState.hour, timeState.minute)
                        showTimePicker = false
                    }
                ) { Text("Pilih") }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) { Text("Batal") }
            }
        )
    }
}

/**
 * Luxury Thermal Receipt Preview Dialog (58mm / 80mm simulation + Print action)
 */
@Composable
fun ReceiptPreviewDialog(
    transaction: TransactionRecord,
    settings: StoreSettings,
    onDismiss: () -> Unit,
    onPrintClick: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val is80mm = settings.kertasUkuran == "80mm"
    var waPhone by remember(transaction.idTransaksi) {
        mutableStateOf(transaction.parseCustomerPhone())
    }
    var waStatusMsg by remember { mutableStateOf<String?>(null) }

    val printBtPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { granted ->
        if (granted.values.all { it }) {
            onPrintClick?.invoke()
        } else {
            waStatusMsg = "Izin Bluetooth diperlukan untuk mencetak struk."
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = SlateBackground),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Pratinjau Struk (${settings.kertasUkuran})", style = MaterialTheme.typography.titleMedium)
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Tutup")
                    }
                }

                Spacer(Modifier.height(8.dp))

                // Paper card
                Surface(
                    color = PureWhite,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, SlateBorder),
                    shadowElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth(if (is80mm) 1f else 0.88f)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        if (settings.tampilLogo) {
                            val cleanLogo = settings.logoUrl.trim()
                            if (cleanLogo.isNotBlank()) {
                                val logoModel: Any = when {
                                    cleanLogo.startsWith("/") -> File(cleanLogo)
                                    cleanLogo.startsWith("file://", ignoreCase = true) -> {
                                        Uri.parse(cleanLogo).path?.let { File(it) } ?: cleanLogo
                                    }
                                    else -> cleanLogo
                                }
                                AsyncImage(
                                    model = ImageRequest.Builder(LocalContext.current)
                                        .data(logoModel)
                                        .crossfade(true)
                                        .build(),
                                    contentDescription = "Logo Toko",
                                    placeholder = painterResource(R.drawable.logo_kasir_ku),
                                    error = painterResource(R.drawable.logo_kasir_ku),
                                    fallback = painterResource(R.drawable.logo_kasir_ku),
                                    modifier = Modifier
                                        .widthIn(max = 140.dp)
                                        .heightIn(max = 68.dp)
                                        .clip(RoundedCornerShape(10.dp)),
                                    contentScale = ContentScale.Fit
                                )
                            } else {
                                Image(
                                    painter = painterResource(R.drawable.logo_kasir_ku),
                                    contentDescription = "Logo Kasir KU",
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(RoundedCornerShape(10.dp)),
                                    contentScale = ContentScale.Fit
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                        }

                        Text(
                            text = settings.namaWarung.ifBlank { "KASIR KU" },
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = SlateTextPrimary,
                            textAlign = TextAlign.Center
                        )
                        if (settings.tampilAlamat && settings.alamat.isNotBlank()) {
                            Text(
                                text = settings.alamat,
                                fontSize = 11.sp,
                                color = SlateTextSecondary,
                                textAlign = TextAlign.Center
                            )
                        }
                        if (settings.tampilTelp && settings.noTelepon.isNotBlank()) {
                            Text(
                                text = "Telp: ${settings.noTelepon}",
                                fontSize = 11.sp,
                                color = SlateTextSecondary,
                                textAlign = TextAlign.Center
                            )
                        }

                        Spacer(Modifier.height(8.dp))
                        DashedDivider()
                        Spacer(Modifier.height(8.dp))

                        ReceiptLine("No. Trx", transaction.idTransaksi.takeLast(14))
                        ReceiptLine("Tanggal", "${transaction.tanggal} ${transaction.waktu}")
                        ReceiptLine("Karyawan", transaction.kasir)
                        val customer = transaction.parseCustomerName()
                        if (customer.isNotBlank()) {
                            ReceiptLine("Pelanggan", customer)
                        }
                        val customerNote = transaction.parseCustomerNote()
                        if (customerNote.isNotBlank()) {
                            ReceiptLine("Keterangan", customerNote)
                        }
                        val specialLabel = transaction.parseSpecialPriceLabel()
                        if (specialLabel.isNotBlank() || transaction.metodePesanan.startsWith("Harga Khusus", ignoreCase = true)) {
                            ReceiptLine("Mode Harga", transaction.metodePesanan)
                        }
                        ReceiptLine("Status", transaction.status)

                        Spacer(Modifier.height(8.dp))
                        DashedDivider()
                        Spacer(Modifier.height(8.dp))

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
                            Text(
                                text = "RINCIAN PER PEMESAN (${splits.size} Orang)",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                color = PrimaryBlue,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(6.dp))

                            splits.forEachIndexed { idx, sp ->
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(SlateBackground.copy(alpha = 0.65f))
                                        .padding(horizontal = 8.dp, vertical = 6.dp)
                                ) {
                                    ReceiptLine(
                                        left = "${idx + 1}. ${sp.payerName}",
                                        right = if (splitMeta.paymentMode == "SINGLE") "" else "[${sp.method}]",
                                        bold = true
                                    )
                                    sp.items.forEach { spItem ->
                                        ReceiptLine(
                                            left = "  ${spItem.displayQtyLabel} ${spItem.namaProduk}",
                                            right = Formatters.rupiah(spItem.subtotal)
                                        )
                                    }
                                    if (sp.discountShare > 0L || sp.serviceShare > 0L || sp.taxShare > 0L) {
                                        ReceiptLine("  Subtotal", Formatters.rupiah(sp.subtotalItems))
                                        if (sp.discountShare > 0L) {
                                            ReceiptLine("  Diskon", "-${Formatters.rupiah(sp.discountShare)}")
                                        }
                                        if (sp.serviceShare > 0L) {
                                            ReceiptLine("  ${splitMeta.serviceLabel}", "+${Formatters.rupiah(sp.serviceShare)}")
                                        }
                                        if (sp.taxShare > 0L) {
                                            ReceiptLine("  ${splitMeta.taxLabel}", "+${Formatters.rupiah(sp.taxShare)}")
                                        }
                                    }
                                    ReceiptLine(
                                        left = "  Total ${sp.payerName}",
                                        right = Formatters.rupiah(sp.amount),
                                        bold = true
                                    )
                                }
                                if (idx < splits.lastIndex) Spacer(Modifier.height(6.dp))
                            }

                            Spacer(Modifier.height(6.dp))
                            DashedDivider()
                            Spacer(Modifier.height(8.dp))

                            val itemsSubTotal = splits.sumOf { it.subtotalItems }
                            if (totalDiskon > 0L || splitMeta.serviceFee > 0L || splitMeta.taxAmount > 0L) {
                                ReceiptLine("Subtotal Item", Formatters.rupiah(itemsSubTotal))
                                if (totalDiskon > 0L) {
                                    ReceiptLine("Total Diskon", "-${Formatters.rupiah(totalDiskon)}")
                                }
                                if (splitMeta.serviceFee > 0L) {
                                    ReceiptLine(splitMeta.serviceLabel, "+${Formatters.rupiah(splitMeta.serviceFee)}")
                                }
                                if (splitMeta.taxAmount > 0L) {
                                    ReceiptLine("${splitMeta.taxLabel} (${splitMeta.taxPercent}%)", "+${Formatters.rupiah(splitMeta.taxAmount)}")
                                }
                            }
                            ReceiptLine("GRAND TOTAL", Formatters.rupiah(transaction.totalHarga), bold = true)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "RINCIAN PEMBAYARAN",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                color = SlateTextSecondary,
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (splitMeta.paymentMode == "SINGLE") {
                                ReceiptLine("Metode (${transaction.metodeBayar})", Formatters.rupiah(transaction.bayar))
                                ReceiptLine("Kembalian", Formatters.rupiah(transaction.kembalian))
                            } else {
                                splits.forEach { sp ->
                                    val detail = if (sp.change > 0L) {
                                        "${Formatters.rupiah(sp.paid)} (Kmb ${Formatters.rupiah(sp.change)})"
                                    } else {
                                        Formatters.rupiah(sp.paid)
                                    }
                                    ReceiptLine("• ${sp.payerName} [${sp.method}]", detail)
                                }
                                ReceiptLine("Total Dibayar", Formatters.rupiah(transaction.bayar), bold = true)
                                ReceiptLine("Total Kembali", Formatters.rupiah(transaction.kembalian))
                            }
                        } else {
                            val parsedItems = transaction.parseItems()
                            parsedItems.forEach { item ->
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        text = item.namaProduk,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        fontFamily = FontFamily.Monospace,
                                        color = SlateTextPrimary
                                    )
                                    if (item.diskonPerUnit > 0L && item.hargaAsli > item.hargaJual) {
                                        ReceiptLine(
                                            "  ${item.qty} ${item.satuan} x ${Formatters.rupiah(item.hargaAsli)}",
                                            Formatters.rupiah(item.hargaAsli * item.qty)
                                        )
                                        ReceiptLine(
                                            "  Diskon (-${Formatters.rupiah(item.diskonPerUnit)}/ut)",
                                            "-${Formatters.rupiah(item.diskonSubtotal)}"
                                        )
                                    } else {
                                        ReceiptLine(
                                            "  ${item.qty} ${item.satuan} x ${Formatters.rupiah(item.hargaJual)}",
                                            Formatters.rupiah(item.subtotal)
                                        )
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                            }

                            Spacer(Modifier.height(4.dp))
                            DashedDivider()
                            Spacer(Modifier.height(8.dp))

                            val itemDisc = parsedItems.sumOf { it.diskonSubtotal }
                            val promoDisc = tierDisc + voucherDisc + ptsDisc
                            val subtotalBeforeAdj = (transaction.totalHarga + creditUsed + totalDiskon - splitMeta.serviceFee - splitMeta.taxAmount).coerceAtLeast(0L)
                            if (totalDiskon > 0L || splitMeta.serviceFee > 0L || splitMeta.taxAmount > 0L || creditUsed > 0L) {
                                ReceiptLine("Subtotal", Formatters.rupiah(subtotalBeforeAdj))
                                if (promoDisc == 0L) {
                                    if (totalDiskon > 0L) {
                                        ReceiptLine("Total Diskon", "-${Formatters.rupiah(totalDiskon)}")
                                    }
                                } else {
                                    if (itemDisc > 0L) {
                                        ReceiptLine("Diskon Produk", "-${Formatters.rupiah(itemDisc)}")
                                    }
                                    if (tierDisc > 0L) {
                                        ReceiptLine("Diskon ${tierName.ifBlank { "Member" }}", "-${Formatters.rupiah(tierDisc)}")
                                    }
                                    if (voucherDisc > 0L) {
                                        ReceiptLine("Voucher ($voucherCode)", "-${Formatters.rupiah(voucherDisc)}")
                                    }
                                    if (ptsDisc > 0L) {
                                        ReceiptLine("Tukar $ptsRedeemed Poin", "-${Formatters.rupiah(ptsDisc)}")
                                    }
                                }
                                if (splitMeta.serviceFee > 0L) {
                                    ReceiptLine(splitMeta.serviceLabel, "+${Formatters.rupiah(splitMeta.serviceFee)}")
                                }
                                if (splitMeta.taxAmount > 0L) {
                                    ReceiptLine("${splitMeta.taxLabel} (${splitMeta.taxPercent}%)", "+${Formatters.rupiah(splitMeta.taxAmount)}")
                                }
                                if (creditUsed > 0L) {
                                    ReceiptLine("Saldo Kredit", "-${Formatters.rupiah(creditUsed)}")
                                }
                            }
                            ReceiptLine("TOTAL", Formatters.rupiah(transaction.totalHarga), bold = true)
                            ReceiptLine("Bayar (${transaction.metodeBayar})", Formatters.rupiah(transaction.bayar))
                            ReceiptLine("Kembalian", Formatters.rupiah(transaction.kembalian))

                            if (splits.isNotEmpty()) {
                                Spacer(Modifier.height(8.dp))
                                DashedDivider()
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "Bayar Terpisah (${splits.size} Orang)",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace,
                                    color = PrimaryBlue,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(Modifier.height(4.dp))
                                splits.forEach { sp ->
                                    val title = if (sp.note.isNotBlank()) "${sp.payerName} (${sp.note})" else sp.payerName
                                    ReceiptLine("• $title [${sp.method}]", Formatters.rupiah(sp.amount))
                                    ReceiptLine(
                                        "  Bayar: ${Formatters.rupiah(sp.paid)}",
                                        "Kembali: ${Formatters.rupiah(sp.change)}"
                                    )
                                }
                            }
                        }

                        if (ptsEarned > 0 || tierName.isNotBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Surface(
                                color = PrimaryBlueContainer.copy(alpha = 0.6f),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                val loyaltySummary = buildString {
                                    if (tierName.isNotBlank()) append("Member $tierName")
                                    if (ptsEarned > 0) {
                                        if (isNotEmpty()) append(" • ")
                                        append("+$ptsEarned Poin Loyalty")
                                    }
                                }
                                Text(
                                    text = loyaltySummary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFamily = FontFamily.Monospace,
                                    color = PrimaryBlue,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Spacer(Modifier.height(10.dp))
                        DashedDivider()
                        Spacer(Modifier.height(10.dp))

                        if (settings.catatanStruk.isNotBlank()) {
                            Text(
                                text = settings.catatanStruk,
                                fontSize = 11.sp,
                                color = SlateTextSecondary,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(4.dp))
                        }
                        Text(
                            text = RECEIPT_PROMO_FOOTER,
                            fontSize = 10.5.sp,
                            color = SlateTextMuted,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                // Direct WhatsApp Receipt Section
                Surface(
                    color = PureWhite,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, SlateBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Kirim Struk via WhatsApp",
                            style = MaterialTheme.typography.titleSmall,
                            color = SuccessGreen
                        )
                        OutlinedTextField(
                            value = waPhone,
                            onValueChange = { waPhone = it.filter { ch -> ch.isDigit() || ch == '+' } },
                            label = { Text("Nomor WA Pelanggan (Opsional)") },
                            placeholder = { Text("081234567890") },
                            leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("receipt_wa_phone_input"),
                            shape = RoundedCornerShape(10.dp)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    WhatsAppManager.sendReceiptText(
                                        context = context,
                                        transaction = transaction,
                                        settings = settings,
                                        customerPhone = waPhone
                                    ).onSuccess { waStatusMsg = it }
                                        .onFailure { waStatusMsg = "Gagal: ${it.message}" }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("receipt_send_wa_text_button"),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen)
                            ) {
                                Icon(Icons.Default.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("WA Teks", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = {
                                    WhatsAppManager.sendReceiptImage(
                                        context = context,
                                        transaction = transaction,
                                        settings = settings,
                                        customerPhone = waPhone
                                    ).onSuccess { waStatusMsg = it }
                                        .onFailure { waStatusMsg = "Gagal: ${it.message}" }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("receipt_send_wa_image_button"),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.2.dp, SuccessGreen)
                            ) {
                                Icon(Icons.Default.Image, contentDescription = null, tint = SuccessGreen, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("WA Gambar", color = SuccessGreen, maxLines = 1)
                            }
                        }
                        if (waStatusMsg != null) {
                            Text(
                                text = waStatusMsg!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = SlateTextSecondary
                            )
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f).height(48.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) { Text("Tutup") }
                    if (onPrintClick != null) {
                        Button(
                            onClick = {
                                val requiredPerms = EscPosPrinterManager.requiredBluetoothPermissions()
                                if (settings.printerTipe.equals("Bluetooth", ignoreCase = true) &&
                                    requiredPerms.isNotEmpty() &&
                                    !EscPosPrinterManager.hasBluetoothConnectPermission(context)
                                ) {
                                    printBtPermissionLauncher.launch(requiredPerms)
                                } else {
                                    onPrintClick()
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("print_receipt_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.Print, contentDescription = "Cetak Struk", modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Cetak Struk")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DashedDivider() {
    HorizontalDivider(color = SlateBorder, thickness = 1.dp)
}

@Composable
private fun ReceiptLine(left: String, right: String, bold: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = left,
            fontSize = if (bold) 13.sp else 11.5.sp,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            fontFamily = FontFamily.Monospace,
            color = SlateTextPrimary,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = right,
            fontSize = if (bold) 13.sp else 11.5.sp,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            fontFamily = FontFamily.Monospace,
            color = SlateTextPrimary
        )
    }
}

fun playBarcodeFeedback(context: Context, settings: ScannerSettings) {
    if (settings.beepSound) {
        runCatching {
            val tone = ToneGenerator(AudioManager.STREAM_MUSIC, 85)
            tone.startTone(ToneGenerator.TONE_PROP_BEEP, 130)
        }
    }
    if (settings.vibrateFeedback) {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator?.vibrate(
                    VibrationEffect.createOneShot(65L, VibrationEffect.DEFAULT_AMPLITUDE)
                )
            } else {
                @Suppress("DEPRECATION")
                val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator?.vibrate(VibrationEffect.createOneShot(65L, VibrationEffect.DEFAULT_AMPLITUDE))
                } else {
                    @Suppress("DEPRECATION")
                    vibrator?.vibrate(65L)
                }
            }
        }
    }
}

fun Modifier.hardwareBarcodeScanner(
    enabled: Boolean,
    autoSubmitEnterTab: Boolean = true,
    onBarcodeScanned: (String) -> Unit
): Modifier = composed {
    if (!enabled) return@composed this
    val buffer = remember { StringBuilder() }
    var lastKeyMs by remember { mutableLongStateOf(0L) }

    onPreviewKeyEvent { keyEvent ->
        if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
        val now = SystemClock.elapsedRealtime()
        if (now - lastKeyMs > 600L) {
            buffer.clear()
        }
        lastKeyMs = now

        val isSubmitKey = keyEvent.key == Key.Enter ||
            keyEvent.key == Key.NumPadEnter ||
            (autoSubmitEnterTab && keyEvent.key == Key.Tab)

        if (isSubmitKey) {
            val code = buffer.toString().trim()
            buffer.clear()
            if (code.length >= 3) {
                onBarcodeScanned(code)
                return@onPreviewKeyEvent true
            }
            return@onPreviewKeyEvent false
        }

        val unicodeChar = keyEvent.nativeKeyEvent.unicodeChar
        if (unicodeChar > 31 && !keyEvent.nativeKeyEvent.isCtrlPressed && !keyEvent.nativeKeyEvent.isAltPressed) {
            buffer.append(unicodeChar.toChar())
        }
        false
    }
}

/**
 * Real CameraX + ML Kit Barcode/QR Scanner Dialog with Torch, Continuous Mode, Tap-to-Focus, Beep & Vibration
 */
@Composable
fun CameraBarcodeScannerDialog(
    onDismiss: () -> Unit,
    scannerSettings: ScannerSettings = ScannerSettings(),
    allowContinuous: Boolean = false,
    onCodeDetected: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var manualCode by remember { mutableStateOf("") }
    var alreadyScanned by remember { mutableStateOf(false) }
    var torchEnabled by remember { mutableStateOf(false) }
    var continuousMode by remember(scannerSettings.continuousScan, allowContinuous) {
        mutableStateOf(allowContinuous && scannerSettings.continuousScan)
    }
    var lastScannedCode by remember { mutableStateOf("") }
    var lastScannedAtMs by remember { mutableLongStateOf(0L) }
    var cameraRef by remember { mutableStateOf<Camera?>(null) }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasPermission = granted
    }

    LaunchedEffect(Unit) {
        if (!hasPermission) {
            launcher.launch(Manifest.permission.CAMERA)
        }
    }

    LaunchedEffect(torchEnabled, cameraRef) {
        runCatching {
            cameraRef?.cameraControl?.enableTorch(torchEnabled)
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = PureWhite),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.QrCodeScanner, contentDescription = null, tint = PrimaryBlue)
                        Spacer(Modifier.width(8.dp))
                        Text("Scan QR / Barcode", style = MaterialTheme.typography.titleMedium)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (hasPermission && cameraRef?.cameraInfo?.hasFlashUnit() == true) {
                            IconButton(
                                onClick = { torchEnabled = !torchEnabled },
                                modifier = Modifier.testTag("scanner_torch_button")
                            ) {
                                Icon(
                                    imageVector = if (torchEnabled) Icons.Default.FlashOn else Icons.Default.FlashOff,
                                    contentDescription = if (torchEnabled) "Matikan Senter" else "Nyalakan Senter",
                                    tint = if (torchEnabled) WarningAmber else SlateTextSecondary
                                )
                            }
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "Tutup scanner")
                        }
                    }
                }

                if (allowContinuous) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = continuousMode,
                            onClick = {
                                continuousMode = !continuousMode
                                alreadyScanned = false
                            },
                            leadingIcon = {
                                Icon(Icons.Default.Loop, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = { Text("Scan Beruntun") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PrimaryBlueContainer,
                                selectedLabelColor = PrimaryBlue
                            ),
                            modifier = Modifier.testTag("scanner_continuous_chip")
                        )
                        if (lastScannedCode.isNotBlank()) {
                            Surface(
                                color = SuccessGreenContainer,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = "Terbaca: $lastScannedCode",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SuccessGreen,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                if (hasPermission) {
                    val cameraExecutor = remember { Executors.newSingleThreadExecutor() }
                    val scanner = remember { BarcodeScanning.getClient() }
                    DisposableEffect(Unit) {
                        onDispose {
                            runCatching { cameraRef?.cameraControl?.enableTorch(false) }
                            cameraExecutor.shutdown()
                            scanner.close()
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(250.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.Black)
                    ) {
                        AndroidView(
                            factory = { ctx ->
                                val previewView = PreviewView(ctx).apply {
                                    layoutParams = ViewGroup.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.MATCH_PARENT
                                    )
                                }
                                val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                                cameraProviderFuture.addListener({
                                    val cameraProvider = cameraProviderFuture.get()
                                    val preview = Preview.Builder().build().also {
                                        it.setSurfaceProvider(previewView.surfaceProvider)
                                    }
                                    val analysis = ImageAnalysis.Builder()
                                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                        .build()

                                    analysis.setAnalyzer(cameraExecutor) { imageProxy ->
                                        @Suppress("UnsafeOptInUsageError")
                                        val mediaImage = imageProxy.image
                                        if (mediaImage != null && (!alreadyScanned || continuousMode)) {
                                            val inputImage = InputImage.fromMediaImage(
                                                mediaImage,
                                                imageProxy.imageInfo.rotationDegrees
                                            )
                                            scanner.process(inputImage)
                                                .addOnSuccessListener { barcodes ->
                                                    val code = barcodes.firstOrNull()?.rawValue?.trim()
                                                    if (!code.isNullOrBlank()) {
                                                        val now = SystemClock.elapsedRealtime()
                                                        if (continuousMode) {
                                                            val cooldownOk = code != lastScannedCode || (now - lastScannedAtMs) > 1300L
                                                            if (cooldownOk) {
                                                                lastScannedCode = code
                                                                lastScannedAtMs = now
                                                                playBarcodeFeedback(ctx, scannerSettings)
                                                                onCodeDetected(code)
                                                            }
                                                        } else if (!alreadyScanned) {
                                                            alreadyScanned = true
                                                            lastScannedCode = code
                                                            playBarcodeFeedback(ctx, scannerSettings)
                                                            onCodeDetected(code)
                                                            onDismiss()
                                                        }
                                                    }
                                                }
                                                .addOnCompleteListener { imageProxy.close() }
                                        } else {
                                            imageProxy.close()
                                        }
                                    }

                                    runCatching {
                                        cameraProvider.unbindAll()
                                        val boundCam = cameraProvider.bindToLifecycle(
                                            lifecycleOwner,
                                            CameraSelector.DEFAULT_BACK_CAMERA,
                                            preview,
                                            analysis
                                        )
                                        cameraRef = boundCam
                                        previewView.setOnTouchListener { v, event ->
                                            if (event.action == MotionEvent.ACTION_UP) {
                                                val factory = previewView.meteringPointFactory
                                                val point = factory.createPoint(event.x, event.y)
                                                val action = FocusMeteringAction.Builder(point, FocusMeteringAction.FLAG_AF)
                                                    .setAutoCancelDuration(3, TimeUnit.SECONDS)
                                                    .build()
                                                boundCam.cameraControl.startFocusAndMetering(action)
                                                v.performClick()
                                            }
                                            true
                                        }
                                    }
                                }, ContextCompat.getMainExecutor(ctx))
                                previewView
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .size(170.dp)
                                .border(2.dp, PrimaryBlue, RoundedCornerShape(12.dp))
                        )
                        Text(
                            text = "Ketuk layar untuk fokus kamera",
                            style = MaterialTheme.typography.labelSmall,
                            color = PureWhite.copy(alpha = 0.85f),
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 8.dp)
                                .background(Color.Black.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                } else {
                    Surface(
                        color = SlateSurfaceVariant,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                "Izin kamera diperlukan untuk memindai barcode/QR secara langsung.",
                                style = MaterialTheme.typography.bodySmall,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(8.dp))
                            Button(onClick = { launcher.launch(Manifest.permission.CAMERA) }) {
                                Text("Izinkan Kamera")
                            }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = manualCode,
                    onValueChange = { manualCode = it },
                    label = { Text("Atau ketik / scan barcode HID manual") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = {
                        if (manualCode.isNotBlank()) {
                            val code = manualCode.trim()
                            playBarcodeFeedback(context, scannerSettings)
                            onCodeDetected(code)
                            if (!continuousMode) {
                                onDismiss()
                            } else {
                                lastScannedCode = code
                                manualCode = ""
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Cari Kode Produk")
                }
            }
        }
    }
}

@Composable
fun ProfileCompletionPopupDialog(
    initialOwnerName: String,
    initialStoreSettings: StoreSettings,
    onSave: (ownerName: String, storeName: String, address: String, phone: String, receiptNote: String) -> Unit
) {
    var ownerName by remember(initialOwnerName) { mutableStateOf(initialOwnerName) }
    var storeName by remember(initialStoreSettings.namaWarung) {
        mutableStateOf(
            if (initialStoreSettings.namaWarung == "Warung Kasir KU") "" else initialStoreSettings.namaWarung
        )
    }
    var address by remember(initialStoreSettings.alamat) { mutableStateOf(initialStoreSettings.alamat) }
    var phone by remember(initialStoreSettings.noTelepon) { mutableStateOf(initialStoreSettings.noTelepon) }
    var receiptNote by remember(initialStoreSettings.catatanStruk) { mutableStateOf(initialStoreSettings.catatanStruk) }

    val isPhoneValid = PhoneNormalizer.isValidIndonesianPhone(phone)
    val canSave = ownerName.trim().isNotEmpty() && storeName.trim().isNotEmpty() && isPhoneValid

    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false
        )
    ) {
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = PureWhite),
            border = BorderStroke(1.dp, SlateBorder),
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .testTag("profile_completion_popup_dialog")
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        color = PrimaryBlueContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Store, contentDescription = null, tint = PrimaryBlue)
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Lengkapi Profil Owner & Toko",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = SlateTextPrimary
                        )
                        Text(
                            text = "Wajib dilengkapi untuk identitas struk, keunikan akun, & aktivasi otomatis Koin.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SlateTextSecondary
                        )
                    }
                }

                HorizontalDivider(color = SlateBorder)

                Text(
                    text = "1. Profil Owner",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = PrimaryBlue
                )
                OutlinedTextField(
                    value = ownerName,
                    onValueChange = { ownerName = it },
                    label = { Text("Nama Lengkap Owner *") },
                    placeholder = { Text("Misal: Budi Santoso") },
                    leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("popup_owner_name_input"),
                    shape = RoundedCornerShape(12.dp)
                )

                Text(
                    text = "2. Profil Warung / Toko",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = PrimaryBlue
                )
                OutlinedTextField(
                    value = storeName,
                    onValueChange = { storeName = it },
                    label = { Text("Nama Warung / Toko *") },
                    placeholder = { Text("Misal: Warung Maju Jaya") },
                    leadingIcon = { Icon(Icons.Default.Store, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("popup_store_name_input"),
                    shape = RoundedCornerShape(12.dp)
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("Alamat Warung / Toko") },
                    placeholder = { Text("Jl. Merdeka No. 12") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth().testTag("popup_store_address_input"),
                    shape = RoundedCornerShape(12.dp)
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it.filter { ch -> ch.isDigit() || ch == '+' } },
                    label = { Text("No. Telepon / WhatsApp Toko * (Wajib)") },
                    placeholder = { Text("081234567890 atau 628...") },
                    leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null) },
                    supportingText = {
                        Text(
                            text = if (phone.isNotBlank() && !isPhoneValid) {
                                "Format nomor tidak valid. Gunakan 08... atau 628... (10-14 digit)."
                            } else {
                                "Otomatis mengaktifkan Koin Client & tersinkronisasi (1 nomor = 1 akun)."
                            },
                            color = if (phone.isNotBlank() && !isPhoneValid) DangerRed else SlateTextMuted
                        )
                    },
                    isError = phone.isNotBlank() && !isPhoneValid,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("popup_store_phone_input"),
                    shape = RoundedCornerShape(12.dp)
                )
                OutlinedTextField(
                    value = receiptNote,
                    onValueChange = { receiptNote = it },
                    label = { Text("Catatan Kaki Struk (Opsional)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth().testTag("popup_store_note_input"),
                    shape = RoundedCornerShape(12.dp)
                )

                Spacer(Modifier.height(4.dp))
                Button(
                    onClick = {
                        onSave(
                            ownerName,
                            storeName.ifBlank { "Warung Kasir KU" },
                            address,
                            phone,
                            receiptNote
                        )
                    },
                    enabled = canSave,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("popup_profile_save_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)
                ) {
                    Text("Simpan Profil", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun SyncStatusPill(
    syncStatus: SyncStatus,
    pendingCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isCloudConnected: Boolean = true
) {
    val pillState = when {
        !isCloudConnected -> QuadPill(
            SlateSurfaceVariant, SlateTextMuted, Icons.Default.CloudOff, ""
        )
        syncStatus is SyncStatus.Syncing -> QuadPill(
            PrimaryBlueContainer, PrimaryBlue, Icons.Default.CloudSync, "Sinkron..."
        )
        pendingCount > 0 && syncStatus is SyncStatus.OfflinePending -> QuadPill(
            WarningAmberContainer,
            WarningAmber,
            Icons.Default.CloudOff,
            "Pastikan jaringan internet ada ($pendingCount)"
        )
        pendingCount > 0 -> QuadPill(
            WarningAmberContainer, WarningAmber, Icons.Default.CloudOff, "$pendingCount Antrean"
        )
        syncStatus is SyncStatus.OfflinePending -> QuadPill(
            WarningAmberContainer,
            WarningAmber,
            Icons.Default.CloudOff,
            "Pastikan jaringan internet ada"
        )
        syncStatus is SyncStatus.Error -> QuadPill(
            WarningAmberContainer,
            WarningAmber,
            Icons.Default.CloudOff,
            "Pastikan jaringan internet ada"
        )
        syncStatus is SyncStatus.Synced -> QuadPill(
            SuccessGreenContainer, SuccessGreen, Icons.Default.CloudDone, syncStatus.timestampLabel
        )
        else -> QuadPill(
            SlateSurfaceVariant, SlateTextSecondary, Icons.Default.CloudDone, "Siap"
        )
    }

    val animatedBg by animateColorAsState(
        targetValue = pillState.bg,
        animationSpec = tween(250),
        label = "sync_pill_bg"
    )
    val animatedFg by animateColorAsState(
        targetValue = pillState.fg,
        animationSpec = tween(250),
        label = "sync_pill_fg"
    )
    val isSyncingNow = isCloudConnected && syncStatus is SyncStatus.Syncing

    Surface(
        onClick = onClick,
        color = animatedBg,
        border = BorderStroke(1.dp, if (!isCloudConnected) SlateBorder else animatedFg.copy(alpha = 0.22f)),
        shape = RoundedCornerShape(20.dp),
        modifier = modifier
            .padding(end = 6.dp)
            .animateContentSize(animationSpec = tween(220))
            .testTag("sync_status_pill")
    ) {
        AnimatedContent(
            targetState = Triple(isCloudConnected, isSyncingNow, pillState.label),
            transitionSpec = {
                fadeIn(tween(180)).togetherWith(fadeOut(tween(140)))
            },
            label = "sync_pill_label_transition"
        ) { (connected, syncing, label) ->
            Row(
                modifier = Modifier.padding(
                    horizontal = if (label.isBlank()) 8.dp else 10.dp,
                    vertical = 6.dp
                ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                if (syncing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(13.dp),
                        strokeWidth = 2.dp,
                        color = animatedFg
                    )
                } else {
                    Icon(
                        pillState.icon,
                        contentDescription = if (connected) "Cloud Terhubung" else "Cloud Belum Terhubung",
                        tint = animatedFg,
                        modifier = Modifier.size(16.dp)
                    )
                }
                if (label.isNotBlank()) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = animatedFg,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

private data class QuadPill(
    val bg: Color,
    val fg: Color,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val label: String
)

@Composable
fun EditTransactionDialog(
    transaction: TransactionRecord,
    onDismiss: () -> Unit,
    onSave: (TransactionRecord) -> Unit
) {
    var customerName by remember(transaction) { mutableStateOf(transaction.parseCustomerName()) }
    var customerPhone by remember(transaction) { mutableStateOf(transaction.parseCustomerPhone()) }
    var customerNote by remember(transaction) { mutableStateOf(transaction.parseCustomerNote()) }
    var paymentMethod by remember(transaction) {
        mutableStateOf(transaction.metodeBayar.ifBlank { "Tunai" })
    }
    var status by remember(transaction) { mutableStateOf(transaction.status) }
    var totalText by remember(transaction) { mutableStateOf(transaction.totalHarga.toString()) }
    var paidText by remember(transaction) { mutableStateOf(transaction.bayar.toString()) }

    val total = totalText.toLongOrNull() ?: transaction.totalHarga
    val paid = paidText.toLongOrNull() ?: 0L
    val change = if (status.equals("Selesai", true) || status.equals("Lunas", true)) {
        (paid - total).coerceAtLeast(0L)
    } else 0L

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Transaksi (Owner)") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "${transaction.idTransaksi} • ${transaction.tanggal} ${transaction.waktu}",
                    style = MaterialTheme.typography.labelSmall,
                    color = SlateTextMuted
                )
                OutlinedTextField(
                    value = customerName,
                    onValueChange = { customerName = it },
                    label = { Text("Nama Pelanggan") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("edit_trx_customer_name"),
                    shape = RoundedCornerShape(12.dp)
                )
                OutlinedTextField(
                    value = customerPhone,
                    onValueChange = { customerPhone = it.filter { ch -> ch.isDigit() || ch == '+' } },
                    label = { Text("No. WhatsApp Pelanggan") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
                OutlinedTextField(
                    value = customerNote,
                    onValueChange = { customerNote = it },
                    label = { Text("Keterangan Pelanggan / Pesanan (Opsional)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth().testTag("edit_trx_customer_note"),
                    shape = RoundedCornerShape(12.dp)
                )
                Text("Metode Bayar", style = MaterialTheme.typography.labelMedium, color = SlateTextSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Tunai", "Non-Tunai", "-").forEach { m ->
                        FilterChip(
                            selected = paymentMethod == m,
                            onClick = { paymentMethod = m },
                            label = { Text(m) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PrimaryBlueContainer,
                                selectedLabelColor = PrimaryBlue
                            )
                        )
                    }
                }
                Text("Status", style = MaterialTheme.typography.labelMedium, color = SlateTextSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Selesai", "Pending", "Hutang").forEach { s ->
                        FilterChip(
                            selected = status.equals(s, ignoreCase = true),
                            onClick = { status = s },
                            label = { Text(s) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PrimaryBlueContainer,
                                selectedLabelColor = PrimaryBlue
                            )
                        )
                    }
                }
                OutlinedTextField(
                    value = totalText,
                    onValueChange = { totalText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Total Harga (Rp)") },
                    prefix = { Text("Rp ") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("edit_trx_total"),
                    shape = RoundedCornerShape(12.dp)
                )
                OutlinedTextField(
                    value = paidText,
                    onValueChange = { paidText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Nominal Dibayar (Rp)") },
                    prefix = { Text("Rp ") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("edit_trx_paid"),
                    shape = RoundedCornerShape(12.dp)
                )
                Text(
                    text = "Kembalian: ${Formatters.rupiah(change)}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = SuccessGreen
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val items = transaction.parseItems()
                    val splits = transaction.parseSplitPayments()
                    val splitMeta = transaction.parseSplitOrderMeta()
                    val updatedJson = TransactionRecord.encodeDetailJson(
                        items = items,
                        customerName = customerName,
                        customerPhone = customerPhone,
                        splitPayments = splits,
                        specialPriceLabel = transaction.parseSpecialPriceLabel(),
                        totalDiscountOverride = transaction.parseTotalDiscount().takeIf { it > 0L },
                        splitPaymentMode = if (splits.isNotEmpty()) splitMeta.paymentMode else "",
                        splitOrderDiscount = splitMeta.orderDiscount,
                        splitServiceFee = splitMeta.serviceFee,
                        splitTaxAmount = splitMeta.taxAmount,
                        splitTaxPercent = splitMeta.taxPercent,
                        splitServiceLabel = splitMeta.serviceLabel,
                        splitTaxLabel = splitMeta.taxLabel,
                        customerNote = customerNote,
                        voucherCode = transaction.parseVoucherCode(),
                        voucherDiscount = transaction.parseVoucherDiscount(),
                        memberTierName = transaction.parseMemberTierName(),
                        memberTierDiscount = transaction.parseMemberTierDiscount(),
                        pointsEarned = transaction.parsePointsEarned(),
                        pointsRedeemed = transaction.parsePointsRedeemed(),
                        pointsDiscount = transaction.parsePointsDiscount(),
                        creditUsed = transaction.parseCreditUsed()
                    )
                    onSave(
                        transaction.copy(
                            metodeBayar = paymentMethod,
                            status = status,
                            totalHarga = total,
                            bayar = paid,
                            kembalian = change,
                            detailItemJson = updatedJson
                        )
                    )
                },
                modifier = Modifier.testTag("edit_trx_save_button")
            ) {
                Text("Simpan Perubahan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

@Composable
fun ResetSaldoDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit
) {
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.Warning, contentDescription = null, tint = DangerRed) },
        title = { Text("Peringatan Reset Saldo", color = DangerRed) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(color = DangerRedContainer, shape = RoundedCornerShape(10.dp)) {
                    Text(
                        text = "Tindakan ini akan MENGHAPUS SELURUH data Transaksi & Arus Kas di database lokal dan server hosting sehingga saldo kembali menjadi Rp 0 dan tidak dapat dibatalkan.",
                        style = MaterialTheme.typography.bodySmall,
                        color = DangerRed,
                        modifier = Modifier.padding(10.dp)
                    )
                }
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text("Username Owner") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("reset_username_input"),
                    shape = RoundedCornerShape(12.dp)
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Kata Sandi Owner") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth().testTag("reset_password_input"),
                    shape = RoundedCornerShape(12.dp)
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(username, password) },
                colors = ButtonDefaults.buttonColors(containerColor = DangerRed),
                modifier = Modifier.testTag("reset_confirm_button")
            ) {
                Text("Reset Sekarang")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}
@Composable
fun EditCashFlowDialog(
    cashFlow: CashFlowRecord,
    onDismiss: () -> Unit,
    onSave: (CashFlowRecord) -> Unit
) {
    var jenis by remember(cashFlow) {
        mutableStateOf(if (cashFlow.jenisTransaksi.equals("Keluar", true)) "Keluar" else "Masuk")
    }
    var metode by remember(cashFlow) {
        mutableStateOf(if (cashFlow.metode.equals("Non-Tunai", true)) "Non-Tunai" else "Tunai")
    }
    var nominalText by remember(cashFlow) { mutableStateOf(cashFlow.nominal.toString()) }
    var keterangan by remember(cashFlow) { mutableStateOf(cashFlow.keterangan) }
    val nominal = nominalText.toLongOrNull() ?: 0L

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Arus Kas (Owner)") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "${cashFlow.idKas} • ${cashFlow.tanggal} ${cashFlow.waktu}",
                    style = MaterialTheme.typography.labelSmall,
                    color = SlateTextMuted
                )
                Text("Jenis Arus Kas", style = MaterialTheme.typography.labelMedium, color = SlateTextSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = jenis == "Masuk",
                        onClick = { jenis = "Masuk" },
                        label = { Text("Kas Masuk") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = SuccessGreenContainer,
                            selectedLabelColor = SuccessGreen
                        )
                    )
                    FilterChip(
                        selected = jenis == "Keluar",
                        onClick = { jenis = "Keluar" },
                        label = { Text("Kas Keluar") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = DangerRedContainer,
                            selectedLabelColor = DangerRed
                        )
                    )
                }
                Text("Metode", style = MaterialTheme.typography.labelMedium, color = SlateTextSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Tunai", "Non-Tunai").forEach { m ->
                        FilterChip(
                            selected = metode == m,
                            onClick = { metode = m },
                            label = { Text(m) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PrimaryBlueContainer,
                                selectedLabelColor = PrimaryBlue
                            )
                        )
                    }
                }
                OutlinedTextField(
                    value = nominalText,
                    onValueChange = { nominalText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Nominal (Rp)") },
                    prefix = { Text("Rp ") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("edit_kas_nominal"),
                    shape = RoundedCornerShape(12.dp)
                )
                OutlinedTextField(
                    value = keterangan,
                    onValueChange = { keterangan = it },
                    label = { Text("Keterangan") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth().testTag("edit_kas_note"),
                    shape = RoundedCornerShape(12.dp)
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (nominal > 0L) {
                        onSave(
                            cashFlow.copy(
                                jenisTransaksi = jenis,
                                metode = metode,
                                nominal = nominal,
                                keterangan = keterangan.trim().ifBlank { "Kas $jenis ($metode)" }
                            )
                        )
                    }
                },
                enabled = nominal > 0L,
                modifier = Modifier.testTag("edit_kas_save_button")
            ) {
                Text("Simpan Perubahan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

@Composable
fun OfflineModeBanner(
    isOnline: Boolean,
    pendingCount: Int,
    modifier: Modifier = Modifier,
    isLocalLimitedMode: Boolean = false,
    localDailyUsed: Int = 0,
    localDailyLimit: Int = 20
) {
    val showBanner = !isLocalLimitedMode && !isOnline
    AnimatedVisibility(
        visible = showBanner,
        enter = expandVertically(tween(240)) + fadeIn(tween(220)),
        exit = shrinkVertically(tween(200)) + fadeOut(tween(180)),
        modifier = modifier
    ) {
        Surface(
            color = WarningAmberContainer,
            border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.45f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("auto_offline_banner")
        ) {
            Row(
                modifier = Modifier
                    .padding(horizontal = 14.dp, vertical = 8.dp)
                    .animateContentSize(tween(200)),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.CloudOff,
                    contentDescription = "Mode Offline Otomatis",
                    tint = WarningAmber,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = if (pendingCount > 0) {
                        "Pastikan jaringan internet ada • $pendingCount data tersimpan aman & akan sinkron otomatis saat koneksi stabil"
                    } else {
                        "Pastikan jaringan internet ada • Data tersimpan aman di perangkat & sinkron otomatis"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = SlateTextPrimary,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}


