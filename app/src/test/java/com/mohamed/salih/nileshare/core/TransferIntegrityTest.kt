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
 * A file that does not arrive whole must never sit in the received folder
 * looking complete, and a file the sender cannot read must not break the
 * stream for the files after it.
 */
class TransferIntegrityTest {

    private fun pair(): Pair<Link, Link> {
        val a1 = PipedInputStream(1 shl 16)
        val a2 = PipedOutputStream(a1)
        val b1 = PipedInputStream(1 shl 16)
        val b2 = PipedOutputStream(b1)
        return Link.forStreams(a1, b2) to Link.forStreams(b1, a2)
    }

    private fun dir(): File =
        File(System.getProperty("java.io.tmpdir"), "integrity-" + System.nanoTime())

    @Test
    fun aFileWhoseStreamCannotBeOpenedIsSkippedAndTheNextOneStillArrives() {
        val (a, b) = pair()
        val out = dir()
        val got = CountDownLatch(1)
        var received = ""
        Thread {
            b.receiveLoop(
                out,
                onOffer = { _, _, _ -> },
                onDecision = { },
                onFileStart = { _, _ -> },
                onProgress = { },
                onChat = { },
                onAck = { }
            )
        }.also { it.isDaemon = true; it.start() }

        val skipped = mutableListOf<String>()
        val payload = "second file".toByteArray()
        a.sendBatch(
            names = listOf("missing.apk", "notes.txt"),
            sizes = listOf(1_000L, payload.size.toLong()),
            onProgress = { },
            onFileSkipped = { skipped += it },
            open = { index ->
                if (index == 0) null else ByteArrayInputStream(payload)
            }
        )
        Thread {
            // the receiver's own loop is what we wait on
            while (true) {
                val f = File(out, "notes.txt")
                if (f.exists() && f.length() == payload.size.toLong()) {
                    received = f.readText()
                    got.countDown()
                    break
                }
                Thread.sleep(30)
            }
        }.also { it.isDaemon = true; it.start() }

        assertTrue("the second file must arrive", got.await(4, TimeUnit.SECONDS))
        assertEquals("second file", received)
        assertEquals(listOf("missing.apk"), skipped)
        assertFalse("the skipped file must not be created", File(out, "missing.apk").exists())
    }

    @Test
    fun aShortFileIsDeletedAndReported() {
        val (a, b) = pair()
        val out = dir()
        val failed = CountDownLatch(1)
        var failedName = ""
        var finished = CountDownLatch(1)
        Thread {
            b.receiveLoop(
                out,
                onOffer = { _, _, _ -> },
                onDecision = { },
                onFileStart = { _, _ -> },
                onProgress = { },
                onFileFailed = { name ->
                    failedName = name
                    failed.countDown()
                },
                onChat = { },
                onAck = { }
            )
            finished.countDown()
        }.also { it.isDaemon = true; it.start() }

        // Declare 5_000 bytes, send 10, then stop: the sender itself refuses to
        // finish a short frame, which is what a killed transfer looks like.
        try {
            a.sendBatch(
                names = listOf("half.mp4"),
                sizes = listOf(5_000L),
                onProgress = { },
                open = { ByteArrayInputStream(ByteArray(10)) }
            )
        } catch (e: ShortFileException) {
            assertEquals("half.mp4", e.fileName)
            assertEquals(10L, e.written)
            assertEquals(5_000L, e.declared)
        }
        // The sender's side of the socket goes away with it.
        a.close()

        assertTrue("the receiver must report the file", failed.await(4, TimeUnit.SECONDS))
        assertEquals("half.mp4", failedName)
        assertTrue("the read loop must stop on a broken frame", finished.await(4, TimeUnit.SECONDS))
        assertFalse("a half file must not stay on disk", File(out, "half.mp4").exists())
    }
}
