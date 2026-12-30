package dev.kbd01.ime.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class InlineEvaluatorTest {
    @Test
    fun evaluatesArithmetic() {
        val r1 = InlineEvaluator.evaluateBeforeCursor("450*1.18=")
        assertNotNull(r1)
        assertEquals("531", r1?.displayResult)
        assertEquals(9, r1?.charsToReplace)

        val r2 = InlineEvaluator.evaluateBeforeCursor("total is 200+15%=")
        assertNotNull(r2)
        assertEquals("230", r2?.displayResult)

        val r3 = InlineEvaluator.evaluateBeforeCursor("(10+5)*2^3=")
        assertNotNull(r3)
        assertEquals("120", r3?.displayResult)
    }

    @Test
    fun evaluatesUnitConversions() {
        val kg = InlineEvaluator.evaluateBeforeCursor("70kg to lbs=")
        assertNotNull(kg)
        assertEquals("154.32 lbs", kg?.displayResult)

        val temp = InlineEvaluator.evaluateBeforeCursor("212 f to c=")
        assertNotNull(temp)
        assertEquals("100 c", temp?.displayResult)
    }

    @Test
    fun ignoresPlainNumbersAndNonEquals() {
        assertNull(InlineEvaluator.evaluateBeforeCursor("42="))
        assertNull(InlineEvaluator.evaluateBeforeCursor("450*1.18"))
    }
}
