package com.mohamed.salih.nileshare.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeWriter
import java.util.concurrent.Executors

/** What the host encodes into its QR code: everything the guest needs to join. */
private const val PREFIX = "zshare://hotspot?"

data class QrJoin(val ssid: String, val pass: String, val ip: String, val port: Int)

fun qrPayload(ssid: String, pass: String, ip: String, port: Int): String =
    PREFIX + "ssid=" + java.net.URLEncoder.encode(ssid, "UTF-8") +
        "&pass=" + java.net.URLEncoder.encode(pass, "UTF-8") +
        "&ip=" + java.net.URLEncoder.encode(ip, "UTF-8") +
        "&port=" + port

/** Returns what the guest needs to join, or null when the text is not ours. */
fun parseQrPayload(text: String): QrJoin? {
    val body = text.trim().removePrefix(PREFIX)
    if (!text.trim().startsWith(PREFIX)) return null
    var ssid = ""
    var pass = ""
    var ip = ""
    var port = 8988
    body.split('&').forEach { part ->
        val idx = part.indexOf('=')
        if (idx <= 0) return@forEach
        val key = part.substring(0, idx)
        val value = java.net.URLDecoder.decode(part.substring(idx + 1), "UTF-8")
        when (key) {
            "ssid" -> ssid = value
            "pass" -> pass = value
            "ip" -> ip = value
            "port" -> port = value.toIntOrNull() ?: 8988
        }
    }
    return if (ssid.isBlank()) null else QrJoin(ssid, pass, ip, port)
}

private fun qrBitmap(text: String, sizePx: Int): Bitmap? = try {
    val hints = mapOf(
        EncodeHintType.MARGIN to 1,
        EncodeHintType.CHARACTER_SET to "UTF-8"
    )
    val matrix = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
    val bmp = Bitmap.createBitmap(matrix.width, matrix.height, Bitmap.Config.ARGB_8888)
    for (y in 0 until matrix.height) {
        for (x in 0 until matrix.width) {
            bmp.setPixel(x, y, if (matrix[x, y]) android.graphics.Color.BLACK else android.graphics.Color.WHITE)
        }
    }
    bmp
} catch (e: Exception) {
    null
}

/** Draws the join code so the other phone can scan it instead of typing a random password. */
@Composable
fun QrImage(text: String, sizeDp: Int = 220) {
    val bmp = remember(text) { qrBitmap(text, 640) }
    if (bmp == null) {
        Text("مش قادر أرسم الكود", style = MaterialTheme.typography.bodySmall)
        return
    }
    Image(
        bitmap = bmp.asImageBitmap(),
        contentDescription = "QR",
        modifier = Modifier.size(sizeDp.dp)
    )
}

private class QrAnalyzer(private val onFound: (String) -> Unit) : ImageAnalysis.Analyzer {

    private val reader = MultiFormatReader().apply {
        setHints(
            mapOf(
                DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
                DecodeHintType.TRY_HARDER to true
            )
        )
    }

    @Volatile
    private var done = false

    @SuppressLint("UnsafeOptInUsageError")
    override fun analyze(image: ImageProxy) {
        if (done) {
            image.close()
            return
        }
        try {
            val plane = image.planes[0]
            val buffer = plane.buffer
            val width = image.width
            val height = image.height
            val rowStride = plane.rowStride
            val data = ByteArray(width * height)
            if (rowStride == width) {
                buffer.get(data, 0, minOf(buffer.remaining(), data.size))
            } else {
                val row = ByteArray(rowStride)
                var out = 0
                var y = 0
                while (y < height && buffer.remaining() > 0) {
                    val len = minOf(rowStride, buffer.remaining())
                    buffer.get(row, 0, len)
                    val copy = minOf(width, len, data.size - out)
                    if (copy <= 0) break
                    System.arraycopy(row, 0, data, out, copy)
                    out += copy
                    y++
                }
            }
            val source = PlanarYUVLuminanceSource(data, width, height, 0, 0, width, height, false)
            val result = reader.decodeWithState(BinaryBitmap(HybridBinarizer(source)))
            val text = result?.text
            if (!text.isNullOrBlank()) {
                done = true
                onFound(text)
            }
        } catch (e: Exception) {
            // no code in this frame
        } finally {
            reader.reset()
            image.close()
        }
    }
}

/** Camera preview that watches for our join code and reports the first one it reads. */
@Composable
fun QrScanner(onResult: (String) -> Unit, onCancel: () -> Unit) {
    val ctx = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var granted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    LaunchedEffect(Unit) {
        if (!granted) launcher.launch(Manifest.permission.CAMERA)
    }

    if (!granted) {
        Column(
            Modifier.fillMaxWidth().padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                "عشان تمسح كود الجهاز التاني محتاج الكاميرا. مش بنصور ولا بنحفظ أي صورة — الكاميرا بتقرا الكود بس.",
                style = MaterialTheme.typography.bodySmall
            )
            Spacer(Modifier.height(10.dp))
            Button(onClick = { launcher.launch(Manifest.permission.CAMERA) }) { Text("اسمح بالكاميرا") }
            TextButton(onClick = onCancel) { Text("إلغاء") }
        }
        return
    }

    val executor = remember { Executors.newSingleThreadExecutor() }
    Box(Modifier.fillMaxWidth().height(260.dp)) {
        AndroidView(
            modifier = Modifier.fillMaxWidth().height(260.dp),
            factory = { c ->
                val preview = PreviewView(c)
                val future = try {
                    ProcessCameraProvider.getInstance(c)
                } catch (e: Throwable) {
                    return@AndroidView preview
                }
                future.addListener({
                    try {
                        val provider = future.get()
                        val analysis = ImageAnalysis.Builder()
                            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                            .build()
                        analysis.setAnalyzer(executor, QrAnalyzer { text -> onResult(text) })
                        val previewUseCase = Preview.Builder().build().also {
                            it.setSurfaceProvider(preview.surfaceProvider)
                        }
                        provider.unbindAll()
                        provider.bindToLifecycle(
                            lifecycleOwner,
                            CameraSelector.DEFAULT_BACK_CAMERA,
                            previewUseCase,
                            analysis
                        )
                    } catch (e: Throwable) {
                        // The preview stays blank and the buttons below still work;
                        // some ROMs refuse to hand out a camera provider at all.
                    }
                }, ContextCompat.getMainExecutor(c))
                preview
            }
        )
    }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(8.dp))
        Text("وجّه الكاميرا على كود الجهاز التاني", style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(6.dp))
        TextButton(onClick = onCancel) { Text("إلغاء") }
    }
}
