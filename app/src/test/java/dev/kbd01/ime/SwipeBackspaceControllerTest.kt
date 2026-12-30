package dev.kbd01.ime.engine

import org.junit.Assert.assertEquals
import org.junit.Test

class SwipeBackspaceControllerTest {
    @Test
    fun treatsNewlineAsSingleDiscreteStepAndStepsBackwardByWord() {
        val text = "line one\nhello world "
        val steps = SwipeBackspaceController.computeBackwardSteps(text)
        // Step 1: "world " (6 chars)
        assertEquals("world ", text.substring(text.length - steps[0]))
        // Step 2: "hello world " (12 chars)
        assertEquals("hello world ", text.substring(text.length - steps[1]))
        // Step 3: "\nhello world " (newline is strictly a SINGLE step!)
        assertEquals("\nhello world ", text.substring(text.length - steps[2]))
        // Step 4: "one\nhello world "
        assertEquals("one\nhello world ", text.substring(text.length - steps[3]))
    }

    @Test
    fun respectsDeadzoneAndCancelsWhenSlidingBackRight() {
        val deadzone = 18f
        val step = 26f
        val maxSteps = 5

        // Inside deadzone -> 0
        assertEquals(0, SwipeBackspaceController.targetWordCount(100f, 85f, deadzone, step, maxSteps))
        // Just past deadzone -> 1 word
        assertEquals(1, SwipeBackspaceController.targetWordCount(100f, 80f, deadzone, step, maxSteps))
        // Drag further left -> 2 words
        assertEquals(2, SwipeBackspaceController.targetWordCount(100f, 54f, deadzone, step, maxSteps))
        // Slide back right inside deadzone -> 0 (cancels cleanly)
        assertEquals(0, SwipeBackspaceController.targetWordCount(100f, 92f, deadzone, step, maxSteps))
        // Clamp at maxSteps
        assertEquals(maxSteps, SwipeBackspaceController.targetWordCount(500f, 0f, deadzone, step, maxSteps))
    }

    @Test
    fun highlightsExactCountOrZero() {
        val steps = intArrayOf(6, 12, 13)
        assertEquals(0, SwipeBackspaceController.charsToHighlight(steps, 0))
        assertEquals(6, SwipeBackspaceController.charsToHighlight(steps, 1))
        assertEquals(13, SwipeBackspaceController.charsToHighlight(steps, 3))
        assertEquals(13, SwipeBackspaceController.charsToHighlight(steps, 9))
    }
}
