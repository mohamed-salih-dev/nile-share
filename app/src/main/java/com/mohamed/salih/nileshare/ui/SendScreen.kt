package com.mohamed.salih.nileshare.ui

import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.mohamed.salih.nileshare.R
import com.mohamed.salih.nileshare.core.AppEntry
import com.mohamed.salih.nileshare.core.AppsRepo
import com.mohamed.salih.nileshare.core.CryptoBox
import com.mohamed.salih.nileshare.core.MediaItem
import com.mohamed.salih.nileshare.core.MediaLibrary
import com.mohamed.salih.nileshare.core.Prefs
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SendScreen(prefs: Prefs, initialCat: String = "image", onContinue: (List<Uri>) -> Unit) {
    val ctx = LocalContext.current
    val p = LocalPalette.current
    var cat by remember { mutableStateOf(if (initialCat.isBlank()) "image" else initialCat) }
    var mode by remember { mutableIntStateOf(0) } // 0 = items of this type, 1 = folders
    var tick by remember { mutableIntStateOf(0) }
    var pickedUris by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var pickedApps by remember { mutableStateOf<List<String>>(emptyList()) }
    var encrypt by remember { mutableStateOf(prefs.encryptByDefault) }
    var keyText by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var showKey by remember { mutableStateOf<String?>(null) }
    var launchError by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { tick++ }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { res ->
        if (res.isNotEmpty()) pickedUris = (pickedUris + res).distinct()
    }

    val cats = listOf(
        "all" to R.string.myfiles_all,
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
            "all" -> MediaLibrary.photos(ctx) + MediaLibrary.videos(ctx) +
                MediaLibrary.audio(ctx) + MediaLibrary.documents(ctx) + MediaLibrary.apkFiles(ctx)
            "image" -> MediaLibrary.photos(ctx)
            "video" -> MediaLibrary.videos(ctx)
            "audio" -> MediaLibrary.audio(ctx)
            else -> MediaLibrary.documents(ctx)
        }
    }
    val apps: List<AppEntry> = remember(cat, tick) { if (cat == "apk") AppsRepo.installed(ctx) else emptyList() }
    val apks: List<MediaItem> = remember(cat, tick) { if (cat == "apk") MediaLibrary.apkFiles(ctx) else emptyList() }
    val total = pickedUris.size + pickedApps.size

    Column(Modifier.fillMaxSize()) {
        // His folder illustration, straight from the mockup.
        Image(
            painter = painterResource(R.drawable.pick_folder),
            contentDescription = null,
            modifier = Modifier.fillMaxWidth().height(170.dp),
            contentScale = ContentScale.Fit
        )
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.send_pick_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = p.textDim,
                    modifier = Modifier.weight(1f)
                )
                if (total > 0) NeonChip("$total", true, { }, p.accent2)
            }
            Spacer(Modifier.height(12.dp))
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(vertical = 2.dp)
            ) {
                items(cats) { pair ->
                    val key = pair.first
                    val label = pair.second
                    CircleCategory(
                        label = stringResource(label),
                        iconRes = catIcon(key),
                        color = categoryColor(key),
                        selected = cat == key,
                        onClick = { cat = key }
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            if (missing.isNotEmpty() && cat != "apk") {
                Spacer(Modifier.height(10.dp))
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
            }
            if (launchError != null) {
                Text(stringResource(R.string.launch_failed), style = MaterialTheme.typography.bodySmall, color = p.accent2)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = {
                    launchError = null
                    safeLaunch({ launchError = it }) {
                        picker.launch(
                            when (cat) {
                                "image" -> arrayOf("image/*")
                                "video" -> arrayOf("video/*")
                                "audio" -> arrayOf("audio/*")
                                "apk" -> arrayOf("application/vnd.android.package-archive")
                                else -> arrayOf("*/*")
                            }
                        )
                    }
                }) { Text(stringResource(R.string.myfiles_pick_file)) }
            }
        }

        if (cat == "apk") {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 74.dp),
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(apps, key = { it.pkg }) { app ->
                    val checked = pickedApps.contains(app.pkg)
                    AppTile(app, checked) {
                        pickedApps = if (checked) pickedApps - app.pkg else pickedApps + app.pkg
                    }
                }
                items(apks, key = { it.uri.toString() }) { item ->
                    val checked = pickedUris.contains(item.uri)
                    MediaTile(item, checked) {
                        pickedUris = if (checked) pickedUris - item.uri else pickedUris + item.uri
                    }
                }
                if (apps.isEmpty() && apks.isEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Text(stringResource(R.string.myfiles_apk_hint), style = MaterialTheme.typography.bodySmall, color = p.textDim)
                    }
                }
            }
        } else {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                NeonChip(stringResource(R.string.view_grid), mode == 0, { mode = 0 }, p.accent)
                NeonChip(stringResource(R.string.view_folders), mode == 1, { mode = 1 }, categoryColor("docs"))
            }
            if (mode == 0) {
                if (media.isEmpty() && missing.isEmpty()) {
                    Text(
                        stringResource(R.string.myfiles_no_files),
                        style = MaterialTheme.typography.bodySmall,
                        color = p.textDim,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 74.dp),
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(media, key = { it.uri.toString() }) { item ->
                        val checked = pickedUris.contains(item.uri)
                        MediaTile(item, checked) {
                            pickedUris = if (checked) pickedUris - item.uri else pickedUris + item.uri
                        }
                    }
                }
            } else {
                FolderBrowser(
                    category = cat,
                    selected = pickedUris,
                    onToggle = { item ->
                        pickedUris = if (pickedUris.contains(item.uri)) pickedUris - item.uri else pickedUris + item.uri
                    },
                    refreshKey = tick,
                    modifier = Modifier.weight(1f).padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
        }

        Column(
            Modifier
                .fillMaxWidth()
                .background(p.navBg)
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.encrypt_label),
                    style = MaterialTheme.typography.bodySmall,
                    color = p.textDim,
                    modifier = Modifier.weight(1f)
                )
                Switch(checked = encrypt, onCheckedChange = { encrypt = it })
            }
            if (encrypt) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    NeonChip(stringResource(R.string.encrypt_generate), false, {
                        keyText = CryptoBox.generateKey()
                    }, p.accent2)
                    Text(
                        if (keyText.isBlank()) stringResource(R.string.encrypt_hint) else keyText,
                        style = MaterialTheme.typography.labelSmall,
                        color = p.textDim,
                        maxLines = 1,
                        modifier = Modifier.padding(start = 8.dp)
                    )
                }
            }
            Button(
                onClick = {
                    val uris = pickedUris + pickedApps.mapNotNull { AppsRepo.apkUri(ctx, it) }
                    if (uris.isEmpty()) return@Button
                    if (!encrypt) {
                        onContinue(uris)
                        return@Button
                    }
                    val key = if (keyText.isBlank()) CryptoBox.generateKey() else keyText
                    busy = true
                    scope.launch {
                        val sealed = withContext(Dispatchers.IO) {
                            val dir = File(ctx.cacheDir, "shared").apply { mkdirs() }
                            uris.mapNotNull { uri ->
                                try {
                                    val name = com.mohamed.salih.nileshare.core.ShareEngine.displayName(ctx, uri)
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
                            keyText = key
                            showKey = key
                            onContinue(sealed)
                        }
                    }
                },
                enabled = total > 0 && !busy,
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
            ) {
                Text(stringResource(R.string.send_continue) + " ($total)")
            }
        }
    }
}
