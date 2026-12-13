package com.example.security

import android.os.SystemClock
import com.example.data.preferences.AutoLockTimeout
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Process-scoped lock state & background auto-lock coordinator.
 * Because this state lives only in process memory (not SavedStateHandle),
 * OS process termination cleanly resets the lock state to locked when PIN lock is enabled,
 * while configuration changes (such as screen rotation) keep the active session unlocked.
 */
class AppLockController(
    private val elapsedRealtimeProvider: () -> Long = { SystemClock.elapsedRealtime() }
) {
    private val _isUnlocked = MutableStateFlow(false)
    val isUnlocked: StateFlow<Boolean> = _isUnlocked.asStateFlow()

    private var lastBackgroundedAtMs: Long? = null
    private var suppressNextBackgroundLockUntilMs: Long = 0L

    fun onPinLockStateObserved(isPinLockEnabled: Boolean) {
        if (!isPinLockEnabled) {
            _isUnlocked.value = true
            lastBackgroundedAtMs = null
        }
    }

    fun unlock() {
        _isUnlocked.value = true
        lastBackgroundedAtMs = null
        suppressNextBackgroundLockUntilMs = 0L
    }

    fun lockNow() {
        _isUnlocked.value = false
    }

    /**
     * Prevents transient system pickers (Photo Picker, SAF Drive Picker, Share Sheet)
     * from triggering immediate background auto-lock while the user chooses a file or image.
     */
    fun suppressNextAutoLockForSystemPicker(windowMillis: Long = 120_000L) {
        suppressNextBackgroundLockUntilMs = elapsedRealtimeProvider() + windowMillis
    }

    fun onAppBackgrounded() {
        lastBackgroundedAtMs = elapsedRealtimeProvider()
    }

    fun onAppForegrounded(
        isPinLockEnabled: Boolean,
        timeout: AutoLockTimeout
    ) {
        if (!isPinLockEnabled) {
            _isUnlocked.value = true
            lastBackgroundedAtMs = null
            return
        }

        val now = elapsedRealtimeProvider()
        if (now <= suppressNextBackgroundLockUntilMs) {
            suppressNextBackgroundLockUntilMs = 0L
            lastBackgroundedAtMs = null
            return
        }
        suppressNextBackgroundLockUntilMs = 0L

        val backgroundedAt = lastBackgroundedAtMs
        lastBackgroundedAtMs = null
        if (backgroundedAt == null || timeout == AutoLockTimeout.NEVER) return

        val elapsed = (now - backgroundedAt).coerceAtLeast(0L)
        if (elapsed >= timeout.delayMillis) {
            _isUnlocked.value = false
        }
    }
}
