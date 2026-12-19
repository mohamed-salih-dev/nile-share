package com.mohamed.salih.nileshare.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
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

@Composable
fun PhotosScreen(prefs: Prefs, onDone: () -> Unit) {
    val ctx = LocalContext.current
    var uris by remember { mutableStateOf<List<Uri>>(emptyList()) }
    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(50)
    ) { res ->
        if (res.isNotEmpty()) uris = (uris + res).distinct()
    }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Button(
            onClick = {
                picker.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                )
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(stringResource(R.string.photos_pick))
        }
        Spacer(Modifier.height(12.dp))
        Text(
            if (uris.isEmpty()) stringResource(R.string.photos_empty)
            else stringResource(R.string.photos_selected, uris.size),
            style = MaterialTheme.typography.bodyMedium
        )
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(vertical = 8.dp)) {
            items(uris) { uri ->
                Text(
                    ShareEngine.displayName(ctx, uri),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)
                )
            }
        }
        Button(
            onClick = {
                if (uris.isNotEmpty()) {
                    ShareEngine.shareUris(ctx, uris, "*/*", ctx.getString(R.string.action_share))
                    prefs.addHistory(
                        HistoryEntry("photos", ShareEngine.displayName(ctx, uris.first()), uris.size, System.currentTimeMillis())
                    )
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
