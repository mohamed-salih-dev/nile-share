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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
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

private fun catColor(key: String): Color = categoryColor(key)

@Composable
fun MyFilesScreen(prefs: Prefs, onSend: (List<Uri>) -> Unit) {
    val ctx = LocalContext.current
    val p = LocalPalette.current
    val store = remember { FileStore(ctx) }
    var source by remember { mutableIntStateOf(0) } // 0 device, 1 received, 2 sent
    var cat by remember { mutableStateOf("image") }
    var mode by remember { mutableIntStateOf(0) } // 0 = items of this type, 1 = folders
    var query by remember { mutableStateOf("") }
    var tick by remember { mutableIntStateOf(0) }
    var files by remember { mutableStateOf(store.list("in")) }
    var actionItem by remember { mutableStateOf<MediaItem?>(null) }
    var actionApp by remember { mutableStateOf<AppEntry?>(null) }
    var launchError by remember { mutableStateOf<String?>(null) }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { tick++ }
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { res ->
        if (res.isNotEmpty()) onSend(res)
    }

    val cats = listOf(
        "all" to R.string.myfiles_all,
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

    val media: List<MediaItem> = remember(cat, source, tick) {
        if (source != 0 || cat == "apk") emptyList() else when (cat) {
            "all" -> MediaLibrary.photos(ctx) + MediaLibrary.videos(ctx) +
                MediaLibrary.audio(ctx) + MediaLibrary.documents(ctx) + MediaLibrary.apkFiles(ctx)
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
                        Button(onClick = {
                            launchError = null
                            safeLaunch({ launchError = it }) { permLauncher.launch(missing.toTypedArray()) }
                        }) {
                            Text(stringResource(R.string.myfiles_allow))
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = {
                        launchError = null
                        safeLaunch({ launchError = it }) { filePicker.launch(arrayOf("*/*")) }
                    }) {
                        Text(stringResource(R.string.myfiles_pick_file))
                    }
                }
                if (cat == "apk") {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 74.dp),
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentPadding = PaddingValues(bottom = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(apps, key = { it.pkg }) { app ->
                            AppTile(app, false) { actionApp = app }
                        }
                        items(apks, key = { it.uri.toString() }) { item ->
                            MediaTile(item, false) { actionItem = item }
                        }
                        if (apps.isEmpty() && apks.isEmpty()) {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                Text(stringResource(R.string.myfiles_apk_hint), style = MaterialTheme.typography.bodySmall, color = p.textDim)
                            }
                        }
                    }
                } else {
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        NeonChip(stringResource(R.string.view_grid), mode == 0, { mode = 0 }, p.accent)
                        NeonChip(stringResource(R.string.view_folders), mode == 1, { mode = 1 }, categoryColor("docs"))
                    }
                    if (mode == 0) {
                        if (media.isEmpty() && missing.isEmpty()) {
                            Text(stringResource(R.string.myfiles_no_files), style = MaterialTheme.typography.bodySmall, color = p.textDim)
                        }
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 74.dp),
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            contentPadding = PaddingValues(bottom = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(media, key = { it.uri.toString() }) { item ->
                                MediaTile(item, false) { actionItem = item }
                            }
                        }
                    } else {
                        FolderBrowser(
                            category = cat,
                            selected = emptyList(),
                            onToggle = { },
                            onOpenItem = { actionItem = it },
                            refreshKey = tick,
                            modifier = Modifier.weight(1f).fillMaxWidth()
                        )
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

    val item = actionItem
    if (item != null) {
        AlertDialog(
            onDismissRequest = { actionItem = null },
            title = { Text(item.name, style = MaterialTheme.typography.titleSmall) },
            text = { Text(human(item.size), style = MaterialTheme.typography.bodySmall) },
            confirmButton = {
                TextButton(onClick = {
                    onSend(listOf(item.uri))
                    actionItem = null
                }) { Text(stringResource(R.string.action_send)) }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        ShareEngine.shareUris(ctx, listOf(item.uri), item.mime, ctx.getString(R.string.action_share))
                        actionItem = null
                    }) { Text(stringResource(R.string.action_share)) }
                    TextButton(onClick = {
                        try {
                            val i = Intent(Intent.ACTION_VIEW).setDataAndType(item.uri, item.mime)
                                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                            ctx.startActivity(i)
                        } catch (e: Exception) {
                            // no viewer
                        }
                        actionItem = null
                    }) { Text(stringResource(R.string.action_open)) }
                }
            }
        )
    }

    val app = actionApp
    if (app != null) {
        AlertDialog(
            onDismissRequest = { actionApp = null },
            title = { Text(app.label, style = MaterialTheme.typography.titleSmall) },
            confirmButton = {
                TextButton(onClick = {
                    AppsRepo.apkUri(ctx, app.pkg)?.let { uri -> onSend(listOf(uri)) }
                    actionApp = null
                }) { Text(stringResource(R.string.action_send)) }
            },
            dismissButton = {
                TextButton(onClick = {
                    ShareEngine.shareText(ctx, AppsRepo.playLink(app.pkg), ctx.getString(R.string.action_share))
                    actionApp = null
                }) { Text(stringResource(R.string.apps_share_link)) }
            }
        )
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
