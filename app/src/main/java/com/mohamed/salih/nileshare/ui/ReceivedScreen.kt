package com.mohamed.salih.nileshare.ui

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mohamed.salih.nileshare.core.FileStore
import com.mohamed.salih.nileshare.core.StoredFile
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun recSize(bytes: Long): String = when {
    bytes >= 1_073_741_824 -> String.format("%.2f GB", bytes / 1_073_741_824.0)
    bytes >= 1_048_576 -> String.format("%.1f MB", bytes / 1_048_576.0)
    bytes >= 1024 -> String.format("%.0f KB", bytes / 1024.0)
    else -> "$bytes B"
}

private val chips = listOf("الكل" to "all", "الصور" to "image", "الفيديو" to "video", "الملفات" to "docs")

private fun badge(name: String): String = name.substringAfterLast('.', "?").uppercase().take(3)

private fun badgeColor(name: String): Color = when (name.substringAfterLast('.', "").lowercase()) {
    "jpg", "jpeg", "png", "webp" -> Color(0xFF2FBF71)
    "mp4", "mkv", "mov" -> Color(0xFFE23B3B)
    "pdf" -> Color(0xFFE23B3B)
    "zip", "rar" -> Color(0xFF2F6BFF)
    "apk" -> Color(0xFF2FBF71)
    "txt", "doc", "docx" -> Color(0xFF2F6BFF)
    else -> Color(0xFF8E7BFF)
}

/**
 * «ملفاتي المستلمة» from his mockup: search, the type chips, one row per file
 * with its icon, name, size and time, and «مسح الكل».
 */
@Composable
fun ReceivedScreen(prefs: com.mohamed.salih.nileshare.core.Prefs) {
    val p = LocalPalette.current
    val ctx = LocalContext.current
    val store = remember { FileStore(ctx) }
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("all") }
    var version by remember { mutableStateOf(0) }
    var confirmClear by remember { mutableStateOf(false) }
    var menuFor by remember { mutableStateOf<StoredFile?>(null) }

    val files = remember(version, query, filter) {
        store.list("in").filter { f ->
            (query.isBlank() || f.name.contains(query, ignoreCase = true)) &&
                (filter == "all" || f.category == filter)
        }
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(6.dp))
        // Search.
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(Color.White)
                .border(1.dp, p.cardBorder, RoundedCornerShape(18.dp))
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("🔍", fontSize = 14.sp)
            Spacer(Modifier.width(8.dp))
            Box(Modifier.weight(1f)) {
                if (query.isEmpty()) {
                    Text("ابحث عن ملف", style = MaterialTheme.typography.bodySmall, color = p.textDim)
                }
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = p.text),
                    cursorBrush = SolidColor(MockBlue),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(chips) { (label, key) ->
                val selected = filter == key
                Box(
                    Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (selected) MockBlue else Color.White)
                        .border(1.dp, if (selected) MockBlue else p.cardBorder, RoundedCornerShape(16.dp))
                        .clickable { filter = key }
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Text(
                        label,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (selected) Color.White else p.textDim
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        if (files.isEmpty()) {
            Box(Modifier.fillMaxWidth().padding(top = 40.dp), contentAlignment = Alignment.Center) {
                Text(
                    "مفيش ملفات مستلمة لسه",
                    style = MaterialTheme.typography.bodyMedium,
                    color = p.textDim,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(files) { f ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color.White)
                            .border(1.dp, p.cardBorder, RoundedCornerShape(18.dp))
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(badgeColor(f.name).copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(badge(f.name), color = badgeColor(f.name), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(f.name, style = MaterialTheme.typography.bodyMedium, color = p.text, maxLines = 1)
                            Text(
                                recSize(f.size),
                                style = MaterialTheme.typography.labelSmall,
                                color = p.textDim
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(f.time)),
                                style = MaterialTheme.typography.labelSmall,
                                color = p.textDim
                            )
                            Spacer(Modifier.height(2.dp))
                            Text("⋮", color = p.textDim, fontSize = 16.sp, modifier = Modifier.clickable { menuFor = f })
                        }
                    }
                }
                item { Spacer(Modifier.height(8.dp)) }
            }
        }

        Spacer(Modifier.height(8.dp))
        if (files.isNotEmpty()) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .clip(RoundedCornerShape(26.dp))
                    .background(Color.White)
                    .border(1.dp, p.cardBorder, RoundedCornerShape(26.dp))
                    .clickable { confirmClear = true },
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("🗑", fontSize = 14.sp)
                    Spacer(Modifier.width(8.dp))
                    Text("مسح الكل", color = MockRed, fontWeight = FontWeight.Bold)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("مسح كل الملفات المستلمة؟") },
            text = { Text("هيتشال ${files.size} ملف من التطبيق. مش هيتمسح حاجة من باقي الجهاز.") },
            confirmButton = {
                TextButton(onClick = {
                    files.forEach { store.delete(it) }
                    confirmClear = false
                    version++
                }) { Text("امسح", color = MockRed) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text("رجوع") }
            }
        )
    }

    val target = menuFor
    if (target != null) {
        AlertDialog(
            onDismissRequest = { menuFor = null },
            title = { Text(target.name, style = MaterialTheme.typography.titleSmall) },
            text = { Text(recSize(target.size), style = MaterialTheme.typography.bodySmall) },
            confirmButton = {
                TextButton(onClick = {
                    store.delete(target)
                    menuFor = null
                    version++
                }) { Text("امسح الملف", color = MockRed) }
            },
            dismissButton = {
                TextButton(onClick = { menuFor = null }) { Text("رجوع") }
            }
        )
    }
}
