package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.media.ExifInterface
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateSurfaceVariant
import com.example.ui.theme.SlateTextMuted
import com.example.ui.theme.SlateTextPrimary
import com.example.ui.theme.SlateTextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

@Composable
fun ImageCropDialog(
    imageUri: Uri,
    title: String = "Sesuaikan Area Foto Produk",
    onDismiss: () -> Unit,
    onCropped: (Uri) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var loadedBitmap by remember(imageUri) { mutableStateOf<Bitmap?>(null) }
    var loadError by remember(imageUri) { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }

    var boxSizePx by remember { mutableIntStateOf(0) }
    var zoom by remember(imageUri) { mutableFloatStateOf(1f) }
    var offsetX by remember(imageUri) { mutableFloatStateOf(0f) }
    var offsetY by remember(imageUri) { mutableFloatStateOf(0f) }

    LaunchedEffect(imageUri) {
        loadError = null
        loadedBitmap = withContext(Dispatchers.IO) {
            decodeOrientedBitmap(context, imageUri, 1600)
        }
        if (loadedBitmap == null) {
            loadError = "Tidak dapat membaca gambar yang dipilih."
        }
    }

    fun clampOffsets(newZoom: Float, rawX: Float, rawY: Float) {
        val bmp = loadedBitmap ?: return
        val box = boxSizePx.toFloat()
        if (box <= 0f) return
        val baseScale = maxOf(box / bmp.width.toFloat(), box / bmp.height.toFloat())
        val dispW = bmp.width * baseScale * newZoom
        val dispH = bmp.height * baseScale * newZoom
        val maxX = ((dispW - box) / 2f).coerceAtLeast(0f)
        val maxY = ((dispH - box) / 2f).coerceAtLeast(0f)
        offsetX = rawX.coerceIn(-maxX, maxX)
        offsetY = rawY.coerceIn(-maxY, maxY)
    }

    Dialog(onDismissRequest = { if (!isSaving) onDismiss() }) {
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = PureWhite),
            modifier = Modifier.fillMaxWidth()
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
                        Icon(Icons.Default.Crop, contentDescription = null, tint = PrimaryBlue)
                        Spacer(Modifier.width(8.dp))
                        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    IconButton(onClick = { if (!isSaving) onDismiss() }) {
                        Icon(Icons.Default.Close, contentDescription = "Tutup")
                    }
                }

                Text(
                    text = "Geser dan perbesar gambar agar bagian produk yang ingin ditampilkan tepat berada di dalam kotak.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateTextSecondary
                )

                val bmp = loadedBitmap
                if (loadError != null) {
                    Surface(
                        color = SlateSurfaceVariant,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(220.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(16.dp)) {
                            Text(loadError!!, color = SlateTextSecondary)
                        }
                    }
                } else if (bmp == null) {
                    Surface(
                        color = SlateSurfaceVariant,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(240.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = PrimaryBlue)
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF0F172A))
                            .clipToBounds()
                            .onSizeChanged { sz ->
                                boxSizePx = minOf(sz.width, sz.height)
                                clampOffsets(zoom, offsetX, offsetY)
                            }
                            .pointerInput(bmp) {
                                detectTransformGestures { _, pan, gestureZoom, _ ->
                                    val nextZoom = (zoom * gestureZoom).coerceIn(1f, 4f)
                                    zoom = nextZoom
                                    clampOffsets(nextZoom, offsetX + pan.x, offsetY + pan.y)
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Pratinjau area foto",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    scaleX = zoom
                                    scaleY = zoom
                                    translationX = offsetX
                                    translationY = offsetY
                                }
                        )
                        // Subtle framing grid overlay
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .border(2.dp, PrimaryBlue, RoundedCornerShape(14.dp))
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Zoom ${String.format(java.util.Locale.US, "%.1fx", zoom)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = SlateTextPrimary
                        )
                        Slider(
                            value = zoom,
                            onValueChange = { next ->
                                zoom = next
                                clampOffsets(next, offsetX, offsetY)
                            },
                            valueRange = 1f..4f,
                            modifier = Modifier.weight(1f).testTag("crop_zoom_slider")
                        )
                        TextButton(
                            onClick = {
                                zoom = 1f
                                offsetX = 0f
                                offsetY = 0f
                            }
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Reset")
                        }
                    }

                    // Quick framing position helpers (Kiri / Tengah / Kanan / Atas / Bawah)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val box = boxSizePx.toFloat().coerceAtLeast(1f)
                        val baseScale = maxOf(box / bmp.width.toFloat(), box / bmp.height.toFloat())
                        val maxX = ((bmp.width * baseScale * zoom - box) / 2f).coerceAtLeast(0f)
                        val maxY = ((bmp.height * baseScale * zoom - box) / 2f).coerceAtLeast(0f)
                        OutlinedButton(
                            onClick = { offsetX = maxX; offsetY = 0f },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, SlateBorder),
                            modifier = Modifier.weight(1f).height(38.dp)
                        ) { Text("Kiri", style = MaterialTheme.typography.labelSmall) }
                        OutlinedButton(
                            onClick = { offsetX = 0f; offsetY = 0f },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, SlateBorder),
                            modifier = Modifier.weight(1f).height(38.dp)
                        ) {
                            Icon(Icons.Default.CenterFocusStrong, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(3.dp))
                            Text("Tengah", style = MaterialTheme.typography.labelSmall)
                        }
                        OutlinedButton(
                            onClick = { offsetX = -maxX; offsetY = 0f },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, SlateBorder),
                            modifier = Modifier.weight(1f).height(38.dp)
                        ) { Text("Kanan", style = MaterialTheme.typography.labelSmall) }
                    }
                    if (((bmp.height * maxOf(1f, boxSizePx / bmp.height.toFloat()) * zoom) - boxSizePx) > 4f ||
                        bmp.height > bmp.width
                    ) {
                        val box = boxSizePx.toFloat().coerceAtLeast(1f)
                        val baseScale = maxOf(box / bmp.width.toFloat(), box / bmp.height.toFloat())
                        val maxY = ((bmp.height * baseScale * zoom - box) / 2f).coerceAtLeast(0f)
                        if (maxY > 2f) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { offsetY = maxY },
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, SlateBorder),
                                    modifier = Modifier.weight(1f).height(36.dp)
                                ) { Text("Bagian Atas", style = MaterialTheme.typography.labelSmall) }
                                OutlinedButton(
                                    onClick = { offsetY = -maxY },
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, SlateBorder),
                                    modifier = Modifier.weight(1f).height(36.dp)
                                ) { Text("Bagian Bawah", style = MaterialTheme.typography.labelSmall) }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        enabled = !isSaving,
                        modifier = Modifier.weight(1f).height(48.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) { Text("Batal") }
                    Button(
                        onClick = {
                            val bmpReady = loadedBitmap ?: return@Button
                            isSaving = true
                            scope.launch {
                                val outUri = withContext(Dispatchers.IO) {
                                    renderCroppedSquareToUri(
                                        context = context,
                                        bitmap = bmpReady,
                                        boxSizePx = boxSizePx.coerceAtLeast(300),
                                        zoom = zoom,
                                        offsetX = offsetX,
                                        offsetY = offsetY
                                    )
                                }
                                isSaving = false
                                onCropped(outUri)
                            }
                        },
                        enabled = loadedBitmap != null && !isSaving,
                        modifier = Modifier.weight(1f).height(48.dp).testTag("crop_apply_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = PureWhite)
                        } else {
                            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Pakai Foto")
                        }
                    }
                }
            }
        }
    }
}

private fun decodeOrientedBitmap(context: Context, uri: Uri, maxSide: Int): Bitmap? {
    val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
    val optsBounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, optsBounds)
    var sampleSize = 1
    while (optsBounds.outWidth / sampleSize > maxSide * 2 || optsBounds.outHeight / sampleSize > maxSide * 2) {
        sampleSize *= 2
    }
    val decoded = BitmapFactory.decodeByteArray(
        rawBytes,
        0,
        rawBytes.size,
        BitmapFactory.Options().apply { inSampleSize = sampleSize }
    ) ?: return null

    val orientation = runCatching {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            ExifInterface(stream).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        } ?: ExifInterface.ORIENTATION_NORMAL
    }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

    val degrees = when (orientation) {
        ExifInterface.ORIENTATION_ROTATE_90 -> 90f
        ExifInterface.ORIENTATION_ROTATE_180 -> 180f
        ExifInterface.ORIENTATION_ROTATE_270 -> 270f
        else -> 0f
    }
    if (degrees == 0f) return decoded
    val matrix = Matrix().apply { postRotate(degrees) }
    return Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true).also {
        if (it !== decoded) decoded.recycle()
    }
}

private fun renderCroppedSquareToUri(
    context: Context,
    bitmap: Bitmap,
    boxSizePx: Int,
    zoom: Float,
    offsetX: Float,
    offsetY: Float
): Uri {
    val box = boxSizePx.toFloat().coerceAtLeast(1f)
    val baseScale = maxOf(box / bitmap.width.toFloat(), box / bitmap.height.toFloat())
    val effScale = baseScale * zoom

    val halfCropW = box / (2f * effScale)
    val halfCropH = box / (2f * effScale)
    val centerX = (bitmap.width / 2f) - (offsetX / effScale)
    val centerY = (bitmap.height / 2f) - (offsetY / effScale)

    val left = (centerX - halfCropW).coerceIn(0f, (bitmap.width - 1).toFloat())
    val top = (centerY - halfCropH).coerceIn(0f, (bitmap.height - 1).toFloat())
    val right = (centerX + halfCropW).coerceIn(left + 1f, bitmap.width.toFloat())
    val bottom = (centerY + halfCropH).coerceIn(top + 1f, bitmap.height.toFloat())

    val outSize = 800
    val outBitmap = Bitmap.createBitmap(outSize, outSize, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(outBitmap)
    val srcRect = Rect(left.toInt(), top.toInt(), right.toInt(), bottom.toInt())
    val dstRect = RectF(0f, 0f, outSize.toFloat(), outSize.toFloat())
    canvas.drawBitmap(bitmap, srcRect, dstRect, Paint(Paint.FILTER_BITMAP_FLAG))

    val dir = File(context.cacheDir, "cropped_images").apply { mkdirs() }
    val outFile = File(dir, "crop_${System.currentTimeMillis()}.jpg")
    FileOutputStream(outFile).use { fos ->
        outBitmap.compress(Bitmap.CompressFormat.JPEG, 88, fos)
    }
    outBitmap.recycle()
    return Uri.fromFile(outFile)
}
