package com.mohamed.salih.nileshare

import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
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
import com.mohamed.salih.nileshare.ui.AppRoot
import com.mohamed.salih.nileshare.ui.IncomingItem
import com.mohamed.salih.nileshare.ui.NileShareTheme

class MainActivity : ComponentActivity() {

    private val incoming = mutableStateOf<List<IncomingItem>>(emptyList())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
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
                    onConsumeIncoming = { incoming.value = emptyList() }
                )
            }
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
            uris.forEach { uri ->
                val saved = store.save(appCtx, uri, "in")
                val label = saved?.name ?: (uri.lastPathSegment ?: "file")
                synchronized(items) { items.add(IncomingItem(label, uri, null)) }
            }
            runOnUiThread { incoming.value = items.toList() }
        }.start()
    }
}
