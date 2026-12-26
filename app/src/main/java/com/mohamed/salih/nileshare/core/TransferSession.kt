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

/** One file's own progress, for the per-file rows on the transfer screen. */
data class FileProgress(val name: String, val size: Long, val done: Long) {
    val fraction: Float get() = if (size <= 0) 0f else (done.toFloat() / size).coerceIn(0f, 1f)
    val complete: Boolean get() = size > 0 && done >= size
}

/**
 * A transfer that stops moving must end in a plain sentence instead of a frozen
 * bar. Paused is not stalled, and offering waits for a human to tap accept.
 */
fun transferStalled(phase: String, paused: Boolean, since: Long, now: Long, limitMs: Long): Boolean =
    !paused && (phase == "sending" || phase == "receiving") && now - since > limitMs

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

    /** Real per-file progress, never a placeholder. */
    var fileProgress by mutableStateOf<List<FileProgress>>(emptyList())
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

    /** Why the server socket could not bind, printed instead of swallowed. */
    var listenError by mutableStateOf<String?>(null)
        private set

    /** The real listening endpoint, taken from the socket itself. */
    val listenOn: String get() = if (listening) "0.0.0.0:$port" else ""

    /** The interface that owns the advertised hotspot address. */
    val hotspotInterface: String
        get() = Hotspot.addresses().firstOrNull { it.second == hsIp }?.first ?: ""

    /** Result of the on-device socket test, shown in the details panel. */
    var selfTest by mutableStateOf<String?>(null)
        private set
    var hsNote by mutableStateOf<String?>(null)
        private set

    /** True when Android refused a step for lack of the location permission. */
    var needsPermission by mutableStateOf(false)
        private set

    /** Gateways a phone's hotspot hands out, in the order worth trying. */
    private val KNOWN_GATEWAYS = listOf("192.168.43.1", "192.168.49.1", "192.168.232.1", "192.168.137.1", "192.168.0.1", "192.168.1.1")

    /** How long the sending phone waits for the other one to tap accept. */
    private val OFFER_WAIT_MS = 10 * 60 * 1000L

    /** No bytes for this long, and not paused, means the transfer is dead. */
    private val STALL_MS = 45_000L

    /** How long one dial-back address gets before the others take over. */
    private val DIAL_MS = 4_000L

    /** True when this phone's ROM refused to open a hotspot at all. */
    var hotspotFailed by mutableStateOf(false)
        private set

    private val instanceId = java.util.UUID.randomUUID().toString()

    @Volatile
    private var prober: LanDiscovery.Prober? = null

    @Volatile
    private var shouting = false
    private var shoutThread: Thread? = null
    private val responder = LanDiscovery.Responder()
    private var listener: ServerSocket? = null
    private var listenThread: Thread? = null

    @Volatile
    private var connecting = false

    /** The Wi-Fi network this phone is on right now, as the platform reports it. */
    var joinedSsid by mutableStateOf("")
        private set
    var joinedIp by mutableStateOf("")
        private set
    var joinedGateway by mutableStateOf("")
        private set

    /** Refreshes the on-screen network line; called when the screen wakes. */
    fun refreshNetwork() {
        joinedSsid = Hotspot.currentSsid(ctx)
        joinedIp = Hotspot.wifiAddress(ctx) ?: ""
        joinedGateway = Hotspot.wifiGateway(ctx) ?: ""
    }

    /** True when this phone is the one pushing files, false when it is receiving. */
    val isSending: Boolean get() = sendUris.isNotEmpty()

    @Volatile
    private var decision: Boolean? = null

    /** Where the offer came from, so accept can dial back without the socket. */
    var offerAddrs by mutableStateOf<List<String>>(emptyList())
        private set
    var offerPort by mutableStateOf(0)
        private set

    /** Where the other phone was last reached, for redialling after a drop. */
    @Volatile
    private var lastPeerAddr = ""

    /** Plain-language stage of the send path, shown on screen. */
    var sendStage by mutableStateOf("")
        private set

    /** True while the sending phone is serving the accept-wait. */
    @Volatile
    private var waitingAccept = false

    /** Guards against two channels (dial-back and old socket) sending twice. */
    private val serving = java.util.concurrent.atomic.AtomicBoolean(false)

    @Volatile
    private var announcing = false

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
        // This route is the receiving side: a file list left over from an
        // earlier send must not make it think it is the sender (that would stop
        // the hotspot from opening at all).
        sendUris = emptyList()
        sendNames = emptyList()
        sendSizes = emptyList()
        decision = null
        serving.set(false)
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
        startShouting()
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
            if (sendUris.isNotEmpty()) startShouting()
        } else {
            // Without the permission Wi-Fi Direct is unusable, but the local
            // network shout still works and needs no permission at all.
            if (sendUris.isNotEmpty()) startShouting()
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
                var lastError = ""
                for (candidate in Hotspot.PORT..(Hotspot.PORT + 10)) {
                    try {
                        val s = ServerSocket()
                        s.reuseAddress = true
                        // 0.0.0.0: every interface, including the hotspot one
                        // that did not exist when this socket was created.
                        s.bind(InetSocketAddress("0.0.0.0", candidate))
                        server = s
                        chosen = candidate
                        break
                    } catch (e: Exception) {
                        lastError = e.message ?: e.javaClass.simpleName
                        // port busy, try the next one
                    }
                }
                val bound = server ?: throw IllegalStateException(
                    lastError.ifBlank { "مفيش بورت فاضي" }
                )
                port = chosen
                listener = bound
                listening = true
                listenError = null
                while (true) {
                    val s = try {
                        bound.accept()
                    } catch (e: Exception) {
                        break
                    }
                    // A browser opening http://ip:port is the reachability
                    // test: answer it instead of dropping the connection.
                    val stream = try {
                        s.soTimeout = 2500
                        val buffered = java.io.BufferedInputStream(s.getInputStream(), 8)
                        buffered.mark(8)
                        val head = ByteArray(4)
                        val n = buffered.read(head)
                        val text = if (n == 4) String(head, Charsets.US_ASCII) else ""
                        if (text.equals("GET ", ignoreCase = true) || text.startsWith("GET") ||
                            text.equals("HEAD", ignoreCase = true)
                        ) {
                            replyHttp(s)
                            try {
                                s.close()
                            } catch (ignored: Exception) {
                                // ignore
                            }
                            continue
                        }
                        buffered.reset()
                        s.soTimeout = 0
                        buffered
                    } catch (e: Exception) {
                        try {
                            s.close()
                        } catch (ignored: Exception) {
                            // ignore
                        }
                        continue
                    }
                    // While we wait for the other phone to accept, the first
                    // connection we get is the receiving phone dialling back.
                    if (waitingAccept && !serving.get()) {
                        Thread {
                            handlePull(s)
                        }.also {
                            it.isDaemon = true
                            it.start()
                        }
                        continue
                    }
                    if (liveLink() != null || connecting) {
                        try {
                            s.close()
                        } catch (e: Exception) {
                            // ignore
                        }
                        continue
                    }
                    connecting = true
                    attach(s, stream)
                }
            } catch (e: Exception) {
                listening = false
                listenError = e.message ?: e.javaClass.simpleName
            }
            listening = false
        }.also {
            it.isDaemon = true
            it.start()
        }
    }

    /** Answers the browser reachability test with one short page. */
    private fun replyHttp(socket: Socket) {
        val body = "<html><body dir=rtl style=\"font-family:sans-serif\"><h3>\u0632\u0648\u0647\u0627\u0631\u064a \u0634\u064a\u0631 \u0634\u063a\u0627\u0644</h3><p>\u0627\u0644\u0628\u0648\u0631\u062a \u0645\u0641\u062a\u0648\u062d \u0648\u0627\u0644\u062c\u0647\u0627\u0632 \u0648\u0627\u0635\u0644.</p></body></html>"
        val bytes = body.toByteArray(Charsets.UTF_8)
        val header = "HTTP/1.1 200 OK\r\nContent-Type: text/html; charset=utf-8\r\n" +
            "Content-Length: ${bytes.size}\r\nConnection: close\r\n\r\n"
        try {
            val out = socket.getOutputStream()
            out.write(header.toByteArray(Charsets.US_ASCII))
            out.write(bytes)
            out.flush()
        } catch (e: Exception) {
            // ignore
        }
    }

    /**
     * Makes sure something is really listening. Called again from the hotspot
     * callback, because a listener that died before the network existed is
     * exactly why the other phone found nothing.
     */
    private fun ensureListening() {
        val alive = listener?.let { !it.isClosed } == true && listenThread?.isAlive == true
        if (!alive) {
            listenThread = null
            startListener()
        }
    }

    /**
     * Shouts on the local network again and again until the other phone
     * answers. One short burst looked exactly like "no devices" whenever the
     * other phone was a few seconds slower to open its screen.
     */
    private fun startShouting() {
        shouting = true
        if (shoutThread?.isAlive == true) return
        shoutThread = Thread {
            while (shouting) {
                if (link != null) break
                val p = LanDiscovery.Prober { hosts -> onLanFound(hosts) }
                prober = p
                p.start(6_000)
                try {
                    Thread.sleep(7_000)
                } catch (e: InterruptedException) {
                    break
                }
                p.stop()
            }
        }.also {
            it.isDaemon = true
            it.start()
        }
    }

    private fun stopShouting() {
        shouting = false
        prober?.stop()
        prober = null
        shoutThread = null
    }

    private fun onLanFound(hosts: List<String>) {
        if (liveLink() != null || connecting) return
        connecting = true
        Thread {
            // The other phone may have bound a fallback port; try the range.
            val ports = listOf(port) + (Hotspot.PORT..(Hotspot.PORT + 10))
            for (host in hosts) {
                for (candidate in ports.distinct()) {
                    try {
                        val socket = Socket()
                        socket.connect(InetSocketAddress(host, candidate), 2500)
                        port = candidate
                        attach(socket)
                        return@Thread
                    } catch (e: Exception) {
                        // try the next address or port
                    }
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
        if (sendUris.isNotEmpty()) {
            // A sending phone joins the receiver's network; two hotspots can
            // never see each other, so it must not open one of its own.
            hsNote = "الجهاز اللي بيبعت بيدخل شبكة الجهاز التاني — مش بيفتح نقطة اتصال"
            return
        }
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
            error = "محتاج صلاحية الموقع (وصلاحية الأجهزة القريبة على أندرويد ١٣ وفوق) عشان يشغّل نقطة الاتصال — دوس «اسمح» وجرّب تاني"
            hsNote = null
            needsPermission = true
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
            hotspotFailed = false
            hsNote = "نقطة الاتصال شغالة — استنى الجهاز التاني يدخل"
            // The listener has to be alive on the hotspot interface too, not
            // only on the interfaces that existed when the app started.
            ensureListening()
            listenForGuest()
        }
        host.onError = { msg ->
            error = msg
            hsNote = null
            hotspotFailed = true
            // The hotspot is only one way in. The listener and the network
            // shout are already up, so the two phones can still meet on the
            // same Wi-Fi without any hotspot at all.
            if (WifiDirect.missing(ctx).isEmpty()) startShouting()
            if (msg.contains("صلاحية")) needsPermission = true
        }
        host.start()
    }

    private fun listenForGuest() {
        val running = hostThread
        if (running != null && running.isAlive) return
        hostThread = Thread {
            var waited = 0
            while (waited < 20_000) {
                // Only the hotspot interface's own address will do: the
                // sending phone dials whatever the code carries.
                Hotspot.hostAddress(ctx)?.let { if (hsIp != it) hsIp = it }
                if (hsIp.isNotBlank()) {
                    hsNote = "نقطة الاتصال شغالة — استنى الجهاز التاني يدخل"
                    return@Thread
                }
                try {
                    Thread.sleep(500)
                } catch (e: InterruptedException) {
                    return@Thread
                }
                waited += 500
            }
            hsNote = "نقطة الاتصال شغالة، بس أندرويد لسه ما أداش عنوانها — استخدم نفس شبكة الواي فاي من تحت"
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
        // Joining uses WifiNetworkSpecifier, which needs fine location on every
        // Android version. Ask here, at the moment it is needed, instead of
        // letting the platform refuse the request with a class name.
        if (WifiDirect.missing(ctx).isNotEmpty()) {
            error = "محتاج صلاحية الموقع عشان يدخل على شبكة الجهاز التاني — دوس «اسمح» وجرّب تاني"
            needsPermission = true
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
                    // The gateway of the network we just joined, never the
                    // phone's own cellular address.
                    val host = Hotspot.wifiGateway(ctx) ?: "192.168.43.1"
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
            // The address in the code can be wrong (the other phone may have
            // advertised the wrong interface), so the usual hotspot gateways
            // are tried as well before giving up.
            refreshNetwork()
            val auto = joinedGateway.ifBlank { "" }
            val targets = (listOf(host) + listOfNotNull(auto.ifBlank { null }) + KNOWN_GATEWAYS)
                .distinct()
                .filter { it.isNotBlank() }
            for ((index, target) in targets.withIndex()) {
                val ports = if (index == 0) {
                    (listOf(wanted) + (Hotspot.PORT..(Hotspot.PORT + 5))).distinct()
                } else {
                    listOf(wanted, Hotspot.PORT).distinct()
                }
                for (candidate in ports) {
                    hsNote = "بتصل بـ $target:$candidate…"
                    hsIp = target
                    try {
                        val s = Socket()
                        s.connect(InetSocketAddress(target, candidate), 2500)
                        hsIp = target
                        port = candidate
                        attach(s)
                        return@Thread
                    } catch (e: Exception) {
                        // try the next address or port
                    }
                }
            }
            hsNote = null
            error = "مش قادر أوصل على $host — اتأكد إن الجهازين على نفس الشبكة، وبعدها اكتب العنوان اللي على شاشة الاستقبال هنا"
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
    private fun attach(socket: Socket, stream: java.io.InputStream? = null) {
        Thread {
            var l: Link? = null
            try {
                socket.tcpNoDelay = true
                socket.soTimeout = 5_000
                l = if (stream != null) Link.fromStreams(socket, stream) else Link.fromSocket(socket)
                l.sendHello(myName, instanceId)
                val name = l.readHello()
                val id = l.readHelloId()
                if (id == instanceId) {
                    // Our own listener answered our own shout: not a peer.
                    l.close()
                    return@Thread
                }
                if (l.peerProtocol < Link.PROTOCOL) {
                    // A version mismatch is not a network problem, and must not
                    // look like one.
                    l.close()
                    error = "التطبيق على الجهاز التاني قديم — حدّث زاهري شير على الجهازين لنفس النسخة وجرّب تاني"
                    phase = "error"
                    return@Thread
                }
                socket.soTimeout = 0
                link = l
                socket.inetAddress?.hostAddress?.let { if (it.isNotBlank()) lastPeerAddr = it }
                peerName = name.ifBlank { "جهاز" }
                error = null
                phase = "connected"
                // Found each other: stop looking so the radios go quiet.
                stopShouting()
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
                selfTest = if (got == "PING") {
                    "السوكيت شغال على بورت $testPort — ده يثبت الشبكة جوه التليفون بس، مش الاتصال بالتليفون التاني"
                } else {
                    "رد غير متوقع: $got"
                }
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
        if (liveLink() != null || connecting) return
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
            return
        }
        if (lastPeerAddr.isNotBlank()) {
            // The connection dropped after the chat was open: dial the phone
            // we were talking to and send on the fresh connection.
            sendStage = "الاتصال اتقطع — بجرب أوصل تاني…"
            connectToAddress(lastPeerAddr, port)
            return
        }
        sendStage = "بدور على الجهاز التاني…"
        beginSend()
    }

    /**
     * Our own addresses, best first. Only the local ones: a carrier address is
     * unreachable from the other phone, and dialling it would just time out.
     */
    fun ownAddresses(): List<String> {
        val bad = listOf("rmnet", "ccmni", "pdp", "clat", "tun", "ppp", "tap", "ipsec", "dummy", "lo")
        val rows = Hotspot.addresses().filterNot { (name, _) ->
            val n = name.lowercase()
            bad.any { n.startsWith(it) }
        }
        return rows.mapNotNull { (name, ip) ->
            val n = name.lowercase()
            if (!(ip.startsWith("192.168.") || ip.startsWith("10.") || ip.startsWith("172."))) return@mapNotNull null
            val score = when {
                n.startsWith("ap") || n.startsWith("swlan") || n.startsWith("softap") -> 0
                n.startsWith("wlan") && ip.startsWith("192.168.") -> 1
                n.startsWith("wlan") -> 2
                n.startsWith("p2p") -> 3
                ip.startsWith("192.168.") -> 4
                else -> 5
            }
            score to ip
        }.sortedBy { it.first }.map { it.second }.distinct()
    }

    /**
     * Sends the file list and then waits for the other phone's answer. The wait
     * is long and it never closes the socket: the receiving phone may take a
     * while to look at the card and tap accept.
     */
    private fun startSending() {
        val l = liveLink() ?: run {
            // Nothing to write to yet: stay on the search screen instead of
            // throwing a socket error at him.
            if (error == null) error = "لسه متصلناش بجهاز"
            return
        }
        if (announcing || serving.get()) return
        announcing = true
        sendStage = "بجهز العرض (${sendNames.size} ملف)…"
        // The receiving phone will dial this port back when he taps accept.
        startListener()
        val myAddrs = ownAddresses()
        val myPort = listener?.localPort ?: port
        waitingAccept = true
        Thread {
            try {
                try {
                    synchronized(writeLock) {
                        l.sendOffer(myAddrs, myPort, sendNames.zip(sendSizes) { n, s -> Offer(n, s) })
                    }
                } catch (e: Exception) {
                    // A stale socket must not kill the offer: the receiving
                    // phone can still dial back to the address above.
                }
                phase = "offering"
                sendStage = "العرض اتبعت — مستني القبول"
                while (true) {
                    if (phase == "cancelled") {
                        waitingAccept = false
                        return@Thread
                    }
                    if (serving.get()) return@Thread
                    if (decision == false) {
                        waitingAccept = false
                        error = "الطرف التاني رفض الملفات"
                        phase = "error"
                        return@Thread
                    }
                    if (decision == true) {
                        if (serving.compareAndSet(false, true)) {
                            waitingAccept = false
                            startSendingOn(l)
                        }
                        return@Thread
                    }
                    try {
                        Thread.sleep(150)
                    } catch (e: InterruptedException) {
                        return@Thread
                    }
                }
            } finally {
                announcing = false
            }
        }.also {
            it.isDaemon = true
            it.start()
        }
    }

    /** Where received files are written, and where a partial file waits. */
    private fun receiveDir(): java.io.File = java.io.File(ctx.filesDir, "files/in")

    /**
     * What the other phone already has for this offer: a .part file with a real
     * length means a previous attempt stopped there, so the sender can carry on
     * from that byte instead of starting the file again.
     */
    private fun resumeMap(): Map<String, Long> {
        val dir = receiveDir()
        val map = mutableMapOf<String, Long>()
        offers.forEach { offer ->
            val part = java.io.File(dir, safeFileName(offer.name) + ".part")
            if (part.exists()) {
                val have = part.length()
                if (have in 1 until offer.size) map[offer.name] = have
            }
        }
        return map
    }

    /** Streams the files over whichever connection won: dial-back or old socket. */
    private fun startSendingOn(l: Link, resume: Map<String, Long> = emptyMap()) {
        Thread {
            try {
                phase = "sending"
                sendStage = "ببعت ${sendNames.size} ملف…"
                keepAlive("بيبعت ${sendNames.size} ملف…")
                lastTick = System.currentTimeMillis()
                lastBytes = 0
                fileProgress = sendNames.zip(sendSizes) { n, sz -> FileProgress(n, sz, 0L) }
                val skipped = mutableListOf<String>()
                l.sendFiles(
                    ctx, sendUris, sendNames, sendSizes,
                    onProgress = { done -> updateProgress(done) },
                    onFileProgress = { index, inFile ->
                        fileProgress = fileProgress.toMutableList().also { list ->
                            if (index in list.indices) list[index] = list[index].copy(done = inFile)
                        }
                    },
                    onFileSkipped = { name -> skipped += name },
                    resume = resume
                )
                stopKeepAlive()
                if (skipped.isEmpty()) {
                    phase = "done"
                    sendStage = "اتبعت"
                } else {
                    // The rest went; these never started, and he has to know which.
                    phase = "error"
                    error = "اتبعت الباقي، بس مش قادر أقرا: ${skipped.joinToString("، ")} — اختارهم تاني وجرب"
                }
            } catch (e: ShortFileException) {
                stopKeepAlive()
                if (link === l) link = null
                sendStage = "الارسال وقف"
                if (phase != "cancelled") {
                    error = "الملف «${e.fileName}» مش كامل على الجهاز، فالإرسال وقف — جرّب تبع الملفات تاني"
                    phase = "error"
                }
            } catch (e: Exception) {
                stopKeepAlive()
                if (link === l) link = null
                sendStage = "الارسال وقف"
                if (phase != "cancelled") {
                    error = "الإرسال وقف قبل ما يخلص — خلّي الشاشتين مفتوحين وجرّب تاني"
                    phase = "error"
                }
            }
        }.also {
            it.isDaemon = true
            it.start()
        }
    }

    /**
     * The receiving phone accepted and dialled us back. This is the connection
     * that carries the files, so a dead offer socket cannot stop the transfer.
     */
    private fun handlePull(socket: Socket) {
        var l: Link? = null
        try {
            socket.tcpNoDelay = true
            socket.soTimeout = 15_000
            val conn = Link.fromSocket(socket)
            l = conn
            conn.sendHello(myName, instanceId)
            val name = conn.readHello()
            val id = conn.readHelloId()
            if (id == instanceId) {
                conn.close()
                return
            }
            socket.soTimeout = 0
            if (conn.peerProtocol < Link.PROTOCOL) {
                conn.close()
                error = "التطبيق على الجهاز التاني قديم — حدّث زاهري شير على الجهازين لنفس النسخة وجرّب تاني"
                phase = "error"
                return
            }
            val command = conn.readCommand()
            if (command != "PULL" && command != "ACCEPT") {
                conn.close()
                return
            }
            // What the other phone already has, so a retry continues.
            val resume = if (command == "PULL") conn.readPullResume() else emptyMap()
            if (!serving.compareAndSet(false, true)) {
                conn.close()
                return
            }
            waitingAccept = false
            decision = true
            if (name.isNotBlank()) peerName = name
            val old = link
            link = conn
            try {
                old?.close()
            } catch (e: Exception) {
                // ignore
            }
            startSendingOn(conn, resume)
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
            // Keep waiting: he can still accept over the original socket.
        }
    }

    private fun startReading() {
        val l = link ?: return
        startReadingOn(l)
    }

    private fun startReadingOn(l: Link) {
        keepAlive("بيستقبل ملفات…")
        Thread {
            try {
                l.receiveLoop(
                    receiveDir(),
                    onOffer = { addrs, theirPort, list ->
                        // Where the offer came from is what accept dials back to.
                        offerAddrs = (addrs.filter { it.isNotBlank() } +
                            listOfNotNull(l.remoteAddress)).distinct()
                        offerPort = if (theirPort > 0) theirPort else port
                        offers = list
                        bytesTotal = list.sumOf { it.size }
                        phase = "offered"
                    },
                    onDecision = { ok -> decision = ok },
                    onFileStart = { name, size ->
                        receiving = true
                        sendStage = "بيستقبل $name"
                        bytesTotal = size
                        bytesDone = 0
                        phase = "receiving"
                        fileProgress = fileProgress.filterNot { it.name == name } + FileProgress(name, size, 0L)
                    },
                    onFileProgress = { name, done ->
                        fileProgress = fileProgress.toMutableList().also { list ->
                            val i = list.indexOfFirst { it.name == name }
                            if (i >= 0) list[i] = list[i].copy(done = done)
                        }
                    },
                    onProgress = { done -> updateProgress(done) },
                    onBye = {
                        // The other phone stopped on purpose. Never show this as
                        // a finished transfer.
                        if (phase == "receiving" || phase == "pulling" || phase == "offered") {
                            error = "الطرف التاني قفل النقل — جرّب تاني وخلّي الشاشتين مفتوحين"
                            phase = "error"
                        }
                    },
                    onFileFailed = { name ->
                        receiving = false
                        error = "الملف «$name» وصل ناقص فاتشال — جرّب تبع تاني"
                        phase = "error"
                    },
                    onChat = { text -> addIncoming(text) },
                    onAck = { }
                )
                stopKeepAlive()
                if (link === l && (phase == "receiving" || phase == "pulling")) {
                    phase = "done"
                    lastReceived = "اتسلمت"
                }
            } catch (e: Exception) {
                stopKeepAlive()
                // A connection replaced by a dial-back must not clobber the new one.
                if (link === l) {
                    link = null
                    if (phase != "cancelled") {
                        error = "الاستقبال وقف قبل ما يخلص — خلّي الشاشتين مفتوحين وجرّب تاني"
                        phase = "error"
                    }
                }
            }
            if (link === l && phase != "done" && phase != "offered" && phase != "receiving") link = null
        }.start()
    }

    /**
     * «قبول». The receiving phone dials the sender back at the address carried
     * by the offer and pulls the files on that fresh connection, so a dropped
     * or timed-out offer socket can never kill the transfer. If the dial-back
     * fails it says so, and it still falls back to the socket the offer came on.
     */
    fun accept() {
        if (phase == "pulling" || phase == "receiving") return
        error = null
        val addrs = offerAddrs.filter { it.isNotBlank() }
        val targetPort = if (offerPort > 0) offerPort else port
        if (addrs.isNotEmpty()) {
            phase = "pulling"
            hsNote = "بفتح الاتصال بالجهاز التاني…"
            Thread {
                dialBack(addrs, targetPort)
            }.also {
                it.isDaemon = true
                it.start()
            }
            return
        }
        val l = liveLink()
        if (l == null) {
            // Never a dead button: say why nothing happened.
            error = "مفيش اتصال دلوقتي — خلّي الجهاز التاني يبعت تاني وسيب الشاشتين مفتوحين"
            return
        }
        try {
            synchronized(writeLock) { l.sendDecision(true) }
            phase = "receiving"
        } catch (e: Exception) {
            error = "مش قادر أرد على الجهاز التاني: ${e.message ?: "خطأ"} — جرّب تاني"
            if (link === l) link = null
        }
    }

    /**
     * Dials every address the offer carried at the same time, because one of
     * them is usually the carrier's address that the other phone can never
     * reach. The first phone that answers wins; the rest are closed. Trying
     * them one after another cost up to four seconds each, with the screen
     * saying nothing.
     */
    private fun dialBack(addrs: List<String>, targetPort: Int) {
        val list = dialOrder(addrs)
        if (list.isEmpty()) {
            fallBackToOfferSocket(emptyList(), targetPort, "مفيش عنوان")
            return
        }
        val won = java.util.concurrent.atomic.AtomicBoolean(false)
        val done = java.util.concurrent.atomic.AtomicInteger(0)
        val failures = java.util.Collections.synchronizedList(mutableListOf<String>())
        hsNote = if (list.size == 1) "بفتح الاتصال بالجهاز التاني…" else "بجرب ${list.size} عنوان للجهاز التاني…"
        list.forEach { addr ->
            Thread {
                try {
                    val s = Socket()
                    s.connect(InetSocketAddress(addr, targetPort), DIAL_MS.toInt())
                    s.tcpNoDelay = true
                    s.soTimeout = 15_000
                    val conn = Link.fromSocket(s)
                    conn.sendHello(myName, instanceId)
                    val name = conn.readHello()
                    val id = conn.readHelloId()
                    if (id == instanceId) {
                        conn.close()
                        failures.add("نفس الجهاز")
                    } else if (conn.peerProtocol < Link.PROTOCOL) {
                        conn.close()
                        error = "التطبيق على الجهاز التاني قديم — حدّث زاهري شير على الجهازين لنفس النسخة وجرّب تاني"
                        phase = "error"
                        won.set(true)
                    } else if (won.compareAndSet(false, true)) {
                        s.soTimeout = 0
                        conn.sendPull()
                        val old = link
                        link = conn
                        if (name.isNotBlank()) peerName = name
                        try {
                            old?.close()
                        } catch (e: Exception) {
                            // ignore
                        }
                        hsNote = "اتصلت بالجهاز التاني — بستنى الملفات…"
                        startReadingOn(conn)
                    } else {
                        // Another address already won.
                        conn.close()
                    }
                } catch (e: Exception) {
                    failures.add(e.javaClass.simpleName)
                } finally {
                    done.incrementAndGet()
                }
            }.also { it.isDaemon = true; it.start() }
        }
        Thread {
            val deadline = System.currentTimeMillis() + DIAL_MS + 2_000
            while (System.currentTimeMillis() < deadline && !won.get() && done.get() < list.size) {
                try {
                    Thread.sleep(50)
                } catch (e: InterruptedException) {
                    return@Thread
                }
            }
            if (!won.get()) fallBackToOfferSocket(list, targetPort, failures.firstOrNull() ?: "مفيش رد")
        }.also { it.isDaemon = true; it.start() }
    }

    /** The addresses worth dialling, best first, without repeats. */
    fun dialOrder(addrs: List<String>): List<String> {
        val clean = addrs.filter { it.isNotBlank() }.distinct()
        // The hotspot's own range first: that is where the other phone lives.
        val local = clean.filter { it.startsWith("192.168.") }
        val rest = clean.filterNot { it.startsWith("192.168.") }
        return (local + rest).take(6)
    }

    /**
     * Nothing answered. The connection the offer came on can still carry the
     * files, so the transfer falls back to it instead of failing outright.
     */
    private fun fallBackToOfferSocket(addrs: List<String>, targetPort: Int, last: String) {
        val l = liveLink()
        if (l != null) {
            try {
                synchronized(writeLock) { l.sendDecision(true) }
                hsNote = "بستنى الملفات…"
                phase = "receiving"
                return
            } catch (e: Exception) {
                // fall through to the message below
            }
        }
        error = if (addrs.isEmpty()) {
            "مش قادر أوصل للجهاز التاني — خلّي الجهازين على نفس الشبكة وجرّب تاني"
        } else {
            "مش قادر أوصل للجهاز التاني على ${addrs.joinToString(" / ")}:$targetPort — خلّي الجهازين على نفس الشبكة وجرّب تاني"
        }
        hsNote = null
        phase = "offered"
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
        stopKeepAlive()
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
        waitingAccept = false
        serving.set(false)
        announcing = false
        offerAddrs = emptyList()
        offerPort = 0
        hotspotFailed = false
        stopShouting()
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
        fileProgress = emptyList()
        bytesDone = 0
        bytesTotal = 0
        speedBps = 0
        receiving = false
        peers = emptyList()
        stopHotspot()
    }

    fun close() {
        stopKeepAlive()
        link?.sendBye()
        link?.close()
        link = null
        wifi.disconnect()
    }

    fun shutdown() {
        stopShouting()
        responder.stop()
        stopDiscovery()
        close()
        stopHotspot()
        wifi.stop()
    }

    @Volatile private var lastProgressAt = 0L
    private var watchdog: Thread? = null

    /** Keeps the process alive and watches for a transfer that stopped moving. */
    private fun keepAlive(text: String) {
        TransferService.start(ctx, text)
        lastProgressAt = System.currentTimeMillis()
        if (watchdog?.isAlive == true) return
        watchdog = Thread {
            while (true) {
                try {
                    Thread.sleep(2000)
                } catch (e: InterruptedException) {
                    return@Thread
                }
                val ph = phase
                if (ph != "sending" && ph != "receiving") return@Thread
                if (paused) {
                    lastProgressAt = System.currentTimeMillis()
                    continue
                }
                if (transferStalled(ph, paused, lastProgressAt, System.currentTimeMillis(), STALL_MS)) {
                    error = "النقل وقف من غير ما يخلص — خلّي الشاشتين مفتوحين وجرّب تاني"
                    phase = "error"
                    try {
                        link?.close()
                    } catch (e: Exception) {
                        // ignore
                    }
                    link = null
                    TransferService.stop(ctx)
                    return@Thread
                }
            }
        }.also {
            it.isDaemon = true
            it.start()
        }
    }

    private fun stopKeepAlive() {
        watchdog = null
        TransferService.stop(ctx)
    }

    private fun updateProgress(done: Long) {
        lastProgressAt = System.currentTimeMillis()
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
