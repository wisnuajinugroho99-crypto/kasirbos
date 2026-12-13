package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.model.Customer
import com.example.domain.model.LoyaltyCalculator
import com.example.domain.model.LoyaltyConfig
import com.example.domain.model.MemberTier
import com.example.domain.model.PromoVoucher
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.SlateTextSecondary
import com.example.util.Formatters

@Composable
fun PromoVoucherFormDialog(
    initial: PromoVoucher?,
    onDismiss: () -> Unit,
    onSave: (PromoVoucher) -> Unit
) {
    var code by remember(initial) { mutableStateOf(initial?.code ?: "") }
    var name by remember(initial) { mutableStateOf(initial?.name ?: "") }
    var discountType by remember(initial) { mutableStateOf(initial?.discountType ?: PromoVoucher.TYPE_PERCENT) }
    var valueText by remember(initial) { mutableStateOf((initial?.discountValue ?: 10L).toString()) }
    var minPurchaseText by remember(initial) { mutableStateOf((initial?.minPurchase ?: 0L).toString()) }
    var maxDiscountText by remember(initial) { mutableStateOf((initial?.maxDiscount ?: 0L).toString()) }
    var quotaText by remember(initial) { mutableStateOf((initial?.quota ?: 0).toString()) }
    var expiryDate by remember(initial) { mutableStateOf(initial?.expiryDate ?: "") }
    var minTier by remember(initial) { mutableStateOf(initial?.minTier ?: MemberTier.REGULER.name) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Buat Voucher Promo Baru" else "Edit Voucher ${initial.normalizedCode}") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it.uppercase().replace(" ", "") },
                    label = { Text("Kode Kupon * (contoh: HEMAT10)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("voucher_form_code"),
                    shape = RoundedCornerShape(10.dp)
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama Promo") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("voucher_form_name"),
                    shape = RoundedCornerShape(10.dp)
                )
                Text("Tipe Diskon", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = discountType == PromoVoucher.TYPE_PERCENT,
                        onClick = { discountType = PromoVoucher.TYPE_PERCENT },
                        label = { Text("Persentase (%)") }
                    )
                    FilterChip(
                        selected = discountType == PromoVoucher.TYPE_NOMINAL,
                        onClick = { discountType = PromoVoucher.TYPE_NOMINAL },
                        label = { Text("Nominal (Rp)") }
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = valueText,
                        onValueChange = { valueText = it.filter { c -> c.isDigit() } },
                        label = { Text(if (discountType == PromoVoucher.TYPE_PERCENT) "Diskon (%)" else "Nominal (Rp)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("voucher_form_value"),
                        shape = RoundedCornerShape(10.dp)
                    )
                    if (discountType == PromoVoucher.TYPE_PERCENT) {
                        OutlinedTextField(
                            value = maxDiscountText,
                            onValueChange = { maxDiscountText = it.filter { c -> c.isDigit() } },
                            label = { Text("Maks Potongan") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp)
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = minPurchaseText,
                        onValueChange = { minPurchaseText = it.filter { c -> c.isDigit() } },
                        label = { Text("Min. Belanja (Rp)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp)
                    )
                    OutlinedTextField(
                        value = quotaText,
                        onValueChange = { quotaText = it.filter { c -> c.isDigit() } },
                        label = { Text("Kuota (0=Bebas)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp)
                    )
                }
                OutlinedTextField(
                    value = expiryDate,
                    onValueChange = { expiryDate = it.take(10) },
                    label = { Text("Tanggal Berakhir (yyyy-MM-dd, Opsional)") },
                    placeholder = { Text("2026-12-31") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                )
                Text("Minimal Tingkatan Member", style = MaterialTheme.typography.labelLarge)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MemberTier.entries.forEach { t ->
                        FilterChip(
                            selected = minTier.equals(t.name, true),
                            onClick = { minTier = t.name },
                            label = { Text(t.label) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val v = PromoVoucher(
                        id = initial?.id ?: Formatters.generateId("VCH"),
                        code = code.trim().uppercase(),
                        name = name.trim().ifBlank { code.trim().uppercase() },
                        discountType = discountType,
                        discountValue = valueText.toLongOrNull() ?: 0L,
                        minPurchase = minPurchaseText.toLongOrNull() ?: 0L,
                        maxDiscount = if (discountType == PromoVoucher.TYPE_PERCENT) maxDiscountText.toLongOrNull() ?: 0L else 0L,
                        quota = quotaText.toIntOrNull() ?: 0,
                        usedCount = initial?.usedCount ?: 0,
                        expiryDate = expiryDate.trim(),
                        minTier = minTier,
                        active = initial?.active ?: true,
                        updatedAtMs = System.currentTimeMillis()
                    )
                    onSave(v)
                },
                enabled = code.isNotBlank() && (valueText.toLongOrNull() ?: 0L) > 0L,
                modifier = Modifier.testTag("voucher_form_save_button")
            ) {
                Text("Simpan")
            }
        },
        dismissButton = { OutlinedButton(onClick = onDismiss) { Text("Batal") } }
    )
}

@Composable
fun CustomerLoyaltyAdjustDialog(
    customer: Customer,
    config: LoyaltyConfig,
    onDismiss: () -> Unit,
    onSave: (pointsDelta: Int, creditDelta: Long, tierOverride: String?, reason: String) -> Unit
) {
    val autoTier = remember(customer, config) {
        LoyaltyCalculator.resolveMemberTier(customer.totalBelanja, "", config)
    }
    var pointsDeltaText by remember { mutableStateOf("") }
    var creditDeltaText by remember { mutableStateOf("") }
    var selectedOverride by remember { mutableStateOf(customer.tierOverride) }
    var reason by remember { mutableStateOf("Penyesuaian owner") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Atur Loyalty: ${customer.nama}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Saat ini: ${customer.loyaltyPoints} poin • Saldo ${Formatters.rupiah(customer.creditBalance)}",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = PrimaryBlue
                )
                OutlinedTextField(
                    value = pointsDeltaText,
                    onValueChange = { pointsDeltaText = it.filter { c -> c.isDigit() || c == '-' } },
                    label = { Text("Tambah / Kurangi Poin (misal 20 atau -10)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("loyalty_adjust_points_input"),
                    shape = RoundedCornerShape(10.dp)
                )
                OutlinedTextField(
                    value = creditDeltaText,
                    onValueChange = { creditDeltaText = it.filter { c -> c.isDigit() || c == '-' } },
                    label = { Text("Tambah / Kurangi Saldo Kredit (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("loyalty_adjust_credit_input"),
                    shape = RoundedCornerShape(10.dp)
                )
                Text("Tingkatan Member (Otomatis: ${autoTier.label})", style = MaterialTheme.typography.labelLarge, color = SlateTextSecondary)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = selectedOverride.isBlank(),
                        onClick = { selectedOverride = "" },
                        label = { Text("Otomatis") }
                    )
                    MemberTier.entries.forEach { tier ->
                        FilterChip(
                            selected = selectedOverride.equals(tier.name, true),
                            onClick = { selectedOverride = tier.name },
                            label = { Text(tier.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Keterangan Penyesuaian") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        pointsDeltaText.toIntOrNull() ?: 0,
                        creditDeltaText.toLongOrNull() ?: 0L,
                        selectedOverride,
                        reason.ifBlank { "Penyesuaian manual" }
                    )
                },
                modifier = Modifier.testTag("loyalty_adjust_save_button")
            ) { Text("Simpan") }
        },
        dismissButton = { OutlinedButton(onClick = onDismiss) { Text("Batal") } }
    )
}
