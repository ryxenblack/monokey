package dev.kbd01.ime.engine

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SuggestionEngineTest {
    @Test
    fun ranksSpatialTyposSplitsAndProtectsUncensoredWords() = runTest {
        val fdicFile = File("src/main/assets/en_100k_uncensored.fdic")
        val priorityFile = File("src/main/assets/priority_terms.txt")
        if (!fdicFile.exists()) return@runTest
        val priority = if (priorityFile.exists()) {
            priorityFile.readLines().filter { it.isNotBlank() }.toSet()
        } else {
            emptySet()
        }

        val engine = SuggestionEngine(ngramDao = null)
        engine.loadFromBytes(fdicFile.readBytes(), priority)
        assertTrue(engine.isLoaded)
        assertTrue(engine.wordCount > 100_000)

        // Spatial weighting: g is adjacent to h -> "the" beats "age"
        val tge = engine.suggest("tge", maxResults = 3)
        assertEquals("the", tge.firstOrNull())

        // Missed-space splitter
        val split = engine.suggest("cantwait", maxResults = 3)
        assertTrue("Expected 'can't wait' in $split", split.any { it == "can't wait" })

        // Uncensored words are NEVER autocorrected to "ducking" or "shot"
        assertNull(engine.autocorrectOnSpace("fuck"))
        assertNull(engine.autocorrectOnSpace("fucking"))
        assertNull(engine.autocorrectOnSpace("shit"))

        // Contraction fix (unambiguous) vs ambiguous real words kept intact
        assertEquals("can't", engine.autocorrectOnSpace("cant"))
        assertEquals("don't", engine.autocorrectOnSpace("dont"))
        assertNull(engine.autocorrectOnSpace("were"))
        assertNull(engine.autocorrectOnSpace("ill"))
    }
}
