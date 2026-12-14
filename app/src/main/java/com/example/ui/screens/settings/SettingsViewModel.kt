package com.example.ui.screens.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.CategoryEntity
import com.example.data.preferences.AppSettingsState
import com.example.data.preferences.AutoLockTimeout
import com.example.data.preferences.MementoPreferences
import com.example.data.repository.MementoRepository
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(
    val settings: AppSettingsState = AppSettingsState(),
    val categories: List<CategoryEntity> = emptyList(),
    val totalEventsCount: Int = 0
)

class SettingsViewModel(
    private val repository: MementoRepository,
    private val preferences: MementoPreferences
) : ViewModel() {

    val uiState: StateFlow<SettingsUiState> = combine(
        preferences.settingsFlow,
        repository.observeCategories(),
        repository.observeAllEvents()
    ) { settings, categories, events ->
        SettingsUiState(
            settings = settings,
            categories = categories,
            totalEventsCount = events.size
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsUiState()
    )

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            preferences.setThemeMode(mode)
        }
    }

    fun setPinCode(pin: String) {
        viewModelScope.launch {
            preferences.setPinCode(pin)
            _statusMessage.value = "Đã lưu mã PIN ${pin.length} chữ số (bảo vệ bằng Android Keystore)"
        }
    }

    fun disablePinLock() {
        viewModelScope.launch {
            preferences.disablePinLock()
            _statusMessage.value = "Đã tắt khóa ứng dụng"
        }
    }

    fun setBiometricEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setBiometricEnabled(enabled)
            _statusMessage.value = if (enabled) {
                "Đã bật mở khóa bằng sinh trắc học"
            } else {
                "Đã tắt mở khóa bằng sinh trắc học"
            }
        }
    }

    fun setAutoLockTimeout(timeout: AutoLockTimeout) {
        viewModelScope.launch {
            preferences.setAutoLockTimeout(timeout)
            _statusMessage.value = "Tự động khóa: ${timeout.labelVi}"
        }
    }

    fun setScreenPrivacyEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setScreenPrivacyEnabled(enabled)
            _statusMessage.value = if (enabled) {
                "Đã bật chống chụp ảnh & ghi hình màn hình"
            } else {
                "Đã tắt chống chụp màn hình trên danh sách nhật ký"
            }
        }
    }

    fun setPhotoOptimizationEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setPhotoOptimizationEnabled(enabled)
            _statusMessage.value = if (enabled) {
                "Đã bật tự động tối ưu dung lượng ảnh mới đính kèm"
            } else {
                "Đã chuyển sang giữ nguyên tệp ảnh gốc khi đính kèm"
            }
        }
    }

    fun addCategory(name: String, icon: String, color: Long) {
        if (name.isBlank()) return
        viewModelScope.launch {
            repository.addCategory(name, icon, color)
            _statusMessage.value = "Đã thêm danh mục \"$name\""
        }
    }

    fun updateCategory(category: CategoryEntity) {
        if (category.name.isBlank()) return
        viewModelScope.launch {
            repository.updateCategory(category)
            _statusMessage.value = "Đã cập nhật danh mục \"${category.name}\""
        }
    }

    fun deleteCategory(category: CategoryEntity) {
        viewModelScope.launch {
            repository.deleteCategory(category.id)
            _statusMessage.value = "Đã xóa danh mục \"${category.name}\""
        }
    }

    class Factory(
        private val repository: MementoRepository,
        private val preferences: MementoPreferences
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SettingsViewModel(repository, preferences) as T
        }
    }
}
