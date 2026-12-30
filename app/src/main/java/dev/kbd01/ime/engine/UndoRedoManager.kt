package dev.kbd01.ime.engine

/**
 * Bounded Undo/Redo ring buffer tracking text mutations emitted by KBD.01.
 * Each entry stores before/after text segments so InputConnection edits can be reversed
 * and replayed deterministically even inside third-party editors.
 */
data class EditOperation(
    val kind: Kind,
    val deletedText: String,
    val insertedText: String,
) {
    enum class Kind {
        TYPED_TEXT,
        AUTOCORRECT,
        DELETION,
        PASTE,
        CASE_CYCLE,
        CALC_REPLACE,
        SNIPPET_EXPAND,
    }
}

class UndoRedoManager(private val maxDepth: Int = 64) {
    private val undoStack = ArrayDeque<EditOperation>(maxDepth)
    private val redoStack = ArrayDeque<EditOperation>(maxDepth)

    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()
    val undoDepth: Int get() = undoStack.size
    val redoDepth: Int get() = redoStack.size

    fun record(op: EditOperation, coalesceTyping: Boolean = false) {
        if (op.deletedText.isEmpty() && op.insertedText.isEmpty()) return
        if (coalesceTyping &&
            op.kind == EditOperation.Kind.TYPED_TEXT &&
            undoStack.isNotEmpty() &&
            undoStack.last().kind == EditOperation.Kind.TYPED_TEXT &&
            undoStack.last().deletedText.isEmpty() &&
            op.deletedText.isEmpty() &&
            !op.insertedText.endsWith(" ") &&
            !op.insertedText.endsWith("\n") &&
            undoStack.last().insertedText.length + op.insertedText.length <= 24
        ) {
            val prev = undoStack.removeLast()
            undoStack.addLast(prev.copy(insertedText = prev.insertedText + op.insertedText))
        } else {
            if (undoStack.size >= maxDepth) {
                undoStack.removeFirst()
            }
            undoStack.addLast(op)
        }
        redoStack.clear()
    }

    fun popUndo(): EditOperation? {
        if (undoStack.isEmpty()) return null
        val op = undoStack.removeLast()
        if (redoStack.size >= maxDepth) {
            redoStack.removeFirst()
        }
        redoStack.addLast(op)
        return op
    }

    fun popRedo(): EditOperation? {
        if (redoStack.isEmpty()) return null
        val op = redoStack.removeLast()
        if (undoStack.size >= maxDepth) {
            undoStack.removeFirst()
        }
        undoStack.addLast(op)
        return op
    }

    fun clear() {
        undoStack.clear()
        redoStack.clear()
    }
}
