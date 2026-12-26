package com.mohamed.salih.nileshare.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mohamed.salih.nileshare.core.Prefs
import com.mohamed.salih.nileshare.R

@Composable
private fun MenuRow(icon: ImageVector, label: String, onClick: () -> Unit) {
    val p = LocalPalette.current
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = p.accent, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(14.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge, color = p.text)
    }
    HorizontalDivider(color = p.cardBorder)
}

@Composable
fun MenuScreen(onOpen: (String) -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
        GlassCard(Modifier.fillMaxWidth().padding(top = 8.dp)) {
            MenuRow(Icons.Filled.Lock, stringResource(R.string.decrypt_title)) { onOpen("decrypt") }
            MenuRow(Icons.Filled.Info, stringResource(R.string.tile_receive)) { onOpen("receive") }
            MenuRow(Icons.Filled.Info, stringResource(R.string.about_us)) { onOpen("about") }
        }
        Spacer(Modifier.height(16.dp))
        Text(
            stringResource(R.string.encrypted_note),
            style = MaterialTheme.typography.bodySmall,
            color = LocalPalette.current.textDim
        )
    }
}

@Composable
fun NotificationsScreen() {
    val p = LocalPalette.current
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
        GlassCard(Modifier.fillMaxWidth().padding(top = 8.dp)) {
            Text(stringResource(R.string.notif_title), style = MaterialTheme.typography.titleMedium, color = p.text)
            Spacer(Modifier.height(10.dp))
            Text(stringResource(R.string.notif_welcome), style = MaterialTheme.typography.bodySmall, color = p.textDim)
            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = p.cardBorder)
            Spacer(Modifier.height(12.dp))
            Text(stringResource(R.string.notif_enc), style = MaterialTheme.typography.bodySmall, color = p.textDim)
        }
    }
}


/**
 * «المكافآت». Nothing awards points yet, so this says exactly that instead of
 * showing a balance that means nothing.
 */
@Composable
fun RewardsScreen(prefs: Prefs) {
    val p = LocalPalette.current
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(8.dp))
        GlassCard(Modifier.fillMaxWidth()) {
            Text("المكافآت", style = MaterialTheme.typography.titleMedium, color = p.text)
            Spacer(Modifier.height(10.dp))
            Text("رصيدك: ${prefs.points} نقطة", style = MaterialTheme.typography.headlineSmall, color = p.accent)
            Spacer(Modifier.height(10.dp))
            Text(
                "لسه مفيش نظام نقاط شغال. أول ما يبقى فيه مكافآت على المشاركة، الرصيد هنا هيتحرك لوحده.",
                style = MaterialTheme.typography.bodySmall,
                color = p.textDim
            )
        }
    }
}

/** «بريميوم». There is no subscription, so the screen says so. */
@Composable
fun PremiumScreen() {
    val p = LocalPalette.current
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(8.dp))
        GlassCard(Modifier.fillMaxWidth()) {
            Text("بريميوم", style = MaterialTheme.typography.titleMedium, color = p.text)
            Spacer(Modifier.height(10.dp))
            Text(
                "مفيش اشتراك متاح دلوقتي. التطبيق مجاني بالكامل، ولو بقى فيه نسخة مدفوعة هتلاقيها هنا.",
                style = MaterialTheme.typography.bodySmall,
                color = p.textDim
            )
        }
    }
}
