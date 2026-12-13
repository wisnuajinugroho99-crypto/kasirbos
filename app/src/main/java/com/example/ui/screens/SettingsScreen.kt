package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Store
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import com.example.BuildConfig
import com.example.data.remote.KasirRepository
import com.example.util.WhatsAppManager
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.model.CartItem
import com.example.domain.model.PhoneNormalizer
import com.example.domain.model.TransactionRecord
import com.example.ui.components.ImageCropDialog
import com.example.ui.components.ProductThumbnail
import com.example.ui.components.ReceiptPreviewDialog
import com.example.ui.components.ResetSaldoDialog
import com.example.ui.components.UserAvatar
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DangerRedContainer
import com.example.ui.theme.InfoTeal
import com.example.ui.theme.InfoTealContainer
import com.example.ui.theme.OnDangerRedContainer
import com.example.ui.theme.OnSuccessGreenContainer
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
import com.example.ui.viewmodel.KasirViewModel
import com.example.util.EscPosPrinterManager
import com.example.util.Formatters
import com.example.util.PrinterDeviceInfo

@Composable
fun SettingsScreen(
    viewModel: KasirViewModel,
    onLogout: () -> Unit
) {
    val context = LocalContext.current
    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
    val users by viewModel.users.collectAsStateWithLifecycle()
    val apiBaseUrl by viewModel.apiBaseUrl.collectAsStateWithLifecycle()
    val apiClientKey by viewModel.apiClientKey.collectAsStateWithLifecycle()
    val keepAliveStatus by viewModel.keepAliveStatus.collectAsStateWithLifecycle()
    val serverConnectionStatus by viewModel.serverConnectionStatus.collectAsStateWithLifecycle()
    val savedOwnerProfile by viewModel.savedOwnerProfile.collectAsStateWithLifecycle()
    val retentionDays by viewModel.transactionRetentionDays.collectAsStateWithLifecycle()
    var showResetSaldoDialog by remember { mutableStateOf(false) }
    var showServerConfigDialog by remember { mutableStateOf(false) }
    var pendingCropUri by remember { mutableStateOf<Uri?>(null) }
    var pendingCropTarget by remember { mutableStateOf("") } // "owner" or "logo"
    val storeSettings by viewModel.storeSettings.collectAsStateWithLifecycle()
    var pendingPhoneChangeTarget by remember { mutableStateOf<Pair<String, String>?>(null) }
    var pendingPhoneOtpInput by remember { mutableStateOf("") }
    var pendingPhoneOtpStatus by remember { mutableStateOf<String?>(null) }
    var pendingPhoneOtpIsError by remember { mutableStateOf(false) }
    var showChangePhoneOtpDialog by remember { mutableStateOf(false) }

    // Owner Profile State (default blank "" if never explicitly set)
    var ownerName by remember(currentUser, savedOwnerProfile) {
        mutableStateOf(
            savedOwnerProfile.first.ifBlank {
                com.example.domain.model.sanitizeDefaultOwnerName(currentUser?.nama.orEmpty())
            }
        )
    }
    var ownerPhotoUrl by remember(currentUser, savedOwnerProfile) {
        mutableStateOf(currentUser?.fotoUrl.orEmpty().ifBlank { savedOwnerProfile.second })
    }

    // Owner Password State
    var oldPass by remember { mutableStateOf("") }
    var newPass by remember { mutableStateOf("") }

    // Store & Printer State
    var namaWarung by remember(storeSettings) { mutableStateOf(storeSettings.namaWarung) }
    var alamat by remember(storeSettings) { mutableStateOf(storeSettings.alamat) }
    var noTelp by remember(storeSettings) { mutableStateOf(storeSettings.noTelepon) }
    var catatanStruk by remember(storeSettings) { mutableStateOf(storeSettings.catatanStruk) }
    var logoUrl by remember(storeSettings) { mutableStateOf(storeSettings.logoUrl) }
    var printerModul by remember(storeSettings) { mutableStateOf(storeSettings.printerModul) }
    var printerTipe by remember(storeSettings) { mutableStateOf(storeSettings.printerTipe) }
    var kertasUkuran by remember(storeSettings) { mutableStateOf(storeSettings.kertasUkuran) }
    var tampilAlamat by remember(storeSettings) { mutableStateOf(storeSettings.tampilAlamat) }
    var tampilTelp by remember(storeSettings) { mutableStateOf(storeSettings.tampilTelp) }
    var tampilLogo by remember(storeSettings) { mutableStateOf(storeSettings.tampilLogo) }
    var selectedPrinterAddr by remember(storeSettings) { mutableStateOf(storeSettings.printerAddress) }
    var selectedPrinterName by remember(storeSettings) { mutableStateOf(storeSettings.printerName) }
    var waStoreNumber by remember(storeSettings) { mutableStateOf(storeSettings.waStoreNumber) }
    var waPreferBusiness by remember(storeSettings) { mutableStateOf(storeSettings.waPreferBusiness) }

    val waInstallStatus = remember { WhatsAppManager.detectInstalledWhatsApp(context) }

    var showReceiptPreview by remember { mutableStateOf(false) }
    var devices by remember { mutableStateOf<List<PrinterDeviceInfo>>(emptyList()) }

    fun refreshPrinters() {
        devices = if (printerTipe == "Thermal USB") {
            EscPosPrinterManager.getConnectedUsbPrinters(context)
        } else {
            EscPosPrinterManager.getPairedBluetoothPrinters(context)
        }
    }

    val btPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { granted ->
        if (granted.values.all { it }) {
            refreshPrinters()
        } else {
            viewModel.emitMessage("Izin Bluetooth diperlukan untuk membaca daftar printer.")
        }
    }

    LaunchedEffect(printerTipe) {
        if (printerTipe == "Bluetooth" && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val hasConnect = ContextCompat.checkSelfPermission(
                context, Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
            if (hasConnect) refreshPrinters()
        } else {
            refreshPrinters()
        }
    }

    val ownerPhotoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pendingCropTarget = "owner"
            pendingCropUri = uri
        }
    }

    val logoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pendingCropTarget = "logo"
            pendingCropUri = uri
        }
    }

    val currentDraftSettings = storeSettings.copy(
        namaWarung = namaWarung,
        alamat = alamat,
        noTelepon = noTelp,
        catatanStruk = catatanStruk,
        logoUrl = logoUrl,
        printerModul = printerModul,
        printerTipe = printerTipe,
        kertasUkuran = kertasUkuran,
        tampilAlamat = tampilAlamat,
        tampilTelp = tampilTelp,
        tampilLogo = tampilLogo,
        printerAddress = selectedPrinterAddr,
        printerName = selectedPrinterName,
        waStoreNumber = waStoreNumber,
        waPreferBusiness = waPreferBusiness
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(SlateBackground)
            .navigationBarsPadding(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Profil Owner
        item {
            SettingsCard(title = "Profil Owner", icon = Icons.Default.Person) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    UserAvatar(fotoUrl = ownerPhotoUrl, name = ownerName, sizeDp = 56)
                    OutlinedButton(
                        onClick = {
                            ownerPhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Ubah Foto Profil")
                    }
                }
                OutlinedTextField(
                    value = ownerName,
                    onValueChange = { ownerName = it },
                    label = { Text("Nama Owner") },
                    placeholder = { Text("Masukkan nama Owner Anda") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("settings_owner_name"),
                    shape = RoundedCornerShape(12.dp)
                )
                Button(
                    onClick = { viewModel.updateOwnerProfile(ownerName, ownerPhotoUrl) {} },
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("settings_save_owner"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Simpan Profil Owner")
                }
            }
        }

        // 2. Kata Sandi Owner
        item {
            SettingsCard(title = "Ubah Kata Sandi Owner", icon = Icons.Default.Lock) {
                OutlinedTextField(
                    value = oldPass,
                    onValueChange = { oldPass = it },
                    label = { Text("Kata Sandi Lama") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
                OutlinedTextField(
                    value = newPass,
                    onValueChange = { newPass = it },
                    label = { Text("Kata Sandi Baru") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
                Button(
                    onClick = {
                        viewModel.changeOwnerPassword(oldPass, newPass) {
                            oldPass = ""
                            newPass = ""
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("settings_change_password"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Perbarui Kata Sandi")
                }
            }
        }

        // 3. Profil Warung / Toko
        item {
            SettingsCard(title = "Profil Warung / Toko", icon = Icons.Default.Store) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ProductThumbnail(fotoUrl = logoUrl, name = namaWarung, modifier = Modifier.size(56.dp))
                    OutlinedButton(
                        onClick = {
                            logoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Upload Logo Toko")
                    }
                }
                OutlinedTextField(
                    value = namaWarung,
                    onValueChange = { namaWarung = it },
                    label = { Text("Nama Warung / Toko") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("settings_store_name"),
                    shape = RoundedCornerShape(12.dp)
                )
                OutlinedTextField(
                    value = alamat,
                    onValueChange = { alamat = it },
                    label = { Text("Alamat Toko") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
                OutlinedTextField(
                    value = noTelp,
                    onValueChange = { noTelp = it.filter { ch -> ch.isDigit() || ch == '+' } },
                    label = { Text("Nomor Telepon / WhatsApp Toko *") },
                    supportingText = {
                        Text(
                            "1 Email = 1 No HP • Bebas Device. Mengganti nomor HP wajib verifikasi kode OTP dari email Owner.",
                            color = SlateTextMuted
                        )
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("settings_store_phone_input"),
                    shape = RoundedCornerShape(12.dp)
                )
                OutlinedButton(
                    onClick = { showChangePhoneOtpDialog = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("settings_change_phone_otp_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Ganti No HP Akun (OTP Email)")
                }
                OutlinedTextField(
                    value = catatanStruk,
                    onValueChange = { catatanStruk = it },
                    label = { Text("Catatan Kaki Struk") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { showReceiptPreview = true },
                        modifier = Modifier.weight(1f).height(48.dp).testTag("settings_preview_receipt"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Receipt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Preview Struk")
                    }
                    Button(
                        onClick = {
                            val ownerAcc = currentUser?.takeIf { it.isOwner }
                                ?: users.firstOrNull { it.isOwner }
                            val ownerEmail = ownerAcc?.email.orEmpty().trim()
                            val existingBound628 = PhoneNormalizer.normalize628(ownerAcc?.activeDevicePhone.orEmpty())
                                .ifBlank { PhoneNormalizer.normalize628(ownerAcc?.noTelepon.orEmpty()) }
                                .ifBlank { PhoneNormalizer.normalize628(storeSettings.noTelepon) }
                            val draftNorm628 = if (noTelp.isNotBlank()) PhoneNormalizer.normalize628(noTelp) else ""

                            if (existingBound628.isNotBlank() && draftNorm628 != existingBound628) {
                                if (draftNorm628.isBlank()) {
                                    viewModel.emitMessage("Format nomor Telepon / WA toko tidak valid. Gunakan 08... atau 628... (10-14 digit).")
                                } else if (ownerEmail.isBlank()) {
                                    viewModel.emitMessage("Email Owner belum terdaftar untuk mengirim kode OTP ganti nomor HP.")
                                } else {
                                    viewModel.requestPhoneChangeOtp(
                                        email = ownerEmail,
                                        newPhone = draftNorm628,
                                        reason = "Ganti nomor HP Owner dari Pengaturan Toko",
                                        onOtpSent = { msg ->
                                            pendingPhoneOtpInput = ""
                                            pendingPhoneOtpIsError = false
                                            pendingPhoneOtpStatus = msg
                                            pendingPhoneChangeTarget = ownerEmail to draftNorm628
                                        },
                                        onError = { err ->
                                            pendingPhoneOtpIsError = true
                                            pendingPhoneOtpStatus = err
                                        }
                                    )
                                }
                            } else {
                                viewModel.saveStoreProfileSettings(
                                    namaWarung = namaWarung,
                                    alamat = alamat,
                                    noTelepon = noTelp,
                                    catatanStruk = catatanStruk
                                )
                            }
                        },
                        modifier = Modifier.weight(1f).height(48.dp).testTag("settings_save_store"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Simpan Toko")
                    }
                }
            }
        }

        // 4. Pengaturan Struk & Printer Thermal
        item {
            SettingsCard(title = "Pengaturan Struk & Printer", icon = Icons.Default.Print) {
                Text("Modul Printer ESC/POS", style = MaterialTheme.typography.titleSmall, color = SlateTextSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf("v1" to "Modul v1 (Teks)", "v2" to "Modul v2 (Grafis)").forEach { (id, label) ->
                        FilterChip(
                            selected = printerModul == id,
                            onClick = { printerModul = id },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PrimaryBlueContainer,
                                selectedLabelColor = PrimaryBlue
                            )
                        )
                    }
                }

                Text("Tipe Koneksi Printer", style = MaterialTheme.typography.titleSmall, color = SlateTextSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FilterChip(
                        selected = printerTipe == "Bluetooth",
                        onClick = { printerTipe = "Bluetooth" },
                        leadingIcon = { Icon(Icons.Default.Bluetooth, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Bluetooth") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PrimaryBlueContainer,
                            selectedLabelColor = PrimaryBlue
                        )
                    )
                    FilterChip(
                        selected = printerTipe == "Thermal USB",
                        onClick = { printerTipe = "Thermal USB" },
                        leadingIcon = { Icon(Icons.Default.Usb, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Thermal USB") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PrimaryBlueContainer,
                            selectedLabelColor = PrimaryBlue
                        )
                    )
                }

                Text("Ukuran Kertas Struk", style = MaterialTheme.typography.titleSmall, color = SlateTextSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf("58mm", "80mm").forEach { size ->
                        FilterChip(
                            selected = kertasUkuran == size,
                            onClick = { kertasUkuran = size },
                            label = { Text(size) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PrimaryBlueContainer,
                                selectedLabelColor = PrimaryBlue
                            )
                        )
                    }
                }

                HorizontalDivider(color = SlateBorder)

                SwitchRow("Tampilkan Logo Toko di Struk", tampilLogo) { tampilLogo = it }
                SwitchRow("Tampilkan Alamat di Struk", tampilAlamat) { tampilAlamat = it }
                SwitchRow("Tampilkan Nomor Telepon di Struk", tampilTelp) { tampilTelp = it }

                HorizontalDivider(color = SlateBorder)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (printerTipe == "Bluetooth") "Perangkat Bluetooth Terpasang" else "Perangkat Thermal USB",
                        style = MaterialTheme.typography.titleSmall
                    )
                    OutlinedButton(
                        onClick = {
                            if (printerTipe == "Bluetooth" && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                btPermissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.BLUETOOTH_CONNECT,
                                        Manifest.permission.BLUETOOTH_SCAN
                                    )
                                )
                            } else {
                                refreshPrinters()
                            }
                        }
                    ) { Text("Scan Ulang") }
                }

                if (devices.isEmpty()) {
                    Text(
                        text = if (printerTipe == "Bluetooth")
                            "Tidak ada perangkat Bluetooth ter-pair (atau izin Bluetooth belum diberikan)."
                        else "Tidak ada printer Thermal USB yang terhubung.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateTextMuted
                    )
                } else {
                    devices.forEach { dev ->
                        val isSelected = selectedPrinterAddr == dev.address
                        Surface(
                            color = if (isSelected) PrimaryBlueContainer else SlateBackground,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, if (isSelected) PrimaryBlue else SlateBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedPrinterAddr = dev.address
                                    selectedPrinterName = dev.name
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(dev.name, style = MaterialTheme.typography.titleSmall)
                                    Text(dev.address, style = MaterialTheme.typography.bodySmall, color = SlateTextMuted)
                                }
                                if (isSelected) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = "Terpilih", tint = PrimaryBlue)
                                }
                            }
                        }
                    }
                }

                if (selectedPrinterAddr.isNotBlank()) {
                    Text(
                        text = "Printer aktif: ${selectedPrinterName.ifBlank { selectedPrinterAddr }} ($selectedPrinterAddr)",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = SuccessGreen
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val requiredPerms = EscPosPrinterManager.requiredBluetoothPermissions()
                            if (printerTipe == "Bluetooth" &&
                                requiredPerms.isNotEmpty() &&
                                !EscPosPrinterManager.hasBluetoothConnectPermission(context)
                            ) {
                                btPermissionLauncher.launch(requiredPerms)
                            } else {
                                viewModel.testPrint(currentDraftSettings)
                            }
                        },
                        modifier = Modifier.weight(1f).height(48.dp).testTag("settings_test_print"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Tes Print")
                    }
                    Button(
                        onClick = {
                            viewModel.savePrinterSettings(
                                printerModul = printerModul,
                                printerTipe = printerTipe,
                                kertasUkuran = kertasUkuran,
                                tampilLogo = tampilLogo,
                                tampilAlamat = tampilAlamat,
                                tampilTelp = tampilTelp,
                                printerAddress = selectedPrinterAddr,
                                printerName = selectedPrinterName
                            )
                        },
                        modifier = Modifier.weight(1f).height(48.dp).testTag("settings_save_printer"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen)
                    ) {
                        Text("Simpan Printer")
                    }
                }
            }
        }

        // 4B. Koneksi WhatsApp (Struk Digital)
        item {
            SettingsCard(title = "Koneksi WhatsApp (Struk Digital)", icon = Icons.Default.Chat) {
                Surface(
                    color = if (waInstallStatus.isConnected) {
                        com.example.ui.theme.SuccessGreenContainer
                    } else {
                        com.example.ui.theme.WarningAmberContainer
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Status: ${waInstallStatus.summaryLabel}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (waInstallStatus.isConnected) SuccessGreen else com.example.ui.theme.WarningAmber,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                OutlinedTextField(
                    value = waStoreNumber,
                    onValueChange = { waStoreNumber = it.filter { ch -> ch.isDigit() || ch == '+' } },
                    label = { Text("Nomor WhatsApp Toko / Admin") },
                    placeholder = { Text("081234567890") },
                    leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("settings_wa_number_input"),
                    shape = RoundedCornerShape(12.dp)
                )

                Text("Aplikasi WhatsApp Utama", style = MaterialTheme.typography.titleSmall, color = SlateTextSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FilterChip(
                        selected = !waPreferBusiness,
                        onClick = { waPreferBusiness = false },
                        label = { Text("WhatsApp") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PrimaryBlueContainer,
                            selectedLabelColor = PrimaryBlue
                        )
                    )
                    FilterChip(
                        selected = waPreferBusiness,
                        onClick = { waPreferBusiness = true },
                        label = { Text("WA Business") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PrimaryBlueContainer,
                            selectedLabelColor = PrimaryBlue
                        )
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { viewModel.testWhatsAppConnection(waStoreNumber, waPreferBusiness) },
                        modifier = Modifier.weight(1f).height(48.dp).testTag("settings_test_wa_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Tes Kirim WA")
                    }
                    Button(
                        onClick = { viewModel.saveWhatsAppConfig(waStoreNumber, waPreferBusiness) },
                        modifier = Modifier.weight(1f).height(48.dp).testTag("settings_save_wa_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen)
                    ) {
                        Text("Hubungkan WA")
                    }
                }
            }
        }

        // 4B-2. Reset Saldo Toko (Pindahan dari Dashboard, khusus Owner)
        item {
            SettingsCard(title = "Reset Saldo Toko", icon = Icons.Default.Warning) {
                Text(
                    text = "Menghapus seluruh riwayat transaksi dan arus kas agar saldo toko kembali ke Rp 0. Membutuhkan verifikasi username & sandi Owner.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateTextSecondary
                )
                OutlinedButton(
                    onClick = { showResetSaldoDialog = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("settings_reset_saldo_button"),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.5.dp, DangerRed),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = DangerRed)
                ) {
                    Icon(Icons.Default.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Reset Saldo", fontWeight = FontWeight.SemiBold)
                }
            }
        }

        // 4C. Server Hosting & Keamanan APK
        item {
            SettingsCard(title = "Server Hosting & Sinkronisasi Cloud", icon = Icons.Default.CloudUpload) {
                val statusLabel = when (val st = serverConnectionStatus) {
                    is com.example.ui.viewmodel.ServerConnectionStatus.ValidConnected -> "Terhubung • ${st.checkedAt}"
                    is com.example.ui.viewmodel.ServerConnectionStatus.Checking -> "Memeriksa koneksi..."
                    is com.example.ui.viewmodel.ServerConnectionStatus.Disconnected -> "Terputus: ${st.reason}"
                    com.example.ui.viewmodel.ServerConnectionStatus.NotConfigured -> "Siap (${keepAliveStatus.lastMessage.ifBlank { "Belum diuji" }})"
                }
                val clientKeyLabel = if (apiClientKey.isBlank()) "Tidak diset (bebas)" else "Aktif (tersimpan)"
                Text(
                    text = "Endpoint API: $apiBaseUrl\nClient Key (X-Client-Key): $clientKeyLabel\nStatus: $statusLabel",
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateTextSecondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { viewModel.pingServerNow() },
                        modifier = Modifier.weight(1f).height(48.dp).testTag("settings_ping_server_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Ping Server")
                    }
                    Button(
                        onClick = { viewModel.syncDatabase() },
                        modifier = Modifier.weight(1f).height(48.dp).testTag("settings_sync_server_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)
                    ) {
                        Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Sinkron")
                    }
                }
                OutlinedButton(
                    onClick = { showServerConfigDialog = true },
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("settings_server_config_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Atur URL Server & Client Key")
                }
                HorizontalDivider(color = SlateBorder)
                Text(
                    text = "Package ID: ${BuildConfig.APPLICATION_ID} • Versi ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateTextSecondary
                )
                Text(
                    text = "• HTTPS-Only Network Security (Cleartext diblokir)\n• Tanpa izin Storage/Install berbahaya (Photo Picker & SAF)\n• Backup cloud tidak terenkripsi dinonaktifkan (allowBackup=false)\n• Visibilitas paket WhatsApp scoped sesuai kebijakan Google Play",
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateTextPrimary
                )
            }
        }

        // 4D. Retensi Riwayat Lokal (90-180 Hari)
        item {
            SettingsCard(title = "Retensi Riwayat Lokal (90–180 Hari)", icon = Icons.Default.History) {
                Text(
                    text = "Transaksi yang sudah tersinkron ke cloud lebih lama dari batas hari pilihan akan otomatis dibersihkan dari penyimpanan lokal untuk menjaga performa aplikasi. Pesanan Pending/Hutang tetap dipertahankan.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateTextSecondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(90, 120, 150, 180).forEach { days ->
                        FilterChip(
                            selected = retentionDays == days,
                            onClick = { viewModel.saveTransactionRetentionDays(days) },
                            label = { Text("$days Hari") },
                            modifier = Modifier.testTag("settings_retention_${days}"),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PrimaryBlueContainer,
                                selectedLabelColor = PrimaryBlue
                            )
                        )
                    }
                }
            }
        }

        // 5. Logout dari Akun
        item {
            Button(
                onClick = onLogout,
                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("settings_logout_button"),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = DangerRed)
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Logout dari Akun", fontWeight = FontWeight.Bold)
            }
        }
    }

    pendingCropUri?.let { cropSrc ->
        ImageCropDialog(
            imageUri = cropSrc,
            title = if (pendingCropTarget == "logo") "Sesuaikan Area Logo Toko" else "Sesuaikan Foto Owner",
            onDismiss = {
                pendingCropUri = null
                pendingCropTarget = ""
            },
            onCropped = { croppedUri ->
                val target = pendingCropTarget
                pendingCropUri = null
                pendingCropTarget = ""
                if (target == "logo") {
                    viewModel.uploadImage(croppedUri, "logo") { url ->
                        logoUrl = url
                        tampilLogo = true
                        viewModel.saveStoreLogoUrl(url)
                    }
                } else {
                    viewModel.uploadImage(croppedUri, "owner") { url -> ownerPhotoUrl = url }
                }
            }
        )
    }

    if (showResetSaldoDialog) {
        ResetSaldoDialog(
            onDismiss = { showResetSaldoDialog = false },
            onConfirm = { username, password ->
                viewModel.resetSaldoWithOwnerVerification(username, password) {
                    showResetSaldoDialog = false
                }
            }
        )
    }

    if (showServerConfigDialog) {
        var draftServerUrl by remember(apiBaseUrl) { mutableStateOf(apiBaseUrl) }
        var draftClientKey by remember(apiClientKey) { mutableStateOf(apiClientKey) }
        var isTestingDialog by remember { mutableStateOf(false) }
        var dialogTestResult by remember { mutableStateOf<String?>(null) }
        var dialogTestIsError by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showServerConfigDialog = false },
            title = { Text("Pengaturan Server & Client Key") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Samakan X-Client-Key dengan 'api_client_key' di api/config.php hosting Anda (kosongkan jika tidak diaktifkan).",
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateTextSecondary
                    )
                    OutlinedTextField(
                        value = draftServerUrl,
                        onValueChange = {
                            draftServerUrl = it
                            dialogTestResult = null
                        },
                        label = { Text("URL Server Hosting") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("settings_server_url_input")
                    )
                    OutlinedTextField(
                        value = draftClientKey,
                        onValueChange = {
                            draftClientKey = it
                            dialogTestResult = null
                        },
                        label = { Text("X-Client-Key (Opsional)") },
                        placeholder = { Text("Kosongkan jika bebas") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("settings_client_key_input")
                    )
                    if (!dialogTestResult.isNullOrBlank()) {
                        Surface(
                            color = if (dialogTestIsError) {
                                com.example.ui.theme.DangerRedContainer
                            } else {
                                com.example.ui.theme.SuccessGreenContainer
                            },
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = dialogTestResult.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (dialogTestIsError) {
                                    com.example.ui.theme.OnDangerRedContainer
                                } else {
                                    com.example.ui.theme.OnSuccessGreenContainer
                                },
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            if (isTestingDialog) return@OutlinedButton
                            isTestingDialog = true
                            dialogTestResult = null
                            viewModel.testServerConnectionInline(
                                serverUrl = draftServerUrl,
                                clientKey = draftClientKey,
                                onSuccess = { latency, normalized ->
                                    isTestingDialog = false
                                    draftServerUrl = normalized
                                    dialogTestIsError = false
                                    dialogTestResult = "Terhubung ke $normalized (${latency}ms) • X-Client-Key valid."
                                },
                                onError = { err ->
                                    isTestingDialog = false
                                    dialogTestIsError = true
                                    dialogTestResult = err
                                }
                            )
                        },
                        enabled = !isTestingDialog,
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("settings_dialog_test_connection_button")
                    ) {
                        Text(if (isTestingDialog) "Menguji Koneksi..." else "Tes Koneksi")
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.saveHostingServerSettings(draftServerUrl, draftClientKey) {
                            showServerConfigDialog = false
                            viewModel.verifyServerConnection(silent = false)
                        }
                    },
                    modifier = Modifier.height(48.dp).testTag("settings_server_config_save_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)
                ) {
                    Text("Simpan & Uji")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showServerConfigDialog = false },
                    modifier = Modifier.height(48.dp)
                ) {
                    Text("Batal")
                }
            }
        )
    }

    if (showReceiptPreview) {
        val sampleTrx = TransactionRecord(
            idTransaksi = "TRX-PREVIEW-001",
            tanggal = Formatters.todayDate(),
            waktu = Formatters.currentTime(),
            kasir = ownerName,
            metodePesanan = "Bayar Langsung",
            metodeBayar = "Tunai",
            totalHarga = 45000L,
            bayar = 50000L,
            kembalian = 5000L,
            status = "Selesai",
            detailItemJson = TransactionRecord.encodeDetailJson(
                items = listOf(
                    CartItem("1", "8991001", "Es Kopi Susu Aren", 18000L, 2, "cup"),
                    CartItem("2", "8991002", "Roti Bakar Cokelat", 9000L, 1, "pcs")
                )
            )
        )
        ReceiptPreviewDialog(
            transaction = sampleTrx,
            settings = currentDraftSettings,
            onDismiss = { showReceiptPreview = false },
            onPrintClick = { viewModel.testPrint(currentDraftSettings) }
        )
    }

    pendingPhoneChangeTarget?.let { (ownerEmail, targetPhone628) ->
        AlertDialog(
            onDismissRequest = { pendingPhoneChangeTarget = null },
            title = { Text("Verifikasi OTP Ganti Nomor HP") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Masukkan kode OTP 6 digit yang dikirim ke email $ownerEmail untuk mengganti nomor HP ke $targetPhone628.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateTextSecondary
                    )
                    if (!pendingPhoneOtpStatus.isNullOrBlank()) {
                        Surface(
                            color = if (pendingPhoneOtpIsError) DangerRedContainer else SuccessGreenContainer,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = pendingPhoneOtpStatus.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (pendingPhoneOtpIsError) OnDangerRedContainer else OnSuccessGreenContainer,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                    OutlinedTextField(
                        value = pendingPhoneOtpInput,
                        onValueChange = { raw -> pendingPhoneOtpInput = raw.filter(Char::isDigit).take(6) },
                        label = { Text("Kode OTP Email (6 Digit) *") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth().testTag("settings_phone_otp_input")
                    )
                    TextButton(
                        onClick = {
                            viewModel.requestPhoneChangeOtp(
                                email = ownerEmail,
                                newPhone = targetPhone628,
                                reason = "Kirim ulang OTP ganti nomor HP Owner",
                                onOtpSent = { msg ->
                                    pendingPhoneOtpIsError = false
                                    pendingPhoneOtpStatus = msg
                                },
                                onError = { err ->
                                    pendingPhoneOtpIsError = true
                                    pendingPhoneOtpStatus = err
                                }
                            )
                        },
                        modifier = Modifier.height(48.dp).testTag("settings_phone_otp_resend_button")
                    ) {
                        Text("Kirim Ulang OTP")
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.verifyPhoneChangeOtp(
                            email = ownerEmail,
                            newPhone = targetPhone628,
                            otpCode = pendingPhoneOtpInput,
                            onSuccess = {
                                val normalized08 = PhoneNormalizer.normalize08OrNull(targetPhone628) ?: targetPhone628
                                noTelp = normalized08
                                pendingPhoneChangeTarget = null
                                viewModel.saveStoreProfileSettings(
                                    namaWarung = namaWarung,
                                    alamat = alamat,
                                    noTelepon = normalized08,
                                    catatanStruk = catatanStruk
                                )
                            },
                            onError = { err ->
                                pendingPhoneOtpIsError = true
                                pendingPhoneOtpStatus = err
                            }
                        )
                    },
                    enabled = pendingPhoneOtpInput.length == 6,
                    modifier = Modifier.height(48.dp).testTag("settings_phone_otp_verify_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)
                ) {
                    Text("Verifikasi & Simpan")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingPhoneChangeTarget = null },
                    modifier = Modifier.height(48.dp)
                ) {
                    Text("Batal")
                }
            }
        )
    }

    if (showChangePhoneOtpDialog) {
        val ownerEmail = remember(currentUser, users) {
            val ownerAcc = currentUser?.takeIf { it.isOwner } ?: users.firstOrNull { it.isOwner }
            ownerAcc?.email.orEmpty().trim()
        }
        DeviceTransferRequestDialog(
            viewModel = viewModel,
            initialEmail = ownerEmail,
            initialNewPhone = "",
            initialDeviceLabel = "Pengaturan Toko",
            onDismiss = { showChangePhoneOtpDialog = false },
            onTransferCompleted = { _, transferredPhone ->
                val normalized08 = PhoneNormalizer.normalize08OrNull(transferredPhone) ?: transferredPhone
                noTelp = normalized08
                showChangePhoneOtpDialog = false
                viewModel.saveStoreProfileSettings(
                    namaWarung = namaWarung,
                    alamat = alamat,
                    noTelepon = normalized08,
                    catatanStruk = catatanStruk
                )
            }
        )
    }
}

@Composable
private fun SettingsCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    content: @Composable () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = PureWhite),
        border = BorderStroke(1.dp, SlateBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = PrimaryBlue)
                Spacer(Modifier.width(8.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, color = SlateTextPrimary)
            }
            content()
        }
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = SlateTextPrimary, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
