package dev.kbd01.ime.clipboard

import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import dev.kbd01.ime.data.db.ClipboardDao
import dev.kbd01.ime.data.db.ClipboardItemEntity
import dev.kbd01.ime.engine.LinkCleaner
import dev.kbd01.ime.engine.TextTransforms
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.security.MessageDigest

/**
 * Watches ClipboardManager changes and writes full entries into Room with precomputed
 * previewText (180 chars), charCount, approxTokens, hasTrackers, and SHA-256 contentHash.
 * - Skips EXTRA_IS_SENSITIVE password clips on Android 13+.
 * - Supports Ephemeral Mode (auto-expiring unpinned clips and 4-8 digit OTP codes after 60s).
 */
class ClipboardWatcher(
    context: Context,
    private val clipboardDao: ClipboardDao,
    private val scope: CoroutineScope,
    private val isEphemeralEnabled: () -> Boolean = { false },
) {
    private val clipboardManager = context.getSystemService(ClipboardManager::class.java)
    private var lastObservedHash: String? = null
    private var listening = false

    private val listener = ClipboardManager.OnPrimaryClipChangedListener {
        captureCurrentClip()
    }

    fun start() {
        if (listening || clipboardManager == null) return
        clipboardManager.addPrimaryClipChangedListener(listener)
        listening = true
        captureCurrentClip()
    }

    fun stop() {
        if (!listening || clipboardManager == null) return
        clipboardManager.removePrimaryClipChangedListener(listener)
        listening = false
    }

    fun purgeExpiredNow() {
        scope.launch(Dispatchers.IO) {
            clipboardDao.purgeExpired(System.currentTimeMillis())
        }
    }

    fun captureCurrentClip() {
        val now = System.currentTimeMillis()
        scope.launch(Dispatchers.IO) {
            clipboardDao.purgeExpired(now)
        }

        val cm = clipboardManager ?: return
        val clip = runCatching { cm.primaryClip }.getOrNull() ?: return
        if (clip.itemCount <= 0) return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val isSensitive = clip.description?.extras?.getBoolean(ClipDescription.EXTRA_IS_SENSITIVE, false) == true
            if (isSensitive) return
        }

        val text = clip.getItemAt(0)?.text?.toString() ?: return
        if (text.isBlank() || text.length > MAX_CLIP_CHARS) return

        val hash = sha256(text)
        if (hash == lastObservedHash) return
        lastObservedHash = hash

        val expiresAt = if (isEphemeralEnabled() || TextTransforms.looksLikeOtp(text)) {
            now + EPHEMERAL_TTL_MS
        } else {
            0L
        }

        scope.launch(Dispatchers.IO) {
            val existingId = clipboardDao.findIdByHash(hash)
            if (existingId != null) {
                clipboardDao.touchTimestamp(existingId, now)
            } else {
                clipboardDao.insert(buildEntity(text, hash, now, expiresAt = expiresAt))
                clipboardDao.trimUnpinned(keepCount = 150)
            }
        }
    }

    companion object {
        const val EPHEMERAL_TTL_MS: Long = 60_000L
        const val MAX_CLIP_CHARS: Int = 5_000_000

        fun buildEntity(
            fullText: String,
            hash: String = sha256(fullText),
            timestamp: Long = System.currentTimeMillis(),
            isPinned: Boolean = false,
            id: Long = 0,
            expiresAt: Long = 0L,
        ): ClipboardItemEntity {
            val preview = buildPreview(fullText)
            val chars = fullText.length
            return ClipboardItemEntity(
                id = id,
                fullText = fullText,
                previewText = preview,
                contentHash = hash,
                charCount = chars,
                approxTokens = chars / 4,
                hasTrackers = LinkCleaner.hasTrackingParams(fullText),
                isPinned = isPinned,
                timestamp = timestamp,
                expiresAt = expiresAt,
            )
        }

        fun buildPreview(fullText: String): String {
            val slice = if (fullText.length > 260) fullText.substring(0, 260) else fullText
            val collapsed = slice.replace(Regex("\\s+"), " ").trim()
            return if (collapsed.length > 180) collapsed.substring(0, 180) else collapsed
        }

        fun sha256(text: String): String {
            val md = MessageDigest.getInstance("SHA-256")
            if (text.length > 200_000) {
                md.update(text.length.toString().toByteArray())
                md.update(text.substring(0, 16_384).toByteArray())
                val mid = text.length / 2
                md.update(text.substring(mid - 8_192, mid + 8_192).toByteArray())
                md.update(text.substring(text.length - 16_384).toByteArray())
            } else {
                md.update(text.toByteArray(Charsets.UTF_8))
            }
            return md.digest().joinToString("") { "%02x".format(it) }
        }
    }
}
