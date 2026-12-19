package com.mohamed.salih.nileshare.core

import java.io.File
import java.io.InputStream
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.CipherOutputStream
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Sealed payload container.
 *
 * File layout: "NSHR1" | 16-byte salt | 12-byte IV | AES-256-GCM ciphertext+tag
 * Key: PBKDF2-HMAC-SHA256(keyText, salt, 150000 iterations, 256 bit)
 *
 * The key never leaves the device inside the file: it has to travel through a
 * different channel, which is what makes the payload end-to-end encrypted.
 */
object CryptoBox {
    const val EXT = "nshare"
    private val MAGIC = "NSHR1".toByteArray(Charsets.US_ASCII)
    private const val ITERATIONS = 150_000
    private const val SALT = 16
    private const val IV = 12

    fun generateKey(): String {
        val bytes = ByteArray(16)
        SecureRandom().nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun seal(input: InputStream, outFile: File, keyText: String) {
        require(keyText.isNotBlank()) { "empty key" }
        val salt = ByteArray(SALT).also { SecureRandom().nextBytes(it) }
        val iv = ByteArray(IV).also { SecureRandom().nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(
            Cipher.ENCRYPT_MODE,
            SecretKeySpec(derive(keyText, salt), "AES"),
            GCMParameterSpec(128, iv)
        )
        outFile.parentFile?.mkdirs()
        outFile.outputStream().use { out ->
            out.write(MAGIC)
            out.write(salt)
            out.write(iv)
            CipherOutputStream(out, cipher).use { cos -> input.copyTo(cos) }
        }
    }

    fun open(inFile: File, keyText: String, outFile: File) {
        inFile.inputStream().use { input ->
            val head = ByteArray(MAGIC.size + SALT + IV)
            var read = 0
            while (read < head.size) {
                val n = input.read(head, read, head.size - read)
                if (n <= 0) throw IllegalArgumentException("not a sealed file")
                read += n
            }
            if (!head.copyOfRange(0, MAGIC.size).contentEquals(MAGIC)) {
                throw IllegalArgumentException("not a sealed file")
            }
            val salt = head.copyOfRange(MAGIC.size, MAGIC.size + SALT)
            val iv = head.copyOfRange(MAGIC.size + SALT, head.size)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(
                Cipher.DECRYPT_MODE,
                SecretKeySpec(derive(keyText, salt), "AES"),
                GCMParameterSpec(128, iv)
            )
            outFile.parentFile?.mkdirs()
            outFile.outputStream().use { out ->
                javax.crypto.CipherInputStream(input, cipher).use { cis -> cis.copyTo(out) }
            }
        }
    }

    private fun derive(keyText: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(keyText.toCharArray(), salt, ITERATIONS, 256)
        return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
    }
}
