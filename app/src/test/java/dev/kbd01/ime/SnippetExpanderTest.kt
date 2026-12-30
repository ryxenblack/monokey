package dev.kbd01.ime.engine

import dev.kbd01.ime.data.db.SnippetEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDateTime

class SnippetExpanderTest {
    @Test
    fun extractsTriggerToken() {
        assertEquals(";date", SnippetExpander.extractTriggerBeforeCursor("today is ;date"))
        assertEquals(";mail", SnippetExpander.extractTriggerBeforeCursor(";mail"))
        assertNull(SnippetExpander.extractTriggerBeforeCursor("plain text"))
        assertNull(SnippetExpander.extractTriggerBeforeCursor(";"))
    }

    @Test
    fun resolvesDynamicDateAndTime() {
        val fixed = LocalDateTime.of(2026, 12, 30, 14, 5)
        assertEquals("2026-12-30", SnippetExpander.resolveExpansion(SnippetEntity(trigger = ";date", expansion = "{{DATE}}", isDynamic = true), fixed))
        assertEquals("14:05", SnippetExpander.resolveExpansion(SnippetEntity(trigger = ";time", expansion = "{{TIME}}", isDynamic = true), fixed))
        assertEquals("2026-12-30 14:05", SnippetExpander.resolveExpansion(SnippetEntity(trigger = ";now", expansion = "{{DATETIME}}", isDynamic = true), fixed))
    }

    @Test
    fun parsesTabStopsInOrder() {
        val link = SnippetExpander.expandWithTabStops(SnippetEntity(trigger = ";link", expansion = "[\$1](\$2)"))
        assertEquals("[]()", link.text)
        assertEquals(listOf(1, 3), link.tabStops)

        val greet = SnippetExpander.expandWithTabStops(SnippetEntity(trigger = ";greet", expansion = "Hi \$1,\n\n\$2"))
        assertEquals("Hi ,\n\n", greet.text)
        assertEquals(listOf(3, 6), greet.tabStops)

        val reverse = SnippetExpander.expandWithTabStops(SnippetEntity(trigger = ";rev", expansion = "\$2:\$1"))
        assertEquals(":", reverse.text)
        assertEquals(listOf(1, 0), reverse.tabStops)
    }
}
