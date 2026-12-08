package com.cyberdex

import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

object StreamCrypto {
    fun deriveKey(pin: String, salt: ByteArray): SecretKey {
        require(pin.length == 6 && pin.all { it.isDigit() }) { "Código deve ter 6 números" }
        val spec = PBEKeySpec(pin.toCharArray(), salt, 65000, 256)
        val bytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1").generateSecret(spec).encoded
        spec.clearPassword()
        return SecretKeySpec(bytes, "AES")
    }

    fun proof(key: SecretKey): ByteArray {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(key.encoded, "HmacSHA256"))
        return mac.doFinal("cyberDEX-pairing-v1".toByteArray(Charsets.UTF_8))
    }

    fun proofMatches(key: SecretKey, received: ByteArray): Boolean =
        MessageDigest.isEqual(proof(key), received)

    fun encrypt(key: SecretKey, prefix: ByteArray, counter: Long, clear: ByteArray): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, nonce(prefix, counter)))
        return cipher.doFinal(clear)
    }

    fun decrypt(key: SecretKey, prefix: ByteArray, counter: Long, encrypted: ByteArray): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, nonce(prefix, counter)))
        return cipher.doFinal(encrypted)
    }

    private fun nonce(prefix: ByteArray, counter: Long): ByteArray {
        require(prefix.size == 4)
        val nonce = ByteArray(12)
        System.arraycopy(prefix, 0, nonce, 0, 4)
        for (i in 0..7) nonce[4 + i] = (counter ushr (56 - i * 8)).toByte()
        return nonce
    }
}
