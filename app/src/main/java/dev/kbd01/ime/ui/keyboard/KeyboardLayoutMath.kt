package dev.kbd01.ime.ui.keyboard

import dev.kbd01.ime.data.prefs.KbdSettings

/**
 * Single source of truth for locked IME container heights across ALL layers:
 * QWERTY, Symbols 1, Symbols 2, 2D Trackpad, Clipboard, Snippets, Scratchpad, Macros.
 * Prevents any character-menu lift or resize bounce.
 */
object KeyboardLayoutMath {
    const val TOOLBAR_HEIGHT_DP: Float = 38f
    const val SUGGESTION_BAR_HEIGHT_DP: Float = 42f
    const val BODY_VERTICAL_PADDING_DP: Float = 4f

    fun bodyHeightDp(settings: KbdSettings, alphaRowCount: Int): Float {
        val rows = alphaRowCount.coerceIn(4, 6)
        val numRowAdd = if (settings.numberRowEnabled) {
            settings.keyHeightDp * 0.78f + settings.verticalRowGapDp
        } else {
            0f
        }
        return (rows * settings.keyHeightDp) +
            ((rows - 1) * settings.verticalRowGapDp) +
            numRowAdd +
            BODY_VERTICAL_PADDING_DP * 2f
    }

    /**
     * Computes exact per-row height so ANY layer with `layerRowCount` rows
     * fills the EXACT same locked body height with zero lift or leftover gap.
     */
    fun rowHeightForLayerDp(lockedBodyHeightDp: Float, layerRowCount: Int, rowGapDp: Float): Float {
        val rows = layerRowCount.coerceAtLeast(1)
        val usable = lockedBodyHeightDp - BODY_VERTICAL_PADDING_DP * 2f - ((rows - 1) * rowGapDp)
        return (usable / rows).coerceAtLeast(30f)
    }

    fun totalKeyboardHeightDp(settings: KbdSettings, alphaRowCount: Int): Float {
        return TOOLBAR_HEIGHT_DP +
            SUGGESTION_BAR_HEIGHT_DP +
            bodyHeightDp(settings, alphaRowCount) +
            settings.bottomChinPaddingDp
    }
}
