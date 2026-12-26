package com.mohamed.salih.nileshare.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.PipedInputStream
import java.io.PipedOutputStream
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * The other phone stopping on purpose must be reported as a stop, never as a
 * finished transfer.
 */
class ByeTest {

    private fun pair(): Pair<Link, Link> {
        val a1 = PipedInputStream(1 shl 16)
        val a2 = PipedOutputStream(a1)
        val b1 = PipedInputStream(1 shl 16)
        val b2 = PipedOutputStream(b1)
        return Link.forStreams(a1, b2) to Link.forStreams(b1, a2)
    }

    @Test
    fun byeIsReportedAsADeliberateStop() {
        val (a, b) = pair()
        val bye = CountDownLatch(1)
        val finished = CountDownLatch(1)
        Thread {
            b.receiveLoop(
                File(System.getProperty("java.io.tmpdir"), "bye-" + System.nanoTime()),
                onOffer = { _, _, _ -> },
                onDecision = { },
                onFileStart = { _, _ -> },
                onProgress = { },
                onBye = { bye.countDown() },
                onChat = { },
                onAck = { }
            )
            finished.countDown()
        }.also { it.isDaemon = true; it.start() }

        a.sendBye()
        assertTrue("BYE must reach the loop", bye.await(3, TimeUnit.SECONDS))
        assertTrue("the loop must end", finished.await(3, TimeUnit.SECONDS))
        assertEquals(false, b.alive)
    }
}
