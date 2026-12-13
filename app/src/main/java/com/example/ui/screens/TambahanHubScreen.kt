package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.AssignmentReturn
import androidx.compose.material.icons.filled.Loyalty
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.RoomService
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.model.ScannerMode
import com.example.domain.model.ScannerSettings
import com.example.ui.components.CameraBarcodeScannerDialog
import com.example.ui.components.hardwareBarcodeScanner
import com.example.ui.components.playBarcodeFeedback
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PrimaryBlueContainer
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SlateBackground
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateTextMuted
import com.example.ui.theme.SlateTextPrimary
import com.example.ui.theme.SlateTextSecondary
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SuccessGreenContainer
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberContainer
import com.example.ui.viewmodel.KasirViewModel
import com.example.util.Formatters

enum class TambahanSubPage(val title: String) {
    MENU("Tambahan"),
    RETUR_PENJUALAN("Retur & Penyesuaian Nota"),
    LOYALTY_VOUCHER("Poin, Voucher & Member"),
    LAYANAN("Layanan"),
    LOG_AKTIVITAS("Log Aktivitas Karyawan"),
    QR_CODE("QR Code"),
    SCANNER("Scanner")
}

private data class TambahanMenuOption(
    val subPage: TambahanSubPage,
    val title: String,
    val subtitle: String,
    val icon: ImageVector
)

@Composable
fun TambahanHubScreen(
    viewModel: KasirViewModel,
    requestedSubPage: TambahanSubPage = TambahanSubPage.MENU,
    navigationNonce: Int = 0,
    onSubPageChange: (TambahanSubPage) -> Unit = {}
) {
    var currentSubPage by remember { mutableStateOf(requestedSubPage) }

    LaunchedEffect(requestedSubPage, navigationNonce) {
        currentSubPage = requestedSubPage
    }

    fun navigateTo(sub: TambahanSubPage) {
        currentSubPage = sub
        onSubPageChange(sub)
    }

    BackHandler(enabled = currentSubPage != TambahanSubPage.MENU) {
        navigateTo(TambahanSubPage.MENU)
    }

    if (currentSubPage == TambahanSubPage.MENU) {
        val options = remember {
            listOf(
                TambahanMenuOption(
                    subPage = TambahanSubPage.RETUR_PENJUALAN,
                    title = "Retur Penjualan & Penyesuaian Nota",
                    subtitle = "Pengembalian barang (refund tunai/saldo atau tukar barang) & pemulihan stok otomatis.",
                    icon = Icons.Default.AssignmentReturn
                ),
                TambahanMenuOption(
                    subPage = TambahanSubPage.LOYALTY_VOUCHER,
                    title = "Poin, Voucher & Member Loyalty",
                    subtitle = "Atur poin transaksi otomatis, kode promo kupon diskon, dan tingkatan member.",
                    icon = Icons.Default.Loyalty
                ),
                TambahanMenuOption(
                    subPage = TambahanSubPage.LAYANAN,
                    title = "Layanan",
                    subtitle = "Atur biaya layanan (service fee) dan persentase pajak struk.",
                    icon = Icons.Default.RoomService
                ),
                TambahanMenuOption(
                    subPage = TambahanSubPage.LOG_AKTIVITAS,
                    title = "Log Aktivitas Karyawan",
                    subtitle = "Pantau riwayat login, transaksi, stok, dan tindakan kasir.",
                    icon = Icons.Default.Assignment
                ),
                TambahanMenuOption(
                    subPage = TambahanSubPage.QR_CODE,
                    title = "QR Code",
                    subtitle = "Generate dan cetak label Barcode / QR Code produk.",
                    icon = Icons.Default.QrCode2
                ),
                TambahanMenuOption(
                    subPage = TambahanSubPage.SCANNER,
                    title = "Scanner",
                    subtitle = "Konfigurasi & tes scanner kamera, USB OTG, dan Bluetooth HID.",
                    icon = Icons.Default.QrCodeScanner
                )
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFFF5F6FA))
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Fitur Tambahan & Perangkat",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color(0xFFE65100),
                modifier = Modifier.padding(horizontal = 4.dp)
            )
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = PureWhite),
                border = BorderStroke(1.dp, SlateBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    options.forEachIndexed { idx, opt ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { navigateTo(opt.subPage) }
                                .padding(horizontal = 14.dp, vertical = 14.dp)
                                .testTag("tambahan_menu_${opt.subPage.name.lowercase()}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = SlateBackground,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, SlateBorder),
                                modifier = Modifier.size(42.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = opt.icon,
                                        contentDescription = opt.title,
                                        tint = SlateTextSecondary,
                                        modifier = Modifier.size(21.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = opt.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = SlateTextPrimary
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = opt.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SlateTextSecondary
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = SlateTextMuted
                            )
                        }
                        if (idx < options.lastIndex) {
                            HorizontalDivider(
                                color = SlateBorder.copy(alpha = 0.7f),
                                modifier = Modifier.padding(start = 68.dp, end = 14.dp)
                            )
                        }
                    }
                }
            }
        }
    } else {
        Column(modifier = Modifier.fillMaxSize()) {
            Surface(color = PureWhite, shadowElevation = 1.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { navigateTo(TambahanSubPage.MENU) },
                        modifier = Modifier.testTag("tambahan_hub_back_button")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Kembali ke Menu Tambahan",
                            tint = PrimaryBlue
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = currentSubPage.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = SlateTextPrimary
                        )
                        Text(
                            text = "Tambahan / ${currentSubPage.title}",
                            style = MaterialTheme.typography.labelSmall,
                            color = SlateTextMuted
                        )
                    }
                }
            }
            HorizontalDivider(color = SlateBorder)
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when (currentSubPage) {
                    TambahanSubPage.MENU -> Unit
                    TambahanSubPage.RETUR_PENJUALAN -> SalesReturnScreen(viewModel = viewModel)
                    TambahanSubPage.LOYALTY_VOUCHER -> LoyaltyManagementScreen(viewModel = viewModel)
                    TambahanSubPage.LAYANAN -> LayananScreen(viewModel = viewModel)
                    TambahanSubPage.LOG_AKTIVITAS -> EmployeeActivityLogScreen(viewModel = viewModel)
                    TambahanSubPage.QR_CODE -> BarcodeGeneratorScreen(viewModel = viewModel)
                    TambahanSubPage.SCANNER -> ScannerConfigAndTesterView(viewModel = viewModel)
                }
            }
        }
    }
}

@Composable
internal fun ScannerConfigAndTesterView(viewModel: KasirViewModel) {
    val context = LocalContext.current
    val savedSettings by viewModel.scannerSettings.collectAsStateWithLifecycle()
    val products by viewModel.products.collectAsStateWithLifecycle()

    var mode by remember { mutableStateOf(savedSettings.mode) }
    var beepSound by remember { mutableStateOf(savedSettings.beepSound) }
    var vibrateFeedback by remember { mutableStateOf(savedSettings.vibrateFeedback) }
    var continuousScan by remember { mutableStateOf(savedSettings.continuousScan) }
    var autoSubmitHid by remember { mutableStateOf(savedSettings.autoSubmitHid) }

    var showCameraTest by remember { mutableStateOf(false) }
    var hidManualInput by remember { mutableStateOf("") }
    var lastTestCode by remember { mutableStateOf("") }

    LaunchedEffect(savedSettings) {
        mode = savedSettings.mode
        beepSound = savedSettings.beepSound
        vibrateFeedback = savedSettings.vibrateFeedback
        continuousScan = savedSettings.continuousScan
        autoSubmitHid = savedSettings.autoSubmitHid
    }

    val draftSettings = ScannerSettings(
        mode = mode,
        beepSound = beepSound,
        vibrateFeedback = vibrateFeedback,
        continuousScan = continuousScan,
        autoSubmitHid = autoSubmitHid
    )

    val matchedProduct = remember(lastTestCode, products) {
        val code = lastTestCode.trim()
        if (code.isBlank()) null
        else products.firstOrNull {
            it.kodeBarcode.equals(code, ignoreCase = true) || it.id.equals(code, ignoreCase = true)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SlateBackground)
            .hardwareBarcodeScanner(
                enabled = mode != ScannerMode.CAMERA_ONLY,
                autoSubmitEnterTab = autoSubmitHid,
                onBarcodeScanned = { code ->
                    lastTestCode = code
                    hidManualInput = code
                    playBarcodeFeedback(context, draftSettings)
                }
            )
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Konfigurasi Scanner
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = PureWhite),
            border = BorderStroke(1.dp, SlateBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.QrCodeScanner, contentDescription = null, tint = PrimaryBlue)
                    Spacer(Modifier.width(8.dp))
                    Text("Koneksi & Preferensi Scanner", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                Text("Mode Input Scanner", style = MaterialTheme.typography.labelLarge, color = SlateTextSecondary)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ScannerMode.entries.forEach { m ->
                        FilterChip(
                            selected = mode == m,
                            onClick = { mode = m },
                            label = { Text(m.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PrimaryBlueContainer,
                                selectedLabelColor = PrimaryBlue
                            )
                        )
                    }
                }
                HorizontalDivider(color = SlateBorder)
                ScannerSwitchRow("Suara Beep Saat Terbaca", beepSound) { beepSound = it }
                ScannerSwitchRow("Getaran Haptik Saat Terbaca", vibrateFeedback) { vibrateFeedback = it }
                ScannerSwitchRow("Mode Scan Beruntun (Kamera)", continuousScan) { continuousScan = it }
                ScannerSwitchRow("Auto-Submit Enter / Tab (Scanner USB/Bluetooth HID)", autoSubmitHid) { autoSubmitHid = it }

                Button(
                    onClick = { viewModel.saveScannerSettings(draftSettings) },
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_scanner_settings_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)
                ) {
                    Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Simpan Pengaturan Scanner", fontWeight = FontWeight.Bold)
                }
            }
        }

        // 2. Live Diagnostic & Scanner Tester
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = PureWhite),
            border = BorderStroke(1.dp, SlateBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Usb, contentDescription = null, tint = SuccessGreen)
                    Spacer(Modifier.width(8.dp))
                    Text("Tes Live Scanner (Kamera & Hardware HID)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                Text(
                    text = "Hubungkan scanner USB OTG / Bluetooth HID (mode Keyboard) lalu arahkan ke barcode, atau uji langsung dengan Kamera HP.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateTextSecondary
                )
                OutlinedTextField(
                    value = hidManualInput,
                    onValueChange = { hidManualInput = it },
                    label = { Text("Kotak Uji Scanner HID / Input Kode") },
                    placeholder = { Text("Scan dengan alat USB/BT atau ketik kode lalu Enter...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("scanner_test_hid_input"),
                    shape = RoundedCornerShape(12.dp)
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = {
                            if (hidManualInput.isNotBlank()) {
                                lastTestCode = hidManualInput.trim()
                                playBarcodeFeedback(context, draftSettings)
                            }
                        },
                        modifier = Modifier.weight(1f).height(48.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Uji Kode Ini")
                    }
                    Button(
                        onClick = { showCameraTest = true },
                        enabled = mode != ScannerMode.HID_ONLY,
                        modifier = Modifier.weight(1f).height(48.dp).testTag("scanner_test_camera_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen)
                    ) {
                        Icon(Icons.Default.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Tes Kamera")
                    }
                }

                if (lastTestCode.isNotBlank()) {
                    Surface(
                        color = if (matchedProduct != null) SuccessGreenContainer else WarningAmberContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Kode Terbaca: $lastTestCode",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (matchedProduct != null) SuccessGreen else WarningAmber
                            )
                            if (matchedProduct != null) {
                                Text(
                                    text = "Cocok Produk: ${matchedProduct.namaProduk} (${Formatters.rupiah(matchedProduct.hargaJual)} • Stok ${matchedProduct.displayStock()})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SlateTextPrimary
                                )
                            } else {
                                Text(
                                    text = "Belum terdaftar di katalog produk (bisa langsung dipakai saat tambah barang baru).",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SlateTextPrimary
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCameraTest) {
        CameraBarcodeScannerDialog(
            onDismiss = { showCameraTest = false },
            scannerSettings = draftSettings,
            allowContinuous = true,
            onCodeDetected = { code ->
                lastTestCode = code
                hidManualInput = code
            }
        )
    }
}

@Composable
private fun ScannerSwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = SlateTextPrimary, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
