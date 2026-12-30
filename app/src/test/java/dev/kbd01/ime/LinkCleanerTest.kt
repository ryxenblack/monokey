package dev.kbd01.ime.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LinkCleanerTest {
    @Test
    fun stripsTrackingParamsAndPreservesFunctionalOnes() {
        val dirty = "https://example.com/post?id=42&utm_source=x&fbclid=abc&igsh=xyz&si=123&gclid=999#top"
        assertTrue(LinkCleaner.hasTrackingParams(dirty))
        assertEquals("https://example.com/post?id=42#top", LinkCleaner.cleanText(dirty))
    }

    @Test
    fun stripsQueryMarkWhenOnlyTrackersExist() {
        val dirty = "Check https://youtu.be/abc?si=track123."
        assertTrue(LinkCleaner.hasTrackingParams(dirty))
        assertEquals("Check https://youtu.be/abc.", LinkCleaner.cleanText(dirty))
    }

    @Test
    fun leavesCleanUrlsUntouched() {
        val clean = "https://example.com/docs?page=2#install"
        assertFalse(LinkCleaner.hasTrackingParams(clean))
        assertEquals(clean, LinkCleaner.cleanText(clean))
    }
}
