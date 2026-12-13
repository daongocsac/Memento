package com.example.ui.screens.backup

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.preferences.BackupHistoryStatus
import com.example.data.storage.BackupArchiveNaming
import com.example.data.storage.BackupFileInspection
import com.example.data.storage.RestorePreviewSummary
import com.example.util.VietnameseDateTimeUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupRestoreScreen(
    viewModel: BackupRestoreViewModel,
    onSuppressNextAutoLock: () -> Unit = {},
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    var backupPassword by remember { mutableStateOf("") }
    var confirmBackupPassword by remember { mutableStateOf("") }
    var showBackupPasswords by remember { mutableStateOf(false) }
    var passwordFieldError by remember { mutableStateOf<String?>(null) }

    val createBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(BackupArchiveNaming.MIME_TYPE_BACKUP)
    ) { destUri ->
        if (destUri != null) {
            backupPassword = ""
            confirmBackupPassword = ""
            passwordFieldError = null
            viewModel.consumePendingBackupPasswordAndStartBackup(destUri)
        } else {
            viewModel.clearPendingBackupPassword()
        }
    }

    val openBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { sourceUri ->
        if (sourceUri != null) {
            viewModel.onBackupFileSelectedForRestore(sourceUri)
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Sao lưu & Phục hồi",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("backup_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.action_back)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp)
                    .align(Alignment.TopCenter),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Progress Card
                if (uiState.isBusy && uiState.progressMessage != null) {
                    item(key = "progress_card") {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.large,
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = uiState.progressMessage!!,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                LinearProgressIndicator(
                                    progress = { uiState.progressFraction ?: 0.5f },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }

                // Result / Error Banner
                uiState.resultBanner?.let { banner ->
                    item(key = "result_banner") {
                        val containerColor = if (banner.isError) {
                            MaterialTheme.colorScheme.errorContainer
                        } else {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                        }
                        val contentColor = if (banner.isError) {
                            MaterialTheme.colorScheme.onErrorContainer
                        } else {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        }
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("backup_result_banner"),
                            shape = MaterialTheme.shapes.large,
                            color = containerColor
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    imageVector = if (banner.isError) {
                                        Icons.Rounded.ErrorOutline
                                    } else {
                                        Icons.Rounded.CheckCircle
                                    },
                                    contentDescription = null,
                                    tint = contentColor
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = banner.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = contentColor
                                    )
                                    Text(
                                        text = banner.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = contentColor
                                    )
                                }
                                TextButton(onClick = { viewModel.clearResultBanner() }) {
                                    Text(stringResource(R.string.action_close), color = contentColor)
                                }
                            }
                        }
                    }
                }

                // Local Data Summary Pill
                item(key = "local_summary") {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LocalStatItem(
                                label = "Sự kiện",
                                value = uiState.localEventCount.toString(),
                                modifier = Modifier.weight(1f)
                            )
                            LocalStatItem(
                                label = "Danh mục",
                                value = uiState.localCategoryCount.toString(),
                                modifier = Modifier.weight(1f)
                            )
                            LocalStatItem(
                                label = "Ảnh lưu trữ",
                                value = uiState.localPhotoCount.toString(),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // 1. Lần sao lưu gần nhất
                item(key = "last_backup_card") {
                    LastBackupHistoryCard(uiState = uiState)
                }

                // 2. Mật khẩu sao lưu & Sao lưu lên Google Drive
                item(key = "backup_action_card") {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.Lock,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                Column {
                                    Text(
                                        text = "Mật khẩu sao lưu",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "Mã hóa AES-256-GCM • Khôi phục được trên máy khác",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Text(
                                text = "Tạo mật khẩu để mã hóa toàn bộ cơ sở dữ liệu SQLite và ảnh đính kèm. Mật khẩu KHÔNG được lưu trên thiết bị; hãy ghi nhớ để dùng khi phục hồi trên điện thoại mới.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            OutlinedTextField(
                                value = backupPassword,
                                onValueChange = {
                                    backupPassword = it
                                    passwordFieldError = null
                                },
                                label = { Text("Mật khẩu sao lưu (tối thiểu 6 ký tự)") },
                                singleLine = true,
                                enabled = !uiState.isBusy,
                                visualTransformation = if (showBackupPasswords) {
                                    VisualTransformation.None
                                } else {
                                    PasswordVisualTransformation()
                                },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                trailingIcon = {
                                    IconButton(onClick = { showBackupPasswords = !showBackupPasswords }) {
                                        Icon(
                                            imageVector = if (showBackupPasswords) {
                                                Icons.Rounded.VisibilityOff
                                            } else {
                                                Icons.Rounded.Visibility
                                            },
                                            contentDescription = if (showBackupPasswords) {
                                                "Ẩn mật khẩu"
                                            } else {
                                                "Hiện mật khẩu"
                                            }
                                        )
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("backup_password_input")
                            )

                            OutlinedTextField(
                                value = confirmBackupPassword,
                                onValueChange = {
                                    confirmBackupPassword = it
                                    passwordFieldError = null
                                },
                                label = { Text("Xác nhận mật khẩu sao lưu") },
                                singleLine = true,
                                enabled = !uiState.isBusy,
                                visualTransformation = if (showBackupPasswords) {
                                    VisualTransformation.None
                                } else {
                                    PasswordVisualTransformation()
                                },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("backup_confirm_password_input")
                            )

                            AnimatedVisibility(visible = backupPassword.isNotEmpty()) {
                                val (strengthText, strengthColor) = evaluatePasswordStrength(backupPassword)
                                Text(
                                    text = "Độ mạnh mật khẩu: $strengthText",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = strengthColor,
                                    fontWeight = FontWeight.Medium
                                )
                            }

                            if (passwordFieldError != null) {
                                Text(
                                    text = passwordFieldError!!,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.WarningAmber,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Cảnh báo quan trọng: Mật khẩu sao lưu KHÁC với mã PIN mở ứng dụng. Nếu bạn làm mất hoặc quên mật khẩu này, bạn sẽ vĩnh viễn KHÔNG thể mở lại các bản sao lưu đã mã hóa.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.FolderOpen,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Khi chọn vị trí lưu, hãy chọn Google Drive và thư mục \"${BackupArchiveNaming.SUGGESTED_DRIVE_FOLDER}\".",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Button(
                                onClick = {
                                    when {
                                        backupPassword.length < 6 -> {
                                            passwordFieldError = "Mật khẩu sao lưu phải có ít nhất 6 ký tự."
                                        }
                                        backupPassword != confirmBackupPassword -> {
                                            passwordFieldError = "Mật khẩu xác nhận không khớp."
                                        }
                                        else -> {
                                            passwordFieldError = null
                                            viewModel.stageBackupPasswordForPicker(backupPassword)
                                            onSuppressNextAutoLock()
                                            try {
                                                createBackupLauncher.launch(
                                                    BackupArchiveNaming.suggestBackupFileName()
                                                )
                                            } catch (_: ActivityNotFoundException) {
                                                viewModel.clearPendingBackupPassword()
                                                viewModel.showErrorBanner(
                                                    title = "Không mở được trình chọn tệp",
                                                    message = "Thiết bị không có trình quản lý tệp SAF khả dụng để lưu bản sao lưu."
                                                )
                                            }
                                        }
                                    }
                                },
                                enabled = !uiState.isBusy,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("backup_to_drive_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CloudUpload,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.size(8.dp))
                                Text(
                                    text = "Sao lưu lên Google Drive",
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }

                // 3. Phục hồi từ Google Drive
                item(key = "restore_action_card") {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.CloudDownload,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                Column {
                                    Text(
                                        text = "Phục hồi từ Google Drive",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "Chọn tệp .memento để giải mã và kiểm tra trước khi thay thế",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Text(
                                text = "Ứng dụng sẽ kiểm tra định dạng tệp, xác thực chữ ký AES-GCM, kiểm tra toàn vẹn SHA-256, đối chiếu cơ sở dữ liệu SQLite và toàn bộ ảnh đính kèm trước khi hỏi xác nhận thay thế dữ liệu hiện tại.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            OutlinedButton(
                                onClick = {
                                    onSuppressNextAutoLock()
                                    try {
                                        openBackupLauncher.launch(BackupArchiveNaming.RESTORE_MIME_TYPES)
                                    } catch (_: ActivityNotFoundException) {
                                        viewModel.showErrorBanner(
                                            title = "Không mở được trình chọn tệp",
                                            message = "Thiết bị không có trình quản lý tệp SAF khả dụng để chọn tệp sao lưu."
                                        )
                                    }
                                },
                                enabled = !uiState.isBusy,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("restore_from_drive_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CloudDownload,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.size(8.dp))
                                Text(
                                    text = "Phục hồi từ Google Drive",
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }

                // 4. Architecture Privacy Note
                item(key = "privacy_note") {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Security,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "MEMENTO lưu toàn bộ nhật ký và ảnh ngoại tuyến trên máy. Google Drive chỉ được truy cập thủ công qua trình chọn tệp hệ thống (SAF), không đồng bộ ngầm và không lưu mật khẩu.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                item(key = "bottom_spacer") {
                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
        }
    }

    // Dialog 1: Enter backup password to decrypt & verify archive
    uiState.pendingRestoreInspection?.let { inspection ->
        RestorePasswordDialog(
            inspection = inspection,
            isBusy = uiState.isBusy,
            errorText = uiState.restorePasswordError,
            onDismiss = { if (!uiState.isBusy) viewModel.onCancelPasswordPrompt() },
            onConfirm = { pwd -> viewModel.onDecryptWithPassword(pwd) }
        )
    }

    // Dialog 2: Restore Summary & Confirmation before replacing local data
    uiState.preparedRestore?.let { prepared ->
        RestoreSummaryConfirmDialog(
            summary = prepared.summary,
            onDismiss = { viewModel.onCancelPreparedRestore() },
            onConfirmReplace = { viewModel.onConfirmReplaceData() }
        )
    }
}

@Composable
private fun LocalStatItem(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun LastBackupHistoryCard(uiState: BackupRestoreUiState) {
    val history = uiState.history
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("last_backup_card"),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.History,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Lần sao lưu gần nhất",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = history.status.labelVi,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = when (history.status) {
                            BackupHistoryStatus.SUCCESS -> MaterialTheme.colorScheme.primary
                            BackupHistoryStatus.FAILURE -> MaterialTheme.colorScheme.error
                            BackupHistoryStatus.NONE -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }

            if (history.timestamp != null) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                HistoryInfoRow(
                    label = "Thời gian",
                    value = VietnameseDateTimeUtils.formatInstantDateTime(history.timestamp)
                )
                history.fileName?.let { name ->
                    HistoryInfoRow(label = "Tên tệp", value = name)
                }
                if (history.fileSizeBytes != null && history.fileSizeBytes > 0L) {
                    HistoryInfoRow(
                        label = "Dung lượng",
                        value = BackupArchiveNaming.formatFileSizeVi(history.fileSizeBytes)
                    )
                }
                history.message?.let { msg ->
                    HistoryInfoRow(label = "Chi tiết", value = msg)
                }
            } else {
                Text(
                    text = "Bạn chưa tạo bản sao lưu thủ công nào trên thiết bị này.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun HistoryInfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.widthIn(min = 84.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun RestorePasswordDialog(
    inspection: BackupFileInspection,
    isBusy: Boolean,
    errorText: String?,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var password by remember(inspection.sourceUri) { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Nhập mật khẩu sao lưu",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Tệp: ${inspection.fileName} (${BackupArchiveNaming.formatFileSizeVi(inspection.fileSizeBytes)})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Mật khẩu giải mã") },
                    singleLine = true,
                    enabled = !isBusy,
                    visualTransformation = if (showPassword) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(
                                imageVector = if (showPassword) {
                                    Icons.Rounded.VisibilityOff
                                } else {
                                    Icons.Rounded.Visibility
                                },
                                contentDescription = if (showPassword) "Ẩn mật khẩu" else "Hiện mật khẩu"
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("restore_password_dialog_input")
                )
                if (isBusy) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                if (errorText != null) {
                    Text(
                        text = errorText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(password) },
                enabled = !isBusy && password.isNotEmpty(),
                modifier = Modifier.testTag("restore_password_confirm_button")
            ) {
                Text("Giải mã & Kiểm tra")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isBusy) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@Composable
private fun RestoreSummaryConfirmDialog(
    summary: RestorePreviewSummary,
    onDismiss: () -> Unit,
    onConfirmReplace: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.WarningAmber,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = "Xác nhận phục hồi dữ liệu",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Bản sao lưu đã vượt qua kiểm tra giải mã AES-GCM và toàn vẹn dữ liệu:",
                    style = MaterialTheme.typography.bodySmall
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        HistoryInfoRow(
                            label = "Ngày sao lưu",
                            value = VietnameseDateTimeUtils.formatInstantDateTime(summary.backupCreatedAt)
                        )
                        HistoryInfoRow(
                            label = "Lược đồ dữ liệu",
                            value = "Phiên bản ${summary.dbSchemaVersion} (Gói v${summary.archiveVersion})"
                        )
                        HistoryInfoRow(label = "Số sự kiện", value = "${summary.eventCount}")
                        HistoryInfoRow(label = "Số danh mục", value = "${summary.categoryCount}")
                        HistoryInfoRow(label = "Số ảnh đính kèm", value = "${summary.photoCount}")
                    }
                }
                Text(
                    text = "Toàn bộ sự kiện, danh mục và ảnh hiện tại trên thiết bị sẽ được thay thế bằng bản sao lưu này. Bản sao dự phòng tạm thời sẽ được tạo tự động để khôi phục nếu có sự cố.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirmReplace,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary
                ),
                modifier = Modifier.testTag("confirm_replace_restore_button")
            ) {
                Text("Xác nhận phục hồi")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@Composable
private fun evaluatePasswordStrength(password: String): Pair<String, androidx.compose.ui.graphics.Color> {
    var score = 0
    if (password.length >= 8) score++
    if (password.length >= 12) score++
    if (password.any { it.isDigit() }) score++
    if (password.any { it.isUpperCase() } && password.any { it.isLowerCase() }) score++
    if (password.any { !it.isLetterOrDigit() }) score++

    return when {
        password.length < 6 || score <= 1 -> "Yếu" to MaterialTheme.colorScheme.error
        score <= 3 -> "Trung bình" to MaterialTheme.colorScheme.tertiary
        else -> "Mạnh" to MaterialTheme.colorScheme.primary
    }
}
