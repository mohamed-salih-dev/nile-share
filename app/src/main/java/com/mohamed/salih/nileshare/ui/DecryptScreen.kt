package com.mohamed.salih.nileshare.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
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

@Composable
fun DecryptScreen(prefs: Prefs, onDone: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var uri by remember { mutableStateOf<Uri?>(null) }
    var label by remember { mutableStateOf("") }
    var key by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u ->
        if (u != null) {
            uri = u
            label = ShareEngine.displayName(ctx, u)
            error = false
        }
    }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Button(onClick = { safeLaunch({ }) { picker.launch(arrayOf("*/*")) } }, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.decrypt_pick))
        }
        Spacer(Modifier.height(8.dp))
        Text(
            label.ifBlank { stringResource(R.string.history_empty) },
            style = MaterialTheme.typography.bodyMedium
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = key,
            onValueChange = { key = it; error = false },
            label = { Text(stringResource(R.string.encrypt_key)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        if (error) {
            Text(
                stringResource(R.string.decrypt_failed),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = {
                val u = uri ?: return@Button
                if (key.isBlank()) return@Button
                busy = true
                scope.launch {
                    val result = withContext(Dispatchers.IO) {
                        try {
                            val dir = File(ctx.cacheDir, "shared").apply { mkdirs() }
                            val tmp = File(dir, "sealed.tmp")
                            ctx.contentResolver.openInputStream(u)?.use { input ->
                                tmp.outputStream().use { out -> input.copyTo(out) }
                            }
                            val outName = label.removeSuffix("." + CryptoBox.EXT).ifBlank { "decrypted" }
                            val out = File(dir, outName)
                            CryptoBox.open(tmp, key, out)
                            tmp.delete()
                            FileProvider.getUriForFile(ctx, ctx.packageName + ".fileprovider", out)
                        } catch (e: Exception) {
                            null
                        }
                    }
                    busy = false
                    if (result != null) {
                        prefs.addHistory(HistoryEntry("decrypt", label, 1, System.currentTimeMillis()))
                        ShareEngine.shareUris(ctx, listOf(result), "*/*", ctx.getString(R.string.decrypt_done))
                        onDone()
                    } else {
                        error = true
                    }
                }
            },
            enabled = uri != null && key.isNotBlank() && !busy,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(stringResource(R.string.decrypt_run))
        }
    }
}
