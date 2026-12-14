package com.example.data.preferences

import java.nio.ByteBuffer
import java.nio.CharBuffer
import java.util.Arrays

/**
 * Seals and unseals the optional unattended monthly auto-backup password using
 * Android Keystore AES-256-GCM so plaintext passwords are never written to disk.
 */
class AutoBackupSecretManager(
    private val keystoreBridge: PinKeystoreBridge = AndroidPinKeystoreBridge(
        keyAlias = AUTO_BACKUP_KEY_ALIAS
    )
) {
    fun sealPassword(password: CharArray): String {
        require(password.size >= MIN_PASSWORD_LENGTH) {
            "Mật khẩu sao lưu phải có ít nhất $MIN_PASSWORD_LENGTH ký tự."
        }
        val charBuffer = CharBuffer.wrap(password)
        val byteBuffer = Charsets.UTF_8.encode(charBuffer)
        val rawBytes = ByteArray(byteBuffer.remaining())
        byteBuffer.get(rawBytes)
        return try {
            val sealed = keystoreBridge.seal(rawBytes)
            sealed.toHexString()
        } finally {
            Arrays.fill(rawBytes, 0.toByte())
            if (byteBuffer.hasArray()) {
                Arrays.fill(byteBuffer.array(), 0.toByte())
            }
        }
    }

    fun unsealPassword(storedHexBlob: String?): CharArray? {
        if (storedHexBlob.isNullOrBlank()) return null
        val sealedBytes = hexToBytesOrNull(storedHexBlob) ?: return null
        var rawBytes: ByteArray? = null
        return try {
            rawBytes = keystoreBridge.unseal(sealedBytes)
            if (rawBytes.isEmpty()) return null
            val charBuffer = Charsets.UTF_8.decode(ByteBuffer.wrap(rawBytes))
            val chars = CharArray(charBuffer.remaining())
            charBuffer.get(chars)
            chars
        } catch (_: Exception) {
            null
        } finally {
            rawBytes?.let { Arrays.fill(it, 0.toByte()) }
        }
    }

    private fun ByteArray.toHexString(): String = joinToString("") { "%02x".format(it) }

    private fun hexToBytesOrNull(hex: String): ByteArray? {
        if (hex.isEmpty() || hex.length % 2 != 0) return null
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
        const val MIN_PASSWORD_LENGTH = 6
        private const val AUTO_BACKUP_KEY_ALIAS = "memento_autobackup_master_key"
    }
}
