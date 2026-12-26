package com.mohamed.salih.nileshare.ui

import androidx.compose.foundation.Canvas
import androidx.compose.ui.graphics.Path
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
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

val LightPalette = AppPalette(
    bgTop = Color(0xFFEAF1FF),
    bgMid = Color(0xFFD9E6FF),
    bgBottom = Color(0xFFF7FAFF),
    card = Color(0xFFFFFFFF),
    cardTop = Color(0xFFFFFFFF),
    cardBorder = Color(0x2E0B1F5C),
    text = Color(0xFF0B1633),
    textDim = Color(0xFF4A5A7A),
    accent = Color(0xFF6D28D9),
    accent2 = Color(0xFF0F9D58),
    navBg = Color(0xF2FFFFFF)
)

val LocalPalette = staticCompositionLocalOf { DarkPalette }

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
        content()
    }
}

@Composable
fun GlassCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val p = LocalPalette.current
    Column(
        modifier
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(listOf(p.cardTop, p.card)))
            // The cyan-to-green glowing edge from his design.
            .border(1.5.dp, Brush.linearGradient(listOf(p.accent, p.accent2)), RoundedCornerShape(24.dp))
            .padding(16.dp),
        content = content
    )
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


/**
 * His four-tab bar: الرئيسية، المكافآت، بريميوم، الإعدادات, with the active tab in
 * a raised pill and a dot on المكافآت.
 */
@Composable
fun AppTabBar(selected: Int, onSelect: (Int) -> Unit, rewardsDot: Boolean = true) {
    val p = LocalPalette.current
    Row(
        Modifier
            .fillMaxWidth()
            .background(Color(0xFF061733))
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        TabItem(0, "الرئيسية", Icons.Filled.Home, selected == 0, false) { onSelect(0) }
        TabItem(1, "المكافآت", null, selected == 1, rewardsDot) { onSelect(1) }
        TabItem(2, "بريميوم", null, selected == 2, false) { onSelect(2) }
        TabItem(3, "الإعدادات", Icons.Filled.Settings, selected == 3, false) { onSelect(3) }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.TabItem(
    index: Int,
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector?,
    active: Boolean,
    dot: Boolean,
    onClick: () -> Unit
) {
    val p = LocalPalette.current
    Column(
        Modifier
            .weight(1f)
            .clip(RoundedCornerShape(18.dp))
            .background(if (active) p.accent.copy(alpha = 0.20f) else Color.Transparent)
            .border(
                if (active) 1.dp else 0.dp,
                if (active) p.accent.copy(alpha = 0.55f) else Color.Transparent,
                RoundedCornerShape(18.dp)
            )
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(contentAlignment = Alignment.TopEnd) {
            if (icon == null && index == 1) {
                // A gift box for المكافآت.
                Canvas(Modifier.size(22.dp)) {
                    val w = size.width
                    val h = size.height
                    val tint = if (active) p.accent else p.textDim
                    drawRoundRect(
                        color = tint,
                        topLeft = Offset(w * 0.12f, h * 0.42f),
                        size = Size(w * 0.76f, h * 0.46f),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.06f, w * 0.06f)
                    )
                    drawRoundRect(
                        color = tint,
                        topLeft = Offset(w * 0.06f, h * 0.30f),
                        size = Size(w * 0.88f, h * 0.14f),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.04f, w * 0.04f)
                    )
                    // the ribbon and the bow
                    drawRect(Color.Black.copy(alpha = 0.35f), topLeft = Offset(w * 0.46f, h * 0.30f), size = Size(w * 0.08f, h * 0.58f))
                    drawCircle(tint, radius = w * 0.09f, center = Offset(w * 0.40f, h * 0.22f))
                    drawCircle(tint, radius = w * 0.09f, center = Offset(w * 0.60f, h * 0.22f))
                }
            } else if (icon == null) {
                // A crown for بريميوم, drawn rather than borrowed from a set.
                Canvas(Modifier.size(22.dp)) {
                    val w = size.width
                    val h = size.height
                    val tint = if (active) p.accent else p.textDim
                    drawPath(
                        Path().apply {
                            moveTo(w * 0.06f, h * 0.84f)
                            lineTo(w * 0.12f, h * 0.24f)
                            lineTo(w * 0.33f, h * 0.54f)
                            lineTo(w * 0.50f, h * 0.14f)
                            lineTo(w * 0.67f, h * 0.54f)
                            lineTo(w * 0.88f, h * 0.24f)
                            lineTo(w * 0.94f, h * 0.84f)
                            close()
                        },
                        tint
                    )
                }
            } else {
                Icon(
                    icon,
                    contentDescription = label,
                    tint = if (active) p.accent else p.textDim,
                    modifier = Modifier.size(22.dp)
                )
            }
            if (dot) {
                Box(
                    Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFF43F5E))
                )
            }
        }
        Spacer(Modifier.height(3.dp))
        Text(
            label,
            color = if (active) p.accent else p.textDim,
            fontSize = 11.sp,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
        )
    }
}
