package com.mohamed.salih.nileshare.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.File
import java.io.PipedInputStream
import java.io.PipedOutputStream
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * A retry must continue a file instead of starting it again, and a file must
 * only get its real name once it is whole.
 */
class ResumeTest {

    private fun pair(): Pair<Link, Link> {
        val a1 = PipedInputStream(1 shl 16)
        val a2 = PipedOutputStream(a1)
        val b1 = PipedInputStream(1 shl 16)
        val b2 = PipedOutputStream(b1)
        return Link.forStreams(a1, b2) to Link.forStreams(b1, a2)
    }

    @Test
    fun aHalfFileIsResumedAndRenamedOnlyWhenComplete() {
        val (a, b) = pair()
        val dir = File(System.getProperty("java.io.tmpdir"), "resume-" + System.nanoTime())
        dir.mkdirs()
        val payload = "0123456789".toByteArray()
        // A previous attempt left five bytes behind.
        File(dir, "clip.mp4.part").writeBytes(payload.copyOfRange(0, 5))

        val done = CountDownLatch(1)
        Thread {
            b.receiveLoop(
                dir,
                onOffer = { _, _, _ -> },
                onDecision = { },
                onFileStart = { _, _ -> },
                onProgress = { },
                onChat = { },
                onAck = { }
            )
            done.countDown()
        }.also { it.isDaemon = true; it.start() }

        a.sendBatch(
            names = listOf("clip.mp4"),
            sizes = listOf(payload.size.toLong()),
            onProgress = { },
            resume = mapOf("clip.mp4" to 5L),
            open = { ByteArrayInputStream(payload) }
        )
        // DONE keeps the connection open for chat, so the loop ends when the
        // sender's side goes away.
        a.close()
        assertTrue("the batch must finish", done.await(4, TimeUnit.SECONDS))

        val finalFile = File(dir, "clip.mp4")
        assertTrue("the whole file must exist under its real name", finalFile.exists())
        assertEquals("0123456789", finalFile.readText())
        assertFalse("no .part may be left behind", File(dir, "clip.mp4.part").exists())
    }

    @Test
    fun anIncompleteFileKeepsThePartName() {
        val (a, b) = pair()
        val dir = File(System.getProperty("java.io.tmpdir"), "resume-part-" + System.nanoTime())
        dir.mkdirs()
        val failed = CountDownLatch(1)
        Thread {
            b.receiveLoop(
                dir,
                onOffer = { _, _, _ -> },
                onDecision = { },
                onFileStart = { _, _ -> },
                onProgress = { },
                onFileFailed = { failed.countDown() },
                onChat = { },
                onAck = { }
            )
        }.also { it.isDaemon = true; it.start() }

        try {
            a.sendBatch(
                names = listOf("big.apk"),
                sizes = listOf(9_000L),
                onProgress = { },
                open = { ByteArrayInputStream(ByteArray(100)) }
            )
        } catch (e: ShortFileException) {
            // expected: the sender refuses to finish a short frame
        }
        a.close()
        assertTrue("the receiver must report it", failed.await(4, TimeUnit.SECONDS))
        assertFalse("nothing may carry the real name", File(dir, "big.apk").exists())
        assertFalse("and the part is cleaned up", File(dir, "big.apk.part").exists())
    }
}
