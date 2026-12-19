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
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mohamed.salih.nileshare.R
import com.mohamed.salih.nileshare.core.HistoryEntry
import com.mohamed.salih.nileshare.core.Prefs
import com.mohamed.salih.nileshare.core.ShareEngine

private val filters = listOf("all", "image", "video", "audio", "docs", "apk")

@Composable
private fun filterLabel(key: String): String = when (key) {
    "image" -> stringResource(R.string.filter_images)
    "video" -> stringResource(R.string.filter_video)
    "audio" -> stringResource(R.string.filter_audio)
    "docs" -> stringResource(R.string.filter_docs)
    "apk" -> stringResource(R.string.filter_apk)
    else -> stringResource(R.string.filter_all)
}

private fun mimeArray(filter: String): Array<String> = when (filter) {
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
    var filter by remember { mutableStateOf(prefs.filter) }
    var uris by remember { mutableStateOf<List<Uri>>(emptyList()) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { res ->
        if (res.isNotEmpty()) uris = (uris + res).distinct()
    }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Row(
            Modifier.fillMaxWidth().padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            filters.take(3).forEach { key ->
                FilterChip(selected = filter == key, onClick = { filter = key; prefs.filter = key }, label = { Text(filterLabel(key)) })
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            filters.drop(3).forEach { key ->
                FilterChip(selected = filter == key, onClick = { filter = key; prefs.filter = key }, label = { Text(filterLabel(key)) })
            }
        }
        Button(onClick = { picker.launch(mimeArray(filter)) }, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.card_files))
        }
        Spacer(Modifier.height(12.dp))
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
                if (uris.isNotEmpty()) {
                    ShareEngine.shareUris(ctx, uris, ShareEngine.mimeFor(filter), ctx.getString(R.string.action_share))
                    prefs.addHistory(HistoryEntry("files", ShareEngine.displayName(ctx, uris.first()), uris.size, System.currentTimeMillis()))
                    onDone()
                }
            },
            enabled = uris.isNotEmpty(),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(stringResource(R.string.action_share) + " (${uris.size})")
        }
    }
}
