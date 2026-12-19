package com.mohamed.salih.nileshare.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mohamed.salih.nileshare.R
import com.mohamed.salih.nileshare.core.HistoryEntry
import com.mohamed.salih.nileshare.core.Prefs
import com.mohamed.salih.nileshare.core.ShareEngine

private data class Cat(val key: String, val label: Int, val icon: Int, val color: Color, val mime: Array<String>)

@Composable
fun SendScreen(prefs: Prefs, onDone: () -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val p = LocalPalette.current
    var picked by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var cat by remember { mutableStateOf<String?>(null) }

    val cats = listOf(
        Cat("image", R.string.tile_images, R.drawable.ic_photo, Color(0xFF7C3AED), arrayOf("image/*")),
        Cat("video", R.string.tile_videos, R.drawable.ic_video, Color(0xFF22C55E), arrayOf("video/*")),
        Cat("apk", R.string.tile_apk, R.drawable.ic_apps, Color(0xFFF97316), arrayOf("application/vnd.android.package-archive")),
        Cat("docs", R.string.tile_docs, R.drawable.ic_doc, Color(0xFF2563EB), arrayOf("application/pdf", "text/*", "application/msword", "application/vnd.openxmlformats-officedocument.wordprocessingml.document")),
        Cat("audio", R.string.tile_audio, R.drawable.ic_audio, Color(0xFF14B8A6), arrayOf("audio/*")),
        Cat("all", R.string.myfiles_all, R.drawable.ic_folder, Color(0xFF8B5CF6), arrayOf("*/*"))
    )

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { res ->
        if (res.isNotEmpty()) picked = (picked + res).distinct()
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Text(
            stringResource(R.string.send_pick_hint),
            style = MaterialTheme.typography.bodySmall,
            color = p.textDim,
            modifier = Modifier.padding(vertical = 8.dp)
        )
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(cats) { c ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(p.card)
                        .border(1.dp, if (cat == c.key) c.color else p.cardBorder, RoundedCornerShape(18.dp))
                        .clickable {
                            cat = c.key
                            picker.launch(c.mime)
                        }
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Brush.linearGradient(listOf(c.color, c.color.copy(alpha = 0.55f)))),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(painterResource(c.icon), contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
                    }
                    Spacer(Modifier.width(14.dp))
                    Text(stringResource(c.label), style = MaterialTheme.typography.titleSmall, color = p.text, modifier = Modifier.weight(1f))
                }
            }
            if (picked.isNotEmpty()) {
                item {
                    Text(
                        stringResource(R.string.send_selected, picked.size),
                        style = MaterialTheme.typography.titleSmall,
                        color = p.accent,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
                items(picked) { uri ->
                    Text(
                        ShareEngine.displayName(ctx, uri),
                        style = MaterialTheme.typography.bodySmall,
                        color = p.textDim,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                }
            }
        }
        Button(
            onClick = {
                if (picked.isNotEmpty()) {
                    ShareEngine.shareUris(ctx, picked, "*/*", ctx.getString(R.string.send_title))
                    prefs.addHistory(HistoryEntry("files", ShareEngine.displayName(ctx, picked.first()), picked.size, System.currentTimeMillis()))
                    onDone()
                }
            },
            enabled = picked.isNotEmpty(),
            modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
        ) {
            Text(stringResource(R.string.send_continue) + " (${picked.size})")
        }
    }
}
