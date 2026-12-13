package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import com.example.domain.model.AppHeaderNotification
import com.example.domain.model.CoinPackage
import com.example.domain.model.NotificationSeverity
import com.example.domain.model.computeDynamicPackagePrice
import com.example.domain.model.isPromoBannerEligible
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

fun decodeImageDataUriToAndroidBitmap(raw: String): Bitmap? {
    val trimmed = raw.trim()
    if (!trimmed.startsWith("data:image", ignoreCase = true)) return null
    val commaIdx = trimmed.indexOf(',')
    if (commaIdx <= 0 || commaIdx >= trimmed.length - 1) return null
    return runCatching {
        val base64Payload = trimmed.substring(commaIdx + 1)
            .replace("\n", "")
            .replace("\r", "")
            .trim()
        val bytes = Base64.decode(base64Payload, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    }.getOrNull()
}

fun decodeImageDataUriBitmap(raw: String): ImageBitmap? =
    decodeImageDataUriToAndroidBitmap(raw)?.asImageBitmap()

@Composable
fun WelcomeTopPopupBanner(
    message: String?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = !message.isNullOrBlank(),
        enter = slideInVertically(tween(260)) { -it } + fadeIn(tween(220)),
        exit = slideOutVertically(tween(220)) { -it } + fadeOut(tween(180)),
        modifier = modifier
    ) {
        if (!message.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                contentAlignment = Alignment.TopCenter
            ) {
                Surface(
                    color = PureWhite,
                    shape = RoundedCornerShape(16.dp),
                    shadowElevation = 8.dp,
                    border = BorderStroke(1.dp, PrimaryBlue.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .widthIn(max = 480.dp)
                        .fillMaxWidth()
                        .testTag("welcome_top_popup_banner")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            color = SuccessGreenContainer,
                            shape = CircleShape,
                            modifier = Modifier.size(36.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = SuccessGreen,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Berhasil Masuk",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = PrimaryBlue
                            )
                            Text(
                                text = message,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = SlateTextPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("welcome_top_popup_close_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Tutup Ucapan Selamat Datang",
                                tint = SlateTextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun HeaderNotificationPopupDialog(
    notification: AppHeaderNotification,
    onActionClick: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val (accent, container, icon) = when (notification.severity) {
        NotificationSeverity.ERROR -> Triple(DangerRed, DangerRedContainer, Icons.Default.ErrorOutline)
        NotificationSeverity.WARNING -> Triple(WarningAmber, WarningAmberContainer, Icons.Default.WarningAmber)
        NotificationSeverity.SUCCESS -> Triple(SuccessGreen, SuccessGreenContainer, Icons.Default.CheckCircle)
        NotificationSeverity.INFO -> Triple(PrimaryBlue, PrimaryBlueContainer, Icons.Default.Info)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Surface(
                color = container,
                shape = CircleShape,
                modifier = Modifier.size(48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(26.dp))
                }
            }
        },
        title = {
            Text(
                text = notification.title,
                fontWeight = FontWeight.Bold,
                color = SlateTextPrimary
            )
        },
        text = {
            Text(
                text = notification.message,
                style = MaterialTheme.typography.bodyMedium,
                color = SlateTextPrimary
            )
        },
        confirmButton = {
            if (notification.targetAction != "NONE") {
                Button(
                    onClick = {
                        onDismiss()
                        onActionClick(notification.targetAction)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = accent),
                    modifier = Modifier.testTag("header_notification_popup_action_button")
                ) {
                    Text(if (notification.targetAction == "PUSAT_COIN") "Buka Pusat Koin" else "Buka Setup")
                }
            } else {
                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                    modifier = Modifier.testTag("header_notification_popup_ok_button")
                ) {
                    Text("Mengerti")
                }
            }
        },
        dismissButton = {
            if (notification.targetAction != "NONE") {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("header_notification_popup_dismiss_button")
                ) {
                    Text("Tutup")
                }
            }
        }
    )
}

@Composable
fun HeaderNotificationStrip(
    notification: AppHeaderNotification?,
    onActionClick: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = notification != null,
        enter = expandVertically(tween(220)) + fadeIn(tween(200)),
        exit = shrinkVertically(tween(180)) + fadeOut(tween(160)),
        modifier = modifier
    ) {
        if (notification != null) {
            val (bg, fg, icon) = when (notification.severity) {
                NotificationSeverity.ERROR -> Triple(DangerRedContainer, DangerRed, Icons.Default.ErrorOutline)
                NotificationSeverity.WARNING -> Triple(WarningAmberContainer, WarningAmber, Icons.Default.WarningAmber)
                NotificationSeverity.SUCCESS -> Triple(SuccessGreenContainer, SuccessGreen, Icons.Default.CheckCircle)
                NotificationSeverity.INFO -> Triple(PrimaryBlueContainer, PrimaryBlue, Icons.Default.Info)
            }
            Surface(
                color = bg,
                border = BorderStroke(1.dp, fg.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = notification.targetAction != "NONE") {
                        onActionClick(notification.targetAction)
                        onDismiss()
                    }
                    .testTag("header_active_notification_strip")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, top = 7.dp, bottom = 7.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = fg,
                        modifier = Modifier.size(18.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = notification.title,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = fg,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = notification.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = SlateTextPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (notification.targetAction != "NONE") {
                        TextButton(
                            onClick = {
                                onActionClick(notification.targetAction)
                                onDismiss()
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = if (notification.targetAction == "PUSAT_COIN") "Pusat Coin" else "Setup",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = fg
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("header_strip_dismiss_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Tutup Notifikasi",
                            tint = SlateTextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PromoPosterImage(
    posterUrl: String,
    contentDescription: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop
) {
    val trimmed = posterUrl.trim()
    val dataUriBitmap = remember(trimmed) { decodeImageDataUriBitmap(trimmed) }
    Box(
        modifier = modifier.background(SlateBackground),
        contentAlignment = Alignment.Center
    ) {
        when {
            dataUriBitmap != null -> {
                Image(
                    bitmap = dataUriBitmap,
                    contentDescription = contentDescription,
                    contentScale = contentScale,
                    modifier = Modifier.fillMaxSize()
                )
            }
            trimmed.isNotBlank() && !trimmed.startsWith("data:", ignoreCase = true) -> {
                AsyncImage(
                    model = trimmed,
                    contentDescription = contentDescription,
                    contentScale = contentScale,
                    modifier = Modifier.fillMaxSize()
                )
            }
            else -> {
                Icon(
                    imageVector = Icons.Default.LocalOffer,
                    contentDescription = contentDescription,
                    tint = PrimaryBlue,
                    modifier = Modifier.size(36.dp)
                )
            }
        }
    }
}

@Composable
fun CoinPromoPosterDialog(
    pkg: CoinPackage,
    onClaimPromo: (CoinPackage) -> Unit,
    onDismiss: () -> Unit
) {
    val dynPrice = remember(pkg) { computeDynamicPackagePrice(pkg) }
    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = PureWhite),
            border = BorderStroke(1.5.dp, PrimaryBlue.copy(alpha = 0.3f)),
            elevation = CardDefaults.cardElevation(defaultElevation = 12.dp),
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .testTag("coin_promo_poster_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 170.dp, max = 270.dp)
                        .background(SlateBackground)
                ) {
                    PromoPosterImage(
                        posterUrl = pkg.promoPosterUrl,
                        contentDescription = "Poster Promo ${pkg.name}",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                    Surface(
                        color = DangerRed,
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Campaign,
                                contentDescription = null,
                                tint = PureWhite,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "PROMO SPESIAL",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = PureWhite
                            )
                        }
                    }
                    Surface(
                        color = PureWhite.copy(alpha = 0.92f),
                        shape = CircleShape,
                        shadowElevation = 2.dp,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .size(48.dp)
                    ) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("promo_poster_dialog_close_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Tutup Promo",
                                tint = SlateTextPrimary
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = pkg.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = SlateTextPrimary
                            )
                            if (pkg.description.isNotBlank()) {
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = pkg.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SlateTextSecondary,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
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

                    if (pkg.discountPercent > 0.0 && !dynPrice.isNego) {
                        val pctText = if (pkg.discountPercent % 1.0 == 0.0) {
                            pkg.discountPercent.toInt().toString()
                        } else {
                            pkg.discountPercent.toString()
                        }
                        Surface(
                            color = SuccessGreenContainer,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "Hemat $pctText% (-${Formatters.rupiah(dynPrice.discountAmount)})",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = SuccessGreen,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("promo_poster_dialog_dismiss_button")
                        ) {
                            Text("Nanti Saja", color = SlateTextSecondary)
                        }
                        Button(
                            onClick = { onClaimPromo(pkg) },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PrimaryBlue,
                                contentColor = PureWhite
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("promo_poster_dialog_cta_button")
                        ) {
                            Text("Lihat Paket Promo", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CoinPromoBannerSection(
    packages: List<CoinPackage>,
    onSelectPromo: (CoinPackage) -> Unit,
    modifier: Modifier = Modifier,
    title: String = "Promo Spesial Koin"
) {
    val promoPackages = remember(packages) {
        packages.filter { isPromoBannerEligible(it) }
    }
    if (promoPackages.isEmpty()) return

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("coin_promo_banner_section"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Campaign,
                    contentDescription = null,
                    tint = DangerRed,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = SlateTextPrimary
                )
            }
            if (promoPackages.size > 1) {
                Text(
                    text = "${promoPackages.size} Promo Aktif",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = PrimaryBlue
                )
            }
        }

        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val cardWidth = if (promoPackages.size == 1) maxWidth else (maxWidth * 0.86f).coerceAtMost(340.dp)
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(promoPackages, key = { it.id }) { pkg ->
                    val dynPrice = remember(pkg) { computeDynamicPackagePrice(pkg) }
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = PureWhite),
                        border = BorderStroke(1.2.dp, PrimaryBlue.copy(alpha = 0.35f)),
                        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                        modifier = Modifier
                            .width(cardWidth)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onSelectPromo(pkg) }
                            .testTag("coin_promo_banner_card_${pkg.id}")
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(140.dp)
                                    .background(SlateBackground)
                            ) {
                                PromoPosterImage(
                                    posterUrl = pkg.promoPosterUrl,
                                    contentDescription = "Banner Promo ${pkg.name}",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .align(Alignment.BottomCenter)
                                        .background(
                                            Brush.verticalGradient(
                                                colors = listOf(
                                                    Color.Transparent,
                                                    Color.Black.copy(alpha = 0.45f)
                                                )
                                            )
                                        )
                                        .height(40.dp)
                                )
                                Surface(
                                    color = DangerRed,
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(10.dp)
                                ) {
                                    Text(
                                        text = if (pkg.discountPercent > 0.0 && !dynPrice.isNego) {
                                            val pct = if (pkg.discountPercent % 1.0 == 0.0) pkg.discountPercent.toInt().toString() else pkg.discountPercent.toString()
                                            "PROMO • DISKON $pct%"
                                        } else {
                                            "PROMO"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = PureWhite,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = pkg.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = SlateTextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (dynPrice.isNego) "Penawaran Spesial • Nego WA" else Formatters.rupiah(dynPrice.finalPrice),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (dynPrice.isNego) DangerRed else PrimaryBlue
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Surface(
                                    color = PrimaryBlueContainer,
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text(
                                        text = "Lihat Paket",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = PrimaryBlueDark,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DashboardPromoMarqueeBanner(
    packages: List<CoinPackage>,
    onSelectPromo: (CoinPackage) -> Unit,
    modifier: Modifier = Modifier
) {
    val promoPackages = remember(packages) {
        packages.filter { isPromoBannerEligible(it) }
    }
    if (promoPackages.isEmpty()) return

    var containerWidthPx by remember { mutableIntStateOf(0) }
    var cycleWidthPx by remember { mutableIntStateOf(0) }
    val durationMs = remember(promoPackages.size) {
        (promoPackages.size * 5200).coerceIn(6500, 24000)
    }
    val infiniteTransition = rememberInfiniteTransition(label = "promo_marquee")
    val progress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = durationMs, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "promo_marquee_progress"
    )

    Surface(
        color = PureWhite,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, PrimaryBlue.copy(alpha = 0.25f)),
        shadowElevation = 2.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("coin_promo_banner_section")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                color = DangerRed,
                shape = RoundedCornerShape(8.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Campaign,
                        contentDescription = null,
                        tint = PureWhite,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "PROMO",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = PureWhite
                    )
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
                    .clipToBounds()
                    .onSizeChanged { containerWidthPx = it.width },
                contentAlignment = Alignment.CenterStart
            ) {
                // Hidden single-cycle measurement row
                Row(
                    modifier = Modifier
                        .onSizeChanged { cycleWidthPx = it.width }
                        .graphicsLayer { alpha = 0f },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    promoPackages.forEach { pkg ->
                        PromoMarqueeChip(pkg = pkg, onClick = {})
                        Spacer(Modifier.width(12.dp))
                    }
                }

                if (cycleWidthPx > 0) {
                    val shiftPx = progress * cycleWidthPx
                    val minRepeatCount = ((containerWidthPx / cycleWidthPx) + 2).coerceAtLeast(2)
                    // Render copies moving continuously left-to-right (+X)
                    for (copyIdx in -1 until minRepeatCount) {
                        val startOffset = shiftPx + (copyIdx * cycleWidthPx)
                        if (startOffset < containerWidthPx && startOffset + cycleWidthPx > 0f) {
                            Row(
                                modifier = Modifier.graphicsLayer { translationX = startOffset },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                promoPackages.forEach { pkg ->
                                    PromoMarqueeChip(
                                        pkg = pkg,
                                        onClick = { onSelectPromo(pkg) },
                                        testTag = if (copyIdx == 0) "coin_promo_banner_card_${pkg.id}" else null
                                    )
                                    Spacer(Modifier.width(12.dp))
                                }
                            }
                        }
                    }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        promoPackages.forEach { pkg ->
                            PromoMarqueeChip(
                                pkg = pkg,
                                onClick = { onSelectPromo(pkg) },
                                testTag = "coin_promo_banner_card_${pkg.id}"
                            )
                            Spacer(Modifier.width(12.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PromoMarqueeChip(
    pkg: CoinPackage,
    onClick: () -> Unit,
    testTag: String? = null
) {
    val dynPrice = remember(pkg) { computeDynamicPackagePrice(pkg) }
    val priceLabel = if (dynPrice.isNego) "Nego WA" else Formatters.rupiah(dynPrice.finalPrice)
    val pctLabel = if (pkg.discountPercent > 0.0 && !dynPrice.isNego) {
        val pct = if (pkg.discountPercent % 1.0 == 0.0) pkg.discountPercent.toInt().toString() else pkg.discountPercent.toString()
        " • -$pct%"
    } else ""

    Surface(
        color = SlateBackground,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, SlateBorder.copy(alpha = 0.85f)),
        modifier = Modifier
            .height(42.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PromoPosterImage(
                posterUrl = pkg.promoPosterUrl,
                contentDescription = "Banner Promo ${pkg.name}",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(7.dp))
            )
            Column(verticalArrangement = Arrangement.Center) {
                Text(
                    text = pkg.name,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = SlateTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "$priceLabel$pctLabel",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (dynPrice.isNego) DangerRed else PrimaryBlue,
                    maxLines = 1
                )
            }
        }
    }
}
