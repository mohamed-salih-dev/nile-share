package com.mohamed.salih.nileshare.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mohamed.salih.nileshare.core.TransferSession
import com.mohamed.salih.nileshare.core.WifiDirect

private fun human(bytes: Long): String = when {
    bytes >= 1_073_741_824 -> String.format("%.2f GB", bytes / 1_073_741_824.0)
    bytes >= 1_048_576 -> String.format("%.1f MB", bytes / 1_048_576.0)
    bytes >= 1024 -> String.format("%.0f KB", bytes / 1024.0)
    else -> "$bytes B"
}

@Composable
fun NearbyScreen(session: TransferSession, onChat: () -> Unit, onDone: () -> Unit) {
    val ctx = LocalContext.current
    val p = LocalPalette.current
    var tick by remember { mutableIntStateOf(0) }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { tick++ }
    val missing = WifiDirect.missing(ctx)

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        when (session.phase) {
            "idle", "discovering" -> {
                if (missing.isNotEmpty()) {
                    GlassCard(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                        Text(
                            "عشان ZAQVILO يلاقي الأجهزة القريبة، أندرويد بيطلب صلاحية «الأجهزة القريبة» (وعلى أندرويد ١٢ وتحت بيسأل عن الموقع). التطبيق مش بيقرا موقعك ولا بيبعت أي حاجة لأي سيرفر — الصلاحية دي هي الطريقة الوحيدة اللي أندرويد بيسمح بيها بالبحث عن أجهزة Wi-Fi Direct.",
                            style = MaterialTheme.typography.bodySmall,
                            color = p.textDim
                        )
                        Spacer(Modifier.height(10.dp))
                        Button(onClick = {
                            safeLaunch({ }) { permLauncher.launch(missing.toTypedArray()) }
                        }) {
                            Text("اسمح بالصلاحية")
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { session.startDiscovery() }, modifier = Modifier.weight(1f)) {
                        Text("ابدأ البحث عن أجهزة")
                    }
                    OutlinedButton(onClick = { session.stopDiscovery() }) { Text("وقف") }
                }
                Text(
                    if (session.phase == "discovering") "بيدور…" else "اضغط ابدأ البحث",
                    style = MaterialTheme.typography.bodySmall,
                    color = p.accent
                )
                if (session.peers.isEmpty()) {
                    Text("مفيش أجهزة ظاهرة لسه", style = MaterialTheme.typography.bodySmall, color = p.textDim)
                } else {
                    LazyColumn(contentPadding = PaddingValues(vertical = 8.dp)) {
                        items(session.peers) { peer ->
                            GlassCard(Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(peer.name, style = MaterialTheme.typography.titleSmall, color = p.text)
                                        Text(peer.statusLabel, style = MaterialTheme.typography.bodySmall, color = p.textDim)
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Button(onClick = { session.connect(peer) }) { Text("اتصال") }
                                }
                            }
                        }
                    }
                }
            }

            "connecting", "linking" -> {
                Text("بيتصل بـ ${session.peerName}…", style = MaterialTheme.typography.bodyMedium, color = p.text)
                Text("سيب الشاشتين مفتوحين وقريبين من بعض", style = MaterialTheme.typography.bodySmall, color = p.textDim)
            }

            "connected" -> {
                GlassCard(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                    Text("متصل بـ ${session.peerName}", style = MaterialTheme.typography.titleSmall, color = p.accent2)
                    Text("الملفات هتتبعت على الاتصال المحلي ده", style = MaterialTheme.typography.bodySmall, color = p.textDim)
                    Spacer(Modifier.height(10.dp))
                    Button(onClick = onChat) { Text(stringResource(com.mohamed.salih.nileshare.R.string.chat_open)) }
                }
            }

            "offered" -> {
                GlassCard(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                    Text("${session.peerName} عايز يبعتلك ${session.offers.size} ملف", style = MaterialTheme.typography.titleSmall, color = p.text)
                    session.offers.forEach {
                        Text("• ${it.name} — ${human(it.size)}", style = MaterialTheme.typography.bodySmall, color = p.textDim)
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { session.accept() }) { Text("قبول") }
                        OutlinedButton(onClick = { session.reject(); onDone() }) { Text("رفض") }
                    }
                }
            }

            "sending", "receiving" -> {
                val total = if (session.bytesTotal > 0) session.bytesTotal else 1
                val frac = (session.bytesDone.toFloat() / total).coerceIn(0f, 1f)
                GlassCard(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                    Text(
                        if (session.phase == "sending") "بيبعت لـ ${session.peerName}" else "بيستقبل من ${session.peerName}",
                        style = MaterialTheme.typography.titleSmall,
                        color = p.text
                    )
                    Spacer(Modifier.height(10.dp))
                    LinearProgressIndicator(progress = { frac }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    Text("${(frac * 100).toInt()}% · ${human(session.bytesDone)} من ${human(session.bytesTotal)}", style = MaterialTheme.typography.bodySmall, color = p.textDim)
                    val speed = session.speedBps
                    if (speed > 0) {
                        val remaining = (session.bytesTotal - session.bytesDone).coerceAtLeast(0)
                        val eta = remaining / speed
                        Text("${human(speed)}/ث · باقي ${eta}ث", style = MaterialTheme.typography.bodySmall, color = p.textDim)
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (session.paused) {
                            Button(onClick = { session.resume() }) { Text("استئناف") }
                        } else {
                            OutlinedButton(onClick = { session.pause() }) { Text("إيقاف مؤقت") }
                        }
                        OutlinedButton(onClick = { session.cancel(); onDone() }) { Text("إلغاء") }
                    }
                }
            }

            "done" -> {
                GlassCard(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                    Text("خلص", style = MaterialTheme.typography.titleMedium, color = p.accent2)
                    Text("${human(session.bytesDone)} اتنقلوا", style = MaterialTheme.typography.bodySmall, color = p.textDim)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { session.reset(); onDone() }) { Text("تمام") }
                        OutlinedButton(onClick = onChat) { Text(stringResource(com.mohamed.salih.nileshare.R.string.chat_open)) }
                    }
                }
            }

            "cancelled" -> {
                Text("اتلغى", style = MaterialTheme.typography.bodyMedium, color = p.text)
                Button(onClick = { session.reset(); onDone() }) { Text("رجوع") }
            }

            else -> {
                Text(session.error ?: "حصل خطأ", style = MaterialTheme.typography.bodyMedium, color = p.text)
                TextButton(onClick = { session.reset() }) { Text("جرّب تاني") }
            }
        }
    }
}
