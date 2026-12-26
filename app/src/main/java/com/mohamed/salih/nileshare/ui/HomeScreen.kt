package com.mohamed.salih.nileshare.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mohamed.salih.nileshare.R
import com.mohamed.salih.nileshare.core.DeviceInfo
import com.mohamed.salih.nileshare.core.Prefs
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun HomeScreen(
    prefs: Prefs,
    device: DeviceInfo,
    onOpen: (String) -> Unit,
    onMenu: () -> Unit,
    onBell: () -> Unit,
    onSettings: () -> Unit
) {
    HomeBody(
        device = device,
        name = prefs.userName,
        points = prefs.points,
        onOpen = onOpen,
        onMenu = onMenu,
        onBell = onBell,
        onSettings = onSettings
    )
}

/**
 * The home screen with no stored state, in the dark design, so the JVM renderer
 * can draw the real composables instead of me drawing blind.
 */
@Composable
fun HomePreview(
    device: DeviceInfo = DeviceInfo("Pixel 5", "Android 14", "Orange", 82, "wifi"),
    name: String = "Mohamed",
    points: Int = 0
) {
    CompositionLocalProvider(LocalPalette provides DarkPalette) {
        NileShareTheme(themeMode = 2) {
            Backdrop {
                Column(Modifier.fillMaxSize()) {
                    Box(Modifier.weight(1f)) {
                        HomeBody(
                            device = device,
                            name = name,
                            points = points,
                            onOpen = {},
                            onMenu = {},
                            onBell = {},
                            onSettings = {},
                            showAd = false
                        )
                    }
                    AppTabBar(selected = 0, onSelect = {})
                }
            }
        }
    }
}

@Composable
private fun HomeBody(
    device: DeviceInfo,
    name: String,
    points: Int,
    onOpen: (String) -> Unit,
    onMenu: () -> Unit,
    onBell: () -> Unit,
    onSettings: () -> Unit,
    showAd: Boolean = true
) {
    val connected = device.netKind in setOf("wifi", "data", "online")
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp)
    ) {
        Header(onMenu, onBell)
        Spacer(Modifier.height(10.dp))
        WelcomeCard(
            name = name.ifBlank { "مستخدم" },
            connected = connected,
            points = points
        ) { onOpen("menu") }
        Spacer(Modifier.height(4.dp))
        SendHero { onOpen("send") }
        CategoryTiles(onOpen)
        Spacer(Modifier.height(12.dp))
        PromoStrip { onOpen("send") }
        Spacer(Modifier.height(10.dp))
        if (showAd) {
            AdBanner()
        } else {
            // The renderer has no ad view; keep its space so the layout is real.
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0x14FFFFFF))
            )
        }
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun Header(onMenu: () -> Unit, onBell: () -> Unit) {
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
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            // The wordmark is one string so a rename is one line.
            Text(
                stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Black,
                color = p.text,
                maxLines = 1
            )
            Text(
                stringResource(R.string.tagline),
                style = MaterialTheme.typography.labelSmall,
                fontSize = 10.sp,
                color = p.textDim,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        CrownGlyph()
        Spacer(Modifier.width(10.dp))
        BellButton(onBell)
    }
}

/** The gold VIP crown, decoration for now. */
@Composable
private fun CrownGlyph() {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(Modifier.size(width = 26.dp, height = 20.dp)) {
            val w = size.width
            val h = size.height
            val crown = Path().apply {
                moveTo(w * 0.04f, h * 0.86f)
                lineTo(w * 0.10f, h * 0.20f)
                lineTo(w * 0.32f, h * 0.52f)
                lineTo(w * 0.50f, h * 0.10f)
                lineTo(w * 0.68f, h * 0.52f)
                lineTo(w * 0.90f, h * 0.20f)
                lineTo(w * 0.96f, h * 0.86f)
                close()
            }
            drawPath(
                crown,
                Brush.verticalGradient(listOf(Color(0xFFFFE27A), Color(0xFFE8A317)))
            )
            drawRoundRect(
                color = Color(0xFFFFD34D),
                topLeft = Offset(w * 0.04f, h * 0.86f),
                size = Size(w * 0.92f, h * 0.14f),
                cornerRadius = CornerRadius(2f, 2f)
            )
        }
        Text("VIP", color = Color(0xFFFFD34D), fontSize = 8.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun BellButton(onBell: () -> Unit) {
    val p = LocalPalette.current
    Box(contentAlignment = Alignment.TopEnd) {
        Box(
            Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(p.card)
                .border(1.dp, p.cardBorder, CircleShape)
                .clickable(onClick = onBell),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Filled.Notifications, contentDescription = stringResource(R.string.notif_title), tint = p.text)
        }
        // Decoration until notifications carry a real unread count.
        Box(
            Modifier
                .size(9.dp)
                .clip(CircleShape)
                .background(Color(0xFFF43F5E))
        )
    }
}

@Composable
private fun WelcomeCard(
    name: String,
    connected: Boolean,
    points: Int,
    onClick: () -> Unit
) {
    val p = LocalPalette.current
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(
                Brush.horizontalGradient(
                    listOf(Color(0xFF0B2A6B), Color(0xFF123C8F), Color(0xFF0B2A6B))
                )
            )
            .border(1.5.dp, p.accent.copy(alpha = 0.75f), RoundedCornerShape(24.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Avatar()
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                "مرحبًا بك مجددًا 👋",
                style = MaterialTheme.typography.titleSmall,
                color = p.text,
                fontWeight = FontWeight.Bold
            )
            Text(name, style = MaterialTheme.typography.titleMedium, color = p.text, fontWeight = FontWeight.Black)
            Text(
                if (connected) "متصل" else "غير متصل",
                style = MaterialTheme.typography.labelSmall,
                color = if (connected) Color(0xFF4ADE80) else p.textDim
            )
            Spacer(Modifier.height(4.dp))
            PointsChip(points)
        }
        Text("›", color = p.textDim, fontSize = 24.sp)
    }
}

@Composable
private fun Avatar() {
    Box(Modifier.size(58.dp), contentAlignment = Alignment.BottomEnd) {
        Box(
            Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(Color(0xFF3B82F6), Color(0xFF1D4ED8))))
                .border(1.5.dp, Color(0x66FFFFFF), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painterResource(R.drawable.ic_person),
                contentDescription = null,
                tint = Color(0xFF0B2A6B),
                modifier = Modifier.size(34.dp)
            )
        }
        Box(
            Modifier
                .size(20.dp)
                .clip(CircleShape)
                .background(Color(0xFF16A34A))
                .border(1.5.dp, Color(0xFF0B2A6B), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Canvas(Modifier.size(11.dp)) {
                val w = size.width
                val h = size.height
                drawPath(
                    Path().apply {
                        moveTo(w * 0.08f, h * 0.85f)
                        lineTo(w * 0.14f, h * 0.25f)
                        lineTo(w * 0.34f, h * 0.55f)
                        lineTo(w * 0.50f, h * 0.15f)
                        lineTo(w * 0.66f, h * 0.55f)
                        lineTo(w * 0.86f, h * 0.25f)
                        lineTo(w * 0.92f, h * 0.85f)
                        close()
                    },
                    Color(0xFFFFE27A)
                )
            }
        }
    }
}

@Composable
private fun PointsChip(points: Int) {
    Row(
        Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(Color(0x332563EB))
            .border(1.dp, Color(0x553B82F6), RoundedCornerShape(20.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("⭐", fontSize = 10.sp)
        Spacer(Modifier.width(4.dp))
        Text(
            "$points نقطة",
            style = MaterialTheme.typography.labelSmall,
            color = Color(0xFFBFDBFE),
            fontWeight = FontWeight.Bold
        )
    }
}

/** The big circular send button with its ring, glow, side planes and streaks. */
@Composable
private fun SendHero(onClick: () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(296.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val c = Offset(w / 2f, h * 0.50f)
            val r = minOf(w * 0.315f, h * 0.40f)

            // Green and violet light streaks crossing behind the circle.
            fun streak(path: Path, colors: List<Color>, width: Float) {
                listOf(2.6f to 0.22f, 1.7f to 0.45f, 1f to 0.95f).forEach { (scale, alpha) ->
                    drawPath(
                        path,
                        Brush.horizontalGradient(colors.map { it.copy(alpha = it.alpha * alpha) }),
                        style = Stroke(width = width * scale, cap = StrokeCap.Round)
                    )
                }
            }
            streak(
                Path().apply {
                    moveTo(-w * 0.05f, h * 0.80f)
                    cubicTo(w * 0.28f, h * 0.50f, w * 0.58f, h * 0.88f, w * 1.05f, h * 0.52f)
                },
                listOf(Color.Transparent, Color(0xFF22C55E), Color(0xFFA3E635), Color.Transparent),
                h * 0.045f
            )
            streak(
                Path().apply {
                    moveTo(-w * 0.05f, h * 0.56f)
                    cubicTo(w * 0.30f, h * 0.30f, w * 0.64f, h * 0.66f, w * 1.05f, h * 0.34f)
                },
                listOf(Color.Transparent, Color(0xFF8B5CF6), Color(0xFFD946EF), Color.Transparent),
                h * 0.032f
            )

            // A soft glow around the band, then the band itself.
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(Color.Transparent, Color(0x333B82F6), Color(0x663B82F6), Color(0x223B82F6), Color.Transparent),
                    center = c,
                    radius = r * 1.42f
                ),
                radius = r * 1.42f,
                center = c
            )
            drawCircle(Color(0x334FC3FF), radius = r * 1.12f, center = c, style = Stroke(width = r * 0.10f))
            drawCircle(Color(0xAA4FC3FF), radius = r * 1.06f, center = c, style = Stroke(width = 12f))
            drawCircle(Color(0xFF9BDCFF), radius = r * 1.015f, center = c, style = Stroke(width = 5f))

            // The two smaller planes, tilted, either side of the circle.
            drawPaperPlane(
                center = Offset(c.x - r * 1.02f, c.y - r * 0.66f),
                size = r * 0.34f,
                tilt = -18f,
                body = Color(0xFF93C5FD),
                fold = Color(0xFF3B82F6)
            )
            drawPaperPlane(
                center = Offset(c.x + r * 1.04f, c.y - r * 0.50f),
                size = r * 0.30f,
                tilt = 16f,
                body = Color(0xFF7DD3FC),
                fold = Color(0xFF2563EB)
            )
        }
        Box(
            Modifier
                .size(228.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        listOf(Color(0xFF4A86F7), Color(0xFF1F55C9), Color(0xFF0C2A66)),
                        center = Offset(230f, 110f),
                        radius = 470f
                    )
                )
                .border(3.dp, Color(0xCC7DD3FC), CircleShape)
                .clickable(onClick = onClick)
        ) {
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(top = 30.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Canvas(Modifier.size(width = 96.dp, height = 76.dp)) {
                    drawPaperPlane(
                        center = Offset(size.width / 2f, size.height / 2f),
                        size = size.width * 0.74f,
                        tilt = -8f,
                        body = Color.White,
                        fold = Color(0xFFE0ECFF)
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    stringResource(R.string.send_files),
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "شارك بسرعة وأمان",
                    color = Color(0xFFBFDBFE),
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawPaperPlane(
    center: Offset,
    size: Float,
    tilt: Float,
    body: Color,
    fold: Color
) {
    rotate(tilt, pivot = center) {
        val upper = Path().apply {
            moveTo(center.x - size * 0.62f, center.y - size * 0.30f)
            lineTo(center.x + size * 0.66f, center.y + size * 0.02f)
            lineTo(center.x + size * 0.02f, center.y + size * 0.20f)
            close()
        }
        drawPath(upper, body)
        val lower = Path().apply {
            moveTo(center.x - size * 0.60f, center.y - size * 0.26f)
            lineTo(center.x + size * 0.02f, center.y + size * 0.20f)
            lineTo(center.x - size * 0.10f, center.y + size * 0.58f)
            close()
        }
        drawPath(lower, fold)
        drawPath(
            Path().apply {
                moveTo(center.x - size * 0.60f, center.y - size * 0.26f)
                lineTo(center.x + size * 0.02f, center.y + size * 0.20f)
            },
            Color(0x66000000),
            style = Stroke(width = size * 0.02f)
        )
    }
}

private data class TileSpec(
    val label: String,
    val target: String,
    val from: Color,
    val to: Color,
    val icon: Int
)

/** His six tiles, in his order and his colours. */
private val tiles = listOf(
    TileSpec("إرسال التطبيقات (APK)", "send:apk", Color(0xFF8B5CF6), Color(0xFF6D28D9), R.drawable.ic_apps),
    TileSpec("إرسال الصور", "send:image", Color(0xFF22C55E), Color(0xFF15803D), R.drawable.ic_photo),
    TileSpec("إرسال الفيديوهات", "send:video", Color(0xFFF97316), Color(0xFFC2410C), R.drawable.ic_video),
    TileSpec("إدارة الملفات", "myfiles", Color(0xFF14B8A6), Color(0xFF0F766E), R.drawable.ic_folder),
    TileSpec("استقبال الملفات", "receive", Color(0xFFEC4899), Color(0xFFBE185D), R.drawable.ic_download),
    TileSpec("مشاركة عبر الرابط", "send:docs", Color(0xFF2563EB), Color(0xFF1D4ED8), R.drawable.ic_link)
)

@Composable
private fun CategoryTiles(onOpen: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        tiles.chunked(3).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { tile ->
                    Column(
                        Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(24.dp))
                            .background(Brush.linearGradient(listOf(tile.from, tile.to)))
                            .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(24.dp))
                            .clickable { onOpen(tile.target) }
                            .padding(vertical = 16.dp, horizontal = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            painterResource(tile.icon),
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(30.dp)
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            tile.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            lineHeight = 15.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PromoStrip(onClick: () -> Unit) {
    val p = LocalPalette.current
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Brush.horizontalGradient(listOf(Color(0xFF0A1B3D), Color(0xFF102A5C))))
            .border(1.dp, p.cardBorder, RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(Color(0x332563EB)),
            contentAlignment = Alignment.Center
        ) { Text("‹", color = p.accent, fontSize = 16.sp) }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                "مشاركة أسرع وأكثر ذكاءً! 🚀",
                style = MaterialTheme.typography.titleSmall,
                color = p.text,
                fontWeight = FontWeight.Bold
            )
            Text(
                "نقل ملفاتك بكل سهولة بين الأجهزة",
                style = MaterialTheme.typography.labelSmall,
                color = p.textDim
            )
        }
        Spacer(Modifier.width(8.dp))
        Speedometer()
    }
}

@Composable
private fun Speedometer() {
    Canvas(Modifier.size(width = 54.dp, height = 34.dp)) {
        val w = size.width
        val h = size.height
        val c = Offset(w / 2f, h * 0.86f)
        val r = w * 0.42f
        val start = 200f
        val sweep = 140f
        val steps = 18
        for (i in 0 until steps) {
            val a = Math.toRadians((start + sweep * i / (steps - 1)).toDouble())
            val inner = if (i > steps * 0.66f) r * 0.62f else r * 0.72f
            drawLine(
                color = when {
                    i < steps * 0.45f -> Color(0xFF38BDF8)
                    i < steps * 0.7f -> Color(0xFF22D3EE)
                    else -> Color(0xFFF43F5E)
                },
                start = Offset(c.x + (cos(a) * inner).toFloat(), c.y + (sin(a) * inner).toFloat()),
                end = Offset(c.x + (cos(a) * r).toFloat(), c.y + (sin(a) * r).toFloat()),
                strokeWidth = w * 0.045f,
                cap = StrokeCap.Round
            )
        }
        val na = Math.toRadians((start + sweep * 0.78f).toDouble())
        drawLine(
            color = Color.White,
            start = c,
            end = Offset(c.x + (cos(na) * r * 0.85f).toFloat(), c.y + (sin(na) * r * 0.85f).toFloat()),
            strokeWidth = w * 0.05f,
            cap = StrokeCap.Round
        )
        drawCircle(Color(0xFFF43F5E), radius = w * 0.06f, center = c)
    }
}
