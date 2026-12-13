package com.example

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.security.BiometricAuthHelper
import com.example.security.BiometricAvailability
import com.example.ui.components.PinLockScreen
import com.example.ui.navigation.MementoAppShell
import com.example.ui.navigation.MementoRoutes
import com.example.ui.theme.MementoTheme

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val appContainer = (application as MementoApplication).container

        setContent {
            val settings by appContainer.preferences.settingsFlow.collectAsStateWithLifecycle(
                initialValue = null
            )
            val isUnlocked by appContainer.appLockController.isUnlocked.collectAsStateWithLifecycle()
            var currentRoute by remember { mutableStateOf<String?>(null) }

            val currentSettings = settings
            if (currentSettings == null) {
                MementoTheme {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }
            } else {
                LaunchedEffect(currentSettings.isPinLockEnabled) {
                    appContainer.appLockController.onPinLockStateObserved(currentSettings.isPinLockEnabled)
                }

                val isLockedView = currentSettings.isPinLockEnabled && !isUnlocked
                val isSensitiveScreen = isLockedView ||
                    currentRoute == MementoRoutes.EVENT_DETAIL ||
                    currentRoute == MementoRoutes.EVENT_EDITOR ||
                    currentRoute == MementoRoutes.BACKUP_RESTORE ||
                    currentRoute == MementoRoutes.JOURNAL ||
                    currentRoute == MementoRoutes.CALENDAR ||
                    currentRoute == MementoRoutes.SEARCH

                val shouldUseFlagSecure = isLockedView ||
                    currentRoute == MementoRoutes.BACKUP_RESTORE ||
                    (currentSettings.isScreenPrivacyEnabled && isSensitiveScreen)

                DisposableEffect(shouldUseFlagSecure) {
                    if (shouldUseFlagSecure) {
                        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                    } else {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                    }
                    onDispose { }
                }

                val biometricAvailability = remember {
                    BiometricAuthHelper.checkAvailability(this@MainActivity)
                }

                MementoTheme(themeMode = currentSettings.themeMode) {
                    if (isLockedView) {
                        PinLockScreen(
                            pinLength = currentSettings.pinLength,
                            isBiometricAvailable = biometricAvailability == BiometricAvailability.AVAILABLE,
                            isBiometricEnabled = currentSettings.isBiometricEnabled,
                            onRequestBiometric = { onError ->
                                BiometricAuthHelper.authenticate(
                                    activity = this@MainActivity,
                                    onSuccess = { appContainer.appLockController.unlock() },
                                    onError = onError
                                )
                            },
                            onVerifyPin = { entered ->
                                appContainer.preferences.verifyAndUpgradePinIfNeeded(
                                    enteredPin = entered,
                                    settings = currentSettings
                                )
                            },
                            onUnlocked = { appContainer.appLockController.unlock() }
                        )
                    } else {
                        MementoAppShell(
                            appContainer = appContainer,
                            onRouteChanged = { route -> currentRoute = route },
                            onSuppressNextAutoLock = {
                                appContainer.appLockController.suppressNextAutoLockForSystemPicker()
                            },
                            onLockAppNow = { appContainer.appLockController.lockNow() }
                        )
                    }
                }
            }
        }
    }
}
