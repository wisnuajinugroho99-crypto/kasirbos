package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.model.CashierDeviceRecord
import com.example.domain.model.DeviceAuditLogRecord
import com.example.domain.model.DeviceTransferRequestRecord
import com.example.domain.model.EmailNormalizer
import com.example.domain.model.PhoneNormalizer
import com.example.domain.model.UserAccount
import com.example.ui.components.UserAvatar
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DangerRedContainer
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
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberContainer
import com.example.ui.viewmodel.KasirViewModel

@Composable
fun CashierManagementScreen(viewModel: KasirViewModel) {
    val users by viewModel.users.collectAsStateWithLifecycle()
    val cashierDevices by viewModel.cashierDevices.collectAsStateWithLifecycle()
    val transferRequests by viewModel.deviceTransferRequests.collectAsStateWithLifecycle()
    val auditLogs by viewModel.deviceAuditLogs.collectAsStateWithLifecycle()
    val cashiers = remember(users) { users.filter { !it.isAdmin } }
    val pendingRequestCount = remember(transferRequests) {
        transferRequests.count { it.status.equals("PENDING", ignoreCase = true) }
    }

    LaunchedEffect(Unit) {
        viewModel.refreshAdminDeviceOverview()
    }

    var showDialog by remember { mutableStateOf(false) }
    var editingCashier by remember { mutableStateOf<UserAccount?>(null) }
    var generatedTokenPopup by remember { mutableStateOf<Triple<String, String, String>?>(null) } // nama, username, token
    var transferTargetCashier by remember { mutableStateOf<UserAccount?>(null) }
    var showAuditOverviewDialog by remember { mutableStateOf(false) }

    val clipboardManager = LocalClipboardManager.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SlateBackground)
    ) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Daftar Akun Karyawan (${cashiers.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = SlateTextPrimary
                    )
                    OutlinedButton(
                        onClick = {
                            viewModel.refreshAdminDeviceOverview()
                            showAuditOverviewDialog = true
                        },
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("admin_device_audit_button"),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (pendingRequestCount > 0) "Audit & Transfer ($pendingRequestCount)" else "Audit & Perangkat",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            if (cashiers.isEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = PureWhite),
                        border = BorderStroke(1.dp, SlateBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Belum ada akun karyawan. Klik 'Tambah Karyawan Baru' di bawah untuk membuat akun Karyawan.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SlateTextSecondary,
                            modifier = Modifier.padding(20.dp)
                        )
                    }
                }
            } else {
                items(cashiers, key = { it.id }) { kasir ->
                    val boundDevice = remember(cashierDevices, kasir.activeDevicePhone, kasir.email) {
                        cashierDevices.firstOrNull {
                            (kasir.activeDevicePhone.isNotBlank() && it.devicePhone == kasir.activeDevicePhone) ||
                                (kasir.email.isNotBlank() && it.boundEmail.equals(kasir.email, ignoreCase = true) && it.isActiveBound)
                        }
                    }
                    val activePhone = kasir.activeDevicePhone.ifBlank { boundDevice?.devicePhone.orEmpty() }
                    val isBlocked = kasir.isBlocked || (boundDevice?.isBlocked == true)

                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = PureWhite),
                        border = BorderStroke(1.dp, if (isBlocked) DangerRed.copy(alpha = 0.45f) else SlateBorder)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                UserAvatar(fotoUrl = kasir.fotoUrl, name = kasir.nama, sizeDp = 48)
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(kasir.nama, style = MaterialTheme.typography.titleMedium, color = SlateTextPrimary)
                                    if (kasir.email.isNotBlank()) {
                                        Text(
                                            text = "Email: ${kasir.email}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = SlateTextSecondary
                                        )
                                    }
                                    Text(
                                        buildString {
                                            if (kasir.username.isNotBlank()) {
                                                append("Username: ${kasir.username} • ")
                                            }
                                            append("Token: ${kasir.tokenKasir.ifBlank { "KASIR-XXXXXX" }}")
                                            if (kasir.noTelepon.isNotBlank()) {
                                                append(" • HP: ${kasir.noTelepon}")
                                            }
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = PrimaryBlue,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        val token = kasir.tokenKasir.ifBlank { "KASIR-000000" }
                                        clipboardManager.setText(AnnotatedString(token))
                                        viewModel.emitMessage("Token berhasil disalin!")
                                    },
                                    modifier = Modifier.testTag("cashier_copy_token_${kasir.id}")
                                ) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = "Salin Token", tint = PrimaryBlue)
                                }
                                IconButton(
                                    onClick = {
                                        viewModel.resetCashierToken(kasir.id) { newToken ->
                                            clipboardManager.setText(AnnotatedString(newToken))
                                            generatedTokenPopup = Triple(kasir.nama, kasir.username, newToken)
                                        }
                                    },
                                    modifier = Modifier.testTag("cashier_reset_token_${kasir.id}")
                                ) {
                                    Icon(Icons.Default.Refresh, contentDescription = "Reset Token", tint = PrimaryBlue)
                                }
                                IconButton(
                                    onClick = {
                                        editingCashier = kasir
                                        showDialog = true
                                    },
                                    modifier = Modifier.testTag("cashier_edit_${kasir.id}")
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit Karyawan", tint = PrimaryBlue)
                                }
                                IconButton(
                                    onClick = { viewModel.deleteCashier(kasir) },
                                    modifier = Modifier.testTag("cashier_delete_${kasir.id}")
                                ) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = "Hapus Karyawan", tint = DangerRed)
                                }
                            }

                            Surface(
                                color = when {
                                    isBlocked -> DangerRedContainer
                                    activePhone.isNotBlank() -> SuccessGreenContainer
                                    else -> SlateBackground
                                },
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = when {
                                        isBlocked -> "Status: DIBLOKIR (${activePhone.ifBlank { "Belum terikat" }})"
                                        activePhone.isNotBlank() -> "1 Email = 1 No HP ($activePhone) • Bebas Device"
                                        else -> "Belum mengikat nomor HP (auto-bind 1:1 saat login pertama)."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    color = when {
                                        isBlocked -> OnDangerRedContainer
                                        activePhone.isNotBlank() -> OnSuccessGreenContainer
                                        else -> SlateTextSecondary
                                    },
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (activePhone.isNotBlank()) {
                                    OutlinedButton(
                                        onClick = {
                                            viewModel.adminUnbindCashierDevice(
                                                cashierEmail = kasir.email,
                                                devicePhone = activePhone
                                            )
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .defaultMinSize(minHeight = 48.dp)
                                            .testTag("cashier_unbind_${kasir.id}"),
                                        shape = RoundedCornerShape(8.dp),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Icon(Icons.Default.LinkOff, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Unbind", style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                                OutlinedButton(
                                    onClick = { transferTargetCashier = kasir },
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("cashier_transfer_${kasir.id}"),
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Icon(Icons.Default.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Ganti No HP", style = MaterialTheme.typography.labelMedium)
                                }
                                OutlinedButton(
                                    onClick = {
                                        viewModel.adminSetCashierOrDeviceBlocked(
                                            cashierEmail = kasir.email,
                                            devicePhone = activePhone,
                                            blocked = !isBlocked
                                        )
                                    },
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        contentColor = if (isBlocked) SuccessGreen else DangerRed
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("cashier_block_toggle_${kasir.id}"),
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isBlocked) Icons.Default.CheckCircle else Icons.Default.Block,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (isBlocked) "Aktifkan" else "Blokir", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }
        }

        Surface(
            color = PureWhite,
            shadowElevation = 8.dp,
            border = BorderStroke(1.dp, SlateBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Button(
                onClick = {
                    editingCashier = null
                    showDialog = true
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .navigationBarsPadding()
                    .height(52.dp)
                    .testTag("cashier_add_button"),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)
            ) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Tambah Karyawan Baru", fontWeight = FontWeight.SemiBold)
            }
        }
    }

    if (showDialog) {
        CashierFormDialog(
            initial = editingCashier,
            viewModel = viewModel,
            onDismiss = { showDialog = false },
            onSave = { nama, username, password, confirmPassword, noTelepon, fotoUrl, email ->
                viewModel.saveCashier(
                    existingId = editingCashier?.id,
                    nama = nama,
                    username = username,
                    password = password,
                    confirmPassword = confirmPassword,
                    noTelepon = noTelepon,
                    fotoUrl = fotoUrl,
                    email = email
                ) { token ->
                    showDialog = false
                    generatedTokenPopup = Triple(nama.trim(), username.trim(), token)
                    clipboardManager.setText(AnnotatedString(token))
                }
            }
        )
    }

    transferTargetCashier?.let { target ->
        AdminTransferDeviceDialog(
            viewModel = viewModel,
            cashier = target,
            onDismiss = { transferTargetCashier = null },
            onConfirmTransfer = { newPhone, newLabel, otpCode, onErr ->
                viewModel.adminTransferCashierDevice(
                    cashierEmail = target.email,
                    newDevicePhone = newPhone,
                    newDeviceLabel = newLabel,
                    otpCode = otpCode,
                    onDone = { transferTargetCashier = null },
                    onError = onErr
                )
            }
        )
    }

    if (showAuditOverviewDialog) {
        AdminDeviceAuditDialog(
            devices = cashierDevices,
            requests = transferRequests,
            logs = auditLogs,
            onApproveTransfer = { req ->
                val matched = cashiers.firstOrNull { it.email.equals(req.cashierEmail, true) }
                showAuditOverviewDialog = false
                if (matched != null) {
                    transferTargetCashier = matched
                } else {
                    viewModel.emitMessage("Gunakan menu Ganti No HP dengan OTP email ${req.cashierEmail}.")
                }
            },
            onUnbindDevice = { dev ->
                viewModel.adminUnbindCashierDevice(
                    cashierEmail = dev.boundEmail,
                    devicePhone = dev.devicePhone
                )
            },
            onDismiss = { showAuditOverviewDialog = false }
        )
    }

    generatedTokenPopup?.let { (empName, empUsername, empToken) ->
        AlertDialog(
            onDismissRequest = { generatedTokenPopup = null },
            title = { Text("Akses Login Karyawan Siap") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Berikan Username, Kata Sandi, dan Token berikut kepada ${empName.ifBlank { "karyawan" }} untuk login:")
                    Surface(
                        color = SlateBackground,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, SlateBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (empUsername.isNotBlank()) {
                                Text(
                                    text = "Username: $empUsername",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = SlateTextPrimary
                                )
                            }
                            Text(
                                text = empToken,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = PrimaryBlue,
                                modifier = Modifier.testTag("cashier_generated_token_text")
                            )
                        }
                    }
                    Text("Token telah disalin otomatis ke clipboard.", style = MaterialTheme.typography.bodySmall, color = SlateTextMuted)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        clipboardManager.setText(AnnotatedString(empToken))
                        generatedTokenPopup = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)
                ) {
                    Text("Salin Token & Tutup")
                }
            }
        )
    }
}

@Composable
private fun AdminTransferDeviceDialog(
    viewModel: KasirViewModel,
    cashier: UserAccount,
    onDismiss: () -> Unit,
    onConfirmTransfer: (newPhone: String, newLabel: String, otpCode: String, onError: (String) -> Unit) -> Unit
) {
    val existingPhone = remember(cashier) {
        PhoneNormalizer.normalize628(cashier.activeDevicePhone)
            .ifBlank { PhoneNormalizer.normalize628(cashier.noTelepon) }
    }
    val requiresOtp = existingPhone.isNotBlank()
    var newPhone by remember { mutableStateOf("") }
    var newLabel by remember { mutableStateOf("Bebas Device") }
    var otpSent by remember { mutableStateOf(false) }
    var otpCode by remember { mutableStateOf("") }
    var statusMsg by remember { mutableStateOf<String?>(null) }
    var statusIsError by remember { mutableStateOf(false) }
    val normPhone = remember(newPhone) { PhoneNormalizer.normalize628(newPhone) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Ganti Nomor HP Kasir (OTP Email)") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = if (requiresOtp) {
                        "1 Email = 1 No HP • Bebas Device. Mengganti nomor HP ${cashier.nama} ($existingPhone) wajib verifikasi OTP 6 digit ke email ${cashier.email.ifBlank { cashier.username }}."
                    } else {
                        "Ikat nomor HP 1:1 untuk akun ${cashier.nama} (${cashier.email.ifBlank { cashier.username }})."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateTextSecondary
                )
                if (!statusMsg.isNullOrBlank()) {
                    Surface(
                        color = if (statusIsError) DangerRedContainer else SuccessGreenContainer,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth().testTag("admin_transfer_status_banner")
                    ) {
                        Text(
                            text = statusMsg.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (statusIsError) OnDangerRedContainer else OnSuccessGreenContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
                OutlinedTextField(
                    value = newPhone,
                    onValueChange = { raw -> newPhone = raw.filter { ch -> ch.isDigit() || ch == '+' } },
                    label = { Text("Nomor HP Baru (08... / 628...) *") },
                    singleLine = true,
                    enabled = !otpSent,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    isError = newPhone.isNotBlank() && normPhone.isBlank(),
                    modifier = Modifier.fillMaxWidth().testTag("admin_transfer_phone_input")
                )
                if (requiresOtp && otpSent) {
                    OutlinedTextField(
                        value = otpCode,
                        onValueChange = { raw -> otpCode = raw.filter(Char::isDigit).take(6) },
                        label = { Text("Kode OTP dari Email Kasir (6 Digit) *") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth().testTag("admin_transfer_otp_input")
                    )
                    TextButton(
                        onClick = {
                            statusMsg = null
                            viewModel.requestPhoneChangeOtp(
                                email = cashier.email,
                                newPhone = normPhone,
                                reason = "Admin ganti nomor HP kasir",
                                deviceLabel = newLabel,
                                onOtpSent = { msg ->
                                    statusIsError = false
                                    statusMsg = msg
                                },
                                onError = { err ->
                                    statusIsError = true
                                    statusMsg = err
                                }
                            )
                        },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("admin_transfer_resend_otp_button")
                    ) {
                        Text("Kirim Ulang Kode OTP")
                    }
                }
            }
        },
        confirmButton = {
            if (requiresOtp && !otpSent) {
                Button(
                    onClick = {
                        statusMsg = null
                        viewModel.requestPhoneChangeOtp(
                            email = cashier.email,
                            newPhone = normPhone,
                            reason = "Admin ganti nomor HP kasir",
                            deviceLabel = newLabel,
                            onOtpSent = { msg ->
                                statusIsError = false
                                statusMsg = msg
                                otpSent = true
                            },
                            onError = { err ->
                                statusIsError = true
                                statusMsg = err
                            }
                        )
                    },
                    enabled = normPhone.isNotBlank() && cashier.email.isNotBlank() && normPhone != existingPhone,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("admin_transfer_send_otp_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)
                ) {
                    Text("Kirim OTP ke Email")
                }
            } else {
                Button(
                    onClick = {
                        statusMsg = null
                        onConfirmTransfer(normPhone, newLabel, otpCode) { err ->
                            statusIsError = true
                            statusMsg = err
                        }
                    },
                    enabled = normPhone.isNotBlank() && cashier.email.isNotBlank() && (!requiresOtp || otpCode.length == 6),
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("admin_transfer_confirm_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)
                ) {
                    Text(if (requiresOtp) "Verifikasi OTP & Ganti No HP" else "Ikat Nomor HP 1:1")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

@Composable
private fun AdminDeviceAuditDialog(
    devices: List<CashierDeviceRecord>,
    requests: List<DeviceTransferRequestRecord>,
    logs: List<DeviceAuditLogRecord>,
    onApproveTransfer: (DeviceTransferRequestRecord) -> Unit,
    onUnbindDevice: (CashierDeviceRecord) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Status 1 Email = 1 No HP & Audit Log") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Permintaan Ganti Nomor HP (${requests.size})", style = MaterialTheme.typography.titleSmall, color = PrimaryBlue)
                if (requests.isEmpty()) {
                    Text("Belum ada riwayat permintaan ganti nomor HP.", style = MaterialTheme.typography.bodySmall, color = SlateTextMuted)
                } else {
                    requests.take(10).forEach { req ->
                        Surface(
                            color = SlateBackground,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, SlateBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("${req.cashierEmail} -> ${req.requestedDevicePhone}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                Text("Status: ${req.status} • Alasan: ${req.reason.ifBlank { "-" }}", style = MaterialTheme.typography.bodySmall, color = SlateTextSecondary)
                                if (req.status.equals("PENDING", ignoreCase = true)) {
                                    OutlinedButton(
                                        onClick = { onApproveTransfer(req) },
                                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                    ) {
                                        Text("Verifikasi OTP Email Kasir")
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider()
                Text("Perangkat Terdaftar (${devices.size})", style = MaterialTheme.typography.titleSmall, color = PrimaryBlue)
                if (devices.isEmpty()) {
                    Text("Belum ada perangkat terikat.", style = MaterialTheme.typography.bodySmall, color = SlateTextMuted)
                } else {
                    devices.forEach { dev ->
                        Surface(
                            color = SlateBackground,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, SlateBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${dev.devicePhone} (${dev.statusDevice})", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                    Text("Email: ${dev.boundEmail.ifBlank { "-" }} • ${dev.deviceLabel}", style = MaterialTheme.typography.bodySmall, color = SlateTextSecondary)
                                }
                                if (dev.isActiveBound) {
                                    TextButton(onClick = { onUnbindDevice(dev) }) {
                                        Text("Unbind", color = DangerRed)
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider()
                Text("Audit Aktivitas (${logs.size})", style = MaterialTheme.typography.titleSmall, color = PrimaryBlue)
                if (logs.isEmpty()) {
                    Text("Belum ada log audit.", style = MaterialTheme.typography.bodySmall, color = SlateTextMuted)
                } else {
                    logs.take(15).forEach { log ->
                        Surface(
                            color = PureWhite,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, SlateBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(8.dp)) {
                                Text("${log.eventType} (${log.status})", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = PrimaryBlue)
                                Text("${log.cashierEmail.ifBlank { "-" }} • ${log.devicePhone.ifBlank { "-" }}", style = MaterialTheme.typography.bodySmall, color = SlateTextPrimary)
                                if (log.detail.isNotBlank()) {
                                    Text(log.detail, style = MaterialTheme.typography.bodySmall, color = SlateTextSecondary)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Tutup") }
        }
    )
}

@Composable
private fun CashierFormDialog(
    initial: UserAccount?,
    viewModel: KasirViewModel,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String, String, String) -> Unit
) {
    val sanitizedInitialPassword = remember(initial) {
        initial?.password?.takeIf { !it.startsWith("$2") }.orEmpty()
    }
    var nama by remember { mutableStateOf(initial?.nama ?: "") }
    var email by remember { mutableStateOf(initial?.email ?: "") }
    var username by remember { mutableStateOf(initial?.username ?: "") }
    var password by remember { mutableStateOf(sanitizedInitialPassword) }
    var confirmPassword by remember { mutableStateOf(sanitizedInitialPassword) }
    var noTelepon by remember { mutableStateOf(initial?.noTelepon ?: "") }
    var fotoUrl by remember { mutableStateOf(initial?.fotoUrl ?: "") }
    var showPass by remember { mutableStateOf(false) }
    var showConfirmPass by remember { mutableStateOf(false) }

    val users by viewModel.users.collectAsStateWithLifecycle()
    val trimmedUsername = username.trim()
    val normEmail = remember(email) { EmailNormalizer.normalizeStrict(email) }
    val duplicateUser = remember(users, trimmedUsername, initial?.id) {
        if (trimmedUsername.isEmpty()) {
            null
        } else {
            users.firstOrNull {
                it.id != initial?.id && it.username.trim().equals(trimmedUsername, ignoreCase = true)
            }
        }
    }
    val duplicateEmailUser = remember(users, normEmail, initial?.id) {
        if (normEmail.isEmpty()) null else users.firstOrNull {
            it.id != initial?.id && EmailNormalizer.normalizeStrict(it.email) == normEmail
        }
    }
    val isDuplicateUsername = duplicateUser != null
    val isDuplicateEmail = duplicateEmailUser != null
    val emailFormatValid = email.isBlank() || normEmail.isNotBlank()

    val phoneValid = PhoneNormalizer.isValidIndonesianPhone(noTelepon)

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.uploadImage(uri, "kasir") { url ->
                fotoUrl = url
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Tambah Akun Karyawan" else "Edit Akun Karyawan") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = nama,
                    onValueChange = { nama = it },
                    label = { Text("Nama Lengkap Karyawan") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("cashier_name_input")
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Email Kasir (Gmail) — Ikatan 1:1 *") },
                    placeholder = { Text("kasir1@gmail.com") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    isError = !emailFormatValid || isDuplicateEmail,
                    supportingText = {
                        when {
                            isDuplicateEmail -> Text("Email '$normEmail' sudah dipakai akun kasir lain.", color = DangerRed)
                            !emailFormatValid -> Text("Masukkan format email yang valid.", color = DangerRed)
                            else -> Text("1 Email hanya dapat mengikat 1 nomor HP perangkat kasir.")
                        }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("cashier_email_input")
                )
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text("Username Login Karyawan") },
                    singleLine = true,
                    isError = isDuplicateUsername,
                    supportingText = if (isDuplicateUsername) {
                        {
                            Text(
                                text = "Username '$trimmedUsername' sudah dipakai. Silakan buat username lain.",
                                color = DangerRed
                            )
                        }
                    } else null,
                    modifier = Modifier.fillMaxWidth().testTag("cashier_username_input")
                )
                if (isDuplicateUsername) {
                    Surface(
                        color = DangerRedContainer,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, DangerRed.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("cashier_duplicate_username_warning")
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.WarningAmber,
                                contentDescription = null,
                                tint = DangerRed,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Username '$trimmedUsername' sudah dipakai oleh ${duplicateUser?.nama ?: "akun lain"}. Silakan buat username lain.",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = DangerRed
                            )
                        }
                    }
                }
                val isNewEmployee = initial == null
                val passwordMismatch = password != confirmPassword
                val passwordValid = if (isNewEmployee) {
                    password.isNotEmpty() && !passwordMismatch
                } else {
                    (password.isEmpty() && confirmPassword.isEmpty()) || (password.isNotEmpty() && !passwordMismatch)
                }
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text(if (isNewEmployee) "Kata Sandi *" else "Kata Sandi Baru (Opsional)") },
                    singleLine = true,
                    trailingIcon = {
                        IconButton(onClick = { showPass = !showPass }) {
                            Icon(
                                imageVector = if (showPass) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (showPass) "Sembunyikan kata sandi" else "Tampilkan kata sandi"
                            )
                        }
                    },
                    visualTransformation = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    supportingText = if (!isNewEmployee && password.isEmpty() && confirmPassword.isEmpty()) {
                        { Text("Kosongkan jika tidak ingin mengganti kata sandi.") }
                    } else null,
                    modifier = Modifier.fillMaxWidth().testTag("cashier_password_input")
                )
                OutlinedTextField(
                    value = confirmPassword,
                    onValueChange = { confirmPassword = it },
                    label = { Text(if (isNewEmployee) "Konfirmasi Kata Sandi *" else "Konfirmasi Kata Sandi Baru") },
                    singleLine = true,
                    isError = (password.isNotEmpty() || confirmPassword.isNotEmpty()) && passwordMismatch,
                    trailingIcon = {
                        IconButton(onClick = { showConfirmPass = !showConfirmPass }) {
                            Icon(
                                imageVector = if (showConfirmPass) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (showConfirmPass) "Sembunyikan konfirmasi kata sandi" else "Tampilkan konfirmasi kata sandi"
                            )
                        }
                    },
                    supportingText = if ((password.isNotEmpty() || confirmPassword.isNotEmpty()) && passwordMismatch) {
                        {
                            Text(
                                text = "Kata sandi dan konfirmasi kata sandi harus sama.",
                                color = DangerRed
                            )
                        }
                    } else null,
                    visualTransformation = if (showConfirmPass) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth().testTag("cashier_confirm_password_input")
                )
                val existingBoundPhone = remember(initial) {
                    PhoneNormalizer.normalize628(initial?.activeDevicePhone.orEmpty())
                        .ifBlank { PhoneNormalizer.normalize628(initial?.noTelepon.orEmpty()) }
                }
                val phoneLockedForOtp = initial != null && existingBoundPhone.isNotBlank()
                OutlinedTextField(
                    value = noTelepon,
                    onValueChange = { if (!phoneLockedForOtp) noTelepon = it },
                    label = { Text("Nomor WhatsApp / HP (08...)") },
                    singleLine = true,
                    enabled = !phoneLockedForOtp,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    isError = noTelepon.isNotBlank() && !phoneValid,
                    supportingText = if (phoneLockedForOtp) {
                        {
                            Text("Untuk mengganti nomor HP kasir, wajib OTP email melalui tombol 'Ganti No HP' pada kartu kasir.")
                        }
                    } else null,
                    modifier = Modifier.fillMaxWidth().testTag("cashier_phone_input")
                )
            }
        },
        confirmButton = {
            val isNewEmployee = initial == null
            val passwordMismatch = password != confirmPassword
            val passwordReady = if (isNewEmployee) {
                password.isNotEmpty() && !passwordMismatch
            } else {
                (password.isEmpty() && confirmPassword.isEmpty()) || (password.isNotEmpty() && !passwordMismatch)
            }
            val fieldsComplete = nama.trim().isNotEmpty() &&
                trimmedUsername.isNotEmpty() &&
                normEmail.isNotEmpty() &&
                !isDuplicateEmail &&
                passwordReady &&
                phoneValid
            Button(
                onClick = {
                    when {
                        isDuplicateUsername -> {
                            viewModel.emitMessage("Username '$trimmedUsername' sudah dipakai oleh ${duplicateUser?.nama ?: "akun lain"}. Silakan buat username lain.")
                        }
                        isDuplicateEmail -> {
                            viewModel.emitMessage("Email '$normEmail' sudah dipakai oleh ${duplicateEmailUser?.nama ?: "akun lain"}.")
                        }
                        passwordMismatch -> {
                            viewModel.emitMessage("Kata sandi dan konfirmasi kata sandi harus sama.")
                        }
                        else -> {
                            onSave(nama, username, password, confirmPassword, noTelepon, fotoUrl, normEmail)
                        }
                    }
                },
                enabled = fieldsComplete,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isDuplicateUsername || isDuplicateEmail) DangerRed else PrimaryBlue
                ),
                modifier = Modifier.testTag("cashier_save_button")
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}
