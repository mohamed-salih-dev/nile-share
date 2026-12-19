package com.mohamed.salih.nileshare.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.mohamed.salih.nileshare.R
import com.mohamed.salih.nileshare.core.FileStore
import com.mohamed.salih.nileshare.core.Prefs
import com.mohamed.salih.nileshare.core.ShareEngine
import com.mohamed.salih.nileshare.core.StoredFile

private fun human(bytes: Long): String = when {
    bytes >= 1_048_576 -> String.format("%.1f MB", bytes / 1_048_576.0)
    bytes >= 1024 -> String.format("%.0f KB", bytes / 1024.0)
    else -> "$bytes B"
}

@Composable
fun MyFilesScreen(prefs: Prefs) {
    val ctx = LocalContext.current
    val p = LocalPalette.current
    val store = remember { FileStore(ctx) }
    var files by remember { mutableStateOf(store.list("in")) }
    var query by remember { mutableStateOf("") }
    var cat by remember { mutableStateOf("all") }
    var showSent by remember { mutableStateOf(false) }

    val cats = listOf(
        "all" to R.string.myfiles_all,
        "image" to R.string.filter_images,
        "video" to R.string.filter_video,
        "apk" to R.string.filter_apk,
        "docs" to R.string.filter_docs,
        "audio" to R.string.filter_audio
    )

    val shown: List<StoredFile> = files.filter { f ->
        (cat == "all" || f.category == cat) && (query.isBlank() || f.name.contains(query, ignoreCase = true))
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = !showSent, onClick = { showSent = false }, label = { Text(stringResource(R.string.myfiles_received)) })
            FilterChip(selected = showSent, onClick = { showSent = true }, label = { Text(stringResource(R.string.myfiles_sent)) })
        }
        Spacer(Modifier.height(8.dp))
        if (!showSent) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text(stringResource(R.string.myfiles_search)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                cats.take(3).forEach { (key, label) ->
                    FilterChip(selected = cat == key, onClick = { cat = key }, label = { Text(stringResource(label)) })
                }
            }
            Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                cats.drop(3).forEach { (key, label) ->
                    FilterChip(selected = cat == key, onClick = { cat = key }, label = { Text(stringResource(label)) })
                }
            }
            if (shown.isEmpty()) {
                Text(stringResource(R.string.myfiles_empty), style = MaterialTheme.typography.bodyMedium, color = p.textDim)
            } else {
                LazyColumn(contentPadding = PaddingValues(bottom = 12.dp)) {
                    items(shown) { f ->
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
                                TextButton(onClick = {
                                    store.delete(f)
                                    files = store.list("in")
                                }) { Text(stringResource(R.string.action_delete)) }
                            }
                        }
                    }
                }
            }
        } else {
            val history = prefs.history()
            if (history.isEmpty()) {
                Text(stringResource(R.string.myfiles_empty), style = MaterialTheme.typography.bodyMedium, color = p.textDim)
            } else {
                LazyColumn(contentPadding = PaddingValues(bottom = 12.dp)) {
                    items(history) { h ->
                        GlassCard(Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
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
}
