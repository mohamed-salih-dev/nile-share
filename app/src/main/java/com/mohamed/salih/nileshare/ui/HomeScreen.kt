package com.mohamed.salih.nileshare.ui

import android.text.format.DateUtils
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import kotlin.math.sqrt
import androidx.compose.ui.graphics.Brush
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
    val p = LocalPalette.current
    val last = prefs.history().firstOrNull()

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
    ) {
        // Header: menu, bell, and the app name.
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(44.dp).clip(CircleShape).background(Color.White)
                    .border(1.dp, p.cardBorder, CircleShape).clickable(onClick = onMenu),
                contentAlignment = Alignment.Center
            ) { Text("☰", color = p.text, fontSize = 18.sp) }
            Spacer(Modifier.weight(1f))
            Text(
                "زهاري شير",
                style = MaterialTheme.typography.titleMedium,
                color = p.text,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.weight(1f))
            Box(
                Modifier.size(44.dp).clip(CircleShape).background(Color.White)
                    .border(1.dp, p.cardBorder, CircleShape).clickable(onClick = onBell),
                contentAlignment = Alignment.Center
            ) { Text("🔔", fontSize = 16.sp) }
        }

        Spacer(Modifier.height(14.dp))
        // The illustration and the two lines from his mockup.
        Canvas(Modifier.fillMaxWidth().height(150.dp)) {
            val w = size.width
            val h = size.height
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(MockBlue.copy(alpha = 0.16f), Color.Transparent),
                    center = Offset(w / 2f, h * 0.5f),
                    radius = h * 0.9f
                ),
                radius = h * 0.9f,
                center = Offset(w / 2f, h * 0.5f)
            )
            val plane = Path().apply {
                moveTo(w * 0.38f, h * 0.44f)
                lineTo(w * 0.66f, h * 0.26f)
                lineTo(w * 0.56f, h * 0.56f)
                close()
            }
            drawPath(plane, MockBlue)
            drawRoundRect(
                brush = Brush.verticalGradient(listOf(MockBlue, MockBlueLight)),
                topLeft = Offset(w * 0.10f, h * 0.18f),
                size = Size(w * 0.17f, h * 0.62f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(16f, 16f)
            )
            drawRoundRect(
                brush = Brush.verticalGradient(listOf(MockBlueLight, MockBlue)),
                topLeft = Offset(w * 0.73f, h * 0.18f),
                size = Size(w * 0.17f, h * 0.62f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(16f, 16f)
            )
        }
        Text(
            "مشاركة ملفات",
            style = MaterialTheme.typography.headlineMedium,
            color = p.text,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center
        )
        Text(
            "شارك بسهولة.. بسرعة وأمان",
            style = MaterialTheme.typography.bodySmall,
            color = p.textDim,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            BigCard(
                title = "استلام",
                subtitle = "استقبل الملفات من جهاز آخر",
                tint = MockViolet,
                icon = "⬇",
                modifier = Modifier.weight(1f)
            ) { onOpen("receive") }
            BigCard(
                title = "إرسال",
                subtitle = "أرسل ملفاتك إلى جهاز آخر",
                tint = MockBlue,
                icon = "⬆",
                modifier = Modifier.weight(1f)
            ) { onOpen("send:image") }
        }

        Spacer(Modifier.height(12.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(Color.White)
                .border(1.dp, p.cardBorder, RoundedCornerShape(20.dp))
                .clickable { onOpen("received") }
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFFEAF1FF)),
                contentAlignment = Alignment.Center
            ) { Text("📁", fontSize = 16.sp) }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("ملفاتي المستلمة", style = MaterialTheme.typography.titleSmall, color = p.text)
                Text("عرض الملفات المحفوظة", style = MaterialTheme.typography.labelSmall, color = p.textDim)
            }
            Text("‹", color = p.textDim, fontSize = 20.sp)
        }

        Spacer(Modifier.height(10.dp))
        Row(
            Modifier.fillMaxWidth().padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier.size(30.dp).clip(CircleShape).background(Color(0xFFDFF7E8)),
                contentAlignment = Alignment.Center
            ) { Text("✓", color = MockGreen, fontSize = 14.sp) }
            Spacer(Modifier.width(10.dp))
            Column {
                Text("آمن وسريع", style = MaterialTheme.typography.bodySmall, color = p.text, fontWeight = FontWeight.Bold)
                Text("مشاركة مباشرة بدون إنترنت", style = MaterialTheme.typography.labelSmall, color = p.textDim)
            }
        }

        if (last != null) {
            Spacer(Modifier.height(6.dp))
            Text(
                "آخر عملية: ${last.title}",
                style = MaterialTheme.typography.labelSmall,
                color = p.textDim,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center
            )
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun BigCard(
    title: String,
    subtitle: String,
    tint: Color,
    icon: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier
            .clip(shape)
            .background(Brush.verticalGradient(listOf(tint.copy(alpha = 0.16f), Color.White)))
            .border(1.dp, tint.copy(alpha = 0.25f), shape)
            .clickable(onClick = onClick)
            .padding(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier.size(54.dp).clip(RoundedCornerShape(18.dp)).background(tint.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center
        ) {
            Text(icon, color = tint, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(10.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, color = MockInk, fontWeight = FontWeight.Bold)
        Text(
            subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = MockMuted,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        Box(
            Modifier.size(30.dp).clip(CircleShape).background(tint),
            contentAlignment = Alignment.Center
        ) { Text("›", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold) }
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
