package com.mohamed.salih.nileshare.ui

import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.graphics.drawable.toBitmap
import com.mohamed.salih.nileshare.R
import com.mohamed.salih.nileshare.core.AppEntry
import com.mohamed.salih.nileshare.core.AppsRepo
import com.mohamed.salih.nileshare.core.FileStore
import com.mohamed.salih.nileshare.core.MediaItem
import com.mohamed.salih.nileshare.core.MediaLibrary
import com.mohamed.salih.nileshare.core.Prefs
import com.mohamed.salih.nileshare.core.ShareEngine
import com.mohamed.salih.nileshare.core.StoredFile

private fun human(bytes: Long): String = when {
    bytes >= 1_073_741_824 -> String.format("%.2f GB", bytes / 1_073_741_824.0)
    bytes >= 1_048_576 -> String.format("%.1f MB", bytes / 1_048_576.0)
    bytes >= 1024 -> String.format("%.0f KB", bytes / 1024.0)
    else -> "$bytes B"
}

private fun catColor(key: String): Color = when (key) {
    "image" -> Color(0xFF7C3AED)
    "video" -> Color(0xFF22C55E)
    "apk" -> Color(0xFFF97316)
    "docs" -> Color(0xFF2563EB)
    "audio" -> Color(0xFF14B8A6)
    else -> Color(0xFF0EA5E9)
}

@Composable
fun MyFilesScreen(prefs: Prefs, onSend: (List<Uri>) -> Unit) {
    val ctx = LocalContext.current
    val p = LocalPalette.current
    val store = remember { FileStore(ctx) }
    var source by remember { mutableIntStateOf(0) } // 0 device, 1 received, 2 sent
    var cat by remember { mutableStateOf("image") }
    var query by remember { mutableStateOf("") }
    var tick by remember { mutableIntStateOf(0) }
    var files by remember { mutableStateOf(store.list("in")) }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { tick++ }
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { res ->
        if (res.isNotEmpty()) onSend(res)
    }

    val cats = listOf(
        "image" to R.string.filter_images,
        "video" to R.string.filter_video,
        "audio" to R.string.filter_audio,
        "docs" to R.string.filter_docs,
        "apk" to R.string.filter_apk
    )

    val needed = MediaLibrary.permissionsFor(cat)
    val missing = needed.filter {
        ContextCompat.checkSelfPermission(ctx, it) != PackageManager.PERMISSION_GRANTED
    }

    val media: List<MediaItem> = remember(cat, source, tick, query) {
        if (source != 0 || cat == "apk") emptyList() else when (cat) {
            "image" -> MediaLibrary.photos(ctx)
            "video" -> MediaLibrary.videos(ctx)
            "audio" -> MediaLibrary.audio(ctx)
            else -> MediaLibrary.documents(ctx)
        }
    }
    val apps: List<AppEntry> = remember(cat, source) {
        if (source == 0 && cat == "apk") AppsRepo.installed(ctx) else emptyList()
    }
    val apks: List<MediaItem> = remember(cat, source, tick) {
        if (source == 0 && cat == "apk") MediaLibrary.apkFiles(ctx) else emptyList()
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Text(
            stringResource(R.string.myfiles_title),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.ExtraBold,
            color = p.text,
            modifier = Modifier.padding(top = 12.dp, bottom = 10.dp)
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NeonChip(stringResource(R.string.myfiles_device), source == 0, { source = 0 }, p.accent)
            NeonChip(stringResource(R.string.myfiles_received), source == 1, { source = 1 }, p.accent2)
            NeonChip(stringResource(R.string.myfiles_sent), source == 2, { source = 2 }, Color(0xFF7C3AED))
        }
        Spacer(Modifier.height(12.dp))

        when (source) {
            0 -> {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    cats.take(3).forEach { (key, label) ->
                        NeonChip(stringResource(label), cat == key, { cat = key }, catColor(key))
                    }
                }
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    cats.drop(3).forEach { (key, label) ->
                        NeonChip(stringResource(label), cat == key, { cat = key }, catColor(key))
                    }
                }
                if (missing.isNotEmpty() && cat != "apk") {
                    GlassCard(Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.myfiles_need_perm), style = MaterialTheme.typography.bodySmall, color = p.textDim)
                        Spacer(Modifier.height(10.dp))
                        Button(onClick = { permLauncher.launch(missing.toTypedArray()) }) {
                            Text(stringResource(R.string.myfiles_allow))
                        }
                    }
                } else if (cat == "apk") {
                    LazyColumn(contentPadding = PaddingValues(bottom = 16.dp)) {
                        item {
                            TextButton(onClick = { filePicker.launch(arrayOf("application/vnd.android.package-archive")) }) {
                                Text(stringResource(R.string.myfiles_pick_file))
                            }
                        }
                        items(apps) { app ->
                            GlassCard(Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    val bmp = remember(app.pkg) { app.icon.toBitmap(72, 72).asImageBitmap() }
                                    Image(bmp, contentDescription = null, modifier = Modifier.size(36.dp))
                                    Spacer(Modifier.width(10.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(app.label, style = MaterialTheme.typography.bodyMedium, color = p.text)
                                        Text("تطبيق متسطّب", style = MaterialTheme.typography.bodySmall, color = p.textDim)
                                    }
                                }
                                Row {
                                    TextButton(onClick = {
                                        ShareEngine.shareText(ctx, AppsRepo.playLink(app.pkg), ctx.getString(R.string.action_share))
                                    }) { Text(stringResource(R.string.apps_share_link)) }
                                    TextButton(onClick = { ShareEngine.shareApk(ctx, app.pkg) }) {
                                        Text(stringResource(R.string.action_send))
                                    }
                                }
                            }
                        }
                        items(apks) { item ->
                            MediaRow(item, onSend = { onSend(listOf(item.uri)) }, onShare = {
                                ShareEngine.shareUris(ctx, listOf(item.uri), item.mime, ctx.getString(R.string.action_share))
                            })
                        }
                        if (apps.isEmpty() && apks.isEmpty()) {
                            item { Text(stringResource(R.string.myfiles_apk_hint), style = MaterialTheme.typography.bodySmall, color = p.textDim) }
                        }
                    }
                } else if (media.isEmpty()) {
                    Text(stringResource(R.string.myfiles_no_files), style = MaterialTheme.typography.bodySmall, color = p.textDim)
                } else {
                    LazyColumn(contentPadding = PaddingValues(bottom = 16.dp)) {
                        items(media) { item ->
                            MediaRow(item, onSend = { onSend(listOf(item.uri)) }, onShare = {
                                ShareEngine.shareUris(ctx, listOf(item.uri), item.mime, ctx.getString(R.string.action_share))
                            })
                        }
                    }
                }
            }
            1 -> {
                if (files.isEmpty()) {
                    Text(stringResource(R.string.myfiles_empty), style = MaterialTheme.typography.bodyMedium, color = p.textDim)
                } else {
                    LazyColumn(contentPadding = PaddingValues(bottom = 16.dp)) {
                        items(files) { f -> StoredRow(ctx, f, onDelete = { store.delete(f); files = store.list("in") }) }
                    }
                }
            }
            else -> {
                val history = prefs.history()
                if (history.isEmpty()) {
                    Text(stringResource(R.string.myfiles_empty), style = MaterialTheme.typography.bodyMedium, color = p.textDim)
                } else {
                    LazyColumn(contentPadding = PaddingValues(bottom = 16.dp)) {
                        items(history) { h ->
                            GlassCard(Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
                                Text(h.title, style = MaterialTheme.typography.bodyMedium, color = p.text)
                                Text("${h.count} · ${android.text.format.DateUtils.getRelativeTimeSpanString(h.time, System.currentTimeMillis(), android.text.format.DateUtils.MINUTE_IN_MILLIS)}", style = MaterialTheme.typography.bodySmall, color = p.textDim)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MediaRow(item: MediaItem, onSend: () -> Unit, onShare: () -> Unit) {
    val p = LocalPalette.current
    GlassCard(Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
        Text(item.name, style = MaterialTheme.typography.bodyMedium, color = p.text, maxLines = 1)
        Text(human(item.size), style = MaterialTheme.typography.bodySmall, color = p.textDim)
        Row {
            TextButton(onClick = onSend) { Text(stringResource(R.string.action_send)) }
            TextButton(onClick = onShare) { Text(stringResource(R.string.action_share)) }
        }
    }
}

@Composable
private fun StoredRow(ctx: android.content.Context, f: StoredFile, onDelete: () -> Unit) {
    val p = LocalPalette.current
    GlassCard(Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
        Text(f.name, style = MaterialTheme.typography.bodyMedium, color = p.text)
        Text(human(f.size), style = MaterialTheme.typography.bodySmall, color = p.textDim)
        Row {
            TextButton(onClick = {
                try {
                    val uri: Uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".fileprovider", f.file)
                    val i = Intent(Intent.ACTION_VIEW).setDataAndType(uri, f.mime)
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                    ctx.startActivity(i)
                } catch (e: Exception) {
                    // no app can open it
                }
            }) { Text(stringResource(R.string.action_open)) }
            TextButton(onClick = {
                val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".fileprovider", f.file)
                ShareEngine.shareUris(ctx, listOf(uri), f.mime, ctx.getString(R.string.action_share))
            }) { Text(stringResource(R.string.action_share)) }
            TextButton(onClick = onDelete) { Text(stringResource(R.string.action_delete)) }
        }
    }
}
