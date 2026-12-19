package com.mohamed.salih.nileshare.core

import android.content.Context
import android.net.Uri
import android.net.wifi.p2p.WifiP2pInfo
import android.provider.OpenableColumns
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Holds one nearby-transfer session: discovery, the Wi-Fi Direct group, the
 * socket link and its progress. State is Compose-observable so screens just read it.
 */
data class ChatMsg(val text: String, val mine: Boolean, val time: Long, val delivered: Boolean)

class TransferSession(private val ctx: Context) {

    private val wifi = WifiDirect(ctx)
    private var link: Link? = null
    private val writeLock = Any()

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
        wifi.onError = { msg -> error = msg }
        wifi.onConnection = { info -> onConnection(info) }
        wifi.start()
    }

    fun startDiscovery() {
        error = null
        phase = "discovering"
        wifi.start()
        wifi.discover()
    }

    fun stopDiscovery() {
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
                link = l
                l.sendHello(myName)
                peerName = l.readHello()
                phase = "connected"
                startReading()
                if (sendUris.isNotEmpty()) startSending()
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
        } else {
            phase = "discovering"
            wifi.discover()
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
    }

    fun close() {
        link?.sendBye()
        link?.close()
        link = null
        wifi.disconnect()
    }

    fun shutdown() {
        close()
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
