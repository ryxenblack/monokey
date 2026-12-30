package dev.kbd01.ime.engine

import android.view.KeyEvent
import android.view.inputmethod.ExtractedTextRequest
import android.view.inputmethod.InputConnection
import kotlinx.coroutines.delay

/**
 * Mediates all InputConnection writes/deletes and mirrors reversible operations into UndoRedoManager.
 */
class InputController(
    val undoRedo: UndoRedoManager = UndoRedoManager(maxDepth = 64),
) {
    fun commitText(ic: InputConnection?, text: String, kind: EditOperation.Kind = EditOperation.Kind.TYPED_TEXT) {
        if (ic == null || text.isEmpty()) return
        val selected = ic.getSelectedText(0)?.toString().orEmpty()
        ic.commitText(text, 1)
        undoRedo.record(
            EditOperation(kind = kind, deletedText = selected, insertedText = text),
            coalesceTyping = kind == EditOperation.Kind.TYPED_TEXT && selected.isEmpty(),
        )
    }

    fun deleteBackward(ic: InputConnection?, count: Int = 1): String {
        if (ic == null || count <= 0) return ""
        val selected = ic.getSelectedText(0)?.toString().orEmpty()
        if (selected.isNotEmpty()) {
            ic.commitText("", 1)
            undoRedo.record(EditOperation(EditOperation.Kind.DELETION, deletedText = selected, insertedText = ""))
            return selected
        }
        val before = ic.getTextBeforeCursor(count, 0)?.toString().orEmpty()
        if (before.isEmpty()) {
            // Fallback for editors that hide text before cursor
            ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DEL))
            ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DEL))
            return ""
        }
        ic.deleteSurroundingText(before.length, 0)
        undoRedo.record(EditOperation(EditOperation.Kind.DELETION, deletedText = before, insertedText = ""))
        return before
    }

    fun deletePreviousWord(ic: InputConnection?): String {
        if (ic == null) return ""
        val before = ic.getTextBeforeCursor(80, 0)?.toString().orEmpty()
        if (before.isEmpty()) return ""
        var idx = before.length
        while (idx > 0 && before[idx - 1].isWhitespace()) idx--
        while (idx > 0 && !before[idx - 1].isWhitespace()) idx--
        val deleteLen = before.length - idx
        if (deleteLen <= 0) return ""
        val removed = before.substring(idx)
        ic.deleteSurroundingText(deleteLen, 0)
        undoRedo.record(EditOperation(EditOperation.Kind.DELETION, deletedText = removed, insertedText = ""))
        return removed
    }

    fun replaceBeforeCursor(
        ic: InputConnection?,
        charsToRemove: Int,
        replacement: String,
        kind: EditOperation.Kind,
    ): Boolean {
        if (ic == null || charsToRemove < 0) return false
        val removed = if (charsToRemove > 0) {
            ic.getTextBeforeCursor(charsToRemove, 0)?.toString().orEmpty()
        } else {
            ""
        }
        ic.beginBatchEdit()
        try {
            if (charsToRemove > 0) {
                ic.deleteSurroundingText(charsToRemove, 0)
            }
            if (replacement.isNotEmpty()) {
                ic.commitText(replacement, 1)
            }
        } finally {
            ic.endBatchEdit()
        }
        undoRedo.record(EditOperation(kind = kind, deletedText = removed, insertedText = replacement))
        return true
    }

    /**
     * Cycles selected text: lowercase -> Title Case -> UPPERCASE -> lowercase.
     * Returns true if text was selected and cycled.
     */
    fun cycleSelectedCase(ic: InputConnection?): Boolean {
        if (ic == null) return false
        val selected = ic.getSelectedText(0)?.toString().orEmpty()
        if (selected.isEmpty()) return false

        val isAllLower = selected == selected.lowercase()
        val isAllUpper = selected == selected.uppercase() && selected != selected.lowercase()
        val next = when {
            isAllLower -> toTitleCase(selected)
            !isAllUpper -> selected.uppercase()
            else -> selected.lowercase()
        }

        ic.beginBatchEdit()
        try {
            ic.commitText(next, 1)
            // Restore selection around the replaced text so repeated SHIFT taps keep cycling
            val extracted = ic.getExtractedText(ExtractedTextRequest(), 0)
            if (extracted != null) {
                val end = extracted.selectionEnd
                val start = (end - next.length).coerceAtLeast(0)
                ic.setSelection(start, end)
            }
        } finally {
            ic.endBatchEdit()
        }
        undoRedo.record(EditOperation(EditOperation.Kind.CASE_CYCLE, deletedText = selected, insertedText = next))
        return true
    }

    fun undo(ic: InputConnection?): Boolean {
        if (ic == null) return false
        val op = undoRedo.popUndo() ?: return false
        ic.beginBatchEdit()
        try {
            if (op.insertedText.isNotEmpty()) {
                ic.deleteSurroundingText(op.insertedText.length, 0)
            }
            if (op.deletedText.isNotEmpty()) {
                ic.commitText(op.deletedText, 1)
            }
        } finally {
            ic.endBatchEdit()
        }
        return true
    }

    fun redo(ic: InputConnection?): Boolean {
        if (ic == null) return false
        val op = undoRedo.popRedo() ?: return false
        ic.beginBatchEdit()
        try {
            if (op.deletedText.isNotEmpty()) {
                ic.deleteSurroundingText(op.deletedText.length, 0)
            }
            if (op.insertedText.isNotEmpty()) {
                ic.commitText(op.insertedText, 1)
            }
        } finally {
            ic.endBatchEdit()
        }
        return true
    }

    /**
     * Streams arbitrarily huge strings in 8,000-char chunks inside a single batch edit
     * to bypass Android's 1 MB Binder IPC transaction limit without splitting UTF-16 surrogate pairs.
     */
    suspend fun pasteChunked(
        ic: InputConnection?,
        fullText: String,
        chunkSize: Int = 8_000,
    ): Boolean {
        if (ic == null || fullText.isEmpty()) return false
        val selected = ic.getSelectedText(0)?.toString().orEmpty()
        ic.beginBatchEdit()
        try {
            if (selected.isNotEmpty()) {
                ic.commitText("", 1)
            }
            var offset = 0
            while (offset < fullText.length) {
                val end = minOf(offset + chunkSize, fullText.length)
                val safeEnd = if (end < fullText.length && Character.isHighSurrogate(fullText[end - 1])) {
                    end - 1
                } else {
                    end
                }
                ic.commitText(fullText.substring(offset, safeEnd), 1)
                offset = safeEnd
                if (offset < fullText.length) {
                    delay(1L)
                }
            }
        } finally {
            ic.endBatchEdit()
        }
        // Only store Undo text if reasonably bounded so giant 100k+ pastes don't bloat RAM
        if (fullText.length <= 24_000) {
            undoRedo.record(EditOperation(EditOperation.Kind.PASTE, deletedText = selected, insertedText = fullText))
        } else {
            undoRedo.clear()
        }
        return true
    }

    fun sendDpad(ic: InputConnection?, keyCode: Int, selectMode: Boolean = false) {
        if (ic == null) return
        val meta = if (selectMode) KeyEvent.META_SHIFT_ON else 0
        val now = System.currentTimeMillis()
        ic.sendKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0, meta))
        ic.sendKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0, meta))
    }

    fun sendCtrlKey(ic: InputConnection?, keyCode: Int) {
        if (ic == null) return
        val now = System.currentTimeMillis()
        ic.sendKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0, KeyEvent.META_CTRL_ON))
        ic.sendKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0, KeyEvent.META_CTRL_ON))
    }

    fun performContextMenu(ic: InputConnection?, id: Int) {
        ic?.performContextMenuAction(id)
    }

    fun currentWordBeforeCursor(ic: InputConnection?): String {
        val before = ic?.getTextBeforeCursor(48, 0)?.toString().orEmpty()
        if (before.isEmpty()) return ""
        var i = before.length
        while (i > 0) {
            val ch = before[i - 1]
            if (ch.isLetter() || ch == '\'') i-- else break
        }
        return before.substring(i)
    }

    fun previousWordBefore(ic: InputConnection?, currentWordLen: Int): String? {
        val before = ic?.getTextBeforeCursor(currentWordLen + 40, 0)?.toString().orEmpty()
        if (before.length <= currentWordLen) return null
        val prefix = before.substring(0, before.length - currentWordLen).trimEnd()
        if (prefix.isEmpty()) return null
        var i = prefix.length
        while (i > 0) {
            val ch = prefix[i - 1]
            if (ch.isLetter() || ch == '\'') i-- else break
        }
        val word = prefix.substring(i).lowercase()
        return word.takeIf { it.isNotEmpty() }
    }

    private fun toTitleCase(input: String): String {
        val sb = StringBuilder(input.length)
        var capNext = true
        for (ch in input) {
            if (ch.isWhitespace() || ch == '-' || ch == '_') {
                sb.append(ch)
                capNext = true
            } else if (capNext) {
                sb.append(ch.uppercaseChar())
                capNext = false
            } else {
                sb.append(ch.lowercaseChar())
            }
        }
        return sb.toString()
    }
}
