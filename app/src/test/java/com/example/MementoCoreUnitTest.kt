package com.example

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import com.example.data.local.CategoryDao
import com.example.data.local.CategoryEntity
import com.example.data.local.EventDao
import com.example.data.local.EventEntity
import com.example.data.local.EventWithCategory
import com.example.data.local.ImportanceLevel
import com.example.data.local.MementoConverters
import com.example.data.local.MementoDatabase
import com.example.data.repository.MementoRepository
import com.example.data.storage.PhotoStorage
import com.example.ui.screens.editor.EventEditorViewModel
import com.example.ui.screens.journal.JournalViewModel
import com.example.util.VietnameseDateTimeUtils
import com.example.util.formatTearOffDateParts
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MementoCoreUnitTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setupDispatcher() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun resetDispatcher() {
        Dispatchers.resetMain()
    }

    private class FakeCategoryDao : CategoryDao {
        private val items = MutableStateFlow<List<CategoryEntity>>(emptyList())
        private var nextId = 1L

        override fun observeAllCategories(): Flow<List<CategoryEntity>> = items

        override suspend fun getAllCategoriesOnce(): List<CategoryEntity> = items.value

        override suspend fun getCategoryById(id: Long): CategoryEntity? =
            items.value.firstOrNull { it.id == id }

        override suspend fun countCategories(): Int = items.value.size

        override suspend fun insertCategory(category: CategoryEntity): Long {
            val assignedId = if (category.id == 0L) nextId++ else category.id
            val stored = category.copy(id = assignedId)
            items.value = items.value.filterNot { it.id == assignedId } + stored
            return assignedId
        }

        override suspend fun insertCategories(categories: List<CategoryEntity>) {
            categories.forEach { insertCategory(it) }
        }

        override suspend fun updateCategory(category: CategoryEntity) {
            items.value = items.value.map { if (it.id == category.id) category else it }
        }

        override suspend fun deleteCategoryById(id: Long) {
            items.value = items.value.filterNot { it.id == id }
        }

        override suspend fun deleteAllCategories() {
            items.value = emptyList()
        }
    }

    private class FakeEventDao(private val categoryDao: FakeCategoryDao) : EventDao {
        private val events = MutableStateFlow<List<EventEntity>>(emptyList())
        private var nextId = 1L

        private fun combineWithCategories(flow: Flow<List<EventEntity>>): Flow<List<EventWithCategory>> {
            return combine(flow, categoryDao.observeAllCategories()) { evList, cats ->
                val catMap = cats.associateBy { it.id }
                evList.map { ev -> EventWithCategory(ev, ev.categoryId?.let { catMap[it] }) }
            }
        }

        private fun sortChronological(list: List<EventEntity>): List<EventEntity> {
            return list.sortedWith(
                compareByDescending<EventEntity> { it.eventDate }
                    .thenBy { it.eventTime == null }
                    .thenByDescending { it.eventTime ?: "" }
                    .thenByDescending { it.createdAt }
            )
        }

        override fun observeAllEventsWithCategory(): Flow<List<EventWithCategory>> =
            combineWithCategories(events.map { sortChronological(it) })

        override fun observeEventsByDate(eventDate: Long): Flow<List<EventWithCategory>> =
            combineWithCategories(events.map { list ->
                list.filter { it.eventDate == eventDate }
                    .sortedWith(
                        compareBy<EventEntity> { it.eventTime == null }
                            .thenBy { it.eventTime ?: "" }
                            .thenByDescending { it.createdAt }
                    )
            })

        override fun observeEventsInRange(startDate: Long, endDate: Long): Flow<List<EventWithCategory>> =
            combineWithCategories(events.map { list ->
                sortChronological(list.filter { it.eventDate in startDate..endDate })
            })

        override fun observeEventById(eventId: Long): Flow<EventWithCategory?> =
            combineWithCategories(events.map { list -> list.filter { it.id == eventId } })
                .map { it.firstOrNull() }

        override suspend fun getEventById(eventId: Long): EventWithCategory? {
            val ev = events.value.firstOrNull { it.id == eventId } ?: return null
            val cat = ev.categoryId?.let { categoryDao.getCategoryById(it) }
            return EventWithCategory(ev, cat)
        }

        override suspend fun getAllEventsOnce(): List<EventEntity> = events.value

        override fun searchEvents(
            query: String,
            categoryId: Long?,
            importance: String?,
            startDate: Long?,
            endDate: Long?
        ): Flow<List<EventWithCategory>> = combineWithCategories(events).map { list ->
            val q = query.trim().lowercase()
            list.filter { item ->
                val ev = item.event
                val matchesQuery = q.isEmpty() ||
                    ev.title.lowercase().contains(q) ||
                    ev.description.lowercase().contains(q) ||
                    ev.searchableDate.lowercase().contains(q) ||
                    (ev.eventTime?.lowercase()?.contains(q) == true) ||
                    (item.category?.name?.lowercase()?.contains(q) == true) ||
                    ev.importance.labelVi.lowercase().contains(q)
                val matchesCat = categoryId == null || ev.categoryId == categoryId
                val matchesImp = importance == null || ev.importance.storageKey == importance
                val matchesStart = startDate == null || ev.eventDate >= startDate
                val matchesEnd = endDate == null || ev.eventDate <= endDate
                matchesQuery && matchesCat && matchesImp && matchesStart && matchesEnd
            }.sortedByDescending { it.event.eventDate }
        }

        override suspend fun insertEvent(event: EventEntity): Long {
            val assignedId = if (event.id == 0L) nextId++ else event.id
            val stored = event.copy(id = assignedId)
            events.value = events.value.filterNot { it.id == assignedId } + stored
            return assignedId
        }

        override suspend fun insertEvents(events: List<EventEntity>) {
            events.forEach { insertEvent(it) }
        }

        override suspend fun updateEvent(event: EventEntity) {
            events.value = events.value.map { if (it.id == event.id) event else it }
        }

        override suspend fun deleteEventById(eventId: Long) {
            events.value = events.value.filterNot { it.id == eventId }
        }

        override suspend fun deleteAllEvents() {
            events.value = emptyList()
        }
    }

    private class FakePhotoStorage : PhotoStorage {
        val deletedPaths = mutableListOf<String>()
        override suspend fun copyUrisToInternalStorage(uris: List<Uri>): List<String> = emptyList()
        override suspend fun deleteFiles(paths: List<String>) {
            deletedPaths.addAll(paths)
        }
    }

    private fun createTestRepository(): Triple<MementoRepository, FakePhotoStorage, FakeCategoryDao> {
        val catDao = FakeCategoryDao()
        val evDao = FakeEventDao(catDao)
        val storage = FakePhotoStorage()
        return Triple(MementoRepository(evDao, catDao, storage), storage, catDao)
    }

    @Test
    fun defaultCategoriesContainAllEightVietnameseCategories() {
        val defaults = MementoDatabase.defaultCategories
        assertEquals(8, defaults.size)
        val names = defaults.map { it.name }.toSet()
        assertTrue(
            names.containsAll(
                listOf("Công việc", "Gia đình", "Bạn bè", "Cá nhân", "Công tác", "Học tập", "Sức khỏe", "Khác")
            )
        )
    }

    @Test
    fun importanceLevelRoundTripPreservesAllThreeVietnameseLevels() {
        val converters = MementoConverters()
        ImportanceLevel.entries.forEach { level ->
            val stored = converters.fromImportance(level)
            assertEquals(level, converters.toImportance(stored))
        }
        assertEquals("Thông thường", ImportanceLevel.NORMAL.labelVi)
        assertEquals("Quan trọng", ImportanceLevel.IMPORTANT.labelVi)
        assertEquals("Rất quan trọng", ImportanceLevel.VERY_IMPORTANT.labelVi)
    }

    @Test
    fun vietnameseDateFormattingMonthGridAndTodayInHistoryWorkCorrectly() {
        val date = VietnameseDateTimeUtils.dateToUtcMidnightMillis(2026, 12, 13)
        assertEquals("13/12/2026", VietnameseDateTimeUtils.formatDateDdMmYyyy(date))
        assertEquals("Chủ Nhật", VietnameseDateTimeUtils.getVietnameseWeekdayFull(date))
        assertEquals("Chủ Nhật, 13/12/2026", VietnameseDateTimeUtils.formatFullDateVi(date))
        assertEquals("09:05", VietnameseDateTimeUtils.formatTime24h(9, 5))
        assertEquals(14 to 30, VietnameseDateTimeUtils.parseTime24h("14:30"))
        assertNull(VietnameseDateTimeUtils.parseTime24h("25:00"))

        val prevYearSameDay = VietnameseDateTimeUtils.dateToUtcMidnightMillis(2024, 12, 13)
        assertTrue(VietnameseDateTimeUtils.isSameMonthDayPreviousYear(prevYearSameDay, date))
        assertFalse(VietnameseDateTimeUtils.isSameMonthDayPreviousYear(date, date))
        assertEquals(
            "2 năm trước • 13/12/2024",
            VietnameseDateTimeUtils.yearsAgoLabelVi(prevYearSameDay, date)
        )

        val dec2026Cells = VietnameseDateTimeUtils.buildMonthGridDays(2026, 12)
        assertEquals(35, dec2026Cells.size)
        assertNull(dec2026Cells.first())
        assertEquals(1, dec2026Cells[1]?.dayOfMonth)
        assertEquals(31, dec2026Cells.filterNotNull().last().dayOfMonth)

        val sameYearParts = VietnameseDateTimeUtils.formatTearOffDateParts(date, date)
        assertEquals("13", sameYearParts.dayText)
        assertEquals("THG 12", sameYearParts.monthText)
        assertEquals("C.Nhật", sameYearParts.weekdayShortText)
        assertNull(sameYearParts.yearText)

        val pastYearParts = VietnameseDateTimeUtils.formatTearOffDateParts(prevYearSameDay, date)
        assertEquals("2024", pastYearParts.yearText)

        val friday = VietnameseDateTimeUtils.dateToUtcMidnightMillis(2026, 12, 18)
        assertEquals(
            "Thứ Sáu, 18/12/2026, 15:00",
            VietnameseDateTimeUtils.formatJournalPostTimestampVi(friday, "15:00", 1_766_000_000_000L)
        )
        val fallbackLabel = VietnameseDateTimeUtils.formatJournalPostTimestampVi(friday, null, 1_766_000_000_000L)
        assertTrue(fallbackLabel.startsWith("Thứ Sáu, 18/12/2026, "))
    }

    @Test
    fun fullCrudLifecyclePreservesCreatedAtAndCleansUpPhotos() = runTest {
        val (repo, storage, _) = createTestRepository()
        repo.ensureDefaultCategories()

        val customCatId = repo.addCategory("Du lịch", "trip", 0xFF0369A1)
        val eventDate = VietnameseDateTimeUtils.dateToUtcMidnightMillis(2026, 10, 20)

        // CREATE
        val eventId = repo.saveNewEvent(
            title = "Chuyến đi Đà Lạt",
            description = "Nghỉ dưỡng cuối tuần cùng gia đình",
            eventDate = eventDate,
            eventTime = null,
            categoryId = customCatId,
            importance = ImportanceLevel.IMPORTANT,
            attachments = listOf("/files/photo1.jpg", "/files/photo2.jpg")
        )

        // READ
        val created = repo.getEventById(eventId)
        assertNotNull(created)
        assertEquals("Chuyến đi Đà Lạt", created!!.event.title)
        assertNull(created.event.eventTime)
        assertEquals("Du lịch", created.category?.name)
        val originalCreatedAt = created.event.createdAt

        Thread.sleep(15)

        // UPDATE (removes photo2, preserves createdAt, updates updatedAt)
        repo.updateExistingEvent(
            existing = created.event,
            title = "Chuyến đi Đà Lạt (Đáng nhớ)",
            description = "Bổ sung ảnh và ghi chú",
            eventDate = eventDate,
            eventTime = "07:30",
            categoryId = customCatId,
            importance = ImportanceLevel.VERY_IMPORTANT,
            attachments = listOf("/files/photo1.jpg")
        )

        val updated = repo.getEventById(eventId)!!
        assertEquals(originalCreatedAt, updated.event.createdAt)
        assertTrue(updated.event.updatedAt > originalCreatedAt)
        assertEquals("07:30", updated.event.eventTime)
        assertEquals(listOf("/files/photo2.jpg"), storage.deletedPaths)

        // SEARCH
        val searchMatches = repo.searchEvents("Đà Lạt", customCatId, ImportanceLevel.VERY_IMPORTANT, null, null).first()
        assertEquals(1, searchMatches.size)

        // DELETE
        repo.deleteEvent(updated.event)
        assertNull(repo.getEventById(eventId))
        assertTrue(storage.deletedPaths.contains("/files/photo1.jpg"))
    }

    @Test
    fun journalViewModelComputesTodayInHistoryAndChronologicalGroups() = runTest {
        val (repo, _, _) = createTestRepository()
        repo.ensureDefaultCategories()

        val today = VietnameseDateTimeUtils.todayUtcMidnightMillis()
        val (todayY, todayM, todayD) = VietnameseDateTimeUtils.getYearMonthDayUtc(today)
        val oneYearAgo = VietnameseDateTimeUtils.dateToUtcMidnightMillis(todayY - 1, todayM, todayD)

        repo.saveNewEvent("Kỷ niệm năm ngoái", "", oneYearAgo, "10:00", null, ImportanceLevel.IMPORTANT, emptyList())
        repo.saveNewEvent("Việc hôm nay", "", today, null, null, ImportanceLevel.NORMAL, emptyList())

        val vm = JournalViewModel(repo)
        val state = vm.uiState.first { !it.isLoading }

        assertEquals(2, state.totalCount)
        assertEquals(2, state.groups.size)
        assertEquals(today, state.groups.first().eventDate)
        assertEquals(1, state.todayInHistory.size)
        assertEquals("Kỷ niệm năm ngoái", state.todayInHistory.first().item.event.title)
        assertTrue(state.todayInHistory.first().yearsAgoLabel.startsWith("1 năm trước"))
    }

    @Test
    fun editorViewModelTracksUnsavedChangesAndRestoresSavedStateDraft() = runTest {
        val (repo, _, _) = createTestRepository()
        val handle = SavedStateHandle()
        val vm = EventEditorViewModel(repo, handle, null, null)
        advanceUntilIdle()

        assertFalse(vm.uiState.value.hasUnsavedChanges)

        // Attempt save with blank title triggers validation
        var savedCalled = false
        vm.saveEvent { savedCalled = true }
        assertFalse(savedCalled)
        assertNotNull(vm.uiState.value.titleError)

        // Typing title marks draft dirty and saves into SavedStateHandle
        vm.onTitleChange("Họp đầu tuần")
        vm.onDescriptionChange("Nội dung ghi chú")
        assertTrue(vm.uiState.value.hasUnsavedChanges)
        assertNull(vm.uiState.value.titleError)

        // Simulate Activity recreation restoring from the same SavedStateHandle
        val recreatedVm = EventEditorViewModel(repo, handle, null, null)
        advanceUntilIdle()
        assertEquals("Họp đầu tuần", recreatedVm.uiState.value.title)
        assertEquals("Nội dung ghi chú", recreatedVm.uiState.value.description)
        assertTrue(recreatedVm.uiState.value.hasUnsavedChanges)
    }

    @Test
    fun journalViewModelCapsDefaultHomeAndSupportsCategoryMonthYearFilters() = runTest {
        val (repo, _, _) = createTestRepository()
        val workCatId = repo.addCategory("Công việc", "work", 0xFF0E7490)
        val familyCatId = repo.addCategory("Gia đình", "home", 0xFF15803D)

        // Create 55 daily events across 2 years: 30 in Nov 2025, 25 in Dec 2026
        for (day in 1..30) {
            val date = VietnameseDateTimeUtils.dateToUtcMidnightMillis(2025, 11, day)
            val catId = if (day % 2 == 0) workCatId else familyCatId
            repo.saveNewEvent("Ngày 11/$day", "", date, null, catId, ImportanceLevel.NORMAL, emptyList())
        }
        for (day in 1..25) {
            val date = VietnameseDateTimeUtils.dateToUtcMidnightMillis(2026, 12, day)
            val catId = if (day <= 5) null else workCatId
            repo.saveNewEvent("Ngày 12/$day", "", date, null, catId, ImportanceLevel.NORMAL, emptyList())
        }

        val vm = JournalViewModel(repo)
        val initial = vm.uiState.first { !it.isLoading }

        // Default "Tất cả" caps at 25 most recent events while reporting all 55 in counts/dropdowns
        assertEquals(55, initial.totalCount)
        assertEquals(JournalViewModel.DEFAULT_HOME_MAX_EVENTS, initial.displayedCount)
        assertTrue(initial.isDefaultHomeCapped)
        assertFalse(initial.isFiltered)
        assertEquals(25, initial.groups.sumOf { it.events.size })
        assertFalse(initial.hasMoreGroups)
        assertTrue(initial.availableMonths.isEmpty()) // Year must be selected first
        assertEquals(2, initial.availableYears.size)
        assertEquals(3, initial.availableCategories.size) // Công việc, Gia đình, Không phân loại

        // Attempting to select month before selecting year is ignored
        vm.selectMonth(11)
        advanceUntilIdle()
        assertNull(vm.uiState.value.selectedMonth)

        // Select Year 2025 -> unlocks all 12 months for 2025, displays all 30 events of 2025
        vm.selectYear(2025)
        val year2025 = vm.uiState.first { it.selectedYear == 2025 }
        assertEquals(12, year2025.availableMonths.size)
        assertEquals(30, year2025.availableMonths.first { it.month == 11 }.eventCount)
        assertEquals(0, year2025.availableMonths.first { it.month == 1 }.eventCount)
        assertEquals(30, year2025.displayedCount)

        // Select Month 11 while Year 2025 remains selected -> 30 events uncapped
        vm.selectMonth(11)
        val novOnly = vm.uiState.first { it.selectedYear == 2025 && it.selectedMonth == 11 }
        assertTrue(novOnly.isFiltered)
        assertFalse(novOnly.isDefaultHomeCapped)
        assertEquals(30, novOnly.displayedCount)
        assertEquals(30, novOnly.groups.size)

        // Switch Year to 2026 -> clears month, unlocks 12 months for 2026, shows 25 events from 2026
        vm.selectYear(2026)
        val year2026 = vm.uiState.first { it.selectedYear == 2026 }
        assertNull(year2026.selectedMonth)
        assertEquals(12, year2026.availableMonths.size)
        assertEquals(25, year2026.availableMonths.first { it.month == 12 }.eventCount)
        assertEquals(25, year2026.displayedCount)

        // Combine Year 2026 + Category "Không phân loại" -> 5 events
        vm.selectCategory(JournalViewModel.UNCATEGORIZED_CATEGORY_ID)
        val yearUncat = vm.uiState.first {
            it.selectedYear == 2026 && it.selectedCategoryId == JournalViewModel.UNCATEGORIZED_CATEGORY_ID
        }
        assertEquals(5, yearUncat.displayedCount)

        // Reset via selectAll() restores 25-event smooth home cap & clears month list
        vm.selectAll()
        val allAgain = vm.uiState.first { !it.isFiltered }
        assertEquals(55, allAgain.totalCount)
        assertEquals(JournalViewModel.DEFAULT_HOME_MAX_EVENTS, allAgain.displayedCount)
        assertTrue(allAgain.isDefaultHomeCapped)
        assertTrue(allAgain.availableMonths.isEmpty())
    }

    @Test
    fun editorViewModelSupportsUnlimitedDescriptionBeyondBundleLimit() = runTest {
        val (repo, _, _) = createTestRepository()
        val handle = SavedStateHandle()
        val vm = EventEditorViewModel(repo, handle, null, null)
        advanceUntilIdle()

        val longText = "A".repeat(120_000)
        vm.onTitleChange("Nhật ký dài")
        vm.onDescriptionChange(longText)

        assertEquals(120_000, vm.uiState.value.description.length)
        var savedId: Long? = null
        vm.saveEvent { savedId = 1L }
        advanceUntilIdle()
        assertNotNull(savedId)
        val all = repo.observeAllEvents().first()
        assertEquals(120_000, all.first().event.description.length)
    }

    @Test
    fun eventCompletionToggleRecordsTimestampAndSurvivesEdits() = runTest {
        val (repo, _, _) = createTestRepository()
        val today = VietnameseDateTimeUtils.todayUtcMidnightMillis()
        val id = repo.saveNewEvent("Hoàn tất hồ sơ", "Chi tiết", today, "09:00", null, ImportanceLevel.IMPORTANT, emptyList())

        val detailVm = com.example.ui.screens.detail.EventDetailViewModel(repo, id)
        val initial = detailVm.uiState.first { !it.isLoading }
        assertNull(initial.eventWithCategory?.event?.completedAt)

        // Check completion
        detailVm.toggleCompleted(true)
        val completedState = detailVm.uiState.first { it.eventWithCategory?.event?.completedAt != null }
        val completedAt = completedState.eventWithCategory!!.event.completedAt!!

        // Editing title preserves completedAt
        repo.updateExistingEvent(
            existing = completedState.eventWithCategory.event,
            title = "Hoàn tất hồ sơ (đã nộp)",
            description = "Chi tiết",
            eventDate = today,
            eventTime = "09:00",
            categoryId = null,
            importance = ImportanceLevel.IMPORTANT,
            attachments = emptyList()
        )
        val afterEdit = detailVm.uiState.first { it.eventWithCategory?.event?.title == "Hoàn tất hồ sơ (đã nộp)" }
        assertEquals(completedAt, afterEdit.eventWithCategory?.event?.completedAt)

        // Uncheck completion clears completedAt
        detailVm.toggleCompleted(false)
        val cleared = detailVm.uiState.first { it.eventWithCategory?.event?.completedAt == null }
        assertNull(cleared.eventWithCategory?.event?.completedAt)
    }

    @Test
    fun photoExportHelperResolvesMimeExtensionsAndDisplayNames() {
        val jpgFile = java.io.File("sample_photo.jpg")
        val pngFile = java.io.File("sample_photo.PNG")
        val webpFile = java.io.File("sample_photo.webp")
        val gifFile = java.io.File("sample_photo.gif")

        assertEquals("image/jpeg" to "jpg", com.example.data.storage.PhotoExportHelper.resolveMimeAndExtension(jpgFile))
        assertEquals("image/png" to "png", com.example.data.storage.PhotoExportHelper.resolveMimeAndExtension(pngFile))
        assertEquals("image/webp" to "webp", com.example.data.storage.PhotoExportHelper.resolveMimeAndExtension(webpFile))
        assertEquals("image/gif" to "gif", com.example.data.storage.PhotoExportHelper.resolveMimeAndExtension(gifFile))

        val singleName = com.example.data.storage.PhotoExportHelper.buildExportFileName(pngFile, 1_760_000_000_000L)
        val multiName = com.example.data.storage.PhotoExportHelper.buildExportFileName(jpgFile, 1_760_000_000_000L, index = 2)
        assertTrue(singleName.startsWith("DANSARY_") && singleName.endsWith(".png"))
        assertTrue(multiName.startsWith("DANSARY_") && multiName.endsWith("_2.jpg"))
    }

    @Test
    fun mementoRichTextParsesBlocksInlineStylesAndToolbarEditsSafely() {
        val sample = """
            # Kỷ niệm mùa thu
            ## Buổi sáng ở Đà Lạt
            > Không khí se lạnh nhưng lòng thật ấm áp.
            > Tách cà phê bên đồi thông.

            - Dạo bộ quanh hồ
            * Chụp ảnh bình minh

            Hôm nay là **ngày thật đẹp** với *những dòng chữ* và dấu * chưa đóng.
        """.trimIndent()

        val blocks = com.example.util.MementoRichText.parseBlocks(sample)
        assertEquals(6, blocks.size)
        assertEquals(com.example.util.RichTextBlock.Heading(1, "Kỷ niệm mùa thu"), blocks[0])
        assertEquals(com.example.util.RichTextBlock.Heading(2, "Buổi sáng ở Đà Lạt"), blocks[1])
        assertTrue(blocks[2] is com.example.util.RichTextBlock.Quote)
        assertEquals(com.example.util.RichTextBlock.Bullet("Dạo bộ quanh hồ"), blocks[3])
        assertEquals(com.example.util.RichTextBlock.Bullet("Chụp ảnh bình minh"), blocks[4])
        assertTrue(blocks[5] is com.example.util.RichTextBlock.Paragraph)

        val inline = com.example.util.MementoRichText.parseInlineAnnotatedString(
            "Hôm nay **rất vui** và *ấm áp* cùng dấu * lẻ"
        )
        assertEquals("Hôm nay rất vui và ấm áp cùng dấu * lẻ", inline.text)
        assertTrue(inline.spanStyles.any { it.item.fontWeight == androidx.compose.ui.text.font.FontWeight.Bold })
        assertTrue(inline.spanStyles.any { it.item.fontStyle == androidx.compose.ui.text.font.FontStyle.Italic })

        val preview = com.example.util.MementoRichText.toPlainPreviewText(sample)
        assertFalse(preview.contains("**"))
        assertFalse(preview.contains("## "))
        assertTrue(preview.contains("• Dạo bộ quanh hồ"))
        assertTrue(preview.contains("“Không khí se lạnh"))

        val stats = com.example.util.MementoRichText.countWords(sample)
        assertTrue(stats.wordCount > 25)
        assertEquals(1, stats.estimatedMinutes)

        // Wrap and unwrap bold marker on selection
        val initial = androidx.compose.ui.text.input.TextFieldValue(
            text = "Xin chào bạn",
            selection = androidx.compose.ui.text.TextRange(4, 8) // "chào"
        )
        val wrapped = com.example.util.MementoRichText.applyInlineWrap(initial, "**")
        assertEquals("Xin **chào** bạn", wrapped.text)
        val unwrapped = com.example.util.MementoRichText.applyInlineWrap(wrapped, "**")
        assertEquals("Xin chào bạn", unwrapped.text)

        // Toggle heading prefix on current line
        val lineVal = androidx.compose.ui.text.input.TextFieldValue(
            text = "Đoạn một\nTiêu đề mới",
            selection = androidx.compose.ui.text.TextRange(12)
        )
        val headed = com.example.util.MementoRichText.toggleLinePrefix(lineVal, "## ")
        assertEquals("Đoạn một\n## Tiêu đề mới", headed.text)
        val unheaded = com.example.util.MementoRichText.toggleLinePrefix(headed, "## ")
        assertEquals("Đoạn một\nTiêu đề mới", unheaded.text)
    }

    @Test
    fun literaryMarkupDividerInlineImageTemplatesAndSnippetInsertion() {
        val sample = """
            Đoạn mở đầu đầy cảm xúc.

            ---

            ![Chiều muộn bên hồ](anh:1)

            ***

            Đoạn kết lắng đọng.
        """.trimIndent()

        val blocks = com.example.util.MementoRichText.parseBlocks(sample)
        assertEquals(5, blocks.size)
        assertTrue(blocks[0] is com.example.util.RichTextBlock.Paragraph)
        assertEquals(com.example.util.RichTextBlock.Divider, blocks[1])
        assertEquals(
            com.example.util.RichTextBlock.InlineImage(oneBasedIndex = 1, caption = "Chiều muộn bên hồ"),
            blocks[2]
        )
        assertEquals(com.example.util.RichTextBlock.Divider, blocks[3])
        assertTrue(blocks[4] is com.example.util.RichTextBlock.Paragraph)

        assertEquals(setOf(1), com.example.util.MementoRichText.extractInlineImageIndices(sample))

        val plain = com.example.util.MementoRichText.toPlainPreviewText(sample)
        assertFalse(plain.contains("---"))
        assertFalse(plain.contains("anh:1"))
        assertTrue(plain.contains("Đoạn mở đầu"))
        assertTrue(plain.contains("Đoạn kết"))

        val base = androidx.compose.ui.text.input.TextFieldValue(
            text = "Dòng đầu tiên.",
            selection = androidx.compose.ui.text.TextRange(14)
        )
        val withDivider = com.example.util.MementoRichText.insertBlockSnippet(base, "---")
        assertTrue(withDivider.text.contains("Dòng đầu tiên.\n\n---"))

        val withImage = com.example.util.MementoRichText.insertInlineImageMarker(
            value = base,
            oneBasedIndex = 2,
            caption = "Ảnh [mới]"
        )
        assertTrue(withImage.text.contains("![Ảnh (mới)](anh:2)"))

        assertEquals(4, com.example.util.MementoRichText.writingTemplates.size)
        assertTrue(com.example.util.MementoRichText.writingTemplates.all { it.body.isNotBlank() })
    }

    @Test
    fun journalViewModelCalculatesCurrentMonthWritingPulse() = runTest {
        val (repo, _, _) = createTestRepository()
        val today = VietnameseDateTimeUtils.todayUtcMidnightMillis()
        val previousYear = VietnameseDateTimeUtils.addDaysUtc(today, -370)

        repo.saveNewEvent("Bài 1", "Hôm nay trời rất đẹp và yên bình", today, null, null, ImportanceLevel.NORMAL, emptyList())
        repo.saveNewEvent("Bài 2", "Uống trà sáng", today, null, null, ImportanceLevel.NORMAL, emptyList())
        repo.saveNewEvent("Bài cũ", "Nội dung của năm trước không tính vào tháng này", previousYear, null, null, ImportanceLevel.NORMAL, emptyList())

        val vm = JournalViewModel(repo)
        val state = vm.uiState.first { !it.isLoading }
        assertEquals(2, state.thisMonthEntryCount)
        assertEquals(11, state.thisMonthWordCount)
    }
}

