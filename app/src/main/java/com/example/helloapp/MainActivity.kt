package com.example.helloapp

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.google.zxing.BarcodeFormat
import com.google.zxing.MultiFormatWriter
import com.google.zxing.common.BitMatrix
import java.io.File
import java.io.FileOutputStream

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    BarcodeGeneratorScreen()
                }
            }
        }
    }
}

@Composable
private fun BarcodeGeneratorScreen() {
    val context = LocalContext.current
    var inputText by remember { mutableStateOf("123456789012") }
    var selectedFormat by remember { mutableStateOf(BarcodeFormat.CODE_128) }

    val generationResult = remember(inputText, selectedFormat) {
        if (inputText.isBlank()) {
            null
        } else {
            runCatching {
                generateBarcodeBitmap(
                    content = inputText.trim(),
                    format = selectedFormat,
                    width = 900,
                    height = 300
                )
            }
        }
    }

    val currentBitmap = generationResult?.getOrNull()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Генератор штрих-кодів",
            style = MaterialTheme.typography.headlineSmall
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = selectedFormat == BarcodeFormat.CODE_128,
                onClick = { selectedFormat = BarcodeFormat.CODE_128 },
                label = { Text("Code 128") }
            )
            FilterChip(
                selected = selectedFormat == BarcodeFormat.EAN_13,
                onClick = { selectedFormat = BarcodeFormat.EAN_13 },
                label = { Text("EAN-13") }
            )
        }

        OutlinedTextField(
            value = inputText,
            onValueChange = { newValue ->
                inputText = newValue.filter { it.isDigit() }
            },
            label = {
                Text(
                    if (selectedFormat == BarcodeFormat.EAN_13)
                        "Введи 12 або 13 цифр"
                    else
                        "Введи будь-які цифри"
                )
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth()
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(200.dp)
                .background(androidx.compose.ui.graphics.Color.White)
                .padding(12.dp),
            contentAlignment = Alignment.Center
        ) {
            when {
                generationResult == null -> {
                    Text(
                        text = "Введи числа для генерації",
                        color = androidx.compose.ui.graphics.Color.Gray
                    )
                }
                generationResult.isSuccess -> {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Image(
                            bitmap = currentBitmap!!.asImageBitmap(),
                            contentDescription = "Згенерований штрих-код",
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentScale = ContentScale.Fit
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = inputText,
                            style = MaterialTheme.typography.titleMedium,
                            color = androidx.compose.ui.graphics.Color.Black
                        )
                    }
                }
                else -> {
                    val errorMsg = if (selectedFormat == BarcodeFormat.EAN_13) {
                        "Для EAN-13 потрібно 12 цифр (або 13 з правильною контрольною цифрою)."
                    } else {
                        "Не вдалося згенерувати штрих-код."
                    }
                    Text(
                        text = errorMsg,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(
                onClick = { inputText = "" },
                modifier = Modifier.weight(1f)
            ) {
                Text("Очистити")
            }

            Button(
                onClick = {
                    val bitmap = currentBitmap ?: return@Button
                    val labeled = addLabelAndPadding(bitmap, inputText.trim())
                    val fileName = "barcode_${selectedFormat.name}_${inputText.trim()}.png"
                    val saved = saveBitmapToGallery(context, labeled, fileName)
                    val message = if (saved) {
                        "Збережено в галерею (Pictures/Barcodes)"
                    } else {
                        "Помилка збереження"
                    }
                    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                },
                enabled = currentBitmap != null,
                modifier = Modifier.weight(1f)
            ) {
                Text("Зберегти")
            }
        }
    }
}

private fun generateBarcodeBitmap(
    content: String,
    format: BarcodeFormat,
    width: Int,
    height: Int
): Bitmap {
    val bitMatrix: BitMatrix = MultiFormatWriter().encode(
        content,
        format,
        width,
        height
    )
    val pixels = IntArray(width * height)
    for (y in 0 until height) {
        val offset = y * width
        for (x in 0 until width) {
            pixels[offset + x] = if (bitMatrix[x, y]) Color.BLACK else Color.WHITE
        }
    }
    return Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
        setPixels(pixels, 0, width, 0, 0, width, height)
    }
}

private fun addLabelAndPadding(barcode: Bitmap, label: String): Bitmap {
    val padding = 48
    val labelHeight = 72
    val totalWidth = barcode.width + padding * 2
    val totalHeight = barcode.height + padding * 2 + labelHeight

    val result = Bitmap.createBitmap(totalWidth, totalHeight, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(result)
    canvas.drawColor(Color.WHITE)
    canvas.drawBitmap(barcode, padding.toFloat(), padding.toFloat(), null)

    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK
        textSize = 48f
        textAlign = Paint.Align.CENTER
    }
    val textX = totalWidth / 2f
    val textY = (barcode.height + padding + 54).toFloat()
    canvas.drawText(label, textX, textY, paint)

    return result
}

private fun saveBitmapToGallery(context: Context, bitmap: Bitmap, fileName: String): Boolean {
    return runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val contentValues = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Barcodes")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues)
                ?: return false

            resolver.openOutputStream(uri)?.use { stream ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
            } ?: return false

            contentValues.clear()
            contentValues.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, contentValues, null, null)
            true
        } else {
            @Suppress("DEPRECATION")
            val dir = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
                "Barcodes"
            )
            if (!dir.exists()) dir.mkdirs()
            val file = File(dir, fileName)
            FileOutputStream(file).use { stream ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
            }
            true
        }
    }.getOrDefault(false)
}
