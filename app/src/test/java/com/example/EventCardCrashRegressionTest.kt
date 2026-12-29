package com.example

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.example.data.local.CategoryEntity
import com.example.data.local.EventEntity
import com.example.data.local.EventWithCategory
import com.example.data.local.ImportanceLevel
import com.example.ui.components.EventCard
import com.example.ui.theme.MementoTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28, 36])
class EventCardCrashRegressionTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun eventCard_withMultiLineVietnameseText_rendersWithoutIntrinsicCrash() {
        val sample = EventWithCategory(
            event = EventEntity(
                id = 1L,
                title = "Buổi chiều mưa ở Đà Lạt",
                description = "Hôm nay trời se lạnh và mưa rơi nhẹ bên hiên nhà.\n\n[mau:red]**Khoảnh khắc đáng nhớ**[/mau] khi cả gia đình quây quần bên bàn ăn ấm áp lúc 18/12/2026, 19:30.\nNhững câu chuyện cũ được kể lại thật bình yên và gần gũi.",
                eventDate = 1_766_016_000_000L,
                eventTime = "19:30",
                categoryId = 2L,
                importance = ImportanceLevel.IMPORTANT,
                attachments = emptyList(),
                createdAt = 1L,
                updatedAt = 1L
            ),
            category = CategoryEntity(
                id = 2L,
                name = "Gia đình",
                icon = "family",
                color = 0xFF0284C7
            )
        )

        composeTestRule.setContent {
            MementoTheme {
                EventCard(
                    item = sample,
                    onClick = {}
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Buổi chiều mưa ở Đà Lạt").assertExists()
    }
}
