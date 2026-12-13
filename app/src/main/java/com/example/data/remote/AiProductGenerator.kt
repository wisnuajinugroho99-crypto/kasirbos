package com.example.data.remote

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.TextPart
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.TimeUnit

data class AiGeneratedProductDraft(
    val namaProduk: String,
    val kategori: String,
    val hargaBeli: Long,
    val hargaJual: Long,
    val stok: Int,
    val satuan: String,
    val kodeBarcode: String,
    val deskripsiSingkat: String,
    val imagePrompt: String
)

/**
 * Generates structured single/multi product metadata (via gemini-4-hydrogen + gemini-3.5-flash-lite failover)
 * and commercial product photography (via gemini-nano-banana-2.1 + gemini-3.1-flash-lite-image failover)
 * through Firebase AI Logic.
 */
class AiProductGenerator(private val context: Context) {

    companion object {
        private const val TAG = "AiProductGenerator"
        private const val PRIMARY_TIMEOUT_MS = 35_000L
        private const val FALLBACK_TIMEOUT_MS = 45_000L
        private const val PRIMARY_IMAGE_TIMEOUT_MS = 60_000L
        private const val FALLBACK_IMAGE_TIMEOUT_MS = 60_000L

        private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:404|429|500|502|503|504)\\b")
        private val AUTH_ABORT_HTTP_STATUS_REGEX = Regex("\\b(?:401|403)\\b")
        private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
        private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
            "unavailable",
            "overloaded",
            "high demand",
            "resource exhausted",
            "resource_exhausted",
            "quota",
            "rate limit",
            "too many requests",
            "deadline exceeded",
            "not found",
            "temporarily"
        )

        internal fun extractJsonObject(raw: String): String {
            val trimmed = raw.trim()
            val start = trimmed.indexOf('{')
            val end = trimmed.lastIndexOf('}')
            return if (start >= 0 && end > start) {
                trimmed.substring(start, end + 1)
            } else {
                trimmed
            }
        }

        internal fun parseSingleProductJsonObj(
            obj: JSONObject,
            fallbackName: String,
            indexOffset: Int = 0
        ): AiGeneratedProductDraft {
            val rawBarcode = obj.optString("kode_barcode", "").filter { it.isDigit() }
            val fallbackBarcode = "899${(System.currentTimeMillis() + indexOffset).toString().takeLast(10)}"
            val barcode = if (rawBarcode.length >= 8) rawBarcode.take(13) else fallbackBarcode
            val hargaBeli = obj.optLong("harga_beli", 10_000L).coerceAtLeast(500L)
            val hargaJual = obj.optLong("harga_jual", hargaBeli + 5_000L).coerceAtLeast(hargaBeli)
            val nama = obj.optString("nama_produk", fallbackName.take(40)).ifBlank { fallbackName.take(40) }
            return AiGeneratedProductDraft(
                namaProduk = nama,
                kategori = obj.optString("kategori", "Umum").ifBlank { "Umum" },
                hargaBeli = hargaBeli,
                hargaJual = hargaJual,
                stok = obj.optInt("stok_awal", 20).coerceAtLeast(1),
                satuan = obj.optString("satuan", "pcs").ifBlank { "pcs" },
                kodeBarcode = barcode,
                deskripsiSingkat = obj.optString("deskripsi_singkat", ""),
                imagePrompt = obj.optString(
                    "image_prompt",
                    "Professional studio product photograph of $nama, centered, soft clean commercial lighting, neutral light gray studio background, sharp focus, no text overlay"
                ).ifBlank {
                    "Professional studio product photograph of $nama, centered, soft clean commercial lighting, neutral light gray studio background, sharp focus, no text overlay"
                }
            )
        }

        internal fun parseMultipleProductsJson(
            rawText: String,
            fallbackPrompt: String
        ): List<AiGeneratedProductDraft> {
            val trimmed = rawText.trim()
            if (trimmed.isBlank()) {
                throw IllegalStateException("Model AI mengembalikan respons kosong.")
            }

            // Support { "products": [...] }, bare JSON array [...], or single {...}
            if (trimmed.startsWith("[")) {
                val arr = JSONArray(trimmed)
                return (0 until arr.length()).mapNotNull { idx ->
                    arr.optJSONObject(idx)?.let { parseSingleProductJsonObj(it, fallbackPrompt, idx) }
                }
            }

            val jsonText = extractJsonObject(trimmed)
            val obj = JSONObject(jsonText)
            val arr = obj.optJSONArray("products")
            if (arr != null && arr.length() > 0) {
                val items = (0 until arr.length()).mapNotNull { idx ->
                    arr.optJSONObject(idx)?.let { parseSingleProductJsonObj(it, fallbackPrompt, idx) }
                }
                if (items.isNotEmpty()) return items
            }

            if (obj.has("nama_produk")) {
                return listOf(parseSingleProductJsonObj(obj, fallbackPrompt, 0))
            }

            throw IllegalStateException("Daftar produk AI tidak ditemukan dalam respons JSON.")
        }
    }

    private val productSchema = Schema.obj(
        properties = mapOf(
            "nama_produk" to Schema.string(description = "Nama produk komersial singkat dan jelas dalam Bahasa Indonesia"),
            "kategori" to Schema.string(description = "Kategori produk seperti Makanan, Minuman, Snack, Sembako, Elektronik, Pakaian, Alat Tulis, Lainnya"),
            "harga_beli" to Schema.integer(description = "Estimasi harga modal/HPP dalam Rupiah (angka bulat tanpa titik/Rp)"),
            "harga_jual" to Schema.integer(description = "Estimasi harga jual retail yang wajar dalam Rupiah, lebih tinggi dari harga_beli"),
            "stok_awal" to Schema.integer(description = "Saran jumlah stok awal minimal 10"),
            "satuan" to Schema.string(description = "Satuan pendek seperti pcs, cup, btl, box, kg, pack"),
            "kode_barcode" to Schema.string(description = "Kode barcode numerik 13 digit dimulai dengan 899"),
            "deskripsi_singkat" to Schema.string(description = "Deskripsi singkat 1 kalimat mengenai produk"),
            "image_prompt" to Schema.string(description = "Detailed studio product photography prompt in English describing the product cleanly on a soft neutral backdrop")
        ),
        optionalProperties = listOf("deskripsi_singkat")
    )

    private val multiProductSchema = Schema.obj(
        properties = mapOf(
            "products" to Schema.array(
                items = productSchema,
                description = "Daftar produk katalog POS lengkap sesuai permintaan pengguna"
            )
        )
    )

    private fun structuredConfig(level: ThinkingLevel, schema: Schema = productSchema, maxTokens: Int = 4096) =
        generationConfig {
            responseMimeType = "application/json"
            responseSchema = schema
            maxOutputTokens = maxTokens
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        }

    private val primaryTextModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = structuredConfig(ThinkingLevel.LOW, productSchema, 4096)
        )
    }

    private val fallbackTextModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = structuredConfig(ThinkingLevel.MINIMAL, productSchema, 4096)
        )
    }

    private val primaryMultiTextModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = structuredConfig(ThinkingLevel.LOW, multiProductSchema, 8192)
        )
    }

    private val fallbackMultiTextModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = structuredConfig(ThinkingLevel.MINIMAL, multiProductSchema, 8192)
        )
    }

    private val primaryImageModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
            }
        )
    }

    private val primaryImageTextModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.TEXT, ResponseModality.IMAGE)
            }
        )
    }

    private val fallbackImageModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.1-flash-lite-image",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
            }
        )
    }

    private val tertiaryImageModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3-pro-image",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.TEXT, ResponseModality.IMAGE)
            }
        )
    }

    private val simpleTextPrimaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = generationConfig {
                maxOutputTokens = 120
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            }
        )
    }

    private val simpleTextFallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                maxOutputTokens = 120
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            }
        )
    }

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    private val directApiKey: String
        get() = BuildConfig.GEMINI_API_KEY
            .trim()
            .takeIf { it.isNotEmpty() && !it.equals("CONFIGURE_IN_SECRETS_PANEL", ignoreCase = true) }
            .orEmpty()

    private fun isFirebaseInitialized(): Boolean =
        runCatching { FirebaseApp.getApps(context).isNotEmpty() }.getOrDefault(false)

    private fun fullErrorChainMessage(err: Throwable): String {
        return generateSequence(err) { it.cause }
            .take(6)
            .mapNotNull { it.message?.trim()?.takeIf(String::isNotEmpty) }
            .distinct()
            .joinToString(" | ")
    }

    private fun isTransientAiFailure(e: Exception, allow400Failover: Boolean = false): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        val message = fullErrorChainMessage(e).lowercase()
        if ("app check" in message || AUTH_ABORT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
            return false
        }
        if (!allow400Failover && NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
            return false
        }
        if (allow400Failover && (
                "400" in message ||
                    "invalid argument" in message ||
                    "unsupported" in message ||
                    "response_modalities" in message ||
                    "tidak menghasilkan foto" in message
            )
        ) {
            return true
        }
        if (e is ServerException) {
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
            TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        primaryTimeoutMs: Long,
        fallbackTimeoutMs: Long,
        extraModels: List<GenerativeModel> = emptyList(),
        allow400Failover: Boolean = false,
        block: suspend (GenerativeModel) -> T
    ): T {
        val candidates = buildList {
            add(primary to primaryTimeoutMs)
            add(fallback to fallbackTimeoutMs)
            extraModels.forEach { add(it to fallbackTimeoutMs) }
        }
        var lastErr: Exception? = null
        for ((index, pair) in candidates.withIndex()) {
            val (model, timeoutMs) = pair
            val hasNext = index < candidates.lastIndex
            try {
                return withTimeout(timeoutMs) { block(model) }
            } catch (e: TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                lastErr = e
                if (!hasNext) throw e
                Log.w(TAG, "AI model #${index + 1} timed out after ${timeoutMs}ms; failing over", e)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastErr = e
                if (!hasNext || !isTransientAiFailure(e, allow400Failover = allow400Failover)) {
                    Log.e(TAG, "AI model #${index + 1} failed (hasNext=$hasNext)", e)
                    throw e
                }
                Log.w(TAG, "AI model #${index + 1} hit recoverable error; failing over", e)
            }
        }
        throw lastErr ?: IllegalStateException("Gagal menghubungi model AI.")
    }

    fun formatAiError(err: Throwable, isImageStep: Boolean = false): String {
        Log.e(TAG, "AI product error (isImageStep=$isImageStep)", err)
        val raw = fullErrorChainMessage(err)
        val lower = raw.lowercase()
        return when {
            err is TimeoutCancellationException || err is RequestTimeoutException || "timeout" in lower || "deadline exceeded" in lower -> {
                if (isImageStep) {
                    "Waktu pembuatan foto AI habis. Periksa koneksi internet Anda lalu tekan Buat Foto / Buat Ulang."
                } else {
                    "Waktu pembuatan detail produk AI habis. Periksa koneksi internet Anda lalu coba lagi."
                }
            }
            "app check" in lower || "403" in lower || "attestation" in lower || "forbidden" in lower -> {
                if (directApiKey.isEmpty()) {
                    "Akses Firebase AI Logic / App Check ditolak (403). Tambahkan GEMINI_API_KEY di panel Secrets AI Studio agar pembuatan foto AI berjalan langsung tanpa FirebaseApp."
                } else {
                    "API Key Gemini ditolak (403). Periksa kembali GEMINI_API_KEY pada panel Secrets AI Studio."
                }
            }
            "api key not valid" in lower || "api_key_invalid" in lower || "401" in lower -> {
                "GEMINI_API_KEY tidak valid. Periksa nilai key di panel Secrets AI Studio."
            }
            err is QuotaExceededException || "quota" in lower || "billing" in lower || "blaze" in lower || "resource_exhausted" in lower || "429" in lower -> {
                if (isImageStep) {
                    if (directApiKey.isEmpty()) {
                        "Kuota / akses model foto AI terbatas (Firebase gambar perlu paket Blaze). Isi GEMINI_API_KEY di panel Secrets AI Studio atau coba lagi nanti."
                    } else {
                        "Kuota Gemini / Imagen sementara penuh (429/Quota). Coba beberapa saat lagi."
                    }
                } else {
                    "Kuota AI sementara penuh (429/Quota). Coba beberapa saat lagi."
                }
            }
            "unable to resolve host" in lower || "failed to connect" in lower || "network" in lower || err is java.io.IOException -> {
                "Koneksi internet tidak stabil atau terputus saat menghubungi layanan AI."
            }
            raw.isNotBlank() -> raw
            else -> if (isImageStep) "Gagal membuat foto produk AI." else "Gagal membuat detail produk AI."
        }
    }

    suspend fun generateProductMetadata(
        userPrompt: String,
        referenceUri: Uri? = null
    ): AiGeneratedProductDraft = withContext(Dispatchers.IO) {
        if (!isFirebaseInitialized()) {
            throw IllegalStateException(
                "FirebaseApp belum diinisialisasi untuk fitur Katalog AI otomatis. Anda tetap bisa menggunakan tombol 'Buat Foto AI' pada form Tambah/Edit Produk dengan GEMINI_API_KEY."
            )
        }
        val refBitmap = referenceUri?.let { decodeScaledBitmap(it, 1024) }
        val instruction = buildString {
            appendLine("Kamu adalah asisten katalog POS UMKM Indonesia.")
            appendLine("Buatkan detail produk lengkap berdasarkan deskripsi pengguna: \"$userPrompt\".")
            if (refBitmap != null) {
                appendLine("Perhatikan juga gambar referensi yang dilampirkan untuk menentukan nama, kategori, dan prompt foto produk yang akurat.")
            }
            appendLine("Pastikan harga_beli dan harga_jual realistis untuk pasar Indonesia dan harga_jual > harga_beli.")
        }

        val rawText = runWithFallback(
            primary = primaryTextModel,
            fallback = fallbackTextModel,
            primaryTimeoutMs = PRIMARY_TIMEOUT_MS,
            fallbackTimeoutMs = FALLBACK_TIMEOUT_MS
        ) { model ->
            val sb = StringBuilder()
            val flow = if (refBitmap != null) {
                model.generateContentStream(
                    content {
                        image(refBitmap)
                        text(instruction)
                    }
                )
            } else {
                model.generateContentStream(instruction)
            }
            flow.collect { chunk ->
                sb.append(chunk.text.orEmpty())
            }
            sb.toString()
        }

        val jsonText = extractJsonObject(rawText)
        if (jsonText.isBlank()) {
            throw IllegalStateException("Model AI mengembalikan respons kosong.")
        }
        parseSingleProductJsonObj(JSONObject(jsonText), userPrompt, 0)
    }

    suspend fun generateMultipleProductsMetadata(
        userPrompt: String,
        desiredCount: Int = 0, // 0 = otomatis dari deskripsi (3-5 produk)
        referenceUri: Uri? = null
    ): List<AiGeneratedProductDraft> = withContext(Dispatchers.IO) {
        if (!isFirebaseInitialized()) {
            throw IllegalStateException(
                "FirebaseApp belum diinisialisasi untuk fitur Katalog AI otomatis. Anda tetap bisa menggunakan tombol 'Buat Foto AI' pada form Tambah/Edit Produk dengan GEMINI_API_KEY."
            )
        }
        val refBitmap = referenceUri?.let { decodeScaledBitmap(it, 1024) }
        val countInstruction = if (desiredCount > 0) {
            "Buatkan TEPAT $desiredCount produk berbeda dalam array JSON 'products'."
        } else {
            "Deteksi semua produk yang disebutkan pengguna. Jika hanya 1 jenis umum atau daftar paket/menu, buatkan 1 sampai 5 varian produk terpisah yang relevan dalam array JSON 'products'."
        }
        val instruction = buildString {
            appendLine("Kamu adalah asisten katalog POS UMKM Indonesia.")
            appendLine(countInstruction)
            appendLine("Permintaan pengguna: \"$userPrompt\".")
            if (refBitmap != null) {
                appendLine("Gunakan gambar referensi terlampir untuk mengenali produk/menu yang terlihat.")
            }
            appendLine("Untuk setiap item di array 'products':")
            appendLine("- Pastikan nama_produk unik dan spesifik dalam Bahasa Indonesia.")
            appendLine("- Pastikan harga_beli dan harga_jual realistis (harga_jual > harga_beli).")
            appendLine("- Berikan kode_barcode numerik 13 digit unik dimulai dengan 899.")
            appendLine("- Berikan image_prompt bahasa Inggris khusus untuk foto produk studio masing-masing item.")
        }

        val rawText = runWithFallback(
            primary = primaryMultiTextModel,
            fallback = fallbackMultiTextModel,
            primaryTimeoutMs = PRIMARY_TIMEOUT_MS,
            fallbackTimeoutMs = FALLBACK_TIMEOUT_MS
        ) { model ->
            val sb = StringBuilder()
            val flow = if (refBitmap != null) {
                model.generateContentStream(
                    content {
                        image(refBitmap)
                        text(instruction)
                    }
                )
            } else {
                model.generateContentStream(instruction)
            }
            flow.collect { chunk ->
                sb.append(chunk.text.orEmpty())
            }
            sb.toString()
        }

        val drafts = parseMultipleProductsJson(rawText, userPrompt)
        if (desiredCount > 0 && drafts.size > desiredCount) {
            drafts.take(desiredCount)
        } else {
            drafts
        }
    }

    suspend fun generateManualCatalogPhoto(
        productName: String,
        category: String = "",
        isCustomPrompt: Boolean = false
    ): Pair<Bitmap, File> = withContext(Dispatchers.IO) {
        val cleanName = productName.trim()
        require(cleanName.isNotEmpty()) { "Nama Produk tidak boleh kosong." }

        val apiKey = directApiKey
        if (apiKey.isEmpty()) {
            throw IllegalStateException(
                "GEMINI_API_KEY belum dikonfigurasi. Tambahkan GEMINI_API_KEY di panel Secrets AI Studio agar Buat Foto AI dapat digunakan langsung tanpa FirebaseApp."
            )
        }

        val englishVisualDesc = if (isCustomPrompt) {
            cleanName
        } else {
            translateProductNameToEnglishVisualPrompt(
                productName = cleanName,
                category = category,
                forceDirectRestOnly = true
            )
        }
        val catalogPrompt = "$englishVisualDesc, commercial product photography, isolated on clean solid white background, bright studio lighting, centered, sharp focus, no text, no watermark"

        val bitmap = generateImageViaDirectGeminiApi(catalogPrompt, apiKey, null)
        val savedFile = saveBitmapSquare300Jpeg(bitmap, "ai_prd")
        bitmap to savedFile
    }

    suspend fun generateProductImage(
        imagePrompt: String,
        referenceUri: Uri? = null
    ): Pair<Bitmap, File> = withContext(Dispatchers.IO) {
        val refBitmap = referenceUri?.let { decodeScaledBitmap(it, 1024) }
        val cleanPrompt = imagePrompt.trim().ifBlank { "Indonesian retail store product" }
        val promptToUse = if (refBitmap != null) {
            "Create a clean, commercial e-commerce studio product photograph based on the attached reference image and description: $cleanPrompt. Isolated on clean solid white background, bright studio lighting, centered, sharp focus, no text, no watermark."
        } else {
            "$cleanPrompt, commercial product photography, isolated on clean solid white background, bright studio lighting, centered, sharp focus, no text, no watermark"
        }

        val apiKey = directApiKey
        val bitmap = when {
            apiKey.isNotEmpty() -> generateImageViaDirectGeminiApi(promptToUse, apiKey, refBitmap)
            isFirebaseInitialized() -> generateBitmapViaFirebaseAi(promptToUse, refBitmap)
            else -> throw IllegalStateException(
                "GEMINI_API_KEY belum dikonfigurasi di panel Secrets AI Studio dan FirebaseApp belum aktif."
            )
        }

        val savedFile = saveBitmapToLocalImages(bitmap, "ai_prd")
        bitmap to savedFile
    }

    private suspend fun translateProductNameToEnglishVisualPrompt(
        productName: String,
        category: String,
        forceDirectRestOnly: Boolean = false
    ): String {
        val instruction = buildString {
            append("Translate this Indonesian POS product name into a concise English visual description ")
            append("(maximum 20 words) for a studio product catalog photo. ")
            append("Return ONLY the plain English visual description with no quotes or extra explanation.\n")
            append("Product name: ").append(productName)
            if (category.isNotBlank()) {
                append("\nCategory: ").append(category.trim())
            }
        }
        val apiKey = directApiKey
        val translated = runCatching {
            when {
                apiKey.isNotEmpty() -> translateViaDirectGeminiRest(instruction, apiKey)
                !forceDirectRestOnly && isFirebaseInitialized() -> {
                    runWithFallback(
                        primary = simpleTextPrimaryModel,
                        fallback = simpleTextFallbackModel,
                        primaryTimeoutMs = 15_000L,
                        fallbackTimeoutMs = 15_000L
                    ) { model ->
                        model.generateContent(instruction).text.orEmpty()
                    }
                }
                else -> ""
            }
        }.onFailure { err ->
            if (err is CancellationException) throw err
            Log.w(TAG, "Stage 1 translation failed, falling back to product name", err)
        }.getOrNull().orEmpty()

        val cleaned = translated
            .replace("\"", "")
            .replace("'", "")
            .replace("\n", " ")
            .trim()
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }
            .take(20)
            .joinToString(" ")
        return cleaned.ifBlank { productName }
    }

    private fun translateViaDirectGeminiRest(instruction: String, apiKey: String): String {
        val models = listOf("gemini-2.5-flash", "gemini-2.5-flash-lite")
        var lastError: Exception? = null
        val jsonMediaType = "application/json; charset=utf-8".toMediaType()

        for (modelId in models) {
            try {
                val url = "https://generativelanguage.googleapis.com/v1beta/models/$modelId:generateContent?key=$apiKey"
                val payload = JSONObject().apply {
                    put("contents", JSONArray().put(
                        JSONObject().put("parts", JSONArray().put(
                            JSONObject().put("text", instruction)
                        ))
                    ))
                    put("generationConfig", JSONObject().apply {
                        put("temperature", 0.3)
                        put("maxOutputTokens", 80)
                    })
                }.toString()

                val request = Request.Builder()
                    .url(url)
                    .post(payload.toRequestBody(jsonMediaType))
                    .build()

                httpClient.newCall(request).execute().use { response ->
                    val bodyStr = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        val msg = extractGoogleApiErrorMessage(response.code, bodyStr)
                        throw IllegalStateException("HTTP ${response.code}: $msg")
                    }
                    val root = JSONObject(bodyStr)
                    val text = root.optJSONArray("candidates")
                        ?.optJSONObject(0)
                        ?.optJSONObject("content")
                        ?.optJSONArray("parts")
                        ?.optJSONObject(0)
                        ?.optString("text")
                        .orEmpty()
                        .trim()
                    if (text.isNotBlank()) return text
                }
            } catch (e: Exception) {
                lastError = e
                val msg = e.message.orEmpty()
                if (AUTH_ABORT_HTTP_STATUS_REGEX.containsMatchIn(msg)) throw e
            }
        }
        throw lastError ?: IllegalStateException("Gagal menerjemahkan nama produk dengan Gemini.")
    }

    private fun generateImageViaDirectGeminiApi(
        prompt: String,
        apiKey: String,
        referenceBitmap: Bitmap?
    ): Bitmap {
        val jsonMediaType = "application/json; charset=utf-8".toMediaType()
        var lastError: Exception? = null

        if (referenceBitmap == null) {
            val imagenModels = listOf("imagen-3.0-generate-002", "imagen-4.0-generate-001")
            for (modelId in imagenModels) {
                try {
                    val url = "https://generativelanguage.googleapis.com/v1beta/models/$modelId:predict?key=$apiKey"
                    val payload = JSONObject().apply {
                        put("instances", JSONArray().put(JSONObject().put("prompt", prompt)))
                        put("parameters", JSONObject().apply {
                            put("sampleCount", 1)
                            put("aspectRatio", "1:1")
                        })
                    }.toString()

                    val request = Request.Builder()
                        .url(url)
                        .post(payload.toRequestBody(jsonMediaType))
                        .build()

                    httpClient.newCall(request).execute().use { response ->
                        val bodyStr = response.body?.string().orEmpty()
                        if (!response.isSuccessful) {
                            val msg = extractGoogleApiErrorMessage(response.code, bodyStr)
                            throw IllegalStateException("HTTP ${response.code}: $msg")
                        }
                        val root = JSONObject(bodyStr)
                        val b64 = root.optJSONArray("predictions")
                            ?.optJSONObject(0)
                            ?.optString("bytesBase64Encoded")
                            .orEmpty()
                        if (b64.isBlank()) {
                            throw IllegalStateException("Imagen tidak mengembalikan bytesBase64Encoded.")
                        }
                        val decodedBytes = Base64.decode(b64, Base64.DEFAULT)
                        val bmp = BitmapFactory.decodeByteArray(decodedBytes, 0, decodedBytes.size)
                            ?: throw IllegalStateException("Gagal mendekode gambar dari Imagen.")
                        return bmp
                    }
                } catch (e: Exception) {
                    lastError = e
                    Log.w(TAG, "Direct Imagen ($modelId) failed, trying next model", e)
                }
            }
        }

        // Fallback to Gemini native image generation endpoint (supports both text-to-image and reference image)
        try {
            val url = "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash-image:generateContent?key=$apiKey"
            val partsArr = JSONArray()
            if (referenceBitmap != null) {
                val refBaos = ByteArrayOutputStream()
                referenceBitmap.compress(Bitmap.CompressFormat.JPEG, 85, refBaos)
                val refB64 = Base64.encodeToString(refBaos.toByteArray(), Base64.NO_WRAP)
                partsArr.put(
                    JSONObject().put(
                        "inlineData",
                        JSONObject().apply {
                            put("mimeType", "image/jpeg")
                            put("data", refB64)
                        }
                    )
                )
            }
            partsArr.put(JSONObject().put("text", prompt))

            val payload = JSONObject().apply {
                put("contents", JSONArray().put(JSONObject().put("parts", partsArr)))
                put("generationConfig", JSONObject().apply {
                    put("responseModalities", JSONArray().put("IMAGE"))
                })
            }.toString()

            val request = Request.Builder()
                .url(url)
                .post(payload.toRequestBody(jsonMediaType))
                .build()

            httpClient.newCall(request).execute().use { response ->
                val bodyStr = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val msg = extractGoogleApiErrorMessage(response.code, bodyStr)
                    throw IllegalStateException("HTTP ${response.code}: $msg")
                }
                val root = JSONObject(bodyStr)
                val resParts = root.optJSONArray("candidates")
                    ?.optJSONObject(0)
                    ?.optJSONObject("content")
                    ?.optJSONArray("parts")
                if (resParts != null) {
                    for (i in 0 until resParts.length()) {
                        val partObj = resParts.optJSONObject(i) ?: continue
                        val inlineObj = partObj.optJSONObject("inlineData")
                            ?: partObj.optJSONObject("inline_data")
                            ?: continue
                        val b64 = inlineObj.optString("data").orEmpty()
                        if (b64.isNotBlank()) {
                            val bytes = Base64.decode(b64, Base64.DEFAULT)
                            val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                            if (bmp != null) return bmp
                        }
                    }
                }
                throw IllegalStateException("Model gambar Gemini tidak menghasilkan foto.")
            }
        } catch (e: Exception) {
            throw lastError ?: e
        }
    }

    private fun extractGoogleApiErrorMessage(statusCode: Int, rawBody: String): String {
        val parsed = runCatching {
            JSONObject(rawBody).optJSONObject("error")?.optString("message").orEmpty()
        }.getOrNull().orEmpty()
        return parsed.ifBlank { "Error $statusCode" }
    }

    private suspend fun generateBitmapViaFirebaseAi(
        promptToUse: String,
        refBitmap: Bitmap?
    ): Bitmap {
        if (!isFirebaseInitialized()) {
            throw IllegalStateException(
                "FirebaseApp belum diinisialisasi. Tambahkan GEMINI_API_KEY di panel Secrets AI Studio untuk membuat foto produk AI."
            )
        }
        return runWithFallback(
            primary = primaryImageModel,
            fallback = primaryImageTextModel,
            primaryTimeoutMs = PRIMARY_IMAGE_TIMEOUT_MS,
            fallbackTimeoutMs = FALLBACK_IMAGE_TIMEOUT_MS,
            extraModels = listOf(fallbackImageModel, tertiaryImageModel),
            allow400Failover = true
        ) { model ->
            val response = if (refBitmap != null) {
                model.generateContent(
                    content {
                        image(refBitmap)
                        text(promptToUse)
                    }
                )
            } else {
                model.generateContent(promptToUse)
            }
            val parts = response.candidates
                .asSequence()
                .flatMap { it.content.parts.asSequence() }
                .toList()
            val generated = parts.filterIsInstance<ImagePart>().firstOrNull()?.image
                ?: parts.filterIsInstance<InlineDataPart>()
                    .firstOrNull { it.mimeType.startsWith("image/", ignoreCase = true) }
                    ?.let { BitmapFactory.decodeByteArray(it.inlineData, 0, it.inlineData.size) }
            if (generated != null) {
                generated
            } else {
                val candidate = response.candidates.firstOrNull()
                val extraText = candidate?.content?.parts?.filterIsInstance<TextPart>()
                    ?.joinToString(" ") { it.text }
                    ?.take(140)
                    .orEmpty()
                val reason = candidate?.finishReason?.toString().orEmpty()
                val detail = listOfNotNull(
                    reason.takeIf { it.isNotBlank() }?.let { "status: $it" },
                    extraText.takeIf { it.isNotBlank() }
                ).joinToString(" - ")
                throw IllegalStateException(
                    if (detail.isNotBlank()) "Model gambar AI tidak menghasilkan foto ($detail)."
                    else "Model gambar AI tidak menghasilkan foto produk."
                )
            }
        }
    }

    fun saveBitmapSquare300Jpeg(bitmap: Bitmap, prefix: String = "ai_prd"): File {
        val dir = File(context.filesDir, "local_images").apply { mkdirs() }
        val file = File(dir, "${prefix}_${System.currentTimeMillis()}.jpg")
        val side = minOf(bitmap.width, bitmap.height).coerceAtLeast(1)
        val xOffset = ((bitmap.width - side) / 2).coerceAtLeast(0)
        val yOffset = ((bitmap.height - side) / 2).coerceAtLeast(0)
        val cropped = if (bitmap.width == bitmap.height) {
            bitmap
        } else {
            Bitmap.createBitmap(bitmap, xOffset, yOffset, side, side)
        }
        val target = if (cropped.width == 300 && cropped.height == 300) {
            cropped
        } else {
            Bitmap.createScaledBitmap(cropped, 300, 300, true)
        }
        val baos = ByteArrayOutputStream()
        target.compress(Bitmap.CompressFormat.JPEG, 80, baos)
        file.writeBytes(baos.toByteArray())
        return file
    }

    fun saveBitmapToLocalImages(bitmap: Bitmap, prefix: String = "ai_prd"): File {
        val dir = File(context.filesDir, "local_images").apply { mkdirs() }
        val file = File(dir, "${prefix}_${System.currentTimeMillis()}.jpg")
        val maxSide = 800
        val scale = minOf(1f, maxSide.toFloat() / maxOf(bitmap.width, bitmap.height))
        val target = if (scale < 1f) {
            Bitmap.createScaledBitmap(
                bitmap,
                (bitmap.width * scale).toInt().coerceAtLeast(1),
                (bitmap.height * scale).toInt().coerceAtLeast(1),
                true
            )
        } else bitmap
        val baos = ByteArrayOutputStream()
        target.compress(Bitmap.CompressFormat.JPEG, 86, baos)
        file.writeBytes(baos.toByteArray())
        return file
    }

    private fun decodeScaledBitmap(uri: Uri, maxSide: Int): Bitmap? {
        return runCatching {
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
            val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
            val scale = minOf(1f, maxSide.toFloat() / maxOf(decoded.width, decoded.height))
            if (scale < 1f) {
                Bitmap.createScaledBitmap(
                    decoded,
                    (decoded.width * scale).toInt().coerceAtLeast(1),
                    (decoded.height * scale).toInt().coerceAtLeast(1),
                    true
                )
            } else decoded
        }.getOrNull()
    }
}
