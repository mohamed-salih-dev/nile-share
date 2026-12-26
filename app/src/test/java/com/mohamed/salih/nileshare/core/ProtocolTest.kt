package com.mohamed.salih.nileshare.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.PipedInputStream
import java.io.PipedOutputStream

/** The wire protocol on its own, with no phone and no socket. */
class ProtocolTest {

    private fun pair(): Pair<Link, Link> {
        val a1 = PipedInputStream(1 shl 16)
        val a2 = PipedOutputStream(a1)
        val b1 = PipedInputStream(1 shl 16)
        val b2 = PipedOutputStream(b1)
        return Link.forStreams(a1, b2) to Link.forStreams(b1, a2)
    }

    @Test
    fun helloRoundTrip() {
        val (a, b) = pair()
        a.sendHello("MI 10", "session-1")
        assertEquals("MI 10", b.readHello())
        assertEquals("session-1", b.readHelloId())
    }

    @Test
    fun helloCarriesTheProtocolVersion() {
        val (a, b) = pair()
        a.sendHello("MI 10", "session-1")
        assertEquals("MI 10", b.readHello())
        assertEquals(Link.PROTOCOL, b.peerProtocol)
    }

    @Test
    fun offerCarriesAddressesPortAndFiles() {
        val (a, b) = pair()
        val files = listOf(Offer("Lite.apk", 3_600_000), Offer("صورة.jpg", 128_000))
        a.sendOffer(listOf("192.168.43.5", "192.168.43.6"), 8988, files)
        a.close() // end of stream, so the read loop returns instead of waiting
        // Read the same frame the receive loop reads.
        val dir = java.io.File(System.getProperty("java.io.tmpdir"), "proto-test-" + System.nanoTime())
        var addrs: List<String> = emptyList()
        var port = 0
        var got: List<Offer> = emptyList()
        b.receiveLoop(
            dir,
            onOffer = { x, y, z -> addrs = x; port = y; got = z },
            onDecision = { },
            onFileStart = { _, _ -> },
            onProgress = { },
            onChat = { },
            onAck = { }
        )
        assertEquals(listOf("192.168.43.5", "192.168.43.6"), addrs)
        assertEquals(8988, port)
        assertEquals(files, got)
    }

    @Test
    fun decisionRoundTrip() {
        val (a, b) = pair()
        a.sendDecision(true)
        assertTrue(b.readDecision())
    }

    @Test
    fun pullIsACommand() {
        val (a, b) = pair()
        a.sendPull()
        assertEquals("PULL", b.readCommand())
    }

    @Test
    fun chatRoundTrip() {
        val (a, b) = pair()
        a.sendChat("أهلاً")
        a.close()
        val dir = java.io.File(System.getProperty("java.io.tmpdir"), "proto-chat-" + System.nanoTime())
        var text = ""
        b.receiveLoop(
            dir,
            onOffer = { _, _, _ -> },
            onDecision = { },
            onFileStart = { _, _ -> },
            onProgress = { },
            onChat = { text = it },
            onAck = { }
        )
        assertEquals("أهلاً", text)
    }

    @Test
    fun legacyOfferWithoutAddressStillParses() {
        val out = ByteArrayOutputStream()
        val w = java.io.DataOutputStream(out)
        w.writeUTF("OFFER")
        w.writeInt(1)
        w.writeUTF("a.txt")
        w.writeLong(5)
        w.flush()
        val b = Link.forStreams(ByteArrayInputStream(out.toByteArray()), ByteArrayOutputStream())
        var addrs: List<String> = listOf("x")
        var port = 7
        var got: List<Offer> = emptyList()
        b.receiveLoop(
            java.io.File(System.getProperty("java.io.tmpdir"), "proto-legacy-" + System.nanoTime()),
            onOffer = { x, y, z -> addrs = x; port = y; got = z },
            onDecision = { },
            onFileStart = { _, _ -> },
            onProgress = { },
            onChat = { },
            onAck = { }
        )
        assertTrue(addrs.isEmpty())
        assertEquals(0, port)
        assertEquals(listOf(Offer("a.txt", 5)), got)
    }

    @Test
    fun helloIdIsWhatTheOtherPhoneSent() {
        val (a, b) = pair()
        a.sendHello("me", "same-id")
        b.readHello()
        assertEquals("same-id", b.readHelloId())
        assertFalse("same-id" == "other")
    }
}
