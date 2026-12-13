package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.model.Customer
import com.example.domain.model.LoyaltyCalculator
import com.example.domain.model.TransactionRecord
import com.example.ui.components.EconomicEmptyRow
import com.example.ui.components.EconomicHeaderCell
import com.example.ui.components.EconomicNumericCell
import com.example.ui.components.EconomicTableCard
import com.example.ui.components.EconomicTableDataRow
import com.example.ui.components.EconomicTableFooterRow
import com.example.ui.components.EconomicTableHeaderRow
import com.example.ui.components.ReceiptPreviewDialog
import com.example.ui.components.ReportExcelActionBar
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DangerRedContainer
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
import com.example.util.ReportExcelCodec
import com.example.util.ReportExcelType

@Composable
fun CustomerManagementScreen(viewModel: KasirViewModel) {
    val customers by viewModel.customers.collectAsStateWithLifecycle()
    val loyaltyConfig by viewModel.loyaltyConfig.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Daftar Pelanggan, 1 = Transaksi Pelanggan
    var searchQuery by remember { mutableStateOf("") }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var editingCustomer by remember { mutableStateOf<Customer?>(null) }
    var showFormDialog by remember { mutableStateOf(false) }
    var deletingSingle by remember { mutableStateOf<Customer?>(null) }
    var showBulkDeleteConfirm by remember { mutableStateOf(false) }

    val filteredCustomers = remember(customers, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) customers
        else customers.filter {
            it.nama.contains(q, ignoreCase = true) ||
                it.noTelepon.contains(q, ignoreCase = true) ||
                it.alamat.contains(q, ignoreCase = true)
        }
    }

    val allFilteredIds = remember(filteredCustomers) { filteredCustomers.map { it.id }.toSet() }
    val isAllSelected = allFilteredIds.isNotEmpty() && allFilteredIds.all { it in selectedIds }

    Scaffold(
        containerColor = SlateBackground,
        floatingActionButton = {
            if (selectedTab == 0) {
                FloatingActionButton(
                    onClick = {
                        editingCustomer = null
                        showFormDialog = true
                    },
                    containerColor = PrimaryBlue,
                    contentColor = PureWhite,
                    modifier = Modifier.testTag("customer_add_fab")
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Tambah Pelanggan")
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = PureWhite,
                contentColor = PrimaryBlue
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Daftar Pelanggan") },
                    modifier = Modifier.testTag("customer_tab_list")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Transaksi Pelanggan") },
                    modifier = Modifier.testTag("customer_tab_transactions")
                )
            }

            if (selectedTab == 1) {
                CustomerTransactionsReportContent(viewModel = viewModel)
            } else {
                Surface(color = PureWhite, shadowElevation = 2.dp) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Cari nama, no. HP, atau alamat pelanggan...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("customer_search_input"),
                        shape = RoundedCornerShape(12.dp)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clickable(enabled = filteredCustomers.isNotEmpty()) {
                                    selectedIds = if (isAllSelected) {
                                        selectedIds - allFilteredIds
                                    } else {
                                        selectedIds + allFilteredIds
                                    }
                                }
                                .testTag("customer_select_all_row")
                        ) {
                            Checkbox(
                                checked = isAllSelected,
                                onCheckedChange = { checked ->
                                    selectedIds = if (checked) {
                                        selectedIds + allFilteredIds
                                    } else {
                                        selectedIds - allFilteredIds
                                    }
                                },
                                enabled = filteredCustomers.isNotEmpty(),
                                modifier = Modifier.testTag("customer_select_all_checkbox")
                            )
                            Text(
                                text = "Pilih Semua (${filteredCustomers.size})",
                                style = MaterialTheme.typography.titleSmall,
                                color = SlateTextPrimary
                            )
                        }

                        if (selectedIds.isNotEmpty()) {
                            Button(
                                onClick = { showBulkDeleteConfirm = true },
                                colors = ButtonDefaults.buttonColors(containerColor = DangerRed),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("customer_bulk_delete_button")
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Hapus (${selectedIds.size})")
                            }
                        } else {
                            Text(
                                text = "${customers.size} Pelanggan",
                                style = MaterialTheme.typography.labelMedium,
                                color = PrimaryBlue,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (filteredCustomers.isEmpty()) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = PureWhite),
                            border = BorderStroke(1.dp, SlateBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    Icons.Default.People,
                                    contentDescription = null,
                                    tint = SlateTextMuted,
                                    modifier = Modifier.size(40.dp)
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = if (searchQuery.isBlank()) {
                                        "Belum ada pelanggan terdaftar. Tekan + untuk menambah atau simpan otomatis saat checkout."
                                    } else {
                                        "Tidak ada pelanggan yang cocok dengan '$searchQuery'."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = SlateTextMuted
                                )
                            }
                        }
                    }
                } else {
                    items(filteredCustomers, key = { it.id }) { customer ->
                        val isSelected = customer.id in selectedIds
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = PureWhite),
                            border = BorderStroke(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) PrimaryBlue else SlateBorder
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedIds = if (isSelected) selectedIds - customer.id else selectedIds + customer.id
                                }
                                .testTag("customer_card_${customer.id}")
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = isSelected,
                                        onCheckedChange = { checked ->
                                            selectedIds = if (checked) selectedIds + customer.id else selectedIds - customer.id
                                        },
                                        modifier = Modifier.testTag("customer_checkbox_${customer.id}")
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = customer.nama,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = SlateTextPrimary
                                        )
                                        if (customer.noTelepon.isNotBlank()) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    Icons.Default.Phone,
                                                    contentDescription = null,
                                                    tint = SlateTextSecondary,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Spacer(Modifier.width(4.dp))
                                                Text(
                                                    text = customer.noTelepon,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = SlateTextSecondary
                                                )
                                            }
                                        }
                                        if (customer.alamat.isNotBlank()) {
                                            Text(
                                                text = customer.alamat,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = SlateTextMuted
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = {
                                            editingCustomer = customer
                                            showFormDialog = true
                                        },
                                        modifier = Modifier.testTag("customer_edit_${customer.id}")
                                    ) {
                                        Icon(Icons.Default.Edit, contentDescription = "Edit Pelanggan", tint = PrimaryBlue)
                                    }
                                    IconButton(
                                        onClick = { deletingSingle = customer },
                                        modifier = Modifier.testTag("customer_delete_${customer.id}")
                                    ) {
                                        Icon(Icons.Default.DeleteOutline, contentDescription = "Hapus Pelanggan", tint = DangerRed)
                                    }
                                }

                                HorizontalDivider(color = SlateBorder)

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${customer.totalTransaksi} Transaksi • Belanja ${Formatters.rupiah(customer.totalBelanja)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = SuccessGreen
                                    )
                                    if (customer.totalHutang > 0L) {
                                        Surface(
                                            color = DangerRedContainer,
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
                                            Text(
                                                text = "Hutang ${Formatters.rupiah(customer.totalHutang)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = DangerRed,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                val tier = LoyaltyCalculator.resolveMemberTier(customer.totalBelanja, customer.tierOverride, loyaltyConfig)
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Surface(color = PrimaryBlueContainer, shape = RoundedCornerShape(6.dp)) {
                                        Text(
                                            text = "Tier ${tier.label}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = PrimaryBlue,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                        )
                                    }
                                    Surface(color = WarningAmberContainer, shape = RoundedCornerShape(6.dp)) {
                                        Text(
                                            text = "${customer.loyaltyPoints} Poin",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = WarningAmber,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                        )
                                    }
                                    if (customer.creditBalance > 0L) {
                                        Surface(color = SuccessGreenContainer, shape = RoundedCornerShape(6.dp)) {
                                            Text(
                                                text = "Saldo Kredit ${Formatters.rupiah(customer.creditBalance)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = SuccessGreen,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                }
                                if (customer.catatan.isNotBlank()) {
                                    Text(
                                        text = "Catatan: ${customer.catatan}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SlateTextMuted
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

    if (showFormDialog) {
        CustomerFormDialog(
            initial = editingCustomer,
            onDismiss = { showFormDialog = false },
            onSave = { nama, phone, alamat, catatan, hutang ->
                viewModel.saveCustomer(
                    existingId = editingCustomer?.id,
                    nama = nama,
                    noTelepon = phone,
                    alamat = alamat,
                    catatan = catatan,
                    totalHutang = hutang
                ) {
                    showFormDialog = false
                }
            }
        )
    }

    if (deletingSingle != null) {
        val target = deletingSingle!!
        AlertDialog(
            onDismissRequest = { deletingSingle = null },
            title = { Text("Hapus Pelanggan?") },
            text = { Text("Pelanggan '${target.nama}' akan dihapus dari perangkat dan server cloud.") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteCustomer(target)
                        selectedIds = selectedIds - target.id
                        deletingSingle = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DangerRed)
                ) { Text("Hapus") }
            },
            dismissButton = {
                TextButton(onClick = { deletingSingle = null }) { Text("Batal") }
            }
        )
    }

    if (showBulkDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showBulkDeleteConfirm = false },
            title = { Text("Hapus ${selectedIds.size} Pelanggan?") },
            text = { Text("Data ${selectedIds.size} pelanggan yang dipilih akan dihapus permanen dan disinkronkan ke server cloud.") },
            confirmButton = {
                Button(
                    onClick = {
                        val idsToDelete = selectedIds
                        showBulkDeleteConfirm = false
                        viewModel.deleteCustomersBatch(idsToDelete) {
                            selectedIds = emptySet()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DangerRed),
                    modifier = Modifier.testTag("customer_confirm_bulk_delete")
                ) { Text("Hapus Semua Terpilih") }
            },
            dismissButton = {
                TextButton(onClick = { showBulkDeleteConfirm = false }) { Text("Batal") }
            }
        )
    }
}

@Composable
private fun CustomerFormDialog(
    initial: Customer?,
    onDismiss: () -> Unit,
    onSave: (nama: String, phone: String, alamat: String, catatan: String, hutang: Long) -> Unit
) {
    var nama by remember(initial) { mutableStateOf(initial?.nama ?: "") }
    var phone by remember(initial) { mutableStateOf(initial?.noTelepon ?: "") }
    var alamat by remember(initial) { mutableStateOf(initial?.alamat ?: "") }
    var catatan by remember(initial) { mutableStateOf(initial?.catatan ?: "") }
    var hutangText by remember(initial) { mutableStateOf((initial?.totalHutang ?: 0L).toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Tambah Pelanggan" else "Edit Pelanggan") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = nama,
                    onValueChange = { nama = it },
                    label = { Text("Nama Pelanggan *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("customer_form_name"),
                    shape = RoundedCornerShape(12.dp)
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it.filter { ch -> ch.isDigit() || ch == '+' } },
                    label = { Text("No. HP / WhatsApp") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("customer_form_phone"),
                    shape = RoundedCornerShape(12.dp)
                )
                OutlinedTextField(
                    value = alamat,
                    onValueChange = { alamat = it },
                    label = { Text("Alamat") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth().testTag("customer_form_address"),
                    shape = RoundedCornerShape(12.dp)
                )
                OutlinedTextField(
                    value = catatan,
                    onValueChange = { catatan = it },
                    label = { Text("Catatan") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
                OutlinedTextField(
                    value = hutangText,
                    onValueChange = { hutangText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Saldo Hutang (Rp)") },
                    prefix = { Text("Rp ") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(nama, phone, alamat, catatan, hutangText.toLongOrNull() ?: 0L)
                },
                modifier = Modifier.testTag("customer_form_save")
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

private data class CustomerTransactionGroup(
    val key: String,
    val name: String,
    val phone: String,
    val transactions: List<TransactionRecord>,
    val totalBelanja: Long,
    val totalHutang: Long
)

@Composable
fun CustomerTransactionsReportContent(viewModel: KasirViewModel) {
    val transactions by viewModel.transactions.collectAsStateWithLifecycle()
    val customers by viewModel.customers.collectAsStateWithLifecycle()
    val storeSettings by viewModel.storeSettings.collectAsStateWithLifecycle()

    var searchQuery by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf("Semua") } // Semua, Lunas, Belum Lunas
    var expandedGroupKey by remember { mutableStateOf<String?>(null) }
    var selectedReceipt by remember { mutableStateOf<TransactionRecord?>(null) }

    val customerById = remember(customers) { customers.associateBy { it.id } }

    val grouped = remember(transactions, customerById, searchQuery, statusFilter) {
        val activeTrx = transactions.filter { !it.status.equals("Digabung", true) }
        val filteredStatus = activeTrx.filter { trx ->
            val isLunas = trx.status.equals("Selesai", true) || trx.status.equals("Lunas", true)
            when (statusFilter) {
                "Lunas" -> isLunas
                "Belum Lunas" -> !isLunas
                else -> true
            }
        }
        val byKey = linkedMapOf<String, MutableList<TransactionRecord>>()
        filteredStatus.forEach { trx ->
            val custObj = trx.customerId?.let { customerById[it] }
            val parsedName = custObj?.nama?.takeIf { it.isNotBlank() }
                ?: trx.parseCustomerName().trim().ifBlank { "Pelanggan Umum" }
            val parsedPhone = custObj?.noTelepon?.takeIf { it.isNotBlank() }
                ?: trx.parseCustomerPhone().trim()
            val key = custObj?.id ?: "${parsedName.lowercase()}|${parsedPhone}"
            byKey.getOrPut(key) { mutableListOf() }.add(trx)
        }
        byKey.entries.map { (k, list) ->
            val first = list.first()
            val custObj = first.customerId?.let { customerById[it] }
            val name = custObj?.nama?.takeIf { it.isNotBlank() }
                ?: first.parseCustomerName().trim().ifBlank { "Pelanggan Umum" }
            val phone = custObj?.noTelepon?.takeIf { it.isNotBlank() }
                ?: first.parseCustomerPhone().trim()
            val totalBelanja = list.sumOf { it.totalHarga }
            val totalHutang = list.filter {
                !(it.status.equals("Selesai", true) || it.status.equals("Lunas", true))
            }.sumOf { (it.totalHarga - it.bayar).coerceAtLeast(0L) }
            CustomerTransactionGroup(
                key = k,
                name = name,
                phone = phone,
                transactions = list.sortedByDescending { "${it.tanggal} ${it.waktu}" },
                totalBelanja = totalBelanja,
                totalHutang = totalHutang
            )
        }.filter { grp ->
            val q = searchQuery.trim()
            q.isBlank() || grp.name.contains(q, true) || grp.phone.contains(q, true) ||
                grp.transactions.any { it.idTransaksi.contains(q, true) }
        }.sortedByDescending { it.totalBelanja }
    }

    val totalOmzetPelanggan = remember(grouped) { grouped.sumOf { it.totalBelanja } }
    val totalPiutangPelanggan = remember(grouped) { grouped.sumOf { it.totalHutang } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SlateBackground)
    ) {
        Surface(color = PureWhite, shadowElevation = 2.dp) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Cari nama pelanggan, no. HP, atau ID transaksi...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("customer_trx_search_input"),
                    shape = RoundedCornerShape(12.dp)
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("Semua", "Lunas", "Belum Lunas").forEach { st ->
                        FilterChip(
                            selected = statusFilter == st,
                            onClick = { statusFilter = st },
                            label = { Text(st) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PrimaryBlueContainer,
                                selectedLabelColor = PrimaryBlue
                            )
                        )
                    }
                }
                Surface(
                    color = PrimaryBlueContainer.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Pelanggan Aktif", style = MaterialTheme.typography.labelSmall, color = SlateTextSecondary)
                            Text("${grouped.size} Profil", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = PrimaryBlue)
                        }
                        Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Total Belanja", style = MaterialTheme.typography.labelSmall, color = SlateTextSecondary)
                            Text(Formatters.rupiah(totalOmzetPelanggan), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = SuccessGreen)
                        }
                        Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                            Text("Piutang", style = MaterialTheme.typography.labelSmall, color = SlateTextSecondary)
                            Text(Formatters.rupiah(totalPiutangPelanggan), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = DangerRed)
                        }
                    }
                }
                ReportExcelActionBar(
                    reportType = ReportExcelType.TRANSAKSI_PENJUALAN,
                    viewModel = viewModel,
                    onBuildExportRows = {
                        ReportExcelCodec.buildTransactionsExportRows(
                            grouped.flatMap { it.transactions }
                        )
                    }
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                val totalTrxAll = remember(grouped) { grouped.sumOf { it.transactions.size } }
                EconomicTableCard(
                    title = "Tabel Transaksi Pelanggan (${grouped.size} Profil)",
                    subtitle = "Ketuk baris pelanggan untuk rincian transaksi (Rp)",
                    scrollableHorizontally = true,
                    minScrollTableWidth = 600.dp
                ) {
                    EconomicTableHeaderRow {
                        EconomicHeaderCell("Pelanggan", Modifier.weight(0.32f))
                        EconomicHeaderCell("Trx", Modifier.weight(0.10f), TextAlign.End)
                        EconomicHeaderCell("Rata-rata (Rp)", Modifier.weight(0.19f), TextAlign.End)
                        EconomicHeaderCell("Total Belanja (Rp)", Modifier.weight(0.21f), TextAlign.End)
                        EconomicHeaderCell("Piutang (Rp)", Modifier.weight(0.18f), TextAlign.End)
                    }
                    if (grouped.isEmpty()) {
                        EconomicEmptyRow("Belum ada riwayat transaksi pelanggan yang sesuai filter.")
                    } else {
                        grouped.forEachIndexed { idx, grp ->
                            val isExpanded = expandedGroupKey == grp.key
                            val avgSpend = if (grp.transactions.isNotEmpty()) grp.totalBelanja / grp.transactions.size else 0L
                            EconomicTableDataRow(
                                index = idx,
                                onClick = { expandedGroupKey = if (isExpanded) null else grp.key }
                            ) {
                                Column(modifier = Modifier.weight(0.32f)) {
                                    Text(grp.name, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = SlateTextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    if (grp.phone.isNotBlank()) {
                                        Text(grp.phone, style = MaterialTheme.typography.labelSmall, color = SlateTextSecondary)
                                    }
                                }
                                EconomicNumericCell("${grp.transactions.size}", Modifier.weight(0.10f))
                                EconomicNumericCell(Formatters.number(avgSpend), Modifier.weight(0.19f), SlateTextSecondary)
                                EconomicNumericCell(Formatters.number(grp.totalBelanja), Modifier.weight(0.21f), SuccessGreen, FontWeight.Bold)
                                EconomicNumericCell(
                                    text = Formatters.number(grp.totalHutang),
                                    color = if (grp.totalHutang > 0L) DangerRed else SlateTextMuted,
                                    fontWeight = if (grp.totalHutang > 0L) FontWeight.Bold else FontWeight.Normal,
                                    modifier = Modifier.weight(0.18f)
                                )
                            }
                            AnimatedVisibility(visible = isExpanded) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(PrimaryBlueContainer.copy(alpha = 0.2f))
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    grp.transactions.forEach { trx ->
                                        val isDone = trx.status.equals("Selesai", true) || trx.status.equals("Lunas", true)
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { selectedReceipt = trx }
                                                .padding(vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(Icons.Default.ReceiptLong, contentDescription = null, tint = PrimaryBlue, modifier = Modifier.size(14.dp))
                                            Text(
                                                text = "#${trx.idTransaksi.takeLast(6)} • ${trx.tanggal} • ${trx.metodeBayar}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = SlateTextPrimary,
                                                modifier = Modifier.weight(1f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            EconomicNumericCell(
                                                text = "${Formatters.number(trx.totalHarga)} (${if (isDone) "Lunas" else trx.status})",
                                                color = if (isDone) SuccessGreen else DangerRed,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                        HorizontalDivider(thickness = 0.5.dp, color = SlateBorder)
                                    }
                                }
                            }
                        }
                        EconomicTableFooterRow {
                            Text("TOTAL", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = PrimaryBlue, modifier = Modifier.weight(0.32f))
                            EconomicNumericCell("$totalTrxAll", Modifier.weight(0.10f), PrimaryBlue, FontWeight.Bold)
                            EconomicNumericCell("-", Modifier.weight(0.19f), SlateTextMuted)
                            EconomicNumericCell(Formatters.number(totalOmzetPelanggan), Modifier.weight(0.21f), SuccessGreen, FontWeight.Bold)
                            EconomicNumericCell(Formatters.number(totalPiutangPelanggan), Modifier.weight(0.18f), if (totalPiutangPelanggan > 0L) DangerRed else SlateTextMuted, FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    if (selectedReceipt != null) {
        ReceiptPreviewDialog(
            transaction = selectedReceipt!!,
            settings = storeSettings,
            onDismiss = { selectedReceipt = null },
            onPrintClick = { viewModel.printTransactionReceipt(selectedReceipt!!) }
        )
    }
}
