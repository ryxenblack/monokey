package dev.kbd01.ime.engine

import dev.kbd01.ime.data.db.SnippetEntity
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter

object SnippetExpander {
    private val dateFmt = DateTimeFormatter.ofPattern("yyyy-MM-dd")
    private val timeFmt = DateTimeFormatter.ofPattern("HH:mm")
    private val dateTimeFmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
    private val tabStopRegex = Regex("""\$(\d+)""")

    data class ExpandedSnippet(
        val text: String,
        /** Ordered character indices inside `text` for $1, $2, $3... */
        val tabStops: List<Int>,
    )

    val defaultSnippets: List<SnippetEntity> = listOf(
        SnippetEntity(trigger = ";date", expansion = "{{DATE}}", isDynamic = true),
        SnippetEntity(trigger = ";time", expansion = "{{TIME}}", isDynamic = true),
        SnippetEntity(trigger = ";now", expansion = "{{DATETIME}}", isDynamic = true),
        SnippetEntity(trigger = ";shrug", expansion = "¯\\_(ツ)_/¯", isDynamic = false),
        SnippetEntity(trigger = ";mail", expansion = "you@example.com", isDynamic = false),
        SnippetEntity(trigger = ";link", expansion = "[$1]($2)", isDynamic = false),
        SnippetEntity(trigger = ";greet", expansion = "Hi \$1,\n\n\$2", isDynamic = false),
    )

    fun extractTriggerBeforeCursor(textBeforeCursor: String): String? {
        if (textBeforeCursor.isEmpty()) return null
        var i = textBeforeCursor.length
        while (i > 0 && !textBeforeCursor[i - 1].isWhitespace()) i--
        val token = textBeforeCursor.substring(i)
        return token.takeIf { it.startsWith(";") && it.length >= 2 }
    }

    fun resolveExpansion(
        snippet: SnippetEntity,
        now: LocalDateTime = LocalDateTime.now(),
    ): String {
        return when (snippet.expansion) {
            "{{DATE}}" -> LocalDate.of(now.year, now.month, now.dayOfMonth).format(dateFmt)
            "{{TIME}}" -> LocalTime.of(now.hour, now.minute).format(timeFmt)
            "{{DATETIME}}" -> now.format(dateTimeFmt)
            else -> snippet.expansion
                .replace("{{DATE}}", now.toLocalDate().format(dateFmt))
                .replace("{{TIME}}", now.toLocalTime().format(timeFmt))
                .replace("{{DATETIME}}", now.format(dateTimeFmt))
        }
    }

    /**
     * Resolves dynamic tokens AND strips `$1`, `$2`, ... placeholders, returning exact
     * ordered cursor jump offsets in the resulting text.
     */
    fun expandWithTabStops(
        snippet: SnippetEntity,
        now: LocalDateTime = LocalDateTime.now(),
    ): ExpandedSnippet {
        val raw = resolveExpansion(snippet, now)
        val matches = tabStopRegex.findAll(raw).toList()
        if (matches.isEmpty()) {
            return ExpandedSnippet(text = raw, tabStops = emptyList())
        }
        val sb = StringBuilder(raw.length)
        val stopByNum = LinkedHashMap<Int, Int>()
        var cursor = 0
        for (m in matches) {
            sb.append(raw, cursor, m.range.first)
            val num = m.groupValues[1].toIntOrNull() ?: 0
            stopByNum[num] = sb.length
            cursor = m.range.last + 1
        }
        sb.append(raw, cursor, raw.length)
        val orderedStops = stopByNum.entries.sortedBy { it.key }.map { it.value }
        return ExpandedSnippet(text = sb.toString(), tabStops = orderedStops)
    }
}
