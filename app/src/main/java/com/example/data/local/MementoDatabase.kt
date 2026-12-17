package com.example.data.local

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import java.io.File

@Database(
    entities = [EventEntity::class, CategoryEntity::class],
    version = MementoDatabase.SCHEMA_VERSION,
    exportSchema = false
)
@TypeConverters(MementoConverters::class)
abstract class MementoDatabase : RoomDatabase() {
    abstract fun eventDao(): EventDao
    abstract fun categoryDao(): CategoryDao

    companion object {
        const val DATABASE_NAME = "memento_journal.db"
        const val SCHEMA_VERSION = 2

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE events ADD COLUMN completedAt INTEGER DEFAULT NULL")
            }
        }

        @Volatile
        private var INSTANCE: MementoDatabase? = null

        val defaultCategories: List<CategoryEntity>
            get() {
                val now = System.currentTimeMillis()
                return listOf(
                    CategoryEntity(
                        name = "Công việc",
                        icon = "work",
                        color = 0xFF1E40AF,
                        isDefault = true,
                        createdAt = now
                    ),
                    CategoryEntity(
                        name = "Gia đình",
                        icon = "family",
                        color = 0xFF0284C7,
                        isDefault = true,
                        createdAt = now + 1
                    ),
                    CategoryEntity(
                        name = "Bạn bè",
                        icon = "friends",
                        color = 0xFF2563EB,
                        isDefault = true,
                        createdAt = now + 2
                    ),
                    CategoryEntity(
                        name = "Cá nhân",
                        icon = "personal",
                        color = 0xFF0F284E,
                        isDefault = true,
                        createdAt = now + 3
                    ),
                    CategoryEntity(
                        name = "Công tác",
                        icon = "trip",
                        color = 0xFF0369A1,
                        isDefault = true,
                        createdAt = now + 4
                    ),
                    CategoryEntity(
                        name = "Học tập",
                        icon = "study",
                        color = 0xFF4F46E5,
                        isDefault = true,
                        createdAt = now + 5
                    ),
                    CategoryEntity(
                        name = "Sức khỏe",
                        icon = "health",
                        color = 0xFF0D9488,
                        isDefault = true,
                        createdAt = now + 6
                    ),
                    CategoryEntity(
                        name = "Khác",
                        icon = "other",
                        color = 0xFF475569,
                        isDefault = true,
                        createdAt = now + 7
                    )
                )
            }

        fun getInstance(context: Context): MementoDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context.applicationContext).also { INSTANCE = it }
            }
        }

        private fun buildDatabase(appContext: Context): MementoDatabase {
            return Room.databaseBuilder(
                appContext,
                MementoDatabase::class.java,
                DATABASE_NAME
            )
                .addMigrations(MIGRATION_1_2)
                .addCallback(object : Callback() {
                    override fun onOpen(db: SupportSQLiteDatabase) {
                        super.onOpen(db)
                        try {
                            db.query("PRAGMA busy_timeout = 5000").use { it.moveToFirst() }
                        } catch (_: Exception) {
                        }
                    }
                })
                .build()
        }

        fun closeInstance() {
            synchronized(this) {
                val current = INSTANCE
                if (current != null) {
                    try {
                        if (current.isOpen) {
                            current.openHelper.writableDatabase
                                .query("PRAGMA wal_checkpoint(TRUNCATE)")
                                .use { it.moveToFirst() }
                        }
                    } catch (_: Exception) {
                    }
                    try {
                        current.close()
                    } catch (_: Exception) {
                    }
                    INSTANCE = null
                }
            }
        }

        fun reopen(context: Context): MementoDatabase {
            synchronized(this) {
                closeInstance()
                return getInstance(context)
            }
        }

        fun replaceDatabaseSafely(
            context: Context,
            swapBlock: (liveDbFile: File) -> Unit
        ): MementoDatabase {
            synchronized(this) {
                closeInstance()
                val liveDbFile = context.getDatabasePath(DATABASE_NAME)
                swapBlock(liveDbFile)
                return reopen(context)
            }
        }

        fun copyDatabaseFileWithWalCleanup(sourceDbFile: File, destFile: File) {
            destFile.parentFile?.mkdirs()
            deleteCompanionWalFiles(destFile)
            sourceDbFile.copyTo(destFile, overwrite = true)
            destFile.setWritable(true)

            val sourceWal = File("${sourceDbFile.absolutePath}-wal")
            val sourceShm = File("${sourceDbFile.absolutePath}-shm")
            if (sourceWal.exists() && sourceWal.length() > 0L) {
                val destWal = File("${destFile.absolutePath}-wal")
                val destShm = File("${destFile.absolutePath}-shm")
                sourceWal.copyTo(destWal, overwrite = true)
                if (sourceShm.exists()) {
                    sourceShm.copyTo(destShm, overwrite = true)
                }
                try {
                    SQLiteDatabase.openDatabase(
                        destFile.absolutePath,
                        null,
                        SQLiteDatabase.OPEN_READWRITE
                    ).use { standalone ->
                        standalone.rawQuery("PRAGMA wal_checkpoint(TRUNCATE)", null)
                            .use { it.moveToFirst() }
                    }
                } finally {
                    deleteCompanionWalFiles(destFile)
                }
            }
        }

        fun deleteDatabaseAndCompanionFiles(dbFile: File) {
            if (dbFile.exists()) {
                dbFile.delete()
            }
            deleteCompanionWalFiles(dbFile)
        }

        fun deleteCompanionWalFiles(dbFile: File) {
            listOf(
                File("${dbFile.absolutePath}-wal"),
                File("${dbFile.absolutePath}-shm"),
                File("${dbFile.absolutePath}-journal")
            ).forEach { file ->
                if (file.exists()) {
                    file.delete()
                }
            }
        }

        /**
         * Creates a consistent, self-contained SQLite database snapshot while WAL mode may be active.
         * Uses SQLite VACUUM INTO when supported (SQLite >= 3.27.0), and otherwise closes Room cleanly
         * outside any transaction so all WAL frames are checkpointed before copying the database file.
         *
         * @return true if Room had to be closed and reopened during fallback snapshot creation.
         */
        fun createConsistentSnapshot(context: Context, destFile: File): Boolean {
            synchronized(this) {
                destFile.parentFile?.mkdirs()
                deleteDatabaseAndCompanionFiles(destFile)

                val db = getInstance(context).openHelper.writableDatabase
                try {
                    db.query("PRAGMA wal_checkpoint(TRUNCATE)").use { it.moveToFirst() }
                } catch (_: Exception) {
                }

                val supportsVacuumInto = isVacuumIntoSupported(db)
                if (supportsVacuumInto) {
                    try {
                        val escapedPath = destFile.absolutePath.replace("'", "''")
                        db.execSQL("VACUUM INTO '$escapedPath'")
                        if (destFile.exists() && destFile.length() > 0L) {
                            validateSqliteDatabaseFile(destFile)
                            return false
                        }
                    } catch (_: Exception) {
                        deleteDatabaseAndCompanionFiles(destFile)
                    }
                }

                // Fallback for SQLite < 3.27.0 (e.g. Android 7/8/9 & PC emulators) or locked VACUUM INTO:
                // Never run PRAGMA wal_checkpoint inside beginTransaction() — close Room cleanly first.
                closeInstance()
                try {
                    val liveDbFile = context.getDatabasePath(DATABASE_NAME)
                    if (!liveDbFile.exists() || liveDbFile.length() == 0L) {
                        throw IllegalStateException("Không tìm thấy tệp cơ sở dữ liệu nguồn.")
                    }
                    copyDatabaseFileWithWalCleanup(liveDbFile, destFile)
                    validateSqliteDatabaseFile(destFile)
                } finally {
                    reopen(context)
                }
                return true
            }
        }

        fun validateSqliteDatabaseFile(dbFile: File): Pair<Int, Int> {
            if (!dbFile.exists() || dbFile.length() < 100L) {
                throw IllegalArgumentException("Tệp cơ sở dữ liệu không hợp lệ hoặc bị trống.")
            }
            val sqliteDb = SQLiteDatabase.openDatabase(
                dbFile.absolutePath,
                null,
                SQLiteDatabase.OPEN_READONLY
            )
            return sqliteDb.use { db ->
                db.rawQuery("PRAGMA integrity_check", null).use { cursor ->
                    if (!cursor.moveToFirst() || !cursor.getString(0).equals("ok", ignoreCase = true)) {
                        throw IllegalStateException("Cơ sở dữ liệu không vượt qua kiểm tra toàn vẹn.")
                    }
                }

                val requiredTables = mutableSetOf<String>()
                db.rawQuery(
                    "SELECT name FROM sqlite_master WHERE type='table' AND name IN ('events', 'categories')",
                    null
                ).use { cursor ->
                    while (cursor.moveToNext()) {
                        requiredTables.add(cursor.getString(0))
                    }
                }
                if (!requiredTables.contains("events") || !requiredTables.contains("categories")) {
                    throw IllegalStateException("Cơ sở dữ liệu sao lưu thiếu bảng sự kiện hoặc danh mục.")
                }

                val eventCount = db.rawQuery("SELECT COUNT(*) FROM events", null).use { c ->
                    if (c.moveToFirst()) c.getInt(0) else 0
                }
                val categoryCount = db.rawQuery("SELECT COUNT(*) FROM categories", null).use { c ->
                    if (c.moveToFirst()) c.getInt(0) else 0
                }
                eventCount to categoryCount
            }
        }

        private fun isVacuumIntoSupported(db: SupportSQLiteDatabase): Boolean {
            return try {
                db.query("SELECT sqlite_version()").use { cursor ->
                    if (!cursor.moveToFirst()) return false
                    val versionParts = cursor.getString(0)
                        .split(".")
                        .mapNotNull { it.toIntOrNull() }
                    val major = versionParts.getOrElse(0) { 0 }
                    val minor = versionParts.getOrElse(1) { 0 }
                    major > 3 || (major == 3 && minor >= 27)
                }
            } catch (_: Exception) {
                false
            }
        }
    }
}
