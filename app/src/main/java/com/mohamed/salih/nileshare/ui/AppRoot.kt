@file:OptIn(ExperimentalMaterial3Api::class)

package com.mohamed.salih.nileshare.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.mohamed.salih.nileshare.R
import com.mohamed.salih.nileshare.core.Prefs

@Composable
fun AppRoot(prefs: Prefs, themeMode: Int, onThemeChange: (Int) -> Unit) {
    val ctx = LocalContext.current
    var tab by remember { mutableIntStateOf(0) }
    var route by remember { mutableStateOf("") }
    var showBanner by remember { mutableStateOf(prefs.showBanner) }

    val title = when (route) {
        "files" -> stringResource(R.string.card_files)
        "photos" -> stringResource(R.string.card_photos)
        "contacts" -> stringResource(R.string.card_contacts)
        "apps" -> stringResource(R.string.card_apps)
        "text" -> stringResource(R.string.card_text)
        "decrypt" -> stringResource(R.string.decrypt_title)
        else -> when (tab) {
            0 -> stringResource(R.string.tab_share)
            1 -> stringResource(R.string.tab_history)
            2 -> stringResource(R.string.tab_settings)
            else -> stringResource(R.string.tab_about)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title) },
                navigationIcon = {
                    if (route.isNotEmpty()) {
                        IconButton(onClick = { route = "" }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                        }
                    }
                }
            )
        },
        bottomBar = {
            Column {
                if (showBanner) AdBanner()
                NavigationBar {
                    NavigationBarItem(
                        selected = tab == 0 && route.isEmpty(),
                        onClick = { tab = 0; route = "" },
                        icon = { Icon(Icons.Filled.Share, contentDescription = null) },
                        label = { Text(stringResource(R.string.tab_share)) }
                    )
                    NavigationBarItem(
                        selected = tab == 1 && route.isEmpty(),
                        onClick = { tab = 1; route = "" },
                        icon = { Icon(Icons.Filled.DateRange, contentDescription = null) },
                        label = { Text(stringResource(R.string.tab_history)) }
                    )
                    NavigationBarItem(
                        selected = tab == 2 && route.isEmpty(),
                        onClick = { tab = 2; route = "" },
                        icon = { Icon(Icons.Filled.Settings, contentDescription = null) },
                        label = { Text(stringResource(R.string.tab_settings)) }
                    )
                    NavigationBarItem(
                        selected = tab == 3 && route.isEmpty(),
                        onClick = { tab = 3; route = "" },
                        icon = { Icon(Icons.Filled.Info, contentDescription = null) },
                        label = { Text(stringResource(R.string.tab_about)) }
                    )
                }
            }
        }
    ) { pad ->
        Box(Modifier.fillMaxSize().padding(pad)) {
            val done: () -> Unit = { route = "" }
            when {
                route == "files" -> FilesScreen(prefs, done)
                route == "photos" -> PhotosScreen(prefs, done)
                route == "contacts" -> ContactsScreen(prefs, done)
                route == "apps" -> AppsScreen(prefs, done)
                route == "text" -> TextScreen(prefs, done)
                route == "decrypt" -> DecryptScreen(prefs, done)
                tab == 0 -> ShareHome(onOpen = { route = it })
                tab == 1 -> HistoryScreen(prefs)
                tab == 2 -> SettingsScreen(
                    prefs = prefs,
                    themeMode = themeMode,
                    onThemeChange = onThemeChange,
                    showBanner = showBanner,
                    onBannerChange = {
                        showBanner = it
                        prefs.showBanner = it
                    }
                )
                else -> AboutScreen(ctx)
            }
        }
    }
}
