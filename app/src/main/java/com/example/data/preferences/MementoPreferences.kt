package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.security.MessageDigest

private val Context.mementoDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "memento_settings"
)

enum class AutoLockTimeout(
    val delayMillis: Long,
    val labelVi: String
) {
    IMMEDIATE(0L, "Ngay lập tức"),
    AFTER_30_SECONDS(30_000L, "Sau 30 giây"),
    AFTER_1_MINUTE(60_000L, "Sau 1 phút"),
    AFTER_5_MINUTES(300_000L, "Sau 5 phút"),
    NEVER(-1L, "Không tự động khóa")
}

enum class BackupHistoryStatus(val labelVi: String) {
    NONE("Chưa từng sao lưu"),
    SUCCESS("Thành công"),
    FAILURE("Thất bại")
}

enum class ReaderFontStyle(val labelVi: String) {
    MODERN("Hiện đại"),
    EDITORIAL("Văn học")
}

enum class ReaderTextSize(val labelVi: String, val bodySp: Int, val lineHeightSp: Int) {
    COMPACT("Nhỏ", 15, 24),
    MEDIUM("Vừa", 17, 27),
    LARGE("Lớn", 19, 30)
}

enum class JournalViewMode(val labelVi: String) {
    MAGAZINE("Tạp chí"),
    COMPACT("Mục lục")
}

data class BackupHistoryState(
    val timestamp: Long? = null,
    val fileName: String? = null,
    val fileSizeBytes: Long? = null,
    val status: BackupHistoryStatus = BackupHistoryStatus.NONE,
    val message: String? = null
)

data class AutoBackupSettingsState(
    val isEnabled: Boolean = false,
    val treeUriString: String? = null,
    val folderDisplayPath: String? = null,
    val subfolderPath: String = DEFAULT_AUTO_BACKUP_SUBFOLDER,
    val hasStoredPassword: Boolean = false,
    val requireNetwork: Boolean = true,
    val lastRunMonthKey: String? = null,
    val lastRunTimestamp: Long? = null,
    val lastRunFileName: String? = null,
    val lastRunStatus: BackupHistoryStatus = BackupHistoryStatus.NONE,
    val lastRunMessage: String? = null
) {
    val isReadyToRun: Boolean
        get() = !treeUriString.isNullOrBlank() && hasStoredPassword

    companion object {
        const val DEFAULT_AUTO_BACKUP_SUBFOLDER = "MEMENTO Backups"
    }
}

data class AppSettingsState(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val isPinLockEnabled: Boolean = false,
    val pinLength: Int = 4,
    val pinKeystoreBlob: String? = null,
    val legacyPinHash: String? = null,
    val isBiometricEnabled: Boolean = false,
    val autoLockTimeout: AutoLockTimeout = AutoLockTimeout.IMMEDIATE,
    val isScreenPrivacyEnabled: Boolean = false,
    val isPhotoOptimizationEnabled: Boolean = true,
    val lastBackupTimestamp: Long? = null,
    val backupHistory: BackupHistoryState = BackupHistoryState(),
    val autoBackup: AutoBackupSettingsState = AutoBackupSettingsState(),
    val readerFontStyle: ReaderFontStyle = ReaderFontStyle.EDITORIAL,
    val readerTextSize: ReaderTextSize = ReaderTextSize.MEDIUM,
    val journalViewMode: JournalViewMode = JournalViewMode.MAGAZINE
)

class MementoPreferences(
    private val context: Context,
    private val pinSecurityManager: PinSecurityManager = PinSecurityManager(),
    private val autoBackupSecretManager: AutoBackupSecretManager = AutoBackupSecretManager()
) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val PIN_LOCK_ENABLED = booleanPreferencesKey("pin_lock_enabled")
        val PIN_LENGTH = stringPreferencesKey("pin_length")
        val PIN_KEYSTORE_BLOB = stringPreferencesKey("pin_keystore_blob")
        val PIN_HASH = stringPreferencesKey("pin_hash")
        val BIOMETRIC_ENABLED = booleanPreferencesKey("biometric_enabled")
        val AUTO_LOCK_TIMEOUT = stringPreferencesKey("auto_lock_timeout")
        val SCREEN_PRIVACY_ENABLED = booleanPreferencesKey("screen_privacy_enabled")
        val PHOTO_OPTIMIZATION_ENABLED = booleanPreferencesKey("photo_optimization_enabled")
        val LAST_BACKUP_AT = longPreferencesKey("last_backup_at")
        val LAST_BACKUP_FILENAME = stringPreferencesKey("last_backup_filename")
        val LAST_BACKUP_SIZE = longPreferencesKey("last_backup_size")
        val LAST_BACKUP_STATUS = stringPreferencesKey("last_backup_status")
        val LAST_BACKUP_MESSAGE = stringPreferencesKey("last_backup_message")

        val AUTO_BACKUP_ENABLED = booleanPreferencesKey("auto_backup_enabled")
        val AUTO_BACKUP_TREE_URI = stringPreferencesKey("auto_backup_tree_uri")
        val AUTO_BACKUP_FOLDER_LABEL = stringPreferencesKey("auto_backup_folder_label")
        val AUTO_BACKUP_SUBFOLDER = stringPreferencesKey("auto_backup_subfolder")
        val AUTO_BACKUP_PASSWORD_BLOB = stringPreferencesKey("auto_backup_password_blob")
        val AUTO_BACKUP_REQUIRE_NETWORK = booleanPreferencesKey("auto_backup_require_network")
        val AUTO_BACKUP_LAST_MONTH = stringPreferencesKey("auto_backup_last_month")
        val AUTO_BACKUP_LAST_AT = longPreferencesKey("auto_backup_last_at")
        val AUTO_BACKUP_LAST_FILENAME = stringPreferencesKey("auto_backup_last_filename")
        val AUTO_BACKUP_LAST_STATUS = stringPreferencesKey("auto_backup_last_status")
        val AUTO_BACKUP_LAST_MESSAGE = stringPreferencesKey("auto_backup_last_message")
        val READER_FONT_STYLE = stringPreferencesKey("reader_font_style")
        val READER_TEXT_SIZE = stringPreferencesKey("reader_text_size")
        val JOURNAL_VIEW_MODE = stringPreferencesKey("journal_view_mode")
    }

    val settingsFlow: Flow<AppSettingsState> = context.mementoDataStore.data.map { prefs ->
        val themeStr = prefs[Keys.THEME_MODE]
        val themeMode = ThemeMode.entries.firstOrNull { it.name == themeStr } ?: ThemeMode.SYSTEM
        val keystoreBlob = prefs[Keys.PIN_KEYSTORE_BLOB]
        val legacyHash = prefs[Keys.PIN_HASH]
        val hasCredential = !keystoreBlob.isNullOrBlank() || !legacyHash.isNullOrBlank()
        val lockEnabled = (prefs[Keys.PIN_LOCK_ENABLED] ?: false) && hasCredential
        val pinLength = prefs[Keys.PIN_LENGTH]?.toIntOrNull()?.takeIf { it == 4 || it == 6 } ?: 4
        val biometricEnabled = lockEnabled && (prefs[Keys.BIOMETRIC_ENABLED] ?: false)
        val autoLockTimeout = AutoLockTimeout.entries
            .firstOrNull { it.name == prefs[Keys.AUTO_LOCK_TIMEOUT] }
            ?: AutoLockTimeout.IMMEDIATE
        val screenPrivacyEnabled = prefs[Keys.SCREEN_PRIVACY_ENABLED] ?: false
        val photoOptimizationEnabled = prefs[Keys.PHOTO_OPTIMIZATION_ENABLED] ?: true
        val lastBackupAt = prefs[Keys.LAST_BACKUP_AT]
        val statusStr = prefs[Keys.LAST_BACKUP_STATUS]
        val status = BackupHistoryStatus.entries.firstOrNull { it.name == statusStr }
            ?: if (lastBackupAt != null) BackupHistoryStatus.SUCCESS else BackupHistoryStatus.NONE

        val autoTreeUri = prefs[Keys.AUTO_BACKUP_TREE_URI]
        val autoPasswordBlob = prefs[Keys.AUTO_BACKUP_PASSWORD_BLOB]
        val autoHasPassword = !autoPasswordBlob.isNullOrBlank()
        val autoLastAt = prefs[Keys.AUTO_BACKUP_LAST_AT]
        val autoStatusStr = prefs[Keys.AUTO_BACKUP_LAST_STATUS]
        val autoStatus = BackupHistoryStatus.entries.firstOrNull { it.name == autoStatusStr }
            ?: if (autoLastAt != null) BackupHistoryStatus.SUCCESS else BackupHistoryStatus.NONE

        AppSettingsState(
            themeMode = themeMode,
            isPinLockEnabled = lockEnabled,
            pinLength = pinLength,
            pinKeystoreBlob = keystoreBlob,
            legacyPinHash = legacyHash,
            isBiometricEnabled = biometricEnabled,
            autoLockTimeout = autoLockTimeout,
            isScreenPrivacyEnabled = screenPrivacyEnabled,
            isPhotoOptimizationEnabled = photoOptimizationEnabled,
            lastBackupTimestamp = lastBackupAt,
            backupHistory = BackupHistoryState(
                timestamp = lastBackupAt,
                fileName = prefs[Keys.LAST_BACKUP_FILENAME],
                fileSizeBytes = prefs[Keys.LAST_BACKUP_SIZE],
                status = status,
                message = prefs[Keys.LAST_BACKUP_MESSAGE]
            ),
            autoBackup = AutoBackupSettingsState(
                isEnabled = prefs[Keys.AUTO_BACKUP_ENABLED] ?: false,
                treeUriString = autoTreeUri,
                folderDisplayPath = prefs[Keys.AUTO_BACKUP_FOLDER_LABEL],
                subfolderPath = prefs[Keys.AUTO_BACKUP_SUBFOLDER]
                    ?: AutoBackupSettingsState.DEFAULT_AUTO_BACKUP_SUBFOLDER,
                hasStoredPassword = autoHasPassword,
                requireNetwork = prefs[Keys.AUTO_BACKUP_REQUIRE_NETWORK] ?: true,
                lastRunMonthKey = prefs[Keys.AUTO_BACKUP_LAST_MONTH],
                lastRunTimestamp = autoLastAt,
                lastRunFileName = prefs[Keys.AUTO_BACKUP_LAST_FILENAME],
                lastRunStatus = autoStatus,
                lastRunMessage = prefs[Keys.AUTO_BACKUP_LAST_MESSAGE]
            ),
            readerFontStyle = ReaderFontStyle.entries
                .firstOrNull { it.name == prefs[Keys.READER_FONT_STYLE] }
                ?: ReaderFontStyle.EDITORIAL,
            readerTextSize = ReaderTextSize.entries
                .firstOrNull { it.name == prefs[Keys.READER_TEXT_SIZE] }
                ?: ReaderTextSize.MEDIUM,
            journalViewMode = JournalViewMode.entries
                .firstOrNull { it.name == prefs[Keys.JOURNAL_VIEW_MODE] }
                ?: JournalViewMode.MAGAZINE
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.mementoDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
        }
    }

    suspend fun setPinCode(pin: String) {
        val sealedBlob = pinSecurityManager.createProtectedPinBlob(pin)
        context.mementoDataStore.edit { prefs ->
            prefs[Keys.PIN_KEYSTORE_BLOB] = sealedBlob
            prefs[Keys.PIN_LENGTH] = pin.length.toString()
            prefs[Keys.PIN_LOCK_ENABLED] = true
            prefs.remove(Keys.PIN_HASH)
        }
    }

    suspend fun disablePinLock() {
        context.mementoDataStore.edit { prefs ->
            prefs[Keys.PIN_LOCK_ENABLED] = false
            prefs[Keys.BIOMETRIC_ENABLED] = false
            prefs.remove(Keys.PIN_KEYSTORE_BLOB)
            prefs.remove(Keys.PIN_HASH)
            prefs.remove(Keys.PIN_LENGTH)
        }
    }

    suspend fun setBiometricEnabled(enabled: Boolean) {
        context.mementoDataStore.edit { prefs ->
            prefs[Keys.BIOMETRIC_ENABLED] = enabled
        }
    }

    suspend fun setAutoLockTimeout(timeout: AutoLockTimeout) {
        context.mementoDataStore.edit { prefs ->
            prefs[Keys.AUTO_LOCK_TIMEOUT] = timeout.name
        }
    }

    suspend fun setScreenPrivacyEnabled(enabled: Boolean) {
        context.mementoDataStore.edit { prefs ->
            prefs[Keys.SCREEN_PRIVACY_ENABLED] = enabled
        }
    }

    suspend fun setPhotoOptimizationEnabled(enabled: Boolean) {
        context.mementoDataStore.edit { prefs ->
            prefs[Keys.PHOTO_OPTIMIZATION_ENABLED] = enabled
        }
    }

    suspend fun setReaderFontStyle(style: ReaderFontStyle) {
        context.mementoDataStore.edit { prefs ->
            prefs[Keys.READER_FONT_STYLE] = style.name
        }
    }

    suspend fun setReaderTextSize(size: ReaderTextSize) {
        context.mementoDataStore.edit { prefs ->
            prefs[Keys.READER_TEXT_SIZE] = size.name
        }
    }

    suspend fun setJournalViewMode(mode: JournalViewMode) {
        context.mementoDataStore.edit { prefs ->
            prefs[Keys.JOURNAL_VIEW_MODE] = mode.name
        }
    }

    suspend fun setAutoBackupEnabled(enabled: Boolean) {
        context.mementoDataStore.edit { prefs ->
            prefs[Keys.AUTO_BACKUP_ENABLED] = enabled
        }
    }

    suspend fun setAutoBackupFolder(treeUriString: String, displayPath: String) {
        context.mementoDataStore.edit { prefs ->
            prefs[Keys.AUTO_BACKUP_TREE_URI] = treeUriString
            prefs[Keys.AUTO_BACKUP_FOLDER_LABEL] = displayPath
        }
    }

    suspend fun clearAutoBackupFolder() {
        context.mementoDataStore.edit { prefs ->
            prefs.remove(Keys.AUTO_BACKUP_TREE_URI)
            prefs.remove(Keys.AUTO_BACKUP_FOLDER_LABEL)
            prefs[Keys.AUTO_BACKUP_ENABLED] = false
        }
    }

    suspend fun setAutoBackupSubfolder(subfolderPath: String) {
        context.mementoDataStore.edit { prefs ->
            prefs[Keys.AUTO_BACKUP_SUBFOLDER] = subfolderPath
        }
    }

    suspend fun setAutoBackupRequireNetwork(requireNetwork: Boolean) {
        context.mementoDataStore.edit { prefs ->
            prefs[Keys.AUTO_BACKUP_REQUIRE_NETWORK] = requireNetwork
        }
    }

    suspend fun setAutoBackupPassword(password: CharArray) {
        val sealedBlob = autoBackupSecretManager.sealPassword(password)
        context.mementoDataStore.edit { prefs ->
            prefs[Keys.AUTO_BACKUP_PASSWORD_BLOB] = sealedBlob
        }
    }

    suspend fun clearAutoBackupPassword() {
        context.mementoDataStore.edit { prefs ->
            prefs.remove(Keys.AUTO_BACKUP_PASSWORD_BLOB)
            prefs[Keys.AUTO_BACKUP_ENABLED] = false
        }
    }

    suspend fun readAutoBackupPasswordChars(): CharArray? {
        val blob = context.mementoDataStore.data.first()[Keys.AUTO_BACKUP_PASSWORD_BLOB]
        return autoBackupSecretManager.unsealPassword(blob)
    }

    suspend fun recordAutoBackupResult(
        timestamp: Long,
        monthKey: String?,
        fileName: String?,
        status: BackupHistoryStatus,
        message: String?
    ) {
        context.mementoDataStore.edit { prefs ->
            prefs[Keys.AUTO_BACKUP_LAST_AT] = timestamp
            if (status == BackupHistoryStatus.SUCCESS && !monthKey.isNullOrBlank()) {
                prefs[Keys.AUTO_BACKUP_LAST_MONTH] = monthKey
            }
            if (fileName != null) {
                prefs[Keys.AUTO_BACKUP_LAST_FILENAME] = fileName
            } else {
                prefs.remove(Keys.AUTO_BACKUP_LAST_FILENAME)
            }
            prefs[Keys.AUTO_BACKUP_LAST_STATUS] = status.name
            if (message != null) {
                prefs[Keys.AUTO_BACKUP_LAST_MESSAGE] = message
            } else {
                prefs.remove(Keys.AUTO_BACKUP_LAST_MESSAGE)
            }
        }
    }

    suspend fun verifyAndUpgradePinIfNeeded(
        enteredPin: String,
        settings: AppSettingsState
    ): Boolean {
        if (!settings.pinKeystoreBlob.isNullOrBlank()) {
            return pinSecurityManager.verifyProtectedPin(enteredPin, settings.pinKeystoreBlob)
        }
        if (pinSecurityManager.verifyLegacyPinHash(enteredPin, settings.legacyPinHash)) {
            setPinCode(enteredPin)
            return true
        }
        return false
    }

    suspend fun recordBackupHistory(
        timestamp: Long,
        fileName: String?,
        fileSizeBytes: Long?,
        status: BackupHistoryStatus,
        message: String?
    ) {
        context.mementoDataStore.edit { prefs ->
            prefs[Keys.LAST_BACKUP_AT] = timestamp
            if (fileName != null) {
                prefs[Keys.LAST_BACKUP_FILENAME] = fileName
            } else {
                prefs.remove(Keys.LAST_BACKUP_FILENAME)
            }
            if (fileSizeBytes != null) {
                prefs[Keys.LAST_BACKUP_SIZE] = fileSizeBytes
            } else {
                prefs.remove(Keys.LAST_BACKUP_SIZE)
            }
            prefs[Keys.LAST_BACKUP_STATUS] = status.name
            if (message != null) {
                prefs[Keys.LAST_BACKUP_MESSAGE] = message
            } else {
                prefs.remove(Keys.LAST_BACKUP_MESSAGE)
            }
        }
    }
}
