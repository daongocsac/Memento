package com.example.data.backup

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.MainActivity
import com.example.MementoApplication
import com.example.R
import com.example.data.preferences.BackupHistoryStatus
import kotlinx.coroutines.flow.first
import java.util.Arrays

class MonthlyBackupWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? MementoApplication ?: return Result.failure()
        val container = app.container
        val preferences = container.preferences
        val backupRestoreManager = container.backupRestoreManager
        val scheduler = container.monthlyBackupScheduler

        val settings = preferences.settingsFlow.first().autoBackup
        val isManualTrigger = inputData.getBoolean(KEY_IS_MANUAL_TRIGGER, false)

        if (!isManualTrigger && !settings.isEnabled) {
            return Result.success()
        }

        val now = System.currentTimeMillis()
        val currentMonthKey = MonthlyBackupSchedulerCalculator.computeMonthKey(now)
        if (!isManualTrigger && settings.lastRunMonthKey == currentMonthKey) {
            scheduler.syncSchedule(settings, replaceExisting = true)
            return Result.success()
        }

        val treeUriString = settings.treeUriString
        if (treeUriString.isNullOrBlank()) {
            val msg = "Chưa cấu hình thư mục đích cho sao lưu tự động."
            preferences.recordAutoBackupResult(
                timestamp = now,
                monthKey = null,
                fileName = null,
                status = BackupHistoryStatus.FAILURE,
                message = msg
            )
            postNotification(
                title = "Sao lưu tự động thất bại",
                body = msg,
                isError = true
            )
            if (settings.isEnabled) {
                val refreshed = preferences.settingsFlow.first().autoBackup
                scheduler.syncSchedule(refreshed, replaceExisting = true)
            }
            return Result.failure()
        }

        val passwordChars = preferences.readAutoBackupPasswordChars()
        if (passwordChars == null || passwordChars.size < 6) {
            passwordChars?.let { Arrays.fill(it, '\u0000') }
            val msg = "Chưa thiết lập hoặc không thể giải mã mật khẩu sao lưu tự động."
            preferences.recordAutoBackupResult(
                timestamp = now,
                monthKey = null,
                fileName = null,
                status = BackupHistoryStatus.FAILURE,
                message = msg
            )
            postNotification(
                title = "Sao lưu tự động thất bại",
                body = msg,
                isError = true
            )
            return Result.failure()
        }

        val treeUri = Uri.parse(treeUriString)
        val result = backupRestoreManager.exportEncryptedBackupToFolder(
            treeUri = treeUri,
            subfolderPath = settings.subfolderPath,
            password = passwordChars,
            isAutoBackup = true
        )

        return result.fold(
            onSuccess = { summary ->
                val targetName = settings.folderDisplayPath ?: "thư mục đã chọn"
                val okMsg = "${summary.eventCount} sự kiện • ${summary.photoCount} ảnh → $targetName"
                preferences.recordAutoBackupResult(
                    timestamp = now,
                    monthKey = if (isManualTrigger) null else currentMonthKey,
                    fileName = summary.fileName,
                    status = BackupHistoryStatus.SUCCESS,
                    message = okMsg
                )
                postNotification(
                    title = "Sao lưu tự động MEMENTO thành công",
                    body = "Đã lưu ${summary.fileName ?: "bản sao lưu"} (${summary.eventCount} sự kiện, ${summary.photoCount} ảnh).",
                    isError = false
                )
                val updated = preferences.settingsFlow.first().autoBackup
                if (updated.isEnabled) {
                    scheduler.syncSchedule(updated, replaceExisting = true)
                }
                Result.success()
            },
            onFailure = { err ->
                val errMsg = err.localizedMessage ?: "Không thể ghi bản sao lưu lên thư mục đích."
                if (!isManualTrigger && runAttemptCount < MAX_RETRY_ATTEMPTS) {
                    Result.retry()
                } else {
                    preferences.recordAutoBackupResult(
                        timestamp = now,
                        monthKey = null,
                        fileName = null,
                        status = BackupHistoryStatus.FAILURE,
                        message = errMsg
                    )
                    postNotification(
                        title = "Sao lưu tự động MEMENTO thất bại",
                        body = errMsg,
                        isError = true
                    )
                    val updated = preferences.settingsFlow.first().autoBackup
                    if (updated.isEnabled) {
                        scheduler.syncSchedule(updated, replaceExisting = true)
                    }
                    Result.failure()
                }
            }
        )
    }

    private fun postNotification(title: String, body: String, isError: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                applicationContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Sao lưu tự động MEMENTO",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Thông báo kết quả sao lưu tự động hàng tháng"
            }
            manager.createNotificationChannel(channel)
        }

        val launchIntent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            applicationContext,
            1001,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher_round)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setPriority(if (isError) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .build()

        manager.notify(NOTIFICATION_ID, notification)
    }

    companion object {
        const val KEY_IS_MANUAL_TRIGGER = "is_manual_trigger"
        private const val MAX_RETRY_ATTEMPTS = 2
        private const val CHANNEL_ID = "memento_auto_backup_channel"
        private const val NOTIFICATION_ID = 4201
    }
}
