package com.mohamed.salih.nileshare.core

import android.content.Context
import android.net.Uri
import android.net.wifi.p2p.WifiP2pInfo
import android.os.Build
import android.provider.OpenableColumns
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class ChatMsg(val text: String, val mine: Boolean, val time: Long, val delivered: Boolean)

/** Which radio carries the transfer: automatic peer-to-peer, or a portable hotspot. */
enum class Transport { DIRECT, HOTSPOT }

/**
 * Holds one nearby-transfer session: discovery, the radio link and its
 * progress. State is Compose-observable so screens just read it.
 *
 * Two transports share one TCP protocol ([Link]):
 *  - DIRECT  — Wi-Fi Direct discovery and group; nothing to type, but the ROM
 *              can refuse discovery outright.
 *  - HOTSPOT — one phone opens a portable hotspot, the other joins it by name
 *              and password (or a QR code), then dials the host's address.
 */
class TransferSession(private val ctx: Context) {

    private val wifi = WifiDirect(ctx)
    private var link: Link? = null
    private val writeLock = Any()

    private var hotspotHost: HotspotHost? = null
    private var hotspotGuest: HotspotGuest? = null

    @Volatile
    private var discovering = false
    private var discoverThread: Thread? = null
    private var hostThread: Thread? = null

    var phase by mutableStateOf("idle")
        private set
    var peers by mutableStateOf<List<Peer>>(emptyList())
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var peerName by mutableStateOf("")
        private set
    var myName by mutableStateOf("جهاز")
        private set
    var isGroupOwner by mutableStateOf(false)
        private set
    var offers by mutableStateOf<List<Offer>>(emptyList())
        private set
    var bytesDone by mutableStateOf(0L)
        private set
    var bytesTotal by mutableStateOf(0L)
        private set
    var speedBps by mutableStateOf(0L)
        private set
    var receiving by mutableStateOf(false)
        private set
    var lastReceived by mutableStateOf<String?>(null)
        private set
    var paused by mutableStateOf(false)
        private set

    // Transport + hotspot state, read by the nearby screen.
    var transport by mutableStateOf(Transport.DIRECT)
        private set
    var p2pEnabled by mutableStateOf(true)
        private set
    var hsRole by mutableStateOf("")
        private set
    var hsSsid by mutableStateOf("")
        private set
    var hsPass by mutableStateOf("")
        private set
    var hsIp by mutableStateOf("")
        private set
    var hsNote by mutableStateOf<String?>(null)
        private set

    @Volatile
    private var decision: Boolean? = null

    var messages by mutableStateOf<List<ChatMsg>>(emptyList())
        private set
    var lastPeer: Peer? = null
        private set

    private var sendUris: List<Uri> = emptyList()
    private var sendNames: List<String> = emptyList()
    private var sendSizes: List<Long> = emptyList()
    private var lastTick = 0L
    private var lastBytes = 0L

    val store = FileStore(ctx)

    init {
        wifi.onPeers = { list -> peers = list }
        wifi.onThisDevice = { name -> myName = name }
        wifi.onError = { msg -> if (error == null) error = msg }
        wifi.onState = { enabled -> p2pEnabled = enabled }
        wifi.onConnection = { info -> onConnection(info) }
        wifi.start()
    }

    fun useDirect() {
        transport = Transport.DIRECT
    }

    fun useHotspot() {
        transport = Transport.HOTSPOT
    }

    /**
     * Keeps asking for peers until discovery is stopped. A single
     * discoverPeers() call gives one short burst and then the list goes quiet,
     * which looks exactly like "no devices found".
     */
    fun startDiscovery() {
        error = null
        phase = "discovering"
        wifi.start()
        wifi.discover()
        discovering = true
        val running = discoverThread
        if (running != null && running.isAlive) return
        discoverThread = Thread {
            var waited = 0
            while (discovering) {
                try {
                    Thread.sleep(250)
                } catch (e: InterruptedException) {
                    break
                }
                waited += 250
                if (waited >= 8000) {
                    waited = 0
                    if (discovering) wifi.discover()
                }
            }
        }.also {
            it.isDaemon = true
            it.start()
        }
    }

    fun stopDiscovery() {
        discovering = false
        discoverThread = null
        wifi.stopDiscover()
        if (phase == "discovering") phase = "idle"
    }

    fun connect(peer: Peer) {
        error = null
        phase = "connecting"
        peerName = peer.name
        lastPeer = peer
        loadChat(peer.name)
        wifi.connect(peer)
    }

    fun reconnect() {
        val peer = lastPeer ?: return
        phase = "connecting"
        connect(peer)
    }

    // ---- hotspot: one phone hosts ----

    fun startHotspotHost() {
        error = null
        if (!Hotspot.supported()) {
            error = "نقطة الاتصال محتاجة أندرويد ٨ أو أحدث"
            return
        }
        if (WifiDirect.missing(ctx).isNotEmpty()) {
            error = "محتاج صلاحية «الأجهزة القريبة» (وعلى أندرويد ١٢ وتحت صلاحية الموقع) الأول"
            return
        }
        transport = Transport.HOTSPOT
        hsRole = "host"
        phase = "hotspot"
        hsNote = "بشغّل نقطة الاتصال…"
        val host = hotspotHost ?: HotspotHost(ctx).also { hotspotHost = it }
        host.onReady = { ssid, pass ->
            hsSsid = ssid
            hsPass = pass
            hsNote = "نقطة الاتصال شغالة — استنى الجهاز التاني يدخل"
            listenForGuest()
        }
        host.onError = { msg ->
            error = msg
            hsNote = null
        }
        host.start()
    }

    private fun listenForGuest() {
        val running = hostThread
        if (running != null && running.isAlive) return
        hostThread = Thread {
            var tries = 0
            while (hsIp.isBlank() && tries < 30) {
                Hotspot.hostAddress()?.let { hsIp = it }
                if (hsIp.isNotBlank()) break
                try {
                    Thread.sleep(500)
                } catch (e: InterruptedException) {
                    return@Thread
                }
                tries++
            }
            try {
                val l = Link.host(Hotspot.PORT, 600_000)
                attach(l)
            } catch (e: Exception) {
                if (phase == "hotspot") error = "الاستقبال وقف: ${e.message ?: "خطأ"}"
            }
        }.also {
            it.isDaemon = true
            it.start()
        }
    }

    // ---- hotspot: the other phone joins ----

    fun joinHotspot(ssid: String, pass: String) {
        error = null
        if (Build.VERSION.SDK_INT < 29) {
            error = "الاتصال بنقطة الاتصال محتاج أندرويد ١٠ أو أحدث"
            return
        }
        if (WifiDirect.missing(ctx).isNotEmpty()) {
            error = "محتاج صلاحية «الأجهزة القريبة» (وعلى أندرويد ١٢ وتحت صلاحية الموقع) الأول"
            return
        }
        transport = Transport.HOTSPOT
        hsRole = "guest"
        phase = "hotspot"
        hsNote = "بتصل بـ $ssid…"
        val guest = hotspotGuest ?: HotspotGuest(ctx).also { hotspotGuest = it }
        guest.join(
            ssid,
            pass,
            onJoined = { network, hostIp ->
                hsIp = hostIp
                hsNote = "اتصلت بالشبكة — بفتح الاتصال…"
                Thread {
                    try {
                        attach(Link.joinOn(network, hostIp, Hotspot.PORT))
                    } catch (e: Exception) {
                        error = "مش قادر أوصل للجهاز التاني: ${e.message ?: "خطأ"}"
                        hsNote = null
                    }
                }.start()
            },
            onError = { msg ->
                error = msg
                hsNote = null
            }
        )
    }

    fun stopHotspot() {
        hotspotHost?.stop()
        hotspotHost = null
        hotspotGuest?.stop()
        hotspotGuest = null
        hostThread = null
        hsRole = ""
        hsNote = null
        hsSsid = ""
        hsPass = ""
        hsIp = ""
        if (phase == "hotspot") phase = "idle"
    }

    /** Clears a hotspot error without tearing the whole session down. */
    fun clearError() {
        error = null
    }

    private fun attach(l: Link) {
        link = l
        Thread {
            try {
                l.sendHello(myName)
                peerName = l.readHello()
                phase = "connected"
                hsNote = null
                error = null
                startReading()
                if (sendUris.isNotEmpty()) startSending()
            } catch (e: Exception) {
                error = "الاتصال اتقطع: ${e.message ?: "خطأ"}"
                phase = "error"
            }
        }.start()
    }

    fun sendChat(text: String) {
        val l = link ?: run {
            error = "مفيش اتصال"
            return
        }
        if (text.isBlank()) return
        try {
            synchronized(writeLock) { l.sendChat(text) }
            val msg = ChatMsg(text, true, System.currentTimeMillis(), true)
            messages = messages + msg
            saveChat()
        } catch (e: Exception) {
            error = "الرسالة ما اتبعتتش"
        }
    }

    private fun addIncoming(text: String) {
        messages = messages + ChatMsg(text, false, System.currentTimeMillis(), true)
        saveChat()
        val l = link ?: return
        try {
            synchronized(writeLock) { l.sendAck() }
        } catch (e: Exception) {
            // ignore
        }
    }

    private fun chatKey() = "chat_" + (peerName.ifBlank { "peer" })

    private fun loadChat(peer: String) {
        messages = emptyList()
        val raw = ctx.getSharedPreferences("nile_share", Context.MODE_PRIVATE).getString(chatKey(), null) ?: return
        try {
            val arr = JSONArray(raw)
            messages = (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                ChatMsg(o.optString("t"), o.optBoolean("m"), o.optLong("ts"), true)
            }
        } catch (e: Exception) {
            messages = emptyList()
        }
    }

    private fun saveChat() {
        val arr = JSONArray()
        messages.takeLast(200).forEach {
            arr.put(JSONObject().put("t", it.text).put("m", it.mine).put("ts", it.time))
        }
        ctx.getSharedPreferences("nile_share", Context.MODE_PRIVATE).edit().putString(chatKey(), arr.toString()).apply()
    }

    private fun onConnection(info: WifiP2pInfo?) {
        if (info == null || !info.groupFormed) return
        isGroupOwner = info.isGroupOwner
        val host = info.groupOwnerAddress?.hostAddress ?: return
        phase = "linking"
        Thread {
            try {
                val l = if (info.isGroupOwner) {
                    Link.host(WifiDirect.PORT)
                } else {
                    Link.join(host, WifiDirect.PORT)
                }
                attach(l)
            } catch (e: Exception) {
                error = "الاتصال اتقطع: ${e.message ?: "خطأ"}"
                phase = "error"
            }
        }.start()
    }

    fun offerFiles(uris: List<Uri>) {
        sendUris = uris
        sendNames = uris.map { ShareEngine.displayName(ctx, it) }
        sendSizes = uris.map { sizeOf(it) }
        bytesTotal = sendSizes.sum()
        bytesDone = 0
        receiving = false
        if (link != null) {
            startSending()
        } else if (transport == Transport.HOTSPOT) {
            phase = "hotspot"
        } else {
            startDiscovery()
        }
    }

    private fun startSending() {
        val l = link ?: return
        Thread {
            try {
                synchronized(writeLock) { l.sendOffer(sendNames.zip(sendSizes) { n, s -> Offer(n, s) }) }
                var waited = 0
                while (decision == null && waited < 120_000) {
                    Thread.sleep(150)
                    waited += 150
                }
                val accepted = decision ?: false
                if (!accepted) {
                    error = "الطرف التاني رفض الملفات"
                    phase = "error"
                    return@Thread
                }
                phase = "sending"
                lastTick = System.currentTimeMillis()
                lastBytes = 0
                l.sendFiles(ctx, sendUris, sendNames, sendSizes) { done ->
                    updateProgress(done)
                }
                phase = "done"
            } catch (e: Exception) {
                if (phase != "cancelled") {
                    error = "الإرسال وقف: ${e.message ?: "خطأ"}"
                    phase = "error"
                }
            }
        }.start()
    }

    private fun startReading() {
        val l = link ?: return
        Thread {
            try {
                l.receiveLoop(
                    File(ctx.filesDir, "files/in"),
                    onOffer = { list ->
                        offers = list
                        bytesTotal = list.sumOf { it.size }
                        phase = "offered"
                    },
                    onDecision = { ok -> decision = ok },
                    onFileStart = { name, size ->
                        receiving = true
                        bytesTotal = size
                        bytesDone = 0
                        phase = "receiving"
                    },
                    onProgress = { done -> updateProgress(done) },
                    onChat = { text -> addIncoming(text) },
                    onAck = { }
                )
                if (phase == "receiving") {
                    phase = "done"
                    lastReceived = "اتسلمت"
                }
            } catch (e: Exception) {
                if (phase != "cancelled") {
                    error = "الاستقبال وقف: ${e.message ?: "خطأ"}"
                    phase = "error"
                }
            }
        }.start()
    }

    fun accept() {
        val l = link ?: return
        try {
            synchronized(writeLock) { l.sendDecision(true) }
            phase = "receiving"
        } catch (e: Exception) {
            error = "مش قادر أرد"
        }
    }

    fun reject() {
        val l = link ?: return
        try {
            synchronized(writeLock) { l.sendDecision(false) }
        } catch (e: Exception) {
            // ignore
        }
        close()
    }

    fun pause() {
        link?.paused = true
        paused = true
    }

    fun resume() {
        link?.paused = false
        paused = false
    }

    fun cancel() {
        link?.cancelled = true
        phase = "cancelled"
        close()
    }

    fun reset() {
        phase = "idle"
        error = null
        offers = emptyList()
        bytesDone = 0
        bytesTotal = 0
        speedBps = 0
        receiving = false
        peers = emptyList()
        stopHotspot()
    }

    fun close() {
        link?.sendBye()
        link?.close()
        link = null
        wifi.disconnect()
    }

    fun shutdown() {
        stopDiscovery()
        close()
        stopHotspot()
        wifi.stop()
    }

    private fun updateProgress(done: Long) {
        bytesDone = done
        val now = System.currentTimeMillis()
        val dt = now - lastTick
        if (dt >= 500) {
            speedBps = ((done - lastBytes) * 1000) / dt
            lastTick = now
            lastBytes = done
        }
    }

    private fun sizeOf(uri: Uri): Long {
        try {
            ctx.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst() && !c.isNull(0)) return c.getLong(0)
            }
        } catch (e: Exception) {
            // fall through
        }
        return 0L
    }
}
