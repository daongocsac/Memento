package com.example.ui.screens.backup

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.backup.MonthlyBackupScheduler
import com.example.data.backup.MonthlyBackupSchedulerCalculator
import com.example.data.preferences.AutoBackupSettingsState
import com.example.data.preferences.BackupHistoryState
import com.example.data.preferences.BackupHistoryStatus
import com.example.data.preferences.MementoPreferences
import com.example.data.repository.MementoRepository
import com.example.data.storage.BackupFileInspection
import com.example.data.storage.BackupFolderPathFormatter
import com.example.data.storage.BackupProgressStep
import com.example.data.storage.BackupRestoreManager
import com.example.data.storage.PreparedRestore
import com.example.data.storage.ReadOnlyBackupArchive
import com.example.data.storage.RestoreProgressStep
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Arrays

data class BackupResultBanner(
    val title: String,
    val message: String,
    val isError: Boolean
)

enum class BackupOpenPurpose {
    RESTORE_REPLACE,
    READ_ONLY_ARCHIVE
}

data class BackupRestoreUiState(
    val history: BackupHistoryState = BackupHistoryState(),
    val autoBackup: AutoBackupSettingsState = AutoBackupSettingsState(),
    val hasFolderWritePermission: Boolean = false,
    val nextAutoBackupTimeMillis: Long? = null,
    val resolvedAutoBackupDisplayPath: String? = null,
    val localEventCount: Int = 0,
    val localCategoryCount: Int = 0,
    val localPhotoCount: Int = 0,
    val isBusy: Boolean = false,
    val progressMessage: String? = null,
    val progressFraction: Float? = null,
    val resultBanner: BackupResultBanner? = null,
    val openPurpose: BackupOpenPurpose = BackupOpenPurpose.RESTORE_REPLACE,
    val pendingRestoreInspection: BackupFileInspection? = null,
    val restorePasswordError: String? = null,
    val preparedRestore: PreparedRestore? = null,
    val readOnlyArchive: ReadOnlyBackupArchive? = null
)

class BackupRestoreViewModel(
    private val appContext: Context,
    private val repository: MementoRepository,
    private val preferences: MementoPreferences,
    private val backupRestoreManager: BackupRestoreManager,
    private val monthlyBackupScheduler: MonthlyBackupScheduler
) : ViewModel() {

    private val internalState = MutableStateFlow(BackupRestoreUiState())

    val uiState: StateFlow<BackupRestoreUiState> = combine(
        internalState,
        preferences.settingsFlow,
        repository.observeAllEvents(),
        repository.observeCategories()
    ) { state, settings, events, categories ->
        val photoCount = events
            .flatMap { it.event.attachments }
            .distinct()
            .size
        val auto = settings.autoBackup
        val hasPerm = monthlyBackupScheduler.hasPersistedFolderWritePermission(auto.treeUriString)
        val nextRunMillis = if (auto.isEnabled && auto.isReadyToRun) {
            MonthlyBackupSchedulerCalculator.computeNextLastDayOfMonthSchedule(
                nowMillis = System.currentTimeMillis(),
                lastCompletedMonthKey = auto.lastRunMonthKey
            ).targetEpochMillis
        } else {
            null
        }
        val displayPath = auto.folderDisplayPath?.let { base ->
            val cleanSub = runCatching {
                BackupFolderPathFormatter.sanitizeSubfolderSegments(auto.subfolderPath)
            }.getOrDefault(emptyList())
            if (cleanSub.isEmpty()) base else "$base / ${cleanSub.joinToString(" / ")}"
        }

        state.copy(
            history = settings.backupHistory,
            autoBackup = auto,
            hasFolderWritePermission = hasPerm,
            nextAutoBackupTimeMillis = nextRunMillis,
            resolvedAutoBackupDisplayPath = displayPath,
            localEventCount = events.size,
            localCategoryCount = categories.size,
            localPhotoCount = photoCount
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = BackupRestoreUiState()
    )

    private var pendingBackupPasswordChars: CharArray? = null

    fun stageBackupPasswordForPicker(password: String) {
        clearPendingBackupPassword()
        pendingBackupPasswordChars = password.toCharArray()
    }

    fun consumePendingBackupPasswordAndStartBackup(destUri: Uri) {
        val passwordChars = pendingBackupPasswordChars
        pendingBackupPasswordChars = null
        if (passwordChars == null || passwordChars.size < 6) {
            passwordChars?.fill('\u0000')
            showErrorBanner(
                title = "Sao lưu thất bại",
                message = "Phiên nhập mật khẩu sao lưu đã hết hạn. Vui lòng nhập lại mật khẩu trước khi chọn tệp lưu."
            )
            return
        }
        startEncryptedBackupInternal(destUri, passwordChars)
    }

    fun clearPendingBackupPassword() {
        pendingBackupPasswordChars?.fill('\u0000')
        pendingBackupPasswordChars = null
    }

    fun showErrorBanner(title: String, message: String) {
        internalState.update {
            it.copy(
                resultBanner = BackupResultBanner(
                    title = title,
                    message = message,
                    isError = true
                )
            )
        }
    }

    fun onStartEncryptedBackup(destUri: Uri, password: String) {
        startEncryptedBackupInternal(destUri, password.toCharArray())
    }

    private fun startEncryptedBackupInternal(destUri: Uri, passwordChars: CharArray) {
        if (internalState.value.isBusy) {
            passwordChars.fill('\u0000')
            return
        }
        internalState.update {
            it.copy(
                isBusy = true,
                progressMessage = BackupProgressStep.CREATING_SNAPSHOT.messageVi,
                progressFraction = 0.2f,
                resultBanner = null
            )
        }
        viewModelScope.launch {
            val result = backupRestoreManager.exportEncryptedBackup(
                destUri = destUri,
                password = passwordChars,
                onProgress = { step ->
                    val fraction = when (step) {
                        BackupProgressStep.CREATING_SNAPSHOT -> 0.25f
                        BackupProgressStep.COLLECTING_DATA -> 0.50f
                        BackupProgressStep.PACKAGING_ARCHIVE -> 0.72f
                        BackupProgressStep.ENCRYPTING_AND_UPLOADING -> 0.92f
                    }
                    internalState.update {
                        it.copy(
                            progressMessage = step.messageVi,
                            progressFraction = fraction
                        )
                    }
                }
            )
            result.onSuccess { summary ->
                internalState.update {
                    it.copy(
                        isBusy = false,
                        progressMessage = null,
                        progressFraction = null,
                        resultBanner = BackupResultBanner(
                            title = "Sao lưu mã hóa thành công",
                            message = "Đã lưu ${summary.eventCount} sự kiện, ${summary.categoryCount} danh mục và ${summary.photoCount} ảnh vào ${summary.fileName ?: "đích lưu trữ"}.",
                            isError = false
                        )
                    )
                }
            }.onFailure { err ->
                internalState.update {
                    it.copy(
                        isBusy = false,
                        progressMessage = null,
                        progressFraction = null,
                        resultBanner = BackupResultBanner(
                            title = "Sao lưu thất bại",
                            message = err.localizedMessage ?: "Không thể hoàn tất quá trình sao lưu.",
                            isError = true
                        )
                    )
                }
            }
        }
    }

    // --- Monthly Auto-Backup Configuration Actions ---

    fun onAutoBackupFolderSelected(treeUri: Uri) {
        viewModelScope.launch {
            try {
                val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                appContext.contentResolver.takePersistableUriPermission(treeUri, flags)

                val baseLabel = BackupFolderPathFormatter.resolveTreeBaseLabel(appContext, treeUri)
                preferences.setAutoBackupFolder(
                    treeUriString = treeUri.toString(),
                    displayPath = baseLabel
                )
                val updated = preferences.settingsFlow.first().autoBackup
                if (updated.isEnabled && updated.isReadyToRun) {
                    monthlyBackupScheduler.syncSchedule(updated, replaceExisting = true)
                }

                val fullPath = BackupFolderPathFormatter.formatTreeUriDisplayPath(
                    appContext,
                    treeUri,
                    updated.subfolderPath
                )
                internalState.update {
                    it.copy(
                        resultBanner = BackupResultBanner(
                            title = "Đã lưu thư mục sao lưu tự động",
                            message = "Các bản sao lưu cuối tháng sẽ lưu tại: $fullPath",
                            isError = false
                        )
                    )
                }
            } catch (e: Exception) {
                showErrorBanner(
                    title = "Không thể cấp quyền thư mục",
                    message = e.localizedMessage
                        ?: "Trình cung cấp thư mục này không hỗ trợ quyền ghi dài hạn (SAF). Hãy thử chọn thư mục đồng bộ Google Drive / MEGA hoặc thư mục khác trên máy."
                )
            }
        }
    }

    fun onSaveAutoBackupSubfolder(rawSubfolder: String): String? {
        return try {
            val normalized = BackupFolderPathFormatter.normalizeSubfolderPath(rawSubfolder)
            viewModelScope.launch {
                preferences.setAutoBackupSubfolder(normalized)
                val updated = preferences.settingsFlow.first().autoBackup
                val pathDesc = if (updated.folderDisplayPath != null) {
                    if (normalized.isEmpty()) updated.folderDisplayPath
                    else "${updated.folderDisplayPath} / ${normalized.replace("/", " / ")}"
                } else {
                    normalized.ifEmpty { "(Lưu trực tiếp vào thư mục gốc đã chọn)" }
                }
                internalState.update {
                    it.copy(
                        resultBanner = BackupResultBanner(
                            title = "Đã cập nhật đường dẫn thư mục con",
                            message = "Đường dẫn đích: $pathDesc",
                            isError = false
                        )
                    )
                }
            }
            null
        } catch (e: IllegalArgumentException) {
            e.localizedMessage ?: "Tên thư mục con không hợp lệ."
        }
    }

    fun onSaveAutoBackupPassword(password: String) {
        val chars = password.toCharArray()
        if (chars.size < 6) {
            Arrays.fill(chars, '\u0000')
            showErrorBanner(
                title = "Mật khẩu chưa hợp lệ",
                message = "Mật khẩu sao lưu tự động phải có ít nhất 6 ký tự."
            )
            return
        }
        viewModelScope.launch {
            try {
                preferences.setAutoBackupPassword(chars)
                val updated = preferences.settingsFlow.first().autoBackup
                if (updated.isEnabled && updated.isReadyToRun) {
                    monthlyBackupScheduler.syncSchedule(updated, replaceExisting = true)
                }
                internalState.update {
                    it.copy(
                        resultBanner = BackupResultBanner(
                            title = "Đã lưu mật khẩu sao lưu tự động",
                            message = "Mật khẩu được bảo vệ trong Android Keystore để tự động mã hóa .memento vào cuối mỗi tháng.",
                            isError = false
                        )
                    )
                }
            } catch (e: Exception) {
                showErrorBanner(
                    title = "Không thể lưu mật khẩu",
                    message = e.localizedMessage ?: "Lỗi bảo mật Android Keystore."
                )
            } finally {
                Arrays.fill(chars, '\u0000')
            }
        }
    }

    fun onToggleAutoBackup(enabled: Boolean) {
        viewModelScope.launch {
            val current = preferences.settingsFlow.first().autoBackup
            if (enabled) {
                if (current.treeUriString.isNullOrBlank()) {
                    showErrorBanner(
                        title = "Chưa chọn thư mục lưu trữ",
                        message = "Vui lòng chọn thư mục đích (Google Drive, MEGA hoặc thư mục đồng bộ) trước khi bật sao lưu tự động."
                    )
                    return@launch
                }
                if (!monthlyBackupScheduler.hasPersistedFolderWritePermission(current.treeUriString)) {
                    showErrorBanner(
                        title = "Cần cấp lại quyền thư mục",
                        message = "Quyền ghi vào thư mục đã chọn không còn hiệu lực. Vui lòng chọn lại thư mục lưu trữ."
                    )
                    return@launch
                }
                if (!current.hasStoredPassword) {
                    showErrorBanner(
                        title = "Chưa đặt mật khẩu sao lưu tự động",
                        message = "Vui lòng đặt mật khẩu mã hóa để ứng dụng có thể tự động tạo tệp .memento vào ngày cuối tháng."
                    )
                    return@launch
                }
            }

            preferences.setAutoBackupEnabled(enabled)
            val updated = preferences.settingsFlow.first().autoBackup
            monthlyBackupScheduler.syncSchedule(updated, replaceExisting = true)

            if (enabled) {
                val nextSchedule = MonthlyBackupSchedulerCalculator.computeNextLastDayOfMonthSchedule(
                    nowMillis = System.currentTimeMillis(),
                    lastCompletedMonthKey = updated.lastRunMonthKey
                )
                internalState.update {
                    it.copy(
                        resultBanner = BackupResultBanner(
                            title = "Đã bật tự động sao lưu cuối tháng",
                            message = "Lần chạy kế tiếp: ${
                                com.example.util.VietnameseDateTimeUtils.formatInstantDateTime(nextSchedule.targetEpochMillis)
                            }",
                            isError = false
                        )
                    )
                }
            }
        }
    }

    fun onToggleAutoBackupRequireNetwork(requireNetwork: Boolean) {
        viewModelScope.launch {
            preferences.setAutoBackupRequireNetwork(requireNetwork)
            val updated = preferences.settingsFlow.first().autoBackup
            if (updated.isEnabled && updated.isReadyToRun) {
                monthlyBackupScheduler.syncSchedule(updated, replaceExisting = true)
            }
        }
    }

    fun onClearAutoBackupConfig() {
        viewModelScope.launch {
            val currentUri = preferences.settingsFlow.first().autoBackup.treeUriString
            if (!currentUri.isNullOrBlank()) {
                runCatching {
                    appContext.contentResolver.releasePersistableUriPermission(
                        Uri.parse(currentUri),
                        Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                    )
                }
            }
            preferences.clearAutoBackupFolder()
            preferences.clearAutoBackupPassword()
            monthlyBackupScheduler.cancelSchedule()
            internalState.update {
                it.copy(
                    resultBanner = BackupResultBanner(
                        title = "Đã tắt và xóa cấu hình tự động sao lưu",
                        message = "Lịch sao lưu hàng tháng đã được hủy và mật khẩu lưu trữ đã được xóa khỏi thiết bị.",
                        isError = false
                    )
                )
            }
        }
    }

    fun onRunAutoBackupNow() {
        if (internalState.value.isBusy) return
        viewModelScope.launch {
            val settings = preferences.settingsFlow.first().autoBackup
            val treeUriStr = settings.treeUriString
            if (treeUriStr.isNullOrBlank()) {
                showErrorBanner(
                    title = "Chưa có thư mục đích",
                    message = "Hãy chọn thư mục đích (Google Drive / MEGA / máy) trước khi chạy sao lưu."
                )
                return@launch
            }
            val passwordChars = preferences.readAutoBackupPasswordChars()
            if (passwordChars == null || passwordChars.size < 6) {
                passwordChars?.let { Arrays.fill(it, '\u0000') }
                showErrorBanner(
                    title = "Chưa có mật khẩu sao lưu tự động",
                    message = "Vui lòng đặt mật khẩu sao lưu tự động trước khi chạy."
                )
                return@launch
            }

            internalState.update {
                it.copy(
                    isBusy = true,
                    progressMessage = BackupProgressStep.CREATING_SNAPSHOT.messageVi,
                    progressFraction = 0.2f,
                    resultBanner = null
                )
            }

            val result = backupRestoreManager.exportEncryptedBackupToFolder(
                treeUri = Uri.parse(treeUriStr),
                subfolderPath = settings.subfolderPath,
                password = passwordChars,
                isAutoBackup = true,
                onProgress = { step ->
                    val fraction = when (step) {
                        BackupProgressStep.CREATING_SNAPSHOT -> 0.25f
                        BackupProgressStep.COLLECTING_DATA -> 0.50f
                        BackupProgressStep.PACKAGING_ARCHIVE -> 0.72f
                        BackupProgressStep.ENCRYPTING_AND_UPLOADING -> 0.92f
                    }
                    internalState.update {
                        it.copy(
                            progressMessage = step.messageVi,
                            progressFraction = fraction
                        )
                    }
                }
            )

            val now = System.currentTimeMillis()
            result.onSuccess { summary ->
                val destLabel = internalState.value.resolvedAutoBackupDisplayPath
                    ?: settings.folderDisplayPath
                    ?: "thư mục đã chọn"
                preferences.recordAutoBackupResult(
                    timestamp = now,
                    monthKey = null,
                    fileName = summary.fileName,
                    status = BackupHistoryStatus.SUCCESS,
                    message = "${summary.eventCount} sự kiện • ${summary.photoCount} ảnh → $destLabel"
                )
                internalState.update {
                    it.copy(
                        isBusy = false,
                        progressMessage = null,
                        progressFraction = null,
                        resultBanner = BackupResultBanner(
                            title = "Sao lưu vào thư mục cấu hình thành công",
                            message = "Đã tạo tệp ${summary.fileName} (${summary.eventCount} sự kiện, ${summary.photoCount} ảnh) tại $destLabel.",
                            isError = false
                        )
                    )
                }
            }.onFailure { err ->
                val errMsg = err.localizedMessage ?: "Không thể ghi tệp vào thư mục đã chọn."
                preferences.recordAutoBackupResult(
                    timestamp = now,
                    monthKey = null,
                    fileName = null,
                    status = BackupHistoryStatus.FAILURE,
                    message = errMsg
                )
                internalState.update {
                    it.copy(
                        isBusy = false,
                        progressMessage = null,
                        progressFraction = null,
                        resultBanner = BackupResultBanner(
                            title = "Sao lưu thất bại",
                            message = errMsg,
                            isError = true
                        )
                    )
                }
            }
        }
    }

    // --- Restore Actions ---

    fun onBackupFileSelectedForRestore(sourceUri: Uri) {
        inspectBackupFileInternal(sourceUri, BackupOpenPurpose.RESTORE_REPLACE)
    }

    fun onBackupFileSelectedForReadOnly(sourceUri: Uri) {
        inspectBackupFileInternal(sourceUri, BackupOpenPurpose.READ_ONLY_ARCHIVE)
    }

    private fun inspectBackupFileInternal(sourceUri: Uri, purpose: BackupOpenPurpose) {
        if (internalState.value.isBusy) return
        internalState.update {
            it.copy(
                isBusy = true,
                progressMessage = "Đang kiểm tra định dạng tệp sao lưu...",
                progressFraction = 0.2f,
                resultBanner = null,
                openPurpose = purpose,
                restorePasswordError = null
            )
        }
        viewModelScope.launch {
            val result = backupRestoreManager.inspectBackupFile(sourceUri)
            result.onSuccess { inspection ->
                internalState.update {
                    it.copy(
                        isBusy = false,
                        progressMessage = null,
                        progressFraction = null,
                        pendingRestoreInspection = inspection,
                        restorePasswordError = null
                    )
                }
            }.onFailure { err ->
                internalState.update {
                    it.copy(
                        isBusy = false,
                        progressMessage = null,
                        progressFraction = null,
                        resultBanner = BackupResultBanner(
                            title = "Tệp sao lưu không hợp lệ",
                            message = err.localizedMessage ?: "Không thể đọc tệp .memento đã chọn.",
                            isError = true
                        )
                    )
                }
            }
        }
    }

    fun onDecryptWithPassword(password: String) {
        val inspection = internalState.value.pendingRestoreInspection ?: return
        val purpose = internalState.value.openPurpose
        if (internalState.value.isBusy) return
        if (password.isEmpty()) {
            internalState.update {
                it.copy(restorePasswordError = "Vui lòng nhập mật khẩu sao lưu.")
            }
            return
        }

        val passwordChars = password.toCharArray()
        internalState.update {
            it.copy(
                isBusy = true,
                restorePasswordError = null,
                progressMessage = RestoreProgressStep.DECRYPTING.messageVi,
                progressFraction = 0.2f
            )
        }
        viewModelScope.launch {
            val result = backupRestoreManager.decryptAndPrepareRestore(
                inspection = inspection,
                password = passwordChars,
                onProgress = { step ->
                    val fraction = when (step) {
                        RestoreProgressStep.DECRYPTING -> 0.25f
                        RestoreProgressStep.VERIFYING_ARCHIVE -> 0.45f
                        RestoreProgressStep.VALIDATING_MANIFEST -> 0.60f
                        RestoreProgressStep.VALIDATING_DATABASE -> 0.78f
                        RestoreProgressStep.VERIFYING_ATTACHMENTS -> 0.92f
                        else -> 0.95f
                    }
                    internalState.update {
                        it.copy(
                            progressMessage = step.messageVi,
                            progressFraction = fraction
                        )
                    }
                }
            )
            result.onSuccess { prepared ->
                if (purpose == BackupOpenPurpose.READ_ONLY_ARCHIVE) {
                    val archiveResult = backupRestoreManager.openReadOnlyArchive(prepared)
                    archiveResult.onSuccess { archive ->
                        val previousArchive = internalState.value.readOnlyArchive
                        if (previousArchive != null) {
                            backupRestoreManager.discardReadOnlyArchive(previousArchive)
                        }
                        internalState.update {
                            it.copy(
                                isBusy = false,
                                progressMessage = null,
                                progressFraction = null,
                                pendingRestoreInspection = null,
                                restorePasswordError = null,
                                readOnlyArchive = archive
                            )
                        }
                    }.onFailure { err ->
                        internalState.update {
                            it.copy(
                                isBusy = false,
                                progressMessage = null,
                                progressFraction = null,
                                restorePasswordError = err.localizedMessage
                                    ?: "Không thể đọc nội dung nhật ký từ bản sao lưu."
                            )
                        }
                    }
                } else {
                    internalState.update {
                        it.copy(
                            isBusy = false,
                            progressMessage = null,
                            progressFraction = null,
                            pendingRestoreInspection = null,
                            restorePasswordError = null,
                            preparedRestore = prepared
                        )
                    }
                }
            }.onFailure { err ->
                internalState.update {
                    it.copy(
                        isBusy = false,
                        progressMessage = null,
                        progressFraction = null,
                        restorePasswordError = err.localizedMessage
                            ?: "Giải mã hoặc kiểm tra bản sao lưu thất bại."
                    )
                }
            }
        }
    }

    fun onSwitchPreparedToReadOnly() {
        val prepared = internalState.value.preparedRestore ?: return
        if (internalState.value.isBusy) return
        internalState.update {
            it.copy(
                isBusy = true,
                preparedRestore = null,
                progressMessage = "Đang mở bản sao lưu ở chế độ chỉ đọc...",
                progressFraction = 0.85f,
                resultBanner = null
            )
        }
        viewModelScope.launch {
            val result = backupRestoreManager.openReadOnlyArchive(prepared)
            result.onSuccess { archive ->
                val previousArchive = internalState.value.readOnlyArchive
                if (previousArchive != null) {
                    backupRestoreManager.discardReadOnlyArchive(previousArchive)
                }
                internalState.update {
                    it.copy(
                        isBusy = false,
                        progressMessage = null,
                        progressFraction = null,
                        readOnlyArchive = archive
                    )
                }
            }.onFailure { err ->
                internalState.update {
                    it.copy(
                        isBusy = false,
                        progressMessage = null,
                        progressFraction = null,
                        resultBanner = BackupResultBanner(
                            title = "Không thể mở đọc bản sao lưu",
                            message = err.localizedMessage ?: "Lỗi đọc cơ sở dữ liệu trong bản sao lưu.",
                            isError = true
                        )
                    )
                }
            }
        }
    }

    fun onCloseReadOnlyArchive() {
        val current = internalState.value.readOnlyArchive
        backupRestoreManager.discardReadOnlyArchive(current)
        internalState.update { it.copy(readOnlyArchive = null) }
    }

    fun onConfirmReplaceData() {
        val prepared = internalState.value.preparedRestore ?: return
        if (internalState.value.isBusy) return
        internalState.update {
            it.copy(
                isBusy = true,
                preparedRestore = null,
                progressMessage = RestoreProgressStep.CREATING_SAFETY_BACKUP.messageVi,
                progressFraction = 0.3f,
                resultBanner = null
            )
        }
        viewModelScope.launch {
            val result = backupRestoreManager.commitPreparedRestore(
                prepared = prepared,
                onProgress = { step ->
                    val fraction = when (step) {
                        RestoreProgressStep.CREATING_SAFETY_BACKUP -> 0.35f
                        RestoreProgressStep.REPLACING_DATA -> 0.70f
                        RestoreProgressStep.REOPENING_DATABASE -> 0.95f
                        else -> 0.95f
                    }
                    internalState.update {
                        it.copy(
                            progressMessage = step.messageVi,
                            progressFraction = fraction
                        )
                    }
                }
            )
            result.onSuccess { summary ->
                internalState.update {
                    it.copy(
                        isBusy = false,
                        progressMessage = null,
                        progressFraction = null,
                        resultBanner = BackupResultBanner(
                            title = "Phục hồi dữ liệu thành công",
                            message = "Đã khôi phục ${summary.eventCount} sự kiện, ${summary.categoryCount} danh mục và ${summary.photoCount} ảnh.",
                            isError = false
                        )
                    )
                }
            }.onFailure { err ->
                internalState.update {
                    it.copy(
                        isBusy = false,
                        progressMessage = null,
                        progressFraction = null,
                        resultBanner = BackupResultBanner(
                            title = "Phục hồi thất bại",
                            message = "${err.localizedMessage ?: "Lỗi khi ghi dữ liệu."} Dữ liệu hiện tại trên thiết bị vẫn được giữ nguyên an toàn.",
                            isError = true
                        )
                    )
                }
            }
        }
    }

    fun onCancelPasswordPrompt() {
        internalState.update {
            it.copy(
                pendingRestoreInspection = null,
                restorePasswordError = null
            )
        }
    }

    fun onCancelPreparedRestore() {
        val current = internalState.value.preparedRestore
        backupRestoreManager.discardPreparedRestore(current)
        internalState.update { it.copy(preparedRestore = null) }
    }

    fun clearResultBanner() {
        internalState.update { it.copy(resultBanner = null) }
    }

    override fun onCleared() {
        super.onCleared()
        clearPendingBackupPassword()
        backupRestoreManager.discardPreparedRestore(internalState.value.preparedRestore)
        backupRestoreManager.discardReadOnlyArchive(internalState.value.readOnlyArchive)
    }

    class Factory(
        private val appContext: Context,
        private val repository: MementoRepository,
        private val preferences: MementoPreferences,
        private val backupRestoreManager: BackupRestoreManager,
        private val monthlyBackupScheduler: MonthlyBackupScheduler
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return BackupRestoreViewModel(
                appContext = appContext,
                repository = repository,
                preferences = preferences,
                backupRestoreManager = backupRestoreManager,
                monthlyBackupScheduler = monthlyBackupScheduler
            ) as T
        }
    }
}
