package dev.kbd01.ime.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TextTransformsTest {
    @Test
    fun appliesAllSelectionTransforms() {
        assertEquals("HELLO WORLD", TextTransforms.apply("hello world", SelectionTransform.UPPER))
        assertEquals("hello world", TextTransforms.apply("HELLO WORLD", SelectionTransform.LOWER))
        assertEquals("Hello World", TextTransforms.apply("hello world", SelectionTransform.TITLE))
        assertEquals("`foo`", TextTransforms.apply("foo", SelectionTransform.CODE))
        assertEquals("\"foo\"", TextTransforms.apply("foo", SelectionTransform.QUOTE))
        assertEquals("(foo)", TextTransforms.apply("foo", SelectionTransform.WRAP))
        assertEquals("a b c", TextTransforms.apply("  a   b\tc  ", SelectionTransform.STRIP_SPACES))
        assertEquals("11C · 2W", TextTransforms.selectionStatsLabel("hello world"))
    }

    @Test
    fun detectsOtpCodesForEphemeralExpiry() {
        assertTrue(TextTransforms.looksLikeOtp("482910"))
        assertTrue(TextTransforms.looksLikeOtp("Your verification code is 739104"))
        assertFalse(TextTransforms.looksLikeOtp("See you at dinner tonight"))
        assertFalse(TextTransforms.looksLikeOtp("12"))
    }
}
