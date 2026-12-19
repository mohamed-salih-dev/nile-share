package com.mohamed.salih.nileshare.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mohamed.salih.nileshare.BuildConfig
import com.mohamed.salih.nileshare.R
import com.mohamed.salih.nileshare.core.AboutContent

object Links {
    const val SOURCE = "https://github.com/mohamed-salih-dev/nile-share"
    const val PRIVACY = "https://github.com/mohamed-salih-dev/nile-share/blob/main/PRIVACY.md"
}

fun openUrl(ctx: Context, url: String) {
    if (url.isBlank()) return
    try {
        ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: Exception) {
        // no browser
    }
}

@Composable
fun AboutScreen(ctx: Context, content: AboutContent) {
    val p = LocalPalette.current
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
        Text(
            stringResource(R.string.about_us),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.ExtraBold,
            color = p.text,
            modifier = Modifier.padding(top = 12.dp, bottom = 12.dp)
        )

        GlassCard(Modifier.fillMaxWidth()) {
            Text(
                stringResource(R.string.about_app_section),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = p.accent
            )
            Spacer(Modifier.height(8.dp))
            Text(content.about, style = MaterialTheme.typography.bodyMedium, color = p.textDim)
        }

        Spacer(Modifier.height(12.dp))

        GlassCard(Modifier.fillMaxWidth()) {
            Text(
                stringResource(R.string.about_dev_section),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = p.accent
            )
            Spacer(Modifier.height(8.dp))
            Text(content.aboutDev, style = MaterialTheme.typography.bodyMedium, color = p.textDim)
            Spacer(Modifier.height(10.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                NeonChip(
                    stringResource(R.string.link_facebook), false,
                    { openUrl(ctx, content.facebook) }, categoryColor("docs"), Modifier.weight(1f)
                )
                NeonChip(
                    stringResource(R.string.link_telegram), false,
                    { openUrl(ctx, content.telegram) }, categoryColor("audio"), Modifier.weight(1f)
                )
                NeonChip(
                    stringResource(R.string.link_portfolio), false,
                    { openUrl(ctx, content.portfolio) }, categoryColor("apk"), Modifier.weight(1f)
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        GlassCard(Modifier.fillMaxWidth()) {
            TextButton(onClick = { openUrl(ctx, content.privacy.ifBlank { Links.PRIVACY }) }) {
                Text(stringResource(R.string.about_privacy), color = p.accent)
            }
            TextButton(onClick = { openUrl(ctx, Links.SOURCE) }) {
                Text(stringResource(R.string.about_source), color = p.accent)
            }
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
            if (content.updated.isNotBlank()) {
                Text(
                    "${stringResource(R.string.about_updated)}: ${content.updated}",
                    style = MaterialTheme.typography.bodySmall,
                    color = p.textDim
                )
            }
        }

        Spacer(Modifier.height(12.dp))
        Text(
            stringResource(R.string.about_offline),
            style = MaterialTheme.typography.bodySmall,
            color = p.textDim
        )
        Spacer(Modifier.height(24.dp))
    }
}
