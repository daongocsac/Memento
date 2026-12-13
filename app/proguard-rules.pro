# ProGuard / R8 configuration for MEMENTO – Nhật ký sự kiện

# Preserve line numbers for readable stack traces in release builds
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Room Database, Entities, DAOs, and TypeConverters
-keep class com.example.data.local.** { *; }
-keepclassmembers class * extends androidx.room.RoomDatabase {
    <init>();
    public abstract ** *(...);
}

# Local backup manifest & metadata models
-keep class com.example.data.storage.** { *; }

# Keep MementoApplication and MainActivity entry points
-keep public class com.example.MementoApplication
-keep public class com.example.MainActivity
