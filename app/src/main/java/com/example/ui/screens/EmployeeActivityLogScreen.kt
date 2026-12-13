package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.model.ActivityLog
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PrimaryBlueContainer
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateSurfaceVariant
import com.example.ui.theme.SlateTextMuted
import com.example.ui.theme.SlateTextPrimary
import com.example.ui.theme.SlateTextSecondary
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SuccessGreenContainer
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberContainer
import com.example.ui.viewmodel.KasirViewModel
import com.example.util.Formatters
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EmployeeActivityLogScreen(viewModel: KasirViewModel) {
    val logs by viewModel.activityLogs.collectAsStateWithLifecycle()
    val users by viewModel.users.collectAsStateWithLifecycle()

    var searchQuery by remember { mutableStateOf("") }
    var selectedEmployee by remember { mutableStateOf("Semua") }
    var selectedCategory by remember { mutableStateOf("Semua") }
    var selectedDate by remember { mutableStateOf("Semua") } // "Semua", "Hari Ini", or "yyyy-MM-dd"
    var showDatePicker by remember { mutableStateOf(false) }

    val employeeNames = remember(users, logs) {
        buildList {
            add("Semua")
            val merged = (users.map { it.nama } + logs.map { it.userName })
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .distinct()
            addAll(merged)
        }
    }

    val categories = remember {
        listOf("Semua", "Login", "Transaksi", "Pesanan", "Produk", "Diskon", "Arus Kas", "Gudang", "Pelanggan")
    }

    val todayStr = remember { Formatters.todayDate() }

    val filteredLogs = remember(logs, searchQuery, selectedEmployee, selectedCategory, selectedDate, todayStr) {
        logs.filter { entry ->
            val matchSearch = searchQuery.isBlank() ||
                entry.actionTitle.contains(searchQuery, ignoreCase = true) ||
                entry.description.contains(searchQuery, ignoreCase = true) ||
                entry.userName.contains(searchQuery, ignoreCase = true) ||
                entry.category.contains(searchQuery, ignoreCase = true)

            val matchEmployee = selectedEmployee == "Semua" ||
                entry.userName.equals(selectedEmployee, ignoreCase = true)

            val matchCategory = selectedCategory == "Semua" ||
                entry.category.equals(selectedCategory, ignoreCase = true)

            val matchDate = when (selectedDate) {
                "Semua" -> true
                "Hari Ini" -> entry.tanggal == todayStr
                else -> entry.tanggal == selectedDate
            }

            matchSearch && matchEmployee && matchCategory && matchDate
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Header stats & Date quick selector
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.History, contentDescription = null, tint = PrimaryBlue)
                Column {
                    Text(
                        text = "Log Aktivitas Karyawan",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = SlateTextPrimary
                    )
                    Text(
                        text = "${filteredLogs.size} dari ${logs.size} catatan aktivitas",
                        style = MaterialTheme.typography.labelSmall,
                        color = SlateTextMuted
                    )
                }
            }

            OutlinedButton(
                onClick = { showDatePicker = true },
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, SlateBorder),
                modifier = Modifier.height(40.dp).testTag("log_date_picker_button")
            ) {
                Icon(Icons.Default.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = when (selectedDate) {
                        "Semua" -> "Tanggal"
                        "Hari Ini" -> "Hari Ini"
                        else -> selectedDate
                    },
                    style = MaterialTheme.typography.labelMedium
                )
            }
        }

        // Search Bar
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Cari nama karyawan, aktivitas, atau detail...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = {
                if (searchQuery.isNotBlank()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Default.Clear, contentDescription = "Bersihkan pencarian")
                    }
                }
            },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("log_search_input"),
            shape = RoundedCornerShape(12.dp)
        )

        // Filter Tanggal cepat
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                FilterChip(
                    selected = selectedDate == "Semua",
                    onClick = { selectedDate = "Semua" },
                    label = { Text("Semua Tanggal") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = PrimaryBlueContainer,
                        selectedLabelColor = PrimaryBlue
                    )
                )
            }
            item {
                FilterChip(
                    selected = selectedDate == "Hari Ini",
                    onClick = { selectedDate = "Hari Ini" },
                    label = { Text("Hari Ini") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = PrimaryBlueContainer,
                        selectedLabelColor = PrimaryBlue
                    )
                )
            }
            if (selectedDate != "Semua" && selectedDate != "Hari Ini") {
                item {
                    FilterChip(
                        selected = true,
                        onClick = { selectedDate = "Semua" },
                        label = { Text("Tgl: $selectedDate ×") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PrimaryBlueContainer,
                            selectedLabelColor = PrimaryBlue
                        )
                    )
                }
            }
        }

        // Filter Karyawan
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Filter Petugas / Karyawan", style = MaterialTheme.typography.labelSmall, color = SlateTextSecondary)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(employeeNames) { empName ->
                    FilterChip(
                        selected = selectedEmployee == empName,
                        onClick = { selectedEmployee = empName },
                        leadingIcon = {
                            if (empName != "Semua") {
                                Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.size(15.dp))
                            }
                        },
                        label = { Text(empName, maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = SuccessGreenContainer,
                            selectedLabelColor = SuccessGreen
                        )
                    )
                }
            }
        }

        // Filter Kategori
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Filter Kategori Aktivitas", style = MaterialTheme.typography.labelSmall, color = SlateTextSecondary)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(categories) { category ->
                    FilterChip(
                        selected = selectedCategory == category,
                        onClick = { selectedCategory = category },
                        label = { Text(category) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = WarningAmberContainer,
                            selectedLabelColor = WarningAmber
                        )
                    )
                }
            }
        }

        // Activity List
        if (filteredLogs.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    color = PureWhite,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, SlateBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Default.History,
                            contentDescription = null,
                            tint = SlateTextMuted,
                            modifier = Modifier.size(40.dp)
                        )
                        Text(
                            text = "Belum ada catatan aktivitas yang cocok dengan filter.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SlateTextSecondary
                        )
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filteredLogs, key = { it.id }) { log ->
                    ActivityLogCard(log = log)
                }
            }
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = System.currentTimeMillis())
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            selectedDate = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(millis))
                        }
                        showDatePicker = false
                    }
                ) { Text("Pilih") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Batal") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

@Composable
private fun ActivityLogCard(log: ActivityLog) {
    val isOwnerActor = log.userRole.equals("Owner", ignoreCase = true)
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = PureWhite),
        border = BorderStroke(1.dp, SlateBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = if (isOwnerActor) PrimaryBlueContainer else SuccessGreenContainer,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "${log.userName} (${log.userRole})",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isOwnerActor) PrimaryBlue else SuccessGreen,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Surface(
                        color = SlateSurfaceVariant,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = log.category,
                            style = MaterialTheme.typography.labelSmall,
                            color = SlateTextSecondary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
                Text(
                    text = "${log.tanggal} • ${log.waktu}",
                    style = MaterialTheme.typography.labelSmall,
                    color = SlateTextMuted
                )
            }

            Text(
                text = log.actionTitle,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = SlateTextPrimary
            )
            if (log.description.isNotBlank()) {
                Text(
                    text = log.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateTextSecondary
                )
            }
        }
    }
}
