package com.mohamed.salih.nileshare.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.RadioButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.RequestConfiguration
import com.mohamed.salih.nileshare.BuildConfig
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.mohamed.salih.nileshare.R
import com.mohamed.salih.nileshare.core.Prefs
import com.mohamed.salih.nileshare.core.SaveTarget
import com.mohamed.salih.nileshare.core.DestCollection
import com.mohamed.salih.nileshare.core.Destinations
import com.mohamed.salih.nileshare.core.SaveTargets
import com.mohamed.salih.nileshare.core.WifiDirect

private fun applyAdRating(rating: String) {
    try {
        MobileAds.setRequestConfiguration(
            RequestConfiguration.Builder().setMaxAdContentRating(rating).build()
        )
    } catch (e: Exception) {
        // ignore
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    val p = LocalPalette.current
    Text(
        title,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = p.accent,
        modifier = Modifier.padding(top = 18.dp, bottom = 8.dp)
    )
    GlassCard(Modifier.fillMaxWidth()) { content() }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val p = LocalPalette.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = p.text, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
fun SettingsScreen(
    prefs: Prefs,
    themeMode: Int,
    onThemeChange: (Int) -> Unit,
    showBanner: Boolean,
    onBannerChange: (Boolean) -> Unit,
    onOpen: (String) -> Unit,
    onPickFolder: () -> Unit,
    folderError: String?,
    onClearFolderError: () -> Unit
) {
    val ctx = LocalContext.current
    val p = LocalPalette.current
    var target by remember { mutableStateOf(SaveTarget.from(prefs.saveTarget)) }
    var filter by remember { mutableStateOf(prefs.filter) }
    var rating by remember { mutableStateOf(prefs.maxAdRating) }
    var encrypt by remember { mutableStateOf(prefs.encryptByDefault) }
    var tick by remember { mutableIntStateOf(0) }
    var coll by remember { mutableStateOf(prefs.destCollection) }
    var sub by remember { mutableStateOf(prefs.destSub ?: "") }
    var newSub by remember { mutableStateOf("") }
    var destStatus by remember { mutableStateOf<Boolean?>(null) }
    val destScope = rememberCoroutineScope()
    // Choosing a destination creates the folder right away, so a failure shows up now
    // and not at the first received file.
    val applyDest: (DestCollection, String) -> Unit = { c, name ->
        destStatus = null
        destScope.launch {
            val ok = withContext(Dispatchers.IO) { Destinations.ensureFolder(ctx, c, name) }
            destStatus = ok
            if (ok) {
                coll = c.id
                sub = name
                prefs.destCollection = c.id
                prefs.destSub = name
                prefs.saveTarget = SaveTarget.CUSTOM.id
                target = SaveTarget.CUSTOM
                tick++
            }
        }
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) tick++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    var launchError by remember { mutableStateOf<String?>(null) }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { tick++ }

    val permGroups: List<Pair<String, Array<String>>> = listOf(
        stringResource(R.string.tile_receive) to WifiDirect.permissions(),
        stringResource(R.string.filter_images) to arrayOf(
            if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_IMAGES else Manifest.permission.READ_EXTERNAL_STORAGE
        ),
        stringResource(R.string.filter_video) to arrayOf(
            if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_VIDEO else Manifest.permission.READ_EXTERNAL_STORAGE
        ),
        stringResource(R.string.filter_audio) to arrayOf(
            if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE
        )
    )

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
        Text(
            stringResource(R.string.tab_settings),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.ExtraBold,
            color = p.text,
            modifier = Modifier.padding(top = 12.dp)
        )

        Section(stringResource(R.string.encrypt_label)) {
            SwitchRow(stringResource(R.string.encrypt_label), encrypt) {
                encrypt = it
                prefs.encryptByDefault = it
            }
            Text(
                stringResource(R.string.encrypt_key_body),
                style = MaterialTheme.typography.bodySmall,
                color = p.textDim
            )
            TextButton(onClick = { onOpen("decrypt") }) {
                Text(stringResource(R.string.decrypt_title) + " ←")
            }
        }

        Section(stringResource(R.string.settings_theme)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                NeonChip(stringResource(R.string.theme_system), themeMode == 0, { onThemeChange(0) })
                NeonChip(stringResource(R.string.theme_light), themeMode == 1, { onThemeChange(1) })
                NeonChip(stringResource(R.string.theme_dark), themeMode == 2, { onThemeChange(2) })
            }
        }

        Section(stringResource(R.string.settings_ads)) {
            SwitchRow(stringResource(R.string.settings_ads_banner), showBanner, onBannerChange)
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.settings_ads_rating), style = MaterialTheme.typography.bodySmall, color = p.textDim)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("G", "PG", "T", "MA").forEach { r ->
                    NeonChip(r, rating == r, {
                        rating = r
                        prefs.maxAdRating = r
                        applyAdRating(r)
                    })
                }
            }
        }

        Section(stringResource(R.string.settings_types)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("all", "image", "video").forEach { key ->
                    NeonChip(typeLabel(key), filter == key, { filter = key; prefs.filter = key }, categoryColor(key))
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("audio", "docs", "apk").forEach { key ->
                    NeonChip(typeLabel(key), filter == key, { filter = key; prefs.filter = key }, categoryColor(key))
                }
            }
        }

        Section(stringResource(R.string.save_target_title)) {
            SaveTarget.entries.forEach { t ->
                val avail = SaveTargets.available(t)
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = target == t,
                        enabled = avail,
                        onClick = {
                            if (avail) {
                                target = t
                                prefs.saveTarget = t.id
                            }
                        }
                    )
                    Column(Modifier.weight(1f)) {
                        Text(
                            when (t) {
                                SaveTarget.APP -> stringResource(R.string.save_target_app)
                                SaveTarget.DOWNLOADS -> stringResource(R.string.save_target_downloads)
                                SaveTarget.PICTURES -> stringResource(R.string.save_target_pictures)
                                SaveTarget.CUSTOM -> stringResource(R.string.dest_custom_short)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (avail) p.text else p.textDim
                        )
                        Text(
                            if (avail) SaveTargets.locationText(ctx, t, prefs)
                            else stringResource(R.string.save_target_unavailable),
                            style = MaterialTheme.typography.bodySmall,
                            color = p.textDim
                        )
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            Text(
                stringResource(R.string.dest_custom_title),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = p.text
            )
            Text(
                stringResource(R.string.dest_custom_desc),
                style = MaterialTheme.typography.bodySmall,
                color = p.textDim
            )
            Spacer(Modifier.height(8.dp))
            val anyBlocked = Destinations.all.any { !Destinations.writable(it) }
            Destinations.all.chunked(3).forEach { row ->
                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    row.forEach { c ->
                        val ok = Destinations.writable(c)
                        NeonChip(
                            stringResource(c.labelRes),
                            ok && coll == c.id,
                            {
                                if (!ok) return@NeonChip
                                applyDest(c, if (coll == c.id) sub else "")
                            },
                            if (ok) p.accent else Color(0xFF6B7280)
                        )
                    }
                }
            }
            if (anyBlocked) {
                Text(
                    stringResource(R.string.dest_not_writable),
                    style = MaterialTheme.typography.labelSmall,
                    color = p.accent2
                )
            }
            if (coll != null) {
                val c = Destinations.byId(coll)!!
                val canWrite = Destinations.writable(c)
                val subs = remember(coll, tick) { if (canWrite) Destinations.subFolders(ctx, c) else emptyList() }
                Spacer(Modifier.height(12.dp))
                Text(
                    stringResource(R.string.dest_saves_to, Destinations.pathOf(c, sub)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = p.accent2
                )
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    NeonChip(stringResource(R.string.dest_no_sub), sub.isEmpty(), {
                        if (!canWrite) return@NeonChip
                        applyDest(c, "")
                    }, if (canWrite) p.accent else Color(0xFF6B7280))
                    subs.forEach { name ->
                        NeonChip(name, sub == name, {
                            if (!canWrite) return@NeonChip
                            applyDest(c, name)
                        }, if (canWrite) categoryColor("docs") else Color(0xFF6B7280))
                    }
                }
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = newSub,
                    onValueChange = { newSub = it.take(40) },
                    label = { Text(stringResource(R.string.dest_new_sub_hint)) },
                    singleLine = true,
                    enabled = canWrite,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Button(
                    enabled = newSub.isNotBlank() && canWrite,
                    onClick = {
                        val name = newSub.trim()
                        newSub = ""
                        applyDest(c, name)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(stringResource(R.string.dest_use_name)) }
                val status = destStatus
                if (status != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        stringResource(if (status) R.string.dest_ready else R.string.dest_failed),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (status) p.accent2 else Color(0xFFFF6B6B)
                    )
                }
            }
        }

        Section("الصلاحيات") {
            permGroups.forEach { (label, perms) ->
                val granted = remember(tick, perms) {
                    val direct = perms.all {
                        ContextCompat.checkSelfPermission(ctx, it) == PackageManager.PERMISSION_GRANTED
                    }
                    val storageFallback = Build.VERSION.SDK_INT < 33 &&
                        ContextCompat.checkSelfPermission(ctx, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
                    direct || storageFallback
                }
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(label, style = MaterialTheme.typography.bodyMedium, color = p.text, modifier = Modifier.weight(1f))
                    if (granted) {
                        Text("مسموح", style = MaterialTheme.typography.bodySmall, color = p.accent2)
                    } else {
                        Button(onClick = {
                            launchError = null
                            safeLaunch({ launchError = it }) { permLauncher.launch(perms) }
                        }) { Text(stringResource(R.string.myfiles_allow)) }
                    }
                }
            }
        }

        Section(stringResource(R.string.tab_about)) {
            Text(
                "${stringResource(R.string.about_version)}: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                style = MaterialTheme.typography.bodySmall,
                color = p.textDim
            )
            Text(
                "${stringResource(R.string.about_package)}: ${BuildConfig.APPLICATION_ID}",
                style = MaterialTheme.typography.bodySmall,
                color = p.textDim
            )
            TextButton(onClick = { openUrl(ctx, Links.PRIVACY) }) {
                Text(stringResource(R.string.about_privacy))
            }
            TextButton(onClick = { onOpen("about") }) {
                Text(stringResource(R.string.about_us) + " ←", color = p.accent)
            }
        }

        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun typeLabel(key: String): String = when (key) {
    "image" -> stringResource(R.string.filter_images)
    "video" -> stringResource(R.string.filter_video)
    "audio" -> stringResource(R.string.filter_audio)
    "docs" -> stringResource(R.string.filter_docs)
    "apk" -> stringResource(R.string.filter_apk)
    else -> stringResource(R.string.myfiles_all)
}
