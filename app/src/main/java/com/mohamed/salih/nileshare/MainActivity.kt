package com.mohamed.salih.nileshare

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.mohamed.salih.nileshare.core.Prefs
import com.mohamed.salih.nileshare.ui.AppRoot
import com.mohamed.salih.nileshare.ui.NileShareTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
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
                    }
                )
            }
        }
    }
}
