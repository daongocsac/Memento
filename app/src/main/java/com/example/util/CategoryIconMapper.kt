package com.example.util

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FlightTakeoff
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Work
import androidx.compose.ui.graphics.vector.ImageVector

data class CategoryIconOption(
    val key: String,
    val labelVi: String,
    val icon: ImageVector
)

object CategoryIconMapper {
    val options: List<CategoryIconOption> = listOf(
        CategoryIconOption("work", "Công việc", Icons.Rounded.Work),
        CategoryIconOption("family", "Gia đình", Icons.Rounded.Home),
        CategoryIconOption("friends", "Bạn bè", Icons.Rounded.Group),
        CategoryIconOption("personal", "Cá nhân", Icons.Rounded.Person),
        CategoryIconOption("trip", "Công tác / Du lịch", Icons.Rounded.FlightTakeoff),
        CategoryIconOption("study", "Học tập", Icons.Rounded.School),
        CategoryIconOption("health", "Sức khỏe", Icons.Rounded.MedicalServices),
        CategoryIconOption("other", "Khác", Icons.Rounded.Bookmark),
        CategoryIconOption("star", "Đặc biệt", Icons.Rounded.Star),
        CategoryIconOption("heart", "Yêu thương", Icons.Rounded.Favorite),
        CategoryIconOption("coffee", "Gặp gỡ", Icons.Rounded.LocalCafe),
        CategoryIconOption("camera", "Kỷ niệm", Icons.Rounded.PhotoCamera),
        CategoryIconOption("book", "Đọc sách", Icons.Rounded.AutoStories),
        CategoryIconOption("celebration", "Lễ kỷ niệm", Icons.Rounded.Celebration)
    )

    val colorSwatches: List<Long> = listOf(
        0xFF0F284E,
        0xFF1E40AF,
        0xFF2563EB,
        0xFF0284C7,
        0xFF0369A1,
        0xFF4F46E5,
        0xFF0D9488,
        0xFF059669,
        0xFFD97706,
        0xFFDC2626,
        0xFF7C3AED,
        0xFF475569
    )

    fun iconFor(key: String?): ImageVector {
        return options.firstOrNull { it.key == key }?.icon ?: Icons.Rounded.Bookmark
    }
}
