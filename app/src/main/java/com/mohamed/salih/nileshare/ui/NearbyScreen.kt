package com.mohamed.salih.nileshare.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mohamed.salih.nileshare.R
import com.mohamed.salih.nileshare.core.Hotspot
import com.mohamed.salih.nileshare.core.TransferSession
import com.mohamed.salih.nileshare.core.WifiDirect

private fun human(bytes: Long): String = when {
    bytes >= 1_073_741_824 -> String.format("%.2f GB", bytes / 1_073_741_824.0)
    bytes >= 1_048_576 -> String.format("%.1f MB", bytes / 1_048_576.0)
    bytes >= 1024 -> String.format("%.0f KB", bytes / 1024.0)
    else -> "$bytes B"
}

@Composable
fun NearbyScreen(
    session: TransferSession,
    mode: String,
    onChat: () -> Unit,
    onDone: () -> Unit
) {
    val sending = mode == "send"
    val ctx = LocalContext.current
    val p = LocalPalette.current
    var tick by remember { mutableIntStateOf(0) }
    var scanning by remember { mutableStateOf(false) }
    var ssidInput by remember { mutableStateOf("") }
    var passInput by remember { mutableStateOf("") }
    var addressInput by remember { mutableStateOf("192.168.43.1") }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        tick++
        session.beginAutomatic()
    }
    val missing = remember(tick) { WifiDirect.missing(ctx) }
    val locationOn = remember(tick) { WifiDirect.locationOn(ctx) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) tick++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // One card, one button. Nothing appears at all once the permission is held.

    // Two different screens, not one screen in two moods: send searches for the
    // other phone, receive is the host and shows its code straight away.
    LaunchedEffect(mode) {
        // Each route owns its flow, so switching routes can never inherit the
        // other one's state.
        if (sending) session.beginSend() else session.beginReceive()
    }

    // Returning from the permission dialog or from app settings continues the
    // join on its own, so he never has to press the same thing twice. It fires
    // once per resume, not in a loop.
    var lastAutoJoin by remember { mutableIntStateOf(0) }
    LaunchedEffect(tick, missing.isEmpty(), locationOn) {
        if (missing.isEmpty() && locationOn && tick != lastAutoJoin) {
            lastAutoJoin = tick
            // Carry on exactly where he was, without asking for another tap.
            when {
                session.hsRole == "guest" && addressInput.isNotBlank() ->
                    session.connectToAddress(addressInput, session.port)
                session.phase == "hotspot" && session.hsRole == "host" && session.hsSsid.isBlank() ->
                    session.startHotspotHost()
                session.phase == "idle" || session.phase == "discovering" ->
                    if (sending) session.beginSend() else session.beginReceive()
            }
        }
    }

    // The send screen must show the network it is really on and the address it
    // will really dial, so a wrong address is visible before he presses anything.
    LaunchedEffect(session.phase, tick) { session.refreshNetwork() }
    LaunchedEffect(session.joinedGateway) {
        val gw = session.joinedGateway
        if (gw.isNotBlank() && addressInput != gw) addressInput = gw
    }

    // Safety net: receive must never sit on a search screen. If it ever does,
    // the code is forced up after two seconds.
    LaunchedEffect(session.phase) {
        if (!sending && (session.phase == "idle" || session.phase == "discovering")) {
            kotlinx.coroutines.delay(2000)
            session.showCode()
        }
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        var advanced by remember { mutableStateOf(false) }
        val error = session.error
        val live = session.phase in setOf("connected", "offered", "offering", "pulling", "sending", "receiving", "done")
        val wifiOn = WifiDirect.wifiOn(ctx)

        // One short changing line, never a form.
        val stage = when (session.phase) {
            "idle", "discovering" -> if (sending) "بدور على الجهاز التاني…" else "بجهز الاستقبال…"
            "hotspot" -> if (session.hsRole == "host") "جاهز للاستقبال — سيب الشاشة دي مفتوحة"
                         else "بدخل شبكة الجهاز التاني…"
            "connected" -> "اتصلنا — بستنى الرد"
            "pulling" -> "بفتح الاتصال…"
            "offering" -> "مستني الجهاز التاني يقبل…"
            "sending" -> "بيبعت…"
            "receiving" -> "بيستقبل…"
            "done" -> "خلص"
            else -> ""
        }

        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            HeroGlobe(active = session.phase !in setOf("done", "error"))
            if (stage.isNotBlank()) {
                Text(
                    stage,
                    style = MaterialTheme.typography.titleSmall,
                    color = p.accent,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (error != null && !live) {
                Text(
                    error,
                    style = MaterialTheme.typography.labelSmall,
                    color = p.accent2,
                    maxLines = 3,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                )
            }

            when (session.phase) {
                "offered" -> {
                    Spacer(Modifier.height(10.dp))
                    GlassCard(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                        Text(
                            "${session.peerName} عايز يبعتلك ${session.offers.size} ملف",
                            style = MaterialTheme.typography.titleSmall,
                            color = p.text
                        )
                        session.offers.take(5).forEach {
                            Text("• ${it.name} — ${human(it.size)}", style = MaterialTheme.typography.bodySmall, color = p.textDim)
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { session.accept() }, modifier = Modifier.weight(1f)) {
                                Text("قبول", color = androidx.compose.ui.graphics.Color.White)
                            }
                            OutlinedButton(onClick = { session.reject(); onDone() }, modifier = Modifier.weight(1f)) {
                                Text("رفض")
                            }
                        }
                    }
                }

                "sending", "receiving" -> {
                    Spacer(Modifier.height(10.dp))
                    val total = if (session.bytesTotal > 0) session.bytesTotal else 1
                    val frac = (session.bytesDone.toFloat() / total).coerceIn(0f, 1f)
                    GlassCard(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                        LinearProgressIndicator(progress = { frac }, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "${(frac * 100).toInt()}% · ${human(session.bytesDone)} من ${human(session.bytesTotal)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = p.textDim
                        )
                        Spacer(Modifier.height(12.dp))
                        OutlinedButton(onClick = { session.cancel(); onDone() }, modifier = Modifier.fillMaxWidth()) {
                            Text("إنهاء الجلسة")
                        }
                    }
                }

                "done" -> {
                    Spacer(Modifier.height(10.dp))
                    GlassCard(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                        Text("خلص — ${human(session.bytesDone)} اتنقلوا", style = MaterialTheme.typography.titleSmall, color = p.accent2)
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = { session.reset(); onDone() }, modifier = Modifier.fillMaxWidth()) {
                            Text("تمام", color = androidx.compose.ui.graphics.Color.White)
                        }
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(onClick = { session.reset() }, modifier = Modifier.fillMaxWidth()) {
                            Text("ابعت حاجة تانية")
                        }
                    }
                }

                else -> {
                    // Everything automatic: one progress line and one way out.
                    Spacer(Modifier.height(12.dp))
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(12.dp))
                    if (missing.isNotEmpty() || !locationOn) {
                        LocationGate(
                            permMissing = missing,
                            locationOn = locationOn,
                            onAsk = { permLauncher.launch(missing.ifEmpty { WifiDirect.permissions().toList() }.toTypedArray()) }
                        )
                    }
                    if (!wifiOn) {
                        Button(
                            onClick = {
                                safeLaunch({ }) {
                                    val opened = if (Build.VERSION.SDK_INT >= 29) {
                                        try {
                                            ctx.startActivity(Intent(Settings.Panel.ACTION_WIFI).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                            true
                                        } catch (e: Exception) {
                                            false
                                        }
                                    } else {
                                        false
                                    }
                                    if (!opened) {
                                        ctx.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("شغّل الواي فاي", color = androidx.compose.ui.graphics.Color.White)
                        }
                    } else {
                        OutlinedButton(
                            onClick = { session.reset(); onDone() },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (sending) "إلغاء" else "إنهاء الجلسة")
                        }
                    }
                }
            }

            // Everything network-shaped lives here, collapsed, and he never has
            // to open it.
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = { advanced = !advanced }) {
                Text(if (advanced) "إخفاء الخيارات المتقدمة" else "خيارات متقدمة", color = p.textDim)
            }
            if (advanced) {
                HotspotProgress(session)
                Spacer(Modifier.height(8.dp))
                ScanPane(
                    scanning = scanning,
                    ssid = ssidInput,
                    pass = passInput,
                    onScan = { scanning = true },
                    onScanResult = { text ->
                        scanning = false
                        val parsed = parseQrPayload(text)
                        if (parsed != null) {
                            ssidInput = parsed.ssid
                            passInput = parsed.pass
                            if (parsed.ip.isNotBlank()) addressInput = parsed.ip
                            if (parsed.ssid.isNotBlank()) {
                                session.joinHotspot(parsed.ssid, parsed.pass, parsed.port)
                            } else if (parsed.ip.isNotBlank()) {
                                session.connectToAddress(parsed.ip, parsed.port)
                            } else {
                                session.showScanWithoutAddress()
                            }
                        }
                    },
                    onScanCancel = { scanning = false },
                    onSsid = { ssidInput = it },
                    onPass = { passInput = it },
                    onJoin = { session.joinHotspot(ssidInput.trim(), passInput) },
                    address = addressInput,
                    onAddress = { addressInput = it },
                    onConnectAddress = { session.connectToAddress(addressInput) },
                    status = session.hsNote,
                    networkLine = "الشبكة: ${session.joinedSsid.ifBlank { "مفيش واي فاي" }} · عنوانك: ${session.joinedIp.ifBlank { "—" }}",
                    wifiOn = wifiOn
                )
                ConnectionDetails(session)
            }
            Spacer(Modifier.height(16.dp))
        }
    }

}

/**
 * The route that needs nothing from the ROM: both phones on the same Wi-Fi.
 * Shown on the receive screen always, and on the send screen whenever the
 * hotspot was refused, so there is always a way that works.
 */
/**
 * The glowing circle from his design. On the connect screens it carries the
 * state word instead of pushing a stack of cards in front of the layout.
 */
@Composable
private fun HeroGlobe(active: Boolean) {
    val p = LocalPalette.current
    val accent = p.accent
    val accent2 = p.accent2
    val transition = rememberInfiniteTransition(label = "globe")
    // A calm vortex: one full turn every 24 seconds, never a spinner.
    val spin by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(24_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "spin"
    )
    val pulse by transition.animateFloat(
        initialValue = 0.80f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(3_400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )
    Box(
        Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.size(190.dp)) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val r = size.minDimension / 2f * 0.82f
            // Soft glow, breathing.
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(
                        accent.copy(alpha = 0.30f * pulse),
                        accent.copy(alpha = 0.10f * pulse),
                        Color.Transparent
                    ),
                    center = Offset(cx, cy),
                    radius = size.minDimension / 2f * pulse
                ),
                radius = size.minDimension / 2f * pulse,
                center = Offset(cx, cy)
            )
            // The sphere.
            drawCircle(
                color = accent.copy(alpha = 0.55f),
                radius = r,
                center = Offset(cx, cy),
                style = Stroke(width = 1.6f)
            )
            // Meridians, turning.
            val step = Math.toRadians(spin.toDouble())
            for (i in 0 until 6) {
                val a = step + i * Math.PI / 6.0
                val w = (r * kotlin.math.abs(kotlin.math.cos(a))).toFloat()
                if (w < 1f) continue
                drawOval(
                    color = accent.copy(alpha = 0.30f),
                    topLeft = Offset(cx - w, cy - r),
                    size = Size(w * 2f, r * 2f),
                    style = Stroke(width = 1.2f)
                )
            }
            // Latitudes.
            for (i in 1..3) {
                val frac = i / 4f
                val ry = r * frac * 0.55f
                drawOval(
                    color = accent2.copy(alpha = 0.22f),
                    topLeft = Offset(cx - r, cy - ry),
                    size = Size(r * 2f, ry * 2f),
                    style = Stroke(width = 1.1f)
                )
            }
            // The button in the middle of it.
            drawCircle(color = accent.copy(alpha = if (active) 0.16f else 0.10f), radius = r * 0.52f, center = Offset(cx, cy))
            drawCircle(
                color = accent2.copy(alpha = 0.45f),
                radius = r * 0.52f,
                center = Offset(cx, cy),
                style = Stroke(width = 1.6f)
            )
        }
        Text("⇄", style = MaterialTheme.typography.headlineMedium, color = accent2)
    }
}

/** What the sending phone is joined to, and the address it will really dial. */
@Composable
private fun NetworkLine(session: TransferSession, address: String) {
    val p = LocalPalette.current
    GlassCard(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Text("الشبكة اللي أنت عليها", style = MaterialTheme.typography.titleSmall, color = p.accent)
        Text(
            session.joinedSsid.ifBlank { "مش متصل بأي واي فاي" },
            style = MaterialTheme.typography.bodyMedium,
            color = p.text
        )
        Spacer(Modifier.height(4.dp))
        Text(
            "عنوانك على الشبكة: ${session.joinedIp.ifBlank { "—" }}",
            style = MaterialTheme.typography.labelSmall,
            color = p.textDim
        )
        Text(
            "هتتصل بـ: ${address.ifBlank { "—" }}:${session.port}",
            style = MaterialTheme.typography.labelSmall,
            color = p.textDim
        )
        if (session.joinedSsid.isBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                "مش على واي فاي — ادخل شبكة الجهاز التاني الأول (أو نفس الراوتر)، وبعدها جرّب تاني.",
                style = MaterialTheme.typography.labelSmall,
                color = p.accent2
            )
        }
    }
}

@Composable
private fun SameWifiCard(session: TransferSession) {
    val p = LocalPalette.current
    val mine = remember(session.phase, session.hsIp) { session.ownAddresses() }
    GlassCard(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Text(
            if (session.hotspotFailed) "نقطة الاتصال مرفوضة — استخدم نفس شبكة الواي فاي" else "أسهل طريقة: نفس شبكة الواي فاي",
            style = MaterialTheme.typography.titleSmall,
            color = if (session.hotspotFailed) p.accent2 else p.accent
        )
        Spacer(Modifier.height(4.dp))
        Text(
            "وصّل الجهازين على نفس شبكة الواي فاي (أي راوتر)، وسيب الشاشتين مفتوحتين — التطبيق هيلاقي الجهاز التاني لوحده من غير نقطة اتصال ولا إعدادات.",
            style = MaterialTheme.typography.bodySmall,
            color = p.textDim
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "عنوان الجهاز ده: ${mine.joinToString(" / ").ifBlank { "لسه مش متصل بشبكة" }} · بورت ${session.port}",
            style = MaterialTheme.typography.labelSmall,
            color = p.textDim
        )
        if (mine.isEmpty()) {
            Spacer(Modifier.height(6.dp))
            Text(
                "مفيش شبكة واي فاي على الجهاز دلوقتي — وصّل الواي فاي الأول.",
                style = MaterialTheme.typography.labelSmall,
                color = p.accent2
            )
        }
        if (session.hotspotFailed) {
            Spacer(Modifier.height(8.dp))
            Text(
                "لو مفيش راوتر، شغّل نقطة اتصال من إعدادات الجهاز التاني وادخلها من إعدادات الواي فاي هنا، وبعدها اكتب عنوانه في الخانة تحت.",
                style = MaterialTheme.typography.labelSmall,
                color = p.textDim
            )
        }
    }
}

@Composable
private fun StepRow(label: String, done: Boolean, p: AppPalette) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            if (done) "✔" else "•",
            style = MaterialTheme.typography.bodySmall,
            color = if (done) p.accent2 else p.textDim
        )
        Spacer(Modifier.width(8.dp))
        Text(label, style = MaterialTheme.typography.bodySmall, color = if (done) p.text else p.textDim)
    }
}

@Composable
private fun LocationGate(
    permMissing: List<String>,
    locationOn: Boolean,
    onAsk: () -> Unit
) {
    val ctx = LocalContext.current
    val p = LocalPalette.current
    if (permMissing.isEmpty() && locationOn) return

    GlassCard(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        if (permMissing.isNotEmpty()) {
            Text(
                "صلاحية الموقع للتطبيق نفسه لسه مقفولة. أندرويد محتاجها عشان يشغّل نقطة الاتصال أو يتصل بالشبكة — الموقع نفسه مش مستخدم ولا بيتسجل.",
                style = MaterialTheme.typography.bodyMedium,
                color = p.accent2
            )
            Spacer(Modifier.height(10.dp))
            Button(onClick = onAsk, modifier = Modifier.fillMaxWidth()) {
                Text("اسمح بالصلاحية", color = androidx.compose.ui.graphics.Color.White)
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "لو مفيش نافذة بتظهر، معناها إن MIUI رفضتها قبل كده — افتح إعدادات التطبيق وفعّل «الموقع» من هناك.",
                style = MaterialTheme.typography.bodySmall,
                color = p.textDim
            )
            Spacer(Modifier.height(6.dp))
            OutlinedButton(onClick = {
                safeLaunch({ }) {
                    ctx.startActivity(
                        Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            android.net.Uri.fromParts("package", ctx.packageName, null)
                        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                }
            }, modifier = Modifier.fillMaxWidth()) {
                Text("افتح إعدادات التطبيق")
            }
        } else {
            Text(
                "الموقع مقفول من إعدادات الجهاز (مش من التطبيق). أندرويد بيمنع البحث والاتصال بالشبكات والموقع مقفول.",
                style = MaterialTheme.typography.bodyMedium,
                color = p.accent2
            )
            Spacer(Modifier.height(10.dp))
            Button(onClick = {
                safeLaunch({ }) {
                    ctx.startActivity(
                        Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                }
            }, modifier = Modifier.fillMaxWidth()) {
                Text("افتح إعدادات الموقع", color = androidx.compose.ui.graphics.Color.White)
            }
        }
    }
}

@Composable
private fun ConnectionDetails(session: TransferSession) {
    val p = LocalPalette.current
    val ctx = LocalContext.current
    var open by remember { mutableStateOf(false) }
    TextButton(onClick = { open = !open }) {
        Text(if (open) "إخفاء تفاصيل الاتصال" else "تفاصيل الاتصال", color = p.textDim)
    }
    if (open) {
        GlassCard(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
            Text("عناوين الجهاز: ${session.localNetworks}", style = MaterialTheme.typography.labelSmall, color = p.textDim)
            Text(
                "الواي فاي: ${if (WifiDirect.wifiOn(ctx)) "مفتوح" else "مقفول"} · Wi-Fi Direct: ${if (session.p2pEnabled) "متاح" else "مقفول"}",
                style = MaterialTheme.typography.labelSmall,
                color = p.textDim
            )
            val diag = session.lastDiagnostic
            Text(
                "آخر محاولة بحث: ${diag ?: "مفيش أخطاء"}",
                style = MaterialTheme.typography.labelSmall,
                color = p.textDim
            )
            Text(
                "لو الجهازين على شبكتين مختلفتين الأرقام دي مش هتتشابه، والبحث التلقائي مش هيلاقي حاجة.",
                style = MaterialTheme.typography.labelSmall,
                color = p.textDim
            )
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = { session.runSelfTest() }, modifier = Modifier.fillMaxWidth()) {
                Text("اختبر الاتصال على الجهاز ده")
            }
            val test = session.selfTest
            if (test != null) {
                Spacer(Modifier.height(6.dp))
                Text(
                    "نتيجة الاختبار: $test",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (test.startsWith("السوكيت")) p.accent2 else p.accent
                )
            }
        }
    }
}

@Composable
private fun ScanPane(
    scanning: Boolean,
    ssid: String,
    pass: String,
    address: String,
    onAddress: (String) -> Unit,
    onConnectAddress: () -> Unit,
    onScan: () -> Unit,
    onScanResult: (String) -> Unit,
    onScanCancel: () -> Unit,
    onSsid: (String) -> Unit,
    onPass: (String) -> Unit,
    onJoin: () -> Unit,
    status: String? = null,
    networkLine: String? = null,
    wifiOn: Boolean = true
) {
    val p = LocalPalette.current
    val ctx = LocalContext.current
    var scanNote by remember { mutableStateOf<String?>(null) }
    val hasCamera = remember {
        ctx.packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_CAMERA_ANY)
    }
    GlassCard(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Text("الاتصال بالجهاز التاني", style = MaterialTheme.typography.titleSmall, color = p.accent)
        // The state of the join lives here as one line inside his layout,
        // instead of another card pushing the network area off screen.
        if (!status.isNullOrBlank()) {
            Text(status, style = MaterialTheme.typography.labelSmall, color = p.accent2)
        }
        if (!networkLine.isNullOrBlank()) {
            Text(networkLine, style = MaterialTheme.typography.labelSmall, color = p.textDim)
        }
        if (!wifiOn) {
            // Nothing on this card can work with the radio off, so say it and
            // look it: the buttons below are disabled, not just unhelpful.
            Text(
                "الواي فاي مقفول — شغّله الأول، وبعدها الأزرار دي هتشتغل.",
                style = MaterialTheme.typography.labelSmall,
                color = p.accent2
            )
        }
        Spacer(Modifier.height(10.dp))
        if (scanning) {
            if (!hasCamera) {
                Text(
                    "مفيش كاميرا متاحة للتطبيق على الجهاز ده — اكتب اسم الشبكة تحت.",
                    style = MaterialTheme.typography.bodySmall,
                    color = p.accent2
                )
            } else {
                QrScanner(onResult = onScanResult, onCancel = onScanCancel)
            }
            Spacer(Modifier.height(8.dp))
            QrPhotoButton(
                onResult = { text -> scanNote = null; onScanResult(text) },
                onError = { msg -> scanNote = msg }
            )
            val note = scanNote
            if (note != null) {
                Spacer(Modifier.height(6.dp))
                Text(note, style = MaterialTheme.typography.labelSmall, color = p.accent2)
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = onScanCancel, modifier = Modifier.fillMaxWidth()) {
                Text("إلغاء المسح")
            }
        } else {
            Button(onClick = onScan, enabled = wifiOn, modifier = Modifier.fillMaxWidth()) {
                Text(
                    if (wifiOn) "امسح كود الجهاز التاني" else "شغّل الواي فاي الأول",
                    color = androidx.compose.ui.graphics.Color.White
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = ssid,
                    onValueChange = onSsid,
                    label = { Text("اسم الشبكة") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = pass,
                    onValueChange = onPass,
                    label = { Text("كلمة السر") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(8.dp))
            Button(onClick = onJoin, enabled = wifiOn, modifier = Modifier.fillMaxWidth()) {
                Text("اتصل", color = androidx.compose.ui.graphics.Color.White)
            }
            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = p.cardBorder)
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = address,
                onValueChange = onAddress,
                label = { Text("عنوان الجهاز (مثال 192.168.43.1)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = onConnectAddress,
                enabled = wifiOn,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("اتصل بالعنوان")
            }
        }
    }
}

@Composable
private fun HotspotProgress(session: TransferSession) {
    val p = LocalPalette.current
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    val note = session.hsNote
    if (note != null) {
        Text(note, style = MaterialTheme.typography.bodySmall, color = p.accent)
        Spacer(Modifier.height(10.dp))
    }
    if (session.hsRole == "host" && session.hsSsid.isNotBlank()) {
        GlassCard(Modifier.fillMaxWidth()) {
            Text("الشبكة: ${session.hsSsid}", style = MaterialTheme.typography.titleSmall, color = p.text)
            Text("كلمة السر: ${session.hsPass}", style = MaterialTheme.typography.bodyMedium, color = p.text)
            if (session.hsIp.isNotBlank()) {
                // Copyable, so it can be typed on the other phone when the code
                // carries something wrong.
                SelectionContainer {
                    Text(
                        "العنوان: ${session.hsIp}:${session.port}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = p.text
                    )
                }
                TextButton(onClick = { clipboard.setText(AnnotatedString("${session.hsIp}:${session.port}")) }) {
                    Text("انسخ العنوان", color = p.accent)
                }
            }
            Text(
                if (session.listening) "بستمع على ${session.listenOn} (كل الواجهات)" else "بجهّز الاستماع…",
                style = MaterialTheme.typography.bodySmall,
                color = if (session.listening) p.accent2 else p.textDim
            )
            val bindError = session.listenError
            if (bindError != null) {
                Text(
                    "الاستماع فشل: $bindError",
                    style = MaterialTheme.typography.bodySmall,
                    color = p.accent2
                )
            }
            if (session.hotspotInterface.isNotBlank()) {
                Text(
                    "واجهة نقطة الاتصال: ${session.hotspotInterface} · ${session.hsIp}",
                    style = MaterialTheme.typography.labelSmall,
                    color = p.textDim
                )
            }
            if (session.hsIp.isNotBlank() && session.listening) {
                Spacer(Modifier.height(6.dp))
                SelectionContainer {
                    Text(
                        "اختبر الوصول من متصفح الجهاز التاني: http://${session.hsIp}:${session.port}",
                        style = MaterialTheme.typography.labelSmall,
                        color = p.accent
                    )
                }
                TextButton(onClick = {
                    clipboard.setText(AnnotatedString("http://${session.hsIp}:${session.port}"))
                }) {
                    Text("انسخ لينك الاختبار", color = p.accent)
                }
            }
            Spacer(Modifier.height(12.dp))
            if (session.hsIp.isBlank()) {
                Text("بستنى عنوان الشبكة…", style = MaterialTheme.typography.bodySmall, color = p.accent)
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            } else {
            Text("امسح الكود من الجهاز التاني:", style = MaterialTheme.typography.bodySmall, color = p.textDim)
            Spacer(Modifier.height(8.dp))
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                QrImage(qrPayload(session.hsSsid, session.hsPass, session.hsIp, session.port), sizeDp = 260)
            }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                "لو الجهاز التاني مش عارف يمسح الكود، اكتب اسم الشبكة وكلمة السر بنفسهم.",
                style = MaterialTheme.typography.bodySmall,
                color = p.textDim
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            "ملقاش جهاز — امسح الكود ده من التليفون التاني.",
            style = MaterialTheme.typography.bodyMedium,
            color = p.accent2
        )
        Spacer(Modifier.height(4.dp))
        Text(
            "على التليفون التاني: امسح الكود، وأندرويد هيسأله مرة واحدة يدخل على الشبكة — دوس «اتصال».",
            style = MaterialTheme.typography.bodySmall,
            color = p.textDim
        )
    } else if (session.hsRole == "host") {
        Text("بشغّل نقطة الاتصال…", style = MaterialTheme.typography.bodySmall, color = p.textDim)
    } else if (session.hsRole == "guest") {
        if (session.error == null) {
            Text("بيدخل على الشبكة…", style = MaterialTheme.typography.bodySmall, color = p.textDim)
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        } else {
            // The card at the top already carries the message; this only says
            // what to do about it.
            Text(
                "اتأكد إن الجهاز التاني لسه شغال نقطة اتصال، وبعدها جرّب تاني.",
                style = MaterialTheme.typography.bodySmall,
                color = p.textDim
            )
        }
    }
}
