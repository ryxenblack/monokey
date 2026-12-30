package dev.kbd01.ime.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "clipboard_items",
    indices = [
        Index(value = ["contentHash"]),
        Index(value = ["isPinned", "timestamp"]),
    ],
)
data class ClipboardItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fullText: String,
    val previewText: String,
    val contentHash: String,
    val charCount: Int,
    val approxTokens: Int,
    val hasTrackers: Boolean = false,
    val isPinned: Boolean = false,
    val timestamp: Long,
    val expiresAt: Long = 0L, // 0 = never expires; >0 = ephemeral auto-purge epoch ms
)

/**
 * Lightweight projection for 120 FPS scrolling in clipboard lists — never loads fullText!
 */
data class ClipboardPreview(
    @ColumnInfo(name = "id") val id: Long,
    @ColumnInfo(name = "previewText") val previewText: String,
    @ColumnInfo(name = "charCount") val charCount: Int,
    @ColumnInfo(name = "approxTokens") val approxTokens: Int,
    @ColumnInfo(name = "hasTrackers") val hasTrackers: Boolean,
    @ColumnInfo(name = "isPinned") val isPinned: Boolean,
    @ColumnInfo(name = "timestamp") val timestamp: Long,
    @ColumnInfo(name = "expiresAt") val expiresAt: Long = 0L,
)

@Entity(
    tableName = "snippets",
    indices = [Index(value = ["trigger"], unique = true)],
)
data class SnippetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val trigger: String,
    val expansion: String,
    val isDynamic: Boolean = false,
)

@Entity(tableName = "scratchpad")
data class ScratchpadEntity(
    @PrimaryKey val id: Int = 1,
    val content: String,
    val updatedAt: Long,
)

@Entity(tableName = "user_unigrams")
data class UserUnigramEntity(
    @PrimaryKey val word: String,
    val count: Int,
    val lastUsedAt: Long,
)

@Entity(
    tableName = "user_bigrams",
    primaryKeys = ["prevWord", "nextWord"],
)
data class UserBigramEntity(
    val prevWord: String,
    val nextWord: String,
    val count: Int,
    val lastUsedAt: Long,
)

// --- Room v2 Tables (Monokey Offline Stats & Mod Registry) ---

@Entity(tableName = "daily_stats")
data class DailyStatEntity(
    @PrimaryKey val dayKey: String, // YYYY-MM-DD
    val wordsTyped: Int,
    val charsTyped: Int,
    val wpmSampleSum: Int,
    val wpmSampleCount: Int,
)

@Entity(
    tableName = "typo_stats",
    primaryKeys = ["typed", "corrected"],
)
data class TypoStatEntity(
    val typed: String,
    val corrected: String,
    val count: Int,
)

@Entity(
    tableName = "installed_mods",
    indices = [Index(value = ["category"])],
)
data class InstalledModEntity(
    @PrimaryKey val id: String,
    val name: String,
    val author: String,
    val version: String,
    val description: String,
    val category: String, // LAYOUT | THEME | SOUND | MACRO | PACK
    val isBuiltIn: Boolean,
    val isEnabled: Boolean,
    val storagePath: String, // absolute directory/file under filesDir/mods/
    val rawJson: String,
    val updatedAt: Long,
)

// --- Room v3 Table (Per-App Auto-Mod Switching) ---

@Entity(tableName = "app_mod_rules")
data class AppModRuleEntity(
    @PrimaryKey val packageName: String,
    val layoutModId: String,
    val themeModId: String,
    val macroModId: String,
    val updatedAt: Long,
)
