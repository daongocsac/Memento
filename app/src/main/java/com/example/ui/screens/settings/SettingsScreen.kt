package com.example.ui.screens.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhotoSizeSelectLarge
import androidx.compose.material.icons.rounded.ScreenshotMonitor
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.preferences.AutoLockTimeout
import com.example.data.preferences.BackupHistoryStatus
import com.example.security.BiometricAuthHelper
import com.example.security.BiometricAvailability
import com.example.ui.components.MementoBrandMark
import com.example.ui.theme.ThemeMode
import com.example.util.VietnameseDateTimeUtils

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onOpenCategoryManagement: () -> Unit,
    onOpenBackupRestore: () -> Unit,
    onOpenPublicationLibrary: () -> Unit = {},
    onLockAppNow: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val biometricAvailability = remember(context) {
        BiometricAuthHelper.checkAvailability(context)
    }

    val snackbarHostState = remember { SnackbarHostState() }

    var showThemeDialog by remember { mutableStateOf(false) }
    var showPinSetupDialog by remember { mutableStateOf(false) }
    var showAutoLockDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }

    LaunchedEffect(statusMessage) {
        statusMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = innerPadding.calculateTopPadding())
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp)
                    .align(Alignment.TopCenter),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 12.dp,
                    bottom = 100.dp
                ),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item(key = "settings_header") {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Cài đặt",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Tùy chỉnh giao diện, danh mục, sao lưu và bảo mật",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // 1. Dữ liệu & Sao lưu (Featured & effortless to find)
                item(key = "section_backup") {
                    SettingsGroupCard(title = "Dữ liệu & Sao lưu") {
                        val history = uiState.settings.backupHistory
                        val auto = uiState.settings.autoBackup
                        val autoSuffix = if (auto.isEnabled && auto.isReadyToRun) {
                            " • Tự động cuối tháng: Đang bật"
                        } else {
                            ""
                        }
                        val lastBackupText = when {
                            history.timestamp != null && history.status == BackupHistoryStatus.SUCCESS ->
                                "Lần cuối: ${VietnameseDateTimeUtils.formatInstantDateTime(history.timestamp)} • ${history.status.labelVi}$autoSuffix"
                            history.timestamp != null && history.status == BackupHistoryStatus.FAILURE ->
                                "Lần thử cuối thất bại: ${VietnameseDateTimeUtils.formatInstantDateTime(history.timestamp)}$autoSuffix"
                            auto.isEnabled && auto.isReadyToRun ->
                                "Tự động sao lưu cuối tháng đang bật (${auto.folderDisplayPath ?: "đã chọn thư mục"})"
                            else ->
                                "Sao lưu mã hóa AES-256, mở đọc không ghi đè & phục hồi"
                        }

                        SettingsActionRow(
                            icon = Icons.Rounded.Backup,
                            title = "Sao lưu & Phục hồi",
                            subtitle = lastBackupText,
                            onClick = onOpenBackupRestore,
                            highlightIcon = true,
                            testTag = "settings_backup_restore_row"
                        )

                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )

                        SettingsActionRow(
                            icon = Icons.Rounded.MenuBook,
                            title = "Tạp chí đã lưu",
                            subtitle = "Xem lại, chỉnh sửa và xuất PNG / JPEG / PDF các ấn phẩm đã thiết kế",
                            onClick = onOpenPublicationLibrary,
                            testTag = "settings_publication_library_row"
                        )
                    }
                }

                // 2. Giao diện & Danh mục
                item(key = "section_appearance_categories") {
                    SettingsGroupCard(title = "Hiển thị & Nội dung") {
                        SettingsActionRow(
                            icon = Icons.Rounded.Palette,
                            title = "Chế độ hiển thị",
                            subtitle = uiState.settings.themeMode.labelVi,
                            onClick = { showThemeDialog = true },
                            testTag = "settings_theme_row"
                        )

                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )

                        SettingsActionRow(
                            icon = Icons.Rounded.Category,
                            title = "Danh mục sự kiện",
                            subtitle = "${uiState.categories.size} danh mục hiện có",
                            onClick = onOpenCategoryManagement,
                            testTag = "settings_categories_row"
                        )

                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )

                        SettingsSwitchRow(
                            icon = Icons.Rounded.PhotoSizeSelectLarge,
                            title = "Tối ưu dung lượng ảnh đính kèm",
                            subtitle = if (uiState.settings.isPhotoOptimizationEnabled) {
                                "Tự động thu gọn (tối đa 1600px, mục tiêu ≤400KB JPEG), xoay đúng EXIF và đóng dấu Dansary"
                            } else {
                                "Giữ nguyên tệp ảnh gốc khi đính kèm sự kiện mới"
                            },
                            checked = uiState.settings.isPhotoOptimizationEnabled,
                            onCheckedChange = viewModel::setPhotoOptimizationEnabled,
                            testTag = "settings_photo_optimization_toggle_row"
                        )
                    }
                }

                // 3. Bảo mật & Quyền riêng tư
                item(key = "section_security") {
                    SettingsGroupCard(title = "Bảo mật & Quyền riêng tư") {
                        SettingsSwitchRow(
                            icon = Icons.Rounded.Lock,
                            title = "Khóa ứng dụng bằng mã PIN",
                            subtitle = if (uiState.settings.isPinLockEnabled) {
                                "Đang bật (mã PIN ${uiState.settings.pinLength} chữ số • Android Keystore)"
                            } else {
                                "Bảo vệ nhật ký bằng mã PIN 4 hoặc 6 chữ số"
                            },
                            checked = uiState.settings.isPinLockEnabled,
                            onCheckedChange = { enabled ->
                                if (enabled) {
                                    showPinSetupDialog = true
                                } else {
                                    viewModel.disablePinLock()
                                }
                            },
                            testTag = "settings_pin_toggle_row"
                        )

                        if (uiState.settings.isPinLockEnabled) {
                            HorizontalDivider(
                                thickness = 0.5.dp,
                                color = MaterialTheme.colorScheme.outlineVariant,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )

                            val bioAvailable = biometricAvailability == BiometricAvailability.AVAILABLE
                            SettingsSwitchRow(
                                icon = Icons.Rounded.Fingerprint,
                                title = "Mở khóa bằng sinh trắc học",
                                subtitle = when {
                                    !bioAvailable -> biometricAvailability.statusMessageVi
                                    uiState.settings.isBiometricEnabled -> "Đang bật (vân tay / khuôn mặt)"
                                    else -> "Sử dụng vân tay hoặc khuôn mặt cùng mã PIN"
                                },
                                checked = bioAvailable && uiState.settings.isBiometricEnabled,
                                enabled = bioAvailable,
                                onCheckedChange = { enabled ->
                                    if (bioAvailable) {
                                        viewModel.setBiometricEnabled(enabled)
                                    }
                                },
                                testTag = "settings_biometric_toggle_row"
                            )

                            HorizontalDivider(
                                thickness = 0.5.dp,
                                color = MaterialTheme.colorScheme.outlineVariant,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )

                            SettingsActionRow(
                                icon = Icons.Rounded.Timer,
                                title = "Tự động khóa khi rời ứng dụng",
                                subtitle = uiState.settings.autoLockTimeout.labelVi,
                                onClick = { showAutoLockDialog = true },
                                testTag = "settings_autolock_row"
                            )

                            HorizontalDivider(
                                thickness = 0.5.dp,
                                color = MaterialTheme.colorScheme.outlineVariant,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )

                            SettingsActionRow(
                                icon = Icons.Rounded.Shield,
                                title = "Đổi mã PIN",
                                subtitle = "Thiết lập lại mã PIN 4 hoặc 6 chữ số",
                                onClick = { showPinSetupDialog = true },
                                testTag = "settings_change_pin_row"
                            )

                            HorizontalDivider(
                                thickness = 0.5.dp,
                                color = MaterialTheme.colorScheme.outlineVariant,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )

                            SettingsActionRow(
                                icon = Icons.Rounded.Lock,
                                title = "Khóa nhật ký ngay",
                                subtitle = "Yêu cầu xác thực lại ngay bây giờ",
                                onClick = onLockAppNow,
                                testTag = "settings_lock_now_row"
                            )
                        }

                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )

                        SettingsSwitchRow(
                            icon = Icons.Rounded.ScreenshotMonitor,
                            title = "Bảo vệ màn hình (chống chụp ảnh)",
                            subtitle = if (uiState.settings.isScreenPrivacyEnabled) {
                                "Đang chặn chụp ảnh & quay màn hình trên các trang nhạy cảm"
                            } else {
                                "Chỉ chặn trên màn hình khóa PIN và mật khẩu sao lưu"
                            },
                            checked = uiState.settings.isScreenPrivacyEnabled,
                            onCheckedChange = viewModel::setScreenPrivacyEnabled,
                            testTag = "settings_screen_privacy_toggle_row"
                        )
                    }

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp),
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Text(
                            text = "Lưu ý: Mã PIN mở ứng dụng khác hoàn toàn với Mật khẩu sao lưu Google Drive. Mọi dữ liệu nhật ký được lưu riêng tư trong bộ nhớ ứng dụng, không ghi nhật ký nội dung và không gửi dữ liệu phân tích.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }

                // 4. Giới thiệu ứng dụng
                item(key = "section_about") {
                    SettingsGroupCard(title = "Giới thiệu ứng dụng") {
                        SettingsActionRow(
                            icon = Icons.Rounded.Info,
                            title = "DANSARY — Every moment has a story",
                            subtitle = "Phiên bản 1.1.0 • Hoạt động 100% ngoại tuyến",
                            onClick = { showAboutDialog = true },
                            testTag = "settings_about_row"
                        )
                    }
                }
            }
        }
    }

    if (showThemeDialog) {
        AlertDialog(
            onDismissRequest = { showThemeDialog = false },
            title = {
                Text(
                    text = "Chọn giao diện",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clickable {
                                    viewModel.setThemeMode(mode)
                                    showThemeDialog = false
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            RadioButton(
                                selected = uiState.settings.themeMode == mode,
                                onClick = {
                                    viewModel.setThemeMode(mode)
                                    showThemeDialog = false
                                }
                            )
                            Text(
                                text = mode.labelVi,
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showThemeDialog = false }) {
                    Text(stringResource(R.string.action_close))
                }
            }
        )
    }

    if (showPinSetupDialog) {
        PinSetupDialog(
            initialLength = uiState.settings.pinLength,
            onDismiss = { showPinSetupDialog = false },
            onSavePin = { pin ->
                viewModel.setPinCode(pin)
                showPinSetupDialog = false
            }
        )
    }

    if (showAutoLockDialog) {
        AlertDialog(
            onDismissRequest = { showAutoLockDialog = false },
            title = {
                Text(
                    text = "Tự động khóa sau khi rời ứng dụng",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    AutoLockTimeout.entries.forEach { option ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clickable {
                                    viewModel.setAutoLockTimeout(option)
                                    showAutoLockDialog = false
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            RadioButton(
                                selected = uiState.settings.autoLockTimeout == option,
                                onClick = {
                                    viewModel.setAutoLockTimeout(option)
                                    showAutoLockDialog = false
                                }
                            )
                            Text(
                                text = option.labelVi,
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAutoLockDialog = false }) {
                    Text(stringResource(R.string.action_close))
                }
            }
        )
    }

    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    MementoBrandMark()
                    Column {
                        Text(
                            text = "DANSARY",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Every moment has a story",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "DANSARY là không gian riêng tư giúp bạn lưu giữ các sự kiện quan trọng trong công việc, gia đình, học tập và cuộc sống hàng ngày.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "• Hoạt động 100% ngoại tuyến",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "• Dữ liệu SQLite và ảnh lưu cục bộ trên máy",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "• Đang lưu: ${uiState.totalEventsCount} sự kiện, ${uiState.categories.size} danh mục",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAboutDialog = false }) {
                    Text(stringResource(R.string.action_close))
                }
            }
        )
    }
}

@Composable
private fun SettingsGroupCard(
    title: String,
    content: @Composable () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 4.dp)
        )
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column {
                content()
            }
        }
    }
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    highlightIcon: Boolean = false,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = if (highlightIcon) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.secondaryContainer
            },
            modifier = Modifier.size(42.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (highlightIcon) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SettingsSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .minimumInteractiveComponentSize()
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.secondaryContainer,
            modifier = Modifier.size(42.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange
        )
    }
}

@Composable
private fun PinSetupDialog(
    initialLength: Int,
    onDismiss: () -> Unit,
    onSavePin: (String) -> Unit
) {
    var selectedLength by remember { mutableIntStateOf(if (initialLength == 6) 6 else 4) }
    var pin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Thiết lập mã PIN",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Chọn độ dài mã PIN",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Medium
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf(4, 6).forEach { length ->
                        FilterChip(
                            selected = selectedLength == length,
                            onClick = {
                                selectedLength = length
                                pin = pin.take(length)
                                confirmPin = confirmPin.take(length)
                                error = null
                            },
                            label = { Text("$length chữ số") },
                            modifier = Modifier.testTag("pin_length_${length}_chip")
                        )
                    }
                }
                OutlinedTextField(
                    value = pin,
                    onValueChange = { input ->
                        if (input.length <= selectedLength && input.all { it.isDigit() }) {
                            pin = input
                            error = null
                        }
                    },
                    label = { Text("Mã PIN mới ($selectedLength số)") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pin_setup_input")
                )
                OutlinedTextField(
                    value = confirmPin,
                    onValueChange = { input ->
                        if (input.length <= selectedLength && input.all { it.isDigit() }) {
                            confirmPin = input
                            error = null
                        }
                    },
                    label = { Text("Nhập lại mã PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pin_setup_confirm_input")
                )
                Text(
                    text = "Mã PIN được bảo vệ bằng khóa trong Android Keystore và khác với mật khẩu sao lưu Google Drive.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (error != null) {
                    Text(
                        text = error!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    when {
                        pin.length != selectedLength ->
                            error = "Vui lòng nhập đủ $selectedLength chữ số"
                        pin != confirmPin ->
                            error = "Mã PIN xác nhận không khớp"
                        else -> onSavePin(pin)
                    }
                },
                modifier = Modifier.testTag("pin_setup_save_button")
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}
