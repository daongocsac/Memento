package com.example

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.ImportanceLevel
import com.example.data.local.MementoDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28, 36])
class ExampleRobolectricTest {

  @After
  fun tearDownDb() {
    MementoDatabase.closeInstance()
  }

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("DANSARY", appName)
  }

  @Test
  fun `backup and restore succeeds with active database and observers without table lock`(): Unit = runBlocking {
    val app = ApplicationProvider.getApplicationContext<MementoApplication>()
    val container = app.container
    val repo = container.repository
    val manager = container.backupRestoreManager

    // Wait for MementoApplication startup initialization to finish cleanly
    repo.ensureDefaultCategories()
    assertTrue(repo.observeCategories().first().isNotEmpty())

    val savedId = repo.saveNewEvent(
      title = "Kỷ niệm giả lập",
      description = "Kiểm tra sao lưu và phục hồi không bị khóa bảng",
      eventDate = 1_760_000_000_000L,
      eventTime = "08:30",
      categoryId = 1L,
      importance = ImportanceLevel.IMPORTANT,
      attachments = emptyList()
    )
    assertTrue(savedId > 0L)

    // Keep an active Room Flow collector running just like BackupRestoreViewModel / JournalViewModel
    val collectorJob = launch {
      repo.observeAllEvents().collect { }
    }

    val backupFile = File(app.cacheDir, "test_emulator_backup.memento").apply { delete() }
    val backupUri = Uri.fromFile(backupFile)
    val exportRes = manager.exportEncryptedBackup(backupUri, "Secret123!".toCharArray())
    assertTrue("Export failed: ${exportRes.exceptionOrNull()}", exportRes.isSuccess)
    assertEquals(1, exportRes.getOrThrow().eventCount)

    // Mutate live DB (simulating fresh emulator state with different data)
    repo.saveNewEvent(
      title = "Sự kiện tạm thời",
      description = "Sẽ bị thay thế khi phục hồi",
      eventDate = 1_760_100_000_000L,
      eventTime = null,
      categoryId = null,
      importance = ImportanceLevel.NORMAL,
      attachments = emptyList()
    )
    assertEquals(2, repo.observeAllEvents().first().size)

    // Inspect, decrypt, prepare, and commit restore while Room + Flow collector are open
    val inspectRes = manager.inspectBackupFile(backupUri)
    assertTrue("Inspect failed: ${inspectRes.exceptionOrNull()}", inspectRes.isSuccess)

    val prepareRes = manager.decryptAndPrepareRestore(inspectRes.getOrThrow(), "Secret123!".toCharArray())
    assertTrue("Prepare failed: ${prepareRes.exceptionOrNull()}", prepareRes.isSuccess)

    val commitRes = manager.commitPreparedRestore(prepareRes.getOrThrow())
    assertTrue("Restore commit failed: ${commitRes.exceptionOrNull()}", commitRes.isSuccess)
    assertEquals(1, commitRes.getOrThrow().eventCount)

    val restoredEvents = repo.observeAllEvents().first()
    assertEquals(1, restoredEvents.size)
    assertEquals("Kỷ niệm giả lập", restoredEvents.first().event.title)

    collectorJob.cancel()
    backupFile.delete()
  }

  @Test
  fun `main activity launches and fonts load without crash`() {
    val controller = org.robolectric.Robolectric.buildActivity(MainActivity::class.java).setup()
    val activity = controller.get()
    assertTrue(activity.window != null)
    controller.pause().stop().destroy()
  }
}
