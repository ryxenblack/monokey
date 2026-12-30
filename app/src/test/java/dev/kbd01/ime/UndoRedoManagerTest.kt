package dev.kbd01.ime.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UndoRedoManagerTest {
    @Test
    fun coalescesTypingAndReversesCleanly() {
        val mgr = UndoRedoManager()
        mgr.record(EditOperation(EditOperation.Kind.TYPED_TEXT, "", "h"), coalesceTyping = true)
        mgr.record(EditOperation(EditOperation.Kind.TYPED_TEXT, "", "i"), coalesceTyping = true)
        assertEquals(1, mgr.undoDepth)

        val undone = mgr.popUndo()
        assertEquals("hi", undone?.insertedText)
        assertFalse(mgr.canUndo)
        assertTrue(mgr.canRedo)

        val redone = mgr.popRedo()
        assertEquals("hi", redone?.insertedText)
        assertNull(mgr.popRedo())
    }

    @Test
    fun boundsStackDepth() {
        val mgr = UndoRedoManager(maxDepth = 3)
        repeat(5) { i ->
            mgr.record(EditOperation(EditOperation.Kind.PASTE, "", "item$i"))
        }
        assertEquals(3, mgr.undoDepth)
        assertEquals("item4", mgr.popUndo()?.insertedText)
        assertEquals("item3", mgr.popUndo()?.insertedText)
        assertEquals("item2", mgr.popUndo()?.insertedText)
        assertNull(mgr.popUndo())
    }
}
