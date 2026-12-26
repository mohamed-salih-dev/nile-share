package com.mohamed.salih.nileshare.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.PipedInputStream
import java.io.PipedOutputStream
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * A finished connection must never look alive: the listener refuses the next
 * phone while it believes a link is still there, which is why a second send in
 * the same session used to fail.
 */
class LinkLifecycleTest {

    private fun pair(): Pair<Link, Link> {
        val a1 = PipedInputStream(1 shl 16)
        val a2 = PipedOutputStream(a1)
        val b1 = PipedInputStream(1 shl 16)
        val b2 = PipedOutputStream(b1)
        return Link.forStreams(a1, b2) to Link.forStreams(b1, a2)
    }

    private fun tmpDir(): File =
        File(System.getProperty("java.io.tmpdir"), "link-life-" + System.nanoTime())

    @Test
    fun aLinkIsAliveUntilItIsClosed() {
        val (a, b) = pair()
        assertTrue(b.alive)
        a.close()
        assertFalse(a.alive)
    }

    @Test
    fun thePeerClosingMarksTheLinkDead() {
        val (a, b) = pair()
        val done = CountDownLatch(1)
        Thread {
            b.receiveLoop(
                tmpDir(),
                onOffer = { _, _, _ -> },
                onDecision = { },
                onFileStart = { _, _ -> },
                onProgress = { },
                onChat = { },
                onAck = { }
            )
            done.countDown()
        }.also { it.isDaemon = true; it.start() }
        a.close()
        assertTrue("the read loop must return once the peer is gone", done.await(3, TimeUnit.SECONDS))
        assertFalse("a connection whose stream ended must not read as alive", b.alive)
    }

    @Test
    fun doneEndsTheFileBatchButNotTheChat() {
        val (a, b) = pair()
        val got = CountDownLatch(1)
        var message = ""
        Thread {
            b.receiveLoop(
                tmpDir(),
                onOffer = { _, _, _ -> },
                onDecision = { },
                onFileStart = { _, _ -> },
                onProgress = { },
                onChat = { text ->
                    message = text
                    got.countDown()
                },
                onAck = { }
            )
        }.also { it.isDaemon = true; it.start() }

        a.sendDone()
        a.sendChat("بعد الملف")
        assertTrue("chat must still arrive after DONE", got.await(3, TimeUnit.SECONDS))
        assertEquals("بعد الملف", message)
        assertTrue(b.alive)
    }
}
