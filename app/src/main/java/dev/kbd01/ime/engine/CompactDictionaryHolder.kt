package dev.kbd01.ime.engine

import com.darkrockstudios.symspellkt.api.DictionaryHolder
import com.darkrockstudios.symspellkt.api.HashFunction
import com.darkrockstudios.symspellkt.common.DictionaryItem
import com.darkrockstudios.symspellkt.common.SpellCheckSettings
import com.darkrockstudios.symspellkt.common.SpellHelper.getEditDeletes

/**
 * Low-RAM DictionaryHolder for 100k+ word mobile IME usage.
 * - Retains ALL 100k+ words in wordsDictionary (exact + prefix matching, incl. all uncensored terms).
 * - Stores SymSpell delete-index buckets as exact-sized Array<String> instead of ArrayList<String>
 *   and indexes deletes for the top `maxDeleteIndexedWords` words PLUS 100% of `priorityTerms`
 *   (contractions + uncensored/profanity/slang), avoiding the 60-120 MB ArrayList bloat of the stock holder.
 */
class CompactDictionaryHolder(
    private val spellCheckSettings: SpellCheckSettings,
    private val hashFunction: HashFunction,
    private val priorityTerms: Set<String> = emptySet(),
    private val maxDeleteIndexedWords: Int = 60_000,
) : DictionaryHolder {

    private val wordsDictionary = HashMap<String, Double>(120_000)
    private val bigramsDictionary = HashMap<String, Double>()
    private val exclusionDictionary = HashMap<String, String>()
    private val deletes = HashMap<Long, Array<String>>(180_000)
    private val tempBuckets = HashMap<Long, ArrayList<String>>(180_000)
    private var deleteIndexedCount = 0
    private var finalized = false

    /**
     * Compact sorted word list used for fast binary-search prefix autocomplete.
     */
    private var sortedWords: Array<String> = emptyArray()

    fun beginBulkLoad() {
        finalized = false
        if (tempBuckets.isEmpty() && deletes.isNotEmpty()) {
            deletes.forEach { (k, v) -> tempBuckets[k] = ArrayList(v.asList()) }
            deletes.clear()
        }
    }

    fun finishBulkLoad() {
        tempBuckets.forEach { (hash, list) ->
            deletes[hash] = list.toTypedArray()
        }
        tempBuckets.clear()
        sortedWords = wordsDictionary.keys.sorted().toTypedArray()
        finalized = true
    }

    override fun addItem(dictionaryItem: DictionaryItem): Boolean {
        if (dictionaryItem.frequency <= 0.0 && spellCheckSettings.countThreshold > 0) {
            return false
        }
        val key = if (spellCheckSettings.lowerCaseTerms) dictionaryItem.term.lowercase() else dictionaryItem.term
        if (key.isEmpty()) return false
        val prev = wordsDictionary[key]
        if (prev != null) {
            wordsDictionary[key] = maxOf(prev, dictionaryItem.frequency)
            return false
        }
        wordsDictionary[key] = dictionaryItem.frequency
        if (key.length > spellCheckSettings.maxLength) {
            spellCheckSettings.maxLength = key.length
        }

        val shouldIndexDeletes = key in priorityTerms || deleteIndexedCount < maxDeleteIndexedWords
        if (shouldIndexDeletes && key.length >= 2) {
            deleteIndexedCount++
            val editDeletes = getEditDeletes(
                key,
                spellCheckSettings.maxEditDistance,
                spellCheckSettings.prefixLength,
                spellCheckSettings.editFactor,
            )
            for (del in editDeletes) {
                val hash = hashFunction.hash(del) ?: continue
                if (!finalized) {
                    val bucket = tempBuckets[hash]
                    if (bucket != null) {
                        bucket.add(key)
                    } else {
                        tempBuckets[hash] = ArrayList<String>(2).apply { add(key) }
                    }
                } else {
                    val existing = deletes[hash]
                    if (existing != null) {
                        val copy = Array(existing.size + 1) { i ->
                            if (i < existing.size) existing[i] else key
                        }
                        deletes[hash] = copy
                    } else {
                        deletes[hash] = arrayOf(key)
                    }
                }
            }
        }
        return true
    }

    override fun getItemFrequency(term: String): Double? = wordsDictionary[term]

    override fun getItemFrequencyBiGram(term: String): Double? = bigramsDictionary[term]

    override fun getDeletes(key: String): ArrayList<String>? {
        val hash = hashFunction.hash(key) ?: return null
        val arr = deletes[hash] ?: tempBuckets[hash]?.toTypedArray() ?: return null
        return ArrayList(arr.asList())
    }

    fun prefixMatches(prefix: String, limit: Int = 8): List<Pair<String, Double>> {
        if (prefix.isEmpty() || sortedWords.isEmpty()) return emptyList()
        val p = prefix.lowercase()
        var lo = 0
        var hi = sortedWords.size
        while (lo < hi) {
            val mid = (lo + hi) ushr 1
            if (sortedWords[mid] < p) lo = mid + 1 else hi = mid
        }
        val candidates = ArrayList<Pair<String, Double>>(24)
        var i = lo
        val maxScan = 300
        while (i < sortedWords.size && i - lo < maxScan) {
            val w = sortedWords[i]
            if (!w.startsWith(p)) break
            if (w != p) {
                val freq = wordsDictionary[w] ?: 0.0
                candidates.add(w to freq)
            }
            i++
        }
        return candidates.sortedByDescending { it.second }.take(limit)
    }

    fun containsExact(word: String): Boolean = wordsDictionary.containsKey(word.lowercase())

    override val wordCount: Int get() = wordsDictionary.size

    override fun clear(): Boolean {
        wordsDictionary.clear()
        bigramsDictionary.clear()
        deletes.clear()
        tempBuckets.clear()
        sortedWords = emptyArray()
        deleteIndexedCount = 0
        return true
    }

    override fun addExclusionItem(key: String, value: String) {
        exclusionDictionary[key] = value
    }

    override fun addExclusionItems(values: Map<String, String>) {
        exclusionDictionary.putAll(values)
    }

    override fun getExclusionItem(key: String): String? = exclusionDictionary[key]
}
