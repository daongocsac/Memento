package com.example.data.backup

import android.content.Context
import android.net.Uri
import androidx.work.Constraints
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.example.data.preferences.AutoBackupSettingsState
import java.util.Calendar
import java.util.TimeZone
import java.util.concurrent.TimeUnit

object MonthlyBackupSchedulerCalculator {
    const val DEFAULT_RUN_HOUR = 21
    const val DEFAULT_RUN_MINUTE = 0

    data class NextRunSchedule(
        val targetEpochMillis: Long,
        val delayMillis: Long,
        val targetMonthKey: String
    )

    fun formatMonthKey(year: Int, monthOneBased: Int): String = "$year-$monthOneBased"

    fun computeMonthKey(
        epochMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): String {
        val cal = Calendar.getInstance(timeZone).apply { timeInMillis = epochMillis }
        return formatMonthKey(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
    }

    fun computeNextLastDayOfMonthSchedule(
        nowMillis: Long,
        lastCompletedMonthKey: String? = null,
        timeZone: TimeZone = TimeZone.getDefault(),
        preferredHour: Int = DEFAULT_RUN_HOUR,
        preferredMinute: Int = DEFAULT_RUN_MINUTE
    ): NextRunSchedule {
        val nowCal = Calendar.getInstance(timeZone).apply { timeInMillis = nowMillis }
        val currentYear = nowCal.get(Calendar.YEAR)
        val currentMonthZeroBased = nowCal.get(Calendar.MONTH)
        val currentMonthKey = formatMonthKey(currentYear, currentMonthZeroBased + 1)
        val todayDay = nowCal.get(Calendar.DAY_OF_MONTH)
        val maxDayThisMonth = nowCal.getActualMaximum(Calendar.DAY_OF_MONTH)

        val targetCal = Calendar.getInstance(timeZone).apply {
            clear()
            set(Calendar.YEAR, currentYear)
            set(Calendar.MONTH, currentMonthZeroBased)
            set(Calendar.DAY_OF_MONTH, maxDayThisMonth)
            set(Calendar.HOUR_OF_DAY, preferredHour)
            set(Calendar.MINUTE, preferredMinute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        val shouldMoveToNextMonth = when {
            lastCompletedMonthKey == currentMonthKey -> true
            todayDay == maxDayThisMonth && nowMillis > targetCal.timeInMillis -> {
                return NextRunSchedule(
                    targetEpochMillis = nowMillis,
                    delayMillis = 0L,
                    targetMonthKey = currentMonthKey
                )
            }
            else -> false
        }

        if (shouldMoveToNextMonth) {
            targetCal.set(Calendar.DAY_OF_MONTH, 1)
            targetCal.add(Calendar.MONTH, 1)
            val nextMaxDay = targetCal.getActualMaximum(Calendar.DAY_OF_MONTH)
            targetCal.set(Calendar.DAY_OF_MONTH, nextMaxDay)
            targetCal.set(Calendar.HOUR_OF_DAY, preferredHour)
            targetCal.set(Calendar.MINUTE, preferredMinute)
            targetCal.set(Calendar.SECOND, 0)
            targetCal.set(Calendar.MILLISECOND, 0)
        }

        val targetMillis = targetCal.timeInMillis
        val targetMonthKey = formatMonthKey(
            targetCal.get(Calendar.YEAR),
            targetCal.get(Calendar.MONTH) + 1
        )
        return NextRunSchedule(
            targetEpochMillis = targetMillis,
            delayMillis = (targetMillis - nowMillis).coerceAtLeast(0L),
            targetMonthKey = targetMonthKey
        )
    }
}

class MonthlyBackupScheduler(private val context: Context) {

    fun syncSchedule(settings: AutoBackupSettingsState, replaceExisting: Boolean = true) {
        val workManager = WorkManager.getInstance(context)
        if (!settings.isEnabled || !settings.isReadyToRun) {
            workManager.cancelUniqueWork(UNIQUE_MONTHLY_WORK_NAME)
            return
        }

        val schedule = MonthlyBackupSchedulerCalculator.computeNextLastDayOfMonthSchedule(
            nowMillis = System.currentTimeMillis(),
            lastCompletedMonthKey = settings.lastRunMonthKey
        )

        val constraints = Constraints.Builder()
            .setRequiredNetworkType(
                if (settings.requireNetwork) NetworkType.CONNECTED else NetworkType.NOT_REQUIRED
            )
            .setRequiresStorageNotLow(true)
            .build()

        val inputData = Data.Builder()
            .putBoolean(MonthlyBackupWorker.KEY_IS_MANUAL_TRIGGER, false)
            .build()

        val request = OneTimeWorkRequestBuilder<MonthlyBackupWorker>()
            .setInitialDelay(schedule.delayMillis, TimeUnit.MILLISECONDS)
            .setConstraints(constraints)
            .setInputData(inputData)
            .addTag(TAG_AUTO_BACKUP)
            .build()

        workManager.enqueueUniqueWork(
            UNIQUE_MONTHLY_WORK_NAME,
            if (replaceExisting) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP,
            request
        )
    }

    fun cancelSchedule() {
        WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_MONTHLY_WORK_NAME)
    }

    fun hasPersistedFolderWritePermission(treeUriString: String?): Boolean {
        if (treeUriString.isNullOrBlank()) return false
        val uri = runCatching { Uri.parse(treeUriString) }.getOrNull() ?: return false
        return context.contentResolver.persistedUriPermissions.any { perm ->
            perm.uri == uri && perm.isWritePermission
        }
    }

    companion object {
        const val UNIQUE_MONTHLY_WORK_NAME = "memento_monthly_last_day_backup"
        const val TAG_AUTO_BACKUP = "memento_auto_backup"
    }
}
