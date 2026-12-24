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
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket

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
    private var hotspotSuggestion: HotspotSuggestion? = null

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
    var myName by mutableStateOf(readableName())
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

    /** Local addresses with prefix, shown in the details panel only. */
    val localNetworks: String get() = LanDiscovery.localNetworks().joinToString(" · ").ifBlank { "—" }

    /** Last framework-level Wi-Fi Direct complaint. Kept for diagnosis only. */
    var lastDiagnostic by mutableStateOf<String?>(null)
        private set

    @Volatile
    private var discoverFailures = 0
    var hsRole by mutableStateOf("")
        private set
    var hsSsid by mutableStateOf("")
        private set
    var hsPass by mutableStateOf("")
        private set
    var hsIp by mutableStateOf("")
        private set
    var port by mutableStateOf(Hotspot.PORT)
        private set

    /** True once the server socket is actually bound and accepting. */
    var listening by mutableStateOf(false)
        private set

    /** Result of the on-device socket test, shown in the details panel. */
    var selfTest by mutableStateOf<String?>(null)
        private set
    var hsNote by mutableStateOf<String?>(null)
        private set

    /** True when Android refused a step for lack of the location permission. */
    var needsPermission by mutableStateOf(false)
        private set

    private val instanceId = java.util.UUID.randomUUID().toString()

    private val prober = LanDiscovery.Prober { hosts -> onLanFound(hosts) }
    private val responder = LanDiscovery.Responder()
    private var listener: ServerSocket? = null
    private var listenThread: Thread? = null

    @Volatile
    private var connecting = false

    /** True when this phone is the one pushing files, false when it is receiving. */
    val isSending: Boolean get() = sendUris.isNotEmpty()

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
        wifi.onPeers = { list ->
            peers = list
            if (list.isNotEmpty()) discoverFailures = 0
        }
        wifi.onThisDevice = { name -> myName = name }
        wifi.onError = { msg ->
            // A failed peer scan is irrelevant once the phones are already
            // talking over another path; it must not sit above a live transfer.
            if (link == null && error == null) error = msg
        }
        wifi.onState = { enabled -> p2pEnabled = enabled }
        wifi.onDiagnostic = { msg ->
            lastDiagnostic = msg
            if (peers.isEmpty()) discoverFailures++
        }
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
     * Receive side: open the hotspot straight away so the code is on screen
     * before he touches anything, and keep listening on every interface in case
     * the other phone reaches us another way.
     */
    fun beginReceive() {
        if (link != null) return
        if (phase != "idle" || hsRole.isNotEmpty()) reset()
        error = null
        startListener()
        responder.start()
        // Receive means host: the code goes up straight away, and the listener
        // stays open in case the other phone reaches us another way.
        showCode()
        if (WifiDirect.missing(ctx).isEmpty() && WifiDirect.wifiOn(ctx)) {
            wifi.start()
            wifi.discover()
        }
    }

    /**
     * Send side: search by itself first — Wi-Fi Direct, then a shout on the
     * local network — and connect to whichever answers.
     */
    fun beginSend() {
        if (liveLink() != null) {
            if (sendUris.isNotEmpty()) startSending()
            return
        }
        // A send screen must never inherit the receive side's hotspot state.
        if (phase != "idle" || hsRole.isNotEmpty()) reset()
        error = null
        phase = "discovering"
        startListener()
        if (WifiDirect.missing(ctx).isEmpty()) {
            startDiscovery()
        }
        prober.start(20_000)
    }

    /**
     * The one automatic path. Both phones listen, both scan, and the sending
     * phone also shouts on the local network. Whichever answers first wins; the
     * hotspot and the QR code are only offered when all of that fails.
     */
    fun beginAutomatic() {
        if (link != null) {
            if (sendUris.isNotEmpty()) startSending()
            return
        }
        error = null
        phase = "discovering"
        startListener()
        responder.start()
        if (WifiDirect.missing(ctx).isEmpty()) {
            startDiscovery()
            if (sendUris.isNotEmpty()) prober.start(15_000)
        } else {
            // Without the permission Wi-Fi Direct is unusable, but the local
            // network shout still works and needs no permission at all.
            if (sendUris.isNotEmpty()) prober.start(15_000)
        }
    }

    /**
     * Listens for the other phone on the shared port. A listener on every
     * interface covers Wi-Fi Direct, a hotspot and a normal router network with
     * one code path, so the sending side never has to know which one won.
     */
    private fun startListener() {
        if (listenThread?.isAlive == true) return
        try {
            listener?.close()
        } catch (e: Exception) {
            // ignore
        }
        listener = null
        listenThread = Thread {
            try {
                var server: ServerSocket? = null
                var chosen = Hotspot.PORT
                for (candidate in Hotspot.PORT..(Hotspot.PORT + 10)) {
                    try {
                        val s = ServerSocket()
                        s.reuseAddress = true
                        s.bind(InetSocketAddress(candidate))
                        server = s
                        chosen = candidate
                        break
                    } catch (e: Exception) {
                        // port busy, try the next one
                    }
                }
                val bound = server ?: throw IllegalStateException("مفيش بورت فاضي")
                port = chosen
                listener = bound
                listening = true
                while (true) {
                    val s = try {
                        bound.accept()
                    } catch (e: Exception) {
                        break
                    }
                    if (link != null || connecting) {
                        try {
                            s.close()
                        } catch (e: Exception) {
                            // ignore
                        }
                        continue
                    }
                    connecting = true
                    attach(s)
                }
            } catch (e: Exception) {
                listening = false
            }
            listening = false
        }.also {
            it.isDaemon = true
            it.start()
        }
    }

    private fun onLanFound(hosts: List<String>) {
        if (link != null || connecting) return
        connecting = true
        Thread {
            for (host in hosts) {
                try {
                    val socket = Socket()
                    socket.connect(InetSocketAddress(host, Hotspot.PORT), 4000)
                    attach(socket)
                    return@Thread
                } catch (e: Exception) {
                    // try the next address
                }
            }
            connecting = false
        }.start()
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
                    if (discoverFailures >= 4) {
                        // This ROM refuses peer discovery; the local-network
                        // shout and the code are the routes that still work.
                        stopDiscovery()
                        break
                    }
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

    /**
     * Opens the hotspot and shows the code no matter what the search flags say.
     * This is the guaranteed exit from the searching state.
     */
    fun showCode() {
        if (link != null) return
        if (hsRole == "host" && hsSsid.isNotBlank()) {
            phase = "hotspot"
            return
        }
        startHotspotHost()
    }

    fun startHotspotHost() {
        error = null
        hsRole = "host"
        // Move the screen to the code pane first, so a refusal below cannot
        // leave it looking like it is still searching.
        phase = "hotspot"
        if (!Hotspot.supported()) {
            error = "نقطة الاتصال محتاجة أندرويد ٨ أو أحدث"
            hsNote = null
            return
        }
        if (WifiDirect.missing(ctx).isNotEmpty()) {
            error = "محتاج صلاحية «الأجهزة القريبة» (وعلى أندرويد ١٢ وتحت صلاحية الموقع) الأول"
            hsNote = null
            return
        }
        // Wi-Fi Direct scanning and an access point cannot run together on
        // Android 11; stop the scan so it cannot report a misleading error
        // underneath the code.
        discovering = false
        discoverThread = null
        try {
            wifi.stopDiscover()
        } catch (e: Exception) {
            // ignore
        }
        error = null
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
            if (msg.contains("صلاحية")) needsPermission = true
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
            // The shared listener accepts the other phone; here we only make
            // sure the address shown in the code is the hotspot's own.
            var waited = 0
            while (hsIp.isBlank() && waited < 30_000) {
                Hotspot.hostAddress()?.let { hsIp = it }
                if (hsIp.isNotBlank()) break
                try {
                    Thread.sleep(500)
                } catch (e: InterruptedException) {
                    return@Thread
                }
                waited += 500
            }
        }.also {
            it.isDaemon = true
            it.start()
        }
    }

    // ---- hotspot: the other phone joins ----

    fun joinHotspot(ssid: String, pass: String, portOverride: Int? = null) {
        if (portOverride != null) port = portOverride
        error = null
        if (ssid.isBlank()) {
            error = "اسم الشبكة فاضي"
            return
        }
        transport = Transport.HOTSPOT
        hsRole = "guest"
        phase = "hotspot"

        // First choice: ask Android to auto-connect by suggestion. No dialog,
        // and a different code path from the request that MIUI refused.
        if (Build.VERSION.SDK_INT >= 29) {
            hsNote = "بجرّب أدخل الشبكة من غير إعدادات…"
            val sug = hotspotSuggestion ?: HotspotSuggestion(ctx).also { hotspotSuggestion = it }
            sug.join(
                ssid,
                pass,
                onState = { state -> hsNote = state },
                onConnected = {
                    val host = Hotspot.activeWifiGateway(ctx) ?: "192.168.43.1"
                    hsNote = "اتصلت بالشبكة — بفتح الاتصال…"
                    connectToAddress(host, portOverride)
                },
                onError = { suggestionError ->
                    // Second choice: the system connect dialog, only now.
                    hsNote = "بجرّب طريقة تانية — ممكن أندرويد يسألك مرة واحدة"
                    val guest = hotspotGuest ?: HotspotGuest(ctx).also { hotspotGuest = it }
                    guest.join(
                        ssid,
                        pass,
                        onJoined = { network, hostIp ->
                            hsIp = hostIp
                            hsNote = "اتصلت بالشبكة — بفتح الاتصال…"
                            Thread {
                                try {
                                    val socket = Socket()
                                    try {
                                        network.bindSocket(socket)
                                    } catch (e: Exception) {
                                        // best effort
                                    }
                                    socket.connect(InetSocketAddress(hostIp, port), 15_000)
                                    attach(socket)
                                } catch (e: Exception) {
                                    error = "مش قادر أوصل للجهاز التاني: ${e.message ?: "خطأ"}"
                                    hsNote = null
                                }
                            }.start()
                        },
                        onError = { msg ->
                            error = "$suggestionError — $msg"
                            hsNote = null
                        }
                    )
                }
            )
            return
        }

        hsNote = "بتصل بالشبكة…"
        val guest = hotspotGuest ?: HotspotGuest(ctx).also { hotspotGuest = it }
        guest.join(
            ssid,
            pass,
            onJoined = { network, hostIp ->
                hsIp = hostIp
                hsNote = "اتصلت بالشبكة — بفتح الاتصال…"
                Thread {
                    try {
                        val socket = Socket()
                        try {
                            network.bindSocket(socket)
                        } catch (e: Exception) {
                            // best effort
                        }
                        socket.connect(InetSocketAddress(hostIp, port), 15_000)
                        attach(socket)
                    } catch (e: Exception) {
                        error = "مش قادر أوصل للجهاز التاني: ${e.message ?: "خطأ"}"
                        hsNote = null
                    }
                }.start()
            },
            onError = { msg ->
                error = msg
                hsNote = null
                if (msg.contains("صلاحية")) needsPermission = true
            }
        )
    }

    /**
     * Dial the host directly. This is the route that needs no discovery at all:
     * he joins the hotspot from the phone's own Wi-Fi settings, then types the
     * address shown on the other screen.
     */
    /**
     * The whole connect path in one call: a plain TCP socket to an address.
     * No requestNetwork, no WifiNetworkSpecifier, no runtime permission and no
     * system dialog. If the phone is not on the other phone's network yet, the
     * message says to join it from the Wi-Fi panel first.
     */
    fun connectToAddress(ip: String, portOverride: Int? = null) {
        val host = ip.trim().ifBlank { "192.168.43.1" }
        error = null
        transport = Transport.HOTSPOT
        hsRole = "guest"
        phase = "hotspot"
        hsIp = host
        val wanted = portOverride ?: port
        hsNote = "بتصل بـ $host:$wanted…"
        Thread {
            var socket: Socket? = null
            var lastError = ""
            for (candidate in listOf(wanted) + (Hotspot.PORT..(Hotspot.PORT + 5)).filter { it != wanted }) {
                try {
                    val s = Socket()
                    s.connect(InetSocketAddress(host, candidate), 6_000)
                    socket = s
                    port = candidate
                    break
                } catch (e: Exception) {
                    lastError = e.message ?: e.javaClass.simpleName
                }
            }
            val s = socket
            if (s == null) {
                error = "مش قادر أوصل على $host — ادخل شبكة الجهاز التاني من إعدادات الواي فاي الأول، وبعدها جرّب تاني ($lastError)"
                hsNote = null
            } else {
                attach(s)
            }
        }.start()
    }

    fun stopHotspot() {
        hotspotSuggestion?.forget()
        hotspotSuggestion = null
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
        needsPermission = false
        if (phase == "hotspot") phase = "idle"
    }

    /** Clears a hotspot error without tearing the whole session down. */
    fun clearError() {
        error = null
    }

    /** The link, but only if the socket is still usable. A dead one is dropped. */
    private fun liveLink(): Link? {
        val l = link ?: return null
        if (l.alive) return l
        link = null
        return null
    }

    /**
     * Turns a fresh socket into a connection only when the other side proves it
     * is a different phone. A socket that stays silent, or that turns out to be
     * this same phone talking to itself, is closed and we go back to searching.
     */
    private fun attach(socket: Socket) {
        Thread {
            var l: Link? = null
            try {
                socket.tcpNoDelay = true
                socket.soTimeout = 5_000
                l = Link.fromSocket(socket)
                l.sendHello(myName, instanceId)
                val name = l.readHello()
                val id = l.readHelloId()
                if (id == instanceId) {
                    // Our own listener answered our own shout: not a peer.
                    l.close()
                    return@Thread
                }
                socket.soTimeout = 0
                link = l
                peerName = name.ifBlank { "جهاز" }
                error = null
                phase = "connected"
                // Found each other: stop looking so the radios go quiet.
                prober.stop()
                discovering = false
                discoverThread = null
                try {
                    wifi.stopDiscover()
                } catch (e: Exception) {
                    // ignore
                }
                startReading()
                if (sendUris.isNotEmpty()) startSending()
            } catch (e: Exception) {
                try {
                    l?.close()
                } catch (ignored: Exception) {
                    // ignore
                }
                try {
                    socket.close()
                } catch (ignored: Exception) {
                    // ignore
                }
                if (link == null && phase != "cancelled") {
                    // Stay on the search screen; this was not a connection.
                    phase = "discovering"
                }
            } finally {
                connecting = false
            }
        }.start()
    }

    /**
     * Proves the socket layer works on this phone: binds a server on a free
     * port, connects to it over loopback and exchanges one message. If this
     * fails, the transfer cannot work and the message says why.
     */
    fun runSelfTest() {
        selfTest = "بختبر…"
        Thread {
            var server: ServerSocket? = null
            var client: Socket? = null
            var accepted: Socket? = null
            try {
                server = ServerSocket(0)
                server.reuseAddress = true
                val testPort = server.localPort
                client = Socket()
                client.connect(InetSocketAddress("127.0.0.1", testPort), 4000)
                accepted = server.accept()
                accepted.soTimeout = 4000
                val out = java.io.DataOutputStream(client.getOutputStream())
                val inp = java.io.DataInputStream(accepted.getInputStream())
                out.writeUTF("PING")
                out.flush()
                val got = inp.readUTF()
                selfTest = if (got == "PING") "السوكيت شغال على بورت $testPort" else "رد غير متوقع: $got"
            } catch (e: Exception) {
                selfTest = "فشل: ${e.message ?: e.javaClass.simpleName}"
            } finally {
                try { accepted?.close() } catch (e: Exception) { }
                try { client?.close() } catch (e: Exception) { }
                try { server?.close() } catch (e: Exception) { }
            }
        }.also {
            it.isDaemon = true
            it.start()
        }
    }

    /** The code carried no address: say so instead of failing silently. */
    fun showScanWithoutAddress() {
        error = "الكود مفيهوش عنوان — امسحه تاني من شاشة الاستقبال، أو اكتب العنوان اللي عليها هنا"
        hsRole = ""
        phase = "discovering"
    }

    /** Retry from the error screen: clean state, then search again. */
    fun retry() {
        val sending = sendUris.isNotEmpty()
        reset()
        if (sending) beginSend() else beginReceive()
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
        if (link != null || connecting) return
        if (info.isGroupOwner) {
            // The shared listener accepts the other phone and runs the handshake.
            phase = "linking"
            return
        }
        val host = info.groupOwnerAddress?.hostAddress ?: return
        phase = "linking"
        connecting = true
        Thread {
            try {
                val socket = Socket()
                socket.connect(InetSocketAddress(host, WifiDirect.PORT), 10_000)
                attach(socket)
            } catch (e: Exception) {
                connecting = false
                if (link == null) phase = "discovering"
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
        // A socket left over from an earlier attempt can be closed while the
        // field still points at it; never write into that.
        if (liveLink() != null) {
            startSending()
        } else {
            beginSend()
        }
    }

    private fun startSending() {
        val l = liveLink() ?: run {
            // Nothing to write to yet: stay on the search screen instead of
            // throwing a socket error at him.
            if (error == null) error = "لسه متصلناش بجهاز"
            return
        }
        Thread {
            try {
                synchronized(writeLock) { l.sendOffer(sendNames.zip(sendSizes) { n, s -> Offer(n, s) }) }
                phase = "offering"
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
                link = null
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
                link = null
                if (phase != "cancelled") {
                    error = "الاستقبال وقف: ${e.message ?: "خطأ"}"
                    phase = "error"
                }
            }
            if (phase != "done" && phase != "offered" && phase != "receiving") link = null
        }.start()
    }

    fun accept() {
        val l = link
        if (l == null) {
            // Never a dead button: say why nothing happened.
            error = "مفيش اتصال دلوقتي — خلّي الجهاز التاني يبعت تاني وسيب الشاشتين مفتوحين"
            return
        }
        try {
            synchronized(writeLock) { l.sendDecision(true) }
            error = null
            phase = "receiving"
        } catch (e: Exception) {
            error = "مش قادر أرد على الجهاز التاني: ${e.message ?: "خطأ"} — جرّب تاني"
            link = null
        }
    }

    fun reject() {
        val l = link ?: run {
            error = "مفيش اتصال دلوقتي"
            return
        }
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
        try {
            link?.close()
        } catch (e: Exception) {
            // ignore
        }
        link = null
        decision = null
        prober.stop()
        responder.stop()
        try {
            listener?.close()
        } catch (e: Exception) {
            // ignore
        }
        listener = null
        listenThread = null
        connecting = false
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
        prober.stop()
        responder.stop()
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

    private fun readableName(): String = try {
        val model = Build.MODEL ?: ""
        if (model.isBlank()) "جهاز" else model.trim()
    } catch (e: Exception) {
        "جهاز"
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
