package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.domain.model.EmailNormalizer
import com.example.domain.model.PhoneNormalizer
import com.example.domain.model.UserAccount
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
import java.io.File
import kotlinx.coroutines.delay

@Composable
fun LoginScreen(
    viewModel: KasirViewModel,
    onLoginSuccess: (UserAccount) -> Unit
) {
    val storeSettings by viewModel.storeSettings.collectAsStateWithLifecycle()
    val storeBackup by viewModel.savedStoreProfileBackup.collectAsStateWithLifecycle()
    val accountPurgedNotice by viewModel.accountPurgedNotice.collectAsStateWithLifecycle()
    val deviceBindingStatus by viewModel.deviceBindingStatus.collectAsStateWithLifecycle()
    val deviceAuthError by viewModel.deviceAuthError.collectAsStateWithLifecycle()
    val activeStoreLogo = storeSettings.logoUrl.ifBlank { storeBackup.logoUrl }.trim()

    var selectedRole by remember { mutableStateOf("Admin") } // "Admin" or "Kasir"
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var cashierEmail by remember { mutableStateOf("") }
    var cashierDevicePhone by remember { mutableStateOf("") }
    var cashierDeviceLabel by remember { mutableStateOf("${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}".trim().ifBlank { "Perangkat Kasir" }) }
    var cashierUsername by remember { mutableStateOf("") }
    var cashierPassword by remember { mutableStateOf("") }
    var cashierPasswordVisible by remember { mutableStateOf(false) }
    var cashierToken by remember { mutableStateOf("") }

    var showRegisterDialog by remember { mutableStateOf(false) }
    var showTransferDialog by remember { mutableStateOf(false) }
    var pendingVerifyEmail by remember { mutableStateOf<String?>(null) }
    var loginBannerMessage by remember { mutableStateOf<String?>(null) }
    var loginBannerIsError by remember { mutableStateOf(false) }

    LaunchedEffect(deviceBindingStatus) {
        if (cashierEmail.isBlank() && deviceBindingStatus.cashierEmail.isNotBlank()) {
            cashierEmail = deviceBindingStatus.cashierEmail
        }
        if (cashierDevicePhone.isBlank() && deviceBindingStatus.devicePhone.isNotBlank()) {
            cashierDevicePhone = deviceBindingStatus.devicePhone
        }
        if (deviceBindingStatus.deviceLabel.isNotBlank()) {
            cashierDeviceLabel = deviceBindingStatus.deviceLabel
        }
    }

    LaunchedEffect(accountPurgedNotice) {
        val purgedMsg = accountPurgedNotice
        if (!purgedMsg.isNullOrBlank()) {
            loginBannerIsError = true
            loginBannerMessage = purgedMsg
            viewModel.dismissAccountPurgedNotice()
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { msg ->
            if (!showRegisterDialog && pendingVerifyEmail == null) {
                val lower = msg.lowercase()
                loginBannerIsError = "gagal" in lower || "salah" in lower || "tidak valid" in lower ||
                    "wajib" in lower || "error" in lower || "ditolak" in lower ||
                    "belum diverifikasi" in lower || "404" in lower || "html" in lower ||
                    "tidak sesuai" in lower || "dihapus" in lower || "daftar" in lower
                loginBannerMessage = msg
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SlateBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Column(
                modifier = Modifier.widthIn(max = 440.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Logo Toko (atau fallback aman logo aplikasi bila belum diatur / gagal dimuat)
                val decodedStoreBitmap = remember(activeStoreLogo) {
                    com.example.ui.components.decodeImageDataUriBitmap(activeStoreLogo)
                }
                var storeLogoLoadFailed by remember(activeStoreLogo) { mutableStateOf(false) }
                if (decodedStoreBitmap != null) {
                    Image(
                        bitmap = decodedStoreBitmap,
                        contentDescription = "Logo Toko",
                        modifier = Modifier
                            .size(120.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .testTag("login_store_logo"),
                        contentScale = ContentScale.Crop
                    )
                } else if (activeStoreLogo.isNotBlank() && !storeLogoLoadFailed) {
                    val logoModel: Any = when {
                        activeStoreLogo.startsWith("/") -> File(activeStoreLogo)
                        activeStoreLogo.startsWith("file://", ignoreCase = true) ||
                            activeStoreLogo.startsWith("content://", ignoreCase = true) -> android.net.Uri.parse(activeStoreLogo)
                        else -> activeStoreLogo
                    }
                    AsyncImage(
                        model = ImageRequest.Builder(LocalContext.current)
                            .data(logoModel)
                            .crossfade(true)
                            .build(),
                        contentDescription = "Logo Toko",
                        placeholder = painterResource(id = R.drawable.logo_kasir_ku),
                        error = painterResource(id = R.drawable.logo_kasir_ku),
                        fallback = painterResource(id = R.drawable.logo_kasir_ku),
                        onError = { storeLogoLoadFailed = true },
                        modifier = Modifier
                            .size(120.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .testTag("login_store_logo"),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Image(
                        painter = painterResource(id = R.drawable.logo_kasir_ku),
                        contentDescription = "Logo Kasir KU",
                        modifier = Modifier
                            .size(120.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .testTag("login_store_logo"),
                        contentScale = ContentScale.Fit
                    )
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "Kasir KU",
                    style = MaterialTheme.typography.headlineMedium,
                    color = SlateTextPrimary,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Sistem Kasir Pintar & Profesional",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SlateTextSecondary,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(20.dp))

                if (!loginBannerMessage.isNullOrBlank()) {
                    Surface(
                        color = if (loginBannerIsError) DangerRedContainer else SuccessGreenContainer,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            1.dp,
                            if (loginBannerIsError) DangerRed.copy(alpha = 0.5f) else SuccessGreen.copy(alpha = 0.5f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp)
                            .testTag("login_feedback_banner")
                    ) {
                        Text(
                            text = loginBannerMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (loginBannerIsError) OnDangerRedContainer else OnSuccessGreenContainer,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                    border = BorderStroke(1.dp, SlateBorder),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Top Small Role Switcher (Pill Buttons)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(SlateBackground, RoundedCornerShape(10.dp))
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            val isAdminSelected = selectedRole.equals("Admin", ignoreCase = true)
                            Button(
                                onClick = { selectedRole = "Admin" },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(42.dp)
                                    .testTag("login_tab_admin"),
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isAdminSelected) PrimaryBlue else PureWhite,
                                    contentColor = if (isAdminSelected) PureWhite else SlateTextSecondary
                                ),
                                contentPadding = PaddingValues(0.dp)
                            ) {
                                Text("Admin", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            }

                            Button(
                                onClick = { selectedRole = "Kasir" },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(42.dp)
                                    .testTag("login_tab_kasir"),
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (!isAdminSelected) PrimaryBlue else PureWhite,
                                    contentColor = if (!isAdminSelected) PureWhite else SlateTextSecondary
                                ),
                                contentPadding = PaddingValues(0.dp)
                            ) {
                                Text("Kasir", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            }
                        }

                        if (selectedRole.equals("Admin", ignoreCase = true)) {
                            OutlinedTextField(
                                value = username,
                                onValueChange = { username = it },
                                label = { Text("Email / Username Admin") },
                                leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("login_username_input"),
                                shape = RoundedCornerShape(12.dp)
                            )

                            OutlinedTextField(
                                value = password,
                                onValueChange = { password = it },
                                label = { Text("Kata Sandi") },
                                leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                                trailingIcon = {
                                    IconButton(
                                        onClick = { passwordVisible = !passwordVisible },
                                        modifier = Modifier.testTag("login_toggle_password")
                                    ) {
                                        Icon(
                                            imageVector = if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                            contentDescription = if (passwordVisible) "Sembunyikan kata sandi" else "Tampilkan kata sandi"
                                        )
                                    }
                                },
                                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Password,
                                    imeAction = ImeAction.Done
                                ),
                                keyboardActions = KeyboardActions(
                                    onDone = {
                                        viewModel.login(
                                            username = username,
                                            password = password,
                                            onVerificationRequired = { email -> pendingVerifyEmail = email },
                                            onSuccess = onLoginSuccess
                                        )
                                    }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("login_password_input"),
                                shape = RoundedCornerShape(12.dp)
                            )

                            Button(
                                onClick = {
                                    viewModel.login(
                                        username = username,
                                        password = password,
                                        onVerificationRequired = { email -> pendingVerifyEmail = email },
                                        onSuccess = onLoginSuccess
                                    )
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("login_submit_button"),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)
                            ) {
                                Text("Masuk", fontWeight = FontWeight.SemiBold)
                            }
                        } else {
                            val isBoundHealthy = deviceBindingStatus.state in setOf("BOUND_ACTIVE", "NEWLY_BOUND", "BOUND_MATCHED")
                            val isBindAlert = deviceBindingStatus.state in setOf(
                                "ACCOUNT_BLOCKED",
                                "DEVICE_BLOCKED",
                                "EMAIL_BOUND_OTHER_DEVICE",
                                "DEVICE_BOUND_OTHER_EMAIL",
                                "SESSION_REVOKED"
                            )
                            Surface(
                                color = when {
                                    isBoundHealthy -> SuccessGreenContainer
                                    isBindAlert -> WarningAmberContainer
                                    else -> PrimaryBlueContainer
                                },
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(
                                    1.dp,
                                    when {
                                        isBoundHealthy -> SuccessGreen.copy(alpha = 0.45f)
                                        isBindAlert -> WarningAmber.copy(alpha = 0.55f)
                                        else -> PrimaryBlue.copy(alpha = 0.35f)
                                    }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("login_device_binding_status_card")
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.VerifiedUser,
                                        contentDescription = "Status Keterikatan Perangkat",
                                        tint = when {
                                            isBoundHealthy -> SuccessGreen
                                            isBindAlert -> WarningAmber
                                            else -> PrimaryBlue
                                        },
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = if (isBoundHealthy) {
                                                "1 Email = 1 No HP (${deviceBindingStatus.devicePhone}) • Bebas Device"
                                            } else {
                                                "Aturan: 1 Email = 1 No HP • Bebas Device"
                                            },
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isBoundHealthy) OnSuccessGreenContainer else SlateTextPrimary
                                        )
                                        Text(
                                            text = deviceBindingStatus.message,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (isBoundHealthy) OnSuccessGreenContainer else SlateTextSecondary
                                        )
                                    }
                                }
                            }

                            deviceAuthError?.let { authErr ->
                                Surface(
                                    color = DangerRedContainer,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, DangerRed.copy(alpha = 0.55f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("login_device_auth_error_card")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.WarningAmber,
                                                contentDescription = null,
                                                tint = DangerRed,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = authErr.title,
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = OnDangerRedContainer
                                            )
                                        }
                                        Text(
                                            text = authErr.message,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = OnDangerRedContainer
                                        )
                                        if (authErr.showTransferAction) {
                                            OutlinedButton(
                                                onClick = { showTransferDialog = true },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .defaultMinSize(minHeight = 48.dp)
                                                    .testTag("login_request_transfer_button"),
                                                shape = RoundedCornerShape(8.dp)
                                            ) {
                                                Icon(Icons.Default.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text("Ganti Nomor HP (OTP Email)")
                                            }
                                        }
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = cashierEmail,
                                onValueChange = {
                                    cashierEmail = it
                                    viewModel.dismissDeviceAuthError()
                                },
                                label = { Text("Email Kasir (Gmail) *") },
                                placeholder = { Text("kasir@gmail.com") },
                                leadingIcon = { Icon(Icons.Default.Email, contentDescription = null) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Email,
                                    imeAction = ImeAction.Next
                                ),
                                isError = cashierEmail.isNotBlank() && !EmailNormalizer.isValidEmail(cashierEmail),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("login_cashier_email_input"),
                                shape = RoundedCornerShape(12.dp)
                            )

                            val normDevice628 = remember(cashierDevicePhone) { PhoneNormalizer.normalize628(cashierDevicePhone) }
                            OutlinedTextField(
                                value = cashierDevicePhone,
                                onValueChange = { raw ->
                                    cashierDevicePhone = raw.filter { ch -> ch.isDigit() || ch == '+' }
                                    viewModel.dismissDeviceAuthError()
                                },
                                label = { Text("Nomor HP Akun (08... / 628...) *") },
                                placeholder = { Text("081234567890 atau 6281234567890") },
                                leadingIcon = { Icon(Icons.Default.PhoneAndroid, contentDescription = null) },
                                supportingText = {
                                    Text(
                                        text = when {
                                            cashierDevicePhone.isBlank() -> "1 Email = 1 No HP (bebas login dari perangkat mana saja)."
                                            normDevice628.isBlank() -> "Format nomor tidak valid (gunakan 08... atau 628..., 11-15 digit)."
                                            else -> "Nomor HP Terdaftar: $normDevice628"
                                        }
                                    )
                                },
                                isError = cashierDevicePhone.isNotBlank() && normDevice628.isBlank(),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Phone,
                                    imeAction = ImeAction.Next
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("login_cashier_phone_input"),
                                shape = RoundedCornerShape(12.dp)
                            )

                            OutlinedTextField(
                                value = cashierUsername,
                                onValueChange = { cashierUsername = it },
                                label = { Text("Username Kasir") },
                                leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("login_cashier_username_input"),
                                shape = RoundedCornerShape(12.dp)
                            )

                            OutlinedTextField(
                                value = cashierPassword,
                                onValueChange = { cashierPassword = it },
                                label = { Text("Kata Sandi Kasir") },
                                leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                                trailingIcon = {
                                    IconButton(
                                        onClick = { cashierPasswordVisible = !cashierPasswordVisible },
                                        modifier = Modifier.testTag("login_cashier_toggle_password")
                                    ) {
                                        Icon(
                                            imageVector = if (cashierPasswordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                            contentDescription = if (cashierPasswordVisible) "Sembunyikan kata sandi" else "Tampilkan kata sandi"
                                        )
                                    }
                                },
                                visualTransformation = if (cashierPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Password,
                                    imeAction = ImeAction.Next
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("login_cashier_password_input"),
                                shape = RoundedCornerShape(12.dp)
                            )

                            OutlinedTextField(
                                value = cashierToken,
                                onValueChange = { cashierToken = it },
                                label = { Text("Token Kasir dari Admin") },
                                leadingIcon = { Icon(Icons.Default.VpnKey, contentDescription = null) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Text,
                                    imeAction = ImeAction.Done
                                ),
                                keyboardActions = KeyboardActions(
                                    onDone = {
                                        if (cashierEmail.isBlank() || cashierDevicePhone.isBlank()) {
                                            loginBannerIsError = true
                                            loginBannerMessage = "Email kasir (Gmail) dan nomor HP perangkat wajib diisi untuk verifikasi 1:1."
                                        } else {
                                            viewModel.loginByCashierCredentials(
                                                username = cashierUsername,
                                                password = cashierPassword,
                                                token = cashierToken,
                                                onSuccess = onLoginSuccess,
                                                cashierEmail = cashierEmail,
                                                devicePhone = cashierDevicePhone,
                                                deviceLabel = cashierDeviceLabel
                                            )
                                        }
                                    }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("login_cashier_token_input"),
                                shape = RoundedCornerShape(12.dp)
                            )

                            Button(
                                onClick = {
                                    if (cashierEmail.isBlank() || cashierDevicePhone.isBlank()) {
                                        loginBannerIsError = true
                                        loginBannerMessage = "Email kasir (Gmail) dan nomor HP perangkat wajib diisi untuk verifikasi 1:1."
                                    } else {
                                        viewModel.loginByCashierCredentials(
                                            username = cashierUsername,
                                            password = cashierPassword,
                                            token = cashierToken,
                                            onSuccess = onLoginSuccess,
                                            cashierEmail = cashierEmail,
                                            devicePhone = cashierDevicePhone,
                                            deviceLabel = cashierDeviceLabel
                                        )
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("login_cashier_submit_button"),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)
                            ) {
                                Text("Aktivasi & Masuk Kasir", fontWeight = FontWeight.SemiBold)
                            }

                            TextButton(
                                onClick = { showTransferDialog = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("login_open_transfer_dialog_button")
                            ) {
                                Icon(Icons.Default.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Ganti Nomor HP? Verifikasi OTP Email")
                            }
                        }

                    }
                }

                Spacer(Modifier.height(16.dp))

                // Bottom Small Register Button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Belum punya akun Admin?", style = MaterialTheme.typography.bodySmall, color = SlateTextMuted)
                    Spacer(Modifier.width(4.dp))
                    TextButton(
                        onClick = {
                            loginBannerMessage = null
                            showRegisterDialog = true
                        },
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("login_register_button"),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text("Daftar", style = MaterialTheme.typography.bodyMedium, color = PrimaryBlue, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    if (showRegisterDialog) {
        AdminRegistrationDialog(
            viewModel = viewModel,
            onDismiss = { showRegisterDialog = false },
            onRegistered = { acc ->
                showRegisterDialog = false
                onLoginSuccess(acc)
            }
        )
    }

    pendingVerifyEmail?.let { unverifiedEmail ->
        OtpVerificationDialog(
            viewModel = viewModel,
            email = unverifiedEmail,
            onDismiss = { pendingVerifyEmail = null },
            onVerified = { acc ->
                pendingVerifyEmail = null
                onLoginSuccess(acc)
            }
        )
    }

    if (showTransferDialog) {
        val prefilledEmail = remember(selectedRole, username, cashierEmail) {
            if (selectedRole.equals("Admin", ignoreCase = true) && EmailNormalizer.isValidEmail(username)) {
                username.trim()
            } else {
                cashierEmail
            }
        }
        DeviceTransferRequestDialog(
            viewModel = viewModel,
            initialEmail = prefilledEmail,
            initialNewPhone = if (selectedRole.equals("Kasir", ignoreCase = true)) cashierDevicePhone else "",
            initialDeviceLabel = cashierDeviceLabel,
            onDismiss = { showTransferDialog = false },
            onTransferCompleted = { transferredEmail, transferredPhone ->
                if (!selectedRole.equals("Admin", ignoreCase = true)) {
                    cashierEmail = transferredEmail
                    cashierDevicePhone = transferredPhone
                } else {
                    username = transferredEmail
                }
                showTransferDialog = false
                loginBannerIsError = false
                loginBannerMessage = "Nomor HP berhasil diganti ke $transferredPhone! Silakan masuk dengan nomor HP baru Anda."
            }
        )
    }
}

@Composable
internal fun DeviceTransferRequestDialog(
    viewModel: KasirViewModel,
    initialEmail: String,
    initialNewPhone: String,
    initialDeviceLabel: String,
    onDismiss: () -> Unit,
    onTransferCompleted: (email: String, phone: String) -> Unit
) {
    var email by remember { mutableStateOf(initialEmail) }
    var newPhone by remember { mutableStateOf(initialNewPhone) }
    var deviceLabel by remember { mutableStateOf(initialDeviceLabel.ifBlank { "Bebas Device" }) }
    var reason by remember { mutableStateOf("Ganti nomor HP akun") }
    var otpSent by remember { mutableStateOf(false) }
    var otpCode by remember { mutableStateOf("") }
    var statusMsg by remember { mutableStateOf<String?>(null) }
    var statusIsError by remember { mutableStateOf(false) }

    val normEmail = remember(email) { EmailNormalizer.normalizeStrict(email) }
    val normPhone = remember(newPhone) { PhoneNormalizer.normalize628(newPhone) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Ganti Nomor HP (OTP Email)") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "1 email hanya terikat ke 1 nomor HP dan bebas digunakan di perangkat mana saja. Mengganti nomor HP wajib memverifikasi kode OTP 6 digit dari email akun.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateTextSecondary
                )
                if (!statusMsg.isNullOrBlank()) {
                    Surface(
                        color = if (statusIsError) DangerRedContainer else SuccessGreenContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().testTag("transfer_dialog_status_banner")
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
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Email Akun (Gmail) *") },
                    singleLine = true,
                    enabled = !otpSent,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    isError = email.isNotBlank() && normEmail.isBlank(),
                    modifier = Modifier.fillMaxWidth().testTag("transfer_email_input")
                )
                OutlinedTextField(
                    value = newPhone,
                    onValueChange = { raw -> newPhone = raw.filter { ch -> ch.isDigit() || ch == '+' } },
                    label = { Text("Nomor HP Baru (08... / 628...) *") },
                    singleLine = true,
                    enabled = !otpSent,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    isError = newPhone.isNotBlank() && normPhone.isBlank(),
                    modifier = Modifier.fillMaxWidth().testTag("transfer_phone_input")
                )
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Catatan (Opsional)") },
                    singleLine = true,
                    enabled = !otpSent,
                    modifier = Modifier.fillMaxWidth().testTag("transfer_reason_input")
                )
                if (otpSent) {
                    Surface(
                        color = WarningAmberContainer,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth().testTag("transfer_otp_location_info")
                    ) {
                        Row(
                            modifier = Modifier.padding(8.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.MarkEmailRead,
                                contentDescription = null,
                                tint = WarningAmber,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Kode OTP dikirim ke Kotak Masuk (Inbox) atau folder Spam/Junk email terdaftar.",
                                style = MaterialTheme.typography.bodySmall,
                                color = SlateTextPrimary
                            )
                        }
                    }
                    OutlinedTextField(
                        value = otpCode,
                        onValueChange = { raw -> otpCode = raw.filter(Char::isDigit).take(6) },
                        label = { Text("Kode OTP dari Email (6 Digit) *") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth().testTag("transfer_otp_input")
                    )
                    TextButton(
                        onClick = {
                            statusMsg = null
                            viewModel.requestPhoneChangeOtp(
                                email = email,
                                newPhone = newPhone,
                                reason = reason,
                                deviceLabel = deviceLabel,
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
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("transfer_resend_otp_button")
                    ) {
                        Text("Kirim Ulang Kode OTP")
                    }
                }
            }
        },
        confirmButton = {
            if (!otpSent) {
                Button(
                    onClick = {
                        statusMsg = null
                        viewModel.requestPhoneChangeOtp(
                            email = email,
                            newPhone = newPhone,
                            reason = reason,
                            deviceLabel = deviceLabel,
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
                    enabled = normEmail.isNotBlank() && normPhone.isNotBlank(),
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("transfer_submit_request_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)
                ) {
                    Text("Kirim Kode OTP ke Email")
                }
            } else {
                Button(
                    onClick = {
                        viewModel.verifyPhoneChangeOtp(
                            email = email,
                            newPhone = newPhone,
                            otpCode = otpCode,
                            deviceLabel = deviceLabel,
                            onSuccess = {
                                onTransferCompleted(normEmail, normPhone)
                            },
                            onError = { err ->
                                statusIsError = true
                                statusMsg = err
                            }
                        )
                    },
                    enabled = otpCode.length == 6,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("transfer_verify_otp_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)
                ) {
                    Text("Verifikasi OTP & Ganti No HP")
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) {
                Text("Tutup")
            }
        }
    )
}

@Composable
private fun OtpVerificationDialog(
    viewModel: KasirViewModel,
    email: String,
    onDismiss: () -> Unit,
    onVerified: (UserAccount) -> Unit
) {
    var otpCode by remember { mutableStateOf("") }
    var resendSeconds by remember { mutableIntStateOf(0) }
    var bannerMessage by remember { mutableStateOf<String?>("Masukkan 6 digit kode OTP yang dikirim ke email $email. Periksa Kotak Masuk (Inbox) atau folder Spam.") }
    var bannerIsError by remember { mutableStateOf(false) }

    LaunchedEffect(resendSeconds) {
        if (resendSeconds > 0) {
            delay(1000L)
            resendSeconds -= 1
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Verifikasi Email OTP (6 Digit)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!bannerMessage.isNullOrBlank()) {
                    Surface(
                        color = if (bannerIsError) DangerRedContainer else SuccessGreenContainer,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(
                            1.dp,
                            if (bannerIsError) DangerRed.copy(alpha = 0.5f) else SuccessGreen.copy(alpha = 0.5f)
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("login_otp_banner")
                    ) {
                        Text(
                            text = bannerMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (bannerIsError) OnDangerRedContainer else OnSuccessGreenContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
                Surface(
                    color = WarningAmberContainer,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth().testTag("login_otp_location_info")
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.MarkEmailRead,
                            contentDescription = "Info Lokasi OTP",
                            tint = WarningAmber,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Kode OTP dapat masuk ke Kotak Masuk (Inbox) atau folder Spam/Junk. Mohon periksa kedua folder tersebut.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SlateTextPrimary
                        )
                    }
                }
                OutlinedTextField(
                    value = otpCode,
                    onValueChange = { raw ->
                        otpCode = raw.filter(Char::isDigit).take(6)
                    },
                    label = { Text("Kode OTP 6 Digit *") },
                    placeholder = { Text("123456") },
                    supportingText = { Text("${otpCode.length}/6 digit angka (berlaku 10 menit)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("login_verify_otp_input")
                )
                TextButton(
                    onClick = {
                        viewModel.resendEmailRegistrationOtp(
                            email = email,
                            onSent = { msg ->
                                resendSeconds = 60
                                bannerIsError = false
                                bannerMessage = msg
                            },
                            onError = { err ->
                                bannerIsError = true
                                bannerMessage = err
                            }
                        )
                    },
                    enabled = resendSeconds == 0,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("login_resend_otp_button")
                ) {
                    Text(
                        text = if (resendSeconds > 0) "Kirim Ulang OTP (${resendSeconds}d)" else "Kirim Ulang OTP",
                        color = if (resendSeconds > 0) SlateTextMuted else PrimaryBlue,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    viewModel.verifyEmailRegistrationOtp(
                        email = email,
                        otpCode = otpCode,
                        onSuccess = onVerified,
                        onError = { err ->
                            bannerIsError = true
                            bannerMessage = err
                        }
                    )
                },
                enabled = otpCode.length == 6,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("login_verify_otp_submit"),
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)
            ) {
                Text("Verifikasi & Masuk")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) {
                Text("Batal")
            }
        }
    )
}

@Composable
private fun AdminRegistrationDialog(
    viewModel: KasirViewModel,
    onDismiss: () -> Unit,
    onRegistered: (UserAccount) -> Unit
) {
    var email by remember { mutableStateOf("") }
    var storeName by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var otpCode by remember { mutableStateOf("") }
    var codeSent by remember { mutableStateOf(false) }
    var resendSeconds by remember { mutableIntStateOf(0) }
    var dialogBannerMessage by remember { mutableStateOf<String?>(null) }
    var dialogBannerIsError by remember { mutableStateOf(false) }

    LaunchedEffect(resendSeconds) {
        if (resendSeconds > 0) {
            delay(1000L)
            resendSeconds -= 1
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { msg ->
            val lower = msg.lowercase()
            dialogBannerIsError = "gagal" in lower || "tidak valid" in lower || "wajib" in lower ||
                "minimal" in lower || "salah" in lower || "tidak ada koneksi" in lower ||
                "sudah terdaftar" in lower || "kedaluwarsa" in lower || "error" in lower ||
                "404" in lower || "html" in lower
            dialogBannerMessage = msg
        }
    }

    val normalizedPhone628 = remember(phone) { PhoneNormalizer.normalize628(phone) }
    val normalizedPhone08 = remember(phone) { PhoneNormalizer.normalize08OrNull(phone).orEmpty() }
    val isPhoneValid = normalizedPhone628.isNotBlank() && normalizedPhone08.isNotBlank()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (codeSent) "Verifikasi Kode OTP Email" else "Pendaftaran Akun Admin Baru"
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (!dialogBannerMessage.isNullOrBlank()) {
                    Surface(
                        color = if (dialogBannerIsError) DangerRedContainer else SuccessGreenContainer,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(
                            1.dp,
                            if (dialogBannerIsError) DangerRed.copy(alpha = 0.5f) else SuccessGreen.copy(alpha = 0.5f)
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("reg_feedback_banner")
                    ) {
                        Text(
                            text = dialogBannerMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (dialogBannerIsError) OnDangerRedContainer else OnSuccessGreenContainer,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                if (!codeSent) {
                    OutlinedTextField(
                        value = storeName,
                        onValueChange = { storeName = it },
                        label = { Text("Nama Toko / Usaha *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("reg_store_name")
                    )
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("Email Admin *") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        modifier = Modifier.fillMaxWidth().testTag("reg_email")
                    )
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { raw ->
                            phone = raw.filter { ch -> ch.isDigit() || ch == '+' }
                        },
                        label = { Text("Nomor HP / WhatsApp *") },
                        placeholder = { Text("081234567890 atau +6281234567890") },
                        isError = phone.isNotBlank() && !isPhoneValid,
                        supportingText = {
                            Text(
                                text = if (phone.isNotBlank() && !isPhoneValid) {
                                    "Format tidak valid. Gunakan 08... atau +628... (10–14 digit)."
                                } else if (isPhoneValid) {
                                    "Tervalidasi: +$normalizedPhone628 ($normalizedPhone08)"
                                } else {
                                    "Wajib diisi untuk sinkronisasi akun & Pusat Coin server."
                                }
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier.fillMaxWidth().testTag("reg_phone")
                    )
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("Kata Sandi *") },
                        supportingText = {
                            Text("Minimal 6 karakter.")
                        },
                        trailingIcon = {
                            IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                Icon(
                                    imageVector = if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (passwordVisible) "Sembunyikan kata sandi" else "Tampilkan kata sandi"
                                )
                            }
                        },
                        singleLine = true,
                        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth().testTag("reg_password")
                    )

                    Button(
                        onClick = {
                            dialogBannerMessage = null
                            viewModel.registerAndSendEmailOtp(
                                email = email,
                                storeName = storeName,
                                phone = phone,
                                password = password,
                                onOtpSent = { _, msg ->
                                    codeSent = true
                                    otpCode = ""
                                    resendSeconds = 60
                                    dialogBannerIsError = false
                                    dialogBannerMessage = msg
                                },
                                onAutoVerified = onRegistered,
                                onError = { err ->
                                    dialogBannerIsError = true
                                    dialogBannerMessage = err
                                }
                            )
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("reg_send_code_button"),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)
                    ) {
                        Text("Daftar & Kirim OTP Email", fontWeight = FontWeight.SemiBold)
                    }
                } else {
                    Text(
                        text = "Kode verifikasi 6 digit telah dikirim ke email ${email.trim()}. Masukkan kode di bawah sebelum 10 menit.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateTextSecondary
                    )
                    Surface(
                        color = WarningAmberContainer,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("reg_otp_inbox_spam_info")
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.MarkEmailRead,
                                contentDescription = null,
                                tint = WarningAmber,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Info Pengiriman OTP: Kode verifikasi bisa masuk ke Kotak Masuk (Inbox) maupun folder Spam/Junk email Anda. Mohon periksa kedua folder tersebut.",
                                style = MaterialTheme.typography.bodySmall,
                                color = SlateTextPrimary
                            )
                        }
                    }
                    OutlinedTextField(
                        value = otpCode,
                        onValueChange = { raw ->
                            otpCode = raw.filter(Char::isDigit).take(6)
                        },
                        label = { Text("Kode OTP Email (6 Digit) *") },
                        placeholder = { Text("123456") },
                        supportingText = {
                            Text("${otpCode.length}/6 digit angka (berlaku 10 menit)")
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("reg_otp_input")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = {
                                dialogBannerMessage = null
                                viewModel.resendEmailRegistrationOtp(
                                    email = email,
                                    phone = phone,
                                    onSent = { msg ->
                                        resendSeconds = 60
                                        dialogBannerIsError = false
                                        dialogBannerMessage = msg
                                    },
                                    onError = { err ->
                                        dialogBannerIsError = true
                                        dialogBannerMessage = err
                                    }
                                )
                            },
                            enabled = resendSeconds == 0,
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("reg_resend_otp_button")
                        ) {
                            Text(
                                text = if (resendSeconds > 0) "Kirim Ulang OTP (${resendSeconds}d)" else "Kirim Ulang OTP",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (resendSeconds > 0) SlateTextMuted else PrimaryBlue,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        TextButton(
                            onClick = {
                                codeSent = false
                                otpCode = ""
                                dialogBannerMessage = null
                            },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("reg_edit_data_button")
                        ) {
                            Text("Ubah Email", style = MaterialTheme.typography.bodySmall, color = SlateTextSecondary)
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (codeSent) {
                Button(
                    onClick = {
                        dialogBannerMessage = null
                        viewModel.verifyEmailRegistrationOtp(
                            email = email,
                            otpCode = otpCode,
                            storeName = storeName,
                            phone = phone,
                            password = password,
                            onSuccess = onRegistered,
                            onError = { err ->
                                dialogBannerIsError = true
                                dialogBannerMessage = err
                            }
                        )
                    },
                    enabled = otpCode.length == 6,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("reg_verify_submit_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)
                ) {
                    Text("Verifikasi OTP & Masuk")
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) {
                Text("Batal")
            }
        }
    )
}
