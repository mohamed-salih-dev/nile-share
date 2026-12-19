package com.mohamed.salih.nileshare.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.RequestConfiguration
import com.mohamed.salih.nileshare.R
import com.mohamed.salih.nileshare.core.Prefs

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
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 16.dp, bottom = 6.dp)
    )
}

@Composable
fun SettingsScreen(
    prefs: Prefs,
    themeMode: Int,
    onThemeChange: (Int) -> Unit,
    showBanner: Boolean,
    onBannerChange: (Boolean) -> Unit
) {
    val ctx = LocalContext.current
    var folder by remember { mutableStateOf(prefs.folderUri) }
    var filter by remember { mutableStateOf(prefs.filter) }
    var rating by remember { mutableStateOf(prefs.maxAdRating) }

    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri: Uri? ->
        if (uri != null) {
            try {
                ctx.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            } catch (e: Exception) {
                // permission may already be held
            }
            prefs.folderUri = uri.toString()
            folder = uri.toString()
        }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)
    ) {
        SectionTitle(stringResource(R.string.settings_folder))
        Text(
            folder?.let { Uri.parse(it).lastPathSegment ?: it } ?: stringResource(R.string.settings_folder_none),
            style = MaterialTheme.typography.bodyMedium
        )
        Text(
            stringResource(R.string.settings_folder_desc),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        TextButton(onClick = { folderPicker.launch(null) }) {
            Text(stringResource(R.string.settings_folder_pick))
        }
        HorizontalDivider()

        SectionTitle(stringResource(R.string.settings_types))
        Text(
            stringResource(R.string.settings_types_desc),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        val types = listOf("all", "image", "video", "audio", "docs", "apk")
        types.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { key ->
                    FilterChip(
                        selected = filter == key,
                        onClick = { filter = key; prefs.filter = key },
                        label = { Text(typeLabel(key)) }
                    )
                }
            }
        }
        HorizontalDivider()

        SectionTitle(stringResource(R.string.settings_theme))
        listOf(0 to R.string.theme_system, 1 to R.string.theme_light, 2 to R.string.theme_dark).forEach { (mode, label) ->
            Row(
                Modifier.fillMaxWidth().padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RadioButton(selected = themeMode == mode, onClick = { onThemeChange(mode) })
                Text(stringResource(label), style = MaterialTheme.typography.bodyMedium)
            }
        }
        HorizontalDivider()

        SectionTitle(stringResource(R.string.settings_ads))
        Row(
            Modifier.fillMaxWidth().padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(stringResource(R.string.settings_ads_banner), modifier = Modifier.weight(1f))
            Switch(checked = showBanner, onCheckedChange = { onBannerChange(it) })
        }
        Text(
            stringResource(R.string.settings_ads_rating),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(top = 6.dp)
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("G", "PG", "T", "MA").forEach { r ->
                FilterChip(
                    selected = rating == r,
                    onClick = {
                        rating = r
                        prefs.maxAdRating = r
                        applyAdRating(r)
                    },
                    label = { Text(r) }
                )
            }
        }
        HorizontalDivider()

        TextButton(onClick = { openUrl(ctx, Links.PRIVACY) }, modifier = Modifier.padding(vertical = 12.dp)) {
            Text(stringResource(R.string.settings_privacy))
        }
    }
}

@Composable
private fun typeLabel(key: String): String = when (key) {
    "image" -> stringResource(R.string.filter_images)
    "video" -> stringResource(R.string.filter_video)
    "audio" -> stringResource(R.string.filter_audio)
    "docs" -> stringResource(R.string.filter_docs)
    "apk" -> stringResource(R.string.filter_apk)
    else -> stringResource(R.string.filter_all)
}
