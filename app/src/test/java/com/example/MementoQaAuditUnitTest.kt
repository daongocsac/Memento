package com.example

import android.net.Uri
import com.example.data.local.CategoryDao
import com.example.data.local.CategoryEntity
import com.example.data.local.EventDao
import com.example.data.local.EventEntity
import com.example.data.local.EventWithCategory
import com.example.data.local.ImportanceLevel
import com.example.data.repository.MementoRepository
import com.example.data.storage.BackupArchiveNaming
import com.example.data.storage.PhotoStorage
import com.example.ui.screens.calendar.CalendarViewModel
import com.example.ui.screens.search.DateRangePreset
import com.example.ui.screens.search.SearchViewModel
import com.example.util.SearchScope
import com.example.util.VietnameseDateTimeUtils
import com.example.util.VietnameseSearchMatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class MementoQaAuditUnitTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private class InMemoryCategoryDao : CategoryDao {
        private val items = MutableStateFlow<List<CategoryEntity>>(emptyList())
        private var nextId = 1L
        override fun observeAllCategories(): Flow<List<CategoryEntity>> = items
        override suspend fun getAllCategoriesOnce(): List<CategoryEntity> = items.value
        override suspend fun getCategoryById(id: Long): CategoryEntity? = items.value.firstOrNull { it.id == id }
        override suspend fun countCategories(): Int = items.value.size
        override suspend fun insertCategory(category: CategoryEntity): Long {
            val id = if (category.id == 0L) nextId++ else category.id
            items.value = items.value.filterNot { it.id == id } + category.copy(id = id)
            return id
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

    private class InMemoryEventDao(private val catDao: InMemoryCategoryDao) : EventDao {
        private val items = MutableStateFlow<List<EventEntity>>(emptyList())
        private var nextId = 1L

        private fun withCat(flow: Flow<List<EventEntity>>): Flow<List<EventWithCategory>> {
            return combine(flow, catDao.observeAllCategories()) { evs, cats ->
                val map = cats.associateBy { it.id }
                evs.map { ev -> EventWithCategory(ev, ev.categoryId?.let { map[it] }) }
            }
        }

        override fun observeAllEventsWithCategory(): Flow<List<EventWithCategory>> =
            withCat(items.map { it.sortedByDescending { e -> e.eventDate } })

        override fun observeEventsByDate(eventDate: Long): Flow<List<EventWithCategory>> =
            withCat(items.map { list -> list.filter { it.eventDate == eventDate } })

        override fun observeEventsInRange(startDate: Long, endDate: Long): Flow<List<EventWithCategory>> =
            withCat(items.map { list -> list.filter { it.eventDate in startDate..endDate } })

        override fun observeEventById(eventId: Long): Flow<EventWithCategory?> =
            withCat(items.map { list -> list.filter { it.id == eventId } }).map { it.firstOrNull() }

        override suspend fun getEventById(eventId: Long): EventWithCategory? {
            val ev = items.value.firstOrNull { it.id == eventId } ?: return null
            return EventWithCategory(ev, ev.categoryId?.let { catDao.getCategoryById(it) })
        }

        override suspend fun getAllEventsOnce(): List<EventEntity> = items.value

        override fun searchEvents(
            query: String,
            categoryId: Long?,
            importance: String?,
            startDate: Long?,
            endDate: Long?
        ): Flow<List<EventWithCategory>> = withCat(items).map { list ->
            list.filter { item ->
                val ev = item.event
                (categoryId == null || ev.categoryId == categoryId) &&
                    (importance == null || ev.importance.storageKey == importance) &&
                    (startDate == null || ev.eventDate >= startDate) &&
                    (endDate == null || ev.eventDate <= endDate)
            }.sortedByDescending { it.event.eventDate }
        }

        override suspend fun insertEvent(event: EventEntity): Long {
            val id = if (event.id == 0L) nextId++ else event.id
            items.value = items.value.filterNot { it.id == id } + event.copy(id = id)
            return id
        }

        override suspend fun insertEvents(events: List<EventEntity>) {
            events.forEach { insertEvent(it) }
        }

        override suspend fun updateEvent(event: EventEntity) {
            items.value = items.value.map { if (it.id == event.id) event else it }
        }

        override suspend fun deleteEventById(eventId: Long) {
            items.value = items.value.filterNot { it.id == eventId }
        }

        override suspend fun deleteAllEvents() {
            items.value = emptyList()
        }
    }

    private class RecordingPhotoStorage : PhotoStorage {
        val deleted = mutableListOf<String>()
        override suspend fun copyUrisToInternalStorage(uris: List<Uri>): List<String> = emptyList()
        override suspend fun deleteFiles(paths: List<String>) {
            deleted.addAll(paths)
        }
    }

    private fun newRepo(): Triple<MementoRepository, InMemoryCategoryDao, RecordingPhotoStorage> {
        val catDao = InMemoryCategoryDao()
        val evDao = InMemoryEventDao(catDao)
        val photoStorage = RecordingPhotoStorage()
        return Triple(MementoRepository(evDao, catDao, photoStorage), catDao, photoStorage)
    }

    @Test
    fun test1_eventManagement_multipleSameDayPastYearsNoTimeNoDescIndependentTimestamps() = runTest {
        val (repo, _, _) = newRepo()
        repo.ensureDefaultCategories()

        val sameDay = VietnameseDateTimeUtils.dateToUtcMidnightMillis(2026, 6, 15)
        val pastYear1968 = VietnameseDateTimeUtils.dateToUtcMidnightMillis(1968, 3, 10)
        val pastYear2019 = VietnameseDateTimeUtils.dateToUtcMidnightMillis(2019, 12, 13)

        // Multiple events on same day, including one with no time and no description
        val id1 = repo.saveNewEvent("Họp sáng", "Trao đổi kế hoạch", sameDay, "08:30", null, ImportanceLevel.IMPORTANT, emptyList())
        val id2 = repo.saveNewEvent("Ăn tối cùng bạn", "", sameDay, null, null, ImportanceLevel.NORMAL, emptyList())
        val id3 = repo.saveNewEvent("Kỷ niệm xưa", "", pastYear1968, null, null, ImportanceLevel.VERY_IMPORTANT, emptyList())
        val id4 = repo.saveNewEvent("Chuyến đi 2019", "", pastYear2019, "14:00", null, ImportanceLevel.NORMAL, emptyList())

        val dayEvents = repo.observeEventsByDate(sameDay).first()
        assertEquals(2, dayEvents.size)

        val ev2 = repo.getEventById(id2)!!.event
        assertNull(ev2.eventTime)
        assertEquals("", ev2.description)

        val ev3 = repo.getEventById(id3)!!.event
        assertTrue(ev3.eventDate < 0L)
        assertTrue(ev3.createdAt > 0L)
        assertFalse(ev3.eventDate == ev3.createdAt)

        val ev4 = repo.getEventById(id4)!!.event
        assertEquals(pastYear2019, ev4.eventDate)
        assertTrue(ev4.createdAt > pastYear2019)

        // Edit preserves createdAt and eventDate independence
        val origCreatedAt = ev2.createdAt
        Thread.sleep(10)
        repo.updateExistingEvent(ev2, "Ăn tối gia đình", "Thêm ghi chú", sameDay, "19:30", null, ImportanceLevel.IMPORTANT, emptyList())
        val updated = repo.getEventById(id2)!!.event
        assertEquals(origCreatedAt, updated.createdAt)
        assertTrue(updated.updatedAt > origCreatedAt)
        assertEquals(sameDay, updated.eventDate)

        // Delete removes only target event
        repo.deleteEvent(repo.getEventById(id1)!!.event)
        assertNull(repo.getEventById(id1))
        assertEquals(3, repo.observeAllEvents().first().size)
    }

    @Test
    fun test3_vietnameseSearchMatcher_handlesUnicodeCaseDiacriticsAndFilters() = runTest {
        val (repo, _, _) = newRepo()
        val tripCatId = repo.addCategory("Du lịch", "trip", 0xFF0369A1)
        val workCatId = repo.addCategory("Công việc", "work", 0xFF1E40AF)

        val d1 = VietnameseDateTimeUtils.dateToUtcMidnightMillis(2026, 5, 1)
        val d2 = VietnameseDateTimeUtils.dateToUtcMidnightMillis(2026, 5, 20)
        val d3 = VietnameseDateTimeUtils.dateToUtcMidnightMillis(2025, 11, 2)

        repo.saveNewEvent("Đi du lịch Đà Lạt", "Ở homestay trên đồi", d1, "07:00", tripCatId, ImportanceLevel.VERY_IMPORTANT, emptyList())
        repo.saveNewEvent("Họp cổng thông tin", "Rà soát tiến độ", d2, "10:15", workCatId, ImportanceLevel.IMPORTANT, emptyList())
        repo.saveNewEvent("Đọc sách ở nhà", "Thư giãn cuối tuần", d3, null, null, ImportanceLevel.NORMAL, emptyList())

        val vm = SearchViewModel(repo)

        // Case-insensitive Vietnamese Đ/đ and Ở/ở
        vm.onQueryChange("đà lạt")
        assertEquals(1, vm.uiState.first { it.results.size == 1 && it.filter.query == "đà lạt" }.results.size)

        vm.onQueryChange("ở nhà")
        assertEquals(1, vm.uiState.first { it.results.size == 1 && it.filter.query == "ở nhà" }.results.size)

        // Accent-insensitive query ("da lat") matches "Đà Lạt"
        vm.onQueryChange("da lat")
        assertEquals(1, vm.uiState.first { it.results.size == 1 && it.filter.query == "da lat" }.results.size)

        // Exact-diacritic query ("công") matches "Công việc" category, not "cổng"
        vm.onQueryChange("công")
        val congResults = vm.uiState.first { it.filter.query == "công" && it.results.size == 1 }.results
        assertEquals("Họp cổng thông tin", congResults.first().event.title)

        // Decomposed NFD Vietnamese query still matches NFC-stored event title
        val nfdQuery = java.text.Normalizer.normalize("đà lạt", java.text.Normalizer.Form.NFD)
        vm.onQueryChange(nfdQuery)
        val nfdResults = vm.uiState.first { it.filter.query == nfdQuery && it.results.size == 1 }.results
        assertEquals("Đi du lịch Đà Lạt", nfdResults.first().event.title)

        // Filter combinations: category + custom date range
        vm.clearAllFilters()
        vm.onCategorySelected(tripCatId)
        vm.onCustomDateRangeSelected(d1, d2)
        val combined = vm.uiState.first {
            it.filter.selectedCategoryId == tripCatId &&
                it.filter.dateRangePreset == DateRangePreset.CUSTOM &&
                it.results.size == 1
        }.results
        assertEquals("Đi du lịch Đà Lạt", combined.first().event.title)

        // Wildcard characters in query should not match everything
        assertFalse(
            VietnameseSearchMatcher.matches(combined.first(), "%")
        )
    }

    @Test
    fun test3_calendarViewModel_navigationMarkersAndMultipleEventsPerDay() = runTest {
        val (repo, _, _) = newRepo()
        val targetDate = VietnameseDateTimeUtils.dateToUtcMidnightMillis(2024, 2, 29) // Leap day!
        repo.saveNewEvent("Sự kiện 1", "", targetDate, "09:00", null, ImportanceLevel.NORMAL, emptyList())
        repo.saveNewEvent("Sự kiện 2", "", targetDate, "18:00", null, ImportanceLevel.IMPORTANT, emptyList())

        val vm = CalendarViewModel(repo)
        vm.setMonthYear(2024, 2)
        vm.selectDate(targetDate)

        val state = vm.uiState.first {
            it.displayedYear == 2024 &&
                it.displayedMonth == 2 &&
                it.selectedDateMillis == targetDate &&
                it.selectedDateEvents.size == 2
        }
        assertEquals(2, state.eventsByDateInMonth[targetDate]?.size)
        assertEquals(29, state.gridCells.filterNotNull().last().dayOfMonth)

        // Month boundary navigation
        vm.previousMonth()
        val janState = vm.uiState.first { it.displayedYear == 2024 && it.displayedMonth == 1 }
        assertEquals(31, janState.gridCells.filterNotNull().last().dayOfMonth)

        vm.previousMonth()
        val dec2023 = vm.uiState.first { it.displayedYear == 2023 && it.displayedMonth == 12 }
        assertEquals(2023, dec2023.displayedYear)
        assertEquals(12, dec2023.displayedMonth)

        vm.nextMonth()
        val backToJan2024 = vm.uiState.first { it.displayedYear == 2024 && it.displayedMonth == 1 }
        assertEquals(2024, backToJan2024.displayedYear)

        vm.jumpToToday()
        val todayState = vm.uiState.first { it.selectedDateMillis == it.todayMillis }
        assertEquals(todayState.todayMillis, todayState.selectedDateMillis)
    }

    @Test
    fun test5_manifestZipSlipProtectionRejectsTraversalEntries() {
        val destDir = File(System.getProperty("java.io.tmpdir"), "memento_manifest_test")
        try {
            BackupArchiveNaming.resolveSafeZipEntryFile(destDir, "../outside.db")
            fail("Expected SecurityException for manifest path traversal")
        } catch (_: SecurityException) {
            // Expected
        }
    }

    @Test
    fun test6_searchViewModel_contentKeywordSearchScopeAndSnippetHighlight() = runTest {
        val (repo, _, _) = newRepo()
        val d1 = VietnameseDateTimeUtils.dateToUtcMidnightMillis(2026, 6, 10)
        val longBody = buildString {
            append("Buổi sáng bắt đầu với cuộc họp giao ban ngắn gọn cùng các phòng ban về kế hoạch quý mới. ")
            append("Đến đầu giờ chiều, cả nhóm di chuyển sang văn phòng đối tác để trao đổi chi tiết các điều khoản kỹ thuật. ")
            append("Cuối buổi, hai bên thống nhất ký kết hợp đồng cung cấp thiết bị và lộ trình triển khai trong quý bốn.")
        }
        val id1 = repo.saveNewEvent("Nhật ký làm việc thứ Tư", longBody, d1, "14:00", null, ImportanceLevel.IMPORTANT, emptyList())
        repo.saveNewEvent("Ký kết hợp đồng thuê nhà", "Ghi chú ngắn về địa chỉ.", d1, "09:00", null, ImportanceLevel.NORMAL, emptyList())

        val vm = SearchViewModel(repo)

        // Multi-word accent-insensitive keyword buried inside long body content
        vm.onQueryChange("hop dong thiet bi")
        val contentMatchState = vm.uiState.first {
            it.filter.query == "hop dong thiet bi" && it.results.size == 1
        }
        assertEquals(id1, contentMatchState.results.first().event.id)
        val snippet = contentMatchState.snippetsByEventId[id1]
        assertTrue(snippet != null && snippet.highlightRanges.isNotEmpty())
        assertTrue(snippet!!.text.contains("hợp đồng"))

        // Scope CONTENT matches only longBody (not title-only "Ký kết hợp đồng thuê nhà")
        vm.onQueryChange("hop dong")
        vm.onScopeSelected(SearchScope.CONTENT)
        val contentOnly = vm.uiState.first {
            it.filter.query == "hop dong" && it.filter.scope == SearchScope.CONTENT && it.results.size == 1
        }
        assertEquals(id1, contentOnly.results.first().event.id)

        // Scope TITLE matches only title-only event
        vm.onScopeSelected(SearchScope.TITLE)
        val titleOnly = vm.uiState.first {
            it.filter.scope == SearchScope.TITLE && it.results.size == 1
        }
        assertEquals("Ký kết hợp đồng thuê nhà", titleOnly.results.first().event.title)
    }

    @Test
    fun test7_searchViewModel_paginatesAt20PerPageAndResetsOnFilterChange() = runTest {
        val (repo, _, _) = newRepo()
        val baseDate = VietnameseDateTimeUtils.dateToUtcMidnightMillis(2026, 7, 1)
        for (i in 1..25) {
            repo.saveNewEvent(
                title = if (i == 25) "Bài viết cuối cùng đặc biệt" else "Bài viết số $i",
                description = "Nội dung ghi chép $i",
                eventDate = VietnameseDateTimeUtils.addDaysUtc(baseDate, i),
                eventTime = "08:00",
                categoryId = null,
                importance = ImportanceLevel.NORMAL,
                attachments = emptyList()
            )
        }

        val vm = SearchViewModel(repo)
        assertEquals(3, DateRangePreset.entries.size)
        assertEquals(
            listOf(DateRangePreset.ALL, DateRangePreset.THIS_MONTH, DateRangePreset.CUSTOM),
            DateRangePreset.entries
        )

        val page0 = vm.uiState.first { it.totalResultCount == 25 }
        assertEquals(20, page0.pagedResults.size)
        assertEquals(0, page0.currentPage)
        assertEquals(2, page0.totalPages)

        vm.nextPage()
        val page1 = vm.uiState.first { it.currentPage == 1 }
        assertEquals(5, page1.pagedResults.size)

        vm.onQueryChange("đặc biệt")
        val filtered = vm.uiState.first { it.filter.query == "đặc biệt" && it.totalResultCount == 1 }
        assertEquals(0, filtered.currentPage)
        assertEquals(1, filtered.pagedResults.size)
    }

    @Test
    fun test8_shareArticleHelper_preservesVietnameseFormatting() {
        val sampleItem = com.example.data.local.EventWithCategory(
            event = com.example.data.local.EventEntity(
                id = 1L,
                title = "Ngày mưa Đà Lạt",
                description = "Đoạn mở đầu có dấu tiếng Việt.\nĐoạn thứ hai thụt đầu dòng.\n> Câu trích dẫn yêu thích\n- Gạch đầu dòng 1\n---\n![Buổi chiều](anh:1)",
                eventDate = VietnameseDateTimeUtils.dateToUtcMidnightMillis(2026, 12, 18),
                eventTime = "15:00",
                categoryId = 2L,
                importance = ImportanceLevel.NORMAL,
                attachments = emptyList(),
                createdAt = 1L,
                updatedAt = 1L
            ),
            category = com.example.data.local.CategoryEntity(
                id = 2L,
                name = "Gia đình",
                icon = "family",
                color = 0xFF1E40AF
            )
        )
        val text = com.example.util.ShareArticleHelper.buildFormattedShareText(sampleItem)
        assertTrue(text.contains("Ngày mưa Đà Lạt"))
        assertTrue(text.contains("15:00"))
        assertTrue(text.contains("Gia đình"))
        assertTrue(text.contains("    Đoạn mở đầu có dấu tiếng Việt."))
        assertTrue(text.contains("    Đoạn thứ hai thụt đầu dòng."))
        assertTrue(text.contains("❝ Câu trích dẫn yêu thích ❞"))
        assertTrue(text.contains("• Gạch đầu dòng 1"))
        assertTrue(text.contains("[Ảnh 1: Buổi chiều]"))
        assertTrue(text.contains("───── ✦ ─────"))
    }

    @Test
    fun test9_richTextColor_parsesStylesAndStripsPlainPreview() {
        val raw = "Hôm nay [mau:red]**rất vui**[/mau] và bình yên."
        val parsed = com.example.util.MementoRichText.parseInlineAnnotatedString(raw, isDark = false)
        assertEquals("Hôm nay rất vui và bình yên.", parsed.text)
        assertTrue(parsed.spanStyles.any { it.item.color == com.example.util.RichTextColor.CRIMSON.colorFor(false) })
        assertTrue(parsed.spanStyles.any { it.item.fontWeight == androidx.compose.ui.text.font.FontWeight.Bold })

        val plain = com.example.util.MementoRichText.toPlainPreviewText(raw)
        assertEquals("Hôm nay rất vui và bình yên.", plain)

        val initial = androidx.compose.ui.text.input.TextFieldValue(
            text = "Chữ nổi bật",
            selection = androidx.compose.ui.text.TextRange(4, 11)
        )
        val colored = com.example.util.MementoRichText.applyTextColor(initial, com.example.util.RichTextColor.BLUE)
        assertEquals("Chữ [mau:blue]nổi bật[/mau]", colored.text)

        val cleared = com.example.util.MementoRichText.applyTextColor(
            androidx.compose.ui.text.input.TextFieldValue(
                text = colored.text,
                selection = androidx.compose.ui.text.TextRange(0, colored.text.length)
            ),
            com.example.util.RichTextColor.DEFAULT
        )
        assertEquals("Chữ nổi bật", cleared.text)
    }

    @Test
    fun test10_magazineLayoutPlanner_composesSmartEditorialPagesAndCaption() {
        // 1. Promotes first attached photo to cover when no inline photos exist
        val nonInlineTokens = listOf(
            com.example.util.MagazineToken.Paragraph("Buổi sáng yên bình trên đồi thông Đà Lạt đầy sương mù và tiếng chim hót."),
            com.example.util.MagazineToken.Photo("/tmp/a.jpg", "Sương sớm", 1.5f),
            com.example.util.MagazineToken.Photo("/tmp/b.jpg", "Rừng thông", 0.8f),
            com.example.util.MagazineToken.Photo("/tmp/c.jpg", "Góc quán", 0.8f)
        )
        val nonInlinePages = com.example.util.MagazineLayoutPlanner.planPages(
            inputTokens = nonInlineTokens,
            promoteFirstPhotoToCover = true
        )
        assertEquals(com.example.util.MagazinePageTemplate.COVER_WITH_HERO, nonInlinePages.first().template)
        assertEquals("/tmp/a.jpg", nonInlinePages.first().photos.single().path)
        assertTrue(nonInlinePages.any { it.template == com.example.util.MagazinePageTemplate.PHOTO_DIPTYCH })
        assertTrue(nonInlinePages.last().isClosingPage)

        // 2. Three consecutive inline photos on an interior page are paired into a single PHOTO_GRID_3 page
        val gridTokens = listOf(
            com.example.util.MagazineToken.Photo("/tmp/cover.jpg", "Ảnh bìa", 1.5f),
            com.example.util.MagazineToken.Paragraph("Một chuyến đi ngắn nhưng rất nhiều khung hình đẹp."),
            com.example.util.MagazineToken.Photo("/tmp/1.jpg", "Cổng trời", 1.5f),
            com.example.util.MagazineToken.Photo("/tmp/2.jpg", "Cà phê", 0.75f),
            com.example.util.MagazineToken.Photo("/tmp/3.jpg", "Hoàng hôn", 0.75f)
        )
        val gridPages = com.example.util.MagazineLayoutPlanner.planPages(gridTokens, promoteFirstPhotoToCover = false)
        assertTrue(gridPages.any { it.template == com.example.util.MagazinePageTemplate.PHOTO_GRID_3 })

        // 3. Portrait photo followed by moderate text becomes a balanced SPLIT spread
        val splitTokens = listOf(
            com.example.util.MagazineToken.Photo("/tmp/hero.jpg", "", 1.5f),
            com.example.util.MagazineToken.Paragraph("Đoạn mở đầu ngắn gọn giới thiệu bối cảnh ngày hôm nay tại phố cổ."),
            com.example.util.MagazineToken.Photo("/tmp/portrait.jpg", "Ánh nắng chiều", 0.75f),
            com.example.util.MagazineToken.Paragraph(
                "Buổi chiều tôi đi bộ dọc con phố nhỏ phủ đầy lá vàng. Mùi cà phê rang thoang thoảng từ góc quán quen khiến thời gian như chậm lại, mang đến cảm giác dễ chịu lạ thường sau một tuần làm việc nhiều áp lực."
            )
        )
        val splitPages = com.example.util.MagazineLayoutPlanner.planPages(splitTokens, promoteFirstPhotoToCover = false)
        assertEquals(com.example.util.MagazinePageTemplate.SPLIT_PHOTO_LEFT, splitPages[1].template)

        // 4. Long pure-text article switches to crisp NEWSPAPER_TWO_COL layout
        val longPara = "Hôm nay trời nắng nhẹ, tôi dành cả buổi chiều ngồi đọc sách bên hiên nhà và sắp xếp lại những kế hoạch nhỏ cho tháng mới. "
        val proseTokens = listOf(
            com.example.util.MagazineToken.Paragraph(longPara.repeat(7)),
            com.example.util.MagazineToken.Paragraph(longPara.repeat(6))
        )
        val prosePages = com.example.util.MagazineLayoutPlanner.planPages(proseTokens, promoteFirstPhotoToCover = false)
        assertEquals(com.example.util.MagazinePageTemplate.COVER_TYPOGRAPHY, prosePages.first().template)
        assertTrue(prosePages.any { it.template == com.example.util.MagazinePageTemplate.NEWSPAPER_TWO_COL })

        // 5. Sentence splitter never cuts inside [mau:...] color tags
        val tagged = "Mở đầu rất dài với [mau:red]từ khóa màu đỏ quan trọng[/mau]. Phần sau bắt đầu bằng một câu hoàn chỉnh khác."
        val (first, second) = com.example.util.MagazineLayoutPlanner.splitParagraphAtSentence(tagged, 65)
        assertFalse(first.contains("[mau:red]") && !first.contains("[/mau]"))
        assertTrue(second.isNotEmpty())

        // 6. Short caption contains clean title, time, and category without raw markdown tags
        val item = com.example.data.local.EventWithCategory(
            event = com.example.data.local.EventEntity(
                id = 7L,
                title = "**Chuyến đi** [mau:red]Đà Lạt[/mau]",
                description = "Nội dung dài có nhiều đoạn...",
                eventDate = VietnameseDateTimeUtils.dateToUtcMidnightMillis(2026, 12, 20),
                eventTime = "08:30",
                categoryId = 3L,
                importance = ImportanceLevel.NORMAL,
                attachments = emptyList(),
                createdAt = 1L,
                updatedAt = 1L
            ),
            category = com.example.data.local.CategoryEntity(
                id = 3L,
                name = "Du lịch",
                icon = "trip",
                color = 0xFF0369A1
            )
        )
        val caption = com.example.util.ShareArticleHelper.buildShortCarouselCaption(item)
        assertTrue(caption.startsWith("Chuyến đi Đà Lạt\n"))
        assertTrue(caption.contains("08:30"))
        assertTrue(caption.contains("Du lịch"))
        assertFalse(caption.contains("[mau:"))
        assertFalse(caption.contains("**"))
    }
}
