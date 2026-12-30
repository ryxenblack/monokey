package dev.kbd01.ime.mods

import android.view.KeyEvent
import android.view.inputmethod.InputConnection
import dev.kbd01.ime.engine.EditOperation
import dev.kbd01.ime.engine.InputController
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

object MacroRunner {
    fun execute(
        macro: MacroDef,
        ic: InputConnection?,
        inputController: InputController,
    ) {
        if (ic == null) return
        ic.beginBatchEdit()
        try {
            for (step in macro.steps) {
                when (step.type.uppercase()) {
                    "INSERT_TEXT" -> {
                        if (step.value.isNotEmpty()) {
                            inputController.commitText(ic, step.value, EditOperation.Kind.SNIPPET_EXPAND)
                        }
                    }
                    "INSERT_TIMESTAMP" -> {
                        val pattern = step.value.ifBlank { "yyyy-MM-dd HH:mm" }
                        val formatted = runCatching {
                            LocalDateTime.now().format(DateTimeFormatter.ofPattern(pattern))
                        }.getOrElse {
                            LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE)
                        }
                        inputController.commitText(ic, formatted, EditOperation.Kind.SNIPPET_EXPAND)
                    }
                    "WRAP_SELECTION" -> {
                        val selected = ic.getSelectedText(0)?.toString().orEmpty()
                        val wrapped = "${step.value}$selected${step.suffix}"
                        inputController.commitText(ic, wrapped, EditOperation.Kind.SNIPPET_EXPAND)
                        if (selected.isEmpty() && step.suffix.isNotEmpty()) {
                            repeat(step.suffix.length) {
                                inputController.sendDpad(ic, KeyEvent.KEYCODE_DPAD_LEFT)
                            }
                        }
                    }
                    "MOVE_CURSOR_LEFT" -> {
                        repeat(step.count.coerceIn(1, 32)) {
                            inputController.sendDpad(ic, KeyEvent.KEYCODE_DPAD_LEFT)
                        }
                    }
                    "MOVE_CURSOR_RIGHT" -> {
                        repeat(step.count.coerceIn(1, 32)) {
                            inputController.sendDpad(ic, KeyEvent.KEYCODE_DPAD_RIGHT)
                        }
                    }
                    "BACKSPACE" -> {
                        inputController.deleteBackward(ic, step.count.coerceIn(1, 32))
                    }
                }
            }
        } finally {
            ic.endBatchEdit()
        }
    }

    /**
     * Checks regex expanders against text immediately before the cursor.
     * Returns (charsToDelete, replacement) or null.
     */
    fun matchRegexExpander(textBeforeCursor: String, expanders: List<RegexExpander>): Pair<Int, String>? {
        if (textBeforeCursor.isEmpty() || expanders.isEmpty()) return null
        for (exp in expanders) {
            val regex = runCatching { Regex(exp.pattern) }.getOrNull() ?: continue
            val m = regex.find(textBeforeCursor) ?: continue
            val replaced = runCatching { regex.replace(m.value, exp.replacement) }.getOrNull() ?: continue
            if (replaced != m.value) {
                return m.value.length to replaced
            }
        }
        return null
    }
}
