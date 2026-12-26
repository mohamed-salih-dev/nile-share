package com.mohamed.salih.nileshare.ui

import android.text.format.DateUtils
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.graphics.Path
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import kotlin.math.sqrt
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mohamed.salih.nileshare.R
import com.mohamed.salih.nileshare.core.DeviceInfo
import com.mohamed.salih.nileshare.core.HistoryEntry
import com.mohamed.salih.nileshare.core.Prefs

private val purple = Color(0xFF7C3AED)
private val green = Color(0xFF22C55E)
private val orange = Color(0xFFF97316)
private val blue = Color(0xFF2563EB)
private val teal = Color(0xFF14B8A6)

@Composable
fun HomeScreen(
    prefs: Prefs,
    device: DeviceInfo,
    onOpen: (String) -> Unit,
    onMenu: () -> Unit,
    onBell: () -> Unit,
    onSettings: () -> Unit
) {
    HomeContent(onOpen = onOpen, onMenu = onMenu, onBell = onBell)
}

/** The layout on its own: no Context, no prefs, so it can be rendered in a test. */
@Composable
fun HomeContent(
    onOpen: (String) -> Unit,
    onMenu: () -> Unit,
    onBell: () -> Unit
) {
    val p = LocalPalette.current
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CircleIcon("☰", onMenu)
            Spacer(Modifier.weight(1f))
            Box(contentAlignment = Alignment.Center) {
                CircleIcon("", onBell)
                BellGlyph()
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 3.dp, y = 1.dp)
                        .size(9.dp)
                        .clip(CircleShape)
                        .background(MockRed)
                )
            }
        }

        HomeHero()

        Text(
            "مشاركة ملفات",
            style = MaterialTheme.typography.headlineLarge,
            color = MockInk,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center
        )
        Text(
            "شارك بسهولة.. بسرعة وأمان",
            style = MaterialTheme.typography.bodySmall,
            color = MockMuted,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(10.dp))
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            BigCard(
                title = "استلام",
                lines = listOf("استقبل الملفات", "من جهاز آخر"),
                gradient = listOf(Color(0xFFE7D9FF), Color(0xFFC0B2FD), Color(0xFF7A66FE)),
                arrow = Color(0xFF7A66F0),
                modifier = Modifier.weight(1f),
                drawer = true
            ) { onOpen("receive") }
            BigCard(
                title = "إرسال",
                lines = listOf("أرسل ملفاتك", "إلى جهاز آخر"),
                gradient = listOf(Color(0xFFEBF2FC), Color(0xFFB0D0FB), Color(0xFF5FA2EE)),
                arrow = Color(0xFF2F80EC),
                modifier = Modifier.weight(1f),
                drawer = false
            ) { onOpen("send:image") }
        }

        Spacer(Modifier.height(10.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(Color.White)
                .clickable { onOpen("received") }
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FolderBadge()
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("ملفاتي المستلمة", style = MaterialTheme.typography.titleSmall, color = MockInk, fontWeight = FontWeight.Black)
                Text("عرض الملفات المحفوظة", style = MaterialTheme.typography.labelSmall, color = MockMuted)
            }
            Text("›", color = MockMuted, fontSize = 20.sp)
        }

        Spacer(Modifier.height(6.dp))
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ShieldBadge()
            Spacer(Modifier.width(10.dp))
            Column {
                Text("آمن وسريع", style = MaterialTheme.typography.bodySmall, color = MockInk, fontWeight = FontWeight.Black)
                Text("مشاركة مباشرة بدون إنترنت", style = MaterialTheme.typography.labelSmall, color = MockMuted)
            }
        }

        Spacer(Modifier.height(14.dp))
    }
}

@Composable
private fun CircleIcon(glyph: String, onClick: () -> Unit) {
    val p = LocalPalette.current
    Box(
        Modifier.size(44.dp).clip(CircleShape).background(Color.White)
            .border(1.dp, p.cardBorder, CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Text(glyph, color = MockInk, fontSize = 18.sp) }
}

@Composable
private fun BellGlyph() {
    Canvas(Modifier.size(22.dp)) {
        val w = size.width
        val body = Path().apply {
            moveTo(w * 0.50f, w * 0.04f)
            cubicTo(w * 0.78f, w * 0.06f, w * 0.80f, w * 0.34f, w * 0.82f, w * 0.56f)
            lineTo(w * 0.92f, w * 0.72f)
            lineTo(w * 0.08f, w * 0.72f)
            lineTo(w * 0.18f, w * 0.56f)
            cubicTo(w * 0.20f, w * 0.34f, w * 0.22f, w * 0.06f, w * 0.50f, w * 0.04f)
            close()
        }
        drawPath(body, MockInk)
        drawCircle(MockInk, radius = w * 0.11f, center = Offset(w * 0.50f, w * 0.86f))
    }
}

@Composable
private fun HomeHero() {
    Canvas(Modifier.fillMaxWidth().height(202.dp)) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val panel = androidx.compose.ui.geometry.RoundRect(
            w * 0.025f, h * 0.015f, w * 0.975f, h * 0.985f,
            androidx.compose.ui.geometry.CornerRadius(h * 0.30f, h * 0.30f)
        )
        drawPath(
            Path().apply { addRoundRect(panel) },
            Brush.verticalGradient(
                listOf(Color(0xFFF3F5FE), Color(0xFFD4DCFC), Color(0xFFE2E6FE))
            )
        )
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Color(0x99FFFFFF), Color(0x00FFFFFF)),
                center = Offset(cx, h * 0.36f), radius = h * 0.60f
            ),
            radius = h * 0.60f, center = Offset(cx, h * 0.36f)
        )
        drawOval(
            color = Color(0x3DFFFFFF),
            topLeft = Offset(w * 0.31f, h * 0.875f), size = Size(w * 0.38f, h * 0.065f)
        )

        fun phone(px: Float, tilt: Float, envelope: Boolean) {
            val pw = w * 0.145f
            val ph = h * 0.64f
            val y = h * 0.145f
            rotate(tilt, pivot = Offset(px + pw / 2f, y + ph / 2f)) {
                drawOval(
                    color = Color(0x33203A8F),
                    topLeft = Offset(px - pw * 0.12f, y + ph * 0.94f),
                    size = Size(pw * 1.24f, h * 0.06f)
                )
                drawRoundRect(
                    brush = Brush.linearGradient(
                        listOf(Color(0xFF2E4079), Color(0xFF0C1A48))
                    ),
                    topLeft = Offset(px, y), size = Size(pw, ph),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(pw * 0.23f, pw * 0.23f)
                )
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        listOf(Color(0xFFC6E2FF), Color(0xFF7CB2FB), Color(0xFF4F8CF2))
                    ),
                    topLeft = Offset(px + pw * 0.075f, y + ph * 0.05f),
                    size = Size(pw * 0.85f, ph * 0.90f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(pw * 0.17f, pw * 0.17f)
                )
                if (envelope) {
                    val ex = px + pw * 0.19f
                    val ey = y + ph * 0.28f
                    val ew = pw * 0.62f
                    val eh = ph * 0.26f
                    drawRoundRect(
                        color = Color(0x47FFFFFF),
                        topLeft = Offset(ex, ey), size = Size(ew, eh),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(8f, 8f)
                    )
                    val flap = Path().apply {
                        moveTo(ex, ey)
                        lineTo(ex + ew / 2f, ey + eh * 0.64f)
                        lineTo(ex + ew, ey)
                    }
                    drawPath(flap, Color(0x7AFFFFFF), style = Stroke(width = 7f))
                }
                rotate(-28f, pivot = Offset(px + pw / 2f, y + ph / 2f)) {
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            listOf(Color(0x66FFFFFF), Color(0x00FFFFFF))
                        ),
                        topLeft = Offset(px + pw * 0.15f, y - ph * 0.06f),
                        size = Size(pw * 0.22f, ph * 1.12f),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(10f, 10f)
                    )
                }
                drawRoundRect(
                    color = Color(0xFF0C1A48),
                    topLeft = Offset(px + pw * 0.33f, y + ph * 0.05f),
                    size = Size(pw * 0.34f, ph * 0.032f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(8f, 8f)
                )
            }
        }
        phone(w * 0.170f, 8f, envelope = true)
        phone(w * 0.685f, -8f, envelope = false)

        // The white ribbon from one phone to the other.
        val trail = Path().apply {
            moveTo(w * 0.255f, h * 0.480f)
            cubicTo(w * 0.36f, h * 0.610f, w * 0.62f, h * 0.610f, w * 0.730f, h * 0.470f)
        }
        drawPath(trail, Color(0x33FFFFFF), style = Stroke(width = 68f, cap = androidx.compose.ui.graphics.StrokeCap.Round))
        drawPath(trail, Color(0x66FFFFFF), style = Stroke(width = 38f, cap = androidx.compose.ui.graphics.StrokeCap.Round))
        drawPath(trail, Color(0xFFFFFFFF), style = Stroke(width = 15f, cap = androidx.compose.ui.graphics.StrokeCap.Round))

        // The folded paper plane, nose to the right.
        val px = w * 0.392f
        val py = h * 0.290f
        val s = w * 0.190f
        drawOval(
            color = Color(0x1F1B3F9E),
            topLeft = Offset(px + s * 0.02f, py + s * 0.86f),
            size = Size(s * 1.02f, s * 0.18f)
        )
        val upper = Path().apply {
            moveTo(px, py)
            lineTo(px + s * 1.00f, py + s * 0.34f)
            lineTo(px + s * 0.47f, py + s * 0.53f)
            close()
        }
        drawPath(
            upper,
            Brush.linearGradient(
                listOf(Color(0xFF7FC2FF), Color(0xFF2E8BFF)),
                start = Offset(px, py), end = Offset(px + s, py + s * 0.5f)
            )
        )
        val lower = Path().apply {
            moveTo(px + s * 0.03f, py + s * 0.05f)
            lineTo(px + s * 0.47f, py + s * 0.53f)
            lineTo(px + s * 0.27f, py + s * 0.93f)
            close()
        }
        drawPath(
            lower,
            Brush.linearGradient(
                listOf(Color(0xFF1D66DF), Color(0xFF093A8C)),
                start = Offset(px, py), end = Offset(px + s * 0.5f, py + s * 0.9f)
            )
        )
        drawPath(
            Path().apply {
                moveTo(px + s * 0.03f, py + s * 0.05f)
                lineTo(px + s * 0.47f, py + s * 0.53f)
            },
            Color(0x66FFFFFF), style = Stroke(width = 3f)
        )

        fun tile(
            x: Float, y: Float, side: Float,
            glyph: androidx.compose.ui.graphics.drawscope.DrawScope.(Float, Float, Float) -> Unit
        ) {
            drawRoundRect(
                color = Color(0x1F1B2B6B),
                topLeft = Offset(x + side * 0.03f, y + side * 0.09f),
                size = Size(side, side),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(side * 0.28f, side * 0.28f)
            )
            drawRoundRect(
                brush = Brush.verticalGradient(listOf(Color.White, Color(0xFFF3F5FF))),
                topLeft = Offset(x, y), size = Size(side, side),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(side * 0.28f, side * 0.28f)
            )
            glyph(x, y, side)
        }

        // green picture
        tile(w * 0.300f, h * 0.095f, w * 0.086f) { gx, gy, gs ->
            drawRoundRect(
                brush = Brush.linearGradient(listOf(Color(0xFF43C08A), Color(0xFF1E9E6B))),
                topLeft = Offset(gx + gs * 0.24f, gy + gs * 0.26f),
                size = Size(gs * 0.52f, gs * 0.48f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(gs * 0.10f, gs * 0.10f)
            )
            drawCircle(Color.White, radius = gs * 0.055f, center = Offset(gx + gs * 0.62f, gy + gs * 0.38f))
            drawPath(
                Path().apply {
                    moveTo(gx + gs * 0.28f, gy + gs * 0.66f)
                    lineTo(gx + gs * 0.42f, gy + gs * 0.46f)
                    lineTo(gx + gs * 0.56f, gy + gs * 0.66f)
                    close()
                },
                Color.White
            )
        }
        // purple play
        tile(w * 0.487f, h * 0.035f, w * 0.092f) { gx, gy, gs ->
            drawRoundRect(
                brush = Brush.linearGradient(listOf(Color(0xFFA46BF7), Color(0xFF7C3FE0))),
                topLeft = Offset(gx + gs * 0.23f, gy + gs * 0.23f),
                size = Size(gs * 0.54f, gs * 0.54f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(gs * 0.13f, gs * 0.13f)
            )
            drawPath(
                Path().apply {
                    moveTo(gx + gs * 0.44f, gy + gs * 0.35f)
                    lineTo(gx + gs * 0.63f, gy + gs * 0.50f)
                    lineTo(gx + gs * 0.44f, gy + gs * 0.65f)
                    close()
                },
                Color.White
            )
        }
        // purple music note
        tile(w * 0.612f, h * 0.100f, w * 0.080f) { gx, gy, gs ->
            drawRoundRect(
                brush = Brush.linearGradient(listOf(Color(0xFF9A6BF5), Color(0xFF7A45E0))),
                topLeft = Offset(gx + gs * 0.25f, gy + gs * 0.25f),
                size = Size(gs * 0.50f, gs * 0.50f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(gs * 0.12f, gs * 0.12f)
            )
            drawCircle(Color.White, radius = gs * 0.058f, center = Offset(gx + gs * 0.42f, gy + gs * 0.62f))
            drawRect(Color.White, topLeft = Offset(gx + gs * 0.465f, gy + gs * 0.38f), size = Size(gs * 0.035f, gs * 0.25f))
            drawRect(Color.White, topLeft = Offset(gx + gs * 0.465f, gy + gs * 0.38f), size = Size(gs * 0.11f, gs * 0.03f))
        }
        // blue document, sitting on the right phone like his paper
        tile(w * 0.682f, h * 0.520f, w * 0.080f) { gx, gy, gs ->
            drawRoundRect(
                brush = Brush.linearGradient(listOf(Color(0xFF6AA8FF), Color(0xFF2C6BE8))),
                topLeft = Offset(gx + gs * 0.27f, gy + gs * 0.22f),
                size = Size(gs * 0.46f, gs * 0.56f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(gs * 0.09f, gs * 0.09f)
            )
            for (i in 0..2) {
                drawRoundRect(
                    color = Color(0xCCFFFFFF),
                    topLeft = Offset(gx + gs * 0.34f, gy + gs * (0.36f + i * 0.11f)),
                    size = Size(gs * 0.32f, gs * 0.035f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(4f, 4f)
                )
            }
        }
    }
}

@Composable
private fun BigCard(
    title: String,
    lines: List<String>,
    gradient: List<Color>,
    arrow: Color,
    modifier: Modifier = Modifier,
    drawer: Boolean,
    onClick: () -> Unit
) {
    val ink = Color(0xFF0F1468)
    val shape = RoundedCornerShape(28.dp)
    Column(
        modifier
            .shadow(14.dp, shape, ambientColor = Color(0x33203A8F), spotColor = Color(0x33203A8F))
            .clip(shape)
            .background(Brush.verticalGradient(gradient))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (drawer) DrawerIcon() else FolderIcon()
        Spacer(Modifier.height(6.dp))
        Text(title, style = MaterialTheme.typography.titleLarge, color = ink, fontWeight = FontWeight.Black)
        lines.forEach {
            Text(it, style = MaterialTheme.typography.labelSmall, color = ink.copy(alpha = 0.82f), fontWeight = FontWeight.Medium)
        }
        Spacer(Modifier.height(10.dp))
        Box(
            Modifier.size(34.dp).clip(CircleShape).background(arrow),
            contentAlignment = Alignment.Center
        ) { Text("›", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold) }
    }
}

/** The glossy purple drawer with the white down arrow, as in his panel. */
@Composable
private fun DrawerIcon() {
    Canvas(Modifier.size(84.dp)) {
        val w = size.width
        // soft shadow under the whole object
        drawOval(
            color = Color(0x26202F7A),
            topLeft = Offset(w * 0.08f, w * 0.845f), size = Size(w * 0.84f, w * 0.13f)
        )
        // top face, seen slightly from above
        val top = Path().apply {
            moveTo(w * 0.185f, w * 0.40f)
            lineTo(w * 0.245f, w * 0.235f)
            lineTo(w * 0.755f, w * 0.235f)
            lineTo(w * 0.815f, w * 0.40f)
            close()
        }
        drawPath(
            top,
            Brush.verticalGradient(listOf(Color(0xFFDDD7FF), Color(0xFFC2B6FE)))
        )
        // the edge where the top face meets the front face
        drawRect(
            color = Color(0x66FFFFFF),
            topLeft = Offset(w * 0.185f, w * 0.398f), size = Size(w * 0.63f, w * 0.014f)
        )
        // front face
        drawRoundRect(
            brush = Brush.verticalGradient(listOf(Color(0xFF8878F6), Color(0xFF5847E0))),
            topLeft = Offset(w * 0.185f, w * 0.40f), size = Size(w * 0.63f, w * 0.43f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.045f, w * 0.045f)
        )
        // lighter front panel
        drawRoundRect(
            brush = Brush.verticalGradient(listOf(Color(0xFFB3A8FD), Color(0xFF9485F8))),
            topLeft = Offset(w * 0.235f, w * 0.455f), size = Size(w * 0.53f, w * 0.285f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.035f, w * 0.035f)
        )
        // the white down arrow, on the front panel
        val arrow = Path().apply {
            moveTo(w * 0.50f, w * 0.475f)
            lineTo(w * 0.50f, w * 0.625f)
            moveTo(w * 0.405f, w * 0.555f)
            lineTo(w * 0.50f, w * 0.665f)
            lineTo(w * 0.595f, w * 0.555f)
        }
        drawPath(
            arrow, Color.White,
            style = Stroke(
                width = w * 0.082f,
                cap = androidx.compose.ui.graphics.StrokeCap.Round,
                join = androidx.compose.ui.graphics.StrokeJoin.Round
            )
        )
        // handle slot under the arrow
        drawRoundRect(
            color = Color(0xFF6A58EC),
            topLeft = Offset(w * 0.345f, w * 0.705f), size = Size(w * 0.31f, w * 0.032f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.016f, w * 0.016f)
        )
        // the orange strip along the very bottom edge
        drawRoundRect(
            color = Color(0xFFF6A62F),
            topLeft = Offset(w * 0.205f, w * 0.795f), size = Size(w * 0.59f, w * 0.042f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.021f, w * 0.021f)
        )
    }
}

@Composable
private fun FolderIcon() {
    Canvas(Modifier.size(84.dp)) {
        val w = size.width
        drawOval(
            color = Color(0x26202F7A),
            topLeft = Offset(w * 0.06f, w * 0.855f), size = Size(w * 0.88f, w * 0.12f)
        )
        // the darker back panel
        drawRoundRect(
            brush = Brush.verticalGradient(listOf(Color(0xFF2A6BE0), Color(0xFF1147B4))),
            topLeft = Offset(w * 0.075f, w * 0.28f), size = Size(w * 0.85f, w * 0.56f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.075f, w * 0.075f)
        )
        // the blue up arrow, rising from behind the papers
        val arrow = Path().apply {
            moveTo(w * 0.50f, w * 0.02f)
            lineTo(w * 0.690f, w * 0.235f)
            lineTo(w * 0.570f, w * 0.235f)
            lineTo(w * 0.570f, w * 0.56f)
            lineTo(w * 0.430f, w * 0.56f)
            lineTo(w * 0.430f, w * 0.235f)
            lineTo(w * 0.310f, w * 0.235f)
            close()
        }
        drawPath(
            arrow,
            Brush.verticalGradient(
                listOf(Color(0xFF5CAEFF), Color(0xFF1B5FD8)),
                startY = w * 0.04f, endY = w * 0.52f
            )
        )
        // the papers, and the orange sheet between them
        drawRoundRect(
            color = Color(0xFFF6FAFF),
            topLeft = Offset(w * 0.235f, w * 0.315f), size = Size(w * 0.29f, w * 0.24f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.03f, w * 0.03f)
        )
        drawRoundRect(
            color = Color(0xFFF7B94A),
            topLeft = Offset(w * 0.315f, w * 0.295f), size = Size(w * 0.31f, w * 0.25f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.03f, w * 0.03f)
        )
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(w * 0.435f, w * 0.335f), size = Size(w * 0.30f, w * 0.22f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.03f, w * 0.03f)
        )
        // the shorter, lighter front flap
        drawRoundRect(
            brush = Brush.verticalGradient(listOf(Color(0xFF6CBAFF), Color(0xFF1C67DC))),
            topLeft = Offset(w * 0.055f, w * 0.545f), size = Size(w * 0.89f, w * 0.325f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.075f, w * 0.075f)
        )
        drawRoundRect(
            color = Color(0x59FFFFFF),
            topLeft = Offset(w * 0.11f, w * 0.575f), size = Size(w * 0.32f, w * 0.042f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.021f, w * 0.021f)
        )
    }
}

@Composable
private fun FolderBadge() {
    Box(
        Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFFE8F0FF)),
        contentAlignment = Alignment.Center
    ) { FolderIcon() }
}

@Composable
private fun ShieldBadge() {
    Canvas(Modifier.size(30.dp)) {
        val w = size.width
        val p = Path().apply {
            moveTo(w * 0.5f, 0f)
            lineTo(w, w * 0.22f)
            lineTo(w * 0.86f, w * 0.70f)
            lineTo(w * 0.5f, w)
            lineTo(w * 0.14f, w * 0.70f)
            lineTo(0f, w * 0.22f)
            close()
        }
        drawPath(p, MockGreen)
        val tick = Path().apply {
            moveTo(w * 0.30f, w * 0.48f)
            lineTo(w * 0.45f, w * 0.64f)
            lineTo(w * 0.72f, w * 0.34f)
        }
        drawPath(tick, Color.White, style = Stroke(width = 4f))
    }
}

/** The layered wave that closes his mockup. */
@Composable
private fun WaveArt() {
    Canvas(Modifier.fillMaxWidth().height(130.dp)) {
        val w = size.width
        val h = size.height
        fun wave(topFraction: Float, color: Color) {
            val p = Path().apply {
                moveTo(0f, h * topFraction)
                cubicTo(w * 0.25f, h * (topFraction - 0.25f), w * 0.62f, h * (topFraction + 0.30f), w, h * (topFraction - 0.10f))
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            drawPath(p, color)
        }
        wave(0.42f, MockWave.copy(alpha = 0.30f))
        wave(0.62f, MockWave.copy(alpha = 0.70f))
    }
}

private data class TileSpec(
    val label: String,
    val target: String,
    val color: Color,
    val icon: Int
)

private val tiles = listOf(
    TileSpec("إرسال الصور", "send:image", Color(0xFF8B2FE0), R.drawable.ic_photo),
    TileSpec("إرسال الفيديوهات", "send:video", Color(0xFF00C853), R.drawable.ic_video),
    TileSpec("إرسال التطبيقات APK", "send:apk", Color(0xFFFF8A00), R.drawable.ic_apps),
    TileSpec("إرسال المستندات", "send:docs", Color(0xFF0A3DFF), R.drawable.ic_text),
    TileSpec("الملفات الصوتية", "send:audio", Color(0xFF00C2A8), R.drawable.ic_audio),
    TileSpec("استقبال الملفات", "receive", Color(0xFFD81B9A), R.drawable.ic_folder),
    TileSpec("مشاركة الروابط", "send:docs", Color(0xFF1565FF), R.drawable.ic_link),
    TileSpec("مع الأصدقاء", "menu", Color(0xFF16A34A), R.drawable.ic_friends)
)

@Composable
private fun CategoryTiles(onOpen: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        tiles.chunked(4).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { tile ->
                    Column(
                        Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(22.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(tile.color, tile.color.copy(alpha = 0.55f))
                                )
                            )
                            .border(1.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(22.dp))
                            .clickable { onOpen(tile.target) }
                            .padding(vertical = 14.dp, horizontal = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            painterResource(tile.icon),
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(26.dp)
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            tile.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            textAlign = TextAlign.Center,
                            lineHeight = 14.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Header(onMenu: () -> Unit, onBell: () -> Unit, onSettings: () -> Unit) {
    val p = LocalPalette.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(p.card)
                .border(1.dp, p.cardBorder, CircleShape)
                .clickable(onClick = onMenu),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Filled.Menu, contentDescription = stringResource(R.string.menu_title), tint = p.text)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.ExtraBold,
                color = p.text
            )
            Text(stringResource(R.string.tagline), style = MaterialTheme.typography.bodySmall, color = p.textDim)
        }
        Spacer(Modifier.width(8.dp))
        Box(
            Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(p.card)
                .border(1.dp, p.cardBorder, CircleShape)
                .clickable(onClick = onSettings),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Filled.Settings, contentDescription = stringResource(R.string.tab_settings), tint = p.accent)
        }
        Spacer(Modifier.width(8.dp))
        Box(
            Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(p.card)
                .border(1.dp, p.cardBorder, CircleShape)
                .clickable(onClick = onBell),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Filled.Notifications, contentDescription = stringResource(R.string.notif_title), tint = p.accent)
        }
    }
}

@Composable
private fun DeviceCard(device: DeviceInfo) {
    val p = LocalPalette.current
    GlassCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(device.model, style = MaterialTheme.typography.titleMedium, color = p.text, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(painterResource(R.drawable.ic_apps), null, tint = p.accent, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(device.android, style = MaterialTheme.typography.bodySmall, color = p.textDim)
                }
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(painterResource(R.drawable.ic_wifi), null, tint = p.accent, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        device.carrier ?: stringResource(R.string.no_sim),
                        style = MaterialTheme.typography.bodySmall,
                        color = p.textDim
                    )
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(painterResource(R.drawable.ic_battery), null, tint = p.accent2, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        device.battery?.let { "$it%" } ?: "—",
                        style = MaterialTheme.typography.titleMedium,
                        color = p.text
                    )
                }
                Spacer(Modifier.height(8.dp))
                val label = when (device.netKind) {
                    "wifi" -> stringResource(R.string.net_wifi)
                    "data" -> stringResource(R.string.net_data)
                    "online" -> stringResource(R.string.net_online)
                    else -> stringResource(R.string.net_offline)
                }
                Box(
                    Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(p.accent2.copy(alpha = 0.16f))
                        .border(1.dp, p.accent2.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(label, style = MaterialTheme.typography.labelSmall, color = p.accent2)
                }
            }
        }
    }
}

@Composable
private fun SendHero(onOpen: (String) -> Unit) {
    val p = LocalPalette.current
    Box(Modifier.fillMaxWidth().height(230.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val c = Offset(size.width / 2f, size.height / 2f)
            val r = size.minDimension * 0.30f
            val globe = r * 2.05f

            // Glowing wireframe globe: the reference's artwork, drawn as vectors.
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(p.accent.copy(alpha = 0.22f), Color.Transparent),
                    center = c,
                    radius = globe * 1.25f
                ),
                radius = globe * 1.25f,
                center = c
            )
            drawCircle(
                color = p.accent.copy(alpha = 0.55f),
                radius = globe,
                center = c,
                style = Stroke(width = 2f)
            )
            drawCircle(
                color = p.accent2.copy(alpha = 0.30f),
                radius = globe * 1.02f,
                center = c,
                style = Stroke(width = 1f)
            )
            listOf(-0.72f, -0.45f, -0.18f, 0.18f, 0.45f, 0.72f).forEach { k ->
                val y = globe * k
                val half = sqrt((globe * globe - y * y).coerceAtLeast(0f))
                drawOval(
                    color = p.accent.copy(alpha = 0.22f),
                    topLeft = Offset(c.x - half, c.y + y - 1.5f),
                    size = Size(half * 2f, 3f),
                    style = Stroke(width = 1.2f)
                )
            }
            listOf(0.22f, 0.48f, 0.74f, 1f).forEach { w ->
                drawOval(
                    color = p.accent.copy(alpha = 0.20f),
                    topLeft = Offset(c.x - globe * w, c.y - globe),
                    size = Size(globe * 2f * w, globe * 2f),
                    style = Stroke(width = 1.2f)
                )
            }
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(p.accent.copy(alpha = 0.30f), Color.Transparent),
                    center = c,
                    radius = r * 2.4f
                ),
                radius = r * 2.4f,
                center = c
            )
            drawCircle(p.accent.copy(alpha = 0.35f), radius = r * 1.45f, center = c, style = Stroke(width = 2f))
            drawCircle(p.accent2.copy(alpha = 0.22f), radius = r * 1.75f, center = c, style = Stroke(width = 1.2f))
            drawCircle(p.accent.copy(alpha = 0.18f), radius = r * 2.0f, center = c, style = Stroke(width = 1f))
        }
        Box(
            Modifier
                .size(160.dp)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(listOf(p.accent.copy(alpha = 0.95f), blue, p.accent2.copy(alpha = 0.85f)))
                )
                .border(2.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                .clickable { onOpen("send") },
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Filled.Send, contentDescription = null, tint = Color.White, modifier = Modifier.size(38.dp))
                Spacer(Modifier.height(6.dp))
                Text(
                    stringResource(R.string.send_files),
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center,
                    lineHeight = 20.sp
                )
            }
        }
    }
}

@Composable
private fun LastOp(last: HistoryEntry?) {
    val p = LocalPalette.current
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.last_ops), style = MaterialTheme.typography.titleSmall, color = p.text, modifier = Modifier.weight(1f))
        }
        Spacer(Modifier.height(8.dp))
        GlassCard(Modifier.fillMaxWidth()) {
            if (last == null) {
                Text(stringResource(R.string.last_none), style = MaterialTheme.typography.bodySmall, color = p.textDim)
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = p.accent2, modifier = Modifier.size(26.dp))
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            stringResource(R.string.last_sent, last.title),
                            style = MaterialTheme.typography.bodyMedium,
                            color = p.text
                        )
                        Text(
                            DateUtils.getRelativeTimeSpanString(last.time, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS).toString(),
                            style = MaterialTheme.typography.bodySmall,
                            color = p.textDim
                        )
                    }
                }
            }
        }
    }
}
