package com.example.ui.screens.backup

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.preferences.BackupHistoryState
import com.example.data.preferences.MementoPreferences
import com.example.data.repository.MementoRepository
import com.example.data.storage.BackupFileInspection
import com.example.data.storage.BackupProgressStep
import com.example.data.storage.BackupRestoreManager
import com.example.data.storage.PreparedRestore
import com.example.data.storage.RestoreProgressStep
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class BackupResultBanner(
    val title: String,
    val message: String,
    val isError: Boolean
)

data class BackupRestoreUiState(
    val history: BackupHistoryState = BackupHistoryState(),
    val localEventCount: Int = 0,
    val localCategoryCount: Int = 0,
    val localPhotoCount: Int = 0,
    val isBusy: Boolean = false,
    val progressMessage: String? = null,
    val progressFraction: Float? = null,
    val resultBanner: BackupResultBanner? = null,
    val pendingRestoreInspection: BackupFileInspection? = null,
    val restorePasswordError: String? = null,
    val preparedRestore: PreparedRestore? = null
)

class BackupRestoreViewModel(
    private val repository: MementoRepository,
    private val preferences: MementoPreferences,
    private val backupRestoreManager: BackupRestoreManager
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
        state.copy(
            history = settings.backupHistory,
            localEventCount = events.size,
            localCategoryCount = categories.size,
            localPhotoCount = photoCount
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = BackupRestoreUiState()
    )

    // Transient in-memory password held only between launching SAF CreateDocument and receiving its URI.
    // Never persisted to disk or SavedStateHandle; cleared immediately after consumption or onCleared.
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
                            message = "Đã lưu ${summary.eventCount} sự kiện, ${summary.categoryCount} danh mục và ${summary.photoCount} ảnh vào ${summary.fileName ?: "Google Drive"}.",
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

    fun onBackupFileSelectedForRestore(sourceUri: Uri) {
        if (internalState.value.isBusy) return
        internalState.update {
            it.copy(
                isBusy = true,
                progressMessage = "Đang kiểm tra định dạng tệp sao lưu...",
                progressFraction = 0.2f,
                resultBanner = null,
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
    }

    class Factory(
        private val repository: MementoRepository,
        private val preferences: MementoPreferences,
        private val backupRestoreManager: BackupRestoreManager
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return BackupRestoreViewModel(repository, preferences, backupRestoreManager) as T
        }
    }
}
