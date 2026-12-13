package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.domain.model.CoinTopupSuccessNotice
import com.example.domain.model.CoinUiState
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
import com.example.util.Formatters

@Composable
fun CoinLetterBadge(
    sizeDp: Int = 24,
    modifier: Modifier = Modifier,
    highlightDanger: Boolean = false
) {
    val bgBrush = if (highlightDanger) {
        Brush.linearGradient(listOf(DangerRed, Color(0xFFB91C1C)))
    } else {
        Brush.linearGradient(listOf(PrimaryBlue, PrimaryBlueDark))
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(bgBrush)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size((sizeDp - 4).coerceAtLeast(14).dp)
                .clip(CircleShape)
                .background(PureWhite.copy(alpha = 0.16f))
        ) {
            Text(
                text = "C",
                color = PureWhite,
                fontWeight = FontWeight.ExtraBold,
                fontSize = (sizeDp * 0.56f).coerceIn(10f, 20f).sp,
                lineHeight = (sizeDp * 0.6f).coerceIn(11f, 22f).sp
            )
        }
    }
}

@Composable
fun HeaderCoinSummaryChip(
    coinState: CoinUiState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val client = coinState.statusSnapshot?.client
    val isAlert = client?.isExhaustedOrBlocked == true || client?.isLowWarning == true
    val borderColor = when {
        client?.isExhaustedOrBlocked == true -> DangerRed.copy(alpha = 0.6f)
        client?.isUnlimited == true -> PrimaryBlue
        else -> PrimaryBlue.copy(alpha = 0.35f)
    }
    val bgColor = when {
        client?.isExhaustedOrBlocked == true -> DangerRedContainer.copy(alpha = 0.65f)
        else -> PrimaryBlueContainer.copy(alpha = 0.48f)
    }

    Surface(
        color = bgColor,
        shape = RoundedCornerShape(20.dp),
        border = null,
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .testTag("header_coin_summary_chip")
    ) {
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            CoinLetterBadge(
                sizeDp = 20,
                highlightDanger = isAlert
            )
            HeaderCoinMicroStat(
                label = "Free",
                value = client?.coinFree?.toString() ?: "-",
                accent = PrimaryBlue
            )
            Text("•", fontSize = 9.sp, color = SlateTextMuted)
            HeaderCoinMicroStat(
                label = "Reguler",
                value = client?.coinReguler?.toString() ?: "-",
                accent = PrimaryBlueDark
            )
            Text("•", fontSize = 9.sp, color = SlateTextMuted)
            HeaderCoinMicroStat(
                label = "Cadangan",
                value = client?.coinCadangan?.toString() ?: "-",
                accent = DangerRed
            )
            if (client?.isUnlimited == true) {
                Surface(
                    color = PrimaryBlue,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = "UNL",
                        fontSize = 8.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = PureWhite,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                    )
                }
            }
            if (coinState.pendingOfflineCoinCount > 0) {
                Surface(
                    color = WarningAmberContainer,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = "+${coinState.pendingOfflineCoinCount}",
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold,
                        color = WarningAmber,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun HeaderCoinMicroStat(
    label: String,
    value: String,
    accent: Color
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            fontSize = 8.sp,
            lineHeight = 9.sp,
            fontWeight = FontWeight.Medium,
            color = SlateTextSecondary,
            maxLines = 1
        )
        Text(
            text = value,
            fontSize = 10.sp,
            lineHeight = 11.sp,
            fontWeight = FontWeight.ExtraBold,
            color = accent,
            maxLines = 1
        )
    }
}

@Composable
fun TopLowCoinNotificationOverlay(
    visible: Boolean,
    coinState: CoinUiState,
    onOpenPusatCoin: () -> Unit,
    onDismiss: () -> Unit
) {
    val client = coinState.statusSnapshot?.client
    val isDepleted = com.example.domain.model.CoinRuleHelper.isCadanganDepleted(client)
    val isUsingBackupOrReguler = (client?.cadanganTerpakai ?: 0) > 0 || (client?.coinFree ?: 0) <= 0
    val headline = when {
        isDepleted -> "Koin Cadangan Habis (0)"
        isUsingBackupOrReguler -> "Pemakaian Melebihi Koin Free"
        else -> "Koin Free Tinggal ${client?.coinFree ?: 0}"
    }
    val description = when {
        isDepleted -> "Transaksi dijeda sampai Anda mengisi koin atau mengaktifkan Paket Unlimited di Pusat Coin."
        isUsingBackupOrReguler -> "Koin Free telah habis & menggunakan Koin Reguler/Cadangan. Segera isi koin atau beli Paket Unlimited di Pusat Coin."
        else -> "Segera isi koin atau beli Paket Unlimited di Pusat Coin sebelum transaksi Anda terhenti."
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + slideInVertically { -it / 2 },
        exit = fadeOut() + slideOutVertically { -it / 2 }
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Outside-tap scrim to dismiss cleanly without blocking visuals
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.08f))
                    .clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() }
                    ) { onDismiss() }
                    .testTag("top_low_coin_scrim")
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                contentAlignment = Alignment.TopCenter
            ) {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                    border = BorderStroke(
                        1.4.dp,
                        if (isDepleted) DangerRed.copy(alpha = 0.7f) else PrimaryBlue.copy(alpha = 0.45f)
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 12.dp),
                    modifier = Modifier
                        .widthIn(max = 520.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .clickable {
                            onDismiss()
                            onOpenPusatCoin()
                        }
                        .testTag("top_low_coin_banner")
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    colors = if (isDepleted) {
                                        listOf(DangerRedContainer.copy(alpha = 0.55f), PureWhite)
                                    } else {
                                        listOf(PrimaryBlueContainer.copy(alpha = 0.55f), PureWhite)
                                    }
                                )
                            )
                            .padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CoinLetterBadge(
                                sizeDp = 36,
                                highlightDanger = isDepleted || isUsingBackupOrReguler,
                                modifier = Modifier.padding(top = 2.dp)
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Surface(
                                        color = if (isDepleted) DangerRed else PrimaryBlue,
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = if (isDepleted) "AKSI DIPERLUKAN" else "INFO KOIN",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = PureWhite,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                    Text(
                                        text = headline,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isDepleted) DangerRed else SlateTextPrimary
                                    )
                                }
                                Text(
                                    text = description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SlateTextSecondary
                                )
                                Surface(
                                    color = PrimaryBlue,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.padding(top = 2.dp)
                                ) {
                                    Text(
                                        text = "Isi Koin / Paket Unlimited →",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = PureWhite,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("top_low_coin_close_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Tutup Notifikasi Koin",
                                    tint = SlateTextSecondary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CoinTopupSuccessDialog(
    notice: CoinTopupSuccessNotice,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = PureWhite),
            border = BorderStroke(1.dp, PrimaryBlue.copy(alpha = 0.2f)),
            elevation = CardDefaults.cardElevation(defaultElevation = 10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("coin_topup_success_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(contentAlignment = Alignment.BottomEnd) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(68.dp)
                            .clip(CircleShape)
                            .background(PrimaryBlueContainer.copy(alpha = 0.7f))
                    ) {
                        CoinLetterBadge(sizeDp = 46)
                    }
                    Surface(
                        color = PureWhite,
                        shape = CircleShape,
                        modifier = Modifier.size(26.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = SuccessGreen,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }

                Text(
                    text = notice.title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = SlateTextPrimary,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = notice.subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = SlateTextSecondary,
                    textAlign = TextAlign.Center
                )

                Surface(
                    color = if (notice.isUnlimitedActivated) PrimaryBlueContainer else SuccessGreenContainer,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(
                        1.dp,
                        if (notice.isUnlimitedActivated) PrimaryBlue.copy(alpha = 0.35f)
                        else SuccessGreen.copy(alpha = 0.4f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (notice.isUnlimitedActivated) {
                                Icon(
                                    imageVector = Icons.Default.Verified,
                                    contentDescription = null,
                                    tint = PrimaryBlue,
                                    modifier = Modifier.size(18.dp)
                                )
                            } else {
                                CoinLetterBadge(sizeDp = 18)
                            }
                            Text(
                                text = when {
                                    notice.isUnlimitedActivated -> "UNLIMITED COIN AKTIF"
                                    notice.addedCoins > 0 -> "+${Formatters.number(notice.addedCoins.toLong())} Koin Masuk"
                                    else -> "Koin Telah Diperbarui"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (notice.isUnlimitedActivated) PrimaryBlue else SuccessGreen
                            )
                        }
                        Text(
                            text = if (notice.isUnlimitedActivated && !notice.unlimitedUntil.isNullOrBlank()) {
                                "Aktif s/d ${notice.unlimitedUntil}"
                            } else {
                                "Total Saldo Saat Ini: ${Formatters.number(notice.newTotalCoins.toLong())} Coin"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = SlateTextPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (notice.orderCode.isNotBlank()) {
                            Text(
                                text = "Order ${notice.orderCode}",
                                style = MaterialTheme.typography.labelSmall,
                                color = SlateTextMuted
                            )
                        }
                    }
                }

                Button(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue, contentColor = PureWhite),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("coin_topup_success_dismiss_button")
                ) {
                    Text("Selesai", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

fun buildGoogleSitesEmbedHtml(webAppUrl: String): String {
    val trimmed = webAppUrl.trim()
    val cleanUrl = trimmed
        .takeIf { com.example.data.local.SessionPreferences.isValidPublicWebUrl(it) }
        ?: com.example.data.local.SessionPreferences.DEFAULT_WEB_APP_URL
            .let { if (it.startsWith("http://") || it.startsWith("https://")) it else "https://$it" }
    return """
        <div style="width:100%;max-width:100%;height:88vh;min-height:680px;border-radius:14px;overflow:hidden;border:1px solid #E2E8F0;background:#F8FAFC;">
          <iframe
            src="$cleanUrl"
            style="width:100%;height:100%;border:0;"
            allow="camera; clipboard-read; clipboard-write"
            allowfullscreen
            loading="lazy"
            title="Kasir KU Web POS">
          </iframe>
        </div>
    """.trimIndent()
}

@Composable
fun GoogleSitesEmbedGuideDialog(
    embedHtml: String,
    onCopyHtml: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.Language, contentDescription = null, tint = PrimaryBlue) },
        title = {
            Text(
                text = "Panduan Lengkap Embed Google Sites",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Ikuti langkah berikut agar tampilan Web Kasir KU tampil penuh dan responsif di Google Sites:",
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateTextSecondary
                )
                GoogleSitesStepRow(
                    step = "1",
                    title = "Buka Editor Google Sites",
                    detail = "Masuk ke sites.google.com lalu buka halaman situs Anda."
                )
                GoogleSitesStepRow(
                    step = "2",
                    title = "Pilih Menu Sisipkan -> Sematkan (Embed)",
                    detail = "Di panel kanan pilih 'Sisipkan' (Insert), klik 'Sematkan' (Embed), lalu pilih tab 'Sematkan Kode' (Embed Code)."
                )
                GoogleSitesStepRow(
                    step = "3",
                    title = "Tempel Kode HTML Responsif",
                    detail = "Klik 'Salin Kode HTML' di aplikasi ini, lalu tempel kode <iframe> ke kotak Google Sites."
                )
                GoogleSitesStepRow(
                    step = "4",
                    title = "Tarik Lebar & Tinggi Frame",
                    detail = "Klik 'Berikutnya' -> 'Sisipkan', lalu tarik sudut frame hingga selebar halaman agar menu POS & tombol nyaman dipakai."
                )
                GoogleSitesStepRow(
                    step = "5",
                    title = "Publikasikan & Uji",
                    detail = "Klik tombol 'Publikasikan' (Publish) di kanan atas Google Sites dan buka link situs untuk mulai bertransaksi."
                )
                HorizontalDivider(color = SlateBorder)
                Text(
                    text = "Pratinjau Kode HTML:",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = PrimaryBlue
                )
                Surface(
                    color = SlateBackground,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, SlateBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = embedHtml,
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        color = SlateTextPrimary,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onCopyHtml,
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                modifier = Modifier.testTag("google_sites_guide_copy_button")
            ) {
                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Salin Kode HTML")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Tutup")
            }
        }
    )
}

@Composable
private fun GoogleSitesStepRow(step: String, title: String, detail: String) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top,
        modifier = Modifier.fillMaxWidth()
    ) {
        Surface(
            color = PrimaryBlue,
            shape = CircleShape,
            modifier = Modifier.size(22.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = step,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = PureWhite
                )
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = SlateTextPrimary
            )
            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall,
                color = SlateTextSecondary
            )
        }
    }
}
