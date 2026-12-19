package com.mohamed.salih.nileshare.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.mohamed.salih.nileshare.R
import com.mohamed.salih.nileshare.core.CryptoBox
import com.mohamed.salih.nileshare.core.HistoryEntry
import com.mohamed.salih.nileshare.core.Prefs
import com.mohamed.salih.nileshare.core.ShareEngine
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val filters = listOf("all", "image", "video", "audio", "docs", "apk")

@Composable
internal fun filterLabel(key: String): String = when (key) {
    "image" -> stringResource(R.string.filter_images)
    "video" -> stringResource(R.string.filter_video)
    "audio" -> stringResource(R.string.filter_audio)
    "docs" -> stringResource(R.string.filter_docs)
    "apk" -> stringResource(R.string.filter_apk)
    else -> stringResource(R.string.filter_all)
}

internal fun mimeArray(filter: String): Array<String> = when (filter) {
    "image" -> arrayOf("image/*")
    "video" -> arrayOf("video/*")
    "audio" -> arrayOf("audio/*")
    "apk" -> arrayOf("application/vnd.android.package-archive")
    "docs" -> arrayOf(
        "application/pdf",
        "application/msword",
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        "application/vnd.ms-excel",
        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
        "text/*"
    )
    else -> arrayOf("*/*")
}

@Composable
fun FilesScreen(prefs: Prefs, onDone: () -> Unit) {
    val ctx = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    var filter by remember { mutableStateOf(prefs.filter) }
    var uris by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var encrypt by remember { mutableStateOf(false) }
    var keyText by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var showKey by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { res ->
        if (res.isNotEmpty()) uris = (uris + res).distinct()
    }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            filters.take(3).forEach { key ->
                FilterChip(selected = filter == key, onClick = { filter = key; prefs.filter = key }, label = { Text(filterLabel(key)) })
            }
        }
        Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            filters.drop(3).forEach { key ->
                FilterChip(selected = filter == key, onClick = { filter = key; prefs.filter = key }, label = { Text(filterLabel(key)) })
            }
        }
        Button(onClick = { picker.launch(mimeArray(filter)) }, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.card_files))
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.encrypt_label), modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            Switch(checked = encrypt, onCheckedChange = { encrypt = it })
        }
        if (encrypt) {
            OutlinedTextField(
                value = keyText,
                onValueChange = { keyText = it },
                label = { Text(stringResource(R.string.encrypt_key)) },
                placeholder = { Text(stringResource(R.string.encrypt_hint)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            TextButton(onClick = { keyText = CryptoBox.generateKey() }) {
                Text(stringResource(R.string.encrypt_generate))
            }
        }
        HorizontalDivider()
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(vertical = 8.dp)) {
            items(uris) { uri ->
                Text(
                    ShareEngine.displayName(ctx, uri),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                )
            }
        }
        Button(
            onClick = {
                if (uris.isEmpty()) return@Button
                if (!encrypt) {
                    ShareEngine.shareUris(ctx, uris, ShareEngine.mimeFor(filter), ctx.getString(R.string.action_share))
                    prefs.addHistory(HistoryEntry("files", ShareEngine.displayName(ctx, uris.first()), uris.size, System.currentTimeMillis()))
                    onDone()
                    return@Button
                }
                val key = if (keyText.isBlank()) CryptoBox.generateKey() else keyText
                busy = true
                scope.launch {
                    val sealed = withContext(Dispatchers.IO) {
                        val dir = File(ctx.cacheDir, "shared").apply { mkdirs() }
                        uris.mapNotNull { uri ->
                            try {
                                val name = ShareEngine.displayName(ctx, uri)
                                val out = File(dir, name + "." + CryptoBox.EXT)
                                ctx.contentResolver.openInputStream(uri)?.use { input ->
                                    CryptoBox.seal(input, out, key)
                                }
                                FileProvider.getUriForFile(ctx, ctx.packageName + ".fileprovider", out)
                            } catch (e: Exception) {
                                null
                            }
                        }
                    }
                    busy = false
                    if (sealed.isNotEmpty()) {
                        ShareEngine.shareUris(ctx, sealed, "*/*", ctx.getString(R.string.action_share))
                        prefs.addHistory(HistoryEntry("encrypted", ShareEngine.displayName(ctx, uris.first()), sealed.size, System.currentTimeMillis()))
                        keyText = key
                        showKey = key
                    }
                }
            },
            enabled = uris.isNotEmpty() && !busy,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                if (busy) stringResource(R.string.encrypt_working)
                else stringResource(R.string.action_share) + " (${uris.size})"
            )
        }
    }

    val shown = showKey
    if (shown != null) {
        AlertDialog(
            onDismissRequest = { showKey = null; onDone() },
            title = { Text(stringResource(R.string.encrypt_key_title)) },
            text = {
                Column {
                    Text(stringResource(R.string.encrypt_key_body), style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(8.dp))
                    SelectionContainer { Text(shown, style = MaterialTheme.typography.titleMedium) }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    clipboard.setText(AnnotatedString(shown))
                    showKey = null
                    onDone()
                }) { Text(stringResource(R.string.action_copy)) }
            },
            dismissButton = {
                TextButton(onClick = { showKey = null; onDone() }) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }
}
