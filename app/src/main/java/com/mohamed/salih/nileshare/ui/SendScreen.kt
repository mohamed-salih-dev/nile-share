package com.mohamed.salih.nileshare.ui

import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import com.mohamed.salih.nileshare.R
import com.mohamed.salih.nileshare.core.AppEntry
import com.mohamed.salih.nileshare.core.AppsRepo
import com.mohamed.salih.nileshare.core.MediaItem
import com.mohamed.salih.nileshare.core.MediaLibrary
import com.mohamed.salih.nileshare.core.Prefs

@Composable
fun SendScreen(prefs: Prefs, onContinue: (List<Uri>) -> Unit) {
    val ctx = LocalContext.current
    val p = LocalPalette.current
    var cat by remember { mutableStateOf("image") }
    var tick by remember { mutableIntStateOf(0) }
    var pickedUris by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var pickedApps by remember { mutableStateOf<List<String>>(emptyList()) }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { tick++ }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { res ->
        if (res.isNotEmpty()) pickedUris = (pickedUris + res).distinct()
    }

    val cats = listOf(
        "image" to R.string.filter_images,
        "video" to R.string.filter_video,
        "audio" to R.string.filter_audio,
        "docs" to R.string.filter_docs,
        "apk" to R.string.filter_apk
    )

    val missing = MediaLibrary.permissionsFor(cat).filter {
        ContextCompat.checkSelfPermission(ctx, it) != PackageManager.PERMISSION_GRANTED
    }

    val media: List<MediaItem> = remember(cat, tick) {
        if (cat == "apk") emptyList() else when (cat) {
            "image" -> MediaLibrary.photos(ctx)
            "video" -> MediaLibrary.videos(ctx)
            "audio" -> MediaLibrary.audio(ctx)
            else -> MediaLibrary.documents(ctx)
        }
    }
    val apps: List<AppEntry> = remember(cat) { if (cat == "apk") AppsRepo.installed(ctx) else emptyList() }
    val apks: List<MediaItem> = remember(cat, tick) { if (cat == "apk") MediaLibrary.apkFiles(ctx) else emptyList() }
    val total = pickedUris.size + pickedApps.size

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            cats.take(3).forEach { (key, label) ->
                NeonChip(stringResource(label), cat == key, { cat = key }, categoryColor(key))
            }
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            cats.drop(3).forEach { (key, label) ->
                NeonChip(stringResource(label), cat == key, { cat = key }, categoryColor(key))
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
            Spacer(Modifier.height(8.dp))
        }

        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 12.dp)) {
            item {
                TextButton(onClick = {
                    picker.launch(
                        when (cat) {
                            "image" -> arrayOf("image/*")
                            "video" -> arrayOf("video/*")
                            "audio" -> arrayOf("audio/*")
                            "apk" -> arrayOf("application/vnd.android.package-archive")
                            else -> arrayOf("*/*")
                        }
                    )
                }) { Text(stringResource(R.string.myfiles_pick_file)) }
            }
            if (cat == "apk") {
                items(apps) { app ->
                    val checked = pickedApps.contains(app.pkg)
                    GlassCard(
                        Modifier.fillMaxWidth().padding(bottom = 10.dp).clickable {
                            pickedApps = if (checked) pickedApps - app.pkg else pickedApps + app.pkg
                        }
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            val bmp = remember(app.pkg) { app.icon.toBitmap(72, 72).asImageBitmap() }
                            Image(bmp, contentDescription = null, modifier = Modifier.size(36.dp))
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(app.label, style = MaterialTheme.typography.bodyMedium, color = p.text, maxLines = 1)
                                Text("تطبيق متسطّب", style = MaterialTheme.typography.bodySmall, color = p.textDim)
                            }
                            SelectDot(checked)
                        }
                    }
                }
                items(apks) { item ->
                    val checked = pickedUris.contains(item.uri)
                    MediaSelectRow(item, checked) {
                        pickedUris = if (checked) pickedUris - item.uri else pickedUris + item.uri
                    }
                }
                if (apps.isEmpty() && apks.isEmpty()) {
                    item { Text(stringResource(R.string.myfiles_apk_hint), style = MaterialTheme.typography.bodySmall, color = p.textDim) }
                }
            } else if (media.isEmpty() && missing.isEmpty()) {
                item { Text(stringResource(R.string.myfiles_no_files), style = MaterialTheme.typography.bodySmall, color = p.textDim) }
            } else {
                items(media) { item ->
                    val checked = pickedUris.contains(item.uri)
                    MediaSelectRow(item, checked) {
                        pickedUris = if (checked) pickedUris - item.uri else pickedUris + item.uri
                    }
                }
            }
        }

        Button(
            onClick = {
                val uris = pickedUris + pickedApps.mapNotNull { AppsRepo.apkUri(ctx, it) }
                if (uris.isNotEmpty()) onContinue(uris)
            },
            enabled = total > 0,
            modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
        ) {
            Text(stringResource(R.string.send_continue) + " ($total)")
        }
    }
}

@Composable
private fun SelectDot(checked: Boolean) {
    val p = LocalPalette.current
    if (checked) {
        Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = p.accent2, modifier = Modifier.size(24.dp))
    } else {
        Box(
            Modifier
                .size(22.dp)
                .background(p.cardBorder, CircleShape)
        )
    }
}

@Composable
private fun MediaSelectRow(item: MediaItem, checked: Boolean, onToggle: () -> Unit) {
    val p = LocalPalette.current
    GlassCard(Modifier.fillMaxWidth().padding(bottom = 10.dp).clickable(onClick = onToggle)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(item.name, style = MaterialTheme.typography.bodyMedium, color = p.text, maxLines = 1, fontWeight = if (checked) FontWeight.SemiBold else FontWeight.Normal)
                Text(humanSize(item.size), style = MaterialTheme.typography.bodySmall, color = p.textDim)
            }
            SelectDot(checked)
        }
    }
}
