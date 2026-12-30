package dev.kbd01.ime.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        ClipboardItemEntity::class,
        SnippetEntity::class,
        ScratchpadEntity::class,
        UserUnigramEntity::class,
        UserBigramEntity::class,
        DailyStatEntity::class,
        TypoStatEntity::class,
        InstalledModEntity::class,
        AppModRuleEntity::class,
    ],
    version = 3,
    exportSchema = true,
)
abstract class KbdDatabase : RoomDatabase() {
    abstract fun clipboardDao(): ClipboardDao
    abstract fun snippetDao(): SnippetDao
    abstract fun scratchpadDao(): ScratchpadDao
    abstract fun userNgramDao(): UserNgramDao
    abstract fun statsDao(): StatsDao
    abstract fun modDao(): ModDao
    abstract fun appModRuleDao(): AppModRuleDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `daily_stats` (
                        `dayKey` TEXT NOT NULL,
                        `wordsTyped` INTEGER NOT NULL,
                        `charsTyped` INTEGER NOT NULL,
                        `wpmSampleSum` INTEGER NOT NULL,
                        `wpmSampleCount` INTEGER NOT NULL,
                        PRIMARY KEY(`dayKey`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `typo_stats` (
                        `typed` TEXT NOT NULL,
                        `corrected` TEXT NOT NULL,
                        `count` INTEGER NOT NULL,
                        PRIMARY KEY(`typed`, `corrected`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `installed_mods` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `author` TEXT NOT NULL,
                        `version` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `isBuiltIn` INTEGER NOT NULL,
                        `isEnabled` INTEGER NOT NULL,
                        `storagePath` TEXT NOT NULL,
                        `rawJson` TEXT NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_installed_mods_category` ON `installed_mods` (`category`)",
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `clipboard_items` ADD COLUMN `expiresAt` INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `app_mod_rules` (
                        `packageName` TEXT NOT NULL,
                        `layoutModId` TEXT NOT NULL,
                        `themeModId` TEXT NOT NULL,
                        `macroModId` TEXT NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`packageName`)
                    )
                    """.trimIndent(),
                )
            }
        }

        @Volatile
        private var instance: KbdDatabase? = null

        fun get(context: Context): KbdDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    KbdDatabase::class.java,
                    "kbd01.db",
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
