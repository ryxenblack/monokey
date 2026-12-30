package dev.kbd01.ime

import com.darkrockstudios.fdic.FrequencyDictionaryIO
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class FdicRoundTripTest {
    @Test
    fun parsesGeneratedFdicDictionaryAndChecksUncensoredEntries() = runTest {
        val fdicFile = File("src/main/assets/en_100k_uncensored.fdic")
        if (!fdicFile.exists()) return@runTest
        val dict = FrequencyDictionaryIO.readFdic(fdicFile.readBytes())
        assertEquals("en", dict.locale)
        assertEquals(1, dict.ngrams)
        assertTrue("Expected >100k terms, got ${dict.termCount}", dict.termCount > 100_000)
        assertTrue((dict.terms["the"] ?: 0L) > 10_000_000L)
        assertTrue((dict.terms["fuck"] ?: 0L) > 1_000_000L)
        assertTrue((dict.terms["shit"] ?: 0L) > 1_000_000L)
        assertTrue((dict.terms["fucking"] ?: 0L) > (dict.terms["ducking"] ?: 0L))
        assertTrue((dict.terms["don't"] ?: 0L) > 1_000_000L)
        assertTrue((dict.terms["can't"] ?: 0L) > 1_000_000L)
    }
}
