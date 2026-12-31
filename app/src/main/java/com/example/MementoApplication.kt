package com.example

import android.app.Application
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.room.withTransaction
import com.example.data.backup.MonthlyBackupScheduler
import com.example.data.local.MementoDatabase
import com.example.data.preferences.MementoPreferences
import com.example.data.repository.MementoRepository
import com.example.data.storage.BackupRestoreManager
import com.example.data.storage.MediaStorageManager
import com.example.editorial.PublicationManager
import com.example.security.AppLockController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class AppContainer(application: Application) {
    private val databaseProvider: () -> MementoDatabase = { MementoDatabase.getInstance(application) }

    val mediaStorageManager: MediaStorageManager = MediaStorageManager(application)
    val preferences: MementoPreferences = MementoPreferences(application)
    val appLockController: AppLockController = AppLockController()
    val monthlyBackupScheduler: MonthlyBackupScheduler = MonthlyBackupScheduler(application)
    val publicationManager: PublicationManager = PublicationManager(application)
    val repository: MementoRepository = MementoRepository(
        eventDaoProvider = { databaseProvider().eventDao() },
        categoryDaoProvider = { databaseProvider().categoryDao() },
        mediaStorageManager = mediaStorageManager,
        transactionRunner = { block ->
            databaseProvider().withTransaction { block() }
        }
    )
    val backupRestoreManager: BackupRestoreManager = BackupRestoreManager(
        context = application,
        databaseProvider = databaseProvider,
        mediaStorageManager = mediaStorageManager,
        preferences = preferences,
        onDatabaseReplaced = {
            repository.notifyDatabaseReplaced()
        }
    )
}

class MementoApplication : Application() {
    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        appScope.launch {
            container.repository.ensureDefaultCategories()
            val settings = container.preferences.settingsFlow.first()
            if (settings.autoBackup.isEnabled && settings.autoBackup.isReadyToRun) {
                container.monthlyBackupScheduler.syncSchedule(
                    settings = settings.autoBackup,
                    replaceExisting = false
                )
            }
        }

        ProcessLifecycleOwner.get().lifecycle.addObserver(
            object : DefaultLifecycleObserver {
                override fun onStop(owner: LifecycleOwner) {
                    container.appLockController.onAppBackgrounded()
                }

                override fun onStart(owner: LifecycleOwner) {
                    appScope.launch {
                        val settings = container.preferences.settingsFlow.first()
                        container.appLockController.onAppForegrounded(
                            isPinLockEnabled = settings.isPinLockEnabled,
                            timeout = settings.autoLockTimeout
                        )
                    }
                }
            }
        )
    }
}
