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
            Text("زهاري شير", style = MaterialTheme.typography.titleMedium, color = MockInk, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            CircleIcon("🔔", onBell)
        }

        HomeHero()

        Text(
            "مشاركة ملفات",
            style = MaterialTheme.typography.headlineMedium,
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

        Spacer(Modifier.height(12.dp))
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            BigCard(
                title = "استلام",
                lines = listOf("استقبل الملفات", "من جهاز آخر"),
                gradient = listOf(Color(0xFF533BE7), Color(0xFF9E8DFD)),
                arrow = Color(0xFF533BE7),
                modifier = Modifier.weight(1f),
                drawer = true
            ) { onOpen("receive") }
            BigCard(
                title = "إرسال",
                lines = listOf("أرسل ملفاتك", "إلى جهاز آخر"),
                gradient = listOf(Color(0xFF2B61E7), Color(0xFF074ECE)),
                arrow = Color(0xFF1B5AF5),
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
                Text("ملفاتي المستلمة", style = MaterialTheme.typography.titleSmall, color = MockInk, fontWeight = FontWeight.Bold)
                Text("عرض الملفات المحفوظة", style = MaterialTheme.typography.labelSmall, color = MockMuted)
            }
            Text("‹", color = MockMuted, fontSize = 20.sp)
        }

        Spacer(Modifier.height(8.dp))
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ShieldBadge()
            Spacer(Modifier.width(10.dp))
            Column {
                Text("آمن وسريع", style = MaterialTheme.typography.bodySmall, color = MockInk, fontWeight = FontWeight.Bold)
                Text("مشاركة مباشرة بدون إنترنت", style = MaterialTheme.typography.labelSmall, color = MockMuted)
            }
        }

        Spacer(Modifier.height(6.dp))
        WaveArt()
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

/** Two glossy phones, the paper plane with its trail and four floating file icons. */
@Composable
private fun HomeHero() {
    Canvas(Modifier.fillMaxWidth().height(210.dp)) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        drawCircle(
            brush = Brush.radialGradient(
                listOf(MockBlue.copy(alpha = 0.18f), Color.Transparent),
                center = Offset(cx, h * 0.55f),
                radius = h * 0.85f
            ),
            radius = h * 0.85f,
            center = Offset(cx, h * 0.55f)
        )
        fun phone(left: Boolean) {
            val pw = w * 0.15f
            val ph = h * 0.62f
            val x = if (left) w * 0.16f else w * 0.69f
            val y = h * 0.22f
            drawRoundRect(
                brush = Brush.verticalGradient(listOf(Color(0xFF4C86FF), Color(0xFF1B4ED8))),
                topLeft = Offset(x, y), size = Size(pw, ph),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(18f, 18f)
            )
            // Glass screen.
            drawRoundRect(
                brush = Brush.verticalGradient(listOf(Color(0xFF8FB8FF), Color(0xFF3B78F0))),
                topLeft = Offset(x + pw * 0.10f, y + ph * 0.10f),
                size = Size(pw * 0.80f, ph * 0.72f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(12f, 12f)
            )
            // Highlight streak.
            drawRoundRect(
                color = Color.White.copy(alpha = 0.35f),
                topLeft = Offset(x + pw * 0.18f, y + ph * 0.16f),
                size = Size(pw * 0.22f, ph * 0.44f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(6f, 6f)
            )
            // Ground glow.
            drawOval(
                color = MockBlue.copy(alpha = 0.14f),
                topLeft = Offset(x - pw * 0.18f, y + ph * 0.92f),
                size = Size(pw * 1.36f, h * 0.10f)
            )
        }
        phone(true)
        phone(false)
        // The plane with a trail.
        val plane = Path().apply {
            moveTo(cx - w * 0.06f, h * 0.44f)
            lineTo(cx + w * 0.09f, h * 0.30f)
            lineTo(cx + w * 0.03f, h * 0.52f)
            close()
        }
        drawPath(plane, Color(0xFF1B5AF5))
        drawLine(
            color = Color(0xFF7FA8FF),
            start = Offset(cx - w * 0.14f, h * 0.50f),
            end = Offset(cx - w * 0.05f, h * 0.45f),
            strokeWidth = 4f
        )
        // Four floating file-type icons.
        val icons = listOf(
            Triple(w * 0.34f, h * 0.20f, Color(0xFF2FBF71)),
            Triple(w * 0.44f, h * 0.14f, Color(0xFFE23B3B)),
            Triple(w * 0.55f, h * 0.16f, Color(0xFF8B2FE0)),
            Triple(w * 0.62f, h * 0.26f, Color(0xFF3A75F3))
        )
        icons.forEach { (x, y, c) ->
            drawRoundRect(
                color = Color.White,
                topLeft = Offset(x, y), size = Size(w * 0.07f, w * 0.07f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(10f, 10f)
            )
            drawRoundRect(
                color = c,
                topLeft = Offset(x + w * 0.014f, y + w * 0.014f),
                size = Size(w * 0.042f, w * 0.042f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(6f, 6f)
            )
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
    val shape = RoundedCornerShape(26.dp)
    Column(
        modifier
            .shadow(16.dp, shape, ambientColor = Color(0x332B3AA0), spotColor = Color(0x332B3AA0))
            .clip(shape)
            .background(Brush.verticalGradient(gradient))
            .clickable(onClick = onClick)
            .padding(vertical = 16.dp, horizontal = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier.size(72.dp).clip(RoundedCornerShape(20.dp)).background(Color.White.copy(alpha = 0.22f)),
            contentAlignment = Alignment.Center
        ) {
            if (drawer) DrawerIcon() else FolderIcon()
        }
        Spacer(Modifier.height(10.dp))
        Text(title, style = MaterialTheme.typography.titleLarge, color = Color.White, fontWeight = FontWeight.ExtraBold)
        lines.forEach {
            Text(it, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.92f))
        }
        Spacer(Modifier.height(12.dp))
        Box(
            Modifier.size(34.dp).clip(CircleShape).background(arrow),
            contentAlignment = Alignment.Center
        ) { Text("‹", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold) }
    }
}

@Composable
private fun DrawerIcon() {
    Canvas(Modifier.size(48.dp)) {
        val w = size.width
        drawRoundRect(
            color = Color(0xFF6A50F0),
            topLeft = Offset(w * 0.12f, w * 0.30f), size = Size(w * 0.76f, w * 0.46f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(8f, 8f)
        )
        drawRoundRect(
            color = Color(0xFF8B77FF),
            topLeft = Offset(w * 0.20f, w * 0.18f), size = Size(w * 0.60f, w * 0.26f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(8f, 8f)
        )
        // The down arrow on the drawer.
        val p = Path().apply {
            moveTo(w * 0.50f, w * 0.34f)
            lineTo(w * 0.50f, w * 0.56f)
            moveTo(w * 0.40f, w * 0.48f)
            lineTo(w * 0.50f, w * 0.58f)
            lineTo(w * 0.60f, w * 0.48f)
        }
        drawPath(p, Color.White, style = Stroke(width = 5f))
    }
}

@Composable
private fun FolderIcon() {
    Canvas(Modifier.size(48.dp)) {
        val w = size.width
        drawRoundRect(
            brush = Brush.verticalGradient(listOf(Color(0xFF7FB0FF), Color(0xFF2B61E7))),
            topLeft = Offset(w * 0.10f, w * 0.26f), size = Size(w * 0.80f, w * 0.50f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(8f, 8f)
        )
        drawRoundRect(
            color = Color(0xFFBBD5FF),
            topLeft = Offset(w * 0.16f, w * 0.18f), size = Size(w * 0.34f, w * 0.16f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(6f, 6f)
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
    Canvas(Modifier.fillMaxWidth().height(90.dp)) {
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
        wave(0.55f, MockWave.copy(alpha = 0.35f))
        wave(0.75f, MockWave.copy(alpha = 0.75f))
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
