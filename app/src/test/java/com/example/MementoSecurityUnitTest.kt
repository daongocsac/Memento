package com.example

import com.example.data.preferences.AutoBackupSecretManager
import com.example.data.preferences.AutoLockTimeout
import com.example.data.preferences.PinKeystoreBridge
import com.example.data.preferences.PinSecurityManager
import com.example.security.AppLockController
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class MementoSecurityUnitTest {

    private class InMemoryAesKeystoreBridge : PinKeystoreBridge {
        private val secretKey: SecretKey = KeyGenerator.getInstance("AES").apply {
            init(256, SecureRandom())
        }.generateKey()
        private val random = SecureRandom()

        override fun seal(plaintext: ByteArray): ByteArray {
            val iv = ByteArray(12).also { random.nextBytes(it) }
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, secretKey, GCMParameterSpec(128, iv))
            val encrypted = cipher.doFinal(plaintext)
            return ByteArray(1 + iv.size + encrypted.size).apply {
                this[0] = iv.size.toByte()
                System.arraycopy(iv, 0, this, 1, iv.size)
                System.arraycopy(encrypted, 0, this, 1 + iv.size, encrypted.size)
            }
        }

        override fun unseal(sealed: ByteArray): ByteArray {
            if (sealed.size < 2) throw IllegalArgumentException("Invalid payload")
            val ivLen = sealed[0].toInt() and 0xFF
            if (ivLen <= 0 || sealed.size <= 1 + ivLen) throw IllegalArgumentException("Corrupted")
            val iv = sealed.copyOfRange(1, 1 + ivLen)
            val ciphertext = sealed.copyOfRange(1 + ivLen, sealed.size)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(128, iv))
            return cipher.doFinal(ciphertext)
        }
    }

    @Test
    fun pinSecurityManager_fourAndSixDigitPins_sealAndVerify() {
        val manager = PinSecurityManager(
            keystoreBridge = InMemoryAesKeystoreBridge(),
            kdfIterations = 10_000
        )

        val blob4 = manager.createProtectedPinBlob("2580")
        assertTrue(manager.verifyProtectedPin("2580", blob4))
        assertFalse(manager.verifyProtectedPin("2581", blob4))
        assertFalse(manager.verifyProtectedPin("258000", blob4))

        val blob6 = manager.createProtectedPinBlob("190526")
        assertTrue(manager.verifyProtectedPin("190526", blob6))
        assertFalse(manager.verifyProtectedPin("190525", blob6))
        assertFalse(manager.verifyProtectedPin("1905", blob6))
    }

    @Test
    fun pinSecurityManager_rejectsInvalidPinFormatsAndCorruptedBlobs() {
        val manager = PinSecurityManager(
            keystoreBridge = InMemoryAesKeystoreBridge(),
            kdfIterations = 10_000
        )

        listOf("", "123", "12345", "1234567", "12a4", "abcd").forEach { invalid ->
            assertFalse(manager.isValidPinFormat(invalid))
            try {
                manager.createProtectedPinBlob(invalid)
                fail("Expected IllegalArgumentException for invalid PIN '$invalid'")
            } catch (_: IllegalArgumentException) {
                // Expected
            }
        }

        val validBlob = manager.createProtectedPinBlob("4321")
        val corrupted = validBlob.dropLast(4) + "ffff"
        assertFalse(manager.verifyProtectedPin("4321", corrupted))
        assertFalse(manager.verifyProtectedPin("4321", "not_hex"))
        assertFalse(manager.verifyProtectedPin("4321", null))
    }

    @Test
    fun pinSecurityManager_verifiesLegacySha256PinHash() {
        val manager = PinSecurityManager(
            keystoreBridge = InMemoryAesKeystoreBridge(),
            kdfIterations = 10_000
        )
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("memento_salt_7890".toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

        assertTrue(manager.verifyLegacyPinHash("7890", digest))
        assertFalse(manager.verifyLegacyPinHash("7891", digest))
        assertFalse(manager.verifyLegacyPinHash("789012", digest))
    }

    @Test
    fun appLockController_autoLockTimeoutsAndPickerSuppression_behaveCorrectly() {
        var fakeClockMs = 1_000L
        val controller = AppLockController(elapsedRealtimeProvider = { fakeClockMs })

        // Starts locked on cold process start
        assertFalse(controller.isUnlocked.value)

        // When PIN lock is disabled, app unlocks automatically
        controller.onPinLockStateObserved(isPinLockEnabled = false)
        assertTrue(controller.isUnlocked.value)

        // Manual lock & unlock
        controller.lockNow()
        assertFalse(controller.isUnlocked.value)
        controller.unlock()
        assertTrue(controller.isUnlocked.value)

        // IMMEDIATE auto-lock locks as soon as app returns from background
        controller.onAppBackgrounded()
        fakeClockMs += 500L
        controller.onAppForegrounded(isPinLockEnabled = true, timeout = AutoLockTimeout.IMMEDIATE)
        assertFalse(controller.isUnlocked.value)

        // 30s timeout stays unlocked under 30s and locks at/after 30s
        controller.unlock()
        controller.onAppBackgrounded()
        fakeClockMs += 29_999L
        controller.onAppForegrounded(isPinLockEnabled = true, timeout = AutoLockTimeout.AFTER_30_SECONDS)
        assertTrue(controller.isUnlocked.value)

        controller.onAppBackgrounded()
        fakeClockMs += 30_000L
        controller.onAppForegrounded(isPinLockEnabled = true, timeout = AutoLockTimeout.AFTER_30_SECONDS)
        assertFalse(controller.isUnlocked.value)

        // 1m and 5m timeouts
        controller.unlock()
        controller.onAppBackgrounded()
        fakeClockMs += 60_000L
        controller.onAppForegrounded(isPinLockEnabled = true, timeout = AutoLockTimeout.AFTER_1_MINUTE)
        assertFalse(controller.isUnlocked.value)

        controller.unlock()
        controller.onAppBackgrounded()
        fakeClockMs += 299_999L
        controller.onAppForegrounded(isPinLockEnabled = true, timeout = AutoLockTimeout.AFTER_5_MINUTES)
        assertTrue(controller.isUnlocked.value)

        controller.onAppBackgrounded()
        fakeClockMs += 300_000L
        controller.onAppForegrounded(isPinLockEnabled = true, timeout = AutoLockTimeout.AFTER_5_MINUTES)
        assertFalse(controller.isUnlocked.value)

        // NEVER stays unlocked regardless of elapsed background duration
        controller.unlock()
        controller.onAppBackgrounded()
        fakeClockMs += 3_600_000L
        controller.onAppForegrounded(isPinLockEnabled = true, timeout = AutoLockTimeout.NEVER)
        assertTrue(controller.isUnlocked.value)

        // System picker suppression skips locking once, then resets
        controller.suppressNextAutoLockForSystemPicker(windowMillis = 60_000L)
        controller.onAppBackgrounded()
        fakeClockMs += 5_000L
        controller.onAppForegrounded(isPinLockEnabled = true, timeout = AutoLockTimeout.IMMEDIATE)
        assertTrue(controller.isUnlocked.value)

        controller.onAppBackgrounded()
        fakeClockMs += 500L
        controller.onAppForegrounded(isPinLockEnabled = true, timeout = AutoLockTimeout.IMMEDIATE)
        assertFalse(controller.isUnlocked.value)
    }

    @Test
    fun autoBackupSecretManager_sealsAndUnsealsPasswordsAndRejectsCorruptedBlobs() {
        val manager = AutoBackupSecretManager(keystoreBridge = InMemoryAesKeystoreBridge())
        val original = "MậtKhẩu@2026!".toCharArray()
        val sealedBlob = manager.sealPassword(original.copyOf())

        val unsealed = manager.unsealPassword(sealedBlob)
        assertArrayEquals(original, unsealed)

        // Tampered / invalid blobs fail closed with null
        val tampered = sealedBlob.dropLast(4) + "abcd"
        assertNull(manager.unsealPassword(tampered))
        assertNull(manager.unsealPassword("not-valid-hex"))
        assertNull(manager.unsealPassword(null))

        try {
            manager.sealPassword("12345".toCharArray())
            fail("Expected IllegalArgumentException for password shorter than 6 chars")
        } catch (_: IllegalArgumentException) {
            // Expected
        }
    }
}
