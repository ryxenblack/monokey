package dev.kbd01.ime.engine

/**
 * Pure Kotlin progressive swipe-backspace word-boundary stepper (exact Gboard behavior).
 *
 * Rules:
 * - Deadzone: does NOT activate until (startX - currentX) > deadzonePx (default 18dp).
 * - Word step: targetWordCount = ((startX - currentX - deadzonePx) / wordStepPx).toInt().coerceAtLeast(0).
 * - Newline (`\n` or `\r\n`) is ALWAYS treated as a single discrete step so swiping never jumps across paragraphs.
 * - Zero deletion while dragging: callers highlight `[originalCursorPos - stepOffsets[count], originalCursorPos]`.
 * - Sliding right decrements count; count == 0 collapses selection and cancels deletion cleanly.
 */
object SwipeBackspaceController {
    const val DEFAULT_DEADZONE_DP: Float = 18f
    const val DEFAULT_WORD_STEP_DP: Float = 26f

    /**
     * Returns cumulative backward character counts from the end of `textBefore` for steps 1..N.
     * Index 0 corresponds to step 1 (first word/newline before cursor), index k to step k+1.
     */
    fun computeBackwardSteps(textBefore: String): IntArray {
        if (textBefore.isEmpty()) return IntArray(0)
        val steps = ArrayList<Int>(16)
        var i = textBefore.length

        while (i > 0) {
            // Discrete single-step newline handling (never skips an entire paragraph!)
            if (textBefore[i - 1] == '\n') {
                i--
                if (i > 0 && textBefore[i - 1] == '\r') i--
                steps.add(textBefore.length - i)
                continue
            }

            // Consume trailing horizontal spaces/tabs attached to this word
            while (i > 0 && (textBefore[i - 1] == ' ' || textBefore[i - 1] == '\t')) {
                i--
            }
            if (i == 0) {
                steps.add(textBefore.length - i)
                break
            }
            if (textBefore[i - 1] == '\n') {
                // Stop BEFORE the newline so the newline remains its own discrete next step!
                steps.add(textBefore.length - i)
                continue
            }

            // Consume one discrete word (letters/digits/apostrophe) OR punctuation token
            val isWordChar = isTokenChar(textBefore[i - 1])
            while (i > 0 && textBefore[i - 1] != '\n' && textBefore[i - 1] != ' ' && textBefore[i - 1] != '\t' &&
                isTokenChar(textBefore[i - 1]) == isWordChar
            ) {
                i--
            }
            steps.add(textBefore.length - i)
        }
        return steps.toIntArray()
    }

    fun targetWordCount(
        startX: Float,
        currentX: Float,
        deadzonePx: Float,
        wordStepPx: Float,
        maxSteps: Int,
    ): Int {
        val travel = startX - currentX
        if (travel <= deadzonePx || wordStepPx <= 0f || maxSteps <= 0) return 0
        val count = ((travel - deadzonePx) / wordStepPx).toInt() + 1
        return count.coerceIn(0, maxSteps)
    }

    fun charsToHighlight(steps: IntArray, count: Int): Int {
        if (count <= 0 || steps.isEmpty()) return 0
        return steps[(count - 1).coerceAtMost(steps.lastIndex)]
    }

    private fun isTokenChar(c: Char): Boolean = c.isLetterOrDigit() || c == '\'' || c == '_'
}
