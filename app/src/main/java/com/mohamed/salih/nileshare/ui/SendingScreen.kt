package com.mohamed.salih.nileshare.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mohamed.salih.nileshare.R
import com.mohamed.salih.nileshare.core.FileProgress
import com.mohamed.salih.nileshare.core.TransferSession

private fun size(bytes: Long): String = when {
    bytes >= 1_073_741_824 -> String.format("%.2f GB", bytes / 1_073_741_824.0)
    bytes >= 1_048_576 -> String.format("%.1f MB", bytes / 1_048_576.0)
    bytes >= 1024 -> String.format("%.0f KB", bytes / 1024.0)
    else -> "$bytes B"
}

private fun clock(seconds: Long): String {
    if (seconds <= 0) return "—"
    val h = seconds / 3600
    val m = (seconds % 3600) / 60
    val s = seconds % 60
    return if (h > 0) String.format("%d:%02d:%02d", h, m, s) else String.format("%02d:%02d", m, s)
}

/**
 * The transfer screen from his mockup: the two phones, the ring with the real
 * percentage, the two small cards with the real speed and remaining time, the
 * full-width bar with the real byte counts, and one row per file with its own
 * real progress. Nothing on it is a placeholder: a value we do not have shows
 * a dash.
 */
@Composable
fun SendingScreen(
    session: TransferSession,
    onCancel: () -> Unit,
    onDone: () -> Unit
) {
    val p = LocalPalette.current
    val sending = session.phase == "sending"
    val total = session.bytesTotal
    val done = session.bytesDone
    val frac = if (total > 0) (done.toFloat() / total).coerceIn(0f, 1f) else 0f
    val finished = session.phase == "done"

    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    if (finished) "تم الإرسال" else "جاري الإرسال",
                    style = MaterialTheme.typography.titleLarge,
                    color = p.text
                )
                Text(
                    if (sending) "إلى ${session.peerName}" else "من ${session.peerName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = p.textDim
                )
            }
        }

        Spacer(Modifier.height(6.dp))
        // His artwork for the two phones and the plane.
        Image(
            painter = painterResource(R.drawable.send_phones),
            contentDescription = null,
            modifier = Modifier.fillMaxWidth().height(150.dp),
            contentScale = ContentScale.Fit
        )

        Spacer(Modifier.height(6.dp))
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            StatCard(
                title = "سرعة النقل",
                value = if (session.speedBps > 0) "${size(session.speedBps)}/ث" else "—",
                modifier = Modifier.weight(1f)
            )
            ProgressRing(fraction = frac, finished = finished, modifier = Modifier.size(150.dp))
            StatCard(
                title = "الوقت المتبقي",
                value = if (session.speedBps > 0 && total > done) {
                    clock((total - done) / session.speedBps)
                } else "—",
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(Modifier.height(10.dp))
        Bar(frac, Modifier.fillMaxWidth().height(10.dp))
        Spacer(Modifier.height(6.dp))
        Text(
            "تم إرسال ${size(done)} من أصل ${size(total)}",
            style = MaterialTheme.typography.bodySmall,
            color = p.textDim,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(12.dp))
        if (session.fileProgress.isNotEmpty()) {
            GlassCard(Modifier.fillMaxWidth()) {
                Text("الملفات المرسلة", style = MaterialTheme.typography.titleSmall, color = p.text)
                Spacer(Modifier.height(8.dp))
                session.fileProgress.forEach { file ->
                    FileRow(file)
                    Spacer(Modifier.height(10.dp))
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(56.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(Color(0xFFFFE3E8))
                .border(1.dp, Color(0x33E23B3B), RoundedCornerShape(28.dp))
                .clickable { if (finished) onDone() else onCancel() },
            contentAlignment = Alignment.Center
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(26.dp).clip(CircleShape).background(MockRed),
                    contentAlignment = Alignment.Center
                ) {
                    Text("✕", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    if (finished) "تم" else "إلغاء الإرسال",
                    color = MockRed,
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp
                )
            }
        }
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun StatCard(title: String, value: String, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier
            .clip(shape)
            .background(Color.White)
            .border(1.dp, p.cardBorder, shape)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(title, style = MaterialTheme.typography.labelSmall, color = p.textDim)
        Spacer(Modifier.height(4.dp))
        Text(value, style = MaterialTheme.typography.titleSmall, color = p.text, maxLines = 1)
    }
}

@Composable
private fun ProgressRing(fraction: Float, finished: Boolean, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxWidth().height(150.dp)) {
            val stroke = 14f
            val inset = stroke / 2f
            val arcSize = Size(size.width - stroke, size.height - stroke)
            drawArc(
                color = Color(0xFFE3ECFF),
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round)
            )
            if (fraction > 0f) {
                drawArc(
                    brush = Brush.sweepGradient(listOf(MockBlue, Color(0xFF2FC7A8), MockBlue)),
                    startAngle = -90f,
                    sweepAngle = 360f * fraction,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round)
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                "${(fraction * 100).toInt()}%",
                style = MaterialTheme.typography.headlineMedium,
                color = p.text,
                fontWeight = FontWeight.Bold
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (finished) "تم الإرسال" else "جاري الإرسال…",
                    style = MaterialTheme.typography.labelSmall,
                    color = p.textDim
                )
                if (finished) {
                    Spacer(Modifier.width(4.dp))
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = MockGreen, modifier = Modifier.size(14.dp))
                }
            }
        }
    }
}

@Composable
private fun Bar(fraction: Float, modifier: Modifier = Modifier) {
    Box(modifier.clip(RoundedCornerShape(50)).background(Color(0xFFE3ECFF))) {
        Box(
            Modifier
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .height(10.dp)
                .clip(RoundedCornerShape(50))
                .background(Brush.horizontalGradient(listOf(MockBlue, Color(0xFF2FC7A8))))
        )
    }
}

@Composable
private fun FileRow(file: FileProgress) {
    val p = LocalPalette.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFFEAF1FF)),
            contentAlignment = Alignment.Center
        ) {
            Text(file.name.substringAfterLast('.', "?").uppercase().take(3), color = MockBlue, fontSize = 10.sp)
        }
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(file.name, style = MaterialTheme.typography.bodySmall, color = p.text, maxLines = 1)
            Text(size(file.size), style = MaterialTheme.typography.labelSmall, color = p.textDim)
        }
        Spacer(Modifier.width(8.dp))
        Box(Modifier.width(70.dp)) { Bar(file.fraction, Modifier.fillMaxWidth().height(7.dp)) }
        Spacer(Modifier.width(8.dp))
        Text("${(file.fraction * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = p.textDim)
        Spacer(Modifier.width(6.dp))
        if (file.complete) {
            Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = MockGreen, modifier = Modifier.size(18.dp))
        } else {
            Text("…", style = MaterialTheme.typography.labelSmall, color = MockBlue)
        }
    }
}

/** Two tilted phones with a paper plane between them, drawn cheaply. */
@Composable
private fun PhonesIllustration() {
    Canvas(Modifier.fillMaxWidth().height(120.dp)) {
        val w = size.width
        val h = size.height
        val phoneW = w * 0.17f
        val phoneH = h * 0.72f
        // Left phone.
        drawRoundRect(
            brush = Brush.verticalGradient(listOf(MockBlue, MockBlueLight)),
            topLeft = Offset(w * 0.12f, h * 0.12f),
            size = Size(phoneW, phoneH),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(18f, 18f)
        )
        // Right phone, tilted back.
        drawRoundRect(
            brush = Brush.verticalGradient(listOf(MockBlueLight, MockBlue)),
            topLeft = Offset(w * 0.71f, h * 0.12f),
            size = Size(phoneW, phoneH),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(18f, 18f)
        )
        // The plane flying across.
        val plane = Path().apply {
            moveTo(w * 0.40f, h * 0.46f)
            lineTo(w * 0.60f, h * 0.30f)
            lineTo(w * 0.54f, h * 0.52f)
            close()
        }
        drawPath(plane, Color(0xFF4C8DFF))
        // A soft ground ellipse under each phone.
        drawOval(
            color = MockBlue.copy(alpha = 0.10f),
            topLeft = Offset(w * 0.06f, h * 0.86f),
            size = Size(w * 0.26f, h * 0.12f)
        )
        drawOval(
            color = MockBlue.copy(alpha = 0.10f),
            topLeft = Offset(w * 0.68f, h * 0.86f),
            size = Size(w * 0.26f, h * 0.12f)
        )
    }
}
