package dev.kbd01.ime.engine

import java.net.URI

/**
 * Offline URL tracking-parameter stripper.
 * Removes common tracking params while preserving functional query args and URL fragments.
 */
object LinkCleaner {
    private val exactTrackingKeys = setOf(
        "si",
        "igsh",
        "igshid",
        "fbclid",
        "gclid",
        "gclsrc",
        "dclid",
        "msclkid",
        "yclid",
        "mc_cid",
        "mc_eid",
        "ref_src",
        "ref_url",
        "spm",
        "mkt_tok",
        "_hsenc",
        "_hsmi",
        "vero_id",
        "oly_anon_id",
        "oly_enc_id",
        "s_kwcid",
    )

    private val urlRegex = Regex("""https?://[^\s<>"]+""", RegexOption.IGNORE_CASE)

    fun hasTrackingParams(text: String): Boolean {
        if (!text.contains("http://", ignoreCase = true) && !text.contains("https://", ignoreCase = true)) {
            return false
        }
        return urlRegex.findAll(text).any { match ->
            val cleaned = cleanSingleUrl(match.value)
            cleaned != match.value
        }
    }

    fun cleanText(text: String): String {
        if (!text.contains("http://", ignoreCase = true) && !text.contains("https://", ignoreCase = true)) {
            return text
        }
        return urlRegex.replace(text) { match ->
            cleanSingleUrl(match.value)
        }
    }

    fun cleanSingleUrl(raw: String): String {
        // Preserve trailing punctuation commonly attached in prose (e.g., "...?utm_source=x.")
        var trailing = ""
        var url = raw
        while (url.isNotEmpty() && url.last() in charArrayOf('.', ',', ';', ')', ']')) {
            trailing = url.last() + trailing
            url = url.dropLast(1)
        }

        val qIdx = url.indexOf('?')
        if (qIdx == -1) return raw

        val hashIdx = url.indexOf('#', startIndex = qIdx)
        val base = url.substring(0, qIdx)
        val query = if (hashIdx >= 0) url.substring(qIdx + 1, hashIdx) else url.substring(qIdx + 1)
        val fragment = if (hashIdx >= 0) url.substring(hashIdx) else ""

        if (query.isEmpty()) return raw

        val kept = query.split('&').filter { pair ->
            if (pair.isEmpty()) return@filter false
            val key = pair.substringBefore('=').lowercase()
            !isTrackingKey(key)
        }

        val rebuilt = if (kept.isEmpty()) {
            "$base$fragment"
        } else {
            "$base?${kept.joinToString("&")}$fragment"
        }
        // Validate it still parses cleanly when possible
        return if (runCatching { URI(rebuilt) }.isSuccess) rebuilt + trailing else rebuilt + trailing
    }

    private fun isTrackingKey(lowerKey: String): Boolean {
        return lowerKey.startsWith("utm_") || lowerKey in exactTrackingKeys
    }
}
