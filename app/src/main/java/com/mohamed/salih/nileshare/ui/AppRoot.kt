@file:OptIn(ExperimentalMaterial3Api::class)

package com.mohamed.salih.nileshare.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.mohamed.salih.nileshare.R
import com.mohamed.salih.nileshare.core.AboutConfig
import com.mohamed.salih.nileshare.core.DeviceReader
import com.mohamed.salih.nileshare.core.Prefs
import com.mohamed.salih.nileshare.core.TransferSession

@Composable
fun AppRoot(
    prefs: Prefs,
    themeMode: Int,
    onThemeChange: (Int) -> Unit,
    incoming: List<IncomingItem>,
    onConsumeIncoming: () -> Unit,
    onPickFolder: () -> Unit,
    folderError: String?,
    onClearFolderError: () -> Unit
) {
    val ctx = LocalContext.current
    // His new mockup is the light design, so that is the default now; the dark
    // neon theme stays available from settings.
    val palette = if (themeMode == 1) DarkPalette else LightPalette
    var welcome by remember { mutableStateOf(!prefs.welcomeDone) }
    var tab by remember { mutableIntStateOf(0) }
    var route by remember { mutableStateOf("") }
    var sendCat by remember { mutableStateOf("image") }
    var showBanner by remember { mutableStateOf(prefs.showBanner) }
    val device = remember { DeviceReader.read(ctx) }
    val session = remember { TransferSession(ctx) }
    var about by remember { mutableStateOf(AboutConfig.cached(ctx)) }
    LaunchedEffect(Unit) {
        withContext(kotlinx.coroutines.Dispatchers.IO) { AboutConfig.refresh(ctx) }
        about = AboutConfig.cached(ctx)
    }

    val title = when (route) {
        "send" -> stringResource(R.string.send_title)
        "send-connect" -> stringResource(R.string.send_title)
        "receive" -> stringResource(R.string.tile_receive)
        "nearby" -> "الأجهزة القريبة"
        "received" -> "ملفاتي المستلمة"
        "chat" -> stringResource(R.string.chat_title)
        "notif" -> stringResource(R.string.notif_title)
        "receive" -> stringResource(R.string.receive_title)
        "decrypt" -> stringResource(R.string.decrypt_title)
        "about" -> stringResource(R.string.tab_about)
        "menu" -> stringResource(R.string.menu_title)
        "settings" -> stringResource(R.string.tab_settings)
        else -> ""
    }

    LaunchedEffect(incoming) {
        if (incoming.isNotEmpty()) route = "receive"
    }

    CompositionLocalProvider(
        LocalPalette provides palette,
        androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Ltr
    ) {
        Backdrop {
            if (welcome) {
                WelcomeScreen {
                    prefs.welcomeDone = true
                    welcome = false
                }
            } else {
                Scaffold(
                    containerColor = Color.Transparent,
                    topBar = {
                        if (route.isNotEmpty()) {
                            TopAppBar(
                                title = { Text(title, color = palette.text) },
                                navigationIcon = {
                                    IconButton(onClick = {
                                        // Leaving a session route ends the session, so the
                                        // next one starts clean without a restart.
                                        if (route in setOf("send-connect", "receive", "chat", "nearby")) {
                                            session.reset()
                                        }
                                        route = ""
                                    }) {
                                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = palette.text)
                                    }
                                },
                                colors = TopAppBarDefaults.topAppBarColors(containerColor = palette.bgTop)
                            )
                        }
                    },
                    bottomBar = {
                        if (route.isEmpty()) {
                            Column {
                                if (showBanner) AdBanner()
                                // His mockup's bar: the wave runs behind a white
                                // pill, three tabs, the active one filled blue.
                                Box(Modifier.fillMaxWidth()) {
                                    WaveBackdrop(Modifier.align(Alignment.BottomCenter))
                                    Row(
                                        Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 10.dp)
                                            .clip(RoundedCornerShape(28.dp))
                                            .background(palette.navBg)
                                            .padding(vertical = 6.dp),
                                        horizontalArrangement = Arrangement.SpaceEvenly,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        BottomTab("⚙", stringResource(R.string.tab_settings), false) { route = "settings" }
                                        BottomTab("⌂", stringResource(R.string.nav_home), tab == 0) { tab = 0; route = "" }
                                        BottomTab("ⓘ", "حول التطبيق", false) { route = "about" }
                                    }
                                }
                            }
                        }
                    }
                ) { pad ->
                    Box(Modifier.fillMaxSize().padding(pad)) {
                        Box(
                            Modifier
                                .align(Alignment.TopCenter)
                                .fillMaxWidth()
                                .height(14.dp)
                                .background(
                                    Brush.verticalGradient(
                                        listOf(palette.bgTop, Color.Transparent)
                                    )
                                )
                        )
                        when {
                            route == "send" -> SendScreen(prefs, initialCat = sendCat) { uris ->
                                session.offerFiles(uris)
                                route = "send-connect"
                            }
                            route == "send-connect" -> NearbyScreen(
                                session = session,
                                mode = "send",
                                onChat = { route = "chat" }
                            ) { route = "" }
                            route == "receive" -> NearbyScreen(
                                session = session,
                                mode = "receive",
                                onChat = { route = "chat" }
                            ) { route = "" }
                            route == "nearby" -> NearbyScreen(session, mode = "send", onChat = { route = "chat" }) { route = "" }
                            route == "received" -> ReceivedScreen(prefs)
                            route == "chat" -> ChatScreen(session) { route = "" }
                            route == "notif" -> NotificationsScreen()
                            route == "receive" -> ReceiveScreen(prefs, incoming) {
                                onConsumeIncoming()
                                route = ""
                            }
                            route == "decrypt" -> DecryptScreen(prefs) { route = "" }
                            route == "about" -> AboutScreen(ctx, about)
                            route == "settings" -> SettingsScreen(
                                prefs = prefs,
                                themeMode = themeMode,
                                onThemeChange = onThemeChange,
                                showBanner = showBanner,
                                onBannerChange = {
                                    showBanner = it
                                    prefs.showBanner = it
                                },
                                onOpen = { target -> route = target },
                                onPickFolder = onPickFolder,
                                folderError = folderError,
                                onClearFolderError = onClearFolderError
                            )
                            route == "menu" -> MenuScreen { target ->
                                if (target == "nearby") session.reset()
                                route = target
                            }
                            tab == 1 -> MyFilesScreen(prefs) { uris ->
                                session.offerFiles(uris)
                                route = "nearby"
                            }
                            tab == 0 -> HomeScreen(
                                prefs = prefs,
                                device = device,
                                onOpen = { target ->
                                    when {
                                        target == "myfiles" -> tab = 1
                                        target.startsWith("send:") -> {
                                            sendCat = target.removePrefix("send:")
                                            route = "send"
                                        }
                                        else -> route = target
                                    }
                                },
                                onMenu = { route = "menu" },
                                onBell = { route = "notif" },
                                onSettings = { route = "settings" }
                            )
                            else -> HomeScreen(
                                prefs = prefs,
                                device = device,
                                onOpen = { target ->
                                    when {
                                        target == "myfiles" -> tab = 1
                                        target.startsWith("send:") -> {
                                            sendCat = target.removePrefix("send:")
                                            route = "send"
                                        }
                                        else -> route = target
                                    }
                                },
                                onMenu = { route = "menu" },
                                onBell = { route = "notif" },
                                onSettings = { route = "settings" }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BottomTab(icon: String, label: String, active: Boolean, onClick: () -> Unit) {
    val p = LocalPalette.current
    Column(
        Modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(if (active) p.accent.copy(alpha = 0.14f) else Color.Transparent),
            contentAlignment = Alignment.Center
        ) {
            Text(icon, color = if (active) p.accent else p.textDim, fontSize = 16.sp)
        }
        Text(
            label,
            color = if (active) p.accent else p.textDim,
            fontSize = 11.sp,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal
        )
    }
}

@Composable
private fun navColors(palette: AppPalette) = NavigationBarItemDefaults.colors(
    selectedIconColor = palette.accent,
    selectedTextColor = palette.accent,
    unselectedIconColor = palette.textDim,
    unselectedTextColor = palette.textDim,
    indicatorColor = palette.accent.copy(alpha = 0.14f)
)
