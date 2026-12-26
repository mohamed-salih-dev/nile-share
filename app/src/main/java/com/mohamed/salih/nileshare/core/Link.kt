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
        output.writeUTF("HELLO")
        output.writeUTF(name)
        output.writeUTF(instanceId)
        output.flush()
    }

    fun readHello(): String {
        expect("HELLO")
        return input.readUTF()
    }

    /** The random id the other phone sent with its hello, used to spot ourselves. */
    fun readHelloId(): String = input.readUTF()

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

    /** "I accept — send me the files on this connection." */
    fun sendPull() {
        output.writeUTF("PULL")
        output.flush()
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
        output.writeUTF("CHAT")
        output.writeUTF(text)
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
        onFileSkipped: (String) -> Unit = { }
    ) = sendBatch(names, sizes, onProgress, onFileProgress, onFileSkipped) { index ->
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
        open: (Int) -> java.io.InputStream?
    ) {
        var sent = 0L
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
                    val safe = name.replace(Regex("[\\\\/:*?\"<>|]"), "_").take(80).ifEmpty { "file" }
                    val target = unique(dir, safe)
                    onFileStart(target.name, size)
                    var short = false
                    try {
                        FileOutputStream(target).use { out ->
                            val buffer = ByteArray(32 * 1024)
                            var remaining = size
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
                                onFileProgress(target.name, size - remaining)
                            }
                        }
                    } catch (e: Exception) {
                        target.delete()
                        onFileFailed(target.name)
                        ended = true
                        throw e
                    }
                    if (short) {
                        // Never leave a half file sitting where a complete one
                        // is expected, and never keep parsing a broken frame.
                        target.delete()
                        onFileFailed(target.name)
                        ended = true
                        return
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
