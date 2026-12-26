package com.mohamed.salih.nileshare.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.mohamed.salih.nileshare.R
import androidx.compose.ui.unit.sp

data class AppPalette(
    val bgTop: Color,
    val bgMid: Color,
    val bgBottom: Color,
    val card: Color,
    val cardTop: Color,
    val cardBorder: Color,
    val text: Color,
    val textDim: Color,
    val accent: Color,
    val accent2: Color,
    val navBg: Color
)

/**
 * His design's palette, taken exactly from the design project he sent:
 * deep navy space background, electric blue, cyan and the green "go" accent.
 */
val DarkPalette = AppPalette(
    bgTop = Color(0xFF07194F),
    bgMid = Color(0xFF020B2E),
    bgBottom = Color(0xFF01061C),
    card = Color(0xF2020B2E),
    cardTop = Color(0xF207194F),
    cardBorder = Color(0xFF1E6BFF),
    text = Color(0xFFFFFFFF),
    textDim = Color(0xFF9FB6E8),
    accent = Color(0xFF00D4FF),
    accent2 = Color(0xFF22E584),
    navBg = Color(0xEB020B2E)
)

/** The tile colours from his design, kept here so screens agree on them. */
val DesignBlue = Color(0xFF0A3DFF)
val DesignCyan = Color(0xFF00D4FF)
val DesignGreen = Color(0xFF22E584)
val DesignPurple = Color(0xFF8B2FE0)
val DesignMagenta = Color(0xFFD81B9A)
val DesignOrange = Color(0xFFFF8A00)
val DesignTeal = Color(0xFF00C2A8)

/**
 * His new mockup: light blue and white, soft gradient, white cards with soft
 * shadows and a blue gradient primary button.
 */
val LightPalette = AppPalette(
    // Measured from his mockup: a very light periwinkle, not white-blue.
    bgTop = Color(0xFFF4F5FF),
    bgMid = Color(0xFFEDEFFC),
    bgBottom = Color(0xFFE9EDFB),
    card = Color(0xFFFFFFFF),
    cardTop = Color(0xFFFFFFFF),
    cardBorder = Color(0xFFE9EBF8),
    text = Color(0xFF1B2340),
    textDim = Color(0xFF7C86A6),
    accent = Color(0xFF3A75F3),
    accent2 = Color(0xFF5B8DFF),
    navBg = Color(0xFFFFFFFF)
)

/** The mockup's own colours, named once. */
val MockBlue = Color(0xFF3A75F3)
val MockBlueLight = Color(0xFF5B8DFF)
val MockViolet = Color(0xFF7B6CF3)
val MockRed = Color(0xFFE23B3B)
val MockGreen = Color(0xFF2FBF71)
val MockTeal = Color(0xFF2FC7A8)
val MockInk = Color(0xFF1B2340)
val MockMuted = Color(0xFF7C86A6)
/** The blue wave at the bottom of every panel of his mockup. */
val MockWave = Color(0xFF5B88EF)

val LocalPalette = staticCompositionLocalOf { LightPalette }

@Composable
fun Backdrop(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val p = LocalPalette.current
    Box(
        modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(p.bgTop, p.bgMid, p.bgBottom)))
    ) {
        Box(
            Modifier
                .size(340.dp)
                .offset(x = (-90).dp, y = 30.dp)
                .background(
                    Brush.radialGradient(listOf(p.accent.copy(alpha = 0.20f), Color.Transparent)),
                    CircleShape
                )
        )
        Box(
            Modifier
                .size(280.dp)
                .align(Alignment.BottomEnd)
                .offset(x = 70.dp, y = (-60).dp)
                .background(
                    Brush.radialGradient(listOf(p.accent2.copy(alpha = 0.16f), Color.Transparent)),
                    CircleShape
                )
        )
        // The light wave at the bottom of his mockup.
        Canvas(Modifier.fillMaxWidth().height(120.dp).align(Alignment.BottomCenter)) {
            val path = androidx.compose.ui.graphics.Path()
            path.moveTo(0f, size.height * 0.55f)
            path.cubicTo(
                size.width * 0.25f, size.height * 0.25f,
                size.width * 0.6f, size.height * 0.9f,
                size.width, size.height * 0.45f
            )
            path.lineTo(size.width, size.height)
            path.lineTo(0f, size.height)
            path.close()
            drawPath(
                path,
                Brush.verticalGradient(
                    listOf(
                        MockWave.copy(alpha = 0.35f),
                        MockWave.copy(alpha = 0.75f)
                    )
                )
            )
        }
        content()
    }
}

@Composable
fun GlassCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier
            .shadow(
                elevation = 14.dp,
                shape = shape,
                clip = false,
                ambientColor = Color(0x1F3A75F3),
                spotColor = Color(0x243A75F3)
            )
            .clip(shape)
            .background(Brush.linearGradient(listOf(p.cardTop, p.card)))
            .border(1.dp, p.cardBorder, shape)
            .padding(16.dp),
        content = content
    )
}

/** The blue gradient button with the paper-plane, as in his mockup. */
@Composable
fun GradientButton(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(26.dp)
    Row(
        modifier
            .fillMaxWidth()
            .height(56.dp)
            .shadow(12.dp, shape, ambientColor = Color(0x552F6BFF), spotColor = Color(0x552F6BFF))
            .clip(shape)
            .background(
                Brush.horizontalGradient(
                    listOf(
                        if (enabled) MockBlue else MockBlue.copy(alpha = 0.4f),
                        if (enabled) MockBlueLight else MockBlueLight.copy(alpha = 0.4f)
                    )
                )
            )
            .clickable(enabled = enabled) { onClick() },
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painterResource(R.drawable.ic_send_plane),
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.width(10.dp))
        Text(text, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp)
    }
}

@Composable
fun NeonTile(color: Color, icon: Painter, label: String, onClick: () -> Unit) {
    Column(
        Modifier.width(82.dp).clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier
                .size(62.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(Brush.linearGradient(listOf(color, color.copy(alpha = 0.55f))))
                .border(1.dp, Color.White.copy(alpha = 0.30f), RoundedCornerShape(20.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(28.dp))
        }
        Spacer(Modifier.height(8.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = LocalPalette.current.text,
            textAlign = TextAlign.Center,
            lineHeight = 14.sp
        )
    }
}

@Composable
fun NeonChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    color: Color = LocalPalette.current.accent,
    modifier: Modifier = Modifier
) {
    val p = LocalPalette.current
    Box(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (selected) Brush.linearGradient(listOf(color, color.copy(alpha = 0.55f)))
                else Brush.linearGradient(listOf(p.card, p.card))
            )
            .border(1.dp, if (selected) Color.White.copy(alpha = 0.40f) else p.cardBorder, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) Color.White else p.textDim,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            textAlign = TextAlign.Center,
            maxLines = 2
        )
    }
}

@Composable
fun SearchBar(value: String, onValueChange: (String) -> Unit, placeholder: String) {
    val p = LocalPalette.current
    Row(
        Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Brush.verticalGradient(listOf(p.cardTop, p.card)))
            .border(1.dp, p.cardBorder, RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Filled.Search, contentDescription = null, tint = p.textDim, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyMedium.copy(color = p.text),
            cursorBrush = SolidColor(p.accent),
            decorationBox = { inner ->
                if (value.isEmpty()) {
                    Text(placeholder, style = MaterialTheme.typography.bodyMedium, color = p.textDim)
                }
                inner()
            },
            modifier = Modifier.weight(1f)
        )
    }
}

internal fun humanSize(bytes: Long): String = when {
    bytes >= 1_073_741_824 -> String.format("%.2f GB", bytes / 1_073_741_824.0)
    bytes >= 1_048_576 -> String.format("%.1f MB", bytes / 1_048_576.0)
    bytes >= 1024 -> String.format("%.0f KB", bytes / 1024.0)
    else -> "$bytes B"
}

internal fun categoryColor(key: String): Color = when (key) {
    "image" -> Color(0xFFF472B6)
    "video" -> Color(0xFFFBBF24)
    "apk" -> Color(0xFFC084FC)
    "docs" -> Color(0xFF60A5FA)
    "audio" -> Color(0xFF34D399)
    else -> Color(0xFF38BDF8)
}

internal fun catIcon(key: String): Int = when (key) {
    "image" -> com.mohamed.salih.nileshare.R.drawable.ic_photo
    "video" -> com.mohamed.salih.nileshare.R.drawable.ic_video
    "audio" -> com.mohamed.salih.nileshare.R.drawable.ic_audio
    "docs" -> com.mohamed.salih.nileshare.R.drawable.ic_doc
    "apk" -> com.mohamed.salih.nileshare.R.drawable.ic_apps
    else -> com.mohamed.salih.nileshare.R.drawable.ic_folder
}

@Composable
fun CircleCategory(
    label: String,
    iconRes: Int,
    color: Color,
    selected: Boolean,
    onClick: () -> Unit
) {
    val p = LocalPalette.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.width(66.dp).clickable(onClick = onClick)
    ) {
        Box(
            Modifier
                .size(66.dp)
                .clip(CircleShape)
                .background(
                    if (selected) Brush.radialGradient(listOf(color.copy(alpha = 0.50f), color.copy(alpha = 0.10f)))
                    else Brush.radialGradient(listOf(p.cardTop, p.card))
                )
                .border(
                    if (selected) 2.dp else 1.dp,
                    if (selected) Color.White.copy(alpha = 0.85f) else p.cardBorder,
                    CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Box(
                Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(
                        if (selected) Brush.linearGradient(listOf(color, color.copy(alpha = 0.65f)))
                        else Brush.linearGradient(listOf(color.copy(alpha = 0.26f), color.copy(alpha = 0.10f)))
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painterResource(iconRes),
                    contentDescription = label,
                    tint = if (selected) Color.White else color,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
        Spacer(Modifier.height(7.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) p.text else p.textDim,
            textAlign = TextAlign.Center,
            maxLines = 2,
            lineHeight = 13.sp,
            modifier = Modifier.fillMaxWidth()
        )
    }
}


/** The two-tone wave his mockup puts behind the bottom bar. */
@Composable
fun WaveBackdrop(modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxWidth().height(152.dp)) {
        val w = size.width
        val h = size.height
        fun wave(top: Float, colour: Color) {
            val path = androidx.compose.ui.graphics.Path().apply {
                moveTo(0f, h * top)
                cubicTo(w * 0.22f, h * (top - 0.30f), w * 0.58f, h * (top + 0.34f), w, h * (top - 0.06f))
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            drawPath(path, colour)
        }
        wave(0.22f, Color(0xFFC2D2FD))
        wave(0.42f, Color(0xFF88A8F8))
        wave(0.62f, Color(0xFF4A74EE))
    }
}


/** His bottom bar: the wave, then a white pill with a raised centre tab. */
@Composable
fun AppBottomBar(
    homeActive: Boolean,
    onSettings: () -> Unit,
    onHome: () -> Unit,
    onAbout: () -> Unit
) {
    Box(Modifier.fillMaxWidth()) {
        WaveBackdrop(Modifier.align(Alignment.BottomCenter))
        Box(Modifier.fillMaxWidth().padding(start = 10.dp, end = 10.dp, bottom = 14.dp)) {
            Canvas(Modifier.fillMaxWidth().height(76.dp)) {
                val w = size.width
                val h = size.height
                val cy = h * 0.62f
                drawRoundRect(
                    color = Color(0xFFFFFFFF),
                    topLeft = Offset(0f, cy - h * 0.34f),
                    size = Size(w, h * 0.68f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(h * 0.34f, h * 0.34f)
                )
                drawCircle(
                    color = Color(0xFFFFFFFF),
                    radius = h * 0.38f,
                    center = Offset(w / 2f, cy - h * 0.20f)
                )
            }
            Row(
                Modifier.fillMaxWidth().height(76.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.Bottom
            ) {
                BarTab(1, "الإعدادات", false, onSettings)
                BarTab(2, "الرئيسية", homeActive, onHome)
                BarTab(3, "حول التطبيق", false, onAbout)
            }
        }
    }
}

@Composable
private fun BarTab(kind: Int, label: String, active: Boolean, onClick: () -> Unit) {
    val tint = if (active) Color(0xFF2F5BE8) else Color(0xFF1B2A5E)
    Column(
        Modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp)
            .padding(bottom = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Canvas(Modifier.size(26.dp)) {
            val w = size.width
            when (kind) {
                1 -> {
                    // gear: a ring with eight teeth
                    val ring = androidx.compose.ui.geometry.CornerRadius(w * 0.16f, w * 0.16f)
                    for (i in 0 until 8) {
                        rotate(i * 45f, pivot = Offset(w / 2f, w / 2f)) {
                            drawRoundRect(
                                color = tint,
                                topLeft = Offset(w * 0.43f, w * 0.03f),
                                size = Size(w * 0.14f, w * 0.16f),
                                cornerRadius = ring
                            )
                        }
                    }
                    drawCircle(
                        color = tint,
                        radius = w * 0.27f,
                        center = Offset(w / 2f, w / 2f),
                        style = Stroke(width = w * 0.15f)
                    )
                }
                2 -> {
                    drawPath(
                        Path().apply {
                            moveTo(w * 0.50f, w * 0.10f)
                            lineTo(w * 0.92f, w * 0.44f)
                            lineTo(w * 0.82f, w * 0.44f)
                            lineTo(w * 0.82f, w * 0.90f)
                            lineTo(w * 0.18f, w * 0.90f)
                            lineTo(w * 0.18f, w * 0.44f)
                            lineTo(w * 0.08f, w * 0.44f)
                            close()
                        },
                        tint
                    )
                    drawRoundRect(
                        color = Color.White,
                        topLeft = Offset(w * 0.41f, w * 0.62f),
                        size = Size(w * 0.18f, w * 0.28f),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.03f, w * 0.03f)
                    )
                }
                else -> {
                    drawCircle(
                        color = tint,
                        radius = w * 0.44f,
                        center = Offset(w / 2f, w / 2f),
                        style = Stroke(width = w * 0.10f)
                    )
                    drawCircle(color = tint, radius = w * 0.055f, center = Offset(w / 2f, w * 0.32f))
                    drawRoundRect(
                        color = tint,
                        topLeft = Offset(w * 0.45f, w * 0.44f),
                        size = Size(w * 0.10f, w * 0.30f),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.05f, w * 0.05f)
                    )
                }
            }
        }
        Text(
            label,
            color = tint,
            fontSize = 11.sp,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
        )
        if (active) {
            Spacer(Modifier.height(3.dp))
            Box(
                Modifier
                    .width(34.dp)
                    .height(5.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(Color(0xFF2F5BE8))
            )
        }
    }
}
