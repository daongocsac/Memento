package com.example.ui.screens.backup

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.rounded.AutoMode
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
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
    val context = LocalContext.current

    var backupPassword by remember { mutableStateOf("") }
    var confirmBackupPassword by remember { mutableStateOf("") }
    var showBackupPasswords by remember { mutableStateOf(false) }
    var passwordFieldError by remember { mutableStateOf<String?>(null) }
    var showAutoBackupPasswordDialog by remember { mutableStateOf(false) }
    var showClearAutoBackupConfirm by remember { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        viewModel.onToggleAutoBackup(true)
    }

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

    val openReadOnlyArchiveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { sourceUri ->
        if (sourceUri != null) {
            viewModel.onBackupFileSelectedForReadOnly(sourceUri)
        }
    }

    val openAutoBackupFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) {
            viewModel.onAutoBackupFolderSelected(treeUri)
        }
    }

    uiState.readOnlyArchive?.let { activeArchive ->
        BackupArchiveReaderScreen(
            archive = activeArchive,
            onSuppressNextAutoLock = onSuppressNextAutoLock,
            onCloseArchive = viewModel::onCloseReadOnlyArchive,
            modifier = modifier
        )
        return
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

                // 2. Tự động sao lưu hàng tháng (ngày cuối tháng)
                item(key = "monthly_auto_backup_card") {
                    MonthlyAutoBackupCard(
                        uiState = uiState,
                        onToggleEnabled = { enable ->
                            if (enable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                val hasNotifPerm = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.POST_NOTIFICATIONS
                                ) == PackageManager.PERMISSION_GRANTED
                                if (!hasNotifPerm && uiState.autoBackup.isReadyToRun) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    return@MonthlyAutoBackupCard
                                }
                            }
                            viewModel.onToggleAutoBackup(enable)
                        },
                        onPickFolderClick = {
                            onSuppressNextAutoLock()
                            try {
                                val initialUri = uiState.autoBackup.treeUriString?.let {
                                    runCatching { Uri.parse(it) }.getOrNull()
                                }
                                openAutoBackupFolderLauncher.launch(initialUri)
                            } catch (_: ActivityNotFoundException) {
                                viewModel.showErrorBanner(
                                    title = "Không mở được trình chọn thư mục",
                                    message = "Thiết bị không có trình quản lý tệp SAF khả dụng để chọn thư mục."
                                )
                            }
                        },
                        onSaveSubfolder = { path -> viewModel.onSaveAutoBackupSubfolder(path) },
                        onOpenPasswordDialog = { showAutoBackupPasswordDialog = true },
                        onToggleRequireNetwork = viewModel::onToggleAutoBackupRequireNetwork,
                        onRunAutoBackupNow = viewModel::onRunAutoBackupNow,
                        onRequestClearConfig = { showClearAutoBackupConfirm = true }
                    )
                }

                // 3. Mật khẩu sao lưu & Sao lưu thủ công lên Google Drive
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

                // 2b. Mở đọc bản sao lưu (Chế độ chỉ đọc - Không ghi đè)
                item(key = "readonly_archive_card") {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
                        )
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
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f),
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.AutoStories,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                Column {
                                    Text(
                                        text = "Mở đọc bản sao lưu (Không ghi đè)",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "Xem nhật ký cũ và lưu ảnh mà không mất dữ liệu hiện tại",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }

                            Text(
                                text = "Chọn bất kỳ tệp .memento nào (ví dụ bản lưu của các năm trước) để đọc lại bài viết, tìm kiếm từ khóa và tải ảnh về máy ở chế độ chỉ đọc an toàn. Nhật ký hiện tại trên máy vẫn giữ nguyên vẹn.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            FilledTonalButton(
                                onClick = {
                                    onSuppressNextAutoLock()
                                    try {
                                        openReadOnlyArchiveLauncher.launch(BackupArchiveNaming.RESTORE_MIME_TYPES)
                                    } catch (_: ActivityNotFoundException) {
                                        viewModel.showErrorBanner(
                                            title = "Không mở được trình chọn tệp",
                                            message = "Thiết bị không có trình quản lý tệp SAF khả dụng để mở bản sao lưu."
                                        )
                                    }
                                },
                                enabled = !uiState.isBusy,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("open_readonly_archive_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoStories,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.size(8.dp))
                                Text(
                                    text = "Mở đọc tệp .memento (Chỉ đọc)",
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
                                text = "MEMENTO lưu toàn bộ nhật ký và ảnh ngoại tuyến trên máy. Quyền truy cập thư mục Google Drive, MEGA hoặc bộ nhớ chỉ được cấp thông qua trình chọn tệp hệ thống (SAF); khi bật sao lưu tự động, mật khẩu mã hóa được bảo vệ riêng trong Android Keystore.",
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

    if (showAutoBackupPasswordDialog) {
        AutoBackupPasswordDialog(
            hasExistingPassword = uiState.autoBackup.hasStoredPassword,
            onDismiss = { showAutoBackupPasswordDialog = false },
            onConfirm = { password ->
                showAutoBackupPasswordDialog = false
                viewModel.onSaveAutoBackupPassword(password)
            }
        )
    }

    if (showClearAutoBackupConfirm) {
        AlertDialog(
            onDismissRequest = { showClearAutoBackupConfirm = false },
            title = { Text("Xóa cấu hình tự động sao lưu?") },
            text = {
                Text(
                    "Lịch sao lưu vào ngày cuối tháng sẽ bị hủy, đường dẫn thư mục đã chọn và mật khẩu lưu trong Android Keystore sẽ bị xóa. Các tệp .memento đã tạo trước đó vẫn được giữ nguyên."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearAutoBackupConfirm = false
                        viewModel.onClearAutoBackupConfig()
                    }
                ) {
                    Text("Xóa cấu hình", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearAutoBackupConfirm = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    // Dialog 1: Enter backup password to decrypt & verify archive
    uiState.pendingRestoreInspection?.let { inspection ->
        RestorePasswordDialog(
            inspection = inspection,
            openPurpose = uiState.openPurpose,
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
            onOpenReadOnly = { viewModel.onSwitchPreparedToReadOnly() },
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
    openPurpose: BackupOpenPurpose,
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
                text = if (openPurpose == BackupOpenPurpose.READ_ONLY_ARCHIVE) {
                    "Mở đọc bản sao lưu"
                } else {
                    "Nhập mật khẩu sao lưu"
                },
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
                if (openPurpose == BackupOpenPurpose.READ_ONLY_ARCHIVE) {
                    Text(
                        text = "Chế độ chỉ đọc: dữ liệu nhật ký hiện tại trên máy sẽ KHÔNG bị thay đổi.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Medium
                    )
                }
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
                Text(
                    if (openPurpose == BackupOpenPurpose.READ_ONLY_ARCHIVE) {
                        "Giải mã & Mở đọc"
                    } else {
                        "Giải mã & Kiểm tra"
                    }
                )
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
    onOpenReadOnly: () -> Unit,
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
                OutlinedButton(
                    onClick = onOpenReadOnly,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("switch_to_readonly_archive_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoStories,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text("Chỉ mở đọc (Không ghi đè)")
                }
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

@Composable
private fun MonthlyAutoBackupCard(
    uiState: BackupRestoreUiState,
    onToggleEnabled: (Boolean) -> Unit,
    onPickFolderClick: () -> Unit,
    onSaveSubfolder: (String) -> String?,
    onOpenPasswordDialog: () -> Unit,
    onToggleRequireNetwork: (Boolean) -> Unit,
    onRunAutoBackupNow: () -> Unit,
    onRequestClearConfig: () -> Unit
) {
    val auto = uiState.autoBackup
    var subfolderDraft by remember(auto.subfolderPath) { mutableStateOf(auto.subfolderPath) }
    var subfolderError by remember { mutableStateOf<String?>(null) }
    val hasUnsavedSubfolder = subfolderDraft.trim() != auto.subfolderPath

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("monthly_auto_backup_card"),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (auto.isEnabled) 1.25.dp else 1.dp,
            color = if (auto.isEnabled) {
                MaterialTheme.colorScheme.tertiary.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.75f),
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.AutoMode,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Tự động sao lưu cuối tháng",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (auto.isEnabled) {
                            "Đang bật • Tự chạy vào ngày cuối cùng của tháng"
                        } else {
                            "Chưa bật • Gửi tệp .memento vào thư mục đã chọn"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (auto.isEnabled) {
                            MaterialTheme.colorScheme.tertiary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
                Switch(
                    checked = auto.isEnabled,
                    onCheckedChange = onToggleEnabled,
                    enabled = !uiState.isBusy,
                    modifier = Modifier.testTag("auto_backup_switch")
                )
            }

            // Schedule preview banner
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CalendarMonth,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Lịch định kỳ: Ngày cuối cùng mỗi tháng (21:00)",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val nextTimeText = uiState.nextAutoBackupTimeMillis?.let {
                            "Lần sao lưu kế tiếp: ${VietnameseDateTimeUtils.formatInstantDateTime(it)}"
                        } ?: "Tự động điều chỉnh theo tháng 28, 29, 30 hoặc 31 ngày."
                        Text(
                            text = nextTimeText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // 1. Target storage folder picker (Google Drive / MEGA / sync folder)
            Text(
                text = "1. Đường dẫn thư mục lưu trữ",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold
            )

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FolderOpen,
                            contentDescription = null,
                            tint = if (uiState.resolvedAutoBackupDisplayPath != null) {
                                MaterialTheme.colorScheme.tertiary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = uiState.resolvedAutoBackupDisplayPath
                                ?: "Chưa chọn thư mục đích",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (!auto.treeUriString.isNullOrBlank()) {
                        Text(
                            text = if (uiState.hasFolderWritePermission) {
                                "Trạng thái quyền: Hợp lệ (đã cấp quyền ghi lâu dài)"
                            } else {
                                "Trạng thái quyền: Cần chọn lại để cấp quyền ghi"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (uiState.hasFolderWritePermission) {
                                MaterialTheme.colorScheme.tertiary
                            } else {
                                MaterialTheme.colorScheme.error
                            }
                        )
                    }
                }
            }

            OutlinedButton(
                onClick = onPickFolderClick,
                enabled = !uiState.isBusy,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("auto_backup_pick_folder_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.CreateNewFolder,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.size(8.dp))
                Text(
                    text = if (auto.treeUriString == null) {
                        "Chọn thư mục (Google Drive / MEGA / Máy)"
                    } else {
                        "Đổi thư mục lưu trữ khác"
                    }
                )
            }

            // Optional custom subfolder path inside the selected tree URI
            OutlinedTextField(
                value = subfolderDraft,
                onValueChange = {
                    subfolderDraft = it
                    subfolderError = null
                },
                label = { Text("Thư mục con tùy chỉnh (ví dụ: MEMENTO Backups hoặc NhatKy/2026)") },
                placeholder = { Text("Để trống nếu lưu thẳng vào thư mục đã chọn") },
                singleLine = true,
                enabled = !uiState.isBusy,
                isError = subfolderError != null,
                trailingIcon = {
                    if (hasUnsavedSubfolder) {
                        TextButton(
                            onClick = {
                                val err = onSaveSubfolder(subfolderDraft)
                                subfolderError = err
                            },
                            modifier = Modifier.testTag("auto_backup_save_subfolder_button")
                        ) {
                            Text("Lưu")
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("auto_backup_subfolder_input")
            )

            if (subfolderError != null) {
                Text(
                    text = subfolderError!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Text(
                text = "Gợi ý: Bạn có thể chọn trực tiếp thư mục trong Google Drive, MEGA, Nextcloud hoặc thư mục đồng bộ đám mây trên máy. Khi đổi dịch vụ đám mây sau này, chỉ cần chọn lại thư mục mới.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // 2. Encryption password for unattended backups
            Text(
                text = "2. Mật khẩu mã hóa tự động",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Key,
                    contentDescription = null,
                    tint = if (auto.hasStoredPassword) {
                        MaterialTheme.colorScheme.tertiary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = if (auto.hasStoredPassword) {
                        "Đã thiết lập (lưu an toàn trong Android Keystore)"
                    } else {
                        "Chưa thiết lập mật khẩu sao lưu tự động"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (auto.hasStoredPassword) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.error
                    },
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(
                    onClick = onOpenPasswordDialog,
                    enabled = !uiState.isBusy,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("auto_backup_password_button")
                ) {
                    Text(if (auto.hasStoredPassword) "Đổi mật khẩu" else "Đặt mật khẩu")
                }
            }

            // Network constraint toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        text = "Chỉ tự động sao lưu khi có kết nối mạng",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "Khuyên bật khi đích lưu là Google Drive hoặc MEGA; tắt nếu sao lưu ra thư mục nội bộ.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = auto.requireNetwork,
                    onCheckedChange = onToggleRequireNetwork,
                    enabled = !uiState.isBusy,
                    modifier = Modifier.testTag("auto_backup_network_switch")
                )
            }

            // Last auto-backup status
            if (auto.lastRunTimestamp != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Lần chạy tự động gần nhất: ${auto.lastRunStatus.labelVi}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (auto.lastRunStatus == BackupHistoryStatus.SUCCESS) {
                                MaterialTheme.colorScheme.tertiary
                            } else {
                                MaterialTheme.colorScheme.error
                            }
                        )
                        Text(
                            text = VietnameseDateTimeUtils.formatInstantDateTime(auto.lastRunTimestamp),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        auto.lastRunMessage?.let { msg ->
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Test now + clear buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onRunAutoBackupNow,
                    enabled = !uiState.isBusy && auto.isReadyToRun,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("auto_backup_run_now_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Sao lưu thử ngay")
                }

                if (auto.treeUriString != null || auto.hasStoredPassword) {
                    OutlinedButton(
                        onClick = onRequestClearConfig,
                        enabled = !uiState.isBusy,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("auto_backup_clear_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Xóa cấu hình tự động sao lưu",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AutoBackupPasswordDialog(
    hasExistingPassword: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (hasExistingPassword) {
                    "Đổi mật khẩu sao lưu tự động"
                } else {
                    "Đặt mật khẩu sao lưu tự động"
                },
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
                    text = "Mật khẩu này dùng để mã hóa các tệp .memento tự động tạo vào ngày cuối tháng. Hãy ghi nhớ kỹ để mở khóa bản sao lưu khi cần phục hồi.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = {
                        password = it
                        errorText = null
                    },
                    label = { Text("Mật khẩu (tối thiểu 6 ký tự)") },
                    singleLine = true,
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
                        .testTag("auto_backup_password_dialog_input")
                )
                OutlinedTextField(
                    value = confirmPassword,
                    onValueChange = {
                        confirmPassword = it
                        errorText = null
                    },
                    label = { Text("Xác nhận mật khẩu") },
                    singleLine = true,
                    visualTransformation = if (showPassword) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("auto_backup_confirm_password_dialog_input")
                )
                if (password.isNotEmpty()) {
                    val (strengthText, strengthColor) = evaluatePasswordStrength(password)
                    Text(
                        text = "Độ mạnh mật khẩu: $strengthText",
                        style = MaterialTheme.typography.labelMedium,
                        color = strengthColor
                    )
                }
                if (errorText != null) {
                    Text(
                        text = errorText!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    when {
                        password.length < 6 -> errorText = "Mật khẩu phải có ít nhất 6 ký tự."
                        password != confirmPassword -> errorText = "Mật khẩu xác nhận không khớp."
                        else -> onConfirm(password)
                    }
                },
                modifier = Modifier.testTag("auto_backup_password_save_button")
            ) {
                Text("Lưu mật khẩu")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}
