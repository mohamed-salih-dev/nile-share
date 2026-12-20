package com.mohamed.salih.nileshare.core

import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InterfaceAddress
import java.net.NetworkInterface
import java.util.Collections

/**
 * Finds the other phone on the same Wi-Fi network with a plain UDP shout, no
 * router configuration and no user action. It is the second chance when Wi-Fi
 * Direct is blocked by the ROM: if both phones happen to be on one network the
 * transfer can still start on its own.
 */
object LanDiscovery {

    const val PORT = 8989
    private const val MAGIC = "ZOHARY-SHARE"
    private const val ASK = "$MAGIC?"
    private const val REPLY = "$MAGIC!"

    private fun broadcastAddresses(): List<InetAddress> {
        val out = mutableListOf<InetAddress>()
        try {
            Collections.list(NetworkInterface.getNetworkInterfaces())
                .filter { it.isUp && !it.isLoopback }
                .forEach { nif ->
                    nif.interfaceAddresses.forEach { ia: InterfaceAddress ->
                        val b = ia.broadcast
                        if (b != null && ia.address is Inet4Address) out.add(b)
                    }
                }
        } catch (e: Exception) {
            // fall through to the global broadcast below
        }
        try {
            out.add(InetAddress.getByName("255.255.255.255"))
        } catch (e: Exception) {
            // ignore
        }
        return out.distinct()
    }

    /** "ip/prefix" for every IPv4 interface, so a screenshot shows the subnet. */
    fun localNetworks(): List<String> = try {
        Collections.list(NetworkInterface.getNetworkInterfaces())
            .filter { it.isUp && !it.isLoopback }
            .flatMap { nif ->
                nif.interfaceAddresses.mapNotNull { ia ->
                    val addr = ia.address
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        "${addr.hostAddress}/${ia.networkPrefixLength}"
                    } else {
                        null
                    }
                }
            }
            .distinct()
    } catch (e: Exception) {
        emptyList()
    }

    /** Our own IPv4 addresses, best candidate first. */
    private fun myAddresses(): List<String> = try {
        Collections.list(NetworkInterface.getNetworkInterfaces())
            .filter { it.isUp && !it.isLoopback }
            .flatMap { nif ->
                Collections.list(nif.inetAddresses)
                    .filterIsInstance<Inet4Address>()
                    .filter { !it.isLoopbackAddress }
                    .map { it.hostAddress ?: "" }
            }
            .filter { it.isNotBlank() }
            .distinct()
    } catch (e: Exception) {
        emptyList()
    }

    /**
     * Shouts for [durationMs] and reports the first phone that answers with its
     * addresses. Runs on its own thread; [stop] ends it early.
     */
    class Prober(private val onFound: (List<String>) -> Unit) {

        @Volatile
        private var running = true
        private var socket: DatagramSocket? = null
        private var thread: Thread? = null

        fun start(durationMs: Long = 12_000) {
            thread = Thread {
                try {
                    val s = DatagramSocket()
                    s.broadcast = true
                    s.soTimeout = 800
                    socket = s
                    val payload = ASK.toByteArray()
                    val deadline = System.currentTimeMillis() + durationMs
                    while (running && System.currentTimeMillis() < deadline) {
                        broadcastAddresses().forEach { addr ->
                            try {
                                s.send(DatagramPacket(payload, payload.size, addr, PORT))
                            } catch (e: Exception) {
                                // this interface may refuse broadcast
                            }
                        }
                        val buf = ByteArray(256)
                        val packet = DatagramPacket(buf, buf.size)
                        try {
                            s.receive(packet)
                            val text = String(packet.data, 0, packet.length).trim()
                            if (text.startsWith(REPLY)) {
                                val own = myAddresses()
                                val hosts = text.removePrefix(REPLY)
                                    .split(',')
                                    .map { it.trim() }
                                    .filter { it.isNotBlank() && !own.contains(it) }
                                if (hosts.isNotEmpty()) {
                                    running = false
                                    onFound(hosts)
                                }
                            }
                        } catch (e: Exception) {
                            // timeout on this round, keep shouting
                        }
                    }
                } catch (e: Exception) {
                    // no usable network
                } finally {
                    try {
                        socket?.close()
                    } catch (e: Exception) {
                        // ignore
                    }
                    socket = null
                }
            }.also {
                it.isDaemon = true
                it.start()
            }
        }

        fun stop() {
            running = false
            try {
                socket?.close()
            } catch (e: Exception) {
                // ignore
            }
        }
    }

    /** Answers the other phone's shout with this phone's addresses. */
    class Responder {
        @Volatile
        private var running = false
        private var socket: DatagramSocket? = null
        private var thread: Thread? = null

        fun start() {
            if (running) return
            running = true
            thread = Thread {
                try {
                    val s = DatagramSocket(null)
                    s.reuseAddress = true
                    s.bind(java.net.InetSocketAddress(PORT))
                    socket = s
                    val buf = ByteArray(256)
                    while (running) {
                        val packet = DatagramPacket(buf, buf.size)
                        try {
                            s.receive(packet)
                        } catch (e: Exception) {
                            if (!running) break
                            continue
                        }
                        val text = String(packet.data, 0, packet.length).trim()
                        if (!text.startsWith(ASK)) continue
                        val mine = myAddresses()
                        if (mine.isEmpty()) continue
                        // Never answer ourselves: our own shout must not look
                        // like another phone.
                        if (mine.contains(packet.address?.hostAddress ?: "")) continue
                        val reply = (REPLY + mine.joinToString(",")).toByteArray()
                        try {
                            s.send(DatagramPacket(reply, reply.size, packet.address, packet.port))
                        } catch (e: Exception) {
                            // ignore
                        }
                    }
                } catch (e: Exception) {
                    // port taken or no network: automatic LAN discovery just stays quiet
                } finally {
                    try {
                        socket?.close()
                    } catch (e: Exception) {
                        // ignore
                    }
                    socket = null
                }
            }.also {
                it.isDaemon = true
                it.start()
            }
        }

        fun stop() {
            running = false
            try {
                socket?.close()
            } catch (e: Exception) {
                // ignore
            }
        }
    }
}
