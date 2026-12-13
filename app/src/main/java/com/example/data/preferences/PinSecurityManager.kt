package com.example.data.preferences

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import com.example.data.storage.MementoCrypto
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Arrays
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

interface PinKeystoreBridge {
    fun seal(plaintext: ByteArray): ByteArray
    fun unseal(sealed: ByteArray): ByteArray
}

class AndroidPinKeystoreBridge(
    private val keyAlias: String = DEFAULT_KEY_ALIAS
) : PinKeystoreBridge {

    override fun seal(plaintext: ByteArray): ByteArray {
        val secretKey = getOrCreateKey()
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey)
        val iv = cipher.iv
        val encrypted = cipher.doFinal(plaintext)
        require(iv.size in 1..255) { "Unexpected Keystore IV length" }
        return ByteArray(1 + iv.size + encrypted.size).apply {
            this[0] = iv.size.toByte()
            System.arraycopy(iv, 0, this, 1, iv.size)
            System.arraycopy(encrypted, 0, this, 1 + iv.size, encrypted.size)
        }
    }

    override fun unseal(sealed: ByteArray): ByteArray {
        if (sealed.size < 2) throw IllegalArgumentException("Invalid Keystore PIN payload")
        val ivLen = sealed[0].toInt() and 0xFF
        if (ivLen <= 0 || sealed.size <= 1 + ivLen) {
            throw IllegalArgumentException("Corrupted Keystore PIN payload")
        }
        val iv = sealed.copyOfRange(1, 1 + ivLen)
        val ciphertext = sealed.copyOfRange(1 + ivLen, sealed.size)
        val secretKey = getExistingKey()
            ?: throw IllegalStateException("Android Keystore PIN master key is missing")
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(128, iv))
        return cipher.doFinal(ciphertext)
    }

    private fun getExistingKey(): SecretKey? {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val entry = keyStore.getEntry(keyAlias, null) as? KeyStore.SecretKeyEntry
        return entry?.secretKey
    }

    private fun getOrCreateKey(): SecretKey {
        getExistingKey()?.let { return it }
        val keyGenerator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            ANDROID_KEYSTORE
        )
        val spec = KeyGenParameterSpec.Builder(
            keyAlias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val DEFAULT_KEY_ALIAS = "memento_pin_master_key"
        private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
    }
}

class PinSecurityManager(
    private val keystoreBridge: PinKeystoreBridge = AndroidPinKeystoreBridge(),
    private val kdfIterations: Int = DEFAULT_PIN_KDF_ITERATIONS
) {
    private val secureRandom = SecureRandom()

    fun isValidPinFormat(pin: String): Boolean {
        return (pin.length == 4 || pin.length == 6) && pin.all { it.isDigit() }
    }

    /**
     * Derives a salted PBKDF2-HMAC-SHA256 verifier for [pin] and seals (pinLength + salt + verifier)
     * inside an Android Keystore AES-256-GCM envelope.
     */
    fun createProtectedPinBlob(pin: String): String {
        require(isValidPinFormat(pin)) { "Mã PIN phải gồm 4 hoặc 6 chữ số." }
        val salt = ByteArray(MementoCrypto.SALT_BYTES).also { secureRandom.nextBytes(it) }
        val pinChars = pin.toCharArray()
        val verifier = try {
            MementoCrypto.deriveAesKey(pinChars, salt, kdfIterations).encoded
        } finally {
            Arrays.fill(pinChars, '\u0000')
        }
        val payload = ByteArray(1 + salt.size + verifier.size)
        return try {
            payload[0] = pin.length.toByte()
            System.arraycopy(salt, 0, payload, 1, salt.size)
            System.arraycopy(verifier, 0, payload, 1 + salt.size, verifier.size)
            val sealed = keystoreBridge.seal(payload)
            sealed.toHexString()
        } finally {
            Arrays.fill(verifier, 0.toByte())
            Arrays.fill(payload, 0.toByte())
        }
    }

    /**
     * Unseals the Keystore-protected PIN envelope and verifies [pin] in constant time.
     */
    fun verifyProtectedPin(pin: String, storedHexBlob: String?): Boolean {
        if (storedHexBlob.isNullOrBlank() || !isValidPinFormat(pin)) return false
        val sealedBytes = hexToBytesOrNull(storedHexBlob) ?: return false
        var unsealed: ByteArray? = null
        var candidateVerifier: ByteArray? = null
        val pinChars = pin.toCharArray()
        return try {
            unsealed = keystoreBridge.unseal(sealedBytes)
            val expectedSize = 1 + MementoCrypto.SALT_BYTES + 32
            if (unsealed.size != expectedSize) return false
            val storedLength = unsealed[0].toInt() and 0xFF
            if (storedLength != pin.length) return false
            val salt = unsealed.copyOfRange(1, 1 + MementoCrypto.SALT_BYTES)
            val expectedVerifier = unsealed.copyOfRange(1 + MementoCrypto.SALT_BYTES, expectedSize)
            candidateVerifier = MementoCrypto.deriveAesKey(pinChars, salt, kdfIterations).encoded
            MessageDigest.isEqual(candidateVerifier, expectedVerifier)
        } catch (_: Exception) {
            false
        } finally {
            Arrays.fill(pinChars, '\u0000')
            unsealed?.let { Arrays.fill(it, 0.toByte()) }
            candidateVerifier?.let { Arrays.fill(it, 0.toByte()) }
        }
    }

    fun verifyLegacyPinHash(pin: String, legacyHash: String?): Boolean {
        if (legacyHash.isNullOrBlank() || pin.length != 4 || !pin.all { it.isDigit() }) return false
        val digest = MessageDigest.getInstance("SHA-256")
        val candidate = digest.digest("memento_salt_$pin".toByteArray(Charsets.UTF_8))
        val candidateHex = candidate.toHexString()
        return MessageDigest.isEqual(
            candidateHex.toByteArray(Charsets.US_ASCII),
            legacyHash.toByteArray(Charsets.US_ASCII)
        )
    }

    private fun ByteArray.toHexString(): String = joinToString("") { "%02x".format(it) }

    private fun hexToBytesOrNull(hex: String): ByteArray? {
        if (hex.length % 2 != 0) return null
        return try {
            ByteArray(hex.length / 2) { index ->
                val hi = hex[index * 2].digitToInt(16)
                val lo = hex[index * 2 + 1].digitToInt(16)
                ((hi shl 4) or lo).toByte()
            }
        } catch (_: Exception) {
            null
        }
    }

    companion object {
        const val DEFAULT_PIN_KDF_ITERATIONS = 120_000
    }
}
