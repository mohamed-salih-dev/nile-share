package com.mohamed.salih.nileshare.core

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.File

/** The optional file encryption: what goes in must come out, and only with the key. */
class CryptoBoxTest {

    @Test
    fun sealThenOpenReturnsTheSameBytes() {
        val data = ByteArray(200_000) { (it % 251).toByte() }
        val dir = File(System.getProperty("java.io.tmpdir"), "crypto-" + System.nanoTime()).apply { mkdirs() }
        val sealed = File(dir, "a.bin.enc")
        val opened = File(dir, "a.bin")
        CryptoBox.seal(ByteArrayInputStream(data), sealed, "correct horse")
        CryptoBox.open(sealed, "correct horse", opened)
        assertArrayEquals(data, opened.readBytes())
    }

    @Test
    fun wrongPasswordDoesNotReturnThePlaintext() {
        val data = "secret".toByteArray()
        val dir = File(System.getProperty("java.io.tmpdir"), "crypto2-" + System.nanoTime()).apply { mkdirs() }
        val sealed = File(dir, "a.bin.enc")
        val opened = File(dir, "a.bin")
        CryptoBox.seal(ByteArrayInputStream(data), sealed, "right")
        try {
            CryptoBox.open(sealed, "wrong", opened)
        } catch (e: Exception) {
            // expected: authentication fails
        }
        val got = if (opened.exists()) opened.readBytes() else ByteArray(0)
        assertNotEquals(String(data), String(got))
    }
}
