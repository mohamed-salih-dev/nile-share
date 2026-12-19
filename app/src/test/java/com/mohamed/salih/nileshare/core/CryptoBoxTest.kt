package com.mohamed.salih.nileshare.core

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.File

class CryptoBoxTest {
    private val dir = File(System.getProperty("java.io.tmpdir"), "nileshare-test").apply { mkdirs() }

    @Test
    fun roundTrip() {
        val payload = ByteArray(4096) { (it % 251).toByte() }
        val sealed = File(dir, "a.nshare")
        val out = File(dir, "a.out")
        val key = CryptoBox.generateKey()
        CryptoBox.seal(ByteArrayInputStream(payload), sealed, key)
        CryptoBox.open(sealed, key, out)
        assertArrayEquals(payload, out.readBytes())
        assertNotEquals(payload.size.toLong(), sealed.length())
    }

    @Test
    fun keyIsNotInsideTheFile() {
        val key = "0123456789abcdef0123456789abcdef"
        val sealed = File(dir, "b.nshare")
        CryptoBox.seal(ByteArrayInputStream("hello".toByteArray()), sealed, key)
        val raw = sealed.readBytes().toString(Charsets.ISO_8859_1)
        assertTrue(!raw.contains(key))
        assertTrue(raw.startsWith("NSHR1"))
    }

    @Test
    fun wrongKeyFails() {
        val sealed = File(dir, "c.nshare")
        CryptoBox.seal(ByteArrayInputStream("secret".toByteArray()), sealed, "right-key")
        var threw = false
        try {
            CryptoBox.open(sealed, "wrong-key", File(dir, "c.out"))
        } catch (e: Exception) {
            threw = true
        }
        assertTrue(threw)
    }
}
