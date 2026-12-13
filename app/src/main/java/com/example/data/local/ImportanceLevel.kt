package com.example.data.local

enum class ImportanceLevel(
    val storageKey: String,
    val labelVi: String,
    val rank: Int
) {
    NORMAL("NORMAL", "Thông thường", 1),
    IMPORTANT("IMPORTANT", "Quan trọng", 2),
    VERY_IMPORTANT("VERY_IMPORTANT", "Rất quan trọng", 3);

    companion object {
        fun fromKey(key: String?): ImportanceLevel {
            return entries.firstOrNull { it.storageKey == key } ?: NORMAL
        }
    }
}
