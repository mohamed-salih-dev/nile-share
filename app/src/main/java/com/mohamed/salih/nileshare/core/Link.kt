package com.mohamed.salih.nileshare.core

import android.content.Context
import android.net.Network
import android.net.Uri
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileOutputStream
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket

data class Offer(val name: String, val size: Long)

/** One file name, safe on every filesystem the app writes to. */
fun safeFileName(name: String): String =
    name.replace(Regex("[\\\\/:*?\"<>|]"), "_").take(80).ifEmpty { "file" }

/** A file whose bytes ran out before its declared size. */
class ShortFileException(val fileName: String, val written: Long, val declared: Long) :
    java.io.IOException("short file: $fileName ($written of $declared)")

/**
 * One TCP connection between two devices, carrying files and chat with the same
 * framing. Every message is a UTF type tag followed by its payload:
 *   HELLO <name> | OFFER <count> {<name><size>}* | ACCEPT | REJECT
 *   FILE <name><size><raw bytes> | CHAT <text> | DONE | BYE
 */
class Link private constructor(
    private val socket: Socket?,
    inputStream: java.io.InputStream? = null,
    outputStream: java.io.OutputStream? = null
) {

    private val input = DataInputStream(
        if (inputStream != null) BufferedInputStream(inputStream) else BufferedInputStream(socket!!.getInputStream())
    )
    private val output = DataOutputStream(
        BufferedOutputStream(outputStream ?: socket!!.getOutputStream())
    )

    @Volatile var paused = false
    @Volatile var cancelled = false

    /**
     * True once this connection can no longer carry anything: the peer said
     * BYE, the stream ended, or we closed it. A finished connection must never
     * look alive, or the listener keeps refusing the next phone.
     */
    @Volatile var ended = false
        private set

    /**
     * The other phone's address on this socket. The receive side dials this
     * back when he accepts, so the transfer never depends on this socket
     * staying open.
     */
    val remoteAddress: String?
        get() = try {
            socket?.inetAddress?.hostAddress
        } catch (e: Exception) {
            null
        }

    /** False once the peer or this end has closed the socket. */
    val alive: Boolean
        get() = if (ended) {
            false
        } else try {
            val s = socket ?: return true
            s.isConnected && !s.isClosed && !s.isInputShutdown && !s.isOutputShutdown
        } catch (e: Exception) {
            false
        }

    companion object {
        /** Well under the 64 KB one UTF frame can carry. */
        const val CHAT_LIMIT = 30_000

        /** Bumped when the wire changes; an older peer is told to update. */
        const val PROTOCOL = 2

        fun host(port: Int, timeoutMs: Int = 120_000): Link {
            ServerSocket().use { server ->
                server.reuseAddress = true
                server.bind(InetSocketAddress(port))
                server.soTimeout = timeoutMs
                val s = server.accept()
                s.tcpNoDelay = true
                return Link(s)
            }
        }

        fun join(host: String, port: Int, timeoutMs: Int = 20_000): Link {
            val s = Socket()
            s.connect(InetSocketAddress(host, port), timeoutMs)
            s.tcpNoDelay = true
            return Link(s)
        }

        /**
         * Dial over one specific network. On a hotspot the phone's default
         * route is still mobile data, so the socket has to be bound to the
         * hotspot network or the connection goes out the wrong door.
         */
        /** Wrap a socket that was already accepted by our own listener. */
        fun fromSocket(socket: Socket): Link = Link(socket)

        /** Same, when the first bytes were already read (and pushed back). */
        fun fromStreams(socket: Socket, input: java.io.InputStream): Link = Link(socket, input)

        /** For tests: a link over plain streams, with no socket at all. */
        fun forStreams(input: java.io.InputStream, output: java.io.OutputStream): Link =
            Link(null, input, output)

        fun joinOn(network: Network, host: String, port: Int, timeoutMs: Int = 20_000): Link {
            val s = Socket()
            try {
                network.bindSocket(s)
            } catch (e: Exception) {
                // best effort: the address is usually reachable anyway
            }
            s.connect(InetSocketAddress(host, port), timeoutMs)
            s.tcpNoDelay = true
            return Link(s)
        }
    }

    fun sendHello(name: String, instanceId: String) {
        output.writeUTF("HELLO2")
        output.writeUTF(name)
        output.writeUTF(instanceId)
        output.writeInt(PROTOCOL)
        output.flush()
    }

    /** The protocol the other phone speaks; 1 means a build from before today. */
    @Volatile var peerProtocol = 0
        private set

    private var peerId = ""

    fun readHello(): String {
        val tag = input.readUTF()
        return when (tag) {
            "HELLO2" -> {
                val name = input.readUTF()
                peerId = input.readUTF()
                peerProtocol = input.readInt()
                name
            }
            // A build from before the resume frame: it still shakes hands, but
            // it cannot carry the new frames, so the caller says so plainly.
            "HELLO" -> {
                peerProtocol = 1
                input.readUTF()
            }
            else -> throw IllegalStateException("unexpected hello")
        }
    }

    /** The random id the other phone sent with its hello, used to spot ourselves. */
    fun readHelloId(): String = peerId

    /**
     * Carries the sender's own addresses and listening port with the file list,
     * so the receiving phone can dial back on its own when he taps accept.
     */
    fun sendOffer(addrs: List<String>, port: Int, files: List<Offer>) {
        output.writeUTF("OFFER2")
        output.writeInt(port)
        val list = addrs.filter { it.isNotBlank() }.distinct().take(6)
        output.writeInt(list.size)
        list.forEach { output.writeUTF(it) }
        output.writeInt(files.size)
        files.forEach {
            output.writeUTF(it.name)
            output.writeLong(it.size)
        }
        output.flush()
    }

    fun readOffer(): List<Offer> {
        expect("OFFER")
        val count = input.readInt()
        return (0 until count).map { Offer(input.readUTF(), input.readLong()) }
    }

    /**
     * "I accept — send me the files on this connection, and skip what I already
     * have." The map is file name to bytes already on disk, so a retry after a
     * dropped connection continues instead of starting over.
     */
    fun sendPull(resume: Map<String, Long> = emptyMap()) {
        output.writeUTF("PULL")
        output.writeUTF("RESUME")
        output.writeInt(resume.size)
        resume.forEach { (name, offset) ->
            output.writeUTF(name)
            output.writeLong(offset)
        }
        output.flush()
    }

    /** Read the resume map that follows PULL. Empty when the other side has none. */
    fun readPullResume(): Map<String, Long> {
        val tag = try {
            input.readUTF()
        } catch (e: Exception) {
            return emptyMap()
        }
        if (tag != "RESUME") return emptyMap()
        val count = input.readInt()
        if (count <= 0) return emptyMap()
        val map = mutableMapOf<String, Long>()
        repeat(count) { map[input.readUTF()] = input.readLong() }
        return map
    }

    /** The first command on a fresh connection the other phone opened. */
    fun readCommand(): String = input.readUTF()

    fun sendDecision(accept: Boolean) {
        output.writeUTF(if (accept) "ACCEPT" else "REJECT")
        output.flush()
    }

    fun readDecision(): Boolean = input.readUTF() == "ACCEPT"

    fun sendAck() {
        output.writeUTF("ACK")
        output.flush()
    }

    /** Ends one batch of files. The connection stays open for chat after it. */
    fun sendDone() {
        output.writeUTF("DONE")
        output.flush()
    }

    fun sendChat(text: String) {
        // A frame carries at most 64 KB, and a long paste would throw instead of
        // sending, so a message that long is cut with a visible marker.
        val body = if (text.length > CHAT_LIMIT) text.take(CHAT_LIMIT) + "…" else text
        output.writeUTF("CHAT")
        output.writeUTF(body)
        output.flush()
    }

    /**
     * Streams one batch of files. The stream for each file is opened before its
     * header goes on the wire, so a file the app cannot read is skipped out
     * loud instead of putting a header with no bytes behind it (which used to
     * make the receiver read the next header as file content).
     */
    fun sendFiles(
        ctx: Context,
        uris: List<Uri>,
        names: List<String>,
        sizes: List<Long>,
        onProgress: (Long) -> Unit,
        onFileProgress: (Int, Long) -> Unit = { _, _ -> },
        onFileSkipped: (String) -> Unit = { },
        resume: Map<String, Long> = emptyMap()
    ) = sendBatch(names, sizes, onProgress, onFileProgress, onFileSkipped, resume) { index ->
        try {
            ctx.contentResolver.openInputStream(uris[index])
        } catch (e: Exception) {
            null
        }
    }

    /** The same, with the stream opening handed in so it can be tested. */
    fun sendBatch(
        names: List<String>,
        sizes: List<Long>,
        onProgress: (Long) -> Unit,
        onFileProgress: (Int, Long) -> Unit = { _, _ -> },
        onFileSkipped: (String) -> Unit = { },
        resume: Map<String, Long> = emptyMap(),
        open: (Int) -> java.io.InputStream?
    ) {
        // Bytes the other phone already has count as sent, so the bar starts
        // where the last attempt stopped.
        var sent = names.sumOf { resume[it] ?: 0L }
        names.indices.forEach { index ->
            val raw = open(index)
            if (raw == null) {
                onFileSkipped(names[index])
                return@forEach
            }
            var written = 0L
            raw.use { source ->
                output.writeUTF("FILE")
                output.writeUTF(names[index])
                output.writeLong(sizes[index])
                val buffer = ByteArray(32 * 1024)
                // Skip what the other phone already has on disk.
                val skip = (resume[names[index]] ?: 0L).coerceIn(0L, sizes[index])
                var dropped = 0L
                while (dropped < skip) {
                    val n = source.read(buffer, 0, minOf(buffer.size.toLong(), skip - dropped).toInt())
                    if (n <= 0) break
                    dropped += n
                }
                written = dropped
                while (true) {
                    if (cancelled) throw InterruptedException("cancelled")
                    while (paused && !cancelled) Thread.sleep(120)
                    val read = source.read(buffer)
                    if (read <= 0) break
                    output.write(buffer, 0, read)
                    sent += read
                    written += read
                    onProgress(sent)
                    onFileProgress(index, written)
                }
                output.flush()
            }
            // A file that ends early leaves the frame short; the receiver would
            // read the next header as file content, so the batch stops here.
            if (written != sizes[index]) throw ShortFileException(names[index], written, sizes[index])
        }
        sendDone()
    }

    /** Blocking read loop. Returns when the peer sends DONE/BYE or the socket closes. */
    fun receiveLoop(
        dir: File,
        onOffer: (List<String>, Int, List<Offer>) -> Unit,
        onDecision: (Boolean) -> Unit,
        onFileStart: (String, Long) -> Unit,
        onProgress: (Long) -> Unit,
        onFileProgress: (String, Long) -> Unit = { _, _ -> },
        onFileFailed: (String) -> Unit = { },
        onBye: () -> Unit = { },
        onChat: (String) -> Unit,
        onAck: () -> Unit
    ) {
        dir.mkdirs()
        var total = 0L
        while (true) {
            val type = try {
                input.readUTF()
            } catch (e: Exception) {
                ended = true
                return
            }
            when (type) {
                "FILE" -> {
                    val name = input.readUTF()
                    val size = input.readLong()
                    val safe = safeFileName(name)
                    val part = File(dir, safe + ".part")
                    val have = if (part.exists()) part.length().coerceAtMost(size) else 0L
                    onFileStart(safe, size)
                    var short = false
                    try {
                        FileOutputStream(part, have > 0 && have < size).use { out ->
                            val buffer = ByteArray(32 * 1024)
                            var remaining = size - have
                            while (remaining > 0) {
                                if (cancelled) throw InterruptedException("cancelled")
                                while (paused && !cancelled) Thread.sleep(120)
                                val read = input.read(buffer, 0, minOf(buffer.size.toLong(), remaining).toInt())
                                if (read <= 0) {
                                    short = true
                                    break
                                }
                                out.write(buffer, 0, read)
                                remaining -= read
                                total += read
                                onProgress(total)
                                onFileProgress(safe, size - remaining)
                            }
                        }
                    } catch (e: Exception) {
                        part.delete()
                        onFileFailed(safe)
                        ended = true
                        throw e
                    }
                    if (short) {
                        // Never leave a half file sitting where a complete one
                        // is expected, and never keep parsing a broken frame.
                        part.delete()
                        onFileFailed(safe)
                        ended = true
                        return
                    }
                    val target = unique(dir, safe)
                    if (!part.renameTo(target)) {
                        part.copyTo(target, overwrite = true)
                        part.delete()
                    }
                }
                "OFFER" -> {
                    val count = input.readInt()
                    onOffer(emptyList(), 0, (0 until count).map { Offer(input.readUTF(), input.readLong()) })
                }
                "OFFER2" -> {
                    val theirPort = input.readInt()
                    val addrCount = input.readInt()
                    val addrs = (0 until addrCount).map { input.readUTF() }
                    val count = input.readInt()
                    onOffer(addrs, theirPort, (0 until count).map { Offer(input.readUTF(), input.readLong()) })
                }
                "ACCEPT" -> onDecision(true)
                "REJECT" -> onDecision(false)
                "CHAT" -> onChat(input.readUTF())
                "ACK" -> onAck()
                // DONE closes one batch of files, not the connection: the chat
                // carries on over the same socket afterwards.
                "DONE" -> Unit
                "BYE" -> {
                    ended = true
                    onBye()
                    return
                }
                else -> {
                    ended = true
                    return
                }
            }
        }
    }

    fun sendBye() {
        try {
            output.writeUTF("BYE")
            output.flush()
        } catch (e: Exception) {
            // ignore
        }
    }

    fun close() {
        ended = true
        try {
            socket?.close()
            output.close()
        } catch (e: Exception) {
            // ignore
        }
    }

    private fun expect(type: String) {
        val actual = input.readUTF()
        if (actual != type) throw IllegalStateException("expected $type got $actual")
    }

    private fun unique(dir: File, name: String): File {
        var f = File(dir, name)
        if (!f.exists()) return f
        val base = name.substringBeforeLast('.', name)
        val ext = name.substringAfterLast('.', "")
        var i = 1
        while (f.exists()) {
            f = File(dir, if (ext.isEmpty()) "$base ($i)" else "$base ($i).$ext")
            i++
        }
        return f
    }
}
