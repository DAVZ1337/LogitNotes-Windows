package com.logitnotes.desktop.core

import java.security.GeneralSecurityException
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

object Crypto {
    const val ITERATIONS = 600_000
    const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val TAG_BITS = 128
    private val random = SecureRandom()

    fun randomBytes(size: Int) = ByteArray(size).also(random::nextBytes)

    fun aesKey(bytes: ByteArray): SecretKey = SecretKeySpec(bytes, "AES")

    fun deriveKey(password: String, salt: ByteArray, iterations: Int): SecretKey {
        val spec = PBEKeySpec(password.toCharArray(), salt, iterations, 256)
        try {
            return aesKey(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded)
        } finally {
            spec.clearPassword()
        }
    }

    /** Returns iv + ciphertext + tag. [context] must be the same when decrypting. */
    fun encrypt(key: SecretKey, plain: ByteArray, context: String): ByteArray {
        val iv = randomBytes(IV_BYTES)
        return iv + cipher(Cipher.ENCRYPT_MODE, key, iv, context).doFinal(plain)
    }

    /** Throws [GeneralSecurityException] if the key or context is wrong, or the data was altered. */
    fun decrypt(key: SecretKey, data: ByteArray, context: String): ByteArray {
        if (data.size < IV_BYTES + TAG_BITS / 8) throw GeneralSecurityException("Truncated data")
        val cipher = cipher(Cipher.DECRYPT_MODE, key, data.copyOf(IV_BYTES), context)
        return cipher.doFinal(data, IV_BYTES, data.size - IV_BYTES)
    }

    private fun cipher(mode: Int, key: SecretKey, iv: ByteArray, context: String): Cipher =
        Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(mode, key, GCMParameterSpec(TAG_BITS, iv))
            updateAAD(context.toByteArray())
        }
}
