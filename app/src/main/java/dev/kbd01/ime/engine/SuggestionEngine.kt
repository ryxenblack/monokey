package dev.kbd01.ime.engine

import com.darkrockstudios.fdic.FrequencyDictionaryIO
import com.darkrockstudios.symspellkt.common.DamerauLevenshteinDistance
import com.darkrockstudios.symspellkt.common.DictionaryItem
import com.darkrockstudios.symspellkt.common.Murmur3HashFunction
import com.darkrockstudios.symspellkt.common.SpellCheckSettings
import com.darkrockstudios.symspellkt.common.Verbosity
import com.darkrockstudios.symspellkt.impl.SymSpell
import dev.kbd01.ime.data.db.UserNgramDao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import kotlin.math.log10

/**
 * 3-Layer Offline Suggestion Engine:
 *   Layer 1: SymSpellKt 3.4.0 binary .fdic lookup (loaded directly via FrequencyDictionaryIO)
 *   Layer 2: QWERTY spatial distance re-ranking + missed-space splitter
 *   Layer 3: Room local unigram/bigram personal learning (strictly gated)
 */
class SuggestionEngine(
    private val ngramDao: UserNgramDao? = null,
) {
    private val settings = SpellCheckSettings(
        verbosity = Verbosity.All,
        topK = 24,
        lowerCaseTerms = true,
        maxEditDistance = 2.0,
        prefixLength = 5,
        countThreshold = 1,
        editFactor = 0.35,
        ignoreUnknown = true,
        doKeySplit = false,
    )
    private val holder = CompactDictionaryHolder(
        spellCheckSettings = settings,
        hashFunction = Murmur3HashFunction(),
    )
    @Volatile
    private var symSpell: SymSpell? = null

    @Volatile
    private var activeHolder: CompactDictionaryHolder = holder

    @Volatile
    var isLoaded: Boolean = false
        private set

    val wordCount: Int get() = activeHolder.wordCount

    // Lightweight in-memory mirror of top personal unigrams for sub-ms lookup
    private val personalUnigrams = HashMap<String, Int>(256)
    private val personalBigrams = HashMap<String, HashMap<String, Int>>(128)

    // Unambiguous contractions safe to auto-replace on Space even if the bare form appears in wiki lists.
    private val autoApostropheFixes = mapOf(
        "cant" to "can't",
        "dont" to "don't",
        "wont" to "won't",
        "didnt" to "didn't",
        "isnt" to "isn't",
        "arent" to "aren't",
        "wasnt" to "wasn't",
        "werent" to "weren't",
        "couldnt" to "couldn't",
        "wouldnt" to "wouldn't",
        "shouldnt" to "shouldn't",
        "hasnt" to "hasn't",
        "havent" to "haven't",
        "hadnt" to "hadn't",
        "doesnt" to "doesn't",
        "aint" to "ain't",
        "im" to "i'm",
        "ive" to "i've",
        "youre" to "you're",
        "youve" to "you've",
        "youll" to "you'll",
        "theyre" to "they're",
        "thats" to "that's",
        "whats" to "what's",
        "theres" to "there's",
    )

    // Ambiguous forms offered in the suggestion bar without forcing Spacebar replacement.
    private val apostropheFixes = autoApostropheFixes + mapOf(
        "ill" to "i'll",
        "were" to "we're",
    )

    suspend fun loadFromBytes(
        fdicBytes: ByteArray,
        priorityTerms: Set<String> = emptySet(),
    ) = withContext(Dispatchers.IO) {
        val dict = FrequencyDictionaryIO.readFdic(fdicBytes)
        val localHolder = CompactDictionaryHolder(
            spellCheckSettings = settings,
            hashFunction = Murmur3HashFunction(),
            priorityTerms = priorityTerms,
            maxDeleteIndexedWords = 60_000,
        )
        localHolder.beginBulkLoad()
        // Populate in descending frequency order so top conversational words get delete-indexed first.
        val sortedEntries = dict.terms.entries.sortedByDescending { it.value }
        var idx = 0
        for ((term, freq) in sortedEntries) {
            localHolder.addItem(DictionaryItem(term, freq.toDouble(), -1.0))
            idx++
            if (idx % 4096 == 0) yield()
        }
        localHolder.finishBulkLoad()

        // Transfer into active engine instance
        val spell = SymSpell(
            dictionaryHolder = localHolder,
            stringDistance = DamerauLevenshteinDistance(),
            spellCheckSettings = settings,
        )
        activeHolder = localHolder
        symSpell = spell
        isLoaded = true
        refreshPersonalCache()
    }

    suspend fun refreshPersonalCache() = withContext(Dispatchers.IO) {
        val dao = ngramDao ?: return@withContext
        val unis = dao.getTopUnigrams(500)
        val bis = dao.getTopBigrams(500)
        synchronized(personalUnigrams) {
            personalUnigrams.clear()
            for (u in unis) personalUnigrams[u.word] = u.count
        }
        synchronized(personalBigrams) {
            personalBigrams.clear()
            for (b in bis) {
                personalBigrams.getOrPut(b.prevWord) { HashMap() }[b.nextWord] = b.count
            }
        }
    }

    suspend fun recordCommittedWord(prevWord: String?, word: String, learningAllowed: Boolean) {
        if (!learningAllowed) return
        val clean = word.trim().lowercase()
        if (clean.length < 2 || clean.length > 28) return
        if (!clean.all { it.isLetter() || it == '\'' }) return

        val now = System.currentTimeMillis()
        synchronized(personalUnigrams) {
            personalUnigrams[clean] = (personalUnigrams[clean] ?: 0) + 1
        }
        val cleanPrev = prevWord?.trim()?.lowercase()?.takeIf { it.length >= 1 && it.all { c -> c.isLetter() || c == '\'' } }
        if (cleanPrev != null) {
            synchronized(personalBigrams) {
                val inner = personalBigrams.getOrPut(cleanPrev) { HashMap() }
                inner[clean] = (inner[clean] ?: 0) + 1
            }
        }

        withContext(Dispatchers.IO) {
            val dao = ngramDao ?: return@withContext
            val existing = dao.getUnigram(clean)
            dao.upsertUnigram(
                dev.kbd01.ime.data.db.UserUnigramEntity(
                    word = clean,
                    count = (existing?.count ?: 0) + 1,
                    lastUsedAt = now,
                ),
            )
            if (cleanPrev != null) {
                val exBi = dao.getBigram(cleanPrev, clean)
                dao.upsertBigram(
                    dev.kbd01.ime.data.db.UserBigramEntity(
                        prevWord = cleanPrev,
                        nextWord = clean,
                        count = (exBi?.count ?: 0) + 1,
                        lastUsedAt = now,
                    ),
                )
            }
        }
    }

    fun suggest(
        rawToken: String,
        prevWord: String? = null,
        maxResults: Int = 3,
    ): List<String> {
        val spell = symSpell ?: return emptyList()
        if (rawToken.isBlank()) {
            return nextWordPredictions(prevWord, maxResults)
        }

        val token = rawToken.lowercase()
        val shouldCapitalize = rawToken.first().isUpperCase()
        val isAllCaps = rawToken.length > 1 && rawToken.all { !it.isLetter() || it.isUpperCase() }

        val prevClean = prevWord?.lowercase()
        val bigramBoosts: Map<String, Int> = if (prevClean != null) {
            synchronized(personalBigrams) { personalBigrams[prevClean]?.toMap() ?: emptyMap() }
        } else {
            emptyMap()
        }

        val scores = HashMap<String, Double>(24)

        // Direct contraction fix check (e.g. "cant" -> "can't")
        apostropheFixes[token]?.let { fixed ->
            val f = activeHolder.getItemFrequency(fixed) ?: 5_000_000.0
            scores[fixed] = 10.5 + log10(f + 1.0)
        }

        // Exact dictionary match keeps strong priority so valid slang/profanity never gets clobbered.
        activeHolder.getItemFrequency(token)?.let { exactFreq ->
            scores[token] = 11.2 + log10(exactFreq + 1.0) * 0.9
        }

        // Layer 1: SymSpell lookup (edit distance <= 2)
        val fuzzy = runCatching {
            spell.lookup(token, Verbosity.All, if (token.length <= 3) 1.0 else 2.0)
        }.getOrDefault(emptyList())

        for (item in fuzzy) {
            val term = item.term
            // Layer 2: QWERTY spatial edit cost re-ranking
            val spatialCost = QwertyGeometry.spatialEditCost(token, term)
            val freqScore = log10(item.frequency + 1.0)
            val personalCount = synchronized(personalUnigrams) { personalUnigrams[term] ?: 0 }
            val bigramCount = bigramBoosts[term] ?: 0
            val score = 11.0 - spatialCost * 4.4 +
                freqScore * 0.72 +
                minOf(personalCount, 20) * 0.25 +
                minOf(bigramCount, 12) * 0.45
            val prev = scores[term]
            if (prev == null || score > prev) scores[term] = score
        }

        // Prefix completion (useful while actively typing mid-word)
        if (token.length >= 2) {
            val prefixes = activeHolder.prefixMatches(token, limit = 6)
            for ((term, freq) in prefixes) {
                val lenPenalty = (term.length - token.length) * 0.25
                val personalCount = synchronized(personalUnigrams) { personalUnigrams[term] ?: 0 }
                val score = 9.0 - lenPenalty + log10(freq + 1.0) * 0.65 + minOf(personalCount, 20) * 0.2
                val prev = scores[term]
                if (prev == null || score > prev) scores[term] = score
            }
        }

        // Personal unigram prefix matches (custom slang/names)
        if (token.length >= 2) {
            synchronized(personalUnigrams) {
                for ((word, count) in personalUnigrams) {
                    if (word.startsWith(token)) {
                        val s = 9.8 + minOf(count, 25) * 0.3
                        val prev = scores[word]
                        if (prev == null || s > prev) scores[word] = s
                    }
                }
            }
        }

        // Layer 2b: Missed-space splitter when no exact word and weak matches (e.g. "cantwait" -> "can't wait")
        val bestScore = scores.values.maxOrNull() ?: 0.0
        val hasExact = activeHolder.containsExact(token)
        if (!hasExact && token.length >= 4 && bestScore < 14.5) {
            trySplitWord(token)?.let { split ->
                scores[split] = maxOf(scores[split] ?: 0.0, bestScore + 2.8)
            }
        }

        return scores.entries
            .sortedByDescending { it.value }
            .take(maxResults)
            .map { applyCase(it.key, shouldCapitalize, isAllCaps) }
    }

    /**
     * Returns best autocorrect replacement on Spacebar press, or null if input should stay as typed.
     */
    fun autocorrectOnSpace(rawToken: String): String? {
        if (!isLoaded || rawToken.length < 2) return null
        val lower = rawToken.lowercase()
        val shouldCapitalize = rawToken.first().isUpperCase()
        val isAllCaps = rawToken.length > 1 && rawToken.all { !it.isLetter() || it.isUpperCase() }
        // Never autocorrect known personal words
        if (synchronized(personalUnigrams) { personalUnigrams.containsKey(lower) }) return null
        // Always fix unambiguous apostrophe-dropped contractions (e.g. "cant" -> "can't")
        autoApostropheFixes[lower]?.let { fixed ->
            return applyCase(fixed, shouldCapitalize, isAllCaps)
        }
        // Never autocorrect exact valid dictionary words (protects fuck, shit, were, ill, slang, etc.)
        if (activeHolder.containsExact(lower)) return null
        val top = suggest(rawToken, maxResults = 1).firstOrNull() ?: return null
        if (top.equals(rawToken, ignoreCase = true)) return null
        val topLower = top.lowercase()
        if (topLower.contains(' ')) return top
        val cost = QwertyGeometry.spatialEditCost(lower, topLower)
        return if (cost <= 1.15f) top else null
    }

    private fun trySplitWord(token: String): String? {
        var bestPair: String? = null
        var bestScore = Double.NEGATIVE_INFINITY
        for (i in 2..token.length - 2) {
            val rawLeft = token.substring(0, i)
            val rawRight = token.substring(i)
            val left = apostropheFixes[rawLeft] ?: rawLeft
            val right = apostropheFixes[rawRight] ?: rawRight
            val fLeft = activeHolder.getItemFrequency(left) ?: continue
            val fRight = activeHolder.getItemFrequency(right) ?: continue
            val combined = log10(fLeft + 1.0) + log10(fRight + 1.0)
            if (combined > bestScore) {
                bestScore = combined
                bestPair = "$left $right"
            }
        }
        return if (bestScore >= 8.0) bestPair else null
    }

    private fun nextWordPredictions(prevWord: String?, limit: Int): List<String> {
        val prev = prevWord?.lowercase() ?: return emptyList()
        val inner = synchronized(personalBigrams) { personalBigrams[prev]?.toMap() } ?: return emptyList()
        return inner.entries
            .sortedByDescending { it.value }
            .take(limit)
            .map { it.key }
    }

    private fun applyCase(word: String, capFirst: Boolean, allCaps: Boolean): String {
        return when {
            allCaps -> word.uppercase()
            capFirst -> word.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
            else -> word
        }
    }

    fun clearPersonalCache() {
        synchronized(personalUnigrams) { personalUnigrams.clear() }
        synchronized(personalBigrams) { personalBigrams.clear() }
    }
}
