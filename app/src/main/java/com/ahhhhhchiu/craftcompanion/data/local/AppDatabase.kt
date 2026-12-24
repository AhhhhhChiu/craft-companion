package com.ahhhhhchiu.craftcompanion.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        OutboxItemEntity::class,
        CachedDocEntity::class,
        DocIndexEntity::class,
        CachedFolderEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun outboxDao(): OutboxDao
    abstract fun cachedDocDao(): CachedDocDao
    abstract fun docIndexDao(): DocIndexDao
    abstract fun folderDao(): FolderDao

    companion object {
        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `doc_index` (
                        `doc_id` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `folder_id` TEXT,
                        `last_modified_at` TEXT,
                        `is_pinned` INTEGER NOT NULL DEFAULT 0,
                        `updated_at_ms` INTEGER NOT NULL DEFAULT 0,
                        PRIMARY KEY(`doc_id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `cached_folders` (
                        `folder_id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `document_count` INTEGER NOT NULL DEFAULT 0,
                        `sort_order` INTEGER NOT NULL DEFAULT 0,
                        PRIMARY KEY(`folder_id`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `doc_index` ADD COLUMN `preview_json` TEXT")
                db.execSQL("ALTER TABLE `cached_folders` ADD COLUMN `descendant_ids_csv` TEXT NOT NULL DEFAULT ''")
            }
        }

        fun build(context: Context): AppDatabase = Room.databaseBuilder(
            context.applicationContext,
            AppDatabase::class.java,
            "craft_companion.db"
        )
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
            .build()
    }
}
