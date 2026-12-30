package dev.kbd01.ime.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ClipboardDao {
    @Query(
        """
        SELECT id, previewText, charCount, approxTokens, hasTrackers, isPinned, timestamp, expiresAt
        FROM clipboard_items
        ORDER BY isPinned DESC, timestamp DESC
        LIMIT :limit
        """,
    )
    fun observePreviews(limit: Int = 100): Flow<List<ClipboardPreview>>

    @Query(
        """
        SELECT id, previewText, charCount, approxTokens, hasTrackers, isPinned, timestamp, expiresAt
        FROM clipboard_items
        WHERE (:pinnedOnly = 0 OR isPinned = 1)
          AND (:query = '' OR fullText LIKE '%' || :query || '%')
        ORDER BY isPinned DESC, timestamp DESC
        LIMIT :limit
        """,
    )
    fun searchPreviews(query: String, pinnedOnly: Boolean, limit: Int = 100): Flow<List<ClipboardPreview>>

    @Query("DELETE FROM clipboard_items WHERE isPinned = 0 AND expiresAt > 0 AND expiresAt <= :nowMs")
    suspend fun purgeExpired(nowMs: Long)

    @Query("SELECT fullText FROM clipboard_items WHERE id = :id LIMIT 1")
    suspend fun getFullText(id: Long): String?

    @Query("SELECT * FROM clipboard_items WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): ClipboardItemEntity?

    @Query("SELECT id FROM clipboard_items WHERE contentHash = :hash LIMIT 1")
    suspend fun findIdByHash(hash: String): Long?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: ClipboardItemEntity): Long

    @Query("UPDATE clipboard_items SET timestamp = :timestamp WHERE id = :id")
    suspend fun touchTimestamp(id: Long, timestamp: Long)

    @Query(
        """
        UPDATE clipboard_items
        SET fullText = :fullText,
            previewText = :previewText,
            contentHash = :contentHash,
            charCount = :charCount,
            approxTokens = :approxTokens,
            hasTrackers = :hasTrackers,
            timestamp = :timestamp
        WHERE id = :id
        """,
    )
    suspend fun updateContent(
        id: Long,
        fullText: String,
        previewText: String,
        contentHash: String,
        charCount: Int,
        approxTokens: Int,
        hasTrackers: Boolean,
        timestamp: Long,
    )

    @Query("UPDATE clipboard_items SET isPinned = :pinned WHERE id = :id")
    suspend fun setPinned(id: Long, pinned: Boolean)

    @Query("DELETE FROM clipboard_items WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM clipboard_items WHERE isPinned = 0 AND id NOT IN (SELECT id FROM clipboard_items WHERE isPinned = 0 ORDER BY timestamp DESC LIMIT :keepCount)")
    suspend fun trimUnpinned(keepCount: Int = 150)
}

@Dao
interface SnippetDao {
    @Query("SELECT * FROM snippets ORDER BY trigger ASC")
    fun observeAll(): Flow<List<SnippetEntity>>

    @Query("SELECT * FROM snippets ORDER BY trigger ASC")
    suspend fun getAll(): List<SnippetEntity>

    @Query("SELECT * FROM snippets WHERE trigger = :trigger LIMIT 1")
    suspend fun findByTrigger(trigger: String): SnippetEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(snippet: SnippetEntity): Long

    @Query("DELETE FROM snippets WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT COUNT(*) FROM snippets")
    suspend fun count(): Int
}

@Dao
interface ScratchpadDao {
    @Query("SELECT * FROM scratchpad WHERE id = 1 LIMIT 1")
    fun observe(): Flow<ScratchpadEntity?>

    @Query("SELECT content FROM scratchpad WHERE id = 1 LIMIT 1")
    suspend fun getContent(): String?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(entity: ScratchpadEntity)
}

@Dao
interface UserNgramDao {
    @Query("SELECT * FROM user_unigrams ORDER BY count DESC, lastUsedAt DESC LIMIT :limit")
    fun observeTopUnigrams(limit: Int = 200): Flow<List<UserUnigramEntity>>

    @Query("SELECT * FROM user_unigrams WHERE word = :word LIMIT 1")
    suspend fun getUnigram(word: String): UserUnigramEntity?

    @Query("SELECT * FROM user_unigrams ORDER BY count DESC LIMIT :limit")
    suspend fun getTopUnigrams(limit: Int = 500): List<UserUnigramEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUnigram(entity: UserUnigramEntity)

    @Query("DELETE FROM user_unigrams WHERE word = :word")
    suspend fun deleteUnigram(word: String)

    @Query("SELECT * FROM user_bigrams WHERE prevWord = :prevWord ORDER BY count DESC LIMIT :limit")
    suspend fun getNextWords(prevWord: String, limit: Int = 12): List<UserBigramEntity>

    @Query("SELECT * FROM user_bigrams WHERE prevWord = :prevWord AND nextWord = :nextWord LIMIT 1")
    suspend fun getBigram(prevWord: String, nextWord: String): UserBigramEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBigram(entity: UserBigramEntity)

    @Query("SELECT * FROM user_bigrams ORDER BY count DESC, lastUsedAt DESC LIMIT :limit")
    fun observeTopBigrams(limit: Int = 120): Flow<List<UserBigramEntity>>

    @Query("SELECT * FROM user_bigrams ORDER BY count DESC LIMIT :limit")
    suspend fun getTopBigrams(limit: Int = 500): List<UserBigramEntity>

    @Query("DELETE FROM user_bigrams WHERE prevWord = :prevWord AND nextWord = :nextWord")
    suspend fun deleteBigram(prevWord: String, nextWord: String)

    @Query("DELETE FROM user_unigrams")
    suspend fun clearUnigrams()

    @Query("DELETE FROM user_bigrams")
    suspend fun clearBigrams()
}

@Dao
interface StatsDao {
    @Query("SELECT * FROM daily_stats WHERE dayKey >= :sinceDay ORDER BY dayKey ASC")
    fun observeRecentDays(sinceDay: String): Flow<List<DailyStatEntity>>

    @Query("SELECT * FROM daily_stats ORDER BY dayKey DESC LIMIT 7")
    fun observeLastSevenDays(): Flow<List<DailyStatEntity>>

    @Query("SELECT * FROM daily_stats WHERE dayKey = :dayKey LIMIT 1")
    suspend fun getDay(dayKey: String): DailyStatEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDay(entity: DailyStatEntity)

    @Query("SELECT * FROM daily_stats")
    fun observeAllDays(): Flow<List<DailyStatEntity>>

    @Query("SELECT * FROM typo_stats ORDER BY count DESC LIMIT :limit")
    fun observeTopTypos(limit: Int = 6): Flow<List<TypoStatEntity>>

    @Query("SELECT * FROM typo_stats WHERE typed = :typed AND corrected = :corrected LIMIT 1")
    suspend fun getTypo(typed: String, corrected: String): TypoStatEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTypo(entity: TypoStatEntity)

    @Query("DELETE FROM daily_stats")
    suspend fun clearDailyStats()

    @Query("DELETE FROM typo_stats")
    suspend fun clearTypoStats()
}

@Dao
interface ModDao {
    @Query("SELECT * FROM installed_mods ORDER BY isBuiltIn DESC, name ASC")
    fun observeAll(): Flow<List<InstalledModEntity>>

    @Query("SELECT * FROM installed_mods ORDER BY isBuiltIn DESC, name ASC")
    suspend fun getAll(): List<InstalledModEntity>

    @Query("SELECT * FROM installed_mods WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): InstalledModEntity?

    @Query("SELECT * FROM installed_mods WHERE category = :category ORDER BY isBuiltIn DESC, name ASC")
    suspend fun getByCategory(category: String): List<InstalledModEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(mod: InstalledModEntity)

    @Query("UPDATE installed_mods SET isEnabled = :enabled WHERE id = :id")
    suspend fun setEnabled(id: String, enabled: Boolean)

    @Query("DELETE FROM installed_mods WHERE id = :id AND isBuiltIn = 0")
    suspend fun deleteById(id: String)

    @Query("SELECT COUNT(*) FROM installed_mods")
    suspend fun count(): Int
}

@Dao
interface AppModRuleDao {
    @Query("SELECT * FROM app_mod_rules ORDER BY packageName ASC")
    fun observeAll(): Flow<List<AppModRuleEntity>>

    @Query("SELECT * FROM app_mod_rules WHERE packageName = :packageName LIMIT 1")
    suspend fun getForPackage(packageName: String): AppModRuleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(rule: AppModRuleEntity)

    @Query("DELETE FROM app_mod_rules WHERE packageName = :packageName")
    suspend fun deleteByPackage(packageName: String)
}
