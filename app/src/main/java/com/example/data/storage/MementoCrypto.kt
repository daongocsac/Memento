package com.example.data.storage

import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.security.MessageDigest
import java.security.NoSuchAlgorithmException
import java.security.SecureRandom
import java.util.Arrays
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

data class MementoBackupHeader(
    val formatVersion: Int,
    val kdfIterations: Int,
    val salt: ByteArray,
    val nonce: ByteArray,
    val aadBytes: ByteArray
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is MementoBackupHeader) return false
        return formatVersion == other.formatVersion &&
            kdfIterations == other.kdfIterations &&
            salt.contentEquals(other.salt) &&
            nonce.contentEquals(other.nonce) &&
            aadBytes.contentEquals(other.aadBytes)
    }

    override fun hashCode(): Int {
        var result = formatVersion
        result = 31 * result + kdfIterations
        result = 31 * result + salt.contentHashCode()
        result = 31 * result + nonce.contentHashCode()
        result = 31 * result + aadBytes.contentHashCode()
        return result
    }
}

class MementoBackupFormatException(message: String, cause: Throwable? = null) : Exception(message, cause)
class MementoBackupAuthException(message: String, cause: Throwable? = null) : Exception(message, cause)

object MementoCrypto {
    val MAGIC: ByteArray = "MEMENTO1".toByteArray(Charsets.US_ASCII)
    const val FORMAT_VERSION: Int = 2
    const val DEFAULT_KDF_ITERATIONS: Int = 210_000
    const val MIN_KDF_ITERATIONS: Int = 10_000
    const val MAX_KDF_ITERATIONS: Int = 2_000_000
    const val SALT_BYTES: Int = 32
    const val NONCE_BYTES: Int = 12
    const val KEY_BITS: Int = 256
    const val GCM_TAG_BITS: Int = 128

    // 8 (magic) + 4 (version) + 4 (iterations) + 32 (salt) + 12 (nonce) = 60 bytes
    const val HEADER_SIZE: Int = 8 + 4 + 4 + SALT_BYTES + NONCE_BYTES
    private const val AAD_SIZE: Int = 8 + 4 + 4 + SALT_BYTES
    private const val IO_BUFFER_SIZE: Int = 64 * 1024

    private val secureRandom = SecureRandom()

    fun generateSalt(): ByteArray = ByteArray(SALT_BYTES).also { secureRandom.nextBytes(it) }

    fun generateNonce(): ByteArray = ByteArray(NONCE_BYTES).also { secureRandom.nextBytes(it) }

    fun buildHeaderBytes(
        formatVersion: Int,
        kdfIterations: Int,
        salt: ByteArray,
        nonce: ByteArray
    ): ByteArray {
        require(salt.size == SALT_BYTES) { "Invalid salt length" }
        require(nonce.size == NONCE_BYTES) { "Invalid nonce length" }
        val buffer = ByteBuffer.allocate(HEADER_SIZE)
        buffer.put(MAGIC)
        buffer.putInt(formatVersion)
        buffer.putInt(kdfIterations)
        buffer.put(salt)
        buffer.put(nonce)
        return buffer.array()
    }

    fun parseHeader(input: InputStream): MementoBackupHeader {
        val headerBytes = ByteArray(HEADER_SIZE)
        var totalRead = 0
        while (totalRead < HEADER_SIZE) {
            val read = input.read(headerBytes, totalRead, HEADER_SIZE - totalRead)
            if (read <= 0) {
                throw MementoBackupFormatException(
                    "Tệp sao lưu quá ngắn hoặc không đúng định dạng MEMENTO."
                )
            }
            totalRead += read
        }
        return parseHeaderBytes(headerBytes)
    }

    fun parseHeaderBytes(headerBytes: ByteArray): MementoBackupHeader {
        if (headerBytes.size < HEADER_SIZE) {
            throw MementoBackupFormatException("Tệp sao lưu không đủ dữ liệu tiêu đề.")
        }
        val magic = headerBytes.copyOfRange(0, MAGIC.size)
        if (!magic.contentEquals(MAGIC)) {
            throw MementoBackupFormatException(
                "Tệp đã chọn không phải là bản sao lưu MEMENTO hợp lệ."
            )
        }
        val buffer = ByteBuffer.wrap(headerBytes)
        buffer.position(MAGIC.size)
        val version = buffer.int
        if (version != FORMAT_VERSION) {
            throw MementoBackupFormatException(
                "Phiên bản tệp sao lưu ($version) không được hỗ trợ."
            )
        }
        val iterations = buffer.int
        if (iterations !in MIN_KDF_ITERATIONS..MAX_KDF_ITERATIONS) {
            throw MementoBackupFormatException("Thông số mã hóa trong tệp sao lưu không hợp lệ.")
        }
        val salt = ByteArray(SALT_BYTES).also { buffer.get(it) }
        val nonce = ByteArray(NONCE_BYTES).also { buffer.get(it) }
        val aadBytes = headerBytes.copyOfRange(0, AAD_SIZE)
        return MementoBackupHeader(
            formatVersion = version,
            kdfIterations = iterations,
            salt = salt,
            nonce = nonce,
            aadBytes = aadBytes
        )
    }

    /**
     * Derives a 256-bit AES key from [password] and [salt] using PBKDF2-HMAC-SHA256.
     * Uses Android/JVM SecretKeyFactory when available, and falls back to an RFC 2898
     * HmacSHA256 implementation for older API 24-25 providers if needed.
     */
    fun deriveAesKey(
        password: CharArray,
        salt: ByteArray,
        iterations: Int
    ): SecretKeySpec {
        require(password.isNotEmpty()) { "Mật khẩu sao lưu không được để trống." }
        require(salt.size == SALT_BYTES) { "Invalid salt size" }
        require(iterations in MIN_KDF_ITERATIONS..MAX_KDF_ITERATIONS) { "Invalid KDF iteration count" }

        val keyBytes = try {
            val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            val spec = PBEKeySpec(password, salt, iterations, KEY_BITS)
            try {
                factory.generateSecret(spec).encoded
            } finally {
                spec.clearPassword()
            }
        } catch (_: NoSuchAlgorithmException) {
            pbkdf2HmacSha256Fallback(password, salt, iterations, KEY_BITS / 8)
        }

        return try {
            SecretKeySpec(keyBytes, "AES")
        } finally {
            Arrays.fill(keyBytes, 0.toByte())
        }
    }

    /**
     * Encrypts [plaintextInput] to [encryptedOutput] with an authenticated MEMENTO header
     * and AES-256-GCM payload.
     */
    fun encryptStream(
        plaintextInput: InputStream,
        encryptedOutput: OutputStream,
        password: CharArray,
        iterations: Int = DEFAULT_KDF_ITERATIONS
    ) {
        val salt = generateSalt()
        val nonce = generateNonce()
        val headerBytes = buildHeaderBytes(FORMAT_VERSION, iterations, salt, nonce)
        val aadBytes = headerBytes.copyOfRange(0, AAD_SIZE)
        val key = deriveAesKey(password, salt, iterations)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, nonce))
        cipher.updateAAD(aadBytes)

        val bufferedIn = BufferedInputStream(plaintextInput, IO_BUFFER_SIZE)
        val bufferedOut = BufferedOutputStream(encryptedOutput, IO_BUFFER_SIZE)

        bufferedOut.write(headerBytes)
        val buffer = ByteArray(IO_BUFFER_SIZE)
        while (true) {
            val read = bufferedIn.read(buffer)
            if (read == -1) break
            val encryptedChunk = cipher.update(buffer, 0, read)
            if (encryptedChunk != null && encryptedChunk.isNotEmpty()) {
                bufferedOut.write(encryptedChunk)
            }
        }
        val finalBlock = cipher.doFinal()
        if (finalBlock != null && finalBlock.isNotEmpty()) {
            bufferedOut.write(finalBlock)
        }
        bufferedOut.flush()
    }

    /**
     * Decrypts [encryptedInput] into [plaintextOutput] after parsing header and verifying
     * the AES-GCM authentication tag.
     */
    fun decryptStream(
        encryptedInput: InputStream,
        plaintextOutput: OutputStream,
        password: CharArray
    ): MementoBackupHeader {
        val bufferedIn = BufferedInputStream(encryptedInput, IO_BUFFER_SIZE)
        val header = parseHeader(bufferedIn)
        val key = deriveAesKey(password, header.salt, header.kdfIterations)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, header.nonce))
        cipher.updateAAD(header.aadBytes)

        val bufferedOut = BufferedOutputStream(plaintextOutput, IO_BUFFER_SIZE)
        val buffer = ByteArray(IO_BUFFER_SIZE)
        try {
            while (true) {
                val read = bufferedIn.read(buffer)
                if (read == -1) break
                val plainChunk = cipher.update(buffer, 0, read)
                if (plainChunk != null && plainChunk.isNotEmpty()) {
                    bufferedOut.write(plainChunk)
                }
            }
            val finalPlain = cipher.doFinal()
            if (finalPlain != null && finalPlain.isNotEmpty()) {
                bufferedOut.write(finalPlain)
            }
            bufferedOut.flush()
        } catch (e: AEADBadTagException) {
            throw MementoBackupAuthException(
                "Mật khẩu sao lưu không đúng hoặc tệp sao lưu đã bị hỏng.",
                e
            )
        }
        return header
    }

    fun sha256Hex(input: InputStream): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(IO_BUFFER_SIZE)
        while (true) {
            val read = input.read(buffer)
            if (read == -1) break
            digest.update(buffer, 0, read)
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256")
        return digest.digest(bytes).joinToString("") { "%02x".format(it) }
    }

    private fun pbkdf2HmacSha256Fallback(
        password: CharArray,
        salt: ByteArray,
        iterations: Int,
        outputBytes: Int
    ): ByteArray {
        val passwordBytes = String(password).toByteArray(Charsets.UTF_8)
        return try {
            val mac = Mac.getInstance("HmacSHA256")
            mac.init(SecretKeySpec(passwordBytes, "HmacSHA256"))
            val hLen = mac.macLength
            val blocks = (outputBytes + hLen - 1) / hLen
            val result = ByteArray(blocks * hLen)
            val blockIndexBytes = ByteArray(4)

            for (block in 1..blocks) {
                blockIndexBytes[0] = (block ushr 24).toByte()
                blockIndexBytes[1] = (block ushr 16).toByte()
                blockIndexBytes[2] = (block ushr 8).toByte()
                blockIndexBytes[3] = block.toByte()

                mac.reset()
                mac.update(salt)
                mac.update(blockIndexBytes)
                var u = mac.doFinal()
                val t = u.copyOf()

                for (iter in 2..iterations) {
                    mac.reset()
                    u = mac.doFinal(u)
                    for (j in t.indices) {
                        t[j] = (t[j].toInt() xor u[j].toInt()).toByte()
                    }
                }
                System.arraycopy(t, 0, result, (block - 1) * hLen, hLen)
            }
            result.copyOf(outputBytes)
        } finally {
            Arrays.fill(passwordBytes, 0.toByte())
        }
    }
}
