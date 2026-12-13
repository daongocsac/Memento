package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavyPrimary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun PinLockScreen(
    pinLength: Int,
    isBiometricAvailable: Boolean,
    isBiometricEnabled: Boolean,
    onRequestBiometric: ((onFailureMessage: (String?) -> Unit) -> Unit)?,
    onVerifyPin: suspend (String) -> Boolean,
    onUnlocked: () -> Unit
) {
    val effectiveLength = if (pinLength == 6) 6 else 4
    var enteredPin by remember(effectiveLength) { mutableStateOf("") }
    var isVerifying by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var failedAttempts by remember { mutableIntStateOf(0) }
    var lockCountdownSec by remember { mutableIntStateOf(0) }
    var hasAutoTriggeredBiometric by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(isBiometricAvailable, isBiometricEnabled) {
        if (isBiometricAvailable && isBiometricEnabled && !hasAutoTriggeredBiometric && onRequestBiometric != null) {
            hasAutoTriggeredBiometric = true
            onRequestBiometric { msg ->
                if (!msg.isNullOrBlank()) {
                    errorMessage = msg
                }
            }
        }
    }

    LaunchedEffect(lockCountdownSec) {
        if (lockCountdownSec > 0) {
            delay(1_000L)
            lockCountdownSec -= 1
            if (lockCountdownSec == 0) {
                errorMessage = null
            }
        }
    }

    fun appendDigit(digit: String) {
        if (isVerifying || lockCountdownSec > 0 || enteredPin.length >= effectiveLength) return
        errorMessage = null
        val updated = enteredPin + digit
        enteredPin = updated
        if (updated.length == effectiveLength) {
            isVerifying = true
            scope.launch {
                val ok = onVerifyPin(updated)
                isVerifying = false
                if (ok) {
                    failedAttempts = 0
                    enteredPin = ""
                    onUnlocked()
                } else {
                    failedAttempts += 1
                    enteredPin = ""
                    if (failedAttempts >= 5) {
                        lockCountdownSec = 15
                        errorMessage = "Nhập sai quá 5 lần. Vui lòng đợi 15 giây"
                    } else {
                        errorMessage = "Mã PIN không đúng, vui lòng thử lại"
                    }
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(NavyPrimary, NavyDeep)
                )
            )
            .systemBarsPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = Color.White.copy(alpha = 0.14f),
                modifier = Modifier.size(64.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = "Khóa bảo mật MEMENTO",
                        tint = Color.White,
                        modifier = Modifier.size(30.dp)
                    )
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "MEMENTO",
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Nhập mã PIN $effectiveLength chữ số để mở nhật ký",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.82f),
                    textAlign = TextAlign.Center
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(if (effectiveLength == 6) 12.dp else 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(effectiveLength) { index ->
                    val filled = index < enteredPin.length
                    Box(
                        modifier = Modifier
                            .size(if (effectiveLength == 6) 14.dp else 16.dp)
                            .clip(CircleShape)
                            .background(if (filled) Color(0xFF90CAF9) else Color.Transparent)
                            .border(2.dp, Color.White.copy(alpha = 0.7f), CircleShape)
                    )
                }
            }

            val statusText = when {
                lockCountdownSec > 0 -> "Tạm khóa nhập mã PIN: còn ${lockCountdownSec}s"
                isVerifying -> "Đang xác thực mã PIN..."
                errorMessage != null -> errorMessage
                else -> null
            }

            if (statusText != null) {
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isVerifying) Color(0xFFBBDEFB) else Color(0xFFFFB4AB),
                    textAlign = TextAlign.Center
                )
            } else {
                Spacer(modifier = Modifier.height(16.dp))
            }

            val rows = listOf(
                listOf("1", "2", "3"),
                listOf("4", "5", "6"),
                listOf("7", "8", "9"),
                listOf(if (isBiometricAvailable && isBiometricEnabled) "BIO" else "", "0", "DEL")
            )

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                rows.forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                        row.forEach { key ->
                            when (key) {
                                "" -> Spacer(modifier = Modifier.size(70.dp))
                                "BIO" -> {
                                    Surface(
                                        modifier = Modifier
                                            .size(70.dp)
                                            .clip(CircleShape)
                                            .clickable(enabled = !isVerifying && onRequestBiometric != null) {
                                                onRequestBiometric?.invoke { msg ->
                                                    if (!msg.isNullOrBlank()) {
                                                        errorMessage = msg
                                                    }
                                                }
                                            }
                                            .testTag("pin_biometric_button"),
                                        shape = CircleShape,
                                        color = Color.White.copy(alpha = 0.16f)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Rounded.Fingerprint,
                                                contentDescription = "Mở khóa bằng sinh trắc học",
                                                tint = Color(0xFF90CAF9),
                                                modifier = Modifier.size(30.dp)
                                            )
                                        }
                                    }
                                }
                                "DEL" -> {
                                    Box(
                                        modifier = Modifier
                                            .size(70.dp)
                                            .clip(CircleShape)
                                            .clickable(enabled = !isVerifying && lockCountdownSec == 0) {
                                                if (enteredPin.isNotEmpty()) {
                                                    enteredPin = enteredPin.dropLast(1)
                                                    errorMessage = null
                                                }
                                            }
                                            .testTag("pin_backspace_button"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.Backspace,
                                            contentDescription = "Xóa một số",
                                            tint = Color.White,
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }
                                }
                                else -> {
                                    Surface(
                                        modifier = Modifier
                                            .size(70.dp)
                                            .clip(CircleShape)
                                            .clickable(enabled = !isVerifying && lockCountdownSec == 0) {
                                                appendDigit(key)
                                            }
                                            .testTag("pin_key_$key"),
                                        shape = CircleShape,
                                        color = Color.White.copy(alpha = 0.12f)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = key,
                                                style = MaterialTheme.typography.headlineSmall,
                                                color = Color.White,
                                                fontWeight = FontWeight.Medium
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (isBiometricAvailable && isBiometricEnabled && onRequestBiometric != null) {
                OutlinedButton(
                    onClick = {
                        onRequestBiometric { msg ->
                            if (!msg.isNullOrBlank()) {
                                errorMessage = msg
                            }
                        }
                    },
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
                    modifier = Modifier.testTag("pin_biometric_prompt_chip")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Fingerprint,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Mở khóa bằng sinh trắc học")
                }
            }
        }
    }
}
