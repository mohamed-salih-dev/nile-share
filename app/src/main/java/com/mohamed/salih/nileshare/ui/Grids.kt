package com.mohamed.salih.nileshare.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.core.graphics.drawable.toBitmap
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mohamed.salih.nileshare.R
import com.mohamed.salih.nileshare.core.AppEntry
import com.mohamed.salih.nileshare.core.MediaItem
import com.mohamed.salih.nileshare.core.Thumbs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal fun iconFor(mime: String): Int = when {
    mime.startsWith("image/") -> R.drawable.ic_photo
    mime.startsWith("video/") -> R.drawable.ic_video
    mime.startsWith("audio/") -> R.drawable.ic_audio
    mime == "application/vnd.android.package-archive" -> R.drawable.ic_apps
    mime.startsWith("text/") || mime.contains("pdf") || mime.contains("word") ||
        mime.contains("sheet") || mime.contains("excel") || mime.contains("presentation") -> R.drawable.ic_doc
    else -> R.drawable.ic_folder
}

@Composable
private fun TileFrame(
    selected: Boolean,
    onClick: () -> Unit,
    caption: String,
    content: @Composable () -> Unit
) {
    val p = LocalPalette.current
    Column(Modifier.clickable(onClick = onClick)) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(18.dp))
                .background(p.card)
                .border(1.dp, if (selected) p.accent else p.cardBorder, RoundedCornerShape(18.dp)),
            contentAlignment = Alignment.Center
        ) {
            content()
            if (selected) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(p.accent.copy(alpha = 0.22f))
                )
                Icon(
                    Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).size(20.dp)
                )
            }
        }
        Text(
            caption,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) p.accent else p.textDim,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 5.dp, start = 2.dp, end = 2.dp)
        )
    }
}

@Composable
fun MediaTile(item: MediaItem, selected: Boolean, onToggle: () -> Unit) {
    val ctx = LocalContext.current
    val p = LocalPalette.current
    val bitmap: ImageBitmap? by produceState<ImageBitmap?>(initialValue = null, item.uri) {
        value = withContext(Dispatchers.IO) { Thumbs.get(ctx, item.uri) }
    }
    TileFrame(selected, onToggle, item.name) {
        val bmp = bitmap
        if (bmp != null) {
            Image(bmp, contentDescription = item.name, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            Icon(painterResource(iconFor(item.mime)), contentDescription = null, tint = p.accent, modifier = Modifier.size(30.dp))
        }
    }
}

@Composable
fun AppTile(app: AppEntry, selected: Boolean, onToggle: () -> Unit) {
    val p = LocalPalette.current
    val bitmap: ImageBitmap? by produceState<ImageBitmap?>(initialValue = null, app.pkg) {
        value = withContext(Dispatchers.IO) {
            try {
                app.icon.toBitmap(144, 144).asImageBitmap()
            } catch (e: Exception) {
                null
            }
        }
    }
    TileFrame(selected, onToggle, app.label) {
        val bmp = bitmap
        if (bmp != null) {
            Image(bmp, contentDescription = app.label, modifier = Modifier.size(46.dp), contentScale = ContentScale.Fit)
        } else {
            Icon(painterResource(R.drawable.ic_apps), contentDescription = null, tint = p.accent, modifier = Modifier.size(30.dp))
        }
    }
}

@Composable
fun StaticTile(iconRes: Int, caption: String, onClick: () -> Unit) {
    val p = LocalPalette.current
    TileFrame(false, onClick, caption) {
        Icon(painterResource(iconRes), contentDescription = null, tint = p.accent, modifier = Modifier.size(30.dp))
    }
}
