package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.AssignmentReturn
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DashboardCustomize
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Loyalty
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.RoomService
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.model.DashboardQuickMenu
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PrimaryBlueContainer
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SlateBackground
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateTextPrimary
import com.example.ui.theme.SlateTextSecondary
import com.example.ui.viewmodel.KasirViewModel

@Composable
fun AturAksesCepatScreen(viewModel: KasirViewModel) {
    val savedMenuIds by viewModel.quickAccessMenuIds.collectAsStateWithLifecycle()
    var selectedIds by remember { mutableStateOf(DashboardQuickMenu.normalizeIds(savedMenuIds)) }

    LaunchedEffect(savedMenuIds) {
        selectedIds = DashboardQuickMenu.normalizeIds(savedMenuIds)
    }

    fun toggleMenu(menu: DashboardQuickMenu) {
        val current = selectedIds.toMutableList()
        if (menu.id in current) {
            if (current.size <= 1) {
                viewModel.emitMessage("Minimal 1 menu akses cepat harus dipilih.")
                return
            }
            current.remove(menu.id)
            selectedIds = current
        } else {
            if (current.size >= DashboardQuickMenu.MAX_QUICK_ACCESS_MENUS) {
                viewModel.emitMessage("Maksimal ${DashboardQuickMenu.MAX_QUICK_ACCESS_MENUS} menu akses cepat di Dashboard.")
                return
            }
            current.add(menu.id)
            selectedIds = current
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SlateBackground)
    ) {
        Surface(
            color = PureWhite,
            shadowElevation = 2.dp,
            border = BorderStroke(1.dp, SlateBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.DashboardCustomize,
                            contentDescription = "Atur Akses Cepat",
                            tint = PrimaryBlue,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Menu Akses Cepat Dashboard",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = SlateTextPrimary
                        )
                    }
                    Surface(
                        color = PrimaryBlueContainer,
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Text(
                            text = "${selectedIds.size} / ${DashboardQuickMenu.MAX_QUICK_ACCESS_MENUS} Menu",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = PrimaryBlue,
                            modifier = Modifier
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                                .testTag("quick_access_counter")
                        )
                    }
                }
                Text(
                    text = "Pilih hingga ${DashboardQuickMenu.MAX_QUICK_ACCESS_MENUS} menu favorit untuk ditampilkan di Dashboard agar ringkas dan grafik penjualan tetap terlihat.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateTextSecondary
                )
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(DashboardQuickMenu.entries, key = { it.id }) { menu ->
                val isSelected = menu.id in selectedIds
                val orderNumber = selectedIds.indexOf(menu.id).takeIf { it >= 0 }?.plus(1)
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isSelected) PrimaryBlueContainer.copy(alpha = 0.35f) else PureWhite
                    ),
                    border = BorderStroke(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) PrimaryBlue else SlateBorder
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { toggleMenu(menu) }
                        .testTag("quick_menu_option_${menu.id.lowercase()}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = if (isSelected) PrimaryBlue else SlateBackground,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = iconForQuickMenu(menu),
                                    contentDescription = menu.label,
                                    tint = if (isSelected) PureWhite else SlateTextSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = menu.label,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = SlateTextPrimary
                            )
                            Text(
                                text = if (orderNumber != null) "Tampil di slot #$orderNumber" else "Tidak ditampilkan di Dashboard",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isSelected) PrimaryBlue else SlateTextSecondary
                            )
                        }
                        Checkbox(
                            checked = isSelected,
                            onCheckedChange = { toggleMenu(menu) },
                            colors = CheckboxDefaults.colors(checkedColor = PrimaryBlue),
                            modifier = Modifier.testTag("quick_menu_checkbox_${menu.id.lowercase()}")
                        )
                    }
                }
            }
        }

        Surface(
            color = PureWhite,
            shadowElevation = 6.dp,
            border = BorderStroke(1.dp, SlateBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .navigationBarsPadding(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { selectedIds = DashboardQuickMenu.DEFAULT_IDS },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(0.4f)
                        .height(48.dp)
                        .testTag("quick_access_reset_button")
                ) {
                    Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Default")
                }
                Button(
                    onClick = { viewModel.saveQuickAccessMenus(selectedIds) },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                    modifier = Modifier
                        .weight(0.6f)
                        .height(48.dp)
                        .testTag("quick_access_save_button")
                ) {
                    Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Simpan (${selectedIds.size}/4)", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

internal fun iconForQuickMenu(menu: DashboardQuickMenu): ImageVector = when (menu) {
    DashboardQuickMenu.POS -> Icons.Default.PointOfSale
    DashboardQuickMenu.PRODUK -> Icons.Default.Inventory2
    DashboardQuickMenu.PESANAN -> Icons.Default.ReceiptLong
    DashboardQuickMenu.RIWAYAT -> Icons.Default.History
    DashboardQuickMenu.DISKON -> Icons.Default.LocalOffer
    DashboardQuickMenu.GUDANG -> Icons.Default.LocalShipping
    DashboardQuickMenu.PELANGGAN -> Icons.Default.People
    DashboardQuickMenu.MANAJEMEN_KASIR -> Icons.Default.Group
    DashboardQuickMenu.LOG_AKTIVITAS -> Icons.Default.Assignment
    DashboardQuickMenu.LAPORAN_KEUANGAN -> Icons.Default.Assessment
    DashboardQuickMenu.GENERATE_BARCODE -> Icons.Default.QrCode2
    DashboardQuickMenu.LAYANAN -> Icons.Default.RoomService
    DashboardQuickMenu.AI_PRODUK -> Icons.Default.AutoAwesome
    DashboardQuickMenu.RETUR_PENJUALAN -> Icons.Default.AssignmentReturn
    DashboardQuickMenu.LOYALTY_VOUCHER -> Icons.Default.Loyalty
    DashboardQuickMenu.PUSAT_COIN -> Icons.Default.MonetizationOn
}
