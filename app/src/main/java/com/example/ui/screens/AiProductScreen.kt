package com.example.ui.screens

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddBusiness
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.domain.model.Product
import com.example.ui.components.ImageCropDialog
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DangerRedContainer
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PrimaryBlueContainer
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SlateBackground
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateSurfaceVariant
import com.example.ui.theme.SlateTextMuted
import com.example.ui.theme.SlateTextPrimary
import com.example.ui.theme.SlateTextSecondary
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberContainer
import com.example.ui.viewmodel.AiProductDraftItemUi
import com.example.ui.viewmodel.AiProductUiState
import com.example.ui.viewmodel.KasirViewModel
import com.example.util.Formatters

private val QUICK_PROMPT_IDEAS = listOf(
    "Buat 4 menu es kopi kekinian cup 250ml",
    "Buat 3 menu nasi goreng & mie ayam warung",
    "Buat 4 snack keripik kemasan untuk toko",
    "Es Kopi Susu Gula Aren Cup 250ml",
    "Paket 3 minuman teh & matcha segar"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiProductScreen(
    viewModel: KasirViewModel,
    onProductAdded: () -> Unit = {}
) {
    val context = LocalContext.current
    val aiState by viewModel.aiProductState.collectAsStateWithLifecycle()
    val existingProducts by viewModel.products.collectAsStateWithLifecycle()
    val existingCategories = remember(existingProducts) {
        existingProducts.map { it.kategori.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .sorted()
    }

    var promptText by remember { mutableStateOf("") }
    var selectedCount by remember { mutableIntStateOf(0) } // 0 = Otomatis (1..5 produk)
    var referenceUri by remember { mutableStateOf<Uri?>(null) }
    var pendingRefCropUri by remember { mutableStateOf<Uri?>(null) }
    var croppingItemTarget by remember { mutableStateOf<AiProductDraftItemUi?>(null) }

    val refImagePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pendingRefCropUri = uri
        }
    }

    val isGenerating = aiState is AiProductUiState.GeneratingMetadata ||
        aiState is AiProductUiState.GeneratingImages

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SlateBackground)
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header & Prompt Builder Card
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = PureWhite),
            border = BorderStroke(1.dp, SlateBorder),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        color = PrimaryBlueContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = "AI Produk", tint = PrimaryBlue)
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Generator Banyak Produk AI",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = SlateTextPrimary
                        )
                        Text(
                            text = "Buat 1 hingga beberapa produk sekaligus lengkap dengan harga modal, harga jual, barcode, dan foto studio AI.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SlateTextSecondary
                        )
                    }
                }

                OutlinedTextField(
                    value = promptText,
                    onValueChange = { promptText = it },
                    label = { Text("Deskripsikan 1 atau Beberapa Produk") },
                    placeholder = { Text("Contoh: Buat 3 varian es kopi susu kekinian ukuran cup 250ml") },
                    minLines = 2,
                    maxLines = 4,
                    enabled = !isGenerating,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_product_prompt_input"),
                    shape = RoundedCornerShape(12.dp)
                )

                Text(
                    text = "Jumlah Produk yang Dibuat:",
                    style = MaterialTheme.typography.labelMedium,
                    color = SlateTextSecondary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        0 to "Otomatis",
                        1 to "1 Produk",
                        2 to "2 Produk",
                        3 to "3 Produk",
                        4 to "4 Produk",
                        5 to "5 Produk"
                    ).forEach { (countVal, label) ->
                        FilterChip(
                            selected = selectedCount == countVal,
                            onClick = { if (!isGenerating) selectedCount = countVal },
                            label = { Text(label) },
                            modifier = Modifier.testTag("ai_count_$countVal"),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PrimaryBlue,
                                selectedLabelColor = PureWhite
                            )
                        )
                    }
                }

                Text(
                    text = "Ide Cepat:",
                    style = MaterialTheme.typography.labelMedium,
                    color = SlateTextSecondary
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QUICK_PROMPT_IDEAS.forEach { idea ->
                        SuggestionChip(
                            onClick = { if (!isGenerating) promptText = idea },
                            label = { Text(idea, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                // Optional Reference Photo
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = {
                            refImagePicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        enabled = !isGenerating,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("ai_pick_reference_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (referenceUri == null) "Foto Referensi (Opsional)" else "Ganti Referensi",
                            maxLines = 1
                        )
                    }

                    if (referenceUri != null) {
                        Box {
                            AsyncImage(
                                model = referenceUri,
                                contentDescription = "Foto Referensi Produk",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                            )
                            IconButton(
                                onClick = { referenceUri = null },
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(20.dp)
                            ) {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = "Hapus foto referensi",
                                    tint = PureWhite,
                                    modifier = Modifier
                                        .background(DangerRed, RoundedCornerShape(10.dp))
                                        .size(16.dp)
                                )
                            }
                        }
                    }
                }

                Button(
                    onClick = { viewModel.generateAiProducts(promptText, selectedCount, referenceUri) },
                    enabled = !isGenerating,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("ai_generate_product_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)
                ) {
                    if (isGenerating) {
                        CircularProgressIndicator(
                            color = PureWhite,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text("AI Sedang Memproses...", fontWeight = FontWeight.SemiBold)
                    } else {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Buat Produk & Foto AI", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        // State Rendering
        when (val state = aiState) {
            is AiProductUiState.Idle -> {
                Surface(
                    color = PureWhite,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, SlateBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Default.Image,
                            contentDescription = null,
                            tint = SlateTextMuted,
                            modifier = Modifier.size(42.dp)
                        )
                        Text(
                            text = "Siap Membuat Produk Otomatis",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = SlateTextPrimary
                        )
                        Text(
                            text = "Ketik deskripsi menu/produk (bisa minta sekaligus 2–5 produk beserta foto), lalu tekan \"Buat Produk & Foto AI\".",
                            style = MaterialTheme.typography.bodySmall,
                            color = SlateTextSecondary
                        )
                    }
                }
            }

            is AiProductUiState.GeneratingMetadata -> {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                    border = BorderStroke(1.dp, PrimaryBlue.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_loading_metadata")
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(color = PrimaryBlue)
                        Text(
                            text = "Menyusun Daftar Produk & Harga...",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = PrimaryBlue
                        )
                        Text(
                            text = "AI sedang membuat nama komersial, kategori, harga beli/jual, stok, dan deskripsi foto tiap produk.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SlateTextSecondary
                        )
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(4.dp))
                        )
                    }
                }
            }

            is AiProductUiState.Error -> {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = DangerRedContainer),
                    border = BorderStroke(1.dp, DangerRed.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_error_card")
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = DangerRed)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Gagal Membuat Produk AI",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = DangerRed
                            )
                        }
                        Text(
                            text = state.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = SlateTextPrimary
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { viewModel.generateAiProducts(promptText, selectedCount, referenceUri) },
                                border = BorderStroke(1.dp, DangerRed),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = DangerRed),
                                modifier = Modifier.testTag("ai_retry_button")
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Coba Lagi")
                            }
                            TextButton(onClick = { viewModel.resetAiProductState() }) {
                                Text("Reset", color = SlateTextSecondary)
                            }
                        }
                    }
                }
            }

            is AiProductUiState.GeneratingImages, is AiProductUiState.Ready -> {
                val items = when (state) {
                    is AiProductUiState.GeneratingImages -> state.items
                    is AiProductUiState.Ready -> state.items
                    else -> emptyList()
                }
                val isRenderingImages = state is AiProductUiState.GeneratingImages
                val currentIdx = if (state is AiProductUiState.GeneratingImages) state.currentIndex else items.size
                val selectedItemsCount = items.count { it.isSelected && it.draft.namaProduk.isNotBlank() }

                if (isRenderingImages) {
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = PrimaryBlueContainer),
                        modifier = Modifier.fillMaxWidth().testTag("ai_loading_image")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(color = PrimaryBlue, strokeWidth = 2.5.dp, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = "Membuat Foto Studio AI (${currentIdx.coerceAtMost(items.size)} / ${items.size} selesai)...",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = PrimaryBlue
                                )
                            }
                            LinearProgressIndicator(
                                progress = {
                                    if (items.isEmpty()) 0f else (currentIdx.toFloat() / items.size.toFloat()).coerceIn(0f, 1f)
                                },
                                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp))
                            )
                        }
                    }
                }

                val aiImageCooldownSec by viewModel.aiImageCooldownSec.collectAsStateWithLifecycle()
                items.forEachIndexed { index, item ->
                    AiDraftItemCard(
                        index = index,
                        item = item,
                        cooldownSec = aiImageCooldownSec,
                        existingCategories = existingCategories,
                        onUpdate = { transform -> viewModel.updateAiProductItem(item.id, transform) },
                        onRegeneratePhoto = { customPrompt ->
                            viewModel.regenerateAiProductItemImage(
                                itemId = item.id,
                                customImagePrompt = customPrompt,
                                referenceUri = if (index == 0) referenceUri else null
                            )
                        },
                        onCropPhoto = { croppingItemTarget = item }
                    )
                }

                Button(
                    onClick = {
                        viewModel.saveSelectedAiProductsToCatalog {
                            viewModel.resetAiProductState()
                            onProductAdded()
                        }
                    },
                    enabled = !isRenderingImages && selectedItemsCount > 0,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("ai_add_to_catalog_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen),
                    contentPadding = PaddingValues(horizontal = 16.dp)
                ) {
                    Icon(Icons.Default.AddBusiness, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Simpan $selectedItemsCount Produk Terpilih ke Katalog",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }

    if (pendingRefCropUri != null) {
        ImageCropDialog(
            imageUri = pendingRefCropUri!!,
            title = "Sesuaikan Foto Referensi",
            onDismiss = { pendingRefCropUri = null },
            onCropped = { cropped ->
                pendingRefCropUri = null
                referenceUri = cropped
            }
        )
    }

    if (croppingItemTarget != null && croppingItemTarget!!.localImageUri.isNotBlank()) {
        val target = croppingItemTarget!!
        ImageCropDialog(
            imageUri = Uri.parse(target.localImageUri),
            title = "Sesuaikan Area Foto Produk",
            onDismiss = { croppingItemTarget = null },
            onCropped = { cropped ->
                val bmp = runCatching {
                    context.contentResolver.openInputStream(cropped)?.use { BitmapFactory.decodeStream(it) }
                }.getOrNull()
                viewModel.updateAiProductItem(target.id) { cur ->
                    cur.copy(
                        localImageUri = cropped.toString(),
                        bitmap = bmp ?: cur.bitmap
                    )
                }
                croppingItemTarget = null
            }
        )
    }
}

@Composable
private fun AiDraftItemCard(
    index: Int,
    item: AiProductDraftItemUi,
    cooldownSec: Int,
    existingCategories: List<String>,
    onUpdate: ((AiProductDraftItemUi) -> AiProductDraftItemUi) -> Unit,
    onRegeneratePhoto: (String) -> Unit,
    onCropPhoto: () -> Unit
) {
    var namaProduk by remember(item.id) { mutableStateOf(item.draft.namaProduk) }
    var kategori by remember(item.id) { mutableStateOf(item.draft.kategori) }
    var hargaBeliText by remember(item.id) { mutableStateOf(item.draft.hargaBeli.toString()) }
    var hargaJualText by remember(item.id) { mutableStateOf(item.draft.hargaJual.toString()) }
    var isUnlimitedStock by remember(item.id) { mutableStateOf(item.draft.stok < 0) }
    var stokText by remember(item.id) {
        mutableStateOf(if (item.draft.stok < 0) "" else item.draft.stok.toString())
    }
    var satuan by remember(item.id) { mutableStateOf(item.draft.satuan) }
    var kodeBarcode by remember(item.id) { mutableStateOf(item.draft.kodeBarcode) }
    var imagePromptText by remember(item.id) { mutableStateOf(item.draft.imagePrompt) }

    LaunchedEffect(item.id) {
        namaProduk = item.draft.namaProduk
        kategori = item.draft.kategori
        hargaBeliText = item.draft.hargaBeli.toString()
        hargaJualText = item.draft.hargaJual.toString()
        isUnlimitedStock = item.draft.stok < 0
        stokText = if (item.draft.stok < 0) "" else item.draft.stok.toString()
        satuan = item.draft.satuan
        kodeBarcode = item.draft.kodeBarcode
        imagePromptText = item.draft.imagePrompt
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = PureWhite),
        border = BorderStroke(
            width = if (item.isSelected) 1.5.dp else 1.dp,
            color = if (item.isSelected) PrimaryBlue.copy(alpha = 0.6f) else SlateBorder
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ai_ready_card_$index")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = item.isSelected,
                        onCheckedChange = { checked ->
                            onUpdate { cur -> cur.copy(isSelected = checked) }
                        },
                        modifier = Modifier.testTag("ai_item_checkbox_$index")
                    )
                    Text(
                        text = "Produk AI #${index + 1}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = SlateTextPrimary
                    )
                }
                Text(
                    text = if (item.isSelected) "Akan Disimpan" else "Dilewati",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (item.isSelected) SuccessGreen else SlateTextMuted
                )
            }

            if (item.draft.deskripsiSingkat.isNotBlank()) {
                Surface(
                    color = PrimaryBlueContainer.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = item.draft.deskripsiSingkat,
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateTextPrimary,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            if (item.isGeneratingImage) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(170.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(SlateSurfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = PrimaryBlue, strokeWidth = 3.dp, modifier = Modifier.size(28.dp))
                        Spacer(Modifier.height(8.dp))
                        Text("Merender foto studio AI...", style = MaterialTheme.typography.labelMedium, color = SlateTextSecondary)
                    }
                }
            } else if (item.bitmap != null) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Image(
                        bitmap = item.bitmap.asImageBitmap(),
                        contentDescription = "Foto produk hasil AI: $namaProduk",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1.25f)
                            .clip(RoundedCornerShape(14.dp))
                            .testTag("ai_generated_image_preview_$index")
                    )
                }
            } else if (item.imageError != null) {
                Surface(
                    color = WarningAmberContainer,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth().testTag("ai_image_error_banner_$index")
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = WarningAmber)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = item.imageError,
                            style = MaterialTheme.typography.bodySmall,
                            color = SlateTextPrimary
                        )
                    }
                }
            }

            OutlinedTextField(
                value = imagePromptText,
                onValueChange = { next ->
                    imagePromptText = next
                    onUpdate { cur -> cur.copy(draft = cur.draft.copy(imagePrompt = next)) }
                },
                label = { Text("Deskripsi Foto Produk (Otomatis AI)") },
                maxLines = 2,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { onRegeneratePhoto(imagePromptText) },
                    enabled = !item.isGeneratingImage && cooldownSec == 0,
                    modifier = Modifier.weight(1f).height(46.dp).testTag("ai_regenerate_image_button_$index"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (cooldownSec > 0) "Tunggu ${cooldownSec}d" else "Coba Lagi / Generate Ulang",
                        maxLines = 1
                    )
                }
                if (item.localImageUri.isNotBlank()) {
                    OutlinedButton(
                        onClick = onCropPhoto,
                        modifier = Modifier.weight(1f).height(46.dp).testTag("ai_crop_image_button_$index"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Crop, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Sesuaikan Foto", maxLines = 1)
                    }
                }
            }

            HorizontalDivider(color = SlateBorder)

            OutlinedTextField(
                value = namaProduk,
                onValueChange = { next ->
                    namaProduk = next
                    onUpdate { cur -> cur.copy(draft = cur.draft.copy(namaProduk = next)) }
                },
                label = { Text("Nama Produk *") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("ai_field_nama_$index"),
                shape = RoundedCornerShape(12.dp)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = kategori,
                    onValueChange = { next ->
                        kategori = next
                        onUpdate { cur -> cur.copy(draft = cur.draft.copy(kategori = next)) }
                    },
                    label = { Text("Kategori") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                )
                OutlinedTextField(
                    value = satuan,
                    onValueChange = { next ->
                        satuan = next
                        onUpdate { cur -> cur.copy(draft = cur.draft.copy(satuan = next)) }
                    },
                    label = { Text("Satuan") },
                    singleLine = true,
                    modifier = Modifier.weight(0.7f),
                    shape = RoundedCornerShape(12.dp)
                )
            }

            val aiCatSuggestions = remember(kategori, existingCategories) {
                val q = kategori.trim()
                if (q.isEmpty()) existingCategories.take(6)
                else existingCategories.filter {
                    it.contains(q, ignoreCase = true) && !it.equals(q, ignoreCase = true)
                }.take(6)
            }
            if (aiCatSuggestions.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    aiCatSuggestions.forEach { suggestion ->
                        SuggestionChip(
                            onClick = {
                                kategori = suggestion
                                onUpdate { cur -> cur.copy(draft = cur.draft.copy(kategori = suggestion)) }
                            },
                            label = { Text(suggestion, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }

            HorizontalDivider(thickness = 0.75.dp, color = SlateBorder.copy(alpha = 0.75f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = hargaBeliText,
                    onValueChange = { raw ->
                        val clean = raw.filter { c -> c.isDigit() }
                        hargaBeliText = clean
                        onUpdate { cur -> cur.copy(draft = cur.draft.copy(hargaBeli = clean.toLongOrNull() ?: 0L)) }
                    },
                    label = { Text("Harga Modal (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                )
                OutlinedTextField(
                    value = hargaJualText,
                    onValueChange = { raw ->
                        val clean = raw.filter { c -> c.isDigit() }
                        hargaJualText = clean
                        onUpdate { cur -> cur.copy(draft = cur.draft.copy(hargaJual = clean.toLongOrNull() ?: 0L)) }
                    },
                    label = { Text("Harga Jual (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Stok Tak Terbatas", style = MaterialTheme.typography.titleSmall, color = SlateTextPrimary)
                    Text(
                        text = "Aktifkan jika produk dibuat langsung / tanpa batas stok",
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateTextSecondary
                    )
                }
                Switch(
                    checked = isUnlimitedStock,
                    onCheckedChange = { checked ->
                        isUnlimitedStock = checked
                        val nextStock = if (checked) Product.UNLIMITED_STOCK else (stokText.toIntOrNull() ?: 10)
                        if (!checked && stokText.isBlank()) stokText = "10"
                        onUpdate { cur -> cur.copy(draft = cur.draft.copy(stok = nextStock)) }
                    }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = if (isUnlimitedStock) "Tak Terbatas" else stokText,
                    onValueChange = { raw ->
                        if (!isUnlimitedStock) {
                            val clean = raw.filter { c -> c.isDigit() }
                            stokText = clean
                            onUpdate { cur -> cur.copy(draft = cur.draft.copy(stok = clean.toIntOrNull() ?: 0)) }
                        }
                    },
                    enabled = !isUnlimitedStock,
                    label = { Text("Stok Awal") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(0.8f),
                    shape = RoundedCornerShape(12.dp)
                )
                OutlinedTextField(
                    value = kodeBarcode,
                    onValueChange = { next ->
                        kodeBarcode = next
                        onUpdate { cur -> cur.copy(draft = cur.draft.copy(kodeBarcode = next)) }
                    },
                    label = { Text("Kode Barcode") },
                    singleLine = true,
                    modifier = Modifier.weight(1.2f),
                    shape = RoundedCornerShape(12.dp)
                )
            }

            val hpp = hargaBeliText.toLongOrNull() ?: 0L
            val jual = hargaJualText.toLongOrNull() ?: 0L
            val margin = jual - hpp
            Text(
                text = "Estimasi Margin per ${satuan.ifBlank { "pcs" }}: ${Formatters.rupiah(margin)}",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (margin >= 0) SuccessGreen else DangerRed
            )
        }
    }
}
