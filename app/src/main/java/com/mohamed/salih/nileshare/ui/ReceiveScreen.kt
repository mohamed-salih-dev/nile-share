package com.mohamed.salih.nileshare.ui

import android.net.Uri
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
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mohamed.salih.nileshare.R
import com.mohamed.salih.nileshare.core.HistoryEntry
import com.mohamed.salih.nileshare.core.Prefs
import com.mohamed.salih.nileshare.core.ShareEngine

data class IncomingItem(val label: String, val uri: Uri?, val text: String?)

@Composable
fun ReceiveScreen(prefs: Prefs, items: List<IncomingItem>, onDone: () -> Unit) {
    val ctx = LocalContext.current
    val p = LocalPalette.current
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Text(
            stringResource(R.string.receive_hint),
            style = MaterialTheme.typography.bodySmall,
            color = p.textDim,
            modifier = Modifier.padding(vertical = 8.dp)
        )
        if (items.isEmpty()) {
            Text(stringResource(R.string.receive_empty), style = MaterialTheme.typography.bodyMedium, color = p.textDim)
        } else {
            LazyColumn(contentPadding = PaddingValues(vertical = 8.dp)) {
                items(items) { item ->
                    GlassCard(Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(item.label, style = MaterialTheme.typography.bodyMedium, color = p.text)
                                Text(
                                    if (item.uri != null) "ملف مستلم" else "نص مستلم",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = p.textDim
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Button(onClick = {
                                val uri = item.uri
                                if (uri != null) {
                                    ShareEngine.shareUris(ctx, listOf(uri), "*/*", ctx.getString(R.string.receive_reshare))
                                } else if (item.text != null) {
                                    ShareEngine.shareText(ctx, item.text, ctx.getString(R.string.receive_reshare))
                                }
                                prefs.addHistory(HistoryEntry("receive", item.label, 1, System.currentTimeMillis()))
                                onDone()
                            }) {
                                Text(stringResource(R.string.receive_reshare))
                            }
                        }
                    }
                }
            }
        }
    }
}
