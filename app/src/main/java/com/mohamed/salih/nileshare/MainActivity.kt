package com.mohamed.salih.nileshare

import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.mohamed.salih.nileshare.core.FileStore
import com.mohamed.salih.nileshare.core.Prefs
import com.mohamed.salih.nileshare.core.SaveTarget
import com.mohamed.salih.nileshare.core.Destinations
import com.mohamed.salih.nileshare.core.SaveTargets
import com.mohamed.salih.nileshare.ui.AppRoot
import com.mohamed.salih.nileshare.ui.IncomingItem
import com.mohamed.salih.nileshare.ui.NileShareTheme

class MainActivity : ComponentActivity() {

    private val incoming = mutableStateOf<List<IncomingItem>>(emptyList())
    private val folderError = mutableStateOf<String?>(null)
    private lateinit var folderLauncher: ActivityResultLauncher<Intent>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        folderLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val uri = result.data?.data
            if (uri != null) {
                try {
                    contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                    )
                } catch (e: Exception) {
                    // the provider may grant read only; the URI still works for this session
                }
                Prefs(this).folderUri = uri.toString()
            }
        }
        handleIntent(intent)
        setContent {
            val ctx = LocalContext.current
            val prefs = remember { Prefs(ctx) }
            var themeMode by remember { mutableIntStateOf(prefs.themeMode) }
            NileShareTheme(themeMode) {
                AppRoot(
                    prefs = prefs,
                    themeMode = themeMode,
                    onThemeChange = {
                        themeMode = it
                        prefs.themeMode = it
                    },
                    incoming = incoming.value,
                    onConsumeIncoming = { incoming.value = emptyList() },
                    onPickFolder = { pickFolder() },
                    folderError = folderError.value,
                    onClearFolderError = { folderError.value = null }
                )
            }
        }
    }

    private fun pickFolder() {
        folderError.value = null
        try {
            val intent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).apply {
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
                addFlags(Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
            }
            folderLauncher.launch(intent)
        } catch (e: Exception) {
            // the ROM may have no DocumentsUI at all; keep a marker, never the raw exception
            folderError.value = "unavailable"
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent == null) return
        val action = intent.action
        if (action != Intent.ACTION_SEND && action != Intent.ACTION_SEND_MULTIPLE) return

        val uris = mutableListOf<Uri>()
        @Suppress("DEPRECATION")
        if (action == Intent.ACTION_SEND) {
            intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)?.let { uris.add(it) }
        } else {
            intent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM)?.let { uris.addAll(it) }
        }
        val text = intent.getStringExtra(Intent.EXTRA_TEXT)

        val items = mutableListOf<IncomingItem>()
        if (uris.isEmpty()) {
            if (!text.isNullOrBlank()) {
                items.add(IncomingItem(text.take(60), null, text))
                incoming.value = items
            }
            return
        }

        val appCtx = applicationContext
        Thread {
            val store = FileStore(appCtx)
            val prefs = Prefs(appCtx)
            val target = SaveTarget.from(prefs.saveTarget)
            uris.forEach { uri ->
                val saved = store.save(appCtx, uri, "in")
                if (saved != null) {
                    if (target == SaveTarget.CUSTOM) {
                        val coll = Destinations.byId(prefs.destCollection) ?: Destinations.all.first()
                        Destinations.save(appCtx, saved.file, saved.name, saved.mime, coll, prefs.destSub ?: "")
                    } else {
                        SaveTargets.export(appCtx, saved.file, saved.mime, target)
                    }
                }
                val label = saved?.name ?: (uri.lastPathSegment ?: "file")
                synchronized(items) { items.add(IncomingItem(label, uri, null)) }
            }
            runOnUiThread { incoming.value = items.toList() }
        }.start()
    }
}
