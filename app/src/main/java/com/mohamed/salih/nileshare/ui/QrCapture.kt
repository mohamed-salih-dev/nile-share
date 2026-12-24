package com.mohamed.salih.nileshare.ui

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import java.io.File

/** Reads a QR code out of a still picture. No camera API of ours involved. */
fun decodeQrBitmap(bmp: Bitmap): String? = try {
    val pixels = IntArray(bmp.width * bmp.height)
    bmp.getPixels(pixels, 0, bmp.width, 0, 0, bmp.width, bmp.height)
    val source = RGBLuminanceSource(bmp.width, bmp.height, pixels)
    val reader = MultiFormatReader().apply {
        setHints(
            mapOf(
                DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
                DecodeHintType.TRY_HARDER to true
            )
        )
    }
    reader.decodeWithState(BinaryBitmap(HybridBinarizer(source)))?.text
} catch (e: Throwable) {
    null
}

/**
 * Fallback that does not use the in-app camera at all: the phone's own camera
 * app takes the picture and we read the code out of it. This exists because the
 * in-app preview refuses to open on some ROMs.
 */
@Composable
fun QrPhotoButton(onResult: (String) -> Unit, onError: (String) -> Unit) {
    val ctx = LocalContext.current
    var pending by remember { mutableStateOf<android.net.Uri?>(null) }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        val uri = pending
        if (res.resultCode != Activity.RESULT_OK || uri == null) {
            onError("الكاميرا اتقفلت من غير ما تصوّر — جرّب تاني")
            return@rememberLauncherForActivityResult
        }
        try {
            @Suppress("DEPRECATION")
            val bmp = MediaStore.Images.Media.getBitmap(ctx.contentResolver, uri)
            val text = decodeQrBitmap(bmp)
            if (text.isNullOrBlank()) {
                onError("مفيش كود واضح في الصورة — قرّب الكاميرا من الكود وجرّب تاني")
            } else {
                onResult(text)
            }
        } catch (e: Throwable) {
            onError("مش قادر أقرا الصورة: ${e.message ?: "خطأ"}")
        }
    }

    Button(
        onClick = {
            try {
                val dir = File(ctx.cacheDir, "qr").apply { mkdirs() }
                val file = File(dir, "code.jpg")
                val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".fileprovider", file)
                pending = uri
                val intent = Intent(MediaStore.ACTION_IMAGE_CAPTURE).apply {
                    putExtra(MediaStore.EXTRA_OUTPUT, uri)
                    addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
                }
                launcher.launch(intent)
            } catch (e: Throwable) {
                onError("مفيش كاميرا متاحة على الجهاز")
            }
        },
        modifier = Modifier
    ) {
        Text("صوّر الكود بكاميرا الجهاز", color = Color.White)
    }
}
