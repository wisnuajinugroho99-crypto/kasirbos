package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WarningAmber
import androidx.core.content.FileProvider
import com.example.ui.components.decodeImageDataUriToAndroidBitmap
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.domain.model.CoinClientStatus
import com.example.domain.model.CoinOrderSummary
import com.example.domain.model.CoinPackage
import com.example.domain.model.CoinPaymentInfo
import com.example.domain.model.CoinServerConfig
import com.example.domain.model.OfflineCoinFailureRecord
import com.example.domain.model.computeDynamicPackagePrice
import com.example.domain.model.isPromoBannerEligible
import com.example.ui.components.CoinLetterBadge
import com.example.ui.components.CoinPromoBannerSection
import com.example.ui.components.PromoPosterImage
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DangerRedContainer
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PrimaryBlueContainer
import com.example.ui.theme.PrimaryBlueDark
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
import com.example.util.BarcodeGenerator
import com.example.util.Formatters
import com.example.util.WhatsAppManager

@Composable
fun PusatCoinScreen(
    viewModel: KasirViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coinState by viewModel.coinUiState.collectAsStateWithLifecycle()
    val storeSettings by viewModel.storeSettings.collectAsStateWithLifecycle()
    val promoHighlightPackageId by viewModel.promoHighlightPackageId.collectAsStateWithLifecycle()
    val offlineCoinFailures by viewModel.offlineCoinFailures.collectAsStateWithLifecycle()
    val syncedPhone = coinState.phone08.ifBlank { storeSettings.noTelepon }

    val snapshot = coinState.statusSnapshot
    val client = snapshot?.client
    val paymentInfo = snapshot?.paymentInfo ?: CoinPaymentInfo()
    val activeOrder = coinState.activeOrder

    val promoPackages = remember(coinState.packages) {
        coinState.packages.filter { isPromoBannerEligible(it) }
    }
    val topUpPackages = remember(coinState.packages) {
        coinState.packages.filter { it.packageType.equals("COIN", ignoreCase = true) }
    }
    val unlimitedPackages = remember(coinState.packages) {
        coinState.packages.filter { !it.packageType.equals("COIN", ignoreCase = true) }
    }
    val listState = rememberLazyListState()

    LaunchedEffect(promoHighlightPackageId, promoPackages, topUpPackages, unlimitedPackages) {
        val targetId = promoHighlightPackageId ?: return@LaunchedEffect
        var baseOffset = 1 // header card
        if (!coinState.lastError.isNullOrBlank()) baseOffset++
        if (coinState.pendingOfflineCoinCount > 0) baseOffset++
        if (offlineCoinFailures.isNotEmpty()) baseOffset++
        if (snapshot?.maintenanceMode == true) baseOffset++
        if (client != null) {
            if (client.isExhaustedOrBlocked || client.isLowWarning) baseOffset++
            baseOffset++ // breakdown panel
        }
        if (activeOrder != null) baseOffset++
        if (promoPackages.isNotEmpty()) baseOffset++
        baseOffset++ // packages header
        val topIdx = topUpPackages.indexOfFirst { it.id == targetId }
        if (topIdx >= 0) {
            val targetIdx = baseOffset + 1 + topIdx // +1 for "Paket Top Up Koin" header
            listState.animateScrollToItem(targetIdx)
        } else {
            val unlIdx = unlimitedPackages.indexOfFirst { it.id == targetId }
            if (unlIdx >= 0) {
                var offsetBeforeUnl = baseOffset
                if (topUpPackages.isNotEmpty()) {
                    offsetBeforeUnl += 1 + topUpPackages.size
                    if (unlimitedPackages.isNotEmpty()) offsetBeforeUnl += 1 // divider
                }
                val targetIdx = offsetBeforeUnl + 1 + unlIdx // +1 for "Paket Unlimited" header
                listState.animateScrollToItem(targetIdx)
            }
        }
    }

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .background(SlateBackground),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header Red-White-Blue Card + WA Number Confirmation
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = PureWhite),
                border = BorderStroke(1.dp, PrimaryBlue.copy(alpha = 0.25f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Brush.horizontalGradient(listOf(PrimaryBlue, PrimaryBlueDark)))
                            .padding(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    CoinLetterBadge(sizeDp = 28)
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "Pusat Coin Server",
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = PureWhite
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Server: ${CoinServerConfig.DEFAULT_SERVER_CODE} • Realtime & Sync Supabase",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = PureWhite.copy(alpha = 0.9f)
                                )
                            }
                            OutlinedButton(
                                onClick = { viewModel.refreshCoinStatus(silent = false) },
                                enabled = !coinState.isLoadingStatus && coinState.isPhoneConfirmed,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, PureWhite.copy(alpha = 0.7f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = PureWhite),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .height(40.dp)
                                    .testTag("coin_refresh_button")
                            ) {
                                if (coinState.isLoadingStatus) {
                                    CircularProgressIndicator(
                                        color = PureWhite,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(16.dp)
                                    )
                                } else {
                                    Icon(Icons.Default.Refresh, contentDescription = "Segarkan Coin", modifier = Modifier.size(16.dp))
                                }
                                Spacer(Modifier.width(6.dp))
                                Text("Segarkan", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }

                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (coinState.isPhoneConfirmed) Icons.Default.CheckCircle else Icons.Default.PhoneAndroid,
                                contentDescription = null,
                                tint = if (coinState.isPhoneConfirmed) SuccessGreen else PrimaryBlue,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (syncedPhone.isNotBlank()) {
                                    "No. WA Client Aktif: $syncedPhone"
                                } else {
                                    "No. WA Client belum diatur"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = SlateTextPrimary,
                                modifier = Modifier.testTag("coin_synced_phone_label")
                            )
                        }
                        Text(
                            text = if (coinState.isPhoneConfirmed) {
                                "Tersinkronisasi otomatis dengan Profil Toko (tidak dapat dihapus)." +
                                    if (coinState.lastUpdatedLabel.isNotBlank()) " • Update ${coinState.lastUpdatedLabel}" else ""
                            } else {
                                "Nomor WA diambil otomatis dari nomor telepon Profil Toko. Lengkapi nomor telepon di Profil Toko untuk aktivasi."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = SlateTextSecondary
                        )
                    }
                }
            }
        }

        // Error / Alert Banners
        if (!coinState.lastError.isNullOrBlank()) {
            val isDeviceLockedError =
                coinState.lastErrorType == com.example.domain.model.CoinErrorType.DEVICE_LOCKED ||
                    coinState.isDeviceLocked
            item {
                CoinAlertBanner(
                    title = if (isDeviceLockedError) "Perangkat Terkunci (DEVICE_LOCKED)" else "Perhatian Coin Server",
                    message = coinState.lastError!!,
                    isDanger = true,
                    modifier = if (isDeviceLockedError) Modifier.testTag("coin_device_locked_banner") else Modifier
                )
            }
        }

        if (coinState.pendingOfflineCoinCount > 0) {
            item {
                CoinAlertBanner(
                    title = "${coinState.pendingOfflineCoinCount} Transaksi Offline Menunggu Sinkron",
                    message = "Saat server gangguan, transaksi tetap aman berjalan & antrean koin otomatis disinkronkan saat koneksi kembali.",
                    isDanger = false
                )
            }
        }

        if (offlineCoinFailures.isNotEmpty()) {
            item {
                OfflineCoinFailuresCard(
                    failures = offlineCoinFailures,
                    onDismissFailure = { viewModel.dismissOfflineCoinFailure(it) },
                    onClearAll = { viewModel.clearOfflineCoinFailures() }
                )
            }
        }

        if (snapshot?.maintenanceMode == true) {
            item {
                CoinAlertBanner(
                    title = "Mode Pemeliharaan Coin Server",
                    message = snapshot.maintenanceMessage.ifBlank {
                        "Pemotongan koin sementara dinonaktifkan selama pemeliharaan server."
                    },
                    isDanger = false
                )
            }
        }

        if (client != null) {
            if (client.isExhaustedOrBlocked) {
                item {
                    CoinAlertBanner(
                        title = "Coin Habis / Diblokir Hari Berikutnya",
                        message = "Saldo coin habis sehingga transaksi & ekspor ditahan hingga Anda melakukan top up paket coin atau Unlimited.",
                        isDanger = true
                    )
                }
            } else if (client.isLowWarning) {
                item {
                    CoinAlertBanner(
                        title = "Coin Menipis (Sisa ${client.usableCoins} Coin)",
                        message = "Sisa coin <= 15. Segera isi ulang Paket Coin atau aktifkan Unlimited agar kasir tidak terhenti.",
                        isDanger = false
                    )
                }
            }

            // Breakdown Cards (Coin Free / Coin Reguler / Coin Cadangan / Unlimited)
            item {
                CoinBreakdownPanel(client = client, paymentInfo = paymentInfo)
            }
        }

        // Active Order Payment Card (ORD-YYYYMMDD-XXXX + QR Code + WA Proof)
        if (activeOrder != null) {
            item {
                ActiveCoinOrderCard(
                    order = activeOrder,
                    packages = coinState.packages,
                    fallbackPayment = paymentInfo,
                    clientPhone08 = coinState.phone08,
                    isCheckingStatus = coinState.isLoadingStatus,
                    onCheckStatus = { viewModel.refreshCoinStatus(silent = false) },
                    onNotifyMessage = { msg -> viewModel.emitMessage(msg) },
                    onSendProofWa = { msg, targetAdminWa ->
                        val res = WhatsAppManager.openWhatsAppChatWithMessage(
                            context = context,
                            rawPhone = targetAdminWa,
                            message = msg,
                            preferBusiness = storeSettings.waPreferBusiness
                        )
                        res.onSuccess { viewModel.emitMessage(it) }
                            .onFailure { viewModel.emitMessage("Gagal membuka WhatsApp: ${it.message}") }
                    },
                    onDismiss = { viewModel.clearActiveCoinOrder() }
                )
            }
        }

        if (promoPackages.isNotEmpty()) {
            item {
                CoinPromoBannerSection(
                    packages = coinState.packages,
                    onSelectPromo = { pkg ->
                        viewModel.selectPromoPackage(pkg.id)
                    }
                )
            }
        }

        // Packages Section + Daily Price Sync Pill
        item {
            val lastSyncFormatted = remember(coinState.lastPackageSyncMs) {
                if (coinState.lastPackageSyncMs <= 0L) "Belum tersinkronisasi"
                else java.text.SimpleDateFormat("dd MMM yyyy HH:mm", java.util.Locale("id", "ID"))
                    .format(java.util.Date(coinState.lastPackageSyncMs))
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Pilih Paket Top Up & Unlimited",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = SlateTextPrimary
                        )
                        Text(
                            text = "1 Coin/transaksi • 50 Coin/ekspor • Harga sync: $lastSyncFormatted",
                            style = MaterialTheme.typography.labelSmall,
                            color = SlateTextSecondary
                        )
                    }
                    OutlinedButton(
                        onClick = { viewModel.syncCoinPackagesDaily(force = true) },
                        enabled = !coinState.isLoadingPackages,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, PrimaryBlue.copy(alpha = 0.5f)),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier
                            .height(38.dp)
                            .testTag("coin_sync_packages_button")
                    ) {
                        if (coinState.isLoadingPackages) {
                            CircularProgressIndicator(
                                color = PrimaryBlue,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(14.dp)
                            )
                        } else {
                            Icon(Icons.Default.Sync, contentDescription = null, tint = PrimaryBlue, modifier = Modifier.size(15.dp))
                        }
                        Spacer(Modifier.width(4.dp))
                        Text("Sync Harga", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = PrimaryBlue)
                    }
                }
            }
        }

        if (coinState.isLoadingPackages && coinState.packages.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                    border = BorderStroke(1.dp, SlateBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("coin_packages_loading")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(color = PrimaryBlue, strokeWidth = 3.dp, modifier = Modifier.size(28.dp))
                        Text(
                            text = "Memuat daftar paket resmi dari cloud Supabase...",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = SlateTextSecondary
                        )
                    }
                }
            }
        } else if (!coinState.packagesError.isNullOrBlank() && coinState.packages.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = DangerRedContainer),
                    border = BorderStroke(1.dp, DangerRed.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("coin_packages_error_card")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = DangerRed, modifier = Modifier.size(20.dp))
                            Text(
                                text = "Gagal Memuat Paket Resmi",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = DangerRed
                            )
                        }
                        Text(
                            text = coinState.packagesError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = SlateTextPrimary
                        )
                        Button(
                            onClick = { viewModel.syncCoinPackagesDaily(force = true) },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue, contentColor = PureWhite),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("coin_packages_retry_button")
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Coba Lagi", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        } else if (coinState.packages.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                    border = BorderStroke(1.dp, SlateBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Belum ada paket coin aktif di Coin Server.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SlateTextSecondary
                        )
                        OutlinedButton(
                            onClick = { viewModel.syncCoinPackagesDaily(force = true) },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.height(44.dp)
                        ) {
                            Text("Muat Ulang", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        if (topUpPackages.isNotEmpty()) {
            item {
                Text(
                    text = "Paket Top Up Koin",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = PrimaryBlue
                )
            }
            items(topUpPackages, key = { it.id }) { pkg ->
                val pendingOrderForPkg = snapshot?.recentOrders.orEmpty().firstOrNull {
                    it.packageId == pkg.id && it.status.equals("PENDING", ignoreCase = true)
                }
                CoinPackageCard(
                    pkg = pkg,
                    isHighlighted = pkg.id == promoHighlightPackageId,
                    hasPendingOrder = pendingOrderForPkg != null,
                    isCreatingOrder = coinState.isCreatingOrder,
                    isPhoneConfirmed = coinState.isPhoneConfirmed,
                    isDeviceLocked = coinState.isDeviceLocked,
                    onCreateOrder = {
                        viewModel.clearPromoHighlight()
                        if (pendingOrderForPkg != null) {
                            viewModel.selectCoinOrder(pendingOrderForPkg)
                        } else {
                            viewModel.createCoinOrder(pkg.id)
                        }
                    },
                    onNegoWa = {}
                )
            }
        }

        if (topUpPackages.isNotEmpty() && unlimitedPackages.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HorizontalDivider(modifier = Modifier.weight(1f), color = PrimaryBlue.copy(alpha = 0.35f), thickness = 1.5.dp)
                    Text(
                        text = "PAKET UNLIMITED",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = PrimaryBlue
                    )
                    HorizontalDivider(modifier = Modifier.weight(1f), color = PrimaryBlue.copy(alpha = 0.35f), thickness = 1.5.dp)
                }
            }
        }

        if (unlimitedPackages.isNotEmpty()) {
            item {
                Text(
                    text = "Paket Unlimited",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = PrimaryBlueDark
                )
            }
            items(unlimitedPackages, key = { it.id }) { pkg ->
                val pendingOrderForPkg = snapshot?.recentOrders.orEmpty().firstOrNull {
                    it.packageId == pkg.id && it.status.equals("PENDING", ignoreCase = true)
                }
                CoinPackageCard(
                    pkg = pkg,
                    isHighlighted = pkg.id == promoHighlightPackageId,
                    hasPendingOrder = pendingOrderForPkg != null,
                    isCreatingOrder = coinState.isCreatingOrder,
                    isPhoneConfirmed = coinState.isPhoneConfirmed,
                    isDeviceLocked = coinState.isDeviceLocked,
                    onCreateOrder = {
                        viewModel.clearPromoHighlight()
                        if (pendingOrderForPkg != null) {
                            viewModel.selectCoinOrder(pendingOrderForPkg)
                        } else {
                            viewModel.createCoinOrder(pkg.id)
                        }
                    },
                    onNegoWa = {
                        viewModel.clearPromoHighlight()
                        val waTarget = paymentInfo.adminWa.ifBlank { "081234567890" }
                        val msg = buildString {
                            appendLine("Halo Admin Coin Server,")
                            appendLine("Saya tertarik *${pkg.name}* (Nego via WA Admin).")
                            if (coinState.phone08.isNotBlank()) {
                                appendLine("Nomor Client: ${coinState.phone08}")
                            }
                            append("Mohon info penawaran harga terbaiknya. Terima kasih!")
                        }
                        WhatsAppManager.openWhatsAppChatWithMessage(
                            context = context,
                            rawPhone = waTarget,
                            message = msg,
                            preferBusiness = storeSettings.waPreferBusiness
                        ).onSuccess { viewModel.emitMessage(it) }
                            .onFailure { viewModel.emitMessage("Gagal membuka WhatsApp: ${it.message}") }
                    }
                )
            }
        }

        // Recent Orders
        val recentOrders = snapshot?.recentOrders.orEmpty()
        if (recentOrders.isNotEmpty()) {
            item {
                Text(
                    text = "Riwayat Order Terakhir (${recentOrders.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = SlateTextPrimary,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            items(recentOrders, key = { it.orderCode }) { order ->
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                    border = BorderStroke(1.dp, SlateBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = order.orderCode,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = PrimaryBlue
                            )
                            Text(
                                text = order.packageName.ifBlank { order.packageId },
                                style = MaterialTheme.typography.bodySmall,
                                color = SlateTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (order.createdAt.isNotBlank()) {
                                Text(
                                    text = order.createdAt.take(19),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SlateTextMuted
                                )
                            }
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            if (order.amountIdr > 0L) {
                                Text(
                                    text = Formatters.rupiah(order.amountIdr),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = SlateTextPrimary
                                )
                            }
                            val isPaid = order.status.equals("PAID", true) || order.status.equals("APPROVED", true)
                            Surface(
                                color = if (isPaid) SuccessGreenContainer else PrimaryBlueContainer,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = order.status.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isPaid) SuccessGreen else PrimaryBlue,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            Spacer(Modifier.navigationBarsPadding().height(12.dp))
        }
    }
}

@Composable
private fun CoinAlertBanner(
    title: String,
    message: String,
    isDanger: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        color = if (isDanger) DangerRedContainer else WarningAmberContainer,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, if (isDanger) DangerRed.copy(alpha = 0.45f) else WarningAmber.copy(alpha = 0.5f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = if (isDanger) Icons.Default.ErrorOutline else Icons.Default.WarningAmber,
                contentDescription = null,
                tint = if (isDanger) DangerRed else WarningAmber,
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (isDanger) DangerRed else WarningAmber
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateTextPrimary
                )
            }
        }
    }
}

@Composable
private fun CoinBreakdownPanel(
    client: CoinClientStatus,
    paymentInfo: CoinPaymentInfo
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Rincian Saldo Coin",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = SlateTextPrimary
                    )
                    Text(
                        text = if (client.isUnlimited) {
                            "Status Unlimited Aktif${client.unlimitedUntil?.let { " s/d $it" }.orEmpty()}"
                        } else {
                            "Total Tersedia: ${Formatters.number(client.usableCoins.toLong())} Coin"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (client.isUnlimited) PrimaryBlue else SlateTextSecondary
                    )
                }
                Surface(
                    color = if (client.isUnlimited) PrimaryBlue else if (client.isLowWarning || client.isExhaustedOrBlocked) DangerRedContainer else PrimaryBlueContainer,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (client.isUnlimited) {
                            Icon(
                                imageVector = Icons.Default.Verified,
                                contentDescription = null,
                                tint = PureWhite,
                                modifier = Modifier.size(15.dp)
                            )
                        } else {
                            CoinLetterBadge(
                                sizeDp = 16,
                                highlightDanger = client.isLowWarning || client.isExhaustedOrBlocked
                            )
                        }
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = if (client.isUnlimited) "UNLIMITED" else "${client.usableCoins} COIN",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (client.isUnlimited) PureWhite else if (client.isLowWarning || client.isExhaustedOrBlocked) DangerRed else PrimaryBlue
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CoinStatTile(
                    title = "Coin Free",
                    value = "${client.coinFree}",
                    subtitle = "Default ${paymentInfo.defaultFreeCoins}/bln",
                    accentColor = PrimaryBlue,
                    modifier = Modifier.weight(1f)
                )
                CoinStatTile(
                    title = "Coin Reguler",
                    value = "${client.coinReguler}",
                    subtitle = "Setelah Free habis",
                    accentColor = PrimaryBlueDark,
                    modifier = Modifier.weight(1f)
                )
                CoinStatTile(
                    title = "Coin Cadangan",
                    value = "${client.coinCadangan}",
                    subtitle = "Jatah ${paymentInfo.defaultCadanganCoins}/3 bln",
                    accentColor = DangerRed,
                    modifier = Modifier.weight(1f)
                )
            }

            if (client.cadanganTerpakai > 0) {
                Surface(
                    color = PrimaryBlueContainer.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Coin Cadangan terpakai: ${client.cadanganTerpakai} coin — otomatis terlunasi saat Coin Reguler masuk.",
                        style = MaterialTheme.typography.labelSmall,
                        color = PrimaryBlueDark,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun CoinStatTile(
    title: String,
    value: String,
    subtitle: String,
    accentColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = SlateBackground,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, SlateBorder),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = SlateTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = accentColor
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = SlateTextMuted,
                maxLines = 2
            )
        }
    }
}

@Composable
private fun ActiveCoinOrderCard(
    order: CoinOrderSummary,
    packages: List<CoinPackage>,
    fallbackPayment: CoinPaymentInfo,
    clientPhone08: String,
    isCheckingStatus: Boolean,
    onCheckStatus: () -> Unit,
    onNotifyMessage: (String) -> Unit,
    onSendProofWa: (message: String, adminWa: String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = androidx.compose.runtime.rememberCoroutineScope()
    val bankName = order.bankName.ifBlank { fallbackPayment.bankName }
    val bankAcc = order.bankAccountNo.ifBlank { fallbackPayment.bankAccountNo }
    val bankHolder = order.bankAccountName.ifBlank { fallbackPayment.bankAccountName }
    val adminWa = order.adminWa.ifBlank { fallbackPayment.adminWa }
    val matchedPackage = remember(packages, order.packageId) {
        packages.firstOrNull { it.id == order.packageId }
    }
    val resolvedQrUrl = remember(order.qrCodeUrl, matchedPackage?.qrCodeUrl, fallbackPayment.qrCodeUrl, packages) {
        order.qrCodeUrl.trim()
            .ifBlank { matchedPackage?.qrCodeUrl?.trim().orEmpty() }
            .ifBlank { fallbackPayment.qrCodeUrl.trim() }
            .ifBlank { packages.firstOrNull { it.qrCodeUrl.isNotBlank() }?.qrCodeUrl?.trim().orEmpty() }
    }
    val decodedDataUriBitmap = remember(order.orderCode, resolvedQrUrl) {
        decodeImageDataUriToAndroidBitmap(resolvedQrUrl)
    }
    val qrBitmap = remember(order.qrPayload, order.orderCode) {
        BarcodeGenerator.generateQrBitmap(
            order.qrPayload.ifBlank { "KASIRKU-ORDER|${order.orderCode}|${order.amountIdr}" },
            420
        )
    }
    var isDownloadingQr by remember(order.orderCode) { mutableStateOf(false) }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = PureWhite),
        border = BorderStroke(2.dp, PrimaryBlue),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("coin_active_order_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.QrCode2, contentDescription = null, tint = PrimaryBlue)
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "Detail Pembayaran Order",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = PrimaryBlue
                        )
                        Text(
                            text = order.orderCode,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = SlateTextPrimary
                        )
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Tutup detail order", tint = SlateTextSecondary)
                }
            }

            HorizontalDivider(color = SlateBorder)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = order.packageName.ifBlank { order.packageId },
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = SlateTextPrimary,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = Formatters.rupiah(order.amountIdr),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = DangerRed
                )
            }

            var qrImageFailed by remember(order.orderCode, resolvedQrUrl) { mutableStateOf(false) }
            val trimmedQrUrl = resolvedQrUrl.trim()
            val canLoadHttpQr = trimmedQrUrl.startsWith("http://", ignoreCase = true) ||
                trimmedQrUrl.startsWith("https://", ignoreCase = true)

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SlateBackground, RoundedCornerShape(12.dp))
                    .padding(12.dp),
                contentAlignment = Alignment.Center
            ) {
                if (decodedDataUriBitmap != null) {
                    Image(
                        bitmap = decodedDataUriBitmap.asImageBitmap(),
                        contentDescription = "QR Code Pembayaran ${order.orderCode}",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .size(210.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .testTag("coin_order_qr_server_data")
                    )
                } else if (canLoadHttpQr && !qrImageFailed) {
                    AsyncImage(
                        model = trimmedQrUrl,
                        contentDescription = "QR Code Pembayaran ${order.orderCode}",
                        contentScale = ContentScale.Fit,
                        onError = { qrImageFailed = true },
                        modifier = Modifier
                            .size(210.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .testTag("coin_order_qr_remote")
                    )
                } else if (qrBitmap != null) {
                    Image(
                        bitmap = qrBitmap.asImageBitmap(),
                        contentDescription = "QR Code Pembayaran ${order.orderCode}",
                        modifier = Modifier
                            .size(210.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .testTag("coin_order_qr_generated")
                    )
                }
            }

            OutlinedButton(
                onClick = {
                    if (isDownloadingQr) return@OutlinedButton
                    isDownloadingQr = true
                    coroutineScope.launch {
                        val res = saveCoinOrderQrToDevice(
                            context = context,
                            orderCode = order.orderCode,
                            decodedBitmap = decodedDataUriBitmap,
                            remoteUrl = trimmedQrUrl.takeIf { canLoadHttpQr }.orEmpty(),
                            fallbackBitmap = qrBitmap
                        )
                        isDownloadingQr = false
                        res.onSuccess { msg -> onNotifyMessage(msg) }
                            .onFailure { err -> onNotifyMessage("Gagal mengunduh QR: ${err.message}") }
                    }
                },
                enabled = !isDownloadingQr && (decodedDataUriBitmap != null || canLoadHttpQr || qrBitmap != null),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.2.dp, PrimaryBlue),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = PrimaryBlue),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("coin_download_qr_button")
            ) {
                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (isDownloadingQr) "Menyimpan QR..." else "Unduh QR Pembayaran",
                    fontWeight = FontWeight.Bold
                )
            }

            Surface(
                color = PrimaryBlueContainer.copy(alpha = 0.45f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.AccountBalance, contentDescription = null, tint = PrimaryBlue, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Transfer Bank $bankName",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = PrimaryBlue
                        )
                    }
                    Text(
                        text = "No. Rek: $bankAcc",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = SlateTextPrimary
                    )
                    Text(
                        text = "a.n. $bankHolder",
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateTextSecondary
                    )
                }
            }

            Button(
                onClick = {
                    val waMsg = buildString {
                        appendLine("Halo Admin Coin Server,")
                        appendLine("Saya sudah melakukan transfer untuk top up Coin Server:")
                        appendLine("• Kode Order: ${order.orderCode}")
                        appendLine("• Paket: ${order.packageName.ifBlank { order.packageId }}")
                        appendLine("• Nominal: ${Formatters.rupiah(order.amountIdr)}")
                        appendLine("• No. WA Client: $clientPhone08")
                        appendLine("• Bank Tujuan: $bankName ($bankAcc a.n. $bankHolder)")
                        append("Mohon verifikasi dan aktivasi saldo coin kami. Terima kasih.")
                    }
                    onSendProofWa(waMsg, adminWa)
                },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue, contentColor = PureWhite),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("coin_send_proof_wa_button")
            ) {
                Icon(Icons.Default.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Kirim Bukti Transfer via WhatsApp", fontWeight = FontWeight.Bold)
            }

            OutlinedButton(
                onClick = onCheckStatus,
                enabled = !isCheckingStatus,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.2.dp, SuccessGreen),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = SuccessGreen),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .testTag("coin_check_order_status_button")
            ) {
                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (isCheckingStatus) "Memeriksa Status Koin..." else "Cek Status Pembayaran & Koin",
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun OfflineCoinFailuresCard(
    failures: List<OfflineCoinFailureRecord>,
    onDismissFailure: (String) -> Unit,
    onClearAll: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = DangerRedContainer),
        border = BorderStroke(1.dp, DangerRed.copy(alpha = 0.5f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("coin_offline_failures_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = DangerRed, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Sinkron Koin Offline Gagal (${failures.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = DangerRed
                    )
                }
                TextButton(
                    onClick = onClearAll,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text("Bersihkan Semua", style = MaterialTheme.typography.labelSmall, color = DangerRed, fontWeight = FontWeight.Bold)
                }
            }
            failures.forEach { failure ->
                Surface(
                    color = PureWhite,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, DangerRed.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${failure.actionType} • ${failure.refCode}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = SlateTextPrimary
                            )
                            Text(
                                text = failure.errorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = DangerRed
                            )
                        }
                        IconButton(onClick = { onDismissFailure(failure.id) }, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Default.Close, contentDescription = "Hapus Peringatan", tint = SlateTextMuted, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CoinPackageCard(
    pkg: CoinPackage,
    isHighlighted: Boolean = false,
    hasPendingOrder: Boolean = false,
    isCreatingOrder: Boolean,
    isPhoneConfirmed: Boolean,
    isDeviceLocked: Boolean = false,
    onCreateOrder: () -> Unit,
    onNegoWa: () -> Unit
) {
    val isNego = pkg.isNego
    val isPromo = remember(pkg) { isPromoBannerEligible(pkg) }
    val dynPrice = remember(pkg) { computeDynamicPackagePrice(pkg) }
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = when {
                isHighlighted -> PrimaryBlueContainer.copy(alpha = 0.6f)
                isNego -> PrimaryBlueContainer.copy(alpha = 0.45f)
                else -> PureWhite
            }
        ),
        border = BorderStroke(
            width = if (isHighlighted || isNego) 2.dp else 1.dp,
            color = when {
                isHighlighted -> PrimaryBlue
                isNego -> PrimaryBlue
                else -> SlateBorder
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isHighlighted || isNego) 5.dp else 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("coin_package_card_${pkg.id}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (isHighlighted) {
                            Surface(color = SuccessGreen, shape = RoundedCornerShape(6.dp)) {
                                Text(
                                    text = "PROMO DIPILIH",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = PureWhite,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        } else if (isPromo) {
                            Surface(color = WarningAmber, shape = RoundedCornerShape(6.dp)) {
                                Text(
                                    text = "PROMO",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = PureWhite,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                        if (isNego) {
                            Surface(color = DangerRed, shape = RoundedCornerShape(6.dp)) {
                                Text(
                                    text = "PALING HEMAT • NEGO WA ADMIN",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = PureWhite,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    if (isHighlighted || isPromo || isNego) {
                        Spacer(Modifier.height(6.dp))
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CoinLetterBadge(sizeDp = 24, highlightDanger = isNego)
                        Text(
                            text = pkg.name,
                            style = MaterialTheme.typography.titleLarge.copy(fontSize = 18.sp),
                            fontWeight = FontWeight.ExtraBold,
                            color = SlateTextPrimary
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                Column(horizontalAlignment = Alignment.End) {
                    if (dynPrice.isNego) {
                        Text(
                            text = "Nego WA",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = DangerRed
                        )
                    } else {
                        if (dynPrice.hasAdjustments && dynPrice.basePrice != dynPrice.finalPrice) {
                            Text(
                                text = Formatters.rupiah(dynPrice.basePrice),
                                style = MaterialTheme.typography.labelSmall,
                                textDecoration = TextDecoration.LineThrough,
                                color = SlateTextMuted
                            )
                        }
                        Text(
                            text = Formatters.rupiah(dynPrice.finalPrice),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = PrimaryBlue
                        )
                    }
                }
            }

            if (!dynPrice.isNego && dynPrice.hasAdjustments) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (pkg.discountPercent > 0.0) {
                        Surface(color = SuccessGreenContainer, shape = RoundedCornerShape(6.dp)) {
                            Text(
                                text = "Diskon ${formatPercentLabel(pkg.discountPercent)}% (-${Formatters.rupiah(dynPrice.discountAmount)})",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = SuccessGreen,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    }
                    if (pkg.serviceFeePercent > 0.0) {
                        Surface(color = PrimaryBlueContainer.copy(alpha = 0.6f), shape = RoundedCornerShape(6.dp)) {
                            Text(
                                text = "Biaya Layanan ${formatPercentLabel(pkg.serviceFeePercent)}% (+${Formatters.rupiah(dynPrice.serviceFeeAmount)})",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                color = PrimaryBlueDark,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    }
                    if (pkg.taxPercent > 0.0) {
                        Surface(color = WarningAmberContainer, shape = RoundedCornerShape(6.dp)) {
                            Text(
                                text = "Pajak ${formatPercentLabel(pkg.taxPercent)}% (+${Formatters.rupiah(dynPrice.taxAmount)})",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                color = WarningAmber,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }

            if (isPromo) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = SlateBackground,
                    border = BorderStroke(1.dp, SlateBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp)
                ) {
                    PromoPosterImage(
                        posterUrl = pkg.promoPosterUrl,
                        contentDescription = "Poster Promo ${pkg.name}",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            if (pkg.description.isNotBlank()) {
                Text(
                    text = pkg.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateTextSecondary
                )
            }

            if (isNego) {
                Button(
                    onClick = onNegoWa,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = DangerRed, contentColor = PureWhite),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("coin_nego_wa_button")
                ) {
                    Icon(Icons.Default.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Nego via WhatsApp Admin", fontWeight = FontWeight.Bold)
                }
            } else {
                Button(
                    onClick = onCreateOrder,
                    enabled = !isCreatingOrder && isPhoneConfirmed && !isDeviceLocked,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isHighlighted) SuccessGreen else PrimaryBlue,
                        contentColor = PureWhite
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("coin_order_btn_${pkg.id}")
                ) {
                    if (isCreatingOrder) {
                        CircularProgressIndicator(
                            color = PureWhite,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Membuat Order...", fontWeight = FontWeight.Bold)
                    } else {
                        Text(
                            text = when {
                                isDeviceLocked -> "Perangkat Terkunci"
                                !isPhoneConfirmed -> "Konfirmasi No. WA Dulu"
                                hasPendingOrder -> "Lihat Order Pending"
                                isHighlighted -> "Buat Order Sekarang"
                                else -> "Buat Order"
                            },
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

private fun formatPercentLabel(value: Double): String {
    return if (value % 1.0 == 0.0) value.toInt().toString() else value.toString()
}

private suspend fun saveCoinOrderQrToDevice(
    context: Context,
    orderCode: String,
    decodedBitmap: Bitmap?,
    remoteUrl: String,
    fallbackBitmap: Bitmap?
): Result<String> = withContext(Dispatchers.IO) {
    runCatching {
        val targetBitmap = decodedBitmap
            ?: remoteUrl.takeIf { it.isNotBlank() }?.let { urlStr ->
                runCatching {
                    val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 8_000
                        readTimeout = 8_000
                    }
                    conn.inputStream.use { BitmapFactory.decodeStream(it) }
                }.getOrNull()
            }
            ?: fallbackBitmap
            ?: throw IllegalStateException("Gambar QR belum tersedia untuk diunduh.")

        val safeCode = orderCode.replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { "CoinOrder" }
        val fileName = "QR_Pembayaran_${safeCode}.png"

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/KasirKU")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Gagal membuat file di folder Downloads.")
            resolver.openOutputStream(uri)?.use { out ->
                targetBitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            } ?: throw IllegalStateException("Gagal menulis gambar QR.")
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            "QR Pembayaran disimpan ke Downloads/KasirKU/$fileName"
        } else {
            val outFile = File(context.cacheDir, fileName)
            FileOutputStream(outFile).use { out ->
                targetBitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            withContext(Dispatchers.Main) {
                context.startActivity(Intent.createChooser(shareIntent, "Simpan / Bagikan QR Pembayaran"))
            }
            "QR Pembayaran siap disimpan/dibagikan ($fileName)."
        }
    }
}
