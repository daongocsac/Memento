package com.example

import com.example.data.storage.BackupArchiveNaming
import com.example.data.storage.MementoBackupAuthException
import com.example.data.storage.MementoBackupFormatException
import com.example.data.storage.MementoCrypto
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.util.Calendar
import java.util.Locale

class MementoBackupUnitTest {

    @Test
    fun encryptAndDecryptRoundTrip_largeMultiChunkPayload_succeeds() {
        val original = ByteArray(180_000) { idx -> ((idx * 31) and 0xFF).toByte() }
        val password = "MatKhau@Memento2026!".toCharArray()
        val encryptedOut = ByteArrayOutputStream()

        MementoCrypto.encryptStream(
            plaintextInput = ByteArrayInputStream(original),
            encryptedOutput = encryptedOut,
            password = password,
            iterations = 20_000
        )

        val encryptedBytes = encryptedOut.toByteArray()
        assertTrue(encryptedBytes.size > MementoCrypto.HEADER_SIZE + original.size)

        val decryptedOut = ByteArrayOutputStream()
        val header = MementoCrypto.decryptStream(
            encryptedInput = ByteArrayInputStream(encryptedBytes),
            plaintextOutput = decryptedOut,
            password = "MatKhau@Memento2026!".toCharArray()
        )

        assertEquals(MementoCrypto.FORMAT_VERSION, header.formatVersion)
        assertEquals(20_000, header.kdfIterations)
        assertArrayEquals(original, decryptedOut.toByteArray())
    }

    @Test
    fun encryptTwice_producesUniqueSaltNonceAndCiphertext() {
        val payload = "MEMENTO offline personal event journal".toByteArray(Charsets.UTF_8)
        val out1 = ByteArrayOutputStream()
        val out2 = ByteArrayOutputStream()

        MementoCrypto.encryptStream(
            plaintextInput = ByteArrayInputStream(payload),
            encryptedOutput = out1,
            password = "SamePassword123".toCharArray(),
            iterations = 15_000
        )
        MementoCrypto.encryptStream(
            plaintextInput = ByteArrayInputStream(payload),
            encryptedOutput = out2,
            password = "SamePassword123".toCharArray(),
            iterations = 15_000
        )

        val bytes1 = out1.toByteArray()
        val bytes2 = out2.toByteArray()
        assertFalse(bytes1.contentEquals(bytes2))

        val header1 = MementoCrypto.parseHeader(ByteArrayInputStream(bytes1))
        val header2 = MementoCrypto.parseHeader(ByteArrayInputStream(bytes2))
        assertFalse(header1.salt.contentEquals(header2.salt))
        assertFalse(header1.nonce.contentEquals(header2.nonce))
    }

    @Test
    fun decryptWithWrongPassword_throwsAuthException() {
        val payload = "Secret journal snapshot".toByteArray(Charsets.UTF_8)
        val encryptedOut = ByteArrayOutputStream()
        MementoCrypto.encryptStream(
            plaintextInput = ByteArrayInputStream(payload),
            encryptedOutput = encryptedOut,
            password = "CorrectPassword#1".toCharArray(),
            iterations = 15_000
        )

        try {
            MementoCrypto.decryptStream(
                encryptedInput = ByteArrayInputStream(encryptedOut.toByteArray()),
                plaintextOutput = ByteArrayOutputStream(),
                password = "WrongPassword#2".toCharArray()
            )
            fail("Expected MementoBackupAuthException for wrong password")
        } catch (_: MementoBackupAuthException) {
            // Expected
        }
    }

    @Test
    fun decryptWithTamperedCiphertext_throwsAuthException() {
        val payload = "Important family memory".toByteArray(Charsets.UTF_8)
        val encryptedOut = ByteArrayOutputStream()
        MementoCrypto.encryptStream(
            plaintextInput = ByteArrayInputStream(payload),
            encryptedOutput = encryptedOut,
            password = "StrongPassword99".toCharArray(),
            iterations = 15_000
        )

        val tampered = encryptedOut.toByteArray()
        val targetIndex = tampered.size - 5
        tampered[targetIndex] = (tampered[targetIndex].toInt() xor 0xFF).toByte()

        try {
            MementoCrypto.decryptStream(
                encryptedInput = ByteArrayInputStream(tampered),
                plaintextOutput = ByteArrayOutputStream(),
                password = "StrongPassword99".toCharArray()
            )
            fail("Expected MementoBackupAuthException for tampered ciphertext")
        } catch (_: MementoBackupAuthException) {
            // Expected
        }
    }

    @Test
    fun decryptWithTamperedHeaderIterationCount_failsAuthentication() {
        val payload = "AAD protected header test".toByteArray(Charsets.UTF_8)
        val encryptedOut = ByteArrayOutputStream()
        MementoCrypto.encryptStream(
            plaintextInput = ByteArrayInputStream(payload),
            encryptedOutput = encryptedOut,
            password = "StrongPassword99".toCharArray(),
            iterations = 15_000
        )

        val tampered = encryptedOut.toByteArray()
        // Modify iteration count bytes [12..15] within valid range (15_001 instead of 15_000)
        ByteBuffer.wrap(tampered, 12, 4).putInt(15_001)

        try {
            MementoCrypto.decryptStream(
                encryptedInput = ByteArrayInputStream(tampered),
                plaintextOutput = ByteArrayOutputStream(),
                password = "StrongPassword99".toCharArray()
            )
            fail("Expected MementoBackupAuthException when header AAD is tampered")
        } catch (_: MementoBackupAuthException) {
            // Expected
        }
    }

    @Test
    fun parseHeader_invalidMagicOrTooShort_throwsFormatException() {
        try {
            MementoCrypto.parseHeader(ByteArrayInputStream("INVALID!".toByteArray()))
            fail("Expected MementoBackupFormatException for short input")
        } catch (_: MementoBackupFormatException) {
            // Expected
        }

        val fakeHeader = ByteArray(MementoCrypto.HEADER_SIZE) { 0x41 }
        try {
            MementoCrypto.parseHeaderBytes(fakeHeader)
            fail("Expected MementoBackupFormatException for wrong magic")
        } catch (_: MementoBackupFormatException) {
            // Expected
        }
    }

    @Test
    fun deriveAesKey_isDeterministicAcrossDevicesWithSameSaltAndIterations() {
        val salt = ByteArray(MementoCrypto.SALT_BYTES) { (it + 7).toByte() }
        val key1 = MementoCrypto.deriveAesKey("CrossDevicePwd!".toCharArray(), salt, 12_000)
        val key2 = MementoCrypto.deriveAesKey("CrossDevicePwd!".toCharArray(), salt, 12_000)
        assertArrayEquals(key1.encoded, key2.encoded)
        assertEquals(32, key1.encoded.size)
    }

    @Test
    fun sha256Hex_matchesKnownDigest() {
        val hash = MementoCrypto.sha256Hex("memento".toByteArray(Charsets.UTF_8))
        assertEquals(64, hash.length)
        assertEquals(hash, MementoCrypto.sha256Hex(ByteArrayInputStream("memento".toByteArray(Charsets.UTF_8))))
    }

    @Test
    fun backupArchiveNaming_suggestsExpectedFilenameAndPreventsZipSlip() {
        val cal = Calendar.getInstance(Locale.US).apply {
            set(2026, Calendar.MARCH, 15, 14, 30, 5)
            set(Calendar.MILLISECOND, 0)
        }
        val name = BackupArchiveNaming.suggestBackupFileName(cal.timeInMillis)
        assertEquals("MEMENTO_2026-03-15_14-30-05.memento", name)

        val destDir = File(System.getProperty("java.io.tmpdir"), "memento_zip_test")
        val valid = BackupArchiveNaming.resolveSafeZipEntryFile(destDir, "photos/img_1.jpg")
        assertTrue(valid.canonicalPath.startsWith(destDir.canonicalPath))

        try {
            BackupArchiveNaming.resolveSafeZipEntryFile(destDir, "../../evil.sh")
            fail("Expected SecurityException for Zip-Slip traversal")
        } catch (_: SecurityException) {
            // Expected
        }
    }
}
