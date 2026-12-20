package com.mohamed.salih.nileshare.ui

import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mohamed.salih.nileshare.R
import com.mohamed.salih.nileshare.core.Entry
import com.mohamed.salih.nileshare.core.FolderNode
import com.mohamed.salih.nileshare.core.Folders
import com.mohamed.salih.nileshare.core.MediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal fun mimeCategory(mime: String): String = when {
    mime.startsWith("image/") -> "image"
    mime.startsWith("video/") -> "video"
    mime.startsWith("audio/") -> "audio"
    mime == "application/vnd.android.package-archive" -> "apk"
    mime.startsWith("text/") || mime.contains("pdf") || mime.contains("word") ||
        mime.contains("sheet") || mime.contains("excel") || mime.contains("presentation") -> "docs"
    else -> "other"
}

/**
 * Folder browser built only from MediaStore. No system picker, no
 * MANAGE_EXTERNAL_STORAGE: if MediaStore cannot see a folder, it is not shown.
 */
@Composable
fun FolderBrowser(
    category: String,
    selected: List<Uri>,
    onToggle: (MediaItem) -> Unit,
    onOpenItem: ((MediaItem) -> Unit)? = null,
    refreshKey: Int = 0,
    modifier: Modifier = Modifier
) {
    val ctx = LocalContext.current
    val p = LocalPalette.current
    var path by remember { mutableStateOf("") }
    var entries by remember { mutableStateOf<List<Entry>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }

    LaunchedEffect(refreshKey) {
        loading = true
        entries = withContext(Dispatchers.IO) { Folders.snapshot(ctx) }
        loading = false
    }

    val roots: List<FolderNode> = remember(entries, category) {
        Folders.roots(entries).map { node ->
            val count = entries.count {
                it.path.startsWith(node.path) && (category == "all" || mimeCategory(it.item.mime) == category)
            }
            FolderNode(node.path, node.name, count)
        }.filter { it.count > 0 }
    }
    val children: List<FolderNode> = remember(entries, path, category) {
        Folders.children(entries, path).map { node ->
            val count = entries.count {
                it.path.startsWith(node.path) && (category == "all" || mimeCategory(it.item.mime) == category)
            }
            FolderNode(node.path, node.name, count)
        }.filter { it.count > 0 }
    }
    val files: List<MediaItem> = remember(entries, path, category) {
        val direct = Folders.files(entries, path)
            .filter { category == "all" || mimeCategory(it.mime) == category }
        if (direct.isNotEmpty()) direct else Folders.filesUnder(entries, path)
            .filter { category == "all" || mimeCategory(it.mime) == category }
    }

    Column(modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            NeonChip(stringResource(R.string.browser_root), path.isEmpty(), { path = "" }, p.accent)
            if (path.isNotEmpty()) {
                val parts = path.split('/')
                parts.forEachIndexed { index, segment ->
                    val target = parts.take(index + 1).joinToString("/")
                    NeonChip(
                        segment,
                        index == parts.size - 1,
                        { path = target },
                        categoryColor("docs")
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))

        if (loading) {
            Text(stringResource(R.string.browser_scanning), style = MaterialTheme.typography.bodySmall, color = p.textDim)
            return@Column
        }

        if (path.isEmpty()) {
            if (roots.isEmpty()) {
                Text(stringResource(R.string.myfiles_no_files), style = MaterialTheme.typography.bodySmall, color = p.textDim)
            } else {
                LazyColumn(contentPadding = PaddingValues(bottom = 16.dp)) {
                    items(roots) { node ->
                        GlassCard(Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
                            Row(
                                Modifier.fillMaxWidth().clickable { path = node.path },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(painterResource(R.drawable.ic_folder), contentDescription = null, tint = p.accent, modifier = Modifier.size(22.dp))
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(node.name, style = MaterialTheme.typography.bodyMedium, color = p.text, fontWeight = FontWeight.SemiBold)
                                    Text(stringResource(R.string.browser_file_count, node.count), style = MaterialTheme.typography.bodySmall, color = p.textDim)
                                }
                                Text("‹", style = MaterialTheme.typography.titleLarge, color = p.textDim)
                            }
                        }
                    }
                }
            }
        } else {
            if (children.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(vertical = 2.dp)) {
                    items(children) { node ->
                        NeonChip("${node.name} · ${node.count}", false, { path = node.path }, categoryColor("audio"))
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
            if (files.isEmpty()) {
                Text(stringResource(R.string.myfiles_no_files), style = MaterialTheme.typography.bodySmall, color = p.textDim)
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 74.dp),
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(bottom = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(files, key = { it.uri.toString() }) { item ->
                        MediaTile(item, selected.contains(item.uri)) {
                            if (onOpenItem != null) onOpenItem(item) else onToggle(item)
                        }
                    }
                }
            }
        }
    }
}
